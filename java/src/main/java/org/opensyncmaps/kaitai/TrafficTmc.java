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
 * Two-level TMC location index and per-location geometry/text body catalog
 * loaded by FUN_10491374 (index) and FUN_104981dc / FUN_10492e44 (lazy bodies).
 * Verified against A4, A12, F11, and K8 donor cards.
 */
public class TrafficTmc extends KaitaiStruct.ReadWrite {
    public static TrafficTmc fromFile(String fileName) throws IOException {
        return new TrafficTmc(new ByteBufferKaitaiStream(fileName));
    }
    public TrafficTmc() {
        this(null, null, null);
    }

    public TrafficTmc(KaitaiStream _io) {
        this(_io, null, null);
    }

    public TrafficTmc(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public TrafficTmc(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, TrafficTmc _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.blobLen = this._io.readU4le();
        this._raw_index = this._io.readBytes(blobLen());
        KaitaiStream _io__raw_index = new ByteBufferKaitaiStream(this._raw_index);
        this.index = new LocationIndexBlob(_io__raw_index, this, _root);
        this.index._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        this.index._fetchInstances();
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU4le(this.blobLen);
        final KaitaiStream _io__raw_index = new ByteBufferKaitaiStream(blobLen());
        this._io.addChildStream(_io__raw_index);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (blobLen()));
            final TrafficTmc _this = this;
            _io__raw_index.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_index = _io__raw_index.toByteArray();
                    if (_this._raw_index.length != blobLen())
                        throw new ConsistencyError("raw(index)", blobLen(), _this._raw_index.length);
                    parent.writeBytes(_this._raw_index);
                }
            });
        }
        this.index._write_Seq(_io__raw_index);
    }

    public void _check() {
        if (!Objects.equals(this.index._root(), _root()))
            throw new ConsistencyError("index", _root(), this.index._root());
        if (!Objects.equals(this.index._parent(), this))
            throw new ConsistencyError("index", this, this.index._parent());
        _dirty = false;
    }
    public static class LocationBody extends KaitaiStruct.ReadWrite {
        public static LocationBody fromFile(String fileName) throws IOException {
            return new LocationBody(new ByteBufferKaitaiStream(fileName));
        }
        public LocationBody() {
            this(null, null, null);
        }

        public LocationBody(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LocationBody(KaitaiStream _io, TrafficTmc.LocationEntry _parent) {
            this(_io, _parent, null);
        }

        public LocationBody(KaitaiStream _io, TrafficTmc.LocationEntry _parent, TrafficTmc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nodeLinkCount = this._io.readU4le();
            this.shapeDeltaCount = this._io.readU4le();
            this.nodeLinks = new ArrayList<NodeLink>();
            for (int i = 0; i < nodeLinkCount(); i++) {
                NodeLink _t_nodeLinks = new NodeLink(this._io, this, _root);
                try {
                    _t_nodeLinks._read();
                } finally {
                    this.nodeLinks.add(_t_nodeLinks);
                }
            }
            this.shapeDeltas = new ArrayList<ShapeDelta>();
            for (int i = 0; i < shapeDeltaCount(); i++) {
                ShapeDelta _t_shapeDeltas = new ShapeDelta(this._io, this, _root);
                try {
                    _t_shapeDeltas._read();
                } finally {
                    this.shapeDeltas.add(_t_shapeDeltas);
                }
            }
            this.strings = new ArrayList<String>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    this.strings.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.nodeLinks.size(); i++) {
                this.nodeLinks.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.shapeDeltas.size(); i++) {
                this.shapeDeltas.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.strings.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.nodeLinkCount);
            this._io.writeU4le(this.shapeDeltaCount);
            for (int i = 0; i < this.nodeLinks.size(); i++) {
                this.nodeLinks.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.shapeDeltas.size(); i++) {
                this.shapeDeltas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.strings.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("strings", 0, this._io.size() - this._io.pos());
                this._io.writeBytes((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("strings", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (this.nodeLinks.size() != nodeLinkCount())
                throw new ConsistencyError("node_links", nodeLinkCount(), this.nodeLinks.size());
            for (int i = 0; i < this.nodeLinks.size(); i++) {
                if (!Objects.equals(this.nodeLinks.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("node_links", _root(), this.nodeLinks.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.nodeLinks.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("node_links", this, this.nodeLinks.get(((Number) (i)).intValue())._parent());
            }
            if (this.shapeDeltas.size() != shapeDeltaCount())
                throw new ConsistencyError("shape_deltas", shapeDeltaCount(), this.shapeDeltas.size());
            for (int i = 0; i < this.shapeDeltas.size(); i++) {
                if (!Objects.equals(this.shapeDeltas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("shape_deltas", _root(), this.shapeDeltas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.shapeDeltas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("shape_deltas", this, this.shapeDeltas.get(((Number) (i)).intValue())._parent());
            }
            for (int i = 0; i < this.strings.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("strings", -1, KaitaiStream.byteArrayIndexOf((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        private Integer stringPoolOrigin;
        public Integer stringPoolOrigin() {
            if (this.stringPoolOrigin != null)
                return this.stringPoolOrigin;
            this.stringPoolOrigin = ((Number) ((((long) 8) + ((Number) (nodeLinkCount())).longValue() * ((long) 72)) + ((Number) (shapeDeltaCount())).longValue() * ((long) 4))).intValue();
            return this.stringPoolOrigin;
        }
        public void _invalidateStringPoolOrigin() { this.stringPoolOrigin = null; }
        private long nodeLinkCount;
        private long shapeDeltaCount;
        private List<NodeLink> nodeLinks;
        private List<ShapeDelta> shapeDeltas;
        private List<String> strings;
        private TrafficTmc _root;
        private TrafficTmc.LocationEntry _parent;
        public long nodeLinkCount() { return nodeLinkCount; }
        public void setNodeLinkCount(long _v) { _dirty = true; nodeLinkCount = _v; }
        public long shapeDeltaCount() { return shapeDeltaCount; }
        public void setShapeDeltaCount(long _v) { _dirty = true; shapeDeltaCount = _v; }
        public List<NodeLink> nodeLinks() { return nodeLinks; }
        public void setNodeLinks(List<NodeLink> _v) { _dirty = true; nodeLinks = _v; }
        public List<ShapeDelta> shapeDeltas() { return shapeDeltas; }
        public void setShapeDeltas(List<ShapeDelta> _v) { _dirty = true; shapeDeltas = _v; }

        /**
         * NUL-terminated strings; strings[0] is 'L' or 'P', strings[1] is route/number, strings[2..] are road names.
         */
        public List<String> strings() { return strings; }
        public void setStrings(List<String> _v) { _dirty = true; strings = _v; }
        public TrafficTmc _root() { return _root; }
        public void set_root(TrafficTmc _v) { _dirty = true; _root = _v; }
        public TrafficTmc.LocationEntry _parent() { return _parent; }
        public void set_parent(TrafficTmc.LocationEntry _v) { _dirty = true; _parent = _v; }
    }
    public static class LocationEntry extends KaitaiStruct.ReadWrite {
        public LocationEntry(int idx) {
            this(null, null, null, idx);
        }

        public LocationEntry(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public LocationEntry(KaitaiStream _io, TrafficTmc.LocationIndexBlob _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public LocationEntry(KaitaiStream _io, TrafficTmc.LocationIndexBlob _parent, TrafficTmc _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            this.code = this._io.readU4le();
            this.bodyOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            body();
            if (this.body != null) {
                this.body._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteBody = _enabledBody;
            this._io.writeU4le(this.code);
            this._io.writeU4le(this.bodyOffset);
        }

        public void _check() {
            if (_enabledBody) {
                if (!(isTerminator())) {
                    if (!Objects.equals(this.body._root(), _root()))
                        throw new ConsistencyError("body", _root(), this.body._root());
                    if (!Objects.equals(this.body._parent(), this))
                        throw new ConsistencyError("body", this, this.body._parent());
                }
            }
            _dirty = false;
        }
        private LocationBody body;
        private boolean _shouldWriteBody = false;
        private boolean _enabledBody = true;
        public LocationBody body() {
            if (_shouldWriteBody)
                _writeBody();
            if (this.body != null)
                return this.body;
            if (!_enabledBody)
                return null;
            if (!(isTerminator())) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(((Number) (_root().bodyOrigin())).longValue() + ((Number) (bodyOffset())).longValue());
                this._raw_body = io.readBytes(bodyLen());
                KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
                this.body = new LocationBody(_io__raw_body, this, _root);
                this.body._read();
                io.seek(_pos);
            }
            return this.body;
        }
        public void setBody(LocationBody _v) { _dirty = true; body = _v; }
        public void setBody_Enabled(boolean _v) { _dirty = true; _enabledBody = _v; }

        private void _writeBody() {
            _shouldWriteBody = false;
            if (!(isTerminator())) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(((Number) (_root().bodyOrigin())).longValue() + ((Number) (bodyOffset())).longValue());
                final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(bodyLen());
                io.addChildStream(_io__raw_body);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (bodyLen()));
                    final LocationEntry _this = this;
                    _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_body = _io__raw_body.toByteArray();
                            if (_this._raw_body.length != bodyLen())
                                throw new ConsistencyError("raw(body)", bodyLen(), _this._raw_body.length);
                            parent.writeBytes(_this._raw_body);
                        }
                    });
                }
                this.body._write_Seq(_io__raw_body);
                io.seek(_pos);
            }
        }
        private Long bodyLen;
        public Long bodyLen() {
            if (this.bodyLen != null)
                return this.bodyLen;
            this.bodyLen = ((Number) ((isTerminator() ? ((long) 0) : ((Number) (_parent().locations().get(((Number) (idx() + 1)).intValue()).bodyOffset() - bodyOffset())).longValue()))).longValue();
            return this.bodyLen;
        }
        public void _invalidateBodyLen() { this.bodyLen = null; }
        private Boolean isTerminator;
        public Boolean isTerminator() {
            if (this.isTerminator != null)
                return this.isTerminator;
            this.isTerminator = code() == 2147483647;
            return this.isTerminator;
        }
        public void _invalidateIsTerminator() { this.isTerminator = null; }
        private long code;
        private long bodyOffset;
        private int idx;
        private TrafficTmc _root;
        private TrafficTmc.LocationIndexBlob _parent;
        private byte[] _raw_body;

        /**
         * TMC location code (ascending within each table), or 0x7fffffff for terminator.
         */
        public long code() { return code; }
        public void setCode(long _v) { _dirty = true; code = _v; }

        /**
         * Body-relative offset (or total body_size on terminator).
         */
        public long bodyOffset() { return bodyOffset; }
        public void setBodyOffset(long _v) { _dirty = true; bodyOffset = _v; }
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public TrafficTmc _root() { return _root; }
        public void set_root(TrafficTmc _v) { _dirty = true; _root = _v; }
        public TrafficTmc.LocationIndexBlob _parent() { return _parent; }
        public void set_parent(TrafficTmc.LocationIndexBlob _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    public static class LocationIndexBlob extends KaitaiStruct.ReadWrite {
        public static LocationIndexBlob fromFile(String fileName) throws IOException {
            return new LocationIndexBlob(new ByteBufferKaitaiStream(fileName));
        }
        public LocationIndexBlob() {
            this(null, null, null);
        }

        public LocationIndexBlob(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LocationIndexBlob(KaitaiStream _io, TrafficTmc _parent) {
            this(_io, _parent, null);
        }

        public LocationIndexBlob(KaitaiStream _io, TrafficTmc _parent, TrafficTmc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.tableCount = this._io.readU4le();
            this.tables = new ArrayList<TableEntry>();
            for (int i = 0; i < tableCount(); i++) {
                TableEntry _t_tables = new TableEntry(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_tables._read();
                } finally {
                    this.tables.add(_t_tables);
                }
            }
            this.locationCount = this._io.readU4le();
            this.locations = new ArrayList<LocationEntry>();
            for (int i = 0; i < locationCount(); i++) {
                LocationEntry _t_locations = new LocationEntry(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_locations._read();
                } finally {
                    this.locations.add(_t_locations);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.tables.size(); i++) {
                this.tables.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.locations.size(); i++) {
                this.locations.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.tableCount);
            for (int i = 0; i < this.tables.size(); i++) {
                this.tables.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            this._io.writeU4le(this.locationCount);
            for (int i = 0; i < this.locations.size(); i++) {
                this.locations.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.tables.size() != tableCount())
                throw new ConsistencyError("tables", tableCount(), this.tables.size());
            for (int i = 0; i < this.tables.size(); i++) {
                if (!Objects.equals(this.tables.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("tables", _root(), this.tables.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.tables.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("tables", this, this.tables.get(((Number) (i)).intValue())._parent());
                if (this.tables.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("tables", ((Number) (i)).intValue(), this.tables.get(((Number) (i)).intValue()).idx());
            }
            if (this.locations.size() != locationCount())
                throw new ConsistencyError("locations", locationCount(), this.locations.size());
            for (int i = 0; i < this.locations.size(); i++) {
                if (!Objects.equals(this.locations.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("locations", _root(), this.locations.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.locations.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("locations", this, this.locations.get(((Number) (i)).intValue())._parent());
                if (this.locations.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("locations", ((Number) (i)).intValue(), this.locations.get(((Number) (i)).intValue()).idx());
            }
            _dirty = false;
        }
        private long tableCount;
        private List<TableEntry> tables;
        private long locationCount;
        private List<LocationEntry> locations;
        private TrafficTmc _root;
        private TrafficTmc _parent;

        /**
         * Level-1 country/region entry count including 0xffffff7f sentinel.
         */
        public long tableCount() { return tableCount; }
        public void setTableCount(long _v) { _dirty = true; tableCount = _v; }
        public List<TableEntry> tables() { return tables; }
        public void setTables(List<TableEntry> _v) { _dirty = true; tables = _v; }

        /**
         * Level-2 location entry count including 0x7fffffff terminator.
         */
        public long locationCount() { return locationCount; }
        public void setLocationCount(long _v) { _dirty = true; locationCount = _v; }
        public List<LocationEntry> locations() { return locations; }
        public void setLocations(List<LocationEntry> _v) { _dirty = true; locations = _v; }
        public TrafficTmc _root() { return _root; }
        public void set_root(TrafficTmc _v) { _dirty = true; _root = _v; }
        public TrafficTmc _parent() { return _parent; }
        public void set_parent(TrafficTmc _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Fixed 72-byte TMC point node record (offsets 0..71).
     */
    public static class NodeLink extends KaitaiStruct.ReadWrite {
        public static NodeLink fromFile(String fileName) throws IOException {
            return new NodeLink(new ByteBufferKaitaiStream(fileName));
        }
        public NodeLink() {
            this(null, null, null);
        }

        public NodeLink(KaitaiStream _io) {
            this(_io, null, null);
        }

        public NodeLink(KaitaiStream _io, TrafficTmc.LocationBody _parent) {
            this(_io, _parent, null);
        }

        public NodeLink(KaitaiStream _io, TrafficTmc.LocationBody _parent, TrafficTmc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.pointId = this._io.readU4le();
            this.typeStrOffset = this._io.readU4le();
            this.routeStrOffset = this._io.readU4le();
            this.streetStrOffset = this._io.readU4le();
            this.dir1StrOffset = this._io.readU4le();
            this.dir2StrOffset = this._io.readU4le();
            this.areaCode = this._io.readU4le();
            this.linearPointId = this._io.readU4le();
            this.neighbor1PointId = this._io.readU4le();
            this.neighbor2PointId = this._io.readU4le();
            this.lat1 = this._io.readS4le();
            this.lon1 = this._io.readS4le();
            this.shapeIdx1 = this._io.readU4le();
            this.shapeCnt1 = this._io.readU4le();
            this.lat2 = this._io.readS4le();
            this.lon2 = this._io.readS4le();
            this.shapeIdx2 = this._io.readU4le();
            this.shapeCnt2 = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            dir1Text();
            if (this.dir1Text != null) {
            }
            dir2Text();
            if (this.dir2Text != null) {
            }
            nodeType();
            if (this.nodeType != null) {
            }
            routeText();
            if (this.routeText != null) {
            }
            streetText();
            if (this.streetText != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteDir1Text = _enabledDir1Text;
            _shouldWriteDir2Text = _enabledDir2Text;
            _shouldWriteNodeType = _enabledNodeType;
            _shouldWriteRouteText = _enabledRouteText;
            _shouldWriteStreetText = _enabledStreetText;
            this._io.writeU4le(this.pointId);
            this._io.writeU4le(this.typeStrOffset);
            this._io.writeU4le(this.routeStrOffset);
            this._io.writeU4le(this.streetStrOffset);
            this._io.writeU4le(this.dir1StrOffset);
            this._io.writeU4le(this.dir2StrOffset);
            this._io.writeU4le(this.areaCode);
            this._io.writeU4le(this.linearPointId);
            this._io.writeU4le(this.neighbor1PointId);
            this._io.writeU4le(this.neighbor2PointId);
            this._io.writeS4le(this.lat1);
            this._io.writeS4le(this.lon1);
            this._io.writeU4le(this.shapeIdx1);
            this._io.writeU4le(this.shapeCnt1);
            this._io.writeS4le(this.lat2);
            this._io.writeS4le(this.lon2);
            this._io.writeU4le(this.shapeIdx2);
            this._io.writeU4le(this.shapeCnt2);
        }

        public void _check() {
            if (_enabledDir1Text) {
                if (KaitaiStream.byteArrayIndexOf((this.dir1Text).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("dir1_text", -1, KaitaiStream.byteArrayIndexOf((this.dir1Text).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if (_enabledDir2Text) {
                if (KaitaiStream.byteArrayIndexOf((this.dir2Text).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("dir2_text", -1, KaitaiStream.byteArrayIndexOf((this.dir2Text).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if (_enabledNodeType) {
                if (KaitaiStream.byteArrayIndexOf((this.nodeType).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("node_type", -1, KaitaiStream.byteArrayIndexOf((this.nodeType).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if (_enabledRouteText) {
                if (KaitaiStream.byteArrayIndexOf((this.routeText).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("route_text", -1, KaitaiStream.byteArrayIndexOf((this.routeText).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if (_enabledStreetText) {
                if (KaitaiStream.byteArrayIndexOf((this.streetText).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("street_text", -1, KaitaiStream.byteArrayIndexOf((this.streetText).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        private String dir1Text;
        private boolean _shouldWriteDir1Text = false;
        private boolean _enabledDir1Text = true;
        public String dir1Text() {
            if (_shouldWriteDir1Text)
                _writeDir1Text();
            if (this.dir1Text != null)
                return this.dir1Text;
            if (!_enabledDir1Text)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (dir1StrOffset())).longValue());
            this.dir1Text = new String(io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            io.seek(_pos);
            return this.dir1Text;
        }
        public void setDir1Text(String _v) { _dirty = true; dir1Text = _v; }
        public void setDir1Text_Enabled(boolean _v) { _dirty = true; _enabledDir1Text = _v; }

        private void _writeDir1Text() {
            _shouldWriteDir1Text = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (dir1StrOffset())).longValue());
            io.writeBytes((this.dir1Text).getBytes(Charset.forName("UTF-8")));
            io.writeU1(0);
            io.seek(_pos);
        }
        private String dir2Text;
        private boolean _shouldWriteDir2Text = false;
        private boolean _enabledDir2Text = true;
        public String dir2Text() {
            if (_shouldWriteDir2Text)
                _writeDir2Text();
            if (this.dir2Text != null)
                return this.dir2Text;
            if (!_enabledDir2Text)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (dir2StrOffset())).longValue());
            this.dir2Text = new String(io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            io.seek(_pos);
            return this.dir2Text;
        }
        public void setDir2Text(String _v) { _dirty = true; dir2Text = _v; }
        public void setDir2Text_Enabled(boolean _v) { _dirty = true; _enabledDir2Text = _v; }

        private void _writeDir2Text() {
            _shouldWriteDir2Text = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (dir2StrOffset())).longValue());
            io.writeBytes((this.dir2Text).getBytes(Charset.forName("UTF-8")));
            io.writeU1(0);
            io.seek(_pos);
        }
        private String nodeType;
        private boolean _shouldWriteNodeType = false;
        private boolean _enabledNodeType = true;
        public String nodeType() {
            if (_shouldWriteNodeType)
                _writeNodeType();
            if (this.nodeType != null)
                return this.nodeType;
            if (!_enabledNodeType)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (typeStrOffset())).longValue());
            this.nodeType = new String(io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            io.seek(_pos);
            return this.nodeType;
        }
        public void setNodeType(String _v) { _dirty = true; nodeType = _v; }
        public void setNodeType_Enabled(boolean _v) { _dirty = true; _enabledNodeType = _v; }

        private void _writeNodeType() {
            _shouldWriteNodeType = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (typeStrOffset())).longValue());
            io.writeBytes((this.nodeType).getBytes(Charset.forName("UTF-8")));
            io.writeU1(0);
            io.seek(_pos);
        }
        private String routeText;
        private boolean _shouldWriteRouteText = false;
        private boolean _enabledRouteText = true;
        public String routeText() {
            if (_shouldWriteRouteText)
                _writeRouteText();
            if (this.routeText != null)
                return this.routeText;
            if (!_enabledRouteText)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (routeStrOffset())).longValue());
            this.routeText = new String(io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            io.seek(_pos);
            return this.routeText;
        }
        public void setRouteText(String _v) { _dirty = true; routeText = _v; }
        public void setRouteText_Enabled(boolean _v) { _dirty = true; _enabledRouteText = _v; }

        private void _writeRouteText() {
            _shouldWriteRouteText = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (routeStrOffset())).longValue());
            io.writeBytes((this.routeText).getBytes(Charset.forName("UTF-8")));
            io.writeU1(0);
            io.seek(_pos);
        }
        private String streetText;
        private boolean _shouldWriteStreetText = false;
        private boolean _enabledStreetText = true;
        public String streetText() {
            if (_shouldWriteStreetText)
                _writeStreetText();
            if (this.streetText != null)
                return this.streetText;
            if (!_enabledStreetText)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (streetStrOffset())).longValue());
            this.streetText = new String(io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            io.seek(_pos);
            return this.streetText;
        }
        public void setStreetText(String _v) { _dirty = true; streetText = _v; }
        public void setStreetText_Enabled(boolean _v) { _dirty = true; _enabledStreetText = _v; }

        private void _writeStreetText() {
            _shouldWriteStreetText = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(((Number) (_parent().stringPoolOrigin())).longValue() + ((Number) (streetStrOffset())).longValue());
            io.writeBytes((this.streetText).getBytes(Charset.forName("UTF-8")));
            io.writeU1(0);
            io.seek(_pos);
        }
        private long pointId;
        private long typeStrOffset;
        private long routeStrOffset;
        private long streetStrOffset;
        private long dir1StrOffset;
        private long dir2StrOffset;
        private long areaCode;
        private long linearPointId;
        private long neighbor1PointId;
        private long neighbor2PointId;
        private int lat1;
        private int lon1;
        private long shapeIdx1;
        private long shapeCnt1;
        private int lat2;
        private int lon2;
        private long shapeIdx2;
        private long shapeCnt2;
        private TrafficTmc _root;
        private TrafficTmc.LocationBody _parent;
        public long pointId() { return pointId; }
        public void setPointId(long _v) { _dirty = true; pointId = _v; }

        /**
         * Byte offset into local string pool (resolves to 'P' or 'L').
         */
        public long typeStrOffset() { return typeStrOffset; }
        public void setTypeStrOffset(long _v) { _dirty = true; typeStrOffset = _v; }
        public long routeStrOffset() { return routeStrOffset; }
        public void setRouteStrOffset(long _v) { _dirty = true; routeStrOffset = _v; }
        public long streetStrOffset() { return streetStrOffset; }
        public void setStreetStrOffset(long _v) { _dirty = true; streetStrOffset = _v; }
        public long dir1StrOffset() { return dir1StrOffset; }
        public void setDir1StrOffset(long _v) { _dirty = true; dir1StrOffset = _v; }
        public long dir2StrOffset() { return dir2StrOffset; }
        public void setDir2StrOffset(long _v) { _dirty = true; dir2StrOffset = _v; }
        public long areaCode() { return areaCode; }
        public void setAreaCode(long _v) { _dirty = true; areaCode = _v; }
        public long linearPointId() { return linearPointId; }
        public void setLinearPointId(long _v) { _dirty = true; linearPointId = _v; }

        /**
         * First reciprocal neighbor point ID (node +0x20).
         */
        public long neighbor1PointId() { return neighbor1PointId; }
        public void setNeighbor1PointId(long _v) { _dirty = true; neighbor1PointId = _v; }

        /**
         * Second reciprocal neighbor point ID (node +0x24).
         */
        public long neighbor2PointId() { return neighbor2PointId; }
        public void setNeighbor2PointId(long _v) { _dirty = true; neighbor2PointId = _v; }

        /**
         * First coordinate latitude in 1e-5 degrees (node +0x28).
         */
        public int lat1() { return lat1; }
        public void setLat1(int _v) { _dirty = true; lat1 = _v; }

        /**
         * First coordinate longitude in 1e-5 degrees (node +0x2c).
         */
        public int lon1() { return lon1; }
        public void setLon1(int _v) { _dirty = true; lon1 = _v; }
        public long shapeIdx1() { return shapeIdx1; }
        public void setShapeIdx1(long _v) { _dirty = true; shapeIdx1 = _v; }
        public long shapeCnt1() { return shapeCnt1; }
        public void setShapeCnt1(long _v) { _dirty = true; shapeCnt1 = _v; }

        /**
         * Second coordinate latitude in 1e-5 degrees (node +0x38).
         */
        public int lat2() { return lat2; }
        public void setLat2(int _v) { _dirty = true; lat2 = _v; }

        /**
         * Second coordinate longitude in 1e-5 degrees (node +0x3c).
         */
        public int lon2() { return lon2; }
        public void setLon2(int _v) { _dirty = true; lon2 = _v; }
        public long shapeIdx2() { return shapeIdx2; }
        public void setShapeIdx2(long _v) { _dirty = true; shapeIdx2 = _v; }
        public long shapeCnt2() { return shapeCnt2; }
        public void setShapeCnt2(long _v) { _dirty = true; shapeCnt2 = _v; }
        public TrafficTmc _root() { return _root; }
        public void set_root(TrafficTmc _v) { _dirty = true; _root = _v; }
        public TrafficTmc.LocationBody _parent() { return _parent; }
        public void set_parent(TrafficTmc.LocationBody _v) { _dirty = true; _parent = _v; }
    }
    public static class ShapeDelta extends KaitaiStruct.ReadWrite {
        public static ShapeDelta fromFile(String fileName) throws IOException {
            return new ShapeDelta(new ByteBufferKaitaiStream(fileName));
        }
        public ShapeDelta() {
            this(null, null, null);
        }

        public ShapeDelta(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ShapeDelta(KaitaiStream _io, TrafficTmc.LocationBody _parent) {
            this(_io, _parent, null);
        }

        public ShapeDelta(KaitaiStream _io, TrafficTmc.LocationBody _parent, TrafficTmc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.dlat = this._io.readS2le();
            this.dlon = this._io.readS2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeS2le(this.dlat);
            this._io.writeS2le(this.dlon);
        }

        public void _check() {
            _dirty = false;
        }
        private short dlat;
        private short dlon;
        private TrafficTmc _root;
        private TrafficTmc.LocationBody _parent;

        /**
         * Signed latitude step in 1e-5 degrees.
         */
        public short dlat() { return dlat; }
        public void setDlat(short _v) { _dirty = true; dlat = _v; }

        /**
         * Signed longitude step in 1e-5 degrees.
         */
        public short dlon() { return dlon; }
        public void setDlon(short _v) { _dirty = true; dlon = _v; }
        public TrafficTmc _root() { return _root; }
        public void set_root(TrafficTmc _v) { _dirty = true; _root = _v; }
        public TrafficTmc.LocationBody _parent() { return _parent; }
        public void set_parent(TrafficTmc.LocationBody _v) { _dirty = true; _parent = _v; }
    }
    public static class TableEntry extends KaitaiStruct.ReadWrite {
        public TableEntry(int idx) {
            this(null, null, null, idx);
        }

        public TableEntry(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public TableEntry(KaitaiStream _io, TrafficTmc.LocationIndexBlob _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public TableEntry(KaitaiStream _io, TrafficTmc.LocationIndexBlob _parent, TrafficTmc _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            this.key = this._io.readU4le();
            this.byteOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.key);
            this._io.writeU4le(this.byteOffset);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer countryByte;
        public Integer countryByte() {
            if (this.countryByte != null)
                return this.countryByte;
            this.countryByte = ((Number) (key() & 255)).intValue();
            return this.countryByte;
        }
        public void _invalidateCountryByte() { this.countryByte = null; }
        private Boolean isSentinel;
        public Boolean isSentinel() {
            if (this.isSentinel != null)
                return this.isSentinel;
            this.isSentinel = key() == 4294967167L;
            return this.isSentinel;
        }
        public void _invalidateIsSentinel() { this.isSentinel = null; }
        private Integer locCount;
        public Integer locCount() {
            if (this.locCount != null)
                return this.locCount;
            this.locCount = ((Number) (((Number) (locEndIndex())).intValue() - ((Number) (locStartIndex())).intValue())).intValue();
            return this.locCount;
        }
        public void _invalidateLocCount() { this.locCount = null; }
        private Integer locEndIndex;
        public Integer locEndIndex() {
            if (this.locEndIndex != null)
                return this.locEndIndex;
            this.locEndIndex = ((Number) ((isSentinel() ? ((Number) (byteOffset() / 8)).intValue() : ((Number) (_parent().tables().get(((Number) (idx() + 1)).intValue()).byteOffset() / 8)).intValue()))).intValue();
            return this.locEndIndex;
        }
        public void _invalidateLocEndIndex() { this.locEndIndex = null; }
        private Integer locStartIndex;
        public Integer locStartIndex() {
            if (this.locStartIndex != null)
                return this.locStartIndex;
            this.locStartIndex = ((Number) (((Number) (byteOffset() / 8)).intValue())).intValue();
            return this.locStartIndex;
        }
        public void _invalidateLocStartIndex() { this.locStartIndex = null; }
        private Integer region;
        public Integer region() {
            if (this.region != null)
                return this.region;
            this.region = ((Number) (key() >> 8 & 16777215)).intValue();
            return this.region;
        }
        public void _invalidateRegion() { this.region = null; }
        private long key;
        private long byteOffset;
        private int idx;
        private TrafficTmc _root;
        private TrafficTmc.LocationIndexBlob _parent;

        /**
         * Packed (region << 8) | country_byte, or 0xffffff7f for sentinel.
         */
        public long key() { return key; }
        public void setKey(long _v) { _dirty = true; key = _v; }

        /**
         * Byte offset into level-2 location pair table.
         */
        public long byteOffset() { return byteOffset; }
        public void setByteOffset(long _v) { _dirty = true; byteOffset = _v; }
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public TrafficTmc _root() { return _root; }
        public void set_root(TrafficTmc _v) { _dirty = true; _root = _v; }
        public TrafficTmc.LocationIndexBlob _parent() { return _parent; }
        public void set_parent(TrafficTmc.LocationIndexBlob _v) { _dirty = true; _parent = _v; }
    }
    private Integer bodyOrigin;
    public Integer bodyOrigin() {
        if (this.bodyOrigin != null)
            return this.bodyOrigin;
        this.bodyOrigin = ((Number) (((long) 4) + ((Number) (blobLen())).longValue())).intValue();
        return this.bodyOrigin;
    }
    public void _invalidateBodyOrigin() { this.bodyOrigin = null; }
    private Long bodySize;

    /**
     * Total body size declared by the 0x7fffffff terminator entry.
     */
    public Long bodySize() {
        if (this.bodySize != null)
            return this.bodySize;
        this.bodySize = ((Number) (index().locations().get(((Number) (index().locationCount() - 1)).intValue()).bodyOffset())).longValue();
        return this.bodySize;
    }
    public void _invalidateBodySize() { this.bodySize = null; }
    private long blobLen;
    private LocationIndexBlob index;
    private TrafficTmc _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_index;

    /**
     * Byte length of the two-level index header (FUN_10491374 checks 1 <= blob_len <= 0x7ffffffe).
     */
    public long blobLen() { return blobLen; }
    public void setBlobLen(long _v) { _dirty = true; blobLen = _v; }
    public LocationIndexBlob index() { return index; }
    public void setIndex(LocationIndexBlob _v) { _dirty = true; index = _v; }
    public TrafficTmc _root() { return _root; }
    public void set_root(TrafficTmc _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_index() { return _raw_index; }
    public void set_raw_Index(byte[] _v) { _dirty = true; _raw_index = _v; }
}
