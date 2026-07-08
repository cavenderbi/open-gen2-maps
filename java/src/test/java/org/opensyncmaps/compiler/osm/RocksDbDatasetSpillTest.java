package org.opensyncmaps.compiler.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.opensyncmaps.compiler.routing.RoutingSemantics;

class RocksDbDatasetSpillTest {
    private static final Path WAKE_PBF =
            Path.of("/home/cavenderbi/cerf/build/research/wake-routing/wake-county.osm.pbf");
    private static final Path WAKE_GEOJSON =
            Path.of("/home/cavenderbi/cerf/build/research/wake-routing/wake-county.osm.geojson");

    @Test
    void roundTripsAllDatasetCollectionsWithBatchingCachingAndBounds(@TempDir Path tmp) throws Exception {
        int segCount = 900;
        int restCount = 400;
        int poiCount = 450;
        int addrCount = 450;

        List<OsmInputReader.OsmRoadSegment> expectedSegs = new ArrayList<>(segCount);
        List<OsmInputReader.RawTurnRestriction> expectedRest = new ArrayList<>(restCount);
        List<OsmInputReader.OsmPoiNode> expectedPois = new ArrayList<>(poiCount);
        List<OsmInputReader.OsmAddressPoint> expectedAddrs = new ArrayList<>(addrCount);

        String longName = "Long Avenue ".repeat(30) + "— Café";

        Path dbDir = tmp.resolve("spill-roundtrip-db");
        try (RocksDbOsmSpillStore store = RocksDbOsmSpillStore.openAt(dbDir, false)) {
            List<OsmInputReader.OsmRoadSegment> segList = store.asRoadSegmentList();
            List<OsmInputReader.RawTurnRestriction> restList = store.asTurnRestrictionList();
            List<OsmInputReader.OsmPoiNode> poiList = store.asPoiList();
            List<OsmInputReader.OsmAddressPoint> addrList = store.asAddressPointList();

            for (int i = 0; i < segCount; i++) {
                List<OsmInputReader.FixedPoint> pts = List.of(
                        new OsmInputReader.FixedPoint(35_700_000 + i * 10, -78_600_000 - i * 5),
                        new OsmInputReader.FixedPoint(35_700_050 + i * 10, -78_600_050 - i * 5),
                        new OsmInputReader.FixedPoint(35_700_100 + i * 10, -78_600_100 - i * 5));
                RoutingSemantics.RoadAttributes ra = (i % 17 == 0)
                        ? new RoutingSemantics.RoadAttributes(300, -1, 5, 2, true)
                        : new RoutingSemantics.RoadAttributes(i % 8, i % 4, i % 7, i % 5, i % 11 == 0);
                List<String> houseNums = switch (i % 4) {
                    case 0 -> List.of();
                    case 1 -> List.of(String.valueOf(100 + i));
                    case 2 -> List.of("100A", "102B");
                    default -> Collections.singletonList(null);
                };
                OsmInputReader.OsmRoadSegment seg = new OsmInputReader.OsmRoadSegment(
                        10_000L + i,
                        i % 5,
                        20_000L + i,
                        20_001L + i,
                        pts,
                        50 + (i % 500),
                        i % 13 == 0 ? null : "residential",
                        i % 19 == 0 ? longName : (i % 7 == 0 ? "" : "Street #" + i),
                        i % 3 == 0 ? "US " + (i % 100) : "",
                        i % 2 == 0,
                        i % 5 == 0,
                        i % 11 == 0,
                        25 + (i % 90),
                        i % 23 == 0 ? null : ra,
                        i % 9 == 0 ? "" : "Raleigh",
                        "NC",
                        "Wake",
                        "USA",
                        String.format("%05d", 27600 + (i % 99)),
                        houseNums);
                expectedSegs.add(seg);
                segList.add(seg);
            }

            for (int i = 0; i < restCount; i++) {
                OsmInputReader.RawTurnRestriction tr = new OsmInputReader.RawTurnRestriction(
                        50_000L + i,
                        i % 5 == 0 ? null : "no_left_turn_" + i,
                        1_000L + i,
                        i % 2 == 0 ? 2_000L + i : -1L,
                        i % 2 == 1 ? 3_000L + i : -1L,
                        4_000L + i);
                expectedRest.add(tr);
                restList.add(tr);
            }

            for (int i = 0; i < poiCount; i++) {
                Map<String, String> tags = switch (i % 3) {
                    case 0 -> Collections.emptyMap();
                    case 1 -> null;
                    default -> Map.of(
                            "amenity", "cafe",
                            "name", "Café " + i,
                            "note", i % 15 == 0 ? longName : "ok");
                };
                OsmInputReader.OsmPoiNode poi = new OsmInputReader.OsmPoiNode(
                        90_000L + i,
                        35_750_000 + i,
                        -78_650_000 - i,
                        i % 11 == 0 ? "" : "POI " + i,
                        tags);
                expectedPois.add(poi);
                poiList.add(poi);
            }

            for (int i = 0; i < addrCount; i++) {
                OsmInputReader.OsmAddressPoint ap = new OsmInputReader.OsmAddressPoint(
                        120_000L + i,
                        35_780_000 + i,
                        -78_640_000 - i,
                        1 + (i % 60_000),
                        "Hillsborough St #" + i,
                        i % 8 == 0 ? null : "Raleigh",
                        "NC",
                        "27601",
                        "USA");
                expectedAddrs.add(ap);
                addrList.add(ap);
            }

            store.flush();

            assertEquals(segCount, store.roadSegmentCount());
            assertEquals(segCount, segList.size());
            assertEquals(restCount, store.turnRestrictionCount());
            assertEquals(restCount, restList.size());
            assertEquals(poiCount, store.poiCount());
            assertEquals(poiCount, poiList.size());
            assertEquals(addrCount, store.addressPointCount());
            assertEquals(addrCount, addrList.size());

            // Bounds assertions
            assertThrows(IndexOutOfBoundsException.class, () -> segList.get(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> segList.get(segCount));
            assertThrows(IndexOutOfBoundsException.class, () -> restList.get(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> restList.get(restCount));
            assertThrows(IndexOutOfBoundsException.class, () -> poiList.get(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> poiList.get(poiCount));
            assertThrows(IndexOutOfBoundsException.class, () -> addrList.get(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> addrList.get(addrCount));

            // Sequential iteration via enhanced for / SpillCursor
            assertIterableEqualsList(expectedSegs, segList);
            assertIterableEqualsList(expectedRest, restList);
            assertIterableEqualsList(expectedPois, poiList);
            assertIterableEqualsList(expectedAddrs, addrList);

            // Sequential get(i) across read-ahead window boundaries
            for (int i = 0; i < segCount; i++) {
                assertEquals(expectedSegs.get(i), segList.get(i));
            }
            for (int i = 0; i < restCount; i++) {
                assertEquals(expectedRest.get(i), restList.get(i));
            }
            for (int i = 0; i < poiCount; i++) {
                assertEquals(expectedPois.get(i), poiList.get(i));
            }
            for (int i = 0; i < addrCount; i++) {
                assertEquals(expectedAddrs.get(i), addrList.get(i));
            }

            // Pseudo-random get(i) + repeated LRU hits
            Random rng = new Random(42L);
            for (int step = 0; step < 600; step++) {
                int idx = rng.nextInt(segCount);
                assertEquals(expectedSegs.get(idx), segList.get(idx));
                assertEquals(expectedSegs.get(idx), segList.get(idx));
            }
            for (int step = 0; step < 300; step++) {
                int rIdx = rng.nextInt(restCount);
                assertEquals(expectedRest.get(rIdx), restList.get(rIdx));
                int pIdx = rng.nextInt(poiCount);
                assertEquals(expectedPois.get(pIdx), poiList.get(pIdx));
                int aIdx = rng.nextInt(addrCount);
                assertEquals(expectedAddrs.get(aIdx), addrList.get(aIdx));
            }

            // List.equals parity
            assertEquals(expectedSegs, segList);
            assertEquals(expectedRest, restList);
            assertEquals(expectedPois, poiList);
            assertEquals(expectedAddrs, addrList);

            // Abandoned iterator should close cleanly when store closes
            Iterator<OsmInputReader.OsmRoadSegment> abandoned = segList.iterator();
            assertTrue(abandoned.hasNext());
            assertEquals(expectedSegs.get(0), abandoned.next());
        }
    }

    @Test
    void syntheticOsmXmlInMemoryMatchesSpillToDiskFieldForField(@TempDir Path tmp) throws Exception {
        Path osmFile = tmp.resolve("synthetic.osm");
        Files.writeString(osmFile, SYNTHETIC_OSM_XML, StandardCharsets.UTF_8);

        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options memOpts = new OsmInputReader.Options();
        memOpts.spillToDisk = false;

        OsmInputReader.OsmDataset memDs;
        try (InMemoryNodeStore memStore = new InMemoryNodeStore()) {
            memDs = reader.read(osmFile, memStore, memOpts);
        }
        assertInstanceOf(ArrayList.class, memDs.minimapFeatures);
        assertInstanceOf(ArrayList.class, memDs.roadSegments);
        assertInstanceOf(ArrayList.class, memDs.turnRestrictions);
        assertInstanceOf(ArrayList.class, memDs.pois);
        assertInstanceOf(ArrayList.class, memDs.addressPoints);

        Path spillDir = tmp.resolve("osm-spill-dir");
        OsmInputReader.Options spillOpts = new OsmInputReader.Options();
        spillOpts.spillToDisk = true;
        spillOpts.spillDir = spillDir;

        try (RocksDbNodeStore rocksNodes = RocksDbNodeStore.openTemp("rocks-nodes-");
             OsmInputReader.OsmDataset spillDs = reader.read(osmFile, rocksNodes, spillOpts)) {
            assertFalse(spillDs.minimapFeatures instanceof ArrayList<?>);
            assertFalse(spillDs.roadSegments instanceof ArrayList<?>);
            assertFalse(spillDs.turnRestrictions instanceof ArrayList<?>);
            assertFalse(spillDs.pois instanceof ArrayList<?>);
            assertFalse(spillDs.addressPoints instanceof ArrayList<?>);

            assertInstanceOf(AbstractList.class, spillDs.roadSegments);
            assertInstanceOf(AbstractList.class, spillDs.turnRestrictions);
            assertInstanceOf(AbstractList.class, spillDs.pois);
            assertInstanceOf(AbstractList.class, spillDs.addressPoints);

            assertDatasetParity(memDs, spillDs);
            assertTrue(Files.exists(spillDir.resolve("CURRENT")), "expected persisted RocksDB files");
        }
    }

    @Test
    void wakeCountyPbfSliceInMemoryMatchesSpillToDiskFieldForField(@TempDir Path tmp) throws Exception {
        if (!Files.exists(WAKE_PBF) || !Files.exists(WAKE_GEOJSON)) {
            return;
        }
        PreparedGeometry wakeClip = GeoJsonRegion.loadPreparedE5(WAKE_GEOJSON);
        OsmInputReader reader = new OsmInputReader();

        OsmInputReader.Options memOpts = new OsmInputReader.Options();
        memOpts.clipRegion = wakeClip;
        memOpts.defaultState = "NC";
        memOpts.defaultCounty = "Wake";
        memOpts.spillToDisk = false;

        OsmInputReader.OsmDataset memDs;
        try (InMemoryNodeStore memStore = new InMemoryNodeStore(4_000_000)) {
            memDs = reader.read(WAKE_PBF, memStore, memOpts);
        }

        OsmInputReader.Options spillOpts = new OsmInputReader.Options();
        spillOpts.clipRegion = wakeClip;
        spillOpts.defaultState = "NC";
        spillOpts.defaultCounty = "Wake";
        spillOpts.spillToDisk = true;
        spillOpts.spillDir = tmp.resolve("wake-spill");

        try (RocksDbNodeStore rocksNodes = RocksDbNodeStore.openTemp("wake-rocks-nodes-");
             OsmInputReader.OsmDataset spillDs = reader.read(WAKE_PBF, rocksNodes, spillOpts)) {
            assertFalse(spillDs.roadSegments instanceof ArrayList<?>);
            assertFalse(spillDs.turnRestrictions instanceof ArrayList<?>);
            assertFalse(spillDs.pois instanceof ArrayList<?>);
            assertFalse(spillDs.addressPoints instanceof ArrayList<?>);
            assertFalse(spillDs.minimapFeatures instanceof ArrayList<?>);

            assertFalse(spillDs.roadSegments.isEmpty());
            assertFalse(spillDs.pois.isEmpty());
            assertFalse(spillDs.minimapFeatures.isEmpty());

            assertDatasetParity(memDs, spillDs);
        }
    }

    private static void assertDatasetParity(OsmInputReader.OsmDataset memDs, OsmInputReader.OsmDataset spillDs) {
        assertEquals(memDs.nodesScanned, spillDs.nodesScanned);
        assertEquals(memDs.waysScanned, spillDs.waysScanned);
        assertEquals(memDs.minLatE5, spillDs.minLatE5);
        assertEquals(memDs.maxLatE5, spillDs.maxLatE5);
        assertEquals(memDs.minLonE5, spillDs.minLonE5);
        assertEquals(memDs.maxLonE5, spillDs.maxLonE5);
        assertEquals(memDs.semanticDiagnostics, spillDs.semanticDiagnostics);

        assertListParity(memDs.roadSegments, spillDs.roadSegments);
        assertListParity(memDs.turnRestrictions, spillDs.turnRestrictions);
        assertListParity(memDs.pois, spillDs.pois);
        assertListParity(memDs.addressPoints, spillDs.addressPoints);

        assertEquals(memDs.minimapFeatures.size(), spillDs.minimapFeatures.size());
        for (int i = 0; i < memDs.minimapFeatures.size(); i++) {
            assertEquals(memDs.minimapFeatures.get(i), spillDs.minimapFeatures.get(i));
        }
    }

    private static <T> void assertListParity(List<T> expected, List<T> actual) {
        assertEquals(expected.size(), actual.size());
        assertIterableEqualsList(expected, actual);
        for (int i = 0; i < expected.size(); i++) {
            assertEquals(expected.get(i), actual.get(i), "mismatch at index " + i);
        }
        if (!expected.isEmpty()) {
            assertEquals(expected.get(expected.size() - 1), actual.get(expected.size() - 1));
            assertEquals(expected.get(0), actual.get(0));
        }
    }

    private static <T> void assertIterableEqualsList(List<T> expected, Iterable<T> actual) {
        int idx = 0;
        for (T item : actual) {
            assertTrue(idx < expected.size(), "more items yielded than expected size " + expected.size());
            assertEquals(expected.get(idx), item, "iterator mismatch at index " + idx);
            idx++;
        }
        assertEquals(expected.size(), idx);
    }

    private static final String SYNTHETIC_OSM_XML = """
            <?xml version='1.0' encoding='UTF-8'?>
            <osm version='0.6'>
              <node id='0' lat='35.78000' lon='-78.64000'>
                <tag k='place' v='city'/>
                <tag k='name' v='Raleigh'/>
              </node>
              <node id='2' lat='35.78100' lon='-78.64000'/>
              <node id='3' lat='35.78200' lon='-78.63900'/>
              <node id='4' lat='35.78100' lon='-78.63800'>
                <tag k='amenity' v='cafe'/>
                <tag k='name' v='Test Café'/>
                <tag k='cuisine' v='coffee_shop'/>
              </node>
              <node id='5' lat='35.78050' lon='-78.63950'>
                <tag k='addr:housenumber' v='100'/>
                <tag k='addr:street' v='Hillsborough St'/>
                <tag k='addr:city' v='Raleigh'/>
                <tag k='addr:postcode' v='27601'/>
              </node>
              <node id='10' lat='35.79000' lon='-78.65000'/>
              <node id='11' lat='35.79000' lon='-78.64500'/>
              <node id='12' lat='35.79500' lon='-78.64500'/>
              <node id='13' lat='35.79500' lon='-78.65000'/>
              <node id='20' lat='35.78300' lon='-78.64100'/>
              <node id='21' lat='35.78350' lon='-78.64050'/>
              <node id='22' lat='35.78400' lon='-78.64100'/>
              <node id='23' lat='35.78350' lon='-78.64150'/>
              <way id='100'>
                <nd ref='0'/><nd ref='2'/><nd ref='3'/>
                <tag k='highway' v='primary'/>
                <tag k='name' v='Hillsborough St'/>
                <tag k='maxspeed' v='35 mph'/>
              </way>
              <way id='101'>
                <nd ref='2'/><nd ref='4'/>
                <tag k='highway' v='residential'/>
                <tag k='name' v='Oak Ave'/>
                <tag k='oneway' v='-1'/>
              </way>
              <way id='102'>
                <nd ref='20'/><nd ref='21'/><nd ref='22'/><nd ref='23'/><nd ref='20'/>
                <tag k='highway' v='secondary'/>
                <tag k='junction' v='roundabout'/>
              </way>
              <way id='200'>
                <nd ref='10'/><nd ref='11'/><nd ref='12'/><nd ref='13'/><nd ref='10'/>
                <tag k='leisure' v='park'/>
                <tag k='name' v='Pullman Park'/>
                <tag k='addr:housenumber' v='250'/>
                <tag k='addr:street' v='Park Blvd'/>
              </way>
              <relation id='300'>
                <member type='way' ref='200' role='outer'/>
                <tag k='type' v='multipolygon'/>
                <tag k='leisure' v='park'/>
                <tag k='name' v='Pullman Park'/>
              </relation>
              <relation id='301'>
                <member type='way' ref='100' role=''/>
                <tag k='type' v='route'/>
                <tag k='route' v='road'/>
                <tag k='network' v='US:US'/>
                <tag k='ref' v='1'/>
              </relation>
              <relation id='302'>
                <member type='way' ref='100' role=''/>
                <tag k='type' v='route'/>
                <tag k='route' v='road'/>
                <tag k='network' v='US:NC'/>
                <tag k='ref' v='54'/>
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
