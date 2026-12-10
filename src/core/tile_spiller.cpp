#include "osm2sync/tile_spiller.hpp"

#include <cstdio>
#include <cstring>
#include <filesystem>
#include <stdexcept>

namespace osm2sync {

namespace {

template <typename T>
void append_pod(std::vector<std::uint8_t>& buf, const T& v) {
    const auto* p = reinterpret_cast<const std::uint8_t*>(&v);
    buf.insert(buf.end(), p, p + sizeof(T));
}

void append_str(std::vector<std::uint8_t>& buf, const std::string& s) {
    std::uint32_t len = static_cast<std::uint32_t>(s.size());
    append_pod(buf, len);
    if (len > 0) {
        const auto* p = reinterpret_cast<const std::uint8_t*>(s.data());
        buf.insert(buf.end(), p, p + len);
    }
}

void append_points(std::vector<std::uint8_t>& buf, const std::vector<FixedPoint>& pts) {
    std::uint32_t count = static_cast<std::uint32_t>(pts.size());
    append_pod(buf, count);
    for (const auto& fp : pts) {
        append_pod(buf, fp.lat_e5);
        append_pod(buf, fp.lon_e5);
    }
}

template <typename T>
bool read_pod(const std::uint8_t* data, std::size_t len, std::size_t& pos, T& out) {
    if (pos + sizeof(T) > len) {
        return false;
    }
    std::memcpy(&out, data + pos, sizeof(T));
    pos += sizeof(T);
    return true;
}

bool read_str(const std::uint8_t* data, std::size_t len, std::size_t& pos, std::string& out) {
    std::uint32_t slen = 0;
    if (!read_pod(data, len, pos, slen)) {
        return false;
    }
    if (pos + slen > len) {
        return false;
    }
    out.assign(reinterpret_cast<const char*>(data + pos), slen);
    pos += slen;
    return true;
}

bool read_points(const std::uint8_t* data, std::size_t len, std::size_t& pos, std::vector<FixedPoint>& out) {
    std::uint32_t count = 0;
    if (!read_pod(data, len, pos, count)) {
        return false;
    }
    if (pos + static_cast<std::size_t>(count) * 8u > len) {
        return false;
    }
    out.resize(count);
    for (std::uint32_t i = 0; i < count; ++i) {
        read_pod(data, len, pos, out[i].lat_e5);
        read_pod(data, len, pos, out[i].lon_e5);
    }
    return true;
}

bool load_file_bytes(const std::string& path, std::vector<std::uint8_t>& out) {
    std::error_code ec;
    if (!std::filesystem::exists(path, ec)) {
        out.clear();
        return true;
    }
    std::ifstream in(path, std::ios::binary | std::ios::ate);
    if (!in) {
        return false;
    }
    std::streamsize sz = in.tellg();
    if (sz <= 0) {
        out.clear();
        return true;
    }
    in.seekg(0, std::ios::beg);
    out.resize(static_cast<std::size_t>(sz));
    if (!in.read(reinterpret_cast<char*>(out.data()), sz)) {
        return false;
    }
    return true;
}

} // namespace

TileSpillWriter::TileSpillWriter(const std::string& base_dir, const std::string& prefix, int num_buckets)
    : base_dir_(base_dir),
      prefix_(prefix),
      num_buckets_(num_buckets > 0 ? num_buckets : 1),
      streams_(static_cast<std::size_t>(num_buckets_)) {
    std::filesystem::create_directories(base_dir_);
}

TileSpillWriter::~TileSpillWriter() {
    flush();
}

std::string TileSpillWriter::bucket_path(int bucket) const {
    char buf[32];
    std::snprintf(buf, sizeof(buf), "_%03d.bin", bucket);
    return (std::filesystem::path(base_dir_) / (prefix_ + buf)).string();
}

std::ofstream& TileSpillWriter::get_stream(int bucket) {
    auto& ptr = streams_[static_cast<std::size_t>(bucket)];
    if (!ptr) {
        std::string p = bucket_path(bucket);
        ptr = std::make_unique<std::ofstream>(p, std::ios::binary | std::ios::trunc);
        if (!*ptr) {
            throw std::runtime_error("Failed to open spill bucket file: " + p);
        }
    }
    return *ptr;
}

void TileSpillWriter::write_road(std::uint32_t tile_id, const RoadSegment& seg) {
    int bucket = static_cast<int>(tile_id % static_cast<std::uint32_t>(num_buckets_));
    thread_local std::vector<std::uint8_t> buf;
    buf.clear();
    append_pod(buf, seg.osm_way_id);
    append_pod(buf, seg.start_node_id);
    append_pod(buf, seg.end_node_id);
    append_pod(buf, seg.attr_b0);
    append_pod(buf, seg.attr_b1);
    append_pod(buf, seg.attr_b2);
    append_pod(buf, seg.speed_class);
    append_pod(buf, seg.road_type);
    append_pod(buf, seg.form_of_way);
    append_pod(buf, seg.speed_limit_kph);
    append_pod(buf, seg.lane_count);
    append_pod(buf, seg.flags);
    append_str(buf, seg.name);
    append_str(buf, seg.ref);
    append_str(buf, seg.country);
    append_str(buf, seg.state);
    append_str(buf, seg.county);
    append_str(buf, seg.city);
    append_str(buf, seg.postcode);
    append_points(buf, seg.points);

    std::ofstream& os = get_stream(bucket);
    os.write(reinterpret_cast<const char*>(buf.data()), static_cast<std::streamsize>(buf.size()));
}

void TileSpillWriter::write_address(std::uint32_t tile_id, const AddressPoint& ap) {
    int bucket = static_cast<int>(tile_id % static_cast<std::uint32_t>(num_buckets_));
    thread_local std::vector<std::uint8_t> buf;
    buf.clear();
    append_pod(buf, ap.osm_id);
    append_pod(buf, ap.lat_e5);
    append_pod(buf, ap.lon_e5);
    append_str(buf, ap.house_number);
    append_str(buf, ap.street);
    append_str(buf, ap.city);
    append_str(buf, ap.state);
    append_str(buf, ap.postcode);
    append_str(buf, ap.country);

    std::ofstream& os = get_stream(bucket);
    os.write(reinterpret_cast<const char*>(buf.data()), static_cast<std::streamsize>(buf.size()));
}

void TileSpillWriter::write_poi(std::uint32_t tile_id, const PoiRecord& poi) {
    int bucket = static_cast<int>(tile_id % static_cast<std::uint32_t>(num_buckets_));
    thread_local std::vector<std::uint8_t> buf;
    buf.clear();
    append_pod(buf, poi.osm_id);
    append_pod(buf, poi.lat_e5);
    append_pod(buf, poi.lon_e5);
    append_str(buf, poi.name);
    append_str(buf, poi.category_key);
    append_str(buf, poi.category_val);
    append_str(buf, poi.phone);
    append_str(buf, poi.street);
    append_str(buf, poi.house_number);
    append_str(buf, poi.city);
    append_str(buf, poi.state);
    append_str(buf, poi.postcode);
    append_str(buf, poi.country);
    append_str(buf, poi.brand);
    append_str(buf, poi.opening_hours);
    append_str(buf, poi.website);

    std::ofstream& os = get_stream(bucket);
    os.write(reinterpret_cast<const char*>(buf.data()), static_cast<std::streamsize>(buf.size()));
}

void TileSpillWriter::write_minimap(std::uint32_t tile_id, const MinimapFeature& feat) {
    int bucket = static_cast<int>(tile_id % static_cast<std::uint32_t>(num_buckets_));
    thread_local std::vector<std::uint8_t> buf;
    buf.clear();
    append_pod(buf, feat.kind);
    append_pod(buf, feat.layer_type);
    append_pod(buf, feat.min_zoom);
    append_str(buf, feat.name);
    append_points(buf, feat.points);
    std::uint32_t ring_count = static_cast<std::uint32_t>(feat.inner_rings.size());
    append_pod(buf, ring_count);
    for (const auto& ring : feat.inner_rings) {
        append_points(buf, ring);
    }

    std::ofstream& os = get_stream(bucket);
    os.write(reinterpret_cast<const char*>(buf.data()), static_cast<std::streamsize>(buf.size()));
}

void TileSpillWriter::flush() {
    for (auto& ptr : streams_) {
        if (ptr && ptr->is_open()) {
            ptr->flush();
        }
    }
}

bool TileSpillReader::read_roads(const std::string& path, std::vector<RoadSegment>& out) {
    std::vector<std::uint8_t> data;
    if (!load_file_bytes(path, data)) {
        return false;
    }
    const std::uint8_t* ptr = data.data();
    std::size_t len = data.size();
    std::size_t pos = 0;
    while (pos < len) {
        RoadSegment seg;
        if (!read_pod(ptr, len, pos, seg.osm_way_id) ||
            !read_pod(ptr, len, pos, seg.start_node_id) ||
            !read_pod(ptr, len, pos, seg.end_node_id) ||
            !read_pod(ptr, len, pos, seg.attr_b0) ||
            !read_pod(ptr, len, pos, seg.attr_b1) ||
            !read_pod(ptr, len, pos, seg.attr_b2) ||
            !read_pod(ptr, len, pos, seg.speed_class) ||
            !read_pod(ptr, len, pos, seg.road_type) ||
            !read_pod(ptr, len, pos, seg.form_of_way) ||
            !read_pod(ptr, len, pos, seg.speed_limit_kph) ||
            !read_pod(ptr, len, pos, seg.lane_count) ||
            !read_pod(ptr, len, pos, seg.flags) ||
            !read_str(ptr, len, pos, seg.name) ||
            !read_str(ptr, len, pos, seg.ref) ||
            !read_str(ptr, len, pos, seg.country) ||
            !read_str(ptr, len, pos, seg.state) ||
            !read_str(ptr, len, pos, seg.county) ||
            !read_str(ptr, len, pos, seg.city) ||
            !read_str(ptr, len, pos, seg.postcode) ||
            !read_points(ptr, len, pos, seg.points)) {
            return false;
        }
        out.push_back(std::move(seg));
    }
    return true;
}

bool TileSpillReader::read_addresses(const std::string& path, std::vector<AddressPoint>& out) {
    std::vector<std::uint8_t> data;
    if (!load_file_bytes(path, data)) {
        return false;
    }
    const std::uint8_t* ptr = data.data();
    std::size_t len = data.size();
    std::size_t pos = 0;
    while (pos < len) {
        AddressPoint ap;
        if (!read_pod(ptr, len, pos, ap.osm_id) ||
            !read_pod(ptr, len, pos, ap.lat_e5) ||
            !read_pod(ptr, len, pos, ap.lon_e5) ||
            !read_str(ptr, len, pos, ap.house_number) ||
            !read_str(ptr, len, pos, ap.street) ||
            !read_str(ptr, len, pos, ap.city) ||
            !read_str(ptr, len, pos, ap.state) ||
            !read_str(ptr, len, pos, ap.postcode) ||
            !read_str(ptr, len, pos, ap.country)) {
            return false;
        }
        out.push_back(std::move(ap));
    }
    return true;
}

bool TileSpillReader::read_pois(const std::string& path, std::vector<PoiRecord>& out) {
    std::vector<std::uint8_t> data;
    if (!load_file_bytes(path, data)) {
        return false;
    }
    const std::uint8_t* ptr = data.data();
    std::size_t len = data.size();
    std::size_t pos = 0;
    while (pos < len) {
        PoiRecord poi;
        if (!read_pod(ptr, len, pos, poi.osm_id) ||
            !read_pod(ptr, len, pos, poi.lat_e5) ||
            !read_pod(ptr, len, pos, poi.lon_e5) ||
            !read_str(ptr, len, pos, poi.name) ||
            !read_str(ptr, len, pos, poi.category_key) ||
            !read_str(ptr, len, pos, poi.category_val) ||
            !read_str(ptr, len, pos, poi.phone) ||
            !read_str(ptr, len, pos, poi.street) ||
            !read_str(ptr, len, pos, poi.house_number) ||
            !read_str(ptr, len, pos, poi.city) ||
            !read_str(ptr, len, pos, poi.state) ||
            !read_str(ptr, len, pos, poi.postcode) ||
            !read_str(ptr, len, pos, poi.country) ||
            !read_str(ptr, len, pos, poi.brand) ||
            !read_str(ptr, len, pos, poi.opening_hours) ||
            !read_str(ptr, len, pos, poi.website)) {
            return false;
        }
        out.push_back(std::move(poi));
    }
    return true;
}

bool TileSpillReader::read_minimap(const std::string& path, std::vector<MinimapFeature>& out) {
    std::vector<std::uint8_t> data;
    if (!load_file_bytes(path, data)) {
        return false;
    }
    const std::uint8_t* ptr = data.data();
    std::size_t len = data.size();
    std::size_t pos = 0;
    while (pos < len) {
        MinimapFeature feat;
        std::uint32_t ring_count = 0;
        if (!read_pod(ptr, len, pos, feat.kind) ||
            !read_pod(ptr, len, pos, feat.layer_type) ||
            !read_pod(ptr, len, pos, feat.min_zoom) ||
            !read_str(ptr, len, pos, feat.name) ||
            !read_points(ptr, len, pos, feat.points) ||
            !read_pod(ptr, len, pos, ring_count)) {
            return false;
        }
        feat.inner_rings.resize(ring_count);
        for (std::uint32_t r = 0; r < ring_count; ++r) {
            if (!read_points(ptr, len, pos, feat.inner_rings[r])) {
                return false;
            }
        }
        out.push_back(std::move(feat));
    }
    return true;
}

} // namespace osm2sync
