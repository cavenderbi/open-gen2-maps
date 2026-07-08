meta:
  id: lmore_data_shard
  title: Wolverine lmore_data/data.binary0..12 Single Graph Shard
  endian: le
  imports:
    - bigend128_u
    - bigend128_s
doc: |
  Single graph-shard record addressed by second_index.binary (data_offset, data_length).
  Pass is_nonbase = (family != 0): non-base shards (data.binary1..12) prepend
  ShortcutBaseOffset + two WeightBlock varints before the 4-byte shard header.
  Verified against NavMapPluginMyGlobal.dll 0x103bff24, 0x103a9778, 0x103a9c80,
  0x103aec04, 0x103af688.
  Note on owned_edge_body length_ext: 0x103aec04 gates the cached_shape_point
  extension offset (length_ext) on signed(raw_length) > 9999 (unconditionally for
  compressed bodies, and only when not is_nonbase for uncompressed bodies at
  0x103af4dc). Because raw_length follows the variable-width canonical Huffman
  token from tables.binary (table 3 or 4), length_ext cannot be decoded inside
  this standalone schema without breaking external callers that pass only
  is_nonbase; host code pairs owned_edge_body(is_nonbase).huffman_and_tail_raw
  with lmore_tables.
params:
  - id: is_nonbase
    type: bool
    doc: True for data.binary1..12 (family != 0); false for data.binary0 (family == 0).
seq:
  - id: preamble
    type: nonbase_preamble
    if: is_nonbase
  - id: raw_count
    type: u1
  - id: raw_count_a
    type: u1
  - id: raw_count_b
    type: u1
  - id: cutoff_flag
    type: u1
    doc: Byte-3 routing selector cutoff (selectors < cutoff_flag include level-up budget).
  - id: offset_cells
    type: "offset_cell((_index.as<s8> < count_a.as<s8> ? 1.as<u1> : (_index.as<s8> < count_a.as<s8> + count_b.as<s8> ? 2.as<u1> : 3.as<u1>)))"
    repeat: expr
    repeat-expr: count
instances:
  count:
    value: "raw_count == 0 ? 256.as<s4> : raw_count.as<s4>"
  count_a:
    value: raw_count_a.as<s4>
  count_b:
    value: "(count.as<s4> == 256.as<s4> and raw_count_a == 0 and raw_count_b == 0) ? 256.as<s4> : raw_count_b.as<s4>"
  count_c:
    value: count.as<s8> - count_a.as<s8> - count_b.as<s8>
  table_end:
    value: _io.pos
  subrecords:
    type: subrecord_slice(_index.as<s4>)
    repeat: expr
    repeat-expr: count
types:
  nonbase_preamble:
    seq:
      - id: shortcut_base_offset
        type: u4
      - id: weight_start_entry
        type: bigend128_u
      - id: weight_entry_count
        type: bigend128_u
  offset_cell:
    params:
      - id: width
        type: u1
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
        if: width >= 2
      - id: b2
        type: u1
        if: width >= 3
    instances:
      b1_term:
        value: "width >= 2 ? b1.as<u4> : 0.as<u4>"
      b2_term:
        value: "width >= 3 ? b2.as<u4> : 0.as<u4>"
      value:
        value: b0.as<u4> + b1_term * 256.as<u4> + b2_term * 65536.as<u4>
  subrecord_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "_parent.table_end.as<s8> + (idx == 0 ? 0.as<s8> : _parent.offset_cells[idx - 1].value.as<s8>)"
      len_data:
        value: "_parent.table_end.as<s8> + _parent.offset_cells[idx].value.as<s8> - start_off.as<s8>"
      node:
        pos: start_off
        size: len_data
        type: node_record(_root.is_nonbase, idx < _root.cutoff_flag.as<s4>)
        io: _root._io
  node_record:
    params:
      - id: is_nonbase
        type: bool
      - id: has_base_budget
        type: bool
    doc: |
      Graph node payload parsed by 0x103a9778 and 0x103a9c80.
      All 2-byte owned-edge descriptors precede prefix_byte, the 103a9c80 distance
      budget block, non-base coordinate varints, owned road bodies, and any trailing
      incident-edge reference tail.
    seq:
      - id: base_hdr
        size: 3
        type: base_node_hdr
        if: not is_nonbase
      - id: nonbase_hdr
        size: 4
        type: nonbase_node_hdr
        if: is_nonbase
      - id: edge_refs
        type: edge_ref(is_nonbase)
        repeat: expr
        repeat-expr: total_edges
      - id: prefix_byte
        type: u1
        doc: |
          Base: bits 7/6 = flag_bit6/flag_bit7 (mutually exclusive), bit 5 = prefix_flag_a,
          bit 4 = prefix_flag_b (0x103a9be0), bits 3..0 = budget_byte_len.
          Non-base: bit 7 = prefix_flag_a, bit 6 = prefix_flag_b (0x103a9be0),
          bits 5..0 = budget_byte_len (flag_bit6/flag_bit7 move to nonbase_node_hdr).
      - id: budget_bytes
        size: budget_byte_len
        type: distance_budget
        if: budget_byte_len > 0
      - id: nonbase_coord_x
        type: bigend128_u
        if: is_nonbase
      - id: nonbase_coord_y
        type: bigend128_u
        if: is_nonbase
      - id: owned_bodies
        size: edge_refs[_index].actual_body_len
        type: owned_edge_body(is_nonbase)
        repeat: expr
        repeat-expr: total_edges
      - id: first_group_span
        type: bigend128_u
        if: has_first_group_span
        doc: Byte length of the first (outgoing) non-base incident-reference group when both groups are nonempty.
      - id: incident_refs
        type: incident_ref(is_nonbase)
        repeat: expr
        repeat-expr: incident_ref_count
        doc: Incident-edge reference entries after owned edge bodies.
    instances:
      total_edges:
        value: "is_nonbase ? nonbase_hdr.owned_edges.as<s4> : base_hdr.total_edges.as<s4>"
      owned_edges:
        value: "is_nonbase ? nonbase_hdr.owned_edges.as<s4> : base_hdr.owned_edges.as<s4>"
      flag_bit6:
        value: "is_nonbase ? nonbase_hdr.flag_bit6 : ((prefix_byte & 0x80) != 0)"
        doc: Node class flag at param_4[6] in 0x103a9778 (read by 0x103a9b90).
      flag_bit7:
        value: "is_nonbase ? nonbase_hdr.flag_bit7 : ((prefix_byte & 0x40) != 0)"
        doc: Node class flag at param_4[7] in 0x103a9778 (read by 0x103a9c30).
      prefix_flag_a:
        value: "is_nonbase ? ((prefix_byte & 0x80) != 0) : ((prefix_byte & 0x20) != 0)"
        doc: Node flag at param_4[9] in 0x103a9778.
      prefix_flag_b:
        value: "is_nonbase ? ((prefix_byte & 0x40) != 0) : ((prefix_byte & 0x10) != 0)"
        doc: Node flag at param_4[10] in 0x103a9778 (read by 0x103a9be0).
      budget_byte_len:
        value: "is_nonbase ? (prefix_byte & 0x3f).as<s4> : (prefix_byte & 0x0f).as<s4>"
      has_first_group_span:
        value: "is_nonbase ? (nonbase_hdr.outgoing_ref_count > 0 and nonbase_hdr.incoming_ref_count > 0) : false"
      incident_ref_count:
        value: "is_nonbase ? nonbase_hdr.physical_ref_count.as<s4> : base_hdr.physical_ref_count.as<s4>"
  distance_budget:
    doc: |
      Per-node directional distance budget block parsed by 0x103a9c80.
      Emitted on base nodes iff idx < cutoff_flag and on all non-base nodes.
      Contains level-0 forward budget, signed level-0 backward delta, and
      per-level (forward_delta, backward_delta) pairs up to (global_max_level - 1).
    seq:
      - id: level0_forward
        type: bigend128_u
      - id: level0_backward_delta
        type: bigend128_s
      - id: level_deltas
        type: budget_level_pair
        repeat: eos
    instances:
      level0_backward:
        value: level0_forward.value + level0_backward_delta.value
  budget_level_pair:
    seq:
      - id: forward_delta
        type: bigend128_u
      - id: backward_delta
        type: bigend128_u
  base_node_hdr:
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
      - id: b2
        type: u1
    instances:
      out_cnt:
        value: ((b0 >> 4) & 0xf).as<s4>
      owned_edges:
        value: (b0 & 0xf).as<s4>
      nib2:
        value: ((b1 >> 4) & 0xf).as<s4>
      nib3:
        value: (b1 & 0xf).as<s4>
      total_edges:
        value: ((b2 >> 4) & 0xf).as<s4>
      nib5:
        value: (b2 & 0xf).as<s4>
      outgoing_ref_count:
        value: ((b1 >> 4) & 0xf).as<s4>
      incoming_ref_count:
        value: (b1 & 0xf).as<s4>
      physical_ref_count:
        value: (b2 & 0xf).as<s4>
  nonbase_node_hdr:
    doc: |
      4-byte non-base node header parsed by 0x103a9778.
      flag_bit6 (b0 & 0x80 -> param_4[6] / 0x103a9b90) and flag_bit7
      (b1 & 0x80 -> param_4[7] / 0x103a9c30) are mutually exclusive node class flags.
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
      - id: b2
        type: u1
      - id: b3
        type: u1
    instances:
      flag_bit6:
        value: (b0 & 0x80) != 0
      flag_bit7:
        value: (b1 & 0x80) != 0
      group1_edges:
        value: (b0 & 0x7f).as<s4>
      group2_edges:
        value: (b1 & 0x7f).as<s4>
      owned_edges:
        value: b2.as<s4> + b3.as<s4>
        doc: Total owned edge bodies (b2 + b3), verified against A4/A12/F11/K8.
      outgoing_ref_count:
        value: ((b0 & 0x7f) - b2).as<s4>
      incoming_ref_count:
        value: ((b1 & 0x7f) - b3).as<s4>
      physical_ref_count:
        value: outgoing_ref_count + incoming_ref_count
  edge_ref:
    params:
      - id: is_nonbase
        type: bool
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
    instances:
      flags:
        value: "is_nonbase ? b1 : b0"
      actual_body_len:
        value: "is_nonbase ? b0 : b1"
  owned_edge_body:
    params:
      - id: is_nonbase
        type: bool
    doc: |
      Owned compressed (bit 7 of prefix0 set) or uncompressed road body prefix.
      huffman_and_tail_raw holds a canonical Huffman attribute token (tables.binary
      table 4 when is_compressed, table 3 when uncompressed), cost/length/attribute
      fields, optional length_ext (bigend128_u when signed(raw_length) > 9999 and
      either is_compressed or not is_nonbase per 0x103aec04/0x103af4dc), and
      optional tail/copy commands (0x103af688).
    seq:
      - id: prefix0
        type: u1
      - id: prefix1
        type: u1
      - id: prefix2
        type: u1
      - id: record_delta
        type: bigend128_s
        if: has_record_delta
      - id: huffman_and_tail_raw
        size-eos: true
    instances:
      is_compressed:
        value: (prefix0 & 0x80) != 0
      has_record_delta:
        value: (prefix1 & 0x80) != 0
      owner_bearing:
        value: prefix0 & 0x7f
      opp_bearing:
        value: prefix1 & 0x7f
  incident_ref:
    params:
      - id: is_nonbase
        type: bool
    doc: |
      Incident-edge reference entry parsed after owned_bodies (0x103aa3a4).
      Base entries pack ordinal (bits 0..3), special (bit 4), incoming/outgoing
      boundary (bits 5/6), relative delta flag (bit 7), 1-byte target_selector,
      and optional signed record_delta.
      Non-base entries use lead=0xff as a local owned-road alias marker followed
      by alias_context; otherwise lead is the context byte. Next come
      ordinal_control (bit 7 = has_record_delta, bits 6..0 = ordinal or 0x7f
      escape), optional extended_ordinal, target_selector (omitted on aliases),
      and optional signed record_delta.
    seq:
      - id: lead
        type: u1
      - id: alias_context
        type: u1
        if: is_nonbase and lead == 0xff
      - id: ordinal_control
        type: u1
        if: is_nonbase
      - id: extended_ordinal
        type: u1
        if: is_nonbase and (ordinal_control & 0x7f) == 0x7f
      - id: target_selector
        type: u1
        if: not is_alias
      - id: record_delta
        type: bigend128_s
        if: has_record_delta
    instances:
      is_alias:
        value: is_nonbase and lead == 0xff
      context_byte:
        value: "is_alias ? alias_context : lead"
      is_special:
        value: "is_nonbase ? (context_byte == 0xfe) : ((lead & 0x10) != 0)"
      is_incoming_boundary:
        value: "(not is_nonbase) and ((lead & 0x20) != 0)"
      is_outgoing_boundary:
        value: "(not is_nonbase) and ((lead & 0x40) != 0)"
      has_record_delta:
        value: "is_nonbase ? ((ordinal_control & 0x80) != 0) : ((lead & 0x80) != 0)"
      has_extended_ordinal:
        value: "is_nonbase and ((ordinal_control & 0x7f) == 0x7f)"
      ordinal:
        value: "is_nonbase ? (has_extended_ordinal ? extended_ordinal.as<u1> : (ordinal_control & 0x7f).as<u1>) : (lead & 0x0f).as<u1>"
