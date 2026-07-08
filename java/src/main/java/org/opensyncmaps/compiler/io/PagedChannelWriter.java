package org.opensyncmaps.compiler.io;

import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Buffered 64-bit {@link FileChannel} writer with incremental MD5 digesting,
 * zero-copy/streaming {@link #transferFrom(Path)}, and positional patch-back.
 *
 * <p>Supports files larger than 2 GiB (up to {@code u32}/{@code u64} offsets)
 * without allocating a monolithic {@code byte[]} or {@code ByteBuffer}.
 */
public final class PagedChannelWriter implements Closeable {
    public static final int DEFAULT_BUFFER_BYTES = 256 * 1024;

    private final FileChannel channel;
    private final boolean ownsChannel;
    private final boolean readable;
    private final ByteBuffer buffer;
    private final byte[] scratch8 = new byte[8];
    private final ByteBuffer scratchBuf = ByteBuffer.wrap(scratch8).order(ByteOrder.LITTLE_ENDIAN);
    private final MessageDigest md5;

    private long flushedPos;
    private boolean md5Invalidated;
    private byte[] cachedMd5;
    private boolean closed;

    private PagedChannelWriter(
            FileChannel channel,
            boolean ownsChannel,
            boolean readable,
            int bufferBytes,
            boolean computeMd5) {
        if (bufferBytes < 16) {
            throw new IllegalArgumentException("bufferBytes must be >= 16, got " + bufferBytes);
        }
        this.channel = channel;
        this.ownsChannel = ownsChannel;
        this.readable = readable;
        this.buffer = ByteBuffer.allocate(bufferBytes);
        this.md5 = computeMd5 ? newMd5() : null;
    }

    /**
     * Opens (or truncates) {@code path} for buffered read/write streaming with incremental MD5.
     */
    public static PagedChannelWriter open(Path path) throws IOException {
        return open(path, DEFAULT_BUFFER_BYTES, true);
    }

    /**
     * Opens (or truncates) {@code path} with an explicit page buffer size and optional MD5 tracking.
     */
    public static PagedChannelWriter open(Path path, int bufferBytes, boolean computeMd5) throws IOException {
        FileChannel ch = FileChannel.open(
                path,
                StandardOpenOption.CREATE,
                StandardOpenOption.READ,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING);
        return new PagedChannelWriter(ch, true, true, bufferBytes, computeMd5);
    }

    /**
     * Wraps an existing writable {@link FileChannel} (caller retains ownership unless closed here).
     */
    public static PagedChannelWriter wrap(FileChannel channel, int bufferBytes, boolean computeMd5) throws IOException {
        PagedChannelWriter w = new PagedChannelWriter(channel, false, true, bufferBytes, computeMd5);
        w.flushedPos = channel.position();
        return w;
    }

    private static MessageDigest newMd5() {
        try {
            return MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 unavailable", e);
        }
    }

    /** Returns the current logical write offset (bytes written so far). */
    public long position() {
        return flushedPos + buffer.position();
    }

    public void writeByte(int b) throws IOException {
        ensureOpen();
        if (!buffer.hasRemaining()) {
            flushBuffer();
        }
        buffer.put((byte) b);
        cachedMd5 = null;
    }

    public void write(byte[] src) throws IOException {
        write(src, 0, src.length);
    }

    public void write(byte[] src, int off, int len) throws IOException {
        ensureOpen();
        if (len == 0) {
            return;
        }
        cachedMd5 = null;
        int remaining = len;
        int cursor = off;
        while (remaining > 0) {
            if (!buffer.hasRemaining()) {
                flushBuffer();
            }
            if (buffer.position() == 0 && remaining >= buffer.capacity()) {
                // Bypass buffer copy for full-page+ writes.
                ByteBuffer slice = ByteBuffer.wrap(src, cursor, remaining);
                if (md5 != null && !md5Invalidated) {
                    md5.update(src, cursor, remaining);
                }
                writeChannelFully(slice, flushedPos);
                flushedPos += remaining;
                return;
            }
            int chunk = Math.min(remaining, buffer.remaining());
            buffer.put(src, cursor, chunk);
            cursor += chunk;
            remaining -= chunk;
        }
    }

    public void writeShortLe(int val) throws IOException {
        ensureOpen();
        if (buffer.remaining() < 2) {
            flushBuffer();
        }
        scratchBuf.clear();
        scratchBuf.putShort(0, (short) val);
        buffer.put(scratch8, 0, 2);
        cachedMd5 = null;
    }

    public void writeIntLe(int val) throws IOException {
        ensureOpen();
        if (buffer.remaining() < 4) {
            flushBuffer();
        }
        scratchBuf.clear();
        scratchBuf.putInt(0, val);
        buffer.put(scratch8, 0, 4);
        cachedMd5 = null;
    }

    public void writeLongLe(long val) throws IOException {
        ensureOpen();
        if (buffer.remaining() < 8) {
            flushBuffer();
        }
        scratchBuf.clear();
        scratchBuf.putLong(0, val);
        buffer.put(scratch8, 0, 8);
        cachedMd5 = null;
    }

    public void writeZeros(long count) throws IOException {
        ensureOpen();
        if (count <= 0) {
            return;
        }
        byte[] zeros = new byte[(int) Math.min(count, 65_536L)];
        long rem = count;
        while (rem > 0) {
            int chunk = (int) Math.min(rem, zeros.length);
            write(zeros, 0, chunk);
            rem -= chunk;
        }
    }

    /**
     * Patches a little-endian 32-bit integer at {@code pos} without advancing {@link #position()}.
     */
    public void writeIntLeAt(long pos, int val) throws IOException {
        scratchBuf.clear();
        scratchBuf.putInt(0, val);
        writeAt(pos, scratch8, 0, 4);
    }

    /**
     * Patches a little-endian 64-bit integer at {@code pos} without advancing {@link #position()}.
     */
    public void writeLongLeAt(long pos, long val) throws IOException {
        scratchBuf.clear();
        scratchBuf.putLong(0, val);
        writeAt(pos, scratch8, 0, 8);
    }

    /**
     * Patches {@code len} bytes at arbitrary offset {@code pos} without moving the append cursor.
     */
    public void writeAt(long pos, byte[] bytes, int off, int len) throws IOException {
        ensureOpen();
        if (pos < 0 || pos + len > position()) {
            throw new IllegalArgumentException(
                    "Patch range [" + pos + ", " + (pos + len) + ") exceeds written size " + position());
        }
        if (len == 0) {
            return;
        }
        cachedMd5 = null;
        if (pos >= flushedPos && pos + len <= flushedPos + buffer.position()) {
            int bufOffset = (int) (pos - flushedPos);
            byte[] backing = buffer.array();
            System.arraycopy(bytes, off, backing, buffer.arrayOffset() + bufOffset, len);
            return;
        }
        flushBuffer();
        md5Invalidated = true;
        writeChannelFully(ByteBuffer.wrap(bytes, off, len), pos);
    }

    /**
     * Streams the entire contents of {@code sourcePath} sequentially into this writer.
     *
     * @return total bytes transferred
     */
    public long transferFrom(Path sourcePath) throws IOException {
        ensureOpen();
        flushBuffer();
        cachedMd5 = null;
        long totalTransferred = 0;
        try (FileChannel src = FileChannel.open(sourcePath, StandardOpenOption.READ)) {
            long srcSize = src.size();
            if (md5 == null || md5Invalidated) {
                while (totalTransferred < srcSize) {
                    long n = channel.transferFrom(src, flushedPos, srcSize - totalTransferred);
                    if (n <= 0) {
                        break;
                    }
                    flushedPos += n;
                    totalTransferred += n;
                }
            }
            if (totalTransferred < srcSize) {
                ByteBuffer copyBuf = ByteBuffer.allocate(buffer.capacity());
                while (totalTransferred < srcSize) {
                    copyBuf.clear();
                    int r = src.read(copyBuf, totalTransferred);
                    if (r < 0) {
                        break;
                    }
                    copyBuf.flip();
                    if (md5 != null && !md5Invalidated) {
                        md5.update(copyBuf.array(), copyBuf.arrayOffset(), r);
                    }
                    writeChannelFully(copyBuf, flushedPos);
                    flushedPos += r;
                    totalTransferred += r;
                }
            }
        }
        return totalTransferred;
    }

    public void flush() throws IOException {
        ensureOpen();
        flushBuffer();
    }

    /**
     * Flushes buffered writes and returns the 16-byte MD5 digest of the full file written so far.
     */
    public byte[] digestMd5() throws IOException {
        ensureOpen();
        flushBuffer();
        if (cachedMd5 != null) {
            return cachedMd5.clone();
        }
        if (md5 != null && !md5Invalidated) {
            try {
                MessageDigest copy = (MessageDigest) md5.clone();
                cachedMd5 = copy.digest();
                return cachedMd5.clone();
            } catch (CloneNotSupportedException ignored) {
                // Fall back to channel re-read below.
            }
        }
        if (!readable) {
            throw new IllegalStateException("Channel is not readable to recompute MD5 after positional patch");
        }
        MessageDigest recompute = newMd5();
        ByteBuffer readBuf = ByteBuffer.allocate(buffer.capacity());
        long off = 0;
        long total = flushedPos;
        while (off < total) {
            readBuf.clear();
            int limit = (int) Math.min(readBuf.capacity(), total - off);
            readBuf.limit(limit);
            int r = channel.read(readBuf, off);
            if (r < 0) {
                break;
            }
            recompute.update(readBuf.array(), 0, r);
            off += r;
        }
        cachedMd5 = recompute.digest();
        return cachedMd5.clone();
    }

    /** Flushes buffered writes and returns lowercase hexadecimal MD5 string. */
    public String md5Hex() throws IOException {
        return HexFormat.of().formatHex(digestMd5());
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        try {
            flushBuffer();
        } finally {
            closed = true;
            if (ownsChannel) {
                channel.close();
            }
        }
    }

    private void flushBuffer() throws IOException {
        int len = buffer.position();
        if (len == 0) {
            return;
        }
        buffer.flip();
        if (md5 != null && !md5Invalidated) {
            md5.update(buffer.array(), buffer.arrayOffset(), len);
        }
        writeChannelFully(buffer, flushedPos);
        flushedPos += len;
        buffer.clear();
    }

    private void writeChannelFully(ByteBuffer src, long targetPos) throws IOException {
        long p = targetPos;
        while (src.hasRemaining()) {
            int written = channel.write(src, p);
            p += written;
        }
    }

    private void ensureOpen() throws IOException {
        if (closed) {
            throw new IOException("PagedChannelWriter is closed");
        }
    }
}
