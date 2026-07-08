meta:
  id: lmore_cached_shape_point
  title: Wolverine lmore_data/cached_shape_point.binary Single Record
  endian: le
  imports:
    - bigend128_u
doc: |
  Single unsharded geometry cache record at byte offset [road + 0x3c] in
  cached_shape_point.binary (opened on navCore + 0x40, read by 0x103b5764).
  Coordinates are 1e-5 degree ticks decoded as (uint32(base_lat + dx), uint32(base_lon + dy))
  with 32-bit wraparound; reversed when (road_key_ordinal & 0x8000) == 0.
seq:
  - id: stream_len
    type: u2
  - id: point_count
    type: u2
  - id: stream
    size: stream_len
    type: point_stream(point_count)
types:
  point_stream:
    params:
      - id: point_count
        type: u2
    seq:
      - id: base_lat
        type: u4
      - id: base_lon
        type: u4
      - id: deltas
        type: point_delta
        repeat: expr
        repeat-expr: point_count
  point_delta:
    seq:
      - id: dx
        type: bigend128_u
      - id: dy
        type: bigend128_u
