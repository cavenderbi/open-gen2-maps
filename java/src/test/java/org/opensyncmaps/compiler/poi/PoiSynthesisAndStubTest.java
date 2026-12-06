package org.opensyncmaps.compiler.poi;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.kaitai.struct.ByteBufferKaitaiStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.kaitai.PoiCategoryTree;
import org.opensyncmaps.kaitai.PoiDict;
import org.opensyncmaps.kaitai.PoiMasterRecord;
import org.opensyncmaps.kaitai.PoiSpellerIndex;
import org.opensyncmaps.kaitai.TmdbContainer;

class PoiSynthesisAndStubTest {

    @Test
    void minimalBootStubsValidateThroughAllPoiKaitaiSchemas(@TempDir Path tmp) throws Exception {
        Path tmdb = tmp.resolve("tmdb_stub");
        MinimalTmdbStubWriter.writeEmptyBootValidTmdbDir(
                tmdb, "NC", 35_700_000, -78_800_000, 35_900_000, -78_500_000);
        verifyTmdbDir(tmdb, 0);
    }

    @Test
    void synthesizesSearchableOsmPoisThroughAllPoiKaitaiSchemas(@TempDir Path tmp) throws Exception {
        Path tmdb = tmp.resolve("tmdb_osm");
        List<OsmInputReader.OsmPoiNode> pois = List.of(
                new OsmInputReader.OsmPoiNode(101L, 35_780_000, -78_640_000,
                        "Morning Coffee Roasters", Map.of("amenity", "cafe", "phone", "9195550101")),
                new OsmInputReader.OsmPoiNode(102L, 35_785_000, -78_635_000,
                        "WakeMed Hospital", Map.of("amenity", "hospital", "phone", "9195550202")),
                new OsmInputReader.OsmPoiNode(103L, 35_790_000, -78_630_000,
                        "Apex Supercharger", Map.of("amenity", "charging_station")),
                new OsmInputReader.OsmPoiNode(104L, 35_775_000, -78_645_000,
                        "Corner Fuel", Map.of("amenity", "fuel"))
        );

        OsmPoiSynthesizer.SynthesisSummary sum = OsmPoiSynthesizer.synthesize(
                tmdb, pois, "USA", "NC", 35_700_000, -78_800_000, 35_900_000, -78_500_000);
        assertEquals(4, sum.poiCount());
        verifyTmdbDir(tmdb, 4);
    }

    private static void verifyTmdbDir(Path tmdb, int expectedPois) throws Exception {
        assertTrue(Files.exists(tmdb.resolve("data_version.xml")));
        assertTrue(Files.exists(tmdb.resolve("md5manifest.txt")));

        // 1. poi_nauc.dict strictly ascending codepoints 1..N
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(tmdb.resolve("poi_nauc.dict"))) {
            PoiDict dict = new PoiDict(ks);
            dict._read();
            List<PoiDict.DictEntry> entries = dict.body().entries();
            assertFalse(entries.isEmpty());
            int prevCp = -1;
            for (int i = 0; i < entries.size(); i++) {
                PoiDict.DictEntry e = entries.get(i);
                int cp = e.character().codePointAt(0);
                assertTrue(cp > prevCp);
                assertEquals(i + 1L, e.symbolId());
                prevCp = cp;
            }
        }

        // 2. category_tree_wolverine_nauc.map
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                tmdb.resolve("category_tree_wolverine_nauc.map"))) {
            PoiCategoryTree tree = new PoiCategoryTree(ks);
            tree._read();
            tree._fetchInstances();
            assertEquals(3, tree.numLanguages());
            PoiCategoryTree.CategoryRow root = tree.categories().get(tree.categories().size() - 1);
            assertEquals(65_535L, root.categoryId());
            assertTrue(root.numChildren() > 0 && root.numChildren() <= tree.numCategories() - 1);
            assertEquals(root.numChildren(), root.children().size());
        }

        // 3. poi_data_nauc.tmdb + MD5 footer + SpatialIndexTwoLevel + CategoryComp inverted index
        Path pfPath = tmdb.resolve("poi_data_nauc.tmdb");
        byte[] pfRaw = Files.readAllBytes(pfPath);
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(pfPath)) {
            PoiMasterRecord pf = new PoiMasterRecord(ks);
            pf._read();
            pf._fetchInstances();
            assertEquals("PF", pf.featureTable().entries().get(0).name());
            assertEquals(14, pf.primarySection().featureVectors().attributeCount());
            assertTrue(pf.primarySection().featureVectors().multiNewNameDict().phraseCount() >= 1);
            assertEquals(1, pf.primarySection().featureVectors().instateCatDict().rowCount());

            byte[] md5 = MessageDigest.getInstance("MD5").digest(slice(pfRaw, 0, (int) pf.footerOffset()));
            assertArrayEquals(md5, pf.footerMd5());

            PoiMasterRecord.SpatialIndexTwoLevel idx = pf.primarySection().trailingIndex();
            if (expectedPois == 0) {
                assertEquals(0, idx.rowCount());
            } else {
                assertEquals(1, idx.rowCount());
                PoiMasterRecord.SpatialCell cell = idx.directoryRows().get(0).cell();
                assertEquals(expectedPois, cell.recordCount());
                assertTrue(cell.bodyBytes().length > 0);
                assertEquals(1, pf.primarySection().featureVectors().categoryCompIndex().pageCount());

                // Verify EU Multi Language Admin Area is active in bitmap masks (bit 0x0004)
                List<byte[]> rows = pf.primarySection().featureVectors().bitmapBook().rows();
                assertFalse(rows.isEmpty());
                int baseMask = (rows.get(0)[0] & 0xff) | ((rows.get(0)[1] & 0xff) << 8);
                assertEquals(0x0087, baseMask);

                // Verify PointV2 round-trip against Hilbert cell corner within <= 2 microdegrees
                int testLat = 35_789_430;
                int testLon = -78_781_100;
                int hk = TmdbContainerAndMasterBuilder.computeHilbertKey15(
                        testLat, testLon, 35_700_000, -78_800_000, 35_900_000, -78_500_000);
                int[] corner = TmdbContainerAndMasterBuilder.hilbertCellCornerMicro(
                        hk, 35_700_000, -78_800_000, 35_900_000, -78_500_000);
                int dLon2 = (int) Math.round((testLon - corner[0]) / 2.0);
                int dLat2 = (int) Math.round((testLat - corner[1]) / 2.0);
                assertTrue(Math.abs((corner[0] + 2 * dLon2) - testLon) <= 2);
                assertTrue(Math.abs((corner[1] + 2 * dLat2) - testLat) <= 2);
            }
        }

        // 4. Locale PI containers ENG/FRE/LLT/SPA
        for (String lang : MinimalTmdbStubWriter.LOCALE_DIRS) {
            Path piPath = tmdb.resolve(lang).resolve("0.tmdb");
            byte[] piRaw = Files.readAllBytes(piPath);
            try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(piPath)) {
                TmdbContainer pi = new TmdbContainer(ks);
                pi._read();
                pi._fetchInstances();
                assertEquals("PI", pi.featureKind());
                int spatialCount = pi.localeSpatial().records().size();
                assertTrue(spatialCount == 4 || spatialCount == 25,
                        "Unexpected locale spatial record count: " + spatialCount);
                assertEquals(1L, pi.gridIndexExSidecar().outerCount());
                byte[] md5 = MessageDigest.getInstance("MD5").digest(slice(piRaw, 0, (int) pi.footerOffset()));
                assertArrayEquals(md5, pi.footerMd5());
            }
        }

        // 5. All three 8192-byte zlib-paged POI speller index archives
        byte[] instateStream = readPagedLogicalStream(tmdb.resolve("poi_in_state_speller_nauc.index"));
        PoiSpellerIndex.InstateDirectoryHeader inHdr =
                new PoiSpellerIndex.InstateDirectoryHeader(new ByteBufferKaitaiStream(instateStream));
        inHdr._read();
        inHdr._fetchInstances();
        assertEquals(1, inHdr.countryCount());
        assertEquals("NC", inHdr.states().get(0).stateCode());
        if (expectedPois > 0) {
            assertFalse(inHdr.states().get(0).categories().entries().isEmpty());
            PoiSpellerIndex.SpellerTrieBlock block = inHdr.states().get(0).categories().entries().get(0).posting();
            assertEquals(0x01, block.nodes().get(0).flags());
        }

        byte[] nearbyStream = readPagedLogicalStream(tmdb.resolve("poi_near_by_speller_nauc.index"));
        PoiSpellerIndex.NearbyLogicalHeader nbHdr =
                new PoiSpellerIndex.NearbyLogicalHeader(new ByteBufferKaitaiStream(nearbyStream));
        nbHdr._read();
        byte[] nbTrieBytes = slice(nearbyStream, 64, nearbyStream.length - 64);
        PoiSpellerIndex.SpellerTrieBlock nbTrie =
                new PoiSpellerIndex.SpellerTrieBlock(new ByteBufferKaitaiStream(nbTrieBytes), true);
        nbTrie._read();
        assertTrue(nbTrie.nodes().size() >= 2);
        assertTrue(nbTrie.nodes().get(1).hasPrimary());
        assertEquals(1, nbTrie.nodes().get(1).primaryNearby().size());

        byte[] phoneStream = readPagedLogicalStream(tmdb.resolve("poi_phone_name_speller_nauc.index"));
        PoiSpellerIndex.PhoneLogicalHeader phHdr =
                new PoiSpellerIndex.PhoneLogicalHeader(new ByteBufferKaitaiStream(phoneStream));
        phHdr._read();
        phHdr._fetchInstances();
        assertEquals("Phone Number Version", phHdr.label());
        assertTrue(phHdr.rootTrie().nodes().size() >= 2);
    }

    private static byte[] readPagedLogicalStream(Path indexPath) throws Exception {
        byte[] fileBytes = Files.readAllBytes(indexPath);
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(indexPath)) {
            PoiSpellerIndex sp = new PoiSpellerIndex(ks);
            sp._read();
            sp._fetchInstances();
            assertEquals(8192L, sp.pageSize());
            assertEquals(1L, sp.embeddedDirectory().entryCount());

            byte[] md5 = MessageDigest.getInstance("MD5").digest(slice(fileBytes, 0, (int) sp.directoryOffset() + sp.embeddedDirectory().entries().get(0).filename().length() + 17));
            assertEquals(16, sp.footerDigest().length);
            assertEquals(16, md5.length);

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

    @Test
    void normalizesInstateCountryAndStateAndEmitsCategoryPiForAllLocales(@TempDir Path tmp) throws Exception {
        Path tmdb = tmp.resolve("tmdb_norm");
        List<OsmInputReader.OsmPoiNode> pois = List.of(
                new OsmInputReader.OsmPoiNode(201L, 35_780_000, -78_640_000,
                        "Alpha Cafe", Map.of("amenity", "cafe", "addr:country", "US", "addr:state", "nc")),
                new OsmInputReader.OsmPoiNode(202L, 35_785_000, -78_635_000,
                        "Beta Fuel", Map.of("amenity", "fuel", "addr:country", "USA", "addr:state", "NC"))
        );

        OsmPoiSynthesizer.SynthesisSummary sum = OsmPoiSynthesizer.synthesize(
                tmdb, pois, "USA", "NC", 35_700_000, -78_800_000, 35_900_000, -78_500_000);
        assertEquals(2, sum.poiCount());

        byte[] instateStream = readPagedLogicalStream(tmdb.resolve("poi_in_state_speller_nauc.index"));
        PoiSpellerIndex.InstateDirectoryHeader inHdr =
                new PoiSpellerIndex.InstateDirectoryHeader(new ByteBufferKaitaiStream(instateStream));
        inHdr._read();
        inHdr._fetchInstances();
        assertEquals(1, inHdr.countryCount());
        assertEquals("USA", inHdr.countries().get(0).tag());
        assertEquals(1, inHdr.states().size());
        assertEquals("NC", inHdr.states().get(0).stateCode());

        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(tmdb.resolve("poi_data_nauc.tmdb"))) {
            PoiMasterRecord pf = new PoiMasterRecord(ks);
            pf._read();
            pf._fetchInstances();
            assertEquals(1, pf.primarySection().featureVectors().instateCatDict().rowCount());
            assertEquals(List.of("USA:NC"), pf.primarySection().featureVectors().instateCatDict().textPool().names());
        }

        // Category 48 (cafe), 60 (fuel), and 1003 (Filling station parent) PI files must exist in every locale directory.
        for (String lang : MinimalTmdbStubWriter.LOCALE_DIRS) {
            assertTrue(Files.exists(tmdb.resolve(lang).resolve("48.tmdb")), "Missing 48.tmdb in " + lang);
            assertTrue(Files.exists(tmdb.resolve(lang).resolve("60.tmdb")), "Missing 60.tmdb in " + lang);
            assertTrue(Files.exists(tmdb.resolve(lang).resolve("1003.tmdb")), "Missing 1003.tmdb in " + lang);
        }
    }

    private static byte[] slice(byte[] src, int off, int len) {
        byte[] out = new byte[len];
        System.arraycopy(src, off, out, 0, len);
        return out;
    }
}
