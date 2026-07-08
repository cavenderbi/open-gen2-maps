meta:
  id: lmore_common_data
  title: Wolverine lmore_data/common_data.binary
  endian: le
doc: |
  Global shared lookup container loaded by NavMapPluginMyGlobal.dll 0x103a0d88
  (0x50-byte header, 10 sections) into singleton 0x10955100 (getter 0x103b4df4,
  generic indexed slice accessor 0x103addc4). Sections 0..7 are offset-indexed;
  sections 8..9 are fixed-stride (2 and 3 bytes/rec).
  Older NavMapPluginMyEarly.dll 0x1030c7a8 loads a 9-section container
  (0x48-byte header) into 0x10677f60 (getter 0x1031d508, accessor 0x1031678c):
  sections 0..6 offset-indexed, section 7 stride-2 (attr_flags, MyGlobal sec 8),
  section 8 stride-3 (endpoint_classes, MyGlobal sec 9), with no road shields.
  Contains 10 sections:
    0: Timezone rules (s2 utc_offset_min, s1 dst_delta_min, optional calendar AST)
    1: Calendar predicate expression trees (0x103b4904 / 0x103ba8f0 / 0x103b0e74)
    2: Directional speed strings (<v>%VD=..., parsed by 0x105b0d1c)
    3: Literal / transliteration language codes (ENG, CHI, PYN, ...)
    4: Vocal / TTS language codes (SPM, ENU, FRC)
    5: Admin-tail slot schemas (19 bytes/rec, slots 0..17 + sec6 flag)
    6: Postal-tail slot triple schemas (6 bytes/rec, slots 18..20)
    7: Road-shield family keys (01CCCSSSSSS, MyGlobal only; absent in MyEarly)
    8: Road attribute flag table (u2 bitfields; MyEarly sec 7)
    9: Compressed shortcut endpoint class table (3 bytes/rec; MyEarly sec 8)
seq:
  - id: section_headers
    type: section_hdr
    repeat: expr
    repeat-expr: 10
  - id: section_0_raw
    size: section_headers[0].len_bytes
    type: sec0_time_rules(section_headers[0].count)
  - id: section_1_raw
    size: section_headers[1].len_bytes
    type: sec1_calendars(section_headers[1].count)
  - id: section_2_raw
    size: section_headers[2].len_bytes
    type: sec2_speed_table(section_headers[2].count)
  - id: section_3_raw
    size: section_headers[3].len_bytes
    type: sec_lang_table(section_headers[3].count)
  - id: section_4_raw
    size: section_headers[4].len_bytes
    type: sec_lang_table(section_headers[4].count)
  - id: section_5_raw
    size: section_headers[5].len_bytes
    type: sec5_admin_schemas(section_headers[5].count)
  - id: section_6_raw
    size: section_headers[6].len_bytes
    type: sec6_postal_schemas(section_headers[6].count)
  - id: section_7_raw
    size: section_headers[7].len_bytes
    type: sec7_road_shields(section_headers[7].count)
  - id: section_8_raw
    size: section_headers[8].len_bytes
    type: sec8_attr_flags(section_headers[8].count)
  - id: section_9_raw
    size: section_headers[9].len_bytes
    type: sec9_endpoint_classes(section_headers[9].count)
types:
  section_hdr:
    seq:
      - id: count
        type: u4
      - id: len_bytes
        type: u4
  sec0_time_rules:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: end_offsets
        type: u4
        repeat: expr
        repeat-expr: num_entries
      - id: records
        type: time_rule_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: num_entries
    instances:
      data_origin:
        value: num_entries * 4
    types:
      time_rule_slice:
        params:
          - id: idx
            type: s4
        instances:
          start_off:
            value: "_parent.data_origin.as<s8> + (idx == 0 ? 0.as<u4> : _parent.end_offsets[idx - 1]).as<s8>"
          len_data:
            value: "_parent.data_origin.as<s8> + _parent.end_offsets[idx].as<s8> - start_off.as<s8>"
          rule:
            pos: start_off
            size: len_data
            type: time_rule
            io: _parent._io
  time_rule:
    doc: |
      Section 0 timezone rule (0x10399580 / 0x103b4a74, raw read 0x1039997c,
      point/window wrappers 0x103996d8 / 0x1039ad54):
      s2 standard UTC offset in minutes, s1 daylight adjustment in minutes,
      and an optional calendar_node DST transition predicate starting at byte 3
      when len > 3 (100% AST match across A4, A12, F11, and K8).
    seq:
      - id: utc_offset_min
        type: s2
        if: _io.size >= 3
      - id: dst_delta_min
        type: s1
        if: _io.size >= 3
      - id: calendar_rule
        size-eos: true
        type: calendar_node
        if: _io.size >= 3 and not _io.eof
      - id: raw_stub
        size-eos: true
        if: _io.size < 3
    instances:
      has_dst_rule:
        value: _io.size > 3
  sec1_calendars:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: end_offsets
        type: u4
        repeat: expr
        repeat-expr: num_entries
      - id: records
        type: calendar_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: num_entries
    instances:
      data_origin:
        value: num_entries * 4
    types:
      calendar_slice:
        params:
          - id: idx
            type: s4
        instances:
          start_off:
            value: "_parent.data_origin.as<s8> + (idx == 0 ? 0.as<u4> : _parent.end_offsets[idx - 1]).as<s8>"
          len_data:
            value: "_parent.data_origin.as<s8> + _parent.end_offsets[idx].as<s8> - start_off.as<s8>"
          tree:
            pos: start_off
            size: len_data
            type: calendar_node
            io: _parent._io
  calendar_node:
    doc: |
      Calendar predicate AST (point 0x103b4904, window 0x103ba8f0, leaf 0x103b0e74,
      raw read 0x10399a08; field table yMWwdtflhms at 0x1076070c in MyGlobal.dll
      and 0x10567334 in MyEarly.dll):
      bits 15..14: 0=LEAF, 1=OR, 2=AND-NOT, 3=AND (supersedes historical
      0x40/0xc0/0x80/0x30/0x31/0x33 linear item framing, where 0x30/0x31/0x33
      were simply leaf hdr high bytes with start_flags=6 (0x3000) and mid-list
      0x30/0x28/0x40 items were leaves using bits w+t (0x028) or f (0x040),
      while 0x40/0x80/0xc0 were OR/AND-NOT/AND binary node headers).
      Non-leaf encodes 14-bit left-child byte length (bits 13..0).
      Leaf has start_mask (u2be), popcnt(start_mask & 0x7ff) signed bytes
      over field table yMWwdtflhms, dur_mask (u2be), and popcnt(dur_mask & 0x7ff)
      signed bytes (relative unless dur_mask bit 12 / 0x1000 is set).
      Parses 100% of section 0 and section 1 across A4, A12, F11, and K8.
    seq:
      - id: hdr
        type: u2be
      - id: start_fields
        type: s1
        repeat: expr
        repeat-expr: >-
          ((hdr & 0x001))
          + ((hdr >> 1) & 1) + ((hdr >> 2) & 1) + ((hdr >> 3) & 1) + ((hdr >> 4) & 1)
          + ((hdr >> 5) & 1) + ((hdr >> 6) & 1) + ((hdr >> 7) & 1) + ((hdr >> 8) & 1)
          + ((hdr >> 9) & 1) + ((hdr >> 10) & 1)
        if: op_type == 0
      - id: dur_mask
        type: u2be
        if: op_type == 0
      - id: dur_fields
        type: s1
        repeat: expr
        repeat-expr: >-
          ((dur_mask & 0x001))
          + ((dur_mask >> 1) & 1) + ((dur_mask >> 2) & 1) + ((dur_mask >> 3) & 1) + ((dur_mask >> 4) & 1)
          + ((dur_mask >> 5) & 1) + ((dur_mask >> 6) & 1) + ((dur_mask >> 7) & 1) + ((dur_mask >> 8) & 1)
          + ((dur_mask >> 9) & 1) + ((dur_mask >> 10) & 1)
        if: op_type == 0
      - id: left
        size: left_len
        type: calendar_node
        if: op_type != 0
      - id: right
        size-eos: true
        type: calendar_node
        if: op_type != 0
    instances:
      op_type:
        value: (hdr >> 14) & 3
        doc: "0=LEAF, 1=OR, 2=AND_NOT, 3=AND"
      left_len:
        value: hdr & 0x3fff
      start_flags:
        value: (hdr >> 11) & 7
        if: op_type == 0
        doc: "Bits 13..11 of start descriptor (0x3000 -> 6 on stock leaves; ignored by 0x103b4904)."
      start_field_mask:
        value: hdr & 0x7ff
        if: op_type == 0
        doc: "11-bit yMWwdtflhms field mask for start anchor."
      dur_flags:
        value: (dur_mask >> 11) & 7
        if: op_type == 0
        doc: "Bits 13..11 of second descriptor (0 on stock relative durations)."
      dur_is_absolute:
        value: ((dur_mask >> 11) & 4) != 0
        if: op_type == 0
        doc: "True when bit 12 (0x1000) selects absolute end rather than relative offset."
      dur_field_mask:
        value: dur_mask & 0x7ff
        if: op_type == 0
        doc: "11-bit yMWwdtflhms field mask for second descriptor."
  sec2_speed_table:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: end_offsets
        type: u4
        repeat: expr
        repeat-expr: num_entries
      - id: records
        type: speed_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: num_entries
    instances:
      data_origin:
        value: num_entries * 4
    types:
      speed_slice:
        params:
          - id: idx
            type: s4
        instances:
          start_off:
            value: "_parent.data_origin.as<s8> + (idx == 0 ? 0.as<u4> : _parent.end_offsets[idx - 1]).as<s8>"
          len_data:
            value: "_parent.data_origin.as<s8> + _parent.end_offsets[idx].as<s8> - start_off.as<s8>"
          entry:
            pos: start_off
            size: len_data
            type: speed_entry
            io: _parent._io
  speed_entry:
    doc: |
      Section 2 directional speed string:
      Fetched from globalCategoryTable+0x18 by 0x103cacc8 -> 0x103c8144 -> 0x103addc4
      via field-6 loader 0x103cae44 (and edge lazy loader 0x103c6008).
      Parsed by 0x105b0d1c (splitting on '|' via 0x105b0b3c, reading %VD=<role>
      and optional %VT=<csv> gating on '0'/'11', integers via CoreDLL Ordinal_993):
      NUL-terminated ASCII '<v>%VD=<role>' or '<v1>%VD=2|<v2>%VD=3' (plus single-
      direction '%VD=2' or '%VD=3' on F11; 0 stock %VT= entries across 4 cards).
      Direct consumers: edge lookup 0x104bba78 (call 0x104bbe8c -> +0x0c/+0x0e ->
      0x100d1ff8/0x100d23d0 scale *2.4953 -> +0x5c/+0x5e -> 0x101bdfc0 / 0x101e967c)
      and provider lookup 0x10503538 (call 0x105035f4 -> +0x07 -> 0x100c69a8/0x100c6ac8).
    seq:
      - id: body
        size: _io.size - 1
        type: speed_body
        if: _io.size > 0
      - id: nul
        type: u1
        if: _io.size > 0
    instances:
      raw_text:
        pos: 0
        type: strz
        encoding: ASCII
        eos-error: false
        if: _io.size > 0
    types:
      speed_body:
        seq:
          - id: terms
            type: speed_term
            repeat: eos
      speed_term:
        seq:
          - id: speed_text
            type: str
            terminator: 0x25
            eos-error: false
            encoding: ASCII
          - id: tag_text
            type: str
            terminator: 0x7c
            eos-error: false
            encoding: ASCII
            if: not _io.eof
  sec7_road_shields:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: end_offsets
        type: u4
        repeat: expr
        repeat-expr: num_entries
      - id: records
        type: shield_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: num_entries
    instances:
      data_origin:
        value: num_entries * 4
    types:
      shield_slice:
        params:
          - id: idx
            type: s4
        instances:
          start_off:
            value: "_parent.data_origin.as<s8> + (idx == 0 ? 0.as<u4> : _parent.end_offsets[idx - 1]).as<s8>"
          len_data:
            value: "_parent.data_origin.as<s8> + _parent.end_offsets[idx].as<s8> - start_off.as<s8>"
          entry:
            pos: start_off
            size: len_data
            type: road_shield_entry
            io: _parent._io
  road_shield_entry:
    doc: |
      Section 7 road-shield key (12 bytes: 11 ASCII digits + NUL):
      '01' prefix + 3-digit ISO-3166 numeric country code + 6-digit shield family.
      Consumed in NavMapPluginMyGlobal.dll by 0x103c9304 -> 0x103c903c (0x103c917c
      -> 0x103addc4 on globalCategoryTable+0x54). Not present in NavMapPluginMyEarly.dll
      (where +0x54 is section 7 = stride-2 attr_flags, consumed at 0x103338ec/0x1033390c).
    seq:
      - id: prefix
        type: str
        size: 2
        encoding: ASCII
        if: _io.size == 12
      - id: country_code
        type: str
        size: 3
        encoding: ASCII
        if: _io.size == 12
      - id: shield_family
        type: str
        size: 6
        encoding: ASCII
        if: _io.size == 12
      - id: nul
        type: u1
        if: _io.size == 12
      - id: fallback_text
        type: strz
        encoding: ASCII
        eos-error: false
        if: _io.size != 12 and _io.size > 0
    instances:
      full_key:
        pos: 0
        type: strz
        encoding: ASCII
        eos-error: false
        if: _io.size > 0
  sec_lang_table:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: end_offsets
        type: u4
        repeat: expr
        repeat-expr: num_entries
      - id: codes
        type: strz
        size: 4
        encoding: ASCII
        repeat: expr
        repeat-expr: num_entries
  sec5_admin_schemas:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: end_offsets
        type: u4
        repeat: expr
        repeat-expr: num_entries
      - id: schemas
        type: admin_schema
        repeat: expr
        repeat-expr: num_entries
  admin_schema:
    seq:
      - id: slot_counts
        type: u1
        repeat: expr
        repeat-expr: 18
      - id: sec6_flag
        type: s1
  sec6_postal_schemas:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: end_offsets
        type: u4
        repeat: expr
        repeat-expr: num_entries
      - id: schemas
        type: postal_schema
        repeat: expr
        repeat-expr: num_entries
  postal_schema:
    seq:
      - id: slot18_count
        type: u2
      - id: slot19_count
        type: u2
      - id: slot20_count
        type: u2
  sec8_attr_flags:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: entries
        type: attr_flag_entry
        repeat: expr
        repeat-expr: num_entries
  attr_flag_entry:
    doc: |
      Section 8 road attribute flag table (MyGlobal.dll 0x103c8bcc on
      globalCategoryTable+0x60; MyEarly.dll section 7 at 0x103338ec/0x1033390c on
      globalCategoryTable+0x54).
    seq:
      - id: raw
        type: u2
    instances:
      a_road_type:
        value: raw & 0xf
      b_sub_type:
        value: (raw >> 4) & 0xf
      c_field:
        value: (raw >> 8) & 0x7
      raw_bit11:
        value: (raw >> 11) & 1
      d_field:
        value: (raw >> 12) & 0x3
      e_dead:
        value: (raw >> 14) & 1
      has_extended_data:
        value: (raw >> 15) & 1
  sec9_endpoint_classes:
    params:
      - id: num_entries
        type: u4
    seq:
      - id: entries
        type: endpoint_class_entry
        repeat: expr
        repeat-expr: num_entries
  endpoint_class_entry:
    doc: |
      Section 9 compressed shortcut endpoint class entry (3 bytes/rec; MyEarly.dll
      section 8 at 0x103177d4 on globalCategoryTable+0x60):
      MyGlobal.dll 0x103aec04 (called from 0x103af688 at 0x103af840) reads two
      entries via 0x103addc4(globalCategoryTable+0x6c, idx) at 0x103aee3c/0x103aee50
      and packs ((classA << 16) | classB) into roadObject[0x40..0x43], where
      class_word = b0 | ((b1 & 0x7f) << 8). Routing adapter 0x103cfb64 unpacks
      road_type/sub_type/priority/speed_cat from roadObject[0x40..0x43].
      Neither 0x103aec04 nor 0x103cfb64 (nor MyEarly 0x103177d4) reads bidir
      (b1 bit 7) or outer_tail_flag (b2, terminal road outer tail-count flag).
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
      - id: outer_tail_flag
        type: u1
    instances:
      class_word:
        value: b0.as<u2> | ((b1 & 0x7f).as<u2> << 8)
        doc: "15-bit packed cost-class word stored into roadObject+0x40 by 0x103aec04."
      road_type:
        value: b0 & 0xf
      sub_type:
        value: (b0 >> 4) & 0xf
      speed_cat:
        value: b1 & 0xf
      priority:
        value: (b1 >> 4) & 0x7
      bidir:
        value: (b1 >> 7) & 1
