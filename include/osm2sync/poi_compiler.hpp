#pragma once

#include "osm2sync/osm_reader.hpp"
#include "osm2sync/types.hpp"
#include <cstdint>
#include <string>

namespace osm2sync {

class PoiCompiler {
public:
    struct Summary {
        std::uint32_t poi_count = 0;
    };

    static Summary compile(
        const OsmReader::Result& osm_data,
        const std::string& tmdb_dir,
        const RegionProfile& profile,
        const CompileConfig& cfg);
};

} // namespace osm2sync
