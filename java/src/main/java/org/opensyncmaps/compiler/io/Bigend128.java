package org.opensyncmaps.compiler.io;

import java.io.ByteArrayOutputStream;

/**
 * Big-endian base-128 varint codecs matching {@code bigend128_u.ksy} and {@code bigend128_s.ksy}
 * (and {@code NavMapPluginMyGlobal.dll} {@code 0x103ab3cc}).
 */
public final class Bigend128 {
    private Bigend128() {}

    /** Encodes an unsigned non-negative integer as high-bit-terminated bigend128_u. */
    public static byte[] encodeUnsigned(long value) {
        if (value < 0) {
            throw new IllegalArgumentException("bigend128_u cannot encode negative value: " + value);
        }
        byte[] tmp = new byte[10];
        int idx = 0;
        long v = value;
        do {
            tmp[idx++] = (byte) (v & 0x7f);
            v >>>= 7;
        } while (v > 0);
        byte[] out = new byte[idx];
        for (int i = 0; i < idx; i++) {
            out[i] = tmp[idx - 1 - i];
        }
        out[idx - 1] |= (byte) 0x80;
        return out;
    }

    /** Encodes a signed integer as bigend128_s (0x40 sign bit in leading byte, 6-bit first group). */
    public static byte[] encodeSigned(long value) {
        boolean negative = value < 0;
        long mag = negative ? -value : value;
        if (negative && mag < 0) {
            throw new IllegalArgumentException("Cannot negate Long.MIN_VALUE");
        }
        byte[] trailing = new byte[10];
        int trailingCount = 0;
        while (Long.compareUnsigned(mag, 0x3fL) > 0) {
            trailing[trailingCount++] = (byte) (mag & 0x7f);
            mag >>>= 7;
        }
        int lead = (int) mag;
        if (negative) {
            lead |= 0x40;
        }
        if (trailingCount == 0) {
            return new byte[]{(byte) (lead | 0x80)};
        }
        byte[] out = new byte[trailingCount + 1];
        out[0] = (byte) lead;
        for (int i = 0; i < trailingCount; i++) {
            out[1 + i] = trailing[trailingCount - 1 - i];
        }
        out[out.length - 1] |= (byte) 0x80;
        return out;
    }

    public static void writeUnsigned(ByteArrayOutputStream out, long value) {
        out.writeBytes(encodeUnsigned(value));
    }

    public static void writeSigned(ByteArrayOutputStream out, long value) {
        out.writeBytes(encodeSigned(value));
    }

    public record DecodeResult(long value, int bytesRead) {}

    public static DecodeResult decodeUnsigned(byte[] data, int pos) {
        int start = pos;
        long acc = 0;
        while (pos < data.length) {
            int b = data[pos++] & 0xff;
            acc = (acc << 7) | (b & 0x7f);
            if ((b & 0x80) != 0) {
                return new DecodeResult(acc, pos - start);
            }
        }
        throw new IllegalArgumentException("Unterminated bigend128_u starting at " + start);
    }

    public static DecodeResult decodeSigned(byte[] data, int pos) {
        if (pos >= data.length) {
            throw new IllegalArgumentException("Empty bigend128_s at " + pos);
        }
        int start = pos;
        int lead = data[pos++] & 0xff;
        boolean negative = (lead & 0x40) != 0;
        long acc = lead & 0x3f;
        if ((lead & 0x80) == 0) {
            while (true) {
                if (pos >= data.length) {
                    throw new IllegalArgumentException("Unterminated bigend128_s starting at " + start);
                }
                int b = data[pos++] & 0xff;
                acc = (acc << 7) | (b & 0x7f);
                if ((b & 0x80) != 0) {
                    break;
                }
            }
        }
        return new DecodeResult(negative ? -acc : acc, pos - start);
    }
}
