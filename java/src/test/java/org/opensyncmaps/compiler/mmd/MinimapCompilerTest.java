package org.opensyncmaps.compiler.mmd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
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
}
