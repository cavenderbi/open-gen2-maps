# POI & TMDB Databases

## 1. Header Metadata Block

- **SD Card Paths**:
  - `Data/tmdb/poi_data_{nauc,eu,anz}.tmdb` (master POI database, `PF`)
  - `Data/tmdb/<LANG>/<cat>.tmdb` (per-locale spatial indexes, `PI`, e.g., `ENG/0.tmdb`)
  - `Data/tmdb/poi_in_state_speller_{nauc,anz}.index`
  - `Data/tmdb/poi_near_by_speller_{nauc,anz}.index`
  - `Data/tmdb/poi_phone_name_speller_nauc.index`
  - `Data/tmdb/poi_{nauc,eu,anz}.dict`
  - `Data/tmdb/category_tree_wolverine_{nauc,eu,anz}.map`
- **Kaitai Schemas**:
  - [`schemas/tmdb_container.ksy`](../../schemas/tmdb_container.ksy)
  - [`schemas/poi_master_record.ksy`](../../schemas/poi_master_record.ksy)
  - [`schemas/poi_speller_index.ksy`](../../schemas/poi_speller_index.ksy)
  - [`schemas/poi_dict.ksy`](../../schemas/poi_dict.ksy)
  - [`schemas/poi_category_tree.ksy`](../../schemas/poi_category_tree.ksy)
- **Java Codecs**:
  - [`OsmPoiSynthesizer.java`](../../java/src/main/java/org/opensyncmaps/compiler/poi/OsmPoiSynthesizer.java)
  - [`TmdbContainerAndMasterBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/poi/TmdbContainerAndMasterBuilder.java)
  - [`PoiSpellerIndexBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/poi/PoiSpellerIndexBuilder.java)
  - [`PoiDictAndTreeBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/poi/PoiDictAndTreeBuilder.java)
  - [`PoiInspector.java`](../../java/src/main/java/org/opensyncmaps/compiler/poi/PoiInspector.java)
- **Endianness / Compression**: Little-endian; `poi_*_speller_*.index` uses `8192`-byte independently zlib-compressed pages; `.tmdb` files end with a 16-byte MD5 footer.
- **Status**: Fully decoded and compiled across `NAUC`, `EU`, and `ANZ` dialects.

## 2. Purpose & Role in Navigation

The `Data/tmdb/` subsystem powers all POI browsing and search:
- `poi_data_<suffix>.tmdb` (`PF`) stores the master POI records (coordinates, names, addresses, phone numbers, categories) and inverted/spatial indexes.
- `<LANG>/*.tmdb` (`PI`) provides per-language `GridIndexEx` spatial indexes opened on demand (e.g., `/LLT/0.tmdb` at boot, `/ENG/*.tmdb` during City/State lookups).
- `poi_*_speller_*.index` provides paged zlib-compressed prefix tries for **In-State**, **Nearby**, and **Phone/Name** voice and keyboard search.
- `poi_*.dict` maps UTF-8 characters to 1-based speller symbol IDs.
- `category_tree_wolverine_*.map` defines the category hierarchy, per-category search radius in miles, and localized category labels.

## 3. High-Level Container Layout

```mermaid
flowchart LR
    CAT["category_tree_wolverine_*.map<br/>Categories + Radius + Labels"] -->|"category_id"| SP["poi_*_speller_*.index<br/>0xFE46B546 Paged Zlib Trie"]
    DICT["poi_*.dict<br/>UTF-8 char -> symbol_id"] -->|"symbol_id"| SP
    SP -->|"poi_id postings"| PF["poi_data_*.tmdb (PF)<br/>0xFEDMT Master POI Records"]
    PI["<LANG>/*.tmdb (PI)<br/>0xFEDMT GridIndexEx"] -->|"poi_id"| PF
```

## 4. Record & Bit-Field Tables

### `.tmdb` Envelope (`tmdb_container.ksy`, 30-byte header)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `4B` | `magic` | `0xFE 0x44 0x4D 0x54` (`\xFEDMT`). |
| `0x04` | `12B` (`3×u4`) | `header_unknown_words` | Stock `[0x01000000, 0x01000000, 0]`. |
| `0x10` | `4B` (`u4`) | `header_size_minus_4` | Stock `28` (`0x1c`). |
| `0x14` | `4B` (`u4`) | `feature_table_offset` | Absolute offset of `outer_feature_table` (stock `30`). |
| `0x18` | `4B` (`u4`) | `footer_offset` | Absolute offset of 16-byte raw MD5 over `[0, footer_offset)` (`EOF - 16`). |
| `0x1C` | `2B` (`u2`) | `reserved_zero` | Always `0`. |

Each `outer_feature_entry` is 20 bytes (`char[16]` ASCII name `"PI"`, `"PF"`, or `"SC"` + `u4 section_offset`), pointing to a `section_root` with microdegree (`1e-6` deg) `s4` bounding box, `feature_vectors_offset`, and `trailing_index_offset` (`SpatialIndexTwoLevel`).

### `poi_*_speller_*.index` (`poi_speller_index.ksy`)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `4B` | `magic` | `0xFE46B546` (`46 B5 46 FE` LE). |
| `0x04` | `4B` (`u4`) | `directory_offset` | Absolute offset of trailing `file_directory`. |
| `0x08` | `4B` (`u4`) | `stream_length` | Logical decompressed stream length (`<= page_count * page_size`). |
| `0x0C` | `4B` (`u4`) | `page_size` | `8192` bytes per page. |
| `0x10` | `4B` (`u4`) | `page_count` | Number of zlib-compressed pages. |
| `0x14` | `4*(page_count+1)` | `raw_page_offsets` | Cumulative offsets relative to byte `8`. |

### `poi_*.dict` (`poi_dict.ksy`) & `category_tree_wolverine_*.map` (`poi_category_tree.ksy`)

- `poi_*.dict`: `u4 body_size` followed by `[strz UTF-8 char][u4 symbol_id]` in ascending Unicode codepoint order.
- `category_tree_wolverine_*.map`: 16-byte header `[num_categories, num_languages, first_language_offset, max_language_len]`, `12B` language descriptors, `12B` category rows (`category_id`, `search_radius_miles`, `num_children`, `child_offset_rel16`), `u2` child index pool, and UTF-8 language string blocks.

**Decoded Example (`category_tree_wolverine_*.map`)**:
`category_id = 32` (`Fuel`) has `search_radius_miles = 25`, `num_children = 0`; `category_id = 65535` (`ROOT_CATEGORY_ID`) has `search_radius_miles = 0` and `children[]` listing top-level category row indices.

## 5. Cross-File References & Invariants

- **Dialect Alignment**: `RegionProfile` enforces matching suffixes (`nauc`, `eu`, `anz`) and attribute vector counts (`14` for `NAUC`, `12` for `EU`, `11` for `ANZ`) across `poi_data_*.tmdb`, speller indexes, `.dict`, and `.map`.
- **Symbol Bijection**: Speller trie edge labels use the exact `1..N` `symbol_id` values defined in `poi_*.dict`.
- **Integrity**: Every `.tmdb` file must have a valid 16-byte MD5 over `[0, footer_offset)` at `EOF - 16`.

## 6. Known Gaps / Unpopulated Fields

- **Rich DynamicData**: `poi_master_record.ksy` documents `DynamicData` (`wx_area`, ski area, extended attributes) present in donor `PF` files; OSM synthesis populates core POI attributes (name, category, coordinates, city/state/street/phone).
- **Phone Speller in EU/ANZ**: Donor `ANZ`/`EU` corpora omit `poi_phone_name_speller_*.index` (`NAUC` only).
