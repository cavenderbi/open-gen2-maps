meta:
  id: ac_bin
  title: Ford SYNC 2 (Wolverine) Address Coding Database (Data/ac/ac.bin)
  file-extension: bin
  endian: le
doc: |
  Address-coding container and confirmed section/page/city/street/postal/trie
  structures consumed by NavMapPluginMyGlobal.dll and NavMapPluginMyEarly.dll.
  Verified against nav-a4-card, nav-a12-card, nav-f11-card, and nav-k8-card.
  Notes:
  - Header (28 bytes): magic 0xabf7d712, version 2.11, section_count (<=254),
    total_records, flags (bit 4..5 admin_levels, bit 6 word_prefix, bit 7
    filter_extra_records, bit 8 full_32bit_section_offsets; bits 0..3
    [0x0003 on all 4 cards] and bits 9..15 [0] have no reader in
    NavMapPluginMyGlobal.dll).
  - Each section begins with a 12-byte header (packed index+count, payload
    CRC-32, city_id_base), followed by 13 group descriptors (section 0) or
    24 group descriptors (sections >= 1), followed by (page_count + 1)
    8-byte page index entries where the final uncounted entry is the
    terminal pair (section_byte_size, 0). Section table raw_offset bit 31
    is 0 on all sections across all 4 cards.
  - Section 0 groups:
      0: country_table_page — Country records (12B fixed)
      1: state_table_page — State records (24B fixed)
      2: city_slot_page — City slot pages (3B cluster_base + u16 slot offsets +
         13/15B city records + u16 cluster deltas)
      3: cluster_directory_page — Cluster directory pages (3B city_delta_base +
         u16 slot offsets + 8B header + u16 city deltas)
      4: v22_list_page — Nearby city IDs per city (<=10 v22_be IDs/slot)
      5: (Empty on all 4 cards; NavMapPluginMyGlobal.dll FUN_105710cc reads
         flat sorted 4-byte <u16 key_city_id, u16 val_city_id> pairs via
         sec0_group5_pair_page; NavMapPluginMyEarly.dll 0x1009d5bc reads slotted
         1B length-prefixed UTF-8 strings)
      6: global_dictionary_page — Fragment/synonym dictionary (14-bit ranged
         Pascal UTF-8 aliases + 2-bit slot tags)
      7: v22_list_page — Global name lists (v22_be group 8 string IDs)
      8: global_display_string_page — Global display strings (u1 language + UTF-8)
      9/10/11: admin_directory_page — Country/State/City directory rows (8B <iI>
         pointing to group 12)
      12: trie_page — Breadth-first admin/city search trie pages
  - Regional (section >= 1) groups:
      0: regional_street_page — Street records (12B header + u16 slot offsets +
         flags/cluster_delta/v22_be name_list_delta/optional u16 house_list)
      1: regional_highway_index_page — Major roads/highways (flat u4[] Group 11
         name_list_ids)
      2: regional_map_ref_page — Map-reader reference runs (u4 first_word +
         u1 count + u4[] second_words)
      3: regional_intersection_page — Street intersections (v22_be street_delta +
         u3_le point_id)
      4: regional_highway_exit_page — Highway exits indexed by (grp1_idx<<1)|dir
         (20B anchor + delta records; read by NavMapPluginMyEarly.dll, absent
         from NavMapPluginMyGlobal.dll)
      5: regional_name_streets_page — Group 12 name -> street_id list
         (v15_be distinct_city_count + v22_be[] street_id_deltas)
      6: v22_list_page — Name variant lists (v22_be[] Group 12 name_id deltas)
      7: regional_postal_page — Postal/ZIP codes + city ID lists
      8: regional_sub_postal_page — Split sub-postcodes (F11 only: u16 Group 7
         slot + suffix + v22_be[] street_id_deltas)
      9: v22_list_page — City -> postal Group 7 slot IDs (v22_be[])
      10: v22_list_page — Street -> even-tagged postal Group 7 slot IDs (v22_be[])
      11: v22_list_page — Street/highway -> Group 12 name_id lists (v22_be[])
      12: regional_name_page — Regional street names + trailing local token table
      13: (Empty on all 4 cards; NavMapPluginMyGlobal.dll FUN_10571af4 reads
         slotted 14-byte house-point entries via regional_house_point_page
         only when names_per_record == 4; NavMapPluginMyEarly.dll 0x1009e88c
         uses bit-15 range deltas)
      14/15: regional_street_point_page — City/Postal street -> intersection
         point runs (scope_id, high_name_bucket, count, (u3 name_id, u3 point_id)[])
      16: regional_coordinate_page — Intersection coordinates ((s2, s2, u2 count) +
         24-bit 12/12-bit delta coordinates * 2 ticks)
      17: regional_phoneme_page — ASR phoneme strings (ASCII[3] lang + u1 len + bytes;
         read in NavMapPluginMyGlobal.dll 0x10575ebc via 0x1057f37c -> 0x10569f90;
         absent from NavMapPluginMyEarly.dll)
      18/19/20/21: admin_directory_page — City/Postal/Street/Cluster search trie
         directories (8B <iI> pointing to group 23)
      22: paired_directory_page — Paired (city+postal) trie directory (12B <iiI>
         pointing to group 23)
      23: trie_page — Breadth-first regional search trie pages
seq:
  - id: header
    type: file_header
  - id: section_table
    type: section_entry(_index.as<s4>)
    repeat: expr
    repeat-expr: header.section_count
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
        value: "b0.as<u4> | (b1.as<u4> << 8) | (b2.as<u4> << 16)"

  file_header:
    seq:
      - id: magic
        type: u4
        doc: "0xabf7d712 (rejected by FUN_10570004 otherwise)."
      - id: flags
        type: u2
        doc: "Bits 4..8 are read in NavMapPluginMyGlobal.dll (Early v1.26 reads only bits 4..5); bits 0..3 (0x3 on all 4 cards) and 9..15 (0) have no reader in either DLL."
      - id: names_per_record
        type: u2
        doc: "Dataset profile/region selector (1=A4/A12, 3=F11, 8=K8; compared against 3/4/5 in NavMapPluginMyGlobal.dll)."
      - id: packed_counts
        type: u4
        doc: "Low byte = section_count (<255); upper 24 bits = total_records."
      - id: version_major
        type: u2
        doc: "Must be 2."
      - id: version_minor
        type: u2
        doc: "Must be 11."
      - id: build_stamp
        type: u4
        doc: "Build timestamp in Unix seconds."
      - id: file_size
        type: u4
        doc: "Declared total file size in bytes."
      - id: reserved
        type: u4
    instances:
      section_count:
        value: "(packed_counts & 0xff).as<u4>"
      total_records:
        value: "((packed_counts >> 8) & 0xffffff).as<u4>"
      admin_levels:
        value: "((flags >> 4) & 0x3).as<u4>"
        doc: "Administrative levels above street (2=state+city on A4/A12/K8; 1=country on F11)."
      word_prefix:
        value: "(flags & 0x40) != 0"
        doc: "Bit 6: word-prefix index (must match Services/AC/WordPrefix@num)."
      filter_extra_records:
        value: "(flags & 0x80) != 0"
        doc: "Bit 7: filter out records carrying the optional u16 field."
      full_32bit_section_offsets:
        value: "(flags & 0x100) != 0"
        doc: "Bit 8: if false, mask section offsets with 0x7fffffff."
      unexplained_low_bits:
        value: "(flags & 0x3).as<u4>"

  section_entry:
    params:
      - id: sec_idx
        type: s4
    seq:
      - id: raw_offset
        type: u4
      - id: page_count
        type: u4
    instances:
      offset:
        value: "(_root.header.full_32bit_section_offsets ? raw_offset : (raw_offset & 0x7fffffff)).as<u8>"
      offset_flag_bit31:
        value: "(not _root.header.full_32bit_section_offsets) and ((raw_offset & 0x80000000) != 0)"
      end_offset:
        value: "(sec_idx + 1 < _root.header.section_count.as<s4> ? _root.section_table[sec_idx + 1].offset : _root.header.file_size.as<u8>)"
      byte_size:
        value: "(end_offset - offset).as<u8>"
      body:
        pos: offset
        io: _root._io
        type: section_data(sec_idx, offset, page_count, byte_size)
        doc: "Lazy section metadata and page directory; omits size to avoid buffering up to 195 MB."

  section_data:
    params:
      - id: sec_idx
        type: s4
      - id: sec_base
        type: u8
      - id: declared_page_count
        type: u4
      - id: declared_byte_size
        type: u8
    seq:
      - id: packed_id_and_count
        type: u4
      - id: payload_crc32
        type: u4
        doc: "IEEE CRC-32 of section payload bytes from payload_start_rel to section end."
      - id: city_id_base
        type: u4
        doc: "0xffffffff in section 0; first city_id in per-state sections (FUN_1056f0fc)."
      - id: groups
        type: group_entry(_index.as<s4>)
        repeat: expr
        repeat-expr: group_count
      - id: page_index
        type: page_index_entry(sec_base, _index.as<s4>)
        repeat: expr
        repeat-expr: declared_page_count
      - id: terminal_entry
        type: terminal_index_entry
        doc: "Uncounted (page_count + 1) terminal entry: (section_byte_size, 0)."
    instances:
      section_index:
        value: "(packed_id_and_count & 0xff).as<u4>"
      page_count:
        value: "((packed_id_and_count >> 8) & 0xffffff).as<u4>"
      group_count:
        value: "(sec_idx == 0 ? 13 : 24).as<s4>"
      index_start_rel:
        value: "(12 + group_count * 4).as<u4>"
      payload_start_rel:
        value: "(12 + group_count.as<s8> * 4 + (declared_page_count.as<s8> + 1) * 8).as<u4>"
      has_valid_terminal:
        value: "terminal_entry.section_byte_size.as<u8> == declared_byte_size and terminal_entry.zero_bound == 0"

  group_entry:
    params:
      - id: group_idx
        type: s4
    seq:
      - id: raw
        type: u4
    instances:
      start_page:
        value: "(raw & 0x7fff).as<u4>"
      page_count_raw:
        value: "((raw >> 15) & 0x1ffff).as<u4>"
        doc: "17-bit page count; wraps mod 131072 when a section exceeds 131071 pages (e.g. F11 sec 39 grp 23)."
      is_empty:
        value: "(raw & 0xffff8000) == 0"

  terminal_index_entry:
    seq:
      - id: section_byte_size
        type: u4
      - id: zero_bound
        type: u4

  page_index_entry:
    params:
      - id: sec_base
        type: u8
      - id: page_idx
        type: s4
    seq:
      - id: encoded_offset
        type: u4
      - id: logical_bound
        type: u4
        doc: "Cumulative logical ID bound (FUN_1056eb98) or 0 in direct trie groups."
    instances:
      is_compressed:
        value: "(encoded_offset & 0x80000000) != 0"
      rel_offset:
        value: "(encoded_offset & 0x7fffffff).as<u4>"
      abs_offset:
        value: "sec_base + rel_offset.as<u8>"
      next_rel_offset:
        value: "(page_idx.as<u4> + 1 < _parent.declared_page_count ? _parent.page_index[page_idx + 1].rel_offset.as<u4> : _parent.terminal_entry.section_byte_size.as<u4>).as<u4>"
      stored_size:
        value: "(next_rel_offset.as<u4> - rel_offset.as<u4>).as<u4>"
      page:
        pos: abs_offset
        size: stored_size
        io: _root._io
        type: page_envelope(is_compressed)

  page_envelope:
    params:
      - id: is_compressed
        type: bool
    seq:
      - id: decompressed_size_u3
        type: u3_le
        if: is_compressed
      - id: zlib_body
        size-eos: true
        process: zlib
        if: is_compressed
      - id: raw_body
        size-eos: true
        if: not is_compressed
    instances:
      expected_size:
        value: "(is_compressed ? decompressed_size_u3.value.as<u4> : _io.size.as<u4>).as<u4>"
      payload:
        value: "is_compressed ? zlib_body : raw_body"

  country_table_page:
    doc: "Section 0 Group 0 decompressed/raw page (12-byte country records)."
    seq:
      - id: entries
        type: country_record
        repeat: eos

  country_record:
    seq:
      - id: name_list_id
        type: u4
      - id: first_state
        type: u2
      - id: last_state
        type: u2
      - id: iso_code
        type: str
        size: 4
        encoding: ASCII

  state_table_page:
    doc: "Section 0 Group 1 decompressed/raw page (24-byte state records)."
    seq:
      - id: entries
        type: state_record
        repeat: eos

  state_record:
    seq:
      - id: parent_country
        type: u4
      - id: name_list_id
        type: u4
      - id: first_city
        type: u4
      - id: last_city
        type: u4
      - id: first_cluster
        type: u4
      - id: last_cluster
        type: u4

  city_slot_page:
    doc: |
      Section 0 Group 2 decompressed page (FUN_1056eebc / FUN_10570dd0).
      Begins with a 3-byte cluster_base, followed by (record_count + 1) u16
      slot offsets relative to offset 3, then 13/15-byte city records with
      trailing u16 cluster deltas.
    seq:
      - id: cluster_base
        type: u3_le
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: city_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  city_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "3.as<u4> + (idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "3.as<u4> + _parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: city_record

  city_record:
    seq:
      - id: lead
        type: u2
      - id: optional_u16
        type: u2
        if: has_optional
      - id: name_list_id
        type: u3_le
      - id: lat_raw
        type: s4
        doc: "Latitude in 1e-5 degrees."
      - id: lon_raw
        type: s4
        doc: "Longitude in 1e-5 degrees."
      - id: cluster_deltas
        type: u2
        repeat: eos
        doc: "Trailing u16 deltas added to page cluster_base (FUN_10570dd0)."
    instances:
      flag_bit15:
        value: "((lead >> 15) & 1).as<u4>"
      has_optional:
        value: "(lead & 0x4000) != 0"
      state_id:
        value: "(lead & 0x3fff).as<u4>"
      word0:
        value: "((lead >> 15) | (((lead >> 14) & 1) << 1) | ((lead & 0x3fff) << 2)).as<u4>"
        doc: "FUN_1056eebc out[0]."
      word1:
        value: "(has_optional ? optional_u16.as<u4> : 0xffffffff.as<u4>)"
        doc: "FUN_1056eebc out[1]."

  admin_directory_page:
    doc: "Section 0 Group 9/10/11 directory mapping parent admin IDs to Group 12 trie pages."
    seq:
      - id: rows
        type: admin_directory_row
        repeat: eos

  admin_directory_row:
    seq:
      - id: parent_id
        type: s4
      - id: packed
        type: u4
    instances:
      kind:
        value: "(packed & 0x7f).as<u4>"
      language:
        value: "((packed >> 7) & 0xff).as<u4>"
      relative_page:
        value: "((packed >> 15) & 0x1ffff).as<u4>"

  trie_page:
    doc: "Breadth-first inline/indirect search trie page (Section 0 Group 12; Regional Group 23)."
    seq:
      - id: nodes
        type: trie_node
        repeat: eos

  trie_node:
    seq:
      - id: byte0
        type: u1
      - id: byte1
        type: u1
      - id: value_b0
        type: u1
      - id: value_b1
        type: u1
        if: value_width >= 2
      - id: value_b2
        type: u1
        if: value_width >= 3
      - id: value_b3
        type: u1
        if: value_width >= 4
      - id: literal_text
        type: str
        size: payload_len
        encoding: UTF-8
        if: not is_ref and payload_len > 0
      - id: ref_bytes
        size: payload_len
        if: is_ref and payload_len > 0
    instances:
      value_width:
        value: "(((byte0 >> 6) & 0x3) + 1).as<s4>"
      is_ref:
        value: "(byte0 & 0x20) != 0"
      result_kind:
        value: "((byte0 >> 2) & 0x3).as<u4>"
      is_result_leaf:
        value: "(byte0 & 0x0c) == 4"
      node_type:
        value: "(byte0 & 0x3).as<u4>"
        doc: "0=inline_branch (value=child_count), 1=leaf, 2=indirect_branch (value=cache_key), 3=leaf_variant."
      word_boundary:
        value: "(byte1 & 0x1) != 0"
      payload_len:
        value: "((byte1 >> 1) & 0x7f).as<s4>"
      b1_term:
        value: "(value_width >= 2 ? value_b1.as<u4> : 0.as<u4>)"
      b2_term:
        value: "(value_width >= 3 ? value_b2.as<u4> : 0.as<u4>)"
      b3_term:
        value: "(value_width >= 4 ? value_b3.as<u4> : 0.as<u4>)"
      value:
        value: "(value_b0.as<u4> | (b1_term << 8) | (b2_term << 16) | (b3_term << 24))"
      node_size:
        value: "(2 + value_width + payload_len).as<s4>"

  v15_be:
    doc: "1- or 2-byte big-endian unsigned varint (bit 7 = 2-byte continuation)."
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
        if: b0 >= 128
    instances:
      value:
        value: "(b0 < 128 ? b0.as<u4> : (((b0 & 0x7f).as<u4> << 8) | b1.as<u4>))"

  v22_be:
    doc: "1-, 2-, or 3-byte big-endian unsigned varint (<128 -> 1B; 128..191 -> 2B; >=192 -> 3B)."
    seq:
      - id: b0
        type: u1
      - id: b1
        type: u1
        if: b0 >= 128
      - id: b2
        type: u1
        if: b0 >= 192
    instances:
      b1_term:
        value: "(b0 >= 128 ? b1.as<u4> : 0.as<u4>)"
      b2_term:
        value: "(b0 >= 192 ? b2.as<u4> : 0.as<u4>)"
      term1:
        value: "(b0 < 128 ? b0.as<u4> : 0.as<u4>)"
      term2:
        value: "(b0 >= 128 and b0 < 192 ? (((b0 & 0x3f).as<u4> << 8) | b1_term).as<u4> : 0.as<u4>)"
      term3:
        value: "(b0 >= 192 ? (((b0 & 0x3f).as<u4> << 16) | (b1_term << 8) | b2_term).as<u4> : 0.as<u4>)"
      value:
        value: "(term1 | term2 | term3).as<u4>"

  v22_list_page:
    doc: |
      Generic u16 slot-table page whose slots hold repeat-to-eos v22_be lists.
      Used by Section 0 Group 4 (nearby city IDs, <=10 per city),
      Section 0 Group 7 (global display string IDs),
      Regional Group 6 (name_id delta lists within Group 12),
      Regional Group 9 (postal Group 7 slot IDs per city),
      Regional Group 10 (even-tagged postal Group 7 slot IDs per street), and
      Regional Group 11 (Group 12 name_id lists per street/highway).
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: v22_list_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  v22_list_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: v22_list_record

  v22_list_record:
    seq:
      - id: values
        type: v22_be
        repeat: eos

  cluster_directory_page:
    doc: "Section 0 Group 3: 3-byte city_delta_base + u16 slot offsets + cluster records."
    seq:
      - id: city_delta_base
        type: u3_le
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: cluster_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  cluster_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "3.as<u4> + (idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "3.as<u4> + _parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: cluster_record

  cluster_record:
    seq:
      - id: state_id
        type: u2
      - id: first_street
        type: u3_le
      - id: last_street
        type: u3_le
      - id: city_deltas
        type: u2
        repeat: eos

  sec0_group5_pair_page:
    doc: |
      Section 0 Group 5 (empty on all 4 golden cards).
      NavMapPluginMyGlobal.dll FUN_105710cc (called by 0x10573c30 when city_record
      bit 1 is clear) scans a flat array of 4-byte pairs sorted by key_city_id
      with no u16 slot offset table. NavMapPluginMyEarly.dll 0x1009d5bc instead
      reads a u16-slotted table of 1B length-prefixed strings.
    seq:
      - id: entries
        type: sec0_group5_pair
        repeat: eos

  sec0_group5_pair:
    seq:
      - id: key_city_id
        type: u2
      - id: val_city_id
        type: u2

  global_dictionary_page:
    doc: "Section 0 Group 6: tagged u16 slot offsets (bits 14..15 flags) + length-prefixed UTF-8 alias runs."
    seq:
      - id: first_offset_raw
        type: u2
      - id: remaining_offsets_raw
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      first_offset:
        value: "(first_offset_raw & 0x3fff).as<s4>"
      record_count:
        value: "(first_offset / 2 - 1).as<s4>"
      slots:
        type: dictionary_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  dictionary_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      raw_start:
        value: "(idx == 0 ? _parent.first_offset_raw.as<u4> : _parent.remaining_offsets_raw[idx - 1].as<u4>)"
      flags:
        value: "((raw_start >> 14) & 0x3).as<u4>"
      start_off:
        value: "(raw_start & 0x3fff).as<u4>"
      end_off:
        value: "(_parent.remaining_offsets_raw[idx] & 0x3fff).as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: dictionary_record

  dictionary_record:
    seq:
      - id: aliases
        type: pascal_utf8_string
        repeat: eos

  pascal_utf8_string:
    seq:
      - id: len
        type: u1
      - id: text
        type: str
        size: len
        encoding: UTF-8

  global_display_string_page:
    doc: "Section 0 Group 8: u16 slot offsets + (u1 language, UTF-8 text)."
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: display_string_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  display_string_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: global_display_string_record

  global_display_string_record:
    seq:
      - id: language
        type: u1
      - id: text
        type: str
        size-eos: true
        encoding: UTF-8

  regional_street_page:
    doc: "Section >= 1 Group 0: 12-byte prefix + u16 slot offsets + variable-length street records."
    seq:
      - id: cluster_base
        type: u4
      - id: name_list_base
        type: u4
      - id: reserved_zero
        type: u4
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: regional_street_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  regional_street_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "12.as<u4> + (idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "12.as<u4> + _parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_street_record

  regional_street_record:
    seq:
      - id: flags
        type: u1
      - id: cluster_delta_u1
        type: u1
        if: not has_wide_cluster
      - id: cluster_delta_u2
        type: u2
        if: has_wide_cluster
      - id: name_list_delta
        type: v22_be
      - id: house_list_id
        type: u2
        if: has_house_list
    instances:
      has_house_list:
        value: "(flags & 0x02) != 0"
      has_wide_cluster:
        value: "(flags & 0x04) != 0"
      cluster_delta:
        value: "(has_wide_cluster ? cluster_delta_u2.as<u4> : cluster_delta_u1.as<u4>)"

  regional_highway_index_page:
    doc: "Section >= 1 Group 1: flat u4 array of regional Group 11 name_list_id values for major roads/highways."
    seq:
      - id: name_list_ids
        type: u4
        repeat: eos

  regional_map_ref_page:
    doc: |
      Section >= 1 Group 2: u16 slot offsets + map-reader key runs.
      FUN_10570168 + 0x1058ca4c emit (first_word, second_word) pairs unpacked by
      0x1039ff18 into lmore_data keys: rec_idx = first_word >> 8, family =
      first_word & 0xf, selector = second_word & 0x3ff, ordinal = (second_word >> 10) & 0x3ff,
      dir = (second_word >> 20) & 1, cat_idx = (second_word >> 21) & 0x7ff.
      0x10593b00 queries 0x103a53a4 (%LS/%LE/%RS/%RE) and 0x103973ec geometry.
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: map_ref_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  map_ref_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_map_ref_record

  regional_map_ref_record:
    seq:
      - id: runs
        type: map_ref_run
        repeat: eos

  map_ref_run:
    seq:
      - id: first_word
        type: u4
      - id: second_count
        type: u1
      - id: second_words
        type: u4
        repeat: expr
        repeat-expr: second_count

  regional_intersection_page:
    doc: "Section >= 1 Group 3: u16 slot offsets + (v22_be street_delta, u3_le point_id) links."
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: intersection_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  intersection_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_intersection_record

  regional_intersection_record:
    seq:
      - id: links
        type: intersection_link
        repeat: eos

  intersection_link:
    seq:
      - id: street_delta
        type: v22_be
      - id: point_id
        type: u3_le

  regional_highway_exit_page:
    doc: "Section >= 1 Group 4: u16 slot offsets + optional highway exit lists indexed by (group1_idx << 1) | dir."
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: highway_exit_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  highway_exit_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_highway_exit_record

  regional_highway_exit_record:
    seq:
      - id: anchor
        type: highway_exit_anchor
        if: _io.size > 0
      - id: deltas
        type: highway_exit_delta
        repeat: eos
        if: _io.size > 0

  highway_exit_anchor:
    seq:
      - id: city_id
        type: u3_le
      - id: direction
        type: u1
      - id: name_list_id
        type: u4
      - id: number_list_id
        type: u4
      - id: lon_raw
        type: s4
      - id: lat_raw
        type: s4

  highway_exit_delta:
    seq:
      - id: flags
        type: u1
      - id: city_delta
        type: v22_be
      - id: name_list_delta
        type: v22_be
      - id: number_list_delta
        type: v22_be
      - id: lon_delta
        type: v22_be
      - id: lat_delta
        type: v22_be
    instances:
      direction:
        value: "(flags & 0x01).as<u4>"
      neg_city:
        value: "(flags & 0x02) != 0"
      neg_name_list:
        value: "(flags & 0x04) != 0"
      neg_number_list:
        value: "(flags & 0x08) != 0"
      neg_lon:
        value: "(flags & 0x10) != 0"
      neg_lat:
        value: "(flags & 0x20) != 0"

  regional_name_streets_page:
    doc: "Section >= 1 Group 5: u16 slot offsets + (v15_be distinct_city_count, v22_be[] street_id_deltas)."
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: name_streets_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  name_streets_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_name_streets_record

  regional_name_streets_record:
    seq:
      - id: distinct_city_count
        type: v15_be
      - id: street_id_deltas
        type: v22_be
        repeat: eos

  regional_postal_page:
    doc: "Section >= 1 Group 7: u16 slot offsets + regional postal codes and city ID lists."
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: postal_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  postal_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_postal_record

  regional_postal_record:
    seq:
      - id: flags_and_len
        type: u1
      - id: code
        type: str
        size: code_len
        encoding: ASCII
      - id: city_ids
        type: v22_be
        repeat: eos
    instances:
      filtered_city_choice:
        value: "(flags_and_len & 0x80) != 0"
      code_len:
        value: "(flags_and_len & 0x7f).as<s4>"

  regional_sub_postal_page:
    doc: "Section >= 1 Group 8 (F11 split postcodes): u16 slot offsets + Group 7 ref, suffix, and street deltas."
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: sub_postal_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  sub_postal_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_sub_postal_record

  regional_sub_postal_record:
    seq:
      - id: group7_slot
        type: u2
      - id: flags_and_len
        type: u1
      - id: suffix
        type: str
        size: suffix_len
        encoding: ASCII
      - id: street_id_deltas
        type: v22_be
        repeat: eos
    instances:
      filtered_city_choice:
        value: "(flags_and_len & 0x80) != 0"
      suffix_len:
        value: "(flags_and_len & 0x7f).as<s4>"

  regional_name_page:
    doc: "Section >= 1 Group 12: tagged u16 name offsets (14-bit offset + bit 15 variant_family flag) + trailing token table."
    seq:
      - id: first_offset_raw
        type: u2
      - id: remaining_offsets_raw
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      first_offset:
        value: "(first_offset_raw & 0x3fff).as<s4>"
      record_count:
        value: "(first_offset / 2 - 1).as<s4>"
      token_table_offset:
        value: "(remaining_offsets_raw[record_count - 1] & 0x3fff).as<s8>"
      slots:
        type: regional_name_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count
      token_table:
        pos: token_table_offset
        size: _io.size - token_table_offset
        io: _io
        type: regional_token_table

  regional_name_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      raw_start:
        value: "(idx == 0 ? _parent.first_offset_raw.as<u4> : _parent.remaining_offsets_raw[idx - 1].as<u4>)"
      has_variant_family:
        value: "(raw_start & 0x8000) != 0"
      start_off:
        value: "(raw_start & 0x3fff).as<u4>"
      end_off:
        value: "(_parent.remaining_offsets_raw[idx] & 0x3fff).as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_name_record(has_variant_family)

  regional_name_record:
    params:
      - id: has_variant_family
        type: bool
    seq:
      - id: language
        type: u1
      - id: variant_family
        type: v22_be
        if: has_variant_family
      - id: token_ids
        type: v15_be
        repeat: eos

  regional_token_table:
    seq:
      - id: first_offset_raw
        type: u2
      - id: remaining_offsets_raw
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      first_offset:
        value: "(first_offset_raw & 0x7fff).as<s4>"
      record_count:
        value: "(first_offset / 2 - 1).as<s4>"
      slots:
        type: regional_token_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  regional_token_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      raw_start:
        value: "(idx == 0 ? _parent.first_offset_raw.as<u4> : _parent.remaining_offsets_raw[idx - 1].as<u4>)"
      has_dict_id:
        value: "(raw_start & 0x8000) != 0"
      start_off:
        value: "(raw_start & 0x7fff).as<u4>"
      end_off:
        value: "(_parent.remaining_offsets_raw[idx] & 0x7fff).as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_token_record(has_dict_id)

  regional_token_record:
    params:
      - id: has_dict_id
        type: bool
    seq:
      - id: dict_id
        type: v15_be
        if: has_dict_id
      - id: text
        type: str
        size-eos: true
        encoding: UTF-8

  regional_house_point_page:
    doc: |
      Section >= 1 Group 13 (empty on all 4 golden cards): u16 slot offsets indexed by
      Regional Group 0 house_list_id (when street flags & 0x02 != 0).
      NavMapPluginMyGlobal.dll FUN_10571af4 (called at 0x1057e5a0 only when
      names_per_record == 4) reads 14-byte records (u2 house_num, 4 skipped bytes,
      s4 coord_x, s4 coord_y) and matches exact or closest same-parity house_num.
      NavMapPluginMyEarly.dll 0x1009e88c (also gated on names_per_record == 4) uses
      u2 start_raw (bit 15 enables u1 range_delta), 4 skipped bytes, s4 coord_x, s4 coord_y.
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: house_point_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  house_point_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_house_point_record

  regional_house_point_record:
    seq:
      - id: entries
        type: house_point_entry
        repeat: eos

  house_point_entry:
    seq:
      - id: house_num
        type: u2
      - id: unused
        type: u4
      - id: coord_x
        type: s4
      - id: coord_y
        type: s4

  regional_street_point_page:
    doc: "Section >= 1 Groups 14 (city->street->point) and 15 (postal->street->point): runs of (scope_id, high_name_bucket, entry_count)."
    seq:
      - id: runs
        type: street_point_run
        repeat: eos

  street_point_run:
    seq:
      - id: scope_id
        type: u2
      - id: high_name_bucket
        type: u2
      - id: entry_count
        type: u2
      - id: entries
        type: street_point_entry
        repeat: expr
        repeat-expr: entry_count

  street_point_entry:
    seq:
      - id: name_id
        type: u3_le
      - id: point_id
        type: u3_le

  regional_coordinate_page:
    doc: "Section >= 1 Group 16: runs of (lon_base, lat_base, point_count) with 24-bit packed 12/12-bit coordinate deltas (* 2 ticks)."
    seq:
      - id: runs
        type: coordinate_run
        repeat: eos

  coordinate_run:
    seq:
      - id: lon_base
        type: s2
      - id: lat_base
        type: s2
      - id: point_count
        type: u2
      - id: points
        type: coordinate_delta
        repeat: expr
        repeat-expr: point_count

  coordinate_delta:
    seq:
      - id: raw
        type: u3_le
    instances:
      lon_delta:
        value: "((raw.value >> 12) & 0xfff).as<u4>"
      lat_delta:
        value: "(raw.value & 0xfff).as<u4>"

  regional_phoneme_page:
    doc: "Section >= 1 Group 17: u16 slot offsets + (ASCII[3] language_code, u1 phoneme_len, phoneme_bytes) runs. Read in NavMapPluginMyGlobal.dll 0x10575ebc (called by 0x1057f37c -> 0x10569f90); absent from NavMapPluginMyEarly.dll."
    seq:
      - id: first_slot_offset
        type: u2
      - id: remaining_slot_offsets
        type: u2
        repeat: expr
        repeat-expr: record_count
    instances:
      record_count:
        value: "(first_slot_offset / 2 - 1).as<s4>"
      slots:
        type: phoneme_slot_slice(_index.as<s4>)
        repeat: expr
        repeat-expr: record_count

  phoneme_slot_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: "(idx == 0 ? _parent.first_slot_offset.as<u4> : _parent.remaining_slot_offsets[idx - 1].as<u4>)"
      end_off:
        value: "_parent.remaining_slot_offsets[idx].as<u4>"
      record:
        pos: start_off
        size: end_off - start_off
        io: _parent._io
        type: regional_phoneme_record

  regional_phoneme_record:
    seq:
      - id: entries
        type: phoneme_entry
        repeat: eos

  phoneme_entry:
    seq:
      - id: language_code
        type: str
        size: 3
        encoding: ASCII
      - id: phoneme_len
        type: u1
      - id: phoneme_bytes
        size: phoneme_len

  paired_directory_page:
    doc: "Section >= 1 Group 22 (city+postal paired trie directory); shares packed field layout with Group 18..21 admin_directory_page."
    seq:
      - id: rows
        type: paired_directory_row
        repeat: eos

  paired_directory_row:
    seq:
      - id: scope_a
        type: s4
      - id: scope_b
        type: s4
      - id: packed
        type: u4
    instances:
      kind:
        value: "(packed & 0x7f).as<u4>"
      language:
        value: "((packed >> 7) & 0xff).as<u4>"
      relative_page:
        value: "((packed >> 15) & 0x1ffff).as<u4>"
