// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.nio.charset.Charset;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.util.List;


/**
 * Version 0.91 (30-byte nodes, u32 offsets: A4, A12, K8) and version 0.92
 * (34-byte nodes, u64 offsets: F11) minimap quadtree tile database.
 * Verified against NavMapPluginMyGlobal.dll:
 * - Header & root node loader: 0x1021588c
 * - Directory block reader: 0x102149cc
 * - Tree traversal & lazy block loader: 0x10214d18
 * - Payload coalescing & read: 0x102153e4
 * - Leaf envelope & section factory: 0x102163c0
 * - Nibble delta coordinate stream: 0x10216924
 * - Shared R/L/T metadata reader: 0x1021cc60
 */
public class MinimapMmd extends KaitaiStruct.ReadWrite {
    public static MinimapMmd fromFile(String fileName) throws IOException {
        return new MinimapMmd(new ByteBufferKaitaiStream(fileName));
    }
    public MinimapMmd() {
        this(null, null, null);
    }

    public MinimapMmd(KaitaiStream _io) {
        this(_io, null, null);
    }

    public MinimapMmd(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public MinimapMmd(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, MinimapMmd _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.magicPrefix = this._io.readBytes(23);
        if (!(Arrays.equals(this.magicPrefix, new byte[] { 77, 105, 110, 105, 32, 77, 97, 112, 32, 68, 97, 116, 97, 32, 69, 110, 103, 105, 110, 101, 48, 46, 57 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { 77, 105, 110, 105, 32, 77, 97, 112, 32, 68, 97, 116, 97, 32, 69, 110, 103, 105, 110, 101, 48, 46, 57 }, this.magicPrefix, this._io, "/seq/0");
        }
        this.versionChar = this._io.readU1();
        this.reserved = this._io.readBytes(76);
        this.buildTimestamp = new String(KaitaiStream.bytesTerminate(this._io.readBytes(24), (byte) 0, false), StandardCharsets.US_ASCII);
        this.unknownU0 = this._io.readU2le();
        this.declaredLevel = this._io.readU2le();
        this.totalNodes = this._io.readU4le();
        this.residentNodes = this._io.readU4le();
        this.residentDirectory = new ArrayList<NodeEntry>();
        for (int i = 0; i < residentNodes(); i++) {
            NodeEntry _t_residentDirectory = new NodeEntry(this._io, this, _root);
            try {
                _t_residentDirectory._read();
            } finally {
                this.residentDirectory.add(_t_residentDirectory);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.residentDirectory.size(); i++) {
            this.residentDirectory.get(((Number) (i)).intValue())._fetchInstances();
        }
        allNodes();
        if (this.allNodes != null) {
            for (int i = 0; i < this.allNodes.size(); i++) {
                this.allNodes.get(((Number) (i)).intValue())._fetchInstances();
            }
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteAllNodes = _enabledAllNodes;
        this._io.writeBytes(this.magicPrefix);
        this._io.writeU1(this.versionChar);
        this._io.writeBytes(this.reserved);
        this._io.writeBytesLimit((this.buildTimestamp).getBytes(Charset.forName("ASCII")), 24, (byte) 0, (byte) 0);
        this._io.writeU2le(this.unknownU0);
        this._io.writeU2le(this.declaredLevel);
        this._io.writeU4le(this.totalNodes);
        this._io.writeU4le(this.residentNodes);
        for (int i = 0; i < this.residentDirectory.size(); i++) {
            this.residentDirectory.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (this.magicPrefix.length != 23)
            throw new ConsistencyError("magic_prefix", 23, this.magicPrefix.length);
        if (!(Arrays.equals(this.magicPrefix, new byte[] { 77, 105, 110, 105, 32, 77, 97, 112, 32, 68, 97, 116, 97, 32, 69, 110, 103, 105, 110, 101, 48, 46, 57 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { 77, 105, 110, 105, 32, 77, 97, 112, 32, 68, 97, 116, 97, 32, 69, 110, 103, 105, 110, 101, 48, 46, 57 }, this.magicPrefix, null, "/seq/0");
        }
        if (this.reserved.length != 76)
            throw new ConsistencyError("reserved", 76, this.reserved.length);
        if ((this.buildTimestamp).getBytes(Charset.forName("ASCII")).length > 24)
            throw new ConsistencyError("build_timestamp", 24, (this.buildTimestamp).getBytes(Charset.forName("ASCII")).length);
        if (KaitaiStream.byteArrayIndexOf((this.buildTimestamp).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
            throw new ConsistencyError("build_timestamp", -1, KaitaiStream.byteArrayIndexOf((this.buildTimestamp).getBytes(Charset.forName("ASCII")), ((byte) 0)));
        if (this.residentDirectory.size() != residentNodes())
            throw new ConsistencyError("resident_directory", residentNodes(), this.residentDirectory.size());
        for (int i = 0; i < this.residentDirectory.size(); i++) {
            if (!Objects.equals(this.residentDirectory.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("resident_directory", _root(), this.residentDirectory.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.residentDirectory.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("resident_directory", this, this.residentDirectory.get(((Number) (i)).intValue())._parent());
        }
        if (_enabledAllNodes) {
            if (this.allNodes.size() != totalNodes())
                throw new ConsistencyError("all_nodes", totalNodes(), this.allNodes.size());
            for (int i = 0; i < this.allNodes.size(); i++) {
                if (!Objects.equals(this.allNodes.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("all_nodes", _root(), this.allNodes.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.allNodes.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("all_nodes", this, this.allNodes.get(((Number) (i)).intValue())._parent());
            }
        }
        _dirty = false;
    }
    public static class AttrDecl extends KaitaiStruct.ReadWrite {
        public static AttrDecl fromFile(String fileName) throws IOException {
            return new AttrDecl(new ByteBufferKaitaiStream(fileName));
        }
        public AttrDecl() {
            this(null, null, null);
        }

        public AttrDecl(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AttrDecl(KaitaiStream _io, MinimapMmd.SectionMetadata _parent) {
            this(_io, _parent, null);
        }

        public AttrDecl(KaitaiStream _io, MinimapMmd.SectionMetadata _parent, MinimapMmd _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.attrType = this._io.readU1();
            this.attrLen = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.attrType);
            this._io.writeU1(this.attrLen);
        }

        public void _check() {
            _dirty = false;
        }
        private int attrType;
        private int attrLen;
        private MinimapMmd _root;
        private MinimapMmd.SectionMetadata _parent;

        /**
         * 0=primary name, 1=route name/side, 2=ISO country, 3=decimal class (10*prio+rem), 4=alt name, 5=u64 shield ID.
         */
        public int attrType() { return attrType; }
        public void setAttrType(int _v) { _dirty = true; attrType = _v; }

        /**
         * UTF-16 code-unit length for text types (0..4) or byte length (8) for binary attr 5.
         */
        public int attrLen() { return attrLen; }
        public void setAttrLen(int _v) { _dirty = true; attrLen = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd.SectionMetadata _parent() { return _parent; }
        public void set_parent(MinimapMmd.SectionMetadata _v) { _dirty = true; _parent = _v; }
    }
    public static class CoordDelta extends KaitaiStruct.ReadWrite {
        public static CoordDelta fromFile(String fileName) throws IOException {
            return new CoordDelta(new ByteBufferKaitaiStream(fileName));
        }
        public CoordDelta() {
            this(null, null, null);
        }

        public CoordDelta(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CoordDelta(KaitaiStream _io, MinimapMmd.NibbleDeltaList _parent) {
            this(_io, _parent, null);
        }

        public CoordDelta(KaitaiStream _io, MinimapMmd.NibbleDeltaList _parent, MinimapMmd _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.descriptor = this._io.readBitsIntBe(4);
            this.magNibbles = new ArrayList<Long>();
            for (int i = 0; i < magWidth(); i++) {
                this.magNibbles.add(this._io.readBitsIntBe(4));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.magNibbles.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBitsIntBe(4, this.descriptor);
            for (int i = 0; i < this.magNibbles.size(); i++) {
                this._io.writeBitsIntBe(4, this.magNibbles.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.magNibbles.size() != magWidth())
                throw new ConsistencyError("mag_nibbles", magWidth(), this.magNibbles.size());
            for (int i = 0; i < this.magNibbles.size(); i++) {
            }
            _dirty = false;
        }
        private Boolean isNegative;
        public Boolean isNegative() {
            if (this.isNegative != null)
                return this.isNegative;
            this.isNegative = (descriptor() & 8) != 0;
            return this.isNegative;
        }
        public void _invalidateIsNegative() { this.isNegative = null; }
        private Long m0;
        public Long m0() {
            if (this.m0 != null)
                return this.m0;
            this.m0 = ((Number) ((magWidth() >= 1 ? ((Number) (magNibbles().get(((int) 0)))).longValue() : ((long) 0)))).longValue();
            return this.m0;
        }
        public void _invalidateM0() { this.m0 = null; }
        private Long m1;
        public Long m1() {
            if (this.m1 != null)
                return this.m1;
            this.m1 = ((Number) ((magWidth() >= 2 ? ((Number) (magNibbles().get(((int) 1)))).longValue() : ((long) 0)))).longValue();
            return this.m1;
        }
        public void _invalidateM1() { this.m1 = null; }
        private Long m2;
        public Long m2() {
            if (this.m2 != null)
                return this.m2;
            this.m2 = ((Number) ((magWidth() >= 3 ? ((Number) (magNibbles().get(((int) 2)))).longValue() : ((long) 0)))).longValue();
            return this.m2;
        }
        public void _invalidateM2() { this.m2 = null; }
        private Long m3;
        public Long m3() {
            if (this.m3 != null)
                return this.m3;
            this.m3 = ((Number) ((magWidth() >= 4 ? ((Number) (magNibbles().get(((int) 3)))).longValue() : ((long) 0)))).longValue();
            return this.m3;
        }
        public void _invalidateM3() { this.m3 = null; }
        private Long m4;
        public Long m4() {
            if (this.m4 != null)
                return this.m4;
            this.m4 = ((Number) ((magWidth() >= 5 ? ((Number) (magNibbles().get(((int) 4)))).longValue() : ((long) 0)))).longValue();
            return this.m4;
        }
        public void _invalidateM4() { this.m4 = null; }
        private Long m5;
        public Long m5() {
            if (this.m5 != null)
                return this.m5;
            this.m5 = ((Number) ((magWidth() >= 6 ? ((Number) (magNibbles().get(((int) 5)))).longValue() : ((long) 0)))).longValue();
            return this.m5;
        }
        public void _invalidateM5() { this.m5 = null; }
        private Long m6;
        public Long m6() {
            if (this.m6 != null)
                return this.m6;
            this.m6 = ((Number) ((magWidth() >= 7 ? ((Number) (magNibbles().get(((int) 6)))).longValue() : ((long) 0)))).longValue();
            return this.m6;
        }
        public void _invalidateM6() { this.m6 = null; }
        private Integer magWidth;
        public Integer magWidth() {
            if (this.magWidth != null)
                return this.magWidth;
            this.magWidth = ((Number) (descriptor() & 7)).intValue();
            return this.magWidth;
        }
        public void _invalidateMagWidth() { this.magWidth = null; }
        private Integer magnitude;
        public Integer magnitude() {
            if (this.magnitude != null)
                return this.magnitude;
            this.magnitude = ((Number) ((((((m0() + (m1() << 4)) + (m2() << 8)) + (m3() << 12)) + (m4() << 16)) + (m5() << 20)) + (m6() << 24))).intValue();
            return this.magnitude;
        }
        public void _invalidateMagnitude() { this.magnitude = null; }
        private Integer nibbleCount;
        public Integer nibbleCount() {
            if (this.nibbleCount != null)
                return this.nibbleCount;
            this.nibbleCount = ((Number) (((int) 1) + ((Number) (magWidth())).intValue())).intValue();
            return this.nibbleCount;
        }
        public void _invalidateNibbleCount() { this.nibbleCount = null; }
        private Integer signedDelta;
        public Integer signedDelta() {
            if (this.signedDelta != null)
                return this.signedDelta;
            this.signedDelta = ((Number) ((isNegative() ? -(magnitude()) : magnitude()))).intValue();
            return this.signedDelta;
        }
        public void _invalidateSignedDelta() { this.signedDelta = null; }
        private long descriptor;
        private List<Long> magNibbles;
        private MinimapMmd _root;
        private MinimapMmd.NibbleDeltaList _parent;
        public long descriptor() { return descriptor; }
        public void setDescriptor(long _v) { _dirty = true; descriptor = _v; }
        public List<Long> magNibbles() { return magNibbles; }
        public void setMagNibbles(List<Long> _v) { _dirty = true; magNibbles = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd.NibbleDeltaList _parent() { return _parent; }
        public void set_parent(MinimapMmd.NibbleDeltaList _v) { _dirty = true; _parent = _v; }
    }
    public static class CoordStream extends KaitaiStruct.ReadWrite {
        public static CoordStream fromFile(String fileName) throws IOException {
            return new CoordStream(new ByteBufferKaitaiStream(fileName));
        }
        public CoordStream() {
            this(null, null, null);
        }

        public CoordStream(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CoordStream(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public CoordStream(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, MinimapMmd _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.coordCount = this._io.readU2le();
            this.deltasBlock = new NibbleDeltaList(this._io, this, _root, coordCount());
            this.deltasBlock._read();
            if (_io().pos() < _io().size()) {
                this._raw_nextRing = this._io.readBytesFull();
                KaitaiStream _io__raw_nextRing = new ByteBufferKaitaiStream(this._raw_nextRing);
                this.nextRing = new CoordStream(_io__raw_nextRing, this, _root);
                this.nextRing._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.deltasBlock._fetchInstances();
            if (_io().pos() < _io().size()) {
                this.nextRing._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.coordCount);
            this.deltasBlock._write_Seq(this._io);
            if (_io().pos() < _io().size()) {
                if (!Objects.equals(this.nextRing._root(), _root()))
                    throw new ConsistencyError("next_ring", _root(), this.nextRing._root());
                if (!Objects.equals(this.nextRing._parent(), this))
                    throw new ConsistencyError("next_ring", this, this.nextRing._parent());
                final KaitaiStream _io__raw_nextRing = new ByteBufferKaitaiStream(this._io.size() - this._io.pos());
                this._io.addChildStream(_io__raw_nextRing);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (this._io.size() - this._io.pos()));
                    final CoordStream _this = this;
                    _io__raw_nextRing.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_nextRing = _io__raw_nextRing.toByteArray();
                            parent.writeBytes(_this._raw_nextRing);
                            if (!(parent.isEof()))
                                throw new ConsistencyError("raw(next_ring)", 0, parent.size() - parent.pos());
                        }
                    });
                }
                this.nextRing._write_Seq(_io__raw_nextRing);
            }
        }

        public void _check() {
            if (!Objects.equals(this.deltasBlock._root(), _root()))
                throw new ConsistencyError("deltas_block", _root(), this.deltasBlock._root());
            if (!Objects.equals(this.deltasBlock._parent(), this))
                throw new ConsistencyError("deltas_block", this, this.deltasBlock._parent());
            if (this.deltasBlock.numDeltas() != coordCount())
                throw new ConsistencyError("deltas_block", coordCount(), this.deltasBlock.numDeltas());
            _dirty = false;
        }
        private Integer pointCount;
        public Integer pointCount() {
            if (this.pointCount != null)
                return this.pointCount;
            this.pointCount = ((Number) (((Number) (coordCount())).intValue() / ((int) 2))).intValue();
            return this.pointCount;
        }
        public void _invalidatePointCount() { this.pointCount = null; }
        private int coordCount;
        private NibbleDeltaList deltasBlock;
        private CoordStream nextRing;
        private MinimapMmd _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_nextRing;
        public int coordCount() { return coordCount; }
        public void setCoordCount(int _v) { _dirty = true; coordCount = _v; }
        public NibbleDeltaList deltasBlock() { return deltasBlock; }
        public void setDeltasBlock(NibbleDeltaList _v) { _dirty = true; deltasBlock = _v; }

        /**
         * Next byte-aligned coordinate ring (e.g. 'A' polygon hole rings), allocated in a fresh aligned substream.
         */
        public CoordStream nextRing() { return nextRing; }
        public void setNextRing(CoordStream _v) { _dirty = true; nextRing = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_nextRing() { return _raw_nextRing; }
        public void set_raw_NextRing(byte[] _v) { _dirty = true; _raw_nextRing = _v; }
    }
    public static class LeafEnvelope extends KaitaiStruct.ReadWrite {
        public static LeafEnvelope fromFile(String fileName) throws IOException {
            return new LeafEnvelope(new ByteBufferKaitaiStream(fileName));
        }
        public LeafEnvelope() {
            this(null, null, null);
        }

        public LeafEnvelope(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LeafEnvelope(KaitaiStream _io, MinimapMmd.NodeEntry _parent) {
            this(_io, _parent, null);
        }

        public LeafEnvelope(KaitaiStream _io, MinimapMmd.NodeEntry _parent, MinimapMmd _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.sectionCount = this._io.readU2le();
            this.descriptors = new ArrayList<SectionDescriptor>();
            for (int i = 0; i < sectionCount(); i++) {
                SectionDescriptor _t_descriptors = new SectionDescriptor(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_descriptors._read();
                } finally {
                    this.descriptors.add(_t_descriptors);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.descriptors.size(); i++) {
                this.descriptors.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.sectionCount);
            for (int i = 0; i < this.descriptors.size(); i++) {
                this.descriptors.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.descriptors.size() != sectionCount())
                throw new ConsistencyError("descriptors", sectionCount(), this.descriptors.size());
            for (int i = 0; i < this.descriptors.size(); i++) {
                if (!Objects.equals(this.descriptors.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("descriptors", _root(), this.descriptors.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.descriptors.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("descriptors", this, this.descriptors.get(((Number) (i)).intValue())._parent());
                if (this.descriptors.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("descriptors", ((Number) (i)).intValue(), this.descriptors.get(((Number) (i)).intValue()).idx());
            }
            _dirty = false;
        }
        private int sectionCount;
        private List<SectionDescriptor> descriptors;
        private MinimapMmd _root;
        private MinimapMmd.NodeEntry _parent;
        public int sectionCount() { return sectionCount; }
        public void setSectionCount(int _v) { _dirty = true; sectionCount = _v; }
        public List<SectionDescriptor> descriptors() { return descriptors; }
        public void setDescriptors(List<SectionDescriptor> _v) { _dirty = true; descriptors = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd.NodeEntry _parent() { return _parent; }
        public void set_parent(MinimapMmd.NodeEntry _v) { _dirty = true; _parent = _v; }
    }
    public static class NibbleDeltaList extends KaitaiStruct.ReadWrite {
        public NibbleDeltaList(int numDeltas) {
            this(null, null, null, numDeltas);
        }

        public NibbleDeltaList(KaitaiStream _io, int numDeltas) {
            this(_io, null, null, numDeltas);
        }

        public NibbleDeltaList(KaitaiStream _io, MinimapMmd.CoordStream _parent, int numDeltas) {
            this(_io, _parent, null, numDeltas);
        }

        public NibbleDeltaList(KaitaiStream _io, MinimapMmd.CoordStream _parent, MinimapMmd _root, int numDeltas) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numDeltas = numDeltas;
        }
        public void _read() {
            this.deltas = new ArrayList<CoordDelta>();
            for (int i = 0; i < numDeltas(); i++) {
                CoordDelta _t_deltas = new CoordDelta(this._io, this, _root);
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
            for (int i = 0; i < this.deltas.size(); i++) {
                this.deltas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.deltas.size() != numDeltas())
                throw new ConsistencyError("deltas", numDeltas(), this.deltas.size());
            for (int i = 0; i < this.deltas.size(); i++) {
                if (!Objects.equals(this.deltas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("deltas", _root(), this.deltas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.deltas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("deltas", this, this.deltas.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<CoordDelta> deltas;
        private int numDeltas;
        private MinimapMmd _root;
        private MinimapMmd.CoordStream _parent;
        public List<CoordDelta> deltas() { return deltas; }
        public void setDeltas(List<CoordDelta> _v) { _dirty = true; deltas = _v; }
        public int numDeltas() { return numDeltas; }
        public void setNumDeltas(int _v) { _dirty = true; numDeltas = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd.CoordStream _parent() { return _parent; }
        public void set_parent(MinimapMmd.CoordStream _v) { _dirty = true; _parent = _v; }
    }
    public static class NodeEntry extends KaitaiStruct.ReadWrite {
        public static NodeEntry fromFile(String fileName) throws IOException {
            return new NodeEntry(new ByteBufferKaitaiStream(fileName));
        }
        public NodeEntry() {
            this(null, null, null);
        }

        public NodeEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public NodeEntry(KaitaiStream _io, MinimapMmd _parent) {
            this(_io, _parent, null);
        }

        public NodeEntry(KaitaiStream _io, MinimapMmd _parent, MinimapMmd _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstChild = this._io.readU4le();
            this.childCount = this._io.readS2le();
            if (!(_root().isV2())) {
                this.contentOffsetU32 = this._io.readU4le();
            }
            if (_root().isV2()) {
                this.contentOffsetU64 = this._io.readU8le();
            }
            this.south = this._io.readS4le();
            this.west = this._io.readS4le();
            this.north = this._io.readS4le();
            this.east = this._io.readS4le();
            this.span = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            if (!(_root().isV2())) {
            }
            if (_root().isV2()) {
            }
            leaf();
            if (this.leaf != null) {
                this.leaf._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteLeaf = _enabledLeaf;
            this._io.writeU4le(this.firstChild);
            this._io.writeS2le(this.childCount);
            if (!(_root().isV2())) {
                this._io.writeU4le(this.contentOffsetU32);
            }
            if (_root().isV2()) {
                this._io.writeU8le(this.contentOffsetU64);
            }
            this._io.writeS4le(this.south);
            this._io.writeS4le(this.west);
            this._io.writeS4le(this.north);
            this._io.writeS4le(this.east);
            this._io.writeU4le(this.span);
        }

        public void _check() {
            if (!(_root().isV2())) {
            }
            if (_root().isV2()) {
            }
            if (_enabledLeaf) {
                if (!(isBranch())) {
                    if (!Objects.equals(this.leaf._root(), _root()))
                        throw new ConsistencyError("leaf", _root(), this.leaf._root());
                    if (!Objects.equals(this.leaf._parent(), this))
                        throw new ConsistencyError("leaf", this, this.leaf._parent());
                }
            }
            _dirty = false;
        }
        private Integer contentOffset;
        public Integer contentOffset() {
            if (this.contentOffset != null)
                return this.contentOffset;
            this.contentOffset = ((Number) ((_root().isV2() ? contentOffsetU64() : ((Number) (contentOffsetU32())).longValue()))).intValue();
            return this.contentOffset;
        }
        public void _invalidateContentOffset() { this.contentOffset = null; }
        private Boolean isBranch;
        public Boolean isBranch() {
            if (this.isBranch != null)
                return this.isBranch;
            this.isBranch = (_root().isV2() ? contentOffsetU64() == 0xffffffffffffffffL : contentOffsetU32() == 4294967295L);
            return this.isBranch;
        }
        public void _invalidateIsBranch() { this.isBranch = null; }
        private LeafEnvelope leaf;
        private boolean _shouldWriteLeaf = false;
        private boolean _enabledLeaf = true;
        public LeafEnvelope leaf() {
            if (_shouldWriteLeaf)
                _writeLeaf();
            if (this.leaf != null)
                return this.leaf;
            if (!_enabledLeaf)
                return null;
            if (!(isBranch())) {
                long _pos = this._io.pos();
                this._io.seek(_root().payloadOrigin() + contentOffset());
                this._raw_leaf = this._io.readBytes(span());
                KaitaiStream _io__raw_leaf = new ByteBufferKaitaiStream(this._raw_leaf);
                this.leaf = new LeafEnvelope(_io__raw_leaf, this, _root);
                this.leaf._read();
                this._io.seek(_pos);
            }
            return this.leaf;
        }
        public void setLeaf(LeafEnvelope _v) { _dirty = true; leaf = _v; }
        public void setLeaf_Enabled(boolean _v) { _dirty = true; _enabledLeaf = _v; }

        private void _writeLeaf() {
            _shouldWriteLeaf = false;
            if (!(isBranch())) {
                long _pos = this._io.pos();
                this._io.seek(_root().payloadOrigin() + contentOffset());
                final KaitaiStream _io__raw_leaf = new ByteBufferKaitaiStream(span());
                this._io.addChildStream(_io__raw_leaf);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (span()));
                    final NodeEntry _this = this;
                    _io__raw_leaf.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_leaf = _io__raw_leaf.toByteArray();
                            if (_this._raw_leaf.length != span())
                                throw new ConsistencyError("raw(leaf)", span(), _this._raw_leaf.length);
                            parent.writeBytes(_this._raw_leaf);
                        }
                    });
                }
                this.leaf._write_Seq(_io__raw_leaf);
                this._io.seek(_pos);
            }
        }
        private long firstChild;
        private short childCount;
        private Long contentOffsetU32;
        private Long contentOffsetU64;
        private int south;
        private int west;
        private int north;
        private int east;
        private long span;
        private MinimapMmd _root;
        private MinimapMmd _parent;
        private byte[] _raw_leaf;
        public long firstChild() { return firstChild; }
        public void setFirstChild(long _v) { _dirty = true; firstChild = _v; }
        public short childCount() { return childCount; }
        public void setChildCount(short _v) { _dirty = true; childCount = _v; }
        public Long contentOffsetU32() { return contentOffsetU32; }
        public void setContentOffsetU32(Long _v) { _dirty = true; contentOffsetU32 = _v; }
        public Long contentOffsetU64() { return contentOffsetU64; }
        public void setContentOffsetU64(Long _v) { _dirty = true; contentOffsetU64 = _v; }

        /**
         * Bounding box minimum latitude in 1e-5 degrees.
         */
        public int south() { return south; }
        public void setSouth(int _v) { _dirty = true; south = _v; }

        /**
         * Bounding box minimum longitude in 1e-5 degrees.
         */
        public int west() { return west; }
        public void setWest(int _v) { _dirty = true; west = _v; }

        /**
         * Bounding box maximum latitude in 1e-5 degrees.
         */
        public int north() { return north; }
        public void setNorth(int _v) { _dirty = true; north = _v; }

        /**
         * Bounding box maximum longitude in 1e-5 degrees.
         */
        public int east() { return east; }
        public void setEast(int _v) { _dirty = true; east = _v; }

        /**
         * Payload byte length for leaf nodes, or lazy subtree node count for depth-8 branches.
         */
        public long span() { return span; }
        public void setSpan(long _v) { _dirty = true; span = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd _parent() { return _parent; }
        public void set_parent(MinimapMmd _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_leaf() { return _raw_leaf; }
        public void set_raw_Leaf(byte[] _v) { _dirty = true; _raw_leaf = _v; }
    }
    public static class SectionDescriptor extends KaitaiStruct.ReadWrite {
        public SectionDescriptor(int idx) {
            this(null, null, null, idx);
        }

        public SectionDescriptor(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public SectionDescriptor(KaitaiStream _io, MinimapMmd.LeafEnvelope _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public SectionDescriptor(KaitaiStream _io, MinimapMmd.LeafEnvelope _parent, MinimapMmd _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            this.relOffset = this._io.readU4le();
            this.minLat = this._io.readS4le();
            this.minLon = this._io.readS4le();
            this.maxLat = this._io.readS4le();
            this.maxLon = this._io.readS4le();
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
            this._io.writeU4le(this.relOffset);
            this._io.writeS4le(this.minLat);
            this._io.writeS4le(this.minLon);
            this._io.writeS4le(this.maxLat);
            this._io.writeS4le(this.maxLon);
        }

        public void _check() {
            if (_enabledBody) {
                if (!Objects.equals(this.body._root(), _root()))
                    throw new ConsistencyError("body", _root(), this.body._root());
                if (!Objects.equals(this.body._parent(), this))
                    throw new ConsistencyError("body", this, this.body._parent());
            }
            _dirty = false;
        }
        private SectionRecord body;
        private boolean _shouldWriteBody = false;
        private boolean _enabledBody = true;
        public SectionRecord body() {
            if (_shouldWriteBody)
                _writeBody();
            if (this.body != null)
                return this.body;
            if (!_enabledBody)
                return null;
            long _pos = this._io.pos();
            this._io.seek(relOffset());
            this._raw_body = this._io.readBytes(sectionSize());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new SectionRecord(_io__raw_body, this, _root);
            this.body._read();
            this._io.seek(_pos);
            return this.body;
        }
        public void setBody(SectionRecord _v) { _dirty = true; body = _v; }
        public void setBody_Enabled(boolean _v) { _dirty = true; _enabledBody = _v; }

        private void _writeBody() {
            _shouldWriteBody = false;
            long _pos = this._io.pos();
            this._io.seek(relOffset());
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(sectionSize());
            this._io.addChildStream(_io__raw_body);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (sectionSize()));
                final SectionDescriptor _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != sectionSize())
                            throw new ConsistencyError("raw(body)", sectionSize(), _this._raw_body.length);
                        parent.writeBytes(_this._raw_body);
                    }
                });
            }
            this.body._write_Seq(_io__raw_body);
            this._io.seek(_pos);
        }
        private Integer sectionSize;
        public Integer sectionSize() {
            if (this.sectionSize != null)
                return this.sectionSize;
            this.sectionSize = ((Number) ((idx() + 1 < ((Number) (_parent().sectionCount())).intValue() ? ((Number) (_parent().descriptors().get(((Number) (idx() + 1)).intValue()).relOffset())).longValue() : ((Number) (_parent()._io().size())).longValue()) - ((Number) (relOffset())).longValue())).intValue();
            return this.sectionSize;
        }
        public void _invalidateSectionSize() { this.sectionSize = null; }
        private long relOffset;
        private int minLat;
        private int minLon;
        private int maxLat;
        private int maxLon;
        private int idx;
        private MinimapMmd _root;
        private MinimapMmd.LeafEnvelope _parent;
        private byte[] _raw_body;
        public long relOffset() { return relOffset; }
        public void setRelOffset(long _v) { _dirty = true; relOffset = _v; }
        public int minLat() { return minLat; }
        public void setMinLat(int _v) { _dirty = true; minLat = _v; }
        public int minLon() { return minLon; }
        public void setMinLon(int _v) { _dirty = true; minLon = _v; }
        public int maxLat() { return maxLat; }
        public void setMaxLat(int _v) { _dirty = true; maxLat = _v; }
        public int maxLon() { return maxLon; }
        public void setMaxLon(int _v) { _dirty = true; maxLon = _v; }
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd.LeafEnvelope _parent() { return _parent; }
        public void set_parent(MinimapMmd.LeafEnvelope _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    public static class SectionMetadata extends KaitaiStruct.ReadWrite {
        public static SectionMetadata fromFile(String fileName) throws IOException {
            return new SectionMetadata(new ByteBufferKaitaiStream(fileName));
        }
        public SectionMetadata() {
            this(null, null, null);
        }

        public SectionMetadata(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionMetadata(KaitaiStream _io, MinimapMmd.SectionRecord _parent) {
            this(_io, _parent, null);
        }

        public SectionMetadata(KaitaiStream _io, MinimapMmd.SectionRecord _parent, MinimapMmd _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.sectionType = new String(this._io.readBytes(1), StandardCharsets.US_ASCII);
            this.styleByte = this._io.readU1();
            this.attrCount = this._io.readU1();
            this.attrDecls = new ArrayList<AttrDecl>();
            for (int i = 0; i < attrCount(); i++) {
                AttrDecl _t_attrDecls = new AttrDecl(this._io, this, _root);
                try {
                    _t_attrDecls._read();
                } finally {
                    this.attrDecls.add(_t_attrDecls);
                }
            }
            this.payloadBytes = this._io.readBytesFull();
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.attrDecls.size(); i++) {
                this.attrDecls.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes((this.sectionType).getBytes(Charset.forName("ASCII")));
            this._io.writeU1(this.styleByte);
            this._io.writeU1(this.attrCount);
            for (int i = 0; i < this.attrDecls.size(); i++) {
                this.attrDecls.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            this._io.writeBytes(this.payloadBytes);
            if (!(this._io.isEof()))
                throw new ConsistencyError("payload_bytes", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if ((this.sectionType).getBytes(Charset.forName("ASCII")).length != 1)
                throw new ConsistencyError("section_type", 1, (this.sectionType).getBytes(Charset.forName("ASCII")).length);
            if (this.attrDecls.size() != attrCount())
                throw new ConsistencyError("attr_decls", attrCount(), this.attrDecls.size());
            for (int i = 0; i < this.attrDecls.size(); i++) {
                if (!Objects.equals(this.attrDecls.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("attr_decls", _root(), this.attrDecls.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.attrDecls.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("attr_decls", this, this.attrDecls.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private String sectionType;
        private int styleByte;
        private int attrCount;
        private List<AttrDecl> attrDecls;
        private byte[] payloadBytes;
        private MinimapMmd _root;
        private MinimapMmd.SectionRecord _parent;

        /**
         * Section handler class ('R', 'L', 'A', 'P', or 'T').
         */
        public String sectionType() { return sectionType; }
        public void setSectionType(String _v) { _dirty = true; sectionType = _v; }

        /**
         * Indexes native render_id table 0x10812220 (R/L/A) or feature table 0x10811e10 (P); T forces 11.
         */
        public int styleByte() { return styleByte; }
        public void setStyleByte(int _v) { _dirty = true; styleByte = _v; }
        public int attrCount() { return attrCount; }
        public void setAttrCount(int _v) { _dirty = true; attrCount = _v; }
        public List<AttrDecl> attrDecls() { return attrDecls; }
        public void setAttrDecls(List<AttrDecl> _v) { _dirty = true; attrDecls = _v; }

        /**
         * Concatenated binary attr 5 (8-byte u64 shield IDs) followed by UTF-8 strings (decoded using attr_len UTF-16 code units).
         */
        public byte[] payloadBytes() { return payloadBytes; }
        public void setPayloadBytes(byte[] _v) { _dirty = true; payloadBytes = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd.SectionRecord _parent() { return _parent; }
        public void set_parent(MinimapMmd.SectionRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class SectionRecord extends KaitaiStruct.ReadWrite {
        public static SectionRecord fromFile(String fileName) throws IOException {
            return new SectionRecord(new ByteBufferKaitaiStream(fileName));
        }
        public SectionRecord() {
            this(null, null, null);
        }

        public SectionRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionRecord(KaitaiStream _io, MinimapMmd.SectionDescriptor _parent) {
            this(_io, _parent, null);
        }

        public SectionRecord(KaitaiStream _io, MinimapMmd.SectionDescriptor _parent, MinimapMmd _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.metaLen = this._io.readU2le();
            this._raw_metadata = this._io.readBytes(metaLen());
            KaitaiStream _io__raw_metadata = new ByteBufferKaitaiStream(this._raw_metadata);
            this.metadata = new SectionMetadata(_io__raw_metadata, this, _root);
            this.metadata._read();
            if (!metadata().sectionType().equals("P")) {
                this.geometryBytes = this._io.readBytesFull();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.metadata._fetchInstances();
            if (!metadata().sectionType().equals("P")) {
            }
            geometry();
            if (this.geometry != null) {
                this.geometry._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteGeometry = _enabledGeometry;
            this._io.writeU2le(this.metaLen);
            final KaitaiStream _io__raw_metadata = new ByteBufferKaitaiStream(metaLen());
            this._io.addChildStream(_io__raw_metadata);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (metaLen()));
                final SectionRecord _this = this;
                _io__raw_metadata.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_metadata = _io__raw_metadata.toByteArray();
                        if (_this._raw_metadata.length != metaLen())
                            throw new ConsistencyError("raw(metadata)", metaLen(), _this._raw_metadata.length);
                        parent.writeBytes(_this._raw_metadata);
                    }
                });
            }
            this.metadata._write_Seq(_io__raw_metadata);
            if (!metadata().sectionType().equals("P")) {
                this._io.writeBytes(this.geometryBytes);
                if (!(this._io.isEof()))
                    throw new ConsistencyError("geometry_bytes", 0, this._io.size() - this._io.pos());
            }
        }

        public void _check() {
            if (!Objects.equals(this.metadata._root(), _root()))
                throw new ConsistencyError("metadata", _root(), this.metadata._root());
            if (!Objects.equals(this.metadata._parent(), this))
                throw new ConsistencyError("metadata", this, this.metadata._parent());
            if (!metadata().sectionType().equals("P")) {
            }
            if (_enabledGeometry) {
            }
            _dirty = false;
        }
        private CoordStream geometry;
        private boolean _shouldWriteGeometry = false;
        private boolean _enabledGeometry = true;

        /**
         * Structured nibble-delta coordinate ring stream(s) decoded from geometry_bytes (chaining next_ring for polygon holes).
         */
        public CoordStream geometry() {
            if (_shouldWriteGeometry)
                _writeGeometry();
            if (this.geometry != null)
                return this.geometry;
            if (!_enabledGeometry)
                return null;
            if ( ((!metadata().sectionType().equals("P")) && (_io().size() > ((long) 2) + ((Number) (metaLen())).longValue())) ) {
                long _pos = this._io.pos();
                this._io.seek(((long) 2) + ((Number) (metaLen())).longValue());
                this._raw_geometry = this._io.readBytes(_io().size() - (((long) 2) + ((Number) (metaLen())).longValue()));
                KaitaiStream _io__raw_geometry = new ByteBufferKaitaiStream(this._raw_geometry);
                this.geometry = new CoordStream(_io__raw_geometry, this, _root);
                this.geometry._read();
                this._io.seek(_pos);
            }
            return this.geometry;
        }
        public void setGeometry(CoordStream _v) { _dirty = true; geometry = _v; }
        public void setGeometry_Enabled(boolean _v) { _dirty = true; _enabledGeometry = _v; }

        private void _writeGeometry() {
            _shouldWriteGeometry = false;
            if ( ((!metadata().sectionType().equals("P")) && (_io().size() > ((long) 2) + ((Number) (metaLen())).longValue())) ) {
                long _pos = this._io.pos();
                this._io.seek(((long) 2) + ((Number) (metaLen())).longValue());
                if (!Objects.equals(this.geometry._root(), _root()))
                    throw new ConsistencyError("geometry", _root(), this.geometry._root());
                if (!Objects.equals(this.geometry._parent(), this))
                    throw new ConsistencyError("geometry", this, this.geometry._parent());
                final KaitaiStream _io__raw_geometry = new ByteBufferKaitaiStream(_io().size() - (((long) 2) + ((Number) (metaLen())).longValue()));
                this._io.addChildStream(_io__raw_geometry);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (_io().size() - (((long) 2) + ((Number) (metaLen())).longValue())));
                    final SectionRecord _this = this;
                    _io__raw_geometry.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_geometry = _io__raw_geometry.toByteArray();
                            if (_this._raw_geometry.length != _io().size() - (((long) 2) + ((Number) (metaLen())).longValue()))
                                throw new ConsistencyError("raw(geometry)", _io().size() - (((long) 2) + ((Number) (metaLen())).longValue()), _this._raw_geometry.length);
                            parent.writeBytes(_this._raw_geometry);
                        }
                    });
                }
                this.geometry._write_Seq(_io__raw_geometry);
                this._io.seek(_pos);
            }
        }
        private int metaLen;
        private SectionMetadata metadata;
        private byte[] geometryBytes;
        private MinimapMmd _root;
        private MinimapMmd.SectionDescriptor _parent;
        private byte[] _raw_metadata;
        private byte[] _raw_geometry;
        public int metaLen() { return metaLen; }
        public void setMetaLen(int _v) { _dirty = true; metaLen = _v; }
        public SectionMetadata metadata() { return metadata; }
        public void setMetadata(SectionMetadata _v) { _dirty = true; metadata = _v; }

        /**
         * Nibble-packed delta coordinate stream(s) decoded by 0x10216924.
         * Each ring starts with u2 coord_count (2 * point_count), then coord_count
         * nibbles packed high-half-first (sign bit 8, mag nibbles 0..7 LSB-first),
         * padded to the next byte boundary. 'A' carries outer + zero or more hole rings.
         */
        public byte[] geometryBytes() { return geometryBytes; }
        public void setGeometryBytes(byte[] _v) { _dirty = true; geometryBytes = _v; }
        public MinimapMmd _root() { return _root; }
        public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
        public MinimapMmd.SectionDescriptor _parent() { return _parent; }
        public void set_parent(MinimapMmd.SectionDescriptor _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_metadata() { return _raw_metadata; }
        public void set_raw_Metadata(byte[] _v) { _dirty = true; _raw_metadata = _v; }
        public byte[] _raw_geometry() { return _raw_geometry; }
        public void set_raw_Geometry(byte[] _v) { _dirty = true; _raw_geometry = _v; }
    }
    private List<NodeEntry> allNodes;
    private boolean _shouldWriteAllNodes = false;
    private boolean _enabledAllNodes = true;

    /**
     * Lazy view over the full global quadtree node directory (total_nodes entries).
     */
    public List<NodeEntry> allNodes() {
        if (_shouldWriteAllNodes)
            _writeAllNodes();
        if (this.allNodes != null)
            return this.allNodes;
        if (!_enabledAllNodes)
            return null;
        long _pos = this._io.pos();
        this._io.seek(136);
        this.allNodes = new ArrayList<NodeEntry>();
        for (int i = 0; i < totalNodes(); i++) {
            NodeEntry _t_allNodes = new NodeEntry(this._io, this, _root);
            try {
                _t_allNodes._read();
            } finally {
                this.allNodes.add(_t_allNodes);
            }
        }
        this._io.seek(_pos);
        return this.allNodes;
    }
    public void setAllNodes(List<NodeEntry> _v) { _dirty = true; allNodes = _v; }
    public void setAllNodes_Enabled(boolean _v) { _dirty = true; _enabledAllNodes = _v; }

    private void _writeAllNodes() {
        _shouldWriteAllNodes = false;
        long _pos = this._io.pos();
        this._io.seek(136);
        for (int i = 0; i < this.allNodes.size(); i++) {
            this.allNodes.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
        this._io.seek(_pos);
    }
    private Boolean isV2;
    public Boolean isV2() {
        if (this.isV2 != null)
            return this.isV2;
        this.isV2 = versionChar() - 48 == 2;
        return this.isV2;
    }
    public void _invalidateIsV2() { this.isV2 = null; }
    private Long nodeStride;
    public Long nodeStride() {
        if (this.nodeStride != null)
            return this.nodeStride;
        this.nodeStride = ((Number) (((Number) ((isV2() ? 34 : 30))).longValue())).longValue();
        return this.nodeStride;
    }
    public void _invalidateNodeStride() { this.nodeStride = null; }
    private Integer payloadOrigin;

    /**
     * File offset of leaf payload byte 0 (verified exact on all 12 A12 & F11 files).
     */
    public Integer payloadOrigin() {
        if (this.payloadOrigin != null)
            return this.payloadOrigin;
        this.payloadOrigin = ((Number) (((long) 136) + ((Number) (totalNodes())).longValue() * nodeStride())).intValue();
        return this.payloadOrigin;
    }
    public void _invalidatePayloadOrigin() { this.payloadOrigin = null; }
    private byte[] magicPrefix;
    private int versionChar;
    private byte[] reserved;
    private String buildTimestamp;
    private int unknownU0;
    private int declaredLevel;
    private long totalNodes;
    private long residentNodes;
    private List<NodeEntry> residentDirectory;
    private MinimapMmd _root;
    private KaitaiStruct.ReadWrite _parent;
    public byte[] magicPrefix() { return magicPrefix; }
    public void setMagicPrefix(byte[] _v) { _dirty = true; magicPrefix = _v; }

    /**
     * ASCII '1' (v0.91, 30-byte nodes) or '2' (v0.92, 34-byte nodes).
     */
    public int versionChar() { return versionChar; }
    public void setVersionChar(int _v) { _dirty = true; versionChar = _v; }
    public byte[] reserved() { return reserved; }
    public void setReserved(byte[] _v) { _dirty = true; reserved = _v; }
    public String buildTimestamp() { return buildTimestamp; }
    public void setBuildTimestamp(String _v) { _dirty = true; buildTimestamp = _v; }

    /**
     * Always 9 on A4, A12, K8, and F11; read and discarded by 0x1021588c.
     */
    public int unknownU0() { return unknownU0; }
    public void setUnknownU0(int _v) { _dirty = true; unknownU0 = _v; }

    /**
     * Map pyramid level (D1_L2 stores 3; other levels match filename across A4/A12/K8/F11).
     */
    public int declaredLevel() { return declaredLevel; }
    public void setDeclaredLevel(int _v) { _dirty = true; declaredLevel = _v; }

    /**
     * Complete node count across resident + lazy blocks; locates payload_origin.
     */
    public long totalNodes() { return totalNodes; }
    public void setTotalNodes(long _v) { _dirty = true; totalNodes = _v; }

    /**
     * Initial resident directory node count loaded at open (starting at offset 136).
     */
    public long residentNodes() { return residentNodes; }
    public void setResidentNodes(long _v) { _dirty = true; residentNodes = _v; }
    public List<NodeEntry> residentDirectory() { return residentDirectory; }
    public void setResidentDirectory(List<NodeEntry> _v) { _dirty = true; residentDirectory = _v; }
    public MinimapMmd _root() { return _root; }
    public void set_root(MinimapMmd _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
