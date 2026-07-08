package org.opensyncmaps.compiler.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.Inflater;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.mmd.MinimapCompiler;
import org.opensyncmaps.kaitai.AcBin;
import org.opensyncmaps.kaitai.LmoreCommonData;
import org.opensyncmaps.kaitai.LmoreDataShard;
import org.opensyncmaps.kaitai.LmoreSecondIndex;
import org.opensyncmaps.kaitai.LmoreShapesAttribute;
import org.opensyncmaps.kaitai.LmoreShapesPoints;
import org.opensyncmaps.kaitai.LmoreTables;
import org.opensyncmaps.kaitai.MinimapMmd;
import org.opensyncmaps.kaitai.PoiCategoryTree;
import org.opensyncmaps.kaitai.PoiDict;
import org.opensyncmaps.kaitai.PoiMasterRecord;
import org.opensyncmaps.kaitai.PoiSpellerIndex;
import org.opensyncmaps.kaitai.SdcardKey;
import org.opensyncmaps.kaitai.TmdbContainer;

class WakeCardCompilerTest {
    private static final Path DEARBORN_OSM =
            Path.of("/home/cavenderbi/cerf/build/research/osm-minimaps/dearborn.osm");
    private static final Path WAKE_PBF =
            Path.of("/home/cavenderbi/cerf/build/research/wake-routing/wake-county.osm.pbf");
    private static final Path WAKE_GEOJSON =
            Path.of("/home/cavenderbi/cerf/build/research/wake-routing/wake-county.osm.geojson");

    @Test
    void compilesFullCardFromDearbornXmlAndValidatesAllKaitaiSchemas(@TempDir Path tmp) throws Exception {
        if (!Files.exists(DEARBORN_OSM)) {
            return;
        }
        CardCompilerPipeline.CompileConfig cfg = new CardCompilerPipeline.CompileConfig();
        cfg.osmInput = DEARBORN_OSM;
        cfg.outputCardRoot = tmp.resolve("dearborn_card");
        cfg.defaultState = "MI";
        cfg.defaultCounty = "Wayne";
        cfg.defaultCity = "Dearborn";

        CardCompilerPipeline.CompileSummary sum = CardCompilerPipeline.compile(cfg);
        assertTrue(sum.secondIndexRecords() > 10);
        assertTrue(sum.roadSegments() > 100);
        assertTrue(sum.acStreets() > 10);
        assertCardOutputValid(cfg.outputCardRoot, sum.secondIndexRecords(), true);
    }

    @Test
    void compilesFullWakeCountyCardFromPbfAndValidatesSchemas(@TempDir Path tmp) throws Exception {
        if (!Files.exists(WAKE_PBF) || !Files.exists(WAKE_GEOJSON)) {
            return;
        }
        CardCompilerPipeline.CompileConfig cfg = new CardCompilerPipeline.CompileConfig();
        cfg.osmInput = WAKE_PBF;
        cfg.clipGeoJson = WAKE_GEOJSON;
        cfg.outputCardRoot = tmp.resolve("wake_card");
        cfg.defaultState = "NC";
        cfg.defaultCounty = "Wake";
        cfg.defaultCity = "Raleigh";

        CardCompilerPipeline.CompileSummary sum = CardCompilerPipeline.compile(cfg);
        assertTrue(sum.secondIndexRecords() > 50, "records=" + sum.secondIndexRecords());
        assertTrue(sum.roadSegments() > 1_000, "segments=" + sum.roadSegments());
        assertTrue(sum.acStreets() > 100, "acStreets=" + sum.acStreets());
        assertCardOutputValid(cfg.outputCardRoot, sum.secondIndexRecords(), false);
    }

    private static void assertCardOutputValid(Path root, int expectedRecs, boolean checkAllRecords) throws Exception {
        byte[] ver = Files.readAllBytes(root.resolve("Version.txt"));
        String verStr = new String(ver);
        assertTrue(verStr.contains("\r\n"), "Version.txt must use CRLF");
        assertFalse(verStr.endsWith("\n"), "Version.txt must have no trailing newline");
        assertTrue(verStr.contains("Map=20120813"));

        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(root.resolve("SdCard.key"))) {
            SdcardKey sdk = new SdcardKey(ks);
            sdk._read();
            assertEquals(256, sdk.rsa2048Ciphertext().length);
        }

        Path lmore = root.resolve("Data/lmore_data");
        assertEquals(11, Files.size(lmore.resolve("adas.binary")));

        String layerInfo = Files.readString(lmore.resolve("layer_info.txt"));
        String[] lines = layerInfo.split("\n");
        int tierMinusOne = Integer.parseInt(lines[3].trim());
        int sumLodCounts = 0;
        for (int t = 0; t <= tierMinusOne; t++) {
            sumLodCounts += Integer.parseInt(lines[5 + t * 2].trim());
        }
        assertEquals(expectedRecs, sumLodCounts);

        String md5 = Files.readString(lmore.resolve("md5manifest.txt"));
        assertTrue(md5.contains("./common_data.binary"));
        assertTrue(md5.contains("./second_index.binary"));

        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(lmore.resolve("tables.binary"))) {
            LmoreTables tbl = new LmoreTables(ks);
            tbl._read();
            assertEquals(5, tbl.tables().size());
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(lmore.resolve("common_data.binary"))) {
            LmoreCommonData cd = new LmoreCommonData(ks);
            cd._read();
            assertEquals(10, cd.sectionHeaders().size());
        }

        LmoreSecondIndex idx;
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(lmore.resolve("second_index.binary"))) {
            idx = new LmoreSecondIndex(ks);
            idx._read();
            assertEquals(expectedRecs, idx.records().size());
        }

        byte[] data0 = Files.readAllBytes(lmore.resolve("data.binary0"));
        byte[] data1 = Files.exists(lmore.resolve("data.binary1"))
                ? Files.readAllBytes(lmore.resolve("data.binary1"))
                : new byte[0];
        byte[] shapesPts = Files.readAllBytes(lmore.resolve("shapes_points.binary"));
        byte[] shapesAttr = Files.readAllBytes(lmore.resolve("shapes_attribute.binary"));

        int checkedBase = 0;
        for (int i = 0; i < idx.records().size(); i++) {
            LmoreSecondIndex.IndexRecord r = idx.records().get(i);
            if (r.family() == 0) {
                if (!checkAllRecords && checkedBase >= 200) {
                    continue;
                }
                checkedBase++;
                byte[] shardSlice = slice(data0, r.dataOffset(), r.dataLength());
                LmoreDataShard shard = new LmoreDataShard(new ByteBufferKaitaiStream(shardSlice), false);
                shard._read();
                shard._fetchInstances();
                assertTrue(shard.offsetCells().size() >= 1);
                assertEquals(shard.offsetCells().size(), shard.subrecords().size());

                byte[] spSlice = slice(shapesPts, r.shapesOffset(), r.shapesLength());
                LmoreShapesPoints sp = new LmoreShapesPoints(new ByteBufferKaitaiStream(spSlice));
                sp._read();
                assertTrue(sp.pool().pointCount() >= 1);
                KaitaiStream chunkIo = new ByteBufferKaitaiStream(sp.chunksRaw());
                while (!chunkIo.isEof()) {
                    LmoreShapesPoints.Chunk ch = new LmoreShapesPoints.Chunk(chunkIo, null, null, false);
                    ch._read();
                    assertEquals(0x0e, ch.header().typeByte());
                }

                byte[] attrZlib = slice(shapesAttr, r.attrOffset(), r.attrLength());
                byte[] attrRaw = inflate(attrZlib);
                LmoreShapesAttribute sa = new LmoreShapesAttribute(new ByteBufferKaitaiStream(attrRaw));
                sa._read();
                assertEquals(0, sa.timeRuleIndex());
                assertTrue(sa.declaredSegmentSectionLen().value() > 0);
                assertTrue(sa.adminLeadingValue().value() > 0);
            } else if (r.family() == 1) {
                byte[] shardSlice = slice(data1, r.dataOffset(), r.dataLength());
                LmoreDataShard shard = new LmoreDataShard(new ByteBufferKaitaiStream(shardSlice), true);
                shard._read();
                shard._fetchInstances();
                assertTrue(shard.offsetCells().size() >= 1);
            }
        }
        assertTrue(checkedBase > 0);

        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(root.resolve("Data/ac/ac.bin"))) {
            AcBin ac = new AcBin(ks);
            ac._read();
            assertEquals(0xABF7D712L, ac.header().magic());
        }

        for (int lvl : MinimapCompiler.PYRAMID_LEVELS) {
            try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                    root.resolve("Data/minimap/D1_L" + lvl + "_0.mmd"))) {
                MinimapMmd mmd = new MinimapMmd(ks);
                mmd._read();
                assertTrue(mmd.totalNodes() >= 1);
            }
        }

        // Verify Data/tmdb/ generated POI files
        Path tmdb = root.resolve("Data/tmdb");
        assertTrue(Files.exists(tmdb.resolve("data_version.xml")));
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(tmdb.resolve("poi_nauc.dict"))) {
            PoiDict d = new PoiDict(ks);
            d._read();
            assertFalse(d.body().entries().isEmpty());
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                tmdb.resolve("category_tree_wolverine_nauc.map"))) {
            PoiCategoryTree ct = new PoiCategoryTree(ks);
            ct._read();
            assertTrue(ct.numCategories() >= 1);
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(tmdb.resolve("poi_data_nauc.tmdb"))) {
            PoiMasterRecord pf = new PoiMasterRecord(ks);
            pf._read();
            pf._fetchInstances();
            assertEquals("PF", pf.featureTable().entries().get(0).name());
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(tmdb.resolve("LLT/0.tmdb"))) {
            TmdbContainer pi = new TmdbContainer(ks);
            pi._read();
            pi._fetchInstances();
            assertEquals("PI", pi.featureKind());
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                tmdb.resolve("poi_near_by_speller_nauc.index"))) {
            PoiSpellerIndex sp = new PoiSpellerIndex(ks);
            sp._read();
            sp._fetchInstances();
            assertEquals(8192L, sp.pageSize());
        }
    }

    private static byte[] slice(byte[] src, long off, long len) {
        byte[] out = new byte[(int) len];
        System.arraycopy(src, (int) off, out, 0, (int) len);
        return out;
    }

    private static byte[] inflate(byte[] compressed) throws Exception {
        Inflater inf = new Inflater();
        inf.setInput(compressed);
        ByteArrayOutputStream out = new ByteArrayOutputStream(compressed.length * 2);
        byte[] buf = new byte[4096];
        while (!inf.finished()) {
            int n = inf.inflate(buf);
            if (n == 0 && inf.needsInput()) break;
            out.write(buf, 0, n);
        }
        inf.end();
        return out.toByteArray();
    }
}
