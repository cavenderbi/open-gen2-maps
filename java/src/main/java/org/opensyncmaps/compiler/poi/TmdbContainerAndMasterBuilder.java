package org.opensyncmaps.compiler.poi;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.io.MsbBitWriter;
import org.opensyncmaps.compiler.osm.OsmInputReader;

/**
 * Compiler for {@code tmdb_container.ksy} ({@code PI} locale spatial containers) and
 * {@code poi_master_record.ksy} ({@code PF} {@code poi_data_*.tmdb} master databases).
 */
public final class TmdbContainerAndMasterBuilder {
    public static final int MAX_POIS_PER_CELL = 256;
    public static final int MAX_PHRASE_DICT_TOKENS = 65_000;
    private static final int MAX_INVERTED_BATCH_KEYS = 512;
    private static final int IO_BUFFER_BYTES = 64 * 1024;
    private static final long MAX_U32 = 0xffff_ffffL;
    private static final double ANGLE_SCALE = 0x1.2bd8646c1beeep-27;
    private static final long REVOLUTION = 360_000_000L;
    private static final int[][] QUADRANT_TO_RANK = {
            {0, 3, 1, 2},
            {2, 1, 3, 0},
            {0, 1, 3, 2},
            {2, 3, 1, 0}
    };
    private static final int[][] NEXT_ORIENTATION = {
            {2, 0, 0, 3},
            {3, 1, 1, 2},
            {0, 2, 2, 1},
            {1, 3, 3, 0}
    };

    public record PoiInput(
            int poiKey,
            int latMicro,
            int lonMicro,
            int categoryId,
            String name,
            String phoneDigits,
            String stateCode,
            String addressText,
            String entryRoadName,
            String city) {

        public PoiInput(
                int poiKey,
                int latMicro,
                int lonMicro,
                int categoryId,
                String name) {
            this(poiKey, latMicro, lonMicro, categoryId, name, null, null, null, null, null);
        }

        public PoiInput(
                int poiKey,
                int latMicro,
                int lonMicro,
                int categoryId,
                String name,
                String phoneDigits) {
            this(poiKey, latMicro, lonMicro, categoryId, name, phoneDigits, null, null, null, null);
        }

        public PoiInput(
                int poiKey,
                int latMicro,
                int lonMicro,
                int categoryId,
                String name,
                String phoneDigits,
                String stateCode,
                String addressText,
                String entryRoadName) {
            this(poiKey, latMicro, lonMicro, categoryId, name, phoneDigits, stateCode, addressText, entryRoadName, null);
        }
    }

    private record HilbertGridParams(double lonScale, int squareSide) {}

    public record BuiltMasterResult(
            byte[] tmdbBytes,
            Map<Integer, Integer> poiKeyByInputIndex) {}

    private static final String[] NAUC_DESCRIPTOR_NAMES = {
            "Point", "Multi New Name", "EU Multi Language Admin Area", "Airport Abbr",
            "Brand Icon", "DataVendor", "MutilPhoneNumber", "Category Comp",
            "Parent ID", "Actual Address", "Entry Road Name", "DynamicData",
            "Wide City Data", "Instate Cat"
    };

    private static final int[] NAUC_DESCRIPTOR_VERSIONS = {
            0x03000000, 0x02010000, 0x01000000, 0x01000000,
            0x01000000, 0x01000000, 0x01000000, 0x01000000,
            0x02000000, 0x03010000, 0x03010000, 0x01000000,
            0x01000000, 0x01000000
    };

    private static final String[] NAUC_SHORT_NAMES = {
            "ShapePoint", "NewName", "AdminArea", "AirportAbbr",
            "BrandIcon", "DataVendor", "PhoneNumber", "CategoryString",
            "ParentID", "ActualAddress", "AccessStreet", "DynamicData",
            "WideCityData", "InstateCat"
    };

    private static final String[] EU_DESCRIPTOR_NAMES = {
            "Point", "Multi New Name", "EU Multi Language Admin Area", "Airport Abbr",
            "Brand Icon", "MutilPhoneNumber", "Parent ID", "Category Comp",
            "Actual Address", "Entry Road Name", "Michelin Data", "Instate Cat"
    };
    private static final int[] EU_DESCRIPTOR_VERSIONS = {
            0x03000000, 0x02010000, 0x01000000, 0x01000000,
            0x01000000, 0x01000000, 0x02000000, 0x01000000,
            0x03010000, 0x03010000, 0x01000000, 0x01010000
    };
    private static final String[] EU_SHORT_NAMES = {
            "ShapePoint", "NewName", "AdminArea", "AirportAbbr",
            "BrandIcon", "PhoneNumber", "ParentID", "CategoryString",
            "ActualAddress", "AccessStreet", "MichelinData", "InstateCat"
    };

    private static final String[] ANZ_DESCRIPTOR_NAMES = {
            "Point", "Multi New Name", "EU Multi Language Admin Area", "Airport Abbr",
            "Brand Icon", "MutilPhoneNumber", "Parent ID", "Category Comp",
            "Actual Address", "Entry Road Name", "Instate Cat"
    };
    private static final int[] ANZ_DESCRIPTOR_VERSIONS = {
            0x03000000, 0x02010000, 0x01000000, 0x01000000,
            0x01000000, 0x01000000, 0x02000000, 0x01000000,
            0x03010000, 0x03010000, 0x01000000
    };
    private static final String[] ANZ_SHORT_NAMES = {
            "ShapePoint", "NewName", "AdminArea", "AirportAbbr",
            "BrandIcon", "PhoneNumber", "ParentID", "CategoryString",
            "ActualAddress", "AccessStreet", "InstateCat"
    };

    private sealed interface TextToken permits PhraseToken, LiteralToken {}
    private record PhraseToken(int phraseId) implements TextToken {}
    private record LiteralToken(byte[] utf8Bytes, boolean hasMore) implements TextToken {}

    private record PhraseCorpus(
            byte[] dictBytes,
            LsbPrefixBookBuilder.BuiltBook countsBook,
            LsbPrefixBookBuilder.BuiltBook literalBook,
            LsbPrefixBookBuilder.BuiltBook languageBook,
            LsbPrefixBookBuilder.BuiltBook phraseIdBook,
            List<List<TextToken>> perPoiTokens) {}

    private record SpatialCellSpec(
            long firstKey,
            long nextKey,
            long bodyStart,
            long bodyEnd,
            byte[] encodedCell) {}

    private TmdbContainerAndMasterBuilder() {}

    /**
     * Builds a complete {@code Data/tmdb/{ENG,FRE,SPA,LLT}/<cat>.tmdb} {@code PI} file
     * compliant with {@code tmdb_container.ksy}.
     */
    public static byte[] buildLocalePiTmdb(
            String languageTag,
            int categoryId,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro,
            int nearbyRootOffset,
            int nearbyRootLength) {
        // Feature vector header at 76 (13B) + bitmap at 89 (6B) + desc table at 95 (1 + 2*44 = 89B)
        // + name table at 184 (1 + 2*32 = 65B) => locale_spatial_payload at 249 (exact match with stock PI!).
        int bitmapOff = 89;
        int descPrefixOff = 95;
        int namesPrefixOff = descPrefixOff + 1 + 2 * 44; // 184
        int localeSpatialOff = namesPrefixOff + 1 + 2 * 32; // 249

        record CornerRec(int lat, int lon, long morton) {}
        List<CornerRec> corners = new ArrayList<>(25);
        int gridSteps = (maxLatMicro > minLatMicro && maxLonMicro > minLonMicro) ? 4 : 1;
        for (int yi = 0; yi <= gridSteps; yi++) {
            int lat = minLatMicro + (int) (((long) (maxLatMicro - minLatMicro) * yi) / gridSteps);
            for (int xi = 0; xi <= gridSteps; xi++) {
                int lon = minLonMicro + (int) (((long) (maxLonMicro - minLonMicro) * xi) / gridSteps);
                long mk = Integer.toUnsignedLong(computeHilbertKey15(
                        lat, lon, minLatMicro, minLonMicro, maxLatMicro, maxLonMicro));
                corners.add(new CornerRec(lat, lon, mk));
            }
        }
        corners.sort(Comparator.comparingLong(CornerRec::morton)
                .thenComparingInt(CornerRec::lat)
                .thenComparingInt(CornerRec::lon));

        int count = corners.size();
        ByteBuffer payload = ByteBuffer.allocate(8 + count * 33).order(ByteOrder.LITTLE_ENDIAN);
        payload.putShort((short) 1); // unknown_u16_a = 1 language entry
        putFixedStr(payload, languageTag, 4);
        payload.putShort((short) 1); // language_slot_id
        long[] recKeys = new long[count];
        long[] recOffs = new long[count];
        for (int i = 0; i < count; i++) {
            CornerRec cr = corners.get(i);
            recKeys[i] = cr.morton();
            recOffs[i] = localeSpatialOff + 8L + i * 33L;
            payload.put((byte) 0);       // bitmap_row_selector = 0
            payload.putInt(cr.lon());
            payload.putInt(cr.lat());
            payload.putInt(categoryId);
            putFixedStr(payload, languageTag, 4);
            payload.putInt(cr.lat());
            payload.putInt(cr.lon());
            payload.putInt(nearbyRootOffset);
            payload.putInt(nearbyRootLength);
        }

        int trailingOff = localeSpatialOff + payload.capacity();
        byte[] encodedCell = buildSpatialCell(
                recKeys[0], 0xffff_fffeL, recOffs[0], trailingOff, recKeys, recOffs);
        int rowCount = 1;
        int terminalSlotKey = count & 0xfff;
        long dirHeaderOff = trailingOff + 33L;
        long dirRowsOff = trailingOff + 50L;
        long cellCursor = dirRowsOff + rowCount * 8L;
        ByteBuffer spatialBuf = ByteBuffer.allocate(50 + rowCount * 8 + encodedCell.length)
                .order(ByteOrder.LITTLE_ENDIAN);
        spatialBuf.put((byte) 2);
        spatialBuf.putInt(minLatMicro);
        spatialBuf.putInt(minLonMicro);
        spatialBuf.putInt(maxLatMicro);
        spatialBuf.putInt(maxLonMicro);
        spatialBuf.putInt(15);
        spatialBuf.putInt(15);
        spatialBuf.putInt(0);
        spatialBuf.putInt((int) dirHeaderOff);
        spatialBuf.put((byte) 20);
        spatialBuf.putInt(8192);
        spatialBuf.putInt(terminalSlotKey);
        spatialBuf.putInt(rowCount);
        spatialBuf.putInt((int) dirRowsOff);
        spatialBuf.putInt((int) recKeys[0]);
        spatialBuf.putInt((int) cellCursor);
        spatialBuf.put(encodedCell);
        byte[] spatialTail = spatialBuf.array();

        int sidecarOff = trailingOff + spatialTail.length;
        ByteBuffer sidecar = ByteBuffer.allocate(68).order(ByteOrder.LITTLE_ENDIAN);
        sidecar.putInt(1); // outer_count = 1
        sidecar.putInt(4 + 12); // primary_size = 4 + 12*1
        sidecar.putInt(16); // row_width = 16
        sidecar.putShort((short) (categoryId & 0xff));
        sidecar.putShort((short) 1);
        sidecar.putShort((short) (categoryId & 0xff));
        sidecar.putShort((short) 1);
        sidecar.putInt(sidecarOff + 24);
        sidecar.putInt(1);
        sidecar.putShort((short) (categoryId & 0xff));
        sidecar.putShort((short) 1);
        sidecar.putInt(sidecarOff + 36);
        sidecar.putInt(1); // band_count = 1
        // 1 sidecar_band_entry (12B) + 1 sidecar_band_row (16B)
        sidecar.putInt((int) recKeys[0]);
        sidecar.putInt((int) recKeys[count - 1]);
        sidecar.putInt(sidecarOff + 36 + 4 + 12);
        sidecar.putInt(0);
        sidecar.putInt(count - 1);
        sidecar.putInt(0);
        sidecar.putInt(0);

        int footerOff = sidecarOff + sidecar.capacity();
        ByteBuffer out = ByteBuffer.allocate(footerOff + 16).order(ByteOrder.LITTLE_ENDIAN);
        writeEnvelopeHeader(out, "PI", footerOff, minLonMicro, minLatMicro, maxLonMicro, maxLatMicro, trailingOff);

        // Feature vector header at 76 (13B)
        out.put((byte) 2);
        out.putInt(bitmapOff);
        out.putInt(descPrefixOff);
        out.putInt(namesPrefixOff);

        // Bitmap book at 89: 1 row of width 1
        out.putInt(1);
        out.put((byte) 1);
        out.put((byte) 0x03);

        // Descriptor table (2 entries)
        out.put((byte) 2);
        writeSectionDesc(out, "Point", 0x03000000, 0, 0);
        writeSectionDesc(out, "GridIndexEx", 0x02000000, localeSpatialOff, sidecarOff);

        // Name table (2 entries)
        out.put((byte) 2);
        putFixedStr(out, "ShapePoint", 32);
        putFixedStr(out, "Offset", 32);

        out.put(payload.array());
        out.put(spatialTail);
        out.put(sidecar.array());

        writeMd5Footer(out, footerOff);
        return out.array();
    }

    /**
     * Builds a complete NAUC {@code PF} master database {@code poi_data_nauc.tmdb}.
     */
    public static BuiltMasterResult buildMasterPfTmdb(
            String countryCode,
            String stateCode,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro,
            List<PoiInput> rawPois) {
        return buildMasterPfTmdb(
                RegionProfile.NAUC, countryCode, stateCode, minLatMicro, minLonMicro, maxLatMicro, maxLonMicro, rawPois);
    }

    /**
     * Builds a complete regional {@code PF} master database ({@code poi_data_nauc.tmdb} 14 attrs,
     * {@code poi_data_eu.tmdb} 12 attrs, or {@code poi_data_anz.tmdb} 11 attrs).
     */
    public static BuiltMasterResult buildMasterPfTmdb(
            RegionProfile regionProfile,
            String countryCode,
            String stateCode,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro,
            List<PoiInput> rawPois) {
        try {
            InMemorySeekableChannel ch = new InMemorySeekableChannel();
            Map<Integer, Integer> keyMap = writeMasterPfTmdb(
                    ch, regionProfile, countryCode, stateCode,
                    minLatMicro, minLonMicro, maxLatMicro, maxLonMicro, rawPois);
            return new BuiltMasterResult(ch.toByteArray(), keyMap);
        } catch (IOException e) {
            throw new IllegalStateException("In-memory master TMDB build failed", e);
        }
    }

    /**
     * Streaming overload writing a regional {@code PF} master database directly to {@code outPath}
     * via {@link FileChannel} using unsigned {@code u32} ({@code long}) offsets and a streaming MD5 footer.
     */
    public static Map<Integer, Integer> buildMasterPfTmdbToFile(
            Path outPath,
            String countryCode,
            String stateCode,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro,
            List<PoiInput> rawPois) throws IOException {
        return buildMasterPfTmdbToFile(
                outPath, RegionProfile.NAUC, countryCode, stateCode,
                minLatMicro, minLonMicro, maxLatMicro, maxLonMicro, rawPois);
    }

    /**
     * Streaming overload writing a regional {@code PF} master database directly to {@code outPath}
     * via {@link FileChannel} using unsigned {@code u32} ({@code long}) offsets and a streaming MD5 footer.
     */
    public static Map<Integer, Integer> buildMasterPfTmdbToFile(
            Path outPath,
            RegionProfile regionProfile,
            String countryCode,
            String stateCode,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro,
            List<PoiInput> rawPois) throws IOException {
        if (outPath.getParent() != null) {
            Files.createDirectories(outPath.getParent());
        }
        try (FileChannel fc = FileChannel.open(
                outPath,
                StandardOpenOption.CREATE,
                StandardOpenOption.READ,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            return writeMasterPfTmdb(
                    fc, regionProfile, countryCode, stateCode,
                    minLatMicro, minLonMicro, maxLatMicro, maxLonMicro, rawPois);
        }
    }

    private static HilbertGridParams gridParams(
            int minLatMicro, int minLonMicro, int maxLatMicro, int maxLonMicro) {
        long angle = (minLatMicro < 0 && maxLatMicro > 0)
                ? (Math.abs((long) minLatMicro) >= Math.abs((long) maxLatMicro) ? minLatMicro : maxLatMicro)
                : ((long) minLatMicro + (long) maxLatMicro);
        long centered = ((Math.abs(angle) / 2L) * (angle >= 0 ? 1L : -1L)) * 2L;
        double lonScale = Math.cos(centered * ANGLE_SCALE);
        long eastSpan = Math.floorMod((long) maxLonMicro - (long) minLonMicro, REVOLUTION);
        int width = (int) Math.floor(eastSpan * lonScale + 0.5);
        int squareSide = Math.max(1, Math.max(width, maxLatMicro - minLatMicro));
        return new HilbertGridParams(lonScale, squareSide);
    }

    /**
     * Computes a 30-bit (depth-15) leaf-only cosine-projected Hilbert curve key
     * matching {@code NavMapPluginMyGlobal.dll} ({@code 0x1053a4c8}).
     */
    public static int computeHilbertKey15(
            int latMicro,
            int lonMicro,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro) {
        HilbertGridParams g = gridParams(minLatMicro, minLonMicro, maxLatMicro, maxLonMicro);
        long eastward = Math.floorMod((long) lonMicro - (long) minLonMicro, REVOLUTION);
        int x = Math.max(0, Math.min(g.squareSide(), (int) Math.floor(eastward * g.lonScale() + 0.5)));
        int y = Math.max(0, Math.min(g.squareSide(), latMicro - minLatMicro));

        int west = 0;
        int south = 0;
        int east = g.squareSide();
        int north = g.squareSide();
        int orientation = 0;
        int key = 0;
        for (int shift = 28; shift >= 0; shift -= 2) {
            int xcut = (west / 2) + (east / 2);
            int ycut = (south / 2) + (north / 2);
            boolean right = x >= xcut;
            boolean bottom = y < ycut;
            int[] ranks = QUADRANT_TO_RANK[orientation];
            int quadrant = (right ? 1 : 0) + (bottom ? 2 : 0);
            if (x == xcut || y == ycut) {
                int bestQ = quadrant;
                int bestRank = -1;
                for (int part = 0; part < 4; part++) {
                    if ((x == xcut || ((part & 1) != 0) == right)
                            && (y == ycut || ((part & 2) != 0) == bottom)
                            && ranks[part] > bestRank) {
                        bestRank = ranks[part];
                        bestQ = part;
                    }
                }
                quadrant = bestQ;
            }
            int rank = ranks[quadrant];
            orientation = NEXT_ORIENTATION[orientation][rank];
            key += (1 << shift) * rank;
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

    /**
     * Computes the SW cell corner {@code [lonMicro, latMicro]} for a depth-15 Hilbert key,
     * matching {@code NavMapPluginMyGlobal.dll} ({@code 0x1053a7a4}).
     */
    public static int[] hilbertCellCornerMicro(
            int hilbertKey,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro) {
        HilbertGridParams g = gridParams(minLatMicro, minLonMicro, maxLatMicro, maxLonMicro);
        int west = 0;
        int south = 0;
        int east = g.squareSide();
        int north = g.squareSide();
        int orientation = 0;
        for (int shift = 28; shift >= 0; shift -= 2) {
            int rank = (hilbertKey >>> shift) & 3;
            int[] ranks = QUADRANT_TO_RANK[orientation];
            int quadrant = 0;
            for (int q = 0; q < 4; q++) {
                if (ranks[q] == rank) {
                    quadrant = q;
                    break;
                }
            }
            int xcut = (west / 2) + (east / 2);
            int ycut = (south / 2) + (north / 2);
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
            orientation = NEXT_ORIENTATION[orientation][rank];
        }
        long lonRaw = (long) minLonMicro + (long) Math.floor(west / g.lonScale() + 0.5);
        while (lonRaw > 180_000_000L) lonRaw -= REVOLUTION;
        while (lonRaw < -180_000_000L) lonRaw += REVOLUTION;
        int cornerLat = minLatMicro + south;
        return new int[]{(int) lonRaw, cornerLat};
    }

    /**
     * Delegates to {@link #computeHilbertKey15} (retained for binary compatibility).
     */
    public static int computeMortonKey15(
            int latMicro,
            int lonMicro,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro) {
        return computeHilbertKey15(latMicro, lonMicro, minLatMicro, minLonMicro, maxLatMicro, maxLonMicro);
    }

    private static Map<Integer, Integer> writeMasterPfTmdb(
            SeekableByteChannel channel,
            RegionProfile regionProfile,
            String countryCode,
            String stateCode,
            int minLatMicro,
            int minLonMicro,
            int maxLatMicro,
            int maxLonMicro,
            List<PoiInput> rawPois) throws IOException {
        record IndexedPoi(PoiInput input, int spatialKey, String scope) {}

        String fallbackCountry = (countryCode == null || countryCode.isBlank())
                ? regionProfile.defaultCountryIso
                : countryCode.trim();
        String fallbackState = (stateCode == null || stateCode.isBlank()) ? "NA" : stateCode.trim();
        String defaultScope = normalizeScope(fallbackCountry, fallbackState, null);

        List<IndexedPoi> pois = new ArrayList<>(rawPois.size());
        TreeSet<String> scopeSet = new TreeSet<>();
        for (PoiInput p : rawPois) {
            int hk = computeHilbertKey15(
                    p.latMicro(), p.lonMicro(), minLatMicro, minLonMicro, maxLatMicro, maxLonMicro);
            String scope = normalizeScope(fallbackCountry, fallbackState, p.stateCode());
            scopeSet.add(scope);
            pois.add(new IndexedPoi(p, hk, scope));
        }
        if (scopeSet.isEmpty()) {
            scopeSet.add(defaultScope);
        }

        pois.sort(Comparator.comparingInt(IndexedPoi::spatialKey)
                .thenComparingInt(ip -> ip.input().latMicro())
                .thenComparingInt(ip -> ip.input().lonMicro())
                .thenComparingInt(ip -> ip.input().poiKey()));

        int n = pois.size();
        int cellCount = n == 0 ? 0 : (n + MAX_POIS_PER_CELL - 1) / MAX_POIS_PER_CELL;

        // Scope dictionary mapping COUNTRY:STATE -> 0..S-1
        List<String> sortedScopes = new ArrayList<>(scopeSet);
        Map<String, Integer> scopeIdByName = new LinkedHashMap<>(sortedScopes.size() * 2);
        for (int i = 0; i < sortedScopes.size(); i++) {
            scopeIdByName.put(sortedScopes.get(i), i);
        }
        byte[] scopeDictBytes = buildScopeDictionary(sortedScopes);

        // Assign multi-cell poiKey = (cellOrdinal << 12) | slotInCell and build inverted index inputs
        Map<Integer, Integer> poiKeyByInput = new LinkedHashMap<>(n * 2);
        Map<Integer, List<Integer>> catToPoiKeys = new TreeMap<>(Integer::compareUnsigned);
        Map<Integer, List<Integer>> instateCatToPoiKeys = new TreeMap<>(Integer::compareUnsigned);
        int[] poiSpatialKeys = new int[n];
        int[] assignedPoiKeys = new int[n];
        Set<Integer> catIds = new LinkedHashSet<>();
        catIds.add(137);

        List<String> names = new ArrayList<>(n);
        List<String> addresses = new ArrayList<>(n);
        List<String> entryRoads = new ArrayList<>(n);
        boolean hasAnyAddress = false;
        boolean hasAnyEntryRoad = false;

        for (int i = 0; i < n; i++) {
            IndexedPoi ip = pois.get(i);
            PoiInput p = ip.input();
            int cellIdx = i / MAX_POIS_PER_CELL;
            int slotIdx = i % MAX_POIS_PER_CELL;
            int assignedKey = (cellIdx << 12) | slotIdx;

            poiKeyByInput.put(p.poiKey(), assignedKey);
            poiSpatialKeys[i] = ip.spatialKey();
            assignedPoiKeys[i] = assignedKey;

            catIds.add(p.categoryId());
            catToPoiKeys.computeIfAbsent(p.categoryId(), k -> new ArrayList<>()).add(assignedKey);
            int scopeIdx = scopeIdByName.get(ip.scope());
            int scopedCatKey = ((scopeIdx + 1) << 16) | (p.categoryId() & 0xffff);
            instateCatToPoiKeys.computeIfAbsent(scopedCatKey, k -> new ArrayList<>()).add(assignedKey);

            names.add(p.name());
            String addr = normalizeOptional(p.addressText());
            String road = normalizeOptional(p.entryRoadName());
            addresses.add(addr);
            entryRoads.add(road);
            if (addr != null) hasAnyAddress = true;
            if (road != null) hasAnyEntryRoad = true;
        }

        // Build phrase dictionaries (4-book Multi New Name + optional 5-book Actual Address / Entry Road Name)
        PhraseCorpus nameCorpus = buildPhraseCorpus(names, "Default", false);
        PhraseCorpus addrCorpus = hasAnyAddress ? buildPhraseCorpus(addresses, "", true) : null;
        PhraseCorpus roadCorpus = hasAnyEntryRoad ? buildPhraseCorpus(entryRoads, "", true) : null;

        // Build Category Comp 8-byte symbol book ([u4 catId][u1 residual=0][3x zero])
        List<byte[]> catSyms = new ArrayList<>(catIds.size());
        for (int cid : catIds) {
            ByteBuffer b = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
            b.putInt(cid);
            catSyms.add(b.array());
        }
        LsbPrefixBookBuilder.BuiltBook catCompBook = LsbPrefixBookBuilder.build(catSyms, 8, null);
        ByteArrayOutputStream catDictOut = new ByteArrayOutputStream();
        catDictOut.write(catCompBook.encodedBytes().length & 0xff);
        catDictOut.write((catCompBook.encodedBytes().length >>> 8) & 0xff);
        catDictOut.writeBytes(catCompBook.encodedBytes());
        byte[] catCompDictBytes = catDictOut.toByteArray();

        String[] descNames = switch (regionProfile) {
            case EU -> EU_DESCRIPTOR_NAMES;
            case ANZ -> ANZ_DESCRIPTOR_NAMES;
            default -> NAUC_DESCRIPTOR_NAMES;
        };
        int[] descVersions = switch (regionProfile) {
            case EU -> EU_DESCRIPTOR_VERSIONS;
            case ANZ -> ANZ_DESCRIPTOR_VERSIONS;
            default -> NAUC_DESCRIPTOR_VERSIONS;
        };
        String[] shortNames = switch (regionProfile) {
            case EU -> EU_SHORT_NAMES;
            case ANZ -> ANZ_SHORT_NAMES;
            default -> NAUC_SHORT_NAMES;
        };
        int attrCount = descNames.length;
        int actualAddrDescIdx = regionProfile == RegionProfile.NAUC ? 9 : 8;
        int entryRoadDescIdx = regionProfile == RegionProfile.NAUC ? 10 : 9;
        int instateDescIdx = switch (regionProfile) {
            case NAUC -> 13;
            case EU -> 11;
            case ANZ -> 10;
        };
        int wideCityDescIdx = regionProfile == RegionProfile.NAUC ? 12 : -1;
        byte[] wideCityDictBytes = new byte[]{0, 0};
        int phoneMaskBit = regionProfile == RegionProfile.NAUC ? 0x0040 : 0x0020;
        int actualAddrMaskBit = 1 << actualAddrDescIdx;
        int entryRoadMaskBit = 1 << entryRoadDescIdx;

        // Build bitmap rows: include EU Multi Language Admin Area (0x0004) in base mask 0x0087
        List<Integer> bitmapMasks = new ArrayList<>();
        Map<Integer, Integer> selectorByMask = new LinkedHashMap<>();
        registerBitmapMask(0x0087, bitmapMasks, selectorByMask);
        registerBitmapMask(0x0087 | phoneMaskBit, bitmapMasks, selectorByMask);
        if (hasAnyAddress || hasAnyEntryRoad) {
            for (int i = 0; i < n; i++) {
                PoiInput p = pois.get(i).input();
                int mask = 0x0087;
                if (p.phoneDigits() != null && !p.phoneDigits().isEmpty()) mask |= phoneMaskBit;
                if (addresses.get(i) != null) mask |= actualAddrMaskBit;
                if (entryRoads.get(i) != null) mask |= entryRoadMaskBit;
                registerBitmapMask(mask, bitmapMasks, selectorByMask);
            }
        }

        // Fixed layout offsets up to bulk data:
        // header+root(76) + fvh(13) + bitmapBook(5 + bitmapRows*2) + descTable(1 + attrCount*44) + nameTable(1 + attrCount*32)
        long bitmapOff = 89L;
        long descPrefixOff = bitmapOff + 5L + bitmapMasks.size() * 2L;
        long namesPrefixOff = descPrefixOff + 1L + attrCount * 44L;
        long dictAreaStart = namesPrefixOff + 1L + attrCount * 32L;

        long multiNameDictOff = dictAreaStart;
        long catCompDictOff = multiNameDictOff + nameCorpus.dictBytes().length;
        long scopeDictOff = catCompDictOff + catCompDictBytes.length;
        long cursor = scopeDictOff + scopeDictBytes.length;
        long wideCityDictOff = 0L;
        if (wideCityDescIdx >= 0) {
            wideCityDictOff = cursor;
            cursor += wideCityDictBytes.length;
        }
        long actualAddrDictOff = 0L;
        if (addrCorpus != null) {
            actualAddrDictOff = cursor;
            cursor += addrCorpus.dictBytes().length;
        }
        long entryRoadDictOff = 0L;
        if (roadCorpus != null) {
            entryRoadDictOff = cursor;
            cursor += roadCorpus.dictBytes().length;
        }
        long bulkStartOff = cursor;

        // Write placeholder header/tables + real dictionaries sequentially to channel
        channel.position(0L);
        ByteBuffer preHeader = ByteBuffer.allocate((int) bulkStartOff).order(ByteOrder.LITTLE_ENDIAN);
        preHeader.position((int) dictAreaStart);
        preHeader.put(nameCorpus.dictBytes());
        preHeader.put(catCompDictBytes);
        preHeader.put(scopeDictBytes);
        if (wideCityDescIdx >= 0) {
            preHeader.put(wideCityDictBytes);
        }
        if (addrCorpus != null) {
            preHeader.put(addrCorpus.dictBytes());
        }
        if (roadCorpus != null) {
            preHeader.put(roadCorpus.dictBytes());
        }
        preHeader.flip();
        writeFully(channel, preHeader);

        // Stream POI bulk records cell-by-cell
        long currentOffset = bulkStartOff;
        List<SpatialCellSpec> cellSpecs = new ArrayList<>(cellCount);
        ByteArrayOutputStream recBuf = new ByteArrayOutputStream(256);
        ByteArrayOutputStream ioChunk = new ByteArrayOutputStream(IO_BUFFER_BYTES);

        for (int c = 0; c < cellCount; c++) {
            int startIdx = c * MAX_POIS_PER_CELL;
            int endIdx = Math.min(n, startIdx + MAX_POIS_PER_CELL);
            int count = endIdx - startIdx;
            long cellBodyStart = currentOffset;
            long[] recAbsOffsets = new long[count];
            long[] recSpatialKeys = new long[count];

            for (int slot = 0; slot < count; slot++) {
                int idx = startIdx + slot;
                PoiInput poi = pois.get(idx).input();
                recAbsOffsets[slot] = currentOffset;
                recSpatialKeys[slot] = Integer.toUnsignedLong(poiSpatialKeys[idx]);

                boolean hasPhone = poi.phoneDigits() != null && !poi.phoneDigits().isEmpty();
                String addr = addresses.get(idx);
                String road = entryRoads.get(idx);
                int mask = 0x0087;
                if (hasPhone) mask |= phoneMaskBit;
                if (addr != null) mask |= actualAddrMaskBit;
                if (road != null) mask |= entryRoadMaskBit;
                int selector = selectorByMask.get(mask);

                recBuf.reset();
                recBuf.write(selector);

                // Attribute 0: Point relative to this record's Hilbert cell SW corner (2-microdeg units)
                int[] corner = hilbertCellCornerMicro(
                        poiSpatialKeys[idx], minLatMicro, minLonMicro, maxLatMicro, maxLonMicro);
                int dLon2 = (int) Math.round((poi.lonMicro() - corner[0]) / 2.0);
                int dLat2 = (int) Math.round((poi.latMicro() - corner[1]) / 2.0);
                writeVlqZigZag(recBuf, dLon2);
                writeVlqZigZag(recBuf, dLat2);

                // Attribute 1: Multi New Name LSB bitstream
                LsbPrefixBookBuilder.LsbBitWriter bits = new LsbPrefixBookBuilder.LsbBitWriter();
                writePhraseStreamValue(bits, nameCorpus, nameCorpus.perPoiTokens().get(idx), false);

                // Attribute 2: EU Multi Language Admin Area (byte-aligned: country + level0 state + level1 city)
                String scope = pois.get(idx).scope();
                int colon = scope.indexOf(':');
                String poiCountry = colon >= 0 ? scope.substring(0, colon) : scope;
                String poiState = colon >= 0 ? scope.substring(colon + 1) : fallbackState;
                String poiCity = normalizeOptional(poi.city());
                bits.alignToByteZero();
                bits.writeRawAlignedBytes(encodeEuAdminArea(
                        poiCountry, poiState, poiCity, regionProfile.literalLang));

                if (hasPhone) {
                    byte[] bcd = encodePackedBcdPhone(poi.phoneDigits());
                    bits.alignToByteZero();
                    bits.writeRawAlignedBytes(new byte[]{1, (byte) (0x80 | (bcd.length & 0x7f))});
                    bits.writeRawAlignedBytes(bcd);
                }

                // Attribute 7: Category Comp (byte-aligned u8 count=1 + 8B category symbol code)
                bits.alignToByteZero();
                bits.writeBitsLsbU8(1);
                ByteBuffer cb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(poi.categoryId());
                LsbPrefixBookBuilder.CodeEntry catCode = catCompBook.lookup(cb.array());
                bits.writePrefixCode(catCode.width(), catCode.code());

                // Optional Actual Address (continues unaligned after Category Comp)
                if (addr != null && addrCorpus != null) {
                    writePhraseStreamValue(bits, addrCorpus, addrCorpus.perPoiTokens().get(idx), true);
                }
                // Optional Entry Road Name (continues unaligned)
                if (road != null && roadCorpus != null) {
                    writePhraseStreamValue(bits, roadCorpus, roadCorpus.perPoiTokens().get(idx), true);
                }

                bits.alignToByteZero();
                recBuf.writeBytes(bits.toByteArray());

                byte[] recBytes = recBuf.toByteArray();
                ioChunk.writeBytes(recBytes);
                currentOffset += recBytes.length;
                if (ioChunk.size() >= IO_BUFFER_BYTES) {
                    writeFully(channel, ByteBuffer.wrap(ioChunk.toByteArray()));
                    ioChunk.reset();
                }
            }

            long cellBodyEnd = currentOffset;
            long firstKey = recSpatialKeys[0];
            long nextKey = (c + 1 < cellCount)
                    ? Integer.toUnsignedLong(poiSpatialKeys[endIdx])
                    : 0xffff_fffeL;
            byte[] encodedCell = buildSpatialCell(
                    firstKey, nextKey, cellBodyStart, cellBodyEnd, recSpatialKeys, recAbsOffsets);
            cellSpecs.add(new SpatialCellSpec(firstKey, nextKey, cellBodyStart, cellBodyEnd, encodedCell));
        }
        if (ioChunk.size() > 0) {
            writeFully(channel, ByteBuffer.wrap(ioChunk.toByteArray()));
            ioChunk.reset();
        }

        long trailingSpatialOff = currentOffset;
        requireU32(trailingSpatialOff, "trailingSpatialOff");

        if (n == 0) {
            byte[] emptySpatial = buildEmptySpatialIndexTwoLevel(
                    trailingSpatialOff, minLatMicro, minLonMicro, maxLatMicro, maxLonMicro);
            writeFully(channel, ByteBuffer.wrap(emptySpatial));
            currentOffset += emptySpatial.length;
        } else {
            currentOffset += writeMultiCellSpatialIndexTwoLevel(
                    channel, trailingSpatialOff, minLatMicro, minLonMicro, maxLatMicro, maxLonMicro, cellSpecs);
        }

        // Map poiKey -> spatialKey for inverted index batch spatial bounds
        int[] spatialKeyByPoiKeyIndex = new int[n];
        System.arraycopy(poiSpatialKeys, 0, spatialKeyByPoiKeyIndex, 0, n);

        long catInvOff = currentOffset;
        requireU32(catInvOff, "catInvOff");
        byte[] catInvBytes = buildInvertedIndex(catInvOff, catToPoiKeys, assignedPoiKeys, spatialKeyByPoiKeyIndex);
        writeFully(channel, ByteBuffer.wrap(catInvBytes));
        currentOffset += catInvBytes.length;

        long instateInvOff = currentOffset;
        requireU32(instateInvOff, "instateInvOff");
        byte[] instateInvBytes = buildInvertedIndex(
                instateInvOff, instateCatToPoiKeys, assignedPoiKeys, spatialKeyByPoiKeyIndex);
        writeFully(channel, ByteBuffer.wrap(instateInvBytes));
        currentOffset += instateInvBytes.length;

        long footerOff = currentOffset;
        requireU32(footerOff, "footerOff");

        // Finalize envelope + feature vector header + bitmap + descriptors + names at offset 0
        ByteBuffer hdr = ByteBuffer.allocate((int) dictAreaStart).order(ByteOrder.LITTLE_ENDIAN);
        writeEnvelopeHeader(hdr, "PF", (int) footerOff, minLonMicro, minLatMicro, maxLonMicro, maxLatMicro, (int) trailingSpatialOff);

        // Feature vector header at 76
        hdr.put((byte) attrCount);
        hdr.putInt((int) bitmapOff);
        hdr.putInt((int) descPrefixOff);
        hdr.putInt((int) namesPrefixOff);

        // Bitmap book at 89
        hdr.putInt(bitmapMasks.size());
        hdr.put((byte) 2);
        for (int mask : bitmapMasks) {
            hdr.putShort((short) mask);
        }

        // Descriptors (attrCount entries)
        hdr.put((byte) attrCount);
        for (int i = 0; i < attrCount; i++) {
            int p1 = 0;
            if (i == 1) p1 = (int) multiNameDictOff;
            else if (i == 7) p1 = (int) catCompDictOff;
            else if (i == actualAddrDescIdx) p1 = (int) actualAddrDictOff;
            else if (i == entryRoadDescIdx) p1 = (int) entryRoadDictOff;
            else if (i == wideCityDescIdx) p1 = (int) wideCityDictOff;
            else if (i == instateDescIdx) p1 = (int) scopeDictOff;
            int p2 = 0;
            if (i == 7) p2 = (int) catInvOff;
            else if (i == instateDescIdx) p2 = (int) instateInvOff;
            writeSectionDesc(hdr, descNames[i], descVersions[i], p1, p2);
        }

        // Names (attrCount entries)
        hdr.put((byte) attrCount);
        for (String shortName : shortNames) {
            putFixedStr(hdr, shortName, 32);
        }
        hdr.flip();
        channel.position(0L);
        writeFully(channel, hdr);

        // Compute streaming MD5 over [0, footerOff) and write 16-byte footer at footerOff
        byte[] md5 = computeChannelMd5(channel, footerOff);
        channel.position(footerOff);
        writeFully(channel, ByteBuffer.wrap(md5));
        return poiKeyByInput;
    }

    private static void registerBitmapMask(
            int mask, List<Integer> bitmapMasks, Map<Integer, Integer> selectorByMask) {
        if (!selectorByMask.containsKey(mask)) {
            selectorByMask.put(mask, bitmapMasks.size());
            bitmapMasks.add(mask);
        }
    }

    private static byte[] encodeEuAdminArea(
            String country, String state, String city, String langTag) {
        int count0 = (state != null && !state.isEmpty()) ? 1 : 0;
        int count1 = (city != null && !city.isEmpty()) ? 1 : 0;
        ByteArrayOutputStream out = new ByteArrayOutputStream(32);
        out.write(count0);
        out.write(count1);
        out.write(0);
        out.writeBytes(country.getBytes(StandardCharsets.UTF_8));
        out.write(0);
        byte[] langBytes = langTag.getBytes(StandardCharsets.UTF_8);
        if (count0 == 1) {
            out.writeBytes(langBytes);
            out.write(0);
            out.writeBytes(state.getBytes(StandardCharsets.UTF_8));
            out.write(0);
        }
        if (count1 == 1) {
            out.writeBytes(langBytes);
            out.write(0);
            out.writeBytes(city.getBytes(StandardCharsets.UTF_8));
            out.write(0);
        }
        return out.toByteArray();
    }

    static String normalizeScope(String fallbackCountry, String fallbackState, String rawStateCode) {
        return normalizeScope(fallbackCountry, fallbackState, null, rawStateCode);
    }

    static String normalizeScope(
            String fallbackCountry, String fallbackState, String rawCountryCode, String rawStateCode) {
        String normCountry = normalizeCountryPart(fallbackCountry, "USA");
        String normState = (fallbackState == null || fallbackState.isBlank())
                ? "NA"
                : fallbackState.trim().toUpperCase(Locale.ROOT);
        if (rawCountryCode != null && !rawCountryCode.isBlank()) {
            normCountry = normalizeCountryPart(rawCountryCode, normCountry);
        }
        if (rawStateCode == null || rawStateCode.isBlank()) {
            return normCountry + ":" + normState;
        }
        String trimmed = rawStateCode.trim();
        int colon = trimmed.indexOf(':');
        if (colon >= 0) {
            String cPart = normalizeCountryPart(trimmed.substring(0, colon), normCountry);
            String sPart = trimmed.substring(colon + 1).trim().toUpperCase(Locale.ROOT);
            if (sPart.isEmpty()) sPart = normState;
            return cPart + ":" + sPart;
        }
        return normCountry + ":" + trimmed.toUpperCase(Locale.ROOT);
    }

    private static String normalizeCountryPart(String raw, String fallback) {
        String norm = OsmInputReader.normalizeCountryCode(raw);
        return norm.isEmpty() ? fallback : norm;
    }

    private static String normalizeOptional(String s) {
        if (s == null) return null;
        String t = s.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    private static PhraseCorpus buildPhraseCorpus(
            List<String> texts, String emptyFallback, boolean isFiveBook) {
        List<String> phraseStrings = new ArrayList<>();
        Map<String, Integer> phraseIdMap = new LinkedHashMap<>();
        List<List<TextToken>> perPoiTokens = new ArrayList<>(texts.size());
        TreeSet<Byte> literalByteSet = new TreeSet<>();
        literalByteSet.add((byte) 0);
        boolean usedLiteralFallback = false;

        for (String rawText : texts) {
            if (rawText == null && isFiveBook) {
                perPoiTokens.add(List.of());
                continue;
            }
            String clean = (rawText == null || rawText.isBlank())
                    ? (emptyFallback.isEmpty() ? "POI" : emptyFallback)
                    : rawText.trim().replaceAll("\\s+", " ");
            String[] parts = clean.split(" ");
            List<TextToken> tokens = new ArrayList<>(parts.length);
            for (int i = 0; i < parts.length; i++) {
                boolean hasMore = (i + 1) < parts.length;
                String tok = hasMore ? (parts[i] + " ") : parts[i];
                Integer existingId = phraseIdMap.get(tok);
                if (existingId != null) {
                    tokens.add(new PhraseToken(existingId));
                } else if (phraseStrings.size() < MAX_PHRASE_DICT_TOKENS) {
                    int id = phraseStrings.size();
                    phraseStrings.add(tok);
                    phraseIdMap.put(tok, id);
                    tokens.add(new PhraseToken(id));
                } else {
                    usedLiteralFallback = true;
                    byte[] rawUtf8 = parts[i].getBytes(StandardCharsets.UTF_8);
                    ByteArrayOutputStream cleanWord = new ByteArrayOutputStream(rawUtf8.length);
                    for (byte b : rawUtf8) {
                        if (b != 0 && b != ' ') {
                            cleanWord.write(b);
                            literalByteSet.add(b);
                        }
                    }
                    if (hasMore) {
                        literalByteSet.add((byte) ' ');
                    }
                    tokens.add(new LiteralToken(cleanWord.toByteArray(), hasMore));
                }
            }
            perPoiTokens.add(tokens);
        }

        if (phraseStrings.isEmpty()) {
            String seed = emptyFallback.isEmpty() ? "Default" : emptyFallback;
            phraseStrings.add(seed);
            phraseIdMap.put(seed, 0);
        }
        if (!usedLiteralFallback) {
            literalByteSet.add((byte) 'A');
        }

        LsbPrefixBookBuilder.BuiltBook countsBook = buildCountsBook();
        List<byte[]> litSyms = new ArrayList<>(literalByteSet.size());
        for (byte b : literalByteSet) {
            litSyms.add(new byte[]{b});
        }
        LsbPrefixBookBuilder.BuiltBook literalBook = LsbPrefixBookBuilder.build(litSyms, 1, null);
        LsbPrefixBookBuilder.BuiltBook languageBook =
                LsbPrefixBookBuilder.build(List.of("ENG\0".getBytes(StandardCharsets.US_ASCII)), 4, null);
        List<byte[]> phraseIdSyms = new ArrayList<>(phraseStrings.size());
        for (int i = 0; i < phraseStrings.size(); i++) {
            phraseIdSyms.add(new byte[]{(byte) (i & 0xff), (byte) ((i >>> 8) & 0xff)});
        }
        LsbPrefixBookBuilder.BuiltBook phraseIdBook = LsbPrefixBookBuilder.build(phraseIdSyms, 2, null);

        byte[] dictBytes = isFiveBook
                ? buildPhraseDictionary5(phraseStrings, countsBook, literalBook, languageBook, phraseIdBook)
                : buildPhraseDictionary4(phraseStrings, countsBook, literalBook, languageBook, phraseIdBook);

        return new PhraseCorpus(dictBytes, countsBook, literalBook, languageBook, phraseIdBook, perPoiTokens);
    }

    private static void writePhraseStreamValue(
            LsbPrefixBookBuilder.LsbBitWriter bits,
            PhraseCorpus corpus,
            List<TextToken> tokens,
            boolean isFiveBook) {
        LsbPrefixBookBuilder.CodeEntry cnt1 = corpus.countsBook().lookup(new byte[]{1});
        LsbPrefixBookBuilder.CodeEntry cnt0 = corpus.countsBook().lookup(new byte[]{0});
        bits.writePrefixCode(cnt1.width(), cnt1.code());
        bits.writePrefixCode(cnt0.width(), cnt0.code());
        bits.writePrefixCode(cnt0.width(), cnt0.code());

        for (TextToken tok : tokens) {
            if (tok instanceof PhraseToken pt) {
                bits.writeBit(0);
                LsbPrefixBookBuilder.CodeEntry pid = corpus.phraseIdBook().lookup(
                        new byte[]{(byte) (pt.phraseId() & 0xff), (byte) ((pt.phraseId() >>> 8) & 0xff)});
                bits.writePrefixCode(pid.width(), pid.code());
            } else if (tok instanceof LiteralToken lt) {
                bits.writeBit(1);
                for (byte b : lt.utf8Bytes()) {
                    LsbPrefixBookBuilder.CodeEntry ce = corpus.literalBook().lookup(new byte[]{b});
                    bits.writePrefixCode(ce.width(), ce.code());
                }
                byte term = lt.hasMore() ? (byte) ' ' : (byte) 0;
                LsbPrefixBookBuilder.CodeEntry te = corpus.literalBook().lookup(new byte[]{term});
                bits.writePrefixCode(te.width(), te.code());
            }
        }

        LsbPrefixBookBuilder.CodeEntry eng = corpus.languageBook().lookup("ENG\0".getBytes(StandardCharsets.US_ASCII));
        bits.writePrefixCode(eng.width(), eng.code());
        if (isFiveBook) {
            bits.writeBit(0); // has_ref = false
            bits.writePrefixCode(cnt0.width(), cnt0.code()); // alt_presence = 0
        } else {
            bits.writePrefixCode(cnt0.width(), cnt0.code()); // untagged alt count = 0
            bits.writePrefixCode(cnt0.width(), cnt0.code()); // tagged alt count = 0
        }
    }

    private static LsbPrefixBookBuilder.BuiltBook buildCountsBook() {
        List<byte[]> syms = new ArrayList<>(4);
        for (int v = 0; v < 4; v++) syms.add(new byte[]{(byte) v});
        return LsbPrefixBookBuilder.build(syms, 1, new long[]{40, 40, 10, 10});
    }

    private static byte[] buildPhraseDictionary4(
            List<String> phrases,
            LsbPrefixBookBuilder.BuiltBook counts,
            LsbPrefixBookBuilder.BuiltBook literals,
            LsbPrefixBookBuilder.BuiltBook langs,
            LsbPrefixBookBuilder.BuiltBook phraseIds) {
        ByteArrayOutputStream pool = new ByteArrayOutputStream();
        int[] offsets = new int[phrases.size()];
        for (int i = 0; i < phrases.size(); i++) {
            offsets[i] = pool.size();
            pool.writeBytes(phrases.get(i).getBytes(StandardCharsets.UTF_8));
            pool.write(0);
        }
        byte[] poolBytes = pool.toByteArray();
        int booksSize = counts.encodedBytes().length + literals.encodedBytes().length
                + langs.encodedBytes().length + phraseIds.encodedBytes().length;
        int payloadBytes = booksSize + poolBytes.length;

        ByteBuffer out = ByteBuffer.allocate(22 + phrases.size() * 4 + payloadBytes).order(ByteOrder.LITTLE_ENDIAN);
        out.putShort((short) phrases.size());
        out.putInt(counts.encodedBytes().length);
        out.putInt(literals.encodedBytes().length);
        out.putInt(langs.encodedBytes().length);
        out.putInt(phraseIds.encodedBytes().length);
        out.putInt(payloadBytes);
        for (int off : offsets) out.putInt(off);
        out.put(counts.encodedBytes());
        out.put(literals.encodedBytes());
        out.put(langs.encodedBytes());
        out.put(phraseIds.encodedBytes());
        out.put(poolBytes);
        return out.array();
    }

    private static byte[] buildPhraseDictionary5(
            List<String> phrases,
            LsbPrefixBookBuilder.BuiltBook counts,
            LsbPrefixBookBuilder.BuiltBook literals,
            LsbPrefixBookBuilder.BuiltBook langs,
            LsbPrefixBookBuilder.BuiltBook phraseIds) {
        LsbPrefixBookBuilder.BuiltBook refIdBook = LsbPrefixBookBuilder.build(List.of(new byte[]{0, 0}), 2, null);

        ByteArrayOutputStream phrasePool = new ByteArrayOutputStream();
        int[] phraseOffsets = new int[phrases.size()];
        for (int i = 0; i < phrases.size(); i++) {
            phraseOffsets[i] = phrasePool.size();
            phrasePool.writeBytes(phrases.get(i).getBytes(StandardCharsets.UTF_8));
            phrasePool.write(0);
        }
        byte[] phrasePoolBytes = phrasePool.toByteArray();
        byte[] refPoolBytes = new byte[]{0}; // 1 empty reference string

        int booksSize = counts.encodedBytes().length + literals.encodedBytes().length
                + langs.encodedBytes().length + phraseIds.encodedBytes().length
                + refIdBook.encodedBytes().length;
        int payloadBytes = booksSize + phrasePoolBytes.length + refPoolBytes.length;

        ByteBuffer out = ByteBuffer.allocate(32 + phrases.size() * 4 + 4 + payloadBytes)
                .order(ByteOrder.LITTLE_ENDIAN);
        out.putShort((short) phrases.size());
        out.putShort((short) 1); // reference_count
        out.putInt(counts.encodedBytes().length);
        out.putInt(literals.encodedBytes().length);
        out.putInt(langs.encodedBytes().length);
        out.putInt(phraseIds.encodedBytes().length);
        out.putInt(refIdBook.encodedBytes().length);
        out.putInt(phrasePoolBytes.length);
        out.putInt(payloadBytes);
        for (int off : phraseOffsets) out.putInt(off);
        out.putInt(0); // reference_offsets[0]
        out.put(counts.encodedBytes());
        out.put(literals.encodedBytes());
        out.put(langs.encodedBytes());
        out.put(phraseIds.encodedBytes());
        out.put(refIdBook.encodedBytes());
        out.put(phrasePoolBytes);
        out.put(refPoolBytes);
        return out.array();
    }

    private static byte[] buildScopeDictionary(List<String> sortedScopes) {
        ByteArrayOutputStream textPool = new ByteArrayOutputStream();
        ByteArrayOutputStream rows = new ByteArrayOutputStream(sortedScopes.size() * 3);
        for (int i = 0; i < sortedScopes.size(); i++) {
            byte[] b = sortedScopes.get(i).getBytes(StandardCharsets.US_ASCII);
            if (b.length > 255) {
                b = Arrays.copyOf(b, 255);
            }
            rows.write(b.length);
            rows.write(i & 0xff);
            rows.write((i >>> 8) & 0xff);
            textPool.writeBytes(b);
        }
        byte[] rowBytes = rows.toByteArray();
        byte[] textBytes = textPool.toByteArray();
        ByteBuffer out = ByteBuffer.allocate(10 + rowBytes.length + textBytes.length).order(ByteOrder.LITTLE_ENDIAN);
        out.putShort((short) sortedScopes.size());
        out.putInt(rowBytes.length);
        out.putInt(textBytes.length);
        out.put(rowBytes);
        out.put(textBytes);
        return out.array();
    }

    private static byte[] buildEmptySpatialIndexTwoLevel(
            long baseOff, int sMicro, int wMicro, int nMicro, int eMicro) {
        ByteBuffer buf = ByteBuffer.allocate(50).order(ByteOrder.LITTLE_ENDIAN);
        buf.put((byte) 2);
        buf.putInt(sMicro);
        buf.putInt(wMicro);
        buf.putInt(nMicro);
        buf.putInt(eMicro);
        buf.putInt(15);
        buf.putInt(15);
        buf.putInt(0);
        buf.putInt((int) (baseOff + 33L));
        buf.put((byte) 20);
        buf.putInt(8192);
        buf.putInt(0);
        buf.putInt(0); // row_count = 0
        buf.putInt((int) (baseOff + 50L));
        return buf.array();
    }

    private static byte[] buildSpatialCell(
            long firstKey,
            long nextKey,
            long bodyStart,
            long bodyEnd,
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
        int keyWidth = keySpan == 0L ? 0 : (64 - Long.numberOfLeadingZeros(keySpan));

        long offSpan = bodyEnd - bodyStart;
        long offStep = count > 0 ? Long.divideUnsigned(offSpan, count) : 0L;
        int[] offDiffs = new int[count];
        int minOffDiff = Integer.MAX_VALUE;
        int maxOffDiff = Integer.MIN_VALUE;
        for (int i = 0; i < count; i++) {
            long pred = (bodyStart + offStep * i) & MAX_U32;
            int diff = (int) ((pred - recordOffsets[i]) & MAX_U32);
            offDiffs[i] = diff;
            if (diff < minOffDiff) minOffDiff = diff;
            if (diff > maxOffDiff) maxOffDiff = diff;
        }
        int offBias = count == 0 ? 0 : minOffDiff;
        long offResSpan = count == 0 ? 0L : ((long) maxOffDiff - (long) minOffDiff);
        int offWidth = offResSpan == 0L ? 0 : (64 - Long.numberOfLeadingZeros(offResSpan));

        MsbBitWriter bits = new MsbBitWriter();
        for (int i = 0; i < count; i++) {
            long kRes = (long) keyDiffs[i] - (long) keyBias;
            long oRes = (long) offDiffs[i] - (long) offBias;
            bits.writeBits(kRes, keyWidth);
            bits.writeBits(oRes, offWidth);
        }
        int packedBytes = (count * (keyWidth + offWidth) + 7) / 8;
        byte[] packedArr = bits.toByteArray();
        if (packedArr.length < packedBytes) {
            packedArr = Arrays.copyOf(packedArr, packedBytes);
        }

        ByteBuffer cell = ByteBuffer.allocate(36 + packedBytes).order(ByteOrder.LITTLE_ENDIAN);
        cell.putInt((int) firstKey);
        cell.putInt((int) bodyStart);
        cell.putInt((int) nextKey);
        cell.putInt((int) bodyEnd);
        cell.putInt(count);
        cell.putInt(keyWidth);
        cell.putInt(offWidth);
        cell.putInt(keyBias);
        cell.putInt(offBias);
        cell.put(packedArr, 0, packedBytes);
        return cell.array();
    }

    private static long writeMultiCellSpatialIndexTwoLevel(
            SeekableByteChannel channel,
            long baseOff,
            int sMicro,
            int wMicro,
            int nMicro,
            int eMicro,
            List<SpatialCellSpec> cells) throws IOException {
        int rowCount = cells.size();
        int lastCellCount = cells.get(rowCount - 1).encodedCell() != null
                ? ByteBuffer.wrap(cells.get(rowCount - 1).encodedCell())
                        .order(ByteOrder.LITTLE_ENDIAN).getInt(16)
                : 0;
        int terminalSlotKey = ((rowCount - 1) << 12) | (lastCellCount & 0xfff);
        long dirHeaderOff = baseOff + 33L;
        long dirRowsOff = baseOff + 50L;
        long cellsStartOff = dirRowsOff + rowCount * 8L;

        ByteBuffer headerAndDir = ByteBuffer.allocate(50 + rowCount * 8).order(ByteOrder.LITTLE_ENDIAN);
        headerAndDir.put((byte) 2);
        headerAndDir.putInt(sMicro);
        headerAndDir.putInt(wMicro);
        headerAndDir.putInt(nMicro);
        headerAndDir.putInt(eMicro);
        headerAndDir.putInt(15);
        headerAndDir.putInt(15);
        headerAndDir.putInt(0);
        headerAndDir.putInt((int) dirHeaderOff);
        headerAndDir.put((byte) 20);
        headerAndDir.putInt(8192);
        headerAndDir.putInt(terminalSlotKey);
        headerAndDir.putInt(rowCount);
        headerAndDir.putInt((int) dirRowsOff);

        long cellCursor = cellsStartOff;
        for (SpatialCellSpec spec : cells) {
            requireU32(cellCursor, "spatialCellOffset");
            headerAndDir.putInt((int) spec.firstKey());
            headerAndDir.putInt((int) cellCursor);
            cellCursor += spec.encodedCell().length;
        }
        headerAndDir.flip();
        writeFully(channel, headerAndDir);

        ByteArrayOutputStream ioChunk = new ByteArrayOutputStream(IO_BUFFER_BYTES);
        for (SpatialCellSpec spec : cells) {
            ioChunk.writeBytes(spec.encodedCell());
            if (ioChunk.size() >= IO_BUFFER_BYTES) {
                writeFully(channel, ByteBuffer.wrap(ioChunk.toByteArray()));
                ioChunk.reset();
            }
        }
        if (ioChunk.size() > 0) {
            writeFully(channel, ByteBuffer.wrap(ioChunk.toByteArray()));
        }
        return cellCursor - baseOff;
    }

    private static byte[] buildInvertedIndex(
            long baseOff,
            Map<Integer, List<Integer>> byCat,
            int[] assignedPoiKeys,
            int[] spatialKeys) {
        if (byCat.isEmpty()) {
            ByteBuffer buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
            buf.putInt(0);
            buf.putInt(0);
            buf.putInt(0);
            return buf.array();
        }

        // Build spatial key lookup for each assignedPoiKey via index:
        // assignedPoiKeys[i] == ((i / 256) << 12) | (i % 256), strictly monotonic in i!
        List<Map.Entry<Integer, List<Integer>>> entries = new ArrayList<>(byCat.entrySet());
        int totalBatches = 0;
        for (Map.Entry<Integer, List<Integer>> e : entries) {
            totalBatches += Math.max(1, (e.getValue().size() + MAX_INVERTED_BATCH_KEYS - 1) / MAX_INVERTED_BATCH_KEYS);
        }

        long pageOff = baseOff + 12L + 12L; // 1 index_page_ref
        long dirsStart = pageOff + 4L + entries.size() * 8L;
        long batchesStart = dirsStart + entries.size() * 4L + totalBatches * 12L;

        ByteArrayOutputStream dirOut = new ByteArrayOutputStream(entries.size() * 16);
        ByteArrayOutputStream batchOut = new ByteArrayOutputStream();
        ByteBuffer indexDirRefs = ByteBuffer.allocate(entries.size() * 8).order(ByteOrder.LITTLE_ENDIAN);
        int maxSpatialDirBytes = 0;

        int firstCatKey = entries.get(0).getKey();
        int lastCatKey = entries.get(entries.size() - 1).getKey();

        for (Map.Entry<Integer, List<Integer>> e : entries) {
            int catKey = e.getKey();
            List<Integer> keys = e.getValue();
            long dirOff = dirsStart + dirOut.size();
            requireU32(dirOff, "invertedDirOff");
            indexDirRefs.putInt(catKey);
            indexDirRefs.putInt((int) dirOff);

            int bCount = (keys.size() + MAX_INVERTED_BATCH_KEYS - 1) / MAX_INVERTED_BATCH_KEYS;
            int dirBytes = 4 + bCount * 12;
            if (dirBytes > maxSpatialDirBytes) {
                maxSpatialDirBytes = dirBytes;
            }
            ByteBuffer dir = ByteBuffer.allocate(dirBytes).order(ByteOrder.LITTLE_ENDIAN);
            dir.putInt(bCount);

            for (int b = 0; b < bCount; b++) {
                int s = b * MAX_INVERTED_BATCH_KEYS;
                int end = Math.min(keys.size(), s + MAX_INVERTED_BATCH_KEYS);
                List<Integer> subKeys = keys.subList(s, end);
                int minSp = spatialKeyForPoiKey(subKeys.get(0), assignedPoiKeys, spatialKeys);
                int maxSp = spatialKeyForPoiKey(subKeys.get(subKeys.size() - 1), assignedPoiKeys, spatialKeys);
                long batchOff = batchesStart + batchOut.size();
                requireU32(batchOff, "invertedBatchOff");

                dir.putInt(minSp);
                dir.putInt(maxSp);
                dir.putInt((int) batchOff);
                batchOut.writeBytes(buildCompressedBatch(subKeys));
            }
            dirOut.writeBytes(dir.array());
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteBuffer hdr = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN);
        hdr.putInt(1); // page_count
        hdr.putInt(maxSpatialDirBytes);
        hdr.putInt(4095); // max_batch_bytes stock constant
        // 1 index_page_ref
        hdr.putInt(firstCatKey);
        hdr.putInt(lastCatKey);
        hdr.putInt((int) pageOff);
        // index_page header
        hdr.putInt(entries.size());

        out.writeBytes(hdr.array());
        out.writeBytes(indexDirRefs.array());
        out.writeBytes(dirOut.toByteArray());
        out.writeBytes(batchOut.toByteArray());
        return out.toByteArray();
    }

    private static int spatialKeyForPoiKey(int poiKey, int[] assignedPoiKeys, int[] spatialKeys) {
        int cell = poiKey >>> 12;
        int slot = poiKey & 0xfff;
        int idx = cell * MAX_POIS_PER_CELL + slot;
        if (idx >= 0 && idx < assignedPoiKeys.length && assignedPoiKeys[idx] == poiKey) {
            return spatialKeys[idx];
        }
        return 0;
    }

    private static byte[] buildCompressedBatch(List<Integer> sortedKeys) {
        int n = sortedKeys.size();
        long first = Integer.toUnsignedLong(sortedKeys.get(0));
        long last = Integer.toUnsignedLong(sortedKeys.get(n - 1));
        long step = n > 1 ? Long.divideUnsigned((last - first) & MAX_U32, n - 1) : 0L;

        int[] diffs = new int[n];
        int minDiff = Integer.MAX_VALUE;
        int maxDiff = Integer.MIN_VALUE;
        for (int i = 1; i < n - 1; i++) {
            long pred = (first + step * i) & MAX_U32;
            long actual = Integer.toUnsignedLong(sortedKeys.get(i));
            int diff = (int) ((pred - actual) & MAX_U32);
            diffs[i] = diff;
            if (diff < minDiff) minDiff = diff;
            if (diff > maxDiff) maxDiff = diff;
        }
        int bias = n > 2 ? minDiff : 0;
        long span = n > 2 ? ((long) maxDiff - (long) minDiff) : 0L;
        int width = span == 0L ? 0 : (64 - Long.numberOfLeadingZeros(span));

        MsbBitWriter bits = new MsbBitWriter();
        for (int i = 1; i < n - 1; i++) {
            long res = (long) diffs[i] - (long) bias;
            bits.writeBits(res, width);
        }
        int packedBytes = n > 2 ? ((n - 2) * width + 7) / 8 : 0;
        byte[] packedArr = packedBytes > 0 ? Arrays.copyOf(bits.toByteArray(), packedBytes) : new byte[0];

        ByteBuffer out = ByteBuffer.allocate(16 + packedBytes).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt((int) first);
        out.putInt((int) last);
        out.putInt(bias);
        out.putInt(((n & 0xffffff) << 8) | (width & 0xff));
        out.put(packedArr);
        return out.array();
    }

    private static byte[] encodePackedBcdPhone(String digits) {
        String clean = digits.replaceAll("[^0-9]", "");
        if (clean.isEmpty()) return new byte[0];
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int len = clean.length();
        for (int i = 0; i < len; i += 2) {
            int hi = clean.charAt(i) - '0';
            int lo = (i + 1 < len) ? (clean.charAt(i + 1) - '0') : 0x0f;
            out.write((hi << 4) | lo);
        }
        if (len % 2 == 0) {
            out.write(0xff);
        }
        return out.toByteArray();
    }

    private static void writeVlqZigZag(OutputStream out, int signedVal) throws IOException {
        long u = Integer.toUnsignedLong((signedVal << 1) ^ (signedVal >> 31));
        byte[] tmp = new byte[5];
        int pos = 4;
        tmp[pos] = (byte) (u & 0x7f);
        u >>>= 7;
        while (u != 0) {
            pos--;
            tmp[pos] = (byte) ((u & 0x7f) | 0x80);
            u >>>= 7;
        }
        out.write(tmp, pos, 5 - pos);
    }

    private static void writeEnvelopeHeader(
            ByteBuffer out,
            String kind,
            int footerOff,
            int minLonMicro,
            int minLatMicro,
            int maxLonMicro,
            int maxLatMicro,
            int trailingOff) {
        out.put(new byte[]{(byte) 0xfe, 'D', 'M', 'T'});
        out.putInt(0x01000000);
        out.putInt(0x01000000);
        out.putInt(0);
        out.putInt(28);
        out.putInt(30);
        out.putInt(footerOff);
        out.putShort((short) 0);
        // outer_feature_table at 30
        out.putShort((short) 1);
        putFixedStr(out, kind, 16);
        out.putInt(52);
        // section_root at 52
        out.putInt(minLonMicro);
        out.putInt(minLatMicro);
        out.putInt(maxLonMicro);
        out.putInt(maxLatMicro);
        out.putInt(76);
        out.putInt(trailingOff);
    }

    private static void writeSectionDesc(ByteBuffer out, String name, int version, int p1, int p2) {
        putFixedStr(out, name, 32);
        out.putInt(version);
        out.putInt(p1);
        out.putInt(p2);
    }

    private static void putFixedStr(ByteBuffer out, String text, int width) {
        byte[] raw = text.getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < width; i++) {
            out.put(i < raw.length ? raw[i] : 0);
        }
    }

    private static void writeMd5Footer(ByteBuffer out, int footerOff) {
        try {
            byte[] arr = out.array();
            MessageDigest md = MessageDigest.getInstance("MD5");
            md.update(arr, 0, footerOff);
            out.position(footerOff);
            out.put(md.digest());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] computeChannelMd5(SeekableByteChannel ch, long len) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            ByteBuffer buf = ByteBuffer.allocate(1024 * 1024);
            ch.position(0L);
            long remaining = len;
            while (remaining > 0L) {
                buf.clear();
                if (remaining < buf.capacity()) {
                    buf.limit((int) remaining);
                }
                int n = ch.read(buf);
                if (n < 0) {
                    throw new IOException("Unexpected EOF while hashing TMDB stream");
                }
                buf.flip();
                md.update(buf);
                remaining -= n;
            }
            return md.digest();
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void writeFully(SeekableByteChannel ch, ByteBuffer buf) throws IOException {
        while (buf.hasRemaining()) {
            ch.write(buf);
        }
    }

    private static void requireU32(long offset, String label) {
        if (offset < 0L || offset > MAX_U32) {
            throw new IllegalStateException("Offset " + label + " exceeds 32-bit unsigned range: " + offset);
        }
    }

    private static final class InMemorySeekableChannel implements SeekableByteChannel {
        private byte[] data = new byte[4096];
        private int size;
        private int pos;
        private boolean open = true;

        @Override
        public int read(ByteBuffer dst) {
            if (pos >= size) return -1;
            int n = Math.min(dst.remaining(), size - pos);
            dst.put(data, pos, n);
            pos += n;
            return n;
        }

        @Override
        public int write(ByteBuffer src) {
            int n = src.remaining();
            int end = pos + n;
            if (end > data.length) {
                data = Arrays.copyOf(data, Math.max(data.length * 2, end));
            }
            src.get(data, pos, n);
            pos = end;
            if (end > size) size = end;
            return n;
        }

        @Override
        public long position() {
            return pos;
        }

        @Override
        public SeekableByteChannel position(long newPosition) {
            this.pos = (int) newPosition;
            return this;
        }

        @Override
        public long size() {
            return size;
        }

        @Override
        public SeekableByteChannel truncate(long newSize) {
            this.size = (int) Math.min(this.size, newSize);
            return this;
        }

        @Override
        public boolean isOpen() {
            return open;
        }

        @Override
        public void close() {
            open = false;
        }

        byte[] toByteArray() {
            return Arrays.copyOf(data, size);
        }
    }
}
