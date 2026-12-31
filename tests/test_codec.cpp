#include "osm2sync/codec.hpp"
#include "osm2sync/routing_semantics.hpp"
#include "osm2sync/tile_spiller.hpp"
#include "osm2sync/types.hpp"

#include <gtest/gtest.h>

#include <cstdint>
#include <filesystem>
#include <fstream>
#include <string>
#include <unordered_map>
#include <vector>

namespace {

using namespace osm2sync;

TEST(CodecTest, Bigend128Unsigned) {
    const std::vector<std::uint64_t> vals = {0, 1, 127, 128, 16383, 16384, 0x12345678ULL, 0x7FFFFFFFFFFFFFFFULL};
    for (std::uint64_t v : vals) {
        std::vector<std::uint8_t> buf;
        write_bigend128_u(buf, v);
        ASSERT_FALSE(buf.empty());
        EXPECT_NE(buf.back() & 0x80u, 0u);
        for (std::size_t i = 0; i + 1 < buf.size(); ++i) {
            EXPECT_EQ(buf[i] & 0x80u, 0u);
        }
        std::size_t pos = 0;
        EXPECT_EQ(read_bigend128_u(buf.data(), buf.size(), pos), v);
        EXPECT_EQ(pos, buf.size());
    }
    std::vector<std::uint8_t> b128;
    write_bigend128_u(b128, 128);
    EXPECT_EQ(b128, (std::vector<std::uint8_t>{0x01, 0x80}));
}

TEST(CodecTest, Bigend128Signed) {
    const std::vector<std::int64_t> vals = {0, 1, -1, 63, -63, 64, -64, 127, -127, 128, -128, 1000000, -1000000};
    for (std::int64_t v : vals) {
        std::vector<std::uint8_t> buf;
        write_bigend128_s(buf, v);
        std::size_t pos = 0;
        EXPECT_EQ(read_bigend128_s(buf.data(), buf.size(), pos), v);
        EXPECT_EQ(pos, buf.size());
    }
    std::vector<std::uint8_t> neg1;
    write_bigend128_s(neg1, -1);
    EXPECT_EQ(neg1, (std::vector<std::uint8_t>{0xC1}));
}

TEST(CodecTest, VlqU4BeAndV15V22) {
    for (std::uint32_t v : {0u, 1u, 127u, 128u, 16383u, 16384u, 0xFFFFFFFFu}) {
        std::vector<std::uint8_t> buf;
        write_vlq_u4_be(buf, v);
        std::size_t pos = 0;
        EXPECT_EQ(read_vlq_u4_be(buf.data(), buf.size(), pos), v);
        EXPECT_EQ(pos, buf.size());
    }

    std::vector<std::uint8_t> v15;
    write_v15_be(v15, 127);
    write_v15_be(v15, 128);
    EXPECT_EQ(v15, (std::vector<std::uint8_t>{0x7F, 0x80, 0x80}));

    std::vector<std::uint8_t> v22;
    write_v22_be(v22, 127);
    write_v22_be(v22, 128);
    write_v22_be(v22, 16384);
    EXPECT_EQ(v22, (std::vector<std::uint8_t>{0x7F, 0x80, 0x80, 0xC0, 0x40, 0x00}));
}

TEST(CodecTest, MsbBitWriter) {
    MsbBitWriter w;
    w.write_bits(0b10110, 5);
    w.write_left_aligned_code32(0xA0000000u, 3);
    EXPECT_EQ(w.bit_count(), 8);
    EXPECT_EQ(w.bytes(), (std::vector<std::uint8_t>{0xB5}));
}

TEST(CodecTest, QuadtreeCode) {
    QuadtreeCode qc = QuadtreeCode::encode(35.7796, -78.6382, 16);
    EXPECT_EQ(qc.depth(), 16);
    std::uint32_t t1 = QuadtreeCode::coarse_tile_id(3577960, -7863820, 8);
    std::uint32_t t2 = QuadtreeCode::coarse_tile_id(3578000, -7863800, 8);
    EXPECT_EQ(t1, t2);

    // High-latitude / antimeridian coordinates must clamp cleanly instead of throwing
    QuadtreeCode arctic = QuadtreeCode::encode(89.5, -180.0, 14);
    EXPECT_EQ(arctic.depth(), 14);
    QuadtreeCode antarctic = QuadtreeCode::encode(-89.5, 180.0, 14);
    EXPECT_EQ(antarctic.depth(), 14);
    EXPECT_LT(t1, 65536u);
}

TEST(CodecTest, ZlibCompressDecompress) {
    std::string msg = "OpenSyncMaps native C++20 libdeflate zlib roundtrip test payload! ";
    for (int i = 0; i < 4; ++i) msg += msg;
    auto comp = zlib_compress(reinterpret_cast<const std::uint8_t*>(msg.data()), msg.size(), 6);
    EXPECT_LT(comp.size(), msg.size());

    auto decomp1 = zlib_decompress(comp.data(), comp.size(), msg.size());
    EXPECT_EQ(std::string(decomp1.begin(), decomp1.end()), msg);

    auto decomp2 = zlib_decompress(comp.data(), comp.size(), 0);
    EXPECT_EQ(std::string(decomp2.begin(), decomp2.end()), msg);
}

TEST(CodecTest, Md5HexAndFile) {
    EXPECT_EQ(md5_hex(nullptr, 0), "d41d8cd98f00b204e9800998ecf8427e");
    const std::string abc = "abc";
    EXPECT_EQ(md5_hex(reinterpret_cast<const std::uint8_t*>(abc.data()), abc.size()),
              "900150983cd24fb0d6963f7d28e17f72");

    std::string tmp_path = "/tmp/osm2sync_test_md5.bin";
    {
        std::ofstream os(tmp_path, std::ios::binary);
        os.write(abc.data(), static_cast<std::streamsize>(abc.size()));
    }
    EXPECT_EQ(md5_file_hex(tmp_path), "900150983cd24fb0d6963f7d28e17f72");
    std::filesystem::remove(tmp_path);
}

TEST(CodecTest, RegionProfileAndRoutingSemantics) {
    auto nauc = RegionProfile::from_strings("NA", "NA_UC");
    EXPECT_EQ(nauc.tmdb_suffix, "nauc");
    EXPECT_EQ(nauc.poi_attribute_count, 14);
    auto eu = RegionProfile::from_strings("EU", "");
    EXPECT_EQ(eu.tmdb_suffix, "eu");
    EXPECT_EQ(eu.default_country_iso, "GBR");
    auto anz = RegionProfile::from_strings("AU", "");
    EXPECT_EQ(anz.tmdb_suffix, "anz");

    EXPECT_EQ(RoutingSemantics::normalize_country_code("us"), "USA");
    EXPECT_EQ(RoutingSemantics::normalize_country_code("gb"), "GBR");

    std::unordered_map<std::string, std::string> mw_tags = {
        {"highway", "motorway"}, {"maxspeed", "65 mph"}, {"lanes", "3"}, {"bridge", "yes"}
    };
    auto cls = RoutingSemantics::classify_way(nauc, mw_tags);
    EXPECT_TRUE(cls.routable);
    EXPECT_EQ(cls.road_type, 0);
    EXPECT_EQ(cls.form_of_way, 1);
    EXPECT_EQ(cls.speed_limit_kph, 105);
    EXPECT_EQ(cls.lane_count, 3);
    EXPECT_NE(cls.flags & (1u << 0), 0u); // oneway
    EXPECT_NE(cls.flags & (1u << 5), 0u); // bridge

    std::unordered_map<std::string, std::string> rb_tags = {
        {"highway", "tertiary"}, {"junction", "roundabout"}
    };
    auto rcls = RoutingSemantics::classify_way(nauc, rb_tags);
    EXPECT_TRUE(rcls.routable);
    EXPECT_EQ(rcls.form_of_way, 4); // SubType == 4 (roundabout)
    EXPECT_NE(rcls.flags & (1u << 4), 0u); // roundabout

    std::unordered_map<std::string, std::string> pa_tags = {
        {"highway", "service"}, {"service", "parking_aisle"}
    };
    EXPECT_FALSE(RoutingSemantics::classify_way(nauc, pa_tags).routable);

    std::unordered_map<std::string, std::string> ferry_tags = {
        {"route", "ferry"}, {"motor_vehicle", "yes"}, {"name", "Cedar Island - Ocracoke"}
    };
    auto fcls = RoutingSemantics::classify_way(nauc, ferry_tags);
    EXPECT_TRUE(fcls.routable);
    EXPECT_NE(fcls.flags & (1u << 3), 0u);
    EXPECT_EQ(fcls.speed_limit_kph, 20);

    std::unordered_map<std::string, std::string> foot_ferry_tags = {
        {"route", "ferry"}, {"motor_vehicle", "no"}, {"foot", "yes"}
    };
    EXPECT_FALSE(RoutingSemantics::classify_way(nauc, foot_ferry_tags).routable);
}

TEST(CodecTest, TileSpillerRoundtrip) {
    std::string dir = "/tmp/osm2sync_test_spill";
    std::filesystem::remove_all(dir);
    {
        TileSpillWriter w(dir, "roads", 4);
        RoadSegment seg;
        seg.osm_way_id = 42;
        seg.start_node_id = 1;
        seg.end_node_id = 2;
        seg.name = "Main St";
        seg.city = "Raleigh";
        seg.points = {{3577960, -7863820}, {3578000, -7863800}};
        w.write_road(5, seg);
        w.flush();
    }
    std::vector<RoadSegment> out;
    ASSERT_TRUE(TileSpillReader::read_roads(dir + "/roads_001.bin", out));
    ASSERT_EQ(out.size(), 1u);
    EXPECT_EQ(out[0].osm_way_id, 42);
    EXPECT_EQ(out[0].name, "Main St");
    EXPECT_EQ(out[0].points.size(), 2u);
    std::filesystem::remove_all(dir);
}

} // namespace
