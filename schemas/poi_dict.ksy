meta:
  id: poi_dict
  title: Wolverine Data/tmdb POI Character-to-Symbol-ID Dictionary (poi_*.dict)
  file-extension: dict
  endian: le
doc: |
  Confirmed binary dictionary format for Data/tmdb/poi_nauc.dict (A4, A12) and
  Data/tmdb/poi_anz.dict (K8), read by NavMapPluginMyGlobal.dll FUN_10443144.

  Stores a 4-byte remaining body size followed by [NUL-terminated UTF-8 character]
  [u4 symbol_id] entries in strictly ascending Unicode codepoint order, forming a
  1..N bijection used by speller trie labels.
seq:
  - id: body_size
    type: u4
    doc: Byte length of remaining entries (equals file size - 4).
  - id: body
    size: body_size
    type: dict_body
types:
  dict_body:
    seq:
      - id: entries
        type: dict_entry
        repeat: eos
  dict_entry:
    seq:
      - id: character
        type: strz
        encoding: UTF-8
        doc: Single UTF-8 encoded Unicode codepoint (1..4 bytes before NUL).
      - id: symbol_id
        type: u4
        doc: 1-based speller symbol ID assigned to this character.
