package org.opensyncmaps.compiler.poi;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Builder for {@code poi_master_record.prefix_book} canonical prefix tables and the
 * LSB-first bitstream writer used by {@code Multi New Name} and {@code Category Comp}.
 */
public final class LsbPrefixBookBuilder {
    public record CodeEntry(int width, int code, byte[] symbol) {}

    public static final class LsbBitWriter {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int currentByte;
        private int bitInByte;

        public void writeBit(int bit) {
            if ((bit & 1) != 0) {
                currentByte |= (1 << bitInByte);
            }
            bitInByte++;
            if (bitInByte == 8) {
                out.write(currentByte);
                currentByte = 0;
                bitInByte = 0;
            }
        }

        public void writeBitsLsbU8(int value) {
            for (int b = 0; b < 8; b++) {
                writeBit((value >>> b) & 1);
            }
        }

        public void writePrefixCode(int width, int msbCode) {
            for (int shift = width - 1; shift >= 0; shift--) {
                writeBit((msbCode >>> shift) & 1);
            }
        }

        public int bitPosition() {
            return out.size() * 8 + bitInByte;
        }

        public void alignToByteZero() {
            if (bitInByte > 0) {
                out.write(currentByte);
                currentByte = 0;
                bitInByte = 0;
            }
        }

        public void writeRawAlignedBytes(byte[] bytes) {
            alignToByteZero();
            out.writeBytes(bytes);
        }

        public byte[] toByteArray() {
            byte[] head = out.toByteArray();
            if (bitInByte == 0) {
                return head;
            }
            byte[] full = Arrays.copyOf(head, head.length + 1);
            full[head.length] = (byte) currentByte;
            return full;
        }
    }

    public record BuiltBook(
            byte[] encodedBytes,
            int symbolWidth,
            List<CodeEntry> entries,
            Map<String, CodeEntry> bySymbolHex) {
        public CodeEntry lookup(byte[] symbol) {
            String key = bytesKey(symbol);
            CodeEntry e = bySymbolHex.get(key);
            if (e == null) {
                throw new IllegalArgumentException("Symbol missing from prefix book: " + key);
            }
            return e;
        }
    }

    private sealed interface Node permits LeafNode, BranchNode {}
    private record LeafNode(int idx, long freq) implements Node {}
    private record BranchNode(Node left, Node right, long freq) implements Node {}

    private LsbPrefixBookBuilder() {}

    /**
     * Builds a canonical complete prefix book accepted by {@code poi_master_record.prefix_book}
     * and native {@code 0x10603a28} / {@code 0x1063b994}. Supports {@code symbols.size() >= 1}.
     */
    public static BuiltBook build(List<byte[]> orderedSymbols, int symbolWidth, long[] frequencies) {
        if (orderedSymbols.isEmpty()) {
            throw new IllegalArgumentException("Prefix book requires >= 1 symbol");
        }
        int n = orderedSymbols.size();
        for (byte[] s : orderedSymbols) {
            if (s.length != symbolWidth) {
                throw new IllegalArgumentException("Symbol width mismatch: expected " + symbolWidth + " got " + s.length);
            }
        }

        int[] widths = new int[n];
        if (n == 1) {
            widths[0] = 0;
        } else {
            PriorityQueue<Node> pq = new PriorityQueue<>(Comparator
                    .comparingLong((Node node) -> node instanceof LeafNode l ? l.freq() : ((BranchNode) node).freq()));
            for (int i = 0; i < n; i++) {
                long f = (frequencies != null && i < frequencies.length) ? Math.max(1L, frequencies[i]) : 1L;
                pq.add(new LeafNode(i, f));
            }
            while (pq.size() > 1) {
                Node a = pq.poll();
                Node b = pq.poll();
                long sum = (a instanceof LeafNode la ? la.freq() : ((BranchNode) a).freq())
                        + (b instanceof LeafNode lb ? lb.freq() : ((BranchNode) b).freq());
                pq.add(new BranchNode(a, b, sum));
            }
            assignDepths(pq.poll(), 0, widths);
            for (int i = 0; i < n; i++) {
                if (widths[i] == 0) widths[i] = 1;
                if (widths[i] > 28) widths[i] = 28;
            }
        }

        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, Comparator.comparingInt((Integer i) -> widths[i]).thenComparingInt(i -> i));

        List<byte[]> sortedSyms = new ArrayList<>(n);
        int[] sortedWidths = new int[n];
        for (int i = 0; i < n; i++) {
            sortedSyms.add(orderedSymbols.get(order[i]));
            sortedWidths[i] = widths[order[i]];
        }

        // Group symbols by width and assign canonical codes starting from 0
        record GroupRun(int bitWidth, int startIdx, int count, int firstCode) {}
        List<GroupRun> groups = new ArrayList<>();
        int[] codes = new int[n];
        int code = 0;
        int prevWidth = sortedWidths[0];
        int runStart = 0;
        for (int i = 0; i < n; i++) {
            int w = sortedWidths[i];
            if (w != prevWidth) {
                groups.add(new GroupRun(prevWidth, runStart, i - runStart, code - (i - runStart)));
                code <<= (w - prevWidth);
                prevWidth = w;
                runStart = i;
            }
            codes[i] = code;
            code++;
        }
        int lastStartCode = code - (n - runStart);
        groups.add(new GroupRun(prevWidth, runStart, n - runStart, lastStartCode));

        int groupTableOffset = 32;
        int symbolPointerOffset = groupTableOffset + groups.size() * 12;
        int symbolPointerCount = n + 1;
        int symbolDataOffset = symbolPointerOffset + symbolPointerCount * 4;
        int totalBytes = symbolDataOffset + n * symbolWidth;

        ByteBuffer buf = ByteBuffer.allocate(totalBytes).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(totalBytes);
        buf.putInt(0);
        buf.putInt(groups.size());
        buf.putInt(groupTableOffset);
        buf.putInt(symbolPointerCount);
        buf.putInt(symbolPointerOffset);
        buf.putInt(symbolDataOffset);
        buf.putInt(0); // miss_sentinel

        for (GroupRun g : groups) {
            int firstLeftAligned = g.firstCode() << (32 - g.bitWidth());
            int firstPtrOff = symbolPointerOffset + g.startIdx() * 4;
            buf.putInt(firstLeftAligned);
            buf.putInt(firstPtrOff);
            buf.put((byte) (g.bitWidth() & 0xff));
            buf.put((byte) (g.count() & 0xff));
            buf.putShort((short) 0);
        }

        for (int i = 0; i <= n; i++) {
            buf.putInt(symbolDataOffset + i * symbolWidth);
        }

        List<CodeEntry> entries = new ArrayList<>(n);
        Map<String, CodeEntry> lookup = new LinkedHashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            byte[] sym = sortedSyms.get(i);
            buf.put(sym);
            CodeEntry ce = new CodeEntry(sortedWidths[i], codes[i], sym);
            entries.add(ce);
            lookup.put(bytesKey(sym), ce);
        }
        return new BuiltBook(buf.array(), symbolWidth, entries, lookup);
    }

    private static void assignDepths(Node node, int depth, int[] out) {
        if (node instanceof LeafNode l) {
            out[l.idx()] = Math.max(1, depth);
        } else if (node instanceof BranchNode b) {
            assignDepths(b.left(), depth + 1, out);
            assignDepths(b.right(), depth + 1, out);
        }
    }

    private static String bytesKey(byte[] raw) {
        StringBuilder sb = new StringBuilder(raw.length * 2);
        for (byte b : raw) {
            sb.append(Character.forDigit((b >>> 4) & 0xf, 16))
                    .append(Character.forDigit(b & 0xf, 16));
        }
        return sb.toString();
    }
}
