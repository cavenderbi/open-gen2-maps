# Lmore Geometry, Attributes, Common Data & Codebooks

## 1. Header Metadata Block

- **SD Card Paths**:
  - `Data/lmore_data/shapes_points.binary`
  - `Data/lmore_data/shapes_attribute.binary`
  - `Data/lmore_data/cached_shape_point.binary`
  - `Data/lmore_data/common_data.binary`
  - `Data/lmore_data/tables.binary`
- **Kaitai Schemas**:
  - [`schemas/lmore_shapes_points.ksy`](../../schemas/lmore_shapes_points.ksy)
  - [`schemas/lmore_shapes_attribute_zlib.ksy`](../../schemas/lmore_shapes_attribute_zlib.ksy)
  - [`schemas/lmore_shapes_attribute.ksy`](../../schemas/lmore_shapes_attribute.ksy)
  - [`schemas/lmore_cached_shape_point.ksy`](../../schemas/lmore_cached_shape_point.ksy)
  - [`schemas/lmore_common_data.ksy`](../../schemas/lmore_common_data.ksy)
  - [`schemas/lmore_tables.ksy`](../../schemas/lmore_tables.ksy)
- **Java Codecs**:
  - [`LmoreShapesAndIndexBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/LmoreShapesAndIndexBuilder.java)
  - [`Bits414Codec.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/Bits414Codec.java)
  - [`CachedShapePointCodec.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/CachedShapePointCodec.java)
  - [`LmoreCommonDataBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/LmoreCommonDataBuilder.java)
  - [`LmoreTablesBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/LmoreTablesBuilder.java)
  - [`CanonicalHuffmanTable.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/CanonicalHuffmanTable.java)
- **Endianness / Compression**: Little-endian headers; MSB-first canonical Huffman bitstreams (`tables.binary` / `Bits414`); zlib-compressed `shapes_attribute.binary` extents.
- **Status**: Fully decoded and compiled (verified against `A4`, `A12`, `F11`, `K8` and CERF guidance/house-number display).

## 2. Purpose & Role in Navigation

- `shapes_points.binary` stores polyline vertex geometry per base quadtree cell using a per-extent reference-point pool and delta-encoded chunks.
- `cached_shape_point.binary` stores full-precision cached polylines for long roads (`raw_length > 9999`) that overflow inline road-body length limits.
- `shapes_attribute.binary` stores zlib-compressed per-cell road names, ASR phonemes, recursive `admin_tag_list` (country/state/county/city/ZIP), route shields, speed limits, and `Bits414` house-number ranges.
- `common_data.binary` is the 10-section global lookup container (timezones, calendar ASTs, directional speed strings, languages, admin/postal schemas, road shields, attribute flags, endpoint classes).
- `tables.binary` holds 5 canonical Huffman codebooks used to decode `Bits414` house ranges (Tables `0..2`) and road-body attributes (Tables `3..4`).

## 3. High-Level Container Layout

```mermaid
flowchart LR
    SI["second_index.binary<br/>(family == 0)"] -->|"shapes_offset, shapes_length"| SP["shapes_points.binary<br/>ref_point_pool + chunks"]
    SI -->|"attr_offset, attr_length"| SA["shapes_attribute.binary<br/>zlib -> lmore_shapes_attribute"]
    SA -->|"Bits414 + road attributes"| TB["tables.binary<br/>5 Canonical Huffman Tables"]
    SA -->|"time_rule, lang, admin schemas"| CD["common_data.binary<br/>10 Global Lookup Sections"]
    D0["data.binary0<br/>(raw_length > 9999)"] -->|"length_ext offset"| CSP["cached_shape_point.binary<br/>stream_len + delta pairs"]
```

## 4. Record & Bit-Field Tables

### `shapes_points.binary` `chunk_header` & `type_byte`

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `1B` (`u1`) | `type_byte` | Bitfield controlling chunk encoding (see below). |
| `0x01` | `1B` (`u1`) | `value_and_delta_flag` | Bit 7: `has_delta`; bits `6..0`: `road_ordinal` (`0x7f` = escape to `escaped_value` `u1`). |
| `var` | `1B` (`u1`) | `extra` | Supplies `vec1[extra]` when `is_pool_first_pt` is set and `tag_nonzero == false`. |
| `var` | `var` | `key` (+ optional `delta`) | `bigend128_u` key (+ `bigend128_s` delta if `has_delta`). |

`type_byte` bits:

| Bits | Field | Encoding / Notes |
| --- | --- | --- |
| `1..0` | `low2` | `0` = inline `key_delta + key`; `1/2/3` = pool-terminated endpoint + 1B `continuation`. |
| `2` | `has_point_count` | `1` = read `bigend128_u point_count` (`raw_points = point_count + 2`); `0` = 2 points. |
| `3` | `is_pool_first_pt` | `1` = start from pool; `0` = read `leading_delta`, `corner_index`, `trailing_index`. |
| `5..4` | `corner_selector` | 2-bit extent corner anchor selector when `bit 3 == 0`. |
| `6` | `pool_index_extend` | Adds `+256` to `pool_index` on `vec2`. |
| `7` | `is_shared_multi_road` | `0` = single-road chunk; `1` = shared multi-road boundary split. |

### `shapes_attribute.binary` Decompressed Record (`lmore_shapes_attribute`)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `1B` (`u1`) | `time_rule_index` | Index into `common_data.binary` Section 0. |
| `0x01` | `1B` (`u1`) | `default_name_val` | Default language code for segments & admin tags. |
| `0x02` | `1B` (`u1`) | `default_phoneme_val` | Default phoneme language code. |
| `0x03` | `var` | `declared_segment_section_len` | `bigend128_u`; if nonzero, followed by `seg_section` (names + phoneme bitmap). |
| `var` | `var` | `admin_leading_value` | `bigend128_u`; nonzero enables `admin_section` (country, recursive `admin_tag_list`, ZIPs) + deduplicated `tail_entry_count` schema-driven 21-slot tail entries + `[len][body]` trailing payloads (`0x8008` unnamed, `0xc01b` named, `0xc01a` named + `trailing_bit_branch` `kind=2` route shield into `common_data` Section 7, with `bit3_varint` selecting the per-edge `admin_tail_idx`). |

### `Bits414` House-Number & Street-Name Codec (`Bits414Codec`)

- Byte 0: `element_count` (`u8`, `0..255`).
- Each element starts with an MSB-first canonical Huffman symbol from `tables.binary` Table 0 (`TableSymbol` with 12-bit `flags[]`):
  - `flags[11] == 1`: Numeric house-number ranges (`leftStart..leftEnd`, `rightStart..rightEnd`) encoded as base + deltas via Tables `0`/`1`/`2` with `bigend128_s` escapes.
  - `flags[11] == 0`: Length-counted UTF-8 text endpoints (`{5=LS, 6=RS, 8=LE, 9=RE}`) for alphanumeric house numbers.
  - `flags[10] == 1`: Appends `additionalKind7Ref` (`bigend128_u`) referencing a route-shield/secondary label in `seg_section`.
  - Explicit-name mode (`bit4=1, bit14=0`) carries an explicit street name index; inherited mode (`bit14=1`) inherits from the parent road.

### `common_data.binary` Header & 10 Sections

Header: `10` × `8B` `section_hdr` (`u4 count`, `u4 len_bytes`) = `0x50` bytes (`MyGlobal`; `0x48` / 9 sections on `MyEarly`).
Sections: `0` Timezone rules, `1` Calendar ASTs, `2` Speed strings (`<v>%VD=1/2/3`), `3` Literal langs, `4` Vocal langs, `5` Admin schemas (19B/rec), `6` Postal schemas (6B/rec), `7` Road shields (`01CCCSSSSSS`), `8` Attr flags (`u2`), `9` Endpoint classes (`3B/rec`).

## 5. Cross-File References & Invariants

- **Huffman Table Roles**: `tables.binary` always contains exactly 5 `huffman_table` blocks (`0..2` for `Bits414` numeric/symbol coding, `3` for uncompressed road headers, `4` for compressed road headers).
- **Schema-Driven Admin Tail**: The 21-slot attribute tail in `shapes_attribute.binary` is sized dynamically by `common_data.binary` Sections 5 and 6.
- **Cached Shape Overflow**: When a road's `raw_length > 9999`, `data.binary0` stores a `length_ext` offset into `cached_shape_point.binary`.

## 6. Known Gaps / Unpopulated Fields

- **F11 ADASIS `bit9` extension**: `lmore_shapes_attribute.ksy` models the EU `f11_bit9_extension` (slope, curvature, heading change) found on F11; `open-gen2-maps` does not populate ADASIS geometric profiles from OSM.
- **Phonemes**: `seg_section` supports phoneme bitmaps and UTF-8/phoneme strings, though OSM inputs typically do not supply ASR phoneme transcriptions.
