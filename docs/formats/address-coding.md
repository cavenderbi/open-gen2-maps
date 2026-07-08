# Address Coding Database (`ac.bin`)

## 1. Header Metadata Block

- **SD Card Path**: `Data/ac/ac.bin`
- **Kaitai Schema**: [`schemas/ac_bin.ksy`](../../schemas/ac_bin.ksy)
- **Java Codecs**:
  - [`AcBinBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/ac/AcBinBuilder.java)
  - [`AcTrieBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/ac/AcTrieBuilder.java)
  - [`AcVarints.java`](../../java/src/main/java/org/opensyncmaps/compiler/ac/AcVarints.java)
  - [`ExternalAcAccumulator.java`](../../java/src/main/java/org/opensyncmaps/compiler/ac/ExternalAcAccumulator.java)
  - [`GlobalDictionaryBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/ac/GlobalDictionaryBuilder.java)
- **Endianness / Compression**: Little-endian headers and fixed records; big-endian custom `v15_be` / `v22_be` varints (`AcVarints`); uncompressed paged container with per-section CRC-32.
- **Status**: Fully decoded and compiled (multi-state, >253 auto-coarsening, intersections, and Group 13 house points verified in CERF).

## 2. Purpose & Role in Navigation

`Data/ac/ac.bin` is the **Address Coding** database used by SYNC 2's destination-entry UI:
- Resolves Country → State → City → Street / Postal Code / Intersection / House Number.
- Provides breadth-first prefix tries for incremental keyboard/voice autocomplete.
- Maps selected streets and intersections to Lmore `MapRefKey` records (`second_index` record index + local node/owned ordinal) so the routing engine can snap the destination onto the road graph.

## 3. High-Level Container Layout

```mermaid
flowchart LR
    Hdr["28B Header<br/>0xABF7D712, v2.11"] --> SecTbl["Section Table<br/>section_count entries"]
    SecTbl --> S0["Section 0 (Global Admin)<br/>13 Groups (0..12)"]
    SecTbl --> SR["Sections 1..N (Regional)<br/>24 Groups (0..23)"]
    S0 --> S0Trie["Groups 9..12<br/>Country/State/City Tries"]
    SR --> SRTrie["Groups 18..23<br/>City/Postal/Street/Cluster Tries"]
    SR --> SRMap["Groups 0, 2, 3, 13, 16<br/>Streets, MapRefs, Intersections,<br/>House Points, Coords"]
```

## 4. Record & Bit-Field Tables

### File Header (`file_header`, 28 bytes)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `4B` (`u4`) | `magic` | `0xABF7D712`. |
| `0x04` | `2B` (`u2`) | `flags` | Bits `5..4`: `admin_levels` (`2`=state+city, `1`=country); bit `6`: `word_prefix`; bit `7`: `filter_extra_records`; bit `8`: `full_32bit_section_offsets`. |
| `0x06` | `2B` (`u2`) | `names_per_record` | Dataset profile selector (`1`=A4/A12, `3`=F11, `4`=Group 13 house-point mode, `8`=K8). |
| `0x08` | `4B` (`u4`) | `packed_counts` | Bits `7..0`: `section_count` (`<255`); bits `31..8`: `total_records`. |
| `0x0C` | `2B` (`u2`) | `version_major` | Must be `2`. |
| `0x0E` | `2B` (`u2`) | `version_minor` | Must be `11`. |
| `0x10` | `4B` (`u4`) | `build_stamp` | Unix timestamp (seconds). |
| `0x14` | `4B` (`u4`) | `file_size` | Declared total file size in bytes. |
| `0x18` | `4B` (`u4`) | `reserved` | `0`. |

### Section & Group Structure

Each section starts with a 12-byte header (packed index+count, payload CRC-32, `city_id_base`), followed by `13` group descriptors (Section 0) or `24` group descriptors (Sections `>= 1`), and `(page_count + 1)` 8-byte page index entries ending with `(section_byte_size, 0)`.

| Section | Groups | Key Contents |
| --- | --- | --- |
| **Section 0** | `0..4`, `5` | `0` Country (12B), `1` State (24B), `2` City slots, `3` Cluster dir, `4` Nearby cities (`<=10 v22_be`), `5` `<u16, u16>` city alias pairs. |
| **Section 0** | `6..12` | `6` Global synonym/fragment dictionary, `7` Global name lists, `8` Display strings, `9..11` Admin dir (`8B <iI>`), `12` Admin/city trie. |
| **Regional (`>= 1`)** | `0..12` | `0` Streets, `1` Highways, `2` `MapRefKey` runs, `3` Intersections, `5..6` Name→street & variants, `7..10` Postal/sub-postal, `11..12` Street names. |
| **Regional (`>= 1`)** | `13..23` | `13` House points (14B slotted, active when `names_per_record == 4`), `14..15` Street→point runs, `16` Coordinates (24-bit 12/12 delta * 2 ticks), `17` ASR phonemes, `18..23` Regional search tries. |

**Decoded Example (`flags` & `packed_counts`)**:
`flags = 0x0063` has `admin_levels = (0x63 >> 4) & 0x3 = 2` (State + City) and `word_prefix = true` (`0x40`). `packed_counts = 0x00010002` encodes `section_count = 2` (Section 0 + 1 regional section) and `total_records = 256`.

## 5. Cross-File References & Invariants

- **Lmore Graph Binding**: Regional Group 2 (`regional_map_ref_page`) stores `AcBinBuilder.MapRefKey` entries pointing directly to `(recordIdx, localNodeOrdinal, ownedOrdinal)` in `lmore_data/second_index.binary` and `data.binary0`.
- **Section Limit**: `section_count` is bounded to `<= 254` (`packed_counts & 0xff < 255`); `AcBinBuilder` automatically coarsens clusters when needed to stay within 253 regional sections.
- **Word-Prefix Flag**: `flags` bit 6 (`word_prefix`) must match the `Services/AC/WordPrefix@num` expectation of the head unit profile.

## 6. Known Gaps / Unpopulated Fields

- **Header bits `0..3` & `9..15`**: Bits `0..3` (`0x3` on donor cards) and `9..15` (`0`) have no reader in `NavMapPluginMyGlobal.dll` or `NavMapPluginMyEarly.dll`.
- **Group 4 (Highway Exits)** & **Group 17 (ASR Phonemes)**: Group 4 is read only by `MyEarly` (absent in `MyGlobal`); Group 17 phonemes are not synthesized from OSM.
