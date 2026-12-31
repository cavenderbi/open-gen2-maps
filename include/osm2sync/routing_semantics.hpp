#pragma once

#include "osm2sync/types.hpp"
#include <optional>
#include <string>
#include <string_view>
#include <unordered_map>

namespace osm2sync {

class RoutingSemantics {
public:
    struct RoadClassification {
        bool routable = false;
        std::uint8_t attr_b0 = 0;
        std::uint8_t attr_b1 = 0;
        std::uint8_t attr_b2 = 0;
        std::uint8_t speed_class = 0;
        std::uint8_t road_type = 0;
        std::uint8_t form_of_way = 0;
        std::uint8_t speed_limit_kph = 0;
        std::uint8_t lane_count = 0;
        std::uint8_t flags = 0;
    };

    struct TagLookup {
        const void* ctx = nullptr;
        std::optional<std::string_view> (*find)(const void* ctx, std::string_view key) = nullptr;
    };

    static RoadClassification classify_way(
        const RegionProfile& profile,
        TagLookup tags);

    static RoadClassification classify_way(
        const RegionProfile& profile,
        const std::unordered_map<std::string, std::string>& tags);

    // Normalize country code to ISO-3 (e.g. "US" -> "USA")
    static std::string normalize_country_code(std::string_view raw);

    // Normalize state/province names & ISO3166-2 codes to postal abbreviation for USA/CAN/AUS
    // (e.g. "North Carolina" / "US-NC" -> "NC"). Returns trimmed raw text for other regions.
    static std::string normalize_state_code(const std::string& raw, const std::string& country_iso = "");

    // Abbreviate street directional prefixes/suffixes and USPS street-type suffixes
    // (e.g. "South Main Street" -> "S Main St", "North Street" -> "North St").
    static std::string abbreviate_street_name(std::string_view raw, bool abbreviate_leading_dir = true);

    // Uppercase canonical street key with directionals and street-type suffixes abbreviated
    // and punctuation stripped (e.g. "South Point Road" -> "S POINT RD").
    static std::string canonical_street_key(const std::string& raw);
};

} // namespace osm2sync
