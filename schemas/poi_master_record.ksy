meta:
  id: poi_master_record
  title: Wolverine Master POI Database & Bit-Stream Record Framing (poi_data_*.tmdb)
  file-extension: tmdb
  endian: le
doc: |
  Master POI database (`PF` feature kind) in Ford SYNC 2 (Wolverine):
  - North America (`poi_data_nauc.tmdb`, A4 & A12): 14 attribute descriptors, 94 / 131 bitmap rows.
  - Europe (`poi_data_eu.tmdb`, F11): 12 attribute descriptors, 44 bitmap rows.
  - Australia / New Zealand (`poi_data_anz.tmdb`, K8): 11 attribute descriptors, 40 bitmap rows.

  Clarifies earlier terminology: `docs/wolverine/tmdb.md` referred to a "21-section table",
  which `docs/10-tmdb-format.md` corrected — `feature_vector_header` actually stores two
  parallel tables of equal length (`attribute_count` = 14 on A4/A12, 12 on F11, 11 on K8):
  - 44-byte `section_descriptor` entries (C++ attribute class name, packed version, p1, p2)
  - 32-byte `name_table` entries (short attribute alias names such as `ShapePoint`, `NewName`, ...)

  Envelope & `FixedFields`/`FixedConstants` analysis from `NavMapPluginMyGlobal.dll`
  (`0x1052b470`, `0x1052b21c`, `0x1052ae74`, `0x10611214`):
  - `[0, 4)`: `magic` = `0xFE "DMT"`.
  - `[4, 16)` (`FixedFields[0..2]`): `[0x01000000, 0x01000000, 0]`. The first two words match the
    packed `0x01000000` version format returned by `0x10611214`; `0x1052b470` reads bytes `[0, 28)`
    into `DATABASE+0x14..0x30` (`mov r2, #0x1c` at `0x1052b4e0`), and across all 7 callers of
    `0x105155a0` (`0x103ead40`, `0x1041fbf4`, `0x1045b40c`, `0x1046799c`, `0x104ecee4`, `0x104ed118`,
    `0x1050a7c0`) plus `0x103ead14` (caller of `0x105155a8`), `[4, 20)` is never read on any traced
    `PF`/`PI`/`SC` database load path.
  - `[16, 20)` (`FixedConstants[0]`): `28` (`0x1c`), equal to the initial 28-byte header read size.
  - `[20, 24)` (`FixedConstants[1]`): `feature_table_offset` (stock `30`), read by `0x1052b21c`.
  - `[24, 28)` (`SizeOrCount`): `footer_offset` (`EOF - 16`), read by `0x1052ae74`.
  - `[28, 32)` (`TrailingField`): `[28, 30)` is `reserved_zero` (`u2(0)`, skipped by physical reads),
    and `[30, 32)` is `outer_feature_table.entry_count` (`u2(1)`).

  Verified across 100% of all cells and records in A4 (`4,556,713` records / `36,769` cells),
  A12 (`6,542,764` records / `54,751` cells), and K8 (`738,322` records / `6,049` cells),
  and against `NavMapPluginMyGlobal.dll` (`0x1040faf0`, `0x104200a8`, `0x10429310`, `0x1042b194`,
  `0x1042cf1c`, `0x1042ee00`, `0x10434280`, `0x1044f6a8`, `0x10526f7c`, `0x10539b54`,
  `0x10540c78`, `0x10541db4`, `0x105fb494`, `0x10603958`, `0x10603a28`, `0x10603f78`,
  `0x10610398`, `0x10612780`, `0x10613e10`, `0x106140d4`, `0x1061f130`, `0x1061fc00`,
  `0x10620b64`, `0x106271b0`, `0x10627270`, `0x10627750`, `0x106279dc`, `0x10627c58`,
  `0x10628a6c`, `0x1063b994`, `0x10662178..0x10662754`).

  Whole-system WinCE / TravelLink / CERF cross-check (`NavPlugin.dll`, `SiriusDsr.dll`,
  `DataManager.dll`, `MovieListings.dll`, `EVChargeStation.dll`, `FuelPrices.dll`, `LandWx.dll`,
  `Desktop.exe`, `NavMapPluginMyEarly.dll`, `POIDetails*.swf`, and `sync2/flash.bin`):
  - `NavMapPluginMyEarly.dll` (`0x100edf3c`, `0x100f9ecc`, `0x1013a850`, `0x1013768c`): shares the
    identical `DynamicDataStd` (flags `0x80..0x02`, bit 0 unread), `WideCityDataStd`, and
    `DataVendorStd` (bits `0..9`: `TELEATLAS..WBC`) schemas and `[4, 20)` header behavior, but uses
    8-byte (`count << 3`) `inverted_index` / spatial entries (vs 12-byte `* 0xc` in `MyGlobal`),
    bit-packed `EntryRoadNameStd` (`0x101249a4`, vs NUL-terminated C-strings at `0x1061f130` in
    `MyGlobal`), a `'2011-06-30'` SQLite cutoff, and lacks `FilePackReader` `.index` speller packs
    and EV `charge_station`.
  - Host SQLite fusion & UI/consumer verification (static + live CERF `NavMapPluginMyGlobal.dll`):
    - SiriusXM TravelLink plugins maintain `/UserData/BaseLib.db` (15 tables), `p_MovieListings.db`
      (`movie_theater`, 7,529 rows), `p_EVChargeStation.db` (`charge_station`, 7,077 rows),
      `p_FuelPrices.db` (`fuel_station`, 127,661 rows recovered in `sync2/flash.bin`), and `p_LandWx.db`
      (`wx_area WHERE is_ski_area = 1`). `NavPlugin.dll` bridges Flash AS2 (`POIDetails*.swf` via
      `Plugins.NavPlugin` / `Desktop.exe` `0x00054330`/`0x00054b10`) using `EVM.dll` `0xd1xx` messages.
    - Exhaustive `.text` scan of `DynamicData` (`0x10613e10`, vtable `0x107ce89c`) shows getters
      `+0x34..+0x4c` (`CE`/`CI`/`CD`/`CF`/`CG`/`CH`/`CC`) are called ONLY by `0x10429310`
      (`DynPackAllGetters` -> `0x90`-byte struct) and `0x10613cc4` (copy). Its two callers are:
      (1) `0x10432328` -> `0x1014c1d0` -> `0x1014b710`, which reads only status (`1/2/3/4/5` -> UI
      flags `2/4/8/1/0x10`) and `obj+0xc` (ID for status `1`/`2`), leaving `CE`/`CI`/`CD`/`CF`/
      `CG`/`CH`/`CC` with no downstream Flash/SQLite/IPC reader in `NavMapPluginMyGlobal.dll`;
      (2) `0x1044c2e0` -> RB-tree `0x1044add8`, consumed by `0x1044c6b8` (`charge_station`:
      `obj+0xa` `region_id`, `obj+0xc` `station_id`), `0x1044d04c` (`fuel_station`: `obj+0xa`,
      `obj+0xc`), and `0x1044d9d8` (`movie_theater`: `obj+0x8` `state_id`, `obj+0xc` `theater_id`)
      — observed live in CERF (`0x444C3E10`, `0x442FD04C`, `0x442FC6B8`). Ski SQLite (`0x10018e74`
      -> `0x10018aa8` -> `0x1001acc0`/`0x1001ae7c`) queries `wx_area WHERE is_ski_area = 1`
      independently of `DynamicData`. (`0x10624a50` `"Dynamic Index Information"` is unrelated.)
    - `WideCityData` (`0x10627c58`) verified live in CERF on `"The Umstead Hotel and Spa"`:
      `0x10146924` -> `0x1042eccc` -> `0x1042ee00` -> `0x1042d094` -> `0x10627c58` -> `0x1042b194`
      seeking/reading `external.txt` (`34776` len `16` `"Utmost in Luxury"`, `33977` len `799`) and
      rendering `cityseekr` badge, rating stars, tagline, and check-in/out times (`0x10146d1c`
      `PremPOIDetDescInfo` has single BL caller `0x1007d434`).
    - Speller dispatch `0x10426f68` (called from `0x1040dd30` <- `0x1014e0a0`) selects `0`=nearby
      (`0x10426148`), `1`=instate (`0x104267a8` -> `0x1041b048`, verified live on NC state-level
      search reading `poi_in_state_speller_nauc.index`), `2`=phone (`0x10426ce8` -> `0x1041dfc4`,
      `NavHandler::GetPOIsByPhone`). `Adas_load` (`0x103c0418` -> `0x103c0214`) exits on 4-byte
      `0`-count stubs (`NA`/`K8`) and reads `record_count` + `record_count*4` offsets on F11 (`422,180`
      records live in CERF). `DSLoader.dll` gates `TMCClient.dll`/`DecryptFile.dll`/`TMCProvider.bin`
      on `NAV.Region` (`"EU"`/`"ANZ"` vs `"NA"` -> `SiriusDsr.dll`).
seq:
  - id: magic
    contents: [0xfe, 0x44, 0x4d, 0x54]
    doc: "Signature 0xFE followed by ASCII \"DMT\"."
  - id: header_version_words
    type: u4
    repeat: expr
    repeat-expr: 2
    doc: "FixedFields[0..1]; stock [0x01000000, 0x01000000], unread on traced load paths."
  - id: header_reserved_word
    type: u4
    doc: "FixedFields[2]; stock 0, unread on traced load paths."
  - id: header_prefix_bytes
    type: u4
    doc: "FixedConstants[0]; stock 28 (0x1c), equals initial header read length in 0x1052b470."
  - id: feature_table_offset
    type: u4
    doc: "FixedConstants[1]; absolute offset of outer_feature_table (stock 30)."
  - id: footer_offset
    type: u4
    doc: "SizeOrCount; absolute offset of 16-byte raw MD5 footer over [0, footer_offset)."
  - id: reserved_zero
    type: u2
    doc: "High half of legacy TrailingField; stock 0 across all observed files."
instances:
  feature_table:
    pos: feature_table_offset
    type: outer_feature_table
  primary_section:
    pos: feature_table.entries[0].section_offset
    type: pf_section_root
    if: feature_table.entry_count > 0
  footer_md5:
    pos: footer_offset
    size: 16
    doc: "Raw MD5 digest over [0, footer_offset)."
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
        doc: "Stock \"PF\" for POI master databases."
      - id: section_offset
        type: u4
        doc: "Absolute offset of pf_section_root (stock 52)."
  pf_section_root:
    seq:
      - id: min_lon_micro
        type: s4
      - id: min_lat_micro
        type: s4
      - id: max_lon_micro
        type: s4
      - id: max_lat_micro
        type: s4
      - id: feature_vectors_offset
        type: u4
        doc: "Absolute offset of feature_vector_header (stock 76)."
      - id: trailing_index_offset
        type: u4
        doc: "Absolute offset of trailing SpatialIndexTwoLevel (exclusive end of POI record bulk stream)."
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
        doc: "14 on A4/A12 (NAUC); 12 on F11 (EU); 11 on K8 (ANZ)."
      - id: bitmap_book_offset
        type: u4
        doc: "Stock 89."
      - id: descriptors_prefix_offset
        type: u4
        doc: "Offset of 1-byte descriptor count prefix; 44-byte entries start at +1."
      - id: names_prefix_offset
        type: u4
        doc: "Offset of 1-byte name count prefix; 32-byte entries start at +1."
    instances:
      is_nauc:
        value: attribute_count == 14
      is_eu:
        value: attribute_count == 12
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
      actual_address_desc_index:
        value: "is_nauc ? 9.as<s4> : 8.as<s4>"
      entry_road_desc_index:
        value: "is_nauc ? 10.as<s4> : 9.as<s4>"
      instate_cat_desc_index:
        value: "is_nauc ? 13.as<s4> : (is_eu ? 11.as<s4> : 10.as<s4>)"
      multi_new_name_dict:
        pos: descriptors.entries[1].primary_offset
        io: _root._io
        type: phrase_dictionary_4
        if: descriptor_count_computed > 1 and descriptors.entries[1].primary_offset != 0
        doc: "Descriptor 1 (\"Multi New Name\" v0x02010000) 4-book phrase dictionary."
      category_comp_dict:
        pos: descriptors.entries[7].primary_offset
        io: _root._io
        type: category_dictionary
        if: descriptor_count_computed > 7 and descriptors.entries[7].primary_offset != 0
        doc: "Descriptor 7 (\"Category Comp\" v0x01000000) prefix book dictionary."
      category_comp_index:
        pos: descriptors.entries[7].secondary_offset
        io: _root._io
        type: inverted_index
        if: descriptor_count_computed > 7 and descriptors.entries[7].secondary_offset != 0
        doc: "Descriptor 7 (\"Category Comp\") global category-to-POI inverted index."
      actual_address_dict:
        pos: descriptors.entries[actual_address_desc_index].primary_offset
        io: _root._io
        type: phrase_dictionary_5
        if: descriptor_count_computed > actual_address_desc_index and descriptors.entries[actual_address_desc_index].primary_offset != 0
        doc: "Descriptor 9 (NAUC) / 8 (ANZ) (\"Actual Address\" v0x03010000) 5-book dictionary."
      entry_road_dict:
        pos: descriptors.entries[entry_road_desc_index].primary_offset
        io: _root._io
        type: phrase_dictionary_5
        if: descriptor_count_computed > entry_road_desc_index and descriptors.entries[entry_road_desc_index].primary_offset != 0
        doc: "Descriptor 10 (NAUC) / 9 (ANZ) (\"Entry Road Name\" v0x03010000) 5-book dictionary."
      wide_city_dict:
        pos: descriptors.entries[12].primary_offset
        io: _root._io
        type: wide_city_dictionary
        if: is_nauc and descriptor_count_computed > 12 and descriptors.entries[12].primary_offset != 0
        doc: "Descriptor 12 (NAUC only, \"Wide City Data\" v0x01000000) payment/currency string lists (0x10627270)."
      instate_cat_dict:
        pos: descriptors.entries[instate_cat_desc_index].primary_offset
        io: _root._io
        type: scope_dictionary
        if: descriptor_count_computed > instate_cat_desc_index and descriptors.entries[instate_cat_desc_index].primary_offset != 0
        doc: "Descriptor 13 (NAUC) / 11 (EU) / 10 (ANZ) (\"Instate Cat\" v0x01000000/v0x01010000) COUNTRY:STATE scope dictionary (0x10600058)."
      instate_cat_index:
        pos: descriptors.entries[instate_cat_desc_index].secondary_offset
        io: _root._io
        type: inverted_index
        if: descriptor_count_computed > instate_cat_desc_index and descriptors.entries[instate_cat_desc_index].secondary_offset != 0
        doc: "Descriptor 13 (NAUC) / 11 (EU) / 10 (ANZ) (\"Instate Cat\") scoped category-to-POI inverted index."
  attribute_bitmap_book:
    seq:
      - id: row_count
        type: u4
      - id: row_width_bytes
        type: u1
        doc: "Packed bytes per bitmap row; equals ceil(attribute_count / 8) (2 on A4/A12/K8)."
      - id: rows
        size: row_width_bytes
        repeat: expr
        repeat-expr: row_count
    instances:
      selector_byte_width:
        value: "row_count <= 255 ? 1 : (row_count <= 65535 ? 2 : 4)"
  descriptor_table:
    params:
      - id: derived_count
        type: s4
    seq:
      - id: prefix_count
        type: u1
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
      - id: version
        type: u4
      - id: primary_offset
        type: u4
      - id: secondary_offset
        type: u4
  name_table:
    params:
      - id: entry_count
        type: s4
    seq:
      - id: prefix_count
        type: u1
      - id: entries
        type: strz
        size: 32
        encoding: ASCII
        repeat: expr
        repeat-expr: entry_count
  prefix_book:
    params:
      - id: symbol_width
        type: u1
    doc: |
      Canonical prefix codebook used by Multi New Name, Category Comp, Actual Address,
      and Entry Road Name (45 books across A4/A12/K8: 15 each).
      In `0x10603f78` / `0x10603c10` / `0x10603dc4` / `0x10604130`: when
      `symbol_pointer_count < 3` (1 active symbol, e.g. K8 `Actual Address` and
      `Entry Road Name` language books), the decoder consumes 0 bitstream bits and
      returns symbol 0.
    seq:
      - id: total_bytes
        type: u4
      - id: reserved_zero_4
        type: u4
        doc: "Unread by `0x10603958`/`0x10603a28`/`0x1063b994`; 0 in all 45 stock books."
      - id: group_count
        type: u4
      - id: group_table_offset
        type: u4
        doc: "Relative offset of group table (32 in all 45 stock books)."
      - id: symbol_pointer_count
        type: u4
        doc: "Active symbol count + 1 (includes terminal end pointer equal to total_bytes)."
      - id: symbol_pointer_offset
        type: u4
      - id: symbol_data_offset
        type: u4
      - id: miss_sentinel
        type: u4
        doc: |
          Compared with computed symbol-pointer table offset (`cmp lr, r1` at `0x10603a78`
          and `0x1063ba6c`); returns miss (`0`) on match. Always 0 in all 45 stock books
          (where pointer offsets are >= 32 + 12*group_count).
      - id: groups
        type: prefix_code_group
        repeat: expr
        repeat-expr: group_count
      - id: symbol_pointers
        type: u4
        repeat: expr
        repeat-expr: symbol_pointer_count
      - id: symbols
        size: symbol_width
        repeat: expr
        repeat-expr: symbol_pointer_count - 1
  prefix_code_group:
    seq:
      - id: first_code_left_aligned
        type: u4
        doc: "First code in group shifted left by (32 - bit_width)."
      - id: first_pointer_offset
        type: u4
        doc: "Book-relative offset into symbol_pointers."
      - id: bit_width
        type: u1
      - id: count_mod_256
        type: u1
        doc: "Active symbol count in this group modulo 256 (unread by `0x1063b994`; actual count comes from pointer span)."
      - id: reserved_zero
        type: u2
        doc: "Unread by `0x1063b994`/`0x10603a28`; 0 in all groups across all 45 stock books."
  phrase_dictionary_4:
    doc: "Multi New Name dictionary (`0x1060c710`): 4 prefix books + UTF-8 phrase pool."
    seq:
      - id: phrase_count
        type: u2
      - id: book_sizes
        type: u4
        repeat: expr
        repeat-expr: 4
        doc: "Byte lengths of counts/tags (1B), literal_bytes (1B), languages (4B), phrase_ids (2B)."
      - id: payload_bytes
        type: u4
      - id: phrase_offsets
        type: u4
        repeat: expr
        repeat-expr: phrase_count
      - id: counts_book
        size: book_sizes[0]
        type: prefix_book(1)
      - id: literal_book
        size: book_sizes[1]
        type: prefix_book(1)
      - id: language_book
        size: book_sizes[2]
        type: prefix_book(4)
      - id: phrase_id_book
        size: book_sizes[3]
        type: prefix_book(2)
      - id: phrase_pool
        size: payload_bytes - (book_sizes[0] + book_sizes[1] + book_sizes[2] + book_sizes[3])
        type: string_pool(phrase_count)
  phrase_dictionary_5:
    doc: "Actual Address / Entry Road Name dictionary (`0x10620440`): 5 prefix books + phrase & reference pools."
    seq:
      - id: phrase_count
        type: u2
      - id: reference_count
        type: u2
      - id: book_sizes
        type: u4
        repeat: expr
        repeat-expr: 5
        doc: "Byte lengths of counts (1B), literal_bytes (1B), languages (4B), phrase_ids (2B), reference_ids (2B)."
      - id: phrase_pool_bytes
        type: u4
      - id: payload_bytes
        type: u4
      - id: phrase_offsets
        type: u4
        repeat: expr
        repeat-expr: phrase_count
      - id: reference_offsets
        type: u4
        repeat: expr
        repeat-expr: reference_count
      - id: counts_book
        size: book_sizes[0]
        type: prefix_book(1)
      - id: literal_book
        size: book_sizes[1]
        type: prefix_book(1)
      - id: language_book
        size: book_sizes[2]
        type: prefix_book(4)
      - id: phrase_id_book
        size: book_sizes[3]
        type: prefix_book(2)
      - id: reference_id_book
        size: book_sizes[4]
        type: prefix_book(2)
      - id: phrase_pool
        size: phrase_pool_bytes
        type: string_pool(phrase_count)
      - id: reference_pool
        size: payload_bytes - (book_sizes[0] + book_sizes[1] + book_sizes[2] + book_sizes[3] + book_sizes[4] + phrase_pool_bytes)
        type: string_pool(reference_count)
  string_pool:
    params:
      - id: count
        type: u2
    seq:
      - id: strings
        type: strz
        encoding: UTF-8
        repeat: expr
        repeat-expr: count
  category_dictionary:
    doc: "Category Comp dictionary (`0x1063558c`): u2 byte length + 8-byte-symbol prefix_book (`u4 base`, `u1 residual_width`, `3x u1 zero`)."
    seq:
      - id: book_bytes
        type: u2
      - id: book
        size: book_bytes
        type: prefix_book(8)
  wide_city_dictionary:
    doc: "Wide City Data dictionary (`0x10627270`): payment methods list + currency codes list (NAUC only)."
    seq:
      - id: payment_count
        type: u1
      - id: payment_methods
        type: strz
        encoding: UTF-8
        repeat: expr
        repeat-expr: payment_count
      - id: currency_count
        type: u1
      - id: currency_codes
        type: strz
        encoding: UTF-8
        repeat: expr
        repeat-expr: currency_count
  scope_dictionary:
    doc: "Instate Cat scope dictionary (`0x10600058`): COUNTRY:STATE names mapped to scope indices."
    seq:
      - id: row_count
        type: u2
      - id: table_bytes
        type: u4
      - id: text_bytes
        type: u4
      - id: rows
        type: scope_row
        repeat: expr
        repeat-expr: row_count
      - id: text_pool
        size: text_bytes
        type: scope_text_pool(rows)
  scope_row:
    seq:
      - id: name_len
        type: u1
      - id: scope_id
        type: u2
  scope_text_pool:
    params:
      - id: rows
        type: scope_row[]
    seq:
      - id: names
        type: str
        size: rows[_index].name_len
        encoding: ASCII
        repeat: expr
        repeat-expr: rows.size
  inverted_index:
    doc: |
      External inverted index layout shared by Category Comp (`p2`) and Instate Cat (`p2`).
      `Category Comp` uses numeric category keys directly; `Instate Cat` uses
      `((stored_scope_index + 1) << 16) | category_id`.
    seq:
      - id: page_count
        type: u4
      - id: max_spatial_dir_bytes
        type: u4
      - id: max_batch_bytes
        type: u4
        doc: |
          Maximum compressed_batch byte length (`4095` across all 6 inverted indices on
          A4, A12, and K8; equals the exact empirical maximum batch size `4095`). Read
          into `[this+0x10]` in `0x10540c78` (`0x10540d0c..0x10540d20`), unread on traced
          search/batch paths (`0x1054cb10`, `0x10526bc4`, `0x10526da8`).
      - id: pages
        type: index_page_ref
        repeat: expr
        repeat-expr: page_count
  index_page_ref:
    seq:
      - id: first_key
        type: u4
      - id: last_key
        type: u4
      - id: page_offset
        type: u4
    instances:
      page:
        pos: page_offset
        io: _root._io
        type: index_page
  index_page:
    seq:
      - id: dir_count
        type: u4
      - id: dirs
        type: index_dir_ref
        repeat: expr
        repeat-expr: dir_count
  index_dir_ref:
    seq:
      - id: category_key
        type: u4
      - id: dir_offset
        type: u4
    instances:
      spatial_dir:
        pos: dir_offset
        io: _root._io
        type: spatial_directory
  spatial_directory:
    seq:
      - id: batch_count
        type: u4
      - id: batches
        type: batch_ref
        repeat: expr
        repeat-expr: batch_count
  batch_ref:
    seq:
      - id: min_spatial_key
        type: u4
      - id: max_spatial_key
        type: u4
      - id: batch_offset
        type: u4
    instances:
      batch:
        pos: batch_offset
        io: _root._io
        type: compressed_batch
  compressed_batch:
    seq:
      - id: first_result_key
        type: u4
      - id: last_result_key
        type: u4
      - id: bias
        type: s4
      - id: shape_word
        type: u4
      - id: packed_residuals
        size: (interior_count.as<u8> * residual_width.as<u8> + 7.as<u8>) / 8.as<u8>
        doc: |
          MSB-first `residual_width`-bit residuals for interior slots `i = 1..result_count-2`:
          `result[i] = first_result_key + floor((last_result_key - first_result_key) / (result_count - 1)) * i - bias - residual[i - 1]`.
    instances:
      residual_width:
        value: shape_word & 0xff
      result_count:
        value: (shape_word >> 8) & 0xffffff
      interior_count:
        value: "result_count > 2 ? result_count - 2 : 0"
  spatial_index_two_level:
    params:
      - id: base_off
        type: u4
    seq:
      - id: variant
        type: u1
      - id: grid_south_micro
        type: s4
      - id: grid_west_micro
        type: s4
      - id: grid_north_micro
        type: s4
      - id: grid_east_micro
        type: s4
      - id: first_option
        type: u4
      - id: depth
        type: u4
      - id: third_option
        type: u4
      - id: directory_header_offset
        type: u4
      - id: upper_key_width
        type: u1
      - id: buffer_size
        type: u4
      - id: terminal_slot_key
        type: u4
      - id: row_count
        type: u4
      - id: directory_offset
        type: u4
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
        doc: |
          MSB-first bit-packed (key_residual, offset_residual) pairs for `i = 0..record_count-1`:
          `record_offset[i] = body_start + floor((body_end - body_start) / record_count) * i - offset_bias - offset_residual[i]`.
    instances:
      body_bytes:
        pos: body_start
        size: body_end - body_start
        io: _root._io
        doc: "Concatenated master POI records belonging to this spatial cell."
  poi_record_frame:
    params:
      - id: bitmap_mask
        type: u2
      - id: is_nauc
        type: bool
    doc: |
      Framing envelope for one physical master POI record `[record_offset[i], record_offset[i+1])`.
      Attributes appear in ascending descriptor bit order:
      - NAUC (14 bits): 0=Point, 1=Multi New Name, 2=EU Multi Language Admin Area,
        3=Airport Abbr, 4=Brand Icon, 5=DataVendor, 6=MutilPhoneNumber, 7=Category Comp,
        8=Parent ID, 9=Actual Address, 10=Entry Road Name, 11=DynamicData,
        12=Wide City Data, 13=Instate Cat (0 inline bytes).
      - EU (12 bits): 0=Point, 1=Multi New Name, 2=EU Multi Language Admin Area,
        3=Airport Abbr, 4=Brand Icon, 5=MutilPhoneNumber, 6=Parent ID, 7=Category Comp,
        8=Actual Address, 9=Entry Road Name, 10=Michelin Data (0/44 bitmap rows on F11),
        11=Instate Cat (0 inline bytes).
      - ANZ (11 bits): 0=Point, 1=Multi New Name, 2=EU Multi Language Admin Area,
        3=Airport Abbr, 4=Brand Icon, 5=MutilPhoneNumber, 6=Parent ID, 7=Category Comp,
        8=Actual Address, 9=Entry Road Name, 10=Instate Cat (0 inline bytes).

      When `Multi New Name` (bit 1) is absent (`(bitmap_mask & 2) == 0`), all leading
      byte-aligned attributes up to `Category Comp` are directly parsed in `seq`. When bit 1
      is present, `Multi New Name` is an LSB-first prefix-coded bit-stream using runtime
      codebooks from `multi_new_name_dict`, so `tail_raw` preserves the remaining record body.
      Individual attributes can also be parsed standalone via `point_v2`, `eu_admin_area`,
      `airport_abbr`, `brand_icon`, `data_vendor`, `phone_number_list`, `parent_id_v2`,
      `dynamic_data`, and `wide_city_data`.
    seq:
      - id: selector
        type: u1
        doc: "Zero-based ordinal selecting a row in `attribute_bitmap_book`."
      - id: point
        type: point_v2
        if: (bitmap_mask & 0x0001) != 0
      - id: admin_area
        type: eu_admin_area
        if: (bitmap_mask & 0x0002) == 0 and (bitmap_mask & 0x0004) != 0
      - id: airport_abbr
        type: airport_abbr
        if: (bitmap_mask & 0x0002) == 0 and (bitmap_mask & 0x0008) != 0
      - id: brand_icon
        type: brand_icon
        if: (bitmap_mask & 0x0002) == 0 and (bitmap_mask & 0x0010) != 0
      - id: data_vendor
        type: data_vendor
        if: is_nauc and (bitmap_mask & 0x0002) == 0 and (bitmap_mask & 0x0020) != 0
      - id: phone_numbers
        type: phone_number_list
        if: (bitmap_mask & 0x0002) == 0 and ((is_nauc and (bitmap_mask & 0x0040) != 0) or (not is_nauc and (bitmap_mask & 0x0020) != 0))
      - id: parent_id_anz
        type: parent_id_v2
        if: not is_nauc and (bitmap_mask & 0x0002) == 0 and (bitmap_mask & 0x0040) != 0
      - id: tail_raw
        size-eos: true
        doc: |
          Remaining record bytes:
          - If `(bitmap_mask & 2) != 0`: `Multi New Name` bit-stream followed by byte-aligned
            attributes (`EU Multi Language Admin Area`..`MutilPhoneNumber`), bit-stream `Category Comp`
            (starting byte-aligned `(bp+7)>>3` with a `u1` category count followed by `n` bit-packed
            categories, then preceded by byte-aligned `Parent ID` on ANZ or followed by byte-aligned
            `Parent ID` on NAUC; when `Parent ID` is absent, `Actual Address`/`Entry Road Name`
            continue at the unaligned `Category Comp` end bit), bit-stream `Actual Address` and
            `Entry Road Name`, zero padding to byte boundary, and optional byte-aligned
            `DynamicData` and `Wide City Data`.
          - 100% scan verified across all cells/records: A4 (`4,556,713` records, 0 without
            `Multi New Name`, 0 omitted-alt, 0 nonzero pad bits), K8 (`738,322` records,
            0 without `Multi New Name`, 0 omitted-alt, 0 nonzero pad bits), and A12 (`6,542,764`
            records: `3` without `Multi New Name` on bitmap rows `107`/`130`, `0` nonzero pad bits).
          - Note on `Entry Road Name`: on A12, `775,662` records end their final primary+reference
            tuple on an exact byte boundary (`bp_pre_alt % 8 == 0`); `775,346` include the trailing
            `alt_presence = 0` symbol (`0b0` + 7 zero pad bits, serialized as a trailing `0x00` byte),
            whereas `316` A12 records omit that trailing `0x00` byte (`203` at EOF, `112` before
            `Wide City Data`, `1` before `DynamicData`). Native `0x10620b64` (`0x1061fc00`)
            unconditionally calls `0x106043f0` for `alt_presence`, which reads past the boundary
            on those `316` compiler-omitted records. Across all `316` cases: `c012 == (1, 0, 0)`,
            `has_ref == false`, `Parent ID` is absent, and `314/316` cluster in a single regional
            slice (`WI: 290`, `MI: 22`, `IL: 2`, plus `PR: 2`) across `149` cells that also contain
            normal included-aligned records (even on identical ERN strings such as `Leon Rd` or
            `Main St`), indicating a regional compiler trailing-zero-byte omission quirk rather than
            a syntactic bit-stream rule. `Actual Address` (`49,516` A4 / `384,994` A12 / `8,561` K8)
            and `Multi New Name` have `0` omitted-alt cases across all three cards.
  vlq_zigzag_s4:
    doc: |
      MSB-first base-128 unsigned varint (bit 7 set = continuation, bit 7 clear = final byte;
      opposite of `bigend128_u`), ZigZag-decoded to signed displacement in 2-microdegree units.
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
      unsigned_value:
        value: >-
          groups[len - 1].val
          + (len >= 2 ? (groups[len - 2].val << 7) : 0)
          + (len >= 3 ? (groups[len - 3].val << 14) : 0)
          + (len >= 4 ? (groups[len - 4].val << 21) : 0)
          + (len >= 5 ? (groups[len - 5].val << 28) : 0)
      value:
        value: ((unsigned_value >> 1) ^ (-(unsigned_value & 1))).as<s4>
  point_v2:
    doc: "Point (`0x03000000`, PointV2Impl `0x10610398`): two 2-microdegree displacements relative to spatial cell SW corner."
    seq:
      - id: lon_delta
        type: vlq_zigzag_s4
      - id: lat_delta
        type: vlq_zigzag_s4
  eu_admin_area:
    doc: "EU Multi Language Admin Area (`0x01000000`, `0x10612780`): byte-aligned country + 3 language/name lists."
    seq:
      - id: count_level0
        type: u1
      - id: count_level1
        type: u1
      - id: count_level2
        type: u1
      - id: country
        type: strz
        encoding: UTF-8
      - id: level0
        type: admin_pair
        repeat: expr
        repeat-expr: count_level0
      - id: level1
        type: admin_pair
        repeat: expr
        repeat-expr: count_level1
      - id: level2
        type: admin_pair
        repeat: expr
        repeat-expr: count_level2
  admin_pair:
    seq:
      - id: language
        type: strz
        encoding: UTF-8
      - id: value
        type: strz
        encoding: UTF-8
  airport_abbr:
    doc: "Airport Abbr (`0x01000000`, `AirportCodeV1Impl`): byte-aligned NUL-terminated IATA/FAA airport code."
    seq:
      - id: code
        type: strz
        encoding: ASCII
  brand_icon:
    doc: "Brand Icon (`0x01000000`, `0x1061b8b4`): byte-aligned icon count and u4 IDs."
    seq:
      - id: count
        type: u1
      - id: icon_ids
        type: u4
        repeat: expr
        repeat-expr: count
  data_vendor:
    doc: "DataVendor (`0x01000000`, `0x105fb494`, NAUC only): byte-aligned u2 vendor bitmask."
    seq:
      - id: mask
        type: u2
    instances:
      teleatlas:
        value: (mask & 0x0001) != 0
      navteq:
        value: (mask & 0x0002) != 0
      sirius:
        value: (mask & 0x0004) != 0
      wcities:
        value: (mask & 0x0008) != 0
      tennis:
        value: (mask & 0x0010) != 0
      jiwire:
        value: (mask & 0x0020) != 0
      e85:
        value: (mask & 0x0040) != 0
      elec:
        value: (mask & 0x0080) != 0
      michelin:
        value: (mask & 0x0100) != 0
      wbc:
        value: (mask & 0x0200) != 0
  phone_number_list:
    doc: "MutilPhoneNumber (`0x01000000`, `0x106131ec`): byte-aligned count, descriptors, and payloads."
    seq:
      - id: count
        type: u1
      - id: descriptors
        type: u1
        repeat: expr
        repeat-expr: count
        doc: "Bit 7 selects packed-decimal nibbles (high nibble first, `0xf` stop); low 7 bits give byte length."
      - id: entries
        type: phone_payload(descriptors[_index])
        repeat: expr
        repeat-expr: count
  phone_payload:
    params:
      - id: desc
        type: u1
    seq:
      - id: raw
        size: byte_len
    instances:
      is_packed_bcd:
        value: (desc & 0x80) != 0
      byte_len:
        value: desc & 0x7f
  parent_id_v2:
    doc: "Parent ID (`0x02000000`, `ParentIdV2Impl` `0x105fa204`): byte-aligned u4 parent POI ID."
    seq:
      - id: value
        type: u4
  dynamic_data:
    doc: |
      DynamicData (`0x01000000`, `0x10613e10`, NAUC only; `161,575` records on A4,
      `184,269` on A12): byte-aligned u2 byte length + u1 presence mask + fields.
      100% scan observed masks: `0xc0` (1,347 A4 / 14,566 A12), `0xc8` (152,780 A4 /
      160,738 A12), `0xd5` (100 A4 / 100 A12), `0xd7` (23 A4 / 23 A12), `0xe0`
      (7,325 A4 / 8,842 A12).
    seq:
      - id: byte_length
        type: u2
      - id: body
        size: byte_length
        type: dynamic_data_body
  dynamic_data_body:
    doc: |
      Verified against binary reader `0x10613e10`, XML parser `0x106140d4`, vtable
      `0x107ce89c` (`0x10613730`..`0x10613924`), pack helper `0x10429310` (callers `0x10432328` ->
      UI `0x1014b710`, and `0x1044c2e0` -> RB-tree `0x1044add8`), SQLite queries (`0x1077b5b8`
      `movie_theater`, `0x1077b308` `fuel_station`, `0x1077b038` `charge_station`), and attribute
      descriptor table `0x10662178..0x10662354`. Exhaustive getter scan confirms `0x10429310` and
      `0x10613cc4` are the sole callers of getters `+0x34..+0x4c` (`CE`/`CI`/`CD`/`CF`/`CG`/`CH`/
      `CC`), and downstream `0x1014b710` / `0x1044c6b8` / `0x1044d04c` / `0x1044d9d8` read only
      status, `obj+0x8` (`movie_theater`), `obj+0xa` (`fuel_station`/`charge_station`), and `obj+0xc`
      (all three) — `CE`/`CI`/`CD`/`CF`/`CG`/`CH`/`CC` have no downstream Flash/SQLite/IPC reader in
      `NavMapPluginMyGlobal.dll`. Verified live in CERF (`DynamicData_read` `0x444C3E10`, `fuel_station`
      `0x442FD04C`, `charge_station` `0x442FC6B8`).
      `0x10613e10` reads bits `7..1` (`161,575` records on A4, `184,271` on A12, `0` on K8); bit 0
      (`0x01`) consumes 0 payload bytes and appears exclusively on all `123` Ski resort records
      (`100` `0xd5` + `23` `0xd7` on both A4 & A12). Token 1 (`CB`, `0x104200a8..0x10420148`) packs
      `([31:30] kind | [29:16] hi14 region/state | [15:0] lo16 id)` (`1`=fuel -> `fuel_station`,
      `2`=movie -> `movie_theater`, `3`=charge -> `charge_station`) dispatched by `0x1044f6a8` with
      OTA `datetime(received) >= datetime('2012-04-20')` (`'2011-06-30'` in `MyEarly`).
    seq:
      - id: presence_mask
        type: u1
      - id: bit7_word
        type: u4
        if: (presence_mask & 0x80) != 0
        doc: "XML tag `CB` subfield 1 -> obj+0xc; SQLite station/theater primary key (`0xffffffff` on `0xd5`/`0xd7` ski)."
      - id: bit7_u16_a
        type: u2
        if: (presence_mask & 0x80) != 0
        doc: "XML tag `CB` subfield 2 -> obj+0x8; 1-based alphabetical US state ID on `0xe0` movies & `0xd5`/`0xd7` ski (`2`=AK, `5`=CA, `29`=NH, `47`=WA), `0xffff` on fuel/EV (`0xc0`/`0xc8`)."
      - id: bit7_u16_b
        type: u2
        if: (presence_mask & 0x80) != 0
        doc: "XML tag `CB` subfield 3 -> obj+0xa; feed/region ID on fuel/EV (`0xc0`/`0xc8`), `p_LandWx.db!wx_area.area_id` (`123/123` match on `(state_id, area_id)`) on ski (`0xd5`/`0xd7`), `0xffff` on movies (`0xe0`)."
      - id: bit6_word
        type: u4
        if: (presence_mask & 0x40) != 0
        doc: "XML tag `CI` (`DynamicIndex` at `0x1066231c`) -> obj+0x2c; compile-time SiriusXM SQLite row `version` snapshot (`122/123` exact `wx_area.version`, `22/25` `movie_theater.version`, `12/23` `fuel_station.version`; packed into `+0x28` by `0x10429310`, no runtime SQLite consumer)."
      - id: bit5_word
        type: u4
        if: (presence_mask & 0x20) != 0
        doc: "XML tag `CC` (`Active` at `0x10662178`) -> obj+0xa0 (`0`/`1` flag in `0xe0` movie theater records: `{1: 6248, 0: 1077}` on A4, `{1: 5885, 0: 2957}` on A12)."
      - id: bit4_str_a
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x10) != 0
        doc: "XML tag `CF` (`Distance` at `0x1066222c`) -> obj+0x4c (converted to float64 via `0x10038304` in `0x106138b0`; miles from ski resort to nearest `bit4_str_b` ICAO weather station in `0xd5`/`0xd7`)."
      - id: bit3_str
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x08) != 0
        doc: "XML tag `CE` (`Brand` at `0x106621f0`) -> obj+0x10 (fuel brand or EV charging network name in `0xc8`, e.g. `SHELL`, `ChargePoint Network`, `Tesla Destination`)."
      - id: bit2_str
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x04) != 0
        doc: "XML tag `CD` (`Bits` at `0x106621b4`) -> obj+0x30 (12-bit ASCII binary string `f\"{bit7_u16_a:06b}{bit7_u16_b:06b}\"` in `0xd5`/`0xd7` ski records)."
      - id: bit1_str
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x02) != 0
        doc: "XML tag `CG` (`Fcast` at `0x10662268`) -> obj+0x68 (forecast display city/location string in `0xd7` ski records, e.g. `Crescent Lake, OR`)."
      - id: bit4_str_b
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x10) != 0
        doc: "XML tag `CH` (`Icao` at `0x106622a4`) -> obj+0x84 (read after bits 3..1; nearest METAR/ICAO weather station code in `0xd5`/`0xd7`, e.g. `KRDM`, `KTRK`)."
    instances:
      has_bit0_flag:
        value: (presence_mask & 0x01) != 0
        doc: "Bit 0 (`0x01`) is unread by `0x10613e10` (`0` inline bytes), yet flags `p_LandWx.db!wx_area.is_ski_area = 1` on all `123` Ski resort (`cat=140`) records (`100` `0xd5` + `23` `0xd7`) and `0` non-Ski records on both A4 & A12 (`SkiPOISearchResultParser` `0x107f1934` has no static xrefs; runtime ski queries `wx_area WHERE is_ski_area = 1` directly via SQL at `0x10677e90`/`0x10678010`)."
  wide_city_data:
    doc: |
      Wide City Data (`0x01000000`, `0x10627c58`, NAUC only; `129,961` records on A4,
      `2,613,198` on A12): byte-aligned u2 length (incl. mask) + u2 presence mask + descending fields.
      All 16 mask bits (`0xffff`) are exercised on both A4 and A12.
    seq:
      - id: byte_length
        type: u2
      - id: body
        size: byte_length
        type: wide_city_data_body
  wide_city_data_body:
    doc: |
      Verified against binary reader `0x10627c58`, XML parser `0x10628a6c` (`CJ`..`UR`),
      search-result unpacker `0x1042ee00` (`0x1042d094` -> `0x1042cf1c`), `external.txt` comma
      reader `0x1042b194`, attribute descriptor table `0x10662358..0x10662714`, and live CERF
      execution (`PremPOIDescInfo_send` `0x43FF6924` -> `0x442DECCC` -> `0x442DEE00` -> `0x442DD094`
      -> `0x444D7C58` -> `0x442DB194`, reading `external.txt` at `34776` len `16` and `33977` len `799`
      for `"The Umstead Hotel and Spa"`). `PremPOIDetDescInfo_send` (`0x10146d1c`) has BL caller
      `0x1007d434`. `wide_city_dictionary` (`0x10627270`) binds to bit 11 (`payment_methods` via
      `0x10627750`, `11` entries on A4 vs `12` on A12) and bit 10 (`currency_codes` via `0x106279dc`,
      `['CAD', 'USD']`). `Desktop.exe` marshals `CheckinTime`/`CheckoutTime` (`0x00054330`
      `Plugins.Nav.PremPOIDescInfo`) and `CategoryContent`/`CurrencyCode` (`0x00054b10`
      `Plugins.Nav.PremPOIDetDescInfo`) to Flash AS2 `POIDetails.swf`/`POIDetailsPremium.swf`
      (`m_categoryContent` bits `1/2/4/8`, `VMDescript` icons).
    seq:
      - id: presence_mask
        type: u2
      - id: bit15_u32
        type: u4
        if: (presence_mask & 0x8000) != 0
        doc: "XML tag `CJ` (`AverageCost` at `0x10662394`) -> obj+0x8; typical meal price on dining POIs (`18,657` A4 / `34,889` A12)."
      - id: bit14_u16
        type: u2
        if: (presence_mask & 0x4000) != 0
        doc: "XML tag `CK` (`CategoryContent` at `0x106623d0`); formatted as decimal string (`%d`) into obj+0xc (not dictionary-bound; strictly `{2, 4, 7, 12}` on Accommodations POIs across A4/A12)."
      - id: bit13_u16
        type: u2
        if: (presence_mask & 0x2000) != 0
        doc: "XML tag `CL` (`CheckinTime` at `0x1066240c`); 24-hour HHMM time (`<= 2400` / `0x960` across 100% of A4/A12) formatted by `0x106271b0` as `HH:MM` into obj+0x28."
      - id: bit12_u16
        type: u2
        if: (presence_mask & 0x1000) != 0
        doc: "XML tag `CM` (`CheckoutTime` at `0x10662448`); 24-hour HHMM time (`<= 2400` / `0x960` across 100% of A4/A12) formatted by `0x106271b0` as `HH:MM` into obj+0x44."
      - id: bit11_u16
        type: u2
        if: (presence_mask & 0x0800) != 0
        doc: "XML tag `BG` (`CreditCardCode` at `0x10662484`); 16-bit payment method bitmask joined from `wide_city_dict.payment_methods` by `0x10627750` into obj+0x60."
      - id: bit10_u32
        type: u4
        if: (presence_mask & 0x0400) != 0
        doc: "XML tag `CO` (`CurrencyCode` at `0x106624c0`); 32-bit currency code bitmask joined from `wide_city_dict.currency_codes` by `0x106279dc` into obj+0x7c (`0x2`=USD, `0x4`=CAD)."
      - id: bit9_u8
        type: u1
        if: (presence_mask & 0x0200) != 0
        doc: "XML tag `CP` (`DisabledAccess` at `0x106624fc`); formatted as decimal string (`%d`) into obj+0x98 (strictly `1` when present across A4 & A12)."
      - id: bit8_str
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x0100) != 0
        doc: "XML tag `CQ` (`HotelService` at `0x10662538`); direct UTF-8 string into obj+0xb4 (not dictionary-bound; `0x1042f098` splits on `\\\\` and calls `atoi` on each amenity code token, e.g. `\\\\5 \\\\6 \\\\3 \\\\10`)."
      - id: bit7_str
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x0080) != 0
        doc: "XML tag `CR` (`ImageFile` at `0x10662574`) -> obj+0xd0 (image filename)."
      - id: bit6_pairs
        type: wide_city_pair_list
        if: (presence_mask & 0x0040) != 0
        doc: "XML tag `CT` (`Neighborhood` at `0x106625ec`) -> obj+0xec (language/district string pairs)."
      - id: bit5_str
        type: strz
        encoding: UTF-8
        if: (presence_mask & 0x0020) != 0
        doc: "XML tag `AI` (`OpenPeriod` at `0x10662628`) -> obj+0xfc (hours text)."
      - id: bit4_u16
        type: u2
        if: (presence_mask & 0x0010) != 0
        doc: "XML tag `CU` (`Rating` at `0x10662664`); formatted as decimal string (`%d`) into obj+0x118 (rating `1..5` on A4, `0..5` on A12)."
      - id: bit3_pairs
        type: wide_city_pair_list
        if: (presence_mask & 0x0008) != 0
        doc: "XML tag `CV` (`ShortDesc` at `0x106626a0`) -> obj+0x134 (`(lang, \"offset,length\")` comma-separated slice into `external.txt` read by `0x1042b194`; short tagline)."
      - id: bit2_pairs
        type: wide_city_pair_list
        if: (presence_mask & 0x0004) != 0
        doc: "XML tag `CS` (`LongDesc` at `0x106625b0`) -> obj+0x170 (`(lang, \"offset,length\")` comma-separated slice into `external.txt` read by `0x1042b194`; full editorial description)."
      - id: bit1_u8
        type: u1
        if: (presence_mask & 0x0002) != 0
        doc: "XML tag `CW` (`TakeawayAvailable` at `0x106626dc`); formatted as decimal string (`%d`) into obj+0x144 (strictly `1` when present across dining POIs on A4 & A12)."
      - id: bit0_urls
        type: wide_city_str_list
        if: (presence_mask & 0x0001) != 0
        doc: "XML tag `UR` (`URL` at `0x10662358`) -> obj+0x160 (URL strings, joined for UI output at `0x1042f390`)."
  wide_city_pair_list:
    seq:
      - id: count
        type: u1
      - id: pairs
        type: admin_pair
        repeat: expr
        repeat-expr: count
  wide_city_str_list:
    seq:
      - id: count
        type: u1
      - id: values
        type: strz
        encoding: UTF-8
        repeat: expr
        repeat-expr: count
