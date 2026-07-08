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
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Concatenated 3D landmark model records indexed by landmark.idx leaf records
 * (mod_offset, mod_length). Verified across 100% of A4 (2,661 models /
 * 1,559,808 vertices), A12 (3,392 models / 2,196,537 vertices), and K8
 * (1,164 models / 883,938 vertices) donor SD cards (7,217 models / 4,640,283
 * vertices total, 0 fallback bytes).
 * 
 * Each outer record consists of:
 *   - name_len (u4 LE), ASCII NUL-terminated name (name_len bytes)
 *   - payload_len (u4 LE), Protocol Buffers wire-format payload (payload_len bytes)
 * 
 * Native TnMapModelData::Data::MergePartialFromCodedStream
 * (NavMapPluginMyGlobal.dll!0x1025439c, NavMapPluginMyEarly.dll!0x104ca4a8):
 *   - 1 (wire_type 0, uint64): landmark_id (matches landmark.idx leaf landmark_id)
 *   - 2 (wire_type 0, signed32 sign-extended): latitude in 1e-5 degree ticks
 *   - 3 (wire_type 0, signed32 sign-extended): longitude in 1e-5 degree ticks
 *   - 4 (wire_type 0, int32): constant 1 across all 7,217 observed models
 *   - 5..7 (wire_type 0, int32): constant 0 across all 7,217 observed models
 *   - 8 (wire_type 0, int32): vertex_count (matches count of field-11 records)
 *   - 9 (wire_type 0, int32): png_length (matches byte length of field 10)
 *   - 10 (wire_type 2, length-delimited): embedded PNG texture (128x128 RGB/RGBA/Indexed
 *     across A4/A12/K8; 1x 256x256 RGB on A4)
 *   - 11 (wire_type 2, repeated): nested TnMapModelData::Vertex message
 *     (NavMapPluginMyGlobal.dll!0x102539c8 -> 0x10253568, MyEarly!0x104c96d4)
 *   Any other tag calls WireFormat::SkipField (0x1047cfe4) and never occurs on stock cards.
 * 
 * Native TnMapModelData::Vertex::MergePartialFromCodedStream (0x10253568):
 *   - Schema supports fields 1..8 (all wire_type 5, IEEE float32/fixed32).
 *   - All 4,640,283 stock vertices populate fields 1..5 (25 bytes: pos x,y,z + uv u,v);
 *     fields 6..8 are unpopulated on all 3 cards; vertex_count is always divisible by 3.
 */
public class LandmarkMod extends KaitaiStruct.ReadWrite {
    public static LandmarkMod fromFile(String fileName) throws IOException {
        return new LandmarkMod(new ByteBufferKaitaiStream(fileName));
    }
    public LandmarkMod() {
        this(null, null, null);
    }

    public LandmarkMod(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LandmarkMod(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LandmarkMod(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LandmarkMod _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.records = new ArrayList<ModelRecord>();
        {
            int i = 0;
            while (!this._io.isEof()) {
                ModelRecord _t_records = new ModelRecord(this._io, this, _root);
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

    /**
     * Standard Protocol Buffers little-endian base-128 unsigned varint.
     */
    public static class Leb128U extends KaitaiStruct.ReadWrite {
        public static Leb128U fromFile(String fileName) throws IOException {
            return new Leb128U(new ByteBufferKaitaiStream(fileName));
        }
        public Leb128U() {
            this(null, null, null);
        }

        public Leb128U(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Leb128U(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public Leb128U(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LandmarkMod _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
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
                } while (!(!(_it.hasMore())));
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
                    if (!(_it.hasMore()) != (i == this.groups.size() - 1))
                        throw new ConsistencyError("groups", i == this.groups.size() - 1, !(_it.hasMore()));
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

            public Group(KaitaiStream _io, LandmarkMod.Leb128U _parent) {
                this(_io, _parent, null);
            }

            public Group(KaitaiStream _io, LandmarkMod.Leb128U _parent, LandmarkMod _root) {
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
            private Boolean hasMore;
            public Boolean hasMore() {
                if (this.hasMore != null)
                    return this.hasMore;
                this.hasMore = (raw() & 128) != 0;
                return this.hasMore;
            }
            public void _invalidateHasMore() { this.hasMore = null; }
            private Integer val;
            public Integer val() {
                if (this.val != null)
                    return this.val;
                this.val = ((Number) (raw() & 127)).intValue();
                return this.val;
            }
            public void _invalidateVal() { this.val = null; }
            private int raw;
            private LandmarkMod _root;
            private LandmarkMod.Leb128U _parent;
            public int raw() { return raw; }
            public void setRaw(int _v) { _dirty = true; raw = _v; }
            public LandmarkMod _root() { return _root; }
            public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
            public LandmarkMod.Leb128U _parent() { return _parent; }
            public void set_parent(LandmarkMod.Leb128U _v) { _dirty = true; _parent = _v; }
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
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) (((((((((groups().get(((int) 0)).val() + (len() >= 2 ? groups().get(((int) 1)).val() << 7 : 0)) + (len() >= 3 ? groups().get(((int) 2)).val() << 14 : 0)) + (len() >= 4 ? groups().get(((int) 3)).val() << 21 : 0)) + (len() >= 5 ? groups().get(((int) 4)).val() << 28 : 0)) + (len() >= 6 ? groups().get(((int) 5)).val() << 35 : 0)) + (len() >= 7 ? groups().get(((int) 6)).val() << 42 : 0)) + (len() >= 8 ? groups().get(((int) 7)).val() << 49 : 0)) + (len() >= 9 ? groups().get(((int) 8)).val() << 56 : 0)) + (len() >= 10 ? groups().get(((int) 9)).val() << 63 : 0))).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private List<Group> groups;
        private LandmarkMod _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<Group> groups() { return groups; }
        public void setGroups(List<Group> _v) { _dirty = true; groups = _v; }
        public LandmarkMod _root() { return _root; }
        public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class ModelPayload extends KaitaiStruct.ReadWrite {
        public static ModelPayload fromFile(String fileName) throws IOException {
            return new ModelPayload(new ByteBufferKaitaiStream(fileName));
        }
        public ModelPayload() {
            this(null, null, null);
        }

        public ModelPayload(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ModelPayload(KaitaiStream _io, LandmarkMod.ModelRecord _parent) {
            this(_io, _parent, null);
        }

        public ModelPayload(KaitaiStream _io, LandmarkMod.ModelRecord _parent, LandmarkMod _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.fields = new ArrayList<WireField>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    WireField _t_fields = new WireField(this._io, this, _root);
                    try {
                        _t_fields._read();
                    } finally {
                        this.fields.add(_t_fields);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.fields.size(); i++) {
                this.fields.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.fields.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("fields", 0, this._io.size() - this._io.pos());
                this.fields.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("fields", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.fields.size(); i++) {
                if (!Objects.equals(this.fields.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("fields", _root(), this.fields.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.fields.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("fields", this, this.fields.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<WireField> fields;
        private LandmarkMod _root;
        private LandmarkMod.ModelRecord _parent;
        public List<WireField> fields() { return fields; }
        public void setFields(List<WireField> _v) { _dirty = true; fields = _v; }
        public LandmarkMod _root() { return _root; }
        public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
        public LandmarkMod.ModelRecord _parent() { return _parent; }
        public void set_parent(LandmarkMod.ModelRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class ModelRecord extends KaitaiStruct.ReadWrite {
        public static ModelRecord fromFile(String fileName) throws IOException {
            return new ModelRecord(new ByteBufferKaitaiStream(fileName));
        }
        public ModelRecord() {
            this(null, null, null);
        }

        public ModelRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ModelRecord(KaitaiStream _io, LandmarkMod _parent) {
            this(_io, _parent, null);
        }

        public ModelRecord(KaitaiStream _io, LandmarkMod _parent, LandmarkMod _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nameLen = this._io.readU4le();
            this.name = new String(KaitaiStream.bytesTerminate(this._io.readBytes(nameLen()), (byte) 0, false), StandardCharsets.US_ASCII);
            this.lenPayload = this._io.readU4le();
            this._raw_payload = this._io.readBytes(lenPayload());
            KaitaiStream _io__raw_payload = new ByteBufferKaitaiStream(this._raw_payload);
            this.payload = new ModelPayload(_io__raw_payload, this, _root);
            this.payload._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.payload._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.nameLen);
            this._io.writeBytesLimit((this.name).getBytes(Charset.forName("ASCII")), nameLen(), (byte) 0, (byte) 0);
            this._io.writeU4le(this.lenPayload);
            final KaitaiStream _io__raw_payload = new ByteBufferKaitaiStream(lenPayload());
            this._io.addChildStream(_io__raw_payload);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (lenPayload()));
                final ModelRecord _this = this;
                _io__raw_payload.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_payload = _io__raw_payload.toByteArray();
                        if (_this._raw_payload.length != lenPayload())
                            throw new ConsistencyError("raw(payload)", lenPayload(), _this._raw_payload.length);
                        parent.writeBytes(_this._raw_payload);
                    }
                });
            }
            this.payload._write_Seq(_io__raw_payload);
        }

        public void _check() {
            if ((this.name).getBytes(Charset.forName("ASCII")).length > nameLen())
                throw new ConsistencyError("name", nameLen(), (this.name).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("name", -1, KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (!Objects.equals(this.payload._root(), _root()))
                throw new ConsistencyError("payload", _root(), this.payload._root());
            if (!Objects.equals(this.payload._parent(), this))
                throw new ConsistencyError("payload", this, this.payload._parent());
            _dirty = false;
        }
        private long nameLen;
        private String name;
        private long lenPayload;
        private ModelPayload payload;
        private LandmarkMod _root;
        private LandmarkMod _parent;
        private byte[] _raw_payload;
        public long nameLen() { return nameLen; }
        public void setNameLen(long _v) { _dirty = true; nameLen = _v; }
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }
        public long lenPayload() { return lenPayload; }
        public void setLenPayload(long _v) { _dirty = true; lenPayload = _v; }
        public ModelPayload payload() { return payload; }
        public void setPayload(ModelPayload _v) { _dirty = true; payload = _v; }
        public LandmarkMod _root() { return _root; }
        public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
        public LandmarkMod _parent() { return _parent; }
        public void set_parent(LandmarkMod _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_payload() { return _raw_payload; }
        public void set_raw_Payload(byte[] _v) { _dirty = true; _raw_payload = _v; }
    }

    /**
     * Nested TnMapModelData::Vertex protobuf field (MyGlobal!0x10253568, MyEarly!0x104c96d4):
     * all schema fields 1..8 use wire_type 5 (32-bit IEEE float32). Stock cards populate
     * fields 1..3 (pos x,y,z) and 4..5 (uv u,v).
     */
    public static class VertexField extends KaitaiStruct.ReadWrite {
        public static VertexField fromFile(String fileName) throws IOException {
            return new VertexField(new ByteBufferKaitaiStream(fileName));
        }
        public VertexField() {
            this(null, null, null);
        }

        public VertexField(KaitaiStream _io) {
            this(_io, null, null);
        }

        public VertexField(KaitaiStream _io, LandmarkMod.VertexRecord _parent) {
            this(_io, _parent, null);
        }

        public VertexField(KaitaiStream _io, LandmarkMod.VertexRecord _parent, LandmarkMod _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.key = new Leb128U(this._io, this, _root);
            this.key._read();
            if (wireType() == 5) {
                this.valueF4 = this._io.readF4le();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.key._fetchInstances();
            if (wireType() == 5) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.key._write_Seq(this._io);
            if (wireType() == 5) {
                this._io.writeF4le(this.valueF4);
            }
        }

        public void _check() {
            if (!Objects.equals(this.key._root(), _root()))
                throw new ConsistencyError("key", _root(), this.key._root());
            if (!Objects.equals(this.key._parent(), this))
                throw new ConsistencyError("key", this, this.key._parent());
            if (wireType() == 5) {
            }
            _dirty = false;
        }
        private Integer fieldNumber;
        public Integer fieldNumber() {
            if (this.fieldNumber != null)
                return this.fieldNumber;
            this.fieldNumber = ((Number) (key().value() >> 3)).intValue();
            return this.fieldNumber;
        }
        public void _invalidateFieldNumber() { this.fieldNumber = null; }
        private Integer wireType;
        public Integer wireType() {
            if (this.wireType != null)
                return this.wireType;
            this.wireType = ((Number) (key().value() & 7)).intValue();
            return this.wireType;
        }
        public void _invalidateWireType() { this.wireType = null; }
        private Leb128U key;
        private Float valueF4;
        private LandmarkMod _root;
        private LandmarkMod.VertexRecord _parent;
        public Leb128U key() { return key; }
        public void setKey(Leb128U _v) { _dirty = true; key = _v; }
        public Float valueF4() { return valueF4; }
        public void setValueF4(Float _v) { _dirty = true; valueF4 = _v; }
        public LandmarkMod _root() { return _root; }
        public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
        public LandmarkMod.VertexRecord _parent() { return _parent; }
        public void set_parent(LandmarkMod.VertexRecord _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Nested Vertex message (fields 1..8 defined as wire_type 5 float32; 1..5 populated in stock).
     */
    public static class VertexRecord extends KaitaiStruct.ReadWrite {
        public static VertexRecord fromFile(String fileName) throws IOException {
            return new VertexRecord(new ByteBufferKaitaiStream(fileName));
        }
        public VertexRecord() {
            this(null, null, null);
        }

        public VertexRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public VertexRecord(KaitaiStream _io, LandmarkMod.WireField _parent) {
            this(_io, _parent, null);
        }

        public VertexRecord(KaitaiStream _io, LandmarkMod.WireField _parent, LandmarkMod _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.fields = new ArrayList<VertexField>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    VertexField _t_fields = new VertexField(this._io, this, _root);
                    try {
                        _t_fields._read();
                    } finally {
                        this.fields.add(_t_fields);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.fields.size(); i++) {
                this.fields.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.fields.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("fields", 0, this._io.size() - this._io.pos());
                this.fields.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("fields", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.fields.size(); i++) {
                if (!Objects.equals(this.fields.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("fields", _root(), this.fields.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.fields.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("fields", this, this.fields.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<VertexField> fields;
        private LandmarkMod _root;
        private LandmarkMod.WireField _parent;
        public List<VertexField> fields() { return fields; }
        public void setFields(List<VertexField> _v) { _dirty = true; fields = _v; }
        public LandmarkMod _root() { return _root; }
        public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
        public LandmarkMod.WireField _parent() { return _parent; }
        public void set_parent(LandmarkMod.WireField _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Top-level TnMapModelData::Data protobuf field (MyGlobal!0x1025439c):
     *   - wire_type 0: fields 1 (landmark_id, uint64), 2..3 (lat/lon e5, sint32/int32),
     *     4 (=1), 5..7 (=0), 8 (vertex_count), 9 (png_length).
     *   - wire_type 2: field 10 (png_bytes) or field 11 (repeated Vertex message).
     */
    public static class WireField extends KaitaiStruct.ReadWrite {
        public static WireField fromFile(String fileName) throws IOException {
            return new WireField(new ByteBufferKaitaiStream(fileName));
        }
        public WireField() {
            this(null, null, null);
        }

        public WireField(KaitaiStream _io) {
            this(_io, null, null);
        }

        public WireField(KaitaiStream _io, LandmarkMod.ModelPayload _parent) {
            this(_io, _parent, null);
        }

        public WireField(KaitaiStream _io, LandmarkMod.ModelPayload _parent, LandmarkMod _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.key = new Leb128U(this._io, this, _root);
            this.key._read();
            if (wireType() == 0) {
                this.varintValue = new Leb128U(this._io, this, _root);
                this.varintValue._read();
            }
            if (wireType() == 2) {
                this.lenDelimLen = new Leb128U(this._io, this, _root);
                this.lenDelimLen._read();
            }
            if ( ((wireType() == 2) && (fieldNumber() == 10)) ) {
                this.pngBytes = this._io.readBytes(lenDelimLen().value());
            }
            if ( ((wireType() == 2) && (fieldNumber() == 11)) ) {
                this._raw_vertex = this._io.readBytes(lenDelimLen().value());
                KaitaiStream _io__raw_vertex = new ByteBufferKaitaiStream(this._raw_vertex);
                this.vertex = new VertexRecord(_io__raw_vertex, this, _root);
                this.vertex._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.key._fetchInstances();
            if (wireType() == 0) {
                this.varintValue._fetchInstances();
            }
            if (wireType() == 2) {
                this.lenDelimLen._fetchInstances();
            }
            if ( ((wireType() == 2) && (fieldNumber() == 10)) ) {
            }
            if ( ((wireType() == 2) && (fieldNumber() == 11)) ) {
                this.vertex._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.key._write_Seq(this._io);
            if (wireType() == 0) {
                this.varintValue._write_Seq(this._io);
            }
            if (wireType() == 2) {
                this.lenDelimLen._write_Seq(this._io);
            }
            if ( ((wireType() == 2) && (fieldNumber() == 10)) ) {
                this._io.writeBytes(this.pngBytes);
            }
            if ( ((wireType() == 2) && (fieldNumber() == 11)) ) {
                final KaitaiStream _io__raw_vertex = new ByteBufferKaitaiStream(lenDelimLen().value());
                this._io.addChildStream(_io__raw_vertex);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (lenDelimLen().value()));
                    final WireField _this = this;
                    _io__raw_vertex.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_vertex = _io__raw_vertex.toByteArray();
                            if (_this._raw_vertex.length != lenDelimLen().value())
                                throw new ConsistencyError("raw(vertex)", lenDelimLen().value(), _this._raw_vertex.length);
                            parent.writeBytes(_this._raw_vertex);
                        }
                    });
                }
                this.vertex._write_Seq(_io__raw_vertex);
            }
        }

        public void _check() {
            if (!Objects.equals(this.key._root(), _root()))
                throw new ConsistencyError("key", _root(), this.key._root());
            if (!Objects.equals(this.key._parent(), this))
                throw new ConsistencyError("key", this, this.key._parent());
            if (wireType() == 0) {
                if (!Objects.equals(this.varintValue._root(), _root()))
                    throw new ConsistencyError("varint_value", _root(), this.varintValue._root());
                if (!Objects.equals(this.varintValue._parent(), this))
                    throw new ConsistencyError("varint_value", this, this.varintValue._parent());
            }
            if (wireType() == 2) {
                if (!Objects.equals(this.lenDelimLen._root(), _root()))
                    throw new ConsistencyError("len_delim_len", _root(), this.lenDelimLen._root());
                if (!Objects.equals(this.lenDelimLen._parent(), this))
                    throw new ConsistencyError("len_delim_len", this, this.lenDelimLen._parent());
            }
            if ( ((wireType() == 2) && (fieldNumber() == 10)) ) {
                if (this.pngBytes.length != lenDelimLen().value())
                    throw new ConsistencyError("png_bytes", lenDelimLen().value(), this.pngBytes.length);
            }
            if ( ((wireType() == 2) && (fieldNumber() == 11)) ) {
                if (!Objects.equals(this.vertex._root(), _root()))
                    throw new ConsistencyError("vertex", _root(), this.vertex._root());
                if (!Objects.equals(this.vertex._parent(), this))
                    throw new ConsistencyError("vertex", this, this.vertex._parent());
            }
            _dirty = false;
        }
        private Integer fieldNumber;
        public Integer fieldNumber() {
            if (this.fieldNumber != null)
                return this.fieldNumber;
            this.fieldNumber = ((Number) (key().value() >> 3)).intValue();
            return this.fieldNumber;
        }
        public void _invalidateFieldNumber() { this.fieldNumber = null; }
        private Integer signed32Value;

        /**
         * Signed 32-bit interpretation of wire_type 0 varint (used for fields 2..9).
         */
        public Integer signed32Value() {
            if (this.signed32Value != null)
                return this.signed32Value;
            this.signed32Value = ((Number) ((wireType() == 0 ? (varintValue().value() & 2147483647) - ((varintValue().value() & 1 << 31) != 0 ? 1 << 31 : 0) : 0))).intValue();
            return this.signed32Value;
        }
        public void _invalidateSigned32Value() { this.signed32Value = null; }
        private Integer wireType;
        public Integer wireType() {
            if (this.wireType != null)
                return this.wireType;
            this.wireType = ((Number) (key().value() & 7)).intValue();
            return this.wireType;
        }
        public void _invalidateWireType() { this.wireType = null; }
        private Leb128U key;
        private Leb128U varintValue;
        private Leb128U lenDelimLen;
        private byte[] pngBytes;
        private VertexRecord vertex;
        private LandmarkMod _root;
        private LandmarkMod.ModelPayload _parent;
        private byte[] _raw_vertex;
        public Leb128U key() { return key; }
        public void setKey(Leb128U _v) { _dirty = true; key = _v; }
        public Leb128U varintValue() { return varintValue; }
        public void setVarintValue(Leb128U _v) { _dirty = true; varintValue = _v; }
        public Leb128U lenDelimLen() { return lenDelimLen; }
        public void setLenDelimLen(Leb128U _v) { _dirty = true; lenDelimLen = _v; }
        public byte[] pngBytes() { return pngBytes; }
        public void setPngBytes(byte[] _v) { _dirty = true; pngBytes = _v; }
        public VertexRecord vertex() { return vertex; }
        public void setVertex(VertexRecord _v) { _dirty = true; vertex = _v; }
        public LandmarkMod _root() { return _root; }
        public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
        public LandmarkMod.ModelPayload _parent() { return _parent; }
        public void set_parent(LandmarkMod.ModelPayload _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_vertex() { return _raw_vertex; }
        public void set_raw_Vertex(byte[] _v) { _dirty = true; _raw_vertex = _v; }
    }
    private List<ModelRecord> records;
    private LandmarkMod _root;
    private KaitaiStruct.ReadWrite _parent;
    public List<ModelRecord> records() { return records; }
    public void setRecords(List<ModelRecord> _v) { _dirty = true; records = _v; }
    public LandmarkMod _root() { return _root; }
    public void set_root(LandmarkMod _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
