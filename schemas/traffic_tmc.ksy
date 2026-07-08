meta:
  id: traffic_tmc
  title: Wolverine Data/traffic_data/tmcid_location_info.binary (TMC Location Index & Bodies)
  endian: le
doc: |
  Two-level TMC location index and per-location geometry/text body catalog
  loaded by FUN_10491374 (index) and FUN_104981dc / FUN_10492e44 (lazy bodies).
  Verified against A4, A12, F11, and K8 donor cards.
seq:
  - id: blob_len
    type: u4
    doc: Byte length of the two-level index header (FUN_10491374 checks 1 <= blob_len <= 0x7ffffffe).
  - id: index
    size: blob_len
    type: location_index_blob
instances:
  body_origin:
    value: 4.as<s8> + blob_len.as<s8>
  body_size:
    value: index.locations[index.location_count - 1].body_offset
    doc: Total body size declared by the 0x7fffffff terminator entry.
types:
  location_index_blob:
    seq:
      - id: table_count
        type: u4
        doc: Level-1 country/region entry count including 0xffffff7f sentinel.
      - id: tables
        type: table_entry(_index.as<s4>)
        repeat: expr
        repeat-expr: table_count
      - id: location_count
        type: u4
        doc: Level-2 location entry count including 0x7fffffff terminator.
      - id: locations
        type: location_entry(_index.as<s4>)
        repeat: expr
        repeat-expr: location_count
  table_entry:
    params:
      - id: idx
        type: s4
    seq:
      - id: key
        type: u4
        doc: Packed (region << 8) | country_byte, or 0xffffff7f for sentinel.
      - id: byte_offset
        type: u4
        doc: Byte offset into level-2 location pair table.
    instances:
      country_byte:
        value: key & 0xff
      region:
        value: (key >> 8) & 0xffffff
      is_sentinel:
        value: key == 0xffffff7f
      loc_start_index:
        value: (byte_offset / 8).as<s4>
      loc_end_index:
        value: "is_sentinel ? (byte_offset / 8).as<s4> : (_parent.tables[idx + 1].byte_offset / 8).as<s4>"
      loc_count:
        value: loc_end_index.as<s4> - loc_start_index.as<s4>
  location_entry:
    params:
      - id: idx
        type: s4
    seq:
      - id: code
        type: u4
        doc: TMC location code (ascending within each table), or 0x7fffffff for terminator.
      - id: body_offset
        type: u4
        doc: Body-relative offset (or total body_size on terminator).
    instances:
      is_terminator:
        value: code == 0x7fffffff
      body_len:
        value: "is_terminator ? 0.as<u4> : (_parent.locations[idx + 1].body_offset - body_offset).as<u4>"
      body:
        pos: _root.body_origin.as<s8> + body_offset.as<s8>
        size: body_len
        type: location_body
        io: _root._io
        if: not is_terminator
  location_body:
    seq:
      - id: node_link_count
        type: u4
      - id: shape_delta_count
        type: u4
      - id: node_links
        type: node_link
        repeat: expr
        repeat-expr: node_link_count
      - id: shape_deltas
        type: shape_delta
        repeat: expr
        repeat-expr: shape_delta_count
      - id: strings
        type: strz
        encoding: UTF-8
        repeat: eos
        doc: NUL-terminated strings; strings[0] is 'L' or 'P', strings[1] is route/number, strings[2..] are road names.
    instances:
      string_pool_origin:
        value: 8.as<s8> + node_link_count.as<s8> * 72.as<s8> + shape_delta_count.as<s8> * 4.as<s8>
  node_link:
    doc: Fixed 72-byte TMC point node record (offsets 0..71).
    seq:
      - id: point_id
        type: u4
      - id: type_str_offset
        type: u4
        doc: Byte offset into local string pool (resolves to 'P' or 'L').
      - id: route_str_offset
        type: u4
      - id: street_str_offset
        type: u4
      - id: dir1_str_offset
        type: u4
      - id: dir2_str_offset
        type: u4
      - id: area_code
        type: u4
      - id: linear_point_id
        type: u4
      - id: neighbor_1_point_id
        type: u4
        doc: First reciprocal neighbor point ID (node +0x20).
      - id: neighbor_2_point_id
        type: u4
        doc: Second reciprocal neighbor point ID (node +0x24).
      - id: lat_1
        type: s4
        doc: First coordinate latitude in 1e-5 degrees (node +0x28).
      - id: lon_1
        type: s4
        doc: First coordinate longitude in 1e-5 degrees (node +0x2c).
      - id: shape_idx_1
        type: u4
      - id: shape_cnt_1
        type: u4
      - id: lat_2
        type: s4
        doc: Second coordinate latitude in 1e-5 degrees (node +0x38).
      - id: lon_2
        type: s4
        doc: Second coordinate longitude in 1e-5 degrees (node +0x3c).
      - id: shape_idx_2
        type: u4
      - id: shape_cnt_2
        type: u4
    instances:
      node_type:
        pos: _parent.string_pool_origin.as<s8> + type_str_offset.as<s8>
        type: strz
        encoding: UTF-8
        io: _parent._io
      route_text:
        pos: _parent.string_pool_origin.as<s8> + route_str_offset.as<s8>
        type: strz
        encoding: UTF-8
        io: _parent._io
      street_text:
        pos: _parent.string_pool_origin.as<s8> + street_str_offset.as<s8>
        type: strz
        encoding: UTF-8
        io: _parent._io
      dir1_text:
        pos: _parent.string_pool_origin.as<s8> + dir1_str_offset.as<s8>
        type: strz
        encoding: UTF-8
        io: _parent._io
      dir2_text:
        pos: _parent.string_pool_origin.as<s8> + dir2_str_offset.as<s8>
        type: strz
        encoding: UTF-8
        io: _parent._io
  shape_delta:
    seq:
      - id: dlat
        type: s2
        doc: Signed latitude step in 1e-5 degrees.
      - id: dlon
        type: s2
        doc: Signed longitude step in 1e-5 degrees.
