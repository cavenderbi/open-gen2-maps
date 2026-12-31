#include "osm2sync/routing_semantics.hpp"
#include "iso_tables.hpp"

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstdlib>
#include <string_view>
#include <unordered_map>

namespace osm2sync {

namespace {

std::string trim_lower(std::string_view s) {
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
        out.push_back(static_cast<char>(std::tolower(static_cast<unsigned char>(s[i]))));
    }
    return out;
}

std::string trim_upper(std::string_view s) {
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

std::optional<std::string_view> find_tag(const RoutingSemantics::TagLookup& tags, std::string_view key) {
    return tags.find(tags.ctx, key);
}

bool is_default_motorcar_drivable(std::string_view hw) {
    return hw == "motorway" || hw == "motorway_link" ||
           hw == "trunk" || hw == "trunk_link" ||
           hw == "primary" || hw == "primary_link" ||
           hw == "secondary" || hw == "secondary_link" ||
           hw == "tertiary" || hw == "tertiary_link" ||
           hw == "unclassified" || hw == "residential" ||
           hw == "living_street" || hw == "service" || hw == "road";
}

bool is_access_denied(const RoutingSemantics::TagLookup& tags) {
    static constexpr std::string_view kKeys[] = {"motorcar", "motor_vehicle", "vehicle", "access"};
    for (std::string_view key : kKeys) {
        if (auto val = find_tag(tags, key)) {
            std::string v = trim_lower(*val);
            if (v == "yes" || v == "permissive" || v == "designated" || v == "destination") {
                return false;
            }
            if (v == "no" || v == "agricultural" || v == "forestry" ||
                v == "private" || v == "customers" || v == "delivery") {
                return true;
            }
            return false;
        }
    }
    return false;
}

int default_speed_kph(std::string_view hw, const RegionProfile& profile) {
    if (profile.region_code == "EU") {
        if (hw == "motorway") return 130;
        if (hw == "trunk") return 120;
        if (hw == "primary") return 100;
        if (hw == "motorway_link" || hw == "trunk_link" || hw == "primary_link" ||
            hw == "secondary" || hw == "secondary_link" || hw == "tertiary") return 80;
        if (hw == "tertiary_link" || hw == "unclassified" || hw == "residential" || hw == "road") return 50;
        if (hw == "living_street") return 20;
        if (hw == "service") return 15;
        return 50;
    }
    if (profile.region_code == "ANZ") {
        if (hw == "motorway") return 110;
        if (hw == "trunk") return 100;
        if (hw == "primary" || hw == "secondary" || hw == "motorway_link" || hw == "trunk_link") return 80;
        if (hw == "primary_link" || hw == "secondary_link" || hw == "tertiary") return 60;
        if (hw == "tertiary_link" || hw == "unclassified" || hw == "residential" || hw == "road") return 50;
        if (hw == "living_street") return 20;
        if (hw == "service") return 15;
        return 50;
    }
    // NAUC
    if (hw == "motorway") return 105;
    if (hw == "trunk" || hw == "primary") return 80;
    if (hw == "motorway_link" || hw == "trunk_link") return 70;
    if (hw == "secondary" || hw == "primary_link") return 65;
    if (hw == "tertiary" || hw == "secondary_link") return 55;
    if (hw == "residential" || hw == "living_street" || hw == "tertiary_link" || hw == "unclassified") return 40;
    if (hw == "service") return 15;
    return 45;
}

int parse_maxspeed_kph(std::string_view raw) {
    std::string s = trim_lower(raw);
    if (s.empty()) {
        return 0;
    }
    bool is_mph = false;
    if (s.size() >= 3 && s.compare(s.size() - 3, 3, "mph") == 0) {
        is_mph = true;
        s = trim_lower(s.substr(0, s.size() - 3));
    } else if (s.size() >= 4 && s.compare(s.size() - 4, 4, "km/h") == 0) {
        s = trim_lower(s.substr(0, s.size() - 4));
    } else if (s.size() >= 3 && s.compare(s.size() - 3, 3, "kmh") == 0) {
        s = trim_lower(s.substr(0, s.size() - 3));
    }
    if (s.empty()) {
        return 0;
    }
    char* endptr = nullptr;
    double val = std::strtod(s.c_str(), &endptr);
    if (endptr == s.c_str() || *endptr != '\0' || !std::isfinite(val) || val <= 0.0) {
        return 0;
    }
    if (is_mph) {
        val *= 1.60934;
    }
    int kph = static_cast<int>(std::llround(val));
    if (kph <= 0) {
        return 0;
    }
    return std::min(255, kph);
}

std::uint8_t speed_category_for_kph(int kmh) {
    if (kmh >= 110) return 2;
    if (kmh >= 90) return 3;
    if (kmh >= 70) return 4;
    if (kmh >= 50) return 5;
    if (kmh >= 35) return 6;
    return 7;
}

std::uint8_t estimate_speed_category(std::string_view hw, int parsed_kph, const RegionProfile& profile) {
    if (parsed_kph > 0) {
        return speed_category_for_kph(parsed_kph);
    }
    if (profile.region_code != "NA") {
        return speed_category_for_kph(default_speed_kph(hw, profile));
    }
    if (hw == "motorway") return 2;
    if (hw == "trunk" || hw == "motorway_link") return 3;
    if (hw == "primary" || hw == "trunk_link") return 4;
    if (hw == "secondary" || hw == "primary_link") return 5;
    if (hw == "tertiary" || hw == "secondary_link") return 6;
    return 7;
}

std::uint8_t parse_lane_count(const RoutingSemantics::TagLookup& tags) {
    auto lanes_str = find_tag(tags, "lanes");
    if (!lanes_str || lanes_str->empty()) {
        return 0;
    }
    char buf[32];
    std::size_t n = std::min(lanes_str->size(), sizeof(buf) - 1);
    std::copy_n(lanes_str->data(), n, buf);
    buf[n] = '\0';
    char* endptr = nullptr;
    long v = std::strtol(buf, &endptr, 10);
    if (endptr == buf || v <= 0) {
        return 0;
    }
    return static_cast<std::uint8_t>(std::min<long>(255, v));
}

} // namespace

RoutingSemantics::RoadClassification RoutingSemantics::classify_way(
    const RegionProfile& profile,
    TagLookup tags) {
    RoadClassification out;

    auto hw_opt = find_tag(tags, "highway");
    auto route_opt = find_tag(tags, "route");
    bool is_ferry = (route_opt && trim_lower(*route_opt) == "ferry");
    std::string_view hw = hw_opt ? *hw_opt : std::string_view{};

    if (hw.empty()) {
        if (!is_ferry) {
            return out;
        }
        if (auto foot = find_tag(tags, "foot")) {
            if (trim_lower(*foot) == "only") {
                return out;
            }
        }
    } else {
        if (hw == "service") {
            if (auto svc = find_tag(tags, "service")) {
                if (*svc == "parking_aisle" || *svc == "driveway" ||
                    *svc == "drive-through" || *svc == "emergency_access") {
                    return out;
                }
            }
        }
        if (!is_default_motorcar_drivable(hw) && !is_ferry) {
            return out;
        }
        if (auto area = find_tag(tags, "area")) {
            if (*area == "yes") {
                return out;
            }
        }
    }
    if (is_access_denied(tags)) {
        return out;
    }

    out.routable = true;

    bool is_roundabout = false;
    if (auto junc = find_tag(tags, "junction")) {
        is_roundabout = (*junc == "roundabout" || *junc == "circular");
    }
    bool is_link = hw.size() >= 5 && hw.compare(hw.size() - 5, 5, "_link") == 0;

    std::uint8_t road_type = 6;
    if (hw == "motorway" || hw == "motorway_link") road_type = 0;
    else if (hw == "trunk" || hw == "trunk_link") road_type = 1;
    else if (hw == "primary" || hw == "primary_link") road_type = 2;
    else if (hw == "secondary" || hw == "secondary_link") road_type = 3;
    else if (hw == "tertiary" || hw == "tertiary_link") road_type = 4;
    else if (hw == "unclassified") road_type = 5;
    else if (hw == "residential" || hw == "living_street") road_type = 6;
    else if (hw == "service" || hw == "road") road_type = 7;

    std::uint8_t sub_type = is_roundabout ? 4 : (is_link ? 3 : 1);
    if (is_roundabout && road_type == 8) {
        road_type = 7;
    }

    int parsed_kph = 0;
    if (auto ms = find_tag(tags, "maxspeed")) {
        parsed_kph = parse_maxspeed_kph(*ms);
    }
    int kph = parsed_kph > 0 ? parsed_kph : (is_ferry ? 20 : default_speed_kph(hw, profile));
    std::uint8_t speed_class = estimate_speed_category(hw, parsed_kph > 0 ? parsed_kph : (is_ferry ? 20 : 0), profile);

    std::uint8_t priority = 4;
    if (road_type == 0 || road_type == 1) priority = 1;
    else if (road_type == 2 || road_type == 3) priority = 2;
    else if (road_type == 4) priority = 3;

    out.attr_b0 = 0x00;
    out.attr_b1 = static_cast<std::uint8_t>((speed_class & 0x0Fu) | ((priority & 0x07u) << 4));
    out.attr_b2 = static_cast<std::uint8_t>((road_type & 0x0Fu) | ((sub_type & 0x0Fu) << 4));
    out.speed_class = speed_class;
    out.road_type = road_type;
    out.form_of_way = sub_type;
    out.speed_limit_kph = static_cast<std::uint8_t>(std::clamp(kph, 1, 255));
    out.lane_count = parse_lane_count(tags);

    std::uint8_t flags = 0;
    auto oneway = find_tag(tags, "oneway");
    if (!oneway) {
        if (is_roundabout || hw == "motorway" || hw == "motorway_link") {
            flags |= (1u << 0);
        } else if (hw == "trunk_link" && (profile.region_code == "EU" || profile.region_code == "ANZ")) {
            flags |= (1u << 0);
        } else if (hw == "trunk" && profile.region_code == "EU") {
            auto mr = find_tag(tags, "motorroad");
            auto dc = find_tag(tags, "dual_carriageway");
            if (mr && dc && trim_lower(*mr) == "yes" && trim_lower(*dc) == "yes") {
                flags |= (1u << 0);
            }
        }
    } else {
        std::string ow = trim_lower(*oneway);
        if (ow == "yes" || ow == "true" || ow == "1") {
            flags |= (1u << 0);
        } else if (ow == "-1" || ow == "reverse") {
            flags |= (1u << 1);
        }
    }

    if (auto toll = find_tag(tags, "toll")) {
        if (*toll == "yes") flags |= (1u << 2);
    }
    if (route_opt && *route_opt == "ferry") {
        flags |= (1u << 3);
    }
    if (is_roundabout) {
        flags |= (1u << 4);
    }
    if (auto bridge = find_tag(tags, "bridge")) {
        if (*bridge != "no") flags |= (1u << 5);
    }
    if (auto tunnel = find_tag(tags, "tunnel")) {
        if (*tunnel != "no") flags |= (1u << 6);
    }
    out.flags = flags;

    return out;
}

RoutingSemantics::RoadClassification RoutingSemantics::classify_way(
    const RegionProfile& profile,
    const std::unordered_map<std::string, std::string>& tags) {
    TagLookup lookup{
        &tags,
        [](const void* ctx, std::string_view key) -> std::optional<std::string_view> {
            const auto& m = *static_cast<const std::unordered_map<std::string, std::string>*>(ctx);
            auto it = m.find(std::string(key));
            if (it == m.end()) return std::nullopt;
            return std::string_view(it->second);
        }
    };
    return classify_way(profile, lookup);
}

std::string RoutingSemantics::normalize_country_code(std::string_view raw) {
    std::string upper = trim_upper(raw);
    if (upper.empty()) return "";

    auto it = std::lower_bound(
        detail::kIsoCountries.begin(), detail::kIsoCountries.end(), upper,
        [](const detail::IsoEntry& e, std::string_view key) { return e.key < key; });
    if (it != detail::kIsoCountries.end() && it->key == upper) {
        return std::string(it->val);
    }
    return upper;
}

std::string RoutingSemantics::normalize_state_code(const std::string& raw, const std::string& country_iso) {
    std::string trimmed;
    {
        std::size_t s = 0;
        while (s < raw.size() && std::isspace(static_cast<unsigned char>(raw[s]))) ++s;
        std::size_t e = raw.size();
        while (e > s && std::isspace(static_cast<unsigned char>(raw[e - 1]))) --e;
        trimmed = raw.substr(s, e - s);
    }
    if (trimmed.empty()) return "";

    std::string up = trim_upper(trimmed);
    std::string inferred_country = trim_upper(country_iso);
    if (up.size() >= 5 && up[2] == '-' &&
        std::isalpha(static_cast<unsigned char>(up[0])) &&
        std::isalpha(static_cast<unsigned char>(up[1]))) {
        std::string pfx = up.substr(0, 2);
        if (pfx == "US" || pfx == "CA" || pfx == "AU") {
            if (inferred_country.empty()) inferred_country = normalize_country_code(pfx);
            up = up.substr(3);
            if (trimmed.size() > 3 && trimmed[2] == '-') trimmed = trimmed.substr(3);
        }
    }

    std::string no_dots;
    no_dots.reserve(up.size());
    for (char c : up) {
        if (c != '.') no_dots.push_back(c);
    }

    auto lookup_subdiv = [&](std::string_view c_iso) -> std::string {
        auto it = std::lower_bound(
            detail::kIsoSubdivisions.begin(), detail::kIsoSubdivisions.end(),
            std::make_pair(c_iso, std::string_view(no_dots)),
            [](const detail::IsoSubdivEntry& e, const std::pair<std::string_view, std::string_view>& target) {
                return e.country != target.first ? e.country < target.first : e.key < target.second;
            });
        if (it != detail::kIsoSubdivisions.end() && it->country == c_iso && it->key == no_dots) {
            return std::string(it->val);
        }
        return {};
    };

    if (!inferred_country.empty()) {
        std::string norm_c = normalize_country_code(inferred_country);
        if (std::string hit = lookup_subdiv(norm_c); !hit.empty()) return hit;
    } else {
        for (std::string_view c_iso : {"USA", "CAN", "AUS"}) {
            if (std::string hit = lookup_subdiv(c_iso); !hit.empty()) return hit;
        }
    }

    if (no_dots.size() <= 3 &&
        std::all_of(no_dots.begin(), no_dots.end(), [](unsigned char c) { return std::isalpha(c); })) {
        return no_dots;
    }
    return trimmed;
}

std::string RoutingSemantics::abbreviate_street_name(std::string_view raw, bool abbreviate_leading_dir) {
    static const std::unordered_map<std::string_view, std::string_view> kDirs = {
        {"NORTH", "N"}, {"SOUTH", "S"}, {"EAST", "E"}, {"WEST", "W"},
        {"NORTHEAST", "NE"}, {"NORTHWEST", "NW"}, {"SOUTHEAST", "SE"}, {"SOUTHWEST", "SW"},
    };
    static const std::unordered_map<std::string_view, std::string_view> kSuffixes = {
        {"STREET", "St"}, {"ROAD", "Rd"}, {"AVENUE", "Ave"}, {"BOULEVARD", "Blvd"},
        {"DRIVE", "Dr"}, {"LANE", "Ln"}, {"COURT", "Ct"}, {"CIRCLE", "Cir"},
        {"PLACE", "Pl"}, {"PARKWAY", "Pkwy"}, {"HIGHWAY", "Hwy"}, {"TRAIL", "Trl"},
        {"TERRACE", "Ter"}, {"TURNPIKE", "Tpke"}, {"EXPRESSWAY", "Expy"}, {"FREEWAY", "Fwy"},
        {"SQUARE", "Sq"}, {"ALLEY", "Aly"}, {"BYPASS", "Byp"}, {"CAUSEWAY", "Cswy"},
        {"CROSSING", "Xing"}, {"CRESCENT", "Cres"}, {"EXTENSION", "Ext"}, {"HEIGHTS", "Hts"},
        {"JUNCTION", "Jct"}, {"LOOP", "Loop"}, {"PIKE", "Pike"}, {"WAY", "Way"},
    };

    // Collapse spaces while preserving original case of non-abbreviated tokens
    std::vector<std::string> tokens;
    std::size_t i = 0;
    while (i < raw.size()) {
        while (i < raw.size() && std::isspace(static_cast<unsigned char>(raw[i]))) ++i;
        if (i >= raw.size()) break;
        std::size_t j = i;
        while (j < raw.size() && !std::isspace(static_cast<unsigned char>(raw[j]))) ++j;
        tokens.emplace_back(raw.substr(i, j - i));
        i = j;
    }
    if (tokens.size() < 2) {
        return tokens.empty() ? std::string() : tokens[0];
    }

    auto upper_alpha = [](std::string_view sv) {
        std::string out;
        out.reserve(sv.size());
        for (char c : sv) {
            if (c != '.' && c != ',') out.push_back(static_cast<char>(std::toupper(static_cast<unsigned char>(c))));
        }
        return out;
    };

    // Trailing directional (only when >= 3 tokens, e.g. "Main Street South" -> "Main St S")
    std::size_t suffix_idx = tokens.size() - 1;
    if (tokens.size() >= 3) {
        std::string last_up = upper_alpha(tokens.back());
        if (auto it = kDirs.find(last_up); it != kDirs.end()) {
            tokens.back() = std::string(it->second);
            suffix_idx = tokens.size() - 2;
        }
    }

    // Street-type suffix at suffix_idx
    {
        std::string suf_up = upper_alpha(tokens[suffix_idx]);
        if (auto it = kSuffixes.find(suf_up); it != kSuffixes.end()) {
            tokens[suffix_idx] = std::string(it->second);
        }
    }

    // Leading directional (only when >= 3 tokens and not part of the proper base name,
    // so "North Street" -> "North St", "South Point Road" (no dir prefix) -> "South Point Rd",
    // while "South Main Street" -> "S Main St")
    if (abbreviate_leading_dir && tokens.size() >= 3) {
        std::string first_up = upper_alpha(tokens[0]);
        if (auto it = kDirs.find(first_up); it != kDirs.end()) {
            tokens[0] = std::string(it->second);
        }
    }

    std::string out;
    for (std::size_t k = 0; k < tokens.size(); ++k) {
        if (k > 0) out.push_back(' ');
        out += tokens[k];
    }
    return out;
}

std::string RoutingSemantics::canonical_street_key(const std::string& raw) {
    static const std::unordered_map<std::string, std::string> kAbbrevs = {
        {"NORTH", "N"}, {"SOUTH", "S"}, {"EAST", "E"}, {"WEST", "W"},
        {"NORTHEAST", "NE"}, {"NORTHWEST", "NW"}, {"SOUTHEAST", "SE"}, {"SOUTHWEST", "SW"},
        {"STREET", "ST"}, {"ROAD", "RD"}, {"AVENUE", "AVE"}, {"BOULEVARD", "BLVD"},
        {"DRIVE", "DR"}, {"LANE", "LN"}, {"COURT", "CT"}, {"CIRCLE", "CIR"},
        {"PLACE", "PL"}, {"PARKWAY", "PKWY"}, {"HIGHWAY", "HWY"},
        {"TRAIL", "TRL"}, {"TERRACE", "TER"}
    };
    std::string out;
    std::size_t i = 0;
    while (i < raw.size()) {
        while (i < raw.size() && std::isspace(static_cast<unsigned char>(raw[i]))) {
            ++i;
        }
        std::size_t j = i;
        while (j < raw.size() && !std::isspace(static_cast<unsigned char>(raw[j]))) {
            ++j;
        }
        if (j > i) {
            std::string tok;
            tok.reserve(j - i);
            for (std::size_t k = i; k < j; ++k) {
                char c = raw[k];
                if (c != '.' && c != ',') {
                    tok.push_back(static_cast<char>(std::toupper(static_cast<unsigned char>(c))));
                }
            }
            if (!tok.empty()) {
                if (!out.empty()) {
                    out.push_back(' ');
                }
                auto it = kAbbrevs.find(tok);
                out.append(it != kAbbrevs.end() ? it->second : tok);
            }
        }
        i = j;
    }
    return out;
}

} // namespace osm2sync
