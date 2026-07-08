# OSM Tag Mapping

This document describes how [`OsmInputReader`](../../java/src/main/java/org/opensyncmaps/compiler/osm/OsmInputReader.java), [`RoutingSemantics`](../../java/src/main/java/org/opensyncmaps/compiler/routing/RoutingSemantics.java), [`TurnRestrictionCompiler`](../../java/src/main/java/org/opensyncmaps/compiler/routing/TurnRestrictionCompiler.java), and [`PoiCategoryCatalog`](../../java/src/main/java/org/opensyncmaps/compiler/poi/PoiCategoryCatalog.java) translate OpenStreetMap tags into native SYNC 2 structures.

## 1. Passenger-Car Access & Directionality (`RoutingSemantics`)

### Access (`resolveAccess`)

Access tags are evaluated in priority order: `motorcar` → `motor_vehicle` → `vehicle` → `access`.

| Tag Value | Decision | Notes |
| --- | --- | --- |
| `yes`, `permissive`, `designated` | `ALLOW` | Way is routable. |
| `no`, `agricultural`, `forestry`, `private`, `customers`, `delivery` | `DENY` | Excluded from passenger-car routing. |
| `destination` | `JOURNEY_DEPENDENT` (or `UNRESOLVED` in strict mode) | Soft gate when `Policy.allowDestinationAccess()` is true. |
| *(absent)* | `ALLOW` if `highway` is drivable | Drivable: `motorway`, `trunk`, `primary`, `secondary`, `tertiary` (plus `*_link`), `unclassified`, `residential`, `living_street`, `service`, `road`. |

### One-Way & Roundabout Handling (`planDirection`, `splitClosedRoundaboutWay`)

- Explicit `oneway`: `yes`/`true`/`1` → forward only; `-1`/`reverse` → reverse only; `no`/`false`/`0` → bidirectional.
- Missing `oneway` (controlled by `RoutingSemantics.Policy.forRegion(RegionProfile)`):
  - `junction=roundabout` or `junction=circular`: implicit one-way forward (throws in `Policy.strict()`).
  - `motorway` / `motorway_link`: implicit one-way forward (throws in `Policy.strict()`).
  - `trunk_link`: implicit one-way forward in `EU` and `ANZ` (bidirectional in `NAUC` unless tagged).
  - `trunk` in `EU` with `motorroad=yes` and `dual_carriageway=yes`: implicit one-way forward.
- **Closed roundabouts**: `splitClosedRoundaboutWay` splits closed roundabout rings at all junction vertices (or at the midpoint if only one junction exists) so Wolverine never receives closed self-loop edges.

## 2. Road Classification, Speeds & Route Shields

### Native 4-Byte Road Attribute Tuple (`RoutingSemantics.classifyRoad`)

| OSM `highway` | `roadType` | `priority` | `subType` |
| --- | --- | --- | --- |
| `motorway`, `motorway_link` | `0` | `1` | `3` (`_link`), `1` (main), `0` (`roundabout`/`circular`) |
| `trunk`, `trunk_link` | `1` | `1` | `3` / `1` / `0` |
| `primary`, `primary_link` | `2` | `2` | `3` / `1` / `0` |
| `secondary`, `secondary_link` | `3` | `2` | `3` / `1` / `0` |
| `tertiary`, `tertiary_link` | `4` | `3` | `3` / `1` / `0` |
| `unclassified` | `5` | `4` | `1` / `0` |
| `residential`, `living_street` | `6` | `4` | `1` / `0` |
| `service`, `road` | `7` | `4` | `1` / `0` |

> **Roundabout invariant:** `classifyRoad` forces `subType = 0` (and avoids `roadType = 8`) on roundabouts so native `TemplateRoundAbout::match` (`0x105d9148`) and `RotaryExitProcessor` (`0x105d2634`) emit enter/exit roundabout maneuver cues.

### Speed Limits & Regional Defaults (`parseMaxSpeedKmh`, `defaultSpeedKph`)

- `maxspeed` supports `mph` (converted via `round(mph * 1.60934)`), `km/h` / `kmh`, or bare numeric km/h (clamped to `1..255`).
- When `maxspeed` is absent, `defaultSpeedKph(highway, region)` supplies jurisdiction defaults:
  - **EU**: `motorway=130`, `trunk=120`, `primary=100`, `secondary`/`tertiary`/links `=80`, `residential`/`unclassified=50`, `service=30`, `living_street=20`.
  - **ANZ**: `motorway=110`, `trunk=100`, `primary`/`secondary`/`motorway_link`/`trunk_link=80`, `primary_link`/`secondary_link`/`tertiary=60`, `residential`/`unclassified=50`, `service=30`, `living_street=20`.
  - **NAUC**: `motorway=105`, `trunk`/`primary=80`, `motorway_link`/`trunk_link=70`, `secondary`/`primary_link=65`, `tertiary`/`secondary_link=55`, `residential`/`unclassified=40`, others `=45`.
- Speeds map to `speedCategory` (`2..7`): `>=110`→2, `>=90`→3, `>=70`→4, `>=50`→5, `>=35`→6, `<35`→7.

### Route Shields (`classifyRouteRef`)

Semicolon-delimited `ref` tokens (from way `ref` or `type=route` relations) map to donor-confirmed shield IDs:
- `I <num>` → Interstate (`11364`)
- `US <num>` → US Highway (`11464`)
- `<ST> <num>` → US State/Territory Route (`US_STATE_ROUTE_SHIELD_IDS`, e.g., `NC` → `11596`, `CA` → `11568`)

## 3. Turn Restrictions (`TurnRestrictionCompiler`)

OSM `type=restriction` (and `restriction:*`) relations with `from` way, `via` node or way, and `to` way are compiled into per-edge tail association entries (`KIND_FROM=1`, `KIND_VIA=2`, `KIND_TO=3`), with `only_*` expanded into prohibitions on all non-allowed outgoing arms:

| Native Class Code | Meaning |
| --- | --- |
| `1` (`CLASS_NO_LEFT`) | Left-turn prohibition |
| `2` (`CLASS_TIMED_FORBID`) | Primary timed prohibition (calendar-gated) |
| `4` (`CLASS_GENERAL_FORBID`) | General / divided turn prohibition |
| `6` (`CLASS_SOFT_PENALTY`) | Soft turn/through penalty (`+600.0`) |
| `7` (`CLASS_BARRIER_FORBID`) | Degree-2 hard barrier |
| `8` (`CLASS_NO_U_TURN`) | `no_u_turn` / same-road reversal |
| `12` (`CLASS_ZONE_ESCAPE`) | Zone-escape gate |
| `14` (`CLASS_TIMED_ALLOW`) | Inverted calendar gate (allowed only when calendar active) |

## 4. POI Categories (`PoiCategoryCatalog`)

[`PoiCategoryCatalog.classifyOsmPoi`](../../java/src/main/java/org/opensyncmaps/compiler/poi/PoiCategoryCatalog.java) maps OSM tags (`amenity`, `shop`, `tourism`, `leisure`, `historic`, `man_made`, `natural`, `office`, `highway`, `barrier`, `healthcare`, `aeroway`) to **247** numeric category IDs (`1..247`, aligned with `Data/Images/POI_Category/<id>.png`), with `ROOT_CATEGORY_ID = 65535` and `FALLBACK_CATEGORY_ID = 153`.

## 5. City & Address Resolution (`admin_level=8`)

In [`OsmInputReader`](../../java/src/main/java/org/opensyncmaps/compiler/osm/OsmInputReader.java):
- Pass 1 indexes `boundary=administrative` + `admin_level=8` relations (with non-blank `name`) into a spatial `STRtree` (`cityBoundaryIndex`).
- Road segments without `addr:city` / `is_in:city` resolve their city by querying `cityBoundaryIndex` at their midpoint coordinate.
- Address points (`addr:housenumber` + `addr:street`) are collected from nodes, closed building ways, and `type=multipolygon` relations (using geometry centroids), and resolve missing `addr:city` against `cityBoundaryIndex` in Pass 2 (or lazily via `RocksDbOsmSpillStore` in streaming mode) before falling back to `--city` (`defaultCity`). POIs likewise resolve missing city via `OsmDataset.lookupCity(latE5, lonE5)`.
