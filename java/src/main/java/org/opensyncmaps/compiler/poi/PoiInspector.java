package org.opensyncmaps.compiler.poi;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.kaitai.PoiCategoryTree;
import org.opensyncmaps.kaitai.PoiSpellerIndex;
import io.kaitai.struct.ByteBufferKaitaiStream;

/**
 * Inspector utility reading {@code Data/tmdb/poi_*_speller_*.index} and
 * {@code category_tree_wolverine_*.map} for state/category posting diagnostics.
 */
public final class PoiInspector {
    public record InspectResult(
            String country,
            String language,
            String state,
            int categoryId,
            String categoryLabel,
            long terminalStartOffset,
            int postingNodeCount) {

        public String toJson() {
            return "{\n"
                    + "  \"country\": \"" + esc(country) + "\",\n"
                    + "  \"language\": \"" + esc(language) + "\",\n"
                    + "  \"state\": \"" + esc(state) + "\",\n"
                    + "  \"category\": " + categoryId + ",\n"
                    + "  \"label\": \"" + esc(categoryLabel) + "\",\n"
                    + "  \"terminal_start\": " + terminalStartOffset + ",\n"
                    + "  \"posting_nodes\": " + postingNodeCount + "\n"
                    + "}";
        }

        private static String esc(String s) {
            return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
        }
    }

    private PoiInspector() {}

    public static InspectResult inspectInstateCategory(
            Path tmdbDir, String stateCode, int categoryId, String langTag) throws IOException {
        Path indexPath = findFirstMatching(tmdbDir, "poi_in_state_speller_", ".index");
        Path treePath = findFirstMatching(tmdbDir, "category_tree_wolverine_", ".map");

        String label = resolveCategoryLabel(treePath, categoryId, langTag);
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(indexPath)) {
            PoiSpellerIndex idx = new PoiSpellerIndex(ks);
            idx._read();
            ByteArrayOutputStream prefix = new ByteArrayOutputStream();
            int cap = Math.min(256, idx.pages().size());
            for (int i = 0; i < cap; i++) {
                prefix.writeBytes(idx.pages().get(i).decompressedBytes());
            }
            byte[] raw = prefix.toByteArray();
            if (idx.streamLength() < raw.length) {
                raw = Arrays.copyOf(raw, (int) idx.streamLength());
            }
            PoiSpellerIndex.InstateDirectoryHeader hdr =
                    new PoiSpellerIndex.InstateDirectoryHeader(new ByteBufferKaitaiStream(raw));
            hdr._read();
            String country = hdr.countries().isEmpty() ? "" : hdr.countries().get(0).tag();
            String language = (!hdr.languagesByCountry().isEmpty()
                    && !hdr.languagesByCountry().get(0).languages().isEmpty())
                    ? hdr.languagesByCountry().get(0).languages().get(0).tag()
                    : langTag;
            for (PoiSpellerIndex.InstateStateRow st : hdr.states()) {
                if (!st.stateCode().equalsIgnoreCase(stateCode)) {
                    continue;
                }
                for (PoiSpellerIndex.InstateCategoryEntry cat : st.categories().entries()) {
                    if ((cat.categoryId() & 0xffff) == categoryId) {
                        int nodes = cat.postingOffset() < raw.length ? cat.posting().nodes().size() : -1;
                        return new InspectResult(
                                country,
                                language,
                                st.stateCode(),
                                categoryId,
                                label,
                                cat.postingOffset(),
                                nodes);
                    }
                }
            }
            throw new IOException("No instate entry for state=" + stateCode + ", category=" + categoryId);
        }
    }

    private static String resolveCategoryLabel(Path treePath, int categoryId, String langTag) throws IOException {
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(treePath)) {
            PoiCategoryTree ct = new PoiCategoryTree(ks);
            ct._read();
            int rowIdx = -1;
            for (int i = 0; i < ct.categories().size(); i++) {
                if (ct.categories().get(i).categoryId() == categoryId) {
                    rowIdx = i;
                    break;
                }
            }
            if (rowIdx < 0) return "";
            for (PoiCategoryTree.LanguageDescriptor ld : ct.languages()) {
                String tag = ld.tagRaw().replace("\0", "");
                if (tag.equalsIgnoreCase(langTag) || ct.languages().size() == 1) {
                    PoiCategoryTree.LabelEntry lbl = ld.block().labels().get(rowIdx);
                    if (Boolean.TRUE.equals(lbl.hasLabel())) {
                        return lbl.text();
                    }
                }
            }
            if (!ct.languages().isEmpty()) {
                PoiCategoryTree.LabelEntry fallback = ct.languages().get(0).block().labels().get(rowIdx);
                if (Boolean.TRUE.equals(fallback.hasLabel())) {
                    return fallback.text();
                }
            }
            return "";
        }
    }

    private static Path findFirstMatching(Path dir, String prefix, String suffix) throws IOException {
        List<Path> found = new ArrayList<>();
        try (var s = Files.list(dir)) {
            s.filter(p -> {
                String n = p.getFileName().toString();
                return n.startsWith(prefix) && n.endsWith(suffix);
            }).forEach(found::add);
        }
        if (found.isEmpty()) {
            throw new IOException("Missing " + prefix + "*" + suffix + " under " + dir);
        }
        return found.get(0);
    }
}
