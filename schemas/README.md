# Kaitai Struct Schemas (`schemas/*.ksy`)

Formal binary format specifications for Ford SYNC 2 (Wolverine) navigation data (`minimap/*.mmd`, `lmore_data/*`, `Data/junction/*`, `Data/shortcut_weight/*`, `Data/ac/*`, `Data/Landmark/*`, `Data/tmdb/*`, `Data/traffic_data/*`, and `SdCard.key`), verified against `NavMapPluginMyGlobal.dll`, `NavMapPluginMyEarly.dll`, `TMCClient.dll`, `DecryptFile.dll`, and golden donor SD card corpora (`nav-a4-card`, `nav-a12-card`, `nav-f11-card`, `nav-k8-card`).

## Schemas (35 total)

### Core Codecs & Minimap
| Schema | Format / Purpose | Entry Point / Notes |
| --- | --- | --- |
| [`bigend128_u.ksy`](bigend128_u.ksy) | Unsigned inverse big-endian base-128 varint (`0x103ab394`) | Bit 7 (`0x80`) set marks final byte. |
| [`bigend128_s.ksy`](bigend128_s.ksy) | Signed sign-magnitude inverse varint (`0x103ab3cc`) | Byte 0: bit 7 stop, bit 6 sign (`1` = negative). |
| [`minimap_mmd.ksy`](minimap_mmd.ksy) | Minimap quadtree `.mmd` v0.91 (`A4`/`A12`/`K8`, 30B nodes) & v0.92 (34B nodes) | Root + `all_nodes`, `leaf`, `section_record`, nibble-delta `coord_stream` (`next_ring` substreams). |

### `lmore_data/*`
| Schema | Format / Purpose | Entry Point / Notes |
| --- | --- | --- |
| [`lmore_tables.ksy`](lmore_tables.ksy) | `tables.binary` canonical Huffman codebooks | 5 concatenated `huffman_table` blocks (`buckets`, `symbols`). |
| [`lmore_common_data.ksy`](lmore_common_data.ksy) | `common_data.binary` global lookup container | Sections `0..9`: time rules (`0x103b4a74`), calendar ASTs (`100%` 4-card parse), speed table (`0x105b0d1c`), lang lists, admin/postal schemas, shields, flags, endpoint classes (`class_word`). |
| [`lmore_second_index.ksy`](lmore_second_index.ksy) | `second_index.binary` 32-byte quadtree cell table | Bitfields `depth`, `family`, `reserved_top2`, `key_hi_masked`, `is_empty`. |
| [`lmore_data_shard.ksy`](lmore_data_shard.ksy) | `data.binary0..12` graph shard (`is_nonbase` bool param) | Pass `is_nonbase = (family != 0)`. Covers preamble, mixed-width offsets, headers, typed `distance_budget`, unified `flag_bit6`/`flag_bit7`, non-base coords, `owned_bodies(is_nonbase)`, `first_group_span`, and `incident_ref`. |
| [`lmore_shapes_points.ksy`](lmore_shapes_points.ksy) | `shapes_points.binary` geometry extent & chunks | Parses `ref_point_pool` + parameterized `chunk(tag_nonzero)` (`type_byte` bits `0..7` incl. `is_shared_multi_road`). |
| [`lmore_cached_shape_point.ksy`](lmore_cached_shape_point.ksy) | `cached_shape_point.binary` record | Parses `stream_len`, `point_count`, `base_lat`, `base_lon`, delta pairs. |
| [`lmore_shortcuts_stream.ksy`](lmore_shortcuts_stream.ksy) | `shortcuts.binary` counted step stream | `bigend128_u step_count` + `u2` directed step IDs. |
| [`lmore_shortcuts_index.ksy`](lmore_shortcuts_index.ksy) | `shortcuts_index.binary` inverse shortcut index | Outer directory, `directed_keys`, `u3_le` row ends, zlib-decompressed `row_table_data` (`row_slice`). |
| [`lmore_shapes_attribute.ksy`](lmore_shapes_attribute.ksy) | Decompressed `shapes_attribute.binary` body | 3B header, segments & phonemes, recursive `admin_tag_list`, tail helpers, category dispatch (`bit1`, `bit2`, `bit5`, `bit6`, `bit7`, `bit10`, `bit12`), and `f11_bit9_extension` (ADASIS v2 slope/curvature/heading). |
| [`lmore_shapes_attribute_zlib.ksy`](lmore_shapes_attribute_zlib.ksy) | Compressed `shapes_attribute.binary` extent | Zlib-decompresses one `second_index` extent into `lmore_shapes_attribute`. |
| [`lmore_adas.ksy`](lmore_adas.ksy) | `adas.binary` Electronic Horizon / ADASIS v2 database | 11B stub on K8; `422,180` packed bitfield records on F11 (`0x103c0214` / `0x103a2f10`, `0` unread bits). |

### Junction, Weights, Addressing, Landmarks, POI/TMDB, Traffic & Card Auth
| Schema | Format / Purpose | Entry Point / Notes |
| --- | --- | --- |
| [`junction_pkg.ksy`](junction_pkg.ksy) | `Data/junction/*` packages (`PK` v2 EJV/SAR & `GK` v1) | Handles `junction_image.pkg`, `sar_image.pkg`, and F11 `JunctionImage.pkg` (`134,485` PNG records verified). |
| [`shortcut_weight.ksy`](shortcut_weight.ksy) | `Data/shortcut_weight/*_weight.binary` flat `u2le` array | Includes warm/cold high-bit interpretation (`raw_word >= 32768`). |
| [`ac_bin.ksy`](ac_bin.ksy) | `Data/ac/ac.bin` address-coding database | 28B header (`flags` bits `4..8`), sections, `(page_count + 1)` terminal pair, Sec 0 (`0..4`, flat `<u16,u16>` Grp `5`, `6..12`) & Reg (`0..12`, `13` Grp house points, `14..23`) page types. |
| [`landmark_idx.ksy`](landmark_idx.ksy) | `Data/Landmark/landmark.idx` 4-level cascading grid index | 24B header (`word4` cascade depth `0x101a9ce4`), L1..L3 spatial cells (`tag` 10/9/8), 12B L4 leaves; producer companion `bb.db` on A4. |
| [`landmark_mod.ksy`](landmark_mod.ksy) | `Data/Landmark/landmark.mod` 3D landmark protobuf records | Concatenated ASCII names + Protobuf `TnMapModelData::Data` meshes & PNG textures (no `unknown_bytes` fallback). |
| [`poi_dict.ksy`](poi_dict.ksy) | `Data/tmdb/poi_*.dict` speller character-to-symbol table | `[strz UTF-8][u4 symbol_id]` entries. |
| [`poi_category_tree.ksy`](poi_category_tree.ksy) | `Data/tmdb/category_tree_wolverine_*.map` hierarchy & labels | Category IDs, parent/child tree, and per-language UTF-8 labels (`A12`/`K8`). |
| [`poi_speller_index.ksy`](poi_speller_index.ksy) | `Data/tmdb/poi_*_speller_*.index` paged zlib archive | `0xFE46B546` header, `8192`-byte compressed pages, `instate_directory_body`, inner VLQ `speller_trie_block` / `nearby_result_record` postings, trailing MD5/zeroes. |
| [`tmdb_container.ksy`](tmdb_container.ksy) | `Data/tmdb/*.tmdb` (`PI` / `PF` / `SC`) envelope & indexes | `0xFEDMT` header, feature table, section roots, `GridIndexEx` (`locale_language_entry`), `SpatialIndexTwoLevel`, MD5 footer. |
| [`poi_master_record.ksy`](poi_master_record.ksy) | `Data/tmdb/poi_data_{nauc,anz}.tmdb` master DB & records | 14 NAUC / 11 ANZ feature vectors, dicts, inverted index (`max_batch_bytes`), spatial cells, `poi_record_frame`, `DynamicData` (`CB..CH`/`bit0`, `wx_area.version`/`is_ski_area`) & `WideCityData` (`0..15`). |
| [`eu_michelin_desc.ksy`](eu_michelin_desc.ksy) | `config/.../eu_michelin.desc` Michelin guide metadata | 8B header, Sec 1 `attribute.txt` hierarchy (`10001..10003`, `213`/`199` items), Sec 2 `bmpDesc.txt` (`175`/`186` icons). |
| [`pinpoint_bin.ksy`](pinpoint_bin.ksy) | `config/backend_config/cn/pinpoint.bin` China RGC boxes | `49,361` x 20B `[s4 min_lat, min_lon, max_lat, max_lon, u4 flag]` bounding boxes (`FUN_10566458`). |
| [`resource_plugin.ksy`](resource_plugin.ksy) | `Bin(ROW)/{MyGlobal,MyEarly}/resource_plugin.bin` | 32B header (`magic=17`), group descriptors, MIME entries, PNGs, `0xe7` atlases, recursive sub-packages & `IF\x00\x01` fonts. |
| [`poi_sprite_atlas.ksy`](poi_sprite_atlas.ksy) | `0xe7` sprite-atlas metadata & `0xec` PNG trailers | Standalone `0xe7` blobs or `combined_poi_icons.png`/`combined_poi_icon_eu.png` trailers (`+0xd8` IEEE CRC-32, 10B sprites). |
| [`traffic_sc.ksy`](traffic_sc.ksy) | `Data/traffic_data/compiler-*.tmdb` SC speed TMDB | Prologue, bulk SC records (edges/buckets), sized `residuals_raw` 2-level spatial directory, MD5 footer. |
| [`traffic_tmc.ksy`](traffic_tmc.ksy) | `Data/traffic_data/tmcid_location_info.binary` | TMC country/region location tables, node links, and shape deltas. |
| [`traffic_pattern.ksy`](traffic_pattern.ksy) | `Data/traffic_data/global_edge_pattern.binary` | 96-slot quarter-hour speed profiles + per-tile pattern slices. |
| [`traffic_event.ksy`](traffic_event.ksy) | `Data/traffic_data/event_info.binary` | 2,048 event metadata words + NUL-terminated UTF-8 event catalogs (`strings`). |
| [`traffic_supp.ksy`](traffic_supp.ksy) | `Data/traffic_data/supp_info.binary` | Optional TMC supplementary UTF-8 text catalog (`strings`, present on F11 & K8). |
| [`tmc_provider.ksy`](tmc_provider.ksy) | `Data/traffic_data/TMCProvider.bin` RSA-1024 SQLite stream | Concatenated 128B CryptoAPI RSA-1024 PKCS#1v1.5 blocks decrypting to SQLite (`tmc_keys` + `tmc_provider`, F11 & K8). |
| [`sdcard_key.ksy`](sdcard_key.ksy) | `SdCard.key` license ciphertext | 256-byte raw RSA-2048/PKCS1v1.5 CID PSN ciphertext. |

## Regenerating & Testing

```bash
KSC=/home/cavenderbi/.local/share/kaitai-tools/ksc-0.11/kaitai-struct-compiler-0.11/bin/kaitai-struct-compiler
GRADLE=/home/cavenderbi/.gradle/wrapper/dists/gradle-9.6.1-bin/4ticwg1pgcbps2hj28r8so764/gradle-9.6.1/bin/gradle
"$KSC" -I schemas --read-write --target java --java-package org.opensyncmaps.kaitai --outdir java/src/main/java schemas/*.ksy
"$GRADLE" -p java test --info --no-daemon
```
