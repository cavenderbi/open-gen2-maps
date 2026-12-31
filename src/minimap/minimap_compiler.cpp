#include "osm2sync/minimap_compiler.hpp"
#include "osm2sync/codec.hpp"
#include "osm2sync/tile_spiller.hpp"

#include <algorithm>
#include <array>
#include <atomic>
#include <bit>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <ctime>
#include <exception>
#include <filesystem>
#include <future>
#include <mutex>
#include <stdexcept>
#include <string>
#include <thread>
#include <unordered_map>
#include <utility>
#include <vector>

namespace osm2sync {
namespace {

constexpr std::array<int, 12> kPyramidLevels = {2, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14};
constexpr int kNumLevels = static_cast<int>(kPyramidLevels.size());
constexpr std::size_t kHeaderSize = 136;
constexpr std::size_t kNodeStride = 30;
constexpr int kResidentMaxDepth = 8;
constexpr std::int32_t kWorldSouth = -8505112;
constexpr std::int32_t kWorldWest = -18000000;
constexpr std::int32_t kWorldNorth = 8505112;
constexpr std::int32_t kWorldEast = 18000000;
constexpr std::uint64_t kMaxU32Offset = 0xfffffffeULL;
constexpr std::uint64_t kFat32MaxBytes = 0xffffffffULL;
// coord_count is a u16 (2 * point_count), so a single ring can hold at most 32767 points.
constexpr std::size_t kMaxRingPoints = 32767;

inline void append_u16_le(std::vector<std::uint8_t>& out, std::uint16_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xffu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xffu));
}

inline void append_u32_le(std::vector<std::uint8_t>& out, std::uint32_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xffu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xffu));
    out.push_back(static_cast<std::uint8_t>((v >> 16) & 0xffu));
    out.push_back(static_cast<std::uint8_t>((v >> 24) & 0xffu));
}

inline void append_i32_le(std::vector<std::uint8_t>& out, std::int32_t v) {
    append_u32_le(out, static_cast<std::uint32_t>(v));
}

inline void put_u16_le(std::uint8_t* dst, std::uint16_t v) {
    dst[0] = static_cast<std::uint8_t>(v & 0xffu);
    dst[1] = static_cast<std::uint8_t>((v >> 8) & 0xffu);
}

inline void put_i16_le(std::uint8_t* dst, std::int16_t v) {
    put_u16_le(dst, static_cast<std::uint16_t>(v));
}

inline void put_u64_le(std::uint8_t* dst, std::uint64_t v) {
    for (int i = 0; i < 8; ++i) {
        dst[i] = static_cast<std::uint8_t>((v >> (i * 8)) & 0xffu);
    }
}

inline void put_u32_le(std::uint8_t* dst, std::uint32_t v) {
    dst[0] = static_cast<std::uint8_t>(v & 0xffu);
    dst[1] = static_cast<std::uint8_t>((v >> 8) & 0xffu);
    dst[2] = static_cast<std::uint8_t>((v >> 16) & 0xffu);
    dst[3] = static_cast<std::uint8_t>((v >> 24) & 0xffu);
}

inline void put_i32_le(std::uint8_t* dst, std::int32_t v) {
    put_u32_le(dst, static_cast<std::uint32_t>(v));
}

char resolve_kind_char(const MinimapFeature& f) {
    if (f.kind == 0 || f.kind == 'A') return 'A';
    if (f.kind == 1) return (f.layer_type == 40) ? 'L' : 'R';
    if (f.kind == 'R') return 'R';
    if (f.kind == 'L') return 'L';
    return 'P';
}

int road_rank_from_style(std::uint8_t style) {
    switch (style) {
        case 0: return 5; // motorway
        case 1: return 4; // trunk
        case 2: return 5; // motorway_link / trunk_link
        case 3: return 3; // primary
        case 4: return 2; // secondary
        case 5: return 3; // primary_link / secondary_link / tertiary_link
        case 6: return 1; // tertiary / unclassified / residential / living_street
        case 8: return 1; // service
        default: return 1;
    }
}

double polyline_length_e5(const std::vector<FixedPoint>& pts) {
    if (pts.size() < 2) return 0.0;
    double total = 0.0;
    for (std::size_t i = 1; i < pts.size(); ++i) {
        double dlat = static_cast<double>(pts[i].lat_e5) - static_cast<double>(pts[i - 1].lat_e5);
        double dlon = static_cast<double>(pts[i].lon_e5) - static_cast<double>(pts[i - 1].lon_e5);
        total += std::hypot(dlat, dlon);
    }
    return total;
}

double ring_signed_area_e5(const std::vector<FixedPoint>& pts) {
    if (pts.size() < 3) return 0.0;
    double sum = 0.0;
    for (std::size_t i = 0; i < pts.size(); ++i) {
        const auto& a = pts[i];
        const auto& b = pts[(i + 1) % pts.size()];
        sum += static_cast<double>(a.lat_e5) * static_cast<double>(b.lon_e5) -
               static_cast<double>(b.lat_e5) * static_cast<double>(a.lon_e5);
    }
    return 0.5 * sum;
}

double polygon_area_e5(const MinimapFeature& f) {
    double area = std::abs(ring_signed_area_e5(f.points));
    for (const auto& hole : f.inner_rings) {
        area -= std::abs(ring_signed_area_e5(hole));
    }
    return std::max(0.0, area);
}

bool is_visible_at_level(
    const MinimapFeature& f,
    char kind_char,
    int level,
    double geom_len,
    double geom_area) {
    if (f.min_zoom > 0 && level > static_cast<int>(f.min_zoom)) {
        return false;
    }
    if (kind_char == 'R') {
        if (f.layer_type == 8) {
            return level <= 2;
        }
        int rank = road_rank_from_style(f.layer_type);
        if (level <= 4) return true;
        if (level <= 6) return rank >= 2 || geom_len >= 120.0;
        if (level <= 8) return rank >= 2;
        if (level <= 9) return rank >= 3;
        if (level <= 11) return rank >= 4;
        return rank >= 5;
    }
    if (kind_char == 'L') {
        return level <= 10;
    }
    if (kind_char == 'A') {
        if (f.layer_type == 177) {
            return level <= 2 && geom_area >= 10000.0;
        }
        if (f.layer_type == 93) {
            if (level <= 2) return true;
            if (level <= 4) return geom_area >= 1000.0;
            if (level <= 8) return geom_area >= 10000.0;
            return geom_area >= 5000000.0;
        }
        if (level <= 2) return geom_area >= 25000.0;
        if (level <= 8) return geom_area >= 50000.0;
        return geom_area >= 20000000.0;
    }
    if (kind_char == 'P') {
        return f.layer_type != 70 || level <= 8;
    }
    return false;
}

double simplification_tolerance_e5(int level) {
    if (level >= 12) return 500.0;
    if (level >= 10) return 200.0;
    if (level >= 8) return 75.0;
    if (level >= 6) return 25.0;
    if (level == 5) return 15.0;
    if (level == 4) return 7.0;
    return 3.0;
}

int tolerance_bucket(int level) {
    if (level >= 12) return 6;
    if (level >= 10) return 5;
    if (level >= 8) return 4;
    if (level >= 6) return 3;
    if (level == 5) return 2;
    if (level == 4) return 1;
    return 0;
}

void douglas_peucker(
    const std::vector<FixedPoint>& pts,
    std::size_t first,
    std::size_t last,
    double tol_sq,
    std::vector<std::uint8_t>& keep) {
    if (last <= first + 1) return;

    thread_local std::vector<std::pair<std::size_t, std::size_t>> stack;
    stack.clear();
    stack.emplace_back(first, last);

    while (!stack.empty()) {
        const auto [lo, hi] = stack.back();
        stack.pop_back();
        if (hi <= lo + 1) continue;

        const double ax = static_cast<double>(pts[lo].lat_e5);
        const double ay = static_cast<double>(pts[lo].lon_e5);
        const double dx = static_cast<double>(pts[hi].lat_e5) - ax;
        const double dy = static_cast<double>(pts[hi].lon_e5) - ay;
        const double len_sq = dx * dx + dy * dy;

        std::size_t max_idx = lo;
        bool exceeded = false;

        if (len_sq == 0.0) {
            double max_dist_sq = -1.0;
            for (std::size_t i = lo + 1; i < hi; ++i) {
                const double px = static_cast<double>(pts[i].lat_e5) - ax;
                const double py = static_cast<double>(pts[i].lon_e5) - ay;
                const double d_sq = px * px + py * py;
                if (d_sq > max_dist_sq) {
                    max_dist_sq = d_sq;
                    max_idx = i;
                }
            }
            exceeded = max_dist_sq > tol_sq;
        } else {
            double max_cross_sq = -1.0;
            for (std::size_t i = lo + 1; i < hi; ++i) {
                const double cross =
                    dy * (static_cast<double>(pts[i].lat_e5) - ax) -
                    dx * (static_cast<double>(pts[i].lon_e5) - ay);
                const double c_sq = cross * cross;
                if (c_sq > max_cross_sq) {
                    max_cross_sq = c_sq;
                    max_idx = i;
                }
            }
            exceeded = max_cross_sq > tol_sq * len_sq;
        }

        if (exceeded && max_idx > lo && max_idx < hi) {
            keep[max_idx] = 1;
            if (max_idx + 1 < hi) stack.emplace_back(max_idx, hi);
            if (lo + 1 < max_idx) stack.emplace_back(lo, max_idx);
        }
    }
}

std::vector<FixedPoint> dedupe_ring_or_line(const std::vector<FixedPoint>& coords, bool closed) {
    std::vector<FixedPoint> out;
    out.reserve(coords.size());
    for (const auto& c : coords) {
        if (out.empty() || out.back().lat_e5 != c.lat_e5 || out.back().lon_e5 != c.lon_e5) {
            out.push_back(c);
        }
    }
    if (closed && !out.empty()) {
        if (out.back().lat_e5 != out.front().lat_e5 || out.back().lon_e5 != out.front().lon_e5) {
            out.push_back(out.front());
        }
    }
    return out;
}

std::vector<FixedPoint> simplify_coords_preserving_bounds(
    const std::vector<FixedPoint>& coords,
    double tol,
    bool closed) {
    const std::size_t n = coords.size();
    if (n <= (closed ? 4u : 2u)) {
        return dedupe_ring_or_line(coords, closed);
    }

    std::size_t min_lat_idx = 0, max_lat_idx = 0, min_lon_idx = 0, max_lon_idx = 0;
    for (std::size_t i = 1; i < n; ++i) {
        if (coords[i].lat_e5 < coords[min_lat_idx].lat_e5) min_lat_idx = i;
        if (coords[i].lat_e5 > coords[max_lat_idx].lat_e5) max_lat_idx = i;
        if (coords[i].lon_e5 < coords[min_lon_idx].lon_e5) min_lon_idx = i;
        if (coords[i].lon_e5 > coords[max_lon_idx].lon_e5) max_lon_idx = i;
    }

    std::array<std::size_t, 6> pinned = {0, n - 1, min_lat_idx, max_lat_idx, min_lon_idx, max_lon_idx};
    std::sort(pinned.begin(), pinned.end());
    auto pinned_end = std::unique(pinned.begin(), pinned.end());

    thread_local std::vector<std::uint8_t> keep;
    keep.assign(n, 0);
    const double tol_sq = tol * tol;

    std::size_t prev = 0;
    bool has_prev = false;
    for (auto it = pinned.begin(); it != pinned_end; ++it) {
        const std::size_t idx = *it;
        keep[idx] = 1;
        if (has_prev && idx > prev + 1) {
            douglas_peucker(coords, prev, idx, tol_sq, keep);
        }
        prev = idx;
        has_prev = true;
    }

    std::vector<FixedPoint> out;
    out.reserve(n);
    for (std::size_t i = 0; i < n; ++i) {
        if (keep[i]) {
            const auto& c = coords[i];
            if (out.empty() || out.back().lat_e5 != c.lat_e5 || out.back().lon_e5 != c.lon_e5) {
                out.push_back(c);
            }
        }
    }
    if (closed && !out.empty()) {
        if (out.back().lat_e5 != out.front().lat_e5 || out.back().lon_e5 != out.front().lon_e5) {
            out.push_back(out.front());
        }
    }
    return out;
}

std::vector<FixedPoint> simplify_coords_within_limit(
    const std::vector<FixedPoint>& coords,
    double tol,
    bool closed) {
    double cur_tol = tol;
    std::vector<FixedPoint> out = simplify_coords_preserving_bounds(coords, cur_tol, closed);
    for (int attempt = 0; attempt < 32 && out.size() > kMaxRingPoints; ++attempt) {
        cur_tol = std::max(cur_tol * 2.0, 1.0);
        out = simplify_coords_preserving_bounds(coords, cur_tol, closed);
    }
    return out;
}

struct SimplifiedGeometry {
    std::vector<FixedPoint> points;
    std::vector<std::vector<FixedPoint>> inner_rings;
    std::int32_t min_lat = 0;
    std::int32_t min_lon = 0;
    std::int32_t max_lat = 0;
    std::int32_t max_lon = 0;
    bool valid = false;
};

SimplifiedGeometry simplify_feature_for_level(const MinimapFeature& f, char kind_char, int level) {
    SimplifiedGeometry res;
    if (f.points.empty()) {
        return res;
    }
    double tol = simplification_tolerance_e5(level);
    if (kind_char == 'P') {
        res.points.push_back(f.points.front());
    } else if (kind_char == 'R' || kind_char == 'L') {
        if (f.points.size() < 2) return res;
        res.points = simplify_coords_within_limit(f.points, tol, false);
        if (res.points.size() < 2) {
            res.points = dedupe_ring_or_line(f.points, false);
            if (res.points.size() < 2) {
                res.points = f.points;
            }
        }
    } else { // 'A'
        if (f.points.size() < 3) return res;
        res.points = simplify_coords_within_limit(f.points, tol, true);
        if (res.points.size() < 4) {
            res.points = dedupe_ring_or_line(f.points, true);
            if (res.points.size() < 4) {
                return res;
            }
        }
        for (const auto& hole : f.inner_rings) {
            if (hole.size() < 3) continue;
            auto simp_hole = simplify_coords_within_limit(hole, tol, true);
            if (simp_hole.size() >= 4) {
                res.inner_rings.push_back(std::move(simp_hole));
            }
        }
    }

    res.min_lat = res.points.front().lat_e5;
    res.max_lat = res.points.front().lat_e5;
    res.min_lon = res.points.front().lon_e5;
    res.max_lon = res.points.front().lon_e5;
    for (const auto& p : res.points) {
        res.min_lat = std::min(res.min_lat, p.lat_e5);
        res.max_lat = std::max(res.max_lat, p.lat_e5);
        res.min_lon = std::min(res.min_lon, p.lon_e5);
        res.max_lon = std::max(res.max_lon, p.lon_e5);
    }
    res.valid = true;
    return res;
}

void append_delta_nibbles(std::int32_t delta, std::vector<std::uint8_t>& nibbles) {
    std::uint64_t mag = (delta < 0)
        ? static_cast<std::uint64_t>(-static_cast<std::int64_t>(delta))
        : static_cast<std::uint64_t>(delta);
    int width = (mag == 0) ? 0 : ((64 - std::countl_zero(mag) + 3) >> 2);
    std::uint8_t desc = static_cast<std::uint8_t>(width | (delta < 0 ? 8 : 0));
    nibbles.push_back(desc);
    for (int i = 0; i < width; ++i) {
        nibbles.push_back(static_cast<std::uint8_t>((mag >> (4 * i)) & 0x0fu));
    }
}

void encode_coord_ring(
    const std::vector<FixedPoint>& coords,
    std::int32_t origin_lat,
    std::int32_t origin_lon,
    std::vector<std::uint8_t>& out) {
    if (coords.size() > kMaxRingPoints) {
        throw std::runtime_error(
            "Minimap ring point count exceeds u16 coord_count limit: " +
            std::to_string(coords.size()));
    }
    std::vector<std::uint8_t> nibbles;
    nibbles.reserve(coords.size() * 6);
    std::int32_t prev_lat = origin_lat;
    std::int32_t prev_lon = origin_lon;
    for (const auto& c : coords) {
        append_delta_nibbles(c.lat_e5 - prev_lat, nibbles);
        append_delta_nibbles(c.lon_e5 - prev_lon, nibbles);
        prev_lat = c.lat_e5;
        prev_lon = c.lon_e5;
    }
    const std::uint16_t coord_count = static_cast<std::uint16_t>(coords.size() * 2);
    append_u16_le(out, coord_count);
    for (std::size_t i = 0; i < nibbles.size(); i += 2) {
        std::uint8_t hi = nibbles[i] & 0x0fu;
        std::uint8_t lo = (i + 1 < nibbles.size()) ? (nibbles[i + 1] & 0x0fu) : 0u;
        out.push_back(static_cast<std::uint8_t>((hi << 4) | lo));
    }
}

std::size_t utf16_len_and_truncate_utf8(const std::string& s, std::size_t max_units, std::string& out) {
    out.clear();
    std::size_t units = 0;
    std::size_t i = 0;
    while (i < s.size()) {
        std::uint8_t c = static_cast<std::uint8_t>(s[i]);
        std::size_t char_bytes = 1;
        std::size_t char_units = 1;
        if ((c & 0x80u) == 0) {
            char_bytes = 1;
            char_units = 1;
        } else if ((c & 0xe0u) == 0xc0u && i + 1 < s.size()) {
            char_bytes = 2;
            char_units = 1;
        } else if ((c & 0xf0u) == 0xe0u && i + 2 < s.size()) {
            char_bytes = 3;
            char_units = 1;
        } else if ((c & 0xf8u) == 0xf0u && i + 3 < s.size()) {
            char_bytes = 4;
            char_units = 2;
        }
        if (units + char_units > max_units) {
            break;
        }
        out.append(s, i, char_bytes);
        units += char_units;
        i += char_bytes;
    }
    return units;
}

void append_text_attr(
    std::uint8_t attr_type,
    const std::string& text,
    std::vector<std::uint8_t>& decls,
    std::vector<std::uint8_t>& payload,
    int& attr_count) {
    std::string truncated;
    std::size_t utf16_len = utf16_len_and_truncate_utf8(text, 255, truncated);
    decls.push_back(attr_type);
    decls.push_back(static_cast<std::uint8_t>(utf16_len & 0xffu));
    payload.insert(payload.end(), truncated.begin(), truncated.end());
    ++attr_count;
}

std::vector<std::uint8_t> encode_section_record(
    char kind_char,
    std::uint8_t style,
    const std::string& name,
    int road_rank,
    const SimplifiedGeometry& geom) {
    std::vector<std::uint8_t> decls;
    std::vector<std::uint8_t> payload;
    int attr_count = 0;

    if (!name.empty()) {
        std::string tagged = (kind_char == 'R') ? (name + ":ENG") : name;
        append_text_attr(0, tagged, decls, payload, attr_count);
        if (kind_char == 'R') {
            append_text_attr(4, tagged, decls, payload, attr_count);
        }
    }
    if (kind_char == 'R') {
        append_text_attr(3, std::to_string(road_rank) + "3", decls, payload, attr_count);
        append_text_attr(2, "US", decls, payload, attr_count);
    } else if (kind_char == 'P') {
        append_text_attr(2, "US", decls, payload, attr_count);
    }

    const std::uint16_t meta_len = static_cast<std::uint16_t>(3 + decls.size() + payload.size());
    std::vector<std::uint8_t> out;
    out.reserve(2 + meta_len + geom.points.size() * 4);
    append_u16_le(out, meta_len);
    out.push_back(static_cast<std::uint8_t>(kind_char));
    out.push_back(style);
    out.push_back(static_cast<std::uint8_t>(attr_count & 0xff));
    out.insert(out.end(), decls.begin(), decls.end());
    out.insert(out.end(), payload.begin(), payload.end());

    if (kind_char == 'R' || kind_char == 'L') {
        encode_coord_ring(geom.points, geom.min_lat, geom.min_lon, out);
    } else if (kind_char == 'A') {
        encode_coord_ring(geom.points, geom.min_lat, geom.min_lon, out);
        for (const auto& hole : geom.inner_rings) {
            encode_coord_ring(hole, geom.min_lat, geom.min_lon, out);
        }
    }
    return out;
}

struct ScratchSectionEntry {
    std::int32_t min_lat = 0;
    std::int32_t min_lon = 0;
    std::int32_t max_lat = 0;
    std::int32_t max_lon = 0;
    std::uint64_t scratch_offset = 0;
    std::uint32_t scratch_length = 0;
    std::uint8_t priority_bucket = 5;
    float geom_length = 0.0f;
};

struct BestNamedRoad {
    int rank = 0;
    double length = 0.0;
    std::uint64_t source_idx = 0;
};

struct QuadNode {
    std::int32_t south = 0;
    std::int32_t west = 0;
    std::int32_t north = 0;
    std::int32_t east = 0;
    int depth = 0;
    std::vector<std::uint32_t> item_indices;
    std::vector<std::uint32_t> children;
    std::uint32_t index = 0;
    std::uint32_t lazy_subtree_count = 0;
    std::int64_t leaf_offset = -1;
    std::uint32_t leaf_span = 0;
};

std::vector<std::uint32_t> build_priority_order(const std::vector<ScratchSectionEntry>& entries) {
    const std::size_t n = entries.size();
    std::array<std::size_t, 6> bucket_counts{};
    for (const auto& e : entries) {
        std::size_t b = std::min<std::size_t>(5, e.priority_bucket);
        ++bucket_counts[b];
    }
    std::array<std::size_t, 6> bucket_pos{};
    std::size_t cursor = 0;
    for (std::size_t b = 0; b < 6; ++b) {
        bucket_pos[b] = cursor;
        cursor += bucket_counts[b];
    }
    std::vector<std::uint32_t> order(n);
    for (std::uint32_t i = 0; i < static_cast<std::uint32_t>(n); ++i) {
        std::size_t b = std::min<std::size_t>(5, entries[i].priority_bucket);
        order[bucket_pos[b]++] = i;
    }
    std::size_t start = 0;
    for (std::size_t b = 0; b < 6; ++b) {
        std::size_t end = start + bucket_counts[b];
        if (end - start > 1) {
            std::stable_sort(
                order.begin() + static_cast<std::ptrdiff_t>(start),
                order.begin() + static_cast<std::ptrdiff_t>(end),
                [&](std::uint32_t lhs, std::uint32_t rhs) {
                    return entries[lhs].geom_length > entries[rhs].geom_length;
                });
        }
        start = end;
    }
    return order;
}

std::uint32_t split_cell(
    const std::vector<ScratchSectionEntry>& entries,
    std::vector<QuadNode>& pool,
    std::int32_t south,
    std::int32_t west,
    std::int32_t north,
    std::int32_t east,
    int depth,
    int leaf_target,
    int max_depth,
    std::vector<std::uint32_t> candidates) {
    if (static_cast<int>(candidates.size()) <= leaf_target || depth >= max_depth ||
        (north - south) <= 1 || (east - west) <= 1) {
        std::uint32_t node_id = static_cast<std::uint32_t>(pool.size());
        QuadNode leaf;
        leaf.depth = depth;
        if (candidates.empty()) {
            leaf.south = south;
            leaf.west = west;
            leaf.north = north;
            leaf.east = east;
        } else {
            std::int32_t s = north, w = east, n = south, e = west;
            for (std::uint32_t idx : candidates) {
                s = std::min(s, entries[idx].min_lat);
                w = std::min(w, entries[idx].min_lon);
                n = std::max(n, entries[idx].max_lat);
                e = std::max(e, entries[idx].max_lon);
            }
            leaf.south = s;
            leaf.west = w;
            leaf.north = n;
            leaf.east = e;
            leaf.item_indices = std::move(candidates);
        }
        pool.push_back(std::move(leaf));
        return node_id;
    }

    const std::int32_t mid_lat = static_cast<std::int32_t>(
        (static_cast<std::int64_t>(south) + static_cast<std::int64_t>(north)) / 2);
    const std::int32_t mid_lon = static_cast<std::int32_t>(
        (static_cast<std::int64_t>(west) + static_cast<std::int64_t>(east)) / 2);

    const std::int32_t boxes[4][4] = {
        {south, west, mid_lat, mid_lon},
        {south, mid_lon, mid_lat, east},
        {mid_lat, west, north, mid_lon},
        {mid_lat, mid_lon, north, east},
    };

    std::array<std::vector<std::uint32_t>, 4> buckets;
    for (std::uint32_t idx : candidates) {
        double c_lat = (static_cast<double>(entries[idx].min_lat) +
                        static_cast<double>(entries[idx].max_lat)) * 0.5;
        double c_lon = (static_cast<double>(entries[idx].min_lon) +
                        static_cast<double>(entries[idx].max_lon)) * 0.5;
        int quad = (c_lat >= mid_lat ? 2 : 0) | (c_lon >= mid_lon ? 1 : 0);
        buckets[quad].push_back(idx);
    }

    std::vector<std::uint32_t> child_ids;
    child_ids.reserve(4);
    for (int q = 0; q < 4; ++q) {
        if (!buckets[q].empty()) {
            child_ids.push_back(split_cell(
                entries, pool,
                boxes[q][0], boxes[q][1], boxes[q][2], boxes[q][3],
                depth + 1, leaf_target, max_depth, std::move(buckets[q])));
        }
    }

    if (child_ids.empty()) {
        std::uint32_t node_id = static_cast<std::uint32_t>(pool.size());
        QuadNode leaf;
        leaf.south = south;
        leaf.west = west;
        leaf.north = north;
        leaf.east = east;
        leaf.depth = depth;
        leaf.item_indices = std::move(candidates);
        pool.push_back(std::move(leaf));
        return node_id;
    }

    std::int32_t s = INT32_MAX, w = INT32_MAX, n = INT32_MIN, e = INT32_MIN;
    for (std::uint32_t cid : child_ids) {
        s = std::min(s, pool[cid].south);
        w = std::min(w, pool[cid].west);
        n = std::max(n, pool[cid].north);
        e = std::max(e, pool[cid].east);
    }
    std::uint32_t node_id = static_cast<std::uint32_t>(pool.size());
    QuadNode branch;
    branch.south = s;
    branch.west = w;
    branch.north = n;
    branch.east = e;
    branch.depth = depth;
    branch.children = std::move(child_ids);
    pool.push_back(std::move(branch));
    return node_id;
}

std::string current_iso_timestamp() {
    auto now = std::chrono::system_clock::now();
    auto ms = std::chrono::duration_cast<std::chrono::milliseconds>(now.time_since_epoch()) % 1000;
    std::time_t t = std::chrono::system_clock::to_time_t(now);
    std::tm utc_tm{};
    gmtime_r(&t, &utc_tm);
    char buf[64];
    std::snprintf(
        buf, sizeof(buf),
        "%04d-%02d-%02dT%02d:%02d:%02d.%03u",
        utc_tm.tm_year + 1900, utc_tm.tm_mon + 1, utc_tm.tm_mday,
        utc_tm.tm_hour, utc_tm.tm_min, utc_tm.tm_sec,
        static_cast<unsigned>(ms.count() < 0 ? 0 : ms.count()));
    return std::string(buf).substr(0, 23);
}

struct FileGuard {
    std::FILE* fp = nullptr;
    ~FileGuard() {
        if (fp) std::fclose(fp);
    }
    void close() {
        if (fp) {
            std::fclose(fp);
            fp = nullptr;
        }
    }
};

void build_mmd_from_scratch(
    std::vector<ScratchSectionEntry>& entries,
    const std::filesystem::path& scratch_path,
    std::uint64_t scratch_bytes,
    const std::filesystem::path& out_path,
    int level,
    int leaf_target,
    int max_depth,
    const std::string& timestamp) {
    std::vector<std::uint32_t> ordered = build_priority_order(entries);
    std::vector<QuadNode> pool;
    pool.reserve(std::max<std::size_t>(1, entries.size() / std::max(1, leaf_target) * 2));
    std::uint32_t root_id = 0;
    if (ordered.empty()) {
        QuadNode empty_root;
        empty_root.south = kWorldSouth;
        empty_root.west = kWorldWest;
        empty_root.north = kWorldNorth;
        empty_root.east = kWorldEast;
        empty_root.depth = 0;
        pool.push_back(std::move(empty_root));
    } else {
        root_id = split_cell(
            entries, pool,
            kWorldSouth, kWorldWest, kWorldNorth, kWorldEast,
            0, leaf_target, max_depth, std::move(ordered));
    }

    std::vector<std::uint32_t> bfs_nodes;
    bfs_nodes.reserve(pool.size());
    bfs_nodes.push_back(root_id);
    for (std::size_t i = 0; i < bfs_nodes.size(); ++i) {
        const QuadNode& cur = pool[bfs_nodes[i]];
        if (cur.depth < kResidentMaxDepth && !cur.children.empty()) {
            bfs_nodes.insert(bfs_nodes.end(), cur.children.begin(), cur.children.end());
        }
    }
    const std::uint32_t resident_nodes = static_cast<std::uint32_t>(bfs_nodes.size());
    for (std::uint32_t i = 0; i < resident_nodes; ++i) {
        std::uint32_t branch_id = bfs_nodes[i];
        if (pool[branch_id].depth == kResidentMaxDepth && !pool[branch_id].children.empty()) {
            std::size_t sub_start = bfs_nodes.size();
            bfs_nodes.insert(
                bfs_nodes.end(),
                pool[branch_id].children.begin(),
                pool[branch_id].children.end());
            for (std::size_t j = sub_start; j < bfs_nodes.size(); ++j) {
                const QuadNode& desc = pool[bfs_nodes[j]];
                if (!desc.children.empty()) {
                    bfs_nodes.insert(bfs_nodes.end(), desc.children.begin(), desc.children.end());
                }
            }
            pool[branch_id].lazy_subtree_count = static_cast<std::uint32_t>(bfs_nodes.size() - sub_start);
        }
    }
    for (std::size_t i = 0; i < bfs_nodes.size(); ++i) {
        pool[bfs_nodes[i]].index = static_cast<std::uint32_t>(i);
    }

    const std::uint32_t total_nodes = static_cast<std::uint32_t>(bfs_nodes.size());
    std::uint64_t est_payload_bytes = 0;
    for (std::uint32_t nid : bfs_nodes) {
        const QuadNode& node = pool[nid];
        if (!node.children.empty() || node.item_indices.empty()) continue;
        est_payload_bytes += 2u + static_cast<std::uint64_t>(node.item_indices.size()) * 20u;
        for (std::uint32_t idx : node.item_indices) {
            est_payload_bytes += entries[idx].scratch_length;
        }
    }
    const bool use_v2 = (est_payload_bytes > kMaxU32Offset) ||
        (static_cast<std::uint64_t>(kHeaderSize) + static_cast<std::uint64_t>(total_nodes) * 30u + est_payload_bytes > kFat32MaxBytes);
    const std::size_t node_stride = use_v2 ? 34u : 30u;
    const std::uint64_t payload_origin =
        static_cast<std::uint64_t>(kHeaderSize) + static_cast<std::uint64_t>(total_nodes) * node_stride;

    FileGuard scratch_in;
    if (scratch_bytes > 0) {
        scratch_in.fp = std::fopen(scratch_path.c_str(), "rb");
        if (!scratch_in.fp) {
            throw std::runtime_error("Failed to open minimap scratch file: " + scratch_path.string());
        }
    }

    FileGuard out_file;
    out_file.fp = std::fopen(out_path.c_str(), "wb+");
    if (!out_file.fp) {
        throw std::runtime_error("Failed to open minimap output file: " + out_path.string());
    }

    std::uint8_t header[kHeaderSize]{};
    const char* magic = use_v2 ? "Mini Map Data Engine0.92" : "Mini Map Data Engine0.91";
    std::memcpy(header, magic, 24);
    std::size_t ts_len = std::min<std::size_t>(23, timestamp.size());
    std::memcpy(header + 100, timestamp.data(), ts_len);
    put_u16_le(header + 124, 9);
    put_u16_le(header + 126, static_cast<std::uint16_t>(level == 2 ? 3 : level));
    put_u32_le(header + 128, total_nodes);
    put_u32_le(header + 132, resident_nodes);
    if (std::fwrite(header, 1, kHeaderSize, out_file.fp) != kHeaderSize) {
        throw std::runtime_error("Failed writing minimap header: " + out_path.string());
    }

    std::uint8_t node_buf[34];
    for (std::uint32_t nid : bfs_nodes) {
        const QuadNode& n = pool[nid];
        if (!n.children.empty()) {
            put_u32_le(node_buf + 0, pool[n.children.front()].index);
            put_i16_le(node_buf + 4, static_cast<std::int16_t>(n.children.size()));
        } else {
            put_u32_le(node_buf + 0, 0);
            put_i16_le(node_buf + 4, 0);
        }
        if (use_v2) {
            put_u64_le(node_buf + 6, 0xffffffffffffffffULL);
            put_i32_le(node_buf + 14, n.south);
            put_i32_le(node_buf + 18, n.west);
            put_i32_le(node_buf + 22, n.north);
            put_i32_le(node_buf + 26, n.east);
            put_u32_le(node_buf + 30, n.lazy_subtree_count);
        } else {
            put_u32_le(node_buf + 6, 0xffffffffu);
            put_i32_le(node_buf + 10, n.south);
            put_i32_le(node_buf + 14, n.west);
            put_i32_le(node_buf + 18, n.north);
            put_i32_le(node_buf + 22, n.east);
            put_u32_le(node_buf + 26, n.lazy_subtree_count);
        }
        if (std::fwrite(node_buf, 1, node_stride, out_file.fp) != node_stride) {
            throw std::runtime_error("Failed writing minimap directory node");
        }
    }

    std::uint64_t cur_pos = payload_origin;
    std::vector<std::uint8_t> copy_buf(65536);
    std::vector<std::uint8_t> leaf_hdr;
    for (std::uint32_t nid : bfs_nodes) {
        QuadNode& node = pool[nid];
        if (!node.children.empty() || node.item_indices.empty()) {
            continue;
        }
        const std::uint64_t rel_offset = cur_pos - payload_origin;
        if (!use_v2 && rel_offset > kMaxU32Offset) {
            throw std::runtime_error(
                "Minimap level " + std::to_string(level) +
                " payload offset exceeds v0.91 u32 limit: " + std::to_string(rel_offset));
        }

        const std::uint16_t count = static_cast<std::uint16_t>(node.item_indices.size());
        const std::size_t desc_base = 2 + static_cast<std::size_t>(count) * 20;
        leaf_hdr.clear();
        leaf_hdr.reserve(desc_base);
        append_u16_le(leaf_hdr, count);
        std::uint64_t rel_off = desc_base;
        for (std::uint32_t idx : node.item_indices) {
            const auto& e = entries[idx];
            append_u32_le(leaf_hdr, static_cast<std::uint32_t>(rel_off));
            append_i32_le(leaf_hdr, e.min_lat);
            append_i32_le(leaf_hdr, e.min_lon);
            append_i32_le(leaf_hdr, e.max_lat);
            append_i32_le(leaf_hdr, e.max_lon);
            rel_off += e.scratch_length;
        }
        if (std::fwrite(leaf_hdr.data(), 1, leaf_hdr.size(), out_file.fp) != leaf_hdr.size()) {
            throw std::runtime_error("Failed writing minimap leaf envelope header");
        }

        for (std::uint32_t idx : node.item_indices) {
            const auto& e = entries[idx];
            if (fseeko(scratch_in.fp, static_cast<off_t>(e.scratch_offset), SEEK_SET) != 0) {
                throw std::runtime_error("Failed seeking minimap scratch record");
            }
            std::uint32_t remaining = e.scratch_length;
            while (remaining > 0) {
                std::size_t want = std::min<std::size_t>(remaining, copy_buf.size());
                std::size_t got = std::fread(copy_buf.data(), 1, want, scratch_in.fp);
                if (got == 0) {
                    throw std::runtime_error("Unexpected EOF reading minimap scratch record");
                }
                if (std::fwrite(copy_buf.data(), 1, got, out_file.fp) != got) {
                    throw std::runtime_error("Failed writing minimap leaf section");
                }
                remaining -= static_cast<std::uint32_t>(got);
            }
        }

        cur_pos += rel_off;
        if (!use_v2 && cur_pos > kFat32MaxBytes) {
            throw std::runtime_error(
                "Minimap level " + std::to_string(level) +
                " file exceeds FAT32 4 GiB limit: " + std::to_string(cur_pos));
        }
        node.leaf_offset = static_cast<std::int64_t>(rel_offset);
        node.leaf_span = static_cast<std::uint32_t>(rel_off);
        std::vector<std::uint32_t>().swap(node.item_indices);
    }

    for (std::uint32_t nid : bfs_nodes) {
        const QuadNode& node = pool[nid];
        if (node.leaf_offset >= 0) {
            const std::uint64_t entry_base =
                static_cast<std::uint64_t>(kHeaderSize) + static_cast<std::uint64_t>(node.index) * node_stride;
            if (use_v2) {
                std::uint8_t u64_buf[8];
                put_u64_le(u64_buf, static_cast<std::uint64_t>(node.leaf_offset));
                if (fseeko(out_file.fp, static_cast<off_t>(entry_base + 6), SEEK_SET) != 0 ||
                    std::fwrite(u64_buf, 1, 8, out_file.fp) != 8) {
                    throw std::runtime_error("Failed patching minimap v0.92 leaf offset");
                }
                std::uint8_t u32_buf[4];
                put_u32_le(u32_buf, node.leaf_span);
                if (fseeko(out_file.fp, static_cast<off_t>(entry_base + 30), SEEK_SET) != 0 ||
                    std::fwrite(u32_buf, 1, 4, out_file.fp) != 4) {
                    throw std::runtime_error("Failed patching minimap v0.92 leaf span");
                }
            } else {
                std::uint8_t u32_buf[4];
                put_u32_le(u32_buf, static_cast<std::uint32_t>(node.leaf_offset));
                if (fseeko(out_file.fp, static_cast<off_t>(entry_base + 6), SEEK_SET) != 0 ||
                    std::fwrite(u32_buf, 1, 4, out_file.fp) != 4) {
                    throw std::runtime_error("Failed patching minimap leaf offset");
                }
                put_u32_le(u32_buf, node.leaf_span);
                if (fseeko(out_file.fp, static_cast<off_t>(entry_base + 26), SEEK_SET) != 0 ||
                    std::fwrite(u32_buf, 1, 4, out_file.fp) != 4) {
                    throw std::runtime_error("Failed patching minimap leaf span");
                }
            }
        }
    }

    if (std::fflush(out_file.fp) != 0) {
        throw std::runtime_error("Failed flushing minimap output file: " + out_path.string());
    }
    out_file.close();
}

} // namespace

void MinimapCompiler::compile_all_levels(
    const OsmReader::Result& osm_data,
    const std::string& minimap_dir,
    int leaf_target,
    int max_depth,
    int threads) {
    namespace fs = std::filesystem;
    const fs::path out_dir(minimap_dir);
    fs::create_directories(out_dir);

    const std::string timestamp = current_iso_timestamp();
    const int num_buckets = std::max(0, osm_data.summary.num_buckets);

    std::array<fs::path, kNumLevels> out_paths;
    std::array<fs::path, kNumLevels> scratch_paths;
    std::array<std::vector<ScratchSectionEntry>, kNumLevels> tables;
    std::array<std::uint64_t, kNumLevels> scratch_bytes{};

    for (int li = 0; li < kNumLevels; ++li) {
        int lvl = kPyramidLevels[li];
        out_paths[li] = out_dir / ("D1_L" + std::to_string(lvl) + "_0.mmd");
        scratch_paths[li] = out_dir / (".mmd-lvl" + std::to_string(lvl) + ".tmp");
    }

    struct ScratchCleanup {
        std::array<fs::path, kNumLevels>& paths;
        ~ScratchCleanup() {
            std::error_code ec;
            for (const auto& p : paths) {
                if (!p.empty()) fs::remove(p, ec);
            }
        }
    } cleanup{scratch_paths};

    // Pass 1: stream buckets to find winning named road per level.
    std::array<std::unordered_map<std::string, BestNamedRoad>, kNumLevels> best_road_by_level;
    {
        std::uint64_t global_idx = 0;
        std::vector<MinimapFeature> features;
        for (int b = 0; b < num_buckets; ++b) {
            features.clear();
            const std::string bpath = osm_data.minimap_bucket_path(b);
            if (!TileSpillReader::read_minimap(bpath, features)) {
                continue;
            }
            for (const auto& f : features) {
                const std::uint64_t idx = global_idx++;
                const char kind_char = resolve_kind_char(f);
                if (kind_char == 'R' && !f.name.empty()) {
                    const double len = polyline_length_e5(f.points);
                    const int rank = road_rank_from_style(f.layer_type);
                    for (int li = 0; li < kNumLevels; ++li) {
                        if (!is_visible_at_level(f, kind_char, kPyramidLevels[li], len, 0.0)) {
                            continue;
                        }
                        auto& map = best_road_by_level[li];
                        auto it = map.find(f.name);
                        if (it == map.end() || rank > it->second.rank ||
                            (rank == it->second.rank && len > it->second.length)) {
                            map[f.name] = BestNamedRoad{rank, len, idx};
                        }
                    }
                }
            }
        }
    }

    // Pass 2: stream buckets again, simplify and encode into per-level scratch files.
    {
        std::array<FileGuard, kNumLevels> scratch_out;
        for (int li = 0; li < kNumLevels; ++li) {
            scratch_out[li].fp = std::fopen(scratch_paths[li].c_str(), "wb");
            if (!scratch_out[li].fp) {
                throw std::runtime_error(
                    "Failed to create minimap scratch file: " + scratch_paths[li].string());
            }
        }

        std::uint64_t global_idx = 0;
        std::vector<MinimapFeature> features;
        std::array<SimplifiedGeometry, 7> simp_by_tol;
        std::array<bool, 7> has_named{};
        std::array<bool, 7> has_unnamed{};
        std::array<std::vector<std::uint8_t>, 7> named_bytes_by_tol;
        std::array<std::vector<std::uint8_t>, 7> unnamed_bytes_by_tol;

        for (int b = 0; b < num_buckets; ++b) {
            features.clear();
            const std::string bpath = osm_data.minimap_bucket_path(b);
            if (!TileSpillReader::read_minimap(bpath, features)) {
                continue;
            }
            for (const auto& f : features) {
                const std::uint64_t idx = global_idx++;
                const char kind_char = resolve_kind_char(f);
                const double len = (kind_char == 'R') ? polyline_length_e5(f.points) : 0.0;
                const double area = (kind_char == 'A') ? polygon_area_e5(f) : 0.0;
                const int rank = (kind_char == 'R') ? road_rank_from_style(f.layer_type) : 0;
                const std::uint8_t bucket = (kind_char == 'R')
                    ? static_cast<std::uint8_t>(std::clamp(5 - rank, 0, 4))
                    : static_cast<std::uint8_t>(5);

                for (int tb = 0; tb < 7; ++tb) {
                    simp_by_tol[tb].valid = false;
                    has_named[tb] = false;
                    has_unnamed[tb] = false;
                }

                for (int li = 0; li < kNumLevels; ++li) {
                    const int level = kPyramidLevels[li];
                    if (!is_visible_at_level(f, kind_char, level, len, area)) {
                        continue;
                    }
                    bool keep_name = !f.name.empty();
                    if (kind_char == 'R' && keep_name) {
                        auto it = best_road_by_level[li].find(f.name);
                        if (len < 20.0 || it == best_road_by_level[li].end() || it->second.source_idx != idx) {
                            keep_name = false;
                        }
                    }

                    const int tb = tolerance_bucket(level);
                    if (!simp_by_tol[tb].valid) {
                        simp_by_tol[tb] = simplify_feature_for_level(f, kind_char, level);
                        if (!simp_by_tol[tb].valid) {
                            continue;
                        }
                    }

                    auto& encoded = keep_name ? named_bytes_by_tol[tb] : unnamed_bytes_by_tol[tb];
                    bool& encoded_ready = keep_name ? has_named[tb] : has_unnamed[tb];
                    if (!encoded_ready) {
                        const std::string empty_name;
                        const std::string& eff_name = keep_name ? f.name : empty_name;
                        encoded = encode_section_record(
                            kind_char, f.layer_type, eff_name, rank, simp_by_tol[tb]);
                        encoded_ready = true;
                    }

                    if (std::fwrite(encoded.data(), 1, encoded.size(), scratch_out[li].fp) != encoded.size()) {
                        throw std::runtime_error("Failed writing minimap scratch section");
                    }
                    tables[li].push_back(ScratchSectionEntry{
                        simp_by_tol[tb].min_lat,
                        simp_by_tol[tb].min_lon,
                        simp_by_tol[tb].max_lat,
                        simp_by_tol[tb].max_lon,
                        scratch_bytes[li],
                        static_cast<std::uint32_t>(encoded.size()),
                        bucket,
                        static_cast<float>(len),
                    });
                    scratch_bytes[li] += encoded.size();
                }
            }
        }

        for (int li = 0; li < kNumLevels; ++li) {
            if (std::fflush(scratch_out[li].fp) != 0) {
                throw std::runtime_error("Failed flushing minimap scratch file");
            }
            scratch_out[li].close();
        }
    }

    // Free Pass 1 maps before building quadtrees.
    for (auto& m : best_road_by_level) {
        m.clear();
    }

    // Build all 12 .mmd levels using a bounded worker pool (up to `threads` workers).
    const int worker_count = std::clamp(threads, 1, kNumLevels);
    std::atomic<int> next_level{0};
    std::mutex err_mtx;
    std::exception_ptr first_err;

    auto worker = [&]() {
        while (true) {
            int li = next_level.fetch_add(1, std::memory_order_relaxed);
            if (li >= kNumLevels) break;
            try {
                build_mmd_from_scratch(
                    tables[li],
                    scratch_paths[li],
                    scratch_bytes[li],
                    out_paths[li],
                    kPyramidLevels[li],
                    leaf_target,
                    max_depth,
                    timestamp);
                std::vector<ScratchSectionEntry>().swap(tables[li]);
                std::error_code ec;
                fs::remove(scratch_paths[li], ec);
            } catch (...) {
                std::lock_guard<std::mutex> lk(err_mtx);
                if (!first_err) {
                    first_err = std::current_exception();
                }
            }
        }
    };

    std::vector<std::thread> pool;
    pool.reserve(static_cast<std::size_t>(worker_count));
    for (int w = 0; w < worker_count; ++w) {
        pool.emplace_back(worker);
    }
    for (auto& t : pool) {
        t.join();
    }
    if (first_err) {
        std::rethrow_exception(first_err);
    }
}

} // namespace osm2sync
