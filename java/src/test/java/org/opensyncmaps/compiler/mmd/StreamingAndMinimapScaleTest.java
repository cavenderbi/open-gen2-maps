package org.opensyncmaps.compiler.mmd;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.io.PagedChannelWriter;
import org.opensyncmaps.compiler.osm.GeoJsonRegion;
import org.opensyncmaps.compiler.osm.InMemoryNodeStore;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.osm.RocksDbNodeStore;
import org.opensyncmaps.compiler.osm.RocksDbOsmSpillStore;
import org.opensyncmaps.kaitai.MinimapMmd;

class StreamingAndMinimapScaleTest {

    @Test
    void pagedChannelWriterHandlesPagingTransferPatchAndStreamingMd5(@TempDir Path tmp) throws Exception {
        Path partFile = tmp.resolve("part.bin");
        byte[] partBytes = new byte[411];
        for (int i = 0; i < partBytes.length; i++) {
            partBytes[i] = (byte) ((i * 31 + 7) & 0xff);
        }
        Files.write(partFile, partBytes);

        // 1) Pure sequential + in-buffer patch (uses incremental MessageDigest without fallback re-read).
        Path seqFile = tmp.resolve("seq.bin");
        String seqMd5;
        try (PagedChannelWriter w = PagedChannelWriter.open(seqFile, 64, true)) {
            w.write(new byte[]{1, 2, 3});
            w.writeByte(0xAB);
            w.writeShortLe(0x1234);
            w.writeIntLe(0xDEADBEEF);
            w.writeLongLe(0x0102030405060708L);
            long transferred = w.transferFrom(partFile);
            assertEquals(partBytes.length, transferred);
            long inBufPos = w.position();
            w.writeIntLe(0); // placeholder inside active 64B buffer
            w.writeByte(0x55);
            w.writeIntLeAt(inBufPos, 0x11223344);
            assertEquals(3 + 1 + 2 + 4 + 8 + partBytes.length + 4 + 1, w.position());
            seqMd5 = w.md5Hex();
        }
        byte[] seqRaw = Files.readAllBytes(seqFile);
        assertEquals(md5Hex(seqRaw), seqMd5);
        ByteBuffer seqBuf = ByteBuffer.wrap(seqRaw).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(1, seqBuf.get());
        assertEquals(2, seqBuf.get());
        assertEquals(3, seqBuf.get());
        assertEquals((byte) 0xAB, seqBuf.get());
        assertEquals((short) 0x1234, seqBuf.getShort());
        assertEquals(0xDEADBEEF, seqBuf.getInt());
        assertEquals(0x0102030405060708L, seqBuf.getLong());
        byte[] gotPart = new byte[partBytes.length];
        seqBuf.get(gotPart);
        assertArrayEquals(partBytes, gotPart);
        assertEquals(0x11223344, seqBuf.getInt());
        assertEquals((byte) 0x55, seqBuf.get());

        // 2) Post-flush positional patch-back across page boundaries.
        Path patchedFile = tmp.resolve("patched.bin");
        String patchedMd5;
        try (PagedChannelWriter w = PagedChannelWriter.open(patchedFile, 64, true)) {
            w.writeIntLe(0x00000000); // offset 0 placeholder (will be flushed before patch)
            w.writeZeros(150);        // force multiple page flushes
            long tailPatchPos = w.position();
            w.writeIntLe(0);          // still in buffer
            w.writeIntLeAt(tailPatchPos, 0x55667788);
            w.writeIntLeAt(0L, 0xCAFEBABE); // already flushed to disk
            assertEquals(4 + 150 + 4, w.position());
            patchedMd5 = w.md5Hex();
        }
        byte[] patchedRaw = Files.readAllBytes(patchedFile);
        assertEquals(md5Hex(patchedRaw), patchedMd5);
        ByteBuffer pBuf = ByteBuffer.wrap(patchedRaw).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(0xCAFEBABE, pBuf.getInt(0));
        assertEquals(0x55667788, pBuf.getInt(154));
    }

    @Test
    void douglasPeuckerSimplifiesCoarseLevelsWhilePreservingTopologyAndBounds() {
        LineString denseLine = buildMultiScaleLine(35_700_000, -78_700_000, 300, 1_000);
        Polygon densePoly = buildJaggedPolygonWithHole(35_600_000, -78_600_000, 240, 200_000, 20.0);

        assertEquals(denseLine.getNumPoints(),
                MinimapCompiler.simplifyGeometryForLevel(denseLine, 2).getNumPoints());
        assertEquals(densePoly.getNumPoints(),
                MinimapCompiler.simplifyGeometryForLevel(densePoly, 4).getNumPoints());

        int prevLinePts = denseLine.getNumPoints();
        int prevPolyPts = densePoly.getNumPoints();
        for (int level : new int[]{6, 8, 10, 12}) {
            Geometry simpLine = MinimapCompiler.simplifyGeometryForLevel(denseLine, level);
            assertTrue(simpLine instanceof LineString);
            assertTrue(simpLine.getNumPoints() >= 2 && simpLine.getNumPoints() <= prevLinePts,
                    "level " + level + " line pts=" + simpLine.getNumPoints() + " prev=" + prevLinePts);
            assertEquals(denseLine.getEnvelopeInternal(), simpLine.getEnvelopeInternal(),
                    "line bbox preserved at level " + level);
            assertEquals(denseLine.getCoordinateN(0).x, simpLine.getCoordinates()[0].x);
            assertEquals(denseLine.getCoordinateN(denseLine.getNumPoints() - 1).x,
                    simpLine.getCoordinates()[simpLine.getNumPoints() - 1].x);
            prevLinePts = simpLine.getNumPoints();

            Geometry simpPoly = MinimapCompiler.simplifyGeometryForLevel(densePoly, level);
            assertTrue(simpPoly instanceof Polygon);
            assertTrue(simpPoly.isValid(), "polygon valid at level " + level);
            assertTrue(simpPoly.getNumPoints() >= 4 && simpPoly.getNumPoints() <= prevPolyPts,
                    "level " + level + " poly pts=" + simpPoly.getNumPoints() + " prev=" + prevPolyPts);
            assertEquals(densePoly.getEnvelopeInternal(), simpPoly.getEnvelopeInternal(),
                    "poly bbox preserved at level " + level);
            prevPolyPts = simpPoly.getNumPoints();
        }
        assertTrue(MinimapCompiler.simplifyGeometryForLevel(denseLine, 12).getNumPoints()
                < MinimapCompiler.simplifyGeometryForLevel(denseLine, 6).getNumPoints());
        assertTrue(MinimapCompiler.simplifyGeometryForLevel(densePoly, 12).getNumPoints()
                < MinimapCompiler.simplifyGeometryForLevel(densePoly, 6).getNumPoints());
        assertTrue(prevPolyPts < densePoly.getNumPoints() / 2);
    }

    @Test
    void streamingCompileSingleLevelToFileMatchesInMemoryAndParsesWithKaitai(@TempDir Path tmp) throws Exception {
        LineString motorway = buildJaggedLine(35_750_000, -78_650_000, 250, 1_500, 22.0);
        LineString rail = buildJaggedLine(35_760_000, -78_660_000, 120, 1_200, 15.0);
        Polygon park = buildJaggedPolygonWithHole(35_700_000, -78_700_000, 180, 120_000, 18.0);
        Point city = GeoJsonRegion.GEOMETRY_FACTORY.createPoint(new Coordinate(35_780_000, -78_640_000));

        List<OsmInputReader.MinimapFeature> features = List.of(
                new OsmInputReader.MinimapFeature("way/1", 'R', 0, motorway, "I 40", "motorway", "name", ""),
                new OsmInputReader.MinimapFeature("way/2", 'L', 40, rail, "CSX", "", "name", ""),
                new OsmInputReader.MinimapFeature("way/3", 'A', 103, park, "Umstead Park", "", "name", ""),
                new OsmInputReader.MinimapFeature("node/4", 'P', 68, city, "Raleigh", "", "name", ""));

        String ts = "2026-11-27T12:00:00Z";
        for (int level : new int[]{2, 8, 12}) {
            Path out = tmp.resolve("D1_L" + level + "_0.mmd");
            MinimapCompiler.LevelStats stats = MinimapCompiler.compileSingleLevelToFile(
                    features, out, level, 2, 10, ts);
            byte[] fileBytes = Files.readAllBytes(out);
            assertEquals(fileBytes.length, stats.bytesWritten());
            assertEquals(md5Hex(fileBytes), stats.md5Hex());
            assertArrayEquals(
                    MinimapCompiler.compileSingleLevel(features, level, 2, 10, ts),
                    fileBytes);

            int decodedSections = 0;
            try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(out)) {
                MinimapMmd parsed = new MinimapMmd(ks);
                parsed._read();
                assertEquals(level == 2 ? 3 : level, parsed.declaredLevel());
                assertEquals(stats.totalNodes(), parsed.totalNodes());
                for (MinimapMmd.NodeEntry node : parsed.allNodes()) {
                    if (!node.isBranch() && node.span() > 0) {
                        MinimapMmd.LeafEnvelope leaf = node.leaf();
                        assertTrue(leaf.sectionCount() > 0);
                        for (MinimapMmd.SectionDescriptor sd : leaf.descriptors()) {
                            MinimapMmd.SectionRecord sr = sd.body();
                            String kind = sr.metadata().sectionType();
                            if (!"P".equals(kind)) {
                                MinimapMmd.CoordStream cs = sr.geometry();
                                assertTrue(cs.pointCount() >= 2);
                                int count = 0;
                                for (MinimapMmd.CoordDelta d : cs.deltasBlock().deltas()) {
                                    assertTrue(Math.abs(d.signedDelta()) < 10_000_000L);
                                    count++;
                                }
                                assertEquals(cs.coordCount(), count);
                            }
                            decodedSections++;
                        }
                    }
                }
            }
            assertTrue(decodedSections >= 2, "decodedSections=" + decodedSections + " at level " + level);
        }
    }

    @Test
    void rocksDbOsmSpillStoreAndReaderRoundTrip(@TempDir Path tmp) throws Exception {
        // 1) Direct RocksDbOsmSpillStore round-trip
        LineString roadGeom = buildJaggedLine(35_780_000, -78_640_000, 10, 100, 5.0);
        Polygon polyWithHole = buildJaggedPolygonWithHole(35_790_000, -78_630_000, 20, 5_000, 2.0);
        Point pt = GeoJsonRegion.GEOMETRY_FACTORY.createPoint(new Coordinate(35_780_000, -78_640_000));

        try (RocksDbOsmSpillStore store = RocksDbOsmSpillStore.openTemp("spill-unit-")) {
            store.putRoutableWay(1001L, new long[]{1L, 2L, 3L}, Map.of("highway", "primary", "name", "Main St"));
            store.putRoutableWay(1002L, new long[]{3L, 4L}, Map.of("highway", "residential"));
            assertEquals(2L, store.routableWayCount());

            List<RocksDbOsmSpillStore.RoutableWayRecord> ways = new ArrayList<>();
            store.forEachRoutableWay(ways::add);
            assertEquals(2, ways.size());
            assertEquals(1001L, ways.get(0).id());
            assertArrayEquals(new long[]{1L, 2L, 3L}, ways.get(0).nodeIds());
            assertEquals("Main St", ways.get(0).tags().get("name"));
            assertEquals(1002L, ways.get(1).id());

            List<OsmInputReader.FixedPoint> polyPts = List.of(
                    new OsmInputReader.FixedPoint(35_700_000, -78_600_000),
                    new OsmInputReader.FixedPoint(35_700_500, -78_600_500));
            store.putRelationWayPolyline(5001L, polyPts);
            assertEquals(polyPts, store.getRelationWayPolyline(5001L));
            assertNull(store.getRelationWayPolyline(9999L));

            List<OsmInputReader.MinimapFeature> list = store.asMinimapFeatureList();
            list.add(new OsmInputReader.MinimapFeature("way/10", 'A', 103, polyWithHole, "Park", "", "name", ""));
            list.add(new OsmInputReader.MinimapFeature("way/10", 'A', 103, polyWithHole, "Park", "", "name", ""));
            list.add(new OsmInputReader.MinimapFeature("way/20", 'R', 3, roadGeom, "Main St", "primary", "name", ""));
            list.add(new OsmInputReader.MinimapFeature("relation/99", 'A', 93, polyWithHole, "Lake", "", "name", ""));
            list.add(new OsmInputReader.MinimapFeature("node/1", 'P', 68, pt, "Raleigh", "", "name", ""));
            assertEquals(5, list.size());
            assertEquals("Lake", list.get(3).name());

            int removed = store.removeMinimapAreaWays(Set.of(10L));
            assertEquals(2, removed);
            assertEquals(3, list.size());
            assertEquals("way/20", list.get(0).source());
            assertEquals("relation/99", list.get(1).source());
            assertEquals("node/1", list.get(2).source());
        }

        // 2) End-to-end OsmInputReader parity: in-memory vs RocksDbNodeStore + RocksDbOsmSpillStore
        Path osmFile = tmp.resolve("mini.osm");
        Files.writeString(osmFile, SYNTHETIC_OSM_XML, StandardCharsets.UTF_8);

        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options memOpts = new OsmInputReader.Options();
        memOpts.spillToDisk = false;
        OsmInputReader.OsmDataset memDs;
        try (InMemoryNodeStore memStore = new InMemoryNodeStore()) {
            memDs = reader.read(osmFile, memStore, memOpts);
        }

        OsmInputReader.Options spillOpts = new OsmInputReader.Options();
        spillOpts.spillToDisk = true;
        spillOpts.spillDir = tmp.resolve("osm-spill-db");
        try (RocksDbNodeStore rocksStore = RocksDbNodeStore.openTemp("rocks-nodes-");
             OsmInputReader.OsmDataset spillDs = reader.read(osmFile, rocksStore, spillOpts)) {
            assertEquals(memDs.nodesScanned, spillDs.nodesScanned);
            assertEquals(memDs.waysScanned, spillDs.waysScanned);
            assertEquals(memDs.roadSegments, spillDs.roadSegments);
            assertEquals(memDs.turnRestrictions, spillDs.turnRestrictions);
            assertEquals(memDs.pois, spillDs.pois);
            assertEquals(memDs.addressPoints, spillDs.addressPoints);
            assertEquals(memDs.minimapFeatures.size(), spillDs.minimapFeatures.size());
            for (int i = 0; i < memDs.minimapFeatures.size(); i++) {
                assertEquals(memDs.minimapFeatures.get(i), spillDs.minimapFeatures.get(i));
            }
            assertEquals(memDs.minLatE5, spillDs.minLatE5);
            assertEquals(memDs.maxLatE5, spillDs.maxLatE5);
            assertEquals(memDs.minLonE5, spillDs.minLonE5);
            assertEquals(memDs.maxLonE5, spillDs.maxLonE5);
        }
    }

    private static LineString buildMultiScaleLine(
            int startLat, int startLon, int count, int step) {
        Coordinate[] coords = new Coordinate[count];
        for (int i = 0; i < count; i++) {
            double lat = startLat + i * step;
            double offset = 0.0;
            if (i > 0 && i < count - 1) {
                offset = 350.0 * Math.sin(i * 0.12)
                        + 120.0 * Math.sin(i * 0.45)
                        + ((i % 2 == 0) ? 15.0 : -15.0);
            }
            coords[i] = new Coordinate(Math.round(lat), Math.round(startLon + i * step + offset));
        }
        return GeoJsonRegion.GEOMETRY_FACTORY.createLineString(coords);
    }

    private static LineString buildJaggedLine(
            int startLat, int startLon, int count, int step, double jitter) {
        Coordinate[] coords = new Coordinate[count];
        for (int i = 0; i < count; i++) {
            double lat = startLat + i * step;
            double lon = startLon + i * step + ((i == 0 || i == count - 1) ? 0.0 : ((i % 2 == 0) ? jitter : -jitter));
            coords[i] = new Coordinate(Math.round(lat), Math.round(lon));
        }
        return GeoJsonRegion.GEOMETRY_FACTORY.createLineString(coords);
    }

    private static Polygon buildJaggedPolygonWithHole(
            int baseLat, int baseLon, int perimeterPts, int radius, double jitter) {
        int n = Math.max(12, perimeterPts);
        Coordinate[] ext = new Coordinate[n + 1];
        for (int i = 0; i < n; i++) {
            double ang = (2.0 * Math.PI * i) / n;
            double r = radius + ((i % 2 == 0) ? jitter : -jitter);
            ext[i] = new Coordinate(
                    Math.round(baseLat + r * Math.cos(ang)),
                    Math.round(baseLon + r * Math.sin(ang)));
        }
        ext[n] = new Coordinate(ext[0].x, ext[0].y);
        LinearRing shell = GeoJsonRegion.GEOMETRY_FACTORY.createLinearRing(ext);

        int hr = radius / 4;
        Coordinate[] holeCoords = new Coordinate[]{
                new Coordinate(baseLat - hr, baseLon - hr),
                new Coordinate(baseLat - hr, baseLon + hr),
                new Coordinate(baseLat + hr, baseLon + hr),
                new Coordinate(baseLat + hr, baseLon - hr),
                new Coordinate(baseLat - hr, baseLon - hr)
        };
        LinearRing hole = GeoJsonRegion.GEOMETRY_FACTORY.createLinearRing(holeCoords);
        return GeoJsonRegion.GEOMETRY_FACTORY.createPolygon(shell, new LinearRing[]{hole});
    }

    private static String md5Hex(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(bytes));
    }

    private static final String SYNTHETIC_OSM_XML = """
            <?xml version='1.0' encoding='UTF-8'?>
            <osm version='0.6'>
              <node id='1' lat='35.78000' lon='-78.64000'>
                <tag k='place' v='city'/>
                <tag k='name' v='Raleigh'/>
              </node>
              <node id='2' lat='35.78100' lon='-78.64000'/>
              <node id='3' lat='35.78200' lon='-78.63900'/>
              <node id='4' lat='35.78100' lon='-78.63800'>
                <tag k='amenity' v='cafe'/>
                <tag k='name' v='Test Cafe'/>
              </node>
              <node id='5' lat='35.78050' lon='-78.63950'>
                <tag k='addr:housenumber' v='100'/>
                <tag k='addr:street' v='Hillsborough St'/>
              </node>
              <node id='10' lat='35.79000' lon='-78.65000'/>
              <node id='11' lat='35.79000' lon='-78.64500'/>
              <node id='12' lat='35.79500' lon='-78.64500'/>
              <node id='13' lat='35.79500' lon='-78.65000'/>
              <way id='100'>
                <nd ref='1'/><nd ref='2'/><nd ref='3'/>
                <tag k='highway' v='primary'/>
                <tag k='name' v='Hillsborough St'/>
              </way>
              <way id='101'>
                <nd ref='2'/><nd ref='4'/>
                <tag k='highway' v='residential'/>
                <tag k='name' v='Oak Ave'/>
              </way>
              <way id='200'>
                <nd ref='10'/><nd ref='11'/><nd ref='12'/><nd ref='13'/><nd ref='10'/>
                <tag k='leisure' v='park'/>
                <tag k='name' v='Pullman Park'/>
              </way>
              <relation id='300'>
                <member type='way' ref='200' role='outer'/>
                <tag k='type' v='multipolygon'/>
                <tag k='leisure' v='park'/>
                <tag k='name' v='Pullman Park'/>
              </relation>
              <relation id='400'>
                <member type='way' ref='100' role='from'/>
                <member type='node' ref='2' role='via'/>
                <member type='way' ref='101' role='to'/>
                <tag k='type' v='restriction'/>
                <tag k='restriction' v='no_left_turn'/>
              </relation>
            </osm>
            """;
}
