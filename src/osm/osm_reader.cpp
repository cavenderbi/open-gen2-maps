#include "osm2sync/osm_reader.hpp"
#include "osm2sync/codec.hpp"
#include "osm2sync/routing_semantics.hpp"
#include "osm2sync/tile_spiller.hpp"

#include <osmium/handler.hpp>
#include <osmium/io/pbf_input.hpp>
#include <osmium/visitor.hpp>

#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

#include <algorithm>
#include <array>
#include <cctype>
#include <cerrno>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <limits>
#include <optional>
#include <stdexcept>
#include <string_view>
#include <unordered_map>
#include <unordered_set>

namespace osm2sync {

namespace {

constexpr int kPlaceFallbackMaxDistE5 = 15000;
constexpr std::int32_t kGridCellSizeE5 = 50000; // 0.5 deg

std::string trim_str(std::string_view s) {
    std::size_t a = 0;
    while (a < s.size() && std::isspace(static_cast<unsigned char>(s[a]))) ++a;
    std::size_t b = s.size();
    while (b > a && std::isspace(static_cast<unsigned char>(s[b - 1]))) --b;
    return std::string(s.substr(a, b - a));
}

std::string collapse_spaces(std::string_view s) {
    std::string t = trim_str(s);
    if (t.empty()) return "";
    std::string out;
    out.reserve(t.size());
    bool prev_space = false;
    for (unsigned char c : t) {
        if (std::isspace(c)) {
            if (!prev_space) {
                out.push_back(' ');
                prev_space = true;
            }
        } else {
            out.push_back(static_cast<char>(c));
            prev_space = false;
        }
    }
    return out;
}

std::string to_upper_ascii(std::string_view sv) {
    std::string s(sv);
    for (char& c : s) {
        c = static_cast<char>(std::toupper(static_cast<unsigned char>(c)));
    }
    return s;
}

std::int32_t round_e5(double deg) {
    return static_cast<std::int32_t>(std::llround(deg * 100000.0));
}

bool fp_eq(const FixedPoint& a, const FixedPoint& b) {
    return a.lat_e5 == b.lat_e5 && a.lon_e5 == b.lon_e5;
}

std::uint64_t grid_key(std::int32_t lat_cell, std::int32_t lon_cell) {
    return (static_cast<std::uint64_t>(static_cast<std::uint32_t>(lat_cell)) << 32) |
           static_cast<std::uint32_t>(lon_cell);
}

std::int32_t cell_coord(std::int32_t v) {
    return v >= 0 ? (v / kGridCellSizeE5) : ((v - kGridCellSizeE5 + 1) / kGridCellSizeE5);
}

bool point_in_ring(std::int32_t lat_e5, std::int32_t lon_e5, const std::vector<FixedPoint>& ring) {
    if (ring.size() < 3) return false;
    bool inside = false;
    const double px = static_cast<double>(lon_e5);
    const double py = static_cast<double>(lat_e5);
    std::size_t n = ring.size();
    for (std::size_t i = 0, j = n - 1; i < n; j = i++) {
        const double xi = static_cast<double>(ring[i].lon_e5);
        const double yi = static_cast<double>(ring[i].lat_e5);
        const double xj = static_cast<double>(ring[j].lon_e5);
        const double yj = static_cast<double>(ring[j].lat_e5);
        bool intersect = ((yi > py) != (yj > py)) &&
                         (px < (xj - xi) * (py - yi) / (yj - yi) + xi);
        if (intersect) {
            inside = !inside;
        }
    }
    return inside;
}

double ring_abs_area(const std::vector<FixedPoint>& ring) {
    if (ring.size() < 3) return 0.0;
    double area = 0.0;
    std::size_t n = ring.size();
    for (std::size_t i = 0, j = n - 1; i < n; j = i++) {
        area += static_cast<double>(ring[j].lon_e5) * static_cast<double>(ring[i].lat_e5) -
                static_cast<double>(ring[i].lon_e5) * static_cast<double>(ring[j].lat_e5);
    }
    return std::abs(area) * 0.5;
}

// ============================================================================
// Open-addressed flat hash map for routable node degrees (16B/slot, zero heap nodes)
// ============================================================================

class FlatNodeDegreeMap {
public:
    static constexpr std::int64_t kEmptyKey = std::numeric_limits<std::int64_t>::min();

    void increment(std::int64_t key) {
        if (key == kEmptyKey) return;
        if (size_ >= max_load_) {
            rehash(table_.empty() ? 1024 : table_.size() * 2);
        }
        const std::size_t mask = table_.size() - 1;
        std::size_t idx = hash_key(key) & mask;
        for (;;) {
            Entry& e = table_[idx];
            if (e.key == key) {
                ++e.deg;
                return;
            }
            if (e.key == kEmptyKey) {
                e.key = key;
                e.deg = 1;
                ++size_;
                return;
            }
            idx = (idx + 1) & mask;
        }
    }

    std::uint32_t get(std::int64_t key) const noexcept {
        if (table_.empty() || key == kEmptyKey) return 0;
        const std::size_t mask = table_.size() - 1;
        std::size_t idx = hash_key(key) & mask;
        for (;;) {
            const Entry& e = table_[idx];
            if (e.key == key) return e.deg;
            if (e.key == kEmptyKey) return 0;
            idx = (idx + 1) & mask;
        }
    }

    void clear() noexcept {
        std::vector<Entry>().swap(table_);
        size_ = 0;
        max_load_ = 0;
    }

    void swap(FlatNodeDegreeMap& other) noexcept {
        table_.swap(other.table_);
        std::swap(size_, other.size_);
        std::swap(max_load_, other.max_load_);
    }

private:
    struct Entry {
        std::int64_t key = kEmptyKey;
        std::uint32_t deg = 0;
    };
    static_assert(sizeof(Entry) == 16, "FlatNodeDegreeMap::Entry must be 16 bytes");

    static std::size_t hash_key(std::int64_t key) noexcept {
        std::uint64_t x = static_cast<std::uint64_t>(key);
        x ^= x >> 30;
        x *= 0xbf58476d1ce4e5b9ULL;
        x ^= x >> 27;
        x *= 0x94d049bb133111ebULL;
        x ^= x >> 31;
        return static_cast<std::size_t>(x);
    }

    void rehash(std::size_t new_cap) {
        std::vector<Entry> next(new_cap);
        const std::size_t mask = new_cap - 1;
        for (const Entry& e : table_) {
            if (e.key == kEmptyKey) continue;
            std::size_t idx = hash_key(e.key) & mask;
            while (next[idx].key != kEmptyKey) {
                idx = (idx + 1) & mask;
            }
            next[idx] = e;
        }
        table_.swap(next);
        max_load_ = (new_cap * 65) / 100;
    }

    std::vector<Entry> table_;
    std::size_t size_ = 0;
    std::size_t max_load_ = 0;
};

// ============================================================================
// File-backed NodeCoordStore (~16B/node on disk, bounded 64 MB pread LRU cache)
// ============================================================================

struct NodeEntry {
    std::int64_t id;
    std::int32_t lat_e5;
    std::int32_t lon_e5;
};
static_assert(sizeof(NodeEntry) == 16, "NodeEntry must be 16 bytes");

class MmapNodeStore {
public:
    explicit MmapNodeStore(const std::string& path) : path_(path) {
        out_.open(path_, std::ios::binary | std::ios::trunc);
        if (!out_) {
            throw std::runtime_error("Cannot open node store file: " + path_);
        }
        buf_.reserve(kWriteBufEntries);
    }

    ~MmapNodeStore() {
        close_mmap();
        std::error_code ec;
        std::filesystem::remove(path_, ec);
    }

    MmapNodeStore(const MmapNodeStore&) = delete;
    MmapNodeStore& operator=(const MmapNodeStore&) = delete;

    void put(std::int64_t id, std::int32_t lat_e5, std::int32_t lon_e5) {
        if (count_ > 0 && id < prev_id_ && !needs_sort_) {
            switch_to_unsorted_raw();
        }
        if (!needs_sort_ && (count_ % kBlockSize == 0)) {
            sample_ids_.push_back(id);
        }
        prev_id_ = id;
        buf_.push_back(NodeEntry{id, lat_e5, lon_e5});
        ++count_;
        if (buf_.size() >= kWriteBufEntries) {
            flush_buf();
        }
    }

    void finish_writes() {
        flush_buf();
        out_.close();
        if (count_ == 0) {
            return;
        }
        if (!needs_sort_) {
            block_offsets_.push_back(file_pos_);
        } else {
            int sort_fd = ::open(path_.c_str(), O_RDWR);
            if (sort_fd < 0) {
                throw std::runtime_error("Failed to open node store for sort: " + path_);
            }
            const std::size_t mapped_bytes = count_ * sizeof(NodeEntry);
            void* p = ::mmap(nullptr, mapped_bytes, PROT_READ | PROT_WRITE, MAP_SHARED, sort_fd, 0);
            if (p == MAP_FAILED) {
                ::close(sort_fd);
                throw std::runtime_error("mmap failed for node store sort");
            }
            NodeEntry* entries = static_cast<NodeEntry*>(p);
            std::sort(entries, entries + count_,
                      [](const NodeEntry& a, const NodeEntry& b) { return a.id < b.id; });
            sample_ids_.clear();
            sample_ids_.reserve((count_ + kBlockSize - 1) / kBlockSize);
            for (std::size_t i = 0; i < count_; i += kBlockSize) {
                sample_ids_.push_back(entries[i].id);
            }
            ::munmap(entries, mapped_bytes);
            ::close(sort_fd);
        }

        fd_ = ::open(path_.c_str(), O_RDONLY);
        if (fd_ < 0) {
            throw std::runtime_error("Failed to open node store for pread: " + path_);
        }

        const std::size_t total_blocks = (count_ + kBlockSize - 1) / kBlockSize;
        std::size_t num_sets = 1;
        while (num_sets < kMaxCacheSets && (num_sets * kCacheWays) < total_blocks) {
            num_sets <<= 1;
        }
        set_mask_ = num_sets - 1;
        cache_sets_.assign(num_sets, CacheSet{});
        cache_blocks_.resize(num_sets * kCacheWays);
    }

    bool get(std::int64_t id, FixedPoint& out) const {
        if (count_ == 0 || fd_ < 0) return false;
        auto it = std::upper_bound(sample_ids_.begin(), sample_ids_.end(), id);
        std::size_t block = (it == sample_ids_.begin()) ? 0 : static_cast<std::size_t>(it - sample_ids_.begin() - 1);
        std::size_t lo = block * kBlockSize;
        std::size_t hi = std::min(count_, lo + kBlockSize);
        std::size_t n_entries = hi - lo;

        const CacheBlock* blk = load_block(block, lo, n_entries);
        const NodeEntry* begin = blk->entries.data();
        const NodeEntry* end = begin + n_entries;
        const NodeEntry* res = std::lower_bound(
            begin, end, id,
            [](const NodeEntry& e, std::int64_t key) { return e.id < key; });
        if (res != end && res->id == id) {
            out.lat_e5 = res->lat_e5;
            out.lon_e5 = res->lon_e5;
            return true;
        }
        return false;
    }

    void close_mmap() {
        if (fd_ >= 0) {
            ::close(fd_);
            fd_ = -1;
        }
        std::vector<CacheSet>().swap(cache_sets_);
        std::vector<CacheBlock>().swap(cache_blocks_);
        std::vector<std::int64_t>().swap(sample_ids_);
        std::vector<std::uint64_t>().swap(block_offsets_);
        set_mask_ = 0;
    }

private:
    static constexpr std::size_t kWriteBufEntries = 65536; // 256 blocks per flush
    static constexpr std::size_t kBlockSize = 256;
    static constexpr std::size_t kCacheWays = 4;
    static constexpr std::size_t kMaxCacheSets = 4096;   // 4096 * 4 * 4 KB = 64 MB max
    static constexpr std::size_t kInvalidBlock = std::numeric_limits<std::size_t>::max();

    struct CacheBlock {
        std::array<NodeEntry, kBlockSize> entries;
    };
    static_assert(sizeof(CacheBlock) == 4096, "CacheBlock must be 4 KB");

    struct CacheSet {
        std::array<std::size_t, kCacheWays> tags{kInvalidBlock, kInvalidBlock, kInvalidBlock, kInvalidBlock};
        std::array<std::uint8_t, kCacheWays> lru_order{0, 1, 2, 3};
    };

    static void append_uvarint(std::vector<std::uint8_t>& out, std::uint64_t v) {
        while (v >= 0x80u) {
            out.push_back(static_cast<std::uint8_t>((v & 0x7Fu) | 0x80u));
            v >>= 7;
        }
        out.push_back(static_cast<std::uint8_t>(v));
    }

    static std::uint64_t zigzag_encode(std::int64_t v) noexcept {
        return (static_cast<std::uint64_t>(v) << 1) ^ static_cast<std::uint64_t>(v >> 63);
    }

    static std::int64_t zigzag_decode(std::uint64_t u) noexcept {
        return static_cast<std::int64_t>((u >> 1) ^ (~(u & 1ULL) + 1ULL));
    }

    static std::uint64_t read_uvarint(const std::uint8_t*& p) noexcept {
        std::uint64_t v = 0;
        unsigned shift = 0;
        for (;;) {
            std::uint8_t b = *p++;
            v |= static_cast<std::uint64_t>(b & 0x7Fu) << shift;
            if ((b & 0x80u) == 0) return v;
            shift += 7;
        }
    }

    static void decode_compressed_block(const std::uint8_t* p, std::size_t n_entries,
                                        std::int64_t base_id, NodeEntry* dst) noexcept {
        std::int32_t lat = 0;
        std::int32_t lon = 0;
        std::memcpy(&lat, p, 4);
        std::memcpy(&lon, p + 4, 4);
        p += 8;
        std::int64_t id = base_id;
        dst[0] = NodeEntry{id, lat, lon};
        for (std::size_t i = 1; i < n_entries; ++i) {
            id += static_cast<std::int64_t>(read_uvarint(p));
            lat += static_cast<std::int32_t>(zigzag_decode(read_uvarint(p)));
            lon += static_cast<std::int32_t>(zigzag_decode(read_uvarint(p)));
            dst[i] = NodeEntry{id, lat, lon};
        }
    }

    void switch_to_unsorted_raw() {
        // Rare fallback for unsorted PBF/test inputs: decode any already-written compressed blocks to raw.
        out_.close();
        std::string raw_tmp = path_ + ".raw";
        {
            std::ofstream raw_out(raw_tmp, std::ios::binary | std::ios::trunc);
            if (!block_offsets_.empty()) {
                block_offsets_.push_back(file_pos_);
                int rfd = ::open(path_.c_str(), O_RDONLY);
                std::vector<std::uint8_t> cbuf;
                std::array<NodeEntry, kBlockSize> decoded{};
                for (std::size_t bi = 0; bi + 1 < block_offsets_.size(); ++bi) {
                    std::size_t blen = static_cast<std::size_t>(block_offsets_[bi + 1] - block_offsets_[bi]);
                    cbuf.resize(blen);
                    pread_all(rfd, cbuf.data(), blen, static_cast<off_t>(block_offsets_[bi]));
                    decode_compressed_block(cbuf.data(), kBlockSize, sample_ids_[bi], decoded.data());
                    raw_out.write(reinterpret_cast<const char*>(decoded.data()),
                                  static_cast<std::streamsize>(kBlockSize * sizeof(NodeEntry)));
                }
                ::close(rfd);
            }
            if (!buf_.empty()) {
                raw_out.write(reinterpret_cast<const char*>(buf_.data()),
                              static_cast<std::streamsize>(buf_.size() * sizeof(NodeEntry)));
                buf_.clear();
            }
        }
        std::filesystem::rename(raw_tmp, path_);
        out_.open(path_, std::ios::binary | std::ios::app);
        std::vector<std::uint64_t>().swap(block_offsets_);
        needs_sort_ = true;
    }

    void flush_buf() {
        if (buf_.empty()) return;
        if (needs_sort_) {
            out_.write(reinterpret_cast<const char*>(buf_.data()),
                       static_cast<std::streamsize>(buf_.size() * sizeof(NodeEntry)));
            buf_.clear();
            return;
        }
        comp_buf_.clear();
        for (std::size_t off = 0; off < buf_.size(); off += kBlockSize) {
            std::size_t n = std::min(kBlockSize, buf_.size() - off);
            std::size_t blk_start = comp_buf_.size();
            block_offsets_.push_back(file_pos_ + blk_start);
            const NodeEntry& first = buf_[off];
            const std::uint8_t* latp = reinterpret_cast<const std::uint8_t*>(&first.lat_e5);
            const std::uint8_t* lonp = reinterpret_cast<const std::uint8_t*>(&first.lon_e5);
            comp_buf_.insert(comp_buf_.end(), latp, latp + 4);
            comp_buf_.insert(comp_buf_.end(), lonp, lonp + 4);
            for (std::size_t i = 1; i < n; ++i) {
                const NodeEntry& prev = buf_[off + i - 1];
                const NodeEntry& cur = buf_[off + i];
                append_uvarint(comp_buf_, static_cast<std::uint64_t>(cur.id - prev.id));
                append_uvarint(comp_buf_, zigzag_encode(static_cast<std::int64_t>(cur.lat_e5) - prev.lat_e5));
                append_uvarint(comp_buf_, zigzag_encode(static_cast<std::int64_t>(cur.lon_e5) - prev.lon_e5));
            }
        }
        out_.write(reinterpret_cast<const char*>(comp_buf_.data()),
                   static_cast<std::streamsize>(comp_buf_.size()));
        file_pos_ += comp_buf_.size();
        buf_.clear();
    }

    static void touch_way(CacheSet& set, std::size_t pos) {
        if (pos == 0) return;
        const std::uint8_t way = set.lru_order[pos];
        for (std::size_t i = pos; i > 0; --i) {
            set.lru_order[i] = set.lru_order[i - 1];
        }
        set.lru_order[0] = way;
    }

    static void pread_all(int fd, void* dst, std::size_t bytes, off_t offset) {
        auto* out = static_cast<std::uint8_t*>(dst);
        std::size_t done = 0;
        while (done < bytes) {
            ssize_t n = ::pread(fd, out + done, bytes - done, offset + static_cast<off_t>(done));
            if (n > 0) {
                done += static_cast<std::size_t>(n);
            } else if (n == 0) {
                throw std::runtime_error("Unexpected EOF in node store pread");
            } else if (errno != EINTR) {
                throw std::runtime_error("pread failed in node store");
            }
        }
    }

    const CacheBlock* load_block(std::size_t block_idx, std::size_t lo, std::size_t n_entries) const {
        const std::size_t set_idx = block_idx & set_mask_;
        CacheSet& set = cache_sets_[set_idx];
        for (std::size_t pos = 0; pos < kCacheWays; ++pos) {
            const std::uint8_t way = set.lru_order[pos];
            if (set.tags[way] == block_idx) {
                touch_way(set, pos);
                return &cache_blocks_[set_idx * kCacheWays + way];
            }
        }

        const std::uint8_t evict_way = set.lru_order[kCacheWays - 1];
        touch_way(set, kCacheWays - 1);
        set.tags[evict_way] = block_idx;
        CacheBlock& blk = cache_blocks_[set_idx * kCacheWays + evict_way];
        if (!needs_sort_) {
            const std::size_t blen = static_cast<std::size_t>(block_offsets_[block_idx + 1] - block_offsets_[block_idx]);
            raw_read_buf_.resize(blen);
            pread_all(fd_, raw_read_buf_.data(), blen, static_cast<off_t>(block_offsets_[block_idx]));
            decode_compressed_block(raw_read_buf_.data(), n_entries, sample_ids_[block_idx], blk.entries.data());
        } else {
            pread_all(fd_, blk.entries.data(), n_entries * sizeof(NodeEntry),
                      static_cast<off_t>(lo * sizeof(NodeEntry)));
        }
        return &blk;
    }

    std::string path_;
    std::ofstream out_;
    std::vector<NodeEntry> buf_;
    std::vector<std::uint8_t> comp_buf_;
    mutable std::vector<std::uint8_t> raw_read_buf_;
    std::uint64_t file_pos_ = 0;
    std::int64_t prev_id_ = std::numeric_limits<std::int64_t>::min();
    std::size_t count_ = 0;
    bool needs_sort_ = false;

    int fd_ = -1;
    std::vector<std::int64_t> sample_ids_;
    std::vector<std::uint64_t> block_offsets_;
    std::size_t set_mask_ = 0;
    mutable std::vector<CacheSet> cache_sets_;
    mutable std::vector<CacheBlock> cache_blocks_;
};

class RelWayPolylineStore {
public:
    explicit RelWayPolylineStore(std::string path) : path_(std::move(path)) {
        out_.open(path_, std::ios::binary | std::ios::trunc);
        if (!out_) {
            throw std::runtime_error("Cannot open relation way store file: " + path_);
        }
        write_buf_.reserve(kWriteBufBytes);
    }

    ~RelWayPolylineStore() {
        close();
    }

    RelWayPolylineStore(const RelWayPolylineStore&) = delete;
    RelWayPolylineStore& operator=(const RelWayPolylineStore&) = delete;

    void put(std::int64_t way_id, const std::vector<FixedPoint>& pts) {
        if (pts.size() > std::numeric_limits<std::uint32_t>::max()) {
            throw std::runtime_error("Relation way polyline exceeds uint32_t max size");
        }
        const std::uint32_t count = static_cast<std::uint32_t>(pts.size());
        const std::uint64_t offset = write_pos_;
        append_bytes(&count, sizeof(count));
        if (count > 0) {
            append_bytes(pts.data(), static_cast<std::size_t>(count) * sizeof(FixedPoint));
        }
        entries_.push_back(Entry{way_id, offset, count});
    }

    void finish_writes() {
        flush_buf();
        if (out_.is_open()) {
            out_.close();
        }
        if (entries_.empty()) {
            return;
        }
        std::sort(entries_.begin(), entries_.end(),
                  [](const Entry& a, const Entry& b) { return a.way_id < b.way_id; });
        fd_ = ::open(path_.c_str(), O_RDONLY);
        if (fd_ < 0) {
            throw std::runtime_error("Failed to open relation way store for reading: " + path_);
        }
    }

    bool get(std::int64_t way_id, std::vector<FixedPoint>& out_pts) const {
        if (entries_.empty() || fd_ < 0) return false;
        auto it = std::lower_bound(
            entries_.begin(), entries_.end(), way_id,
            [](const Entry& e, std::int64_t key) { return e.way_id < key; });
        if (it == entries_.end() || it->way_id != way_id) return false;

        out_pts.resize(it->count);
        if (it->count == 0) return true;

        std::size_t remaining = static_cast<std::size_t>(it->count) * sizeof(FixedPoint);
        char* dst = reinterpret_cast<char*>(out_pts.data());
        off_t file_off = static_cast<off_t>(it->offset + sizeof(std::uint32_t));
        while (remaining > 0) {
            ssize_t n = ::pread(fd_, dst, remaining, file_off);
            if (n < 0) {
                if (errno == EINTR) continue;
                throw std::runtime_error("pread failed on relation way store: " + path_);
            }
            if (n == 0) {
                throw std::runtime_error("Unexpected EOF in relation way store: " + path_);
            }
            dst += n;
            file_off += n;
            remaining -= static_cast<std::size_t>(n);
        }
        return true;
    }

    void close() {
        if (out_.is_open()) {
            out_.close();
        }
        if (fd_ >= 0) {
            ::close(fd_);
            fd_ = -1;
        }
        std::vector<Entry>().swap(entries_);
        std::vector<char>().swap(write_buf_);
        std::error_code ec;
        std::filesystem::remove(path_, ec);
    }

private:
    struct Entry {
        std::int64_t way_id;
        std::uint64_t offset;
        std::uint32_t count;
    };

    static constexpr std::size_t kWriteBufBytes = 1u << 20; // 1 MB

    void flush_buf() {
        if (!write_buf_.empty()) {
            out_.write(write_buf_.data(), static_cast<std::streamsize>(write_buf_.size()));
            if (!out_) {
                throw std::runtime_error("Failed writing relation way store: " + path_);
            }
            write_buf_.clear();
        }
    }

    void append_bytes(const void* data, std::size_t n) {
        if (write_buf_.size() + n > kWriteBufBytes) {
            flush_buf();
        }
        if (n > kWriteBufBytes) {
            out_.write(static_cast<const char*>(data), static_cast<std::streamsize>(n));
            if (!out_) {
                throw std::runtime_error("Failed writing relation way store: " + path_);
            }
        } else {
            const char* p = static_cast<const char*>(data);
            write_buf_.insert(write_buf_.end(), p, p + n);
        }
        write_pos_ += n;
    }

    std::string path_;
    std::ofstream out_;
    std::vector<char> write_buf_;
    std::uint64_t write_pos_ = 0;
    std::vector<Entry> entries_;
    int fd_ = -1;
};

// ============================================================================
// Ring merger for multipolygons
// ============================================================================

std::vector<std::vector<FixedPoint>> merge_rings(std::vector<std::vector<FixedPoint>> open_ways) {
    std::vector<std::vector<FixedPoint>> rings;
    std::vector<std::vector<FixedPoint>> pending;
    pending.reserve(open_ways.size());

    for (auto& w : open_ways) {
        if (w.size() < 2) continue;
        if (w.size() >= 4 && fp_eq(w.front(), w.back())) {
            rings.push_back(std::move(w));
        } else {
            pending.push_back(std::move(w));
        }
    }

    std::vector<bool> used(pending.size(), false);
    for (std::size_t i = 0; i < pending.size(); ++i) {
        if (used[i]) continue;
        used[i] = true;
        std::vector<FixedPoint> chain = std::move(pending[i]);
        bool progress = true;
        while (progress && !fp_eq(chain.front(), chain.back())) {
            progress = false;
            for (std::size_t j = 0; j < pending.size(); ++j) {
                if (used[j]) continue;
                const auto& cand = pending[j];
                if (fp_eq(chain.back(), cand.front())) {
                    chain.insert(chain.end(), cand.begin() + 1, cand.end());
                    used[j] = true;
                    progress = true;
                    break;
                } else if (fp_eq(chain.back(), cand.back())) {
                    for (std::size_t k = cand.size() - 1; k-- > 0;) {
                        chain.push_back(cand[k]);
                    }
                    used[j] = true;
                    progress = true;
                    break;
                } else if (fp_eq(chain.front(), cand.back())) {
                    std::vector<FixedPoint> merged;
                    merged.reserve(cand.size() + chain.size() - 1);
                    merged.insert(merged.end(), cand.begin(), cand.end() - 1);
                    merged.insert(merged.end(), chain.begin(), chain.end());
                    chain = std::move(merged);
                    used[j] = true;
                    progress = true;
                    break;
                } else if (fp_eq(chain.front(), cand.front())) {
                    std::vector<FixedPoint> merged;
                    merged.reserve(cand.size() + chain.size() - 1);
                    for (std::size_t k = cand.size(); k-- > 1;) {
                        merged.push_back(cand[k]);
                    }
                    merged.insert(merged.end(), chain.begin(), chain.end());
                    chain = std::move(merged);
                    used[j] = true;
                    progress = true;
                    break;
                }
            }
        }
        if (chain.size() >= 4 && fp_eq(chain.front(), chain.back())) {
            rings.push_back(std::move(chain));
        }
    }
    return rings;
}

// ============================================================================
// Tag / OSM classification helpers
// ============================================================================

using TagMap = std::unordered_map<std::string, std::string>;

TagMap extract_tags(const osmium::TagList& tl) {
    TagMap m;
    m.reserve(tl.size() * 2 + 1);
    for (const auto& t : tl) {
        m.emplace(t.key(), t.value());
    }
    return m;
}

std::optional<std::string_view> find_tag(const osmium::TagList& tl, std::string_view key) {
    for (const auto& t : tl) {
        if (std::string_view(t.key()) == key) {
            return std::string_view(t.value());
        }
    }
    return std::nullopt;
}

[[maybe_unused]] bool has_tag(const osmium::TagList& tl, std::string_view key) {
    for (const auto& t : tl) {
        if (std::string_view(t.key()) == key) {
            return true;
        }
    }
    return false;
}

std::string_view get_tag_or_empty(const osmium::TagList& tl, std::string_view key) {
    for (const auto& t : tl) {
        if (std::string_view(t.key()) == key) {
            return std::string_view(t.value());
        }
    }
    return {};
}

std::string_view get_tag_or_empty(const TagMap& tags, const char* key) {
    auto it = tags.find(key);
    return it == tags.end() ? std::string_view{} : std::string_view(it->second);
}

template <typename TagContainer>
std::string_view first_non_empty(const TagContainer& tags, const char* k1, const char* k2) {
    std::string_view v1 = get_tag_or_empty(tags, k1);
    if (!v1.empty()) return v1;
    return get_tag_or_empty(tags, k2);
}

template <typename TagContainer>
int area_style(const TagContainer& tags) {
    std::string_view natural = get_tag_or_empty(tags, "natural");
    std::string_view waterway = get_tag_or_empty(tags, "waterway");
    std::string_view landuse = get_tag_or_empty(tags, "landuse");
    std::string_view leisure = get_tag_or_empty(tags, "leisure");
    if (natural == "water" || waterway == "riverbank" || waterway == "water" || landuse == "reservoir") {
        return 93;
    }
    if (landuse == "forest" || natural == "wood" || landuse == "grass" ||
        landuse == "meadow" || leisure == "park" || leisure == "garden" || leisure == "golf_course") {
        return 103;
    }
    std::string_view building = get_tag_or_empty(tags, "building");
    if (!building.empty() && building != "no") {
        return 177;
    }
    return -1;
}

int minimap_road_style(std::string_view hw) {
    if (hw == "motorway") return 0;
    if (hw == "trunk") return 1;
    if (hw == "motorway_link" || hw == "trunk_link") return 2;
    if (hw == "primary") return 3;
    if (hw == "secondary") return 4;
    if (hw == "primary_link" || hw == "secondary_link" || hw == "tertiary_link") return 5;
    if (hw == "tertiary" || hw == "unclassified" || hw == "residential" || hw == "living_street") return 6;
    if (hw == "service") return 8;
    return -1;
}

int place_minimap_style(std::string_view place) {
    if (place == "city") return 68;
    if (place == "town") return 69;
    if (place == "suburb") return 71;
    if (place == "village") return 73;
    return -1;
}

int place_fallback_rank(std::string_view place) {
    if (place == "city") return 0;
    if (place == "town") return 1;
    if (place == "village") return 2;
    if (place == "suburb") return 3;
    if (place == "hamlet") return 4;
    return -1;
}

bool is_non_navigable_poi_val(std::string_view v) {
    return v == "bench" || v == "waste_basket" || v == "recycling" || v == "vending_machine" ||
           v == "post_box" || v == "bicycle_parking" || v == "drinking_water" ||
           v == "picnic_table" || v == "bbq" || v == "clock" || v == "dog_bin" || v == "hunting_stand";
}

template <typename TagContainer>
bool detect_poi_category(const TagContainer& tags, std::string& cat_key, std::string& cat_val) {
    std::string_view amenity = get_tag_or_empty(tags, "amenity");
    if (!amenity.empty() && is_non_navigable_poi_val(amenity)) {
        return false;
    }
    std::string_view leisure = get_tag_or_empty(tags, "leisure");
    if (!leisure.empty() && is_non_navigable_poi_val(leisure)) {
        return false;
    }
    static constexpr const char* kPoiKeys[] = {
        "amenity", "shop", "tourism", "leisure", "historic", "healthcare", "office", "craft"
    };
    for (const char* k : kPoiKeys) {
        std::string_view v = get_tag_or_empty(tags, k);
        if (!v.empty()) {
            cat_key = k;
            cat_val = std::string(v);
            return true;
        }
    }
    std::string_view aeroway = get_tag_or_empty(tags, "aeroway");
    if (aeroway == "aerodrome") {
        cat_key = "aeroway";
        cat_val = std::string(aeroway);
        return true;
    }
    std::string_view railway = get_tag_or_empty(tags, "railway");
    if (railway == "station" || railway == "subway_entrance" || railway == "halt") {
        cat_key = "railway";
        cat_val = std::string(railway);
        return true;
    }
    std::string_view highway = get_tag_or_empty(tags, "highway");
    if (highway == "rest_area" || highway == "services") {
        cat_key = "highway";
        cat_val = std::string(highway);
        return true;
    }
    if (get_tag_or_empty(tags, "natural") == "beach") {
        cat_key = "natural";
        cat_val = "beach";
        return true;
    }
    if (get_tag_or_empty(tags, "barrier") == "border_control") {
        cat_key = "barrier";
        cat_val = "border_control";
        return true;
    }
    if (get_tag_or_empty(tags, "landuse") == "military") {
        cat_key = "landuse";
        cat_val = "military";
        return true;
    }
    return false;
}

int parse_house_number(std::string_view raw) {
    std::string s = trim_str(raw);
    if (s.empty()) return -1;
    std::size_t i = 0;
    while (i < s.size() && std::isdigit(static_cast<unsigned char>(s[i]))) {
        ++i;
    }
    if (i == 0) return -1;
    try {
        int val = std::stoi(s.substr(0, i));
        return (val >= 1 && val <= 65535) ? val : -1;
    } catch (...) {
        return -1;
    }
}

bool is_digits(std::string_view s, std::size_t off, std::size_t len) {
    if (off + len > s.size()) return false;
    for (std::size_t i = 0; i < len; ++i) {
        if (!std::isdigit(static_cast<unsigned char>(s[off + i]))) return false;
    }
    return true;
}

std::string normalize_postcode(std::string_view raw, const std::string& norm_country) {
    std::string s = to_upper_ascii(trim_str(raw));
    if (s.empty()) return "";
    if (norm_country == "USA") {
        if (s.size() >= 5 && is_digits(s, 0, 5)) {
            if (s.size() == 5) return s;
            if (s[5] == '-' && s.size() == 10 && is_digits(s, 6, 4)) {
                return s.substr(0, 5);
            }
        }
        return "";
    }
    if (s.size() < 2 || s.size() > 16) return "";
    for (char c : s) {
        if (!((c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || c == ' ' || c == '-')) {
            return "";
        }
    }
    return s;
}

std::string normalize_postcode_list(std::string_view raw, const std::string& norm_country) {
    if (raw.empty()) return "";
    std::string out;
    std::size_t start = 0;
    while (start <= raw.size()) {
        std::size_t semi = raw.find(';', start);
        std::string_view tok = (semi == std::string_view::npos) ? raw.substr(start) : raw.substr(start, semi - start);
        std::string norm = normalize_postcode(tok, norm_country);
        if (!norm.empty()) {
            if (!out.empty()) out.push_back(';');
            out += norm;
        }
        if (semi == std::string_view::npos) break;
        start = semi + 1;
    }
    return out;
}

std::string normalize_route_relation_ref(std::string_view network, std::string_view ref) {
    std::string r = trim_str(ref);
    if (r.empty()) return "";
    std::string net_up = to_upper_ascii(network);
    std::string r_up = to_upper_ascii(r);
    if (net_up == "US:I" && r_up.rfind("I ", 0) != 0) {
        return "I " + r;
    }
    if (net_up == "US:US" && r_up.rfind("US ", 0) != 0) {
        return "US " + r;
    }
    if (net_up.rfind("US:", 0) == 0 && net_up.size() == 5) {
        std::string st = net_up.substr(3);
        if (r_up.rfind(st + " ", 0) != 0) {
            return st + " " + r;
        }
    }
    return r;
}

std::string first_semicolon_token(std::string_view raw) {
    std::size_t start = 0;
    while (start <= raw.size()) {
        std::size_t semi = raw.find(';', start);
        std::string part = trim_str((semi == std::string_view::npos) ? raw.substr(start) : raw.substr(start, semi - start));
        if (!part.empty()) return part;
        if (semi == std::string_view::npos) break;
        start = semi + 1;
    }
    return "";
}

template <typename TagContainer>
std::string resolve_link_ref(const TagContainer& tags) {
    std::string dest = first_semicolon_token(get_tag_or_empty(tags, "destination"));
    std::string dest_ref = first_semicolon_token(get_tag_or_empty(tags, "destination:ref"));
    if (!dest.empty() && !dest_ref.empty()) {
        return dest + " (" + dest_ref + ")";
    }
    if (!dest_ref.empty()) return dest_ref;
    if (!dest.empty()) return dest;
    std::string jref = trim_str(get_tag_or_empty(tags, "junction:ref"));
    return jref.empty() ? "" : ("Exit " + jref);
}

FixedPoint centroid_of_points(const std::vector<FixedPoint>& pts) {
    if (pts.empty()) return FixedPoint{0, 0};
    std::size_t n = (pts.size() > 2 && fp_eq(pts.front(), pts.back())) ? pts.size() - 1 : pts.size();
    std::int64_t sum_lat = 0;
    std::int64_t sum_lon = 0;
    for (std::size_t i = 0; i < n; ++i) {
        sum_lat += pts[i].lat_e5;
        sum_lon += pts[i].lon_e5;
    }
    return FixedPoint{
        static_cast<std::int32_t>(std::llround(static_cast<double>(sum_lat) / static_cast<double>(n))),
        static_cast<std::int32_t>(std::llround(static_cast<double>(sum_lon) / static_cast<double>(n)))
    };
}

std::vector<FixedPoint> prune_collinear(const std::vector<FixedPoint>& pts, double max_perp_e5) {
    std::size_t n = pts.size();
    if (n <= 2) return pts;
    std::vector<FixedPoint> out;
    out.reserve(n);
    out.push_back(pts[0]);
    const double max_sq = max_perp_e5 * max_perp_e5;
    for (std::size_t i = 1; i + 1 < n; ++i) {
        const FixedPoint& a = out.back();
        const FixedPoint& b = pts[i];
        const FixedPoint& c = pts[i + 1];
        double dx = static_cast<double>(c.lon_e5 - a.lon_e5);
        double dy = static_cast<double>(c.lat_e5 - a.lat_e5);
        double len_sq = dx * dx + dy * dy;
        if (len_sq == 0.0) continue;
        double cross = static_cast<double>(b.lon_e5 - a.lon_e5) * dy -
                       static_cast<double>(b.lat_e5 - a.lat_e5) * dx;
        if ((cross * cross) / len_sq > max_sq) {
            out.push_back(b);
        }
    }
    out.push_back(pts.back());
    return out;
}

// Serialization helpers for temporary routable_ways_tmp.bin & addr_raw_tmp.bin
template <typename T>
void write_pod(std::ofstream& os, const T& v) {
    os.write(reinterpret_cast<const char*>(&v), sizeof(T));
}

void write_str(std::ofstream& os, const std::string& s) {
    std::uint32_t len = static_cast<std::uint32_t>(s.size());
    write_pod(os, len);
    if (len > 0) os.write(s.data(), static_cast<std::streamsize>(len));
}

template <typename T>
bool read_pod(std::ifstream& is, T& v) {
    return static_cast<bool>(is.read(reinterpret_cast<char*>(&v), sizeof(T)));
}

bool read_str(std::ifstream& is, std::string& s) {
    std::uint32_t len = 0;
    if (!read_pod(is, len)) return false;
    s.resize(len);
    if (len > 0 && !is.read(s.data(), static_cast<std::streamsize>(len))) return false;
    return true;
}

struct RelMember {
    char type; // 'n', 'w', 'r'
    std::int64_t ref;
    std::string role;
};

struct RelRecord {
    std::int64_t id;
    TagMap tags;
    std::vector<RelMember> members;
};

void write_rel_record(std::ofstream& out, std::uint8_t kind, const RelRecord& rel) {
    write_pod(out, kind);
    write_pod(out, rel.id);
    std::uint32_t tag_cnt = static_cast<std::uint32_t>(rel.tags.size());
    write_pod(out, tag_cnt);
    for (const auto& [k, v] : rel.tags) {
        write_str(out, k);
        write_str(out, v);
    }
    std::uint32_t mem_cnt = static_cast<std::uint32_t>(rel.members.size());
    write_pod(out, mem_cnt);
    for (const auto& m : rel.members) {
        write_pod(out, m.type);
        write_pod(out, m.ref);
        write_str(out, m.role);
    }
}

bool read_rel_record(std::ifstream& in, std::uint8_t& kind, RelRecord& rel) {
    if (!read_pod(in, kind)) return false;
    if (!read_pod(in, rel.id)) return false;
    std::uint32_t tag_cnt = 0;
    if (!read_pod(in, tag_cnt)) return false;
    rel.tags.clear();
    rel.tags.reserve(tag_cnt);
    for (std::uint32_t i = 0; i < tag_cnt; ++i) {
        std::string k, v;
        if (!read_str(in, k) || !read_str(in, v)) return false;
        rel.tags.emplace(std::move(k), std::move(v));
    }
    std::uint32_t mem_cnt = 0;
    if (!read_pod(in, mem_cnt)) return false;
    rel.members.clear();
    rel.members.reserve(mem_cnt);
    for (std::uint32_t i = 0; i < mem_cnt; ++i) {
        RelMember m{};
        if (!read_pod(in, m.type) || !read_pod(in, m.ref) || !read_str(in, m.role)) return false;
        rel.members.push_back(std::move(m));
    }
    return true;
}

} // namespace

// ============================================================================
// AdminSpatialIndex
// ============================================================================

struct AdminSpatialIndex::Impl {
    struct SlabRing {
        std::vector<FixedPoint> pts;
        std::int32_t min_lat = std::numeric_limits<std::int32_t>::max();
        std::int32_t max_lat = std::numeric_limits<std::int32_t>::min();
        std::int32_t min_lon = std::numeric_limits<std::int32_t>::max();
        std::int32_t max_lon = std::numeric_limits<std::int32_t>::min();

        bool contains(std::int32_t lat_e5, std::int32_t lon_e5) const {
            if (lat_e5 < min_lat || lat_e5 > max_lat || lon_e5 < min_lon || lon_e5 > max_lon) {
                return false;
            }
            return point_in_ring(lat_e5, lon_e5, pts);
        }
    };

    struct BoundaryEntry {
        int admin_level = 0;
        std::string name;
        std::string iso;
        std::vector<SlabRing> outer_rings;
        std::vector<SlabRing> inner_rings;
        std::int32_t min_lat = std::numeric_limits<std::int32_t>::max();
        std::int32_t max_lat = std::numeric_limits<std::int32_t>::min();
        std::int32_t min_lon = std::numeric_limits<std::int32_t>::max();
        std::int32_t max_lon = std::numeric_limits<std::int32_t>::min();
        double area = 0.0;
    };

    struct PlaceEntry {
        std::string name;
        std::int32_t lat_e5 = 0;
        std::int32_t lon_e5 = 0;
        int rank = 0;
    };

    std::vector<BoundaryEntry> boundaries;
    std::vector<PlaceEntry> places;
    std::unordered_map<std::uint64_t, std::vector<std::uint32_t>> boundary_grid;
    std::vector<std::uint32_t> global_boundaries;
    std::unordered_map<std::uint64_t, std::vector<std::uint32_t>> place_grid;

    bool point_in_boundary(std::int32_t lat_e5, std::int32_t lon_e5, const BoundaryEntry& b) const {
        if (lat_e5 < b.min_lat || lat_e5 > b.max_lat || lon_e5 < b.min_lon || lon_e5 > b.max_lon) {
            return false;
        }
        bool in_outer = false;
        for (const auto& ring : b.outer_rings) {
            if (ring.contains(lat_e5, lon_e5)) {
                in_outer = true;
                break;
            }
        }
        if (!in_outer) return false;
        for (const auto& ring : b.inner_rings) {
            if (ring.contains(lat_e5, lon_e5)) {
                return false;
            }
        }
        return true;
    }

    std::string fallback_place_city(std::int32_t lat_e5, std::int32_t lon_e5) const {
        if (places.empty()) return "";
        double cos_lat = std::cos(static_cast<double>(lat_e5) / 100000.0 * (3.14159265358979323846 / 180.0));
        double cos_safe = std::max(0.2, cos_lat);
        std::int32_t d_lon_win = static_cast<std::int32_t>(std::ceil(kPlaceFallbackMaxDistE5 / cos_safe));

        std::int32_t c_lat0 = cell_coord(lat_e5 - kPlaceFallbackMaxDistE5);
        std::int32_t c_lat1 = cell_coord(lat_e5 + kPlaceFallbackMaxDistE5);
        std::int32_t c_lon0 = cell_coord(lon_e5 - d_lon_win);
        std::int32_t c_lon1 = cell_coord(lon_e5 + d_lon_win);

        double best_dist_sq = static_cast<double>(kPlaceFallbackMaxDistE5) * static_cast<double>(kPlaceFallbackMaxDistE5);
        const PlaceEntry* best = nullptr;

        for (std::int32_t clat = c_lat0; clat <= c_lat1; ++clat) {
            for (std::int32_t clon = c_lon0; clon <= c_lon1; ++clon) {
                auto it = place_grid.find(grid_key(clat, clon));
                if (it == place_grid.end()) continue;
                for (std::uint32_t idx : it->second) {
                    const PlaceEntry& pn = places[idx];
                    double d_lat = static_cast<double>(pn.lat_e5 - lat_e5);
                    double d_lon = static_cast<double>(pn.lon_e5 - lon_e5) * cos_lat;
                    double dist_sq = d_lat * d_lat + d_lon * d_lon;
                    if (dist_sq < best_dist_sq ||
                        (dist_sq == best_dist_sq && best != nullptr && pn.rank < best->rank)) {
                        best_dist_sq = dist_sq;
                        best = &pn;
                    }
                }
            }
        }
        return best ? best->name : "";
    }
};

AdminSpatialIndex::AdminSpatialIndex() : impl_(std::make_unique<Impl>()) {}
AdminSpatialIndex::~AdminSpatialIndex() = default;
AdminSpatialIndex::AdminSpatialIndex(AdminSpatialIndex&&) noexcept = default;
AdminSpatialIndex& AdminSpatialIndex::operator=(AdminSpatialIndex&&) noexcept = default;

void AdminSpatialIndex::add_boundary(
    int admin_level,
    const std::string& name,
    const std::string& iso,
    std::vector<std::vector<FixedPoint>> outer_rings,
    std::vector<std::vector<FixedPoint>> inner_rings) {
    if (outer_rings.empty()) return;
    Impl::BoundaryEntry entry;
    entry.admin_level = admin_level;
    entry.name = collapse_spaces(name);
    entry.iso = trim_str(iso);
    auto decimate_ring = [](std::vector<FixedPoint>&& pts) {
        if (pts.size() <= 16) return std::move(pts);
        std::vector<FixedPoint> out;
        out.reserve(std::min<std::size_t>(pts.size(), 256));
        out.push_back(pts.front());
        constexpr std::int64_t kMinStepSq = 150LL * 150LL; // ~150m in e5 units
        FixedPoint last = pts.front();
        for (std::size_t i = 1; i + 1 < pts.size(); ++i) {
            std::int64_t dlat = static_cast<std::int64_t>(pts[i].lat_e5) - last.lat_e5;
            std::int64_t dlon = static_cast<std::int64_t>(pts[i].lon_e5) - last.lon_e5;
            if (dlat * dlat + dlon * dlon >= kMinStepSq) {
                out.push_back(pts[i]);
                last = pts[i];
            }
        }
        out.push_back(pts.back());
        if (out.size() < 4 && pts.size() >= 4) {
            return std::move(pts);
        }
        return out;
    };
    auto make_slab_ring = [&](std::vector<FixedPoint>&& raw_pts) {
        std::vector<FixedPoint> pts = decimate_ring(std::move(raw_pts));
        Impl::SlabRing sr;
        for (const auto& pt : pts) {
            sr.min_lat = std::min(sr.min_lat, pt.lat_e5);
            sr.max_lat = std::max(sr.max_lat, pt.lat_e5);
            sr.min_lon = std::min(sr.min_lon, pt.lon_e5);
            sr.max_lon = std::max(sr.max_lon, pt.lon_e5);
        }
        entry.min_lat = std::min(entry.min_lat, sr.min_lat);
        entry.max_lat = std::max(entry.max_lat, sr.max_lat);
        entry.min_lon = std::min(entry.min_lon, sr.min_lon);
        entry.max_lon = std::max(entry.max_lon, sr.max_lon);
        sr.pts = std::move(pts);
        sr.pts.shrink_to_fit();
        return sr;
    };
    entry.outer_rings.reserve(outer_rings.size());
    for (auto& ring : outer_rings) {
        entry.area += ring_abs_area(ring);
        entry.outer_rings.push_back(make_slab_ring(std::move(ring)));
    }
    entry.inner_rings.reserve(inner_rings.size());
    for (auto& ring : inner_rings) {
        entry.area = std::max(0.0, entry.area - ring_abs_area(ring));
        entry.inner_rings.push_back(make_slab_ring(std::move(ring)));
    }
    impl_->boundaries.push_back(std::move(entry));
}

void AdminSpatialIndex::add_place_point(const std::string& name, std::int32_t lat_e5, std::int32_t lon_e5, int rank) {
    if (name.empty()) return;
    impl_->places.push_back(Impl::PlaceEntry{collapse_spaces(name), lat_e5, lon_e5, rank});
}

std::size_t AdminSpatialIndex::boundary_count() const {
    return impl_->boundaries.size();
}

bool AdminSpatialIndex::save_bounds_file(const std::string& path) const {
    std::ofstream out(path, std::ios::binary | std::ios::trunc);
    if (!out.is_open()) return false;

    const char magic[4] = {'O', 'S', 'M', 'B'};
    std::uint32_t version = 1;
    std::uint32_t count = static_cast<std::uint32_t>(impl_->boundaries.size());
    out.write(magic, 4);
    out.write(reinterpret_cast<const char*>(&version), sizeof(version));
    out.write(reinterpret_cast<const char*>(&count), sizeof(count));

    auto write_str = [&](const std::string& s) {
        std::uint16_t len = static_cast<std::uint16_t>(std::min<std::size_t>(s.size(), 65535));
        out.write(reinterpret_cast<const char*>(&len), sizeof(len));
        if (len > 0) out.write(s.data(), len);
    };
    auto write_rings = [&](const std::vector<Impl::SlabRing>& rings) {
        std::uint32_t rcnt = static_cast<std::uint32_t>(rings.size());
        out.write(reinterpret_cast<const char*>(&rcnt), sizeof(rcnt));
        for (const auto& r : rings) {
            std::uint32_t pcnt = static_cast<std::uint32_t>(r.pts.size());
            out.write(reinterpret_cast<const char*>(&pcnt), sizeof(pcnt));
            for (const auto& pt : r.pts) {
                out.write(reinterpret_cast<const char*>(&pt.lat_e5), sizeof(pt.lat_e5));
                out.write(reinterpret_cast<const char*>(&pt.lon_e5), sizeof(pt.lon_e5));
            }
        }
    };

    for (const auto& b : impl_->boundaries) {
        std::int32_t lvl = static_cast<std::int32_t>(b.admin_level);
        out.write(reinterpret_cast<const char*>(&lvl), sizeof(lvl));
        write_str(b.name);
        write_str(b.iso);
        write_rings(b.outer_rings);
        write_rings(b.inner_rings);
    }
    return out.good();
}

bool AdminSpatialIndex::load_bounds_file(const std::string& path) {
    std::ifstream in(path, std::ios::binary);
    if (!in.is_open()) return false;

    char magic[4] = {};
    in.read(magic, 4);
    if (in.gcount() == 4 && magic[0] == 'O' && magic[1] == 'S' && magic[2] == 'M' && magic[3] == 'B') {
        std::uint32_t version = 0, count = 0;
        in.read(reinterpret_cast<char*>(&version), sizeof(version));
        in.read(reinterpret_cast<char*>(&count), sizeof(count));
        if (!in.good() || version != 1) return false;

        auto read_str = [&](std::string& s) -> bool {
            std::uint16_t len = 0;
            in.read(reinterpret_cast<char*>(&len), sizeof(len));
            if (!in.good()) return false;
            s.resize(len);
            if (len > 0) in.read(s.data(), len);
            return in.good();
        };
        auto read_rings = [&](std::vector<std::vector<FixedPoint>>& rings) -> bool {
            std::uint32_t rcnt = 0;
            in.read(reinterpret_cast<char*>(&rcnt), sizeof(rcnt));
            if (!in.good()) return false;
            rings.resize(rcnt);
            for (std::uint32_t ri = 0; ri < rcnt; ++ri) {
                std::uint32_t pcnt = 0;
                in.read(reinterpret_cast<char*>(&pcnt), sizeof(pcnt));
                if (!in.good()) return false;
                rings[ri].resize(pcnt);
                for (std::uint32_t pi = 0; pi < pcnt; ++pi) {
                    in.read(reinterpret_cast<char*>(&rings[ri][pi].lat_e5), sizeof(std::int32_t));
                    in.read(reinterpret_cast<char*>(&rings[ri][pi].lon_e5), sizeof(std::int32_t));
                }
                if (!in.good()) return false;
            }
            return true;
        };

        for (std::uint32_t i = 0; i < count; ++i) {
            std::int32_t lvl = 0;
            in.read(reinterpret_cast<char*>(&lvl), sizeof(lvl));
            std::string name, iso;
            std::vector<std::vector<FixedPoint>> outers, inners;
            if (!in.good() || !read_str(name) || !read_str(iso) ||
                !read_rings(outers) || !read_rings(inners)) {
                return false;
            }
            add_boundary(lvl, name, iso, std::move(outers), std::move(inners));
        }
        return true;
    }

    // Fallback: treat as an .osm.pbf containing boundary=administrative relations
    in.close();
    std::string work_dir = "/tmp/osm2sync-bounds-load";
    std::error_code ec;
    std::filesystem::create_directories(work_dir, ec);
    MmapNodeStore ns(work_dir + "/nodes.bin");
    std::unordered_set<std::int64_t> rel_ways;
    struct BRel {
        int level = 8;
        std::string name;
        std::string iso;
        std::vector<std::pair<std::int64_t, std::string>> members;
    };
    std::vector<BRel> rels;

    struct PbfPass1 : public osmium::handler::Handler {
        MmapNodeStore& ns;
        std::unordered_set<std::int64_t>& rel_ways;
        std::vector<BRel>& rels;
        PbfPass1(MmapNodeStore& n, std::unordered_set<std::int64_t>& rw, std::vector<BRel>& r)
            : ns(n), rel_ways(rw), rels(r) {}
        void node(const osmium::Node& n) {
            if (n.location().valid()) {
                ns.put(n.id(),
                       static_cast<std::int32_t>(std::llround(n.location().lat() * 1e5)),
                       static_cast<std::int32_t>(std::llround(n.location().lon() * 1e5)));
            }
        }
        void relation(const osmium::Relation& r) {
            const char* bval = r.tags().get_value_by_key("boundary");
            if (!bval) return;
            std::string bs(bval);
            if (bs != "administrative" && bs != "census") return;
            BRel br;
            if (bs == "census") {
                br.level = 9;
            } else {
                const char* al = r.tags().get_value_by_key("admin_level");
                std::string als = al ? al : "";
                if (als == "2") br.level = 2;
                else if (als == "4") br.level = 4;
                else if (als == "6") br.level = 6;
                else if (als == "8" || als == "9") br.level = 8;
                else return;
            }
            const char* iso3 = r.tags().get_value_by_key("ISO3166-1:alpha3");
            const char* iso2_1 = r.tags().get_value_by_key("ISO3166-1:alpha2");
            if (iso3) br.iso = iso3;
            else if (iso2_1) br.iso = RoutingSemantics::normalize_country_code(iso2_1);
            const char* nm = r.tags().get_value_by_key("name");
            br.name = nm ? nm : "";
            if (br.level == 4) {
                const char* iso2 = r.tags().get_value_by_key("ISO3166-2");
                std::string i2 = iso2 ? iso2 : "";
                if (br.iso.empty() && i2.size() >= 3 && i2[2] == '-') {
                    br.iso = RoutingSemantics::normalize_country_code(i2.substr(0, 2));
                }
                std::string nst = RoutingSemantics::normalize_state_code(!i2.empty() ? i2 : br.name, br.iso);
                if (!nst.empty()) br.name = nst;
            }
            for (const auto& m : r.members()) {
                if (m.type() == osmium::item_type::way) {
                    rel_ways.insert(m.ref());
                    br.members.emplace_back(m.ref(), m.role());
                }
            }
            if (!br.members.empty()) rels.push_back(std::move(br));
        }
    };

    try {
        PbfPass1 h1(ns, rel_ways, rels);
        osmium::io::Reader r1(path, osmium::osm_entity_bits::node | osmium::osm_entity_bits::relation);
        osmium::apply(r1, h1);
        r1.close();
        ns.finish_writes();

        std::unordered_map<std::int64_t, std::vector<FixedPoint>> way_pts;
        struct PbfPass2 : public osmium::handler::Handler {
            MmapNodeStore& ns;
            const std::unordered_set<std::int64_t>& rel_ways;
            std::unordered_map<std::int64_t, std::vector<FixedPoint>>& way_pts;
            PbfPass2(MmapNodeStore& n, const std::unordered_set<std::int64_t>& rw,
                     std::unordered_map<std::int64_t, std::vector<FixedPoint>>& wp)
                : ns(n), rel_ways(rw), way_pts(wp) {}
            void way(const osmium::Way& w) {
                if (rel_ways.find(w.id()) == rel_ways.end()) return;
                std::vector<FixedPoint> pts;
                pts.reserve(w.nodes().size());
                for (const auto& nr : w.nodes()) {
                    FixedPoint fp{};
                    if (ns.get(nr.ref(), fp)) pts.push_back(fp);
                }
                if (pts.size() >= 2) way_pts.emplace(w.id(), std::move(pts));
            }
        };
        PbfPass2 h2(ns, rel_ways, way_pts);
        osmium::io::Reader r2(path, osmium::osm_entity_bits::way);
        osmium::apply(r2, h2);
        r2.close();

        for (const auto& rel : rels) {
            std::vector<std::vector<FixedPoint>> ow, iw;
            bool ok = true;
            for (const auto& [wid, role] : rel.members) {
                auto it = way_pts.find(wid);
                if (it == way_pts.end()) { ok = false; break; }
                if (role == "inner") iw.push_back(it->second);
                else ow.push_back(it->second);
            }
            if (!ok) continue;
            auto outers = merge_rings(std::move(ow));
            if (outers.empty()) continue;
            auto inners = merge_rings(std::move(iw));
            add_boundary(rel.level, rel.name, rel.iso, std::move(outers), std::move(inners));
        }
    } catch (...) {
        std::filesystem::remove_all(work_dir, ec);
        return false;
    }
    std::filesystem::remove_all(work_dir, ec);
    return true;
}

void AdminSpatialIndex::build_index() {
    impl_->boundary_grid.clear();
    impl_->global_boundaries.clear();
    impl_->place_grid.clear();

    for (std::uint32_t idx = 0; idx < impl_->boundaries.size(); ++idx) {
        const auto& b = impl_->boundaries[idx];
        std::int32_t c_lat0 = cell_coord(b.min_lat);
        std::int32_t c_lat1 = cell_coord(b.max_lat);
        std::int32_t c_lon0 = cell_coord(b.min_lon);
        std::int32_t c_lon1 = cell_coord(b.max_lon);
        std::int64_t span = static_cast<std::int64_t>(c_lat1 - c_lat0 + 1) *
                            static_cast<std::int64_t>(c_lon1 - c_lon0 + 1);
        if (span > 64) {
            impl_->global_boundaries.push_back(idx);
        } else {
            for (std::int32_t clat = c_lat0; clat <= c_lat1; ++clat) {
                for (std::int32_t clon = c_lon0; clon <= c_lon1; ++clon) {
                    impl_->boundary_grid[grid_key(clat, clon)].push_back(idx);
                }
            }
        }
    }

    for (std::uint32_t idx = 0; idx < impl_->places.size(); ++idx) {
        const auto& p = impl_->places[idx];
        impl_->place_grid[grid_key(cell_coord(p.lat_e5), cell_coord(p.lon_e5))].push_back(idx);
    }
}

AdminSpatialIndex::AdminInfo AdminSpatialIndex::lookup(std::int32_t lat_e5, std::int32_t lon_e5) const {
    AdminInfo info;
    double best_city_area = std::numeric_limits<double>::max();
    int best_city_level = 99;

    auto check_candidate = [&](std::uint32_t idx) {
        const auto& b = impl_->boundaries[idx];
        if (!impl_->point_in_boundary(lat_e5, lon_e5, b)) return;
        if (b.admin_level == 2) {
            if (info.country.empty()) {
                info.country = !b.iso.empty() ? b.iso : b.name;
            }
        } else if (b.admin_level == 4) {
            if (info.state.empty()) info.state = b.name;
        } else if (b.admin_level == 6) {
            if (info.county.empty()) info.county = b.name;
        } else if (b.admin_level == 8 || b.admin_level == 9) {
            if (b.admin_level < best_city_level ||
                (b.admin_level == best_city_level && b.area < best_city_area)) {
                best_city_level = b.admin_level;
                best_city_area = b.area;
                info.city = b.name;
            }
        }
    };

    for (std::uint32_t idx : impl_->global_boundaries) {
        check_candidate(idx);
    }
    auto it = impl_->boundary_grid.find(grid_key(cell_coord(lat_e5), cell_coord(lon_e5)));
    if (it != impl_->boundary_grid.end()) {
        for (std::uint32_t idx : it->second) {
            check_candidate(idx);
        }
    }
    if (info.city.empty()) {
        info.city = impl_->fallback_place_city(lat_e5, lon_e5);
    }
    return info;
}

std::string AdminSpatialIndex::lookup_city(std::int32_t lat_e5, std::int32_t lon_e5) const {
    std::string city;
    double best_area = std::numeric_limits<double>::max();
    int best_level = 99;

    auto check_candidate = [&](std::uint32_t idx) {
        const auto& b = impl_->boundaries[idx];
        if (b.admin_level != 8 && b.admin_level != 9) return;
        if (!impl_->point_in_boundary(lat_e5, lon_e5, b)) return;
        if (b.admin_level < best_level ||
            (b.admin_level == best_level && b.area < best_area)) {
            best_level = b.admin_level;
            best_area = b.area;
            city = b.name;
        }
    };

    for (std::uint32_t idx : impl_->global_boundaries) {
        check_candidate(idx);
    }
    auto it = impl_->boundary_grid.find(grid_key(cell_coord(lat_e5), cell_coord(lon_e5)));
    if (it != impl_->boundary_grid.end()) {
        for (std::uint32_t idx : it->second) {
            check_candidate(idx);
        }
    }
    if (city.empty()) {
        city = impl_->fallback_place_city(lat_e5, lon_e5);
    }
    return city;
}

// ============================================================================
// OsmReader::Result
// ============================================================================

namespace {

std::string format_bucket_file(const std::string& work_dir, const char* prefix, int bucket) {
    char buf[32];
    std::snprintf(buf, sizeof(buf), "_%03d.bin", bucket);
    return (std::filesystem::path(work_dir) / (std::string(prefix) + buf)).string();
}

std::uint64_t hash_addr_key(const AddressPoint& ap) {
    std::uint64_t h = 14695981039346656037ULL;
    auto mix = [&](std::uint64_t v) {
        h ^= v;
        h *= 1099511628211ULL;
    };
    for (char c : ap.street) {
        mix(static_cast<unsigned char>(std::tolower(static_cast<unsigned char>(c))));
    }
    mix(0xff);
    for (char c : ap.house_number) {
        mix(static_cast<unsigned char>(std::tolower(static_cast<unsigned char>(c))));
    }
    mix(static_cast<std::uint64_t>(static_cast<std::int64_t>(ap.lat_e5 / 50)));
    mix(static_cast<std::uint64_t>(static_cast<std::int64_t>(ap.lon_e5 / 50)));
    return h;
}

std::string to_lower_ascii(const std::string& s) {
    std::string out;
    out.reserve(s.size());
    for (unsigned char c : s) {
        out.push_back(static_cast<char>(std::tolower(c)));
    }
    return out;
}

std::uint64_t hash_poi_cell_key(std::int32_t cell_lat, std::int32_t cell_lon, const std::string& name) {
    std::uint64_t h = 14695981039346656037ULL;
    auto mix = [&](std::uint64_t v) {
        h ^= v;
        h *= 1099511628211ULL;
    };
    for (unsigned char c : name) {
        if (std::isalnum(c)) {
            mix(static_cast<unsigned char>(std::tolower(c)));
        }
    }
    mix(0xff);
    mix(static_cast<std::uint64_t>(static_cast<std::int64_t>(cell_lat)));
    mix(static_cast<std::uint64_t>(static_cast<std::int64_t>(cell_lon)));
    return h;
}

bool poi_seen_near(const std::unordered_set<std::uint64_t>& seen,
                   std::int32_t lat_e5, std::int32_t lon_e5, const std::string& name) {
    std::int32_t clat = lat_e5 / 100;
    std::int32_t clon = lon_e5 / 100;
    for (std::int32_t dlat = -1; dlat <= 1; ++dlat) {
        for (std::int32_t dlon = -1; dlon <= 1; ++dlon) {
            if (seen.find(hash_poi_cell_key(clat + dlat, clon + dlon, name)) != seen.end()) {
                return true;
            }
        }
    }
    return false;
}

void mark_poi_seen(std::unordered_set<std::uint64_t>& seen,
                   std::int32_t lat_e5, std::int32_t lon_e5, const std::string& name) {
    seen.insert(hash_poi_cell_key(lat_e5 / 100, lon_e5 / 100, name));
}

bool parse_geojson_point_coords(const std::string& line, double& lat, double& lon) {
    std::size_t cp = line.find("\"coordinates\"");
    if (cp == std::string::npos) return false;
    std::size_t lb = line.find('[', cp);
    std::size_t rb = (lb == std::string::npos) ? std::string::npos : line.find(']', lb);
    if (rb == std::string::npos) return false;
    std::string coords = line.substr(lb + 1, rb - lb - 1);
    std::size_t comma = coords.find(',');
    if (comma == std::string::npos) return false;
    lon = std::strtod(coords.substr(0, comma).c_str(), nullptr);
    lat = std::strtod(coords.substr(comma + 1).c_str(), nullptr);
    return std::isfinite(lat) && std::isfinite(lon) &&
           lat >= -90.0 && lat <= 90.0 && lon >= -180.0 && lon <= 180.0 &&
           !(lat == 0.0 && lon == 0.0);
}

std::string extract_json_str_range(const std::string& line, std::size_t from, std::size_t to, const char* key) {
    std::string pat = std::string("\"") + key + "\"";
    std::size_t p = line.find(pat, from);
    if (p == std::string::npos || p >= to) return {};
    p = line.find(':', p + pat.size());
    if (p == std::string::npos || p >= to) return {};
    ++p;
    while (p < to && (line[p] == ' ' || line[p] == '\t')) ++p;
    if (p >= to || line[p] != '"') return {};
    ++p;
    std::string out;
    while (p < to && line[p] != '"') {
        if (line[p] == '\\' && p + 1 < to) {
            out.push_back(line[p + 1]);
            p += 2;
        } else {
            out.push_back(line[p++]);
        }
    }
    return out;
}

std::string extract_json_str(const std::string& line, const char* key) {
    return extract_json_str_range(line, 0, line.size(), key);
}

bool find_json_object_range(const std::string& line, const char* key, std::size_t& out_start, std::size_t& out_end) {
    std::string pat = std::string("\"") + key + "\"";
    std::size_t p = line.find(pat);
    if (p == std::string::npos) return false;
    p = line.find(':', p + pat.size());
    if (p == std::string::npos) return false;
    ++p;
    while (p < line.size() && (line[p] == ' ' || line[p] == '\t')) ++p;
    if (p >= line.size() || (line[p] != '{' && line[p] != '[')) return false;
    char open_ch = line[p];
    char close_ch = (open_ch == '{') ? '}' : ']';
    int depth = 0;
    bool in_str = false;
    for (std::size_t i = p; i < line.size(); ++i) {
        char c = line[i];
        if (c == '\\' && in_str) {
            ++i;
            continue;
        }
        if (c == '"') {
            in_str = !in_str;
            continue;
        }
        if (in_str) continue;
        if (c == open_ch) ++depth;
        else if (c == close_ch) {
            --depth;
            if (depth == 0) {
                out_start = p;
                out_end = i + 1;
                return true;
            }
        }
    }
    return false;
}

std::string extract_json_first_array_str(const std::string& line, const char* key) {
    std::size_t s = 0, e = 0;
    if (!find_json_object_range(line, key, s, e)) return {};
    std::size_t q1 = line.find('"', s + 1);
    if (q1 == std::string::npos || q1 >= e) return {};
    ++q1;
    std::string out;
    while (q1 < e && line[q1] != '"') {
        if (line[q1] == '\\' && q1 + 1 < e) {
            out.push_back(line[q1 + 1]);
            q1 += 2;
        } else {
            out.push_back(line[q1++]);
        }
    }
    return out;
}

bool extract_json_number(const std::string& line, const char* key, double& out) {
    std::string pat = std::string("\"") + key + "\"";
    std::size_t p = line.find(pat);
    if (p == std::string::npos) return false;
    p = line.find(':', p + pat.size());
    if (p == std::string::npos) return false;
    ++p;
    while (p < line.size() && (line[p] == ' ' || line[p] == '\t')) ++p;
    if (p >= line.size() || (!std::isdigit(static_cast<unsigned char>(line[p])) && line[p] != '-' && line[p] != '.')) {
        return false;
    }
    char* endp = nullptr;
    out = std::strtod(line.c_str() + p, &endp);
    return endp != (line.c_str() + p) && std::isfinite(out);
}

template <typename Fn>
void for_each_input_file(const std::vector<std::string>& paths,
                         const std::vector<std::string>& exts,
                         Fn&& fn) {
    auto has_allowed_ext = [&](const std::filesystem::path& p) {
        std::string ext = to_lower_ascii(p.extension().string());
        for (const auto& e : exts) {
            if (ext == e) return true;
        }
        return false;
    };
    for (const auto& raw_path : paths) {
        std::error_code ec;
        std::filesystem::path p(raw_path);
        if (std::filesystem::is_directory(p, ec)) {
            for (const auto& ent : std::filesystem::recursive_directory_iterator(p, ec)) {
                if (!ent.is_regular_file(ec)) continue;
                if (has_allowed_ext(ent.path())) {
                    fn(ent.path());
                }
            }
        } else if (std::filesystem::is_regular_file(p, ec)) {
            fn(p);
        }
    }
}

std::pair<std::string, std::string> map_overture_category_to_osm(const std::string& raw_cat) {
    std::string c = to_lower_ascii(trim_str(raw_cat));
    if (c.empty()) return {"amenity", "restaurant"};
    static const std::unordered_map<std::string, std::pair<std::string, std::string>> kExact = {
        {"restaurant", {"amenity", "restaurant"}},
        {"american_restaurant", {"amenity", "restaurant"}},
        {"breakfast_and_brunch_restaurant", {"amenity", "restaurant"}},
        {"diner", {"amenity", "restaurant"}},
        {"steakhouse", {"amenity", "restaurant"}},
        {"seafood_restaurant", {"amenity", "restaurant"}},
        {"italian_restaurant", {"amenity", "restaurant"}},
        {"mexican_restaurant", {"amenity", "restaurant"}},
        {"chinese_restaurant", {"amenity", "restaurant"}},
        {"japanese_restaurant", {"amenity", "restaurant"}},
        {"pizza_restaurant", {"amenity", "restaurant"}},
        {"fast_food_restaurant", {"amenity", "fast_food"}},
        {"burger_restaurant", {"amenity", "fast_food"}},
        {"sandwich_shop", {"amenity", "fast_food"}},
        {"cafe", {"amenity", "cafe"}},
        {"coffee_shop", {"amenity", "cafe"}},
        {"bakery", {"shop", "bakery"}},
        {"ice_cream_shop", {"amenity", "ice_cream"}},
        {"bar", {"amenity", "bar"}},
        {"pub", {"amenity", "pub"}},
        {"brewery", {"amenity", "pub"}},
        {"gas_station", {"amenity", "fuel"}},
        {"ev_charging_station", {"amenity", "charging_station"}},
        {"car_wash", {"amenity", "car_wash"}},
        {"automotive_repair", {"shop", "car_repair"}},
        {"auto_repair", {"shop", "car_repair"}},
        {"car_dealer", {"shop", "car"}},
        {"auto_parts_store", {"shop", "car_parts"}},
        {"tire_dealer", {"shop", "tyres"}},
        {"parking", {"amenity", "parking"}},
        {"grocery_store", {"shop", "supermarket"}},
        {"supermarket", {"shop", "supermarket"}},
        {"convenience_store", {"shop", "convenience"}},
        {"pharmacy", {"amenity", "pharmacy"}},
        {"drugstore", {"amenity", "pharmacy"}},
        {"hospital", {"amenity", "hospital"}},
        {"medical_center", {"amenity", "clinic"}},
        {"clinic", {"amenity", "clinic"}},
        {"dentist", {"amenity", "dentist"}},
        {"veterinarian", {"amenity", "veterinary"}},
        {"hotel", {"tourism", "hotel"}},
        {"motel", {"tourism", "motel"}},
        {"resort", {"tourism", "resort"}},
        {"bank", {"amenity", "bank"}},
        {"atm", {"amenity", "atm"}},
        {"post_office", {"amenity", "post_office"}},
        {"police_station", {"amenity", "police"}},
        {"fire_station", {"amenity", "fire_station"}},
        {"library", {"amenity", "library"}},
        {"school", {"amenity", "school"}},
        {"college_university", {"amenity", "university"}},
        {"university", {"amenity", "university"}},
        {"church_cathedral", {"amenity", "place_of_worship"}},
        {"place_of_worship", {"amenity", "place_of_worship"}},
        {"shopping_mall", {"shop", "mall"}},
        {"department_store", {"shop", "department_store"}},
        {"hardware_store", {"shop", "hardware"}},
        {"home_improvement_store", {"shop", "doityourself"}},
        {"clothing_store", {"shop", "clothes"}},
        {"electronics_store", {"shop", "electronics"}},
        {"bookstore", {"shop", "books"}},
        {"liquor_store", {"shop", "alcohol"}},
        {"movie_theater", {"amenity", "cinema"}},
        {"cinema", {"amenity", "cinema"}},
        {"park", {"leisure", "park"}},
        {"golf_course", {"leisure", "golf_course"}},
        {"gym", {"leisure", "fitness_centre"}},
        {"fitness_center", {"leisure", "fitness_centre"}},
        {"hair_salon", {"shop", "hairdresser"}},
        {"barber_shop", {"shop", "hairdresser"}},
        {"laundromat", {"shop", "laundry"}},
        {"dry_cleaner", {"shop", "dry_cleaning"}},
        {"airport", {"aeroway", "aerodrome"}},
    };
    if (auto it = kExact.find(c); it != kExact.end()) {
        return it->second;
    }
    if (c.find("fast_food") != std::string::npos) return {"amenity", "fast_food"};
    if (c.find("restaurant") != std::string::npos) return {"amenity", "restaurant"};
    if (c.find("coffee") != std::string::npos || c.find("cafe") != std::string::npos) return {"amenity", "cafe"};
    if (c.find("gas") != std::string::npos || c.find("fuel") != std::string::npos) return {"amenity", "fuel"};
    if (c.find("hotel") != std::string::npos || c.find("motel") != std::string::npos) return {"tourism", "hotel"};
    if (c.find("hospital") != std::string::npos) return {"amenity", "hospital"};
    if (c.find("clinic") != std::string::npos || c.find("doctor") != std::string::npos) return {"amenity", "clinic"};
    if (c.find("pharmacy") != std::string::npos) return {"amenity", "pharmacy"};
    if (c.find("grocery") != std::string::npos || c.find("supermarket") != std::string::npos) return {"shop", "supermarket"};
    if (c.find("bank") != std::string::npos) return {"amenity", "bank"};
    if (c.find("school") != std::string::npos) return {"amenity", "school"};
    if (c.find("park") != std::string::npos) return {"leisure", "park"};
    if (c.find("store") != std::string::npos || c.find("shop") != std::string::npos) return {"shop", "variety_store"};
    return {"amenity", "restaurant"};
}

void split_freeform_address(const std::string& freeform, std::string& out_num, std::string& out_street) {
    std::string s = collapse_spaces(freeform);
    if (s.empty()) return;
    std::size_t sp = s.find(' ');
    if (sp == std::string::npos) {
        out_street = s;
        return;
    }
    std::string first = s.substr(0, sp);
    bool has_digit = false;
    for (unsigned char c : first) {
        if (std::isdigit(c)) {
            has_digit = true;
            break;
        }
    }
    if (has_digit) {
        out_num = first;
        out_street = collapse_spaces(s.substr(sp + 1));
    } else {
        out_street = s;
    }
}

std::size_t ingest_places_with_spiller(
    const CompileConfig& cfg,
    OsmDatasetSummary& summary,
    const AdminSpatialIndex& admin_index,
    std::unordered_set<std::uint64_t>& seen_pois,
    TileSpillWriter& poi_spiller) {
    if (cfg.places_files.empty()) return 0;

    const bool has_bbox = (summary.min_lat_e5 <= summary.max_lat_e5 &&
                           summary.min_lon_e5 <= summary.max_lon_e5);
    std::size_t added = 0;
    std::int64_t next_synthetic_id = -1000000000LL;

    auto ingest_file = [&](const std::filesystem::path& p) {
        std::ifstream in(p);
        if (!in) return;
        std::string line;
        while (std::getline(in, line)) {
            double lat = 0.0, lon = 0.0;
            if (!parse_geojson_point_coords(line, lat, lon)) continue;

            std::int32_t lat_e5 = static_cast<std::int32_t>(std::llround(lat * 1e5));
            std::int32_t lon_e5 = static_cast<std::int32_t>(std::llround(lon * 1e5));
            if (has_bbox) {
                if (lat_e5 < summary.min_lat_e5 || lat_e5 > summary.max_lat_e5 ||
                    lon_e5 < summary.min_lon_e5 || lon_e5 > summary.max_lon_e5) {
                    continue;
                }
            }

            std::string status = to_lower_ascii(trim_str(extract_json_str(line, "operating_status")));
            if (status == "closed" || status == "permanently_closed") continue;

            double conf = 1.0;
            if (extract_json_number(line, "confidence", conf) && conf < 0.5) continue;

            std::string name;
            std::size_t ns = 0, ne = 0;
            if (find_json_object_range(line, "names", ns, ne)) {
                name = extract_json_str_range(line, ns, ne, "primary");
            }
            if (name.empty()) name = extract_json_str(line, "name");
            name = collapse_spaces(name);
            if (name.empty()) continue;

            if (poi_seen_near(seen_pois, lat_e5, lon_e5, name)) continue;
            mark_poi_seen(seen_pois, lat_e5, lon_e5, name);

            std::string raw_cat;
            std::size_t cs = 0, ce = 0;
            if (find_json_object_range(line, "categories", cs, ce)) {
                raw_cat = extract_json_str_range(line, cs, ce, "primary");
            }
            if (raw_cat.empty() && find_json_object_range(line, "taxonomy", cs, ce)) {
                raw_cat = extract_json_str_range(line, cs, ce, "primary");
            }
            if (raw_cat.empty()) raw_cat = extract_json_str(line, "basic_category");
            if (raw_cat.empty()) raw_cat = extract_json_str(line, "category");
            auto [cat_key, cat_val] = map_overture_category_to_osm(raw_cat);

            PoiRecord poi;
            poi.osm_id = next_synthetic_id--;
            poi.lat_e5 = lat_e5;
            poi.lon_e5 = lon_e5;
            poi.name = std::move(name);
            poi.category_key = std::move(cat_key);
            poi.category_val = std::move(cat_val);
            poi.phone = trim_str(extract_json_first_array_str(line, "phones"));
            if (poi.phone.empty()) poi.phone = trim_str(extract_json_str(line, "phone"));
            poi.website = trim_str(extract_json_first_array_str(line, "websites"));
            if (poi.website.empty()) poi.website = trim_str(extract_json_str(line, "website"));

            std::size_t bs = 0, be = 0;
            if (find_json_object_range(line, "brand", bs, be)) {
                poi.brand = trim_str(extract_json_str_range(line, bs, be, "primary"));
            }
            if (poi.brand.empty()) poi.brand = trim_str(extract_json_str(line, "brand"));

            std::size_t as = 0, ae = 0;
            if (find_json_object_range(line, "addresses", as, ae)) {
                std::string freeform = extract_json_str_range(line, as, ae, "freeform");
                split_freeform_address(freeform, poi.house_number, poi.street);
                poi.city = trim_str(extract_json_str_range(line, as, ae, "locality"));
                poi.state = trim_str(extract_json_str_range(line, as, ae, "region"));
                poi.postcode = trim_str(extract_json_str_range(line, as, ae, "postcode"));
                poi.country = trim_str(extract_json_str_range(line, as, ae, "country"));
            } else {
                poi.house_number = trim_str(extract_json_str(line, "housenumber"));
                if (poi.house_number.empty()) poi.house_number = trim_str(extract_json_str(line, "number"));
                poi.street = trim_str(extract_json_str(line, "street"));
                poi.city = trim_str(extract_json_str(line, "city"));
                poi.state = trim_str(extract_json_str(line, "state"));
                if (poi.state.empty()) poi.state = trim_str(extract_json_str(line, "region"));
                poi.postcode = trim_str(extract_json_str(line, "postcode"));
                poi.country = trim_str(extract_json_str(line, "country"));
            }

            if (poi.city.empty() || poi.state.empty() || poi.country.empty()) {
                auto adm = admin_index.lookup(poi.lat_e5, poi.lon_e5);
                if (poi.city.empty()) poi.city = !adm.city.empty() ? adm.city : cfg.default_city;
                if (poi.state.empty()) poi.state = !adm.state.empty() ? adm.state : cfg.default_state;
                if (poi.country.empty()) poi.country = !adm.country.empty() ? adm.country : cfg.default_country;
            }
            if (!poi.state.empty()) {
                poi.state = RoutingSemantics::normalize_state_code(poi.state, poi.country);
            }

            poi_spiller.write_poi(QuadtreeCode::coarse_tile_id(poi.lat_e5, poi.lon_e5), poi);
            ++summary.pois;
            ++added;
        }
    };

    for_each_input_file(cfg.places_files, {".geojson", ".geojsonl", ".ndjson"}, ingest_file);
    return added;
}

std::size_t ingest_openaddresses_with_spiller(
    const CompileConfig& cfg,
    OsmDatasetSummary& summary,
    const AdminSpatialIndex& admin_index,
    std::unordered_set<std::uint64_t>& seen_addrs,
    TileSpillWriter& addr_spiller) {
    if (cfg.address_files.empty()) return 0;

    auto parse_csv_line = [](const std::string& line) -> std::vector<std::string> {
        std::vector<std::string> fields;
        std::string cur;
        bool in_quotes = false;
        for (std::size_t i = 0; i < line.size(); ++i) {
            char c = line[i];
            if (in_quotes) {
                if (c == '"') {
                    if (i + 1 < line.size() && line[i + 1] == '"') {
                        cur.push_back('"');
                        ++i;
                    } else {
                        in_quotes = false;
                    }
                } else {
                    cur.push_back(c);
                }
            } else {
                if (c == '"') {
                    in_quotes = true;
                } else if (c == ',') {
                    fields.push_back(std::move(cur));
                    cur.clear();
                } else if (c != '\r') {
                    cur.push_back(c);
                }
            }
        }
        fields.push_back(std::move(cur));
        return fields;
    };

    auto to_lower_ascii = [](std::string s) {
        for (char& c : s) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
        return s;
    };

    const bool has_bbox = (summary.min_lat_e5 <= summary.max_lat_e5 &&
                           summary.min_lon_e5 <= summary.max_lon_e5);
    std::int64_t next_oa_id = -(1LL << 60);
    std::size_t added = 0;

    auto emit_oa_record = [&](double lat, double lon,
                              const std::string& raw_num, const std::string& raw_street,
                              const std::string& raw_city, const std::string& raw_state,
                              const std::string& raw_postcode, const std::string& raw_country) {
        if (lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) return;
        if (lat == 0.0 && lon == 0.0) return;
        std::int32_t lat_e5 = static_cast<std::int32_t>(std::llround(lat * 100000.0));
        std::int32_t lon_e5 = static_cast<std::int32_t>(std::llround(lon * 100000.0));
        if (has_bbox) {
            if (lat_e5 < summary.min_lat_e5 || lat_e5 > summary.max_lat_e5 ||
                lon_e5 < summary.min_lon_e5 || lon_e5 > summary.max_lon_e5) {
                return;
            }
        }
        int num = parse_house_number(raw_num);
        std::string street = RoutingSemantics::abbreviate_street_name(raw_street);
        if (num <= 0 || street.empty()) return;

        AddressPoint oa;
        oa.osm_id = next_oa_id--;
        oa.lat_e5 = lat_e5;
        oa.lon_e5 = lon_e5;
        oa.house_number = std::to_string(num);
        oa.street = std::move(street);

        std::uint64_t k = hash_addr_key(oa);
        if (!seen_addrs.insert(k).second) return;

        oa.city = collapse_spaces(raw_city);
        oa.state = trim_str(raw_state);
        std::string ctry = RoutingSemantics::normalize_country_code(raw_country);
        if (ctry.empty()) ctry = RoutingSemantics::normalize_country_code(cfg.default_country);
        oa.country = std::move(ctry);
        oa.postcode = normalize_postcode_list(raw_postcode, oa.country);

        if (oa.city.empty() || oa.state.empty()) {
            auto adm = admin_index.lookup(oa.lat_e5, oa.lon_e5);
            if (oa.city.empty()) oa.city = adm.city;
            if (oa.state.empty()) oa.state = !adm.state.empty() ? adm.state : cfg.default_state;
        }
        if (!oa.state.empty()) {
            oa.state = RoutingSemantics::normalize_state_code(oa.state, oa.country);
        }

        addr_spiller.write_address(QuadtreeCode::coarse_tile_id(oa.lat_e5, oa.lon_e5), oa);
        ++summary.address_points;
        ++added;
    };

    auto ingest_file = [&](const std::filesystem::path& p) {
        std::string ext = to_lower_ascii(p.extension().string());
        std::ifstream in(p);
        if (!in) return;
        std::string line;
        if (ext == ".geojson" || ext == ".geojsonl" || ext == ".ndjson") {
            while (std::getline(in, line)) {
                double lat = 0.0, lon = 0.0;
                if (!parse_geojson_point_coords(line, lat, lon)) continue;
                std::string num = extract_json_str(line, "number");
                if (num.empty()) num = extract_json_str(line, "housenumber");
                std::string st = extract_json_str(line, "street");
                std::string city = extract_json_str(line, "city");
                std::string region = extract_json_str(line, "region");
                if (region.empty()) region = extract_json_str(line, "state");
                std::string pc = extract_json_str(line, "postcode");
                std::string ctry = extract_json_str(line, "country");
                emit_oa_record(lat, lon, num, st, city, region, pc, ctry);
            }
            return;
        }

        if (!std::getline(in, line)) return;
        auto hdr = parse_csv_line(line);
        int idx_lon = -1, idx_lat = -1, idx_num = -1, idx_st = -1;
        int idx_city = -1, idx_reg = -1, idx_pc = -1, idx_ctry = -1;
        for (int c = 0; c < static_cast<int>(hdr.size()); ++c) {
            std::string col = to_lower_ascii(trim_str(hdr[c]));
            if (col == "lon" || col == "longitude") idx_lon = c;
            else if (col == "lat" || col == "latitude") idx_lat = c;
            else if (col == "number" || col == "housenumber") idx_num = c;
            else if (col == "street") idx_st = c;
            else if (col == "city") idx_city = c;
            else if (col == "region" || col == "state") idx_reg = c;
            else if (col == "postcode" || col == "zip") idx_pc = c;
            else if (col == "country") idx_ctry = c;
        }
        if (idx_lon < 0 || idx_lat < 0 || idx_num < 0 || idx_st < 0) return;

        while (std::getline(in, line)) {
            if (line.empty()) continue;
            auto cols = parse_csv_line(line);
            auto col_at = [&](int idx) -> std::string {
                return (idx >= 0 && idx < static_cast<int>(cols.size())) ? cols[idx] : std::string();
            };
            std::string lon_s = trim_str(col_at(idx_lon));
            std::string lat_s = trim_str(col_at(idx_lat));
            if (lon_s.empty() || lat_s.empty()) continue;
            double lon = std::strtod(lon_s.c_str(), nullptr);
            double lat = std::strtod(lat_s.c_str(), nullptr);
            emit_oa_record(lat, lon, col_at(idx_num), col_at(idx_st),
                           col_at(idx_city), col_at(idx_reg),
                           col_at(idx_pc), col_at(idx_ctry));
        }
    };

    for_each_input_file(cfg.address_files, {".csv", ".geojson", ".geojsonl", ".ndjson"}, ingest_file);
    return added;
}

// Compact sorted-vector + string-arena store for road route relation refs per way.
class WayRouteRefStore {
public:
    struct RefSlice {
        std::uint32_t offset = 0;
        std::uint32_t len = 0;
    };

    RefSlice intern_ref(std::string_view ref) {
        std::uint32_t offset = static_cast<std::uint32_t>(arena_.size());
        std::uint32_t len = static_cast<std::uint32_t>(ref.size());
        arena_.append(ref);
        return RefSlice{offset, len};
    }

    void add(std::int64_t way_id, RefSlice slice) {
        entries_.push_back(Entry{way_id, slice.offset, slice.len});
    }

    void finalize() {
        if (entries_.empty()) return;
        std::stable_sort(entries_.begin(), entries_.end(),
            [](const Entry& a, const Entry& b) { return a.way_id < b.way_id; });

        std::size_t write_idx = 0;
        std::size_t i = 0;
        const std::size_t n = entries_.size();
        while (i < n) {
            std::size_t j = i + 1;
            while (j < n && entries_[j].way_id == entries_[i].way_id) {
                ++j;
            }
            if (j - i == 1) {
                entries_[write_idx++] = entries_[i];
            } else {
                std::string merged(arena_.data() + entries_[i].offset, entries_[i].len);
                for (std::size_t k = i + 1; k < j; ++k) {
                    std::string_view sv(arena_.data() + entries_[k].offset, entries_[k].len);
                    if (merged.find(sv) == std::string::npos) {
                        merged.push_back(';');
                        merged.append(sv);
                    }
                }
                if (merged.size() == entries_[i].len) {
                    entries_[write_idx++] = entries_[i];
                } else {
                    RefSlice merged_slice = intern_ref(merged);
                    entries_[write_idx++] = Entry{entries_[i].way_id, merged_slice.offset, merged_slice.len};
                }
            }
            i = j;
        }
        entries_.resize(write_idx);
        entries_.shrink_to_fit();
        arena_.shrink_to_fit();
    }

    std::string_view find(std::int64_t way_id) const {
        auto it = std::lower_bound(entries_.begin(), entries_.end(), way_id,
            [](const Entry& e, std::int64_t id) { return e.way_id < id; });
        if (it != entries_.end() && it->way_id == way_id) {
            return std::string_view(arena_.data() + it->offset, it->len);
        }
        return {};
    }

    void clear() {
        std::vector<Entry>().swap(entries_);
        std::string().swap(arena_);
    }

private:
    struct Entry {
        std::int64_t way_id;
        std::uint32_t offset;
        std::uint32_t len;
    };

    std::vector<Entry> entries_;
    std::string arena_;
};

template <typename EmitAddrFn, typename EmitPoiFn>
struct Pass1Handler : public osmium::handler::Handler {
    MmapNodeStore& node_store;
    OsmDatasetSummary& summary;
    AdminSpatialIndex& admin_index;
    TileSpillWriter& minimap_spiller;
    std::vector<TurnRestriction>& turn_restrictions;
    WayRouteRefStore& way_route_refs;
    std::vector<std::int64_t>& relation_way_ids;
    std::unordered_set<std::int64_t>& restriction_via_nodes;
    std::ofstream& rel_tmp_out;
    const EmitAddrFn& emit_addr;
    const EmitPoiFn& emit_poi;

    Pass1Handler(
        MmapNodeStore& ns, OsmDatasetSummary& sum, AdminSpatialIndex& ai,
        TileSpillWriter& ms, std::vector<TurnRestriction>& tr,
        WayRouteRefStore& wrr,
        std::vector<std::int64_t>& rwi,
        std::unordered_set<std::int64_t>& rvn,
        std::ofstream& rto,
        const EmitAddrFn& ea,
        const EmitPoiFn& ep)
        : node_store(ns), summary(sum), admin_index(ai), minimap_spiller(ms),
          turn_restrictions(tr), way_route_refs(wrr), relation_way_ids(rwi),
          restriction_via_nodes(rvn), rel_tmp_out(rto), emit_addr(ea), emit_poi(ep) {}

    void node(const osmium::Node& n) {
        if (!n.location().valid()) return;
        std::int32_t lat_e5 = round_e5(n.location().lat());
        std::int32_t lon_e5 = round_e5(n.location().lon());
        ++summary.nodes_indexed;
        node_store.put(n.id(), lat_e5, lon_e5);

        const osmium::TagList& tags = n.tags();
        if (tags.empty()) return;

        std::string_view place = get_tag_or_empty(tags, "place");
        if (!place.empty()) {
            std::string label = RoutingSemantics::abbreviate_street_name(get_tag_or_empty(tags, "name"));
            if (!label.empty()) {
                int rank = place_fallback_rank(place);
                if (rank >= 0) {
                    admin_index.add_place_point(label, lat_e5, lon_e5, rank);
                }
                int style = place_minimap_style(place);
                if (style >= 0) {
                    MinimapFeature mf;
                    mf.kind = 2;
                    mf.layer_type = static_cast<std::uint8_t>(style);
                    mf.name = label;
                    mf.points.push_back(FixedPoint{lat_e5, lon_e5});
                    minimap_spiller.write_minimap(QuadtreeCode::coarse_tile_id(lat_e5, lon_e5), mf);
                    ++summary.minimap_features;
                }
            }
        }
        emit_poi(n.id(), lat_e5, lon_e5, tags);
        emit_addr(n.id(), lat_e5, lon_e5, tags);
    }

    void relation(const osmium::Relation& r) {
        const osmium::TagList& tags = r.tags();
        if (tags.empty()) return;
        std::string_view type = get_tag_or_empty(tags, "type");
        if (type.empty()) return;

        if (type == "route" && get_tag_or_empty(tags, "route") == "road") {
            std::string rel_ref = normalize_route_relation_ref(
                get_tag_or_empty(tags, "network"), get_tag_or_empty(tags, "ref"));
            if (!rel_ref.empty()) {
                bool interned = false;
                WayRouteRefStore::RefSlice ref_slice{};
                for (const auto& m : r.members()) {
                    if (m.type() == osmium::item_type::way) {
                        if (!interned) {
                            ref_slice = way_route_refs.intern_ref(rel_ref);
                            interned = true;
                        }
                        way_route_refs.add(m.ref(), ref_slice);
                    }
                }
            }
            return;
        }

        if (type == "restriction" || type.rfind("restriction:", 0) == 0) {
            std::string_view rtag = get_tag_or_empty(tags, "restriction");
            if (rtag.empty()) {
                for (const auto& kv : tags) {
                    std::string_view k(kv.key());
                    std::string_view v(kv.value());
                    if (k.rfind("restriction:", 0) == 0 && !v.empty()) {
                        rtag = v;
                        break;
                    }
                }
            }
            if (rtag.empty()) return;

            std::int64_t from_way = -1, to_way = -1, via_node = -1;
            for (const auto& m : r.members()) {
                std::string_view role(m.role());
                if (role == "from" && m.type() == osmium::item_type::way && from_way < 0) {
                    from_way = m.ref();
                } else if (role == "to" && m.type() == osmium::item_type::way && to_way < 0) {
                    to_way = m.ref();
                } else if (role == "via" && m.type() == osmium::item_type::node && via_node < 0) {
                    via_node = m.ref();
                }
            }
            if (from_way >= 0 && to_way >= 0 && via_node >= 0) {
                TurnRestriction tr;
                tr.relation_id = r.id();
                tr.from_way_id = from_way;
                tr.via_node_id = via_node;
                tr.to_way_id = to_way;
                tr.is_only = (rtag.rfind("only_", 0) == 0);
                turn_restrictions.push_back(tr);
                ++summary.turn_restrictions;
                restriction_via_nodes.insert(via_node);
            }
            return;
        }

        auto collect_rel = [&](std::uint8_t kind) {
            RelRecord rec;
            rec.id = r.id();
            rec.tags = extract_tags(tags);
            for (const auto& m : r.members()) {
                char mt = '?';
                if (m.type() == osmium::item_type::node) mt = 'n';
                else if (m.type() == osmium::item_type::way) mt = 'w';
                else if (m.type() == osmium::item_type::relation) mt = 'r';
                if (mt != '?') {
                    rec.members.push_back(RelMember{mt, m.ref(), m.role()});
                    if (mt == 'w') {
                        relation_way_ids.push_back(m.ref());
                    }
                }
            }
            write_rel_record(rel_tmp_out, kind, rec);
        };

        std::string_view boundary = get_tag_or_empty(tags, "boundary");
        std::string_view name = get_tag_or_empty(tags, "name");
        if ((type == "boundary" || type == "multipolygon") && !name.empty() &&
            (boundary == "administrative" || boundary == "census")) {
            std::string_view al = get_tag_or_empty(tags, "admin_level");
            if (boundary == "census" || al == "2" || al == "4" || al == "6" || al == "8") {
                collect_rel(0);
                return;
            }
        }

        bool is_mp = (type == "multipolygon");
        bool is_minimap = (is_mp && area_style(tags) >= 0) ||
                          (type == "waterway" && get_tag_or_empty(tags, "waterway") == "river");
        if (is_minimap) {
            collect_rel(1);
        }
        if (is_mp && !get_tag_or_empty(tags, "addr:housenumber").empty() &&
            !get_tag_or_empty(tags, "addr:street").empty()) {
            collect_rel(3);
        }
        std::string dummy_k, dummy_v;
        if (is_mp && detect_poi_category(tags, dummy_k, dummy_v) && !name.empty()) {
            collect_rel(2);
        }
    }
};

template <typename EmitAddrFn, typename EmitPoiFn>
struct Pass2Handler : public osmium::handler::Handler {
    const MmapNodeStore& node_store;
    const RegionProfile& profile;
    OsmDatasetSummary& summary;
    TileSpillWriter& minimap_spiller;
    const std::vector<std::int64_t>& relation_way_ids;
    RelWayPolylineStore& relation_way_polylines;
    FlatNodeDegreeMap& routable_node_degree;
    std::ofstream& routable_tmp_out;
    const EmitAddrFn& emit_addr;
    const EmitPoiFn& emit_poi;

    Pass2Handler(
        const MmapNodeStore& ns, const RegionProfile& prof, OsmDatasetSummary& sum,
        TileSpillWriter& ms, const std::vector<std::int64_t>& rwi,
        RelWayPolylineStore& rwp,
        FlatNodeDegreeMap& rnd,
        std::ofstream& rto,
        const EmitAddrFn& ea,
        const EmitPoiFn& ep)
        : node_store(ns), profile(prof), summary(sum), minimap_spiller(ms),
          relation_way_ids(rwi), relation_way_polylines(rwp), routable_node_degree(rnd),
          routable_tmp_out(rto), emit_addr(ea), emit_poi(ep) {}

    void way(const osmium::Way& w) {
        ++summary.ways_scanned;
        if (w.nodes().size() < 2) return;

        const osmium::TagList& tags = w.tags();
        std::string_view hw = get_tag_or_empty(tags, "highway");
        std::string_view rail = get_tag_or_empty(tags, "railway");
        std::string_view area_tag = get_tag_or_empty(tags, "area");

        bool in_rel = std::binary_search(relation_way_ids.begin(), relation_way_ids.end(), w.id());
        int road_style = (area_tag != "yes") ? minimap_road_style(hw) : -1;
        int a_style = area_style(tags);
        bool minimap_rail = (rail == "rail" || rail == "light_rail");
        RoutingSemantics::TagLookup tag_lookup{
            &tags,
            [](const void* ctx, std::string_view key) -> std::optional<std::string_view> {
                return find_tag(*static_cast<const osmium::TagList*>(ctx), key);
            }
        };
        RoutingSemantics::RoadClassification cls = RoutingSemantics::classify_way(profile, tag_lookup);
        bool way_addr = !get_tag_or_empty(tags, "addr:housenumber").empty() &&
                        !get_tag_or_empty(tags, "addr:street").empty();
        std::string dummy_k, dummy_v;
        bool way_poi = detect_poi_category(tags, dummy_k, dummy_v) &&
                       !get_tag_or_empty(tags, "name").empty();

        if (!in_rel && road_style < 0 && a_style < 0 && !minimap_rail &&
            !cls.routable && !way_addr && !way_poi) {
            return;
        }

        std::vector<FixedPoint> pts;
        std::vector<std::int64_t> kept_nids;
        pts.reserve(w.nodes().size());
        kept_nids.reserve(w.nodes().size());

        for (const auto& nr : w.nodes()) {
            FixedPoint fp;
            if (!node_store.get(nr.ref(), fp)) {
                return; // missing node
            }
            if (pts.empty() || !fp_eq(pts.back(), fp)) {
                pts.push_back(fp);
                kept_nids.push_back(nr.ref());
            }
        }
        if (pts.size() < 2) return;

        if (way_addr || way_poi) {
            FixedPoint c = centroid_of_points(pts);
            if (way_addr) emit_addr(w.id(), c.lat_e5, c.lon_e5, tags);
            if (way_poi) emit_poi(w.id(), c.lat_e5, c.lon_e5, tags);
        }

        if (in_rel) {
            relation_way_polylines.put(w.id(), pts);
        }

        auto format_way_street_name = [&]() {
            std::string_view raw = get_tag_or_empty(tags, "name");
            if (raw.empty()) return std::string();
            std::string_view tiger_base = get_tag_or_empty(tags, "tiger:name_base");
            std::string_view tiger_dir = get_tag_or_empty(tags, "tiger:name_direction_prefix");
            bool abbrev_lead = !(!tiger_base.empty() && tiger_dir.empty());
            return RoutingSemantics::abbreviate_street_name(raw, abbrev_lead);
        };
        std::string formatted_way_name;
        auto get_formatted_way_name = [&]() -> const std::string& {
            if (formatted_way_name.empty()) formatted_way_name = format_way_street_name();
            return formatted_way_name;
        };

        if (road_style >= 0 || minimap_rail || a_style >= 0) {
            const std::string& label = get_formatted_way_name();
            std::uint32_t tile_id = QuadtreeCode::coarse_tile_id(pts[0].lat_e5, pts[0].lon_e5);
            if (road_style >= 0) {
                MinimapFeature mf;
                mf.kind = 1;
                mf.layer_type = static_cast<std::uint8_t>(road_style);
                mf.name = label;
                mf.points = pts;
                minimap_spiller.write_minimap(tile_id, mf);
                ++summary.minimap_features;
            } else if (minimap_rail) {
                MinimapFeature mf;
                mf.kind = 1;
                mf.layer_type = 40;
                mf.name = label;
                mf.points = pts;
                minimap_spiller.write_minimap(tile_id, mf);
                ++summary.minimap_features;
            }
            if (a_style >= 0 && pts.size() >= 4 && fp_eq(pts.front(), pts.back())) {
                MinimapFeature mf;
                mf.kind = 0;
                mf.layer_type = static_cast<std::uint8_t>(a_style);
                mf.name = label;
                mf.points = pts;
                minimap_spiller.write_minimap(tile_id, mf);
                ++summary.minimap_features;
            }
        }

        if (cls.routable) {
            for (std::int64_t nid : kept_nids) {
                routable_node_degree.increment(nid);
            }
            write_pod(routable_tmp_out, w.id());
            write_pod(routable_tmp_out, cls.attr_b0);
            write_pod(routable_tmp_out, cls.attr_b1);
            write_pod(routable_tmp_out, cls.attr_b2);
            write_pod(routable_tmp_out, cls.speed_class);
            write_pod(routable_tmp_out, cls.road_type);
            write_pod(routable_tmp_out, cls.form_of_way);
            write_pod(routable_tmp_out, cls.speed_limit_kph);
            write_pod(routable_tmp_out, cls.lane_count);
            write_pod(routable_tmp_out, cls.flags);

            const std::string& name = get_formatted_way_name();
            std::string ref = trim_str(get_tag_or_empty(tags, "ref"));
            if (ref.empty() && hw.size() >= 5 && hw.compare(hw.size() - 5, 5, "_link") == 0) {
                ref = resolve_link_ref(tags);
            }
            std::string city = collapse_spaces(first_non_empty(tags, "addr:city", "is_in:city"));
            std::string state = trim_str(first_non_empty(tags, "addr:state", "is_in:state"));
            std::string county = trim_str(first_non_empty(tags, "addr:county", "is_in:county"));
            std::string country = RoutingSemantics::normalize_country_code(first_non_empty(tags, "addr:country", "is_in:country_code"));
            std::string postcode = trim_str(first_non_empty(tags, "addr:postcode", "postal_code"));

            write_str(routable_tmp_out, name);
            write_str(routable_tmp_out, ref);
            write_str(routable_tmp_out, country);
            write_str(routable_tmp_out, state);
            write_str(routable_tmp_out, county);
            write_str(routable_tmp_out, city);
            write_str(routable_tmp_out, postcode);

            std::uint32_t ncnt = static_cast<std::uint32_t>(kept_nids.size());
            write_pod(routable_tmp_out, ncnt);
            routable_tmp_out.write(reinterpret_cast<const char*>(kept_nids.data()),
                                   static_cast<std::streamsize>(ncnt * sizeof(std::int64_t)));
            routable_tmp_out.write(reinterpret_cast<const char*>(pts.data()),
                                   static_cast<std::streamsize>(ncnt * sizeof(FixedPoint)));
        }
    }
};

} // namespace

std::string OsmReader::Result::road_bucket_path(int bucket) const {
    return format_bucket_file(summary.work_dir, "roads", bucket);
}

std::string OsmReader::Result::addr_bucket_path(int bucket) const {
    return format_bucket_file(summary.work_dir, "addr", bucket);
}

std::string OsmReader::Result::poi_bucket_path(int bucket) const {
    return format_bucket_file(summary.work_dir, "poi", bucket);
}

std::string OsmReader::Result::minimap_bucket_path(int bucket) const {
    return format_bucket_file(summary.work_dir, "minimap", bucket);
}

// ============================================================================
// OsmReader::read_pbf
// ============================================================================

OsmReader::Result OsmReader::read_pbf(const CompileConfig& cfg, const RegionProfile& profile) {
    Result result;
    result.summary.work_dir = cfg.work_dir;
    result.summary.num_buckets = 256;
    std::filesystem::create_directories(cfg.work_dir);

    const std::string node_store_path = (std::filesystem::path(cfg.work_dir) / "nodes_tmp.bin").string();
    const std::string routable_tmp_path = (std::filesystem::path(cfg.work_dir) / "routable_ways_tmp.bin").string();
    const std::string addr_tmp_path = (std::filesystem::path(cfg.work_dir) / "addr_raw_tmp.bin").string();
    const std::string poi_tmp_path = (std::filesystem::path(cfg.work_dir) / "poi_raw_tmp.bin").string();
    const std::string rel_tmp_path = (std::filesystem::path(cfg.work_dir) / "relations_tmp.bin").string();
    const std::string rel_ways_tmp_path = (std::filesystem::path(cfg.work_dir) / "rel_ways_tmp.bin").string();

    MmapNodeStore node_store(node_store_path);
    TileSpillWriter road_spiller(cfg.work_dir, "roads", result.summary.num_buckets);
    TileSpillWriter addr_spiller(cfg.work_dir, "addr", result.summary.num_buckets);
    TileSpillWriter poi_spiller(cfg.work_dir, "poi", result.summary.num_buckets);
    TileSpillWriter minimap_spiller(cfg.work_dir, "minimap", result.summary.num_buckets);

    WayRouteRefStore way_route_refs;
    std::vector<std::int64_t> relation_way_ids;
    std::unordered_set<std::int64_t> restriction_via_nodes;

    std::ofstream rel_tmp_out(rel_tmp_path, std::ios::binary | std::ios::trunc);
    std::ofstream addr_tmp_out(addr_tmp_path, std::ios::binary | std::ios::trunc);
    std::ofstream poi_tmp_out(poi_tmp_path, std::ios::binary | std::ios::trunc);

    auto write_raw_addr = [&](const AddressPoint& ap) {
        write_pod(addr_tmp_out, ap.osm_id);
        write_pod(addr_tmp_out, ap.lat_e5);
        write_pod(addr_tmp_out, ap.lon_e5);
        write_str(addr_tmp_out, ap.house_number);
        write_str(addr_tmp_out, ap.street);
        write_str(addr_tmp_out, ap.city);
        write_str(addr_tmp_out, ap.state);
        write_str(addr_tmp_out, ap.postcode);
        write_str(addr_tmp_out, ap.country);
    };

    auto write_raw_poi = [&](const PoiRecord& poi) {
        write_pod(poi_tmp_out, poi.osm_id);
        write_pod(poi_tmp_out, poi.lat_e5);
        write_pod(poi_tmp_out, poi.lon_e5);
        write_str(poi_tmp_out, poi.name);
        write_str(poi_tmp_out, poi.category_key);
        write_str(poi_tmp_out, poi.category_val);
        write_str(poi_tmp_out, poi.phone);
        write_str(poi_tmp_out, poi.street);
        write_str(poi_tmp_out, poi.house_number);
        write_str(poi_tmp_out, poi.city);
        write_str(poi_tmp_out, poi.state);
        write_str(poi_tmp_out, poi.postcode);
        write_str(poi_tmp_out, poi.country);
        write_str(poi_tmp_out, poi.brand);
        write_str(poi_tmp_out, poi.opening_hours);
        write_str(poi_tmp_out, poi.website);
    };

    auto emit_addr_from_tags = [&](std::int64_t osm_id, std::int32_t lat_e5, std::int32_t lon_e5, const auto& tags) {
        std::string_view raw_num = get_tag_or_empty(tags, "addr:housenumber");
        std::string_view street = get_tag_or_empty(tags, "addr:street");
        if (raw_num.empty() || street.empty()) return;
        int num = parse_house_number(raw_num);
        if (num <= 0) return;

        AddressPoint ap;
        ap.osm_id = osm_id;
        ap.lat_e5 = lat_e5;
        ap.lon_e5 = lon_e5;
        ap.house_number = std::to_string(num);
        ap.street = RoutingSemantics::abbreviate_street_name(street);
        ap.city = collapse_spaces(first_non_empty(tags, "addr:city", "is_in:city"));
        ap.state = trim_str(first_non_empty(tags, "addr:state", "is_in:state"));
        std::string ctry = RoutingSemantics::normalize_country_code(first_non_empty(tags, "addr:country", "is_in:country_code"));
        if (ctry.empty()) ctry = RoutingSemantics::normalize_country_code(cfg.default_country);
        ap.country = ctry;
        ap.postcode = normalize_postcode_list(first_non_empty(tags, "addr:postcode", "postal_code"), ctry);
        write_raw_addr(ap);
    };

    auto emit_poi_from_tags = [&](std::int64_t osm_id, std::int32_t lat_e5, std::int32_t lon_e5, const auto& tags) {
        std::string cat_key, cat_val;
        if (!detect_poi_category(tags, cat_key, cat_val)) return;
        std::string name = collapse_spaces(get_tag_or_empty(tags, "name"));
        if (name.empty()) return;

        PoiRecord poi;
        poi.osm_id = osm_id;
        poi.lat_e5 = lat_e5;
        poi.lon_e5 = lon_e5;
        poi.name = std::move(name);
        poi.category_key = std::move(cat_key);
        poi.category_val = std::move(cat_val);
        poi.phone = trim_str(first_non_empty(tags, "phone", "contact:phone"));
        poi.street = collapse_spaces(get_tag_or_empty(tags, "addr:street"));
        poi.house_number = trim_str(get_tag_or_empty(tags, "addr:housenumber"));
        poi.city = collapse_spaces(first_non_empty(tags, "addr:city", "is_in:city"));
        poi.state = trim_str(first_non_empty(tags, "addr:state", "is_in:state"));
        std::string ctry = RoutingSemantics::normalize_country_code(first_non_empty(tags, "addr:country", "is_in:country_code"));
        if (ctry.empty()) ctry = RoutingSemantics::normalize_country_code(cfg.default_country);
        poi.country = ctry;
        poi.postcode = normalize_postcode_list(first_non_empty(tags, "addr:postcode", "postal_code"), ctry);
        poi.brand = collapse_spaces(get_tag_or_empty(tags, "brand"));
        poi.opening_hours = trim_str(get_tag_or_empty(tags, "opening_hours"));
        poi.website = trim_str(first_non_empty(tags, "website", "contact:website"));
        write_raw_poi(poi);
    };

    // ------------------------------------------------------------------------
    // Pass 1: Nodes + Relations
    // ------------------------------------------------------------------------
    {
        Pass1Handler h1(
            node_store, result.summary, result.admin_index, minimap_spiller,
            result.turn_restrictions, way_route_refs, relation_way_ids,
            restriction_via_nodes, rel_tmp_out, emit_addr_from_tags, emit_poi_from_tags);
        osmium::io::Reader reader1(cfg.osm_input, osmium::osm_entity_bits::node | osmium::osm_entity_bits::relation);
        osmium::apply(reader1, h1);
        reader1.close();
    }
    rel_tmp_out.close();
    node_store.finish_writes();

    std::sort(relation_way_ids.begin(), relation_way_ids.end());
    relation_way_ids.erase(
        std::unique(relation_way_ids.begin(), relation_way_ids.end()),
        relation_way_ids.end());
    relation_way_ids.shrink_to_fit();
    way_route_refs.finalize();

    // ------------------------------------------------------------------------
    // Pass 2: Ways
    // ------------------------------------------------------------------------
    RelWayPolylineStore relation_way_polylines(rel_ways_tmp_path);
    FlatNodeDegreeMap routable_node_degree;
    std::ofstream routable_tmp_out(routable_tmp_path, std::ios::binary | std::ios::trunc);

    {
        Pass2Handler h2(
            node_store, profile, result.summary, minimap_spiller,
            relation_way_ids, relation_way_polylines, routable_node_degree,
            routable_tmp_out, emit_addr_from_tags, emit_poi_from_tags);
        osmium::io::Reader reader2(cfg.osm_input, osmium::osm_entity_bits::way);
        osmium::apply(reader2, h2);
        reader2.close();
    }
    relation_way_polylines.finish_writes();
    node_store.close_mmap();
    {
        std::error_code rm_ec;
        std::filesystem::remove(node_store_path, rm_ec);
    }
    routable_tmp_out.close();
    addr_tmp_out.close();
    poi_tmp_out.close();

    // ------------------------------------------------------------------------
    // Assemble Relations & Build AdminSpatialIndex
    // ------------------------------------------------------------------------
    if (!cfg.bounds_file.empty()) {
        if (!result.admin_index.load_bounds_file(cfg.bounds_file)) {
            throw std::runtime_error("Failed to load bounds file: " + cfg.bounds_file);
        }
    }
    auto assemble_rings = [&](const RelRecord& rel,
                              std::vector<std::vector<FixedPoint>>& outer_rings,
                              std::vector<std::vector<FixedPoint>>& inner_rings) -> bool {
        std::vector<std::vector<FixedPoint>> outer_ways;
        std::vector<std::vector<FixedPoint>> inner_ways;
        std::vector<FixedPoint> pts;
        for (const auto& m : rel.members) {
            if (m.type != 'w') continue;
            if (!relation_way_polylines.get(m.ref, pts)) return false;
            if (m.role == "inner") inner_ways.push_back(std::move(pts));
            else outer_ways.push_back(std::move(pts));
        }
        outer_rings = merge_rings(std::move(outer_ways));
        if (outer_rings.empty()) return false;
        inner_rings = merge_rings(std::move(inner_ways));
        return true;
    };

    {
        std::ifstream rel_in(rel_tmp_path, std::ios::binary);
        std::ofstream addr_app(addr_tmp_path, std::ios::binary | std::ios::app);
        std::ofstream poi_app(poi_tmp_path, std::ios::binary | std::ios::app);
        std::uint8_t kind = 0;
        RelRecord rel;
        while (read_rel_record(rel_in, kind, rel)) {
            if (kind == 0) {
                std::vector<std::vector<FixedPoint>> outers, inners;
                if (!assemble_rings(rel, outers, inners)) continue;
                int level = 8;
                if (get_tag_or_empty(rel.tags, "boundary") == "census") {
                    level = 9;
                } else {
                    std::string_view al = get_tag_or_empty(rel.tags, "admin_level");
                    if (al == "2") level = 2;
                    else if (al == "4") level = 4;
                    else if (al == "6") level = 6;
                    else level = 8;
                }
                std::string iso(first_non_empty(rel.tags, "ISO3166-1:alpha3", "ISO3166-1:alpha2"));
                if (iso.size() == 2) iso = RoutingSemantics::normalize_country_code(iso);
                std::string bname(get_tag_or_empty(rel.tags, "name"));
                if (level == 4) {
                    std::string iso2(get_tag_or_empty(rel.tags, "ISO3166-2"));
                    if (iso.empty() && iso2.size() >= 3 && iso2[2] == '-') {
                        iso = RoutingSemantics::normalize_country_code(std::string_view(iso2).substr(0, 2));
                    }
                    std::string norm_st = RoutingSemantics::normalize_state_code(!iso2.empty() ? iso2 : bname, iso);
                    if (!norm_st.empty()) bname = norm_st;
                }
                result.admin_index.add_boundary(
                    level, bname, iso, std::move(outers), std::move(inners));
            } else if (kind == 1) {
                std::string_view type = get_tag_or_empty(rel.tags, "type");
                if (type == "multipolygon") {
                    std::vector<std::vector<FixedPoint>> outers, inners;
                    if (!assemble_rings(rel, outers, inners)) continue;
                    int style = area_style(rel.tags);
                    if (style < 0) continue;
                    std::string label = collapse_spaces(get_tag_or_empty(rel.tags, "name"));
                    for (std::size_t i = 0; i < outers.size(); ++i) {
                        MinimapFeature mf;
                        mf.kind = 0;
                        mf.layer_type = static_cast<std::uint8_t>(style);
                        mf.name = label;
                        mf.points = std::move(outers[i]);
                        if (i == 0) mf.inner_rings = std::move(inners);
                        std::uint32_t tile_id = QuadtreeCode::coarse_tile_id(mf.points[0].lat_e5, mf.points[0].lon_e5);
                        minimap_spiller.write_minimap(tile_id, mf);
                        ++result.summary.minimap_features;
                    }
                } else if (type == "waterway") {
                    std::string label = collapse_spaces(get_tag_or_empty(rel.tags, "name"));
                    if (label.empty()) continue;
                    std::vector<FixedPoint> best_pts;
                    std::vector<FixedPoint> cur_pts;
                    for (const auto& m : rel.members) {
                        if (m.type != 'w') continue;
                        if (m.role != "main_stream" && m.role != "outer") continue;
                        if (!relation_way_polylines.get(m.ref, cur_pts) || cur_pts.empty()) continue;
                        if (cur_pts.size() > best_pts.size()) {
                            best_pts = std::move(cur_pts);
                        }
                    }
                    if (!best_pts.empty()) {
                        FixedPoint mid = best_pts[best_pts.size() / 2];
                        MinimapFeature mf;
                        mf.kind = 2;
                        mf.layer_type = 70;
                        mf.name = label;
                        mf.points.push_back(mid);
                        minimap_spiller.write_minimap(QuadtreeCode::coarse_tile_id(mid.lat_e5, mid.lon_e5), mf);
                        ++result.summary.minimap_features;
                    }
                }
            } else if (kind == 2) {
                std::vector<std::vector<FixedPoint>> outers, inners;
                if (!assemble_rings(rel, outers, inners)) continue;
                FixedPoint c = centroid_of_points(outers[0]);
                std::string ck, cv;
                if (!detect_poi_category(rel.tags, ck, cv)) continue;
                std::string name = collapse_spaces(get_tag_or_empty(rel.tags, "name"));
                if (name.empty()) continue;
                PoiRecord poi;
                poi.osm_id = rel.id;
                poi.lat_e5 = c.lat_e5;
                poi.lon_e5 = c.lon_e5;
                poi.name = std::move(name);
                poi.category_key = std::move(ck);
                poi.category_val = std::move(cv);
                poi.phone = trim_str(first_non_empty(rel.tags, "phone", "contact:phone"));
                poi.street = collapse_spaces(get_tag_or_empty(rel.tags, "addr:street"));
                poi.house_number = trim_str(get_tag_or_empty(rel.tags, "addr:housenumber"));
                poi.city = collapse_spaces(first_non_empty(rel.tags, "addr:city", "is_in:city"));
                poi.state = trim_str(first_non_empty(rel.tags, "addr:state", "is_in:state"));
                std::string ctry = RoutingSemantics::normalize_country_code(first_non_empty(rel.tags, "addr:country", "is_in:country_code"));
                if (ctry.empty()) ctry = RoutingSemantics::normalize_country_code(cfg.default_country);
                poi.country = ctry;
                poi.postcode = normalize_postcode_list(first_non_empty(rel.tags, "addr:postcode", "postal_code"), ctry);
                poi.brand = collapse_spaces(get_tag_or_empty(rel.tags, "brand"));
                poi.opening_hours = trim_str(get_tag_or_empty(rel.tags, "opening_hours"));
                poi.website = trim_str(first_non_empty(rel.tags, "website", "contact:website"));
                write_pod(poi_app, poi.osm_id);
                write_pod(poi_app, poi.lat_e5);
                write_pod(poi_app, poi.lon_e5);
                write_str(poi_app, poi.name);
                write_str(poi_app, poi.category_key);
                write_str(poi_app, poi.category_val);
                write_str(poi_app, poi.phone);
                write_str(poi_app, poi.street);
                write_str(poi_app, poi.house_number);
                write_str(poi_app, poi.city);
                write_str(poi_app, poi.state);
                write_str(poi_app, poi.postcode);
                write_str(poi_app, poi.country);
                write_str(poi_app, poi.brand);
                write_str(poi_app, poi.opening_hours);
                write_str(poi_app, poi.website);
            } else if (kind == 3) {
                std::vector<std::vector<FixedPoint>> outers, inners;
                if (!assemble_rings(rel, outers, inners)) continue;
                FixedPoint c = centroid_of_points(outers[0]);
                std::string_view raw_num = get_tag_or_empty(rel.tags, "addr:housenumber");
                std::string_view street = get_tag_or_empty(rel.tags, "addr:street");
                int num = parse_house_number(raw_num);
                if (num <= 0 || street.empty()) continue;
                AddressPoint ap;
                ap.osm_id = rel.id;
                ap.lat_e5 = c.lat_e5;
                ap.lon_e5 = c.lon_e5;
                ap.house_number = std::to_string(num);
                ap.street = RoutingSemantics::abbreviate_street_name(street);
                ap.city = collapse_spaces(first_non_empty(rel.tags, "addr:city", "is_in:city"));
                ap.state = trim_str(first_non_empty(rel.tags, "addr:state", "is_in:state"));
                std::string ctry = RoutingSemantics::normalize_country_code(first_non_empty(rel.tags, "addr:country", "is_in:country_code"));
                if (ctry.empty()) ctry = RoutingSemantics::normalize_country_code(cfg.default_country);
                ap.country = ctry;
                ap.postcode = normalize_postcode_list(first_non_empty(rel.tags, "addr:postcode", "postal_code"), ctry);
                write_pod(addr_app, ap.osm_id);
                write_pod(addr_app, ap.lat_e5);
                write_pod(addr_app, ap.lon_e5);
                write_str(addr_app, ap.house_number);
                write_str(addr_app, ap.street);
                write_str(addr_app, ap.city);
                write_str(addr_app, ap.state);
                write_str(addr_app, ap.postcode);
                write_str(addr_app, ap.country);
            }
        }
    }
    {
        std::error_code rm_ec;
        std::filesystem::remove(rel_tmp_path, rm_ec);
    }
    result.admin_index.build_index();
    relation_way_polylines.close();
    std::vector<std::int64_t>().swap(relation_way_ids);

    // ------------------------------------------------------------------------
    // Resolve admin info & spill AddressPoints and PoiRecords
    // ------------------------------------------------------------------------
    {
        std::unordered_set<std::uint64_t> seen_addrs;
        const bool track_seen = !cfg.address_files.empty();

        std::ifstream addr_in(addr_tmp_path, std::ios::binary);
        AddressPoint ap;
        while (read_pod(addr_in, ap.osm_id)) {
            if (!read_pod(addr_in, ap.lat_e5) || !read_pod(addr_in, ap.lon_e5) ||
                !read_str(addr_in, ap.house_number) || !read_str(addr_in, ap.street) ||
                !read_str(addr_in, ap.city) || !read_str(addr_in, ap.state) ||
                !read_str(addr_in, ap.postcode) || !read_str(addr_in, ap.country)) {
                break;
            }
            if (ap.city.empty() || ap.state.empty()) {
                auto adm = result.admin_index.lookup(ap.lat_e5, ap.lon_e5);
                if (ap.city.empty()) ap.city = adm.city;
                if (ap.state.empty()) ap.state = !adm.state.empty() ? adm.state : cfg.default_state;
            }
            if (!ap.state.empty()) {
                ap.state = RoutingSemantics::normalize_state_code(ap.state, ap.country);
            }
            if (track_seen) {
                seen_addrs.insert(hash_addr_key(ap));
            }
            addr_spiller.write_address(QuadtreeCode::coarse_tile_id(ap.lat_e5, ap.lon_e5), ap);
            ++result.summary.address_points;
        }

        if (track_seen) {
            ingest_openaddresses_with_spiller(cfg, result.summary, result.admin_index, seen_addrs, addr_spiller);
        }
    }
    {
        std::ifstream poi_in(poi_tmp_path, std::ios::binary);
        std::unordered_set<std::uint64_t> seen_pois;
        const bool track_pois = !cfg.places_files.empty();
        PoiRecord poi;
        while (read_pod(poi_in, poi.osm_id)) {
            if (!read_pod(poi_in, poi.lat_e5) || !read_pod(poi_in, poi.lon_e5) ||
                !read_str(poi_in, poi.name) || !read_str(poi_in, poi.category_key) ||
                !read_str(poi_in, poi.category_val) || !read_str(poi_in, poi.phone) ||
                !read_str(poi_in, poi.street) || !read_str(poi_in, poi.house_number) ||
                !read_str(poi_in, poi.city) || !read_str(poi_in, poi.state) ||
                !read_str(poi_in, poi.postcode) || !read_str(poi_in, poi.country) ||
                !read_str(poi_in, poi.brand) || !read_str(poi_in, poi.opening_hours) ||
                !read_str(poi_in, poi.website)) {
                break;
            }
            if (poi.city.empty() || poi.state.empty()) {
                auto adm = result.admin_index.lookup(poi.lat_e5, poi.lon_e5);
                if (poi.city.empty()) poi.city = adm.city;
                if (poi.state.empty()) poi.state = !adm.state.empty() ? adm.state : cfg.default_state;
            }
            if (!poi.state.empty()) {
                poi.state = RoutingSemantics::normalize_state_code(poi.state, poi.country);
            }
            if (track_pois) {
                mark_poi_seen(seen_pois, poi.lat_e5, poi.lon_e5, poi.name);
            }
            poi_spiller.write_poi(QuadtreeCode::coarse_tile_id(poi.lat_e5, poi.lon_e5), poi);
            ++result.summary.pois;
        }
        if (track_pois) {
            ingest_places_with_spiller(cfg, result.summary, result.admin_index, seen_pois, poi_spiller);
        }
    }
    std::error_code ec;
    std::filesystem::remove(addr_tmp_path, ec);
    std::filesystem::remove(poi_tmp_path, ec);

    // ------------------------------------------------------------------------
    // Split routable ways into topological RoadSegments & spill
    // ------------------------------------------------------------------------
    {
        std::ifstream r_in(routable_tmp_path, std::ios::binary);
        std::int64_t way_id = 0;
        std::vector<std::int64_t> nids;
        std::vector<FixedPoint> pts;
        std::vector<std::size_t> split_idx;

        while (read_pod(r_in, way_id)) {
            RoadSegment base;
            base.osm_way_id = way_id;
            if (!read_pod(r_in, base.attr_b0) || !read_pod(r_in, base.attr_b1) ||
                !read_pod(r_in, base.attr_b2) || !read_pod(r_in, base.speed_class) ||
                !read_pod(r_in, base.road_type) || !read_pod(r_in, base.form_of_way) ||
                !read_pod(r_in, base.speed_limit_kph) || !read_pod(r_in, base.lane_count) ||
                !read_pod(r_in, base.flags) ||
                !read_str(r_in, base.name) || !read_str(r_in, base.ref) ||
                !read_str(r_in, base.country) || !read_str(r_in, base.state) ||
                !read_str(r_in, base.county) || !read_str(r_in, base.city) ||
                !read_str(r_in, base.postcode)) {
                break;
            }
            std::uint32_t ncnt = 0;
            if (!read_pod(r_in, ncnt) || ncnt < 2) break;
            nids.resize(ncnt);
            pts.resize(ncnt);
            if (!r_in.read(reinterpret_cast<char*>(nids.data()), static_cast<std::streamsize>(ncnt * sizeof(std::int64_t))) ||
                !r_in.read(reinterpret_cast<char*>(pts.data()), static_cast<std::streamsize>(ncnt * sizeof(FixedPoint)))) {
                break;
            }

            if (base.ref.empty()) {
                std::string_view rref = way_route_refs.find(way_id);
                if (!rref.empty()) {
                    base.ref.assign(rref);
                }
            }

            split_idx.clear();
            split_idx.push_back(0);
            for (std::size_t i = 1; i + 1 < ncnt; ++i) {
                std::int64_t nid = nids[i];
                bool is_junc = (routable_node_degree.get(nid) >= 2);
                if (is_junc || restriction_via_nodes.find(nid) != restriction_via_nodes.end()) {
                    split_idx.push_back(i);
                }
            }
            split_idx.push_back(ncnt - 1);
            for (std::size_t k = 0; k + 1 < split_idx.size(); ++k) {
                std::size_t s = split_idx[k];
                std::size_t e = split_idx[k + 1];
                if (nids[s] == nids[e] && e - s >= 2) {
                    split_idx.insert(split_idx.begin() + static_cast<std::ptrdiff_t>(k + 1), (s + e) / 2);
                    ++k;
                }
            }

            for (std::size_t k = 0; k + 1 < split_idx.size(); ++k) {
                std::size_t s = split_idx[k];
                std::size_t e = split_idx[k + 1];
                if (e <= s || (e - s == 1 && nids[s] == nids[e])) continue;

                RoadSegment seg = base;
                seg.start_node_id = nids[s];
                seg.end_node_id = nids[e];
                seg.points.assign(pts.begin() + static_cast<std::ptrdiff_t>(s),
                                  pts.begin() + static_cast<std::ptrdiff_t>(e + 1));
                for (const auto& fp : seg.points) {
                    result.summary.min_lat_e5 = std::min(result.summary.min_lat_e5, fp.lat_e5);
                    result.summary.max_lat_e5 = std::max(result.summary.max_lat_e5, fp.lat_e5);
                    result.summary.min_lon_e5 = std::min(result.summary.min_lon_e5, fp.lon_e5);
                    result.summary.max_lon_e5 = std::max(result.summary.max_lon_e5, fp.lon_e5);
                }
                seg.points = prune_collinear(seg.points, 0.5);

                const FixedPoint& mid = seg.points[seg.points.size() / 2];
                if (seg.city.empty() || seg.state.empty() || seg.county.empty() || seg.country.empty()) {
                    auto adm = result.admin_index.lookup(mid.lat_e5, mid.lon_e5);
                    if (seg.city.empty()) seg.city = !adm.city.empty() ? adm.city : cfg.default_city;
                    if (seg.state.empty()) seg.state = !adm.state.empty() ? adm.state : cfg.default_state;
                    if (seg.county.empty()) seg.county = !adm.county.empty() ? adm.county : cfg.default_county;
                    if (seg.country.empty()) seg.country = !adm.country.empty() ? adm.country : RoutingSemantics::normalize_country_code(cfg.default_country);
                }
                if (!seg.state.empty()) {
                    seg.state = RoutingSemantics::normalize_state_code(seg.state, seg.country);
                }
                seg.postcode = normalize_postcode_list(seg.postcode, seg.country);

                road_spiller.write_road(QuadtreeCode::coarse_tile_id(mid.lat_e5, mid.lon_e5), seg);
                ++result.summary.road_segments;
            }
        }
    }
    std::filesystem::remove(routable_tmp_path, ec);
    routable_node_degree.clear();
    way_route_refs.clear();

    road_spiller.flush();
    addr_spiller.flush();
    poi_spiller.flush();
    minimap_spiller.flush();

    return result;
}

bool OsmReader::build_bounds(
    const std::string& pbf_path,
    const std::string& out_bounds_path,
    const std::string& /*work_dir*/) {
    AdminSpatialIndex idx;
    if (!idx.load_bounds_file(pbf_path)) return false;
    return idx.save_bounds_file(out_bounds_path);
}

std::size_t OsmReader::ingest_openaddresses(
    const CompileConfig& cfg,
    OsmDatasetSummary& summary,
    const AdminSpatialIndex& admin_index,
    const std::vector<AddressPoint>& seed_existing_addrs) {
    std::filesystem::create_directories(summary.work_dir);
    TileSpillWriter addr_spiller(summary.work_dir, "addr", summary.num_buckets);
    std::unordered_set<std::uint64_t> seen;
    for (const auto& ap : seed_existing_addrs) {
        seen.insert(hash_addr_key(ap));
        addr_spiller.write_address(QuadtreeCode::coarse_tile_id(ap.lat_e5, ap.lon_e5), ap);
        ++summary.address_points;
    }
    std::size_t added = ingest_openaddresses_with_spiller(cfg, summary, admin_index, seen, addr_spiller);
    addr_spiller.flush();
    return added;
}

std::size_t OsmReader::ingest_places(
    const CompileConfig& cfg,
    OsmDatasetSummary& summary,
    const AdminSpatialIndex& admin_index,
    const std::vector<PoiRecord>& seed_existing_pois) {
    std::filesystem::create_directories(summary.work_dir);
    TileSpillWriter poi_spiller(summary.work_dir, "poi", summary.num_buckets);
    std::unordered_set<std::uint64_t> seen;
    for (const auto& poi : seed_existing_pois) {
        mark_poi_seen(seen, poi.lat_e5, poi.lon_e5, poi.name);
        poi_spiller.write_poi(QuadtreeCode::coarse_tile_id(poi.lat_e5, poi.lon_e5), poi);
        ++summary.pois;
    }
    std::size_t added = ingest_places_with_spiller(cfg, summary, admin_index, seen, poi_spiller);
    poi_spiller.flush();
    return added;
}

} // namespace osm2sync
