package org.opensyncmaps.compiler.traffic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.kaitai.struct.ByteBufferKaitaiStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.card.SyncCardPackager;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.opensyncmaps.kaitai.TmdbContainer;
import org.opensyncmaps.kaitai.TrafficEvent;
import org.opensyncmaps.kaitai.TrafficPattern;
import org.opensyncmaps.kaitai.TrafficSc;
import org.opensyncmaps.kaitai.TrafficTmc;

class TrafficDataBuilderTest {
    @Test
    void emptyGlobalEdgePatternParsesWithTrafficPattern() throws Exception {
        byte[] bytes = TrafficDataBuilder.buildEmptyGlobalEdgePattern();
        TrafficPattern pat = new TrafficPattern(new ByteBufferKaitaiStream(bytes));
        pat._read();
        pat._fetchInstances();

        assertEquals(1, pat.tileCount());
        assertEquals(2L, pat.indexCount());
        assertFalse(pat.tiles().get(0).isEmpty());
        assertEquals(0, pat.tiles().get(0).body().edgeCount());
        assertEquals(1L, pat.profileBlock().headerRowBound());
        assertEquals(2, pat.profileBlock().rows().size());
        assertEquals(96, pat.profileBlock().rows().get(0).quarterHours().size());
        assertEquals(1, pat.profileBlock().rows().get(0).quarterHours().get(0));
        assertEquals(2, pat.profileBlock().rows().get(1).quarterHours().get(0));
    }

    @Test
    void populatedGlobalEdgePatternFromSegmentsParsesWithTrafficPattern() throws Exception {
        OsmInputReader.OsmRoadSegment seg0 = new OsmInputReader.OsmRoadSegment(
                100L, 0, 1L, 2L,
                List.of(new OsmInputReader.FixedPoint(3578000, -7878000),
                        new OsmInputReader.FixedPoint(3578100, -7877900)),
                150, "primary", "Main St", "", false, false, false, 65,
                new RoutingSemantics.RoadAttributes(1, 0, 3, 2, false), "", "", "", "", "", List.of());
        byte[] bytes = TrafficDataBuilder.buildGlobalEdgePatternFromSegments(List.of(seg0));
        TrafficPattern pat = new TrafficPattern(new ByteBufferKaitaiStream(bytes));
        pat._read();
        pat._fetchInstances();

        assertEquals(1, pat.tileCount());
        assertFalse(pat.tiles().get(0).isEmpty());
        TrafficPattern.PatternTile tile = pat.tiles().get(0).body();
        assertEquals(1, tile.edgeCount());
        assertEquals(150, tile.edgeEntries().get(0).lengthM());
        assertEquals(65, tile.edgeEntries().get(0).defaultSpeedDir0());
        assertEquals(65, tile.attributes().get(0));
        assertEquals(0xfff, tile.edgeEntries().get(0).refListIdxDir0());
        assertEquals(0, tile.refWordCount());
    }

    @Test
    void emptyRegionalScTmdbsParseWithTrafficScAndTmdbContainer() throws Exception {
        Map<RegionProfile, List<String>> expectedNames = Map.of(
                RegionProfile.NAUC, List.of("compiler-na.tmdb", "compiler-na1.tmdb"),
                RegionProfile.EU, List.of("compiler-eu.tmdb", "compiler-eu1.tmdb"),
                RegionProfile.ANZ, List.of("compiler-anz.tmdb", "compiler-anz1.tmdb"));

        for (Map.Entry<RegionProfile, List<String>> entry : expectedNames.entrySet()) {
            RegionProfile profile = entry.getKey();
            assertEquals(entry.getValue(), TrafficDataBuilder.scDatabaseFileNames(profile));

            byte[] bytes = TrafficDataBuilder.buildEmptyScTmdb(profile);
            TrafficSc sc = new TrafficSc(new ByteBufferKaitaiStream(bytes));
            sc._read();
            sc._fetchInstances();

            assertEquals(1, sc.featureTable().count());
            assertEquals("SC", sc.featureTable().entries().get(0).name());
            assertEquals(52L, sc.featureTable().entries().get(0).sectionPtr());
            assertEquals(76L, sc.sectionA().recordBOffset());
            assertEquals(249L, sc.sectionA().trailingOffset());
            assertEquals(2, sc.sectionA().prologue().attrCount());
            assertEquals(List.of("ShapePoint", "SC"), sc.sectionA().prologue().names());
            assertEquals("Point", sc.sectionA().prologue().sections().get(0).name());
            assertEquals("HsScAttrValue2", sc.sectionA().prologue().sections().get(1).name());
            assertEquals(0L, sc.trailing().header2().primaryDirCount());
            assertEquals(0L, sc.trailing().header2().terminalSlot());
            assertEquals(bytes.length - 16L, sc.footerOffset());

            MessageDigest md = MessageDigest.getInstance("MD5");
            md.update(bytes, 0, (int) sc.footerOffset());
            assertArrayEquals(md.digest(), sc.footer().digest());

            TmdbContainer tc = new TmdbContainer(new ByteBufferKaitaiStream(bytes));
            tc._read();
            tc._fetchInstances();
            assertEquals("SC", tc.featureKind());
            assertEquals(bytes.length - 16L, tc.footerOffset());
        }
    }

    @Test
    void populatedScTmdbParsesWithTrafficScAndTmdbContainer() throws Exception {
        TrafficDataBuilder.ScRecordSpec rec = new TrafficDataBuilder.ScRecordSpec(
                -78_780_000, 35_780_000,
                List.of(new TrafficDataBuilder.ScMappingSpec(
                        0x10234, 0x0400,
                        List.of(new TrafficDataBuilder.ScGroupSpec(
                                12, 3, true, 45, true, false,
                                List.of(new TrafficDataBuilder.ScCompactEdgeSpec(4, false, true, true, 30)))))));
        byte[] bytes = TrafficDataBuilder.buildScTmdb(
                RegionProfile.NAUC, -79_000_000, 35_000_000, -78_000_000, 36_000_000, List.of(rec));

        TrafficSc sc = new TrafficSc(new ByteBufferKaitaiStream(bytes));
        sc._read();
        sc._fetchInstances();
        assertEquals(1L, sc.trailing().header2().primaryDirCount());
        assertEquals(1L, sc.trailing().header2().terminalSlot());
        assertEquals(1, sc.trailing().primaryDir().get(0).secondaryRow().scSpan().records().size());
        TrafficSc.ScRecord parsed = sc.trailing().primaryDir().get(0).secondaryRow().scSpan().records().get(0);
        assertEquals(-78_780_000, parsed.longitude());
        assertEquals(35_780_000, parsed.latitude());
        assertEquals(0x10234, parsed.mappings().get(0).baseId());
        assertEquals(12, parsed.mappings().get(0).groups().get(0).tileId());
        assertEquals(4, parsed.mappings().get(0).groups().get(0).compactEdges().get(0).edgeSlot());

        TmdbContainer tc = new TmdbContainer(new ByteBufferKaitaiStream(bytes));
        tc._read();
        tc._fetchInstances();
        assertEquals("SC", tc.featureKind());
    }

    @Test
    void packagerWritesAllDynamicSpeedFilesAcrossRegions(@TempDir Path tmp) throws Exception {
        Path defaultData = tmp.resolve("default/Data");
        SyncCardPackager.writeEmptyTrafficData(defaultData);
        Path defaultTraffic = defaultData.resolve("traffic_data");
        assertTrue(Files.exists(defaultTraffic.resolve("tmcid_location_info.binary")));
        assertTrue(Files.exists(defaultTraffic.resolve("event_info.binary")));
        assertTrue(Files.exists(defaultTraffic.resolve("global_edge_pattern.binary")));
        assertTrue(Files.exists(defaultTraffic.resolve("compiler-na.tmdb")));
        assertTrue(Files.exists(defaultTraffic.resolve("compiler-na1.tmdb")));

        TrafficTmc tmc = new TrafficTmc(new ByteBufferKaitaiStream(
                Files.readAllBytes(defaultTraffic.resolve("tmcid_location_info.binary"))));
        tmc._read();
        assertEquals(1L, tmc.index().tableCount());

        TrafficEvent ev = new TrafficEvent(new ByteBufferKaitaiStream(
                Files.readAllBytes(defaultTraffic.resolve("event_info.binary"))));
        ev._read();
        assertEquals(2048, ev.eventWords().size());

        for (RegionProfile profile : List.of(RegionProfile.NAUC, RegionProfile.EU, RegionProfile.ANZ)) {
            Path dataDir = tmp.resolve(profile.name() + "/Data");
            SyncCardPackager.writeDynamicSpeedTrafficData(dataDir, profile);
            Path td = dataDir.resolve("traffic_data");

            TrafficPattern pat = new TrafficPattern(new ByteBufferKaitaiStream(
                    Files.readAllBytes(td.resolve("global_edge_pattern.binary"))));
            pat._read();
            pat._fetchInstances();
            assertEquals(1, pat.tileCount());

            for (String scName : TrafficDataBuilder.scDatabaseFileNames(profile)) {
                byte[] scBytes = Files.readAllBytes(td.resolve(scName));
                TrafficSc sc = new TrafficSc(new ByteBufferKaitaiStream(scBytes));
                sc._read();
                sc._fetchInstances();
                assertEquals("SC", sc.featureTable().entries().get(0).name());
            }
        }
    }
}
