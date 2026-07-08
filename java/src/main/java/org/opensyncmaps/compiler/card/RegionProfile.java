package org.opensyncmaps.compiler.card;

import java.util.List;
import java.util.Locale;

/**
 * Target SYNC 2 geographic dialect governing POI TMDB descriptor tables, speller filenames,
 * localized category labels, {@code common_data.binary} time rules, and {@code manifest.txt}.
 */
public enum RegionProfile {
    NAUC("NA", "NA_UC", "nauc", 14, "ENG", "ENU", "USA", List.of("ENG", "FRE", "LLT", "SPA")),
    EU("EU", "EU", "eu", 12, "ENG", "ENG", "GBR", List.of("ENG", "FRE", "GER", "ITA", "LLT", "SPA")),
    ANZ("ANZ", "ANZ", "anz", 11, "ENG", "ENG", "AUS", List.of("ANZ", "ENG", "LLT"));

    public final String regionCode;
    public final String defaultSubRegion;
    public final String tmdbSuffix;
    public final int poiAttributeCount;
    public final String literalLang;
    public final String vocalLang;
    public final String defaultCountryIso;
    public final List<String> localeDirs;

    RegionProfile(
            String regionCode,
            String defaultSubRegion,
            String tmdbSuffix,
            int poiAttributeCount,
            String literalLang,
            String vocalLang,
            String defaultCountryIso,
            List<String> localeDirs) {
        this.regionCode = regionCode;
        this.defaultSubRegion = defaultSubRegion;
        this.tmdbSuffix = tmdbSuffix;
        this.poiAttributeCount = poiAttributeCount;
        this.literalLang = literalLang;
        this.vocalLang = vocalLang;
        this.defaultCountryIso = defaultCountryIso;
        this.localeDirs = localeDirs;
    }

    public static RegionProfile fromRegionStrings(String region, String subRegion) {
        String r = region == null ? "" : region.trim().toUpperCase(Locale.ROOT);
        String s = subRegion == null ? "" : subRegion.trim().toUpperCase(Locale.ROOT);
        if (r.equals("EU") || s.startsWith("EU")) {
            return EU;
        }
        if (r.equals("ANZ") || r.equals("AU") || r.equals("NZ") || s.startsWith("ANZ")) {
            return ANZ;
        }
        return NAUC;
    }

    public String poiDictFileName() {
        return "poi_" + tmdbSuffix + ".dict";
    }

    public String categoryTreeFileName() {
        return "category_tree_wolverine_" + tmdbSuffix + ".map";
    }

    public String masterTmdbFileName() {
        return "poi_data_" + tmdbSuffix + ".tmdb";
    }

    public String instateSpellerFileName() {
        return "poi_in_state_speller_" + tmdbSuffix + ".index";
    }

    public String nearbySpellerFileName() {
        return "poi_near_by_speller_" + tmdbSuffix + ".index";
    }

    public String phoneSpellerFileName() {
        return "poi_phone_name_speller_" + tmdbSuffix + ".index";
    }
}
