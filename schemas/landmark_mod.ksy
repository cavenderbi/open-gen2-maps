meta:
  id: landmark_mod
  title: Wolverine Data/Landmark/landmark.mod
  endian: le
doc: |
  Concatenated 3D landmark model records indexed by landmark.idx leaf records
  (mod_offset, mod_length). Verified across 100% of A4 (2,661 models /
  1,559,808 vertices), A12 (3,392 models / 2,196,537 vertices), and K8
  (1,164 models / 883,938 vertices) donor SD cards (7,217 models / 4,640,283
  vertices total, 0 fallback bytes).

  Each outer record consists of:
    - name_len (u4 LE), ASCII NUL-terminated name (name_len bytes)
    - payload_len (u4 LE), Protocol Buffers wire-format payload (payload_len bytes)

  Native TnMapModelData::Data::MergePartialFromCodedStream
  (NavMapPluginMyGlobal.dll!0x1025439c, NavMapPluginMyEarly.dll!0x104ca4a8):
    - 1 (wire_type 0, uint64): landmark_id (matches landmark.idx leaf landmark_id)
    - 2 (wire_type 0, signed32 sign-extended): latitude in 1e-5 degree ticks
    - 3 (wire_type 0, signed32 sign-extended): longitude in 1e-5 degree ticks
    - 4 (wire_type 0, int32): constant 1 across all 7,217 observed models
    - 5..7 (wire_type 0, int32): constant 0 across all 7,217 observed models
    - 8 (wire_type 0, int32): vertex_count (matches count of field-11 records)
    - 9 (wire_type 0, int32): png_length (matches byte length of field 10)
    - 10 (wire_type 2, length-delimited): embedded PNG texture (128x128 RGB/RGBA/Indexed
      across A4/A12/K8; 1x 256x256 RGB on A4)
    - 11 (wire_type 2, repeated): nested TnMapModelData::Vertex message
      (NavMapPluginMyGlobal.dll!0x102539c8 -> 0x10253568, MyEarly!0x104c96d4)
    Any other tag calls WireFormat::SkipField (0x1047cfe4) and never occurs on stock cards.

  Native TnMapModelData::Vertex::MergePartialFromCodedStream (0x10253568):
    - Schema supports fields 1..8 (all wire_type 5, IEEE float32/fixed32).
    - All 4,640,283 stock vertices populate fields 1..5 (25 bytes: pos x,y,z + uv u,v);
      fields 6..8 are unpopulated on all 3 cards; vertex_count is always divisible by 3.
seq:
  - id: records
    type: model_record
    repeat: eos
types:
  model_record:
    seq:
      - id: name_len
        type: u4
      - id: name
        type: strz
        size: name_len
        encoding: ASCII
      - id: len_payload
        type: u4
      - id: payload
        size: len_payload
        type: model_payload
  model_payload:
    seq:
      - id: fields
        type: wire_field
        repeat: eos
  leb128_u:
    doc: Standard Protocol Buffers little-endian base-128 unsigned varint.
    seq:
      - id: groups
        type: group
        repeat: until
        repeat-until: not _.has_more
    types:
      group:
        seq:
          - id: raw
            type: u1
        instances:
          has_more:
            value: (raw & 0x80) != 0
          val:
            value: raw & 0x7f
    instances:
      len:
        value: groups.size
      value:
        value: >-
          groups[0].val
          + (len >= 2 ? (groups[1].val << 7) : 0)
          + (len >= 3 ? (groups[2].val << 14) : 0)
          + (len >= 4 ? (groups[3].val << 21) : 0)
          + (len >= 5 ? (groups[4].val << 28) : 0)
          + (len >= 6 ? (groups[5].val << 35) : 0)
          + (len >= 7 ? (groups[6].val << 42) : 0)
          + (len >= 8 ? (groups[7].val << 49) : 0)
          + (len >= 9 ? (groups[8].val << 56) : 0)
          + (len >= 10 ? (groups[9].val << 63) : 0)
  wire_field:
    doc: |
      Top-level TnMapModelData::Data protobuf field (MyGlobal!0x1025439c):
        - wire_type 0: fields 1 (landmark_id, uint64), 2..3 (lat/lon e5, sint32/int32),
          4 (=1), 5..7 (=0), 8 (vertex_count), 9 (png_length).
        - wire_type 2: field 10 (png_bytes) or field 11 (repeated Vertex message).
    seq:
      - id: key
        type: leb128_u
      - id: varint_value
        type: leb128_u
        if: wire_type == 0
      - id: len_delim_len
        type: leb128_u
        if: wire_type == 2
      - id: png_bytes
        size: len_delim_len.value
        if: wire_type == 2 and field_number == 10
      - id: vertex
        size: len_delim_len.value
        type: vertex_record
        if: wire_type == 2 and field_number == 11
    instances:
      field_number:
        value: key.value >> 3
      wire_type:
        value: key.value & 7
      signed32_value:
        value: "wire_type == 0 ? ((varint_value.value & 0x7fffffff) - ((varint_value.value & (1 << 31)) != 0 ? (1 << 31) : 0)) : 0"
        doc: Signed 32-bit interpretation of wire_type 0 varint (used for fields 2..9).
  vertex_record:
    doc: Nested Vertex message (fields 1..8 defined as wire_type 5 float32; 1..5 populated in stock).
    seq:
      - id: fields
        type: vertex_field
        repeat: eos
  vertex_field:
    doc: |
      Nested TnMapModelData::Vertex protobuf field (MyGlobal!0x10253568, MyEarly!0x104c96d4):
      all schema fields 1..8 use wire_type 5 (32-bit IEEE float32). Stock cards populate
      fields 1..3 (pos x,y,z) and 4..5 (uv u,v).
    seq:
      - id: key
        type: leb128_u
      - id: value_f4
        type: f4
        if: wire_type == 5
    instances:
      field_number:
        value: key.value >> 3
      wire_type:
        value: key.value & 7
