#include "osm2sync/osm_reader.hpp"
#include "osm2sync/packager.hpp"
#include "osm2sync/types.hpp"

#include <cstdlib>
#include <exception>
#include <iostream>
#include <string>

namespace {

void print_usage(const char* prog) {
    std::cerr << "Usage: " << prog << " --input <pbf> --output <card_dir> [options]\n"
              << "Options:\n"
              << "  --input <pbf>              Input OSM .osm.pbf file (required)\n"
              << "  --output <card_dir>        Output SYNC 2 SD card root directory (required)\n"
              << "  --assets <assets_dir>      Assets directory containing Images/ and junction/\n"
              << "  --region <NA|EU|ANZ>       Region code (default: NA)\n"
              << "  --subregion <NA_UC|EU|ANZ> Subregion code (default: NA_UC)\n"
              << "  --work-dir <dir>           Temporary spill directory (default: /tmp/osm2sync-work)\n"
              << "  --threads <N>              Worker thread count (default: 6)\n"
              << "  --default-country <iso>    Fallback ISO-3 country code (default: none)\n"
              << "  --default-state <name>     Fallback state/province name (default: none)\n"
              << "  --default-county <name>    Fallback county name (default: none)\n"
              << "  --default-city <name>      Fallback city name (default: none)\n"
              << "  --clip <geojson>           Optional GeoJSON polygon clip file\n"
              << "  --bounds <file>            Pre-closed admin boundaries (.bounds or .osm.pbf)\n"
              << "  --addresses <path>         Supplementary OpenAddresses CSV/GeoJSON file or directory (repeatable)\n"
              << "  --places <geojson>         Supplementary Overture/GeoJSON Places file or directory (repeatable)\n"
              << "  --build-bounds <pbf> <out> Extract closed boundaries from .osm.pbf to .bounds\n"
              << "  --version <ver>            Card version string (default: OSM1)\n"
              << "  --map-date <YYYYMMDD>      Map date string (default: 20261209)\n"
              << "  --part-number <pn>         Part number string\n"
              << "  --part-region <label>      Part region label\n"
              << "  --no-shortcuts             Disable CH shortcut generation\n"
              << "  --ac-house-points          Emit Group 13 house points in ac.bin (K8-style)\n"
              << "  -h, --help                 Show this help message\n";
}

} // namespace

int main(int argc, char** argv) {
    osm2sync::CompileConfig cfg;

    for (int i = 1; i < argc; ++i) {
        std::string arg = argv[i];
        auto need_val = [&](const std::string& flag) -> std::string {
            if (i + 1 >= argc) {
                std::cerr << "Missing value for " << flag << "\n";
                std::exit(1);
            }
            return argv[++i];
        };

        if (arg == "-h" || arg == "--help") {
            print_usage(argv[0]);
            return 0;
        } else if (arg == "--input") {
            cfg.osm_input = need_val(arg);
        } else if (arg == "--output") {
            cfg.output_card_root = need_val(arg);
        } else if (arg == "--assets") {
            cfg.assets_dir = need_val(arg);
        } else if (arg == "--region") {
            cfg.region = need_val(arg);
        } else if (arg == "--subregion") {
            cfg.sub_region = need_val(arg);
        } else if (arg == "--work-dir") {
            cfg.work_dir = need_val(arg);
        } else if (arg == "--threads") {
            cfg.threads = std::max(1, std::atoi(need_val(arg).c_str()));
        } else if (arg == "--default-country") {
            cfg.default_country = need_val(arg);
        } else if (arg == "--default-state") {
            cfg.default_state = need_val(arg);
        } else if (arg == "--default-county") {
            cfg.default_county = need_val(arg);
        } else if (arg == "--default-city") {
            cfg.default_city = need_val(arg);
        } else if (arg == "--clip") {
            cfg.clip_geojson = need_val(arg);
        } else if (arg == "--bounds") {
            cfg.bounds_file = need_val(arg);
        } else if (arg == "--addresses") {
            cfg.address_files.push_back(need_val(arg));
        } else if (arg == "--places") {
            cfg.places_files.push_back(need_val(arg));
        } else if (arg == "--build-bounds") {
            std::string in_pbf = need_val(arg);
            std::string out_bounds = need_val(arg);
            if (!osm2sync::OsmReader::build_bounds(in_pbf, out_bounds)) {
                std::cerr << "Failed to build bounds from: " << in_pbf << "\n";
                return 1;
            }
            return 0;
        } else if (arg == "--version") {
            cfg.version = need_val(arg);
        } else if (arg == "--map-date") {
            cfg.map_date = need_val(arg);
        } else if (arg == "--part-number") {
            cfg.part_number = need_val(arg);
        } else if (arg == "--part-region") {
            cfg.part_region_label = need_val(arg);
        } else if (arg == "--no-shortcuts") {
            cfg.enable_shortcuts = false;
        } else if (arg == "--ac-house-points") {
            cfg.ac_emit_house_points = true;
        } else {
            std::cerr << "Unknown option: " << arg << "\n";
            print_usage(argv[0]);
            return 1;
        }
    }

    if (cfg.osm_input.empty() || cfg.output_card_root.empty()) {
        std::cerr << "Error: --input and --output are required.\n";
        print_usage(argv[0]);
        return 1;
    }

    try {
        osm2sync::CompileSummary sum = osm2sync::CardPipeline::compile(cfg);
        std::cout << "Compiled SYNC 2 card to: " << sum.output_card_root << "\n"
                  << "  Road segments:   " << sum.road_segments << "\n"
                  << "  Second-index:    " << sum.second_index_records
                  << " (non-base: " << sum.nonbase_shards << ")\n"
                  << "  Minimap feats:   " << sum.minimap_features << "\n"
                  << "  POIs:            " << sum.poi_count << "\n"
                  << "  AC streets:      " << sum.ac_streets
                  << " (" << sum.ac_bytes << " bytes)\n"
                  << "  Address points:  " << sum.address_points << "\n"
                  << "  House points:    " << sum.house_points << "\n"
                  << "  Intersections:   " << sum.intersections << "\n";
        return 0;
    } catch (const std::exception& ex) {
        std::cerr << "Compilation failed: " << ex.what() << "\n";
        return 1;
    }
}
