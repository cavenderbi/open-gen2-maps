# Testing with CERF and Unicorn

`open-sync-maps` validates binary compatibility at three levels:
1. **JUnit + Kaitai Struct tests** (`gradle -p java test`) — verifies round-trip serialization and schema conformance against [`schemas/*.ksy`](../../schemas/).
2. **Unicorn ARM pre-boot probes** — executes the real compiled ARMv4/Thumb functions from `NavMapPluginMyGlobal.dll` directly in Python/Unicorn without booting a full WinCE image.
3. **CERF headless WinCE emulation** — runs the full SYNC 2 shell (`Nav.swf` + `NavMapPluginMyGlobal.dll`) against compiled SD cards to verify rendering, address search, POI search, routing, and turn-by-turn guidance.

## 1. Unicorn ARM Pre-Boot Probes

A deterministic Unicorn + Capstone ARM harness loads `NavMapPluginMyGlobal.dll` with WinCE DLL imports replaced by per-import trampolines, allowing direct native verification of:
- `InitEngine` (`0x1003FE50`) with `resource_plugin.bin`
- `ShapePoint_DecodeChunkPoints` (`0x103c242c`) on compiled `shapes_points.binary` extents
- `shapes_attribute.binary` (`0x103c1438` / `0x103cd200`), `poi_data_*.tmdb` (`0x10610398` / `0x10612780`), and `ac.bin` lookups
- Routing cost and turn-restriction evaluation against compiled `data.binary*` shards

> **Prerequisite:** Unicorn probes require a local copy of the SYNC 2 DLLs (e.g., `NavMapPluginMyGlobal.dll` from `EA5T-14F657-AG`) placed in the gitignored `samples/` directory.

## 2. Headless CERF Verification

CERF (Windows CE Runtime Environment) boots the stock `EA5T-14D544-BA` firmware image with `EA5T-14F657-AG` navigation software installed on a disposable NAND image:

1. **Provisioning**: The navigation applet requires three DataManager values (`InboundDiag.NavAppEnabled = 1`, `Provisioning.NavInstalled = 1`, `ApplicationSettings.NavUnlocked = 1`), supplied by the CERF As-Built profile, the `EA5T-14F657-AG` installer, and the disposable NAND fixture.
2. **SD Card Mounting**: Mount the compiled or merged SD card directory into CERF's emulated SD slot with a matching `SdCard.key` (PSN matching the emulated CID).
3. **Startup & Trace Diagnostics**: Trace `NavMapPluginMyGlobal.dll` startup, file opens (`/LLT/0.tmdb`, `/ENG/*.tmdb`, `ac.bin`, `lmore_data/*`), and VMCU IPC route telemetry (`0x02000178`, `0x02000176`, `0x02000174`).
4. **End-to-End Headless Checks**:
   - **Minimap**: Verify `D1_L2_0.mmd`–`D1_L14_0.mmd` tile rendering, zoom levels, and UTF-8 road/area labels.
   - **Address & POI Search**: Query cities, streets, intersections, Group 13 house numbers, and POI categories/spellers.
   - **Routing & Guidance**: Compute routes across `data.binary0..N` + `shortcuts.binary`, feed simulated GPS coordinates, and verify turn-by-turn maneuvers, roundabout cues, and guidance completion.
