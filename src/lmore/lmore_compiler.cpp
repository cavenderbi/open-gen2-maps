#include "osm2sync/lmore_compiler.hpp"
#include "osm2sync/codec.hpp"
#include "osm2sync/routing_semantics.hpp"
#include "osm2sync/tile_spiller.hpp"

#include <libdeflate.h>
#include <fcntl.h>
#include <unistd.h>

#include <algorithm>
#include <array>
#include <atomic>
#include <cctype>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <exception>
#include <filesystem>
#include <fstream>
#include <limits>
#include <map>
#include <mutex>
#include <queue>
#include <stdexcept>
#include <string>
#include <thread>
#include <unordered_map>
#include <unordered_set>
#include <iostream>
#include <utility>
#include <vector>

namespace osm2sync {
namespace {

constexpr int kInitialCellDepth = 14;
constexpr int kMaxCellDepth = 26;
constexpr int kMaxNodesPerCell = 180;
constexpr int kMaxChLevels = 5;
constexpr int kMaxShortcutHops = 6;
constexpr int kMaxNonbaseGroupEdges = 127;
constexpr std::int64_t kMaxAddrMatchDistE5Sq = 25000000LL; // ~5 km^2 in 1e-5 deg units
constexpr double kWebMercatorBound = 20037508.0;
constexpr double kEarthRadiusMeters = 6378137.0;
constexpr double kApproxEarthRadiusMeters = 6371000.0;
constexpr double kDegToRad = 3.14159265358979323846 / 180.0;
constexpr std::uint32_t kSentinelU32 = 0xFFFFFFFFu;

// ---------------------------------------------------------------------------
// Binary, varint, bit-writer, and zlib helpers
// ---------------------------------------------------------------------------

inline void write_u8(std::vector<std::uint8_t>& out, std::uint8_t v) {
    out.push_back(v);
}

inline void write_u16_le_vec(std::vector<std::uint8_t>& out, std::uint16_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFFu));
}

inline void write_u3_le_vec(std::vector<std::uint8_t>& out, std::uint32_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 16) & 0xFFu));
}

inline void write_u32_le_vec(std::vector<std::uint8_t>& out, std::uint32_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 16) & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 24) & 0xFFu));
}

inline void write_bigend128_u_vec(std::vector<std::uint8_t>& out, std::uint64_t value) {
    osm2sync::write_bigend128_u(out, value);
}

inline void write_bigend128_s_vec(std::vector<std::uint8_t>& out, std::int64_t value) {
    osm2sync::write_bigend128_s(out, value);
}

class BitWriterMsb {
public:
    void write_bit(bool bit) {
        if ((bit_pos_ & 7) == 0) {
            buf_.push_back(0);
        }
        if (bit) {
            buf_.back() |= static_cast<std::uint8_t>(1u << (7 - (bit_pos_ & 7)));
        }
        ++bit_pos_;
    }

    void write_bits(std::uint64_t val, int num_bits) {
        for (int i = num_bits - 1; i >= 0; --i) {
            write_bit(((val >> i) & 1u) != 0);
        }
    }

    void write_left_aligned_code32(std::uint32_t left_aligned_code, int num_bits) {
        for (int i = 0; i < num_bits; ++i) {
            write_bit(((left_aligned_code >> (31 - i)) & 1u) != 0);
        }
    }

    const std::vector<std::uint8_t>& bytes() const { return buf_; }

private:
    std::vector<std::uint8_t> buf_;
    int bit_pos_ = 0;
};

std::vector<std::uint8_t> zlib_compress_buf(const std::uint8_t* data, std::size_t len, int level = 6) {
    struct CompHolder {
        libdeflate_compressor* c;
        explicit CompHolder(int lvl) : c(libdeflate_alloc_compressor(lvl)) {}
        ~CompHolder() {
            if (c) {
                libdeflate_free_compressor(c);
            }
        }
    };
    thread_local CompHolder holder(level);
    std::size_t bound = libdeflate_zlib_compress_bound(holder.c, len);
    std::vector<std::uint8_t> out(bound);
    std::size_t actual = libdeflate_zlib_compress(holder.c, data, len, out.data(), out.size());
    if (actual == 0 && len > 0) {
        throw std::runtime_error("libdeflate_zlib_compress failed");
    }
    out.resize(actual);
    return out;
}

class BufferedFileSink {
public:
    explicit BufferedFileSink(const std::filesystem::path& p)
        : out_(p, std::ios::binary | std::ios::trunc) {
        if (!out_) {
            throw std::runtime_error("Failed to open output file: " + p.string());
        }
        buf_.reserve(65536);
    }

    ~BufferedFileSink() {
        flush();
    }

    std::uint64_t position() const { return pos_; }

    void write_bytes(const std::uint8_t* data, std::size_t len) {
        if (len == 0) return;
        pos_ += len;
        if (buf_.size() + len > 65536) {
            flush_buf();
            if (len >= 65536) {
                out_.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(len));
                return;
            }
        }
        buf_.insert(buf_.end(), data, data + len);
    }

    void write_vec(const std::vector<std::uint8_t>& v) {
        write_bytes(v.data(), v.size());
    }

    void close() {
        flush();
        out_.close();
    }

private:
    void flush_buf() {
        if (!buf_.empty()) {
            out_.write(reinterpret_cast<const char*>(buf_.data()), static_cast<std::streamsize>(buf_.size()));
            buf_.clear();
        }
    }

    void flush() {
        flush_buf();
        if (out_.is_open()) {
            out_.flush();
        }
    }

    std::ofstream out_;
    std::vector<std::uint8_t> buf_;
    std::uint64_t pos_ = 0;
};

// ---------------------------------------------------------------------------
// QuadtreeCode (matching QuadtreeCode.java & NavMapPluginMyGlobal.dll)
// ---------------------------------------------------------------------------

struct QTreeCode {
    std::uint32_t low = 0;
    std::uint32_t high = 0;

    int depth() const { return static_cast<int>(low & 0x3Fu); }

    static double mercator_y(double lat_deg) {
        double lat_rad = std::clamp(lat_deg, -85.05112878, 85.05112878) * kDegToRad;
        return kEarthRadiusMeters * std::log(std::tan(3.14159265358979323846 / 4.0 + lat_rad * 0.5));
    }

    static double mercator_x(double lon_deg) {
        return kEarthRadiusMeters * (std::clamp(lon_deg, -180.0, 180.0) * kDegToRad);
    }

    static std::int32_t inverse_lat_e5(std::int64_t raw_y) {
        double d1 = static_cast<double>(raw_y) / kEarthRadiusMeters;
        double d4 = std::atan(std::exp(d1)) - 3.14159265358979323846 / 4.0;
        double d5 = d4 * (2.0 * 100000.0 * (180.0 / 3.14159265358979323846));
        return static_cast<std::int32_t>(std::floor(d5 + 0.5));
    }

    static std::int32_t inverse_lon_e5(std::int64_t raw_x) {
        double d1 = static_cast<double>(raw_x) * (100000.0 * (180.0 / 3.14159265358979323846) / kEarthRadiusMeters);
        return static_cast<std::int32_t>(std::floor(d1 + 0.5));
    }

    static QTreeCode encode_e5(std::int32_t lat_e5, std::int32_t lon_e5, int depth) {
        double y = mercator_y(lat_e5 / 100000.0);
        double x = mercator_x(lon_e5 / 100000.0);
        std::int64_t lo_lat = -static_cast<std::int64_t>(kWebMercatorBound);
        std::int64_t hi_lat = static_cast<std::int64_t>(kWebMercatorBound);
        std::int64_t lo_lon = -static_cast<std::int64_t>(kWebMercatorBound);
        std::int64_t hi_lon = static_cast<std::int64_t>(kWebMercatorBound);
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
        std::uint32_t lo = (static_cast<std::uint32_t>(combined) & ~0x3Fu) | static_cast<std::uint32_t>(depth & 0x3F);
        std::uint32_t hi = static_cast<std::uint32_t>(combined >> 32);
        return {lo, hi};
    }

    std::pair<std::int32_t, std::int32_t> decode_min_lat_lon_e5() const {
        int d = depth();
        std::int64_t lo_lat = -static_cast<std::int64_t>(kWebMercatorBound);
        std::int64_t hi_lat = static_cast<std::int64_t>(kWebMercatorBound);
        std::int64_t lo_lon = -static_cast<std::int64_t>(kWebMercatorBound);
        std::int64_t hi_lon = static_cast<std::int64_t>(kWebMercatorBound);
        if (d > 0) {
            std::uint64_t combined = (static_cast<std::uint64_t>(high) << 32) | low;
            int shift = 56;
            for (int i = 0; i < d; ++i) {
                int q = static_cast<int>((combined >> shift) & 3ULL);
                std::int64_t mid_lat = (lo_lat + hi_lat) / 2;
                std::int64_t mid_lon = (lo_lon + hi_lon) / 2;
                switch (q) {
                    case 0: hi_lat = mid_lat; hi_lon = mid_lon; break;
                    case 1: hi_lat = mid_lat; lo_lon = mid_lon; break;
                    case 2: lo_lat = mid_lat; hi_lon = mid_lon; break;
                    case 3: lo_lat = mid_lat; lo_lon = mid_lon; break;
                    default: break;
                }
                shift -= 2;
            }
        }
        return {inverse_lat_e5(lo_lat), inverse_lon_e5(lo_lon)};
    }
};

// ---------------------------------------------------------------------------
// String & routing semantics helpers
// ---------------------------------------------------------------------------

std::string trim_copy(const std::string& s) {
    std::size_t b = 0;
    while (b < s.size() && std::isspace(static_cast<unsigned char>(s[b]))) ++b;
    std::size_t e = s.size();
    while (e > b && std::isspace(static_cast<unsigned char>(s[e - 1]))) --e;
    return s.substr(b, e - b);
}

std::string to_upper_ascii(const std::string& s) {
    std::string out = s;
    for (char& c : out) {
        c = static_cast<char>(std::toupper(static_cast<unsigned char>(c)));
    }
    return out;
}

double approx_meters(FixedPoint a, FixedPoint b) {
    double lat1 = (a.lat_e5 / 100000.0) * kDegToRad;
    double lat2 = (b.lat_e5 / 100000.0) * kDegToRad;
    double dlat = lat2 - lat1;
    double dlon = ((b.lon_e5 - a.lon_e5) / 100000.0) * kDegToRad * std::cos(0.5 * (lat1 + lat2));
    return std::hypot(dlat, dlon) * kApproxEarthRadiusMeters;
}

int compute_segment_length_m(const std::vector<FixedPoint>& pts) {
    if (pts.size() < 2) return 1;
    double total = 0.0;
    for (std::size_t i = 1; i < pts.size(); ++i) {
        total += approx_meters(pts[i - 1], pts[i]);
    }
    return std::max(1, static_cast<int>(std::llround(total)));
}

int bearing7(FixedPoint from, FixedPoint to) {
    double dy = static_cast<double>(to.lat_e5 - from.lat_e5);
    double dx = static_cast<double>(to.lon_e5 - from.lon_e5) * std::cos((from.lat_e5 / 100000.0) * kDegToRad);
    double angle = std::atan2(dx, dy) * (180.0 / 3.14159265358979323846);
    if (angle < 0.0) angle += 360.0;
    int b = static_cast<int>(std::llround(angle * 128.0 / 360.0));
    return std::min(127, std::max(0, b)) & 0x7F;
}

// Look ahead along a polyline to avoid 1-2m OSM curb/stop-line node quantization noise.
int bearing7_endpoint(const std::vector<FixedPoint>& pts, bool from_end) {
    if (pts.size() < 2) return 0;
    constexpr std::int64_t kMinLookaheadSq = 15LL * 15LL; // ~15m in 1e-5 deg
    const FixedPoint origin = from_end ? pts.back() : pts.front();
    FixedPoint target = from_end ? pts.front() : pts.back();
    if (!from_end) {
        for (std::size_t i = 1; i < pts.size(); ++i) {
            std::int64_t dlat = static_cast<std::int64_t>(pts[i].lat_e5) - origin.lat_e5;
            std::int64_t dlon = static_cast<std::int64_t>(pts[i].lon_e5) - origin.lon_e5;
            if (dlat * dlat + dlon * dlon >= kMinLookaheadSq) {
                target = pts[i];
                break;
            }
        }
    } else {
        for (std::size_t i = pts.size() - 1; i-- > 0;) {
            std::int64_t dlat = static_cast<std::int64_t>(pts[i].lat_e5) - origin.lat_e5;
            std::int64_t dlon = static_cast<std::int64_t>(pts[i].lon_e5) - origin.lon_e5;
            if (dlat * dlat + dlon * dlon >= kMinLookaheadSq) {
                target = pts[i];
                break;
            }
        }
    }
    if (target.lat_e5 == origin.lat_e5 && target.lon_e5 == origin.lon_e5) {
        target = from_end ? pts[pts.size() - 2] : pts[1];
    }
    return bearing7(origin, target);
}

std::uint8_t dir_flags_from_segment(std::uint8_t seg_flags) {
    bool ow_fwd = (seg_flags & 0x01u) != 0;
    bool ow_rev = (seg_flags & 0x02u) != 0;
    if (ow_fwd && !ow_rev) return 1;
    if (ow_rev && !ow_fwd) return 2;
    return 3;
}

int sec8_index_for_segment(const RoadSegment& seg, std::uint8_t dir_flags) {
    const int rt = std::min<int>(seg.road_type, 7);
    const int fow_idx = (seg.form_of_way == 0 || seg.form_of_way == 4) ? 2 : ((seg.form_of_way == 3) ? 1 : 0);
    const int df = dir_flags & 3;
    const int dir_idx = (df == 1) ? 1 : ((df == 2) ? 2 : 0);
    return (rt * 3 + fow_idx) * 3 + dir_idx;
}

int parse_house_number(const std::string& raw) {
    int val = 0;
    bool any = false;
    for (char c : raw) {
        if (c >= '0' && c <= '9') {
            any = true;
            if (val > 100000000) break;
            val = val * 10 + (c - '0');
        } else if (any) {
            break;
        }
    }
    return any && val > 0 ? val : 0;
}

struct RouteShield {
    std::string ref;
    int shield_id = 0;
};

int lookup_state_shield_id(const std::string& st) {
    static const std::unordered_map<std::string, int> kMap = {
        {"AL", 11564}, {"AK", 11565}, {"AZ", 11566}, {"AR", 11567}, {"CA", 11568},
        {"CO", 11569}, {"CT", 11570}, {"DE", 11571}, {"FL", 11572}, {"GA", 11573},
        {"HI", 11574}, {"ID", 11575}, {"IL", 11576}, {"IN", 11577}, {"IA", 11578},
        {"KS", 11579}, {"KY", 11580}, {"LA", 11581}, {"ME", 11582}, {"MD", 11583},
        {"MA", 11584}, {"MI", 11585}, {"MN", 11586}, {"MS", 11587}, {"MO", 11588},
        {"MT", 11589}, {"NE", 11590}, {"NV", 11591}, {"NH", 11592}, {"NJ", 11593},
        {"NM", 11594}, {"NY", 11595}, {"NC", 11596}, {"ND", 11597}, {"OH", 11598},
        {"OK", 11599}, {"OR", 11601}, {"PA", 11602}, {"RI", 11603}, {"SC", 11604},
        {"SD", 11605}, {"TN", 11606}, {"TX", 11608}, {"UT", 11609}, {"VT", 11610},
        {"VA", 11612}, {"WA", 11613}, {"DC", 11614}, {"WV", 11615}, {"WI", 11616},
        {"WY", 11617}, {"PR", 11618},
    };
    auto it = kMap.find(st);
    return it != kMap.end() ? it->second : -1;
}

std::vector<RouteShield> classify_route_ref(const std::string& raw_ref) {
    std::vector<RouteShield> out;
    if (raw_ref.empty()) return out;
    std::size_t pos = 0;
    while (pos <= raw_ref.size()) {
        std::size_t semi = raw_ref.find(';', pos);
        if (semi == std::string::npos) semi = raw_ref.size();
        std::string tok = trim_copy(raw_ref.substr(pos, semi - pos));
        pos = semi + 1;
        if (tok.empty()) continue;

        // Match ^([A-Za-z]{1,3})\s+(\d+[A-Za-z]?)
        std::size_t i = 0;
        while (i < tok.size() && std::isalpha(static_cast<unsigned char>(tok[i]))) ++i;
        if (i >= 1 && i <= 3 && i < tok.size() && std::isspace(static_cast<unsigned char>(tok[i]))) {
            std::size_t j = i;
            while (j < tok.size() && std::isspace(static_cast<unsigned char>(tok[j]))) ++j;
            if (j < tok.size() && std::isdigit(static_cast<unsigned char>(tok[j]))) {
                std::string prefix = to_upper_ascii(tok.substr(0, i));
                if (prefix == "I") {
                    out.push_back({tok, 11364});
                } else if (prefix == "US") {
                    out.push_back({tok, 11464});
                } else if (prefix.size() == 2) {
                    int sid = lookup_state_shield_id(prefix);
                    if (sid > 0) {
                        out.push_back({tok, sid});
                    }
                }
            }
        }
    }
    return out;
}

std::string format_ref_for_display(const std::string& raw_ref) {
    if (raw_ref.empty()) return "";
    std::string sb;
    std::size_t pos = 0;
    while (pos <= raw_ref.size()) {
        std::size_t semi = raw_ref.find(';', pos);
        if (semi == std::string::npos) semi = raw_ref.size();
        std::string tok = trim_copy(raw_ref.substr(pos, semi - pos));
        pos = semi + 1;
        if (tok.empty()) continue;

        std::string formatted = tok;
        // Check ^(I|US|[A-Z]{2})\s+(\d+.*)$ (case-insensitive)
        std::size_t i = 0;
        while (i < tok.size() && std::isalpha(static_cast<unsigned char>(tok[i]))) ++i;
        if (i >= 1 && i <= 2 && i < tok.size() && std::isspace(static_cast<unsigned char>(tok[i]))) {
            std::string pfx = to_upper_ascii(tok.substr(0, i));
            if (pfx == "I" || pfx == "US" || pfx.size() == 2) {
                std::size_t j = i;
                while (j < tok.size() && std::isspace(static_cast<unsigned char>(tok[j]))) ++j;
                if (j < tok.size() && std::isdigit(static_cast<unsigned char>(tok[j]))) {
                    formatted = pfx + "-" + tok.substr(j);
                }
            }
        }
        if (!sb.empty()) sb += " / ";
        sb += formatted;
    }
    return sb;
}

std::string effective_road_name(const RoadSegment& s) {
    std::string nm = trim_copy(s.name);
    std::string fmt_ref = format_ref_for_display(s.ref);
    if (nm.empty()) return fmt_ref;
    if (s.road_type == 0 && !fmt_ref.empty() && s.form_of_way != 3) {
        // On motorways, prefer the route ref (e.g. "I-85") over ceremonial/bridge
        // names unless the name already contains the route number (e.g. "I-85 North").
        std::size_t k = 0;
        while (k < fmt_ref.size()) {
            if (std::isdigit(static_cast<unsigned char>(fmt_ref[k]))) {
                std::size_t end = k;
                while (end < fmt_ref.size() && std::isdigit(static_cast<unsigned char>(fmt_ref[end]))) ++end;
                std::string num = fmt_ref.substr(k, end - k);
                std::size_t found = nm.find(num);
                while (found != std::string::npos) {
                    bool left_ok = (found == 0) || !std::isdigit(static_cast<unsigned char>(nm[found - 1]));
                    bool right_ok = (found + num.size() == nm.size()) || !std::isdigit(static_cast<unsigned char>(nm[found + num.size()]));
                    if (left_ok && right_ok) {
                        return nm;
                    }
                    found = nm.find(num, found + 1);
                }
                k = end;
            } else {
                ++k;
            }
        }
        return fmt_ref;
    }
    return nm;
}

// ---------------------------------------------------------------------------
// TableSymbol, CanonicalHuffmanTable, tables.binary, Bits414Codec
// ---------------------------------------------------------------------------

struct TableSymbol {
    std::array<bool, 12> flags{};
    int code = 0;
    int value_a = 0;
    int value_b = 0;
    int left_parity = 0;
    int right_parity = 0;
    int count_e = 0;
    int number_scheme = 0;

    std::vector<std::uint8_t> encode(std::size_t stride) const {
        BitWriterMsb w;
        for (int i = 0; i < 12; ++i) w.write_bit(flags[i]);
        w.write_bits(static_cast<std::uint64_t>(code & 0x3), 2);
        if (flags[0]) w.write_bits(static_cast<std::uint64_t>(value_a & 0x1F), 5);
        if (flags[1]) w.write_bits(static_cast<std::uint64_t>(value_b & 0x1F), 5);
        if (flags[2]) w.write_bits(static_cast<std::uint64_t>(left_parity & 0x3), 2);
        if (flags[3]) w.write_bits(static_cast<std::uint64_t>(right_parity & 0x3), 2);
        if (flags[4]) w.write_bits(static_cast<std::uint64_t>((count_e == 8 ? 0 : count_e) & 0x7), 3);
        if (flags[7]) w.write_bits(static_cast<std::uint64_t>(number_scheme & 0x7), 3);
        std::vector<std::uint8_t> out = w.bytes();
        out.resize(stride, 0);
        return out;
    }

    static TableSymbol numeric(bool has_left, int left_par, bool has_right, int right_par) {
        TableSymbol s;
        s.flags[2] = has_left;
        s.flags[3] = has_right;
        s.flags[4] = true;
        s.flags[5] = has_left;
        s.flags[6] = has_right;
        s.flags[7] = true;
        s.flags[8] = has_left;
        s.flags[9] = has_right;
        s.flags[11] = true;
        s.left_parity = has_left ? left_par : 0;
        s.right_parity = has_right ? right_par : 0;
        s.count_e = 1;
        s.number_scheme = 3;
        return s;
    }

    static TableSymbol text(bool has_left, bool has_right) {
        TableSymbol s;
        s.flags[2] = has_left;
        s.flags[3] = has_right;
        s.flags[4] = true;
        s.flags[5] = has_left;
        s.flags[6] = has_right;
        s.flags[7] = true;
        s.flags[8] = has_left;
        s.flags[9] = has_right;
        s.flags[11] = false;
        s.left_parity = has_left ? 3 : 0;
        s.right_parity = has_right ? 3 : 0;
        s.count_e = 1;
        s.number_scheme = 2;
        return s;
    }

    TableSymbol with_kind7_ref() const {
        TableSymbol copy = *this;
        copy.flags[10] = true;
        return copy;
    }
};

struct HuffBucket {
    std::uint32_t first_code = 0;
    int bit_length = 0;
    std::uint32_t symbol_base = 0;
};

struct EncodedCode {
    std::uint32_t left_aligned_code = 0;
    int bit_length = 0;
};

struct HuffTable {
    std::vector<HuffBucket> buckets;
    std::uint32_t symbol_stride = 0;
    std::vector<std::uint8_t> symbols;
    std::uint32_t sentinel_index = kSentinelU32;

    std::uint32_t symbol_count() const {
        return symbol_stride == 0 ? 0 : static_cast<std::uint32_t>(symbols.size() / symbol_stride);
    }

    EncodedCode encode_index(std::uint32_t index) const {
        for (const auto& b : buckets) {
            if (b.bit_length == 0 || b.bit_length > 32 || index < b.symbol_base) continue;
            std::uint64_t offset = index - b.symbol_base;
            int shift = 32 - b.bit_length;
            if (b.bit_length < 32 && offset >= (1ULL << b.bit_length)) continue;
            std::uint32_t candidate = b.first_code + static_cast<std::uint32_t>(offset << shift);
            // Verify bucket resolution
            std::size_t bi = 0;
            while (bi < buckets.size() && candidate >= buckets[bi].first_code) ++bi;
            if (bi == 0) continue;
            const auto& res = buckets[bi - 1];
            if (res.bit_length != b.bit_length) continue;
            std::uint32_t got = ((candidate - res.first_code) >> (32 - res.bit_length)) + res.symbol_base;
            if (got == index) {
                return {candidate, b.bit_length};
            }
        }
        throw std::runtime_error("Huffman encode_index failed");
    }

    EncodedCode encode_sentinel() const {
        return encode_index(sentinel_index);
    }

    int find_symbol(const std::vector<std::uint8_t>& payload) const {
        std::uint32_t n = symbol_count();
        for (std::uint32_t i = 0; i < n; ++i) {
            if (std::memcmp(symbols.data() + i * symbol_stride, payload.data(), symbol_stride) == 0) {
                return static_cast<int>(i);
            }
        }
        return -1;
    }

    void serialize(std::vector<std::uint8_t>& out) const {
        write_u32_le_vec(out, static_cast<std::uint32_t>(buckets.size()));
        write_u32_le_vec(out, symbol_count());
        write_u32_le_vec(out, symbol_stride);
        write_u32_le_vec(out, sentinel_index);
        for (const auto& b : buckets) {
            write_u32_le_vec(out, b.first_code);
            std::uint32_t packed = (b.symbol_base << 8) | static_cast<std::uint32_t>(b.bit_length & 0xFF);
            write_u32_le_vec(out, packed);
        }
        out.insert(out.end(), symbols.begin(), symbols.end());
    }

    static HuffTable build(const std::vector<std::pair<std::vector<std::uint8_t>, std::uint64_t>>& entries,
                           std::uint32_t sentinel_idx) {
        std::size_t n = entries.size();
        std::uint32_t stride = static_cast<std::uint32_t>(entries[0].first.size());
        std::vector<int> lengths(n, 1);

        if (n > 1) {
            struct HNode {
                std::uint64_t freq;
                int seq;
                int entry_idx;
                int left;
                int right;
            };
            std::vector<HNode> nodes;
            nodes.reserve(2 * n);
            auto cmp = [&nodes](int a, int b) {
                if (nodes[a].freq != nodes[b].freq) return nodes[a].freq > nodes[b].freq;
                return nodes[a].seq > nodes[b].seq;
            };
            std::priority_queue<int, std::vector<int>, decltype(cmp)> pq(cmp);
            int seq = 0;
            for (std::size_t i = 0; i < n; ++i) {
                int idx = static_cast<int>(nodes.size());
                nodes.push_back({std::max<std::uint64_t>(1, entries[i].second), seq++, static_cast<int>(i), -1, -1});
                pq.push(idx);
            }
            while (pq.size() > 1) {
                int a = pq.top(); pq.pop();
                int b = pq.top(); pq.pop();
                int idx = static_cast<int>(nodes.size());
                nodes.push_back({nodes[a].freq + nodes[b].freq, seq++, -1, a, b});
                pq.push(idx);
            }
            auto walk = [&](auto& self, int nid, int depth) -> void {
                const auto& nd = nodes[nid];
                if (nd.entry_idx >= 0) {
                    lengths[nd.entry_idx] = (depth == 0) ? 1 : depth;
                    return;
                }
                self(self, nd.left, depth + 1);
                self(self, nd.right, depth + 1);
            };
            walk(walk, pq.top(), 0);
        }

        std::vector<std::size_t> order(n);
        for (std::size_t i = 0; i < n; ++i) order[i] = i;
        std::sort(order.begin(), order.end(), [&](std::size_t a, std::size_t b) {
            if (lengths[a] != lengths[b]) return lengths[a] < lengths[b];
            return a < b;
        });

        int max_len = 0;
        for (int l : lengths) max_len = std::max(max_len, l);
        std::vector<int> bl_count(max_len + 1, 0);
        for (int l : lengths) ++bl_count[l];
        std::vector<std::uint32_t> next_code(max_len + 1, 0);
        std::uint32_t code = 0;
        for (int l = 1; l <= max_len; ++l) {
            code = (code + static_cast<std::uint32_t>(bl_count[l - 1])) << 1;
            next_code[l] = code;
        }

        HuffTable tbl;
        tbl.symbol_stride = stride;
        tbl.sentinel_index = sentinel_idx;
        tbl.symbols.resize(n * stride);
        int prev_len = -1;
        std::uint32_t out_count = 0;
        for (std::size_t idx : order) {
            int l = lengths[idx];
            if (l != prev_len) {
                std::uint32_t start = next_code[l];
                tbl.buckets.push_back({start << (32 - l), l, out_count});
                prev_len = l;
            }
            ++next_code[l];
            std::memcpy(tbl.symbols.data() + out_count * stride, entries[idx].first.data(), stride);
            ++out_count;
        }
        return tbl;
    }
};

std::array<HuffTable, 5> build_compiler_tables() {
    std::vector<std::pair<std::vector<std::uint8_t>, std::uint64_t>> t0;
    std::unordered_set<std::string> seen;
    auto add_t0 = [&](const TableSymbol& sym, std::uint64_t freq) {
        auto enc = sym.encode(5);
        std::string key(reinterpret_cast<const char*>(enc.data()), enc.size());
        if (seen.insert(key).second) {
            t0.emplace_back(std::move(enc), freq);
        }
    };

    TableSymbol sym0;
    add_t0(sym0, 100);
    add_t0(sym0.with_kind7_ref(), 30);

    TableSymbol sym1;
    sym1.flags[5] = true;
    sym1.flags[6] = true;
    sym1.flags[11] = true;
    add_t0(sym1, 30);

    TableSymbol sym2;
    sym2.flags[11] = true;
    add_t0(sym2, 20);

    const int parities[3] = {1, 2, 3};
    for (int p : parities) {
        auto ls = TableSymbol::numeric(true, p, false, 0);
        auto rs = TableSymbol::numeric(false, 0, true, p);
        add_t0(ls, 40);
        add_t0(ls.with_kind7_ref(), 12);
        add_t0(rs, 40);
        add_t0(rs.with_kind7_ref(), 12);
    }
    for (int lp : parities) {
        for (int rp : parities) {
            auto bs = TableSymbol::numeric(true, lp, true, rp);
            add_t0(bs, 35);
            add_t0(bs.with_kind7_ref(), 10);
        }
    }
    auto tl = TableSymbol::text(true, false);
    auto tr = TableSymbol::text(false, true);
    auto tb = TableSymbol::text(true, true);
    add_t0(tl, 15); add_t0(tl.with_kind7_ref(), 5);
    add_t0(tr, 15); add_t0(tr.with_kind7_ref(), 5);
    add_t0(tb, 15); add_t0(tb.with_kind7_ref(), 5);

    auto build_delta_tbl = [](const std::vector<std::int16_t>& vals) {
        std::vector<std::pair<std::vector<std::uint8_t>, std::uint64_t>> entries;
        entries.reserve(vals.size());
        for (std::size_t i = 0; i < vals.size(); ++i) {
            std::vector<std::uint8_t> p(2);
            std::uint16_t u = static_cast<std::uint16_t>(vals[i]);
            p[0] = static_cast<std::uint8_t>(u & 0xFFu);
            p[1] = static_cast<std::uint8_t>((u >> 8) & 0xFFu);
            std::uint64_t freq = (i + 1 == vals.size()) ? 1ULL : std::max<std::uint64_t>(10, 200 - i * 10);
            entries.emplace_back(std::move(p), freq);
        }
        return HuffTable::build(entries, static_cast<std::uint32_t>(vals.size() - 1));
    };

    auto build_road_tbl = [](std::size_t stride) {
        std::vector<std::pair<std::vector<std::uint8_t>, std::uint64_t>> entries;
        for (int v = 0; v < 8; ++v) {
            std::vector<std::uint8_t> sym(stride, 0);
            sym[0] = static_cast<std::uint8_t>(v);
            entries.emplace_back(std::move(sym), static_cast<std::uint64_t>(std::max(1, 32 >> v)));
        }
        return HuffTable::build(entries, static_cast<std::uint32_t>(entries.size() - 1));
    };

    return {
        HuffTable::build(t0, kSentinelU32),
        build_delta_tbl({0, 1, 2, -1, -2, 4, 6, 8, 10, 12, 16, 20, 50, 98, 100, 0}),
        build_delta_tbl({0, 2, 4, 6, 8, 10, 12, 16, 18, 20, 30, 50, 98, 100, 200, 0}),
        build_road_tbl(4),
        build_road_tbl(2)
    };
}

struct HouseRange {
    bool has_left = false;
    bool has_right = false;
    std::int64_t left_start = 0;
    std::int64_t left_end = 0;
    std::int64_t right_start = 0;
    std::int64_t right_end = 0;
};

struct SegmentHouseRange {
    TableSymbol symbol;
    HouseRange range;
};

std::vector<std::uint8_t> encode_bits414_single(
    const TableSymbol& sym,
    const HouseRange* hr,
    std::int64_t kind7_ref, // < 0 if none
    const std::array<HuffTable, 5>& tables) {
    std::vector<std::uint8_t> out;
    out.push_back(1); // 1 element

    BitWriterMsb bits;
    int sym_idx = tables[0].find_symbol(sym.encode(tables[0].symbol_stride));
    if (sym_idx < 0) {
        throw std::runtime_error("Bits414 symbol missing from Table 0");
    }
    auto sym_code = tables[0].encode_index(static_cast<std::uint32_t>(sym_idx));
    bits.write_left_aligned_code32(sym_code.left_aligned_code, sym_code.bit_length);

    std::vector<std::int64_t> varints;
    if (sym.flags[11] && (sym.flags[5] || sym.flags[6]) && hr != nullptr) {
        std::int64_t base = 0;
        std::array<std::int64_t, 3> deltas{};
        std::array<int, 3> tbl_ids{};
        int nd = 0;
        if (hr->has_left && hr->has_right) {
            base = hr->left_start;
            deltas = {hr->right_start - base, hr->left_end - base, hr->right_end - hr->left_end};
            tbl_ids = {1, 2, 1};
            nd = 3;
        } else if (hr->has_left) {
            base = hr->left_start;
            deltas[0] = hr->left_end - base;
            tbl_ids[0] = 2;
            nd = 1;
        } else {
            base = hr->right_start;
            deltas[0] = hr->right_end - base;
            tbl_ids[0] = 2;
            nd = 1;
        }
        varints.push_back(base);
        for (int k = 0; k < nd; ++k) {
            const auto& dtbl = tables[tbl_ids[k]];
            std::int64_t d = deltas[k];
            bool resolved = false;
            EncodedCode dc{};
            if (d >= -32768 && d <= 32767) {
                std::uint32_t cnt = dtbl.symbol_count();
                for (std::uint32_t i = 0; i < cnt; ++i) {
                    if (i == dtbl.sentinel_index) continue;
                    const std::uint8_t* p = dtbl.symbols.data() + i * dtbl.symbol_stride;
                    std::int16_t s = static_cast<std::int16_t>(static_cast<std::uint16_t>(p[0]) | (static_cast<std::uint16_t>(p[1]) << 8));
                    if (s == d) {
                        dc = dtbl.encode_index(i);
                        resolved = true;
                        break;
                    }
                }
            }
            if (!resolved) {
                dc = dtbl.encode_sentinel();
            }
            bits.write_left_aligned_code32(dc.left_aligned_code, dc.bit_length);
            if (!resolved) {
                varints.push_back(d);
            }
        }
    }

    out.insert(out.end(), bits.bytes().begin(), bits.bytes().end());
    for (std::int64_t v : varints) {
        write_bigend128_s_vec(out, v);
    }
    if (sym.flags[10] && kind7_ref >= 0) {
        write_bigend128_u_vec(out, static_cast<std::uint64_t>(kind7_ref));
    }
    return out;
}

// ---------------------------------------------------------------------------
// common_data.binary builder
// ---------------------------------------------------------------------------

struct BuiltCommonData {
    std::vector<std::uint8_t> bytes;
    std::array<int, 4> admin_schema_idx{}; // (has_loc ? 2 : 0) | (has_zip ? 1 : 0)
    std::array<int, 4> sec6_idx{};         // -1 if none
    std::unordered_map<std::string, int> sec7_idx_by_shield_key;
};

std::string region_numeric_country(const RegionProfile& profile) {
    if (profile.region_code == "EU") return "826";
    if (profile.region_code == "ANZ") return "036";
    return "840";
}

std::string format_shield_key(const RegionProfile& profile, const RouteShield& s) {
    std::string cc = region_numeric_country(profile);
    int family = s.shield_id >= 11264 ? (s.shield_id - 11264) : std::max(0, s.shield_id);
    family %= 1000000;
    char buf[16];
    std::snprintf(buf, sizeof(buf), "01%s%06d", cc.c_str(), family);
    return std::string(buf);
}

std::vector<std::uint8_t> encode_offset_section(const std::vector<std::vector<std::uint8_t>>& records) {
    std::vector<std::uint8_t> out;
    std::uint32_t cum = 0;
    for (const auto& r : records) {
        cum += static_cast<std::uint32_t>(r.size());
        write_u32_le_vec(out, cum);
    }
    for (const auto& r : records) {
        out.insert(out.end(), r.begin(), r.end());
    }
    return out;
}

BuiltCommonData build_common_data(
    const RegionProfile& profile,
    const std::vector<std::string>& speeds,
    const std::vector<RouteShield>& shields) {
    BuiltCommonData res;

    // Sec 0: time rule
    std::vector<std::uint8_t> sec0;
    if (profile.region_code == "EU") {
        sec0 = {0x3C, 0x00, 0x3C, 0x01, 0x42, 3, 41, 2, 0x01, 0x42, 10, 41, 3};
    } else if (profile.region_code == "ANZ") {
        sec0 = {0x58, 0x02, 0x3C, 0x01, 0x42, 3, 41, 2, 0x01, 0x42, 10, 41, 3};
    } else {
        sec0 = {0xD4, 0xFE, 0x3C, 0x01, 0x42, 3, 21, 2, 0x01, 0x42, 11, 11, 2};
    }

    // Sec 1: minimal calendar leaf
    std::vector<std::uint8_t> sec1 = {0x00, 0x00, 0x00, 0x00};

    // Sec 2: speed strings
    std::vector<std::vector<std::uint8_t>> sec2_recs;
    std::unordered_set<std::string> seen_sp;
    auto add_sp = [&](const std::string& sp) {
        if (seen_sp.insert(sp).second) {
            std::vector<std::uint8_t> r(sp.begin(), sp.end());
            r.push_back(0);
            sec2_recs.push_back(std::move(r));
        }
    };
    if (speeds.empty()) {
        add_sp("45%VD=1");
        add_sp("65%VD=1");
        add_sp("80%VD=1");
        add_sp("105%VD=1");
    } else {
        for (const auto& sp : speeds) add_sp(sp);
    }

    // Sec 3 & 4: literal & vocal lang (4 bytes each)
    std::string lit = profile.literal_lang.empty() ? "ENG" : profile.literal_lang;
    std::string voc = profile.vocal_lang.empty() ? "ENU" : profile.vocal_lang;
    lit.resize(3, ' ');
    voc.resize(3, ' ');
    std::vector<std::uint8_t> sec3_rec = {
        static_cast<std::uint8_t>(lit[0]), static_cast<std::uint8_t>(lit[1]), static_cast<std::uint8_t>(lit[2]), 0
    };
    std::vector<std::uint8_t> sec4_rec = {
        static_cast<std::uint8_t>(voc[0]), static_cast<std::uint8_t>(voc[1]), static_cast<std::uint8_t>(voc[2]), 0
    };

    // Sec 5 & 6: admin & postal schemas
    std::vector<std::vector<std::uint8_t>> sec5_recs;
    std::vector<std::vector<std::uint8_t>> sec6_recs;
    sec6_recs.emplace_back(6, 0);
    for (int has_loc = 0; has_loc <= 1; ++has_loc) {
        for (int has_zip = 0; has_zip <= 1; ++has_zip) {
            int key = (has_loc << 1) | has_zip;
            std::vector<std::uint8_t> s5(19, 0);
            s5[2] = 1; // State
            s5[5] = 1; // County
            if (has_loc) s5[11] = 1; // Locality
            if (has_zip) {
                s5[18] = 1;
                res.sec6_idx[key] = static_cast<int>(sec6_recs.size());
                std::vector<std::uint8_t> s6(6, 0);
                s6[4] = 1; // slot 20: ZIP (u16le = 1)
                sec6_recs.push_back(std::move(s6));
            } else {
                res.sec6_idx[key] = -1;
            }
            res.admin_schema_idx[key] = static_cast<int>(sec5_recs.size());
            sec5_recs.push_back(std::move(s5));
        }
    }

    // Sec 7: road shield family keys
    std::vector<std::vector<std::uint8_t>> sec7_recs;
    std::unordered_set<std::string> seen_shields;
    auto add_shield_key = [&](const std::string& k) {
        if (seen_shields.insert(k).second) {
            res.sec7_idx_by_shield_key[k] = static_cast<int>(sec7_recs.size());
            std::vector<std::uint8_t> r(k.begin(), k.end());
            r.push_back(0);
            sec7_recs.push_back(std::move(r));
        }
    };
    for (const auto& sh : shields) {
        add_shield_key(format_shield_key(profile, sh));
    }
    if (sec7_recs.empty()) {
        add_shield_key("01" + region_numeric_country(profile) + "000000");
    }

    // Sec 8: 72 road attribute flag entries (u16le): 8 road_types x 3 FOW x 3 directions.
    // Bits 13..12 select travel direction via DAT_1082d080 = {3, 1, 0, 2} in NavMapPluginMyGlobal.dll:
    //   3 -> 2 (bidirectional), 1 -> 1 (forward one-way), 2 -> 0 (reverse one-way), 0 -> 3 (closed).
    // Bits 10..8 encode priority/speed tier (1..5), bits 7..4 FOW (1=normal, 3=link, 4=roundabout),
    // and bits 3..0 road class (1=motorway/trunk, 2=primary, 3=secondary, 4=local, 6=service).
    static constexpr std::array<std::uint8_t, 8> kSec8RoadClass = {1, 1, 2, 3, 4, 4, 4, 6};
    static constexpr std::array<std::uint8_t, 8> kSec8Priority = {1, 1, 2, 2, 3, 3, 4, 4};
    static constexpr std::array<std::uint8_t, 3> kSec8Fow = {1, 3, 4};
    static constexpr std::array<std::uint8_t, 3> kSec8Dir = {3, 1, 2};
    std::vector<std::uint8_t> sec8;
    sec8.reserve(8 * 3 * 3 * 2);
    for (int rt = 0; rt < 8; ++rt) {
        for (int fow = 0; fow < 3; ++fow) {
            for (int dir = 0; dir < 3; ++dir) {
                std::uint16_t val = static_cast<std::uint16_t>(
                    (static_cast<std::uint16_t>(kSec8Dir[dir]) << 12) |
                    (static_cast<std::uint16_t>(kSec8Priority[rt]) << 8) |
                    (static_cast<std::uint16_t>(kSec8Fow[fow]) << 4) |
                    static_cast<std::uint16_t>(kSec8RoadClass[rt]));
                sec8.push_back(static_cast<std::uint8_t>(val & 0xFFu));
                sec8.push_back(static_cast<std::uint8_t>((val >> 8) & 0xFFu));
            }
        }
    }

    // Sec 9: 3-byte endpoint class table
    std::vector<std::uint8_t> sec9 = {0x10, 0x45, 0x00};

    std::array<std::vector<std::uint8_t>, 10> bodies = {
        encode_offset_section({sec0}),
        encode_offset_section({sec1}),
        encode_offset_section(sec2_recs),
        encode_offset_section({sec3_rec}),
        encode_offset_section({sec4_rec}),
        encode_offset_section(sec5_recs),
        encode_offset_section(sec6_recs),
        encode_offset_section(sec7_recs),
        std::move(sec8),
        std::move(sec9)
    };
    std::array<std::uint32_t, 10> counts = {
        1, 1,
        static_cast<std::uint32_t>(sec2_recs.size()),
        1, 1,
        static_cast<std::uint32_t>(sec5_recs.size()),
        static_cast<std::uint32_t>(sec6_recs.size()),
        static_cast<std::uint32_t>(sec7_recs.size()),
        72, 1
    };

    for (int i = 0; i < 10; ++i) {
        write_u32_le_vec(res.bytes, counts[i]);
        write_u32_le_vec(res.bytes, static_cast<std::uint32_t>(bodies[i].size()));
    }
    for (const auto& b : bodies) {
        res.bytes.insert(res.bytes.end(), b.begin(), b.end());
    }
    return res;
}

// ---------------------------------------------------------------------------
// Turn restriction tail entries & RoadBodyCodec & CachedShapePointCodec
// ---------------------------------------------------------------------------

struct TailEntry {
    int edge_id = 0;
    std::uint8_t kind = 1;       // 1=FROM, 2=VIA, 3=TO
    std::uint8_t turn_class = 4; // 0..14
    bool first_owner_to_target = true;
    int assoc_id = 0;
};

void append_road_tail(std::vector<std::uint8_t>& out,
                      bool has_len_ext,
                      std::uint64_t len_ext_offset,
                      const std::vector<TailEntry>* tails) {
    if (has_len_ext) {
        write_bigend128_u_vec(out, len_ext_offset);
    }
    if (tails != nullptr && !tails->empty()) {
        write_bigend128_u_vec(out, tails->size());
        for (const auto& te : *tails) {
            std::uint8_t ctrl = static_cast<std::uint8_t>(
                ((te.kind & 0x3u) << 6) |
                (te.first_owner_to_target ? 0x10u : 0u) |
                (te.turn_class & 0x0Fu));
            out.push_back(ctrl);
            write_bigend128_u_vec(out, static_cast<std::uint64_t>(te.assoc_id));
        }
    }
}

std::vector<std::uint8_t> encode_uncompressed_body(
    int owner_bearing,
    int opp_bearing,
    int target_selector,
    bool has_delta,
    std::int32_t target_record_delta,
    std::array<std::uint8_t, 4> tuple4,
    const HuffTable& table3,
    int raw_length_m,
    int attr_prefix_offset,
    bool has_len_ext,
    std::uint64_t len_ext_offset,
    const std::vector<TailEntry>* tails) {
    bool has_tail = (tails != nullptr && !tails->empty());
    if (has_tail) {
        tuple4[3] |= 0x80u;
    }

    std::vector<std::uint8_t> out;
    out.reserve(32);
    out.push_back(static_cast<std::uint8_t>(owner_bearing & 0x7F));
    out.push_back(static_cast<std::uint8_t>((opp_bearing & 0x7F) | (has_delta ? 0x80 : 0)));
    out.push_back(static_cast<std::uint8_t>(target_selector & 0xFF));
    if (has_delta) {
        write_bigend128_s_vec(out, target_record_delta);
    }

    EncodedCode code = table3.encode_sentinel();
    int byte_count = (code.bit_length + 13) / 8;
    int padding = byte_count * 8 - code.bit_length - 6;
    std::uint64_t token = (static_cast<std::uint64_t>(code.left_aligned_code >> (32 - code.bit_length)) << padding);
    for (int i = byte_count - 1; i >= 0; --i) {
        out.push_back(static_cast<std::uint8_t>((token >> (i * 8)) & 0xFFu));
    }
    out.insert(out.end(), tuple4.begin(), tuple4.end());
    write_bigend128_u_vec(out, static_cast<std::uint64_t>(std::max(0, raw_length_m)));
    write_bigend128_u_vec(out, static_cast<std::uint64_t>(std::max(0, attr_prefix_offset)));
    append_road_tail(out, has_len_ext, len_ext_offset, tails);
    return out;
}

std::vector<std::uint8_t> encode_compressed_shortcut_body(
    int owner_bearing,
    int opp_bearing,
    int target_selector,
    bool has_delta,
    std::int32_t target_record_delta,
    std::array<std::uint8_t, 2> tuple2,
    const HuffTable& table4,
    std::uint64_t shortcut_stream_offset,
    int raw_length_m,
    int fastest_cost,
    std::uint16_t local_weight_idx,
    bool has_len_ext,
    std::uint64_t len_ext_offset) {
    std::vector<std::uint8_t> out;
    out.reserve(32);
    out.push_back(static_cast<std::uint8_t>(0x80 | (owner_bearing & 0x7F)));
    out.push_back(static_cast<std::uint8_t>((opp_bearing & 0x7F) | (has_delta ? 0x80 : 0)));
    out.push_back(static_cast<std::uint8_t>(target_selector & 0xFF));
    if (has_delta) {
        write_bigend128_s_vec(out, target_record_delta);
    }

    EncodedCode code = table4.encode_sentinel();
    int byte_count = (code.bit_length + 9) / 8;
    int padding = byte_count * 8 - code.bit_length - 2;
    std::uint64_t token = (static_cast<std::uint64_t>(code.left_aligned_code >> (32 - code.bit_length)) << padding);
    for (int i = byte_count - 1; i >= 0; --i) {
        out.push_back(static_cast<std::uint8_t>((token >> (i * 8)) & 0xFFu));
    }
    out.push_back(tuple2[0]);
    out.push_back(tuple2[1]);
    write_bigend128_u_vec(out, 0);
    write_bigend128_u_vec(out, 0);
    write_bigend128_u_vec(out, shortcut_stream_offset);
    write_bigend128_u_vec(out, static_cast<std::uint64_t>(std::max(0, raw_length_m)));
    write_bigend128_u_vec(out, static_cast<std::uint64_t>(std::max(0, fastest_cost)));
    out.push_back(0);
    out.push_back(0);
    out.push_back(0);
    write_u16_le_vec(out, local_weight_idx);
    append_road_tail(out, has_len_ext, len_ext_offset, nullptr);
    return out;
}

std::vector<std::uint8_t> encode_cached_shape(
    const std::vector<FixedPoint>& pts,
    int /*length_m*/,
    const std::string& debug_label = "") {
    // Tolerance-based priority-queue Douglas-Peucker (~16m max perpendicular error, cap 128 pts).
    constexpr double kMaxErrSq = 15.0 * 15.0; // 15e-5 deg (~16.7m)
    constexpr std::size_t kMaxPoints = 128;
    std::vector<FixedPoint> sampled;
    if (pts.size() <= 2) {
        sampled = pts;
    } else {
        const double cos_lat = std::cos((pts.front().lat_e5 / 100000.0) * kDegToRad);
        auto best_split = [&](std::size_t a, std::size_t b) -> std::pair<double, std::size_t> {
            if (b <= a + 1) return {-1.0, a};
            const double ax = pts[a].lon_e5 * cos_lat;
            const double ay = static_cast<double>(pts[a].lat_e5);
            const double bx = pts[b].lon_e5 * cos_lat;
            const double by = static_cast<double>(pts[b].lat_e5);
            const double vx = bx - ax;
            const double vy = by - ay;
            const double len_sq = vx * vx + vy * vy;
            double max_d_sq = -1.0;
            std::size_t max_i = a;
            for (std::size_t i = a + 1; i < b; ++i) {
                const double px = pts[i].lon_e5 * cos_lat - ax;
                const double py = static_cast<double>(pts[i].lat_e5) - ay;
                double d_sq = 0.0;
                if (len_sq > 0.0) {
                    const double cross = px * vy - py * vx;
                    d_sq = (cross * cross) / len_sq;
                } else {
                    d_sq = px * px + py * py;
                }
                if (d_sq > max_d_sq) {
                    max_d_sq = d_sq;
                    max_i = i;
                }
            }
            return {max_d_sq, max_i};
        };

        struct Span {
            double err_sq;
            std::size_t a;
            std::size_t b;
            std::size_t split;
            bool operator<(const Span& o) const { return err_sq < o.err_sq; }
        };
        std::vector<std::uint8_t> keep(pts.size(), 0);
        keep.front() = 1;
        keep.back() = 1;
        std::size_t kept_count = 2;

        std::priority_queue<Span> pq;
        auto [e0, s0] = best_split(0, pts.size() - 1);
        if (e0 > kMaxErrSq) pq.push({e0, 0, pts.size() - 1, s0});

        while (!pq.empty() && kept_count < kMaxPoints) {
            Span top = pq.top();
            pq.pop();
            if (top.err_sq <= kMaxErrSq) break;
            if (keep[top.split]) continue;
            keep[top.split] = 1;
            ++kept_count;
            auto [el, sl] = best_split(top.a, top.split);
            if (el > kMaxErrSq) pq.push({el, top.a, top.split, sl});
            auto [er, sr] = best_split(top.split, top.b);
            if (er > kMaxErrSq) pq.push({er, top.split, top.b, sr});
        }

        sampled.reserve(kept_count);
        for (std::size_t i = 0; i < pts.size(); ++i) {
            if (keep[i]) sampled.push_back(pts[i]);
        }
    }
    (void)debug_label;

    std::int32_t base_lat = pts.front().lat_e5;
    std::int32_t base_lon = pts.front().lon_e5;
    std::vector<std::uint8_t> stream;
    write_u32_le_vec(stream, static_cast<std::uint32_t>(base_lat));
    write_u32_le_vec(stream, static_cast<std::uint32_t>(base_lon));
    for (const auto& p : sampled) {
        std::uint32_t dx = static_cast<std::uint32_t>(p.lat_e5 - base_lat);
        std::uint32_t dy = static_cast<std::uint32_t>(p.lon_e5 - base_lon);
        write_bigend128_u_vec(stream, dx);
        write_bigend128_u_vec(stream, dy);
    }

    std::vector<std::uint8_t> out;
    out.reserve(4 + stream.size());
    write_u16_le_vec(out, static_cast<std::uint16_t>(stream.size()));
    write_u16_le_vec(out, static_cast<std::uint16_t>(sampled.size()));
    out.insert(out.end(), stream.begin(), stream.end());
    return out;
}

// ---------------------------------------------------------------------------
// Primitive Node Table & EdgeCache
// ---------------------------------------------------------------------------

struct NodeTable {
    static constexpr std::int64_t kEmpty = std::numeric_limits<std::int64_t>::min();

    std::vector<std::int64_t> keys;
    std::vector<std::int32_t> vals;
    std::size_t mask = 0;
    std::size_t resize_thresh = 0;
    bool has_min_key = false;
    std::int32_t min_key_idx = -1;

    std::vector<std::int64_t> node_ids;
    std::vector<std::int32_t> lat_e5;
    std::vector<std::int32_t> lon_e5;

    explicit NodeTable(std::size_t expected = 1024) {
        std::size_t cap = 16;
        std::size_t target = std::max<std::size_t>(16, expected * 3 / 2 + 1);
        while (cap < target) cap <<= 1;
        keys.assign(cap, kEmpty);
        vals.assign(cap, -1);
        mask = cap - 1;
        resize_thresh = cap * 65 / 100;
    }

    static std::size_t mix64(std::int64_t z) {
        std::uint64_t x = static_cast<std::uint64_t>(z);
        x ^= x >> 33;
        x *= 0xff51afd7ed558ccdULL;
        x ^= x >> 33;
        x *= 0xc4ceb9fe1a85ec53ULL;
        x ^= x >> 33;
        return static_cast<std::size_t>(x);
    }

    int count() const { return static_cast<int>(node_ids.size()); }

    int find(std::int64_t osm_id) const {
        if (keys.empty()) return -1;
        if (osm_id == kEmpty) return has_min_key ? min_key_idx : -1;
        std::size_t slot = mix64(osm_id) & mask;
        while (true) {
            std::int64_t k = keys[slot];
            if (k == osm_id) return vals[slot];
            if (k == kEmpty) return -1;
            slot = (slot + 1) & mask;
        }
    }

    int get_or_add(std::int64_t osm_id, std::int32_t lat, std::int32_t lon) {
        if (osm_id == kEmpty) {
            if (!has_min_key) {
                has_min_key = true;
                min_key_idx = append_node(osm_id, lat, lon);
            }
            return min_key_idx;
        }
        std::size_t slot = mix64(osm_id) & mask;
        while (true) {
            std::int64_t k = keys[slot];
            if (k == osm_id) return vals[slot];
            if (k == kEmpty) {
                int idx = append_node(osm_id, lat, lon);
                keys[slot] = osm_id;
                vals[slot] = idx;
                if (node_ids.size() >= resize_thresh) rehash();
                return idx;
            }
            slot = (slot + 1) & mask;
        }
    }

    void drop_lookup_index() {
        std::vector<std::int64_t>().swap(keys);
        std::vector<std::int32_t>().swap(vals);
    }

private:
    int append_node(std::int64_t osm_id, std::int32_t lat, std::int32_t lon) {
        int idx = static_cast<int>(node_ids.size());
        node_ids.push_back(osm_id);
        lat_e5.push_back(lat);
        lon_e5.push_back(lon);
        return idx;
    }

    void rehash() {
        std::size_t new_cap = keys.size() << 1;
        std::size_t new_mask = new_cap - 1;
        std::vector<std::int64_t> nkeys(new_cap, kEmpty);
        std::vector<std::int32_t> nvals(new_cap, -1);
        for (std::size_t i = 0; i < keys.size(); ++i) {
            if (keys[i] == kEmpty) continue;
            std::size_t slot = mix64(keys[i]) & new_mask;
            while (nkeys[slot] != kEmpty) slot = (slot + 1) & new_mask;
            nkeys[slot] = keys[i];
            nvals[slot] = vals[i];
        }
        keys = std::move(nkeys);
        vals = std::move(nvals);
        mask = new_mask;
        resize_thresh = new_cap * 65 / 100;
    }
};

struct EdgeCache {
    int seg_count = 0;
    NodeTable* nodes = nullptr;
    std::vector<int> start_node_idx;
    std::vector<int> end_node_idx;
    std::vector<int> length_metres;
    std::vector<std::uint8_t> attr_b1;
    std::vector<std::uint8_t> attr_b2;
    std::vector<std::uint8_t> dir_flags;
    std::vector<std::int16_t> max_speed_kph;
    std::vector<std::uint8_t> edge_flipped;

    std::vector<int> node_owned_head;
    std::vector<int> node_owned_edges;
    std::vector<int> node_in_head;
    std::vector<int> node_in_edges;

    struct CoordOverride {
        std::int32_t s_lat, s_lon, e_lat, e_lon;
    };
    std::unordered_map<int, CoordOverride> endpoint_overrides;

    void init(int n_segs, NodeTable* nt) {
        seg_count = n_segs;
        nodes = nt;
        start_node_idx.resize(n_segs);
        end_node_idx.resize(n_segs);
        length_metres.resize(n_segs);
        attr_b1.resize(n_segs);
        attr_b2.resize(n_segs);
        dir_flags.resize(n_segs);
        max_speed_kph.resize(n_segs);
        edge_flipped.assign(n_segs, 0);
    }

    void reserve_for_streaming(std::size_t n_segs, NodeTable* nt) {
        seg_count = 0;
        nodes = nt;
        start_node_idx.reserve(n_segs);
        end_node_idx.reserve(n_segs);
        length_metres.reserve(n_segs);
        attr_b1.reserve(n_segs);
        attr_b2.reserve(n_segs);
        dir_flags.reserve(n_segs);
        max_speed_kph.reserve(n_segs);
        edge_flipped.reserve(n_segs);
    }

    int push_edge(int s_idx, int e_idx, int len_m, std::uint8_t b1, std::uint8_t b2,
                  std::uint8_t df, std::int16_t max_kph) {
        int ei = seg_count++;
        start_node_idx.push_back(s_idx);
        end_node_idx.push_back(e_idx);
        length_metres.push_back(len_m);
        attr_b1.push_back(b1);
        attr_b2.push_back(b2);
        dir_flags.push_back(df);
        max_speed_kph.push_back(max_kph);
        edge_flipped.push_back(0);
        return ei;
    }

    void build_adjacency_csr() {
        int n = nodes->count();
        node_owned_head.assign(n + 1, 0);
        node_in_head.assign(n + 1, 0);
        for (int ei = 0; ei < seg_count; ++ei) {
            ++node_owned_head[start_node_idx[ei] + 1];
            ++node_in_head[end_node_idx[ei] + 1];
        }
        for (int ni = 0; ni < n; ++ni) {
            node_owned_head[ni + 1] += node_owned_head[ni];
            node_in_head[ni + 1] += node_in_head[ni];
        }
        node_owned_edges.resize(seg_count);
        node_in_edges.resize(seg_count);
        std::vector<int> owned_cur = node_owned_head;
        std::vector<int> in_cur = node_in_head;
        for (int ei = 0; ei < seg_count; ++ei) {
            node_owned_edges[owned_cur[start_node_idx[ei]]++] = ei;
            node_in_edges[in_cur[end_node_idx[ei]]++] = ei;
        }
    }

    int edge_dir_rank(int ei, bool owned_view) const {
        int df = dir_flags[ei] & 3;
        if (owned_view) {
            if (df == 1) return 0;
            if (df == 3) return 1;
            if (df == 2) return 2;
            return 3;
        } else {
            if (df == 2) return 0;
            if (df == 3) return 1;
            if (df == 1) return 2;
            return 3;
        }
    }

    void sort_directional_base_csr() {
        int n = nodes->count();
        for (int u = 0; u < n; ++u) {
            auto cmp_owned = [&](int a, int b) {
                int ra = edge_dir_rank(a, true);
                int rb = edge_dir_rank(b, true);
                return ra != rb ? ra < rb : a < b;
            };
            auto cmp_in = [&](int a, int b) {
                int ra = edge_dir_rank(a, false);
                int rb = edge_dir_rank(b, false);
                return ra != rb ? ra < rb : a < b;
            };
            std::sort(node_owned_edges.begin() + node_owned_head[u],
                      node_owned_edges.begin() + node_owned_head[u + 1], cmp_owned);
            std::sort(node_in_edges.begin() + node_in_head[u],
                      node_in_edges.begin() + node_in_head[u + 1], cmp_in);
        }
    }

    int owned_count(int node_idx) const {
        return node_owned_head[node_idx + 1] - node_owned_head[node_idx];
    }

    int index_of_incoming(int node_idx, int edge_idx) const {
        int s = node_in_head[node_idx];
        int e = node_in_head[node_idx + 1];
        for (int p = s; p < e; ++p) {
            if (node_in_edges[p] == edge_idx) return p - s;
        }
        return -1;
    }

    std::int32_t start_lat_e5(int ei) const {
        auto it = endpoint_overrides.find(ei);
        return it != endpoint_overrides.end() ? it->second.s_lat : nodes->lat_e5[start_node_idx[ei]];
    }

    std::int32_t start_lon_e5(int ei) const {
        auto it = endpoint_overrides.find(ei);
        return it != endpoint_overrides.end() ? it->second.s_lon : nodes->lon_e5[start_node_idx[ei]];
    }

    std::array<std::uint8_t, 4> to_tuple4(int ei, bool has_tail) const {
        const int df = dir_flags[ei] & 3;
        const std::uint8_t b0 = (df == 1) ? 0x80u : ((df == 2) ? 0x40u : 0x00u);
        return {
            b0,
            attr_b1[ei],
            attr_b2[ei],
            static_cast<std::uint8_t>(0x40u | (has_tail ? 0x80u : 0x00u))
        };
    }

    std::vector<FixedPoint> oriented_points(int ei, const std::vector<FixedPoint>& pts) const {
        if (!edge_flipped[ei]) return pts;
        return std::vector<FixedPoint>(pts.rbegin(), pts.rend());
    }
};

// ---------------------------------------------------------------------------
// Balanced spatial cells
// ---------------------------------------------------------------------------

struct CellBucket {
    QTreeCode code;
    std::int32_t min_lat_e5 = 0;
    std::int32_t min_lon_e5 = 0;
    std::vector<int> node_indices;
    int record_idx = 0;
};

void sort_quad_keys(std::vector<std::uint64_t>& keys,
                    std::vector<int>& order,
                    std::vector<int>* aux,
                    std::size_t lo,
                    std::size_t hi) {
    if (hi - lo <= 1) return;
    std::vector<std::size_t> perm(hi - lo);
    for (std::size_t i = 0; i < perm.size(); ++i) perm[i] = lo + i;
    std::sort(perm.begin(), perm.end(), [&](std::size_t a, std::size_t b) {
        return keys[a] < keys[b];
    });
    std::vector<std::uint64_t> ktmp(hi - lo);
    std::vector<int> otmp(hi - lo);
    std::vector<int> atmp(aux ? (hi - lo) : 0);
    for (std::size_t i = 0; i < perm.size(); ++i) {
        ktmp[i] = keys[perm[i]];
        otmp[i] = order[perm[i]];
        if (aux) atmp[i] = (*aux)[perm[i]];
    }
    std::copy(ktmp.begin(), ktmp.end(), keys.begin() + static_cast<std::ptrdiff_t>(lo));
    std::copy(otmp.begin(), otmp.end(), order.begin() + static_cast<std::ptrdiff_t>(lo));
    if (aux) {
        std::copy(atmp.begin(), atmp.end(), aux->begin() + static_cast<std::ptrdiff_t>(lo));
    }
}

void subdivide_slice(
    QTreeCode code,
    std::vector<std::uint64_t>& qkeys,
    std::vector<int>& order,
    std::vector<int>* nonbase_owned_counts,
    std::size_t start,
    std::size_t end,
    const EdgeCache& edge_cache,
    bool is_base,
    std::vector<CellBucket>& out) {
    int count = static_cast<int>(end - start);
    int edge_vertices = 0;
    if (is_base) {
        for (std::size_t i = start; i < end; ++i) {
            edge_vertices += edge_cache.owned_count(order[i]) * 2;
        }
    } else {
        for (std::size_t i = start; i < end; ++i) {
            edge_vertices += (*nonbase_owned_counts)[i] * 2;
        }
    }

    if ((count > kMaxNodesPerCell || edge_vertices > 240) && code.depth() < kMaxCellDepth) {
        int child_depth = code.depth() + 1;
        std::uint64_t first_key = 0;
        bool multi = false;
        for (std::size_t i = start; i < end; ++i) {
            int ni = order[i];
            QTreeCode cc = QTreeCode::encode_e5(edge_cache.nodes->lat_e5[ni], edge_cache.nodes->lon_e5[ni], child_depth);
            std::uint64_t k = (static_cast<std::uint64_t>(cc.high) << 32) | cc.low;
            qkeys[i] = k;
            if (i == start) first_key = k;
            else if (k != first_key) multi = true;
        }
        if (multi) {
            sort_quad_keys(qkeys, order, nonbase_owned_counts, start, end);
            std::size_t s2 = start;
            while (s2 < end) {
                std::uint64_t k = qkeys[s2];
                std::size_t e2 = s2 + 1;
                while (e2 < end && qkeys[e2] == k) ++e2;
                QTreeCode sub{static_cast<std::uint32_t>(k), static_cast<std::uint32_t>(k >> 32)};
                subdivide_slice(sub, qkeys, order, nonbase_owned_counts, s2, e2, edge_cache, is_base, out);
                s2 = e2;
            }
            return;
        }
        QTreeCode sub{static_cast<std::uint32_t>(first_key), static_cast<std::uint32_t>(first_key >> 32)};
        subdivide_slice(sub, qkeys, order, nonbase_owned_counts, start, end, edge_cache, is_base, out);
        return;
    }

    auto [min_lat, min_lon] = code.decode_min_lat_lon_e5();
    CellBucket cb;
    cb.code = code;
    cb.min_lat_e5 = min_lat;
    cb.min_lon_e5 = min_lon;
    cb.node_indices.assign(order.begin() + static_cast<std::ptrdiff_t>(start),
                           order.begin() + static_cast<std::ptrdiff_t>(end));
    out.push_back(std::move(cb));
}

std::vector<CellBucket> build_balanced_cells(
    std::vector<int> node_indices,
    std::vector<int>* nonbase_owned_counts,
    const EdgeCache& edge_cache,
    bool is_base,
    int initial_depth = kInitialCellDepth) {
    std::size_t n = node_indices.size();
    std::vector<CellBucket> result;
    if (n == 0) return result;
    std::vector<std::uint64_t> qkeys(n);
    for (std::size_t i = 0; i < n; ++i) {
        int ni = node_indices[i];
        QTreeCode qc = QTreeCode::encode_e5(edge_cache.nodes->lat_e5[ni], edge_cache.nodes->lon_e5[ni], initial_depth);
        qkeys[i] = (static_cast<std::uint64_t>(qc.high) << 32) | qc.low;
    }
    sort_quad_keys(qkeys, node_indices, nonbase_owned_counts, 0, n);
    std::size_t start = 0;
    while (start < n) {
        std::uint64_t k = qkeys[start];
        std::size_t end = start + 1;
        while (end < n && qkeys[end] == k) ++end;
        QTreeCode c{static_cast<std::uint32_t>(k), static_cast<std::uint32_t>(k >> 32)};
        subdivide_slice(c, qkeys, node_indices, nonbase_owned_counts, start, end, edge_cache, is_base, result);
        start = end;
    }
    std::sort(result.begin(), result.end(), [](const CellBucket& a, const CellBucket& b) {
        if (a.code.high != b.code.high) return a.code.high < b.code.high;
        return a.code.low < b.code.low;
    });
    return result;
}

void sort_cell_nodes(std::vector<int>& node_indices,
                     const std::vector<std::uint8_t>& promoted,
                     const std::vector<std::int64_t>& osm_node_ids) {
    std::sort(node_indices.begin(), node_indices.end(), [&](int a, int b) {
        bool pa = promoted[a] != 0;
        bool pb = promoted[b] != 0;
        if (pa != pb) return pa;
        return osm_node_ids[a] < osm_node_ids[b];
    });
}

// ---------------------------------------------------------------------------
// 5-Level CH Planner (recursive on-demand base edge expansion)
// ---------------------------------------------------------------------------

struct ViaTurnRules {
    std::vector<std::pair<int, int>> forbidden;
    std::vector<std::pair<int, int>> only;
};

struct ChEdge {
    int id = 0;
    int level = 0;
    int start_node_idx = 0;
    int end_node_idx = 0;
    int length_metres = 1;
    double fastest_cost = 1.0;
    std::uint8_t min_road_type = 0;
    std::uint8_t max_road_type = 0;
    std::uint16_t speed_kph = 10;
    int base_edge_idx = -1; // >=0 iff level == 0
    int first_base_ei = -1;
    int last_base_ei = -1;
    std::array<int, kMaxShortcutHops> step_edges{};
    std::uint8_t step_count = 0;
    std::uint8_t step_forward_mask = 0;

    bool step_forward(int k) const {
        return (step_forward_mask & (1u << k)) != 0;
    }
};

template <typename Fn>
void for_each_base_edge(const std::vector<ChEdge>& all_edges, int edge_vec_idx, bool fwd, Fn&& fn) {
    const ChEdge& e = all_edges[edge_vec_idx];
    if (e.level == 0) {
        fn(e.base_edge_idx);
        return;
    }
    int m = static_cast<int>(e.step_count);
    for (int pos = 0; pos < m; ++pos) {
        int k = fwd ? pos : (m - 1 - pos);
        bool step_fwd = fwd ? e.step_forward(k) : !e.step_forward(k);
        for_each_base_edge(all_edges, e.step_edges[k], step_fwd, fn);
    }
}

int first_or_last_base_edge(const std::vector<ChEdge>& all_edges, int edge_vec_idx, bool fwd, bool want_first) {
    int cur = edge_vec_idx;
    bool cur_fwd = fwd;
    while (true) {
        const ChEdge& e = all_edges[cur];
        if (e.level == 0) return e.base_edge_idx;
        int m = static_cast<int>(e.step_count);
        int k = want_first ? (cur_fwd ? 0 : (m - 1)) : (cur_fwd ? (m - 1) : 0);
        cur_fwd = cur_fwd ? e.step_forward(k) : !e.step_forward(k);
        cur = e.step_edges[k];
    }
}

int context_index(int lower, int upper) {
    int l = std::max(0, std::min(15, lower));
    int u = std::max(l, std::min(15, upper));
    return l * (33 - l) / 2 + (u - l);
}

struct NonbaseOwnedEntry {
    int edge_vec_idx = -1;
    int edge_id = 0;
    int edge_level = 0;
    bool traverse_forward = true;
    bool is_outgoing = true;
    int target_family = 0;
    int lower_level = 0;
    int upper_level = 0;
    int context_flag = 0;
    int owned_ordinal = 0;
};

struct NonbaseIncEntry {
    int edge_vec_idx = -1;
    int edge_id = 0;
    int edge_level = 0;
    int owner_family = 0;
    int owner_node_idx = 0;
    int lower_level = 0;
    int upper_level = 0;
    int context_byte = 0;
    bool outgoing = true;
    int list_index = 0;
};

struct NonbaseNodePlan {
    int node_idx = 0;
    int family = 0;
    std::vector<NonbaseOwnedEntry> owned;
    std::vector<NonbaseIncEntry> incoming;
    std::vector<NonbaseIncEntry> outgoing;
    int record_idx = 0;
    int local_ord = 0;

    void assign_ordinals() {
        std::sort(owned.begin(), owned.end(), [](const NonbaseOwnedEntry& a, const NonbaseOwnedEntry& b) {
            if (a.is_outgoing != b.is_outgoing) return a.is_outgoing;
            if (a.upper_level != b.upper_level) return a.upper_level > b.upper_level;
            if (a.lower_level != b.lower_level) return a.lower_level < b.lower_level;
            return a.edge_id < b.edge_id;
        });
        for (std::size_t i = 0; i < owned.size(); ++i) {
            owned[i].owned_ordinal = static_cast<int>(i);
        }
        auto inc_cmp = [](const NonbaseIncEntry& a, const NonbaseIncEntry& b) {
            if (a.upper_level != b.upper_level) return a.upper_level > b.upper_level;
            if (a.lower_level != b.lower_level) return a.lower_level < b.lower_level;
            return a.edge_id < b.edge_id;
        };
        std::sort(outgoing.begin(), outgoing.end(), inc_cmp);
        std::sort(incoming.begin(), incoming.end(), inc_cmp);
        int base_off = static_cast<int>(owned.size());
        for (std::size_t i = 0; i < outgoing.size(); ++i) {
            outgoing[i].list_index = base_off + static_cast<int>(i);
        }
        int in_off = base_off + static_cast<int>(outgoing.size());
        for (std::size_t i = 0; i < incoming.size(); ++i) {
            incoming[i].list_index = in_off + static_cast<int>(i);
        }
    }

    int find_owned_ord(int edge_id, bool fwd) const {
        for (std::size_t i = 0; i < owned.size(); ++i) {
            if (owned[i].edge_id == edge_id && owned[i].traverse_forward == fwd) return static_cast<int>(i);
        }
        return -1;
    }

    int find_owned_ord_for_inc(int edge_id, bool want_outgoing) const {
        for (std::size_t i = 0; i < owned.size(); ++i) {
            if (owned[i].edge_id == edge_id && owned[i].is_outgoing == want_outgoing) return static_cast<int>(i);
        }
        return -1;
    }

    int find_inc_ord(int edge_id) const {
        for (const auto& ie : outgoing) {
            if (ie.edge_id == edge_id) return ie.list_index;
        }
        for (const auto& ie : incoming) {
            if (ie.edge_id == edge_id) return ie.list_index;
        }
        return -1;
    }

    int find_inc_ord_for_dir(int edge_id, bool want_outgoing) const {
        const auto& list = want_outgoing ? outgoing : incoming;
        for (const auto& ie : list) {
            if (ie.edge_id == edge_id) return ie.list_index;
        }
        return -1;
    }
};

struct HierarchyPlan {
    int max_family = 0;
    std::vector<ChEdge> all_edges;
    std::array<std::vector<int>, kMaxChLevels + 1> level_shortcuts;
    std::array<std::vector<NonbaseNodePlan>, kMaxChLevels + 1> node_plans;
    std::array<std::unordered_map<int, int>, kMaxChLevels + 1> node_plan_lookup;
    std::vector<int> node_family;

    bool is_node_in_family(int fam, int node_idx) const {
        if (fam < 1 || fam > max_family) return false;
        return node_plan_lookup[fam].find(node_idx) != node_plan_lookup[fam].end();
    }

    int family_of(int node_idx) const {
        return node_idx >= 0 && node_idx < static_cast<int>(node_family.size()) ? node_family[node_idx] : 0;
    }

    NonbaseNodePlan* get_plan(int fam, int node_idx) {
        if (fam < 1 || fam > max_family) return nullptr;
        auto it = node_plan_lookup[fam].find(node_idx);
        return it != node_plan_lookup[fam].end() ? &node_plans[fam][it->second] : nullptr;
    }

    const NonbaseNodePlan* get_plan(int fam, int node_idx) const {
        if (fam < 1 || fam > max_family) return nullptr;
        auto it = node_plan_lookup[fam].find(node_idx);
        return it != node_plan_lookup[fam].end() ? &node_plans[fam][it->second] : nullptr;
    }

    NonbaseNodePlan& get_or_create_plan(int fam, int node_idx) {
        auto& lk = node_plan_lookup[fam];
        auto it = lk.find(node_idx);
        if (it != lk.end()) return node_plans[fam][it->second];
        int pos = static_cast<int>(node_plans[fam].size());
        NonbaseNodePlan np;
        np.node_idx = node_idx;
        np.family = fam;
        node_plans[fam].push_back(std::move(np));
        lk[node_idx] = pos;
        return node_plans[fam][pos];
    }
};

struct ActiveEdge {
    int ch_vec_idx = -1;
    int id = 0;
    int level = 0;
    int start_node_idx = 0;
    int end_node_idx = 0;
    std::uint8_t dir_flags = 0;
    std::uint8_t max_road_type = 0;
};

HierarchyPlan plan_hierarchy(const EdgeCache& edge_cache,
                             const std::vector<std::uint8_t>& is_restricted_via,
                             const std::unordered_map<int, ViaTurnRules>& via_turn_rules) {
    HierarchyPlan plan;
    int arterial_est = 0;
    for (int ei = 0; ei < edge_cache.seg_count; ++ei) {
        if ((edge_cache.attr_b2[ei] & 0x0Fu) <= 3 && edge_cache.start_node_idx[ei] != edge_cache.end_node_idx[ei]) {
            ++arterial_est;
        }
    }
    if (arterial_est == 0) {
        plan.node_family.assign(edge_cache.nodes->count(), 0);
        return plan;
    }

    std::vector<ActiveEdge> active;
    active.reserve(arterial_est);
    plan.all_edges.reserve(arterial_est * 2);
    std::vector<int> base_edge_vec_idx(edge_cache.seg_count, -1);

    int next_edge_id = 0;
    for (int ei = 0; ei < edge_cache.seg_count; ++ei) {
        int rt = edge_cache.attr_b2[ei] & 0x0Fu;
        if (rt > 3) continue;
        int s = edge_cache.start_node_idx[ei];
        int e = edge_cache.end_node_idx[ei];
        if (s == e) continue;
        std::int16_t spd = edge_cache.max_speed_kph[ei];
        double kph = std::max(10.0, static_cast<double>(spd));
        int raw_len = std::max(1, edge_cache.length_metres[ei]);
        double fastest = std::max(1.0, raw_len / (kph * 1000.0 / 3600.0));

        ChEdge ce;
        ce.id = next_edge_id++;
        ce.level = 0;
        ce.start_node_idx = s;
        ce.end_node_idx = e;
        ce.length_metres = raw_len;
        ce.fastest_cost = fastest;
        ce.min_road_type = static_cast<std::uint8_t>(rt);
        ce.max_road_type = static_cast<std::uint8_t>(rt);
        ce.speed_kph = static_cast<std::uint16_t>(std::max<int>(10, spd));
        ce.base_edge_idx = ei;
        ce.first_base_ei = ei;
        ce.last_base_ei = ei;
        int vec_idx = static_cast<int>(plan.all_edges.size());
        plan.all_edges.push_back(ce);
        base_edge_vec_idx[ei] = vec_idx;

        active.push_back({vec_idx, ce.id, 0, s, e, edge_cache.dir_flags[ei], ce.max_road_type});
    }

    int node_count = edge_cache.nodes->count();
    std::vector<int> dense_to_active(node_count, -1);
    std::vector<int> contracted_level(node_count, 0);
    // Track total outgoing (group1) and incoming (group2) edges per node across
    // all base edges and CH shortcuts so nonbase_node_hdr 7-bit counts stay <= 127.
    std::vector<int> dense_out_deg(node_count, 0);
    std::vector<int> dense_in_deg(node_count, 0);
    for (int ei = 0; ei < edge_cache.seg_count; ++ei) {
        int u = edge_cache.start_node_idx[ei];
        int v = edge_cache.end_node_idx[ei];
        if (u == v) continue;
        std::uint8_t df = edge_cache.dir_flags[ei];
        if ((df & 1u) != 0) {
            ++dense_out_deg[u];
            ++dense_in_deg[v];
        }
        if ((df & 2u) != 0) {
            ++dense_out_deg[v];
            ++dense_in_deg[u];
        }
    }

    auto create_shortcut = [&](int edge_id, int lvl, const int* steps, int step_cnt, std::uint8_t fwd_mask,
                               int start_idx, int end_idx) -> int {
        if (step_cnt < 2 || step_cnt > kMaxShortcutHops) return -1;
        std::int64_t total_len = 0;
        double total_cost = 0.0;
        std::uint8_t min_rt = 7;
        std::uint8_t max_rt = 0;
        std::uint16_t min_spd = 255;
        for (int k = 0; k < step_cnt; ++k) {
            const ChEdge& se = plan.all_edges[steps[k]];
            total_len += se.length_metres;
            total_cost += se.fastest_cost;
            min_rt = std::min(min_rt, se.min_road_type);
            max_rt = std::max(max_rt, se.max_road_type);
            min_spd = std::min(min_spd, se.speed_kph);
        }
        if (total_len > std::numeric_limits<int>::max() / 2) return -1;
        ChEdge sc;
        sc.id = edge_id;
        sc.level = lvl;
        sc.start_node_idx = start_idx;
        sc.end_node_idx = end_idx;
        sc.length_metres = static_cast<int>(std::max<std::int64_t>(1, total_len));
        sc.fastest_cost = std::max(1.0, total_cost);
        sc.min_road_type = min_rt;
        sc.max_road_type = max_rt;
        sc.speed_kph = std::max<std::uint16_t>(10, min_spd);
        sc.base_edge_idx = -1;
        sc.step_count = static_cast<std::uint8_t>(step_cnt);
        sc.step_forward_mask = fwd_mask;
        for (int k = 0; k < step_cnt; ++k) sc.step_edges[k] = steps[k];
        const ChEdge& e_first = plan.all_edges[steps[0]];
        const ChEdge& e_last = plan.all_edges[steps[step_cnt - 1]];
        sc.first_base_ei = ((fwd_mask & 1u) != 0) ? e_first.first_base_ei : e_first.last_base_ei;
        sc.last_base_ei = ((fwd_mask & (1u << (step_cnt - 1))) != 0) ? e_last.last_base_ei : e_last.first_base_ei;
        int vec_idx = static_cast<int>(plan.all_edges.size());
        plan.all_edges.push_back(sc);
        return vec_idx;
    };

    int current_level = 0;
    for (int round = 1; round <= kMaxChLevels; ++round) {
        int next_lvl = current_level + 1;
        std::vector<int> round_shortcuts;
        int max_passes = (active.size() < 200) ? 1 : 25;

        for (int pass = 0; pass < max_passes; ++pass) {
            int m = static_cast<int>(active.size());
            if (m == 0) break;

            std::vector<int> active_to_dense;
            active_to_dense.reserve(std::min(node_count, m * 2));
            std::vector<int> out_counts;
            std::vector<int> in_counts;
            std::vector<std::uint8_t> node_max_rt;
            int total_out = 0;
            int total_in = 0;

            auto ensure_active_node = [&](int ds) -> int {
                int as = dense_to_active[ds];
                if (as < 0) {
                    as = static_cast<int>(active_to_dense.size());
                    dense_to_active[ds] = as;
                    active_to_dense.push_back(ds);
                    out_counts.push_back(0);
                    in_counts.push_back(0);
                    node_max_rt.push_back(0);
                }
                return as;
            };

            for (int ae = 0; ae < m; ++ae) {
                int as = ensure_active_node(active[ae].start_node_idx);
                int aend = ensure_active_node(active[ae].end_node_idx);
                std::uint8_t rt = active[ae].max_road_type;
                if (rt > node_max_rt[as]) node_max_rt[as] = rt;
                if (rt > node_max_rt[aend]) node_max_rt[aend] = rt;
                std::uint8_t df = active[ae].dir_flags;
                if ((df & 1u) != 0) {
                    ++out_counts[as];
                    ++in_counts[aend];
                    ++total_out;
                    ++total_in;
                }
                if ((df & 2u) != 0) {
                    ++out_counts[aend];
                    ++in_counts[as];
                    ++total_out;
                    ++total_in;
                }
            }

            int active_node_count = static_cast<int>(active_to_dense.size());
            std::vector<int> out_head(active_node_count + 1, 0);
            std::vector<int> in_head(active_node_count + 1, 0);
            for (int a = 0; a < active_node_count; ++a) {
                out_head[a + 1] = out_head[a] + out_counts[a];
                in_head[a + 1] = in_head[a] + in_counts[a];
            }
            std::vector<int> out_arcs(total_out);
            std::vector<int> in_arcs(total_in);
            std::vector<int> out_cur = out_head;
            std::vector<int> in_cur = in_head;
            for (int ae = 0; ae < m; ++ae) {
                int as = dense_to_active[active[ae].start_node_idx];
                int aend = dense_to_active[active[ae].end_node_idx];
                std::uint8_t df = active[ae].dir_flags;
                if ((df & 1u) != 0) {
                    int arc = (ae << 1) | 1;
                    out_arcs[out_cur[as]++] = arc;
                    in_arcs[in_cur[aend]++] = arc;
                }
                if ((df & 2u) != 0) {
                    int arc = (ae << 1);
                    out_arcs[out_cur[aend]++] = arc;
                    in_arcs[in_cur[as]++] = arc;
                }
            }

            auto arc_from = [&](int arc) {
                int ae = arc >> 1;
                bool fwd = (arc & 1) != 0;
                return dense_to_active[fwd ? active[ae].start_node_idx : active[ae].end_node_idx];
            };
            auto arc_to = [&](int arc) {
                int ae = arc >> 1;
                bool fwd = (arc & 1) != 0;
                return dense_to_active[fwd ? active[ae].end_node_idx : active[ae].start_node_idx];
            };

            std::vector<int> node_nbr_deg(active_node_count, 0);
            std::vector<int> nbr_stamp(active_node_count, 0);
            std::vector<int> deg2_cands;
            std::vector<int> deg3_cands;

            for (int a = 0; a < active_node_count; ++a) {
                int stamp = a + 1;
                int deg = 0;
                for (int p = in_head[a]; p < in_head[a + 1]; ++p) {
                    int u = arc_from(in_arcs[p]);
                    if (nbr_stamp[u] != stamp) {
                        nbr_stamp[u] = stamp;
                        ++deg;
                    }
                }
                for (int p = out_head[a]; p < out_head[a + 1]; ++p) {
                    int w = arc_to(out_arcs[p]);
                    if (nbr_stamp[w] != stamp) {
                        nbr_stamp[w] = stamp;
                        ++deg;
                    }
                }
                node_nbr_deg[a] = deg;

                int in_deg = in_head[a + 1] - in_head[a];
                int out_deg = out_head[a + 1] - out_head[a];
                if (in_deg == 0 || out_deg == 0) {
                    if (next_lvl >= 2) {
                        bool has_sc = false;
                        for (int p = in_head[a]; p < in_head[a + 1]; ++p) {
                            if (active[in_arcs[p] >> 1].level > 0) { has_sc = true; break; }
                        }
                        if (!has_sc) {
                            for (int p = out_head[a]; p < out_head[a + 1]; ++p) {
                                if (active[out_arcs[p] >> 1].level > 0) { has_sc = true; break; }
                            }
                        }
                        if (has_sc) deg2_cands.push_back(a);
                    }
                    continue;
                }

                int pair_count = 0;
                for (int ip = in_head[a]; ip < in_head[a + 1]; ++ip) {
                    int in_arc = in_arcs[ip];
                    int in_ae = in_arc >> 1;
                    int from_a = arc_from(in_arc);
                    for (int op = out_head[a]; op < out_head[a + 1]; ++op) {
                        int out_arc = out_arcs[op];
                        int out_ae = out_arc >> 1;
                        int to_a = arc_to(out_arc);
                        if (from_a != to_a && active[in_ae].id != active[out_ae].id) {
                            ++pair_count;
                        }
                    }
                }
                if (pair_count == 0) continue;

                if (deg == 2 && in_deg <= (next_lvl >= 3 ? 6 : 4) && out_deg <= (next_lvl >= 3 ? 6 : 4)) {
                    deg2_cands.push_back(a);
                } else if (deg == 3 && next_lvl >= 2 && pair_count <= (next_lvl >= 3 ? 9 : (in_deg + out_deg))) {
                    deg3_cands.push_back(a);
                } else if (deg == 4 && next_lvl >= 3 && pair_count <= 16) {
                    deg3_cands.push_back(a);
                } else if ((deg == 5 || deg == 6) && next_lvl >= 4 && pair_count <= 36) {
                    deg3_cands.push_back(a);
                } else if (deg >= 7 && deg <= 32 && next_lvl >= 5) {
                    deg3_cands.push_back(a);
                }
            }

            std::vector<int> pool;
            pool.reserve(deg2_cands.size() + deg3_cands.size());
            pool.insert(pool.end(), deg2_cands.begin(), deg2_cands.end());
            pool.insert(pool.end(), deg3_cands.begin(), deg3_cands.end());
            if (pool.empty()) {
                for (int a = 0; a < active_node_count; ++a) dense_to_active[active_to_dense[a]] = -1;
                break;
            }

            int target_tier = 0;
            for (int a : pool) target_tier = std::max<int>(target_tier, node_max_rt[a]);

            std::vector<std::uint8_t> locked(active_node_count, 0);
            std::vector<std::uint8_t> contracted(active_node_count, 0);
            std::vector<int> pass_shortcuts;

            auto has_locked_nbr = [&](int v) {
                for (int p = in_head[v]; p < in_head[v + 1]; ++p) {
                    if (locked[arc_from(in_arcs[p])]) return true;
                }
                for (int p = out_head[v]; p < out_head[v + 1]; ++p) {
                    if (locked[arc_to(out_arcs[p])]) return true;
                }
                return false;
            };
            auto lock_nbrs = [&](int v) {
                for (int p = in_head[v]; p < in_head[v + 1]; ++p) locked[arc_from(in_arcs[p])] = 1;
                for (int p = out_head[v]; p < out_head[v + 1]; ++p) locked[arc_to(out_arcs[p])] = 1;
            };

            std::vector<double> w_dist(active_node_count, 0.0);
            std::vector<int> w_stamp(active_node_count, 0);
            int w_cur_stamp = 0;
            struct ArcCand {
                int node;
                int ae;
                bool fwd;
                double cost;
            };
            auto is_turn_allowed = [&](int via_dense, int in_last_ei, int out_first_ei) -> bool {
                auto it = via_turn_rules.find(via_dense);
                if (it == via_turn_rules.end()) return true;
                for (const auto& p : it->second.forbidden) {
                    if (p.first == in_last_ei && p.second == out_first_ei) return false;
                }
                for (const auto& p : it->second.only) {
                    if (p.first == in_last_ei && p.second != out_first_ei) return false;
                }
                return true;
            };

            bool any_contracted = false;
            for (int tier = target_tier; tier >= 0; --tier) {
                std::vector<int> tier_pool;
                for (int a : pool) {
                    if (node_max_rt[a] == tier) tier_pool.push_back(a);
                }
                if (tier_pool.empty()) continue;
                std::sort(tier_pool.begin(), tier_pool.end(), [&](int a, int b) {
                    if (node_nbr_deg[a] != node_nbr_deg[b]) return node_nbr_deg[a] < node_nbr_deg[b];
                    return edge_cache.nodes->node_ids[active_to_dense[a]] < edge_cache.nodes->node_ids[active_to_dense[b]];
                });

                for (int v : tier_pool) {
                    if (locked[v] || has_locked_nbr(v)) continue;

                    int dense_v = active_to_dense[v];
                    bool v_restricted = !is_restricted_via.empty() && is_restricted_via[dense_v];

                    struct PairCand {
                        int from_a;
                        int to_a;
                        int in_ae;
                        bool in_fwd;
                        int out_ae;
                        bool out_fwd;
                        double cost;
                    };
                    std::vector<PairCand> pair_cands;

                    if (v_restricted) {
                        for (int ip = in_head[v]; ip < in_head[v + 1]; ++ip) {
                            int in_arc = in_arcs[ip];
                            int in_ae = in_arc >> 1;
                            bool in_fwd = (in_arc & 1) != 0;
                            int from_a = dense_to_active[in_fwd ? active[in_ae].start_node_idx : active[in_ae].end_node_idx];
                            const ChEdge& e_in = plan.all_edges[active[in_ae].ch_vec_idx];
                            int in_last_ei = in_fwd ? e_in.last_base_ei : e_in.first_base_ei;
                            for (int op = out_head[v]; op < out_head[v + 1]; ++op) {
                                int out_arc = out_arcs[op];
                                int out_ae = out_arc >> 1;
                                bool out_fwd = (out_arc & 1) != 0;
                                int to_a = dense_to_active[out_fwd ? active[out_ae].end_node_idx : active[out_ae].start_node_idx];
                                if (from_a == to_a || active[in_ae].id == active[out_ae].id) continue;
                                const ChEdge& e_out = plan.all_edges[active[out_ae].ch_vec_idx];
                                int out_first_ei = out_fwd ? e_out.first_base_ei : e_out.last_base_ei;
                                if (!is_turn_allowed(dense_v, in_last_ei, out_first_ei)) continue;
                                double c = e_in.fastest_cost + e_out.fastest_cost;
                                bool found = false;
                                for (auto& pc : pair_cands) {
                                    if (pc.from_a == from_a && pc.to_a == to_a) {
                                        if (c < pc.cost) pc = {from_a, to_a, in_ae, in_fwd, out_ae, out_fwd, c};
                                        found = true;
                                        break;
                                    }
                                }
                                if (!found) pair_cands.push_back({from_a, to_a, in_ae, in_fwd, out_ae, out_fwd, c});
                            }
                        }
                    } else {
                        std::vector<ArcCand> best_in;
                        for (int ip = in_head[v]; ip < in_head[v + 1]; ++ip) {
                            int in_arc = in_arcs[ip];
                            int in_ae = in_arc >> 1;
                            bool in_fwd = (in_arc & 1) != 0;
                            int from_a = dense_to_active[in_fwd ? active[in_ae].start_node_idx : active[in_ae].end_node_idx];
                            double c = plan.all_edges[active[in_ae].ch_vec_idx].fastest_cost;
                            bool found = false;
                            for (auto& bc : best_in) {
                                if (bc.node == from_a) {
                                    if (c < bc.cost) bc = {from_a, in_ae, in_fwd, c};
                                    found = true;
                                    break;
                                }
                            }
                            if (!found) best_in.push_back({from_a, in_ae, in_fwd, c});
                        }

                        std::vector<ArcCand> best_out;
                        for (int op = out_head[v]; op < out_head[v + 1]; ++op) {
                            int out_arc = out_arcs[op];
                            int out_ae = out_arc >> 1;
                            bool out_fwd = (out_arc & 1) != 0;
                            int to_a = dense_to_active[out_fwd ? active[out_ae].end_node_idx : active[out_ae].start_node_idx];
                            double c = plan.all_edges[active[out_ae].ch_vec_idx].fastest_cost;
                            bool found = false;
                            for (auto& bc : best_out) {
                                if (bc.node == to_a) {
                                    if (c < bc.cost) bc = {to_a, out_ae, out_fwd, c};
                                    found = true;
                                    break;
                                }
                            }
                            if (!found) best_out.push_back({to_a, out_ae, out_fwd, c});
                        }

                        for (const auto& ic : best_in) {
                            for (const auto& oc : best_out) {
                                if (ic.node == oc.node || active[ic.ae].id == active[oc.ae].id) continue;
                                pair_cands.push_back({ic.node, oc.node, ic.ae, ic.fwd, oc.ae, oc.fwd, ic.cost + oc.cost});
                            }
                        }
                    }

                    std::sort(pair_cands.begin(), pair_cands.end(), [](const PairCand& a, const PairCand& b) {
                        return a.from_a < b.from_a;
                    });

                    std::vector<int> made;
                    bool ok = true;
                    for (std::size_t pi = 0; pi < pair_cands.size(); ) {
                        int from_a = pair_cands[pi].from_a;
                        std::size_t pj = pi;
                        double max_req = 0.0;
                        while (pj < pair_cands.size() && pair_cands[pj].from_a == from_a) {
                            max_req = std::max(max_req, pair_cands[pj].cost);
                            ++pj;
                        }

                        bool from_restricted = !is_restricted_via.empty() && is_restricted_via[active_to_dense[from_a]];
                        if (!from_restricted) {
                            // Bounded witness search from from_a avoiding v (and restricted via nodes).
                            ++w_cur_stamp;
                            w_stamp[from_a] = w_cur_stamp;
                            w_dist[from_a] = 0.0;
                            using QItem = std::pair<double, int>;
                            std::priority_queue<QItem, std::vector<QItem>, std::greater<QItem>> pq;
                            pq.push({0.0, from_a});
                            int settled = 0;
                            while (!pq.empty() && settled < 32) {
                                auto [d, u] = pq.top();
                                pq.pop();
                                if (d > w_dist[u] + 1e-9) continue;
                                if (d > max_req + 1e-6) break;
                                ++settled;
                                if (u != from_a && !is_restricted_via.empty() && is_restricted_via[active_to_dense[u]]) {
                                    continue;
                                }
                                for (int op = out_head[u]; op < out_head[u + 1]; ++op) {
                                    int oa = out_arcs[op];
                                    int w = arc_to(oa);
                                    if (w == v) continue;
                                    double nd = d + plan.all_edges[active[oa >> 1].ch_vec_idx].fastest_cost;
                                    if (nd > max_req + 1e-6) continue;
                                    if (w_stamp[w] != w_cur_stamp || nd < w_dist[w] - 1e-9) {
                                        w_stamp[w] = w_cur_stamp;
                                        w_dist[w] = nd;
                                        pq.push({nd, w});
                                    }
                                }
                            }
                        }

                        for (std::size_t pk = pi; pk < pj; ++pk) {
                            const auto& pc = pair_cands[pk];
                            bool to_restricted = !is_restricted_via.empty() && is_restricted_via[active_to_dense[pc.to_a]];
                            if (!from_restricted && !to_restricted &&
                                w_stamp[pc.to_a] == w_cur_stamp && w_dist[pc.to_a] <= pc.cost + 1e-6) {
                                continue;
                            }
                            int from_d = active_to_dense[pc.from_a];
                            int to_d = active_to_dense[pc.to_a];
                            if (made.size() >= 40 ||
                                dense_out_deg[from_d] >= kMaxNonbaseGroupEdges ||
                                dense_in_deg[to_d] >= kMaxNonbaseGroupEdges) {
                                ok = false;
                                break;
                            }
                            int steps[2] = {active[pc.in_ae].ch_vec_idx, active[pc.out_ae].ch_vec_idx};
                            std::uint8_t fwd_mask = static_cast<std::uint8_t>((pc.in_fwd ? 1u : 0u) | (pc.out_fwd ? 2u : 0u));
                            int sc_idx = create_shortcut(
                                next_edge_id + static_cast<int>(made.size()),
                                next_lvl, steps, 2, fwd_mask, from_d, to_d);
                            if (sc_idx < 0) {
                                ok = false;
                                break;
                            }
                            ++dense_out_deg[from_d];
                            ++dense_in_deg[to_d];
                            made.push_back(sc_idx);
                        }
                        if (!ok) break;
                        pi = pj;
                    }
                    if (!ok) {
                        for (int sc_idx : made) {
                            const ChEdge& sc = plan.all_edges[sc_idx];
                            --dense_out_deg[sc.start_node_idx];
                            --dense_in_deg[sc.end_node_idx];
                        }
                    } else {
                        next_edge_id += static_cast<int>(made.size());
                        pass_shortcuts.insert(pass_shortcuts.end(), made.begin(), made.end());
                        contracted[v] = 1;
                        contracted_level[active_to_dense[v]] = next_lvl;
                        locked[v] = 1;
                        lock_nbrs(v);
                        any_contracted = true;
                    }
                }
            }

            if (!any_contracted) {
                for (int a = 0; a < active_node_count; ++a) dense_to_active[active_to_dense[a]] = -1;
                break;
            }
            round_shortcuts.insert(round_shortcuts.end(), pass_shortcuts.begin(), pass_shortcuts.end());

            std::vector<ActiveEdge> next_active;
            next_active.reserve(m + pass_shortcuts.size());
            for (int ae = 0; ae < m; ++ae) {
                int as = dense_to_active[active[ae].start_node_idx];
                int aend = dense_to_active[active[ae].end_node_idx];
                if (!contracted[as] && !contracted[aend]) {
                    next_active.push_back(active[ae]);
                }
            }
            for (int sc_idx : pass_shortcuts) {
                const ChEdge& sc = plan.all_edges[sc_idx];
                next_active.push_back({sc_idx, sc.id, sc.level, sc.start_node_idx, sc.end_node_idx, 1, sc.max_road_type});
            }
            for (int a = 0; a < active_node_count; ++a) dense_to_active[active_to_dense[a]] = -1;
            active = std::move(next_active);
        }

        if (round_shortcuts.empty()) break;
        current_level = next_lvl;
        plan.level_shortcuts[current_level] = std::move(round_shortcuts);
    }

    plan.max_family = current_level;
    plan.node_family.assign(node_count, 0);
    if (current_level == 0) {
        return plan;
    }

    for (int v = 0; v < node_count; ++v) {
        if (contracted_level[v] > 0) plan.node_family[v] = contracted_level[v];
    }
    for (int f = 1; f <= current_level; ++f) {
        for (int sc_idx : plan.level_shortcuts[f]) {
            const ChEdge& sc = plan.all_edges[sc_idx];
            if (plan.node_family[sc.start_node_idx] == 0) plan.node_family[sc.start_node_idx] = current_level;
            if (plan.node_family[sc.end_node_idx] == 0) plan.node_family[sc.end_node_idx] = current_level;
        }
    }
    for (int ei = 0; ei < edge_cache.seg_count; ++ei) {
        if ((edge_cache.attr_b2[ei] & 0x0Fu) <= 3) {
            int u = edge_cache.start_node_idx[ei];
            int v = edge_cache.end_node_idx[ei];
            if (plan.node_family[u] == 0) plan.node_family[u] = current_level;
            if (plan.node_family[v] == 0) plan.node_family[v] = current_level;
        }
    }
    for (int v = 0; v < node_count; ++v) {
        if (plan.node_family[v] > 0) plan.get_or_create_plan(plan.node_family[v], v);
    }

    auto ensure_owned = [&](NonbaseNodePlan& np, int edge_vec_idx, bool fwd, bool is_out, int target_fam) {
        const ChEdge& e = plan.all_edges[edge_vec_idx];
        for (const auto& oe : np.owned) {
            if (oe.edge_id == e.id && oe.traverse_forward == fwd &&
                oe.is_outgoing == is_out && oe.target_family == target_fam) {
                return;
            }
        }
        int lvl = e.level;
        int upper = std::max(lvl, std::min(np.family, target_fam));
        NonbaseOwnedEntry oe;
        oe.edge_vec_idx = edge_vec_idx;
        oe.edge_id = e.id;
        oe.edge_level = lvl;
        oe.traverse_forward = fwd;
        oe.is_outgoing = is_out;
        oe.target_family = target_fam;
        oe.lower_level = lvl;
        oe.upper_level = upper;
        oe.context_flag = context_index(lvl, upper);
        np.owned.push_back(oe);
    };

    auto ensure_inc = [&](NonbaseNodePlan& np, int edge_vec_idx, int owner_fam, int owner_node_idx, bool out_dir) {
        const ChEdge& e = plan.all_edges[edge_vec_idx];
        auto& list = out_dir ? np.outgoing : np.incoming;
        for (const auto& ie : list) {
            if (ie.edge_id == e.id && ie.owner_family == owner_fam) return;
        }
        int lower = (owner_fam == 0) ? 0 : e.level;
        int upper = (owner_fam == 0) ? 0 : std::max(lower, std::min(np.family, owner_fam));
        NonbaseIncEntry ie;
        ie.edge_vec_idx = edge_vec_idx;
        ie.edge_id = e.id;
        ie.edge_level = e.level;
        ie.owner_family = owner_fam;
        ie.owner_node_idx = owner_node_idx;
        ie.lower_level = lower;
        ie.upper_level = upper;
        ie.context_byte = context_index(lower, upper);
        ie.outgoing = out_dir;
        list.push_back(ie);
    };

    auto wire_edge = [&](int edge_vec_idx, int base_df) {
        const ChEdge& e = plan.all_edges[edge_vec_idx];
        int u = e.start_node_idx;
        int v = e.end_node_idx;
        int fu = plan.node_family[u];
        int fv = plan.node_family[v];
        if (e.level > 0) {
            if (fu <= fv) {
                if (fu > 0) ensure_owned(*plan.get_plan(fu, u), edge_vec_idx, true, true, fv);
                if (fv > 0) ensure_inc(*plan.get_plan(fv, v), edge_vec_idx, fu, u, false);
            } else {
                if (fv > 0) ensure_owned(*plan.get_plan(fv, v), edge_vec_idx, false, false, fu);
                if (fu > 0) ensure_inc(*plan.get_plan(fu, u), edge_vec_idx, fv, v, true);
            }
            return;
        }
        bool has_fwd = (base_df & 1) != 0;
        bool has_rev = (base_df & 2) != 0;
        if (fv == 0) {
            if (fu > 0) {
                if (has_fwd) ensure_owned(*plan.get_plan(fu, u), edge_vec_idx, true, true, 0);
                if (has_rev) ensure_owned(*plan.get_plan(fu, u), edge_vec_idx, true, false, 0);
            }
        } else if (fu == 0) {
            if (has_fwd) ensure_inc(*plan.get_plan(fv, v), edge_vec_idx, 0, u, false);
            if (has_rev) ensure_inc(*plan.get_plan(fv, v), edge_vec_idx, 0, u, true);
        } else if (fu <= fv) {
            if (has_fwd) {
                ensure_owned(*plan.get_plan(fu, u), edge_vec_idx, true, true, fv);
                ensure_inc(*plan.get_plan(fv, v), edge_vec_idx, fu, u, false);
            }
            if (has_rev) {
                ensure_owned(*plan.get_plan(fu, u), edge_vec_idx, true, false, fv);
                ensure_inc(*plan.get_plan(fv, v), edge_vec_idx, fu, u, true);
            }
        } else {
            if (has_fwd) {
                ensure_owned(*plan.get_plan(fv, v), edge_vec_idx, false, false, fu);
                ensure_inc(*plan.get_plan(fu, u), edge_vec_idx, fv, v, true);
            }
            if (has_rev) {
                ensure_owned(*plan.get_plan(fv, v), edge_vec_idx, false, true, fu);
                ensure_inc(*plan.get_plan(fu, u), edge_vec_idx, fv, v, false);
            }
        }
    };

    for (int f = 1; f <= current_level; ++f) {
        for (int sc_idx : plan.level_shortcuts[f]) wire_edge(sc_idx, 1);
    }
    for (int ei = 0; ei < edge_cache.seg_count; ++ei) {
        int u = edge_cache.start_node_idx[ei];
        int v = edge_cache.end_node_idx[ei];
        if (u == v || (plan.node_family[u] == 0 && plan.node_family[v] == 0)) continue;
        int vec_idx = base_edge_vec_idx[ei];
        if (vec_idx < 0) {
            int rt = edge_cache.attr_b2[ei] & 0x0Fu;
            std::int16_t spd = edge_cache.max_speed_kph[ei];
            double kph = std::max(10.0, static_cast<double>(spd));
            int raw_len = std::max(1, edge_cache.length_metres[ei]);
            double fastest = std::max(1.0, raw_len / (kph * 1000.0 / 3600.0));
            ChEdge ce;
            ce.id = -(ei + 1);
            ce.level = 0;
            ce.start_node_idx = u;
            ce.end_node_idx = v;
            ce.length_metres = raw_len;
            ce.fastest_cost = fastest;
            ce.min_road_type = static_cast<std::uint8_t>(rt);
            ce.max_road_type = static_cast<std::uint8_t>(rt);
            ce.speed_kph = static_cast<std::uint16_t>(std::max<int>(10, spd));
            ce.base_edge_idx = ei;
        ce.first_base_ei = ei;
        ce.last_base_ei = ei;
            vec_idx = static_cast<int>(plan.all_edges.size());
            plan.all_edges.push_back(ce);
            base_edge_vec_idx[ei] = vec_idx;
        }
        wire_edge(vec_idx, edge_cache.dir_flags[ei] & 3);
    }

    for (int f = 1; f <= current_level; ++f) {
        for (auto& np : plan.node_plans[f]) np.assign_ordinals();
    }
    return plan;
}

// ---------------------------------------------------------------------------
// Shard encoder (data.binary0..5)
// ---------------------------------------------------------------------------

struct IncidentRefSpec {
    bool outgoing = true;
    int target_ordinal = 0;
    int target_selector = 0;
    bool has_delta = false;
    std::int32_t target_record_delta = 0;
    int context_byte = 0;
};

struct ShardNodeSpec {
    int base_out_cnt = 0;
    int base_owned_in_cnt = 0;
    int base_inc_out_cnt = 0;
    int base_inc_in_cnt = 0;
    int nb_group1_count = 0;
    int nb_group2_count = 0;
    int nb_owned_g1 = 0;
    int nb_owned_g2 = 0;
    std::uint64_t nb_coord_x = 0;
    std::uint64_t nb_coord_y = 0;
    std::uint64_t budget_l0_fwd = 0;
    std::int64_t budget_l0_bwd_delta = 0;
    std::vector<std::pair<std::uint64_t, std::uint64_t>> budget_level_pairs;
    std::vector<std::vector<std::uint8_t>> owned_bodies;
    std::vector<int> owned_flags;
    std::vector<IncidentRefSpec> incident_refs;
};

std::vector<std::uint8_t> encode_shard(
    bool is_nonbase,
    std::uint32_t shortcut_base_offset,
    std::uint64_t weight_start,
    std::uint64_t weight_count,
    int cutoff_flag,
    const std::vector<ShardNodeSpec>& nodes) {
    std::vector<std::vector<std::uint8_t>> enc_nodes;
    enc_nodes.reserve(nodes.size());

    for (const auto& n : nodes) {
        std::vector<std::uint8_t> buf;
        int total_owned = static_cast<int>(n.owned_bodies.size());
        if (!is_nonbase) {
            buf.push_back(static_cast<std::uint8_t>(((n.base_out_cnt & 0xF) << 4) | (n.base_owned_in_cnt & 0xF)));
            buf.push_back(static_cast<std::uint8_t>(((n.base_inc_out_cnt & 0xF) << 4) | (n.base_inc_in_cnt & 0xF)));
            buf.push_back(static_cast<std::uint8_t>(((total_owned & 0xF) << 4) | (static_cast<int>(n.incident_refs.size()) & 0xF)));
        } else {
            if (n.nb_group1_count > kMaxNonbaseGroupEdges || n.nb_group2_count > kMaxNonbaseGroupEdges ||
                n.nb_owned_g1 > n.nb_group1_count || n.nb_owned_g2 > n.nb_group2_count) {
                throw std::runtime_error("Nonbase node edge count exceeds 7-bit header limit (127)");
            }
            buf.push_back(static_cast<std::uint8_t>(n.nb_group1_count & 0x7F));
            buf.push_back(static_cast<std::uint8_t>(n.nb_group2_count & 0x7F));
            buf.push_back(static_cast<std::uint8_t>(n.nb_owned_g1 & 0xFF));
            buf.push_back(static_cast<std::uint8_t>(n.nb_owned_g2 & 0xFF));
        }

        for (int i = 0; i < total_owned; ++i) {
            std::uint8_t blen = static_cast<std::uint8_t>(n.owned_bodies[i].size() & 0xFFu);
            std::uint8_t flg = static_cast<std::uint8_t>((i < static_cast<int>(n.owned_flags.size()) ? n.owned_flags[i] : 0) & 0xFFu);
            if (is_nonbase) {
                buf.push_back(blen);
                buf.push_back(flg);
            } else {
                buf.push_back(flg);
                buf.push_back(blen);
            }
        }

        std::vector<std::uint8_t> budget;
        if (n.budget_l0_fwd != 0 || n.budget_l0_bwd_delta != 0 || !n.budget_level_pairs.empty()) {
            write_bigend128_u_vec(budget, n.budget_l0_fwd);
            write_bigend128_s_vec(budget, n.budget_l0_bwd_delta);
            for (const auto& p : n.budget_level_pairs) {
                write_bigend128_u_vec(budget, p.first);
                write_bigend128_u_vec(budget, p.second);
            }
        }
        if (!is_nonbase) {
            buf.push_back(static_cast<std::uint8_t>(budget.size() & 0x0Fu));
        } else {
            buf.push_back(static_cast<std::uint8_t>(budget.size() & 0x3Fu));
        }
        buf.insert(buf.end(), budget.begin(), budget.end());

        if (is_nonbase) {
            write_bigend128_u_vec(buf, n.nb_coord_x);
            write_bigend128_u_vec(buf, n.nb_coord_y);
        }
        for (const auto& body : n.owned_bodies) {
            buf.insert(buf.end(), body.begin(), body.end());
        }

        if (is_nonbase) {
            int out_ref_cnt = n.nb_group1_count - n.nb_owned_g1;
            int in_ref_cnt = n.nb_group2_count - n.nb_owned_g2;
            std::vector<std::uint8_t> g1;
            std::vector<std::uint8_t> g2;
            for (const auto& ir : n.incident_refs) {
                std::vector<std::uint8_t> enc;
                enc.push_back(static_cast<std::uint8_t>(ir.context_byte & 0xFF));
                int ord = ir.target_ordinal;
                std::uint8_t ctrl = static_cast<std::uint8_t>((ir.has_delta ? 0x80u : 0u) | (ord >= 0x7F ? 0x7Fu : static_cast<unsigned>(ord)));
                enc.push_back(ctrl);
                if (ord >= 0x7F) write_bigend128_u_vec(enc, static_cast<std::uint64_t>(ord));
                enc.push_back(static_cast<std::uint8_t>(ir.target_selector & 0xFF));
                if (ir.has_delta) write_bigend128_s_vec(enc, ir.target_record_delta);
                if (ir.outgoing) g1.insert(g1.end(), enc.begin(), enc.end());
                else g2.insert(g2.end(), enc.begin(), enc.end());
            }
            if (out_ref_cnt > 0 && in_ref_cnt > 0) {
                write_bigend128_u_vec(buf, g1.size());
            }
            buf.insert(buf.end(), g1.begin(), g1.end());
            buf.insert(buf.end(), g2.begin(), g2.end());
        } else {
            for (const auto& ir : n.incident_refs) {
                std::uint8_t lead = static_cast<std::uint8_t>((ir.target_ordinal & 0x0F) | (ir.has_delta ? 0x80 : 0));
                buf.push_back(lead);
                buf.push_back(static_cast<std::uint8_t>(ir.target_selector & 0xFF));
                if (ir.has_delta) write_bigend128_s_vec(buf, ir.target_record_delta);
            }
        }
        enc_nodes.push_back(std::move(buf));
    }

    int count = static_cast<int>(enc_nodes.size());
    std::vector<std::uint32_t> cum_ends(count);
    std::uint32_t run = 0;
    for (int i = 0; i < count; ++i) {
        run += static_cast<std::uint32_t>(enc_nodes[i].size());
        cum_ends[i] = run;
    }
    std::uint32_t total = cum_ends.back();
    int count_a = 0, count_b = 0;
    if (total <= 0xFFu) {
        count_a = count;
    } else if (total <= 0xFFFFu) {
        count_b = count;
    } else {
        for (std::uint32_t c : cum_ends) {
            if (c <= 0xFFu) ++count_a;
            else if (c <= 0xFFFFu) ++count_b;
        }
    }

    std::vector<std::uint8_t> out;
    if (is_nonbase) {
        write_u32_le_vec(out, shortcut_base_offset);
        write_bigend128_u_vec(out, weight_start);
        write_bigend128_u_vec(out, weight_count);
    }
    out.push_back(static_cast<std::uint8_t>(count == 256 ? 0 : count));
    out.push_back(static_cast<std::uint8_t>(count_a));
    out.push_back(static_cast<std::uint8_t>(count_b));
    out.push_back(static_cast<std::uint8_t>(cutoff_flag & 0xFF));

    for (int i = 0; i < count; ++i) {
        std::uint32_t val = cum_ends[i];
        if (i < count_a) {
            out.push_back(static_cast<std::uint8_t>(val & 0xFFu));
        } else if (i < count_a + count_b) {
            write_u16_le_vec(out, static_cast<std::uint16_t>(val));
        } else {
            write_u3_le_vec(out, val);
        }
    }
    for (const auto& nb : enc_nodes) {
        out.insert(out.end(), nb.begin(), nb.end());
    }
    return out;
}

// ---------------------------------------------------------------------------
// External-sorted shortcuts_index.binary emitter
// ---------------------------------------------------------------------------

struct ScIdxTuple {
    std::uint32_t q15 = 0;
    std::uint32_t base_rec_idx = 0;
    std::uint32_t raw_dir_key_stub = 0;
};

class ExternalScIdxWriter {
public:
    static constexpr std::size_t kChunkLimit = 1000000;

    explicit ExternalScIdxWriter(const std::filesystem::path& work_dir)
        : work_dir_(work_dir) {}

    void add(std::uint32_t q15, std::uint32_t base_rec, std::uint32_t stub) {
        buf_.push_back({q15, base_rec, stub});
        if (buf_.size() >= kChunkLimit) {
            flush_run();
        }
    }

    void finalize(BufferedFileSink& out_sink) {
        if (buf_.empty() && run_files_.empty()) {
            std::uint8_t zero4[4] = {0, 0, 0, 0};
            out_sink.write_bytes(zero4, 4);
            return;
        }

        if (run_files_.empty()) {
            sort_buf(buf_);
            emit_from_sorted_stream(
                [this](ScIdxTuple& t) -> bool {
                    if (in_mem_pos_ >= buf_.size()) return false;
                    t = buf_[in_mem_pos_++];
                    return true;
                },
                out_sink);
            return;
        }

        if (!buf_.empty()) {
            flush_run();
        }

        struct RunCursor {
            std::ifstream in;
            ScIdxTuple cur{};
            bool valid = false;
            std::size_t idx = 0;
        };
        std::vector<RunCursor> cursors(run_files_.size());
        auto cmp = [&](std::size_t a, std::size_t b) {
            const auto& ta = cursors[a].cur;
            const auto& tb = cursors[b].cur;
            if (ta.q15 != tb.q15) return ta.q15 > tb.q15;
            if (ta.base_rec_idx != tb.base_rec_idx) return ta.base_rec_idx > tb.base_rec_idx;
            return ta.raw_dir_key_stub > tb.raw_dir_key_stub;
        };
        std::priority_queue<std::size_t, std::vector<std::size_t>, decltype(cmp)> pq(cmp);
        for (std::size_t i = 0; i < run_files_.size(); ++i) {
            cursors[i].idx = i;
            cursors[i].in.open(run_files_[i], std::ios::binary);
            if (cursors[i].in.read(reinterpret_cast<char*>(&cursors[i].cur), sizeof(ScIdxTuple))) {
                cursors[i].valid = true;
                pq.push(i);
            }
        }

        emit_from_sorted_stream(
            [&](ScIdxTuple& t) -> bool {
                if (pq.empty()) return false;
                std::size_t top = pq.top();
                pq.pop();
                t = cursors[top].cur;
                if (cursors[top].in.read(reinterpret_cast<char*>(&cursors[top].cur), sizeof(ScIdxTuple))) {
                    pq.push(top);
                }
                return true;
            },
            out_sink);

        for (auto& c : cursors) {
            if (c.in.is_open()) c.in.close();
        }
        for (const auto& rf : run_files_) {
            std::error_code ec;
            std::filesystem::remove(rf, ec);
        }
    }

private:
    static void sort_buf(std::vector<ScIdxTuple>& v) {
        std::sort(v.begin(), v.end(), [](const ScIdxTuple& a, const ScIdxTuple& b) {
            if (a.q15 != b.q15) return a.q15 < b.q15;
            if (a.base_rec_idx != b.base_rec_idx) return a.base_rec_idx < b.base_rec_idx;
            return a.raw_dir_key_stub < b.raw_dir_key_stub;
        });
    }

    void flush_run() {
        sort_buf(buf_);
        std::filesystem::path p = work_dir_ / ("sc_idx_run_" + std::to_string(run_files_.size()) + ".bin");
        std::ofstream out(p, std::ios::binary | std::ios::trunc);
        out.write(reinterpret_cast<const char*>(buf_.data()),
                  static_cast<std::streamsize>(buf_.size() * sizeof(ScIdxTuple)));
        buf_.clear();
        run_files_.push_back(std::move(p));
    }

    template <typename NextFn>
    void emit_from_sorted_stream(NextFn&& next_tuple, BufferedFileSink& out_sink) {
        std::vector<std::uint32_t> start_codes;
        std::vector<std::uint32_t> cum_ends;
        std::vector<std::vector<std::uint8_t>> section_bodies;
        std::uint32_t cur_end = 0;

        ScIdxTuple cur{};
        bool has_cur = next_tuple(cur);
        while (has_cur) {
            std::uint32_t q15 = cur.q15;
            std::vector<std::uint32_t> graph_records;
            std::vector<std::uint32_t> directed_keys;
            std::unordered_map<std::uint32_t, std::uint16_t> dir_key_to_slot;
            std::vector<std::vector<std::uint16_t>> per_row;

            std::uint32_t rec_slot = 0;
            while (has_cur && cur.q15 == q15) {
                std::uint32_t base_rec = cur.base_rec_idx;
                bool accept_row = (rec_slot <= 0x7FFu && graph_records.size() < 65000);
                std::vector<std::uint16_t> row_arr;
                while (has_cur && cur.q15 == q15 && cur.base_rec_idx == base_rec) {
                    if (accept_row) {
                        std::uint32_t final_key = cur.raw_dir_key_stub | ((rec_slot & 0x7FFu) << 16);
                        auto it = dir_key_to_slot.find(final_key);
                        std::uint16_t slot = 0;
                        if (it == dir_key_to_slot.end()) {
                            if (directed_keys.size() < 65500) {
                                slot = static_cast<std::uint16_t>(directed_keys.size());
                                dir_key_to_slot[final_key] = slot;
                                directed_keys.push_back(final_key);
                                row_arr.push_back(slot);
                            }
                        } else {
                            row_arr.push_back(it->second);
                        }
                    }
                    has_cur = next_tuple(cur);
                }
                if (accept_row) {
                    std::sort(row_arr.begin(), row_arr.end());
                    graph_records.push_back(base_rec);
                    per_row.push_back(std::move(row_arr));
                    ++rec_slot;
                }
            }

            if (!directed_keys.empty() && !graph_records.empty()) {
                std::vector<std::uint8_t> sb;
                write_u16_le_vec(sb, static_cast<std::uint16_t>(graph_records.size()));
                write_u16_le_vec(sb, static_cast<std::uint16_t>(directed_keys.size()));
                for (std::uint32_t k : directed_keys) write_u32_le_vec(sb, k);
                for (std::uint32_t g : graph_records) write_u32_le_vec(sb, g);
                write_bigend128_u_vec(sb, per_row.size());

                std::vector<std::uint8_t> raw_rows;
                std::uint32_t row_end_cursor = 0;
                for (const auto& row : per_row) {
                    for (std::uint16_t idx : row) write_u16_le_vec(raw_rows, idx);
                    row_end_cursor += static_cast<std::uint32_t>(row.size() * 2);
                    write_u3_le_vec(sb, row_end_cursor);
                }
                auto compressed = zlib_compress_buf(raw_rows.data(), raw_rows.size());
                sb.insert(sb.end(), compressed.begin(), compressed.end());

                start_codes.push_back(q15);
                cur_end += static_cast<std::uint32_t>(sb.size());
                cum_ends.push_back(cur_end);
                section_bodies.push_back(std::move(sb));
            }
        }

        std::vector<std::uint8_t> dir_hdr;
        write_u32_le_vec(dir_hdr, static_cast<std::uint32_t>(section_bodies.size()));
        for (std::uint32_t sc : start_codes) write_u32_le_vec(dir_hdr, sc);
        for (std::uint32_t ce : cum_ends) write_u32_le_vec(dir_hdr, ce);
        out_sink.write_vec(dir_hdr);
        for (const auto& sb : section_bodies) {
            out_sink.write_vec(sb);
        }
    }

    std::filesystem::path work_dir_;
    std::vector<ScIdxTuple> buf_;
    std::size_t in_mem_pos_ = 0;
    std::vector<std::filesystem::path> run_files_;
};

// ---------------------------------------------------------------------------
// Base cell shapes_attribute & shapes_points encoders
// ---------------------------------------------------------------------------

struct AdminTailSpec {
    std::string country;
    std::string state;
    std::string county;
    std::string locality;
    std::string zip;

    bool operator==(const AdminTailSpec& o) const {
        return country == o.country && state == o.state && county == o.county &&
               locality == o.locality && zip == o.zip;
    }
};

struct AdminTailHash {
    std::size_t operator()(const AdminTailSpec& s) const {
        std::size_t h = std::hash<std::string>{}(s.country);
        h ^= std::hash<std::string>{}(s.state) + 0x9e3779b9U + (h << 6) + (h >> 2);
        h ^= std::hash<std::string>{}(s.county) + 0x9e3779b9U + (h << 6) + (h >> 2);
        h ^= std::hash<std::string>{}(s.locality) + 0x9e3779b9U + (h << 6) + (h >> 2);
        h ^= std::hash<std::string>{}(s.zip) + 0x9e3779b9U + (h << 6) + (h >> 2);
        return h;
    }
};

struct BitBranchEntry {
    int kind = 0;
    int name_idx = 0;
    int sec7_idx = -1;
};

void encode_trailing_bit_branch(const std::vector<BitBranchEntry>& entries, std::vector<std::uint8_t>& out) {
    BitWriterMsb bits;
    std::size_t idx = 0;
    while (idx < entries.size()) {
        std::size_t rem = entries.size() - idx;
        if (rem > 3) {
            bits.write_bits(3, 2);
            for (std::size_t j = 0; j < 3; ++j) bits.write_bits(entries[idx + j].kind & 3, 2);
            idx += 3;
        } else {
            bits.write_bits(rem - 1, 2);
            for (std::size_t j = 0; j < rem; ++j) bits.write_bits(entries[idx + j].kind & 3, 2);
            break;
        }
    }
    bool any_kind2 = false;
    bool any_extra = false;
    for (const auto& e : entries) {
        if (e.kind == 2) {
            any_kind2 = true;
            if (e.sec7_idx >= 0) any_extra = true;
        }
    }
    if (any_kind2) {
        bits.write_bit(any_extra);
        if (any_extra) {
            for (const auto& e : entries) {
                if (e.kind == 2) bits.write_bit(e.sec7_idx >= 0);
            }
        }
    }
    out.insert(out.end(), bits.bytes().begin(), bits.bytes().end());
    for (const auto& e : entries) {
        write_bigend128_u_vec(out, static_cast<std::uint64_t>(e.name_idx));
    }
    if (any_extra) {
        for (const auto& e : entries) {
            if (e.kind == 2 && e.sec7_idx >= 0) {
                write_u16_le_vec(out, static_cast<std::uint16_t>(e.sec7_idx));
            }
        }
    }
}

void write_simple_str_list(std::vector<std::uint8_t>& out, const std::vector<std::string>& items) {
    write_bigend128_u_vec(out, items.size());
    for (const auto& s : items) {
        out.push_back(static_cast<std::uint8_t>(std::min<std::size_t>(255, s.size())));
    }
    for (const auto& s : items) {
        std::size_t n = std::min<std::size_t>(255, s.size());
        out.insert(out.end(), s.begin(), s.begin() + static_cast<std::ptrdiff_t>(n));
        out.push_back(0);
    }
}

class SegmentStore {
public:
    explicit SegmentStore(std::filesystem::path path, std::size_t reserve_count = 0)
        : path_(std::move(path)), out_(path_, std::ios::binary | std::ios::trunc) {
        if (!out_) {
            throw std::runtime_error("Failed to open lmore_segments.bin for writing");
        }
        if (reserve_count > 0) {
            offsets_.reserve(reserve_count + 1);
        }
    }

    ~SegmentStore() {
        if (fd_ >= 0) {
            ::close(fd_);
            fd_ = -1;
        }
        std::error_code ec;
        std::filesystem::remove(path_, ec);
    }

    SegmentStore(const SegmentStore&) = delete;
    SegmentStore& operator=(const SegmentStore&) = delete;

    int append(const RoadSegment& seg) {
        offsets_.push_back(write_pos_);
        buf_.clear();
        auto put_bytes = [&](const void* p, std::size_t n) {
            const auto* b = static_cast<const std::uint8_t*>(p);
            buf_.insert(buf_.end(), b, b + n);
        };
        auto put_str = [&](const std::string& s) {
            std::uint32_t len = static_cast<std::uint32_t>(s.size());
            put_bytes(&len, sizeof(len));
            if (len > 0) put_bytes(s.data(), len);
        };
        put_bytes(&seg.start_node_id, sizeof(seg.start_node_id));
        put_bytes(&seg.end_node_id, sizeof(seg.end_node_id));
        put_bytes(&seg.attr_b0, sizeof(seg.attr_b0));
        put_bytes(&seg.attr_b1, sizeof(seg.attr_b1));
        put_bytes(&seg.attr_b2, sizeof(seg.attr_b2));
        put_bytes(&seg.road_type, sizeof(seg.road_type));
        put_bytes(&seg.form_of_way, sizeof(seg.form_of_way));
        put_bytes(&seg.flags, sizeof(seg.flags));
        put_str(seg.name);
        put_str(seg.ref);
        put_str(seg.country);
        put_str(seg.state);
        put_str(seg.county);
        put_str(seg.city);
        put_str(seg.postcode);
        std::uint32_t npts = static_cast<std::uint32_t>(seg.points.size());
        put_bytes(&npts, sizeof(npts));
        if (npts > 0) {
            put_bytes(seg.points.data(), npts * sizeof(FixedPoint));
        }
        out_.write(reinterpret_cast<const char*>(buf_.data()), static_cast<std::streamsize>(buf_.size()));
        write_pos_ += buf_.size();
        return static_cast<int>(offsets_.size() - 1);
    }

    void finish_writes() {
        out_.flush();
        out_.close();
        offsets_.push_back(write_pos_);
        fd_ = ::open(path_.c_str(), O_RDONLY);
        if (fd_ < 0) {
            throw std::runtime_error("Failed to open lmore_segments.bin for reading");
        }
        std::vector<std::uint8_t>().swap(buf_);
    }

    RoadSegment get(int ei) const {
        std::uint64_t off = offsets_[static_cast<std::size_t>(ei)];
        std::uint64_t len = offsets_[static_cast<std::size_t>(ei) + 1] - off;
        thread_local std::vector<std::uint8_t> rbuf;
        rbuf.resize(static_cast<std::size_t>(len));
        std::size_t done = 0;
        while (done < len) {
            ssize_t r = ::pread(fd_, rbuf.data() + done, static_cast<std::size_t>(len - done),
                                static_cast<off_t>(off + done));
            if (r <= 0) {
                throw std::runtime_error("Failed to pread from lmore_segments.bin");
            }
            done += static_cast<std::size_t>(r);
        }
        const std::uint8_t* p = rbuf.data();
        const std::uint8_t* end = p + rbuf.size();
        auto get_bytes = [&](void* dst, std::size_t n) {
            if (static_cast<std::size_t>(end - p) < n) {
                throw std::runtime_error("Corrupt lmore_segments.bin record");
            }
            std::memcpy(dst, p, n);
            p += n;
        };
        auto get_str = [&](std::string& s) {
            std::uint32_t slen = 0;
            get_bytes(&slen, sizeof(slen));
            if (static_cast<std::size_t>(end - p) < slen) {
                throw std::runtime_error("Corrupt lmore_segments.bin string");
            }
            s.assign(reinterpret_cast<const char*>(p), slen);
            p += slen;
        };
        RoadSegment seg;
        get_bytes(&seg.start_node_id, sizeof(seg.start_node_id));
        get_bytes(&seg.end_node_id, sizeof(seg.end_node_id));
        get_bytes(&seg.attr_b0, sizeof(seg.attr_b0));
        get_bytes(&seg.attr_b1, sizeof(seg.attr_b1));
        get_bytes(&seg.attr_b2, sizeof(seg.attr_b2));
        get_bytes(&seg.road_type, sizeof(seg.road_type));
        get_bytes(&seg.form_of_way, sizeof(seg.form_of_way));
        get_bytes(&seg.flags, sizeof(seg.flags));
        get_str(seg.name);
        get_str(seg.ref);
        get_str(seg.country);
        get_str(seg.state);
        get_str(seg.county);
        get_str(seg.city);
        get_str(seg.postcode);
        std::uint32_t npts = 0;
        get_bytes(&npts, sizeof(npts));
        seg.points.resize(npts);
        if (npts > 0) {
            get_bytes(seg.points.data(), npts * sizeof(FixedPoint));
        }
        return seg;
    }

    int count() const {
        if (fd_ >= 0) {
            return offsets_.empty() ? 0 : static_cast<int>(offsets_.size() - 1);
        }
        return static_cast<int>(offsets_.size());
    }

private:
    std::filesystem::path path_;
    std::ofstream out_;
    std::vector<std::uint64_t> offsets_;
    std::vector<std::uint8_t> buf_;
    std::uint64_t write_pos_ = 0;
    int fd_ = -1;
};

std::vector<std::uint8_t> build_cell_attribute_record(
    const std::vector<int>& cell_owned_edges,
    const std::vector<int>* extra_edges,
    const std::unordered_map<int, RoadSegment>& segments,
    const std::vector<std::uint8_t>& edge_dir_flags,
    int cell_record_idx,
    std::vector<int>& edge_attr_frame_offsets,
    std::vector<int>& base_edge_attr_prefix,
    std::unordered_map<std::uint64_t, int>& cross_cell_attr_prefix,
    const std::unordered_map<int, SegmentHouseRange>& house_ranges,
    const RegionProfile& profile,
    const CompileConfig& cfg,
    const BuiltCommonData& common_data,
    const std::array<HuffTable, 5>& huff_tables) {
    std::unordered_map<std::string, int> street_name_to_idx;
    std::vector<std::string> street_names;
    auto add_street_name = [&](const std::string& nm) {
        if (!nm.empty() && street_name_to_idx.find(nm) == street_name_to_idx.end()) {
            street_name_to_idx[nm] = static_cast<int>(street_names.size());
            street_names.push_back(nm);
        }
    };
    auto collect_names = [&](const RoadSegment& s, bool has_hr) {
        std::string nm = effective_road_name(s);
        if (!nm.empty()) {
            add_street_name(nm);
        } else if (has_hr && street_name_to_idx.find("") == street_name_to_idx.end()) {
            street_name_to_idx[""] = static_cast<int>(street_names.size());
            street_names.push_back("");
        }
        if (!s.ref.empty()) {
            add_street_name(format_ref_for_display(s.ref));
            for (const auto& sh : classify_route_ref(s.ref)) {
                add_street_name(format_ref_for_display(sh.ref));
            }
        }
    };

    std::string def_state = cfg.default_state;
    std::string def_county = cfg.default_county;
    std::string def_country = !cfg.default_country.empty() ? cfg.default_country : profile.default_country_iso;

    for (int ei : cell_owned_edges) {
        const auto& s = segments.at(ei);
        collect_names(s, house_ranges.find(ei) != house_ranges.end());
        if (!s.state.empty()) def_state = s.state;
        if (!s.county.empty()) def_county = s.county;
        if (!s.country.empty()) def_country = s.country;
    }
    if (extra_edges != nullptr) {
        for (int bei : *extra_edges) {
            const auto& s = segments.at(bei);
            collect_names(s, house_ranges.find(bei) != house_ranges.end());
            if (!s.state.empty()) def_state = s.state;
            if (!s.county.empty()) def_county = s.county;
            if (!s.country.empty()) def_country = s.country;
        }
    }
    if (street_names.empty()) {
        street_name_to_idx[""] = 0;
        street_names.push_back("");
    }

    std::unordered_map<AdminTailSpec, int, AdminTailHash> admin_to_idx;
    std::vector<AdminTailSpec> admin_specs;
    auto reg_admin = [&](const RoadSegment& s) -> int {
        AdminTailSpec sp{
            s.country.empty() ? def_country : s.country,
            s.state.empty() ? def_state : s.state,
            s.county.empty() ? def_county : s.county,
            s.city,
            s.postcode
        };
        auto it = admin_to_idx.find(sp);
        if (it != admin_to_idx.end()) return it->second;
        int idx = static_cast<int>(admin_specs.size());
        admin_to_idx[sp] = idx;
        admin_specs.push_back(std::move(sp));
        return idx;
    };

    std::vector<int> cell_admin_idx(cell_owned_edges.size());
    for (std::size_t k = 0; k < cell_owned_edges.size(); ++k) {
        cell_admin_idx[k] = reg_admin(segments.at(cell_owned_edges[k]));
    }
    std::vector<int> extra_admin_idx;
    if (extra_edges != nullptr) {
        extra_admin_idx.resize(extra_edges->size());
        for (std::size_t k = 0; k < extra_edges->size(); ++k) {
            extra_admin_idx[k] = reg_admin(segments.at((*extra_edges)[k]));
        }
    }
    if (admin_specs.empty()) {
        admin_specs.push_back({def_country, def_state, def_county, "", ""});
    }

    // Seg section
    std::vector<std::uint8_t> seg_entries;
    std::vector<std::uint8_t> seg_strings;
    for (const auto& nm : street_names) {
        if (nm.size() >= 0x7Fu) {
            std::size_t clamped = std::min<std::size_t>(nm.size(), 255);
            seg_entries.push_back(0x7F);
            seg_entries.push_back(static_cast<std::uint8_t>(clamped));
            seg_strings.insert(seg_strings.end(), nm.begin(), nm.begin() + static_cast<std::ptrdiff_t>(clamped));
        } else {
            seg_entries.push_back(static_cast<std::uint8_t>(nm.size()));
            seg_strings.insert(seg_strings.end(), nm.begin(), nm.end());
        }
        seg_strings.push_back(0);
    }
    std::vector<std::uint8_t> seg_sec;
    write_bigend128_u_vec(seg_sec, street_names.size());
    seg_sec.resize(seg_sec.size() + (street_names.size() + 7) / 8, 0);
    seg_sec.insert(seg_sec.end(), seg_entries.begin(), seg_entries.end());
    seg_sec.insert(seg_sec.end(), seg_strings.begin(), seg_strings.end());

    // Admin section
    std::unordered_map<std::string, int> ctry_map, tag_map, zip_map;
    std::vector<std::string> countries, tags, zips;
    auto add_uniq = [](const std::string& v, std::unordered_map<std::string, int>& m, std::vector<std::string>& l) {
        if (m.find(v) == m.end()) {
            m[v] = static_cast<int>(l.size());
            l.push_back(v);
        }
    };
    for (const auto& sp : admin_specs) {
        add_uniq(sp.country, ctry_map, countries);
        if (!sp.locality.empty()) add_uniq(sp.locality, tag_map, tags);
        add_uniq(sp.state, tag_map, tags);
        add_uniq(sp.county, tag_map, tags);
        if (!sp.zip.empty()) add_uniq(sp.zip, zip_map, zips);
    }

    std::vector<std::uint8_t> admin_sec;
    write_simple_str_list(admin_sec, countries);
    write_bigend128_u_vec(admin_sec, tags.size());
    for (const auto& t : tags) {
        admin_sec.push_back(static_cast<std::uint8_t>(std::min<std::size_t>(t.size(), 0x7F)));
    }
    for (const auto& t : tags) {
        std::size_t n = std::min<std::size_t>(t.size(), 0x7F);
        admin_sec.insert(admin_sec.end(), t.begin(), t.begin() + static_cast<std::ptrdiff_t>(n));
        admin_sec.push_back(0);
    }
    write_simple_str_list(admin_sec, zips);

    write_bigend128_u_vec(admin_sec, admin_specs.size());
    for (const auto& sp : admin_specs) {
        int key = ((!sp.locality.empty()) ? 2 : 0) | ((!sp.zip.empty()) ? 1 : 0);
        int schema_idx = common_data.admin_schema_idx[key];
        int sec6_idx = common_data.sec6_idx[key];
        write_bigend128_u_vec(admin_sec, static_cast<std::uint64_t>(ctry_map[sp.country]));
        write_bigend128_u_vec(admin_sec, static_cast<std::uint64_t>(schema_idx));
        if (sec6_idx >= 0) write_bigend128_u_vec(admin_sec, static_cast<std::uint64_t>(sec6_idx));
        write_bigend128_u_vec(admin_sec, static_cast<std::uint64_t>(tag_map[sp.state]));
        write_bigend128_u_vec(admin_sec, static_cast<std::uint64_t>(tag_map[sp.county]));
        if (!sp.locality.empty()) write_bigend128_u_vec(admin_sec, static_cast<std::uint64_t>(tag_map[sp.locality]));
        if (!sp.zip.empty()) write_bigend128_u_vec(admin_sec, static_cast<std::uint64_t>(zip_map[sp.zip]));
    }

    std::vector<std::uint8_t> rec;
    rec.reserve(256 + seg_sec.size() + admin_sec.size() + cell_owned_edges.size() * 16);
    rec.push_back(0); // time_rule_index
    rec.push_back(0); // default_name_val
    rec.push_back(0); // default_phoneme_val
    write_bigend128_u_vec(rec, seg_sec.size());
    rec.insert(rec.end(), seg_sec.begin(), seg_sec.end());
    write_bigend128_u_vec(rec, admin_sec.size());
    rec.insert(rec.end(), admin_sec.begin(), admin_sec.end());

    auto write_frame = [&](const RoadSegment& s, std::uint8_t dir_flags, const SegmentHouseRange* hr, int admin_idx) -> int {
        std::string nm = effective_road_name(s);
        int sec8_idx = sec8_index_for_segment(s, dir_flags);
        std::vector<std::uint8_t> fb;
        fb.push_back(static_cast<std::uint8_t>(sec8_idx & 0xFF));
        if (nm.empty() && hr == nullptr) {
            fb.push_back(0x08);
            fb.push_back(0x80);
            write_bigend128_u_vec(fb, static_cast<std::uint64_t>(admin_idx));
        } else {
            auto nit = street_name_to_idx.find(nm);
            int name_idx = (nit != street_name_to_idx.end()) ? nit->second : 0;
            std::string fmt_ref = format_ref_for_display(s.ref);
            std::vector<BitBranchEntry> branches;
            if (!s.ref.empty()) {
                for (const auto& sh : classify_route_ref(s.ref)) {
                    std::string skey = format_shield_key(profile, sh);
                    auto sit = common_data.sec7_idx_by_shield_key.find(skey);
                    if (sit != common_data.sec7_idx_by_shield_key.end()) {
                        if (branches.empty()) branches.push_back({0, name_idx, -1});
                        std::string sdisp = format_ref_for_display(sh.ref);
                        auto sdit = street_name_to_idx.find(sdisp);
                        int sn_idx = (sdit != street_name_to_idx.end()) ? sdit->second : name_idx;
                        branches.push_back({2, sn_idx, sit->second});
                    }
                }
            }
            std::int64_t kind7_ref = -1;
            if (!fmt_ref.empty() && fmt_ref != nm) {
                auto kit = street_name_to_idx.find(fmt_ref);
                if (kit != street_name_to_idx.end()) kind7_ref = kit->second;
            }
            TableSymbol sym = (hr != nullptr) ? hr->symbol : TableSymbol{};
            if (kind7_ref >= 0) sym = sym.with_kind7_ref();
            auto bits414 = encode_bits414_single(sym, hr ? &hr->range : nullptr, kind7_ref, huff_tables);

            if (branches.empty()) {
                fb.push_back(0x1B);
                fb.push_back(0xC0);
                write_bigend128_u_vec(fb, static_cast<std::uint64_t>(name_idx));
            } else {
                fb.push_back(0x1A);
                fb.push_back(0xC0);
                encode_trailing_bit_branch(branches, fb);
            }
            write_bigend128_u_vec(fb, static_cast<std::uint64_t>(admin_idx));
            fb.insert(fb.end(), bits414.begin(), bits414.end());
        }
        int frame_off = static_cast<int>(rec.size());
        write_bigend128_u_vec(rec, fb.size());
        rec.insert(rec.end(), fb.begin(), fb.end());
        return frame_off;
    };

    edge_attr_frame_offsets.resize(cell_owned_edges.size());
    for (std::size_t k = 0; k < cell_owned_edges.size(); ++k) {
        int ei = cell_owned_edges[k];
        const SegmentHouseRange* hr = nullptr;
        auto hit = house_ranges.find(ei);
        if (hit != house_ranges.end()) hr = &hit->second;
        int off = write_frame(segments.at(ei), edge_dir_flags[ei], hr, cell_admin_idx[k]);
        edge_attr_frame_offsets[k] = off;
        base_edge_attr_prefix[ei] = off;
    }
    if (extra_edges != nullptr) {
        for (std::size_t k = 0; k < extra_edges->size(); ++k) {
            int bei = (*extra_edges)[k];
            const SegmentHouseRange* hr = nullptr;
            auto hit = house_ranges.find(bei);
            if (hit != house_ranges.end()) hr = &hit->second;
            int off = write_frame(segments.at(bei), edge_dir_flags[bei], hr, extra_admin_idx[k]);
            std::uint64_t key = (static_cast<std::uint64_t>(cell_record_idx) << 32) | static_cast<std::uint32_t>(bei);
            cross_cell_attr_prefix[key] = off;
        }
    }

    return zlib_compress_buf(rec.data(), rec.size());
}

struct NonbaseShapeRef {
    int owner_cell_id = 0;
    int local_ord = 0;
    int own_idx = 0;
    int bei = 0;
    bool traverse_forward = true;
};

std::vector<std::uint8_t> build_cell_shapes_points_record(
    const CellBucket& cell,
    const std::vector<int>& cell_owned_edges,
    const std::vector<int>& edge_attr_frame_offsets,
    const std::unordered_map<int, RoadSegment>& segments,
    const EdgeCache& edge_cache,
    const std::vector<NonbaseShapeRef>* nonbase_refs = nullptr,
    const std::vector<int>* base_edge_attr_prefix = nullptr,
    const std::unordered_map<std::uint64_t, int>* cross_cell_attr_prefix = nullptr) {
    std::unordered_map<std::uint64_t, int> pool_idx_map;
    std::vector<std::pair<std::int32_t, std::int32_t>> pool_dxdy;
    pool_dxdy.reserve(cell.node_indices.size() + cell_owned_edges.size());

    auto pk_of = [](std::int32_t lat, std::int32_t lon) -> std::uint64_t {
        return (static_cast<std::uint64_t>(static_cast<std::uint32_t>(lat)) << 32) |
               static_cast<std::uint32_t>(lon);
    };

    for (int node_idx : cell.node_indices) {
        std::int32_t lat = edge_cache.nodes->lat_e5[node_idx];
        std::int32_t lon = edge_cache.nodes->lon_e5[node_idx];
        int idx = static_cast<int>(pool_dxdy.size());
        pool_dxdy.emplace_back(lat - cell.min_lat_e5, lon - cell.min_lon_e5);
        std::uint64_t pk = pk_of(lat, lon);
        if (pool_idx_map.find(pk) == pool_idx_map.end()) pool_idx_map[pk] = idx;
    }

    for (int ei : cell_owned_edges) {
        auto pts = edge_cache.oriented_points(ei, segments.at(ei).points);
        FixedPoint pN = pts.back();
        if (pN.lat_e5 < cell.min_lat_e5 || pN.lon_e5 < cell.min_lon_e5) continue;
        if (pool_dxdy.size() >= 768) continue;
        std::uint64_t pk = pk_of(pN.lat_e5, pN.lon_e5);
        if (pool_idx_map.find(pk) == pool_idx_map.end()) {
            int idx = static_cast<int>(pool_dxdy.size());
            pool_idx_map[pk] = idx;
            pool_dxdy.emplace_back(pN.lat_e5 - cell.min_lat_e5, pN.lon_e5 - cell.min_lon_e5);
        }
    }
    if (pool_dxdy.empty()) {
        pool_dxdy.emplace_back(0, 0);
    }

    int base_pool_count = static_cast<int>(pool_dxdy.size());
    int vec1_count = base_pool_count >= 256 ? 256 : base_pool_count;
    std::vector<int> nb_v2_idx;
    if (nonbase_refs != nullptr && !nonbase_refs->empty()) {
        nb_v2_idx.resize(nonbase_refs->size(), -1);
        for (std::size_t ni = 0; ni < nonbase_refs->size(); ++ni) {
            const auto& nr = (*nonbase_refs)[ni];
            auto pts = edge_cache.oriented_points(nr.bei, segments.at(nr.bei).points);
            if (!nr.traverse_forward) std::reverse(pts.begin(), pts.end());
            FixedPoint p0 = pts.front();
            if (p0.lat_e5 < cell.min_lat_e5 || p0.lon_e5 < cell.min_lon_e5) continue;
            int v2 = static_cast<int>(pool_dxdy.size()) - vec1_count;
            if (v2 >= 512) continue;
            nb_v2_idx[ni] = v2;
            pool_dxdy.emplace_back(p0.lat_e5 - cell.min_lat_e5, p0.lon_e5 - cell.min_lon_e5);
        }
    }

    std::vector<std::uint8_t> pairs_out;
    for (const auto& d : pool_dxdy) {
        write_bigend128_u_vec(pairs_out, static_cast<std::uint64_t>(std::max(0, d.first)));
        write_bigend128_u_vec(pairs_out, static_cast<std::uint64_t>(std::max(0, d.second)));
    }

    std::vector<std::uint8_t> out;
    int pool_count = static_cast<int>(pool_dxdy.size());
    int flag_byte = (pool_count >= 256 && base_pool_count >= 256) ? 0 : vec1_count;
    write_bigend128_u_vec(out, static_cast<std::uint64_t>(pool_count));
    out.push_back(static_cast<std::uint8_t>(flag_byte));
    write_bigend128_u_vec(out, pairs_out.size());
    out.insert(out.end(), pairs_out.begin(), pairs_out.end());
    write_bigend128_u_vec(out, 0); // prefix_chunk_count

    std::size_t k = 0;
    for (std::size_t local_ord = 0; local_ord < cell.node_indices.size(); ++local_ord) {
        int node_idx = cell.node_indices[local_ord];
        int h_start = edge_cache.node_owned_head[node_idx];
        int h_end = edge_cache.node_owned_head[node_idx + 1];
        for (int p = h_start; p < h_end; ++p) {
            int own_idx = p - h_start;
            int ei = edge_cache.node_owned_edges[p];
            auto pts = edge_cache.oriented_points(ei, segments.at(ei).points);
            FixedPoint p0 = pts.front();
            FixedPoint pN = pts.back();
            auto it_n = pool_idx_map.find(pk_of(pN.lat_e5, pN.lon_e5));
            int idx_n = (it_n != pool_idx_map.end()) ? it_n->second : -1;

            if (idx_n >= 0 && idx_n < 768) {
                std::uint8_t low2 = (idx_n < 256) ? 2u : ((idx_n < 512) ? 1u : 3u);
                out.push_back(static_cast<std::uint8_t>(0x0Cu | low2));
                out.push_back(static_cast<std::uint8_t>(own_idx & 0x7F));
                out.push_back(static_cast<std::uint8_t>(local_ord & 0xFF));
                write_bigend128_u_vec(out, static_cast<std::uint64_t>(edge_attr_frame_offsets[k]));
                int inter_count = std::max(0, static_cast<int>(pts.size()) - 2);
                write_bigend128_u_vec(out, static_cast<std::uint64_t>(inter_count));
                FixedPoint prev = p0;
                for (std::size_t i = 1; i + 1 < pts.size(); ++i) {
                    write_bigend128_s_vec(out, pts[i].lat_e5 - prev.lat_e5);
                    write_bigend128_s_vec(out, pts[i].lon_e5 - prev.lon_e5);
                    prev = pts[i];
                }
                out.push_back(static_cast<std::uint8_t>(idx_n & 0xFF));
            } else {
                // Out-of-cell SW endpoint or pool >= 768: use low2=0 with signed deltas for all pts[1..N].
                out.push_back(0x0Cu);
                out.push_back(static_cast<std::uint8_t>(own_idx & 0x7F));
                out.push_back(static_cast<std::uint8_t>(local_ord & 0xFF));
                write_bigend128_u_vec(out, static_cast<std::uint64_t>(edge_attr_frame_offsets[k]));
                write_bigend128_s_vec(out, 0);
                write_bigend128_u_vec(out, 0);
                int delta_count = std::max(0, static_cast<int>(pts.size()) - 2);
                write_bigend128_u_vec(out, static_cast<std::uint64_t>(delta_count));
                FixedPoint prev = p0;
                for (std::size_t i = 1; i < pts.size(); ++i) {
                    write_bigend128_s_vec(out, pts[i].lat_e5 - prev.lat_e5);
                    write_bigend128_s_vec(out, pts[i].lon_e5 - prev.lon_e5);
                    prev = pts[i];
                }
            }
            ++k;
        }
    }
    if (nonbase_refs != nullptr && base_edge_attr_prefix != nullptr && cross_cell_attr_prefix != nullptr) {
        for (std::size_t ni = 0; ni < nonbase_refs->size(); ++ni) {
            int v2 = nb_v2_idx[ni];
            if (v2 < 0) continue;
            const auto& nr = (*nonbase_refs)[ni];
            auto pts = edge_cache.oriented_points(nr.bei, segments.at(nr.bei).points);
            if (!nr.traverse_forward) std::reverse(pts.begin(), pts.end());
            if (pts.size() < 2) continue;

            int attr_prefix = 0;
            {
                auto it = cross_cell_attr_prefix->find((static_cast<std::uint64_t>(cell.record_idx) << 32) | static_cast<std::uint32_t>(nr.bei));
                attr_prefix = (it != cross_cell_attr_prefix->end()) ? it->second : (*base_edge_attr_prefix)[nr.bei];
            }

            out.push_back(static_cast<std::uint8_t>(0x0Cu | (v2 >= 256 ? 0x40u : 0x00u)));
            if (nr.own_idx >= 0x7F) {
                out.push_back(0xFFu);
                out.push_back(static_cast<std::uint8_t>(nr.own_idx & 0xFF));
            } else {
                out.push_back(static_cast<std::uint8_t>(0x80u | (nr.own_idx & 0x7F)));
            }
            out.push_back(static_cast<std::uint8_t>(nr.local_ord & 0xFF));
            write_bigend128_u_vec(out, static_cast<std::uint64_t>(attr_prefix));
            write_bigend128_s_vec(out, static_cast<std::int64_t>(nr.owner_cell_id) - static_cast<std::int64_t>(cell.record_idx));
            write_bigend128_s_vec(out, 0);
            write_bigend128_u_vec(out, 0);
            out.push_back(static_cast<std::uint8_t>(v2 & 0xFF));
            write_bigend128_u_vec(out, static_cast<std::uint64_t>(pts.size() - 2));
            FixedPoint prev = pts.front();
            for (std::size_t i = 1; i < pts.size(); ++i) {
                write_bigend128_s_vec(out, pts[i].lat_e5 - prev.lat_e5);
                write_bigend128_s_vec(out, pts[i].lon_e5 - prev.lon_e5);
                prev = pts[i];
            }
        }
    }
    return out;
}

void write_second_index_row(
    BufferedFileSink& out,
    std::uint32_t key_lo,
    std::uint32_t key_hi,
    std::uint64_t data_off,
    std::uint64_t data_len,
    std::uint64_t shapes_off,
    std::uint64_t shapes_len,
    std::uint64_t attr_off,
    std::uint64_t attr_len) {
    std::vector<std::uint8_t> row;
    row.reserve(32);
    write_u32_le_vec(row, key_lo);
    write_u32_le_vec(row, key_hi);
    write_u32_le_vec(row, static_cast<std::uint32_t>(data_off));
    write_u32_le_vec(row, static_cast<std::uint32_t>(data_len));
    write_u32_le_vec(row, static_cast<std::uint32_t>(shapes_off));
    write_u32_le_vec(row, static_cast<std::uint32_t>(shapes_len));
    write_u32_le_vec(row, static_cast<std::uint32_t>(attr_off));
    write_u32_le_vec(row, static_cast<std::uint32_t>(attr_len));
    out.write_vec(row);
}

std::int64_t point_to_segment_dist_sq(std::int32_t p_lat, std::int32_t p_lon, FixedPoint a, FixedPoint b) {
    double dx = static_cast<double>(b.lon_e5 - a.lon_e5);
    double dy = static_cast<double>(b.lat_e5 - a.lat_e5);
    double len_sq = dx * dx + dy * dy;
    double t = 0.0;
    if (len_sq > 0.0) {
        t = ((p_lon - a.lon_e5) * dx + (p_lat - a.lat_e5) * dy) / len_sq;
        t = std::clamp(t, 0.0, 1.0);
    }
    double dlon = p_lon - (a.lon_e5 + t * dx);
    double dlat = p_lat - (a.lat_e5 + t * dy);
    return std::llround(dlon * dlon + dlat * dlat);
}

std::uint64_t compute_level0_budget(std::int64_t max_edge_m) {
    // Allow at least 15 km at level 0 so highway / rural base nodes can always reach a fam>=1 node.
    return static_cast<std::uint64_t>(std::max<std::int64_t>(150, (max_edge_m + 99) / 100));
}

void merge_degree2_segments(
    const std::filesystem::path& work_path,
    std::unique_ptr<SegmentStore>& seg_store,
    EdgeCache& edge_cache,
    const NodeTable& node_table,
    const std::vector<std::uint8_t>& is_restricted_via,
    std::unordered_map<int, ViaTurnRules>& via_turn_rules,
    std::unordered_map<std::int64_t, std::vector<int>>& way_to_edges,
    std::unordered_map<int, std::vector<int>>& left_nums_by_seg,
    std::unordered_map<int, std::vector<int>>& right_nums_by_seg,
    std::vector<int>& pre_to_post_ei) {
    const int n_segs = edge_cache.seg_count;
    const int n_nodes = node_table.count();
    pre_to_post_ei.resize(static_cast<std::size_t>(std::max(0, n_segs)));
    for (int i = 0; i < n_segs; ++i) pre_to_post_ei[i] = i;
    if (n_segs < 2 || n_nodes == 0) return;

    std::vector<std::uint8_t> edge_locked(n_segs, 0);
    for (const auto& [wid, eis] : way_to_edges) {
        (void)wid;
        for (int ei : eis) {
            if (ei >= 0 && ei < n_segs) edge_locked[ei] = 1;
        }
    }
    for (const auto& [vi, rules] : via_turn_rules) {
        for (const auto& [fe, te] : rules.only) {
            if (fe >= 0 && fe < n_segs) edge_locked[fe] = 1;
            if (te >= 0 && te < n_segs) edge_locked[te] = 1;
        }
        for (const auto& [fe, te] : rules.forbidden) {
            if (fe >= 0 && fe < n_segs) edge_locked[fe] = 1;
            if (te >= 0 && te < n_segs) edge_locked[te] = 1;
        }
    }
    for (const auto& [ei, nums] : left_nums_by_seg) {
        if (!nums.empty() && ei >= 0 && ei < n_segs) edge_locked[ei] = 1;
    }
    for (const auto& [ei, nums] : right_nums_by_seg) {
        if (!nums.empty() && ei >= 0 && ei < n_segs) edge_locked[ei] = 1;
    }
    for (const auto& [ei, ov] : edge_cache.endpoint_overrides) {
        (void)ov;
        if (ei >= 0 && ei < n_segs) edge_locked[ei] = 1;
    }

    std::vector<int> deg(n_nodes, 0);
    std::vector<int> e0(n_nodes, -1);
    std::vector<int> e1(n_nodes, -1);
    for (int ei = 0; ei < n_segs; ++ei) {
        int u = edge_cache.start_node_idx[ei];
        int v = edge_cache.end_node_idx[ei];
        if (u == v) {
            deg[u] = 999;
            continue;
        }
        if (deg[u] == 0) e0[u] = ei;
        else if (deg[u] == 1) e1[u] = ei;
        ++deg[u];
        if (deg[v] == 0) e0[v] = ei;
        else if (deg[v] == 1) e1[v] = ei;
        ++deg[v];
    }

    bool any_cand = false;
    for (int v = 0; v < n_nodes; ++v) {
        if (deg[v] == 2 && !is_restricted_via[v] &&
            e0[v] >= 0 && e1[v] >= 0 && !edge_locked[e0[v]] && !edge_locked[e1[v]]) {
            any_cand = true;
            break;
        }
    }
    if (!any_cand) return;

    auto orient_seg = [](RoadSegment& seg, std::uint8_t& df, std::int64_t expected_start_osm_id) {
        if (seg.start_node_id == expected_start_osm_id) return;
        std::reverse(seg.points.begin(), seg.points.end());
        std::swap(seg.start_node_id, seg.end_node_id);
        df = static_cast<std::uint8_t>(((df & 1u) << 1) | ((df & 2u) >> 1));
    };

    auto can_merge = [](const RoadSegment& a, std::uint8_t df_a, int len_a,
                        const RoadSegment& b, std::uint8_t df_b, int len_b) -> bool {
        if (df_a != df_b) return false;
        if (len_a + len_b > 15000) return false;
        if (a.attr_b0 != b.attr_b0 || a.attr_b1 != b.attr_b1 || a.attr_b2 != b.attr_b2) return false;
        if (a.road_type != b.road_type || a.form_of_way != b.form_of_way ||
            a.speed_class != b.speed_class || a.speed_limit_kph != b.speed_limit_kph) return false;
        if (a.ref != b.ref || effective_road_name(a) != effective_road_name(b)) return false;
        if (a.country != b.country || a.state != b.state || a.county != b.county || a.city != b.city) return false;
        return true;
    };

    std::vector<std::uint8_t> consumed(n_segs, 0);
    auto merged_store = std::make_unique<SegmentStore>(
        work_path / "lmore_segments_merged.bin", static_cast<std::size_t>(n_segs));
    EdgeCache new_ec;
    new_ec.reserve_for_streaming(static_cast<std::size_t>(n_segs), edge_cache.nodes);
    std::vector<int> old_to_new(n_segs, -1);
    std::vector<std::uint8_t> old_flipped(n_segs, 0);

    auto emit_chain_from = [&](int start_node, int first_ei) {
        consumed[first_ei] = 1;
        int cur_ei = first_ei;
        int u = start_node;
        int v = (edge_cache.start_node_idx[first_ei] == u)
            ? edge_cache.end_node_idx[first_ei]
            : edge_cache.start_node_idx[first_ei];
        std::vector<std::pair<int, bool>> chain_eis;
        chain_eis.emplace_back(first_ei, edge_cache.start_node_idx[first_ei] != u);

        RoadSegment cur = seg_store->get(first_ei);
        std::uint8_t cur_df = edge_cache.dir_flags[first_ei];
        int cur_len = edge_cache.length_metres[first_ei];
        std::uint8_t cur_b1 = edge_cache.attr_b1[first_ei];
        std::uint8_t cur_b2 = edge_cache.attr_b2[first_ei];
        std::int16_t cur_spd = edge_cache.max_speed_kph[first_ei];

        if (!edge_locked[first_ei] && u != v) {
            orient_seg(cur, cur_df, node_table.node_ids[u]);
            while (deg[v] == 2 && !is_restricted_via[v] && v != u) {
                int ej = (e0[v] == cur_ei) ? e1[v] : e0[v];
                if (ej < 0 || consumed[ej] || edge_locked[ej]) break;
                int w = (edge_cache.start_node_idx[ej] == v)
                    ? edge_cache.end_node_idx[ej]
                    : edge_cache.start_node_idx[ej];
                if (w == u || w == v) break;
                RoadSegment nxt = seg_store->get(ej);
                std::uint8_t nxt_df = edge_cache.dir_flags[ej];
                orient_seg(nxt, nxt_df, node_table.node_ids[v]);
                int nxt_len = edge_cache.length_metres[ej];
                if (!can_merge(cur, cur_df, cur_len, nxt, nxt_df, nxt_len)) break;

                if (nxt.points.size() > 1) {
                    cur.points.insert(cur.points.end(), nxt.points.begin() + 1, nxt.points.end());
                }
                cur.end_node_id = nxt.end_node_id;
                cur.flags = (cur_df == 3) ? 0u : 1u;
                cur_len += nxt_len;
                consumed[ej] = 1;
                chain_eis.emplace_back(ej, edge_cache.start_node_idx[ej] != v);
                cur_ei = ej;
                v = w;
            }
        }

        int out_s = (cur.start_node_id == node_table.node_ids[u]) ? u : v;
        int out_e = (out_s == u) ? v : u;
        bool out_flipped = (out_s != u);
        int new_ei = merged_store->append(cur);
        for (const auto& [old_ei, f] : chain_eis) {
            old_to_new[old_ei] = new_ei;
            old_flipped[old_ei] = static_cast<std::uint8_t>((f != out_flipped) ? 1 : 0);
        }
        new_ec.push_edge(out_s, out_e, cur_len, cur_b1, cur_b2, cur_df, cur_spd);
        auto ov_it = edge_cache.endpoint_overrides.find(first_ei);
        if (cur_ei == first_ei && ov_it != edge_cache.endpoint_overrides.end()) {
            new_ec.endpoint_overrides[new_ei] = ov_it->second;
        }
    };

    for (int ei = 0; ei < n_segs; ++ei) {
        if (consumed[ei]) continue;
        int s = edge_cache.start_node_idx[ei];
        int e = edge_cache.end_node_idx[ei];
        if (edge_locked[ei] || deg[s] != 2 || is_restricted_via[s]) {
            emit_chain_from(s, ei);
        } else if (deg[e] != 2 || is_restricted_via[e]) {
            emit_chain_from(e, ei);
        }
    }
    for (int ei = 0; ei < n_segs; ++ei) {
        if (!consumed[ei]) {
            emit_chain_from(edge_cache.start_node_idx[ei], ei);
        }
    }

    if (new_ec.seg_count == n_segs) return;

    merged_store->finish_writes();
    seg_store = std::move(merged_store);
    edge_cache = std::move(new_ec);

    for (auto& [wid, eis] : way_to_edges) {
        for (int& ei : eis) {
            if (ei >= 0 && ei < n_segs && old_to_new[ei] >= 0) ei = old_to_new[ei];
        }
    }
    for (auto& [vi, rules] : via_turn_rules) {
        for (auto& [fe, te] : rules.only) {
            if (fe >= 0 && fe < n_segs && old_to_new[fe] >= 0) fe = old_to_new[fe];
            if (te >= 0 && te < n_segs && old_to_new[te] >= 0) te = old_to_new[te];
        }
        for (auto& [fe, te] : rules.forbidden) {
            if (fe >= 0 && fe < n_segs && old_to_new[fe] >= 0) fe = old_to_new[fe];
            if (te >= 0 && te < n_segs && old_to_new[te] >= 0) te = old_to_new[te];
        }
    }
    std::unordered_map<int, std::vector<int>> new_left, new_right;
    new_left.reserve(left_nums_by_seg.size());
    new_right.reserve(right_nums_by_seg.size());
    auto append_nums = [&](const std::unordered_map<int, std::vector<int>>& src, bool is_left) {
        for (const auto& [ei, vec] : src) {
            bool valid = (ei >= 0 && ei < n_segs && old_to_new[ei] >= 0);
            int nei = valid ? old_to_new[ei] : ei;
            bool flip = valid && (old_flipped[ei] != 0);
            auto& dst = (is_left != flip) ? new_left[nei] : new_right[nei];
            dst.insert(dst.end(), vec.begin(), vec.end());
        }
    };
    append_nums(left_nums_by_seg, true);
    append_nums(right_nums_by_seg, false);
    left_nums_by_seg = std::move(new_left);
    right_nums_by_seg = std::move(new_right);
    pre_to_post_ei = std::move(old_to_new);
}

} // namespace

// ---------------------------------------------------------------------------
// LmoreCompiler::build_to_directory
// ---------------------------------------------------------------------------

LmoreCompiler::Result LmoreCompiler::build_to_directory(
    const OsmReader::Result& osm_data,
    const std::string& lmore_dir,
    const RegionProfile& profile,
    const CompileConfig& cfg) {
    std::filesystem::path lmore_path(lmore_dir);
    std::filesystem::path work_path(cfg.work_dir);
    std::filesystem::create_directories(lmore_path);
    std::filesystem::create_directories(work_path);

    auto huff_tables = build_compiler_tables();
    std::vector<std::uint8_t> tables_bytes;
    for (const auto& t : huff_tables) {
        t.serialize(tables_bytes);
    }
    {
        BufferedFileSink ts(lmore_path / "tables.binary");
        ts.write_vec(tables_bytes);
    }

    // Pre-index turn restriction way/via IDs
    std::unordered_set<std::int64_t> restricted_way_ids;
    std::unordered_set<std::int64_t> restricted_via_osm_ids;
    for (const auto& r : osm_data.turn_restrictions) {
        if (r.via_node_id >= 0) {
            restricted_way_ids.insert(r.from_way_id);
            restricted_way_ids.insert(r.to_way_id);
            restricted_via_osm_ids.insert(r.via_node_id);
        }
    }

    // Stream road segments and address points tile-by-tile
    int num_buckets = std::max(1, osm_data.summary.num_buckets);
    std::size_t est_segs = osm_data.summary.road_segments > 0
        ? static_cast<std::size_t>(osm_data.summary.road_segments) : 0;
    std::unique_ptr<SegmentStore> seg_store =
        std::make_unique<SegmentStore>(work_path / "lmore_segments.bin", est_segs);
    NodeTable node_table(std::min<std::size_t>(est_segs + 16, 1u << 20));
    EdgeCache edge_cache;
    edge_cache.reserve_for_streaming(est_segs, &node_table);

    std::vector<std::string> speeds;
    std::unordered_set<std::string> seen_speeds;
    std::vector<RouteShield> shields;
    std::unordered_map<std::int64_t, std::vector<int>> way_to_edges;

    std::unordered_map<int, std::vector<int>> left_nums_by_seg;
    std::unordered_map<int, std::vector<int>> right_nums_by_seg;

    for (int b = 0; b < num_buckets; ++b) {
        std::vector<RoadSegment> bucket_roads;
        std::string rpath = osm_data.road_bucket_path(b);
        if (!rpath.empty() && std::filesystem::exists(rpath)) {
            TileSpillReader::read_roads(rpath, bucket_roads);
        }
        if (bucket_roads.empty()) continue;

        int base_ei = seg_store->count();

        std::vector<AddressPoint> bucket_addrs;
        std::string apath = osm_data.addr_bucket_path(b);
        if (!apath.empty() && std::filesystem::exists(apath)) {
            TileSpillReader::read_addresses(apath, bucket_addrs);
        }

        if (!bucket_addrs.empty()) {
            auto norm_street_key = [](const std::string& raw) {
                std::string k = RoutingSemantics::canonical_street_key(raw);
                return k.empty() ? to_upper_ascii(trim_copy(raw)) : k;
            };
            std::unordered_map<std::string, std::vector<int>> street_to_local;
            for (std::size_t li = 0; li < bucket_roads.size(); ++li) {
                if (!bucket_roads[li].name.empty()) {
                    std::string nm = norm_street_key(bucket_roads[li].name);
                    if (!nm.empty()) street_to_local[nm].push_back(static_cast<int>(li));
                }
            }
            std::unordered_map<int, std::unordered_map<std::string, int>> zip_votes_by_local;
            for (const auto& ap : bucket_addrs) {
                int hnum = parse_house_number(ap.house_number);
                if (hnum <= 0 || ap.street.empty()) continue;
                std::string st = norm_street_key(ap.street);
                auto sit = street_to_local.find(st);
                if (sit == street_to_local.end()) continue;

                std::string ap_city = to_upper_ascii(trim_copy(ap.city));
                bool filter_city = false;
                if (!ap_city.empty()) {
                    for (int li : sit->second) {
                        if (to_upper_ascii(trim_copy(bucket_roads[li].city)) == ap_city) {
                            filter_city = true;
                            break;
                        }
                    }
                }

                int best_li = -1;
                std::int64_t best_dist_sq = std::numeric_limits<std::int64_t>::max();
                std::int64_t best_cross = 0;
                for (int li : sit->second) {
                    if (filter_city && to_upper_ascii(trim_copy(bucket_roads[li].city)) != ap_city) continue;
                    const auto& pts = bucket_roads[li].points;
                    for (std::size_t pi = 0; pi + 1 < pts.size(); ++pi) {
                        std::int64_t dsq = point_to_segment_dist_sq(ap.lat_e5, ap.lon_e5, pts[pi], pts[pi + 1]);
                        if (dsq < best_dist_sq) {
                            best_dist_sq = dsq;
                            best_li = li;
                            best_cross = static_cast<std::int64_t>(pts[pi + 1].lon_e5 - pts[pi].lon_e5) *
                                             (ap.lat_e5 - pts[pi].lat_e5) -
                                         static_cast<std::int64_t>(pts[pi + 1].lat_e5 - pts[pi].lat_e5) *
                                             (ap.lon_e5 - pts[pi].lon_e5);
                        }
                    }
                }
                if (best_li >= 0 && best_dist_sq <= kMaxAddrMatchDistE5Sq) {
                    bool left_side = best_cross > 0 || (best_cross == 0 && (hnum & 1) == 1);
                    int global_ei = base_ei + best_li;
                    if (left_side) left_nums_by_seg[global_ei].push_back(hnum);
                    else right_nums_by_seg[global_ei].push_back(hnum);

                    auto& seg = bucket_roads[best_li];
                    if (seg.postcode.empty() && !ap.postcode.empty()) {
                        zip_votes_by_local[best_li][trim_copy(ap.postcode)]++;
                    }
                    if (seg.city.empty() && !ap.city.empty()) {
                        seg.city = trim_copy(ap.city);
                    }
                    if (seg.state.empty() && !ap.state.empty()) {
                        seg.state = trim_copy(ap.state);
                    }
                    if (seg.country.empty() && !ap.country.empty()) {
                        seg.country = trim_copy(ap.country);
                    }
                }
            }
            for (auto& [li, votes] : zip_votes_by_local) {
                std::string best_zip;
                int best_cnt = 0;
                for (const auto& [z, cnt] : votes) {
                    if (cnt > best_cnt) {
                        best_cnt = cnt;
                        best_zip = z;
                    }
                }
                if (!best_zip.empty()) {
                    bucket_roads[li].postcode = std::move(best_zip);
                }
            }
        }

        for (const auto& seg : bucket_roads) {
            int kph = seg.speed_limit_kph > 0 ? static_cast<int>(seg.speed_limit_kph) : 45;
            std::string sp = std::to_string(kph) + "%VD=1";
            if (seen_speeds.insert(sp).second) speeds.push_back(sp);

            if (!seg.ref.empty()) {
                auto sh = classify_route_ref(seg.ref);
                shields.insert(shields.end(), sh.begin(), sh.end());
            }

            if (seg.points.size() < 2) {
                throw std::runtime_error("RoadSegment has fewer than 2 points");
            }
            FixedPoint p0 = seg.points.front();
            FixedPoint pN = seg.points.back();
            int s_idx = node_table.get_or_add(seg.start_node_id, p0.lat_e5, p0.lon_e5);
            int e_idx = node_table.get_or_add(seg.end_node_id, pN.lat_e5, pN.lon_e5);

            std::uint8_t b1 = seg.attr_b1;
            if (b1 == 0 && seg.speed_class != 0) {
                int prio = (seg.road_type <= 1) ? 1 : (seg.road_type <= 3 ? 2 : (seg.road_type == 4 ? 3 : 4));
                b1 = static_cast<std::uint8_t>((seg.speed_class & 0x0Fu) | ((prio & 0x07u) << 4));
            }
            std::uint8_t b2 = seg.attr_b2;
            if (b2 == 0) {
                b2 = static_cast<std::uint8_t>((seg.road_type & 0x0Fu) | ((seg.form_of_way & 0x0Fu) << 4));
            }
            int ei = seg_store->append(seg);
            edge_cache.push_edge(
                s_idx, e_idx, compute_segment_length_m(seg.points), b1, b2,
                dir_flags_from_segment(seg.flags),
                static_cast<std::int16_t>(std::clamp(kph, 0, 32767)));
            if (p0.lat_e5 != node_table.lat_e5[s_idx] || p0.lon_e5 != node_table.lon_e5[s_idx] ||
                pN.lat_e5 != node_table.lat_e5[e_idx] || pN.lon_e5 != node_table.lon_e5[e_idx]) {
                edge_cache.endpoint_overrides[ei] = {p0.lat_e5, p0.lon_e5, pN.lat_e5, pN.lon_e5};
            }

            if (restricted_way_ids.find(seg.osm_way_id) != restricted_way_ids.end()) {
                way_to_edges[seg.osm_way_id].push_back(ei);
            }
        }
    }
    seg_store->finish_writes();

    const int seg_count = seg_store->count();
    if (seg_count == 0) {
        throw std::runtime_error("Cannot build Lmore dataset with 0 road segments");
    }

    BuiltCommonData common_data = build_common_data(profile, speeds, shields);
    {
        BufferedFileSink cs(lmore_path / "common_data.binary");
        cs.write_vec(common_data.bytes);
    }

    std::vector<std::uint8_t> is_restricted_via(node_table.count(), 0);
    for (std::int64_t via_osm : restricted_via_osm_ids) {
        int vi = node_table.find(via_osm);
        if (vi >= 0) is_restricted_via[vi] = 1;
    }
    std::unordered_map<int, ViaTurnRules> via_turn_rules;
    {
        auto find_leg_idx = [&](const std::vector<int>& cands, int via_idx, bool is_to) -> int {
            for (int ei : cands) {
                if (is_to) {
                    if (edge_cache.start_node_idx[ei] == via_idx || edge_cache.end_node_idx[ei] == via_idx) return ei;
                } else {
                    if (edge_cache.end_node_idx[ei] == via_idx || edge_cache.start_node_idx[ei] == via_idx) return ei;
                }
            }
            return -1;
        };
        for (const auto& r : osm_data.turn_restrictions) {
            if (r.via_node_id < 0) continue;
            int vi = node_table.find(r.via_node_id);
            if (vi < 0) continue;
            auto fit = way_to_edges.find(r.from_way_id);
            auto tit = way_to_edges.find(r.to_way_id);
            if (fit == way_to_edges.end() || tit == way_to_edges.end()) continue;
            int from_ei = find_leg_idx(fit->second, vi, false);
            int to_ei = find_leg_idx(tit->second, vi, true);
            if (from_ei < 0 || to_ei < 0) continue;
            if (r.is_only) via_turn_rules[vi].only.push_back({from_ei, to_ei});
            else via_turn_rules[vi].forbidden.push_back({from_ei, to_ei});
        }
    }
    node_table.drop_lookup_index();
    std::vector<int> pre_to_post_ei;
    merge_degree2_segments(
        work_path, seg_store, edge_cache, node_table, is_restricted_via,
        via_turn_rules, way_to_edges, left_nums_by_seg, right_nums_by_seg, pre_to_post_ei);
    edge_cache.build_adjacency_csr();

    // 5-level CH contraction
    HierarchyPlan ch_plan = cfg.enable_shortcuts
        ? plan_hierarchy(edge_cache, is_restricted_via, via_turn_rules)
        : HierarchyPlan{};
    if (!cfg.enable_shortcuts) {
        ch_plan.node_family.assign(node_table.count(), 0);
    }

    std::vector<std::uint8_t> promoted_base_nodes(node_table.count(), 0);
    for (int f = 1; f <= ch_plan.max_family; ++f) {
        for (const auto& np : ch_plan.node_plans[f]) {
            promoted_base_nodes[np.node_idx] = 1;
        }
    }

    // Re-orient promoted->base edges so fam-0 endpoint owns them in data.binary0
    bool any_flipped = false;
    for (int ei = 0; ei < edge_cache.seg_count; ++ei) {
        int s = edge_cache.start_node_idx[ei];
        int e = edge_cache.end_node_idx[ei];
        if (ch_plan.family_of(s) > 0 && ch_plan.family_of(e) == 0) {
            edge_cache.edge_flipped[ei] = 1;
            edge_cache.start_node_idx[ei] = e;
            edge_cache.end_node_idx[ei] = s;
            std::uint8_t df = edge_cache.dir_flags[ei];
            edge_cache.dir_flags[ei] = static_cast<std::uint8_t>((df & ~3u) | ((df & 1u) << 1) | ((df >> 1) & 1u));
            auto ov_it = edge_cache.endpoint_overrides.find(ei);
            if (ov_it != edge_cache.endpoint_overrides.end()) {
                std::swap(ov_it->second.s_lat, ov_it->second.e_lat);
                std::swap(ov_it->second.s_lon, ov_it->second.e_lon);
            }
            auto l_it = left_nums_by_seg.find(ei);
            auto r_it = right_nums_by_seg.find(ei);
            std::vector<int> l_tmp, r_tmp;
            bool has_l = l_it != left_nums_by_seg.end();
            bool has_r = r_it != right_nums_by_seg.end();
            if (has_l) { l_tmp = std::move(l_it->second); left_nums_by_seg.erase(l_it); }
            if (has_r) { r_tmp = std::move(r_it->second); right_nums_by_seg.erase(r_it); }
            if (has_r) left_nums_by_seg[ei] = std::move(r_tmp);
            if (has_l) right_nums_by_seg[ei] = std::move(l_tmp);
            any_flipped = true;
        }
    }
    if (any_flipped) {
        edge_cache.build_adjacency_csr();
    }
    edge_cache.sort_directional_base_csr();

    // Compile turn restrictions
    std::unordered_map<int, std::vector<TailEntry>> compiled_turns;
    {
        int next_assoc_id = 1;
        auto find_leg = [&](const std::vector<int>& cands, std::int64_t via_id, bool is_to) -> std::pair<int, bool> {
            for (int ei : cands) {
                std::int64_t sid = node_table.node_ids[edge_cache.start_node_idx[ei]];
                std::int64_t eid = node_table.node_ids[edge_cache.end_node_idx[ei]];
                if (is_to) {
                    if (sid == via_id) return {ei, true};
                    if (eid == via_id) return {ei, false};
                } else {
                    if (eid == via_id) return {ei, true};
                    if (sid == via_id) return {ei, false};
                }
            }
            return {-1, false};
        };
        for (const auto& r : osm_data.turn_restrictions) {
            if (r.via_node_id < 0) continue;
            auto fit = way_to_edges.find(r.from_way_id);
            auto tit = way_to_edges.find(r.to_way_id);
            if (fit == way_to_edges.end() || tit == way_to_edges.end()) continue;
            auto [from_ei, from_fwd] = find_leg(fit->second, r.via_node_id, false);
            auto [to_ei, to_fwd] = find_leg(tit->second, r.via_node_id, true);
            if (from_ei < 0 || to_ei < 0) continue;
            if (!r.is_only) {
                int assoc = next_assoc_id++;
                std::uint8_t cls = (from_ei == to_ei && from_fwd != to_fwd) ? 8 : 4;
                compiled_turns[from_ei].push_back({from_ei, 1, cls, from_fwd, assoc});
                compiled_turns[to_ei].push_back({to_ei, 3, cls, to_fwd, assoc});
            }
        }
        for (auto& [ei, list] : compiled_turns) {
            std::sort(list.begin(), list.end(), [](const TailEntry& a, const TailEntry& b) {
                if (a.first_owner_to_target != b.first_owner_to_target) return a.first_owner_to_target;
                if (a.kind != b.kind) return a.kind < b.kind;
                return a.assoc_id < b.assoc_id;
            });
        }
    }

    // Finalize house ranges per edge
    std::unordered_map<int, SegmentHouseRange> house_ranges;
    {
        auto calc_parity = [](const std::vector<int>& nums) {
            bool has_e = false, has_o = false;
            for (int n : nums) {
                if ((n & 1) == 0) has_e = true;
                else has_o = true;
                if (has_e && has_o) return 3;
            }
            return has_o ? 2 : 1;
        };
        std::unordered_set<int> all_hr_edges;
        for (const auto& kv : left_nums_by_seg) all_hr_edges.insert(kv.first);
        for (const auto& kv : right_nums_by_seg) all_hr_edges.insert(kv.first);
        for (int ei : all_hr_edges) {
            const auto* l = left_nums_by_seg.count(ei) ? &left_nums_by_seg[ei] : nullptr;
            const auto* r = right_nums_by_seg.count(ei) ? &right_nums_by_seg[ei] : nullptr;
            bool has_l = l != nullptr && !l->empty();
            bool has_r = r != nullptr && !r->empty();
            if (!has_l && !has_r) continue;
            int lmin = 0, lmax = 0, lpar = 0;
            if (has_l) {
                auto [mn, mx] = std::minmax_element(l->begin(), l->end());
                lmin = *mn; lmax = *mx; lpar = calc_parity(*l);
            }
            int rmin = 0, rmax = 0, rpar = 0;
            if (has_r) {
                auto [mn, mx] = std::minmax_element(r->begin(), r->end());
                rmin = *mn; rmax = *mx; rpar = calc_parity(*r);
            }
            SegmentHouseRange shr;
            shr.symbol = TableSymbol::numeric(has_l, lpar, has_r, rpar);
            shr.range = {has_l, has_r, lmin, lmax, rmin, rmax};
            house_ranges[ei] = shr;
        }
    }

    // Partition base nodes (skip nodes orphaned by degree-2 merging)
    std::vector<int> all_base_nodes;
    all_base_nodes.reserve(node_table.count());
    for (int ni = 0; ni < node_table.count(); ++ni) {
        if (edge_cache.owned_count(ni) > 0 ||
            edge_cache.node_in_head[ni + 1] > edge_cache.node_in_head[ni]) {
            all_base_nodes.push_back(ni);
        }
    }
    std::vector<CellBucket> base_cells = build_balanced_cells(std::move(all_base_nodes), nullptr, edge_cache, true);

    std::vector<int> base_node_rec_idx(node_table.count(), 0);
    std::vector<int> base_node_local_ord(node_table.count(), 0);
    for (std::size_t ci = 0; ci < base_cells.size(); ++ci) {
        base_cells[ci].record_idx = static_cast<int>(ci);
        sort_cell_nodes(base_cells[ci].node_indices, promoted_base_nodes, node_table.node_ids);
        for (std::size_t ni = 0; ni < base_cells[ci].node_indices.size(); ++ni) {
            int nidx = base_cells[ci].node_indices[ni];
            base_node_rec_idx[nidx] = static_cast<int>(ci);
            base_node_local_ord[nidx] = static_cast<int>(ni);
        }
    }

    // Partition non-base CH levels
    std::array<std::vector<CellBucket>, kMaxChLevels + 1> family_cells;
    std::vector<NonbaseNodePlan*> lowest_promoted_plan(node_table.count(), nullptr);
    std::array<std::uint32_t, 6> tier_counts{};
    tier_counts[0] = static_cast<std::uint32_t>(base_cells.size());

    int running_rec_off = static_cast<int>(base_cells.size());
    for (int f = 1; f <= ch_plan.max_family; ++f) {
        auto& fplans = ch_plan.node_plans[f];
        std::vector<int> f_nodes(fplans.size());
        std::vector<int> f_ecounts(fplans.size());
        for (std::size_t i = 0; i < fplans.size(); ++i) {
            f_nodes[i] = fplans[i].node_idx;
            f_ecounts[i] = static_cast<int>(fplans[i].owned.size());
        }
        int init_depth = std::max(4, kInitialCellDepth - 2 * f);
        family_cells[f] = build_balanced_cells(std::move(f_nodes), &f_ecounts, edge_cache, false, init_depth);
        std::vector<std::uint8_t> is_next(node_table.count(), 0);
        if (f < ch_plan.max_family) {
            for (const auto& np : ch_plan.node_plans[f + 1]) is_next[np.node_idx] = 1;
        } else {
            for (const auto& np : fplans) is_next[np.node_idx] = 1;
        }
        for (std::size_t ci = 0; ci < family_cells[f].size(); ++ci) {
            auto& cell = family_cells[f][ci];
            cell.record_idx = running_rec_off + static_cast<int>(ci);
            sort_cell_nodes(cell.node_indices, is_next, node_table.node_ids);
            for (std::size_t ni = 0; ni < cell.node_indices.size(); ++ni) {
                NonbaseNodePlan* np = ch_plan.get_plan(f, cell.node_indices[ni]);
                np->record_idx = cell.record_idx;
                np->local_ord = static_cast<int>(ni);
                if (lowest_promoted_plan[np->node_idx] == nullptr) {
                    lowest_promoted_plan[np->node_idx] = np;
                }
            }
        }
        running_rec_off += static_cast<int>(family_cells[f].size());
        tier_counts[f] = static_cast<std::uint32_t>(family_cells[f].size());
    }

    // Open streaming output sinks
    BufferedFileSink data0_out(lmore_path / "data.binary0");
    BufferedFileSink shapes_pts_out(lmore_path / "shapes_points.binary");
    BufferedFileSink shapes_attr_out(lmore_path / "shapes_attribute.binary");
    BufferedFileSink cached_shape_out(lmore_path / "cached_shape_point.binary");
    BufferedFileSink second_idx_out(lmore_path / "second_index.binary");
    BufferedFileSink shortcuts_out(lmore_path / "shortcuts.binary");
    BufferedFileSink shortcuts_idx_out(lmore_path / "shortcuts_index.binary");

    std::vector<EdgePlacement> edge_placements(seg_count);
    std::vector<int> base_edge_owned_ord(seg_count, 0);
    std::vector<int> base_edge_attr_prefix(seg_count, 0);
    std::unordered_map<std::uint64_t, int> cross_cell_attr_prefix;
    std::vector<std::vector<int>> extra_attr_edges_by_cell(base_cells.size());
    std::vector<std::vector<NonbaseShapeRef>> nonbase_shapes_by_cell(base_cells.size());

    for (int f = 1; f <= ch_plan.max_family; ++f) {
        for (const auto& np : ch_plan.node_plans[f]) {
            int owner_base_cell = base_node_rec_idx[np.node_idx];
            for (std::size_t oi = 0; oi < np.owned.size(); ++oi) {
                const auto& oe = np.owned[oi];
                if (oe.edge_level != 0) continue;
                int bei = ch_plan.all_edges[oe.edge_vec_idx].base_edge_idx;
                nonbase_shapes_by_cell[owner_base_cell].push_back(
                    {np.record_idx, np.local_ord, static_cast<int>(oi), bei, oe.traverse_forward});
                if (base_node_rec_idx[edge_cache.start_node_idx[bei]] != owner_base_cell) {
                    auto& vec = extra_attr_edges_by_cell[owner_base_cell];
                    if (std::find(vec.begin(), vec.end(), bei) == vec.end()) {
                        vec.push_back(bei);
                    }
                }
            }
        }
    }

    // Emit base cells (data.binary0)
    struct DeferredCachedBody {
        std::size_t node_ord = 0;
        std::size_t owned_ord = 0;
        int owner_b = 0;
        int opp_b = 0;
        int target_ord = 0;
        bool has_delta = false;
        std::int32_t delta = 0;
        std::array<std::uint8_t, 4> tuple4{};
        int len_m = 0;
        int attr_prefix = 0;
        const std::vector<TailEntry>* tails = nullptr;
        std::vector<std::uint8_t> cached_shape;
    };
    struct BaseCellBuildResult {
        std::vector<std::uint8_t> attr_zlib;
        std::vector<std::uint8_t> shapes_rec;
        std::vector<std::uint8_t> shard_bytes;
        std::unordered_map<std::uint64_t, int> cross_cell_attr_prefix;
        std::vector<ShardNodeSpec> shard_nodes;
        std::vector<DeferredCachedBody> deferred_bodies;
        int base_cutoff = 0;
        bool has_deferred = false;
    };

    auto build_one_base_cell = [&](std::size_t ci) -> BaseCellBuildResult {
        const auto& cell = base_cells[ci];
        BaseCellBuildResult out;

        std::vector<int> cell_owned_edges;
        for (int node_idx : cell.node_indices) {
            int hs = edge_cache.node_owned_head[node_idx];
            int he = edge_cache.node_owned_head[node_idx + 1];
            for (int p = hs; p < he; ++p) {
                cell_owned_edges.push_back(edge_cache.node_owned_edges[p]);
            }
        }

        const auto* extra_ptr = extra_attr_edges_by_cell[cell.record_idx].empty()
            ? nullptr : &extra_attr_edges_by_cell[cell.record_idx];
        std::unordered_map<int, RoadSegment> cell_segs;
        cell_segs.reserve(cell_owned_edges.size() + (extra_ptr ? extra_ptr->size() : 0));
        for (int ei : cell_owned_edges) {
            cell_segs.emplace(ei, seg_store->get(ei));
        }
        if (extra_ptr != nullptr) {
            for (int bei : *extra_ptr) {
                if (cell_segs.find(bei) == cell_segs.end()) {
                    cell_segs.emplace(bei, seg_store->get(bei));
                }
            }
        }
        std::vector<int> edge_attr_frame_offsets;
        out.attr_zlib = build_cell_attribute_record(
            cell_owned_edges, extra_ptr, cell_segs, edge_cache.dir_flags, cell.record_idx,
            edge_attr_frame_offsets, base_edge_attr_prefix, out.cross_cell_attr_prefix,
            house_ranges, profile, cfg, common_data, huff_tables);

        const auto* nb_ptr = nonbase_shapes_by_cell[cell.record_idx].empty()
            ? nullptr : &nonbase_shapes_by_cell[cell.record_idx];
        out.shapes_rec = build_cell_shapes_points_record(
            cell, cell_owned_edges, edge_attr_frame_offsets, cell_segs, edge_cache,
            nb_ptr, &base_edge_attr_prefix, &out.cross_cell_attr_prefix);

        int base_cutoff = 0;
        for (int node_idx : cell.node_indices) {
            if (promoted_base_nodes[node_idx] && base_cutoff < 255) ++base_cutoff;
            else break;
        }
        out.base_cutoff = base_cutoff;

        std::vector<ShardNodeSpec> shard_nodes;
        shard_nodes.reserve(cell.node_indices.size());
        std::size_t cell_seg_cur = 0;
        for (std::size_t local_ord = 0; local_ord < cell.node_indices.size(); ++local_ord) {
            int node_idx = cell.node_indices[local_ord];
            int own_s = edge_cache.node_owned_head[node_idx];
            int own_e = edge_cache.node_owned_head[node_idx + 1];
            int own_cnt = own_e - own_s;

            ShardNodeSpec sn;
            int max_out_m = 0;
            for (int own_idx = 0; own_idx < own_cnt; ++own_idx) {
                int ei = edge_cache.node_owned_edges[own_s + own_idx];
                std::uint8_t df = edge_cache.dir_flags[ei];
                if ((df & 1u) != 0) ++sn.base_out_cnt;
                if ((df & 2u) != 0) ++sn.base_owned_in_cnt;
                int attr_prefix = edge_attr_frame_offsets[cell_seg_cur++];
                int len_m = edge_cache.length_metres[ei];
                max_out_m = std::max(max_out_m, len_m);
                auto pts = edge_cache.oriented_points(ei, cell_segs.at(ei).points);
                int owner_b = bearing7_endpoint(pts, false);
                int opp_b = bearing7_endpoint(pts, true);

                int end_n = edge_cache.end_node_idx[ei];
                NonbaseNodePlan* target_plan = !promoted_base_nodes[node_idx] ? lowest_promoted_plan[end_n] : nullptr;
                int target_rec = target_plan ? target_plan->record_idx : base_node_rec_idx[end_n];
                int target_ord = target_plan ? target_plan->local_ord : base_node_local_ord[end_n];
                bool has_delta = (target_rec != cell.record_idx);
                std::int32_t delta = target_rec - cell.record_idx;

                auto tit = compiled_turns.find(ei);
                const std::vector<TailEntry>* tails = (tit != compiled_turns.end()) ? &tit->second : nullptr;
                auto tuple4 = edge_cache.to_tuple4(ei, tails != nullptr && !tails->empty());

                bool has_len_ext = (len_m > 9999);
                if (has_len_ext) {
                    const std::string& nm = cell_segs.at(ei).name;
                    out.has_deferred = true;
                    out.deferred_bodies.push_back(DeferredCachedBody{
                        local_ord,
                        static_cast<std::size_t>(own_idx),
                        owner_b,
                        opp_b,
                        target_ord,
                        has_delta,
                        delta,
                        tuple4,
                        len_m,
                        attr_prefix,
                        tails,
                        encode_cached_shape(
                            pts, len_m, nm.empty() ? ("base_edge#" + std::to_string(ei)) : nm)
                    });
                    sn.owned_bodies.emplace_back();
                } else {
                    sn.owned_bodies.push_back(encode_uncompressed_body(
                        owner_b, opp_b, target_ord, has_delta, delta, tuple4,
                        huff_tables[3], len_m, attr_prefix, false, 0, tails));
                }
                sn.owned_flags.push_back(0);
                base_edge_owned_ord[ei] = own_idx;
                edge_placements[ei] = {
                    static_cast<std::uint32_t>(cell.record_idx),
                    static_cast<std::uint16_t>(local_ord),
                    static_cast<std::uint16_t>(own_idx)
                };
            }

            int in_s = edge_cache.node_in_head[node_idx];
            int in_e = edge_cache.node_in_head[node_idx + 1];
            int max_in_m = 0;
            for (int p = in_s; p < in_e; ++p) {
                int ei = edge_cache.node_in_edges[p];
                std::uint8_t df = edge_cache.dir_flags[ei];
                if ((df & 2u) != 0) ++sn.base_inc_out_cnt;
                if ((df & 1u) != 0) ++sn.base_inc_in_cnt;
                max_in_m = std::max(max_in_m, edge_cache.length_metres[ei]);
                int s_node = edge_cache.start_node_idx[ei];
                int owner_rec = base_node_rec_idx[s_node];
                int owner_ord = base_node_local_ord[s_node];
                int target_ord = 0;
                int os = edge_cache.node_owned_head[s_node];
                int oe = edge_cache.node_owned_head[s_node + 1];
                for (int op = os; op < oe; ++op) {
                    if (edge_cache.node_owned_edges[op] == ei) {
                        target_ord = op - os;
                        break;
                    }
                }
                IncidentRefSpec ir;
                ir.outgoing = false;
                ir.target_ordinal = target_ord;
                ir.target_selector = owner_ord;
                ir.has_delta = (owner_rec != cell.record_idx);
                ir.target_record_delta = owner_rec - cell.record_idx;
                sn.incident_refs.push_back(ir);
            }

            if (static_cast<int>(local_ord) < base_cutoff) {
                sn.budget_l0_fwd = compute_level0_budget(max_out_m);
                std::uint64_t l0_bwd = compute_level0_budget(max_in_m);
                sn.budget_l0_bwd_delta = static_cast<std::int64_t>(l0_bwd) - static_cast<std::int64_t>(sn.budget_l0_fwd);
            }
            shard_nodes.push_back(std::move(sn));
        }

        if (!out.has_deferred) {
            out.shard_bytes = encode_shard(false, 0, 0, 0, base_cutoff, shard_nodes);
        } else {
            out.shard_nodes = std::move(shard_nodes);
        }
        return out;
    };

    const std::size_t num_cells = base_cells.size();
    const int num_threads = (num_cells == 0)
        ? 0
        : std::min<int>(cfg.threads > 0 ? cfg.threads : 4, static_cast<int>(num_cells));
    constexpr std::size_t kCellBatchSize = 512;

    for (std::size_t batch_start = 0; batch_start < num_cells; batch_start += kCellBatchSize) {
        const std::size_t batch_end = std::min(num_cells, batch_start + kCellBatchSize);
        const std::size_t batch_count = batch_end - batch_start;
        std::vector<BaseCellBuildResult> batch_results(batch_count);

        if (num_threads <= 1) {
            for (std::size_t i = 0; i < batch_count; ++i) {
                batch_results[i] = build_one_base_cell(batch_start + i);
            }
        } else {
            std::atomic<std::size_t> next_idx{0};
            std::exception_ptr first_err;
            std::mutex err_mu;
            std::vector<std::thread> workers;
            workers.reserve(static_cast<std::size_t>(num_threads));
            for (int t = 0; t < num_threads; ++t) {
                workers.emplace_back([&]() {
                    try {
                        while (true) {
                            std::size_t i = next_idx.fetch_add(1, std::memory_order_relaxed);
                            if (i >= batch_count) break;
                            batch_results[i] = build_one_base_cell(batch_start + i);
                        }
                    } catch (...) {
                        std::lock_guard<std::mutex> lk(err_mu);
                        if (!first_err) first_err = std::current_exception();
                    }
                });
            }
            for (auto& w : workers) w.join();
            if (first_err) std::rethrow_exception(first_err);
        }

        for (std::size_t i = 0; i < batch_count; ++i) {
            const auto& cell = base_cells[batch_start + i];
            auto& res = batch_results[i];
            for (const auto& [k, v] : res.cross_cell_attr_prefix) {
                cross_cell_attr_prefix[k] = v;
            }
            std::uint64_t attr_off = shapes_attr_out.position();
            shapes_attr_out.write_vec(res.attr_zlib);
            std::uint64_t shapes_off = shapes_pts_out.position();
            shapes_pts_out.write_vec(res.shapes_rec);

            if (res.has_deferred) {
                for (const auto& db : res.deferred_bodies) {
                    std::uint64_t cached_off = cached_shape_out.position();
                    cached_shape_out.write_vec(db.cached_shape);
                    res.shard_nodes[db.node_ord].owned_bodies[db.owned_ord] = encode_uncompressed_body(
                        db.owner_b, db.opp_b, db.target_ord, db.has_delta, db.delta, db.tuple4,
                        huff_tables[3], db.len_m, db.attr_prefix, true, cached_off, db.tails);
                }
                res.shard_bytes = encode_shard(false, 0, 0, 0, res.base_cutoff, res.shard_nodes);
            }

            std::uint64_t data_off = data0_out.position();
            data0_out.write_vec(res.shard_bytes);
            write_second_index_row(
                second_idx_out, cell.code.low, cell.code.high,
                data_off, res.shard_bytes.size(),
                shapes_off, res.shapes_rec.size(),
                attr_off, res.attr_zlib.size());
        }
    }

    // Emit non-base CH levels 1..5
    struct WeightInputs {
        int raw_len_m = 1;
        double fastest_cost = 1.0;
        double acc_norm = 0.0;
    };
    std::vector<WeightInputs> all_weights;
    ExternalScIdxWriter sc_idx_writer(work_path);

    auto assemble_polyline = [&](int edge_vec_idx, bool fwd) -> std::vector<FixedPoint> {
        const ChEdge& e = ch_plan.all_edges[edge_vec_idx];
        std::vector<FixedPoint> pts;
        std::int64_t expected_prev = node_table.node_ids[fwd ? e.start_node_idx : e.end_node_idx];
        for_each_base_edge(ch_plan.all_edges, edge_vec_idx, fwd, [&](int bei) {
            RoadSegment seg = seg_store->get(bei);
            if (seg.start_node_id != expected_prev) {
                for (auto it = seg.points.rbegin(); it != seg.points.rend(); ++it) {
                    if (pts.empty() || pts.back().lat_e5 != it->lat_e5 || pts.back().lon_e5 != it->lon_e5) {
                        pts.push_back(*it);
                    }
                }
                expected_prev = seg.start_node_id;
            } else {
                for (const auto& fp : seg.points) {
                    if (pts.empty() || pts.back().lat_e5 != fp.lat_e5 || pts.back().lon_e5 != fp.lon_e5) {
                        pts.push_back(fp);
                    }
                }
                expected_prev = seg.end_node_id;
            }
        });
        return pts;
    };

    auto compute_endpoint_bearings = [&](int edge_vec_idx, bool fwd) -> std::pair<int, int> {
        const ChEdge& e = ch_plan.all_edges[edge_vec_idx];
        int first_bei = first_or_last_base_edge(ch_plan.all_edges, edge_vec_idx, fwd, true);
        int last_bei = first_or_last_base_edge(ch_plan.all_edges, edge_vec_idx, fwd, false);
        std::int64_t exp_start = node_table.node_ids[fwd ? e.start_node_idx : e.end_node_idx];
        RoadSegment fseg = seg_store->get(first_bei);
        const auto& fpts = fseg.points;
        bool first_fwd = (fseg.start_node_id == exp_start);
        if (fpts.size() >= 2) {
            FixedPoint a0 = first_fwd ? fpts.front() : fpts.back();
            FixedPoint a1 = first_fwd ? fpts[1] : fpts[fpts.size() - 2];
            if (a0.lat_e5 != a1.lat_e5 || a0.lon_e5 != a1.lon_e5) {
                RoadSegment lseg = (last_bei == first_bei) ? fseg : seg_store->get(last_bei);
                const auto& lpts = lseg.points;
                if (lpts.size() >= 2) {
                    std::int64_t exp_end = node_table.node_ids[fwd ? e.end_node_idx : e.start_node_idx];
                    bool last_fwd = (lseg.end_node_id == exp_end);
                    FixedPoint bN = last_fwd ? lpts.back() : lpts.front();
                    FixedPoint bPrev = last_fwd ? lpts[lpts.size() - 2] : lpts[1];
                    if (bN.lat_e5 != bPrev.lat_e5 || bN.lon_e5 != bPrev.lon_e5) {
                        return {bearing7(a0, a1), bearing7(bN, bPrev)};
                    }
                }
            }
        }
        auto poly = assemble_polyline(edge_vec_idx, fwd);
        if (poly.size() < 2) return {0, 0};
        return {bearing7(poly.front(), poly[1]), bearing7(poly.back(), poly[poly.size() - 2])};
    };

    for (int f = 1; f <= ch_plan.max_family; ++f) {
        BufferedFileSink data_f_out(lmore_path / ("data.binary" + std::to_string(f)));
        int next_fam_ref = (f < ch_plan.max_family) ? (f + 1) : f;

        for (const auto& cell : family_cells[f]) {
            std::uint64_t shard_sc_base = shortcuts_out.position();
            std::uint64_t weight_start = all_weights.size();
            std::unordered_map<std::uint32_t, std::uint64_t> owned_stream_rel_off;
            std::vector<std::uint8_t> cell_stream_block;

            for (int node_idx : cell.node_indices) {
                const NonbaseNodePlan* np = ch_plan.get_plan(f, node_idx);
                for (std::size_t oi = 0; oi < np->owned.size(); ++oi) {
                    const auto& oe = np->owned[oi];
                    if (oe.edge_level == 0) continue;
                    const ChEdge& sc = ch_plan.all_edges[oe.edge_vec_idx];
                    int m = static_cast<int>(sc.step_count);
                    std::vector<std::uint8_t> steps(m);
                    int cur_node = sc.start_node_idx;
                    int cur_fam = oe.is_outgoing ? f : oe.target_family;

                    for (int sp_idx = 0; sp_idx < m; ++sp_idx) {
                        int k = sp_idx;
                        const ChEdge& st_edge = ch_plan.all_edges[sc.step_edges[k]];
                        bool fwd = sc.step_forward(k);
                        int local_ord = -1;
                        int next_fam = 0;
                        if (cur_fam == 0) {
                            if (fwd) {
                                local_ord = base_edge_owned_ord[st_edge.base_edge_idx];
                            } else {
                                int inc_idx = edge_cache.index_of_incoming(cur_node, st_edge.base_edge_idx);
                                if (inc_idx < 0) throw std::runtime_error("Missing base incoming ref in step");
                                local_ord = edge_cache.owned_count(cur_node) + inc_idx;
                            }
                            next_fam = 0;
                        } else {
                            const NonbaseNodePlan* cnp =
                                (sp_idx == 0 && oe.is_outgoing) ? np : ch_plan.get_plan(cur_fam, cur_node);
                            local_ord = (st_edge.level == 0)
                                ? cnp->find_owned_ord_for_inc(st_edge.id, true)
                                : cnp->find_owned_ord(st_edge.id, fwd);
                            if (local_ord >= 0) {
                                next_fam = cnp->owned[static_cast<std::size_t>(local_ord)].target_family;
                            } else {
                                auto find_inc = [&](const std::vector<NonbaseIncEntry>& list) {
                                    for (const auto& ie : list) {
                                        if (ie.edge_id == st_edge.id) {
                                            local_ord = ie.list_index;
                                            next_fam = ie.owner_family;
                                            return true;
                                        }
                                    }
                                    return false;
                                };
                                if (st_edge.level == 0) {
                                    find_inc(cnp->outgoing);
                                } else {
                                    if (!find_inc(cnp->outgoing)) {
                                        find_inc(cnp->incoming);
                                    }
                                }
                            }
                            if (local_ord < 0) throw std::runtime_error("Unresolved nonbase step ordinal");
                        }
                        steps[sp_idx] = static_cast<std::uint8_t>(local_ord & 0xFF);
                        cur_node = fwd ? st_edge.end_node_idx : st_edge.start_node_idx;
                        cur_fam = next_fam;
                    }

                    std::uint32_t skey = (static_cast<std::uint32_t>(np->local_ord) << 16) | static_cast<std::uint32_t>(oi);
                    owned_stream_rel_off[skey] = cell_stream_block.size();
                    write_bigend128_u_vec(cell_stream_block, steps.size());
                    cell_stream_block.insert(cell_stream_block.end(), steps.begin(), steps.end());
                }
            }
            if (!cell_stream_block.empty()) {
                shortcuts_out.write_vec(cell_stream_block);
            }

            int cutoff_flag = 0;
            for (int node_idx : cell.node_indices) {
                if (ch_plan.is_node_in_family(next_fam_ref, node_idx) && cutoff_flag < 255) ++cutoff_flag;
                else break;
            }
            if (cutoff_flag == 0 && !cell.node_indices.empty()) cutoff_flag = 1;

            std::vector<ShardNodeSpec> shard_nodes;
            shard_nodes.reserve(cell.node_indices.size());
            for (std::size_t local_ord = 0; local_ord < cell.node_indices.size(); ++local_ord) {
                int node_idx = cell.node_indices[local_ord];
                const NonbaseNodePlan* np = ch_plan.get_plan(f, node_idx);
                ShardNodeSpec sn;
                std::int64_t max_base_out = 0, max_base_in = 0;
                std::array<std::int64_t, kMaxChLevels + 1> max_out_lvl{};
                std::array<std::int64_t, kMaxChLevels + 1> max_in_lvl{};

                int g1_owned = 0;
                for (std::size_t oi = 0; oi < np->owned.size(); ++oi) {
                    const auto& oe = np->owned[oi];
                    if (oe.is_outgoing) ++g1_owned;
                    const ChEdge& e = ch_plan.all_edges[oe.edge_vec_idx];
                    int target_n = oe.traverse_forward ? e.end_node_idx : e.start_node_idx;
                    int target_rec = 0, target_ord = 0;
                    if (oe.target_family == 0) {
                        target_rec = base_node_rec_idx[target_n];
                        target_ord = base_node_local_ord[target_n];
                    } else {
                        const NonbaseNodePlan* tp = ch_plan.get_plan(oe.target_family, target_n);
                        target_rec = tp->record_idx;
                        target_ord = tp->local_ord;
                    }
                    bool has_delta = (target_rec != cell.record_idx);
                    std::int32_t delta = target_rec - cell.record_idx;

                    int owner_b = 0, opp_b = 0;
                    // owner_b is always at the owning node and opp_b at the target node,
                    // independent of whether the edge is outgoing or incoming.
                    bool bearing_fwd = oe.traverse_forward;
                    bool has_len_ext = (e.length_metres > 9999);
                    std::uint64_t len_ext_off = 0;
                    if (has_len_ext) {
                        auto poly = assemble_polyline(oe.edge_vec_idx, bearing_fwd);
                        owner_b = bearing7_endpoint(poly, false);
                        opp_b = bearing7_endpoint(poly, true);
                        len_ext_off = cached_shape_out.position();
                        std::string lbl = (e.level == 0)
                            ? seg_store->get(e.base_edge_idx).name
                            : ("shortcut_L" + std::to_string(e.level));
                        if (lbl.empty()) lbl = "edge#" + std::to_string(oe.edge_vec_idx);
                        cached_shape_out.write_vec(encode_cached_shape(poly, e.length_metres, lbl));
                    } else {
                        auto [ob, opb] = compute_endpoint_bearings(oe.edge_vec_idx, bearing_fwd);
                        owner_b = ob;
                        opp_b = opb;
                    }

                    if (e.level == 0) {
                        int bei = e.base_edge_idx;
                        int owner_base_rec = base_node_rec_idx[node_idx];
                        int attr_prefix = (base_node_rec_idx[edge_cache.start_node_idx[bei]] == owner_base_rec)
                            ? base_edge_attr_prefix[bei]
                            : cross_cell_attr_prefix[(static_cast<std::uint64_t>(owner_base_rec) << 32) | static_cast<std::uint32_t>(bei)];
                        auto tit = compiled_turns.find(bei);
                        const std::vector<TailEntry>* tails = (tit != compiled_turns.end()) ? &tit->second : nullptr;
                        auto tuple4 = edge_cache.to_tuple4(bei, tails != nullptr && !tails->empty());
                        sn.owned_bodies.push_back(encode_uncompressed_body(
                            owner_b, opp_b, target_ord, has_delta, delta, tuple4,
                            huff_tables[3], e.length_metres, attr_prefix, has_len_ext, len_ext_off, tails));
                        sn.owned_flags.push_back(oe.context_flag);
                        if (oe.is_outgoing) {
                            max_base_out = std::max<std::int64_t>(max_base_out, e.length_metres);
                            max_out_lvl[0] = std::max<std::int64_t>(max_out_lvl[0], e.length_metres);
                        } else {
                            max_base_in = std::max<std::int64_t>(max_base_in, e.length_metres);
                            max_in_lvl[0] = std::max<std::int64_t>(max_in_lvl[0], e.length_metres);
                        }
                    } else {
                        std::uint32_t skey = (static_cast<std::uint32_t>(np->local_ord) << 16) | static_cast<std::uint32_t>(oi);
                        std::uint64_t rel_off = owned_stream_rel_off[skey];
                        std::uint16_t local_w_idx = static_cast<std::uint16_t>(all_weights.size() - weight_start);
                        all_weights.push_back({e.length_metres, e.fastest_cost, std::min(1.0, e.speed_kph / 130.0)});
                        std::array<std::uint8_t, 2> tuple2 = {
                            static_cast<std::uint8_t>((e.min_road_type & 0x0Fu) | (1u << 4)),
                            0x01
                        };
                        sn.owned_bodies.push_back(encode_compressed_shortcut_body(
                            owner_b, opp_b, target_ord, has_delta, delta, tuple2,
                            huff_tables[4], rel_off, e.length_metres,
                            static_cast<int>(std::llround(e.fastest_cost)),
                            local_w_idx, has_len_ext, len_ext_off));
                        sn.owned_flags.push_back(oe.context_flag);

                        int capped = std::min(f, e.level);
                        if (oe.is_outgoing) max_out_lvl[capped] = std::max<std::int64_t>(max_out_lvl[capped], e.length_metres);
                        else max_in_lvl[capped] = std::max<std::int64_t>(max_in_lvl[capped], e.length_metres);

                        if (e.level == f) {
                            std::uint32_t stub = (static_cast<std::uint32_t>(f) << 28) |
                                                 (1u << 27) |
                                                 (static_cast<std::uint32_t>(local_ord & 0xFFu) << 8) |
                                                 static_cast<std::uint32_t>(oi & 0xFFu);
                            for_each_base_edge(ch_plan.all_edges, oe.edge_vec_idx, true, [&](int bei) {
                                std::uint32_t q15 = QTreeCode::encode_e5(edge_cache.start_lat_e5(bei), edge_cache.start_lon_e5(bei), 15).low;
                                std::uint32_t base_rec = static_cast<std::uint32_t>(base_node_rec_idx[edge_cache.start_node_idx[bei]]);
                                sc_idx_writer.add(q15, base_rec, stub);
                            });
                        }
                    }
                }

                auto add_inc_ref = [&](const NonbaseIncEntry& ie) {
                    int owner_rec = 0, owner_sel = 0, target_ord = 0;
                    if (ie.owner_family == 0) {
                        owner_rec = base_node_rec_idx[ie.owner_node_idx];
                        owner_sel = base_node_local_ord[ie.owner_node_idx];
                        target_ord = base_edge_owned_ord[ch_plan.all_edges[ie.edge_vec_idx].base_edge_idx];
                    } else {
                        const NonbaseNodePlan* op = ch_plan.get_plan(ie.owner_family, ie.owner_node_idx);
                        owner_rec = op->record_idx;
                        owner_sel = op->local_ord;
                        target_ord = op->find_owned_ord_for_inc(ie.edge_id, !ie.outgoing);
                        if (target_ord < 0) throw std::runtime_error("Missing owned target ordinal for inc ref");
                    }
                    IncidentRefSpec ir;
                    ir.outgoing = ie.outgoing;
                    ir.target_ordinal = target_ord;
                    ir.target_selector = owner_sel;
                    ir.has_delta = (owner_rec != cell.record_idx);
                    ir.target_record_delta = owner_rec - cell.record_idx;
                    ir.context_byte = ie.context_byte;
                    sn.incident_refs.push_back(ir);
                };

                for (const auto& ie : np->outgoing) {
                    add_inc_ref(ie);
                    int len_m = ch_plan.all_edges[ie.edge_vec_idx].length_metres;
                    int lvl = std::min(f, ie.edge_level);
                    max_out_lvl[lvl] = std::max<std::int64_t>(max_out_lvl[lvl], len_m);
                    if (ie.edge_level == 0) max_base_out = std::max<std::int64_t>(max_base_out, len_m);
                }
                for (const auto& ie : np->incoming) {
                    add_inc_ref(ie);
                    int len_m = ch_plan.all_edges[ie.edge_vec_idx].length_metres;
                    int lvl = std::min(f, ie.edge_level);
                    max_in_lvl[lvl] = std::max<std::int64_t>(max_in_lvl[lvl], len_m);
                    if (ie.edge_level == 0) max_base_in = std::max<std::int64_t>(max_base_in, len_m);
                }

                sn.budget_l0_fwd = compute_level0_budget(std::max(max_base_out, max_out_lvl[0]));
                std::uint64_t l0_bwd = compute_level0_budget(std::max(max_base_in, max_in_lvl[0]));
                sn.budget_l0_bwd_delta = static_cast<std::int64_t>(l0_bwd) - static_cast<std::int64_t>(sn.budget_l0_fwd);
                int pair_cnt = (static_cast<int>(local_ord) < cutoff_flag) ? f : std::max(1, f - 1);
                std::uint64_t prev_fwd = sn.budget_l0_fwd;
                std::uint64_t prev_bwd = l0_bwd;
                for (int lvl = 1; lvl <= pair_cnt; ++lvl) {
                    std::uint64_t min_delta = (lvl >= 5) ? 5000ULL : (50ULL << std::min(lvl - 1, 4));
                    std::uint64_t lf = std::max(prev_fwd + min_delta, static_cast<std::uint64_t>((max_out_lvl[std::min(lvl, f)] + 99) / 100));
                    std::uint64_t lb = std::max(prev_bwd + min_delta, static_cast<std::uint64_t>((max_in_lvl[std::min(lvl, f)] + 99) / 100));
                    sn.budget_level_pairs.emplace_back(lf - prev_fwd, lb - prev_bwd);
                    prev_fwd = lf;
                    prev_bwd = lb;
                }

                sn.nb_coord_x = static_cast<std::uint64_t>(std::max<std::int64_t>(0, static_cast<std::int64_t>(node_table.lat_e5[node_idx]) - cell.min_lat_e5));
                sn.nb_coord_y = static_cast<std::uint64_t>(std::max<std::int64_t>(0, static_cast<std::int64_t>(node_table.lon_e5[node_idx]) - cell.min_lon_e5));
                sn.nb_owned_g1 = g1_owned;
                sn.nb_owned_g2 = static_cast<int>(np->owned.size()) - g1_owned;
                sn.nb_group1_count = sn.nb_owned_g1 + static_cast<int>(np->outgoing.size());
                sn.nb_group2_count = sn.nb_owned_g2 + static_cast<int>(np->incoming.size());
                shard_nodes.push_back(std::move(sn));
            }

            std::uint64_t weight_count = all_weights.size() - weight_start;
            auto shard_bytes = encode_shard(
                true, static_cast<std::uint32_t>(shard_sc_base),
                weight_start, weight_count, cutoff_flag, shard_nodes);
            std::uint64_t off = data_f_out.position();
            data_f_out.write_vec(shard_bytes);

            std::uint32_t key_hi_fam = (cell.code.high & 0x03FFFFFFu) | (static_cast<std::uint32_t>(f & 0xF) << 26);
            write_second_index_row(
                second_idx_out, cell.code.low, key_hi_fam,
                off, shard_bytes.size(), 0, 0, 0, 0);
        }
    }

    sc_idx_writer.finalize(shortcuts_idx_out);

    if (cached_shape_out.position() == 0) {
        std::uint8_t zero4[4] = {0, 0, 0, 0};
        cached_shape_out.write_bytes(zero4, 4);
    }

    // Build eco/acc weight binaries matching shortcut_weight.ksy
    Result res;
    res.tier_counts = tier_counts;
    res.house_range_count = static_cast<std::uint32_t>(house_ranges.size());
    res.record_count = static_cast<std::uint32_t>(base_cells.size());
    for (int f = 1; f <= 5; ++f) {
        res.nonbase_record_count += tier_counts[f];
    }
    res.record_count += res.nonbase_record_count;

    res.eco_weights_binary.reserve(all_weights.size() * 2);
    res.acc_weights_binary.reserve(all_weights.size() * 2);
    for (const auto& w : all_weights) {
        std::int64_t eco_raw = (w.fastest_cost <= 0.0) ? 1 : static_cast<std::int64_t>(std::floor((708.0 * w.raw_len_m) / w.fastest_cost));
        std::uint16_t eco_u16 = static_cast<std::uint16_t>(std::clamp<std::int64_t>(eco_raw, 1, 32767));
        write_u16_le_vec(res.eco_weights_binary, eco_u16);

        int acc_raw = static_cast<int>(std::llround(std::clamp(w.acc_norm, 0.0, 1.0) * 65535.0));
        if (acc_raw <= 0) acc_raw = 1;
        write_u16_le_vec(res.acc_weights_binary, static_cast<std::uint16_t>(acc_raw));
    }

    // Write edge_placements.bin indexed by pre-merge road_idx for AcCompiler
    std::vector<EdgePlacement> pre_merge_placements(static_cast<std::size_t>(seg_count), EdgePlacement{0xFFFFFFFFu, 0, 0});
    for (int pre_ei = 0; pre_ei < seg_count; ++pre_ei) {
        int post_ei = (pre_ei < static_cast<int>(pre_to_post_ei.size())) ? pre_to_post_ei[pre_ei] : -1;
        if (post_ei >= 0 && post_ei < static_cast<int>(edge_placements.size())) {
            pre_merge_placements[pre_ei] = edge_placements[post_ei];
        }
    }
    std::filesystem::path placements_path = work_path / "edge_placements.bin";
    {
        std::ofstream pout(placements_path, std::ios::binary | std::ios::trunc);
        if (!pout) {
            throw std::runtime_error("Failed to open edge_placements.bin for writing");
        }
        pout.write(reinterpret_cast<const char*>(pre_merge_placements.data()),
                   static_cast<std::streamsize>(pre_merge_placements.size() * sizeof(EdgePlacement)));
    }
    res.placements_file = placements_path.string();
    return res;
}

} // namespace osm2sync
