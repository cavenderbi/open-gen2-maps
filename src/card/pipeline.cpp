#include "osm2sync/packager.hpp"
#include "osm2sync/ac_compiler.hpp"
#include "osm2sync/lmore_compiler.hpp"
#include "osm2sync/minimap_compiler.hpp"
#include "osm2sync/osm_reader.hpp"
#include "osm2sync/poi_compiler.hpp"

#include <chrono>
#include <cstdio>
#include <filesystem>
#include <fstream>
#include <string>
#include <vector>
#if defined(__GLIBC__)
#include <malloc.h>
#endif

namespace osm2sync {
namespace {

namespace fs = std::filesystem;

struct ProcMemStats {
    std::string rss = "n/a";
    std::string hwm = "n/a";
};

std::string trim_leading_ws(const std::string& line, std::size_t pos) {
    while (pos < line.size() && (line[pos] == ' ' || line[pos] == '\t')) {
        ++pos;
    }
    return line.substr(pos);
}

ProcMemStats read_proc_mem() {
    ProcMemStats stats;
    std::ifstream is("/proc/self/status");
    std::string line;
    bool found_rss = false;
    bool found_hwm = false;
    while (std::getline(is, line)) {
        if (!found_rss && line.rfind("VmRSS:", 0) == 0) {
            stats.rss = trim_leading_ws(line, 6);
            found_rss = true;
        } else if (!found_hwm && line.rfind("VmHWM:", 0) == 0) {
            stats.hwm = trim_leading_ws(line, 6);
            found_hwm = true;
        }
        if (found_rss && found_hwm) {
            break;
        }
    }
    return stats;
}

void log_stage(const char* stage, std::chrono::steady_clock::time_point start) {
    auto now = std::chrono::steady_clock::now();
    double secs = std::chrono::duration<double>(now - start).count();
#if defined(__GLIBC__)
    ::malloc_trim(0);
#endif
    ProcMemStats mem = read_proc_mem();
    std::printf("[compile] %-10s %6.2fs  VmRSS: %s  VmHWM: %s\n",
                stage, secs, mem.rss.c_str(), mem.hwm.c_str());
    std::fflush(stdout);
}

void remove_bucket_files(const OsmReader::Result& osm_data, bool roads, bool addrs, bool pois, bool minimaps) {
    std::error_code ec;
    for (int b = 0; b < osm_data.summary.num_buckets; ++b) {
        if (roads) fs::remove(osm_data.road_bucket_path(b), ec);
        if (addrs) fs::remove(osm_data.addr_bucket_path(b), ec);
        if (pois) fs::remove(osm_data.poi_bucket_path(b), ec);
        if (minimaps) fs::remove(osm_data.minimap_bucket_path(b), ec);
    }
}

void cleanup_work_files(const OsmReader::Result& osm_data, const LmoreCompiler::Result& lmore_res) {
    std::error_code ec;
    if (!lmore_res.placements_file.empty()) {
        fs::remove(lmore_res.placements_file, ec);
    }
    remove_bucket_files(osm_data, true, true, true, true);
}

} // namespace

CompileSummary CardPipeline::compile(const CompileConfig& cfg) {
    auto t_start = std::chrono::steady_clock::now();
    RegionProfile profile = RegionProfile::from_strings(cfg.region, cfg.sub_region);

    // 1. OSM PBF read
    auto t_osm = std::chrono::steady_clock::now();
    OsmReader::Result osm_data = OsmReader::read_pbf(cfg, profile);
    log_stage("osm-read", t_osm);

    // 2. Create card directory structure & root metadata
    fs::path card_root(cfg.output_card_root);
    fs::path data_dir = card_root / "Data";
    fs::path lmore_dir = data_dir / "lmore_data";
    fs::path minimap_dir = data_dir / "minimap";
    fs::path tmdb_dir = data_dir / "tmdb";
    fs::path ac_dir = data_dir / "ac";

    fs::create_directories(lmore_dir);
    fs::create_directories(minimap_dir);
    fs::create_directories(tmdb_dir);
    fs::create_directories(ac_dir);

    Packager::write_version_txt(card_root.string(), cfg.region, cfg.sub_region, cfg.version);
    Packager::write_part_no_and_opt_out(card_root.string(), cfg.part_number, cfg.part_region_label);
    Packager::write_licenses_txt(
        card_root.string(), !cfg.address_files.empty(), !cfg.places_files.empty());

    // 3. Minimap pyramid
    auto t_minimap = std::chrono::steady_clock::now();
    MinimapCompiler::compile_all_levels(
        osm_data, minimap_dir.string(), cfg.minimap_leaf_target, cfg.minimap_max_depth, cfg.threads);
    remove_bucket_files(osm_data, false, false, false, true);
    log_stage("minimap", t_minimap);

    // 4. POI / TMDB
    auto t_poi = std::chrono::steady_clock::now();
    PoiCompiler::Summary poi_sum = PoiCompiler::compile(osm_data, tmdb_dir.string(), profile, cfg);
    remove_bucket_files(osm_data, false, false, true, false);
    log_stage("poi", t_poi);

    // 5. LMORE & 5-level CH
    auto t_lmore = std::chrono::steady_clock::now();
    LmoreCompiler::Result lmore_res = LmoreCompiler::build_to_directory(
        osm_data, lmore_dir.string(), profile, cfg);
    std::vector<TurnRestriction>().swap(osm_data.turn_restrictions);
    log_stage("lmore", t_lmore);

    Packager::write_adas_absent(lmore_dir.string());
    Packager::write_layer_info_txt(
        lmore_dir.string(), cfg.map_date, lmore_res.tier_counts,
        osm_data.summary.min_lat_e5, osm_data.summary.max_lat_e5,
        osm_data.summary.min_lon_e5, osm_data.summary.max_lon_e5,
        cfg.region);

    Packager::write_shortcut_weights(
        data_dir.string(), profile.region_code,
        lmore_res.eco_weights_binary, lmore_res.acc_weights_binary);
    Packager::write_dynamic_speed_traffic_data(data_dir.string(), profile);
    Packager::copy_assets_to_data_dir(cfg.assets_dir, data_dir.string());

    // 6. Address Coding (Data/ac/ac.bin)
    auto t_ac = std::chrono::steady_clock::now();
    AcCompiler::Result ac_res = AcCompiler::compile(
        osm_data, lmore_res, (ac_dir / "ac.bin").string(), profile, cfg);
    cleanup_work_files(osm_data, lmore_res);
    log_stage("ac", t_ac);

    Packager::write_manifest_txt(
        lmore_dir.string(), cfg.map_date, profile,
        true, true, true, ac_res.house_points > 0 || lmore_res.house_range_count > 0);

    // 7. Hash lmore_data LAST so md5manifest.txt matches every generated file
    auto t_manifest = std::chrono::steady_clock::now();
    Packager::write_md5_manifest(lmore_dir.string());
    log_stage("manifest", t_manifest);

    // Clean up temporary spill / placement work files
    cleanup_work_files(osm_data, lmore_res);

    log_stage("total", t_start);

    CompileSummary summary;
    summary.output_card_root = cfg.output_card_root;
    summary.second_index_records = lmore_res.record_count;
    summary.road_segments = static_cast<std::uint32_t>(osm_data.summary.road_segments);
    summary.minimap_features = static_cast<std::uint32_t>(osm_data.summary.minimap_features);
    summary.ac_streets = ac_res.street_count;
    summary.ac_bytes = ac_res.bytes_written;
    summary.poi_count = poi_sum.poi_count;
    summary.address_points = osm_data.summary.address_points;
    summary.house_points = ac_res.house_points;
    summary.intersections = ac_res.intersections;
    summary.nonbase_shards = lmore_res.nonbase_record_count;
    return summary;
}

} // namespace osm2sync
