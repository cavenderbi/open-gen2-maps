#include "osm2sync/poi_compiler.hpp"
#include "osm2sync/codec.hpp"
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
#include <utility>
#include <vector>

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
constexpr int kFallbackCategoryId = 153;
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
    // Compute MD5 over [0, prefix_len) of file using a temporary or direct chunked read.
    // Since osm2sync::codec.hpp exposes md5_hex(data, len) and md5_file_hex(path),
    // for files where footer hasn't been written yet, prefix_len == file_size so md5_file_hex works directly!
    if (fs::file_size(path) == prefix_len) {
        return md5_file_hex(path.string());
    }
    std::ifstream in(path, std::ios::binary);
    std::vector<std::uint8_t> buf(static_cast<std::size_t>(prefix_len));
    if (prefix_len > 0) {
        in.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(prefix_len));
    }
    return md5_hex(buf.data(), buf.size());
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

std::string to_upper_ascii(std::string_view s) {
    std::string out;
    out.reserve(s.size());
    for (unsigned char c : s) {
        if (c >= 'a' && c <= 'z') {
            out.push_back(static_cast<char>(c - 32));
        } else {
            out.push_back(static_cast<char>(c));
        }
    }
    return out;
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

std::string normalize_country_code(std::string_view raw) {
    const std::string t = to_upper_ascii(trim_ascii(raw));
    if (t.empty()) return {};
    if (t == "US") return "USA";
    if (t == "CA") return "CAN";
    if (t == "MX") return "MEX";
    if (t == "GB" || t == "UK") return "GBR";
    if (t == "DE") return "DEU";
    if (t == "FR") return "FRA";
    if (t == "AU") return "AUS";
    if (t == "NZ") return "NZL";
    return t;
}

std::string normalize_country_part(std::string_view raw, std::string_view fallback) {
    const std::string norm = normalize_country_code(raw);
    return norm.empty() ? std::string(fallback) : norm;
}

std::string normalize_scope(
    std::string_view fallback_country,
    std::string_view fallback_state,
    std::string_view raw_country,
    std::string_view raw_state) {
    std::string norm_country = normalize_country_part(fallback_country, "USA");
    std::string norm_state = trim_ascii(fallback_state);
    norm_state = norm_state.empty() ? "NA" : to_upper_ascii(norm_state);

    if (!trim_ascii(raw_country).empty()) {
        norm_country = normalize_country_part(raw_country, norm_country);
    }
    const std::string trimmed_state = trim_ascii(raw_state);
    if (trimmed_state.empty()) {
        return norm_country + ":" + norm_state;
    }
    const std::size_t colon = trimmed_state.find(':');
    if (colon != std::string::npos) {
        const std::string c_part = normalize_country_part(trimmed_state.substr(0, colon), norm_country);
        std::string s_part = to_upper_ascii(trim_ascii(trimmed_state.substr(colon + 1)));
        if (s_part.empty()) s_part = norm_state;
        return c_part + ":" + s_part;
    }
    return norm_country + ":" + to_upper_ascii(trimmed_state);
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
        {1, 25, "Restaurant"},
        {2, 25, "Internet Cafe"},
        {3, 25, "Arts Centre"},
        {4, 25, "Post Box"},
        {5, 25, "Pub"},
        {6, 25, "Bar"},
        {7, 25, "Bbq"},
        {8, 25, "Bench"},
        {9, 25, "Bicycle Parking"},
        {10, 25, "Bicycle Repair Station"},
        {11, 25, "Biergarten"},
        {12, 25, "Boat Rental"},
        {13, 25, "Bureau De Change"},
        {14, 25, "Deli"},
        {15, 25, "Public Bookcase"},
        {16, 25, "Public Transport Tickets"},
        {17, 25, "Fast Food"},
        {18, 25, "Recycling"},
        {19, 25, "Rental Bicycle"},
        {20, 25, "Waste Basket"},
        {21, 25, "Art"},
        {22, 25, "Dentist"},
        {23, 25, "Bag"},
        {24, 25, "Drinking Water"},
        {25, 25, "Emergency Phone"},
        {26, 25, "Entrance"},
        {27, 25, "Excrement Bags"},
        {28, 25, "Bed"},
        {29, 25, "Bookmaker"},
        {30, 25, "Firestation"},
        {31, 25, "Fountain"},
        {32, 25, "Advertising Column"},
        {33, 25, "Helipad"},
        {34, 25, "Butcher"},
        {35, 25, "Hunting Stand"},
        {36, 25, "Ice Cream"},
        {37, 25, "Seafood"},
        {38, 25, "Chemist"},
        {39, 25, "Motorcycle Parking"},
        {40, 25, "Clothes"},
        {41, 25, "Parcel Locker"},
        {42, 25, "Coffee"},
        {43, 25, "Parking Entrance Multistorey"},
        {44, 25, "Parking Entrance Underground"},
        {45, 25, "Parking Subtle"},
        {46, 25, "Parking Tickets"},
        {47, 25, "Fabric"},
        {48, 25, "Cafe"},
        {49, 25, "Convenience"},
        {50, 25, "Supermarket"},
        {51, 25, "Florist"},
        {52, 25, "Prison"},
        {53, 25, "Alcohol"},
        {54, 25, "Public Bath"},
        {55, 25, "Car Parts"},
        {56, 25, "Taxi"},
        {57, 25, "Car"},
        {58, 25, "Bus Stop"},
        {59, 25, "Car Wash"},
        {60, 25, "Fuel"},
        {61, 25, "Shelter"},
        {62, 25, "Shower"},
        {63, 25, "Social Facility"},
        {64, 25, "Greengrocer"},
        {65, 25, "Telephone"},
        {66, 25, "Hearing Aids"},
        {67, 25, "Toilets"},
        {68, 25, "Marketplace"},
        {69, 25, "Vehicle Inspection"},
        {70, 25, "Veterinary"},
        {71, 25, "Parking"},
        {72, 25, "Waste Disposal"},
        {73, 25, "Rental Car"},
        {74, 25, "Water Park"},
        {75, 25, "Car Repair"},
        {76, 25, "Bakery"},
        {77, 50, "Hotel"},
        {78, 25, "Monument"},
        {79, 25, "Beverages"},
        {80, 25, "Bicycle"},
        {81, 50, "Aerodrome"},
        {82, 25, "Bus Station"},
        {83, 25, "Mobile Phone"},
        {84, 50, "Ferry"},
        {85, 25, "Motorcycle"},
        {86, 25, "Motorcycle Repair"},
        {87, 25, "Charity"},
        {88, 50, "Caravan Park"},
        {89, 50, "Viewpoint"},
        {90, 50, "Office"},
        {91, 25, "Music"},
        {92, 25, "Confectionery"},
        {93, 25, "Newsagent"},
        {94, 25, "Copyshop"},
        {95, 25, "Dairy"},
        {96, 25, "Computer"},
        {97, 25, "Hairdresser"},
        {98, 25, "Department Store"},
        {99, 25, "Optician"},
        {100, 25, "Electronics"},
        {101, 25, "Carpet"},
        {102, 25, "Furniture"},
        {103, 25, "Outdoor"},
        {104, 25, "Garden Centre"},
        {105, 25, "Jewelry"},
        {106, 25, "Diy"},
        {107, 25, "Gift"},
        {108, 25, "Hifi"},
        {109, 25, "Houseware"},
        {110, 25, "Interior Decoration"},
        {111, 25, "Shoes"},
        {112, 25, "Paint"},
        {113, 25, "Sports"},
        {114, 25, "Massage"},
        {115, 25, "Medical Supply"},
        {116, 25, "Atm"},
        {117, 25, "Bank"},
        {118, 25, "Amusement Arcade"},
        {119, 25, "Casino"},
        {120, 25, "Musical Instrument"},
        {121, 25, "Cinema"},
        {122, 50, "Museum"},
        {123, 25, "Nightclub"},
        {124, 25, "Theatre"},
        {125, 25, "Video Games"},
        {126, 25, "Beach Resort"},
        {127, 25, "Hospital"},
        {128, 25, "Police"},
        {129, 25, "Bowling Alley"},
        {130, 25, "Fitness"},
        {131, 25, "Golf"},
        {132, 25, "Stationery"},
        {133, 25, "Perfumery"},
        {134, 50, "Picnic"},
        {135, 25, "Ticket"},
        {136, 25, "Tobacco"},
        {137, 25, "Toys"},
        {138, 25, "Trade"},
        {139, 25, "Travel Agency"},
        {140, 25, "Tyres"},
        {141, 25, "Variety Store"},
        {142, 25, "Video"},
        {143, 25, "Community Centre"},
        {144, 50, "Alpinehut"},
        {145, 50, "Apartment"},
        {146, 50, "Artwork"},
        {147, 25, "Library"},
        {148, 25, "Place Of Worship"},
        {149, 25, "Photo"},
        {150, 25, "Second Hand"},
        {151, 50, "Chalet"},
        {152, 25, "Courthouse"},
        {153, 25, "Embassy"},
        {154, 50, "Hostel"},
        {155, 25, "Post Office"},
        {156, 25, "Pharmacy"},
        {157, 50, "Motel"},
        {158, 25, "Doctors"},
        {159, 25, "Tea"},
        {160, 50, "Audioguide"},
        {161, 50, "Terminal"},
        {162, 50, "Board"},
        {163, 50, "Wilderness Hut"},
        {164, 50, "Guest House"},
        {165, 25, "Laundry"},
        {166, 25, "Bird Hide"},
        {167, 50, "Guidepost"},
        {168, 25, "Dance"},
        {169, 25, "Firepit"},
        {170, 25, "Fishing"},
        {171, 25, "Beauty"},
        {172, 50, "Map"},
        {173, 25, "Town Hall"},
        {174, 25, "Miniature Golf"},
        {175, 25, "Outdoor Seating"},
        {176, 25, "Playground"},
        {177, 25, "Sauna"},
        {178, 25, "Slipway"},
        {179, 25, "Golf Pin"},
        {180, 25, "Archaeological Site"},
        {181, 25, "Bust"},
        {182, 25, "Castle"},
        {183, 25, "City Gate"},
        {184, 25, "Fort"},
        {185, 25, "Fortress"},
        {186, 25, "Manor"},
        {187, 25, "Memorial"},
        {188, 25, "Bell Tower"},
        {189, 25, "Obelisk"},
        {190, 25, "Palace"},
        {191, 25, "Plaque"},
        {192, 25, "Shrine"},
        {193, 25, "Statue"},
        {194, 25, "Stone"},
        {195, 25, "Charging Station"},
        {196, 25, "Pet"},
        {197, 50, "Camping"},
        {198, 25, "Chimney"},
        {199, 25, "Communications Tower"},
        {200, 25, "Crane"},
        {201, 25, "Cross"},
        {202, 25, "Generator Wind"},
        {203, 25, "Lighthouse"},
        {204, 25, "Mast"},
        {205, 25, "Mast Communications"},
        {206, 25, "Mast Lighting"},
        {207, 25, "Power Tower"},
        {208, 25, "Power Tower Small"},
        {209, 25, "Storage Tank"},
        {210, 25, "Telescope Dish"},
        {211, 25, "Telescope Dome"},
        {212, 25, "Tower Cantilever Communication"},
        {213, 25, "Tower Cooling"},
        {214, 25, "Tower Defensive"},
        {215, 25, "Tower Dish"},
        {216, 25, "Tower Dome"},
        {217, 25, "Tower Generic"},
        {218, 25, "Tower Lattice"},
        {219, 25, "Tower Lattice Communication"},
        {220, 25, "Tower Lattice Lighting"},
        {221, 25, "Tower Lighting"},
        {222, 25, "Tower Observation"},
        {223, 25, "Water Tower"},
        {224, 25, "Windmill"},
        {225, 25, "Cave"},
        {226, 25, "Peak"},
        {227, 25, "Saddle"},
        {228, 25, "Spring"},
        {229, 25, "Waterfall"},
        {230, 25, "Consulate"},
        {231, 25, "Bunker"},
        {232, 25, "Ceremonial Gate"},
        {233, 25, "Elevator"},
        {234, 25, "Ford"},
        {235, 25, "Traffic Light"},
        {236, 25, "Cattle Grid"},
        {237, 25, "Cycle Barrier"},
        {238, 25, "Full Height Turnstile"},
        {239, 25, "Gate"},
        {240, 25, "Kissing Gate"},
        {241, 25, "Level Crossing"},
        {242, 25, "Level Crossing2"},
        {243, 25, "Level Crossing Incomplete"},
        {244, 25, "Lift Gate"},
        {245, 25, "Motorcycle Barrier"},
        {246, 25, "Stile"},
        {247, 25, "Toll Booth"},
    };
    return cats;
}

int classify_osm_poi(const std::string& key, const std::string& val) {
    static const std::unordered_map<std::string, std::unordered_map<std::string, int>> kKeyMaps = {
        {"amenity", {
            {"advertising_column", 32}, {"aerodrome", 81}, {"arts_centre", 3}, {"atm", 116},
            {"bank", 117}, {"bar", 6}, {"bbq", 7}, {"bench", 8}, {"bicycle_parking", 9},
            {"bicycle_repair_station", 10}, {"biergarten", 11}, {"boat_rental", 12},
            {"bureau_de_change", 13}, {"bus_station", 82}, {"cafe", 48}, {"car_wash", 59},
            {"casino", 119}, {"charging_station", 195}, {"cinema", 121}, {"community_centre", 143},
            {"courthouse", 152}, {"dentist", 22}, {"doctors", 158}, {"drinking_water", 24},
            {"emergency_phone", 25}, {"entrance", 26}, {"excrement_bags", 27}, {"fast_food", 17},
            {"ferry_terminal", 84}, {"fire_station", 30}, {"fountain", 31}, {"fuel", 60},
            {"helipad", 33}, {"hospital", 127}, {"hunting_stand", 35}, {"ice_cream", 36},
            {"internet_cafe", 2}, {"library", 147}, {"motorcycle_parking", 39}, {"nightclub", 123},
            {"parcel_locker", 41}, {"parking", 71}, {"parking_entrance_multistorey", 43},
            {"parking_entrance_underground", 44}, {"parking_subtle", 45}, {"parking_tickets", 46},
            {"pharmacy", 156}, {"place_of_worship", 148}, {"police", 128}, {"post_box", 4},
            {"post_office", 155}, {"prison", 52}, {"pub", 5}, {"public_bath", 54},
            {"public_bookcase", 15}, {"public_transport_tickets", 16}, {"recycling", 18},
            {"rental_bicycle", 19}, {"rental_car", 73}, {"restaurant", 1}, {"shelter", 61},
            {"shower", 62}, {"social_facility", 63}, {"taxi", 56}, {"telephone", 65},
            {"theatre", 124}, {"toilets", 67}, {"town_hall", 173}, {"vehicle_inspection", 69},
            {"veterinary", 70}, {"waste_basket", 20}, {"waste_disposal", 72}, {"food_court", 17},
            {"parking_entrance", 44}, {"townhall", 173},
        }},
        {"shop", {
            {"alcohol", 53}, {"art", 21}, {"bag", 23}, {"bakery", 76}, {"beauty", 171},
            {"bed", 28}, {"beverages", 79}, {"bicycle", 80}, {"bookmaker", 29}, {"butcher", 34},
            {"car", 57}, {"car_parts", 55}, {"car_repair", 75}, {"carpet", 101}, {"charity", 87},
            {"chemist", 38}, {"clothes", 40}, {"coffee", 42}, {"computer", 96},
            {"confectionery", 92}, {"convenience", 49}, {"copyshop", 94}, {"dairy", 95},
            {"deli", 14}, {"department_store", 98}, {"doityourself", 106}, {"electronics", 100},
            {"fabric", 47}, {"florist", 51}, {"furniture", 102}, {"garden_centre", 104},
            {"gift", 107}, {"greengrocer", 64}, {"hairdresser", 97}, {"hearing_aids", 66},
            {"hifi", 108}, {"houseware", 109}, {"interior_decoration", 110}, {"jewelry", 105},
            {"laundry", 165}, {"marketplace", 68}, {"massage", 114}, {"medical_supply", 115},
            {"mobile_phone", 83}, {"motorcycle", 85}, {"motorcycle_repair", 86}, {"music", 91},
            {"musical_instrument", 120}, {"newsagent", 93}, {"optician", 99}, {"outdoor", 103},
            {"paint", 112}, {"perfumery", 133}, {"pet", 196}, {"photo", 149}, {"seafood", 37},
            {"second_hand", 150}, {"shoes", 111}, {"sports", 113}, {"stationery", 132},
            {"supermarket", 50}, {"tea", 159}, {"ticket", 135}, {"tobacco", 136}, {"toys", 137},
            {"trade", 138}, {"travel_agency", 139}, {"tyres", 140}, {"variety_store", 141},
            {"video", 142}, {"video_games", 125}, {"mall", 98}, {"hardware", 106},
            {"dry_cleaning", 165},
        }},
        {"tourism", {
            {"alpinehut", 144}, {"apartment", 145}, {"artwork", 146}, {"audioguide", 160},
            {"board", 162}, {"camp_site", 197}, {"caravan_site", 88}, {"chalet", 151},
            {"guest_house", 164}, {"guidepost", 167}, {"hostel", 154}, {"hotel", 77},
            {"map", 172}, {"motel", 157}, {"museum", 122}, {"information", 90},
            {"picnic_site", 134}, {"terminal", 161}, {"viewpoint", 89}, {"wilderness_hut", 163},
            {"attraction", 89},
        }},
        {"leisure", {
            {"amusement_arcade", 118}, {"beach_resort", 126}, {"bird_hide", 166},
            {"bowling_alley", 129}, {"dance", 168}, {"firepit", 169}, {"fishing", 170},
            {"fitness_centre", 130}, {"golf_course", 131}, {"golf_pin", 179},
            {"miniature_golf", 174}, {"outdoor_seating", 175}, {"playground", 176}, {"sauna", 177},
            {"slipway", 178}, {"water_park", 74}, {"park", 134}, {"garden", 134},
            {"sports_centre", 130}, {"swimming_pool", 74},
        }},
        {"historic", {
            {"archaeological_site", 180}, {"bust", 181}, {"castle", 182}, {"city_gate", 183},
            {"fort", 184}, {"fortress", 185}, {"manor", 186}, {"memorial", 187},
            {"monument", 78}, {"obelisk", 189}, {"palace", 190}, {"plaque", 191},
            {"shrine", 192}, {"statue", 193}, {"stone", 194},
        }},
        {"man_made", {
            {"bell_tower", 188}, {"bunker", 231}, {"ceremonial_gate", 232}, {"chimney", 198},
            {"communications_tower", 199}, {"crane", 200}, {"cross", 201},
            {"generator_wind", 202}, {"lighthouse", 203}, {"mast", 204},
            {"mast_communications", 205}, {"mast_lighting", 206}, {"power_tower", 207},
            {"power_tower_small", 208}, {"storage_tank", 209}, {"telescope_dish", 210},
            {"telescope_dome", 211}, {"tower_cantilever_communication", 212},
            {"tower_cooling", 213}, {"tower_defensive", 214}, {"tower_dish", 215},
            {"tower_dome", 216}, {"tower_generic", 217}, {"tower_lattice", 218},
            {"tower_lattice_communication", 219}, {"tower_lattice_lighting", 220},
            {"tower_lighting", 221}, {"tower_observation", 222}, {"water_tower", 223},
            {"windmill", 224},
        }},
        {"natural", {
            {"cave", 225}, {"peak", 226}, {"saddle", 227}, {"spring", 228}, {"waterfall", 229},
        }},
        {"office", {
            {"consulate", 230}, {"embassy", 153},
        }},
        {"highway", {
            {"bus_stop", 58}, {"elevator", 233}, {"ford", 234}, {"traffic_light", 235},
        }},
        {"barrier", {
            {"cattle_grid", 236}, {"cycle_barrier", 237}, {"full-height_turnstile", 238},
            {"gate", 239}, {"kissing_gate", 240}, {"level_crossing", 241},
            {"level_crossing2", 242}, {"level_crossing_incomplete", 243}, {"lift_gate", 244},
            {"motorcycle_barrier", 245}, {"stile", 246}, {"toll_booth", 247},
        }},
    };

    auto kit = kKeyMaps.find(key);
    if (kit != kKeyMaps.end()) {
        auto vit = kit->second.find(val);
        if (vit != kit->second.end()) {
            return vit->second;
        }
    }
    if (key == "healthcare") {
        if (val == "hospital") return 127;
        if (val == "clinic" || val == "doctor") return 158;
        if (val == "pharmacy") return 156;
    }
    if (key == "aeroway" && val == "aerodrome") return 81;
    if (key == "shop") return 23;
    return kFallbackCategoryId;
}

int parent_group_for_category_id(int id) {
    switch (id) {
        case 1: case 5: case 6: case 7: case 11: case 14: case 17: case 34: case 36:
        case 37: case 42: case 48: case 53: case 64: case 76: case 79: case 92: case 95:
        case 159:
            return 1001;
        case 10: case 55: case 57: case 59: case 69: case 73: case 75: case 80: case 85:
        case 86: case 140:
            return 1002;
        case 60: case 195:
            return 1003;
        case 9: case 39: case 43: case 44: case 45: case 46: case 71:
            return 1005;
        case 12: case 19: case 33: case 77: case 78: case 81: case 84: case 88: case 89:
        case 90: case 122: case 144: case 145: case 146: case 151: case 154: case 157:
        case 160: case 161: case 162: case 163: case 164: case 167: case 172: case 197:
            return 1006;
        case 16: case 56: case 58: case 82:
            return 1007;
        case 21: case 23: case 29: case 40: case 47: case 49: case 50: case 51: case 68:
        case 83: case 87: case 91: case 93: case 96: case 97: case 98: case 100: case 103:
        case 105: case 107: case 108: case 111: case 113: case 120: case 132: case 133:
        case 135: case 136: case 137: case 138: case 141: case 142: case 149: case 150:
        case 171: case 196:
            return 1008;
        case 28: case 101: case 102: case 104: case 106: case 109: case 110: case 112:
            return 1009;
        case 13: case 116: case 117:
            return 1010;
        case 3: case 118: case 119: case 121: case 123: case 124: case 125:
            return 1011;
        case 25: case 30: case 127: case 128:
            return 1012;
        case 35: case 74: case 126: case 129: case 130: case 131: case 134: case 166:
        case 168: case 169: case 170: case 174: case 175: case 176: case 177: case 178:
        case 179:
            return 1013;
        case 8: case 15: case 18: case 20: case 24: case 26: case 27: case 31: case 32:
        case 54: case 61: case 62: case 63: case 67: case 72: case 143: case 147: case 148:
            return 1015;
        case 4: case 52: case 152: case 153: case 155: case 173: case 230:
            return 1017;
        case 22: case 38: case 66: case 70: case 99: case 115: case 156: case 158:
            return 1018;
        case 2: case 41: case 65: case 94: case 114: case 139: case 165:
            return 1019;
        case 180: case 181: case 182: case 183: case 184: case 185: case 186: case 187:
        case 188: case 189: case 190: case 191: case 192: case 193: case 194: case 198:
        case 199: case 200: case 201: case 202: case 203: case 204: case 205: case 206:
        case 207: case 208: case 209: case 210: case 211: case 212: case 213: case 214:
        case 215: case 216: case 217: case 218: case 219: case 220: case 221: case 222:
        case 223: case 224: case 231: case 232:
            return 1020;
        default:
            return 1021;
    }
}

// ============================================================================
// PoiDictAndTreeBuilder + Config XMLs
// ============================================================================

struct BuiltDict {
    std::vector<std::uint8_t> bytes;
    std::unordered_map<std::uint32_t, std::uint32_t> sym_by_cp;
};

BuiltDict build_poi_dict(const std::vector<std::string>& names) {
    std::set<std::uint32_t> codepoints;
    for (std::uint32_t c = 0x20u; c <= 0x5Fu; ++c) {
        codepoints.insert(c);
    }
    for (const std::string& s : names) {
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
    struct ParentGroup {
        int id;
        int radius_miles;
        const char* label;
    };
    static const ParentGroup kParentGroups[] = {
        {1001, 25, "All restaurants"},
        {1002, 25, "Automotive"},
        {1003, 25, "Filling station"},
        {1005, 10, "Parking"},
        {1006, 50, "Travel & transportation"},
        {1007, 25, "Public transport"},
        {1008, 25, "Shopping"},
        {1009, 25, "Home & garden"},
        {1010, 25, "Financial"},
        {1011, 25, "Entertainment & arts"},
        {1012, 25, "Emergency"},
        {1013, 25, "Recreation & sports"},
        {1015, 25, "Community"},
        {1017, 25, "Government"},
        {1018, 25, "Health & medicine"},
        {1019, 25, "Domestic services"},
        {1020, 25, "Historic & Landmarks"},
        {1021, 15, "Natural & Barriers"},
    };

    std::vector<CategoryDef> leaves = standard_categories();
    std::sort(leaves.begin(), leaves.end(), [](const CategoryDef& a, const CategoryDef& b) {
        return a.id < b.id;
    });

    const bool use_osm_groups = leaves.size() >= 200;
    std::vector<CategoryDef> all_cats = leaves;
    std::vector<std::vector<std::uint16_t>> group_children;
    if (use_osm_groups) {
        for (const auto& pg : kParentGroups) {
            std::vector<std::uint16_t> ch;
            for (std::size_t idx = 0; idx < leaves.size(); ++idx) {
                if (parent_group_for_category_id(leaves[idx].id) == pg.id) {
                    ch.push_back(static_cast<std::uint16_t>(idx));
                }
            }
            if (!ch.empty()) {
                all_cats.push_back({pg.id, pg.radius_miles, pg.label});
                group_children.push_back(std::move(ch));
            }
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

    std::size_t child_shorts = 0;
    if (use_osm_groups) {
        for (const auto& ch : group_children) child_shorts += ch.size();
        child_shorts += group_children.size();
    } else {
        child_shorts = leaves.size();
    }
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
    if (use_osm_groups) {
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
        put_u16_le(out.data() + row_pos + 8, static_cast<std::uint16_t>(group_children.size()));
        put_u16_le(out.data() + row_pos + 10, cur_child_rel16);
        for (std::size_t g = 0; g < group_children.size(); ++g) {
            put_u16_le(out.data() + pool_pos, static_cast<std::uint16_t>(leaves.size() + g));
            pool_pos += 2u;
        }
    } else {
        put_u32_le(out.data() + row_pos, kRootCategoryId);
        put_u32_le(out.data() + row_pos + 4, 0);
        put_u16_le(out.data() + row_pos + 8, static_cast<std::uint16_t>(leaves.size()));
        put_u16_le(out.data() + row_pos + 10, cur_child_rel16);
        for (std::size_t i = 0; i < leaves.size(); ++i) {
            put_u16_le(out.data() + pool_pos, static_cast<std::uint16_t>(i));
            pool_pos += 2u;
        }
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
        "        <Feature description=\"\" name=\"dynamic poi\"><param name=\"fuel station id\" value=\"60\"/><param name=\"ski id\" value=\"140\"/><param name=\"charge station id\" value=\"195\"/><param name=\"movie theater id\" value=\"121\"/></Feature>\n"
        "        <Feature description=\"\" name=\"ford dealership brand id\"><param name=\"id\" value=\"294\"/></Feature>\n"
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

std::vector<std::uint8_t> build_locale_pi_tmdb(
    std::string_view language_tag,
    std::uint32_t category_id,
    std::int32_t min_lat_micro,
    std::int32_t min_lon_micro,
    std::int32_t max_lat_micro,
    std::int32_t max_lon_micro,
    std::uint32_t nearby_root_offset,
    std::uint32_t nearby_root_length) {
    constexpr std::uint32_t bitmap_off = 89u;
    constexpr std::uint32_t desc_prefix_off = 95u;
    constexpr std::uint32_t names_prefix_off = desc_prefix_off + 1u + 2u * 44u; // 184
    constexpr std::uint32_t locale_spatial_off = names_prefix_off + 1u + 2u * 32u; // 249

    struct CornerRec {
        std::int32_t lat;
        std::int32_t lon;
        std::uint32_t morton;
    };
    const int grid_steps = (max_lat_micro > min_lat_micro && max_lon_micro > min_lon_micro) ? 4 : 1;
    std::vector<CornerRec> corners;
    corners.reserve(25);
    for (int yi = 0; yi <= grid_steps; ++yi) {
        const std::int32_t lat = min_lat_micro + static_cast<std::int32_t>((static_cast<std::int64_t>(max_lat_micro - min_lat_micro) * yi) / grid_steps);
        for (int xi = 0; xi <= grid_steps; ++xi) {
            const std::int32_t lon = min_lon_micro + static_cast<std::int32_t>((static_cast<std::int64_t>(max_lon_micro - min_lon_micro) * xi) / grid_steps);
            const std::uint32_t mk = compute_hilbert_key_15(lat, lon, min_lat_micro, min_lon_micro, max_lat_micro, max_lon_micro);
            corners.push_back({lat, lon, mk});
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
        write_u32_le(payload, nearby_root_offset);
        write_u32_le(payload, nearby_root_length);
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

struct TextToken {
    bool is_literal = false;
    std::uint16_t phrase_id = 0;
    bool has_more = false;
    std::vector<std::uint8_t> utf8_bytes;
};

struct PhraseCorpus {
    std::vector<std::uint8_t> dict_bytes;
    BuiltBook counts_book;
    BuiltBook literal_book;
    BuiltBook language_book;
    BuiltBook phrase_id_book;
    std::vector<std::vector<TextToken>> per_poi_tokens;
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

PhraseCorpus build_phrase_corpus(
    const std::vector<std::string>& texts,
    std::string_view empty_fallback,
    bool is_five_book) {
    std::vector<std::string> phrase_strings;
    std::unordered_map<std::string, std::uint16_t> phrase_id_map;
    std::vector<std::vector<TextToken>> per_poi_tokens(texts.size());
    std::set<std::uint8_t> literal_byte_set = {0u};
    bool used_literal_fallback = false;

    for (std::size_t idx = 0; idx < texts.size(); ++idx) {
        const std::string& raw = texts[idx];
        if (raw.empty() && is_five_book) {
            continue;
        }
        std::string clean = normalize_optional(raw);
        if (clean.empty()) {
            clean = empty_fallback.empty() ? "POI" : std::string(empty_fallback);
        }
        // Split by single space
        std::vector<std::string> parts;
        std::size_t start = 0;
        while (start <= clean.size()) {
            std::size_t sp = clean.find(' ', start);
            if (sp == std::string::npos) {
                parts.push_back(clean.substr(start));
                break;
            }
            parts.push_back(clean.substr(start, sp - start));
            start = sp + 1;
        }
        auto& tokens = per_poi_tokens[idx];
        tokens.reserve(parts.size());
        for (std::size_t i = 0; i < parts.size(); ++i) {
            const bool has_more = (i + 1) < parts.size();
            std::string tok = has_more ? (parts[i] + " ") : parts[i];
            auto it = phrase_id_map.find(tok);
            if (it != phrase_id_map.end()) {
                tokens.push_back({false, it->second, false, {}});
            } else if (phrase_strings.size() < kMaxPhraseDictTokens) {
                const std::uint16_t id = static_cast<std::uint16_t>(phrase_strings.size());
                phrase_strings.push_back(tok);
                phrase_id_map.emplace(std::move(tok), id);
                tokens.push_back({false, id, false, {}});
            } else {
                used_literal_fallback = true;
                std::vector<std::uint8_t> clean_word;
                clean_word.reserve(parts[i].size());
                for (unsigned char b : parts[i]) {
                    if (b != 0 && b != ' ') {
                        clean_word.push_back(b);
                        literal_byte_set.insert(b);
                    }
                }
                if (has_more) literal_byte_set.insert(static_cast<std::uint8_t>(' '));
                tokens.push_back({true, 0, has_more, std::move(clean_word)});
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
        std::move(per_poi_tokens),
    };
}

void write_phrase_stream_value(
    LsbBitWriter& bits,
    const PhraseCorpus& corpus,
    const std::vector<TextToken>& tokens,
    bool is_five_book) {
    const std::uint8_t one_b = 1u;
    const std::uint8_t zero_b = 0u;
    const CodeEntry cnt1 = corpus.counts_book.lookup(&one_b, 1);
    const CodeEntry cnt0 = corpus.counts_book.lookup(&zero_b, 1);
    bits.write_prefix_code(cnt1.width, cnt1.code);
    bits.write_prefix_code(cnt0.width, cnt0.code);
    bits.write_prefix_code(cnt0.width, cnt0.code);

    for (const auto& tok : tokens) {
        if (!tok.is_literal) {
            bits.write_bit(0);
            const std::uint8_t pid_raw[2] = {
                static_cast<std::uint8_t>(tok.phrase_id & 0xFFu),
                static_cast<std::uint8_t>((tok.phrase_id >> 8) & 0xFFu)
            };
            const CodeEntry pid = corpus.phrase_id_book.lookup(pid_raw, 2);
            bits.write_prefix_code(pid.width, pid.code);
        } else {
            bits.write_bit(1);
            for (std::uint8_t b : tok.utf8_bytes) {
                const CodeEntry ce = corpus.literal_book.lookup(&b, 1);
                bits.write_prefix_code(ce.width, ce.code);
            }
            const std::uint8_t term = tok.has_more ? static_cast<std::uint8_t>(' ') : 0u;
            const CodeEntry te = corpus.literal_book.lookup(&term, 1);
            bits.write_prefix_code(te.width, te.code);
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

    std::vector<std::string> names(n);
    std::vector<std::string> addresses(n);
    std::vector<std::string> entry_roads(n);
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

        names[i] = p.name;
        addresses[i] = normalize_optional(p.address_text);
        entry_roads[i] = normalize_optional(p.entry_road_name);
        if (!addresses[i].empty()) has_any_addr = true;
        if (!entry_roads[i].empty()) has_any_road = true;
    }

    PhraseCorpus name_corpus = build_phrase_corpus(names, "Default", false);
    PhraseCorpus addr_corpus;
    PhraseCorpus road_corpus;
    if (has_any_addr) addr_corpus = build_phrase_corpus(addresses, "", true);
    if (has_any_road) road_corpus = build_phrase_corpus(entry_roads, "", true);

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
            if (!addresses[i].empty()) m |= actual_addr_bit;
            if (!entry_roads[i].empty()) m |= entry_road_bit;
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
            const std::string& addr = addresses[idx];
            const std::string& road = entry_roads[idx];
            std::uint16_t mask = 0x0087u;
            if (has_phone) mask |= phone_mask_bit;
            if (!addr.empty()) mask |= actual_addr_bit;
            if (!road.empty()) mask |= entry_road_bit;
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
            write_phrase_stream_value(bits, name_corpus, name_corpus.per_poi_tokens[idx], false);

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

            if (!addr.empty() && has_any_addr) {
                write_phrase_stream_value(bits, addr_corpus, addr_corpus.per_poi_tokens[idx], true);
            }
            if (!road.empty() && has_any_road) {
                write_phrase_stream_value(bits, road_corpus, road_corpus.per_poi_tokens[idx], true);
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
    std::uint32_t root_offset = 64u;
    std::uint32_t root_length = 0u;
    std::map<int, NearbySpan> category_spans;
};

NearbyBuildResult build_nearby_speller_to_file(
    std::string_view entry_name,
    const fs::path& out_index_file,
    const std::vector<SpellerPosting>& all_postings,
    const std::map<int, std::vector<SpellerPosting>>& by_category) {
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

            const std::uint64_t root_len = write_auto_trie_block(out, all_postings, true);
            require_u32(64ULL + root_len, "nearbyRootEnd");
            res.root_offset = 64u;
            res.root_length = static_cast<std::uint32_t>(root_len);
            cursor += root_len;

            for (const auto& [cid, posts] : by_category) {
                if (posts.empty()) continue;
                require_u32(cursor, "nearbyCategoryOffset");
                const std::uint64_t cat_len = write_auto_trie_block(out, posts, true);
                require_u32(cursor + cat_len, "nearbyCategoryEnd");
                res.category_spans.emplace(cid, NearbySpan{static_cast<std::uint32_t>(cursor), static_cast<std::uint32_t>(cat_len)});
                cursor += cat_len;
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
    std::vector<std::string> all_names;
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

            all_names.push_back(clean_name);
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
    BuiltDict dict = build_poi_dict(all_names);
    write_bytes_to_file(tmdb_dir / profile.poi_dict_filename(), dict.bytes);
    write_bytes_to_file(tmdb_dir / profile.category_tree_filename(), build_category_tree(profile));

    const fs::path master_path = tmdb_dir / profile.master_tmdb_filename();
    const std::vector<std::uint32_t> assigned_keys = build_master_pf_tmdb_to_file(
        master_path, profile, fallback_country, fallback_state,
        s_micro, w_micro, n_micro, e_micro, master_inputs);

    const std::string instate_entry = profile.instate_speller_filename();
    const std::string nearby_entry = profile.nearby_speller_filename();
    const std::string phone_entry = profile.phone_speller_filename();

    // 1. In-state speller
    if (poi_count == 0) {
        std::map<std::string, std::map<std::string, std::map<std::string, std::map<int, std::vector<SpellerPosting>>>>> empty_grouped;
        empty_grouped[normalize_country_part(fallback_country, "USA")][profile.literal_lang][fallback_state] = {};
        build_instate_speller_to_file(instate_entry, empty_grouped, tmdb_dir / instate_entry);
    } else {
        std::map<std::string, std::map<std::string, std::map<std::string, std::map<int, std::vector<SpellerPosting>>>>> grouped;
        for (std::size_t i = 0; i < poi_count; ++i) {
            const auto& input = master_inputs[i];
            const std::size_t colon = input.scope.find(':');
            const std::string c_part = (colon != std::string::npos) ? input.scope.substr(0, colon) : input.scope;
            const std::string s_part = (colon != std::string::npos) ? input.scope.substr(colon + 1) : "NA";
            grouped[c_part][profile.literal_lang][s_part][input.category_id].push_back({
                encode_upper_compact(dict.sym_by_cp, input.name),
                assigned_keys[i],
                input.lon_micro,
                input.lat_micro
            });
        }
        build_instate_speller_to_file(instate_entry, grouped, tmdb_dir / instate_entry);
    }

    // 2. Nearby speller
    NearbyBuildResult nearby_res;
    if (poi_count == 0) {
        std::vector<SpellerPosting> stub = {{encode_upper_compact(dict.sym_by_cp, "DEFAULT"), 0u, w_micro, s_micro}};
        nearby_res = build_nearby_speller_to_file(nearby_entry, tmdb_dir / nearby_entry, stub, {});
    } else {
        std::vector<SpellerPosting> all_nearby;
        all_nearby.reserve(poi_count);
        std::map<int, std::vector<SpellerPosting>> by_cat;
        for (std::size_t i = 0; i < poi_count; ++i) {
            const auto& input = master_inputs[i];
            SpellerPosting sp{
                encode_upper_compact(dict.sym_by_cp, input.name),
                assigned_keys[i],
                input.lon_micro,
                input.lat_micro
            };
            by_cat[input.category_id].push_back(sp);
            by_cat[parent_group_for_category_id(input.category_id)].push_back(sp);
            all_nearby.push_back(std::move(sp));
        }
        nearby_res = build_nearby_speller_to_file(nearby_entry, tmdb_dir / nearby_entry, all_nearby, by_cat);
    }

    // 3. Phone speller
    {
        std::vector<SpellerPosting> phone_postings;
        for (std::size_t i = 0; i < poi_count; ++i) {
            const auto& input = master_inputs[i];
            if (!input.phone_digits.empty()) {
                auto dsyms = encode_phone_digits_compact(dict.sym_by_cp, input.phone_digits);
                if (!dsyms.empty()) {
                    phone_postings.push_back({
                        std::move(dsyms),
                        assigned_keys[i],
                        input.lon_micro,
                        input.lat_micro
                    });
                }
            }
        }
        if (phone_postings.empty()) {
            phone_postings.push_back({
                encode_upper_compact(dict.sym_by_cp, poi_count == 0 ? "DEFAULT" : "9195550100"),
                0u, w_micro, s_micro
            });
        }
        build_phone_speller_to_file(phone_entry, tmdb_dir / phone_entry, phone_postings);
    }

    // 4. Locale PI TMDBs
    for (const std::string& lang : profile.locale_dirs) {
        const fs::path ldir = tmdb_dir / lang;
        fs::create_directories(ldir);
        write_bytes_to_file(
            ldir / "0.tmdb",
            build_locale_pi_tmdb(lang, 0u, s_micro, w_micro, n_micro, e_micro,
                                 nearby_res.root_offset, nearby_res.root_length));
        for (const auto& [cid, span] : nearby_res.category_spans) {
            write_bytes_to_file(
                ldir / (std::to_string(cid) + ".tmdb"),
                build_locale_pi_tmdb(lang, static_cast<std::uint32_t>(cid), s_micro, w_micro, n_micro, e_micro,
                                     span.offset, span.length));
        }
    }

    write_md5_manifest(tmdb_dir);

    Summary summary;
    summary.poi_count = poi_count;
    return summary;
}

} // namespace osm2sync
