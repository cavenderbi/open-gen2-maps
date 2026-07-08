meta:
  id: lmore_shortcuts_stream
  title: Wolverine lmore_data/shortcuts.binary Single Path Stream
  endian: le
  imports:
    - bigend128_u
doc: |
  Single counted path-step stream in shortcuts.binary at absolute byte offset
  shard.shortcut_base_offset + compressed_road.field_0x78 (loaded by 0x103ae0b4).
seq:
  - id: step_count
    type: bigend128_u
  - id: steps
    type: u1
    repeat: expr
    repeat-expr: step_count.value
