package org.opensyncmaps.compiler.lmore;

import io.kaitai.struct.ByteBufferKaitaiStream;
import org.opensyncmaps.compiler.io.Bigend128;
import org.opensyncmaps.kaitai.Bigend128U;
import org.opensyncmaps.kaitai.LmoreCachedShapePoint;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Encoder/decoder and polyline sampler for {@code lmore_data/cached_shape_point.binary}
 * ({@link LmoreCachedShapePoint}), required whenever {@code signed(raw_length) > 9999}
 * on family-0 uncompressed roads or compressed shortcuts.
 */
public final class CachedShapePointCodec {
    public static final int DEFAULT_MAX_SAMPLED_POINTS = 11;
    private static final double EARTH_RADIUS_M = 6_371_000.0;

    public record PointE5(int latE5, int lonE5) {}

    private CachedShapePointCodec() {}

    /** Decodes points using 32-bit unsigned wraparound relative to (baseLat, baseLon). */
    public static List<PointE5> decode(LmoreCachedShapePoint rec, boolean reversed) {
        LmoreCachedShapePoint.PointStream stream = rec.stream();
        int baseX = (int) stream.baseLat();
        int baseY = (int) stream.baseLon();
        List<PointE5> out = new ArrayList<>(stream.deltas().size());
        for (LmoreCachedShapePoint.PointDelta delta : stream.deltas()) {
            int dx = delta.dx().value();
            int dy = delta.dy().value();
            out.add(new PointE5(baseX + dx, baseY + dy));
        }
        if (reversed) {
            Collections.reverse(out);
        }
        return out;
    }

    /** Constructs a validated {@link LmoreCachedShapePoint} using Kaitai --read-write classes. */
    public static LmoreCachedShapePoint buildRecord(
            List<PointE5> points, int baseLatE5, int baseLonE5, boolean reversed) {
        if (points.size() > 0xffff) {
            throw new IllegalArgumentException("Point count exceeds u16 limit: " + points.size());
        }
        List<PointE5> ordered = new ArrayList<>(points);
        if (reversed) {
            Collections.reverse(ordered);
        }

        long baseX = Integer.toUnsignedLong(baseLatE5);
        long baseY = Integer.toUnsignedLong(baseLonE5);

        LmoreCachedShapePoint root = new LmoreCachedShapePoint();
        LmoreCachedShapePoint.PointStream stream =
                new LmoreCachedShapePoint.PointStream(null, root, root, ordered.size());
        stream.setBaseLat(baseX);
        stream.setBaseLon(baseY);

        int streamLen = 8;
        List<LmoreCachedShapePoint.PointDelta> deltas = new ArrayList<>(ordered.size());
        for (PointE5 p : ordered) {
            long dx = Integer.toUnsignedLong(p.latE5() - baseLatE5);
            long dy = Integer.toUnsignedLong(p.lonE5() - baseLonE5);
            byte[] dxBytes = Bigend128.encodeUnsigned(dx);
            byte[] dyBytes = Bigend128.encodeUnsigned(dy);
            streamLen += dxBytes.length + dyBytes.length;

            LmoreCachedShapePoint.PointDelta pd =
                    new LmoreCachedShapePoint.PointDelta(null, stream, root);
            pd.setDx(buildBigend128U(dxBytes));
            pd.setDy(buildBigend128U(dyBytes));
            pd._check();
            deltas.add(pd);
        }
        if (streamLen > 0xffff) {
            throw new IllegalArgumentException("CachedShapePoint streamLen exceeds u16: " + streamLen);
        }

        stream.setDeltas(deltas);
        stream._check();

        root.setStreamLen(streamLen);
        root.setPointCount(ordered.size());
        root.setStream(stream);
        root._check();
        return root;
    }

    public static byte[] serializeRecord(LmoreCachedShapePoint rec) {
        rec._check();
        ByteBufferKaitaiStream out = new ByteBufferKaitaiStream(4L + rec.streamLen());
        rec._write(out);
        return out.toByteArray();
    }

    /**
     * Samples up to 11 points at {@code floor(roadLengthMeters / 10.0)} metre intervals
     * along {@code polyline} (always preserving start and end).
     */
    public static List<PointE5> sampleLongRoadPolyline(List<PointE5> polyline, int roadLengthMeters) {
        if (polyline.isEmpty()) {
            throw new IllegalArgumentException("Polyline cannot be empty");
        }
        if (polyline.size() <= 2) {
            return List.copyOf(polyline);
        }
        double stepMeters = Math.max(1.0, Math.floor(Math.max(1, roadLengthMeters) / 10.0));
        List<PointE5> out = new ArrayList<>(DEFAULT_MAX_SAMPLED_POINTS);
        out.add(polyline.get(0));

        double[] cum = new double[polyline.size()];
        for (int i = 1; i < polyline.size(); i++) {
            cum[i] = cum[i - 1] + approxMeters(polyline.get(i - 1), polyline.get(i));
        }

        double nextTarget = stepMeters;
        for (int i = 1; i < polyline.size() - 1 && out.size() < DEFAULT_MAX_SAMPLED_POINTS - 1; i++) {
            if (cum[i] >= nextTarget) {
                out.add(polyline.get(i));
                while (nextTarget <= cum[i]) {
                    nextTarget += stepMeters;
                }
            }
        }
        PointE5 last = polyline.get(polyline.size() - 1);
        if (!out.get(out.size() - 1).equals(last)) {
            out.add(last);
        }
        return out;
    }

    /** Writes cached_shape_point.binary payload and returns each record's byte offset. */
    public static List<Long> writeFile(List<byte[]> serializedRecords, java.io.OutputStream out) throws IOException {
        if (serializedRecords.isEmpty()) {
            out.write(new byte[4]); // zeroDataStub matching FUN_103a6da8 / WriteCachedShapePoint
            return List.of();
        }
        List<Long> offsets = new ArrayList<>(serializedRecords.size());
        long off = 0L;
        for (byte[] rec : serializedRecords) {
            offsets.add(off);
            out.write(rec);
            off += rec.length;
        }
        return offsets;
    }

    private static Bigend128U buildBigend128U(byte[] encoded) {
        Bigend128U u = new Bigend128U();
        List<Bigend128U.Group> groups = new ArrayList<>(encoded.length);
        for (byte b : encoded) {
            Bigend128U.Group g = new Bigend128U.Group(null, u, u);
            g.setRaw(b & 0xff);
            g._check();
            groups.add(g);
        }
        u.setGroups(groups);
        u._check();
        return u;
    }

    private static double approxMeters(PointE5 a, PointE5 b) {
        double lat1 = Math.toRadians(a.latE5() / 100_000.0);
        double lat2 = Math.toRadians(b.latE5() / 100_000.0);
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians((b.lonE5() - a.lonE5()) / 100_000.0) * Math.cos(0.5 * (lat1 + lat2));
        return Math.hypot(dLat, dLon) * EARTH_RADIUS_M;
    }

    /** Convenience method building anchor from min (latE5, lonE5) bounding corner. */
    public static byte[] encodeSampledLongRoad(List<PointE5> polyline, int roadLengthMeters, boolean reversed) {
        List<PointE5> sampled = sampleLongRoadPolyline(polyline, roadLengthMeters);
        int minLat = sampled.stream().mapToInt(PointE5::latE5).min().orElseThrow();
        int minLon = sampled.stream().mapToInt(PointE5::lonE5).min().orElseThrow();
        LmoreCachedShapePoint rec = buildRecord(sampled, minLat, minLon, reversed);
        return serializeRecord(rec);
    }

    /** Unused helper guard kept out of public API; ByteArrayOutputStream convenience for tests. */
    public static byte[] buildFileBytes(List<byte[]> serializedRecords) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        writeFile(serializedRecords, baos);
        return baos.toByteArray();
    }
}
