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


/**
 * Single unsharded geometry cache record at byte offset [road + 0x3c] in
 * cached_shape_point.binary (opened on navCore + 0x40, read by 0x103b5764).
 * Coordinates are 1e-5 degree ticks decoded as (uint32(base_lat + dx), uint32(base_lon + dy))
 * with 32-bit wraparound; reversed when (road_key_ordinal & 0x8000) == 0.
 */
public class LmoreCachedShapePoint extends KaitaiStruct.ReadWrite {
    public static LmoreCachedShapePoint fromFile(String fileName) throws IOException {
        return new LmoreCachedShapePoint(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreCachedShapePoint() {
        this(null, null, null);
    }

    public LmoreCachedShapePoint(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreCachedShapePoint(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreCachedShapePoint(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreCachedShapePoint _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.streamLen = this._io.readU2le();
        this.pointCount = this._io.readU2le();
        this._raw_stream = this._io.readBytes(streamLen());
        KaitaiStream _io__raw_stream = new ByteBufferKaitaiStream(this._raw_stream);
        this.stream = new PointStream(_io__raw_stream, this, _root, pointCount());
        this.stream._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        this.stream._fetchInstances();
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU2le(this.streamLen);
        this._io.writeU2le(this.pointCount);
        final KaitaiStream _io__raw_stream = new ByteBufferKaitaiStream(streamLen());
        this._io.addChildStream(_io__raw_stream);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (streamLen()));
            final LmoreCachedShapePoint _this = this;
            _io__raw_stream.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_stream = _io__raw_stream.toByteArray();
                    if (_this._raw_stream.length != streamLen())
                        throw new ConsistencyError("raw(stream)", streamLen(), _this._raw_stream.length);
                    parent.writeBytes(_this._raw_stream);
                }
            });
        }
        this.stream._write_Seq(_io__raw_stream);
    }

    public void _check() {
        if (!Objects.equals(this.stream._root(), _root()))
            throw new ConsistencyError("stream", _root(), this.stream._root());
        if (!Objects.equals(this.stream._parent(), this))
            throw new ConsistencyError("stream", this, this.stream._parent());
        if (this.stream.pointCount() != pointCount())
            throw new ConsistencyError("stream", pointCount(), this.stream.pointCount());
        _dirty = false;
    }
    public static class PointDelta extends KaitaiStruct.ReadWrite {
        public static PointDelta fromFile(String fileName) throws IOException {
            return new PointDelta(new ByteBufferKaitaiStream(fileName));
        }
        public PointDelta() {
            this(null, null, null);
        }

        public PointDelta(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PointDelta(KaitaiStream _io, LmoreCachedShapePoint.PointStream _parent) {
            this(_io, _parent, null);
        }

        public PointDelta(KaitaiStream _io, LmoreCachedShapePoint.PointStream _parent, LmoreCachedShapePoint _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.dx = new Bigend128U(this._io);
            this.dx._read();
            this.dy = new Bigend128U(this._io);
            this.dy._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.dx._fetchInstances();
            this.dy._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.dx._write_Seq(this._io);
            this.dy._write_Seq(this._io);
        }

        public void _check() {
            _dirty = false;
        }
        private Bigend128U dx;
        private Bigend128U dy;
        private LmoreCachedShapePoint _root;
        private LmoreCachedShapePoint.PointStream _parent;
        public Bigend128U dx() { return dx; }
        public void setDx(Bigend128U _v) { _dirty = true; dx = _v; }
        public Bigend128U dy() { return dy; }
        public void setDy(Bigend128U _v) { _dirty = true; dy = _v; }
        public LmoreCachedShapePoint _root() { return _root; }
        public void set_root(LmoreCachedShapePoint _v) { _dirty = true; _root = _v; }
        public LmoreCachedShapePoint.PointStream _parent() { return _parent; }
        public void set_parent(LmoreCachedShapePoint.PointStream _v) { _dirty = true; _parent = _v; }
    }
    public static class PointStream extends KaitaiStruct.ReadWrite {
        public PointStream(int pointCount) {
            this(null, null, null, pointCount);
        }

        public PointStream(KaitaiStream _io, int pointCount) {
            this(_io, null, null, pointCount);
        }

        public PointStream(KaitaiStream _io, LmoreCachedShapePoint _parent, int pointCount) {
            this(_io, _parent, null, pointCount);
        }

        public PointStream(KaitaiStream _io, LmoreCachedShapePoint _parent, LmoreCachedShapePoint _root, int pointCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.pointCount = pointCount;
        }
        public void _read() {
            this.baseLat = this._io.readU4le();
            this.baseLon = this._io.readU4le();
            this.deltas = new ArrayList<PointDelta>();
            for (int i = 0; i < pointCount(); i++) {
                PointDelta _t_deltas = new PointDelta(this._io, this, _root);
                try {
                    _t_deltas._read();
                } finally {
                    this.deltas.add(_t_deltas);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.deltas.size(); i++) {
                this.deltas.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.baseLat);
            this._io.writeU4le(this.baseLon);
            for (int i = 0; i < this.deltas.size(); i++) {
                this.deltas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.deltas.size() != pointCount())
                throw new ConsistencyError("deltas", pointCount(), this.deltas.size());
            for (int i = 0; i < this.deltas.size(); i++) {
                if (!Objects.equals(this.deltas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("deltas", _root(), this.deltas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.deltas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("deltas", this, this.deltas.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private long baseLat;
        private long baseLon;
        private List<PointDelta> deltas;
        private int pointCount;
        private LmoreCachedShapePoint _root;
        private LmoreCachedShapePoint _parent;
        public long baseLat() { return baseLat; }
        public void setBaseLat(long _v) { _dirty = true; baseLat = _v; }
        public long baseLon() { return baseLon; }
        public void setBaseLon(long _v) { _dirty = true; baseLon = _v; }
        public List<PointDelta> deltas() { return deltas; }
        public void setDeltas(List<PointDelta> _v) { _dirty = true; deltas = _v; }
        public int pointCount() { return pointCount; }
        public void setPointCount(int _v) { _dirty = true; pointCount = _v; }
        public LmoreCachedShapePoint _root() { return _root; }
        public void set_root(LmoreCachedShapePoint _v) { _dirty = true; _root = _v; }
        public LmoreCachedShapePoint _parent() { return _parent; }
        public void set_parent(LmoreCachedShapePoint _v) { _dirty = true; _parent = _v; }
    }
    private int streamLen;
    private int pointCount;
    private PointStream stream;
    private LmoreCachedShapePoint _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_stream;
    public int streamLen() { return streamLen; }
    public void setStreamLen(int _v) { _dirty = true; streamLen = _v; }
    public int pointCount() { return pointCount; }
    public void setPointCount(int _v) { _dirty = true; pointCount = _v; }
    public PointStream stream() { return stream; }
    public void setStream(PointStream _v) { _dirty = true; stream = _v; }
    public LmoreCachedShapePoint _root() { return _root; }
    public void set_root(LmoreCachedShapePoint _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_stream() { return _raw_stream; }
    public void set_raw_Stream(byte[] _v) { _dirty = true; _raw_stream = _v; }
}
