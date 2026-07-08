package org.opensyncmaps.compiler.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.prep.PreparedGeometry;

class OsmIngestTest {
    private static final Path DEARBORN_OSM =
            Path.of("/home/cavenderbi/cerf/build/research/osm-minimaps/dearborn.osm");
    private static final Path WAKE_PBF =
            Path.of("/home/cavenderbi/cerf/build/research/wake-routing/wake-county.osm.pbf");
    private static final Path WAKE_GEOJSON =
            Path.of("/home/cavenderbi/cerf/build/research/wake-routing/wake-county.osm.geojson");

    @Test
    void streamsDearbornXmlWithRocksDbAndInMemoryStores() throws Exception {
        if (!Files.exists(DEARBORN_OSM)) {
            return;
        }
        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options opts = new OsmInputReader.Options();
        opts.defaultState = "MI";
        opts.defaultCounty = "Wayne";
        OsmInputReader.OsmDataset memDs;
        try (InMemoryNodeStore memStore = new InMemoryNodeStore()) {
            memDs = reader.read(DEARBORN_OSM, memStore, opts);
            assertTrue(memDs.nodesScanned > 1_000);
            assertTrue(memDs.roadSegments.size() > 500, "expected routable road segments");
            assertTrue(memDs.minimapFeatures.size() > 500, "expected minimap features");
            assertTrue(memDs.minLatE5 < memDs.maxLatE5 && memDs.minLonE5 < memDs.maxLonE5);
        }
        try (RocksDbNodeStore rocksStore = RocksDbNodeStore.openTemp("osm-dearborn-rocks-")) {
            OsmInputReader.OsmDataset rocksDs = reader.read(DEARBORN_OSM, rocksStore, opts);
            assertEquals(memDs.roadSegments.size(), rocksDs.roadSegments.size());
            assertEquals(memDs.minimapFeatures.size(), rocksDs.minimapFeatures.size());
        }
    }

    @Test
    void streamsWakeCountyPbfClipped() throws Exception {
        if (!Files.exists(WAKE_PBF) || !Files.exists(WAKE_GEOJSON)) {
            return;
        }
        PreparedGeometry wakeClip = GeoJsonRegion.loadPreparedE5(WAKE_GEOJSON);
        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options opts = new OsmInputReader.Options();
        opts.clipRegion = wakeClip;
        opts.defaultState = "NC";
        opts.defaultCounty = "Wake";
        try (InMemoryNodeStore store = new InMemoryNodeStore(4_000_000)) {
            OsmInputReader.OsmDataset ds = reader.read(WAKE_PBF, store, opts);
            assertTrue(ds.nodesScanned > 100_000, "nodes=" + ds.nodesScanned);
            assertFalse(ds.roadSegments.isEmpty(), "expected Wake County road segments");
            assertFalse(ds.minimapFeatures.isEmpty(), "expected Wake County minimap features");
            assertTrue(ds.maxLatE5 >= 3_550_000 && ds.minLatE5 <= 3_615_000,
                    "bounds lat [" + ds.minLatE5 + "," + ds.maxLatE5 + "]");
            assertTrue(ds.maxLonE5 >= -7_900_000 && ds.minLonE5 <= -7_825_000,
                    "bounds lon [" + ds.minLonE5 + "," + ds.maxLonE5 + "]");
            assertFalse(ds.pois.isEmpty(), "expected clipped Wake POIs");
        }
    }
}
