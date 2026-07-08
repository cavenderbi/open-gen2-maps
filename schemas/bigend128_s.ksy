meta:
  id: bigend128_s
  title: Wolverine signed big-endian base-128 varint (0x103ab3cc)
  endian: be
doc: |
  Signed sign-magnitude big-endian base-128 integer from NavMapPluginMyGlobal.dll 0x103ab3cc.
  Byte 0:
  - Bit 7 (0x80): 1 = final byte, 0 = continuation bytes follow
  - Bit 6 (0x40): 1 = negative magnitude
  - Bits 5..0 (0x3f): top 6 bits of magnitude
  Subsequent bytes (while prev bit 7 == 0):
  - Bit 7 (0x80): 1 = final byte
  - Bits 6..0 (0x7f): next 7 bits of magnitude
seq:
  - id: first
    type: u1
  - id: tail
    type: tail_group
    repeat: until
    repeat-until: _.is_last
    if: (first & 0x80) == 0
types:
  tail_group:
    seq:
      - id: raw
        type: u1
    instances:
      is_last:
        value: (raw & 0x80) != 0
      val:
        value: raw & 0x7f
instances:
  is_negative:
    value: (first & 0x40) != 0
  first_val:
    value: first & 0x3f
  tail_len:
    value: "(first & 0x80) != 0 ? 0.as<s4> : tail.size.as<s4>"
  magnitude:
    value: >-
      (tail_len == 0
        ? first_val
        : (first_val << (7 * tail_len))
          + tail[tail_len - 1].val
          + (tail_len >= 2 ? (tail[tail_len - 2].val << 7) : 0)
          + (tail_len >= 3 ? (tail[tail_len - 3].val << 14) : 0)
          + (tail_len >= 4 ? (tail[tail_len - 4].val << 21) : 0)
          + (tail_len >= 5 ? (tail[tail_len - 5].val << 28) : 0)
          + (tail_len >= 6 ? (tail[tail_len - 6].val << 35) : 0)
          + (tail_len >= 7 ? (tail[tail_len - 7].val << 42) : 0)
      )
  value:
    value: "is_negative ? -magnitude : magnitude"
