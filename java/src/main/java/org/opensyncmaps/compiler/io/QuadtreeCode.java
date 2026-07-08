package org.opensyncmaps.compiler.io;

/**
 * Spatial quadtree encoder/decoder matching {@code FUN_1030d5cc} and
 * {@code MercatorInverse_{Latitude,Longitude}} in {@code NavMapPluginMyGlobal.dll}.
 */
public final class QuadtreeCode {
    public static final double COORD_SCALE = 100_000.0;
    public static final long WEB_MERCATOR_BOUND = 20_037_508L;
    public static final double EARTH_RADIUS_METERS = 6_378_137.0;
    public static final int MAX_QUADTREE_DEPTH = 26;

    private final int low;
    private final int high;

    public QuadtreeCode(int low, int high) {
        this.low = low;
        this.high = high;
    }

    public long lowUnsigned() {
        return Integer.toUnsignedLong(low);
    }

    public int low() {
        return low;
    }

    public int high() {
        return high;
    }

    public int depth() {
        return low & 0x3f;
    }

    public static double mercatorForwardY(double latDeg) {
        double latRad = Math.toRadians(latDeg);
        return EARTH_RADIUS_METERS * Math.log(Math.tan(Math.PI / 4.0 + latRad / 2.0));
    }

    public static double mercatorForwardX(double lonDeg) {
        return EARTH_RADIUS_METERS * Math.toRadians(lonDeg);
    }

    public static int mercatorInverseLatE5(int rawY) {
        double d1 = rawY / EARTH_RADIUS_METERS;
        double d4 = Math.atan(Math.exp(d1)) - Math.PI / 4.0;
        double d5 = d4 * (2.0 * COORD_SCALE * (180.0 / Math.PI));
        return (int) Math.floor(d5 + 0.5);
    }

    public static int mercatorInverseLonE5(int rawX) {
        double d1 = rawX * (COORD_SCALE * (180.0 / Math.PI) / EARTH_RADIUS_METERS);
        return (int) Math.floor(d1 + 0.5);
    }

    public static QuadtreeCode encode(double latDeg, double lonDeg, int depth) {
        if (depth < 0 || depth > MAX_QUADTREE_DEPTH) {
            throw new IllegalArgumentException("Depth out of range [0," + MAX_QUADTREE_DEPTH + "]: " + depth);
        }
        double y = mercatorForwardY(latDeg);
        double x = mercatorForwardX(lonDeg);
        if (Math.abs(x) > WEB_MERCATOR_BOUND || Math.abs(y) > WEB_MERCATOR_BOUND) {
            throw new IllegalArgumentException("Coordinate outside Web Mercator world square: (" + latDeg + ", " + lonDeg + ")");
        }
        long loLat = -WEB_MERCATOR_BOUND, hiLat = WEB_MERCATOR_BOUND;
        long loLon = -WEB_MERCATOR_BOUND, hiLon = WEB_MERCATOR_BOUND;
        long latI = Math.round(y);
        long lonI = Math.round(x);

        long combined = 0L;
        int shift = 56;
        for (int i = 0; i < depth; i++) {
            long midLat = (loLat + hiLat) / 2L;
            long midLon = (loLon + hiLon) / 2L;
            long q = 0L;
            if (latI >= midLat) {
                q |= 2L;
                loLat = midLat;
            } else {
                hiLat = midLat;
            }
            if (lonI >= midLon) {
                q |= 1L;
                loLon = midLon;
            } else {
                hiLon = midLon;
            }
            combined |= (q << shift);
            shift -= 2;
        }

        int low = (((int) combined) & ~0x3f) | (depth & 0x3f);
        int high = (int) (combined >>> 32);
        return new QuadtreeCode(low, high);
    }

    public record DecodedCell(
            int depth,
            int minLatE5, int maxLatE5,
            int minLonE5, int maxLonE5,
            long minX, long maxX,
            long minY, long maxY
    ) {}

    public DecodedCell decode() {
        int depth = depth();
        long loLat = -WEB_MERCATOR_BOUND, hiLat = WEB_MERCATOR_BOUND;
        long loLon = -WEB_MERCATOR_BOUND, hiLon = WEB_MERCATOR_BOUND;
        if (depth > 0) {
            long combined = (((long) high) << 32) | Integer.toUnsignedLong(low);
            int shift = 56;
            for (int i = 0; i < depth; i++) {
                int q = (int) ((combined >>> shift) & 3L);
                long midLat = (loLat + hiLat) / 2L;
                long midLon = (loLon + hiLon) / 2L;
                switch (q) {
                    case 0 -> { hiLat = midLat; hiLon = midLon; }
                    case 1 -> { hiLat = midLat; loLon = midLon; }
                    case 2 -> { loLat = midLat; hiLon = midLon; }
                    case 3 -> { loLat = midLat; loLon = midLon; }
                }
                shift -= 2;
            }
        }
        return new DecodedCell(
                depth,
                mercatorInverseLatE5((int) loLat),
                mercatorInverseLatE5((int) hiLat),
                mercatorInverseLonE5((int) loLon),
                mercatorInverseLonE5((int) hiLon),
                loLon, hiLon, loLat, hiLat
        );
    }
}
