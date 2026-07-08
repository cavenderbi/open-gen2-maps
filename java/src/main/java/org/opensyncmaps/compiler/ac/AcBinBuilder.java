package org.opensyncmaps.compiler.ac;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.CRC32;

/**
 * Multi-section, multi-city, multi-cluster, multi-page {@code Data/ac/ac.bin} compiler
 * producing Level-6 zlib compressed pages, cumulative page bounds, Global Group 6 alias
 * tokenization, Type-2 indirect search tries, postal indexes, and intersection coordinates.
 */
public final class AcBinBuilder {
    public static final int MAGIC = 0xABF7D712;
    public static final int VERSION_MAJOR = 2;
    public static final int VERSION_MINOR = 11;
    public static final int FLAGS_DEFAULT = 0x0063;
    public static final int FLAGS_LARGE_OFFSET = 0x0163;
    public static final int NAMES_PER_RECORD = 1;
    public static final int DEFAULT_LANGUAGE = 16; // ENU
    public static final int MAX_SECTIONS = 254; // ac.bin requires section_count < 255
    public static final int MAX_REGIONAL_SECTIONS = MAX_SECTIONS - 1; // 253 regional sections + Section 0
    public static final int MAX_NEARBY_CITIES = 10;

    private static final int GROUP12_MAX_RECS_PER_PAGE = 1280;
    private static final int GROUP12_MAX_BODY_BYTES = 14_000;
    private static final int SLOTTED_PAGE_CUT = 32_768;
    private static final int GROUP14_15_PAGE_MIN = 16_384;
    private static final int GROUP16_POINTS_PER_PAGE = 4096;

    public record CountrySpec(String isoCode, String displayName, List<StateSpec> states, int languageId) {
        public CountrySpec(String isoCode, String displayName, List<StateSpec> states) {
            this(isoCode, displayName, states, DEFAULT_LANGUAGE);
        }
    }

    public record StateSpec(String displayName, List<CitySpec> cities, int languageId) {
        public static final int INHERIT_LANGUAGE = -1;

        public StateSpec(String displayName, List<CitySpec> cities) {
            this(displayName, cities, INHERIT_LANGUAGE);
        }

        public int effectiveLanguageId(int countryLanguageId) {
            int lang = languageId >= 0 ? languageId : countryLanguageId;
            if (lang < 0 || lang > 255) {
                throw new IllegalArgumentException("languageId must fit in u1 [0..255]: " + lang);
            }
            return lang;
        }
    }

    public record CoarsenedDataset(
            List<CountrySpec> countries,
            List<List<IntersectionPoint>> stateIntersections
    ) {}

    public record CitySpec(
            String displayName,
            int latE5,
            int lonE5,
            int clusterKey,
            List<StreetSpec> streets,
            List<String> postalCodes
    ) {}

    public record MapRefKey(int firstWord, int secondWord) implements Comparable<MapRefKey> {
        public static MapRefKey of(int recordIdx, int family, int selector, int ownedOrdinal, boolean dir1, int catIdx) {
            int first = ((recordIdx & 0x00ff_ffff) << 8) | (family & 0xf);
            int second = (selector & 0x3ff)
                    | ((ownedOrdinal & 0x3ff) << 10)
                    | ((dir1 ? 1 : 0) << 20)
                    | ((catIdx & 0x7ff) << 21);
            return new MapRefKey(first, second);
        }

        @Override
        public int compareTo(MapRefKey o) {
            int c = Integer.compareUnsigned(firstWord, o.firstWord);
            return c != 0 ? c : Integer.compareUnsigned(secondWord, o.secondWord);
        }
    }

    public record IntersectionPoint(int latE5, int lonE5, List<Integer> localStreetIndices) {}

    public record HousePointSpec(int houseNum, int coordX, int coordY) implements Comparable<HousePointSpec> {
        @Override
        public int compareTo(HousePointSpec o) {
            int c = Integer.compare(houseNum, o.houseNum);
            if (c != 0) return c;
            c = Integer.compare(coordX, o.coordX);
            return c != 0 ? c : Integer.compare(coordY, o.coordY);
        }
    }

    public record StreetSpec(
            String primaryName,
            List<String> alternateNames,
            List<String> postalCodes,
            List<MapRefKey> mapRefs,
            List<HousePointSpec> housePoints
    ) {
        public StreetSpec(
                String primaryName,
                List<String> alternateNames,
                List<String> postalCodes,
                List<MapRefKey> mapRefs) {
            this(primaryName, alternateNames, postalCodes, mapRefs, List.of());
        }
    }

    public record BuildConfig(
            long buildStampUnix,
            GlobalDictionaryBuilder dictionary,
            int maxTriePageBytes
    ) {
        public static BuildConfig defaults(long buildStampUnix) {
            return new BuildConfig(buildStampUnix, GlobalDictionaryBuilder.createDefaultEnglishNa(), AcTrieBuilder.DEFAULT_MAX_PAGE_BYTES);
        }
    }

    public record CityHeader(
            String displayName,
            int latE5,
            int lonE5,
            int clusterKey,
            int streetCount
    ) {}

    public record StateHeader(
            int sourceStateIdx,
            String displayName,
            List<CityHeader> cities,
            int languageId
    ) {
        public StateHeader(int sourceStateIdx, String displayName, List<CityHeader> cities) {
            this(sourceStateIdx, displayName, cities, StateSpec.INHERIT_LANGUAGE);
        }

        public int effectiveLanguageId(int countryLanguageId) {
            int lang = languageId >= 0 ? languageId : countryLanguageId;
            if (lang < 0 || lang > 255) {
                throw new IllegalArgumentException("languageId must fit in u1 [0..255]: " + lang);
            }
            return lang;
        }
    }

    public record CountryHeader(
            String isoCode,
            String displayName,
            List<StateHeader> states,
            int languageId
    ) {
        public CountryHeader(String isoCode, String displayName, List<StateHeader> states) {
            this(isoCode, displayName, states, DEFAULT_LANGUAGE);
        }
    }

    public record LoadedState(
            List<CitySpec> cities,
            List<IntersectionPoint> intersections
    ) {}

    @FunctionalInterface
    public interface RegionalStateLoader {
        LoadedState loadState(int sourceStateIdx) throws IOException;
    }

    private record PageWithBound(byte[] decodedBytes, long logicalBound) {}
    private record FlatState(int countryIdx, int stateIdx, int languageId, int nameListId, int firstCity, int lastCity,
                             int firstCluster, int lastCluster, String displayName) {}
    private record FlatCityMeta(int globalId, int stateIdx, int clusterId, int nameListId,
                                String displayName, int latE5, int lonE5, int streetCount) {
        boolean hasStreets() {
            return streetCount > 0;
        }
    }
    private record FlatCity(int globalId, int stateIdx, int clusterId, int nameListId, CitySpec spec, boolean hasStreets) {}
    private record FlatCluster(int globalId, int stateIdx, List<Integer> cityIds) {}

    private record PreparedDataset(
            List<FlatState> flatStates,
            List<List<FlatCity>> citiesByState,
            List<List<IntersectionPoint>> stateIntersections,
            List<List<PageWithBound>> sec0Groups,
            int namesPerRecord
    ) {}

    private record TaggedCityHeader(CityHeader header) {}
    private record OrigSliceMeta(int sourceStateIdx, List<TaggedCityHeader> origSortedCities) {}
    private record FoldedStatePlan(
            String displayName,
            int languageId,
            List<TaggedCityHeader> sortedCities,
            List<OrigSliceMeta> slices
    ) {}
    private record FoldedCountryPlan(
            String isoCode,
            String displayName,
            int languageId,
            List<FoldedStatePlan> states
    ) {}

    private AcBinBuilder() {}

    /** Returns the header flags word appropriate for {@code totalFileSize} per {@code ac_bin.ksy}. */
    public static int headerFlagsForFileSize(long totalFileSize) {
        return totalFileSize >= (1L << 31) ? FLAGS_LARGE_OFFSET : FLAGS_DEFAULT;
    }

    /**
     * Auto-coarsens a multi-country/multi-state hierarchy when total states exceed 253
     * (so total sections including Section 0 stay strictly below {@code ac.bin}'s 255 ceiling).
     */
    public static List<CountrySpec> packWithSectionCap(List<CountrySpec> countries) {
        return packWithSectionCap(countries, List.of(), MAX_SECTIONS).countries();
    }

    /** Auto-coarsens {@code countries} to fit within {@code maxSections} (&lt;= 254). */
    public static List<CountrySpec> packWithSectionCap(List<CountrySpec> countries, int maxSections) {
        return packWithSectionCap(countries, List.of(), maxSections).countries();
    }

    /**
     * Folds smallest regions first (intra-country before cross-country) until total states &lt;=
     * {@code maxSections - 1}, preserving all cities, streets, postal codes, and remapped intersections.
     */
    public static CoarsenedDataset packWithSectionCap(
            List<CountrySpec> countries,
            List<List<IntersectionPoint>> stateIntersections,
            int maxSections
    ) {
        if (countries == null || countries.isEmpty()) {
            throw new IllegalArgumentException("At least one country is required");
        }
        if (maxSections < 2 || maxSections > MAX_SECTIONS) {
            throw new IllegalArgumentException("maxSections must be in [2, " + MAX_SECTIONS + "]: " + maxSections);
        }
        int maxStates = maxSections - 1;
        int totalStates = 0;
        for (CountrySpec c : countries) {
            totalStates += c.states().size();
        }
        List<List<IntersectionPoint>> safePts = stateIntersections != null ? stateIntersections : List.of();
        if (totalStates <= maxStates) {
            return new CoarsenedDataset(countries, safePts);
        }

        boolean hasIntersections = safePts.stream().anyMatch(pts -> pts != null && !pts.isEmpty());
        record TaggedCity(CitySpec spec) {}
        record OrigSlice(List<TaggedCity> origSortedCities, List<IntersectionPoint> points) {}

        final class StateBucket {
            final int id;
            String baseName;
            int languageId;
            int mergedOthers;
            long weight;
            final List<TaggedCity> cities = new ArrayList<>();
            final List<OrigSlice> slices = new ArrayList<>();

            StateBucket(int id, String baseName, int languageId, long weight) {
                this.id = id;
                this.baseName = baseName;
                this.languageId = languageId;
                this.weight = weight;
            }

            void absorb(StateBucket other) {
                if (other.weight > this.weight) {
                    this.baseName = other.baseName;
                    this.languageId = other.languageId;
                }
                this.cities.addAll(other.cities);
                this.slices.addAll(other.slices);
                this.weight += other.weight;
                this.mergedOthers += 1 + other.mergedOthers;
            }

            String effectiveName() {
                return mergedOthers == 0 ? baseName : baseName + " (+" + mergedOthers + ")";
            }
        }

        final class CountryBucket {
            final int id;
            final String isoCode;
            final String displayName;
            final int languageId;
            final PriorityQueue<StateBucket> pq = new PriorityQueue<>(
                    Comparator.comparingLong((StateBucket s) -> s.weight).thenComparingInt(s -> s.id));

            CountryBucket(int id, String isoCode, String displayName, int languageId) {
                this.id = id;
                this.isoCode = isoCode;
                this.displayName = displayName;
                this.languageId = languageId;
            }
        }

        List<CountryBucket> countryBuckets = new ArrayList<>(countries.size());
        int stateCursor = 0;
        int stateIdSeq = 0;
        for (int ci = 0; ci < countries.size(); ci++) {
            CountrySpec c = countries.get(ci);
            CountryBucket cb = new CountryBucket(ci, c.isoCode(), c.displayName(), c.languageId());
            for (StateSpec s : c.states()) {
                int sIdx = stateCursor++;
                int effLang = s.effectiveLanguageId(c.languageId());
                long weight = Math.max(1L, s.cities().size());
                List<TaggedCity> tagged = new ArrayList<>(s.cities().size());
                for (CitySpec city : s.cities()) {
                    weight += city.streets().size();
                    tagged.add(new TaggedCity(city));
                }
                StateBucket sb = new StateBucket(stateIdSeq++, s.displayName(), effLang, weight);
                sb.cities.addAll(tagged);
                if (hasIntersections && sIdx < safePts.size() && safePts.get(sIdx) != null && !safePts.get(sIdx).isEmpty()) {
                    List<TaggedCity> origSorted = new ArrayList<>(tagged);
                    origSorted.sort(Comparator.comparing((TaggedCity tc) -> tc.spec().displayName().toUpperCase(Locale.ROOT)));
                    sb.slices.add(new OrigSlice(origSorted, safePts.get(sIdx)));
                }
                cb.pq.add(sb);
            }
            countryBuckets.add(cb);
        }

        // Phase 1: fold smallest states within multi-state countries first
        while (totalStates > maxStates) {
            CountryBucket bestCountry = null;
            long bestSmallestWeight = Long.MAX_VALUE;
            for (CountryBucket cb : countryBuckets) {
                if (cb.pq.size() >= 2) {
                    long w = cb.pq.peek().weight;
                    if (w < bestSmallestWeight) {
                        bestSmallestWeight = w;
                        bestCountry = cb;
                    }
                }
            }
            if (bestCountry == null) {
                break;
            }
            StateBucket a = bestCountry.pq.poll();
            StateBucket b = bestCountry.pq.poll();
            a.absorb(b);
            bestCountry.pq.add(a);
            totalStates--;
        }

        // Phase 2: if still > maxStates (many 1-state countries), fold smallest countries together
        if (totalStates > maxStates) {
            PriorityQueue<CountryBucket> singleCountries = new PriorityQueue<>(
                    Comparator.comparingLong((CountryBucket cb) -> cb.pq.peek().weight).thenComparingInt(cb -> cb.id));
            List<CountryBucket> emptyCountries = new ArrayList<>();
            for (CountryBucket cb : countryBuckets) {
                if (cb.pq.isEmpty()) {
                    emptyCountries.add(cb);
                } else {
                    singleCountries.add(cb);
                }
            }
            while (totalStates > maxStates && singleCountries.size() >= 2) {
                CountryBucket c1 = singleCountries.poll();
                CountryBucket c2 = singleCountries.poll();
                StateBucket s1 = c1.pq.poll();
                StateBucket s2 = c2.pq.poll();
                CountryBucket keepC = s1.weight >= s2.weight ? c1 : c2;
                s1.absorb(s2);
                keepC.pq.add(s1);
                singleCountries.add(keepC);
                totalStates--;
            }
            countryBuckets = new ArrayList<>(emptyCountries);
            countryBuckets.addAll(singleCountries);
            countryBuckets.sort(Comparator.comparingInt(cb -> cb.id));
        }

        List<CountrySpec> outCountries = new ArrayList<>(countryBuckets.size());
        List<List<IntersectionPoint>> outIntersections = hasIntersections ? new ArrayList<>(totalStates) : List.of();
        for (CountryBucket cb : countryBuckets) {
            List<StateBucket> sortedBuckets = new ArrayList<>(cb.pq);
            sortedBuckets.sort(Comparator.comparingInt(sb -> sb.id));
            List<StateSpec> outStates = new ArrayList<>(sortedBuckets.size());
            for (StateBucket sb : sortedBuckets) {
                List<CitySpec> rawCities = new ArrayList<>(sb.cities.size());
                for (TaggedCity tc : sb.cities) {
                    rawCities.add(tc.spec());
                }
                outStates.add(new StateSpec(sb.effectiveName(), rawCities, sb.languageId));

                if (hasIntersections) {
                    if (sb.slices.isEmpty()) {
                        outIntersections.add(List.of());
                    } else {
                        List<TaggedCity> mergedSorted = new ArrayList<>(sb.cities);
                        mergedSorted.sort(Comparator.comparing((TaggedCity tc) -> tc.spec().displayName().toUpperCase(Locale.ROOT)));
                        Map<TaggedCity, Integer> newCityStreetBase = new IdentityHashMap<>(mergedSorted.size());
                        int streetCursor = 0;
                        for (TaggedCity tc : mergedSorted) {
                            newCityStreetBase.put(tc, streetCursor);
                            streetCursor += tc.spec().streets().size();
                        }
                        List<IntersectionPoint> remappedPts = new ArrayList<>();
                        for (OrigSlice sl : sb.slices) {
                            int origTotalStreets = sl.origSortedCities().stream().mapToInt(tc -> tc.spec().streets().size()).sum();
                            int[] streetMap = new int[origTotalStreets];
                            int origOff = 0;
                            for (TaggedCity tc : sl.origSortedCities()) {
                                int newBase = newCityStreetBase.get(tc);
                                int count = tc.spec().streets().size();
                                for (int k = 0; k < count; k++) {
                                    streetMap[origOff + k] = newBase + k;
                                }
                                origOff += count;
                            }
                            for (IntersectionPoint pt : sl.points()) {
                                List<Integer> mappedIdx = new ArrayList<>(pt.localStreetIndices().size());
                                for (int sid : pt.localStreetIndices()) {
                                    if (sid >= 0 && sid < streetMap.length) {
                                        mappedIdx.add(streetMap[sid]);
                                    }
                                }
                                remappedPts.add(new IntersectionPoint(pt.latE5(), pt.lonE5(), mappedIdx));
                            }
                        }
                        outIntersections.add(remappedPts);
                    }
                }
            }
            outCountries.add(new CountrySpec(cb.isoCode, cb.displayName, outStates, cb.languageId));
        }
        return new CoarsenedDataset(outCountries, outIntersections);
    }

    public static byte[] build(List<CountrySpec> countries, BuildConfig config) throws IOException {
        return build(countries, List.of(), config);
    }

    public static byte[] build(
            List<CountrySpec> countries,
            List<List<IntersectionPoint>> stateIntersections,
            BuildConfig config
    ) throws IOException {
        PreparedDataset prep = prepareDataset(countries, stateIntersections, config);
        int sectionCount = 1 + prep.flatStates().size();

        List<byte[]> packedSections = new ArrayList<>(sectionCount);
        List<Integer> sectionPageCounts = new ArrayList<>(sectionCount);
        packedSections.add(packSection(0, 0xffff_ffffL, prep.sec0Groups()));
        sectionPageCounts.add(prep.sec0Groups().stream().mapToInt(List::size).sum());

        for (int si = 0; si < prep.flatStates().size(); si++) {
            FlatState st = prep.flatStates().get(si);
            List<IntersectionPoint> pts = si < prep.stateIntersections().size() ? prep.stateIntersections().get(si) : List.of();
            List<List<PageWithBound>> rGroups = buildRegionalSectionGroups(
                    st.firstCity(), st.languageId(), prep.citiesByState().get(si), pts, config);
            packedSections.add(packSection(si + 1, st.firstCity(), rGroups));
            sectionPageCounts.add(rGroups.stream().mapToInt(List::size).sum());
        }

        long totalPages = sectionPageCounts.stream().mapToLong(Integer::intValue).sum();
        int secDataStart = 28 + packedSections.size() * 8;
        long totalFileSize = secDataStart + packedSections.stream().mapToLong(b -> b.length).sum();
        if (totalFileSize > 0xffff_ffffL) {
            throw new IllegalArgumentException("ac.bin exceeds 4 GiB unsigned 32-bit limit: " + totalFileSize);
        }
        int headerFlags = headerFlagsForFileSize(totalFileSize);

        ByteArrayOutputStream out = new ByteArrayOutputStream((int) Math.min(totalFileSize, 64L * 1024 * 1024));
        out.writeBytes(encodeFileHeader(headerFlags, prep.namesPerRecord(), totalPages, packedSections.size(),
                config.buildStampUnix(), totalFileSize));

        long offsetCursor = secDataStart;
        for (int i = 0; i < packedSections.size(); i++) {
            out.writeBytes(encodeSectionTableEntry(offsetCursor, sectionPageCounts.get(i)));
            offsetCursor += packedSections.get(i).length;
        }
        for (byte[] secBytes : packedSections) {
            out.writeBytes(secBytes);
        }
        return out.toByteArray();
    }

    public static long buildToFile(Path outPath, List<CountrySpec> countries, BuildConfig config) throws IOException {
        return buildToFile(outPath, countries, List.of(), config);
    }

    /**
     * Streams an {@code ac.bin} archive directly to {@code outPath} via {@link FileChannel},
     * building and flushing one section at a time so multi-hundred-MB to 4 GiB datasets never
     * allocate a single heap buffer for the entire container.
     */
    public static long buildToFile(
            Path outPath,
            List<CountrySpec> countries,
            List<List<IntersectionPoint>> stateIntersections,
            BuildConfig config
    ) throws IOException {
        PreparedDataset prep = prepareDataset(countries, stateIntersections, config);
        int sectionCount = 1 + prep.flatStates().size();
        long secDataStart = 28L + sectionCount * 8L;
        long[] secOffsets = new long[sectionCount];
        int[] secPageCounts = new int[sectionCount];

        Path parent = outPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (FileChannel ch = FileChannel.open(outPath,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            long cursor = secDataStart;
            secOffsets[0] = cursor;
            secPageCounts[0] = prep.sec0Groups().stream().mapToInt(List::size).sum();
            cursor = packSectionToChannel(ch, cursor, 0, 0xffff_ffffL, prep.sec0Groups());
            prep.sec0Groups().clear();

            for (int si = 0; si < prep.flatStates().size(); si++) {
                FlatState st = prep.flatStates().get(si);
                List<IntersectionPoint> pts = si < prep.stateIntersections().size()
                        ? prep.stateIntersections().get(si) : List.of();
                List<List<PageWithBound>> rGroups = buildRegionalSectionGroups(
                        st.firstCity(), st.languageId(), prep.citiesByState().get(si), pts, config);
                secOffsets[si + 1] = cursor;
                secPageCounts[si + 1] = rGroups.stream().mapToInt(List::size).sum();
                cursor = packSectionToChannel(ch, cursor, si + 1, st.firstCity(), rGroups);
                prep.citiesByState().set(si, null);
                if (si < prep.stateIntersections().size()) {
                    prep.stateIntersections().set(si, null);
                }
            }

            long totalFileSize = cursor;
            if (totalFileSize > 0xffff_ffffL) {
                throw new IllegalArgumentException("ac.bin exceeds 4 GiB unsigned 32-bit limit: " + totalFileSize);
            }
            long totalPages = 0;
            for (int pc : secPageCounts) {
                totalPages += pc;
            }
            int headerFlags = headerFlagsForFileSize(totalFileSize);

            ch.position(0L);
            writeFully(ch, encodeFileHeader(headerFlags, prep.namesPerRecord(), totalPages, sectionCount,
                    config.buildStampUnix(), totalFileSize));
            for (int i = 0; i < sectionCount; i++) {
                writeFully(ch, encodeSectionTableEntry(secOffsets[i], secPageCounts[i]));
            }
            return totalFileSize;
        }
    }

    /**
     * Streams an {@code ac.bin} archive directly to {@code outPath} loading one state's streets,
     * house points, and intersections at a time via {@link RegionalStateLoader}, avoiding holding
     * all states' {@link CitySpec}, {@link StreetSpec}, or {@link IntersectionPoint} lists in heap.
     */
    public static long buildToFileStreaming(
            Path outPath,
            List<CountryHeader> countries,
            boolean hasAnyHousePoints,
            RegionalStateLoader stateLoader,
            BuildConfig config
    ) throws IOException {
        if (countries == null || countries.isEmpty()) {
            throw new IllegalArgumentException("At least one country is required");
        }
        List<FoldedCountryPlan> foldedCountries = packHeadersWithSectionCap(countries, MAX_SECTIONS);

        List<byte[]> globalDisplayStrings = new ArrayList<>();
        globalDisplayStrings.add(new byte[0]);
        List<int[]> globalNameLists = new ArrayList<>();
        globalNameLists.add(new int[0]);

        List<FlatState> flatStates = new ArrayList<>();
        List<List<FlatCityMeta>> cityMetasByState = new ArrayList<>();
        List<FlatCluster> flatClusters = new ArrayList<>();
        List<byte[]> countryRecs = new ArrayList<>();
        List<FoldedStatePlan> statePlans = new ArrayList<>();

        int gStateCursor = 0;
        int gCityCursor = 0;
        int gClusterCursor = 0;

        for (int ci = 0; ci < foldedCountries.size(); ci++) {
            FoldedCountryPlan c = foldedCountries.get(ci);
            if (c.languageId() < 0 || c.languageId() > 255) {
                throw new IllegalArgumentException("Country languageId must fit in u1 [0..255]: " + c.languageId());
            }
            int cG8 = globalDisplayStrings.size();
            globalDisplayStrings.add(displayStringRec(c.languageId(), c.displayName()));
            int cG7 = globalNameLists.size();
            globalNameLists.add(new int[]{cG8});

            int firstState = gStateCursor;
            for (FoldedStatePlan s : c.states()) {
                int sIdx = gStateCursor++;
                int stateLang = s.languageId();
                int sG8 = globalDisplayStrings.size();
                globalDisplayStrings.add(displayStringRec(stateLang, s.displayName()));
                int sG7 = globalNameLists.size();
                globalNameLists.add(new int[]{sG8});

                int firstCity = gCityCursor;
                int firstCluster = gClusterCursor;
                List<FlatCityMeta> stateCityMetas = new ArrayList<>(s.sortedCities().size());
                Map<Integer, Integer> clusterKeyToGlobal = new TreeMap<>();
                for (TaggedCityHeader tc : s.sortedCities()) {
                    CityHeader city = tc.header();
                    Integer cid = clusterKeyToGlobal.get(city.clusterKey());
                    if (cid == null) {
                        cid = gClusterCursor++;
                        clusterKeyToGlobal.put(city.clusterKey(), cid);
                        flatClusters.add(new FlatCluster(cid, sIdx, new ArrayList<>()));
                    }
                    int cityId = gCityCursor++;
                    int cityG8 = globalDisplayStrings.size();
                    globalDisplayStrings.add(displayStringRec(stateLang, city.displayName()));
                    int cityG7 = globalNameLists.size();
                    globalNameLists.add(new int[]{cityG8});
                    FlatCityMeta fc = new FlatCityMeta(
                            cityId, sIdx, cid, cityG7, city.displayName(),
                            city.latE5(), city.lonE5(), city.streetCount());
                    stateCityMetas.add(fc);
                    flatClusters.get(cid).cityIds().add(cityId);
                }
                int lastCity = gCityCursor - 1;
                int lastCluster = gClusterCursor - 1;
                cityMetasByState.add(stateCityMetas);
                flatStates.add(new FlatState(
                        ci, sIdx, stateLang, sG7, firstCity, lastCity, firstCluster, lastCluster, s.displayName()));
                statePlans.add(s);
            }
            int lastState = gStateCursor - 1;
            ByteBuffer cb = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
            cb.putInt(cG7);
            cb.putShort((short) firstState);
            cb.putShort((short) lastState);
            byte[] iso = Arrays.copyOf(c.isoCode().getBytes(StandardCharsets.US_ASCII), 4);
            cb.put(iso);
            countryRecs.add(cb.array());
        }

        List<FlatCityMeta> flatCityMetas = new ArrayList<>(gCityCursor);
        for (List<FlatCityMeta> scm : cityMetasByState) {
            flatCityMetas.addAll(scm);
        }
        Map<Integer, int[]> clusterStreetRange = computeClusterStreetRangesMeta(cityMetasByState);
        List<List<PageWithBound>> sec0Groups = buildSection0GroupsFromMeta(
                foldedCountries.stream().map(fc -> new CountryHeader(fc.isoCode(), fc.displayName(), List.of(), fc.languageId())).toList(),
                flatStates, flatCityMetas, flatClusters, clusterStreetRange,
                countryRecs, globalDisplayStrings, globalNameLists, config);
        flatCityMetas.clear();
        flatClusters.clear();
        clusterStreetRange.clear();
        countryRecs.clear();

        int namesPerRec = hasAnyHousePoints ? 4 : NAMES_PER_RECORD;
        int sectionCount = 1 + flatStates.size();
        long secDataStart = 28L + sectionCount * 8L;
        long[] secOffsets = new long[sectionCount];
        int[] secPageCounts = new int[sectionCount];

        Path parent = outPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (FileChannel ch = FileChannel.open(outPath,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            long cursor = secDataStart;
            secOffsets[0] = cursor;
            secPageCounts[0] = sec0Groups.stream().mapToInt(List::size).sum();
            cursor = packSectionToChannel(ch, cursor, 0, 0xffff_ffffL, sec0Groups);
            sec0Groups.clear();

            for (int si = 0; si < flatStates.size(); si++) {
                FlatState st = flatStates.get(si);
                FoldedStatePlan plan = statePlans.get(si);
                List<FlatCityMeta> metas = cityMetasByState.get(si);

                LoadedState loaded = materializeFoldedState(plan, stateLoader);
                List<FlatCity> stateFlatCities = new ArrayList<>(metas.size());
                for (int i = 0; i < metas.size(); i++) {
                    FlatCityMeta m = metas.get(i);
                    CitySpec cs = loaded.cities().get(i);
                    stateFlatCities.add(new FlatCity(
                            m.globalId(), m.stateIdx(), m.clusterId(), m.nameListId(), cs, !cs.streets().isEmpty()));
                }

                List<List<PageWithBound>> rGroups = buildRegionalSectionGroups(
                        st.firstCity(), st.languageId(), stateFlatCities, loaded.intersections(), config);
                secOffsets[si + 1] = cursor;
                secPageCounts[si + 1] = rGroups.stream().mapToInt(List::size).sum();
                cursor = packSectionToChannel(ch, cursor, si + 1, st.firstCity(), rGroups);

                statePlans.set(si, null);
                cityMetasByState.set(si, null);
            }

            long totalFileSize = cursor;
            if (totalFileSize > 0xffff_ffffL) {
                throw new IllegalArgumentException("ac.bin exceeds 4 GiB unsigned 32-bit limit: " + totalFileSize);
            }
            long totalPages = 0;
            for (int pc : secPageCounts) {
                totalPages += pc;
            }
            int headerFlags = headerFlagsForFileSize(totalFileSize);

            ch.position(0L);
            writeFully(ch, encodeFileHeader(headerFlags, namesPerRec, totalPages, sectionCount,
                    config.buildStampUnix(), totalFileSize));
            for (int i = 0; i < sectionCount; i++) {
                writeFully(ch, encodeSectionTableEntry(secOffsets[i], secPageCounts[i]));
            }
            return totalFileSize;
        }
    }

    private static List<FoldedCountryPlan> packHeadersWithSectionCap(List<CountryHeader> countries, int maxSections) {
        int maxStates = maxSections - 1;
        int totalStates = 0;
        for (CountryHeader c : countries) {
            totalStates += c.states().size();
        }
        if (totalStates <= maxStates) {
            List<FoldedCountryPlan> out = new ArrayList<>(countries.size());
            for (CountryHeader c : countries) {
                List<FoldedStatePlan> stPlans = new ArrayList<>(c.states().size());
                for (StateHeader s : c.states()) {
                    List<TaggedCityHeader> sorted = new ArrayList<>(s.cities().size());
                    for (CityHeader ch : s.cities()) {
                        sorted.add(new TaggedCityHeader(ch));
                    }
                    sorted.sort(Comparator.comparing(tc -> tc.header().displayName().toUpperCase(Locale.ROOT)));
                    stPlans.add(new FoldedStatePlan(
                            s.displayName(),
                            s.effectiveLanguageId(c.languageId()),
                            sorted,
                            List.of(new OrigSliceMeta(s.sourceStateIdx(), sorted))));
                }
                out.add(new FoldedCountryPlan(c.isoCode(), c.displayName(), c.languageId(), stPlans));
            }
            return out;
        }

        final class HeaderStateBucket {
            final int id;
            String baseName;
            int languageId;
            int mergedOthers;
            long weight;
            final List<TaggedCityHeader> cities = new ArrayList<>();
            final List<OrigSliceMeta> slices = new ArrayList<>();

            HeaderStateBucket(int id, String baseName, int languageId, long weight) {
                this.id = id;
                this.baseName = baseName;
                this.languageId = languageId;
                this.weight = weight;
            }

            void absorb(HeaderStateBucket other) {
                if (other.weight > this.weight) {
                    this.baseName = other.baseName;
                    this.languageId = other.languageId;
                }
                this.cities.addAll(other.cities);
                this.slices.addAll(other.slices);
                this.weight += other.weight;
                this.mergedOthers += 1 + other.mergedOthers;
            }

            String effectiveName() {
                return mergedOthers == 0 ? baseName : baseName + " (+" + mergedOthers + ")";
            }
        }

        final class HeaderCountryBucket {
            final int id;
            final String isoCode;
            final String displayName;
            final int languageId;
            final PriorityQueue<HeaderStateBucket> pq = new PriorityQueue<>(
                    Comparator.comparingLong((HeaderStateBucket s) -> s.weight).thenComparingInt(s -> s.id));

            HeaderCountryBucket(int id, String isoCode, String displayName, int languageId) {
                this.id = id;
                this.isoCode = isoCode;
                this.displayName = displayName;
                this.languageId = languageId;
            }
        }

        List<HeaderCountryBucket> countryBuckets = new ArrayList<>(countries.size());
        int stateIdSeq = 0;
        for (int ci = 0; ci < countries.size(); ci++) {
            CountryHeader c = countries.get(ci);
            HeaderCountryBucket cb = new HeaderCountryBucket(ci, c.isoCode(), c.displayName(), c.languageId());
            for (StateHeader s : c.states()) {
                int effLang = s.effectiveLanguageId(c.languageId());
                long weight = Math.max(1L, s.cities().size());
                List<TaggedCityHeader> tagged = new ArrayList<>(s.cities().size());
                for (CityHeader city : s.cities()) {
                    weight += city.streetCount();
                    tagged.add(new TaggedCityHeader(city));
                }
                HeaderStateBucket sb = new HeaderStateBucket(stateIdSeq++, s.displayName(), effLang, weight);
                sb.cities.addAll(tagged);
                List<TaggedCityHeader> origSorted = new ArrayList<>(tagged);
                origSorted.sort(Comparator.comparing(tc -> tc.header().displayName().toUpperCase(Locale.ROOT)));
                sb.slices.add(new OrigSliceMeta(s.sourceStateIdx(), origSorted));
                cb.pq.add(sb);
            }
            countryBuckets.add(cb);
        }

        while (totalStates > maxStates) {
            HeaderCountryBucket bestCountry = null;
            long bestSmallestWeight = Long.MAX_VALUE;
            for (HeaderCountryBucket cb : countryBuckets) {
                if (cb.pq.size() >= 2) {
                    long w = cb.pq.peek().weight;
                    if (w < bestSmallestWeight) {
                        bestSmallestWeight = w;
                        bestCountry = cb;
                    }
                }
            }
            if (bestCountry == null) {
                break;
            }
            HeaderStateBucket a = bestCountry.pq.poll();
            HeaderStateBucket b = bestCountry.pq.poll();
            a.absorb(b);
            bestCountry.pq.add(a);
            totalStates--;
        }

        if (totalStates > maxStates) {
            PriorityQueue<HeaderCountryBucket> singleCountries = new PriorityQueue<>(
                    Comparator.comparingLong((HeaderCountryBucket cb) -> cb.pq.peek().weight)
                            .thenComparingInt(cb -> cb.id));
            List<HeaderCountryBucket> emptyCountries = new ArrayList<>();
            for (HeaderCountryBucket cb : countryBuckets) {
                if (cb.pq.isEmpty()) {
                    emptyCountries.add(cb);
                } else {
                    singleCountries.add(cb);
                }
            }
            while (totalStates > maxStates && singleCountries.size() >= 2) {
                HeaderCountryBucket c1 = singleCountries.poll();
                HeaderCountryBucket c2 = singleCountries.poll();
                HeaderStateBucket s1 = c1.pq.poll();
                HeaderStateBucket s2 = c2.pq.poll();
                HeaderCountryBucket keepC = s1.weight >= s2.weight ? c1 : c2;
                s1.absorb(s2);
                keepC.pq.add(s1);
                singleCountries.add(keepC);
                totalStates--;
            }
            countryBuckets = new ArrayList<>(emptyCountries);
            countryBuckets.addAll(singleCountries);
            countryBuckets.sort(Comparator.comparingInt(cb -> cb.id));
        }

        List<FoldedCountryPlan> outCountries = new ArrayList<>(countryBuckets.size());
        for (HeaderCountryBucket cb : countryBuckets) {
            List<HeaderStateBucket> sortedBuckets = new ArrayList<>(cb.pq);
            sortedBuckets.sort(Comparator.comparingInt(sb -> sb.id));
            List<FoldedStatePlan> outStates = new ArrayList<>(sortedBuckets.size());
            for (HeaderStateBucket sb : sortedBuckets) {
                List<TaggedCityHeader> mergedSorted = new ArrayList<>(sb.cities);
                mergedSorted.sort(Comparator.comparing(tc -> tc.header().displayName().toUpperCase(Locale.ROOT)));
                outStates.add(new FoldedStatePlan(sb.effectiveName(), sb.languageId, mergedSorted, sb.slices));
            }
            outCountries.add(new FoldedCountryPlan(cb.isoCode, cb.displayName, cb.languageId, outStates));
        }
        return outCountries;
    }

    private static LoadedState materializeFoldedState(FoldedStatePlan plan, RegionalStateLoader stateLoader)
            throws IOException {
        if (plan.slices().size() == 1) {
            OrigSliceMeta sl = plan.slices().get(0);
            LoadedState loaded = stateLoader.loadState(sl.sourceStateIdx());
            List<CitySpec> sorted = new ArrayList<>(loaded.cities());
            sorted.sort(Comparator.comparing(c -> c.displayName().toUpperCase(Locale.ROOT)));
            List<IntersectionPoint> pts = loaded.intersections() != null ? loaded.intersections() : List.of();
            return new LoadedState(sorted, pts);
        }

        int totalCities = plan.sortedCities().size();
        CitySpec[] mergedCitySpecs = new CitySpec[totalCities];
        Map<TaggedCityHeader, Integer> newSlotByTagged = new IdentityHashMap<>(totalCities);
        int[] newCityStreetBase = new int[totalCities];
        int streetCursor = 0;
        for (int i = 0; i < totalCities; i++) {
            TaggedCityHeader tc = plan.sortedCities().get(i);
            newSlotByTagged.put(tc, i);
            newCityStreetBase[i] = streetCursor;
            streetCursor += tc.header().streetCount();
        }

        List<IntersectionPoint> remappedPts = new ArrayList<>();
        for (OrigSliceMeta sl : plan.slices()) {
            LoadedState sliceLoaded = stateLoader.loadState(sl.sourceStateIdx());
            List<CitySpec> sliceSorted = new ArrayList<>(sliceLoaded.cities());
            sliceSorted.sort(Comparator.comparing(c -> c.displayName().toUpperCase(Locale.ROOT)));
            if (sliceSorted.size() != sl.origSortedCities().size()) {
                throw new IllegalStateException("City count mismatch loading state " + sl.sourceStateIdx()
                        + ": expected " + sl.origSortedCities().size() + ", got " + sliceSorted.size());
            }

            int origTotalStreets = 0;
            for (CitySpec cs : sliceSorted) {
                origTotalStreets += cs.streets().size();
            }
            int[] streetMap = new int[origTotalStreets];
            int origOff = 0;
            for (int i = 0; i < sliceSorted.size(); i++) {
                CitySpec cs = sliceSorted.get(i);
                TaggedCityHeader tc = sl.origSortedCities().get(i);
                int mergedSlot = newSlotByTagged.get(tc);
                mergedCitySpecs[mergedSlot] = cs;
                int newBase = newCityStreetBase[mergedSlot];
                int count = cs.streets().size();
                for (int k = 0; k < count; k++) {
                    streetMap[origOff + k] = newBase + k;
                }
                origOff += count;
            }
            if (sliceLoaded.intersections() != null) {
                for (IntersectionPoint pt : sliceLoaded.intersections()) {
                    List<Integer> mappedIdx = new ArrayList<>(pt.localStreetIndices().size());
                    for (int sid : pt.localStreetIndices()) {
                        if (sid >= 0 && sid < streetMap.length) {
                            mappedIdx.add(streetMap[sid]);
                        }
                    }
                    remappedPts.add(new IntersectionPoint(pt.latE5(), pt.lonE5(), mappedIdx));
                }
            }
        }
        return new LoadedState(Arrays.asList(mergedCitySpecs), remappedPts);
    }

    private static PreparedDataset prepareDataset(
            List<CountrySpec> countries,
            List<List<IntersectionPoint>> stateIntersections,
            BuildConfig config
    ) {
        if (countries == null || countries.isEmpty()) {
            throw new IllegalArgumentException("At least one country is required");
        }
        CoarsenedDataset normalized = packWithSectionCap(countries, stateIntersections, MAX_SECTIONS);
        List<CountrySpec> activeCountries = normalized.countries();
        List<List<IntersectionPoint>> activePts = new ArrayList<>(normalized.stateIntersections());

        List<byte[]> globalDisplayStrings = new ArrayList<>();
        globalDisplayStrings.add(new byte[0]); // 1-based list IDs match donor layout
        List<int[]> globalNameLists = new ArrayList<>();
        globalNameLists.add(new int[0]);

        List<FlatState> flatStates = new ArrayList<>();
        List<FlatCityMeta> flatCityMetas = new ArrayList<>();
        List<List<FlatCity>> citiesByState = new ArrayList<>();
        List<FlatCluster> flatClusters = new ArrayList<>();
        List<byte[]> countryRecs = new ArrayList<>();
        boolean hasAnyHousePoints = false;

        int gStateCursor = 0;
        int gCityCursor = 0;
        int gClusterCursor = 0;

        for (int ci = 0; ci < activeCountries.size(); ci++) {
            CountrySpec c = activeCountries.get(ci);
            if (c.languageId() < 0 || c.languageId() > 255) {
                throw new IllegalArgumentException("Country languageId must fit in u1 [0..255]: " + c.languageId());
            }
            int cG8 = globalDisplayStrings.size();
            globalDisplayStrings.add(displayStringRec(c.languageId(), c.displayName()));
            int cG7 = globalNameLists.size();
            globalNameLists.add(new int[]{cG8});

            int firstState = gStateCursor;
            for (StateSpec s : c.states()) {
                int sIdx = gStateCursor++;
                int stateLang = s.effectiveLanguageId(c.languageId());
                int sG8 = globalDisplayStrings.size();
                globalDisplayStrings.add(displayStringRec(stateLang, s.displayName()));
                int sG7 = globalNameLists.size();
                globalNameLists.add(new int[]{sG8});

                List<CitySpec> sortedCities = new ArrayList<>(s.cities());
                sortedCities.sort(Comparator.comparing((CitySpec x) -> x.displayName().toUpperCase(Locale.ROOT)));

                int firstCity = gCityCursor;
                int firstCluster = gClusterCursor;
                List<FlatCity> stateCities = new ArrayList<>(sortedCities.size());
                Map<Integer, Integer> clusterKeyToGlobal = new TreeMap<>();
                for (CitySpec city : sortedCities) {
                    Integer cid = clusterKeyToGlobal.get(city.clusterKey());
                    if (cid == null) {
                        cid = gClusterCursor++;
                        clusterKeyToGlobal.put(city.clusterKey(), cid);
                        flatClusters.add(new FlatCluster(cid, sIdx, new ArrayList<>()));
                    }
                    int cityId = gCityCursor++;
                    int cityG8 = globalDisplayStrings.size();
                    globalDisplayStrings.add(displayStringRec(stateLang, city.displayName()));
                    int cityG7 = globalNameLists.size();
                    globalNameLists.add(new int[]{cityG8});
                    int streetCount = city.streets().size();
                    if (!hasAnyHousePoints) {
                        for (StreetSpec st : city.streets()) {
                            if (!st.housePoints().isEmpty()) {
                                hasAnyHousePoints = true;
                                break;
                            }
                        }
                    }
                    FlatCity fc = new FlatCity(cityId, sIdx, cid, cityG7, city, streetCount > 0);
                    flatCityMetas.add(new FlatCityMeta(
                            cityId, sIdx, cid, cityG7, city.displayName(),
                            city.latE5(), city.lonE5(), streetCount));
                    stateCities.add(fc);
                    flatClusters.get(cid).cityIds().add(cityId);
                }
                int lastCity = gCityCursor - 1;
                int lastCluster = gClusterCursor - 1;
                citiesByState.add(stateCities);
                flatStates.add(new FlatState(
                        ci, sIdx, stateLang, sG7, firstCity, lastCity, firstCluster, lastCluster, s.displayName()));
            }
            int lastState = gStateCursor - 1;
            ByteBuffer cb = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
            cb.putInt(cG7);
            cb.putShort((short) firstState);
            cb.putShort((short) lastState);
            byte[] iso = Arrays.copyOf(c.isoCode().getBytes(StandardCharsets.US_ASCII), 4);
            cb.put(iso);
            countryRecs.add(cb.array());
        }

        Map<Integer, int[]> clusterStreetRange = computeClusterStreetRanges(citiesByState);
        List<CountryHeader> countryHeaders = activeCountries.stream()
                .map(c -> new CountryHeader(c.isoCode(), c.displayName(), List.of(), c.languageId()))
                .toList();
        List<List<PageWithBound>> sec0Groups = buildSection0GroupsFromMeta(
                countryHeaders, flatStates, flatCityMetas, flatClusters, clusterStreetRange,
                countryRecs, globalDisplayStrings, globalNameLists, config);

        int namesPerRec = hasAnyHousePoints ? 4 : NAMES_PER_RECORD;

        return new PreparedDataset(
                flatStates, citiesByState, activePts, sec0Groups, namesPerRec);
    }

    private static Map<Integer, int[]> computeClusterStreetRanges(List<List<FlatCity>> citiesByState) {
        Map<Integer, int[]> clusterStreetRange = new TreeMap<>();
        for (List<FlatCity> stateCities : citiesByState) {
            int streetCursor = 0;
            for (FlatCity fc : stateCities) {
                int count = fc.spec().streets().size();
                if (count == 0) {
                    continue;
                }
                int first = streetCursor;
                int last = streetCursor + count - 1;
                streetCursor += count;
                clusterStreetRange.merge(fc.clusterId(), new int[]{first, last},
                        (a, b) -> new int[]{Math.min(a[0], b[0]), Math.max(a[1], b[1])});
            }
        }
        return clusterStreetRange;
    }

    private static Map<Integer, int[]> computeClusterStreetRangesMeta(List<List<FlatCityMeta>> citiesByState) {
        Map<Integer, int[]> clusterStreetRange = new TreeMap<>();
        for (List<FlatCityMeta> stateCities : citiesByState) {
            int streetCursor = 0;
            for (FlatCityMeta fc : stateCities) {
                int count = fc.streetCount();
                if (count == 0) {
                    continue;
                }
                int first = streetCursor;
                int last = streetCursor + count - 1;
                streetCursor += count;
                clusterStreetRange.merge(fc.clusterId(), new int[]{first, last},
                        (a, b) -> new int[]{Math.min(a[0], b[0]), Math.max(a[1], b[1])});
            }
        }
        return clusterStreetRange;
    }

    private static byte[] encodeFileHeader(
            int headerFlags, int namesPerRec, long totalPages, int sectionCount, long buildStampUnix, long totalFileSize) {
        ByteBuffer hdr = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN);
        hdr.putInt(MAGIC);
        hdr.putShort((short) headerFlags);
        hdr.putShort((short) namesPerRec);
        hdr.putInt((int) (((totalPages & 0xff_ffffL) << 8) | (sectionCount & 0xffL)));
        hdr.putShort((short) VERSION_MAJOR);
        hdr.putShort((short) VERSION_MINOR);
        hdr.putInt((int) buildStampUnix);
        hdr.putInt((int) totalFileSize);
        hdr.putInt(0);
        return hdr.array();
    }

    private static byte[] encodeSectionTableEntry(long offset, int pageCount) {
        ByteBuffer se = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        se.putInt((int) offset);
        se.putInt(pageCount);
        return se.array();
    }

    private static List<List<PageWithBound>> buildSection0GroupsFromMeta(
            List<CountryHeader> countries,
            List<FlatState> flatStates,
            List<FlatCityMeta> flatCities,
            List<FlatCluster> flatClusters,
            Map<Integer, int[]> clusterStreetRange,
            List<byte[]> countryRecs,
            List<byte[]> globalDisplayStrings,
            List<int[]> globalNameLists,
            BuildConfig config
    ) {
        List<List<PageWithBound>> sec0Groups = new ArrayList<>(13);
        for (int i = 0; i < 13; i++) {
            sec0Groups.add(new ArrayList<>());
        }

        // Group 0: countries (12B)
        sec0Groups.get(0).add(new PageWithBound(concat(countryRecs), countryRecs.size() - 1L));

        // Group 1: states (24B)
        ByteArrayOutputStream stateBuf = new ByteArrayOutputStream();
        for (FlatState st : flatStates) {
            ByteBuffer sb = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
            sb.putInt(st.countryIdx());
            sb.putInt(st.nameListId());
            sb.putInt(st.firstCity());
            sb.putInt(st.lastCity());
            sb.putInt(st.firstCluster());
            sb.putInt(st.lastCluster());
            stateBuf.writeBytes(sb.array());
        }
        sec0Groups.get(1).add(new PageWithBound(stateBuf.toByteArray(), flatStates.size() - 1L));

        // Group 2: city slots
        packCityPagesMeta(flatCities, sec0Groups.get(2));

        // Group 3: clusters
        packClusterPages(flatClusters, clusterStreetRange, sec0Groups.get(3));

        // Group 4: nearby city IDs per city by centroid proximity (<=10 v22_be IDs/slot)
        packNearbyCityPagesMeta(flatCities, sec0Groups.get(4));

        // Group 6: fragment dictionary
        for (byte[] page : config.dictionary().buildGroup6Pages()) {
            sec0Groups.get(6).add(new PageWithBound(page, 0));
        }

        // Group 7 & 8: name lists & display strings
        List<byte[]> listBytes = new ArrayList<>(globalNameLists.size());
        for (int[] arr : globalNameLists) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            for (int v : arr) {
                AcVarints.writeV22Be(b, v);
            }
            listBytes.add(b.toByteArray());
        }
        globalNameLists.clear();
        pagifySlottedList(listBytes, sec0Groups.get(7), SLOTTED_PAGE_CUT);
        listBytes.clear();
        pagifySlottedList(globalDisplayStrings, sec0Groups.get(8), SLOTTED_PAGE_CUT);
        globalDisplayStrings.clear();

        // Groups 9/10/11 -> Group 12 search tries
        List<byte[]> g9Rows = new ArrayList<>();
        List<byte[]> g10Rows = new ArrayList<>();
        List<byte[]> g11Rows = new ArrayList<>();

        Map<String, Integer> countryMap = new LinkedHashMap<>();
        for (int ci = 0; ci < countries.size(); ci++) {
            countryMap.put(countries.get(ci).displayName().toUpperCase(Locale.ROOT), ci);
        }
        appendDirAndTrie(g9Rows, -1, 1, 0,
                AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(countryMap, null), 1, config.maxTriePageBytes()),
                sec0Groups.get(12));

        for (int ci = 0; ci < countries.size(); ci++) {
            Map<String, Integer> stMap = new LinkedHashMap<>();
            for (FlatState fs : flatStates) {
                if (fs.countryIdx() == ci) {
                    stMap.put(fs.displayName().toUpperCase(Locale.ROOT), fs.stateIdx());
                }
            }
            appendDirAndTrie(g10Rows, ci, 2, 0,
                    AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(stMap, null), 1, config.maxTriePageBytes()),
                    sec0Groups.get(12));
        }

        Map<String, Integer> allCitiesMap = new LinkedHashMap<>();
        int commonCityLang = flatStates.isEmpty() ? DEFAULT_LANGUAGE : flatStates.get(0).languageId();
        int cityMetaCursor = 0;
        for (FlatState st : flatStates) {
            if (st.languageId() != commonCityLang) {
                commonCityLang = 0; // wildcard across multi-language states
            }
            Map<String, Integer> stateCityMap = new LinkedHashMap<>();
            while (cityMetaCursor < flatCities.size() && flatCities.get(cityMetaCursor).stateIdx() == st.stateIdx()) {
                FlatCityMeta fc = flatCities.get(cityMetaCursor++);
                String k = fc.displayName().toUpperCase(Locale.ROOT);
                stateCityMap.putIfAbsent(k, fc.globalId());
                allCitiesMap.putIfAbsent(k, fc.globalId());
            }
            appendDirAndTrie(g11Rows, st.stateIdx(), 3, st.languageId(),
                    AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(stateCityMap, config.dictionary()), 1, config.maxTriePageBytes()),
                    sec0Groups.get(12));
        }
        appendDirAndTrie(g11Rows, -1, 3, commonCityLang,
                AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(allCitiesMap, config.dictionary()), 1, config.maxTriePageBytes()),
                sec0Groups.get(12));
        allCitiesMap.clear();

        sec0Groups.get(9).add(new PageWithBound(concat(g9Rows), 0));
        sec0Groups.get(10).add(new PageWithBound(concat(g10Rows), 0));
        sec0Groups.get(11).add(new PageWithBound(concat(g11Rows), 0));
        return sec0Groups;
    }

    private static void packNearbyCityPagesMeta(List<FlatCityMeta> flatCities, List<PageWithBound> out) {
        int n = flatCities.size();
        if (n == 0) {
            return;
        }
        byte[][] g4Recs = new byte[n][];
        if (n == 1) {
            g4Recs[0] = new byte[0];
            pagifySlottedList(Arrays.asList(g4Recs), out, SLOTTED_PAGE_CUT);
            return;
        }

        int[] lats = new int[n];
        int[] lons = new int[n];
        Integer[] byLat = new Integer[n];
        for (int i = 0; i < n; i++) {
            FlatCityMeta sp = flatCities.get(i);
            lats[i] = sp.latE5();
            lons[i] = sp.lonE5();
            byLat[i] = i;
        }
        Arrays.sort(byLat, Comparator.comparingInt((Integer idx) -> lats[idx])
                .thenComparingInt(idx -> lons[idx])
                .thenComparingInt(idx -> idx));

        int k = Math.min(MAX_NEARBY_CITIES, n - 1);
        int[] bestIds = new int[k];
        double[] bestDist2 = new double[k];
        ByteArrayOutputStream recBuf = new ByteArrayOutputStream(32);

        for (int pos = 0; pos < n; pos++) {
            int i = byLat[pos];
            int count = 0;
            for (int dir = -1; dir <= 1; dir += 2) {
                for (int step = 1; ; step++) {
                    int p = pos + dir * step;
                    if (p < 0 || p >= n) {
                        break;
                    }
                    int j = byLat[p];
                    double dLat = (lats[j] - lats[i]) * 1e-5;
                    double dLat2 = dLat * dLat;
                    if (count == k && dLat2 > bestDist2[k - 1]) {
                        break;
                    }
                    double rawDLon = Math.abs(lons[j] - lons[i]) * 1e-5;
                    if (rawDLon > 180.0) {
                        rawDLon = 360.0 - rawDLon;
                    }
                    double cosMid = Math.cos(Math.toRadians((lats[i] + lats[j]) * 0.5e-5));
                    double dLon = rawDLon * cosMid;
                    double dist2 = dLat2 + dLon * dLon;

                    if (count < k || dist2 < bestDist2[k - 1]
                            || (dist2 == bestDist2[k - 1] && j < bestIds[k - 1])) {
                        int ins = count < k ? count : k - 1;
                        while (ins > 0 && (dist2 < bestDist2[ins - 1]
                                || (dist2 == bestDist2[ins - 1] && j < bestIds[ins - 1]))) {
                            if (ins < k) {
                                bestDist2[ins] = bestDist2[ins - 1];
                                bestIds[ins] = bestIds[ins - 1];
                            }
                            ins--;
                        }
                        bestDist2[ins] = dist2;
                        bestIds[ins] = j;
                        if (count < k) {
                            count++;
                        }
                    }
                }
            }
            recBuf.reset();
            for (int m = 0; m < count; m++) {
                AcVarints.writeV22Be(recBuf, bestIds[m]);
            }
            g4Recs[i] = recBuf.toByteArray();
        }
        pagifySlottedList(Arrays.asList(g4Recs), out, SLOTTED_PAGE_CUT);
    }

    private static List<List<PageWithBound>> buildRegionalSectionGroups(
            int cityIdBase,
            int languageId,
            List<FlatCity> stateCities,
            List<IntersectionPoint> intersections,
            BuildConfig config
    ) {
        List<List<PageWithBound>> groups = new ArrayList<>(24);
        for (int i = 0; i < 24; i++) {
            groups.add(new ArrayList<>());
        }

        // Flatten streets ordered deterministically; assign regional street_id = 0..M-1
        record StreetEntry(int streetId, int cityId, int clusterId, StreetSpec spec, List<Integer> nameIds) {}
        List<StreetEntry> streets = new ArrayList<>();
        Map<String, Integer> distinctNameMap = new LinkedHashMap<>(); // UPPER name -> 1-based Group 12 name ID
        List<String> distinctNamesById = new ArrayList<>();
        distinctNamesById.add(""); // slot 0 empty

        // Also build Group 7 postal slots in state
        Map<String, Set<Integer>> postalToCities = new TreeMap<>();
        for (FlatCity fc : stateCities) {
            for (String pc : fc.spec().postalCodes()) {
                postalToCities.computeIfAbsent(pc, k -> new TreeSet<>()).add(fc.globalId());
            }
            for (StreetSpec s : fc.spec().streets()) {
                for (String pc : s.postalCodes()) {
                    postalToCities.computeIfAbsent(pc, k -> new TreeSet<>()).add(fc.globalId());
                }
            }
        }
        List<String> postalCodes = new ArrayList<>(postalToCities.keySet());
        Map<String, Integer> postalSlotMap = new LinkedHashMap<>();
        for (int i = 0; i < postalCodes.size(); i++) {
            postalSlotMap.put(postalCodes.get(i), i);
        }

        Map<Integer, Set<String>> intersectionCitiesByNameId = new LinkedHashMap<>();
        Map<Integer, List<Integer>> nameIdToStreets = new LinkedHashMap<>();

        for (FlatCity fc : stateCities) {
            if (fc.spec().streets().isEmpty()) {
                continue;
            }
            int cFirstStreet = streets.size();
            for (StreetSpec s : fc.spec().streets()) {
                int streetId = streets.size();
                List<Integer> nameIds = new ArrayList<>();
                List<String> allForms = new ArrayList<>();
                allForms.add(s.primaryName());
                if (s.alternateNames() != null) {
                    allForms.addAll(s.alternateNames());
                }
                for (String rawName : allForms) {
                    String trimmed = rawName.trim();
                    if (trimmed.isEmpty()) continue;
                    Integer nid = distinctNameMap.get(trimmed);
                    if (nid == null) {
                        nid = distinctNamesById.size();
                        distinctNameMap.put(trimmed, nid);
                        distinctNamesById.add(trimmed);
                    }
                    if (!nameIds.contains(nid)) {
                        nameIds.add(nid);
                    }
                    nameIdToStreets.computeIfAbsent(nid, k -> new ArrayList<>()).add(streetId);
                    intersectionCitiesByNameId.computeIfAbsent(nid, k -> new LinkedHashSet<>()).add(String.valueOf(fc.globalId()));
                }
                streets.add(new StreetEntry(streetId, fc.globalId(), fc.clusterId(), s, nameIds));
            }
        }

        if (streets.isEmpty() && postalCodes.isEmpty()) {
            return groups;
        }
        distinctNameMap.clear();

        // Group 16 coordinates & Group 3/14/15 intersections (if provided)
        Map<Integer, List<long[]>> streetIntersections = new TreeMap<>(); // streetId -> list of [neighborStreetId, pointId]
        if (!intersections.isEmpty()) {
            packIntersectionCoordsAndLinks(intersections, groups.get(16), streetIntersections);
            List<int[]> cityTriples = new ArrayList<>();
            List<int[]> postalTriples = new ArrayList<>();
            for (int ptId = 0; ptId < intersections.size(); ptId++) {
                for (int sid : intersections.get(ptId).localStreetIndices()) {
                    if (sid < 0 || sid >= streets.size()) {
                        continue;
                    }
                    StreetEntry st = streets.get(sid);
                    int localCity = st.cityId() - cityIdBase;
                    for (int nid : st.nameIds()) {
                        cityTriples.add(new int[]{localCity, nid, ptId});
                        for (String pc : st.spec().postalCodes()) {
                            Integer pSlot = postalSlotMap.get(pc);
                            if (pSlot != null) {
                                postalTriples.add(new int[]{pSlot, nid, ptId});
                            }
                        }
                    }
                }
            }
            packStreetPointRuns(cityTriples, groups.get(14));
            cityTriples.clear();
            packStreetPointRuns(postalTriples, groups.get(15));
            postalTriples.clear();
        }

        // Group 13 (optional house-number points) + Group 0 regional streets
        Map<Integer, Integer> streetHouseListId = new LinkedHashMap<>();
        List<byte[]> g13Slots = new ArrayList<>();
        for (StreetEntry st : streets) {
            List<HousePointSpec> hp = st.spec().housePoints();
            if (hp != null && !hp.isEmpty() && g13Slots.size() < 65535) {
                List<HousePointSpec> sortedHp = hp.size() == 1 ? hp : hp.stream().distinct().sorted().toList();
                ByteBuffer buf = ByteBuffer.allocate(sortedHp.size() * 14).order(ByteOrder.LITTLE_ENDIAN);
                for (HousePointSpec pt : sortedHp) {
                    buf.putShort((short) (pt.houseNum() & 0xffff));
                    buf.putInt(0);
                    buf.putInt(pt.coordX());
                    buf.putInt(pt.coordY());
                }
                streetHouseListId.put(st.streetId(), g13Slots.size());
                g13Slots.add(buf.array());
            }
        }
        if (!g13Slots.isEmpty()) {
            pagifySlottedList(g13Slots, groups.get(13), SLOTTED_PAGE_CUT);
            g13Slots.clear();
        }

        // Group 0: regional streets (cluster_base + name_list_base + 0 prefix, slotted records)
        if (!streets.isEmpty()) {
            int sIdx = 0;
            while (sIdx < streets.size()) {
                int clusterBase = streets.get(sIdx).clusterId();
                int nameListBase = sIdx + 1;
                List<byte[]> batch = new ArrayList<>();
                int curBytes = 12 + 2;
                while (sIdx < streets.size()) {
                    StreetEntry st = streets.get(sIdx);
                    int cDelta = st.clusterId() - clusterBase;
                    int nlDelta = (st.streetId() + 1) - nameListBase;
                    if (cDelta < 0 || cDelta > 0xffff || nlDelta < 0) {
                        break;
                    }
                    boolean hasInt = streetIntersections.containsKey(st.streetId());
                    Integer houseListId = streetHouseListId.get(st.streetId());
                    boolean hasHouse = houseListId != null;
                    boolean wideCluster = cDelta > 255;
                    int flags = (hasInt ? 0x01 : 0) | (hasHouse ? 0x02 : 0) | (wideCluster ? 0x04 : 0);
                    ByteArrayOutputStream rb = new ByteArrayOutputStream();
                    rb.write(flags);
                    if (wideCluster) {
                        rb.write(cDelta & 0xff);
                        rb.write((cDelta >>> 8) & 0xff);
                    } else {
                        rb.write(cDelta);
                    }
                    AcVarints.writeV22Be(rb, nlDelta);
                    if (hasHouse) {
                        rb.write(houseListId & 0xff);
                        rb.write((houseListId >>> 8) & 0xff);
                    }
                    byte[] rBytes = rb.toByteArray();
                    if (!batch.isEmpty() && curBytes + 2 + rBytes.length > SLOTTED_PAGE_CUT) {
                        break;
                    }
                    batch.add(rBytes);
                    curBytes += 2 + rBytes.length;
                    sIdx++;
                }
                ByteBuffer prefix = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                        .putInt(clusterBase).putInt(nameListBase).putInt(0);
                groups.get(0).add(new PageWithBound(AcVarints.buildSlotPage(prefix.array(), batch), streets.get(sIdx - 1).streetId()));
            }
        }
        streetHouseListId.clear();

        // Group 2: regional map ref runs
        if (streets.stream().anyMatch(s -> !s.spec().mapRefs().isEmpty())) {
            List<byte[]> mapRefSlots = new ArrayList<>(streets.size());
            for (StreetEntry st : streets) {
                mapRefSlots.add(encodeMapRefRuns(st.spec().mapRefs()));
            }
            pagifySlottedList(mapRefSlots, groups.get(2), SLOTTED_PAGE_CUT);
            mapRefSlots.clear();
        }

        // Group 3: intersections
        if (!intersections.isEmpty()) {
            List<byte[]> g3Slots = new ArrayList<>(streets.size());
            for (StreetEntry st : streets) {
                List<long[]> links = streetIntersections.get(st.streetId());
                if (links != null && !links.isEmpty()) {
                    links.sort(Comparator.comparingLong(a -> a[0]));
                    ByteArrayOutputStream rec = new ByteArrayOutputStream();
                    long prevNeighbor = 0;
                    for (long[] ln : links) {
                        int neighbor = (int) ln[0];
                        int ptId = (int) ln[1];
                        AcVarints.writeV22Be(rec, neighbor - (int) prevNeighbor);
                        AcVarints.writeU3Le(rec, ptId);
                        prevNeighbor = neighbor;
                    }
                    g3Slots.add(rec.toByteArray());
                } else {
                    g3Slots.add(new byte[0]);
                }
            }
            pagifySlottedList(g3Slots, groups.get(3), SLOTTED_PAGE_CUT);
            g3Slots.clear();
        }
        streetIntersections.clear();

        // Group 5: name_id -> [distinctCityCount, sorted delta street_ids]
        {
            List<byte[]> g5Slots = new ArrayList<>(distinctNamesById.size());
            g5Slots.add(new byte[0]); // slot 0 empty matching Group 12 slot 0
            for (int nid = 1; nid < distinctNamesById.size(); nid++) {
                List<Integer> stIds = nameIdToStreets.getOrDefault(nid, List.of());
                Collections.sort(stIds);
                int cityCount = intersectionCitiesByNameId.getOrDefault(nid, Set.of()).size();
                ByteArrayOutputStream rec = new ByteArrayOutputStream();
                AcVarints.writeV15Be(rec, cityCount);
                int prev = 0;
                for (int sid : stIds) {
                    AcVarints.writeV22Be(rec, sid - prev);
                    prev = sid;
                }
                g5Slots.add(rec.toByteArray());
            }
            pagifySlottedList(g5Slots, groups.get(5), SLOTTED_PAGE_CUT);
        }
        nameIdToStreets.clear();
        intersectionCitiesByNameId.clear();

        // Group 7: regional postal codes (filter bit 0x80 set so visible in both filtered=0 and filtered=1)
        // Group 9: city -> Group 7 slots
        // Group 10: street -> even-tagged Group 7 slots (slot << 1)
        if (!postalCodes.isEmpty()) {
            List<byte[]> g7Recs = new ArrayList<>(postalCodes.size());
            for (String code : postalCodes) {
                byte[] ascii = code.getBytes(StandardCharsets.US_ASCII);
                if (ascii.length > 127) {
                    throw new IllegalArgumentException("Postal code > 127 bytes: " + code);
                }
                ByteArrayOutputStream rec = new ByteArrayOutputStream();
                rec.write(0x80 | ascii.length);
                rec.writeBytes(ascii);
                for (int cid : postalToCities.get(code)) {
                    AcVarints.writeV22Be(rec, cid);
                }
                g7Recs.add(rec.toByteArray());
            }
            pagifySlottedList(g7Recs, groups.get(7), SLOTTED_PAGE_CUT);
            g7Recs.clear();
            postalToCities.clear();

            List<byte[]> g9Bytes = new ArrayList<>(stateCities.size());
            for (FlatCity fc : stateCities) {
                Set<Integer> slots = new TreeSet<>();
                for (String pc : fc.spec().postalCodes()) {
                    slots.add(postalSlotMap.get(pc));
                }
                for (StreetSpec s : fc.spec().streets()) {
                    for (String pc : s.postalCodes()) {
                        slots.add(postalSlotMap.get(pc));
                    }
                }
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                for (int v : slots) {
                    AcVarints.writeV22Be(b, v);
                }
                g9Bytes.add(b.toByteArray());
            }
            pagifySlottedList(g9Bytes, groups.get(9), SLOTTED_PAGE_CUT);
            g9Bytes.clear();

            List<byte[]> g10Bytes = new ArrayList<>(streets.size());
            for (StreetEntry st : streets) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                List<Integer> slots = st.spec().postalCodes().stream()
                        .map(postalSlotMap::get).distinct().sorted().toList();
                for (int sl : slots) {
                    AcVarints.writeV22Be(b, sl << 1); // even tag for Group 7
                }
                g10Bytes.add(b.toByteArray());
            }
            pagifySlottedList(g10Bytes, groups.get(10), SLOTTED_PAGE_CUT);
            g10Bytes.clear();
        }
        postalSlotMap.clear();

        // Group 11: street_id -> Group 12 name_list IDs (slot 0 = empty matching 1-based street name list IDs)
        {
            List<byte[]> g11Slots = new ArrayList<>(streets.size() + 1);
            g11Slots.add(new byte[0]);
            for (StreetEntry st : streets) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                for (int nid : st.nameIds()) {
                    AcVarints.writeV22Be(b, nid);
                }
                g11Slots.add(b.toByteArray());
            }
            pagifySlottedList(g11Slots, groups.get(11), SLOTTED_PAGE_CUT);
        }

        // Group 12: tokenized regional street names + local token tables
        packRegionalGroup12NamePages(distinctNamesById, languageId, config.dictionary(), groups.get(12));

        // Groups 18/19/20 -> Group 23 multi-page search tries
        List<byte[]> g18Rows = new ArrayList<>();
        List<byte[]> g19Rows = new ArrayList<>();
        List<byte[]> g20Rows = new ArrayList<>();

        // Postal trie (root kind 4) for city + whole section
        if (!postalCodes.isEmpty()) {
            Map<String, Integer> allPostalTrie = new LinkedHashMap<>();
            for (int i = 0; i < postalCodes.size(); i++) {
                allPostalTrie.put(postalCodes.get(i).toUpperCase(Locale.ROOT), i << 1);
            }
            appendDirAndTrie(g18Rows, -1, 4, languageId,
                    AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(allPostalTrie, null), 1, config.maxTriePageBytes()),
                    groups.get(23));
        }

        // Per-city street speller tries (Group 19, kind 5, word-prefix value = name_id)
        Map<String, Integer> stateStreetTrie = new LinkedHashMap<>();
        int streetCursor = 0;
        for (FlatCity fc : stateCities) {
            if (fc.spec().streets().isEmpty()) {
                continue;
            }
            Map<String, Integer> cityStreetMap = new LinkedHashMap<>();
            while (streetCursor < streets.size() && streets.get(streetCursor).cityId() == fc.globalId()) {
                StreetEntry st = streets.get(streetCursor++);
                for (int nid : st.nameIds()) {
                    String upper = distinctNamesById.get(nid).toUpperCase(Locale.ROOT);
                    cityStreetMap.putIfAbsent(upper, nid);
                    stateStreetTrie.putIfAbsent(upper, nid);
                }
            }
            appendDirAndTrie(g19Rows, fc.globalId(), 5, languageId,
                    AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(cityStreetMap, config.dictionary()), 1, config.maxTriePageBytes()),
                    groups.get(23));
        }

        // Section-wide street speller (Group 20 / -1)
        if (!stateStreetTrie.isEmpty()) {
            appendDirAndTrie(g20Rows, -1, 5, languageId,
                    AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(stateStreetTrie, config.dictionary()), 1, config.maxTriePageBytes()),
                    groups.get(23));
        }

        if (!g18Rows.isEmpty()) groups.get(18).add(new PageWithBound(concat(g18Rows), 0));
        if (!g19Rows.isEmpty()) groups.get(19).add(new PageWithBound(concat(g19Rows), 0));
        if (!g20Rows.isEmpty()) groups.get(20).add(new PageWithBound(concat(g20Rows), 0));
        return groups;
    }

    private static void packIntersectionCoordsAndLinks(
            List<IntersectionPoint> intersections,
            List<PageWithBound> group16Pages,
            Map<Integer, List<long[]>> streetIntersections
    ) {
        int ptId = 0;
        List<IntersectionPoint> batch = new ArrayList<>();
        for (IntersectionPoint p : intersections) {
            for (int sid : p.localStreetIndices()) {
                List<long[]> list = streetIntersections.computeIfAbsent(sid, k -> new ArrayList<>());
                for (int other : p.localStreetIndices()) {
                    if (other != sid) {
                        list.add(new long[]{other, ptId});
                    }
                }
            }
            batch.add(p);
            ptId++;
            if (batch.size() == GROUP16_POINTS_PER_PAGE) {
                group16Pages.add(new PageWithBound(encodeGroup16Page(batch), ptId - 1L));
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            group16Pages.add(new PageWithBound(encodeGroup16Page(batch), ptId - 1L));
        }
    }

    private static byte[] encodeGroup16Page(List<IntersectionPoint> pts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int idx = 0;
        while (idx < pts.size()) {
            int firstLonT = pts.get(idx).lonE5() / 2;
            int firstLatT = pts.get(idx).latE5() / 2;
            int lonBase = firstLonT >> 12;
            int latBase = firstLatT >> 12;
            List<Integer> packed = new ArrayList<>();
            while (idx < pts.size() && packed.size() < 0xffff) {
                int lonT = pts.get(idx).lonE5() / 2;
                int latT = pts.get(idx).latE5() / 2;
                int dl = lonT - (lonBase << 12);
                int da = latT - (latBase << 12);
                if (dl < 0 || dl > 0xfff || da < 0 || da > 0xfff) {
                    break;
                }
                packed.add((dl << 12) | da);
                idx++;
            }
            ByteBuffer runHdr = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN)
                    .putShort((short) lonBase)
                    .putShort((short) latBase)
                    .putShort((short) packed.size());
            out.writeBytes(runHdr.array());
            for (int w : packed) {
                AcVarints.writeU3Le(out, w);
            }
        }
        return out.toByteArray();
    }

    /** Encodes Groups 14/15 runs: <u16 scope, u16 high_name_bucket, u16 count> + pairs (u3 name_id, u3 point_id). */
    private static void packStreetPointRuns(List<int[]> triples, List<PageWithBound> outPages) {
        if (triples.isEmpty()) {
            return;
        }
        // Sort by (scope, nameId, pointId) and deduplicate on (scope, nameId) keeping first point
        triples.sort(Comparator.<int[]>comparingInt(a -> a[0]).thenComparingInt(a -> a[1]).thenComparingInt(a -> a[2]));
        Map<Long, List<int[]>> buckets = new TreeMap<>();
        long prevKey = -1;
        for (int[] t : triples) {
            long key = (((long) t[0]) << 24) | (t[1] & 0xff_ffffL);
            if (key == prevKey) {
                continue;
            }
            prevKey = key;
            long bucketKey = (((long) t[0]) << 16) | ((t[1] >>> 8) & 0xffffL);
            buckets.computeIfAbsent(bucketKey, k -> new ArrayList<>()).add(t);
        }
        triples.clear();
        ByteArrayOutputStream pageBuf = new ByteArrayOutputStream();
        int lastScope = 0;
        int lastName = 0;
        for (Map.Entry<Long, List<int[]>> e : buckets.entrySet()) {
            List<int[]> pairs = e.getValue();
            int scope = pairs.get(0)[0];
            int highBucket = (pairs.get(0)[1] >>> 8) & 0xffff;
            ByteBuffer runHdr = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN)
                    .putShort((short) scope).putShort((short) highBucket).putShort((short) pairs.size());
            pageBuf.writeBytes(runHdr.array());
            for (int[] p : pairs) {
                AcVarints.writeU3Le(pageBuf, p[1]);
                AcVarints.writeU3Le(pageBuf, p[2]);
            }
            lastScope = scope;
            lastName = pairs.get(pairs.size() - 1)[1];
            if (pageBuf.size() >= GROUP14_15_PAGE_MIN) {
                long bound = (((long) lastScope) << 15) | ((lastName >>> 8) & 0x7fffL);
                outPages.add(new PageWithBound(pageBuf.toByteArray(), bound));
                pageBuf.reset();
            }
        }
        buckets.clear();
        if (pageBuf.size() > 0) {
            long bound = (((long) lastScope) << 15) | ((lastName >>> 8) & 0x7fffL);
            outPages.add(new PageWithBound(pageBuf.toByteArray(), bound));
        }
    }

    private static void packRegionalGroup12NamePages(
            List<String> names,
            int languageId,
            GlobalDictionaryBuilder dict,
            List<PageWithBound> outPages
    ) {
        int idx = 0;
        while (idx < names.size()) {
            Map<String, Integer> localTokMap = new LinkedHashMap<>();
            List<byte[]> localTokRecs = new ArrayList<>();
            List<Integer> localTokTags = new ArrayList<>();
            List<byte[]> nameRecs = new ArrayList<>();
            int recPayloadBytes = 0;
            int tokPayloadBytes = 0;

            while (idx < names.size() && nameRecs.size() < GROUP12_MAX_RECS_PER_PAGE) {
                String nm = names.get(idx);
                if (idx == 0 && nm.isEmpty()) {
                    nameRecs.add(new byte[0]);
                    idx++;
                    continue;
                }
                List<GlobalDictionaryBuilder.Token> toks = dict.tokenize(nm);
                List<GlobalDictionaryBuilder.Token> newToks = new ArrayList<>();
                ByteArrayOutputStream nRec = new ByteArrayOutputStream();
                nRec.write(languageId);
                int addedTokBytes = 0;
                for (GlobalDictionaryBuilder.Token t : toks) {
                    String key = (t.isRef() ? "R:" + t.group6Id() + ":" : "L:") + t.text();
                    Integer tid = localTokMap.get(key);
                    if (tid == null) {
                        tid = localTokRecs.size() + newToks.size();
                        ByteArrayOutputStream tb = new ByteArrayOutputStream();
                        if (t.isRef()) {
                            AcVarints.writeV15Be(tb, t.group6Id());
                        }
                        tb.writeBytes(t.text().getBytes(StandardCharsets.UTF_8));
                        addedTokBytes += 2 + tb.size();
                        newToks.add(t);
                    }
                    AcVarints.writeV15Be(nRec, tid);
                }
                byte[] nBytes = nRec.toByteArray();
                int projectedNameEnd = 2 * (nameRecs.size() + 2) + recPayloadBytes + nBytes.length;
                int projectedTokEnd = projectedNameEnd + 2 * (localTokRecs.size() + newToks.size() + 1) + tokPayloadBytes + addedTokBytes;
                if (!nameRecs.isEmpty() && (projectedNameEnd > 0x3fff || projectedTokEnd > GROUP12_MAX_BODY_BYTES)) {
                    break;
                }
                for (GlobalDictionaryBuilder.Token t : newToks) {
                    String key = (t.isRef() ? "R:" + t.group6Id() + ":" : "L:") + t.text();
                    int tid = localTokRecs.size();
                    localTokMap.put(key, tid);
                    ByteArrayOutputStream tb = new ByteArrayOutputStream();
                    if (t.isRef()) {
                        AcVarints.writeV15Be(tb, t.group6Id());
                    }
                    tb.writeBytes(t.text().getBytes(StandardCharsets.UTF_8));
                    byte[] tbBytes = tb.toByteArray();
                    localTokRecs.add(tbBytes);
                    localTokTags.add(t.isRef() ? 0x8000 : 0);
                    tokPayloadBytes += tbBytes.length;
                }
                nameRecs.add(nBytes);
                recPayloadBytes += nBytes.length;
                idx++;
            }

            byte[] namePart = AcVarints.buildTaggedSlotPage(new byte[0], nameRecs, null);
            int[] tokTagsArr = localTokTags.stream().mapToInt(Integer::intValue).toArray();
            byte[] tokPart = buildU15TaggedTable(localTokRecs, tokTagsArr);
            byte[] combined = new byte[namePart.length + tokPart.length];
            System.arraycopy(namePart, 0, combined, 0, namePart.length);
            System.arraycopy(tokPart, 0, combined, namePart.length, tokPart.length);
            outPages.add(new PageWithBound(combined, idx - 1L));
        }
    }

    private static byte[] buildU15TaggedTable(List<byte[]> records, int[] highTags) {
        int baseOffset = 2 * (records.size() + 1);
        int[] raw = new int[records.size() + 1];
        int cur = baseOffset;
        for (int i = 0; i < records.size(); i++) {
            raw[i] = (cur & 0x7fff) | (highTags != null ? highTags[i] : 0);
            cur += records.get(i).length;
        }
        raw[records.size()] = cur & 0x7fff;
        ByteArrayOutputStream out = new ByteArrayOutputStream(cur);
        ByteBuffer hdr = ByteBuffer.allocate(2 * raw.length).order(ByteOrder.LITTLE_ENDIAN);
        for (int w : raw) {
            hdr.putShort((short) w);
        }
        out.writeBytes(hdr.array());
        for (byte[] r : records) {
            out.writeBytes(r);
        }
        return out.toByteArray();
    }

    private static void packCityPagesMeta(List<FlatCityMeta> flatCities, List<PageWithBound> out) {
        int idx = 0;
        while (idx < flatCities.size()) {
            int minCluster = flatCities.get(idx).clusterId();
            List<byte[]> batch = new ArrayList<>();
            int curBytes = 3 + 2;
            while (idx < flatCities.size()) {
                FlatCityMeta fc = flatCities.get(idx);
                if (fc.clusterId() - minCluster > 0xffff) {
                    break;
                }
                int recSize = 13 + (fc.hasStreets() ? 2 : 0);
                if (!batch.isEmpty() && curBytes + 2 + recSize > SLOTTED_PAGE_CUT) {
                    break;
                }
                ByteArrayOutputStream cb = new ByteArrayOutputStream();
                int lead = 0x8000 | (fc.stateIdx() & 0x3fff);
                cb.write(lead & 0xff);
                cb.write((lead >>> 8) & 0xff);
                AcVarints.writeU3Le(cb, fc.nameListId());
                ByteBuffer coord = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
                        .putInt(fc.latE5()).putInt(fc.lonE5());
                cb.writeBytes(coord.array());
                if (fc.hasStreets()) {
                    int cDelta = fc.clusterId() - minCluster;
                    cb.write(cDelta & 0xff);
                    cb.write((cDelta >>> 8) & 0xff);
                }
                batch.add(cb.toByteArray());
                curBytes += 2 + recSize;
                idx++;
            }
            byte[] prefix = new byte[]{
                    (byte) (minCluster & 0xff), (byte) ((minCluster >>> 8) & 0xff), (byte) ((minCluster >>> 16) & 0xff)
            };
            out.add(new PageWithBound(AcVarints.buildSlotPage(prefix, batch), flatCities.get(idx - 1).globalId()));
        }
    }

    private static void packClusterPages(
            List<FlatCluster> flatClusters,
            Map<Integer, int[]> clusterStreetRange,
            List<PageWithBound> out
    ) {
        int idx = 0;
        while (idx < flatClusters.size()) {
            int cityDeltaBase = flatClusters.get(idx).cityIds().isEmpty() ? 0 : flatClusters.get(idx).cityIds().get(0);
            List<byte[]> batch = new ArrayList<>();
            int curBytes = 3 + 2;
            while (idx < flatClusters.size()) {
                FlatCluster cl = flatClusters.get(idx);
                int[] sr = clusterStreetRange.getOrDefault(cl.globalId(), new int[]{0, -1});
                int maxDelta = cl.cityIds().stream().mapToInt(cid -> cid - cityDeltaBase).max().orElse(0);
                if (maxDelta > 0xffff) {
                    break;
                }
                ByteArrayOutputStream rec = new ByteArrayOutputStream();
                rec.write(cl.stateIdx() & 0xff);
                rec.write((cl.stateIdx() >>> 8) & 0xff);
                AcVarints.writeU3Le(rec, Math.max(0, sr[0]));
                AcVarints.writeU3Le(rec, Math.max(0, sr[1]));
                for (int cid : cl.cityIds()) {
                    int d = cid - cityDeltaBase;
                    rec.write(d & 0xff);
                    rec.write((d >>> 8) & 0xff);
                }
                byte[] rb = rec.toByteArray();
                if (!batch.isEmpty() && curBytes + 2 + rb.length > SLOTTED_PAGE_CUT) {
                    break;
                }
                batch.add(rb);
                curBytes += 2 + rb.length;
                idx++;
            }
            byte[] prefix = new byte[]{
                    (byte) (cityDeltaBase & 0xff), (byte) ((cityDeltaBase >>> 8) & 0xff), (byte) ((cityDeltaBase >>> 16) & 0xff)
            };
            out.add(new PageWithBound(AcVarints.buildSlotPage(prefix, batch), flatClusters.get(idx - 1).globalId()));
        }
    }

    private static void pagifySlottedList(List<byte[]> records, List<PageWithBound> outPages, int pageCut) {
        int idx = 0;
        while (idx < records.size()) {
            List<byte[]> batch = new ArrayList<>();
            int curBytes = 2;
            while (idx < records.size()) {
                byte[] r = records.get(idx);
                if (!batch.isEmpty() && curBytes + 2 + r.length > pageCut) {
                    break;
                }
                batch.add(r);
                curBytes += 2 + r.length;
                idx++;
            }
            outPages.add(new PageWithBound(AcVarints.buildSlotPage(new byte[0], batch), idx - 1L));
        }
    }

    private static void appendDirAndTrie(
            List<byte[]> dirRows,
            int parentId,
            int kind,
            int language,
            List<byte[]> triePages,
            List<PageWithBound> targetTrieGroupPages
    ) {
        int relPage = targetTrieGroupPages.size();
        for (byte[] tp : triePages) {
            targetTrieGroupPages.add(new PageWithBound(tp, 0));
        }
        int packed = (kind & 0x7f) | ((language & 0xff) << 7) | ((relPage & 0x1ffff) << 15);
        ByteBuffer row = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(parentId).putInt(packed);
        dirRows.add(row.array());
    }

    private static byte[] packSection(int secIdx, long cityIdBase, List<List<PageWithBound>> groups) throws IOException {
        int totalPages = groups.stream().mapToInt(List::size).sum();
        int payloadStartRel = 12 + groups.size() * 4 + (totalPages + 1) * 8;
        ByteArrayOutputStream payloads = new ByteArrayOutputStream();
        CRC32 crc = new CRC32();
        long[] encodedPageOffsets = new long[totalPages];
        long[] logicalBounds = new long[totalPages];
        int[] rawGroupDescs = new int[groups.size()];

        long curRelOffset = encodeSectionPayloads(
                groups, payloadStartRel, rawGroupDescs, encodedPageOffsets, logicalBounds, crc,
                bytes -> payloads.writeBytes(bytes));

        byte[] prefix = encodeSectionPrefix(
                secIdx, cityIdBase, totalPages, crc.getValue(), rawGroupDescs, encodedPageOffsets, logicalBounds, curRelOffset);
        ByteArrayOutputStream secOut = new ByteArrayOutputStream((int) curRelOffset);
        secOut.writeBytes(prefix);
        secOut.writeBytes(payloads.toByteArray());
        return secOut.toByteArray();
    }

    private static long packSectionToChannel(
            FileChannel ch,
            long secStartOffset,
            int secIdx,
            long cityIdBase,
            List<List<PageWithBound>> groups
    ) throws IOException {
        int totalPages = groups.stream().mapToInt(List::size).sum();
        int payloadStartRel = 12 + groups.size() * 4 + (totalPages + 1) * 8;
        ch.position(secStartOffset + payloadStartRel);

        CRC32 crc = new CRC32();
        long[] encodedPageOffsets = new long[totalPages];
        long[] logicalBounds = new long[totalPages];
        int[] rawGroupDescs = new int[groups.size()];

        long curRelOffset = encodeSectionPayloads(
                groups, payloadStartRel, rawGroupDescs, encodedPageOffsets, logicalBounds, crc,
                bytes -> writeFully(ch, bytes));

        byte[] prefix = encodeSectionPrefix(
                secIdx, cityIdBase, totalPages, crc.getValue(), rawGroupDescs, encodedPageOffsets, logicalBounds, curRelOffset);
        ch.position(secStartOffset);
        writeFully(ch, prefix);
        long endOffset = secStartOffset + curRelOffset;
        ch.position(endOffset);
        return endOffset;
    }

    @FunctionalInterface
    private interface ByteSink {
        void accept(byte[] bytes) throws IOException;
    }

    private static long encodeSectionPayloads(
            List<List<PageWithBound>> groups,
            int payloadStartRel,
            int[] rawGroupDescs,
            long[] encodedPageOffsets,
            long[] logicalBounds,
            CRC32 crc,
            ByteSink sink
    ) throws IOException {
        int runningPage = 0;
        int pageCursor = 0;
        long curRelOffset = payloadStartRel;
        for (int gi = 0; gi < groups.size(); gi++) {
            List<PageWithBound> grp = groups.get(gi);
            rawGroupDescs[gi] = ((grp.size() & 0x1_ffff) << 15) | (runningPage & 0x7fff);
            runningPage += grp.size();
            for (int pi = 0; pi < grp.size(); pi++) {
                PageWithBound pb = grp.get(pi);
                AcVarints.EncodedPage enc = AcVarints.maybeCompressPage(pb.decodedBytes(), false);
                encodedPageOffsets[pageCursor] = curRelOffset | (enc.compressed() ? 0x8000_0000L : 0L);
                logicalBounds[pageCursor] = pb.logicalBound();
                pageCursor++;
                byte[] pageBytes = enc.bytes();
                crc.update(pageBytes, 0, pageBytes.length);
                sink.accept(pageBytes);
                curRelOffset += pageBytes.length;
                grp.set(pi, null);
            }
        }
        return curRelOffset;
    }

    private static byte[] encodeSectionPrefix(
            int secIdx,
            long cityIdBase,
            int totalPages,
            long crcValue,
            int[] rawGroupDescs,
            long[] encodedPageOffsets,
            long[] logicalBounds,
            long sectionByteSize
    ) {
        int prefixLen = 12 + rawGroupDescs.length * 4 + (totalPages + 1) * 8;
        ByteBuffer buf = ByteBuffer.allocate(prefixLen).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt((totalPages << 8) | (secIdx & 0xff));
        buf.putInt((int) crcValue);
        buf.putInt((int) cityIdBase);
        for (int rawGroup : rawGroupDescs) {
            buf.putInt(rawGroup);
        }
        for (int i = 0; i < totalPages; i++) {
            buf.putInt((int) encodedPageOffsets[i]);
            buf.putInt((int) logicalBounds[i]);
        }
        buf.putInt((int) sectionByteSize);
        buf.putInt(0);
        return buf.array();
    }

    private static void writeFully(FileChannel ch, byte[] bytes) throws IOException {
        ByteBuffer buf = ByteBuffer.wrap(bytes);
        while (buf.hasRemaining()) {
            ch.write(buf);
        }
    }

    private static byte[] encodeMapRefRuns(List<MapRefKey> refs) {
        List<MapRefKey> sorted = refs.stream().distinct().sorted().toList();
        Map<Integer, List<Integer>> byFirst = new LinkedHashMap<>();
        for (MapRefKey k : sorted) {
            byFirst.computeIfAbsent(k.firstWord(), w -> new ArrayList<>()).add(k.secondWord());
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (Map.Entry<Integer, List<Integer>> e : byFirst.entrySet()) {
            List<Integer> secs = e.getValue();
            for (int i = 0; i < secs.size(); i += 255) {
                List<Integer> run = secs.subList(i, Math.min(i + 255, secs.size()));
                ByteBuffer bb = ByteBuffer.allocate(5 + 4 * run.size()).order(ByteOrder.LITTLE_ENDIAN);
                bb.putInt(e.getKey()).put((byte) run.size());
                for (int sw : run) {
                    bb.putInt(sw);
                }
                out.writeBytes(bb.array());
            }
        }
        return out.toByteArray();
    }

    private static byte[] displayStringRec(int language, String text) {
        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        byte[] rec = new byte[1 + utf8.length];
        rec[0] = (byte) language;
        System.arraycopy(utf8, 0, rec, 1, utf8.length);
        return rec;
    }

    private static byte[] concat(List<byte[]> chunks) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] c : chunks) {
            out.writeBytes(c);
        }
        return out.toByteArray();
    }
}
