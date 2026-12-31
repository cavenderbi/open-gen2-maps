#pragma once

#include <array>
#include <cstdint>
#include <string>
#include <vector>

namespace osm2sync {

// Big-endian base-128 varint codecs matching bigend128_u.ksy and bigend128_s.ksy
void write_bigend128_u(std::vector<std::uint8_t>& out, std::uint64_t value);
void write_bigend128_s(std::vector<std::uint8_t>& out, std::int64_t value);
std::uint64_t read_bigend128_u(const std::uint8_t* data, std::size_t len, std::size_t& pos);
std::int64_t read_bigend128_s(const std::uint8_t* data, std::size_t len, std::size_t& pos);

// Little-endian / big-endian primitive helpers
inline void write_u16_le(std::vector<std::uint8_t>& out, std::uint16_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFF));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFF));
}
inline void write_u32_le(std::vector<std::uint8_t>& out, std::uint32_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFF));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFF));
    out.push_back(static_cast<std::uint8_t>((v >> 16) & 0xFF));
    out.push_back(static_cast<std::uint8_t>((v >> 24) & 0xFF));
}
inline void write_u64_le(std::vector<std::uint8_t>& out, std::uint64_t v) {
    for (int i = 0; i < 8; ++i) {
        out.push_back(static_cast<std::uint8_t>((v >> (i * 8)) & 0xFF));
    }
}
inline void write_u16_be(std::vector<std::uint8_t>& out, std::uint16_t v) {
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFF));
    out.push_back(static_cast<std::uint8_t>(v & 0xFF));
}
inline void write_u32_be(std::vector<std::uint8_t>& out, std::uint32_t v) {
    out.push_back(static_cast<std::uint8_t>((v >> 24) & 0xFF));
    out.push_back(static_cast<std::uint8_t>((v >> 16) & 0xFF));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFF));
    out.push_back(static_cast<std::uint8_t>(v & 0xFF));
}

// AC/TMDB VLQ & variable-length codecs
void write_vlq_u4_be(std::vector<std::uint8_t>& out, std::uint32_t value);
std::uint32_t read_vlq_u4_be(const std::uint8_t* data, std::size_t len, std::size_t& pos);
void write_v22_be(std::vector<std::uint8_t>& out, std::uint32_t value);
void write_v15_be(std::vector<std::uint8_t>& out, std::uint16_t value);

// MSB-first bit writer
class MsbBitWriter {
public:
    void write_bit(bool bit);
    void write_bits(std::uint64_t value, int num_bits);
    void write_left_aligned_code32(std::uint32_t left_aligned_code32, int num_bits);
    int bit_count() const { return bit_pos_; }
    const std::vector<std::uint8_t>& bytes() const { return buf_; }
    std::vector<std::uint8_t> take_bytes() { return std::move(buf_); }

private:
    std::vector<std::uint8_t> buf_;
    int bit_pos_ = 0;
};

// Web Mercator / SYNC 2 QuadtreeCode
struct QuadtreeCode {
    std::uint32_t low = 0;
    std::uint32_t high = 0;

    int depth() const { return static_cast<int>(low & 0x3Fu); }

    static double mercator_forward_y(double lat_deg);
    static double mercator_forward_x(double lon_deg);
    static std::int32_t mercator_inverse_lat_e5(std::int32_t raw_y);
    static std::int32_t mercator_inverse_lon_e5(std::int32_t raw_x);
    static QuadtreeCode encode(double lat_deg, double lon_deg, int depth);
    static QuadtreeCode encode_e5(std::int32_t lat_e5, std::int32_t lon_e5, int depth);

    // Coarse spatial tile ID for NVMe bucketing (e.g. depth 8 = 65536 tiles globally)
    static std::uint32_t coarse_tile_id(std::int32_t lat_e5, std::int32_t lon_e5, int depth = 8);
};

// Fast zlib compression via libdeflate
std::vector<std::uint8_t> zlib_compress(const std::uint8_t* data, std::size_t len, int level = 6);
std::vector<std::uint8_t> zlib_decompress(const std::uint8_t* data, std::size_t len, std::size_t expected_len = 0);

// Streaming RFC 1321 MD5 hasher
class Md5Hasher {
public:
    Md5Hasher();
    void update(const std::uint8_t* data, std::size_t len);
    std::string final_hex();

private:
    static std::uint32_t rotl(std::uint32_t x, std::uint32_t n);
    void transform(const std::uint8_t block[64]);

    std::uint32_t state_[4]{};
    std::uint64_t count_ = 0;
    std::array<std::uint8_t, 64> buffer_{};
};

// MD5 hex digest (32 lowercase hex chars)
std::string md5_hex(const std::uint8_t* data, std::size_t len);
std::string md5_file_hex(const std::string& path);

} // namespace osm2sync
