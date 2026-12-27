#pragma once

#include "osm2sync/osm_reader.hpp"
#include "osm2sync/types.hpp"
#include <array>
#include <cstdint>
#include <string>
#include <vector>

namespace osm2sync {

class LmoreCompiler {
public:
    struct Result {
        std::uint32_t record_count = 0;
        std::uint32_t nonbase_record_count = 0;
        std::uint32_t house_range_count = 0;
        std::array<std::uint32_t, 6> tier_counts{};
        std::string placements_file; // Binary file mapping road_segment_idx -> EdgePlacement
        std::vector<std::uint8_t> eco_weights_binary;
        std::vector<std::uint8_t> acc_weights_binary;
    };

    static Result build_to_directory(
        const OsmReader::Result& osm_data,
        const std::string& lmore_dir,
        const RegionProfile& profile,
        const CompileConfig& cfg);
};

} // namespace osm2sync
