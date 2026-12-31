#include "osm2sync/packager.hpp"
#include "osm2sync/codec.hpp"

#include <algorithm>
#include <array>
#include <cctype>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <sstream>
#include <stdexcept>
#include <string>
#include <vector>

namespace osm2sync {
namespace {

namespace fs = std::filesystem;

void write_bytes_to_file(const fs::path& path, const std::uint8_t* data, std::size_t len) {
    if (path.has_parent_path()) {
        fs::create_directories(path.parent_path());
    }
    std::ofstream os(path, std::ios::binary | std::ios::trunc);
    if (!os.is_open()) {
        throw std::runtime_error("Failed to open file for writing: " + path.string());
    }
    if (len > 0) {
        os.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(len));
    }
}

void write_text_to_file(const fs::path& path, const std::string& text) {
    write_bytes_to_file(path, reinterpret_cast<const std::uint8_t*>(text.data()), text.size());
}

std::string to_lower_ascii(const std::string& s) {
    std::string out;
    out.reserve(s.size());
    for (unsigned char c : s) {
        out.push_back(static_cast<char>(std::tolower(c)));
    }
    return out;
}

std::string to_upper_ascii(const std::string& s) {
    std::string out;
    out.reserve(s.size());
    for (unsigned char c : s) {
        out.push_back(static_cast<char>(std::toupper(c)));
    }
    return out;
}

std::array<std::uint8_t, 16> md5_raw_bytes(const std::uint8_t* data, std::size_t len) {
    std::string hex = md5_hex(data, len);
    std::array<std::uint8_t, 16> out{};
    auto hex_nibble = [](char c) -> std::uint8_t {
        if (c >= '0' && c <= '9') return static_cast<std::uint8_t>(c - '0');
        if (c >= 'a' && c <= 'f') return static_cast<std::uint8_t>(c - 'a' + 10);
        if (c >= 'A' && c <= 'F') return static_cast<std::uint8_t>(c - 'A' + 10);
        return 0;
    };
    for (std::size_t i = 0; i < 16 && (2 * i + 1) < hex.size(); ++i) {
        out[i] = static_cast<std::uint8_t>((hex_nibble(hex[2 * i]) << 4) | hex_nibble(hex[2 * i + 1]));
    }
    return out;
}

void put_fixed_ascii(std::vector<std::uint8_t>& out, const std::string& text, std::size_t width) {
    for (std::size_t i = 0; i < width; ++i) {
        out.push_back(i < text.size() ? static_cast<std::uint8_t>(text[i]) : 0u);
    }
}

void put_section_entry(std::vector<std::uint8_t>& out, const std::string& name,
                       std::uint32_t version, std::uint32_t data_off, std::uint32_t secondary_off) {
    put_fixed_ascii(out, name, 32);
    write_u32_le(out, version);
    write_u32_le(out, data_off);
    write_u32_le(out, secondary_off);
}

std::vector<std::uint8_t> build_empty_global_edge_pattern() {
    constexpr std::size_t kProfileSlotsPerRow = 96;
    constexpr std::size_t kTileCount = 1;
    constexpr std::size_t kIndexCount = kTileCount + 1;
    constexpr std::size_t kProfileBlockBytes = 4 + 2 * kProfileSlotsPerRow;
    constexpr std::size_t kInitialPayloadSize = 4 + kIndexCount * 4 + kProfileBlockBytes;
    constexpr std::size_t kTrailingStart = 4 + kInitialPayloadSize;

    // Single 0-edge tile record: 4-byte header (0)
    std::vector<std::uint8_t> tile_bytes(4, 0);
    std::uint32_t cursor = static_cast<std::uint32_t>(kTrailingStart);
    std::uint32_t rec_off0 = cursor;
    cursor += static_cast<std::uint32_t>(tile_bytes.size());
    std::uint32_t rec_off1 = cursor;

    std::vector<std::uint8_t> out;
    out.reserve(cursor);
    write_u32_le(out, static_cast<std::uint32_t>(kInitialPayloadSize));
    write_u32_le(out, static_cast<std::uint32_t>(kIndexCount));
    write_u32_le(out, rec_off0);
    write_u32_le(out, rec_off1);
    write_u32_le(out, 1); // header_row_bound (2 rows -> 1)
    out.insert(out.end(), kProfileSlotsPerRow, 1);
    out.insert(out.end(), kProfileSlotsPerRow, 2);
    out.insert(out.end(), tile_bytes.begin(), tile_bytes.end());
    return out;
}

std::vector<std::uint8_t> build_empty_sc_tmdb(const RegionProfile& profile) {
    constexpr std::uint32_t kTmdbVersion = 0x01000000u;
    constexpr std::uint32_t kScHilbertDepth = 15;
    constexpr std::uint8_t kScBandBits = 20;
    constexpr std::uint32_t kScSecondaryAllocSize = 8192;
    constexpr std::uint32_t kScPrologueEnd = 249;

    std::string r = to_upper_ascii(profile.region_code);
    std::int32_t west = -165418890;
    std::int32_t south = 17943690;
    std::int32_t east = -52678410;
    std::int32_t north = 66474740;
    std::uint32_t min_query_depth = 0;

    if (r == "EU") {
        west = -17000000;
        south = 27000000;
        east = 61000000;
        north = 72845101;
        min_query_depth = 15;
    } else if (r == "ANZ") {
        west = 96818870;
        south = -46907080;
        east = 178544370;
        north = -9373130;
        min_query_depth = 15;
    }

    std::uint32_t trailing_offset = kScPrologueEnd;
    std::uint32_t header2_offset = trailing_offset + 33u;
    std::uint32_t primary_dir_offset = trailing_offset + 50u;
    std::uint32_t footer_offset = primary_dir_offset;

    std::vector<std::uint8_t> out;
    out.reserve(footer_offset + 16);

    // 1. 52-byte TMDB envelope + primary feature entry ('SC' -> Record A at 52)
    out.push_back(0xFE);
    out.push_back('D');
    out.push_back('M');
    out.push_back('T');
    write_u32_le(out, kTmdbVersion);
    write_u32_le(out, kTmdbVersion);
    write_u32_le(out, 0);
    write_u32_le(out, 28);
    write_u32_le(out, 30);
    write_u32_le(out, footer_offset);
    write_u16_le(out, 0);
    write_u16_le(out, 1);
    put_fixed_ascii(out, "SC", 16);
    write_u32_le(out, 52);

    // 2. Record A (24 bytes at 52)
    write_u32_le(out, static_cast<std::uint32_t>(west));
    write_u32_le(out, static_cast<std::uint32_t>(south));
    write_u32_le(out, static_cast<std::uint32_t>(east));
    write_u32_le(out, static_cast<std::uint32_t>(north));
    write_u32_le(out, 76);
    write_u32_le(out, trailing_offset);

    // 3. Feature prologue (173 bytes at 76..249)
    out.push_back(2);
    write_u32_le(out, 89);
    write_u32_le(out, 95);
    write_u32_le(out, 184);
    write_u32_le(out, 1);
    out.push_back(1);
    out.push_back(0x03);
    out.push_back(2);
    put_section_entry(out, "Point", kTmdbVersion, 0, 0);
    put_section_entry(out, "HsScAttrValue2", kTmdbVersion, 0, 0);
    out.push_back(2);
    put_fixed_ascii(out, "ShapePoint", 32);
    put_fixed_ascii(out, "SC", 32);

    // 4. Trailing spatial directory header1 (33 bytes) + header2 (17 bytes)
    out.push_back(2);
    write_u32_le(out, static_cast<std::uint32_t>(south));
    write_u32_le(out, static_cast<std::uint32_t>(west));
    write_u32_le(out, static_cast<std::uint32_t>(north));
    write_u32_le(out, static_cast<std::uint32_t>(east));
    write_u32_le(out, min_query_depth);
    write_u32_le(out, kScHilbertDepth);
    write_u32_le(out, 0); // 0.0f
    write_u32_le(out, header2_offset);

    out.push_back(kScBandBits);
    write_u32_le(out, kScSecondaryAllocSize);
    write_u32_le(out, 0); // terminal_slot
    write_u32_le(out, 0); // band_count
    write_u32_le(out, primary_dir_offset);

    auto digest = md5_raw_bytes(out.data(), out.size());
    out.insert(out.end(), digest.begin(), digest.end());
    return out;
}

} // namespace

void Packager::write_version_txt(
    const std::string& card_root,
    const std::string& region,
    const std::string& sub_region,
    const std::string& version) {
    // All OEM cards (A12, F11, K8) hardcode Map=20120822 to satisfy SYNC 2's MapDataVersionOK check.
    std::string text = "Region=" + region + "\r\nSubRegion=" + sub_region +
                       "\r\nVersion=" + version + "\r\nMap=20120822";
    write_text_to_file(fs::path(card_root) / "Version.txt", text);
}

void Packager::write_part_no_and_opt_out(
    const std::string& card_root,
    const std::string& part_number,
    const std::string& part_region_label) {
    fs::path root(card_root);
    write_text_to_file(root / "part_no.txt", part_number + " " + part_region_label);
    write_bytes_to_file(root / "DONTINDX.MSA", nullptr, 0);
}

void Packager::write_licenses_txt(
    const std::string& card_root,
    bool has_addresses,
    bool has_places) {
    std::ostringstream oss;
    oss << "Third-Party Data and Software Licenses\n"
        << "========================================\n\n"
        << "1. OpenStreetMap Data (ODbL 1.0)\n"
        << "--------------------------------\n"
        << "Map data (c) OpenStreetMap contributors.\n"
        << "Available under the Open Database License (ODbL) 1.0:\n"
        << "  https://www.openstreetmap.org/copyright\n"
        << "  https://opendatacommons.org/licenses/odbl/\n\n";

    if (has_addresses) {
        oss << "2. OpenAddresses Data\n"
            << "---------------------\n"
            << "Supplementary address point data from OpenAddresses:\n"
            << "  https://openaddresses.io/\n"
            << "Subject to upstream municipal/public-domain and CC0 terms as documented by OpenAddresses.\n\n";
    }

    if (has_places) {
        oss << (has_addresses ? "3" : "2") << ". Overture Maps Places Data (CDLA-Permissive-2.0)\n"
            << "---------------------------------------------------\n"
            << "Supplementary POI data (c) Overture Maps Foundation:\n"
            << "  https://overturemaps.org/\n"
            << "Licensed under the Community Data License Agreement - Permissive, Version 2.0:\n"
            << "  https://cdla.dev/permissive-2-0/\n\n";
    }

    oss << "Compiler Software (MIT License)\n"
        << "-------------------------------\n"
        << "Compiled with open-gen2-maps (MIT License).\n";

    write_text_to_file(fs::path(card_root) / "LICENSES.txt", oss.str());
}

void Packager::write_adas_absent(const std::string& lmore_dir) {
    std::array<std::uint8_t, 11> zeros{};
    write_bytes_to_file(fs::path(lmore_dir) / "adas.binary", zeros.data(), zeros.size());
}

void Packager::write_layer_info_txt(
    const std::string& lmore_dir,
    const std::string& map_date,
    const std::array<std::uint32_t, 6>& tier_counts,
    std::int32_t min_lat_e5,
    std::int32_t max_lat_e5,
    std::int32_t min_lon_e5,
    std::int32_t max_lon_e5,
    const std::string& region) {
    std::string eff_date = map_date.size() >= 6 ? map_date : "20261209";
    int year = std::stoi(eff_date.substr(0, 4));
    int month = std::stoi(eff_date.substr(4, 2));
    int q = (month - 1) / 3 + 1;
    std::string quarter = eff_date.substr(2, 2) + "Q" + std::to_string(q);

    std::size_t num_tiers = 1;
    for (std::size_t t = 1; t < tier_counts.size(); ++t) {
        if (tier_counts[t] > 0) {
            num_tiers = t + 1;
        }
    }

    std::ostringstream sb;
    sb << year << '\n'
       << quarter << '\n'
       << 0 << '\n'
       << (num_tiers - 1) << '\n';
    for (std::size_t t = 0; t < num_tiers; ++t) {
        sb << (t == 0 ? 17 : 14) << '\n'
           << tier_counts[t] << '\n';
    }
    sb << max_lat_e5 << '\n'
       << min_lat_e5 << '\n'
       << max_lon_e5 << '\n'
       << min_lon_e5 << '\n'
       << 2 << '\n'
       << "fastest\n"
       << "shortest\n"
       << "OpenStreetMap\n"
       << region << '\n'
       << "open-gen2-maps\n"
       << "0\n0\n0\n0\n";

    write_text_to_file(fs::path(lmore_dir) / "layer_info.txt", sb.str());
}

void Packager::write_shortcut_weights(
    const std::string& data_dir,
    const std::string& region_code,
    const std::vector<std::uint8_t>& eco_weights,
    const std::vector<std::uint8_t>& acc_weights) {
    static constexpr const char* kVehicleGroups[] = {
        "c346n", "p473", "cd4", "wolverine4", "wolverine5", "wolverine6",
        "bev", "p375", "wolverine", "cmax", "c520"
    };

    fs::path dir = fs::path(data_dir) / "shortcut_weight";
    fs::create_directories(dir);

    const std::vector<std::uint8_t>& acc = !acc_weights.empty() ? acc_weights : eco_weights;

    std::ostringstream xml;
    xml << "<?xml version=\"1.0\" ?>\n<RCMS version=\"1.0\">\n";
    for (std::size_t i = 0; i < sizeof(kVehicleGroups) / sizeof(kVehicleGroups[0]); ++i) {
        const char* group = kVehicleGroups[i];
        int gas_curve_module = (i < 8) ? static_cast<int>(i + 1) : 5;
        xml << "    <RouteStyle Dataset=\"OpenStreetMap\" Country=\"" << region_code
            << "\" StyleName=\"ECO\" Version=\"0001\" StyleValue=\"2\" Descript=\""
            << group << "\" GasCurveMoudle=\"" << gas_curve_module << "\">\n"
            << "        <CurveWeight Value=\"4436\" />\n"
            << "        <Promote>\n"
            << "            <Level0 MinValue=\"20\" MaxValue=\"70\" />\n"
            << "            <Level1 MinValue=\"30\" MaxValue=\"70\" />\n"
            << "            <Level2 MinValue=\"30\" MaxValue=\"70\" />\n"
            << "            <Level3 MinValue=\"30\" MaxValue=\"70\" />\n"
            << "            <Level4 MinValue=\"30\" MaxValue=\"70\" />\n"
            << "            <MaxDistLevel0 Value=\"5000\" />\n"
            << "            <MaxDistLevel1 Value=\"50000\" />\n"
            << "            <MaxDistLevel2 Value=\"300000\" />\n"
            << "            <MaxDistLevel3 Value=\"2000000\" />\n"
            << "        </Promote>\n"
            << "        <Heuristic>\n"
            << "            <FactorPercent Value=\"105\" />\n"
            << "            <PriorityDelta Value=\"0\" />\n"
            << "            <HeuristicSpeed Value=\"1.0\" />\n"
            << "            <PriorityFactor0 Value=\"0\" />\n"
            << "            <PriorityFactor1 Value=\"0\" />\n"
            << "            <PriorityFactor2 Value=\"0\" />\n"
            << "            <PriorityFactor3 Value=\"0\" />\n"
            << "            <PriorityFactor4 Value=\"0\" />\n"
            << "            <SpeedFactor0 Value=\"0\" />\n"
            << "            <SpeedFactor1 Value=\"0\" />\n"
            << "            <SpeedFactor2 Value=\"0\" />\n"
            << "            <SpeedFactor3 Value=\"0\" />\n"
            << "            <SpeedFactor4 Value=\"0\" />\n"
            << "        </Heuristic>\n"
            << "        <TurnCost>\n"
            << "            <TurnCost0 Value=\"2\" /><TurnCost1 Value=\"4\" /><TurnCost2 Value=\"5\" /><TurnCost3 Value=\"8\" />\n"
            << "            <TurnCost4 Value=\"9\" /><TurnCost5 Value=\"10\" /><TurnCost6 Value=\"15\" /><TurnCost7 Value=\"25\" />\n"
            << "            <TurnCost8 Value=\"35\" /><TurnCost9 Value=\"34\" /><TurnCost10 Value=\"25\" /><TurnCost11 Value=\"23\" />\n"
            << "            <TurnCost12 Value=\"22\" /><TurnCost13 Value=\"20\" /><TurnCost14 Value=\"15\" /><TurnCost15 Value=\"5\" />\n"
            << "        </TurnCost>\n"
            << "        <RouteMethod Value=\"1024\" />\n"
            << "        <RoadUsage>\n"
            << "            <RoadUsage0 RoadType=\"*\" SubType=\"*\" Navigable=\"true\" />\n"
            << "            <RoadUsage1 RoadType=\"8\" SubType=\"*\" Navigable=\"false\" />\n"
            << "            <RoadUsage2 RoadType=\"9\" SubType=\"*\" Navigable=\"false\" />\n"
            << "            <RoadUsage3 RoadType=\"D\" SubType=\"*\" Navigable=\"false\" />\n"
            << "        </RoadUsage>\n"
            << "        <IdleCost Value=\"14.72105\" />\n"
            << "        <AcceleratingCost />\n"
            << "    </RouteStyle>\n";

        write_bytes_to_file(dir / (std::string(group) + "eco_weight.binary"),
                            eco_weights.data(), eco_weights.size());
        write_bytes_to_file(dir / (std::string(group) + "acc_weight.binary"),
                            acc.data(), acc.size());
    }
    xml << "</RCMS>\n";
    write_text_to_file(dir / "rcm_eco.xml", xml.str());
}

void Packager::write_dynamic_speed_traffic_data(const std::string& data_dir, const RegionProfile& profile) {
    fs::path dir = fs::path(data_dir) / "traffic_data";
    fs::create_directories(dir);

    // tmcid_location_info.binary (28 bytes)
    std::vector<std::uint8_t> tmc;
    tmc.reserve(28);
    write_u32_le(tmc, 24);
    write_u32_le(tmc, 1);
    write_u32_le(tmc, 0xFFFFFFFFu);
    write_u32_le(tmc, 0);
    write_u32_le(tmc, 1);
    write_u32_le(tmc, 0xFFFFFFFFu);
    write_u32_le(tmc, 0);
    write_bytes_to_file(dir / "tmcid_location_info.binary", tmc.data(), tmc.size());

    // event_info.binary
    std::uint32_t header_len = 8 + 2 * 2048 + 12;
    std::vector<std::uint8_t> ev;
    ev.reserve(header_len);
    write_u32_le(ev, 2048);
    write_u32_le(ev, 1);
    for (int i = 0; i < 2048; ++i) {
        write_u16_le(ev, 0xFFFFu);
    }
    write_u32_le(ev, 0);
    write_u32_le(ev, 0);
    write_u32_le(ev, header_len);
    write_bytes_to_file(dir / "event_info.binary", ev.data(), ev.size());

    auto gep = build_empty_global_edge_pattern();
    write_bytes_to_file(dir / "global_edge_pattern.binary", gep.data(), gep.size());

    auto sc = build_empty_sc_tmdb(profile);
    std::string tag = to_lower_ascii(profile.region_code.empty() ? std::string("na") : profile.region_code);
    write_bytes_to_file(dir / ("compiler-" + tag + ".tmdb"), sc.data(), sc.size());
    write_bytes_to_file(dir / ("compiler-" + tag + "1.tmdb"), sc.data(), sc.size());
}

void Packager::copy_assets_to_data_dir(const std::string& assets_dir, const std::string& data_dir) {
    auto is_assets_root = [](const fs::path& p) -> bool {
        std::error_code ec;
        return fs::is_directory(p, ec) &&
               (fs::is_directory(p / "Images", ec) || fs::is_directory(p / "junction", ec));
    };

    fs::path resolved;
    if (!assets_dir.empty()) {
        fs::path p(assets_dir);
        if (!fs::is_directory(p)) {
            throw std::runtime_error("Assets directory does not exist: " + assets_dir);
        }
        resolved = p;
    } else {
        for (const auto& cand : {
                 fs::path("assets"),
                 fs::path("../assets"),
                 fs::path("/home/cavenderbi/open-gen2-maps/assets")}) {
            if (is_assets_root(cand)) {
                resolved = cand;
                break;
            }
        }
    }

    if (resolved.empty()) {
        return;
    }

    fs::path dst_data(data_dir);
    for (const char* sub : {"Images", "junction"}) {
        fs::path src = resolved / sub;
        std::error_code ec;
        if (fs::is_directory(src, ec)) {
            fs::path dst = dst_data / sub;
            fs::create_directories(dst, ec);
            for (const auto& entry : fs::recursive_directory_iterator(src, ec)) {
                if (ec) break;
                fs::path rel = fs::relative(entry.path(), src, ec);
                if (ec) continue;
                if (entry.is_directory(ec)) {
                    fs::create_directories(dst / rel, ec);
                    continue;
                }
                if (!entry.is_regular_file(ec)) continue;
                // Skip dev prompt markdown files (e.g., ARTWORK-PROMPTS.md) and stale Images/md5manifest.txt.
                if (entry.path().extension() == ".md") continue;
                if (std::string(sub) == "Images" && rel == "md5manifest.txt") continue;
                fs::path out_file = dst / rel;
                fs::create_directories(out_file.parent_path(), ec);
                fs::copy_file(entry.path(), out_file, fs::copy_options::overwrite_existing, ec);
            }
            if (std::string(sub) == "Images") {
                write_md5_manifest(dst.string());
            }
        }
    }
}

void Packager::write_manifest_txt(
    const std::string& lmore_dir,
    const std::string& map_date,
    const RegionProfile& profile,
    bool has_street_name,
    bool has_admin,
    bool has_speed_limit,
    bool has_house_number) {
    static constexpr const char* kManifestFeatures[] = {
        "LaneDirection", "ShapePointsSimplification", "EdgeCombination", "TimeZone",
        "StreetName", "Admin", "SpeedLimit", "Bifurcation", "HouseNumber", "JunctionView",
        "SignPost", "Gradient", "Phoneme", "ShieldIcon", "HistoricalSpeed",
        "ADAS", "GJV", "SpeedCamera"
    };

    std::string eff_date = map_date.size() >= 4 ? map_date : "20261209";
    int year = std::stoi(eff_date.substr(0, 4));

    std::ostringstream sb;
    sb << "Source TXD:\nYear=" << year
       << "\nVendor=OpenStreetMap\nRegion=" << profile.region_code
       << "\nProject=open-gen2-maps\n\n"
       << "Feature Name\tIs Configured\tHas Data\n";

    for (const char* f : kManifestFeatures) {
        std::string name(f);
        bool enabled = false;
        if (name == "StreetName") enabled = has_street_name;
        else if (name == "TimeZone") enabled = true;
        else if (name == "Admin") enabled = has_admin;
        else if (name == "SpeedLimit") enabled = has_speed_limit;
        else if (name == "HouseNumber") enabled = has_house_number;
        sb << name << ":\t" << (enabled ? "true" : "false") << '\t'
           << (enabled ? "true" : "false") << '\n';
    }

    sb << "\nLanguages:\nLiteral(with transliteration) Languages List=["
       << profile.literal_lang << "]\n"
       << "Vocal Languages List=[" << profile.vocal_lang << "]\n"
       << "Country Codes List=[" << profile.default_country_iso << "]\n";

    write_text_to_file(fs::path(lmore_dir) / "manifest.txt", sb.str());
}

void Packager::write_md5_manifest(const std::string& lmore_dir) {
    static constexpr const char* kEmptyMd5 = "d41d8cd98f00b204e9800998ecf8427e";
    fs::path root(lmore_dir);
    std::vector<std::string> lines;
    lines.push_back(std::string(kEmptyMd5) + "  ./md5manifest.txt");

    for (const auto& entry : fs::recursive_directory_iterator(root)) {
        if (!entry.is_regular_file()) {
            continue;
        }
        std::string rel = fs::relative(entry.path(), root).generic_string();
        if (rel == "md5manifest.txt") {
            continue;
        }
        lines.push_back(md5_file_hex(entry.path().string()) + "  ./" + rel);
    }

    std::sort(lines.begin(), lines.end());
    std::string out;
    for (const auto& line : lines) {
        out.append(line);
        out.push_back('\n');
    }
    write_text_to_file(root / "md5manifest.txt", out);
}

} // namespace osm2sync
