package org.opensyncmaps.compiler.poi;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.Deflater;

/**
 * Compiler building 8192-byte zlib-paged {@code Data/tmdb/poi_*_speller_*.index}
 * archives ({@code poi_speller_index.ksy}) for in-state, nearby, and phone POI spellers.
 */
public final class PoiSpellerIndexBuilder {
    public static final int MAGIC = 0xFE46B546;
    public static final int PAGE_SIZE = 8192;
    public static final int PREFIX_TRIE_THRESHOLD = 64;
    private static final long MAX_U32 = 0xffff_ffffL;

    public record SpellerPosting(
            List<Integer> symbolIds,
            int poiKey,
            int lonMicro,
            int latMicro) {}

    public record InstateCategoryPosting(int categoryId, List<SpellerPosting> postings) {}

    public record InstateStateGroup(
            String countryCode,
            String langCode,
            String stateCode,
            List<InstateCategoryPosting> categoryPostings) {}

    public record BuiltNearbyIndex(byte[] fileBytes, int rootOffset, int rootLength) {}

    public record BuiltNearbyFileIndex(int rootOffset, int rootLength) {}

    public record NearbySpan(int offset, int length) {}

    public record BuiltNearbyCatalogFileIndex(
            int rootOffset, int rootLength, Map<Integer, NearbySpan> categorySpans) {}

    private static final class PrefixNode {
        int[] edgeSymbols;
        final List<SpellerPosting> postings = new ArrayList<>();
        final TreeMap<Integer, PrefixNode> children = new TreeMap<>();

        PrefixNode(int[] edgeSymbols) {
            this.edgeSymbols = edgeSymbols;
        }
    }

    private PoiSpellerIndexBuilder() {}

    /**
     * Encodes an MSB-first base-128 varint matching {@code poi_speller_index.speller_vlq_u4}.
     */
    public static void writeVlqU4(ByteArrayOutputStream out, long value) {
        long v = value & 0xffffffffL;
        byte[] tmp = new byte[5];
        int pos = 4;
        tmp[pos] = (byte) (v & 0x7f);
        v >>>= 7;
        while (v != 0) {
            pos--;
            tmp[pos] = (byte) ((v & 0x7f) | 0x80);
            v >>>= 7;
        }
        out.write(tmp, pos, 5 - pos);
    }

    private static void writeVlqU4(OutputStream out, long value) throws IOException {
        long v = value & 0xffffffffL;
        byte[] tmp = new byte[5];
        int pos = 4;
        tmp[pos] = (byte) (v & 0x7f);
        v >>>= 7;
        while (v != 0) {
            pos--;
            tmp[pos] = (byte) ((v & 0x7f) | 0x80);
            v >>>= 7;
        }
        out.write(tmp, pos, 5 - pos);
    }

    /**
     * Builds a flat trie block accepted by {@code speller_trie_block} and {@code POIFlatTrie}.
     */
    public static byte[] buildFlatTrieBlock(List<SpellerPosting> postings, boolean isNearby) {
        if (postings.isEmpty()) {
            return new byte[0];
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x00);
        out.write(0x01);

        int count = postings.size();
        for (int i = 0; i < count; i++) {
            SpellerPosting p = postings.get(i);
            ByteArrayOutputStream lbl = new ByteArrayOutputStream();
            List<Integer> syms = p.symbolIds().isEmpty() ? List.of(1) : p.symbolIds();
            for (int sym : syms) {
                writeVlqU4(lbl, sym);
            }
            byte[] lblBytes = lbl.toByteArray();
            if (lblBytes.length > 255) {
                lblBytes = Arrays.copyOf(lblBytes, 255);
            }
            out.write(lblBytes.length);
            out.writeBytes(lblBytes);

            // 0x80=is_leaf | 0x10=has_primary | (0x40 if first child) | (0x20 if last sibling)
            int flags = 0x90;
            if (i == 0) flags |= 0x40;
            if (i == count - 1) flags |= 0x20;
            out.write(flags);

            writeVlqU4(out, 1); // primary_count = 1
            if (isNearby) {
                writeNearbyRecord(out, p);
            } else {
                writeIntLe(out, p.poiKey());
            }
        }
        return out.toByteArray();
    }

    /**
     * Builds a prefix-compressed multi-node radix/prefix {@code speller_trie_block} sharing common
     * prefix symbol sequences across internal nodes ({@code !is_leaf}) while remaining 100%
     * parseable by {@code PoiSpellerIndex.SpellerTrieBlock}.
     */
    public static byte[] buildPrefixTrieBlock(List<SpellerPosting> postings, boolean isNearby) {
        if (postings.isEmpty()) {
            return new byte[0];
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            writePrefixTrieBlock(out, postings, isNearby);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    private static byte[] buildAutoTrieBlock(List<SpellerPosting> postings, boolean isNearby) {
        if (postings.size() > PREFIX_TRIE_THRESHOLD) {
            return buildPrefixTrieBlock(postings, isNearby);
        }
        return buildFlatTrieBlock(postings, isNearby);
    }

    private static long writeAutoTrieBlock(OutputStream out, List<SpellerPosting> postings, boolean isNearby)
            throws IOException {
        if (postings.isEmpty()) {
            return 0L;
        }
        if (postings.size() > PREFIX_TRIE_THRESHOLD) {
            return writePrefixTrieBlock(out, postings, isNearby);
        }
        byte[] block = buildFlatTrieBlock(postings, isNearby);
        out.write(block);
        return block.length;
    }

    private static long writePrefixTrieBlock(OutputStream out, List<SpellerPosting> postings, boolean isNearby)
            throws IOException {
        if (postings.isEmpty()) {
            return 0L;
        }
        PrefixNode root = new PrefixNode(new int[0]);
        for (SpellerPosting p : postings) {
            List<Integer> rawSyms = p.symbolIds().isEmpty() ? List.of(1) : p.symbolIds();
            int[] syms = new int[rawSyms.size()];
            for (int i = 0; i < rawSyms.size(); i++) {
                syms[i] = rawSyms.get(i);
            }
            insertRadix(root, syms, p);
        }
        splitOversizedLabels(root);

        // Iterative pre-order DFS serialization
        record Frame(PrefixNode node, boolean isFirstChild, boolean isLastSibling) {}
        Deque<Frame> stack = new ArrayDeque<>();
        List<PrefixNode> rootChildren = new ArrayList<>(root.children.values());
        for (int i = rootChildren.size() - 1; i >= 0; i--) {
            stack.push(new Frame(rootChildren.get(i), i == 0, i == rootChildren.size() - 1));
        }

        long bytesWritten = 2L;
        out.write(0x00);
        out.write(0x01);

        ByteArrayOutputStream lblBuf = new ByteArrayOutputStream(64);
        byte[] keyBuf = new byte[16];
        while (!stack.isEmpty()) {
            Frame f = stack.pop();
            PrefixNode node = f.node();
            lblBuf.reset();
            for (int sym : node.edgeSymbols) {
                writeVlqU4(lblBuf, sym);
            }
            byte[] lblBytes = lblBuf.toByteArray();
            out.write(lblBytes.length);
            out.write(lblBytes);
            bytesWritten += 1L + lblBytes.length;

            int flags = 0;
            if (node.children.isEmpty()) flags |= 0x80; // is_leaf
            if (f.isFirstChild()) flags |= 0x40;
            if (f.isLastSibling()) flags |= 0x20;
            if (!node.postings.isEmpty()) flags |= 0x10; // has_primary
            out.write(flags);
            bytesWritten += 1L;

            if (!node.postings.isEmpty()) {
                int pCount = node.postings.size();
                ByteArrayOutputStream cntBuf = new ByteArrayOutputStream(5);
                writeVlqU4(cntBuf, pCount);
                byte[] cntBytes = cntBuf.toByteArray();
                out.write(cntBytes);
                bytesWritten += cntBytes.length;

                for (SpellerPosting p : node.postings) {
                    if (isNearby) {
                        putLeInt(keyBuf, 0, p.poiKey());
                        putLeInt(keyBuf, 4, p.lonMicro());
                        putLeInt(keyBuf, 8, p.latMicro());
                        putLeInt(keyBuf, 12, 0);
                        out.write(keyBuf, 0, 16);
                        bytesWritten += 16L;
                    } else {
                        putLeInt(keyBuf, 0, p.poiKey());
                        out.write(keyBuf, 0, 4);
                        bytesWritten += 4L;
                    }
                }
            }

            if (!node.children.isEmpty()) {
                List<PrefixNode> kids = new ArrayList<>(node.children.values());
                for (int i = kids.size() - 1; i >= 0; i--) {
                    stack.push(new Frame(kids.get(i), i == 0, i == kids.size() - 1));
                }
            }
        }
        return bytesWritten;
    }

    private static void insertRadix(PrefixNode root, int[] syms, SpellerPosting posting) {
        PrefixNode cur = root;
        int pos = 0;
        while (pos < syms.length) {
            PrefixNode child = cur.children.get(syms[pos]);
            if (child == null) {
                PrefixNode leaf = new PrefixNode(Arrays.copyOfRange(syms, pos, syms.length));
                leaf.postings.add(posting);
                cur.children.put(syms[pos], leaf);
                return;
            }
            int[] edge = child.edgeSymbols;
            int maxLcp = Math.min(edge.length, syms.length - pos);
            int lcp = 0;
            while (lcp < maxLcp && edge[lcp] == syms[pos + lcp]) {
                lcp++;
            }
            if (lcp < edge.length) {
                PrefixNode split = new PrefixNode(Arrays.copyOfRange(edge, 0, lcp));
                child.edgeSymbols = Arrays.copyOfRange(edge, lcp, edge.length);
                split.children.put(child.edgeSymbols[0], child);
                cur.children.put(split.edgeSymbols[0], split);
                child = split;
            }
            pos += lcp;
            if (pos == syms.length) {
                child.postings.add(posting);
                return;
            }
            cur = child;
        }
    }

    private static void splitOversizedLabels(PrefixNode root) {
        Deque<PrefixNode> stack = new ArrayDeque<>();
        for (PrefixNode c : root.children.values()) {
            stack.push(c);
        }
        while (!stack.isEmpty()) {
            PrefixNode node = stack.pop();
            int[] syms = node.edgeSymbols;
            int totalBytes = 0;
            int splitIdx = syms.length;
            for (int i = 0; i < syms.length; i++) {
                int w = vlqByteLen(syms[i]);
                if (totalBytes + w > 255) {
                    splitIdx = i;
                    break;
                }
                totalBytes += w;
            }
            if (splitIdx < syms.length) {
                PrefixNode tail = new PrefixNode(Arrays.copyOfRange(syms, splitIdx, syms.length));
                tail.postings.addAll(node.postings);
                tail.children.putAll(node.children);
                node.edgeSymbols = Arrays.copyOfRange(syms, 0, splitIdx);
                node.postings.clear();
                node.children.clear();
                node.children.put(tail.edgeSymbols[0], tail);
                stack.push(tail);
            } else {
                for (PrefixNode c : node.children.values()) {
                    stack.push(c);
                }
            }
        }
    }

    private static int vlqByteLen(int sym) {
        long v = Integer.toUnsignedLong(sym);
        int len = 1;
        v >>>= 7;
        while (v != 0) {
            len++;
            v >>>= 7;
        }
        return len;
    }

    /**
     * Builds {@code poi_in_state_speller_nauc.index} containing a single country, language,
     * and state with category speller tries.
     */
    public static byte[] buildInstateSpeller(
            String countryCode,
            String langCode,
            String stateCode,
            List<InstateCategoryPosting> categoryPostings) {
        return buildInstateSpeller(List.of(
                new InstateStateGroup(countryCode, langCode, stateCode, categoryPostings)));
    }

    /**
     * Builds a multi-country / multi-language / multi-state {@code poi_in_state_speller_*.index}
     * archive matching {@code poi_speller_index.ksy}.
     */
    public static byte[] buildInstateSpeller(List<InstateStateGroup> stateGroups) {
        return buildInstateSpeller("poi_in_state_speller_nauc.index", stateGroups);
    }

    /**
     * Builds a multi-country / multi-language / multi-state {@code poi_in_state_speller_*.index}
     * archive with the given embedded entry name.
     */
    public static byte[] buildInstateSpeller(String entryName, List<InstateStateGroup> stateGroups) {
        try {
            ByteArrayOutputStream logical = new ByteArrayOutputStream();
            writeInstateLogicalStream(logical, stateGroups);
            return packagePagedArchive(entryName, logical.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Streaming builder for multi-country / multi-language / multi-state
     * {@code poi_in_state_speller_*.index} archives using {@link FileChannel}.
     */
    public static void buildInstateSpellerToFile(
            String entryName, List<InstateStateGroup> stateGroups, Path outIndexFile) throws IOException {
        Path tmp = createTempLogicalFile(outIndexFile);
        try {
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(tmp), 64 * 1024)) {
                writeInstateLogicalStream(out, stateGroups);
            }
            packagePagedArchiveToFile(entryName, tmp, outIndexFile);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void writeInstateLogicalStream(OutputStream out, List<InstateStateGroup> stateGroups)
            throws IOException {
        // Group by (country -> language -> state), merging duplicate (country, lang, state) groups if any
        TreeMap<String, TreeMap<String, TreeMap<String, List<InstateCategoryPosting>>>> grouped = new TreeMap<>();
        if (stateGroups != null) {
            for (InstateStateGroup sg : stateGroups) {
                String c = (sg.countryCode() == null || sg.countryCode().isBlank()) ? "USA" : sg.countryCode().trim();
                String l = (sg.langCode() == null || sg.langCode().isBlank()) ? "ENG" : sg.langCode().trim();
                String s = (sg.stateCode() == null || sg.stateCode().isBlank()) ? "NA" : sg.stateCode().trim();
                List<InstateCategoryPosting> list = grouped
                        .computeIfAbsent(c, k -> new TreeMap<>())
                        .computeIfAbsent(l, k -> new TreeMap<>())
                        .computeIfAbsent(s, k -> new ArrayList<>());
                if (sg.categoryPostings() != null) {
                    list.addAll(sg.categoryPostings());
                }
            }
        }
        if (grouped.isEmpty()) {
            grouped.computeIfAbsent("USA", k -> new TreeMap<>())
                    .computeIfAbsent("ENG", k -> new TreeMap<>())
                    .put("NA", List.of());
        }

        int countryCount = grouped.size();
        int totalLangRows = 0;
        int totalStateRows = 0;
        long totalCatRows = 0L;
        record StateEntry(String stateCode, List<InstateCategoryPosting> cats) {}
        List<StateEntry> flatStates = new ArrayList<>();

        for (TreeMap<String, TreeMap<String, List<InstateCategoryPosting>>> langMap : grouped.values()) {
            totalLangRows += langMap.size();
            for (TreeMap<String, List<InstateCategoryPosting>> stMap : langMap.values()) {
                totalStateRows += stMap.size();
                for (Map.Entry<String, List<InstateCategoryPosting>> stEntry : stMap.entrySet()) {
                    List<InstateCategoryPosting> mergedCats = mergeCategoryPostings(stEntry.getValue());
                    flatStates.add(new StateEntry(stEntry.getKey(), mergedCats));
                    totalCatRows += Math.max(1, mergedCats.size());
                }
            }
        }

        long dirBodySize = 4L + countryCount * 8L + totalLangRows * 8L + totalStateRows * 72L;
        long headerSize = 4L + dirBodySize;
        long catTablesStart = headerSize;
        long catTablesBytes = totalCatRows * 12L;
        long triesStart = catTablesStart + catTablesBytes;
        requireU32(triesStart, "instateTriesStart");

        // Pre-write trie blocks to a temporary buffer/stream? No: we can build catTables and stream tries
        // sequentially by computing each trie block! For multi-GB instate, we can write tries to a temp file
        // OR write directory + catTables first? Wait: catTables need exact posting_offset & posting_length!
        // To avoid holding huge tries in memory, stream trie bytes into a temp file while recording catTable bytes!
        Path triesTmp = Files.createTempFile("instate-tries-", ".bin");
        try {
            ByteBuffer catTablesBuf = ByteBuffer.allocate((int) catTablesBytes).order(ByteOrder.LITTLE_ENDIAN);
            ByteBuffer dir = ByteBuffer.allocate((int) headerSize).order(ByteOrder.LITTLE_ENDIAN);
            dir.putInt((int) dirBodySize);
            dir.putInt(countryCount);

            for (Map.Entry<String, TreeMap<String, TreeMap<String, List<InstateCategoryPosting>>>> ce : grouped.entrySet()) {
                putTag4(dir, ce.getKey());
                dir.putInt(ce.getValue().size());
            }
            for (TreeMap<String, TreeMap<String, List<InstateCategoryPosting>>> langMap : grouped.values()) {
                for (Map.Entry<String, TreeMap<String, List<InstateCategoryPosting>>> le : langMap.entrySet()) {
                    putTag4(dir, le.getKey());
                    dir.putInt(le.getValue().size());
                }
            }

            long catCursor = catTablesStart;
            long trieCursor = triesStart;
            try (OutputStream trieOut = new BufferedOutputStream(Files.newOutputStream(triesTmp), 64 * 1024)) {
                for (StateEntry se : flatStates) {
                    int catCount = Math.max(1, se.cats().size());
                    int tableLen = catCount * 12;
                    byte[] stBytes = new byte[64];
                    byte[] rawSt = se.stateCode().getBytes(StandardCharsets.US_ASCII);
                    System.arraycopy(rawSt, 0, stBytes, 0, Math.min(63, rawSt.length));
                    dir.put(stBytes);
                    requireU32(catCursor, "stateCatTableOffset");
                    dir.putInt((int) catCursor);
                    dir.putInt(tableLen);
                    catCursor += tableLen;

                    if (se.cats().isEmpty()) {
                        catTablesBuf.putInt(137);
                        catTablesBuf.putInt(0);
                        catTablesBuf.putInt(0);
                    } else {
                        for (InstateCategoryPosting cp : se.cats()) {
                            long len = writeAutoTrieBlock(trieOut, cp.postings(), false);
                            long off = len == 0L ? 0L : trieCursor;
                            requireU32(off + len, "categoryPostingEnd");
                            catTablesBuf.putInt(cp.categoryId());
                            catTablesBuf.putInt((int) off);
                            catTablesBuf.putInt((int) len);
                            trieCursor += len;
                        }
                    }
                }
            }

            out.write(dir.array());
            out.write(catTablesBuf.array());
            Files.copy(triesTmp, out);
        } finally {
            Files.deleteIfExists(triesTmp);
        }
    }

    private static List<InstateCategoryPosting> mergeCategoryPostings(List<InstateCategoryPosting> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        TreeMap<Integer, List<SpellerPosting>> byCat = new TreeMap<>();
        for (InstateCategoryPosting cp : raw) {
            List<SpellerPosting> dest = byCat.computeIfAbsent(cp.categoryId(), k -> new ArrayList<>());
            if (cp.postings() != null) {
                dest.addAll(cp.postings());
            }
        }
        List<InstateCategoryPosting> out = new ArrayList<>(byCat.size());
        for (Map.Entry<Integer, List<SpellerPosting>> e : byCat.entrySet()) {
            out.add(new InstateCategoryPosting(e.getKey(), e.getValue()));
        }
        return out;
    }

    /**
     * Builds {@code poi_near_by_speller_nauc.index} and returns exact `(rootOffset, rootLength)`.
     */
    public static BuiltNearbyIndex buildNearbySpeller(List<SpellerPosting> postings) {
        return buildNearbySpeller("poi_near_by_speller_nauc.index", postings);
    }

    public static BuiltNearbyIndex buildNearbySpeller(String entryName, List<SpellerPosting> postings) {
        BuiltNearbyCatalogIndex cat = buildNearbySpellerWithCategories(entryName, postings, Map.of());
        return new BuiltNearbyIndex(cat.fileBytes(), cat.rootOffset(), cat.rootLength());
    }

    public record BuiltNearbyCatalogIndex(
            byte[] fileBytes, int rootOffset, int rootLength, Map<Integer, NearbySpan> categorySpans) {}

    public static BuiltNearbyCatalogIndex buildNearbySpellerWithCategories(
            String entryName,
            List<SpellerPosting> allPostings,
            Map<Integer, List<SpellerPosting>> byCategory) {
        ByteArrayOutputStream logical = new ByteArrayOutputStream();
        try {
            writeNearbyVersionHeader(logical);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        byte[] rootBlock = buildAutoTrieBlock(allPostings, true);
        int rootOffset = 64;
        logical.writeBytes(rootBlock);
        int cursor = rootOffset + rootBlock.length;
        Map<Integer, NearbySpan> catSpans = new java.util.LinkedHashMap<>();
        for (Map.Entry<Integer, List<SpellerPosting>> e : byCategory.entrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            byte[] catBlock = buildAutoTrieBlock(e.getValue(), true);
            logical.writeBytes(catBlock);
            catSpans.put(e.getKey(), new NearbySpan(cursor, catBlock.length));
            cursor += catBlock.length;
        }
        byte[] fileBytes = packagePagedArchive(entryName, logical.toByteArray());
        return new BuiltNearbyCatalogIndex(fileBytes, rootOffset, rootBlock.length, catSpans);
    }

    /**
     * Streaming builder for {@code poi_near_by_speller_*.index} using {@link FileChannel}.
     */
    public static BuiltNearbyFileIndex buildNearbySpellerToFile(
            String entryName, Path outIndexFile, List<SpellerPosting> postings) throws IOException {
        BuiltNearbyCatalogFileIndex cat = buildNearbySpellerWithCategoriesToFile(
                entryName, outIndexFile, postings, Map.of());
        return new BuiltNearbyFileIndex(cat.rootOffset(), cat.rootLength());
    }

    /**
     * Streaming builder for {@code poi_near_by_speller_*.index} with root + per-category trie blocks.
     */
    public static BuiltNearbyCatalogFileIndex buildNearbySpellerWithCategoriesToFile(
            String entryName,
            Path outIndexFile,
            List<SpellerPosting> allPostings,
            Map<Integer, List<SpellerPosting>> byCategory) throws IOException {
        Path tmp = createTempLogicalFile(outIndexFile);
        try {
            long cursor = 64L;
            long rootLen;
            Map<Integer, NearbySpan> catSpans = new java.util.LinkedHashMap<>();
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(tmp), 64 * 1024)) {
                writeNearbyVersionHeader(out);
                rootLen = writeAutoTrieBlock(out, allPostings, true);
                cursor += rootLen;
                for (Map.Entry<Integer, List<SpellerPosting>> e : byCategory.entrySet()) {
                    if (e.getValue().isEmpty()) {
                        continue;
                    }
                    requireU32(cursor, "nearbyCategoryOffset");
                    long catLen = writeAutoTrieBlock(out, e.getValue(), true);
                    requireU32(cursor + catLen, "nearbyCategoryEnd");
                    catSpans.put(e.getKey(), new NearbySpan((int) cursor, (int) catLen));
                    cursor += catLen;
                }
            }
            requireU32(64L + rootLen, "nearbyRootEnd");
            packagePagedArchiveToFile(entryName, tmp, outIndexFile);
            return new BuiltNearbyCatalogFileIndex(64, (int) rootLen, catSpans);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /**
     * Builds {@code poi_phone_name_speller_nauc.index} compatible with {@code phone_logical_header}.
     */
    public static byte[] buildPhoneSpeller(List<SpellerPosting> postings) {
        return buildPhoneSpeller("poi_phone_name_speller_nauc", postings);
    }

    public static byte[] buildPhoneSpeller(String entryName, List<SpellerPosting> postings) {
        byte[] rootBlock = buildAutoTrieBlock(postings, false);
        ByteArrayOutputStream logical = new ByteArrayOutputStream(72 + rootBlock.length);
        try {
            writePhoneHeader(logical, rootBlock.length);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        logical.writeBytes(rootBlock);
        return packagePagedArchive(entryName, logical.toByteArray());
    }

    /**
     * Streaming builder for {@code poi_phone_name_speller_*.index} using {@link FileChannel}.
     */
    public static void buildPhoneSpellerToFile(
            String entryName, Path outIndexFile, List<SpellerPosting> postings) throws IOException {
        Path tmpBody = createTempLogicalFile(outIndexFile);
        Path tmpFull = createTempLogicalFile(outIndexFile);
        try {
            long rootLen;
            try (OutputStream bodyOut = new BufferedOutputStream(Files.newOutputStream(tmpBody), 64 * 1024)) {
                rootLen = writeAutoTrieBlock(bodyOut, postings, false);
            }
            requireU32(72L + rootLen, "phoneRootEnd");
            try (OutputStream fullOut = new BufferedOutputStream(Files.newOutputStream(tmpFull), 64 * 1024)) {
                writePhoneHeader(fullOut, (int) rootLen);
                Files.copy(tmpBody, fullOut);
            }
            packagePagedArchiveToFile(entryName, tmpFull, outIndexFile);
        } finally {
            Files.deleteIfExists(tmpBody);
            Files.deleteIfExists(tmpFull);
        }
    }

    /**
     * Packages a logical stream into 8192-byte zlib-compressed pages with 0xFE46B546 header,
     * embedded file directory, and trailing 16-byte MD5 footer.
     */
    public static byte[] packagePagedArchive(String entryName, byte[] logicalStream) {
        int streamLen = Math.max(1, logicalStream.length);
        int pageCount = (streamLen + PAGE_SIZE - 1) / PAGE_SIZE;
        List<byte[]> compressedPages = new ArrayList<>(pageCount);
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
        try {
            byte[] plain = new byte[PAGE_SIZE];
            byte[] zBuf = new byte[PAGE_SIZE + 64];
            for (int p = 0; p < pageCount; p++) {
                int start = p * PAGE_SIZE;
                Arrays.fill(plain, (byte) 0);
                if (start < logicalStream.length) {
                    int copyLen = Math.min(PAGE_SIZE, logicalStream.length - start);
                    System.arraycopy(logicalStream, start, plain, 0, copyLen);
                }
                compressedPages.add(zlibCompress(deflater, plain, zBuf));
            }
        } finally {
            deflater.end();
        }

        int tableBytes = (pageCount + 1) * 4;
        int pagesStartAbs = 20 + tableBytes;
        int[] rawOffsets = new int[pageCount + 1];
        int cur = pagesStartAbs - 8;
        for (int p = 0; p < pageCount; p++) {
            rawOffsets[p] = cur;
            cur += compressedPages.get(p).length;
        }
        rawOffsets[pageCount] = cur;
        int directoryOffset = cur + 8;

        byte[] nameBytes = (entryName + "\0").getBytes(StandardCharsets.US_ASCII);
        int dirSectionBytes = 4 + 12 + nameBytes.length;
        int totalBeforeMd5 = directoryOffset + dirSectionBytes;

        ByteBuffer out = ByteBuffer.allocate(totalBeforeMd5 + 16).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(MAGIC);
        out.putInt(directoryOffset);
        out.putInt(logicalStream.length);
        out.putInt(PAGE_SIZE);
        out.putInt(pageCount);
        for (int off : rawOffsets) {
            out.putInt(off);
        }
        for (byte[] cp : compressedPages) {
            out.put(cp);
        }
        out.putInt(1);
        out.putInt(logicalStream.length);
        out.putInt(0);
        out.putInt(directoryOffset + 16);
        out.put(nameBytes);

        byte[] md5 = md5Prefix(out.array(), totalBeforeMd5);
        out.position(totalBeforeMd5);
        out.put(md5);
        return out.array();
    }

    /**
     * Streaming version of {@link #packagePagedArchive(String, byte[])} using {@link FileChannel}
     * and {@code long} offsets ({@code 0..4 GiB}), supporting multi-GiB logical streams without
     * large {@code byte[]} / {@link ByteBuffer} allocations.
     */
    public static void packagePagedArchiveToFile(
            String entryName, Path logicalStreamFile, Path outIndexFile) throws IOException {
        if (outIndexFile.getParent() != null) {
            Files.createDirectories(outIndexFile.getParent());
        }
        long streamLen = Files.size(logicalStreamFile);
        requireU32(streamLen, "logicalStreamLength");
        long effectiveLen = Math.max(1L, streamLen);
        long pageCountLong = (effectiveLen + PAGE_SIZE - 1L) / PAGE_SIZE;
        if (pageCountLong > Integer.MAX_VALUE - 2) {
            throw new IllegalStateException("Page count exceeds int range: " + pageCountLong);
        }
        int pageCount = (int) pageCountLong;
        long pagesStartAbs = 20L + (pageCount + 1L) * 4L;
        requireU32(pagesStartAbs, "pagesStartAbs");

        byte[] nameBytes = (entryName + "\0").getBytes(StandardCharsets.US_ASCII);
        int[] rawOffsets = new int[pageCount + 1];

        try (FileChannel inCh = FileChannel.open(logicalStreamFile, StandardOpenOption.READ);
             FileChannel outCh = FileChannel.open(
                     outIndexFile,
                     StandardOpenOption.CREATE,
                     StandardOpenOption.READ,
                     StandardOpenOption.WRITE,
                     StandardOpenOption.TRUNCATE_EXISTING)) {
            outCh.position(pagesStartAbs);

            Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION);
            byte[] plain = new byte[PAGE_SIZE];
            byte[] zBuf = new byte[PAGE_SIZE + 64];
            ByteBuffer readBuf = ByteBuffer.wrap(plain);
            long curRel = pagesStartAbs - 8L;

            try {
                for (int p = 0; p < pageCount; p++) {
                    rawOffsets[p] = (int) curRel;
                    Arrays.fill(plain, (byte) 0);
                    readBuf.clear();
                    while (readBuf.hasRemaining()) {
                        int r = inCh.read(readBuf);
                        if (r < 0) {
                            break;
                        }
                    }
                    byte[] compressed = zlibCompress(deflater, plain, zBuf);
                    writeFully(outCh, ByteBuffer.wrap(compressed));
                    curRel += compressed.length;
                    requireU32(curRel + 8L, "compressedPageEnd");
                }
            } finally {
                deflater.end();
            }
            rawOffsets[pageCount] = (int) curRel;

            long directoryOffset = curRel + 8L;
            long totalBeforeMd5 = directoryOffset + 16L + nameBytes.length;
            requireU32(totalBeforeMd5 + 16L, "archiveTotalSize");

            ByteBuffer dir = ByteBuffer.allocate(16 + nameBytes.length).order(ByteOrder.LITTLE_ENDIAN);
            dir.putInt(1);
            dir.putInt((int) streamLen);
            dir.putInt(0);
            dir.putInt((int) (directoryOffset + 16L));
            dir.put(nameBytes);
            dir.flip();
            writeFully(outCh, dir);

            // Patch header + raw_page_offsets at offset 0
            ByteBuffer hdr = ByteBuffer.allocate(20 + (pageCount + 1) * 4).order(ByteOrder.LITTLE_ENDIAN);
            hdr.putInt(MAGIC);
            hdr.putInt((int) directoryOffset);
            hdr.putInt((int) streamLen);
            hdr.putInt(PAGE_SIZE);
            hdr.putInt(pageCount);
            for (int off : rawOffsets) {
                hdr.putInt(off);
            }
            hdr.flip();
            outCh.position(0L);
            writeFully(outCh, hdr);

            // Streaming MD5 footer over [0, totalBeforeMd5)
            byte[] md5 = computeChannelMd5(outCh, totalBeforeMd5);
            outCh.position(totalBeforeMd5);
            writeFully(outCh, ByteBuffer.wrap(md5));
        }
    }

    private static void writeNearbyVersionHeader(OutputStream out) throws IOException {
        byte[] verHdr = new byte[64];
        byte[] tag = "20250101001".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(tag, 0, verHdr, 0, Math.min(63, tag.length));
        out.write(verHdr);
    }

    private static void writePhoneHeader(OutputStream out, int rootLength) throws IOException {
        ByteBuffer hdr = ByteBuffer.allocate(72).order(ByteOrder.LITTLE_ENDIAN);
        hdr.put("2025010101".getBytes(StandardCharsets.US_ASCII));
        byte[] label = "Phone Number Version".getBytes(StandardCharsets.US_ASCII);
        hdr.put(label);
        hdr.position(60);
        hdr.putInt(1); // reserved_one
        hdr.putInt(72); // root_offset
        hdr.putInt(rootLength);
        out.write(hdr.array());
    }

    private static void writeNearbyRecord(ByteArrayOutputStream out, SpellerPosting p) {
        writeIntLe(out, p.poiKey());
        writeIntLe(out, p.lonMicro());
        writeIntLe(out, p.latMicro());
        writeIntLe(out, 0);
    }

    private static void writeIntLe(ByteArrayOutputStream out, int val) {
        out.write(val & 0xff);
        out.write((val >>> 8) & 0xff);
        out.write((val >>> 16) & 0xff);
        out.write((val >>> 24) & 0xff);
    }

    private static void putLeInt(byte[] dst, int off, int val) {
        dst[off] = (byte) (val & 0xff);
        dst[off + 1] = (byte) ((val >>> 8) & 0xff);
        dst[off + 2] = (byte) ((val >>> 16) & 0xff);
        dst[off + 3] = (byte) ((val >>> 24) & 0xff);
    }

    private static void putTag4(ByteBuffer dst, String s) {
        byte[] raw = s.getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < 4; i++) {
            dst.put(i < raw.length ? raw[i] : 0);
        }
    }

    private static byte[] zlibCompress(Deflater def, byte[] plain, byte[] zBuf) {
        def.reset();
        def.setInput(plain);
        def.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(plain.length);
        while (!def.finished()) {
            int n = def.deflate(zBuf);
            out.write(zBuf, 0, n);
        }
        return out.toByteArray();
    }

    private static byte[] md5Prefix(byte[] data, int len) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            md.update(data, 0, len);
            return md.digest();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] computeChannelMd5(FileChannel ch, long len) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            ByteBuffer buf = ByteBuffer.allocate(1024 * 1024);
            ch.position(0L);
            long remaining = len;
            while (remaining > 0L) {
                buf.clear();
                if (remaining < buf.capacity()) {
                    buf.limit((int) remaining);
                }
                int n = ch.read(buf);
                if (n < 0) {
                    throw new IOException("Unexpected EOF while hashing paged speller archive");
                }
                buf.flip();
                md.update(buf);
                remaining -= n;
            }
            return md.digest();
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void writeFully(FileChannel ch, ByteBuffer buf) throws IOException {
        while (buf.hasRemaining()) {
            ch.write(buf);
        }
    }

    private static Path createTempLogicalFile(Path outIndexFile) throws IOException {
        Path parent = outIndexFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
            return Files.createTempFile(parent, "speller-logical-", ".tmp");
        }
        return Files.createTempFile("speller-logical-", ".tmp");
    }

    private static void requireU32(long val, String label) {
        if (val < 0L || val > MAX_U32) {
            throw new IllegalStateException("Offset " + label + " exceeds 32-bit unsigned range: " + val);
        }
    }
}
