package org.opensyncmaps.compiler.routing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.opensyncmaps.compiler.card.RegionProfile;

/**
 * Passenger-car OSM routing semantics, direction planning, roundabout detection,
 * and native Wolverine tuple/speed attribute resolution.
 *
 * <p>Implements the base contract from {@code docs/24-osm-routing-semantics.md} and the
 * native DLL findings on {@code SubType == 0} roundabout cues ({@code 0x105d9148} /
 * {@code 0x105d2634}) and turn-restriction class codes ({@code 0x104ce008}).
 */
public final class RoutingSemantics {
    public enum Decision { ALLOW, DENY, JOURNEY_DEPENDENT, UNRESOLVED }

    public record AccessResult(String decisionCategory, Decision decision, String selectedKey, String predicate) {}

    public record DirectionPlan(boolean forward, boolean reverse, boolean reversedStorage) {}

    public record Policy(
            boolean strictUnresolved,
            boolean inferMotorwayOneway,
            boolean inferRoundaboutOneway,
            boolean allowDestinationAccess,
            boolean inferTrunkLinkOneway,
            RegionProfile regionProfile
    ) {
        public Policy(
                boolean strictUnresolved,
                boolean inferMotorwayOneway,
                boolean inferRoundaboutOneway,
                boolean allowDestinationAccess) {
            this(strictUnresolved, inferMotorwayOneway, inferRoundaboutOneway, allowDestinationAccess,
                    false, RegionProfile.NAUC);
        }

        public static Policy strict() {
            return new Policy(true, false, false, false, false, RegionProfile.NAUC);
        }

        public static Policy strict(RegionProfile region) {
            return new Policy(true, false, false, false, false,
                    region != null ? region : RegionProfile.NAUC);
        }

        public static Policy ncPassengerCarDefault() {
            return forRegion(RegionProfile.NAUC);
        }

        /**
         * Returns explicit jurisdiction routing defaults for {@code region}.
         *
         * <ul>
         *   <li>{@code NAUC}: motorway + roundabout implicit {@code oneway=yes}; trunk remains 2-way unless tagged.</li>
         *   <li>{@code EU} / {@code ANZ}: motorway + {@code trunk_link} + roundabout implicit {@code oneway=yes}, plus metric default speeds.</li>
         * </ul>
         */
        public static Policy forRegion(RegionProfile region) {
            RegionProfile profile = region != null ? region : RegionProfile.NAUC;
            return switch (profile) {
                case NAUC -> new Policy(false, true, true, true, false, RegionProfile.NAUC);
                case EU -> new Policy(false, true, true, true, true, RegionProfile.EU);
                case ANZ -> new Policy(false, true, true, true, true, RegionProfile.ANZ);
            };
        }
    }

    /** Resolved native 4-byte road attribute tuple matching Table 3 + 0x10397978/a2c/a88. */
    public record RoadAttributes(
            int roadType,
            int subType,
            int speedCategory,
            int priority,
            boolean roundabout
    ) {
        public byte[] toTuple4Bytes(boolean hasTailEntries, int dirFlags) {
            byte b0 = 0x00;
            byte b1 = (byte) ((speedCategory & 0x0f) | ((priority & 0x07) << 4));
            // 0x10397978: RoadType = byte2 & 0x0f; 0x10397a2c: SubType = (byte2 >> 4) & 0x0f
            byte b2 = (byte) ((roadType & 0x0f) | ((subType & 0x0f) << 4));
            byte b3 = (byte) (0x40 | (hasTailEntries ? 0x80 : 0x00));
            return new byte[]{b0, b1, b2, b3};
        }

        public int classByte() {
            return (roadType & 0x0f) | ((subType & 0x0f) << 4);
        }
    }

    private RoutingSemantics() {}

    public static AccessResult resolveAccess(Map<String, String> tags, Policy policy) {
        for (String key : List.of("motorcar", "motor_vehicle", "vehicle", "access")) {
            String value = tags.get(key);
            if (value == null) {
                continue;
            }
            String v = value.trim().toLowerCase(Locale.ROOT);
            return switch (v) {
                case "yes", "permissive", "designated" -> new AccessResult(v, Decision.ALLOW, key, "");
                case "no", "agricultural", "forestry" -> new AccessResult(v, Decision.DENY, key, "");
                case "private", "customers", "delivery" -> new AccessResult(
                        v,
                        Decision.DENY,
                        key,
                        "requires_explicit_permission; profile supplies none"
                );
                case "destination" -> new AccessResult(
                        v,
                        policy.allowDestinationAccess() ? Decision.JOURNEY_DEPENDENT : Decision.UNRESOLVED,
                        key,
                        "necessary endpoint access/egress; soft gate"
                );
                default -> new AccessResult(v, Decision.UNRESOLVED, key, "");
            };
        }
        String highway = tags.getOrDefault("highway", "");
        if (!highway.isEmpty() && isDefaultMotorcarDrivableHighway(highway)) {
            return new AccessResult("implicit_highway", Decision.ALLOW, "highway", "");
        }
        return new AccessResult("unspecified", Decision.UNRESOLVED, "", "");
    }

    public static boolean isDefaultMotorcarDrivableHighway(String highway) {
        return switch (highway) {
            case "motorway", "motorway_link",
                 "trunk", "trunk_link",
                 "primary", "primary_link",
                 "secondary", "secondary_link",
                 "tertiary", "tertiary_link",
                 "unclassified", "residential", "living_street", "service", "road" -> true;
            default -> false;
        };
    }

    /**
     * Resolves directional legality without inferring missing defaults unless permitted by {@code policy}.
     */
    public static DirectionPlan planDirection(Map<String, String> tags, Policy policy) {
        String oneway = tags.get("oneway");
        String highway = tags.getOrDefault("highway", "");
        String junction = tags.getOrDefault("junction", "");

        if (oneway == null) {
            if ("roundabout".equals(junction) || "circular".equals(junction)) {
                if (!policy.inferRoundaboutOneway()) {
                    throw new IllegalArgumentException("IMPLIED_DIRECTION_UNRESOLVED: roundabout lacks explicit oneway");
                }
                return new DirectionPlan(true, false, false);
            }
            if ("motorway".equals(highway) || "motorway_link".equals(highway)) {
                if (!policy.inferMotorwayOneway()) {
                    throw new IllegalArgumentException("IMPLIED_DIRECTION_UNRESOLVED: motorway lacks explicit oneway");
                }
                return new DirectionPlan(true, false, false);
            }
            if ("trunk_link".equals(highway) && policy.inferTrunkLinkOneway()) {
                return new DirectionPlan(true, false, false);
            }
            if ("trunk".equals(highway)
                    && policy.regionProfile() == RegionProfile.EU
                    && "yes".equalsIgnoreCase(tags.get("motorroad"))
                    && "yes".equalsIgnoreCase(tags.get("dual_carriageway"))) {
                return new DirectionPlan(true, false, false);
            }
            return new DirectionPlan(true, true, false);
        }

        return switch (oneway.trim().toLowerCase(Locale.ROOT)) {
            case "yes", "true", "1" -> new DirectionPlan(true, false, false);
            case "-1", "reverse" -> new DirectionPlan(false, true, false);
            case "no", "false", "0" -> new DirectionPlan(true, true, false);
            default -> {
                if (policy.strictUnresolved()) {
                    throw new IllegalArgumentException("Unsupported oneway value: " + oneway);
                }
                // Reversible, alternating, and unknown oneway tags stay traversable in non-strict builds.
                yield new DirectionPlan(true, true, false);
            }
        };
    }

    /**
     * Splits a closed OSM roundabout way at all junction vertices so Wolverine receives directed
     * acyclic ring segments ({@code SubType == 0}, never closed self-loops).
     */
    public static List<List<Long>> splitClosedRoundaboutWay(List<Long> nodeIds, java.util.Set<Long> junctionNodeIds) {
        if (nodeIds.size() < 4 || !nodeIds.get(0).equals(nodeIds.get(nodeIds.size() - 1))) {
            return List.of(List.copyOf(nodeIds));
        }
        List<Integer> splitIdx = new ArrayList<>();
        for (int i = 0; i < nodeIds.size() - 1; i++) {
            if (junctionNodeIds.contains(nodeIds.get(i))) {
                splitIdx.add(i);
            }
        }
        if (splitIdx.size() < 2) {
            // Split at least once near midpoint if single junction so owner != target
            int mid = (nodeIds.size() - 1) / 2;
            int first = splitIdx.isEmpty() ? 0 : splitIdx.get(0);
            int second = (first + mid) % (nodeIds.size() - 1);
            splitIdx = first < second ? List.of(first, second) : List.of(second, first);
        }

        int ringLen = nodeIds.size() - 1;
        List<List<Long>> chains = new ArrayList<>(splitIdx.size());
        for (int s = 0; s < splitIdx.size(); s++) {
            int start = splitIdx.get(s);
            int end = splitIdx.get((s + 1) % splitIdx.size());
            List<Long> seg = new ArrayList<>();
            int cur = start;
            while (true) {
                seg.add(nodeIds.get(cur));
                if (cur == end && seg.size() > 1) {
                    break;
                }
                cur = (cur + 1) % ringLen;
                if (cur == end) {
                    seg.add(nodeIds.get(cur));
                    break;
                }
            }
            chains.add(seg);
        }
        return chains;
    }

    /**
     * Maps OSM tags to native Wolverine {@code (RoadType, SubType, SpeedCategory, Priority)}.
     * Crucially forces {@code SubType = 0} (and never {@code RoadType = 8}) on roundabouts so
     * {@code TemplateRoundAbout::match} ({@code 0x105d9148}) and {@code RotaryExitProcessor}
     * ({@code 0x105d2634}) emit real enter/exit roundabout maneuver cues.
     */
    public static RoadAttributes classifyRoad(Map<String, String> tags) {
        return classifyRoad(tags, RegionProfile.NAUC);
    }

    /**
     * Region-aware road attribute classification using jurisdiction default speeds when {@code maxspeed} is absent.
     */
    public static RoadAttributes classifyRoad(Map<String, String> tags, RegionProfile region) {
        String highway = tags.getOrDefault("highway", "unclassified");
        boolean isRoundabout = "roundabout".equals(tags.get("junction")) || "circular".equals(tags.get("junction"));
        boolean isLink = highway.endsWith("_link");

        int roadType = switch (highway) {
            case "motorway", "motorway_link" -> 0;
            case "trunk", "trunk_link" -> 1;
            case "primary", "primary_link" -> 2;
            case "secondary", "secondary_link" -> 3;
            case "tertiary", "tertiary_link" -> 4;
            case "unclassified" -> 5;
            case "residential", "living_street" -> 6;
            case "service", "road" -> 7;
            default -> 6;
        };

        int subType = isRoundabout ? 0 : (isLink ? 3 : 1);
        if (isRoundabout && roadType == 8) {
            roadType = 7; // 10501ad4 / 105bd5f8 rejects RoadType == 8 on roundabouts/exits
        }
        int speedCat = estimateSpeedCategory(highway, tags.get("maxspeed"), region);
        int priority = switch (roadType) {
            case 0, 1 -> 1;
            case 2, 3 -> 2;
            case 4 -> 3;
            default -> 4;
        };
        return new RoadAttributes(roadType, subType, speedCat, priority, isRoundabout);
    }

    /**
     * Returns regional default speed in km/h for an OSM {@code highway} class when {@code maxspeed} is absent.
     *
     * <p>EU and ANZ use metric statutory defaults (50/80/100/120/130 km/h tiers); NAUC uses US/CA
     * imperial-derived equivalents.
     */
    public static int defaultSpeedKph(String highway, RegionProfile region) {
        String hw = highway == null ? "" : highway.trim().toLowerCase(Locale.ROOT);
        RegionProfile profile = region != null ? region : RegionProfile.NAUC;
        return switch (profile) {
            case EU -> switch (hw) {
                case "motorway" -> 130;
                case "trunk" -> 120;
                case "primary" -> 100;
                case "motorway_link", "trunk_link", "primary_link",
                     "secondary", "secondary_link", "tertiary" -> 80;
                case "tertiary_link", "unclassified", "residential", "road" -> 50;
                case "living_street" -> 20;
                case "service" -> 15;
                default -> 50;
            };
            case ANZ -> switch (hw) {
                case "motorway" -> 110;
                case "trunk" -> 100;
                case "primary", "secondary",
                     "motorway_link", "trunk_link" -> 80;
                case "primary_link", "secondary_link", "tertiary" -> 60;
                case "tertiary_link", "unclassified", "residential", "road" -> 50;
                case "living_street" -> 20;
                case "service" -> 15;
                default -> 50;
            };
            case NAUC -> switch (hw) {
                case "motorway" -> 105;
                case "trunk", "primary" -> 80;
                case "motorway_link", "trunk_link" -> 70;
                case "secondary", "primary_link" -> 65;
                case "tertiary", "secondary_link" -> 55;
                case "residential", "living_street", "tertiary_link", "unclassified" -> 40;
                case "service" -> 15;
                default -> 45;
            };
        };
    }

    /** Parses OSM maxspeed to integer km/h, or null if absent/unparseable. */
    public static Integer parseMaxSpeedKmh(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith("mph")) {
            try {
                double mph = Double.parseDouble(s.substring(0, s.length() - 3).trim());
                return (int) Math.round(mph * 1.60934);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        if (s.endsWith("km/h") || s.endsWith("kmh")) {
            s = s.replace("km/h", "").replace("kmh", "").trim();
        }
        try {
            int val = (int) Math.round(Double.parseDouble(s));
            return val > 0 ? Math.min(255, val) : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** Formats directional speed string matching {@code common_data.binary} Section 2 (%VD=1/2/3). */
    public static String formatCommonDataSpeedString(Integer forwardKmh, Integer reverseKmh) {
        if (forwardKmh == null && reverseKmh == null) {
            return null;
        }
        if (forwardKmh != null && reverseKmh != null) {
            if (forwardKmh.equals(reverseKmh)) {
                return forwardKmh + "%VD=1";
            }
            return forwardKmh + "%VD=2|" + reverseKmh + "%VD=3";
        }
        if (forwardKmh != null) {
            return forwardKmh + "%VD=2";
        }
        return reverseKmh + "%VD=3";
    }

    private static int estimateSpeedCategory(String highway, String maxspeed, RegionProfile region) {
        Integer kmh = parseMaxSpeedKmh(maxspeed);
        if (kmh != null) {
            return speedCategoryForKph(kmh);
        }
        if (region != null && region != RegionProfile.NAUC) {
            return speedCategoryForKph(defaultSpeedKph(highway, region));
        }
        return switch (highway) {
            case "motorway" -> 2;
            case "trunk", "motorway_link" -> 3;
            case "primary", "trunk_link" -> 4;
            case "secondary", "primary_link" -> 5;
            case "tertiary", "secondary_link" -> 6;
            default -> 7;
        };
    }

    private static int speedCategoryForKph(int kmh) {
        if (kmh >= 110) return 2;
        if (kmh >= 90) return 3;
        if (kmh >= 70) return 4;
        if (kmh >= 50) return 5;
        if (kmh >= 35) return 6;
        return 7;
    }

    // --- Route shield classification (donor-confirmed MarkerFamilyUSInterstate IDs) ---

    public static final int DEFAULT_INTERSTATE_SHIELD_ID = 11364;
    public static final int DEFAULT_US_HIGHWAY_SHIELD_ID = 11464;
    private static final Pattern ROUTE_REF_PATTERN = Pattern.compile("^([A-Za-z]{1,3})\\s+(\\d+[A-Za-z]?)\\b");

    public static final Map<String, Integer> US_STATE_ROUTE_SHIELD_IDS = Map.ofEntries(
            Map.entry("AL", 11564), Map.entry("AK", 11565), Map.entry("AZ", 11566), Map.entry("AR", 11567), Map.entry("CA", 11568),
            Map.entry("CO", 11569), Map.entry("CT", 11570), Map.entry("DE", 11571), Map.entry("FL", 11572), Map.entry("GA", 11573),
            Map.entry("HI", 11574), Map.entry("ID", 11575), Map.entry("IL", 11576), Map.entry("IN", 11577), Map.entry("IA", 11578),
            Map.entry("KS", 11579), Map.entry("KY", 11580), Map.entry("LA", 11581), Map.entry("ME", 11582), Map.entry("MD", 11583),
            Map.entry("MA", 11584), Map.entry("MI", 11585), Map.entry("MN", 11586), Map.entry("MS", 11587), Map.entry("MO", 11588),
            Map.entry("MT", 11589), Map.entry("NE", 11590), Map.entry("NV", 11591), Map.entry("NH", 11592), Map.entry("NJ", 11593),
            Map.entry("NM", 11594), Map.entry("NY", 11595), Map.entry("NC", 11596), Map.entry("ND", 11597), Map.entry("OH", 11598),
            Map.entry("OK", 11599), Map.entry("OR", 11601), Map.entry("PA", 11602), Map.entry("RI", 11603), Map.entry("SC", 11604),
            Map.entry("SD", 11605), Map.entry("TN", 11606), Map.entry("TX", 11608), Map.entry("UT", 11609), Map.entry("VT", 11610),
            Map.entry("VA", 11612), Map.entry("WA", 11613), Map.entry("DC", 11614), Map.entry("WV", 11615), Map.entry("WI", 11616),
            Map.entry("WY", 11617), Map.entry("PR", 11618));

    public enum ShieldClass { INTERSTATE, US_HIGHWAY, STATE_ROUTE }

    public record RouteShield(String ref, ShieldClass shieldClass, int shieldId) {}

    public record RouteRefClassification(List<RouteShield> shields, List<String> unclassified) {}

    /** Classifies semicolon-delimited OSM {@code ref} tokens into donor-confirmed shield IDs. */
    public static RouteRefClassification classifyRouteRef(String rawRef) {
        if (rawRef == null || rawRef.trim().isEmpty()) {
            return new RouteRefClassification(List.of(), List.of());
        }
        List<RouteShield> shields = new ArrayList<>();
        List<String> unclassified = new ArrayList<>();
        for (String tokRaw : rawRef.trim().split(";")) {
            String tok = tokRaw.trim();
            if (tok.isEmpty()) continue;
            Matcher m = ROUTE_REF_PATTERN.matcher(tok);
            if (!m.find()) {
                unclassified.add(tok);
                continue;
            }
            String prefix = m.group(1).toUpperCase(Locale.ROOT);
            switch (prefix) {
                case "I" -> shields.add(new RouteShield(tok, ShieldClass.INTERSTATE, DEFAULT_INTERSTATE_SHIELD_ID));
                case "US" -> shields.add(new RouteShield(tok, ShieldClass.US_HIGHWAY, DEFAULT_US_HIGHWAY_SHIELD_ID));
                default -> {
                    Integer stId = prefix.length() == 2 ? US_STATE_ROUTE_SHIELD_IDS.get(prefix) : null;
                    if (stId != null) {
                        shields.add(new RouteShield(tok, ShieldClass.STATE_ROUTE, stId));
                    } else {
                        unclassified.add(tok);
                    }
                }
            }
        }
        return new RouteRefClassification(shields, unclassified);
    }

    // --- Routing-semantics diagnostics & strict verification gate ---

    public record SemanticDiagnostic(
            String code,
            String property,
            String sourceKind,
            long sourceId,
            String detail,
            Map<String, String> tags) {}

    public static final class SemanticReport {
        public final String contract = "osm-routing-semantics/v0";
        public final String profile = "NC-passenger-car-no-permissions/v0";
        public final String region;
        public final int waysChecked;
        public final int restrictionsChecked;
        public final List<SemanticDiagnostic> diagnostics;

        public SemanticReport(
                String region,
                int waysChecked,
                int restrictionsChecked,
                List<SemanticDiagnostic> diagnostics) {
            this.region = region;
            this.waysChecked = waysChecked;
            this.restrictionsChecked = restrictionsChecked;
            this.diagnostics = List.copyOf(diagnostics);
        }

        public boolean passed() {
            return diagnostics.isEmpty();
        }

        public String status() {
            return passed() ? "verified" : "rejected";
        }

        public Map<String, Integer> countsByCode() {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (SemanticDiagnostic d : diagnostics) {
                counts.merge(d.code(), 1, Integer::sum);
            }
            return counts;
        }

        public String summary(int maxSampleLines) {
            StringBuilder sb = new StringBuilder();
            sb.append("Routing Semantics Report (").append(contract).append("): status=").append(status())
                    .append(", region=").append(region)
                    .append(", ways=").append(waysChecked)
                    .append(", restrictions=").append(restrictionsChecked)
                    .append(", diagnostics=").append(diagnostics.size()).append('\n');
            for (Map.Entry<String, Integer> e : countsByCode().entrySet()) {
                sb.append("  ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');
            }
            int limit = Math.min(maxSampleLines, diagnostics.size());
            for (int i = 0; i < limit; i++) {
                SemanticDiagnostic d = diagnostics.get(i);
                sb.append("  [").append(d.code()).append("] ").append(d.sourceKind()).append('/').append(d.sourceId())
                        .append(" (").append(d.property()).append("): ").append(d.detail()).append('\n');
            }
            return sb.toString();
        }

        public void writeReports(Path dir) throws IOException {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("summary.txt"), summary(50), StandardCharsets.UTF_8);
            StringBuilder json = new StringBuilder();
            json.append("{\n");
            json.append("  \"contract\": \"").append(escapeJson(contract)).append("\",\n");
            json.append("  \"profile\": \"").append(escapeJson(profile)).append("\",\n");
            json.append("  \"region\": \"").append(escapeJson(region)).append("\",\n");
            json.append("  \"status\": \"").append(status()).append("\",\n");
            json.append("  \"ways_checked\": ").append(waysChecked).append(",\n");
            json.append("  \"restrictions_checked\": ").append(restrictionsChecked).append(",\n");
            json.append("  \"diagnostic_count\": ").append(diagnostics.size()).append(",\n");
            json.append("  \"counts\": {");
            boolean firstCount = true;
            for (Map.Entry<String, Integer> e : countsByCode().entrySet()) {
                if (!firstCount) json.append(',');
                firstCount = false;
                json.append("\"").append(escapeJson(e.getKey())).append("\":").append(e.getValue());
            }
            json.append("}\n}\n");
            Files.writeString(dir.resolve("report.json"), json.toString(), StandardCharsets.UTF_8);
        }

        private static String escapeJson(String s) {
            if (s == null) return "";
            return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        }
    }

    /** Validates a routable way against {@code policy} and records any unresolved semantic diagnostics. */
    public static boolean auditWaySemantics(
            long wayId,
            Map<String, String> tags,
            Policy policy,
            List<SemanticDiagnostic> diagnosticsOut) {
        boolean ok = true;
        AccessResult ar = resolveAccess(tags, policy);
        if (ar.decision() == Decision.UNRESOLVED) {
            if (diagnosticsOut != null) {
                diagnosticsOut.add(new SemanticDiagnostic(
                        "ACCESS_UNRESOLVED", "access", "way", wayId,
                        "Unresolved motorcar access value on key=" + ar.selectedKey() + " cat=" + ar.decisionCategory(),
                        tags));
            }
            if (policy.strictUnresolved()) ok = false;
        }
        try {
            planDirection(tags, policy);
        } catch (IllegalArgumentException ex) {
            if (diagnosticsOut != null) {
                String code = ex.getMessage() != null && ex.getMessage().startsWith("IMPLIED_DIRECTION_UNRESOLVED")
                        ? "IMPLIED_DIRECTION_UNRESOLVED"
                        : "UNSUPPORTED_ONEWAY";
                diagnosticsOut.add(new SemanticDiagnostic(
                        code, "oneway", "way", wayId,
                        ex.getMessage() != null ? ex.getMessage() : "Unsupported oneway",
                        tags));
            }
            if (policy.strictUnresolved()) ok = false;
        }
        return ok;
    }
}
