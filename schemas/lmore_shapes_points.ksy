meta:
  id: lmore_shapes_points
  title: Wolverine lmore_data/shapes_points.binary Extent & Chunk Codec
  endian: le
  imports:
    - bigend128_u
    - bigend128_s
doc: |
  Geometry extent stored in lmore_data/shapes_points.binary and addressed by
  (shapes_offset, shapes_length) in second_index.binary.
  An extent begins with a reference-point pool (ShapePoint_DecodeReferencePointPool,
  0x103c2be8; MyEarly 0x10336b00) followed immediately by edge geometry chunks
  (sub_103c2dfc + ShapePoint_DecodeChunkPoints 0x103c242c; MyEarly 0x10336f20 +
  0x10336340). Because bit-3 chunk bodies take a 1-byte pool_index only when the
  resolved chunk key has nonzero tag nibble in second_index.binary, individual
  chunks are modeled via the parameterized chunk(tag_nonzero) subtype.
  Note: MyEarly (0x10336340 / 0x10336790) has a historical quirk storing bit 7
  at chunk+0x50 and reading trailing_index only when (bit7 != 0 and bit3 == 0);
  all 4 golden cards (A4, A12, F11, K8) follow MyGlobal (bit3 == 0 always reads
  trailing_index).
seq:
  - id: pool
    type: ref_point_pool
  - id: chunks_raw
    size-eos: true
    doc: Remaining bytes containing concatenated edge geometry chunks.
types:
  ref_point_pool:
    doc: Per-extent reference-point pool parsed by 0x103c2be8.
    seq:
      - id: raw_count
        type: bigend128_u
      - id: empty_tail
        type: bigend128_u
        if: point_count < 1
      - id: flag_byte
        type: u1
        if: point_count >= 1
      - id: discarded_varint
        type: bigend128_u
        if: point_count >= 1
      - id: vec1
        type: pool_point
        repeat: expr
        repeat-expr: vec1_count
        if: point_count >= 1
      - id: vec2
        type: pool_point
        repeat: expr
        repeat-expr: vec2_count
        if: point_count >= 1 and vec2_count > 0
      - id: prefix_chunk_count
        type: bigend128_u
        if: point_count >= 1
    instances:
      point_count:
        value: "((raw_count.value >> 31) & 1) != 0 ? ((raw_count.value & 0x7fffffff) - 0x40000000 - 0x40000000).as<s4> : (raw_count.value & 0x7fffffff).as<s4>"
        doc: Signed 32-bit pool count controlling branch selection.
      vec1_count:
        value: "(point_count >= 256.as<s4> and flag_byte == 0) ? 256.as<s4> : flag_byte.as<s4>"
      vec2_count:
        value: "point_count > vec1_count ? (point_count - vec1_count).as<s4> : 0.as<s4>"
  pool_point:
    seq:
      - id: dx
        type: bigend128_u
      - id: dy
        type: bigend128_u
  chunk:
    params:
      - id: tag_nonzero
        type: bool
        doc: True when the resolved key's second_index record has tag_nibble != 0.
    seq:
      - id: header
        type: chunk_header
      - id: body
        type: chunk_body(header.type_byte, tag_nonzero)
  chunk_header:
    doc: |
      Per-chunk framing consumed by sub_103c2dfc (MyEarly 0x10336f20) before
      ShapePoint_DecodeChunkPoints:
        - type_byte: passed as signed byte into chunk_body flags (bits 0..7)
        - value_and_delta_flag: bit 7 selects optional delta; bits 6..0 encode
          road_ordinal (0x7f escape reads 1-byte signed escaped_value) to group
          chunks belonging to the same road in the record
        - extra: stored at [sp,#0x4e]; supplies vec1[extra] index when
          chunk_body.is_pool_first_pt (bit 3) is set and tag_nonzero is false
    seq:
      - id: type_byte
        type: u1
      - id: value_and_delta_flag
        type: u1
      - id: escaped_value
        type: u1
        if: (value_and_delta_flag & 0x7f) == 0x7f
      - id: extra
        type: u1
      - id: key
        type: bigend128_u
      - id: delta
        type: bigend128_s
        if: has_delta
    instances:
      has_delta:
        value: (value_and_delta_flag & 0x80) != 0
      is_escaped:
        value: (value_and_delta_flag & 0x7f) == 0x7f
      value:
        value: "is_escaped ? escaped_value : (value_and_delta_flag & 0x7f)"
  chunk_body:
    params:
      - id: type_byte
        type: u1
      - id: tag_nonzero
        type: bool
    doc: |
      Per-chunk body decoded by ShapePoint_DecodeChunkPoints (MyGlobal 0x103c242c).
      All 8 bits of type_byte are resolved:
        - bits 0..1 (low2): terminal point mode. 0 = inline key_delta + key
          (raw_points_s32 - 1 delta_points); 1/2/3 = pool-terminated endpoint
          (raw_points_s32 - 2 delta_points + 1-byte continuation selecting
          2->vec1[idx], 1->vec2[idx], 3->vec2[idx+256]).
        - bit 2 (has_point_count): 1 = read bigend128_u point_count so
          raw_points_s32 = int32(point_count) + 2 (signed 32-bit wrap clamps
          delta_pair_count to 0); 0 = implicit raw_points_s32 = 2.
        - bit 3 (is_pool_first_pt): 0 = read leading_delta, corner_index, and
          trailing_index; 1 = omit them and start from pool (vec1[header.extra]
          when not tag_nonzero, or vec2[pool_index + (pool_index_extend ? 256 : 0)]
          when tag_nonzero).
        - bits 4..5 (corner_selector): 2-bit selector passed to 0x103bc5e0 when
          bit 3 == 0 to resolve the extent corner anchor.
        - bit 6 (pool_index_extend): adds +256 to body pool_index on vec2 when
          is_pool_first_pt and tag_nonzero.
        - bit 7 (is_shared_multi_road): stored at [chunk,#0x51] (0x103c2448) and
          dispatched by 0x103ad9e0: 0 = single-road chunk (0x103ad42c), 1 = shared
          multi-road boundary split via 0x103c1fc4 + 0x103ad5b4 using trailing_index.
    seq:
      - id: leading_delta
        type: bigend128_s
        if: not is_pool_first_pt
      - id: key_delta
        type: bigend128_s
        if: low2 == 0
      - id: key
        type: bigend128_u
        if: low2 == 0
      - id: corner_index
        type: bigend128_u
        if: not is_pool_first_pt
      - id: pool_index
        type: u1
        if: is_pool_first_pt and tag_nonzero
      - id: point_count
        type: bigend128_u
        if: has_point_count
      - id: points
        type: delta_point
        repeat: expr
        repeat-expr: delta_pair_count
      - id: continuation
        type: u1
        if: low2 != 0
      - id: trailing_index
        type: bigend128_u
        if: not is_pool_first_pt
    instances:
      low2:
        value: type_byte & 0x03
      has_point_count:
        value: (type_byte & 0x04) != 0
      is_pool_first_pt:
        value: (type_byte & 0x08) != 0
      corner_selector:
        value: (type_byte >> 4) & 0x03
      pool_index_extend:
        value: (type_byte & 0x40) != 0
      is_shared_multi_road:
        value: (type_byte & 0x80) != 0
        doc: Shared multi-road segment boundary flag at [chunk,#0x51] (0x103c2448 -> 0x103ad9e0).
      raw_points_s32:
        value: "has_point_count ? ((((point_count.value >> 31) & 1) != 0 ? ((point_count.value & 0x7fffffff) - 0x40000000 - 0x40000000 + 2).as<s4> : ((point_count.value & 0x7fffffff) + 2).as<s4>)) : 2.as<s4>"
      effective_points:
        value: "low2 != 0 ? (raw_points_s32 - 1.as<s4>).as<s4> : raw_points_s32"
      delta_pair_count:
        value: "(effective_points - 1.as<s4>) > 0.as<s4> ? (effective_points - 1.as<s4>).as<s4> : 0.as<s4>"
  delta_point:
    seq:
      - id: dx
        type: bigend128_s
      - id: dy
        type: bigend128_s
