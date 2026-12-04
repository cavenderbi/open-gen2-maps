package org.opensyncmaps.compiler.mmd;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.simplify.TopologyPreservingSimplifier;
import org.opensyncmaps.compiler.io.PagedChannelWriter;
import org.opensyncmaps.compiler.osm.GeoJsonRegion;
import org.opensyncmaps.compiler.osm.OsmInputReader;

/**
 * Compiler emitting all 12 Ford SYNC 2 minimap pyramid levels ({@code D1_L2_0.mmd},
 * {@code D1_L4_0.mmd .. D1_L14_0.mmd}) compatible with {@code minimap_mmd.ksy}.
 */
public final class MinimapCompiler {
    public static final int[] PYRAMID_LEVELS = {2, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14};
    private static final int HEADER_SIZE = 136;
    private static final int NODE_STRIDE = 30;
    private static final int RESIDENT_MAX_DEPTH = 8;
    private static final int WORLD_SOUTH = -8_505_112;
    private static final int WORLD_WEST = -18_000_000;
    private static final int WORLD_NORTH = 8_505_112;
    private static final int WORLD_EAST = 18_000_000;
    private static final long MAX_U32_OFFSET = 0xfffffffeL;
    private static final long FAT32_MAX_BYTES = 0xffffffffL;

    private static final Map<String, Integer> ROAD_PRIORITY_RANK = Map.ofEntries(
            Map.entry("motorway", 5),
            Map.entry("motorway_link", 5),
            Map.entry("trunk", 4),
            Map.entry("trunk_link", 4),
            Map.entry("primary", 3),
            Map.entry("primary_link", 3),
            Map.entry("secondary", 2),
            Map.entry("secondary_link", 2),
            Map.entry("tertiary", 2),
            Map.entry("tertiary_link", 2),
            Map.entry("unclassified", 1),
            Map.entry("residential", 1),
            Map.entry("living_street", 1),
            Map.entry("service", 1));

    public record CompilationResult(List<Path> filesWritten, int[] treeNodesPerLevel, long[] bytesPerLevel) {}

    public record LevelStats(int totalNodes, long bytesWritten, String md5Hex) {}

    private static final class ScratchSectionTable {
        int count;
        int[] minLat = new int[1024];
        int[] minLon = new int[1024];
        int[] maxLat = new int[1024];
        int[] maxLon = new int[1024];
        long[] scratchOffset = new long[1024];
        int[] scratchLength = new int[1024];
        byte[] priorityBucket = new byte[1024]; // 0..4 for roads rank 5..1, 5 for non-roads
        float[] geomLength = new float[1024];

        void add(int minLatE5, int minLonE5, int maxLatE5, int maxLonE5,
                 long offset, int length, byte bucket, float gLen) {
            if (count == minLat.length) {
                int next = minLat.length * 2;
                minLat = Arrays.copyOf(minLat, next);
                minLon = Arrays.copyOf(minLon, next);
                maxLat = Arrays.copyOf(maxLat, next);
                maxLon = Arrays.copyOf(maxLon, next);
                scratchOffset = Arrays.copyOf(scratchOffset, next);
                scratchLength = Arrays.copyOf(scratchLength, next);
                priorityBucket = Arrays.copyOf(priorityBucket, next);
                geomLength = Arrays.copyOf(geomLength, next);
            }
            int i = count++;
            minLat[i] = minLatE5;
            minLon[i] = minLonE5;
            maxLat[i] = maxLatE5;
            maxLon[i] = maxLonE5;
            scratchOffset[i] = offset;
            scratchLength[i] = length;
            priorityBucket[i] = bucket;
            geomLength[i] = gLen;
        }
    }

    private static final class QuadNode {
        final int south, west, north, east;
        final int depth;
        int[] itemIndices;
        final List<QuadNode> children = new ArrayList<>(4);
        int index;
        int lazySubtreeCount = 0;
        long leafOffset = -1;
        long leafSpan = 0;

        QuadNode(int south, int west, int north, int east, int depth, int[] itemIndices) {
            this.south = south;
            this.west = west;
            this.north = north;
            this.east = east;
            this.depth = depth;
            this.itemIndices = itemIndices;
        }
    }

    private MinimapCompiler() {}

    public static CompilationResult compileAllLevels(
            List<OsmInputReader.MinimapFeature> sourceFeatures,
            Path minimapDir,
            int leafTarget,
            int maxDepth) throws IOException {
        Files.createDirectories(minimapDir);
        int numLevels = PYRAMID_LEVELS.length;
        List<Path> files = new ArrayList<>(numLevels);
        int[] treeNodes = new int[numLevels];
        long[] byteCounts = new long[numLevels];
        String isoNow = DateTimeFormatter.ISO_INSTANT.format(Instant.now());
        if (isoNow.length() > 23) {
            isoNow = isoNow.substring(0, 23);
        }

        Path[] scratchPaths = new Path[numLevels];
        ScratchSectionTable[] tables = new ScratchSectionTable[numLevels];
        long[] scratchBytes = new long[numLevels];
        for (int li = 0; li < numLevels; li++) {
            int level = PYRAMID_LEVELS[li];
            files.add(minimapDir.resolve("D1_L" + level + "_0.mmd"));
            scratchPaths[li] = Files.createTempFile(minimapDir, ".mmd-lvl" + level + "-", ".tmp");
            tables[li] = new ScratchSectionTable();
        }

        try {
            spillAllLevelsPreparedSections(sourceFeatures, scratchPaths, tables, scratchBytes);

            final String finalIsoNow = isoNow;
            int threads = Math.min(2, Math.max(1, Runtime.getRuntime().availableProcessors()));
            java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(threads, r -> {
                Thread t = new Thread(r, "mmd-level-worker");
                t.setDaemon(true);
                return t;
            });
            try {
                @SuppressWarnings("unchecked")
                java.util.concurrent.Future<LevelStats>[] futs = new java.util.concurrent.Future[numLevels];
                for (int li = 0; li < numLevels; li++) {
                    final int idx = li;
                    futs[li] = pool.submit(() -> {
                        LevelStats stats = buildMmdFromScratch(
                                tables[idx], scratchPaths[idx], scratchBytes[idx],
                                files.get(idx), PYRAMID_LEVELS[idx], leafTarget, maxDepth, finalIsoNow);
                        tables[idx] = null;
                        Files.deleteIfExists(scratchPaths[idx]);
                        return stats;
                    });
                }
                for (int li = 0; li < numLevels; li++) {
                    LevelStats stats = futs[li].get();
                    treeNodes[li] = stats.totalNodes();
                    byteCounts[li] = stats.bytesWritten();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted during minimap compilation", e);
            } catch (java.util.concurrent.ExecutionException e) {
                if (e.getCause() instanceof IOException ioe) {
                    throw ioe;
                }
                throw new IOException("Minimap level compilation failed", e.getCause());
            } finally {
                pool.shutdownNow();
            }
            return new CompilationResult(files, treeNodes, byteCounts);
        } finally {
            for (Path sp : scratchPaths) {
                if (sp != null) {
                    Files.deleteIfExists(sp);
                }
            }
        }
    }

    public static byte[] compileSingleLevel(
            List<OsmInputReader.MinimapFeature> sourceFeatures,
            int level,
            int leafTarget,
            int maxDepth,
            String timestamp) {
        Path tmp = null;
        try {
            tmp = Files.createTempFile("minimap-lvl-" + level + "-", ".mmd");
            compileSingleLevelToFile(sourceFeatures, tmp, level, leafTarget, maxDepth, timestamp);
            return Files.readAllBytes(tmp);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed compiling minimap level " + level, e);
        } finally {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                }
            }
        }
    }

    /**
     * Compiles a single minimap pyramid level directly to {@code outPath} via {@link PagedChannelWriter},
     * avoiding monolithic {@code byte[]} / {@code ByteBuffer} heap allocations on large regions.
     */
    public static LevelStats compileSingleLevelToFile(
            List<OsmInputReader.MinimapFeature> sourceFeatures,
            Path outPath,
            int level,
            int leafTarget,
            int maxDepth,
            String timestamp) throws IOException {
        Path parentDir = outPath.getParent();
        if (parentDir != null) {
            Files.createDirectories(parentDir);
        }
        Path scratchDir = (parentDir != null && Files.isDirectory(parentDir))
                ? parentDir
                : Path.of(System.getProperty("java.io.tmpdir", "/tmp"));
        Path scratchPath = Files.createTempFile(scratchDir, ".mmd-lvl" + level + "-", ".tmp");

        try {
            ScratchSectionTable table = new ScratchSectionTable();
            long scratchBytes = spillPreparedSections(sourceFeatures, level, scratchPath, table);
            return buildMmdFromScratch(table, scratchPath, scratchBytes, outPath, level, leafTarget, maxDepth, timestamp);
        } finally {
            Files.deleteIfExists(scratchPath);
        }
    }

    private static LevelStats buildMmdFromScratch(
            ScratchSectionTable table,
            Path scratchPath,
            long scratchBytes,
            Path outPath,
            int level,
            int leafTarget,
            int maxDepth,
            String timestamp) throws IOException {
            int[] orderedIndices = buildPriorityOrder(table);
            QuadNode root = buildAdaptiveQuadtree(table, orderedIndices, leafTarget, maxDepth);
            // Release draw-order helper arrays once sorted quadtree indices are constructed
            table.priorityBucket = null;
            table.geomLength = null;

            List<QuadNode> bfsNodes = new ArrayList<>();
            bfsNodes.add(root);
            for (int i = 0; i < bfsNodes.size(); i++) {
                QuadNode cur = bfsNodes.get(i);
                if (cur.depth < RESIDENT_MAX_DEPTH && !cur.children.isEmpty()) {
                    bfsNodes.addAll(cur.children);
                }
            }
            int residentNodes = bfsNodes.size();
            for (int i = 0; i < residentNodes; i++) {
                QuadNode branch = bfsNodes.get(i);
                if (branch.depth == RESIDENT_MAX_DEPTH && !branch.children.isEmpty()) {
                    int subStart = bfsNodes.size();
                    bfsNodes.addAll(branch.children);
                    for (int j = subStart; j < bfsNodes.size(); j++) {
                        QuadNode desc = bfsNodes.get(j);
                        if (!desc.children.isEmpty()) {
                            bfsNodes.addAll(desc.children);
                        }
                    }
                    branch.lazySubtreeCount = bfsNodes.size() - subStart;
                }
            }
            for (int i = 0; i < bfsNodes.size(); i++) {
                bfsNodes.get(i).index = i;
            }

            int totalNodes = bfsNodes.size();
            long payloadOrigin = HEADER_SIZE + (long) totalNodes * NODE_STRIDE;

            try (FileChannel scratchIn = scratchBytes > 0
                    ? FileChannel.open(scratchPath, StandardOpenOption.READ) : null;
                 PagedChannelWriter writer = PagedChannelWriter.open(outPath)) {
                // 136-byte header matching minimap_mmd.ksy (v0.91, 30B nodes)
                byte[] header = new byte[HEADER_SIZE];
                ByteBuffer hdrBuf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
                hdrBuf.put("Mini Map Data Engine0.91".getBytes(StandardCharsets.US_ASCII));
                hdrBuf.position(100);
                String ts = timestamp != null ? timestamp : "";
                byte[] tsBytes = ts.getBytes(StandardCharsets.US_ASCII);
                hdrBuf.put(tsBytes, 0, Math.min(23, tsBytes.length));
                hdrBuf.position(124);
                hdrBuf.putShort((short) 9);
                hdrBuf.putShort((short) (level == 2 ? 3 : level));
                hdrBuf.putInt(totalNodes);
                hdrBuf.putInt(residentNodes);
                writer.write(header);

                // Initial node directory (30 bytes/node); leaf contentOffset + span patched after leaf streaming.
                byte[] nodeScratch = new byte[NODE_STRIDE];
                ByteBuffer nodeBuf = ByteBuffer.wrap(nodeScratch).order(ByteOrder.LITTLE_ENDIAN);
                for (QuadNode n : bfsNodes) {
                    nodeBuf.clear();
                    if (!n.children.isEmpty()) {
                        nodeBuf.putInt(n.children.get(0).index);
                        nodeBuf.putShort((short) n.children.size());
                    } else {
                        nodeBuf.putInt(0);
                        nodeBuf.putShort((short) 0);
                    }
                    nodeBuf.putInt(0xffffffff);
                    nodeBuf.putInt(n.south);
                    nodeBuf.putInt(n.west);
                    nodeBuf.putInt(n.north);
                    nodeBuf.putInt(n.east);
                    nodeBuf.putInt(n.lazySubtreeCount);
                    writer.write(nodeScratch);
                }

                // Stream each non-empty leaf envelope sequentially from scratch file and release itemIndices.
                byte[] copyBuf = new byte[65_536];
                ByteBuffer copyBb = ByteBuffer.wrap(copyBuf);
                for (QuadNode node : bfsNodes) {
                    if (node.children.isEmpty() && node.itemIndices != null && node.itemIndices.length > 0) {
                        long relOffset = writer.position() - payloadOrigin;
                        if (relOffset > MAX_U32_OFFSET) {
                            throw new IOException(
                                    "Minimap level " + level + " payload offset exceeds v0.91 u32 limit: " + relOffset);
                        }
                        long leafLen = writeLeafEnvelopeFromScratch(node.itemIndices, table, scratchIn, writer, copyBuf, copyBb);
                        long totalPos = writer.position();
                        if (totalPos > FAT32_MAX_BYTES) {
                            throw new IOException(
                                    "Minimap level " + level + " file exceeds FAT32 4 GiB limit: " + totalPos);
                        }
                        node.leafOffset = relOffset;
                        node.leafSpan = leafLen;
                        node.itemIndices = null;
                    }
                }

                // Patch leaf directory entries in-place.
                for (QuadNode node : bfsNodes) {
                    if (node.leafOffset >= 0) {
                        long entryBase = HEADER_SIZE + (long) node.index * NODE_STRIDE;
                        writer.writeIntLeAt(entryBase + 6L, (int) node.leafOffset);
                        writer.writeIntLeAt(entryBase + 26L, (int) node.leafSpan);
                    }
                }

                long totalBytes = writer.position();
                String md5Hex = writer.md5Hex();
                return new LevelStats(totalNodes, totalBytes, md5Hex);
            }
    }

    /**
     * Returns Douglas-Peucker simplification tolerance in {@code 1e-5} degree units for {@code level}
     * (~1.5 m at {@code L2} to ~500 m at {@code L12+}).
     */
    public static double simplificationToleranceE5(int level) {
        if (level >= 12) return 500.0;
        if (level >= 10) return 200.0;
        if (level >= 8) return 75.0;
        if (level >= 6) return 25.0;
        if (level == 5) return 15.0;
        if (level == 4) return 5.0;
        return 1.5;
    }

    /**
     * Simplifies {@code LineString} / {@code Polygon} coordinates via Douglas-Peucker at coarse zoom
     * levels ({@code level >= 6}) while preserving geometry topology, endpoints, and bounding boxes.
     */
    public static Geometry simplifyGeometryForLevel(Geometry geom, int level) {
        if (geom == null || geom.isEmpty()) {
            return geom;
        }
        double tol = simplificationToleranceE5(level);
        if (tol <= 0.0) {
            return geom;
        }
        GeometryFactory gf = geom.getFactory() != null ? geom.getFactory() : GeoJsonRegion.GEOMETRY_FACTORY;
        if (geom instanceof LineString line) {
            Coordinate[] orig = line.getCoordinates();
            if (orig.length <= 2) {
                return line;
            }
            Coordinate[] simplified = simplifyCoordsPreservingBounds(orig, tol, false);
            return simplified.length >= 2 ? gf.createLineString(simplified) : line;
        }
        if (geom instanceof Polygon poly) {
            Envelope origEnv = poly.getEnvelopeInternal();
            Coordinate[] ext = poly.getExteriorRing().getCoordinates();
            if (ext.length <= 5) {
                return poly;
            }
            Coordinate[] simpExt = simplifyCoordsPreservingBounds(ext, tol, true);
            if (simpExt.length >= 4) {
                LinearRing shell = gf.createLinearRing(simpExt);
                List<LinearRing> holes = new ArrayList<>(poly.getNumInteriorRing());
                for (int h = 0; h < poly.getNumInteriorRing(); h++) {
                    Coordinate[] holeCoords = poly.getInteriorRingN(h).getCoordinates();
                    Coordinate[] simpHole = holeCoords.length <= 5
                            ? snapAndDedupeCoords(holeCoords, true)
                            : simplifyCoordsPreservingBounds(holeCoords, tol, true);
                    if (simpHole.length >= 4) {
                        holes.add(gf.createLinearRing(simpHole));
                    }
                }
                Polygon candidate = gf.createPolygon(shell, holes.toArray(LinearRing[]::new));
                if (candidate.isValid() && candidate.getEnvelopeInternal().equals(origEnv)) {
                    return candidate;
                }
            }
            Geometry topo = TopologyPreservingSimplifier.simplify(poly, tol);
            if (topo instanceof Polygon topoPoly && !topoPoly.isEmpty() && topoPoly.isValid()
                    && topoPoly.getExteriorRing().getNumPoints() >= 4) {
                return topoPoly;
            }
            return poly;
        }
        return geom;
    }

    private static Coordinate[] simplifyCoordsPreservingBounds(Coordinate[] coords, double tol, boolean closed) {
        int n = coords.length;
        if (n <= (closed ? 4 : 2)) {
            return snapAndDedupeCoords(coords, closed);
        }
        // Pin start, end, and extreme bounding-box indices so the envelope never shrinks.
        TreeSet<Integer> pinned = new TreeSet<>();
        pinned.add(0);
        pinned.add(n - 1);
        int minXIdx = 0, maxXIdx = 0, minYIdx = 0, maxYIdx = 0;
        for (int i = 1; i < n; i++) {
            if (coords[i].x < coords[minXIdx].x) minXIdx = i;
            if (coords[i].x > coords[maxXIdx].x) maxXIdx = i;
            if (coords[i].y < coords[minYIdx].y) minYIdx = i;
            if (coords[i].y > coords[maxYIdx].y) maxYIdx = i;
        }
        pinned.add(minXIdx);
        pinned.add(maxXIdx);
        pinned.add(minYIdx);
        pinned.add(maxYIdx);

        boolean[] keep = new boolean[n];
        int prev = -1;
        for (int idx : pinned) {
            keep[idx] = true;
            if (prev >= 0 && idx - prev > 1) {
                douglasPeucker(coords, prev, idx, tol, keep);
            }
            prev = idx;
        }

        List<Coordinate> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                out.add(new Coordinate(Math.round(coords[i].x), Math.round(coords[i].y)));
            }
        }
        return snapAndDedupeCoords(out.toArray(Coordinate[]::new), closed);
    }

    private static void douglasPeucker(Coordinate[] pts, int first, int last, double tol, boolean[] keep) {
        if (last - first <= 1) {
            return;
        }
        double maxDist = -1.0;
        int maxIdx = -1;
        Coordinate a = pts[first];
        Coordinate b = pts[last];
        for (int i = first + 1; i < last; i++) {
            double d = perpendicularDistance(pts[i], a, b);
            if (d > maxDist) {
                maxDist = d;
                maxIdx = i;
            }
        }
        if (maxDist > tol && maxIdx > first && maxIdx < last) {
            keep[maxIdx] = true;
            douglasPeucker(pts, first, maxIdx, tol, keep);
            douglasPeucker(pts, maxIdx, last, tol, keep);
        }
    }

    private static double perpendicularDistance(Coordinate p, Coordinate a, Coordinate b) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double lenSq = dx * dx + dy * dy;
        if (lenSq == 0.0) {
            return Math.hypot(p.x - a.x, p.y - a.y);
        }
        double cross = Math.abs(dy * (p.x - a.x) - dx * (p.y - a.y));
        return cross / Math.sqrt(lenSq);
    }

    private static Coordinate[] snapAndDedupeCoords(Coordinate[] coords, boolean closed) {
        List<Coordinate> out = new ArrayList<>(coords.length);
        for (Coordinate c : coords) {
            Coordinate snapped = new Coordinate(Math.round(c.x), Math.round(c.y));
            if (out.isEmpty() || !out.get(out.size() - 1).equals2D(snapped)) {
                out.add(snapped);
            }
        }
        if (closed && !out.isEmpty()) {
            Coordinate first = out.get(0);
            if (!out.get(out.size() - 1).equals2D(first)) {
                out.add(new Coordinate(first.x, first.y));
            }
        }
        return out.toArray(Coordinate[]::new);
    }

    static boolean isVisibleAtLevel(OsmInputReader.MinimapFeature f, int level) {
        double len = f.kind() == 'R' ? f.geometry().getLength() : 0.0;
        double area = f.kind() == 'A' ? f.geometry().getArea() : 0.0;
        return isVisibleAtLevel(f, level, len, area);
    }

    private static boolean isVisibleAtLevel(
            OsmInputReader.MinimapFeature f, int level, double geomLen, double geomArea) {
        if (f.kind() == 'R') {
            String hw = f.highway();
            int len = (int) Math.round(geomLen);
            if ("service".equals(hw)) {
                String svc = f.service();
                if ("parking_aisle".equals(svc)) {
                    return level <= 2 && !f.name().isEmpty();
                }
                if ("driveway".equals(svc)) {
                    return level <= 2 && (!f.name().isEmpty() || len >= 50);
                }
                return level <= 2;
            }
            int rank = ROAD_PRIORITY_RANK.getOrDefault(hw, 1);
            if (level <= 4) return true;
            if (level <= 6) return rank >= 2 || len >= 120;
            if (level <= 8) return rank >= 2;
            return rank >= 3;
        }
        if (f.kind() == 'L') {
            return level <= 10;
        }
        if (f.kind() == 'A') {
            if (f.style() == 177) { // building: major commercial/civic footprints at street zoom only
                return level <= 2 && geomArea >= 2_500.0;
            }
            if (f.style() == 93) { // water
                if (level <= 2) return true;
                if (level <= 4) return geomArea >= 500.0;
                return geomArea >= 5_000.0;
            }
            return level <= 8 ? geomArea >= 10_000.0 : geomArea >= 200_000.0;
        }
        if (f.kind() == 'P') {
            return f.style() != 70 || level <= 8;
        }
        return false;
    }

    private static int toleranceBucket(int level) {
        if (level >= 12) return 6;
        if (level >= 10) return 5;
        if (level >= 8) return 4;
        if (level >= 6) return 3;
        if (level == 5) return 2;
        if (level == 4) return 1;
        return 0;
    }

    private static void spillAllLevelsPreparedSections(
            List<OsmInputReader.MinimapFeature> features,
            Path[] scratchPaths,
            ScratchSectionTable[] tables,
            long[] scratchBytes) throws IOException {
        int numLevels = PYRAMID_LEVELS.length;
        @SuppressWarnings("unchecked")
        Map<String, BestNamedRoad>[] bestRoadByLevel = new HashMap[numLevels];
        for (int li = 0; li < numLevels; li++) {
            bestRoadByLevel[li] = new HashMap<>();
        }

        int pass1Idx = 0;
        for (OsmInputReader.MinimapFeature f : features) {
            int idx = pass1Idx++;
            if (f.kind() == 'R' && !f.name().isEmpty()) {
                double len = f.geometry().getLength();
                int rank = ROAD_PRIORITY_RANK.getOrDefault(f.highway(), 1);
                for (int li = 0; li < numLevels; li++) {
                    if (!isVisibleAtLevel(f, PYRAMID_LEVELS[li], len, 0.0)) {
                        continue;
                    }
                    BestNamedRoad cur = bestRoadByLevel[li].get(f.name());
                    if (cur == null || rank > cur.rank() || (rank == cur.rank() && len > cur.length())) {
                        bestRoadByLevel[li].put(f.name(), new BestNamedRoad(rank, len, idx));
                    }
                }
            }
        }

        FileChannel[] channels = new FileChannel[numLevels];
        BufferedOutputStream[] streams = new BufferedOutputStream[numLevels];
        try {
            for (int li = 0; li < numLevels; li++) {
                channels[li] = FileChannel.open(scratchPaths[li],
                        StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
                streams[li] = new BufferedOutputStream(Channels.newOutputStream(channels[li]), 65_536);
            }

            Geometry[] simplifiedByTol = new Geometry[7];
            int[] minLatByTol = new int[7];
            int[] maxLatByTol = new int[7];
            int[] minLonByTol = new int[7];
            int[] maxLonByTol = new int[7];
            byte[][] namedBytesByTol = new byte[7][];
            byte[][] unnamedBytesByTol = new byte[7][];

            int pass2Idx = 0;
            for (OsmInputReader.MinimapFeature f : features) {
                int idx = pass2Idx++;
                double len = f.kind() == 'R' ? f.geometry().getLength() : 0.0;
                double area = f.kind() == 'A' ? f.geometry().getArea() : 0.0;
                int rank = f.kind() == 'R' ? ROAD_PRIORITY_RANK.getOrDefault(f.highway(), 1) : 0;
                byte bucket = f.kind() == 'R' ? (byte) Math.max(0, Math.min(4, 5 - rank)) : (byte) 5;

                Arrays.fill(simplifiedByTol, null);
                Arrays.fill(namedBytesByTol, null);
                Arrays.fill(unnamedBytesByTol, null);

                for (int li = 0; li < numLevels; li++) {
                    int level = PYRAMID_LEVELS[li];
                    if (!isVisibleAtLevel(f, level, len, area)) {
                        continue;
                    }
                    boolean keepName = !f.name().isEmpty();
                    if (f.kind() == 'R' && keepName) {
                        BestNamedRoad win = bestRoadByLevel[li].get(f.name());
                        if (len < 20.0 || win == null || win.sourceIdx() != idx) {
                            keepName = false;
                        }
                    }

                    int tb = toleranceBucket(level);
                    if (simplifiedByTol[tb] == null) {
                        Geometry simp = simplifyGeometryForLevel(f.geometry(), level);
                        Envelope env = simp.getEnvelopeInternal();
                        simplifiedByTol[tb] = simp;
                        minLatByTol[tb] = (int) Math.floor(env.getMinX());
                        maxLatByTol[tb] = (int) Math.ceil(env.getMaxX());
                        minLonByTol[tb] = (int) Math.floor(env.getMinY());
                        maxLonByTol[tb] = (int) Math.ceil(env.getMaxY());
                    }
                    byte[] encoded = keepName ? namedBytesByTol[tb] : unnamedBytesByTol[tb];
                    if (encoded == null) {
                        String effName = keepName ? f.name() : "";
                        encoded = encodeSectionRecord(f.kind(), f.style(), effName, f.highway(),
                                minLatByTol[tb], minLonByTol[tb], simplifiedByTol[tb]);
                        if (keepName) {
                            namedBytesByTol[tb] = encoded;
                        } else {
                            unnamedBytesByTol[tb] = encoded;
                        }
                    }
                    streams[li].write(encoded);
                    tables[li].add(minLatByTol[tb], minLonByTol[tb], maxLatByTol[tb], maxLonByTol[tb],
                            scratchBytes[li], encoded.length, bucket, (float) len);
                    scratchBytes[li] += encoded.length;
                }
            }
            for (int li = 0; li < numLevels; li++) {
                streams[li].flush();
            }
        } finally {
            for (int li = 0; li < numLevels; li++) {
                if (streams[li] != null) {
                    try {
                        streams[li].close();
                    } catch (IOException ignored) {
                    }
                }
                if (channels[li] != null) {
                    try {
                        channels[li].close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }
    }

    private record BestNamedRoad(int rank, double length, int sourceIdx) {}

    private static long spillPreparedSections(
            List<OsmInputReader.MinimapFeature> features,
            int level,
            Path scratchPath,
            ScratchSectionTable table) throws IOException {
        Map<String, BestNamedRoad> bestRoadByName = new HashMap<>();
        int pass1Idx = 0;
        for (OsmInputReader.MinimapFeature f : features) {
            int idx = pass1Idx++;
            if (!isVisibleAtLevel(f, level)) {
                continue;
            }
            if (f.kind() == 'R' && !f.name().isEmpty()) {
                int rank = ROAD_PRIORITY_RANK.getOrDefault(f.highway(), 1);
                double len = f.geometry().getLength();
                BestNamedRoad cur = bestRoadByName.get(f.name());
                if (cur == null || rank > cur.rank() || (rank == cur.rank() && len > cur.length())) {
                    bestRoadByName.put(f.name(), new BestNamedRoad(rank, len, idx));
                }
            }
        }

        long scratchPos = 0L;
        try (FileChannel ch = FileChannel.open(scratchPath,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
             BufferedOutputStream bos = new BufferedOutputStream(Channels.newOutputStream(ch), 65_536)) {
            int pass2Idx = 0;
            for (OsmInputReader.MinimapFeature f : features) {
                int idx = pass2Idx++;
                if (!isVisibleAtLevel(f, level)) {
                    continue;
                }
                double len = f.geometry().getLength();
                String effectiveName = f.name();
                byte bucket = 5;
                if (f.kind() == 'R') {
                    int rank = ROAD_PRIORITY_RANK.getOrDefault(f.highway(), 1);
                    bucket = (byte) Math.max(0, Math.min(4, 5 - rank));
                    if (!effectiveName.isEmpty()) {
                        BestNamedRoad win = bestRoadByName.get(effectiveName);
                        if (len < 20.0 || win == null || win.sourceIdx() != idx) {
                            effectiveName = "";
                        }
                    }
                }
                Geometry simplified = simplifyGeometryForLevel(f.geometry(), level);
                Envelope env = simplified.getEnvelopeInternal();
                int minLat = (int) Math.floor(env.getMinX());
                int maxLat = (int) Math.ceil(env.getMaxX());
                int minLon = (int) Math.floor(env.getMinY());
                int maxLon = (int) Math.ceil(env.getMaxY());
                byte[] encoded = encodeSectionRecord(f.kind(), f.style(), effectiveName, f.highway(),
                        minLat, minLon, simplified);
                bos.write(encoded);
                table.add(minLat, minLon, maxLat, maxLon, scratchPos, encoded.length, bucket, (float) len);
                scratchPos += encoded.length;
            }
            bos.flush();
        }
        return scratchPos;
    }

    private static int[] buildPriorityOrder(ScratchSectionTable table) {
        int n = table.count;
        int[] order = new int[n];
        int[] bucketCounts = new int[6];
        for (int i = 0; i < n; i++) {
            bucketCounts[table.priorityBucket[i]]++;
        }
        int[] bucketPos = new int[6];
        int cursor = 0;
        for (int b = 0; b < 6; b++) {
            bucketPos[b] = cursor;
            cursor += bucketCounts[b];
        }
        for (int i = 0; i < n; i++) {
            int b = table.priorityBucket[i];
            order[bucketPos[b]++] = i;
        }
        // Sort within each priority bucket by descending geometry length using primitive bottom-up merge sort
        int start = 0;
        int[] scratch = null;
        for (int b = 0; b < 6; b++) {
            int end = start + bucketCounts[b];
            if (end - start > 1) {
                if (scratch == null) {
                    scratch = new int[n];
                }
                sortBucketByDescLength(order, scratch, start, end, table.geomLength);
            }
            start = end;
        }
        return order;
    }

    private static void sortBucketByDescLength(int[] arr, int[] tmp, int from, int to, float[] lengths) {
        int len = to - from;
        if (len <= 32) {
            for (int i = from + 1; i < to; i++) {
                int key = arr[i];
                float kl = lengths[key];
                int j = i - 1;
                while (j >= from && lengths[arr[j]] < kl) {
                    arr[j + 1] = arr[j];
                    j--;
                }
                arr[j + 1] = key;
            }
            return;
        }
        int mid = (from + to) >>> 1;
        sortBucketByDescLength(arr, tmp, from, mid, lengths);
        sortBucketByDescLength(arr, tmp, mid, to, lengths);
        int i = from, j = mid, k = from;
        while (i < mid && j < to) {
            if (lengths[arr[i]] >= lengths[arr[j]]) {
                tmp[k++] = arr[i++];
            } else {
                tmp[k++] = arr[j++];
            }
        }
        while (i < mid) tmp[k++] = arr[i++];
        while (j < to) tmp[k++] = arr[j++];
        System.arraycopy(tmp, from, arr, from, len);
    }

    private static QuadNode buildAdaptiveQuadtree(
            ScratchSectionTable table, int[] orderedIndices, int leafTarget, int maxDepth) {
        if (orderedIndices.length == 0) {
            return new QuadNode(WORLD_SOUTH, WORLD_WEST, WORLD_NORTH, WORLD_EAST, 0, new int[0]);
        }
        return splitCell(table, WORLD_SOUTH, WORLD_WEST, WORLD_NORTH, WORLD_EAST, 0,
                leafTarget, maxDepth, orderedIndices);
    }

    private static QuadNode splitCell(
            ScratchSectionTable table,
            int south, int west, int north, int east, int depth,
            int leafTarget, int maxDepth, int[] candidates) {
        if (candidates.length <= leafTarget || depth >= maxDepth
                || (north - south) <= 1 || (east - west) <= 1) {
            int s = north, w = east, n = south, e = west;
            for (int idx : candidates) {
                if (table.minLat[idx] < s) s = table.minLat[idx];
                if (table.minLon[idx] < w) w = table.minLon[idx];
                if (table.maxLat[idx] > n) n = table.maxLat[idx];
                if (table.maxLon[idx] > e) e = table.maxLon[idx];
            }
            return candidates.length == 0
                    ? new QuadNode(south, west, north, east, depth, new int[0])
                    : new QuadNode(s, w, n, e, depth, candidates);
        }

        int midLat = (south + north) / 2;
        int midLon = (west + east) / 2;
        int[][] boxes = {
                {south, west, midLat, midLon},
                {south, midLon, midLat, east},
                {midLat, west, north, midLon},
                {midLat, midLon, north, east}
        };
        int[] qCounts = new int[4];
        byte[] qAssign = new byte[candidates.length];
        for (int i = 0; i < candidates.length; i++) {
            int idx = candidates[i];
            double cLat = (table.minLat[idx] + table.maxLat[idx]) / 2.0;
            double cLon = (table.minLon[idx] + table.maxLon[idx]) / 2.0;
            int quad = (cLat >= midLat ? 2 : 0) | (cLon >= midLon ? 1 : 0);
            qAssign[i] = (byte) quad;
            qCounts[quad]++;
        }
        int[][] buckets = new int[4][];
        int[] qCursors = new int[4];
        for (int q = 0; q < 4; q++) {
            buckets[q] = qCounts[q] > 0 ? new int[qCounts[q]] : null;
        }
        for (int i = 0; i < candidates.length; i++) {
            int q = qAssign[i];
            buckets[q][qCursors[q]++] = candidates[i];
        }
        QuadNode node = new QuadNode(south, west, north, east, depth, null);
        for (int q = 0; q < 4; q++) {
            if (buckets[q] != null) {
                node.children.add(splitCell(table,
                        boxes[q][0], boxes[q][1], boxes[q][2], boxes[q][3],
                        depth + 1, leafTarget, maxDepth, buckets[q]));
                buckets[q] = null;
            }
        }
        if (node.children.isEmpty()) {
            return new QuadNode(south, west, north, east, depth, candidates);
        }
        int s = Integer.MAX_VALUE, w = Integer.MAX_VALUE, n = Integer.MIN_VALUE, e = Integer.MIN_VALUE;
        for (QuadNode ch : node.children) {
            if (ch.south < s) s = ch.south;
            if (ch.west < w) w = ch.west;
            if (ch.north > n) n = ch.north;
            if (ch.east > e) e = ch.east;
        }
        return copyWithChildrenBounds(s, w, n, e, depth, node.children);
    }

    private static QuadNode copyWithChildrenBounds(int s, int w, int n, int e, int depth, List<QuadNode> children) {
        QuadNode q = new QuadNode(s, w, n, e, depth, null);
        q.children.addAll(children);
        return q;
    }

    private static long writeLeafEnvelopeFromScratch(
            int[] itemIndices,
            ScratchSectionTable table,
            FileChannel scratchIn,
            PagedChannelWriter writer,
            byte[] copyBuf,
            ByteBuffer copyBb) throws IOException {
        int count = itemIndices.length;
        int descBase = 2 + count * 20;
        ByteBuffer header = ByteBuffer.allocate(descBase).order(ByteOrder.LITTLE_ENDIAN);
        header.putShort((short) count);
        long relOff = descBase;
        for (int idx : itemIndices) {
            header.putInt((int) relOff);
            header.putInt(table.minLat[idx]);
            header.putInt(table.minLon[idx]);
            header.putInt(table.maxLat[idx]);
            header.putInt(table.maxLon[idx]);
            relOff += table.scratchLength[idx];
        }
        writer.write(header.array());

        for (int idx : itemIndices) {
            long off = table.scratchOffset[idx];
            int remaining = table.scratchLength[idx];
            while (remaining > 0) {
                int want = Math.min(remaining, copyBuf.length);
                copyBb.clear();
                copyBb.limit(want);
                int read = scratchIn.read(copyBb, off);
                if (read <= 0) {
                    throw new IOException("Unexpected EOF reading minimap scratch record at " + off);
                }
                writer.write(copyBuf, 0, read);
                off += read;
                remaining -= read;
            }
        }
        return relOff;
    }

    static byte[] encodeSectionRecord(
            char kind, int style, String name, String highway,
            int originLat, int originLon, Geometry geom) {
        ByteArrayOutputStream attrDecls = new ByteArrayOutputStream();
        ByteArrayOutputStream strPayload = new ByteArrayOutputStream();
        int attrCount = 0;

        if (!name.isEmpty()) {
            String tagged = (kind == 'R') ? name + ":ENG" : name;
            attrCount += appendTextAttr(0, tagged, attrDecls, strPayload);
            if (kind == 'R') {
                attrCount += appendTextAttr(4, tagged, attrDecls, strPayload);
            }
        }
        if (kind == 'R') {
            int rank = ROAD_PRIORITY_RANK.getOrDefault(highway, 1);
            attrCount += appendTextAttr(3, rank + "3", attrDecls, strPayload);
            attrCount += appendTextAttr(2, "US", attrDecls, strPayload);
        } else if (kind == 'P') {
            attrCount += appendTextAttr(2, "US", attrDecls, strPayload);
        }

        byte[] declBytes = attrDecls.toByteArray();
        byte[] payloadBytes = strPayload.toByteArray();
        int metaLen = 3 + declBytes.length + payloadBytes.length;

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(metaLen & 0xff);
        out.write((metaLen >>> 8) & 0xff);
        out.write((byte) kind);
        out.write(style & 0xff);
        out.write(attrCount & 0xff);
        out.writeBytes(declBytes);
        out.writeBytes(payloadBytes);

        if (kind == 'R' || kind == 'L') {
            LineString line = (LineString) geom;
            out.writeBytes(encodeCoordRing(line.getCoordinates(), originLat, originLon));
        } else if (kind == 'A') {
            Polygon poly = (Polygon) geom;
            out.writeBytes(encodeCoordRing(poly.getExteriorRing().getCoordinates(), originLat, originLon));
            for (int h = 0; h < poly.getNumInteriorRing(); h++) {
                out.writeBytes(encodeCoordRing(poly.getInteriorRingN(h).getCoordinates(), originLat, originLon));
            }
        } else if (kind == 'P') {
            Point ignored = (Point) geom;
            // Point position lives in section_descriptor bounds (min == max); no coord stream emitted.
        }
        return out.toByteArray();
    }

    private static int appendTextAttr(
            int attrType, String text, ByteArrayOutputStream decls, ByteArrayOutputStream payload) {
        if (text.length() > 255) {
            text = text.substring(0, 255);
        }
        decls.write(attrType & 0xff);
        decls.write(text.length() & 0xff);
        payload.writeBytes(text.getBytes(StandardCharsets.UTF_8));
        return 1;
    }

    static byte[] encodeCoordRing(Coordinate[] coords, int originLat, int originLon) {
        ByteArrayOutputStream nibbles = new ByteArrayOutputStream();
        int prevLat = originLat;
        int prevLon = originLon;
        for (Coordinate c : coords) {
            int lat = (int) Math.round(c.x);
            int lon = (int) Math.round(c.y);
            appendDeltaNibbles(lat - prevLat, nibbles);
            appendDeltaNibbles(lon - prevLon, nibbles);
            prevLat = lat;
            prevLon = lon;
        }
        byte[] nibArr = nibbles.toByteArray();
        int coordCount = coords.length * 2;
        byte[] out = new byte[2 + (nibArr.length + 1) / 2];
        out[0] = (byte) (coordCount & 0xff);
        out[1] = (byte) ((coordCount >>> 8) & 0xff);
        for (int i = 0; i < nibArr.length; i += 2) {
            int hi = nibArr[i] & 0x0f;
            int lo = (i + 1 < nibArr.length) ? (nibArr[i + 1] & 0x0f) : 0;
            out[2 + (i >> 1)] = (byte) ((hi << 4) | lo);
        }
        return out;
    }

    private static void appendDeltaNibbles(int delta, ByteArrayOutputStream nibbles) {
        long mag = Math.abs((long) delta);
        int width = (mag == 0) ? 0 : ((64 - Long.numberOfLeadingZeros(mag) + 3) >> 2);
        int desc = width | (delta < 0 ? 8 : 0);
        nibbles.write(desc);
        for (int i = 0; i < width; i++) {
            nibbles.write((int) ((mag >>> (4 * i)) & 0x0f));
        }
    }
}
