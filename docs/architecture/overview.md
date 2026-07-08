# Architecture Overview

`open-sync-maps` compiles OpenStreetMap (`.osm` XML or `.osm.pbf`) extracts into the multi-database directory layout expected by the Ford SYNC 2 (Wolverine) navigation engine (`NavMapPluginMyGlobal.dll` / `NavMapPluginMyEarly.dll`).

## End-to-End Compilation Pipeline

The orchestrator is [`CardCompilerPipeline.compile(CompileConfig)`](../../java/src/main/java/org/opensyncmaps/compiler/card/CardCompilerPipeline.java).

```mermaid
flowchart LR
    OSM[".osm / .osm.pbf<br/>(+ optional GeoJSON clip)"] --> Reader["OsmInputReader<br/>(InMemoryNodeStore or RocksDbNodeStore)"]
    Reader -->|"strict check"| Gate["RoutingSemantics.SemanticReport"]
    Reader -->|"minimapFeatures"| MMD["MinimapCompiler<br/>Data/minimap/D1_L*_0.mmd"]
    Reader -->|"roadSegments, turnRestrictions,<br/>addressPoints"| Lmore["LmoreShapesAndIndexBuilder<br/>Data/lmore_data/*"]
    Lmore -->|"eco/acc weights"| Weights["SyncCardPackager.writeShortcutWeights<br/>Data/shortcut_weight/*"]
    Lmore -->|"edgePlacements"| AC["AcBinBuilder / ExternalAcAccumulator<br/>Data/ac/ac.bin"]
    Reader -->|"pois + lookupCity"| POI["OsmPoiSynthesizer<br/>Data/tmdb/*"]
    Reader -->|"bounds + tierCounts"| Meta["SyncCardPackager<br/>Version.txt, part_no.txt, SdCard.key,<br/>layer_info.txt, manifest.txt, traffic_data"]
    Lmore & Meta --> MD5["SyncCardPackager.writeMd5Manifest<br/>lmore_data/md5manifest.txt"]
```

### Pipeline Stages

1. **Region Profile & Clipping**: `RegionProfile.fromRegionStrings(region, subRegion)` selects `NAUC` (`NA`), `EU`, or `ANZ`. Optional `--clip <geojson>` loads a `PreparedGeometry` in `1e-5` degree coordinates via `GeoJsonRegion.loadPreparedE5`.
2. **OSM Ingestion (`OsmInputReader`)**:
   - **Pass 1**: Scans relations (`type=route`, `multipolygon`, `boundary`/`admin_level=8`, `restriction*`) and nodes, populating `NodeCoordStore` (`InMemoryNodeStore` or `RocksDbNodeStore`) and collecting POIs and address points.
   - **Pass 2**: Streams ways against `NodeCoordStore`, splitting routable ways at junction vertices and turn-restriction `via` nodes, classifying road attributes via `RoutingSemantics`, resolving `admin_level=8` municipal boundaries, and extracting minimap geometries.
   - When `--streaming` or `--rocksdb` is enabled, `OsmInputReader` spills parsed features to `RocksDbOsmSpillStore` to bound heap usage on large regions.
3. **Strict Routing Gate (optional)**: With `--strict-routing`, if `dataset.semanticDiagnostics` is non-empty, `CardCompilerPipeline` writes `report.json` / `summary.txt` and aborts with `RoutingSemanticsException`.
4. **Root Metadata & `SdCard.key`**: `SyncCardPackager` writes `Version.txt`, `part_no.txt`, `DONTINDX.MSA`, and the 256-byte RSA-2048 `SdCard.key` for `--psn`.
5. **Minimap Pyramid (`MinimapCompiler`)**: Emits all 12 quadtree `.mmd` levels (`D1_L2_0.mmd`, `D1_L4_0.mmd`–`D1_L14_0.mmd`).
6. **Lmore Graph, Geometry & Attributes (`LmoreShapesAndIndexBuilder`)**: Builds `tables.binary`, `common_data.binary`, `shapes_points.binary`, `shapes_attribute.binary`, `cached_shape_point.binary`, `second_index.binary`, `data.binary0..N`, `shortcuts.binary`, and `shortcuts_index.binary`, plus `eco`/`acc` weight arrays.
7. **Support Files (`SyncCardPackager`)**: Emits `lmore_data/adas.binary` (11-byte absent stub), `lmore_data/layer_info.txt`, `Data/shortcut_weight/*`, and `Data/traffic_data/*` (empty valid DynamicSpeed/TMC structures).
8. **Address Coding (`AcBinBuilder` / `ExternalAcAccumulator`)**: Builds `Data/ac/ac.bin` linking country/state/city/street/ZIP tries and intersections/house points to Lmore `MapRefKey` placements. Uses `ExternalAcAccumulator` automatically when `--streaming` is set or `roadSegments.size() > 50_000`.
9. **POI Synthesis (`OsmPoiSynthesizer`)**: Builds `Data/tmdb/` (`poi_data_<suffix>.tmdb`, per-locale `*.tmdb`, `poi_<suffix>.dict`, `category_tree_wolverine_<suffix>.map`, and `poi_*_speller_<suffix>.index`).
10. **Checksums (`SyncCardPackager.writeMd5Manifest`)**: Hashes all files in `Data/lmore_data/` last into `lmore_data/md5manifest.txt`.

## Runtime Subsystems on SYNC 2

At runtime, the Flash HMI (`Nav.swf`) communicates with `NavMapPluginMyGlobal.dll` (or `NavMapPluginMyEarly.dll` on older builds):

| Subsystem | SD Card Data | Head Unit Role |
| --- | --- | --- |
| **Card Auth** | `SdCard.key`, `Version.txt` | Verified against the physical SD card's CID PSN before mounting map data. |
| **Map Rendering** | `Data/minimap/*.mmd` | Draws 2D/2.5D background roads, water, parks, buildings, and street/place labels across zoom levels. |
| **Routing & Guidance** | `Data/lmore_data/*`, `Data/shortcut_weight/*` | Contraction-hierarchies (CH) graph search (`data.binary0..N`), shortcut expansion (`shortcuts.binary`), geometry (`shapes_points.binary`), street names/phonemes/shields/house ranges (`shapes_attribute.binary`). |
| **Address Search** | `Data/ac/ac.bin` | Country/state/city/street/ZIP/house-number/intersection autocomplete and coordinate resolution. |
| **POI Search** | `Data/tmdb/*` | Category browsing, state/nearby/phone speller search, and spatial POI lookup. |
| **Traffic / ADAS** | `Data/traffic_data/*`, `lmore_data/adas.binary` | Historical/TMC speed profiles and Electronic Horizon (ADASIS v2) attributes (compiled as valid empty stubs by default). |
| **Donor-Only Assets** | `Nuance/`, `Gracenote/`, `Data/junction/`, `Data/Landmark/`, `Data/WCities_Images/`, `Data/Images/` | Voice ASR models, media metadata, junction view PNGs, 3D landmarks, and icons; preserved from a donor card via `open-sync-maps-kaitai merge`. |
