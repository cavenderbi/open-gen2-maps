meta:
  id: resource_plugin
  title: Ford SYNC 2 (Wolverine) Resource Plugin Archive (resource_plugin.bin)
  file-extension: bin
  endian: le
  imports:
    - poi_sprite_atlas
doc: |
  Binary resource archive (`resource_plugin.bin`) used by Ford SYNC 2
  (Wolverine) `NavMapPluginMyGlobal.dll` and `NavMapPluginMyEarly.dll`.

  Verified against `NavMapPluginMyGlobal.dll` (`0x1003d3c0` file open,
  `0x100ab564` / `0x105a1ff4` / `0x105a4bc8` archive parser, `0x105a7de0`
  ID lookup, `0x105a4f28` payload unpacker), `NavMapPluginMyEarly.dll`
  (`0x101787e0` / `0x101c4cc0` / `0x1024e75c` / `0x10246120`), and both
  stock `MyGlobal/resource_plugin.bin` (`1,452,838` B, 14 outer + 169 nested
  entries) and `MyEarly/resource_plugin.bin` (`1,692,135` B, 27 entries).

  Layout:
  - 32-byte (`0x20`) header: magic/version `(17, 1, 1)`, `num_groups`,
    `groups_offset` (`0x20`), `groups_size` (`num_groups * 8`),
    `offsets_offset`, `num_entries`, `data_offset` (`offsets[0]`), and
    `logical_total_size` (`data_offset + sum_over_groups(entry_sizes)`).
  - `num_groups` x 8-byte group descriptors mapping `(res_type, id..id+span)`
    either to a contiguous range `[start_idx .. start_idx + span]` or (when
    `span == 0`) to a single shared/aliased `entry_idx = start_idx`.
  - `(num_entries + 1)` x `u4le` offsets spanning `[data_offset .. EOF]`.
    Zero-length entries (`offsets[i] == offsets[i+1]`) represent deduplicated
    empty slots.
  - Each non-empty entry begins with `[u2le payload_offset][strz mime_type]`,
    4-byte aligned with NUL padding up to `payload_offset`, followed by the
    raw payload (PNG image, `0xe7` sprite-atlas metadata, nested
    `resource_plugin` sub-package, or `IF\x00\x01` bitmap/icon font).
seq:
  - id: header
    type: pkg_header
  - id: groups
    type: group_entry
    repeat: expr
    repeat-expr: header.num_groups
  - id: offsets
    type: u4
    repeat: expr
    repeat-expr: header.num_entries + 1
  - id: entries
    type: resource_entry
    size: offsets[_index + 1] - offsets[_index]
    repeat: expr
    repeat-expr: header.num_entries
types:
  pkg_header:
    seq:
      - id: magic
        type: u2
        doc: Fixed package identifier `17` (`0x0011`; checked by `0x105a7b54`).
      - id: version_major
        type: u2
        doc: Format major version (`1`; checked by `0x105a7b54`).
      - id: version_minor
        type: u2
        doc: Format minor version (`1`; checked by `0x105a7b54`).
      - id: num_groups
        type: u2
        doc: Number of 8-byte `group_entry` descriptors at `groups_offset`.
      - id: groups_offset
        type: u4
        doc: Offset of the group table (`0x20`).
      - id: groups_size
        type: u4
        doc: Byte size of the group table (`num_groups * 8`).
      - id: offsets_offset
        type: u4
        doc: Offset of the `(num_entries + 1)` entry offset table.
      - id: num_entries
        type: u4
        doc: Number of entry slots in the offset table.
      - id: data_offset
        type: u4
        doc: Start offset of entry payload data (`== offsets[0]`).
      - id: logical_total_size
        type: u4
        doc: Total un-deduplicated archive size (`data_offset + sum_over_groups(entry_sizes)`).
  group_entry:
    doc: |
      8-byte resource ID group descriptor (`0x105a4cf4`, `0x105a7de0`).
      When `span != 0` (or on the final group if `span == num_entries - start_idx - 1`),
      IDs `[start_id .. start_id + span]` map sequentially to `entries[start_idx .. start_idx + span]`.
      Otherwise (`span == 0`), `start_id` maps directly to `entries[start_idx]`.
    seq:
      - id: res_type
        type: u2
        doc: Resource type (`6` across all observed stock packages).
      - id: start_id
        type: u2
        doc: Starting numeric resource ID (e.g. `0x196f`, `0x198c`, `1000`, `1100`).
      - id: span
        type: u2
        doc: Number of additional sequential IDs beyond `start_id` (`0` for single-entry or alias mapping).
      - id: start_idx
        type: u2
        doc: Starting index into `entries[]`.
  resource_entry:
    seq:
      - id: payload_offset
        type: u2
        if: not is_empty
        doc: Byte offset from start of entry to payload body (4-byte aligned; e.g. `12` or `28`).
      - id: mime_type
        type: strz
        size: payload_offset - 2
        encoding: ASCII
        if: not is_empty
        doc: NUL-terminated and NUL-padded MIME type (`"image/png"` or `"application/octet-stream"`).
      - id: body
        size-eos: true
        if: not is_empty
        doc: Raw entry payload bytes.
    instances:
      is_empty:
        value: _io.size == 0
        doc: True when `offsets[i] == offsets[i+1]` (deduplicated/unused slot).
      has_magic:
        value: "not is_empty and _io.size >= payload_offset.as<s8> + 4"
      peek_magic:
        pos: payload_offset
        type: u4
        if: has_magic
      is_png:
        value: "has_magic and peek_magic == 0x474e5089"
      is_sprite_atlas:
        value: "has_magic and peek_magic == 0xe7"
      is_nested_pkg:
        value: "has_magic and peek_magic == 0x00010011"
      is_icon_font:
        value: "has_magic and peek_magic == 0x01004649"
      sprite_atlas:
        pos: payload_offset
        size-eos: true
        type: poi_sprite_atlas
        if: is_sprite_atlas
      nested_pkg:
        pos: payload_offset
        size-eos: true
        type: resource_plugin
        if: is_nested_pkg
