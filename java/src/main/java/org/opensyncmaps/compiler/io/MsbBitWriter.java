package org.opensyncmaps.compiler.io;

import java.util.Arrays;

/**
 * MSB-first bit writer matching Wolverine {@code bitWriter} ({@code 0x103c2348})
 * and canonical Huffman bitstreams.
 */
public final class MsbBitWriter {
    private byte[] buf = new byte[16];
    private int bitPos;

    public void writeBit(boolean bit) {
        int byteIdx = bitPos >>> 3;
        if (byteIdx >= buf.length) {
            buf = Arrays.copyOf(buf, Math.max(buf.length * 2, byteIdx + 1));
        }
        if (bit) {
            buf[byteIdx] |= (byte) (1 << (7 - (bitPos & 7)));
        }
        bitPos++;
    }

    public void writeBits(long value, int numBits) {
        for (int i = numBits - 1; i >= 0; i--) {
            writeBit(((value >>> i) & 1L) != 0L);
        }
    }

    /** Writes {@code numBits} starting from the MSB of {@code leftAlignedCode32}. */
    public void writeLeftAlignedCode32(int leftAlignedCode32, int numBits) {
        for (int i = 0; i < numBits; i++) {
            writeBit(((leftAlignedCode32 >>> (31 - i)) & 1) != 0);
        }
    }

    public int bitCount() {
        return bitPos;
    }

    public byte[] toByteArray() {
        int byteLen = (bitPos + 7) >>> 3;
        return Arrays.copyOf(buf, byteLen);
    }
}
