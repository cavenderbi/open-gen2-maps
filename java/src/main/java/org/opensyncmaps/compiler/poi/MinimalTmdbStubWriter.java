package org.opensyncmaps.compiler.poi;

import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.card.SyncCardPackager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Generates zero-donor, boot-valid {@code Data/tmdb/} startup stubs covering every file
 * opened by {@code NavMapPluginMyGlobal.dll} during POI service initialization.
 */
public final class MinimalTmdbStubWriter {
    public static final List<String> LOCALE_DIRS = List.of("ENG", "FRE", "LLT", "SPA");

    private MinimalTmdbStubWriter() {}

    public static void writeEmptyBootValidTmdbDir(
            Path tmdbDir,
            String stateCode,
            int minLatE5,
            int minLonE5,
            int maxLatE5,
            int maxLonE5) throws IOException {
        writeEmptyBootValidTmdbDir(
                tmdbDir, RegionProfile.NAUC, RegionProfile.NAUC.defaultCountryIso,
                stateCode, minLatE5, minLonE5, maxLatE5, maxLonE5);
    }

    public static void writeEmptyBootValidTmdbDir(
            Path tmdbDir,
            RegionProfile regionProfile,
            String countryCode,
            String stateCode,
            int minLatE5,
            int minLonE5,
            int maxLatE5,
            int maxLonE5) throws IOException {
        Files.createDirectories(tmdbDir);
        PoiDictAndTreeBuilder.writeMinimalTmdbConfigStubs(tmdbDir, regionProfile);

        PoiDictAndTreeBuilder.BuiltDict dict = PoiDictAndTreeBuilder.buildPoiDict(List.of());
        Files.write(tmdbDir.resolve(regionProfile.poiDictFileName()), dict.bytes());

        byte[] treeBytes = PoiDictAndTreeBuilder.buildCategoryTree(PoiCategoryCatalog.STANDARD_CATEGORIES, regionProfile);
        Files.write(tmdbDir.resolve(regionProfile.categoryTreeFileName()), treeBytes);

        int sM = minLatE5 * 10;
        int wM = minLonE5 * 10;
        int nM = maxLatE5 * 10;
        int eM = maxLonE5 * 10;

        TmdbContainerAndMasterBuilder.BuiltMasterResult master =
                TmdbContainerAndMasterBuilder.buildMasterPfTmdb(
                        regionProfile, countryCode, stateCode, sM, wM, nM, eM, List.of());
        Files.write(tmdbDir.resolve(regionProfile.masterTmdbFileName()), master.tmdbBytes());

        String instateEntry = regionProfile.instateSpellerFileName();
        String nearbyEntry = regionProfile.nearbySpellerFileName();
        String phoneEntry = regionProfile.phoneSpellerFileName();

        byte[] instateBytes = PoiSpellerIndexBuilder.buildInstateSpeller(
                instateEntry,
                List.of(new PoiSpellerIndexBuilder.InstateStateGroup(
                        countryCode, regionProfile.literalLang, stateCode, List.of())));
        Files.write(tmdbDir.resolve(regionProfile.instateSpellerFileName()), instateBytes);

        List<PoiSpellerIndexBuilder.SpellerPosting> stubPosting = List.of(
                new PoiSpellerIndexBuilder.SpellerPosting(dict.encodeUpper("DEFAULT"), 0, wM, sM));
        PoiSpellerIndexBuilder.BuiltNearbyIndex nearby =
                PoiSpellerIndexBuilder.buildNearbySpeller(nearbyEntry, stubPosting);
        Files.write(tmdbDir.resolve(regionProfile.nearbySpellerFileName()), nearby.fileBytes());

        byte[] phoneBytes = PoiSpellerIndexBuilder.buildPhoneSpeller(phoneEntry, stubPosting);
        Files.write(tmdbDir.resolve(regionProfile.phoneSpellerFileName()), phoneBytes);

        for (String lang : regionProfile.localeDirs) {
            Path ldir = tmdbDir.resolve(lang);
            Files.createDirectories(ldir);
            byte[] piBytes = TmdbContainerAndMasterBuilder.buildLocalePiTmdb(
                    lang, 0, sM, wM, nM, eM, nearby.rootOffset(), nearby.rootLength());
            Files.write(ldir.resolve("0.tmdb"), piBytes);
        }
        SyncCardPackager.writeMd5Manifest(tmdbDir);
    }
}
