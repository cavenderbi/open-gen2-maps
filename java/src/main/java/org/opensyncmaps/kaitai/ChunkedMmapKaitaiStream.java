package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStream;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;

/**
 * Memory-mapped {@link KaitaiStream} over arbitrarily large (&gt; 2 GiB) read-only files.
 *
 * <p>Standard {@link ByteBufferKaitaiStream} fails above 2 GiB ({@code Integer.MAX_VALUE}),
 * while {@link io.kaitai.struct.RandomAccessFileKaitaiStream} issues unbuffered per-primitive
 * syscalls. This implementation maps the file in 512 MiB {@link MappedByteBuffer} windows
 * (using native {@code duplicate()} slices per thread-local call) so 2.6 GiB+ minimaps
 * parse at memory-mapped speed.
 */
public final class ChunkedMmapKaitaiStream extends KaitaiStream {
    private static final long CHUNK_SIZE = 512L * 1024 * 1024; // 512 MiB

    private final FileChannel channel;
    private final MappedByteBuffer[] chunks;
    private final long baseOffset;
    private final long streamSize;
    private final boolean ownsChannel;
    private long position;

    public ChunkedMmapKaitaiStream(Path path) throws IOException {
        this.channel = FileChannel.open(path, StandardOpenOption.READ);
        this.baseOffset = 0L;
        this.streamSize = this.channel.size();
        this.ownsChannel = true;
        int nChunks = (int) ((this.streamSize + CHUNK_SIZE - 1) / CHUNK_SIZE);
        this.chunks = new MappedByteBuffer[Math.max(1, nChunks)];
        for (int i = 0; i < nChunks; i++) {
            long off = i * CHUNK_SIZE;
            long len = Math.min(CHUNK_SIZE, this.streamSize - off);
            this.chunks[i] = this.channel.map(FileChannel.MapMode.READ_ONLY, off, len);
        }
        if (nChunks == 0) {
            this.chunks[0] = (MappedByteBuffer) java.nio.ByteBuffer.allocateDirect(0);
        }
    }

    private ChunkedMmapKaitaiStream(FileChannel channel, MappedByteBuffer[] chunks, long baseOffset, long streamSize) {
        this.channel = channel;
        this.chunks = chunks;
        this.baseOffset = baseOffset;
        this.streamSize = streamSize;
        this.ownsChannel = false;
    }

    @Override
    public void close() throws IOException {
        if (ownsChannel) {
            channel.close();
        }
    }

    @Override
    public boolean isEof() {
        return !(position < streamSize || bitsLeft > 0);
    }

    @Override
    public void seek(int newPos) {
        seek((long) newPos);
    }

    @Override
    public void seek(long newPos) {
        alignToByte();
        this.position = newPos;
    }

    @Override
    public int pos() {
        return (int) position;
    }

    @Override
    public long size() {
        return streamSize;
    }

    private byte getByteAt(long relPos) {
        long abs = baseOffset + relPos;
        int idx = (int) (abs / CHUNK_SIZE);
        int off = (int) (abs % CHUNK_SIZE);
        return chunks[idx].get(off);
    }

    private void readSpan(byte[] dst, int dstOff, int len) {
        int rem = len;
        int out = dstOff;
        while (rem > 0) {
            long abs = baseOffset + position;
            int idx = (int) (abs / CHUNK_SIZE);
            int off = (int) (abs % CHUNK_SIZE);
            int avail = (int) Math.min(rem, chunks[idx].capacity() - off);
            MappedByteBuffer dup = (MappedByteBuffer) chunks[idx].duplicate();
            dup.position(off);
            dup.get(dst, out, avail);
            position += avail;
            out += avail;
            rem -= avail;
        }
    }

    private java.nio.ByteBuffer readPrimitiveBuf(int len, ByteOrder order) {
        byte[] tmp = new byte[len];
        readSpan(tmp, 0, len);
        return java.nio.ByteBuffer.wrap(tmp).order(order);
    }

    @Override
    public byte readS1() {
        byte b = getByteAt(position);
        position += 1;
        return b;
    }

    @Override
    public short readS2be() {
        return readPrimitiveBuf(2, ByteOrder.BIG_ENDIAN).getShort();
    }

    @Override
    public int readS4be() {
        long abs = baseOffset + position;
        int idx = (int) (abs / CHUNK_SIZE);
        int off = (int) (abs % CHUNK_SIZE);
        if (off + 4 <= chunks[idx].capacity()) {
            position += 4;
            int b0 = chunks[idx].get(off) & 0xff;
            int b1 = chunks[idx].get(off + 1) & 0xff;
            int b2 = chunks[idx].get(off + 2) & 0xff;
            int b3 = chunks[idx].get(off + 3) & 0xff;
            return (b0 << 24) | (b1 << 16) | (b2 << 8) | b3;
        }
        return readPrimitiveBuf(4, ByteOrder.BIG_ENDIAN).getInt();
    }

    @Override
    public long readS8be() {
        return readPrimitiveBuf(8, ByteOrder.BIG_ENDIAN).getLong();
    }

    @Override
    public short readS2le() {
        long abs = baseOffset + position;
        int idx = (int) (abs / CHUNK_SIZE);
        int off = (int) (abs % CHUNK_SIZE);
        if (off + 2 <= chunks[idx].capacity()) {
            position += 2;
            int b0 = chunks[idx].get(off) & 0xff;
            int b1 = chunks[idx].get(off + 1) & 0xff;
            return (short) (b0 | (b1 << 8));
        }
        return readPrimitiveBuf(2, ByteOrder.LITTLE_ENDIAN).getShort();
    }

    @Override
    public int readS4le() {
        long abs = baseOffset + position;
        int idx = (int) (abs / CHUNK_SIZE);
        int off = (int) (abs % CHUNK_SIZE);
        if (off + 4 <= chunks[idx].capacity()) {
            position += 4;
            int b0 = chunks[idx].get(off) & 0xff;
            int b1 = chunks[idx].get(off + 1) & 0xff;
            int b2 = chunks[idx].get(off + 2) & 0xff;
            int b3 = chunks[idx].get(off + 3) & 0xff;
            return b0 | (b1 << 8) | (b2 << 16) | (b3 << 24);
        }
        return readPrimitiveBuf(4, ByteOrder.LITTLE_ENDIAN).getInt();
    }

    @Override
    public long readS8le() {
        return readPrimitiveBuf(8, ByteOrder.LITTLE_ENDIAN).getLong();
    }

    @Override
    public int readU1() {
        return readS1() & 0xff;
    }

    @Override
    public int readU2be() {
        return readS2be() & 0xffff;
    }

    @Override
    public long readU4be() {
        return readS4be() & 0xffffffffL;
    }

    @Override
    public int readU2le() {
        return readS2le() & 0xffff;
    }

    @Override
    public long readU4le() {
        return readS4le() & 0xffffffffL;
    }

    @Override
    public float readF4be() {
        return readPrimitiveBuf(4, ByteOrder.BIG_ENDIAN).getFloat();
    }

    @Override
    public double readF8be() {
        return readPrimitiveBuf(8, ByteOrder.BIG_ENDIAN).getDouble();
    }

    @Override
    public float readF4le() {
        return readPrimitiveBuf(4, ByteOrder.LITTLE_ENDIAN).getFloat();
    }

    @Override
    public double readF8le() {
        return readPrimitiveBuf(8, ByteOrder.LITTLE_ENDIAN).getDouble();
    }

    @Override
    protected byte[] readBytesNotAligned(long n) {
        byte[] buf = new byte[toByteArrayLength(n)];
        readSpan(buf, 0, buf.length);
        return buf;
    }

    @Override
    public byte[] readBytesFull() {
        long rem = streamSize - position;
        return readBytesNotAligned(rem);
    }

    @Override
    public byte[] readBytesTerm(byte term, boolean includeTerm, boolean consumeTerm, boolean eosError) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        while (true) {
            if (position >= streamSize) {
                if (eosError) {
                    throw new RuntimeException("End of stream reached, but no terminator " + term + " found");
                }
                break;
            }
            byte c = readS1();
            if (c == term) {
                if (includeTerm) {
                    baos.write(c);
                }
                if (!consumeTerm) {
                    position -= 1;
                }
                break;
            }
            baos.write(c);
        }
        return baos.toByteArray();
    }

    @Override
    public byte[] readBytesTermMulti(byte[] term, boolean includeTerm, boolean consumeTerm, boolean eosError) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] unit = new byte[term.length];
        while (true) {
            if (position + term.length > streamSize) {
                if (eosError) {
                    throw new RuntimeException("End of stream reached, but no terminator found");
                }
                baos.writeBytes(readBytesFull());
                break;
            }
            readSpan(unit, 0, term.length);
            if (Arrays.equals(unit, term)) {
                if (includeTerm) {
                    baos.writeBytes(unit);
                }
                if (!consumeTerm) {
                    position -= term.length;
                }
                break;
            }
            baos.write(unit[0]);
            position -= term.length - 1;
        }
        return baos.toByteArray();
    }

    @Override
    public KaitaiStream substream(long n) {
        long start = baseOffset + position;
        position += n;
        if (n <= 4L * 1024 * 1024) {
            byte[] slice = new byte[(int) n];
            ChunkedMmapKaitaiStream view = new ChunkedMmapKaitaiStream(channel, chunks, start, n);
            view.readSpan(slice, 0, (int) n);
            return new ByteBufferKaitaiStream(slice);
        }
        return new ChunkedMmapKaitaiStream(channel, chunks, start, n);
    }

    @Override public void writeS1(byte v) { throw new UnsupportedOperationException(); }
    @Override public void writeS2be(short v) { throw new UnsupportedOperationException(); }
    @Override public void writeS4be(int v) { throw new UnsupportedOperationException(); }
    @Override public void writeS8be(long v) { throw new UnsupportedOperationException(); }
    @Override public void writeS2le(short v) { throw new UnsupportedOperationException(); }
    @Override public void writeS4le(int v) { throw new UnsupportedOperationException(); }
    @Override public void writeS8le(long v) { throw new UnsupportedOperationException(); }
    @Override public void writeF4be(float v) { throw new UnsupportedOperationException(); }
    @Override public void writeF8be(double v) { throw new UnsupportedOperationException(); }
    @Override public void writeF4le(float v) { throw new UnsupportedOperationException(); }
    @Override public void writeF8le(double v) { throw new UnsupportedOperationException(); }
    @Override protected void writeBytesNotAligned(byte[] buf) { throw new UnsupportedOperationException(); }
}
