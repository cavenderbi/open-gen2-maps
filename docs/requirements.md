# SYNC 2 System Requirements & Acceptance Checklist

This checklist defines the end-to-end **"System Shall"** scenarios required on real **Ford SYNC 2 (MyFord Touch / MyLincoln Touch)** hardware before considering `open-gen2-maps` complete.

> **Legend:** `[x]` = verified on real SYNC 2 hardware; `[/]` = verified in CERF/emulator (pending real SYNC 2 hardware); `[ ]` = not yet verified or failing on real SYNC 2 hardware.

---

## 1. Card Mount, Integrity & Startup

- [x] **Card Recognition**: Head unit mounts the compiled SD card without `"Insert Nav SD Card"` or `"Navigation SD Card Fault"` errors (`Version.txt`, `part_no.txt`, `DONTINDX.MSA`, and user-supplied `SdCard.key`).
- [x] **Manifest & Checksum Validation**: `lmore_data/md5manifest.txt`, `lmore_data/manifest.txt`, and `lmore_data/layer_info.txt` pass `NavMapPlugin` startup checks.
- [ ] **Cold Boot & Resume**: Map state, last-known GPS position, and active route state survive ignition off/on cycles and SD card hot-reinsertion.

## 2. Minimap Rendering & Visual Clarity (`Data/minimap/*.mmd`)

- [x] **Multi-Zoom Pyramid**: All 12 LOD tiers (`D1_L2_0.mmd`, `D1_L4_0.mmd`–`D1_L14_0.mmd`) render cleanly across zoom levels without missing tiles or flicker.
- [x] **Feature & Label Legibility**: Roads, water, parks/landcover, buildings, rail, and street/city labels render clearly and accurately.
- [x] **2D / 3D View Modes**: 2D North-Up, 2D Heading-Up, and 3D perspective modes all render cleanly while driving.
- [x] **Route-Path Contrast**: Main road colors (e.g., green `highway` / primary / motorway tones) are visually distinct from the active navigation route highlight color.

## 3. Address Search & Destination Entry (`Data/ac/ac.bin`)

- [ ] **Full Hierarchical Entry**: Country → State/Province → City → Street → House Number autocomplete and map-pin placement work accurately.
- [ ] **ZIP / Postal Code Search**: Entering a postal code narrows city/street candidates accurately.
- [ ] **Intersection Search**: Entering two intersecting street names resolves to the correct junction coordinate.
- [x] **Map-Tap / Pin Destination**: Tapping an arbitrary road or point on the map reverse-geocodes the nearest street/city and allows `"Set as Destination"`.
- [x] **Recent / Favorites / Home**: Saved destinations persist and route reliably across restarts.

## 4. POI Search & Browse (`Data/tmdb/*`)

- [x] **Nearby POIs**: `"Nearby"` search around current GPS position returns distance-ordered results.
- [ ] **Near City / In-State POIs**: `"Near City"` / `"In State"` search resolves `poi_in_state_speller_*.index` and returns matching POIs (currently failing on hardware).
- [ ] **Name & Phone Speller**: Typing a POI name (e.g., `"Waffle House"`) or phone number returns matching entries via `poi_near_by_speller_*` and `poi_phone_name_speller_*`.
- [/] **Category Browsing**: Browsing `category_tree_wolverine_*.map` populates subcategories and items in the active UI language (`ENG`, `FRE`, `SPA`, etc.) (verified in CERF).
- [ ] **Along-Route POIs**: Searching for fuel/food along an active route returns on-route/near-route detours.

## 5. Routing & Path Calculation (`Data/lmore_data/*`, `Data/shortcut_weight/*`)

- [x] **Short Local Route (< 5 km)**: Destination entry computes a valid route without failing or hanging.
- [/] **Medium Metro / Inter-City Route (20–100 km)**: Exercises base and mid-level CH shortcuts (verified in CERF).
- [ ] **Long Cross-State / Cross-Region Route (500+ km)**: Exercises upper `data.binary1..N` CH tiers.
- [ ] **Route Preferences & Avoidances**: `Fastest`, `Shortest`, and `Eco` (`eco_weight.binary` / `acc_weight.binary`) plus `Avoid Toll Roads`, `Avoid Highways`, and `Avoid Ferries` produce distinct, valid routes.
- [ ] **Turn Restrictions & One-Ways**: Routes obey `no_left_turn`, `no_right_turn`, `no_u_turn`, `only_straight_on`, and one-way/motorway directionality.
- [ ] **Multi-Waypoint / Detour**: Adding waypoints or triggering `"Detour"` recalculates cleanly.

## 6. Turn-by-Turn Guidance & Active Navigation

- [ ] **Map Matching & GPS Lock**: Vehicle cursor snaps cleanly to the driven road segment without jumping onto parallel service roads or opposite carriageways.
- [ ] **Maneuver Callouts & Banners**: Next-turn distance, turn icon, roundabout exit number, and street-name/highway-shield banners (`shapes_attribute.binary`) display accurately before each maneuver.
- [ ] **Voice / TTS Guidance**: Spoken turn prompts play at appropriate distances without garbled phonemes or crashes.
- [ ] **Off-Route Rerouting**: Deliberately missing a turn triggers a fast, valid reroute.
- [ ] **Arrival & Completion**: Reaching the destination announces arrival and cleanly ends active guidance.

## 7. Region Dialects, Donor Merge & Head-Unit Variants

- [ ] **Region Profiles**: `NA` (`NA_UC`), `EU` (`EU`), and `ANZ` (`ANZ`) builds work on their respective SYNC 2 regional APIMs.
- [ ] **Donor Asset Merge (`open-gen2-maps merge`)**: Merging `Nuance/`, `Gracenote/`, `Data/junction/`, `Data/Landmark/`, and `Data/WCities_Images/` preserves voice destination entry and junction/landmark views.
- [ ] **APIM Software Variant**: Verified on target `NavMapPluginMyGlobal.dll` builds (`NavMapPluginMyEarly.dll` is out of scope).

## 8. Scale, File-System & Build Reliability

- [ ] **Release Matrix Compiles**: All regions in [`.github/workflows/release-maps.yml`](../.github/workflows/release-maps.yml) (`us-northeast`, `us-midwest`, `us-south`, `us-west`, `great-britain`, `germany`, `france`, `australia-oceania`) compile without shard overflow or OOM.
- [ ] **Continental Scale (Full North America)**: Full `north-america-latest.osm.pbf` compiles cleanly within memory and FAT32 (`< 4 GiB` per file) limits.
