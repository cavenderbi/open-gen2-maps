meta:
  id: poi_speller_index
  title: Wolverine Data/tmdb Paged Zlib POI Speller Archive (poi_*_speller_*.index)
  file-extension: index
  endian: le
doc: |
  Paged zlib-compressed archive container for POI voice-search speller indexes:
  - poi_in_state_speller_{nauc,anz}.index
  - poi_near_by_speller_{nauc,anz}.index
  - poi_phone_name_speller_nauc.index

  Verified against all 8 speller index files across A4, A12, and K8 (401,131 total
  8192-byte pages) and NavMapPluginMyGlobal.dll:
  - FilePackReader open/magic table & directory reader: 0x105ef5c0 (table 0x107c3b10: 0xff46b546/0xfe46b546/0xfd46b546/0xfc46b546), 0x105efb04, 0x105efdbc, 0x105efb58
  - In-state logical country/language/state directory: 0x104579d0, 0x1046283c
  - In-state search & branch dispatch: 0x104267a8 -> 0x10456ee0, 0x1041b048 (walker 0x10419d6c, node parser 0x10417a60, sizer 0x10414480)
  - Phone logical header, search & branch dispatch: 0x1041d06c, 0x10426ce8 -> 0x1041dfc4 (shares 0x10417a60 / 0x1041b048 trie grammar)
  - Nearby search & branch dispatch: 0x10426148 -> 0x104613d8, 0x1045e284 (walker 0x1045d12c, node parser 0x1045cee4, sizer 0x10459f94, 16B result ctor 0x10452a50)
  - Shared MSB-first base-128 varint (0x104529fc -> 0x1051bf64) & label symbol reader (0x1045303c)
  - Trailing 16-byte footer digest: FilePackReader never reads or verifies [EOF - 16, EOF), and the only ARM MD5 caller (0x1053f224 -> 0x1054814c) is for .prg TMDB group files. A4 (2012) populated an inline MD5 of [0, EOF - 16), whereas A12 (2021) and K8 (2022) moved integrity checks to external md5manifest.txt and zero-filled the unused 16-byte slot.
seq:
  - id: magic
    contents: [0x46, 0xb5, 0x46, 0xfe]
    doc: Magic 0xFE46B546 (little-endian).
  - id: directory_offset
    type: u4
    doc: Absolute physical offset of the trailing embedded-file directory (equals raw_page_offsets[page_count] + 8).
  - id: stream_length
    type: u4
    doc: Logical byte length of the decompressed embedded stream (<= page_count * page_size).
  - id: page_size
    type: u4
    doc: Fixed decompressed size of each page (8192 in all observed files).
  - id: page_count
    type: u4
    doc: Number of independently zlib-compressed pages.
  - id: raw_page_offsets
    type: u4
    repeat: expr
    repeat-expr: page_count + 1
    doc: Cumulative page offsets relative to byte 8 (absolute offset = raw + 8).
  - id: pages
    type: page_slice(_index.as<s4>)
    repeat: expr
    repeat-expr: page_count
    doc: Lazy per-page accessors (call compressed_bytes or decompressed_bytes).
instances:
  offset_base:
    value: 8.as<s8>
  embedded_directory:
    pos: directory_offset
    type: file_directory
    doc: Trailing 1-entry embedded-file directory at directory_offset.
  footer_digest:
    pos: _io.size - 16
    size: 16
    doc: Raw MD5 of [0, EOF - 16) on A4; 16 zero bytes on A12 and K8.
types:
  page_slice:
    params:
      - id: idx
        type: s4
    instances:
      start_off:
        value: _parent.raw_page_offsets[idx].as<s8> + _parent.offset_base
      end_off:
        value: _parent.raw_page_offsets[idx + 1].as<s8> + _parent.offset_base
      compressed_size:
        value: end_off - start_off
      compressed_bytes:
        pos: start_off
        size: compressed_size
        io: _root._io
      decompressed_bytes:
        pos: start_off
        size: compressed_size
        process: zlib
        io: _root._io
  file_directory:
    seq:
      - id: entry_count
        type: u4
        doc: Number of embedded-file entries (1 in all 8 stock files; 0x105ef868 rejects 0 or > 0x100000).
      - id: entries
        type: file_entry
        repeat: expr
        repeat-expr: entry_count
      - id: filenames
        type: strz
        encoding: ASCII
        repeat: expr
        repeat-expr: entry_count
        doc: Inline NUL-terminated ASCII filenames immediately following entries (at directory_offset + 16 when entry_count == 1).
      - id: footer_digest
        size: 16
        doc: Raw MD5 of [0, EOF - 16) on A4; 16 zero bytes on A12 and K8 (unread by FilePackReader).
  file_entry:
    seq:
      - id: stream_length
        type: u4
      - id: stream_start
        type: u4
        doc: Logical byte offset of stream start (0 in all observed files).
      - id: name_offset
        type: u4
        doc: Absolute physical offset of the NUL-terminated ASCII filename.
    instances:
      filename:
        pos: name_offset
        io: _root._io
        type: strz
        encoding: ASCII
  instate_directory_header:
    doc: |
      Logical stream prefix of poi_in_state_speller_*.index (0x104579d0), parsed from
      the reassembled decompressed stream starting at logical offset 0.
      Formally structures the entire remaining_dir_bytes block (countries, grouped
      languages, and state rows) and links each state row to its category table.
    seq:
      - id: remaining_dir_bytes
        type: u4
        doc: Byte size of the country + language + state directory excluding this 4-byte length word (A4 14340, A12 14412, K8 684).
      - id: body
        size: remaining_dir_bytes
        type: instate_directory_body
    instances:
      country_count:
        value: body.country_count
      countries:
        value: body.countries
      languages_by_country:
        value: body.languages_by_country
      states:
        value: body.states
  instate_directory_body:
    seq:
      - id: country_count
        type: u4
      - id: countries
        type: instate_tag_count
        repeat: expr
        repeat-expr: country_count
      - id: languages_by_country
        type: instate_language_group(countries[_index].child_count)
        repeat: expr
        repeat-expr: country_count
      - id: states
        type: instate_state_row
        repeat: eos
        doc: Flat sequence of state rows in (country, language) order filling the remainder of remaining_dir_bytes.
  instate_language_group:
    params:
      - id: lang_count
        type: u4
    seq:
      - id: languages
        type: instate_tag_count
        repeat: expr
        repeat-expr: lang_count
  instate_tag_count:
    seq:
      - id: tag
        type: strz
        size: 4
        encoding: ASCII
      - id: child_count
        type: u4
  instate_state_row:
    seq:
      - id: state_code
        type: strz
        size: 64
        encoding: ASCII
      - id: table_offset
        type: u4
        doc: Logical byte offset of this state's category table.
      - id: table_length
        type: u4
        doc: Byte length of this state's category table (multiple of 12).
    instances:
      categories:
        pos: table_offset
        size: table_length
        io: _parent._parent._io
        type: instate_category_table
        if: table_length > 0
  instate_category_table:
    seq:
      - id: entries
        type: instate_category_entry
        repeat: eos
  instate_category_entry:
    seq:
      - id: raw_key
        type: u4
      - id: posting_offset
        type: u4
        doc: Logical byte offset of the category's speller trie/posting block.
      - id: posting_length
        type: u4
        doc: Logical byte length of the category's speller trie/posting block.
    instances:
      category_id:
        value: raw_key & 0xffff
      upper_half:
        value: (raw_key >> 16) & 0xffff
      posting:
        pos: posting_offset
        size: posting_length
        io: _parent._parent._parent._parent._io
        type: speller_trie_block(false)
        if: posting_length > 0
        doc: Resident category speller trie block at [posting_offset, posting_offset + posting_length) in the logical stream.
  nearby_logical_header:
    doc: |
      Logical stream prefix of poi_near_by_speller_*.index [0, 64) preceding the first trie root.
      Spatial root descriptors `(nearby_root_offset, nearby_root_length)` are stored externally in
      `Data/tmdb/{ENG,FRE,LLT,SPA}/*.tmdb` (`tmdb_container.locale_spatial_record`) and address
      `speller_trie_block(true)` blocks (starting at byte 64) inside this logical stream.
    seq:
      - id: version
        type: strz
        size: 64
        encoding: ASCII
        doc: Eleven-digit ASCII release tag NUL-padded to 64 bytes (A4 20120807011, A12 20210311071, K8 20210602001).
  phone_logical_header:
    doc: Logical stream prefix of poi_phone_name_speller_nauc.index [0, 72) read by 0x1041d06c.
    seq:
      - id: release_tag
        type: str
        size: 10
        encoding: ASCII
        doc: Ten-digit ASCII release tag (A4 2012080701, A12 2021031108).
      - id: label
        type: strz
        size: 50
        encoding: ASCII
        doc: ASCII "Phone Number Version" NUL-padded to 50 bytes.
      - id: reserved_one
        type: u4
        doc: Stock value 1 (seeked past by 0x1041d06c).
      - id: root_offset
        type: u4
        doc: Logical byte offset of resident trie root (stock 72).
      - id: root_length
        type: u4
        doc: Logical byte length of resident trie root (A4 7814, A12 8003).
    instances:
      root_trie:
        pos: root_offset
        size: root_length
        io: _io
        type: speller_trie_block(false)
        if: root_length > 0
        doc: Resident root speller trie block at [root_offset, root_offset + root_length) in the logical stream.
  speller_vlq_u4:
    doc: |
      MSB-first unsigned base-128 varint (0x104529fc -> 0x1051bf64):
      bit 7 set (0x80) = more bytes follow, bit 7 clear = final byte.
    seq:
      - id: groups
        type: vlq_group
        repeat: until
        repeat-until: not _.has_next
    types:
      vlq_group:
        seq:
          - id: raw
            type: u1
        instances:
          has_next:
            value: (raw & 0x80) != 0
          val:
            value: raw & 0x7f
    instances:
      len:
        value: groups.size
      value:
        value: >-
          groups[len - 1].val
          + (len >= 2 ? (groups[len - 2].val << 7) : 0)
          + (len >= 3 ? (groups[len - 3].val << 14) : 0)
          + (len >= 4 ? (groups[len - 4].val << 21) : 0)
          + (len >= 5 ? (groups[len - 5].val << 28) : 0)
        doc: Decoded unsigned 32-bit integer value.
  speller_label:
    doc: Contiguous sequence of `speller_vlq_u4` symbol IDs referencing `poi_*.dict` (0x1045303c).
    seq:
      - id: symbols
        type: speller_vlq_u4
        repeat: eos
  nearby_result_record:
    doc: |
      16-byte result payload emitted by nearby speller nodes (0x1045cee4, 0x1045be7c,
      0x1045bf48, 0x1045bd2c, and constructor 0x10452a50).
    seq:
      - id: poi_key
        type: u4
        doc: POI master record key in the same-card `poi_data_*.tmdb` `SpatialIndexTwoLevel` namespace.
      - id: lon_micro
        type: s4
        doc: Longitude in microdegrees (1e-6 deg).
      - id: lat_micro
        type: s4
        doc: Latitude in microdegrees (1e-6 deg).
      - id: reserved_zero
        type: u1
        doc: Constant 0 in stock archives; explicitly cleared by 0x10452a50 (`strb r2, [r0, #0xc]`).
      - id: trailing_padding
        size: 3
        doc: Three uninitialized/unread padding bytes at offsets 13..15 (untouched by 0x10452a50).
  speller_trie_block:
    params:
      - id: is_nearby
        type: bool
    doc: |
      Contiguous trie block (resident root or linked descendant block) in any of the three
      POI speller archives (`is_nearby == false` for 4-byte `poi_key` results in instate and
      phone; `is_nearby == true` for 16-byte `nearby_result_record` results in nearby).
      Linked child blocks reside at `[current_block_end + child_block_rel_offset,
      current_block_end + child_block_rel_offset + child_block_length)`.
    seq:
      - id: nodes
        type: speller_trie_node
        repeat: eos
  speller_trie_node:
    doc: |
      Single trie node parsed by 0x10417a60 / 0x10414480 (instate, phone) and
      0x1045cee4 / 0x10459f94 (nearby), walked by 0x10419d6c / 0x1045d12c.
    seq:
      - id: label_len
        type: u1
        doc: Byte length of the encoded label symbol stream (0 for indexed/resident root nodes).
      - id: label
        size: label_len
        type: speller_label
        doc: Base-128 symbol IDs referencing `poi_*.dict`.
      - id: flags
        type: u1
        doc: |
          Node topology and result-list flags:
          - 0x01: root marker (set only on root `0x61`; ignored by 0x1045296c..0x104529e4)
          - 0x02: linked child block extension present (0x104529e4)
          - 0x08: secondary result list present (0x104529cc)
          - 0x10: primary result list present (0x104529b4)
          - 0x20: last sibling in chain (0x1045299c)
          - 0x40: first child of preceding parent (0x10452984)
          - 0x80: inline leaf with no inline children (0x1045296c)
      - id: child_block_rel_offset
        type: speller_vlq_u4
        if: (flags & 0x02) != 0
        doc: Byte offset of linked child block relative to the end of the containing block.
      - id: child_block_length
        type: speller_vlq_u4
        if: (flags & 0x02) != 0
        doc: "Byte length of linked child block (0 in rare nearby null links: 25 A4, 31 A12, 7 K8)."
      - id: primary_count
        type: speller_vlq_u4
        if: (flags & 0x10) != 0
      - id: primary_keys
        type: u4
        repeat: expr
        repeat-expr: primary_count.value
        if: (flags & 0x10) != 0 and not _parent.is_nearby
        doc: Primary POI master keys (instate / phone).
      - id: primary_nearby
        type: nearby_result_record
        repeat: expr
        repeat-expr: primary_count.value
        if: (flags & 0x10) != 0 and _parent.is_nearby
        doc: Primary 16-byte spatially tagged POI results (nearby).
      - id: secondary_count
        type: speller_vlq_u4
        if: (flags & 0x08) != 0
      - id: secondary_keys
        type: u4
        repeat: expr
        repeat-expr: secondary_count.value
        if: (flags & 0x08) != 0 and not _parent.is_nearby
        doc: Secondary POI master keys (instate; absent in stock phone).
      - id: secondary_nearby
        type: nearby_result_record
        repeat: expr
        repeat-expr: secondary_count.value
        if: (flags & 0x08) != 0 and _parent.is_nearby
        doc: Secondary 16-byte spatially tagged POI results (nearby).
      - id: linked_primary_total
        type: speller_vlq_u4
        if: (flags & 0x02) != 0
        doc: Recursive primary result count across this node and its linked subtree.
      - id: linked_secondary_total
        type: speller_vlq_u4
        if: (flags & 0x02) != 0
        doc: Recursive secondary result count across this node and its linked subtree.
      - id: linked_posting_node_total
        type: speller_vlq_u4
        if: (flags & 0x02) != 0
        doc: Recursive count of posting nodes (nodes with 0x10 or 0x08 set) across this node and its linked subtree.
    instances:
      is_root_marker:
        value: (flags & 0x01) != 0
      has_link:
        value: (flags & 0x02) != 0
      has_secondary:
        value: (flags & 0x08) != 0
      has_primary:
        value: (flags & 0x10) != 0
      is_last_sibling:
        value: (flags & 0x20) != 0
      is_first_child:
        value: (flags & 0x40) != 0
      is_leaf:
        value: (flags & 0x80) != 0
      is_null_link:
        value: child_block_rel_offset.value == 0 and child_block_length.value == 0
        if: has_link
        doc: True for empty `[0, 0]` null-link descriptors observed in nearby archives.
