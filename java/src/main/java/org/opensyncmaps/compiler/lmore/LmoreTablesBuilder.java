package org.opensyncmaps.compiler.lmore;

import org.opensyncmaps.kaitai.LmoreTables;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * Constructs {@code lmore_data/tables.binary} ({@link LmoreTables}, hard-coded 5 codebooks).
 */
public final class LmoreTablesBuilder {
    public static final int TABLE_COUNT = 5;

    private LmoreTablesBuilder() {}

    public static LmoreTables assemble(List<CanonicalHuffmanTable> tables) {
        if (tables.size() != TABLE_COUNT) {
            throw new IllegalArgumentException("Expected " + TABLE_COUNT + " tables, got " + tables.size());
        }
        LmoreTables root = new LmoreTables();
        List<LmoreTables.HuffmanTable> ktList = new ArrayList<>(TABLE_COUNT);
        for (int i = 0; i < TABLE_COUNT; i++) {
            CanonicalHuffmanTable t = tables.get(i);
            if (t.buckets().isEmpty() || t.symbolCount() == 0) {
                throw new IllegalArgumentException("Table " + i + " cannot be empty (0x103a130c rejects 0 buckets)");
            }
            ktList.add(t.toKaitai(root));
        }
        root.setTables(ktList);
        root._check();
        return root;
    }

    /** Minimal structurally valid 5-table codebook (strides 5, 2, 2, 4, 2). */
    public static LmoreTables buildDefaultTables() {
        int[] strides = {5, 2, 2, 4, 2};
        long[] freqs = {55, 34, 21, 13, 8, 5, 3, 2, 1, 1};
        List<CanonicalHuffmanTable> built = new ArrayList<>(TABLE_COUNT);
        for (int ti = 0; ti < TABLE_COUNT; ti++) {
            int stride = strides[ti];
            List<CanonicalHuffmanTable.SymbolFreq> entries = new ArrayList<>(freqs.length);
            for (int i = 0; i < freqs.length; i++) {
                byte[] payload = new byte[stride];
                ByteBuffer bb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(i);
                System.arraycopy(bb.array(), 0, payload, 0, Math.min(stride, 8));
                entries.add(new CanonicalHuffmanTable.SymbolFreq(payload, freqs[i]));
            }
            built.add(CanonicalHuffmanTable.build(entries, freqs.length));
        }
        return assemble(built);
    }
}
