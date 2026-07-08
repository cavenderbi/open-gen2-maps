package org.opensyncmaps.compiler.lmore;

import org.opensyncmaps.kaitai.LmoreTables;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Canonical Huffman codebook builder and encoder/decoder compatible with
 * {@code lmore_data/tables.binary} ({@link LmoreTables}, {@code 0x103a130c}, {@code 0x103ade18}).
 */
public final class CanonicalHuffmanTable {
    public record Bucket(int firstCode, int bitLength, int symbolBase) {}
    public record SymbolFreq(byte[] payload, long freq) {}
    public record EncodedCode(int leftAlignedCode, int bitLength) {}
    public record DecodedSymbol(byte[] payload, int bitLength) {}

    private final List<Bucket> buckets;
    private final int symbolStride;
    private final byte[] symbols;
    private final long sentinelIndex;

    public CanonicalHuffmanTable(List<Bucket> buckets, int symbolStride, byte[] symbols, long sentinelIndex) {
        this.buckets = List.copyOf(buckets);
        this.symbolStride = symbolStride;
        this.symbols = symbols.clone();
        this.sentinelIndex = sentinelIndex;
    }

    public static CanonicalHuffmanTable fromKaitai(LmoreTables.HuffmanTable kt) {
        List<Bucket> buckets = new ArrayList<>(kt.buckets().size());
        for (LmoreTables.HuffmanBucket b : kt.buckets()) {
            buckets.add(new Bucket((int) b.firstCode(), b.bitLength(), b.symbolBase()));
        }
        int stride = (int) kt.symbolStride();
        byte[] syms = new byte[kt.symbols().size() * stride];
        for (int i = 0; i < kt.symbols().size(); i++) {
            System.arraycopy(kt.symbols().get(i), 0, syms, i * stride, stride);
        }
        return new CanonicalHuffmanTable(buckets, stride, syms, kt.sentinelIndex());
    }

    public LmoreTables.HuffmanTable toKaitai(LmoreTables root) {
        LmoreTables.HuffmanTable kt = new LmoreTables.HuffmanTable(null, root, root);
        kt.setNBuckets(buckets.size());
        kt.setNSymbols(symbolCount());
        kt.setSymbolStride(symbolStride);
        kt.setSentinelIndex(sentinelIndex);

        List<LmoreTables.HuffmanBucket> kbList = new ArrayList<>(buckets.size());
        for (Bucket b : buckets) {
            LmoreTables.HuffmanBucket kb = new LmoreTables.HuffmanBucket(null, kt, root);
            kb.setFirstCode(Integer.toUnsignedLong(b.firstCode()));
            long packed = (Integer.toUnsignedLong(b.symbolBase()) << 8) | (b.bitLength() & 0xffL);
            kb.setBitLenAndBase(packed);
            kb._check();
            kbList.add(kb);
        }
        kt.setBuckets(kbList);

        List<byte[]> kSyms = new ArrayList<>(symbolCount());
        for (int i = 0; i < symbolCount(); i++) {
            kSyms.add(symbol(i));
        }
        kt.setSymbols(kSyms);
        kt._check();
        return kt;
    }

    public List<Bucket> buckets() { return buckets; }
    public int symbolStride() { return symbolStride; }
    public long sentinelIndex() { return sentinelIndex; }

    public int symbolCount() {
        return symbolStride == 0 ? 0 : symbols.length / symbolStride;
    }

    public byte[] symbol(int idx) {
        int off = idx * symbolStride;
        return Arrays.copyOfRange(symbols, off, off + symbolStride);
    }

    private Bucket findBucketForPeek(long peekU32) {
        int i = 0;
        while (i < buckets.size() && Long.compareUnsigned(peekU32, Integer.toUnsignedLong(buckets.get(i).firstCode())) >= 0) {
            i++;
        }
        if (i == 0) {
            throw new IllegalArgumentException("Peek precedes first bucket");
        }
        return buckets.get(i - 1);
    }

    public DecodedSymbol decode(int peek32) {
        long peekU = Integer.toUnsignedLong(peek32);
        Bucket b = findBucketForPeek(peekU);
        long firstU = Integer.toUnsignedLong(b.firstCode());
        long idx = ((peekU - firstU) >>> (32 - b.bitLength())) + b.symbolBase();
        if (idx == sentinelIndex) {
            throw new IllegalStateException("Decoded sentinel index " + idx);
        }
        return new DecodedSymbol(symbol((int) idx), b.bitLength());
    }

    public EncodedCode encode(int index) {
        if (index < 0 || index >= symbolCount()) {
            throw new IllegalArgumentException("Symbol index out of range: " + index);
        }
        if (Integer.toUnsignedLong(index) == sentinelIndex) {
            throw new IllegalArgumentException("Use encodeSentinel() for sentinel index " + index);
        }
        return encodeIndexInternal(index, true);
    }

    public EncodedCode encodeSentinel() {
        if (sentinelIndex >= symbolCount()) {
            throw new IllegalStateException("No in-range sentinel index: " + sentinelIndex);
        }
        return encodeIndexInternal((int) sentinelIndex, false);
    }

    private EncodedCode encodeIndexInternal(int index, boolean expectNonSentinel) {
        for (Bucket b : buckets) {
            if (b.bitLength() == 0 || b.bitLength() > 32 || index < b.symbolBase()) {
                continue;
            }
            long offset = Integer.toUnsignedLong(index - b.symbolBase());
            int shift = 32 - b.bitLength();
            if (b.bitLength() < 32 && offset >= (1L << b.bitLength())) {
                continue;
            }
            int candidate = (int) (Integer.toUnsignedLong(b.firstCode()) + (offset << shift));
            long peekU = Integer.toUnsignedLong(candidate);
            Bucket resolved = findBucketForPeek(peekU);
            if (resolved.bitLength() != b.bitLength()) {
                continue;
            }
            long gotIdx = ((peekU - Integer.toUnsignedLong(resolved.firstCode())) >>> (32 - resolved.bitLength())) + resolved.symbolBase();
            if (gotIdx == index && (expectNonSentinel ? gotIdx != sentinelIndex : gotIdx == sentinelIndex)) {
                return new EncodedCode(candidate, b.bitLength());
            }
        }
        throw new IllegalStateException("No bucket resolves symbol index " + index);
    }

    public static CanonicalHuffmanTable build(List<SymbolFreq> entries, long sentinelIndex) {
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("Huffman table requires at least one symbol (bucketCount > 0)");
        }
        int stride = entries.get(0).payload().length;
        if (stride <= 0) {
            throw new IllegalArgumentException("Symbol stride must be > 0");
        }
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).payload().length != stride) {
                throw new IllegalArgumentException("Entry " + i + " stride mismatch");
            }
        }

        int[] lengths = computeCodeLengths(entries);
        Integer[] order = new Integer[entries.size()];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.<Integer>comparingInt(i -> lengths[i]).thenComparingInt(i -> i));

        int maxLen = 0;
        for (int l : lengths) {
            if (l > maxLen) {
                maxLen = l;
            }
        }
        int[] blCount = new int[maxLen + 1];
        for (int l : lengths) {
            blCount[l]++;
        }
        int[] nextCode = new int[maxLen + 1];
        int code = 0;
        for (int l = 1; l <= maxLen; l++) {
            code = (code + blCount[l - 1]) << 1;
            nextCode[l] = code;
        }

        List<Bucket> buckets = new ArrayList<>();
        byte[] syms = new byte[entries.size() * stride];
        int prevLen = -1;
        int outCount = 0;
        for (int idx : order) {
            int l = lengths[idx];
            if (l != prevLen) {
                int start = nextCode[l];
                buckets.add(new Bucket(start << (32 - l), l, outCount));
                prevLen = l;
            }
            nextCode[l]++;
            System.arraycopy(entries.get(idx).payload(), 0, syms, outCount * stride, stride);
            outCount++;
        }
        return new CanonicalHuffmanTable(buckets, stride, syms, sentinelIndex);
    }

    private static final class Node {
        final long freq;
        final int seq;
        final int entryIndex;
        final Node left, right;

        Node(long freq, int seq, int entryIndex, Node left, Node right) {
            this.freq = freq;
            this.seq = seq;
            this.entryIndex = entryIndex;
            this.left = left;
            this.right = right;
        }
    }

    private static int[] computeCodeLengths(List<SymbolFreq> entries) {
        int n = entries.size();
        int[] lengths = new int[n];
        if (n == 1) {
            lengths[0] = 1;
            return lengths;
        }
        PriorityQueue<Node> pq = new PriorityQueue<>(
                Comparator.<Node>comparingLong(a -> a.freq).thenComparingInt(a -> a.seq));
        int seq = 0;
        for (int i = 0; i < n; i++) {
            long f = Math.max(1L, entries.get(i).freq());
            pq.add(new Node(f, seq++, i, null, null));
        }
        while (pq.size() > 1) {
            Node a = pq.poll();
            Node b = pq.poll();
            pq.add(new Node(a.freq + b.freq, seq++, -1, a, b));
        }
        walkDepth(pq.poll(), 0, lengths);
        return lengths;
    }

    private static void walkDepth(Node node, int depth, int[] lengths) {
        if (node.entryIndex >= 0) {
            int d = depth == 0 ? 1 : depth;
            if (d > 32) {
                throw new IllegalStateException("Huffman code length " + d + " exceeds 32-bit bucket width");
            }
            lengths[node.entryIndex] = d;
            return;
        }
        walkDepth(node.left, depth + 1, lengths);
        walkDepth(node.right, depth + 1, lengths);
    }
}
