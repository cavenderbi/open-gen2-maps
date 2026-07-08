# SD Card Layout

A compiled or merged SYNC 2 navigation SD card uses a FAT32/exFAT filesystem with specific root metadata files, CID-bound license key, and `Data/` subdirectories.

## Directory Tree

```text
<SD_ROOT>/
├── Version.txt                  # Region, SubRegion, Version, Map date (CRLF, no trailing newline)
├── part_no.txt                  # Part number + region label (ASCII)
├── DONTINDX.MSA                 # Empty media-scanner opt-out marker
├── SdCard.key                   # 256-byte RSA-2048/PKCS#1 v1.5 CID PSN ciphertext
└── Data/
    ├── ac/
    │   └── ac.bin               # Address-coding database
    ├── lmore_data/
    │   ├── adas.binary          # ADASIS v2 DB (11-byte zero stub when absent)
    │   ├── cached_shape_point.binary
    │   ├── common_data.binary   # Global lookup tables (sections 0..9)
    │   ├── data.binary0..N      # Base (0) & CH hierarchy (1..N) graph shards
    │   ├── layer_info.txt       # Compilation date, LOD counts, bounding box, profile names
    │   ├── manifest.txt         # Enabled feature matrix & language/country lists
    │   ├── md5manifest.txt      # Sorted MD5 checksums of all files in lmore_data/
    │   ├── second_index.binary  # 32-byte quadtree cell directory
    │   ├── shapes_attribute.binary
    │   ├── shapes_points.binary
    │   ├── shortcuts.binary     # Counted shortcut step streams
    │   ├── shortcuts_index.binary
    │   └── tables.binary        # 5 canonical Huffman codebooks
    ├── minimap/
    │   └── D1_L{2,4..14}_0.mmd  # 12-level minimap quadtree pyramid
    ├── shortcut_weight/
    │   ├── rcm_eco.xml          # Vehicle group routing style & turn-cost config
    │   └── {c346n,p473,cd4,wolverine4,wolverine5,wolverine6,bev,p375,wolverine,cmax,c520}{eco,acc}_weight.binary
    ├── tmdb/
    │   ├── category_tree_wolverine_<suffix>.map
    │   ├── poi_<suffix>.dict
    │   ├── poi_data_<suffix>.tmdb
    │   ├── poi_in_state_speller_<suffix>.index
    │   ├── poi_near_by_speller_<suffix>.index
    │   ├── poi_phone_name_speller_<suffix>.index
    │   └── <LANG>/*.tmdb        # Per-locale spatial POI indexes (e.g. ENG, FRE, LLT, SPA)
    └── traffic_data/
        ├── compiler-{na,eu,anz}{,1}.tmdb
        ├── event_info.binary
        ├── global_edge_pattern.binary
        └── tmcid_location_info.binary
```

When using `open-sync-maps-kaitai merge`, proprietary donor directories are also copied from the donor card:
- **Required**: `Gracenote/`, `Nuance/`, `Data/junction/`, `Data/Landmark/`, `Data/WCities_Images/` (plus `Data/ac/` and `Data/tmdb/` unless `--keep-compiled-ac` / `--keep-compiled-poi` are passed).
- **Optional**: `Data/Images/`.

## Root Metadata Files

### `Version.txt`
Written by `SyncCardPackager.writeVersionTxt` using literal `\r\n` line endings and **no trailing newline**:
```text
Region=NA
SubRegion=NA_UC
Version=OSM1
Map=20120813
```

### `part_no.txt`
Written by `SyncCardPackager.writePartNoAndOptOut` as `<partNumber> <regionLabel>` (e.g., `OSM-COMPILED-000001 US-NORTH`).

### `lmore_data/md5manifest.txt`
Written last by `SyncCardPackager.writeMd5Manifest`. Contains sorted `<md5_hex>  ./<relative_path>` lines for every file in `Data/lmore_data/`, including a placeholder entry for `./md5manifest.txt` hashed with the empty-string MD5 (`d41d8cd98f00b204e9800998ecf8427e`).

## `SdCard.key` CID Binding

- **Schema**: [`schemas/sdcard_key.ksy`](../../schemas/sdcard_key.ksy)
- **Codec**: `SyncCardPackager.generateSdCardKey(long psnUint32)`

`SdCard.key` is a raw 256-byte **RSA-2048 / PKCS#1 v1.5** ciphertext encrypting the unsigned 32-bit decimal ASCII representation of the SD card's **Product Serial Number (PSN)** from its 128-bit CID register (e.g., PSN `0x9C069B67` → ASCII `"2617678695"`), using the head unit's embedded RSA public modulus (`e = 0x10001`).

### Reading Your SD Card's PSN

Because USB Mass Storage card readers do not pass through SDMMC `SEND_CID` commands, use a native SD host:
- **Linux built-in MMC/SD slot**:
  ```bash
  cat /sys/block/mmcblk0/device/cid
  # Extract the 32-bit PSN field (bytes 9..12 of the 16-byte CID, hex chars 18..25)
  ```
- **Android / Microcontroller**: Read the 16-byte CID register via Android `StorageVolume`/root shell or an Arduino/ESP32 SPI SD sketch, then pass `--psn 0x<PSN>` to `open-sync-maps-kaitai gen-key`, `compile`, or `merge`.
