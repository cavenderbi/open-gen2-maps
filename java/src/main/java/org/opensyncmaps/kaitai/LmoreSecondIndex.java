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
 * Flat array of 32-byte records indexing spatial quadtree cells into
 * data.binary<family>, shapes_points.binary, and shapes_attribute.binary.
 * Level/family 0 pages 400-row blocks (0x103bb534); non-base families >= 1
 * compact into memory in 0x103bae0c. Verified against 100% of A12 (330,134),
 * A4 (211,799), and F11 (713,513) records.
 */
public class LmoreSecondIndex extends KaitaiStruct.ReadWrite {
    public static LmoreSecondIndex fromFile(String fileName) throws IOException {
        return new LmoreSecondIndex(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreSecondIndex() {
        this(null, null, null);
    }

    public LmoreSecondIndex(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreSecondIndex(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreSecondIndex(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreSecondIndex _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.records = new ArrayList<IndexRecord>();
        {
            int i = 0;
            while (!this._io.isEof()) {
                IndexRecord _t_records = new IndexRecord(this._io, this, _root);
                try {
                    _t_records._read();
                } finally {
                    this.records.add(_t_records);
                }
                i++;
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.records.size(); i++) {
            this.records.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        for (int i = 0; i < this.records.size(); i++) {
            if (this._io.isEof())
                throw new ConsistencyError("records", 0, this._io.size() - this._io.pos());
            this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
        if (!(this._io.isEof()))
            throw new ConsistencyError("records", 0, this._io.size() - this._io.pos());
    }

    public void _check() {
        for (int i = 0; i < this.records.size(); i++) {
            if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
        }
        _dirty = false;
    }
    public static class IndexRecord extends KaitaiStruct.ReadWrite {
        public static IndexRecord fromFile(String fileName) throws IOException {
            return new IndexRecord(new ByteBufferKaitaiStream(fileName));
        }
        public IndexRecord() {
            this(null, null, null);
        }

        public IndexRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public IndexRecord(KaitaiStream _io, LmoreSecondIndex _parent) {
            this(_io, _parent, null);
        }

        public IndexRecord(KaitaiStream _io, LmoreSecondIndex _parent, LmoreSecondIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.keyLo = this._io.readU4le();
            this.keyHi = this._io.readU4le();
            this.dataOffset = this._io.readU4le();
            this.dataLength = this._io.readU4le();
            this.shapesOffset = this._io.readU4le();
            this.shapesLength = this._io.readU4le();
            this.attrOffset = this._io.readU4le();
            this.attrLength = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.keyLo);
            this._io.writeU4le(this.keyHi);
            this._io.writeU4le(this.dataOffset);
            this._io.writeU4le(this.dataLength);
            this._io.writeU4le(this.shapesOffset);
            this._io.writeU4le(this.shapesLength);
            this._io.writeU4le(this.attrOffset);
            this._io.writeU4le(this.attrLength);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer depth;

        /**
         * Quadtree bisection depth (bits 5..0; 1..17 on A4/A12, 1..18 on F11).
         */
        public Integer depth() {
            if (this.depth != null)
                return this.depth;
            this.depth = ((Number) (keyLo() & 63)).intValue();
            return this.depth;
        }
        public void _invalidateDepth() { this.depth = null; }
        private Integer family;

        /**
         * 4-bit hierarchy family / data.binary<N> file selector (bits 61..58; masked out by 0x10944110).
         */
        public Integer family() {
            if (this.family != null)
                return this.family;
            this.family = ((Number) (keyHi() >> 26 & 15)).intValue();
            return this.family;
        }
        public void _invalidateFamily() { this.family = null; }
        private Boolean isEmpty;
        public Boolean isEmpty() {
            if (this.isEmpty != null)
                return this.isEmpty;
            this.isEmpty =  ((dataLength() == 0) && (shapesLength() == 0) && (attrLength() == 0)) ;
            return this.isEmpty;
        }
        public void _invalidateIsEmpty() { this.isEmpty = null; }
        private Integer keyHiMasked;

        /**
         * Quadtree path levels 1..13 (2 bits per level MSB-first down from bit 25).
         */
        public Integer keyHiMasked() {
            if (this.keyHiMasked != null)
                return this.keyHiMasked;
            this.keyHiMasked = ((Number) (keyHi() & 67108863)).intValue();
            return this.keyHiMasked;
        }
        public void _invalidateKeyHiMasked() { this.keyHiMasked = null; }
        private Integer reservedTop2;

        /**
         * Top bits 63..62 (masked out by 0x10944110; always 0 on A4/A12/F11).
         */
        public Integer reservedTop2() {
            if (this.reservedTop2 != null)
                return this.reservedTop2;
            this.reservedTop2 = ((Number) (keyHi() >> 30 & 3)).intValue();
            return this.reservedTop2;
        }
        public void _invalidateReservedTop2() { this.reservedTop2 = null; }
        private long keyLo;
        private long keyHi;
        private long dataOffset;
        private long dataLength;
        private long shapesOffset;
        private long shapesLength;
        private long attrOffset;
        private long attrLength;
        private LmoreSecondIndex _root;
        private LmoreSecondIndex _parent;
        public long keyLo() { return keyLo; }
        public void setKeyLo(long _v) { _dirty = true; keyLo = _v; }
        public long keyHi() { return keyHi; }
        public void setKeyHi(long _v) { _dirty = true; keyHi = _v; }

        /**
         * Byte offset in data.binary<family>.
         */
        public long dataOffset() { return dataOffset; }
        public void setDataOffset(long _v) { _dirty = true; dataOffset = _v; }

        /**
         * Shard byte length in data.binary<family> (0 indicates empty quadtree cell).
         */
        public long dataLength() { return dataLength; }
        public void setDataLength(long _v) { _dirty = true; dataLength = _v; }

        /**
         * Byte offset in shapes_points.binary (nonzero on family 0 only).
         */
        public long shapesOffset() { return shapesOffset; }
        public void setShapesOffset(long _v) { _dirty = true; shapesOffset = _v; }
        public long shapesLength() { return shapesLength; }
        public void setShapesLength(long _v) { _dirty = true; shapesLength = _v; }

        /**
         * Byte offset of zlib stream in shapes_attribute.binary (nonzero on family 0 only).
         */
        public long attrOffset() { return attrOffset; }
        public void setAttrOffset(long _v) { _dirty = true; attrOffset = _v; }
        public long attrLength() { return attrLength; }
        public void setAttrLength(long _v) { _dirty = true; attrLength = _v; }
        public LmoreSecondIndex _root() { return _root; }
        public void set_root(LmoreSecondIndex _v) { _dirty = true; _root = _v; }
        public LmoreSecondIndex _parent() { return _parent; }
        public void set_parent(LmoreSecondIndex _v) { _dirty = true; _parent = _v; }
    }
    private List<IndexRecord> records;
    private LmoreSecondIndex _root;
    private KaitaiStruct.ReadWrite _parent;
    public List<IndexRecord> records() { return records; }
    public void setRecords(List<IndexRecord> _v) { _dirty = true; records = _v; }
    public LmoreSecondIndex _root() { return _root; }
    public void set_root(LmoreSecondIndex _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
