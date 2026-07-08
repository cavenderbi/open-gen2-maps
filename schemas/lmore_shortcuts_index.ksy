meta:
  id: lmore_shortcuts_index
  title: Wolverine lmore_data/shortcuts_index.binary
  endian: le
  imports:
    - bigend128_u
doc: |
  Inverse index mapping uncompressed roads (indexed by 15-level geographic quadtree
  section + row ID at road + 0x44) to compressed shortcuts containing them
  (MyGlobal 0x103b0200 lookup / 0x103b02d0 row decode & inflate; MyEarly
  0x103188f0 / 0x103189c0). Each row i owns the contiguous byte slice
  [prev_end .. row_ends[i].value) in the zlib-inflated payload as little-endian
  u16 indices into section_body.directed_keys[]. Note: row_ends use LE 24-bit
  unsigned ints (read bytewise).
seq:
  - id: section_count
    type: u4
  - id: start_codes
    type: u4
    repeat: expr
    repeat-expr: section_count
  - id: cumulative_ends
    type: u4
    repeat: expr
    repeat-expr: section_count
    doc: Byte end of each section measured relative to the end of this outer directory.
  - id: sections
    type: index_section(_index.as<s4>)
    repeat: expr
    repeat-expr: section_count
instances:
  dir_end:
    value: 4 + section_count * 8
types:
  u3_le:
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
      - id: b2
        type: u1
    instances:
      value:
        value: b0.as<u4> | (b1.as<u4> << 8) | (b2.as<u4> << 16)
  directed_key:
    seq:
      - id: raw
        type: u4
    instances:
      family:
        value: (raw >> 28) & 0xf
      direction:
        value: (raw >> 27) & 0x1
      section_record_slot:
        value: (raw >> 16) & 0x7ff
      node_selector:
        value: (raw >> 8) & 0xff
      road_ordinal:
        value: raw & 0xff
  index_section:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "_parent.dir_end.as<s8> + (idx == 0 ? 0.as<u4> : _parent.cumulative_ends[idx - 1]).as<s8>"
      section_len:
        value: "_parent.dir_end.as<s8> + _parent.cumulative_ends[idx].as<s8> - start_off.as<s8>"
      body:
        pos: start_off
        size: section_len
        type: section_body
        io: _root._io
  section_body:
    seq:
      - id: graph_record_count
        type: u2
      - id: directed_key_count
        type: u2
      - id: directed_keys
        type: directed_key
        repeat: expr
        repeat-expr: directed_key_count
      - id: graph_records
        type: u4
        repeat: expr
        repeat-expr: graph_record_count
      - id: row_count
        type: bigend128_u
      - id: row_ends
        type: u3_le
        repeat: expr
        repeat-expr: row_count.value
      - id: zlib_row_payload
        size-eos: true
        doc: Zlib stream expanding to little-endian u16 directed_keys dictionary indices.
    instances:
      payload_pos:
        value: _io.size.as<s8> - zlib_row_payload.size.as<s8>
        doc: Start offset of zlib_row_payload inside this section_body stream.
      row_table_data:
        pos: payload_pos
        size: zlib_row_payload.size
        process: zlib
        type: row_table(row_ends)
        doc: Inflated per-row slices of LE u16 directed_keys[] slot indices (0x103b02d0).
  row_table:
    params:
      - id: row_ends
        type: u3_le[]
    doc: |
      Zlib-decompressed row table (MyGlobal 0x103b02d0 / MyEarly 0x103189c0).
      Inflated byte length equals row_ends.last.value when row_ends is non-empty;
      row i owns byte slice [(i == 0 ? 0 : row_ends[i - 1].value) .. row_ends[i].value)
      containing little-endian u16 indices into section_body.directed_keys[].
    seq:
      - id: rows
        type: "row_slice((_index == 0 ? 0.as<s4> : row_ends[_index - 1].value.as<s4>), row_ends[_index].value.as<s4>)"
        repeat: expr
        repeat-expr: row_ends.size
  row_slice:
    params:
      - id: start_off
        type: s4
      - id: end_off
        type: s4
    seq:
      - id: directed_key_indices
        type: u2
        repeat: expr
        repeat-expr: (end_off - start_off) / 2
        doc: Little-endian u16 indices into section_body.directed_keys[].
