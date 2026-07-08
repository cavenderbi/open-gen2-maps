meta:
  id: lmore_shapes_attribute
  title: Wolverine lmore_data/shapes_attribute.binary Decompressed Record
  endian: le
  bit-endian: be
  imports:
    - bigend128_u
    - bigend128_s
doc: |
  Decompressed shapes_attribute.binary record body parsed by
  ShapesAttribute_ParseTailRecord (0x103c1438).
seq:
  - id: time_rule_index
    type: u1
    doc: "Byte 0: selects time-conversion rule in common_data section 0."
  - id: default_name_val
    type: u1
    doc: "Byte 1: default language value code for segments & admin tags."
  - id: default_phoneme_val
    type: u1
    doc: "Byte 2: default phoneme language value code."
  - id: declared_segment_section_len
    type: bigend128_u
  - id: segment_section
    type: seg_section
    if: declared_segment_section_len.value != 0
  - id: admin_leading_value
    type: bigend128_u
    doc: Nonzero activates country, admin-tag, ZIP lists, and attribute tail entries.
  - id: admin_block
    type: admin_section
    if: admin_leading_value.value != 0
  - id: trailing_records
    type: trailing_payload_frame
    repeat: eos
    if: admin_leading_value.value == 0
    doc: When admin_leading_value == 0, trailing payloads begin immediately without an admin tail.
  - id: tail_entry_count
    type: bigend128_u
    if: admin_leading_value.value != 0
    doc: Number of 21-slot schema-driven attribute tail entries (counts defined in common_data sections 5 & 6).
  - id: tail_and_trailing_raw
    size-eos: true
    if: admin_leading_value.value != 0
    doc: |
      Schema-driven attribute tail entries followed by concatenated
      [bigend128_u len][body] trailing attribute records referenced at (recIdx, pos).
      Decode individual trailing records via trailing_payload_frame and f11_bit9_extension.
types:
  seg_section:
    seq:
      - id: count
        type: bigend128_u
      - id: phoneme_mask_bytes
        size: (count.value + 7) / 8
        if: count.value > 0
        doc: MSB-first bitmap flagging which segments carry a nested phoneme sub-list.
      - id: entries
        type: seg_entry(_index.as<s4>)
        repeat: expr
        repeat-expr: count.value
        if: count.value > 0
      - id: strings
        type: seg_strings(entries)
    types:
      seg_entry:
        params:
          - id: idx
            type: s4
        seq:
          - id: raw_len
            type: u1
          - id: ext_len
            type: u1
            if: (raw_len & 0x7f) == 0x7f
          - id: explicit_val
            type: u1
            if: (raw_len & 0x80) != 0
          - id: phoneme_count
            type: u1
            if: has_phoneme_list
          - id: phoneme_mask_bytes
            size: (phoneme_count + 7) / 8
            if: has_phoneme_list and phoneme_count > 0
          - id: phonemes
            type: phoneme_decl(_index.as<s4>)
            repeat: expr
            repeat-expr: phoneme_count
            if: has_phoneme_list and phoneme_count > 0
        instances:
          name_len:
            value: "(raw_len & 0x7f) == 0x7f ? ext_len : (raw_len & 0x7f)"
          has_phoneme_list:
            value: "((_parent.phoneme_mask_bytes[idx / 8] >> (7 - (idx % 8))) & 1) != 0"
      phoneme_decl:
        params:
          - id: pidx
            type: s4
        seq:
          - id: phoneme_len
            type: u1
          - id: explicit_val
            type: u1
            if: has_explicit_val
        instances:
          has_explicit_val:
            value: "((_parent.phoneme_mask_bytes[pidx / 8] >> (7 - (pidx % 8))) & 1) != 0"
      seg_strings:
        params:
          - id: entries
            type: seg_entry[]
        seq:
          - id: seg_blocks
            type: seg_text_block(entries[_index])
            repeat: expr
            repeat-expr: entries.size
      seg_text_block:
        params:
          - id: desc
            type: seg_entry
        seq:
          - id: name
            type: str
            size: desc.name_len
            encoding: UTF-8
          - id: name_trailer
            type: u1
          - id: phonemes
            type: str_plus_trailer(desc.phonemes[_index].phoneme_len)
            repeat: expr
            repeat-expr: "desc.has_phoneme_list ? desc.phoneme_count : 0"
  admin_section:
    seq:
      - id: country_list
        type: simple_str_list
      - id: admin_tag_list
        type: tag_str_list
      - id: zip_list
        type: simple_str_list
  simple_str_list:
    seq:
      - id: count
        type: bigend128_u
      - id: lengths
        type: u1
        repeat: expr
        repeat-expr: count.value
      - id: items
        type: str_plus_trailer(lengths[_index])
        repeat: expr
        repeat-expr: count.value
  str_plus_trailer:
    params:
      - id: len_str
        type: u1
    seq:
      - id: text
        type: str
        size: len_str
        encoding: UTF-8
      - id: trailer
        type: u1
  tag_str_list:
    doc: |
      0x103e0098 string list where value_count bounds total emitted VALUE slots
      rather than distinct string items, followed by concatenated len+1 UTF-8+trailer items.
      Geographic side tags (%L2+=, %L2-=, %L2=..%L7+= in .data 0x1082a2e0..0x1082a31c)
      are consumed solely by Admin_SerializeText (0x103a54fc at 0x103a57a0) via
      Wrap_AdminText (0x10398bd0), gated once at 0x104ae96c ([r9+0x28]).
    seq:
      - id: value_count
        type: bigend128_u
      - id: decls_head
        type: tag_decl_node(value_count.value.as<s8>, 0.as<u4>)
        if: value_count.value > 0
  tag_decl_node:
    params:
      - id: remaining_vals
        type: s8
      - id: blob_offset_before
        type: u4
    seq:
      - id: len_and_flag
        type: u1
      - id: explicit_val_count
        type: u1
        if: is_explicit
      - id: explicit_vals
        type: u1
        repeat: expr
        repeat-expr: explicit_val_count
        if: is_explicit
      - id: next
        type: tag_decl_node(remaining_vals - emitted_here, (blob_offset_before + str_len.as<u4> + 1.as<u4>).as<u4>)
        if: has_next
      - id: strings_blob
        size: blob_offset_before + str_len.as<u4> + 1.as<u4>
        if: not has_next
        doc: Concatenated UTF-8 + trailer bytes for all preceding tag declarations, captured at leaf.
    instances:
      is_explicit:
        value: (len_and_flag & 0x80) != 0
      str_len:
        value: len_and_flag & 0x7f
      emitted_here:
        value: "(is_explicit ? explicit_val_count : 1.as<u1>).as<s8>"
      has_next:
        value: remaining_vals > emitted_here
  tail_entry_prefix:
    doc: |
      Leading fields of one schema-driven attribute tail entry inside tail_and_trailing_raw
      (0x103dfab8). Look up schema_index.value in common_data section 5 to obtain
      sec6_flag and slot counts 0..17.
    seq:
      - id: country_id
        type: bigend128_u
      - id: schema_index
        type: bigend128_u
  tail_entry_secondary:
    doc: Optional secondary index (common_data section 6) when sec5[schema_index].sec6_flag != 0.
    seq:
      - id: secondary_index
        type: bigend128_u
  tail_entry_values:
    params:
      - id: value_count
        type: s4
        doc: Total varint count across slots 0..17 (sec5) and optional slots 18..20 (sec6).
    seq:
      - id: values
        type: bigend128_u
        repeat: expr
        repeat-expr: value_count
        if: value_count > 0
  trailing_payload_frame:
    doc: |
      One trailing per-road attribute payload frame addressed by uncompressed road
      reference (recIdx, bytePos) after the admin tail.
    seq:
      - id: len_body
        type: bigend128_u
      - id: body
        size: len_body.value
        type: trailing_payload_prefix
  trailing_payload_prefix:
    doc: Common section-8 flag index header prefix for a trailing payload.
    seq:
      - id: raw_flag_index
        type: u1
      - id: ext_flag_index
        type: u2
        if: raw_flag_index == 0xff
      - id: rest_raw
        size-eos: true
    instances:
      flag_index:
        value: "raw_flag_index == 0xff ? ext_flag_index.as<s4> : raw_flag_index.as<s4>"
        doc: Indexes common_data.binary section 8 (attr_flag_entry; bit 15 gates extended u32 header entries).
  trailing_payload_header:
    params:
      - id: has_ext_count
        type: bool
        doc: Value of (common_data.sec8[flag_index] & 0x8000) != 0.
    doc: Detailed category-mask & continuation header parsed after resolving section-8 flag bit 15.
    seq:
      - id: raw_flag_index
        type: u1
      - id: ext_flag_index
        type: u2
        if: raw_flag_index == 0xff
      - id: ext_count_raw
        type: u1
        if: has_ext_count
      - id: ext_words
        type: u4
        repeat: expr
        repeat-expr: ext_count
        if: has_ext_count and ext_count > 0
      - id: initial_mask
        type: u2
      - id: continuation_masks
        type: u2
        repeat: until
        repeat-until: (_ & 0x100) == 0
        if: (initial_mask & 0x100) != 0
      - id: run_lengths
        type: bigend128_u
        repeat: expr
        repeat-expr: num_runs
      - id: fields_and_ext_raw
        size-eos: true
    instances:
      flag_index:
        value: "raw_flag_index == 0xff ? ext_flag_index.as<s4> : raw_flag_index.as<s4>"
      ext_count:
        value: "(has_ext_count and ext_count_raw < 128) ? ext_count_raw.as<s4> : 0.as<s4>"
      has_chain:
        value: (initial_mask & 0x0100) != 0
      num_runs:
        value: "has_chain ? continuation_masks.size.as<s4> : 0.as<s4>"
      category_count:
        value: 1.as<s4> + num_runs
      has_bit9_extension:
        value: (initial_mask & 0x0200) != 0
      has_bit12_adas:
        value: (initial_mask & 0x1000) != 0
  trailing_category_pre_huffman:
    params:
      - id: word
        type: u2
        doc: Initial presence mask (category 0) or continuation mask word (later categories).
      - id: is_later
        type: bool
        doc: True for continuation categories (index >= 1) to apply inheritance rules.
    doc: |
      Category optional fields preceding bits 4/14 in dispatch order (0x103cc630):
      bit 12 (ADAS ordinal) -> bits 0/1 (varint or bit-branch) -> bit 15 (inverted s1)
      -> bit 2 (high-bit-terminated byte list) -> bits 3/13 (unsigned varint).
    seq:
      - id: bit12_adas
        type: category_bit12
        if: has_bit12
      - id: bit1_field
        type: category_bit1(has_bit0)
        if: has_bit1
      - id: bit15_byte
        type: s1
        if: not has_bit15
      - id: bit2_list
        type: category_bit2
        if: has_bit2
      - id: bit3_varint
        type: bigend128_u
        if: has_bit3 and not has_bit13
    instances:
      has_bit0:
        value: (word & 0x0001) != 0 and (not is_later or (word & 0x8000) == 0)
      has_bit1:
        value: (word & 0x0002) != 0 and (not is_later or (word & 0x8000) == 0)
      has_bit2:
        value: not is_later and (word & 0x0004) != 0
      has_bit3:
        value: (word & 0x0008) != 0 and (not is_later or (word & 0x0004) == 0)
      has_bits414:
        value: (word & 0x0010) != 0
      has_bit12:
        value: (word & 0x1000) != 0 and (not is_later or (word & 0x0080) == 0)
      has_bit13:
        value: (word & 0x2000) != 0
      bits414_inherited_names:
        value: (word & 0x4000) != 0
      has_bit15:
        value: is_later or (word & 0x8000) != 0
  trailing_category_post_huffman:
    params:
      - id: word
        type: u2
        doc: Initial presence mask (category 0) or continuation mask word (later categories).
      - id: is_later
        type: bool
        doc: True for continuation categories (index >= 1) to apply inheritance rules.
      - id: has_chain
        type: bool
        doc: True when header continuation_masks is non-empty (bit 7 wrapper reads two blocks).
    doc: |
      Category optional fields following bits 4/14 in dispatch order (0x103cc630):
      bit 7 (category record blocks) -> bit 10 (counted string items) -> bit 6
      (section-2 ref, packed conditions, string items) -> bit 5 (B/C/E chain).
      Bit 11 consumes no stream bytes.
    seq:
      - id: bit7_field
        type: category_bit7(has_chain)
        if: has_bit7
      - id: bit10_field
        type: category_bit10
        if: has_bit10
      - id: bit6_field
        type: category_bit6
        if: has_bit6
      - id: bit5_field
        type: category_bit5
        if: has_bit5
    instances:
      has_bit5:
        value: (word & 0x0020) != 0
      has_bit6:
        value: (word & 0x0040) != 0
      has_bit7:
        value: not is_later and (word & 0x0080) != 0
      has_bit10:
        value: (word & 0x0400) != 0
      has_bit11:
        value: (word & 0x0800) != 0
  category_bit12:
    doc: |
      Presence-mask bit 12 field (MyGlobal 0x103c8d28 -> cat+0x14, copied by
      0x103c6108 to edge+0x24; getters 0x103c6584 [callers 0x103acba4, 0x103dec38]
      and 0x103c64a4 [callers 0x103ac578, 0x103dec54]); F11 uses it as an ADAS
      ordinal indexing adas.binary. (Sibling category_bit15 bit15_byte at cat+0x10,
      0x103c8d80 -> edge+0x70, is consumed by 0x103a5920 at 0x10398a38.)
      MyEarly difference (0x103355d0..0x103357b4): MyEarly omits bit 12 here and
      instead reads a 1-byte signed s1 for bit 12 at the very end after bit 5.
    seq:
      - id: adas_ordinal
        type: bigend128_u
  category_bit1:
    params:
      - id: has_bit0
        type: bool
    doc: |
      Presence-mask bits 0/1 field (MyGlobal 0x103c9304 -> 0x103c6a68).
      Populates cat+0x58 / cat+0x5c (0x504-stride shield/language slots + type-6
      bit_branch_extra_u16), copied to edge+0x1c / edge+0x20 (0x103c6110) and read
      via 0x103c654c (wrapper 0x103ac768). MyEarly (0x10333dec -> 0x10331d4c) passes
      category word bit 9 into this decoder, whereas MyGlobal passes 0 (0x103cc6b4).
    seq:
      - id: varint_val
        type: bigend128_u
        if: has_bit0
      - id: bit_branch
        type: trailing_bit_branch
        if: not has_bit0
  trailing_bit_branch:
    doc: Bit-reader branch of bits 0/1 when bit 1 is set and bit 0 is clear (0x103c6a68).
    seq:
      - id: head
        type: bit_branch_group(0.as<s4>, 0.as<s4>)
  bit_branch_group:
    params:
      - id: prev_codes
        type: s4
      - id: prev_n2
        type: s4
    seq:
      - id: run_raw
        type: b2
      - id: c0
        type: b2
      - id: c1
        type: b2
        if: run_raw >= 1
      - id: c2
        type: b2
        if: run_raw >= 2
      - id: extra_enabled
        type: b1
        if: run_raw < 3 and total_n2_here > 0
      - id: extra_flags
        type: b1
        repeat: expr
        repeat-expr: total_n2_here
        if: run_raw < 3 and total_n2_here > 0 and extra_enabled
      - id: align_before_values
        size: 0
        if: run_raw < 3
      - id: values
        type: bigend128_u
        repeat: expr
        repeat-expr: total_codes_here
        if: run_raw < 3
      - id: extra_u16_slots
        type: bit_branch_extra_u16(extra_flags[_index])
        repeat: expr
        repeat-expr: total_n2_here
        if: run_raw < 3 and total_n2_here > 0 and extra_enabled
      - id: next
        type: bit_branch_group(total_codes_here, total_n2_here)
        if: run_raw == 3
    instances:
      entries_here:
        value: "run_raw == 3 ? 3.as<s4> : (run_raw + 1).as<s4>"
      n2_here:
        value: >-
          ((c0 == 2 ? 1.as<s4> : 0.as<s4>)
          + (run_raw >= 1 and c1 == 2 ? 1.as<s4> : 0.as<s4>)
          + (run_raw >= 2 and c2 == 2 ? 1.as<s4> : 0.as<s4>)).as<s4>
      total_codes_here:
        value: (prev_codes + entries_here).as<s4>
      total_n2_here:
        value: (prev_n2 + n2_here).as<s4>
  bit_branch_extra_u16:
    params:
      - id: is_set
        type: bool
    doc: |
      Extra u2 shield key slot gated on code==2 in 0x103c9304 -> 0x103c903c.
      When != 0xffff (-1), 0x103c917c calls 0x103addc4 on common_data section 7
      (road_shield_entry '01CCCSSSSSS') and emits a type-6 attribute entry
      (flags=[0x1082aeb4]); code==4 entries emit section 3/4 language strings.
    seq:
      - id: value
        type: u2
        if: is_set
  category_bit2:
    doc: |
      Presence-mask bit 2 high-bit-terminated byte list (MyGlobal 0x103c8db8 ->
      0x103c6988). Each 7-bit payload byte b undergoes bit permutation
      ((b & 7) << 4) | ((b & 0x18) >> 1) | ((b & 0x40) >> 5) | ((b & 0x20) >> 5)
      and appends into a string at cat+0x18 (copied to edge+0x3c; reverse traversal
      toggles bit 0 ^= 1 in 0x103a5ae4). Exposed by 0x103c63f4 -> wrapper
      0x103ac92c (zero direct BL callers in NavMapPluginMyGlobal.dll).
      MyEarly difference (0x103356a8 -> 0x103356c4): decodes bit 6 (0x103349b0)
      before bit 2 (0x1033399c), allocates 642-byte bit 10 slots vs MyGlobal's
      1284-byte slots, and has no f11_bit9_extension or ADAS consumer.
    seq:
      - id: items
        type: u1
        repeat: until
        repeat-until: (_ & 0x80) != 0
  category_bit7:
    params:
      - id: has_chain
        type: bool
    doc: |
      Presence-mask bit 7 'B'/'C'/'E' category record field (0x103c9408 -> 0x103c790c);
      two 180-byte native blocks when header chain is non-empty (Cat_GetBit7 0x103a5bd8
      copies block0 at cat+0x60 and [cat+0x114] when chained, reversing on clear dir bit).
      Consumed by Wrap_Bit7 (0x103988d0) at 0x10501b88 (road class {2,3,13,15}),
      0x10501ddc (motorway/highway types 9/1/2), and 0x105037f0 (route/lane builder 0x104f5750).
    seq:
      - id: block0
        type: bit7_block
      - id: block1
        type: bit7_block
        if: has_chain
  bit7_block:
    seq:
      - id: count_minus_1
        type: b3
      - id: has_sequence
        type: b1
      - id: has_trailer
        type: b1
      - id: rec_count_raw
        type: b3
      - id: rec_count_ext
        type: b8
        if: rec_count_raw == 7
      - id: sequence
        type: b1
        repeat: expr
        repeat-expr: count_minus_1
        if: has_sequence and count_minus_1 > 0
      - id: align_after_header
        size: 0
      - id: records
        type: bit7_record
        repeat: expr
        repeat-expr: rec_count
        if: rec_count > 0
      - id: trailer
        type: u2
        repeat: expr
        repeat-expr: count
        if: has_trailer
    instances:
      count:
        value: count_minus_1.as<s4> + 1.as<s4>
      rec_count:
        value: "rec_count_raw == 7 ? rec_count_ext.as<s4> : rec_count_raw.as<s4>"
  bit7_record:
    seq:
      - id: category
        type: u1
      - id: value
        type: bigend128_u
      - id: mask
        type: u1
        if: category == 0x42
  category_bit10:
    doc: |
      Presence-mask bit 10 counted string items (0x103c8e98 -> 0x103c7c34).
      Parsed by Wrap_Bit10Strings (0x103986fc) -> 0x10505be0 -> Bit10_MediaParse
      (0x104fc7bc / 0x104fbde8 / 0x104fb67c) and length-prefixed extractor 0x104f40fc.
      Prefixes: 'B' (type 1, always paired 1:1 with 'E' across A4/A12/K8), 'C' (type 4),
      'E' (type 2). Absent on F11 (0 items). Validated across 100% of A4 (43,011 items),
      A12 (47,606 items), and K8 (4,931 items): every 'B' item follows
      `B<decimal_id>;<part_1>|<part_2>|...|<part_k>;`, where each `|`-part concatenates
      `<tag><decimal_len>,<N bytes>` tokens `%MN=`, `%ML=`, `%MD=`, `%MT=`, plus `%EA=`
      at the end of the final part.
    seq:
      - id: byte_len
        type: bigend128_u
      - id: body
        size: byte_len.value
        type: bit10_body
  bit10_body:
    seq:
      - id: items
        type: trailing_string_item
        repeat: eos
  trailing_string_item:
    doc: Length-prefixed byte string (may contain embedded NULs); native slot stride is 0x504.
    seq:
      - id: byte_len
        type: bigend128_u
      - id: raw_bytes
        size: byte_len.value
  category_bit6:
    doc: Presence-mask bit 6 section-2 reference, packed conditions, and optional string items (0x103cae44).
    seq:
      - id: byte_len
        type: bigend128_u
      - id: flags_byte
        type: u1
      - id: body
        size: byte_len.value
        type: bit6_body(flags_byte)
  bit6_body:
    params:
      - id: flags_byte
        type: u1
    doc: |
      Subfields of category_bit6 (0x103cae44).
      - section2_index: common_data sec 2 directional speed strings (<v>%VD=...).
        Consumed by RF_GetSpeed (0x10482684) -> 0x100d23dc..0x100d248c and by
        0x100c6b04..0x100c6c8c (using default speed table 0x107f79b8[0..15] =
        [131,115,95,90,80,70,60,55,50,45,40,35,30,20,8,5] km/h); both scale via
        floor(speed * 2.4953 + 0.5) (equatorial microdeg/s).
      - flag_bit5 (cat+0x15a): RF_GetBit6Bit5 (0x102f4398) gates 12 feature/render paths
        (0x103629b4..0x1036b458), skipping them when nonzero.
      - low_two_bits (cat+0x144): RF_GetBit6Low2 (0x1048279c) -> [248B_obj+0x60] (0x100d23c8)
        and output at 0x10053a2c.
    seq:
      - id: section2_index
        type: bigend128_u
        if: has_section2_ref
      - id: ext_cond_count
        type: u1
        if: raw_cond_count == 7
      - id: cond_headers
        type: bit6_cond_header
        repeat: expr
        repeat-expr: cond_count
        if: cond_count > 0
      - id: align_after_cond_headers
        size: 0
        if: cond_count > 0
      - id: cond_coords
        type: bit6_cond_coords
        repeat: expr
        repeat-expr: cond_count
        if: cond_count > 0
      - id: items
        type: trailing_string_item
        repeat: eos
        if: has_string_items
    instances:
      has_section2_ref:
        value: (flags_byte & 0x80) != 0
      has_string_items:
        value: (flags_byte & 0x40) != 0
      flag_bit5:
        value: (flags_byte & 0x20) != 0
      raw_cond_count:
        value: (flags_byte >> 2) & 7
      low_two_bits:
        value: flags_byte & 3
      cond_count:
        value: "raw_cond_count == 7 ? ext_cond_count.as<s4> : raw_cond_count.as<s4>"
  bit6_cond_header:
    doc: |
      Packed MSB-first condition header (6 bits per condition, byte-aligned after loop).
      Cat_FilterBit6Conds (0x103a5830, cap 32, returning -15 above) filters 16-byte
      entries solely by selector (excluding 1 when query bit 15 == 0, else 2) into
      Wrap_Bit6Conds (0x103989b0) -> 0x10503b7c (0x1009c2a4 vector / 0x104ee9b0 getter);
      0x100c6ffc reads selector and signed coords, leaving the 4-bit code unused.
    seq:
      - id: selector
        type: b2
      - id: code
        type: b4
  bit6_cond_coords:
    seq:
      - id: val0
        type: bigend128_s
      - id: val1
        type: bigend128_s
  category_bit5:
    doc: |
      Presence-mask bit 5 B/C/E category chain (0x103cc4bc -> 0x103cbd10 -> 0x103cbe10).
      Populates 0x504-stride name/phoneme string slots via 0x103e0370 (%ON=, %PN=, %&R=,
      %@X=, %@T=1,B|T|% and phoneme type-4); consumed by Wrap_Bit5Strings (0x103986b0)
      at 0x104b7e60..0x104b8250 (0x104b3f48 checking types 1/2/4) and 0x10505b20.
    seq:
      - id: elements
        type: bit5_element
        repeat: until
        repeat-until: _.is_last
  bit5_element:
    seq:
      - id: tag
        type: u1
      - id: value
        type: bigend128_u
      - id: tail
        type: bit5_b_tail
        if: category == 0x42
    instances:
      is_last:
        value: (tag & 0x80) != 0
      category:
        value: tag & 0x7f
  bit5_b_tail:
    doc: Category 'B' bit-run tail inside bit 5 (0x103cbe10).
    seq:
      - id: head
        type: bit5_tail_group(0.as<s4>, 0.as<s4>)
  bit5_tail_group:
    params:
      - id: prev_codes
        type: s4
      - id: prev_low_codes
        type: s4
    seq:
      - id: run_raw
        type: b2
      - id: c0
        type: b2
      - id: c1
        type: b2
        if: run_raw >= 1
      - id: c2
        type: b2
        if: run_raw >= 2
      - id: extra_vals
        type: b2
        repeat: expr
        repeat-expr: total_low_codes_here
        if: run_raw < 3 and total_low_codes_here > 0
      - id: align_before_values
        size: 0
        if: run_raw < 3
      - id: values
        type: bigend128_u
        repeat: expr
        repeat-expr: total_codes_here
        if: run_raw < 3
      - id: next
        type: bit5_tail_group(total_codes_here, total_low_codes_here)
        if: run_raw == 3
    instances:
      entries_here:
        value: "run_raw == 3 ? 3.as<s4> : (run_raw + 1).as<s4>"
      low_here:
        value: >-
          ((c0 <= 1 ? 1.as<s4> : 0.as<s4>)
          + (run_raw >= 1 and c1 <= 1 ? 1.as<s4> : 0.as<s4>)
          + (run_raw >= 2 and c2 <= 1 ? 1.as<s4> : 0.as<s4>)).as<s4>
      total_codes_here:
        value: (prev_codes + entries_here).as<s4>
      total_low_codes_here:
        value: (prev_low_codes + low_here).as<s4>
  f11_bit9_extension:
    params:
      - id: run_sum
        type: s8
        doc: Sum of explicit run_lengths from trailing_payload_header.
    doc: |
      F11 primary-mask bit-9 trailing geometry-profile / auxiliary vector extension
      (0x103cc224 -> 0x103cb868, docs/f11-attribute-extension.md).
      Verified across all 11,279,052 F11 extensions spanning all 15 flag bytes (0x02,
      0xc0, 0xc4, 0xcc, 0xce, 0xd0, 0xd4, 0xdc, 0xde, 0xf0, 0xf2, 0xf4, 0xf6, 0xfc,
      0xfe; 0 on A4/A12/K8). Profile builders F11Ext_BuildEdge1 (0x103c53a4 at 0x103c6304,
      forward) & F11Ext_BuildEdge0 (0x103c47dc at 0x103c63dc via 0x103c6354, opposite):
      term_u16_a ([ext+0x42]) & high_items ([ext+0x24]) attach at category index 0,
      while term_u16_b ([ext+0x44]) & low_items ([ext+0x34]) attach at cat_end - 1;
      reverse-edge builder fills missing endpoints with sentinel 91000, negates grade_words,
      reverses curvature_col as 1022 - rank (preserving 1023), and shifts heading_col by +/-127.
      ADASIS v2 ProfileShort (<PS>, 0x100d2ca0 -> 0x101d1200 -> 0x101d0104) physical units:
        - curvature_col: ADASIS v2 10-bit non-linear Curvature code passed unmodified
          to ProfileType=1 (0x101d0284; midpoint 511, unknown 1023).
        - grade_words (s2): slope angle in 0.001 degrees (millidegrees; missing
          sentinel 91000 mapped to 1023 at 0x101caf68). ProfileType=4 (0x101d037c)
          computes round(tan(angle * pi/180000) * 1000.0 + 511.5) -> ADASIS v2
          Linear Slope in 0.1% grade units centered at 511 (0..1022 = -51.1%..+51.1%).
        - heading_col (u1): quantized angle in 1.417 deg units (0..254, sentinel 255).
          0x101cb5d4 / 0x101cbadc reverses via (b <= 127 ? b + 127 : b - 127) and
          scales by * 1.417 -> integer degrees (unknown 1023); ProfileType=8
          (0x101d02a4) converts back via * 0.7057163020465772 (1/1.417) + 0.5.
    seq:
      - id: flag_byte
        type: u1
      - id: aux_len
        type: u1
        if: has_aux_vec
      - id: aux_vals
        type: aux_movement_byte
        repeat: expr
        repeat-expr: aux_len
        if: has_aux_vec
      - id: base_len
        type: bigend128_u
        if: has_base_len
      - id: nib_counts
        type: u1
        if: has_nib_counts
      - id: heading_col
        type: u1
        repeat: expr
        repeat-expr: column_entry_count
        if: has_pairs_cols and column_entry_count > 0
      - id: curvature_col
        size: (column_entry_count * 10 + 7) / 8
        type: curvature_ranks_block(column_entry_count)
        if: has_pairs_cols and column_entry_count > 0
      - id: grade_words
        type: s2
        repeat: expr
        repeat-expr: column_entry_count
        if: has_grade_words and column_entry_count > 0
      - id: high_items
        size: 4
        type: packed32_item
        repeat: expr
        repeat-expr: packed32_hi_count
        if: has_high_items and packed32_hi_count > 0
      - id: low_items
        size: 4
        type: packed32_item
        repeat: expr
        repeat-expr: packed32_lo_count
        if: has_low_items and packed32_lo_count > 0
      - id: term_u16_a
        type: s2
        if: has_term_u16_a
      - id: term_u16_b
        type: s2
        if: has_term_u16_b
    instances:
      has_pairs_cols:
        value: (flag_byte & 0x80) != 0
      has_grade_words:
        value: (flag_byte & 0x40) != 0
      has_high_items:
        value: (flag_byte & 0x20) != 0
      has_term_u16_a:
        value: (flag_byte & 0x10) != 0
      has_low_items:
        value: (flag_byte & 0x08) != 0
      has_term_u16_b:
        value: (flag_byte & 0x04) != 0
      has_aux_vec:
        value: (flag_byte & 0x02) != 0
      has_base_len:
        value: (flag_byte & 0xc0) != 0
      has_nib_counts:
        value: (flag_byte & 0x28) != 0
      base_len_val:
        value: "has_base_len ? base_len.value.as<s8> : 0.as<s8>"
      column_entry_count:
        value: "(has_base_len and (base_len_val + run_sum - 1) > 0) ? (base_len_val + run_sum - 1).as<s8> : 0.as<s8>"
      packed32_hi_count:
        value: "(has_nib_counts and has_high_items) ? ((nib_counts >> 4) & 0xf).as<s4> : 0.as<s4>"
      packed32_lo_count:
        value: "(has_nib_counts and has_low_items) ? (nib_counts & 0xf).as<s4> : 0.as<s4>"
  aux_movement_byte:
    doc: |
      Auxiliary movement vector entry inside f11_bit9_extension (flag bit 1, ext+0x14).
      Forwarded via Query_AuxVec (0x103acf3c) -> RF_SetAuxVec (0x1048273c) ->
      RF_GetAuxVec (0x1048293c), read solely at 0x100d2ba8 pushing raw bytes into
      [360B_ADAS_struct + 0xd8] (0x101bffc0 inside 0x100d1ff8 / 0x101e34cc).
    seq:
      - id: raw
        type: u1
    instances:
      owner_to_peer:
        value: (raw & 0x80) != 0
      is_arrival:
        value: (raw & 0x40) != 0
      movement_code:
        value: (raw >> 4) & 0x03
      reserved_bits:
        value: (raw >> 1) & 0x07
        doc: Always 0 across all 98,208 F11 aux bytes; no MyGlobal consumer masks 0x0e after 0x100d2ba8 push into ADAS +0xd8.
      movement_slot:
        value: raw & 0x01
  curvature_ranks_block:
    params:
      - id: entry_count
        type: s8
    doc: Packed MSB-first 10-bit curvature ranks (sentinel 1023; midpoint 511), byte-padded.
    seq:
      - id: ranks
        type: b10
        repeat: expr
        repeat-expr: entry_count
  packed32_item:
    doc: Packed 32-bit MSB-first endpoint item (8+1+5+10+8 bits).
    seq:
      - id: slot_selector
        type: b8
      - id: is_owned_or_alias
        type: b1
      - id: skipped_bits
        type: b5
      - id: curvature_rank
        type: b10
      - id: heading_code
        type: b8
