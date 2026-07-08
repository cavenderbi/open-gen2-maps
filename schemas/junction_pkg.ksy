meta:
  id: junction_pkg
  title: Ford SYNC 2 (Wolverine) Junction Imagery Package (junction_image.pkg / sar_image.pkg / JunctionImage.pkg)
  file-extension: pkg
  endian: le
doc: |
  Container format for Data/junction/ imagery packages verified against
  NavMapPluginMyGlobal.dll, NavMapPluginMyEarly.dll, and all four golden cards
  (7 stock packages across A4, A12, F11, K8; 134,485 records total):
    - PK v2 (80-byte EJV records): junction_image.pkg (A4: 44,894, A12: 49,854, K8: 4,903).
      Header validator 0x10195134, loader 0x101979dc, lookup 0x10195968, compositor 0x10195268.
    - PK v2 (208-byte SAR records): sar_image.pkg (A4: 14,983, A12: 15,587, K8: 1,587).
      Header validator 0x10195134, loader 0x10197fd8, compositor 0x101964a8 / 0x10195ba0.
    - GK v1 (16-byte GJV records): JunctionImage.pkg (F11: 2,677).
      Loader 0x10192ac8, lookup 0x10192374, key builder 0x10192788.

  Consumer behavior across DLL versions:
    - NavMapPluginMyGlobal.dll dispatches by maneuver packet type (0x1013cd5c):
      type 4 opens junction/junction_image.pkg + junction/sar_image.pkg (0x101986b0, PK v2);
      type 2 opens junction//junctionimage.pkg (0x101930c0, GK v1);
      types 5/6/7 open legacy "PARK" v0x10/0x11 containers (0x10190ee8 -> 0x10190398).
    - NavMapPluginMyEarly.dll (0x1027c7e0 -> 0x1027be60 / 0x1027c2e0) opens
      Junction//JunctionImage.pkg and Junction//SAR_Image.pkg via 0x1027a108, requiring
      PK version==1 only and 32-byte directory records indexed by integer ID (%d).

  Route filename matching (MyGlobal!0x105059a8 -> 0x101975f8 -> 0x1019553c):
    Road attribute B/C/E records supply %MN (descriptor 34=EJV scene, 25=SAR) and %EA
    arrow target. Formatter 0x1019553c strips the extension at '.', uppercases ASCII, and
    joins scene + '_' + target into 64-byte buffers for CRC32 binary search (0x101957e0).

  PNG color/alpha/IHDR constraints (decoded via 0x1019584c / 0x10192374 -> 0x102a11cc):
    All 134,485 stock PNGs are noninterlaced 8-bit images: 400x480 for EJV/GJV and 400x666
    for SAR. A4 (EJV/SAR) and F11 (GJV) use 8-bit RGBA (color_type=6); A12 and K8 (EJV/SAR)
    use 8-bit Indexed (color_type=3, PLTE + optional tRNS). Native decoder outputs bottom-up
    32-bit RGBA in all cases.

  All three variants share the 188-byte header and IEEE CRC32 directory checksum
  (0x10157a7c). Live header bytes [4, 172) are never read by the native loaders.
  Payload PNGs begin on 4-byte aligned offsets with 0-3 zero pad bytes between
  consecutive images (and 0-3 trailing zero bytes on F11).
seq:
  - id: header
    type: pkg_header
instances:
  is_gk:
    value: header.magic == "GK"
  is_pk:
    value: header.magic == "PK"
  peek_first_kind:
    pos: header.directory_offset
    type: u2
    doc: "First u2 of directory record 0: 8 identifies PK SAR (208B); 5/6/7 identifies PK EJV (80B)."
  is_sar:
    value: is_pk and peek_first_kind == 8
  is_ejv:
    value: is_pk and peek_first_kind != 8
  directory_raw:
    pos: header.directory_offset
    size: header.directory_size
    doc: Raw directory byte span covered by header.directory_crc32 (IEEE CRC32).
  directory:
    pos: header.directory_offset
    size: header.directory_size
    type: directory_table
types:
  pkg_header:
    doc: |
      Shared 188-byte package header. Note that [4, 36), [36, 100), and [100, 164)
      align on 32/64/64-byte fixed text buffers; [32, 36), [68, 100), and [160, 164)
      are verified all-zero across all 7 golden packages (A4, A12, F11, K8).
      Live bytes [4, 172) are never read by MyGlobal (0x10195134/0x101979dc/0x10197fd8/0x10192ac8)
      or MyEarly (0x1027a108/0x1027be60/0x1027c2e0).
    seq:
      - id: magic
        type: str
        size: 2
        encoding: ASCII
        doc: '"PK" (EJV / SAR) or "GK" (F11 Generic Junction View).'
      - id: version
        type: u2
        doc: "MyGlobal PK validator (0x10195134) accepts 1..2 (stock A4/A12/K8 use 2); MyGlobal GK loader (0x10192ac8) and MyEarly PK loader (0x1027a108) require 1."
      - id: creator
        type: strz
        size: 28
        encoding: ASCII
        doc: "Creator string at [4, 32): A4 EJV 'robertsjChen(@Telenav)', A4 SAR 'robertsjChen', F11 'RobertsjChen', A12/K8 EJV 'shboli', A12/K8 SAR ''."
      - id: unknown_32
        size: 4
        doc: "Zero bytes at [32, 36) across all 7 stock packages (tail of 32-byte creator buffer)."
      - id: dataset
        type: strz
        size: 32
        encoding: ASCII
        doc: "Dataset/release string at [36, 68): A4 EJV 'Navtaq-NA(NT-201212Q1)', A4 SAR 'Navteq 2012Q1 SAR NA', A12 'NA_HERE_20Q4', F11 'EU Data NT2011Q3', K8 'ANZ_HERE_21Q2'."
      - id: unknown_68
        size: 32
        doc: "Zero bytes at [68, 100) across all 7 stock packages (tail of 64-byte dataset buffer)."
      - id: description
        type: strz
        size: 60
        encoding: ASCII
        doc: "Description string at [100, 160): e.g. 'EJV pattern for NA(NT-201212Q1)', 'SAR data for NA(ver: NT2012Q1)', 'EJV Image Data(...)', 'SAR Junction Image Data(...)', 'Generic Junction Image Data(NT2011Q3)'."
      - id: unknown_160
        type: u4
        doc: "Zero u32 at [160, 164) across all 7 stock packages (tail of 64-byte description buffer)."
      - id: timestamp_raw
        type: u8
        doc: "Build clock at [164, 172): Windows FILETIME (100ns ticks since 1601) on A4 and F11; Unix microseconds on A12 and K8."
      - id: file_size
        type: u4
        doc: Total package byte length (checked against actual file length).
      - id: directory_offset
        type: u4
        doc: Absolute byte offset of directory (188 on all 7 stock packages).
      - id: directory_size
        type: u4
        doc: Total directory byte length (multiple of 80, 208, or 16; validator rounds down if non-multiple).
      - id: directory_crc32
        type: u4
        doc: IEEE CRC32 (0x10157a7c) of [directory_offset, directory_offset + directory_size).
  directory_table:
    seq:
      - id: ejv_records
        type: ejv_record
        repeat: eos
        if: _root.is_ejv
      - id: sar_records
        type: sar_record
        repeat: eos
        if: _root.is_sar
      - id: gjv_records
        type: gjv_record
        repeat: eos
        if: _root.is_gk
  ejv_record:
    doc: |
      80-byte Enhanced Junction View directory entry (junction_image.pkg).
      Records are sorted by IEEE CRC32 of ASCII name within each (kind, flags) group
      for binary search by 0x101957e0.
    seq:
      - id: kind
        type: u2
        doc: "Layer kind: 5=cached sky, 6=junction scene/base, 7=route-arrow overlay (composited y>=180)."
      - id: flags
        type: u2
        doc: "Variant flags: bit 0 selects night mode for kinds 5/6; bit 1 selects preferred group for kind 7."
      - id: png_crc32
        type: u4
        doc: IEEE CRC32 of the complete referenced PNG payload.
      - id: len_png_bytes
        type: u4
        doc: Byte length of the referenced PNG payload (>16 required by native loader).
      - id: png_offset
        type: u4
        doc: Absolute file offset of the referenced PNG payload.
      - id: name
        type: strz
        size: 64
        encoding: ASCII
        doc: "NUL-padded asset name (63 usable bytes; 0x101979dc forces byte 79 to NUL)."
    instances:
      is_night:
        value: (flags & 1) != 0
      is_preferred_overlay:
        value: (flags & 2) != 0
      png_bytes:
        io: _root._io
        pos: png_offset
        size: len_png_bytes
      png_ihdr:
        io: _root._io
        pos: png_offset
        size: 33
        type: png_preamble
  sar_record:
    doc: |
      208-byte Signpost/SAR directory entry (sar_image.pkg, PK v2).
      Sorted by IEEE CRC32 of ASCII name for binary search. Differs from EJV
      (80B: kind 5/6/7, u2 flags, 64B name, no slots) by enforcing kind==8,
      u2 slot_count (1..6), 48B name, and six 24B lane slots. MyEarly SAR_Image.pkg
      instead uses 32-byte PK v1 entries (kind 8 / kind 10).
    seq:
      - id: kind
        type: u2
        doc: "Record kind: always 8 in stock packages (0x10197fd8 rejects other values)."
      - id: slot_count
        type: u2
        doc: "Number of populated lane slots (1..6 in stock; 0x101964a8 clamps >6 to 6)."
      - id: png_crc32
        type: u4
        doc: IEEE CRC32 of the complete referenced PNG payload.
      - id: len_png_bytes
        type: u4
        doc: Byte length of the referenced PNG payload (>16 required by native loader).
      - id: png_offset
        type: u4
        doc: Absolute file offset of the referenced PNG payload.
      - id: name
        type: strz
        size: 48
        encoding: ASCII
        doc: "NUL-padded SAR asset name (47 usable bytes; 0x10197fd8 forces byte 63 to NUL)."
      - id: slots
        type: sar_slot
        repeat: expr
        repeat-expr: 6
        doc: Six fixed 24-byte lane slots; slots [slot_count..5] are zero-filled in stock.
    instances:
      png_bytes:
        io: _root._io
        pos: png_offset
        size: len_png_bytes
      png_ihdr:
        io: _root._io
        pos: png_offset
        size: 33
        type: png_preamble
  sar_slot:
    doc: |
      24-byte SAR lane highlight slot. Native compositor (0x101964a8 / 0x10195ba0)
      inspects only label[0] and (in mode 2 when label[0]=='L') label[2]:
        - mode 0 (Left): active iff label[0] == 'L'
        - mode 2 (Right): active iff label[0] == 'R' or (label[0] == 'L' and label[2] == 'R')
        - mode 1 (Straight/All): all slots active
      Box coordinates are inclusive pixel bounds [x1..x2] x [y1..y2] (width=x2-x1+1, height=y2-y1+1).
    seq:
      - id: label
        type: strz
        size: 16
        encoding: ASCII
      - id: x1
        type: u2
      - id: y1
        type: u2
      - id: x2
        type: u2
      - id: y2
        type: u2
  gjv_record:
    doc: |
      16-byte F11 Generic Junction View directory entry (GK v1 JunctionImage.pkg).
      Loader 0x10192ac8 groups records into 5 contiguous bands by (key & 0xf):
      {1,2,3}, 4, 5, 6, 7. Lookup 0x10192374 linear-scans the band with kind-specific masks.
    seq:
      - id: key
        type: u4
        doc: Packed numeric descriptor key (see bitfield instances).
      - id: unknown_4
        type: u4
        doc: "Always 0 across all 2,677 stock F11 records; copied into memory by 0x10192ac8 but never read by loader or 0x10192374 lookup."
      - id: len_png_bytes
        type: u4
      - id: png_offset
        type: u4
    instances:
      kind:
        value: key & 0xf
      is_night:
        value: ((key >> 4) & 1) != 0
      flag_bit6:
        value: ((key >> 6) & 1) != 0
      is_extended:
        value: ((key >> 9) & 1) != 0
      first_kind:
        value: (key >> 10) & 0x3
      first_count_mod8:
        value: (key >> 12) & 0x7
      second_count_mod8:
        value: (key >> 15) & 0x7
      split_dir:
        value: (key >> 18) & 0x3
      ext_kind:
        value: (key >> 20) & 0x3
      ext_first_count_mod8:
        value: (key >> 22) & 0x7
      ext_second_count_mod8:
        value: (key >> 25) & 0x7
      direction:
        value: (key >> 28) & 0x3
      png_bytes:
        io: _root._io
        pos: png_offset
        size: len_png_bytes
      png_ihdr:
        io: _root._io
        pos: png_offset
        size: 33
        type: png_preamble
  png_preamble:
    doc: First 33 bytes of an embedded PNG (8B signature + 25B IHDR chunk).
    seq:
      - id: signature
        size: 8
      - id: ihdr_length
        type: u4be
      - id: ihdr_tag
        type: str
        size: 4
        encoding: ASCII
      - id: width
        type: u4be
      - id: height
        type: u4be
      - id: bit_depth
        type: u1
      - id: color_type
        type: u1
      - id: compression_method
        type: u1
      - id: filter_method
        type: u1
      - id: interlace_method
        type: u1
      - id: ihdr_crc32
        type: u4be
