#include "osm2sync/lmore_compiler.hpp"
#include "osm2sync/tile_spiller.hpp"

#include <gtest/gtest.h>
#include <libdeflate.h>

#include <cstdint>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <string>
#include <vector>

namespace {

std::vector<std::uint8_t> read_file_bytes(const std::filesystem::path& p) {
    std::ifstream in(p, std::ios::binary | std::ios::ate);
    EXPECT_TRUE(in.is_open()) << p.string();
    auto sz = in.tellg();
    in.seekg(0);
    std::vector<std::uint8_t> buf(static_cast<std::size_t>(sz));
    if (sz > 0) in.read(reinterpret_cast<char*>(buf.data()), sz);
    return buf;
}

std::uint32_t read_u32_le(const std::uint8_t* p) {
    return static_cast<std::uint32_t>(p[0]) |
           (static_cast<std::uint32_t>(p[1]) << 8) |
           (static_cast<std::uint32_t>(p[2]) << 16) |
           (static_cast<std::uint32_t>(p[3]) << 24);
}

std::uint16_t read_u16_le(const std::uint8_t* p) {
    return static_cast<std::uint16_t>(p[0]) |
           (static_cast<std::uint16_t>(p[1]) << 8);
}

osm2sync::RoadSegment make_road(
    std::int64_t way_id,
    std::int64_t s_id,
    std::int64_t e_id,
    std::int32_t lat1,
    std::int32_t lon1,
    std::int32_t lat2,
    std::int32_t lon2,
    std::uint8_t road_type,
    std::uint8_t speed_kph,
    const std::string& name,
    const std::string& ref = "") {
    osm2sync::RoadSegment r;
    r.osm_way_id = way_id;
    r.start_node_id = s_id;
    r.end_node_id = e_id;
    r.road_type = road_type;
    r.form_of_way = 1;
    r.speed_class = (road_type <= 1) ? 2 : (road_type <= 3 ? 4 : 6);
    r.speed_limit_kph = speed_kph;
    r.country = "USA";
    r.state = "NC";
    r.county = "Wake";
    r.city = "Raleigh";
    r.postcode = "27601";
    r.name = name;
    r.ref = ref;
    r.points = {{lat1, lon1}, {lat2, lon2}};
    return r;
}

TEST(LmoreCompilerTest, BuildsBaseAndMultiLevelChDataset) {
    namespace fs = std::filesystem;
    fs::path tmp_root = fs::temp_directory_path() / "osm2sync_test_lmore";
    fs::remove_all(tmp_root);
    fs::path work_dir = tmp_root / "work";
    fs::path lmore_dir = tmp_root / "lmore_data";
    fs::create_directories(work_dir);

    // Build a synthetic arterial chain + local street + long >10km segment in Raleigh, NC
    // Chain: 100 -> 101 -> 102 -> 103 -> 104 (primary, road_type=2) so deg=2 contraction creates shortcuts!
    std::vector<osm2sync::RoadSegment> bucket0_roads = {
        make_road(1, 100, 101, 3578000, -7864000, 3578200, -7863800, 2, 80, "Capital Blvd", "US 1"),
        make_road(2, 101, 102, 3578200, -7863800, 3578400, -7863600, 2, 80, "Capital Blvd", "US 1"),
        make_road(3, 102, 103, 3578400, -7863600, 3578600, -7863400, 2, 80, "Capital Blvd", "US 1"),
        make_road(4, 103, 104, 3578600, -7863400, 3578800, -7863200, 2, 80, "Capital Blvd", "US 1"),
        // Cross street at 100 and 104 so endpoints have deg >= 2
        make_road(5, 100, 105, 3578000, -7864000, 3577900, -7864200, 3, 65, "Hillsborough St"),
        make_road(6, 104, 106, 3578800, -7863200, 3579000, -7863000, 3, 65, "Wake Forest Rd"),
        // Local residential street
        make_road(7, 105, 107, 3577900, -7864200, 3577800, -7864100, 6, 40, "Oak Ave"),
        // Long (> 10 km) motorway segment to exercise cached_shape_point.binary
        make_road(8, 200, 201, 3575000, -7870000, 3588000, -7870000, 0, 105, "I-40", "I 40"),
    };

    std::vector<osm2sync::AddressPoint> bucket0_addrs = {
        {1001, 3577860, -7864140, "101", "Oak Ave", "Raleigh", "NC", "27601", "USA"},
        {1002, 3577840, -7864160, "109", "Oak Ave", "Raleigh", "NC", "27601", "USA"},
        {1003, 3577850, -7864150, "102", "Oak Ave", "Raleigh", "NC", "27601", "USA"},
    };

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = work_dir.string();
    osm_data.summary.num_buckets = 2;
    osm_data.summary.road_segments = bucket0_roads.size();
    osm_data.summary.address_points = bucket0_addrs.size();

    {
        osm2sync::TileSpillWriter road_spiller(work_dir.string(), "roads", 2);
        for (const auto& r : bucket0_roads) road_spiller.write_road(0, r);
        road_spiller.flush();

        osm2sync::TileSpillWriter addr_spiller(work_dir.string(), "addr", 2);
        for (const auto& a : bucket0_addrs) addr_spiller.write_address(0, a);
        addr_spiller.flush();
    }

    osm2sync::TurnRestriction tr;
    tr.relation_id = 9001;
    tr.from_way_id = 5;
    tr.via_node_id = 105;
    tr.to_way_id = 7;
    tr.is_only = false;
    osm_data.turn_restrictions.push_back(tr);

    osm2sync::RegionProfile profile;
    profile.region_code = "NA";
    profile.default_sub_region = "NA_UC";
    profile.tmdb_suffix = "nauc";
    profile.literal_lang = "ENG";
    profile.vocal_lang = "ENU";
    profile.default_country_iso = "USA";

    osm2sync::CompileConfig cfg;
    cfg.work_dir = work_dir.string();
    cfg.enable_shortcuts = true;

    auto res = osm2sync::LmoreCompiler::build_to_directory(osm_data, lmore_dir.string(), profile, cfg);

    // Verify tier counts & CH shortcuts
    EXPECT_GE(res.tier_counts[0], 1u);
    EXPECT_GT(res.nonbase_record_count, 0u);
    EXPECT_EQ(res.record_count, res.tier_counts[0] + res.nonbase_record_count);
    EXPECT_FALSE(res.eco_weights_binary.empty());
    EXPECT_EQ(res.eco_weights_binary.size(), res.acc_weights_binary.size());
    EXPECT_EQ(res.eco_weights_binary.size() % 2, 0u);

    // Verify edge_placements.bin
    auto placements_raw = read_file_bytes(res.placements_file);
    EXPECT_EQ(placements_raw.size(), bucket0_roads.size() * sizeof(osm2sync::EdgePlacement));

    // Verify tables.binary (5 tables)
    auto tables_bytes = read_file_bytes(lmore_dir / "tables.binary");
    ASSERT_GT(tables_bytes.size(), 80u);
    std::size_t tpos = 0;
    for (int ti = 0; ti < 5; ++ti) {
        ASSERT_LE(tpos + 16, tables_bytes.size());
        std::uint32_t nb = read_u32_le(tables_bytes.data() + tpos);
        std::uint32_t ns = read_u32_le(tables_bytes.data() + tpos + 4);
        std::uint32_t stride = read_u32_le(tables_bytes.data() + tpos + 8);
        EXPECT_GT(nb, 0u);
        EXPECT_GT(ns, 0u);
        EXPECT_GT(stride, 0u);
        tpos += 16 + nb * 8 + ns * stride;
    }
    EXPECT_EQ(tpos, tables_bytes.size());

    // Verify common_data.binary (10-section 80-byte header)
    auto common_bytes = read_file_bytes(lmore_dir / "common_data.binary");
    ASSERT_GE(common_bytes.size(), 80u);
    std::size_t expected_common_sz = 80;
    for (int si = 0; si < 10; ++si) {
        std::uint32_t cnt = read_u32_le(common_bytes.data() + si * 8);
        std::uint32_t len = read_u32_le(common_bytes.data() + si * 8 + 4);
        EXPECT_GT(cnt, 0u);
        EXPECT_GT(len, 0u);
        expected_common_sz += len;
    }
    EXPECT_EQ(expected_common_sz, common_bytes.size());

    // Verify second_index.binary (32-byte records)
    auto sec_idx = read_file_bytes(lmore_dir / "second_index.binary");
    ASSERT_EQ(sec_idx.size(), static_cast<std::size_t>(res.record_count) * 32);

    auto data0 = read_file_bytes(lmore_dir / "data.binary0");
    auto shapes_pts = read_file_bytes(lmore_dir / "shapes_points.binary");
    auto shapes_attr = read_file_bytes(lmore_dir / "shapes_attribute.binary");
    auto cached_shape = read_file_bytes(lmore_dir / "cached_shape_point.binary");
    EXPECT_FALSE(data0.empty());
    EXPECT_FALSE(shapes_pts.empty());
    EXPECT_FALSE(shapes_attr.empty());
    EXPECT_GT(cached_shape.size(), 4u); // >10km motorway produced a real cached_shape_point record

    // Decompress every family-0 shapes_attribute record via libdeflate
    libdeflate_decompressor* decomp = libdeflate_alloc_decompressor();
    ASSERT_NE(decomp, nullptr);
    for (std::uint32_t ri = 0; ri < res.tier_counts[0]; ++ri) {
        const std::uint8_t* rec = sec_idx.data() + ri * 32;
        std::uint32_t key_hi = read_u32_le(rec + 4);
        std::uint32_t fam = (key_hi >> 26) & 0xFu;
        EXPECT_EQ(fam, 0u);
        std::uint32_t d_off = read_u32_le(rec + 8);
        std::uint32_t d_len = read_u32_le(rec + 12);
        std::uint32_t s_off = read_u32_le(rec + 16);
        std::uint32_t s_len = read_u32_le(rec + 20);
        std::uint32_t a_off = read_u32_le(rec + 24);
        std::uint32_t a_len = read_u32_le(rec + 28);
        EXPECT_LE(d_off + d_len, data0.size());
        EXPECT_LE(s_off + s_len, shapes_pts.size());
        EXPECT_LE(a_off + a_len, shapes_attr.size());

        std::vector<std::uint8_t> out(65536);
        std::size_t actual = 0;
        auto status = libdeflate_zlib_decompress(
            decomp, shapes_attr.data() + a_off, a_len, out.data(), out.size(), &actual);
        EXPECT_EQ(status, LIBDEFLATE_SUCCESS);
        EXPECT_GT(actual, 4u);
    }

    // Verify shortcuts_index.binary structure & zlib row tables
    auto sc_idx = read_file_bytes(lmore_dir / "shortcuts_index.binary");
    ASSERT_GE(sc_idx.size(), 4u);
    std::uint32_t sec_cnt = read_u32_le(sc_idx.data());
    EXPECT_GT(sec_cnt, 0u);
    std::size_t dir_end = 4 + static_cast<std::size_t>(sec_cnt) * 8;
    ASSERT_GE(sc_idx.size(), dir_end);
    std::uint32_t prev_end = 0;
    for (std::uint32_t si = 0; si < sec_cnt; ++si) {
        std::uint32_t cum_end = read_u32_le(sc_idx.data() + 4 + sec_cnt * 4 + si * 4);
        EXPECT_GT(cum_end, prev_end);
        std::size_t sec_off = dir_end + prev_end;
        std::size_t sec_len = cum_end - prev_end;
        ASSERT_LE(sec_off + sec_len, sc_idx.size());

        const std::uint8_t* sb = sc_idx.data() + sec_off;
        std::uint16_t gr_cnt = read_u16_le(sb);
        std::uint16_t dk_cnt = read_u16_le(sb + 2);
        EXPECT_GT(gr_cnt, 0u);
        EXPECT_GT(dk_cnt, 0u);
        prev_end = cum_end;
    }
    EXPECT_EQ(dir_end + prev_end, sc_idx.size());

    libdeflate_free_decompressor(decomp);
    fs::remove_all(tmp_root);
}

} // namespace
