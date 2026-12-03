package org.opensyncmaps.compiler.osm;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.ref.Cleaner;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKBReader;
import org.locationtech.jts.io.WKBWriter;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.rocksdb.ColumnFamilyDescriptor;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.ColumnFamilyOptions;
import org.rocksdb.DBOptions;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.RocksIterator;
import org.rocksdb.WriteBatch;
import org.rocksdb.WriteOptions;

/**
 * RocksDB-backed disk spill store for intermediate and output OSM dataset collections
 * ({@code routableWays}, {@code relationWayPolylines}, {@code minimapFeatures},
 * {@code roadSegments}, {@code turnRestrictions}, {@code pois}, and {@code addressPoints})
 * so country- and planet-scale PBF ingestion does not retain giant lists/maps on the JVM heap.
 */
public final class RocksDbOsmSpillStore implements Closeable {
    static {
        RocksDB.loadLibrary();
    }

    private static final Cleaner CURSOR_CLEANER = Cleaner.create();
    private static final int BATCH_FLUSH_THRESHOLD = 16_384;
    private static final int BATCH_FLUSH_BYTES = 16 * 1024 * 1024;
    private static final int READ_WINDOW_SIZE = 256;
    private static final int DEFAULT_LRU_CAPACITY = 2_048;
    private static final byte GEOM_POINT_E5 = 1;
    private static final byte GEOM_LINE_E5 = 2;
    private static final byte GEOM_POLY_E5 = 3;
    private static final byte GEOM_WKB = 127;

    private static final byte[] CF_DEFAULT = RocksDB.DEFAULT_COLUMN_FAMILY;
    private static final byte[] CF_ROUTABLE_WAYS = "routable_ways".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_REL_WAY_POLYLINES = "rel_way_polylines".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_MINIMAP_FEATURES = "minimap_features".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_MINIMAP_AREA_WAYS = "minimap_area_ways".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_ROAD_SEGMENTS = "road_segments".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_TURN_RESTRICTIONS = "turn_restrictions".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_POIS = "pois".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_ADDRESS_POINTS = "address_points".getBytes(StandardCharsets.UTF_8);

    public record RoutableWayRecord(
            long id,
            long[] nodeIds,
            List<OsmInputReader.FixedPoint> points,
            Map<String, String> tags) {
        public RoutableWayRecord(long id, long[] nodeIds, Map<String, String> tags) {
            this(id, nodeIds, null, tags);
        }
    }

    public interface SpillCursor<T> extends Iterator<T>, AutoCloseable {
        @Override
        void close();
    }

    private final Path dbDir;
    private final boolean deleteOnClose;
    private final DBOptions dbOptions;
    private final ColumnFamilyOptions cfOptions;
    private final WriteOptions writeOptions;
    private final RocksDB db;
    private final ColumnFamilyHandle defaultCf;
    private final ColumnFamilyHandle routableWaysCf;
    private final ColumnFamilyHandle relPolylinesCf;
    private final ColumnFamilyHandle minimapFeaturesCf;
    private final ColumnFamilyHandle minimapAreaWaysCf;
    private final ColumnFamilyHandle roadSegmentsCf;
    private final ColumnFamilyHandle turnRestrictionsCf;
    private final ColumnFamilyHandle poisCf;
    private final ColumnFamilyHandle addressPointsCf;

    private final SpilledList<OsmInputReader.OsmRoadSegment> roadSegments;
    private final SpilledList<OsmInputReader.RawTurnRestriction> turnRestrictions;
    private final SpilledList<OsmInputReader.OsmPoiNode> pois;
    private final SpilledList<OsmInputReader.OsmAddressPoint> addressPoints;
    private final Set<RocksIterator> activeIterators = Collections.newSetFromMap(new IdentityHashMap<>());

    private final WriteBatch batch;
    private int pendingWrites;
    private int pendingBytes;

    private long routableWaySeq;
    private long relPolylineCount;
    private long minimapSeq;
    private long minimapLiveCount;
    private boolean minimapHasGaps;
    private final Object[] minimapWindow = new Object[READ_WINDOW_SIZE];
    private long minimapWindowStart;
    private int minimapWindowLen;
    private byte[] minimapWindowLastKey;
    private boolean closed;

    private RocksDbOsmSpillStore(Path dbDir, boolean deleteOnClose) {
        this.dbDir = dbDir;
        this.deleteOnClose = deleteOnClose;
        this.dbOptions = new DBOptions()
                .setCreateIfMissing(true)
                .setCreateMissingColumnFamilies(true);
        this.cfOptions = new ColumnFamilyOptions();
        this.writeOptions = new WriteOptions().setDisableWAL(true).setSync(false);
        this.batch = new WriteBatch();

        List<ColumnFamilyDescriptor> descriptors = List.of(
                new ColumnFamilyDescriptor(CF_DEFAULT, cfOptions),
                new ColumnFamilyDescriptor(CF_ROUTABLE_WAYS, cfOptions),
                new ColumnFamilyDescriptor(CF_REL_WAY_POLYLINES, cfOptions),
                new ColumnFamilyDescriptor(CF_MINIMAP_FEATURES, cfOptions),
                new ColumnFamilyDescriptor(CF_MINIMAP_AREA_WAYS, cfOptions),
                new ColumnFamilyDescriptor(CF_ROAD_SEGMENTS, cfOptions),
                new ColumnFamilyDescriptor(CF_TURN_RESTRICTIONS, cfOptions),
                new ColumnFamilyDescriptor(CF_POIS, cfOptions),
                new ColumnFamilyDescriptor(CF_ADDRESS_POINTS, cfOptions));
        List<ColumnFamilyHandle> handles = new ArrayList<>(descriptors.size());
        try {
            Files.createDirectories(dbDir);
            this.db = RocksDB.open(dbOptions, dbDir.toAbsolutePath().toString(), descriptors, handles);
            this.defaultCf = handles.get(0);
            this.routableWaysCf = handles.get(1);
            this.relPolylinesCf = handles.get(2);
            this.minimapFeaturesCf = handles.get(3);
            this.minimapAreaWaysCf = handles.get(4);
            this.roadSegmentsCf = handles.get(5);
            this.turnRestrictionsCf = handles.get(6);
            this.poisCf = handles.get(7);
            this.addressPointsCf = handles.get(8);
        } catch (RocksDBException | IOException e) {
            for (ColumnFamilyHandle h : handles) {
                h.close();
            }
            batch.close();
            writeOptions.close();
            cfOptions.close();
            dbOptions.close();
            throw new IllegalStateException("Failed to open RocksDbOsmSpillStore at " + dbDir, e);
        }
        this.roadSegments = new SpilledList<>(
                roadSegmentsCf,
                RocksDbOsmSpillStore::encodeRoadSegment,
                RocksDbOsmSpillStore::decodeRoadSegment,
                READ_WINDOW_SIZE,
                DEFAULT_LRU_CAPACITY);
        this.turnRestrictions = new SpilledList<>(
                turnRestrictionsCf,
                RocksDbOsmSpillStore::encodeTurnRestriction,
                RocksDbOsmSpillStore::decodeTurnRestriction,
                READ_WINDOW_SIZE,
                DEFAULT_LRU_CAPACITY);
        this.pois = new SpilledList<>(
                poisCf,
                RocksDbOsmSpillStore::encodePoi,
                RocksDbOsmSpillStore::decodePoi,
                READ_WINDOW_SIZE,
                DEFAULT_LRU_CAPACITY);
        this.addressPoints = new SpilledList<>(
                addressPointsCf,
                RocksDbOsmSpillStore::encodeAddressPoint,
                RocksDbOsmSpillStore::decodeAddressPoint,
                READ_WINDOW_SIZE,
                DEFAULT_LRU_CAPACITY);
    }

    public static RocksDbOsmSpillStore openTemp(String prefix) throws IOException {
        Path dir = Files.createTempDirectory(prefix);
        return new RocksDbOsmSpillStore(dir, true);
    }

    public static RocksDbOsmSpillStore openAt(Path dir, boolean deleteOnClose) {
        return new RocksDbOsmSpillStore(dir, deleteOnClose);
    }

    public Path dbDir() {
        return dbDir;
    }

    // --- Routable ways ---

    public void putRoutableWay(long wayId, long[] nodeIds, Map<String, String> tags) {
        putRoutableWay(wayId, nodeIds, null, tags);
    }

    public void putRoutableWay(
            long wayId,
            long[] nodeIds,
            List<OsmInputReader.FixedPoint> points,
            Map<String, String> tags) {
        byte[] key = keyBe64(routableWaySeq++);
        byte[] val = encodeRoutableWay(wayId, nodeIds, points, tags);
        batchPut(routableWaysCf, key, val);
    }

    public long routableWayCount() {
        return routableWaySeq;
    }

    public SpillCursor<RoutableWayRecord> iterateRoutableWays() {
        flush();
        return openCursor(routableWaysCf, (k, v) -> decodeRoutableWay(v));
    }

    public void forEachRoutableWay(Consumer<RoutableWayRecord> consumer) {
        try (SpillCursor<RoutableWayRecord> cursor = iterateRoutableWays()) {
            while (cursor.hasNext()) {
                consumer.accept(cursor.next());
            }
        }
    }

    // --- Relation way polylines ---

    public void putRelationWayPolyline(long wayId, List<OsmInputReader.FixedPoint> points) {
        byte[] key = keyBe64(wayId);
        byte[] val = encodeFixedPoints(points);
        batchPut(relPolylinesCf, key, val);
        relPolylineCount++;
    }

    public List<OsmInputReader.FixedPoint> getRelationWayPolyline(long wayId) {
        flush();
        try {
            byte[] val = db.get(relPolylinesCf, keyBe64(wayId));
            return val == null ? null : decodeFixedPoints(val);
        } catch (RocksDBException e) {
            throw new IllegalStateException("Failed reading relation polyline for way " + wayId, e);
        }
    }

    public long relationWayPolylineCount() {
        return relPolylineCount;
    }

    // --- Minimap features ---

    public void addMinimapFeature(OsmInputReader.MinimapFeature feature) {
        long seq = minimapSeq++;
        byte[] key = keyBe64(seq);
        byte[] val = encodeMinimapFeature(feature);
        batchPut(minimapFeaturesCf, key, val);
        minimapLiveCount++;
        resetMinimapWindow();

        if (feature.kind() == 'A' && feature.source() != null && feature.source().startsWith("way/")) {
            long wayId = Long.parseLong(feature.source().substring(4));
            batchPut(minimapAreaWaysCf, keyBe128(wayId, seq), new byte[0]);
        }
    }

    public long minimapFeatureCount() {
        return minimapLiveCount;
    }

    public OsmInputReader.MinimapFeature getMinimapFeature(long index) {
        if (index < 0 || index >= minimapLiveCount) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + minimapLiveCount);
        }
        if (index >= minimapWindowStart && index < minimapWindowStart + minimapWindowLen) {
            return (OsmInputReader.MinimapFeature) minimapWindow[(int) (index - minimapWindowStart)];
        }
        if (pendingWrites > 0) {
            flush();
        }
        if (!minimapHasGaps) {
            if (index == 0 || index == minimapWindowStart + minimapWindowLen) {
                try (RocksIterator it = db.newIterator(minimapFeaturesCf)) {
                    it.seek(keyBe64(index));
                    return fillMinimapWindow(it, index);
                }
            }
            try {
                byte[] val = db.get(minimapFeaturesCf, keyBe64(index));
                if (val == null) {
                    throw new NoSuchElementException("Missing minimap feature at key " + index);
                }
                return decodeMinimapFeature(val);
            } catch (RocksDBException e) {
                throw new IllegalStateException("Failed reading minimap feature " + index, e);
            }
        }
        try (RocksIterator it = db.newIterator(minimapFeaturesCf)) {
            if (minimapWindowLen > 0 && index == minimapWindowStart + minimapWindowLen && minimapWindowLastKey != null) {
                it.seek(minimapWindowLastKey);
                if (it.isValid() && Arrays.equals(it.key(), minimapWindowLastKey)) {
                    it.next();
                    return fillMinimapWindow(it, index);
                }
            }
            it.seekToFirst();
            long pos = 0;
            while (it.isValid() && pos < index) {
                pos++;
                it.next();
            }
            if (!it.isValid()) {
                throw new IndexOutOfBoundsException("Index " + index + " out of bounds");
            }
            return fillMinimapWindow(it, index);
        }
    }

    private OsmInputReader.MinimapFeature fillMinimapWindow(RocksIterator it, long startIndex) {
        int filled = 0;
        byte[] lastKey = null;
        while (it.isValid() && filled < minimapWindow.length) {
            lastKey = it.key();
            minimapWindow[filled++] = decodeMinimapFeature(it.value());
            it.next();
        }
        for (int i = filled; i < minimapWindowLen; i++) {
            minimapWindow[i] = null;
        }
        if (filled == 0) {
            minimapWindowStart = 0;
            minimapWindowLen = 0;
            minimapWindowLastKey = null;
            throw new NoSuchElementException("Missing minimap feature at index " + startIndex);
        }
        minimapWindowStart = startIndex;
        minimapWindowLen = filled;
        minimapWindowLastKey = lastKey;
        return (OsmInputReader.MinimapFeature) minimapWindow[0];
    }

    private void resetMinimapWindow() {
        if (minimapWindowLen > 0) {
            Arrays.fill(minimapWindow, 0, minimapWindowLen, null);
        }
        minimapWindowStart = 0;
        minimapWindowLen = 0;
        minimapWindowLastKey = null;
    }

    /**
     * Removes all {@code 'A'} minimap features originating from {@code way/<id>} in {@code usedWayIds}.
     *
     * @return number of deleted feature records
     */
    public int removeMinimapAreaWays(Set<Long> usedWayIds) {
        if (usedWayIds == null || usedWayIds.isEmpty()) {
            return 0;
        }
        flush();
        int deleted = 0;
        try (WriteBatch delBatch = new WriteBatch();
             RocksIterator it = db.newIterator(minimapAreaWaysCf)) {
            for (long wayId : usedWayIds) {
                byte[] prefix = keyBe64(wayId);
                it.seek(prefix);
                while (it.isValid()) {
                    byte[] idxKey = it.key();
                    if (idxKey.length != 16 || !Arrays.equals(idxKey, 0, 8, prefix, 0, 8)) {
                        break;
                    }
                    byte[] featKey = Arrays.copyOfRange(idxKey, 8, 16);
                    delBatch.delete(minimapFeaturesCf, featKey);
                    delBatch.delete(minimapAreaWaysCf, idxKey);
                    deleted++;
                    it.next();
                }
            }
            if (deleted > 0) {
                db.write(writeOptions, delBatch);
                minimapLiveCount = Math.max(0, minimapLiveCount - deleted);
                minimapHasGaps = true;
                resetMinimapWindow();
            }
        } catch (RocksDBException e) {
            throw new IllegalStateException("Failed deleting used minimap area ways", e);
        }
        return deleted;
    }

    /**
     * Drops intermediate {@code routable_ways} and {@code rel_way_polylines} data once
     * road segment construction and multipolygon relation assembly have completed.
     */
    public void clearIntermediateCollections() {
        flush();
        byte[] maxKey = new byte[]{(byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff};
        byte[] minKey = new byte[8];
        try {
            db.deleteRange(routableWaysCf, writeOptions, minKey, maxKey);
            db.deleteRange(relPolylinesCf, writeOptions, minKey, maxKey);
            db.deleteRange(minimapAreaWaysCf, writeOptions, new byte[16], new byte[]{
                    (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                    (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                    (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                    (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff});
        } catch (RocksDBException e) {
            throw new IllegalStateException("Failed clearing intermediate spill collections", e);
        }
    }

    public SpillCursor<OsmInputReader.MinimapFeature> iterateMinimapFeatures() {
        flush();
        return openCursor(minimapFeaturesCf, (k, v) -> decodeMinimapFeature(v));
    }

    /**
     * Returns a {@link List} facade backed directly by this spill store so callers can iterate
     * or query size without materializing all features in heap memory.
     */
    public List<OsmInputReader.MinimapFeature> asMinimapFeatureList() {
        return new SpilledMinimapFeatureList();
    }

    // --- Road segments ---

    public void addRoadSegment(OsmInputReader.OsmRoadSegment segment) {
        roadSegments.add(segment);
    }

    public long roadSegmentCount() {
        return roadSegments.longSize();
    }

    public OsmInputReader.OsmRoadSegment getRoadSegment(long index) {
        return roadSegments.getLong(index);
    }

    public SpillCursor<OsmInputReader.OsmRoadSegment> iterateRoadSegments() {
        return roadSegments.openCursor();
    }

    public List<OsmInputReader.OsmRoadSegment> asRoadSegmentList() {
        return roadSegments;
    }

    // --- Turn restrictions ---

    public void addTurnRestriction(OsmInputReader.RawTurnRestriction restriction) {
        turnRestrictions.add(restriction);
    }

    public long turnRestrictionCount() {
        return turnRestrictions.longSize();
    }

    public OsmInputReader.RawTurnRestriction getTurnRestriction(long index) {
        return turnRestrictions.getLong(index);
    }

    public SpillCursor<OsmInputReader.RawTurnRestriction> iterateTurnRestrictions() {
        return turnRestrictions.openCursor();
    }

    public List<OsmInputReader.RawTurnRestriction> asTurnRestrictionList() {
        return turnRestrictions;
    }

    // --- POIs ---

    public void addPoi(OsmInputReader.OsmPoiNode poi) {
        pois.add(poi);
    }

    public long poiCount() {
        return pois.longSize();
    }

    public OsmInputReader.OsmPoiNode getPoi(long index) {
        return pois.getLong(index);
    }

    public SpillCursor<OsmInputReader.OsmPoiNode> iteratePois() {
        return pois.openCursor();
    }

    public List<OsmInputReader.OsmPoiNode> asPoiList() {
        return pois;
    }

    // --- Address points ---

    public void addAddressPoint(OsmInputReader.OsmAddressPoint addressPoint) {
        addressPoints.add(addressPoint);
    }

    public long addressPointCount() {
        return addressPoints.longSize();
    }

    public OsmInputReader.OsmAddressPoint getAddressPoint(long index) {
        return addressPoints.getLong(index);
    }

    public SpillCursor<OsmInputReader.OsmAddressPoint> iterateAddressPoints() {
        return addressPoints.openCursor();
    }

    public List<OsmInputReader.OsmAddressPoint> asAddressPointList() {
        return addressPoints;
    }

    public void clearMinimapCache() {
        flush();
        byte[] maxKey = new byte[]{(byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff,
                (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff};
        try {
            db.deleteRange(minimapFeaturesCf, writeOptions, new byte[8], maxKey);
        } catch (RocksDBException e) {
            throw new IllegalStateException("Failed clearing minimap spill CF", e);
        }
    }

    public void clearRoadSegmentsCache() {
        roadSegments.clearCache();
    }

    public void clearPoisCache() {
        pois.clearCache();
    }

    public void flush() {
        if (pendingWrites == 0) {
            return;
        }
        try {
            db.write(writeOptions, batch);
            batch.clear();
            pendingWrites = 0;
            pendingBytes = 0;
        } catch (RocksDBException e) {
            throw new IllegalStateException("RocksDB spill flush failed", e);
        }
    }

    @Override
    public void close() {
        synchronized (activeIterators) {
            if (closed) {
                return;
            }
        }
        try {
            if (pendingWrites > 0) {
                flush();
            }
        } finally {
            List<RocksIterator> toClose;
            synchronized (activeIterators) {
                if (closed) {
                    return;
                }
                closed = true;
                toClose = new ArrayList<>(activeIterators);
                activeIterators.clear();
            }
            for (RocksIterator it : toClose) {
                it.close();
            }
            roadSegments.clearCache();
            turnRestrictions.clearCache();
            pois.clearCache();
            addressPoints.clearCache();
            batch.close();
            writeOptions.close();
            defaultCf.close();
            routableWaysCf.close();
            relPolylinesCf.close();
            minimapFeaturesCf.close();
            minimapAreaWaysCf.close();
            roadSegmentsCf.close();
            turnRestrictionsCf.close();
            poisCf.close();
            addressPointsCf.close();
            db.close();
            cfOptions.close();
            dbOptions.close();
            if (deleteOnClose) {
                deleteRecursively(dbDir);
            }
        }
    }

    private void batchPut(ColumnFamilyHandle cf, byte[] key, byte[] val) {
        try {
            batch.put(cf, key, val);
            pendingWrites++;
            pendingBytes += key.length + val.length;
            if (pendingWrites >= BATCH_FLUSH_THRESHOLD || pendingBytes >= BATCH_FLUSH_BYTES) {
                flush();
            }
        } catch (RocksDBException e) {
            throw new IllegalStateException("RocksDB spill batch put failed", e);
        }
    }

    private <T> SpillCursor<T> openCursor(ColumnFamilyHandle cf, EntryDecoder<T> decoder) {
        RocksIterator it = db.newIterator(cf);
        it.seekToFirst();
        if (!it.isValid()) {
            it.close();
            return new EmptyCursor<>();
        }
        synchronized (activeIterators) {
            if (closed) {
                it.close();
                throw new IllegalStateException("RocksDbOsmSpillStore is already closed");
            }
            activeIterators.add(it);
        }
        RocksCursor<T> cursor = new RocksCursor<>(it, decoder, this::closeIteratorSafely);
        CURSOR_CLEANER.register(cursor, () -> closeIteratorSafely(it));
        return cursor;
    }

    private void closeIteratorSafely(RocksIterator it) {
        synchronized (activeIterators) {
            if (closed || !activeIterators.remove(it)) {
                return;
            }
        }
        it.close();
    }

    private static byte[] keyBe64(long v) {
        // Flip sign bit so signed longs sort in numeric unsigned byte order if needed;
        // sequence IDs are >= 0 so big-endian already sorts ascending.
        return ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(v).array();
    }

    private static long decodeKeyBe64(byte[] k) {
        return ((k[0] & 0xFFL) << 56)
                | ((k[1] & 0xFFL) << 48)
                | ((k[2] & 0xFFL) << 40)
                | ((k[3] & 0xFFL) << 32)
                | ((k[4] & 0xFFL) << 24)
                | ((k[5] & 0xFFL) << 16)
                | ((k[6] & 0xFFL) << 8)
                | (k[7] & 0xFFL);
    }

    private static byte[] keyBe128(long hi, long lo) {
        return ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN).putLong(hi).putLong(lo).array();
    }

    private static byte[] encodeRoutableWay(
            long wayId,
            long[] nodeIds,
            List<OsmInputReader.FixedPoint> points,
            Map<String, String> tags) {
        try {
            int ptBytes = points != null ? (5 + points.size() * 8) : 1;
            ByteArrayOutputStream baos = new ByteArrayOutputStream(128 + nodeIds.length * 8 + ptBytes);
            DataOutputStream dos = new DataOutputStream(baos);
            dos.writeLong(wayId);
            dos.writeInt(nodeIds.length);
            for (long nid : nodeIds) {
                dos.writeLong(nid);
            }
            if (points == null) {
                dos.writeBoolean(false);
            } else {
                dos.writeBoolean(true);
                dos.writeInt(points.size());
                for (OsmInputReader.FixedPoint fp : points) {
                    dos.writeInt(fp.latE5());
                    dos.writeInt(fp.lonE5());
                }
            }
            if (tags == null || tags.isEmpty()) {
                dos.writeInt(0);
            } else {
                dos.writeInt(tags.size());
                for (Map.Entry<String, String> e : tags.entrySet()) {
                    writeString(dos, e.getKey());
                    writeString(dos, e.getValue());
                }
            }
            dos.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static RoutableWayRecord decodeRoutableWay(byte[] bytes) {
        try {
            DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes));
            long wayId = dis.readLong();
            int n = dis.readInt();
            long[] nodeIds = new long[n];
            for (int i = 0; i < n; i++) {
                nodeIds[i] = dis.readLong();
            }
            List<OsmInputReader.FixedPoint> points = null;
            if (dis.readBoolean()) {
                int pn = dis.readInt();
                points = new ArrayList<>(pn);
                for (int i = 0; i < pn; i++) {
                    points.add(new OsmInputReader.FixedPoint(dis.readInt(), dis.readInt()));
                }
            }
            int tagCount = dis.readInt();
            Map<String, String> tags;
            if (tagCount == 0) {
                tags = Collections.emptyMap();
            } else {
                tags = new HashMap<>(tagCount * 2);
                for (int i = 0; i < tagCount; i++) {
                    String k = readString(dis);
                    String v = readString(dis);
                    tags.put(k, v);
                }
            }
            return new RoutableWayRecord(wayId, nodeIds, points, tags);
        } catch (IOException e) {
            throw new IllegalStateException("Corrupt RoutableWayRecord in RocksDB spill", e);
        }
    }

    private static byte[] encodeFixedPoints(List<OsmInputReader.FixedPoint> pts) {
        ByteBuffer buf = ByteBuffer.allocate(4 + pts.size() * 8).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(pts.size());
        for (OsmInputReader.FixedPoint fp : pts) {
            buf.putInt(fp.latE5());
            buf.putInt(fp.lonE5());
        }
        return buf.array();
    }

    private static List<OsmInputReader.FixedPoint> decodeFixedPoints(byte[] bytes) {
        ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int n = buf.getInt();
        List<OsmInputReader.FixedPoint> pts = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            pts.add(new OsmInputReader.FixedPoint(buf.getInt(), buf.getInt()));
        }
        return pts;
    }

    private static byte[] encodeMinimapFeature(OsmInputReader.MinimapFeature f) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream(128);
            DataOutputStream dos = new DataOutputStream(baos);
            writeString(dos, f.source());
            dos.writeChar(f.kind());
            dos.writeInt(f.style());
            writeString(dos, f.name());
            writeString(dos, f.highway());
            writeString(dos, f.nameSource());
            writeString(dos, f.service());
            writeGeometry(dos, f.geometry());
            dos.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static OsmInputReader.MinimapFeature decodeMinimapFeature(byte[] bytes) {
        try {
            DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes));
            String source = readString(dis);
            char kind = dis.readChar();
            int style = dis.readInt();
            String name = readString(dis);
            String highway = readString(dis);
            String nameSource = readString(dis);
            String service = readString(dis);
            Geometry geom = readGeometry(dis);
            return new OsmInputReader.MinimapFeature(
                    source, kind, style, geom, name, highway, nameSource, service);
        } catch (IOException e) {
            throw new IllegalStateException("Corrupt MinimapFeature in RocksDB spill", e);
        }
    }

    private static void writeGeometry(DataOutputStream dos, Geometry g) throws IOException {
        if (g instanceof Point pt && isIntE5(pt.getCoordinate())) {
            dos.writeByte(GEOM_POINT_E5);
            dos.writeInt((int) Math.round(pt.getX()));
            dos.writeInt((int) Math.round(pt.getY()));
        } else if (g instanceof LineString ls && allIntE5(ls.getCoordinates())) {
            dos.writeByte(GEOM_LINE_E5);
            writeCoordSeqE5(dos, ls.getCoordinates());
        } else if (g instanceof Polygon poly && allPolygonIntE5(poly)) {
            dos.writeByte(GEOM_POLY_E5);
            writeCoordSeqE5(dos, poly.getExteriorRing().getCoordinates());
            int holes = poly.getNumInteriorRing();
            dos.writeInt(holes);
            for (int i = 0; i < holes; i++) {
                writeCoordSeqE5(dos, poly.getInteriorRingN(i).getCoordinates());
            }
        } else {
            dos.writeByte(GEOM_WKB);
            byte[] wkb = new WKBWriter().write(g);
            dos.writeInt(wkb.length);
            dos.write(wkb);
        }
    }

    private static Geometry readGeometry(DataInputStream dis) throws IOException {
        byte tag = dis.readByte();
        return switch (tag) {
            case GEOM_POINT_E5 -> GeoJsonRegion.GEOMETRY_FACTORY.createPoint(
                    new Coordinate(dis.readInt(), dis.readInt()));
            case GEOM_LINE_E5 -> GeoJsonRegion.GEOMETRY_FACTORY.createLineString(readCoordSeqE5(dis));
            case GEOM_POLY_E5 -> {
                LinearRing shell = GeoJsonRegion.GEOMETRY_FACTORY.createLinearRing(readCoordSeqE5(dis));
                int holeCount = dis.readInt();
                LinearRing[] holes = new LinearRing[holeCount];
                for (int i = 0; i < holeCount; i++) {
                    holes[i] = GeoJsonRegion.GEOMETRY_FACTORY.createLinearRing(readCoordSeqE5(dis));
                }
                yield GeoJsonRegion.GEOMETRY_FACTORY.createPolygon(shell, holes);
            }
            case GEOM_WKB -> {
                int len = dis.readInt();
                byte[] wkb = dis.readNBytes(len);
                try {
                    yield new WKBReader(GeoJsonRegion.GEOMETRY_FACTORY).read(wkb);
                } catch (ParseException e) {
                    throw new IOException("Invalid WKB geometry in spill store", e);
                }
            }
            default -> throw new IOException("Unknown geometry encoding tag: " + tag);
        };
    }

    private static boolean allPolygonIntE5(Polygon poly) {
        if (!allIntE5(poly.getExteriorRing().getCoordinates())) {
            return false;
        }
        for (int i = 0; i < poly.getNumInteriorRing(); i++) {
            if (!allIntE5(poly.getInteriorRingN(i).getCoordinates())) {
                return false;
            }
        }
        return true;
    }

    private static boolean allIntE5(Coordinate[] coords) {
        for (Coordinate c : coords) {
            if (!isIntE5(c)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isIntE5(Coordinate c) {
        return c != null
                && Double.isFinite(c.x) && Double.isFinite(c.y)
                && c.x == Math.rint(c.x) && c.y == Math.rint(c.y)
                && c.x >= Integer.MIN_VALUE && c.x <= Integer.MAX_VALUE
                && c.y >= Integer.MIN_VALUE && c.y <= Integer.MAX_VALUE;
    }

    private static void writeCoordSeqE5(DataOutputStream dos, Coordinate[] coords) throws IOException {
        dos.writeInt(coords.length);
        for (Coordinate c : coords) {
            dos.writeInt((int) Math.round(c.x));
            dos.writeInt((int) Math.round(c.y));
        }
    }

    private static Coordinate[] readCoordSeqE5(DataInputStream dis) throws IOException {
        int n = dis.readInt();
        Coordinate[] coords = new Coordinate[n];
        for (int i = 0; i < n; i++) {
            coords[i] = new Coordinate(dis.readInt(), dis.readInt());
        }
        return coords;
    }

    private static void writeString(DataOutputStream dos, String s) throws IOException {
        if (s == null || s.isEmpty()) {
            dos.writeInt(0);
            return;
        }
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        dos.writeInt(b.length);
        dos.write(b);
    }

    private static String readString(DataInputStream dis) throws IOException {
        int len = dis.readInt();
        if (len == 0) {
            return "";
        }
        return new String(dis.readNBytes(len), StandardCharsets.UTF_8);
    }

    private static byte[] encodeRoadSegment(OsmInputReader.OsmRoadSegment s) {
        List<OsmInputReader.FixedPoint> pts = s.points();
        List<String> houseNums = s.houseNumbers();
        RoutingSemantics.RoadAttributes ra = s.routingAttributes();
        int ptBytes = pts == null ? 0 : pts.size() * 8;
        LeWriter w = new LeWriter(96 + ptBytes);
        w.writeLongLe(s.osmWayId());
        w.writeIntLe(s.segmentIndex());
        w.writeLongLe(s.startNodeId());
        w.writeLongLe(s.endNodeId());
        w.writeIntLe(s.lengthMetres());
        w.writeIntLe(s.maxSpeedKph());

        boolean compactRa = ra != null
                && ra.roadType() >= 0 && ra.roadType() <= 255
                && ra.subType() >= 0 && ra.subType() <= 255
                && ra.speedCategory() >= 0 && ra.speedCategory() <= 255
                && ra.priority() >= 0 && ra.priority() <= 255;
        int flags = (s.oneWayForward() ? 0x01 : 0)
                | (s.oneWayBackward() ? 0x02 : 0)
                | (s.roundabout() ? 0x04 : 0)
                | (ra != null ? 0x08 : 0)
                | (ra != null && ra.roundabout() ? 0x10 : 0)
                | (compactRa ? 0x20 : 0);
        w.writeByte(flags);
        if (ra != null) {
            if (compactRa) {
                w.writeByte(ra.roadType());
                w.writeByte(ra.subType());
                w.writeByte(ra.speedCategory());
                w.writeByte(ra.priority());
            } else {
                w.writeIntLe(ra.roadType());
                w.writeIntLe(ra.subType());
                w.writeIntLe(ra.speedCategory());
                w.writeIntLe(ra.priority());
            }
        }

        if (pts == null) {
            w.writeIntLe(-1);
        } else {
            w.writeIntLe(pts.size());
            for (OsmInputReader.FixedPoint fp : pts) {
                w.writeIntLe(fp.latE5());
                w.writeIntLe(fp.lonE5());
            }
        }

        w.writeString(s.highway());
        w.writeString(s.name());
        w.writeString(s.ref());
        w.writeString(s.city());
        w.writeString(s.state());
        w.writeString(s.county());
        w.writeString(s.country());
        w.writeString(s.postcode());

        if (houseNums == null) {
            w.writeIntLe(-1);
        } else {
            w.writeIntLe(houseNums.size());
            for (String hn : houseNums) {
                w.writeString(hn);
            }
        }
        return w.toByteArray();
    }

    private static OsmInputReader.OsmRoadSegment decodeRoadSegment(byte[] bytes) {
        LeReader r = new LeReader(bytes);
        long osmWayId = r.readLongLe();
        int segmentIndex = r.readIntLe();
        long startNodeId = r.readLongLe();
        long endNodeId = r.readLongLe();
        int lengthMetres = r.readIntLe();
        int maxSpeedKph = r.readIntLe();

        int flags = r.readByte();
        boolean oneWayForward = (flags & 0x01) != 0;
        boolean oneWayBackward = (flags & 0x02) != 0;
        boolean roundabout = (flags & 0x04) != 0;
        RoutingSemantics.RoadAttributes ra = null;
        if ((flags & 0x08) != 0) {
            boolean raRoundabout = (flags & 0x10) != 0;
            if ((flags & 0x20) != 0) {
                ra = new RoutingSemantics.RoadAttributes(
                        r.readByte(), r.readByte(), r.readByte(), r.readByte(), raRoundabout);
            } else {
                ra = new RoutingSemantics.RoadAttributes(
                        r.readIntLe(), r.readIntLe(), r.readIntLe(), r.readIntLe(), raRoundabout);
            }
        }

        int ptCount = r.readIntLe();
        List<OsmInputReader.FixedPoint> pts;
        if (ptCount < 0) {
            pts = null;
        } else if (ptCount == 0) {
            pts = List.of();
        } else {
            List<OsmInputReader.FixedPoint> list = new ArrayList<>(ptCount);
            for (int i = 0; i < ptCount; i++) {
                list.add(new OsmInputReader.FixedPoint(r.readIntLe(), r.readIntLe()));
            }
            pts = list;
        }

        String highway = r.readString();
        String name = r.readString();
        String ref = r.readString();
        String city = r.readString();
        String state = r.readString();
        String county = r.readString();
        String country = r.readString();
        String postcode = r.readString();

        int hnCount = r.readIntLe();
        List<String> houseNumbers;
        if (hnCount < 0) {
            houseNumbers = null;
        } else if (hnCount == 0) {
            houseNumbers = List.of();
        } else if (hnCount == 1) {
            houseNumbers = Collections.singletonList(r.readString());
        } else {
            List<String> list = new ArrayList<>(hnCount);
            for (int i = 0; i < hnCount; i++) {
                list.add(r.readString());
            }
            houseNumbers = list;
        }

        return new OsmInputReader.OsmRoadSegment(
                osmWayId, segmentIndex, startNodeId, endNodeId, pts, lengthMetres,
                highway, name, ref, oneWayForward, oneWayBackward, roundabout, maxSpeedKph,
                ra, city, state, county, country, postcode, houseNumbers);
    }

    private static byte[] encodeTurnRestriction(OsmInputReader.RawTurnRestriction tr) {
        LeWriter w = new LeWriter(64);
        w.writeLongLe(tr.relationId());
        w.writeLongLe(tr.fromWayId());
        w.writeLongLe(tr.viaNodeId());
        w.writeLongLe(tr.viaWayId());
        w.writeLongLe(tr.toWayId());
        w.writeString(tr.restrictionTag());
        return w.toByteArray();
    }

    private static OsmInputReader.RawTurnRestriction decodeTurnRestriction(byte[] bytes) {
        LeReader r = new LeReader(bytes);
        long relationId = r.readLongLe();
        long fromWayId = r.readLongLe();
        long viaNodeId = r.readLongLe();
        long viaWayId = r.readLongLe();
        long toWayId = r.readLongLe();
        String restrictionTag = r.readString();
        return new OsmInputReader.RawTurnRestriction(
                relationId, restrictionTag, fromWayId, viaNodeId, viaWayId, toWayId);
    }

    private static byte[] encodePoi(OsmInputReader.OsmPoiNode poi) {
        Map<String, String> tags = poi.tags();
        LeWriter w = new LeWriter(64 + (tags == null ? 0 : tags.size() * 24));
        w.writeLongLe(poi.osmId());
        w.writeIntLe(poi.latE5());
        w.writeIntLe(poi.lonE5());
        w.writeString(poi.name());
        if (tags == null) {
            w.writeIntLe(-1);
        } else {
            w.writeIntLe(tags.size());
            for (Map.Entry<String, String> e : tags.entrySet()) {
                w.writeString(e.getKey());
                w.writeString(e.getValue());
            }
        }
        return w.toByteArray();
    }

    private static OsmInputReader.OsmPoiNode decodePoi(byte[] bytes) {
        LeReader r = new LeReader(bytes);
        long osmId = r.readLongLe();
        int latE5 = r.readIntLe();
        int lonE5 = r.readIntLe();
        String name = r.readString();
        int tagCount = r.readIntLe();
        Map<String, String> tags;
        if (tagCount < 0) {
            tags = null;
        } else if (tagCount == 0) {
            tags = Collections.emptyMap();
        } else {
            tags = new HashMap<>((int) (tagCount / 0.75f) + 1);
            for (int i = 0; i < tagCount; i++) {
                tags.put(r.readString(), r.readString());
            }
        }
        return new OsmInputReader.OsmPoiNode(osmId, latE5, lonE5, name, tags);
    }

    private static byte[] encodeAddressPoint(OsmInputReader.OsmAddressPoint ap) {
        LeWriter w = new LeWriter(96);
        w.writeLongLe(ap.osmId());
        w.writeIntLe(ap.latE5());
        w.writeIntLe(ap.lonE5());
        w.writeIntLe(ap.houseNumber());
        w.writeString(ap.street());
        w.writeString(ap.city());
        w.writeString(ap.state());
        w.writeString(ap.postcode());
        w.writeString(ap.country());
        return w.toByteArray();
    }

    private static OsmInputReader.OsmAddressPoint decodeAddressPoint(byte[] bytes) {
        LeReader r = new LeReader(bytes);
        long osmId = r.readLongLe();
        int latE5 = r.readIntLe();
        int lonE5 = r.readIntLe();
        int houseNumber = r.readIntLe();
        String street = r.readString();
        String city = r.readString();
        String state = r.readString();
        String postcode = r.readString();
        String country = r.readString();
        return new OsmInputReader.OsmAddressPoint(
                osmId, latE5, lonE5, houseNumber, street, city, state, postcode, country);
    }

    private static final class LeWriter {
        private byte[] buf;
        private int pos;

        LeWriter(int initialCapacity) {
            this.buf = new byte[Math.max(16, initialCapacity)];
        }

        private void ensure(int extra) {
            int needed = pos + extra;
            if (needed > buf.length) {
                int newCap = Math.max(needed, buf.length << 1);
                buf = Arrays.copyOf(buf, newCap);
            }
        }

        void writeByte(int v) {
            ensure(1);
            buf[pos++] = (byte) v;
        }

        void writeIntLe(int v) {
            ensure(4);
            buf[pos++] = (byte) v;
            buf[pos++] = (byte) (v >>> 8);
            buf[pos++] = (byte) (v >>> 16);
            buf[pos++] = (byte) (v >>> 24);
        }

        void writeLongLe(long v) {
            ensure(8);
            buf[pos++] = (byte) v;
            buf[pos++] = (byte) (v >>> 8);
            buf[pos++] = (byte) (v >>> 16);
            buf[pos++] = (byte) (v >>> 24);
            buf[pos++] = (byte) (v >>> 32);
            buf[pos++] = (byte) (v >>> 40);
            buf[pos++] = (byte) (v >>> 48);
            buf[pos++] = (byte) (v >>> 56);
        }

        void writeString(String s) {
            if (s == null) {
                writeByte(0xFF);
                return;
            }
            if (s.isEmpty()) {
                writeByte(0x00);
                return;
            }
            byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
            if (utf8.length < 0xFE) {
                writeByte(utf8.length);
            } else {
                writeByte(0xFE);
                writeIntLe(utf8.length);
            }
            ensure(utf8.length);
            System.arraycopy(utf8, 0, buf, pos, utf8.length);
            pos += utf8.length;
        }

        byte[] toByteArray() {
            return Arrays.copyOf(buf, pos);
        }
    }

    private static final class LeReader {
        private final byte[] buf;
        private int pos;

        LeReader(byte[] buf) {
            this.buf = buf;
        }

        int readByte() {
            return buf[pos++] & 0xFF;
        }

        int readIntLe() {
            int p = pos;
            pos = p + 4;
            return (buf[p] & 0xFF)
                    | ((buf[p + 1] & 0xFF) << 8)
                    | ((buf[p + 2] & 0xFF) << 16)
                    | ((buf[p + 3] & 0xFF) << 24);
        }

        long readLongLe() {
            int p = pos;
            pos = p + 8;
            return (buf[p] & 0xFFL)
                    | ((buf[p + 1] & 0xFFL) << 8)
                    | ((buf[p + 2] & 0xFFL) << 16)
                    | ((buf[p + 3] & 0xFFL) << 24)
                    | ((buf[p + 4] & 0xFFL) << 32)
                    | ((buf[p + 5] & 0xFFL) << 40)
                    | ((buf[p + 6] & 0xFFL) << 48)
                    | ((buf[p + 7] & 0xFFL) << 56);
        }

        String readString() {
            int tag = readByte();
            if (tag == 0xFF) {
                return null;
            }
            if (tag == 0x00) {
                return "";
            }
            int len = (tag == 0xFE) ? readIntLe() : tag;
            String s = new String(buf, pos, len, StandardCharsets.UTF_8);
            pos += len;
            return s;
        }
    }

    private static void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (var stream = Files.walk(root)) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    @FunctionalInterface
    private interface RecordEncoder<T> {
        byte[] encode(T item);
    }

    @FunctionalInterface
    private interface RecordDecoder<T> {
        T decode(byte[] value);
    }

    @FunctionalInterface
    private interface EntryDecoder<T> {
        T decode(byte[] key, byte[] value);
    }

    private static final class EmptyCursor<T> implements SpillCursor<T> {
        @Override
        public boolean hasNext() {
            return false;
        }

        @Override
        public T next() {
            throw new NoSuchElementException();
        }

        @Override
        public void close() {}
    }

    private static final class RocksCursor<T> implements SpillCursor<T> {
        private final RocksIterator it;
        private final EntryDecoder<T> decoder;
        private final Consumer<RocksIterator> closer;
        private boolean closed;

        RocksCursor(RocksIterator it, EntryDecoder<T> decoder, Consumer<RocksIterator> closer) {
            this.it = it;
            this.decoder = decoder;
            this.closer = closer;
        }

        @Override
        public boolean hasNext() {
            if (closed) {
                return false;
            }
            if (!it.isValid()) {
                close();
                return false;
            }
            return true;
        }

        @Override
        public T next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            T item = decoder.decode(it.key(), it.value());
            it.next();
            if (!it.isValid()) {
                close();
            }
            return item;
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                closer.accept(it);
            }
        }
    }

    private final class SpilledList<T> extends AbstractList<T> {
        private final ColumnFamilyHandle cf;
        private final RecordEncoder<T> encoder;
        private final RecordDecoder<T> decoder;
        private final Object[] window;
        private final Map<Long, T> lruCache;
        private long count;
        private long windowStart;
        private int windowLen;
        private long lastMissIndex = -2L;

        SpilledList(
                ColumnFamilyHandle cf,
                RecordEncoder<T> encoder,
                RecordDecoder<T> decoder,
                int windowSize,
                int lruCapacity) {
            this.cf = cf;
            this.encoder = encoder;
            this.decoder = decoder;
            this.window = new Object[Math.max(1, windowSize)];
            this.lruCache = new LinkedHashMap<>(Math.min(256, lruCapacity), 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, T> eldest) {
                    return size() > lruCapacity;
                }
            };
        }

        @Override
        public synchronized boolean add(T item) {
            Objects.requireNonNull(item, "Spilled item must not be null");
            long seq = count++;
            modCount++;
            batchPut(cf, keyBe64(seq), encoder.encode(item));
            return true;
        }

        @Override
        public int size() {
            return (int) Math.min(Integer.MAX_VALUE, count);
        }

        long longSize() {
            return count;
        }

        @Override
        public T get(int index) {
            if (index < 0) {
                throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + count);
            }
            return getLong(index);
        }

        @SuppressWarnings("unchecked")
        synchronized T getLong(long index) {
            if (index < 0 || index >= count) {
                throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + count);
            }
            if (index >= windowStart && index < windowStart + windowLen) {
                return (T) window[(int) (index - windowStart)];
            }
            T cached = lruCache.get(index);
            if (cached != null) {
                lastMissIndex = index;
                return cached;
            }
            if (pendingWrites > 0) {
                flush();
            }
            if (index == 0 || index == windowStart + windowLen || index == lastMissIndex + 1) {
                return fillWindow(index);
            }
            byte[] val;
            try {
                val = db.get(cf, keyBe64(index));
            } catch (RocksDBException e) {
                throw new IllegalStateException("Failed reading spilled item at index " + index, e);
            }
            if (val == null) {
                throw new NoSuchElementException("Missing spilled item at key " + index);
            }
            T item = decoder.decode(val);
            lruCache.put(index, item);
            lastMissIndex = index;
            return item;
        }

        @SuppressWarnings("unchecked")
        private T fillWindow(long startIndex) {
            try (RocksIterator it = db.newIterator(cf)) {
                it.seek(keyBe64(startIndex));
                int filled = 0;
                long expected = startIndex;
                while (it.isValid() && filled < window.length) {
                    byte[] kBytes = it.key();
                    if (kBytes.length != 8 || decodeKeyBe64(kBytes) != expected) {
                        break;
                    }
                    window[filled++] = decoder.decode(it.value());
                    expected++;
                    it.next();
                }
                for (int i = filled; i < windowLen; i++) {
                    window[i] = null;
                }
                if (filled == 0) {
                    windowStart = 0;
                    windowLen = 0;
                    throw new NoSuchElementException("Missing spilled item at key " + startIndex);
                }
                windowStart = startIndex;
                windowLen = filled;
                lastMissIndex = startIndex;
                return (T) window[0];
            }
        }

        SpillCursor<T> openCursor() {
            if (pendingWrites > 0) {
                flush();
            }
            return RocksDbOsmSpillStore.this.openCursor(cf, (k, v) -> decoder.decode(v));
        }

        @Override
        public Iterator<T> iterator() {
            return openCursor();
        }

        synchronized void clearCache() {
            Arrays.fill(window, 0, windowLen, null);
            windowStart = 0;
            windowLen = 0;
            lastMissIndex = -2L;
            lruCache.clear();
        }
    }

    private final class SpilledMinimapFeatureList extends AbstractList<OsmInputReader.MinimapFeature> {
        @Override
        public OsmInputReader.MinimapFeature get(int index) {
            return getMinimapFeature(index);
        }

        @Override
        public int size() {
            return (int) Math.min(Integer.MAX_VALUE, minimapLiveCount);
        }

        @Override
        public boolean add(OsmInputReader.MinimapFeature feature) {
            addMinimapFeature(feature);
            return true;
        }

        @Override
        public Iterator<OsmInputReader.MinimapFeature> iterator() {
            return iterateMinimapFeatures();
        }
    }
}
