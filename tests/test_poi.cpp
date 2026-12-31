#include "osm2sync/codec.hpp"
#include "osm2sync/osm_reader.hpp"
#include "osm2sync/poi_compiler.hpp"
#include "osm2sync/tile_spiller.hpp"
#include "osm2sync/types.hpp"

#include <gtest/gtest.h>
#include <zlib.h>

#include <cstdint>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <string>
#include <vector>

namespace fs = std::filesystem;

namespace {

std::vector<std::uint8_t> read_all(const fs::path& p) {
    std::ifstream f(p, std::ios::binary | std::ios::ate);
    if (!f.is_open()) return {};
    const auto sz = f.tellg();
    std::vector<std::uint8_t> buf(static_cast<std::size_t>(sz));
    f.seekg(0);
    f.read(reinterpret_cast<char*>(buf.data()), sz);
    return buf;
}

std::uint16_t rd_u16(const std::uint8_t* p) {
    return static_cast<std::uint16_t>(p[0] | (static_cast<std::uint16_t>(p[1]) << 8));
}

std::uint32_t rd_u32(const std::uint8_t* p) {
    std::uint32_t v = 0;
    std::memcpy(&v, p, 4);
    return v;
}

std::vector<std::uint8_t> decompress_speller_stream(const std::vector<std::uint8_t>& raw) {
    if (raw.size() < 20) return {};
    EXPECT_EQ(rd_u32(raw.data()), 0xFE46B546u);
    const std::uint32_t dir_off = rd_u32(raw.data() + 4);
    const std::uint32_t stream_len = rd_u32(raw.data() + 8);
    const std::uint32_t page_size = rd_u32(raw.data() + 12);
    const std::uint32_t page_count = rd_u32(raw.data() + 16);
    EXPECT_EQ(page_size, 8192u);
    EXPECT_GE(page_count, 1u);
    EXPECT_GE(raw.size(), 20u + (page_count + 1u) * 4u);

    std::vector<std::uint32_t> offs(page_count + 1u);
    for (std::uint32_t i = 0; i <= page_count; ++i) {
        offs[i] = rd_u32(raw.data() + 20u + i * 4u);
    }
    EXPECT_EQ(dir_off, offs[page_count] + 8u);

    std::vector<std::uint8_t> logical;
    logical.reserve(page_count * page_size);
    for (std::uint32_t p = 0; p < page_count; ++p) {
        const std::uint32_t s = offs[p] + 8u;
        const std::uint32_t e = offs[p + 1u] + 8u;
        EXPECT_GT(e, s);
        EXPECT_LE(e, raw.size());
        std::vector<std::uint8_t> page(page_size);
        uLongf dest_len = page_size;
        const int rc = ::uncompress(page.data(), &dest_len, raw.data() + s, static_cast<uLong>(e - s));
        EXPECT_EQ(rc, Z_OK);
        EXPECT_EQ(dest_len, page_size);
        logical.insert(logical.end(), page.begin(), page.end());
    }
    if (stream_len <= logical.size()) {
        logical.resize(stream_len);
    }
    return logical;
}

} // namespace

TEST(PoiCompilerTest, EmptyPoisWritesBootValidTmdbDir) {
    const fs::path tmp = fs::temp_directory_path() / "osm2sync_test_poi_empty";
    fs::remove_all(tmp);
    fs::create_directories(tmp);

    const fs::path tmdb_dir = tmp / "Data" / "tmdb";
    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = (tmp / "work").string();
    osm_data.summary.num_buckets = 4;
    osm_data.summary.min_lat_e5 = 3570000;
    osm_data.summary.min_lon_e5 = -7870000;
    osm_data.summary.max_lat_e5 = 3585000;
    osm_data.summary.max_lon_e5 = -7855000;

    osm2sync::RegionProfile profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");
    osm2sync::CompileConfig cfg;
    cfg.default_country = "USA";
    cfg.default_state = "NC";
    cfg.default_city = "Raleigh";

    const auto summary = osm2sync::PoiCompiler::compile(osm_data, tmdb_dir.string(), profile, cfg);
    EXPECT_EQ(summary.poi_count, 0u);

    EXPECT_TRUE(fs::exists(tmdb_dir / "data_version.xml"));
    EXPECT_TRUE(fs::exists(tmdb_dir / "version.txt"));
    EXPECT_TRUE(fs::exists(tmdb_dir / "poi_data_config.xml"));
    EXPECT_TRUE(fs::exists(tmdb_dir / "fuzzyconfig_wolverine_nauc.xml"));
    EXPECT_TRUE(fs::exists(tmdb_dir / "md5manifest.txt"));
    EXPECT_TRUE(fs::exists(tmdb_dir / "ENG" / "0.tmdb"));

    const auto dict = read_all(tmdb_dir / profile.poi_dict_filename());
    ASSERT_GE(dict.size(), 4u);
    EXPECT_EQ(rd_u32(dict.data()), dict.size() - 4u);

    const auto tree = read_all(tmdb_dir / profile.category_tree_filename());
    ASSERT_GE(tree.size(), 16u);
    EXPECT_EQ(rd_u32(tree.data()), 176u);
    EXPECT_EQ(rd_u32(tree.data() + 4), 3u);

    const auto master = read_all(tmdb_dir / profile.master_tmdb_filename());
    ASSERT_GE(master.size(), 76u);
    EXPECT_EQ(master[0], 0xFEu);
    EXPECT_EQ(master[1], 'D');
    EXPECT_EQ(master[2], 'M');
    EXPECT_EQ(master[3], 'T');
    EXPECT_EQ(rd_u32(master.data() + 24), master.size() - 16u);

    fs::remove_all(tmp);
}

TEST(PoiCompilerTest, CompilesPoisAndVerifiesAllHeadersAndRecords) {
    const fs::path tmp = fs::temp_directory_path() / "osm2sync_test_poi_full";
    fs::remove_all(tmp);
    const fs::path work_dir = tmp / "work";
    const fs::path tmdb_dir = tmp / "Data" / "tmdb";
    fs::create_directories(work_dir);

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = work_dir.string();
    osm_data.summary.num_buckets = 4;
    osm_data.summary.min_lat_e5 = 3570000;
    osm_data.summary.min_lon_e5 = -7870000;
    osm_data.summary.max_lat_e5 = 3585000;
    osm_data.summary.max_lon_e5 = -7855000;

    // Add a place point to admin_index so missing city is resolved via lookup_city()
    osm_data.admin_index.add_place_point("Cary", 3579000, -7878000, 10);
    osm_data.admin_index.build_index();

    // Write 80 POIs (> 64 to exercise both FlatTrieBlock and PrefixTrieBlock)
    {
        osm2sync::TileSpillWriter writer(work_dir.string(), "poi", 4);
        for (int i = 0; i < 80; ++i) {
            osm2sync::PoiRecord p;
            p.osm_id = 1000 + i;
            p.lat_e5 = 3575000 + i * 100;
            p.lon_e5 = -7865000 + i * 100;
            p.name = (i % 2 == 0) ? ("Cafe Alpha " + std::to_string(i)) : ("Shell Station " + std::to_string(i));
            p.category_key = "amenity";
            p.category_val = (i % 2 == 0) ? "cafe" : "fuel";
            if (i % 3 == 0) {
                p.phone = "919-555-01" + std::to_string(10 + (i % 90));
            }
            if (i % 4 == 0) {
                p.house_number = std::to_string(100 + i);
                p.street = "Main St";
            }
            if (i % 5 == 0) {
                p.state = "North Carolina";
                p.country = "United States";
            } else if (i % 5 == 1) {
                p.state = "US-NC";
                p.country = "us";
            } else if (i % 5 == 2) {
                p.state = "N.C.";
                p.country = "USA";
            } else if (i % 5 == 3) {
                p.state = "nc";
                p.country = "u.s.a.";
            } else {
                p.state = "NC";
                p.country = "US";
            }
            // Leave p.city empty for half of the POIs to test lookup_city()
            if (i % 2 == 1) {
                p.city = "Raleigh";
            }
            writer.write_poi(static_cast<std::uint32_t>(i % 4), p);
        }
        writer.flush();
    }

    osm2sync::RegionProfile profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");
    osm2sync::CompileConfig cfg;
    cfg.default_country = "USA";
    cfg.default_state = "NC";
    cfg.default_city = "Raleigh";

    const auto summary = osm2sync::PoiCompiler::compile(osm_data, tmdb_dir.string(), profile, cfg);
    EXPECT_EQ(summary.poi_count, 80u);

    // 1. Verify poi_nauc.dict
    {
        const auto dict = read_all(tmdb_dir / profile.poi_dict_filename());
        ASSERT_GE(dict.size(), 4u);
        EXPECT_EQ(rd_u32(dict.data()), dict.size() - 4u);
        std::size_t pos = 4;
        std::uint32_t expected_sym = 1;
        while (pos < dict.size()) {
            const char* s = reinterpret_cast<const char*>(dict.data() + pos);
            const std::size_t slen = std::strlen(s);
            ASSERT_LE(pos + slen + 5, dict.size());
            const std::uint32_t sym = rd_u32(dict.data() + pos + slen + 1);
            EXPECT_EQ(sym, expected_sym++);
            pos += slen + 5;
        }
        EXPECT_GT(expected_sym, 64u);
    }

    // 2. Verify category_tree_wolverine_nauc.map
    {
        const auto tree = read_all(tmdb_dir / profile.category_tree_filename());
        ASSERT_GE(tree.size(), 16u);
        const std::uint32_t num_cats = rd_u32(tree.data());
        const std::uint32_t num_langs = rd_u32(tree.data() + 4);
        const std::uint32_t first_lang_off = rd_u32(tree.data() + 8);
        EXPECT_EQ(num_cats, 176u);
        EXPECT_EQ(num_langs, 3u);
        EXPECT_EQ(first_lang_off % 8u, 0u);
        // Root row is last row
        const std::size_t root_off = 16u + num_langs * 12u + (num_cats - 1u) * 12u;
        EXPECT_EQ(rd_u32(tree.data() + root_off), 65535u);
        EXPECT_EQ(rd_u32(tree.data() + root_off + 4), 0u);
        EXPECT_EQ(rd_u16(tree.data() + root_off + 8), 12u);
    }

    // 3. Verify poi_data_nauc.tmdb (PF)
    {
        const auto pf = read_all(tmdb_dir / profile.master_tmdb_filename());
        ASSERT_GE(pf.size(), 90u);
        EXPECT_EQ(pf[0], 0xFEu);
        EXPECT_EQ(pf[1], 'D');
        EXPECT_EQ(pf[2], 'M');
        EXPECT_EQ(pf[3], 'T');
        EXPECT_EQ(rd_u32(pf.data() + 16), 28u);
        EXPECT_EQ(rd_u32(pf.data() + 20), 30u);
        const std::uint32_t footer_off = rd_u32(pf.data() + 24);
        EXPECT_EQ(footer_off, pf.size() - 16u);
        EXPECT_EQ(rd_u16(pf.data() + 30), 1u);
        EXPECT_STREQ(reinterpret_cast<const char*>(pf.data() + 32), "PF");
        EXPECT_EQ(rd_u32(pf.data() + 48), 52u);
        const std::uint32_t trailing_off = rd_u32(pf.data() + 72);
        EXPECT_GT(trailing_off, 76u);
        EXPECT_LT(trailing_off, footer_off);
        EXPECT_EQ(pf[76], 14u); // NAUC attribute_count
        EXPECT_EQ(pf[trailing_off], 2u); // SpatialIndexTwoLevel variant
        const std::uint32_t row_count = rd_u32(pf.data() + trailing_off + 42);
        EXPECT_EQ(row_count, 1u); // 80 <= 256 POIs per cell
        const std::uint32_t cell_off = rd_u32(pf.data() + trailing_off + 54);
        EXPECT_EQ(rd_u32(pf.data() + cell_off + 16), 80u); // record_count == 80
    }

    // 4. Verify all three speller indexes
    {
        const auto instate_raw = read_all(tmdb_dir / profile.instate_speller_filename());
        const auto instate = decompress_speller_stream(instate_raw);
        ASSERT_GE(instate.size(), 12u);
        const std::uint32_t rem_dir = rd_u32(instate.data());
        EXPECT_GT(rem_dir, 0u);
        EXPECT_EQ(rd_u32(instate.data() + 4), 1u); // 1 country (USA)
        // Country row: 4-byte code ("USA\0") + 4-byte lang_count (1)
        EXPECT_EQ(std::string(reinterpret_cast<const char*>(instate.data() + 8), 3), "USA");
        EXPECT_EQ(rd_u32(instate.data() + 12), 1u);
        // Lang row: 4-byte code + 4-byte state_count (1, all variants normalized to "NC")
        EXPECT_EQ(rd_u32(instate.data() + 20), 1u);
        EXPECT_STREQ(reinterpret_cast<const char*>(instate.data() + 24), "NC");
    }
    {
        const auto nearby_raw = read_all(tmdb_dir / profile.nearby_speller_filename());
        const auto nearby = decompress_speller_stream(nearby_raw);
        ASSERT_GE(nearby.size(), 66u);
        EXPECT_STREQ(reinterpret_cast<const char*>(nearby.data()), "20250101001");
        EXPECT_EQ(nearby[64], 0x00u);
        EXPECT_EQ(nearby[65], 0x01u);
    }
    {
        const auto phone_raw = read_all(tmdb_dir / profile.phone_speller_filename());
        const auto phone = decompress_speller_stream(phone_raw);
        ASSERT_GE(phone.size(), 74u);
        EXPECT_EQ(std::string(reinterpret_cast<const char*>(phone.data()), 10), "2025010101");
        EXPECT_STREQ(reinterpret_cast<const char*>(phone.data() + 10), "Phone Number Version");
        EXPECT_EQ(rd_u32(phone.data() + 60), 1u);
        EXPECT_EQ(rd_u32(phone.data() + 64), 72u);
        EXPECT_GT(rd_u32(phone.data() + 68), 0u);
        EXPECT_EQ(phone[72], 0x00u);
        EXPECT_EQ(phone[73], 0x01u);
    }

    // 5. Verify locale PI TMDBs (0.tmdb + category 48.tmdb + 60.tmdb + parent 1001.tmdb + 1003.tmdb)
    for (const auto& lang : profile.locale_dirs) {
        EXPECT_TRUE(fs::exists(tmdb_dir / lang / "0.tmdb"));
        EXPECT_TRUE(fs::exists(tmdb_dir / lang / "48.tmdb"));
        EXPECT_TRUE(fs::exists(tmdb_dir / lang / "60.tmdb"));
        EXPECT_TRUE(fs::exists(tmdb_dir / lang / "1001.tmdb"));
        EXPECT_TRUE(fs::exists(tmdb_dir / lang / "1003.tmdb"));
    }

    const auto pi = read_all(tmdb_dir / "ENG" / "48.tmdb");
    ASSERT_GE(pi.size(), 260u);
    EXPECT_STREQ(reinterpret_cast<const char*>(pi.data() + 32), "PI");
    EXPECT_EQ(pi[76], 2u);
    EXPECT_EQ(rd_u16(pi.data() + 249), 1u);
    EXPECT_STREQ(reinterpret_cast<const char*>(pi.data() + 251), "ENG");

    fs::remove_all(tmp);
}

TEST(PoiCompilerTest, NormalizesMistaggedCountryNcAndGarbledStateInInstateSpeller) {
    const fs::path tmp = fs::temp_directory_path() / "osm2sync_test_poi_admin_norm";
    fs::remove_all(tmp);
    const fs::path work_dir = tmp / "work";
    const fs::path tmdb_dir = tmp / "Data" / "tmdb";
    fs::create_directories(work_dir);

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = work_dir.string();
    osm_data.summary.num_buckets = 1;
    osm_data.summary.min_lat_e5 = 3570000;
    osm_data.summary.min_lon_e5 = -7870000;
    osm_data.summary.max_lat_e5 = 3585000;
    osm_data.summary.max_lon_e5 = -7855000;

    {
        osm2sync::TileSpillWriter writer(work_dir.string(), "poi", 1);
        auto add_poi = [&](std::int64_t id, const char* name, const char* country, const char* state) {
            osm2sync::PoiRecord p;
            p.osm_id = id;
            p.lat_e5 = 3577000 + static_cast<std::int32_t>(id);
            p.lon_e5 = -7863000;
            p.name = name;
            p.category_key = "amenity";
            p.category_val = "cafe";
            p.city = "Raleigh";
            p.country = country;
            p.state = state;
            writer.write_poi(0, p);
        };
        add_poi(1, "Normal Poi", "USA", "NC");
        add_poi(2, "Mistagged Country Raw", "NC", "NC");
        add_poi(3, "Mistagged Country Ncl", "NCL", "NC");
        add_poi(4, "Mistagged Country Ncl Empty State", "NCL", "");
        add_poi(5, "Garbled State 2NC", "USA", "2NC");
        add_poi(6, "Garbled State Typo", "USA", "North Carolnia");
        writer.flush();
    }

    osm2sync::RegionProfile profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");
    osm2sync::CompileConfig cfg;
    cfg.default_country = "USA";
    cfg.default_state = "NC";
    cfg.default_city = "Raleigh";

    const auto summary = osm2sync::PoiCompiler::compile(osm_data, tmdb_dir.string(), profile, cfg);
    EXPECT_EQ(summary.poi_count, 6u);

    const auto instate_raw = read_all(tmdb_dir / profile.instate_speller_filename());
    const auto instate = decompress_speller_stream(instate_raw);
    ASSERT_GE(instate.size(), 28u);
    EXPECT_EQ(rd_u32(instate.data() + 4), 1u); // Only 1 country (USA), no NCL
    EXPECT_EQ(std::string(reinterpret_cast<const char*>(instate.data() + 8), 3), "USA");
    EXPECT_EQ(rd_u32(instate.data() + 12), 1u); // 1 lang (ENG)
    EXPECT_EQ(rd_u32(instate.data() + 20), 1u); // Only 1 state (NC), no 2NC
    EXPECT_STREQ(reinterpret_cast<const char*>(instate.data() + 24), "NC");

    fs::remove_all(tmp);
}
