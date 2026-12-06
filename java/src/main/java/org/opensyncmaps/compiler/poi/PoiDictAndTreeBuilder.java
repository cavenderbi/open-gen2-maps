package org.opensyncmaps.compiler.poi;

import org.opensyncmaps.compiler.card.RegionProfile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Builders for {@code Data/tmdb/poi_nauc.dict},
 * {@code Data/tmdb/category_tree_wolverine_nauc.map}, and {@code data_version.xml}.
 */
public final class PoiDictAndTreeBuilder {
    public record BuiltDict(byte[] bytes, Map<Integer, Integer> symbolIdByCodePoint) {
        public List<Integer> encodeUpper(String text) {
            List<Integer> out = new ArrayList<>();
            String upper = text.toUpperCase(java.util.Locale.ROOT);
            int i = 0;
            while (i < upper.length()) {
                int cp = upper.codePointAt(i);
                i += Character.charCount(cp);
                Integer id = symbolIdByCodePoint.get(cp);
                if (id != null) {
                    out.add(id);
                }
            }
            return out;
        }
    }

    private PoiDictAndTreeBuilder() {}

    /**
     * Writes {@code Data/tmdb/data_version.xml} matching the 98-byte stock header.
     */
    public static byte[] buildDataVersionXml() {
        return ("<?xml version=\"1.0\" ?>\r\n<datainfo>\r\n"
                + "    <version value=\"1\" />\r\n"
                + "\t<time value=\"2025\" />\r\n"
                + "</datainfo>").getBytes(StandardCharsets.US_ASCII);
    }

    /**
     * Builds {@code poi_*.dict} with strictly ascending Unicode codepoints mapped 1..N.
     * Always includes ASCII space, digits {@code 0..9}, uppercase {@code A..Z}, punctuation,
     * plus every codepoint observed in {@code texts}.
     */
    public static BuiltDict buildPoiDict(List<String> texts) {
        TreeSet<Integer> codepoints = new TreeSet<>();
        for (int c = 0x20; c <= 0x5f; c++) {
            codepoints.add(c);
        }
        if (texts != null) {
            for (String s : texts) {
                if (s == null) continue;
                String upper = s.toUpperCase(java.util.Locale.ROOT);
                int i = 0;
                while (i < upper.length()) {
                    int cp = upper.codePointAt(i);
                    i += Character.charCount(cp);
                    if (cp >= 0x20) {
                        codepoints.add(cp);
                    }
                }
            }
        }
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        Map<Integer, Integer> idMap = new LinkedHashMap<>(codepoints.size() * 2);
        int symId = 1;
        for (int cp : codepoints) {
            idMap.put(cp, symId);
            String ch = new String(Character.toChars(cp));
            body.writeBytes(ch.getBytes(StandardCharsets.UTF_8));
            body.write(0);
            body.write(symId & 0xff);
            body.write((symId >>> 8) & 0xff);
            body.write((symId >>> 16) & 0xff);
            body.write((symId >>> 24) & 0xff);
            symId++;
        }
        byte[] bodyBytes = body.toByteArray();
        ByteBuffer full = ByteBuffer.allocate(4 + bodyBytes.length).order(ByteOrder.LITTLE_ENDIAN);
        full.putInt(bodyBytes.length);
        full.put(bodyBytes);
        return new BuiltDict(full.array(), idMap);
    }

    /**
     * Builds {@code category_tree_wolverine_nauc.map} compliant with {@code poi_category_tree.ksy}.
     */
    public static byte[] buildCategoryTree(List<PoiCategoryCatalog.CategoryDef> categories) {
        return buildCategoryTree(categories, RegionProfile.NAUC);
    }

    private record ParentGroup(int id, int radiusMiles, String label) {}

    private static final List<ParentGroup> OSM_PARENT_GROUPS = List.of(
            new ParentGroup(1001, 25, "All restaurants"),
            new ParentGroup(1002, 25, "Automotive"),
            new ParentGroup(1003, 25, "Filling station"),
            new ParentGroup(1005, 10, "Parking"),
            new ParentGroup(1006, 50, "Travel & transportation"),
            new ParentGroup(1007, 25, "Public transport"),
            new ParentGroup(1008, 25, "Shopping"),
            new ParentGroup(1009, 25, "Home & garden"),
            new ParentGroup(1010, 25, "Financial"),
            new ParentGroup(1011, 25, "Entertainment & arts"),
            new ParentGroup(1012, 25, "Emergency"),
            new ParentGroup(1013, 25, "Recreation & sports"),
            new ParentGroup(1015, 25, "Community"),
            new ParentGroup(1017, 25, "Government"),
            new ParentGroup(1018, 25, "Health & medicine"),
            new ParentGroup(1019, 25, "Domestic services"),
            new ParentGroup(1020, 25, "Historic & Landmarks"),
            new ParentGroup(1021, 15, "Natural & Barriers")
    );

    /** Returns the SYNC 2 parent group ID (1001..1021) for a leaf category ID (1..247). */
    public static int parentGroupForCategoryId(int id) {
        return switch (id) {
            // 1001: All restaurants / Food & drink
            case 1, 5, 6, 7, 11, 14, 17, 34, 36, 37, 42, 48, 53, 64, 76, 79, 92, 95, 159 -> 1001;
            // 1002: Automotive
            case 10, 55, 57, 59, 69, 73, 75, 80, 85, 86, 140 -> 1002;
            // 1003: Filling station
            case 60, 195 -> 1003;
            // 1005: Parking
            case 9, 39, 43, 44, 45, 46, 71 -> 1005;
            // 1006: Travel & transportation
            case 12, 19, 33, 77, 78, 81, 84, 88, 89, 90, 122, 144, 145, 146, 151, 154, 157, 160, 161, 162, 163, 164, 167, 172, 197 -> 1006;
            // 1007: Public transport
            case 16, 56, 58, 82 -> 1007;
            // 1008: Shopping
            case 21, 23, 29, 40, 47, 49, 50, 51, 68, 83, 87, 91, 93, 96, 97, 98, 100, 103, 105, 107, 108, 111, 113, 120, 132, 133, 135, 136, 137, 138, 141, 142, 149, 150, 171, 196 -> 1008;
            // 1009: Home & garden
            case 28, 101, 102, 104, 106, 109, 110, 112 -> 1009;
            // 1010: Financial
            case 13, 116, 117 -> 1010;
            // 1011: Entertainment & arts
            case 3, 118, 119, 121, 123, 124, 125 -> 1011;
            // 1012: Emergency
            case 25, 30, 127, 128 -> 1012;
            // 1013: Recreation & sports
            case 35, 74, 126, 129, 130, 131, 134, 166, 168, 169, 170, 174, 175, 176, 177, 178, 179 -> 1013;
            // 1015: Community
            case 8, 15, 18, 20, 24, 26, 27, 31, 32, 54, 61, 62, 63, 67, 72, 143, 147, 148 -> 1015;
            // 1017: Government
            case 4, 52, 152, 153, 155, 173, 230 -> 1017;
            // 1018: Health & medicine
            case 22, 38, 66, 70, 99, 115, 156, 158 -> 1018;
            // 1019: Domestic services
            case 2, 41, 65, 94, 114, 139, 165 -> 1019;
            // 1020: Historic & Landmarks
            case 180, 181, 182, 183, 184, 185, 186, 187, 188, 189, 190, 191, 192, 193, 194,
                    198, 199, 200, 201, 202, 203, 204, 205, 206, 207, 208, 209, 210, 211, 212,
                    213, 214, 215, 216, 217, 218, 219, 220, 221, 222, 223, 224, 231, 232 -> 1020;
            // 1021: Natural & Barriers
            default -> 1021;
        };
    }

    /**
     * Builds {@code category_tree_wolverine_*.map} compliant with {@code poi_category_tree.ksy}.
     */
    public static byte[] buildCategoryTree(List<PoiCategoryCatalog.CategoryDef> categories, RegionProfile regionProfile) {
        List<PoiCategoryCatalog.CategoryDef> leaves = new ArrayList<>(categories);
        leaves.sort(Comparator.comparingInt(PoiCategoryCatalog.CategoryDef::id));

        boolean useOsmGroups = leaves.size() >= 200;
        List<PoiCategoryCatalog.CategoryDef> allCats = new ArrayList<>(leaves);
        List<int[]> groupChildren = new ArrayList<>();
        if (useOsmGroups) {
            for (ParentGroup pg : OSM_PARENT_GROUPS) {
                List<Integer> ch = new ArrayList<>();
                for (int idx = 0; idx < leaves.size(); idx++) {
                    int lid = leaves.get(idx).id();
                    if (parentGroupForCategoryId(lid) == pg.id()) {
                        ch.add(idx);
                    }
                }
                if (!ch.isEmpty()) {
                    allCats.add(new PoiCategoryCatalog.CategoryDef(pg.id(), pg.radiusMiles(), pg.label(), pg.label(), pg.label()));
                    groupChildren.add(ch.stream().mapToInt(Integer::intValue).toArray());
                }
            }
        }

        int numCats = allCats.size() + 1;
        String[] langTags = regionProfile == RegionProfile.ANZ
                ? new String[]{"ANZ-", "UK-E"}
                : new String[]{"ENG\0", "FRE\0", "SPA\0"};
        int numLangs = langTags.length;
        int catsTableOff = 16 + numLangs * 12;
        int childPoolAbsOff = catsTableOff + numCats * 12;

        int childShorts = 0;
        if (useOsmGroups) {
            for (int[] ch : groupChildren) childShorts += ch.length;
            childShorts += groupChildren.size(); // root points to the parent groups
        } else {
            childShorts = leaves.size();
        }
        int childBytes = childShorts * 2;
        int firstLangOff = ((childPoolAbsOff + childBytes) + 7) & ~7;

        List<byte[]> langBlocks = new ArrayList<>(numLangs);
        int maxLangLen = 0;
        for (int li = 0; li < numLangs; li++) {
            ByteArrayOutputStream strs = new ByteArrayOutputStream();
            ByteBuffer offs = ByteBuffer.allocate(numCats * 2).order(ByteOrder.LITTLE_ENDIAN);
            int strBase = numCats * 2;
            for (PoiCategoryCatalog.CategoryDef cat : allCats) {
                offs.putShort((short) (strBase + strs.size()));
                String lbl = switch (li) {
                    case 0 -> cat.engLabel();
                    case 1 -> cat.freLabel();
                    default -> cat.spaLabel();
                };
                strs.writeBytes(lbl.getBytes(StandardCharsets.UTF_8));
                strs.write(0);
            }
            offs.putShort((short) (strBase + strs.size()));
            strs.writeBytes("All".getBytes(StandardCharsets.UTF_8));
            strs.write(0);

            ByteArrayOutputStream blk = new ByteArrayOutputStream();
            blk.writeBytes(offs.array());
            blk.writeBytes(strs.toByteArray());
            byte[] bBytes = blk.toByteArray();
            langBlocks.add(bBytes);
            if (bBytes.length > maxLangLen) {
                maxLangLen = bBytes.length;
            }
        }

        int totalSize = firstLangOff;
        for (byte[] blk : langBlocks) {
            totalSize += blk.length;
        }
        ByteBuffer out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(numCats);
        out.putInt(numLangs);
        out.putInt(firstLangOff);
        out.putInt(maxLangLen);

        int curLangOff = firstLangOff;
        for (int li = 0; li < numLangs; li++) {
            out.put(langTags[li].getBytes(StandardCharsets.US_ASCII));
            out.putInt(langBlocks.get(li).length);
            out.putInt(curLangOff);
            curLangOff += langBlocks.get(li).length;
        }

        int leafEndRel16 = childPoolAbsOff - 16;
        for (int i = 0; i < leaves.size(); i++) {
            PoiCategoryCatalog.CategoryDef cat = leaves.get(i);
            out.putInt(cat.id());
            out.putInt(cat.radiusMiles());
            out.putShort((short) 0);
            out.putShort((short) leafEndRel16);
        }

        int curChildRel16 = leafEndRel16;
        if (useOsmGroups) {
            for (int g = 0; g < groupChildren.size(); g++) {
                PoiCategoryCatalog.CategoryDef pg = allCats.get(leaves.size() + g);
                int[] ch = groupChildren.get(g);
                out.putInt(pg.id());
                out.putInt(pg.radiusMiles());
                out.putShort((short) ch.length);
                out.putShort((short) curChildRel16);
                curChildRel16 += ch.length * 2;
            }
            out.putInt(PoiCategoryCatalog.ROOT_CATEGORY_ID);
            out.putInt(0);
            out.putShort((short) groupChildren.size());
            out.putShort((short) curChildRel16);
            for (int[] ch : groupChildren) {
                for (int idx : ch) out.putShort((short) idx);
            }
            for (int g = 0; g < groupChildren.size(); g++) {
                out.putShort((short) (leaves.size() + g));
            }
        } else {
            out.putInt(PoiCategoryCatalog.ROOT_CATEGORY_ID);
            out.putInt(0);
            out.putShort((short) leaves.size());
            out.putShort((short) curChildRel16);
            for (int i = 0; i < leaves.size(); i++) {
                out.putShort((short) i);
            }
        }

        out.position(firstLangOff);
        for (byte[] blk : langBlocks) {
            out.put(blk);
        }
        return out.array();
    }

    public static void writeMinimalTmdbConfigStubs(Path tmdbDir) throws IOException {
        writeMinimalTmdbConfigStubs(tmdbDir, RegionProfile.NAUC);
    }

    /**
     * Writes required {@code Data/tmdb/} descriptor & fuzzy config files
     * ({@code data_version.xml}, {@code version.txt}, {@code poi_data_config.xml},
     * and {@code fuzzyconfig_wolverine_*.xml}) needed by {@code NavMapPluginMyGlobal.dll}.
     */
    public static void writeMinimalTmdbConfigStubs(Path tmdbDir, RegionProfile regionProfile) throws IOException {
        Files.createDirectories(tmdbDir);
        Files.write(tmdbDir.resolve("data_version.xml"), buildDataVersionXml());
        Files.write(tmdbDir.resolve("version.txt"), new byte[0]);
        Files.writeString(
                tmdbDir.resolve("poi_data_config.xml"),
                buildPoiDataConfigXml(regionProfile),
                StandardCharsets.UTF_8);
        Files.writeString(
                tmdbDir.resolve("fuzzyconfig_wolverine_" + regionProfile.tmdbSuffix + ".xml"),
                buildFuzzyConfigXml(regionProfile),
                StandardCharsets.UTF_8);
    }

    public static String buildPoiDataConfigXml(RegionProfile profile) {
        String fuzzyFile = "fuzzyconfig_wolverine_" + profile.tmdbSuffix + ".xml";
        String regionLower = profile.tmdbSuffix;
        return """
                <?xml version="1.0" encoding="utf-8"?><DataDescription>
                    <Module value="POI"/>
                    <Project value="wolverine"/>
                    <Region value="%s"/>
                    <Version value="1.0.0"/>
                    <CreationTime value="2025-01-01"/>
                    <DataSet>
                        <Data description="" name="tmdb"><param name="path" value="%s"/></Data>
                        <Data description="" name="category tree"><param name="path" value="%s"/></Data>
                        <Data description="" name="dictionary"><param name="path" value="%s"/></Data>
                        <Data description="" name="fuzzy config"><param name="path" value="%s"/></Data>
                        <Data description="" name="txd data version"><param name="path" value="version.txt"/></Data>
                    </DataSet>
                    <FeatureSet>
                        <Feature description="" name="near by smart speller"><param name="spatial index file" value="./"/><param name="index file" value="%s"/></Feature>
                        <Feature description="" name="in state smart speller"><param name="index file" value="%s"/></Feature>
                        <Feature description="" name="phone number smart speller"><param name="index file" value="%s"/></Feature>
                        <Feature description="" name="dynamic poi"><param name="fuel station id" value="60"/><param name="ski id" value="140"/><param name="charge station id" value="195"/><param name="movie theater id" value="121"/></Feature>
                        <Feature description="" name="ford dealership brand id"><param name="id" value="294"/></Feature>
                        <Feature description="" name="packed file"><param name="file list" value="%s,%s,%s"/></Feature>
                    </FeatureSet>
                </DataDescription>
                """.formatted(
                regionLower,
                profile.masterTmdbFileName(),
                profile.categoryTreeFileName(),
                profile.poiDictFileName(),
                fuzzyFile,
                profile.nearbySpellerFileName(),
                profile.instateSpellerFileName(),
                profile.phoneSpellerFileName(),
                profile.nearbySpellerFileName(),
                profile.instateSpellerFileName(),
                profile.phoneSpellerFileName());
    }

    public static String buildFuzzyConfigXml(RegionProfile profile) {
        String regionType = switch (profile) {
            case EU -> "EU";
            case ANZ -> "ANZ";
            case NAUC -> "NA";
        };
        return ("""
                <?xml version="1.0" encoding="utf-8"?>
                <Delimiters value=" !&quot;#$%&amp;()*+,-./:;&lt;=&gt;?@[\\]^_{}~"/>
                <Region Type="__REGION__">
                    <FuzzyMatches>
                        <FuzzyMatch value="NORTH" value1="N"/>
                        <FuzzyMatch value="SOUTH" value1="S"/>
                        <FuzzyMatch value="EAST" value1="E"/>
                        <FuzzyMatch value="WEST" value1="W"/>
                    </FuzzyMatches>
                    <SpecialFuzzy>
                        <SpecialFuzzyMatch SpecialMatch=" - " value="-" value1=" "/>
                        <SpecialFuzzyMatch SpecialMatch=" &amp; " value="&amp;" value1=" AND " value2=" "/>
                    </SpecialFuzzy>
                    <LocaleCharacters>
                        <LocaleCharMap localechar="-" value=" "/>
                        <LocaleCharMap localechar="." value=" "/>
                        <LocaleCharMap localechar="/" value=" "/>
                        <LocaleCharMap localechar="&amp;" value=" "/>
                        <LocaleCharMap localechar="Á" value="A"/>
                        <LocaleCharMap localechar="À" value="A"/>
                        <LocaleCharMap localechar="Ä" value="A"/>
                        <LocaleCharMap localechar="Ç" value="C"/>
                        <LocaleCharMap localechar="É" value="E"/>
                        <LocaleCharMap localechar="È" value="E"/>
                        <LocaleCharMap localechar="Í" value="I"/>
                        <LocaleCharMap localechar="Ñ" value="N"/>
                        <LocaleCharMap localechar="Ó" value="O"/>
                        <LocaleCharMap localechar="Ö" value="O"/>
                        <LocaleCharMap localechar="Ú" value="U"/>
                        <LocaleCharMap localechar="Ü" value="U"/>
                    </LocaleCharacters>
                </Region>
                """).replace("__REGION__", regionType);
    }
}
