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
 * Signed sign-magnitude big-endian base-128 integer from NavMapPluginMyGlobal.dll 0x103ab3cc.
 * Byte 0:
 * - Bit 7 (0x80): 1 = final byte, 0 = continuation bytes follow
 * - Bit 6 (0x40): 1 = negative magnitude
 * - Bits 5..0 (0x3f): top 6 bits of magnitude
 * Subsequent bytes (while prev bit 7 == 0):
 * - Bit 7 (0x80): 1 = final byte
 * - Bits 6..0 (0x7f): next 7 bits of magnitude
 */
public class Bigend128S extends KaitaiStruct.ReadWrite {
    public static Bigend128S fromFile(String fileName) throws IOException {
        return new Bigend128S(new ByteBufferKaitaiStream(fileName));
    }
    public Bigend128S() {
        this(null, null, null);
    }

    public Bigend128S(KaitaiStream _io) {
        this(_io, null, null);
    }

    public Bigend128S(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public Bigend128S(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, Bigend128S _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.first = this._io.readU1();
        if ((first() & 128) == 0) {
            this.tail = new ArrayList<TailGroup>();
            {
                TailGroup _it;
                int i = 0;
                do {
                    TailGroup _t_tail = new TailGroup(this._io, this, _root);
                    try {
                        _t_tail._read();
                    } finally {
                        _it = _t_tail;
                        this.tail.add(_it);
                    }
                    i++;
                } while (!(_it.isLast()));
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        if ((first() & 128) == 0) {
            for (int i = 0; i < this.tail.size(); i++) {
                this.tail.get(((Number) (i)).intValue())._fetchInstances();
            }
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU1(this.first);
        if ((first() & 128) == 0) {
            for (int i = 0; i < this.tail.size(); i++) {
                this.tail.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
    }

    public void _check() {
        if ((first() & 128) == 0) {
            if (this.tail.size() == 0)
                throw new ConsistencyError("tail", 0, this.tail.size());
            for (int i = 0; i < this.tail.size(); i++) {
                if (!Objects.equals(this.tail.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("tail", _root(), this.tail.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.tail.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("tail", this, this.tail.get(((Number) (i)).intValue())._parent());
                {
                    TailGroup _it = this.tail.get(((Number) (i)).intValue());
                    if (_it.isLast() != (i == this.tail.size() - 1))
                        throw new ConsistencyError("tail", i == this.tail.size() - 1, _it.isLast());
                }
            }
        }
        _dirty = false;
    }
    public static class TailGroup extends KaitaiStruct.ReadWrite {
        public static TailGroup fromFile(String fileName) throws IOException {
            return new TailGroup(new ByteBufferKaitaiStream(fileName));
        }
        public TailGroup() {
            this(null, null, null);
        }

        public TailGroup(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TailGroup(KaitaiStream _io, Bigend128S _parent) {
            this(_io, _parent, null);
        }

        public TailGroup(KaitaiStream _io, Bigend128S _parent, Bigend128S _root) {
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
        private Bigend128S _root;
        private Bigend128S _parent;
        public int raw() { return raw; }
        public void setRaw(int _v) { _dirty = true; raw = _v; }
        public Bigend128S _root() { return _root; }
        public void set_root(Bigend128S _v) { _dirty = true; _root = _v; }
        public Bigend128S _parent() { return _parent; }
        public void set_parent(Bigend128S _v) { _dirty = true; _parent = _v; }
    }
    private Integer firstVal;
    public Integer firstVal() {
        if (this.firstVal != null)
            return this.firstVal;
        this.firstVal = ((Number) (first() & 63)).intValue();
        return this.firstVal;
    }
    public void _invalidateFirstVal() { this.firstVal = null; }
    private Boolean isNegative;
    public Boolean isNegative() {
        if (this.isNegative != null)
            return this.isNegative;
        this.isNegative = (first() & 64) != 0;
        return this.isNegative;
    }
    public void _invalidateIsNegative() { this.isNegative = null; }
    private Integer magnitude;
    public Integer magnitude() {
        if (this.magnitude != null)
            return this.magnitude;
        this.magnitude = ((Number) ((tailLen() == 0 ? firstVal() : (((((((firstVal() << 7 * tailLen()) + tail().get(((Number) (tailLen() - 1)).intValue()).val()) + (tailLen() >= 2 ? tail().get(((Number) (tailLen() - 2)).intValue()).val() << 7 : 0)) + (tailLen() >= 3 ? tail().get(((Number) (tailLen() - 3)).intValue()).val() << 14 : 0)) + (tailLen() >= 4 ? tail().get(((Number) (tailLen() - 4)).intValue()).val() << 21 : 0)) + (tailLen() >= 5 ? tail().get(((Number) (tailLen() - 5)).intValue()).val() << 28 : 0)) + (tailLen() >= 6 ? tail().get(((Number) (tailLen() - 6)).intValue()).val() << 35 : 0)) + (tailLen() >= 7 ? tail().get(((Number) (tailLen() - 7)).intValue()).val() << 42 : 0)))).intValue();
        return this.magnitude;
    }
    public void _invalidateMagnitude() { this.magnitude = null; }
    private Integer tailLen;
    public Integer tailLen() {
        if (this.tailLen != null)
            return this.tailLen;
        this.tailLen = ((Number) (((first() & 128) != 0 ? ((int) 0) : ((Number) (tail().size())).intValue()))).intValue();
        return this.tailLen;
    }
    public void _invalidateTailLen() { this.tailLen = null; }
    private Integer value;
    public Integer value() {
        if (this.value != null)
            return this.value;
        this.value = ((Number) ((isNegative() ? -(magnitude()) : magnitude()))).intValue();
        return this.value;
    }
    public void _invalidateValue() { this.value = null; }
    private int first;
    private List<TailGroup> tail;
    private Bigend128S _root;
    private KaitaiStruct.ReadWrite _parent;
    public int first() { return first; }
    public void setFirst(int _v) { _dirty = true; first = _v; }
    public List<TailGroup> tail() { return tail; }
    public void setTail(List<TailGroup> _v) { _dirty = true; tail = _v; }
    public Bigend128S _root() { return _root; }
    public void set_root(Bigend128S _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
