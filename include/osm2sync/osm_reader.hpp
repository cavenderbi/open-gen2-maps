#pragma once

#include "osm2sync/types.hpp"
#include <cstdint>
#include <functional>
#include <memory>
#include <string>
#include <vector>

namespace osm2sync {

struct OsmDatasetSummary {
    std::string work_dir;
    int num_buckets = 256;
    std::uint64_t nodes_indexed = 0;
    std::uint64_t ways_scanned = 0;
    std::uint64_t road_segments = 0;
    std::uint64_t address_points = 0;
    std::uint64_t pois = 0;
    std::uint64_t minimap_features = 0;
    std::uint64_t turn_restrictions = 0;
    std::int32_t min_lat_e5 = 9000000;
    std::int32_t min_lon_e5 = 18000000;
    std::int32_t max_lat_e5 = -9000000;
    std::int32_t max_lon_e5 = -18000000;
};

class AdminSpatialIndex {
public:
    struct Impl;
    AdminSpatialIndex();
    ~AdminSpatialIndex();
    AdminSpatialIndex(AdminSpatialIndex&&) noexcept;
    AdminSpatialIndex& operator=(AdminSpatialIndex&&) noexcept;

    struct AdminInfo {
        std::string country;
        std::string state;
        std::string county;
        std::string city;
    };

    void add_boundary(int admin_level, const std::string& name, const std::string& iso,
                      std::vector<std::vector<FixedPoint>> outer_rings,
                      std::vector<std::vector<FixedPoint>> inner_rings);
    void add_place_point(const std::string& name, std::int32_t lat_e5, std::int32_t lon_e5, int rank);
    void build_index();

    bool load_bounds_file(const std::string& path);
    bool save_bounds_file(const std::string& path) const;
    std::size_t boundary_count() const;

    AdminInfo lookup(std::int32_t lat_e5, std::int32_t lon_e5) const;
    std::string lookup_city(std::int32_t lat_e5, std::int32_t lon_e5) const;

private:
    std::unique_ptr<Impl> impl_;
};

class OsmReader {
public:
    struct Result {
        OsmDatasetSummary summary;
        AdminSpatialIndex admin_index;
        std::vector<TurnRestriction> turn_restrictions;
        // Bucketed spill paths: work_dir/roads_XXX.bin, work_dir/addr_XXX.bin, etc.
        std::string road_bucket_path(int bucket) const;
        std::string addr_bucket_path(int bucket) const;
        std::string poi_bucket_path(int bucket) const;
        std::string minimap_bucket_path(int bucket) const;
    };

    static Result read_pbf(const CompileConfig& cfg, const RegionProfile& profile);
    static std::size_t ingest_openaddresses(const CompileConfig& cfg,
                                            OsmDatasetSummary& summary,
                                            const AdminSpatialIndex& admin_index,
                                            const std::vector<AddressPoint>& seed_existing_addrs);
    static std::size_t ingest_places(const CompileConfig& cfg,
                                     OsmDatasetSummary& summary,
                                     const AdminSpatialIndex& admin_index,
                                     const std::vector<PoiRecord>& seed_existing_pois);
    static bool build_bounds(const std::string& pbf_path, const std::string& out_bounds_path,
                             const std::string& work_dir = "/tmp/osm2sync-bounds-work");
};

} // namespace osm2sync
