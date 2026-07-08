package org.opensyncmaps.compiler.ac;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Multi-page radix-compressed breadth-first AC search trie builder matching
 * {@code ac_bin.ksy:trie_page} / {@code trie_node} and native {@code 0x10587adc}.
 *
 * <p>Supports literal UTF-8 edges, Global Group-6 dictionary reference edges
 * ({@code byte0 & 0x20}), word-boundary flags ({@code byte1 & 1}), result codes
 * ({@code byte0 & 0x0c}), and automatic splitting into root-relative Type-2 indirect
 * sub-pages when a tree exceeds {@code maxPageBytes}.
 */
public final class AcTrieBuilder {
    public static final int DEFAULT_MAX_PAGE_BYTES = 32_768;

    public record TrieEntry(String searchName, List<GlobalDictionaryBuilder.Token> tokens, int resultId) {}

    private AcTrieBuilder() {}

    public static List<TrieEntry> fromPlainNames(Map<String, Integer> nameToId, GlobalDictionaryBuilder dict) {
        List<TrieEntry> out = new ArrayList<>(nameToId.size());
        for (Map.Entry<String, Integer> e : nameToId.entrySet()) {
            List<GlobalDictionaryBuilder.Token> tokens = dict != null
                    ? dict.tokenize(e.getKey())
                    : List.of(GlobalDictionaryBuilder.Token.literal(e.getKey().toUpperCase()));
            out.add(new TrieEntry(e.getKey(), tokens, e.getValue()));
        }
        return out;
    }

    /**
     * Compiles {@code entries} into 1 or more breadth-first trie pages where page 0
     * is the root and indirect branch nodes store displacements relative to page 0.
     */
    public static List<byte[]> compilePages(List<TrieEntry> entries, int resultKindCode, int maxPageBytes) {
        if (entries.isEmpty()) {
            return List.of(serializeSingleRootNodeOnly());
        }
        if (maxPageBytes < 512 || maxPageBytes > 65_535) {
            throw new IllegalArgumentException("maxPageBytes must fit in [512, 65535]: " + maxPageBytes);
        }
        TreeNode root = buildRadixTree(entries);
        compressPaths(root);
        computeTerminalCounts(root);

        List<byte[]> pages = new ArrayList<>();
        // Reserve slot 0 for the root page, then pack BFS pages; subtrees exceeding budget become page-N indirect links.
        packSubtreePage(root, resultKindCode, maxPageBytes, pages);
        return pages;
    }

    private sealed interface Seg permits LitSeg, RefSeg {
        boolean startsAtWordBoundary();
        int byteCost();
    }

    private record LitSeg(byte[] ch, boolean wordBoundary) implements Seg {
        @Override public boolean startsAtWordBoundary() { return wordBoundary; }
        @Override public int byteCost() { return ch.length; }
        @Override public boolean equals(Object o) {
            return o instanceof LitSeg l && wordBoundary == l.wordBoundary && Arrays.equals(ch, l.ch);
        }
        @Override public int hashCode() { return 31 * Arrays.hashCode(ch) + (wordBoundary ? 1 : 0); }
    }

    private record RefSeg(int group6Id) implements Seg {
        @Override public boolean startsAtWordBoundary() { return true; }
        @Override public int byteCost() { return group6Id <= 0xff ? 1 : 2; }
    }

    private static final class TreeNode {
        Seg label; // null for root or leaf suffix
        final Map<Seg, TreeNode> children = new LinkedHashMap<>();
        final List<Integer> terminalIds = new ArrayList<>();
        int descendantTerminals;

        TreeNode(Seg label) {
            this.label = label;
        }
    }

    private static TreeNode buildRadixTree(List<TrieEntry> entries) {
        List<TrieEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing(TrieEntry::searchName).thenComparingInt(TrieEntry::resultId));

        TreeNode root = new TreeNode(null);
        for (TrieEntry entry : sorted) {
            List<Seg> units = toAtomicUnits(entry.tokens(), entry.searchName());
            TreeNode cur = root;
            for (Seg u : units) {
                cur = cur.children.computeIfAbsent(u, TreeNode::new);
            }
            if (!cur.terminalIds.contains(entry.resultId())) {
                cur.terminalIds.add(entry.resultId());
            }
        }
        return root;
    }

    private static List<Seg> toAtomicUnits(List<GlobalDictionaryBuilder.Token> tokens, String fallback) {
        List<Seg> out = new ArrayList<>();
        List<GlobalDictionaryBuilder.Token> effective = (tokens == null || tokens.isEmpty())
                ? List.of(GlobalDictionaryBuilder.Token.literal(fallback.toUpperCase()))
                : tokens;
        for (GlobalDictionaryBuilder.Token t : effective) {
            if (t.isRef()) {
                out.add(new RefSeg(t.group6Id()));
            } else {
                byte[] utf8 = t.text().getBytes(StandardCharsets.UTF_8);
                boolean nextBoundary = true;
                for (byte b : utf8) {
                    boolean wb = nextBoundary && b != ' ';
                    out.add(new LitSeg(new byte[]{b}, wb));
                    nextBoundary = (b == ' ');
                }
            }
        }
        return out;
    }

    /** Coalesces single-child linear literal chains (without terminals) up to 127 UTF-8 bytes. */
    private static void compressPaths(TreeNode node) {
        for (TreeNode child : node.children.values()) {
            while (child.label instanceof LitSeg curLit
                    && child.terminalIds.isEmpty()
                    && child.children.size() == 1) {
                TreeNode onlyGrand = child.children.values().iterator().next();
                if (!(onlyGrand.label instanceof LitSeg nextLit)) {
                    break;
                }
                if (curLit.ch().length + nextLit.ch().length > 127) {
                    break;
                }
                byte[] merged = new byte[curLit.ch().length + nextLit.ch().length];
                System.arraycopy(curLit.ch(), 0, merged, 0, curLit.ch().length);
                System.arraycopy(nextLit.ch(), 0, merged, curLit.ch().length, nextLit.ch().length);
                onlyGrand.label = new LitSeg(merged, curLit.wordBoundary());
                child.label = onlyGrand.label;
                child.children.clear();
                child.children.putAll(onlyGrand.children);
                child.terminalIds.addAll(onlyGrand.terminalIds);
            }
            compressPaths(child);
        }
    }

    private static int computeTerminalCounts(TreeNode node) {
        int count = node.terminalIds.size();
        for (TreeNode ch : node.children.values()) {
            count += computeTerminalCounts(ch);
        }
        node.descendantTerminals = count;
        return count;
    }

    private record QueuedItem(Seg label, TreeNode subtree, Integer terminalResultId) {}

    /** Serializes one page rooted at {@code pageRoot}, spilling heavy child branches to new pages via Type-2 indirect nodes. */
    private static int packSubtreePage(TreeNode pageRoot, int resultKindCode, int maxPageBytes, List<byte[]> pages) {
        int pageIdx = pages.size();
        pages.add(new byte[0]); // placeholder for BFS page

        ByteArrayOutputStream pageBuf = new ByteArrayOutputStream();
        List<QueuedItem> initialChildren = childrenList(pageRoot);

        int currentBytes = 2 + widthFor(initialChildren.size());
        List<QueuedItem> frontier = new ArrayList<>();

        writeTrieNode(pageBuf, 0, 0, false, false, false, initialChildren.size(), null);
        frontier.addAll(initialChildren);

        // Emit layer by layer (strict BFS matching AcBin / 0x10587adc)
        while (!frontier.isEmpty()) {
            List<QueuedItem> nextLayer = new ArrayList<>();
            // Reserve bytes for every item in current frontier BEFORE deciding which items expand cleanly into nextLayer
            int layerHeaderBytes = 0;
            for (QueuedItem item : frontier) {
                layerHeaderBytes += estimateMaxNodeSize(item);
            }
            if (currentBytes + layerHeaderBytes > maxPageBytes) {
                throw new IllegalStateException("Trie single branching factor exceeds maxPageBytes=" + maxPageBytes);
            }

            // Decide for each branch node in current frontier whether its own immediate children would overflow page budget
            int budgetForNextLayer = maxPageBytes - (currentBytes + layerHeaderBytes);
            int allocatedNextBytes = 0;

            for (QueuedItem item : frontier) {
                if (item.terminalResultId() != null) {
                    writeTrieNode(pageBuf, 1, resultKindCode, false, false, item.label() != null && item.label().startsAtWordBoundary(), item.terminalResultId(), item.label());
                    currentBytes += nodeSize(1, item.terminalResultId(), item.label());
                } else {
                    TreeNode st = item.subtree();
                    List<QueuedItem> stKids = childrenList(st);
                    int kidsHeaderCost = 0;
                    for (QueuedItem k : stKids) {
                        kidsHeaderCost += estimateMaxNodeSize(k);
                    }
                    boolean hasGrandkids = stKids.stream().anyMatch(k -> k.terminalResultId() == null);
                    // Spill subtree to an indirect page if its children wouldn't fit comfortably or subtree is very deep/large
                    boolean mustIndirect = (allocatedNextBytes + kidsHeaderCost > budgetForNextLayer)
                            || (st.descendantTerminals > 250 && pageIdx == 0 && hasGrandkids && allocatedNextBytes + kidsHeaderCost > maxPageBytes / 3);
                    if (mustIndirect) {
                        int targetPageIdx = packSubtreePage(st, resultKindCode, maxPageBytes, pages);
                        boolean highAlt = st.descendantTerminals > 200;
                        writeTrieNode(pageBuf, 2, 0, highAlt, item.label() instanceof RefSeg,
                                item.label() != null && item.label().startsAtWordBoundary(), targetPageIdx, item.label());
                        currentBytes += nodeSize(2, targetPageIdx, item.label());
                    } else {
                        boolean highAlt = st.descendantTerminals > 200;
                        writeTrieNode(pageBuf, 0, 0, highAlt, item.label() instanceof RefSeg,
                                item.label() != null && item.label().startsAtWordBoundary(), stKids.size(), item.label());
                        currentBytes += nodeSize(0, stKids.size(), item.label());
                        allocatedNextBytes += kidsHeaderCost;
                        nextLayer.addAll(stKids);
                    }
                }
            }
            frontier = nextLayer;
        }

        pages.set(pageIdx, pageBuf.toByteArray());
        return pageIdx;
    }

    private static List<QueuedItem> childrenList(TreeNode node) {
        List<QueuedItem> out = new ArrayList<>(node.children.size() + node.terminalIds.size());
        for (int tid : node.terminalIds) {
            out.add(new QueuedItem(null, null, tid));
        }
        for (TreeNode ch : node.children.values()) {
            if (ch.terminalIds.size() == 1 && ch.children.isEmpty()) {
                out.add(new QueuedItem(ch.label, null, ch.terminalIds.get(0)));
            } else {
                out.add(new QueuedItem(ch.label, ch, null));
            }
        }
        return out;
    }

    private static int widthFor(int value) {
        long uv = Integer.toUnsignedLong(value);
        if (uv <= 0xffL) return 1;
        if (uv <= 0xffffL) return 2;
        if (uv <= 0xff_ffffL) return 3;
        return 4;
    }

    private static int estimateMaxNodeSize(QueuedItem item) {
        int payloadLen = item.label() == null ? 0 : item.label().byteCost();
        return 2 + 4 + payloadLen;
    }

    private static int nodeSize(int nodeType, int value, Seg label) {
        int payloadLen = label == null ? 0 : label.byteCost();
        return 2 + widthFor(value) + payloadLen;
    }

    private static void writeTrieNode(
            ByteArrayOutputStream out,
            int nodeType,
            int resultKind,
            boolean altBit4,
            boolean isRefBit5,
            boolean wordBoundary,
            int value,
            Seg label
    ) {
        boolean isRef = label instanceof RefSeg || isRefBit5;
        int w = widthFor(value);
        int payloadLen = label == null ? 0 : label.byteCost();
        if (payloadLen > 127) {
            throw new IllegalArgumentException("Trie node label exceeds 127 bytes: " + payloadLen);
        }
        int byte0 = ((w - 1) << 6)
                | (isRef ? 0x20 : 0)
                | (altBit4 ? 0x10 : 0)
                | ((resultKind & 0x3) << 2)
                | (nodeType & 0x3);
        int byte1 = ((payloadLen & 0x7f) << 1) | (wordBoundary ? 1 : 0);
        out.write(byte0);
        out.write(byte1);
        for (int i = 0; i < w; i++) {
            out.write((value >>> (8 * i)) & 0xff);
        }
        if (label instanceof LitSeg l) {
            out.writeBytes(l.ch());
        } else if (label instanceof RefSeg r) {
            out.write(r.group6Id() & 0xff);
            if (r.group6Id() > 0xff) {
                out.write((r.group6Id() >>> 8) & 0xff);
            }
        }
    }

    private static byte[] serializeSingleRootNodeOnly() {
        return new byte[]{0x00, 0x00, 0x00};
    }
}
