package org.opensyncmaps.compiler.ac;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

/** Low-level AC varints, slotted-page builders, level-6 zlib framing, and IEEE CRC-32. */
public final class AcVarints {
    private AcVarints() {}

    public static void writeV15Be(ByteArrayOutputStream out, int value) {
        if (value < 0 || value >= 0x8000) {
            throw new IllegalArgumentException("v15_be out of range: " + value);
        }
        if (value < 128) {
            out.write(value);
        } else {
            out.write(0x80 | (value >>> 8));
            out.write(value & 0xff);
        }
    }

    public static void writeV22Be(ByteArrayOutputStream out, int value) {
        if (value < 0 || value >= 0x400000) {
            throw new IllegalArgumentException("v22_be out of range: " + value);
        }
        if (value < 128) {
            out.write(value);
        } else if (value < 16384) {
            out.write(0x80 | (value >>> 8));
            out.write(value & 0xff);
        } else {
            out.write(0xc0 | (value >>> 16));
            out.write((value >>> 8) & 0xff);
            out.write(value & 0xff);
        }
    }

    public static void writeU3Le(ByteArrayOutputStream out, int value) {
        out.write(value & 0xff);
        out.write((value >>> 8) & 0xff);
        out.write((value >>> 16) & 0xff);
    }

    /** Builds a u16-slotted page with optional per-record high bits on each start offset word. */
    public static byte[] buildTaggedSlotPage(byte[] prefix, List<byte[]> records, int[] offsetHighTags) {
        if (offsetHighTags != null && offsetHighTags.length != records.size()) {
            throw new IllegalArgumentException("offsetHighTags length mismatch");
        }
        int baseOffset = 2 * (records.size() + 1);
        if (baseOffset > 0x3fff && offsetHighTags != null) {
            throw new IllegalArgumentException("Slot table overflows 14-bit tagged offset");
        }
        int[] rawOffsets = new int[records.size() + 1];
        int cur = baseOffset;
        for (int i = 0; i < records.size(); i++) {
            int tagBits = offsetHighTags == null ? 0 : offsetHighTags[i];
            if ((cur & ~0x3fff) != 0 && tagBits != 0) {
                throw new IllegalArgumentException("Tagged slot offset exceeds 14-bit range: " + cur);
            }
            rawOffsets[i] = cur | tagBits;
            cur += records.get(i).length;
        }
        rawOffsets[records.size()] = cur;
        if (cur > 0xffff) {
            throw new IllegalArgumentException("Slotted page exceeds 65535 bytes: " + cur);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(prefix.length + cur);
        out.writeBytes(prefix);
        ByteBuffer hdr = ByteBuffer.allocate(2 * rawOffsets.length).order(ByteOrder.LITTLE_ENDIAN);
        for (int off : rawOffsets) {
            hdr.putShort((short) off);
        }
        out.writeBytes(hdr.array());
        for (byte[] rec : records) {
            out.writeBytes(rec);
        }
        return out.toByteArray();
    }

    public static byte[] buildSlotPage(byte[] prefix, List<byte[]> records) {
        return buildTaggedSlotPage(prefix, records, null);
    }

    public static byte[] buildV22ListPage(List<int[]> lists) {
        List<byte[]> recs = new java.util.ArrayList<>(lists.size());
        for (int[] vals : lists) {
            ByteArrayOutputStream rec = new ByteArrayOutputStream();
            for (int v : vals) {
                writeV22Be(rec, v);
            }
            recs.add(rec.toByteArray());
        }
        return buildSlotPage(new byte[0], recs);
    }

    public record EncodedPage(byte[] bytes, boolean compressed) {}

    /** Compresses with level-6 zlib if (3 + compressedLen) saves >= 256 bytes and < 90% of decoded size. */
    public static EncodedPage maybeCompressPage(byte[] decoded, boolean forceCompress) {
        byte[] compressed = deflateZlib(decoded, 6);
        int packedLen = 3 + compressed.length;
        boolean beneficial = compressed.length > 0
                && (decoded.length - packedLen >= 256)
                && (packedLen * 10L < decoded.length * 9L);
        if (forceCompress || beneficial) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(3 + compressed.length);
            writeU3Le(out, decoded.length);
            out.writeBytes(compressed);
            return new EncodedPage(out.toByteArray(), true);
        }
        return new EncodedPage(decoded, false);
    }

    public static byte[] deflateZlib(byte[] input, int level) {
        Deflater deflater = new Deflater(level);
        deflater.setInput(input);
        deflater.finish();
        ByteArrayOutputStream baos = new ByteArrayOutputStream(input.length);
        byte[] buf = new byte[4096];
        while (!deflater.finished()) {
            int n = deflater.deflate(buf);
            baos.write(buf, 0, n);
        }
        deflater.end();
        return baos.toByteArray();
    }

    public static long crc32(byte[] data, int off, int len) {
        CRC32 crc = new CRC32();
        crc.update(data, off, len);
        return crc.getValue();
    }
}
