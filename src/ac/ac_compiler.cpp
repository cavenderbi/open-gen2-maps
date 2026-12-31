#include "osm2sync/ac_compiler.hpp"
#include "osm2sync/codec.hpp"
#include "osm2sync/routing_semantics.hpp"
#include "osm2sync/tile_spiller.hpp"

#include <libdeflate.h>

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <ctime>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <limits>
#include <map>
#include <memory>
#include <queue>
#include <set>
#include <stdexcept>
#include <string>
#include <unordered_map>
#include <unordered_set>
#include <utility>
#include <vector>

#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

namespace osm2sync {
namespace {

constexpr std::uint32_t kAcMagic = 0xABF7D712u;
constexpr std::uint16_t kVersionMajor = 2;
constexpr std::uint16_t kVersionMinor = 11;
constexpr std::uint16_t kFlagsDefault = 0x0063u;
constexpr std::uint16_t kFlagsLargeOffset = 0x0163u;
constexpr std::uint16_t kNamesPerRecord = 1;
constexpr std::uint8_t kDefaultLanguage = 16; // ENU
constexpr std::size_t kMaxSections = 254;
constexpr std::size_t kMaxNearbyCities = 10;
constexpr std::size_t kDefaultMaxTriePageBytes = 32768;

constexpr std::size_t kGroup12MaxRecsPerPage = 1280;
constexpr std::size_t kGroup12MaxBodyBytes = 14000;
constexpr std::size_t kSlottedPageCut = 32768;
constexpr std::size_t kGroup14_15PageMin = 16384;
constexpr std::size_t kGroup16PointsPerPage = 4096;

/// Compact open-addressed hash table mapping 64-bit node IDs to (lat_e5, lon_e5).
/// Eliminates per-node heap allocations compared to std::unordered_map.
class FlatNodeCoordMap {
public:
    struct Entry {
        std::int64_t key = kEmptyKey;
        std::int32_t lat_e5 = 0;
        std::int32_t lon_e5 = 0;
    };

    FlatNodeCoordMap() = default;

    void emplace(std::int64_t key, std::int32_t lat_e5, std::int32_t lon_e5) {
        if (key == kEmptyKey) {
            if (!has_empty_key_) {
                has_empty_key_ = true;
                empty_entry_ = {kEmptyKey, lat_e5, lon_e5};
            }
            return;
        }
        if ((size_ + 1) * 10 >= slots_.size() * 7) {
            rehash(slots_.empty() ? 1024 : slots_.size() * 2);
        }
        const std::size_t mask = slots_.size() - 1;
        std::size_t idx = hash_key(key) & mask;
        while (true) {
            Entry& e = slots_[idx];
            if (e.key == kEmptyKey) {
                e = {key, lat_e5, lon_e5};
                ++size_;
                return;
            }
            if (e.key == key) {
                return; // Keep first-inserted value, matching std::unordered_map::emplace.
            }
            idx = (idx + 1) & mask;
        }
    }

    const Entry* find(std::int64_t key) const {
        if (key == kEmptyKey) {
            return has_empty_key_ ? &empty_entry_ : nullptr;
        }
        if (slots_.empty()) {
            return nullptr;
        }
        const std::size_t mask = slots_.size() - 1;
        std::size_t idx = hash_key(key) & mask;
        while (true) {
            const Entry& e = slots_[idx];
            if (e.key == key) {
                return &e;
            }
            if (e.key == kEmptyKey) {
                return nullptr;
            }
            idx = (idx + 1) & mask;
        }
    }

private:
    static constexpr std::int64_t kEmptyKey = std::numeric_limits<std::int64_t>::min();

    static inline std::size_t hash_key(std::int64_t key) {
        std::uint64_t x = static_cast<std::uint64_t>(key);
        x = (x ^ (x >> 30)) * 0xbf58476d1ce4e5b9ULL;
        x = (x ^ (x >> 27)) * 0x94d049bb133111ebULL;
        x = x ^ (x >> 31);
        return static_cast<std::size_t>(x);
    }

    void rehash(std::size_t new_cap) {
        std::vector<Entry> next(new_cap);
        const std::size_t mask = new_cap - 1;
        for (const Entry& e : slots_) {
            if (e.key == kEmptyKey) {
                continue;
            }
            std::size_t idx = hash_key(e.key) & mask;
            while (next[idx].key != kEmptyKey) {
                idx = (idx + 1) & mask;
            }
            next[idx] = e;
        }
        slots_.swap(next);
    }

    std::vector<Entry> slots_;
    std::size_t size_ = 0;
    Entry empty_entry_{kEmptyKey, 0, 0};
    bool has_empty_key_ = false;
};

inline std::uint32_t ieee_crc32(std::uint32_t crc, const std::uint8_t* data, std::size_t len) {
    return libdeflate_crc32(crc, data, len);
}

inline void append_u8(std::vector<std::uint8_t>& out, std::uint8_t v) {
    out.push_back(v);
}

inline void append_u16_le(std::vector<std::uint8_t>& out, std::uint16_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFFu));
}

inline void append_u24_le(std::vector<std::uint8_t>& out, std::uint32_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 16) & 0xFFu));
}

inline void append_u32_le(std::vector<std::uint8_t>& out, std::uint32_t v) {
    out.push_back(static_cast<std::uint8_t>(v & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 8) & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 16) & 0xFFu));
    out.push_back(static_cast<std::uint8_t>((v >> 24) & 0xFFu));
}

inline void append_s32_le(std::vector<std::uint8_t>& out, std::int32_t v) {
    append_u32_le(out, static_cast<std::uint32_t>(v));
}

inline void append_bytes(std::vector<std::uint8_t>& out, const std::vector<std::uint8_t>& src) {
    out.insert(out.end(), src.begin(), src.end());
}

inline void append_str(std::vector<std::uint8_t>& out, const std::string& s) {
    out.insert(out.end(),
               reinterpret_cast<const std::uint8_t*>(s.data()),
               reinterpret_cast<const std::uint8_t*>(s.data()) + s.size());
}

std::string to_upper_ascii(const std::string& s) {
    std::string out;
    out.reserve(s.size());
    for (unsigned char c : s) {
        out.push_back(static_cast<char>(std::toupper(c)));
    }
    return out;
}

std::string trim_str(const std::string& s) {
    std::size_t start = 0;
    while (start < s.size() && std::isspace(static_cast<unsigned char>(s[start]))) {
        ++start;
    }
    std::size_t end = s.size();
    while (end > start && std::isspace(static_cast<unsigned char>(s[end - 1]))) {
        --end;
    }
    return s.substr(start, end - start);
}

std::string collapse_spaces(const std::string& s) {
    std::string out;
    out.reserve(s.size());
    bool in_space = true;
    for (unsigned char ch : s) {
        char c = (ch == '\0') ? ' ' : static_cast<char>(ch);
        if (std::isspace(static_cast<unsigned char>(c))) {
            if (!in_space) {
                out.push_back(' ');
                in_space = true;
            }
        } else {
            out.push_back(c);
            in_space = false;
        }
    }
    if (!out.empty() && out.back() == ' ') {
        out.pop_back();
    }
    return out;
}

std::string canonical_street_key(const std::string& raw) {
    return RoutingSemantics::canonical_street_key(raw);
}

std::string country_display_name(const std::string& iso) {
    // OEM cards (A12, F11, K8) store the 3-letter ISO 3166-1 alpha-3 code as the country name;
    // SYNC 2's UI truncates longer strings (e.g. "United States" -> "Uni").
    std::string norm = RoutingSemantics::normalize_country_code(iso);
    if (!norm.empty()) return norm;
    return iso.empty() ? std::string("UNK") : to_upper_ascii(iso);
}

int parse_house_number(const std::string& s) {
    int val = 0;
    bool has_digit = false;
    for (unsigned char c : s) {
        if (c >= '0' && c <= '9') {
            has_digit = true;
            if (val < 1000000) {
                val = val * 10 + (c - '0');
            }
        } else if (has_digit) {
            break;
        }
    }
    return has_digit ? val : -1;
}

// ============================================================================
// GlobalDictionaryBuilder (Section 0 Group 6)
// ============================================================================

struct DictEntry {
    int id = 0;
    int tag = 0;
    std::string primary;
    std::string alias;
};

struct DictToken {
    bool is_ref = false;
    int group6_id = -1;
    std::string text;

    static DictToken literal(std::string t) { return {false, -1, std::move(t)}; }
    static DictToken ref(int id, std::string t) { return {true, id, std::move(t)}; }
};

class GlobalDictionary {
public:
    static constexpr int kTagCompass = 0;
    static constexpr int kTagNumeral = 1;
    static constexpr int kTagDesignator = 2;

    void add(int tag, const std::string& primary, const std::string& alias) {
        int id = static_cast<int>(entries_.size());
        std::string p_up = to_upper_ascii(primary);
        std::string a_up = to_upper_ascii(alias);
        entries_.push_back({id, tag, p_up, a_up});
        word_lookup_.emplace(p_up, id);
        word_lookup_.emplace(a_up, id);
    }

    static GlobalDictionary create_for_region(const std::string& region) {
        GlobalDictionary d;
        d.add(kTagCompass, "NORTH", "N");
        d.add(kTagCompass, "SOUTH", "S");
        d.add(kTagCompass, "EAST", "E");
        d.add(kTagCompass, "WEST", "W");
        d.add(kTagCompass, "NORTHEAST", "NE");
        d.add(kTagCompass, "NORTHWEST", "NW");
        d.add(kTagCompass, "SOUTHEAST", "SE");
        d.add(kTagCompass, "SOUTHWEST", "SW");

        d.add(kTagNumeral, "FIRST", "1ST");
        d.add(kTagNumeral, "SECOND", "2ND");
        d.add(kTagNumeral, "THIRD", "3RD");
        d.add(kTagNumeral, "FOURTH", "4TH");
        d.add(kTagNumeral, "FIFTH", "5TH");

        d.add(kTagDesignator, "ROAD", "RD");
        d.add(kTagDesignator, "STREET", "ST");
        d.add(kTagDesignator, "AVENUE", "AVE");
        d.add(kTagDesignator, "BOULEVARD", "BLVD");
        d.add(kTagDesignator, "DRIVE", "DR");
        d.add(kTagDesignator, "LANE", "LN");
        d.add(kTagDesignator, "COURT", "CT");
        d.add(kTagDesignator, "CIRCLE", "CIR");
        d.add(kTagDesignator, "PARKWAY", "PKWY");
        d.add(kTagDesignator, "HIGHWAY", "HWY");
        d.add(kTagDesignator, "PLACE", "PL");
        d.add(kTagDesignator, "TERRACE", "TER");
        d.add(kTagDesignator, "TRAIL", "TRL");
        d.add(kTagDesignator, "WAY", "WAY");

        std::string r = to_upper_ascii(trim_str(region));
        if (r == "EU") {
            d.add(kTagDesignator, "CLOSE", "CL");
            d.add(kTagDesignator, "CRESCENT", "CRES");
            d.add(kTagDesignator, "GARDENS", "GDNS");
            d.add(kTagDesignator, "GROVE", "GRV");
            d.add(kTagDesignator, "MEWS", "MEWS");
            d.add(kTagDesignator, "SQUARE", "SQ");
            d.add(kTagDesignator, "STRASSE", "STR");
            d.add(kTagDesignator, "RUE", "RUE");
            d.add(kTagDesignator, "VIA", "VIA");
            d.add(kTagDesignator, "CALLE", "C");
        } else if (r == "ANZ" || r == "AU" || r == "NZ") {
            d.add(kTagDesignator, "PARADE", "PDE");
            d.add(kTagDesignator, "ESPLANADE", "ESP");
            d.add(kTagDesignator, "CIRCUIT", "CCT");
            d.add(kTagDesignator, "CLOSE", "CL");
            d.add(kTagDesignator, "CRESCENT", "CRES");
        }
        return d;
    }

    std::vector<DictToken> tokenize(const std::string& raw_name) const {
        std::string upper = to_upper_ascii(collapse_spaces(raw_name));
        if (upper.empty()) {
            return {};
        }
        std::vector<std::string> words;
        std::size_t i = 0;
        while (i < upper.size()) {
            while (i < upper.size() && upper[i] == ' ') ++i;
            std::size_t j = i;
            while (j < upper.size() && upper[j] != ' ') ++j;
            if (j > i) {
                words.push_back(upper.substr(i, j - i));
            }
            i = j;
        }
        std::vector<DictToken> tokens;
        std::string pending;
        for (std::size_t wi = 0; wi < words.size(); ++wi) {
            const std::string& w = words[wi];
            auto it = word_lookup_.find(w);
            if (it != word_lookup_.end()) {
                if (!pending.empty()) {
                    if (wi > 0) pending.push_back(' ');
                    tokens.push_back(DictToken::literal(std::move(pending)));
                    pending.clear();
                } else if (wi > 0) {
                    tokens.push_back(DictToken::literal(" "));
                }
                tokens.push_back(DictToken::ref(it->second, w));
            } else {
                if (!pending.empty() || wi > 0) {
                    pending.push_back(' ');
                }
                pending.append(w);
            }
        }
        if (!pending.empty()) {
            tokens.push_back(DictToken::literal(std::move(pending)));
        }
        return tokens;
    }

    std::vector<std::pair<std::vector<std::uint8_t>, std::uint32_t>> build_group6_pages() const;

private:
    std::vector<DictEntry> entries_;
    std::unordered_map<std::string, int> word_lookup_;
};

// ============================================================================
// Slotted page helpers
// ============================================================================

std::vector<std::uint8_t> build_tagged_slot_page(
    const std::vector<std::uint8_t>& prefix,
    const std::vector<std::vector<std::uint8_t>>& records,
    const std::vector<std::uint16_t>* offset_high_tags) {
    std::size_t base_offset = 2 * (records.size() + 1);
    std::vector<std::uint16_t> raw_offsets(records.size() + 1);
    std::size_t cur = base_offset;
    for (std::size_t i = 0; i < records.size(); ++i) {
        std::uint16_t tag_bits = offset_high_tags ? (*offset_high_tags)[i] : 0;
        raw_offsets[i] = static_cast<std::uint16_t>(cur | tag_bits);
        cur += records[i].size();
    }
    raw_offsets[records.size()] = static_cast<std::uint16_t>(cur);

    std::vector<std::uint8_t> out;
    out.reserve(prefix.size() + cur);
    append_bytes(out, prefix);
    for (std::uint16_t off : raw_offsets) {
        append_u16_le(out, off);
    }
    for (const auto& rec : records) {
        append_bytes(out, rec);
    }
    return out;
}

std::vector<std::uint8_t> build_slot_page(
    const std::vector<std::uint8_t>& prefix,
    const std::vector<std::vector<std::uint8_t>>& records) {
    return build_tagged_slot_page(prefix, records, nullptr);
}

std::vector<std::pair<std::vector<std::uint8_t>, std::uint32_t>> GlobalDictionary::build_group6_pages() const {
    if (entries_.empty()) {
        return {};
    }
    std::vector<std::pair<std::vector<std::uint8_t>, std::uint32_t>> pages;
    std::vector<std::vector<std::uint8_t>> batch_recs;
    std::vector<std::uint16_t> batch_tags;
    std::size_t cur_payload = 0;
    std::uint32_t last_id = 0;

    auto write_pascal = [](std::vector<std::uint8_t>& out, const std::string& s) {
        std::size_t len = std::min<std::size_t>(s.size(), 255);
        out.push_back(static_cast<std::uint8_t>(len));
        out.insert(out.end(),
                   reinterpret_cast<const std::uint8_t*>(s.data()),
                   reinterpret_cast<const std::uint8_t*>(s.data()) + len);
    };

    for (const auto& e : entries_) {
        std::vector<std::uint8_t> rec;
        write_pascal(rec, e.primary);
        write_pascal(rec, e.alias);
        std::size_t projected = 2 * (batch_recs.size() + 2) + cur_payload + rec.size();
        if (!batch_recs.empty() && projected > 0x3FFFu) {
            pages.push_back({build_tagged_slot_page({}, batch_recs, &batch_tags), last_id});
            batch_recs.clear();
            batch_tags.clear();
            cur_payload = 0;
        }
        cur_payload += rec.size();
        batch_recs.push_back(std::move(rec));
        batch_tags.push_back(static_cast<std::uint16_t>((e.tag & 0x3) << 14));
        last_id = static_cast<std::uint32_t>(e.id);
    }
    if (!batch_recs.empty()) {
        pages.push_back({build_tagged_slot_page({}, batch_recs, &batch_tags), last_id});
    }
    return pages;
}

// ============================================================================
// AcTrieBuilder (Section 0 Group 12; Regional Group 23)
// ============================================================================

struct TrieSeg {
    bool is_ref = false;
    bool word_boundary = false;
    int group6_id = -1;
    std::vector<std::uint8_t> ch;

    std::size_t byte_cost() const {
        if (is_ref) return group6_id <= 0xFF ? 1 : 2;
        return ch.size();
    }

    bool operator==(const TrieSeg& o) const {
        if (is_ref != o.is_ref || word_boundary != o.word_boundary) return false;
        if (is_ref) return group6_id == o.group6_id;
        return ch == o.ch;
    }
};

struct TrieSegHash {
    std::size_t operator()(const TrieSeg& s) const noexcept {
        std::size_t h = (s.is_ref ? 1u : 0u) ^ (s.word_boundary ? 2u : 0u);
        if (s.is_ref) {
            h ^= std::hash<int>{}(s.group6_id) * 0x9e3779b97f4a7c15ULL;
        } else {
            for (std::uint8_t b : s.ch) {
                h = h * 131 + b;
            }
        }
        return h;
    }
};

struct TrieNode {
    bool has_label = false;
    TrieSeg label;
    std::vector<std::pair<TrieSeg, std::unique_ptr<TrieNode>>> children;
    std::unordered_map<TrieSeg, std::size_t, TrieSegHash> child_index;
    std::vector<std::uint32_t> terminal_ids;
    int descendant_terminals = 0;

    TrieNode* get_or_add_child(const TrieSeg& seg) {
        auto it = child_index.find(seg);
        if (it != child_index.end()) {
            return children[it->second].second.get();
        }
        std::size_t idx = children.size();
        auto node = std::make_unique<TrieNode>();
        node->has_label = true;
        node->label = seg;
        TrieNode* ptr = node.get();
        children.emplace_back(seg, std::move(node));
        child_index.emplace(seg, idx);
        return ptr;
    }
};

struct TrieEntry {
    std::string search_name;
    std::vector<DictToken> tokens;
    std::uint32_t result_id = 0;
};

struct QueuedTrieItem {
    bool has_label = false;
    TrieSeg label;
    const TrieNode* subtree = nullptr;
    bool has_terminal = false;
    std::uint32_t terminal_result_id = 0;
};

int width_for_u32(std::uint32_t value) {
    if (value <= 0xFFu) return 1;
    if (value <= 0xFFFFu) return 2;
    if (value <= 0xFFFFFFu) return 3;
    return 4;
}

std::size_t estimate_max_node_size(const QueuedTrieItem& item) {
    std::size_t payload_len = item.has_label ? item.label.byte_cost() : 0;
    return 2 + 4 + payload_len;
}

std::size_t trie_node_size(std::uint32_t value, bool has_label, const TrieSeg& label) {
    std::size_t payload_len = has_label ? label.byte_cost() : 0;
    return 2 + static_cast<std::size_t>(width_for_u32(value)) + payload_len;
}

void write_trie_node(
    std::vector<std::uint8_t>& out,
    int node_type,
    int result_kind,
    bool alt_bit4,
    bool is_ref_bit5,
    bool word_boundary,
    std::uint32_t value,
    bool has_label,
    const TrieSeg& label) {
    bool is_ref = (has_label && label.is_ref) || is_ref_bit5;
    int w = width_for_u32(value);
    std::size_t payload_len = has_label ? label.byte_cost() : 0;
    std::uint8_t byte0 = static_cast<std::uint8_t>(
        ((w - 1) << 6) |
        (is_ref ? 0x20 : 0) |
        (alt_bit4 ? 0x10 : 0) |
        ((result_kind & 0x3) << 2) |
        (node_type & 0x3));
    std::uint8_t byte1 = static_cast<std::uint8_t>(
        ((payload_len & 0x7Fu) << 1) | (word_boundary ? 1u : 0u));
    out.push_back(byte0);
    out.push_back(byte1);
    for (int i = 0; i < w; ++i) {
        out.push_back(static_cast<std::uint8_t>((value >> (8 * i)) & 0xFFu));
    }
    if (has_label) {
        if (!label.is_ref) {
            append_bytes(out, label.ch);
        } else {
            out.push_back(static_cast<std::uint8_t>(label.group6_id & 0xFF));
            if (label.group6_id > 0xFF) {
                out.push_back(static_cast<std::uint8_t>((label.group6_id >> 8) & 0xFF));
            }
        }
    }
}

void compress_trie_paths(TrieNode* node) {
    for (auto& kv : node->children) {
        TrieNode* child = kv.second.get();
        while (child->has_label && !child->label.is_ref &&
               child->terminal_ids.empty() && child->children.size() == 1) {
            TrieNode* grand = child->children[0].second.get();
            if (!grand->has_label || grand->label.is_ref) {
                break;
            }
            if (child->label.ch.size() + grand->label.ch.size() > 127) {
                break;
            }
            std::vector<std::uint8_t> merged;
            merged.reserve(child->label.ch.size() + grand->label.ch.size());
            append_bytes(merged, child->label.ch);
            append_bytes(merged, grand->label.ch);

            child->label.ch = std::move(merged);
            kv.first = child->label;
            auto grand_children = std::move(grand->children);
            auto grand_terminals = std::move(grand->terminal_ids);
            child->children = std::move(grand_children);
            child->child_index.clear();
            for (std::size_t i = 0; i < child->children.size(); ++i) {
                child->child_index.emplace(child->children[i].first, i);
            }
            child->terminal_ids = std::move(grand_terminals);
        }
        compress_trie_paths(child);
    }
}

int compute_terminal_counts(TrieNode* node) {
    int count = static_cast<int>(node->terminal_ids.size());
    for (auto& kv : node->children) {
        count += compute_terminal_counts(kv.second.get());
    }
    node->descendant_terminals = count;
    return count;
}

std::vector<QueuedTrieItem> trie_children_list(const TrieNode* node) {
    std::vector<QueuedTrieItem> out;
    out.reserve(node->terminal_ids.size() + node->children.size());
    for (std::uint32_t tid : node->terminal_ids) {
        QueuedTrieItem item;
        item.has_terminal = true;
        item.terminal_result_id = tid;
        out.push_back(std::move(item));
    }
    for (const auto& kv : node->children) {
        const TrieNode* ch = kv.second.get();
        QueuedTrieItem item;
        item.has_label = ch->has_label;
        item.label = ch->label;
        if (ch->terminal_ids.size() == 1 && ch->children.empty()) {
            item.has_terminal = true;
            item.terminal_result_id = ch->terminal_ids[0];
        } else {
            item.subtree = ch;
        }
        out.push_back(std::move(item));
    }
    return out;
}

std::uint32_t pack_subtree_page(
    const TrieNode* page_root,
    int result_kind,
    std::size_t max_page_bytes,
    std::vector<std::vector<std::uint8_t>>& pages) {
    std::uint32_t page_idx = static_cast<std::uint32_t>(pages.size());
    pages.emplace_back();

    std::vector<std::uint8_t> page_buf;
    std::vector<QueuedTrieItem> initial_children = trie_children_list(page_root);
    std::size_t current_bytes = 2 + static_cast<std::size_t>(width_for_u32(static_cast<std::uint32_t>(initial_children.size())));

    TrieSeg empty_seg;
    write_trie_node(page_buf, 0, 0, false, false, false,
                    static_cast<std::uint32_t>(initial_children.size()), false, empty_seg);

    std::vector<QueuedTrieItem> frontier = std::move(initial_children);
    while (!frontier.empty()) {
        std::vector<QueuedTrieItem> next_layer;
        std::size_t layer_header_bytes = 0;
        for (const auto& item : frontier) {
            layer_header_bytes += estimate_max_node_size(item);
        }
        if (current_bytes + layer_header_bytes > max_page_bytes) {
            throw std::runtime_error("Trie single branching factor exceeds maxPageBytes");
        }
        std::size_t budget_for_next = max_page_bytes - (current_bytes + layer_header_bytes);
        std::size_t allocated_next = 0;

        for (const auto& item : frontier) {
            if (item.has_terminal) {
                write_trie_node(page_buf, 1, result_kind, false, false,
                                item.has_label && item.label.word_boundary,
                                item.terminal_result_id, item.has_label, item.label);
                current_bytes += trie_node_size(item.terminal_result_id, item.has_label, item.label);
            } else {
                const TrieNode* st = item.subtree;
                std::vector<QueuedTrieItem> st_kids = trie_children_list(st);
                std::size_t kids_cost = 0;
                bool has_grandkids = false;
                for (const auto& k : st_kids) {
                    kids_cost += estimate_max_node_size(k);
                    if (!k.has_terminal) {
                        has_grandkids = true;
                    }
                }
                bool must_indirect = (allocated_next + kids_cost > budget_for_next) ||
                                     (st->descendant_terminals > 250 && page_idx == 0 && has_grandkids &&
                                      allocated_next + kids_cost > max_page_bytes / 3);
                if (must_indirect) {
                    std::uint32_t target_page = pack_subtree_page(st, result_kind, max_page_bytes, pages);
                    bool high_alt = st->descendant_terminals > 200;
                    write_trie_node(page_buf, 2, 0, high_alt,
                                    item.has_label && item.label.is_ref,
                                    item.has_label && item.label.word_boundary,
                                    target_page, item.has_label, item.label);
                    current_bytes += trie_node_size(target_page, item.has_label, item.label);
                } else {
                    bool high_alt = st->descendant_terminals > 200;
                    std::uint32_t kid_cnt = static_cast<std::uint32_t>(st_kids.size());
                    write_trie_node(page_buf, 0, 0, high_alt,
                                    item.has_label && item.label.is_ref,
                                    item.has_label && item.label.word_boundary,
                                    kid_cnt, item.has_label, item.label);
                    current_bytes += trie_node_size(kid_cnt, item.has_label, item.label);
                    allocated_next += kids_cost;
                    next_layer.insert(next_layer.end(),
                                      std::make_move_iterator(st_kids.begin()),
                                      std::make_move_iterator(st_kids.end()));
                }
            }
        }
        frontier = std::move(next_layer);
    }

    pages[page_idx] = std::move(page_buf);
    return page_idx;
}

std::vector<std::vector<std::uint8_t>> compile_trie_pages(
    const std::vector<std::pair<std::string, std::uint32_t>>& name_to_id,
    const GlobalDictionary* dict,
    int result_kind,
    std::size_t max_page_bytes = kDefaultMaxTriePageBytes) {
    if (name_to_id.empty()) {
        return {{0x00, 0x00, 0x00}};
    }
    std::vector<TrieEntry> entries;
    entries.reserve(name_to_id.size());
    for (const auto& kv : name_to_id) {
        TrieEntry te;
        te.search_name = kv.first;
        te.result_id = kv.second;
        if (dict != nullptr) {
            te.tokens = dict->tokenize(kv.first);
        } else {
            te.tokens.push_back(DictToken::literal(to_upper_ascii(kv.first)));
        }
        entries.push_back(std::move(te));
    }
    std::sort(entries.begin(), entries.end(), [](const TrieEntry& a, const TrieEntry& b) {
        if (a.search_name != b.search_name) return a.search_name < b.search_name;
        return a.result_id < b.result_id;
    });

    auto root = std::make_unique<TrieNode>();
    for (const auto& entry : entries) {
        TrieNode* cur = root.get();
        if (entry.tokens.empty()) {
            std::string up = to_upper_ascii(entry.search_name);
            bool next_boundary = true;
            for (unsigned char b : up) {
                TrieSeg seg;
                seg.is_ref = false;
                seg.word_boundary = next_boundary && (b != ' ');
                seg.ch = {b};
                cur = cur->get_or_add_child(seg);
                next_boundary = (b == ' ');
            }
        } else {
            for (const auto& tok : entry.tokens) {
                if (tok.is_ref) {
                    TrieSeg seg;
                    seg.is_ref = true;
                    seg.word_boundary = true;
                    seg.group6_id = tok.group6_id;
                    cur = cur->get_or_add_child(seg);
                } else {
                    bool next_boundary = true;
                    for (unsigned char b : tok.text) {
                        TrieSeg seg;
                        seg.is_ref = false;
                        seg.word_boundary = next_boundary && (b != ' ');
                        seg.ch = {b};
                        cur = cur->get_or_add_child(seg);
                        next_boundary = (b == ' ');
                    }
                }
            }
        }
        if (std::find(cur->terminal_ids.begin(), cur->terminal_ids.end(), entry.result_id) ==
            cur->terminal_ids.end()) {
            cur->terminal_ids.push_back(entry.result_id);
        }
    }

    compress_trie_paths(root.get());
    compute_terminal_counts(root.get());

    std::vector<std::vector<std::uint8_t>> pages;
    pack_subtree_page(root.get(), result_kind, max_page_bytes, pages);
    return pages;
}

// ============================================================================
// Data Structures for Streaming AC Compilation
// ============================================================================

struct MapRefKey {
    std::uint32_t first_word = 0;
    std::uint32_t second_word = 0;

    static MapRefKey make(std::uint32_t record_idx, int family, int attr_elem_idx,
                          int local_node_ordinal, bool dir1, int owned_ordinal) {
        std::uint32_t first = ((record_idx & 0x00FFFFFFu) << 8) | static_cast<std::uint32_t>(family & 0xF);
        std::uint32_t second = static_cast<std::uint32_t>(attr_elem_idx & 0x3FF) |
                               (static_cast<std::uint32_t>(local_node_ordinal & 0x3FF) << 10) |
                               (static_cast<std::uint32_t>(dir1 ? 1 : 0) << 20) |
                               (static_cast<std::uint32_t>(owned_ordinal & 0x7FF) << 21);
        return {first, second};
    }

    bool operator<(const MapRefKey& o) const {
        if (first_word != o.first_word) return first_word < o.first_word;
        return second_word < o.second_word;
    }
    bool operator==(const MapRefKey& o) const {
        return first_word == o.first_word && second_word == o.second_word;
    }
};

struct HousePointSpec {
    std::int32_t house_num = 0;
    std::int32_t coord_x = 0;
    std::int32_t coord_y = 0;

    bool operator<(const HousePointSpec& o) const {
        if (house_num != o.house_num) return house_num < o.house_num;
        if (coord_x != o.coord_x) return coord_x < o.coord_x;
        return coord_y < o.coord_y;
    }
    bool operator==(const HousePointSpec& o) const {
        return house_num == o.house_num && coord_x == o.coord_x && coord_y == o.coord_y;
    }
};

struct StreetSpec {
    std::string primary_name;
    std::vector<std::string> postal_codes;
    std::vector<MapRefKey> map_refs;
    std::vector<HousePointSpec> house_points;
};

struct CitySpec {
    std::string display_name;
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
    std::uint32_t cluster_key = 0;
    std::vector<StreetSpec> streets;
    std::vector<std::string> postal_codes;
};

struct IntersectionPoint {
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
    std::vector<std::uint32_t> local_street_indices;
};

struct CityHeader {
    std::string display_name;
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
    std::uint32_t cluster_key = 0;
    std::uint32_t street_count = 0;
};

struct StateHeader {
    std::size_t source_state_idx = 0;
    std::string display_name;
    std::vector<CityHeader> cities;
    std::uint8_t language_id = kDefaultLanguage;
};

struct CountryHeader {
    std::string iso_code;
    std::string display_name;
    std::vector<StateHeader> states;
    std::uint8_t language_id = kDefaultLanguage;
};

struct PageWithBound {
    std::vector<std::uint8_t> decoded_bytes;
    std::uint32_t logical_bound = 0;
};

struct FlatState {
    std::uint32_t country_idx = 0;
    std::uint32_t state_idx = 0;
    std::uint8_t language_id = kDefaultLanguage;
    std::uint32_t name_list_id = 0;
    std::uint32_t first_city = 0;
    std::uint32_t last_city = 0;
    std::uint32_t first_cluster = 0;
    std::uint32_t last_cluster = 0;
    std::string display_name;
};

struct FlatCityMeta {
    std::uint32_t global_id = 0;
    std::uint32_t state_idx = 0;
    std::uint32_t cluster_id = 0;
    std::uint32_t name_list_id = 0;
    std::string display_name;
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
    std::uint32_t street_count = 0;
    bool has_streets() const { return street_count > 0; }
};

struct FlatCity {
    std::uint32_t global_id = 0;
    std::uint32_t state_idx = 0;
    std::uint32_t cluster_id = 0;
    std::uint32_t name_list_id = 0;
    CitySpec spec;
    bool has_streets = false;
};

struct FlatCluster {
    std::uint32_t global_id = 0;
    std::uint32_t state_idx = 0;
    std::vector<std::uint32_t> city_ids;
};

struct OrigSliceMeta {
    std::size_t source_state_idx = 0;
    std::vector<std::size_t> orig_sorted_city_indices; // index into FoldedStatePlan::sorted_cities
};

struct FoldedStatePlan {
    std::string display_name;
    std::uint8_t language_id = kDefaultLanguage;
    std::vector<CityHeader> sorted_cities;
    std::vector<OrigSliceMeta> slices;
};

struct FoldedCountryPlan {
    std::string iso_code;
    std::string display_name;
    std::uint8_t language_id = kDefaultLanguage;
    std::vector<FoldedStatePlan> states;
};

// ============================================================================
// Spill file I/O helpers (per-state binary spill files)
// ============================================================================

struct SpilledSegment {
    std::string city;
    std::string street;
    std::string postcode;
    std::int32_t lat_e5 = 0;
    std::int32_t lon_e5 = 0;
    std::int64_t start_node_id = 0;
    std::int64_t end_node_id = 0;
    std::int32_t start_lat_e5 = 0;
    std::int32_t start_lon_e5 = 0;
    std::int32_t end_lat_e5 = 0;
    std::int32_t end_lon_e5 = 0;
    std::uint32_t map_ref_first = 0;
    std::uint32_t map_ref_second = 0;
};

struct SpilledAddr {
    std::string city;
    std::string street;
    std::string postcode;
    std::int32_t house_num = 0;
    std::int32_t lon_e5 = 0;
    std::int32_t lat_e5 = 0;
};

inline void append_raw_str(std::vector<std::uint8_t>& buf, const std::string& s) {
    std::uint16_t len = static_cast<std::uint16_t>(std::min<std::size_t>(s.size(), 0xFFFFu));
    std::size_t old_sz = buf.size();
    buf.resize(old_sz + sizeof(len) + len);
    std::memcpy(buf.data() + old_sz, &len, sizeof(len));
    if (len > 0) {
        std::memcpy(buf.data() + old_sz + sizeof(len), s.data(), len);
    }
}

template <typename T>
inline void append_raw_pod(std::vector<std::uint8_t>& buf, const T& val) {
    std::size_t old_sz = buf.size();
    buf.resize(old_sz + sizeof(T));
    std::memcpy(buf.data() + old_sz, &val, sizeof(T));
}

inline bool read_str_mem(const std::uint8_t*& cur, const std::uint8_t* end, std::string& s) {
    if (static_cast<std::size_t>(end - cur) < sizeof(std::uint16_t)) return false;
    std::uint16_t len = 0;
    std::memcpy(&len, cur, sizeof(len));
    cur += sizeof(len);
    if (static_cast<std::size_t>(end - cur) < len) return false;
    s.assign(reinterpret_cast<const char*>(cur), len);
    cur += len;
    return true;
}

template <typename T>
inline void read_pod_unchecked(const std::uint8_t*& cur, T& val) noexcept {
    std::memcpy(&val, cur, sizeof(T));
    cur += sizeof(T);
}

// Read-only memory-mapped spill file with clean empty-file and fread fallback handling.
class MappedSpillFile {
public:
    MappedSpillFile() = default;
    ~MappedSpillFile() { close(); }

    MappedSpillFile(const MappedSpillFile&) = delete;
    MappedSpillFile& operator=(const MappedSpillFile&) = delete;

    bool open(const std::filesystem::path& path) {
        close();
        int fd = ::open(path.c_str(), O_RDONLY);
        if (fd < 0) return false;

        struct stat st{};
        if (::fstat(fd, &st) != 0) {
            ::close(fd);
            return false;
        }
        if (st.st_size <= 0) {
            ::close(fd);
            is_open_ = true;
            return true;
        }

        std::size_t sz = static_cast<std::size_t>(st.st_size);
        void* p = ::mmap(nullptr, sz, PROT_READ, MAP_PRIVATE, fd, 0);
        ::close(fd);
        if (p != MAP_FAILED) {
            ::madvise(p, sz, MADV_SEQUENTIAL);
            mapped_ = p;
            data_ = static_cast<const std::uint8_t*>(p);
            size_ = sz;
            is_open_ = true;
            return true;
        }

        // Fallback if mmap is unsupported for the file/filesystem
        std::FILE* fp = std::fopen(path.c_str(), "rb");
        if (!fp) return false;
        fallback_buf_.resize(sz);
        std::size_t nread = std::fread(fallback_buf_.data(), 1, sz, fp);
        std::fclose(fp);
        fallback_buf_.resize(nread);
        data_ = fallback_buf_.data();
        size_ = fallback_buf_.size();
        is_open_ = true;
        return true;
    }

    void close() noexcept {
        if (mapped_ != nullptr) {
            ::munmap(mapped_, size_);
            mapped_ = nullptr;
        }
        fallback_buf_.clear();
        data_ = nullptr;
        size_ = 0;
        is_open_ = false;
    }

    bool is_open() const noexcept { return is_open_; }
    const std::uint8_t* begin() const noexcept { return data_; }
    const std::uint8_t* end() const noexcept { return data_ + size_; }

private:
    void* mapped_ = nullptr;
    std::vector<std::uint8_t> fallback_buf_;
    const std::uint8_t* data_ = nullptr;
    std::size_t size_ = 0;
    bool is_open_ = false;
};

void write_spilled_segment(std::FILE* fp, const SpilledSegment& seg) {
    if (!fp) return;
    thread_local std::vector<std::uint8_t> buf;
    buf.clear();
    append_raw_str(buf, seg.city);
    append_raw_str(buf, seg.street);
    append_raw_str(buf, seg.postcode);
    append_raw_pod(buf, seg.lat_e5);
    append_raw_pod(buf, seg.lon_e5);
    append_raw_pod(buf, seg.start_node_id);
    append_raw_pod(buf, seg.end_node_id);
    append_raw_pod(buf, seg.start_lat_e5);
    append_raw_pod(buf, seg.start_lon_e5);
    append_raw_pod(buf, seg.end_lat_e5);
    append_raw_pod(buf, seg.end_lon_e5);
    append_raw_pod(buf, seg.map_ref_first);
    append_raw_pod(buf, seg.map_ref_second);
    std::fwrite(buf.data(), 1, buf.size(), fp);
}

bool read_spilled_segment(const std::uint8_t*& cur, const std::uint8_t* end, SpilledSegment& seg) {
    if (!read_str_mem(cur, end, seg.city)) return false;
    if (!read_str_mem(cur, end, seg.street)) return false;
    if (!read_str_mem(cur, end, seg.postcode)) return false;
    constexpr std::size_t kFixedBytes =
        sizeof(seg.lat_e5) + sizeof(seg.lon_e5) +
        sizeof(seg.start_node_id) + sizeof(seg.end_node_id) +
        sizeof(seg.start_lat_e5) + sizeof(seg.start_lon_e5) +
        sizeof(seg.end_lat_e5) + sizeof(seg.end_lon_e5) +
        sizeof(seg.map_ref_first) + sizeof(seg.map_ref_second);
    if (static_cast<std::size_t>(end - cur) < kFixedBytes) return false;
    read_pod_unchecked(cur, seg.lat_e5);
    read_pod_unchecked(cur, seg.lon_e5);
    read_pod_unchecked(cur, seg.start_node_id);
    read_pod_unchecked(cur, seg.end_node_id);
    read_pod_unchecked(cur, seg.start_lat_e5);
    read_pod_unchecked(cur, seg.start_lon_e5);
    read_pod_unchecked(cur, seg.end_lat_e5);
    read_pod_unchecked(cur, seg.end_lon_e5);
    read_pod_unchecked(cur, seg.map_ref_first);
    read_pod_unchecked(cur, seg.map_ref_second);
    return true;
}

void write_spilled_addr(std::FILE* fp, const SpilledAddr& ap) {
    if (!fp) return;
    thread_local std::vector<std::uint8_t> buf;
    buf.clear();
    append_raw_str(buf, ap.city);
    append_raw_str(buf, ap.street);
    append_raw_str(buf, ap.postcode);
    append_raw_pod(buf, ap.house_num);
    append_raw_pod(buf, ap.lon_e5);
    append_raw_pod(buf, ap.lat_e5);
    std::fwrite(buf.data(), 1, buf.size(), fp);
}

bool read_spilled_addr(const std::uint8_t*& cur, const std::uint8_t* end, SpilledAddr& ap) {
    if (!read_str_mem(cur, end, ap.city)) return false;
    if (!read_str_mem(cur, end, ap.street)) return false;
    if (!read_str_mem(cur, end, ap.postcode)) return false;
    constexpr std::size_t kFixedBytes =
        sizeof(ap.house_num) + sizeof(ap.lon_e5) + sizeof(ap.lat_e5);
    if (static_cast<std::size_t>(end - cur) < kFixedBytes) return false;
    read_pod_unchecked(cur, ap.house_num);
    read_pod_unchecked(cur, ap.lon_e5);
    read_pod_unchecked(cur, ap.lat_e5);
    return true;
}

// ============================================================================
// Page & Section Builders
// ============================================================================

void pagify_slotted_list(
    const std::vector<std::vector<std::uint8_t>>& records,
    std::vector<PageWithBound>& out_pages,
    std::size_t page_cut) {
    std::size_t idx = 0;
    while (idx < records.size()) {
        std::vector<std::vector<std::uint8_t>> batch;
        std::size_t cur_bytes = 2;
        while (idx < records.size()) {
            const auto& r = records[idx];
            if (!batch.empty() && cur_bytes + 2 + r.size() > page_cut) {
                break;
            }
            batch.push_back(r);
            cur_bytes += 2 + r.size();
            ++idx;
        }
        out_pages.push_back({build_slot_page({}, batch), static_cast<std::uint32_t>(idx - 1)});
    }
}

void append_dir_and_trie(
    std::vector<std::uint8_t>& dir_rows,
    std::int32_t parent_id,
    int kind,
    int language,
    const std::vector<std::vector<std::uint8_t>>& trie_pages,
    std::vector<PageWithBound>& target_trie_group_pages) {
    std::uint32_t rel_page = static_cast<std::uint32_t>(target_trie_group_pages.size());
    for (const auto& tp : trie_pages) {
        target_trie_group_pages.push_back({tp, 0});
    }
    std::uint32_t packed = static_cast<std::uint32_t>(kind & 0x7F) |
                           (static_cast<std::uint32_t>(language & 0xFF) << 7) |
                           ((rel_page & 0x1FFFFu) << 15);
    append_s32_le(dir_rows, parent_id);
    append_u32_le(dir_rows, packed);
}

std::vector<std::uint8_t> display_string_rec(std::uint8_t language, const std::string& text) {
    std::vector<std::uint8_t> rec;
    rec.reserve(1 + text.size());
    rec.push_back(language);
    append_str(rec, text);
    return rec;
}

void pack_city_pages_meta(
    const std::vector<FlatCityMeta>& flat_cities,
    std::vector<PageWithBound>& out) {
    std::size_t idx = 0;
    while (idx < flat_cities.size()) {
        std::uint32_t min_cluster = flat_cities[idx].cluster_id;
        std::vector<std::vector<std::uint8_t>> batch;
        std::size_t cur_bytes = 3 + 2;
        while (idx < flat_cities.size()) {
            const auto& fc = flat_cities[idx];
            if (fc.cluster_id < min_cluster || (fc.cluster_id - min_cluster) > 0xFFFFu) {
                break;
            }
            std::size_t rec_size = 13 + (fc.has_streets() ? 2 : 0);
            if (!batch.empty() && cur_bytes + 2 + rec_size > kSlottedPageCut) {
                break;
            }
            std::vector<std::uint8_t> cb;
            cb.reserve(rec_size);
            std::uint16_t lead = static_cast<std::uint16_t>(0x8000u | (fc.state_idx & 0x3FFFu));
            append_u16_le(cb, lead);
            append_u24_le(cb, fc.name_list_id);
            append_s32_le(cb, fc.lat_e5);
            append_s32_le(cb, fc.lon_e5);
            if (fc.has_streets()) {
                std::uint16_t c_delta = static_cast<std::uint16_t>(fc.cluster_id - min_cluster);
                append_u16_le(cb, c_delta);
            }
            batch.push_back(std::move(cb));
            cur_bytes += 2 + rec_size;
            ++idx;
        }
        std::vector<std::uint8_t> prefix;
        append_u24_le(prefix, min_cluster);
        out.push_back({build_slot_page(prefix, batch), flat_cities[idx - 1].global_id});
    }
}

void pack_cluster_pages(
    const std::vector<FlatCluster>& flat_clusters,
    const std::map<std::uint32_t, std::pair<std::uint32_t, std::uint32_t>>& cluster_street_range,
    std::vector<PageWithBound>& out) {
    std::size_t idx = 0;
    while (idx < flat_clusters.size()) {
        std::uint32_t city_delta_base = flat_clusters[idx].city_ids.empty() ? 0 : flat_clusters[idx].city_ids[0];
        std::vector<std::vector<std::uint8_t>> batch;
        std::size_t cur_bytes = 3 + 2;
        while (idx < flat_clusters.size()) {
            const auto& cl = flat_clusters[idx];
            std::uint32_t max_delta = 0;
            bool underflow = false;
            for (std::uint32_t cid : cl.city_ids) {
                if (cid < city_delta_base) {
                    underflow = true;
                    break;
                }
                max_delta = std::max(max_delta, cid - city_delta_base);
            }
            if (underflow || max_delta > 0xFFFFu) {
                break;
            }
            auto sr_it = cluster_street_range.find(cl.global_id);
            std::uint32_t first_st = (sr_it != cluster_street_range.end()) ? sr_it->second.first : 0;
            std::uint32_t last_st = (sr_it != cluster_street_range.end()) ? sr_it->second.second : 0;

            std::vector<std::uint8_t> rec;
            rec.reserve(8 + cl.city_ids.size() * 2);
            append_u16_le(rec, static_cast<std::uint16_t>(cl.state_idx & 0xFFFFu));
            append_u24_le(rec, first_st);
            append_u24_le(rec, last_st);
            for (std::uint32_t cid : cl.city_ids) {
                append_u16_le(rec, static_cast<std::uint16_t>(cid - city_delta_base));
            }
            if (!batch.empty() && cur_bytes + 2 + rec.size() > kSlottedPageCut) {
                break;
            }
            cur_bytes += 2 + rec.size();
            batch.push_back(std::move(rec));
            ++idx;
        }
        std::vector<std::uint8_t> prefix;
        append_u24_le(prefix, city_delta_base);
        out.push_back({build_slot_page(prefix, batch), flat_clusters[idx - 1].global_id});
    }
}

void pack_nearby_city_pages_meta(
    const std::vector<FlatCityMeta>& flat_cities,
    std::vector<PageWithBound>& out) {
    std::size_t n = flat_cities.size();
    if (n == 0) {
        return;
    }
    std::vector<std::vector<std::uint8_t>> g4_recs(n);
    if (n == 1) {
        pagify_slotted_list(g4_recs, out, kSlottedPageCut);
        return;
    }

    std::vector<std::size_t> by_lat(n);
    for (std::size_t i = 0; i < n; ++i) {
        by_lat[i] = i;
    }
    std::sort(by_lat.begin(), by_lat.end(), [&](std::size_t a, std::size_t b) {
        if (flat_cities[a].lat_e5 != flat_cities[b].lat_e5)
            return flat_cities[a].lat_e5 < flat_cities[b].lat_e5;
        if (flat_cities[a].lon_e5 != flat_cities[b].lon_e5)
            return flat_cities[a].lon_e5 < flat_cities[b].lon_e5;
        return a < b;
    });

    constexpr double kDegToRad = 3.14159265358979323846 / 180.0;
    std::size_t k = std::min<std::size_t>(kMaxNearbyCities, n - 1);
    std::vector<std::uint32_t> best_ids(k);
    std::vector<double> best_dist2(k);

    for (std::size_t pos = 0; pos < n; ++pos) {
        std::size_t i = by_lat[pos];
        std::size_t count = 0;
        for (int dir = -1; dir <= 1; dir += 2) {
            for (std::size_t step = 1;; ++step) {
                std::ptrdiff_t p = static_cast<std::ptrdiff_t>(pos) + dir * static_cast<std::ptrdiff_t>(step);
                if (p < 0 || static_cast<std::size_t>(p) >= n) {
                    break;
                }
                std::size_t j = by_lat[static_cast<std::size_t>(p)];
                double d_lat = (flat_cities[j].lat_e5 - flat_cities[i].lat_e5) * 1e-5;
                double d_lat2 = d_lat * d_lat;
                if (count == k && d_lat2 > best_dist2[k - 1]) {
                    break;
                }
                double raw_dlon = std::abs(static_cast<double>(flat_cities[j].lon_e5 - flat_cities[i].lon_e5)) * 1e-5;
                if (raw_dlon > 180.0) {
                    raw_dlon = 360.0 - raw_dlon;
                }
                double cos_mid = std::cos(((flat_cities[i].lat_e5 + flat_cities[j].lat_e5) * 0.5e-5) * kDegToRad);
                double d_lon = raw_dlon * cos_mid;
                double dist2 = d_lat2 + d_lon * d_lon;

                std::uint32_t j_u32 = static_cast<std::uint32_t>(j);
                if (count < k || dist2 < best_dist2[k - 1] ||
                    (dist2 == best_dist2[k - 1] && j_u32 < best_ids[k - 1])) {
                    std::size_t ins = count < k ? count : k - 1;
                    while (ins > 0 && (dist2 < best_dist2[ins - 1] ||
                                       (dist2 == best_dist2[ins - 1] && j_u32 < best_ids[ins - 1]))) {
                        if (ins < k) {
                            best_dist2[ins] = best_dist2[ins - 1];
                            best_ids[ins] = best_ids[ins - 1];
                        }
                        --ins;
                    }
                    best_dist2[ins] = dist2;
                    best_ids[ins] = j_u32;
                    if (count < k) {
                        ++count;
                    }
                }
            }
        }
        std::vector<std::uint8_t> rec;
        for (std::size_t m = 0; m < count; ++m) {
            write_v22_be(rec, best_ids[m]);
        }
        g4_recs[i] = std::move(rec);
    }
    pagify_slotted_list(g4_recs, out, kSlottedPageCut);
}

std::vector<FoldedCountryPlan> pack_headers_with_section_cap(
    const std::vector<CountryHeader>& countries,
    std::size_t max_sections) {
    std::size_t max_states = max_sections - 1;
    std::size_t total_states = 0;
    for (const auto& c : countries) {
        total_states += c.states.size();
    }
    if (total_states <= max_states) {
        std::vector<FoldedCountryPlan> out;
        out.reserve(countries.size());
        for (const auto& c : countries) {
            FoldedCountryPlan cp;
            cp.iso_code = c.iso_code;
            cp.display_name = c.display_name;
            cp.language_id = c.language_id;
            for (const auto& s : c.states) {
                FoldedStatePlan sp;
                sp.display_name = s.display_name;
                sp.language_id = s.language_id;
                sp.sorted_cities = s.cities;
                std::sort(sp.sorted_cities.begin(), sp.sorted_cities.end(),
                          [](const CityHeader& a, const CityHeader& b) {
                              return to_upper_ascii(a.display_name) < to_upper_ascii(b.display_name);
                          });
                OrigSliceMeta sl;
                sl.source_state_idx = s.source_state_idx;
                sl.orig_sorted_city_indices.resize(sp.sorted_cities.size());
                for (std::size_t i = 0; i < sp.sorted_cities.size(); ++i) {
                    sl.orig_sorted_city_indices[i] = i;
                }
                sp.slices.push_back(std::move(sl));
                cp.states.push_back(std::move(sp));
            }
            out.push_back(std::move(cp));
        }
        return out;
    }

    struct TaggedCityItem {
        CityHeader header;
        std::size_t slice_idx = 0;
        std::size_t orig_pos = 0;
    };

    struct HeaderStateBucket {
        int id = 0;
        std::string base_name;
        std::uint8_t language_id = kDefaultLanguage;
        int merged_others = 0;
        std::uint64_t weight = 0;
        std::vector<TaggedCityItem> cities;
        std::vector<std::size_t> slice_source_states;
        std::vector<std::size_t> slice_city_counts;

        void absorb(HeaderStateBucket& other) {
            if (other.weight > weight) {
                base_name = other.base_name;
                language_id = other.language_id;
            }
            std::size_t slice_base = slice_source_states.size();
            for (auto& tc : other.cities) {
                tc.slice_idx += slice_base;
                cities.push_back(std::move(tc));
            }
            slice_source_states.insert(slice_source_states.end(),
                                       other.slice_source_states.begin(), other.slice_source_states.end());
            slice_city_counts.insert(slice_city_counts.end(),
                                     other.slice_city_counts.begin(), other.slice_city_counts.end());
            weight += other.weight;
            merged_others += 1 + other.merged_others;
        }

        std::string effective_name() const {
            return merged_others == 0 ? base_name : (base_name + " (+" + std::to_string(merged_others) + ")");
        }
    };

    struct HeaderCountryBucket {
        int id = 0;
        std::string iso_code;
        std::string display_name;
        std::uint8_t language_id = kDefaultLanguage;
        std::vector<HeaderStateBucket> states;
    };

    std::vector<HeaderCountryBucket> country_buckets(countries.size());
    int state_id_seq = 0;
    for (std::size_t ci = 0; ci < countries.size(); ++ci) {
        const auto& c = countries[ci];
        auto& cb = country_buckets[ci];
        cb.id = static_cast<int>(ci);
        cb.iso_code = c.iso_code;
        cb.display_name = c.display_name;
        cb.language_id = c.language_id;
        for (const auto& s : c.states) {
            HeaderStateBucket sb;
            sb.id = state_id_seq++;
            sb.base_name = s.display_name;
            sb.language_id = s.language_id;
            std::uint64_t w = std::max<std::uint64_t>(1, s.cities.size());
            std::vector<CityHeader> orig_sorted = s.cities;
            std::sort(orig_sorted.begin(), orig_sorted.end(),
                      [](const CityHeader& a, const CityHeader& b) {
                          return to_upper_ascii(a.display_name) < to_upper_ascii(b.display_name);
                      });
            for (std::size_t k = 0; k < orig_sorted.size(); ++k) {
                w += orig_sorted[k].street_count;
                sb.cities.push_back({orig_sorted[k], 0, k});
            }
            sb.weight = w;
            sb.slice_source_states.push_back(s.source_state_idx);
            sb.slice_city_counts.push_back(orig_sorted.size());
            cb.states.push_back(std::move(sb));
        }
    }

    auto state_cmp = [](const HeaderStateBucket& a, const HeaderStateBucket& b) {
        if (a.weight != b.weight) return a.weight < b.weight;
        return a.id < b.id;
    };

    while (total_states > max_states) {
        HeaderCountryBucket* best_cb = nullptr;
        std::uint64_t best_w = std::numeric_limits<std::uint64_t>::max();
        for (auto& cb : country_buckets) {
            if (cb.states.size() >= 2) {
                auto min_it = std::min_element(cb.states.begin(), cb.states.end(), state_cmp);
                if (min_it->weight < best_w) {
                    best_w = min_it->weight;
                    best_cb = &cb;
                }
            }
        }
        if (!best_cb) break;
        std::sort(best_cb->states.begin(), best_cb->states.end(), state_cmp);
        best_cb->states[0].absorb(best_cb->states[1]);
        best_cb->states.erase(best_cb->states.begin() + 1);
        --total_states;
    }

    if (total_states > max_states) {
        std::vector<HeaderCountryBucket> non_empty;
        std::vector<HeaderCountryBucket> empty_c;
        for (auto& cb : country_buckets) {
            if (cb.states.empty()) empty_c.push_back(std::move(cb));
            else non_empty.push_back(std::move(cb));
        }
        while (total_states > max_states && non_empty.size() >= 2) {
            std::sort(non_empty.begin(), non_empty.end(), [](const HeaderCountryBucket& a, const HeaderCountryBucket& b) {
                if (a.states[0].weight != b.states[0].weight) return a.states[0].weight < b.states[0].weight;
                return a.id < b.id;
            });
            bool keep_second = non_empty[1].states[0].weight > non_empty[0].states[0].weight;
            non_empty[0].states[0].absorb(non_empty[1].states[0]);
            if (keep_second) {
                non_empty[0].id = non_empty[1].id;
                non_empty[0].iso_code = non_empty[1].iso_code;
                non_empty[0].display_name = non_empty[1].display_name;
                non_empty[0].language_id = non_empty[1].language_id;
            }
            non_empty.erase(non_empty.begin() + 1);
            --total_states;
        }
        country_buckets = std::move(empty_c);
        country_buckets.insert(country_buckets.end(),
                               std::make_move_iterator(non_empty.begin()),
                               std::make_move_iterator(non_empty.end()));
        std::sort(country_buckets.begin(), country_buckets.end(),
                  [](const HeaderCountryBucket& a, const HeaderCountryBucket& b) { return a.id < b.id; });
    }

    std::vector<FoldedCountryPlan> out_countries;
    out_countries.reserve(country_buckets.size());
    for (auto& cb : country_buckets) {
        std::sort(cb.states.begin(), cb.states.end(),
                  [](const HeaderStateBucket& a, const HeaderStateBucket& b) { return a.id < b.id; });
        FoldedCountryPlan fcp;
        fcp.iso_code = cb.iso_code;
        fcp.display_name = cb.display_name;
        fcp.language_id = cb.language_id;
        for (auto& sb : cb.states) {
            FoldedStatePlan fsp;
            fsp.display_name = sb.effective_name();
            fsp.language_id = sb.language_id;
            std::sort(sb.cities.begin(), sb.cities.end(), [](const TaggedCityItem& a, const TaggedCityItem& b) {
                return to_upper_ascii(a.header.display_name) < to_upper_ascii(b.header.display_name);
            });
            fsp.slices.resize(sb.slice_source_states.size());
            for (std::size_t si = 0; si < sb.slice_source_states.size(); ++si) {
                fsp.slices[si].source_state_idx = sb.slice_source_states[si];
                fsp.slices[si].orig_sorted_city_indices.resize(sb.slice_city_counts[si]);
            }
            fsp.sorted_cities.reserve(sb.cities.size());
            for (std::size_t pos = 0; pos < sb.cities.size(); ++pos) {
                fsp.sorted_cities.push_back(sb.cities[pos].header);
                fsp.slices[sb.cities[pos].slice_idx].orig_sorted_city_indices[sb.cities[pos].orig_pos] = pos;
            }
            fcp.states.push_back(std::move(fsp));
        }
        out_countries.push_back(std::move(fcp));
    }
    return out_countries;
}

std::vector<std::uint8_t> encode_group16_page(const std::vector<IntersectionPoint>& pts, std::size_t start, std::size_t end) {
    std::vector<std::uint8_t> out;
    std::size_t idx = start;
    while (idx < end) {
        std::int32_t first_lon_t = pts[idx].lon_e5 / 2;
        std::int32_t first_lat_t = pts[idx].lat_e5 / 2;
        std::int32_t lon_base = first_lon_t >> 12;
        std::int32_t lat_base = first_lat_t >> 12;
        std::vector<std::uint32_t> packed;
        while (idx < end && packed.size() < 0xFFFFu) {
            std::int32_t lon_t = pts[idx].lon_e5 / 2;
            std::int32_t lat_t = pts[idx].lat_e5 / 2;
            std::int32_t dl = lon_t - (lon_base << 12);
            std::int32_t da = lat_t - (lat_base << 12);
            if (dl < 0 || dl > 0xFFF || da < 0 || da > 0xFFF) {
                break;
            }
            packed.push_back(static_cast<std::uint32_t>((dl << 12) | da));
            ++idx;
        }
        append_u16_le(out, static_cast<std::uint16_t>(lon_base & 0xFFFF));
        append_u16_le(out, static_cast<std::uint16_t>(lat_base & 0xFFFF));
        append_u16_le(out, static_cast<std::uint16_t>(packed.size()));
        for (std::uint32_t w : packed) {
            append_u24_le(out, w);
        }
    }
    return out;
}

void pack_intersection_coords_and_links(
    const std::vector<IntersectionPoint>& intersections,
    std::vector<PageWithBound>& group16_pages,
    std::map<std::uint32_t, std::vector<std::pair<std::uint32_t, std::uint32_t>>>& street_intersections) {
    for (std::uint32_t pt_id = 0; pt_id < intersections.size(); ++pt_id) {
        const auto& p = intersections[pt_id];
        for (std::uint32_t sid : p.local_street_indices) {
            auto& vec = street_intersections[sid];
            for (std::uint32_t other : p.local_street_indices) {
                if (other != sid) {
                    vec.emplace_back(other, pt_id);
                }
            }
        }
    }
    for (std::size_t start = 0; start < intersections.size(); start += kGroup16PointsPerPage) {
        std::size_t end = std::min(intersections.size(), start + kGroup16PointsPerPage);
        group16_pages.push_back({
            encode_group16_page(intersections, start, end),
            static_cast<std::uint32_t>(end - 1)
        });
    }
}

struct Triple {
    std::uint32_t scope = 0;
    std::uint32_t name_id = 0;
    std::uint32_t point_id = 0;
};

void pack_street_point_runs(std::vector<Triple>& triples, std::vector<PageWithBound>& out_pages) {
    if (triples.empty()) {
        return;
    }
    std::sort(triples.begin(), triples.end(), [](const Triple& a, const Triple& b) {
        if (a.scope != b.scope) return a.scope < b.scope;
        if (a.name_id != b.name_id) return a.name_id < b.name_id;
        return a.point_id < b.point_id;
    });
    std::vector<std::pair<std::uint64_t, Triple>> bucket_entries;
    bucket_entries.reserve(triples.size());
    std::uint64_t prev_key = std::numeric_limits<std::uint64_t>::max();
    for (const auto& t : triples) {
        std::uint64_t key = (static_cast<std::uint64_t>(t.scope) << 24) | (t.name_id & 0xFFFFFFu);
        if (key == prev_key) continue;
        prev_key = key;
        std::uint64_t bkey = (static_cast<std::uint64_t>(t.scope) << 16) | ((t.name_id >> 8) & 0xFFFFu);
        bucket_entries.emplace_back(bkey, t);
    }
    triples.clear();

    std::stable_sort(bucket_entries.begin(), bucket_entries.end(),
                     [](const auto& a, const auto& b) { return a.first < b.first; });

    std::vector<std::uint8_t> page_buf;
    std::uint32_t last_scope = 0;
    std::uint32_t last_name = 0;
    std::size_t run_start = 0;
    while (run_start < bucket_entries.size()) {
        const std::uint64_t bkey = bucket_entries[run_start].first;
        std::size_t run_end = run_start + 1;
        while (run_end < bucket_entries.size() && bucket_entries[run_end].first == bkey) {
            ++run_end;
        }
        const std::size_t count = run_end - run_start;
        const std::uint32_t scope = bucket_entries[run_start].second.scope;
        const std::uint32_t high_bucket = (bucket_entries[run_start].second.name_id >> 8) & 0xFFFFu;
        append_u16_le(page_buf, static_cast<std::uint16_t>(scope & 0xFFFFu));
        append_u16_le(page_buf, static_cast<std::uint16_t>(high_bucket));
        append_u16_le(page_buf, static_cast<std::uint16_t>(count));
        for (std::size_t i = run_start; i < run_end; ++i) {
            const auto& p = bucket_entries[i].second;
            append_u24_le(page_buf, p.name_id);
            append_u24_le(page_buf, p.point_id);
        }
        last_scope = scope;
        last_name = bucket_entries[run_end - 1].second.name_id;
        if (page_buf.size() >= kGroup14_15PageMin) {
            std::uint32_t bound = (last_scope << 15) | ((last_name >> 8) & 0x7FFFu);
            out_pages.push_back({std::move(page_buf), bound});
            page_buf.clear();
        }
        run_start = run_end;
    }
    if (!page_buf.empty()) {
        std::uint32_t bound = (last_scope << 15) | ((last_name >> 8) & 0x7FFFu);
        out_pages.push_back({std::move(page_buf), bound});
    }
}

std::vector<std::uint8_t> build_u15_tagged_table(
    const std::vector<std::vector<std::uint8_t>>& records,
    const std::vector<std::uint16_t>& high_tags) {
    std::size_t base_offset = 2 * (records.size() + 1);
    std::vector<std::uint16_t> raw(records.size() + 1);
    std::size_t cur = base_offset;
    for (std::size_t i = 0; i < records.size(); ++i) {
        raw[i] = static_cast<std::uint16_t>((cur & 0x7FFFu) | high_tags[i]);
        cur += records[i].size();
    }
    raw[records.size()] = static_cast<std::uint16_t>(cur & 0x7FFFu);
    std::vector<std::uint8_t> out;
    out.reserve(cur);
    for (std::uint16_t w : raw) {
        append_u16_le(out, w);
    }
    for (const auto& r : records) {
        append_bytes(out, r);
    }
    return out;
}

void pack_regional_group12_name_pages(
    const std::vector<std::string>& names,
    std::uint8_t language_id,
    const GlobalDictionary& dict,
    std::vector<PageWithBound>& out_pages) {
    std::size_t idx = 0;
    while (idx < names.size()) {
        std::unordered_map<std::string, std::uint16_t> local_tok_map;
        std::vector<std::vector<std::uint8_t>> local_tok_recs;
        std::vector<std::uint16_t> local_tok_tags;
        std::vector<std::vector<std::uint8_t>> name_recs;
        std::size_t rec_payload_bytes = 0;
        std::size_t tok_payload_bytes = 0;

        while (idx < names.size() && name_recs.size() < kGroup12MaxRecsPerPage) {
            const std::string& nm = names[idx];
            if (idx == 0 && nm.empty()) {
                name_recs.push_back(std::vector<std::uint8_t>{0});
                ++idx;
                continue;
            }
            auto toks = dict.tokenize(nm);
            std::vector<DictToken> new_toks;
            std::vector<std::uint8_t> n_rec;
            n_rec.push_back(language_id);
            std::size_t added_tok_bytes = 0;
            for (const auto& t : toks) {
                std::string key = (t.is_ref ? ("R:" + std::to_string(t.group6_id) + ":") : "L:") + t.text;
                auto it = local_tok_map.find(key);
                std::uint16_t tid = 0;
                if (it == local_tok_map.end()) {
                    // Check if already in new_toks
                    bool found_in_new = false;
                    for (std::size_t ni = 0; ni < new_toks.size(); ++ni) {
                        const auto& nt = new_toks[ni];
                        std::string nkey = (nt.is_ref ? ("R:" + std::to_string(nt.group6_id) + ":") : "L:") + nt.text;
                        if (nkey == key) {
                            tid = static_cast<std::uint16_t>(local_tok_recs.size() + ni);
                            found_in_new = true;
                            break;
                        }
                    }
                    if (!found_in_new) {
                        tid = static_cast<std::uint16_t>(local_tok_recs.size() + new_toks.size());
                        std::vector<std::uint8_t> tb;
                        if (t.is_ref) {
                            write_v15_be(tb, static_cast<std::uint16_t>(t.group6_id));
                        }
                        append_str(tb, t.text);
                        added_tok_bytes += 2 + tb.size();
                        new_toks.push_back(t);
                    }
                } else {
                    tid = it->second;
                }
                write_v15_be(n_rec, tid);
            }
            std::size_t proj_name_end = 2 * (name_recs.size() + 2) + rec_payload_bytes + n_rec.size();
            std::size_t proj_tok_end = proj_name_end + 2 * (local_tok_recs.size() + new_toks.size() + 1) +
                                       tok_payload_bytes + added_tok_bytes;
            if (!name_recs.empty() && (proj_name_end > 0x3FFFu || proj_tok_end > kGroup12MaxBodyBytes)) {
                break;
            }
            for (const auto& t : new_toks) {
                std::string key = (t.is_ref ? ("R:" + std::to_string(t.group6_id) + ":") : "L:") + t.text;
                std::uint16_t tid = static_cast<std::uint16_t>(local_tok_recs.size());
                local_tok_map.emplace(key, tid);
                std::vector<std::uint8_t> tb;
                if (t.is_ref) {
                    write_v15_be(tb, static_cast<std::uint16_t>(t.group6_id));
                }
                append_str(tb, t.text);
                tok_payload_bytes += tb.size();
                local_tok_recs.push_back(std::move(tb));
                local_tok_tags.push_back(t.is_ref ? 0x8000u : 0u);
            }
            rec_payload_bytes += n_rec.size();
            name_recs.push_back(std::move(n_rec));
            ++idx;
        }
        auto name_part = build_slot_page({}, name_recs);
        auto tok_part = build_u15_tagged_table(local_tok_recs, local_tok_tags);
        name_part.insert(name_part.end(), tok_part.begin(), tok_part.end());
        out_pages.push_back({std::move(name_part), static_cast<std::uint32_t>(idx - 1)});
    }
}

std::vector<std::uint8_t> encode_map_ref_runs(std::vector<MapRefKey> refs) {
    if (refs.empty()) return {};
    std::sort(refs.begin(), refs.end());
    refs.erase(std::unique(refs.begin(), refs.end()), refs.end());

    std::vector<std::uint8_t> out;
    std::size_t i = 0;
    while (i < refs.size()) {
        std::uint32_t fw = refs[i].first_word;
        std::size_t j = i;
        while (j < refs.size() && refs[j].first_word == fw && (j - i) < 255) {
            ++j;
        }
        std::uint8_t cnt = static_cast<std::uint8_t>(j - i);
        append_u32_le(out, fw);
        append_u8(out, cnt);
        for (std::size_t k = i; k < j; ++k) {
            append_u32_le(out, refs[k].second_word);
        }
        i = j;
    }
    return out;
}

std::vector<std::vector<PageWithBound>> build_regional_section_groups(
    std::uint32_t city_id_base,
    std::uint8_t language_id,
    const std::vector<FlatCity>& state_cities,
    const std::vector<IntersectionPoint>& intersections,
    const GlobalDictionary& dict) {
    std::vector<std::vector<PageWithBound>> groups(24);

    struct StreetEntry {
        std::uint32_t street_id = 0;
        std::uint32_t city_id = 0;
        std::uint32_t cluster_id = 0;
        const StreetSpec* spec = nullptr;
        std::vector<std::uint32_t> name_ids;
    };

    std::map<std::string, std::set<std::uint32_t>> postal_to_cities;
    for (const auto& fc : state_cities) {
        for (const auto& pc : fc.spec.postal_codes) {
            postal_to_cities[pc].insert(fc.global_id);
        }
        for (const auto& s : fc.spec.streets) {
            for (const auto& pc : s.postal_codes) {
                postal_to_cities[pc].insert(fc.global_id);
            }
        }
    }
    std::vector<std::string> postal_codes;
    postal_codes.reserve(postal_to_cities.size());
    std::unordered_map<std::string, std::uint32_t> postal_slot_map;
    for (const auto& kv : postal_to_cities) {
        postal_slot_map.emplace(kv.first, static_cast<std::uint32_t>(postal_codes.size()));
        postal_codes.push_back(kv.first);
    }

    std::vector<StreetEntry> streets;
    std::unordered_map<std::string, std::uint32_t> distinct_name_map;
    std::vector<std::string> distinct_names_by_id;
    distinct_names_by_id.emplace_back(""); // slot 0 empty

    std::unordered_map<std::uint32_t, std::unordered_set<std::uint32_t>> cities_by_name_id;
    std::unordered_map<std::uint32_t, std::vector<std::uint32_t>> name_id_to_streets;

    for (const auto& fc : state_cities) {
        for (const auto& s : fc.spec.streets) {
            std::uint32_t street_id = static_cast<std::uint32_t>(streets.size());
            std::vector<std::uint32_t> name_ids;
            std::string trimmed = trim_str(s.primary_name);
            if (!trimmed.empty()) {
                auto it = distinct_name_map.find(trimmed);
                std::uint32_t nid = 0;
                if (it == distinct_name_map.end()) {
                    nid = static_cast<std::uint32_t>(distinct_names_by_id.size());
                    distinct_name_map.emplace(trimmed, nid);
                    distinct_names_by_id.push_back(trimmed);
                } else {
                    nid = it->second;
                }
                name_ids.push_back(nid);
                name_id_to_streets[nid].push_back(street_id);
                cities_by_name_id[nid].insert(fc.global_id);
            }
            streets.push_back({street_id, fc.global_id, fc.cluster_id, &s, std::move(name_ids)});
        }
    }

    if (streets.empty() && postal_codes.empty()) {
        return groups;
    }
    distinct_name_map.clear();

    // Group 16 coordinates & Group 14/15 intersections
    std::map<std::uint32_t, std::vector<std::pair<std::uint32_t, std::uint32_t>>> street_intersections;
    if (!intersections.empty()) {
        pack_intersection_coords_and_links(intersections, groups[16], street_intersections);
        std::vector<Triple> city_triples;
        std::vector<Triple> postal_triples;
        for (std::uint32_t pt_id = 0; pt_id < intersections.size(); ++pt_id) {
            for (std::uint32_t sid : intersections[pt_id].local_street_indices) {
                if (sid >= streets.size()) continue;
                const auto& st = streets[sid];
                std::uint32_t local_city = st.city_id - city_id_base;
                for (std::uint32_t nid : st.name_ids) {
                    city_triples.push_back({local_city, nid, pt_id});
                    for (const auto& pc : st.spec->postal_codes) {
                        auto pit = postal_slot_map.find(pc);
                        if (pit != postal_slot_map.end()) {
                            postal_triples.push_back({pit->second, nid, pt_id});
                        }
                    }
                }
            }
        }
        pack_street_point_runs(city_triples, groups[14]);
        pack_street_point_runs(postal_triples, groups[15]);
    }

    // Group 13 house points
    std::unordered_map<std::uint32_t, std::uint16_t> street_house_list_id;
    std::vector<std::vector<std::uint8_t>> g13_slots;
    for (const auto& st : streets) {
        if (!st.spec->house_points.empty() && g13_slots.size() < 65535) {
            std::vector<HousePointSpec> sorted_hp = st.spec->house_points;
            if (sorted_hp.size() > 1) {
                std::sort(sorted_hp.begin(), sorted_hp.end());
                sorted_hp.erase(std::unique(sorted_hp.begin(), sorted_hp.end()), sorted_hp.end());
            }
            std::vector<std::uint8_t> buf;
            buf.reserve(sorted_hp.size() * 14);
            for (const auto& pt : sorted_hp) {
                append_u16_le(buf, static_cast<std::uint16_t>(pt.house_num & 0xFFFF));
                append_u32_le(buf, 0);
                append_s32_le(buf, pt.coord_x);
                append_s32_le(buf, pt.coord_y);
            }
            street_house_list_id.emplace(st.street_id, static_cast<std::uint16_t>(g13_slots.size()));
            g13_slots.push_back(std::move(buf));
        }
    }
    if (!g13_slots.empty()) {
        pagify_slotted_list(g13_slots, groups[13], kSlottedPageCut);
        g13_slots.clear();
    }

    // Group 0: regional streets
    if (!streets.empty()) {
        std::size_t s_idx = 0;
        while (s_idx < streets.size()) {
            std::uint32_t cluster_base = streets[s_idx].cluster_id;
            std::uint32_t first_nid = !streets[s_idx].name_ids.empty() ? streets[s_idx].name_ids[0] : 0u;
            std::uint32_t name_list_base = (first_nid >= 1u) ? 1u : 0u;
            std::vector<std::vector<std::uint8_t>> batch;
            std::size_t cur_bytes = 12 + 2;
            while (s_idx < streets.size()) {
                const auto& st = streets[s_idx];
                std::uint32_t target_nid = !st.name_ids.empty() ? st.name_ids[0] : 0u;
                if (st.cluster_id < cluster_base || (st.cluster_id - cluster_base) > 0xFFFFu ||
                    target_nid < name_list_base || (target_nid - name_list_base) > 0x3FFFFFu) {
                    break;
                }
                std::uint32_t c_delta = st.cluster_id - cluster_base;
                std::uint32_t nl_delta = target_nid - name_list_base;
                bool has_int = street_intersections.find(st.street_id) != street_intersections.end();
                auto hit = street_house_list_id.find(st.street_id);
                bool has_house = hit != street_house_list_id.end();
                bool wide_cluster = c_delta > 255;
                std::uint8_t flags = static_cast<std::uint8_t>(
                    (has_int ? 0x01u : 0u) | (has_house ? 0x02u : 0u) | (wide_cluster ? 0x04u : 0u));

                std::vector<std::uint8_t> rb;
                rb.push_back(flags);
                if (wide_cluster) {
                    append_u16_le(rb, static_cast<std::uint16_t>(c_delta));
                } else {
                    rb.push_back(static_cast<std::uint8_t>(c_delta));
                }
                write_v22_be(rb, nl_delta);
                if (has_house) {
                    append_u16_le(rb, hit->second);
                }
                if (!batch.empty() && cur_bytes + 2 + rb.size() > kSlottedPageCut) {
                    break;
                }
                cur_bytes += 2 + rb.size();
                batch.push_back(std::move(rb));
                ++s_idx;
            }
            std::vector<std::uint8_t> prefix;
            append_u32_le(prefix, cluster_base);
            append_u32_le(prefix, name_list_base);
            append_u32_le(prefix, 0);
            groups[0].push_back({build_slot_page(prefix, batch), streets[s_idx - 1].street_id});
        }
    }
    street_house_list_id.clear();

    // Group 2: regional map ref runs
    bool any_map_refs = false;
    for (const auto& st : streets) {
        if (!st.spec->map_refs.empty()) {
            any_map_refs = true;
            break;
        }
    }
    if (any_map_refs) {
        std::vector<std::vector<std::uint8_t>> map_ref_slots;
        map_ref_slots.reserve(streets.size());
        for (const auto& st : streets) {
            map_ref_slots.push_back(encode_map_ref_runs(st.spec->map_refs));
        }
        pagify_slotted_list(map_ref_slots, groups[2], kSlottedPageCut);
    }

    // Group 3: intersections
    if (!intersections.empty()) {
        std::vector<std::vector<std::uint8_t>> g3_slots(streets.size());
        for (std::size_t si = 0; si < streets.size(); ++si) {
            auto it = street_intersections.find(streets[si].street_id);
            if (it != street_intersections.end() && !it->second.empty()) {
                auto& links = it->second;
                std::sort(links.begin(), links.end(),
                          [](const auto& a, const auto& b) { return a.first < b.first; });
                std::vector<std::uint8_t> rec;
                std::uint32_t prev_neighbor = 0;
                for (const auto& ln : links) {
                    write_v22_be(rec, ln.first - prev_neighbor);
                    append_u24_le(rec, ln.second);
                    prev_neighbor = ln.first;
                }
                g3_slots[si] = std::move(rec);
            }
        }
        pagify_slotted_list(g3_slots, groups[3], kSlottedPageCut);
    }
    street_intersections.clear();

    // Group 5: name_id -> [distinctCityCount, sorted delta street_ids]
    {
        std::vector<std::vector<std::uint8_t>> g5_slots(distinct_names_by_id.size());
        for (std::uint32_t nid = 0; nid < distinct_names_by_id.size(); ++nid) {
            auto st_it = name_id_to_streets.find(nid);
            std::vector<std::uint32_t> st_ids;
            if (st_it != name_id_to_streets.end()) {
                st_ids = st_it->second;
                std::sort(st_ids.begin(), st_ids.end());
            }
            auto c_it = cities_by_name_id.find(nid);
            std::uint16_t city_cnt = static_cast<std::uint16_t>(
                c_it != cities_by_name_id.end() ? std::min<std::size_t>(c_it->second.size(), 0x7FFFu) : 0);
            std::vector<std::uint8_t> rec;
            write_v15_be(rec, city_cnt);
            std::uint32_t prev = 0;
            for (std::uint32_t sid : st_ids) {
                write_v22_be(rec, sid - prev);
                prev = sid;
            }
            g5_slots[nid] = std::move(rec);
        }
        pagify_slotted_list(g5_slots, groups[5], kSlottedPageCut);
    }
    name_id_to_streets.clear();
    cities_by_name_id.clear();

    // Group 7, 9, 10: postal codes
    if (!postal_codes.empty()) {
        std::vector<std::vector<std::uint8_t>> g7_recs;
        g7_recs.reserve(postal_codes.size());
        for (const auto& code : postal_codes) {
            std::size_t len = std::min<std::size_t>(code.size(), 127);
            std::vector<std::uint8_t> rec;
            rec.push_back(static_cast<std::uint8_t>(0x80u | len));
            rec.insert(rec.end(),
                       reinterpret_cast<const std::uint8_t*>(code.data()),
                       reinterpret_cast<const std::uint8_t*>(code.data()) + len);
            for (std::uint32_t cid : postal_to_cities[code]) {
                write_v22_be(rec, cid);
            }
            g7_recs.push_back(std::move(rec));
        }
        pagify_slotted_list(g7_recs, groups[7], kSlottedPageCut);
        g7_recs.clear();
        postal_to_cities.clear();

        std::vector<std::vector<std::uint8_t>> g9_bytes(state_cities.size());
        for (std::size_t ci = 0; ci < state_cities.size(); ++ci) {
            const auto& fc = state_cities[ci];
            std::set<std::uint32_t> slots;
            for (const auto& pc : fc.spec.postal_codes) {
                auto pit = postal_slot_map.find(pc);
                if (pit != postal_slot_map.end()) slots.insert(pit->second);
            }
            for (const auto& s : fc.spec.streets) {
                for (const auto& pc : s.postal_codes) {
                    auto pit = postal_slot_map.find(pc);
                    if (pit != postal_slot_map.end()) slots.insert(pit->second);
                }
            }
            for (std::uint32_t sl : slots) {
                write_v22_be(g9_bytes[ci], sl);
            }
        }
        pagify_slotted_list(g9_bytes, groups[9], kSlottedPageCut);
        g9_bytes.clear();

        std::vector<std::vector<std::uint8_t>> g10_bytes(streets.size());
        for (std::size_t si = 0; si < streets.size(); ++si) {
            std::set<std::uint32_t> slots;
            for (const auto& pc : streets[si].spec->postal_codes) {
                auto pit = postal_slot_map.find(pc);
                if (pit != postal_slot_map.end()) slots.insert(pit->second);
            }
            for (std::uint32_t sl : slots) {
                write_v22_be(g10_bytes[si], sl << 1);
            }
        }
        pagify_slotted_list(g10_bytes, groups[10], kSlottedPageCut);
        g10_bytes.clear();
    }
    postal_slot_map.clear();

    // Group 11: street_id -> Group 12 name_list IDs (slot 0 empty)
    {
        std::vector<std::vector<std::uint8_t>> g11_slots(streets.size() + 1);
        for (std::size_t si = 0; si < streets.size(); ++si) {
            for (std::uint32_t nid : streets[si].name_ids) {
                write_v22_be(g11_slots[si + 1], nid);
            }
        }
        pagify_slotted_list(g11_slots, groups[11], kSlottedPageCut);
    }

    // Group 12: tokenized regional street names
    pack_regional_group12_name_pages(distinct_names_by_id, language_id, dict, groups[12]);

    // Groups 18/19/20 -> Group 23 tries
    std::vector<std::uint8_t> g18_rows;
    std::vector<std::uint8_t> g19_rows;
    std::vector<std::uint8_t> g20_rows;

    if (!postal_codes.empty()) {
        std::vector<std::pair<std::string, std::uint32_t>> all_postal_trie;
        all_postal_trie.reserve(postal_codes.size());
        for (std::uint32_t i = 0; i < postal_codes.size(); ++i) {
            all_postal_trie.emplace_back(to_upper_ascii(postal_codes[i]), i << 1);
        }
        append_dir_and_trie(g18_rows, -1, 4, 0,
                            compile_trie_pages(all_postal_trie, nullptr, 1), groups[23]);
    }

    std::unordered_map<std::string, std::uint32_t> state_street_map;
    std::size_t street_cursor = 0;
    for (const auto& fc : state_cities) {
        if (fc.spec.streets.empty()) {
            continue;
        }
        std::unordered_map<std::string, std::uint32_t> city_street_map;
        while (street_cursor < streets.size() && streets[street_cursor].city_id == fc.global_id) {
            const auto& st = streets[street_cursor++];
            for (std::uint32_t nid : st.name_ids) {
                std::string up = to_upper_ascii(distinct_names_by_id[nid]);
                city_street_map.emplace(up, nid);
                state_street_map.emplace(up, nid);
            }
        }
        std::vector<std::pair<std::string, std::uint32_t>> city_entries(
            city_street_map.begin(), city_street_map.end());
        append_dir_and_trie(g19_rows, static_cast<std::int32_t>(fc.global_id), 5, language_id,
                            compile_trie_pages(city_entries, &dict, 1), groups[23]);
    }

    if (!state_street_map.empty()) {
        std::vector<std::pair<std::string, std::uint32_t>> state_entries(
            state_street_map.begin(), state_street_map.end());
        append_dir_and_trie(g20_rows, -1, 5, language_id,
                            compile_trie_pages(state_entries, &dict, 1), groups[23]);
    }

    if (!g18_rows.empty()) groups[18].push_back({std::move(g18_rows), 0});
    if (!g19_rows.empty()) groups[19].push_back({std::move(g19_rows), 0});
    if (!g20_rows.empty()) groups[20].push_back({std::move(g20_rows), 0});
    return groups;
}

std::uint64_t pack_section_to_stream(
    std::fstream& fs,
    std::uint64_t sec_start_offset,
    std::uint8_t sec_idx,
    std::uint32_t city_id_base,
    std::vector<std::vector<PageWithBound>>& groups,
    std::uint32_t& out_page_count) {
    std::uint32_t total_pages = 0;
    for (const auto& g : groups) {
        total_pages += static_cast<std::uint32_t>(g.size());
    }
    out_page_count = total_pages;

    std::size_t payload_start_rel = 12 + groups.size() * 4 + (static_cast<std::size_t>(total_pages) + 1) * 8;
    fs.seekp(static_cast<std::streamoff>(sec_start_offset + payload_start_rel));

    std::uint32_t crc = 0;
    std::vector<std::uint32_t> encoded_page_offsets(total_pages);
    std::vector<std::uint32_t> logical_bounds(total_pages);
    std::vector<std::uint32_t> raw_group_descs(groups.size());

    std::uint32_t running_page = 0;
    std::size_t page_cursor = 0;
    std::uint64_t cur_rel_offset = payload_start_rel;

    for (std::size_t gi = 0; gi < groups.size(); ++gi) {
        auto& grp = groups[gi];
        raw_group_descs[gi] = ((static_cast<std::uint32_t>(grp.size()) & 0x1FFFFu) << 15) |
                              (running_page & 0x7FFFu);
        running_page += static_cast<std::uint32_t>(grp.size());
        for (std::size_t pi = 0; pi < grp.size(); ++pi) {
            const auto& decoded = grp[pi].decoded_bytes;
            std::vector<std::uint8_t> compressed = zlib_compress(decoded.data(), decoded.size(), 6);
            std::size_t packed_len = 3 + compressed.size();
            bool beneficial = !compressed.empty() &&
                              (decoded.size() >= packed_len + 256) &&
                              (packed_len * 10ULL < decoded.size() * 9ULL);

            std::vector<std::uint8_t> page_bytes;
            if (beneficial) {
                page_bytes.reserve(packed_len);
                append_u24_le(page_bytes, static_cast<std::uint32_t>(decoded.size()));
                append_bytes(page_bytes, compressed);
            } else {
                page_bytes = decoded;
            }
            encoded_page_offsets[page_cursor] = static_cast<std::uint32_t>(cur_rel_offset) |
                                                  (beneficial ? 0x80000000u : 0u);
            logical_bounds[page_cursor] = grp[pi].logical_bound;
            ++page_cursor;

            crc = ieee_crc32(crc, page_bytes.data(), page_bytes.size());
            fs.write(reinterpret_cast<const char*>(page_bytes.data()),
                     static_cast<std::streamsize>(page_bytes.size()));
            cur_rel_offset += page_bytes.size();
            grp[pi].decoded_bytes.clear();
            grp[pi].decoded_bytes.shrink_to_fit();
        }
    }

    std::vector<std::uint8_t> prefix;
    prefix.reserve(payload_start_rel);
    append_u32_le(prefix, ((total_pages & 0xFFFFFFu) << 8) | static_cast<std::uint32_t>(sec_idx));
    append_u32_le(prefix, crc);
    append_u32_le(prefix, city_id_base);
    for (std::uint32_t rg : raw_group_descs) {
        append_u32_le(prefix, rg);
    }
    for (std::size_t i = 0; i < total_pages; ++i) {
        append_u32_le(prefix, encoded_page_offsets[i]);
        append_u32_le(prefix, logical_bounds[i]);
    }
    append_u32_le(prefix, static_cast<std::uint32_t>(cur_rel_offset));
    append_u32_le(prefix, 0);

    fs.seekp(static_cast<std::streamoff>(sec_start_offset));
    fs.write(reinterpret_cast<const char*>(prefix.data()),
             static_cast<std::streamsize>(prefix.size()));
    std::uint64_t end_offset = sec_start_offset + cur_rel_offset;
    fs.seekp(static_cast<std::streamoff>(end_offset));
    return end_offset;
}

} // namespace

AcCompiler::Result AcCompiler::compile(
    const OsmReader::Result& osm_data,
    const LmoreCompiler::Result& lmore_res,
    const std::string& ac_out_path,
    const RegionProfile& profile,
    const CompileConfig& cfg) {
    namespace fs = std::filesystem;

    std::string def_country = RoutingSemantics::normalize_country_code(cfg.default_country);
    if (def_country.empty()) def_country = cfg.default_country.empty() ? "USA" : cfg.default_country;
    std::string def_state = cfg.default_state.empty()
        ? std::string()
        : RoutingSemantics::normalize_state_code(collapse_spaces(cfg.default_state), def_country);
    std::string def_city = cfg.default_city.empty() ? "Unknown" : collapse_spaces(cfg.default_city);

    std::int32_t center_lat_e5 = (osm_data.summary.min_lat_e5 + osm_data.summary.max_lat_e5) / 2;
    std::int32_t center_lon_e5 = (osm_data.summary.min_lon_e5 + osm_data.summary.max_lon_e5) / 2;

    // Load edge placements if provided
    std::vector<EdgePlacement> placements;
    bool has_placements_file = false;
    if (!lmore_res.placements_file.empty()) {
        std::ifstream pfs(lmore_res.placements_file, std::ios::binary | std::ios::ate);
        if (pfs.is_open()) {
            std::streamsize sz = pfs.tellg();
            if (sz > 0) {
                pfs.seekg(0);
                std::size_t cnt = static_cast<std::size_t>(sz) / sizeof(EdgePlacement);
                placements.resize(cnt);
                pfs.read(reinterpret_cast<char*>(placements.data()),
                         static_cast<std::streamsize>(cnt * sizeof(EdgePlacement)));
                has_placements_file = true;
            }
        }
    }

    // Spill directory for per-state segments & address points
    fs::path spill_dir = fs::path(cfg.work_dir.empty() ? "/tmp" : cfg.work_dir) / "ac_spill";
    std::error_code ec;
    fs::remove_all(spill_dir, ec);
    fs::create_directories(spill_dir, ec);

    struct StateSpillInfo {
        std::size_t id = 0;
        std::string country;
        std::string state;
        bool has_addrs = false;
    };
    std::map<std::pair<std::string, std::string>, std::size_t> state_key_to_id;
    std::vector<StateSpillInfo> states_info;

    auto get_state_id = [&](const std::string& c, const std::string& s) -> std::size_t {
        auto key = std::make_pair(c, s);
        auto it = state_key_to_id.find(key);
        if (it != state_key_to_id.end()) return it->second;
        std::size_t id = states_info.size();
        state_key_to_id.emplace(key, id);
        states_info.push_back({id, c, s, false});
        return id;
    };

    // LRU-like stream cache (keep up to 32 open spill streams at once to stay well below ulimit -n)
    struct StreamPool {
        struct FileCloser {
            void operator()(std::FILE* fp) const noexcept {
                if (fp) std::fclose(fp);
            }
        };
        using UniqueFile = std::unique_ptr<std::FILE, FileCloser>;

        fs::path dir;
        std::string prefix;
        std::unordered_map<std::size_t, UniqueFile> open_streams;
        std::queue<std::size_t> order;

        std::FILE* get(std::size_t id) {
            auto it = open_streams.find(id);
            if (it != open_streams.end()) return it->second.get();
            if (open_streams.size() >= 32) {
                std::size_t evict = order.front();
                order.pop();
                open_streams.erase(evict);
            }
            fs::path p = dir / (prefix + std::to_string(id) + ".bin");
            UniqueFile fp(std::fopen(p.c_str(), "ab"));
            if (fp) {
                std::setvbuf(fp.get(), nullptr, _IOFBF, 65536);
            }
            std::FILE* raw = fp.get();
            open_streams.emplace(id, std::move(fp));
            order.push(id);
            return raw;
        }
        void close_all() { open_streams.clear(); }
    };

    StreamPool seg_pool{spill_dir, "seg_", {}, {}};
    std::uint64_t road_idx = 0;
    std::unordered_map<std::string, std::unordered_map<std::string, std::uint64_t>> country_state_counts;

    for (int b = 0; b < osm_data.summary.num_buckets; ++b) {
        std::vector<RoadSegment> roads;
        std::string bpath = osm_data.road_bucket_path(b);
        if (!TileSpillReader::read_roads(bpath, roads)) {
            continue;
        }
        for (const auto& seg : roads) {
            std::uint64_t idx = road_idx++;
            std::string street_name = trim_str(seg.name);
            if (street_name.empty() || street_name.size() > 120 || seg.points.empty()) {
                continue;
            }
            EdgePlacement pl{};
            if (has_placements_file) {
                if (idx >= placements.size() || placements[idx].record_idx == 0xFFFFFFFFu) {
                    continue;
                }
                pl = placements[idx];
            }
            std::string raw_country = !seg.country.empty() ? seg.country : def_country;
            std::string norm_country = RoutingSemantics::normalize_country_code(raw_country);
            std::string eff_country = collapse_spaces(norm_country.empty() ? raw_country : norm_country);
            if (eff_country.empty()) eff_country = def_country;

            std::string eff_state = RoutingSemantics::normalize_state_code(
                !seg.state.empty() ? collapse_spaces(seg.state) : def_state, eff_country);
            if (!eff_state.empty()) {
                country_state_counts[eff_country][eff_state] += 1;
            }
            std::string eff_city = collapse_spaces(!seg.city.empty() ? seg.city : def_city);
            if (eff_city.empty()) eff_city = def_city;

            std::size_t sid = get_state_id(eff_country, eff_state);
            SpilledSegment sseg;
            sseg.city = eff_city;
            sseg.street = street_name;
            sseg.postcode = seg.postcode;
            sseg.lat_e5 = seg.points.front().lat_e5;
            sseg.lon_e5 = seg.points.front().lon_e5;
            sseg.start_node_id = seg.start_node_id;
            sseg.end_node_id = seg.end_node_id;
            sseg.start_lat_e5 = seg.points.front().lat_e5;
            sseg.start_lon_e5 = seg.points.front().lon_e5;
            sseg.end_lat_e5 = seg.points.back().lat_e5;
            sseg.end_lon_e5 = seg.points.back().lon_e5;
            MapRefKey mr = MapRefKey::make(pl.record_idx, 0, 0, pl.local_node_ordinal, true, pl.owned_ordinal);
            sseg.map_ref_first = mr.first_word;
            sseg.map_ref_second = mr.second_word;
            write_spilled_segment(seg_pool.get(sid), sseg);
        }
    }
    seg_pool.close_all();
    placements.clear();
    placements.shrink_to_fit();

    // Resolve any empty-state bucket per country: merge into dominant state (>=80%) or label "Unknown".
    std::unordered_map<std::string, std::string> country_fallback_state;
    for (const auto& [c, counts] : country_state_counts) {
        std::uint64_t total = 0;
        std::string best_state;
        std::uint64_t best_cnt = 0;
        for (const auto& [st, cnt] : counts) {
            total += cnt;
            if (cnt > best_cnt) {
                best_cnt = cnt;
                best_state = st;
            }
        }
        if (total > 0 && best_cnt * 5 >= total * 4) {
            country_fallback_state[c] = best_state;
        }
    }
    for (auto& st : states_info) {
        if (!st.state.empty()) continue;
        auto fit = country_fallback_state.find(st.country);
        std::string target_state = (fit != country_fallback_state.end()) ? fit->second : std::string("Unknown");
        auto tit = state_key_to_id.find(std::make_pair(st.country, target_state));
        if (tit != state_key_to_id.end() && tit->second != st.id) {
            fs::path src_p = spill_dir / ("seg_" + std::to_string(st.id) + ".bin");
            fs::path dst_p = spill_dir / ("seg_" + std::to_string(tit->second) + ".bin");
            std::ifstream src(src_p, std::ios::binary);
            std::ofstream dst(dst_p, std::ios::binary | std::ios::app);
            if (src.is_open() && dst.is_open()) {
                dst << src.rdbuf();
            }
            src.close();
            fs::remove(src_p, ec);
        } else {
            st.state = target_state;
            state_key_to_id.emplace(std::make_pair(st.country, target_state), st.id);
        }
    }

    // Case-insensitive state lookup for address points
    std::unordered_map<std::string, std::size_t> upper_state_lookup;
    for (const auto& st : states_info) {
        if (st.state.empty()) continue;
        upper_state_lookup.emplace(to_upper_ascii(st.country) + std::string(1, '\0') + to_upper_ascii(st.state), st.id);
    }

    if (cfg.ac_emit_house_points || osm_data.summary.address_points > 0) {
        StreamPool addr_pool{spill_dir, "addr_", {}, {}};
        for (int b = 0; b < osm_data.summary.num_buckets; ++b) {
        std::vector<AddressPoint> addrs;
        std::string bpath = osm_data.addr_bucket_path(b);
        if (!TileSpillReader::read_addresses(bpath, addrs)) {
            continue;
        }
        for (const auto& ap : addrs) {
            std::string street = trim_str(ap.street);
            if (street.empty()) continue;
            if (!cfg.ac_emit_house_points && trim_str(ap.postcode).empty()) continue;
            int hnum = parse_house_number(ap.house_number);
            if (cfg.ac_emit_house_points && hnum < 0) continue;

            std::string raw_country = !ap.country.empty() ? ap.country : def_country;
            std::string norm_country = RoutingSemantics::normalize_country_code(raw_country);
            std::string eff_country = collapse_spaces(norm_country.empty() ? raw_country : norm_country);
            if (eff_country.empty()) eff_country = def_country;
            std::string c_up = to_upper_ascii(eff_country);
            std::string eff_state = RoutingSemantics::normalize_state_code(
                !ap.state.empty() ? collapse_spaces(ap.state) : def_state, c_up);
            if (eff_state.empty()) {
                auto fit = country_fallback_state.find(eff_country);
                eff_state = (fit != country_fallback_state.end()) ? fit->second : std::string("Unknown");
            }
            std::string s_up = to_upper_ascii(eff_state);

            auto sit = upper_state_lookup.find(c_up + std::string(1, '\0') + s_up);
            if (sit == upper_state_lookup.end()) continue;
            std::size_t sid = sit->second;

            auto write_ap = [&](const std::string& city_str) {
                SpilledAddr sa;
                sa.city = city_str;
                sa.street = street;
                sa.postcode = trim_str(ap.postcode);
                sa.house_num = hnum;
                sa.lon_e5 = ap.lon_e5;
                sa.lat_e5 = ap.lat_e5;
                write_spilled_addr(addr_pool.get(sid), sa);
                states_info[sid].has_addrs = true;
            };

            std::string city = collapse_spaces(ap.city);
            if (city.empty()) {
                city = collapse_spaces(osm_data.admin_index.lookup_city(ap.lat_e5, ap.lon_e5));
            }
            if (city.empty()) {
                city = def_city;
            }
            write_ap(city);

            if (!ap.city.empty()) {
                std::string resolved = collapse_spaces(osm_data.admin_index.lookup_city(ap.lat_e5, ap.lon_e5));
                if (!resolved.empty() && to_upper_ascii(resolved) != to_upper_ascii(city)) {
                    write_ap(resolved);
                }
            }
        }
        }
        addr_pool.close_all();
    }

    // Pass 1: Build CountryHeader / StateHeader / CityHeader one state at a time
    std::map<std::string, std::vector<StateHeader>> country_states;
    std::uint32_t total_streets = 0;

    for (const auto& st : states_info) {
        fs::path seg_path = spill_dir / ("seg_" + std::to_string(st.id) + ".bin");
        MappedSpillFile seg_file;
        if (!seg_file.open(seg_path)) continue;

        struct CityHeaderAccum {
            std::int64_t sum_lat = 0;
            std::int64_t sum_lon = 0;
            std::uint64_t seg_count = 0;
            std::unordered_set<std::string> streets;
        };
        std::map<std::string, CityHeaderAccum> city_map;
        const std::uint8_t* cur = seg_file.begin();
        const std::uint8_t* end = seg_file.end();
        SpilledSegment sseg;
        while (read_spilled_segment(cur, end, sseg)) {
            auto& cha = city_map[sseg.city];
            cha.sum_lat += sseg.lat_e5;
            cha.sum_lon += sseg.lon_e5;
            cha.seg_count += 1;
            cha.streets.insert(sseg.street);
        }
        if (city_map.empty()) continue;

        std::vector<std::string> sorted_cities;
        sorted_cities.reserve(city_map.size());
        for (const auto& kv : city_map) {
            sorted_cities.push_back(kv.first);
        }
        std::sort(sorted_cities.begin(), sorted_cities.end(),
                  [](const std::string& a, const std::string& b) {
                      return to_upper_ascii(a) < to_upper_ascii(b);
                  });

        StateHeader sh;
        sh.source_state_idx = st.id;
        sh.display_name = st.state;
        sh.language_id = kDefaultLanguage;
        std::uint32_t cluster_key = 0;
        for (const auto& cname : sorted_cities) {
            const auto& cha = city_map[cname];
            std::int32_t clat = cha.seg_count > 0 ? static_cast<std::int32_t>(cha.sum_lat / static_cast<std::int64_t>(cha.seg_count)) : center_lat_e5;
            std::int32_t clon = cha.seg_count > 0 ? static_cast<std::int32_t>(cha.sum_lon / static_cast<std::int64_t>(cha.seg_count)) : center_lon_e5;
            std::uint32_t scnt = static_cast<std::uint32_t>(cha.streets.size());
            total_streets += scnt;
            sh.cities.push_back({cname, clat, clon, cluster_key++, scnt});
        }
        country_states[st.country].push_back(std::move(sh));
    }

    // Fallback if zero streets
    if (total_streets == 0) {
        CityHeader ch{def_city, center_lat_e5, center_lon_e5, 0, 1};
        StateHeader sh{0, def_state.empty() ? std::string("Unknown") : def_state, {ch}, kDefaultLanguage};
        country_states[def_country].push_back(std::move(sh));
        total_streets = 1;
    }

    std::vector<CountryHeader> country_headers;
    for (auto& kv : country_states) {
        CountryHeader ch;
        ch.iso_code = kv.first;
        ch.display_name = country_display_name(kv.first);
        ch.states = std::move(kv.second);
        ch.language_id = kDefaultLanguage;
        country_headers.push_back(std::move(ch));
    }
    country_states.clear();

    // Fold states to <= 253
    std::vector<FoldedCountryPlan> folded_countries = pack_headers_with_section_cap(country_headers, kMaxSections);
    country_headers.clear();

    GlobalDictionary dict = GlobalDictionary::create_for_region(profile.region_code);

    // Build Section 0 metadata
    std::vector<std::vector<std::uint8_t>> global_display_strings;
    global_display_strings.push_back(display_string_rec(0, "")); // 0 empty sentinel
    std::vector<std::vector<std::uint32_t>> global_name_lists(1);   // 0 empty
    std::vector<FlatState> flat_states;
    std::vector<std::vector<FlatCityMeta>> city_metas_by_state;
    std::vector<FlatCityMeta> flat_city_metas;
    std::vector<FlatCluster> flat_clusters;
    std::vector<std::vector<std::uint8_t>> country_recs;
    std::vector<FoldedStatePlan> state_plans;

    std::uint32_t g_state_cursor = 0;
    std::uint32_t g_city_cursor = 0;
    std::uint32_t g_cluster_cursor = 0;

    for (std::size_t ci = 0; ci < folded_countries.size(); ++ci) {
        const auto& c = folded_countries[ci];
        std::uint32_t c_g8 = static_cast<std::uint32_t>(global_display_strings.size());
        global_display_strings.push_back(display_string_rec(c.language_id, c.display_name));
        std::uint32_t c_g7 = static_cast<std::uint32_t>(global_name_lists.size());
        global_name_lists.push_back({c_g8});

        std::uint32_t first_state = g_state_cursor;
        for (const auto& s : c.states) {
            std::uint32_t s_idx = g_state_cursor++;
            std::uint32_t s_g8 = static_cast<std::uint32_t>(global_display_strings.size());
            global_display_strings.push_back(display_string_rec(s.language_id, s.display_name));
            std::uint32_t s_g7 = static_cast<std::uint32_t>(global_name_lists.size());
            global_name_lists.push_back({s_g8});

            std::uint32_t first_city = g_city_cursor;
            std::uint32_t first_cluster = g_cluster_cursor;
            std::vector<FlatCityMeta> state_city_metas;
            state_city_metas.reserve(s.sorted_cities.size());
            std::map<std::uint32_t, std::uint32_t> cluster_key_to_global;

            for (const auto& city : s.sorted_cities) {
                auto ckit = cluster_key_to_global.find(city.cluster_key);
                std::uint32_t cid = 0;
                if (ckit == cluster_key_to_global.end()) {
                    cid = g_cluster_cursor++;
                    cluster_key_to_global.emplace(city.cluster_key, cid);
                    flat_clusters.push_back({cid, s_idx, {}});
                } else {
                    cid = ckit->second;
                }
                std::uint32_t city_id = g_city_cursor++;
                std::uint32_t city_g8 = static_cast<std::uint32_t>(global_display_strings.size());
                global_display_strings.push_back(display_string_rec(s.language_id, city.display_name));
                std::uint32_t city_g7 = static_cast<std::uint32_t>(global_name_lists.size());
                global_name_lists.push_back({city_g8});

                FlatCityMeta fc{city_id, s_idx, cid, city_g7, city.display_name,
                                city.lat_e5, city.lon_e5, city.street_count};
                state_city_metas.push_back(fc);
                flat_city_metas.push_back(fc);
                flat_clusters[cid].city_ids.push_back(city_id);
            }
            std::uint32_t last_city = g_city_cursor - 1;
            std::uint32_t last_cluster = g_cluster_cursor - 1;
            city_metas_by_state.push_back(std::move(state_city_metas));
            flat_states.push_back({static_cast<std::uint32_t>(ci), s_idx, s.language_id, s_g7,
                                   first_city, last_city, first_cluster, last_cluster, s.display_name});
            state_plans.push_back(s);
        }
        std::uint32_t last_state = g_state_cursor - 1;
        std::vector<std::uint8_t> cb;
        cb.reserve(12);
        append_u32_le(cb, c_g7);
        append_u16_le(cb, static_cast<std::uint16_t>(first_state));
        append_u16_le(cb, static_cast<std::uint16_t>(last_state));
        for (std::size_t k = 0; k < 4; ++k) {
            cb.push_back(k < c.iso_code.size() ? static_cast<std::uint8_t>(c.iso_code[k]) : 0);
        }
        country_recs.push_back(std::move(cb));
    }

    // Compute cluster street ranges
    std::map<std::uint32_t, std::pair<std::uint32_t, std::uint32_t>> cluster_street_range;
    for (const auto& scm : city_metas_by_state) {
        std::uint32_t street_cursor = 0;
        for (const auto& fc : scm) {
            if (fc.street_count == 0) continue;
            std::uint32_t first = street_cursor;
            std::uint32_t last = street_cursor + fc.street_count - 1;
            street_cursor += fc.street_count;
            auto it = cluster_street_range.find(fc.cluster_id);
            if (it == cluster_street_range.end()) {
                cluster_street_range.emplace(fc.cluster_id, std::make_pair(first, last));
            } else {
                it->second.first = std::min(it->second.first, first);
                it->second.second = std::max(it->second.second, last);
            }
        }
    }

    // Build Section 0 groups (0..12)
    std::vector<std::vector<PageWithBound>> sec0_groups(13);
    {
        std::vector<std::uint8_t> g0;
        for (const auto& r : country_recs) append_bytes(g0, r);
        sec0_groups[0].push_back({std::move(g0), static_cast<std::uint32_t>(country_recs.size() - 1)});
        country_recs.clear();

        std::vector<std::uint8_t> g1;
        g1.reserve(flat_states.size() * 24);
        for (const auto& st : flat_states) {
            append_u32_le(g1, st.country_idx);
            append_u32_le(g1, st.name_list_id);
            append_u32_le(g1, st.first_city);
            append_u32_le(g1, st.last_city);
            append_u32_le(g1, st.first_cluster);
            append_u32_le(g1, st.last_cluster);
        }
        sec0_groups[1].push_back({std::move(g1), static_cast<std::uint32_t>(flat_states.size() - 1)});

        pack_city_pages_meta(flat_city_metas, sec0_groups[2]);
        pack_cluster_pages(flat_clusters, cluster_street_range, sec0_groups[3]);
        pack_nearby_city_pages_meta(flat_city_metas, sec0_groups[4]);
        flat_clusters.clear();
        cluster_street_range.clear();

        for (auto& pb : dict.build_group6_pages()) {
            sec0_groups[6].push_back({std::move(pb.first), pb.second});
        }

        std::vector<std::vector<std::uint8_t>> list_bytes(global_name_lists.size());
        for (std::size_t i = 0; i < global_name_lists.size(); ++i) {
            for (std::uint32_t v : global_name_lists[i]) {
                write_v22_be(list_bytes[i], v);
            }
        }
        global_name_lists.clear();
        pagify_slotted_list(list_bytes, sec0_groups[7], kSlottedPageCut);
        list_bytes.clear();
        pagify_slotted_list(global_display_strings, sec0_groups[8], kSlottedPageCut);
        global_display_strings.clear();

        std::vector<std::uint8_t> g9_rows;
        std::vector<std::uint8_t> g10_rows;
        std::vector<std::uint8_t> g11_rows;

        std::vector<std::pair<std::string, std::uint32_t>> country_map;
        for (std::uint32_t ci = 0; ci < folded_countries.size(); ++ci) {
            country_map.emplace_back(to_upper_ascii(folded_countries[ci].display_name), ci);
        }
        append_dir_and_trie(g9_rows, -1, 1, 0, compile_trie_pages(country_map, nullptr, 1), sec0_groups[12]);

        for (std::uint32_t ci = 0; ci < folded_countries.size(); ++ci) {
            std::vector<std::pair<std::string, std::uint32_t>> st_map;
            for (const auto& fs : flat_states) {
                if (fs.country_idx == ci) {
                    st_map.emplace_back(to_upper_ascii(fs.display_name), fs.state_idx);
                }
            }
            append_dir_and_trie(g10_rows, static_cast<std::int32_t>(ci), 2, 0,
                                compile_trie_pages(st_map, nullptr, 1), sec0_groups[12]);
        }

        std::unordered_map<std::string, std::uint32_t> all_cities_map;
        std::uint8_t common_city_lang = flat_states.empty() ? kDefaultLanguage : flat_states[0].language_id;
        std::size_t city_meta_cursor = 0;
        for (const auto& st : flat_states) {
            if (st.language_id != common_city_lang) {
                common_city_lang = 0;
            }
            std::unordered_map<std::string, std::uint32_t> state_city_map;
            while (city_meta_cursor < flat_city_metas.size() &&
                   flat_city_metas[city_meta_cursor].state_idx == st.state_idx) {
                const auto& fc = flat_city_metas[city_meta_cursor++];
                std::string k = to_upper_ascii(fc.display_name);
                state_city_map.emplace(k, fc.global_id);
                all_cities_map.emplace(k, fc.global_id);
            }
            std::vector<std::pair<std::string, std::uint32_t>> sc_entries(
                state_city_map.begin(), state_city_map.end());
            append_dir_and_trie(g11_rows, static_cast<std::int32_t>(st.state_idx), 3, st.language_id,
                                compile_trie_pages(sc_entries, &dict, 1), sec0_groups[12]);
        }
        std::vector<std::pair<std::string, std::uint32_t>> ac_entries(
            all_cities_map.begin(), all_cities_map.end());
        append_dir_and_trie(g11_rows, -1, 3, common_city_lang,
                            compile_trie_pages(ac_entries, &dict, 1), sec0_groups[12]);

        sec0_groups[9].push_back({std::move(g9_rows), 0});
        sec0_groups[10].push_back({std::move(g10_rows), 0});
        sec0_groups[11].push_back({std::move(g11_rows), 0});
    }
    flat_city_metas.clear();
    flat_city_metas.shrink_to_fit();

    // Open output file and stream sections
    fs::path out_path(ac_out_path);
    if (out_path.has_parent_path()) {
        fs::create_directories(out_path.parent_path(), ec);
    }
    std::fstream out_stream(ac_out_path, std::ios::binary | std::ios::out | std::ios::trunc);
    if (!out_stream.is_open()) {
        throw std::runtime_error("Failed to open ac.bin for writing: " + ac_out_path);
    }

    std::size_t section_count = 1 + flat_states.size();
    std::uint64_t sec_data_start = 28ULL + section_count * 8ULL;
    std::vector<std::uint64_t> sec_offsets(section_count, 0);
    std::vector<std::uint32_t> sec_page_counts(section_count, 0);

    std::uint64_t cursor = sec_data_start;
    sec_offsets[0] = cursor;
    cursor = pack_section_to_stream(out_stream, cursor, 0, 0xFFFFFFFFu, sec0_groups, sec_page_counts[0]);
    sec0_groups.clear();

    std::uint32_t total_house_points = 0;
    std::uint32_t total_intersections = 0;

    // Helper to load one source state from spill files
    auto load_source_state = [&](std::size_t src_state_idx,
                                 const std::vector<CityHeader>& expected_cities,
                                 std::vector<CitySpec>& out_cities,
                                 std::vector<IntersectionPoint>& out_intersections) {
        fs::path seg_path = spill_dir / ("seg_" + std::to_string(src_state_idx) + ".bin");
        MappedSpillFile seg_file;
        if (!seg_file.open(seg_path)) {
            // Fallback synthetic city
            CitySpec cs;
            cs.display_name = def_city;
            cs.lat_e5 = center_lat_e5;
            cs.lon_e5 = center_lon_e5;
            cs.cluster_key = 0;
            StreetSpec ss;
            ss.primary_name = "Unnamed Rd";
            ss.map_refs.push_back(MapRefKey::make(0, 0, 0, 0, true, 0));
            cs.streets.push_back(std::move(ss));
            out_cities.push_back(std::move(cs));
            return;
        }

        struct StreetAccum {
            std::vector<MapRefKey> map_refs;
            std::vector<std::string> zips;
            std::vector<std::int64_t> endpoint_nodes;
            std::vector<HousePointSpec> houses;

            void add_zip(const std::string& z) {
                for (const auto& existing : zips) {
                    if (existing == z) return;
                }
                zips.push_back(z);
            }
        };
        using StreetMap = std::unordered_map<std::string, StreetAccum>;
        std::unordered_map<std::string, StreetMap> by_city;
        std::unordered_map<std::string, std::set<std::string>> city_zips;
        FlatNodeCoordMap node_coords;

        const std::uint8_t* cur = seg_file.begin();
        const std::uint8_t* end = seg_file.end();
        SpilledSegment sseg;
        while (read_spilled_segment(cur, end, sseg)) {
            node_coords.emplace(sseg.start_node_id, sseg.start_lat_e5, sseg.start_lon_e5);
            node_coords.emplace(sseg.end_node_id, sseg.end_lat_e5, sseg.end_lon_e5);
            auto& sa = by_city[sseg.city][sseg.street];
            sa.map_refs.push_back({sseg.map_ref_first, sseg.map_ref_second});
            sa.endpoint_nodes.push_back(sseg.start_node_id);
            sa.endpoint_nodes.push_back(sseg.end_node_id);
            if (!sseg.postcode.empty()) {
                sa.add_zip(sseg.postcode);
                city_zips[sseg.city].insert(sseg.postcode);
            }
        }
        seg_file.close();

        // Build deterministic sorted views of cities and streets only once for lookups/emission.
        std::vector<std::pair<const std::string*, StreetMap*>> lex_cities;
        lex_cities.reserve(by_city.size());
        for (auto& ckv : by_city) {
            lex_cities.emplace_back(&ckv.first, &ckv.second);
        }
        std::sort(lex_cities.begin(), lex_cities.end(),
                  [](const auto& a, const auto& b) { return *a.first < *b.first; });

        auto sorted_streets_of = [](StreetMap& st_map) {
            std::vector<std::pair<const std::string*, StreetAccum*>> out;
            out.reserve(st_map.size());
            for (auto& skv : st_map) {
                out.emplace_back(&skv.first, &skv.second);
            }
            std::sort(out.begin(), out.end(),
                      [](const auto& a, const auto& b) { return *a.first < *b.first; });
            return out;
        };

        // Attach houses from addr_X.bin
        fs::path addr_path = spill_dir / ("addr_" + std::to_string(src_state_idx) + ".bin");
        MappedSpillFile addr_file;
        if (addr_file.open(addr_path)) {
            // Build per-city lookup maps
            struct CityLookups {
                StreetMap* exact = nullptr;
                std::unordered_map<std::string, StreetAccum*> upper;
                std::unordered_map<std::string, StreetAccum*> canon;
            };
            std::unordered_map<std::string, CityLookups> city_lookups;
            city_lookups.reserve(lex_cities.size());
            for (const auto& c_entry : lex_cities) {
                CityLookups cl;
                cl.exact = c_entry.second;
                cl.upper.reserve(c_entry.second->size());
                cl.canon.reserve(c_entry.second->size());
                for (const auto& s_entry : sorted_streets_of(*c_entry.second)) {
                    cl.upper.emplace(to_upper_ascii(*s_entry.first), s_entry.second);
                    std::string ck = canonical_street_key(*s_entry.first);
                    if (!ck.empty()) cl.canon.emplace(std::move(ck), s_entry.second);
                }
                city_lookups.emplace(to_upper_ascii(*c_entry.first), std::move(cl));
            }
            SpilledAddr sap;
            struct SpatialSeg {
                std::int32_t lat0, lon0, lat1, lon1;
                std::string canon;
                std::string city;
                StreetAccum* street = nullptr;
            };
            bool grid_built = false;
            std::unordered_map<std::uint64_t, std::vector<SpatialSeg>> spatial_grid;
            auto grid_key = [](std::int32_t clat, std::int32_t clon) -> std::uint64_t {
                return (static_cast<std::uint64_t>(static_cast<std::uint32_t>(clat)) << 32) |
                       static_cast<std::uint32_t>(clon);
            };
            auto cell_of = [](std::int32_t v) -> std::int32_t {
                return v >= 0 ? (v / 1000) : ((v - 999) / 1000);
            };
            auto ensure_spatial_grid = [&]() {
                if (grid_built) return;
                grid_built = true;
                for (const auto& c_entry : lex_cities) {
                    for (const auto& s_entry : sorted_streets_of(*c_entry.second)) {
                        std::string ck = canonical_street_key(*s_entry.first);
                        const auto& eps = s_entry.second->endpoint_nodes;
                        for (std::size_t ei = 0; ei + 1 < eps.size(); ei += 2) {
                            const auto* n0 = node_coords.find(eps[ei]);
                            const auto* n1 = node_coords.find(eps[ei + 1]);
                            if (!n0 || !n1) continue;
                            SpatialSeg ss{n0->lat_e5, n0->lon_e5,
                                          n1->lat_e5, n1->lon_e5,
                                          ck, *c_entry.first, s_entry.second};
                            std::int32_t mid_lat = (ss.lat0 + ss.lat1) / 2;
                            std::int32_t mid_lon = (ss.lon0 + ss.lon1) / 2;
                            spatial_grid[grid_key(cell_of(mid_lat), cell_of(mid_lon))].push_back(std::move(ss));
                        }
                    }
                }
            };
            auto pt_seg_dist_sq = [](std::int32_t plat, std::int32_t plon, const SpatialSeg& s) -> double {
                double dx = static_cast<double>(s.lon1 - s.lon0);
                double dy = static_cast<double>(s.lat1 - s.lat0);
                double len2 = dx * dx + dy * dy;
                double t = 0.0;
                if (len2 > 0.0) {
                    t = ((plon - s.lon0) * dx + (plat - s.lat0) * dy) / len2;
                    t = std::max(0.0, std::min(1.0, t));
                }
                double px = s.lon0 + t * dx - plon;
                double py = s.lat0 + t * dy - plat;
                return px * px + py * py;
            };

            const std::uint8_t* acur = addr_file.begin();
            const std::uint8_t* aend = addr_file.end();
            while (read_spilled_addr(acur, aend, sap)) {
                StreetAccum* target = nullptr;
                std::string matched_city = sap.city;
                std::string sap_canon = canonical_street_key(sap.street);
                auto cl_it = city_lookups.find(to_upper_ascii(sap.city));
                if (cl_it != city_lookups.end()) {
                    auto& cl = cl_it->second;
                    auto eit = cl.exact->find(sap.street);
                    if (eit != cl.exact->end()) target = &eit->second;
                    if (!target) {
                        auto uit = cl.upper.find(to_upper_ascii(sap.street));
                        if (uit != cl.upper.end()) target = uit->second;
                    }
                    if (!target && !sap_canon.empty()) {
                        auto cit = cl.canon.find(sap_canon);
                        if (cit != cl.canon.end()) target = cit->second;
                    }
                }
                if (!target) {
                    ensure_spatial_grid();
                    std::int32_t clat = cell_of(sap.lat_e5);
                    std::int32_t clon = cell_of(sap.lon_e5);
                    StreetAccum* best_canon = nullptr;
                    double best_canon_d2 = 150.0 * 150.0;
                    std::string best_canon_city;
                    StreetAccum* best_any = nullptr;
                    double best_any_d2 = 100.0 * 100.0;
                    std::string best_any_city;
                    for (std::int32_t dlat = -1; dlat <= 1; ++dlat) {
                        for (std::int32_t dlon = -1; dlon <= 1; ++dlon) {
                            auto git = spatial_grid.find(grid_key(clat + dlat, clon + dlon));
                            if (git == spatial_grid.end()) continue;
                            for (const auto& s : git->second) {
                                double d2 = pt_seg_dist_sq(sap.lat_e5, sap.lon_e5, s);
                                if (!sap_canon.empty() && s.canon == sap_canon && d2 < best_canon_d2) {
                                    best_canon_d2 = d2;
                                    best_canon = s.street;
                                    best_canon_city = s.city;
                                }
                                if (d2 < best_any_d2) {
                                    best_any_d2 = d2;
                                    best_any = s.street;
                                    best_any_city = s.city;
                                }
                            }
                        }
                    }
                    if (best_canon) {
                        target = best_canon;
                        matched_city = best_canon_city;
                    } else if (best_any) {
                        target = best_any;
                        matched_city = best_any_city;
                    }
                }
                if (target) {
                    if (cfg.ac_emit_house_points) {
                        target->houses.push_back({sap.house_num, sap.lon_e5, sap.lat_e5});
                        ++total_house_points;
                    }
                    if (!sap.postcode.empty()) {
                        std::size_t p = 0;
                        while (p < sap.postcode.size()) {
                            std::size_t q = sap.postcode.find(';', p);
                            if (q == std::string::npos) q = sap.postcode.size();
                            std::string z = trim_str(sap.postcode.substr(p, q - p));
                            if (!z.empty()) {
                                target->add_zip(z);
                                city_zips[matched_city].insert(z);
                            }
                            p = q + 1;
                        }
                    }
                }
            }
        }

        std::sort(lex_cities.begin(), lex_cities.end(),
                  [](const auto& a, const auto& b) {
                      std::string ua = to_upper_ascii(*a.first);
                      std::string ub = to_upper_ascii(*b.first);
                      if (ua != ub) return ua < ub;
                      return *a.first < *b.first;
                  });

        std::unordered_map<std::int64_t, std::vector<std::uint32_t>> node_to_streets;
        std::uint32_t street_ordinal = 0;
        std::uint32_t cluster_key = 0;

        out_cities.reserve(lex_cities.size());
        for (std::size_t ci = 0; ci < lex_cities.size(); ++ci) {
            const std::string& cname = *lex_cities[ci].first;
            auto& st_map = *lex_cities[ci].second;
            CitySpec cs;
            cs.display_name = cname;
            cs.lat_e5 = (ci < expected_cities.size()) ? expected_cities[ci].lat_e5 : center_lat_e5;
            cs.lon_e5 = (ci < expected_cities.size()) ? expected_cities[ci].lon_e5 : center_lon_e5;
            cs.cluster_key = cluster_key++;
            auto cz_it = city_zips.find(cname);
            if (cz_it != city_zips.end()) {
                cs.postal_codes.assign(cz_it->second.begin(), cz_it->second.end());
            }
            cs.streets.reserve(st_map.size());
            for (const auto& s_entry : sorted_streets_of(st_map)) {
                std::uint32_t sid = street_ordinal++;
                auto& accum = *s_entry.second;
                for (std::int64_t nid : accum.endpoint_nodes) {
                    auto& vec = node_to_streets[nid];
                    if (vec.empty() || vec.back() != sid) {
                        vec.push_back(sid);
                    }
                }
                StreetSpec ss;
                ss.primary_name = *s_entry.first;
                std::sort(accum.zips.begin(), accum.zips.end());
                ss.postal_codes = std::move(accum.zips);
                ss.map_refs = std::move(accum.map_refs);
                ss.house_points = std::move(accum.houses);
                cs.streets.push_back(std::move(ss));
            }
            out_cities.push_back(std::move(cs));
        }

        for (auto& nkv : node_to_streets) {
            if (nkv.second.size() >= 2) {
                const auto* cit = node_coords.find(nkv.first);
                if (cit != nullptr) {
                    out_intersections.push_back({cit->lat_e5, cit->lon_e5, std::move(nkv.second)});
                }
            }
        }
        total_intersections += static_cast<std::uint32_t>(out_intersections.size());
    };

    for (std::size_t si = 0; si < flat_states.size(); ++si) {
        const auto& st = flat_states[si];
        const auto& plan = state_plans[si];
        const auto& metas = city_metas_by_state[si];

        std::vector<CitySpec> loaded_cities;
        std::vector<IntersectionPoint> loaded_intersections;

        if (plan.slices.size() == 1) {
            load_source_state(plan.slices[0].source_state_idx, plan.sorted_cities,
                              loaded_cities, loaded_intersections);
        } else {
            loaded_cities.resize(plan.sorted_cities.size());
            std::vector<std::uint32_t> new_city_street_base(plan.sorted_cities.size(), 0);
            std::uint32_t st_cursor = 0;
            for (std::size_t i = 0; i < plan.sorted_cities.size(); ++i) {
                new_city_street_base[i] = st_cursor;
                st_cursor += plan.sorted_cities[i].street_count;
            }
            for (const auto& sl : plan.slices) {
                std::vector<CitySpec> sl_cities;
                std::vector<IntersectionPoint> sl_pts;
                load_source_state(sl.source_state_idx, {}, sl_cities, sl_pts);

                std::uint32_t orig_total_streets = 0;
                for (const auto& cs : sl_cities) orig_total_streets += static_cast<std::uint32_t>(cs.streets.size());
                std::vector<std::uint32_t> street_map(orig_total_streets, 0);
                std::uint32_t orig_off = 0;
                for (std::size_t i = 0; i < sl_cities.size() && i < sl.orig_sorted_city_indices.size(); ++i) {
                    std::size_t merged_slot = sl.orig_sorted_city_indices[i];
                    std::uint32_t new_base = new_city_street_base[merged_slot];
                    std::uint32_t cnt = static_cast<std::uint32_t>(sl_cities[i].streets.size());
                    for (std::uint32_t k = 0; k < cnt; ++k) {
                        street_map[orig_off + k] = new_base + k;
                    }
                    orig_off += cnt;
                    loaded_cities[merged_slot] = std::move(sl_cities[i]);
                }
                for (auto& pt : sl_pts) {
                    std::vector<std::uint32_t> mapped;
                    mapped.reserve(pt.local_street_indices.size());
                    for (std::uint32_t sid : pt.local_street_indices) {
                        if (sid < street_map.size()) mapped.push_back(street_map[sid]);
                    }
                    loaded_intersections.push_back({pt.lat_e5, pt.lon_e5, std::move(mapped)});
                }
            }
        }

        std::vector<FlatCity> state_flat_cities;
        state_flat_cities.reserve(metas.size());
        for (std::size_t i = 0; i < metas.size(); ++i) {
            const auto& m = metas[i];
            bool has_st = !loaded_cities[i].streets.empty();
            state_flat_cities.push_back({m.global_id, m.state_idx, m.cluster_id, m.name_list_id,
                                         std::move(loaded_cities[i]), has_st});
        }
        loaded_cities.clear();

        auto r_groups = build_regional_section_groups(
            st.first_city, st.language_id, state_flat_cities, loaded_intersections, dict);
        sec_offsets[si + 1] = cursor;
        cursor = pack_section_to_stream(out_stream, cursor, static_cast<std::uint8_t>(si + 1),
                                        st.first_city, r_groups, sec_page_counts[si + 1]);
        city_metas_by_state[si].clear();
        city_metas_by_state[si].shrink_to_fit();
    }

    std::uint64_t total_file_size = cursor;
    if (total_file_size > 0xFFFFFFFFULL) {
        throw std::runtime_error("ac.bin exceeds 4 GiB unsigned 32-bit limit");
    }
    std::uint32_t total_pages = 0;
    for (std::uint32_t pc : sec_page_counts) {
        total_pages += pc;
    }
    std::uint16_t header_flags = (total_file_size >= (1ULL << 31)) ? kFlagsLargeOffset : kFlagsDefault;
    std::uint16_t names_per_rec = (total_house_points > 0) ? 4 : kNamesPerRecord;

    std::vector<std::uint8_t> file_hdr;
    file_hdr.reserve(28 + section_count * 8);
    append_u32_le(file_hdr, kAcMagic);
    append_u16_le(file_hdr, header_flags);
    append_u16_le(file_hdr, names_per_rec);
    append_u32_le(file_hdr, ((total_pages & 0xFFFFFFu) << 8) | static_cast<std::uint32_t>(section_count & 0xFFu));
    append_u16_le(file_hdr, kVersionMajor);
    append_u16_le(file_hdr, kVersionMinor);
    append_u32_le(file_hdr, static_cast<std::uint32_t>(std::time(nullptr)));
    append_u32_le(file_hdr, static_cast<std::uint32_t>(total_file_size));
    append_u32_le(file_hdr, 0);

    for (std::size_t i = 0; i < section_count; ++i) {
        append_u32_le(file_hdr, static_cast<std::uint32_t>(sec_offsets[i]));
        append_u32_le(file_hdr, sec_page_counts[i]);
    }

    out_stream.seekp(0);
    out_stream.write(reinterpret_cast<const char*>(file_hdr.data()),
                     static_cast<std::streamsize>(file_hdr.size()));
    out_stream.close();

    fs::remove_all(spill_dir, ec);

    return Result{
        total_file_size,
        total_streets,
        total_house_points,
        total_intersections
    };
}

} // namespace osm2sync
