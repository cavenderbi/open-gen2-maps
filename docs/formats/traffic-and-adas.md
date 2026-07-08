# Traffic Data & ADAS (`Data/traffic_data/` & `adas.binary`)

## 1. Header Metadata Block

- **SD Card Paths**:
  - `Data/traffic_data/compiler-{na,eu,anz}{,1}.tmdb` (SC spatial speed databases)
  - `Data/traffic_data/global_edge_pattern.binary` (96-slot quarter-hour speed profiles)
  - `Data/traffic_data/tmcid_location_info.binary` (TMC location tables)
  - `Data/traffic_data/event_info.binary` (TMC event catalog)
  - `Data/traffic_data/supp_info.binary` (optional supplementary TMC text, F11/K8)
  - `Data/traffic_data/TMCProvider.bin` (RSA-1024 encrypted SQLite DB, F11/K8)
  - `Data/lmore_data/adas.binary` (Electronic Horizon / ADASIS v2 database)
- **Kaitai Schemas**:
  - [`schemas/traffic_sc.ksy`](../../schemas/traffic_sc.ksy)
  - [`schemas/traffic_pattern.ksy`](../../schemas/traffic_pattern.ksy)
  - [`schemas/traffic_tmc.ksy`](../../schemas/traffic_tmc.ksy)
  - [`schemas/traffic_event.ksy`](../../schemas/traffic_event.ksy)
  - [`schemas/traffic_supp.ksy`](../../schemas/traffic_supp.ksy)
  - [`schemas/tmc_provider.ksy`](../../schemas/tmc_provider.ksy)
  - [`schemas/lmore_adas.ksy`](../../schemas/lmore_adas.ksy)
- **Java Codecs**:
  - [`TrafficDataBuilder.java`](../../java/src/main/java/org/opensyncmaps/compiler/traffic/TrafficDataBuilder.java)
  - [`SyncCardPackager.java`](../../java/src/main/java/org/opensyncmaps/compiler/card/SyncCardPackager.java) (`writeDynamicSpeedTrafficData`, `writeAdasAbsent`)
- **Endianness / Compression**: Little-endian headers; MSB-first bitfields inside `adas.binary` (`lmore_adas.ksy`) and SC edge references (`traffic_sc.ksy`).
- **Status**: All 7 formats fully specified in `.ksy`; `open-sync-maps` emits valid empty DynamicSpeed/TMC files and an 11-byte `adas.binary` stub by default.

## 2. Purpose & Role in Navigation

- **`Data/traffic_data/`**: Supplies **DynamicSpeed** historical quarter-hour speed profiles (`global_edge_pattern.binary` + `compiler-*.tmdb` spatial SC mapping) and **TMC** live traffic event/location decoding (`tmcid_location_info.binary`, `event_info.binary`).
- **`lmore_data/adas.binary`**: Supplies **ADASIS v2 / Electronic Horizon** road attributes (`MD`, `SG`, `ST`, lane counts, speed limits, access masks) streamed over `VNISending.dll` (`Electronic_Horizon_Send`) on EU (`F11`) builds.

## 3. High-Level Container Layout

```mermaid
flowchart LR
    SC["compiler-*.tmdb<br/>0xFEDMT 'SC' Spatial TMDB"] -->|"tile_id + edge_slot"| PAT["global_edge_pattern.binary<br/>96-slot 15-min Speed Profiles"]
    TMC["tmcid_location_info.binary"] -->|"event_code"| EV["event_info.binary<br/>2048 codes + UTF-8 strings"]
    ADAS["lmore_data/adas.binary<br/>u4 count + u4[] offsets +<br/>7B header + bitfield records"] -->|"calendar_base + varint"| CD["common_data.binary<br/>Section 1 Calendars"]
```

## 4. Record & Bit-Field Tables

### `compiler-*.tmdb` (`traffic_sc.ksy`) & `global_edge_pattern.binary` (`traffic_pattern.ksy`)

- `compiler-*.tmdb` shares the 30-byte `0xFEDMT` envelope (`tmdb_container.ksy`) with `feature_entry.name = "SC"`, `record_a` microdegree bounds, `feature_prologue` (`249B` end offset), bulk SC records (points, mappings, leading & compact edge references), `SpatialIndexTwoLevel` trailing directory, and 16-byte MD5 footer.
- `global_edge_pattern.binary` stores 96-slot (`15-minute`) speed profile tuples and per-tile `PatternEdgeSpec` arrays (up to `2047` edges per tile).

### `tmcid_location_info.binary` & `event_info.binary` (Empty Stubs)

| File | Layout | Empty Stub Written by `SyncCardPackager` |
| --- | --- | --- |
| `tmcid_location_info.binary` | `[u4 blobLen][u4 tableCount]...` | 28 bytes (`blobLen=24, tableCount=1, 0xFFFFFFFF, 0, locCount=1, 0xFFFFFFFF, 0`). |
| `event_info.binary` | `[u4 codeCount][u4 dirCount][u2×2048][dirEntries][strings]` | `4116` bytes (`2048` × `0xFFFF` unmapped codes + 1 terminator dir entry). |

### `lmore_data/adas.binary` (`lmore_adas.ksy`)

| Offset | Size / Bits | Field | Encoding / Notes |
| --- | --- | --- | --- |
| `0x00` | `4B` (`u4`) | `record_count` | Number of ADAS records (`0` on absent stub, `422,180` on F11). |
| `0x04` | `4*record_count` | `record_offsets` | Absolute file offsets of each `adas_record`. |
| `+0x00` | `4B` (`u4`) | `calendar_base` | Base added to `common_data.binary` Section 1 calendar varints. |
| `+0x04` | `1B` (`u1`) | `map_provider` | ADASIS v2 Table 23 provider (`1` = Navteq on F11; `0` on stub). |
| `+0x05` | `1B` (`u1`) | `map_year_offset` | Compilation year minus `2000`. |
| `+0x06` | `1B` (`u1`) | `map_quarter_offset` | Compilation quarter minus `1`. |

**Decoded Example (`adas.binary` absent stub)**:
`SyncCardPackager.writeAdasAbsent` writes `11` zero bytes: `record_count = 0` (`4B`) + `adas_header` (`7B` all zeros).

## 5. Cross-File References & Invariants

- **Calendar Base**: Populated `adas.binary` records reference `common_data.binary` Section 1 calendars offset by `adas_header.calendar_base`.
- **SC Tile Mapping**: `compiler-*.tmdb` SC records reference `global_edge_pattern.binary` tile/edge slots.
- **TMC Keying**: `TMCProvider.bin` (donor-only on F11/K8) decrypts via CryptoAPI RSA-1024 to an SQLite database containing `tmc_keys` and `tmc_provider`.

## 6. Known Gaps / Unpopulated Fields

- **OSM Compilation**: `CardCompilerPipeline` emits valid empty stubs for `Data/traffic_data/*` and `adas.binary` because OSM does not provide proprietary TMC location tables, historical probe speeds, or ADASIS v2 curvature/slope telemetry.
- **Geometric ADASIS Profiles**: Slope (Profile 8), Curvature (Profile 4), and Heading Change (Profile 1) reside in `shapes_attribute.binary` (`f11_bit9_extension`), not `adas.binary`.
