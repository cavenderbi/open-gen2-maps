// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import io.kaitai.struct.ConsistencyError;


/**
 * Wraps a single zlib-compressed shapes_attribute.binary extent addressed by
 * (attr_offset, attr_length) in second_index.binary.
 */
public class LmoreShapesAttributeZlib extends KaitaiStruct.ReadWrite {
    public static LmoreShapesAttributeZlib fromFile(String fileName) throws IOException {
        return new LmoreShapesAttributeZlib(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreShapesAttributeZlib() {
        this(null, null, null);
    }

    public LmoreShapesAttributeZlib(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreShapesAttributeZlib(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreShapesAttributeZlib(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttributeZlib _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this._raw__raw_body = this._io.readBytesFull();
        this._raw_body = KaitaiStream.processZlib(this._raw__raw_body);
        this.body_InnerSize = this._raw_body.length;
        KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
        this.body = new LmoreShapesAttribute(_io__raw_body);
        this.body._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        this.body._fetchInstances();
    }

    public void _write_Seq() {
        _assertNotDirty();
        final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this.body_InnerSize);
        this._io.addChildStream(_io__raw_body);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (this._io.size() - this._io.pos()));
            final LmoreShapesAttributeZlib _this = this;
            _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_body = _io__raw_body.toByteArray();
                    _this._raw__raw_body = KaitaiStream.unprocessZlib(_this._raw_body);
                    parent.writeBytes(_this._raw__raw_body);
                    if (!(parent.isEof()))
                        throw new ConsistencyError("raw(body)", 0, parent.size() - parent.pos());
                }
            });
        }
        this.body._write_Seq(_io__raw_body);
    }

    public void _check() {
        _dirty = false;
    }
    private LmoreShapesAttribute body;
    private LmoreShapesAttributeZlib _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_body;
    private int body_InnerSize;
    private byte[] _raw__raw_body;
    public LmoreShapesAttribute body() { return body; }
    public void setBody(LmoreShapesAttribute _v) { _dirty = true; body = _v; }
    public LmoreShapesAttributeZlib _root() { return _root; }
    public void set_root(LmoreShapesAttributeZlib _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_body() { return _raw_body; }
    public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    public int body_InnerSize() { return body_InnerSize; }
    public void setBody_InnerSize(int _v) { _dirty = true; body_InnerSize = _v; }
    public byte[] _raw__raw_body() { return _raw__raw_body; }
    public void set_raw__raw_Body(byte[] _v) { _dirty = true; _raw__raw_body = _v; }
}
