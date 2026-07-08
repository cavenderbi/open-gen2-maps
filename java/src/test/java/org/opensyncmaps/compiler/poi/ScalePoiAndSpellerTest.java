package org.opensyncmaps.compiler.poi;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.kaitai.struct.ByteBufferKaitaiStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.kaitai.PoiMasterRecord;
import org.opensyncmaps.kaitai.PoiSpellerIndex;

class ScalePoiAndSpellerTest {

    @Test
    void multiCellSpatialIndexMultiScopeAndFiveBookDictsValidateThroughKaitai(@TempDir Path tmp) throws Exception {
        int minLat = 35_000_000;
        int minLon = -80_000_000;
        int maxLat = 37_000_000;
        int maxLon = -76_000_000;

        String[] states = {"NC", "SC", "VA", "CAN:ON"};
        int totalPois = 700;
        List<TmdbContainerAndMasterBuilder.PoiInput> inputs = new ArrayList<>(totalPois);
        for (int i = 0; i < totalPois; i++) {
            int lat = minLat + ((i * 7919) % (maxLat - minLat));
            int lon = minLon + ((i * 6271) % (maxLon - minLon));
            int cat = (i % 2 == 0) ? 50 : 60;
            String phone = (i % 5 == 0) ? "919555" + String.format("%04d", i % 10000) : null;
            String addr = (i % 3 == 0) ? ((100 + i) + " Main St") : null;
            String road = (i % 4 == 0) ? ("Oak Ave " + (i % 25)) : null;
            inputs.add(new TmdbContainerAndMasterBuilder.PoiInput(
                    i, lat, lon, cat, "Place " + i, phone, states[i % states.length], addr, road));
        }

        TmdbContainerAndMasterBuilder.BuiltMasterResult built =
                TmdbContainerAndMasterBuilder.buildMasterPfTmdb(
                        RegionProfile.NAUC, "USA", "NC", minLat, minLon, maxLat, maxLon, inputs);

        PoiMasterRecord pf = new PoiMasterRecord(new ByteBufferKaitaiStream(built.tmdbBytes()));
        pf._read();
        pf._fetchInstances();

        PoiMasterRecord.FeatureVectorHeader fvh = pf.primarySection().featureVectors();
        assertEquals(14, fvh.attributeCount());
        assertEquals(4, fvh.instateCatDict().rowCount());
        assertEquals(
                List.of("CAN:ON", "USA:NC", "USA:SC", "USA:VA"),
                fvh.instateCatDict().textPool().names());
        assertNotNull(fvh.actualAddressDict());
        assertNotNull(fvh.entryRoadDict());
        assertTrue(fvh.actualAddressDict().phraseCount() > 0);
        assertTrue(fvh.entryRoadDict().phraseCount() > 0);

        PoiMasterRecord.SpatialIndexTwoLevel idx = pf.primarySection().trailingIndex();
        assertEquals(3, idx.rowCount());
        int expectedLastCount = totalPois - 2 * TmdbContainerAndMasterBuilder.MAX_POIS_PER_CELL;
        assertEquals((2L << 12) | expectedLastCount, idx.terminalSlotKey());

        long prevCellKey = -1L;
        int totalVerifiedRecords = 0;
        Set<Integer> decodedCellPoiKeys = new HashSet<>();

        for (int c = 0; c < idx.rowCount(); c++) {
            PoiMasterRecord.SpatialDirectoryRow row = idx.directoryRows().get(c);
            assertTrue(row.cellKey() >= prevCellKey);
            prevCellKey = row.cellKey();

            PoiMasterRecord.SpatialCell cell = row.cell();
            int count = (int) cell.recordCount();
            assertTrue(count >= 1 && count <= TmdbContainerAndMasterBuilder.MAX_POIS_PER_CELL);
            assertEquals(row.cellKey(), cell.firstKey());

            long[] decodedKeys = new long[count];
            long[] decodedOffsets = new long[count];
            decodeSpatialCellResiduals(cell, decodedKeys, decodedOffsets);

            for (int s = 0; s < count; s++) {
                if (s > 0) {
                    assertTrue(decodedKeys[s] >= decodedKeys[s - 1]);
                    assertTrue(decodedOffsets[s] > decodedOffsets[s - 1]);
                }
                assertTrue(decodedOffsets[s] >= cell.bodyStart() && decodedOffsets[s] < cell.bodyEnd());
                long recEnd = (s + 1 < count) ? decodedOffsets[s + 1] : cell.bodyEnd();
                byte[] recSlice = slice(built.tmdbBytes(), (int) decodedOffsets[s], (int) (recEnd - decodedOffsets[s]));
                int selector = recSlice[0] & 0xff;
                byte[] maskBytes = fvh.bitmapBook().rows().get(selector);
                int mask = (maskBytes[0] & 0xff) | ((maskBytes[1] & 0xff) << 8);
                PoiMasterRecord.PoiRecordFrame frame = new PoiMasterRecord.PoiRecordFrame(
                        new ByteBufferKaitaiStream(recSlice), mask, true);
                frame._read();
                assertEquals(selector, frame.selector());
                assertNotNull(frame.point());

                decodedCellPoiKeys.add((c << 12) | s);
                totalVerifiedRecords++;
            }
        }
        assertEquals(totalPois, totalVerifiedRecords);
        assertEquals(decodedCellPoiKeys, new HashSet<>(built.poiKeyByInputIndex().values()));

        // Verify Category Comp inverted index decodes every poiKey accurately
        List<Integer> globalKeys = collectAllInvertedKeys(fvh.categoryCompIndex());
        assertEquals(totalPois, globalKeys.size());
        assertEquals(decodedCellPoiKeys, new HashSet<>(globalKeys));

        // Verify Instate Cat inverted index decodes every poiKey across all 4 scopes
        List<Integer> instateKeys = collectAllInvertedKeys(fvh.instateCatIndex());
        assertEquals(totalPois, instateKeys.size());
        assertEquals(decodedCellPoiKeys, new HashSet<>(instateKeys));
    }

    @Test
    void phraseDictionary4Guards65kTokenOverflowWithLiteralBookAndStreamingFileOutput(@TempDir Path tmp)
            throws Exception {
        int totalPois = 66_000;
        int minLat = 35_000_000;
        int minLon = -80_000_000;
        int maxLat = 36_000_000;
        int maxLon = -79_000_000;

        List<TmdbContainerAndMasterBuilder.PoiInput> inputs = new ArrayList<>(totalPois);
        for (int i = 0; i < totalPois; i++) {
            inputs.add(new TmdbContainerAndMasterBuilder.PoiInput(
                    i,
                    minLat + (i % 1000) * 900,
                    minLon + (i / 1000) * 14000,
                    (i % 2 == 0) ? 50 : 51,
                    "U" + i + " Shop"));
        }

        Path pfPath = tmp.resolve("poi_data_nauc.tmdb");
        Map<Integer, Integer> keyMap = TmdbContainerAndMasterBuilder.buildMasterPfTmdbToFile(
                pfPath, RegionProfile.NAUC, "USA", "NC", minLat, minLon, maxLat, maxLon, inputs);
        assertEquals(totalPois, keyMap.size());

        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(pfPath)) {
            PoiMasterRecord pf = new PoiMasterRecord(ks);
            pf._read();
            pf._fetchInstances();

            PoiMasterRecord.PhraseDictionary4 dict4 = pf.primarySection().featureVectors().multiNewNameDict();
            assertEquals(TmdbContainerAndMasterBuilder.MAX_PHRASE_DICT_TOKENS, dict4.phraseCount());
            assertTrue(dict4.literalBook().symbols().size() > 2);

            PoiMasterRecord.SpatialIndexTwoLevel idx = pf.primarySection().trailingIndex();
            assertEquals((totalPois + 255) / 256, idx.rowCount());

            byte[] expectedMd5 = computeFileMd5(pfPath, pf.footerOffset());
            assertArrayEquals(expectedMd5, pf.footerMd5());
        }
    }

    @Test
    void multiCountryMultiLangMultiStateInstateSpellerAcross550States(@TempDir Path tmp) throws Exception {
        String[] countries = {"DEU", "FRA", "GBR", "ITA", "ESP"};
        String[] langs = {"ENG", "FRE", "GER", "ITA", "SPA", "LLT"};
        int totalStates = 550;

        List<PoiSpellerIndexBuilder.InstateStateGroup> groups = new ArrayList<>(totalStates);
        for (int i = 0; i < totalStates; i++) {
            String country = countries[i % countries.length];
            String lang = langs[(i / countries.length) % langs.length];
            String state = String.format("S%03d", i);
            List<PoiSpellerIndexBuilder.SpellerPosting> postings = List.of(
                    new PoiSpellerIndexBuilder.SpellerPosting(List.of(10, 11, 12 + (i % 20)), i, -78_000_000, 35_000_000));
            groups.add(new PoiSpellerIndexBuilder.InstateStateGroup(
                    country, lang, state,
                    List.of(new PoiSpellerIndexBuilder.InstateCategoryPosting(50 + (i % 5), postings))));
        }

        Path idxPath = tmp.resolve("poi_in_state_speller_eu.index");
        PoiSpellerIndexBuilder.buildInstateSpellerToFile("poi_in_state_speller_eu", groups, idxPath);

        byte[] logical = readPagedLogicalStream(idxPath);
        PoiSpellerIndex.InstateDirectoryHeader hdr =
                new PoiSpellerIndex.InstateDirectoryHeader(new ByteBufferKaitaiStream(logical));
        hdr._read();
        hdr._fetchInstances();

        assertEquals(5, hdr.countryCount());
        assertEquals(totalStates, hdr.states().size());
        PoiSpellerIndex.InstateStateRow last = hdr.states().get(totalStates - 1);
        assertFalse(last.categories().entries().isEmpty());
        PoiSpellerIndex.SpellerTrieBlock block = last.categories().entries().get(0).posting();
        assertEquals(0x01, block.nodes().get(0).flags());
        assertEquals(2, block.nodes().size());
    }

    @Test
    void prefixTrieBlockCompressesAndReconstructsPathsLosslessly() {
        List<PoiSpellerIndexBuilder.SpellerPosting> postings = new ArrayList<>();
        // Shared prefixes, strict prefix overlap ("CAFE" & "CAFE EXPRESS"), duplicates, and >255B label
        for (int i = 0; i < 120; i++) {
            postings.add(new PoiSpellerIndexBuilder.SpellerPosting(
                    List.of(20, 21, 22, 30 + (i / 10), 40 + (i % 10)),
                    i,
                    -78_600_000 + i * 10,
                    35_700_000 + i * 10));
        }
        postings.add(new PoiSpellerIndexBuilder.SpellerPosting(List.of(50, 51), 500, -78_500_000, 35_800_000));
        postings.add(new PoiSpellerIndexBuilder.SpellerPosting(List.of(50, 51, 52, 53), 501, -78_500_010, 35_800_010));
        postings.add(new PoiSpellerIndexBuilder.SpellerPosting(List.of(50, 51), 502, -78_500_020, 35_800_020));

        List<Integer> longSyms = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            longSyms.add(200 + (i % 50)); // > 255 VLQ bytes total
        }
        postings.add(new PoiSpellerIndexBuilder.SpellerPosting(longSyms, 999, -78_400_000, 35_900_000));

        for (boolean isNearby : new boolean[]{false, true}) {
            byte[] flatBytes = PoiSpellerIndexBuilder.buildFlatTrieBlock(postings, isNearby);
            byte[] prefixBytes = PoiSpellerIndexBuilder.buildPrefixTrieBlock(postings, isNearby);
            assertTrue(prefixBytes.length < flatBytes.length,
                    "Expected prefix trie (" + prefixBytes.length + ") < flat trie (" + flatBytes.length + ")");

            PoiSpellerIndex.SpellerTrieBlock block =
                    new PoiSpellerIndex.SpellerTrieBlock(new ByteBufferKaitaiStream(prefixBytes), isNearby);
            block._read();
            block._fetchInstances();

            assertEquals(0x01, block.nodes().get(0).flags());
            boolean sawInternal = false;
            boolean sawLeaf = false;
            for (int i = 1; i < block.nodes().size(); i++) {
                PoiSpellerIndex.SpellerTrieNode node = block.nodes().get(i);
                assertTrue(node.labelLen() >= 1 && node.labelLen() <= 255);
                if (node.isLeaf()) sawLeaf = true;
                else sawInternal = true;
            }
            assertTrue(sawInternal, "Expected shared-prefix internal (!is_leaf) nodes");
            assertTrue(sawLeaf, "Expected leaf nodes");

            Map<Integer, List<Integer>> reconstructed = reconstructPathsByKey(block, isNearby);
            assertEquals(postings.size(), reconstructed.size());
            for (PoiSpellerIndexBuilder.SpellerPosting p : postings) {
                assertEquals(p.symbolIds(), reconstructed.get(p.poiKey()));
            }
        }
    }

    @Test
    void streamingPagedArchiveAndOsmSynthesizerRoundTrip(@TempDir Path tmp) throws Exception {
        // 1. Direct streaming archive test (> 1 MiB logical stream)
        Path logicalPath = tmp.resolve("logical.bin");
        byte[] rawLogical = new byte[1_100_005];
        for (int i = 0; i < rawLogical.length; i++) {
            rawLogical[i] = (byte) ((i * 31 + 7) & 0xff);
        }
        Files.write(logicalPath, rawLogical);

        Path indexPath = tmp.resolve("streamed.index");
        PoiSpellerIndexBuilder.packagePagedArchiveToFile("test_entry", logicalPath, indexPath);
        byte[] reassembled = readPagedLogicalStream(indexPath);
        assertArrayEquals(rawLogical, reassembled);

        // 2. End-to-end OsmPoiSynthesizer with STREAMING across 2 states and 320 POIs (> 64 trie & > 256 cell)
        List<OsmInputReader.OsmPoiNode> osmPois = new ArrayList<>(320);
        for (int i = 0; i < 320; i++) {
            String st = (i % 2 == 0) ? "NC" : "SC";
            osmPois.add(new OsmInputReader.OsmPoiNode(
                    1000L + i,
                    35_700_000 + i * 200,
                    -78_800_000 + i * 300,
                    "Coffee Spot " + (i % 40) + " #" + i,
                    Map.of(
                            "amenity", (i % 3 == 0) ? "cafe" : "fuel",
                            "addr:state", st,
                            "addr:housenumber", String.valueOf(10 + i),
                            "addr:street", "Elm Street " + (i % 15),
                            "phone", "91955501" + String.format("%02d", i % 100))));
        }

        Path tmdbDir = tmp.resolve("tmdb_stream");
        OsmPoiSynthesizer.SynthesisSummary sum = OsmPoiSynthesizer.synthesize(
                tmdbDir, RegionProfile.NAUC, osmPois, "USA", "NC",
                35_700_000, -78_800_000, 35_900_000, -78_500_000,
                OsmPoiSynthesizer.SynthesisOptions.STREAMING);
        assertEquals(320, sum.poiCount());

        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(tmdbDir.resolve("poi_data_nauc.tmdb"))) {
            PoiMasterRecord pf = new PoiMasterRecord(ks);
            pf._read();
            pf._fetchInstances();
            assertEquals(2, pf.primarySection().trailingIndex().rowCount());
            assertEquals(2, pf.primarySection().featureVectors().instateCatDict().rowCount());
            assertNotNull(pf.primarySection().featureVectors().actualAddressDict());
            assertNotNull(pf.primarySection().featureVectors().entryRoadDict());
        }

        byte[] instateLogical = readPagedLogicalStream(tmdbDir.resolve("poi_in_state_speller_nauc.index"));
        PoiSpellerIndex.InstateDirectoryHeader inHdr =
                new PoiSpellerIndex.InstateDirectoryHeader(new ByteBufferKaitaiStream(instateLogical));
        inHdr._read();
        inHdr._fetchInstances();
        assertEquals(2, inHdr.states().size());
        assertEquals("NC", inHdr.states().get(0).stateCode());
        assertEquals("SC", inHdr.states().get(1).stateCode());

        byte[] nearbyLogical = readPagedLogicalStream(tmdbDir.resolve("poi_near_by_speller_nauc.index"));
        byte[] nbTrieBytes = slice(nearbyLogical, 64, nearbyLogical.length - 64);
        PoiSpellerIndex.SpellerTrieBlock nbTrie =
                new PoiSpellerIndex.SpellerTrieBlock(new ByteBufferKaitaiStream(nbTrieBytes), true);
        nbTrie._read();
        nbTrie._fetchInstances();
        assertEquals(320, reconstructPathsByKey(nbTrie, true).size());
    }

    private static void decodeSpatialCellResiduals(
            PoiMasterRecord.SpatialCell cell, long[] outKeys, long[] outOffsets) {
        int count = (int) cell.recordCount();
        int kw = (int) cell.keyResidualWidth();
        int ow = (int) cell.offsetResidualWidth();
        byte[] packed = cell.packedResiduals();
        MsbBitReader br = new MsbBitReader(packed);

        long keyStep = count > 0 ? Long.divideUnsigned((cell.nextKey() - cell.firstKey()) & 0xffff_ffffL, count) : 0L;
        long offStep = count > 0 ? Long.divideUnsigned((cell.bodyEnd() - cell.bodyStart()) & 0xffff_ffffL, count) : 0L;
        for (int i = 0; i < count; i++) {
            long kRes = br.readBits(kw);
            long oRes = br.readBits(ow);
            outKeys[i] = (cell.firstKey() + keyStep * i - cell.keyBias() - kRes) & 0xffff_ffffL;
            outOffsets[i] = (cell.bodyStart() + offStep * i - cell.offsetBias() - oRes) & 0xffff_ffffL;
        }
    }

    private static List<Integer> collectAllInvertedKeys(PoiMasterRecord.InvertedIndex inv) {
        List<Integer> keys = new ArrayList<>();
        for (PoiMasterRecord.IndexPageRef pref : inv.pages()) {
            for (PoiMasterRecord.IndexDirRef dref : pref.page().dirs()) {
                for (PoiMasterRecord.BatchRef bref : dref.spatialDir().batches()) {
                    PoiMasterRecord.CompressedBatch cb = bref.batch();
                    int n = (int) cb.resultCount();
                    long first = cb.firstResultKey();
                    long last = cb.lastResultKey();
                    long step = n > 1 ? Long.divideUnsigned((last - first) & 0xffff_ffffL, n - 1) : 0L;
                    int width = (int) cb.residualWidth();
                    MsbBitReader br = new MsbBitReader(cb.packedResiduals());
                    keys.add((int) first);
                    for (int i = 1; i < n - 1; i++) {
                        long res = br.readBits(width);
                        long val = (first + step * i - cb.bias() - res) & 0xffff_ffffL;
                        keys.add((int) val);
                    }
                    if (n > 1) {
                        keys.add((int) last);
                    }
                }
            }
        }
        return keys;
    }

    private static Map<Integer, List<Integer>> reconstructPathsByKey(
            PoiSpellerIndex.SpellerTrieBlock block, boolean isNearby) {
        record StackEntry(List<Integer> prefix, boolean isLastSibling) {}
        Deque<StackEntry> stack = new ArrayDeque<>();
        Map<Integer, List<Integer>> result = new LinkedHashMap<>();

        List<PoiSpellerIndex.SpellerTrieNode> nodes = block.nodes();
        for (int i = 1; i < nodes.size(); i++) {
            PoiSpellerIndex.SpellerTrieNode node = nodes.get(i);
            if (!node.isFirstChild()) {
                while (!stack.isEmpty() && stack.peek().isLastSibling()) {
                    stack.pop();
                }
                if (!stack.isEmpty()) {
                    stack.pop();
                }
            }
            List<Integer> parentPrefix = stack.isEmpty() ? List.of() : stack.peek().prefix();
            List<Integer> fullPath = new ArrayList<>(parentPrefix.size() + node.label().symbols().size());
            fullPath.addAll(parentPrefix);
            for (PoiSpellerIndex.SpellerVlqU4 sym : node.label().symbols()) {
                fullPath.add((int) sym.value());
            }
            stack.push(new StackEntry(fullPath, node.isLastSibling()));

            if (node.hasPrimary()) {
                if (isNearby) {
                    for (PoiSpellerIndex.NearbyResultRecord rec : node.primaryNearby()) {
                        result.put((int) rec.poiKey(), List.copyOf(fullPath));
                    }
                } else {
                    for (long key : node.primaryKeys()) {
                        result.put((int) key, List.copyOf(fullPath));
                    }
                }
            }
        }
        return result;
    }

    private static byte[] readPagedLogicalStream(Path indexPath) throws Exception {
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(indexPath)) {
            PoiSpellerIndex sp = new PoiSpellerIndex(ks);
            sp._read();
            sp._fetchInstances();
            assertEquals(8192L, sp.pageSize());
            assertEquals(1L, sp.embeddedDirectory().entryCount());

            long signedLen = sp.directoryOffset() + sp.embeddedDirectory().entries().get(0).filename().length() + 17L;
            byte[] expectedMd5 = computeFileMd5(indexPath, signedLen);
            assertArrayEquals(expectedMd5, sp.footerDigest());

            ByteArrayOutputStream assembled = new ByteArrayOutputStream((int) sp.streamLength());
            for (int i = 0; i < sp.pages().size(); i++) {
                byte[] page = sp.pages().get(i).decompressedBytes();
                assertEquals(8192, page.length);
                int remaining = (int) sp.streamLength() - assembled.size();
                assembled.write(page, 0, Math.min(page.length, remaining));
            }
            return assembled.toByteArray();
        }
    }

    private static byte[] computeFileMd5(Path path, long len) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        ByteBuffer buf = ByteBuffer.allocate(1024 * 1024);
        try (FileChannel ch = FileChannel.open(path, StandardOpenOption.READ)) {
            long rem = len;
            while (rem > 0L) {
                buf.clear();
                if (rem < buf.capacity()) {
                    buf.limit((int) rem);
                }
                int n = ch.read(buf);
                if (n < 0) break;
                buf.flip();
                md.update(buf);
                rem -= n;
            }
        }
        return md.digest();
    }

    private static byte[] slice(byte[] src, int off, int len) {
        byte[] out = new byte[len];
        System.arraycopy(src, off, out, 0, len);
        return out;
    }

    private static final class MsbBitReader {
        private final byte[] data;
        private int bitPos;

        MsbBitReader(byte[] data) {
            this.data = data;
        }

        long readBits(int count) {
            long v = 0L;
            for (int i = 0; i < count; i++) {
                int byteIdx = bitPos >>> 3;
                int bitInByte = 7 - (bitPos & 7);
                int bit = (data[byteIdx] >>> bitInByte) & 1;
                v = (v << 1) | bit;
                bitPos++;
            }
            return v;
        }
    }
}
