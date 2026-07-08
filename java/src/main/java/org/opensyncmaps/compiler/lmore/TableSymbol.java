package org.opensyncmaps.compiler.lmore;

import org.opensyncmaps.compiler.io.MsbBitWriter;

import java.util.Arrays;

/**
 * Decoded/encodable Table-0 address symbol matching {@code 0x103c70a0} and
 * {@code internal/wolverine/tablesymbol.go}.
 */
public record TableSymbol(
        boolean[] flags,
        int code,
        int valueA,
        int valueB,
        int leftParity,
        int rightParity,
        int countE,
        int numberScheme
) {
    public static final int FLAG_COUNT = 12;
    public static final int PARITY_EVEN = 1;
    public static final int PARITY_ODD = 2;
    public static final int PARITY_MIXED = 3;
    public static final int SCHEME_IRREGULAR = 2;
    public static final int SCHEME_REGULAR = 3;

    public TableSymbol {
        if (flags == null || flags.length != FLAG_COUNT) {
            throw new IllegalArgumentException("Expected " + FLAG_COUNT + " symbol flags");
        }
        flags = flags.clone();
    }

    public byte[] encode(int stride) {
        if (stride <= 0) {
            throw new IllegalArgumentException("Invalid stride: " + stride);
        }
        MsbBitWriter w = new MsbBitWriter();
        for (int i = 0; i < FLAG_COUNT; i++) {
            w.writeBit(flags[i]);
        }
        w.writeBits(code & 0x3, 2);
        if (flags[0]) w.writeBits(valueA & 0x1f, 5);
        if (flags[1]) w.writeBits(valueB & 0x1f, 5);
        if (flags[2]) w.writeBits(leftParity & 0x3, 2);
        if (flags[3]) w.writeBits(rightParity & 0x3, 2);
        if (flags[4]) w.writeBits((countE == 8 ? 0 : countE) & 0x7, 3);
        if (flags[7]) w.writeBits(numberScheme & 0x7, 3);

        byte[] bits = w.toByteArray();
        if (bits.length > stride) {
            throw new IllegalArgumentException("Symbol bits exceed stride " + stride);
        }
        return Arrays.copyOf(bits, stride);
    }

    public static TableSymbol decode(byte[] raw) {
        BitReaderMsb r = new BitReaderMsb(raw);
        boolean[] flags = new boolean[FLAG_COUNT];
        for (int i = 0; i < FLAG_COUNT; i++) {
            flags[i] = r.read(1) == 1;
        }
        int code = r.read(2);
        int valueA = flags[0] ? r.read(5) : 0;
        int valueB = flags[1] ? r.read(5) : 0;
        int leftParity = flags[2] ? r.read(2) : 0;
        int rightParity = flags[3] ? r.read(2) : 0;
        int countE = 0;
        if (flags[4]) {
            int rawE = r.read(3);
            countE = rawE == 0 ? 8 : rawE;
        }
        int numberScheme = flags[7] ? r.read(3) : 0;
        return new TableSymbol(flags, code, valueA, valueB, leftParity, rightParity, countE, numberScheme);
    }

    private static final class BitReaderMsb {
        private final byte[] data;
        private int pos;

        BitReaderMsb(byte[] data) {
            this.data = data;
        }

        int read(int n) {
            if (pos + n > data.length * 8) {
                throw new IllegalArgumentException("Symbol too short for " + (pos + n) + " bits");
            }
            int v = 0;
            for (int i = 0; i < n; i++) {
                int b = (data[pos >>> 3] >>> (7 - (pos & 7))) & 1;
                v = (v << 1) | b;
                pos++;
            }
            return v;
        }
    }
}
