package org.opensyncmaps.compiler.ac;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.rocksdb.ColumnFamilyDescriptor;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.ColumnFamilyOptions;
import org.rocksdb.DBOptions;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.RocksIterator;
import org.rocksdb.WriteBatch;
import org.rocksdb.WriteOptions;

/**
 * RocksDB-backed disk-spilling accumulator for {@code Data/ac/ac.bin} compilation.
 *
 * <p>Stores street segments and address points in external RocksDB column families keyed by
 * UTF-16BE null-terminated administrative hierarchies so country/continent-scale compiles
 * avoid keeping giant nested street maps, node coordinate tables, and cross-state
 * intersection lists simultaneously on the JVM heap.
 */
public final class ExternalAcAccumulator implements AutoCloseable {
    static {
        RocksDB.loadLibrary();
    }

    public record AcResult(long bytesWritten, int streetCount, int housePoints, int intersections) {}

    private static final int BATCH_FLUSH_THRESHOLD = 16_384;
    private static final byte[] CF_DEFAULT = RocksDB.DEFAULT_COLUMN_FAMILY;
    private static final byte[] CF_SEGMENTS = "ac_segments".getBytes(StandardCharsets.UTF_8);
    private static final byte[] CF_ADDR_POINTS = "ac_addr_points".getBytes(StandardCharsets.UTF_8);

    private final Path dbDir;
    private final boolean deleteOnClose;
    private final DBOptions dbOptions;
    private final ColumnFamilyOptions cfOptions;
    private final WriteOptions writeOptions;
    private final RocksDB db;
    private final ColumnFamilyHandle defaultCf;
    private final ColumnFamilyHandle segmentsCf;
    private final ColumnFamilyHandle addrPointsCf;
    private final WriteBatch batch;

    private int pendingWrites;
    private long segSeq;
    private long addrSeq;
    private boolean closed;

    private ExternalAcAccumulator(Path dbDir, boolean deleteOnClose) {
        this.dbDir = dbDir;
        this.deleteOnClose = deleteOnClose;
        this.dbOptions = new DBOptions()
                .setCreateIfMissing(true)
                .setCreateMissingColumnFamilies(true);
        this.cfOptions = new ColumnFamilyOptions();
        this.writeOptions = new WriteOptions().setDisableWAL(true).setSync(false);
        this.batch = new WriteBatch();

        List<ColumnFamilyDescriptor> descriptors = List.of(
                new ColumnFamilyDescriptor(CF_DEFAULT, cfOptions),
                new ColumnFamilyDescriptor(CF_SEGMENTS, cfOptions),
                new ColumnFamilyDescriptor(CF_ADDR_POINTS, cfOptions));
        List<ColumnFamilyHandle> handles = new ArrayList<>(descriptors.size());
        try {
            Files.createDirectories(dbDir);
            this.db = RocksDB.open(dbOptions, dbDir.toAbsolutePath().toString(), descriptors, handles);
            this.defaultCf = handles.get(0);
            this.segmentsCf = handles.get(1);
            this.addrPointsCf = handles.get(2);
        } catch (RocksDBException | IOException e) {
            for (ColumnFamilyHandle h : handles) {
                h.close();
            }
            batch.close();
            writeOptions.close();
            cfOptions.close();
            dbOptions.close();
            throw new IllegalStateException("Failed to open ExternalAcAccumulator at " + dbDir, e);
        }
    }

    public static ExternalAcAccumulator openTemp() throws IOException {
        return openTemp("ac-accum-");
    }

    public static ExternalAcAccumulator openTemp(String prefix) throws IOException {
        Path dir = Files.createTempDirectory(prefix);
        return new ExternalAcAccumulator(dir, true);
    }

    public static ExternalAcAccumulator openAt(Path dir, boolean deleteOnClose) {
        return new ExternalAcAccumulator(dir, deleteOnClose);
    }

    public void recordStreetSegment(
            String country,
            String state,
            String city,
            String streetName,
            int latE5,
            int lonE5,
            long startNodeId,
            long endNodeId,
            int startLatE5,
            int startLonE5,
            int endLatE5,
            int endLonE5,
            String postcode,
            AcBinBuilder.MapRefKey mapRef) {
        ensureOpen();
        String cleanStreet = streetName == null ? "" : streetName.trim();
        if (cleanStreet.isEmpty() || cleanStreet.length() > 120) {
            return;
        }
        String normCountry = OsmInputReader.normalizeCountryCode(country);
        String c = cleanKeyPart(normCountry.isEmpty() ? country : normCountry);
        String s = cleanKeyPart(state);
        String ct = cleanKeyPart(city);
        String cleanZip = postcode == null ? "" : postcode;
        byte[] zipBytes = cleanZip.getBytes(StandardCharsets.UTF_8);
        if (zipBytes.length > 0xffff) {
            zipBytes = Arrays.copyOf(zipBytes, 0xffff);
        }

        byte[] key = encodeSegmentKey(c, s, ct, cleanStreet, segSeq++);
        ByteBuffer val = ByteBuffer.allocate(48 + 2 + zipBytes.length).order(ByteOrder.LITTLE_ENDIAN);
        val.putInt(latE5);
        val.putInt(lonE5);
        val.putLong(startNodeId);
        val.putLong(endNodeId);
        val.putInt(startLatE5);
        val.putInt(startLonE5);
        val.putInt(endLatE5);
        val.putInt(endLonE5);
        val.putInt(mapRef.firstWord());
        val.putInt(mapRef.secondWord());
        val.putShort((short) zipBytes.length);
        val.put(zipBytes);
        batchPut(segmentsCf, key, val.array());
    }

    public void recordAddressPoint(
            String defaultCountry,
            String defaultState,
            String defaultCity,
            OsmInputReader.OsmAddressPoint ap) {
        ensureOpen();
        if (ap == null || ap.street() == null || ap.street().isEmpty()) {
            return;
        }
        String rawCountry = (ap.country() != null && !ap.country().isEmpty()) ? ap.country() : defaultCountry;
        String normCountry = OsmInputReader.normalizeCountryCode(rawCountry);
        String countryUpper = cleanKeyPart(normCountry.isEmpty() ? rawCountry : normCountry).toUpperCase(Locale.ROOT);
        String stateUpper = cleanKeyPart((ap.state() != null && !ap.state().isEmpty())
                ? ap.state() : defaultState).toUpperCase(Locale.ROOT);
        String cityUpper = cleanKeyPart((ap.city() != null && !ap.city().isEmpty())
                ? ap.city() : defaultCity).toUpperCase(Locale.ROOT);
        String streetUpper = cleanKeyPart(ap.street().toUpperCase(Locale.ROOT));
        if (streetUpper.isEmpty()) {
            return;
        }

        byte[] key = encodeAddrKey(countryUpper, stateUpper, cityUpper, streetUpper, addrSeq++);
        String cleanZip = ap.postcode() == null ? "" : ap.postcode().trim();
        byte[] zipBytes = cleanZip.getBytes(StandardCharsets.UTF_8);
        if (zipBytes.length > 0xffff) {
            zipBytes = Arrays.copyOf(zipBytes, 0xffff);
        }
        byte[] rawStreetUtf8 = ap.street().getBytes(StandardCharsets.UTF_8);
        ByteBuffer val = ByteBuffer.allocate(14 + zipBytes.length + rawStreetUtf8.length).order(ByteOrder.LITTLE_ENDIAN);
        val.putInt(ap.houseNumber());
        val.putInt(ap.lonE5());
        val.putInt(ap.latE5());
        val.putShort((short) zipBytes.length);
        val.put(zipBytes);
        val.put(rawStreetUtf8);
        batchPut(addrPointsCf, key, val.array());
    }

    public AcResult toAcBin(
            Path acOutPath,
            RegionProfile profile,
            String fallbackCountry,
            String fallbackState,
            String fallbackCity,
            int centerLatE5,
            int centerLonE5,
            AcBinBuilder.BuildConfig acCfg) throws IOException {
        ensureOpen();
        flush();

        String defCountry = (fallbackCountry == null || fallbackCountry.isEmpty()) ? "USA" : cleanKeyPart(fallbackCountry);
        String defState = (fallbackState == null || fallbackState.isEmpty()) ? "NA" : cleanKeyPart(fallbackState);
        String defCity = (fallbackCity == null || fallbackCity.isEmpty()) ? "Unknown" : cleanKeyPart(fallbackCity);
        RegionProfile effProfile = profile != null ? profile : RegionProfile.NAUC;
        AcBinBuilder.BuildConfig cfg = acCfg != null
                ? acCfg
                : new AcBinBuilder.BuildConfig(
                        Instant.now().getEpochSecond(),
                        GlobalDictionaryBuilder.createDefaultForRegion(effProfile.regionCode),
                        AcTrieBuilder.DEFAULT_MAX_PAGE_BYTES);

        final class CityHeaderAccum {
            long sumLat;
            long sumLon;
            long segCount;
            int streetCount;
        }
        final class StateHeaderAccum {
            final Set<RawStatePair> rawPrefixes = new LinkedHashSet<>();
            final TreeMap<String, CityHeaderAccum> cities = new TreeMap<>();
        }

        TreeMap<String, TreeMap<String, StateHeaderAccum>> headerTree = new TreeMap<>();
        int totalStreets = 0;
        boolean hasAnyHousePoints = false;

        byte[] prevStreetPrefix = null;
        CityHeaderAccum currentCityAccum = null;

        try (RocksIterator it = db.newIterator(segmentsCf)) {
            it.seekToFirst();
            while (it.isValid()) {
                byte[] key = it.key();
                byte[] val = it.value();
                ByteBuffer vb = ByteBuffer.wrap(val).order(ByteOrder.LITTLE_ENDIAN);
                int latE5 = vb.getInt();
                int lonE5 = vb.getInt();

                int prefixLen = key.length - 8;
                if (prevStreetPrefix == null || prevStreetPrefix.length != prefixLen
                        || !Arrays.equals(key, 0, prefixLen, prevStreetPrefix, 0, prefixLen)) {
                    prevStreetPrefix = Arrays.copyOf(key, prefixLen);
                    String[] parts = decodeFourKeyParts(key, prefixLen);
                    String rawCountry = parts[0];
                    String rawState = parts[1];
                    String rawCity = parts[2];
                    String streetName = parts[3];

                    String effCountry = rawCountry.isEmpty() ? defCountry : rawCountry;
                    String effState = rawState.isEmpty() ? defState : rawState;
                    String effCity = rawCity.isEmpty() ? defCity : rawCity;

                    StateHeaderAccum sha = headerTree
                            .computeIfAbsent(effCountry, k -> new TreeMap<>())
                            .computeIfAbsent(effState, k -> new StateHeaderAccum());
                    sha.rawPrefixes.add(new RawStatePair(rawCountry, rawState));
                    currentCityAccum = sha.cities.computeIfAbsent(effCity, k -> new CityHeaderAccum());
                    currentCityAccum.streetCount++;
                    totalStreets++;

                    if (!hasAnyHousePoints && addrSeq > 0) {
                        String streetUpper = streetName.toUpperCase(Locale.ROOT);
                        if (hasAddressPointPrefix(effCountry, effState, effCity, streetUpper)) {
                            hasAnyHousePoints = true;
                        }
                    }
                }
                currentCityAccum.sumLat += latE5;
                currentCityAccum.sumLon += lonE5;
                currentCityAccum.segCount++;
                it.next();
            }
        }

        if (totalStreets == 0) {
            AcBinBuilder.StreetSpec fallbackStreet = new AcBinBuilder.StreetSpec(
                    "Unnamed Rd",
                    List.of(),
                    List.of(),
                    List.of(AcBinBuilder.MapRefKey.of(0, 0, 0, 0, true, 0)),
                    List.of());
            AcBinBuilder.CitySpec fallbackCitySpec = new AcBinBuilder.CitySpec(
                    defCity, centerLatE5, centerLonE5, 0, List.of(fallbackStreet), List.of());
            AcBinBuilder.StateSpec fallbackStateSpec = new AcBinBuilder.StateSpec(defState, List.of(fallbackCitySpec));
            AcBinBuilder.CountrySpec fallbackCountrySpec = new AcBinBuilder.CountrySpec(
                    defCountry, countryDisplayName(defCountry), List.of(fallbackStateSpec));
            long bytesWritten = AcBinBuilder.buildToFile(
                    acOutPath, List.of(fallbackCountrySpec), List.of(List.of()), cfg);
            return new AcResult(bytesWritten, 1, 0, 0);
        }

        record StateSourceRef(
                String effCountry,
                String effState,
                Set<RawStatePair> rawPrefixes,
                Map<String, int[]> cityCentroids) {}

        List<AcBinBuilder.CountryHeader> countryHeaders = new ArrayList<>(headerTree.size());
        List<StateSourceRef> stateSources = new ArrayList<>();

        for (Map.Entry<String, TreeMap<String, StateHeaderAccum>> cEnt : headerTree.entrySet()) {
            String countryIso = cEnt.getKey();
            List<AcBinBuilder.StateHeader> stateHeaders = new ArrayList<>(cEnt.getValue().size());
            for (Map.Entry<String, StateHeaderAccum> sEnt : cEnt.getValue().entrySet()) {
                String stateName = sEnt.getKey();
                StateHeaderAccum sha = sEnt.getValue();
                List<String> sortedCities = new ArrayList<>(sha.cities.keySet());
                sortedCities.sort(Comparator.comparing(s -> s.toUpperCase(Locale.ROOT)));

                List<AcBinBuilder.CityHeader> cityHeaders = new ArrayList<>(sortedCities.size());
                Map<String, int[]> centroids = new HashMap<>(sortedCities.size() * 2);
                int clusterKey = 0;
                for (String cityName : sortedCities) {
                    CityHeaderAccum cha = sha.cities.get(cityName);
                    int cLat = cha.segCount > 0 ? (int) (cha.sumLat / cha.segCount) : centerLatE5;
                    int cLon = cha.segCount > 0 ? (int) (cha.sumLon / cha.segCount) : centerLonE5;
                    centroids.put(cityName, new int[]{cLat, cLon});
                    cityHeaders.add(new AcBinBuilder.CityHeader(cityName, cLat, cLon, clusterKey++, cha.streetCount));
                }
                int srcIdx = stateSources.size();
                stateSources.add(new StateSourceRef(countryIso, stateName, sha.rawPrefixes, centroids));
                stateHeaders.add(new AcBinBuilder.StateHeader(srcIdx, stateName, cityHeaders));
            }
            countryHeaders.add(new AcBinBuilder.CountryHeader(
                    countryIso, countryDisplayName(countryIso), stateHeaders));
        }
        headerTree.clear();

        int[] totalHousePoints = new int[1];
        int[] totalIntersections = new int[1];

        AcBinBuilder.RegionalStateLoader loader = sourceStateIdx -> {
            StateSourceRef ref = stateSources.get(sourceStateIdx);
            return loadSingleState(
                    ref.effCountry(), ref.effState(), ref.rawPrefixes(), ref.cityCentroids(),
                    defCity, centerLatE5, centerLonE5, totalHousePoints, totalIntersections);
        };

        long bytesWritten = AcBinBuilder.buildToFileStreaming(
                acOutPath, countryHeaders, hasAnyHousePoints, loader, cfg);
        return new AcResult(bytesWritten, totalStreets, totalHousePoints[0], totalIntersections[0]);
    }

    private static final class StreetAccum {
        final List<AcBinBuilder.MapRefKey> mapRefs = new ArrayList<>();
        final Set<String> zips = new TreeSet<>();
        final Set<Long> endpointNodes = new LinkedHashSet<>();
        final List<AcBinBuilder.HousePointSpec> houses = new ArrayList<>();
    }

    private AcBinBuilder.LoadedState loadSingleState(
            String effCountry,
            String effState,
            Set<RawStatePair> rawPrefixes,
            Map<String, int[]> cityCentroids,
            String defCity,
            int centerLatE5,
            int centerLonE5,
            int[] totalHousePointsOut,
            int[] totalIntersectionsOut) {
        Map<String, TreeMap<String, StreetAccum>> byCity = new TreeMap<>();
        Map<String, Set<String>> cityZips = new HashMap<>();
        Map<Long, long[]> nodeCoords = new HashMap<>();

        try (RocksIterator it = db.newIterator(segmentsCf)) {
            for (RawStatePair rawPair : rawPrefixes) {
                byte[] prefix = encodeStatePrefix(rawPair.rawCountry(), rawPair.rawState());
                it.seek(prefix);
                while (it.isValid()) {
                    byte[] key = it.key();
                    if (key.length < prefix.length || !Arrays.equals(key, 0, prefix.length, prefix, 0, prefix.length)) {
                        break;
                    }
                    String[] tail = decodeTwoKeyParts(key, prefix.length, key.length - 8);
                    String rawCity = tail[0];
                    String streetName = tail[1];
                    String effCity = rawCity.isEmpty() ? defCity : rawCity;

                    ByteBuffer vb = ByteBuffer.wrap(it.value()).order(ByteOrder.LITTLE_ENDIAN);
                    vb.getInt(); // latE5
                    vb.getInt(); // lonE5
                    long startNodeId = vb.getLong();
                    long endNodeId = vb.getLong();
                    int startLatE5 = vb.getInt();
                    int startLonE5 = vb.getInt();
                    int endLatE5 = vb.getInt();
                    int endLonE5 = vb.getInt();
                    int mrFirst = vb.getInt();
                    int mrSecond = vb.getInt();
                    int zipLen = Short.toUnsignedInt(vb.getShort());
                    String postcode = "";
                    if (zipLen > 0) {
                        byte[] zb = new byte[zipLen];
                        vb.get(zb);
                        postcode = new String(zb, StandardCharsets.UTF_8);
                    }

                    nodeCoords.putIfAbsent(startNodeId, new long[]{startLatE5, startLonE5});
                    nodeCoords.putIfAbsent(endNodeId, new long[]{endLatE5, endLonE5});

                    StreetAccum sa = byCity
                            .computeIfAbsent(effCity, k -> new TreeMap<>())
                            .computeIfAbsent(streetName, k -> new StreetAccum());
                    sa.mapRefs.add(new AcBinBuilder.MapRefKey(mrFirst, mrSecond));
                    sa.endpointNodes.add(startNodeId);
                    sa.endpointNodes.add(endNodeId);
                    if (!postcode.isEmpty()) {
                        sa.zips.add(postcode);
                        cityZips.computeIfAbsent(effCity, k -> new TreeSet<>()).add(postcode);
                    }
                    it.next();
                }
            }
        }

        List<String> sortedCityNames = new ArrayList<>(byCity.keySet());
        sortedCityNames.sort(Comparator.comparing(s -> s.toUpperCase(Locale.ROOT)));

        List<AcBinBuilder.CitySpec> citySpecs = new ArrayList<>(sortedCityNames.size());
        Map<Long, List<Integer>> nodeToStreetIds = new LinkedHashMap<>();
        int streetOrdinalCursor = 0;
        int clusterKey = 0;

        for (String cityName : sortedCityNames) {
            TreeMap<String, StreetAccum> streetMap = byCity.get(cityName);

            if (addrSeq > 0) {
                Map<String, StreetAccum> upperLookup = new HashMap<>(streetMap.size() * 2);
                Map<String, StreetAccum> canonicalLookup = new HashMap<>(streetMap.size() * 2);
                for (Map.Entry<String, StreetAccum> e : streetMap.entrySet()) {
                    upperLookup.putIfAbsent(e.getKey().toUpperCase(Locale.ROOT), e.getValue());
                    String canon = canonicalStreetKey(e.getKey());
                    if (!canon.isEmpty()) {
                        canonicalLookup.putIfAbsent(canon, e.getValue());
                    }
                }
                attachCityHouses(
                        effCountry, effState, cityName, streetMap, upperLookup, canonicalLookup,
                        cityZips.computeIfAbsent(cityName, k -> new TreeSet<>()),
                        totalHousePointsOut);
            }

            List<AcBinBuilder.StreetSpec> streetSpecs = new ArrayList<>(streetMap.size());
            for (Map.Entry<String, StreetAccum> stEnt : streetMap.entrySet()) {
                StreetAccum sa = stEnt.getValue();
                int streetId = streetOrdinalCursor++;
                for (long nid : sa.endpointNodes) {
                    nodeToStreetIds.computeIfAbsent(nid, k -> new ArrayList<>()).add(streetId);
                }
                streetSpecs.add(new AcBinBuilder.StreetSpec(
                        stEnt.getKey(),
                        List.of(),
                        new ArrayList<>(sa.zips),
                        sa.mapRefs,
                        sa.houses));
            }
            int[] centroid = cityCentroids.get(cityName);
            int cLat = centroid != null ? centroid[0] : centerLatE5;
            int cLon = centroid != null ? centroid[1] : centerLonE5;
            Set<String> cZips = cityZips.getOrDefault(cityName, Set.of());
            citySpecs.add(new AcBinBuilder.CitySpec(
                    cityName, cLat, cLon, clusterKey++, streetSpecs, new ArrayList<>(cZips)));
        }

        List<AcBinBuilder.IntersectionPoint> intersections = new ArrayList<>();
        for (Map.Entry<Long, List<Integer>> ne : nodeToStreetIds.entrySet()) {
            if (ne.getValue().size() >= 2) {
                long[] coords = nodeCoords.get(ne.getKey());
                if (coords != null) {
                    intersections.add(new AcBinBuilder.IntersectionPoint(
                            (int) coords[0], (int) coords[1], ne.getValue()));
                }
            }
        }
        totalIntersectionsOut[0] += intersections.size();
        return new AcBinBuilder.LoadedState(citySpecs, intersections);
    }

    private void attachCityHouses(
            String country,
            String state,
            String city,
            Map<String, StreetAccum> exactMap,
            Map<String, StreetAccum> upperLookup,
            Map<String, StreetAccum> canonicalLookup,
            Set<String> cityZipSet,
            int[] totalHousePointsOut) {
        byte[] prefix = encodeCityPrefix(
                country.toUpperCase(Locale.ROOT),
                state.toUpperCase(Locale.ROOT),
                city.toUpperCase(Locale.ROOT));
        try (RocksIterator it = db.newIterator(addrPointsCf)) {
            it.seek(prefix);
            while (it.isValid()) {
                byte[] key = it.key();
                if (key.length < prefix.length || !Arrays.equals(key, 0, prefix.length, prefix, 0, prefix.length)) {
                    break;
                }
                String streetUpper = decodeSingleKeyPart(key, prefix.length, key.length - 8);
                ByteBuffer vb = ByteBuffer.wrap(it.value()).order(ByteOrder.LITTLE_ENDIAN);
                int houseNum = vb.getInt();
                int lonE5 = vb.getInt();
                int latE5 = vb.getInt();
                int zipLen = Short.toUnsignedInt(vb.getShort());
                String postcode = "";
                if (zipLen > 0) {
                    byte[] zb = new byte[zipLen];
                    vb.get(zb);
                    postcode = new String(zb, StandardCharsets.UTF_8);
                }
                byte[] rawBytes = new byte[vb.remaining()];
                vb.get(rawBytes);
                String rawStreet = new String(rawBytes, StandardCharsets.UTF_8);

                StreetAccum target = exactMap.get(rawStreet);
                if (target == null) {
                    target = upperLookup.get(streetUpper);
                }
                if (target == null) {
                    target = canonicalLookup.get(canonicalStreetKey(rawStreet));
                }
                if (target != null) {
                    target.houses.add(new AcBinBuilder.HousePointSpec(houseNum, lonE5, latE5));
                    if (!postcode.isEmpty()) {
                        for (String tok : postcode.split(";")) {
                            String z = tok.trim();
                            if (!z.isEmpty()) {
                                target.zips.add(z);
                                cityZipSet.add(z);
                            }
                        }
                    }
                    totalHousePointsOut[0]++;
                }
                it.next();
            }
        }
    }

    private boolean hasAddressPointPrefix(String country, String state, String city, String streetUpper) {
        byte[] prefix = encodeStreetPrefix(
                country.toUpperCase(Locale.ROOT),
                state.toUpperCase(Locale.ROOT),
                city.toUpperCase(Locale.ROOT),
                streetUpper);
        try (RocksIterator it = db.newIterator(addrPointsCf)) {
            it.seek(prefix);
            if (!it.isValid()) {
                return false;
            }
            byte[] key = it.key();
            return key.length >= prefix.length && Arrays.equals(key, 0, prefix.length, prefix, 0, prefix.length);
        }
    }

    private void flush() {
        if (pendingWrites == 0) {
            return;
        }
        try {
            db.write(writeOptions, batch);
            batch.clear();
            pendingWrites = 0;
        } catch (RocksDBException e) {
            throw new IllegalStateException("ExternalAcAccumulator RocksDB flush failed", e);
        }
    }

    private void batchPut(ColumnFamilyHandle cf, byte[] key, byte[] val) {
        try {
            batch.put(cf, key, val);
            pendingWrites++;
            if (pendingWrites >= BATCH_FLUSH_THRESHOLD) {
                flush();
            }
        } catch (RocksDBException e) {
            throw new IllegalStateException("ExternalAcAccumulator RocksDB batch put failed", e);
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("ExternalAcAccumulator is closed");
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            if (pendingWrites > 0) {
                flush();
            }
        } finally {
            batch.close();
            writeOptions.close();
            defaultCf.close();
            segmentsCf.close();
            addrPointsCf.close();
            db.close();
            cfOptions.close();
            dbOptions.close();
            if (deleteOnClose) {
                deleteRecursively(dbDir);
            }
        }
    }

    private record RawStatePair(String rawCountry, String rawState) {}

    private static final Map<String, String> STREET_TOKEN_ABBREVS = Map.ofEntries(
            Map.entry("NORTH", "N"),
            Map.entry("SOUTH", "S"),
            Map.entry("EAST", "E"),
            Map.entry("WEST", "W"),
            Map.entry("NORTHEAST", "NE"),
            Map.entry("NORTHWEST", "NW"),
            Map.entry("SOUTHEAST", "SE"),
            Map.entry("SOUTHWEST", "SW"),
            Map.entry("STREET", "ST"),
            Map.entry("ROAD", "RD"),
            Map.entry("AVENUE", "AVE"),
            Map.entry("BOULEVARD", "BLVD"),
            Map.entry("DRIVE", "DR"),
            Map.entry("LANE", "LN"),
            Map.entry("COURT", "CT"),
            Map.entry("CIRCLE", "CIR"),
            Map.entry("PLACE", "PL"),
            Map.entry("PARKWAY", "PKWY"),
            Map.entry("HIGHWAY", "HWY"),
            Map.entry("TRAIL", "TRL"),
            Map.entry("TERRACE", "TER"));

    /** Normalizes street names for fuzzy house-point matching (collapses whitespace, strips punctuation, standardizes directionals/suffixes). */
    public static String canonicalStreetKey(String raw) {
        if (raw == null) return "";
        String cleaned = OsmInputReader.collapseSpaces(raw).toUpperCase(Locale.ROOT);
        if (cleaned.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(cleaned.length());
        for (String tok : cleaned.split(" ")) {
            String stripped = tok.replace(".", "").replace(",", "");
            if (stripped.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(STREET_TOKEN_ABBREVS.getOrDefault(stripped, stripped));
        }
        return sb.toString();
    }

    private static String cleanKeyPart(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        String noNull = s.indexOf('\0') >= 0 ? s.replace('\0', ' ') : s;
        return OsmInputReader.collapseSpaces(noNull);
    }

    private static byte[] encodeSegmentKey(String country, String state, String city, String street, long seq) {
        int len = (country.length() + 1 + state.length() + 1 + city.length() + 1 + street.length() + 1) * 2 + 8;
        ByteBuffer buf = ByteBuffer.allocate(len).order(ByteOrder.BIG_ENDIAN);
        putUtf16BeNullTerm(buf, country);
        putUtf16BeNullTerm(buf, state);
        putUtf16BeNullTerm(buf, city);
        putUtf16BeNullTerm(buf, street);
        buf.putLong(seq);
        return buf.array();
    }

    private static byte[] encodeAddrKey(String country, String state, String city, String streetUpper, long seq) {
        return encodeSegmentKey(country, state, city, streetUpper, seq);
    }

    private static byte[] encodeStatePrefix(String country, String state) {
        int len = (country.length() + 1 + state.length() + 1) * 2;
        ByteBuffer buf = ByteBuffer.allocate(len).order(ByteOrder.BIG_ENDIAN);
        putUtf16BeNullTerm(buf, country);
        putUtf16BeNullTerm(buf, state);
        return buf.array();
    }

    private static byte[] encodeCityPrefix(String country, String state, String city) {
        int len = (country.length() + 1 + state.length() + 1 + city.length() + 1) * 2;
        ByteBuffer buf = ByteBuffer.allocate(len).order(ByteOrder.BIG_ENDIAN);
        putUtf16BeNullTerm(buf, country);
        putUtf16BeNullTerm(buf, state);
        putUtf16BeNullTerm(buf, city);
        return buf.array();
    }

    private static byte[] encodeStreetPrefix(String country, String state, String city, String street) {
        int len = (country.length() + 1 + state.length() + 1 + city.length() + 1 + street.length() + 1) * 2;
        ByteBuffer buf = ByteBuffer.allocate(len).order(ByteOrder.BIG_ENDIAN);
        putUtf16BeNullTerm(buf, country);
        putUtf16BeNullTerm(buf, state);
        putUtf16BeNullTerm(buf, city);
        putUtf16BeNullTerm(buf, street);
        return buf.array();
    }

    private static void putUtf16BeNullTerm(ByteBuffer buf, String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            buf.putChar(c == '\0' ? ' ' : c);
        }
        buf.putChar('\0');
    }

    private static String[] decodeFourKeyParts(byte[] key, int endOff) {
        String[] out = new String[4];
        int pos = 0;
        for (int p = 0; p < 4; p++) {
            StringBuilder sb = new StringBuilder();
            while (pos + 1 < endOff) {
                char c = (char) (((key[pos] & 0xff) << 8) | (key[pos + 1] & 0xff));
                pos += 2;
                if (c == '\0') {
                    break;
                }
                sb.append(c);
            }
            out[p] = sb.toString();
        }
        return out;
    }

    private static String[] decodeTwoKeyParts(byte[] key, int startOff, int endOff) {
        String[] out = new String[2];
        int pos = startOff;
        for (int p = 0; p < 2; p++) {
            StringBuilder sb = new StringBuilder();
            while (pos + 1 < endOff) {
                char c = (char) (((key[pos] & 0xff) << 8) | (key[pos + 1] & 0xff));
                pos += 2;
                if (c == '\0') {
                    break;
                }
                sb.append(c);
            }
            out[p] = sb.toString();
        }
        return out;
    }

    private static String decodeSingleKeyPart(byte[] key, int startOff, int endOff) {
        StringBuilder sb = new StringBuilder();
        int pos = startOff;
        while (pos + 1 < endOff) {
            char c = (char) (((key[pos] & 0xff) << 8) | (key[pos + 1] & 0xff));
            pos += 2;
            if (c == '\0') {
                break;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static String countryDisplayName(String iso) {
        if (iso == null) return "Unknown";
        return switch (iso.toUpperCase(Locale.ROOT)) {
            case "USA", "US" -> "United States";
            case "CAN", "CA" -> "Canada";
            case "MEX", "MX" -> "Mexico";
            case "GBR", "UK", "GB" -> "United Kingdom";
            case "DEU", "DE" -> "Germany";
            case "FRA", "FR" -> "France";
            case "AUS", "AU" -> "Australia";
            case "NZL", "NZ" -> "New Zealand";
            default -> iso;
        };
    }

    private static void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (var stream = Files.walk(root)) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}
