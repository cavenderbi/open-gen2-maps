package org.opensyncmaps.compiler.card;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.opensyncmaps.compiler.ac.AcBinBuilder;
import org.opensyncmaps.compiler.ac.AcTrieBuilder;
import org.opensyncmaps.compiler.ac.ExternalAcAccumulator;
import org.opensyncmaps.compiler.ac.GlobalDictionaryBuilder;
import org.opensyncmaps.compiler.lmore.LmoreShapesAndIndexBuilder;
import org.opensyncmaps.compiler.mmd.MinimapCompiler;
import org.opensyncmaps.compiler.osm.GeoJsonRegion;
import org.opensyncmaps.compiler.osm.InMemoryNodeStore;
import org.opensyncmaps.compiler.osm.NodeCoordStore;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.osm.RocksDbNodeStore;
import org.opensyncmaps.compiler.poi.OsmPoiSynthesizer;
import org.opensyncmaps.compiler.routing.RoutingSemantics;

/**
 * End-to-end Java compiler turning OSM XML/PBF into a complete SYNC 2 navigation SD card image
 * (Minimaps + Lmore geometry/routing/attributes + AC address search + metadata/checksums/key).
 */
public final class CardCompilerPipeline {
    public static final class CompileConfig {
        public Path osmInput;
        public Path clipGeoJson;
        public Path outputCardRoot;
        public Path assetsDir;
        public String region = "NA";
        public String subRegion = "NA_UC";
        public String version = "OSM1";
        public String mapDate = SyncCardPackager.DEFAULT_MAP_DATE;
        public String partNumber = "OSM-COMPILED-000001";
        public String partRegionLabel = "US-NORTH";
        public String defaultCountry = "USA";
        public String defaultState = "NC";
        public String defaultCounty = "Wake";
        public String defaultCity = "Raleigh";
        public boolean useRocksDb = false;
        public boolean streaming = false;
        public boolean enableShortcuts = true;
        public boolean strictRoutingSemantics = false;
        public Path semanticsReportDir;
        public int minimapLeafTarget = 256;
        public int minimapMaxDepth = 12;
    }

    public record CompileSummary(
            Path outputCardRoot,
            int secondIndexRecords,
            int roadSegments,
            int minimapFeatures,
            int acStreets,
            long acBytes,
            int poiCount,
            int housePoints,
            int intersections,
            int nonbaseShards) {

        public CompileSummary(
                Path outputCardRoot,
                int secondIndexRecords,
                int roadSegments,
                int minimapFeatures,
                int acStreets,
                long acBytes,
                int poiCount) {
            this(outputCardRoot, secondIndexRecords, roadSegments, minimapFeatures, acStreets, acBytes, poiCount, 0, 0, 0);
        }
    }

    public static final class RoutingSemanticsException extends IOException {
        public final RoutingSemantics.SemanticReport report;

        public RoutingSemanticsException(RoutingSemantics.SemanticReport report) {
            super(report.summary(10));
            this.report = report;
        }
    }

    private CardCompilerPipeline() {}

    public static CompileSummary compile(CompileConfig cfg) throws IOException {
        long tStart = System.nanoTime();
        RegionProfile profile = RegionProfile.fromRegionStrings(cfg.region, cfg.subRegion);
        PreparedGeometry clip = cfg.clipGeoJson != null
                ? GeoJsonRegion.loadPreparedE5(cfg.clipGeoJson)
                : null;

        boolean useStreaming = cfg.streaming || cfg.useRocksDb;
        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options osmOpts = new OsmInputReader.Options();
        osmOpts.clipRegion = clip;
        osmOpts.defaultCountry = cfg.defaultCountry;
        osmOpts.defaultState = cfg.defaultState;
        osmOpts.defaultCounty = cfg.defaultCounty;
        osmOpts.spillToDisk = useStreaming;
        osmOpts.routingPolicy = cfg.strictRoutingSemantics
                ? RoutingSemantics.Policy.strict(profile)
                : RoutingSemantics.Policy.forRegion(profile);

        long tOsm = System.nanoTime();
        OsmInputReader.OsmDataset readDataset;
        try (NodeCoordStore store = cfg.useRocksDb
                ? RocksDbNodeStore.openTemp("osm-card-nodes-")
                : new InMemoryNodeStore(1 << 20)) {
            readDataset = reader.read(cfg.osmInput, store, osmOpts);
        }
        logStage("osm-read", tOsm);

        try (OsmInputReader.OsmDataset dataset = readDataset) {
            if (cfg.strictRoutingSemantics && !dataset.semanticDiagnostics.isEmpty()) {
                RoutingSemantics.SemanticReport report = new RoutingSemantics.SemanticReport(
                        profile.regionCode,
                        (int) dataset.waysScanned,
                        dataset.turnRestrictions.size(),
                        dataset.semanticDiagnostics);
                Path repDir = cfg.semanticsReportDir != null
                        ? cfg.semanticsReportDir
                        : cfg.outputCardRoot.resolveSibling(cfg.outputCardRoot.getFileName() + ".diagnostics");
                report.writeReports(repDir);
                throw new RoutingSemanticsException(report);
            }

            Files.createDirectories(cfg.outputCardRoot);
            Path dataDir = cfg.outputCardRoot.resolve("Data");
            Path lmoreDir = dataDir.resolve("lmore_data");
            Path minimapDir = dataDir.resolve("minimap");
            Path acDir = dataDir.resolve("ac");
            Files.createDirectories(lmoreDir);
            Files.createDirectories(minimapDir);
            Files.createDirectories(acDir);

            // 1. Package root files
            SyncCardPackager.writeVersionTxt(
                    cfg.outputCardRoot, cfg.region, cfg.subRegion, cfg.version, cfg.mapDate);
            SyncCardPackager.writePartNoAndOptOut(
                    cfg.outputCardRoot, cfg.partNumber, cfg.partRegionLabel);

            int minimapFeatureCount = dataset.minimapFeatures.size();
            int roadSegmentCount = dataset.roadSegments.size();

            // 2. Minimap 12-level pyramid (run before Lmore to avoid overlapping large heap tables)
            long tMinimap = System.nanoTime();
            MinimapCompiler.compileAllLevels(
                    dataset.minimapFeatures, minimapDir, cfg.minimapLeafTarget, cfg.minimapMaxDepth);
            dataset.releaseMinimapFeatures();
            logStage("minimap", tMinimap);

            // 3 & 7. Run POI synthesis concurrently with Lmore
            java.util.concurrent.ExecutorService stagePool = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "card-poi-worker");
                t.setDaemon(true);
                return t;
            });
            LmoreShapesAndIndexBuilder.BuiltLmoreDirectory lmore;
            OsmPoiSynthesizer.SynthesisSummary poiSum;
            try {
                java.util.concurrent.Future<OsmPoiSynthesizer.SynthesisSummary> poiFut = stagePool.submit(() -> {
                    long tPoi = System.nanoTime();
                    OsmPoiSynthesizer.SynthesisSummary sum = OsmPoiSynthesizer.synthesize(
                            dataDir.resolve("tmdb"),
                            profile,
                            dataset.pois,
                            cfg.defaultCountry,
                            cfg.defaultState,
                            cfg.defaultCity,
                            dataset::lookupCity,
                            dataset.minLatE5,
                            dataset.minLonE5,
                            dataset.maxLatE5,
                            dataset.maxLonE5,
                            new OsmPoiSynthesizer.SynthesisOptions(useStreaming));
                    logStage("poi", tPoi);
                    return sum;
                });

                long tLmore = System.nanoTime();
                lmore = LmoreShapesAndIndexBuilder.buildToDirectory(
                        lmoreDir,
                        dataset.roadSegments,
                        dataset.turnRestrictions,
                        dataset.addressPoints,
                        profile,
                        cfg.enableShortcuts);
                logStage("lmore", tLmore);

                poiSum = poiFut.get();
                dataset.releasePois();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted during card compilation", e);
            } catch (java.util.concurrent.ExecutionException e) {
                if (e.getCause() instanceof IOException ioe) {
                    throw ioe;
                }
                throw new IOException("Card compilation stage failed", e.getCause());
            } finally {
                stagePool.shutdownNow();
            }

            // 4. Lmore metadata & adas.binary
            SyncCardPackager.writeAdasAbsent(lmoreDir);
            SyncCardPackager.writeLayerInfoTxt(
                    lmoreDir, cfg.mapDate, lmore.tierCounts(),
                    dataset.minLatE5, dataset.maxLatE5, dataset.minLonE5, dataset.maxLonE5,
                    cfg.region);

            // 5. Support directories (shortcut_weight, traffic_data, repo Images/junction assets)
            SyncCardPackager.writeShortcutWeights(
                    dataDir, profile.regionCode, lmore.ecoWeightsBinary(), lmore.accWeightsBinary());
            SyncCardPackager.writeDynamicSpeedTrafficData(dataDir, profile);
            DonorCardMerger.copyAssetsToDataDir(DonorCardMerger.resolveAssetsRoot(cfg.assetsDir), dataDir);

            // 6. Address Coding Data/ac/ac.bin (multi-state, >253 auto-coarsening, intersections, house points)
            long tAc = System.nanoTime();
            AcCompileResult acRes = compileAc(cfg, profile, dataset, lmore.edgePlacements(), acDir.resolve("ac.bin"), useStreaming);
            dataset.releaseRoadSegments();
            logStage("ac", tAc);

            SyncCardPackager.writeManifestTxt(
                    lmoreDir, cfg.mapDate, profile, true, true, true, acRes.housePoints() > 0);

            // 8. Hash lmore_data LAST so md5manifest.txt matches every generated file
            long tManifest = System.nanoTime();
            SyncCardPackager.writeMd5Manifest(lmoreDir);
            logStage("manifest", tManifest);
            logStage("total", tStart);

            return new CompileSummary(
                    cfg.outputCardRoot,
                    lmore.recordCount(),
                    roadSegmentCount,
                    minimapFeatureCount,
                    acRes.streetCount(),
                    acRes.bytesWritten(),
                    poiSum.poiCount(),
                    acRes.housePoints(),
                    acRes.intersections(),
                    lmore.nonbaseRecordCount());
        }
    }

    private static void logStage(String stage, long startNanos) {
        double secs = (System.nanoTime() - startNanos) / 1_000_000_000.0;
        System.out.printf("[compile] %-10s %.2fs%n", stage, secs);
        System.out.flush();
    }

    private record AcCompileResult(long bytesWritten, int streetCount, int housePoints, int intersections) {}

    private static AcCompileResult compileAc(
            CompileConfig cfg,
            RegionProfile profile,
            OsmInputReader.OsmDataset dataset,
            Map<Integer, LmoreShapesAndIndexBuilder.EdgePlacement> edgePlacements,
            Path acOutPath,
            boolean useStreaming) throws IOException {
        if (useStreaming || dataset.roadSegments.size() > 50_000) {
            return compileAcExternal(cfg, profile, dataset, edgePlacements, acOutPath);
        }
        return compileAcInMemory(cfg, profile, dataset, edgePlacements, acOutPath);
    }

    private static AcCompileResult compileAcExternal(
            CompileConfig cfg,
            RegionProfile profile,
            OsmInputReader.OsmDataset dataset,
            Map<Integer, LmoreShapesAndIndexBuilder.EdgePlacement> edgePlacements,
            Path acOutPath) throws IOException {
        try (ExternalAcAccumulator acc = ExternalAcAccumulator.openTemp("osm-ac-accum-")) {
            int ei = 0;
            for (OsmInputReader.OsmRoadSegment seg : dataset.roadSegments) {
                int idx = ei++;
                String streetName = seg.name() == null ? "" : seg.name().trim();
                if (streetName.isEmpty() || streetName.length() > 120) {
                    continue;
                }
                LmoreShapesAndIndexBuilder.EdgePlacement pl = edgePlacements.get(idx);
                if (pl == null) {
                    continue;
                }
                List<OsmInputReader.FixedPoint> pts = seg.points();
                OsmInputReader.FixedPoint first = pts.get(0);
                OsmInputReader.FixedPoint last = pts.get(pts.size() - 1);
                String country = !seg.country().isEmpty() ? seg.country() : cfg.defaultCountry;
                String state = !seg.state().isEmpty() ? seg.state() : cfg.defaultState;
                String city = !seg.city().isEmpty() ? seg.city() : cfg.defaultCity;
                acc.recordStreetSegment(
                        country,
                        state,
                        city,
                        streetName,
                        first.latE5(),
                        first.lonE5(),
                        seg.startNodeId(),
                        seg.endNodeId(),
                        first.latE5(),
                        first.lonE5(),
                        last.latE5(),
                        last.lonE5(),
                        seg.postcode(),
                        AcBinBuilder.MapRefKey.of(
                                pl.recordIdx(), 0, pl.localNodeOrdinal(), pl.ownedOrdinal(), true, 0));
            }
            for (OsmInputReader.OsmAddressPoint ap : dataset.addressPoints) {
                acc.recordAddressPoint(cfg.defaultCountry, cfg.defaultState, cfg.defaultCity, ap);
                if (!ap.city().isEmpty()) {
                    String resolved = dataset.lookupCity(ap.latE5(), ap.lonE5());
                    if (!resolved.isEmpty() && !resolved.equalsIgnoreCase(ap.city())) {
                        OsmInputReader.OsmAddressPoint geoAp = new OsmInputReader.OsmAddressPoint(
                                ap.osmId(), ap.latE5(), ap.lonE5(), ap.houseNumber(),
                                ap.street(), resolved, ap.state(), ap.postcode(), ap.country());
                        acc.recordAddressPoint(cfg.defaultCountry, cfg.defaultState, resolved, geoAp);
                    }
                }
            }
            AcBinBuilder.BuildConfig acCfg = new AcBinBuilder.BuildConfig(
                    Instant.now().getEpochSecond(),
                    GlobalDictionaryBuilder.createDefaultForRegion(profile.regionCode),
                    AcTrieBuilder.DEFAULT_MAX_PAGE_BYTES);
            int centerLat = (dataset.minLatE5 + dataset.maxLatE5) / 2;
            int centerLon = (dataset.minLonE5 + dataset.maxLonE5) / 2;
            ExternalAcAccumulator.AcResult res = acc.toAcBin(
                    acOutPath,
                    profile,
                    cfg.defaultCountry,
                    cfg.defaultState,
                    cfg.defaultCity,
                    centerLat,
                    centerLon,
                    acCfg);
            return new AcCompileResult(
                    res.bytesWritten(), res.streetCount(), res.housePoints(), res.intersections());
        }
    }

    private static AcCompileResult compileAcInMemory(
            CompileConfig cfg,
            RegionProfile profile,
            OsmInputReader.OsmDataset dataset,
            Map<Integer, LmoreShapesAndIndexBuilder.EdgePlacement> edgePlacements,
            Path acOutPath) throws IOException {
        // Group streets & nodes by (country -> state -> city -> streetName)
        record StreetAccum(
                List<AcBinBuilder.MapRefKey> mapRefs,
                Set<String> zips,
                Set<Long> endpointNodes,
                List<AcBinBuilder.HousePointSpec> houses) {}

        Map<String, Map<String, Map<String, Map<String, StreetAccum>>>> hierarchy = new TreeMap<>();
        Map<String, int[]> cityCentroidSums = new LinkedHashMap<>();
        Map<Long, OsmInputReader.FixedPoint> nodeCoords = new LinkedHashMap<>();
        Map<String, Set<String>> stateZips = new LinkedHashMap<>();

        for (int ei = 0; ei < dataset.roadSegments.size(); ei++) {
            OsmInputReader.OsmRoadSegment seg = dataset.roadSegments.get(ei);
            nodeCoords.putIfAbsent(seg.startNodeId(), seg.points().get(0));
            nodeCoords.putIfAbsent(seg.endNodeId(), seg.points().get(seg.points().size() - 1));

            String streetName = seg.name() == null ? "" : seg.name().trim();
            if (streetName.isEmpty() || streetName.length() > 120) {
                continue;
            }
            String rawCountry = !seg.country().isEmpty() ? seg.country() : cfg.defaultCountry;
            String country = OsmInputReader.normalizeCountryCode(rawCountry);
            if (country.isEmpty()) country = rawCountry;
            String state = !seg.state().isEmpty() ? seg.state() : cfg.defaultState;
            String city = !seg.city().isEmpty() ? seg.city() : cfg.defaultCity;

            LmoreShapesAndIndexBuilder.EdgePlacement pl = edgePlacements.get(ei);
            if (pl == null) continue;

            StreetAccum acc = hierarchy
                    .computeIfAbsent(country, k -> new TreeMap<>())
                    .computeIfAbsent(state, k -> new TreeMap<>())
                    .computeIfAbsent(city, k -> new TreeMap<>())
                    .computeIfAbsent(streetName, k -> new StreetAccum(
                            new ArrayList<>(), new TreeSet<>(), new LinkedHashSet<>(), new ArrayList<>()));
            acc.mapRefs().add(AcBinBuilder.MapRefKey.of(
                    pl.recordIdx(), 0, pl.localNodeOrdinal(), pl.ownedOrdinal(), true, 0));
            acc.endpointNodes().add(seg.startNodeId());
            acc.endpointNodes().add(seg.endNodeId());
            if (!seg.postcode().isEmpty()) {
                acc.zips().add(seg.postcode());
                stateZips.computeIfAbsent(country + "\0" + state + "\0" + city, k -> new TreeSet<>())
                        .add(seg.postcode());
            }
            int[] cs = cityCentroidSums.computeIfAbsent(country + "\0" + state + "\0" + city, c -> new int[3]);
            cs[0] += seg.points().get(0).latE5();
            cs[1] += seg.points().get(0).lonE5();
            cs[2] += 1;
        }

        // Attach OSM address points matched case-insensitively by (country, state, city, street)
        int totalHousePoints = 0;
        for (OsmInputReader.OsmAddressPoint ap : dataset.addressPoints) {
            String city = !ap.city().isEmpty() ? ap.city() : dataset.lookupCity(ap.latE5(), ap.lonE5());
            if (city.isEmpty()) {
                city = cfg.defaultCity;
            }
            String state = !ap.state().isEmpty() ? ap.state() : cfg.defaultState;
            String rawCountry = !ap.country().isEmpty() ? ap.country() : cfg.defaultCountry;
            String country = OsmInputReader.normalizeCountryCode(rawCountry);
            if (country.isEmpty()) country = rawCountry;

            var countryEntry = findEntryIgnoreCase(hierarchy, country);
            var stateEntry = countryEntry != null ? findEntryIgnoreCase(countryEntry.getValue(), state) : null;
            var cityEntry = stateEntry != null ? findEntryIgnoreCase(stateEntry.getValue(), city) : null;
            StreetAccum target = cityEntry != null ? findStreetMatch(cityEntry.getValue(), ap.street()) : null;
            if (target == null && stateEntry != null) {
                String geoCity = dataset.lookupCity(ap.latE5(), ap.lonE5());
                if (!geoCity.isEmpty() && !geoCity.equalsIgnoreCase(city)) {
                    var geoCityEntry = findEntryIgnoreCase(stateEntry.getValue(), geoCity);
                    if (geoCityEntry != null) {
                        cityEntry = geoCityEntry;
                        target = findStreetMatch(geoCityEntry.getValue(), ap.street());
                    }
                }
            }
            if (target != null) {
                target.houses().add(new AcBinBuilder.HousePointSpec(
                        ap.houseNumber(), ap.lonE5(), ap.latE5()));
                if (ap.postcode() != null && !ap.postcode().isEmpty()) {
                    String cityKey = countryEntry.getKey() + "\0" + stateEntry.getKey() + "\0" + cityEntry.getKey();
                    for (String tok : ap.postcode().split(";")) {
                        String z = tok.trim();
                        if (!z.isEmpty()) {
                            target.zips().add(z);
                            stateZips.computeIfAbsent(cityKey, k -> new TreeSet<>()).add(z);
                        }
                    }
                }
                totalHousePoints++;
            }
        }

        if (hierarchy.isEmpty()) {
            StreetAccum fallback = new StreetAccum(
                    List.of(AcBinBuilder.MapRefKey.of(0, 0, 0, 0, true, 0)),
                    Set.of(), Set.of(), List.of());
            hierarchy.computeIfAbsent(cfg.defaultCountry, k -> new TreeMap<>())
                    .computeIfAbsent(cfg.defaultState, k -> new TreeMap<>())
                    .computeIfAbsent(cfg.defaultCity, k -> new TreeMap<>())
                    .put("Unnamed Rd", fallback);
            cityCentroidSums.put(cfg.defaultCountry + "\0" + cfg.defaultState + "\0" + cfg.defaultCity, new int[]{
                    (dataset.minLatE5 + dataset.maxLatE5) / 2,
                    (dataset.minLonE5 + dataset.maxLonE5) / 2, 1});
        }

        int totalStreets = 0;
        int totalIntersections = 0;
        List<AcBinBuilder.CountrySpec> countrySpecs = new ArrayList<>(hierarchy.size());
        List<List<AcBinBuilder.IntersectionPoint>> allStateIntersections = new ArrayList<>();

        for (Map.Entry<String, Map<String, Map<String, Map<String, StreetAccum>>>> countryEnt : hierarchy.entrySet()) {
            String countryIso = countryEnt.getKey();
            List<AcBinBuilder.StateSpec> stateSpecs = new ArrayList<>(countryEnt.getValue().size());

            for (Map.Entry<String, Map<String, Map<String, StreetAccum>>> stateEnt : countryEnt.getValue().entrySet()) {
                String stateName = stateEnt.getKey();
                // Sort cities identically to AcBinBuilder (case-insensitive alphabetical) so streetId ordinals match
                List<String> sortedCityNames = new ArrayList<>(stateEnt.getValue().keySet());
                sortedCityNames.sort(Comparator.comparing(s -> s.toUpperCase(Locale.ROOT)));

                List<AcBinBuilder.CitySpec> citySpecs = new ArrayList<>(sortedCityNames.size());
                Map<Long, List<Integer>> nodeToStreetIds = new LinkedHashMap<>();
                int streetOrdinalCursor = 0;
                int clusterKey = 0;

                for (String cityName : sortedCityNames) {
                    Map<String, StreetAccum> streetMap = stateEnt.getValue().get(cityName);
                    List<AcBinBuilder.StreetSpec> streetSpecs = new ArrayList<>(streetMap.size());
                    for (Map.Entry<String, StreetAccum> stEnt : streetMap.entrySet()) {
                        StreetAccum sa = stEnt.getValue();
                        int streetId = streetOrdinalCursor++;
                        for (long nid : sa.endpointNodes()) {
                            nodeToStreetIds.computeIfAbsent(nid, k -> new ArrayList<>()).add(streetId);
                        }
                        streetSpecs.add(new AcBinBuilder.StreetSpec(
                                stEnt.getKey(),
                                List.of(),
                                new ArrayList<>(sa.zips()),
                                sa.mapRefs(),
                                sa.houses()));
                        totalStreets++;
                    }
                    int[] cs = cityCentroidSums.get(countryIso + "\0" + stateName + "\0" + cityName);
                    int cLat = cs != null && cs[2] > 0 ? cs[0] / cs[2] : (dataset.minLatE5 + dataset.maxLatE5) / 2;
                    int cLon = cs != null && cs[2] > 0 ? cs[1] / cs[2] : (dataset.minLonE5 + dataset.maxLonE5) / 2;
                    Set<String> cZips = stateZips.getOrDefault(countryIso + "\0" + stateName + "\0" + cityName, Set.of());
                    citySpecs.add(new AcBinBuilder.CitySpec(
                            cityName, cLat, cLon, clusterKey++, streetSpecs, new ArrayList<>(cZips)));
                }

                List<AcBinBuilder.IntersectionPoint> intersections = new ArrayList<>();
                for (Map.Entry<Long, List<Integer>> ne : nodeToStreetIds.entrySet()) {
                    if (ne.getValue().size() >= 2) {
                        OsmInputReader.FixedPoint fp = nodeCoords.get(ne.getKey());
                        if (fp != null) {
                            intersections.add(new AcBinBuilder.IntersectionPoint(
                                    fp.latE5(), fp.lonE5(), ne.getValue()));
                        }
                    }
                }
                totalIntersections += intersections.size();
                allStateIntersections.add(intersections);
                stateSpecs.add(new AcBinBuilder.StateSpec(stateName, citySpecs));
            }
            countrySpecs.add(new AcBinBuilder.CountrySpec(countryIso, countryDisplayName(countryIso), stateSpecs));
        }

        AcBinBuilder.BuildConfig acCfg = new AcBinBuilder.BuildConfig(
                Instant.now().getEpochSecond(),
                GlobalDictionaryBuilder.createDefaultForRegion(profile.regionCode),
                AcTrieBuilder.DEFAULT_MAX_PAGE_BYTES);
        long acBytesWritten = AcBinBuilder.buildToFile(
                acOutPath, countrySpecs, allStateIntersections, acCfg);
        return new AcCompileResult(acBytesWritten, totalStreets, totalHousePoints, totalIntersections);
    }

    private static <T> T findStreetMatch(Map<String, T> map, String streetName) {
        T exact = findIgnoreCase(map, streetName);
        if (exact != null) return exact;
        String targetCanon = ExternalAcAccumulator.canonicalStreetKey(streetName);
        if (targetCanon.isEmpty()) return null;
        for (Map.Entry<String, T> e : map.entrySet()) {
            if (ExternalAcAccumulator.canonicalStreetKey(e.getKey()).equals(targetCanon)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static <T> T findIgnoreCase(Map<String, T> map, String target) {
        Map.Entry<String, T> entry = findEntryIgnoreCase(map, target);
        return entry != null ? entry.getValue() : null;
    }

    private static <T> Map.Entry<String, T> findEntryIgnoreCase(Map<String, T> map, String target) {
        T exact = map.get(target);
        if (exact != null) return Map.entry(target, exact);
        String up = target.toUpperCase(Locale.ROOT);
        for (Map.Entry<String, T> e : map.entrySet()) {
            if (e.getKey().toUpperCase(Locale.ROOT).equals(up)) {
                return e;
            }
        }
        return null;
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
}
