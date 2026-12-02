package org.opensyncmaps.compiler.osm;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.rocksdb.BlockBasedTableConfig;
import org.rocksdb.BloomFilter;
import org.rocksdb.Cache;
import org.rocksdb.CompressionType;
import org.rocksdb.Filter;
import org.rocksdb.LRUCache;
import org.rocksdb.Options;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.WriteBatch;
import org.rocksdb.WriteOptions;

/**
 * RocksDB-backed {@link NodeCoordStore} for large PBF extracts without heap blowup.
 */
public final class RocksDbNodeStore implements NodeCoordStore {
    static {
        RocksDB.loadLibrary();
    }

    private static final int BATCH_FLUSH_THRESHOLD = 131_072;
    private static final int READ_CACHE_SIZE = 1 << 19; // 524,288 slots (~8 MiB primitive direct-mapped cache)
    private static final int READ_CACHE_MASK = READ_CACHE_SIZE - 1;

    private final Path dbDir;
    private final boolean deleteOnClose;
    private final Cache blockCache;
    private final Filter bloomFilter;
    private final Options options;
    private final WriteOptions writeOptions;
    private final RocksDB db;
    private final long[] readCacheKeys = new long[READ_CACHE_SIZE];
    private final long[] readCacheVals = new long[READ_CACHE_SIZE];
    private final byte[] putKeyBuf = new byte[8];
    private final byte[] putValBuf = new byte[8];
    private WriteBatch batch;
    private int pendingWrites;

    private RocksDbNodeStore(Path dbDir, boolean deleteOnClose) {
        this.dbDir = dbDir;
        this.deleteOnClose = deleteOnClose;
        Arrays.fill(this.readCacheVals, MISSING);
        this.blockCache = new LRUCache(128L << 20);
        this.bloomFilter = new BloomFilter(10, false);
        BlockBasedTableConfig tableConfig = new BlockBasedTableConfig()
                .setBlockCache(blockCache)
                .setFilterPolicy(bloomFilter)
                .setCacheIndexAndFilterBlocks(true)
                .setBlockSize(16L * 1024);
        this.options = new Options()
                .setCreateIfMissing(true)
                .setTableFormatConfig(tableConfig)
                .setWriteBufferSize(64L << 20)
                .setMaxWriteBufferNumber(3)
                .setCompressionType(CompressionType.LZ4_COMPRESSION)
                .setIncreaseParallelism(4);
        this.writeOptions = new WriteOptions().setDisableWAL(true).setSync(false);
        this.batch = new WriteBatch();
        try {
            this.db = RocksDB.open(options, dbDir.toAbsolutePath().toString());
        } catch (RocksDBException e) {
            options.close();
            bloomFilter.close();
            blockCache.close();
            writeOptions.close();
            batch.close();
            throw new IllegalStateException("Failed to open RocksDB node store at " + dbDir, e);
        }
    }

    public static RocksDbNodeStore openTemp(String prefix) throws IOException {
        Path dir = Files.createTempDirectory(prefix);
        return new RocksDbNodeStore(dir, true);
    }

    public static RocksDbNodeStore openAt(Path dir, boolean deleteOnClose) {
        return new RocksDbNodeStore(dir, deleteOnClose);
    }

    private static void encodeOrderedKey(long nodeId, byte[] dst) {
        long k = nodeId ^ Long.MIN_VALUE;
        dst[0] = (byte) (k >>> 56);
        dst[1] = (byte) (k >>> 48);
        dst[2] = (byte) (k >>> 40);
        dst[3] = (byte) (k >>> 32);
        dst[4] = (byte) (k >>> 24);
        dst[5] = (byte) (k >>> 16);
        dst[6] = (byte) (k >>> 8);
        dst[7] = (byte) k;
    }

    private static byte[] encodeOrderedKey(long nodeId) {
        byte[] dst = new byte[8];
        encodeOrderedKey(nodeId, dst);
        return dst;
    }

    private static void encodePackedValue(long packed, byte[] dst) {
        dst[0] = (byte) packed;
        dst[1] = (byte) (packed >>> 8);
        dst[2] = (byte) (packed >>> 16);
        dst[3] = (byte) (packed >>> 24);
        dst[4] = (byte) (packed >>> 32);
        dst[5] = (byte) (packed >>> 40);
        dst[6] = (byte) (packed >>> 48);
        dst[7] = (byte) (packed >>> 56);
    }

    private static long decodePackedValue(byte[] v) {
        return (v[0] & 0xffL)
                | ((v[1] & 0xffL) << 8)
                | ((v[2] & 0xffL) << 16)
                | ((v[3] & 0xffL) << 24)
                | ((v[4] & 0xffL) << 32)
                | ((v[5] & 0xffL) << 40)
                | ((v[6] & 0xffL) << 48)
                | ((v[7] & 0xffL) << 56);
    }

    private static int cacheSlot(long nodeId) {
        long h = nodeId * 0x9E3779B97F4A7C15L;
        return (int) ((h ^ (h >>> 32)) & READ_CACHE_MASK);
    }

    @Override
    public void put(long nodeId, int latE5, int lonE5) {
        long packed = NodeCoordStore.pack(latE5, lonE5);
        int slot = cacheSlot(nodeId);
        readCacheKeys[slot] = nodeId;
        readCacheVals[slot] = packed;
        try {
            encodeOrderedKey(nodeId, putKeyBuf);
            encodePackedValue(packed, putValBuf);
            batch.put(putKeyBuf, putValBuf);
            pendingWrites++;
            if (pendingWrites >= BATCH_FLUSH_THRESHOLD) {
                flush();
            }
        } catch (RocksDBException e) {
            throw new IllegalStateException("RocksDB batch put failed", e);
        }
    }

    @Override
    public void flush() {
        if (pendingWrites == 0) {
            return;
        }
        try {
            db.write(writeOptions, batch);
            batch.clear();
            pendingWrites = 0;
        } catch (RocksDBException e) {
            throw new IllegalStateException("RocksDB flush failed", e);
        }
    }

    @Override
    public long getPacked(long nodeId) {
        if (pendingWrites > 0) {
            flush();
        }
        int slot = cacheSlot(nodeId);
        long cached = readCacheVals[slot];
        if (cached != MISSING && readCacheKeys[slot] == nodeId) {
            return cached;
        }
        try {
            byte[] val = db.get(encodeOrderedKey(nodeId));
            if (val == null || val.length != 8) {
                return MISSING;
            }
            long packed = decodePackedValue(val);
            readCacheKeys[slot] = nodeId;
            readCacheVals[slot] = packed;
            return packed;
        } catch (RocksDBException e) {
            throw new IllegalStateException("RocksDB get failed for node " + nodeId, e);
        }
    }

    @Override
    public long[] getPackedBatch(long[] nodeIds) {
        long[] out = new long[nodeIds.length];
        if (nodeIds.length == 0) {
            return out;
        }
        if (pendingWrites > 0) {
            flush();
        }
        List<byte[]> missKeys = null;
        int[] missIndices = null;
        int missCount = 0;
        for (int i = 0; i < nodeIds.length; i++) {
            long id = nodeIds[i];
            int slot = cacheSlot(id);
            long cached = readCacheVals[slot];
            if (cached != MISSING && readCacheKeys[slot] == id) {
                out[i] = cached;
            } else {
                if (missKeys == null) {
                    missKeys = new ArrayList<>(nodeIds.length - i);
                    missIndices = new int[nodeIds.length - i];
                }
                missKeys.add(encodeOrderedKey(id));
                missIndices[missCount++] = i;
            }
        }
        if (missCount == 0) {
            return out;
        }
        try {
            List<byte[]> vals = db.multiGetAsList(missKeys);
            for (int m = 0; m < missCount; m++) {
                int idx = missIndices[m];
                byte[] val = vals.get(m);
                if (val == null || val.length != 8) {
                    out[idx] = MISSING;
                } else {
                    long packed = decodePackedValue(val);
                    out[idx] = packed;
                    long id = nodeIds[idx];
                    int slot = cacheSlot(id);
                    readCacheKeys[slot] = id;
                    readCacheVals[slot] = packed;
                }
            }
            return out;
        } catch (RocksDBException e) {
            throw new IllegalStateException("RocksDB multiGet failed", e);
        }
    }

    @Override
    public void close() {
        try {
            if (pendingWrites > 0) {
                flush();
            }
        } finally {
            batch.close();
            writeOptions.close();
            db.close();
            if (deleteOnClose) {
                try {
                    RocksDB.destroyDB(dbDir.toAbsolutePath().toString(), options);
                } catch (RocksDBException ignored) {
                }
                deleteRecursively(dbDir);
            }
            options.close();
            bloomFilter.close();
            blockCache.close();
        }
    }

    private static void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (var stream = Files.walk(root)) {
            stream.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}
