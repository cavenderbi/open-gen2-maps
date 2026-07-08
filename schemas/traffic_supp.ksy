meta:
  id: traffic_supp
  title: Wolverine Data/traffic_data/supp_info.binary (Optional TMC Supplementary Text Catalog)
  endian: le
doc: |
  Optional TMC supplementary text catalog loaded by FUN_10494820 (directory)
  and FUN_104949bc (lazy language region) in NavMapPluginMyGlobal.dll (not
  referenced by TMCClient.dll). Present on F11 and K8, absent on A4 and A12.
seq:
  - id: max_code
    type: u4
    doc: Inclusive maximum positive supplementary code (stock 256).
  - id: language_count
    type: u4
    doc: Number of directory rows including final empty-tag delimiter row.
  - id: languages
    type: language_entry(_index.as<s4>)
    repeat: expr
    repeat-expr: language_count
types:
  language_entry:
    params:
      - id: idx
        type: s4
    seq:
      - id: tag
        type: strz
        size: 4
        encoding: ASCII
      - id: options
        type: u4
        doc: Low byte is variant count per code (1 or 2 on K8/F11; read via ldrsb at 0x10494b54); terminator row carries 0x00007f00, unused by reader.
      - id: body_offset
        type: u4
        doc: Absolute file offset of language body (or file size on delimiter row).
    instances:
      variant_count:
        value: (options & 0xff).as<u4>
      upper_options:
        value: (options >> 8) & 0xffffff
      is_terminator:
        value: tag == ""
      body_len:
        value: "is_terminator ? 0.as<u4> : (_parent.languages[idx + 1].body_offset - body_offset).as<u4>"
      body:
        pos: body_offset
        size: body_len
        type: language_body(_parent.max_code, variant_count)
        io: _root._io
        if: not is_terminator
  language_body:
    params:
      - id: max_code
        type: u4
      - id: variant_count
        type: u4
    seq:
      - id: offsets
        type: u4
        repeat: expr
        repeat-expr: (max_code + 1) * variant_count
        doc: Region-relative byte offsets in code-major order including row 0 (0xffffffff = absent).
      - id: strings
        type: strz
        encoding: UTF-8
        repeat: eos
        doc: Concatenated NUL-terminated UTF-8 strings for this language region.
    instances:
      string_pool_origin:
        value: (max_code.as<s8> + 1.as<s8>) * variant_count.as<s8> * 4.as<s8>
      string_pool_raw:
        pos: string_pool_origin
        size: _io.size - string_pool_origin.as<s8>
        io: _io
        doc: Raw byte view of the UTF-8 string pool.
