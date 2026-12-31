#include "osm2sync/minimap_compiler.hpp"
#include "osm2sync/tile_spiller.hpp"
#include "osm2sync/codec.hpp"

#include <gtest/gtest.h>

#include <algorithm>
#include <array>
#include <cstdint>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <set>
#include <string>
#include <vector>

namespace {

namespace fs = std::filesystem;

std::uint16_t read_u16_le(const std::uint8_t* p) {
    return static_cast<std::uint16_t>(p[0]) |
           (static_cast<std::uint16_t>(p[1]) << 8);
}

std::int16_t read_i16_le(const std::uint8_t* p) {
    return static_cast<std::int16_t>(read_u16_le(p));
}

std::uint32_t read_u32_le(const std::uint8_t* p) {
    return static_cast<std::uint32_t>(p[0]) |
           (static_cast<std::uint32_t>(p[1]) << 8) |
           (static_cast<std::uint32_t>(p[2]) << 16) |
           (static_cast<std::uint32_t>(p[3]) << 24);
}

std::int32_t read_i32_le(const std::uint8_t* p) {
    return static_cast<std::int32_t>(read_u32_le(p));
}

std::vector<std::uint8_t> read_file_bytes(const fs::path& p) {
    std::ifstream ifs(p, std::ios::binary | std::ios::ate);
    EXPECT_TRUE(ifs.is_open()) << "Failed to open " << p;
    const auto sz = ifs.tellg();
    ifs.seekg(0, std::ios::beg);
    std::vector<std::uint8_t> data(static_cast<std::size_t>(sz));
    if (!data.empty()) {
        ifs.read(reinterpret_cast<char*>(data.data()), sz);
    }
    return data;
}

struct ParsedAttr {
    std::uint8_t type = 0;
    std::string text;
};

struct ParsedSection {
    char type = 0;
    std::uint8_t style = 0;
    std::int32_t min_lat = 0;
    std::int32_t min_lon = 0;
    std::int32_t max_lat = 0;
    std::int32_t max_lon = 0;
    std::vector<ParsedAttr> attrs;
    std::vector<std::vector<osm2sync::FixedPoint>> rings;
};

std::vector<std::vector<osm2sync::FixedPoint>> decode_coord_rings(
    const std::uint8_t* buf,
    std::size_t len,
    std::int32_t origin_lat,
    std::int32_t origin_lon) {
    std::vector<std::vector<osm2sync::FixedPoint>> rings;
    std::size_t pos = 0;
    while (pos < len) {
        EXPECT_LE(pos + 2, len);
        std::uint16_t coord_count = read_u16_le(buf + pos);
        pos += 2;
        EXPECT_EQ(coord_count % 2, 0u);
        std::size_t point_count = coord_count / 2;

        std::size_t nibble_idx = 0;
        auto next_nibble = [&]() -> std::uint8_t {
            std::size_t byte_off = pos + (nibble_idx >> 1);
            EXPECT_LT(byte_off, len);
            std::uint8_t b = buf[byte_off];
            std::uint8_t nib = ((nibble_idx & 1u) == 0u) ? ((b >> 4) & 0x0fu) : (b & 0x0fu);
            ++nibble_idx;
            return nib;
        };

        auto read_delta = [&]() -> std::int32_t {
            std::uint8_t desc = next_nibble();
            bool neg = (desc & 8u) != 0u;
            int width = desc & 7;
            std::uint64_t mag = 0;
            for (int i = 0; i < width; ++i) {
                mag |= static_cast<std::uint64_t>(next_nibble()) << (4 * i);
            }
            std::int64_t s = neg ? -static_cast<std::int64_t>(mag) : static_cast<std::int64_t>(mag);
            return static_cast<std::int32_t>(s);
        };

        std::vector<osm2sync::FixedPoint> ring;
        ring.reserve(point_count);
        std::int32_t lat = origin_lat;
        std::int32_t lon = origin_lon;
        for (std::size_t i = 0; i < point_count; ++i) {
            lat += read_delta();
            lon += read_delta();
            ring.push_back(osm2sync::FixedPoint{lat, lon});
        }
        rings.push_back(std::move(ring));
        pos += (nibble_idx + 1) / 2;
    }
    return rings;
}

std::vector<ParsedSection> parse_mmd_sections(const fs::path& p, int expected_level, bool parse_geometry = true) {
    auto data = read_file_bytes(p);
    EXPECT_GE(data.size(), 136u);

    const std::string magic(reinterpret_cast<const char*>(data.data()), 24);
    EXPECT_TRUE(magic == "Mini Map Data Engine0.91" || magic == "Mini Map Data Engine0.92") << magic;
    const bool is_v2 = (magic.back() == '2');
    const std::size_t node_stride = is_v2 ? 34u : 30u;

    const std::uint16_t unknown_u0 = read_u16_le(data.data() + 124);
    const std::uint16_t declared_level = read_u16_le(data.data() + 126);
    const std::uint32_t total_nodes = read_u32_le(data.data() + 128);
    const std::uint32_t resident_nodes = read_u32_le(data.data() + 132);

    EXPECT_EQ(unknown_u0, 9u);
    EXPECT_EQ(declared_level, static_cast<std::uint16_t>(expected_level == 2 ? 3 : expected_level));
    EXPECT_GE(total_nodes, 1u);
    EXPECT_GE(resident_nodes, 1u);
    EXPECT_LE(resident_nodes, total_nodes);

    const std::size_t payload_origin = 136u + static_cast<std::size_t>(total_nodes) * node_stride;
    EXPECT_LE(payload_origin, data.size());

    std::vector<ParsedSection> sections;
    for (std::uint32_t ni = 0; ni < total_nodes; ++ni) {
        const std::uint8_t* node = data.data() + 136u + static_cast<std::size_t>(ni) * node_stride;
        const std::uint32_t first_child = read_u32_le(node + 0);
        const std::int16_t child_count = read_i16_le(node + 4);
        std::uint64_t content_off = 0;
        std::int32_t min_lat = 0, min_lon = 0, max_lat = 0, max_lon = 0;
        std::uint32_t span = 0;
        bool is_branch = false;
        if (is_v2) {
            for (int b = 0; b < 8; ++b) {
                content_off |= static_cast<std::uint64_t>(node[6 + b]) << (b * 8);
            }
            min_lat = read_i32_le(node + 14);
            min_lon = read_i32_le(node + 18);
            max_lat = read_i32_le(node + 22);
            max_lon = read_i32_le(node + 26);
            span = read_u32_le(node + 30);
            is_branch = (content_off == 0xffffffffffffffffULL);
        } else {
            const std::uint32_t off32 = read_u32_le(node + 6);
            content_off = off32;
            min_lat = read_i32_le(node + 10);
            min_lon = read_i32_le(node + 14);
            max_lat = read_i32_le(node + 18);
            max_lon = read_i32_le(node + 22);
            span = read_u32_le(node + 26);
            is_branch = (off32 == 0xffffffffu);
        }
        (void)min_lat;
        (void)min_lon;
        (void)max_lat;
        (void)max_lon;

        if (is_branch) {
            if (child_count > 0) {
                EXPECT_LT(first_child + static_cast<std::uint32_t>(child_count) - 1u, total_nodes);
            }
            continue;
        }

        const std::size_t leaf_abs = payload_origin + static_cast<std::size_t>(content_off);
        EXPECT_LE(leaf_abs + span, data.size());
        EXPECT_GE(span, 2u);

        const std::uint8_t* leaf = data.data() + leaf_abs;
        const std::uint16_t sec_count = read_u16_le(leaf);
        EXPECT_GE(span, 2u + static_cast<std::size_t>(sec_count) * 20u);

        for (std::uint16_t si = 0; si < sec_count; ++si) {
            const std::uint8_t* desc = leaf + 2u + static_cast<std::size_t>(si) * 20u;
            const std::uint32_t rel_off = read_u32_le(desc + 0);
            const std::int32_t min_lat = read_i32_le(desc + 4);
            const std::int32_t min_lon = read_i32_le(desc + 8);
            const std::int32_t max_lat = read_i32_le(desc + 12);
            const std::int32_t max_lon = read_i32_le(desc + 16);

            const std::uint32_t next_off = (si + 1u < sec_count)
                ? read_u32_le(leaf + 2u + static_cast<std::size_t>(si + 1u) * 20u)
                : span;
            EXPECT_GE(next_off, rel_off);
            const std::size_t sec_size = next_off - rel_off;
            EXPECT_GE(sec_size, 5u);

            const std::uint8_t* sec = leaf + rel_off;
            const std::uint16_t meta_len = read_u16_le(sec);
            EXPECT_LE(2u + meta_len, sec_size);

            ParsedSection ps;
            ps.type = static_cast<char>(sec[2]);
            ps.style = sec[3];
            ps.min_lat = min_lat;
            ps.min_lon = min_lon;
            ps.max_lat = max_lat;
            ps.max_lon = max_lon;

            const std::uint8_t attr_count = sec[4];
            const std::size_t decls_end = 5u + static_cast<std::size_t>(attr_count) * 2u;
            EXPECT_LE(decls_end, 2u + meta_len);

            std::size_t str_pos = decls_end;
            for (std::uint8_t ai = 0; ai < attr_count; ++ai) {
                const std::uint8_t atype = sec[5u + ai * 2u];
                const std::uint8_t alen = sec[5u + ai * 2u + 1u];
                ParsedAttr attr;
                attr.type = atype;
                if (atype == 5) {
                    EXPECT_LE(str_pos + alen, 2u + meta_len);
                    str_pos += alen;
                } else {
                    EXPECT_LE(str_pos + alen, 2u + meta_len);
                    attr.text.assign(reinterpret_cast<const char*>(sec + str_pos), alen);
                    str_pos += alen;
                }
                ps.attrs.push_back(std::move(attr));
            }

            if (parse_geometry && ps.type != 'P' && sec_size > 2u + meta_len) {
                ps.rings = decode_coord_rings(
                    sec + 2u + meta_len,
                    sec_size - (2u + meta_len),
                    min_lat,
                    min_lon);
            }
            sections.push_back(std::move(ps));
        }
    }
    return sections;
}

TEST(MinimapCompilerTest, CompilesAllLevelsAndMatchesKsyLayout) {
    const fs::path tmp_root = fs::temp_directory_path() / "osm2sync_test_minimap";
    std::error_code ec;
    fs::remove_all(tmp_root, ec);
    fs::create_directories(tmp_root / "spill", ec);
    fs::create_directories(tmp_root / "minimap", ec);

    const int num_buckets = 8;
    osm2sync::TileSpillWriter spiller((tmp_root / "spill").string(), "minimap", num_buckets);

    auto add_feat = [&](const osm2sync::MinimapFeature& f) {
        std::uint32_t tile = osm2sync::QuadtreeCode::coarse_tile_id(
            f.points.front().lat_e5, f.points.front().lon_e5, 8);
        spiller.write_minimap(tile, f);
    };

    // 1. Motorways (style 0) with duplicate name to test BestNamedRoad winner selection.
    osm2sync::MinimapFeature mw_short;
    mw_short.kind = 1;
    mw_short.layer_type = 0;
    mw_short.name = "I-40";
    mw_short.points = {{3577000, -7864000}, {3577500, -7863500}};
    add_feat(mw_short);

    osm2sync::MinimapFeature mw_long;
    mw_long.kind = 1;
    mw_long.layer_type = 0;
    mw_long.name = "I-40";
    mw_long.points = {{3578000, -7865000}, {3582000, -7860000}, {3585000, -7855000}};
    add_feat(mw_long);

    // 2. Service road (style 8) — visible only at L2.
    osm2sync::MinimapFeature svc;
    svc.kind = 1;
    svc.layer_type = 8;
    svc.name = "Alley";
    svc.points = {{3576000, -7862000}, {3576200, -7861800}};
    add_feat(svc);

    // 3. Waterway (kind 1, style 40 -> 'L') — visible up to L10.
    osm2sync::MinimapFeature river;
    river.kind = 1;
    river.layer_type = 40;
    river.name = "Neuse River";
    river.points = {{3575000, -7860000}, {3577000, -7858000}, {3579000, -7856000}};
    add_feat(river);

    // 4. Water polygon with an inner hole (kind 0, style 93 -> 'A').
    osm2sync::MinimapFeature lake;
    lake.kind = 0;
    lake.layer_type = 93;
    lake.name = "Lake Johnson";
    lake.points = {
        {3573000, -7870000},
        {3573000, -7868000},
        {3575000, -7868000},
        {3575000, -7870000},
        {3573000, -7870000},
    };
    lake.inner_rings = {{
        {3573500, -7869500},
        {3573500, -7869000},
        {3574000, -7869000},
        {3574000, -7869500},
        {3573500, -7869500},
    }};
    add_feat(lake);

    // 5. Building polygon (kind 0, style 177 -> 'A') — visible only at L2.
    osm2sync::MinimapFeature bldg;
    bldg.kind = 0;
    bldg.layer_type = 177;
    bldg.name = "Civic Hall";
    bldg.points = {
        {3577100, -7863900},
        {3577100, -7863800},
        {3577200, -7863800},
        {3577200, -7863900},
        {3577100, -7863900},
    };
    add_feat(bldg);

    // 6. Place point (kind 2, style 68 -> 'P').
    osm2sync::MinimapFeature city;
    city.kind = 2;
    city.layer_type = 68;
    city.name = "Raleigh";
    city.points = {{3577960, -7863820}};
    add_feat(city);

    // 7. Extra primary roads spread spatially to force quadtree splitting.
    for (int i = 0; i < 24; ++i) {
        osm2sync::MinimapFeature f;
        f.kind = 1;
        f.layer_type = 3; // primary
        f.name = "Route " + std::to_string(i);
        const std::int32_t base_lat = 3500000 + (i / 6) * 20000;
        const std::int32_t base_lon = -7900000 + (i % 6) * 20000;
        f.points = {{base_lat, base_lon}, {base_lat + 1000, base_lon + 1000}};
        add_feat(f);
    }

    spiller.flush();

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = (tmp_root / "spill").string();
    osm_data.summary.num_buckets = num_buckets;

    osm2sync::MinimapCompiler::compile_all_levels(
        osm_data, (tmp_root / "minimap").string(), /*leaf_target=*/4, /*max_depth=*/12, /*threads=*/6);

    const std::array<int, 12> levels = {2, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14};
    for (int lvl : levels) {
        const fs::path mmd_path = tmp_root / "minimap" / ("D1_L" + std::to_string(lvl) + "_0.mmd");
        ASSERT_TRUE(fs::exists(mmd_path)) << "Missing " << mmd_path;
        auto sections = parse_mmd_sections(mmd_path, lvl);
        EXPECT_FALSE(sections.empty()) << "Empty sections at level " << lvl;
    }

    // Verify L2 contents: service road, building, lake with hole, waterway, place, and only 1 named "I-40:ENG".
    {
        auto l2 = parse_mmd_sections(tmp_root / "minimap" / "D1_L2_0.mmd", 2);
        int i40_named = 0;
        bool found_svc = false;
        bool found_bldg = false;
        bool found_lake_with_hole = false;
        bool found_river = false;
        bool found_city = false;

        for (const auto& s : l2) {
            std::string primary_name;
            for (const auto& a : s.attrs) {
                if (a.type == 0) primary_name = a.text;
            }
            if (s.type == 'R' && primary_name == "I-40:ENG") {
                ++i40_named;
                ASSERT_EQ(s.rings.size(), 1u);
                ASSERT_EQ(s.rings[0].size(), 3u);
                EXPECT_EQ(s.rings[0][0].lat_e5, 3578000);
                EXPECT_EQ(s.rings[0][2].lon_e5, -7855000);
            }
            if (s.type == 'R' && s.style == 8) found_svc = true;
            if (s.type == 'A' && s.style == 177) found_bldg = true;
            if (s.type == 'A' && s.style == 93) {
                found_lake_with_hole = (s.rings.size() == 2u);
            }
            if (s.type == 'L' && s.style == 40) found_river = true;
            if (s.type == 'P' && s.style == 68 && primary_name == "Raleigh") found_city = true;
        }
        EXPECT_EQ(i40_named, 1);
        EXPECT_TRUE(found_svc);
        EXPECT_TRUE(found_bldg);
        EXPECT_TRUE(found_lake_with_hole);
        EXPECT_TRUE(found_river);
        EXPECT_TRUE(found_city);
    }

    // Verify L10 vs L12 filtering: waterway present at L10, absent at L12; service/building absent at both.
    {
        auto l10 = parse_mmd_sections(tmp_root / "minimap" / "D1_L10_0.mmd", 10);
        bool l10_has_river = false;
        for (const auto& s : l10) {
            EXPECT_FALSE(s.type == 'R' && s.style == 8);
            EXPECT_FALSE(s.type == 'A' && s.style == 177);
            if (s.type == 'L' && s.style == 40) l10_has_river = true;
        }
        EXPECT_TRUE(l10_has_river);

        auto l12 = parse_mmd_sections(tmp_root / "minimap" / "D1_L12_0.mmd", 12);
        for (const auto& s : l12) {
            EXPECT_NE(s.type, 'L');
        }
    }

    // Optional reference comparison against /tmp/nc-card-fixed26/Data/minimap/D1_L10_0.mmd if present.
    const fs::path ref_l10("/tmp/nc-card-fixed26/Data/minimap/D1_L10_0.mmd");
    if (fs::exists(ref_l10)) {
        auto ref_sections = parse_mmd_sections(ref_l10, 10, false);
        EXPECT_GT(ref_sections.size(), 100u);
    }

    fs::remove_all(tmp_root, ec);
}

TEST(MinimapCompilerTest, SimplifiesOversizedRingBelowU16CoordCountLimit) {
    const fs::path tmp_root = fs::temp_directory_path() / "osm2sync_minimap_oversized_ring_test";
    std::error_code ec;
    fs::remove_all(tmp_root, ec);
    fs::create_directories(tmp_root / "spill");
    fs::create_directories(tmp_root / "minimap");

    constexpr int num_buckets = 4;
    osm2sync::TileSpillWriter spiller((tmp_root / "spill").string(), "minimap", num_buckets);

    // Build a closed lake polygon with 34,500 distinct non-collinear points
    // (exceeding 32,767 points / 65,534 u16 coord_count) plus a hole ring.
    // Amplitude of 10 (1e-4 deg) exceeds level 2's initial tol=3.0, so without
    // adaptive tolerance increase, >32,767 points would survive and overflow u16.
    osm2sync::MinimapFeature lake;
    lake.kind = 0; // 'A'
    lake.layer_type = 93;
    lake.name = "Oversized Lake";
    constexpr int kTotalPts = 34500;
    lake.points.reserve(kTotalPts + 1);
    for (int i = 0; i < kTotalPts; ++i) {
        const int half = kTotalPts / 2;
        std::int32_t lat = 3640000;
        std::int32_t lon = -7875000;
        if (i < half) {
            lon += i * 2;
            lat += (i % 2 == 0) ? 0 : 10;
        } else {
            int j = i - half;
            lon += (half - 1 - j) * 2;
            lat += 1000 + ((j % 2 == 0) ? 0 : 10);
        }
        lake.points.push_back(osm2sync::FixedPoint{lat, lon});
    }
    lake.points.push_back(lake.points.front());
    lake.inner_rings = {{
        {3640300, -7874000},
        {3640600, -7874000},
        {3640600, -7873000},
        {3640300, -7873000},
        {3640300, -7874000},
    }};

    const std::uint32_t tile = osm2sync::QuadtreeCode::coarse_tile_id(
        lake.points.front().lat_e5, lake.points.front().lon_e5, 8);
    spiller.write_minimap(tile, lake);
    spiller.flush();

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = (tmp_root / "spill").string();
    osm_data.summary.num_buckets = num_buckets;

    osm2sync::MinimapCompiler::compile_all_levels(
        osm_data, (tmp_root / "minimap").string(), /*leaf_target=*/4, /*max_depth=*/12, /*threads=*/2);

    const fs::path l2_path = tmp_root / "minimap" / "D1_L2_0.mmd";
    ASSERT_TRUE(fs::exists(l2_path));
    auto sections = parse_mmd_sections(l2_path, 2);
    bool found_lake = false;
    for (const auto& s : sections) {
        std::string primary_name;
        for (const auto& a : s.attrs) {
            if (a.type == 0) primary_name = a.text;
        }
        if (s.type == 'A' && primary_name == "Oversized Lake") {
            found_lake = true;
            ASSERT_EQ(s.rings.size(), 2u);
            EXPECT_LE(s.rings[0].size(), 32767u);
            EXPECT_GE(s.rings[0].size(), 4u);
            EXPECT_EQ(s.rings[0].front().lat_e5, s.rings[0].back().lat_e5);
            EXPECT_EQ(s.rings[0].front().lon_e5, s.rings[0].back().lon_e5);
            EXPECT_EQ(s.rings[1].size(), 5u);
        }
    }
    EXPECT_TRUE(found_lake);

    fs::remove_all(tmp_root, ec);
}

} // namespace
