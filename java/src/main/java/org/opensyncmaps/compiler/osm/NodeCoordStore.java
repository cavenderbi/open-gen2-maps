package org.opensyncmaps.compiler.osm;

/**
 * Lookup store mapping 64-bit OSM node IDs to fixed-point {@code 1e-5} degree coordinates.
 */
public interface NodeCoordStore extends AutoCloseable {
    long MISSING = Long.MIN_VALUE;

    /**
     * Packs {@code (latE5, lonE5)} into one 64-bit value ({@code MISSING} reserved).
     */
    static long pack(int latE5, int lonE5) {
        long packed = (((long) latE5) << 32) | (lonE5 & 0xffffffffL);
        return packed == MISSING ? ((((long) latE5) << 32) | ((lonE5 + 1) & 0xffffffffL)) : packed;
    }

    static int unpackLatE5(long packed) {
        return (int) (packed >> 32);
    }

    static int unpackLonE5(long packed) {
        return (int) packed;
    }

    void put(long nodeId, int latE5, int lonE5);

    /**
     * Returns packed {@code (latE5, lonE5)} or {@link #MISSING} if absent.
     */
    long getPacked(long nodeId);

    /**
     * Resolves an array of OSM node IDs in batch, returning {@link #MISSING} for absent entries.
     */
    default long[] getPackedBatch(long[] nodeIds) {
        long[] out = new long[nodeIds.length];
        for (int i = 0; i < nodeIds.length; i++) {
            out[i] = getPacked(nodeIds[i]);
        }
        return out;
    }

    default void flush() {}

    @Override
    void close();
}
