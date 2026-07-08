meta:
  id: traffic_pattern
  title: Wolverine Data/traffic_data/global_edge_pattern.binary
  endian: le
doc: |
  Global edge pattern and profile table loaded by FUN_1050bb64 (initial block),
  FUN_1050bac4 (profile row maxima), and FUN_10509310 / FUN_10509370 /
  FUN_1050a198 / FUN_1050c930 (trailing per-tile pattern records) in
  NavMapPluginMyGlobal.dll.
  Verified against A4, A12, F11, and K8 donor cards with all 32-bit header,
  edge_entry, profile_tuple (7 x u2 via 0x100d6684), and reference_word
  bitfields fully accounted for (zero undocumented subfields).
seq:
  - id: initial_payload_size
    type: u4
    doc: Byte length of initial index + profile payload following this word.
  - id: index_count
    type: u4
    doc: Number of u32 offsets (tile_count + 1, including file-end sentinel).
  - id: record_offsets
    type: u4
    repeat: expr
    repeat-expr: index_count
    doc: Absolute file offsets partitioning the trailing pattern records.
  - id: profile_block
    size: 4 + initial_payload_size.as<s8> - (8.as<s8> + index_count.as<s8> * 4.as<s8>)
    type: profile_table_block
instances:
  tile_count:
    value: index_count.as<s4> - 1
  tiles:
    type: tile_slice(_index.as<s4>)
    repeat: expr
    repeat-expr: tile_count
types:
  profile_table_block:
    seq:
      - id: header_row_bound
        type: u4
        doc: Distinct row count / inclusive native maximum-builder bound (note A12 carries an extra duplicate physical row).
      - id: rows
        type: profile_row
        repeat: eos
  profile_row:
    seq:
      - id: quarter_hours
        type: u1
        repeat: expr
        repeat-expr: 96
        doc: 96 quarter-hour byte values (00:00..23:45).
  tile_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_offset:
        value: _parent.record_offsets[idx]
      end_offset:
        value: _parent.record_offsets[idx + 1]
      is_empty:
        value: start_offset == end_offset
      body:
        pos: start_offset
        size: end_offset - start_offset
        type: pattern_tile
        io: _root._io
        if: not is_empty
  pattern_tile:
    seq:
      - id: header
        type: u4
      - id: edge_entries
        type: edge_entry
        repeat: expr
        repeat-expr: edge_count
      - id: baseline_speeds
        type: u3_le
        repeat: expr
        repeat-expr: edge_count
        doc: Unsigned 24-bit speed operand (scaled by 1e-5 for m/s).
      - id: attributes
        type: u1
        repeat: expr
        repeat-expr: edge_count
        doc: Unsigned auxiliary speed operand in km/h.
      - id: profile_tuples
        type: profile_tuple
        repeat: expr
        repeat-expr: profile_tuple_count
      - id: reference_words
        type: reference_word
        repeat: expr
        repeat-expr: ref_word_count
      - id: padding
        size: padding_len
        doc: 0 or 2 zero alignment bytes completing the 4-byte-aligned interval.
    instances:
      edge_count:
        value: header & 0x7ff
      split_count:
        value: (header >> 11) & 0x3ff
      profile_tuple_count:
        value: (header >> 21) & 0x7ff
      words_start:
        value: 4.as<s8> + edge_count.as<s8> * 12.as<s8> + profile_tuple_count.as<s8> * 14.as<s8>
      remaining_bytes:
        value: _io.size.as<s8> - words_start.as<s8>
      padding_len:
        value: remaining_bytes % 4
      ref_word_count:
        value: (remaining_bytes - padding_len) / 4
  edge_entry:
    seq:
      - id: word0
        type: u4
      - id: word1
        type: u4
    instances:
      length_m:
        value: word0 & 0x3fffff
      profile_enabled_dir1:
        value: (word0 & 0x400000) != 0
      profile_enabled_dir0:
        value: (word0 & 0x800000) != 0
      default_speed_dir1:
        value: (word0 >> 24) & 0xff
      default_speed_dir0:
        value: word1 & 0xff
      ref_list_idx_dir1:
        value: (word1 >> 8) & 0xfff
        doc: "12-bit index into reference_words for direction 1 (0xfff = none)."
      ref_list_idx_dir0:
        value: (word1 >> 20) & 0xfff
        doc: "12-bit index into reference_words for direction 0 (0xfff = none)."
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
  profile_tuple:
    seq:
      - id: day_selectors
        type: u2
        repeat: expr
        repeat-expr: 7
        doc: Seven profile row selectors in Sunday-through-Saturday order.
  reference_word:
    seq:
      - id: raw
        type: u4
    instances:
      point_id:
        value: raw & 0xffff
      bit16:
        value: (raw >> 16) & 1
      bit17:
        value: (raw >> 17) & 1
      region:
        value: (raw >> 18) & 0x3f
      country:
        value: (raw >> 24) & 0x7f
      tmc_key:
        value: raw & 0x7fffffff
      has_continuation:
        value: (raw >> 31) != 0
