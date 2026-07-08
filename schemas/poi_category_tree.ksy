meta:
  id: poi_category_tree
  title: Wolverine Data/tmdb POI Category Tree (category_tree_wolverine_*.map)
  file-extension: map
  endian: le
doc: |
  Confirmed binary category tree format for Data/tmdb/category_tree_wolverine_nauc.map (A12)
  and Data/tmdb/category_tree_wolverine_anz.map (K8), read by NavMapPluginMyGlobal.dll:
  - Loader: 0x1041f03c (reads 16B header, then [16, first_language_offset), then rolling language blocks)
  - Radius accessor: 0x1041f488 (returns search_radius_miles; 0 for root category_id 65535)
  - Label lookup: 0x1041f660 (UTF-8 label by category_id + 4-byte language tag)
  - Children vector lookup: 0x1041f71c (u2 zero-based category row indices)

  Layout:
  - 16-byte header: [category_count, language_count, first_language_offset, max_language_len]
  - language_count x 12-byte language descriptors: [4B ASCII tag, byte_length, file_offset]
  - category_count x 12-byte category rows: [category_id, search_radius_miles, child_count, child_offset_rel16]
  - u2 child row-index table + 8-byte alignment zero-padding up to first_language_offset
  - language_count UTF-8 string blocks (category_count u2 relative offsets + NUL-terminated UTF-8 strings)
seq:
  - id: num_categories
    type: u4
    doc: Number of category rows (176 on A12, 171 on K8; final row is root ID 65535).
  - id: num_languages
    type: u4
    doc: Number of language blocks (3 on A12, 2 on K8).
  - id: first_language_offset
    type: u4
    doc: Absolute file offset of the first language block (8-byte aligned).
  - id: max_language_len
    type: u4
    doc: Maximum len_block across all language descriptors.
  - id: languages
    type: language_descriptor
    repeat: expr
    repeat-expr: num_languages
  - id: categories
    type: category_row
    repeat: expr
    repeat-expr: num_categories
  - id: child_pool_raw
    size: first_language_offset.as<s8> - (16 + num_languages.as<s8> * 12 + num_categories.as<s8> * 12)
    doc: Contiguous u2 child row indices referenced by category_row.children plus zero-padding to first_language_offset.
types:
  language_descriptor:
    seq:
      - id: tag_raw
        type: str
        size: 4
        encoding: ASCII
        doc: 4-byte ASCII language tag (NUL-padded on A12 e.g. "ENG\0", 4-char truncated on K8 e.g. "ANZ-", "UK-E").
      - id: len_block
        type: u4
        doc: Byte length of the language string block.
      - id: file_offset
        type: u4
        doc: Absolute file offset of the language string block.
    instances:
      block:
        pos: file_offset
        size: len_block
        type: language_block
        io: _root._io
  category_row:
    seq:
      - id: category_id
        type: u4
        doc: Numeric POI category ID (65535 denotes the root node).
      - id: search_radius_miles
        type: u4
        doc: Nearby search radius in miles (0 for root 65535).
      - id: num_children
        type: u2
        doc: Number of direct child row references.
      - id: child_offset_rel16
        type: u2
        doc: Byte offset of child list relative to file offset 16.
    instances:
      children:
        pos: 16 + child_offset_rel16
        type: u2
        repeat: expr
        repeat-expr: num_children
        if: num_children > 0
        io: _root._io
        doc: Zero-based indices into root.categories.
  language_block:
    seq:
      - id: label_offsets
        type: u2
        repeat: expr
        repeat-expr: _root.num_categories
        doc: Byte offsets within this language block (final entry equals block len_block when unlabelled).
    instances:
      labels:
        type: label_entry(_index.as<s4>)
        repeat: expr
        repeat-expr: _root.num_categories
  label_entry:
    params:
      - id: idx
        type: s4
    instances:
      offset:
        value: _parent.label_offsets[idx]
      has_label:
        value: offset.as<s8> < _parent._io.size
      text:
        pos: offset
        type: strz
        encoding: UTF-8
        if: has_label
        io: _parent._io
