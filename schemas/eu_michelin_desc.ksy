meta:
  id: eu_michelin_desc
  title: Wolverine EU Michelin Guide Metadata & Icon Descriptions (eu_michelin.desc)
  file-extension: desc
  endian: le
doc: |
  Confirmed binary metadata dictionary for Michelin Green Guide (10001),
  Michelin Guide Hotels (10002), and Michelin Guide Restaurants (10003) POIs,
  configured via `<MichelinData><DescFile path="eu_michelin.desc"/></MichelinData>`
  (server_config.xml) and `<Feature name="via michelin poi"><param name="description file" value="eu_michelin.desc"/></Feature>`
  (poi_data_config.xml).

  Verified against `NavMapPluginMyGlobal.dll` (`FUN_104785e0`, `FUN_10477d2c`, `FUN_10475c70`)
  and `NavMapPluginMyEarly.dll` (`0x103a9984`, `0x103a90e4`, `0x103a7030`), as well as all
  three stock files (`MyGlobal/config/backend_config/eu/eu_michelin.desc`,
  `MyGlobal/config/backend_config/eu_tur/eu_michelin.desc`, and
  `MyEarly/Config/area_config/eu/eu_michelin.desc`).

  Layout:
  - 8-byte header: `[u4 len_sec1, u4 len_sec2]` (`8 + len_sec1 + len_sec2 == file size`)
  - Section 1 (`attribute` hierarchy): `u1 num_parents`, `num_parents x (strz parent_code, u2 sub_count)`,
    `sum(sub_count) x (strz type_code, u2 val_count)`, `sum(val_count) x strz subtype_key`,
    `sum(val_count) x strz localized_desc_and_icon` (`"<lang-delimited text>|<icon_code>"`).
  - Section 2 (`bmpDesc` icon table): `u2 num_icons`, `num_icons x strz icon_code`,
    `num_icons x strz icon_description` (`"EMPTY"` denotes an empty description).
seq:
  - id: len_sec1
    type: u4
    doc: Byte length of Section 1 (attribute hierarchy & localized value descriptions).
  - id: len_sec2
    type: u4
    doc: Byte length of Section 2 (icon/BMP code-to-description table).
  - id: sec1
    size: len_sec1
    type: section1
  - id: sec2
    size: len_sec2
    type: section2
types:
  section1:
    seq:
      - id: num_parents
        type: u1
        doc: 'Number of top-level Michelin categories (3: "10001", "10002", "10003").'
      - id: parents
        type: parent_header
        repeat: expr
        repeat-expr: num_parents
      - id: type_groups
        type: type_group(parents[_index].sub_count)
        repeat: expr
        repeat-expr: num_parents
      - id: subtype_groups
        type: subtype_group(_index.as<s4>)
        repeat: expr
        repeat-expr: num_parents
      - id: descriptions
        type: strz
        encoding: UTF-8
        repeat: eos
        doc: |
          Concatenated NUL-terminated UTF-8 descriptions, one per `(parent, type, subtype)`
          entry in exact traversal order (`213` in MyGlobal, `199` in MyEarly).
          Each string is formatted as `"<localized_text>|<icon_code>"` where `icon_code`
          (possibly empty) references `sec2.icon_codes`.
    types:
      parent_header:
        seq:
          - id: parent_code
            type: strz
            encoding: UTF-8
            doc: Numeric Michelin parent ID as ASCII string ("10001", "10002", "10003").
          - id: sub_count
            type: u2
            doc: Number of type headers belonging to this parent.
      type_header:
        seq:
          - id: type_code
            type: strz
            encoding: UTF-8
            doc: Two-letter attribute type code (e.g. "AB", "AG", "BS") or "EMPTY".
          - id: val_count
            type: u2
            doc: Number of subtype keys belonging to this type.
      type_group:
        params:
          - id: num_types
            type: u2
        seq:
          - id: types
            type: type_header
            repeat: expr
            repeat-expr: num_types
      subtype_list:
        params:
          - id: num_keys
            type: u2
        seq:
          - id: keys
            type: strz
            encoding: UTF-8
            repeat: expr
            repeat-expr: num_keys
      subtype_group:
        params:
          - id: parent_idx
            type: s4
        seq:
          - id: lists
            type: subtype_list(_parent.type_groups[parent_idx].types[_index].val_count)
            repeat: expr
            repeat-expr: _parent.parents[parent_idx].sub_count
  section2:
    seq:
      - id: num_icons
        type: u2
        doc: Number of icon entries (175 in MyGlobal, 186 in MyEarly).
      - id: icon_codes
        type: strz
        encoding: UTF-8
        repeat: expr
        repeat-expr: num_icons
        doc: Icon/BMP stem codes (e.g. "036", "001", "SITE"/"TRAVEL_GUIDE", "MICHELIN_HOTELS", "MICHELIN_REST").
      - id: icon_descriptions
        type: strz
        encoding: UTF-8
        repeat: expr
        repeat-expr: num_icons
        doc: Localized description per icon_code ("EMPTY" maps to empty string at runtime).
