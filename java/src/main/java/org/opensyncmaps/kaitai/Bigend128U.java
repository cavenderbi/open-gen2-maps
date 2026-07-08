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
 * Unsigned big-endian base-128 integer used across Ford SYNC 2 (Wolverine) lmore_data files.
 * Continuation bit convention is inverted relative to standard LEB128/VLQ:
 * - Bit 7 clear (0x00..0x7f): more bytes follow
 * - Bit 7 set   (0x80..0xff): final byte (low 7 bits are LSB)
 * Verified against NavMapPluginMyGlobal.dll 0x103ab394.
 */
public class Bigend128U extends KaitaiStruct.ReadWrite {
    public static Bigend128U fromFile(String fileName) throws IOException {
        return new Bigend128U(new ByteBufferKaitaiStream(fileName));
    }
    public Bigend128U() {
        this(null, null, null);
    }

    public Bigend128U(KaitaiStream _io) {
        this(_io, null, null);
    }

    public Bigend128U(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public Bigend128U(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, Bigend128U _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.groups = new ArrayList<Group>();
        {
            Group _it;
            int i = 0;
            do {
                Group _t_groups = new Group(this._io, this, _root);
                try {
                    _t_groups._read();
                } finally {
                    _it = _t_groups;
                    this.groups.add(_it);
                }
                i++;
            } while (!(_it.isLast()));
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.groups.size(); i++) {
            this.groups.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        for (int i = 0; i < this.groups.size(); i++) {
            this.groups.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (this.groups.size() == 0)
            throw new ConsistencyError("groups", 0, this.groups.size());
        for (int i = 0; i < this.groups.size(); i++) {
            if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("groups", _root(), this.groups.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("groups", this, this.groups.get(((Number) (i)).intValue())._parent());
            {
                Group _it = this.groups.get(((Number) (i)).intValue());
                if (_it.isLast() != (i == this.groups.size() - 1))
                    throw new ConsistencyError("groups", i == this.groups.size() - 1, _it.isLast());
            }
        }
        _dirty = false;
    }
    public static class Group extends KaitaiStruct.ReadWrite {
        public static Group fromFile(String fileName) throws IOException {
            return new Group(new ByteBufferKaitaiStream(fileName));
        }
        public Group() {
            this(null, null, null);
        }

        public Group(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Group(KaitaiStream _io, Bigend128U _parent) {
            this(_io, _parent, null);
        }

        public Group(KaitaiStream _io, Bigend128U _parent, Bigend128U _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.raw = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.raw);
        }

        public void _check() {
            _dirty = false;
        }
        private Boolean isLast;
        public Boolean isLast() {
            if (this.isLast != null)
                return this.isLast;
            this.isLast = (raw() & 128) != 0;
            return this.isLast;
        }
        public void _invalidateIsLast() { this.isLast = null; }
        private Integer val;
        public Integer val() {
            if (this.val != null)
                return this.val;
            this.val = ((Number) (raw() & 127)).intValue();
            return this.val;
        }
        public void _invalidateVal() { this.val = null; }
        private int raw;
        private Bigend128U _root;
        private Bigend128U _parent;
        public int raw() { return raw; }
        public void setRaw(int _v) { _dirty = true; raw = _v; }
        public Bigend128U _root() { return _root; }
        public void set_root(Bigend128U _v) { _dirty = true; _root = _v; }
        public Bigend128U _parent() { return _parent; }
        public void set_parent(Bigend128U _v) { _dirty = true; _parent = _v; }
    }
    private Integer len;
    public Integer len() {
        if (this.len != null)
            return this.len;
        this.len = ((Number) (groups().size())).intValue();
        return this.len;
    }
    public void _invalidateLen() { this.len = null; }
    private Integer value;

    /**
     * Decoded unsigned integer value (supports up to 56-bit / 8-byte encodings).
     */
    public Integer value() {
        if (this.value != null)
            return this.value;
        this.value = ((Number) (((((((groups().get(((Number) (len() - 1)).intValue()).val() + (len() >= 2 ? groups().get(((Number) (len() - 2)).intValue()).val() << 7 : 0)) + (len() >= 3 ? groups().get(((Number) (len() - 3)).intValue()).val() << 14 : 0)) + (len() >= 4 ? groups().get(((Number) (len() - 4)).intValue()).val() << 21 : 0)) + (len() >= 5 ? groups().get(((Number) (len() - 5)).intValue()).val() << 28 : 0)) + (len() >= 6 ? groups().get(((Number) (len() - 6)).intValue()).val() << 35 : 0)) + (len() >= 7 ? groups().get(((Number) (len() - 7)).intValue()).val() << 42 : 0)) + (len() >= 8 ? groups().get(((Number) (len() - 8)).intValue()).val() << 49 : 0))).intValue();
        return this.value;
    }
    public void _invalidateValue() { this.value = null; }
    private List<Group> groups;
    private Bigend128U _root;
    private KaitaiStruct.ReadWrite _parent;
    public List<Group> groups() { return groups; }
    public void setGroups(List<Group> _v) { _dirty = true; groups = _v; }
    public Bigend128U _root() { return _root; }
    public void set_root(Bigend128U _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
