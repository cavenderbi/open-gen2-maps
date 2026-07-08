# Lmore Graph & Shortcuts

## 1. Header Metadata Block

- **SD Card Paths**:
  - `Data/lmore_data/second_index.binary`
  - `Data/lmore_data/data.binary0` (base graph) and `Data/lmore_data/data.binary1..N` (CH hierarchy levels)
  - `Data/lmore_data/shortcuts.binary`
  - `Data/lmore_data/shortcuts_index.binary`
  - `Data/shortcut_weight/*_weight.binary` (`eco` and `acc` per vehicle group)
- **Kaitai Schemas**:
  - [`schemas/lmore_second_index.ksy`](../../schemas/lmore_second_index.ksy)
  - [`schemas/lmore_data_shard.ksy`](../../schemas/lmore_data_shard.ksy)
  - [`schemas/lmore_shortcuts_stream.ksy`](../../schemas/lmore_shortcuts_stream.ksy)
  - [`schemas/lmore_shortcuts_index.ksy`](../../schemas/lmore_shortcuts_index.ksy)
  - [`schemas/shortcut_weight.ksy`](../../schemas/shortcut_weight.ksy)
- **Java Codecs**:
  - [`ShortcutsAndShardBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/ShortcutsAndShardBuilder.java)
  - [`RoadBodyCodec.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/RoadBodyCodec.java)
  - [`LmoreShapesAndIndexBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/lmore/LmoreShapesAndIndexBuilder.java)
  - [`Bigend128.java`](../../java/src/main/java/org/opensyncmaps/compiler/io/Bigend128.java)
- **Endianness / Compression**: Little-endian integers; inverse big-endian base-128 varints (`bigend128_u` / `bigend128_s`); zlib-compressed row table inside `shortcuts_index.binary`.
- **Status**: Fully decoded and compiled (verified against `A4`, `A12`, `F11`, `K8` and CERF routing).

## 2. Purpose & Role in Navigation

This group stores the **Contraction Hierarchies (CH) routing graph**:
- `second_index.binary` maps 64-bit quadtree cell keys to byte extents across `data.binary0..N`, `shapes_points.binary`, and `shapes_attribute.binary`.
- `data.binary0` holds the base road network (uncompressed edges + turn-restriction tails). `data.binary1..N` hold contracted shortcut layers with distance budgets and weight block references.
- `shortcuts.binary` stores the ordered sequence of child edge steps for each compressed shortcut, enabling recursive path expansion into base road segments.
- `shortcuts_index.binary` provides an inverse lookup from base roads (15-level quadtree section + row ID) to the shortcuts that traverse them.
- `Data/shortcut_weight/*_weight.binary` stores flat `u2le` eco/acceleration routing cost weights indexed by non-base shards.

## 3. High-Level Container Layout

```mermaid
flowchart LR
    SI["second_index.binary<br/>N x 32B index_record"] -->|"data_offset, data_length<br/>(family = 0)"| D0["data.binary0<br/>Base Graph Shards"]
    SI -->|"data_offset, data_length<br/>(family >= 1)"| DN["data.binary1..N<br/>Non-base CH Shards"]
    DN -->|"shortcut_base_offset + field_0x78"| SC["shortcuts.binary<br/>bigend128_u step_count + steps"]
    DN -->|"weight_start_entry + local_index"| SW["Data/shortcut_weight/*_weight.binary<br/>Flat u2le array"]
    D0 -->|"section + row_id (+0x44)"| SCI["shortcuts_index.binary<br/>Outer dir + zlib row_table"]
```

## 4. Record & Bit-Field Tables

### `second_index.binary` (`index_record`, 32 bytes)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `4B` (`u4`) | `key_lo` | Bits `5..0`: quadtree `depth` (`1..17` on A4/A12, `1..18` on F11). |
| `0x04` | `4B` (`u4`) | `key_hi` | Bits `31..30`: `reserved_top2` (`0`); bits `29..26`: `family` (`data.binary<family>`); bits `25..0`: `key_hi_masked` (quadtree path levels `1..13`, 2 bits/level MSB-first). |
| `0x08` | `4B` (`u4`) | `data_offset` | Byte offset in `data.binary<family>`. |
| `0x0C` | `4B` (`u4`) | `data_length` | Byte length in `data.binary<family>` (`0` = empty cell). |
| `0x10` | `4B` (`u4`) | `shapes_offset` | Byte offset in `shapes_points.binary` (`family == 0` only). |
| `0x14` | `4B` (`u4`) | `shapes_length` | Byte length in `shapes_points.binary`. |
| `0x18` | `4B` (`u4`) | `attr_offset` | Byte offset of zlib stream in `shapes_attribute.binary` (`family == 0` only). |
| `0x1C` | `4B` (`u4`) | `attr_length` | Compressed byte length in `shapes_attribute.binary`. |

### `data.binary0..N` Shard Header & Node Record

Non-base shards (`is_nonbase = (family != 0)`) prepend a `nonbase_preamble`:

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `4B` (`u4`) | `shortcut_base_offset` | Base byte offset in `shortcuts.binary` (`nonbase` only). |
| `0x04` | `var` | `weight_start_entry` | `bigend128_u` starting index in `*_weight.binary` (`nonbase` only). |
| `var` | `var` | `weight_entry_count` | `bigend128_u` number of `u2le` entries owned by this shard (`nonbase` only). |
| `+0x00` | `1B` (`u1`) | `raw_count` | Node count (`0` encodes `256`). |
| `+0x01` | `1B` (`u1`) | `raw_count_a` | Count of 1-byte offset cells. |
| `+0x02` | `1B` (`u1`) | `raw_count_b` | Count of 2-byte offset cells (remaining `count_c` are 3-byte). |
| `+0x03` | `1B` (`u1`) | `cutoff_flag` | Selectors `< cutoff_flag` include a `distance_budget` on base nodes. |

Each `node_record` contains:
- **Header**: 3-byte `base_node_hdr` (`family == 0`) or 4-byte `nonbase_node_hdr` (`family != 0`, where `owned_edges = b2 + b3`, `flag_bit6 = b0 & 0x80`, `flag_bit7 = b1 & 0x80`).
- **`edge_refs`**: `total_edges` × 2-byte descriptors (`flags`, `actual_body_len`).
- **`prefix_byte`**: packs `flag_bit6`/`flag_bit7` (base), `prefix_flag_a`, `prefix_flag_b`, and `budget_byte_len` (bits `3..0` base, `5..0` non-base).
- **`budget_bytes`** (optional): `level0_forward` (`bigend128_u`), `level0_backward_delta` (`bigend128_s`), and per-level `(forward_delta, backward_delta)` pairs.
- **`nonbase_coord_x` / `nonbase_coord_y`** (`nonbase` only): `bigend128_u` coordinates.
- **`owned_bodies`**: `owned_edges` variable-length road/shortcut bodies (`prefix0..2`, optional `record_delta`, canonical Huffman token from `tables.binary` table 3 or 4, cost/length/attributes, optional `length_ext`, and tail/association commands).
- **`incident_refs`**: `physical_ref_count` entries referencing edges owned by other nodes.

### `Data/shortcut_weight/*_weight.binary` (`weight_entry`, 2 bytes)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `2 * i` | `2B` (`u2le`) | `raw_word` | Unsigned 16-bit routing cost (`0..65535`). Bit 15 (`>= 32768`) or `0` triggers a cold block reload in native `0x104e33a0` / `0x104e3638`, then evaluates as unsigned `u2le`. |

**Decoded Example (`second_index.binary`)**:
A record with `key_lo = 0x00000011` (`depth = 17`), `key_hi = 0x04000000` (`family = (0x04000000 >> 26) & 0xf = 1`) selects `data.binary1` at `(data_offset, data_length)`, with `shapes_length = 0` and `attr_length = 0`.

## 5. Cross-File References & Invariants

- **Base vs. Non-base**: `shapes_offset`/`shapes_length` and `attr_offset`/`attr_length` are nonzero **only** on `family == 0` (`data.binary0`).
- **Shortcut Expansion**: A compressed edge body (`(prefix0 & 0x80) != 0`) resolves its step stream in `shortcuts.binary` at `shard.shortcut_base_offset + field_0x78`.
- **Weight Addressing**: Non-base edge headers supply a `u2le` `local_index`, addressing `2 * (weight_start_entry + local_index)` in `*_weight.binary`.
- **`layer_info.txt` Invariant**: Per-tier record counts in `lmore_data/layer_info.txt` must sum to the total record count in `second_index.binary`.

## 6. Known Gaps / Unpopulated Fields

- `second_index.binary`: `reserved_top2` (bits `63..62` of `key_hi`) is always `0` across all donor corpora (`A4`, `A12`, `F11`, `K8`).
- `shortcuts_index.binary`: In `open-sync-maps`, `shortcuts_index.binary` is emitted in valid format alongside `shortcuts.binary`; `RCM` eco/acc weights default to compiled shortcut weights.
