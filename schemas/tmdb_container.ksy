meta:
  id: tmdb_container
  title: Wolverine Data/tmdb Container (.tmdb - PI, PF, SC)
  file-extension: tmdb
  endian: le
doc: |
  Container format for Ford SYNC 2 (Wolverine) TMDB databases:
  - Per-language POI spatial indexes (`PI`): Data/tmdb/{ENG,FRE,LLT,SPA}/*.tmdb
  - Master POI database (`PF`): Data/tmdb/poi_data_nauc.tmdb, poi_data_anz.tmdb
  - Traffic shortcut databases (`SC`): Data/traffic_data/compiler-*.tmdb

  Verified across all 724 .tmdb files (A4: 258, A12: 310, F11: 2, K8: 154) and NavMapPluginMyGlobal.dll:
  - Envelope & MD5 footer: 0x1052b470, 0x1052b21c, 0x1052ae74, 0x1052a8ac, 0x10611214
  - Feature vectors & prefixes: 0x10539b54, 0x10541db4
  - SpatialIndexTwoLevel: 0x1055025c, 0x105501a0, 0x10550070, 0x1053a4c8, 0x10551270
  - GridIndexEx primary header & records: 0x10626504, 0x10625dc4, 0x10625e08, 0x1045c04c
  - GridIndexEx sidecar & auxiliary lookup: 0x10540c78, 0x10541454
  - NavMapPluginMyEarly.dll (`0x100edf3c`, `0x100f9ecc`, `0x1010525c`): identical header handling (`[4, 20)` and `[28, 30)` unread), but uses 8-byte (`count << 3`) spatial/`inverted_index` entries instead of `MyGlobal`'s 12-byte (`* 0xc`) stride; CERF traces confirm `/ENG/*.tmdb` is opened on demand during City/State lookups while `/LLT/0.tmdb` opens at boot.
seq:
  - id: magic
    contents: [0xfe, 0x44, 0x4d, 0x54]
    doc: Signature 0xFE followed by ASCII "DMT".
  - id: header_unknown_words
    type: u4
    repeat: expr
    repeat-expr: 3
    doc: FixedFields[0..2]; read into DATABASE+0x18..0x24 by 0x1052b470 (0x1052b4e0) and unread on all traced paths. Stock [0x01000000, 0x01000000, 0] across all 724 files on A4/A12/F11/K8 (first two words match packed 0x01000000 version from 0x10611214).
  - id: header_size_minus_4
    type: u4
    doc: FixedConstants[0] (DATABASE+0x24); stock 28 (0x1c) across all 724 files, matching the 28-byte initial header read length (mov r2, #0x1c at 0x1052b4e0), unread on traced paths.
  - id: feature_table_offset
    type: u4
    doc: Absolute offset of the outer feature table (stock 30).
  - id: footer_offset
    type: u4
    doc: Absolute offset of the 16-byte raw MD5 footer over [0, footer_offset); equals EOF - 16.
  - id: reserved_zero
    type: u2
    doc: Stock value 0 across all 724 files on A4/A12/F11/K8; skipped between [0, 28) header read and feature_table_offset (30) read at 0x1052b268.
instances:
  feature_table:
    pos: feature_table_offset
    type: outer_feature_table
    doc: Outer feature-entry table at feature_table_offset (stock 30).
  primary_section:
    pos: feature_table.entries[0].section_offset
    type: section_root
    if: feature_table.entry_count > 0
  feature_kind:
    value: "feature_table.entry_count > 0 ? feature_table.entries[0].name : ''"
  locale_spatial:
    pos: primary_section.feature_vectors.descriptors.entries[1].primary_offset
    type: locale_spatial_payload
    if: feature_kind == "PI" and primary_section.feature_vectors.attribute_count >= 2
    doc: GridIndexEx primary payload for PI files (8-byte header + 33-byte spatial records).
  grid_index_ex_sidecar:
    pos: primary_section.feature_vectors.descriptors.entries[1].secondary_offset
    type: sidecar_payload(primary_section.feature_vectors.descriptors.entries[1].secondary_offset)
    if: feature_kind == "PI" and primary_section.feature_vectors.attribute_count >= 2 and primary_section.feature_vectors.descriptors.entries[1].secondary_offset != 0
    doc: GridIndexEx secondary sidecar for PI files (band directory + packed-slot bounds).
  footer_md5:
    pos: footer_offset
    size: 16
    doc: Raw MD5 digest over [0, footer_offset).
types:
  outer_feature_table:
    seq:
      - id: entry_count
        type: u2
      - id: entries
        type: outer_feature_entry
        repeat: expr
        repeat-expr: entry_count
  outer_feature_entry:
    seq:
      - id: name
        type: strz
        size: 16
        encoding: ASCII
        doc: Stock names are "PI" (locale POI index), "PF" (POI master), or "SC" (traffic shortcuts).
      - id: section_offset
        type: u4
        doc: Absolute offset of the section root (stock 52).
  section_root:
    seq:
      - id: min_lon_micro
        type: s4
        doc: Bounding box west longitude in microdegrees (1e-6 deg).
      - id: min_lat_micro
        type: s4
        doc: Bounding box south latitude in microdegrees (1e-6 deg).
      - id: max_lon_micro
        type: s4
        doc: Bounding box east longitude in microdegrees (1e-6 deg).
      - id: max_lat_micro
        type: s4
        doc: Bounding box north latitude in microdegrees (1e-6 deg).
      - id: feature_vectors_offset
        type: u4
        doc: Absolute offset of the feature vectors header (stock 76).
      - id: trailing_index_offset
        type: u4
        doc: Absolute offset of the SpatialIndexTwoLevel trailing directory header.
    instances:
      feature_vectors:
        pos: feature_vectors_offset
        io: _root._io
        type: feature_vector_header
      trailing_index:
        pos: trailing_index_offset
        io: _root._io
        type: spatial_index_two_level(trailing_index_offset)
  feature_vector_header:
    seq:
      - id: attribute_count
        type: u1
        doc: Declared attribute count (2 for PI/SC; 14 for A4/A12 PF; 11 for K8 PF).
      - id: bitmap_book_offset
        type: u4
        doc: Absolute offset of the presence-bitmap book (stock 89).
      - id: descriptors_prefix_offset
        type: u4
        doc: Offset of 1-byte descriptor count prefix; 44-byte descriptors start at +1.
      - id: names_prefix_offset
        type: u4
        doc: Offset of 1-byte name count prefix; 32-byte names start at +1.
    instances:
      descriptor_count_computed:
        value: ((names_prefix_offset.as<s8> - descriptors_prefix_offset.as<s8> - 1) / 44).as<s4>
      bitmap_book:
        pos: bitmap_book_offset
        io: _root._io
        type: attribute_bitmap_book
      descriptors:
        pos: descriptors_prefix_offset
        io: _root._io
        type: descriptor_table(descriptor_count_computed)
      names:
        pos: names_prefix_offset
        io: _root._io
        type: name_table(attribute_count.as<s4>)
  attribute_bitmap_book:
    seq:
      - id: row_count
        type: u4
      - id: row_width_bytes
        type: u1
        doc: Packed bytes per bitmap row; equals ceil(attribute_count / 8).
      - id: rows
        size: row_width_bytes
        repeat: expr
        repeat-expr: row_count
  descriptor_table:
    params:
      - id: derived_count
        type: s4
    seq:
      - id: prefix_count
        type: u1
        doc: Producer prefix byte matching attribute_count (ignored by 0x10539b54).
      - id: entries
        type: section_descriptor
        repeat: expr
        repeat-expr: derived_count
  section_descriptor:
    seq:
      - id: name
        type: strz
        size: 32
        encoding: ASCII
        doc: C++ attribute/section class name (e.g. "Point", "GridIndexEx", "Multi New Name").
      - id: version
        type: u4
        doc: Packed little-endian version enforced by 0x10541db4 (e.g. 0x01000000, 0x02000000, 0x03000000).
      - id: primary_offset
        type: u4
        doc: Primary data offset (0 if unused; 249 for GridIndexEx in PI).
      - id: secondary_offset
        type: u4
        doc: Secondary data offset (0 if unused; sidecar pointer for GridIndexEx in PI; secondary attribute data in PF).
  name_table:
    params:
      - id: entry_count
        type: s4
    seq:
      - id: prefix_count
        type: u1
        doc: Producer prefix byte matching attribute_count.
      - id: entries
        type: strz
        size: 32
        encoding: ASCII
        repeat: expr
        repeat-expr: entry_count
  locale_spatial_payload:
    doc: |
      Confirmed PI GridIndexEx primary payload starting at primary_offset (249).
      Header parsed by GridIndexEx v0x02000000 header reader (0x10626504 at vtable
      0x107c5c50+0x24): u2 language_count followed by language_count x 6-byte
      (4B language_tag, u2 language_slot_id) entries inserted into the GridIndexEx
      language map via 0x1045c04c (packed as (slot_id << 16) | (part & 0xff) at
      0x10626354). Each following 33-byte record comprises 1B bitmap_row_selector,
      8B Point v0x01000000, and 24B (0xc0 bits) GridIndexEx v0x02000000
      (0x10625dc4 / 0x10625e08).
      Note on earlier ShapePoint byte-270 observation: byte 257 (249 + 8) is the
      actual start of record 0; byte 270 lands 13 bytes inside record 0 on its
      GridIndexEx.language_tag field (after 1B selector + 8B Point + 4B category_id).
      All 724 .tmdb files on A4/A12/F11/K8 have feature_kind "PI", "PF", or "SC"
      (no "RouteGuide" or other TMDB feature kinds exist on stock cards).
    seq:
      - id: unknown_u16_a
        type: u2
        doc: Language entry count (0x10626528; always 1 across all 716 stock PI files).
      - id: language_entries
        type: locale_language_entry
        repeat: expr
        repeat-expr: unknown_u16_a
      - id: records
        type: locale_spatial_record
        repeat: expr
        repeat-expr: (_root.primary_section.trailing_index_offset.as<s8> - _root.primary_section.feature_vectors.descriptors.entries[1].primary_offset.as<s8> - (2.as<s8> + unknown_u16_a.as<s8> * 6.as<s8>)) / 33
    instances:
      language_tag:
        value: "unknown_u16_a > 0 ? language_entries[0].language_tag : ''"
        doc: Backwards-compatible alias for language_entries[0].language_tag.
      unknown_u16_b:
        value: "unknown_u16_a > 0 ? language_entries[0].language_slot_id : 0.as<u2>"
        doc: Backwards-compatible alias for language_entries[0].language_slot_id (always 1 in stock PI files).
  locale_language_entry:
    seq:
      - id: language_tag
        type: strz
        size: 4
        encoding: ASCII
        doc: Three-letter locale folder tag (e.g. "ENG", "FRE", "LLT", "SPA").
      - id: language_slot_id
        type: u2
        doc: Language slot/index paired with language_tag in 0x10626504 (always 1 in stock PI files).
  locale_spatial_record:
    seq:
      - id: bitmap_row_selector
        type: u1
        doc: Indexes attribute_bitmap_book.rows; always 0 in stock PI files.
      - id: point_lon_micro
        type: s4
        doc: PointStd longitude in microdegrees (1e-6 deg).
      - id: point_lat_micro
        type: s4
        doc: PointStd latitude in microdegrees (1e-6 deg).
      - id: category_id
        type: u4
        doc: GridIndexEx category ID (matches numeric filename stem).
      - id: language_tag
        type: strz
        size: 4
        encoding: ASCII
        doc: GridIndexEx language tag (matches containing directory).
      - id: grid_lat_micro
        type: s4
        doc: GridIndexEx latitude in microdegrees (note lat precedes lon here).
      - id: grid_lon_micro
        type: s4
        doc: GridIndexEx longitude in microdegrees.
      - id: nearby_root_offset
        type: u4
        doc: Logical byte offset of the trie root in poi_near_by_speller_*.index.
      - id: nearby_root_length
        type: u4
        doc: Resident byte length of the nearby speller trie root.
  spatial_index_two_level:
    params:
      - id: base_off
        type: u4
    doc: |
      Two-level Hilbert spatial index at trailing_index_offset (0x1055025c).
      Present in PI, PF, and SC files.
    seq:
      - id: variant
        type: u1
        doc: Stock value 2.
      - id: grid_south_micro
        type: s4
        doc: Hilbert projection grid south latitude in microdegrees.
      - id: grid_west_micro
        type: s4
        doc: Hilbert projection grid west longitude in microdegrees.
      - id: grid_north_micro
        type: s4
        doc: Hilbert projection grid north latitude in microdegrees.
      - id: grid_east_micro
        type: s4
        doc: Hilbert projection grid east longitude in microdegrees.
      - id: first_option
        type: u4
        doc: Minimum query weight depth (0x105503b8 -> 0x1053aad0); 15 on PI/PF (all cards) and F11/K8 SC, 0 on A4/A12 SC.
      - id: depth
        type: u4
        doc: Hilbert final subdivision depth (stock 15 across all 724 .tmdb files).
      - id: third_option
        type: u4
        doc: IEEE binary32 cell_margin_fraction bits (0x1053a4c8 -> 0x10551270); stock 0 (0.0f) across all 724 files.
      - id: directory_header_offset
        type: u4
        doc: Absolute offset of the 17-byte directory header (equals base_off + 33).
      - id: upper_key_width
        type: u1
        doc: Upper bit-width selecting directory row (stock 20; low 12 bits select slot).
      - id: buffer_size
        type: u4
        doc: Stock value 8192.
      - id: terminal_slot_key
        type: u4
        doc: Exclusive terminal slot key ((row_count - 1) << (32 - upper_key_width)) | last_cell_slots.
      - id: row_count
        type: u4
        doc: Number of directory rows.
      - id: directory_offset
        type: u4
        doc: Absolute offset of directory_rows (equals base_off + 50).
      - id: directory_rows
        type: spatial_directory_row
        repeat: expr
        repeat-expr: row_count
  spatial_directory_row:
    seq:
      - id: cell_key
        type: u4
      - id: cell_offset
        type: u4
    instances:
      cell:
        pos: cell_offset
        io: _root._io
        type: spatial_cell
  spatial_cell:
    seq:
      - id: first_key
        type: u4
      - id: body_start
        type: u4
      - id: next_key
        type: u4
      - id: body_end
        type: u4
      - id: record_count
        type: u4
      - id: key_residual_width
        type: u4
      - id: offset_residual_width
        type: u4
      - id: key_bias
        type: s4
      - id: offset_bias
        type: s4
      - id: packed_residuals
        size: (record_count.as<u8> * (key_residual_width.as<u8> + offset_residual_width.as<u8>) + 7.as<u8>) / 8.as<u8>
        doc: MSB-first bit-packed (key_residual, offset_residual) pairs, zero-padded to byte boundary.
  sidecar_payload:
    params:
      - id: base_off
        type: u4
    doc: |
      GridIndexEx secondary sidecar payload for PI files (0x10540c78, 0x10541454).
      Span is [secondary_offset, footer_offset).
    seq:
      - id: outer_count
        type: u4
        doc: Stock value 1.
      - id: primary_size
        type: u4
        doc: Equals 4 + 12 * band_count.
      - id: row_width
        type: u4
        doc: Stock value 16.
      - id: category_byte_a
        type: u2
        doc: Low byte of decimal category ID (category & 0xff).
      - id: const_1a
        type: u2
      - id: category_byte_b
        type: u2
      - id: const_1b
        type: u2
      - id: sub_header_ptr
        type: u4
        doc: Equals base_off + 24.
      - id: const_1c
        type: u4
      - id: category_byte_c
        type: u2
      - id: const_1d
        type: u2
      - id: band_table_ptr
        type: u4
        doc: Equals base_off + 36.
      - id: band_count
        type: u4
      - id: band_entries
        type: sidecar_band_entry
        repeat: expr
        repeat-expr: band_count
      - id: band_rows
        type: sidecar_band_row
        repeat: expr
        repeat-expr: band_count
  sidecar_band_entry:
    seq:
      - id: min_key
        type: u4
      - id: max_key
        type: u4
      - id: row_ptr
        type: u4
  sidecar_band_row:
    seq:
      - id: first_packed_slot
        type: u4
      - id: last_packed_slot
        type: u4
      - id: reserved_zero
        type: u4
      - id: slot_count_shifted
        type: u4
        doc: Equals slot_count << 8.
