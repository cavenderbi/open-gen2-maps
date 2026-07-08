meta:
  id: shortcut_weight
  title: Wolverine Data/shortcut_weight/*_weight.binary Flat Weight Array
  endian: le
doc: |
  Flat little-endian unsigned 16-bit integer (u2le) routing-cost weight array
  stored in Data/shortcut_weight/<profile>{eco,acc}_weight.binary.
  No header or footer exists; entries run contiguously from byte 0 to EOF
  (odd entry counts such as A12's 12,024,463 entries are valid).

  Addressing:
  - Non-base graph shards (lmore_data/data.binary1..12) declare a contiguous
    block [weight_start_entry, weight_start_entry + weight_entry_count) in their
    nonbase_preamble; compressed road headers supply local_index (u2le),
    addressing global entry (weight_start_entry + local_index) at byte offset
    2 * (weight_start_entry + local_index) (verified via 0x104e2858).

  Native consumer signed vs unsigned / high-bit semantics (doc 09, 0x104e33a0,
  0x104e3638, 0x104e36cc, 0x104e37c4):
  - On disk, each word is an unsigned 16-bit scalar (not a 1+15 bitfield).
  - Warm cache lookup (0x104e33a0) sign-extends the cached 16-bit word as s2le
    (-32768..32767). Because 0x104e3638 tests `(int)cached <= 0`, any word
    with bit 15 set (raw_word >= 32768, seen 13,659 times in A4 BEV ECO up to
    65522) or raw_word == 0 triggers a cold block reload and returns the
    unsigned u2le value via `(uint)*(ushort *)`, which 0x104e36cc / 0x104e37c4
    then consume as a positive integer (e.g. A4 BEV 64023 -> 7, 65522 -> 8).
seq:
  - id: entries
    type: u2
    repeat: eos
    doc: Flat array of little-endian unsigned 16-bit weight entries.
instances:
  entry_count:
    value: entries.size
types:
  weight_entry:
    doc: |
      Single 2-byte weight entry with native signed/high-bit interpretation
      from NavMapPluginMyGlobal.dll (0x104e33a0 / 0x104e3638 / 0x104e36cc).
    seq:
      - id: raw_word
        type: u2
        doc: Little-endian unsigned 16-bit weight word (0..65535).
    instances:
      high_bit_set:
        value: (raw_word & 0x8000) != 0
        doc: |
          Bit 15 (MSB of u2le word). When set (32768..65535, observed 13,659
          times in A4 beveco_weight.binary), warm-cache s2le sign-extension
          yields a negative int, forcing 0x104e3638 to reload and return the
          full unsigned 16-bit value.
      low_15:
        value: raw_word & 0x7fff
        doc: |
          Low 15 bits (bits 14..0). Exposed for bit-level inspection only;
          native consumers do NOT mask off bit 15 during cost calculation.
      signed_word:
        value: "((raw_word.as<s4> ^ 0x8000) - 0x8000).as<s2>"
        doc: |
          Signed 16-bit (s2le) interpretation matching warm-cache read
          0x104e33a0 (`(int)*(short *)`).
      triggers_cache_reload:
        value: raw_word == 0 or high_bit_set
        doc: |
          True when 0x104e33a0 returns <= 0 (raw_word == 0 or bit 15 set),
          causing 0x104e3638 to bypass the warm hit and reload the block.
      is_zero:
        value: raw_word == 0
        doc: Zero entry (0x104e36cc returns 0x7fffffff if ever returned as 0).
      is_u16_max:
        value: raw_word == 65535
        doc: Maximum 16-bit value 0xffff (unobserved on stock A4/A12/K8 arrays).
  weight_block:
    params:
      - id: num_entries
        type: u4
    doc: |
      Contiguous shard weight block of `num_entries` weight_entry records,
      addressed at byte offset `2 * weight_start_entry` via lmore_data_shard
      nonbase_preamble.
    seq:
      - id: entries
        type: weight_entry
        repeat: expr
        repeat-expr: num_entries
