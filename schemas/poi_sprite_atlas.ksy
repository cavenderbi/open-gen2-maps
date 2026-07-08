meta:
  id: poi_sprite_atlas
  title: Ford SYNC 2 (Wolverine) POI Sprite Atlas (0xe7 Metadata & 0xec PNG Trailer)
  endian: le
doc: |
  Sprite atlas metadata format (`0x000000e7`) used by Ford SYNC 2 (Wolverine)
  for POI icon sheets (`combined_poi_icons.png` / `combined_poi_icon_*.png`).

  Verified against `NavMapPluginMyGlobal.dll` (`0x101813dc` 0xe7 parser,
  `0x10181dc8` 0xec PNG trailer loader, `0x10182200` resource_plugin loader,
  `0x10157a7c` IEEE CRC-32), `NavMapPluginMyEarly.dll` (`0x10245210` 0xe7
  parser, `0x10246120` resource_plugin loader), `A12` & `K8`
  `Data/Images/combined_poi_icons.png`, `MyGlobal/ogl_map_engine_resources/
  combined_poi_icon_eu.png`, and all `0xe7` entries inside `MyGlobal` and
  `MyEarly` `resource_plugin.bin`.

  Two packaging variants share the exact same `atlas_metadata` body:
  1. Standalone `0xe7` metadata blobs inside `resource_plugin.bin` (magic
     `0x000000e7` at offset 0).
  2. PNG-wrapped sprite atlases (`\x89PNG\r\n\x1a\n...IEND` + zero-byte
     padding + `atlas_metadata` + duplicate 236-byte `0xec` `eof_anchor`
     header at `EOF - 0xec`). The native loader reads `total_size` at
     `EOF - 8` (`eof_anchor + 0xe4`) and seeks to `EOF - 0xec - total_size`.
seq:
  - id: magic_peek
    type: u4
    doc: First 4 bytes (`0x474e5089` for PNG-wrapped atlas, `0x000000e7` for standalone metadata).
  - id: png_magic_rest
    contents: [0x0d, 0x0a, 0x1a, 0x0a]
    if: is_png
  - id: png_chunks
    type: png_chunk
    repeat: until
    repeat-until: _.chunk_type == "IEND"
    if: is_png
instances:
  is_png:
    value: magic_peek == 0x474e5089
  is_raw_atlas:
    value: magic_peek == 0xe7
  eof_anchor:
    pos: _io.size - 236
    size: 236
    type: atlas_header
    if: is_png
    doc: Duplicate 236-byte (`0xec`) `atlas_header` anchored at `EOF - 0xec`.
  metadata_offset:
    value: _io.size - 236 - eof_anchor.total_size.as<s8>
    if: is_png
    doc: Byte offset where the `0xe7` `atlas_metadata` block begins inside a PNG-wrapped atlas.
  atlas_from_png:
    pos: _io.size - 236 - eof_anchor.total_size.as<s8>
    size: eof_anchor.total_size
    type: atlas_metadata
    if: is_png
  atlas_raw:
    pos: 0
    size-eos: true
    type: atlas_metadata
    if: is_raw_atlas
  atlas:
    value: "is_png ? atlas_from_png : atlas_raw"
    doc: Parsed `0xe7` sprite-atlas metadata block regardless of packaging variant.
types:
  png_chunk:
    doc: Standard big-endian PNG chunk (`[u4be len][4B type][data][u4be crc32]`).
    seq:
      - id: len_data
        type: u4be
      - id: chunk_type
        type: str
        size: 4
        encoding: ASCII
      - id: data
        size: len_data
      - id: crc32
        type: u4be
  atlas_header:
    doc: |
      236-byte (`0xec`) `0xe7` sprite-atlas header (`NavMapPluginMyGlobal.dll!0x101813dc`).
      `crc32` at `+0xd8` is the IEEE CRC-32 (`0x10157a7c`) over the entire
      `total_size`-byte `atlas_metadata` block with bytes `[0xd8, 0xdc)` zeroed.
    seq:
      - id: magic
        type: u4
        doc: Fixed magic `0x000000e7` (231).
      - id: version
        type: u4
        doc: Format version (must be `1`).
      - id: region_id
        type: u4
        doc: "Region selector (`0`=NA, `1`=EU, `2`=SA, `3`=GCC, `4`=CN, `7`=ANZ)."
      - id: reserved
        type: u4
        doc: Reserved (`0` across all observed stock atlases).
      - id: timestamp_filetime
        type: u8
        doc: Build timestamp as 64-bit Windows FILETIME (100ns ticks since 1601-01-01).
      - id: description
        type: strz
        size: 64
        encoding: ASCII
        doc: NUL-padded description or filename (e.g. `'POI icon for Wolverine'`, `'combined_poi_icons.png'`).
      - id: dataset_tag
        type: strz
        size: 64
        encoding: ASCII
        doc: NUL-padded map/build tag (e.g. `'NT13Q1(20130903)'`, `'16Q1-1.1.3-20160512_data'`).
      - id: author
        type: strz
        size: 64
        encoding: ASCII
        doc: NUL-padded author/builder string (e.g. `'Telenav'`, `'RobertsjChen'`, `'Xfzhang'`, `'shboli'`).
      - id: crc32
        type: u4
        doc: IEEE CRC-32 over `[0, total_size)` with `[0xd8, 0xdc)` zeroed.
      - id: atlas_width
        type: u4
        doc: Texture sheet width in pixels (`> 4`, matches PNG IHDR width).
      - id: atlas_height
        type: u4
        doc: Texture sheet height in pixels (`> 4`, matches PNG IHDR height).
      - id: total_size
        type: u4
        doc: Total byte length of the `atlas_metadata` block (`> 0xec`, capped at `0x96000`).
      - id: num_sections
        type: u4
        doc: Number of 12-byte section descriptors following the header (`1 <= num_sections <= 256`; stock `2`).
  atlas_metadata:
    doc: Complete `0xe7` sprite-atlas metadata block (`total_size` bytes).
    seq:
      - id: header
        type: atlas_header
      - id: sections
        type: section_descriptor
        repeat: expr
        repeat-expr: header.num_sections
  section_descriptor:
    doc: 12-byte section descriptor (`type` `0` = primary/category icons, `1` = secondary/brand icons).
    seq:
      - id: section_type
        type: u4
        doc: Section type (`0` or `1`).
      - id: count
        type: u4
        doc: Number of 10-byte `sprite_record` entries in this section.
      - id: offset
        type: u4
        doc: Byte offset of the `sprite_record` array from the start of `atlas_metadata`.
    instances:
      records:
        pos: offset
        io: _parent._io
        type: sprite_table(count.as<s4>, _parent.header.atlas_height.as<s4>)
  sprite_table:
    params:
      - id: num_items
        type: s4
      - id: atlas_height
        type: s4
    seq:
      - id: items
        type: sprite_record(atlas_height)
        repeat: expr
        repeat-expr: num_items
  sprite_record:
    doc: 10-byte sprite bounding box inside the atlas (`NavMapPluginMyGlobal.dll!0x101817c0`).
    params:
      - id: atlas_height
        type: s4
    seq:
      - id: icon_id
        type: u2
      - id: x
        type: s2
      - id: y
        type: s2
      - id: width
        type: u2
      - id: height
        type: u2
    instances:
      y_gl:
        value: atlas_height - height.as<s4> - y.as<s4>
        doc: Bottom-left OpenGL Y coordinate computed by the native loader (`atlas_height - height - y`).
