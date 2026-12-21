#!/usr/bin/env python3
"""Generate sorted constexpr C++ ISO 3166-1 / 3166-2 lookup tables from iso-codes JSON."""

import argparse
import json
from pathlib import Path

COUNTRY_ALIASES = {
    "UK": "GBR",
    "EL": "GRC",
    "FX": "FRA",
    "U.S.": "USA",
    "U.S.A.": "USA",
    "UAE": "ARE",
    "ENGLAND": "GBR",
    "SCOTLAND": "GBR",
    "WALES": "GBR",
    "NORTHERN IRELAND": "GBR",
    "THE NETHERLANDS": "NLD",
    "SOUTH KOREA": "KOR",
    "LAOS": "LAO",
    "RUSSIA": "RUS",
    "VIETNAM": "VNM",
    "VIET NAM": "VNM",
    "BRUNEI": "BRN",
    "TAIWAN": "TWN",
    "IRAN": "IRN",
    "SYRIA": "SYR",
    "VENEZUELA": "VEN",
    "BOLIVIA": "BOL",
    "TANZANIA": "TZA",
    "MOLDOVA": "MDA",
    "CZECH REPUBLIC": "CZE",
    "IVORY COAST": "CIV",
    "DEUTSCHLAND": "DEU",
    "ESPAÑA": "ESP",
    "SCHWEIZ": "CHE",
    "SUISSE": "CHE",
    "SVIZZERA": "CHE",
    "ÖSTERREICH": "AUT",
    "ITALIA": "ITA",
    "SVERIGE": "SWE",
    "NORGE": "NOR",
    "DANMARK": "DNK",
    "SUOMI": "FIN",
    "NEDERLAND": "NLD",
    "BELGIË": "BEL",
    "BELGIQUE": "BEL",
    "POLSKA": "POL",
    "ČESKO": "CZE",
    "MAGYARORSZÁG": "HUN",
    "ΕΛΛΆΔΑ": "GRC",
    "TÜRKIYE": "TUR",
    "NIPPON": "JPN",
    "NIHON": "JPN",
}

SUBDIV_ALIASES = {
    ("USA", "WASHINGTON DC"): "DC",
    ("USA", "WASHINGTON D C"): "DC",
    ("USA", "VIRGIN ISLANDS"): "VI",
    ("USA", "US VIRGIN ISLANDS"): "VI",
    ("CAN", "QUEBEC"): "QC",
    ("CAN", "NEWFOUNDLAND"): "NL",
    ("CAN", "YUKON TERRITORY"): "YT",
}


def c_escape(s: str) -> str:
    out = []
    for b in s.encode("utf-8"):
        if b == 0x5C:
            out.append("\\\\")
        elif b == 0x22:
            out.append('\\"')
        elif 0x20 <= b <= 0x7E:
            out.append(chr(b))
        else:
            out.append(f"\\{b:03o}")
    return "".join(out)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--iso-dir", default="/usr/share/iso-codes/json")
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    iso_dir = Path(args.iso_dir)
    c_data = json.loads((iso_dir / "iso_3166-1.json").read_text("utf-8"))["3166-1"]
    s_data = json.loads((iso_dir / "iso_3166-2.json").read_text("utf-8"))["3166-2"]

    countries: dict[str, str] = {}
    a2_to_a3: dict[str, str] = {}
    for row in c_data:
        a2 = row["alpha_2"].strip().upper()
        a3 = row["alpha_3"].strip().upper()
        a2_to_a3[a2] = a3
        countries[a2] = a3
        for field in ("name", "official_name", "common_name"):
            val = row.get(field)
            if val:
                countries[val.strip().upper()] = a3
    for k, v in COUNTRY_ALIASES.items():
        countries[k] = v

    # Subdivision postal/ISO-2 codes for countries whose OEM cards use abbreviations (USA, CAN, AUS)
    target_prefixes = ("US-", "CA-", "AU-")
    subdivs: dict[tuple[str, str], str] = {}
    for row in s_data:
        code = row["code"].strip().upper()
        if not code.startswith(target_prefixes) or "-" not in code:
            continue
        pfx, sub = code.split("-", 1)
        a3 = a2_to_a3[pfx]
        name = row["name"].strip().upper().replace(".", "")
        subdivs[(a3, name)] = sub
    for k, v in SUBDIV_ALIASES.items():
        subdivs[k] = v

    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    lines = [
        "#pragma once",
        "// Auto-generated from iso-codes JSON by scripts/gen_iso_tables.py. Do not edit.",
        "#include <array>",
        "#include <string_view>",
        "",
        "namespace osm2sync::detail {",
        "",
        "struct IsoEntry {",
        "    std::string_view key;",
        "    std::string_view val;",
        "};",
        "",
        "struct IsoSubdivEntry {",
        "    std::string_view country;",
        "    std::string_view key;",
        "    std::string_view val;",
        "};",
        "",
        f"inline constexpr std::array<IsoEntry, {len(countries)}> kIsoCountries = {{{{",
    ]
    for k in sorted(countries.keys()):
        lines.append(f'    {{"{c_escape(k)}", "{c_escape(countries[k])}"}},')
    lines.append("}};")
    lines.append("")
    lines.append(f"inline constexpr std::array<IsoSubdivEntry, {len(subdivs)}> kIsoSubdivisions = {{{{")
    for c_iso, k in sorted(subdivs.keys()):
        lines.append(f'    {{"{c_escape(c_iso)}", "{c_escape(k)}", "{c_escape(subdivs[(c_iso, k)])}"}},')
    lines.append("}};")
    lines.append("")
    lines.append("} // namespace osm2sync::detail")
    out_path.write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
