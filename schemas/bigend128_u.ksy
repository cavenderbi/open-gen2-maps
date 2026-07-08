meta:
  id: bigend128_u
  title: Wolverine unsigned big-endian base-128 varint (0x103ab394)
  endian: be
doc: |
  Unsigned big-endian base-128 integer used across Ford SYNC 2 (Wolverine) lmore_data files.
  Continuation bit convention is inverted relative to standard LEB128/VLQ:
  - Bit 7 clear (0x00..0x7f): more bytes follow
  - Bit 7 set   (0x80..0xff): final byte (low 7 bits are LSB)
  Verified against NavMapPluginMyGlobal.dll 0x103ab394.
seq:
  - id: groups
    type: group
    repeat: until
    repeat-until: _.is_last
types:
  group:
    seq:
      - id: raw
        type: u1
    instances:
      is_last:
        value: (raw & 0x80) != 0
      val:
        value: raw & 0x7f
instances:
  len:
    value: groups.size
  value:
    value: >-
      groups[len - 1].val
      + (len >= 2 ? (groups[len - 2].val << 7) : 0)
      + (len >= 3 ? (groups[len - 3].val << 14) : 0)
      + (len >= 4 ? (groups[len - 4].val << 21) : 0)
      + (len >= 5 ? (groups[len - 5].val << 28) : 0)
      + (len >= 6 ? (groups[len - 6].val << 35) : 0)
      + (len >= 7 ? (groups[len - 7].val << 42) : 0)
      + (len >= 8 ? (groups[len - 8].val << 49) : 0)
    doc: Decoded unsigned integer value (supports up to 56-bit / 8-byte encodings).
