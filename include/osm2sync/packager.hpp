#pragma once

#include "osm2sync/lmore_compiler.hpp"
#include "osm2sync/types.hpp"
#include <array>
#include <cstdint>
#include <string>
#include <vector>

namespace osm2sync {

class Packager {
public:
    static void write_version_txt(const std::string& card_root, const std::string& region,
                                  const std::string& sub_region, const std::string& version);
    static void write_part_no_and_opt_out(const std::string& card_root, const std::string& part_number,
                                          const std::string& part_region_label);
    static void write_licenses_txt(const std::string& card_root, bool has_addresses, bool has_places);
    static void write_adas_absent(const std::string& lmore_dir);
    static void write_layer_info_txt(const std::string& lmore_dir, const std::string& map_date,
                                     const std::array<std::uint32_t, 6>& tier_counts,
                                     std::int32_t min_lat_e5, std::int32_t max_lat_e5,
                                     std::int32_t min_lon_e5, std::int32_t max_lon_e5,
                                     const std::string& region);
    static void write_shortcut_weights(const std::string& data_dir, const std::string& region_code,
                                       const std::vector<std::uint8_t>& eco_weights,
                                       const std::vector<std::uint8_t>& acc_weights);
    static void write_dynamic_speed_traffic_data(const std::string& data_dir, const RegionProfile& profile);
    static void copy_assets_to_data_dir(const std::string& assets_dir, const std::string& data_dir);
    static void write_manifest_txt(const std::string& lmore_dir, const std::string& map_date,
                                   const RegionProfile& profile, bool has_street_name,
                                   bool has_admin, bool has_speed_limit, bool has_house_number);
    static void write_md5_manifest(const std::string& lmore_dir);
};

class CardPipeline {
public:
    static CompileSummary compile(const CompileConfig& cfg);
};

} // namespace osm2sync
