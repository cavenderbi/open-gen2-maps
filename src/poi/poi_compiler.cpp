#include "osm2sync/poi_compiler.hpp"
#include "osm2sync/codec.hpp"
#include "osm2sync/routing_semantics.hpp"
#include "osm2sync/tile_spiller.hpp"

#include <algorithm>
#include <array>
#include <bit>
#include <cctype>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <limits>
#include <map>
#include <queue>
#include <set>
#include <stdexcept>
#include <string>
#include <string_view>
#include <unordered_map>
#include <unordered_set>
#include <utility>
#include <vector>
#if defined(__GLIBC__)
#include <malloc.h>
#endif

namespace osm2sync {

namespace fs = std::filesystem;

namespace {

constexpr std::uint32_t kSpellerMagic = 0xFE46B546u;
constexpr std::uint32_t kSpellerPageSize = 8192u;
constexpr std::size_t kPrefixTrieThreshold = 64;
constexpr std::size_t kMaxPoisPerCell = 256;
constexpr std::size_t kMaxPhraseDictTokens = 65000;
constexpr std::size_t kMaxInvertedBatchKeys = 512;
constexpr std::size_t kIoChunkBytes = 64 * 1024;
constexpr std::uint32_t kRootCategoryId = 65535u;
constexpr int kFallbackCategoryId = 142;
constexpr double kAngleScale = 0x1.2bd8646c1beeep-27;
constexpr std::int64_t kRevolution = 360000000LL;
constexpr const char* kEmptyMd5 = "d41d8cd98f00b204e9800998ecf8427e";

// ============================================================================
// Primitive binary / string / UTF-8 / MD5 helpers
// ============================================================================

inline void put_u16_le(std::uint8_t* dst, std::uint16_t v) {
    dst[0] = static_cast<std::uint8_t>(v & 0xFFu);
    dst[1] = static_cast<std::uint8_t>((v >> 8) & 0xFFu);
}

inline void put_u32_le(std::uint8_t* dst, std::uint32_t v) {
    dst[0] = static_cast<std::uint8_t>(v & 0xFFu);
    dst[1] = static_cast<std::uint8_t>((v >> 8) & 0xFFu);
    dst[2] = static_cast<std::uint8_t>((v >> 16) & 0xFFu);
    dst[3] = static_cast<std::uint8_t>((v >> 24) & 0xFFu);
}

inline void write_strz(std::vector<std::uint8_t>& out, std::string_view s) {
    out.insert(out.end(), s.begin(), s.end());
    out.push_back(0);
}

inline void write_fixed_str(std::vector<std::uint8_t>& out, std::string_view s, std::size_t width) {
    for (std::size_t i = 0; i < width; ++i) {
        out.push_back(i < s.size() ? static_cast<std::uint8_t>(s[i]) : 0u);
    }
}

inline void write_speller_vlq_u4(std::vector<std::uint8_t>& out, std::uint32_t value) {
    std::uint8_t tmp[5];
    int pos = 4;
    tmp[pos] = static_cast<std::uint8_t>(value & 0x7Fu);
    value >>= 7;
    while (value != 0u) {
        --pos;
        tmp[pos] = static_cast<std::uint8_t>((value & 0x7Fu) | 0x80u);
        value >>= 7;
    }
    out.insert(out.end(), tmp + pos, tmp + 5);
}

inline int speller_vlq_len(std::uint32_t value) {
    int len = 1;
    value >>= 7;
    while (value != 0u) {
        ++len;
        value >>= 7;
    }
    return len;
}

inline void write_vlq_zigzag(std::vector<std::uint8_t>& out, std::int32_t signed_val) {
    const std::uint32_t uv = static_cast<std::uint32_t>(signed_val);
    const std::uint32_t zz = (uv << 1) ^ static_cast<std::uint32_t>(signed_val >> 31);
    write_speller_vlq_u4(out, zz);
}

std::array<std::uint8_t, 16> hex_to_md5_bytes(const std::string& hex) {
    std::array<std::uint8_t, 16> out{};
    auto nibble = [](char c) -> std::uint8_t {
        if (c >= '0' && c <= '9') return static_cast<std::uint8_t>(c - '0');
        if (c >= 'a' && c <= 'f') return static_cast<std::uint8_t>(10 + (c - 'a'));
        if (c >= 'A' && c <= 'F') return static_cast<std::uint8_t>(10 + (c - 'A'));
        return 0;
    };
    for (std::size_t i = 0; i < 16 && (i * 2 + 1) < hex.size(); ++i) {
        out[i] = static_cast<std::uint8_t>((nibble(hex[i * 2]) << 4) | nibble(hex[i * 2 + 1]));
    }
    return out;
}

std::string md5_file_prefix_hex(const fs::path& path, std::uint64_t prefix_len) {
    // Compute MD5 over [0, prefix_len) of file using a 64 KB streaming chunk loop.
    if (fs::file_size(path) == prefix_len) {
        return md5_file_hex(path.string());
    }
    std::ifstream in(path, std::ios::binary);
    if (!in) {
        throw std::runtime_error("Cannot open file for md5_file_prefix_hex: " + path.string());
    }
    Md5Hasher h;
    std::array<std::uint8_t, kIoChunkBytes> buf{};
    std::uint64_t remaining = prefix_len;
    while (remaining > 0) {
        const std::size_t to_read = static_cast<std::size_t>(
            std::min<std::uint64_t>(remaining, buf.size()));
        in.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(to_read));
        const std::streamsize got = in.gcount();
        if (got <= 0) {
            break;
        }
        h.update(buf.data(), static_cast<std::size_t>(got));
        remaining -= static_cast<std::uint64_t>(got);
    }
    return h.final_hex();
}

void write_bytes_to_file(const fs::path& p, const std::uint8_t* data, std::size_t len) {
    if (p.has_parent_path()) {
        fs::create_directories(p.parent_path());
    }
    std::ofstream out(p, std::ios::binary | std::ios::trunc);
    if (!out.is_open()) {
        throw std::runtime_error("Failed to open output file: " + p.string());
    }
    if (len > 0) {
        out.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(len));
    }
    if (!out) {
        throw std::runtime_error("Failed to write output file: " + p.string());
    }
}

void write_bytes_to_file(const fs::path& p, const std::vector<std::uint8_t>& buf) {
    write_bytes_to_file(p, buf.data(), buf.size());
}

void write_text_to_file(const fs::path& p, std::string_view text) {
    write_bytes_to_file(p, reinterpret_cast<const std::uint8_t*>(text.data()), text.size());
}

std::string trim_ascii(std::string_view s) {
    std::size_t b = 0;
    while (b < s.size() && static_cast<unsigned char>(s[b]) <= ' ') ++b;
    std::size_t e = s.size();
    while (e > b && static_cast<unsigned char>(s[e - 1]) <= ' ') --e;
    return std::string(s.substr(b, e - b));
}

std::string normalize_optional(std::string_view s) {
    std::string out;
    out.reserve(s.size());
    bool in_ws = true;
    for (unsigned char c : s) {
        if (c <= ' ') {
            if (!in_ws) {
                out.push_back(' ');
                in_ws = true;
            }
        } else {
            out.push_back(static_cast<char>(c));
            in_ws = false;
        }
    }
    if (!out.empty() && out.back() == ' ') {
        out.pop_back();
    }
    return out;
}

std::uint32_t utf8_next_cp(std::string_view s, std::size_t& pos) {
    const std::uint8_t b0 = static_cast<std::uint8_t>(s[pos]);
    if (b0 < 0x80u) {
        ++pos;
        return b0;
    }
    if ((b0 & 0xE0u) == 0xC0u && pos + 1 < s.size()) {
        const std::uint8_t b1 = static_cast<std::uint8_t>(s[pos + 1]);
        if ((b1 & 0xC0u) == 0x80u) {
            pos += 2;
            return ((b0 & 0x1Fu) << 6) | (b1 & 0x3Fu);
        }
    }
    if ((b0 & 0xF0u) == 0xE0u && pos + 2 < s.size()) {
        const std::uint8_t b1 = static_cast<std::uint8_t>(s[pos + 1]);
        const std::uint8_t b2 = static_cast<std::uint8_t>(s[pos + 2]);
        if ((b1 & 0xC0u) == 0x80u && (b2 & 0xC0u) == 0x80u) {
            pos += 3;
            return ((b0 & 0x0Fu) << 12) | ((b1 & 0x3Fu) << 6) | (b2 & 0x3Fu);
        }
    }
    if ((b0 & 0xF8u) == 0xF0u && pos + 3 < s.size()) {
        const std::uint8_t b1 = static_cast<std::uint8_t>(s[pos + 1]);
        const std::uint8_t b2 = static_cast<std::uint8_t>(s[pos + 2]);
        const std::uint8_t b3 = static_cast<std::uint8_t>(s[pos + 3]);
        if ((b1 & 0xC0u) == 0x80u && (b2 & 0xC0u) == 0x80u && (b3 & 0xC0u) == 0x80u) {
            pos += 4;
            return ((b0 & 0x07u) << 18) | ((b1 & 0x3Fu) << 12) | ((b2 & 0x3Fu) << 6) | (b3 & 0x3Fu);
        }
    }
    ++pos;
    return 0xFFFDu;
}

void utf8_append_cp(std::vector<std::uint8_t>& out, std::uint32_t cp) {
    if (cp < 0x80u) {
        out.push_back(static_cast<std::uint8_t>(cp));
    } else if (cp < 0x800u) {
        out.push_back(static_cast<std::uint8_t>(0xC0u | (cp >> 6)));
        out.push_back(static_cast<std::uint8_t>(0x80u | (cp & 0x3Fu)));
    } else if (cp < 0x10000u) {
        out.push_back(static_cast<std::uint8_t>(0xE0u | (cp >> 12)));
        out.push_back(static_cast<std::uint8_t>(0x80u | ((cp >> 6) & 0x3Fu)));
        out.push_back(static_cast<std::uint8_t>(0x80u | (cp & 0x3Fu)));
    } else {
        out.push_back(static_cast<std::uint8_t>(0xF0u | (cp >> 18)));
        out.push_back(static_cast<std::uint8_t>(0x80u | ((cp >> 12) & 0x3Fu)));
        out.push_back(static_cast<std::uint8_t>(0x80u | ((cp >> 6) & 0x3Fu)));
        out.push_back(static_cast<std::uint8_t>(0x80u | (cp & 0x3Fu)));
    }
}

std::uint32_t to_upper_cp(std::uint32_t cp) {
    if (cp >= 'a' && cp <= 'z') return cp - 32u;
    if ((cp >= 0xE0u && cp <= 0xF6u) || (cp >= 0xF8u && cp <= 0xFEu)) return cp - 32u;
    return cp;
}

bool is_valid_subdiv_abbrev(std::string_view s) {
    if (s.size() < 2 || s.size() > 3) return false;
    for (unsigned char c : s) {
        if (!std::isalpha(c)) return false;
    }
    return true;
}

std::string normalize_country_part(std::string_view raw, std::string_view fallback) {
    const std::string norm = RoutingSemantics::normalize_country_code(std::string(raw));
    return norm.empty() ? std::string(fallback) : norm;
}

std::string normalize_state_part(std::string_view raw, std::string_view country, std::string_view fallback) {
    const std::string trimmed = trim_ascii(raw);
    if (trimmed.empty()) return std::string(fallback);
    const std::string norm = RoutingSemantics::normalize_state_code(trimmed, std::string(country));
    if (norm.empty()) return std::string(fallback);
    if ((country == "USA" || country == "CAN" || country == "AUS") && !is_valid_subdiv_abbrev(norm)) {
        return std::string(fallback);
    }
    return norm;
}

std::string normalize_scope(
    std::string_view fallback_country,
    std::string_view fallback_state,
    std::string_view raw_country,
    std::string_view raw_state) {
    const std::string base_country = normalize_country_part(fallback_country, "USA");
    const std::string base_state = normalize_state_part(fallback_state, base_country, "NA");

    std::string out_country = base_country;
    std::string out_state = base_state;

    if (!trim_ascii(raw_country).empty()) {
        out_country = normalize_country_part(raw_country, base_country);
        out_state = normalize_state_part(fallback_state, out_country, "NA");
    }
    const std::string trimmed_state = trim_ascii(raw_state);
    if (!trimmed_state.empty()) {
        const std::size_t colon = trimmed_state.find(':');
        if (colon != std::string::npos) {
            out_country = normalize_country_part(trimmed_state.substr(0, colon), out_country);
            const std::string fb_part = normalize_state_part(fallback_state, out_country, "NA");
            out_state = normalize_state_part(trimmed_state.substr(colon + 1), out_country, fb_part);
        } else {
            out_state = normalize_state_part(trimmed_state, out_country, out_state);
        }
    }

    // Disambiguate ISO-2 "NC" (New Caledonia -> NCL) when compiling a USA/NC region
    // where mappers mistagged addr:country=NC.
    if (base_country == "USA" && out_country == "NCL" && (out_state == "NC" || base_state == "NC")) {
        out_country = base_country;
        out_state = normalize_state_part(
            trimmed_state.empty() ? std::string_view(base_state) : std::string_view(out_state),
            out_country, base_state);
    }

    return out_country + ":" + out_state;
}

void require_u32(std::uint64_t val, const char* label) {
    if (val > 0xFFFFFFFFULL) {
        throw std::runtime_error(std::string("Offset exceeds 32-bit unsigned range: ") + label);
    }
}

// ============================================================================
// PoiCategoryCatalog
// ============================================================================

struct CategoryDef {
    int id;
    int radius_miles;
    const char* label;
};

const std::vector<CategoryDef>& standard_categories() {
    static const std::vector<CategoryDef> cats = {
        {1, 60, "All restaurants"},
        {2, 60, "American"},
        {3, 60, "Bakery"},
        {4, 60, "Health / diet food"},
        {5, 60, "Barbeque"},
        {6, 60, "Bistro"},
        {7, 60, "Brazilian"},
        {8, 60, "Brew pub"},
        {9, 60, "Burgers"},
        {10, 60, "Caribbean"},
        {11, 60, "Jamaican"},
        {12, 60, "Chinese"},
        {13, 60, "Cajun"},
        {14, 60, "Deli"},
        {16, 60, "Cafeteria"},
        {18, 60, "French"},
        {19, 60, "Fast food"},
        {20, 60, "German"},
        {21, 60, "Greek"},
        {22, 60, "Irish"},
        {23, 60, "Hawaiian"},
        {24, 60, "Mediterranean"},
        {25, 60, "Kosher"},
        {26, 60, "Korean"},
        {27, 60, "Indian"},
        {28, 60, "Italian"},
        {29, 60, "Japanese"},
        {30, 60, "Mexican"},
        {31, 60, "Middle Eastern"},
        {32, 60, "Moroccan"},
        {33, 60, "Pizza"},
        {34, 60, "Polish"},
        {35, 60, "Other"},
        {36, 60, "Russian / Ukranian"},
        {37, 60, "Seafood"},
        {38, 60, "Chicken"},
        {40, 60, "Spanish"},
        {41, 60, "Steak house"},
        {42, 60, "Swiss"},
        {43, 60, "Thai"},
        {45, 60, "Vegetarian"},
        {46, 60, "Vietnamese"},
        {47, 60, "Banquet / catering"},
        {48, 60, "Coffee house & café"},
        {49, 60, "Convenience store"},
        {50, 60, "Grocery"},
        {51, 60, "Ice cream parlor"},
        {52, 60, "Specialty food"},
        {53, 60, "Wine & liquor"},
        {54, 300, "Winery"},
        {55, 100, "Auto parts"},
        {56, 60, "All dealerships"},
        {57, 300, "Ford"},
        {58, 300, "Lincoln"},
        {59, 60, "Car wash"},
        {60, 100, "Fuel station"},
        {62, 100, "E85 fuel station"},
        {64, 60, "Electric charge station"},
        {65, 100, "Metro rail station"},
        {67, 100, "Diesel"},
        {69, 60, "Oil change"},
        {71, 60, "Parking garage"},
        {72, 60, "Parking lot"},
        {73, 100, "Rental car"},
        {74, 60, "Towing"},
        {75, 100, "Vehicle maintenance & repair"},
        {76, 100, "Tire dealer"},
        {77, 100, "Accommodations"},
        {78, 300, "Historical site"},
        {79, 300, "International border crossing"},
        {80, 300, "Marina"},
        {81, 200, "Airport"},
        {82, 100, "Bus station"},
        {84, 600, "Ferry terminal"},
        {85, 300, "Railway station"},
        {87, 200, "Rest area"},
        {88, 100, "RV park / campground"},
        {89, 300, "Tourist attraction"},
        {90, 200, "Tourist info"},
        {91, 100, "Zoo & botanical gardens"},
        {94, 60, "Book store"},
        {95, 60, "Clothing store"},
        {96, 60, "Computer & software"},
        {97, 60, "Cosmetics / beauty"},
        {98, 60, "Department store"},
        {99, 60, "Discount store"},
        {100, 60, "Electronics"},
        {101, 60, "Floor covering"},
        {102, 60, "Furniture store"},
        {103, 60, "Florist"},
        {104, 60, "Garden center"},
        {105, 60, "Jewelry"},
        {106, 60, "Hardware / home store"},
        {107, 60, "Gift shop / souvenir"},
        {108, 60, "Paint"},
        {109, 60, "Major appliances"},
        {110, 60, "Office supply"},
        {111, 60, "Shoe store"},
        {112, 200, "Shopping center / mall"},
        {113, 60, "Sporting goods"},
        {114, 60, "Used merchandise"},
        {115, 100, "Wholesale clubs"},
        {116, 60, "ATM"},
        {117, 60, "Banking"},
        {118, 300, "Amusement / theme park"},
        {119, 300, "Casino"},
        {120, 100, "Exhibition / conference center"},
        {121, 100, "Movie theater"},
        {122, 100, "Museum"},
        {123, 100, "Night life"},
        {124, 100, "Performing arts"},
        {125, 60, "Video & gaming"},
        {126, 300, "Beach"},
        {127, 100, "Hospital"},
        {128, 100, "Police"},
        {129, 60, "Bowling"},
        {130, 60, "Fitness center"},
        {131, 60, "Golf course"},
        {132, 60, "Golf practice range"},
        {133, 100, "Ice arena"},
        {134, 200, "Parks"},
        {135, 100, "Race track"},
        {136, 60, "Recreation facility"},
        {137, 100, "City center"},
        {138, 200, "Spectator sports complex"},
        {139, 100, "Tennis court"},
        {140, 300, "Ski resort"},
        {142, 60, "Business facility"},
        {143, 100, "Community center"},
        {144, 60, "Higher education"},
        {145, 60, "K-12 schools"},
        {146, 60, "Fire department"},
        {147, 60, "Library"},
        {148, 100, "Worship"},
        {152, 60, "Court house"},
        {153, 200, "Embassy"},
        {155, 60, "Post office"},
        {156, 60, "Pharmacy"},
        {157, 60, "Retirement / nursing homes"},
        {158, 200, "Urgent care center"},
        {161, 60, "Barber shop"},
        {162, 60, "Beauty salon"},
        {163, 60, "Nail salon"},
        {165, 60, "Cleaners / laundry"},
        {166, 100, "Funeral home"},
        {167, 100, "Storage"},
        {168, 60, "Tailor & alteration"},
        {169, 100, "Vet service"},
        {173, 100, "City"},
        {175, 100, "Other government office"},
        {302, 60, "Park & ride"},
        {303, 60, "Specialty clothing store"},
        {304, 60, "Other shopping"},
        {305, 200, "Military base"},
    };
    return cats;
}

int classify_osm_poi(const std::string& key, const std::string& val) {
    static const std::unordered_map<std::string, std::unordered_map<std::string, int>> kKeyMaps = {
        {"amenity", {
            {"arts_centre", 124}, {"atm", 116}, {"bank", 117}, {"bar", 123},
            {"biergarten", 123}, {"boat_rental", 80}, {"bureau_de_change", 117},
            {"bus_station", 82}, {"cafe", 48}, {"car_rental", 73}, {"car_wash", 59},
            {"casino", 119}, {"charging_station", 64}, {"cinema", 121},
            {"clinic", 158}, {"college", 144}, {"community_centre", 143},
            {"conference_centre", 120}, {"courthouse", 152}, {"dentist", 158},
            {"doctors", 158}, {"events_venue", 47}, {"exhibition_centre", 120},
            {"fast_food", 19}, {"ferry_terminal", 84}, {"fire_station", 146},
            {"food_court", 19}, {"fuel", 60}, {"funeral_hall", 166},
            {"hospital", 127}, {"ice_cream", 51}, {"internet_cafe", 48},
            {"kindergarten", 145}, {"library", 147}, {"nightclub", 123},
            {"nursing_home", 157}, {"parking", 72}, {"parking_entrance", 71},
            {"parking_entrance_multistorey", 71}, {"parking_entrance_underground", 71},
            {"pharmacy", 156}, {"place_of_worship", 148}, {"police", 128},
            {"post_office", 155}, {"prison", 175}, {"pub", 123},
            {"restaurant", 1}, {"school", 145}, {"social_facility", 157},
            {"taxi", 82}, {"theatre", 124}, {"townhall", 173}, {"town_hall", 173},
            {"university", 144}, {"vehicle_inspection", 75}, {"veterinary", 169},
        }},
        {"shop", {
            {"alcohol", 53}, {"antiques", 114}, {"appliance", 109}, {"art", 107},
            {"bag", 303}, {"bakery", 3}, {"beauty", 162}, {"bed", 102},
            {"beverages", 52}, {"bicycle", 113}, {"books", 94}, {"boutique", 303},
            {"butcher", 52}, {"car", 56}, {"car_parts", 55}, {"car_repair", 75},
            {"carpet", 101}, {"charity", 114}, {"chemist", 156}, {"clothes", 95},
            {"coffee", 48}, {"computer", 96}, {"confectionery", 52},
            {"convenience", 49}, {"copyshop", 110}, {"cosmetics", 97},
            {"dairy", 52}, {"deli", 14}, {"department_store", 98},
            {"doityourself", 106}, {"dry_cleaning", 165}, {"electronics", 100},
            {"fabric", 304}, {"florist", 103}, {"furniture", 102},
            {"garden_centre", 104}, {"gift", 107}, {"greengrocer", 52},
            {"hairdresser", 161}, {"hardware", 106}, {"health_food", 4},
            {"hearing_aids", 158}, {"hifi", 100}, {"houseware", 109},
            {"interior_decoration", 102}, {"jewelry", 105}, {"laundry", 165},
            {"mall", 112}, {"massage", 162}, {"medical_supply", 156},
            {"mobile_phone", 100}, {"motorcycle", 56}, {"motorcycle_repair", 75},
            {"music", 100}, {"musical_instrument", 304}, {"newsagent", 94},
            {"optician", 158}, {"outdoor", 113}, {"paint", 108}, {"pawnbroker", 114},
            {"perfumery", 97}, {"pet", 304}, {"photo", 100}, {"seafood", 52},
            {"second_hand", 114}, {"shoes", 111}, {"sports", 113},
            {"stationery", 110}, {"storage_rental", 167}, {"supermarket", 50},
            {"tailor", 168}, {"tea", 48}, {"ticket", 124}, {"tobacco", 304},
            {"toys", 125}, {"trade", 106}, {"travel_agency", 142},
            {"tyres", 76}, {"variety_store", 99}, {"video", 125},
            {"video_games", 125}, {"wholesale", 115}, {"wine", 53},
        }},
        {"tourism", {
            {"alpine_hut", 77}, {"alpinehut", 77}, {"apartment", 77},
            {"attraction", 89}, {"camp_site", 88}, {"caravan_site", 88},
            {"chalet", 77}, {"guest_house", 77}, {"hostel", 77}, {"hotel", 77},
            {"information", 90}, {"motel", 77}, {"museum", 122},
            {"picnic_site", 134}, {"resort", 77}, {"theme_park", 118},
            {"viewpoint", 89}, {"zoo", 91},
        }},
        {"leisure", {
            {"amusement_arcade", 118}, {"beach_resort", 126}, {"bowling_alley", 129},
            {"dance", 123}, {"fitness_centre", 130}, {"garden", 91},
            {"golf_course", 131}, {"ice_rink", 133}, {"marina", 80},
            {"miniature_golf", 132}, {"park", 134}, {"pitch", 136},
            {"playground", 134}, {"resort", 140}, {"sports_centre", 130},
            {"stadium", 138}, {"swimming_pool", 136}, {"tennis_court", 139},
            {"track", 135}, {"water_park", 118},
        }},
        {"historic", {
            {"archaeological_site", 78}, {"battlefield", 78}, {"castle", 78},
            {"city_gate", 78}, {"fort", 78}, {"fortress", 78}, {"manor", 78},
            {"memorial", 78}, {"monument", 78}, {"ruins", 78},
        }},
        {"healthcare", {
            {"hospital", 127}, {"clinic", 158}, {"doctor", 158}, {"dentist", 158},
            {"pharmacy", 156}, {"rehabilitation", 157}, {"urgent_care", 158},
        }},
        {"office", {
            {"government", 175}, {"embassy", 153}, {"consulate", 153},
            {"lawyer", 142}, {"insurance", 142}, {"estate_agent", 142},
        }},
        {"craft", {
            {"winery", 54}, {"brewery", 8}, {"caterer", 47}, {"bakery", 3},
            {"tailor", 168},
        }},
        {"aeroway", {
            {"aerodrome", 81},
        }},
        {"railway", {
            {"station", 85}, {"halt", 85}, {"subway_entrance", 65},
        }},
        {"highway", {
            {"rest_area", 87}, {"services", 87},
        }},
        {"natural", {
            {"beach", 126},
        }},
        {"barrier", {
            {"border_control", 79},
        }},
        {"landuse", {
            {"military", 305},
        }},
    };

    auto kit = kKeyMaps.find(key);
    if (kit != kKeyMaps.end()) {
        auto vit = kit->second.find(val);
        if (vit != kit->second.end()) {
            return vit->second;
        }
    }
    if (key == "historic") return 78;
    if (key == "office") return 142;
    if (key == "shop") return 304;
    return kFallbackCategoryId;
}

struct WolverineGroupDef {
    int id;
    int radius_miles;
    const char* label;
    std::vector<int> child_ids;
};

const std::vector<WolverineGroupDef>& wolverine_groups() {
    static const std::vector<WolverineGroupDef> groups = {
        {1000, 60, "Food / drink & dining", {1001, 3, 47, 48, 49, 50, 4, 51, 52, 53, 54}},
        {1001, 60, "Restaurant", {1, 2, 5, 6, 7, 8, 9, 16, 13, 10, 38, 12, 14, 19, 18, 20, 21, 23, 27, 22, 28, 11, 29, 26, 25, 24, 30, 31, 32, 33, 34, 36, 37, 40, 41, 42, 43, 45, 46, 35}},
        {1002, 60, "Automotive", {55, 1003, 59, 67, 62, 64, 60, 69, 1005, 73, 76, 74, 75}},
        {1003, 200, "Automobile dealership", {56, 57, 58}},
        {1005, 60, "Parking", {302, 71, 72}},
        {1006, 60, "Travel & transportation", {77, 81, 67, 62, 64, 60, 78, 79, 80, 1005, 1007, 73, 87, 88, 89, 90, 91}},
        {1007, 60, "Public transit", {82, 84, 85, 65}},
        {1008, 60, "Shopping", {94, 95, 96, 49, 97, 98, 99, 100, 107, 50, 1009, 105, 110, 304, 156, 111, 112, 303, 52, 113, 114, 115, 53}},
        {1009, 60, "Home & garden", {101, 103, 102, 104, 106, 109, 108}},
        {1010, 60, "Financial", {116, 117}},
        {1011, 60, "Entertainment & arts", {118, 119, 120, 121, 122, 123, 124, 125, 91}},
        {1012, 60, "Emergency", {127, 128}},
        {1013, 60, "Recreation & sports", {126, 129, 130, 1014, 133, 80, 134, 135, 136, 88, 140, 138, 139}},
        {1014, 100, "Golf", {131, 132}},
        {1015, 60, "Community", {142, 137, 143, 1016, 146, 147, 134, 128, 148}},
        {1016, 60, "Education", {144, 145}},
        {1017, 60, "Government", {152, 153, 1022, 79, 305, 155}},
        {1018, 60, "Health & medicine", {127, 156, 157, 158}},
        {1019, 60, "Domestic services", {165, 103, 166, 1020, 167, 168, 169}},
        {1020, 60, "Personal care services", {161, 162, 97, 163}},
        {1022, 100, "Government offices", {173, 175}},
    };
    return groups;
}

const std::vector<int>& ancestor_groups_for_category_id(int id) {
    static const std::unordered_map<int, std::vector<int>> kAncestors = []() {
        std::unordered_map<int, std::vector<int>> direct_parents;
        for (const auto& g : wolverine_groups()) {
            for (int cid : g.child_ids) {
                direct_parents[cid].push_back(g.id);
            }
        }
        std::unordered_map<int, std::vector<int>> closure;
        for (const auto& leaf : standard_categories()) {
            std::vector<int> ancs;
            std::unordered_set<int> seen;
            std::vector<int> q = direct_parents[leaf.id];
            for (std::size_t qi = 0; qi < q.size(); ++qi) {
                int p = q[qi];
                if (seen.insert(p).second) {
                    ancs.push_back(p);
                    auto pit = direct_parents.find(p);
                    if (pit != direct_parents.end()) {
                        for (int gp : pit->second) {
                            q.push_back(gp);
                        }
                    }
                }
            }
            closure.emplace(leaf.id, std::move(ancs));
        }
        return closure;
    }();
    static const std::vector<int> kEmpty;
    auto it = kAncestors.find(id);
    return (it != kAncestors.end()) ? it->second : kEmpty;
}

// ============================================================================
// PoiDictAndTreeBuilder + Config XMLs
// ============================================================================

struct BuiltDict {
    std::vector<std::uint8_t> bytes;
    std::unordered_map<std::uint32_t, std::uint32_t> sym_by_cp;
};

template <typename NameVec>
BuiltDict build_poi_dict_from(const NameVec& items) {
    std::set<std::uint32_t> codepoints;
    for (std::uint32_t c = 0x20u; c <= 0x5Fu; ++c) {
        codepoints.insert(c);
    }
    for (const auto& item : items) {
        const std::string& s = item.name;
        std::size_t pos = 0;
        while (pos < s.size()) {
            const std::uint32_t cp = to_upper_cp(utf8_next_cp(s, pos));
            if (cp >= 0x20u) {
                codepoints.insert(cp);
            }
        }
    }

    std::vector<std::uint8_t> body;
    body.reserve(codepoints.size() * 6);
    std::unordered_map<std::uint32_t, std::uint32_t> sym_by_cp;
    sym_by_cp.reserve(codepoints.size() * 2);

    std::uint32_t sym_id = 1;
    for (std::uint32_t cp : codepoints) {
        sym_by_cp.emplace(cp, sym_id);
        utf8_append_cp(body, cp);
        body.push_back(0);
        write_u32_le(body, sym_id);
        ++sym_id;
    }

    std::vector<std::uint8_t> full;
    full.reserve(4 + body.size());
    write_u32_le(full, static_cast<std::uint32_t>(body.size()));
    full.insert(full.end(), body.begin(), body.end());
    return {std::move(full), std::move(sym_by_cp)};
}

std::vector<std::uint32_t> encode_upper_compact(
    const std::unordered_map<std::uint32_t, std::uint32_t>& sym_map,
    std::string_view text) {
    std::vector<std::uint32_t> out;
    out.reserve(text.size());
    std::size_t pos = 0;
    while (pos < text.size()) {
        const std::uint32_t cp = to_upper_cp(utf8_next_cp(text, pos));
        auto it = sym_map.find(cp);
        if (it != sym_map.end()) {
            out.push_back(it->second);
        }
    }
    return out;
}

std::vector<std::uint32_t> encode_phone_digits_compact(
    const std::unordered_map<std::uint32_t, std::uint32_t>& sym_map,
    std::string_view phone) {
    std::vector<std::uint32_t> out;
    out.reserve(phone.size());
    for (char ch : phone) {
        if (ch >= '0' && ch <= '9') {
            auto it = sym_map.find(static_cast<std::uint32_t>(ch));
            if (it != sym_map.end()) {
                out.push_back(it->second);
            }
        }
    }
    return out;
}

std::vector<std::uint8_t> build_category_tree(const RegionProfile& profile) {
    std::vector<CategoryDef> leaves = standard_categories();
    std::sort(leaves.begin(), leaves.end(), [](const CategoryDef& a, const CategoryDef& b) {
        return a.id < b.id;
    });

    const auto& groups = wolverine_groups();
    std::vector<CategoryDef> all_cats = leaves;
    std::unordered_map<int, std::uint16_t> id_to_row;
    id_to_row.reserve(leaves.size() + groups.size());
    for (std::size_t i = 0; i < leaves.size(); ++i) {
        id_to_row[leaves[i].id] = static_cast<std::uint16_t>(i);
    }
    for (const auto& g : groups) {
        id_to_row[g.id] = static_cast<std::uint16_t>(all_cats.size());
        all_cats.push_back({g.id, g.radius_miles, g.label});
    }

    std::vector<std::vector<std::uint16_t>> group_children(groups.size());
    for (std::size_t g = 0; g < groups.size(); ++g) {
        for (int cid : groups[g].child_ids) {
            auto it = id_to_row.find(cid);
            if (it != id_to_row.end()) {
                group_children[g].push_back(it->second);
            }
        }
    }

    static constexpr int kTopGroupIds[] = {
        1000, 1002, 1006, 1008, 1010, 1011, 1012, 1013, 1015, 1017, 1018, 1019
    };
    std::vector<std::uint16_t> root_children;
    for (int tid : kTopGroupIds) {
        auto it = id_to_row.find(tid);
        if (it != id_to_row.end()) {
            root_children.push_back(it->second);
        }
    }

    const std::uint32_t num_cats = static_cast<std::uint32_t>(all_cats.size() + 1);
    std::vector<std::array<char, 4>> lang_tags;
    if (profile.tmdb_suffix == "anz") {
        lang_tags = {{'A', 'N', 'Z', '-'}, {'U', 'K', '-', 'E'}};
    } else {
        lang_tags = {{'E', 'N', 'G', '\0'}, {'F', 'R', 'E', '\0'}, {'S', 'P', 'A', '\0'}};
    }
    const std::uint32_t num_langs = static_cast<std::uint32_t>(lang_tags.size());
    const std::uint32_t cats_table_off = 16u + num_langs * 12u;
    const std::uint32_t child_pool_abs_off = cats_table_off + num_cats * 12u;

    std::size_t child_shorts = root_children.size();
    for (const auto& ch : group_children) child_shorts += ch.size();
    const std::uint32_t child_bytes = static_cast<std::uint32_t>(child_shorts * 2u);
    const std::uint32_t first_lang_off = ((child_pool_abs_off + child_bytes) + 7u) & ~7u;

    std::vector<std::vector<std::uint8_t>> lang_blocks(num_langs);
    std::uint32_t max_lang_len = 0;
    for (std::uint32_t li = 0; li < num_langs; ++li) {
        std::vector<std::uint8_t> offs;
        offs.reserve(num_cats * 2u);
        std::vector<std::uint8_t> strs;
        const std::size_t str_base = num_cats * 2u;
        for (const auto& cat : all_cats) {
            write_u16_le(offs, static_cast<std::uint16_t>(str_base + strs.size()));
            write_strz(strs, cat.label);
        }
        write_u16_le(offs, static_cast<std::uint16_t>(str_base + strs.size()));
        write_strz(strs, "All");

        lang_blocks[li].reserve(offs.size() + strs.size());
        lang_blocks[li].insert(lang_blocks[li].end(), offs.begin(), offs.end());
        lang_blocks[li].insert(lang_blocks[li].end(), strs.begin(), strs.end());
        max_lang_len = std::max(max_lang_len, static_cast<std::uint32_t>(lang_blocks[li].size()));
    }

    std::size_t total_size = first_lang_off;
    for (const auto& blk : lang_blocks) total_size += blk.size();

    std::vector<std::uint8_t> out(total_size, 0);
    put_u32_le(out.data() + 0, num_cats);
    put_u32_le(out.data() + 4, num_langs);
    put_u32_le(out.data() + 8, first_lang_off);
    put_u32_le(out.data() + 12, max_lang_len);

    std::uint32_t cur_lang_off = first_lang_off;
    for (std::uint32_t li = 0; li < num_langs; ++li) {
        std::size_t d = 16u + li * 12u;
        std::memcpy(out.data() + d, lang_tags[li].data(), 4);
        put_u32_le(out.data() + d + 4, static_cast<std::uint32_t>(lang_blocks[li].size()));
        put_u32_le(out.data() + d + 8, cur_lang_off);
        cur_lang_off += static_cast<std::uint32_t>(lang_blocks[li].size());
    }

    const std::uint16_t leaf_end_rel16 = static_cast<std::uint16_t>(child_pool_abs_off - 16u);
    std::size_t row_pos = cats_table_off;
    for (const auto& cat : leaves) {
        put_u32_le(out.data() + row_pos, static_cast<std::uint32_t>(cat.id));
        put_u32_le(out.data() + row_pos + 4, static_cast<std::uint32_t>(cat.radius_miles));
        put_u16_le(out.data() + row_pos + 8, 0);
        put_u16_le(out.data() + row_pos + 10, leaf_end_rel16);
        row_pos += 12u;
    }

    std::uint16_t cur_child_rel16 = leaf_end_rel16;
    std::size_t pool_pos = child_pool_abs_off;
    for (std::size_t g = 0; g < group_children.size(); ++g) {
        const auto& pg = all_cats[leaves.size() + g];
        const auto& ch = group_children[g];
        put_u32_le(out.data() + row_pos, static_cast<std::uint32_t>(pg.id));
        put_u32_le(out.data() + row_pos + 4, static_cast<std::uint32_t>(pg.radius_miles));
        put_u16_le(out.data() + row_pos + 8, static_cast<std::uint16_t>(ch.size()));
        put_u16_le(out.data() + row_pos + 10, cur_child_rel16);
        row_pos += 12u;
        cur_child_rel16 = static_cast<std::uint16_t>(cur_child_rel16 + ch.size() * 2u);
        for (std::uint16_t idx : ch) {
            put_u16_le(out.data() + pool_pos, idx);
            pool_pos += 2u;
        }
    }
    put_u32_le(out.data() + row_pos, kRootCategoryId);
    put_u32_le(out.data() + row_pos + 4, 0);
    put_u16_le(out.data() + row_pos + 8, static_cast<std::uint16_t>(root_children.size()));
    put_u16_le(out.data() + row_pos + 10, cur_child_rel16);
    for (std::uint16_t idx : root_children) {
        put_u16_le(out.data() + pool_pos, idx);
        pool_pos += 2u;
    }

    std::size_t lang_pos = first_lang_off;
    for (const auto& blk : lang_blocks) {
        std::memcpy(out.data() + lang_pos, blk.data(), blk.size());
        lang_pos += blk.size();
    }
    return out;
}

void write_tmdb_config_stubs(const fs::path& tmdb_dir, const RegionProfile& profile) {
    fs::create_directories(tmdb_dir);

    const std::string data_version =
        "<?xml version=\"1.0\" ?>\r\n<datainfo>\r\n"
        "    <version value=\"1\" />\r\n"
        "\t<time value=\"2025\" />\r\n"
        "</datainfo>";
    write_text_to_file(tmdb_dir / "data_version.xml", data_version);
    write_bytes_to_file(tmdb_dir / "version.txt", nullptr, 0);

    const std::string fuzzy_file = "fuzzyconfig_wolverine_" + profile.tmdb_suffix + ".xml";
    const std::string master_file = profile.master_tmdb_filename();
    const std::string tree_file = profile.category_tree_filename();
    const std::string dict_file = profile.poi_dict_filename();
    const std::string nearby_file = profile.nearby_speller_filename();
    const std::string instate_file = profile.instate_speller_filename();
    const std::string phone_file = profile.phone_speller_filename();

    std::string poi_data_cfg =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?><DataDescription>\n"
        "    <Module value=\"POI\"/>\n"
        "    <Project value=\"wolverine\"/>\n"
        "    <Region value=\"" + profile.tmdb_suffix + "\"/>\n"
        "    <Version value=\"1.0.0\"/>\n"
        "    <CreationTime value=\"2025-01-01\"/>\n"
        "    <DataSet>\n"
        "        <Data description=\"\" name=\"tmdb\"><param name=\"path\" value=\"" + master_file + "\"/></Data>\n"
        "        <Data description=\"\" name=\"category tree\"><param name=\"path\" value=\"" + tree_file + "\"/></Data>\n"
        "        <Data description=\"\" name=\"dictionary\"><param name=\"path\" value=\"" + dict_file + "\"/></Data>\n"
        "        <Data description=\"\" name=\"fuzzy config\"><param name=\"path\" value=\"" + fuzzy_file + "\"/></Data>\n"
        "        <Data description=\"\" name=\"txd data version\"><param name=\"path\" value=\"version.txt\"/></Data>\n"
        "    </DataSet>\n"
        "    <FeatureSet>\n"
        "        <Feature description=\"\" name=\"near by smart speller\"><param name=\"spatial index file\" value=\"./\"/><param name=\"index file\" value=\"" + nearby_file + "\"/></Feature>\n"
        "        <Feature description=\"\" name=\"in state smart speller\"><param name=\"index file\" value=\"" + instate_file + "\"/></Feature>\n"
        "        <Feature description=\"\" name=\"phone number smart speller\"><param name=\"index file\" value=\"" + phone_file + "\"/></Feature>\n"
        "        <Feature description=\"\" name=\"dynamic poi\"><param name=\"fuel station id\" value=\"60\"/><param name=\"ski id\" value=\"140\"/><param name=\"charge station id\" value=\"64\"/><param name=\"movie theater id\" value=\"121\"/></Feature>\n"
        "        <Feature description=\"\" name=\"ford dealership brand id\"><param name=\"id\" value=\"294,282\"/></Feature>\n"
        "        <Feature description=\"\" name=\"packed file\"><param name=\"file list\" value=\"" + nearby_file + "," + instate_file + "," + phone_file + "\"/></Feature>\n"
        "    </FeatureSet>\n"
        "</DataDescription>\n";
    write_text_to_file(tmdb_dir / "poi_data_config.xml", poi_data_cfg);

    std::string region_type = "NA";
    if (profile.tmdb_suffix == "eu") region_type = "EU";
    else if (profile.tmdb_suffix == "anz") region_type = "ANZ";

    std::string fuzzy_xml =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
        "<Delimiters value=\" !&quot;#$%&amp;()*+,-./:;&lt;=&gt;?@[\\]^_{}~\"/>\n"
        "<Region Type=\"" + region_type + "\">\n"
        "    <FuzzyMatches>\n"
        "        <FuzzyMatch value=\"NORTH\" value1=\"N\"/>\n"
        "        <FuzzyMatch value=\"SOUTH\" value1=\"S\"/>\n"
        "        <FuzzyMatch value=\"EAST\" value1=\"E\"/>\n"
        "        <FuzzyMatch value=\"WEST\" value1=\"W\"/>\n"
        "    </FuzzyMatches>\n"
        "    <SpecialFuzzy>\n"
        "        <SpecialFuzzyMatch SpecialMatch=\" - \" value=\"-\" value1=\" \"/>\n"
        "        <SpecialFuzzyMatch SpecialMatch=\" &amp; \" value=\"&amp;\" value1=\" AND \" value2=\" \"/>\n"
        "    </SpecialFuzzy>\n"
        "    <LocaleCharacters>\n"
        "        <LocaleCharMap localechar=\"-\" value=\" \"/>\n"
        "        <LocaleCharMap localechar=\".\" value=\" \"/>\n"
        "        <LocaleCharMap localechar=\"/\" value=\" \"/>\n"
        "        <LocaleCharMap localechar=\"&amp;\" value=\" \"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x81\" value=\"A\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x80\" value=\"A\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x84\" value=\"A\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x87\" value=\"C\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x89\" value=\"E\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x88\" value=\"E\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x8D\" value=\"I\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x91\" value=\"N\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x93\" value=\"O\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x96\" value=\"O\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x9A\" value=\"U\"/>\n"
        "        <LocaleCharMap localechar=\"\xC3\x9C\" value=\"U\"/>\n"
        "    </LocaleCharacters>\n"
        "</Region>\n";
    write_text_to_file(tmdb_dir / fuzzy_file, fuzzy_xml);
}

void write_md5_manifest(const fs::path& dir) {
    std::vector<std::string> lines;
    lines.push_back(std::string(kEmptyMd5) + "  ./md5manifest.txt");
    for (const auto& entry : fs::recursive_directory_iterator(dir)) {
        if (!entry.is_regular_file()) continue;
        std::string rel = fs::relative(entry.path(), dir).generic_string();
        if (rel == "md5manifest.txt") continue;
        lines.push_back(md5_file_hex(entry.path().string()) + "  ./" + rel);
    }
    std::sort(lines.begin(), lines.end());
    std::string out;
    for (const auto& line : lines) {
        out += line;
        out.push_back('\n');
    }
    write_text_to_file(dir / "md5manifest.txt", out);
}

// ============================================================================
// LsbPrefixBookBuilder
// ============================================================================

class LsbBitWriter {
public:
    void write_bit(int bit) {
        if ((bit & 1) != 0) {
            current_byte_ |= static_cast<std::uint8_t>(1u << bit_in_byte_);
        }
        ++bit_in_byte_;
        if (bit_in_byte_ == 8) {
            buf_.push_back(current_byte_);
            current_byte_ = 0;
            bit_in_byte_ = 0;
        }
    }

    void write_bits_lsb_u8(std::uint8_t value) {
        for (int b = 0; b < 8; ++b) {
            write_bit((value >> b) & 1);
        }
    }

    void write_prefix_code(int width, std::uint32_t msb_code) {
        for (int shift = width - 1; shift >= 0; --shift) {
            write_bit(static_cast<int>((msb_code >> shift) & 1u));
        }
    }

    void align_to_byte_zero() {
        if (bit_in_byte_ > 0) {
            buf_.push_back(current_byte_);
            current_byte_ = 0;
            bit_in_byte_ = 0;
        }
    }

    void write_raw_aligned_bytes(const std::uint8_t* data, std::size_t len) {
        align_to_byte_zero();
        buf_.insert(buf_.end(), data, data + len);
    }

    void write_raw_aligned_bytes(const std::vector<std::uint8_t>& data) {
        write_raw_aligned_bytes(data.data(), data.size());
    }

    std::vector<std::uint8_t> take_bytes() {
        align_to_byte_zero();
        return std::move(buf_);
    }

private:
    std::vector<std::uint8_t> buf_;
    std::uint8_t current_byte_ = 0;
    int bit_in_byte_ = 0;
};

struct CodeEntry {
    int width = 0;
    std::uint32_t code = 0;
};

struct BuiltBook {
    std::vector<std::uint8_t> encoded_bytes;
    int symbol_width = 0;
    std::unordered_map<std::string, CodeEntry> by_symbol;

    CodeEntry lookup(const std::uint8_t* sym, std::size_t len) const {
        auto it = by_symbol.find(std::string(reinterpret_cast<const char*>(sym), len));
        if (it == by_symbol.end()) {
            throw std::runtime_error("Symbol missing from prefix book");
        }
        return it->second;
    }

    CodeEntry lookup(std::string_view key) const {
        auto it = by_symbol.find(std::string(key));
        if (it == by_symbol.end()) {
            throw std::runtime_error("Symbol missing from prefix book");
        }
        return it->second;
    }
};

struct HuffNode {
    std::uint64_t freq = 0;
    int sym_idx = -1;
    int left = -1;
    int right = -1;
};

void assign_huff_depths(const std::vector<HuffNode>& nodes, int idx, int depth, std::vector<int>& out) {
    const auto& nd = nodes[static_cast<std::size_t>(idx)];
    if (nd.sym_idx >= 0) {
        out[static_cast<std::size_t>(nd.sym_idx)] = std::max(1, depth);
        return;
    }
    assign_huff_depths(nodes, nd.left, depth + 1, out);
    assign_huff_depths(nodes, nd.right, depth + 1, out);
}

BuiltBook build_prefix_book(
    const std::vector<std::vector<std::uint8_t>>& ordered_symbols,
    int symbol_width,
    const std::vector<std::uint64_t>* frequencies = nullptr) {
    const std::size_t n = ordered_symbols.size();
    if (n == 0) {
        throw std::runtime_error("Prefix book requires >= 1 symbol");
    }
    std::vector<int> widths(n, 0);
    if (n == 1) {
        widths[0] = 0;
    } else {
        std::vector<HuffNode> nodes;
        nodes.reserve(2 * n);
        struct HeapItem {
            std::uint64_t freq;
            int idx;
            bool operator>(const HeapItem& o) const {
                return freq != o.freq ? freq > o.freq : idx > o.idx;
            }
        };
        std::priority_queue<HeapItem, std::vector<HeapItem>, std::greater<HeapItem>> pq;
        for (std::size_t i = 0; i < n; ++i) {
            std::uint64_t f = (frequencies && i < frequencies->size())
                                  ? std::max<std::uint64_t>(1, (*frequencies)[i])
                                  : 1;
            int id = static_cast<int>(nodes.size());
            nodes.push_back({f, static_cast<int>(i), -1, -1});
            pq.push({f, id});
        }
        while (pq.size() > 1) {
            HeapItem a = pq.top();
            pq.pop();
            HeapItem b = pq.top();
            pq.pop();
            int id = static_cast<int>(nodes.size());
            nodes.push_back({a.freq + b.freq, -1, a.idx, b.idx});
            pq.push({a.freq + b.freq, id});
        }
        assign_huff_depths(nodes, pq.top().idx, 0, widths);
        for (std::size_t i = 0; i < n; ++i) {
            if (widths[i] <= 0) widths[i] = 1;
            if (widths[i] > 28) widths[i] = 28;
        }
    }

    std::vector<std::size_t> order(n);
    for (std::size_t i = 0; i < n; ++i) order[i] = i;
    std::sort(order.begin(), order.end(), [&](std::size_t a, std::size_t b) {
        if (widths[a] != widths[b]) return widths[a] < widths[b];
        return a < b;
    });

    struct GroupRun {
        int bit_width;
        std::size_t start_idx;
        std::size_t count;
        std::uint32_t first_code;
    };
    std::vector<GroupRun> groups;
    std::vector<std::uint32_t> codes(n);
    std::uint32_t code = 0;
    int prev_width = widths[order[0]];
    std::size_t run_start = 0;
    for (std::size_t i = 0; i < n; ++i) {
        const int w = widths[order[i]];
        if (w != prev_width) {
            groups.push_back({prev_width, run_start, i - run_start,
                              code - static_cast<std::uint32_t>(i - run_start)});
            code <<= (w - prev_width);
            prev_width = w;
            run_start = i;
        }
        codes[i] = code;
        ++code;
    }
    groups.push_back({prev_width, run_start, n - run_start,
                      code - static_cast<std::uint32_t>(n - run_start)});

    const std::uint32_t group_table_off = 32u;
    const std::uint32_t sym_ptr_off = group_table_off + static_cast<std::uint32_t>(groups.size() * 12u);
    const std::uint32_t sym_ptr_count = static_cast<std::uint32_t>(n + 1u);
    const std::uint32_t sym_data_off = sym_ptr_off + sym_ptr_count * 4u;
    const std::uint32_t total_bytes = sym_data_off + static_cast<std::uint32_t>(n * static_cast<std::size_t>(symbol_width));

    std::vector<std::uint8_t> buf;
    buf.reserve(total_bytes);
    write_u32_le(buf, total_bytes);
    write_u32_le(buf, 0u);
    write_u32_le(buf, static_cast<std::uint32_t>(groups.size()));
    write_u32_le(buf, group_table_off);
    write_u32_le(buf, sym_ptr_count);
    write_u32_le(buf, sym_ptr_off);
    write_u32_le(buf, sym_data_off);
    write_u32_le(buf, 0u); // miss_sentinel

    for (const auto& g : groups) {
        const std::uint32_t first_left_aligned =
            (g.bit_width == 0) ? 0u : (g.first_code << (32 - g.bit_width));
        const std::uint32_t first_ptr_off = sym_ptr_off + static_cast<std::uint32_t>(g.start_idx * 4u);
        write_u32_le(buf, first_left_aligned);
        write_u32_le(buf, first_ptr_off);
        buf.push_back(static_cast<std::uint8_t>(g.bit_width & 0xFF));
        buf.push_back(static_cast<std::uint8_t>(g.count & 0xFF));
        write_u16_le(buf, 0u);
    }

    for (std::size_t i = 0; i <= n; ++i) {
        write_u32_le(buf, sym_data_off + static_cast<std::uint32_t>(i * static_cast<std::size_t>(symbol_width)));
    }

    BuiltBook result;
    result.symbol_width = symbol_width;
    result.by_symbol.reserve(n * 2);
    for (std::size_t i = 0; i < n; ++i) {
        const auto& sym = ordered_symbols[order[i]];
        buf.insert(buf.end(), sym.begin(), sym.end());
        result.by_symbol.emplace(
            std::string(reinterpret_cast<const char*>(sym.data()), sym.size()),
            CodeEntry{widths[order[i]], codes[i]});
    }
    result.encoded_bytes = std::move(buf);
    return result;
}

// ============================================================================
// Hilbert 15-bit Projection & SpatialIndexTwoLevel
// ============================================================================

struct HilbertGridParams {
    double lon_scale = 1.0;
    std::int32_t square_side = 1;
};

HilbertGridParams grid_params(
    std::int32_t min_lat_micro,
    std::int32_t min_lon_micro,
    std::int32_t max_lat_micro,
    std::int32_t max_lon_micro) {
    const std::int64_t angle = (min_lat_micro < 0 && max_lat_micro > 0)
        ? (std::abs(static_cast<std::int64_t>(min_lat_micro)) >= std::abs(static_cast<std::int64_t>(max_lat_micro))
               ? min_lat_micro
               : max_lat_micro)
        : (static_cast<std::int64_t>(min_lat_micro) + static_cast<std::int64_t>(max_lat_micro));
    const std::int64_t centered = ((std::abs(angle) / 2LL) * (angle >= 0 ? 1LL : -1LL)) * 2LL;
    const double lon_scale = std::cos(static_cast<double>(centered) * kAngleScale);
    const std::int64_t raw_diff = static_cast<std::int64_t>(max_lon_micro) - static_cast<std::int64_t>(min_lon_micro);
    const std::int64_t east_span = ((raw_diff % kRevolution) + kRevolution) % kRevolution;
    const std::int32_t width = static_cast<std::int32_t>(std::floor(static_cast<double>(east_span) * lon_scale + 0.5));
    const std::int32_t square_side = std::max<std::int32_t>(1, std::max(width, max_lat_micro - min_lat_micro));
    return {lon_scale, square_side};
}

std::uint32_t compute_hilbert_key_15(
    std::int32_t lat_micro,
    std::int32_t lon_micro,
    std::int32_t min_lat_micro,
    std::int32_t min_lon_micro,
    std::int32_t max_lat_micro,
    std::int32_t max_lon_micro) {
    static constexpr int kQuadToRank[4][4] = {
        {0, 3, 1, 2},
        {2, 1, 3, 0},
        {0, 1, 3, 2},
        {2, 3, 1, 0},
    };
    static constexpr int kNextOrientation[4][4] = {
        {2, 0, 0, 3},
        {3, 1, 1, 2},
        {0, 2, 2, 1},
        {1, 3, 3, 0},
    };

    const HilbertGridParams g = grid_params(min_lat_micro, min_lon_micro, max_lat_micro, max_lon_micro);
    const std::int64_t raw_diff = static_cast<std::int64_t>(lon_micro) - static_cast<std::int64_t>(min_lon_micro);
    const std::int64_t eastward = ((raw_diff % kRevolution) + kRevolution) % kRevolution;
    const std::int32_t x = std::clamp<std::int32_t>(
        static_cast<std::int32_t>(std::floor(static_cast<double>(eastward) * g.lon_scale + 0.5)),
        0, g.square_side);
    const std::int32_t y = std::clamp<std::int32_t>(lat_micro - min_lat_micro, 0, g.square_side);

    std::int32_t west = 0;
    std::int32_t south = 0;
    std::int32_t east = g.square_side;
    std::int32_t north = g.square_side;
    int orientation = 0;
    std::uint32_t key = 0;
    for (int shift = 28; shift >= 0; shift -= 2) {
        const std::int32_t xcut = (west / 2) + (east / 2);
        const std::int32_t ycut = (south / 2) + (north / 2);
        const bool right = x >= xcut;
        const bool bottom = y < ycut;
        const int* ranks = kQuadToRank[orientation];
        int quadrant = (right ? 1 : 0) + (bottom ? 2 : 0);
        if (x == xcut || y == ycut) {
            int best_q = quadrant;
            int best_rank = -1;
            for (int part = 0; part < 4; ++part) {
                if ((x == xcut || ((part & 1) != 0) == right) &&
                    (y == ycut || ((part & 2) != 0) == bottom) &&
                    ranks[part] > best_rank) {
                    best_rank = ranks[part];
                    best_q = part;
                }
            }
            quadrant = best_q;
        }
        const int rank = ranks[quadrant];
        orientation = kNextOrientation[orientation][rank];
        key += (1u << shift) * static_cast<std::uint32_t>(rank);
        if ((quadrant & 1) != 0) west = xcut;
        else east = xcut;
        if ((quadrant & 2) != 0) north = ycut;
        else south = ycut;
    }
    return key;
}

std::pair<std::int32_t, std::int32_t> hilbert_cell_corner_micro(
    std::uint32_t hilbert_key,
    std::int32_t min_lat_micro,
    std::int32_t min_lon_micro,
    std::int32_t max_lat_micro,
    std::int32_t max_lon_micro) {
    static constexpr int kQuadToRank[4][4] = {
        {0, 3, 1, 2},
        {2, 1, 3, 0},
        {0, 1, 3, 2},
        {2, 3, 1, 0},
    };
    static constexpr int kNextOrientation[4][4] = {
        {2, 0, 0, 3},
        {3, 1, 1, 2},
        {0, 2, 2, 1},
        {1, 3, 3, 0},
    };

    const HilbertGridParams g = grid_params(min_lat_micro, min_lon_micro, max_lat_micro, max_lon_micro);
    std::int32_t west = 0;
    std::int32_t south = 0;
    std::int32_t east = g.square_side;
    std::int32_t north = g.square_side;
    int orientation = 0;
    for (int shift = 28; shift >= 0; shift -= 2) {
        const int rank = static_cast<int>((hilbert_key >> shift) & 3u);
        const int* ranks = kQuadToRank[orientation];
        int quadrant = 0;
        for (int q = 0; q < 4; ++q) {
            if (ranks[q] == rank) {
                quadrant = q;
                break;
            }
        }
        const std::int32_t xcut = (west / 2) + (east / 2);
        const std::int32_t ycut = (south / 2) + (north / 2);
        if ((quadrant & 1) != 0) west = xcut;
        else east = xcut;
        if ((quadrant & 2) != 0) north = ycut;
        else south = ycut;
        orientation = kNextOrientation[orientation][rank];
    }
    std::int64_t lon_raw = static_cast<std::int64_t>(min_lon_micro) +
                           static_cast<std::int64_t>(std::floor(static_cast<double>(west) / g.lon_scale + 0.5));
    while (lon_raw > 180000000LL) lon_raw -= kRevolution;
    while (lon_raw < -180000000LL) lon_raw += kRevolution;
    return {static_cast<std::int32_t>(lon_raw), min_lat_micro + south};
}

std::vector<std::uint8_t> build_spatial_cell(
    std::uint32_t first_key,
    std::uint32_t next_key,
    std::uint32_t body_start,
    std::uint32_t body_end,
    const std::vector<std::uint32_t>& record_keys,
    const std::vector<std::uint32_t>& record_offsets) {
    const std::size_t count = record_keys.size();
    const std::uint32_t key_step = count > 0 ? static_cast<std::uint32_t>(static_cast<std::uint32_t>(next_key - first_key) / count) : 0u;
    std::vector<std::int32_t> key_diffs(count);
    std::int32_t min_key_diff = std::numeric_limits<std::int32_t>::max();
    std::int32_t max_key_diff = std::numeric_limits<std::int32_t>::min();
    for (std::size_t i = 0; i < count; ++i) {
        const std::uint32_t pred = first_key + key_step * static_cast<std::uint32_t>(i);
        const std::int32_t diff = static_cast<std::int32_t>(pred - record_keys[i]);
        key_diffs[i] = diff;
        min_key_diff = std::min(min_key_diff, diff);
        max_key_diff = std::max(max_key_diff, diff);
    }
    const std::int32_t key_bias = count == 0 ? 0 : min_key_diff;
    const std::uint64_t key_span = count == 0 ? 0ULL : static_cast<std::uint64_t>(static_cast<std::int64_t>(max_key_diff) - static_cast<std::int64_t>(min_key_diff));
    const int key_width = key_span == 0ULL ? 0 : (64 - std::countl_zero(key_span));

    const std::uint32_t off_span = body_end - body_start;
    const std::uint32_t off_step = count > 0 ? static_cast<std::uint32_t>(off_span / count) : 0u;
    std::vector<std::int32_t> off_diffs(count);
    std::int32_t min_off_diff = std::numeric_limits<std::int32_t>::max();
    std::int32_t max_off_diff = std::numeric_limits<std::int32_t>::min();
    for (std::size_t i = 0; i < count; ++i) {
        const std::uint32_t pred = body_start + off_step * static_cast<std::uint32_t>(i);
        const std::int32_t diff = static_cast<std::int32_t>(pred - record_offsets[i]);
        off_diffs[i] = diff;
        min_off_diff = std::min(min_off_diff, diff);
        max_off_diff = std::max(max_off_diff, diff);
    }
    const std::int32_t off_bias = count == 0 ? 0 : min_off_diff;
    const std::uint64_t off_res_span = count == 0 ? 0ULL : static_cast<std::uint64_t>(static_cast<std::int64_t>(max_off_diff) - static_cast<std::int64_t>(min_off_diff));
    const int off_width = off_res_span == 0ULL ? 0 : (64 - std::countl_zero(off_res_span));

    MsbBitWriter bits;
    for (std::size_t i = 0; i < count; ++i) {
        const std::uint64_t k_res = static_cast<std::uint64_t>(static_cast<std::int64_t>(key_diffs[i]) - static_cast<std::int64_t>(key_bias));
        const std::uint64_t o_res = static_cast<std::uint64_t>(static_cast<std::int64_t>(off_diffs[i]) - static_cast<std::int64_t>(off_bias));
        if (key_width > 0) bits.write_bits(k_res, key_width);
        if (off_width > 0) bits.write_bits(o_res, off_width);
    }
    const std::size_t packed_bytes = (count * static_cast<std::size_t>(key_width + off_width) + 7u) / 8u;
    std::vector<std::uint8_t> packed = bits.take_bytes();
    packed.resize(packed_bytes, 0);

    std::vector<std::uint8_t> cell;
    cell.reserve(36 + packed_bytes);
    write_u32_le(cell, first_key);
    write_u32_le(cell, body_start);
    write_u32_le(cell, next_key);
    write_u32_le(cell, body_end);
    write_u32_le(cell, static_cast<std::uint32_t>(count));
    write_u32_le(cell, static_cast<std::uint32_t>(key_width));
    write_u32_le(cell, static_cast<std::uint32_t>(off_width));
    write_u32_le(cell, static_cast<std::uint32_t>(key_bias));
    write_u32_le(cell, static_cast<std::uint32_t>(off_bias));
    cell.insert(cell.end(), packed.begin(), packed.end());
    return cell;
}

void write_envelope_header(
    std::vector<std::uint8_t>& out,
    std::string_view kind,
    std::uint32_t footer_off,
    std::int32_t min_lon_micro,
    std::int32_t min_lat_micro,
    std::int32_t max_lon_micro,
    std::int32_t max_lat_micro,
    std::uint32_t trailing_off) {
    out.push_back(0xFEu);
    out.push_back('D');
    out.push_back('M');
    out.push_back('T');
    write_u32_le(out, 0x01000000u);
    write_u32_le(out, 0x01000000u);
    write_u32_le(out, 0u);
    write_u32_le(out, 28u);
    write_u32_le(out, 30u);
    write_u32_le(out, footer_off);
    write_u16_le(out, 0u);
    // outer_feature_table at 30
    write_u16_le(out, 1u);
    write_fixed_str(out, kind, 16);
    write_u32_le(out, 52u);
    // section_root at 52
    write_u32_le(out, static_cast<std::uint32_t>(min_lon_micro));
    write_u32_le(out, static_cast<std::uint32_t>(min_lat_micro));
    write_u32_le(out, static_cast<std::uint32_t>(max_lon_micro));
    write_u32_le(out, static_cast<std::uint32_t>(max_lat_micro));
    write_u32_le(out, 76u);
    write_u32_le(out, trailing_off);
}

void write_section_desc(
    std::vector<std::uint8_t>& out,
    std::string_view name,
    std::uint32_t version,
    std::uint32_t p1,
    std::uint32_t p2) {
    write_fixed_str(out, name, 32);
    write_u32_le(out, version);
    write_u32_le(out, p1);
    write_u32_le(out, p2);
}

// ============================================================================
// Locale PI TMDB Builder
// ============================================================================

struct NearbyCellSpan {
    std::int32_t lat_micro = 0;
    std::int32_t lon_micro = 0;
    std::uint32_t offset = 0;
    std::uint32_t length = 0;
};

std::vector<std::uint8_t> build_locale_pi_tmdb(
    std::string_view language_tag,
    std::uint32_t category_id,
    std::int32_t min_lat_micro,
    std::int32_t min_lon_micro,
    std::int32_t max_lat_micro,
    std::int32_t max_lon_micro,
    const std::vector<NearbyCellSpan>& cells) {
    constexpr std::uint32_t bitmap_off = 89u;
    constexpr std::uint32_t desc_prefix_off = 95u;
    constexpr std::uint32_t names_prefix_off = desc_prefix_off + 1u + 2u * 44u; // 184
    constexpr std::uint32_t locale_spatial_off = names_prefix_off + 1u + 2u * 32u; // 249

    struct CornerRec {
        std::int32_t lat;
        std::int32_t lon;
        std::uint32_t morton;
        std::uint32_t off;
        std::uint32_t len;
    };
    std::vector<CornerRec> corners;
    if (cells.size() > 1) {
        corners.reserve(cells.size());
        for (const auto& c : cells) {
            const std::uint32_t mk = compute_hilbert_key_15(
                c.lat_micro, c.lon_micro, min_lat_micro, min_lon_micro, max_lat_micro, max_lon_micro);
            corners.push_back({c.lat_micro, c.lon_micro, mk, c.offset, c.length});
        }
    } else {
        const std::uint32_t single_off = cells.empty() ? 64u : cells[0].offset;
        const std::uint32_t single_len = cells.empty() ? 0u : cells[0].length;
        const int grid_steps = (max_lat_micro > min_lat_micro && max_lon_micro > min_lon_micro) ? 4 : 1;
        corners.reserve(25);
        for (int yi = 0; yi <= grid_steps; ++yi) {
            const std::int32_t lat = min_lat_micro + static_cast<std::int32_t>((static_cast<std::int64_t>(max_lat_micro - min_lat_micro) * yi) / grid_steps);
            for (int xi = 0; xi <= grid_steps; ++xi) {
                const std::int32_t lon = min_lon_micro + static_cast<std::int32_t>((static_cast<std::int64_t>(max_lon_micro - min_lon_micro) * xi) / grid_steps);
                const std::uint32_t mk = compute_hilbert_key_15(lat, lon, min_lat_micro, min_lon_micro, max_lat_micro, max_lon_micro);
                corners.push_back({lat, lon, mk, single_off, single_len});
            }
        }
    }
    std::sort(corners.begin(), corners.end(), [](const CornerRec& a, const CornerRec& b) {
        if (a.morton != b.morton) return a.morton < b.morton;
        if (a.lat != b.lat) return a.lat < b.lat;
        return a.lon < b.lon;
    });

    const std::size_t count = corners.size();
    std::vector<std::uint8_t> payload;
    payload.reserve(8 + count * 33);
    write_u16_le(payload, 1u);
    write_fixed_str(payload, language_tag, 4);
    write_u16_le(payload, 1u);
    std::vector<std::uint32_t> rec_keys(count);
    std::vector<std::uint32_t> rec_offs(count);
    for (std::size_t i = 0; i < count; ++i) {
        rec_keys[i] = corners[i].morton;
        rec_offs[i] = static_cast<std::uint32_t>(locale_spatial_off + 8u + i * 33u);
        payload.push_back(0u);
        write_u32_le(payload, static_cast<std::uint32_t>(corners[i].lon));
        write_u32_le(payload, static_cast<std::uint32_t>(corners[i].lat));
        write_u32_le(payload, category_id);
        write_fixed_str(payload, language_tag, 4);
        write_u32_le(payload, static_cast<std::uint32_t>(corners[i].lat));
        write_u32_le(payload, static_cast<std::uint32_t>(corners[i].lon));
        write_u32_le(payload, corners[i].off);
        write_u32_le(payload, corners[i].len);
    }

    const std::uint32_t trailing_off = locale_spatial_off + static_cast<std::uint32_t>(payload.size());
    std::vector<std::uint8_t> encoded_cell = build_spatial_cell(
        rec_keys[0], 0xFFFFFFFEu, rec_offs[0], trailing_off, rec_keys, rec_offs);
    const std::uint32_t row_count = 1u;
    const std::uint32_t terminal_slot_key = static_cast<std::uint32_t>(count & 0xFFFu);
    const std::uint32_t dir_header_off = trailing_off + 33u;
    const std::uint32_t dir_rows_off = trailing_off + 50u;
    const std::uint32_t cell_cursor = dir_rows_off + row_count * 8u;

    std::vector<std::uint8_t> spatial_tail;
    spatial_tail.reserve(50 + 8 + encoded_cell.size());
    spatial_tail.push_back(2u);
    write_u32_le(spatial_tail, static_cast<std::uint32_t>(min_lat_micro));
    write_u32_le(spatial_tail, static_cast<std::uint32_t>(min_lon_micro));
    write_u32_le(spatial_tail, static_cast<std::uint32_t>(max_lat_micro));
    write_u32_le(spatial_tail, static_cast<std::uint32_t>(max_lon_micro));
    write_u32_le(spatial_tail, 15u);
    write_u32_le(spatial_tail, 15u);
    write_u32_le(spatial_tail, 0u);
    write_u32_le(spatial_tail, dir_header_off);
    spatial_tail.push_back(20u);
    write_u32_le(spatial_tail, 8192u);
    write_u32_le(spatial_tail, terminal_slot_key);
    write_u32_le(spatial_tail, row_count);
    write_u32_le(spatial_tail, dir_rows_off);
    write_u32_le(spatial_tail, rec_keys[0]);
    write_u32_le(spatial_tail, cell_cursor);
    spatial_tail.insert(spatial_tail.end(), encoded_cell.begin(), encoded_cell.end());

    const std::uint32_t sidecar_off = trailing_off + static_cast<std::uint32_t>(spatial_tail.size());
    std::vector<std::uint8_t> sidecar;
    sidecar.reserve(68);
    write_u32_le(sidecar, 1u);
    write_u32_le(sidecar, 16u);
    write_u32_le(sidecar, 16u);
    write_u16_le(sidecar, static_cast<std::uint16_t>(category_id & 0xFFu));
    write_u16_le(sidecar, 1u);
    write_u16_le(sidecar, static_cast<std::uint16_t>(category_id & 0xFFu));
    write_u16_le(sidecar, 1u);
    write_u32_le(sidecar, sidecar_off + 24u);
    write_u32_le(sidecar, 1u);
    write_u16_le(sidecar, static_cast<std::uint16_t>(category_id & 0xFFu));
    write_u16_le(sidecar, 1u);
    write_u32_le(sidecar, sidecar_off + 36u);
    write_u32_le(sidecar, 1u);
    write_u32_le(sidecar, rec_keys[0]);
    write_u32_le(sidecar, rec_keys[count - 1]);
    write_u32_le(sidecar, sidecar_off + 52u);
    write_u32_le(sidecar, 0u);
    write_u32_le(sidecar, static_cast<std::uint32_t>(count - 1));
    write_u32_le(sidecar, 0u);
    write_u32_le(sidecar, 0u);

    const std::uint32_t footer_off = sidecar_off + static_cast<std::uint32_t>(sidecar.size());
    std::vector<std::uint8_t> out;
    out.reserve(footer_off + 16u);
    write_envelope_header(out, "PI", footer_off, min_lon_micro, min_lat_micro, max_lon_micro, max_lat_micro, trailing_off);

    // Feature vector header at 76 (13B)
    out.push_back(2u);
    write_u32_le(out, bitmap_off);
    write_u32_le(out, desc_prefix_off);
    write_u32_le(out, names_prefix_off);

    // Bitmap book at 89
    write_u32_le(out, 1u);
    out.push_back(1u);
    out.push_back(0x03u);

    // Descriptors (2 entries)
    out.push_back(2u);
    write_section_desc(out, "Point", 0x03000000u, 0u, 0u);
    write_section_desc(out, "GridIndexEx", 0x02000000u, locale_spatial_off, sidecar_off);

    // Names (2 entries)
    out.push_back(2u);
    write_fixed_str(out, "ShapePoint", 32);
    write_fixed_str(out, "Offset", 32);

    out.insert(out.end(), payload.begin(), payload.end());
    out.insert(out.end(), spatial_tail.begin(), spatial_tail.end());
    out.insert(out.end(), sidecar.begin(), sidecar.end());

    const auto md5 = hex_to_md5_bytes(md5_hex(out.data(), footer_off));
    out.insert(out.end(), md5.begin(), md5.end());
    return out;
}

// ============================================================================
// Master PF TMDB Builder
// ============================================================================

struct PoiInput {
    std::size_t input_idx = 0;
    std::int32_t lat_micro = 0;
    std::int32_t lon_micro = 0;
    int category_id = 0;
    std::string name;
    std::string phone_digits;
    std::string scope;
    std::string address_text;
    std::string entry_road_name;
    std::string city;
};

struct PhraseCorpus {
    std::vector<std::uint8_t> dict_bytes;
    BuiltBook counts_book;
    BuiltBook literal_book;
    BuiltBook language_book;
    BuiltBook phrase_id_book;
    std::unordered_map<std::string, std::uint16_t> phrase_id_map;
};

BuiltBook build_counts_book() {
    std::vector<std::vector<std::uint8_t>> syms(4);
    for (int v = 0; v < 4; ++v) syms[static_cast<std::size_t>(v)] = {static_cast<std::uint8_t>(v)};
    std::vector<std::uint64_t> freqs = {40, 40, 10, 10};
    return build_prefix_book(syms, 1, &freqs);
}

std::vector<std::uint8_t> build_phrase_dictionary_4(
    const std::vector<std::string>& phrases,
    const BuiltBook& counts,
    const BuiltBook& literals,
    const BuiltBook& langs,
    const BuiltBook& phrase_ids) {
    std::vector<std::uint8_t> pool;
    std::vector<std::uint32_t> offsets(phrases.size());
    for (std::size_t i = 0; i < phrases.size(); ++i) {
        offsets[i] = static_cast<std::uint32_t>(pool.size());
        write_strz(pool, phrases[i]);
    }
    const std::uint32_t books_size = static_cast<std::uint32_t>(
        counts.encoded_bytes.size() + literals.encoded_bytes.size() +
        langs.encoded_bytes.size() + phrase_ids.encoded_bytes.size());
    const std::uint32_t payload_bytes = books_size + static_cast<std::uint32_t>(pool.size());

    std::vector<std::uint8_t> out;
    out.reserve(22 + phrases.size() * 4 + payload_bytes);
    write_u16_le(out, static_cast<std::uint16_t>(phrases.size()));
    write_u32_le(out, static_cast<std::uint32_t>(counts.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(literals.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(langs.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(phrase_ids.encoded_bytes.size()));
    write_u32_le(out, payload_bytes);
    for (std::uint32_t off : offsets) write_u32_le(out, off);
    out.insert(out.end(), counts.encoded_bytes.begin(), counts.encoded_bytes.end());
    out.insert(out.end(), literals.encoded_bytes.begin(), literals.encoded_bytes.end());
    out.insert(out.end(), langs.encoded_bytes.begin(), langs.encoded_bytes.end());
    out.insert(out.end(), phrase_ids.encoded_bytes.begin(), phrase_ids.encoded_bytes.end());
    out.insert(out.end(), pool.begin(), pool.end());
    return out;
}

std::vector<std::uint8_t> build_phrase_dictionary_5(
    const std::vector<std::string>& phrases,
    const BuiltBook& counts,
    const BuiltBook& literals,
    const BuiltBook& langs,
    const BuiltBook& phrase_ids) {
    const BuiltBook ref_id_book = build_prefix_book({{0, 0}}, 2);
    std::vector<std::uint8_t> phrase_pool;
    std::vector<std::uint32_t> phrase_offsets(phrases.size());
    for (std::size_t i = 0; i < phrases.size(); ++i) {
        phrase_offsets[i] = static_cast<std::uint32_t>(phrase_pool.size());
        write_strz(phrase_pool, phrases[i]);
    }
    const std::uint8_t ref_pool_byte = 0;
    const std::uint32_t books_size = static_cast<std::uint32_t>(
        counts.encoded_bytes.size() + literals.encoded_bytes.size() +
        langs.encoded_bytes.size() + phrase_ids.encoded_bytes.size() +
        ref_id_book.encoded_bytes.size());
    const std::uint32_t payload_bytes = books_size + static_cast<std::uint32_t>(phrase_pool.size()) + 1u;

    std::vector<std::uint8_t> out;
    out.reserve(32 + phrases.size() * 4 + 4 + payload_bytes);
    write_u16_le(out, static_cast<std::uint16_t>(phrases.size()));
    write_u16_le(out, 1u);
    write_u32_le(out, static_cast<std::uint32_t>(counts.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(literals.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(langs.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(phrase_ids.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(ref_id_book.encoded_bytes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(phrase_pool.size()));
    write_u32_le(out, payload_bytes);
    for (std::uint32_t off : phrase_offsets) write_u32_le(out, off);
    write_u32_le(out, 0u);
    out.insert(out.end(), counts.encoded_bytes.begin(), counts.encoded_bytes.end());
    out.insert(out.end(), literals.encoded_bytes.begin(), literals.encoded_bytes.end());
    out.insert(out.end(), langs.encoded_bytes.begin(), langs.encoded_bytes.end());
    out.insert(out.end(), phrase_ids.encoded_bytes.begin(), phrase_ids.encoded_bytes.end());
    out.insert(out.end(), ref_id_book.encoded_bytes.begin(), ref_id_book.encoded_bytes.end());
    out.insert(out.end(), phrase_pool.begin(), phrase_pool.end());
    out.push_back(ref_pool_byte);
    return out;
}

template <typename Getter>
PhraseCorpus build_phrase_corpus(
    std::size_t count,
    Getter&& get_raw_text,
    std::string_view empty_fallback,
    bool is_five_book) {
    std::vector<std::string> phrase_strings;
    std::unordered_map<std::string, std::uint16_t> phrase_id_map;
    std::set<std::uint8_t> literal_byte_set = {0u};
    bool used_literal_fallback = false;
    std::vector<std::string_view> parts;
    std::string tok;

    for (std::size_t idx = 0; idx < count; ++idx) {
        std::string clean = normalize_optional(get_raw_text(idx));
        if (clean.empty()) {
            if (is_five_book) {
                continue;
            }
            clean = empty_fallback.empty() ? "POI" : std::string(empty_fallback);
        }
        // Split by single space
        parts.clear();
        std::size_t start = 0;
        while (start <= clean.size()) {
            std::size_t sp = clean.find(' ', start);
            if (sp == std::string::npos) {
                parts.emplace_back(clean.data() + start, clean.size() - start);
                break;
            }
            parts.emplace_back(clean.data() + start, sp - start);
            start = sp + 1;
        }
        for (std::size_t i = 0; i < parts.size(); ++i) {
            const bool has_more = (i + 1) < parts.size();
            tok.assign(parts[i]);
            if (has_more) tok.push_back(' ');
            if (phrase_id_map.find(tok) != phrase_id_map.end()) {
                continue;
            }
            if (phrase_strings.size() < kMaxPhraseDictTokens) {
                const std::uint16_t id = static_cast<std::uint16_t>(phrase_strings.size());
                phrase_strings.push_back(tok);
                phrase_id_map.emplace(tok, id);
            } else {
                used_literal_fallback = true;
                for (unsigned char b : parts[i]) {
                    if (b != 0 && b != ' ') {
                        literal_byte_set.insert(b);
                    }
                }
                if (has_more) literal_byte_set.insert(static_cast<std::uint8_t>(' '));
            }
        }
    }

    if (phrase_strings.empty()) {
        std::string seed = empty_fallback.empty() ? "Default" : std::string(empty_fallback);
        phrase_strings.push_back(seed);
        phrase_id_map.emplace(seed, 0);
    }
    if (!used_literal_fallback) {
        literal_byte_set.insert(static_cast<std::uint8_t>('A'));
    }

    BuiltBook counts_book = build_counts_book();
    std::vector<std::vector<std::uint8_t>> lit_syms;
    lit_syms.reserve(literal_byte_set.size());
    for (std::uint8_t b : literal_byte_set) lit_syms.push_back({b});
    BuiltBook literal_book = build_prefix_book(lit_syms, 1);

    BuiltBook language_book = build_prefix_book({{'E', 'N', 'G', '\0'}}, 4);

    std::vector<std::vector<std::uint8_t>> pid_syms(phrase_strings.size());
    for (std::size_t i = 0; i < phrase_strings.size(); ++i) {
        pid_syms[i] = {static_cast<std::uint8_t>(i & 0xFFu), static_cast<std::uint8_t>((i >> 8) & 0xFFu)};
    }
    BuiltBook phrase_id_book = build_prefix_book(pid_syms, 2);

    std::vector<std::uint8_t> dict_bytes = is_five_book
        ? build_phrase_dictionary_5(phrase_strings, counts_book, literal_book, language_book, phrase_id_book)
        : build_phrase_dictionary_4(phrase_strings, counts_book, literal_book, language_book, phrase_id_book);

    return {
        std::move(dict_bytes),
        std::move(counts_book),
        std::move(literal_book),
        std::move(language_book),
        std::move(phrase_id_book),
        std::move(phrase_id_map),
    };
}

void write_phrase_stream_value(
    LsbBitWriter& bits,
    const PhraseCorpus& corpus,
    std::string_view raw_text,
    std::string_view empty_fallback,
    bool is_five_book) {
    const std::uint8_t one_b = 1u;
    const std::uint8_t zero_b = 0u;
    const CodeEntry cnt1 = corpus.counts_book.lookup(&one_b, 1);
    const CodeEntry cnt0 = corpus.counts_book.lookup(&zero_b, 1);
    bits.write_prefix_code(cnt1.width, cnt1.code);
    bits.write_prefix_code(cnt0.width, cnt0.code);
    bits.write_prefix_code(cnt0.width, cnt0.code);

    std::string clean = normalize_optional(raw_text);
    if (clean.empty() && !is_five_book) {
        clean = empty_fallback.empty() ? "POI" : std::string(empty_fallback);
    }

    if (!clean.empty()) {
        std::vector<std::string_view> parts;
        std::size_t start = 0;
        while (start <= clean.size()) {
            std::size_t sp = clean.find(' ', start);
            if (sp == std::string::npos) {
                parts.emplace_back(clean.data() + start, clean.size() - start);
                break;
            }
            parts.emplace_back(clean.data() + start, sp - start);
            start = sp + 1;
        }
        std::string tok;
        for (std::size_t i = 0; i < parts.size(); ++i) {
            const bool has_more = (i + 1) < parts.size();
            tok.assign(parts[i]);
            if (has_more) tok.push_back(' ');
            auto it = corpus.phrase_id_map.find(tok);
            if (it != corpus.phrase_id_map.end()) {
                bits.write_bit(0);
                const std::uint8_t pid_raw[2] = {
                    static_cast<std::uint8_t>(it->second & 0xFFu),
                    static_cast<std::uint8_t>((it->second >> 8) & 0xFFu)
                };
                const CodeEntry pid = corpus.phrase_id_book.lookup(pid_raw, 2);
                bits.write_prefix_code(pid.width, pid.code);
            } else {
                bits.write_bit(1);
                for (unsigned char b : parts[i]) {
                    if (b != 0 && b != ' ') {
                        const CodeEntry ce = corpus.literal_book.lookup(&b, 1);
                        bits.write_prefix_code(ce.width, ce.code);
                    }
                }
                const std::uint8_t term = has_more ? static_cast<std::uint8_t>(' ') : 0u;
                const CodeEntry te = corpus.literal_book.lookup(&term, 1);
                bits.write_prefix_code(te.width, te.code);
            }
        }
    }

    const std::uint8_t eng_raw[4] = {'E', 'N', 'G', '\0'};
    const CodeEntry eng = corpus.language_book.lookup(eng_raw, 4);
    bits.write_prefix_code(eng.width, eng.code);
    if (is_five_book) {
        bits.write_bit(0);
        bits.write_prefix_code(cnt0.width, cnt0.code);
    } else {
        bits.write_prefix_code(cnt0.width, cnt0.code);
        bits.write_prefix_code(cnt0.width, cnt0.code);
    }
}

std::vector<std::uint8_t> build_scope_dictionary(const std::vector<std::string>& sorted_scopes) {
    std::vector<std::uint8_t> rows;
    rows.reserve(sorted_scopes.size() * 3u);
    std::vector<std::uint8_t> text_pool;
    for (std::size_t i = 0; i < sorted_scopes.size(); ++i) {
        const std::size_t len = std::min<std::size_t>(255u, sorted_scopes[i].size());
        rows.push_back(static_cast<std::uint8_t>(len));
        write_u16_le(rows, static_cast<std::uint16_t>(i));
        text_pool.insert(text_pool.end(), sorted_scopes[i].begin(), sorted_scopes[i].begin() + static_cast<std::ptrdiff_t>(len));
    }
    std::vector<std::uint8_t> out;
    out.reserve(10 + rows.size() + text_pool.size());
    write_u16_le(out, static_cast<std::uint16_t>(sorted_scopes.size()));
    write_u32_le(out, static_cast<std::uint32_t>(rows.size()));
    write_u32_le(out, static_cast<std::uint32_t>(text_pool.size()));
    out.insert(out.end(), rows.begin(), rows.end());
    out.insert(out.end(), text_pool.begin(), text_pool.end());
    return out;
}

std::vector<std::uint8_t> encode_eu_admin_area(
    std::string_view country,
    std::string_view state,
    std::string_view city,
    std::string_view lang_tag) {
    const std::uint8_t count0 = state.empty() ? 0u : 1u;
    const std::uint8_t count1 = city.empty() ? 0u : 1u;
    std::vector<std::uint8_t> out;
    out.reserve(32);
    out.push_back(count0);
    out.push_back(count1);
    out.push_back(0u);
    write_strz(out, country);
    if (count0 == 1u) {
        write_strz(out, lang_tag);
        write_strz(out, state);
    }
    if (count1 == 1u) {
        write_strz(out, lang_tag);
        write_strz(out, city);
    }
    return out;
}

std::vector<std::uint8_t> encode_packed_bcd_phone(std::string_view digits) {
    std::string clean;
    clean.reserve(digits.size());
    for (char c : digits) {
        if (c >= '0' && c <= '9') clean.push_back(c);
    }
    if (clean.empty()) return {};
    std::vector<std::uint8_t> out;
    out.reserve((clean.size() + 2) / 2);
    for (std::size_t i = 0; i < clean.size(); i += 2) {
        const int hi = clean[i] - '0';
        const int lo = (i + 1 < clean.size()) ? (clean[i + 1] - '0') : 0x0F;
        out.push_back(static_cast<std::uint8_t>((hi << 4) | lo));
    }
    if (clean.size() % 2 == 0) {
        out.push_back(0xFFu);
    }
    return out;
}

std::vector<std::uint8_t> build_compressed_batch(
    const std::vector<std::uint32_t>& keys,
    std::size_t begin_idx,
    std::size_t end_idx) {
    const std::size_t n = end_idx - begin_idx;
    const std::uint32_t first = keys[begin_idx];
    const std::uint32_t last = keys[end_idx - 1];
    const std::uint32_t step = n > 1 ? static_cast<std::uint32_t>((last - first) / (n - 1)) : 0u;

    std::vector<std::int32_t> diffs(n);
    std::int32_t min_diff = std::numeric_limits<std::int32_t>::max();
    std::int32_t max_diff = std::numeric_limits<std::int32_t>::min();
    for (std::size_t i = 1; i + 1 < n; ++i) {
        const std::uint32_t pred = first + step * static_cast<std::uint32_t>(i);
        const std::int32_t diff = static_cast<std::int32_t>(pred - keys[begin_idx + i]);
        diffs[i] = diff;
        min_diff = std::min(min_diff, diff);
        max_diff = std::max(max_diff, diff);
    }
    const std::int32_t bias = n > 2 ? min_diff : 0;
    const std::uint64_t span = n > 2
        ? static_cast<std::uint64_t>(static_cast<std::int64_t>(max_diff) - static_cast<std::int64_t>(min_diff))
        : 0ULL;
    const int width = span == 0ULL ? 0 : (64 - std::countl_zero(span));

    MsbBitWriter bits;
    for (std::size_t i = 1; i + 1 < n; ++i) {
        const std::uint64_t res = static_cast<std::uint64_t>(static_cast<std::int64_t>(diffs[i]) - static_cast<std::int64_t>(bias));
        if (width > 0) bits.write_bits(res, width);
    }
    const std::size_t packed_bytes = n > 2 ? (((n - 2) * static_cast<std::size_t>(width) + 7u) / 8u) : 0u;
    std::vector<std::uint8_t> packed = bits.take_bytes();
    packed.resize(packed_bytes, 0);

    std::vector<std::uint8_t> out;
    out.reserve(16 + packed_bytes);
    write_u32_le(out, first);
    write_u32_le(out, last);
    write_u32_le(out, static_cast<std::uint32_t>(bias));
    write_u32_le(out, static_cast<std::uint32_t>(((n & 0xFFFFFFu) << 8) | (width & 0xFF)));
    out.insert(out.end(), packed.begin(), packed.end());
    return out;
}

std::uint32_t spatial_key_for_poi_key(
    std::uint32_t poi_key,
    const std::vector<std::uint32_t>& assigned_poi_keys,
    const std::vector<std::uint32_t>& spatial_keys) {
    const std::size_t cell = poi_key >> 12;
    const std::size_t slot = poi_key & 0xFFFu;
    const std::size_t idx = cell * kMaxPoisPerCell + slot;
    if (idx < assigned_poi_keys.size() && assigned_poi_keys[idx] == poi_key) {
        return spatial_keys[idx];
    }
    return 0u;
}

std::vector<std::uint8_t> build_inverted_index(
    std::uint64_t base_off,
    const std::map<std::uint32_t, std::vector<std::uint32_t>>& by_cat,
    const std::vector<std::uint32_t>& assigned_poi_keys,
    const std::vector<std::uint32_t>& spatial_keys) {
    if (by_cat.empty()) {
        std::vector<std::uint8_t> empty(12, 0);
        return empty;
    }

    std::size_t total_batches = 0;
    for (const auto& [k, keys] : by_cat) {
        (void)k;
        total_batches += std::max<std::size_t>(1, (keys.size() + kMaxInvertedBatchKeys - 1) / kMaxInvertedBatchKeys);
    }

    const std::uint64_t page_off = base_off + 12ULL + 12ULL;
    const std::uint64_t dirs_start = page_off + 4ULL + by_cat.size() * 8ULL;
    const std::uint64_t batches_start = dirs_start + by_cat.size() * 4ULL + total_batches * 12ULL;

    std::vector<std::uint8_t> dir_out;
    dir_out.reserve(by_cat.size() * 16);
    std::vector<std::uint8_t> batch_out;
    std::vector<std::uint8_t> index_dir_refs;
    index_dir_refs.reserve(by_cat.size() * 8);
    std::uint32_t max_spatial_dir_bytes = 0;

    const std::uint32_t first_cat_key = by_cat.begin()->first;
    const std::uint32_t last_cat_key = by_cat.rbegin()->first;

    for (const auto& [cat_key, keys] : by_cat) {
        const std::uint64_t dir_off = dirs_start + dir_out.size();
        require_u32(dir_off, "invertedDirOff");
        write_u32_le(index_dir_refs, cat_key);
        write_u32_le(index_dir_refs, static_cast<std::uint32_t>(dir_off));

        const std::size_t b_count = (keys.size() + kMaxInvertedBatchKeys - 1) / kMaxInvertedBatchKeys;
        const std::uint32_t dir_bytes = static_cast<std::uint32_t>(4u + b_count * 12u);
        max_spatial_dir_bytes = std::max(max_spatial_dir_bytes, dir_bytes);
        write_u32_le(dir_out, static_cast<std::uint32_t>(b_count));

        for (std::size_t b = 0; b < b_count; ++b) {
            const std::size_t s = b * kMaxInvertedBatchKeys;
            const std::size_t e = std::min(keys.size(), s + kMaxInvertedBatchKeys);
            const std::uint32_t min_sp = spatial_key_for_poi_key(keys[s], assigned_poi_keys, spatial_keys);
            const std::uint32_t max_sp = spatial_key_for_poi_key(keys[e - 1], assigned_poi_keys, spatial_keys);
            const std::uint64_t batch_off = batches_start + batch_out.size();
            require_u32(batch_off, "invertedBatchOff");

            write_u32_le(dir_out, min_sp);
            write_u32_le(dir_out, max_sp);
            write_u32_le(dir_out, static_cast<std::uint32_t>(batch_off));

            auto batch = build_compressed_batch(keys, s, e);
            batch_out.insert(batch_out.end(), batch.begin(), batch.end());
        }
    }

    std::vector<std::uint8_t> out;
    out.reserve(28 + index_dir_refs.size() + dir_out.size() + batch_out.size());
    write_u32_le(out, 1u);
    write_u32_le(out, max_spatial_dir_bytes);
    write_u32_le(out, 4095u);
    write_u32_le(out, first_cat_key);
    write_u32_le(out, last_cat_key);
    write_u32_le(out, static_cast<std::uint32_t>(page_off));
    write_u32_le(out, static_cast<std::uint32_t>(by_cat.size()));
    out.insert(out.end(), index_dir_refs.begin(), index_dir_refs.end());
    out.insert(out.end(), dir_out.begin(), dir_out.end());
    out.insert(out.end(), batch_out.begin(), batch_out.end());
    return out;
}

std::vector<std::uint32_t> build_master_pf_tmdb_to_file(
    const fs::path& out_path,
    const RegionProfile& profile,
    const std::string& fallback_country,
    const std::string& fallback_state,
    std::int32_t min_lat_micro,
    std::int32_t min_lon_micro,
    std::int32_t max_lat_micro,
    std::int32_t max_lon_micro,
    const std::vector<PoiInput>& raw_pois) {
    if (out_path.has_parent_path()) {
        fs::create_directories(out_path.parent_path());
    }

    struct IndexedPoi {
        std::size_t raw_idx;
        std::uint32_t spatial_key;
    };
    std::vector<IndexedPoi> pois(raw_pois.size());
    std::set<std::string> scope_set;
    for (std::size_t i = 0; i < raw_pois.size(); ++i) {
        const auto& p = raw_pois[i];
        pois[i] = {
            i,
            compute_hilbert_key_15(p.lat_micro, p.lon_micro, min_lat_micro, min_lon_micro, max_lat_micro, max_lon_micro)
        };
        scope_set.insert(p.scope);
    }
    if (scope_set.empty()) {
        scope_set.insert(normalize_scope(fallback_country, fallback_state, "", ""));
    }

    std::sort(pois.begin(), pois.end(), [&](const IndexedPoi& a, const IndexedPoi& b) {
        if (a.spatial_key != b.spatial_key) return a.spatial_key < b.spatial_key;
        const auto& pa = raw_pois[a.raw_idx];
        const auto& pb = raw_pois[b.raw_idx];
        if (pa.lat_micro != pb.lat_micro) return pa.lat_micro < pb.lat_micro;
        if (pa.lon_micro != pb.lon_micro) return pa.lon_micro < pb.lon_micro;
        return pa.input_idx < pb.input_idx;
    });

    const std::size_t n = pois.size();
    const std::size_t cell_count = n == 0 ? 0 : (n + kMaxPoisPerCell - 1) / kMaxPoisPerCell;

    std::vector<std::string> sorted_scopes(scope_set.begin(), scope_set.end());
    std::unordered_map<std::string, std::uint32_t> scope_id_by_name;
    for (std::size_t i = 0; i < sorted_scopes.size(); ++i) {
        scope_id_by_name.emplace(sorted_scopes[i], static_cast<std::uint32_t>(i));
    }
    const std::vector<std::uint8_t> scope_dict_bytes = build_scope_dictionary(sorted_scopes);

    std::vector<std::uint32_t> poi_key_by_input(n, 0);
    std::vector<std::uint32_t> poi_spatial_keys(n, 0);
    std::vector<std::uint32_t> assigned_poi_keys(n, 0);
    std::map<std::uint32_t, std::vector<std::uint32_t>> cat_to_poi_keys;
    std::map<std::uint32_t, std::vector<std::uint32_t>> instate_cat_to_poi_keys;
    std::set<int> cat_ids;
    cat_ids.insert(137);

    bool has_any_addr = false;
    bool has_any_road = false;

    for (std::size_t i = 0; i < n; ++i) {
        const auto& p = raw_pois[pois[i].raw_idx];
        const std::uint32_t cell_idx = static_cast<std::uint32_t>(i / kMaxPoisPerCell);
        const std::uint32_t slot_idx = static_cast<std::uint32_t>(i % kMaxPoisPerCell);
        const std::uint32_t assigned_key = (cell_idx << 12) | slot_idx;

        poi_key_by_input[p.input_idx] = assigned_key;
        poi_spatial_keys[i] = pois[i].spatial_key;
        assigned_poi_keys[i] = assigned_key;

        cat_ids.insert(p.category_id);
        cat_to_poi_keys[static_cast<std::uint32_t>(p.category_id)].push_back(assigned_key);
        const std::uint32_t scope_idx = scope_id_by_name.at(p.scope);
        const std::uint32_t scoped_cat_key = ((scope_idx + 1u) << 16) | (static_cast<std::uint32_t>(p.category_id) & 0xFFFFu);
        instate_cat_to_poi_keys[scoped_cat_key].push_back(assigned_key);

        if (!has_any_addr && !normalize_optional(p.address_text).empty()) has_any_addr = true;
        if (!has_any_road && !normalize_optional(p.entry_road_name).empty()) has_any_road = true;
    }

    PhraseCorpus name_corpus = build_phrase_corpus(
        n, [&](std::size_t i) -> const std::string& { return raw_pois[pois[i].raw_idx].name; }, "Default", false);
    PhraseCorpus addr_corpus;
    PhraseCorpus road_corpus;
    if (has_any_addr) {
        addr_corpus = build_phrase_corpus(
            n, [&](std::size_t i) -> const std::string& { return raw_pois[pois[i].raw_idx].address_text; }, "", true);
    }
    if (has_any_road) {
        road_corpus = build_phrase_corpus(
            n, [&](std::size_t i) -> const std::string& { return raw_pois[pois[i].raw_idx].entry_road_name; }, "", true);
    }

    std::vector<std::vector<std::uint8_t>> cat_syms;
    cat_syms.reserve(cat_ids.size());
    for (int cid : cat_ids) {
        std::vector<std::uint8_t> b(8, 0);
        put_u32_le(b.data(), static_cast<std::uint32_t>(cid));
        cat_syms.push_back(std::move(b));
    }
    BuiltBook cat_comp_book = build_prefix_book(cat_syms, 8);
    std::vector<std::uint8_t> cat_comp_dict_bytes;
    cat_comp_dict_bytes.reserve(2 + cat_comp_book.encoded_bytes.size());
    write_u16_le(cat_comp_dict_bytes, static_cast<std::uint16_t>(cat_comp_book.encoded_bytes.size()));
    cat_comp_dict_bytes.insert(cat_comp_dict_bytes.end(), cat_comp_book.encoded_bytes.begin(), cat_comp_book.encoded_bytes.end());

    struct DescMeta {
        std::vector<const char*> desc_names;
        std::vector<std::uint32_t> desc_versions;
        std::vector<const char*> short_names;
    };
    DescMeta meta;
    if (profile.tmdb_suffix == "eu") {
        meta.desc_names = {
            "Point", "Multi New Name", "EU Multi Language Admin Area", "Airport Abbr",
            "Brand Icon", "MutilPhoneNumber", "Parent ID", "Category Comp",
            "Actual Address", "Entry Road Name", "Michelin Data", "Instate Cat"
        };
        meta.desc_versions = {
            0x03000000u, 0x02010000u, 0x01000000u, 0x01000000u,
            0x01000000u, 0x01000000u, 0x02000000u, 0x01000000u,
            0x03010000u, 0x03010000u, 0x01000000u, 0x01010000u
        };
        meta.short_names = {
            "ShapePoint", "NewName", "AdminArea", "AirportAbbr",
            "BrandIcon", "PhoneNumber", "ParentID", "CategoryString",
            "ActualAddress", "AccessStreet", "MichelinData", "InstateCat"
        };
    } else if (profile.tmdb_suffix == "anz") {
        meta.desc_names = {
            "Point", "Multi New Name", "EU Multi Language Admin Area", "Airport Abbr",
            "Brand Icon", "MutilPhoneNumber", "Parent ID", "Category Comp",
            "Actual Address", "Entry Road Name", "Instate Cat"
        };
        meta.desc_versions = {
            0x03000000u, 0x02010000u, 0x01000000u, 0x01000000u,
            0x01000000u, 0x01000000u, 0x02000000u, 0x01000000u,
            0x03010000u, 0x03010000u, 0x01000000u
        };
        meta.short_names = {
            "ShapePoint", "NewName", "AdminArea", "AirportAbbr",
            "BrandIcon", "PhoneNumber", "ParentID", "CategoryString",
            "ActualAddress", "AccessStreet", "InstateCat"
        };
    } else {
        meta.desc_names = {
            "Point", "Multi New Name", "EU Multi Language Admin Area", "Airport Abbr",
            "Brand Icon", "DataVendor", "MutilPhoneNumber", "Category Comp",
            "Parent ID", "Actual Address", "Entry Road Name", "DynamicData",
            "Wide City Data", "Instate Cat"
        };
        meta.desc_versions = {
            0x03000000u, 0x02010000u, 0x01000000u, 0x01000000u,
            0x01000000u, 0x01000000u, 0x01000000u, 0x01000000u,
            0x02000000u, 0x03010000u, 0x03010000u, 0x01000000u,
            0x01000000u, 0x01000000u
        };
        meta.short_names = {
            "ShapePoint", "NewName", "AdminArea", "AirportAbbr",
            "BrandIcon", "DataVendor", "PhoneNumber", "CategoryString",
            "ParentID", "ActualAddress", "AccessStreet", "DynamicData",
            "WideCityData", "InstateCat"
        };
    }

    const int attr_count = static_cast<int>(meta.desc_names.size());
    const bool is_nauc = (profile.tmdb_suffix == "nauc");
    const int actual_addr_idx = is_nauc ? 9 : 8;
    const int entry_road_idx = is_nauc ? 10 : 9;
    const int instate_idx = is_nauc ? 13 : (profile.tmdb_suffix == "eu" ? 11 : 10);
    const int wide_city_idx = is_nauc ? 12 : -1;
    const std::uint16_t phone_mask_bit = is_nauc ? 0x0040u : 0x0020u;
    const std::uint16_t actual_addr_bit = static_cast<std::uint16_t>(1u << actual_addr_idx);
    const std::uint16_t entry_road_bit = static_cast<std::uint16_t>(1u << entry_road_idx);

    std::vector<std::uint16_t> bitmap_masks;
    std::unordered_map<std::uint16_t, std::uint8_t> selector_by_mask;
    auto register_mask = [&](std::uint16_t m) {
        if (selector_by_mask.find(m) == selector_by_mask.end()) {
            selector_by_mask.emplace(m, static_cast<std::uint8_t>(bitmap_masks.size()));
            bitmap_masks.push_back(m);
        }
    };
    register_mask(0x0087u);
    register_mask(static_cast<std::uint16_t>(0x0087u | phone_mask_bit));
    if (has_any_addr || has_any_road) {
        for (std::size_t i = 0; i < n; ++i) {
            const auto& p = raw_pois[pois[i].raw_idx];
            std::uint16_t m = 0x0087u;
            if (!p.phone_digits.empty()) m |= phone_mask_bit;
            if (has_any_addr && !normalize_optional(p.address_text).empty()) m |= actual_addr_bit;
            if (has_any_road && !normalize_optional(p.entry_road_name).empty()) m |= entry_road_bit;
            register_mask(m);
        }
    }

    const std::uint64_t bitmap_off = 89ULL;
    const std::uint64_t desc_prefix_off = bitmap_off + 5ULL + bitmap_masks.size() * 2ULL;
    const std::uint64_t names_prefix_off = desc_prefix_off + 1ULL + static_cast<std::uint64_t>(attr_count) * 44ULL;
    const std::uint64_t dict_area_start = names_prefix_off + 1ULL + static_cast<std::uint64_t>(attr_count) * 32ULL;

    const std::uint64_t multi_name_dict_off = dict_area_start;
    const std::uint64_t cat_comp_dict_off = multi_name_dict_off + name_corpus.dict_bytes.size();
    const std::uint64_t scope_dict_off = cat_comp_dict_off + cat_comp_dict_bytes.size();
    std::uint64_t cursor = scope_dict_off + scope_dict_bytes.size();
    std::uint64_t wide_city_dict_off = 0;
    if (wide_city_idx >= 0) {
        wide_city_dict_off = cursor;
        cursor += 2ULL;
    }
    std::uint64_t actual_addr_dict_off = 0;
    if (has_any_addr) {
        actual_addr_dict_off = cursor;
        cursor += addr_corpus.dict_bytes.size();
    }
    std::uint64_t entry_road_dict_off = 0;
    if (has_any_road) {
        entry_road_dict_off = cursor;
        cursor += road_corpus.dict_bytes.size();
    }
    const std::uint64_t bulk_start_off = cursor;

    std::fstream ch(out_path, std::ios::binary | std::ios::in | std::ios::out | std::ios::trunc);
    if (!ch.is_open()) {
        throw std::runtime_error("Failed to open master TMDB file: " + out_path.string());
    }

    std::vector<std::uint8_t> pre_hdr(static_cast<std::size_t>(bulk_start_off), 0);
    std::size_t ppos = static_cast<std::size_t>(dict_area_start);
    auto copy_into_pre = [&](const std::vector<std::uint8_t>& src) {
        std::memcpy(pre_hdr.data() + ppos, src.data(), src.size());
        ppos += src.size();
    };
    copy_into_pre(name_corpus.dict_bytes);
    copy_into_pre(cat_comp_dict_bytes);
    copy_into_pre(scope_dict_bytes);
    if (wide_city_idx >= 0) {
        ppos += 2u; // [0, 0]
    }
    if (has_any_addr) copy_into_pre(addr_corpus.dict_bytes);
    if (has_any_road) copy_into_pre(road_corpus.dict_bytes);
    ch.write(reinterpret_cast<const char*>(pre_hdr.data()), static_cast<std::streamsize>(pre_hdr.size()));

    struct SpatialCellSpec {
        std::uint32_t first_key;
        std::uint32_t next_key;
        std::uint32_t body_start;
        std::uint32_t body_end;
        std::vector<std::uint8_t> encoded_cell;
    };
    std::vector<SpatialCellSpec> cell_specs;
    cell_specs.reserve(cell_count);

    std::uint64_t current_offset = bulk_start_off;
    std::vector<std::uint8_t> io_chunk;
    io_chunk.reserve(kIoChunkBytes);
    std::vector<std::uint8_t> rec_buf;
    rec_buf.reserve(256);

    for (std::size_t c = 0; c < cell_count; ++c) {
        const std::size_t start_idx = c * kMaxPoisPerCell;
        const std::size_t end_idx = std::min(n, start_idx + kMaxPoisPerCell);
        const std::size_t count = end_idx - start_idx;
        const std::uint64_t cell_body_start = current_offset;
        std::vector<std::uint32_t> rec_abs_offsets(count);
        std::vector<std::uint32_t> rec_spatial_keys(count);

        for (std::size_t slot = 0; slot < count; ++slot) {
            const std::size_t idx = start_idx + slot;
            const auto& poi = raw_pois[pois[idx].raw_idx];
            require_u32(current_offset, "poiRecordOffset");
            rec_abs_offsets[slot] = static_cast<std::uint32_t>(current_offset);
            rec_spatial_keys[slot] = poi_spatial_keys[idx];

            const bool has_phone = !poi.phone_digits.empty();
            const bool has_addr = has_any_addr && !normalize_optional(poi.address_text).empty();
            const bool has_road = has_any_road && !normalize_optional(poi.entry_road_name).empty();
            std::uint16_t mask = 0x0087u;
            if (has_phone) mask |= phone_mask_bit;
            if (has_addr) mask |= actual_addr_bit;
            if (has_road) mask |= entry_road_bit;
            const std::uint8_t selector = selector_by_mask.at(mask);

            rec_buf.clear();
            rec_buf.push_back(selector);

            const auto [c_lon, c_lat] = hilbert_cell_corner_micro(
                poi_spatial_keys[idx], min_lat_micro, min_lon_micro, max_lat_micro, max_lon_micro);
            const std::int32_t d_lon2 = static_cast<std::int32_t>(std::llround(static_cast<double>(poi.lon_micro - c_lon) / 2.0));
            const std::int32_t d_lat2 = static_cast<std::int32_t>(std::llround(static_cast<double>(poi.lat_micro - c_lat) / 2.0));
            write_vlq_zigzag(rec_buf, d_lon2);
            write_vlq_zigzag(rec_buf, d_lat2);

            LsbBitWriter bits;
            write_phrase_stream_value(bits, name_corpus, poi.name, "Default", false);

            const std::size_t colon = poi.scope.find(':');
            const std::string poi_country = (colon != std::string::npos) ? poi.scope.substr(0, colon) : poi.scope;
            const std::string poi_state = (colon != std::string::npos) ? poi.scope.substr(colon + 1) : fallback_state;
            const std::string poi_city = normalize_optional(poi.city);
            bits.write_raw_aligned_bytes(encode_eu_admin_area(poi_country, poi_state, poi_city, profile.literal_lang));

            if (has_phone) {
                const auto bcd = encode_packed_bcd_phone(poi.phone_digits);
                const std::uint8_t hdr_p[2] = {1u, static_cast<std::uint8_t>(0x80u | (bcd.size() & 0x7Fu))};
                bits.write_raw_aligned_bytes(hdr_p, 2);
                bits.write_raw_aligned_bytes(bcd);
            }

            bits.align_to_byte_zero();
            bits.write_bits_lsb_u8(1u);
            std::uint8_t cat_key_raw[8] = {};
            put_u32_le(cat_key_raw, static_cast<std::uint32_t>(poi.category_id));
            const CodeEntry cat_code = cat_comp_book.lookup(cat_key_raw, 8);
            bits.write_prefix_code(cat_code.width, cat_code.code);

            if (has_addr) {
                write_phrase_stream_value(bits, addr_corpus, poi.address_text, "", true);
            }
            if (has_road) {
                write_phrase_stream_value(bits, road_corpus, poi.entry_road_name, "", true);
            }

            const std::vector<std::uint8_t> tail = bits.take_bytes();
            rec_buf.insert(rec_buf.end(), tail.begin(), tail.end());
            io_chunk.insert(io_chunk.end(), rec_buf.begin(), rec_buf.end());
            current_offset += rec_buf.size();
            if (io_chunk.size() >= kIoChunkBytes) {
                ch.write(reinterpret_cast<const char*>(io_chunk.data()), static_cast<std::streamsize>(io_chunk.size()));
                io_chunk.clear();
            }
        }

        const std::uint64_t cell_body_end = current_offset;
        require_u32(cell_body_end, "cellBodyEnd");
        const std::uint32_t first_key = rec_spatial_keys[0];
        const std::uint32_t next_key = (c + 1 < cell_count) ? poi_spatial_keys[end_idx] : 0xFFFFFFFEu;
        auto encoded_cell = build_spatial_cell(
            first_key, next_key,
            static_cast<std::uint32_t>(cell_body_start),
            static_cast<std::uint32_t>(cell_body_end),
            rec_spatial_keys, rec_abs_offsets);
        cell_specs.push_back({first_key, next_key, static_cast<std::uint32_t>(cell_body_start), static_cast<std::uint32_t>(cell_body_end), std::move(encoded_cell)});
    }
    if (!io_chunk.empty()) {
        ch.write(reinterpret_cast<const char*>(io_chunk.data()), static_cast<std::streamsize>(io_chunk.size()));
        io_chunk.clear();
    }

    const std::uint64_t trailing_spatial_off = current_offset;
    require_u32(trailing_spatial_off, "trailingSpatialOff");

    if (n == 0) {
        std::vector<std::uint8_t> empty_spatial;
        empty_spatial.reserve(50);
        empty_spatial.push_back(2u);
        write_u32_le(empty_spatial, static_cast<std::uint32_t>(min_lat_micro));
        write_u32_le(empty_spatial, static_cast<std::uint32_t>(min_lon_micro));
        write_u32_le(empty_spatial, static_cast<std::uint32_t>(max_lat_micro));
        write_u32_le(empty_spatial, static_cast<std::uint32_t>(max_lon_micro));
        write_u32_le(empty_spatial, 15u);
        write_u32_le(empty_spatial, 15u);
        write_u32_le(empty_spatial, 0u);
        write_u32_le(empty_spatial, static_cast<std::uint32_t>(trailing_spatial_off + 33ULL));
        empty_spatial.push_back(20u);
        write_u32_le(empty_spatial, 8192u);
        write_u32_le(empty_spatial, 0u);
        write_u32_le(empty_spatial, 0u);
        write_u32_le(empty_spatial, static_cast<std::uint32_t>(trailing_spatial_off + 50ULL));
        ch.write(reinterpret_cast<const char*>(empty_spatial.data()), static_cast<std::streamsize>(empty_spatial.size()));
        current_offset += empty_spatial.size();
    } else {
        const std::uint32_t row_count = static_cast<std::uint32_t>(cell_specs.size());
        const auto& last_cell = cell_specs.back().encoded_cell;
        std::uint32_t last_cell_count = 0;
        if (last_cell.size() >= 20) {
            std::memcpy(&last_cell_count, last_cell.data() + 16, 4);
        }
        const std::uint32_t terminal_slot_key = ((row_count - 1u) << 12) | (last_cell_count & 0xFFFu);
        const std::uint64_t dir_header_off = trailing_spatial_off + 33ULL;
        const std::uint64_t dir_rows_off = trailing_spatial_off + 50ULL;
        const std::uint64_t cells_start_off = dir_rows_off + row_count * 8ULL;

        std::vector<std::uint8_t> hdr_dir;
        hdr_dir.reserve(50 + row_count * 8u);
        hdr_dir.push_back(2u);
        write_u32_le(hdr_dir, static_cast<std::uint32_t>(min_lat_micro));
        write_u32_le(hdr_dir, static_cast<std::uint32_t>(min_lon_micro));
        write_u32_le(hdr_dir, static_cast<std::uint32_t>(max_lat_micro));
        write_u32_le(hdr_dir, static_cast<std::uint32_t>(max_lon_micro));
        write_u32_le(hdr_dir, 15u);
        write_u32_le(hdr_dir, 15u);
        write_u32_le(hdr_dir, 0u);
        write_u32_le(hdr_dir, static_cast<std::uint32_t>(dir_header_off));
        hdr_dir.push_back(20u);
        write_u32_le(hdr_dir, 8192u);
        write_u32_le(hdr_dir, terminal_slot_key);
        write_u32_le(hdr_dir, row_count);
        write_u32_le(hdr_dir, static_cast<std::uint32_t>(dir_rows_off));

        std::uint64_t cell_cursor = cells_start_off;
        for (const auto& spec : cell_specs) {
            require_u32(cell_cursor, "spatialCellOffset");
            write_u32_le(hdr_dir, spec.first_key);
            write_u32_le(hdr_dir, static_cast<std::uint32_t>(cell_cursor));
            cell_cursor += spec.encoded_cell.size();
        }
        ch.write(reinterpret_cast<const char*>(hdr_dir.data()), static_cast<std::streamsize>(hdr_dir.size()));

        for (const auto& spec : cell_specs) {
            io_chunk.insert(io_chunk.end(), spec.encoded_cell.begin(), spec.encoded_cell.end());
            if (io_chunk.size() >= kIoChunkBytes) {
                ch.write(reinterpret_cast<const char*>(io_chunk.data()), static_cast<std::streamsize>(io_chunk.size()));
                io_chunk.clear();
            }
        }
        if (!io_chunk.empty()) {
            ch.write(reinterpret_cast<const char*>(io_chunk.data()), static_cast<std::streamsize>(io_chunk.size()));
            io_chunk.clear();
        }
        current_offset = cell_cursor;
    }

    const std::uint64_t cat_inv_off = current_offset;
    require_u32(cat_inv_off, "catInvOff");
    const auto cat_inv_bytes = build_inverted_index(cat_inv_off, cat_to_poi_keys, assigned_poi_keys, poi_spatial_keys);
    ch.write(reinterpret_cast<const char*>(cat_inv_bytes.data()), static_cast<std::streamsize>(cat_inv_bytes.size()));
    current_offset += cat_inv_bytes.size();

    const std::uint64_t instate_inv_off = current_offset;
    require_u32(instate_inv_off, "instateInvOff");
    const auto instate_inv_bytes = build_inverted_index(instate_inv_off, instate_cat_to_poi_keys, assigned_poi_keys, poi_spatial_keys);
    ch.write(reinterpret_cast<const char*>(instate_inv_bytes.data()), static_cast<std::streamsize>(instate_inv_bytes.size()));
    current_offset += instate_inv_bytes.size();

    const std::uint64_t footer_off = current_offset;
    require_u32(footer_off, "footerOff");

    std::vector<std::uint8_t> hdr;
    hdr.reserve(static_cast<std::size_t>(dict_area_start));
    write_envelope_header(
        hdr, "PF",
        static_cast<std::uint32_t>(footer_off),
        min_lon_micro, min_lat_micro, max_lon_micro, max_lat_micro,
        static_cast<std::uint32_t>(trailing_spatial_off));

    hdr.push_back(static_cast<std::uint8_t>(attr_count));
    write_u32_le(hdr, static_cast<std::uint32_t>(bitmap_off));
    write_u32_le(hdr, static_cast<std::uint32_t>(desc_prefix_off));
    write_u32_le(hdr, static_cast<std::uint32_t>(names_prefix_off));

    write_u32_le(hdr, static_cast<std::uint32_t>(bitmap_masks.size()));
    hdr.push_back(2u);
    for (std::uint16_t m : bitmap_masks) write_u16_le(hdr, m);

    hdr.push_back(static_cast<std::uint8_t>(attr_count));
    for (int i = 0; i < attr_count; ++i) {
        std::uint32_t p1 = 0;
        if (i == 1) p1 = static_cast<std::uint32_t>(multi_name_dict_off);
        else if (i == 7) p1 = static_cast<std::uint32_t>(cat_comp_dict_off);
        else if (i == actual_addr_idx) p1 = static_cast<std::uint32_t>(actual_addr_dict_off);
        else if (i == entry_road_idx) p1 = static_cast<std::uint32_t>(entry_road_dict_off);
        else if (i == wide_city_idx) p1 = static_cast<std::uint32_t>(wide_city_dict_off);
        else if (i == instate_idx) p1 = static_cast<std::uint32_t>(scope_dict_off);

        std::uint32_t p2 = 0;
        if (i == 7) p2 = static_cast<std::uint32_t>(cat_inv_off);
        else if (i == instate_idx) p2 = static_cast<std::uint32_t>(instate_inv_off);
        write_section_desc(hdr, meta.desc_names[static_cast<std::size_t>(i)], meta.desc_versions[static_cast<std::size_t>(i)], p1, p2);
    }

    hdr.push_back(static_cast<std::uint8_t>(attr_count));
    for (const char* sn : meta.short_names) {
        write_fixed_str(hdr, sn, 32);
    }

    ch.seekp(0);
    ch.write(reinterpret_cast<const char*>(hdr.data()), static_cast<std::streamsize>(hdr.size()));
    ch.flush();
    ch.close();

    const auto md5 = hex_to_md5_bytes(md5_file_prefix_hex(out_path, footer_off));
    std::ofstream append_out(out_path, std::ios::binary | std::ios::app);
    append_out.write(reinterpret_cast<const char*>(md5.data()), 16);
    if (!append_out) {
        throw std::runtime_error("Failed to write MD5 footer to master TMDB");
    }

    return poi_key_by_input;
}

// ============================================================================
// PoiSpellerIndexBuilder (AutoTrieBlock + 8192B zlib paged archive)
// ============================================================================

struct SpellerPosting {
    std::vector<std::uint32_t> symbol_ids;
    std::uint32_t poi_key = 0;
    std::int32_t lon_micro = 0;
    std::int32_t lat_micro = 0;
};

void write_nearby_record(std::vector<std::uint8_t>& out, const SpellerPosting& p) {
    write_u32_le(out, p.poi_key);
    write_u32_le(out, static_cast<std::uint32_t>(p.lon_micro));
    write_u32_le(out, static_cast<std::uint32_t>(p.lat_micro));
    write_u32_le(out, 0u);
}

std::vector<std::uint8_t> build_flat_trie_block(const std::vector<SpellerPosting>& postings, bool is_nearby) {
    if (postings.empty()) return {};
    std::vector<std::uint8_t> out;
    out.push_back(0x00u);
    out.push_back(0x01u);

    const std::size_t count = postings.size();
    std::vector<std::uint8_t> lbl;
    for (std::size_t i = 0; i < count; ++i) {
        const auto& p = postings[i];
        lbl.clear();
        if (p.symbol_ids.empty()) {
            write_speller_vlq_u4(lbl, 1u);
        } else {
            for (std::uint32_t sym : p.symbol_ids) {
                write_speller_vlq_u4(lbl, sym);
            }
        }
        if (lbl.size() > 255u) lbl.resize(255u);
        out.push_back(static_cast<std::uint8_t>(lbl.size()));
        out.insert(out.end(), lbl.begin(), lbl.end());

        std::uint8_t flags = 0x90u;
        if (i == 0) flags |= 0x40u;
        if (i + 1 == count) flags |= 0x20u;
        out.push_back(flags);

        write_speller_vlq_u4(out, 1u);
        if (is_nearby) write_nearby_record(out, p);
        else write_u32_le(out, p.poi_key);
    }
    return out;
}

struct PrefixNode {
    std::vector<std::uint32_t> edge_symbols;
    std::vector<std::size_t> posting_indices;
    std::map<std::uint32_t, std::size_t> children;
};

void insert_radix(std::vector<PrefixNode>& arena, std::size_t root_idx, const std::vector<std::uint32_t>& syms, std::size_t p_idx) {
    std::size_t cur = root_idx;
    std::size_t pos = 0;
    while (pos < syms.size()) {
        auto it = arena[cur].children.find(syms[pos]);
        if (it == arena[cur].children.end()) {
            const std::size_t leaf_idx = arena.size();
            PrefixNode leaf;
            leaf.edge_symbols.assign(syms.begin() + static_cast<std::ptrdiff_t>(pos), syms.end());
            leaf.posting_indices.push_back(p_idx);
            arena.push_back(std::move(leaf));
            arena[cur].children.emplace(syms[pos], leaf_idx);
            return;
        }
        std::size_t child_idx = it->second;
        const std::size_t edge_len = arena[child_idx].edge_symbols.size();
        const std::size_t max_lcp = std::min(edge_len, syms.size() - pos);
        std::size_t lcp = 0;
        while (lcp < max_lcp && arena[child_idx].edge_symbols[lcp] == syms[pos + lcp]) {
            ++lcp;
        }
        if (lcp < edge_len) {
            const std::size_t split_idx = arena.size();
            PrefixNode split;
            split.edge_symbols.assign(
                arena[child_idx].edge_symbols.begin(),
                arena[child_idx].edge_symbols.begin() + static_cast<std::ptrdiff_t>(lcp));
            std::vector<std::uint32_t> rem(
                arena[child_idx].edge_symbols.begin() + static_cast<std::ptrdiff_t>(lcp),
                arena[child_idx].edge_symbols.end());
            arena[child_idx].edge_symbols = std::move(rem);
            split.children.emplace(arena[child_idx].edge_symbols[0], child_idx);
            const std::uint32_t first_sym = split.edge_symbols[0];
            arena.push_back(std::move(split));
            arena[cur].children[first_sym] = split_idx;
            child_idx = split_idx;
        }
        pos += lcp;
        if (pos == syms.size()) {
            arena[child_idx].posting_indices.push_back(p_idx);
            return;
        }
        cur = child_idx;
    }
}

void split_oversized_labels(std::vector<PrefixNode>& arena, std::size_t root_idx) {
    std::vector<std::size_t> stack;
    for (const auto& [sym, cidx] : arena[root_idx].children) {
        (void)sym;
        stack.push_back(cidx);
    }
    while (!stack.empty()) {
        const std::size_t nidx = stack.back();
        stack.pop_back();
        const auto& syms = arena[nidx].edge_symbols;
        int total_bytes = 0;
        std::size_t split_pos = syms.size();
        for (std::size_t i = 0; i < syms.size(); ++i) {
            const int w = speller_vlq_len(syms[i]);
            if (total_bytes + w > 255) {
                split_pos = i;
                break;
            }
            total_bytes += w;
        }
        if (split_pos < syms.size()) {
            const std::size_t tail_idx = arena.size();
            PrefixNode tail;
            tail.edge_symbols.assign(syms.begin() + static_cast<std::ptrdiff_t>(split_pos), syms.end());
            tail.posting_indices = std::move(arena[nidx].posting_indices);
            tail.children = std::move(arena[nidx].children);
            const std::uint32_t tail_first = tail.edge_symbols[0];
            arena.push_back(std::move(tail));

            arena[nidx].edge_symbols.resize(split_pos);
            arena[nidx].posting_indices.clear();
            arena[nidx].children.clear();
            arena[nidx].children.emplace(tail_first, tail_idx);
            stack.push_back(tail_idx);
        } else {
            for (const auto& [sym, cidx] : arena[nidx].children) {
                (void)sym;
                stack.push_back(cidx);
            }
        }
    }
}

std::uint64_t write_prefix_trie_block(
    std::ostream& out,
    const std::vector<SpellerPosting>& postings,
    bool is_nearby) {
    if (postings.empty()) return 0ULL;

    std::vector<PrefixNode> arena;
    arena.reserve(postings.size() * 2);
    arena.emplace_back(); // root = 0
    for (std::size_t i = 0; i < postings.size(); ++i) {
        const auto& raw = postings[i].symbol_ids;
        if (raw.empty()) {
            insert_radix(arena, 0, {1u}, i);
        } else {
            insert_radix(arena, 0, raw, i);
        }
    }
    split_oversized_labels(arena, 0);

    struct Frame {
        std::size_t node_idx;
        bool is_first_child;
        bool is_last_sibling;
    };
    std::vector<Frame> stack;
    {
        std::vector<std::size_t> kids;
        kids.reserve(arena[0].children.size());
        for (const auto& [s, c] : arena[0].children) {
            (void)s;
            kids.push_back(c);
        }
        for (std::size_t i = kids.size(); i > 0; --i) {
            stack.push_back({kids[i - 1], i == 1, i == kids.size()});
        }
    }

    const std::uint8_t root_hdr[2] = {0x00u, 0x01u};
    out.write(reinterpret_cast<const char*>(root_hdr), 2);
    std::uint64_t bytes_written = 2ULL;

    std::vector<std::uint8_t> node_buf;
    node_buf.reserve(512);
    std::vector<std::uint8_t> lbl_buf;
    lbl_buf.reserve(256);

    while (!stack.empty()) {
        const Frame f = stack.back();
        stack.pop_back();
        const PrefixNode& node = arena[f.node_idx];

        lbl_buf.clear();
        for (std::uint32_t sym : node.edge_symbols) {
            write_speller_vlq_u4(lbl_buf, sym);
        }

        node_buf.clear();
        node_buf.push_back(static_cast<std::uint8_t>(lbl_buf.size()));
        node_buf.insert(node_buf.end(), lbl_buf.begin(), lbl_buf.end());

        std::uint8_t flags = 0u;
        if (node.children.empty()) flags |= 0x80u;
        if (f.is_first_child) flags |= 0x40u;
        if (f.is_last_sibling) flags |= 0x20u;
        if (!node.posting_indices.empty()) flags |= 0x10u;
        node_buf.push_back(flags);

        if (!node.posting_indices.empty()) {
            write_speller_vlq_u4(node_buf, static_cast<std::uint32_t>(node.posting_indices.size()));
            for (std::size_t pidx : node.posting_indices) {
                if (is_nearby) write_nearby_record(node_buf, postings[pidx]);
                else write_u32_le(node_buf, postings[pidx].poi_key);
            }
        }

        out.write(reinterpret_cast<const char*>(node_buf.data()), static_cast<std::streamsize>(node_buf.size()));
        bytes_written += node_buf.size();

        if (!node.children.empty()) {
            std::vector<std::size_t> kids;
            kids.reserve(node.children.size());
            for (const auto& [s, c] : node.children) {
                (void)s;
                kids.push_back(c);
            }
            for (std::size_t i = kids.size(); i > 0; --i) {
                stack.push_back({kids[i - 1], i == 1, i == kids.size()});
            }
        }
    }
    return bytes_written;
}

std::uint64_t write_auto_trie_block(
    std::ostream& out,
    const std::vector<SpellerPosting>& postings,
    bool is_nearby) {
    if (postings.empty()) return 0ULL;
    if (postings.size() > kPrefixTrieThreshold) {
        return write_prefix_trie_block(out, postings, is_nearby);
    }
    const auto block = build_flat_trie_block(postings, is_nearby);
    out.write(reinterpret_cast<const char*>(block.data()), static_cast<std::streamsize>(block.size()));
    return block.size();
}

void package_paged_archive_to_file(
    std::string_view entry_name,
    const fs::path& logical_file,
    const fs::path& out_index_file) {
    if (out_index_file.has_parent_path()) {
        fs::create_directories(out_index_file.parent_path());
    }
    const std::uint64_t stream_len = fs::file_size(logical_file);
    require_u32(stream_len, "logicalStreamLength");
    const std::uint64_t effective_len = std::max<std::uint64_t>(1ULL, stream_len);
    const std::uint32_t page_count = static_cast<std::uint32_t>((effective_len + kSpellerPageSize - 1ULL) / kSpellerPageSize);
    const std::uint64_t pages_start_abs = 20ULL + (static_cast<std::uint64_t>(page_count) + 1ULL) * 4ULL;
    require_u32(pages_start_abs, "pagesStartAbs");

    std::ifstream in(logical_file, std::ios::binary);
    if (!in.is_open()) {
        throw std::runtime_error("Failed to open temp logical speller stream");
    }
    std::fstream out(out_index_file, std::ios::binary | std::ios::in | std::ios::out | std::ios::trunc);
    if (!out.is_open()) {
        throw std::runtime_error("Failed to open output speller index: " + out_index_file.string());
    }

    std::vector<std::uint8_t> hdr_placeholder(static_cast<std::size_t>(pages_start_abs), 0);
    out.write(reinterpret_cast<const char*>(hdr_placeholder.data()), static_cast<std::streamsize>(hdr_placeholder.size()));

    std::vector<std::uint32_t> raw_offsets(page_count + 1u, 0u);
    std::vector<std::uint8_t> plain(kSpellerPageSize, 0u);
    std::uint64_t cur_rel = pages_start_abs - 8ULL;

    for (std::uint32_t p = 0; p < page_count; ++p) {
        raw_offsets[p] = static_cast<std::uint32_t>(cur_rel);
        std::fill(plain.begin(), plain.end(), 0u);
        in.read(reinterpret_cast<char*>(plain.data()), kSpellerPageSize);
        const std::vector<std::uint8_t> compressed = zlib_compress(plain.data(), plain.size(), 6);
        out.write(reinterpret_cast<const char*>(compressed.data()), static_cast<std::streamsize>(compressed.size()));
        cur_rel += compressed.size();
        require_u32(cur_rel + 8ULL, "compressedPageEnd");
    }
    raw_offsets[page_count] = static_cast<std::uint32_t>(cur_rel);

    const std::uint64_t directory_offset = cur_rel + 8ULL;
    const std::uint64_t total_before_md5 = directory_offset + 16ULL + entry_name.size() + 1ULL;
    require_u32(total_before_md5 + 16ULL, "archiveTotalSize");

    std::vector<std::uint8_t> dir;
    dir.reserve(16 + entry_name.size() + 1);
    write_u32_le(dir, 1u);
    write_u32_le(dir, static_cast<std::uint32_t>(stream_len));
    write_u32_le(dir, 0u);
    write_u32_le(dir, static_cast<std::uint32_t>(directory_offset + 16ULL));
    write_strz(dir, entry_name);
    out.write(reinterpret_cast<const char*>(dir.data()), static_cast<std::streamsize>(dir.size()));

    std::vector<std::uint8_t> hdr;
    hdr.reserve(static_cast<std::size_t>(pages_start_abs));
    write_u32_le(hdr, kSpellerMagic);
    write_u32_le(hdr, static_cast<std::uint32_t>(directory_offset));
    write_u32_le(hdr, static_cast<std::uint32_t>(stream_len));
    write_u32_le(hdr, kSpellerPageSize);
    write_u32_le(hdr, page_count);
    for (std::uint32_t off : raw_offsets) write_u32_le(hdr, off);
    out.seekp(0);
    out.write(reinterpret_cast<const char*>(hdr.data()), static_cast<std::streamsize>(hdr.size()));
    out.flush();
    out.close();

    const auto md5 = hex_to_md5_bytes(md5_file_prefix_hex(out_index_file, total_before_md5));
    std::ofstream append_out(out_index_file, std::ios::binary | std::ios::app);
    append_out.write(reinterpret_cast<const char*>(md5.data()), 16);
    if (!append_out) {
        throw std::runtime_error("Failed to write MD5 footer to speller index");
    }
}

void build_instate_speller_to_file(
    std::string_view entry_name,
    const std::map<std::string, std::map<std::string, std::map<std::string, std::map<int, std::vector<SpellerPosting>>>>>& grouped,
    const fs::path& out_index_file) {
    std::size_t country_count = grouped.size();
    std::size_t total_lang_rows = 0;
    std::size_t total_state_rows = 0;
    std::size_t total_cat_rows = 0;

    struct StateEntry {
        std::string state_code;
        const std::map<int, std::vector<SpellerPosting>>* cats;
    };
    std::vector<StateEntry> flat_states;
    for (const auto& [country, lang_map] : grouped) {
        (void)country;
        total_lang_rows += lang_map.size();
        for (const auto& [lang, st_map] : lang_map) {
            (void)lang;
            total_state_rows += st_map.size();
            for (const auto& [st, cat_map] : st_map) {
                flat_states.push_back({st, &cat_map});
                total_cat_rows += std::max<std::size_t>(1, cat_map.size());
            }
        }
    }

    const std::uint64_t dir_body_size = 4ULL + country_count * 8ULL + total_lang_rows * 8ULL + total_state_rows * 72ULL;
    const std::uint64_t header_size = 4ULL + dir_body_size;
    const std::uint64_t cat_tables_start = header_size;
    const std::uint64_t cat_tables_bytes = total_cat_rows * 12ULL;
    const std::uint64_t tries_start = cat_tables_start + cat_tables_bytes;
    require_u32(tries_start, "instateTriesStart");

    const fs::path tmp_logical = out_index_file.string() + ".logical.tmp";
    const fs::path tmp_tries = out_index_file.string() + ".tries.tmp";

    try {
        std::vector<std::uint8_t> dir;
        dir.reserve(static_cast<std::size_t>(header_size));
        write_u32_le(dir, static_cast<std::uint32_t>(dir_body_size));
        write_u32_le(dir, static_cast<std::uint32_t>(country_count));
        for (const auto& [country, lang_map] : grouped) {
            write_fixed_str(dir, country, 4);
            write_u32_le(dir, static_cast<std::uint32_t>(lang_map.size()));
        }
        for (const auto& [country, lang_map] : grouped) {
            (void)country;
            for (const auto& [lang, st_map] : lang_map) {
                write_fixed_str(dir, lang, 4);
                write_u32_le(dir, static_cast<std::uint32_t>(st_map.size()));
            }
        }

        std::vector<std::uint8_t> cat_tables;
        cat_tables.reserve(static_cast<std::size_t>(cat_tables_bytes));
        std::uint64_t cat_cursor = cat_tables_start;
        std::uint64_t trie_cursor = tries_start;

        {
            std::ofstream trie_out(tmp_tries, std::ios::binary | std::ios::trunc);
            if (!trie_out.is_open()) {
                throw std::runtime_error("Failed to open temp instate tries file");
            }
            for (const auto& se : flat_states) {
                const std::size_t cat_count = std::max<std::size_t>(1, se.cats->size());
                const std::uint32_t table_len = static_cast<std::uint32_t>(cat_count * 12u);
                std::string st_trunc = se.state_code.substr(0, std::min<std::size_t>(63, se.state_code.size()));
                write_fixed_str(dir, st_trunc, 64);
                require_u32(cat_cursor, "stateCatTableOffset");
                write_u32_le(dir, static_cast<std::uint32_t>(cat_cursor));
                write_u32_le(dir, table_len);
                cat_cursor += table_len;

                if (se.cats->empty()) {
                    write_u32_le(cat_tables, 137u);
                    write_u32_le(cat_tables, 0u);
                    write_u32_le(cat_tables, 0u);
                } else {
                    for (const auto& [cid, posts] : *se.cats) {
                        const std::uint64_t len = write_auto_trie_block(trie_out, posts, false);
                        const std::uint64_t off = (len == 0ULL) ? 0ULL : trie_cursor;
                        require_u32(off + len, "categoryPostingEnd");
                        write_u32_le(cat_tables, static_cast<std::uint32_t>(cid));
                        write_u32_le(cat_tables, static_cast<std::uint32_t>(off));
                        write_u32_le(cat_tables, static_cast<std::uint32_t>(len));
                        trie_cursor += len;
                    }
                }
            }
        }

        {
            std::ofstream logical_out(tmp_logical, std::ios::binary | std::ios::trunc);
            logical_out.write(reinterpret_cast<const char*>(dir.data()), static_cast<std::streamsize>(dir.size()));
            logical_out.write(reinterpret_cast<const char*>(cat_tables.data()), static_cast<std::streamsize>(cat_tables.size()));
            std::ifstream trie_in(tmp_tries, std::ios::binary);
            logical_out << trie_in.rdbuf();
        }

        package_paged_archive_to_file(entry_name, tmp_logical, out_index_file);
    } catch (...) {
        fs::remove(tmp_logical);
        fs::remove(tmp_tries);
        throw;
    }
    fs::remove(tmp_logical);
    fs::remove(tmp_tries);
}

struct NearbySpan {
    std::uint32_t offset = 0;
    std::uint32_t length = 0;
};

struct NearbyBuildResult {
    std::vector<NearbyCellSpan> root_cells;
    std::map<int, std::vector<NearbyCellSpan>> category_cells;
};

NearbyBuildResult build_nearby_speller_to_file(
    std::string_view entry_name,
    const fs::path& out_index_file,
    const std::vector<SpellerPosting>& all_postings,
    const std::map<int, std::vector<std::uint32_t>>& by_category,
    std::int32_t min_lat_micro,
    std::int32_t min_lon_micro,
    std::int32_t max_lat_micro,
    std::int32_t max_lon_micro) {
    const fs::path tmp_logical = out_index_file.string() + ".logical.tmp";
    NearbyBuildResult res;
    try {
        std::uint64_t cursor = 64ULL;
        {
            std::ofstream out(tmp_logical, std::ios::binary | std::ios::trunc);
            std::vector<std::uint8_t> ver_hdr(64, 0);
            const std::string tag = "20250101001";
            std::memcpy(ver_hdr.data(), tag.data(), tag.size());
            out.write(reinterpret_cast<const char*>(ver_hdr.data()), 64);

            auto write_spatial_postings_range = [&](std::size_t count, auto&& get_posting) -> std::vector<NearbyCellSpan> {
                constexpr std::size_t kGridSplitThreshold = 4096;
                constexpr int kGridN = 8;
                const std::int32_t mid_lat = min_lat_micro + (max_lat_micro - min_lat_micro) / 2;
                const std::int32_t mid_lon = min_lon_micro + (max_lon_micro - min_lon_micro) / 2;
                if (count <= kGridSplitThreshold || max_lat_micro <= min_lat_micro || max_lon_micro <= min_lon_micro) {
                    std::vector<SpellerPosting> flat;
                    flat.reserve(count);
                    for (std::size_t i = 0; i < count; ++i) {
                        flat.push_back(get_posting(i));
                    }
                    require_u32(cursor, "nearbyBlockOffset");
                    const std::uint64_t blen = write_auto_trie_block(out, flat, true);
                    require_u32(cursor + blen, "nearbyBlockEnd");
                    NearbyCellSpan sp{mid_lat, mid_lon, static_cast<std::uint32_t>(cursor), static_cast<std::uint32_t>(blen)};
                    cursor += blen;
                    return {sp};
                }
                std::vector<std::vector<std::uint32_t>> bucket_idxs(kGridN * kGridN);
                const std::int64_t lat_span = std::max<std::int64_t>(1, static_cast<std::int64_t>(max_lat_micro) - min_lat_micro);
                const std::int64_t lon_span = std::max<std::int64_t>(1, static_cast<std::int64_t>(max_lon_micro) - min_lon_micro);
                for (std::size_t i = 0; i < count; ++i) {
                    const auto& p = get_posting(i);
                    int gy = static_cast<int>((static_cast<std::int64_t>(p.lat_micro) - min_lat_micro) * kGridN / lat_span);
                    int gx = static_cast<int>((static_cast<std::int64_t>(p.lon_micro) - min_lon_micro) * kGridN / lon_span);
                    gy = std::clamp(gy, 0, kGridN - 1);
                    gx = std::clamp(gx, 0, kGridN - 1);
                    bucket_idxs[static_cast<std::size_t>(gy * kGridN + gx)].push_back(static_cast<std::uint32_t>(i));
                }
                std::vector<NearbyCellSpan> cells;
                std::vector<SpellerPosting> cell_posts;
                for (int gy = 0; gy < kGridN; ++gy) {
                    for (int gx = 0; gx < kGridN; ++gx) {
                        auto& b = bucket_idxs[static_cast<std::size_t>(gy * kGridN + gx)];
                        if (b.empty()) continue;
                        cell_posts.clear();
                        cell_posts.reserve(b.size());
                        for (std::uint32_t local_i : b) {
                            cell_posts.push_back(get_posting(local_i));
                        }
                        std::vector<std::uint32_t>().swap(b);
                        require_u32(cursor, "nearbyCellOffset");
                        const std::uint64_t blen = write_auto_trie_block(out, cell_posts, true);
                        require_u32(cursor + blen, "nearbyCellEnd");
                        const std::int32_t clat = min_lat_micro + static_cast<std::int32_t>(lat_span * (2 * gy + 1) / (2 * kGridN));
                        const std::int32_t clon = min_lon_micro + static_cast<std::int32_t>(lon_span * (2 * gx + 1) / (2 * kGridN));
                        cells.push_back({clat, clon, static_cast<std::uint32_t>(cursor), static_cast<std::uint32_t>(blen)});
                        cursor += blen;
                    }
                }
                return cells;
            };

            res.root_cells = write_spatial_postings_range(
                all_postings.size(),
                [&](std::size_t i) -> const SpellerPosting& { return all_postings[i]; });

            // Shared empty trie block for categories with 0 POIs
            require_u32(cursor, "nearbyEmptyOffset");
            const std::uint64_t empty_len = write_auto_trie_block(out, {}, true);
            require_u32(cursor + empty_len, "nearbyEmptyEnd");
            const std::int32_t mid_lat = min_lat_micro + (max_lat_micro - min_lat_micro) / 2;
            const std::int32_t mid_lon = min_lon_micro + (max_lon_micro - min_lon_micro) / 2;
            const NearbyCellSpan empty_span{mid_lat, mid_lon, static_cast<std::uint32_t>(cursor), static_cast<std::uint32_t>(empty_len)};
            cursor += empty_len;

            for (const auto& [cid, idxs] : by_category) {
                if (idxs.empty()) {
                    res.category_cells.emplace(cid, std::vector<NearbyCellSpan>{empty_span});
                } else {
                    res.category_cells.emplace(
                        cid,
                        write_spatial_postings_range(
                            idxs.size(),
                            [&](std::size_t i) -> const SpellerPosting& { return all_postings[idxs[i]]; }));
                }
            }
        }
        package_paged_archive_to_file(entry_name, tmp_logical, out_index_file);
    } catch (...) {
        fs::remove(tmp_logical);
        throw;
    }
    fs::remove(tmp_logical);
    return res;
}

void build_phone_speller_to_file(
    std::string_view entry_name,
    const fs::path& out_index_file,
    const std::vector<SpellerPosting>& postings) {
    const fs::path tmp_body = out_index_file.string() + ".body.tmp";
    const fs::path tmp_full = out_index_file.string() + ".full.tmp";
    try {
        std::uint64_t root_len = 0;
        {
            std::ofstream body_out(tmp_body, std::ios::binary | std::ios::trunc);
            root_len = write_auto_trie_block(body_out, postings, false);
        }
        require_u32(72ULL + root_len, "phoneRootEnd");
        {
            std::vector<std::uint8_t> hdr(72, 0);
            const std::string tag = "2025010101";
            const std::string label = "Phone Number Version";
            std::memcpy(hdr.data(), tag.data(), tag.size());
            std::memcpy(hdr.data() + 10, label.data(), label.size());
            put_u32_le(hdr.data() + 60, 1u);
            put_u32_le(hdr.data() + 64, 72u);
            put_u32_le(hdr.data() + 68, static_cast<std::uint32_t>(root_len));

            std::ofstream full_out(tmp_full, std::ios::binary | std::ios::trunc);
            full_out.write(reinterpret_cast<const char*>(hdr.data()), 72);
            std::ifstream body_in(tmp_body, std::ios::binary);
            full_out << body_in.rdbuf();
        }
        package_paged_archive_to_file(entry_name, tmp_full, out_index_file);
    } catch (...) {
        fs::remove(tmp_body);
        fs::remove(tmp_full);
        throw;
    }
    fs::remove(tmp_body);
    fs::remove(tmp_full);
}

} // namespace

// ============================================================================
// PoiCompiler::compile
// ============================================================================

PoiCompiler::Summary PoiCompiler::compile(
    const OsmReader::Result& osm_data,
    const std::string& tmdb_dir_str,
    const RegionProfile& profile,
    const CompileConfig& cfg) {
    const fs::path tmdb_dir(tmdb_dir_str);
    fs::create_directories(tmdb_dir);
    write_tmdb_config_stubs(tmdb_dir, profile);

    const std::string fallback_country = trim_ascii(cfg.default_country).empty()
        ? profile.default_country_iso
        : trim_ascii(cfg.default_country);
    const std::string fallback_state = trim_ascii(cfg.default_state).empty()
        ? "NA"
        : trim_ascii(cfg.default_state);
    const std::string fallback_city = trim_ascii(cfg.default_city);

    std::int32_t min_lat_e5 = osm_data.summary.min_lat_e5;
    std::int32_t min_lon_e5 = osm_data.summary.min_lon_e5;
    std::int32_t max_lat_e5 = osm_data.summary.max_lat_e5;
    std::int32_t max_lon_e5 = osm_data.summary.max_lon_e5;
    if (min_lat_e5 > max_lat_e5 || min_lon_e5 > max_lon_e5) {
        min_lat_e5 = min_lon_e5 = max_lat_e5 = max_lon_e5 = 0;
    }
    const std::int32_t s_micro = min_lat_e5 * 10;
    const std::int32_t w_micro = min_lon_e5 * 10;
    const std::int32_t n_micro = max_lat_e5 * 10;
    const std::int32_t e_micro = max_lon_e5 * 10;

    std::vector<PoiInput> master_inputs;
    std::vector<PoiRecord> bucket_pois;
    for (int b = 0; b < osm_data.summary.num_buckets; ++b) {
        bucket_pois.clear();
        const std::string bpath = osm_data.poi_bucket_path(b);
        if (bpath.empty() || !fs::exists(bpath)) continue;
        if (!TileSpillReader::read_pois(bpath, bucket_pois)) continue;
        for (const auto& p : bucket_pois) {
            const std::size_t idx = master_inputs.size();
            std::string clean_name = trim_ascii(p.name);
            if (clean_name.empty()) {
                clean_name = "POI " + std::to_string(idx + 1);
            }
            const int cat_id = classify_osm_poi(p.category_key, p.category_val);
            const std::string scope = normalize_scope(fallback_country, fallback_state, p.country, p.state);

            std::string city = trim_ascii(p.city);
            if (city.empty()) {
                city = trim_ascii(osm_data.admin_index.lookup_city(p.lat_e5, p.lon_e5));
            }
            if (city.empty()) {
                city = fallback_city;
            }

            const std::string house_num = trim_ascii(p.house_number);
            const std::string street = trim_ascii(p.street);
            std::string addr_text;
            if (!house_num.empty() && !street.empty()) {
                addr_text = house_num + " " + street;
            } else {
                addr_text = street;
            }

            master_inputs.push_back({
                idx,
                p.lat_e5 * 10,
                p.lon_e5 * 10,
                cat_id,
                std::move(clean_name),
                trim_ascii(p.phone),
                scope,
                std::move(addr_text),
                street,
                std::move(city)
            });
        }
    }

    const std::uint32_t poi_count = static_cast<std::uint32_t>(master_inputs.size());
    BuiltDict dict = build_poi_dict_from(master_inputs);
    write_bytes_to_file(tmdb_dir / profile.poi_dict_filename(), dict.bytes);
    write_bytes_to_file(tmdb_dir / profile.category_tree_filename(), build_category_tree(profile));

    const fs::path master_path = tmdb_dir / profile.master_tmdb_filename();
    std::vector<std::uint32_t> assigned_keys = build_master_pf_tmdb_to_file(
        master_path, profile, fallback_country, fallback_state,
        s_micro, w_micro, n_micro, e_micro, master_inputs);

    for (auto& inp : master_inputs) {
        std::string().swap(inp.address_text);
        std::string().swap(inp.entry_road_name);
        std::string().swap(inp.city);
    }

    const std::string instate_entry = profile.instate_speller_filename();
    const std::string nearby_entry = profile.nearby_speller_filename();
    const std::string phone_entry = profile.phone_speller_filename();
    const fs::path postings_tmp_path = tmdb_dir / "poi_postings_tmp.bin";

    struct TmpPostingsHeader {
        std::int32_t category_id;
        std::uint32_t assigned_key;
        std::int32_t lon_micro;
        std::int32_t lat_micro;
        std::uint32_t scope_len;
        std::uint32_t name_len;
        std::uint32_t phone_len;
    };

    if (poi_count > 0) {
        std::ofstream spill_out(postings_tmp_path, std::ios::binary | std::ios::trunc);
        if (!spill_out) {
            throw std::runtime_error("Failed to open temp POI postings spill file: " + postings_tmp_path.string());
        }
        std::vector<char> io_buf(kIoChunkBytes);
        spill_out.rdbuf()->pubsetbuf(io_buf.data(), static_cast<std::streamsize>(io_buf.size()));

        for (std::size_t i = 0; i < poi_count; ++i) {
            const auto& input = master_inputs[i];
            const TmpPostingsHeader hdr{
                input.category_id,
                assigned_keys[i],
                input.lon_micro,
                input.lat_micro,
                static_cast<std::uint32_t>(input.scope.size()),
                static_cast<std::uint32_t>(input.name.size()),
                static_cast<std::uint32_t>(input.phone_digits.size())
            };
            spill_out.write(reinterpret_cast<const char*>(&hdr), sizeof(hdr));
            if (hdr.scope_len > 0) {
                spill_out.write(input.scope.data(), hdr.scope_len);
            }
            if (hdr.name_len > 0) {
                spill_out.write(input.name.data(), hdr.name_len);
            }
            if (hdr.phone_len > 0) {
                spill_out.write(input.phone_digits.data(), hdr.phone_len);
            }
        }
        spill_out.flush();
        if (!spill_out) {
            throw std::runtime_error("Failed writing temp POI postings spill file: " + postings_tmp_path.string());
        }
    }
    std::vector<PoiInput>().swap(master_inputs);
    std::vector<std::uint32_t>().swap(assigned_keys);
#if defined(__GLIBC__)
    malloc_trim(0);
#endif

    // 1. In-state speller
    if (poi_count == 0) {
        std::map<std::string, std::map<std::string, std::map<std::string, std::map<int, std::vector<SpellerPosting>>>>> empty_grouped;
        const std::string empty_scope = normalize_scope(fallback_country, fallback_state, "", "");
        const std::size_t colon = empty_scope.find(':');
        const std::string c_part = (colon != std::string::npos) ? empty_scope.substr(0, colon) : empty_scope;
        const std::string s_part = (colon != std::string::npos) ? empty_scope.substr(colon + 1) : "NA";
        empty_grouped[c_part][profile.literal_lang][s_part] = {};
        build_instate_speller_to_file(instate_entry, empty_grouped, tmdb_dir / instate_entry);
    } else {
        std::map<std::string, std::map<std::string, std::map<std::string, std::map<int, std::vector<SpellerPosting>>>>> grouped;
        {
            std::ifstream spill_in(postings_tmp_path, std::ios::binary);
            if (!spill_in) {
                throw std::runtime_error("Failed to open temp POI postings spill file for instate: " + postings_tmp_path.string());
            }
            std::vector<char> io_buf(kIoChunkBytes);
            spill_in.rdbuf()->pubsetbuf(io_buf.data(), static_cast<std::streamsize>(io_buf.size()));

            std::string scratch_scope;
            std::string scratch_name;
            std::string scratch_phone;
            for (std::size_t i = 0; i < poi_count; ++i) {
                TmpPostingsHeader hdr{};
                if (!spill_in.read(reinterpret_cast<char*>(&hdr), sizeof(hdr))) {
                    throw std::runtime_error("Unexpected EOF reading temp POI postings spill file (instate)");
                }
                scratch_scope.resize(hdr.scope_len);
                if (hdr.scope_len > 0 && !spill_in.read(scratch_scope.data(), hdr.scope_len)) {
                    throw std::runtime_error("Unexpected EOF reading scope from temp POI postings spill file");
                }
                scratch_name.resize(hdr.name_len);
                if (hdr.name_len > 0 && !spill_in.read(scratch_name.data(), hdr.name_len)) {
                    throw std::runtime_error("Unexpected EOF reading name from temp POI postings spill file");
                }
                scratch_phone.resize(hdr.phone_len);
                if (hdr.phone_len > 0 && !spill_in.read(scratch_phone.data(), hdr.phone_len)) {
                    throw std::runtime_error("Unexpected EOF reading phone from temp POI postings spill file");
                }

                const std::size_t colon = scratch_scope.find(':');
                const std::string c_part = (colon != std::string::npos) ? scratch_scope.substr(0, colon) : scratch_scope;
                const std::string s_part = (colon != std::string::npos) ? scratch_scope.substr(colon + 1) : "NA";
                grouped[c_part][profile.literal_lang][s_part][hdr.category_id].push_back({
                    encode_upper_compact(dict.sym_by_cp, scratch_name),
                    hdr.assigned_key,
                    hdr.lon_micro,
                    hdr.lat_micro
                });
            }
        }
        build_instate_speller_to_file(instate_entry, grouped, tmdb_dir / instate_entry);
    }
#if defined(__GLIBC__)
    malloc_trim(0);
#endif

    // 2. Nearby speller
    NearbyBuildResult nearby_res;
    {
        std::map<int, std::vector<std::uint32_t>> by_cat;
        for (const auto& leaf : standard_categories()) {
            by_cat[leaf.id];
        }
        for (const auto& g : wolverine_groups()) {
            by_cat[g.id];
        }
        if (poi_count == 0) {
            std::vector<SpellerPosting> stub = {{encode_upper_compact(dict.sym_by_cp, "DEFAULT"), 0u, w_micro, s_micro}};
            nearby_res = build_nearby_speller_to_file(
                nearby_entry, tmdb_dir / nearby_entry, stub, by_cat, s_micro, w_micro, n_micro, e_micro);
        } else {
            std::vector<SpellerPosting> all_nearby;
            all_nearby.reserve(poi_count);
            {
                std::ifstream spill_in(postings_tmp_path, std::ios::binary);
                if (!spill_in) {
                    throw std::runtime_error("Failed to open temp POI postings spill file for nearby: " + postings_tmp_path.string());
                }
                std::vector<char> io_buf(kIoChunkBytes);
                spill_in.rdbuf()->pubsetbuf(io_buf.data(), static_cast<std::streamsize>(io_buf.size()));

                std::string scratch_scope;
                std::string scratch_name;
                std::string scratch_phone;
                for (std::size_t i = 0; i < poi_count; ++i) {
                    TmpPostingsHeader hdr{};
                    if (!spill_in.read(reinterpret_cast<char*>(&hdr), sizeof(hdr))) {
                        throw std::runtime_error("Unexpected EOF reading temp POI postings spill file (nearby)");
                    }
                    scratch_scope.resize(hdr.scope_len);
                    if (hdr.scope_len > 0 && !spill_in.read(scratch_scope.data(), hdr.scope_len)) {
                        throw std::runtime_error("Unexpected EOF reading scope from temp POI postings spill file (nearby)");
                    }
                    scratch_name.resize(hdr.name_len);
                    if (hdr.name_len > 0 && !spill_in.read(scratch_name.data(), hdr.name_len)) {
                        throw std::runtime_error("Unexpected EOF reading name from temp POI postings spill file");
                    }
                    scratch_phone.resize(hdr.phone_len);
                    if (hdr.phone_len > 0 && !spill_in.read(scratch_phone.data(), hdr.phone_len)) {
                        throw std::runtime_error("Unexpected EOF reading phone from temp POI postings spill file");
                    }

                    const std::uint32_t idx32 = static_cast<std::uint32_t>(i);
                    by_cat[hdr.category_id].push_back(idx32);
                    for (int anc : ancestor_groups_for_category_id(hdr.category_id)) {
                        by_cat[anc].push_back(idx32);
                    }
                    all_nearby.push_back({
                        encode_upper_compact(dict.sym_by_cp, scratch_name),
                        hdr.assigned_key,
                        hdr.lon_micro,
                        hdr.lat_micro
                    });
                }
            }
            nearby_res = build_nearby_speller_to_file(
                nearby_entry, tmdb_dir / nearby_entry, all_nearby, by_cat, s_micro, w_micro, n_micro, e_micro);
        }
    }
#if defined(__GLIBC__)
    malloc_trim(0);
#endif

    // 3. Phone speller
    {
        std::vector<SpellerPosting> phone_postings;
        if (poi_count > 0) {
            std::ifstream spill_in(postings_tmp_path, std::ios::binary);
            if (!spill_in) {
                throw std::runtime_error("Failed to open temp POI postings spill file for phone: " + postings_tmp_path.string());
            }
            std::vector<char> io_buf(kIoChunkBytes);
            spill_in.rdbuf()->pubsetbuf(io_buf.data(), static_cast<std::streamsize>(io_buf.size()));

            std::string scratch_scope;
            std::string scratch_name;
            std::string scratch_phone;
            for (std::size_t i = 0; i < poi_count; ++i) {
                TmpPostingsHeader hdr{};
                if (!spill_in.read(reinterpret_cast<char*>(&hdr), sizeof(hdr))) {
                    throw std::runtime_error("Unexpected EOF reading temp POI postings spill file (phone)");
                }
                scratch_scope.resize(hdr.scope_len);
                if (hdr.scope_len > 0 && !spill_in.read(scratch_scope.data(), hdr.scope_len)) {
                    throw std::runtime_error("Unexpected EOF reading scope from temp POI postings spill file (phone)");
                }
                scratch_name.resize(hdr.name_len);
                if (hdr.name_len > 0 && !spill_in.read(scratch_name.data(), hdr.name_len)) {
                    throw std::runtime_error("Unexpected EOF reading name from temp POI postings spill file (phone)");
                }
                scratch_phone.resize(hdr.phone_len);
                if (hdr.phone_len > 0 && !spill_in.read(scratch_phone.data(), hdr.phone_len)) {
                    throw std::runtime_error("Unexpected EOF reading phone from temp POI postings spill file (phone)");
                }
                if (!scratch_phone.empty()) {
                    auto dsyms = encode_phone_digits_compact(dict.sym_by_cp, scratch_phone);
                    if (!dsyms.empty()) {
                        phone_postings.push_back({
                            std::move(dsyms),
                            hdr.assigned_key,
                            hdr.lon_micro,
                            hdr.lat_micro
                        });
                    }
                }
            }
            spill_in.close();
            std::error_code ec;
            fs::remove(postings_tmp_path, ec);
        }
        if (phone_postings.empty()) {
            phone_postings.push_back({
                encode_upper_compact(dict.sym_by_cp, poi_count == 0 ? "DEFAULT" : "9195550100"),
                0u, w_micro, s_micro
            });
        }
        build_phone_speller_to_file(phone_entry, tmdb_dir / phone_entry, phone_postings);
    }
#if defined(__GLIBC__)
    malloc_trim(0);
#endif

    // 4. Locale PI TMDBs
    for (const std::string& lang : profile.locale_dirs) {
        const fs::path ldir = tmdb_dir / lang;
        fs::create_directories(ldir);
        write_bytes_to_file(
            ldir / "0.tmdb",
            build_locale_pi_tmdb(lang, 0u, s_micro, w_micro, n_micro, e_micro,
                                 nearby_res.root_cells));
        for (const auto& [cid, cells] : nearby_res.category_cells) {
            write_bytes_to_file(
                ldir / (std::to_string(cid) + ".tmdb"),
                build_locale_pi_tmdb(lang, static_cast<std::uint32_t>(cid), s_micro, w_micro, n_micro, e_micro,
                                     cells));
        }
    }

    write_md5_manifest(tmdb_dir);

    Summary summary;
    summary.poi_count = poi_count;
    return summary;
}

} // namespace osm2sync
