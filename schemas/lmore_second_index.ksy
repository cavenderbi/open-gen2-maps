meta:
  id: lmore_second_index
  title: Wolverine lmore_data/second_index.binary
  endian: le
doc: |
  Flat array of 32-byte records indexing spatial quadtree cells into
  data.binary<family>, shapes_points.binary, and shapes_attribute.binary.
  Level/family 0 pages 400-row blocks (0x103bb534); non-base families >= 1
  compact into memory in 0x103bae0c. Verified against 100% of A12 (330,134),
  A4 (211,799), and F11 (713,513) records.
seq:
  - id: records
    type: index_record
    repeat: eos
types:
  index_record:
    seq:
      - id: key_lo
        type: u4
      - id: key_hi
        type: u4
      - id: data_offset
        type: u4
        doc: Byte offset in data.binary<family>.
      - id: data_length
        type: u4
        doc: Shard byte length in data.binary<family> (0 indicates empty quadtree cell).
      - id: shapes_offset
        type: u4
        doc: Byte offset in shapes_points.binary (nonzero on family 0 only).
      - id: shapes_length
        type: u4
      - id: attr_offset
        type: u4
        doc: Byte offset of zlib stream in shapes_attribute.binary (nonzero on family 0 only).
      - id: attr_length
        type: u4
    instances:
      depth:
        value: key_lo & 0x3f
        doc: Quadtree bisection depth (bits 5..0; 1..17 on A4/A12, 1..18 on F11).
      family:
        value: (key_hi >> 26) & 0xf
        doc: 4-bit hierarchy family / data.binary<N> file selector (bits 61..58; masked out by 0x10944110).
      reserved_top2:
        value: (key_hi >> 30) & 0x3
        doc: Top bits 63..62 (masked out by 0x10944110; always 0 on A4/A12/F11).
      key_hi_masked:
        value: key_hi & 0x03ffffff
        doc: Quadtree path levels 1..13 (2 bits per level MSB-first down from bit 25).
      is_empty:
        value: data_length == 0 and shapes_length == 0 and attr_length == 0
