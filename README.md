# open-gen2-maps

An open-source reverse-engineering and map-compilation toolchain that compiles OpenStreetMap (OSM) extracts into navigation SD card databases for **Ford SYNC 2 / MyFord Touch & MyLincoln Touch (Gen 2)** head units.

## Compatible Vehicles

Compatible with 2011–2016 Ford and Lincoln vehicles equipped with the factory **8-inch SYNC 2** (MyFord Touch / MyLincoln Touch) navigation system and an SD card slot in the media hub:

| Brand / Market | Models (Typical Model Years) |
| --- | --- |
| **Ford (North America)** | C-Max (2013–2015), Edge (2011–2015), Escape (2013–2015), Expedition (2015–2016), Explorer (2011–2015), F-150 (2013–2015), F-250 / F-350 / F-450 Super Duty (2013–2016), Fiesta (2014–2015), Flex (2013–2015), Focus (2012–2015), Fusion (2013–2016), Mustang (2015), Taurus (2013–2015), Transit / Transit Connect (2014–2015) |
| **Lincoln (North America)** | MKC (2015), MKS (2013–2016), MKT (2013–2015), MKX (2011–2015), MKZ (2013–2016), Navigator (2015–2016) |
| **Ford (Europe & ANZ)** | B-Max, C-Max, EcoSport, Edge, Everest, Fiesta, Focus, Galaxy, Kuga, Mondeo, Ranger, S-Max, Territory, Tourneo / Transit (SYNC 2-equipped trims, ~2014–2017 depending on market) |

> **Notes:** Model-year cutoffs vary by region and trim (many 2016 North American models transitioned to SYNC 3, which is **not** supported). Vehicles must have factory navigation enabled on the APIM and use an SD card-based map slot (earlier Gen 1 / hard-drive units and SYNC 3/4 units are incompatible).

## Current Capabilities

The compiler, binary codecs, and Kaitai Struct specifications are consolidated in [`java/`](java/) and [`schemas/`](schemas/):

- **End-to-end OSM → SD card compilation** (`CardCompilerPipeline`): ingests `.osm` / `.osm.pbf` (in-memory or RocksDB-backed for large regions) and emits a complete SYNC 2 SD card tree.
- **Minimap rendering**: compiles all 12 quadtree `.mmd` pyramid levels (`D1_L2_0.mmd`, `D1_L4_0.mmd`–`D1_L14_0.mmd`) with road hierarchy, land cover, water, buildings, and UTF-8 labels.
- **Routing & turn-by-turn guidance**: compiles `lmore_data/` (`second_index.binary`, `data.binary0..N`, `shapes_points.binary`, `shapes_attribute.binary`, `cached_shape_point.binary`, `shortcuts.binary`, `shortcuts_index.binary`, `common_data.binary`, `tables.binary`, `adas.binary`) and `Data/shortcut_weight/*_weight.binary` with turn restrictions, roundabouts, and route shields.
- **Address search**: compiles `Data/ac/ac.bin` with country/state/city/street tries, intersections, and Group 13 house-number points.
- **POI search**: compiles `Data/tmdb/` across `NA` (`nauc`), `EU` (`eu`), and `ANZ` (`anz`) dialects (`poi_data_*.tmdb`, per-locale `*.tmdb`, `poi_*_speller_*.index`, `poi_*.dict`, `category_tree_wolverine_*.map`).
- **Verification**: Wake County, NC routing, POI search, address search, and turn-by-turn guidance have been verified end-to-end in the CERF WinCE emulator; all 35 binary formats are specified in [`schemas/`](schemas/) and tested against donor corpora (`A4`, `A12`, `F11`, `K8`).

## Build & CLI Quickstart

Requires Java 21+ and Gradle (or the Gradle wrapper/installation in your environment):

```bash
gradle -p java test installDist
java/build/install/open-gen2-maps/bin/open-gen2-maps --help
```

CLI subcommands (`org.opensyncmaps.compiler.cli.OpenSyncMapsCli`):

| Subcommand | Purpose |
| --- | --- |
| `compile` | Compile an `.osm` / `.osm.pbf` extract into a SYNC 2 SD card directory (`--rocksdb` / `--streaming` supported). |
| `merge` | Merge proprietary donor assets (`Nuance`, `Gracenote`, `Data/junction`, `Data/Landmark`, etc.) with compiled map data. |
| `inspect-poi` | Inspect `poi_in_state_speller_*.index` and `category_tree_wolverine_*.map` entries as JSON. |
| `semantics-check` | Audit OSM routing semantics against passenger-car rules and write `report.json` / `summary.txt`. |

See [docs/guides/compiling-a-card.md](docs/guides/compiling-a-card.md) for full CLI flags and examples, and [docs/README.md](docs/README.md) for the full documentation index.

## Releases

- **CLI Releases** ([`.github/workflows/release-cli.yml`](.github/workflows/release-cli.yml)): Triggered on `v*` tags or manually (`workflow_dispatch`). Publishes `open-gen2-maps-<version>.zip` and `.tar.gz` (requires Java 21+).
- **Monthly Map Releases** ([`.github/workflows/release-maps.yml`](.github/workflows/release-maps.yml)): Runs on the 1st of each month (or manually) to compile `NA` (`us-northeast`, `us-midwest`, `us-south`, `us-west`), `EU` (`great-britain`, `germany`, `france`), and `ANZ` (`australia-oceania`) archives ready to unzip onto a FAT32 SD card. Archives omit `SdCard.key`; you must supply your own `SdCard.key` matching your card's CID PSN.

## Known Hardware Limitation: `SdCard.key` and Card CID

Ford SYNC 2 head units reject any SD card without a valid `SdCard.key` at the card root. `SdCard.key` is a 256-byte RSA-2048/PKCS#1 v1.5 ciphertext of the card's decimal **Product Serial Number (PSN)** from its internal CID register. `open-gen2-maps` does **not** distribute cryptographic keys or generate `SdCard.key` files.

**Standard USB card readers cannot read the SD CID register** on Windows, macOS, or Linux because USB Mass Storage bridges do not expose raw SD commands. Reading the CID requires a native SD host controller:
- A laptop with a direct PCIe/MMC built-in SD slot (`/sys/block/mmcblk*/device/cid` on Linux),
- An Android device, or
- A microcontroller (e.g., Arduino/ESP32) wired to an SD breakout over SPI.

See [docs/architecture/sd-card-layout.md](docs/architecture/sd-card-layout.md#sdcardkey-cid-binding) for details.

## Legal & Scope Notes

- **Scope & Clean-Room Policy**: This repository tracks **original** research notes, Kaitai Struct schemas, and map-compilation software. It does **not** contain and must **never** contain Ford/Telenav copyrighted binaries, DLLs, official map data, cryptographic keys, or key-generation tools (local scratch copies under `samples/` are gitignored). The goal is interoperability with hardware you own using independently produced OpenStreetMap data—not distribution of Ford/Telenav IP. Format documentation is derived from static analysis of official SYNC 2 update packages (e.g., `EA5T-14D544-BA`) and donor card layouts.
- **Non-Affiliation & Trademarks**: This is an independent open-source project and is **not** affiliated with, endorsed by, or sponsored by Ford Motor Company, Telenav, HERE, Nuance, or Gracenote. All product names, trademarks, and registered trademarks (including `Ford`, `SYNC`, and `MyFord Touch`) belong to their respective owners and are used solely to identify hardware compatibility.
- **Safety & Warranty Disclaimer**: This software and any pre-compiled map databases are provided **"AS IS"**, without warranty of any kind, express or implied. Community-maintained OpenStreetMap data may contain errors, omissions, or outdated routing, speed-limit, or turn-restriction information. Always prioritize real-world road conditions, posted signage, and local traffic laws; do not interact with navigation controls while driving. You use this software and any generated map databases strictly at your own risk.
- **OpenStreetMap Data & Attribution**: Compiled map outputs are derived from OpenStreetMap data. Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), available under the Open Database License ([ODbL](https://opendatacommons.org/licenses/odbl/)).
- **Software License**: Source code, schemas, and documentation in this repository are licensed under the [MIT License](LICENSE).
