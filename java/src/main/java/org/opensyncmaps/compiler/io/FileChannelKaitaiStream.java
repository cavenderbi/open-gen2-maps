package org.opensyncmaps.compiler.io;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStream;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;

/**
 * Bidirectional 64-bit {@link KaitaiStream} backed by a {@link FileChannel}.
 *
 * <p>Overcomes {@link ByteBufferKaitaiStream}'s {@code Integer.MAX_VALUE} (2 GiB)
 * capacity limit while supporting both reading and {@code --read-write} serialization.
 */
public final class FileChannelKaitaiStream extends KaitaiStream {
    private final FileChannel channel;
    private final long baseOffset;
    private final Long fixedSize;
    private final boolean ownsChannel;
    private long position;

    public static FileChannelKaitaiStream openReadOnly(Path path) throws IOException {
        return new FileChannelKaitaiStream(
                FileChannel.open(path, StandardOpenOption.READ), 0L, null, true);
    }

    public static FileChannelKaitaiStream openReadWrite(Path path, boolean truncate) throws IOException {
        OpenOption[] opts = truncate
                ? new OpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.READ,
                        StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING}
                : new OpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE};
        return new FileChannelKaitaiStream(FileChannel.open(path, opts), 0L, null, true);
    }

    private FileChannelKaitaiStream(FileChannel channel, long baseOffset, Long fixedSize, boolean ownsChannel) {
        this.channel = channel;
        this.baseOffset = baseOffset;
        this.fixedSize = fixedSize;
        this.ownsChannel = ownsChannel;
    }

    @Override
    public void close() throws IOException {
        if (ownsChannel) {
            channel.close();
        }
    }

    @Override
    public boolean isEof() {
        return !(position < size() || bitsLeft > 0);
    }

    @Override
    public void seek(int newPos) {
        seek(Integer.toUnsignedLong(newPos));
    }

    @Override
    public void seek(long newPos) {
        if (bitsWriteMode) {
            writeAlignToByte();
        } else {
            alignToByte();
        }
        this.position = newPos;
    }

    @Override
    public int pos() {
        int extra = (bitsWriteMode && bitsLeft > 0) ? 1 : 0;
        return (int) position + extra;
    }

    /** Returns the full 64-bit cursor position in this stream. */
    public long posLong() {
        int extra = (bitsWriteMode && bitsLeft > 0) ? 1 : 0;
        return position + extra;
    }

    @Override
    public long size() {
        if (fixedSize != null) {
            return fixedSize;
        }
        try {
            return Math.max(0L, channel.size() - baseOffset);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private ByteBuffer readInto(int len, ByteOrder order) {
        ByteBuffer buf = ByteBuffer.allocate(len).order(order);
        try {
            long off = baseOffset + position;
            while (buf.hasRemaining()) {
                int n = channel.read(buf, off + buf.position());
                if (n < 0) {
                    throw new RuntimeException("Unexpected EOF at offset " + (position + buf.position()));
                }
            }
            position += len;
            buf.flip();
            return buf;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void writeFrom(ByteBuffer buf) {
        try {
            long off = baseOffset + position;
            while (buf.hasRemaining()) {
                int written = channel.write(buf, off);
                off += written;
                position += written;
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override public byte readS1() { return readInto(1, ByteOrder.BIG_ENDIAN).get(); }
    @Override public short readS2be() { return readInto(2, ByteOrder.BIG_ENDIAN).getShort(); }
    @Override public int readS4be() { return readInto(4, ByteOrder.BIG_ENDIAN).getInt(); }
    @Override public long readS8be() { return readInto(8, ByteOrder.BIG_ENDIAN).getLong(); }
    @Override public short readS2le() { return readInto(2, ByteOrder.LITTLE_ENDIAN).getShort(); }
    @Override public int readS4le() { return readInto(4, ByteOrder.LITTLE_ENDIAN).getInt(); }
    @Override public long readS8le() { return readInto(8, ByteOrder.LITTLE_ENDIAN).getLong(); }
    @Override public int readU1() { return readS1() & 0xff; }
    @Override public int readU2be() { return readS2be() & 0xffff; }
    @Override public long readU4be() { return readS4be() & 0xffffffffL; }
    @Override public int readU2le() { return readS2le() & 0xffff; }
    @Override public long readU4le() { return readS4le() & 0xffffffffL; }
    @Override public float readF4be() { return readInto(4, ByteOrder.BIG_ENDIAN).getFloat(); }
    @Override public double readF8be() { return readInto(8, ByteOrder.BIG_ENDIAN).getDouble(); }
    @Override public float readF4le() { return readInto(4, ByteOrder.LITTLE_ENDIAN).getFloat(); }
    @Override public double readF8le() { return readInto(8, ByteOrder.LITTLE_ENDIAN).getDouble(); }

    @Override
    protected byte[] readBytesNotAligned(long n) {
        byte[] dst = new byte[toByteArrayLength(n)];
        ByteBuffer buf = ByteBuffer.wrap(dst);
        try {
            long off = baseOffset + position;
            while (buf.hasRemaining()) {
                int r = channel.read(buf, off + buf.position());
                if (r < 0) {
                    throw new RuntimeException("Unexpected EOF reading " + dst.length + " bytes at " + position);
                }
            }
            position += dst.length;
            return dst;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public byte[] readBytesFull() {
        return readBytesNotAligned(Math.max(0L, size() - position));
    }

    @Override
    public byte[] readBytesTerm(byte term, boolean includeTerm, boolean consumeTerm, boolean eosError) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        long s = size();
        while (true) {
            if (position >= s) {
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
        while (true) {
            long s = size();
            if (position + term.length > s) {
                if (eosError) {
                    throw new RuntimeException("End of stream reached, but no terminator found");
                }
                baos.writeBytes(readBytesFull());
                break;
            }
            byte[] unit = readBytesNotAligned(term.length);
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
            FileChannelKaitaiStream view = new FileChannelKaitaiStream(channel, start, n, false);
            return new ByteBufferKaitaiStream(view.readBytesNotAligned(n));
        }
        return new FileChannelKaitaiStream(channel, start, n, false);
    }

    @Override public void writeS1(byte v) { writeFrom((ByteBuffer) ByteBuffer.allocate(1).put(v).flip()); }
    @Override public void writeS2be(short v) { writeFrom((ByteBuffer) ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN).putShort(v).flip()); }
    @Override public void writeS4be(int v) { writeFrom((ByteBuffer) ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(v).flip()); }
    @Override public void writeS8be(long v) { writeFrom((ByteBuffer) ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(v).flip()); }
    @Override public void writeS2le(short v) { writeFrom((ByteBuffer) ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v).flip()); }
    @Override public void writeS4le(int v) { writeFrom((ByteBuffer) ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).flip()); }
    @Override public void writeS8le(long v) { writeFrom((ByteBuffer) ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).flip()); }
    @Override public void writeF4be(float v) { writeFrom((ByteBuffer) ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putFloat(v).flip()); }
    @Override public void writeF8be(double v) { writeFrom((ByteBuffer) ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putDouble(v).flip()); }
    @Override public void writeF4le(float v) { writeFrom((ByteBuffer) ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(v).flip()); }
    @Override public void writeF8le(double v) { writeFrom((ByteBuffer) ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(v).flip()); }

    @Override
    protected void writeBytesNotAligned(byte[] buf) {
        writeFrom(ByteBuffer.wrap(buf));
    }
}
