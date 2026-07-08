meta:
  id: lmore_tables
  title: Wolverine lmore_data/tables.binary (5 Canonical Huffman Codebooks)
  endian: le
doc: |
  Canonical Huffman codebook file read by 0x103a14d8 (hard-coded 5 tables) ->
  0x103a130c, cached at 0x10955188 via 0x103b5330. Decoded via 0x103ade18:
  Table 3 serves uncompressed road headers; Table 4 serves compressed road headers.
seq:
  - id: tables
    type: huffman_table
    repeat: expr
    repeat-expr: 5
types:
  huffman_table:
    seq:
      - id: n_buckets
        type: u4
      - id: n_symbols
        type: u4
      - id: symbol_stride
        type: u4
      - id: sentinel_index
        type: u4
      - id: buckets
        type: huffman_bucket
        repeat: expr
        repeat-expr: n_buckets
      - id: symbols
        size: symbol_stride
        repeat: expr
        repeat-expr: n_symbols
  huffman_bucket:
    seq:
      - id: first_code
        type: u4
        doc: Smallest left-aligned 32-bit canonical Huffman code in this bucket.
      - id: bit_len_and_base
        type: u4
    instances:
      bit_length:
        value: bit_len_and_base & 0xff
      symbol_base:
        value: bit_len_and_base >> 8
