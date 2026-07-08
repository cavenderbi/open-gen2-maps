package org.opensyncmaps.compiler.lmore;

import io.kaitai.struct.ByteBufferKaitaiStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.io.Bigend128;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.opensyncmaps.kaitai.LmoreCachedShapePoint;
import org.opensyncmaps.kaitai.LmoreDataShard;
import org.opensyncmaps.kaitai.LmoreSecondIndex;
import org.opensyncmaps.kaitai.LmoreShapesAttribute;
import org.opensyncmaps.kaitai.LmoreShortcutsIndex;
import org.opensyncmaps.kaitai.LmoreShortcutsStream;
import org.opensyncmaps.kaitai.LmoreTables;
import org.opensyncmaps.kaitai.ShortcutWeight;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.*;

class LmoreMemoryScaleTest {

    @Test
    void testCompactEdgePlacementMapEquivalenceAndKaitaiParity(@TempDir Path tmp) throws Exception {
        // 1. Direct EdgePlacementList contract equivalence against HashMap
        LmoreShapesAndIndexBuilder.EdgePlacementList compact = new LmoreShapesAndIndexBuilder.EdgePlacementList(10);
        Map<Integer, LmoreShapesAndIndexBuilder.EdgePlacement> ref = new HashMap<>();

        assertTrue(compact.isEmpty());
        assertEquals(0, compact.size());
        assertEquals(ref, compact);
        assertEquals(compact, ref);

        int[] indices = {0, 2, 5, 9};
        for (int idx : indices) {
            var ep = new LmoreShapesAndIndexBuilder.EdgePlacement(idx * 3, idx + 1, idx % 4, idx % 7);
            compact.set(idx, ep.recordIdx(), ep.localNodeOrdinal(), ep.ownedOrdinal(), ep.flagIndex());
            ref.put(idx, ep);
        }
        // Overwrite existing key via Map.put
        var updated = new LmoreShapesAndIndexBuilder.EdgePlacement(11, 22, 3, 4);
        assertEquals(ref.put(5, updated), compact.put(5, updated));

        assertEquals(ref.size(), compact.size());
        assertFalse(compact.isEmpty());
        assertEquals(ref, compact);
        assertEquals(compact, ref);
        assertEquals(ref.hashCode(), compact.hashCode());
        assertEquals(ref.entrySet(), compact.entrySet());
        assertEquals(ref.keySet(), compact.keySet());

        for (int k = -1; k <= 11; k++) {
            assertEquals(ref.containsKey(k), compact.containsKey(k));
            assertEquals(ref.get(k), compact.get(k));
        }
        assertFalse(compact.containsKey(null));
        assertNull(compact.get(null));
        assertFalse(compact.containsKey("not-an-int"));
        assertNull(compact.get("not-an-int"));
        assertTrue(compact.containsValue(updated));
        assertFalse(compact.containsValue(new LmoreShapesAndIndexBuilder.EdgePlacement(99, 99, 99, 99)));

        // 2. Kaitai shard & shapes_attribute parity for EdgePlacement values from buildToDirectory
        List<OsmInputReader.OsmRoadSegment> segs = buildMultiTierFixtureSegments();
        Path dir = tmp.resolve("lmore_parity");
        LmoreShapesAndIndexBuilder.BuiltLmoreDirectory built = LmoreShapesAndIndexBuilder.buildToDirectory(
                dir, segs, buildMultiTierFixtureRestrictions(), buildMultiTierFixtureAddresses(),
                RegionProfile.NAUC, true);

        Map<Integer, LmoreShapesAndIndexBuilder.EdgePlacement> placements = built.edgePlacements();
        assertEquals(segs.size(), placements.size());
        Map<Integer, LmoreShapesAndIndexBuilder.EdgePlacement> refCopy = new HashMap<>(placements);
        assertEquals(refCopy, placements);
        assertEquals(placements, refCopy);
        assertEquals(refCopy.hashCode(), placements.hashCode());

        byte[] secIdxBytes = Files.readAllBytes(dir.resolve("second_index.binary"));
        byte[] data0 = Files.readAllBytes(dir.resolve("data.binary0"));
        byte[] attrBin = Files.readAllBytes(dir.resolve("shapes_attribute.binary"));
        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(secIdxBytes));
        secIdx._read();

        Map<Integer, LmoreDataShard> baseShards = new HashMap<>();
        Map<Integer, List<Integer>> baseAttrFlags = new HashMap<>();
        for (int recId = 0; recId < built.baseRecordCount(); recId++) {
            LmoreSecondIndex.IndexRecord rec = secIdx.records().get(recId);
            assertEquals(0, rec.family());
            byte[] slice = Arrays.copyOfRange(data0, (int) rec.dataOffset(), (int) (rec.dataOffset() + rec.dataLength()));
            LmoreDataShard shard = new LmoreDataShard(new ByteBufferKaitaiStream(slice), false);
            shard._read();
            shard._fetchInstances();
            baseShards.put(recId, shard);

            byte[] zlib = Arrays.copyOfRange(attrBin, (int) rec.attrOffset(), (int) (rec.attrOffset() + rec.attrLength()));
            byte[] raw = inflateZlib(zlib);
            LmoreShapesAttribute sa = new LmoreShapesAttribute(new ByteBufferKaitaiStream(raw));
            sa._read();
            sa._fetchInstances();
            baseAttrFlags.put(recId, extractFrameFlagIndices(sa));
        }

        for (int ei = 0; ei < segs.size(); ei++) {
            LmoreShapesAndIndexBuilder.EdgePlacement ep = placements.get(ei);
            assertNotNull(ep);
            LmoreDataShard shard = baseShards.get(ep.recordIdx());
            assertNotNull(shard);
            LmoreDataShard.NodeRecord node = shard.subrecords().get(ep.localNodeOrdinal()).node();
            assertTrue(ep.ownedOrdinal() < node.ownedBodies().size());
            assertTrue(baseAttrFlags.get(ep.recordIdx()).contains(ep.flagIndex()));
        }
    }

    @Test
    void testByteIdenticalOutputAgainstBaselineAndLowSegmentReads(@TempDir Path tmp) throws Exception {
        List<OsmInputReader.OsmRoadSegment> rawSegs = buildMultiTierFixtureSegments();
        List<OsmInputReader.RawTurnRestriction> rests = buildMultiTierFixtureRestrictions();
        List<OsmInputReader.OsmAddressPoint> addrs = buildMultiTierFixtureAddresses();

        // Count segments.get(i) invocations to verify single-pass extraction avoids repeated disk deserializations
        AtomicLong getCalls = new AtomicLong();
        List<OsmInputReader.OsmRoadSegment> countingSegs = new AbstractList<>() {
            @Override
            public OsmInputReader.OsmRoadSegment get(int index) {
                getCalls.incrementAndGet();
                return rawSegs.get(index);
            }

            @Override
            public int size() {
                return rawSegs.size();
            }
        };

        Path dir = tmp.resolve("lmore_baseline");
        LmoreShapesAndIndexBuilder.BuiltLmoreDirectory streamed = LmoreShapesAndIndexBuilder.buildToDirectory(
                dir, countingSegs, rests, addrs, RegionProfile.NAUC, true);

        // Expect <= ~2.5 reads per segment on average (initial sequential pass + single per-cell base pass + few CH steps)
        assertTrue(getCalls.get() <= rawSegs.size() * 3L,
                "Too many segments.get() calls: " + getCalls.get() + " for " + rawSegs.size() + " segments");

        // Verify exact pre-optimization baseline SHA-256 digests across every emitted binary
        assertArrayEquals(new int[]{11, 3, 2, 2, 2, 2}, streamed.tierCounts());
        assertEquals(11, streamed.baseRecordCount());
        assertEquals(11, streamed.nonbaseRecordCount());
        assertEquals(412, streamed.edgePlacements().size());

        assertEquals("3d69cdbed2b9b84e56d9a51daf5a0fbaafb5ad6f5012d74f2cf769e69076151c", sha256(streamed.ecoWeightsBinary()));
        assertEquals("300736fae3a7485a56b56e6b96054e2153c0dd38c607485c15e98e832d796d5c", sha256(streamed.accWeightsBinary()));
        assertEquals("eb5ab661ee049e251326b019abc0035506caf49dbf0dace4353156c373ed5904", sha256(Files.readAllBytes(dir.resolve("tables.binary"))));
        assertEquals("c49d41aa02ec83dd385b6ff9d947a1afe1e262ddb9065a40cf7cd83f3d10e118", sha256(Files.readAllBytes(dir.resolve("common_data.binary"))));
        assertEquals("b5320fb25f48a64f987938a9a29cfb110e838dc6cd063bae89e28a3c7b009bd4", sha256(Files.readAllBytes(dir.resolve("second_index.binary"))));
        assertEquals("eda4ae219f4b018a5d2e7852bf131037bcb2df4fb444676186fd6b03262992ff", sha256(Files.readAllBytes(dir.resolve("shapes_points.binary"))));
        assertEquals("0335d91d2da908189cd27f8d8d30286e93dfe8c70443d8307a33d9b63c636e22", sha256(Files.readAllBytes(dir.resolve("shapes_attribute.binary"))));
        assertEquals("680a1343669184d65486732e31c69089140f5d1271d98f63503c8bd1b9e91a42", sha256(Files.readAllBytes(dir.resolve("shortcuts.binary"))));
        assertEquals("1aca6e05bbbea1c607ba9d51ea140867c85a1b773d68e1f8ab8b6610eecc83c8", sha256(Files.readAllBytes(dir.resolve("shortcuts_index.binary"))));
        assertEquals("847f37884cb399afd35b672f962acc708bfc6885731311c427d16fca55c8d162", sha256(Files.readAllBytes(dir.resolve("cached_shape_point.binary"))));
        assertEquals("3b72a5af46a95f6cca2e2d031eb84b1975347d9b88ed7207538aed819f24f162", sha256(Files.readAllBytes(dir.resolve("data.binary0"))));
        assertEquals("5a50070972c286f6623090f683ed726705cdcbe228d721a38118a206fda543bf", sha256(Files.readAllBytes(dir.resolve("data.binary1"))));
        assertEquals("fe67c820d8fea92a017bce284d8c01e10b0ac0ae3b69473f22f71edb3eb8c89f", sha256(Files.readAllBytes(dir.resolve("data.binary2"))));
        assertEquals("6bb2bfb6608a7a1b16dcfaeb26b59c48d62fb6aaea4a5b86df320ef7fd06f33f", sha256(Files.readAllBytes(dir.resolve("data.binary3"))));
        assertEquals("5a61d5f38ee169d208ce2a568201d71eabd743b5ef83a8784fd4d4f7c6b486b7", sha256(Files.readAllBytes(dir.resolve("data.binary4"))));
        assertEquals("ec0ad9ab7bd97ec666825da7438f1e4150e14cfa936388eb86c81c9a3bdaa3fc", sha256(Files.readAllBytes(dir.resolve("data.binary5"))));

        // Also confirm in-memory build(...) matches buildToDirectory(...) byte-for-byte
        LmoreShapesAndIndexBuilder.BuiltLmoreDataset mem =
                LmoreShapesAndIndexBuilder.build(rawSegs, rests, addrs, RegionProfile.NAUC, true);
        assertArrayEquals(mem.tablesBinary(), Files.readAllBytes(dir.resolve("tables.binary")));
        assertArrayEquals(mem.commonDataBinary(), Files.readAllBytes(dir.resolve("common_data.binary")));
        assertArrayEquals(mem.secondIndexBinary(), Files.readAllBytes(dir.resolve("second_index.binary")));
        assertArrayEquals(mem.dataBinary0(), Files.readAllBytes(dir.resolve("data.binary0")));
        for (int f = 1; f < mem.tierCounts().length; f++) {
            assertArrayEquals(mem.nonbaseDataBinaries().get(f - 1), Files.readAllBytes(dir.resolve("data.binary" + f)));
        }
        assertArrayEquals(mem.shapesPointsBinary(), Files.readAllBytes(dir.resolve("shapes_points.binary")));
        assertArrayEquals(mem.shapesAttributeBinary(), Files.readAllBytes(dir.resolve("shapes_attribute.binary")));
        assertArrayEquals(mem.shortcutsBinary(), Files.readAllBytes(dir.resolve("shortcuts.binary")));
        assertArrayEquals(mem.shortcutsIndexBinary(), Files.readAllBytes(dir.resolve("shortcuts_index.binary")));
        assertArrayEquals(mem.cachedShapePointBinary(), Files.readAllBytes(dir.resolve("cached_shape_point.binary")));
        assertEquals(mem.edgePlacements(), streamed.edgePlacements());
    }

    @Test
    void testScaleStressTest6000EdgesAndHousePointsPassesKaitai(@TempDir Path tmp) throws Exception {
        // 55x55 grid (6,050 edges) + multi-tier arterial corridors + 1,200 house points + restrictions + long roads
        List<OsmInputReader.OsmRoadSegment> segs = new ArrayList<>(6_200);
        int nextWay = 10_000;
        int gridRows = 55;
        int gridCols = 55;
        for (int r = 0; r < gridRows; r++) {
            for (int c = 0; c < gridCols; c++) {
                long n0 = 100_000L + r * 100L + c;
                long nRight = 100_000L + r * 100L + (c + 1);
                long nUp = 100_000L + (r + 1) * 100L + c;
                int lat0 = 35_70000 + r * 80;
                int lon0 = -78_90000 + c * 80;
                String hw = (r % 10 == 0) ? "tertiary" : "residential";
                int spd = hw.equals("tertiary") ? 55 : 35;
                List<String> hn = (c % 5 == 0) ? List.of((101 + c * 2) + "-" + (109 + c * 2)) : List.of();
                segs.add(makeSeg(nextWay++, n0, nRight, lat0, lon0, lat0, lon0 + 80,
                        80, hw, "Row St " + r, "", spd, false, hn));
                segs.add(makeSeg(nextWay++, n0, nUp, lat0, lon0, lat0 + 80, lon0,
                        80, hw, "Col Ave " + c, "", spd, false, List.of()));
            }
        }
        // Multi-tier primary & motorway arterial spine attached to the grid
        for (int i = 0; i < 12; i++) {
            long a = 1L + i;
            long b = 2L + i;
            String hw = i < 6 ? "primary" : "motorway";
            int len = (i == 0) ? 11_200 : 1_500;
            segs.add(makeSeg(nextWay++, a, b,
                    35_70000, -78_90000 + i * 400,
                    35_70000, -78_90000 + (i + 1) * 400,
                    len, hw, hw.equals("primary") ? "Capital Blvd" : "Interstate 440",
                    hw.equals("primary") ? "US 1" : "I 440",
                    hw.equals("primary") ? 75 : 105, hw.equals("motorway"), List.of()));
        }
        // Connect grid corner and midpoint to arterial spine
        segs.add(makeSeg(nextWay++, 1L, 100_000L, 35_70000, -78_90000, 35_70000, -78_90000,
                50, "residential", "Connector A", "", 35, false, List.of()));
        segs.add(makeSeg(nextWay++, 7L, 100_030L, 35_70000, -78_90000 + 6 * 400, 35_70000, -78_90000 + 30 * 80,
                150, "tertiary", "Connector B", "", 55, false, List.of()));

        assertTrue(segs.size() > 6_000);

        List<OsmInputReader.RawTurnRestriction> rests = List.of(
                new OsmInputReader.RawTurnRestriction(1L, "no_left_turn", 10_000L, 100_001L, -1L, 10_002L),
                new OsmInputReader.RawTurnRestriction(2L, "no_u_turn", 10_010L, 100_005L, -1L, 10_012L)
        );

        List<OsmInputReader.OsmAddressPoint> addrs = new ArrayList<>(1_200);
        for (int i = 0; i < 1_200; i++) {
            int r = (i * 7) % gridRows;
            int c = (i * 13) % gridCols;
            int lat = 35_70000 + r * 80 + ((i % 2 == 0) ? 15 : -15);
            int lon = -78_90000 + c * 80 + 40;
            addrs.add(new OsmInputReader.OsmAddressPoint(
                    500_000L + i, lat, lon, 100 + i, "Row St " + r, "Cary", "NC", "27513", "USA"));
        }

        Path dir = tmp.resolve("lmore_scale");
        long t0 = System.nanoTime();
        LmoreShapesAndIndexBuilder.BuiltLmoreDirectory res =
                LmoreShapesAndIndexBuilder.buildToDirectory(dir, segs, rests, addrs, RegionProfile.NAUC, true);
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000L;

        assertTrue(elapsedMs < 30_000L, "Scale test took too long: " + elapsedMs + " ms");
        assertEquals(segs.size(), res.edgePlacements().size());
        assertTrue(res.tierCounts().length >= 3, "Expected multi-level CH tiers, got " + Arrays.toString(res.tierCounts()));
        assertTrue(res.baseRecordCount() >= 10, "Expected balanced quadtree subdivision into many base cells");
        assertTrue(res.shortcutsBytes() > 0);
        assertTrue(res.cachedShapePointBytes() > 0);

        // Kaitai validation of all generated structures
        LmoreTables ktTables = new LmoreTables(new ByteBufferKaitaiStream(Files.readAllBytes(dir.resolve("tables.binary"))));
        ktTables._read();
        assertEquals(5, ktTables.tables().size());

        byte[] secIdxBytes = Files.readAllBytes(dir.resolve("second_index.binary"));
        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(secIdxBytes));
        secIdx._read();
        assertEquals(res.recordCount(), secIdx.records().size());

        byte[][] tierBins = new byte[res.tierCounts().length][];
        for (int f = 0; f < res.tierCounts().length; f++) {
            tierBins[f] = Files.readAllBytes(dir.resolve("data.binary" + f));
        }
        byte[] attrBin = Files.readAllBytes(dir.resolve("shapes_attribute.binary"));
        byte[] shortcutsBin = Files.readAllBytes(dir.resolve("shortcuts.binary"));

        int[] observedCounts = new int[res.tierCounts().length];
        int validatedShards = 0;
        int validatedStreams = 0;
        for (LmoreSecondIndex.IndexRecord rec : secIdx.records()) {
            int fam = rec.family();
            observedCounts[fam]++;
            byte[] bin = tierBins[fam];
            byte[] slice = Arrays.copyOfRange(bin, (int) rec.dataOffset(), (int) (rec.dataOffset() + rec.dataLength()));
            LmoreDataShard shard = new LmoreDataShard(new ByteBufferKaitaiStream(slice), fam != 0);
            shard._read();
            shard._fetchInstances();
            assertEquals(shard.count(), shard.subrecords().size());
            validatedShards++;

            if (fam == 0 && rec.attrLength() > 0) {
                byte[] zlib = Arrays.copyOfRange(attrBin, (int) rec.attrOffset(), (int) (rec.attrOffset() + rec.attrLength()));
                LmoreShapesAttribute sa = new LmoreShapesAttribute(new ByteBufferKaitaiStream(inflateZlib(zlib)));
                sa._read();
                sa._fetchInstances();
                assertFalse(sa.segmentSection().strings().segBlocks().isEmpty());
            }

            if (fam > 0) {
                CanonicalHuffmanTable table4 = CanonicalHuffmanTable.fromKaitai(ktTables.tables().get(4));
                long scBase = shard.preamble().shortcutBaseOffset();
                for (var sub : shard.subrecords()) {
                    for (LmoreDataShard.OwnedEdgeBody body : sub.node().ownedBodies()) {
                        if (!body.isCompressed()) continue;
                        long relOff = extractShortcutStreamOffset(body.huffmanAndTailRaw(), table4);
                        LmoreShortcutsStream stream = new LmoreShortcutsStream(
                                new ByteBufferKaitaiStream(Arrays.copyOfRange(
                                        shortcutsBin, (int) (scBase + relOff), shortcutsBin.length)));
                        stream._read();
                        assertTrue(stream.stepCount().value() >= 2);
                        assertEquals(stream.stepCount().value(), stream.steps().size());
                        validatedStreams++;
                    }
                }
            }
        }
        assertArrayEquals(res.tierCounts(), observedCounts);
        assertEquals(res.recordCount(), validatedShards);
        assertTrue(validatedStreams > 0);

        LmoreShortcutsIndex sIdx = new LmoreShortcutsIndex(
                new ByteBufferKaitaiStream(Files.readAllBytes(dir.resolve("shortcuts_index.binary"))));
        sIdx._read();
        assertTrue(sIdx.sectionCount() >= 1);

        ShortcutWeight eco = new ShortcutWeight(new ByteBufferKaitaiStream(res.ecoWeightsBinary()));
        eco._read();
        assertFalse(eco.entries().isEmpty());

        byte[] cachedBin = Files.readAllBytes(dir.resolve("cached_shape_point.binary"));
        LmoreCachedShapePoint csp = new LmoreCachedShapePoint(new ByteBufferKaitaiStream(cachedBin));
        csp._read();
        assertTrue(csp.pointCount() >= 2);
    }

    private static List<OsmInputReader.OsmRoadSegment> buildMultiTierFixtureSegments() {
        List<OsmInputReader.OsmRoadSegment> segs = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            segs.add(makeSeg(100 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 800,
                    35_78000, -78_80000 + i * 800,
                    i == 1 ? 10_500 : 800, "tertiary", "Tertiary Way", "", 55, false,
                    i == 2 ? List.of("101-115") : List.of()));
        }
        for (int i = 7; i <= 10; i++) {
            segs.add(makeSeg(200 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 800,
                    35_78000, -78_80000 + i * 800,
                    1200, "primary", "Primary Blvd", "NC 54", 75, false, List.of()));
        }
        for (int i = 11; i <= 14; i++) {
            segs.add(makeSeg(300 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 800,
                    35_78000, -78_80000 + i * 800,
                    1800, "motorway", "Interstate 40", "I 40", 105, true, List.of()));
        }
        segs.add(makeSeg(401, 1, 2001, 35_78000, -78_80000, 35_78500, -78_80000, 550, "residential", "Oakwood Ave", "", 40, false, List.of()));
        segs.add(makeSeg(402, 2001, 2002, 35_78500, -78_80000, 35_78500, -78_79500, 450, "residential", "Pine St", "", 40, false, List.of()));
        segs.add(makeSeg(403, 2001, 2003, 35_78500, -78_80000, 35_79000, -78_80000, 450, "residential", "Oakwood Ave", "", 40, false, List.of()));
        segs.add(makeSeg(404, 7, 1002, 35_78000, -78_80000 + 6 * 800, 35_78500, -78_80000 + 6 * 800, 550, "residential", "Spur B", "", 40, false, List.of()));
        segs.add(makeSeg(405, 11, 1003, 35_78000, -78_80000 + 10 * 800, 35_78500, -78_80000 + 10 * 800, 550, "residential", "Spur C", "", 40, false, List.of()));
        segs.add(makeSeg(406, 15, 1004, 35_78000, -78_80000 + 14 * 800, 35_78500, -78_80000 + 14 * 800, 550, "residential", "Spur D", "", 40, false, List.of()));

        int nextWay = 1000;
        int baseNode = 5000;
        for (int r = 0; r < 14; r++) {
            for (int c = 0; c < 14; c++) {
                int n0 = baseNode + r * 20 + c;
                int nRight = baseNode + r * 20 + (c + 1);
                int nUp = baseNode + (r + 1) * 20 + c;
                int lat0 = 35_78200 + r * 50;
                int lon0 = -78_79000 + c * 50;
                segs.add(makeSeg(nextWay++, n0, nRight, lat0, lon0, lat0, lon0 + 50, 60, "residential", "Grid St " + r, "", 35, false, List.of()));
                segs.add(makeSeg(nextWay++, n0, nUp, lat0, lon0, lat0 + 50, lon0, 60, "residential", "Grid Ave " + c, "", 35, false, List.of()));
            }
        }
        return segs;
    }

    private static List<OsmInputReader.RawTurnRestriction> buildMultiTierFixtureRestrictions() {
        return List.of(
                new OsmInputReader.RawTurnRestriction(9001L, "no_left_turn", 401L, 2001L, -1L, 402L),
                new OsmInputReader.RawTurnRestriction(9002L, "no_u_turn", 101L, 7L, -1L, 207L)
        );
    }

    private static List<OsmInputReader.OsmAddressPoint> buildMultiTierFixtureAddresses() {
        return List.of(
                new OsmInputReader.OsmAddressPoint(8001L, 35_78100, -78_79600, 10, "Primary Blvd", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(8002L, 35_77900, -78_79600, 11, "Primary Blvd", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(8003L, 35_78250, -78_80100, 21, "Oakwood Ave", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(8004L, 35_78250, -78_79900, 22, "Oakwood Ave", "Cary", "NC", "27513", "USA")
        );
    }

    private static OsmInputReader.OsmRoadSegment makeSeg(
            long wayId, long n0, long n1,
            int lat0, int lon0, int lat1, int lon1,
            int lenM, String hw, String name, String ref, int speedKph, boolean oneWay,
            List<String> houseNumbers) {
        int midLat = (lat0 + lat1) / 2;
        int midLon = (lon0 + lon1) / 2;
        List<OsmInputReader.FixedPoint> pts = List.of(
                new OsmInputReader.FixedPoint(lat0, lon0),
                new OsmInputReader.FixedPoint(midLat, midLon),
                new OsmInputReader.FixedPoint(lat1, lon1)
        );
        RoutingSemantics.RoadAttributes attr = RoutingSemantics.classifyRoad(
                Map.of("highway", hw, "maxspeed", speedKph + " km/h"));
        return new OsmInputReader.OsmRoadSegment(
                wayId, 0, n0, n1, pts, lenM, hw, name, ref,
                true, !oneWay, false, speedKph, attr,
                "Cary", "NC", "Wake", "USA", "27513", houseNumbers);
    }

    private static List<Integer> extractFrameFlagIndices(LmoreShapesAttribute sa) {
        byte[] tailAndFrames = sa.tailAndTrailingRaw();
        int pos = 0;
        long tailCount = sa.tailEntryCount().value();
        for (long t = 0; t < tailCount; t++) {
            pos += Bigend128.decodeUnsigned(tailAndFrames, pos).bytesRead();
            Bigend128.DecodeResult sIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
            pos += sIdx.bytesRead();
            int valCount = switch ((int) sIdx.value()) {
                case 0 -> 2;
                case 1 -> 4;
                case 2 -> 3;
                case 3 -> 5;
                default -> throw new IllegalStateException("Unexpected schema " + sIdx.value());
            };
            for (int v = 0; v < valCount; v++) {
                pos += Bigend128.decodeUnsigned(tailAndFrames, pos).bytesRead();
            }
        }
        List<Integer> flags = new ArrayList<>();
        while (pos < tailAndFrames.length) {
            Bigend128.DecodeResult fLen = Bigend128.decodeUnsigned(tailAndFrames, pos);
            pos += fLen.bytesRead();
            flags.add(tailAndFrames[pos] & 0xff);
            pos += (int) fLen.value();
        }
        return flags;
    }

    private static long extractShortcutStreamOffset(byte[] huffAndTailRaw, CanonicalHuffmanTable table4) {
        int peek = 0;
        for (int i = 0; i < 4; i++) {
            int b = i < huffAndTailRaw.length ? (huffAndTailRaw[i] & 0xff) : 0;
            peek = (peek << 8) | b;
        }
        int codePeek = peek << 2;
        int pos;
        try {
            CanonicalHuffmanTable.DecodedSymbol d = table4.decode(codePeek);
            pos = (2 + d.bitLength() + 7) / 8;
        } catch (IllegalStateException sentinel) {
            int bitLen = table4.encodeSentinel().bitLength();
            pos = (2 + bitLen + 7) / 8 + 2;
        }
        return Bigend128.decodeUnsigned(huffAndTailRaw, pos).value();
    }

    private static byte[] inflateZlib(byte[] zlib) throws Exception {
        Inflater inf = new Inflater();
        inf.setInput(zlib);
        ByteArrayOutputStream out = new ByteArrayOutputStream(zlib.length * 2);
        byte[] buf = new byte[4096];
        while (!inf.finished()) {
            int n = inf.inflate(buf);
            if (n == 0 && inf.needsInput()) break;
            out.write(buf, 0, n);
        }
        inf.end();
        return out.toByteArray();
    }

    private static String sha256(byte[] b) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
    }
}
