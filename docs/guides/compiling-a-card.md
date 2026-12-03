# Compiling a Navigation SD Card

This guide covers building the Java toolchain and running [`OpenSyncMapsCli`](../../java/src/main/java/org/opensyncmaps/compiler/cli/OpenSyncMapsCli.java) (`open-gen2-maps`) to compile OpenStreetMap data and optionally merge it with a donor card.

## 1. Build the CLI

Requires Java 21+ and Gradle:

```bash
gradle -p java test installDist
CLI=java/build/install/open-gen2-maps/bin/open-gen2-maps
"$CLI" --help
```

## 2. Optional: Audit OSM Routing Semantics

Before compiling a large extract, you can run `semantics-check` to inspect any unresolved access, one-way, or turn-restriction tags under strict passenger-car rules:

```bash
"$CLI" semantics-check \
  --osm wake-county.osm.pbf \
  --region NA \
  --report-dir /tmp/wake-semantics \
  --rocksdb
```

This prints a summary and writes `report.json` and `summary.txt` into `--report-dir`.

## 3. Compile an OSM Extract (`compile`)

### Small / County Extract (In-Memory)

```bash
"$CLI" compile \
  --osm wake-county.osm.pbf \
  --out /tmp/compiled-wake \
  --region NA \
  --state NC \
  --county Wake \
  --city Raleigh
```

### Large Region / State Extract (`--rocksdb` and `--streaming`)

For large `.osm.pbf` files, pass `--rocksdb` and `--streaming` so node coordinates, parsed OSM entities, AC accumulation, and POI/Lmore tables spill to disk rather than exhausting JVM heap:

```bash
"$CLI" compile \
  --osm north-carolina-latest.osm.pbf \
  --out /tmp/compiled-nc \
  --clip nc-boundary.geojson \
  --region NA \
  --state NC \
  --rocksdb \
  --streaming
```

> **Note:** Passing `--rocksdb` automatically enables `useStreaming` in `CardCompilerPipeline` (spilling parsed features via `RocksDbOsmSpillStore` and using `ExternalAcAccumulator`). Adding `--streaming` explicitly keeps the same behavior even with `InMemoryNodeStore`.

### All `compile` Flags

| Flag | Default | Description |
| --- | --- | --- |
| `--osm <file>` | *(required)* | Input `.osm` XML or `.osm.pbf` file. |
| `--out <dir>` | *(required)* | Output SD card root directory. |
| `--clip <geojson>` | *(none)* | Optional GeoJSON polygon/multipolygon clip boundary. |
| `--region <NA\|EU\|ANZ>` | `NA` | Target `RegionProfile` (`NAUC`, `EU`, `ANZ`). |
| `--subregion <str>` | `NA_UC` | `SubRegion=` value in `Version.txt`. |
| `--version <str>` | `OSM1` | `Version=` value in `Version.txt`. |
| `--date <YYYYMMDD>` | `20120813` | `Map=` date in `Version.txt` and `layer_info.txt`. |
| `--country <str>` | `USA` | Fallback country code. |
| `--state <str>` | `NC` | Fallback state/province code. |
| `--county <str>` | `Wake` | Fallback county name. |
| `--city <str>` | `Raleigh` | Fallback city when outside `admin_level=8` boundaries. |
| `--rocksdb` | `false` | Use `RocksDbNodeStore` + disk-backed streaming. |
| `--streaming` | `false` | Spill parsed entities to `RocksDbOsmSpillStore` and use external AC/POI/Lmore builders. |
| `--no-shortcuts` | `false` | Disable CH shortcut contraction (base `data.binary0` only). |
| `--strict-routing` | `false` | Abort with `RoutingSemanticsException` if any `semanticDiagnostics` occur. |
| `--report-dir <dir>` | `<out>.diagnostics` | Output directory for strict routing reports. |
| `--minimap-leaf-target <n>` | `256` | Target features per minimap quadtree leaf. |
| `--minimap-max-depth <n>` | `12` | Maximum minimap quadtree depth. |
| `--assets <dir>` | auto-detected `assets/` | Override repository `assets/` directory (`Images/`, `junction/`) copied into `Data/`. |

## 4. Merge with a Donor Card (`merge`)

To retain proprietary donor assets (`Nuance/`, `Gracenote/`, `Data/Landmark/`, `Data/WCities_Images/`) alongside your compiled map data, use `merge`. By default, `merge` uses the repository's `assets/Images/` and `assets/junction/` (falling back to `--donor` if `assets/` is unavailable); pass `--keep-donor-assets` to copy `Data/Images/` and `Data/junction/` from `--donor` instead.

```bash
"$CLI" merge \
  --donor /mnt/donor-sd \
  --compiled /tmp/compiled-wake \
  --target /mnt/target-sd \
  --keep-compiled-ac \
  --keep-compiled-poi
```

- Without `--keep-compiled-ac` / `--keep-compiled-poi`, `merge` copies `Data/ac` and `Data/tmdb` from `--donor`.
- `--assets <dir>`: Override the repository `assets/` directory used for `Data/Images/` and `Data/junction/`.
- `--keep-donor-assets`: Prefer `--donor`'s `Data/Images/` and `Data/junction/` over the repository `assets/` directory.
- `open-gen2-maps` does **not** distribute cryptographic keys or generate `SdCard.key`; you must supply your own `SdCard.key` matching the target SD card's CID PSN at the card root.
