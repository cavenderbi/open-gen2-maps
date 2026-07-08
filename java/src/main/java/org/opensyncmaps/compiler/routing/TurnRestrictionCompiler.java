package org.opensyncmaps.compiler.routing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compiles OSM turn restrictions, barriers, and conditional gates into native
 * Wolverine road-tail association entries ({@code 0x103af688}, {@code 0x103a0778},
 * {@code 0x104ce008}, {@code 0x1039ac40}).
 *
 * <p>Validated native class codes:
 * <ul>
 *   <li>{@code 1}: Left-turn prohibition ({@code -1.0} forbidden)</li>
 *   <li>{@code 2}: Primary timed prohibition ({@code -1.0} when calendar active, else {@code 15})</li>
 *   <li>{@code 4}: General/divided turn prohibition ({@code -1.0} forbidden)</li>
 *   <li>{@code 5, 6}: Soft turn/through penalty ({@code +600.0})</li>
 *   <li>{@code 7}: Degree-2 hard barrier ({@code -1.0} forbidden)</li>
 *   <li>{@code 8}: {@code no_u_turn} / same-road reversal ({@code -1.0} forbidden)</li>
 *   <li>{@code 12}: Zone-escape gate ({@code -1.0} on pass 1, {@code +600.0} on -16/-17 retry)</li>
 *   <li>{@code 14}: Inverted calendar gate (allowed ONLY when calendar active)</li>
 * </ul>
 */
public final class TurnRestrictionCompiler {
    public static final int KIND_FROM = 1;
    public static final int KIND_VIA = 2;
    public static final int KIND_TO = 3;

    public static final int CLASS_NO_LEFT = 1;
    public static final int CLASS_TIMED_FORBID = 2;
    public static final int CLASS_GENERAL_FORBID = 4;
    public static final int CLASS_SOFT_PENALTY = 6;
    public static final int CLASS_BARRIER_FORBID = 7;
    public static final int CLASS_NO_U_TURN = 8;
    public static final int CLASS_ZONE_ESCAPE = 12;
    public static final int CLASS_TIMED_ALLOW = 14;

    public record EdgeLeg(int edgeId, boolean ownerToTarget) {}

    public record OsmRestriction(
            String type, // e.g. no_left_turn, only_straight_on, no_u_turn, barrier, zone_gate
            EdgeLeg from,
            List<EdgeLeg> viaLegs, // empty for single-node restriction
            List<EdgeLeg> toCandidates, // exact disallowed 'to' leg(s) for no_*, or ALL outgoing arms at junction for only_* (with allowedTo set)
            EdgeLeg allowedOnlyTo, // non-null only for only_* restrictions
            Integer calendarId, // nullable (<0 or null = unconditional)
            Integer timezoneId,
            boolean invertedAllowedWhenCalendarActive
    ) {}

    /** Emitted per-edge initial tail association record. */
    public record TailEntry(
            int edgeId,
            int kind, // 1, 2, 3
            int turnClass, // 0..14
            boolean firstOwnerToTarget, // bit 4 (First partition)
            int assocId,
            Integer calendarId,
            Integer timezoneId
    ) {}

    private TurnRestrictionCompiler() {}

    /**
     * Compiles a list of OSM restrictions into per-edge initial tail entries,
     * expanding {@code only_*} constraints into prohibitions on all non-allowed arms
     * and sorting {@code firstOwnerToTarget == true} entries before {@code false} per edge.
     */
    public static Map<Integer, List<TailEntry>> compile(List<OsmRestriction> restrictions) {
        Map<Integer, List<TailEntry>> byEdge = new LinkedHashMap<>();
        int nextAssocId = 1;

        for (OsmRestriction r : restrictions) {
            String t = r.type().trim().toLowerCase(Locale.ROOT);
            int turnClass = selectClass(t, r);

            List<EdgeLeg> forbiddenTargets;
            if (t.startsWith("only_")) {
                if (r.allowedOnlyTo() == null) {
                    throw new IllegalArgumentException("only_* restriction requires allowedOnlyTo");
                }
                forbiddenTargets = new ArrayList<>();
                for (EdgeLeg cand : r.toCandidates()) {
                    if (!cand.equals(r.allowedOnlyTo())) {
                        forbiddenTargets.add(cand);
                    }
                }
            } else {
                forbiddenTargets = r.toCandidates();
            }

            for (EdgeLeg target : forbiddenTargets) {
                int assoc = nextAssocId++;
                int cls = turnClass;
                if (t.startsWith("only_") && r.viaLegs().isEmpty()
                        && target.edgeId() == r.from().edgeId()
                        && target.ownerToTarget() != r.from().ownerToTarget()) {
                    cls = CLASS_NO_U_TURN;
                }
                // kind 1 (FROM) carries calendar & timezone metadata when present
                addEntry(byEdge, new TailEntry(
                        r.from().edgeId(), KIND_FROM, cls, r.from().ownerToTarget(),
                        assoc, r.calendarId(), r.timezoneId()));

                for (EdgeLeg via : r.viaLegs()) {
                    addEntry(byEdge, new TailEntry(
                            via.edgeId(), KIND_VIA, cls, via.ownerToTarget(),
                            assoc, null, null));
                }

                addEntry(byEdge, new TailEntry(
                        target.edgeId(), KIND_TO, cls, target.ownerToTarget(),
                        assoc, null, null));
            }
        }

        // Initial entries (0x103a01a0) require marked First==1 partition BEFORE First==0
        for (List<TailEntry> list : byEdge.values()) {
            list.sort(Comparator
                    .comparing((TailEntry e) -> !e.firstOwnerToTarget())
                    .thenComparingInt(TailEntry::kind)
                    .thenComparingInt(TailEntry::assocId));
        }
        return byEdge;
    }

    private static int selectClass(String type, OsmRestriction r) {
        if (r.calendarId() != null && r.calendarId() >= 0) {
            return r.invertedAllowedWhenCalendarActive() ? CLASS_TIMED_ALLOW : CLASS_TIMED_FORBID;
        }
        return switch (type) {
            case "no_u_turn" -> CLASS_NO_U_TURN;
            case "no_left_turn" -> CLASS_NO_LEFT;
            case "no_right_turn", "no_straight_on", "no_entry", "no_exit",
                 "only_left_turn", "only_right_turn", "only_straight_on" -> CLASS_GENERAL_FORBID;
            case "barrier" -> CLASS_BARRIER_FORBID;
            case "soft_penalty", "destination" -> CLASS_SOFT_PENALTY;
            case "zone_gate" -> CLASS_ZONE_ESCAPE;
            default -> CLASS_GENERAL_FORBID;
        };
    }

    private static void addEntry(Map<Integer, List<TailEntry>> byEdge, TailEntry entry) {
        byEdge.computeIfAbsent(entry.edgeId(), k -> new ArrayList<>()).add(entry);
    }
}
