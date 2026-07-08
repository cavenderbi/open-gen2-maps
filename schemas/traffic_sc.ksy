meta:
  id: traffic_sc
  title: Wolverine Data/traffic_data/compiler-*.tmdb (Dynamic Speed SC Spatial TMDB)
  file-extension: tmdb
  endian: le
doc: |
  Dynamic-speed SC spatial database in Data/traffic_data/ (compiler-na.tmdb,
  compiler-na1.tmdb, compiler-eu.tmdb, compiler-eu1.tmdb, compiler-anz.tmdb,
  compiler-anz1.tmdb).
  Covers the 52-byte TMDB envelope, feature prologue (Record A, Record B,
  attribute bitmap, 44-byte section table, 32-byte name table), lazy bulk SC
  records (points, mappings, leading & compact edge references), two-level
  trailing spatial directory, bit-packed secondary index rows, and 16-byte
  MD5 footer.
  Verified against NavMapPluginMyGlobal.dll (0x1052b470, 0x10539b54,
  0x1055025c, 0x105fef20) and A4, A12, F11, K8 donor cards.
seq:
  - id: magic
    contents: [0xfe, 0x44, 0x4d, 0x54]
    doc: "0xFE + ASCII 'DMT'."
  - id: format_version
    type: u4
    doc: Packed version (stock 0x01000000).
  - id: secondary_version
    type: u4
    doc: Packed secondary version (stock 0x01000000).
  - id: reserved_12
    type: u4
    doc: FixedFields[2] copied into DATABASE+0x20 by 0x1052b470; always 0 across all 8 stock compiler-*.tmdb files (A4/A12/F11/K8) and unread on all traced paths.
  - id: fixed_const_1c
    type: u4
    doc: FixedConstants[0]; stock value 28 (0x1c), matching the 28-byte initial header read at 0x1052b4e0.
  - id: feature_table_offset
    type: u4
    doc: Absolute offset of feature table (stock 30).
  - id: footer_offset
    type: u4
    doc: Absolute offset of 16-byte MD5 footer (file_size - 16).
  - id: reserved_28
    type: u2
    doc: Always 0 across all 8 stock compiler-*.tmdb files; skipped between [0, 28) header read and feature_table.count at offset 30 (0x1052b268).
instances:
  feature_table:
    pos: feature_table_offset
    type: feature_directory
  section_a:
    pos: feature_table.entries[0].section_ptr
    type: record_a
    doc: Section A header for the primary feature (stock offset 52).
  trailing:
    pos: section_a.trailing_offset
    type: trailing_region
  footer:
    pos: footer_offset
    size: 16
    type: md5_footer
types:
  feature_directory:
    seq:
      - id: count
        type: u2
      - id: entries
        type: feature_entry
        repeat: expr
        repeat-expr: count
  feature_entry:
    seq:
      - id: name
        type: strz
        size: 16
        encoding: ASCII
        doc: Feature name (stock 'SC').
      - id: section_ptr
        type: u4
        doc: Absolute offset to section record A (stock 52).
  record_a:
    seq:
      - id: bounds_west
        type: s4
        doc: Minimum longitude of all bulk SC points in microdegrees.
      - id: bounds_south
        type: s4
        doc: Minimum latitude of all bulk SC points in microdegrees.
      - id: bounds_east
        type: s4
        doc: Maximum longitude of all bulk SC points in microdegrees.
      - id: bounds_north
        type: s4
        doc: Maximum latitude of all bulk SC points in microdegrees.
      - id: record_b_offset
        type: u4
        doc: Absolute offset to feature prologue record B (stock 76).
      - id: trailing_offset
        type: u4
        doc: Absolute offset T of trailing spatial index and exclusive end of bulk SC stream.
    instances:
      prologue:
        pos: record_b_offset
        type: feature_prologue
        io: _root._io
  feature_prologue:
    seq:
      - id: attr_count
        type: u1
        doc: Attribute descriptor count (stock 2).
      - id: bitmap_dict_offset
        type: u4
        doc: Absolute offset of attribute presence bitmap dictionary (stock 89).
      - id: section_table_offset_m1
        type: u4
        doc: Offset one byte before the 44-byte section table (stock 95).
      - id: name_table_offset_m1
        type: u4
        doc: Offset one byte before the 32-byte name table (stock 184).
    instances:
      bitmap_dict:
        pos: bitmap_dict_offset
        type: bitmap_dictionary(attr_count)
        io: _root._io
      section_count_prefix:
        pos: section_table_offset_m1
        type: u1
        io: _root._io
      sections:
        pos: section_table_offset_m1 + 1
        type: section_entry
        repeat: expr
        repeat-expr: attr_count
        io: _root._io
      name_count_prefix:
        pos: name_table_offset_m1
        type: u1
        io: _root._io
      names:
        pos: name_table_offset_m1 + 1
        type: strz
        size: 32
        encoding: ASCII
        repeat: expr
        repeat-expr: attr_count
        io: _root._io
      bulk_start:
        value: name_table_offset_m1.as<u4> + 1.as<u4> + attr_count.as<u4> * 32.as<u4>
        doc: File offset where bulk SC records begin (stock 249).
  bitmap_dictionary:
    params:
      - id: attr_count
        type: u1
    seq:
      - id: row_count
        type: u4
        doc: Number of presence bitmap rows (stock 1).
      - id: row_width_byte
        type: u1
        doc: Stored row width byte (stock 1; engine computes ceil(attr_count / 8)).
      - id: rows
        size: row_byte_width
        repeat: expr
        repeat-expr: row_count
    instances:
      row_byte_width:
        value: (attr_count.as<s4> + 7) / 8
      selector_byte_width:
        value: "row_count <= 255 ? 1 : (row_count <= 65535 ? 2 : 4)"
  section_entry:
    seq:
      - id: name
        type: strz
        size: 32
        encoding: ASCII
        doc: C++ RTTI section class name ('Point', 'HsScAttrValue2').
      - id: version
        type: u4
        doc: Per-section version (stock 0x01000000).
      - id: data_offset
        type: u4
        doc: Section data offset (0 in traffic SC TMDBs).
      - id: secondary_offset
        type: u4
        doc: Optional secondary offset (0 in traffic SC TMDBs).
  trailing_region:
    seq:
      - id: header1
        type: trailing_header1
    instances:
      header2:
        pos: header1.header2_offset
        type: trailing_header2
        io: _root._io
      primary_dir:
        pos: header2.primary_dir_offset
        type: primary_dir_entry(_index.as<s4>)
        repeat: expr
        repeat-expr: header2.primary_dir_count
        io: _root._io
  trailing_header1:
    seq:
      - id: index_type
        type: u1
        doc: Dispatcher tag (2 selects two-level spatial index).
      - id: corner1_lat
        type: s4
        doc: First projection corner latitude in microdegrees.
      - id: corner1_lon
        type: s4
        doc: First projection corner longitude in microdegrees.
      - id: corner2_lat
        type: s4
        doc: Second projection corner latitude in microdegrees.
      - id: corner2_lon
        type: s4
        doc: Second projection corner longitude in microdegrees.
      - id: min_query_depth
        type: u4
        doc: Minimum query weight depth (0 on A4/A12, 15 on F11/K8).
      - id: final_depth
        type: u4
        doc: Subdivision depth (stock 15).
      - id: cell_margin_fraction
        type: f4
        doc: Projected cell margin fraction (stock 0.0).
      - id: header2_offset
        type: u4
        doc: Absolute offset of second trailing header (T + 33).
  trailing_header2:
    seq:
      - id: band_bits
        type: u1
        doc: High-bit width of band ordinal in slot lookup key (stock 20).
      - id: secondary_alloc_size
        type: u4
        doc: Secondary row read buffer size (stock 8192).
      - id: terminal_slot
        type: u4
        doc: Packed ((band_count - 1) << (32 - band_bits)) | last_band_slot_count.
      - id: primary_dir_count
        type: u4
        doc: Number of primary directory entries / secondary bands.
      - id: primary_dir_offset
        type: u4
        doc: Absolute offset of primary directory (T + 50).
    instances:
      slot_bits:
        value: 32 - band_bits.as<s4>
      terminal_band_ordinal:
        value: terminal_slot >> slot_bits
      terminal_band_slot_count:
        value: terminal_slot & ((1.as<u4> << slot_bits) - 1.as<u4>)
  primary_dir_entry:
    params:
      - id: idx
        type: s4
    seq:
      - id: spatial_key
        type: u4
        doc: First Hilbert spatial key in this band.
      - id: secondary_row_offset
        type: u4
        doc: Absolute offset of this band's secondary index row.
    instances:
      next_row_offset:
        value: "idx + 1 < _parent.header2.primary_dir_count.as<s4> ? _parent.primary_dir[idx + 1].secondary_row_offset : _root.footer_offset"
      secondary_row:
        pos: secondary_row_offset
        size: next_row_offset - secondary_row_offset
        type: secondary_index_row
        io: _root._io
  secondary_index_row:
    seq:
      - id: first_spatial_key
        type: u4
      - id: first_record_offset
        type: u4
        doc: Absolute file offset of the first SC record in this band.
      - id: next_spatial_key
        type: u4
        doc: Successor band's first spatial key (0xfffffffe on final band).
      - id: end_record_offset
        type: u4
        doc: Exclusive absolute file offset ending this band's SC records.
      - id: record_count
        type: u4
      - id: key_residual_bits
        type: u4
      - id: offset_residual_bits
        type: u4
      - id: key_residual_bias
        type: s4
      - id: offset_residual_bias
        type: s4
      - id: residuals_raw
        size: (record_count.as<u8> * (key_residual_bits.as<u8> + offset_residual_bits.as<u8>) + 7.as<u8>) / 8.as<u8>
        doc: MSB-first bit-packed (key_residual_bits, offset_residual_bits) pairs, zero-padded to byte boundary (verified exact across all 91,113 rows on A4/A12/F11/K8).
    instances:
      sc_span:
        pos: first_record_offset
        size: end_record_offset - first_record_offset
        type: sc_record_span
        io: _root._io
  sc_record_span:
    seq:
      - id: records
        type: sc_record
        repeat: eos
  sc_record:
    seq:
      - id: marker
        type: u1
        doc: Attribute dictionary selector ordinal (stock 0 = Point + HsScAttrValue2).
      - id: longitude
        type: s4
        doc: Signed longitude in microdegrees.
      - id: latitude
        type: s4
        doc: Signed latitude in microdegrees.
      - id: mapping_count
        type: u4
      - id: mappings
        type: sc_mapping
        repeat: expr
        repeat-expr: mapping_count
  sc_mapping:
    seq:
      - id: word0
        type: u4
      - id: word1
        type: u4
      - id: groups
        type: sc_group
        repeat: expr
        repeat-expr: group_count
    instances:
      base_id:
        value: word0 & 0xfffff
      group_count:
        value: (word0 >> 20) & 0xfff
      code:
        value: word1 & 0xffff
      total_compact_count:
        value: (word1 >> 16) & 0xffff
  sc_group:
    seq:
      - id: key_word
        type: u4
      - id: flags_word
        type: u4
      - id: compact_edges
        type: sc_compact_edge
        repeat: expr
        repeat-expr: compact_count
    instances:
      tile_id:
        value: key_word & 0xfffff
      edge_slot:
        value: (key_word >> 20) & 0x7ff
      direction:
        value: (key_word >> 31) != 0
      duration:
        value: flags_word & 0x7fff
      include_scalar:
        value: (flags_word & 0x8000) != 0
      include_buckets:
        value: (flags_word & 0x10000) != 0
      compact_count:
        value: (flags_word >> 17) & 0x7fff
  sc_compact_edge:
    seq:
      - id: raw
        type: u4
    instances:
      edge_slot:
        value: raw & 0x7ff
      extra_bits:
        value: (raw >> 11) & 0x7
        doc: Ignored by native compact-edge expander 0x105fbac0 inside 0x105fef20; always 0 across sampled stock corpora on A4/A12/F11/K8.
      direction:
        value: (raw & 0x4000) != 0
      include_scalar:
        value: (raw & 0x8000) != 0
      include_buckets:
        value: (raw & 0x10000) != 0
      duration:
        value: (raw >> 17) & 0x7fff
  md5_footer:
    seq:
      - id: digest
        size: 16
        doc: Raw MD5 digest over file bytes [0, footer_offset).
