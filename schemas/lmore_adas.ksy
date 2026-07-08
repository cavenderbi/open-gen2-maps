meta:
  id: lmore_adas
  title: Wolverine lmore_data/adas.binary
  endian: le
  bit-endian: be
  imports:
    - bigend128_u
doc: |
  ADAS ("Electronic Horizon" / ADASIS v2) road attribute database stored in
  lmore_data/adas.binary and streamed out at runtime over VNISending.dll
  Electronic_Horizon_Send (0x10038730 / thunk 0x10038908 in NavMapPluginMyGlobal.dll).

  Card & Engine Variant Coverage:
  - A4, A12 (NA): absent (`NavMapPluginMyEarly.dll` neither opens adas.binary
    nor imports VNISending.dll / Electronic_Horizon_Send).
  - K8 (ANZ): 11-byte all-zero stub (`record_count == 0` followed by 7 zero
    header bytes).
  - F11 (EU): 422,180 records (9,101,125 bytes), header `calendar_base=6640`,
    `map_provider=1`, `map_year_offset=21` (2021), `map_quarter_offset=0` (Q1).

  Data Split with shapes_attribute.binary:
  - `lmore_data/adas.binary` provides road attributes (`MD`, `SG`, `ST`, and
    Profile Short types 2, 5, 6, 16, 17, 18, 19, 20).
  - Geometric profiles -- Slope (Profile type 8: `10-bit`, `0x3ff`=unknown,
    `0x3fe - raw` on reverse, scaled `floor(raw / 1.417 + 0.5)`), Curvature
    (Profile type 4: `10-bit`, `0x3ff`=unknown, `(int)(tan(adj * 1.7453292222222224e-05)
    * 1000.0 + 511.5)`), and Heading Change (Profile type 1) -- come from
    `shapes_attribute.binary` (`0x103c53a4` -> `0x101d1f10` / `0x101d55d4` /
    `0x101d30cc`), NOT from `adas.binary`.

  Verified against NavMapPluginMyGlobal.dll: 0x103c0214 (loader), 0x103c0370
  (extent reader), 0x103a2f10 (bitfield body parser), 0x103ad090 (direction swap),
  0x104bba78 / 0x104827a4..0x104829d4 (getters), 0x100d1ff8 (edge packer), and
  ADASIS v2 emitters 0x101d080c (MD), 0x101d6a60 (SG), 0x101cfc60 (ST),
  0x101cd6e0 (Profile 2/5/6/22), 0x101d7760 (Profile 16/17), 0x101cd824 (Profile 18/19/20).
seq:
  - id: record_count
    type: u4
  - id: record_offsets
    type: u4
    repeat: expr
    repeat-expr: record_count
  - id: header
    type: adas_header
instances:
  records:
    type: record_slice(_index.as<s4>)
    repeat: expr
    repeat-expr: record_count
types:
  adas_header:
    doc: |
      Seven-byte configuration header immediately following record_offsets.
      All zero bytes on ADAS-absent stubs (A4, A12, K8).
    seq:
      - id: calendar_base
        type: u4
        doc: Base index added to decoded common_data.binary section-1 calendar varints.
      - id: map_provider
        type: u1
        doc: ADASIS v2 Table 23 map provider code (1 = Navteq in F11).
      - id: map_year_offset
        type: u1
        doc: Map compilation year minus 2000 (21 = 2021 in F11).
      - id: map_quarter_offset
        type: u1
        doc: Map compilation quarter minus 1 (0 = Q1 in F11).
    instances:
      map_year:
        value: 2000.as<s4> + map_year_offset.as<s4>
      map_quarter:
        value: 1.as<s4> + map_quarter_offset.as<s4>
  record_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_offset:
        value: _parent.record_offsets[idx].as<s8>
      end_offset:
        value: "idx + 1 < _parent.record_count.as<s4> ? _parent.record_offsets[idx + 1].as<s8> : _io.size.as<s8>"
      len_body:
        value: end_offset.as<s8> - start_offset.as<s8>
      body:
        pos: start_offset
        size: len_body
        type: adas_record
        io: _root._io
  adas_record:
    doc: |
      Packed MSB-first bitfield body decoded by 0x103a2f10 and verified across all
      422,180 stock F11 records (100% end with 0 remaining bits and 0 alignment
      pad bits; record sizes 15..54 bytes).
      All 72 fixed prefix bits come first, followed by 1 or 2 directional 15-bit
      region codes, a 3-bit category/prefix field, and three column-oriented
      groups (access masks, base speed limits, conditional speed limits) with
      byte-aligned bigend128_u calendar reference streams after groups 1 and 3.
    seq:
      - id: total_lanes
        type: b8
        doc: |
          Total unsigned lane count (0..27 in F11; equals forward_lanes +
          reverse_lanes on 100% of records). Consumed via 0x104827e0 into
          edge +0x00[31:24].
      - id: forward_lanes
        type: b8
        doc: |
          Directional lane count in owner-to-peer orientation (0..27 in F11;
          swapped with reverse_lanes on reverse edge by 0x103ad090). Clamped
          in ADASIS SG (0x101d6a60) / ST (0x101cfc60): NumOfLansInDir <= 6.
      - id: reverse_lanes
        type: b8
        doc: |
          Directional lane count in peer-to-owner orientation (0..24 in F11).
          Clamped in ADASIS SG / ST: NumOfLansInOpp <= 2.
      - id: functional_road_class
        type: b3
        doc: ADASIS v2 Table 9 Functional Road Class (1..5 in F11; 6 - routing_priority; 0x10482804 -> SG/ST).
      - id: form_of_way
        type: b4
        doc: ADASIS v2 Table 11 Form of Way ({1..5, 9..14} in F11; 0x10482818 -> SG/ST).
      - id: speed_units
        type: b1
        doc: ADASIS v2 Table 23 speed units (0 = km/h [408,005], 1 = mph [14,175]; 0x1048282c -> MD 0x101d080c).
      - id: tunnel
        type: b2
        doc: Tunnel flag (0 [414,713] or 1 [7,467] in F11; 0x10482840 -> SG).
      - id: bridge
        type: b2
        doc: Bridge flag (0 [394,002] or 1 [28,178] in F11; 0x10482854 -> SG).
      - id: divided_road
        type: b2
        doc: Divided road indicator (0 [320,077] or 1 [102,103] in F11; 0x10482868 -> SG).
      - id: attachment_flag_38
        type: b2
        doc: |
          Two-bit field at bits 38..39 (0 [157,949] or 1 [264,231] in F11) copied
          to parsed struct +0x30 by 0x103a2f10; unread by any getter 0x104827a4..0x10482a28
          or 0x100d1ff8. Distinct from built_up_area (36,169 F11 mismatches).
      - id: route_number_types
        type: b7
        doc: |
          ADASIS v2 Table 32 route-number class bitmask (32 distinct even values
          0..96 in F11; 0x10482890 -> edge +0x0c[19:10] -> 0x101c4214 [0 -> -1] ->
          Profile Short type 2 via 0x101cd6e0).
      - id: driving_side
        type: b1
        doc: ADASIS v2 Table 23 driving side (0 = left [18,744], 1 = right [403,436]; 0x104828a4 -> MD 0x101d080c).
      - id: complex_intersection
        type: b2
        doc: Complex intersection indicator (0 [357,940] or 1 [64,240]; 0x104828b8 -> SG/ST).
      - id: country_code
        type: b10
        doc: ISO 3166-1 / UN M49 numeric country code (47 values 8..833 in F11; 0x104828e0 -> MD 0x101d080c).
      - id: road_condition
        type: b10
        doc: |
          Road surface/condition code (1008/0x3f0 [14,839] or 1023/0x3ff [407,341] in F11;
          0x104828f4 -> edge +0x0c[9:0] -> 0x101c4214 [0x3ff -> -1] -> Profile Short type 6 via 0x101cd6e0).
      - id: built_up_area
        type: b2
        doc: Built-up area indicator (0 [194,006] or 1 [228,174] in F11; 0x1048287c -> +0x54 -> SG).
      - id: has_second_region
        type: b1
        doc: When set, a 1-bit marker and second 15-bit directional region follow primary_region (0 on all F11).
      - id: primary_region
        type: b15
        doc: ADASIS v2 Table 23 region code (0 = unknown on all F11; 0x10482908 -> MD 0x101d080c).
      - id: second_region_marker
        type: b1
        if: has_second_region
        doc: Consumed by 0x103a2f10 when has_second_region is set; ignored by metadata formatter.
      - id: second_region
        type: b15
        if: has_second_region
        doc: Reverse-orientation ADASIS region code.
      - id: prefix_category
        type: b3
        doc: Three-bit value (7 on all F11) copied via 0x104828cc to edge word +0x08[2:0].
      - id: first_count
        type: b5
        doc: Number of rows in group 1 (1..11 in F11; 471,066 total rows across 422,180 records).
      - id: first_access_masks
        type: b8
        repeat: expr
        repeat-expr: first_count
        doc: |
          ADASIS v2 Table 17 Road Accessibility bitmask per row (192 distinct values
          0..255 in F11). Emitted by 0x101c4818 -> 0x101ccc94 -> 0x101d7760 as
          Profile Short type 16 (bitmask shifted `<< 3 | 0x4` when no calendar,
          else `4`) and type 17 (`first_has_calendar` / mask indicator).
      - id: first_directions
        type: b2
        repeat: expr
        repeat-expr: first_count
        doc: Direction applicability per row (0 = none, 1 = forward, 2 = reverse, 3 = both).
      - id: first_has_calendar
        type: b1
        repeat: expr
        repeat-expr: first_count
        doc: Presence flag for a section-1 calendar offset (1 on 43,402 / 471,066 F11 rows).
      - id: align_after_first
        size: 0
      - id: first_calendar_offsets
        type: optional_varint(first_has_calendar[_index])
        repeat: expr
        repeat-expr: first_count
      - id: second_count
        type: b4
        doc: Number of rows in group 2 (0..2 in F11; 481,478 total rows across 422,180 records).
      - id: third_count
        type: b4
        doc: Number of rows in group 3 (0..4 in F11; 35,635 total rows across 33,556 non-empty records).
      - id: second_speed_codes
        type: b5
        repeat: expr
        repeat-expr: second_count
        doc: |
          Raw 5-bit ADASIS v2 Table 12 EffSpeedLimit code ({1..21, 23, 25..30} in F11;
          31 = unknown; 30 = unlimited). Passed raw without unit conversion via
          0x104829d4 to SG (0x101d6a60, EffSpeedLimitType 1=base / 7=unset) and
          Profile Short type 5 (0x101c4214 -> 0x101cd6e0).
      - id: second_directions
        type: b2
        repeat: expr
        repeat-expr: second_count
        doc: Direction applicability per base speed row (1 = forward, 2 = reverse, 3 = both).
      - id: second_kinds
        type: b2
        repeat: expr
        repeat-expr: second_count
        doc: Base speed kind (1 [328,292] or 2 [153,186] in F11).
      - id: third_speed_codes
        type: b5
        repeat: expr
        repeat-expr: third_count
        doc: |
          Raw 5-bit ADASIS v2 Table 12 conditional EffSpeedLimit code
          ({1, 3..15, 17, 19, 21, 23, 25, 26} in F11). Emitted by 0x101cc158 ->
          0x101c2688 -> 0x101cc5a4 -> 0x101cd824 as Profile Short types 18, 19, 20.
      - id: third_directions
        type: b2
        repeat: expr
        repeat-expr: third_count
        doc: Direction applicability per conditional speed row (1..3 in F11).
      - id: third_types
        type: b3
        repeat: expr
        repeat-expr: third_count
        doc: |
          Conditional speed type ({0..5, 7} in F11), remapped via 0x101c279c
          (0->7, 1->1, 2->5, 3->6, 4->0, 5->3, 6->4, 7->2) to ADASIS
          EffSpeedLimitType. Type 4 evaluates third_calendar_offsets against
          current time via 0x101ffdf8 / 0x101ffc88.
      - id: third_has_calendar
        type: b1
        repeat: expr
        repeat-expr: third_count
        doc: Presence flag for a section-1 calendar offset (1 on 11,182 / 35,635 F11 rows).
      - id: align_after_third
        size: 0
      - id: third_calendar_offsets
        type: optional_varint(third_has_calendar[_index])
        repeat: expr
        repeat-expr: third_count
  optional_varint:
    params:
      - id: has_value
        type: bool
    seq:
      - id: raw
        type: bigend128_u
        if: has_value
    instances:
      calendar_index:
        value: "has_value ? (_root.header.calendar_base.as<s8> + raw.value.as<s8>).as<s8> : (-1).as<s8>"
        doc: Resolved common_data.binary section-1 calendar index (-1 when absent; 0xffffffff in native).
