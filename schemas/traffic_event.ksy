meta:
  id: traffic_event
  title: Wolverine Data/traffic_data/event_info.binary (Traffic Event Text Catalog)
  endian: le
doc: |
  Traffic event metadata table and multilingual text catalog loaded by
  FUN_10494c70 (header) and FUN_104943fc (lazy language region) in
  NavMapPluginMyGlobal.dll (not referenced by TMCClient.dll).
  Verified against A4, A12, F11, and K8 donor cards.
seq:
  - id: event_code_count
    type: u4
    doc: Number of event metadata entries (2048 on all stock cards).
  - id: language_count
    type: u4
    doc: Number of language directory rows including empty-tag terminator.
  - id: event_words
    type: event_word
    repeat: expr
    repeat-expr: event_code_count
  - id: languages
    type: language_entry(_index.as<s4>)
    repeat: expr
    repeat-expr: language_count
types:
  event_word:
    seq:
      - id: raw
        type: u2
    instances:
      quantifier_type:
        value: raw & 0xff
        doc: Quantifier type (0..12, or 0xff for none).
      chapter:
        value: (raw >> 8) & 0xff
        doc: Catalog chapter number (0xff marks missing chapter / skipped intake).
      is_unmapped:
        value: raw == 0xffff
  language_entry:
    params:
      - id: idx
        type: s4
    seq:
      - id: tag
        type: strz
        size: 4
        encoding: ASCII
        doc: 3-letter ISO 639-2 tag NUL-padded to 4 bytes, or empty string on terminator.
      - id: options
        type: u4
        doc: Low byte is variant count per event (read via ldrsb in 0x104927fc / 0x10494650); upper bytes (0x7f00 on A12/F11/K8, 0 on A4) are unread by NavMapPluginMyGlobal.dll.
      - id: body_offset
        type: u4
        doc: Absolute file offset of language body (or file size on terminator).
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
        type: language_body(_parent.event_code_count, variant_count)
        io: _root._io
        if: not is_terminator
  language_body:
    params:
      - id: event_code_count
        type: u4
      - id: variant_count
        type: u4
    seq:
      - id: offsets
        type: u4
        repeat: expr
        repeat-expr: event_code_count * variant_count
        doc: Region-relative byte offsets in event-major order (0xffffffff = absent variant).
      - id: strings
        type: strz
        encoding: UTF-8
        repeat: eos
        doc: Concatenated NUL-terminated UTF-8 strings (first entry may carry a UTF-8 BOM).
    instances:
      string_pool_origin:
        value: event_code_count.as<s8> * variant_count.as<s8> * 4.as<s8>
      string_pool_raw:
        pos: string_pool_origin
        size: _io.size - string_pool_origin.as<s8>
        io: _io
        doc: Raw byte view of the UTF-8 string pool.
