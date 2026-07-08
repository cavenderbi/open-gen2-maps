package org.opensyncmaps.compiler.traffic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.io.MsbBitWriter;
import org.opensyncmaps.compiler.osm.OsmInputReader;

/**
 * Compiler for SYNC 2 {@code Data/traffic_data/} DynamicSpeed databases:
 * {@code global_edge_pattern.binary} ({@code traffic_pattern.ksy}) and regional SC spatial
 * databases {@code compiler-{na,eu,anz}{,1}.tmdb} ({@code traffic_sc.ksy}).
 */
public final class TrafficDataBuilder {
    public static final int PROFILE_SLOTS_PER_ROW = 96;
    public static final int MAX_EDGES_PER_PATTERN_TILE = 2047;
    public static final int MAX_SC_RECORDS_PER_BAND = 256;
    public static final int SC_PROLOGUE_END_OFFSET = 249;

    private static final int TMDB_VERSION = 0x01000000;
    private static final int SC_HILBERT_DEPTH = 15;
    private static final int SC_BAND_BITS = 20;
    private static final int SC_SECONDARY_ALLOC_SIZE = 8192;
    private static final long TERMINAL_SPATIAL_KEY = 0xffff_fffeL;
    private static final long MAX_U32 = 0xffff_ffffL;
    private static final double ANGLE_SCALE = 0x1.2bd8646c1beeep-27;
    private static final int[][] QUADRANT_TO_RANK = {
            {0, 3, 1, 2}, {2, 1, 3, 0}, {0, 1, 3, 2}, {2, 3, 1, 0}
    };
    private static final int[][] NEXT_ORIENTATION = {
            {2, 0, 0, 3}, {3, 1, 1, 2}, {0, 2, 2, 1}, {1, 3, 3, 0}
    };

    private record RegionDefaults(
            int boundsWestMicro,
            int boundsSouthMicro,
            int boundsEastMicro,
            int boundsNorthMicro,
            int minQueryDepth) {}

    /** Single edge entry within a {@code global_edge_pattern.binary} tile record. */
    public record PatternEdgeSpec(
            int lengthMetres,
            boolean profileEnabledDir0,
            boolean profileEnabledDir1,
            int defaultSpeedDir0,
            int defaultSpeedDir1,
            int refListIdxDir0,
            int refListIdxDir1,
            int baselineSpeedE5Mps,
            int attributeKph) {}

    /** Populated trailing tile record for {@code global_edge_pattern.binary}. */
    public record PatternTileSpec(
            int splitCount,
            List<PatternEdgeSpec> edges,
            List<short[]> profileTuples,
            int[] referenceWords) {}

    /** Compact SC edge reference inside an {@link ScGroupSpec}. */
    public record ScCompactEdgeSpec(
            int edgeSlot,
            boolean direction,
            boolean includeScalar,
            boolean includeBuckets,
            int duration) {}

    /** Leading SC edge reference group inside an {@link ScMappingSpec}. */
    public record ScGroupSpec(
            int tileId,
            int edgeSlot,
            boolean direction,
            int duration,
            boolean includeScalar,
            boolean includeBuckets,
            List<ScCompactEdgeSpec> compactEdges) {}

    /** Graph-body mapping inside an {@link ScRecordSpec}. */
    public record ScMappingSpec(
            int baseId,
            int code,
            List<ScGroupSpec> groups) {}

    /** Single SC spatial record for {@code compiler-*.tmdb}. */
    public record ScRecordSpec(
            int longitudeMicro,
            int latitudeMicro,
            List<ScMappingSpec> mappings) {}

    private TrafficDataBuilder() {}

    /**
     * Returns the upper-level and lower-level SC TMDB filenames expected by
     * {@code backend_config/<region>/routing_data_config.xml} and {@code server_config.xml}.
     */
    public static List<String> scDatabaseFileNames(RegionProfile profile) {
        RegionProfile effective = profile != null ? profile : RegionProfile.NAUC;
        String tag = effective.regionCode.toLowerCase(Locale.ROOT);
        return List.of("compiler-" + tag + ".tmdb", "compiler-" + tag + "1.tmdb");
    }

    /**
     * Builds a minimal, native-boot-valid {@code global_edge_pattern.binary} containing one
     * 0-edge tile record and two 96-slot baseline speed profile rows (row 0 = 1, row 1 = 2).
     */
    public static byte[] buildEmptyGlobalEdgePattern() {
        byte[] row0 = new byte[PROFILE_SLOTS_PER_ROW];
        byte[] row1 = new byte[PROFILE_SLOTS_PER_ROW];
        Arrays.fill(row0, (byte) 1);
        Arrays.fill(row1, (byte) 2);
        return buildGlobalEdgePattern(
                1,
                List.of(row0, row1),
                List.of(new PatternTileSpec(0, List.of(), List.of(), new int[0])));
    }

    /**
     * Builds a {@code global_edge_pattern.binary} populated with edge entries derived from
     * {@link OsmInputReader.OsmRoadSegment} speeds and lengths (or an empty-valid file when empty).
     */
    public static byte[] buildGlobalEdgePatternFromSegments(List<OsmInputReader.OsmRoadSegment> segments) {
        if (segments == null || segments.isEmpty()) {
            return buildEmptyGlobalEdgePattern();
        }
        List<PatternTileSpec> tiles = new ArrayList<>();
        for (int start = 0; start < segments.size(); start += MAX_EDGES_PER_PATTERN_TILE) {
            int end = Math.min(segments.size(), start + MAX_EDGES_PER_PATTERN_TILE);
            List<PatternEdgeSpec> edges = new ArrayList<>(end - start);
            for (int i = start; i < end; i++) {
                OsmInputReader.OsmRoadSegment seg = segments.get(i);
                int len = Math.max(1, Math.min(0x3fffff, seg.lengthMetres()));
                int kph = seg.maxSpeedKph() > 0 ? Math.min(255, seg.maxSpeedKph()) : 50;
                int speedE5 = (int) Math.min(0xffffffL, Math.round((kph / 3.6) * 100_000.0));
                edges.add(new PatternEdgeSpec(len, false, false, kph, kph, 0xfff, 0xfff, speedE5, kph));
            }
            tiles.add(new PatternTileSpec(0, edges, List.of(), new int[0]));
        }
        byte[] row0 = new byte[PROFILE_SLOTS_PER_ROW];
        byte[] row1 = new byte[PROFILE_SLOTS_PER_ROW];
        Arrays.fill(row0, (byte) 1);
        Arrays.fill(row1, (byte) 2);
        return buildGlobalEdgePattern(tiles.size(), List.of(row0, row1), tiles);
    }

    /**
     * Builds a {@code global_edge_pattern.binary} matching {@code traffic_pattern.ksy}.
     *
     * @param tileCount number of tile slots (must be >= 1; trailing offsets have {@code tileCount + 1} entries)
     * @param profileRows list of 96-byte profile rows (must have at least 2 rows so {@code header_row_bound >= 1})
     * @param tiles optional tile records aligned from tile index 0 (missing/null entries emit empty intervals)
     */
    public static byte[] buildGlobalEdgePattern(
            int tileCount,
            List<byte[]> profileRows,
            List<PatternTileSpec> tiles) {
        if (tileCount < 1) {
            throw new IllegalArgumentException("tileCount must be >= 1: " + tileCount);
        }
        if (profileRows == null || profileRows.size() < 2) {
            throw new IllegalArgumentException("profileRows must contain at least 2 rows");
        }
        for (int i = 0; i < profileRows.size(); i++) {
            if (profileRows.get(i) == null || profileRows.get(i).length != PROFILE_SLOTS_PER_ROW) {
                throw new IllegalArgumentException("profileRows[" + i + "] must be 96 bytes");
            }
        }
        List<PatternTileSpec> tileList = tiles != null ? tiles : List.of();
        if (tileList.size() > tileCount) {
            throw new IllegalArgumentException("tiles.size() exceeds tileCount");
        }

        int indexCount = tileCount + 1;
        int profileBlockBytes = 4 + profileRows.size() * PROFILE_SLOTS_PER_ROW;
        int initialPayloadSize = 4 + indexCount * 4 + profileBlockBytes;
        int trailingStart = 4 + initialPayloadSize;

        List<byte[]> encodedTiles = new ArrayList<>(tileCount);
        long[] recordOffsets = new long[indexCount];
        long cursor = trailingStart;
        for (int t = 0; t < tileCount; t++) {
            recordOffsets[t] = cursor;
            PatternTileSpec spec = t < tileList.size() ? tileList.get(t) : null;
            byte[] encoded = spec != null
                    ? encodePatternTile(spec)
                    : new byte[0];
            encodedTiles.add(encoded);
            cursor += encoded.length;
        }
        recordOffsets[tileCount] = cursor;
        if (cursor > MAX_U32) {
            throw new IllegalStateException("Pattern file exceeds 32-bit unsigned offset range: " + cursor);
        }

        ByteBuffer out = ByteBuffer.allocate((int) cursor).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(initialPayloadSize);
        out.putInt(indexCount);
        for (long off : recordOffsets) {
            out.putInt((int) off);
        }
        out.putInt(profileRows.size() - 1); // header_row_bound (inclusive)
        for (byte[] row : profileRows) {
            out.put(row);
        }
        for (byte[] tileBytes : encodedTiles) {
            if (tileBytes.length > 0) {
                out.put(tileBytes);
            }
        }
        return out.array();
    }

    private static byte[] encodePatternTile(PatternTileSpec spec) {
        List<PatternEdgeSpec> edges = spec.edges() != null ? spec.edges() : List.of();
        int n = edges.size();
        int m = spec.splitCount();
        List<short[]> tuples = spec.profileTuples() != null ? spec.profileTuples() : List.of();
        int p = tuples.size();
        int[] refs = spec.referenceWords() != null ? spec.referenceWords() : new int[0];
        if (n > MAX_EDGES_PER_PATTERN_TILE || m < 0 || m > 0x3ff || p > 0x7ff) {
            throw new IllegalArgumentException("PatternTile counts out of bitfield range");
        }
        int bodyUnpadded = 4 + n * 12 + p * 14 + refs.length * 4;
        int paddingLen = (4 - (bodyUnpadded % 4)) % 4;
        ByteBuffer buf = ByteBuffer.allocate(bodyUnpadded + paddingLen).order(ByteOrder.LITTLE_ENDIAN);

        int header = (n & 0x7ff) | ((m & 0x3ff) << 11) | ((p & 0x7ff) << 21);
        buf.putInt(header);
        for (PatternEdgeSpec e : edges) {
            long word0 = (e.lengthMetres() & 0x3fffffL)
                    | (e.profileEnabledDir1() ? 0x400000L : 0L)
                    | (e.profileEnabledDir0() ? 0x800000L : 0L)
                    | ((e.defaultSpeedDir1() & 0xffL) << 24);
            long word1 = (e.defaultSpeedDir0() & 0xffL)
                    | ((e.refListIdxDir1() & 0xfffL) << 8)
                    | ((e.refListIdxDir0() & 0xfffL) << 20);
            buf.putInt((int) word0);
            buf.putInt((int) word1);
        }
        for (PatternEdgeSpec e : edges) {
            int s = e.baselineSpeedE5Mps() & 0xffffff;
            buf.put((byte) (s & 0xff));
            buf.put((byte) ((s >>> 8) & 0xff));
            buf.put((byte) ((s >>> 16) & 0xff));
        }
        for (PatternEdgeSpec e : edges) {
            buf.put((byte) (e.attributeKph() & 0xff));
        }
        for (short[] tuple : tuples) {
            if (tuple == null || tuple.length != 7) {
                throw new IllegalArgumentException("ProfileTuple must have exactly 7 day selectors");
            }
            for (int d = 0; d < 7; d++) {
                buf.putShort(tuple[d]);
            }
        }
        for (int rw : refs) {
            buf.putInt(rw);
        }
        for (int i = 0; i < paddingLen; i++) {
            buf.put((byte) 0);
        }
        return buf.array();
    }

    /**
     * Builds a minimal, native-boot-valid empty {@code compiler-*.tmdb} SC database for {@code profile}.
     */
    public static byte[] buildEmptyScTmdb(RegionProfile profile) {
        RegionDefaults d = regionDefaults(profile);
        return buildScTmdb(profile, d.boundsWestMicro(), d.boundsSouthMicro(),
                d.boundsEastMicro(), d.boundsNorthMicro(), List.of());
    }

    /**
     * Builds a {@code compiler-*.tmdb} SC database matching {@code traffic_sc.ksy} with optional
     * {@link ScRecordSpec} records indexed into the two-level Hilbert spatial directory.
     */
    public static byte[] buildScTmdb(
            RegionProfile profile,
            int boundsWestMicro,
            int boundsSouthMicro,
            int boundsEastMicro,
            int boundsNorthMicro,
            List<ScRecordSpec> records) {
        RegionDefaults d = regionDefaults(profile);
        List<ScRecordSpec> recs = records != null ? records : List.of();

        int west = boundsWestMicro;
        int south = boundsSouthMicro;
        int east = boundsEastMicro;
        int north = boundsNorthMicro;
        if (!recs.isEmpty()) {
            west = Integer.MAX_VALUE;
            south = Integer.MAX_VALUE;
            east = Integer.MIN_VALUE;
            north = Integer.MIN_VALUE;
            for (ScRecordSpec r : recs) {
                if (r.longitudeMicro() < west) west = r.longitudeMicro();
                if (r.longitudeMicro() > east) east = r.longitudeMicro();
                if (r.latitudeMicro() < south) south = r.latitudeMicro();
                if (r.latitudeMicro() > north) north = r.latitudeMicro();
            }
        }
        if (west >= east) {
            east = Math.min(180_000_000, west + 1000);
            if (west >= east) west = east - 1000;
        }
        if (south >= north) {
            north = Math.min(90_000_000, south + 1000);
            if (south >= north) south = north - 1000;
        }

        record IndexedRecord(long spatialKey, byte[] encodedBytes) {}
        List<IndexedRecord> indexed = new ArrayList<>(recs.size());
        if (!recs.isEmpty()) {
            long[] weights = hilbertWeights();
            double lonScale = computeLongitudeScale(south, north);
            int squareSide = computeSquareSide(west, south, east, north, lonScale);
            for (ScRecordSpec r : recs) {
                long key = computeSpatialKey(
                        r.longitudeMicro(), r.latitudeMicro(), west, south, lonScale, squareSide, weights);
                indexed.add(new IndexedRecord(key, encodeScRecord(r)));
            }
            indexed.sort((a, b) -> Long.compareUnsigned(a.spatialKey(), b.spatialKey()));
        }

        // Partition bulk SC records into bands and compute exact byte offsets starting at 249.
        byte[] bulkStream;
        int bandCount;
        int[] bandFirstRecordIndices;
        int[] bandCounts;
        long[] recordOffsets = new long[indexed.size()];
        long cursor = SC_PROLOGUE_END_OFFSET;
        {
            int bulkLen = 0;
            for (int i = 0; i < indexed.size(); i++) {
                recordOffsets[i] = cursor;
                int len = indexed.get(i).encodedBytes().length;
                cursor += len;
                bulkLen += len;
            }
            bulkStream = new byte[bulkLen];
            int pos = 0;
            for (IndexedRecord ir : indexed) {
                System.arraycopy(ir.encodedBytes(), 0, bulkStream, pos, ir.encodedBytes().length);
                pos += ir.encodedBytes().length;
            }
            bandCount = indexed.isEmpty() ? 0 : (indexed.size() + MAX_SC_RECORDS_PER_BAND - 1) / MAX_SC_RECORDS_PER_BAND;
            bandFirstRecordIndices = new int[bandCount];
            bandCounts = new int[bandCount];
            for (int b = 0; b < bandCount; b++) {
                int startIdx = b * MAX_SC_RECORDS_PER_BAND;
                bandFirstRecordIndices[b] = startIdx;
                bandCounts[b] = Math.min(MAX_SC_RECORDS_PER_BAND, indexed.size() - startIdx);
            }
        }

        long trailingOffset = cursor;
        long header2Offset = trailingOffset + 33L;
        long primaryDirOffset = trailingOffset + 50L;

        List<byte[]> secondaryRows = new ArrayList<>(bandCount);
        long[] bandFirstKeys = new long[bandCount];
        for (int b = 0; b < bandCount; b++) {
            int s = bandFirstRecordIndices[b];
            int cnt = bandCounts[b];
            long firstKey = indexed.get(s).spatialKey();
            long nextKey = (b + 1 < bandCount)
                    ? indexed.get(bandFirstRecordIndices[b + 1]).spatialKey()
                    : TERMINAL_SPATIAL_KEY;
            long firstRecOff = recordOffsets[s];
            long endRecOff = (b + 1 < bandCount)
                    ? recordOffsets[bandFirstRecordIndices[b + 1]]
                    : trailingOffset;
            long[] keys = new long[cnt];
            long[] offs = new long[cnt];
            for (int i = 0; i < cnt; i++) {
                keys[i] = indexed.get(s + i).spatialKey();
                offs[i] = recordOffsets[s + i];
            }
            bandFirstKeys[b] = firstKey;
            secondaryRows.add(encodeSecondaryRow(firstKey, firstRecOff, nextKey, endRecOff, keys, offs));
        }

        long secCursor = primaryDirOffset + (long) bandCount * 8L;
        long[] secondaryOffsets = new long[bandCount];
        for (int b = 0; b < bandCount; b++) {
            secondaryOffsets[b] = secCursor;
            secCursor += secondaryRows.get(b).length;
        }
        long footerOffset = secCursor;
        if (footerOffset > MAX_U32) {
            throw new IllegalStateException("SC TMDB exceeds 32-bit unsigned offset range: " + footerOffset);
        }

        int totalSize = (int) footerOffset + 16;
        ByteBuffer out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);

        // 1. 52-byte TMDB envelope + primary feature entry ('SC' -> Record A at 52)
        out.put(new byte[]{(byte) 0xfe, 'D', 'M', 'T'});
        out.putInt(TMDB_VERSION);
        out.putInt(TMDB_VERSION);
        out.putInt(0); // reserved_12
        out.putInt(28); // fixed_const_1c
        out.putInt(30); // feature_table_offset
        out.putInt((int) footerOffset);
        out.putShort((short) 0); // reserved_28
        out.putShort((short) 1); // feature_directory.count
        putFixedAscii(out, "SC", 16);
        out.putInt(52); // section_ptr

        // 2. Record A (24 bytes at 52)
        out.putInt(west);
        out.putInt(south);
        out.putInt(east);
        out.putInt(north);
        out.putInt(76); // record_b_offset
        out.putInt((int) trailingOffset);

        // 3. Feature prologue (173 bytes at 76..249)
        out.put((byte) 2); // attr_count
        out.putInt(89);    // bitmap_dict_offset
        out.putInt(95);    // section_table_offset_m1
        out.putInt(184);   // name_table_offset_m1
        out.putInt(1);     // bitmap_dict.row_count
        out.put((byte) 1); // bitmap_dict.row_width_byte
        out.put((byte) 0x03); // rows[0] = Point | HsScAttrValue2
        out.put((byte) 2); // section_count_prefix
        putSectionEntry(out, "Point", TMDB_VERSION, 0, 0);
        putSectionEntry(out, "HsScAttrValue2", TMDB_VERSION, 0, 0);
        out.put((byte) 2); // name_count_prefix
        putFixedAscii(out, "ShapePoint", 32);
        putFixedAscii(out, "SC", 32);

        // 4. Bulk SC record stream [249, trailingOffset)
        out.put(bulkStream);

        // 5. Trailing spatial directory header1 (33 bytes) + header2 (17 bytes)
        out.put((byte) 2); // index_type
        out.putInt(south);
        out.putInt(west);
        out.putInt(north);
        out.putInt(east);
        out.putInt(d.minQueryDepth());
        out.putInt(SC_HILBERT_DEPTH);
        out.putFloat(0.0f);
        out.putInt((int) header2Offset);

        int terminalSlot = bandCount == 0
                ? 0
                : (((bandCount - 1) << (32 - SC_BAND_BITS)) | (bandCounts[bandCount - 1] & 0xfff));
        out.put((byte) SC_BAND_BITS);
        out.putInt(SC_SECONDARY_ALLOC_SIZE);
        out.putInt(terminalSlot);
        out.putInt(bandCount);
        out.putInt((int) primaryDirOffset);

        for (int b = 0; b < bandCount; b++) {
            out.putInt((int) bandFirstKeys[b]);
            out.putInt((int) secondaryOffsets[b]);
        }
        for (byte[] rowBytes : secondaryRows) {
            out.put(rowBytes);
        }

        // 6. 16-byte raw MD5 footer over [0, footerOffset)
        byte[] digest = md5Prefix(out.array(), (int) footerOffset);
        out.put(digest);
        return out.array();
    }

    private static byte[] encodeScRecord(ScRecordSpec rec) {
        List<ScMappingSpec> mappings = rec.mappings() != null ? rec.mappings() : List.of();
        int size = 13;
        for (ScMappingSpec m : mappings) {
            size += 8;
            List<ScGroupSpec> groups = m.groups() != null ? m.groups() : List.of();
            for (ScGroupSpec g : groups) {
                int cc = g.compactEdges() != null ? g.compactEdges().size() : 0;
                size += 8 + cc * 4;
            }
        }
        ByteBuffer buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        buf.put((byte) 0); // marker
        buf.putInt(rec.longitudeMicro());
        buf.putInt(rec.latitudeMicro());
        buf.putInt(mappings.size());
        for (ScMappingSpec m : mappings) {
            List<ScGroupSpec> groups = m.groups() != null ? m.groups() : List.of();
            int totalCompact = 0;
            for (ScGroupSpec g : groups) {
                totalCompact += g.compactEdges() != null ? g.compactEdges().size() : 0;
            }
            long word0 = (m.baseId() & 0xfffffL) | ((groups.size() & 0xfffL) << 20);
            long word1 = (m.code() & 0xffffL) | ((totalCompact & 0xffffL) << 16);
            buf.putInt((int) word0);
            buf.putInt((int) word1);
            for (ScGroupSpec g : groups) {
                List<ScCompactEdgeSpec> ces = g.compactEdges() != null ? g.compactEdges() : List.of();
                long keyWord = (g.tileId() & 0xfffffL)
                        | ((g.edgeSlot() & 0x7ffL) << 20)
                        | (g.direction() ? (1L << 31) : 0L);
                long flagsWord = (g.duration() & 0x7fffL)
                        | (g.includeScalar() ? 0x8000L : 0L)
                        | (g.includeBuckets() ? 0x10000L : 0L)
                        | ((ces.size() & 0x7fffL) << 17);
                buf.putInt((int) keyWord);
                buf.putInt((int) flagsWord);
                for (ScCompactEdgeSpec ce : ces) {
                    long raw = (ce.edgeSlot() & 0x7ffL)
                            | (ce.direction() ? 0x4000L : 0L)
                            | (ce.includeScalar() ? 0x8000L : 0L)
                            | (ce.includeBuckets() ? 0x10000L : 0L)
                            | ((ce.duration() & 0x7fffL) << 17);
                    buf.putInt((int) raw);
                }
            }
        }
        return buf.array();
    }

    private static byte[] encodeSecondaryRow(
            long firstKey,
            long firstRecOff,
            long nextKey,
            long endRecOff,
            long[] recordKeys,
            long[] recordOffsets) {
        int count = recordKeys.length;
        long keyStep = count > 0 ? Long.divideUnsigned((nextKey - firstKey) & MAX_U32, count) : 0L;
        int[] keyDiffs = new int[count];
        int minKeyDiff = Integer.MAX_VALUE;
        int maxKeyDiff = Integer.MIN_VALUE;
        for (int i = 0; i < count; i++) {
            long pred = (firstKey + keyStep * i) & MAX_U32;
            int diff = (int) ((pred - recordKeys[i]) & MAX_U32);
            keyDiffs[i] = diff;
            if (diff < minKeyDiff) minKeyDiff = diff;
            if (diff > maxKeyDiff) maxKeyDiff = diff;
        }
        int keyBias = count == 0 ? 0 : minKeyDiff;
        long keySpan = count == 0 ? 0L : ((long) maxKeyDiff - (long) minKeyDiff);
        int keyBits = keySpan == 0L ? 0 : (64 - Long.numberOfLeadingZeros(keySpan));

        long offStep = count > 0 ? Long.divideUnsigned(endRecOff - firstRecOff, count) : 0L;
        int[] offDiffs = new int[count];
        int minOffDiff = Integer.MAX_VALUE;
        int maxOffDiff = Integer.MIN_VALUE;
        for (int i = 0; i < count; i++) {
            long pred = (firstRecOff + offStep * i) & MAX_U32;
            int diff = (int) ((pred - recordOffsets[i]) & MAX_U32);
            offDiffs[i] = diff;
            if (diff < minOffDiff) minOffDiff = diff;
            if (diff > maxOffDiff) maxOffDiff = diff;
        }
        int offBias = count == 0 ? 0 : minOffDiff;
        long offSpan = count == 0 ? 0L : ((long) maxOffDiff - (long) minOffDiff);
        int offBits = offSpan == 0L ? 0 : (64 - Long.numberOfLeadingZeros(offSpan));

        MsbBitWriter bits = new MsbBitWriter();
        for (int i = 0; i < count; i++) {
            bits.writeBits((long) keyDiffs[i] - (long) keyBias, keyBits);
            bits.writeBits((long) offDiffs[i] - (long) offBias, offBits);
        }
        int packedBytes = (count * (keyBits + offBits) + 7) / 8;
        byte[] packed = Arrays.copyOf(bits.toByteArray(), packedBytes);

        ByteBuffer row = ByteBuffer.allocate(36 + packedBytes).order(ByteOrder.LITTLE_ENDIAN);
        row.putInt((int) firstKey);
        row.putInt((int) firstRecOff);
        row.putInt((int) nextKey);
        row.putInt((int) endRecOff);
        row.putInt(count);
        row.putInt(keyBits);
        row.putInt(offBits);
        row.putInt(keyBias);
        row.putInt(offBias);
        row.put(packed);
        return row.array();
    }

    private static long[] hilbertWeights() {
        long[] weights = new long[SC_HILBERT_DEPTH];
        long pow4 = 1L;
        for (int i = SC_HILBERT_DEPTH - 1; i >= 0; i--) {
            weights[i] = (pow4 * 4L - 1L) / 3L;
            pow4 *= 4L;
        }
        return weights;
    }

    private static double computeLongitudeScale(int southMicro, int northMicro) {
        int angle = (southMicro < 0 && northMicro > 0)
                ? (Math.abs(southMicro) >= Math.abs(northMicro) ? southMicro : northMicro)
                : (southMicro + northMicro);
        int centered = (angle / 2) * 2;
        return Math.cos(centered * ANGLE_SCALE);
    }

    private static int computeSquareSide(int westMicro, int southMicro, int eastMicro, int northMicro, double scale) {
        long eastward = Integer.toUnsignedLong(eastMicro - westMicro) % 360_000_000L;
        int width = (int) Math.floor(eastward * scale + 0.5);
        return Math.max(1, Math.max(width, northMicro - southMicro));
    }

    private static long computeSpatialKey(
            int lonMicro,
            int latMicro,
            int westMicro,
            int southMicro,
            double lonScale,
            int squareSide,
            long[] weights) {
        long eastward = Math.floorMod((long) lonMicro - (long) westMicro, 360_000_000L);
        int x = (int) Math.floor(eastward * lonScale + 0.5);
        int y = latMicro - southMicro;
        int west = 0;
        int south = 0;
        int east = squareSide;
        int north = squareSide;
        int orientation = 0;
        long key = 0L;
        for (long weight : weights) {
            int xcut = (west / 2) + (east / 2);
            int ycut = (south / 2) + (north / 2);
            boolean right = x >= xcut;
            boolean bottom = y < ycut;
            int[] ranks = QUADRANT_TO_RANK[orientation];
            int quadrant = (right ? 1 : 0) + (bottom ? 2 : 0);
            if (x == xcut || y == ycut) {
                int bestQ = -1;
                int bestRank = -1;
                for (int q = 0; q < 4; q++) {
                    if ((x == xcut || ((q & 1) != 0) == right) && (y == ycut || ((q & 2) != 0) == bottom)) {
                        if (ranks[q] > bestRank) {
                            bestRank = ranks[q];
                            bestQ = q;
                        }
                    }
                }
                quadrant = bestQ;
            }
            int rank = ranks[quadrant];
            orientation = NEXT_ORIENTATION[orientation][rank];
            key += weight * rank;
            if ((quadrant & 1) != 0) {
                west = xcut;
            } else {
                east = xcut;
            }
            if ((quadrant & 2) != 0) {
                north = ycut;
            } else {
                south = ycut;
            }
        }
        return key;
    }

    private static RegionDefaults regionDefaults(RegionProfile profile) {
        RegionProfile effective = profile != null ? profile : RegionProfile.NAUC;
        return switch (effective) {
            case EU -> new RegionDefaults(-17_000_000, 27_000_000, 61_000_000, 72_845_101, 15);
            case ANZ -> new RegionDefaults(96_818_870, -46_907_080, 178_544_370, -9_373_130, 15);
            case NAUC -> new RegionDefaults(-165_418_890, 17_943_690, -52_678_410, 66_474_740, 0);
        };
    }

    private static void putSectionEntry(ByteBuffer out, String name, int version, int dataOff, int secondaryOff) {
        putFixedAscii(out, name, 32);
        out.putInt(version);
        out.putInt(dataOff);
        out.putInt(secondaryOff);
    }

    private static void putFixedAscii(ByteBuffer out, String text, int width) {
        byte[] raw = text.getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < width; i++) {
            out.put(i < raw.length ? raw[i] : (byte) 0);
        }
    }

    private static byte[] md5Prefix(byte[] data, int len) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            md.update(data, 0, len);
            return md.digest();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute MD5 footer", e);
        }
    }
}
