meta:
  id: minimap_mmd
  title: Ford SYNC 2 (Wolverine) Minimap Quadtree Container (.mmd v0.91 / v0.92)
  file-extension: mmd
  endian: le
doc: |
  Version 0.91 (30-byte nodes, u32 offsets: A4, A12, K8) and version 0.92
  (34-byte nodes, u64 offsets: F11) minimap quadtree tile database.
  Verified against NavMapPluginMyGlobal.dll:
  - Header & root node loader: 0x1021588c
  - Directory block reader: 0x102149cc
  - Tree traversal & lazy block loader: 0x10214d18
  - Payload coalescing & read: 0x102153e4
  - Leaf envelope & section factory: 0x102163c0
  - Nibble delta coordinate stream: 0x10216924
  - Shared R/L/T metadata reader: 0x1021cc60
seq:
  - id: magic_prefix
    contents: "Mini Map Data Engine0.9"
  - id: version_char
    type: u1
    doc: ASCII '1' (v0.91, 30-byte nodes) or '2' (v0.92, 34-byte nodes).
  - id: reserved
    size: 76
  - id: build_timestamp
    type: strz
    size: 24
    encoding: ASCII
  - id: unknown_u0
    type: u2
    doc: Always 9 on A4, A12, K8, and F11; read and discarded by 0x1021588c.
  - id: declared_level
    type: u2
    doc: Map pyramid level (D1_L2 stores 3; other levels match filename across A4/A12/K8/F11).
  - id: total_nodes
    type: u4
    doc: Complete node count across resident + lazy blocks; locates payload_origin.
  - id: resident_nodes
    type: u4
    doc: Initial resident directory node count loaded at open (starting at offset 136).
  - id: resident_directory
    type: node_entry
    repeat: expr
    repeat-expr: resident_nodes
instances:
  is_v2:
    value: (version_char - 0x30) == 2
  node_stride:
    value: "(is_v2 ? 34 : 30).as<u8>"
  payload_origin:
    value: 136.as<u8> + total_nodes.as<u8> * node_stride
    doc: File offset of leaf payload byte 0 (verified exact on all 12 A12 & F11 files).
  all_nodes:
    pos: 136
    type: node_entry
    repeat: expr
    repeat-expr: total_nodes
    doc: Lazy view over the full global quadtree node directory (total_nodes entries).
types:
  node_entry:
    seq:
      - id: first_child
        type: u4
      - id: child_count
        type: s2
      - id: content_offset_u32
        type: u4
        if: not _root.is_v2
      - id: content_offset_u64
        type: u8
        if: _root.is_v2
      - id: south
        type: s4
        doc: Bounding box minimum latitude in 1e-5 degrees.
      - id: west
        type: s4
        doc: Bounding box minimum longitude in 1e-5 degrees.
      - id: north
        type: s4
        doc: Bounding box maximum latitude in 1e-5 degrees.
      - id: east
        type: s4
        doc: Bounding box maximum longitude in 1e-5 degrees.
      - id: span
        type: u4
        doc: Payload byte length for leaf nodes, or lazy subtree node count for depth-8 branches.
    instances:
      is_branch:
        value: "_root.is_v2 ? content_offset_u64 == 0xffffffffffffffff : content_offset_u32 == 0xffffffff"
      content_offset:
        value: "_root.is_v2 ? content_offset_u64 : content_offset_u32.as<u8>"
      leaf:
        pos: _root.payload_origin + content_offset
        size: span
        type: leaf_envelope
        if: not is_branch
  leaf_envelope:
    seq:
      - id: section_count
        type: u2
      - id: descriptors
        type: section_descriptor(_index.as<s4>)
        repeat: expr
        repeat-expr: section_count
  section_descriptor:
    params:
      - id: idx
        type: s4
    seq:
      - id: rel_offset
        type: u4
      - id: min_lat
        type: s4
      - id: min_lon
        type: s4
      - id: max_lat
        type: s4
      - id: max_lon
        type: s4
    instances:
      section_size:
        value: "(idx + 1 < _parent.section_count.as<s4> ? _parent.descriptors[idx + 1].rel_offset.as<s8> : _parent._io.size.as<s8>) - rel_offset.as<s8>"
      body:
        pos: rel_offset
        size: section_size
        type: section_record
  section_record:
    seq:
      - id: meta_len
        type: u2
      - id: metadata
        size: meta_len
        type: section_metadata
      - id: geometry_bytes
        size-eos: true
        if: metadata.section_type != "P"
        doc: |
          Nibble-packed delta coordinate stream(s) decoded by 0x10216924.
          Each ring starts with u2 coord_count (2 * point_count), then coord_count
          nibbles packed high-half-first (sign bit 8, mag nibbles 0..7 LSB-first),
          padded to the next byte boundary. 'A' carries outer + zero or more hole rings.
    instances:
      geometry:
        pos: 2.as<s8> + meta_len.as<s8>
        size: _io.size - (2.as<s8> + meta_len.as<s8>)
        type: coord_stream
        if: metadata.section_type != "P" and _io.size > (2.as<s8> + meta_len.as<s8>)
        doc: Structured nibble-delta coordinate ring stream(s) decoded from geometry_bytes (chaining next_ring for polygon holes).
  coord_stream:
    seq:
      - id: coord_count
        type: u2
      - id: deltas_block
        type: nibble_delta_list(coord_count)
      - id: next_ring
        size-eos: true
        type: coord_stream
        if: _io.pos < _io.size
        doc: Next byte-aligned coordinate ring (e.g. 'A' polygon hole rings), allocated in a fresh aligned substream.
    instances:
      point_count:
        value: coord_count.as<s4> / 2.as<s4>
  nibble_delta_list:
    params:
      - id: num_deltas
        type: u2
    seq:
      - id: deltas
        type: coord_delta
        repeat: expr
        repeat-expr: num_deltas
  coord_delta:
    seq:
      - id: descriptor
        type: b4
      - id: mag_nibbles
        type: b4
        repeat: expr
        repeat-expr: mag_width
    instances:
      is_negative:
        value: (descriptor & 8) != 0
      mag_width:
        value: descriptor & 7
      nibble_count:
        value: 1.as<s4> + mag_width.as<s4>
      m0:
        value: "mag_width >= 1 ? mag_nibbles[0].as<s8> : 0.as<s8>"
      m1:
        value: "mag_width >= 2 ? mag_nibbles[1].as<s8> : 0.as<s8>"
      m2:
        value: "mag_width >= 3 ? mag_nibbles[2].as<s8> : 0.as<s8>"
      m3:
        value: "mag_width >= 4 ? mag_nibbles[3].as<s8> : 0.as<s8>"
      m4:
        value: "mag_width >= 5 ? mag_nibbles[4].as<s8> : 0.as<s8>"
      m5:
        value: "mag_width >= 6 ? mag_nibbles[5].as<s8> : 0.as<s8>"
      m6:
        value: "mag_width >= 7 ? mag_nibbles[6].as<s8> : 0.as<s8>"
      magnitude:
        value: "m0 + (m1 << 4) + (m2 << 8) + (m3 << 12) + (m4 << 16) + (m5 << 20) + (m6 << 24)"
      signed_delta:
        value: "is_negative ? -magnitude : magnitude"
  section_metadata:
    seq:
      - id: section_type
        type: str
        size: 1
        encoding: ASCII
        doc: Section handler class ('R', 'L', 'A', 'P', or 'T').
      - id: style_byte
        type: u1
        doc: Indexes native render_id table 0x10812220 (R/L/A) or feature table 0x10811e10 (P); T forces 11.
      - id: attr_count
        type: u1
      - id: attr_decls
        type: attr_decl
        repeat: expr
        repeat-expr: attr_count
      - id: payload_bytes
        size-eos: true
        doc: Concatenated binary attr 5 (8-byte u64 shield IDs) followed by UTF-8 strings (decoded using attr_len UTF-16 code units).
  attr_decl:
    seq:
      - id: attr_type
        type: u1
        doc: "0=primary name, 1=route name/side, 2=ISO country, 3=decimal class (10*prio+rem), 4=alt name, 5=u64 shield ID."
      - id: attr_len
        type: u1
        doc: UTF-16 code-unit length for text types (0..4) or byte length (8) for binary attr 5.
