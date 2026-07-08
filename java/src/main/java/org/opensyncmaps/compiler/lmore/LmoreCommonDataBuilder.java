package org.opensyncmaps.compiler.lmore;

import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Self-hosted {@code lmore_data/common_data.binary} builder generating all 10 sections
 * without donor dependencies and strictly satisfying {@code FUN_103a0d88} allocation rules.
 */
public final class LmoreCommonDataBuilder {
    public record AdminSchemaKey(boolean hasLocality, boolean hasZip) {}

    public record BuiltCommonData(
            byte[] bytes,
            Map<AdminSchemaKey, Integer> adminSchemaIndex,
            Map<Integer, Integer> secondarySchemaIndex,
            Map<String, Integer> section8IndexByHighway,
            Map<String, Integer> speedStringIndex,
            Map<Integer, Integer> endpointClassIndexByTuple,
            Map<String, Integer> section7IndexByShieldKey) {

        public BuiltCommonData(
                byte[] bytes,
                Map<AdminSchemaKey, Integer> adminSchemaIndex,
                Map<Integer, Integer> secondarySchemaIndex,
                Map<String, Integer> section8IndexByHighway,
                Map<String, Integer> speedStringIndex,
                Map<Integer, Integer> endpointClassIndexByTuple) {
            this(bytes, adminSchemaIndex, secondarySchemaIndex, section8IndexByHighway,
                    speedStringIndex, endpointClassIndexByTuple, Map.of());
        }
    }

    private LmoreCommonDataBuilder() {}

    /**
     * Builds a complete {@code common_data.binary} covering US Eastern time rule (sec 0),
     * trivial calendar leaf (sec 1), %VD speed strings (sec 2), ENG/ENU language codes (sec 3/4),
     * admin schemas (sec 5/6), US road shield (sec 7), road-type flags (sec 8), and shortcut
     * endpoint classes (sec 9).
     */
    public static BuiltCommonData buildStandardNorthAmerica(
            List<String> speedStrings,
            List<byte[]> endpointTuples3Bytes) {
        return buildForRegion(RegionProfile.NAUC, speedStrings, endpointTuples3Bytes);
    }

    /**
     * Builds a complete {@code common_data.binary} for {@code regionProfile} ({@code NAUC}, {@code EU}, {@code ANZ})
     * covering time rules (sec 0), calendar leaf (sec 1), %VD speed strings (sec 2), literal/vocal
     * language codes (sec 3/4), admin schemas (sec 5/6), road shield key (sec 7), road-type flags (sec 8),
     * and shortcut endpoint classes (sec 9).
     */
    public static BuiltCommonData buildForRegion(
            RegionProfile regionProfile,
            List<String> speedStrings,
            List<byte[]> endpointTuples3Bytes) {
        return buildForRegion(regionProfile, speedStrings, endpointTuples3Bytes, List.of());
    }

    /**
     * Builds a complete {@code common_data.binary} for {@code regionProfile} with explicit Section 7
     * shield family entries derived from {@link RoutingSemantics.RouteShield} descriptors.
     */
    public static BuiltCommonData buildForRegionWithShields(
            RegionProfile regionProfile,
            List<String> speedStrings,
            List<byte[]> endpointTuples3Bytes,
            List<RoutingSemantics.RouteShield> shields) {
        List<String> keys = new ArrayList<>();
        if (shields != null) {
            for (RoutingSemantics.RouteShield s : shields) {
                if (s != null) {
                    keys.add(formatShieldKey(regionProfile, s));
                }
            }
        }
        return buildForRegion(regionProfile, speedStrings, endpointTuples3Bytes, keys);
    }

    /**
     * Formats a {@link RoutingSemantics.RouteShield} as an 11-digit {@code 01CCCSSSSSS}
     * Section 7 road-shield key for {@code regionProfile}.
     */
    public static String formatShieldKey(RegionProfile regionProfile, RoutingSemantics.RouteShield shield) {
        String countryNumeric = regionNumericCountryCode(regionProfile);
        int id = shield.shieldId();
        int family = id >= 11264 ? (id - 11264) : Math.max(0, id);
        return String.format(Locale.ROOT, "01%s%06d", countryNumeric, family % 1_000_000);
    }

    /**
     * Normalizes a marker string or raw 10/11-digit shield code into an 11-digit {@code 01CCCSSSSSS} key.
     */
    public static String normalizeShieldMarkerKey(RegionProfile regionProfile, String markerOrKey) {
        String countryNumeric = regionNumericCountryCode(regionProfile);
        if (markerOrKey == null || markerOrKey.isBlank()) {
            return "01" + countryNumeric + "000000";
        }
        String trimmed = markerOrKey.trim();
        if (trimmed.length() == 11 && isAllDigits(trimmed)) {
            return trimmed;
        }
        if (trimmed.length() == 10 && isAllDigits(trimmed)) {
            return "0" + trimmed;
        }
        if (isAllDigits(trimmed)) {
            long val = Long.parseLong(trimmed);
            if (val >= 11264 && val < 100_000) {
                return String.format(Locale.ROOT, "01%s%06d", countryNumeric, val - 11264);
            }
            return String.format(Locale.ROOT, "%011d", val % 100_000_000_000L);
        }
        RoutingSemantics.RouteRefClassification cls = RoutingSemantics.classifyRouteRef(trimmed);
        if (!cls.shields().isEmpty()) {
            return formatShieldKey(regionProfile, cls.shields().get(0));
        }
        return "01" + countryNumeric + "000000";
    }

    private static String regionNumericCountryCode(RegionProfile regionProfile) {
        if (regionProfile == null) {
            return "840";
        }
        return switch (regionProfile) {
            case EU -> "826";
            case ANZ -> "036";
            case NAUC -> "840";
        };
    }

    private static boolean isAllDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return !s.isEmpty();
    }

    /**
     * Builds a complete {@code common_data.binary} for {@code regionProfile} ({@code NAUC}, {@code EU}, {@code ANZ})
     * covering time rules (sec 0), calendar leaf (sec 1), %VD speed strings (sec 2), literal/vocal
     * language codes (sec 3/4), admin schemas (sec 5/6), Section 7 road shield family keys,
     * road-type flags (sec 8), and shortcut endpoint classes (sec 9).
     */
    public static BuiltCommonData buildForRegion(
            RegionProfile regionProfile,
            List<String> speedStrings,
            List<byte[]> endpointTuples3Bytes,
            List<String> shieldFamilyKeys) {
        byte[] sec0Rec = switch (regionProfile) {
            case EU -> encodeUtcTimeRule(60, 60);   // CET UTC+60m + 60m DST
            case ANZ -> encodeUtcTimeRule(600, 60); // AEST UTC+600m + 60m DST
            default -> encodeUsEasternTimeRule();
        };

        // Section 1: Minimal always-match calendar leaf (startMask=0, durMask=0)
        byte[] sec1Rec = new byte[]{0x00, 0x00, 0x00, 0x00};

        // Section 2: Directional speed strings (%VD=1/2/3)
        List<byte[]> sec2Records = new ArrayList<>();
        Map<String, Integer> speedIdx = new LinkedHashMap<>();
        List<String> effectiveSpeeds = speedStrings.isEmpty()
                ? List.of("45%VD=1", "65%VD=1", "80%VD=1", "105%VD=1")
                : speedStrings;
        for (String sp : effectiveSpeeds) {
            if (!speedIdx.containsKey(sp)) {
                speedIdx.put(sp, sec2Records.size());
                sec2Records.add((sp + "\0").getBytes(StandardCharsets.US_ASCII));
            }
        }

        // Section 3: Literal language code (4 bytes)
        List<byte[]> sec3Records = List.of((regionProfile.literalLang + "\0").getBytes(StandardCharsets.US_ASCII));
        // Section 4: Vocal language code (4 bytes)
        List<byte[]> sec4Records = List.of((regionProfile.vocalLang + "\0").getBytes(StandardCharsets.US_ASCII));

        // Section 5 & 6: Admin-tail schema shapes (State=slot 2, County=slot 5, Locality=slot 11, Zip=slot 20)
        // Generate all 4 (hasLocality x hasZip) shapes so any road in any admin tier resolves cleanly.
        Map<AdminSchemaKey, Integer> adminIdxMap = new LinkedHashMap<>();
        Map<Integer, Integer> secondaryIdxMap = new LinkedHashMap<>();
        List<byte[]> sec5Records = new ArrayList<>();
        List<byte[]> sec6Records = new ArrayList<>();
        sec6Records.add(new byte[6]); // idx 0: empty secondary triple

        for (boolean hasLoc : new boolean[]{false, true}) {
            for (boolean hasZip : new boolean[]{false, true}) {
                byte[] s5 = new byte[19];
                s5[2] = 1; // Slot 2: State
                s5[5] = 1; // Slot 5: County
                if (hasLoc) {
                    s5[11] = 1; // Slot 11: Locality
                }
                if (hasZip) {
                    s5[18] = 1; // Has secondary sec6 triple
                    int secIdx = sec6Records.size();
                    ByteBuffer b6 = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN);
                    b6.putShort((short) 0); // slot 18
                    b6.putShort((short) 0); // slot 19
                    b6.putShort((short) 1); // slot 20: ZIP
                    sec6Records.add(b6.array());
                    secondaryIdxMap.put(sec5Records.size(), secIdx);
                }
                adminIdxMap.put(new AdminSchemaKey(hasLoc, hasZip), sec5Records.size());
                sec5Records.add(s5);
            }
        }

        // Section 7: Road shield family keys ("01CCCSSSSSS\0" = 12 bytes per entry)
        List<byte[]> sec7Records = new ArrayList<>();
        Map<String, Integer> sec7IdxMap = new LinkedHashMap<>();
        Set<String> normalizedShieldKeys = new LinkedHashSet<>();
        if (shieldFamilyKeys != null) {
            for (String rawKey : shieldFamilyKeys) {
                if (rawKey != null && !rawKey.isBlank()) {
                    normalizedShieldKeys.add(normalizeShieldMarkerKey(regionProfile, rawKey));
                }
            }
        }
        if (normalizedShieldKeys.isEmpty()) {
            normalizedShieldKeys.add("01" + regionNumericCountryCode(regionProfile) + "000000");
        }
        for (String key : normalizedShieldKeys) {
            sec7IdxMap.put(key, sec7Records.size());
            sec7Records.add((key + "\0").getBytes(StandardCharsets.US_ASCII));
        }

        // Section 8: 2-byte attr_flag_entry records matching TransformRoadTypeKey -> RFTypeTransTable
        // Highway=2 -> (b=0, a=1, c=0 => 0x0001); Ramp=1 -> (b=0, a=5, c=0 => 0x0005);
        // Arterial=4 -> (b=2, a=1, c=3 => 0x0321); LocalStreet=0 -> (b=2, a=1, c=0 => 0x0021)
        Map<String, Integer> hwSec8 = new LinkedHashMap<>();
        byte[] sec8Bytes = new byte[4 * 2];
        writeLe16(sec8Bytes, 0, 0x0001); // 0: Highway
        writeLe16(sec8Bytes, 2, 0x0005); // 1: Ramp
        writeLe16(sec8Bytes, 4, 0x0321); // 2: Arterial
        writeLe16(sec8Bytes, 6, 0x0021); // 3: LocalStreet
        hwSec8.put("motorway", 0);
        hwSec8.put("trunk", 0);
        hwSec8.put("motorway_link", 1);
        hwSec8.put("trunk_link", 1);
        hwSec8.put("primary", 2);
        hwSec8.put("primary_link", 2);
        hwSec8.put("secondary", 2);
        hwSec8.put("secondary_link", 2);
        hwSec8.put("tertiary", 3);
        hwSec8.put("tertiary_link", 3);
        hwSec8.put("unclassified", 3);
        hwSec8.put("residential", 3);
        hwSec8.put("living_street", 3);
        hwSec8.put("service", 3);

        // Section 9: 3-byte compressed shortcut endpoint classes
        List<byte[]> sec9List = new ArrayList<>();
        Map<Integer, Integer> epMap = new LinkedHashMap<>();
        if (endpointTuples3Bytes == null || endpointTuples3Bytes.isEmpty()) {
            sec9List.add(new byte[]{0x10, 0x45, 0x00});
        } else {
            for (byte[] rec : endpointTuples3Bytes) {
                int key = ((rec[0] & 0xff) << 16) | ((rec[1] & 0xff) << 8) | (rec[2] & 0xff);
                if (!epMap.containsKey(key)) {
                    epMap.put(key, sec9List.size());
                    sec9List.add(Arrays.copyOf(rec, 3));
                }
            }
        }
        byte[] sec9Bytes = new byte[sec9List.size() * 3];
        for (int i = 0; i < sec9List.size(); i++) {
            System.arraycopy(sec9List.get(i), 0, sec9Bytes, i * 3, 3);
        }

        byte[][] bodies = {
                encodeOffsetSection(List.of(sec0Rec)),
                encodeOffsetSection(List.of(sec1Rec)),
                encodeOffsetSection(sec2Records),
                encodeOffsetSection(sec3Records),
                encodeOffsetSection(sec4Records),
                encodeOffsetSection(sec5Records),
                encodeOffsetSection(sec6Records),
                encodeOffsetSection(sec7Records),
                sec8Bytes,
                sec9Bytes
        };
        int[] counts = {
                1,
                1,
                sec2Records.size(),
                sec3Records.size(),
                sec4Records.size(),
                sec5Records.size(),
                sec6Records.size(),
                sec7Records.size(),
                4,
                sec9List.size()
        };

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteBuffer hdr = ByteBuffer.allocate(80).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < 10; i++) {
            if (i < 8 && bodies[i].length <= counts[i] * 4) {
                throw new IllegalStateException("Section " + i + " violates byteLength > count*4");
            }
            if (i >= 8 && bodies[i].length == 0) {
                throw new IllegalStateException("Fixed section " + i + " must be non-empty");
            }
            hdr.putInt(counts[i]);
            hdr.putInt(bodies[i].length);
        }
        out.writeBytes(hdr.array());
        for (byte[] body : bodies) {
            out.writeBytes(body);
        }
        return new BuiltCommonData(
                out.toByteArray(), adminIdxMap, secondaryIdxMap, hwSec8, speedIdx, epMap, sec7IdxMap);
    }

    private static byte[] encodeUsEasternTimeRule() {
        // UTC-300 min (-5h), DST +60 min (+1h), leaf calendar predicate over Month+NthWeekday+Hour
        // Month bit=1 (0x002), NthWeekday bit=6 (0x040), Hour bit=8 (0x100) => 0x0142
        // NthWeekday = 10 * week + weekday (1=Sun): 2nd Sun = 21 (0x15), 1st Sun = 11 (0x0b)
        return new byte[]{
                (byte) 0xd4, (byte) 0xfe, // s2le -300
                0x3c,                     // s1 +60
                0x01, 0x42, 3, 21, 2,     // LEAF start: Month=3 (Mar), NthWeekday=21 (2nd Sun), Hour=2
                0x01, 0x42, 11, 11, 2     // dur/end: Month=11 (Nov), NthWeekday=11 (1st Sun), Hour=2
        };
    }

    private static byte[] encodeUtcTimeRule(int utcOffsetMin, int dstMin) {
        return new byte[]{
                (byte) (utcOffsetMin & 0xff), (byte) ((utcOffsetMin >>> 8) & 0xff),
                (byte) (dstMin & 0xff),
                0x01, 0x42, 3, 41, 2,     // 4th Sun = 41 (0x29)
                0x01, 0x42, 10, 41, 3
        };
    }

    private static byte[] encodeOffsetSection(List<byte[]> records) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteBuffer offsets = ByteBuffer.allocate(records.size() * 4).order(ByteOrder.LITTLE_ENDIAN);
        int cum = 0;
        for (byte[] rec : records) {
            cum += rec.length;
            offsets.putInt(cum);
        }
        out.writeBytes(offsets.array());
        for (byte[] rec : records) {
            out.writeBytes(rec);
        }
        return out.toByteArray();
    }

    private static void writeLe16(byte[] dst, int off, int val) {
        dst[off] = (byte) (val & 0xff);
        dst[off + 1] = (byte) ((val >>> 8) & 0xff);
    }
}
