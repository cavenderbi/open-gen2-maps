// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Confirmed binary dictionary format for Data/tmdb/poi_nauc.dict (A4, A12) and
 * Data/tmdb/poi_anz.dict (K8), read by NavMapPluginMyGlobal.dll FUN_10443144.
 * 
 * Stores a 4-byte remaining body size followed by [NUL-terminated UTF-8 character]
 * [u4 symbol_id] entries in strictly ascending Unicode codepoint order, forming a
 * 1..N bijection used by speller trie labels.
 */
public class PoiDict extends KaitaiStruct.ReadWrite {
    public static PoiDict fromFile(String fileName) throws IOException {
        return new PoiDict(new ByteBufferKaitaiStream(fileName));
    }
    public PoiDict() {
        this(null, null, null);
    }

    public PoiDict(KaitaiStream _io) {
        this(_io, null, null);
    }

    public PoiDict(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public PoiDict(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiDict _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.bodySize = this._io.readU4le();
        this._raw_body = this._io.readBytes(bodySize());
        KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
        this.body = new DictBody(_io__raw_body, this, _root);
        this.body._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        this.body._fetchInstances();
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU4le(this.bodySize);
        final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(bodySize());
        this._io.addChildStream(_io__raw_body);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (bodySize()));
            final PoiDict _this = this;
            _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_body = _io__raw_body.toByteArray();
                    if (_this._raw_body.length != bodySize())
                        throw new ConsistencyError("raw(body)", bodySize(), _this._raw_body.length);
                    parent.writeBytes(_this._raw_body);
                }
            });
        }
        this.body._write_Seq(_io__raw_body);
    }

    public void _check() {
        if (!Objects.equals(this.body._root(), _root()))
            throw new ConsistencyError("body", _root(), this.body._root());
        if (!Objects.equals(this.body._parent(), this))
            throw new ConsistencyError("body", this, this.body._parent());
        _dirty = false;
    }
    public static class DictBody extends KaitaiStruct.ReadWrite {
        public static DictBody fromFile(String fileName) throws IOException {
            return new DictBody(new ByteBufferKaitaiStream(fileName));
        }
        public DictBody() {
            this(null, null, null);
        }

        public DictBody(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DictBody(KaitaiStream _io, PoiDict _parent) {
            this(_io, _parent, null);
        }

        public DictBody(KaitaiStream _io, PoiDict _parent, PoiDict _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entries = new ArrayList<DictEntry>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    DictEntry _t_entries = new DictEntry(this._io, this, _root);
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.entries.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<DictEntry> entries;
        private PoiDict _root;
        private PoiDict _parent;
        public List<DictEntry> entries() { return entries; }
        public void setEntries(List<DictEntry> _v) { _dirty = true; entries = _v; }
        public PoiDict _root() { return _root; }
        public void set_root(PoiDict _v) { _dirty = true; _root = _v; }
        public PoiDict _parent() { return _parent; }
        public void set_parent(PoiDict _v) { _dirty = true; _parent = _v; }
    }
    public static class DictEntry extends KaitaiStruct.ReadWrite {
        public static DictEntry fromFile(String fileName) throws IOException {
            return new DictEntry(new ByteBufferKaitaiStream(fileName));
        }
        public DictEntry() {
            this(null, null, null);
        }

        public DictEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DictEntry(KaitaiStream _io, PoiDict.DictBody _parent) {
            this(_io, _parent, null);
        }

        public DictEntry(KaitaiStream _io, PoiDict.DictBody _parent, PoiDict _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.character = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            this.symbolId = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes((this.character).getBytes(Charset.forName("UTF-8")));
            this._io.writeU1(0);
            this._io.writeU4le(this.symbolId);
        }

        public void _check() {
            if (KaitaiStream.byteArrayIndexOf((this.character).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                throw new ConsistencyError("character", -1, KaitaiStream.byteArrayIndexOf((this.character).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            _dirty = false;
        }
        private String character;
        private long symbolId;
        private PoiDict _root;
        private PoiDict.DictBody _parent;

        /**
         * Single UTF-8 encoded Unicode codepoint (1..4 bytes before NUL).
         */
        public String character() { return character; }
        public void setCharacter(String _v) { _dirty = true; character = _v; }

        /**
         * 1-based speller symbol ID assigned to this character.
         */
        public long symbolId() { return symbolId; }
        public void setSymbolId(long _v) { _dirty = true; symbolId = _v; }
        public PoiDict _root() { return _root; }
        public void set_root(PoiDict _v) { _dirty = true; _root = _v; }
        public PoiDict.DictBody _parent() { return _parent; }
        public void set_parent(PoiDict.DictBody _v) { _dirty = true; _parent = _v; }
    }
    private long bodySize;
    private DictBody body;
    private PoiDict _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_body;

    /**
     * Byte length of remaining entries (equals file size - 4).
     */
    public long bodySize() { return bodySize; }
    public void setBodySize(long _v) { _dirty = true; bodySize = _v; }
    public DictBody body() { return body; }
    public void setBody(DictBody _v) { _dirty = true; body = _v; }
    public PoiDict _root() { return _root; }
    public void set_root(PoiDict _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_body() { return _raw_body; }
    public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
}
