# Documentation Index

Welcome to the `open-gen2-maps` technical documentation.

## Reading Guide

- **New to the project?** Start with [Architecture Overview](architecture/overview.md) and [Compiling a Card](guides/compiling-a-card.md).
- **Working on OSM tag conversion?** Read [OSM Tag Mapping](architecture/osm-mapping.md).
- **Preparing or inspecting an SD card?** Read [SD Card Layout](architecture/sd-card-layout.md).
- **Implementing or debugging binary codecs?** Consult the [Format Specifications](formats/lmore-graph.md) and [`schemas/README.md`](../schemas/README.md).
- **Running emulator/hardware verification?** See [Testing with CERF and Unicorn](guides/testing-with-cerf-and-unicorn.md) and [SYNC 2 Requirements Checklist](requirements.md).

## Architecture

| Document | Summary |
| --- | --- |
| [overview.md](architecture/overview.md) | End-to-end OSM → SD card compilation pipeline (`CardCompilerPipeline`) and runtime subsystems. |
| [osm-mapping.md](architecture/osm-mapping.md) | OSM tag → road classes, speeds, turn restrictions (`RoutingSemantics`), POI categories (`PoiCategoryCatalog`), and `admin_level=8` city resolution. |
| [sd-card-layout.md](architecture/sd-card-layout.md) | `Version.txt`, `part_no.txt`, `SdCard.key` CID binding, `md5manifest.txt`, and `Data/` directory tree. |

## Binary Formats

Each format specification follows a 6-section layout and links to the authoritative Kaitai Struct (`.ksy`) schemas in [`schemas/`](../schemas/) and Java codecs in [`java/`](../java/).

| Document | Covered Files |
| --- | --- |
| [lmore-graph.md](formats/lmore-graph.md) | `second_index.binary`, `data.binary0..N`, `shortcuts.binary`, `shortcuts_index.binary`, `Data/shortcut_weight/*_weight.binary` |
| [lmore-geometry-and-attributes.md](formats/lmore-geometry-and-attributes.md) | `shapes_points.binary`, `shapes_attribute.binary`, `cached_shape_point.binary`, `common_data.binary`, `tables.binary`, `Bits414` |
| [poi-tmdb.md](formats/poi-tmdb.md) | `poi_data_*.tmdb`, `<LANG>/*.tmdb`, `poi_*_speller_*.index`, `poi_*.dict`, `category_tree_wolverine_*.map` |
| [address-coding.md](formats/address-coding.md) | `Data/ac/ac.bin` |
| [minimap-mmd.md](formats/minimap-mmd.md) | `Data/minimap/D1_L*_0.mmd` |
| [traffic-and-adas.md](formats/traffic-and-adas.md) | `Data/traffic_data/*` and `Data/lmore_data/adas.binary` |

## Guides

| Document | Summary |
| --- | --- |
| [compiling-a-card.md](guides/compiling-a-card.md) | Running `open-gen2-maps compile` and `merge` (including `--streaming` and `--rocksdb`). |
| [testing-with-cerf-and-unicorn.md](guides/testing-with-cerf-and-unicorn.md) | JUnit/Kaitai tests, Unicorn ARM pre-boot probes, and headless CERF verification. |
