meta:
  id: lmore_shapes_attribute_zlib
  title: Wolverine lmore_data/shapes_attribute.binary Compressed Slice Wrapper
  endian: le
  imports:
    - lmore_shapes_attribute
doc: |
  Wraps a single zlib-compressed shapes_attribute.binary extent addressed by
  (attr_offset, attr_length) in second_index.binary.
seq:
  - id: body
    size-eos: true
    process: zlib
    type: lmore_shapes_attribute
