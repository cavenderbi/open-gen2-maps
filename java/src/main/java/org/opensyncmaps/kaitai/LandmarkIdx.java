// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.ArrayList;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.util.List;


/**
 * 4-level cascading spatial grid index for Data/Landmark/landmark.mod.
 * Verified across A4 (1,897 / 3,054 / 5,646 / 2,661), A12 (2,672 / 4,585 / 9,676 / 3,392),
 * and K8 (697 / 1,095 / 2,011 / 1,164) donor SD cards.
 * 
 * Layout (NavMapPluginMyGlobal.dll!0x1019d6a4 -> 0x101a9ce4; query 0x101a9124 -> 0x101a8a90 -> 0x101a8390):
 *   - Header (24 bytes): [word0=2, l1_record_size=28, level1_count, l1_tag=10, word4=3, leaf_count]
 *     Note: NavMapPluginMyEarly.dll!0x104c8900 uses an incompatible v1 12-byte header + 16-byte flat grid records.
 *   - Level 1: level1_count x 28-byte fixed grid records (tag=10, divisor 1024), up to 4 level-2 offsets
 *   - Level 2: variable count of 28-byte fixed grid records (tag=9, divisor 512), up to 4 level-3 offsets
 *   - Level 3: variable count of variable-length cell records (tag=8, divisor 256), num_leaf_refs x u4 offsets
 *   - Level 4 (leaf table): leaf_count x 12-byte records [landmark_id, mod_offset, mod_length]
 * 
 * Levels 2 and 3 carry no explicit record counts in the header and are delimited
 * by tag (9 vs 8) up to leaf_start = file_size - leaf_count * 12; native lookup
 * 0x101a8390 traverses via child offsets down to min_level = l1_tag - word4 + 1 = 8.
 * 
 * Note: `nav-a4-card` also ships a companion SQLite 3 database `Data/Landmark/bb.db`
 * (`BoundingBox(id, name, min_x, max_x, min_y, max_y)`, 2,661 rows matching the 2,661 leaves).
 */
public class LandmarkIdx extends KaitaiStruct.ReadWrite {
    public static LandmarkIdx fromFile(String fileName) throws IOException {
        return new LandmarkIdx(new ByteBufferKaitaiStream(fileName));
    }
    public LandmarkIdx() {
        this(null, null, null);
    }

    public LandmarkIdx(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LandmarkIdx(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LandmarkIdx(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LandmarkIdx _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.header = new FileHeader(this._io, this, _root);
        this.header._read();
        this._raw_level1 = new ArrayList<byte[]>();
        this.level1 = new ArrayList<GridRecord>();
        for (int i = 0; i < header().level1Count(); i++) {
            this._raw_level1.add(this._io.readBytes(header().l1RecordSize()));
            KaitaiStream _io__raw_level1 = new ByteBufferKaitaiStream(this._raw_level1.get(i));
            GridRecord _t_level1 = new GridRecord(_io__raw_level1, this, _root);
            try {
                _t_level1._read();
            } finally {
                this.level1.add(_t_level1);
            }
        }
        this._raw_spatialNodesRaw = this._io.readBytes(lenSpatialNodesRaw());
        KaitaiStream _io__raw_spatialNodesRaw = new ByteBufferKaitaiStream(this._raw_spatialNodesRaw);
        this.spatialNodesRaw = new SpatialNodeList(_io__raw_spatialNodesRaw, this, _root);
        this.spatialNodesRaw._read();
        this.level4 = new ArrayList<LeafRecord>();
        for (int i = 0; i < header().leafCount(); i++) {
            LeafRecord _t_level4 = new LeafRecord(this._io, this, _root);
            try {
                _t_level4._read();
            } finally {
                this.level4.add(_t_level4);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        this.header._fetchInstances();
        for (int i = 0; i < this.level1.size(); i++) {
            this.level1.get(((Number) (i)).intValue())._fetchInstances();
        }
        this.spatialNodesRaw._fetchInstances();
        for (int i = 0; i < this.level4.size(); i++) {
            this.level4.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this.header._write_Seq(this._io);
        this._raw_level1 = new ArrayList<byte[]>();
        for (int i = 0; i < this.level1.size(); i++) {
            final KaitaiStream _io__raw_level1 = new ByteBufferKaitaiStream(header().l1RecordSize());
            this._io.addChildStream(_io__raw_level1);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (header().l1RecordSize()));
                final LandmarkIdx _this = this;
                final int _i = i;
                _io__raw_level1.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_level1.add(_io__raw_level1.toByteArray());
                        if (_this._raw_level1.get(((Number) (_i)).intValue()).length != header().l1RecordSize())
                            throw new ConsistencyError("raw(level1)", header().l1RecordSize(), _this._raw_level1.get(((Number) (_i)).intValue()).length);
                        parent.writeBytes(_this._raw_level1.get(((Number) (_i)).intValue()));
                    }
                });
            }
            this.level1.get(((Number) (i)).intValue())._write_Seq(_io__raw_level1);
        }
        final KaitaiStream _io__raw_spatialNodesRaw = new ByteBufferKaitaiStream(lenSpatialNodesRaw());
        this._io.addChildStream(_io__raw_spatialNodesRaw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (lenSpatialNodesRaw()));
            final LandmarkIdx _this = this;
            _io__raw_spatialNodesRaw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_spatialNodesRaw = _io__raw_spatialNodesRaw.toByteArray();
                    if (_this._raw_spatialNodesRaw.length != lenSpatialNodesRaw())
                        throw new ConsistencyError("raw(spatial_nodes_raw)", lenSpatialNodesRaw(), _this._raw_spatialNodesRaw.length);
                    parent.writeBytes(_this._raw_spatialNodesRaw);
                }
            });
        }
        this.spatialNodesRaw._write_Seq(_io__raw_spatialNodesRaw);
        for (int i = 0; i < this.level4.size(); i++) {
            this.level4.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (!Objects.equals(this.header._root(), _root()))
            throw new ConsistencyError("header", _root(), this.header._root());
        if (!Objects.equals(this.header._parent(), this))
            throw new ConsistencyError("header", this, this.header._parent());
        if (this.level1.size() != header().level1Count())
            throw new ConsistencyError("level1", header().level1Count(), this.level1.size());
        for (int i = 0; i < this.level1.size(); i++) {
            if (!Objects.equals(this.level1.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("level1", _root(), this.level1.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.level1.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("level1", this, this.level1.get(((Number) (i)).intValue())._parent());
        }
        if (!Objects.equals(this.spatialNodesRaw._root(), _root()))
            throw new ConsistencyError("spatial_nodes_raw", _root(), this.spatialNodesRaw._root());
        if (!Objects.equals(this.spatialNodesRaw._parent(), this))
            throw new ConsistencyError("spatial_nodes_raw", this, this.spatialNodesRaw._parent());
        if (this.level4.size() != header().leafCount())
            throw new ConsistencyError("level4", header().leafCount(), this.level4.size());
        for (int i = 0; i < this.level4.size(); i++) {
            if (!Objects.equals(this.level4.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("level4", _root(), this.level4.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.level4.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("level4", this, this.level4.get(((Number) (i)).intValue())._parent());
        }
        _dirty = false;
    }
    public static class FileHeader extends KaitaiStruct.ReadWrite {
        public static FileHeader fromFile(String fileName) throws IOException {
            return new FileHeader(new ByteBufferKaitaiStream(fileName));
        }
        public FileHeader() {
            this(null, null, null);
        }

        public FileHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FileHeader(KaitaiStream _io, LandmarkIdx _parent) {
            this(_io, _parent, null);
        }

        public FileHeader(KaitaiStream _io, LandmarkIdx _parent, LandmarkIdx _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.word0 = this._io.readU4le();
            this.l1RecordSize = this._io.readU4le();
            this.level1Count = this._io.readU4le();
            this.l1Tag = this._io.readU4le();
            this.word4 = this._io.readU4le();
            this.leafCount = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.word0);
            this._io.writeU4le(this.l1RecordSize);
            this._io.writeU4le(this.level1Count);
            this._io.writeU4le(this.l1Tag);
            this._io.writeU4le(this.word4);
            this._io.writeU4le(this.leafCount);
        }

        public void _check() {
            _dirty = false;
        }
        private long word0;
        private long l1RecordSize;
        private long level1Count;
        private long l1Tag;
        private long word4;
        private long leafCount;
        private LandmarkIdx _root;
        private LandmarkIdx _parent;

        /**
         * Index format version/edition (constant 2 across A4, A12, K8; stored at idx_obj+4 by 0x101a9ce4, unread during lookup).
         */
        public long word0() { return word0; }
        public void setWord0(long _v) { _dirty = true; word0 = _v; }

        /**
         * Byte stride of level-1 and level-2 grid records (constant 28; 0x101a9ce4 hardcodes 28-byte advances without reading this field).
         */
        public long l1RecordSize() { return l1RecordSize; }
        public void setL1RecordSize(long _v) { _dirty = true; l1RecordSize = _v; }

        /**
         * Number of level-1 records immediately following the 24-byte header (stored at idx_obj+8 by 0x101a9ce4).
         */
        public long level1Count() { return level1Count; }
        public void setLevel1Count(long _v) { _dirty = true; level1Count = _v; }

        /**
         * Level-1 record tag / max spatial level (10; stored at idx_obj+0x10 by 0x101a9ce4).
         */
        public long l1Tag() { return l1Tag; }
        public void setL1Tag(long _v) { _dirty = true; l1Tag = _v; }

        /**
         * Spatial cascade depth (constant 3 across A4, A12, K8; 0x101a9ce4 computes min_level = l1_tag - word4 + 1 = 8 at idx_obj+0xc).
         */
        public long word4() { return word4; }
        public void setWord4(long _v) { _dirty = true; word4 = _v; }

        /**
         * Number of 12-byte level-4 leaf records at the end of the file (stored at idx_obj+0x18 by 0x101a9ce4).
         */
        public long leafCount() { return leafCount; }
        public void setLeafCount(long _v) { _dirty = true; leafCount = _v; }
        public LandmarkIdx _root() { return _root; }
        public void set_root(LandmarkIdx _v) { _dirty = true; _root = _v; }
        public LandmarkIdx _parent() { return _parent; }
        public void set_parent(LandmarkIdx _v) { _dirty = true; _parent = _v; }
    }
    public static class GridRecord extends KaitaiStruct.ReadWrite {
        public static GridRecord fromFile(String fileName) throws IOException {
            return new GridRecord(new ByteBufferKaitaiStream(fileName));
        }
        public GridRecord() {
            this(null, null, null);
        }

        public GridRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public GridRecord(KaitaiStream _io, LandmarkIdx _parent) {
            this(_io, _parent, null);
        }

        public GridRecord(KaitaiStream _io, LandmarkIdx _parent, LandmarkIdx _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.gridX = this._io.readU4le();
            this.gridY = this._io.readU4le();
            this.tag = this._io.readU4le();
            this.children = new ArrayList<Long>();
            for (int i = 0; i < 4; i++) {
                this.children.add(this._io.readU4le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.children.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.gridX);
            this._io.writeU4le(this.gridY);
            this._io.writeU4le(this.tag);
            for (int i = 0; i < this.children.size(); i++) {
                this._io.writeU4le(this.children.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.children.size() != 4)
                throw new ConsistencyError("children", 4, this.children.size());
            for (int i = 0; i < this.children.size(); i++) {
            }
            _dirty = false;
        }
        private long gridX;
        private long gridY;
        private long tag;
        private List<Long> children;
        private LandmarkIdx _root;
        private LandmarkIdx _parent;

        /**
         * Coarse grid X key (floor(coord_x / divisor); divisor 1024 at level 1).
         */
        public long gridX() { return gridX; }
        public void setGridX(long _v) { _dirty = true; gridX = _v; }

        /**
         * Coarse grid Y key (floor(coord_y / divisor); divisor 1024 at level 1).
         */
        public long gridY() { return gridY; }
        public void setGridY(long _v) { _dirty = true; gridY = _v; }

        /**
         * Level tag (10 for level 1).
         */
        public long tag() { return tag; }
        public void setTag(long _v) { _dirty = true; tag = _v; }

        /**
         * Up to 4 absolute file byte offsets into level 2 (0 = unused slot).
         */
        public List<Long> children() { return children; }
        public void setChildren(List<Long> _v) { _dirty = true; children = _v; }
        public LandmarkIdx _root() { return _root; }
        public void set_root(LandmarkIdx _v) { _dirty = true; _root = _v; }
        public LandmarkIdx _parent() { return _parent; }
        public void set_parent(LandmarkIdx _v) { _dirty = true; _parent = _v; }
    }
    public static class LeafRecord extends KaitaiStruct.ReadWrite {
        public static LeafRecord fromFile(String fileName) throws IOException {
            return new LeafRecord(new ByteBufferKaitaiStream(fileName));
        }
        public LeafRecord() {
            this(null, null, null);
        }

        public LeafRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LeafRecord(KaitaiStream _io, LandmarkIdx _parent) {
            this(_io, _parent, null);
        }

        public LeafRecord(KaitaiStream _io, LandmarkIdx _parent, LandmarkIdx _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.landmarkId = this._io.readU4le();
            this.modOffset = this._io.readU4le();
            this.modLength = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.landmarkId);
            this._io.writeU4le(this.modOffset);
            this._io.writeU4le(this.modLength);
        }

        public void _check() {
            _dirty = false;
        }
        private long landmarkId;
        private long modOffset;
        private long modLength;
        private LandmarkIdx _root;
        private LandmarkIdx _parent;

        /**
         * 1-based sequential landmark ID (matches model field 1 and A4 bb.db id).
         */
        public long landmarkId() { return landmarkId; }
        public void setLandmarkId(long _v) { _dirty = true; landmarkId = _v; }

        /**
         * Byte offset of this landmark's outer record in landmark.mod.
         */
        public long modOffset() { return modOffset; }
        public void setModOffset(long _v) { _dirty = true; modOffset = _v; }

        /**
         * Byte length of this landmark's outer record in landmark.mod (confirmed at NavMapPluginMyGlobal.dll!0x1019d934 -> malloc/fread; 0 mismatches across A4, A12, K8).
         */
        public long modLength() { return modLength; }
        public void setModLength(long _v) { _dirty = true; modLength = _v; }
        public LandmarkIdx _root() { return _root; }
        public void set_root(LandmarkIdx _v) { _dirty = true; _root = _v; }
        public LandmarkIdx _parent() { return _parent; }
        public void set_parent(LandmarkIdx _v) { _dirty = true; _parent = _v; }
    }
    public static class SpatialNode extends KaitaiStruct.ReadWrite {
        public static SpatialNode fromFile(String fileName) throws IOException {
            return new SpatialNode(new ByteBufferKaitaiStream(fileName));
        }
        public SpatialNode() {
            this(null, null, null);
        }

        public SpatialNode(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpatialNode(KaitaiStream _io, LandmarkIdx.SpatialNodeList _parent) {
            this(_io, _parent, null);
        }

        public SpatialNode(KaitaiStream _io, LandmarkIdx.SpatialNodeList _parent, LandmarkIdx _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.gridX = this._io.readU4le();
            this.gridY = this._io.readU4le();
            this.tag = this._io.readU4le();
            if (tag() == 9) {
                this.children = new ArrayList<Long>();
                for (int i = 0; i < 4; i++) {
                    this.children.add(this._io.readU4le());
                }
            }
            if (tag() == 8) {
                this.numLeafRefs = this._io.readU4le();
            }
            if (tag() == 8) {
                this.leafRefs = new ArrayList<Long>();
                for (int i = 0; i < numLeafRefs(); i++) {
                    this.leafRefs.add(this._io.readU4le());
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (tag() == 9) {
                for (int i = 0; i < this.children.size(); i++) {
                }
            }
            if (tag() == 8) {
            }
            if (tag() == 8) {
                for (int i = 0; i < this.leafRefs.size(); i++) {
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.gridX);
            this._io.writeU4le(this.gridY);
            this._io.writeU4le(this.tag);
            if (tag() == 9) {
                for (int i = 0; i < this.children.size(); i++) {
                    this._io.writeU4le(this.children.get(((Number) (i)).intValue()));
                }
            }
            if (tag() == 8) {
                this._io.writeU4le(this.numLeafRefs);
            }
            if (tag() == 8) {
                for (int i = 0; i < this.leafRefs.size(); i++) {
                    this._io.writeU4le(this.leafRefs.get(((Number) (i)).intValue()));
                }
            }
        }

        public void _check() {
            if (tag() == 9) {
                if (this.children.size() != 4)
                    throw new ConsistencyError("children", 4, this.children.size());
                for (int i = 0; i < this.children.size(); i++) {
                }
            }
            if (tag() == 8) {
            }
            if (tag() == 8) {
                if (this.leafRefs.size() != numLeafRefs())
                    throw new ConsistencyError("leaf_refs", numLeafRefs(), this.leafRefs.size());
                for (int i = 0; i < this.leafRefs.size(); i++) {
                }
            }
            _dirty = false;
        }
        private Boolean isLevel2;
        public Boolean isLevel2() {
            if (this.isLevel2 != null)
                return this.isLevel2;
            this.isLevel2 = tag() == 9;
            return this.isLevel2;
        }
        public void _invalidateIsLevel2() { this.isLevel2 = null; }
        private Boolean isLevel3;
        public Boolean isLevel3() {
            if (this.isLevel3 != null)
                return this.isLevel3;
            this.isLevel3 = tag() == 8;
            return this.isLevel3;
        }
        public void _invalidateIsLevel3() { this.isLevel3 = null; }
        private long gridX;
        private long gridY;
        private long tag;
        private List<Long> children;
        private Long numLeafRefs;
        private List<Long> leafRefs;
        private LandmarkIdx _root;
        private LandmarkIdx.SpatialNodeList _parent;

        /**
         * Grid X key (divisor 512 at level 2, 256 at level 3).
         */
        public long gridX() { return gridX; }
        public void setGridX(long _v) { _dirty = true; gridX = _v; }

        /**
         * Grid Y key (divisor 512 at level 2, 256 at level 3).
         */
        public long gridY() { return gridY; }
        public void setGridY(long _v) { _dirty = true; gridY = _v; }

        /**
         * Level tag (9 = level-2 28-byte grid record; 8 = level-3 variable cell record).
         */
        public long tag() { return tag; }
        public void setTag(long _v) { _dirty = true; tag = _v; }

        /**
         * Up to 4 absolute file byte offsets into level 3 (0 = unused slot).
         */
        public List<Long> children() { return children; }
        public void setChildren(List<Long> _v) { _dirty = true; children = _v; }

        /**
         * Number of level-4 leaf byte offsets in this level-3 cell.
         */
        public Long numLeafRefs() { return numLeafRefs; }
        public void setNumLeafRefs(Long _v) { _dirty = true; numLeafRefs = _v; }

        /**
         * Absolute file byte offsets into level 4.
         */
        public List<Long> leafRefs() { return leafRefs; }
        public void setLeafRefs(List<Long> _v) { _dirty = true; leafRefs = _v; }
        public LandmarkIdx _root() { return _root; }
        public void set_root(LandmarkIdx _v) { _dirty = true; _root = _v; }
        public LandmarkIdx.SpatialNodeList _parent() { return _parent; }
        public void set_parent(LandmarkIdx.SpatialNodeList _v) { _dirty = true; _parent = _v; }
    }
    public static class SpatialNodeList extends KaitaiStruct.ReadWrite {
        public static SpatialNodeList fromFile(String fileName) throws IOException {
            return new SpatialNodeList(new ByteBufferKaitaiStream(fileName));
        }
        public SpatialNodeList() {
            this(null, null, null);
        }

        public SpatialNodeList(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpatialNodeList(KaitaiStream _io, LandmarkIdx _parent) {
            this(_io, _parent, null);
        }

        public SpatialNodeList(KaitaiStream _io, LandmarkIdx _parent, LandmarkIdx _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nodes = new ArrayList<SpatialNode>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    SpatialNode _t_nodes = new SpatialNode(this._io, this, _root);
                    try {
                        _t_nodes._read();
                    } finally {
                        this.nodes.add(_t_nodes);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.nodes.size(); i++) {
                this.nodes.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.nodes.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("nodes", 0, this._io.size() - this._io.pos());
                this.nodes.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("nodes", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.nodes.size(); i++) {
                if (!Objects.equals(this.nodes.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("nodes", _root(), this.nodes.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.nodes.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("nodes", this, this.nodes.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<SpatialNode> nodes;
        private LandmarkIdx _root;
        private LandmarkIdx _parent;
        public List<SpatialNode> nodes() { return nodes; }
        public void setNodes(List<SpatialNode> _v) { _dirty = true; nodes = _v; }
        public LandmarkIdx _root() { return _root; }
        public void set_root(LandmarkIdx _v) { _dirty = true; _root = _v; }
        public LandmarkIdx _parent() { return _parent; }
        public void set_parent(LandmarkIdx _v) { _dirty = true; _parent = _v; }
    }
    private Integer leafStart;
    public Integer leafStart() {
        if (this.leafStart != null)
            return this.leafStart;
        this.leafStart = ((Number) (_io().size() - ((Number) (header().leafCount())).longValue() * 12)).intValue();
        return this.leafStart;
    }
    public void _invalidateLeafStart() { this.leafStart = null; }
    private Integer lenSpatialNodesRaw;
    public Integer lenSpatialNodesRaw() {
        if (this.lenSpatialNodesRaw != null)
            return this.lenSpatialNodesRaw;
        this.lenSpatialNodesRaw = ((Number) (leafStart() - level1End())).intValue();
        return this.lenSpatialNodesRaw;
    }
    public void _invalidateLenSpatialNodesRaw() { this.lenSpatialNodesRaw = null; }
    private Integer level1End;
    public Integer level1End() {
        if (this.level1End != null)
            return this.level1End;
        this.level1End = ((Number) (24 + ((Number) (header().level1Count())).longValue() * ((Number) (header().l1RecordSize())).longValue())).intValue();
        return this.level1End;
    }
    public void _invalidateLevel1End() { this.level1End = null; }
    private FileHeader header;
    private List<GridRecord> level1;
    private SpatialNodeList spatialNodesRaw;
    private List<LeafRecord> level4;
    private LandmarkIdx _root;
    private KaitaiStruct.ReadWrite _parent;
    private List<byte[]> _raw_level1;
    private byte[] _raw_spatialNodesRaw;
    public FileHeader header() { return header; }
    public void setHeader(FileHeader _v) { _dirty = true; header = _v; }
    public List<GridRecord> level1() { return level1; }
    public void setLevel1(List<GridRecord> _v) { _dirty = true; level1 = _v; }

    /**
     * Contiguous level-2 (tag=9) and level-3 (tag=8) records between level 1 and the leaf table.
     */
    public SpatialNodeList spatialNodesRaw() { return spatialNodesRaw; }
    public void setSpatialNodesRaw(SpatialNodeList _v) { _dirty = true; spatialNodesRaw = _v; }
    public List<LeafRecord> level4() { return level4; }
    public void setLevel4(List<LeafRecord> _v) { _dirty = true; level4 = _v; }
    public LandmarkIdx _root() { return _root; }
    public void set_root(LandmarkIdx _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public List<byte[]> _raw_level1() { return _raw_level1; }
    public void set_raw_Level1(List<byte[]> _v) { _dirty = true; _raw_level1 = _v; }
    public byte[] _raw_spatialNodesRaw() { return _raw_spatialNodesRaw; }
    public void set_raw_SpatialNodesRaw(byte[] _v) { _dirty = true; _raw_spatialNodesRaw = _v; }
}
