#pragma once

#include "osm2sync/types.hpp"
#include <string>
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

    static RoadClassification classify_way(
        const RegionProfile& profile,
        const std::unordered_map<std::string, std::string>& tags);

    // Normalize country code to ISO-3 (e.g. "US" -> "USA")
    static std::string normalize_country_code(const std::string& raw);
};

} // namespace osm2sync
