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
    std::filesystem::remove_all(tmp_root);
}

TEST(LmoreCompilerTest, NonbaseIncomingOwnedEdgePreservesOwnerAndOppBearings) {
    namespace fs = std::filesystem;
    fs::path tmp_root = fs::temp_directory_path() / "test_lmore_bearings";
    fs::remove_all(tmp_root);
    fs::create_directories(tmp_root / "work");
    fs::create_directories(tmp_root / "lmore");

    osm2sync::CompileConfig cfg;
    cfg.work_dir = (tmp_root / "work").string();
    cfg.enable_shortcuts = true;
    auto profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = cfg.work_dir;
    osm_data.summary.num_buckets = 1;
    osm_data.summary.min_lat_e5 = 3522000;
    osm_data.summary.max_lat_e5 = 3525000;
    osm_data.summary.min_lon_e5 = -8104000;
    osm_data.summary.max_lon_e5 = -8103000;

    // Chain of bidirectional road_type=2/3 segments so CH contraction promotes nodes
    // and emits both outgoing (fwd) and incoming (rev) owned edges on non-base nodes.
    std::vector<osm2sync::RoadSegment> roads = {
        make_road(1001, 100, 101, 3524000, -8103500, 3523500, -8103300, 2, 65, "R L Stowe Rd", "NC 273"),
        make_road(1002, 101, 102, 3523500, -8103300, 3523000, -8103100, 2, 65, "R L Stowe Rd", "NC 273"),
        make_road(1003, 102, 103, 3523000, -8103100, 3522500, -8103400, 2, 65, "R L Stowe Rd", "NC 273"),
        make_road(1004, 103, 104, 3522500, -8103400, 3522000, -8103600, 2, 65, "S Point Rd", "NC 273"),
        make_road(1005, 100, 105, 3524000, -8103500, 3524500, -8103200, 3, 65, "Keener Blvd", "NC 273"),
        make_road(1006, 104, 106, 3522000, -8103600, 3521500, -8103500, 3, 65, "S Point Rd", "NC 273"),
    };
    for (auto& r : roads) r.flags = 0x00;

    {
        osm2sync::TileSpillWriter writer(cfg.work_dir, "roads", 1);
        for (const auto& r : roads) writer.write_road(0, r);
        writer.flush();
    }
    osm_data.summary.road_segments = roads.size();

    auto res = osm2sync::LmoreCompiler::build_to_directory(
        osm_data, (tmp_root / "lmore").string(), profile, cfg);
    ASSERT_GT(res.nonbase_record_count, 0u);

    auto sec = read_file_bytes(tmp_root / "lmore" / "second_index.binary");
    ASSERT_GE(sec.size(), 32u);

    auto read_u128 = [](const std::uint8_t* p, std::size_t& off) {
        std::uint64_t v = 0;
        while (true) {
            std::uint8_t b = p[off++];
            v = (v << 7) | (b & 0x7Fu);
            if ((b & 0x80u) != 0) break;
        }
        return v;
    };

    bool checked_pair = false;
    for (std::size_t r = 0; r + 32 <= sec.size(); r += 32) {
        std::uint32_t key_hi = read_u32_le(sec.data() + r + 4);
        int fam = static_cast<int>((key_hi >> 26) & 0xFu);
        if (fam == 0) continue;
        std::uint32_t d_off = read_u32_le(sec.data() + r + 8);
        std::uint32_t d_len = read_u32_le(sec.data() + r + 12);
        if (d_len == 0) continue;

        auto df = read_file_bytes(tmp_root / "lmore" / ("data.binary" + std::to_string(fam)));
        ASSERT_LE(d_off + d_len, df.size());
        const std::uint8_t* s = df.data() + d_off;
        std::size_t pos = 4;
        (void)read_u128(s, pos);
        (void)read_u128(s, pos);
        std::uint8_t rc = s[pos++], ra = s[pos++], rb = s[pos++];
        pos++; // cutoff
        int cnt = (rc == 0) ? 256 : rc;
        int ca = ra;
        int cb = (cnt == 256 && ra == 0 && rb == 0) ? 256 : rb;
        std::vector<std::uint32_t> offs(cnt);
        for (int i = 0; i < cnt; ++i) {
            int w = (i < ca) ? 1 : ((i < ca + cb) ? 2 : 3);
            std::uint32_t v = 0;
            for (int j = 0; j < w; ++j) v |= static_cast<std::uint32_t>(s[pos++]) << (8 * j);
            offs[i] = v;
        }
        std::size_t tend = pos;
        for (int i = 0; i < cnt; ++i) {
            const std::uint8_t* nb = s + tend + (i == 0 ? 0 : offs[i - 1]);
            std::size_t np = 0;
            np += 2; // group1, group2
            std::uint8_t og1 = nb[np++], og2 = nb[np++];
            int tot_own = og1 + og2;
            std::vector<std::uint8_t> blens(tot_own);
            for (int j = 0; j < tot_own; ++j) {
                blens[j] = nb[np];
                np += 2;
            }
            int blen = nb[np++] & 0x3F;
            np += blen;
            (void)read_u128(nb, np);
            (void)read_u128(nb, np);
            if (og1 >= 1 && og2 >= 1) {
                // Match outgoing and incoming owned edges to the same target (rec_delta, target_ord)
                for (int i1 = 0; i1 < og1; ++i1) {
                    std::size_t off1 = np;
                    for (int k = 0; k < i1; ++k) off1 += blens[k];
                    const std::uint8_t* eb_out = nb + off1;
                    for (int i2 = og1; i2 < tot_own; ++i2) {
                        std::size_t off2 = np;
                        for (int k = 0; k < i2; ++k) off2 += blens[k];
                        const std::uint8_t* eb_in = nb + off2;
                        if (eb_out[2] == eb_in[2] && (eb_out[1] & 0x80u) == (eb_in[1] & 0x80u)) {
                            std::uint8_t out_owner_b = eb_out[0] & 0x7Fu;
                            std::uint8_t out_opp_b = eb_out[1] & 0x7Fu;
                            std::uint8_t in_owner_b = eb_in[0] & 0x7Fu;
                            std::uint8_t in_opp_b = eb_in[1] & 0x7Fu;
                            if (out_owner_b != out_opp_b) {
                                EXPECT_EQ(in_owner_b, out_owner_b);
                                EXPECT_EQ(in_opp_b, out_opp_b);
                                checked_pair = true;
                            }
                        }
                    }
                }
            }
        }
    }
    EXPECT_TRUE(checked_pair);
    std::filesystem::remove_all(tmp_root);
}

TEST(LmoreTest, CanonicalStreetKeyAttachesHouseRangesAcrossAbbreviations) {
    namespace fs = std::filesystem;
    fs::path tmp = fs::temp_directory_path() / "osm2sync_test_lmore_hr";
    fs::remove_all(tmp);
    fs::create_directories(tmp);

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.num_buckets = 1;
    osm_data.summary.road_segments = 1;
    osm_data.summary.address_points = 2;
    osm_data.summary.work_dir = tmp.string();

    {
        osm2sync::TileSpillWriter road_spiller(tmp.string(), "roads", 1);
        osm2sync::RoadSegment seg;
        seg.osm_way_id = 42;
        seg.start_node_id = 1;
        seg.end_node_id = 2;
        seg.name = "Pinnacle Center Drive";
        seg.city = "Apex";
        seg.road_type = 6;
        seg.speed_class = 7;
        seg.speed_limit_kph = 40;
        seg.points = {{3571900, -7882260}, {3572000, -7882260}};
        road_spiller.write_road(0, seg);
        road_spiller.flush();

        osm2sync::TileSpillWriter addr_spiller(tmp.string(), "addr", 1);
        osm2sync::AddressPoint ap1;
        ap1.house_number = "1701";
        ap1.street = "PINNACLE CENTER DR";
        ap1.city = "Apex";
        ap1.lat_e5 = 3571920;
        ap1.lon_e5 = -7882250;
        addr_spiller.write_address(0, ap1);

        osm2sync::AddressPoint ap2 = ap1;
        ap2.house_number = "1760";
        ap2.lat_e5 = 3571980;
        addr_spiller.write_address(0, ap2);
        addr_spiller.flush();
    }

    osm2sync::CompileConfig cfg;
    cfg.work_dir = tmp.string();
    cfg.enable_shortcuts = false;
    osm2sync::RegionProfile profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");
    fs::path out_dir = tmp / "lmore_data";
    auto res = osm2sync::LmoreCompiler::build_to_directory(osm_data, out_dir.string(), profile, cfg);
    EXPECT_GT(res.record_count, 0u);

    std::ifstream tfs(out_dir / "tables.binary", std::ios::binary | std::ios::ate);
    ASSERT_TRUE(tfs.is_open());
    EXPECT_GT(tfs.tellg(), 0);

    // Verify common_data.binary section 8 entries have non-zero direction (bits 13..12 != 0),
    // valid priority (bits 10..8 in 1..5), and local road class (4) for road_type=6.
    auto common_bytes = read_file_bytes(out_dir / "common_data.binary");
    ASSERT_GE(common_bytes.size(), 80u);
    std::uint32_t sec8_cnt = read_u32_le(common_bytes.data() + 8 * 8);
    std::uint32_t sec8_len = read_u32_le(common_bytes.data() + 8 * 8 + 4);
    EXPECT_EQ(sec8_cnt, 72u);
    EXPECT_EQ(sec8_len, 144u);
    std::size_t sec8_off = 80;
    for (int si = 0; si < 8; ++si) {
        sec8_off += read_u32_le(common_bytes.data() + si * 8 + 4);
    }
    ASSERT_LE(sec8_off + sec8_len, common_bytes.size());
    for (std::uint32_t i = 0; i < sec8_cnt; ++i) {
        std::uint16_t v = static_cast<std::uint16_t>(common_bytes[sec8_off + i * 2]) |
                          (static_cast<std::uint16_t>(common_bytes[sec8_off + i * 2 + 1]) << 8);
        EXPECT_NE((v >> 12) & 3u, 0u);
        std::uint16_t prio = (v >> 8) & 7u;
        EXPECT_GE(prio, 1u);
        EXPECT_LE(prio, 5u);
        EXPECT_NE((v >> 4) & 0xFu, 0u);
    }
    // road_type=6, fow=1 (idx 0), bidirectional (dir_idx 0) -> index 6*9 = 54
    std::uint16_t local_bidir = static_cast<std::uint16_t>(common_bytes[sec8_off + 54 * 2]) |
                                (static_cast<std::uint16_t>(common_bytes[sec8_off + 54 * 2 + 1]) << 8);
    EXPECT_EQ(local_bidir & 0xFu, 4u);
    EXPECT_EQ((local_bidir >> 4) & 0xFu, 1u);
    EXPECT_EQ((local_bidir >> 12) & 3u, 3u);

    fs::remove_all(tmp);
}

TEST(LmoreCompilerTest, NonbaseNodeEdgeCountsStayWithin7BitLimit) {
    namespace fs = std::filesystem;
    fs::path tmp_root = fs::temp_directory_path() / "test_lmore_7bit_edge_cap";
    fs::remove_all(tmp_root);
    fs::create_directories(tmp_root / "work");
    fs::create_directories(tmp_root / "lmore");

    osm2sync::CompileConfig cfg;
    cfg.work_dir = (tmp_root / "work").string();
    cfg.enable_shortcuts = true;
    auto profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    // Build a hub node (id=1) with 50 arterial branches, each splitting at a deg-3
    // node m_i into two distinct targets a_i and b_i. Uncapped contraction of all
    // m_i nodes would give hub 1: 50 base + 100 shortcut = 150 edges (> 127).
    std::vector<osm2sync::RoadSegment> roads;
    std::uint64_t next_id = 1;
    const std::int32_t hub_lat = 3578000;
    const std::int32_t hub_lon = -7864000;
    for (int i = 0; i < 50; ++i) {
        std::uint64_t m_id = 1000 + i;
        std::uint64_t a_id = 2000 + i;
        std::uint64_t b_id = 3000 + i;
        std::int32_t m_lat = hub_lat + (i + 1) * 50;
        std::int32_t m_lon = hub_lon + (i % 7) * 50;
        roads.push_back(make_road(next_id++, 1, m_id, hub_lat, hub_lon, m_lat, m_lon, 2, 80, "Hub Arterial"));
        roads.push_back(make_road(next_id++, m_id, a_id, m_lat, m_lon, m_lat + 30, m_lon + 20, 2, 80, "Branch A"));
        roads.push_back(make_road(next_id++, m_id, b_id, m_lat, m_lon, m_lat + 30, m_lon - 20, 2, 80, "Branch B"));
        // Connect a_i -> b_i so neither is a dead-end and shortcuts can't be pruned as dead-end.
        roads.push_back(make_road(next_id++, a_id, b_id, m_lat + 30, m_lon + 20, m_lat + 30, m_lon - 20, 2, 80, "Cross Link"));
    }
    for (auto& r : roads) r.flags = 0x00;

    {
        osm2sync::TileSpillWriter writer(cfg.work_dir, "roads", 1);
        for (const auto& r : roads) writer.write_road(0, r);
        writer.flush();
    }

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = cfg.work_dir;
    osm_data.summary.num_buckets = 1;
    osm_data.summary.road_segments = roads.size();
    osm_data.summary.min_lat_e5 = hub_lat;
    osm_data.summary.max_lat_e5 = hub_lat + 50 * 50 + 100;
    osm_data.summary.min_lon_e5 = hub_lon - 100;
    osm_data.summary.max_lon_e5 = hub_lon + 400;

    auto res = osm2sync::LmoreCompiler::build_to_directory(
        osm_data, (tmp_root / "lmore").string(), profile, cfg);
    ASSERT_GT(res.nonbase_record_count, 0u);

    auto sec = read_file_bytes(tmp_root / "lmore" / "second_index.binary");
    ASSERT_GE(sec.size(), 32u);
    auto read_u128 = [](const std::uint8_t* p, std::size_t& off) {
        std::uint64_t v = 0;
        while (true) {
            std::uint8_t b = p[off++];
            v = (v << 7) | (b & 0x7Fu);
            if ((b & 0x80u) != 0) break;
        }
        return v;
    };

    for (std::size_t r = 0; r + 32 <= sec.size(); r += 32) {
        std::uint32_t key_hi = read_u32_le(sec.data() + r + 4);
        int fam = static_cast<int>((key_hi >> 26) & 0xFu);
        if (fam == 0) continue;
        std::uint32_t d_off = read_u32_le(sec.data() + r + 8);
        std::uint32_t d_len = read_u32_le(sec.data() + r + 12);
        if (d_len == 0) continue;

        auto df = read_file_bytes(tmp_root / "lmore" / ("data.binary" + std::to_string(fam)));
        ASSERT_LE(d_off + d_len, df.size());
        const std::uint8_t* s = df.data() + d_off;
        std::size_t pos = 4;
        (void)read_u128(s, pos);
        (void)read_u128(s, pos);
        std::uint8_t rc = s[pos++], ra = s[pos++], rb = s[pos++];
        pos++; // cutoff
        int cnt = (rc == 0) ? 256 : rc;
        int ca = ra;
        int cb = (cnt == 256 && ra == 0 && rb == 0) ? 256 : rb;
        std::vector<std::uint32_t> offs(cnt);
        for (int i = 0; i < cnt; ++i) {
            int w = (i < ca) ? 1 : ((i < ca + cb) ? 2 : 3);
            std::uint32_t v = 0;
            for (int j = 0; j < w; ++j) v |= static_cast<std::uint32_t>(s[pos++]) << (8 * j);
            offs[i] = v;
        }
        std::size_t tend = pos;
        for (int i = 0; i < cnt; ++i) {
            const std::uint8_t* nb = s + tend + (i == 0 ? 0 : offs[i - 1]);
            EXPECT_EQ(nb[0] & 0x80u, 0u);
            EXPECT_EQ(nb[1] & 0x80u, 0u);
            std::uint8_t g1 = nb[0] & 0x7Fu;
            std::uint8_t g2 = nb[1] & 0x7Fu;
            std::uint8_t og1 = nb[2];
            std::uint8_t og2 = nb[3];
            EXPECT_LE(g1, 127u);
            EXPECT_LE(g2, 127u);
            EXPECT_LE(og1, g1);
            EXPECT_LE(og2, g2);
        }
    }

    std::filesystem::remove_all(tmp_root);
}

TEST(LmoreCompilerTest, MultiBucketHouseRangesAttachToExactSegment) {
    const std::filesystem::path tmp_root = std::filesystem::temp_directory_path() / "lmore_multibucket_hr";
    std::filesystem::remove_all(tmp_root);
    osm2sync::CompileConfig cfg;
    cfg.work_dir = (tmp_root / "work").string();
    cfg.enable_shortcuts = false;
    auto profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    osm2sync::RoadSegment r0{};
    r0.osm_way_id = 1001;
    r0.start_node_id = 1;
    r0.end_node_id = 2;
    r0.name = "Alpha Rd";
    r0.road_type = 5;
    r0.points = {{3520000, -8100000}, {3520100, -8100000}};

    osm2sync::RoadSegment r1{};
    r1.osm_way_id = 1002;
    r1.start_node_id = 2;
    r1.end_node_id = 3;
    r1.name = "Beta Rd";
    r1.road_type = 5;
    r1.points = {{3520100, -8100000}, {3520200, -8100000}};

    osm2sync::RoadSegment r2{};
    r2.osm_way_id = 1003;
    r2.start_node_id = 4;
    r2.end_node_id = 5;
    r2.name = "Gamma Ct";
    r2.road_type = 5;
    r2.city = "Belmont";
    r2.points = {{3522898, -8102252}, {3522937, -8102167}};

    osm2sync::AddressPoint a1{};
    a1.house_number = "6300";
    a1.street = "GAMMA COURT";
    a1.city = "BELMONT";
    a1.lat_e5 = 3522941;
    a1.lon_e5 = -8102227;

    osm2sync::AddressPoint a2{};
    a2.house_number = "6305";
    a2.street = "GAMMA COURT";
    a2.city = "BELMONT";
    a2.lat_e5 = 3522869;
    a2.lon_e5 = -8102231;

    {
        osm2sync::TileSpillWriter rw(cfg.work_dir, "roads", 2);
        rw.write_road(0, r0);
        rw.write_road(0, r1);
        rw.write_road(1, r2);
        rw.flush();
    }
    {
        osm2sync::TileSpillWriter aw(cfg.work_dir, "addr", 2);
        aw.write_address(1, a1);
        aw.write_address(1, a2);
        aw.flush();
    }

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = cfg.work_dir;
    osm_data.summary.num_buckets = 2;
    osm_data.summary.road_segments = 3;
    osm_data.summary.address_points = 2;
    osm_data.summary.min_lat_e5 = 3519000;
    osm_data.summary.max_lat_e5 = 3524000;
    osm_data.summary.min_lon_e5 = -8103000;
    osm_data.summary.max_lon_e5 = -8099000;

    auto res = osm2sync::LmoreCompiler::build_to_directory(
        osm_data, (tmp_root / "lmore").string(), profile, cfg);
    ASSERT_EQ(res.house_range_count, 1u);

    auto sec = read_file_bytes(tmp_root / "lmore" / "second_index.binary");
    auto attr = read_file_bytes(tmp_root / "lmore" / "shapes_attribute.binary");
    bool found_gamma_with_range = false;
    bool found_beta_empty = false;
    for (std::size_t r = 0; r + 32 <= sec.size(); r += 32) {
        std::uint32_t key_hi = read_u32_le(sec.data() + r + 4);
        int fam = static_cast<int>((key_hi >> 26) & 0xFu);
        if (fam != 0) continue;
        std::uint32_t a_off = read_u32_le(sec.data() + r + 24);
        std::uint32_t a_len = read_u32_le(sec.data() + r + 28);
        if (a_len == 0) continue;
        std::vector<std::uint8_t> decomp(262144);
        std::size_t out_n = 0;
        auto* dec = libdeflate_alloc_decompressor();
        auto dres = libdeflate_zlib_decompress(dec, attr.data() + a_off, a_len, decomp.data(), decomp.size(), &out_n);
        libdeflate_free_decompressor(dec);
        ASSERT_EQ(dres, LIBDEFLATE_SUCCESS);
        std::string s(decomp.begin(), decomp.begin() + static_cast<std::ptrdiff_t>(out_n));
        if (s.find("Gamma Ct") != std::string::npos) {
            // 0x1b 0xc0 <name_idx=0x80> <admin_idx=0x80> <bits414...>
            auto pos = s.find(std::string("\x1b\xc0\x80\x80", 4));
            ASSERT_NE(pos, std::string::npos);
            ASSERT_GT(s.size(), pos + 5);
            // Non-empty bits414 must not be 01 00
            EXPECT_FALSE(static_cast<unsigned char>(s[pos + 4]) == 0x01 &&
                         static_cast<unsigned char>(s[pos + 5]) == 0x00);
            found_gamma_with_range = true;
        }
        if (s.find("Beta Rd") != std::string::npos) {
            auto pos = s.find(std::string("\x1b\xc0\x81\x80\x01\x00", 6));
            if (pos != std::string::npos) found_beta_empty = true;
        }
    }
    EXPECT_TRUE(found_gamma_with_range);
    EXPECT_TRUE(found_beta_empty);

    std::filesystem::remove_all(tmp_root);
}

TEST(LmoreCompilerTest, Level0DistanceBudgetHasMultiKilometreFloor) {
    const std::filesystem::path tmp_root = std::filesystem::temp_directory_path() / "lmore_l0_budget";
    std::filesystem::remove_all(tmp_root);
    osm2sync::CompileConfig cfg;
    cfg.work_dir = (tmp_root / "work").string();
    cfg.enable_shortcuts = true;
    auto profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    osm2sync::RoadSegment r0{};
    r0.osm_way_id = 2001;
    r0.start_node_id = 10;
    r0.end_node_id = 11;
    r0.name = "I-85";
    r0.road_type = 0;
    r0.points = {{3526699, -8114501}, {3526528, -8113673}};

    osm2sync::RoadSegment r1{};
    r1.osm_way_id = 2002;
    r1.start_node_id = 11;
    r1.end_node_id = 12;
    r1.name = "I-85";
    r1.road_type = 0;
    r1.points = {{3526528, -8113673}, {3526405, -8112914}};

    osm2sync::RoadSegment r2{};
    r2.osm_way_id = 2003;
    r2.start_node_id = 11;
    r2.end_node_id = 13;
    r2.name = "Ramp";
    r2.road_type = 5;
    r2.points = {{3526528, -8113673}, {3526429, -8113409}};

    {
        osm2sync::TileSpillWriter rw(cfg.work_dir, "roads", 1);
        rw.write_road(0, r0);
        rw.write_road(0, r1);
        rw.write_road(0, r2);
        rw.flush();
    }

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = cfg.work_dir;
    osm_data.summary.num_buckets = 1;
    osm_data.summary.road_segments = 3;
    osm_data.summary.min_lat_e5 = 3526000;
    osm_data.summary.max_lat_e5 = 3527000;
    osm_data.summary.min_lon_e5 = -8115000;
    osm_data.summary.max_lon_e5 = -8113000;

    (void)osm2sync::LmoreCompiler::build_to_directory(
        osm_data, (tmp_root / "lmore").string(), profile, cfg);

    auto data0 = read_file_bytes(tmp_root / "lmore" / "data.binary0");
    bool found_ge150 = false;
    for (const auto& p : {tmp_root / "lmore" / "data.binary0", tmp_root / "lmore" / "data.binary1"}) {
        if (!std::filesystem::exists(p)) continue;
        auto buf = read_file_bytes(p);
        for (std::size_t i = 0; i + 1 < buf.size(); ++i) {
            if (buf[i] == 0x01 && buf[i + 1] == 0x96) {
                found_ge150 = true;
                break;
            }
        }
    }
    EXPECT_TRUE(found_ge150);

    std::filesystem::remove_all(tmp_root);
}

TEST(LmoreCompilerTest, MergedDegree2SegmentsPreservePreMergeEdgePlacements) {
    const std::filesystem::path tmp_root = std::filesystem::temp_directory_path() / "lmore_merged_placements";
    std::filesystem::remove_all(tmp_root);
    osm2sync::CompileConfig cfg;
    cfg.work_dir = (tmp_root / "work").string();
    cfg.enable_shortcuts = false;
    auto profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    auto make_seg = [](std::int64_t wid, std::int64_t s, std::int64_t e,
                       const char* name, std::int32_t lat0, std::int32_t lon0,
                       std::int32_t lat1, std::int32_t lon1) {
        osm2sync::RoadSegment r{};
        r.osm_way_id = wid;
        r.start_node_id = s;
        r.end_node_id = e;
        r.name = name;
        r.road_type = 5;
        r.points = {{lat0, lon0}, {lat1, lon1}};
        return r;
    };

    {
        osm2sync::TileSpillWriter rw(cfg.work_dir, "roads", 2);
        rw.write_road(0, make_seg(1, 1, 2, "Chain Rd", 3520000, -8100000, 3520100, -8100000));
        rw.write_road(0, make_seg(1, 2, 3, "Chain Rd", 3520100, -8100000, 3520200, -8100000));
        rw.write_road(0, make_seg(1, 3, 4, "Chain Rd", 3520200, -8100000, 3520300, -8100000));
        rw.write_road(1, make_seg(2, 10, 11, "Target St", 3573000, -7885000, 3573100, -7885000));
        rw.flush();
    }

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = cfg.work_dir;
    osm_data.summary.num_buckets = 2;
    osm_data.summary.road_segments = 4;
    osm_data.summary.min_lat_e5 = 3519000;
    osm_data.summary.max_lat_e5 = 3574000;
    osm_data.summary.min_lon_e5 = -8101000;
    osm_data.summary.max_lon_e5 = -7884000;

    auto res = osm2sync::LmoreCompiler::build_to_directory(
        osm_data, (tmp_root / "lmore").string(), profile, cfg);

    auto raw = read_file_bytes(res.placements_file);
    ASSERT_EQ(raw.size(), 4u * sizeof(osm2sync::EdgePlacement));
    std::vector<osm2sync::EdgePlacement> pls(4);
    std::memcpy(pls.data(), raw.data(), raw.size());

    EXPECT_NE(pls[0].record_idx, 0xFFFFFFFFu);
    EXPECT_EQ(pls[0].record_idx, pls[1].record_idx);
    EXPECT_EQ(pls[0].record_idx, pls[2].record_idx);
    EXPECT_NE(pls[3].record_idx, 0xFFFFFFFFu);
    EXPECT_NE(pls[3].record_idx, pls[0].record_idx);

    auto sec = read_file_bytes(tmp_root / "lmore" / "second_index.binary");
    auto attr = read_file_bytes(tmp_root / "lmore" / "shapes_attribute.binary");
    std::size_t r = static_cast<std::size_t>(pls[3].record_idx) * 32u;
    ASSERT_LE(r + 32u, sec.size());
    std::uint32_t a_off = read_u32_le(sec.data() + r + 24);
    std::uint32_t a_len = read_u32_le(sec.data() + r + 28);
    ASSERT_GT(a_len, 0u);
    std::vector<std::uint8_t> decomp(65536);
    std::size_t out_n = 0;
    auto* dec = libdeflate_alloc_decompressor();
    auto dres = libdeflate_zlib_decompress(dec, attr.data() + a_off, a_len, decomp.data(), decomp.size(), &out_n);
    libdeflate_free_decompressor(dec);
    ASSERT_EQ(dres, LIBDEFLATE_SUCCESS);
    std::string s(decomp.begin(), decomp.begin() + static_cast<std::ptrdiff_t>(out_n));
    EXPECT_NE(s.find("Target St"), std::string::npos);

    std::filesystem::remove_all(tmp_root);
}

TEST(LmoreCompilerTest, CachedShapePointUsesDouglasPeuckerPreservingCorners) {
    auto tmp_root = std::filesystem::temp_directory_path() / "test_lmore_cached_dp";
    std::filesystem::remove_all(tmp_root);
    std::filesystem::create_directories(tmp_root / "work");
    std::filesystem::create_directories(tmp_root / "lmore");

    osm2sync::CompileConfig cfg;
    cfg.work_dir = (tmp_root / "work").string();
    cfg.enable_shortcuts = false;
    auto profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    // Create a >10 km L-shaped segment with 25 points where the sharp corner is at index 12.
    osm2sync::RoadSegment seg;
    seg.osm_way_id = 100;
    seg.start_node_id = 1;
    seg.end_node_id = 2;
    seg.road_type = 2;
    seg.form_of_way = 1;
    seg.speed_limit_kph = 80;
    seg.speed_class = 3;
    seg.flags = 0x01;
    seg.name = "Long Bend Hwy";
    for (int i = 0; i <= 12; ++i) {
        seg.points.push_back({3500000 + i * 500, -7800000});
    }
    for (int i = 1; i <= 12; ++i) {
        seg.points.push_back({3506000, -7800000 + i * 500});
    }

    {
        osm2sync::TileSpillWriter rw(cfg.work_dir, "roads", 1);
        rw.write_road(0, seg);
        rw.flush();
    }

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = cfg.work_dir;
    osm_data.summary.num_buckets = 1;
    osm_data.summary.road_segments = 1;
    osm_data.summary.min_lat_e5 = 3499000;
    osm_data.summary.max_lat_e5 = 3507000;
    osm_data.summary.min_lon_e5 = -7801000;
    osm_data.summary.max_lon_e5 = -7793000;

    auto res = osm2sync::LmoreCompiler::build_to_directory(
        osm_data, (tmp_root / "lmore").string(), profile, cfg);

    auto csp = read_file_bytes(tmp_root / "lmore" / "cached_shape_point.binary");
    ASSERT_GT(csp.size(), 12u);
    std::uint16_t point_count = static_cast<std::uint16_t>(csp[2] | (csp[3] << 8));
    EXPECT_EQ(point_count, 3u);

    std::int32_t base_lat = static_cast<std::int32_t>(read_u32_le(csp.data() + 4));
    std::int32_t base_lon = static_cast<std::int32_t>(read_u32_le(csp.data() + 8));
    auto read_be128 = [&](std::size_t& pos) -> std::uint32_t {
        std::uint64_t val = 0;
        while (pos < csp.size()) {
            std::uint8_t b = csp[pos++];
            val = (val << 7) | (b & 0x7Fu);
            if ((b & 0x80u) != 0) break;
        }
        return static_cast<std::uint32_t>(val);
    };
    std::size_t pos = 12;
    bool found_corner = false;
    for (std::uint16_t i = 0; i < point_count; ++i) {
        std::int32_t lat = static_cast<std::int32_t>(static_cast<std::uint32_t>(base_lat) + read_be128(pos));
        std::int32_t lon = static_cast<std::int32_t>(static_cast<std::uint32_t>(base_lon) + read_be128(pos));
        if (lat == 3506000 && lon == -7800000) {
            found_corner = true;
        }
    }
    EXPECT_TRUE(found_corner);

    std::filesystem::remove_all(tmp_root);
}

} // namespace
