package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests across all 35 --read-write Java Kaitai Struct classes
 * generated from schemas/*.ksy, verifying both golden-donor decoding and
 * Kaitai Serialization (round-trip and from-scratch construction).
 */
class KaitaiSchemasTest {

    private static final Path RESEARCH_ROOT = Path.of("/home/cavenderbi/cerf/build/research");
    private static final Path BIN_ROW = RESEARCH_ROOT.resolve("nav-probe-run/nav-software-AG/data/Bin(ROW)");
    private static final List<String> CARDS = List.of(
            "nav-a4-card", "nav-a12-card", "nav-f11-card", "nav-k8-card"
    );
    private static final int SAMPLE_LIMIT = Integer.getInteger("kaitai.sample.limit", 250);

    @FunctionalInterface
    interface ReaderFactory<T extends KaitaiStruct.ReadWrite> {
        T create(KaitaiStream io);
    }

    @FunctionalInterface
    interface CheckedConsumer<T> {
        void accept(T value) throws Exception;
    }

    private static KaitaiStream openFileStream(Path path) throws IOException {
        if (Files.size(path) >= 512L * 1024 * 1024) {
            return new ChunkedMmapKaitaiStream(path);
        }
        return new ByteBufferKaitaiStream(path.toString());
    }

    private static <T extends KaitaiStruct.ReadWrite> T parseBytes(byte[] raw, ReaderFactory<T> factory) {
        T obj = factory.create(new ByteBufferKaitaiStream(raw));
        obj._read();
        return obj;
    }

    private static <T extends KaitaiStruct.ReadWrite> T parseFile(Path path, ReaderFactory<T> factory) throws IOException {
        T obj = factory.create(openFileStream(path));
        obj._read();
        return obj;
    }

    private static <T extends KaitaiStruct.ReadWrite> void parseAndVerifyFile(
            Path path, ReaderFactory<T> factory, CheckedConsumer<T> verifier) throws Exception {
        try (KaitaiStream io = openFileStream(path)) {
            T obj = factory.create(io);
            obj._read();
            verifier.accept(obj);
        }
    }

    private static <T extends KaitaiStruct.ReadWrite> byte[] serializeRoundTrip(byte[] raw, ReaderFactory<T> factory) {
        T obj = factory.create(new ByteBufferKaitaiStream(raw));
        obj._read();
        obj._fetchInstances();
        obj._check();
        ByteBufferKaitaiStream out = new ByteBufferKaitaiStream(raw.length);
        obj._write(out);
        return out.toByteArray();
    }

    private static byte[] inflateZlib(byte[] compressed) throws DataFormatException {
        Inflater inflater = new Inflater();
        inflater.setInput(compressed);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        while (!inflater.finished()) {
            int n = inflater.inflate(buf);
            if (n == 0) {
                if (inflater.needsInput() || inflater.needsDictionary()) {
                    break;
                }
            } else {
                baos.write(buf, 0, n);
            }
        }
        inflater.end();
        return baos.toByteArray();
    }

    private static byte[] readFileSlice(Path path, long offset, int length) throws IOException {
        try (var ch = Files.newByteChannel(path)) {
            ch.position(offset);
            ByteBuffer bb = ByteBuffer.allocate(length);
            while (bb.hasRemaining()) {
                if (ch.read(bb) < 0) {
                    break;
                }
            }
            return Arrays.copyOf(bb.array(), bb.position());
        }
    }

    private static List<Path> sortedGlob(Path dir, String glob) throws IOException {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, glob)) {
            for (Path p : ds) {
                out.add(p);
            }
        }
        out.sort(Comparator.comparing(Path::getFileName));
        return out;
    }

    @Test
    void testVarintsAndRoundTrip() {
        record Vector(byte[] raw, int want) {}
        List<Vector> unsignedVectors = List.of(
                new Vector(new byte[]{(byte) 0x80}, 0),
                new Vector(new byte[]{(byte) 0xff}, 127),
                new Vector(new byte[]{0x01, (byte) 0x80}, 128),
                new Vector(new byte[]{0x00, (byte) 0x80}, 0),
                new Vector(new byte[]{0x01, 0x02, (byte) 0x83}, (1 << 14) | (2 << 7) | 3)
        );
        for (Vector v : unsignedVectors) {
            Bigend128U obj = parseBytes(v.raw(), Bigend128U::new);
            assertEquals(v.want(), obj.value());
            assertArrayEquals(v.raw(), serializeRoundTrip(v.raw(), Bigend128U::new));
        }

        List<Vector> signedVectors = List.of(
                new Vector(new byte[]{(byte) 0x80}, 0),
                new Vector(new byte[]{(byte) 0xbf}, 63),
                new Vector(new byte[]{(byte) 0xc1}, -1),
                new Vector(new byte[]{(byte) 0xff}, -63),
                new Vector(new byte[]{0x01, (byte) 0x80}, 128),
                new Vector(new byte[]{0x41, (byte) 0x80}, -128),
                new Vector(new byte[]{0x40, 0x01, (byte) 0x85}, -(128 + 5))
        );
        for (Vector v : signedVectors) {
            Bigend128S obj = parseBytes(v.raw(), Bigend128S::new);
            assertEquals(v.want(), obj.value());
            assertArrayEquals(v.raw(), serializeRoundTrip(v.raw(), Bigend128S::new));
        }
    }

    @Test
    void testCompiledMmdV2IfPresent() throws IOException {
        Path compiled = RESEARCH_ROOT.resolve("osm-minimaps/compiled-final/D1_L14_0.mmd");
        if (!Files.exists(compiled)) {
            return;
        }
        MinimapMmd mmd = parseFile(compiled, MinimapMmd::new);
        assertEquals(mmd.totalNodes(), mmd.allNodes().size());
    }

    @Test
    void testCardsAllSchemas() throws Exception {
        Set<String> validSectionTypes = Set.of("R", "L", "A", "P", "T");

        for (String card : CARDS) {
            Path cardRoot = RESEARCH_ROOT.resolve(card).resolve("NO NAME");
            if (!Files.exists(cardRoot)) {
                continue;
            }
            Path dataDir = cardRoot.resolve("Data");

            // Minimap
            Path mmDir = dataDir.resolve("minimap");
            if (Files.isDirectory(mmDir)) {
                for (Path p : sortedGlob(mmDir, "*.mmd")) {
                    parseAndVerifyFile(p, MinimapMmd::new, mmd -> {
                        assertEquals("nav-f11-card".equals(card), mmd.isV2());
                        assertEquals(mmd.residentNodes(), mmd.residentDirectory().size());
                        int cnt = 0;
                        for (MinimapMmd.NodeEntry n : mmd.allNodes()) {
                            if (n.isBranch() || n.span() == 0) {
                                continue;
                            }
                            for (MinimapMmd.SectionDescriptor d : n.leaf().descriptors()) {
                                MinimapMmd.SectionRecord rec = d.body();
                                assertTrue(validSectionTypes.contains(rec.metadata().sectionType()));
                                if (rec.geometry() != null) {
                                    assertEquals(rec.geometry().coordCount(), rec.geometry().deltasBlock().deltas().size());
                                }
                            }
                            if (++cnt >= 5) {
                                break;
                            }
                        }
                    });
                }
            }

            // Lmore core
            Path lmoreDir = dataDir.resolve("lmore_data");
            LmoreTables tables = parseFile(lmoreDir.resolve("tables.binary"), LmoreTables::new);
            assertEquals(5, tables.tables().size());

            LmoreCommonData cd = parseFile(lmoreDir.resolve("common_data.binary"), LmoreCommonData::new);
            assertEquals(10, cd.sectionHeaders().size());
            assertEquals(cd.sectionHeaders().get(1).count(), cd.section1Raw().records().size());
            cd.section0Raw().records().get(0).rule().utcOffsetMin();
            if (!cd.section1Raw().records().isEmpty()) {
                cd.section1Raw().records().get(0).tree();
            }
            cd.section2Raw().records().get(0).entry();
            if (!cd.section9Raw().entries().isEmpty()) {
                cd.section9Raw().entries().get(0).classWord();
            }

            byte[] idxBytes = Files.readAllBytes(lmoreDir.resolve("second_index.binary"));
            LmoreSecondIndex idx = parseBytes(idxBytes, LmoreSecondIndex::new);
            assertEquals(idxBytes.length / 32, idx.records().size());

            Map<Integer, Integer> famChecked = new HashMap<>();
            for (LmoreSecondIndex.IndexRecord rec : idx.records()) {
                if (rec.dataLength() == 0) {
                    continue;
                }
                int fam = rec.family();
                if (famChecked.getOrDefault(fam, 0) >= 20) {
                    continue;
                }
                Path dataBin = lmoreDir.resolve("data.binary" + fam);
                byte[] slice = readFileSlice(dataBin, rec.dataOffset(), (int) rec.dataLength());
                LmoreDataShard shard = parseBytes(slice, io -> new LmoreDataShard(io, fam != 0));
                assertEquals(shard.count(), shard.subrecords().size());
                if (!shard.subrecords().isEmpty()) {
                    LmoreDataShard.NodeRecord node = shard.subrecords().get(0).node();
                    assertEquals(node.totalEdges(), node.ownedBodies().size());
                    assertFalse(node.flagBit6() && node.flagBit7());
                    if (node.budgetBytes() != null) {
                        node.budgetBytes().level0Backward();
                    }
                    node.incidentRefs().size();
                }
                famChecked.merge(fam, 1, Integer::sum);
            }

            // Shapes points
            int spChecked = 0;
            Path spPath = lmoreDir.resolve("shapes_points.binary");
            List<LmoreSecondIndex.IndexRecord> records = idx.records();
            for (int recId = 0; recId < records.size(); recId++) {
                LmoreSecondIndex.IndexRecord rec = records.get(recId);
                if (rec.shapesLength() == 0) {
                    continue;
                }
                byte[] ext = readFileSlice(spPath, rec.shapesOffset(), (int) rec.shapesLength());
                LmoreShapesPoints sp = parseBytes(ext, LmoreShapesPoints::new);
                ByteBufferKaitaiStream cs = new ByteBufferKaitaiStream(sp.chunksRaw());
                while (!cs.isEof()) {
                    LmoreShapesPoints.ChunkHeader hdr = new LmoreShapesPoints.ChunkHeader(cs);
                    hdr._read();
                    long key = recId + (hdr.hasDelta() ? hdr.delta().value() : 0);
                    boolean tagNz = key >= 0 && key < records.size() && records.get((int) key).family() != 0;
                    LmoreShapesPoints.ChunkBody body = new LmoreShapesPoints.ChunkBody(cs, hdr.typeByte(), tagNz);
                    body._read();
                    assertNotNull(body.points());
                }
                assertEquals(sp.chunksRaw().length, cs.pos());
                if (++spChecked >= SAMPLE_LIMIT) {
                    break;
                }
            }
            assertTrue(spChecked > 0);

            // Shapes attribute
            int saChecked = 0;
            Path saPath = lmoreDir.resolve("shapes_attribute.binary");
            for (LmoreSecondIndex.IndexRecord rec : records) {
                if (rec.attrLength() == 0) {
                    continue;
                }
                byte[] ext = readFileSlice(saPath, rec.attrOffset(), (int) rec.attrLength());
                LmoreShapesAttributeZlib sa = parseBytes(ext, LmoreShapesAttributeZlib::new);
                assertTrue(sa.body().timeRuleIndex() >= 0);
                if (++saChecked >= SAMPLE_LIMIT) {
                    break;
                }
            }
            assertTrue(saChecked > 0);

            // Cached shape point
            byte[] csp = readFileSlice(lmoreDir.resolve("cached_shape_point.binary"), 0, 32768);
            int pos = 0;
            int cspCnt = 0;
            while (cspCnt < 100 && pos + 4 <= csp.length) {
                int slen = ByteBuffer.wrap(csp, pos, 2).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xffff;
                if (pos + 4 + slen > csp.length) {
                    break;
                }
                byte[] slice = Arrays.copyOfRange(csp, pos, pos + 4 + slen);
                LmoreCachedShapePoint obj = parseBytes(slice, LmoreCachedShapePoint::new);
                assertEquals(obj.pointCount(), obj.stream().deltas().size());
                pos += 4 + slen;
                cspCnt++;
            }
            assertTrue(cspCnt > 0);

            // Shortcuts index
            LmoreShortcutsIndex si = parseFile(lmoreDir.resolve("shortcuts_index.binary"), LmoreShortcutsIndex::new);
            assertEquals(si.sectionCount(), si.sections().size());
            int siLimit = Math.min(10, si.sections().size());
            for (int i = 0; i < siLimit; i++) {
                LmoreShortcutsIndex.SectionBody body = si.sections().get(i).body();
                assertNotNull(inflateZlib(body.zlibRowPayload()));
                assertEquals(body.rowCount().value(), body.rowTableData().rows().size());
            }

            // Shortcuts stream
            byte[] scBuf = readFileSlice(lmoreDir.resolve("shortcuts.binary"), 0, 4096);
            ByteBufferKaitaiStream scStream = new ByteBufferKaitaiStream(scBuf);
            int scCnt = 0;
            while (scCnt < 25 && !scStream.isEof()) {
                LmoreShortcutsStream st = new LmoreShortcutsStream(scStream);
                st._read();
                assertEquals(st.stepCount().value(), st.steps().size());
                scCnt++;
            }
            assertTrue(scCnt > 0);

            // ADAS
            LmoreAdas adas = parseFile(lmoreDir.resolve("adas.binary"), LmoreAdas::new);
            int adasCheck = (int) Math.min(200, adas.recordCount());
            for (int i = 0; i < adasCheck; i++) {
                var b = adas.records().get(i).body();
                assertEquals(b.forwardLanes() + b.reverseLanes(), b.totalLanes());
            }

            // SdCard.key
            Path sdkPath = cardRoot.resolve("SdCard.key");
            if (Files.exists(sdkPath)) {
                SdcardKey key = parseFile(sdkPath, SdcardKey::new);
                assertEquals(256, key.rsa2048Ciphertext().length);
            }

            // Junction packages
            for (Path pkgPath : sortedGlob(dataDir.resolve("junction"), "*.pkg")) {
                JunctionPkg pkg = parseFile(pkgPath, JunctionPkg::new);
                assertTrue(pkg.isPk() || pkg.isGk());
                if (pkg.isEjv()) {
                    assertFalse(pkg.directory().ejvRecords().isEmpty());
                } else if (pkg.isSar()) {
                    assertFalse(pkg.directory().sarRecords().isEmpty());
                } else {
                    assertFalse(pkg.directory().gjvRecords().isEmpty());
                }
            }

            // Shortcut weight
            Path swDir = dataDir.resolve("shortcut_weight");
            if (Files.isDirectory(swDir)) {
                for (Path wp : sortedGlob(swDir, "*_weight.binary")) {
                    assertEquals(0, Files.size(wp) % 2);
                    byte[] sample = readFileSlice(wp, 0, 4096);
                    ShortcutWeight w = parseBytes(sample, ShortcutWeight::new);
                    assertEquals(sample.length / 2, w.entries().size());
                }
            }

            // ac.bin
            AcBin ac = parseFile(dataDir.resolve("ac/ac.bin"), AcBin::new);
            assertEquals(ac.header().sectionCount(), ac.sectionTable().size());
            assertTrue(ac.sectionTable().get(0).body().hasValidTerminal());

            // Landmark
            Path ldir = Files.isDirectory(dataDir.resolve("Landmark"))
                    ? dataDir.resolve("Landmark")
                    : dataDir.resolve("landmark");
            if (Files.isDirectory(ldir)) {
                LandmarkIdx li = parseFile(ldir.resolve("landmark.idx"), LandmarkIdx::new);
                assertEquals(li.header().level1Count(), li.level1().size());
                assertEquals(li.header().leafCount(), li.level4().size());
                Path lmod = ldir.resolve("landmark.mod");
                int leafLimit = Math.min(25, li.level4().size());
                for (int i = 0; i < leafLimit; i++) {
                    LandmarkIdx.LeafRecord leaf = li.level4().get(i);
                    byte[] recBytes = readFileSlice(lmod, leaf.modOffset(), (int) leaf.modLength());
                    LandmarkMod.ModelRecord mr = parseBytes(recBytes, LandmarkMod.ModelRecord::new);
                    assertFalse(mr.payload().fields().isEmpty());
                }
            }

            // TMDB / Speller / Dict / Category tree / Master record
            Path tdir = dataDir.resolve("tmdb");
            if (Files.isDirectory(tdir)) {
                for (Path dp : sortedGlob(tdir, "*.dict")) {
                    PoiDict dict = parseFile(dp, PoiDict::new);
                    assertFalse(dict.body().entries().isEmpty());
                }
                for (Path mp : sortedGlob(tdir, "category_tree_wolverine_*.map")) {
                    PoiCategoryTree ct = parseFile(mp, PoiCategoryTree::new);
                    assertEquals(ct.numCategories(), ct.categories().size());
                    assertEquals(ct.numLanguages(), ct.languages().size());
                }
                for (Path ip : sortedGlob(tdir, "*.index")) {
                    PoiSpellerIndex spi = parseFile(ip, PoiSpellerIndex::new);
                    assertEquals(spi.pageCount(), spi.pages().size());
                }
                List<Path> tmdbSample = new ArrayList<>();
                List<Path> topTmdb = sortedGlob(tdir, "*.tmdb");
                if (!topTmdb.isEmpty()) {
                    tmdbSample.add(topTmdb.get(0));
                }
                Path engDir = tdir.resolve("ENG");
                if (Files.isDirectory(engDir)) {
                    List<Path> engTmdb = sortedGlob(engDir, "*.tmdb");
                    tmdbSample.addAll(engTmdb.subList(0, Math.min(2, engTmdb.size())));
                }
                for (Path tp : tmdbSample) {
                    TmdbContainer tc = parseFile(tp, TmdbContainer::new);
                    assertEquals(Files.size(tp) - 16, tc.footerOffset());
                    if (tp.getFileName().toString().startsWith("poi_data_")) {
                        PoiMasterRecord pm = parseFile(tp, PoiMasterRecord::new);
                        assertFalse(pm.featureTable().entries().isEmpty());
                        PoiMasterRecord.FeatureVectorHeader fv = pm.primarySection().featureVectors();
                        if ("nav-f11-card".equals(card)) {
                            assertTrue(fv.isEu());
                        }
                        assertNotNull(fv.actualAddressDict());
                        assertNotNull(fv.entryRoadDict());
                        assertTrue(fv.instateCatDict().rowCount() > 0);
                        assertEquals(4095, fv.instateCatIndex().maxBatchBytes());
                        PoiMasterRecord.InvertedIndex ccIdx = fv.categoryCompIndex();
                        if (ccIdx != null) {
                            assertEquals(4095, ccIdx.maxBatchBytes());
                        }
                    }
                }
            }

            // Traffic
            Path trDir = dataDir.resolve("traffic_data");
            for (Path scp : sortedGlob(trDir, "compiler-*.tmdb")) {
                TrafficSc sc = parseFile(scp, TrafficSc::new);
                assertFalse(sc.featureTable().entries().isEmpty());
            }
            TrafficTmc tmc = parseFile(trDir.resolve("tmcid_location_info.binary"), TrafficTmc::new);
            assertTrue(tmc.index().tableCount() > 0);
            TrafficPattern pat = parseFile(trDir.resolve("global_edge_pattern.binary"), TrafficPattern::new);
            assertTrue(pat.tileCount() > 0);
            TrafficEvent te = parseFile(trDir.resolve("event_info.binary"), TrafficEvent::new);
            assertEquals(2048, te.eventWords().size());
            if (te.languageCount() > 0) {
                assertFalse(te.languages().get(0).body().strings().isEmpty());
            }
            Path suppPath = trDir.resolve("supp_info.binary");
            if (Files.exists(suppPath)) {
                TrafficSupp ts = parseFile(suppPath, TrafficSupp::new);
                assertTrue(ts.languageCount() > 0);
                assertFalse(ts.languages().get(0).body().strings().isEmpty());
            }
            Path provPath = trDir.resolve("TMCProvider.bin");
            if (Files.exists(provPath)) {
                TmcProvider pv = parseFile(provPath, TmcProvider::new);
                assertEquals(Files.size(provPath) / 128L, pv.blockCount().longValue());
            }
        }
    }

    @Test
    void testBinRowSpritesAndInstateSpeller() throws IOException {
        List<Path> michelinPaths = List.of(
                BIN_ROW.resolve("MyGlobal/config/backend_config/eu/eu_michelin.desc"),
                BIN_ROW.resolve("MyGlobal/config/backend_config/eu_tur/eu_michelin.desc"),
                BIN_ROW.resolve("MyEarly/Config/area_config/eu/eu_michelin.desc"),
                RESEARCH_ROOT.resolve("nav-f11-card/NO NAME/Data/tmdb/eu_michelin.desc")
        );
        for (Path mp : michelinPaths) {
            EuMichelinDesc em = parseFile(mp, EuMichelinDesc::new);
            assertEquals(3, em.sec1().numParents());
            assertTrue(em.sec2().numIcons() > 0);
        }

        PinpointBin pb = parseFile(BIN_ROW.resolve("MyGlobal/config/backend_config/cn/pinpoint.bin"), PinpointBin::new);
        assertEquals(49361, pb.recordCount());

        for (Map.Entry<String, Long> e : Map.of(
                "MyGlobal/resource_plugin.bin", 14L,
                "MyEarly/resource_plugin.bin", 27L
        ).entrySet()) {
            ResourcePlugin rp = parseFile(BIN_ROW.resolve(e.getKey()), ResourcePlugin::new);
            assertEquals(17, rp.header().magic());
            assertEquals(e.getValue(), rp.header().numEntries());
            for (ResourcePlugin.ResourceEntry ent : rp.entries()) {
                if (ent.isNestedPkg()) {
                    assertEquals(17, ent.nestedPkg().header().magic());
                }
                if (ent.isSpriteAtlas()) {
                    assertTrue(ent.spriteAtlas().atlas().header().numSections() > 0);
                }
            }
        }

        Map<Path, Integer> atlasExpectations = Map.of(
                RESEARCH_ROOT.resolve("nav-a12-card/NO NAME/Data/Images/combined_poi_icons.png"), 1143,
                RESEARCH_ROOT.resolve("nav-f11-card/NO NAME/Data/Images/combined_poi_icons.png"), 1134,
                RESEARCH_ROOT.resolve("nav-k8-card/NO NAME/Data/Images/combined_poi_icons.png"), 194,
                BIN_ROW.resolve("MyGlobal/ogl_map_engine_resources/combined_poi_icon_eu.png"), 881
        );
        for (Map.Entry<Path, Integer> e : atlasExpectations.entrySet()) {
            PoiSpriteAtlas pa = parseFile(e.getKey(), PoiSpriteAtlas::new);
            int total = pa.atlas().sections().stream()
                    .mapToInt(s -> s.records().items().size())
                    .sum();
            assertEquals(e.getValue(), total);
        }

        Path k8Instate = RESEARCH_ROOT.resolve("nav-k8-card/NO NAME/Data/tmdb/poi_in_state_speller_anz.index");
        PoiSpellerIndex spi = parseFile(k8Instate, PoiSpellerIndex::new);
        ByteArrayOutputStream combined = new ByteArrayOutputStream();
        for (PoiSpellerIndex.PageSlice pg : spi.pages()) {
            combined.writeBytes(pg.decompressedBytes());
        }
        byte[] rawStream = Arrays.copyOf(combined.toByteArray(), (int) spi.streamLength());
        PoiSpellerIndex.InstateDirectoryHeader hdr = parseBytes(rawStream, PoiSpellerIndex.InstateDirectoryHeader::new);
        PoiSpellerIndex.InstateCategoryEntry cat0 = hdr.states().get(0).categories().entries().get(0);
        assertFalse(cat0.posting().nodes().isEmpty());

        Path f11Instate = RESEARCH_ROOT.resolve("nav-f11-card/NO NAME/Data/tmdb/poi_in_state_speller_eu.index");
        PoiSpellerIndex f11Spi = parseFile(f11Instate, PoiSpellerIndex::new);
        ByteArrayOutputStream f11Prefix = new ByteArrayOutputStream();
        int prefixPages = Math.min(128, f11Spi.pages().size());
        for (int i = 0; i < prefixPages; i++) {
            f11Prefix.writeBytes(f11Spi.pages().get(i).decompressedBytes());
        }
        PoiSpellerIndex.InstateDirectoryHeader f11Hdr = parseBytes(f11Prefix.toByteArray(), PoiSpellerIndex.InstateDirectoryHeader::new);
        assertEquals(546, f11Hdr.states().size());
        assertFalse(f11Hdr.states().get(0).categories().entries().get(0).posting().nodes().isEmpty());
    }

    @Test
    void testByteExactRoundTripSerialization() throws IOException {
        Path a4Data = RESEARCH_ROOT.resolve("nav-a4-card/NO NAME/Data");
        Path a12Data = RESEARCH_ROOT.resolve("nav-a12-card/NO NAME/Data");
        Path k8Data = RESEARCH_ROOT.resolve("nav-k8-card/NO NAME/Data");

        // 1. cn/pinpoint.bin (987,220 bytes, 49,361 records)
        byte[] pbBytes = Files.readAllBytes(BIN_ROW.resolve("MyGlobal/config/backend_config/cn/pinpoint.bin"));
        assertArrayEquals(pbBytes, serializeRoundTrip(pbBytes, PinpointBin::new));

        // 2. All 3 eu_michelin.desc variants (byte-exact including sub-streams and padding)
        for (Path mp : List.of(
                BIN_ROW.resolve("MyGlobal/config/backend_config/eu/eu_michelin.desc"),
                BIN_ROW.resolve("MyGlobal/config/backend_config/eu_tur/eu_michelin.desc"),
                BIN_ROW.resolve("MyEarly/Config/area_config/eu/eu_michelin.desc")
        )) {
            byte[] emBytes = Files.readAllBytes(mp);
            assertArrayEquals(emBytes, serializeRoundTrip(emBytes, EuMichelinDesc::new));
        }

        // 3. Traffic strings & provider RSA blocks
        byte[] teBytes = Files.readAllBytes(a12Data.resolve("traffic_data/event_info.binary"));
        assertArrayEquals(teBytes, serializeRoundTrip(teBytes, TrafficEvent::new));

        byte[] tsBytes = Files.readAllBytes(k8Data.resolve("traffic_data/supp_info.binary"));
        assertArrayEquals(tsBytes, serializeRoundTrip(tsBytes, TrafficSupp::new));

        byte[] pvBytes = Files.readAllBytes(k8Data.resolve("traffic_data/TMCProvider.bin"));
        assertArrayEquals(pvBytes, serializeRoundTrip(pvBytes, TmcProvider::new));

        // 4. Lmore tables, second_index slice, ADAS, cached shape point
        byte[] tblBytes = Files.readAllBytes(a4Data.resolve("lmore_data/tables.binary"));
        assertArrayEquals(tblBytes, serializeRoundTrip(tblBytes, LmoreTables::new));

        byte[] secIdxSlice = readFileSlice(a4Data.resolve("lmore_data/second_index.binary"), 0, 64 * 32);
        assertArrayEquals(secIdxSlice, serializeRoundTrip(secIdxSlice, LmoreSecondIndex::new));

        byte[] adasBytes = Files.readAllBytes(a4Data.resolve("lmore_data/adas.binary"));
        assertArrayEquals(adasBytes, serializeRoundTrip(adasBytes, LmoreAdas::new));

        byte[] cspHdr = readFileSlice(a4Data.resolve("lmore_data/cached_shape_point.binary"), 0, 2);
        int cspLen = ByteBuffer.wrap(cspHdr).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xffff;
        byte[] cspRec = readFileSlice(a4Data.resolve("lmore_data/cached_shape_point.binary"), 0, 4 + cspLen);
        assertArrayEquals(cspRec, serializeRoundTrip(cspRec, LmoreCachedShapePoint::new));

        // 5. SdCard.key & shortcut_weight slice
        byte[] sdkBytes = Files.readAllBytes(RESEARCH_ROOT.resolve("nav-a4-card/NO NAME/SdCard.key"));
        assertArrayEquals(sdkBytes, serializeRoundTrip(sdkBytes, SdcardKey::new));

        byte[] swSlice = readFileSlice(sortedGlob(a4Data.resolve("shortcut_weight"), "*_weight.binary").get(0), 0, 4096);
        assertArrayEquals(swSlice, serializeRoundTrip(swSlice, ShortcutWeight::new));

        // 6. ResourcePlugin package container (14 entries incl. nested pkgs & PNGs)
        byte[] rpBytes = Files.readAllBytes(BIN_ROW.resolve("MyGlobal/resource_plugin.bin"));
        assertArrayEquals(rpBytes, serializeRoundTrip(rpBytes, ResourcePlugin::new));

        // 7. Zlib-wrapped shapes_attribute round-trip: re-serialized bytes decode identically
        byte[] idxBytes = Files.readAllBytes(a4Data.resolve("lmore_data/second_index.binary"));
        LmoreSecondIndex idx = parseBytes(idxBytes, LmoreSecondIndex::new);
        LmoreSecondIndex.IndexRecord attrRec = idx.records().stream()
                .filter(r -> r.attrLength() > 0)
                .findFirst()
                .orElseThrow();
        byte[] attrExt = readFileSlice(a4Data.resolve("lmore_data/shapes_attribute.binary"),
                attrRec.attrOffset(), (int) attrRec.attrLength());
        LmoreShapesAttributeZlib origAttr = parseBytes(attrExt, LmoreShapesAttributeZlib::new);
        origAttr._fetchInstances();
        origAttr.body()._check();
        ByteBufferKaitaiStream rawBodyOut = new ByteBufferKaitaiStream(origAttr.body_InnerSize());
        origAttr.body()._write(rawBodyOut);
        int compSize = KaitaiStream.unprocessZlib(rawBodyOut.toByteArray()).length;
        origAttr._check();
        ByteBufferKaitaiStream attrOut = new ByteBufferKaitaiStream(compSize);
        origAttr._write(attrOut);
        byte[] encodedZlib = attrOut.toByteArray();
        LmoreShapesAttributeZlib reParsedAttr = parseBytes(encodedZlib, LmoreShapesAttributeZlib::new);
        assertArrayEquals(origAttr._raw_body(), reParsedAttr._raw_body());
        assertEquals(origAttr.body().timeRuleIndex(), reParsedAttr.body().timeRuleIndex());

        // 8. MinimapMmd v0.91 round-trip write -> re-read consistency check
        Path smallestMmd = sortedGlob(a4Data.resolve("minimap"), "*.mmd").stream()
                .min(Comparator.comparingLong(p -> {
                    try {
                        return Files.size(p);
                    } catch (IOException e) {
                        return Long.MAX_VALUE;
                    }
                }))
                .orElseThrow();
        byte[] mmdBytes = Files.readAllBytes(smallestMmd);
        byte[] mmdRoundTrip = serializeRoundTrip(mmdBytes, MinimapMmd::new);
        assertArrayEquals(mmdBytes, mmdRoundTrip);
    }

    @Test
    void testConstructFromScratchSerialization() {
        PinpointBin pb = new PinpointBin();

        PinpointBin.PinpointRecord interior = new PinpointBin.PinpointRecord(null, pb, pb);
        interior.setMinLatE5(3700000);
        interior.setMinLonE5(-12250000);
        interior.setMaxLatE5(3701000);
        interior.setMaxLonE5(-12249000);
        interior.setFlag(1L);
        interior._check();

        PinpointBin.PinpointRecord border = new PinpointBin.PinpointRecord(null, pb, pb);
        border.setMinLatE5(3701000);
        border.setMinLonE5(-12250000);
        border.setMaxLatE5(3702000);
        border.setMaxLonE5(-12249000);
        border.setFlag(0L);
        border._check();

        pb.setRecords(List.of(interior, border));
        pb._check();

        ByteBufferKaitaiStream out = new ByteBufferKaitaiStream(40L);
        pb._write(out);
        byte[] encoded = out.toByteArray();
        assertEquals(40, encoded.length);

        PinpointBin parsed = parseBytes(encoded, PinpointBin::new);
        assertEquals(2, parsed.recordCount());
        assertTrue(parsed.records().get(0).isInterior());
        assertFalse(parsed.records().get(0).isBorder());
        assertTrue(parsed.records().get(1).isBorder());
        assertEquals(-12250000, parsed.records().get(0).minLonE5());
        assertEquals(3702000, parsed.records().get(1).maxLatE5());
    }
}
