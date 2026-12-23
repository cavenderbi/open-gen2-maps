#include "osm2sync/osm_reader.hpp"
#include "osm2sync/tile_spiller.hpp"

#include <gtest/gtest.h>

#include <chrono>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <string>

namespace {

using namespace osm2sync;

std::string read_vm_hwm() {
    std::ifstream in("/proc/self/status");
    std::string line;
    while (std::getline(in, line)) {
        if (line.rfind("VmHWM:", 0) == 0) {
            return line;
        }
    }
    return "VmHWM: unknown";
}

TEST(OsmReaderTest, AdminSpatialIndexPolygonAndFallback) {
    AdminSpatialIndex idx;
    // Outer square [0, 10000] x [0, 10000], inner hole [4000, 6000] x [4000, 6000]
    idx.add_boundary(
        8, "Raleigh", "",
        {{{0, 0}, {0, 10000}, {10000, 10000}, {10000, 0}, {0, 0}}},
        {{{4000, 4000}, {4000, 6000}, {6000, 6000}, {6000, 4000}, {4000, 4000}}});
    idx.add_place_point("Cary", 20000, 20000, 1);
    idx.build_index();

    EXPECT_EQ(idx.lookup_city(2000, 2000), "Raleigh");
    EXPECT_EQ(idx.lookup_city(5000, 5000), ""); // inside hole
    EXPECT_EQ(idx.lookup_city(21000, 21000), "Cary"); // within 15000 e5 fallback
    EXPECT_EQ(idx.lookup_city(50000, 50000), ""); // too far
}

TEST(OsmReaderTest, AdminSpatialIndexBoundsRoundTrip) {
    AdminSpatialIndex idx;
    idx.add_boundary(
        2, "United States", "USA",
        {{{-100000, -100000}, {-100000, 100000}, {100000, 100000}, {100000, -100000}, {-100000, -100000}}},
        {});
    idx.add_boundary(
        4, "NC", "USA",
        {{{0, 0}, {0, 50000}, {50000, 50000}, {50000, 0}, {0, 0}}},
        {});
    idx.add_boundary(
        8, "Belmont", "",
        {{{1000, 1000}, {1000, 10000}, {10000, 10000}, {10000, 1000}, {1000, 1000}}},
        {{{4000, 4000}, {4000, 6000}, {6000, 6000}, {6000, 4000}, {4000, 4000}}});

    std::string bpath = "/tmp/osm2sync_test_bounds.bounds";
    ASSERT_TRUE(idx.save_bounds_file(bpath));

    AdminSpatialIndex loaded;
    ASSERT_TRUE(loaded.load_bounds_file(bpath));
    EXPECT_EQ(loaded.boundary_count(), 3u);
    loaded.build_index();

    auto info = loaded.lookup(2000, 2000);
    EXPECT_EQ(info.country, "USA");
    EXPECT_EQ(info.state, "NC");
    EXPECT_EQ(info.city, "Belmont");

    auto hole_info = loaded.lookup(5000, 5000);
    EXPECT_EQ(hole_info.country, "USA");
    EXPECT_EQ(hole_info.state, "NC");
    EXPECT_EQ(hole_info.city, "");

    std::filesystem::remove(bpath);
}

TEST(OsmReaderTest, ReadNcPbfIfPresent) {
    const std::string pbf_path = "/tmp/nc.osm.pbf";
    if (!std::filesystem::exists(pbf_path)) {
        GTEST_SKIP() << "/tmp/nc.osm.pbf not present";
    }

    CompileConfig cfg;
    cfg.osm_input = pbf_path;
    cfg.work_dir = "/tmp/osm2sync_test_nc_work";
    std::filesystem::remove_all(cfg.work_dir);

    RegionProfile prof = RegionProfile::from_strings("NA", "NA_UC");
    auto t0 = std::chrono::steady_clock::now();
    OsmReader::Result res = OsmReader::read_pbf(cfg, prof);
    auto t1 = std::chrono::steady_clock::now();
    double secs = std::chrono::duration<double>(t1 - t0).count();

    std::cout << "[NC PBF] time=" << secs << "s, " << read_vm_hwm()
              << ", nodes=" << res.summary.nodes_indexed
              << ", ways=" << res.summary.ways_scanned
              << ", roads=" << res.summary.road_segments
              << ", addrs=" << res.summary.address_points
              << ", pois=" << res.summary.pois
              << ", minimap=" << res.summary.minimap_features
              << ", restrictions=" << res.summary.turn_restrictions
              << "\n";

    EXPECT_GT(res.summary.nodes_indexed, 1000000u);
    EXPECT_GT(res.summary.ways_scanned, 100000u);
    EXPECT_GT(res.summary.road_segments, 100000u);
    EXPECT_GT(res.summary.address_points, 10000u);
    EXPECT_GT(res.summary.pois, 10000u);
    EXPECT_GT(res.summary.minimap_features, 100000u);
    EXPECT_GT(res.summary.turn_restrictions, 100u);

    std::uint64_t total_spilled_roads = 0;
    for (int b = 0; b < res.summary.num_buckets; ++b) {
        std::vector<RoadSegment> segs;
        ASSERT_TRUE(TileSpillReader::read_roads(res.road_bucket_path(b), segs));
        total_spilled_roads += segs.size();
    }
    EXPECT_EQ(total_spilled_roads, res.summary.road_segments);

    std::filesystem::remove_all(cfg.work_dir);
}

TEST(OsmReaderTest, OpenAddressesCsvAndGeoJsonIngestion) {
    namespace fs = std::filesystem;
    fs::path tmp_dir = fs::temp_directory_path() / "osm2sync_test_openaddresses";
    fs::remove_all(tmp_dir);
    fs::create_directories(tmp_dir / "work");

    fs::path csv_path = tmp_dir / "belmont.csv";
    {
        std::ofstream out(csv_path);
        out << "LON,LAT,NUMBER,STREET,UNIT,CITY,DISTRICT,REGION,POSTCODE,ID,HASH\n";
        // Duplicate of existing OSM address (must be skipped)
        out << "-81.03807,35.22453,100,South Point Road,,Belmont,Gaston,North Carolina,28012,1,a\n";
        // New valid address on Pinnacle Center Dr (missing city/state -> filled from admin_index)
        out << "-81.04120,35.24150,410,\"Pinnacle Center Drive\",,,,NC,28012,2,b\n";
        // Outside bbox (must be skipped)
        out << "-75.00000,35.24150,999,Far Away Road,,Nowhere,,NC,28012,3,c\n";
    }

    fs::path geojson_path = tmp_dir / "extra.geojson";
    {
        std::ofstream out(geojson_path);
        out << "{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[-81.04100,35.24160]},"
               "\"properties\":{\"number\":\"420\",\"street\":\"Pinnacle Center Drive\",\"postcode\":\"28012\"}}\n";
    }

    AdminSpatialIndex admin_idx;
    admin_idx.add_boundary(
        8, "Belmont", "USA",
        {{{3520000, -8106000}, {3520000, -8101000}, {3526000, -8101000}, {3526000, -8106000}, {3520000, -8106000}}},
        {});
    admin_idx.build_index();

    CompileConfig cfg;
    cfg.work_dir = (tmp_dir / "work").string();
    cfg.default_country = "US";
    cfg.default_state = "North Carolina";
    cfg.address_files = {csv_path.string(), geojson_path.string()};

    OsmDatasetSummary summary;
    summary.work_dir = cfg.work_dir;
    summary.num_buckets = 4;
    summary.min_lat_e5 = 3520000;
    summary.max_lat_e5 = 3526000;
    summary.min_lon_e5 = -8106000;
    summary.max_lon_e5 = -8101000;

    AddressPoint existing;
    existing.osm_id = 12345;
    existing.lat_e5 = 3522453;
    existing.lon_e5 = -8103807;
    existing.house_number = "100";
    existing.street = "S Point Rd";
    existing.city = "Belmont";
    existing.state = "NC";
    existing.postcode = "28012";
    existing.country = "USA";

    std::size_t added = OsmReader::ingest_openaddresses(cfg, summary, admin_idx, {existing});
    EXPECT_EQ(added, 2u);
    EXPECT_EQ(summary.address_points, 3u);

    std::vector<AddressPoint> all_addrs;
    for (int b = 0; b < summary.num_buckets; ++b) {
        char buf[32];
        std::snprintf(buf, sizeof(buf), "addr_%03d.bin", b);
        std::vector<AddressPoint> bucket;
        if (TileSpillReader::read_addresses((tmp_dir / "work" / buf).string(), bucket)) {
            all_addrs.insert(all_addrs.end(), bucket.begin(), bucket.end());
        }
    }
    EXPECT_EQ(all_addrs.size(), 3u);

    bool found_410 = false, found_420 = false;
    for (const auto& ap : all_addrs) {
        if (ap.house_number == "410") {
            found_410 = true;
            EXPECT_EQ(ap.street, "Pinnacle Center Dr");
            EXPECT_EQ(ap.city, "Belmont");
            EXPECT_EQ(ap.state, "NC");
            EXPECT_EQ(ap.country, "USA");
        } else if (ap.house_number == "420") {
            found_420 = true;
            EXPECT_EQ(ap.street, "Pinnacle Center Dr");
            EXPECT_EQ(ap.city, "Belmont");
            EXPECT_EQ(ap.state, "NC");
        }
    }
    EXPECT_TRUE(found_410);
    EXPECT_TRUE(found_420);

    fs::remove_all(tmp_dir);
}

} // namespace
