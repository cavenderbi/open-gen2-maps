# Minimap Quadtree Container (`.mmd`)

## 1. Header Metadata Block

- **SD Card Paths**: `Data/minimap/D1_L2_0.mmd`, `Data/minimap/D1_L4_0.mmd`–`Data/minimap/D1_L14_0.mmd` (12 levels)
- **Kaitai Schema**: [`schemas/minimap_mmd.ksy`](../../schemas/minimap_mmd.ksy)
- **Java Codec**: [`MinimapCompiler.java`](../../java/src/main/java/org/opensyncmaps/compiler/mmd/MinimapCompiler.java)
- **Endianness / Compression**: Little-endian; nibble-packed delta coordinate streams (no zlib).
- **Status**: Fully decoded and compiled (all 12 levels verified in CERF with zoom, pan, and UTF-8 labels).

## 2. Purpose & Role in Navigation

The `.mmd` pyramid renders the **2D/2.5D background map** in the SYNC 2 UI across 12 zoom tiers (`L2` through `L14`, omitting `L3`; note `D1_L2_0.mmd` declares `declared_level = 3` in its header). Each file is a spatial quadtree indexing vector features—roads, railways, water polygons, parks/forests, buildings, and place/road labels—with bounding-box culling at both the quadtree node and section levels.

## 3. High-Level Container Layout

```mermaid
flowchart LR
    Hdr["136B Header<br/>'Mini Map Data Engine0.91/2'"] --> Res["Resident Nodes<br/>resident_nodes x 30B (or 34B)"]
    Res --> Lazy["Lazy Directory Nodes<br/>(total_nodes - resident_nodes)"]
    Res & Lazy -->|"content_offset, span"| Leaf["Leaf Envelopes<br/>section_count + section_descriptors"]
    Leaf -->|"rel_offset"| Sec["section_record<br/>metadata + nibble coord_stream"]
```

## 4. Record & Bit-Field Tables

### File Header (136 bytes)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `23B` | `magic_prefix` | ASCII `"Mini Map Data Engine0.9"`. |
| `0x17` | `1B` (`u1`) | `version_char` | `'1'` (v0.91, 30B nodes, `u4` offsets) or `'2'` (v0.92, 34B nodes, `u8` offsets). |
| `0x18` | `76B` | `reserved` | Zero-padded reserved bytes. |
| `0x64` | `24B` | `build_timestamp` | NUL-terminated ASCII timestamp. |
| `0x7C` | `2B` (`u2`) | `unknown_u0` | Always `9` on donor cards (discarded by `0x1021588c`). |
| `0x7E` | `2B` (`u2`) | `declared_level` | Pyramid level (`3` in `D1_L2_0.mmd`; matches filename otherwise). |
| `0x80` | `4B` (`u4`) | `total_nodes` | Total quadtree nodes; `payload_origin = 136 + total_nodes * node_stride`. |
| `0x84` | `4B` (`u4`) | `resident_nodes` | Initial resident nodes loaded at open. |

### `node_entry` (30 bytes in v0.91 / 34 bytes in v0.92)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `4B` (`u4`) | `first_child` | Index of first child node in `all_nodes`. |
| `0x04` | `2B` (`s2`) | `child_count` | Number of children (`0` for leaf). |
| `0x06` | `4B` / `8B` | `content_offset` | `u4` (v0.91) or `u8` (v0.92). `0xFFFFFFFF` (`u4`) / `0xFFFFFFFFFFFFFFFF` (`u8`) marks a branch node; otherwise offset relative to `payload_origin`. |
| `+0x04/+0x08` | `16B` (`4×s4`) | `south, west, north, east` | Bounding box in `1e-5` degrees. |
| `+0x14/+0x18` | `4B` (`u4`) | `span` | Leaf payload byte length, or lazy subtree node count for depth-8 branches. |

### `section_record` Geometry

Each leaf envelope lists `section_count` (`u2`) × `20B` `section_descriptor` entries (`rel_offset` + `4×s4` bbox). Each `section_record` has `u2 meta_len`, `section_metadata` (type `"R"` road/line, `"L"` polygon/land, `"T"` label, `"P"` point, plus style/priority/UTF-8 label), and `geometry_bytes`:
- Each ring begins with `u2 coord_count` (`2 * point_count`), followed by nibble-packed deltas (high nibble first; bit `3` = sign, nibbles `0..7` LSB-first).

**Decoded Example (`payload_origin`)**:
In a v0.91 `.mmd` file with `total_nodes = 100`, `payload_origin = 136 + 100 * 30 = 3136` (`0x0C40`). A leaf with `content_offset = 0` and `span = 251` occupies bytes `[3136, 3387)`.

## 5. Cross-File References & Invariants

- **Self-Contained Pyramid**: `.mmd` files do not cross-reference `lmore_data/` or `ac.bin`; they are keyed purely by `1e-5` degree coordinates.
- **FAT32 Size Limit**: `MinimapCompiler` enforces `MAX_U32_OFFSET` (`0xfffffffe`) and `FAT32_MAX_BYTES` (`0xffffffff`) on v0.91 `.mmd` outputs.

## 6. Known Gaps / Unpopulated Fields

- `unknown_u0` (`9`) and `reserved[76]` at header offset `0x18`: `unknown_u0` is read and discarded at `0x1021588c`; `reserved` is unread.
- `MinimapCompiler` emits v0.91 (30-byte nodes); v0.92 (34-byte `u8` offsets, used on F11 EU) is supported in `minimap_mmd.ksy` for parsing.
