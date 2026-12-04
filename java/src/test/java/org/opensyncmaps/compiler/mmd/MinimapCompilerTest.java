package org.opensyncmaps.compiler.mmd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.osm.GeoJsonRegion;
import org.opensyncmaps.compiler.osm.InMemoryNodeStore;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.kaitai.MinimapMmd;

class MinimapCompilerTest {
    private static final Path DEARBORN_OSM =
            Path.of("/home/cavenderbi/cerf/build/research/osm-minimaps/dearborn.osm");

    @Test
    void compilesAllTwelveLevelsFromDearbornAndRoundTripsKaitai(@TempDir Path tmp) throws Exception {
        if (!Files.exists(DEARBORN_OSM)) {
            return;
        }
        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options opts = new OsmInputReader.Options();
        opts.defaultState = "MI";
        opts.defaultCounty = "Wayne";
        OsmInputReader.OsmDataset ds;
        try (InMemoryNodeStore store = new InMemoryNodeStore()) {
            ds = reader.read(DEARBORN_OSM, store, opts);
        }
        Path mmdDir = tmp.resolve("minimap");
        MinimapCompiler.CompilationResult res =
                MinimapCompiler.compileAllLevels(ds.minimapFeatures, mmdDir, 512, 12);
        assertEquals(12, res.filesWritten().size());

        int totalLeafSectionsSeen = 0;
        for (int i = 0; i < MinimapCompiler.PYRAMID_LEVELS.length; i++) {
            int level = MinimapCompiler.PYRAMID_LEVELS[i];
            Path p = res.filesWritten().get(i);
            assertTrue(Files.exists(p), "missing " + p);
            try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(p)) {
                MinimapMmd parsed = new MinimapMmd(ks);
                parsed._read();
                assertEquals(level == 2 ? 3 : level, parsed.declaredLevel());
                assertEquals(res.treeNodesPerLevel()[i], parsed.totalNodes());
                for (MinimapMmd.NodeEntry node : parsed.allNodes()) {
                    if (!node.isBranch() && node.span() > 0) {
                        MinimapMmd.LeafEnvelope leaf = node.leaf();
                        assertTrue(leaf.sectionCount() > 0);
                        for (MinimapMmd.SectionDescriptor sd : leaf.descriptors()) {
                            MinimapMmd.SectionRecord sr = sd.body();
                            String kind = sr.metadata().sectionType();
                            assertFalse(kind.isEmpty());
                            if (!"P".equals(kind)) {
                                MinimapMmd.CoordStream geom = sr.geometry();
                                assertTrue(geom.pointCount() >= 2);
                                int pt = 0;
                                for (MinimapMmd.CoordDelta d : geom.deltasBlock().deltas()) {
                                    // Verify decoded delta stays bounded
                                    assertTrue(Math.abs(d.signedDelta()) < 10_000_000L);
                                    pt++;
                                }
                                assertEquals(geom.coordCount(), pt);
                            }
                            totalLeafSectionsSeen++;
                        }
                    }
                }
            }
        }
        assertTrue(totalLeafSectionsSeen > 500, "leaf sections=" + totalLeafSectionsSeen);
    }

    @Test
    void splitsDepthEightBranchesIntoLazyDirectory(@TempDir Path tmp) throws Exception {
        List<OsmInputReader.MinimapFeature> features = new ArrayList<>();
        // Spread 1,200 short roads across a 2x2 degree grid so adaptive quadtree exceeds depth 8
        for (int i = 0; i < 1200; i++) {
            int lat = 34_000_000 + (i / 35) * 5_000;
            int lon = -80_000_000 + (i % 35) * 5_000;
            LineString line = GeoJsonRegion.GEOMETRY_FACTORY.createLineString(new Coordinate[]{
                new Coordinate(lat, lon),
                new Coordinate(lat + 500, lon + 500)
            });
            features.add(new OsmInputReader.MinimapFeature(
                    "way/" + i, 'R', 0, line, "Road " + i, "residential", "name", ""));
        }
        Path out = tmp.resolve("D1_L2_0.mmd");
        MinimapCompiler.LevelStats stats = MinimapCompiler.compileSingleLevelToFile(
                features, out, 2, 2, 11, "2026-12-03T00:00:00Z");
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(out)) {
            MinimapMmd parsed = new MinimapMmd(ks);
            parsed._read();
            assertEquals(stats.totalNodes(), parsed.totalNodes());
            assertTrue(parsed.residentNodes() < parsed.totalNodes(),
                    "expected lazy split: resident=" + parsed.residentNodes() + " total=" + parsed.totalNodes());
            List<MinimapMmd.NodeEntry> all = parsed.allNodes();
            int lazyBranches = 0;
            for (int i = 0; i < parsed.residentNodes(); i++) {
                MinimapMmd.NodeEntry n = all.get(i);
                if (n.isBranch() && n.firstChild() >= parsed.residentNodes()) {
                    assertTrue(n.span() > 0, "depth-8 lazy branch must carry subtree node count in span");
                    assertTrue(n.firstChild() + n.span() <= parsed.totalNodes());
                    lazyBranches++;
                }
            }
            assertTrue(lazyBranches > 0, "expected at least one depth-8 lazy branch");
            // Verify every non-empty leaf across resident + lazy regions parses cleanly
            int nonEmptyLeaves = 0;
            for (MinimapMmd.NodeEntry n : all) {
                if (!n.isBranch() && n.span() > 0) {
                    assertTrue(n.leaf().sectionCount() > 0);
                    nonEmptyLeaves++;
                }
            }
            assertTrue(nonEmptyLeaves > 0);
        }
    }
}
