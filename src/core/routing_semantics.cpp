#include "osm2sync/routing_semantics.hpp"

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstdlib>
#include <string_view>
#include <unordered_map>

namespace osm2sync {

namespace {

std::string trim_lower(const std::string& s) {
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

const std::string* find_tag(const std::unordered_map<std::string, std::string>& tags, const char* key) {
    auto it = tags.find(key);
    return it == tags.end() ? nullptr : &it->second;
}

bool is_default_motorcar_drivable(const std::string& hw) {
    return hw == "motorway" || hw == "motorway_link" ||
           hw == "trunk" || hw == "trunk_link" ||
           hw == "primary" || hw == "primary_link" ||
           hw == "secondary" || hw == "secondary_link" ||
           hw == "tertiary" || hw == "tertiary_link" ||
           hw == "unclassified" || hw == "residential" ||
           hw == "living_street" || hw == "service" || hw == "road";
}

bool is_access_denied(const std::unordered_map<std::string, std::string>& tags) {
    static constexpr const char* kKeys[] = {"motorcar", "motor_vehicle", "vehicle", "access"};
    for (const char* key : kKeys) {
        if (const std::string* val = find_tag(tags, key)) {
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

int default_speed_kph(const std::string& hw, const RegionProfile& profile) {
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

int parse_maxspeed_kph(const std::string& raw) {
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

std::uint8_t estimate_speed_category(const std::string& hw, int parsed_kph, const RegionProfile& profile) {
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

std::uint8_t parse_lane_count(const std::unordered_map<std::string, std::string>& tags) {
    const std::string* lanes_str = find_tag(tags, "lanes");
    if (!lanes_str || lanes_str->empty()) {
        return 0;
    }
    char* endptr = nullptr;
    long v = std::strtol(lanes_str->c_str(), &endptr, 10);
    if (endptr == lanes_str->c_str() || v <= 0) {
        return 0;
    }
    return static_cast<std::uint8_t>(std::min<long>(255, v));
}

} // namespace

RoutingSemantics::RoadClassification RoutingSemantics::classify_way(
    const RegionProfile& profile,
    const std::unordered_map<std::string, std::string>& tags) {
    RoadClassification out;

    const std::string* hw_ptr = find_tag(tags, "highway");
    if (!hw_ptr || hw_ptr->empty()) {
        return out;
    }
    const std::string& hw = *hw_ptr;

    if (hw == "service") {
        if (const std::string* svc = find_tag(tags, "service")) {
            if (*svc == "parking_aisle" || *svc == "driveway" ||
                *svc == "drive-through" || *svc == "emergency_access") {
                return out;
            }
        }
    }
    if (!is_default_motorcar_drivable(hw)) {
        return out;
    }
    if (const std::string* area = find_tag(tags, "area")) {
        if (*area == "yes") {
            return out;
        }
    }
    if (is_access_denied(tags)) {
        return out;
    }

    out.routable = true;

    bool is_roundabout = false;
    if (const std::string* junc = find_tag(tags, "junction")) {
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

    std::uint8_t sub_type = is_roundabout ? 0 : (is_link ? 3 : 1);
    if (is_roundabout && road_type == 8) {
        road_type = 7;
    }

    int parsed_kph = 0;
    if (const std::string* ms = find_tag(tags, "maxspeed")) {
        parsed_kph = parse_maxspeed_kph(*ms);
    }
    int kph = parsed_kph > 0 ? parsed_kph : default_speed_kph(hw, profile);
    std::uint8_t speed_class = estimate_speed_category(hw, parsed_kph, profile);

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
    const std::string* oneway = find_tag(tags, "oneway");
    if (!oneway) {
        if (is_roundabout || hw == "motorway" || hw == "motorway_link") {
            flags |= (1u << 0);
        } else if (hw == "trunk_link" && (profile.region_code == "EU" || profile.region_code == "ANZ")) {
            flags |= (1u << 0);
        } else if (hw == "trunk" && profile.region_code == "EU") {
            const std::string* mr = find_tag(tags, "motorroad");
            const std::string* dc = find_tag(tags, "dual_carriageway");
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

    if (const std::string* toll = find_tag(tags, "toll")) {
        if (*toll == "yes") flags |= (1u << 2);
    }
    if (const std::string* route = find_tag(tags, "route")) {
        if (*route == "ferry") flags |= (1u << 3);
    }
    if (is_roundabout) {
        flags |= (1u << 4);
    }
    if (const std::string* bridge = find_tag(tags, "bridge")) {
        if (*bridge != "no") flags |= (1u << 5);
    }
    if (const std::string* tunnel = find_tag(tags, "tunnel")) {
        if (*tunnel != "no") flags |= (1u << 6);
    }
    out.flags = flags;

    return out;
}

std::string RoutingSemantics::normalize_country_code(const std::string& raw) {
    std::string upper = trim_upper(raw);
    if (upper.empty()) return "";

    static const std::unordered_map<std::string_view, std::string_view> kCountryMap = {
        // ISO 3166-1 alpha-2 -> alpha-3 (all 249 officially assigned codes + common aliases)
        {"AD", "AND"}, {"AE", "ARE"}, {"AF", "AFG"}, {"AG", "ATG"}, {"AI", "AIA"},
        {"AL", "ALB"}, {"AM", "ARM"}, {"AO", "AGO"}, {"AQ", "ATA"}, {"AR", "ARG"},
        {"AS", "ASM"}, {"AT", "AUT"}, {"AU", "AUS"}, {"AW", "ABW"}, {"AX", "ALA"},
        {"AZ", "AZE"}, {"BA", "BIH"}, {"BB", "BRB"}, {"BD", "BGD"}, {"BE", "BEL"},
        {"BF", "BFA"}, {"BG", "BGR"}, {"BH", "BHR"}, {"BI", "BDI"}, {"BJ", "BEN"},
        {"BL", "BLM"}, {"BM", "BMU"}, {"BN", "BRN"}, {"BO", "BOL"}, {"BQ", "BES"},
        {"BR", "BRA"}, {"BS", "BHS"}, {"BT", "BTN"}, {"BV", "BVT"}, {"BW", "BWA"},
        {"BY", "BLR"}, {"BZ", "BLZ"}, {"CA", "CAN"}, {"CC", "CCK"}, {"CD", "COD"},
        {"CF", "CAF"}, {"CG", "COG"}, {"CH", "CHE"}, {"CI", "CIV"}, {"CK", "COK"},
        {"CL", "CHL"}, {"CM", "CMR"}, {"CN", "CHN"}, {"CO", "COL"}, {"CR", "CRI"},
        {"CU", "CUB"}, {"CV", "CPV"}, {"CW", "CUW"}, {"CX", "CXR"}, {"CY", "CYP"},
        {"CZ", "CZE"}, {"DE", "DEU"}, {"DJ", "DJI"}, {"DK", "DNK"}, {"DM", "DMA"},
        {"DO", "DOM"}, {"DZ", "DZA"}, {"EC", "ECU"}, {"EE", "EST"}, {"EG", "EGY"},
        {"EH", "ESH"}, {"EL", "GRC"}, {"ER", "ERI"}, {"ES", "ESP"}, {"ET", "ETH"},
        {"FI", "FIN"}, {"FJ", "FJI"}, {"FK", "FLK"}, {"FM", "FSM"}, {"FO", "FRO"},
        {"FR", "FRA"}, {"FX", "FRA"}, {"GA", "GAB"}, {"GB", "GBR"}, {"GD", "GRD"},
        {"GE", "GEO"}, {"GF", "GUF"}, {"GG", "GGY"}, {"GH", "GHA"}, {"GI", "GIB"},
        {"GL", "GRL"}, {"GM", "GMB"}, {"GN", "GIN"}, {"GP", "GLP"}, {"GQ", "GNQ"},
        {"GR", "GRC"}, {"GS", "SGS"}, {"GT", "GTM"}, {"GU", "GUM"}, {"GW", "GNB"},
        {"GY", "GUY"}, {"HK", "HKG"}, {"HM", "HMD"}, {"HN", "HND"}, {"HR", "HRV"},
        {"HT", "HTI"}, {"HU", "HUN"}, {"ID", "IDN"}, {"IE", "IRL"}, {"IL", "ISR"},
        {"IM", "IMN"}, {"IN", "IND"}, {"IO", "IOT"}, {"IQ", "IRQ"}, {"IR", "IRN"},
        {"IS", "ISL"}, {"IT", "ITA"}, {"JE", "JEY"}, {"JM", "JAM"}, {"JO", "JOR"},
        {"JP", "JPN"}, {"KE", "KEN"}, {"KG", "KGZ"}, {"KH", "KHM"}, {"KI", "KIR"},
        {"KM", "COM"}, {"KN", "KNA"}, {"KP", "PRK"}, {"KR", "KOR"}, {"KW", "KWT"},
        {"KY", "CYM"}, {"KZ", "KAZ"}, {"LA", "LAO"}, {"LB", "LBN"}, {"LC", "LCA"},
        {"LI", "LIE"}, {"LK", "LKA"}, {"LR", "LBR"}, {"LS", "LSO"}, {"LT", "LTU"},
        {"LU", "LUX"}, {"LV", "LVA"}, {"LY", "LBY"}, {"MA", "MAR"}, {"MC", "MCO"},
        {"MD", "MDA"}, {"ME", "MNE"}, {"MF", "MAF"}, {"MG", "MDG"}, {"MH", "MHL"},
        {"MK", "MKD"}, {"ML", "MLI"}, {"MM", "MMR"}, {"MN", "MNG"}, {"MO", "MAC"},
        {"MP", "MNP"}, {"MQ", "MTQ"}, {"MR", "MRT"}, {"MS", "MSR"}, {"MT", "MLT"},
        {"MU", "MUS"}, {"MV", "MDV"}, {"MW", "MWI"}, {"MX", "MEX"}, {"MY", "MYS"},
        {"MZ", "MOZ"}, {"NA", "NAM"}, {"NC", "NCL"}, {"NE", "NER"}, {"NF", "NFK"},
        {"NG", "NGA"}, {"NI", "NIC"}, {"NL", "NLD"}, {"NO", "NOR"}, {"NP", "NPL"},
        {"NR", "NRU"}, {"NU", "NIU"}, {"NZ", "NZL"}, {"OM", "OMN"}, {"PA", "PAN"},
        {"PE", "PER"}, {"PF", "PYF"}, {"PG", "PNG"}, {"PH", "PHL"}, {"PK", "PAK"},
        {"PL", "POL"}, {"PM", "SPM"}, {"PN", "PCN"}, {"PR", "PRI"}, {"PS", "PSE"},
        {"PT", "PRT"}, {"PW", "PLW"}, {"PY", "PRY"}, {"QA", "QAT"}, {"RE", "REU"},
        {"RO", "ROU"}, {"RS", "SRB"}, {"RU", "RUS"}, {"RW", "RWA"}, {"SA", "SAU"},
        {"SB", "SLB"}, {"SC", "SYC"}, {"SD", "SDN"}, {"SE", "SWE"}, {"SG", "SGP"},
        {"SH", "SHN"}, {"SI", "SVN"}, {"SJ", "SJM"}, {"SK", "SVK"}, {"SL", "SLE"},
        {"SM", "SMR"}, {"SN", "SEN"}, {"SO", "SOM"}, {"SR", "SUR"}, {"SS", "SSD"},
        {"ST", "STP"}, {"SV", "SLV"}, {"SX", "SXM"}, {"SY", "SYR"}, {"SZ", "SWZ"},
        {"TC", "TCA"}, {"TD", "TCD"}, {"TF", "ATF"}, {"TG", "TGO"}, {"TH", "THA"},
        {"TJ", "TJK"}, {"TK", "TKL"}, {"TL", "TLS"}, {"TM", "TKM"}, {"TN", "TUN"},
        {"TO", "TON"}, {"TR", "TUR"}, {"TT", "TTO"}, {"TV", "TUV"}, {"TW", "TWN"},
        {"TZ", "TZA"}, {"UA", "UKR"}, {"UG", "UGA"}, {"UK", "GBR"}, {"UM", "UMI"},
        {"US", "USA"}, {"UY", "URY"}, {"UZ", "UZB"}, {"VA", "VAT"}, {"VC", "VCT"},
        {"VE", "VEN"}, {"VG", "VGB"}, {"VI", "VIR"}, {"VN", "VNM"}, {"VU", "VUT"},
        {"WF", "WLF"}, {"WS", "WSM"}, {"XK", "XKX"}, {"YE", "YEM"}, {"YT", "MYT"},
        {"ZA", "ZAF"}, {"ZM", "ZMB"}, {"ZW", "ZWE"},

        // Full English & common local/OSM country names -> alpha-3
        {"AFGHANISTAN", "AFG"}, {"ALBANIA", "ALB"}, {"ALGERIA", "DZA"}, {"ANDORRA", "AND"},
        {"ANGOLA", "AGO"}, {"ARGENTINA", "ARG"}, {"ARMENIA", "ARM"}, {"AUSTRALIA", "AUS"},
        {"AUSTRIA", "AUT"}, {"ÖSTERREICH", "AUT"}, {"AZERBAIJAN", "AZE"},
        {"BAHAMAS", "BHS"}, {"THE BAHAMAS", "BHS"}, {"BAHRAIN", "BHR"}, {"BANGLADESH", "BGD"},
        {"BARBADOS", "BRB"}, {"BELARUS", "BLR"}, {"BELGIUM", "BEL"}, {"BELGIË", "BEL"},
        {"BELGIQUE", "BEL"}, {"BELIZE", "BLZ"}, {"BENIN", "BEN"}, {"BERMUDA", "BMU"},
        {"BHUTAN", "BTN"}, {"BOLIVIA", "BOL"}, {"BOSNIA AND HERZEGOVINA", "BIH"},
        {"BOTSWANA", "BWA"}, {"BRAZIL", "BRA"}, {"BRASIL", "BRA"}, {"BRUNEI", "BRN"},
        {"BULGARIA", "BGR"}, {"BURKINA FASO", "BFA"}, {"BURUNDI", "BDI"},
        {"CAMBODIA", "KHM"}, {"CAMEROON", "CMR"}, {"CANADA", "CAN"}, {"CAPE VERDE", "CPV"},
        {"CABO VERDE", "CPV"}, {"CAYMAN ISLANDS", "CYM"}, {"CENTRAL AFRICAN REPUBLIC", "CAF"},
        {"CHAD", "TCD"}, {"CHILE", "CHL"}, {"CHINA", "CHN"}, {"COLOMBIA", "COL"},
        {"COMOROS", "COM"}, {"CONGO", "COG"}, {"REPUBLIC OF THE CONGO", "COG"},
        {"DEMOCRATIC REPUBLIC OF THE CONGO", "COD"}, {"COSTA RICA", "CRI"},
        {"CROATIA", "HRV"}, {"HRVATSKA", "HRV"}, {"CUBA", "CUB"}, {"CURAÇAO", "CUW"},
        {"CURACAO", "CUW"}, {"CYPRUS", "CYP"}, {"CZECHIA", "CZE"}, {"CZECH REPUBLIC", "CZE"},
        {"ČESKO", "CZE"}, {"DENMARK", "DNK"}, {"DANMARK", "DNK"}, {"DJIBOUTI", "DJI"},
        {"DOMINICA", "DMA"}, {"DOMINICAN REPUBLIC", "DOM"}, {"ECUADOR", "ECU"},
        {"EGYPT", "EGY"}, {"EL SALVADOR", "SLV"}, {"EQUATORIAL GUINEA", "GNQ"},
        {"ERITREA", "ERI"}, {"ESTONIA", "EST"}, {"EESTI", "EST"}, {"ESWATINI", "SWZ"},
        {"ETHIOPIA", "ETH"}, {"FAROE ISLANDS", "FRO"}, {"FIJI", "FJI"},
        {"FINLAND", "FIN"}, {"SUOMI", "FIN"}, {"FRANCE", "FRA"}, {"FRENCH GUIANA", "GUF"},
        {"FRENCH POLYNESIA", "PYF"}, {"GABON", "GAB"}, {"GAMBIA", "GMB"},
        {"GEORGIA", "GEO"}, {"GERMANY", "DEU"}, {"DEUTSCHLAND", "DEU"}, {"GHANA", "GHA"},
        {"GIBRALTAR", "GIB"}, {"GREECE", "GRC"}, {"GREENLAND", "GRL"},
        {"KALAALLIT NUNAAT", "GRL"}, {"GRENADA", "GRD"}, {"GUADELOUPE", "GLP"},
        {"GUAM", "GUM"}, {"GUATEMALA", "GTM"}, {"GUINEA", "GIN"}, {"GUINEA-BISSAU", "GNB"},
        {"GUYANA", "GUY"}, {"HAITI", "HTI"}, {"HONDURAS", "HND"}, {"HONG KONG", "HKG"},
        {"HUNGARY", "HUN"}, {"MAGYARORSZÁG", "HUN"}, {"ICELAND", "ISL"}, {"ÍSLAND", "ISL"},
        {"INDIA", "IND"}, {"INDONESIA", "IDN"}, {"IRAN", "IRN"}, {"IRAQ", "IRQ"},
        {"IRELAND", "IRL"}, {"ISRAEL", "ISR"}, {"ITALY", "ITA"}, {"ITALIA", "ITA"},
        {"IVORY COAST", "CIV"}, {"CÔTE D'IVOIRE", "CIV"}, {"JAMAICA", "JAM"},
        {"JAPAN", "JPN"}, {"JORDAN", "JOR"}, {"KAZAKHSTAN", "KAZ"}, {"KENYA", "KEN"},
        {"KOSOVO", "XKX"}, {"KUWAIT", "KWT"}, {"KYRGYZSTAN", "KGZ"}, {"LAOS", "LAO"},
        {"LATVIA", "LVA"}, {"LATVIJA", "LVA"}, {"LEBANON", "LBN"}, {"LESOTHO", "LSO"},
        {"LIBERIA", "LBR"}, {"LIBYA", "LBY"}, {"LIECHTENSTEIN", "LIE"},
        {"LITHUANIA", "LTU"}, {"LIETUVA", "LTU"}, {"LUXEMBOURG", "LUX"}, {"MACAU", "MAC"},
        {"MACAO", "MAC"}, {"MADAGASCAR", "MDG"}, {"MALAWI", "MWI"}, {"MALAYSIA", "MYS"},
        {"MALDIVES", "MDV"}, {"MALI", "MLI"}, {"MALTA", "MLT"}, {"MARTINIQUE", "MTQ"},
        {"MAURITANIA", "MRT"}, {"MAURITIUS", "MUS"}, {"MEXICO", "MEX"}, {"MÉXICO", "MEX"},
        {"MOLDOVA", "MDA"}, {"MONACO", "MCO"}, {"MONGOLIA", "MNG"}, {"MONTENEGRO", "MNE"},
        {"MOROCCO", "MAR"}, {"MOZAMBIQUE", "MOZ"}, {"MYANMAR", "MMR"}, {"BURMA", "MMR"},
        {"NAMIBIA", "NAM"}, {"NEPAL", "NPL"}, {"NETHERLANDS", "NLD"},
        {"THE NETHERLANDS", "NLD"}, {"NEDERLAND", "NLD"}, {"HOLLAND", "NLD"},
        {"NEW CALEDONIA", "NCL"}, {"NEW ZEALAND", "NZL"}, {"NICARAGUA", "NIC"},
        {"NIGER", "NER"}, {"NIGERIA", "NGA"}, {"NORTH KOREA", "PRK"},
        {"NORTH MACEDONIA", "MKD"}, {"NORWAY", "NOR"}, {"NORGE", "NOR"}, {"OMAN", "OMN"},
        {"PAKISTAN", "PAK"}, {"PALESTINE", "PSE"}, {"PANAMA", "PAN"},
        {"PAPUA NEW GUINEA", "PNG"}, {"PARAGUAY", "PRY"}, {"PERU", "PER"}, {"PERÚ", "PER"},
        {"PHILIPPINES", "PHL"}, {"THE PHILIPPINES", "PHL"}, {"POLAND", "POL"},
        {"POLSKA", "POL"}, {"PORTUGAL", "PRT"}, {"PUERTO RICO", "PRI"}, {"QATAR", "QAT"},
        {"ROMANIA", "ROU"}, {"ROMÂNIA", "ROU"}, {"RUSSIA", "RUS"},
        {"RUSSIAN FEDERATION", "RUS"}, {"RWANDA", "RWA"}, {"RÉUNION", "REU"},
        {"REUNION", "REU"}, {"SAINT LUCIA", "LCA"}, {"SAMOA", "WSM"},
        {"SAN MARINO", "SMR"}, {"SAUDI ARABIA", "SAU"}, {"SENEGAL", "SEN"},
        {"SERBIA", "SRB"}, {"SEYCHELLES", "SYC"}, {"SIERRA LEONE", "SLE"},
        {"SINGAPORE", "SGP"}, {"SLOVAKIA", "SVK"}, {"SLOVENSKO", "SVK"},
        {"SLOVENIA", "SVN"}, {"SLOVENIJA", "SVN"}, {"SOLOMON ISLANDS", "SLB"},
        {"SOMALIA", "SOM"}, {"SOUTH AFRICA", "ZAF"}, {"SOUTH KOREA", "KOR"},
        {"REPUBLIC OF KOREA", "KOR"}, {"SOUTH SUDAN", "SSD"}, {"SPAIN", "ESP"},
        {"ESPAÑA", "ESP"}, {"SRI LANKA", "LKA"}, {"SUDAN", "SDN"}, {"SURINAME", "SUR"},
        {"SWEDEN", "SWE"}, {"SVERIGE", "SWE"}, {"SWITZERLAND", "CHE"},
        {"SCHWEIZ", "CHE"}, {"SUISSE", "CHE"}, {"SVIZZERA", "CHE"}, {"SYRIA", "SYR"},
        {"TAIWAN", "TWN"}, {"TAJIKISTAN", "TJK"}, {"TANZANIA", "TZA"},
        {"THAILAND", "THA"}, {"TIMOR-LESTE", "TLS"}, {"TOGO", "TGO"}, {"TONGA", "TON"},
        {"TRINIDAD AND TOBAGO", "TTO"}, {"TUNISIA", "TUN"}, {"TURKEY", "TUR"},
        {"TÜRKIYE", "TUR"}, {"TURKMENISTAN", "TKM"}, {"UGANDA", "UGA"}, {"UKRAINE", "UKR"},
        {"UNITED ARAB EMIRATES", "ARE"}, {"UAE", "ARE"},
        {"UNITED KINGDOM", "GBR"}, {"GREAT BRITAIN", "GBR"}, {"ENGLAND", "GBR"},
        {"SCOTLAND", "GBR"}, {"WALES", "GBR"}, {"NORTHERN IRELAND", "GBR"},
        {"UNITED STATES", "USA"}, {"UNITED STATES OF AMERICA", "USA"},
        {"U.S.", "USA"}, {"U.S.A.", "USA"}, {"URUGUAY", "URY"}, {"UZBEKISTAN", "UZB"},
        {"VANUATU", "VUT"}, {"VATICAN CITY", "VAT"}, {"VENEZUELA", "VEN"},
        {"VIETNAM", "VNM"}, {"VIET NAM", "VNM"}, {"YEMEN", "YEM"}, {"ZAMBIA", "ZMB"},
        {"ZIMBABWE", "ZWE"},
    };

    if (auto it = kCountryMap.find(upper); it != kCountryMap.end()) {
        return std::string(it->second);
    }
    return upper;
}

} // namespace osm2sync
