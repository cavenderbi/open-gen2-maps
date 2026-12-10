#pragma once

#include "osm2sync/lmore_compiler.hpp"
#include "osm2sync/osm_reader.hpp"
#include "osm2sync/types.hpp"
#include <cstdint>
#include <string>

namespace osm2sync {

class AcCompiler {
public:
    struct Result {
        std::uint64_t bytes_written = 0;
        std::uint32_t street_count = 0;
        std::uint32_t house_points = 0;
        std::uint32_t intersections = 0;
    };

    static Result compile(
        const OsmReader::Result& osm_data,
        const LmoreCompiler::Result& lmore_res,
        const std::string& ac_out_path,
        const RegionProfile& profile,
        const CompileConfig& cfg);
};

} // namespace osm2sync
