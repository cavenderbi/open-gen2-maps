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
 * Canonical Huffman codebook file read by 0x103a14d8 (hard-coded 5 tables) ->
 * 0x103a130c, cached at 0x10955188 via 0x103b5330. Decoded via 0x103ade18:
 * Table 3 serves uncompressed road headers; Table 4 serves compressed road headers.
 */
public class LmoreTables extends KaitaiStruct.ReadWrite {
    public static LmoreTables fromFile(String fileName) throws IOException {
        return new LmoreTables(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreTables() {
        this(null, null, null);
    }

    public LmoreTables(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreTables(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreTables(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreTables _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.tables = new ArrayList<HuffmanTable>();
        for (int i = 0; i < 5; i++) {
            HuffmanTable _t_tables = new HuffmanTable(this._io, this, _root);
            try {
                _t_tables._read();
            } finally {
                this.tables.add(_t_tables);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.tables.size(); i++) {
            this.tables.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        for (int i = 0; i < this.tables.size(); i++) {
            this.tables.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (this.tables.size() != 5)
            throw new ConsistencyError("tables", 5, this.tables.size());
        for (int i = 0; i < this.tables.size(); i++) {
            if (!Objects.equals(this.tables.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("tables", _root(), this.tables.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.tables.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("tables", this, this.tables.get(((Number) (i)).intValue())._parent());
        }
        _dirty = false;
    }
    public static class HuffmanBucket extends KaitaiStruct.ReadWrite {
        public static HuffmanBucket fromFile(String fileName) throws IOException {
            return new HuffmanBucket(new ByteBufferKaitaiStream(fileName));
        }
        public HuffmanBucket() {
            this(null, null, null);
        }

        public HuffmanBucket(KaitaiStream _io) {
            this(_io, null, null);
        }

        public HuffmanBucket(KaitaiStream _io, LmoreTables.HuffmanTable _parent) {
            this(_io, _parent, null);
        }

        public HuffmanBucket(KaitaiStream _io, LmoreTables.HuffmanTable _parent, LmoreTables _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstCode = this._io.readU4le();
            this.bitLenAndBase = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.firstCode);
            this._io.writeU4le(this.bitLenAndBase);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer bitLength;
        public Integer bitLength() {
            if (this.bitLength != null)
                return this.bitLength;
            this.bitLength = ((Number) (bitLenAndBase() & 255)).intValue();
            return this.bitLength;
        }
        public void _invalidateBitLength() { this.bitLength = null; }
        private Integer symbolBase;
        public Integer symbolBase() {
            if (this.symbolBase != null)
                return this.symbolBase;
            this.symbolBase = ((Number) (bitLenAndBase() >> 8)).intValue();
            return this.symbolBase;
        }
        public void _invalidateSymbolBase() { this.symbolBase = null; }
        private long firstCode;
        private long bitLenAndBase;
        private LmoreTables _root;
        private LmoreTables.HuffmanTable _parent;

        /**
         * Smallest left-aligned 32-bit canonical Huffman code in this bucket.
         */
        public long firstCode() { return firstCode; }
        public void setFirstCode(long _v) { _dirty = true; firstCode = _v; }
        public long bitLenAndBase() { return bitLenAndBase; }
        public void setBitLenAndBase(long _v) { _dirty = true; bitLenAndBase = _v; }
        public LmoreTables _root() { return _root; }
        public void set_root(LmoreTables _v) { _dirty = true; _root = _v; }
        public LmoreTables.HuffmanTable _parent() { return _parent; }
        public void set_parent(LmoreTables.HuffmanTable _v) { _dirty = true; _parent = _v; }
    }
    public static class HuffmanTable extends KaitaiStruct.ReadWrite {
        public static HuffmanTable fromFile(String fileName) throws IOException {
            return new HuffmanTable(new ByteBufferKaitaiStream(fileName));
        }
        public HuffmanTable() {
            this(null, null, null);
        }

        public HuffmanTable(KaitaiStream _io) {
            this(_io, null, null);
        }

        public HuffmanTable(KaitaiStream _io, LmoreTables _parent) {
            this(_io, _parent, null);
        }

        public HuffmanTable(KaitaiStream _io, LmoreTables _parent, LmoreTables _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nBuckets = this._io.readU4le();
            this.nSymbols = this._io.readU4le();
            this.symbolStride = this._io.readU4le();
            this.sentinelIndex = this._io.readU4le();
            this.buckets = new ArrayList<HuffmanBucket>();
            for (int i = 0; i < nBuckets(); i++) {
                HuffmanBucket _t_buckets = new HuffmanBucket(this._io, this, _root);
                try {
                    _t_buckets._read();
                } finally {
                    this.buckets.add(_t_buckets);
                }
            }
            this.symbols = new ArrayList<byte[]>();
            for (int i = 0; i < nSymbols(); i++) {
                this.symbols.add(this._io.readBytes(symbolStride()));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.buckets.size(); i++) {
                this.buckets.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.symbols.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.nBuckets);
            this._io.writeU4le(this.nSymbols);
            this._io.writeU4le(this.symbolStride);
            this._io.writeU4le(this.sentinelIndex);
            for (int i = 0; i < this.buckets.size(); i++) {
                this.buckets.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.symbols.size(); i++) {
                this._io.writeBytes(this.symbols.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.buckets.size() != nBuckets())
                throw new ConsistencyError("buckets", nBuckets(), this.buckets.size());
            for (int i = 0; i < this.buckets.size(); i++) {
                if (!Objects.equals(this.buckets.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("buckets", _root(), this.buckets.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.buckets.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("buckets", this, this.buckets.get(((Number) (i)).intValue())._parent());
            }
            if (this.symbols.size() != nSymbols())
                throw new ConsistencyError("symbols", nSymbols(), this.symbols.size());
            for (int i = 0; i < this.symbols.size(); i++) {
                if (this.symbols.get(((Number) (i)).intValue()).length != symbolStride())
                    throw new ConsistencyError("symbols", symbolStride(), this.symbols.get(((Number) (i)).intValue()).length);
            }
            _dirty = false;
        }
        private long nBuckets;
        private long nSymbols;
        private long symbolStride;
        private long sentinelIndex;
        private List<HuffmanBucket> buckets;
        private List<byte[]> symbols;
        private LmoreTables _root;
        private LmoreTables _parent;
        public long nBuckets() { return nBuckets; }
        public void setNBuckets(long _v) { _dirty = true; nBuckets = _v; }
        public long nSymbols() { return nSymbols; }
        public void setNSymbols(long _v) { _dirty = true; nSymbols = _v; }
        public long symbolStride() { return symbolStride; }
        public void setSymbolStride(long _v) { _dirty = true; symbolStride = _v; }
        public long sentinelIndex() { return sentinelIndex; }
        public void setSentinelIndex(long _v) { _dirty = true; sentinelIndex = _v; }
        public List<HuffmanBucket> buckets() { return buckets; }
        public void setBuckets(List<HuffmanBucket> _v) { _dirty = true; buckets = _v; }
        public List<byte[]> symbols() { return symbols; }
        public void setSymbols(List<byte[]> _v) { _dirty = true; symbols = _v; }
        public LmoreTables _root() { return _root; }
        public void set_root(LmoreTables _v) { _dirty = true; _root = _v; }
        public LmoreTables _parent() { return _parent; }
        public void set_parent(LmoreTables _v) { _dirty = true; _parent = _v; }
    }
    private List<HuffmanTable> tables;
    private LmoreTables _root;
    private KaitaiStruct.ReadWrite _parent;
    public List<HuffmanTable> tables() { return tables; }
    public void setTables(List<HuffmanTable> _v) { _dirty = true; tables = _v; }
    public LmoreTables _root() { return _root; }
    public void set_root(LmoreTables _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
