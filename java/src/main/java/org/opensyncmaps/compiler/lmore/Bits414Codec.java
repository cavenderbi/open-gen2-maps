package org.opensyncmaps.compiler.lmore;

import org.opensyncmaps.compiler.io.Bigend128;
import org.opensyncmaps.compiler.io.MsbBitWriter;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Encoder and decoder for {@code shapes_attribute.binary} Bits-4/14 house-number
 * and street-name elements ({@code 0x103cad50} -> {@code 0x103c6f5c}).
 *
 * <p>Supports inherited-name mode ({@code bit14=1}), explicit-name mode ({@code bit4=1, bit14=0}),
 * numeric ranges (0..2^31-1 via Tables 0/1/2 + signed bigend128 escapes), and
 * length-counted text endpoints ({@code !symbol.flags[11]}, e.g. alphanumeric house numbers).
 */
public final class Bits414Codec {
    public record HouseRange(
            boolean hasLeft, boolean hasRight,
            long leftStart, long leftEnd,
            long rightStart, long rightEnd
    ) {
        public static HouseRange leftOnly(long start, long end) {
            return new HouseRange(true, false, start, end, 0L, 0L);
        }

        public static HouseRange rightOnly(long start, long end) {
            return new HouseRange(false, true, 0L, 0L, start, end);
        }

        public static HouseRange both(long lStart, long lEnd, long rStart, long rEnd) {
            return new HouseRange(true, true, lStart, lEnd, rStart, rEnd);
        }
    }

    /** Text endpoint bytes corresponding to flag slots {5=LS, 6=RS, 8=LE, 9=RE} when !flags[11]. */
    public record TextEndpoints(String leftStart, String rightStart, String leftEnd, String rightEnd) {}

    public record ElementSpec(
            TableSymbol symbol,
            HouseRange numericRange,
            TextEndpoints textEndpoints,
            Long explicitNameIndex,
            Long additionalKind7Ref
    ) {
        public static ElementSpec inheritedStreetNameOnly() {
            return new ElementSpec(new TableSymbol(new boolean[12], 0, 0, 0, 0, 0, 0, 0),
                    null, null, null, null);
        }

        public static ElementSpec inheritedStreetNameWithKind7Ref(long kind7Ref) {
            return new ElementSpec(
                    withAdditionalKind7RefFlag(new TableSymbol(new boolean[12], 0, 0, 0, 0, 0, 0, 0)),
                    null, null, null, kind7Ref);
        }

        public static ElementSpec numeric(TableSymbol symbol, HouseRange range) {
            return new ElementSpec(symbol, range, null, null, null);
        }

        public static ElementSpec numericWithKind7Ref(TableSymbol symbol, HouseRange range, long kind7Ref) {
            return new ElementSpec(withAdditionalKind7RefFlag(symbol), range, null, null, kind7Ref);
        }

        public static ElementSpec explicitNumeric(TableSymbol symbol, HouseRange range, long nameIndex) {
            return new ElementSpec(symbol, range, null, nameIndex, null);
        }

        public static ElementSpec text(TableSymbol symbol, TextEndpoints text, Long explicitNameIndex) {
            return new ElementSpec(symbol, null, text, explicitNameIndex, null);
        }
    }

    public record DecodedElement(
            TableSymbol symbol,
            HouseRange numericRange,
            String[] textEndpoints,
            Long explicitNameIndex,
            Long additionalKind7Ref
    ) {}

    public record DecodeResult(List<DecodedElement> elements, int bytesConsumed) {}

    private Bits414Codec() {}

    /** Encodes a list of Bits-4/14 elements given 5 canonical Huffman tables from {@code tables.binary}. */
    public static byte[] encode(
            List<ElementSpec> elements,
            List<CanonicalHuffmanTable> tables,
            boolean inheritedNames) {
        if (elements.size() > 255) {
            throw new IllegalArgumentException("Element count exceeds u8 max (255): " + elements.size());
        }
        if (tables.size() != LmoreTablesBuilder.TABLE_COUNT) {
            throw new IllegalArgumentException("Expected " + LmoreTablesBuilder.TABLE_COUNT + " tables");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(elements.size());

        CanonicalHuffmanTable t0 = tables.get(0);
        for (int idx = 0; idx < elements.size(); idx++) {
            ElementSpec el = elements.get(idx);
            TableSymbol sym = el.symbol();
            MsbBitWriter bits = new MsbBitWriter();

            int symIdx = findTable0SymbolIndex(t0, sym);
            CanonicalHuffmanTable.EncodedCode symCode = t0.encode(symIdx);
            bits.writeLeftAlignedCode32(symCode.leftAlignedCode(), symCode.bitLength());

            List<Long> varints = new ArrayList<>();
            if (sym.flags()[11]) {
                // Numeric range path
                if (sym.flags()[5] || sym.flags()[6]) {
                    HouseRange r = el.numericRange();
                    if (r == null || sym.flags()[5] != r.hasLeft() || sym.flags()[6] != r.hasRight()) {
                        throw new IllegalArgumentException("Element " + idx + ": symbol flags[5/6] disagree with numericRange");
                    }
                    validateEndpointBounds(r, idx);
                    long base;
                    long[] deltas;
                    int[] tableIds;
                    if (r.hasLeft() && r.hasRight()) {
                        base = r.leftStart();
                        deltas = new long[]{r.rightStart() - base, r.leftEnd() - base, r.rightEnd() - r.leftEnd()};
                        tableIds = new int[]{1, 2, 1};
                    } else if (r.hasLeft()) {
                        base = r.leftStart();
                        deltas = new long[]{r.leftEnd() - base};
                        tableIds = new int[]{2};
                    } else {
                        base = r.rightStart();
                        deltas = new long[]{r.rightEnd() - base};
                        tableIds = new int[]{2};
                    }
                    varints.add(base);
                    for (int k = 0; k < deltas.length; k++) {
                        DeltaCode dc = encodeDeltaOrSentinel(tables.get(tableIds[k]), deltas[k]);
                        bits.writeLeftAlignedCode32(dc.code().leftAlignedCode(), dc.code().bitLength());
                        if (!dc.resolved()) {
                            varints.add(deltas[k]);
                        }
                    }
                }
            }

            out.writeBytes(bits.toByteArray());
            for (long v : varints) {
                out.writeBytes(Bigend128.encodeSigned(v));
            }

            if (!sym.flags()[11]) {
                TextEndpoints te = el.textEndpoints();
                String[] slotStrings = te == null
                        ? new String[4]
                        : new String[]{te.leftStart(), te.rightStart(), te.leftEnd(), te.rightEnd()};
                int[] slotFlags = {5, 6, 8, 9};
                for (int s = 0; s < slotFlags.length; s++) {
                    if (!sym.flags()[slotFlags[s]]) {
                        continue;
                    }
                    String txt = slotStrings[s];
                    if (txt == null) {
                        throw new IllegalArgumentException("Element " + idx + ": missing text endpoint for flag " + slotFlags[s]);
                    }
                    byte[] raw = txt.getBytes(StandardCharsets.UTF_8);
                    if (raw.length > 127) {
                        throw new IllegalArgumentException("Text endpoint exceeds signed byte max 127: " + raw.length);
                    }
                    out.write(raw.length);
                    out.writeBytes(raw);
                    out.write(0); // NUL terminator
                }
            }

            if (!inheritedNames && sym.code() < 3) {
                if (el.explicitNameIndex() == null) {
                    throw new IllegalArgumentException("Element " + idx + ": explicit-name mode requires explicitNameIndex");
                }
                out.writeBytes(Bigend128.encodeUnsigned(el.explicitNameIndex()));
            }
            if (sym.flags()[10]) {
                if (el.additionalKind7Ref() == null) {
                    throw new IllegalArgumentException("Element " + idx + ": flags[10] requires additionalKind7Ref");
                }
                out.writeBytes(Bigend128.encodeUnsigned(el.additionalKind7Ref()));
            }
        }
        return out.toByteArray();
    }

    public static DecodeResult decode(
            byte[] body, int startPos, List<CanonicalHuffmanTable> tables, boolean inheritedNames) {
        if (tables.size() != LmoreTablesBuilder.TABLE_COUNT) {
            throw new IllegalArgumentException("Expected 5 Huffman tables");
        }
        int pos = startPos;
        int count = body[pos++] & 0xff;
        List<DecodedElement> elements = new ArrayList<>(count);
        CanonicalHuffmanTable t0 = tables.get(0);

        for (int i = 0; i < count; i++) {
            int bitPos = 0;
            int peek = peek32(body, pos, bitPos);
            CanonicalHuffmanTable.DecodedSymbol symDec = t0.decode(peek);
            bitPos += symDec.bitLength();
            TableSymbol sym = TableSymbol.decode(symDec.payload());

            int[] extraTables = new int[0];
            if (sym.flags()[11]) {
                boolean f5 = sym.flags()[5];
                boolean f6 = sym.flags()[6];
                if (f5 && !f6) extraTables = new int[]{2};
                else if (!f5 && f6) extraTables = new int[]{2};
                else if (f5 && f6) extraTables = new int[]{1, 2, 1};
            }

            boolean[] resolved = new boolean[extraTables.length];
            long[] deltas = new long[extraTables.length];
            for (int k = 0; k < extraTables.length; k++) {
                CanonicalHuffmanTable tk = tables.get(extraTables[k]);
                int p = peek32(body, pos, bitPos);
                try {
                    CanonicalHuffmanTable.DecodedSymbol d = tk.decode(p);
                    bitPos += d.bitLength();
                    resolved[k] = true;
                    deltas[k] = ByteBuffer.wrap(d.payload()).order(ByteOrder.LITTLE_ENDIAN).getShort();
                } catch (IllegalStateException sentinel) {
                    CanonicalHuffmanTable.EncodedCode sc = tk.encodeSentinel();
                    bitPos += sc.bitLength();
                    resolved[k] = false;
                }
            }
            pos += (bitPos + 7) / 8;

            HouseRange range = null;
            if (extraTables.length > 0) {
                Bigend128.DecodeResult baseDec = Bigend128.decodeSigned(body, pos);
                pos += baseDec.bytesRead();
                long base = baseDec.value();
                for (int k = 0; k < extraTables.length; k++) {
                    if (!resolved[k]) {
                        Bigend128.DecodeResult dDec = Bigend128.decodeSigned(body, pos);
                        pos += dDec.bytesRead();
                        deltas[k] = dDec.value();
                    }
                }
                if (sym.flags()[5] && sym.flags()[6]) {
                    long rs = base + deltas[0];
                    long le = base + deltas[1];
                    long re = le + deltas[2];
                    range = HouseRange.both(base, le, rs, re);
                } else if (sym.flags()[5]) {
                    range = HouseRange.leftOnly(base, base + deltas[0]);
                } else {
                    range = HouseRange.rightOnly(base, base + deltas[0]);
                }
            }

            String[] textSlots = new String[4];
            if (!sym.flags()[11]) {
                int[] slotFlags = {5, 6, 8, 9};
                for (int s = 0; s < slotFlags.length; s++) {
                    if (!sym.flags()[slotFlags[s]]) {
                        continue;
                    }
                    int len = body[pos] & 0xff;
                    textSlots[s] = new String(body, pos + 1, len, StandardCharsets.UTF_8);
                    pos += len + 2;
                }
            }

            Long nameRef = null;
            if (!inheritedNames && sym.code() < 3) {
                Bigend128.DecodeResult refDec = Bigend128.decodeUnsigned(body, pos);
                pos += refDec.bytesRead();
                nameRef = refDec.value();
            }
            Long kind7Ref = null;
            if (sym.flags()[10]) {
                Bigend128.DecodeResult k7Dec = Bigend128.decodeUnsigned(body, pos);
                pos += k7Dec.bytesRead();
                kind7Ref = k7Dec.value();
            }
            elements.add(new DecodedElement(sym, range, textSlots, nameRef, kind7Ref));
        }
        return new DecodeResult(elements, pos - startPos);
    }

    /** Returns a copy of {@code base} with {@code flags[10]} enabled for {@code additionalKind7Ref}. */
    public static TableSymbol withAdditionalKind7RefFlag(TableSymbol base) {
        boolean[] flags = base.flags();
        flags[10] = true;
        return new TableSymbol(
                flags,
                base.code(),
                base.valueA(),
                base.valueB(),
                base.leftParity(),
                base.rightParity(),
                base.countE(),
                base.numberScheme());
    }

    /** Convenience helper constructing standard regular TableSymbol matching numeric ranges. */
    public static TableSymbol numericSymbol(boolean hasLeft, int leftParity, boolean hasRight, int rightParity) {
        boolean[] flags = new boolean[TableSymbol.FLAG_COUNT];
        flags[2] = hasLeft;
        flags[3] = hasRight;
        flags[4] = true; // countE = 1
        flags[5] = hasLeft;
        flags[6] = hasRight;
        flags[7] = true; // scheme = regular
        flags[8] = hasLeft;
        flags[9] = hasRight;
        flags[11] = true; // numeric mode
        return new TableSymbol(
                flags, 0, 0, 0,
                hasLeft ? leftParity : 0,
                hasRight ? rightParity : 0,
                1, TableSymbol.SCHEME_REGULAR
        );
    }

    /** Builds a symbol matching string-form endpoints (!flags[11], irregular scheme). */
    public static TableSymbol textSymbol(boolean hasLeft, boolean hasRight) {
        boolean[] flags = new boolean[TableSymbol.FLAG_COUNT];
        flags[2] = hasLeft;
        flags[3] = hasRight;
        flags[4] = true;
        flags[5] = hasLeft;
        flags[6] = hasRight;
        flags[7] = true;
        flags[8] = hasLeft;
        flags[9] = hasRight;
        flags[11] = false; // text endpoint mode
        return new TableSymbol(
                flags, 0, 0, 0,
                hasLeft ? TableSymbol.PARITY_MIXED : 0,
                hasRight ? TableSymbol.PARITY_MIXED : 0,
                1, TableSymbol.SCHEME_IRREGULAR
        );
    }

    private record DeltaCode(CanonicalHuffmanTable.EncodedCode code, boolean resolved) {}

    private static DeltaCode encodeDeltaOrSentinel(CanonicalHuffmanTable table, long delta) {
        if (table.symbolStride() < 2) {
            throw new IllegalArgumentException("Delta table stride < 2");
        }
        if (delta >= Short.MIN_VALUE && delta <= Short.MAX_VALUE) {
            for (int i = 0; i < table.symbolCount(); i++) {
                if (Integer.toUnsignedLong(i) == table.sentinelIndex()) {
                    continue;
                }
                byte[] sym = table.symbol(i);
                short s = ByteBuffer.wrap(sym, 0, 2).order(ByteOrder.LITTLE_ENDIAN).getShort();
                if (s == delta) {
                    return new DeltaCode(table.encode(i), true);
                }
            }
        }
        return new DeltaCode(table.encodeSentinel(), false);
    }

    private static int findTable0SymbolIndex(CanonicalHuffmanTable t0, TableSymbol want) {
        byte[] encodedWant = want.encode(t0.symbolStride());
        for (int i = 0; i < t0.symbolCount(); i++) {
            TableSymbol dec = TableSymbol.decode(t0.symbol(i));
            if (Arrays.equals(encodedWant, dec.encode(t0.symbolStride()))) {
                return i;
            }
        }
        throw new IllegalArgumentException("Symbol missing from Table 0 codebook: " + want);
    }

    private static void validateEndpointBounds(HouseRange r, int idx) {
        if (r.hasLeft() && (r.leftStart() < 0 || r.leftEnd() < 0
                || r.leftStart() > Integer.MAX_VALUE || r.leftEnd() > Integer.MAX_VALUE)) {
            throw new IllegalArgumentException("Element " + idx + ": left endpoint out of numeric bounds");
        }
        if (r.hasRight() && (r.rightStart() < 0 || r.rightEnd() < 0
                || r.rightStart() > Integer.MAX_VALUE || r.rightEnd() > Integer.MAX_VALUE)) {
            throw new IllegalArgumentException("Element " + idx + ": right endpoint out of numeric bounds");
        }
    }

    private static int peek32(byte[] body, int cursor, int bitPos) {
        int startBit = cursor * 8 + bitPos;
        int totalBits = body.length * 8;
        int avail = totalBits - startBit;
        if (avail <= 0) {
            throw new IllegalArgumentException("Bits414 peek past end of record");
        }
        int n = Math.min(32, avail);
        int v = 0;
        for (int i = 0; i < n; i++) {
            int bp = startBit + i;
            int b = (body[bp >>> 3] >>> (7 - (bp & 7))) & 1;
            v = (v << 1) | b;
        }
        return v << (32 - n);
    }
}
