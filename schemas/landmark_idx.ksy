meta:
  id: landmark_idx
  title: Wolverine Data/Landmark/landmark.idx
  endian: le
doc: |
  4-level cascading spatial grid index for Data/Landmark/landmark.mod.
  Verified across A4 (1,897 / 3,054 / 5,646 / 2,661), A12 (2,672 / 4,585 / 9,676 / 3,392),
  and K8 (697 / 1,095 / 2,011 / 1,164) donor SD cards.

  Layout (NavMapPluginMyGlobal.dll!0x1019d6a4 -> 0x101a9ce4; query 0x101a9124 -> 0x101a8a90 -> 0x101a8390):
    - Header (24 bytes): [word0=2, l1_record_size=28, level1_count, l1_tag=10, word4=3, leaf_count]
      Note: NavMapPluginMyEarly.dll!0x104c8900 uses an incompatible v1 12-byte header + 16-byte flat grid records.
    - Level 1: level1_count x 28-byte fixed grid records (tag=10, divisor 1024), up to 4 level-2 offsets
    - Level 2: variable count of 28-byte fixed grid records (tag=9, divisor 512), up to 4 level-3 offsets
    - Level 3: variable count of variable-length cell records (tag=8, divisor 256), num_leaf_refs x u4 offsets
    - Level 4 (leaf table): leaf_count x 12-byte records [landmark_id, mod_offset, mod_length]

  Levels 2 and 3 carry no explicit record counts in the header and are delimited
  by tag (9 vs 8) up to leaf_start = file_size - leaf_count * 12; native lookup
  0x101a8390 traverses via child offsets down to min_level = l1_tag - word4 + 1 = 8.

  Note: `nav-a4-card` also ships a companion SQLite 3 database `Data/Landmark/bb.db`
  (`BoundingBox(id, name, min_x, max_x, min_y, max_y)`, 2,661 rows matching the 2,661 leaves).
seq:
  - id: header
    type: file_header
  - id: level1
    type: grid_record
    size: header.l1_record_size
    repeat: expr
    repeat-expr: header.level1_count
  - id: spatial_nodes_raw
    size: len_spatial_nodes_raw
    type: spatial_node_list
    doc: Contiguous level-2 (tag=9) and level-3 (tag=8) records between level 1 and the leaf table.
  - id: level4
    type: leaf_record
    repeat: expr
    repeat-expr: header.leaf_count
instances:
  level1_end:
    value: 24 + header.level1_count.as<s8> * header.l1_record_size.as<s8>
  leaf_start:
    value: _io.size - header.leaf_count.as<s8> * 12
  len_spatial_nodes_raw:
    value: leaf_start - level1_end
types:
  file_header:
    seq:
      - id: word0
        type: u4
        doc: Index format version/edition (constant 2 across A4, A12, K8; stored at idx_obj+4 by 0x101a9ce4, unread during lookup).
      - id: l1_record_size
        type: u4
        doc: Byte stride of level-1 and level-2 grid records (constant 28; 0x101a9ce4 hardcodes 28-byte advances without reading this field).
      - id: level1_count
        type: u4
        doc: Number of level-1 records immediately following the 24-byte header (stored at idx_obj+8 by 0x101a9ce4).
      - id: l1_tag
        type: u4
        doc: Level-1 record tag / max spatial level (10; stored at idx_obj+0x10 by 0x101a9ce4).
      - id: word4
        type: u4
        doc: Spatial cascade depth (constant 3 across A4, A12, K8; 0x101a9ce4 computes min_level = l1_tag - word4 + 1 = 8 at idx_obj+0xc).
      - id: leaf_count
        type: u4
        doc: Number of 12-byte level-4 leaf records at the end of the file (stored at idx_obj+0x18 by 0x101a9ce4).
  grid_record:
    seq:
      - id: grid_x
        type: u4
        doc: Coarse grid X key (floor(coord_x / divisor); divisor 1024 at level 1).
      - id: grid_y
        type: u4
        doc: Coarse grid Y key (floor(coord_y / divisor); divisor 1024 at level 1).
      - id: tag
        type: u4
        doc: Level tag (10 for level 1).
      - id: children
        type: u4
        repeat: expr
        repeat-expr: 4
        doc: Up to 4 absolute file byte offsets into level 2 (0 = unused slot).
  spatial_node_list:
    seq:
      - id: nodes
        type: spatial_node
        repeat: eos
  spatial_node:
    seq:
      - id: grid_x
        type: u4
        doc: Grid X key (divisor 512 at level 2, 256 at level 3).
      - id: grid_y
        type: u4
        doc: Grid Y key (divisor 512 at level 2, 256 at level 3).
      - id: tag
        type: u4
        doc: Level tag (9 = level-2 28-byte grid record; 8 = level-3 variable cell record).
      - id: children
        type: u4
        repeat: expr
        repeat-expr: 4
        if: tag == 9
        doc: Up to 4 absolute file byte offsets into level 3 (0 = unused slot).
      - id: num_leaf_refs
        type: u4
        if: tag == 8
        doc: Number of level-4 leaf byte offsets in this level-3 cell.
      - id: leaf_refs
        type: u4
        repeat: expr
        repeat-expr: num_leaf_refs
        if: tag == 8
        doc: Absolute file byte offsets into level 4.
    instances:
      is_level2:
        value: tag == 9
      is_level3:
        value: tag == 8
  leaf_record:
    seq:
      - id: landmark_id
        type: u4
        doc: 1-based sequential landmark ID (matches model field 1 and A4 bb.db id).
      - id: mod_offset
        type: u4
        doc: Byte offset of this landmark's outer record in landmark.mod.
      - id: mod_length
        type: u4
        doc: Byte length of this landmark's outer record in landmark.mod (confirmed at NavMapPluginMyGlobal.dll!0x1019d934 -> malloc/fread; 0 mismatches across A4, A12, K8).
