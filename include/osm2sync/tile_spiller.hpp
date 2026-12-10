#pragma once

#include "osm2sync/types.hpp"
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <memory>
#include <string>
#include <unordered_map>
#include <vector>

namespace osm2sync {

// Simple binary serialization helpers for spilling and reading records by coarse spatial tile.
class TileSpillWriter {
public:
    explicit TileSpillWriter(const std::string& base_dir, const std::string& prefix, int num_buckets = 256);
    ~TileSpillWriter();

    void write_road(std::uint32_t tile_id, const RoadSegment& seg);
    void write_address(std::uint32_t tile_id, const AddressPoint& ap);
    void write_poi(std::uint32_t tile_id, const PoiRecord& poi);
    void write_minimap(std::uint32_t tile_id, const MinimapFeature& feat);
    void flush();

    int num_buckets() const { return num_buckets_; }
    std::string bucket_path(int bucket) const;

private:
    std::ofstream& get_stream(int bucket);
    std::string base_dir_;
    std::string prefix_;
    int num_buckets_;
    std::vector<std::unique_ptr<std::ofstream>> streams_;
};

class TileSpillReader {
public:
    static bool read_roads(const std::string& path, std::vector<RoadSegment>& out);
    static bool read_addresses(const std::string& path, std::vector<AddressPoint>& out);
    static bool read_pois(const std::string& path, std::vector<PoiRecord>& out);
    static bool read_minimap(const std::string& path, std::vector<MinimapFeature>& out);
};

} // namespace osm2sync
