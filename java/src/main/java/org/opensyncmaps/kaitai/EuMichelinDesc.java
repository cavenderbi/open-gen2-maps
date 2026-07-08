// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.util.ArrayList;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;
import java.util.List;


/**
 * Confirmed binary metadata dictionary for Michelin Green Guide (10001),
 * Michelin Guide Hotels (10002), and Michelin Guide Restaurants (10003) POIs,
 * configured via `<MichelinData><DescFile path="eu_michelin.desc"/></MichelinData>`
 * (server_config.xml) and `<Feature name="via michelin poi"><param name="description file" value="eu_michelin.desc"/></Feature>`
 * (poi_data_config.xml).
 * 
 * Verified against `NavMapPluginMyGlobal.dll` (`FUN_104785e0`, `FUN_10477d2c`, `FUN_10475c70`)
 * and `NavMapPluginMyEarly.dll` (`0x103a9984`, `0x103a90e4`, `0x103a7030`), as well as all
 * three stock files (`MyGlobal/config/backend_config/eu/eu_michelin.desc`,
 * `MyGlobal/config/backend_config/eu_tur/eu_michelin.desc`, and
 * `MyEarly/Config/area_config/eu/eu_michelin.desc`).
 * 
 * Layout:
 * - 8-byte header: `[u4 len_sec1, u4 len_sec2]` (`8 + len_sec1 + len_sec2 == file size`)
 * - Section 1 (`attribute` hierarchy): `u1 num_parents`, `num_parents x (strz parent_code, u2 sub_count)`,
 *   `sum(sub_count) x (strz type_code, u2 val_count)`, `sum(val_count) x strz subtype_key`,
 *   `sum(val_count) x strz localized_desc_and_icon` (`"<lang-delimited text>|<icon_code>"`).
 * - Section 2 (`bmpDesc` icon table): `u2 num_icons`, `num_icons x strz icon_code`,
 *   `num_icons x strz icon_description` (`"EMPTY"` denotes an empty description).
 */
public class EuMichelinDesc extends KaitaiStruct.ReadWrite {
    public static EuMichelinDesc fromFile(String fileName) throws IOException {
        return new EuMichelinDesc(new ByteBufferKaitaiStream(fileName));
    }
    public EuMichelinDesc() {
        this(null, null, null);
    }

    public EuMichelinDesc(KaitaiStream _io) {
        this(_io, null, null);
    }

    public EuMichelinDesc(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public EuMichelinDesc(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, EuMichelinDesc _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.lenSec1 = this._io.readU4le();
        this.lenSec2 = this._io.readU4le();
        this._raw_sec1 = this._io.readBytes(lenSec1());
        KaitaiStream _io__raw_sec1 = new ByteBufferKaitaiStream(this._raw_sec1);
        this.sec1 = new Section1(_io__raw_sec1, this, _root);
        this.sec1._read();
        this._raw_sec2 = this._io.readBytes(lenSec2());
        KaitaiStream _io__raw_sec2 = new ByteBufferKaitaiStream(this._raw_sec2);
        this.sec2 = new Section2(_io__raw_sec2, this, _root);
        this.sec2._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        this.sec1._fetchInstances();
        this.sec2._fetchInstances();
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU4le(this.lenSec1);
        this._io.writeU4le(this.lenSec2);
        final KaitaiStream _io__raw_sec1 = new ByteBufferKaitaiStream(lenSec1());
        this._io.addChildStream(_io__raw_sec1);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (lenSec1()));
            final EuMichelinDesc _this = this;
            _io__raw_sec1.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_sec1 = _io__raw_sec1.toByteArray();
                    if (_this._raw_sec1.length != lenSec1())
                        throw new ConsistencyError("raw(sec1)", lenSec1(), _this._raw_sec1.length);
                    parent.writeBytes(_this._raw_sec1);
                }
            });
        }
        this.sec1._write_Seq(_io__raw_sec1);
        final KaitaiStream _io__raw_sec2 = new ByteBufferKaitaiStream(lenSec2());
        this._io.addChildStream(_io__raw_sec2);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (lenSec2()));
            final EuMichelinDesc _this = this;
            _io__raw_sec2.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_sec2 = _io__raw_sec2.toByteArray();
                    if (_this._raw_sec2.length != lenSec2())
                        throw new ConsistencyError("raw(sec2)", lenSec2(), _this._raw_sec2.length);
                    parent.writeBytes(_this._raw_sec2);
                }
            });
        }
        this.sec2._write_Seq(_io__raw_sec2);
    }

    public void _check() {
        if (!Objects.equals(this.sec1._root(), _root()))
            throw new ConsistencyError("sec1", _root(), this.sec1._root());
        if (!Objects.equals(this.sec1._parent(), this))
            throw new ConsistencyError("sec1", this, this.sec1._parent());
        if (!Objects.equals(this.sec2._root(), _root()))
            throw new ConsistencyError("sec2", _root(), this.sec2._root());
        if (!Objects.equals(this.sec2._parent(), this))
            throw new ConsistencyError("sec2", this, this.sec2._parent());
        _dirty = false;
    }
    public static class Section1 extends KaitaiStruct.ReadWrite {
        public static Section1 fromFile(String fileName) throws IOException {
            return new Section1(new ByteBufferKaitaiStream(fileName));
        }
        public Section1() {
            this(null, null, null);
        }

        public Section1(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Section1(KaitaiStream _io, EuMichelinDesc _parent) {
            this(_io, _parent, null);
        }

        public Section1(KaitaiStream _io, EuMichelinDesc _parent, EuMichelinDesc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.numParents = this._io.readU1();
            this.parents = new ArrayList<ParentHeader>();
            for (int i = 0; i < numParents(); i++) {
                ParentHeader _t_parents = new ParentHeader(this._io, this, _root);
                try {
                    _t_parents._read();
                } finally {
                    this.parents.add(_t_parents);
                }
            }
            this.typeGroups = new ArrayList<TypeGroup>();
            for (int i = 0; i < numParents(); i++) {
                TypeGroup _t_typeGroups = new TypeGroup(this._io, this, _root, parents().get(((Number) (i)).intValue()).subCount());
                try {
                    _t_typeGroups._read();
                } finally {
                    this.typeGroups.add(_t_typeGroups);
                }
            }
            this.subtypeGroups = new ArrayList<SubtypeGroup>();
            for (int i = 0; i < numParents(); i++) {
                SubtypeGroup _t_subtypeGroups = new SubtypeGroup(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_subtypeGroups._read();
                } finally {
                    this.subtypeGroups.add(_t_subtypeGroups);
                }
            }
            this.descriptions = new ArrayList<String>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    this.descriptions.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.parents.size(); i++) {
                this.parents.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.typeGroups.size(); i++) {
                this.typeGroups.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.subtypeGroups.size(); i++) {
                this.subtypeGroups.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.descriptions.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.numParents);
            for (int i = 0; i < this.parents.size(); i++) {
                this.parents.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.typeGroups.size(); i++) {
                this.typeGroups.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.subtypeGroups.size(); i++) {
                this.subtypeGroups.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.descriptions.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("descriptions", 0, this._io.size() - this._io.pos());
                this._io.writeBytes((this.descriptions.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("descriptions", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (this.parents.size() != numParents())
                throw new ConsistencyError("parents", numParents(), this.parents.size());
            for (int i = 0; i < this.parents.size(); i++) {
                if (!Objects.equals(this.parents.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("parents", _root(), this.parents.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.parents.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("parents", this, this.parents.get(((Number) (i)).intValue())._parent());
            }
            if (this.typeGroups.size() != numParents())
                throw new ConsistencyError("type_groups", numParents(), this.typeGroups.size());
            for (int i = 0; i < this.typeGroups.size(); i++) {
                if (!Objects.equals(this.typeGroups.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("type_groups", _root(), this.typeGroups.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.typeGroups.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("type_groups", this, this.typeGroups.get(((Number) (i)).intValue())._parent());
                if (this.typeGroups.get(((Number) (i)).intValue()).numTypes() != parents().get(((Number) (i)).intValue()).subCount())
                    throw new ConsistencyError("type_groups", parents().get(((Number) (i)).intValue()).subCount(), this.typeGroups.get(((Number) (i)).intValue()).numTypes());
            }
            if (this.subtypeGroups.size() != numParents())
                throw new ConsistencyError("subtype_groups", numParents(), this.subtypeGroups.size());
            for (int i = 0; i < this.subtypeGroups.size(); i++) {
                if (!Objects.equals(this.subtypeGroups.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("subtype_groups", _root(), this.subtypeGroups.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.subtypeGroups.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("subtype_groups", this, this.subtypeGroups.get(((Number) (i)).intValue())._parent());
                if (this.subtypeGroups.get(((Number) (i)).intValue()).parentIdx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("subtype_groups", ((Number) (i)).intValue(), this.subtypeGroups.get(((Number) (i)).intValue()).parentIdx());
            }
            for (int i = 0; i < this.descriptions.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.descriptions.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("descriptions", -1, KaitaiStream.byteArrayIndexOf((this.descriptions.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        public static class ParentHeader extends KaitaiStruct.ReadWrite {
            public static ParentHeader fromFile(String fileName) throws IOException {
                return new ParentHeader(new ByteBufferKaitaiStream(fileName));
            }
            public ParentHeader() {
                this(null, null, null);
            }

            public ParentHeader(KaitaiStream _io) {
                this(_io, null, null);
            }

            public ParentHeader(KaitaiStream _io, EuMichelinDesc.Section1 _parent) {
                this(_io, _parent, null);
            }

            public ParentHeader(KaitaiStream _io, EuMichelinDesc.Section1 _parent, EuMichelinDesc _root) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
            }
            public void _read() {
                this.parentCode = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
                this.subCount = this._io.readU2le();
                _dirty = false;
            }

            public void _fetchInstances() {
            }

            public void _write_Seq() {
                _assertNotDirty();
                this._io.writeBytes((this.parentCode).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
                this._io.writeU2le(this.subCount);
            }

            public void _check() {
                if (KaitaiStream.byteArrayIndexOf((this.parentCode).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("parent_code", -1, KaitaiStream.byteArrayIndexOf((this.parentCode).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
                _dirty = false;
            }
            private String parentCode;
            private int subCount;
            private EuMichelinDesc _root;
            private EuMichelinDesc.Section1 _parent;

            /**
             * Numeric Michelin parent ID as ASCII string ("10001", "10002", "10003").
             */
            public String parentCode() { return parentCode; }
            public void setParentCode(String _v) { _dirty = true; parentCode = _v; }

            /**
             * Number of type headers belonging to this parent.
             */
            public int subCount() { return subCount; }
            public void setSubCount(int _v) { _dirty = true; subCount = _v; }
            public EuMichelinDesc _root() { return _root; }
            public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
            public EuMichelinDesc.Section1 _parent() { return _parent; }
            public void set_parent(EuMichelinDesc.Section1 _v) { _dirty = true; _parent = _v; }
        }
        public static class SubtypeGroup extends KaitaiStruct.ReadWrite {
            public SubtypeGroup(int parentIdx) {
                this(null, null, null, parentIdx);
            }

            public SubtypeGroup(KaitaiStream _io, int parentIdx) {
                this(_io, null, null, parentIdx);
            }

            public SubtypeGroup(KaitaiStream _io, EuMichelinDesc.Section1 _parent, int parentIdx) {
                this(_io, _parent, null, parentIdx);
            }

            public SubtypeGroup(KaitaiStream _io, EuMichelinDesc.Section1 _parent, EuMichelinDesc _root, int parentIdx) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.parentIdx = parentIdx;
            }
            public void _read() {
                this.lists = new ArrayList<SubtypeList>();
                for (int i = 0; i < _parent().parents().get(((Number) (parentIdx())).intValue()).subCount(); i++) {
                    SubtypeList _t_lists = new SubtypeList(this._io, this, _root, _parent().typeGroups().get(((Number) (parentIdx())).intValue()).types().get(((Number) (i)).intValue()).valCount());
                    try {
                        _t_lists._read();
                    } finally {
                        this.lists.add(_t_lists);
                    }
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                for (int i = 0; i < this.lists.size(); i++) {
                    this.lists.get(((Number) (i)).intValue())._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                for (int i = 0; i < this.lists.size(); i++) {
                    this.lists.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }

            public void _check() {
                if (this.lists.size() != _parent().parents().get(((Number) (parentIdx())).intValue()).subCount())
                    throw new ConsistencyError("lists", _parent().parents().get(((Number) (parentIdx())).intValue()).subCount(), this.lists.size());
                for (int i = 0; i < this.lists.size(); i++) {
                    if (!Objects.equals(this.lists.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("lists", _root(), this.lists.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.lists.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("lists", this, this.lists.get(((Number) (i)).intValue())._parent());
                    if (this.lists.get(((Number) (i)).intValue()).numKeys() != _parent().typeGroups().get(((Number) (parentIdx())).intValue()).types().get(((Number) (i)).intValue()).valCount())
                        throw new ConsistencyError("lists", _parent().typeGroups().get(((Number) (parentIdx())).intValue()).types().get(((Number) (i)).intValue()).valCount(), this.lists.get(((Number) (i)).intValue()).numKeys());
                }
                _dirty = false;
            }
            private List<SubtypeList> lists;
            private int parentIdx;
            private EuMichelinDesc _root;
            private EuMichelinDesc.Section1 _parent;
            public List<SubtypeList> lists() { return lists; }
            public void setLists(List<SubtypeList> _v) { _dirty = true; lists = _v; }
            public int parentIdx() { return parentIdx; }
            public void setParentIdx(int _v) { _dirty = true; parentIdx = _v; }
            public EuMichelinDesc _root() { return _root; }
            public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
            public EuMichelinDesc.Section1 _parent() { return _parent; }
            public void set_parent(EuMichelinDesc.Section1 _v) { _dirty = true; _parent = _v; }
        }
        public static class SubtypeList extends KaitaiStruct.ReadWrite {
            public SubtypeList(int numKeys) {
                this(null, null, null, numKeys);
            }

            public SubtypeList(KaitaiStream _io, int numKeys) {
                this(_io, null, null, numKeys);
            }

            public SubtypeList(KaitaiStream _io, EuMichelinDesc.Section1.SubtypeGroup _parent, int numKeys) {
                this(_io, _parent, null, numKeys);
            }

            public SubtypeList(KaitaiStream _io, EuMichelinDesc.Section1.SubtypeGroup _parent, EuMichelinDesc _root, int numKeys) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.numKeys = numKeys;
            }
            public void _read() {
                this.keys = new ArrayList<String>();
                for (int i = 0; i < numKeys(); i++) {
                    this.keys.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                for (int i = 0; i < this.keys.size(); i++) {
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                for (int i = 0; i < this.keys.size(); i++) {
                    this._io.writeBytes((this.keys.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                    this._io.writeU1(0);
                }
            }

            public void _check() {
                if (this.keys.size() != numKeys())
                    throw new ConsistencyError("keys", numKeys(), this.keys.size());
                for (int i = 0; i < this.keys.size(); i++) {
                    if (KaitaiStream.byteArrayIndexOf((this.keys.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                        throw new ConsistencyError("keys", -1, KaitaiStream.byteArrayIndexOf((this.keys.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
                }
                _dirty = false;
            }
            private List<String> keys;
            private int numKeys;
            private EuMichelinDesc _root;
            private EuMichelinDesc.Section1.SubtypeGroup _parent;
            public List<String> keys() { return keys; }
            public void setKeys(List<String> _v) { _dirty = true; keys = _v; }
            public int numKeys() { return numKeys; }
            public void setNumKeys(int _v) { _dirty = true; numKeys = _v; }
            public EuMichelinDesc _root() { return _root; }
            public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
            public EuMichelinDesc.Section1.SubtypeGroup _parent() { return _parent; }
            public void set_parent(EuMichelinDesc.Section1.SubtypeGroup _v) { _dirty = true; _parent = _v; }
        }
        public static class TypeGroup extends KaitaiStruct.ReadWrite {
            public TypeGroup(int numTypes) {
                this(null, null, null, numTypes);
            }

            public TypeGroup(KaitaiStream _io, int numTypes) {
                this(_io, null, null, numTypes);
            }

            public TypeGroup(KaitaiStream _io, EuMichelinDesc.Section1 _parent, int numTypes) {
                this(_io, _parent, null, numTypes);
            }

            public TypeGroup(KaitaiStream _io, EuMichelinDesc.Section1 _parent, EuMichelinDesc _root, int numTypes) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.numTypes = numTypes;
            }
            public void _read() {
                this.types = new ArrayList<TypeHeader>();
                for (int i = 0; i < numTypes(); i++) {
                    TypeHeader _t_types = new TypeHeader(this._io, this, _root);
                    try {
                        _t_types._read();
                    } finally {
                        this.types.add(_t_types);
                    }
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                for (int i = 0; i < this.types.size(); i++) {
                    this.types.get(((Number) (i)).intValue())._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                for (int i = 0; i < this.types.size(); i++) {
                    this.types.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }

            public void _check() {
                if (this.types.size() != numTypes())
                    throw new ConsistencyError("types", numTypes(), this.types.size());
                for (int i = 0; i < this.types.size(); i++) {
                    if (!Objects.equals(this.types.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("types", _root(), this.types.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.types.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("types", this, this.types.get(((Number) (i)).intValue())._parent());
                }
                _dirty = false;
            }
            private List<TypeHeader> types;
            private int numTypes;
            private EuMichelinDesc _root;
            private EuMichelinDesc.Section1 _parent;
            public List<TypeHeader> types() { return types; }
            public void setTypes(List<TypeHeader> _v) { _dirty = true; types = _v; }
            public int numTypes() { return numTypes; }
            public void setNumTypes(int _v) { _dirty = true; numTypes = _v; }
            public EuMichelinDesc _root() { return _root; }
            public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
            public EuMichelinDesc.Section1 _parent() { return _parent; }
            public void set_parent(EuMichelinDesc.Section1 _v) { _dirty = true; _parent = _v; }
        }
        public static class TypeHeader extends KaitaiStruct.ReadWrite {
            public static TypeHeader fromFile(String fileName) throws IOException {
                return new TypeHeader(new ByteBufferKaitaiStream(fileName));
            }
            public TypeHeader() {
                this(null, null, null);
            }

            public TypeHeader(KaitaiStream _io) {
                this(_io, null, null);
            }

            public TypeHeader(KaitaiStream _io, EuMichelinDesc.Section1.TypeGroup _parent) {
                this(_io, _parent, null);
            }

            public TypeHeader(KaitaiStream _io, EuMichelinDesc.Section1.TypeGroup _parent, EuMichelinDesc _root) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
            }
            public void _read() {
                this.typeCode = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
                this.valCount = this._io.readU2le();
                _dirty = false;
            }

            public void _fetchInstances() {
            }

            public void _write_Seq() {
                _assertNotDirty();
                this._io.writeBytes((this.typeCode).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
                this._io.writeU2le(this.valCount);
            }

            public void _check() {
                if (KaitaiStream.byteArrayIndexOf((this.typeCode).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("type_code", -1, KaitaiStream.byteArrayIndexOf((this.typeCode).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
                _dirty = false;
            }
            private String typeCode;
            private int valCount;
            private EuMichelinDesc _root;
            private EuMichelinDesc.Section1.TypeGroup _parent;

            /**
             * Two-letter attribute type code (e.g. "AB", "AG", "BS") or "EMPTY".
             */
            public String typeCode() { return typeCode; }
            public void setTypeCode(String _v) { _dirty = true; typeCode = _v; }

            /**
             * Number of subtype keys belonging to this type.
             */
            public int valCount() { return valCount; }
            public void setValCount(int _v) { _dirty = true; valCount = _v; }
            public EuMichelinDesc _root() { return _root; }
            public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
            public EuMichelinDesc.Section1.TypeGroup _parent() { return _parent; }
            public void set_parent(EuMichelinDesc.Section1.TypeGroup _v) { _dirty = true; _parent = _v; }
        }
        private int numParents;
        private List<ParentHeader> parents;
        private List<TypeGroup> typeGroups;
        private List<SubtypeGroup> subtypeGroups;
        private List<String> descriptions;
        private EuMichelinDesc _root;
        private EuMichelinDesc _parent;

        /**
         * Number of top-level Michelin categories (3: "10001", "10002", "10003").
         */
        public int numParents() { return numParents; }
        public void setNumParents(int _v) { _dirty = true; numParents = _v; }
        public List<ParentHeader> parents() { return parents; }
        public void setParents(List<ParentHeader> _v) { _dirty = true; parents = _v; }
        public List<TypeGroup> typeGroups() { return typeGroups; }
        public void setTypeGroups(List<TypeGroup> _v) { _dirty = true; typeGroups = _v; }
        public List<SubtypeGroup> subtypeGroups() { return subtypeGroups; }
        public void setSubtypeGroups(List<SubtypeGroup> _v) { _dirty = true; subtypeGroups = _v; }

        /**
         * Concatenated NUL-terminated UTF-8 descriptions, one per `(parent, type, subtype)`
         * entry in exact traversal order (`213` in MyGlobal, `199` in MyEarly).
         * Each string is formatted as `"<localized_text>|<icon_code>"` where `icon_code`
         * (possibly empty) references `sec2.icon_codes`.
         */
        public List<String> descriptions() { return descriptions; }
        public void setDescriptions(List<String> _v) { _dirty = true; descriptions = _v; }
        public EuMichelinDesc _root() { return _root; }
        public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
        public EuMichelinDesc _parent() { return _parent; }
        public void set_parent(EuMichelinDesc _v) { _dirty = true; _parent = _v; }
    }
    public static class Section2 extends KaitaiStruct.ReadWrite {
        public static Section2 fromFile(String fileName) throws IOException {
            return new Section2(new ByteBufferKaitaiStream(fileName));
        }
        public Section2() {
            this(null, null, null);
        }

        public Section2(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Section2(KaitaiStream _io, EuMichelinDesc _parent) {
            this(_io, _parent, null);
        }

        public Section2(KaitaiStream _io, EuMichelinDesc _parent, EuMichelinDesc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.numIcons = this._io.readU2le();
            this.iconCodes = new ArrayList<String>();
            for (int i = 0; i < numIcons(); i++) {
                this.iconCodes.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
            }
            this.iconDescriptions = new ArrayList<String>();
            for (int i = 0; i < numIcons(); i++) {
                this.iconDescriptions.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.iconCodes.size(); i++) {
            }
            for (int i = 0; i < this.iconDescriptions.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.numIcons);
            for (int i = 0; i < this.iconCodes.size(); i++) {
                this._io.writeBytes((this.iconCodes.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            for (int i = 0; i < this.iconDescriptions.size(); i++) {
                this._io.writeBytes((this.iconDescriptions.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
        }

        public void _check() {
            if (this.iconCodes.size() != numIcons())
                throw new ConsistencyError("icon_codes", numIcons(), this.iconCodes.size());
            for (int i = 0; i < this.iconCodes.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.iconCodes.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("icon_codes", -1, KaitaiStream.byteArrayIndexOf((this.iconCodes.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if (this.iconDescriptions.size() != numIcons())
                throw new ConsistencyError("icon_descriptions", numIcons(), this.iconDescriptions.size());
            for (int i = 0; i < this.iconDescriptions.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.iconDescriptions.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("icon_descriptions", -1, KaitaiStream.byteArrayIndexOf((this.iconDescriptions.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        private int numIcons;
        private List<String> iconCodes;
        private List<String> iconDescriptions;
        private EuMichelinDesc _root;
        private EuMichelinDesc _parent;

        /**
         * Number of icon entries (175 in MyGlobal, 186 in MyEarly).
         */
        public int numIcons() { return numIcons; }
        public void setNumIcons(int _v) { _dirty = true; numIcons = _v; }

        /**
         * Icon/BMP stem codes (e.g. "036", "001", "SITE"/"TRAVEL_GUIDE", "MICHELIN_HOTELS", "MICHELIN_REST").
         */
        public List<String> iconCodes() { return iconCodes; }
        public void setIconCodes(List<String> _v) { _dirty = true; iconCodes = _v; }

        /**
         * Localized description per icon_code ("EMPTY" maps to empty string at runtime).
         */
        public List<String> iconDescriptions() { return iconDescriptions; }
        public void setIconDescriptions(List<String> _v) { _dirty = true; iconDescriptions = _v; }
        public EuMichelinDesc _root() { return _root; }
        public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
        public EuMichelinDesc _parent() { return _parent; }
        public void set_parent(EuMichelinDesc _v) { _dirty = true; _parent = _v; }
    }
    private long lenSec1;
    private long lenSec2;
    private Section1 sec1;
    private Section2 sec2;
    private EuMichelinDesc _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_sec1;
    private byte[] _raw_sec2;

    /**
     * Byte length of Section 1 (attribute hierarchy & localized value descriptions).
     */
    public long lenSec1() { return lenSec1; }
    public void setLenSec1(long _v) { _dirty = true; lenSec1 = _v; }

    /**
     * Byte length of Section 2 (icon/BMP code-to-description table).
     */
    public long lenSec2() { return lenSec2; }
    public void setLenSec2(long _v) { _dirty = true; lenSec2 = _v; }
    public Section1 sec1() { return sec1; }
    public void setSec1(Section1 _v) { _dirty = true; sec1 = _v; }
    public Section2 sec2() { return sec2; }
    public void setSec2(Section2 _v) { _dirty = true; sec2 = _v; }
    public EuMichelinDesc _root() { return _root; }
    public void set_root(EuMichelinDesc _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_sec1() { return _raw_sec1; }
    public void set_raw_Sec1(byte[] _v) { _dirty = true; _raw_sec1 = _v; }
    public byte[] _raw_sec2() { return _raw_sec2; }
    public void set_raw_Sec2(byte[] _v) { _dirty = true; _raw_sec2 = _v; }
}
