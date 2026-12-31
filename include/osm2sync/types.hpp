#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace osm2sync {

struct FixedPoint {
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
};

struct RegionProfile {
    std::string region_code;         // "NA", "EU", "ANZ"
    std::string default_sub_region;  // "NA_UC", "EU", "ANZ"
    std::string tmdb_suffix;         // "nauc", "eu", "anz"
    int poi_attribute_count = 14;
    std::string literal_lang;        // "ENG"
    std::string vocal_lang;          // "ENU", "ENG"
    std::string default_country_iso; // "USA", "GBR", "AUS"
    std::vector<std::string> locale_dirs;

    static RegionProfile from_strings(const std::string& region, const std::string& sub_region);

    std::string poi_dict_filename() const { return "poi_" + tmdb_suffix + ".dict"; }
    std::string category_tree_filename() const { return "category_tree_wolverine_" + tmdb_suffix + ".map"; }
    std::string master_tmdb_filename() const { return "poi_data_" + tmdb_suffix + ".tmdb"; }
    std::string instate_speller_filename() const { return "poi_in_state_speller_" + tmdb_suffix + ".index"; }
    std::string nearby_speller_filename() const { return "poi_near_by_speller_" + tmdb_suffix + ".index"; }
    std::string phone_speller_filename() const { return "poi_phone_name_speller_" + tmdb_suffix + ".index"; }
};

struct RoadSegment {
    std::int64_t osm_way_id = 0;
    std::int64_t start_node_id = 0;
    std::int64_t end_node_id = 0;
    std::uint8_t attr_b0 = 0;
    std::uint8_t attr_b1 = 0;
    std::uint8_t attr_b2 = 0;
    std::uint8_t speed_class = 0;
    std::uint8_t road_type = 0;
    std::uint8_t form_of_way = 0;
    std::uint8_t speed_limit_kph = 0;
    std::uint8_t lane_count = 0;
    std::uint8_t flags = 0; // bit 0: oneway, bit 1: reverse_oneway, bit 2: toll, bit 3: ferry, bit 4: roundabout, bit 5: bridge, bit 6: tunnel
    std::string name;
    std::string ref;
    std::string country;
    std::string state;
    std::string county;
    std::string city;
    std::string postcode;
    std::vector<FixedPoint> points;
};

struct TurnRestriction {
    std::int64_t relation_id = 0;
    std::int64_t from_way_id = 0;
    std::int64_t via_node_id = 0;
    std::int64_t to_way_id = 0;
    bool is_only = false; // true = only_*, false = no_*
};

struct AddressPoint {
    std::int64_t osm_id = 0;
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
    std::string house_number;
    std::string street;
    std::string city;
    std::string state;
    std::string postcode;
    std::string country;
};

struct PoiRecord {
    std::int64_t osm_id = 0;
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
    std::string name;
    std::string category_key;
    std::string category_val;
    std::string phone;
    std::string street;
    std::string house_number;
    std::string city;
    std::string state;
    std::string postcode;
    std::string country;
    std::string brand;
    std::string opening_hours;
    std::string website;
};

struct MinimapFeature {
    std::uint8_t kind = 0; // 0 = polygon/area, 1 = polyline/road/waterway, 2 = label/point
    std::uint8_t layer_type = 0;
    std::uint16_t min_zoom = 0;
    std::string name;
    std::vector<FixedPoint> points;
    std::vector<std::vector<FixedPoint>> inner_rings;
};

struct EdgePlacement {
    std::uint32_t record_idx = 0;
    std::uint16_t local_node_ordinal = 0;
    std::uint16_t owned_ordinal = 0;
};

struct CompileConfig {
    std::string osm_input;
    std::vector<std::string> address_files;
    std::vector<std::string> places_files;
    std::string bounds_file;
    std::string clip_geojson;
    std::string output_card_root;
    std::string assets_dir;
    std::string work_dir = "/tmp/osm2sync-work";
    std::string region = "NA";
    std::string sub_region = "NA_UC";
    std::string version = "OSM1";
    std::string map_date = "20261209";
    std::string part_number = "OSM-COMPILED-000001";
    std::string part_region_label = "US-NORTH";
    std::string default_country;
    std::string default_state;
    std::string default_county;
    std::string default_city;
    bool enable_shortcuts = true;
    bool ac_emit_house_points = false;
    int threads = 6;
    int minimap_leaf_target = 256;
    int minimap_max_depth = 12;
};

struct CompileSummary {
    std::string output_card_root;
    std::uint32_t second_index_records = 0;
    std::uint32_t road_segments = 0;
    std::uint32_t minimap_features = 0;
    std::uint32_t ac_streets = 0;
    std::uint64_t ac_bytes = 0;
    std::uint32_t poi_count = 0;
    std::uint64_t address_points = 0;
    std::uint32_t house_points = 0;
    std::uint32_t intersections = 0;
    std::uint32_t nonbase_shards = 0;
};

} // namespace osm2sync
