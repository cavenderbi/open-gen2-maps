#include "osm2sync/codec.hpp"
#include "osm2sync/types.hpp"

#include <libdeflate.h>

#include <algorithm>
#include <array>
#include <cctype>
#include <cmath>
#include <cstring>
#include <fstream>
#include <limits>
#include <stdexcept>

namespace osm2sync {

namespace {

constexpr double kPi = 3.14159265358979323846;
constexpr double kCoordScale = 100000.0;
constexpr std::int64_t kWebMercatorBound = 20037508LL;
constexpr double kEarthRadiusMeters = 6378137.0;
constexpr int kMaxQuadtreeDepth = 26;

std::string trim_upper(const std::string& s) {
    std::size_t start = 0;
    while (start < s.size() && std::isspace(static_cast<unsigned char>(s[start]))) {
        ++start;
    }
    std::size_t end = s.size();
    while (end > start && std::isspace(static_cast<unsigned char>(s[end - 1]))) {
        --end;
    }
    std::string out;
    out.reserve(end - start);
    for (std::size_t i = start; i < end; ++i) {
        out.push_back(static_cast<char>(std::toupper(static_cast<unsigned char>(s[i]))));
    }
    return out;
}

// Pure C++20 RFC 1321 MD5 implementation (no external crypto dependency).
class Md5Hasher {
public:
    Md5Hasher() {
        state_[0] = 0x67452301u;
        state_[1] = 0xefcdab89u;
        state_[2] = 0x98badcfeu;
        state_[3] = 0x10325476u;
    }

    void update(const std::uint8_t* data, std::size_t len) {
        if (len == 0) {
            return;
        }
        std::size_t index = static_cast<std::size_t>(count_ & 63u);
        count_ += static_cast<std::uint64_t>(len);

        std::size_t i = 0;
        if (index > 0) {
            std::size_t part_len = 64u - index;
            if (len >= part_len) {
                std::memcpy(buffer_.data() + index, data, part_len);
                transform(buffer_.data());
                i = part_len;
                index = 0;
            } else {
                std::memcpy(buffer_.data() + index, data, len);
                return;
            }
        }
        while (i + 64u <= len) {
            transform(data + i);
            i += 64u;
        }
        if (i < len) {
            std::memcpy(buffer_.data(), data + i, len - i);
        }
    }

    std::string final_hex() {
        std::uint64_t total_bits = count_ * 8ULL;
        std::uint8_t pad = 0x80;
        update(&pad, 1);
        std::uint8_t zero = 0x00;
        while ((count_ & 63u) != 56u) {
            update(&zero, 1);
        }
        std::uint8_t len_bytes[8];
        for (int i = 0; i < 8; ++i) {
            len_bytes[i] = static_cast<std::uint8_t>((total_bits >> (i * 8)) & 0xFFu);
        }
        update(len_bytes, 8);

        static constexpr char kHex[] = "0123456789abcdef";
        std::string hex;
        hex.reserve(32);
        for (int i = 0; i < 4; ++i) {
            for (int b = 0; b < 4; ++b) {
                std::uint8_t v = static_cast<std::uint8_t>((state_[i] >> (b * 8)) & 0xFFu);
                hex.push_back(kHex[(v >> 4) & 0x0Fu]);
                hex.push_back(kHex[v & 0x0Fu]);
            }
        }
        return hex;
    }

private:
    static std::uint32_t rotl(std::uint32_t x, std::uint32_t n) {
        return (x << n) | (x >> (32u - n));
    }

    void transform(const std::uint8_t block[64]) {
        static constexpr std::array<std::uint32_t, 64> kS = {
            7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
            5,  9, 14, 20, 5,  9, 14, 20, 5,  9, 14, 20, 5,  9, 14, 20,
            4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
            6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21
        };
        static constexpr std::array<std::uint32_t, 64> kK = {
            0xd76aa478u, 0xe8c7b756u, 0x242070dbu, 0xc1bdceeeu,
            0xf57c0fafu, 0x4787c62au, 0xa8304613u, 0xfd469501u,
            0x698098d8u, 0x8b44f7afu, 0xffff5bb1u, 0x895cd7beu,
            0x6b901122u, 0xfd987193u, 0xa679438eu, 0x49b40821u,
            0xf61e2562u, 0xc040b340u, 0x265e5a51u, 0xe9b6c7aau,
            0xd62f105du, 0x02441453u, 0xd8a1e681u, 0xe7d3fbc8u,
            0x21e1cde6u, 0xc33707d6u, 0xf4d50d87u, 0x455a14edu,
            0xa9e3e905u, 0xfcefa3f8u, 0x676f02d9u, 0x8d2a4c8au,
            0xfffa3942u, 0x8771f681u, 0x6d9d6122u, 0xfde5380cu,
            0xa4beea44u, 0x4bdecfa9u, 0xf6bb4b60u, 0xbebfbc70u,
            0x289b7ec6u, 0xeaa127fau, 0xd4ef3085u, 0x04881d05u,
            0xd9d4d039u, 0xe6db99e5u, 0x1fa27cf8u, 0xc4ac5665u,
            0xf4292244u, 0x432aff97u, 0xab9423a7u, 0xfc93a039u,
            0x655b59c3u, 0x8f0ccc92u, 0xffeff47du, 0x85845dd1u,
            0x6fa87e4fu, 0xfe2ce6e0u, 0xa3014314u, 0x4e0811a1u,
            0xf7537e82u, 0xbd3af235u, 0x2ad7d2bbu, 0xeb86d391u
        };

        std::uint32_t m[16];
        for (int i = 0; i < 16; ++i) {
            m[i] = static_cast<std::uint32_t>(block[i * 4])
                 | (static_cast<std::uint32_t>(block[i * 4 + 1]) << 8)
                 | (static_cast<std::uint32_t>(block[i * 4 + 2]) << 16)
                 | (static_cast<std::uint32_t>(block[i * 4 + 3]) << 24);
        }

        std::uint32_t a = state_[0];
        std::uint32_t b = state_[1];
        std::uint32_t c = state_[2];
        std::uint32_t d = state_[3];

        for (std::uint32_t i = 0; i < 64; ++i) {
            std::uint32_t f = 0;
            std::uint32_t g = 0;
            if (i < 16) {
                f = (b & c) | ((~b) & d);
                g = i;
            } else if (i < 32) {
                f = (d & b) | ((~d) & c);
                g = (5u * i + 1u) & 15u;
            } else if (i < 48) {
                f = b ^ c ^ d;
                g = (3u * i + 5u) & 15u;
            } else {
                f = c ^ (b | (~d));
                g = (7u * i) & 15u;
            }
            std::uint32_t temp = d;
            d = c;
            c = b;
            b = b + rotl(a + f + kK[i] + m[g], kS[i]);
            a = temp;
        }

        state_[0] += a;
        state_[1] += b;
        state_[2] += c;
        state_[3] += d;
    }

    std::uint32_t state_[4]{};
    std::uint64_t count_ = 0;
    std::array<std::uint8_t, 64> buffer_{};
};

} // namespace

RegionProfile RegionProfile::from_strings(const std::string& region, const std::string& sub_region) {
    std::string r = trim_upper(region);
    std::string s = trim_upper(sub_region);
    if (r == "EU" || s.rfind("EU", 0) == 0) {
        return RegionProfile{
            "EU", "EU", "eu", 12, "ENG", "ENG", "GBR",
            {"ENG", "FRE", "GER", "ITA", "LLT", "SPA"}
        };
    }
    if (r == "ANZ" || r == "AU" || r == "NZ" || s.rfind("ANZ", 0) == 0) {
        return RegionProfile{
            "ANZ", "ANZ", "anz", 11, "ENG", "ENG", "AUS",
            {"ANZ", "ENG", "LLT"}
        };
    }
    return RegionProfile{
        "NA", "NA_UC", "nauc", 14, "ENG", "ENU", "USA",
        {"ENG", "FRE", "LLT", "SPA"}
    };
}

void write_bigend128_u(std::vector<std::uint8_t>& out, std::uint64_t value) {
    std::uint8_t tmp[10];
    int idx = 0;
    std::uint64_t v = value;
    do {
        tmp[idx++] = static_cast<std::uint8_t>(v & 0x7Fu);
        v >>= 7;
    } while (v > 0);
    for (int i = idx - 1; i >= 0; --i) {
        std::uint8_t b = tmp[i];
        if (i == 0) {
            b |= 0x80u;
        }
        out.push_back(b);
    }
}

void write_bigend128_s(std::vector<std::uint8_t>& out, std::int64_t value) {
    if (value == std::numeric_limits<std::int64_t>::min()) {
        throw std::invalid_argument("Cannot negate INT64_MIN in write_bigend128_s");
    }
    bool negative = value < 0;
    std::uint64_t mag = negative ? static_cast<std::uint64_t>(-value) : static_cast<std::uint64_t>(value);
    std::uint8_t trailing[10];
    int trailing_count = 0;
    while (mag > 0x3FULL) {
        trailing[trailing_count++] = static_cast<std::uint8_t>(mag & 0x7Fu);
        mag >>= 7;
    }
    std::uint8_t lead = static_cast<std::uint8_t>(mag);
    if (negative) {
        lead |= 0x40u;
    }
    if (trailing_count == 0) {
        out.push_back(static_cast<std::uint8_t>(lead | 0x80u));
        return;
    }
    out.push_back(lead);
    for (int i = trailing_count - 1; i >= 0; --i) {
        std::uint8_t b = trailing[i];
        if (i == 0) {
            b |= 0x80u;
        }
        out.push_back(b);
    }
}

std::uint64_t read_bigend128_u(const std::uint8_t* data, std::size_t len, std::size_t& pos) {
    std::uint64_t acc = 0;
    while (pos < len) {
        std::uint8_t b = data[pos++];
        acc = (acc << 7) | (b & 0x7Fu);
        if ((b & 0x80u) != 0) {
            return acc;
        }
    }
    throw std::runtime_error("Unterminated bigend128_u");
}

std::int64_t read_bigend128_s(const std::uint8_t* data, std::size_t len, std::size_t& pos) {
    if (pos >= len) {
        throw std::runtime_error("Empty bigend128_s");
    }
    std::uint8_t lead = data[pos++];
    bool negative = (lead & 0x40u) != 0;
    std::uint64_t acc = lead & 0x3Fu;
    if ((lead & 0x80u) == 0) {
        while (true) {
            if (pos >= len) {
                throw std::runtime_error("Unterminated bigend128_s");
            }
            std::uint8_t b = data[pos++];
            acc = (acc << 7) | (b & 0x7Fu);
            if ((b & 0x80u) != 0) {
                break;
            }
        }
    }
    return negative ? -static_cast<std::int64_t>(acc) : static_cast<std::int64_t>(acc);
}

void write_vlq_u4_be(std::vector<std::uint8_t>& out, std::uint32_t value) {
    std::uint8_t tmp[5];
    int pos = 4;
    tmp[pos] = static_cast<std::uint8_t>(value & 0x7Fu);
    value >>= 7;
    while (value != 0) {
        --pos;
        tmp[pos] = static_cast<std::uint8_t>((value & 0x7Fu) | 0x80u);
        value >>= 7;
    }
    out.insert(out.end(), tmp + pos, tmp + 5);
}

std::uint32_t read_vlq_u4_be(const std::uint8_t* data, std::size_t len, std::size_t& pos) {
    std::uint32_t acc = 0;
    while (pos < len) {
        std::uint8_t b = data[pos++];
        acc = (acc << 7) | (b & 0x7Fu);
        if ((b & 0x80u) == 0) {
            return acc;
        }
    }
    throw std::runtime_error("Unterminated vlq_u4_be");
}

void write_v22_be(std::vector<std::uint8_t>& out, std::uint32_t value) {
    if (value >= 0x400000u) {
        throw std::invalid_argument("v22_be out of range");
    }
    if (value < 128u) {
        out.push_back(static_cast<std::uint8_t>(value));
    } else if (value < 16384u) {
        out.push_back(static_cast<std::uint8_t>(0x80u | (value >> 8)));
        out.push_back(static_cast<std::uint8_t>(value & 0xFFu));
    } else {
        out.push_back(static_cast<std::uint8_t>(0xC0u | (value >> 16)));
        out.push_back(static_cast<std::uint8_t>((value >> 8) & 0xFFu));
        out.push_back(static_cast<std::uint8_t>(value & 0xFFu));
    }
}

void write_v15_be(std::vector<std::uint8_t>& out, std::uint16_t value) {
    if (value >= 0x8000u) {
        throw std::invalid_argument("v15_be out of range");
    }
    if (value < 128u) {
        out.push_back(static_cast<std::uint8_t>(value));
    } else {
        out.push_back(static_cast<std::uint8_t>(0x80u | (value >> 8)));
        out.push_back(static_cast<std::uint8_t>(value & 0xFFu));
    }
}

void MsbBitWriter::write_bit(bool bit) {
    std::size_t byte_idx = static_cast<std::size_t>(bit_pos_ >> 3);
    if (byte_idx >= buf_.size()) {
        buf_.resize(byte_idx + 1, 0);
    }
    if (bit) {
        buf_[byte_idx] |= static_cast<std::uint8_t>(1u << (7 - (bit_pos_ & 7)));
    }
    ++bit_pos_;
}

void MsbBitWriter::write_bits(std::uint64_t value, int num_bits) {
    for (int i = num_bits - 1; i >= 0; --i) {
        write_bit(((value >> i) & 1ULL) != 0);
    }
}

void MsbBitWriter::write_left_aligned_code32(std::uint32_t left_aligned_code32, int num_bits) {
    for (int i = 0; i < num_bits; ++i) {
        write_bit(((left_aligned_code32 >> (31 - i)) & 1u) != 0);
    }
}

double QuadtreeCode::mercator_forward_y(double lat_deg) {
    double lat_rad = lat_deg * (kPi / 180.0);
    return kEarthRadiusMeters * std::log(std::tan(kPi / 4.0 + lat_rad / 2.0));
}

double QuadtreeCode::mercator_forward_x(double lon_deg) {
    return kEarthRadiusMeters * (lon_deg * (kPi / 180.0));
}

std::int32_t QuadtreeCode::mercator_inverse_lat_e5(std::int32_t raw_y) {
    double d1 = static_cast<double>(raw_y) / kEarthRadiusMeters;
    double d4 = std::atan(std::exp(d1)) - kPi / 4.0;
    double d5 = d4 * (2.0 * kCoordScale * (180.0 / kPi));
    return static_cast<std::int32_t>(std::floor(d5 + 0.5));
}

std::int32_t QuadtreeCode::mercator_inverse_lon_e5(std::int32_t raw_x) {
    double d1 = static_cast<double>(raw_x) * (kCoordScale * (180.0 / kPi) / kEarthRadiusMeters);
    return static_cast<std::int32_t>(std::floor(d1 + 0.5));
}

QuadtreeCode QuadtreeCode::encode(double lat_deg, double lon_deg, int depth) {
    if (depth < 0 || depth > kMaxQuadtreeDepth) {
        throw std::invalid_argument("Quadtree depth out of range [0, 26]");
    }
    double clamped_lat = std::clamp(lat_deg, -85.051128, 85.051128);
    double clamped_lon = std::clamp(lon_deg, -180.0, 180.0);
    double y = std::clamp(mercator_forward_y(clamped_lat), -static_cast<double>(kWebMercatorBound), static_cast<double>(kWebMercatorBound));
    double x = std::clamp(mercator_forward_x(clamped_lon), -static_cast<double>(kWebMercatorBound), static_cast<double>(kWebMercatorBound));
    std::int64_t lo_lat = -kWebMercatorBound, hi_lat = kWebMercatorBound;
    std::int64_t lo_lon = -kWebMercatorBound, hi_lon = kWebMercatorBound;
    std::int64_t lat_i = std::llround(y);
    std::int64_t lon_i = std::llround(x);

    std::uint64_t combined = 0;
    int shift = 56;
    for (int i = 0; i < depth; ++i) {
        std::int64_t mid_lat = (lo_lat + hi_lat) / 2;
        std::int64_t mid_lon = (lo_lon + hi_lon) / 2;
        std::uint64_t q = 0;
        if (lat_i >= mid_lat) {
            q |= 2ULL;
            lo_lat = mid_lat;
        } else {
            hi_lat = mid_lat;
        }
        if (lon_i >= mid_lon) {
            q |= 1ULL;
            lo_lon = mid_lon;
        } else {
            hi_lon = mid_lon;
        }
        combined |= (q << shift);
        shift -= 2;
    }

    std::uint32_t low = (static_cast<std::uint32_t>(combined) & ~0x3Fu) | static_cast<std::uint32_t>(depth & 0x3F);
    std::uint32_t high = static_cast<std::uint32_t>(combined >> 32);
    return QuadtreeCode{low, high};
}

QuadtreeCode QuadtreeCode::encode_e5(std::int32_t lat_e5, std::int32_t lon_e5, int depth) {
    return encode(static_cast<double>(lat_e5) / kCoordScale,
                  static_cast<double>(lon_e5) / kCoordScale,
                  depth);
}

std::uint32_t QuadtreeCode::coarse_tile_id(std::int32_t lat_e5, std::int32_t lon_e5, int depth) {
    int d = std::clamp(depth, 1, 15);
    std::int32_t clamped_lat = std::clamp(lat_e5, -8505112, 8505112);
    std::int32_t clamped_lon = std::clamp(lon_e5, -18000000, 18000000);
    QuadtreeCode qc = encode_e5(clamped_lat, clamped_lon, d);
    std::uint64_t combined = (static_cast<std::uint64_t>(qc.high) << 32) | qc.low;
    return static_cast<std::uint32_t>(combined >> (58 - 2 * d));
}

std::vector<std::uint8_t> zlib_compress(const std::uint8_t* data, std::size_t len, int level) {
    libdeflate_compressor* comp = libdeflate_alloc_compressor(level);
    if (!comp) {
        throw std::runtime_error("libdeflate_alloc_compressor failed");
    }
    std::size_t bound = libdeflate_zlib_compress_bound(comp, len);
    std::vector<std::uint8_t> out(bound);
    std::size_t actual = libdeflate_zlib_compress(comp, data, len, out.data(), out.size());
    libdeflate_free_compressor(comp);
    if (actual == 0) {
        throw std::runtime_error("libdeflate_zlib_compress failed");
    }
    out.resize(actual);
    return out;
}

std::vector<std::uint8_t> zlib_decompress(const std::uint8_t* data, std::size_t len, std::size_t expected_len) {
    libdeflate_decompressor* decomp = libdeflate_alloc_decompressor();
    if (!decomp) {
        throw std::runtime_error("libdeflate_alloc_decompressor failed");
    }
    std::size_t out_cap = expected_len > 0 ? expected_len : std::max<std::size_t>(len * 4, 256);
    std::vector<std::uint8_t> out;
    while (true) {
        out.resize(out_cap);
        std::size_t actual_out = 0;
        libdeflate_result res = libdeflate_zlib_decompress(
            decomp, data, len, out.data(), out.size(), &actual_out);
        if (res == LIBDEFLATE_SUCCESS) {
            out.resize(actual_out);
            libdeflate_free_decompressor(decomp);
            return out;
        }
        if (res == LIBDEFLATE_INSUFFICIENT_SPACE) {
            out_cap *= 2;
            continue;
        }
        libdeflate_free_decompressor(decomp);
        throw std::runtime_error("libdeflate_zlib_decompress failed");
    }
}

std::string md5_hex(const std::uint8_t* data, std::size_t len) {
    Md5Hasher h;
    h.update(data, len);
    return h.final_hex();
}

std::string md5_file_hex(const std::string& path) {
    std::ifstream in(path, std::ios::binary);
    if (!in) {
        throw std::runtime_error("Cannot open file for md5_file_hex: " + path);
    }
    Md5Hasher h;
    std::array<std::uint8_t, 65536> buf{};
    while (in) {
        in.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(buf.size()));
        std::streamsize got = in.gcount();
        if (got > 0) {
            h.update(buf.data(), static_cast<std::size_t>(got));
        }
    }
    return h.final_hex();
}

} // namespace osm2sync
