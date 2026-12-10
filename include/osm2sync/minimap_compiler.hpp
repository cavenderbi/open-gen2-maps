#pragma once

#include "osm2sync/osm_reader.hpp"
#include "osm2sync/types.hpp"
#include <string>

namespace osm2sync {

class MinimapCompiler {
public:
    static void compile_all_levels(
        const OsmReader::Result& osm_data,
        const std::string& minimap_dir,
        int leaf_target = 256,
        int max_depth = 12,
        int threads = 6);
};

} // namespace osm2sync
