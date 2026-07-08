meta:
  id: pinpoint_bin
  title: Wolverine China Pinpoint Spatial Rect Table (cn/pinpoint.bin)
  file-extension: bin
  endian: le
doc: |
  Flat array of 20-byte bounding-box records used by NavMapPluginMyGlobal.dll
  ("TN: Pippoint service ini..." at 0x1003e4a8, MyGlobal/config/backend_config/cn/pinpoint.bin).

  Verified against NavMapPluginMyGlobal.dll and stock cn/pinpoint.bin (987,220 bytes = 49,361 x 20B):
  - Loader (0x105658fc -> 0x10566458): reads hardcoded 0xf1054 (987,220) bytes via 0x10566308
    into 0x109b6588 and appends 0xc0d1 (49,361) 20-byte records via 0x10566254 into vector 0x10aa75f8.
  - Point-in-rect predicate (0x10565964): checks `min_lat <= point_lat <= max_lat` and
    `min_lon <= point_lon <= max_lon`.
  - Binary search & linear scan (0x10565b00 -> 0x105659a4..0x10565afc): narrows to <= 10 elements
    using a 1,000-unit (0.01 deg) latitude band heuristic, then checks `rect_contains` and reads
    `flag` at offset +0x10:
      - `flag == 1`: returns 0 (interior 0.01-deg cell inside mainland coverage; 8,989 records)
      - `flag == 0`: returns 1 (border / coastal sub-cell; 40,372 records)
      - no match:    returns 2 (outside table)
  - Observed stock bounding extent (1e-5 degrees):
      lat [377283, 5356348] (3.77283 N .. 53.56348 N),
      lon [7349093, 13509726] (73.49093 E .. 135.09726 E).
seq:
  - id: records
    type: pinpoint_record
    repeat: eos
    doc: Contiguous 20-byte latitude/longitude bounding-box records from byte 0 to EOF.
instances:
  record_count:
    value: records.size
    doc: Total number of 20-byte records (49,361 in stock cn/pinpoint.bin).
types:
  pinpoint_record:
    seq:
      - id: min_lat_e5
        type: s4
        doc: South latitude bound in 1e-5 degrees (0.00001 deg).
      - id: min_lon_e5
        type: s4
        doc: West longitude bound in 1e-5 degrees (0.00001 deg).
      - id: max_lat_e5
        type: s4
        doc: North latitude bound in 1e-5 degrees (0.00001 deg).
      - id: max_lon_e5
        type: s4
        doc: East longitude bound in 1e-5 degrees (0.00001 deg).
      - id: flag
        type: u4
        doc: |
          Cell classification flag read at +0x10 by 0x10565a3c / 0x10565adc / 0x10565d80:
          1 = interior 0.01-deg grid cell (service returns 0),
          0 = boundary/coastal cell (service returns 1).
    instances:
      is_interior:
        value: flag == 1
        doc: True when flag == 1 (interior grid cell returning status 0).
      is_border:
        value: flag == 0
        doc: True when flag == 0 (boundary/coastal cell returning status 1).
