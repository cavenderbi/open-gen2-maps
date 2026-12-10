package org.opensyncmaps.compiler.lmore;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Deflater;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.io.Bigend128;
import org.opensyncmaps.compiler.io.MsbBitWriter;
import org.opensyncmaps.compiler.io.QuadtreeCode;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.opensyncmaps.compiler.routing.TurnRestrictionCompiler;
import org.opensyncmaps.kaitai.LmoreTables;

/**
 * Compiler building synchronized {@code lmore_data/}:
 * {@code second_index.binary}, {@code data.binary0..K}, {@code shapes_points.binary},
 * {@code shapes_attribute.binary}, {@code shortcuts.binary}, {@code shortcuts_index.binary},
 * {@code cached_shape_point.binary}, {@code common_data.binary}, and {@code tables.binary}.
 */
public final class LmoreShapesAndIndexBuilder {
    private static final int INITIAL_CELL_DEPTH = 14;
    private static final int MAX_CELL_DEPTH = QuadtreeCode.MAX_QUADTREE_DEPTH;
    private static final int MAX_NODES_PER_CELL = 180;
    private static final int MAX_CH_LEVELS = 5;
    private static final int MAX_SHORTCUT_HOPS = 6;
    private static final long MAX_ADDR_MATCH_DIST_E5_SQ = 25_000_000L; // ~5 km squared in 1e-5 deg units

    public record EdgePlacement(int recordIdx, int localNodeOrdinal, int ownedOrdinal, int flagIndex) {}

    /**
     * Compact primitive-backed {@link Map} implementation for per-edge {@link EdgePlacement}
     * lookups, avoiding per-edge boxed {@link Integer}, {@code HashMap.Node}, and retained
     * {@link EdgePlacement} record allocations at global scale.
     */
    static final class EdgePlacementList extends AbstractMap<Integer, EdgePlacement> {
        private final int[] recordIdx;
        private final int[] localNodeOrdinal;
        private final int[] ownedOrdinal;
        private final int[] flagIndex;
        private int count;

        EdgePlacementList(int capacity) {
            this.recordIdx = new int[capacity];
            Arrays.fill(this.recordIdx, -1);
            this.localNodeOrdinal = new int[capacity];
            this.ownedOrdinal = new int[capacity];
            this.flagIndex = new int[capacity];
        }

        void set(int ei, int recIdx, int localOrd, int ownOrd, int flagIdx) {
            if (recIdx < 0) {
                throw new IllegalArgumentException("recordIdx must be >= 0: " + recIdx);
            }
            if (recordIdx[ei] < 0) {
                count++;
            }
            recordIdx[ei] = recIdx;
            localNodeOrdinal[ei] = localOrd;
            ownedOrdinal[ei] = ownOrd;
            flagIndex[ei] = flagIdx;
        }

        @Override
        public int size() {
            return count;
        }

        @Override
        public boolean isEmpty() {
            return count == 0;
        }

        @Override
        public boolean containsKey(Object key) {
            if (!(key instanceof Integer idx)) {
                return false;
            }
            int i = idx;
            return i >= 0 && i < recordIdx.length && recordIdx[i] >= 0;
        }

        @Override
        public EdgePlacement get(Object key) {
            if (!(key instanceof Integer idx)) {
                return null;
            }
            int i = idx;
            if (i < 0 || i >= recordIdx.length) {
                return null;
            }
            int rec = recordIdx[i];
            if (rec < 0) {
                return null;
            }
            return new EdgePlacement(rec, localNodeOrdinal[i], ownedOrdinal[i], flagIndex[i]);
        }

        @Override
        public EdgePlacement put(Integer key, EdgePlacement value) {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(value, "value");
            int i = key;
            if (i < 0 || i >= recordIdx.length) {
                throw new IndexOutOfBoundsException("Edge index out of capacity: " + i);
            }
            EdgePlacement prev = get(key);
            set(i, value.recordIdx(), value.localNodeOrdinal(), value.ownedOrdinal(), value.flagIndex());
            return prev;
        }

        @Override
        public Set<Entry<Integer, EdgePlacement>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public int size() {
                    return count;
                }

                @Override
                public boolean contains(Object o) {
                    if (!(o instanceof Entry<?, ?> e)) {
                        return false;
                    }
                    EdgePlacement cur = EdgePlacementList.this.get(e.getKey());
                    return cur != null && cur.equals(e.getValue());
                }

                @Override
                public Iterator<Entry<Integer, EdgePlacement>> iterator() {
                    if (count == 0) {
                        return Collections.emptyIterator();
                    }
                    return new Iterator<>() {
                        private int cursor = advance(0);

                        private int advance(int from) {
                            int i = from;
                            while (i < recordIdx.length && recordIdx[i] < 0) {
                                i++;
                            }
                            return i;
                        }

                        @Override
                        public boolean hasNext() {
                            return cursor < recordIdx.length;
                        }

                        @Override
                        public Entry<Integer, EdgePlacement> next() {
                            if (cursor >= recordIdx.length) {
                                throw new NoSuchElementException();
                            }
                            int i = cursor;
                            cursor = advance(i + 1);
                            return new SimpleImmutableEntry<>(i, new EdgePlacement(
                                    recordIdx[i], localNodeOrdinal[i], ownedOrdinal[i], flagIndex[i]));
                        }
                    };
                }
            };
        }
    }

    public record BuiltLmoreDataset(
            byte[] tablesBinary,
            byte[] commonDataBinary,
            byte[] secondIndexBinary,
            byte[] dataBinary0,
            byte[] dataBinary1,
            List<byte[]> nonbaseDataBinaries,
            int[] tierCounts,
            byte[] shapesPointsBinary,
            byte[] shapesAttributeBinary,
            byte[] shortcutsBinary,
            byte[] shortcutsIndexBinary,
            byte[] cachedShapePointBinary,
            byte[] ecoWeightsBinary,
            byte[] accWeightsBinary,
            int baseRecordCount,
            int nonbaseRecordCount,
            int recordCount,
            Map<Integer, EdgePlacement> edgePlacements) {

        public BuiltLmoreDataset(
                byte[] tablesBinary,
                byte[] commonDataBinary,
                byte[] secondIndexBinary,
                byte[] dataBinary0,
                byte[] dataBinary1,
                byte[] shapesPointsBinary,
                byte[] shapesAttributeBinary,
                byte[] shortcutsBinary,
                byte[] shortcutsIndexBinary,
                byte[] cachedShapePointBinary,
                byte[] ecoWeightsBinary,
                byte[] accWeightsBinary,
                int baseRecordCount,
                int nonbaseRecordCount,
                int recordCount,
                Map<Integer, EdgePlacement> edgePlacements) {
            this(
                    tablesBinary,
                    commonDataBinary,
                    secondIndexBinary,
                    dataBinary0,
                    dataBinary1,
                    (dataBinary1 != null && dataBinary1.length > 0) ? List.of(dataBinary1) : List.of(),
                    (nonbaseRecordCount > 0)
                            ? new int[]{baseRecordCount, nonbaseRecordCount}
                            : new int[]{baseRecordCount},
                    shapesPointsBinary,
                    shapesAttributeBinary,
                    shortcutsBinary,
                    shortcutsIndexBinary,
                    cachedShapePointBinary,
                    ecoWeightsBinary,
                    accWeightsBinary,
                    baseRecordCount,
                    nonbaseRecordCount,
                    recordCount,
                    edgePlacements);
        }

        public BuiltLmoreDataset(
                byte[] tablesBinary,
                byte[] commonDataBinary,
                byte[] secondIndexBinary,
                byte[] dataBinary0,
                byte[] shapesPointsBinary,
                byte[] shapesAttributeBinary,
                int recordCount,
                Map<Integer, EdgePlacement> edgePlacements) {
            this(
                    tablesBinary,
                    commonDataBinary,
                    secondIndexBinary,
                    dataBinary0,
                    new byte[0],
                    shapesPointsBinary,
                    shapesAttributeBinary,
                    new byte[0],
                    new byte[]{0, 0, 0, 0},
                    new byte[0],
                    new byte[0],
                    new byte[0],
                    recordCount,
                    0,
                    recordCount,
                    edgePlacements);
        }
    }

    /** Result of streaming {@link #buildToDirectory} compilation. */
    public record BuiltLmoreDirectory(
            Path lmoreDir,
            int[] tierCounts,
            int baseRecordCount,
            int nonbaseRecordCount,
            int recordCount,
            long dataBinary0Bytes,
            long[] nonbaseDataBinaryBytes,
            long shapesPointsBytes,
            long shapesAttributeBytes,
            long shortcutsBytes,
            long shortcutsIndexBytes,
            long cachedShapePointBytes,
            long secondIndexBytes,
            byte[] ecoWeightsBinary,
            byte[] accWeightsBinary,
            Map<Integer, EdgePlacement> edgePlacements) {}

    // --- Compact primitive collections & caches ---

    private static final class IntList {
        private int[] data;
        private int size;

        IntList(int initialCap) {
            this.data = new int[Math.max(4, initialCap)];
        }

        void add(int v) {
            if (size == data.length) {
                data = Arrays.copyOf(data, data.length << 1);
            }
            data[size++] = v;
        }

        int get(int idx) {
            return data[idx];
        }

        int size() {
            return size;
        }

        boolean isEmpty() {
            return size == 0;
        }

        boolean contains(int v) {
            for (int i = 0; i < size; i++) {
                if (data[i] == v) {
                    return true;
                }
            }
            return false;
        }

        void clear() {
            size = 0;
        }

        int[] toArray() {
            return Arrays.copyOf(data, size);
        }
    }

    /** Open-addressed {@code int -> int} map with {@code -1} absent sentinel. */
    private static final class IntIntOpenMap {
        private static final int EMPTY = Integer.MIN_VALUE;
        private int[] keys;
        private int[] vals;
        private int mask;
        private int size;
        private int resizeThreshold;
        private boolean hasMinKey;
        private int minKeyVal = -1;

        IntIntOpenMap(int expected) {
            int cap = 16;
            int target = Math.max(16, (int) (expected / 0.65) + 1);
            while (cap < target) {
                cap <<= 1;
            }
            this.keys = new int[cap];
            Arrays.fill(this.keys, EMPTY);
            this.vals = new int[cap];
            this.mask = cap - 1;
            this.resizeThreshold = (int) (cap * 0.65);
        }

        int get(int key) {
            if (key == EMPTY) {
                return hasMinKey ? minKeyVal : -1;
            }
            int slot = mix32(key) & mask;
            while (true) {
                int k = keys[slot];
                if (k == key) {
                    return vals[slot];
                }
                if (k == EMPTY) {
                    return -1;
                }
                slot = (slot + 1) & mask;
            }
        }

        void put(int key, int val) {
            if (key == EMPTY) {
                if (!hasMinKey) {
                    hasMinKey = true;
                    size++;
                }
                minKeyVal = val;
                return;
            }
            int slot = mix32(key) & mask;
            while (true) {
                int k = keys[slot];
                if (k == EMPTY) {
                    keys[slot] = key;
                    vals[slot] = val;
                    size++;
                    if (size >= resizeThreshold) {
                        rehash();
                    }
                    return;
                }
                if (k == key) {
                    vals[slot] = val;
                    return;
                }
                slot = (slot + 1) & mask;
            }
        }

        private void rehash() {
            int newCap = keys.length << 1;
            int newMask = newCap - 1;
            int[] nk = new int[newCap];
            Arrays.fill(nk, EMPTY);
            int[] nv = new int[newCap];
            for (int i = 0; i < keys.length; i++) {
                int k = keys[i];
                if (k != EMPTY) {
                    int slot = mix32(k) & newMask;
                    while (nk[slot] != EMPTY) {
                        slot = (slot + 1) & newMask;
                    }
                    nk[slot] = k;
                    nv[slot] = vals[i];
                }
            }
            this.keys = nk;
            this.vals = nv;
            this.mask = newMask;
            this.resizeThreshold = (int) (newCap * 0.65);
        }

        private static int mix32(int x) {
            x ^= x >>> 16;
            x *= 0x85ebca6b;
            x ^= x >>> 13;
            return x;
        }
    }

    /** Open-addressed {@code long -> int} map with {@code -1} absent sentinel. */
    private static final class LongIntOpenMap {
        private static final long EMPTY = Long.MIN_VALUE;
        private long[] keys;
        private int[] vals;
        private int mask;
        private int size;
        private int resizeThreshold;
        private boolean hasMinKey;
        private int minKeyVal = -1;

        LongIntOpenMap(int expected) {
            int cap = 16;
            int target = Math.max(16, (int) (expected / 0.65) + 1);
            while (cap < target) {
                cap <<= 1;
            }
            this.keys = new long[cap];
            Arrays.fill(this.keys, EMPTY);
            this.vals = new int[cap];
            this.mask = cap - 1;
            this.resizeThreshold = (int) (cap * 0.65);
        }

        void clear() {
            Arrays.fill(keys, EMPTY);
            size = 0;
            hasMinKey = false;
            minKeyVal = -1;
        }

        int get(long key) {
            if (key == EMPTY) {
                return hasMinKey ? minKeyVal : -1;
            }
            int slot = mix64(key) & mask;
            while (true) {
                long k = keys[slot];
                if (k == key) {
                    return vals[slot];
                }
                if (k == EMPTY) {
                    return -1;
                }
                slot = (slot + 1) & mask;
            }
        }

        void put(long key, int val) {
            if (key == EMPTY) {
                if (!hasMinKey) {
                    hasMinKey = true;
                    size++;
                }
                minKeyVal = val;
                return;
            }
            int slot = mix64(key) & mask;
            while (true) {
                long k = keys[slot];
                if (k == EMPTY) {
                    keys[slot] = key;
                    vals[slot] = val;
                    size++;
                    if (size >= resizeThreshold) {
                        rehash();
                    }
                    return;
                }
                if (k == key) {
                    vals[slot] = val;
                    return;
                }
                slot = (slot + 1) & mask;
            }
        }

        private void rehash() {
            int newCap = keys.length << 1;
            int newMask = newCap - 1;
            long[] nk = new long[newCap];
            Arrays.fill(nk, EMPTY);
            int[] nv = new int[newCap];
            for (int i = 0; i < keys.length; i++) {
                long k = keys[i];
                if (k != EMPTY) {
                    int slot = mix64(k) & newMask;
                    while (nk[slot] != EMPTY) {
                        slot = (slot + 1) & newMask;
                    }
                    nk[slot] = k;
                    nv[slot] = vals[i];
                }
            }
            this.keys = nk;
            this.vals = nv;
            this.mask = newMask;
            this.resizeThreshold = (int) (newCap * 0.65);
        }

        private static int mix64(long z) {
            z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
            z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
            return (int) (z ^ (z >>> 31));
        }
    }

    /**
     * Dense primitive node table assigning contiguous {@code nodeIdx} ({@code 0..nodeCount-1})
     * in encounter order and storing {@code osmNodeId}, {@code latE5}, and {@code lonE5}.
     * Call {@link #dropLookupIndex()} after pass 1 to reclaim the hash table.
     */
    private static final class PrimitiveNodeTable {
        private static final long EMPTY = Long.MIN_VALUE;
        long[] nodeIds;
        int[] latE5;
        int[] lonE5;
        int count;

        private long[] keys;
        private int[] vals;
        private int mask;
        private int resizeThreshold;
        private int minKeyNodeIdx = -1;

        PrimitiveNodeTable(int expectedNodes) {
            int nodeCap = Math.max(16, expectedNodes);
            this.nodeIds = new long[nodeCap];
            this.latE5 = new int[nodeCap];
            this.lonE5 = new int[nodeCap];

            int hashCap = 16;
            int target = Math.max(16, (int) (nodeCap / 0.65) + 1);
            while (hashCap < target) {
                hashCap <<= 1;
            }
            this.keys = new long[hashCap];
            Arrays.fill(this.keys, EMPTY);
            this.vals = new int[hashCap];
            this.mask = hashCap - 1;
            this.resizeThreshold = (int) (hashCap * 0.65);
        }

        int getOrAdd(long osmId, int lat, int lon) {
            if (osmId == EMPTY) {
                if (minKeyNodeIdx >= 0) {
                    return minKeyNodeIdx;
                }
                int idx = appendNode(osmId, lat, lon);
                minKeyNodeIdx = idx;
                return idx;
            }
            int slot = LongIntOpenMap.mix64(osmId) & mask;
            while (true) {
                long k = keys[slot];
                if (k == osmId) {
                    return vals[slot];
                }
                if (k == EMPTY) {
                    int idx = appendNode(osmId, lat, lon);
                    keys[slot] = osmId;
                    vals[slot] = idx;
                    if (count >= resizeThreshold) {
                        rehash();
                    }
                    return idx;
                }
                slot = (slot + 1) & mask;
            }
        }

        int find(long osmId) {
            if (osmId == EMPTY) {
                return minKeyNodeIdx;
            }
            if (keys == null) {
                throw new IllegalStateException("Lookup index already dropped");
            }
            int slot = LongIntOpenMap.mix64(osmId) & mask;
            while (true) {
                long k = keys[slot];
                if (k == osmId) {
                    return vals[slot];
                }
                if (k == EMPTY) {
                    return -1;
                }
                slot = (slot + 1) & mask;
            }
        }

        void dropLookupIndex() {
            this.keys = null;
            this.vals = null;
            if (nodeIds.length > count + (count >> 2)) {
                this.nodeIds = Arrays.copyOf(nodeIds, count);
                this.latE5 = Arrays.copyOf(latE5, count);
                this.lonE5 = Arrays.copyOf(lonE5, count);
            }
        }

        private int appendNode(long osmId, int lat, int lon) {
            int idx = count++;
            if (idx == nodeIds.length) {
                int newCap = nodeIds.length + Math.max(16, nodeIds.length >> 1);
                nodeIds = Arrays.copyOf(nodeIds, newCap);
                latE5 = Arrays.copyOf(latE5, newCap);
                lonE5 = Arrays.copyOf(lonE5, newCap);
            }
            nodeIds[idx] = osmId;
            latE5[idx] = lat;
            lonE5[idx] = lon;
            return idx;
        }

        private void rehash() {
            int newCap = keys.length << 1;
            int newMask = newCap - 1;
            long[] nk = new long[newCap];
            Arrays.fill(nk, EMPTY);
            int[] nv = new int[newCap];
            for (int i = 0; i < keys.length; i++) {
                long k = keys[i];
                if (k != EMPTY) {
                    int slot = LongIntOpenMap.mix64(k) & newMask;
                    while (nk[slot] != EMPTY) {
                        slot = (slot + 1) & newMask;
                    }
                    nk[slot] = k;
                    nv[slot] = vals[i];
                }
            }
            this.keys = nk;
            this.vals = nv;
            this.mask = newMask;
            this.resizeThreshold = (int) (newCap * 0.65);
        }
    }

    /**
     * Lightweight primitive per-edge metadata extracted in a single sequential pass over
     * {@code segments} so subsequent phases never trigger repeated disk-backed deserialization.
     */
    private static final class EdgeCache {
        final int segCount;
        final PrimitiveNodeTable nodes;
        final int[] startNodeIdx;
        final int[] endNodeIdx;
        final int[] lengthMetres;
        final byte[] attrB1;
        final byte[] attrB2;
        final byte[] dirFlags;
        final short[] maxSpeedKph;
        final boolean[] edgeFlipped;
        // CSR base graph adjacency indexed by dense nodeIdx
        int[] nodeOwnedHead;
        int[] nodeOwnedEdges;
        int[] nodeInHead;
        int[] nodeInEdges;
        // Sparse fallback only if a segment's endpoint coordinate differs from nodeTable
        Map<Integer, int[]> endpointCoordOverrides;

        EdgeCache(int segCount, PrimitiveNodeTable nodes) {
            this.segCount = segCount;
            this.nodes = nodes;
            this.startNodeIdx = new int[segCount];
            this.endNodeIdx = new int[segCount];
            this.lengthMetres = new int[segCount];
            this.attrB1 = new byte[segCount];
            this.attrB2 = new byte[segCount];
            this.dirFlags = new byte[segCount];
            this.maxSpeedKph = new short[segCount];
            this.edgeFlipped = new boolean[segCount];
        }

        List<OsmInputReader.FixedPoint> orientedPoints(int ei, List<OsmInputReader.FixedPoint> pts) {
            if (!edgeFlipped[ei]) {
                return pts;
            }
            List<OsmInputReader.FixedPoint> rev = new ArrayList<>(pts.size());
            for (int i = pts.size() - 1; i >= 0; i--) {
                rev.add(pts.get(i));
            }
            return rev;
        }

        void buildAdjacencyCsr() {
            int n = nodes.count;
            nodeOwnedHead = new int[n + 1];
            nodeInHead = new int[n + 1];
            for (int ei = 0; ei < segCount; ei++) {
                nodeOwnedHead[startNodeIdx[ei] + 1]++;
                nodeInHead[endNodeIdx[ei] + 1]++;
            }
            for (int ni = 0; ni < n; ni++) {
                nodeOwnedHead[ni + 1] += nodeOwnedHead[ni];
                nodeInHead[ni + 1] += nodeInHead[ni];
            }
            nodeOwnedEdges = new int[segCount];
            nodeInEdges = new int[segCount];
            int[] ownedCursor = Arrays.copyOf(nodeOwnedHead, n);
            int[] inCursor = Arrays.copyOf(nodeInHead, n);
            for (int ei = 0; ei < segCount; ei++) {
                nodeOwnedEdges[ownedCursor[startNodeIdx[ei]]++] = ei;
                nodeInEdges[inCursor[endNodeIdx[ei]]++] = ei;
            }
        }

        /**
         * Sorts each base node's owned edges and incoming references into contiguous directional
         * groups required by {@code NavMapPluginMyGlobal.dll} ({@code [outgoing-only, bidirectional, incoming-only]}).
         */
        void sortDirectionalBaseCsr() {
            int n = nodes.count;
            for (int u = 0; u < n; u++) {
                sortSliceByRank(nodeOwnedEdges, nodeOwnedHead[u], nodeOwnedHead[u + 1], true);
                sortSliceByRank(nodeInEdges, nodeInHead[u], nodeInHead[u + 1], false);
            }
        }

        private void sortSliceByRank(int[] arr, int start, int end, boolean ownedView) {
            if (end - start <= 1) {
                return;
            }
            for (int i = start + 1; i < end; i++) {
                int ei = arr[i];
                int r = edgeDirRank(ei, ownedView);
                int j = i - 1;
                while (j >= start) {
                    int prevEi = arr[j];
                    int prevR = edgeDirRank(prevEi, ownedView);
                    if (prevR < r || (prevR == r && prevEi <= ei)) {
                        break;
                    }
                    arr[j + 1] = prevEi;
                    j--;
                }
                arr[j + 1] = ei;
            }
        }

        private int edgeDirRank(int ei, boolean ownedView) {
            int df = dirFlags[ei] & 3;
            if (ownedView) {
                if (df == 1) return 0; // outgoing-only
                if (df == 3) return 1; // bidirectional
                if (df == 2) return 2; // incoming-only
                return 3;
            } else {
                if (df == 2) return 0; // outgoing-only from endNode
                if (df == 3) return 1; // bidirectional
                if (df == 1) return 2; // incoming-only to endNode
                return 3;
            }
        }

        int ownedCount(int nodeIdx) {
            return nodeOwnedHead[nodeIdx + 1] - nodeOwnedHead[nodeIdx];
        }

        int indexOfIncoming(int nodeIdx, int edgeIdx) {
            int start = nodeInHead[nodeIdx];
            int end = nodeInHead[nodeIdx + 1];
            for (int p = start; p < end; p++) {
                if (nodeInEdges[p] == edgeIdx) {
                    return p - start;
                }
            }
            return -1;
        }

        int startLatE5(int ei) {
            if (endpointCoordOverrides != null) {
                int[] ov = endpointCoordOverrides.get(ei);
                if (ov != null) return ov[0];
            }
            return nodes.latE5[startNodeIdx[ei]];
        }

        int startLonE5(int ei) {
            if (endpointCoordOverrides != null) {
                int[] ov = endpointCoordOverrides.get(ei);
                if (ov != null) return ov[1];
            }
            return nodes.lonE5[startNodeIdx[ei]];
        }

        int endLatE5(int ei) {
            if (endpointCoordOverrides != null) {
                int[] ov = endpointCoordOverrides.get(ei);
                if (ov != null) return ov[2];
            }
            return nodes.latE5[endNodeIdx[ei]];
        }

        int endLonE5(int ei) {
            if (endpointCoordOverrides != null) {
                int[] ov = endpointCoordOverrides.get(ei);
                if (ov != null) return ov[3];
            }
            return nodes.lonE5[endNodeIdx[ei]];
        }

        byte[] toTuple4Bytes(int ei, boolean hasTailEntries, int effectiveDirFlags) {
            return new byte[]{
                    0x00,
                    attrB1[ei],
                    attrB2[ei],
                    (byte) (0x40 | (hasTailEntries ? 0x80 : 0x00))
            };
        }
    }

    private static final class CellBucket {
        final QuadtreeCode code;
        final int minLatE5;
        final int minLonE5;
        final int[] nodeIndices;
        int recordIdx;

        CellBucket(QuadtreeCode code, int minLatE5, int minLonE5, int[] nodeIndices) {
            this.code = code;
            this.minLatE5 = minLatE5;
            this.minLonE5 = minLonE5;
            this.nodeIndices = nodeIndices;
        }
    }

    // Native second_index.binary lower-bound (0x103bb058) compares (high, lowUnsigned) without depth.
    private static final Comparator<CellBucket> CELL_CODE_ORDER = Comparator
            .comparingInt((CellBucket c) -> c.code.high())
            .thenComparingLong(c -> c.code.lowUnsigned());

    private record SegmentHouseRange(
            TableSymbol symbol,
            Bits414Codec.HouseRange range) {}

    private interface ByteSink extends Closeable {
        long position();
        void writeBytes(byte[] bytes) throws IOException;
        void writeByte(int b) throws IOException;
        byte[] toByteArray();
    }

    private static final class MemorySink implements ByteSink {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private long pos;

        @Override
        public long position() {
            return pos;
        }

        @Override
        public void writeBytes(byte[] bytes) {
            out.writeBytes(bytes);
            pos += bytes.length;
        }

        @Override
        public void writeByte(int b) {
            out.write(b);
            pos++;
        }

        @Override
        public byte[] toByteArray() {
            return out.toByteArray();
        }

        @Override
        public void close() {}
    }

    private static final class StreamingFileSink implements ByteSink {
        private final FileChannel channel;
        private final BufferedOutputStream out;
        private long pos;

        StreamingFileSink(Path path) throws IOException {
            this.channel = FileChannel.open(path,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
            this.out = new BufferedOutputStream(Channels.newOutputStream(channel), 65_536);
        }

        @Override
        public long position() {
            return pos;
        }

        @Override
        public void writeBytes(byte[] bytes) throws IOException {
            out.write(bytes);
            pos += bytes.length;
        }

        @Override
        public void writeByte(int b) throws IOException {
            out.write(b);
            pos++;
        }

        @Override
        public byte[] toByteArray() {
            return new byte[0];
        }

        @Override
        public void close() throws IOException {
            out.flush();
            out.close();
            if (channel.isOpen()) {
                channel.close();
            }
        }
    }

    private interface SinkFactory {
        ByteSink open(String fileName) throws IOException;
    }

    /** Reusable scratch buffers for streaming per-cell attribute and point encoding. */
    private static final class CellEncodeScratch {
        final ByteArrayOutputStream segEntries = new ByteArrayOutputStream(256);
        final ByteArrayOutputStream segStrings = new ByteArrayOutputStream(1024);
        final ByteArrayOutputStream segSec = new ByteArrayOutputStream(1024);
        final ByteArrayOutputStream adminSec = new ByteArrayOutputStream(512);
        final ByteArrayOutputStream recBuf = new ByteArrayOutputStream(4096);
        final ByteArrayOutputStream frameBuf = new ByteArrayOutputStream(64);
        final ByteArrayOutputStream pairsOut = new ByteArrayOutputStream(1024);
        final ByteArrayOutputStream poolOut = new ByteArrayOutputStream(1024);
        final ByteArrayOutputStream chunksOut = new ByteArrayOutputStream(2048);
        final LongIntOpenMap poolIndexMap = new LongIntOpenMap(256);
        final IntList cellOwnedEdges = new IntList(256);
        final byte[] row32 = new byte[32];
        final ByteBuffer rowBuf32 = ByteBuffer.wrap(row32).order(ByteOrder.LITTLE_ENDIAN);
        final Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
        final ByteArrayOutputStream deflateOut = new ByteArrayOutputStream(4096);
        final byte[] deflateBuf = new byte[4096];
        int[] edgeAttrFrameOffsets = new int[256];
        int[] cellAdminTailIdx = new int[256];
        int[] poolDxDy = new int[512];
        OsmInputReader.OsmRoadSegment[] cellSegs = new OsmInputReader.OsmRoadSegment[256];

        void ensureCellEdgeCapacity(int n) {
            if (edgeAttrFrameOffsets.length < n) {
                int newCap = Math.max(n, edgeAttrFrameOffsets.length << 1);
                edgeAttrFrameOffsets = new int[newCap];
                cellAdminTailIdx = new int[newCap];
                cellSegs = new OsmInputReader.OsmRoadSegment[newCap];
            }
        }

        byte[] compress(byte[] raw, int rawLen) {
            deflater.reset();
            deflater.setInput(raw, 0, rawLen);
            deflater.finish();
            deflateOut.reset();
            while (!deflater.finished()) {
                int n = deflater.deflate(deflateBuf);
                deflateOut.write(deflateBuf, 0, n);
            }
            return deflateOut.toByteArray();
        }
    }

    // --- Contraction Hierarchy internal graph model ---

    private static final class ChEdge {
        final int id;
        final int level; // 0 = base segment, 1..K = contracted shortcut
        final int startNodeIdx;
        final int endNodeIdx;
        final int lengthMetres;
        final double fastestCost;
        final int minRoadType;
        final int maxRoadType;
        final int speedKph;
        final int baseEdgeIdx; // >=0 for level==0
        final ChEdge[] stepEdges; // empty for level==0
        final int stepForwardMask; // bit k set iff step k traverses forward
        final int[] baseEdgeOrder; // flattened leaf base edge indices

        ChEdge(int id, int level, int startNodeIdx, int endNodeIdx,
               int lengthMetres, double fastestCost, int minRoadType, int maxRoadType, int speedKph,
               int baseEdgeIdx, ChEdge[] stepEdges, int stepForwardMask, int[] baseEdgeOrder) {
            this.id = id;
            this.level = level;
            this.startNodeIdx = startNodeIdx;
            this.endNodeIdx = endNodeIdx;
            this.lengthMetres = lengthMetres;
            this.fastestCost = fastestCost;
            this.minRoadType = minRoadType;
            this.maxRoadType = maxRoadType;
            this.speedKph = speedKph;
            this.baseEdgeIdx = baseEdgeIdx;
            this.stepEdges = stepEdges;
            this.stepForwardMask = stepForwardMask;
            this.baseEdgeOrder = baseEdgeOrder;
        }

        boolean stepForward(int k) {
            return (stepForwardMask & (1 << k)) != 0;
        }
    }

    private static final class NonbaseOwnedEntry {
        final ChEdge edge; // level == fam (primary shortcut) or level < fam (local step copy)
        final boolean traverseForward;
        final boolean isOutgoing; // true = Group 1 (b2), false = Group 2 (b3)
        final int targetFamily;
        final int lowerLevel;
        final int upperLevel;
        final int contextFlag;
        int ownedOrdinal;

        NonbaseOwnedEntry(
                ChEdge edge,
                boolean traverseForward,
                boolean isOutgoing,
                int targetFamily,
                int lowerLevel,
                int upperLevel) {
            this.edge = edge;
            this.traverseForward = traverseForward;
            this.isOutgoing = isOutgoing;
            this.targetFamily = targetFamily;
            this.lowerLevel = lowerLevel;
            this.upperLevel = upperLevel;
            this.contextFlag = contextIndex(lowerLevel, upperLevel);
        }
    }

    private static final class NonbaseIncEntry {
        final ChEdge edge;
        final int ownerFamily;
        final int ownerNodeIdx;
        final int lowerLevel;
        final int upperLevel;
        final int contextByte;
        final boolean outgoing;
        int listIndex;

        NonbaseIncEntry(ChEdge edge, int ownerFamily, int ownerNodeIdx, int lowerLevel, int upperLevel, boolean outgoing) {
            this.edge = edge;
            this.ownerFamily = ownerFamily;
            this.ownerNodeIdx = ownerNodeIdx;
            this.lowerLevel = lowerLevel;
            this.upperLevel = upperLevel;
            this.contextByte = contextIndex(lowerLevel, upperLevel);
            this.outgoing = outgoing;
        }
    }

    private static final class NonbaseNodePlan {
        final int nodeIdx;
        final int family;
        final List<NonbaseOwnedEntry> owned = new ArrayList<>(4);
        final List<NonbaseIncEntry> incoming = new ArrayList<>(4);
        final List<NonbaseIncEntry> outgoing = new ArrayList<>(4);
        int recordIdx;
        int localOrd;

        NonbaseNodePlan(int nodeIdx, int family) {
            this.nodeIdx = nodeIdx;
            this.family = family;
        }

        void assignOrdinals() {
            owned.sort(Comparator
                    .comparing((NonbaseOwnedEntry e) -> !e.isOutgoing) // Group 1 (outgoing) first, Group 2 (incoming) second
                    .thenComparing(Comparator.comparingInt((NonbaseOwnedEntry e) -> e.upperLevel).reversed())
                    .thenComparingInt(e -> e.lowerLevel)
                    .thenComparingInt(e -> e.edge.id));
            for (int i = 0; i < owned.size(); i++) {
                owned.get(i).ownedOrdinal = i;
            }
            Comparator<NonbaseIncEntry> incOrder = Comparator
                    .comparingInt((NonbaseIncEntry e) -> e.upperLevel).reversed()
                    .thenComparingInt(e -> e.lowerLevel)
                    .thenComparingInt(e -> e.edge.id);
            outgoing.sort(incOrder);
            incoming.sort(incOrder);
            int baseIncOff = owned.size();
            for (int i = 0; i < outgoing.size(); i++) {
                outgoing.get(i).listIndex = baseIncOff + i;
            }
            int inOff = baseIncOff + outgoing.size();
            for (int i = 0; i < incoming.size(); i++) {
                incoming.get(i).listIndex = inOff + i;
            }
        }

        int findOwnedBaseOrd(int baseEdgeIdx, boolean traverseForward) {
            for (int i = 0; i < owned.size(); i++) {
                NonbaseOwnedEntry oe = owned.get(i);
                if (oe.edge.level == 0 && oe.edge.baseEdgeIdx == baseEdgeIdx && oe.traverseForward == traverseForward) {
                    return i;
                }
            }
            return -1;
        }

        int findOwnedOrd(int edgeId, boolean traverseForward) {
            for (int i = 0; i < owned.size(); i++) {
                NonbaseOwnedEntry oe = owned.get(i);
                if (oe.edge.id == edgeId && oe.traverseForward == traverseForward) {
                    return i;
                }
            }
            return -1;
        }

        int findOwnedOrdForInc(int edgeId, boolean wantOutgoing) {
            for (int i = 0; i < owned.size(); i++) {
                NonbaseOwnedEntry oe = owned.get(i);
                if (oe.edge.id == edgeId && oe.isOutgoing == wantOutgoing) {
                    return i;
                }
            }
            return -1;
        }

        int findIncOrd(int edgeId) {
            for (int i = 0; i < outgoing.size(); i++) {
                NonbaseIncEntry ie = outgoing.get(i);
                if (ie.edge.id == edgeId) {
                    return ie.listIndex;
                }
            }
            for (int i = 0; i < incoming.size(); i++) {
                NonbaseIncEntry ie = incoming.get(i);
                if (ie.edge.id == edgeId) {
                    return ie.listIndex;
                }
            }
            return -1;
        }

        int findIncOrdForDir(int edgeId, boolean wantOutgoing) {
            List<NonbaseIncEntry> list = wantOutgoing ? outgoing : incoming;
            for (int i = 0; i < list.size(); i++) {
                NonbaseIncEntry ie = list.get(i);
                if (ie.edge.id == edgeId) {
                    return ie.listIndex;
                }
            }
            return -1;
        }
    }

    private LmoreShapesAndIndexBuilder() {}

    /**
     * Builds the 5 canonical Huffman codebooks for {@code tables.binary}:
     * Table 0 (Bits414 street-name + numeric odd/even/both + text symbols),
     * Table 1 & Table 2 (signed i16 house-range deltas + trailing sentinel 0),
     * Table 3 (uncompressed road bodies), and Table 4 (compressed shortcut bodies).
     */
    public static LmoreTables buildCompilerTables() {
        List<CanonicalHuffmanTable.SymbolFreq> t0Entries = new ArrayList<>();
        Set<String> seenT0 = new HashSet<>();

        boolean[] flagsSym0 = new boolean[TableSymbol.FLAG_COUNT]; // all-false -> Bits414 street-name-only element
        TableSymbol sym0 = new TableSymbol(flagsSym0, 0, 0, 0, 0, 0, 0, 0);
        addUniqueT0Symbol(t0Entries, seenT0, sym0, 100);
        addUniqueT0Symbol(t0Entries, seenT0, Bits414Codec.withAdditionalKind7RefFlag(sym0), 30);

        boolean[] flagsSym1 = new boolean[TableSymbol.FLAG_COUNT];
        flagsSym1[5] = true;
        flagsSym1[6] = true;
        flagsSym1[11] = true;
        addUniqueT0Symbol(t0Entries, seenT0, new TableSymbol(flagsSym1, 0, 0, 0, 0, 0, 0, 0), 30);

        boolean[] flagsSym2 = new boolean[TableSymbol.FLAG_COUNT];
        flagsSym2[11] = true;
        addUniqueT0Symbol(t0Entries, seenT0, new TableSymbol(flagsSym2, 0, 0, 0, 0, 0, 0, 0), 20);

        int[] parities = {TableSymbol.PARITY_EVEN, TableSymbol.PARITY_ODD, TableSymbol.PARITY_MIXED};
        for (int p : parities) {
            TableSymbol leftSym = Bits414Codec.numericSymbol(true, p, false, 0);
            TableSymbol rightSym = Bits414Codec.numericSymbol(false, 0, true, p);
            addUniqueT0Symbol(t0Entries, seenT0, leftSym, 40);
            addUniqueT0Symbol(t0Entries, seenT0, Bits414Codec.withAdditionalKind7RefFlag(leftSym), 12);
            addUniqueT0Symbol(t0Entries, seenT0, rightSym, 40);
            addUniqueT0Symbol(t0Entries, seenT0, Bits414Codec.withAdditionalKind7RefFlag(rightSym), 12);
        }
        for (int lp : parities) {
            for (int rp : parities) {
                TableSymbol bothSym = Bits414Codec.numericSymbol(true, lp, true, rp);
                addUniqueT0Symbol(t0Entries, seenT0, bothSym, 35);
                addUniqueT0Symbol(t0Entries, seenT0, Bits414Codec.withAdditionalKind7RefFlag(bothSym), 10);
            }
        }
        TableSymbol textL = Bits414Codec.textSymbol(true, false);
        TableSymbol textR = Bits414Codec.textSymbol(false, true);
        TableSymbol textB = Bits414Codec.textSymbol(true, true);
        addUniqueT0Symbol(t0Entries, seenT0, textL, 15);
        addUniqueT0Symbol(t0Entries, seenT0, Bits414Codec.withAdditionalKind7RefFlag(textL), 5);
        addUniqueT0Symbol(t0Entries, seenT0, textR, 15);
        addUniqueT0Symbol(t0Entries, seenT0, Bits414Codec.withAdditionalKind7RefFlag(textR), 5);
        addUniqueT0Symbol(t0Entries, seenT0, textB, 15);
        addUniqueT0Symbol(t0Entries, seenT0, Bits414Codec.withAdditionalKind7RefFlag(textB), 5);

        List<CanonicalHuffmanTable> tables = new ArrayList<>(LmoreTablesBuilder.TABLE_COUNT);
        tables.add(CanonicalHuffmanTable.build(t0Entries, 0xffff_ffffL));

        // Table 1: side-to-side signed i16 deltas (rightStart - leftStart, rightEnd - leftEnd) + sentinel 0
        tables.add(buildDeltaTable(new short[]{0, 1, 2, -1, -2, 4, 6, 8, 10, 12, 16, 20, 50, 98, 100, 0}));
        // Table 2: along-segment signed i16 span deltas (end - start) + sentinel 0
        tables.add(buildDeltaTable(new short[]{0, 2, 4, 6, 8, 10, 12, 16, 18, 20, 30, 50, 98, 100, 200, 0}));

        // Tables 3 & 4: road-body attribute tables (strides 4 and 2)
        int[] roadStrides = {4, 2};
        for (int stride : roadStrides) {
            List<CanonicalHuffmanTable.SymbolFreq> entries = new ArrayList<>();
            for (int v = 0; v < 8; v++) {
                byte[] sym = new byte[stride];
                sym[0] = (byte) v;
                entries.add(new CanonicalHuffmanTable.SymbolFreq(sym, Math.max(1, 32 >> v)));
            }
            tables.add(CanonicalHuffmanTable.build(entries, entries.size() - 1));
        }
        return LmoreTablesBuilder.assemble(tables);
    }

    private static void addUniqueT0Symbol(
            List<CanonicalHuffmanTable.SymbolFreq> out,
            Set<String> seenHex,
            TableSymbol sym,
            long freq) {
        byte[] enc = sym.encode(5);
        String key = Arrays.toString(enc);
        if (seenHex.add(key)) {
            out.add(new CanonicalHuffmanTable.SymbolFreq(enc, freq));
        }
    }

    private static CanonicalHuffmanTable buildDeltaTable(short[] deltasWithSentinelLast) {
        List<CanonicalHuffmanTable.SymbolFreq> entries = new ArrayList<>(deltasWithSentinelLast.length);
        for (int i = 0; i < deltasWithSentinelLast.length; i++) {
            byte[] p = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(deltasWithSentinelLast[i]).array();
            long freq = (i == deltasWithSentinelLast.length - 1) ? 1L : Math.max(10L, 200L - i * 10L);
            entries.add(new CanonicalHuffmanTable.SymbolFreq(p, freq));
        }
        return CanonicalHuffmanTable.build(entries, deltasWithSentinelLast.length - 1);
    }

    /**
     * Compiles all routable road segments and turn restrictions into self-consistent Lmore binaries.
     */
    public static BuiltLmoreDataset build(
            List<OsmInputReader.OsmRoadSegment> segments,
            List<OsmInputReader.RawTurnRestriction> rawRestrictions) throws IOException {
        return build(segments, rawRestrictions, List.of(), RegionProfile.NAUC, false);
    }

    /**
     * Compiles all routable road segments and turn restrictions into self-consistent Lmore binaries,
     * including real {@code cached_shape_point.binary} records for long segments (>9999 m) and
     * optional multi-level contracted shortcuts ({@code data.binary1..K}, {@code shortcuts.binary},
     * {@code shortcuts_index.binary}, and {@code shortcut_weight/*}).
     */
    public static BuiltLmoreDataset build(
            List<OsmInputReader.OsmRoadSegment> segments,
            List<OsmInputReader.RawTurnRestriction> rawRestrictions,
            RegionProfile regionProfile,
            boolean enableShortcuts) throws IOException {
        return build(segments, rawRestrictions, List.of(), regionProfile, enableShortcuts);
    }

    /**
     * Compiles all routable road segments, turn restrictions, and optional address points into
     * in-memory Lmore byte arrays (recommended for small datasets and unit tests).
     */
    public static BuiltLmoreDataset build(
            List<OsmInputReader.OsmRoadSegment> segments,
            List<OsmInputReader.RawTurnRestriction> rawRestrictions,
            List<OsmInputReader.OsmAddressPoint> addressPoints,
            RegionProfile regionProfile,
            boolean enableShortcuts) throws IOException {
        Map<String, MemorySink> sinks = new LinkedHashMap<>();
        CompileOutcome outcome = compileToSinks(
                segments, rawRestrictions, addressPoints, regionProfile, enableShortcuts,
                name -> {
                    MemorySink ms = new MemorySink();
                    sinks.put(name, ms);
                    return ms;
                });

        List<byte[]> nonbaseData = new ArrayList<>();
        for (int f = 1; f < outcome.tierCounts.length; f++) {
            MemorySink ms = sinks.get("data.binary" + f);
            nonbaseData.add(ms != null ? ms.toByteArray() : new byte[0]);
        }
        byte[] data1 = nonbaseData.isEmpty() ? new byte[0] : nonbaseData.get(0);
        return new BuiltLmoreDataset(
                outcome.tablesBytes,
                outcome.commonDataBytes,
                sinkBytes(sinks, "second_index.binary"),
                sinkBytes(sinks, "data.binary0"),
                data1,
                nonbaseData,
                outcome.tierCounts,
                sinkBytes(sinks, "shapes_points.binary"),
                sinkBytes(sinks, "shapes_attribute.binary"),
                sinkBytes(sinks, "shortcuts.binary"),
                sinkBytes(sinks, "shortcuts_index.binary"),
                sinkBytes(sinks, "cached_shape_point.binary"),
                outcome.ecoWeights,
                outcome.accWeights,
                outcome.baseRecordCount,
                outcome.nonbaseRecordCount,
                outcome.baseRecordCount + outcome.nonbaseRecordCount,
                outcome.edgePlacements);
    }

    /**
     * Streams all compiled {@code lmore_data/} files directly to {@code lmoreDir} via
     * {@link FileChannel}-backed buffered streams with 64-bit {@code long} offset tracking,
     * avoiding monolithic in-memory {@link ByteArrayOutputStream} allocations.
     */
    public static BuiltLmoreDirectory buildToDirectory(
            Path lmoreDir,
            List<OsmInputReader.OsmRoadSegment> segments,
            List<OsmInputReader.RawTurnRestriction> rawRestrictions,
            List<OsmInputReader.OsmAddressPoint> addressPoints,
            RegionProfile regionProfile,
            boolean enableShortcuts) throws IOException {
        Files.createDirectories(lmoreDir);
        Map<String, Long> fileSizes = new LinkedHashMap<>();
        List<StreamingFileSink> opened = new ArrayList<>();
        CompileOutcome outcome;
        try {
            outcome = compileToSinks(
                    segments, rawRestrictions, addressPoints, regionProfile, enableShortcuts,
                    name -> {
                        StreamingFileSink s = new StreamingFileSink(lmoreDir.resolve(name));
                        opened.add(s);
                        return s;
                    });
        } finally {
            for (StreamingFileSink s : opened) {
                s.close();
            }
        }
        Files.write(lmoreDir.resolve("tables.binary"), outcome.tablesBytes);
        Files.write(lmoreDir.resolve("common_data.binary"), outcome.commonDataBytes);
        for (int f = 0; f < outcome.tierCounts.length; f++) {
            String fname = "data.binary" + f;
            fileSizes.put(fname, Files.size(lmoreDir.resolve(fname)));
        }
        long[] nbBytes = new long[Math.max(0, outcome.tierCounts.length - 1)];
        for (int f = 1; f < outcome.tierCounts.length; f++) {
            nbBytes[f - 1] = fileSizes.getOrDefault("data.binary" + f, 0L);
        }
        return new BuiltLmoreDirectory(
                lmoreDir,
                outcome.tierCounts,
                outcome.baseRecordCount,
                outcome.nonbaseRecordCount,
                outcome.baseRecordCount + outcome.nonbaseRecordCount,
                fileSizes.getOrDefault("data.binary0", 0L),
                nbBytes,
                Files.size(lmoreDir.resolve("shapes_points.binary")),
                Files.size(lmoreDir.resolve("shapes_attribute.binary")),
                Files.size(lmoreDir.resolve("shortcuts.binary")),
                Files.size(lmoreDir.resolve("shortcuts_index.binary")),
                Files.size(lmoreDir.resolve("cached_shape_point.binary")),
                Files.size(lmoreDir.resolve("second_index.binary")),
                outcome.ecoWeights,
                outcome.accWeights,
                outcome.edgePlacements);
    }

    private static byte[] sinkBytes(Map<String, MemorySink> sinks, String name) {
        MemorySink s = sinks.get(name);
        return s != null ? s.toByteArray() : new byte[0];
    }

    private record CompileOutcome(
            byte[] tablesBytes,
            byte[] commonDataBytes,
            int[] tierCounts,
            int baseRecordCount,
            int nonbaseRecordCount,
            byte[] ecoWeights,
            byte[] accWeights,
            Map<Integer, EdgePlacement> edgePlacements) {}

    private static CompileOutcome compileToSinks(
            List<OsmInputReader.OsmRoadSegment> segments,
            List<OsmInputReader.RawTurnRestriction> rawRestrictions,
            List<OsmInputReader.OsmAddressPoint> addressPoints,
            RegionProfile regionProfile,
            boolean enableShortcuts,
            SinkFactory sinkFactory) throws IOException {
        if (segments == null || segments.isEmpty()) {
            throw new IllegalArgumentException("Cannot build Lmore dataset with 0 road segments");
        }
        final int segCount = segments.size();
        RegionProfile profile = regionProfile != null ? regionProfile : RegionProfile.NAUC;
        List<OsmInputReader.RawTurnRestriction> safeRestrictions =
                rawRestrictions != null ? rawRestrictions : List.of();

        LmoreTables ktTables = buildCompilerTables();
        byte[] tablesBytes = serializeTables(ktTables);
        List<CanonicalHuffmanTable> huffTables = new ArrayList<>(5);
        for (LmoreTables.HuffmanTable ht : ktTables.tables()) {
            huffTables.add(CanonicalHuffmanTable.fromKaitai(ht));
        }
        CanonicalHuffmanTable table3 = huffTables.get(3);
        CanonicalHuffmanTable table4 = huffTables.get(4);

        // Pre-index only way IDs referenced by turn restrictions (avoids a full-dataset wayToEdges map)
        Set<Long> restrictedWayIds = safeRestrictions.isEmpty() ? null : new HashSet<>(safeRestrictions.size() * 2);
        Set<Long> restrictedViaOsmIds = safeRestrictions.isEmpty() ? null : new HashSet<>(safeRestrictions.size());
        if (restrictedWayIds != null) {
            for (OsmInputReader.RawTurnRestriction r : safeRestrictions) {
                if (r.viaNodeId() >= 0) {
                    restrictedWayIds.add(r.fromWayId());
                    restrictedWayIds.add(r.toWayId());
                    restrictedViaOsmIds.add(r.viaNodeId());
                }
            }
        }

        // Pre-group address points by uppercase street name so only matching segments are indexed
        Map<String, List<OsmInputReader.OsmAddressPoint>> addrsByStreet = null;
        if (addressPoints != null && !addressPoints.isEmpty()) {
            addrsByStreet = new LinkedHashMap<>();
            for (OsmInputReader.OsmAddressPoint ap : addressPoints) {
                if (ap.houseNumber() <= 0 || ap.street() == null || ap.street().isBlank()) {
                    continue;
                }
                String stUpper = ap.street().trim().toUpperCase(Locale.ROOT);
                addrsByStreet.computeIfAbsent(stUpper, k -> new ArrayList<>()).add(ap);
            }
            if (addrsByStreet.isEmpty()) {
                addrsByStreet = null;
            }
        }

        // Single sequential pass over segments: collect speeds/shields, primitive node/edge tables,
        // restriction way hits, and inline/street-matched house-number data.
        Set<String> speedSet = new LinkedHashSet<>();
        List<RoutingSemantics.RouteShield> shields = new ArrayList<>();
        PrimitiveNodeTable nodeTable = new PrimitiveNodeTable(Math.min(segCount + 16, 1 << 20));
        EdgeCache edgeCache = new EdgeCache(segCount, nodeTable);
        Map<Long, IntList> wayToEdgeIndices = restrictedWayIds == null ? null : new HashMap<>();
        Map<Integer, IntList> leftNumsBySeg = new HashMap<>();
        Map<Integer, IntList> rightNumsBySeg = new HashMap<>();
        Map<String, IntList> streetToSegs = addrsByStreet == null ? null : new HashMap<>();
        Map<Integer, String> matchedSegCityUpper = addrsByStreet == null ? null : new HashMap<>();

        for (int ei = 0; ei < segCount; ei++) {
            OsmInputReader.OsmRoadSegment seg = segments.get(ei);
            speedSet.add(RoutingSemantics.formatCommonDataSpeedString(seg.maxSpeedKph(), seg.maxSpeedKph()));
            if (seg.ref() != null && !seg.ref().isBlank()) {
                shields.addAll(RoutingSemantics.classifyRouteRef(seg.ref()).shields());
            }

            List<OsmInputReader.FixedPoint> pts = seg.points();
            OsmInputReader.FixedPoint p0 = pts.get(0);
            OsmInputReader.FixedPoint pN = pts.get(pts.size() - 1);
            int sIdx = nodeTable.getOrAdd(seg.startNodeId(), p0.latE5(), p0.lonE5());
            int eIdx = nodeTable.getOrAdd(seg.endNodeId(), pN.latE5(), pN.lonE5());
            if (p0.latE5() != nodeTable.latE5[sIdx] || p0.lonE5() != nodeTable.lonE5[sIdx]
                    || pN.latE5() != nodeTable.latE5[eIdx] || pN.lonE5() != nodeTable.lonE5[eIdx]) {
                if (edgeCache.endpointCoordOverrides == null) {
                    edgeCache.endpointCoordOverrides = new HashMap<>();
                }
                edgeCache.endpointCoordOverrides.put(ei, new int[]{p0.latE5(), p0.lonE5(), pN.latE5(), pN.lonE5()});
            }

            edgeCache.startNodeIdx[ei] = sIdx;
            edgeCache.endNodeIdx[ei] = eIdx;
            edgeCache.lengthMetres[ei] = seg.lengthMetres();
            RoutingSemantics.RoadAttributes ra = seg.routingAttributes();
            edgeCache.attrB1[ei] = (byte) ((ra.speedCategory() & 0x0f) | ((ra.priority() & 0x07) << 4));
            edgeCache.attrB2[ei] = (byte) ((ra.roadType() & 0x0f) | ((ra.subType() & 0x0f) << 4));
            edgeCache.dirFlags[ei] = (byte) ((seg.oneWayForward() ? 1 : 0) | (seg.oneWayBackward() ? 2 : 0));
            edgeCache.maxSpeedKph[ei] = (short) Math.max(0, Math.min(32767, seg.maxSpeedKph()));

            if (restrictedWayIds != null && restrictedWayIds.contains(seg.osmWayId())) {
                wayToEdgeIndices.computeIfAbsent(seg.osmWayId(), k -> new IntList(4)).add(ei);
            }

            if (seg.houseNumbers() != null && !seg.houseNumbers().isEmpty()) {
                parseInlineHouseNumbers(ei, seg.houseNumbers(), leftNumsBySeg, rightNumsBySeg);
            }

            if (addrsByStreet != null && seg.name() != null && !seg.name().isBlank()) {
                String nmUpper = seg.name().trim().toUpperCase(Locale.ROOT);
                if (addrsByStreet.containsKey(nmUpper)) {
                    streetToSegs.computeIfAbsent(nmUpper, k -> new IntList(4)).add(ei);
                    if (seg.city() != null && !seg.city().isBlank()) {
                        matchedSegCityUpper.put(ei, seg.city().trim().toUpperCase(Locale.ROOT));
                    }
                }
            }
        }

        LmoreCommonDataBuilder.BuiltCommonData commonData =
                LmoreCommonDataBuilder.buildForRegionWithShields(
                        profile, new ArrayList<>(speedSet), List.of(), shields);

        // Resolve restricted via nodes before dropping the osmId -> nodeIdx hash index
        boolean[] isRestrictedViaNode = null;
        if (restrictedViaOsmIds != null && !restrictedViaOsmIds.isEmpty()) {
            isRestrictedViaNode = new boolean[nodeTable.count];
            for (long viaOsmId : restrictedViaOsmIds) {
                int vIdx = nodeTable.find(viaOsmId);
                if (vIdx >= 0) {
                    isRestrictedViaNode[vIdx] = true;
                }
            }
        }
        nodeTable.dropLookupIndex();
        edgeCache.buildAdjacencyCsr();

        // Plan multi-level CH first so we know which base nodes are promoted to family >= 1
        HierarchyPlan chPlan = enableShortcuts
                ? planHierarchy(edgeCache, isRestrictedViaNode)
                : HierarchyPlan.empty();
        boolean[] promotedBaseNodes = new boolean[nodeTable.count];
        for (int f = 1; f <= chPlan.maxFamily; f++) {
            for (NonbaseNodePlan np : chPlan.nodePlans[f]) {
                promotedBaseNodes[np.nodeIdx] = true;
            }
        }

        // Base-to-promoted edges must be owned by the fam-0 endpoint (A12 invariant: owned src_fam <= dst_fam,
        // incRef src_fam >= dst_fam). Re-orient any promoted->base edge so the fam-0 endpoint owns it in data.binary0.
        boolean anyFlipped = false;
        for (int ei = 0; ei < segCount; ei++) {
            int sIdx = edgeCache.startNodeIdx[ei];
            int eIdx = edgeCache.endNodeIdx[ei];
            if (chPlan.familyOf(sIdx) > 0 && chPlan.familyOf(eIdx) == 0) {
                edgeCache.edgeFlipped[ei] = true;
                edgeCache.startNodeIdx[ei] = eIdx;
                edgeCache.endNodeIdx[ei] = sIdx;
                int df = edgeCache.dirFlags[ei] & 0xff;
                edgeCache.dirFlags[ei] = (byte) ((df & ~3) | ((df & 1) << 1) | ((df >> 1) & 1));
                if (edgeCache.endpointCoordOverrides != null) {
                    int[] ov = edgeCache.endpointCoordOverrides.get(ei);
                    if (ov != null) {
                        edgeCache.endpointCoordOverrides.put(ei, new int[]{ov[2], ov[3], ov[0], ov[1]});
                    }
                }
                IntList lNums = leftNumsBySeg.remove(ei);
                IntList rNums = rightNumsBySeg.remove(ei);
                if (rNums != null) leftNumsBySeg.put(ei, rNums);
                if (lNums != null) rightNumsBySeg.put(ei, lNums);
                anyFlipped = true;
            }
        }
        if (anyFlipped) {
            edgeCache.buildAdjacencyCsr();
        }
        edgeCache.sortDirectionalBaseCsr();

        // Compile turn restrictions + match Bits414 house ranges after base edge orientation is finalized
        Map<Integer, List<TurnRestrictionCompiler.TailEntry>> compiledTurns =
                compileTurnRestrictions(safeRestrictions, edgeCache, wayToEdgeIndices);
        Map<Integer, SegmentHouseRange> houseRangesByEdge = matchHouseRanges(
                segments, addrsByStreet, streetToSegs, matchedSegCityUpper, leftNumsBySeg, rightNumsBySeg);

        // Partition base nodes into balanced spatial cells
        int[] allBaseNodes = new int[nodeTable.count];
        for (int ni = 0; ni < nodeTable.count; ni++) {
            allBaseNodes[ni] = ni;
        }
        List<CellBucket> baseCells = buildBalancedCells(allBaseNodes, null, edgeCache, true);
        baseCells.sort(CELL_CODE_ORDER);

        int[] baseNodeRecIdx = new int[nodeTable.count];
        int[] baseNodeLocalOrd = new int[nodeTable.count];
        for (int ci = 0; ci < baseCells.size(); ci++) {
            CellBucket cell = baseCells.get(ci);
            cell.recordIdx = ci;
            sortCellNodeIndices(cell.nodeIndices, promotedBaseNodes, nodeTable.nodeIds);
            for (int ni = 0; ni < cell.nodeIndices.length; ni++) {
                int nodeIdx = cell.nodeIndices[ni];
                baseNodeRecIdx[nodeIdx] = ci;
                baseNodeLocalOrd[nodeIdx] = ni;
            }
        }

        // Partition non-base CH levels 1..K before emitting data.binary0 so promoted
        // base-shard edges and incident refs can target their data.binary1..K records.
        NonbasePartition nbPart = partitionNonbaseCells(chPlan, baseCells.size(), edgeCache);

        // Open streaming sinks
        ByteSink data0Out = sinkFactory.open("data.binary0");
        ByteSink shapesPtsOut = sinkFactory.open("shapes_points.binary");
        ByteSink shapesAttrOut = sinkFactory.open("shapes_attribute.binary");
        ByteSink cachedShapeOut = sinkFactory.open("cached_shape_point.binary");
        ByteSink secondIdxOut = sinkFactory.open("second_index.binary");
        ByteSink shortcutsOut = sinkFactory.open("shortcuts.binary");
        ByteSink shortcutsIdxOut = sinkFactory.open("shortcuts_index.binary");

        EdgePlacementList edgePlacements = new EdgePlacementList(segCount);
        int[] baseEdgeOwnedOrd = new int[segCount];
        int[] baseEdgeAttrPrefix = new int[segCount];
        LongIntOpenMap crossCellAttrPrefix = new LongIntOpenMap(1024);
        IntList[] extraAttrEdgesByCell = new IntList[baseCells.size()];
        if (chPlan.maxFamily > 0) {
            for (int f = 1; f <= chPlan.maxFamily; f++) {
                for (NonbaseNodePlan np : chPlan.nodePlans[f]) {
                    int ownerBaseCell = baseNodeRecIdx[np.nodeIdx];
                    for (NonbaseOwnedEntry oe : np.owned) {
                        if (oe.edge.level != 0) {
                            continue;
                        }
                        int bei = oe.edge.baseEdgeIdx;
                        if (baseNodeRecIdx[edgeCache.startNodeIdx[bei]] != ownerBaseCell) {
                            IntList list = extraAttrEdgesByCell[ownerBaseCell];
                            if (list == null) {
                                list = new IntList(4);
                                extraAttrEdgesByCell[ownerBaseCell] = list;
                            }
                            if (!list.contains(bei)) {
                                list.add(bei);
                            }
                        }
                    }
                }
            }
        }
        CellEncodeScratch scratch = new CellEncodeScratch();

        for (CellBucket cell : baseCells) {
            scratch.cellOwnedEdges.clear();
            for (int nodeIdx : cell.nodeIndices) {
                int hStart = edgeCache.nodeOwnedHead[nodeIdx];
                int hEnd = edgeCache.nodeOwnedHead[nodeIdx + 1];
                for (int p = hStart; p < hEnd; p++) {
                    scratch.cellOwnedEdges.add(edgeCache.nodeOwnedEdges[p]);
                }
            }
            int cellEdgeCount = scratch.cellOwnedEdges.size();
            scratch.ensureCellEdgeCapacity(cellEdgeCount);
            for (int k = 0; k < cellEdgeCount; k++) {
                scratch.cellSegs[k] = segments.get(scratch.cellOwnedEdges.get(k));
            }

            // 1. shapes_attribute.binary record (zlib)
            byte[] attrZlib = buildCellAttributeRecord(
                    scratch, cellEdgeCount,
                    extraAttrEdgesByCell[cell.recordIdx], segments, cell.recordIdx,
                    baseEdgeAttrPrefix, crossCellAttrPrefix,
                    houseRangesByEdge, profile, commonData, huffTables);
            long attrOff = shapesAttrOut.position();
            shapesAttrOut.writeBytes(attrZlib);

            // 2. shapes_points.binary record
            byte[] shapesRec = buildCellShapesPointsRecord(cell, scratch, cellEdgeCount, edgeCache);
            long shapesOff = shapesPtsOut.position();
            shapesPtsOut.writeBytes(shapesRec);

            // 3. data.binary0 shard
            int baseCutoff = 0;
            for (int nodeIdx : cell.nodeIndices) {
                if (promotedBaseNodes[nodeIdx] && baseCutoff < 255) {
                    baseCutoff++;
                } else {
                    break;
                }
            }
            List<ShortcutsAndShardBuilder.ShardNodeSpec> shardNodes = new ArrayList<>(cell.nodeIndices.length);
            int cellSegCursor = 0;
            for (int localOrd = 0; localOrd < cell.nodeIndices.length; localOrd++) {
                int nodeIdx = cell.nodeIndices[localOrd];
                int ownStart = edgeCache.nodeOwnedHead[nodeIdx];
                int ownEnd = edgeCache.nodeOwnedHead[nodeIdx + 1];
                int ownCount = ownEnd - ownStart;
                List<byte[]> ownedBodies = new ArrayList<>(ownCount);
                List<Integer> ownedFlags = new ArrayList<>(ownCount);
                int maxOutM = 0;
                int baseOwnedOutCnt = 0;
                int baseOwnedInCnt = 0;

                for (int ownIdx = 0; ownIdx < ownCount; ownIdx++) {
                    int ei = edgeCache.nodeOwnedEdges[ownStart + ownIdx];
                    int df = edgeCache.dirFlags[ei] & 0xff;
                    if ((df & 1) != 0) baseOwnedOutCnt++;
                    if ((df & 2) != 0) baseOwnedInCnt++;
                    OsmInputReader.OsmRoadSegment seg = scratch.cellSegs[cellSegCursor];
                    int attrPrefix = scratch.edgeAttrFrameOffsets[cellSegCursor];
                    cellSegCursor++;

                    int lenM = edgeCache.lengthMetres[ei];
                    maxOutM = Math.max(maxOutM, lenM);
                    List<OsmInputReader.FixedPoint> pts = edgeCache.orientedPoints(ei, seg.points());
                    int ownerBearing = bearing7(pts.get(0), pts.get(1));
                    int oppBearing = bearing7(pts.get(pts.size() - 1), pts.get(pts.size() - 2));

                    int endNodeIdx = edgeCache.endNodeIdx[ei];
                    boolean nodeIsPromoted = promotedBaseNodes[nodeIdx];
                    NonbaseNodePlan targetPlan = (!nodeIsPromoted) ? nbPart.lowestPromotedPlan[endNodeIdx] : null;
                    int targetRec = (targetPlan != null) ? targetPlan.recordIdx : baseNodeRecIdx[endNodeIdx];
                    int targetOrd = (targetPlan != null) ? targetPlan.localOrd : baseNodeLocalOrd[endNodeIdx];
                    Integer delta = (targetRec == cell.recordIdx) ? null : (targetRec - cell.recordIdx);

                    List<TurnRestrictionCompiler.TailEntry> tails = compiledTurns.getOrDefault(ei, List.of());
                    byte[] tuple4 = edgeCache.toTuple4Bytes(ei, !tails.isEmpty(), edgeCache.dirFlags[ei] & 0xff);
                    int flagIdx = commonData.section8IndexByHighway().getOrDefault(seg.highway(), 3);

                    Long cachedShapeOff = null;
                    if (lenM > 9999) {
                        cachedShapeOff = cachedShapeOut.position();
                        cachedShapeOut.writeBytes(encodeCachedShapeForSegment(pts, lenM));
                    }

                    byte[] body = RoadBodyCodec.encodeUncompressedBody(
                            ownerBearing, oppBearing, targetOrd, delta,
                            tuple4, (int) table3.sentinelIndex(), table3,
                            lenM, attrPrefix, 0, cachedShapeOff, tails);
                    ownedBodies.add(body);
                    ownedFlags.add(0x00);
                    baseEdgeOwnedOrd[ei] = ownIdx;
                    edgePlacements.set(ei, cell.recordIdx, localOrd, ownIdx, flagIdx);
                }

                int inStart = edgeCache.nodeInHead[nodeIdx];
                int inEnd = edgeCache.nodeInHead[nodeIdx + 1];
                List<ShortcutsAndShardBuilder.IncidentRefSpec> incRefs = new ArrayList<>(inEnd - inStart);
                int maxInM = 0;
                int baseIncOutCnt = 0;
                int baseIncInCnt = 0;
                for (int p = inStart; p < inEnd; p++) {
                    int ei = edgeCache.nodeInEdges[p];
                    int df = edgeCache.dirFlags[ei] & 0xff;
                    if ((df & 2) != 0) baseIncOutCnt++;
                    if ((df & 1) != 0) baseIncInCnt++;
                    maxInM = Math.max(maxInM, edgeCache.lengthMetres[ei]);
                    int startNodeIdx = edgeCache.startNodeIdx[ei];
                    int ownerRec = baseNodeRecIdx[startNodeIdx];
                    int ownerOrd = baseNodeLocalOrd[startNodeIdx];
                    int targetOrd = 0;
                    int oStart = edgeCache.nodeOwnedHead[startNodeIdx];
                    int oEnd = edgeCache.nodeOwnedHead[startNodeIdx + 1];
                    for (int op = oStart; op < oEnd; op++) {
                        if (edgeCache.nodeOwnedEdges[op] == ei) {
                            targetOrd = op - oStart;
                            break;
                        }
                    }
                    Integer delta = (ownerRec == cell.recordIdx) ? null : (ownerRec - cell.recordIdx);
                    incRefs.add(new ShortcutsAndShardBuilder.IncidentRefSpec(
                            false, false, 0, targetOrd, ownerOrd, delta, false));
                }

                long l0Fwd = 0L;
                long l0BackDelta = 0L;
                if (localOrd < baseCutoff) {
                    l0Fwd = computeLevel0Budget(maxOutM);
                    long l0Bwd = computeLevel0Budget(maxInM);
                    l0BackDelta = l0Bwd - l0Fwd;
                }

                shardNodes.add(new ShortcutsAndShardBuilder.ShardNodeSpec(
                        false, false, false, false, false,
                        baseOwnedOutCnt, incRefs.size(),
                        baseIncOutCnt, baseIncInCnt, baseOwnedInCnt, 1,
                        0, 0, l0Fwd, l0BackDelta, null,
                        ownedBodies, ownedFlags, incRefs));
            }

            byte[] shardBytes = ShortcutsAndShardBuilder.encodeShard(false, 0, 0, 0, baseCutoff, shardNodes);
            long dataOff = data0Out.position();
            data0Out.writeBytes(shardBytes);

            writeSecondIndexRow(secondIdxOut, scratch, cell.code.low(), cell.code.high(),
                    dataOff, shardBytes.length, shapesOff, shapesRec.length, attrOff, attrZlib.length);
        }
        Arrays.fill(scratch.cellSegs, null);

        // Build and stream non-base CH levels 1..K
        NonbaseEmissionResult nbRes = emitNonbaseLevels(
                chPlan, nbPart, segments, edgeCache,
                baseNodeRecIdx, baseNodeLocalOrd, baseEdgeOwnedOrd,
                baseEdgeAttrPrefix, crossCellAttrPrefix,
                compiledTurns,
                table3, table4, sinkFactory, secondIdxOut, shortcutsOut, cachedShapeOut, scratch);

        shortcutsIdxOut.writeBytes(nbRes.shortcutsIndexBytes);

        int[] tierCounts = new int[1 + nbRes.perFamilyCellCounts.length];
        tierCounts[0] = baseCells.size();
        int totalNonbase = 0;
        for (int i = 0; i < nbRes.perFamilyCellCounts.length; i++) {
            tierCounts[i + 1] = nbRes.perFamilyCellCounts[i];
            totalNonbase += nbRes.perFamilyCellCounts[i];
        }

        return new CompileOutcome(
                tablesBytes,
                commonData.bytes(),
                tierCounts,
                baseCells.size(),
                totalNonbase,
                nbRes.ecoWeightsBytes,
                nbRes.accWeightsBytes,
                edgePlacements);
    }

    private static void writeSecondIndexRow(
            ByteSink out,
            CellEncodeScratch scratch,
            int keyLo,
            int keyHi,
            long dataOff,
            long dataLen,
            long shapesOff,
            long shapesLen,
            long attrOff,
            long attrLen) throws IOException {
        ByteBuffer row = scratch.rowBuf32;
        row.clear();
        row.putInt(keyLo);
        row.putInt(keyHi);
        row.putInt((int) dataOff);
        row.putInt((int) dataLen);
        row.putInt((int) shapesOff);
        row.putInt((int) shapesLen);
        row.putInt((int) attrOff);
        row.putInt((int) attrLen);
        out.writeBytes(scratch.row32);
    }

    // --- Multi-level Contraction Hierarchy Planner ---

    private static final class HierarchyPlan {
        final int maxFamily;
        final List<ChEdge>[] levelShortcuts; // family 1..maxFamily -> shortcuts created at family
        final List<NonbaseNodePlan>[] nodePlans; // family 1..maxFamily -> insertion-ordered plans
        final IntIntOpenMap[] nodePlanLookup; // family 1..maxFamily -> nodeIdx -> pos in nodePlans[f]

        HierarchyPlan(
                int maxFamily,
                List<ChEdge>[] levelShortcuts,
                List<NonbaseNodePlan>[] nodePlans,
                IntIntOpenMap[] nodePlanLookup) {
            this.maxFamily = maxFamily;
            this.levelShortcuts = levelShortcuts;
            this.nodePlans = nodePlans;
            this.nodePlanLookup = nodePlanLookup;
        }

        @SuppressWarnings("unchecked")
        static HierarchyPlan empty() {
            return new HierarchyPlan(0, new List[0], new List[0], new IntIntOpenMap[0]);
        }

        boolean isNodeInFamily(int family, int nodeIdx) {
            return family >= 1 && family <= maxFamily && nodePlanLookup[family].get(nodeIdx) >= 0;
        }

        int familyOf(int nodeIdx) {
            for (int f = 1; f <= maxFamily; f++) {
                if (nodePlanLookup[f].get(nodeIdx) >= 0) {
                    return f;
                }
            }
            return 0;
        }

        NonbaseNodePlan getPlan(int family, int nodeIdx) {
            int pos = nodePlanLookup[family].get(nodeIdx);
            return pos >= 0 ? nodePlans[family].get(pos) : null;
        }

        NonbaseNodePlan getOrCreatePlan(int family, int nodeIdx) {
            IntIntOpenMap map = nodePlanLookup[family];
            int pos = map.get(nodeIdx);
            if (pos >= 0) {
                return nodePlans[family].get(pos);
            }
            NonbaseNodePlan plan = new NonbaseNodePlan(nodeIdx, family);
            int newPos = nodePlans[family].size();
            nodePlans[family].add(plan);
            map.put(nodeIdx, newPos);
            return plan;
        }
    }

    /** Primitive parallel-array active edge storage for CH rounds. */
    private static final class ActiveEdges {
        int count;
        int[] id;
        int[] level;
        int[] startNodeIdx;
        int[] endNodeIdx;
        byte[] dirFlags;
        int[] lengthMetres;
        double[] fastestCost;
        byte[] minRoadType;
        byte[] maxRoadType;
        short[] speedKph;
        int[] baseEdgeIdx;
        ChEdge[] materialized;

        ActiveEdges(int capacity) {
            int cap = Math.max(16, capacity);
            this.id = new int[cap];
            this.level = new int[cap];
            this.startNodeIdx = new int[cap];
            this.endNodeIdx = new int[cap];
            this.dirFlags = new byte[cap];
            this.lengthMetres = new int[cap];
            this.fastestCost = new double[cap];
            this.minRoadType = new byte[cap];
            this.maxRoadType = new byte[cap];
            this.speedKph = new short[cap];
            this.baseEdgeIdx = new int[cap];
            this.materialized = new ChEdge[cap];
        }

        void addBase(int edgeId, int startIdx, int endIdx, byte dir, int lenM, double fastest, int rt, short kph, int baseEi) {
            int idx = count++;
            ensureCap(count);
            id[idx] = edgeId;
            level[idx] = 0;
            startNodeIdx[idx] = startIdx;
            endNodeIdx[idx] = endIdx;
            dirFlags[idx] = dir;
            lengthMetres[idx] = lenM;
            fastestCost[idx] = fastest;
            minRoadType[idx] = (byte) rt;
            maxRoadType[idx] = (byte) rt;
            speedKph[idx] = kph;
            baseEdgeIdx[idx] = baseEi;
            materialized[idx] = null;
        }

        void addFromExisting(ActiveEdges src, int sIdx) {
            int idx = count++;
            ensureCap(count);
            id[idx] = src.id[sIdx];
            level[idx] = src.level[sIdx];
            startNodeIdx[idx] = src.startNodeIdx[sIdx];
            endNodeIdx[idx] = src.endNodeIdx[sIdx];
            dirFlags[idx] = src.dirFlags[sIdx];
            lengthMetres[idx] = src.lengthMetres[sIdx];
            fastestCost[idx] = src.fastestCost[sIdx];
            minRoadType[idx] = src.minRoadType[sIdx];
            maxRoadType[idx] = src.maxRoadType[sIdx];
            speedKph[idx] = src.speedKph[sIdx];
            baseEdgeIdx[idx] = src.baseEdgeIdx[sIdx];
            materialized[idx] = src.materialized[sIdx];
        }

        void addShortcut(ChEdge sc) {
            int idx = count++;
            ensureCap(count);
            id[idx] = sc.id;
            level[idx] = sc.level;
            startNodeIdx[idx] = sc.startNodeIdx;
            endNodeIdx[idx] = sc.endNodeIdx;
            dirFlags[idx] = 1; // shortcuts are forward-only
            lengthMetres[idx] = sc.lengthMetres;
            fastestCost[idx] = sc.fastestCost;
            minRoadType[idx] = (byte) sc.minRoadType;
            maxRoadType[idx] = (byte) sc.maxRoadType;
            speedKph[idx] = (short) Math.min(32767, sc.speedKph);
            baseEdgeIdx[idx] = -1;
            materialized[idx] = sc;
        }

        ChEdge materialize(int idx) {
            ChEdge e = materialized[idx];
            if (e == null) {
                e = new ChEdge(
                        id[idx], level[idx], startNodeIdx[idx], endNodeIdx[idx],
                        lengthMetres[idx], fastestCost[idx], minRoadType[idx] & 0xff, maxRoadType[idx] & 0xff,
                        speedKph[idx] & 0xffff, baseEdgeIdx[idx],
                        new ChEdge[0], 0, new int[]{baseEdgeIdx[idx]});
                materialized[idx] = e;
            }
            return e;
        }

        private void ensureCap(int needed) {
            if (needed <= id.length) {
                return;
            }
            int newCap = id.length + Math.max(16, id.length >> 1);
            id = Arrays.copyOf(id, newCap);
            level = Arrays.copyOf(level, newCap);
            startNodeIdx = Arrays.copyOf(startNodeIdx, newCap);
            endNodeIdx = Arrays.copyOf(endNodeIdx, newCap);
            dirFlags = Arrays.copyOf(dirFlags, newCap);
            lengthMetres = Arrays.copyOf(lengthMetres, newCap);
            fastestCost = Arrays.copyOf(fastestCost, newCap);
            minRoadType = Arrays.copyOf(minRoadType, newCap);
            maxRoadType = Arrays.copyOf(maxRoadType, newCap);
            speedKph = Arrays.copyOf(speedKph, newCap);
            baseEdgeIdx = Arrays.copyOf(baseEdgeIdx, newCap);
            materialized = Arrays.copyOf(materialized, newCap);
        }
    }

    @SuppressWarnings("unchecked")
    private static HierarchyPlan planHierarchy(EdgeCache edgeCache, boolean[] isRestrictedViaNode) {
        int arterialEstimate = 0;
        for (int ei = 0; ei < edgeCache.segCount; ei++) {
            if ((edgeCache.attrB2[ei] & 0x0f) <= 3 && edgeCache.startNodeIdx[ei] != edgeCache.endNodeIdx[ei]) {
                arterialEstimate++;
            }
        }
        if (arterialEstimate == 0) {
            return HierarchyPlan.empty();
        }

        ActiveEdges active = new ActiveEdges(arterialEstimate);
        int nextEdgeId = 0;
        for (int ei = 0; ei < edgeCache.segCount; ei++) {
            int rt = edgeCache.attrB2[ei] & 0x0f;
            if (rt > 3) {
                continue; // Arterial hierarchy covers RoadType 3..0 (secondary..motorway)
            }
            int sIdx = edgeCache.startNodeIdx[ei];
            int eIdx = edgeCache.endNodeIdx[ei];
            if (sIdx == eIdx) {
                continue;
            }
            short spd = edgeCache.maxSpeedKph[ei];
            double kph = Math.max(10.0, spd);
            int rawLen = edgeCache.lengthMetres[ei];
            double fastest = Math.max(1.0, (rawLen / (kph * 1000.0 / 3600.0)) * 10.0);
            active.addBase(nextEdgeId++, sIdx, eIdx, edgeCache.dirFlags[ei],
                    Math.max(1, rawLen), fastest, rt, spd, ei);
        }

        int nodeCount = edgeCache.nodes.count;
        int[] denseToActive = new int[nodeCount];
        Arrays.fill(denseToActive, -1);

        List<ChEdge>[] levelShortcuts = new List[MAX_CH_LEVELS + 1];
        int currentLevel = 0;
        int[] contractedLevel = new int[nodeCount];
        short[] denseScCount = new short[nodeCount];
        ChEdge[] baseEdgeByIdx = new ChEdge[edgeCache.segCount];
        for (int i = 0; i < active.count; i++) {
            int bei = active.baseEdgeIdx[i];
            if (bei >= 0 && bei < baseEdgeByIdx.length) {
                baseEdgeByIdx[bei] = active.materialize(i);
            }
        }

        for (int round = 1; round <= MAX_CH_LEVELS; round++) {
            int nextLvl = currentLevel + 1;
            List<ChEdge> roundShortcuts = new ArrayList<>();
            int maxPasses = (active.count < 200) ? 1 : 25;
            for (int pass = 0; pass < maxPasses; pass++) {
            int m = active.count;
            int[] activeToDense = new int[Math.min(nodeCount, m * 2)];
            int activeNodeCount = 0;
            int[] outCounts = new int[activeToDense.length];
            int[] inCounts = new int[activeToDense.length];
            byte[] nodeMaxRt = new byte[activeToDense.length];
            int totalOutArcs = 0;
            int totalInArcs = 0;

            for (int ae = 0; ae < m; ae++) {
                int ds = active.startNodeIdx[ae];
                int de = active.endNodeIdx[ae];
                int as = denseToActive[ds];
                if (as < 0) {
                    as = activeNodeCount++;
                    if (as == activeToDense.length) {
                        int nc = activeToDense.length + Math.max(16, activeToDense.length >> 1);
                        activeToDense = Arrays.copyOf(activeToDense, nc);
                        outCounts = Arrays.copyOf(outCounts, nc);
                        inCounts = Arrays.copyOf(inCounts, nc);
                        nodeMaxRt = Arrays.copyOf(nodeMaxRt, nc);
                    }
                    denseToActive[ds] = as;
                    activeToDense[as] = ds;
                }
                int aEnd = denseToActive[de];
                if (aEnd < 0) {
                    aEnd = activeNodeCount++;
                    if (aEnd == activeToDense.length) {
                        int nc = activeToDense.length + Math.max(16, activeToDense.length >> 1);
                        activeToDense = Arrays.copyOf(activeToDense, nc);
                        outCounts = Arrays.copyOf(outCounts, nc);
                        inCounts = Arrays.copyOf(inCounts, nc);
                        nodeMaxRt = Arrays.copyOf(nodeMaxRt, nc);
                    }
                    denseToActive[de] = aEnd;
                    activeToDense[aEnd] = de;
                }
                byte rt = active.maxRoadType[ae];
                if (rt > nodeMaxRt[as]) nodeMaxRt[as] = rt;
                if (rt > nodeMaxRt[aEnd]) nodeMaxRt[aEnd] = rt;

                byte df = active.dirFlags[ae];
                if ((df & 1) != 0) {
                    outCounts[as]++;
                    inCounts[aEnd]++;
                    totalOutArcs++;
                    totalInArcs++;
                }
                if ((df & 2) != 0) {
                    outCounts[aEnd]++;
                    inCounts[as]++;
                    totalOutArcs++;
                    totalInArcs++;
                }
            }

            int[] outHead = new int[activeNodeCount + 1];
            int[] inHead = new int[activeNodeCount + 1];
            for (int a = 0; a < activeNodeCount; a++) {
                outHead[a + 1] = outHead[a] + outCounts[a];
                inHead[a + 1] = inHead[a] + inCounts[a];
            }
            int[] outArcs = new int[totalOutArcs];
            int[] inArcs = new int[totalInArcs];
            int[] outCur = Arrays.copyOf(outHead, activeNodeCount);
            int[] inCur = Arrays.copyOf(inHead, activeNodeCount);
            for (int ae = 0; ae < m; ae++) {
                int as = denseToActive[active.startNodeIdx[ae]];
                int aEnd = denseToActive[active.endNodeIdx[ae]];
                byte df = active.dirFlags[ae];
                if ((df & 1) != 0) {
                    int arc = (ae << 1) | 1;
                    outArcs[outCur[as]++] = arc;
                    inArcs[inCur[aEnd]++] = arc;
                }
                if ((df & 2) != 0) {
                    int arc = ae << 1;
                    outArcs[outCur[aEnd]++] = arc;
                    inArcs[inCur[as]++] = arc;
                }
            }

            int[] nodeNbrDeg = new int[activeNodeCount];
            int[] nbrStamp = new int[activeNodeCount];
            IntList deg2Candidates = new IntList(Math.max(16, activeNodeCount / 4));
            IntList deg3Candidates = new IntList(Math.max(16, activeNodeCount / 8));

            for (int a = 0; a < activeNodeCount; a++) {
                int stamp = a + 1;
                int deg = 0;
                for (int p = inHead[a]; p < inHead[a + 1]; p++) {
                    int u = arcFromActive(inArcs[p], active, denseToActive);
                    if (nbrStamp[u] != stamp) {
                        nbrStamp[u] = stamp;
                        deg++;
                    }
                }
                for (int p = outHead[a]; p < outHead[a + 1]; p++) {
                    int w = arcToActive(outArcs[p], active, denseToActive);
                    if (nbrStamp[w] != stamp) {
                        nbrStamp[w] = stamp;
                        deg++;
                    }
                }
                nodeNbrDeg[a] = deg;

                int dense = activeToDense[a];
                if (isRestrictedViaNode != null && isRestrictedViaNode[dense]) {
                    continue;
                }
                int inDeg = inHead[a + 1] - inHead[a];
                int outDeg = outHead[a + 1] - outHead[a];
                if (inDeg == 0 || outDeg == 0) {
                    continue;
                }
                int pairCount = countValidBypassPairs(a, inHead, inArcs, outHead, outArcs, active, denseToActive);
                if (pairCount == 0) {
                    continue;
                }
                if (deg == 2 && inDeg <= (nextLvl >= 3 ? 6 : 4) && outDeg <= (nextLvl >= 3 ? 6 : 4)) {
                    deg2Candidates.add(a);
                } else if (deg == 3 && pairCount <= (nextLvl >= 3 ? 9 : (inDeg + outDeg))) {
                    deg3Candidates.add(a);
                } else if (deg == 4 && nextLvl >= 2 && pairCount <= (nextLvl >= 3 ? 14 : (inDeg + outDeg))) {
                    deg3Candidates.add(a);
                } else if (deg == 5 && nextLvl >= 4 && pairCount <= 20) {
                    deg3Candidates.add(a);
                } else if (deg == 6 && nextLvl >= 5 && pairCount <= 30) {
                    deg3Candidates.add(a);
                } else if (deg == 7 && nextLvl >= 5 && pairCount <= 42) {
                    deg3Candidates.add(a);
                }
            }

            IntList pool = new IntList(deg2Candidates.size() + deg3Candidates.size());
            for (int i = 0; i < deg2Candidates.size(); i++) {
                pool.add(deg2Candidates.get(i));
            }
            for (int i = 0; i < deg3Candidates.size(); i++) {
                pool.add(deg3Candidates.get(i));
            }
            if (pool.isEmpty()) {
                for (int a = 0; a < activeNodeCount; a++) {
                    denseToActive[activeToDense[a]] = -1;
                }
                break;
            }

            int targetTier = 0;
            for (int i = 0; i < pool.size(); i++) {
                int a = pool.get(i);
                int rt = nodeMaxRt[a] & 0xff;
                if (rt > targetTier) {
                    targetTier = rt;
                }
            }
            boolean[] locked = new boolean[activeNodeCount];
            boolean[] contracted = new boolean[activeNodeCount];
            List<ChEdge> passShortcuts = new ArrayList<>();
            short[] nodeOutScCount = new short[activeNodeCount];
            short[] nodeInScCount = new short[activeNodeCount];

            for (int tier = targetTier; tier >= 0; tier--) {
                IntList tierPoolList = new IntList(pool.size());
                for (int i = 0; i < pool.size(); i++) {
                    int a = pool.get(i);
                    if ((nodeMaxRt[a] & 0xff) == tier) {
                        tierPoolList.add(a);
                    }
                }
                if (tierPoolList.isEmpty()) continue;
                int[] tierPool = tierPoolList.toArray();
                sortTierPool(tierPool, nodeNbrDeg, activeToDense, edgeCache.nodes.nodeIds);

                boolean allowChain = (round == 1 && tierPool.length >= 4) || (round >= 2 && tierPool.length >= 3);
                int[] twoNbrs = new int[2];
                int[] nbNbrs = new int[2];
                int contractedCount = 0;
                for (int v : tierPool) {
                if (locked[v] || hasLockedNeighbor(v, inHead, inArcs, outHead, outArcs, active, denseToActive, locked)) {
                    continue;
                }

                if (allowChain && nodeNbrDeg[v] == 2) {
                    int inDeg = inHead[v + 1] - inHead[v];
                    int outDeg = outHead[v + 1] - outHead[v];
                    if (inDeg <= 2 && outDeg <= 2) {
                        int nCnt = collectTwoNeighbors(v, inHead, inArcs, outHead, outArcs, active, denseToActive, twoNbrs);
                        int v2 = -1;
                        for (int ni = 0; ni < nCnt; ni++) {
                            int nb = twoNbrs[ni];
                            if (tierPool.length - contractedCount >= 4
                                    && nodeNbrDeg[nb] == 2
                                    && (isRestrictedViaNode == null || !isRestrictedViaNode[activeToDense[nb]])
                                    && !locked[nb]
                                    && (nodeMaxRt[nb] & 0xff) == targetTier
                                    && isChainMergeMonotonic(v, nb, inHead, inArcs, outHead, outArcs, active, denseToActive)) {
                                int nbCnt = collectTwoNeighbors(nb, inHead, inArcs, outHead, outArcs, active, denseToActive, nbNbrs);
                                boolean ok = true;
                                for (int k = 0; k < nbCnt; k++) {
                                    if (nbNbrs[k] != v && locked[nbNbrs[k]]) {
                                        ok = false;
                                        break;
                                    }
                                }
                                if (ok) {
                                    v2 = nb;
                                    break;
                                }
                            }
                        }
                        if (v2 >= 0) {
                            List<ChEdge> made = buildChainShortcuts(
                                    v, v2, nextLvl, nextEdgeId,
                                    inHead, inArcs, outHead, outArcs, active, denseToActive, activeToDense,
                                    nodeOutScCount, nodeInScCount);
                            if (!made.isEmpty()) {
                                nextEdgeId += made.size();
                                passShortcuts.addAll(made);
                                contracted[v] = true;
                                contracted[v2] = true;
                                contractedLevel[activeToDense[v]] = nextLvl;
                                contractedLevel[activeToDense[v2]] = nextLvl;
                                contractedCount += 2;
                                locked[v] = true;
                                locked[v2] = true;
                                lockNeighbors(v, inHead, inArcs, outHead, outArcs, active, denseToActive, locked);
                                lockNeighbors(v2, inHead, inArcs, outHead, outArcs, active, denseToActive, locked);
                                continue;
                            }
                        }
                    }
                }

                // Standard 1-vertex contraction at v (produces 2-hop shortcuts)
                List<ChEdge> made = new ArrayList<>();
                boolean ok = true;
                for (int ip = inHead[v]; ip < inHead[v + 1]; ip++) {
                    int inArc = inArcs[ip];
                    int inAe = inArc >>> 1;
                    boolean inFwd = (inArc & 1) != 0;
                    int fromA = denseToActive[inFwd ? active.startNodeIdx[inAe] : active.endNodeIdx[inAe]];
                    for (int op = outHead[v]; op < outHead[v + 1]; op++) {
                        int outArc = outArcs[op];
                        int outAe = outArc >>> 1;
                        boolean outFwd = (outArc & 1) != 0;
                        int toA = denseToActive[outFwd ? active.endNodeIdx[outAe] : active.startNodeIdx[outAe]];
                        if (fromA == toA || active.id[inAe] == active.id[outAe]) {
                            continue;
                        }
                        if (nodeOutScCount[fromA] >= 60 || nodeInScCount[toA] >= 60
                                || denseScCount[activeToDense[fromA]] >= 80
                                || denseScCount[activeToDense[toA]] >= 80) {
                            ok = false;
                            break;
                        }
                        ChEdge e1 = active.materialize(inAe);
                        ChEdge e2 = active.materialize(outAe);
                        int fwdMask = (inFwd ? 1 : 0) | (outFwd ? 2 : 0);
                        ChEdge sc = createShortcutEdge(
                                nextEdgeId + made.size(), nextLvl,
                                new ChEdge[]{e1, e2}, fwdMask,
                                activeToDense[fromA], activeToDense[toA]);
                        if (sc == null) {
                            ok = false;
                            break;
                        }
                        made.add(sc);
                    }
                    if (!ok) break;
                }
                if (ok && !made.isEmpty()) {
                    for (ChEdge sc : made) {
                        nodeOutScCount[denseToActive[sc.startNodeIdx]]++;
                        nodeInScCount[denseToActive[sc.endNodeIdx]]++;
                        denseScCount[sc.startNodeIdx]++;
                        denseScCount[sc.endNodeIdx]++;
                    }
                    nextEdgeId += made.size();
                    passShortcuts.addAll(made);
                    contracted[v] = true;
                    contractedLevel[activeToDense[v]] = nextLvl;
                    contractedCount++;
                    locked[v] = true;
                    lockNeighbors(v, inHead, inArcs, outHead, outArcs, active, denseToActive, locked);
                }
            }
            }

            if (passShortcuts.isEmpty()) {
                for (int a = 0; a < activeNodeCount; a++) {
                    denseToActive[activeToDense[a]] = -1;
                }
                break;
            }
            roundShortcuts.addAll(passShortcuts);

            ActiveEdges nextActive = new ActiveEdges(m + passShortcuts.size());
            for (int ae = 0; ae < m; ae++) {
                int as = denseToActive[active.startNodeIdx[ae]];
                int aEnd = denseToActive[active.endNodeIdx[ae]];
                if (!contracted[as] && !contracted[aEnd]) {
                    nextActive.addFromExisting(active, ae);
                }
            }
            for (ChEdge sc : passShortcuts) {
                nextActive.addShortcut(sc);
            }
            for (int a = 0; a < activeNodeCount; a++) {
                denseToActive[activeToDense[a]] = -1;
            }
            active = nextActive;
            } // end pass loop

            if (roundShortcuts.isEmpty()) {
                break;
            }
            currentLevel = nextLvl;
            levelShortcuts[currentLevel] = roundShortcuts;
        }

        if (currentLevel == 0) {
            return HierarchyPlan.empty();
        }

        List<NonbaseNodePlan>[] nodePlans = new List[currentLevel + 1];
        IntIntOpenMap[] nodePlanLookup = new IntIntOpenMap[currentLevel + 1];
        for (int f = 1; f <= currentLevel; f++) {
            int est = levelShortcuts[f] != null ? levelShortcuts[f].size() * 2 : 16;
            nodePlans[f] = new ArrayList<>(est);
            nodePlanLookup[f] = new IntIntOpenMap(est);
        }
        HierarchyPlan plan = new HierarchyPlan(currentLevel, levelShortcuts, nodePlans, nodePlanLookup);

        // Assign each promoted node to a single non-base family (its contraction level,
        // or top level for surviving shortcut endpoints) matching stock A12's invariant:
        // owned edges go src_fam <= dst_fam, incRefs go src_fam >= dst_fam.
        int[] nodeFamily = new int[nodeCount];
        for (int v = 0; v < nodeCount; v++) {
            if (contractedLevel[v] > 0) {
                nodeFamily[v] = contractedLevel[v];
            }
        }
        for (int f = 1; f <= currentLevel; f++) {
            List<ChEdge> fShortcuts = levelShortcuts[f];
            if (fShortcuts == null) continue;
            for (ChEdge sc : fShortcuts) {
                if (nodeFamily[sc.startNodeIdx] == 0) {
                    nodeFamily[sc.startNodeIdx] = currentLevel;
                }
                if (nodeFamily[sc.endNodeIdx] == 0) {
                    nodeFamily[sc.endNodeIdx] = currentLevel;
                }
            }
        }
        // Keep uncontracted motorway/trunk/primary/secondary intersections in the top tier so
        // deg>=4 junctions without adjacent shortcuts do not drop to family 0 and fragment data.binaryK.
        for (int ei = 0; ei < edgeCache.segCount; ei++) {
            int rt = edgeCache.attrB2[ei] & 0x0f;
            if (rt <= 3) {
                int u = edgeCache.startNodeIdx[ei];
                int v = edgeCache.endNodeIdx[ei];
                if (nodeFamily[u] == 0) nodeFamily[u] = currentLevel;
                if (nodeFamily[v] == 0) nodeFamily[v] = currentLevel;
            }
        }
        for (int v = 0; v < nodeCount; v++) {
            if (nodeFamily[v] > 0) {
                plan.getOrCreatePlan(nodeFamily[v], v);
            }
        }
        for (int f = 1; f <= currentLevel; f++) {
            List<ChEdge> fShortcuts = levelShortcuts[f];
            if (fShortcuts == null) continue;
            for (ChEdge sc : fShortcuts) {
                wireHierarchyEdge(sc, nodeFamily, plan, 1);
            }
        }

        // Wire level-0 edges touching promoted nodes using the same src_fam <= dst_fam invariant.
        for (int ei = 0; ei < edgeCache.segCount; ei++) {
            int u = edgeCache.startNodeIdx[ei];
            int v = edgeCache.endNodeIdx[ei];
            if (u == v) continue;
            if (nodeFamily[u] == 0 && nodeFamily[v] == 0) continue;
            ChEdge baseEdge = getOrCreateBaseChEdge(ei, baseEdgeByIdx, edgeCache);
            wireHierarchyEdge(baseEdge, nodeFamily, plan, edgeCache.dirFlags[ei] & 3);
        }

        for (int f = 1; f <= currentLevel; f++) {
            for (int pi = 0; pi < nodePlans[f].size(); pi++) {
                nodePlans[f].get(pi).assignOrdinals();
            }
        }

        return plan;
    }

    private static int arcFromActive(int arc, ActiveEdges active, int[] denseToActive) {
        int ae = arc >>> 1;
        boolean fwd = (arc & 1) != 0;
        return denseToActive[fwd ? active.startNodeIdx[ae] : active.endNodeIdx[ae]];
    }

    private static int arcToActive(int arc, ActiveEdges active, int[] denseToActive) {
        int ae = arc >>> 1;
        boolean fwd = (arc & 1) != 0;
        return denseToActive[fwd ? active.endNodeIdx[ae] : active.startNodeIdx[ae]];
    }

    private static boolean hasLockedNeighbor(
            int v,
            int[] inHead, int[] inArcs,
            int[] outHead, int[] outArcs,
            ActiveEdges active, int[] denseToActive,
            boolean[] locked) {
        for (int p = inHead[v]; p < inHead[v + 1]; p++) {
            if (locked[arcFromActive(inArcs[p], active, denseToActive)]) return true;
        }
        for (int p = outHead[v]; p < outHead[v + 1]; p++) {
            if (locked[arcToActive(outArcs[p], active, denseToActive)]) return true;
        }
        return false;
    }

    private static void lockNeighbors(
            int v,
            int[] inHead, int[] inArcs,
            int[] outHead, int[] outArcs,
            ActiveEdges active, int[] denseToActive,
            boolean[] locked) {
        for (int p = inHead[v]; p < inHead[v + 1]; p++) {
            locked[arcFromActive(inArcs[p], active, denseToActive)] = true;
        }
        for (int p = outHead[v]; p < outHead[v + 1]; p++) {
            locked[arcToActive(outArcs[p], active, denseToActive)] = true;
        }
    }

    private static int collectTwoNeighbors(
            int v,
            int[] inHead, int[] inArcs,
            int[] outHead, int[] outArcs,
            ActiveEdges active, int[] denseToActive,
            int[] out) {
        int cnt = 0;
        for (int p = inHead[v]; p < inHead[v + 1]; p++) {
            int nb = arcFromActive(inArcs[p], active, denseToActive);
            if (cnt == 0 || (cnt == 1 && out[0] != nb)) {
                out[cnt++] = nb;
                if (cnt == 2) return 2;
            }
        }
        for (int p = outHead[v]; p < outHead[v + 1]; p++) {
            int nb = arcToActive(outArcs[p], active, denseToActive);
            if (cnt == 0 || (cnt == 1 && out[0] != nb)) {
                out[cnt++] = nb;
                if (cnt == 2) return 2;
            }
        }
        return cnt;
    }

    private static void sortTierPool(int[] arr, int[] deg, int[] activeToDense, long[] osmNodeIds) {
        if (arr.length <= 1) return;
        int[] tmp = new int[arr.length];
        sortTierPoolRange(arr, tmp, 0, arr.length, deg, activeToDense, osmNodeIds);
    }

    private static void sortTierPoolRange(
            int[] arr, int[] tmp, int lo, int hi,
            int[] deg, int[] activeToDense, long[] osmNodeIds) {
        if (hi - lo <= 1) return;
        int mid = (lo + hi) >>> 1;
        sortTierPoolRange(arr, tmp, lo, mid, deg, activeToDense, osmNodeIds);
        sortTierPoolRange(arr, tmp, mid, hi, deg, activeToDense, osmNodeIds);
        int i = lo, j = mid, k = lo;
        while (i < mid && j < hi) {
            int a = arr[i];
            int b = arr[j];
            int cmp = Integer.compare(deg[a], deg[b]);
            if (cmp == 0) {
                cmp = Long.compare(osmNodeIds[activeToDense[a]], osmNodeIds[activeToDense[b]]);
            }
            if (cmp <= 0) tmp[k++] = arr[i++];
            else tmp[k++] = arr[j++];
        }
        while (i < mid) tmp[k++] = arr[i++];
        while (j < hi) tmp[k++] = arr[j++];
        System.arraycopy(tmp, lo, arr, lo, hi - lo);
    }

    private static void wireHierarchyEdge(ChEdge e, int[] nodeFamily, HierarchyPlan plan, int baseDirFlags) {
        int u = e.startNodeIdx;
        int v = e.endNodeIdx;
        int fu = nodeFamily[u];
        int fv = nodeFamily[v];
        if (e.level > 0) {
            if (fu <= fv) {
                if (fu > 0) {
                    ensureOwnedCopy(plan.getPlan(fu, u), e, true, true, fv);
                }
                if (fv > 0) {
                    ensureIncidentRef(plan.getPlan(fv, v), e, fu, u, false);
                }
            } else {
                if (fv > 0) {
                    ensureOwnedCopy(plan.getPlan(fv, v), e, false, false, fu);
                }
                if (fu > 0) {
                    ensureIncidentRef(plan.getPlan(fu, u), e, fv, v, true);
                }
            }
            return;
        }

        // Base edge (level 0): u = startNodeIdx owns the edge in data.binary0,
        // and baseDirFlags bit 0 = u->v (forward), bit 1 = v->u (reverse).
        boolean hasFwd = (baseDirFlags & 1) != 0;
        boolean hasRev = (baseDirFlags & 2) != 0;
        if (fv == 0) {
            if (fu > 0) {
                if (hasFwd) {
                    ensureOwnedCopy(plan.getPlan(fu, u), e, true, true, 0);
                }
                if (hasRev) {
                    ensureOwnedCopy(plan.getPlan(fu, u), e, true, false, 0);
                }
            }
        } else if (fu == 0) {
            if (hasFwd) {
                ensureIncidentRef(plan.getPlan(fv, v), e, 0, u, false);
            }
            if (hasRev) {
                ensureIncidentRef(plan.getPlan(fv, v), e, 0, u, true);
            }
        } else if (fu <= fv) {
            if (hasFwd) {
                ensureOwnedCopy(plan.getPlan(fu, u), e, true, true, fv);
                ensureIncidentRef(plan.getPlan(fv, v), e, fu, u, false);
            }
            if (hasRev) {
                ensureOwnedCopy(plan.getPlan(fu, u), e, true, false, fv);
                ensureIncidentRef(plan.getPlan(fv, v), e, fu, u, true);
            }
        } else {
            if (hasFwd) {
                ensureOwnedCopy(plan.getPlan(fv, v), e, false, false, fu);
                ensureIncidentRef(plan.getPlan(fu, u), e, fv, v, true);
            }
            if (hasRev) {
                ensureOwnedCopy(plan.getPlan(fv, v), e, false, true, fu);
                ensureIncidentRef(plan.getPlan(fu, u), e, fv, v, false);
            }
        }
    }

    private static ChEdge getOrCreateBaseChEdge(int ei, ChEdge[] baseEdgeByIdx, EdgeCache edgeCache) {
        ChEdge e = baseEdgeByIdx[ei];
        if (e != null) {
            return e;
        }
        int rt = edgeCache.attrB2[ei] & 0x0f;
        short spd = edgeCache.maxSpeedKph[ei];
        double kph = Math.max(10.0, spd);
        int rawLen = Math.max(1, edgeCache.lengthMetres[ei]);
        double fastest = Math.max(1.0, (rawLen / (kph * 1000.0 / 3600.0)) * 10.0);
        e = new ChEdge(
                -(ei + 1), 0, edgeCache.startNodeIdx[ei], edgeCache.endNodeIdx[ei],
                rawLen, fastest, rt, rt, Math.max(10, spd),
                ei, new ChEdge[0], 0, new int[]{ei});
        baseEdgeByIdx[ei] = e;
        return e;
    }

    private static void ensureOwnedCopy(
            NonbaseNodePlan plan,
            ChEdge edge,
            boolean traverseForward,
            boolean isOutgoing,
            int targetFamily) {
        for (NonbaseOwnedEntry oe : plan.owned) {
            if (oe.edge.id == edge.id && oe.traverseForward == traverseForward
                    && oe.isOutgoing == isOutgoing && oe.targetFamily == targetFamily) {
                return;
            }
        }
        int lvl = edge.level;
        int upper = Math.max(lvl, Math.min(plan.family, targetFamily));
        plan.owned.add(new NonbaseOwnedEntry(edge, traverseForward, isOutgoing, targetFamily, lvl, upper));
    }

    private static void ensureIncidentRef(
            NonbaseNodePlan plan,
            ChEdge edge,
            int ownerFamily,
            int ownerNodeIdx,
            boolean outgoing) {
        List<NonbaseIncEntry> list = outgoing ? plan.outgoing : plan.incoming;
        for (NonbaseIncEntry ie : list) {
            if (ie.edge.id == edge.id && ie.ownerFamily == ownerFamily) {
                return;
            }
        }
        int lower = (ownerFamily == 0) ? 0 : edge.level;
        int upper = (ownerFamily == 0) ? 0 : Math.max(lower, Math.min(plan.family, ownerFamily));
        list.add(new NonbaseIncEntry(edge, ownerFamily, ownerNodeIdx, lower, upper, outgoing));
    }

    private static int countValidBypassPairs(
            int v,
            int[] inHead, int[] inArcs,
            int[] outHead, int[] outArcs,
            ActiveEdges active, int[] denseToActive) {
        int c = 0;
        for (int ip = inHead[v]; ip < inHead[v + 1]; ip++) {
            int inArc = inArcs[ip];
            int inAe = inArc >>> 1;
            int fromA = arcFromActive(inArc, active, denseToActive);
            for (int op = outHead[v]; op < outHead[v + 1]; op++) {
                int outArc = outArcs[op];
                int outAe = outArc >>> 1;
                int toA = arcToActive(outArc, active, denseToActive);
                if (fromA != toA && active.id[inAe] != active.id[outAe]) {
                    c++;
                }
            }
        }
        return c;
    }

    private static boolean isChainMergeMonotonic(
            int v1, int v2,
            int[] inHead, int[] inArcs,
            int[] outHead, int[] outArcs,
            ActiveEdges active, int[] denseToActive) {
        int edgeBetweenLevel = -1;
        for (int p = outHead[v1]; p < outHead[v1 + 1]; p++) {
            int arc = outArcs[p];
            if (arcToActive(arc, active, denseToActive) == v2) {
                edgeBetweenLevel = Math.max(edgeBetweenLevel, active.level[arc >>> 1]);
            }
        }
        for (int p = inHead[v1]; p < inHead[v1 + 1]; p++) {
            int arc = inArcs[p];
            if (arcFromActive(arc, active, denseToActive) == v2) {
                edgeBetweenLevel = Math.max(edgeBetweenLevel, active.level[arc >>> 1]);
            }
        }
        if (edgeBetweenLevel < 0) return false;
        for (int p = outHead[v2]; p < outHead[v2 + 1]; p++) {
            int arc = outArcs[p];
            if (arcToActive(arc, active, denseToActive) != v1 && active.level[arc >>> 1] > edgeBetweenLevel) {
                return false;
            }
        }
        for (int p = inHead[v2]; p < inHead[v2 + 1]; p++) {
            int arc = inArcs[p];
            if (arcFromActive(arc, active, denseToActive) != v1 && active.level[arc >>> 1] > edgeBetweenLevel) {
                return false;
            }
        }
        return true;
    }

    private static List<ChEdge> buildChainShortcuts(
            int v1, int v2, int level, int nextEdgeId,
            int[] inHead, int[] inArcs,
            int[] outHead, int[] outArcs,
            ActiveEdges active, int[] denseToActive, int[] activeToDense,
            short[] nodeOutCount, short[] nodeInCount) {
        List<ChEdge> out = new ArrayList<>();
        for (int p1 = inHead[v1]; p1 < inHead[v1 + 1]; p1++) {
            int in1 = inArcs[p1];
            int in1Ae = in1 >>> 1;
            int from1 = arcFromActive(in1, active, denseToActive);
            if (from1 == v2) continue;
            for (int pm = outHead[v1]; pm < outHead[v1 + 1]; pm++) {
                int mid12 = outArcs[pm];
                int mid12Ae = mid12 >>> 1;
                if (arcToActive(mid12, active, denseToActive) != v2 || active.id[mid12Ae] == active.id[in1Ae]) continue;
                for (int p2 = outHead[v2]; p2 < outHead[v2 + 1]; p2++) {
                    int out2 = outArcs[p2];
                    int out2Ae = out2 >>> 1;
                    int to2 = arcToActive(out2, active, denseToActive);
                    if (to2 == v1 || to2 == from1 || active.id[out2Ae] == active.id[mid12Ae]) continue;
                    if (active.level[mid12Ae] < active.level[out2Ae]) continue;
                    if (nodeOutCount[from1] >= 60 || nodeInCount[to2] >= 60) {
                        return List.of();
                    }
                    int fwdMask = ((in1 & 1) != 0 ? 1 : 0) | ((mid12 & 1) != 0 ? 2 : 0) | ((out2 & 1) != 0 ? 4 : 0);
                    ChEdge sc = createShortcutEdge(
                            nextEdgeId + out.size(), level,
                            new ChEdge[]{active.materialize(in1Ae), active.materialize(mid12Ae), active.materialize(out2Ae)},
                            fwdMask, activeToDense[from1], activeToDense[to2]);
                    if (sc != null) out.add(sc);
                }
            }
        }
        for (int p2 = inHead[v2]; p2 < inHead[v2 + 1]; p2++) {
            int in2 = inArcs[p2];
            int in2Ae = in2 >>> 1;
            int from2 = arcFromActive(in2, active, denseToActive);
            if (from2 == v1) continue;
            for (int pm = outHead[v2]; pm < outHead[v2 + 1]; pm++) {
                int mid21 = outArcs[pm];
                int mid21Ae = mid21 >>> 1;
                if (arcToActive(mid21, active, denseToActive) != v1 || active.id[mid21Ae] == active.id[in2Ae]) continue;
                for (int p1 = outHead[v1]; p1 < outHead[v1 + 1]; p1++) {
                    int out1 = outArcs[p1];
                    int out1Ae = out1 >>> 1;
                    int to1 = arcToActive(out1, active, denseToActive);
                    if (to1 == v2 || to1 == from2 || active.id[out1Ae] == active.id[mid21Ae]) continue;
                    if (active.level[mid21Ae] < active.level[out1Ae]) continue;
                    if (nodeOutCount[from2] >= 60 || nodeInCount[to1] >= 60) {
                        return List.of();
                    }
                    int fwdMask = ((in2 & 1) != 0 ? 1 : 0) | ((mid21 & 1) != 0 ? 2 : 0) | ((out1 & 1) != 0 ? 4 : 0);
                    ChEdge sc = createShortcutEdge(
                            nextEdgeId + out.size(), level,
                            new ChEdge[]{active.materialize(in2Ae), active.materialize(mid21Ae), active.materialize(out1Ae)},
                            fwdMask, activeToDense[from2], activeToDense[to1]);
                    if (sc != null) out.add(sc);
                }
            }
        }
        for (ChEdge sc : out) {
            nodeOutCount[denseToActive[sc.startNodeIdx]]++;
            nodeInCount[denseToActive[sc.endNodeIdx]]++;
        }
        return out;
    }

    private static ChEdge createShortcutEdge(
            int edgeId,
            int level,
            ChEdge[] stepEdges,
            int stepForwardMask,
            int startNodeIdx,
            int endNodeIdx) {
        if (stepEdges.length < 2 || stepEdges.length > MAX_SHORTCUT_HOPS) {
            return null;
        }
        long totalLen = 0;
        double totalCost = 0.0;
        int minRt = 7;
        int maxRt = 0;
        int minSpeed = 255;
        int totalBaseEdges = 0;
        for (int k = 0; k < stepEdges.length; k++) {
            ChEdge se = stepEdges[k];
            totalLen += se.lengthMetres;
            totalCost += se.fastestCost;
            minRt = Math.min(minRt, se.minRoadType);
            maxRt = Math.max(maxRt, se.maxRoadType);
            minSpeed = Math.min(minSpeed, se.speedKph);
            totalBaseEdges += se.baseEdgeOrder.length;
        }
        if (totalLen > Integer.MAX_VALUE / 2) {
            return null;
        }
        int[] baseOrder = new int[totalBaseEdges];
        int pos = 0;
        for (int k = 0; k < stepEdges.length; k++) {
            int[] src = stepEdges[k].baseEdgeOrder;
            if ((stepForwardMask & (1 << k)) != 0) {
                System.arraycopy(src, 0, baseOrder, pos, src.length);
                pos += src.length;
            } else {
                for (int i = src.length - 1; i >= 0; i--) {
                    baseOrder[pos++] = src[i];
                }
            }
        }
        return new ChEdge(
                edgeId, level, startNodeIdx, endNodeIdx,
                (int) Math.max(1L, totalLen), Math.max(1.0, totalCost),
                minRt, maxRt, Math.max(10, minSpeed),
                -1, stepEdges, stepForwardMask, baseOrder);
    }

    private record NonbasePartition(
            List<CellBucket>[] familyCells,
            int[] perFamilyCounts,
            NonbaseNodePlan[] lowestPromotedPlan) {}

    private static NonbasePartition partitionNonbaseCells(
            HierarchyPlan plan,
            int baseCellOffset,
            EdgeCache edgeCache) {
        PrimitiveNodeTable nodes = edgeCache.nodes;
        NonbaseNodePlan[] lowestPromotedPlan = new NonbaseNodePlan[nodes.count];
        if (plan.maxFamily <= 0) {
            @SuppressWarnings("unchecked")
            List<CellBucket>[] emptyCells = new List[0];
            return new NonbasePartition(emptyCells, new int[0], lowestPromotedPlan);
        }

        @SuppressWarnings("unchecked")
        List<CellBucket>[] familyCells = new List[plan.maxFamily + 1];
        int runningRecOffset = baseCellOffset;
        int[] perFamilyCounts = new int[plan.maxFamily];

        for (int f = 1; f <= plan.maxFamily; f++) {
            List<NonbaseNodePlan> fPlans = plan.nodePlans[f];
            int[] fNodeIndices = new int[fPlans.size()];
            int[] fEdgeCounts = new int[fPlans.size()];
            for (int i = 0; i < fPlans.size(); i++) {
                NonbaseNodePlan np = fPlans.get(i);
                fNodeIndices[i] = np.nodeIdx;
                fEdgeCounts[i] = np.owned.size();
            }

            List<CellBucket> cells = buildBalancedCells(fNodeIndices, fEdgeCounts, edgeCache, false);
            cells.sort(CELL_CODE_ORDER);

            boolean[] isNextLevel = new boolean[nodes.count];
            if (f < plan.maxFamily) {
                for (NonbaseNodePlan np : plan.nodePlans[f + 1]) {
                    isNextLevel[np.nodeIdx] = true;
                }
            } else {
                for (NonbaseNodePlan np : fPlans) {
                    isNextLevel[np.nodeIdx] = true;
                }
            }
            for (int ci = 0; ci < cells.size(); ci++) {
                CellBucket cell = cells.get(ci);
                cell.recordIdx = runningRecOffset + ci;
                sortCellNodeIndices(cell.nodeIndices, isNextLevel, nodes.nodeIds);
                for (int ni = 0; ni < cell.nodeIndices.length; ni++) {
                    NonbaseNodePlan np = plan.getPlan(f, cell.nodeIndices[ni]);
                    np.recordIdx = cell.recordIdx;
                    np.localOrd = ni;
                    if (lowestPromotedPlan[np.nodeIdx] == null) {
                        lowestPromotedPlan[np.nodeIdx] = np;
                    }
                }
            }
            runningRecOffset += cells.size();
            perFamilyCounts[f - 1] = cells.size();
            familyCells[f] = cells;
        }
        return new NonbasePartition(familyCells, perFamilyCounts, lowestPromotedPlan);
    }

    private record NonbaseEmissionResult(
            int[] perFamilyCellCounts,
            byte[] shortcutsIndexBytes,
            byte[] ecoWeightsBytes,
            byte[] accWeightsBytes) {}

    private static NonbaseEmissionResult emitNonbaseLevels(
            HierarchyPlan plan,
            NonbasePartition nbPart,
            List<OsmInputReader.OsmRoadSegment> segments,
            EdgeCache edgeCache,
            int[] baseNodeRecIdx,
            int[] baseNodeLocalOrd,
            int[] baseEdgeOwnedOrd,
            int[] baseEdgeAttrPrefix,
            LongIntOpenMap crossCellAttrPrefix,
            Map<Integer, List<TurnRestrictionCompiler.TailEntry>> compiledTurns,
            CanonicalHuffmanTable table3,
            CanonicalHuffmanTable table4,
            SinkFactory sinkFactory,
            ByteSink secondIdxOut,
            ByteSink shortcutsOut,
            ByteSink cachedShapeOut,
            CellEncodeScratch scratch) throws IOException {
        if (plan.maxFamily <= 0) {
            return new NonbaseEmissionResult(
                    new int[0],
                    ShortcutsAndShardBuilder.encodeShortcutsIndex(List.of()),
                    new byte[0],
                    new byte[0]);
        }

        List<CellBucket>[] familyCells = nbPart.familyCells;
        int[] perFamilyCounts = nbPart.perFamilyCounts;
        PrimitiveNodeTable nodes = edgeCache.nodes;

        List<ShortcutsAndShardBuilder.WeightInputs> allWeights = new ArrayList<>();
        // depth15 -> baseRecIdx -> list of directedKey
        Map<Long, Map<Integer, List<Integer>>> depth15IndexMap = new TreeMap<>();

        for (int f = 1; f <= plan.maxFamily; f++) {
            ByteSink dataFOut = sinkFactory.open("data.binary" + f);
            List<CellBucket> cells = familyCells[f];
            int nextFamRef = (f < plan.maxFamily) ? (f + 1) : f;

            for (CellBucket cell : cells) {
                long shardShortcutBase = shortcutsOut.position();
                long weightStart = allWeights.size();
                List<long[]> cellStreams = new ArrayList<>();
                List<Long> relOffsets = new ArrayList<>();
                IntIntOpenMap ownedStreamIndex = new IntIntOpenMap(32);

                for (int nodeIdx : cell.nodeIndices) {
                    NonbaseNodePlan np = plan.getPlan(f, nodeIdx);
                    for (int oi = 0; oi < np.owned.size(); oi++) {
                        NonbaseOwnedEntry oe = np.owned.get(oi);
                        if (oe.edge.level == 0) {
                            continue;
                        }
                        byte[] steps = resolveShortcutSteps(
                                oe.edge, oe.traverseForward, f, np, plan, edgeCache, baseEdgeOwnedOrd);
                        long[] stepLongs = new long[steps.length];
                        for (int k = 0; k < steps.length; k++) {
                            stepLongs[k] = steps[k] & 0xffL;
                        }
                        int key = (np.localOrd << 16) | oi;
                        ownedStreamIndex.put(key, cellStreams.size());
                        cellStreams.add(stepLongs);
                    }
                }
                if (!cellStreams.isEmpty()) {
                    byte[] streamBlock = ShortcutsAndShardBuilder.encodeShortcutsStreamFile(cellStreams, relOffsets);
                    shortcutsOut.writeBytes(streamBlock);
                }

                int cutoffFlag = 0;
                for (int nodeIdx : cell.nodeIndices) {
                    if (plan.isNodeInFamily(nextFamRef, nodeIdx) && cutoffFlag < 255) {
                        cutoffFlag++;
                    } else {
                        break;
                    }
                }
                if (cutoffFlag == 0 && cell.nodeIndices.length > 0) {
                    cutoffFlag = 1;
                }

                List<ShortcutsAndShardBuilder.ShardNodeSpec> shardNodes = new ArrayList<>(cell.nodeIndices.length);
                for (int localOrd = 0; localOrd < cell.nodeIndices.length; localOrd++) {
                    int nodeIdx = cell.nodeIndices[localOrd];
                    NonbaseNodePlan np = plan.getPlan(f, nodeIdx);
                    List<byte[]> bodies = new ArrayList<>(np.owned.size());
                    List<Integer> flags = new ArrayList<>(np.owned.size());

                    long maxBaseOutM = 0L;
                    long maxBaseInM = 0L;
                    long[] maxOutByLevel = new long[f + 1];
                    long[] maxInByLevel = new long[f + 1];

                    for (int oi = 0; oi < np.owned.size(); oi++) {
                        NonbaseOwnedEntry oe = np.owned.get(oi);
                        ChEdge e = oe.edge;
                        int targetNodeIdx = oe.traverseForward ? e.endNodeIdx : e.startNodeIdx;
                        int targetRec;
                        int targetOrd;
                        if (oe.targetFamily == 0) {
                            targetRec = baseNodeRecIdx[targetNodeIdx];
                            targetOrd = baseNodeLocalOrd[targetNodeIdx];
                        } else {
                            NonbaseNodePlan targetPlan = plan.getPlan(oe.targetFamily, targetNodeIdx);
                            targetRec = targetPlan.recordIdx;
                            targetOrd = targetPlan.localOrd;
                        }
                        Integer delta = (targetRec == cell.recordIdx) ? null : (targetRec - cell.recordIdx);

                        int ownerB;
                        int oppB;
                        List<OsmInputReader.FixedPoint> longPolyline = null;
                        Long lenExtOff = null;
                        if (e.lengthMetres > 9999) {
                            longPolyline = assemblePolyline(e, oe.traverseForward, edgeCache, segments);
                            ownerB = bearing7(longPolyline.get(0), longPolyline.get(1));
                            oppB = bearing7(longPolyline.get(longPolyline.size() - 1),
                                    longPolyline.get(longPolyline.size() - 2));
                            lenExtOff = cachedShapeOut.position();
                            cachedShapeOut.writeBytes(encodeCachedShapeForSegment(longPolyline, e.lengthMetres));
                        } else {
                            int packedBearings = computeEndpointBearings(e, oe.traverseForward, edgeCache, segments);
                            ownerB = packedBearings >>> 8;
                            oppB = packedBearings & 0xff;
                        }

                        if (e.level == 0) {
                            int bei = e.baseEdgeIdx;
                            int dirFlags = edgeCache.dirFlags[bei] & 0xff;
                            if (!oe.traverseForward) {
                                dirFlags = ((dirFlags & 1) << 1) | ((dirFlags & 2) >>> 1);
                            }
                            int ownerBaseRec = baseNodeRecIdx[nodeIdx];
                            int attrPrefix = (baseNodeRecIdx[edgeCache.startNodeIdx[bei]] == ownerBaseRec)
                                    ? baseEdgeAttrPrefix[bei]
                                    : crossCellAttrPrefix.get((((long) ownerBaseRec) << 32) | (bei & 0xffffffffL));
                            if (attrPrefix <= 0) {
                                throw new IllegalStateException("Missing nonbase attribute prefix for baseEdge=" + bei);
                            }
                            List<TurnRestrictionCompiler.TailEntry> tails = compiledTurns.getOrDefault(bei, List.of());
                            byte[] tuple4 = edgeCache.toTuple4Bytes(bei, !tails.isEmpty(), dirFlags);
                            byte[] body = RoadBodyCodec.encodeUncompressedBody(
                                    ownerB, oppB, targetOrd, delta, tuple4,
                                    (int) table3.sentinelIndex(), table3,
                                    e.lengthMetres, attrPrefix, f, lenExtOff, tails);
                            bodies.add(body);
                            flags.add(oe.contextFlag);
                            if (oe.isOutgoing) {
                                maxBaseOutM = Math.max(maxBaseOutM, e.lengthMetres);
                                maxOutByLevel[0] = Math.max(maxOutByLevel[0], e.lengthMetres);
                            } else {
                                maxBaseInM = Math.max(maxBaseInM, e.lengthMetres);
                                maxInByLevel[0] = Math.max(maxInByLevel[0], e.lengthMetres);
                            }
                        } else {
                            long relOff = relOffsets.get(ownedStreamIndex.get((np.localOrd << 16) | oi));
                            int localWeightIdx = (int) (allWeights.size() - weightStart);
                            allWeights.add(new ShortcutsAndShardBuilder.WeightInputs(
                                    e.lengthMetres, e.fastestCost, Math.min(1.0, e.speedKph / 130.0)));

                            int classByte = (e.minRoadType & 0x0f) | (1 << 4);
                            byte[] tuple2 = new byte[]{(byte) classByte, 0x01};
                            byte[] body = RoadBodyCodec.encodeCompressedShortcutBody(
                                    ownerB, oppB, targetOrd, delta, tuple2,
                                    (int) table4.sentinelIndex(), table4,
                                    relOff, e.lengthMetres, (int) Math.round(e.fastestCost),
                                    new byte[]{0x00, 0x00, 0x00}, localWeightIdx, lenExtOff, List.of());
                            bodies.add(body);
                            flags.add(oe.contextFlag);

                            int cappedLvl = Math.min(f, e.level);
                            if (oe.isOutgoing) {
                                maxOutByLevel[cappedLvl] = Math.max(maxOutByLevel[cappedLvl], e.lengthMetres);
                            } else {
                                maxInByLevel[cappedLvl] = Math.max(maxInByLevel[cappedLvl], e.lengthMetres);
                            }

                            if (e.level == f) {
                                for (int bei : e.baseEdgeOrder) {
                                    int latE5 = edgeCache.startLatE5(bei);
                                    int lonE5 = edgeCache.startLonE5(bei);
                                    long q15 = QuadtreeCode.encode(latE5 / 100_000.0, lonE5 / 100_000.0, 15).lowUnsigned();
                                    int baseRecIdx = baseNodeRecIdx[edgeCache.startNodeIdx[bei]];
                                    int rawDirKeyStub = (f << 28) | (1 << 27)
                                            | ((localOrd & 0xff) << 8) | (oi & 0xff);
                                    depth15IndexMap
                                            .computeIfAbsent(q15, x -> new TreeMap<>())
                                            .computeIfAbsent(baseRecIdx, x -> new ArrayList<>())
                                            .add(rawDirKeyStub);
                                }
                            }
                        }
                    }

                    List<ShortcutsAndShardBuilder.IncidentRefSpec> incSpecs =
                            new ArrayList<>(np.outgoing.size() + np.incoming.size());
                    for (NonbaseIncEntry ie : np.outgoing) {
                        incSpecs.add(toIncidentRefSpec(ie, cell.recordIdx, plan,
                                baseNodeRecIdx, baseNodeLocalOrd, baseEdgeOwnedOrd));
                        int lvl = Math.min(f, ie.edge.level);
                        maxOutByLevel[lvl] = Math.max(maxOutByLevel[lvl], ie.edge.lengthMetres);
                        if (ie.edge.level == 0) {
                            maxBaseOutM = Math.max(maxBaseOutM, ie.edge.lengthMetres);
                        }
                    }
                    for (NonbaseIncEntry ie : np.incoming) {
                        incSpecs.add(toIncidentRefSpec(ie, cell.recordIdx, plan,
                                baseNodeRecIdx, baseNodeLocalOrd, baseEdgeOwnedOrd));
                        int lvl = Math.min(f, ie.edge.level);
                        maxInByLevel[lvl] = Math.max(maxInByLevel[lvl], ie.edge.lengthMetres);
                        if (ie.edge.level == 0) {
                            maxBaseInM = Math.max(maxBaseInM, ie.edge.lengthMetres);
                        }
                    }

                    long l0Fwd = computeLevel0Budget(Math.max(maxBaseOutM, maxOutByLevel[0]));
                    long l0Bwd = computeLevel0Budget(Math.max(maxBaseInM, maxInByLevel[0]));
                    long l0BackDelta = l0Bwd - l0Fwd;
                    int pairCount = (localOrd < cutoffFlag) ? f : Math.max(1, f - 1);
                    long[][] levelPairs = new long[pairCount][2];
                    long prevFwd = l0Fwd;
                    long prevBwd = l0Bwd;
                    for (int lvl = 1; lvl <= pairCount; lvl++) {
                        long minDelta = (lvl == pairCount) ? 5_000L : (10L << Math.min(lvl - 1, 4));
                        long lvlFwd = Math.max(prevFwd + minDelta, (maxOutByLevel[Math.min(lvl, f)] + 99) / 100L);
                        long lvlBwd = Math.max(prevBwd + minDelta, (maxInByLevel[Math.min(lvl, f)] + 99) / 100L);
                        levelPairs[lvl - 1][0] = lvlFwd - prevFwd;
                        levelPairs[lvl - 1][1] = lvlBwd - prevBwd;
                        prevFwd = lvlFwd;
                        prevBwd = lvlBwd;
                    }

                    long relX = Math.max(0L, (long) nodes.latE5[nodeIdx] - cell.minLatE5);
                    long relY = Math.max(0L, (long) nodes.lonE5[nodeIdx] - cell.minLonE5);

                    int g1OwnedCount = 0;
                    for (NonbaseOwnedEntry oe : np.owned) {
                        if (oe.isOutgoing) g1OwnedCount++;
                    }
                    int g2OwnedCount = np.owned.size() - g1OwnedCount;

                    shardNodes.add(new ShortcutsAndShardBuilder.ShardNodeSpec(
                            true, false, false, false, false,
                            0, 0,
                            g1OwnedCount + np.outgoing.size(), g2OwnedCount + np.incoming.size(),
                            g1OwnedCount, g2OwnedCount,
                            relX, relY,
                            l0Fwd, l0BackDelta, levelPairs,
                            bodies, flags, incSpecs));
                }

                long weightCount = allWeights.size() - weightStart;
                byte[] shardBytes = ShortcutsAndShardBuilder.encodeShard(
                        true, shardShortcutBase, weightStart, weightCount, cutoffFlag, shardNodes);
                long off = dataFOut.position();
                dataFOut.writeBytes(shardBytes);

                int keyHiWithFamily = (cell.code.high() & 0x03ffffff) | ((f & 0xf) << 26);
                writeSecondIndexRow(secondIdxOut, scratch, cell.code.low(), keyHiWithFamily,
                        off, shardBytes.length, 0L, 0L, 0L, 0L);
            }
        }

        // Build shortcuts_index.binary with real sectionRecordSlots and directedKeys
        List<ShortcutsAndShardBuilder.IndexSectionInput> idxSecs = new ArrayList<>();
        for (Map.Entry<Long, Map<Integer, List<Integer>>> secEnt : depth15IndexMap.entrySet()) {
            long q15 = secEnt.getKey();
            Map<Integer, List<Integer>> byBaseRec = secEnt.getValue();
            List<Long> graphRecords = new ArrayList<>();
            List<Integer> directedKeys = new ArrayList<>();
            Map<Integer, Integer> dirKeyToSlot = new LinkedHashMap<>();
            List<int[]> perRowKeyIndices = new ArrayList<>();

            int recSlot = 0;
            for (Map.Entry<Integer, List<Integer>> rowEnt : byBaseRec.entrySet()) {
                if (recSlot > 0x7ff || graphRecords.size() >= 65_000) {
                    break;
                }
                graphRecords.add(Integer.toUnsignedLong(rowEnt.getKey()));
                List<Integer> stubs = rowEnt.getValue();
                int[] arr = new int[stubs.size()];
                int arrLen = 0;
                for (int stub : stubs) {
                    int finalKey = stub | ((recSlot & 0x7ff) << 16);
                    Integer slot = dirKeyToSlot.get(finalKey);
                    if (slot == null) {
                        if (directedKeys.size() >= 65_500) {
                            continue;
                        }
                        slot = directedKeys.size();
                        dirKeyToSlot.put(finalKey, slot);
                        directedKeys.add(finalKey);
                    }
                    arr[arrLen++] = slot;
                }
                if (arrLen < arr.length) {
                    arr = Arrays.copyOf(arr, arrLen);
                }
                Arrays.sort(arr);
                perRowKeyIndices.add(arr);
                recSlot++;
            }
            if (!directedKeys.isEmpty() && !graphRecords.isEmpty()) {
                idxSecs.add(new ShortcutsAndShardBuilder.IndexSectionInput(
                        q15, directedKeys, graphRecords, perRowKeyIndices));
            }
        }

        byte[] idxBytes = ShortcutsAndShardBuilder.encodeShortcutsIndex(idxSecs);
        byte[] ecoBytes = ShortcutsAndShardBuilder.encodeWeightFile(allWeights, false);
        byte[] accBytes = ShortcutsAndShardBuilder.encodeWeightFile(allWeights, true);

        return new NonbaseEmissionResult(perFamilyCounts, idxBytes, ecoBytes, accBytes);
    }

    private static byte[] resolveShortcutSteps(
            ChEdge sc,
            boolean traverseForward,
            int startNodeFam,
            NonbaseNodePlan startPlan,
            HierarchyPlan plan,
            EdgeCache edgeCache,
            int[] baseEdgeOwnedOrd) {
        ChEdge[] steps = sc.stepEdges;
        int m = steps.length;
        byte[] out = new byte[m];
        int curNode = traverseForward ? sc.startNodeIdx : sc.endNodeIdx;
        int curFam = startNodeFam;

        for (int stepPos = 0; stepPos < m; stepPos++) {
            int k = traverseForward ? stepPos : (m - 1 - stepPos);
            ChEdge stEdge = steps[k];
            boolean fwd = traverseForward ? sc.stepForward(k) : !sc.stepForward(k);
            int localStepOrd;
            if (curFam == 0) {
                if (fwd) {
                    localStepOrd = baseEdgeOwnedOrd[stEdge.baseEdgeIdx];
                } else {
                    int baseOwnedCount = edgeCache.ownedCount(curNode);
                    int incIdx = edgeCache.indexOfIncoming(curNode, stEdge.baseEdgeIdx);
                    if (incIdx < 0) {
                        throw new IllegalStateException("Missing base incoming ref at node "
                                + edgeCache.nodes.nodeIds[curNode] + " for edge " + stEdge.baseEdgeIdx);
                    }
                    localStepOrd = baseOwnedCount + incIdx;
                }
            } else {
                NonbaseNodePlan np = (stepPos == 0) ? startPlan : plan.getPlan(curFam, curNode);
                int ord = (stEdge.level == 0)
                        ? np.findOwnedOrdForInc(stEdge.id, traverseForward)
                        : np.findOwnedOrd(stEdge.id, fwd);
                if (ord < 0) {
                    ord = (stEdge.level == 0)
                            ? np.findIncOrdForDir(stEdge.id, traverseForward)
                            : np.findIncOrd(stEdge.id);
                }
                if (ord < 0) {
                    throw new IllegalStateException("Unresolved step ordinal at fam=" + curFam
                            + " node=" + edgeCache.nodes.nodeIds[curNode]
                            + " edge=" + stEdge.id + " fwd=" + fwd);
                }
                localStepOrd = ord;
            }
            if (localStepOrd < 0 || localStepOrd > 255) {
                throw new IllegalStateException("Local step ordinal out of u1 range (0..255): " + localStepOrd);
            }
            out[stepPos] = (byte) localStepOrd;

            curNode = fwd ? stEdge.endNodeIdx : stEdge.startNodeIdx;
            curFam = plan.familyOf(curNode);
        }
        return out;
    }

    private static ShortcutsAndShardBuilder.IncidentRefSpec toIncidentRefSpec(
            NonbaseIncEntry ie,
            int currentRecordIdx,
            HierarchyPlan plan,
            int[] baseNodeRecIdx,
            int[] baseNodeLocalOrd,
            int[] baseEdgeOwnedOrd) {
        int ownerRec;
        int ownerSel;
        int targetOrd;
        if (ie.ownerFamily == 0) {
            ownerRec = baseNodeRecIdx[ie.ownerNodeIdx];
            ownerSel = baseNodeLocalOrd[ie.ownerNodeIdx];
            targetOrd = baseEdgeOwnedOrd[ie.edge.baseEdgeIdx];
        } else {
            NonbaseNodePlan ownerPlan = plan.getPlan(ie.ownerFamily, ie.ownerNodeIdx);
            ownerRec = ownerPlan.recordIdx;
            ownerSel = ownerPlan.localOrd;
            targetOrd = ownerPlan.findOwnedOrdForInc(ie.edge.id, !ie.outgoing);
            if (targetOrd < 0) {
                throw new IllegalStateException("Missing owned target ordinal for edge " + ie.edge.id);
            }
        }
        Integer delta = (ownerRec == currentRecordIdx) ? null : (ownerRec - currentRecordIdx);
        return new ShortcutsAndShardBuilder.IncidentRefSpec(
                ie.outgoing, false, ie.contextByte, targetOrd, ownerSel, delta, false);
    }

    private static int computeEndpointBearings(
            ChEdge edge,
            boolean traverseForward,
            EdgeCache edgeCache,
            List<OsmInputReader.OsmRoadSegment> segments) {
        int[] order = edge.baseEdgeOrder;
        int len = order.length;
        int firstBei = traverseForward ? order[0] : order[len - 1];
        int lastBei = traverseForward ? order[len - 1] : order[0];
        long expectedFirstNode = edgeCache.nodes.nodeIds[traverseForward ? edge.startNodeIdx : edge.endNodeIdx];

        OsmInputReader.OsmRoadSegment firstSeg = segments.get(firstBei);
        List<OsmInputReader.FixedPoint> fPts = firstSeg.points();
        boolean firstFwd = (firstSeg.startNodeId() == expectedFirstNode);
        if (fPts.size() >= 2) {
            OsmInputReader.FixedPoint a0 = firstFwd ? fPts.get(0) : fPts.get(fPts.size() - 1);
            OsmInputReader.FixedPoint a1 = firstFwd ? fPts.get(1) : fPts.get(fPts.size() - 2);
            if (!a0.equals(a1)) {
                OsmInputReader.OsmRoadSegment lastSeg = (lastBei == firstBei) ? firstSeg : segments.get(lastBei);
                List<OsmInputReader.FixedPoint> lPts = lastSeg.points();
                if (lPts.size() >= 2) {
                    long expectedEndNode = edgeCache.nodes.nodeIds[traverseForward ? edge.endNodeIdx : edge.startNodeIdx];
                    boolean lastFwd = (lastSeg.endNodeId() == expectedEndNode);
                    OsmInputReader.FixedPoint bN = lastFwd ? lPts.get(lPts.size() - 1) : lPts.get(0);
                    OsmInputReader.FixedPoint bPrev = lastFwd ? lPts.get(lPts.size() - 2) : lPts.get(1);
                    if (!bN.equals(bPrev)) {
                        return (bearing7(a0, a1) << 8) | bearing7(bN, bPrev);
                    }
                }
            }
        }
        List<OsmInputReader.FixedPoint> poly = assemblePolyline(edge, traverseForward, edgeCache, segments);
        if (poly.size() < 2) {
            return 0;
        }
        int ownerB = bearing7(poly.get(0), poly.get(1));
        int oppB = bearing7(poly.get(poly.size() - 1), poly.get(poly.size() - 2));
        return (ownerB << 8) | oppB;
    }

    private static List<OsmInputReader.FixedPoint> assemblePolyline(
            ChEdge edge,
            boolean traverseForward,
            EdgeCache edgeCache,
            List<OsmInputReader.OsmRoadSegment> segments) {
        List<OsmInputReader.FixedPoint> pts = new ArrayList<>();
        int[] order = edge.baseEdgeOrder;
        long expectedPrevNode = edgeCache.nodes.nodeIds[traverseForward ? edge.startNodeIdx : edge.endNodeIdx];
        int start = traverseForward ? 0 : (order.length - 1);
        int step = traverseForward ? 1 : -1;
        for (int idx = start; idx >= 0 && idx < order.length; idx += step) {
            int bei = order[idx];
            OsmInputReader.OsmRoadSegment seg = segments.get(bei);
            List<OsmInputReader.FixedPoint> segPts = seg.points();
            if (seg.startNodeId() != expectedPrevNode) {
                for (int i = segPts.size() - 1; i >= 0; i--) {
                    OsmInputReader.FixedPoint fp = segPts.get(i);
                    if (pts.isEmpty() || !pts.get(pts.size() - 1).equals(fp)) {
                        pts.add(fp);
                    }
                }
                expectedPrevNode = seg.startNodeId();
            } else {
                for (int i = 0; i < segPts.size(); i++) {
                    OsmInputReader.FixedPoint fp = segPts.get(i);
                    if (pts.isEmpty() || !pts.get(pts.size() - 1).equals(fp)) {
                        pts.add(fp);
                    }
                }
                expectedPrevNode = seg.endNodeId();
            }
        }
        return pts;
    }

    private static int contextIndex(int lower, int upper) {
        int l = Math.max(0, Math.min(15, lower));
        int u = Math.max(l, Math.min(15, upper));
        return l * (33 - l) / 2 + (u - l);
    }

    // --- House number matching (OsmAddressPoint + OsmRoadSegment.houseNumbers) ---

    private static void parseInlineHouseNumbers(
            int ei,
            List<String> houseNumbers,
            Map<Integer, IntList> leftNumsBySeg,
            Map<Integer, IntList> rightNumsBySeg) {
        for (String raw : houseNumbers) {
            if (raw == null || raw.isBlank()) continue;
            int dash = raw.indexOf('-');
            if (dash > 0 && dash < raw.length() - 1) {
                int a = OsmInputReader.parseHouseNumber(raw.substring(0, dash));
                int b = OsmInputReader.parseHouseNumber(raw.substring(dash + 1));
                if (a > 0 && b > 0) {
                    int lo = Math.min(a, b);
                    int hi = Math.max(a, b);
                    if ((lo & 1) == 1 && (hi & 1) == 1) {
                        IntList l = leftNumsBySeg.computeIfAbsent(ei, k -> new IntList(4));
                        l.add(lo);
                        l.add(hi);
                    } else if ((lo & 1) == 0 && (hi & 1) == 0) {
                        IntList r = rightNumsBySeg.computeIfAbsent(ei, k -> new IntList(4));
                        r.add(lo);
                        r.add(hi);
                    } else {
                        leftNumsBySeg.computeIfAbsent(ei, k -> new IntList(4)).add(lo);
                        rightNumsBySeg.computeIfAbsent(ei, k -> new IntList(4)).add(hi);
                    }
                    continue;
                }
            }
            int num = OsmInputReader.parseHouseNumber(raw);
            if (num > 0) {
                if ((num & 1) == 1) {
                    leftNumsBySeg.computeIfAbsent(ei, k -> new IntList(4)).add(num);
                } else {
                    rightNumsBySeg.computeIfAbsent(ei, k -> new IntList(4)).add(num);
                }
            }
        }
    }

    private static Map<Integer, SegmentHouseRange> matchHouseRanges(
            List<OsmInputReader.OsmRoadSegment> segments,
            Map<String, List<OsmInputReader.OsmAddressPoint>> addrsByStreet,
            Map<String, IntList> streetToSegs,
            Map<Integer, String> matchedSegCityUpper,
            Map<Integer, IntList> leftNumsBySeg,
            Map<Integer, IntList> rightNumsBySeg) {
        if (addrsByStreet != null && streetToSegs != null) {
            for (Map.Entry<String, List<OsmInputReader.OsmAddressPoint>> ent : addrsByStreet.entrySet()) {
                IntList cands = streetToSegs.get(ent.getKey());
                if (cands == null || cands.isEmpty()) {
                    continue;
                }
                // Cache polyline points once per candidate segment for all address points on this street
                int candCount = cands.size();
                @SuppressWarnings("unchecked")
                List<OsmInputReader.FixedPoint>[] candPts = new List[candCount];

                for (OsmInputReader.OsmAddressPoint ap : ent.getValue()) {
                    boolean filterByCity = false;
                    if (ap.city() != null && !ap.city().isBlank()) {
                        String apCity = ap.city().trim().toUpperCase(Locale.ROOT);
                        for (int ci = 0; ci < candCount; ci++) {
                            if (apCity.equals(matchedSegCityUpper.get(cands.get(ci)))) {
                                filterByCity = true;
                                break;
                            }
                        }
                    }
                    String apCity = filterByCity ? ap.city().trim().toUpperCase(Locale.ROOT) : null;

                    int bestEi = -1;
                    long bestDistSq = Long.MAX_VALUE;
                    long bestCross = 0L;
                    for (int ci = 0; ci < candCount; ci++) {
                        int ei = cands.get(ci);
                        if (apCity != null && !apCity.equals(matchedSegCityUpper.get(ei))) {
                            continue;
                        }
                        List<OsmInputReader.FixedPoint> pts = candPts[ci];
                        if (pts == null) {
                            pts = segments.get(ei).points();
                            candPts[ci] = pts;
                        }
                        for (int i = 0; i + 1 < pts.size(); i++) {
                            OsmInputReader.FixedPoint a = pts.get(i);
                            OsmInputReader.FixedPoint b = pts.get(i + 1);
                            long dSq = pointToSegmentDistSq(ap.latE5(), ap.lonE5(), a, b);
                            if (dSq < bestDistSq) {
                                bestDistSq = dSq;
                                bestEi = ei;
                                bestCross = (long) (b.lonE5() - a.lonE5()) * (ap.latE5() - a.latE5())
                                        - (long) (b.latE5() - a.latE5()) * (ap.lonE5() - a.lonE5());
                            }
                        }
                    }
                    if (bestEi >= 0 && bestDistSq <= MAX_ADDR_MATCH_DIST_E5_SQ) {
                        boolean leftSide = bestCross > 0 || (bestCross == 0 && (ap.houseNumber() & 1) == 1);
                        if (leftSide) {
                            leftNumsBySeg.computeIfAbsent(bestEi, k -> new IntList(4)).add(ap.houseNumber());
                        } else {
                            rightNumsBySeg.computeIfAbsent(bestEi, k -> new IntList(4)).add(ap.houseNumber());
                        }
                    }
                }
            }
        }

        if (leftNumsBySeg.isEmpty() && rightNumsBySeg.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Integer, SegmentHouseRange> result = new HashMap<>(leftNumsBySeg.size() + rightNumsBySeg.size());
        Set<Integer> matchedSegs = new HashSet<>(leftNumsBySeg.keySet());
        matchedSegs.addAll(rightNumsBySeg.keySet());
        for (int ei : matchedSegs) {
            IntList lNums = leftNumsBySeg.get(ei);
            IntList rNums = rightNumsBySeg.get(ei);
            boolean hasL = lNums != null && !lNums.isEmpty();
            boolean hasR = rNums != null && !rNums.isEmpty();
            if (!hasL && !hasR) continue;

            int lMin = 0, lMax = 0, lPar = 0;
            if (hasL) {
                lMin = minOf(lNums);
                lMax = maxOf(lNums);
                lPar = computeParity(lNums);
            }
            int rMin = 0, rMax = 0, rPar = 0;
            if (hasR) {
                rMin = minOf(rNums);
                rMax = maxOf(rNums);
                rPar = computeParity(rNums);
            }
            TableSymbol sym = Bits414Codec.numericSymbol(hasL, lPar, hasR, rPar);
            Bits414Codec.HouseRange range = (hasL && hasR)
                    ? Bits414Codec.HouseRange.both(lMin, lMax, rMin, rMax)
                    : hasL ? Bits414Codec.HouseRange.leftOnly(lMin, lMax)
                    : Bits414Codec.HouseRange.rightOnly(rMin, rMax);
            result.put(ei, new SegmentHouseRange(sym, range));
        }
        return result;
    }

    private static int minOf(IntList nums) {
        int m = nums.get(0);
        for (int i = 1; i < nums.size(); i++) {
            int v = nums.get(i);
            if (v < m) m = v;
        }
        return m;
    }

    private static int maxOf(IntList nums) {
        int m = nums.get(0);
        for (int i = 1; i < nums.size(); i++) {
            int v = nums.get(i);
            if (v > m) m = v;
        }
        return m;
    }

    private static int computeParity(IntList nums) {
        boolean hasEven = false;
        boolean hasOdd = false;
        for (int i = 0; i < nums.size(); i++) {
            int n = nums.get(i);
            if ((n & 1) == 0) hasEven = true;
            else hasOdd = true;
            if (hasEven && hasOdd) return TableSymbol.PARITY_MIXED;
        }
        return hasOdd ? TableSymbol.PARITY_ODD : TableSymbol.PARITY_EVEN;
    }

    private static long pointToSegmentDistSq(
            int pLat, int pLon,
            OsmInputReader.FixedPoint a,
            OsmInputReader.FixedPoint b) {
        double dx = b.lonE5() - a.lonE5();
        double dy = b.latE5() - a.latE5();
        double lenSq = dx * dx + dy * dy;
        double t = 0.0;
        if (lenSq > 0.0) {
            t = ((pLon - a.lonE5()) * dx + (pLat - a.latE5()) * dy) / lenSq;
            if (t < 0.0) t = 0.0;
            else if (t > 1.0) t = 1.0;
        }
        double projLon = a.lonE5() + t * dx;
        double projLat = a.latE5() + t * dy;
        double dLon = pLon - projLon;
        double dLat = pLat - projLat;
        return Math.round(dLon * dLon + dLat * dLat);
    }

    // --- Shared helper codecs ---

    private static byte[] encodeCachedShapeForSegment(List<OsmInputReader.FixedPoint> pts, int lengthMetres) {
        List<CachedShapePointCodec.PointE5> coords = new ArrayList<>(pts.size());
        for (OsmInputReader.FixedPoint fp : pts) {
            coords.add(new CachedShapePointCodec.PointE5(fp.latE5(), fp.lonE5()));
        }
        List<CachedShapePointCodec.PointE5> sampled = CachedShapePointCodec.sampleLongRoadPolyline(coords, lengthMetres);
        OsmInputReader.FixedPoint base = pts.get(0);
        return CachedShapePointCodec.serializeRecord(
                CachedShapePointCodec.buildRecord(sampled, base.latE5(), base.lonE5(), false));
    }

    private static List<CellBucket> buildBalancedCells(
            int[] nodeIndices,
            int[] nonbaseOwnedCounts,
            EdgeCache edgeCache,
            boolean isBase) {
        int n = nodeIndices.length;
        if (n == 0) {
            return new ArrayList<>();
        }
        long[] qKeys = new long[n];
        int[] order = nodeIndices;
        int[] edgeCounts = nonbaseOwnedCounts;
        PrimitiveNodeTable nodes = edgeCache.nodes;

        for (int i = 0; i < n; i++) {
            int ni = order[i];
            QuadtreeCode qc = QuadtreeCode.encode(
                    nodes.latE5[ni] / 100_000.0, nodes.lonE5[ni] / 100_000.0, INITIAL_CELL_DEPTH);
            qKeys[i] = (((long) qc.high()) << 32) | qc.lowUnsigned();
        }
        sortQuadKeys(qKeys, order, edgeCounts, 0, n);

        List<CellBucket> result = new ArrayList<>(Math.max(16, n / 64));
        int start = 0;
        while (start < n) {
            long key = qKeys[start];
            int end = start + 1;
            while (end < n && qKeys[end] == key) {
                end++;
            }
            subdivideSliceIfNeeded(
                    new QuadtreeCode((int) key, (int) (key >>> 32)),
                    qKeys, order, edgeCounts, start, end, edgeCache, isBase, result);
            start = end;
        }
        return result;
    }

    private static void subdivideSliceIfNeeded(
            QuadtreeCode code,
            long[] qKeys,
            int[] order,
            int[] nonbaseOwnedCounts,
            int start,
            int end,
            EdgeCache edgeCache,
            boolean isBase,
            List<CellBucket> out) {
        int count = end - start;
        int edgeVerticesCount = 0;
        if (isBase) {
            for (int i = start; i < end; i++) {
                edgeVerticesCount += edgeCache.ownedCount(order[i]) * 2;
            }
        } else {
            for (int i = start; i < end; i++) {
                edgeVerticesCount += nonbaseOwnedCounts[i] * 2;
            }
        }

        PrimitiveNodeTable nodes = edgeCache.nodes;
        if ((count > MAX_NODES_PER_CELL || edgeVerticesCount > 240)
                && code.depth() < MAX_CELL_DEPTH) {
            int childDepth = code.depth() + 1;
            long firstKey = 0L;
            boolean multiSub = false;
            for (int i = start; i < end; i++) {
                int ni = order[i];
                QuadtreeCode cc = QuadtreeCode.encode(
                        nodes.latE5[ni] / 100_000.0, nodes.lonE5[ni] / 100_000.0, childDepth);
                long k = (((long) cc.high()) << 32) | cc.lowUnsigned();
                qKeys[i] = k;
                if (i == start) {
                    firstKey = k;
                } else if (k != firstKey) {
                    multiSub = true;
                }
            }
            if (multiSub) {
                sortQuadKeys(qKeys, order, nonbaseOwnedCounts, start, end);
                int s2 = start;
                while (s2 < end) {
                    long k = qKeys[s2];
                    int e2 = s2 + 1;
                    while (e2 < end && qKeys[e2] == k) {
                        e2++;
                    }
                    subdivideSliceIfNeeded(
                            new QuadtreeCode((int) k, (int) (k >>> 32)),
                            qKeys, order, nonbaseOwnedCounts, s2, e2, edgeCache, isBase, out);
                    s2 = e2;
                }
                return;
            }
            subdivideSliceIfNeeded(
                    new QuadtreeCode((int) firstKey, (int) (firstKey >>> 32)),
                    qKeys, order, nonbaseOwnedCounts, start, end, edgeCache, isBase, out);
            return;
        }

        QuadtreeCode.DecodedCell decoded = code.decode();
        int minLat = decoded.minLatE5();
        int minLon = decoded.minLonE5();
        out.add(new CellBucket(code, minLat, minLon, Arrays.copyOfRange(order, start, end)));
    }

    private static void sortQuadKeys(long[] keys, int[] order, int[] aux, int lo, int hi) {
        if (hi - lo <= 16) {
            for (int i = lo + 1; i < hi; i++) {
                long k = keys[i];
                int o = order[i];
                int a = aux != null ? aux[i] : 0;
                int j = i - 1;
                while (j >= lo && keys[j] > k) {
                    keys[j + 1] = keys[j];
                    order[j + 1] = order[j];
                    if (aux != null) aux[j + 1] = aux[j];
                    j--;
                }
                keys[j + 1] = k;
                order[j + 1] = o;
                if (aux != null) aux[j + 1] = a;
            }
            return;
        }
        int mid = (lo + hi) >>> 1;
        long pivot = keys[mid];
        int i = lo;
        int j = hi - 1;
        while (i <= j) {
            while (keys[i] < pivot) i++;
            while (keys[j] > pivot) j--;
            if (i <= j) {
                long tk = keys[i]; keys[i] = keys[j]; keys[j] = tk;
                int to = order[i]; order[i] = order[j]; order[j] = to;
                if (aux != null) {
                    int ta = aux[i]; aux[i] = aux[j]; aux[j] = ta;
                }
                i++;
                j--;
            }
        }
        if (lo < j + 1) sortQuadKeys(keys, order, aux, lo, j + 1);
        if (i < hi) sortQuadKeys(keys, order, aux, i, hi);
    }

    private static void sortCellNodeIndices(int[] nodeIndices, boolean[] promoted, long[] osmNodeIds) {
        int n = nodeIndices.length;
        if (n <= 1) return;
        for (int i = 1; i < n; i++) {
            int cur = nodeIndices[i];
            boolean curP = promoted[cur];
            long curId = osmNodeIds[cur];
            int j = i - 1;
            while (j >= 0) {
                int prev = nodeIndices[j];
                boolean prevP = promoted[prev];
                int cmp;
                if (prevP != curP) {
                    cmp = prevP ? -1 : 1;
                } else {
                    cmp = Long.compare(osmNodeIds[prev], curId);
                }
                if (cmp <= 0) break;
                nodeIndices[j + 1] = prev;
                j--;
            }
            nodeIndices[j + 1] = cur;
        }
    }

    private record AdminTailSpec(String country, String state, String county, String locality, String zip) {}

    private record BitBranchEntry(int kind, int nameIdx, Integer sec7Idx) {}

    private static void addStreetName(
            String name, Map<String, Integer> streetNameToIdx, List<String> streetNames) {
        if (name != null && !name.isEmpty() && !streetNameToIdx.containsKey(name)) {
            streetNameToIdx.put(name, streetNames.size());
            streetNames.add(name);
        }
    }

    private static void collectSegmentNamesAndRefs(
            OsmInputReader.OsmRoadSegment s,
            boolean hasHouseRange,
            Map<String, Integer> streetNameToIdx,
            List<String> streetNames) {
        String nm = effectiveRoadName(s);
        if (!nm.isEmpty()) {
            addStreetName(nm, streetNameToIdx, streetNames);
        } else if (hasHouseRange && !streetNameToIdx.containsKey("")) {
            streetNameToIdx.put("", streetNames.size());
            streetNames.add("");
        }
        if (s.ref() != null && !s.ref().isBlank()) {
            addStreetName(formatRefForDisplay(s.ref()), streetNameToIdx, streetNames);
            for (RoutingSemantics.RouteShield shield : RoutingSemantics.classifyRouteRef(s.ref()).shields()) {
                addStreetName(formatRefForDisplay(shield.ref()), streetNameToIdx, streetNames);
            }
        }
    }

    private static int registerAdminTail(
            OsmInputReader.OsmRoadSegment s,
            String defaultCountry,
            String defaultState,
            String defaultCounty,
            Map<AdminTailSpec, Integer> adminSpecToIdx,
            List<AdminTailSpec> adminSpecs) {
        String ctry = (s.country() != null && !s.country().isEmpty()) ? s.country() : defaultCountry;
        String st = (s.state() != null && !s.state().isEmpty()) ? s.state() : defaultState;
        String cnty = (s.county() != null && !s.county().isEmpty()) ? s.county() : defaultCounty;
        String loc = s.city() != null ? s.city() : "";
        String zip = s.postcode() != null ? s.postcode() : "";
        AdminTailSpec spec = new AdminTailSpec(ctry, st, cnty, loc, zip);
        Integer existing = adminSpecToIdx.get(spec);
        if (existing != null) {
            return existing;
        }
        int idx = adminSpecs.size();
        adminSpecToIdx.put(spec, idx);
        adminSpecs.add(spec);
        return idx;
    }

    private static byte[] buildCellAttributeRecord(
            CellEncodeScratch scratch,
            int cellEdgeCount,
            IntList extraEdges,
            List<OsmInputReader.OsmRoadSegment> allSegments,
            int cellRecordIdx,
            int[] baseEdgeAttrPrefix,
            LongIntOpenMap crossCellAttrPrefix,
            Map<Integer, SegmentHouseRange> houseRangesByEdge,
            RegionProfile profile,
            LmoreCommonDataBuilder.BuiltCommonData commonData,
            List<CanonicalHuffmanTable> huffTables) throws IOException {
        Map<String, Integer> streetNameToIdx = new LinkedHashMap<>();
        List<String> streetNames = new ArrayList<>();
        String defaultState = "NC";
        String defaultCounty = "Wake";
        String defaultCountry = "USA";

        for (int k = 0; k < cellEdgeCount; k++) {
            OsmInputReader.OsmRoadSegment s = scratch.cellSegs[k];
            collectSegmentNamesAndRefs(
                    s, houseRangesByEdge.containsKey(scratch.cellOwnedEdges.get(k)), streetNameToIdx, streetNames);
            if (!s.state().isEmpty()) defaultState = s.state();
            if (!s.county().isEmpty()) defaultCounty = s.county();
            if (!s.country().isEmpty()) defaultCountry = s.country();
        }
        if (extraEdges != null) {
            for (int k = 0; k < extraEdges.size(); k++) {
                int bei = extraEdges.get(k);
                OsmInputReader.OsmRoadSegment s = allSegments.get(bei);
                collectSegmentNamesAndRefs(
                        s, houseRangesByEdge.containsKey(bei), streetNameToIdx, streetNames);
                if (!s.state().isEmpty()) defaultState = s.state();
                if (!s.county().isEmpty()) defaultCounty = s.county();
                if (!s.country().isEmpty()) defaultCountry = s.country();
            }
        }
        if (streetNames.isEmpty()) {
            streetNameToIdx.put("", 0);
            streetNames.add("");
        }

        Map<AdminTailSpec, Integer> adminSpecToIdx = new LinkedHashMap<>();
        List<AdminTailSpec> adminSpecs = new ArrayList<>();
        for (int k = 0; k < cellEdgeCount; k++) {
            scratch.cellAdminTailIdx[k] = registerAdminTail(
                    scratch.cellSegs[k], defaultCountry, defaultState, defaultCounty, adminSpecToIdx, adminSpecs);
        }
        int[] extraAdminTailIdx = extraEdges == null ? null : new int[extraEdges.size()];
        if (extraEdges != null) {
            for (int k = 0; k < extraEdges.size(); k++) {
                extraAdminTailIdx[k] = registerAdminTail(
                        allSegments.get(extraEdges.get(k)),
                        defaultCountry, defaultState, defaultCounty, adminSpecToIdx, adminSpecs);
            }
        }
        if (adminSpecs.isEmpty()) {
            adminSpecs.add(new AdminTailSpec(defaultCountry, defaultState, defaultCounty, "", ""));
        }

        encodeSegSectionInto(streetNames, scratch);
        encodeAdminAndTailSectionInto(adminSpecs, commonData, scratch);

        ByteArrayOutputStream rec = scratch.recBuf;
        rec.reset();
        rec.write(0); // time_rule_index = 0
        rec.write(0); // default_name_val = 0 (ENG)
        rec.write(0); // default_phoneme_val = 0
        rec.writeBytes(Bigend128.encodeUnsigned(scratch.segSec.size()));
        scratch.segSec.writeTo(rec);
        rec.writeBytes(Bigend128.encodeUnsigned(scratch.adminSec.size()));
        scratch.adminSec.writeTo(rec);

        ByteArrayOutputStream frameBody = scratch.frameBuf;
        for (int k = 0; k < cellEdgeCount; k++) {
            int ei = scratch.cellOwnedEdges.get(k);
            OsmInputReader.OsmRoadSegment s = scratch.cellSegs[k];
            int frameOff = writeTrailingPayloadFrame(
                    rec, frameBody, s, houseRangesByEdge.get(ei), scratch.cellAdminTailIdx[k],
                    streetNameToIdx, profile, commonData, huffTables);
            scratch.edgeAttrFrameOffsets[k] = frameOff;
            baseEdgeAttrPrefix[ei] = frameOff;
        }
        if (extraEdges != null) {
            for (int k = 0; k < extraEdges.size(); k++) {
                int bei = extraEdges.get(k);
                OsmInputReader.OsmRoadSegment s = allSegments.get(bei);
                int frameOff = writeTrailingPayloadFrame(
                        rec, frameBody, s, houseRangesByEdge.get(bei), extraAdminTailIdx[k],
                        streetNameToIdx, profile, commonData, huffTables);
                crossCellAttrPrefix.put((((long) cellRecordIdx) << 32) | (bei & 0xffffffffL), frameOff);
            }
        }

        byte[] raw = rec.toByteArray();
        return scratch.compress(raw, raw.length);
    }

    private static final Pattern ROUTE_REF_DASH_PATTERN =
            Pattern.compile("^(I|US|[A-Z]{2})\\s+(\\d+.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIGITS_PATTERN = Pattern.compile("\\d+");

    /**
     * Resolves the guidance display name for a road segment, falling back to formatted route
     * {@code ref}s (e.g. {@code I-40}, {@code I-87 / US-64}) or ramp destination labels when
     * {@code name} is absent, and prefixing unnamed-number memorial freeways cleanly.
     */
    public static String effectiveRoadName(OsmInputReader.OsmRoadSegment s) {
        String nm = s.name() == null ? "" : s.name().trim();
        String fmtRef = formatRefForDisplay(s.ref());
        if (nm.isEmpty()) {
            return fmtRef;
        }
        if (!fmtRef.isEmpty() && ("motorway".equals(s.highway()) || "trunk".equals(s.highway()))) {
            Matcher numMatcher = DIGITS_PATTERN.matcher(fmtRef);
            while (numMatcher.find()) {
                String num = numMatcher.group();
                if (Pattern.compile("(?<!\\d)" + Pattern.quote(num) + "(?!\\d)").matcher(nm).find()) {
                    return nm;
                }
            }
            return fmtRef + " (" + nm + ")";
        }
        return nm;
    }

    public static String formatRefForDisplay(String rawRef) {
        if (rawRef == null || rawRef.isBlank()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String tokRaw : rawRef.split(";")) {
            String tok = tokRaw.trim();
            if (tok.isEmpty()) continue;
            Matcher m = ROUTE_REF_DASH_PATTERN.matcher(tok);
            String formatted = m.matches()
                    ? m.group(1).toUpperCase(Locale.ROOT) + "-" + m.group(2)
                    : tok;
            if (sb.length() > 0) sb.append(" / ");
            sb.append(formatted);
        }
        return sb.toString();
    }

    private static int writeTrailingPayloadFrame(
            ByteArrayOutputStream rec,
            ByteArrayOutputStream frameBody,
            OsmInputReader.OsmRoadSegment s,
            SegmentHouseRange hr,
            int adminTailIdx,
            Map<String, Integer> streetNameToIdx,
            RegionProfile profile,
            LmoreCommonDataBuilder.BuiltCommonData commonData,
            List<CanonicalHuffmanTable> huffTables) throws IOException {
        String nm = effectiveRoadName(s);
        int sec8Idx = commonData.section8IndexByHighway().getOrDefault(s.highway(), 3);
        frameBody.reset();
        frameBody.write(sec8Idx & 0xff); // raw_flag_index
        if (nm.isEmpty() && hr == null) {
            // Unnamed road: initial_mask u2le = 0x8008 (has_bit15 + bit3 admin tail idx)
            frameBody.write(0x08);
            frameBody.write(0x80);
            frameBody.writeBytes(Bigend128.encodeUnsigned(adminTailIdx));
        } else {
            int nameIdx = streetNameToIdx.getOrDefault(nm, 0);
            String fmtRef = formatRefForDisplay(s.ref());
            List<BitBranchEntry> branchEntries = new ArrayList<>();
            if (s.ref() != null && !s.ref().isBlank()) {
                for (RoutingSemantics.RouteShield shield : RoutingSemantics.classifyRouteRef(s.ref()).shields()) {
                    String shieldKey = LmoreCommonDataBuilder.formatShieldKey(profile, shield);
                    Integer sec7Idx = commonData.section7IndexByShieldKey().get(shieldKey);
                    if (sec7Idx != null) {
                        if (branchEntries.isEmpty()) {
                            branchEntries.add(new BitBranchEntry(0, nameIdx, null));
                        }
                        String shieldDisplay = formatRefForDisplay(shield.ref());
                        int shieldNameIdx = streetNameToIdx.getOrDefault(shieldDisplay, nameIdx);
                        branchEntries.add(new BitBranchEntry(2, shieldNameIdx, sec7Idx));
                    }
                }
            }

            Long kind7Ref = (!fmtRef.isEmpty() && !fmtRef.equals(nm) && streetNameToIdx.containsKey(fmtRef))
                    ? (long) streetNameToIdx.get(fmtRef)
                    : null;
            Bits414Codec.ElementSpec elemSpec;
            if (hr != null) {
                elemSpec = (kind7Ref != null)
                        ? Bits414Codec.ElementSpec.numericWithKind7Ref(hr.symbol(), hr.range(), kind7Ref)
                        : Bits414Codec.ElementSpec.numeric(hr.symbol(), hr.range());
            } else {
                elemSpec = (kind7Ref != null)
                        ? Bits414Codec.ElementSpec.inheritedStreetNameWithKind7Ref(kind7Ref)
                        : Bits414Codec.ElementSpec.inheritedStreetNameOnly();
            }
            byte[] bits414 = Bits414Codec.encode(List.of(elemSpec), huffTables, true);

            if (branchEntries.isEmpty()) {
                // Named road: initial_mask u2le = 0xc01b (bit15 + bit14 inherited + bits414 + bit3 admin + bit1/0 nameIdx)
                frameBody.write(0x1b);
                frameBody.write(0xc0);
                frameBody.writeBytes(Bigend128.encodeUnsigned(nameIdx));
            } else {
                // Shielded road: initial_mask u2le = 0xc01a (bit0=0, bit1=1 -> trailing_bit_branch with kind=2 shields)
                frameBody.write(0x1a);
                frameBody.write(0xc0);
                encodeTrailingBitBranchInto(branchEntries, frameBody);
            }
            frameBody.writeBytes(Bigend128.encodeUnsigned(adminTailIdx));
            frameBody.writeBytes(bits414);
        }
        int frameOff = rec.size();
        rec.writeBytes(Bigend128.encodeUnsigned(frameBody.size()));
        frameBody.writeTo(rec);
        return frameOff;
    }

    private static void encodeTrailingBitBranchInto(List<BitBranchEntry> entries, ByteArrayOutputStream out) {
        MsbBitWriter bits = new MsbBitWriter();
        int idx = 0;
        while (idx < entries.size()) {
            int rem = entries.size() - idx;
            if (rem > 3) {
                bits.writeBits(3, 2);
                for (int j = 0; j < 3; j++) {
                    bits.writeBits(entries.get(idx + j).kind() & 3, 2);
                }
                idx += 3;
            } else {
                bits.writeBits(rem - 1, 2);
                for (int j = 0; j < rem; j++) {
                    bits.writeBits(entries.get(idx + j).kind() & 3, 2);
                }
                break;
            }
        }
        boolean anyKind2 = false;
        boolean anyExtra = false;
        for (BitBranchEntry e : entries) {
            if (e.kind() == 2) {
                anyKind2 = true;
                if (e.sec7Idx() != null) {
                    anyExtra = true;
                }
            }
        }
        if (anyKind2) {
            bits.writeBit(anyExtra);
            if (anyExtra) {
                for (BitBranchEntry e : entries) {
                    if (e.kind() == 2) {
                        bits.writeBit(e.sec7Idx() != null);
                    }
                }
            }
        }
        out.writeBytes(bits.toByteArray());
        for (BitBranchEntry e : entries) {
            out.writeBytes(Bigend128.encodeUnsigned(e.nameIdx()));
        }
        if (anyExtra) {
            for (BitBranchEntry e : entries) {
                if (e.kind() == 2 && e.sec7Idx() != null) {
                    int v = e.sec7Idx();
                    out.write(v & 0xff);
                    out.write((v >>> 8) & 0xff);
                }
            }
        }
    }

    private static void encodeSegSectionInto(List<String> names, CellEncodeScratch scratch) {
        ByteArrayOutputStream entries = scratch.segEntries;
        ByteArrayOutputStream strings = scratch.segStrings;
        entries.reset();
        strings.reset();
        for (String name : names) {
            byte[] utf8 = name.getBytes(StandardCharsets.UTF_8);
            if (utf8.length >= 0x7f) {
                int clamped = Math.min(utf8.length, 255);
                entries.write(0x7f);
                entries.write(clamped);
                strings.write(utf8, 0, clamped);
            } else {
                entries.write(utf8.length);
                strings.writeBytes(utf8);
            }
            strings.write(0);
        }
        ByteArrayOutputStream out = scratch.segSec;
        out.reset();
        out.writeBytes(Bigend128.encodeUnsigned(names.size()));
        int maskBytes = (names.size() + 7) / 8;
        for (int i = 0; i < maskBytes; i++) {
            out.write(0);
        }
        out.writeBytes(entries.toByteArray());
        out.writeBytes(strings.toByteArray());
    }

    private static void encodeAdminAndTailSectionInto(
            List<AdminTailSpec> adminSpecs,
            LmoreCommonDataBuilder.BuiltCommonData commonData,
            CellEncodeScratch scratch) {
        Map<String, Integer> countryToIdx = new LinkedHashMap<>();
        List<String> countries = new ArrayList<>();
        Map<String, Integer> tagToIdx = new LinkedHashMap<>();
        List<String> tags = new ArrayList<>();
        Map<String, Integer> zipToIdx = new LinkedHashMap<>();
        List<String> zips = new ArrayList<>();

        for (AdminTailSpec spec : adminSpecs) {
            addUniqueIndex(spec.country(), countryToIdx, countries);
            if (!spec.locality().isEmpty()) {
                addUniqueIndex(spec.locality(), tagToIdx, tags);
            }
            addUniqueIndex(spec.state(), tagToIdx, tags);
            addUniqueIndex(spec.county(), tagToIdx, tags);
            if (!spec.zip().isEmpty()) {
                addUniqueIndex(spec.zip(), zipToIdx, zips);
            }
        }

        ByteArrayOutputStream out = scratch.adminSec;
        out.reset();
        writeSimpleStrList(out, countries);

        out.writeBytes(Bigend128.encodeUnsigned(tags.size()));
        for (String t : tags) {
            byte[] b = t.getBytes(StandardCharsets.UTF_8);
            out.write(Math.min(b.length, 0x7f));
        }
        for (String t : tags) {
            byte[] b = t.getBytes(StandardCharsets.UTF_8);
            int n = Math.min(b.length, 0x7f);
            out.write(b, 0, n);
            out.write(0);
        }

        writeSimpleStrList(out, zips);

        out.writeBytes(Bigend128.encodeUnsigned(adminSpecs.size()));
        for (AdminTailSpec spec : adminSpecs) {
            boolean hasLoc = !spec.locality().isEmpty();
            boolean hasZip = !spec.zip().isEmpty();
            int schemaIdx = commonData.adminSchemaIndex()
                    .get(new LmoreCommonDataBuilder.AdminSchemaKey(hasLoc, hasZip));
            Integer secIdx = commonData.secondarySchemaIndex().get(schemaIdx);

            out.writeBytes(Bigend128.encodeUnsigned(countryToIdx.get(spec.country())));
            out.writeBytes(Bigend128.encodeUnsigned(schemaIdx));
            if (secIdx != null) {
                out.writeBytes(Bigend128.encodeUnsigned(secIdx));
            }
            out.writeBytes(Bigend128.encodeUnsigned(tagToIdx.get(spec.state())));
            out.writeBytes(Bigend128.encodeUnsigned(tagToIdx.get(spec.county())));
            if (hasLoc) {
                out.writeBytes(Bigend128.encodeUnsigned(tagToIdx.get(spec.locality())));
            }
            if (hasZip) {
                out.writeBytes(Bigend128.encodeUnsigned(zipToIdx.get(spec.zip())));
            }
        }
    }

    private static void addUniqueIndex(String val, Map<String, Integer> map, List<String> list) {
        if (!map.containsKey(val)) {
            map.put(val, list.size());
            list.add(val);
        }
    }

    private static void writeSimpleStrList(ByteArrayOutputStream out, List<String> items) {
        out.writeBytes(Bigend128.encodeUnsigned(items.size()));
        for (String s : items) {
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            out.write(Math.min(255, b.length));
        }
        for (String s : items) {
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            out.write(b, 0, Math.min(255, b.length));
            out.write(0);
        }
    }

    private static byte[] buildCellShapesPointsRecord(
            CellBucket cell,
            CellEncodeScratch scratch,
            int cellEdgeCount,
            EdgeCache edgeCache) {
        LongIntOpenMap poolIndexMap = scratch.poolIndexMap;
        poolIndexMap.clear();
        // Pool slots 0..N-1 are ordered by localOrd so chunk byte-2 (idx0) matches data.binary0 localOrd.
        PrimitiveNodeTable nodes = edgeCache.nodes;
        int nodeCount = cell.nodeIndices.length;
        int poolCount = 0;
        for (int localOrd = 0; localOrd < nodeCount; localOrd++) {
            int nodeIdx = cell.nodeIndices[localOrd];
            int idx = poolCount++;
            if (idx * 2 + 1 >= scratch.poolDxDy.length) {
                scratch.poolDxDy = Arrays.copyOf(scratch.poolDxDy, scratch.poolDxDy.length << 1);
            }
            int latE5 = nodes.latE5[nodeIdx];
            int lonE5 = nodes.lonE5[nodeIdx];
            scratch.poolDxDy[idx * 2] = latE5 - cell.minLatE5;
            scratch.poolDxDy[idx * 2 + 1] = lonE5 - cell.minLonE5;
            long pk = (((long) latE5) << 32) | (lonE5 & 0xffffffffL);
            if (poolIndexMap.get(pk) < 0) {
                poolIndexMap.put(pk, idx);
            }
        }
        for (int k = 0; k < cellEdgeCount; k++) {
            List<OsmInputReader.FixedPoint> pts = edgeCache.orientedPoints(
                    scratch.cellOwnedEdges.get(k), scratch.cellSegs[k].points());
            OsmInputReader.FixedPoint pt = pts.get(pts.size() - 1);
            long pk = (((long) pt.latE5()) << 32) | (pt.lonE5() & 0xffffffffL);
            if (poolIndexMap.get(pk) < 0) {
                int idx = poolCount++;
                poolIndexMap.put(pk, idx);
                if (idx * 2 + 1 >= scratch.poolDxDy.length) {
                    scratch.poolDxDy = Arrays.copyOf(scratch.poolDxDy, scratch.poolDxDy.length << 1);
                }
                scratch.poolDxDy[idx * 2] = pt.latE5() - cell.minLatE5;
                scratch.poolDxDy[idx * 2 + 1] = pt.lonE5() - cell.minLonE5;
            }
        }
        if (poolCount == 0) {
            poolCount = 1;
            scratch.poolDxDy[0] = 0;
            scratch.poolDxDy[1] = 0;
        }

        ByteArrayOutputStream pairsOut = scratch.pairsOut;
        pairsOut.reset();
        for (int i = 0; i < poolCount; i++) {
            pairsOut.writeBytes(Bigend128.encodeUnsigned(Math.max(0, scratch.poolDxDy[i * 2])));
            pairsOut.writeBytes(Bigend128.encodeUnsigned(Math.max(0, scratch.poolDxDy[i * 2 + 1])));
        }
        byte[] pairBytes = pairsOut.toByteArray();

        ByteArrayOutputStream poolOut = scratch.poolOut;
        poolOut.reset();
        int flagByte = poolCount >= 256 ? 0 : poolCount;
        poolOut.writeBytes(Bigend128.encodeUnsigned(poolCount));
        poolOut.write(flagByte);
        poolOut.writeBytes(Bigend128.encodeUnsigned(pairBytes.length));
        poolOut.writeBytes(pairBytes);
        poolOut.writeBytes(Bigend128.encodeUnsigned(0)); // prefix_chunk_count = 0

        ByteArrayOutputStream chunksOut = scratch.chunksOut;
        chunksOut.reset();
        int k = 0;
        for (int localOrd = 0; localOrd < nodeCount; localOrd++) {
            int nodeIdx = cell.nodeIndices[localOrd];
            int hStart = edgeCache.nodeOwnedHead[nodeIdx];
            int hEnd = edgeCache.nodeOwnedHead[nodeIdx + 1];
            for (int p = hStart; p < hEnd; p++) {
                int ownIdx = p - hStart;
                int ei = edgeCache.nodeOwnedEdges[p];
                OsmInputReader.OsmRoadSegment s = scratch.cellSegs[k];
                List<OsmInputReader.FixedPoint> pts = edgeCache.orientedPoints(ei, s.points());
                OsmInputReader.FixedPoint p0 = pts.get(0);
                OsmInputReader.FixedPoint pN = pts.get(pts.size() - 1);
                int idxN = poolIndexMap.get((((long) pN.latE5()) << 32) | (pN.lonE5() & 0xffffffffL));

                chunksOut.write(0x0e);
                chunksOut.write(ownIdx & 0x7f);
                chunksOut.write(localOrd & 0xff);
                chunksOut.writeBytes(Bigend128.encodeUnsigned(scratch.edgeAttrFrameOffsets[k]));
                int interCount = Math.max(0, pts.size() - 2);
                chunksOut.writeBytes(Bigend128.encodeUnsigned(interCount));
                OsmInputReader.FixedPoint prev = p0;
                for (int i = 1; i < pts.size() - 1; i++) {
                    OsmInputReader.FixedPoint cur = pts.get(i);
                    chunksOut.writeBytes(Bigend128.encodeSigned(cur.latE5() - prev.latE5()));
                    chunksOut.writeBytes(Bigend128.encodeSigned(cur.lonE5() - prev.lonE5()));
                    prev = cur;
                }
                chunksOut.write(idxN & 0xff);
                k++;
            }
        }

        byte[] poolBytes = poolOut.toByteArray();
        byte[] chunkBytes = chunksOut.toByteArray();
        byte[] combined = new byte[poolBytes.length + chunkBytes.length];
        System.arraycopy(poolBytes, 0, combined, 0, poolBytes.length);
        System.arraycopy(chunkBytes, 0, combined, poolBytes.length, chunkBytes.length);
        return combined;
    }

    private static Map<Integer, List<TurnRestrictionCompiler.TailEntry>> compileTurnRestrictions(
            List<OsmInputReader.RawTurnRestriction> raws,
            EdgeCache edgeCache,
            Map<Long, IntList> wayToEdges) {
        if (raws.isEmpty() || wayToEdges == null) {
            return Collections.emptyMap();
        }
        List<TurnRestrictionCompiler.OsmRestriction> converted = new ArrayList<>();
        for (OsmInputReader.RawTurnRestriction r : raws) {
            if (r.viaNodeId() < 0) continue;
            IntList fromCands = wayToEdges.get(r.fromWayId());
            IntList toCands = wayToEdges.get(r.toWayId());
            if (fromCands == null || toCands == null) continue;

            TurnRestrictionCompiler.EdgeLeg fromLeg = findConnectingLeg(fromCands, r.viaNodeId(), edgeCache, false);
            TurnRestrictionCompiler.EdgeLeg toLeg = findConnectingLeg(toCands, r.viaNodeId(), edgeCache, true);
            if (fromLeg == null || toLeg == null) continue;

            converted.add(new TurnRestrictionCompiler.OsmRestriction(
                    r.restrictionTag(),
                    fromLeg,
                    List.of(),
                    List.of(toLeg),
                    r.restrictionTag().startsWith("only_") ? toLeg : null,
                    null,
                    null,
                    false));
        }
        return TurnRestrictionCompiler.compile(converted);
    }

    private static TurnRestrictionCompiler.EdgeLeg findConnectingLeg(
            IntList edgeIds,
            long viaNodeId,
            EdgeCache edgeCache,
            boolean isTo) {
        long[] nodeIds = edgeCache.nodes.nodeIds;
        for (int i = 0; i < edgeIds.size(); i++) {
            int ei = edgeIds.get(i);
            long sId = nodeIds[edgeCache.startNodeIdx[ei]];
            long eId = nodeIds[edgeCache.endNodeIdx[ei]];
            if (isTo) {
                if (sId == viaNodeId) return new TurnRestrictionCompiler.EdgeLeg(ei, true);
                if (eId == viaNodeId) return new TurnRestrictionCompiler.EdgeLeg(ei, false);
            } else {
                if (eId == viaNodeId) return new TurnRestrictionCompiler.EdgeLeg(ei, true);
                if (sId == viaNodeId) return new TurnRestrictionCompiler.EdgeLeg(ei, false);
            }
        }
        return null;
    }

    private static int bearing7(OsmInputReader.FixedPoint from, OsmInputReader.FixedPoint to) {
        double dy = to.latE5() - from.latE5();
        double dx = (to.lonE5() - from.lonE5()) * Math.cos(Math.toRadians(from.latE5() / 100_000.0));
        double angle = Math.toDegrees(Math.atan2(dx, dy));
        if (angle < 0) angle += 360.0;
        return Math.min(127, (int) Math.round(angle * 128.0 / 360.0)) & 0x7f;
    }

    private static byte[] serializeTables(LmoreTables kt) throws IOException {
        ByteBuffer buf = ByteBuffer.allocate(65_536);
        try (io.kaitai.struct.ByteBufferKaitaiStream stream = new io.kaitai.struct.ByteBufferKaitaiStream(buf)) {
            kt._write(stream);
            int len = (int) stream.pos();
            buf.flip();
            byte[] out = new byte[len];
            buf.get(out);
            return out;
        }
    }

    /** Computes level-0 distance_budget in 100 m units (1 km floor so CH climbs promptly). */
    private static long computeLevel0Budget(long maxEdgeMetres) {
        return Math.max(10L, (maxEdgeMetres + 99) / 100L);
    }

    private static byte[] zlibCompress(byte[] raw) {
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
        deflater.setInput(raw);
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length);
        byte[] buf = new byte[4096];
        while (!deflater.finished()) {
            int n = deflater.deflate(buf);
            out.write(buf, 0, n);
        }
        deflater.end();
        return out.toByteArray();
    }
}
