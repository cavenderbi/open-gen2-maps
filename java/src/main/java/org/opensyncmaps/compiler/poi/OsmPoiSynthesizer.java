package org.opensyncmaps.compiler.poi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.RandomAccess;
import java.util.TreeMap;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.card.SyncCardPackager;
import org.opensyncmaps.compiler.osm.OsmInputReader;

/**
 * End-to-end OSM POI synthesizer compiling {@link OsmInputReader.OsmPoiNode}s into a
 * self-consistent {@code Data/tmdb/} directory (dict, category tree, master PF TMDB,
 * locale PI TMDBs, and all three 8192-byte zlib-paged speller index archives).
 */
public final class OsmPoiSynthesizer {
    private static final int AUTO_STREAMING_THRESHOLD = 50_000;

    @FunctionalInterface
    public interface CityLookup {
        String lookup(int latE5, int lonE5);
    }

    public record SynthesisSummary(int poiCount, int categoryCount, int dictEntries) {}

    public record SynthesisOptions(boolean streaming) {
        public static final SynthesisOptions DEFAULT = new SynthesisOptions(false);
        public static final SynthesisOptions STREAMING = new SynthesisOptions(true);
    }

    private OsmPoiSynthesizer() {}

    public static SynthesisSummary synthesize(
            Path tmdbDir,
            List<OsmInputReader.OsmPoiNode> osmPois,
            String countryCode,
            String stateCode,
            int minLatE5,
            int minLonE5,
            int maxLatE5,
            int maxLonE5) throws IOException {
        return synthesize(
                tmdbDir, RegionProfile.NAUC, osmPois, countryCode, stateCode,
                null, null, minLatE5, minLonE5, maxLatE5, maxLonE5, SynthesisOptions.DEFAULT);
    }

    public static SynthesisSummary synthesize(
            Path tmdbDir,
            RegionProfile regionProfile,
            List<OsmInputReader.OsmPoiNode> osmPois,
            String countryCode,
            String stateCode,
            int minLatE5,
            int minLonE5,
            int maxLatE5,
            int maxLonE5) throws IOException {
        return synthesize(
                tmdbDir, regionProfile, osmPois, countryCode, stateCode,
                null, null, minLatE5, minLonE5, maxLatE5, maxLonE5, SynthesisOptions.DEFAULT);
    }

    public static SynthesisSummary synthesize(
            Path tmdbDir,
            RegionProfile regionProfile,
            List<OsmInputReader.OsmPoiNode> osmPois,
            String countryCode,
            String stateCode,
            int minLatE5,
            int minLonE5,
            int maxLatE5,
            int maxLonE5,
            SynthesisOptions options) throws IOException {
        return synthesize(
                tmdbDir, regionProfile, osmPois, countryCode, stateCode,
                null, null, minLatE5, minLonE5, maxLatE5, maxLonE5, options);
    }

    public static SynthesisSummary synthesize(
            Path tmdbDir,
            RegionProfile regionProfile,
            List<OsmInputReader.OsmPoiNode> osmPois,
            String countryCode,
            String stateCode,
            String defaultCity,
            CityLookup cityLookup,
            int minLatE5,
            int minLonE5,
            int maxLatE5,
            int maxLonE5,
            SynthesisOptions options) throws IOException {
        if (osmPois == null || osmPois.isEmpty()) {
            MinimalTmdbStubWriter.writeEmptyBootValidTmdbDir(
                    tmdbDir, regionProfile, countryCode, stateCode, minLatE5, minLonE5, maxLatE5, maxLonE5);
            return new SynthesisSummary(0, PoiCategoryCatalog.STANDARD_CATEGORIES.size(), 64);
        }

        Files.createDirectories(tmdbDir);
        PoiDictAndTreeBuilder.writeMinimalTmdbConfigStubs(tmdbDir, regionProfile);

        String fallbackCountry = (countryCode == null || countryCode.isBlank())
                ? regionProfile.defaultCountryIso
                : countryCode.trim();
        String fallbackState = (stateCode == null || stateCode.isBlank()) ? "NA" : stateCode.trim();
        String fallbackCity = (defaultCity == null || defaultCity.isBlank()) ? "" : defaultCity.trim();

        int poiCount = osmPois.size();
        Map<String, String> stringPool = new HashMap<>(64);
        List<TmdbContainerAndMasterBuilder.PoiInput> masterInputs = new ArrayList<>(poiCount);

        for (int i = 0; i < poiCount; i++) {
            OsmInputReader.OsmPoiNode p = osmPois.get(i);
            Map<String, String> tags = p.tags() == null ? Map.of() : p.tags();
            String cleanName = p.name() != null && !p.name().isBlank() ? p.name().trim() : "POI " + (i + 1);
            int catId = PoiCategoryCatalog.classifyOsmPoi(tags);
            String phone = firstNonEmpty(tags, "phone", "contact:phone");
            if (phone.isEmpty()) {
                phone = null;
            }

            String poiCountry = firstNonEmpty(tags, "addr:country", "is_in:country_code");
            String poiState = firstNonEmpty(tags, "addr:state", "is_in:state_code", "is_in:state");
            String rawScope = TmdbContainerAndMasterBuilder.normalizeScope(
                    fallbackCountry, fallbackState, poiCountry, poiState);
            String scope = stringPool.computeIfAbsent(rawScope, k -> k);

            String poiCity = firstNonEmpty(tags, "addr:city", "is_in:city");
            if (poiCity.isEmpty() && cityLookup != null) {
                poiCity = cityLookup.lookup(p.latE5(), p.lonE5());
            }
            if (poiCity == null || poiCity.isEmpty()) {
                poiCity = fallbackCity;
            }
            String pooledCity = (poiCity == null || poiCity.isEmpty())
                    ? null
                    : stringPool.computeIfAbsent(poiCity, k -> k);

            String houseNum = firstNonEmpty(tags, "addr:housenumber", "housenumber");
            String street = firstNonEmpty(tags, "addr:street", "street");
            String fullAddr = firstNonEmpty(tags, "addr:full", "");
            String addrText = !fullAddr.isEmpty()
                    ? fullAddr
                    : (!houseNum.isEmpty() && !street.isEmpty() ? houseNum + " " + street : street);
            String entryRoad = street.isEmpty() ? null : stringPool.computeIfAbsent(street, k -> k);

            masterInputs.add(new TmdbContainerAndMasterBuilder.PoiInput(
                    i,
                    p.latE5() * 10,
                    p.lonE5() * 10,
                    catId,
                    cleanName,
                    phone,
                    scope,
                    addrText.isEmpty() ? null : addrText,
                    entryRoad,
                    pooledCity));
        }
        stringPool.clear();

        List<String> dictView = new AbstractList<>() {
            @Override
            public String get(int index) {
                return masterInputs.get(index).name();
            }

            @Override
            public int size() {
                return masterInputs.size();
            }
        };
        PoiDictAndTreeBuilder.BuiltDict dict = PoiDictAndTreeBuilder.buildPoiDict(dictView);
        Files.write(tmdbDir.resolve(regionProfile.poiDictFileName()), dict.bytes());
        Map<Integer, Integer> symMap = dict.symbolIdByCodePoint();
        int dictEntryCount = symMap.size();
        dict = null;

        byte[] treeBytes = PoiDictAndTreeBuilder.buildCategoryTree(PoiCategoryCatalog.STANDARD_CATEGORIES, regionProfile);
        Files.write(tmdbDir.resolve(regionProfile.categoryTreeFileName()), treeBytes);

        int sM = minLatE5 * 10;
        int wM = minLonE5 * 10;
        int nM = maxLatE5 * 10;
        int eM = maxLonE5 * 10;

        boolean useStreaming = (options != null && options.streaming())
                || poiCount > AUTO_STREAMING_THRESHOLD;

        Path masterPath = tmdbDir.resolve(regionProfile.masterTmdbFileName());
        int[] assignedKeys = new int[poiCount];
        {
            Map<Integer, Integer> poiKeyByInputIndex;
            if (useStreaming) {
                poiKeyByInputIndex = TmdbContainerAndMasterBuilder.buildMasterPfTmdbToFile(
                        masterPath, regionProfile, fallbackCountry, fallbackState, sM, wM, nM, eM, masterInputs);
            } else {
                TmdbContainerAndMasterBuilder.BuiltMasterResult master =
                        TmdbContainerAndMasterBuilder.buildMasterPfTmdb(
                                regionProfile, fallbackCountry, fallbackState, sM, wM, nM, eM, masterInputs);
                Files.write(masterPath, master.tmdbBytes());
                poiKeyByInputIndex = master.poiKeyByInputIndex();
            }
            for (int i = 0; i < poiCount; i++) {
                assignedKeys[i] = poiKeyByInputIndex.get(i);
            }
        }

        String instateEntry = regionProfile.instateSpellerFileName();
        String nearbyEntry = regionProfile.nearbySpellerFileName();
        String phoneEntry = regionProfile.phoneSpellerFileName();

        Path instatePath = tmdbDir.resolve(regionProfile.instateSpellerFileName());
        Path nearbyPath = tmdbDir.resolve(regionProfile.nearbySpellerFileName());
        Path phonePath = tmdbDir.resolve(regionProfile.phoneSpellerFileName());

        // 1. In-state speller: build -> write -> release immediately
        {
            List<PoiSpellerIndexBuilder.InstateStateGroup> stateGroups =
                    buildInstateGroups(masterInputs, assignedKeys, symMap, regionProfile.literalLang);
            if (useStreaming) {
                PoiSpellerIndexBuilder.buildInstateSpellerToFile(instateEntry, stateGroups, instatePath);
            } else {
                Files.write(instatePath, PoiSpellerIndexBuilder.buildInstateSpeller(instateEntry, stateGroups));
            }
        }

        // 2. Nearby speller: build root + per-category trie blocks -> write -> release immediately
        int nearbyRootOffset;
        int nearbyRootLength;
        Map<Integer, PoiSpellerIndexBuilder.NearbySpan> nearbyCategorySpans;
        {
            List<PoiSpellerIndexBuilder.SpellerPosting> allNearby = new ArrayList<>(poiCount);
            Map<Integer, List<PoiSpellerIndexBuilder.SpellerPosting>> byCat = new TreeMap<>();
            for (int i = 0; i < poiCount; i++) {
                TmdbContainerAndMasterBuilder.PoiInput input = masterInputs.get(i);
                PoiSpellerIndexBuilder.SpellerPosting posting = new PoiSpellerIndexBuilder.SpellerPosting(
                        encodeUpperCompact(symMap, input.name()),
                        assignedKeys[i],
                        input.lonMicro(),
                        input.latMicro());
                allNearby.add(posting);
                byCat.computeIfAbsent(input.categoryId(), k -> new ArrayList<>()).add(posting);
                int parentGroupId = PoiDictAndTreeBuilder.parentGroupForCategoryId(input.categoryId());
                byCat.computeIfAbsent(parentGroupId, k -> new ArrayList<>()).add(posting);
            }
            if (useStreaming) {
                PoiSpellerIndexBuilder.BuiltNearbyCatalogFileIndex nearbyIdx =
                        PoiSpellerIndexBuilder.buildNearbySpellerWithCategoriesToFile(
                                nearbyEntry, nearbyPath, allNearby, byCat);
                nearbyRootOffset = nearbyIdx.rootOffset();
                nearbyRootLength = nearbyIdx.rootLength();
                nearbyCategorySpans = nearbyIdx.categorySpans();
            } else {
                PoiSpellerIndexBuilder.BuiltNearbyCatalogIndex nearby =
                        PoiSpellerIndexBuilder.buildNearbySpellerWithCategories(nearbyEntry, allNearby, byCat);
                Files.write(nearbyPath, nearby.fileBytes());
                nearbyRootOffset = nearby.rootOffset();
                nearbyRootLength = nearby.rootLength();
                nearbyCategorySpans = nearby.categorySpans();
            }
        }

        // 3. Phone speller: build -> drop masterInputs/assignedKeys -> write -> release
        {
            List<PoiSpellerIndexBuilder.SpellerPosting> phonePostings = new ArrayList<>();
            for (int i = 0; i < poiCount; i++) {
                TmdbContainerAndMasterBuilder.PoiInput input = masterInputs.get(i);
                String rawPhone = input.phoneDigits();
                if (rawPhone != null && !rawPhone.isEmpty()) {
                    List<Integer> digitSyms = encodePhoneDigitsCompact(symMap, rawPhone);
                    if (!digitSyms.isEmpty()) {
                        phonePostings.add(new PoiSpellerIndexBuilder.SpellerPosting(
                                digitSyms, assignedKeys[i], input.lonMicro(), input.latMicro()));
                    }
                }
            }
            if (phonePostings.isEmpty()) {
                phonePostings.add(new PoiSpellerIndexBuilder.SpellerPosting(
                        encodeUpperCompact(symMap, "9195550100"), 0, wM, sM));
            }
            masterInputs.clear();
            assignedKeys = null;
            if (useStreaming) {
                PoiSpellerIndexBuilder.buildPhoneSpellerToFile(phoneEntry, phonePath, phonePostings);
            } else {
                Files.write(phonePath, PoiSpellerIndexBuilder.buildPhoneSpeller(phoneEntry, phonePostings));
            }
        }

        // Locale spatial PI containers for all standard regional directories
        for (String lang : regionProfile.localeDirs) {
            Path ldir = tmdbDir.resolve(lang);
            Files.createDirectories(ldir);
            Files.write(ldir.resolve("0.tmdb"), TmdbContainerAndMasterBuilder.buildLocalePiTmdb(
                    lang, 0, sM, wM, nM, eM, nearbyRootOffset, nearbyRootLength));
            for (Map.Entry<Integer, PoiSpellerIndexBuilder.NearbySpan> ce : nearbyCategorySpans.entrySet()) {
                int catId = ce.getKey();
                PoiSpellerIndexBuilder.NearbySpan span = ce.getValue();
                Files.write(ldir.resolve(catId + ".tmdb"), TmdbContainerAndMasterBuilder.buildLocalePiTmdb(
                        lang, catId, sM, wM, nM, eM, span.offset(), span.length()));
            }
        }

        SyncCardPackager.writeMd5Manifest(tmdbDir);

        return new SynthesisSummary(
                poiCount,
                PoiCategoryCatalog.STANDARD_CATEGORIES.size(),
                dictEntryCount);
    }

    private static List<PoiSpellerIndexBuilder.InstateStateGroup> buildInstateGroups(
            List<TmdbContainerAndMasterBuilder.PoiInput> masterInputs,
            int[] assignedKeys,
            Map<Integer, Integer> symMap,
            String literalLang) {
        TreeMap<String, TreeMap<String, Map<Integer, List<PoiSpellerIndexBuilder.SpellerPosting>>>> byScope =
                new TreeMap<>();
        int poiCount = masterInputs.size();
        for (int i = 0; i < poiCount; i++) {
            TmdbContainerAndMasterBuilder.PoiInput input = masterInputs.get(i);
            String scope = input.stateCode();
            int colon = scope.indexOf(':');
            String poiCountry = colon >= 0 ? scope.substring(0, colon) : scope;
            String poiState = colon >= 0 ? scope.substring(colon + 1) : "NA";
            PoiSpellerIndexBuilder.SpellerPosting sp = new PoiSpellerIndexBuilder.SpellerPosting(
                    encodeUpperCompact(symMap, input.name()),
                    assignedKeys[i],
                    input.lonMicro(),
                    input.latMicro());
            byScope.computeIfAbsent(poiCountry, k -> new TreeMap<>())
                    .computeIfAbsent(poiState, k -> new TreeMap<>())
                    .computeIfAbsent(input.categoryId(), k -> new ArrayList<>())
                    .add(sp);
        }

        List<PoiSpellerIndexBuilder.InstateStateGroup> stateGroups = new ArrayList<>();
        for (var countryEntry : byScope.entrySet()) {
            for (var stateEntry : countryEntry.getValue().entrySet()) {
                List<PoiSpellerIndexBuilder.InstateCategoryPosting> catPostings =
                        new ArrayList<>(stateEntry.getValue().size());
                for (var catEntry : stateEntry.getValue().entrySet()) {
                    catPostings.add(new PoiSpellerIndexBuilder.InstateCategoryPosting(
                            catEntry.getKey(), catEntry.getValue()));
                }
                stateGroups.add(new PoiSpellerIndexBuilder.InstateStateGroup(
                        countryEntry.getKey(), literalLang, stateEntry.getKey(), catPostings));
            }
        }
        return stateGroups;
    }

    private static List<Integer> encodeUpperCompact(Map<Integer, Integer> symMap, String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        int len = text.length();
        boolean allAscii = true;
        for (int i = 0; i < len; i++) {
            if (text.charAt(i) >= 0x80) {
                allAscii = false;
                break;
            }
        }
        int[] buf = new int[len];
        int count = 0;
        if (allAscii) {
            for (int i = 0; i < len; i++) {
                char ch = text.charAt(i);
                if (ch >= 'a' && ch <= 'z') {
                    ch = (char) (ch - 32);
                }
                Integer id = symMap.get((int) ch);
                if (id != null) {
                    buf[count++] = id;
                }
            }
        } else {
            String upper = text.toUpperCase(Locale.ROOT);
            int uLen = upper.length();
            if (uLen > buf.length) {
                buf = new int[uLen];
            }
            int i = 0;
            while (i < uLen) {
                int cp = upper.codePointAt(i);
                i += Character.charCount(cp);
                Integer id = symMap.get(cp);
                if (id != null) {
                    buf[count++] = id;
                }
            }
        }
        if (count == 0) {
            return List.of();
        }
        return new IntArrayList(count == buf.length ? buf : Arrays.copyOf(buf, count));
    }

    private static List<Integer> encodePhoneDigitsCompact(Map<Integer, Integer> symMap, String phone) {
        int len = phone.length();
        int[] buf = new int[len];
        int count = 0;
        for (int i = 0; i < len; i++) {
            char ch = phone.charAt(i);
            if (ch >= '0' && ch <= '9') {
                Integer id = symMap.get((int) ch);
                if (id != null) {
                    buf[count++] = id;
                }
            }
        }
        if (count == 0) {
            return List.of();
        }
        return new IntArrayList(count == buf.length ? buf : Arrays.copyOf(buf, count));
    }

    private static final class IntArrayList extends AbstractList<Integer> implements RandomAccess {
        private final int[] data;

        IntArrayList(int[] data) {
            this.data = data;
        }

        @Override
        public Integer get(int index) {
            return data[index];
        }

        @Override
        public int size() {
            return data.length;
        }
    }

    private static String firstNonEmpty(Map<String, String> tags, String k1, String k2) {
        String v = tags.get(k1);
        if (v != null && !v.isEmpty()) return v;
        return tags.getOrDefault(k2, "");
    }

    private static String firstNonEmpty(Map<String, String> tags, String k1, String k2, String k3) {
        String v = firstNonEmpty(tags, k1, k2);
        if (!v.isEmpty()) return v;
        return tags.getOrDefault(k3, "");
    }
}
