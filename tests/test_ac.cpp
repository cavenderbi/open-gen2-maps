#include "osm2sync/ac_compiler.hpp"
#include "osm2sync/codec.hpp"
#include "osm2sync/lmore_compiler.hpp"
#include "osm2sync/osm_reader.hpp"
#include "osm2sync/packager.hpp"
#include "osm2sync/routing_semantics.hpp"
#include "osm2sync/tile_spiller.hpp"
#include "osm2sync/types.hpp"

#include <gtest/gtest.h>
#include <libdeflate.h>

#include <cstdint>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <string>
#include <vector>

namespace {

namespace fs = std::filesystem;

std::uint16_t rd_u16_le(const std::uint8_t* p) {
    return static_cast<std::uint16_t>(p[0] | (static_cast<std::uint16_t>(p[1]) << 8));
}

std::uint32_t rd_u24_le(const std::uint8_t* p) {
    return static_cast<std::uint32_t>(p[0]) |
           (static_cast<std::uint32_t>(p[1]) << 8) |
           (static_cast<std::uint32_t>(p[2]) << 16);
}

std::uint32_t rd_u32_le(const std::uint8_t* p) {
    std::uint32_t v = 0;
    std::memcpy(&v, p, 4);
    return v;
}

std::vector<std::uint8_t> read_all(const fs::path& p) {
    std::ifstream is(p, std::ios::binary | std::ios::ate);
    EXPECT_TRUE(is.is_open());
    std::streamsize sz = is.tellg();
    is.seekg(0);
    std::vector<std::uint8_t> buf(static_cast<std::size_t>(sz));
    if (sz > 0) {
        is.read(reinterpret_cast<char*>(buf.data()), sz);
    }
    return buf;
}

TEST(AcCompilerTest, BuildsValidAcBinWithHousesAndIntersections) {
    fs::path tmp = fs::temp_directory_path() / "osm2sync_test_ac";
    std::error_code ec;
    fs::remove_all(tmp, ec);
    fs::create_directories(tmp);

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = tmp.string();
    osm_data.summary.num_buckets = 4;
    osm_data.summary.min_lat_e5 = 3577000;
    osm_data.summary.max_lat_e5 = 3580000;
    osm_data.summary.min_lon_e5 = -7865000;
    osm_data.summary.max_lon_e5 = -7862000;

    {
        osm2sync::TileSpillWriter road_writer(tmp.string(), "roads", 4);
        osm2sync::RoadSegment s1;
        s1.osm_way_id = 1001;
        s1.start_node_id = 10;
        s1.end_node_id = 11;
        s1.name = "Hillsborough Street";
        s1.country = "US";
        s1.state = "NC";
        s1.city = "Raleigh";
        s1.postcode = "27601";
        s1.points = {{3578000, -7864000}, {3578100, -7863800}};
        road_writer.write_road(0, s1);

        osm2sync::RoadSegment s2;
        s2.osm_way_id = 1002;
        s2.start_node_id = 11; // shares node 11 -> intersection!
        s2.end_node_id = 12;
        s2.name = "Fayetteville Street";
        s2.country = "USA";
        s2.state = "NC";
        s2.city = "Raleigh";
        s2.postcode = "27601";
        s2.points = {{3578100, -7863800}, {3577500, -7863800}};
        road_writer.write_road(0, s2);

        osm2sync::RoadSegment s3;
        s3.osm_way_id = 1003;
        s3.start_node_id = 20;
        s3.end_node_id = 21;
        s3.name = "Main Street";
        s3.country = "USA";
        s3.state = "NC";
        s3.city = "Durham";
        s3.postcode = "27701";
        s3.points = {{3599400, -7889800}, {3599500, -7889600}};
        road_writer.write_road(1, s3);
        road_writer.flush();
    }

    {
        osm2sync::TileSpillWriter addr_writer(tmp.string(), "addr", 4);
        osm2sync::AddressPoint ap1;
        ap1.osm_id = 5001;
        ap1.lat_e5 = 3578050;
        ap1.lon_e5 = -7863900;
        ap1.house_number = "100";
        ap1.street = "Hillsborough St."; // tests canonical street key matching!
        ap1.city = "Raleigh";
        ap1.state = "NC";
        ap1.country = "USA";
        ap1.postcode = "27601";
        addr_writer.write_address(0, ap1);
        addr_writer.flush();
    }

    fs::path placements_path = tmp / "placements.bin";
    {
        std::ofstream pfs(placements_path, std::ios::binary);
        for (std::uint32_t i = 0; i < 3; ++i) {
            osm2sync::EdgePlacement ep{100 + i, static_cast<std::uint16_t>(i), 0};
            pfs.write(reinterpret_cast<const char*>(&ep), sizeof(ep));
        }
    }

    osm2sync::LmoreCompiler::Result lmore_res;
    lmore_res.placements_file = placements_path.string();

    osm2sync::CompileConfig cfg;
    cfg.work_dir = tmp.string();
    cfg.default_country = "USA";
    cfg.default_state = "NC";
    cfg.default_city = "Raleigh";
    cfg.ac_emit_house_points = true;

    osm2sync::RegionProfile profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");
    fs::path ac_out = tmp / "ac.bin";

    auto res = osm2sync::AcCompiler::compile(osm_data, lmore_res, ac_out.string(), profile, cfg);
    EXPECT_EQ(res.street_count, 3u);
    EXPECT_EQ(res.house_points, 1u);
    EXPECT_EQ(res.intersections, 1u);
    EXPECT_GT(res.bytes_written, 28u);

    auto bin = read_all(ac_out);
    ASSERT_EQ(bin.size(), res.bytes_written);
    EXPECT_EQ(rd_u32_le(bin.data()), 0xABF7D712u);
    EXPECT_EQ(rd_u16_le(bin.data() + 4), 0x0063u);
    EXPECT_EQ(rd_u16_le(bin.data() + 6), 4u); // names_per_record == 4 when house points present
    std::uint32_t packed_counts = rd_u32_le(bin.data() + 8);
    std::uint32_t sec_count = packed_counts & 0xFFu;
    EXPECT_EQ(sec_count, 2u); // Section 0 + 1 regional section (NC)
    EXPECT_EQ(rd_u16_le(bin.data() + 12), 2u);  // version_major
    EXPECT_EQ(rd_u16_le(bin.data() + 14), 11u); // version_minor
    EXPECT_EQ(rd_u32_le(bin.data() + 20), static_cast<std::uint32_t>(bin.size()));

    // Verify section headers, terminal entries, and IEEE CRC-32
    for (std::uint32_t si = 0; si < sec_count; ++si) {
        std::uint32_t sec_off = rd_u32_le(bin.data() + 28 + si * 8);
        std::uint32_t page_cnt = rd_u32_le(bin.data() + 28 + si * 8 + 4);
        std::uint32_t sec_end = (si + 1 < sec_count)
                                    ? rd_u32_le(bin.data() + 28 + (si + 1) * 8)
                                    : static_cast<std::uint32_t>(bin.size());
        std::uint32_t sec_size = sec_end - sec_off;

        std::uint32_t grp_cnt = (si == 0) ? 13u : 24u;
        std::uint32_t payload_rel = 12u + grp_cnt * 4u + (page_cnt + 1u) * 8u;
        std::uint32_t stored_crc = rd_u32_le(bin.data() + sec_off + 4);
        std::uint32_t computed_crc = libdeflate_crc32(
            0, bin.data() + sec_off + payload_rel, sec_size - payload_rel);
        EXPECT_EQ(stored_crc, computed_crc);

        std::uint32_t term_size = rd_u32_le(bin.data() + sec_off + 12u + grp_cnt * 4u + page_cnt * 8u);
        std::uint32_t term_zero = rd_u32_le(bin.data() + sec_off + 12u + grp_cnt * 4u + page_cnt * 8u + 4u);
        EXPECT_EQ(term_size, sec_size);
        EXPECT_EQ(term_zero, 0u);
    }

    // Verify Section 0 Group 0 (12-byte country record)
    std::uint32_t sec0_off = rd_u32_le(bin.data() + 28);
    std::uint32_t g0_desc = rd_u32_le(bin.data() + sec0_off + 12);
    std::uint32_t g0_page_cnt = (g0_desc >> 15) & 0x1FFFFu;
    EXPECT_EQ(g0_page_cnt, 1u);
    std::uint32_t g0_p0_enc = rd_u32_le(bin.data() + sec0_off + 12 + 13 * 4);
    EXPECT_EQ(g0_p0_enc & 0x80000000u, 0u); // 12 bytes -> uncompressed
    std::uint32_t g0_p0_off = sec0_off + (g0_p0_enc & 0x7FFFFFFFu);
    std::string iso(reinterpret_cast<const char*>(bin.data() + g0_p0_off + 8), 3);
    EXPECT_EQ(iso, "USA");

    // Verify Section 1 Group 13 (house point) exists
    std::uint32_t sec1_off = rd_u32_le(bin.data() + 28 + 8);
    std::uint32_t g13_desc = rd_u32_le(bin.data() + sec1_off + 12 + 13 * 4);
    std::uint32_t g13_page_cnt = (g13_desc >> 15) & 0x1FFFFu;
    EXPECT_EQ(g13_page_cnt, 1u);

    // Verify Section 1 Group 16 (intersection coord) exists
    std::uint32_t g16_desc = rd_u32_le(bin.data() + sec1_off + 12 + 16 * 4);
    std::uint32_t g16_page_cnt = (g16_desc >> 15) & 0x1FFFFu;
    EXPECT_EQ(g16_page_cnt, 1u);
    std::uint32_t g16_start = g16_desc & 0x7FFFu;
    std::uint32_t g16_p0_enc = rd_u32_le(bin.data() + sec1_off + 12 + 24 * 4 + g16_start * 8);
    std::uint32_t g16_p0_off = sec1_off + (g16_p0_enc & 0x7FFFFFFFu);
    // 1 intersection -> 6-byte header + 3-byte delta
    EXPECT_EQ(rd_u16_le(bin.data() + g16_p0_off + 4), 1u);
    EXPECT_EQ(rd_u24_le(bin.data() + g16_p0_off + 6) & 0xFFFFFFu,
              rd_u24_le(bin.data() + g16_p0_off + 6));

    fs::remove_all(tmp, ec);
}

TEST(PackagerTest, WritesCardMetadataAndTrafficData) {
    fs::path tmp = fs::temp_directory_path() / "osm2sync_test_pkg";
    std::error_code ec;
    fs::remove_all(tmp, ec);
    fs::path data_dir = tmp / "Data";
    fs::path lmore_dir = data_dir / "lmore_data";
    fs::create_directories(lmore_dir);

    osm2sync::RegionProfile profile = osm2sync::RegionProfile::from_strings("NA", "NA_UC");
    osm2sync::Packager::write_version_txt(tmp.string(), "NA", "NA_UC", "OSM1");
    osm2sync::Packager::write_part_no_and_opt_out(tmp.string(), "OSM-001", "US-NORTH");
    osm2sync::Packager::write_adas_absent(lmore_dir.string());
    osm2sync::Packager::write_layer_info_txt(
        lmore_dir.string(), "20261209", {100, 20, 0, 0, 0, 0},
        3500000, 3600000, -7900000, -7800000, "NA");
    osm2sync::Packager::write_shortcut_weights(data_dir.string(), "NA", {1, 2, 3, 4}, {});
    osm2sync::Packager::write_dynamic_speed_traffic_data(data_dir.string(), profile);
    osm2sync::Packager::write_manifest_txt(lmore_dir.string(), "20261209", profile, true, true, true, true);
    osm2sync::Packager::write_md5_manifest(lmore_dir.string());

    auto ver = read_all(tmp / "Version.txt");
    std::string ver_s(ver.begin(), ver.end());
    EXPECT_EQ(ver_s, "Region=NA\r\nSubRegion=NA_UC\r\nVersion=OSM1\r\nMap=20120822");

    EXPECT_TRUE(fs::exists(tmp / "DONTINDX.MSA"));
    EXPECT_EQ(fs::file_size(tmp / "DONTINDX.MSA"), 0u);
    EXPECT_EQ(fs::file_size(lmore_dir / "adas.binary"), 11u);
    EXPECT_TRUE(fs::exists(data_dir / "shortcut_weight" / "rcm_eco.xml"));
    EXPECT_TRUE(fs::exists(data_dir / "shortcut_weight" / "wolverineeco_weight.binary"));
    EXPECT_TRUE(fs::exists(data_dir / "traffic_data" / "global_edge_pattern.binary"));
    EXPECT_TRUE(fs::exists(data_dir / "traffic_data" / "compiler-na.tmdb"));
    EXPECT_TRUE(fs::exists(data_dir / "traffic_data" / "compiler-na1.tmdb"));
    EXPECT_TRUE(fs::exists(lmore_dir / "md5manifest.txt"));

    auto sc = read_all(data_dir / "traffic_data" / "compiler-na.tmdb");
    ASSERT_GT(sc.size(), 16u);
    EXPECT_EQ(sc[0], 0xFEu);
    EXPECT_EQ(sc[1], 'D');
    EXPECT_EQ(sc[2], 'M');
    EXPECT_EQ(sc[3], 'T');

    fs::remove_all(tmp, ec);
}

TEST(AcTest, NormalizeCountryNames) {
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("United States"), "USA");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("United States of America"), "USA");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("u.s.a."), "USA");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("Canada"), "CAN");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("Mexico"), "MEX");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("jp"), "JPN");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("Japan"), "JPN");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("kr"), "KOR");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("South Korea"), "KOR");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("br"), "BRA");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("Brazil"), "BRA");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("nl"), "NLD");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("The Netherlands"), "NLD");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("uk"), "GBR");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("United Kingdom"), "GBR");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("ch"), "CHE");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("Switzerland"), "CHE");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("bm"), "BMU");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("ae"), "ARE");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_country_code("United Arab Emirates"), "ARE");
}

TEST(AcTest, NormalizeStateNames) {
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("North Carolina", "USA"), "NC");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("US-NC", "USA"), "NC");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("nc", "USA"), "NC");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("N.C.", "USA"), "NC");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("District of Columbia", "USA"), "DC");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("Ontario", "CAN"), "ON");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("CA-QC", "CAN"), "QC");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("New South Wales", "AUS"), "NSW");
    EXPECT_EQ(osm2sync::RoutingSemantics::normalize_state_code("Bayern", "DEU"), "Bayern");
}

TEST(AcTest, SpatialAddressSnappingMismatchedCityOrStreet) {
    namespace fs = std::filesystem;
    std::string work_dir = "/tmp/osm2sync_test_spatial_addr";
    fs::remove_all(work_dir);
    fs::create_directories(work_dir);

    osm2sync::OsmReader::Result osm_res;
    osm_res.summary.work_dir = work_dir;
    osm_res.summary.num_buckets = 1;
    osm_res.summary.min_lat_e5 = 3520000;
    osm_res.summary.max_lat_e5 = 3530000;
    osm_res.summary.min_lon_e5 = -8110000;
    osm_res.summary.max_lon_e5 = -8100000;

    {
        osm2sync::TileSpillWriter road_spiller(work_dir, "roads", 1);
        osm2sync::RoadSegment seg;
        seg.name = "Wilkinson Boulevard";
        seg.city = "Belmont";
        seg.state = "NC";
        seg.country = "USA";
        seg.start_node_id = 1;
        seg.end_node_id = 2;
        seg.points = {{3524000, -8104000}, {3524000, -8103000}};
        road_spiller.write_road(0, seg);
        road_spiller.flush();
    }
    {
        osm2sync::TileSpillWriter addr_spiller(work_dir, "addr", 1);
        osm2sync::AddressPoint ap;
        ap.house_number = "100";
        ap.street = "E Wilkinson Blvd"; // different directional + abbreviation
        ap.city = "Mount Holly";         // mismatched city
        ap.state = "NC";
        ap.country = "USA";
        ap.lat_e5 = 3524020;             // ~20m north of Wilkinson Boulevard
        ap.lon_e5 = -8103500;
        addr_spiller.write_address(0, ap);
        addr_spiller.flush();
    }

    osm2sync::LmoreCompiler::Result lmore_res;
    osm2sync::CompileConfig cfg;
    cfg.work_dir = work_dir;
    cfg.default_country = "USA";
    cfg.default_state = "NC";
    cfg.ac_emit_house_points = true;
    osm2sync::RegionProfile prof = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    std::string ac_out = work_dir + "/ac.bin";
    auto res = osm2sync::AcCompiler::compile(osm_res, lmore_res, ac_out, prof, cfg);
    EXPECT_EQ(res.street_count, 1u);
    EXPECT_EQ(res.house_points, 1u);

    fs::remove_all(work_dir);
}

TEST(AcTest, AbbreviateStreetNames) {
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("South Main Street"), "S Main St");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("North Central Avenue"), "N Central Ave");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("Wilkinson Boulevard"), "Wilkinson Blvd");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("Catawba Street"), "Catawba St");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("North Street"), "North St");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("Main Street West"), "Main St W");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("North"), "North");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("South Point Road", false), "South Point Rd");
    EXPECT_EQ(osm2sync::RoutingSemantics::abbreviate_street_name("South Point Road", true), "S Point Rd");
    EXPECT_EQ(osm2sync::RoutingSemantics::canonical_street_key("South Point Road"), "S POINT RD");
    EXPECT_EQ(osm2sync::RoutingSemantics::canonical_street_key("Pinnacle Center Drive"), "PINNACLE CENTER DR");
}

TEST(AcTest, DefaultA12StyleOmitsGroup13) {
    namespace fs = std::filesystem;
    fs::path tmp = fs::temp_directory_path() / "osm2sync_test_ac_a12";
    fs::remove_all(tmp);
    fs::create_directories(tmp);

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.num_buckets = 1;
    osm_data.summary.road_segments = 1;
    osm_data.summary.address_points = 1;
    osm_data.summary.work_dir = tmp.string();

    {
        osm2sync::TileSpillWriter road_spiller(tmp.string(), "roads", 1);
        osm2sync::RoadSegment seg;
        seg.osm_way_id = 100;
        seg.start_node_id = 1;
        seg.end_node_id = 2;
        seg.name = "Pinnacle Center Drive";
        seg.city = "Apex";
        seg.state = "NC";
        seg.country = "USA";
        seg.points = {{3571961, -7882260}, {3572000, -7882200}};
        road_spiller.write_road(0, seg);
        road_spiller.flush();

        osm2sync::TileSpillWriter addr_spiller(tmp.string(), "addr", 1);
        osm2sync::AddressPoint ap;
        ap.house_number = "1701";
        ap.street = "PINNACLE CENTER DR";
        ap.city = "Apex";
        ap.state = "NC";
        ap.country = "USA";
        ap.postcode = "27502";
        ap.lat_e5 = 3571961;
        ap.lon_e5 = -7882260;
        addr_spiller.write_address(0, ap);
        addr_spiller.flush();
    }

    fs::path placements_path = tmp / "placements.bin";
    {
        std::ofstream pfs(placements_path, std::ios::binary);
        osm2sync::EdgePlacement ep{100, 0, 0};
        pfs.write(reinterpret_cast<const char*>(&ep), sizeof(ep));
    }

    osm2sync::LmoreCompiler::Result lmore_res;
    lmore_res.placements_file = placements_path.string();
    osm2sync::CompileConfig cfg;
    cfg.work_dir = tmp.string();
    cfg.default_country = "USA";
    cfg.default_state = "NC";
    osm2sync::RegionProfile prof = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    fs::path ac_out = tmp / "ac.bin";
    auto res = osm2sync::AcCompiler::compile(osm_data, lmore_res, ac_out.string(), prof, cfg);
    EXPECT_EQ(res.street_count, 1u);
    EXPECT_EQ(res.house_points, 0u);

    auto bin = read_all(ac_out);
    EXPECT_EQ(rd_u16_le(bin.data() + 6), 1u); // names_per_record == 1 (A12 style)
    std::uint32_t sec0_off = rd_u32_le(bin.data() + 28);
    std::uint32_t sec1_off = rd_u32_le(bin.data() + 28 + 8);
    std::uint32_t g2_desc = rd_u32_le(bin.data() + sec1_off + 12 + 2 * 4);
    std::uint32_t g7_desc = rd_u32_le(bin.data() + sec1_off + 12 + 7 * 4);
    std::uint32_t g13_desc = rd_u32_le(bin.data() + sec1_off + 12 + 13 * 4);
    EXPECT_GT((g2_desc >> 15) & 0x1FFFFu, 0u);  // Group 2 map_ref_runs present
    EXPECT_GT((g7_desc >> 15) & 0x1FFFFu, 0u);  // Group 7 postal codes propagated from addresses
    EXPECT_EQ((g13_desc >> 15) & 0x1FFFFu, 0u); // Group 13 omitted (no 65,535 cap)

    // Verify slot 0 in sec0 grp[8] and sec1 grp[12] is non-empty (>= 1 byte)
    auto check_slot0_nonempty = [&](std::uint32_t sec_off, std::size_t grp_cnt, std::size_t grp_idx) {
        std::uint32_t desc = rd_u32_le(bin.data() + sec_off + 12 + grp_idx * 4);
        std::uint32_t first_page = desc & 0x7FFFu;
        std::uint32_t p_enc = rd_u32_le(bin.data() + sec_off + 12 + grp_cnt * 4 + first_page * 8);
        std::uint32_t p_next = rd_u32_le(bin.data() + sec_off + 12 + grp_cnt * 4 + (first_page + 1) * 8);
        std::uint32_t p_off = sec_off + (p_enc & 0x7FFFFFFFu);
        std::uint32_t p_len = (p_next & 0x7FFFFFFFu) - (p_enc & 0x7FFFFFFFu);
        std::vector<std::uint8_t> page;
        if ((p_enc & 0x80000000u) != 0u) {
            page.resize(65536);
            auto* dec = libdeflate_alloc_decompressor();
            std::size_t actual = 0;
            ASSERT_EQ(libdeflate_zlib_decompress(dec, bin.data() + p_off, p_len,
                                                 page.data(), page.size(), &actual),
                      LIBDEFLATE_SUCCESS);
            libdeflate_free_decompressor(dec);
            page.resize(actual);
        } else {
            page.assign(bin.data() + p_off, bin.data() + p_off + p_len);
        }
        // Page header: 2-byte count + (count+1) u16 offsets
        std::uint16_t rec_cnt = static_cast<std::uint16_t>(page[0] | (page[1] << 8));
        ASSERT_GT(rec_cnt, 0u);
        std::uint16_t off0 = static_cast<std::uint16_t>(page[2] | (page[3] << 8));
        std::uint16_t off1 = static_cast<std::uint16_t>(page[4] | (page[5] << 8));
        EXPECT_GT(off1, off0);
    };
    check_slot0_nonempty(sec0_off, 13, 8);
    check_slot0_nonempty(sec1_off, 24, 12);

    // Verify sec1 grp[5] (RegionalNameStreetsPage) has no 0-byte slots
    {
        std::uint32_t g5_desc = rd_u32_le(bin.data() + sec1_off + 12 + 5 * 4);
        std::uint32_t first_page = g5_desc & 0x7FFFu;
        std::uint32_t page_cnt = (g5_desc >> 15) & 0x1FFFFu;
        ASSERT_GT(page_cnt, 0u);
        for (std::uint32_t pi = 0; pi < page_cnt; ++pi) {
            std::uint32_t pg = first_page + pi;
            std::uint32_t p_enc = rd_u32_le(bin.data() + sec1_off + 12 + 24 * 4 + pg * 8);
            std::uint32_t p_next = rd_u32_le(bin.data() + sec1_off + 12 + 24 * 4 + (pg + 1) * 8);
            std::uint32_t p_off = sec1_off + (p_enc & 0x7FFFFFFFu);
            std::uint32_t p_len = (p_next & 0x7FFFFFFFu) - (p_enc & 0x7FFFFFFFu);
            std::vector<std::uint8_t> page;
            if ((p_enc & 0x80000000u) != 0u) {
                page.resize(65536);
                auto* dec = libdeflate_alloc_decompressor();
                std::size_t actual = 0;
                ASSERT_EQ(libdeflate_zlib_decompress(dec, bin.data() + p_off, p_len,
                                                     page.data(), page.size(), &actual),
                          LIBDEFLATE_SUCCESS);
                libdeflate_free_decompressor(dec);
                page.resize(actual);
            } else {
                page.assign(bin.data() + p_off, bin.data() + p_off + p_len);
            }
            ASSERT_GE(page.size(), 4u);
            std::uint16_t first_slot_off = static_cast<std::uint16_t>(page[0] | (page[1] << 8));
            ASSERT_GE(first_slot_off, 4u);
            std::uint16_t rec_cnt = static_cast<std::uint16_t>(first_slot_off / 2u - 1u);
            ASSERT_GT(rec_cnt, 0u);
            for (std::uint16_t si = 0; si < rec_cnt; ++si) {
                std::uint16_t start_off = static_cast<std::uint16_t>(page[2 * si] | (page[2 * si + 1] << 8));
                std::uint16_t end_off = static_cast<std::uint16_t>(page[2 * (si + 1)] | (page[2 * (si + 1) + 1] << 8));
                EXPECT_GT(end_off, start_off) << "sec1 grp[5] page " << pi << " slot " << si << " is 0 bytes";
            }
        }
    }

    fs::remove_all(tmp);
}

TEST(AcCompilerTest, Group0EncodesNameListIdNotStreetOrdinal) {
    namespace fs = std::filesystem;
    fs::path tmp = fs::temp_directory_path() / "test_ac_group0_nid";
    fs::remove_all(tmp);
    fs::create_directories(tmp / "work");
    fs::create_directories(tmp / "out");

    auto make_road = [](std::int64_t nid0, std::int64_t nid1, const std::string& city,
                        const std::string& street, std::int32_t lat, std::int32_t lon) {
        osm2sync::RoadSegment s;
        s.start_node_id = nid0;
        s.end_node_id = nid1;
        s.country = "US";
        s.state = "NC";
        s.city = city;
        s.name = street;
        s.points = {{lat, lon}, {lat + 100, lon + 100}};
        return s;
    };

    osm2sync::TileSpillWriter rw((tmp / "work").string(), "roads", 1);
    rw.write_road(0, make_road(1, 2, "Alpha", "Main St", 3500000, -7800000));
    rw.write_road(0, make_road(3, 4, "Beta", "Main St", 3510000, -7810000));
    rw.write_road(0, make_road(5, 6, "Beta", "Unique Ave", 3510100, -7810100));
    rw.flush();

    osm2sync::OsmReader::Result osm_data;
    osm_data.summary.work_dir = (tmp / "work").string();
    osm_data.summary.num_buckets = 1;
    osm_data.summary.road_segments = 3;

    osm2sync::LmoreCompiler::Result lmore_res;
    lmore_res.record_count = 1;

    osm2sync::CompileConfig cfg;
    cfg.work_dir = (tmp / "work").string();
    cfg.default_country = "USA";
    cfg.default_state = "NC";
    osm2sync::RegionProfile prof = osm2sync::RegionProfile::from_strings("NA", "NA_UC");

    fs::path ac_out = tmp / "out" / "ac.bin";
    osm2sync::AcCompiler::compile(osm_data, lmore_res, ac_out.string(), prof, cfg);

    auto bin = read_all(ac_out);
    ASSERT_GT(bin.size(), 64u);
    std::uint32_t sec1_off = rd_u32_le(bin.data() + 28 + 8);
    std::uint32_t g0_desc = rd_u32_le(bin.data() + sec1_off + 12);
    std::uint32_t g0_pg = g0_desc & 0x7FFFu;
    std::uint32_t p_enc = rd_u32_le(bin.data() + sec1_off + 12 + 24 * 4 + g0_pg * 8);
    std::uint32_t p_next = rd_u32_le(bin.data() + sec1_off + 12 + 24 * 4 + (g0_pg + 1) * 8);
    std::uint32_t p_off = sec1_off + (p_enc & 0x7FFFFFFFu);
    std::uint32_t p_len = (p_next & 0x7FFFFFFFu) - (p_enc & 0x7FFFFFFFu);
    std::vector<std::uint8_t> page;
    if ((p_enc & 0x80000000u) != 0u) {
        page.resize(65536);
        auto* dec = libdeflate_alloc_decompressor();
        std::size_t actual = 0;
        ASSERT_EQ(libdeflate_zlib_decompress(dec, bin.data() + p_off, p_len,
                                             page.data(), page.size(), &actual),
                  LIBDEFLATE_SUCCESS);
        libdeflate_free_decompressor(dec);
        page.resize(actual);
    } else {
        page.assign(bin.data() + p_off, bin.data() + p_off + p_len);
    }
    std::uint32_t nl_base = rd_u32_le(page.data() + 4);
    std::uint16_t first_slot = static_cast<std::uint16_t>(page[12] | (page[13] << 8));
    std::uint16_t rec_cnt = static_cast<std::uint16_t>(first_slot / 2u - 1u);
    ASSERT_EQ(rec_cnt, 3u);
    std::vector<std::uint32_t> nids;
    for (std::uint16_t i = 0; i < rec_cnt; ++i) {
        std::uint16_t off = static_cast<std::uint16_t>(page[12 + 2 * i] | (page[12 + 2 * i + 1] << 8));
        std::size_t pos = 12 + off;
        std::uint8_t flags = page[pos++];
        pos += (flags & 0x04u) ? 2u : 1u;
        std::uint32_t nl_delta = page[pos];
        nids.push_back(nl_base + nl_delta);
    }
    // Alpha/Main St -> nid 1, Beta/Main St -> nid 1 (reused!), Beta/Unique Ave -> nid 2 (not 3!)
    EXPECT_EQ(nids[0], 1u);
    EXPECT_EQ(nids[1], 1u);
    EXPECT_EQ(nids[2], 2u);

    fs::remove_all(tmp);
}

} // namespace
