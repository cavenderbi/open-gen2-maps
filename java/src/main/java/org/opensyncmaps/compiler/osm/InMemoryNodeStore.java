package org.opensyncmaps.compiler.osm;

import java.util.Arrays;

/**
 * Primitive open-addressing {@link NodeCoordStore} storing millions of OSM nodes without boxing.
 */
public final class InMemoryNodeStore implements NodeCoordStore {
    private static final long EMPTY_KEY = Long.MIN_VALUE;

    private long[] keys;
    private long[] vals;
    private int mask;
    private int size;
    private int resizeThreshold;
    private boolean hasEmptyKey;
    private long emptyKeyVal;

    public InMemoryNodeStore() {
        this(1 << 16);
    }

    public InMemoryNodeStore(int expectedEntries) {
        int cap = 16;
        int want = Math.max(16, (int) (expectedEntries / 0.65) + 1);
        while (cap < want) {
            cap <<= 1;
        }
        init(cap);
    }

    private void init(int cap) {
        this.keys = new long[cap];
        this.vals = new long[cap];
        Arrays.fill(this.keys, EMPTY_KEY);
        this.mask = cap - 1;
        this.resizeThreshold = (int) (cap * 0.7);
    }

    private static int mix64(long k) {
        k ^= (k >>> 33);
        k *= 0xff51afd7ed558ccdL;
        k ^= (k >>> 33);
        return (int) (k ^ (k >>> 16));
    }

    @Override
    public void put(long nodeId, int latE5, int lonE5) {
        long packed = NodeCoordStore.pack(latE5, lonE5);
        if (nodeId == EMPTY_KEY) {
            hasEmptyKey = true;
            emptyKeyVal = packed;
            return;
        }
        if (size >= resizeThreshold) {
            rehash(keys.length << 1);
        }
        int slot = mix64(nodeId) & mask;
        while (true) {
            long k = keys[slot];
            if (k == EMPTY_KEY) {
                keys[slot] = nodeId;
                vals[slot] = packed;
                size++;
                return;
            }
            if (k == nodeId) {
                vals[slot] = packed;
                return;
            }
            slot = (slot + 1) & mask;
        }
    }

    private void rehash(int newCap) {
        long[] oldK = keys;
        long[] oldV = vals;
        init(newCap);
        size = 0;
        for (int i = 0; i < oldK.length; i++) {
            long k = oldK[i];
            if (k != EMPTY_KEY) {
                int slot = mix64(k) & mask;
                while (keys[slot] != EMPTY_KEY) {
                    slot = (slot + 1) & mask;
                }
                keys[slot] = k;
                vals[slot] = oldV[i];
                size++;
            }
        }
    }

    @Override
    public long getPacked(long nodeId) {
        if (nodeId == EMPTY_KEY) {
            return hasEmptyKey ? emptyKeyVal : MISSING;
        }
        int slot = mix64(nodeId) & mask;
        while (true) {
            long k = keys[slot];
            if (k == EMPTY_KEY) {
                return MISSING;
            }
            if (k == nodeId) {
                return vals[slot];
            }
            slot = (slot + 1) & mask;
        }
    }

    public int size() {
        return size + (hasEmptyKey ? 1 : 0);
    }

    @Override
    public void close() {
        keys = new long[0];
        vals = new long[0];
        size = 0;
    }
}
