package org.opensyncmaps.compiler.lmore;

import org.opensyncmaps.compiler.ac.AcVarints;
import org.opensyncmaps.compiler.io.Bigend128;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Builders for {@code data.binary0..12} shards (base + non-base with {@code distance_budget}
 * in 100 m units), {@code shortcuts.binary}, {@code shortcuts_index.binary}, and
 * {@code Data/shortcut_weight/*_weight.binary}.
 */
public final class ShortcutsAndShardBuilder {
    public record IncidentRefSpec(
            boolean outgoing,
            boolean isNonbaseAlias,
            int aliasContext,
            int targetOrdinal,
            int targetSelector,
            Integer targetRecordDelta,
            boolean specialBit4
    ) {}

    public record ShardNodeSpec(
            boolean isNonbase,
            boolean flagBit6,
            boolean flagBit7,
            boolean prefixFlagA,
            boolean prefixFlagB,
            int baseOutCnt,
            int baseInCnt,
            int nonbaseGroup1Count,
            int nonbaseGroup2Count,
            int nonbaseOwnedGroup1,
            int nonbaseOwnedGroup2,
            long nonbaseCoordX,
            long nonbaseCoordY,
            long budgetL0Forward,
            long budgetL0BackwardDelta,
            long[][] budgetLevelPairs, // optional per-level [forwardDelta, backwardDelta]
            List<byte[]> ownedBodies,
            List<Integer> ownedEdgeFlags,
            List<IncidentRefSpec> incidentRefs
    ) {}

    public record WeightInputs(int rawLengthMeters, double totalEcoCost, double accNormalized) {}

    public record IndexSectionInput(
            long depth15StartCode,
            List<Integer> directedKeys,
            List<Long> graphRecords,
            List<int[]> perRowKeyIndices
    ) {}

    private ShortcutsAndShardBuilder() {}

    /** Encodes a {@code data.binary0} (family==0) or {@code data.binary1..12} (family>=1) shard. */
    public static byte[] encodeShard(
            boolean isNonbase,
            long shortcutBaseOffset,
            long weightStartEntry,
            long weightEntryCount,
            int cutoffFlag,
            List<ShardNodeSpec> nodes
    ) {
        if (nodes.isEmpty() || nodes.size() > 256) {
            throw new IllegalArgumentException("Shard node count must fit in 1..256: " + nodes.size());
        }

        List<byte[]> encodedNodes = new ArrayList<>(nodes.size());
        for (ShardNodeSpec n : nodes) {
            encodedNodes.add(encodeSubrecord(isNonbase, n));
        }

        // Determine cumulative cell ends and choose minimal uniform/mixed widths matching 0x103bff24
        int count = encodedNodes.size();
        int[] cumEnds = new int[count];
        int run = 0;
        for (int i = 0; i < count; i++) {
            run += encodedNodes.get(i).length;
            cumEnds[i] = run;
        }
        int totalSize = cumEnds[count - 1];
        int countA = 0;
        int countB = 0;
        if (totalSize <= 0xff) {
            countA = count;
        } else if (totalSize <= 0xffff) {
            countB = count;
        } else {
            // Mix: u8 cells first, then u16, then u24
            for (int c : cumEnds) {
                if (c <= 0xff) countA++;
                else if (c <= 0xffff) countB++;
            }
        }
        // Avoid count==256 && countA==0 && countB==0 wraparound quirk (0x103bff24 sets B=256)
        if (count == 256 && countA == 0 && countB == 0) {
            throw new IllegalArgumentException("All-u24 256-node shard triggers 0->256 B wraparound");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (isNonbase) {
            out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt((int) shortcutBaseOffset).array());
            out.writeBytes(Bigend128.encodeUnsigned(weightStartEntry));
            out.writeBytes(Bigend128.encodeUnsigned(weightEntryCount));
        }
        out.write(count == 256 ? 0 : count);
        out.write(countA);
        out.write(countB);
        out.write(cutoffFlag & 0xff);

        for (int i = 0; i < count; i++) {
            int val = cumEnds[i];
            if (i < countA) {
                out.write(val & 0xff);
            } else if (i < countA + countB) {
                out.write(val & 0xff);
                out.write((val >>> 8) & 0xff);
            } else {
                AcVarints.writeU3Le(out, val);
            }
        }
        for (byte[] nb : encodedNodes) {
            out.writeBytes(nb);
        }
        return out.toByteArray();
    }

    private static byte[] encodeSubrecord(boolean isNonbase, ShardNodeSpec n) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int totalOwned = n.ownedBodies().size();

        if (!isNonbase) {
            // 3-byte base_node_hdr: [owned_out<<4 | owned_in, inc_out<<4 | inc_in, total_owned<<4 | total_inc]
            int outRef = 0, inRef = 0;
            for (IncidentRefSpec ir : n.incidentRefs()) {
                if (ir.outgoing()) outRef++;
                else inRef++;
            }
            boolean hasExplicitBaseCounts = n.nonbaseOwnedGroup2() != 0;
            int hiB0 = n.baseOutCnt();
            int loB0 = hasExplicitBaseCounts ? n.nonbaseOwnedGroup1() : totalOwned;
            int hiB1 = hasExplicitBaseCounts ? n.nonbaseGroup1Count() : outRef;
            int loB1 = hasExplicitBaseCounts ? n.nonbaseGroup2Count() : inRef;
            out.write(((hiB0 & 0xf) << 4) | (loB0 & 0xf));
            out.write(((hiB1 & 0xf) << 4) | (loB1 & 0xf));
            out.write(((totalOwned & 0xf) << 4) | (n.incidentRefs().size() & 0xf));
        } else {
            // 4-byte nonbase_node_hdr
            int b0 = (n.flagBit6() ? 0x80 : 0) | (n.nonbaseGroup1Count() & 0x7f);
            int b1 = (n.flagBit7() ? 0x80 : 0) | (n.nonbaseGroup2Count() & 0x7f);
            out.write(b0);
            out.write(b1);
            out.write(n.nonbaseOwnedGroup1() & 0xff);
            out.write(n.nonbaseOwnedGroup2() & 0xff);
        }

        for (int i = 0; i < totalOwned; i++) {
            int bodyLen = n.ownedBodies().get(i).length;
            int flags = n.ownedEdgeFlags().isEmpty() ? 0 : n.ownedEdgeFlags().get(i);
            if (isNonbase) {
                out.write(bodyLen & 0xff);
                out.write(flags & 0xff);
            } else {
                out.write(flags & 0xff);
                out.write(bodyLen & 0xff);
            }
        }

        byte[] budgetBytes = encodeBudgetBlock(n.budgetL0Forward(), n.budgetL0BackwardDelta(), n.budgetLevelPairs());
        if (!isNonbase) {
            if (budgetBytes.length > 15) {
                throw new IllegalArgumentException("Base budget exceeds 4-bit length: " + budgetBytes.length);
            }
            int pb = (n.flagBit6() ? 0x80 : 0)
                    | (n.flagBit7() ? 0x40 : 0)
                    | (n.prefixFlagA() ? 0x20 : 0)
                    | (n.prefixFlagB() ? 0x10 : 0)
                    | (budgetBytes.length & 0x0f);
            out.write(pb);
        } else {
            if (budgetBytes.length > 63) {
                throw new IllegalArgumentException("Non-base budget exceeds 6-bit length: " + budgetBytes.length);
            }
            int pb = (n.prefixFlagA() ? 0x80 : 0)
                    | (n.prefixFlagB() ? 0x40 : 0)
                    | (budgetBytes.length & 0x3f);
            out.write(pb);
        }
        out.writeBytes(budgetBytes);

        if (isNonbase) {
            out.writeBytes(Bigend128.encodeUnsigned(n.nonbaseCoordX()));
            out.writeBytes(Bigend128.encodeUnsigned(n.nonbaseCoordY()));
        }
        for (byte[] body : n.ownedBodies()) {
            out.writeBytes(body);
        }

        if (isNonbase) {
            int outRefCnt = n.nonbaseGroup1Count() - n.nonbaseOwnedGroup1();
            int inRefCnt = n.nonbaseGroup2Count() - n.nonbaseOwnedGroup2();
            ByteArrayOutputStream group1Bytes = new ByteArrayOutputStream();
            ByteArrayOutputStream group2Bytes = new ByteArrayOutputStream();
            for (IncidentRefSpec ir : n.incidentRefs()) {
                byte[] enc = encodeNonbaseIncidentRef(ir);
                if (ir.outgoing()) group1Bytes.writeBytes(enc);
                else group2Bytes.writeBytes(enc);
            }
            if (outRefCnt > 0 && inRefCnt > 0) {
                out.writeBytes(Bigend128.encodeUnsigned(group1Bytes.size()));
            }
            out.writeBytes(group1Bytes.toByteArray());
            out.writeBytes(group2Bytes.toByteArray());
        } else {
            for (IncidentRefSpec ir : n.incidentRefs()) {
                out.writeBytes(encodeBaseIncidentRef(ir));
            }
        }
        return out.toByteArray();
    }

    private static byte[] encodeBudgetBlock(long l0Forward, long l0BackDelta, long[][] levelPairs) {
        if (l0Forward == 0 && l0BackDelta == 0 && (levelPairs == null || levelPairs.length == 0)) {
            return new byte[0];
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(Bigend128.encodeUnsigned(l0Forward));
        out.writeBytes(Bigend128.encodeSigned(l0BackDelta));
        if (levelPairs != null) {
            for (long[] pair : levelPairs) {
                out.writeBytes(Bigend128.encodeUnsigned(pair[0]));
                out.writeBytes(Bigend128.encodeUnsigned(pair[1]));
            }
        }
        return out.toByteArray();
    }

    private static byte[] encodeBaseIncidentRef(IncidentRefSpec ir) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean hasDelta = ir.targetRecordDelta() != null;
        int lead = (ir.targetOrdinal() & 0x0f)
                | (ir.specialBit4() ? 0x10 : 0)
                | (hasDelta ? 0x80 : 0);
        out.write(lead);
        out.write(ir.targetSelector() & 0xff);
        if (hasDelta) {
            out.writeBytes(Bigend128.encodeSigned(ir.targetRecordDelta()));
        }
        return out.toByteArray();
    }

    private static byte[] encodeNonbaseIncidentRef(IncidentRefSpec ir) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (ir.isNonbaseAlias()) {
            out.write(0xff);
            out.write(ir.aliasContext() & 0xff);
            boolean hasDelta = ir.targetRecordDelta() != null;
            int ord = ir.targetOrdinal();
            int ctrl = (hasDelta ? 0x80 : 0) | (ord >= 0x7f ? 0x7f : ord);
            out.write(ctrl);
            if (ord >= 0x7f) {
                out.writeBytes(Bigend128.encodeUnsigned(ord));
            }
            if (hasDelta) {
                out.writeBytes(Bigend128.encodeSigned(ir.targetRecordDelta()));
            }
        } else {
            out.write(ir.aliasContext() & 0xff);
            boolean hasDelta = ir.targetRecordDelta() != null;
            int ord = ir.targetOrdinal();
            int ctrl = (hasDelta ? 0x80 : 0) | (ord >= 0x7f ? 0x7f : ord);
            out.write(ctrl);
            if (ord >= 0x7f) {
                out.writeBytes(Bigend128.encodeUnsigned(ord));
            }
            out.write(ir.targetSelector() & 0xff);
            if (hasDelta) {
                out.writeBytes(Bigend128.encodeSigned(ir.targetRecordDelta()));
            }
        }
        return out.toByteArray();
    }

    /** Encodes a contiguous {@code shortcuts.binary} stream of counted u8 step sequences (0x103ae0b4). */
    public static byte[] encodeShortcutsStreamFile(List<long[]> stepSequences, List<Long> outRelativeOffsets) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (long[] steps : stepSequences) {
            if (outRelativeOffsets != null) {
                outRelativeOffsets.add((long) out.size());
            }
            out.writeBytes(Bigend128.encodeUnsigned(steps.length));
            for (long s : steps) {
                out.write((int) (s & 0xffL));
            }
        }
        return out.toByteArray();
    }

    /** Encodes {@code shortcuts_index.binary} matching {@link org.opensyncmaps.kaitai.LmoreShortcutsIndex}. */
    public static byte[] encodeShortcutsIndex(List<IndexSectionInput> sections) {
        if (sections.isEmpty()) {
            return new byte[]{0, 0, 0, 0};
        }
        List<byte[]> sectionBodies = new ArrayList<>(sections.size());
        long[] startCodes = new long[sections.size()];
        long[] cumEnds = new long[sections.size()];
        long curEnd = 0;

        for (int i = 0; i < sections.size(); i++) {
            IndexSectionInput s = sections.get(i);
            if (s.directedKeys().size() > 65_535 || s.graphRecords().size() > 65_535) {
                throw new IllegalArgumentException("Shortcuts index section exceeds u16 directory capacity");
            }
            startCodes[i] = s.depth15StartCode();

            ByteArrayOutputStream sb = new ByteArrayOutputStream();
            ByteBuffer sh = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                    .putShort((short) s.graphRecords().size())
                    .putShort((short) s.directedKeys().size());
            sb.writeBytes(sh.array());

            ByteBuffer keys = ByteBuffer.allocate(4 * s.directedKeys().size()).order(ByteOrder.LITTLE_ENDIAN);
            for (int k : s.directedKeys()) {
                keys.putInt(k);
            }
            sb.writeBytes(keys.array());

            ByteBuffer grecs = ByteBuffer.allocate(4 * s.graphRecords().size()).order(ByteOrder.LITTLE_ENDIAN);
            for (long g : s.graphRecords()) {
                grecs.putInt((int) g);
            }
            sb.writeBytes(grecs.array());

            sb.writeBytes(Bigend128.encodeUnsigned(s.perRowKeyIndices().size()));
            ByteArrayOutputStream rawRows = new ByteArrayOutputStream();
            int rowEndCursor = 0;
            for (int[] row : s.perRowKeyIndices()) {
                ByteBuffer rb = ByteBuffer.allocate(2 * row.length).order(ByteOrder.LITTLE_ENDIAN);
                for (int idx : row) {
                    rb.putShort((short) idx);
                }
                rawRows.writeBytes(rb.array());
                rowEndCursor += row.length * 2;
                AcVarints.writeU3Le(sb, rowEndCursor);
            }
            sb.writeBytes(AcVarints.deflateZlib(rawRows.toByteArray(), 6));

            byte[] secBytes = sb.toByteArray();
            sectionBodies.add(secBytes);
            curEnd += secBytes.length;
            cumEnds[i] = curEnd;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream(4 + sections.size() * 8 + (int) curEnd);
        out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(sections.size()).array());
        ByteBuffer dirs = ByteBuffer.allocate(8 * sections.size()).order(ByteOrder.LITTLE_ENDIAN);
        for (long sc : startCodes) dirs.putInt((int) sc);
        for (long ce : cumEnds) dirs.putInt((int) ce);
        out.writeBytes(dirs.array());
        for (byte[] sb : sectionBodies) {
            out.writeBytes(sb);
        }
        return out.toByteArray();
    }

    /** Computes ECO weight avoiding 0 (0x7fffffff sentinel) and >= 32768 (104e33a0 disk reload). */
    public static int computeSafeEcoWeight(int rawLengthMeters, double totalEcoCost) {
        if (totalEcoCost <= 0.0) {
            return 1;
        }
        long raw = (long) Math.floor((708.0 * rawLengthMeters) / totalEcoCost);
        if (raw < 1) return 1;
        if (raw > 32767) return 32767;
        return (int) raw;
    }

    /** Encodes flat u2le {@code *_weight.binary} for {@code eco} ({@code computeSafeEcoWeight}) and {@code acc}. */
    public static byte[] encodeWeightFile(List<WeightInputs> weights, boolean accMode) {
        ByteBuffer out = ByteBuffer.allocate(2 * weights.size()).order(ByteOrder.LITTLE_ENDIAN);
        for (WeightInputs w : weights) {
            int u16;
            if (accMode) {
                u16 = (int) Math.round(Math.max(0.0, Math.min(1.0, w.accNormalized())) * 65535.0);
                if (u16 == 0) u16 = 1; // avoid 0 sentinel in 104e36cc
            } else {
                u16 = computeSafeEcoWeight(w.rawLengthMeters(), w.totalEcoCost());
            }
            out.putShort((short) u16);
        }
        return out.array();
    }
}
