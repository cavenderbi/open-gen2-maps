package org.opensyncmaps.compiler.lmore;

import org.opensyncmaps.compiler.io.Bigend128;
import org.opensyncmaps.compiler.routing.TurnRestrictionCompiler;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

/**
 * Binary codecs for uncompressed road bodies ({@code Table 3}), compressed shortcut bodies
 * ({@code Table 4}), and initial road-tail turn restriction entries ({@code 0x103af688}).
 */
public final class RoadBodyCodec {
    private RoadBodyCodec() {}

    /** Encodes initial-phase road tail records (turn restriction kinds 1/2/3 + optional cal/tz). */
    public static byte[] encodeRoadTail(Long lengthExtOffset, List<TurnRestrictionCompiler.TailEntry> tailEntries) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (lengthExtOffset != null) {
            out.writeBytes(Bigend128.encodeUnsigned(lengthExtOffset));
        }
        if (tailEntries != null && !tailEntries.isEmpty()) {
            out.writeBytes(Bigend128.encodeUnsigned(tailEntries.size()));
            for (TurnRestrictionCompiler.TailEntry te : tailEntries) {
                boolean hasCal = te.kind() == TurnRestrictionCompiler.KIND_FROM
                        && te.calendarId() != null && te.calendarId() >= 0;
                int ctrl = ((te.kind() & 0x3) << 6)
                        | (hasCal ? 0x20 : 0)
                        | (te.firstOwnerToTarget() ? 0x10 : 0)
                        | (te.turnClass() & 0x0f);
                out.write(ctrl);
                out.writeBytes(Bigend128.encodeUnsigned(te.assocId()));
                if (hasCal) {
                    int cal = te.calendarId();
                    int tz = te.timezoneId() == null ? 0 : te.timezoneId();
                    out.write((cal >>> 3) & 0xff);
                    out.write(((cal & 0x7) << 5) | (tz & 0x1f));
                }
            }
        }
        return out.toByteArray();
    }

    /**
     * Encodes an uncompressed road body (for {@code data.binary0..12}) targeting {@code Table 3}.
     * Sets bit 7 of tuple byte 3 when {@code tailEntries} is non-empty, and appends
     * {@code lengthExtOffset} if {@code rawLengthMeters > 9999 && family == 0}.
     */
    public static byte[] encodeUncompressedBody(
            int ownerBearing,
            int oppBearing,
            int targetSelector,
            Integer targetRecordDelta,
            byte[] tuple4,
            int huffmanSymIdx,
            CanonicalHuffmanTable table3,
            int rawLengthMeters,
            int attributePrefixOffset,
            int family,
            Long lengthExtOffset,
            List<TurnRestrictionCompiler.TailEntry> tailEntries
    ) {
        if (tuple4.length != 4) {
            throw new IllegalArgumentException("Uncompressed tuple must be 4 bytes");
        }
        boolean hasTail = tailEntries != null && !tailEntries.isEmpty();
        byte[] effectiveTuple = tuple4.clone();
        if (hasTail) {
            effectiveTuple[3] |= (byte) 0x80;
        }
        boolean emitLenExt = rawLengthMeters > 9999;
        if (emitLenExt && lengthExtOffset == null) {
            throw new IllegalArgumentException("rawLength > 9999 in family 0 requires lengthExtOffset");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(ownerBearing & 0x7f); // bit 7 clear -> uncompressed
        int prefix1 = (oppBearing & 0x7f) | (targetRecordDelta != null ? 0x80 : 0);
        out.write(prefix1);
        out.write(targetSelector & 0xff);
        if (targetRecordDelta != null) {
            out.writeBytes(Bigend128.encodeSigned(targetRecordDelta));
        }

        // Control byte (6 bits) + Table-3 canonical Huffman code + zero padding
        int control = 0; // mode 0 (no optional FieldAt44/48/Blobs; bit3/4 clear)
        boolean isSentinel = Integer.toUnsignedLong(huffmanSymIdx) == table3.sentinelIndex();
        CanonicalHuffmanTable.EncodedCode code = isSentinel ? table3.encodeSentinel() : table3.encode(huffmanSymIdx);
        int byteCount = (code.bitLength() + 13) / 8;
        int padding = byteCount * 8 - code.bitLength() - 6;
        long token = ((long) control << (byteCount * 8 - 6))
                | (Integer.toUnsignedLong(code.leftAlignedCode() >>> (32 - code.bitLength())) << padding);
        for (int i = byteCount - 1; i >= 0; i--) {
            out.write((int) (token >>> (i * 8)) & 0xff);
        }
        if (isSentinel) {
            out.writeBytes(effectiveTuple);
        }
        out.writeBytes(Bigend128.encodeUnsigned(rawLengthMeters));
        out.writeBytes(Bigend128.encodeUnsigned(attributePrefixOffset));
        out.writeBytes(encodeRoadTail(emitLenExt ? lengthExtOffset : null, tailEntries));
        return out.toByteArray();
    }

    /**
     * Encodes a compressed shortcut body (for {@code data.binary1..12}) targeting {@code Table 4}.
     * Sets {@code prefix0 & 0x80 = 1}, writes shortcut stream offset, leaf-sum {@code rawLengthMeters},
     * FASTEST cost, compact SHORTEST values, {@code localWeightIndex}, and optional {@code lengthExt}.
     */
    public static byte[] encodeCompressedShortcutBody(
            int ownerBearing,
            int oppBearing,
            int targetSelector,
            Integer targetRecordDelta,
            byte[] tuple2,
            int huffmanSymIdx,
            CanonicalHuffmanTable table4,
            long shortcutStreamOffset,
            int rawLengthMeters,
            int fastestCost,
            byte[] compactValues,
            int localWeightIndex,
            Long lengthExtOffset,
            List<TurnRestrictionCompiler.TailEntry> tailEntries
    ) {
        if (tuple2.length != 2 || compactValues.length == 0) {
            throw new IllegalArgumentException("Invalid compressed tuple or compact values");
        }
        boolean emitLenExt = rawLengthMeters > 9999;
        if (emitLenExt && lengthExtOffset == null) {
            throw new IllegalArgumentException("Compressed shortcut > 9999 m requires lengthExtOffset");
        }
        boolean hasTail = tailEntries != null && !tailEntries.isEmpty();
        int huffFlags = hasTail ? 0x02 : 0x00;

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x80 | (ownerBearing & 0x7f)); // bit 7 set -> compressed shortcut
        out.write((oppBearing & 0x7f) | (targetRecordDelta != null ? 0x80 : 0));
        out.write(targetSelector & 0xff);
        if (targetRecordDelta != null) {
            out.writeBytes(Bigend128.encodeSigned(targetRecordDelta));
        }

        boolean isSentinel = Integer.toUnsignedLong(huffmanSymIdx) == table4.sentinelIndex();
        CanonicalHuffmanTable.EncodedCode code = isSentinel ? table4.encodeSentinel() : table4.encode(huffmanSymIdx);
        int byteCount = (code.bitLength() + 9) / 8;
        int padding = byteCount * 8 - code.bitLength() - 2;
        long token = ((long) huffFlags << (byteCount * 8 - 2))
                | (Integer.toUnsignedLong(code.leftAlignedCode() >>> (32 - code.bitLength())) << padding);
        for (int i = byteCount - 1; i >= 0; i--) {
            out.write((int) (token >>> (i * 8)) & 0xff);
        }
        if (isSentinel) {
            out.writeBytes(tuple2);
        }
        // Compressed shortcut body: two road-name/ref table indices (0 = none), then
        // shortcutStreamOffset, rawLengthMeters, fastestCost, 3-byte compactValues, localWeightIndex.
        Bigend128.writeUnsigned(out, 0L);
        Bigend128.writeUnsigned(out, 0L);
        out.writeBytes(Bigend128.encodeUnsigned(shortcutStreamOffset));
        out.writeBytes(Bigend128.encodeUnsigned(rawLengthMeters));
        out.writeBytes(Bigend128.encodeUnsigned(fastestCost));
        for (int i = 0; i < 3; i++) {
            out.write(i < compactValues.length ? (compactValues[i] & 0xff) : 0);
        }

        ByteBuffer wi = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort((short) localWeightIndex);
        out.writeBytes(wi.array());
        out.writeBytes(encodeRoadTail(emitLenExt ? lengthExtOffset : null, tailEntries));
        return out.toByteArray();
    }
}
