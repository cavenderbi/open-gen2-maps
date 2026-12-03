package org.opensyncmaps.compiler.cli;

import java.nio.file.Files;
import java.nio.file.Path;
import org.opensyncmaps.compiler.card.CardCompilerPipeline;
import org.opensyncmaps.compiler.card.DonorCardMerger;
import org.opensyncmaps.compiler.card.SyncCardPackager;
import org.opensyncmaps.compiler.osm.GeoJsonRegion;
import org.opensyncmaps.compiler.osm.InMemoryNodeStore;
import org.opensyncmaps.compiler.osm.NodeCoordStore;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.osm.RocksDbNodeStore;
import org.opensyncmaps.compiler.poi.PoiInspector;
import org.opensyncmaps.compiler.routing.RoutingSemantics;

/**
 * Unified command-line interface for compiling OSM extracts, merging donor SD cards,
 * generating {@code SdCard.key}, auditing routing semantics, and inspecting POI indexes.
 */
public final class OpenSyncMapsCli {
    private OpenSyncMapsCli() {}

    public static void main(String[] args) throws Exception {
        int code = run(args);
        if (code != 0) {
            System.exit(code);
        }
    }

    public static int run(String[] args) throws Exception {
        if (args.length == 0 || "--help".equals(args[0]) || "-h".equals(args[0])) {
            printUsage();
            return args.length == 0 ? 2 : 0;
        }
        return switch (args[0]) {
            case "compile" -> runCompile(args);
            case "merge" -> runMerge(args);
            case "gen-key" -> runGenKey(args);
            case "inspect-poi" -> runInspectPoi(args);
            case "semantics-check" -> runSemanticsCheck(args);
            default -> {
                System.err.println("Unknown command: " + args[0]);
                printUsage();
                yield 2;
            }
        };
    }

    private static int runCompile(String[] args) throws Exception {
        CardCompilerPipeline.CompileConfig cfg = new CardCompilerPipeline.CompileConfig();
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--osm" -> cfg.osmInput = Path.of(requireVal(args, ++i, "--osm"));
                case "--out" -> cfg.outputCardRoot = Path.of(requireVal(args, ++i, "--out"));
                case "--assets" -> cfg.assetsDir = Path.of(requireVal(args, ++i, "--assets"));
                case "--clip" -> cfg.clipGeoJson = Path.of(requireVal(args, ++i, "--clip"));
                case "--region" -> cfg.region = requireVal(args, ++i, "--region");
                case "--subregion" -> cfg.subRegion = requireVal(args, ++i, "--subregion");
                case "--version" -> cfg.version = requireVal(args, ++i, "--version");
                case "--date" -> cfg.mapDate = requireVal(args, ++i, "--date");
                case "--country" -> cfg.defaultCountry = requireVal(args, ++i, "--country");
                case "--state" -> cfg.defaultState = requireVal(args, ++i, "--state");
                case "--county" -> cfg.defaultCounty = requireVal(args, ++i, "--county");
                case "--city" -> cfg.defaultCity = requireVal(args, ++i, "--city");
                case "--psn" -> cfg.sdCardPsn = Long.parseUnsignedLong(stripHex(requireVal(args, ++i, "--psn")), 16);
                case "--rocksdb" -> cfg.useRocksDb = true;
                case "--streaming" -> cfg.streaming = true;
                case "--no-shortcuts" -> cfg.enableShortcuts = false;
                case "--strict-routing" -> cfg.strictRoutingSemantics = true;
                case "--report-dir" -> cfg.semanticsReportDir = Path.of(requireVal(args, ++i, "--report-dir"));
                case "--minimap-leaf-target" -> cfg.minimapLeafTarget = Integer.parseInt(requireVal(args, ++i, "--minimap-leaf-target"));
                case "--minimap-max-depth" -> cfg.minimapMaxDepth = Integer.parseInt(requireVal(args, ++i, "--minimap-max-depth"));
                default -> {
                    System.err.println("Unknown compile option: " + args[i]);
                    return 2;
                }
            }
        }
        if (cfg.osmInput == null || cfg.outputCardRoot == null) {
            System.err.println("compile requires --osm <file> and --out <dir>");
            return 2;
        }
        try {
            CardCompilerPipeline.CompileSummary sum = CardCompilerPipeline.compile(cfg);
            System.out.printf(
                    "Compiled %s: lmoreRecords=%d (nonbase=%d), roads=%d, minimapFeatures=%d, acStreets=%d (%d B, %d houses, %d intersections), pois=%d%n",
                    sum.outputCardRoot(), sum.secondIndexRecords(), sum.nonbaseShards(), sum.roadSegments(),
                    sum.minimapFeatures(), sum.acStreets(), sum.acBytes(), sum.housePoints(),
                    sum.intersections(), sum.poiCount());
            return 0;
        } catch (CardCompilerPipeline.RoutingSemanticsException ex) {
            System.err.println(ex.getMessage());
            return 1;
        }
    }

    private static int runMerge(String[] args) throws Exception {
        DonorCardMerger.MergeOptions opts = new DonorCardMerger.MergeOptions();
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--donor" -> opts.donorRoot = Path.of(requireVal(args, ++i, "--donor"));
                case "--compiled" -> opts.compiledRoot = Path.of(requireVal(args, ++i, "--compiled"));
                case "--target" -> opts.targetRoot = Path.of(requireVal(args, ++i, "--target"));
                case "--psn" -> opts.targetCidSerial = Long.parseUnsignedLong(stripHex(requireVal(args, ++i, "--psn")), 16);
                case "--assets" -> opts.assetsRoot = Path.of(requireVal(args, ++i, "--assets"));
                case "--keep-compiled-ac" -> opts.keepCompiledAc = true;
                case "--keep-compiled-poi" -> opts.keepCompiledPoi = true;
                case "--keep-donor-assets" -> opts.keepDonorAssets = true;
                default -> {
                    System.err.println("Unknown merge option: " + args[i]);
                    return 2;
                }
            }
        }
        if (opts.donorRoot == null || opts.compiledRoot == null || opts.targetRoot == null || opts.targetCidSerial == 0) {
            System.err.println("merge requires --donor, --compiled, --target, and --psn <hex_u32>");
            return 2;
        }
        DonorCardMerger.MergeResult res = DonorCardMerger.merge(opts);
        System.out.printf("Merged card at %s (donor=%d, compiled=%d, PSN=0x%08X)%n",
                opts.targetRoot, res.copiedFromDonor().size(), res.copiedFromCompiled().size(),
                res.generatedSdCardKeyForCidSerial());
        return 0;
    }

    private static int runGenKey(String[] args) throws Exception {
        long psn = 0;
        Path out = Path.of("SdCard.key");
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--psn" -> psn = Long.parseUnsignedLong(stripHex(requireVal(args, ++i, "--psn")), 16);
                case "--out" -> out = Path.of(requireVal(args, ++i, "--out"));
                default -> {
                    System.err.println("Unknown gen-key option: " + args[i]);
                    return 2;
                }
            }
        }
        if (psn == 0) {
            System.err.println("gen-key requires --psn <hex_u32>");
            return 2;
        }
        byte[] key = SyncCardPackager.generateSdCardKey(psn);
        if (out.getParent() != null) {
            Files.createDirectories(out.getParent());
        }
        Files.write(out, key);
        System.out.printf("Wrote %s (%d bytes) for PSN 0x%08X%n", out, key.length, psn);
        return 0;
    }

    private static int runInspectPoi(String[] args) throws Exception {
        Path tmdbDir = null;
        String state = "NC";
        int category = -1;
        String lang = "ENG";
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--tmdb" -> tmdbDir = Path.of(requireVal(args, ++i, "--tmdb"));
                case "--state" -> state = requireVal(args, ++i, "--state");
                case "--category" -> category = Integer.parseInt(requireVal(args, ++i, "--category"));
                case "--lang" -> lang = requireVal(args, ++i, "--lang");
                default -> {
                    System.err.println("Unknown inspect-poi option: " + args[i]);
                    return 2;
                }
            }
        }
        if (tmdbDir == null || category < 0) {
            System.err.println("inspect-poi requires --tmdb <dir> --category <id> [--state <code>]");
            return 2;
        }
        System.out.println(PoiInspector.inspectInstateCategory(tmdbDir, state, category, lang).toJson());
        return 0;
    }

    private static int runSemanticsCheck(String[] args) throws Exception {
        Path osm = null;
        Path clip = null;
        String region = "NA";
        Path reportDir = null;
        boolean useRocksDb = false;
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--osm" -> osm = Path.of(requireVal(args, ++i, "--osm"));
                case "--clip" -> clip = Path.of(requireVal(args, ++i, "--clip"));
                case "--region" -> region = requireVal(args, ++i, "--region");
                case "--report-dir" -> reportDir = Path.of(requireVal(args, ++i, "--report-dir"));
                case "--rocksdb" -> useRocksDb = true;
                default -> {
                    System.err.println("Unknown semantics-check option: " + args[i]);
                    return 2;
                }
            }
        }
        if (osm == null) {
            System.err.println("semantics-check requires --osm <file>");
            return 2;
        }
        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options opts = new OsmInputReader.Options();
        opts.clipRegion = clip != null ? GeoJsonRegion.loadPreparedE5(clip) : null;
        opts.collectMinimapFeatures = false;
        opts.collectPois = false;
        opts.collectAddressPoints = false;
        opts.routingPolicy = RoutingSemantics.Policy.strict();
        OsmInputReader.OsmDataset ds;
        try (NodeCoordStore store = useRocksDb
                ? RocksDbNodeStore.openTemp("osm-sem-nodes-")
                : new InMemoryNodeStore(1 << 20)) {
            ds = reader.read(osm, store, opts);
        }
        RoutingSemantics.SemanticReport report = new RoutingSemantics.SemanticReport(
                region, (int) ds.waysScanned, ds.turnRestrictions.size(), ds.semanticDiagnostics);
        if (reportDir != null) {
            report.writeReports(reportDir);
        }
        System.out.print(report.summary(25));
        return report.passed() ? 0 : 1;
    }

    private static String requireVal(String[] args, int idx, String flag) {
        if (idx >= args.length) {
            throw new IllegalArgumentException("Missing value after " + flag);
        }
        return args[idx];
    }

    private static String stripHex(String s) {
        return s.startsWith("0x") || s.startsWith("0X") ? s.substring(2) : s;
    }

    private static void printUsage() {
        System.out.println("""
                open-gen2-maps Java compiler CLI
                Usage:
                  compile         --osm <file> --out <dir> [--assets <dir>] [--clip <geojson>] [--region NA|EU|ANZ] [--psn <hex>] [--rocksdb] [--streaming] [--no-shortcuts] [--strict-routing]
                  merge           --donor <dir> --compiled <dir> --target <dir> --psn <hex> [--assets <dir>] [--keep-compiled-ac] [--keep-compiled-poi] [--keep-donor-assets]
                  gen-key         --psn <hex> [--out SdCard.key]
                  inspect-poi     --tmdb <dir> --category <id> [--state NC] [--lang ENG]
                  semantics-check --osm <file> [--clip <geojson>] [--region NA] [--report-dir <dir>] [--rocksdb]
                """);
    }
}
