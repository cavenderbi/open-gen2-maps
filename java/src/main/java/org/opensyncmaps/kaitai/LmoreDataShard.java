// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Objects;
import io.kaitai.struct.ConsistencyError;
import java.util.List;


/**
 * Single graph-shard record addressed by second_index.binary (data_offset, data_length).
 * Pass is_nonbase = (family != 0): non-base shards (data.binary1..12) prepend
 * ShortcutBaseOffset + two WeightBlock varints before the 4-byte shard header.
 * Verified against NavMapPluginMyGlobal.dll 0x103bff24, 0x103a9778, 0x103a9c80,
 * 0x103aec04, 0x103af688.
 * Note on owned_edge_body length_ext: 0x103aec04 gates the cached_shape_point
 * extension offset (length_ext) on signed(raw_length) > 9999 (unconditionally for
 * compressed bodies, and only when not is_nonbase for uncompressed bodies at
 * 0x103af4dc). Because raw_length follows the variable-width canonical Huffman
 * token from tables.binary (table 3 or 4), length_ext cannot be decoded inside
 * this standalone schema without breaking external callers that pass only
 * is_nonbase; host code pairs owned_edge_body(is_nonbase).huffman_and_tail_raw
 * with lmore_tables.
 */
public class LmoreDataShard extends KaitaiStruct.ReadWrite {
    public LmoreDataShard(boolean isNonbase) {
        this(null, null, null, isNonbase);
    }

    public LmoreDataShard(KaitaiStream _io, boolean isNonbase) {
        this(_io, null, null, isNonbase);
    }

    public LmoreDataShard(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, boolean isNonbase) {
        this(_io, _parent, null, isNonbase);
    }

    public LmoreDataShard(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreDataShard _root, boolean isNonbase) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
        this.isNonbase = isNonbase;
    }
    public void _read() {
        if (isNonbase()) {
            this.preamble = new NonbasePreamble(this._io, this, _root);
            this.preamble._read();
        }
        this.rawCount = this._io.readU1();
        this.rawCountA = this._io.readU1();
        this.rawCountB = this._io.readU1();
        this.cutoffFlag = this._io.readU1();
        this.offsetCells = new ArrayList<OffsetCell>();
        for (int i = 0; i < count(); i++) {
            OffsetCell _t_offsetCells = new OffsetCell(this._io, this, _root, (((Number) (i)).longValue() < ((Number) (countA())).longValue() ? ((int) 1) : (((Number) (i)).longValue() < ((Number) (countA())).longValue() + ((Number) (countB())).longValue() ? ((int) 2) : ((int) 3))));
            try {
                _t_offsetCells._read();
            } finally {
                this.offsetCells.add(_t_offsetCells);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        if (isNonbase()) {
            this.preamble._fetchInstances();
        }
        for (int i = 0; i < this.offsetCells.size(); i++) {
            this.offsetCells.get(((Number) (i)).intValue())._fetchInstances();
        }
        subrecords();
        if (this.subrecords != null) {
            for (int i = 0; i < this.subrecords.size(); i++) {
                this.subrecords.get(((Number) (i)).intValue())._fetchInstances();
            }
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteSubrecords = _enabledSubrecords;
        if (isNonbase()) {
            this.preamble._write_Seq(this._io);
        }
        this._io.writeU1(this.rawCount);
        this._io.writeU1(this.rawCountA);
        this._io.writeU1(this.rawCountB);
        this._io.writeU1(this.cutoffFlag);
        for (int i = 0; i < this.offsetCells.size(); i++) {
            this.offsetCells.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (isNonbase()) {
            if (!Objects.equals(this.preamble._root(), _root()))
                throw new ConsistencyError("preamble", _root(), this.preamble._root());
            if (!Objects.equals(this.preamble._parent(), this))
                throw new ConsistencyError("preamble", this, this.preamble._parent());
        }
        if (this.offsetCells.size() != count())
            throw new ConsistencyError("offset_cells", count(), this.offsetCells.size());
        for (int i = 0; i < this.offsetCells.size(); i++) {
            if (!Objects.equals(this.offsetCells.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("offset_cells", _root(), this.offsetCells.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.offsetCells.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("offset_cells", this, this.offsetCells.get(((Number) (i)).intValue())._parent());
            if (this.offsetCells.get(((Number) (i)).intValue()).width() != (((Number) (i)).longValue() < ((Number) (countA())).longValue() ? ((int) 1) : (((Number) (i)).longValue() < ((Number) (countA())).longValue() + ((Number) (countB())).longValue() ? ((int) 2) : ((int) 3))))
                throw new ConsistencyError("offset_cells", (((Number) (i)).longValue() < ((Number) (countA())).longValue() ? ((int) 1) : (((Number) (i)).longValue() < ((Number) (countA())).longValue() + ((Number) (countB())).longValue() ? ((int) 2) : ((int) 3))), this.offsetCells.get(((Number) (i)).intValue()).width());
        }
        if (_enabledSubrecords) {
            if (this.subrecords.size() != count())
                throw new ConsistencyError("subrecords", count(), this.subrecords.size());
            for (int i = 0; i < this.subrecords.size(); i++) {
                if (!Objects.equals(this.subrecords.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("subrecords", _root(), this.subrecords.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.subrecords.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("subrecords", this, this.subrecords.get(((Number) (i)).intValue())._parent());
                if (this.subrecords.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("subrecords", ((Number) (i)).intValue(), this.subrecords.get(((Number) (i)).intValue()).idx());
            }
        }
        _dirty = false;
    }
    public static class BaseNodeHdr extends KaitaiStruct.ReadWrite {
        public static BaseNodeHdr fromFile(String fileName) throws IOException {
            return new BaseNodeHdr(new ByteBufferKaitaiStream(fileName));
        }
        public BaseNodeHdr() {
            this(null, null, null);
        }

        public BaseNodeHdr(KaitaiStream _io) {
            this(_io, null, null);
        }

        public BaseNodeHdr(KaitaiStream _io, LmoreDataShard.NodeRecord _parent) {
            this(_io, _parent, null);
        }

        public BaseNodeHdr(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, LmoreDataShard _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            this.b1 = this._io.readU1();
            this.b2 = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            this._io.writeU1(this.b1);
            this._io.writeU1(this.b2);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer incomingRefCount;
        public Integer incomingRefCount() {
            if (this.incomingRefCount != null)
                return this.incomingRefCount;
            this.incomingRefCount = ((Number) (((Number) (b1() & 15)).intValue())).intValue();
            return this.incomingRefCount;
        }
        public void _invalidateIncomingRefCount() { this.incomingRefCount = null; }
        private Integer nib2;
        public Integer nib2() {
            if (this.nib2 != null)
                return this.nib2;
            this.nib2 = ((Number) (((Number) (b1() >> 4 & 15)).intValue())).intValue();
            return this.nib2;
        }
        public void _invalidateNib2() { this.nib2 = null; }
        private Integer nib3;
        public Integer nib3() {
            if (this.nib3 != null)
                return this.nib3;
            this.nib3 = ((Number) (((Number) (b1() & 15)).intValue())).intValue();
            return this.nib3;
        }
        public void _invalidateNib3() { this.nib3 = null; }
        private Integer nib5;
        public Integer nib5() {
            if (this.nib5 != null)
                return this.nib5;
            this.nib5 = ((Number) (((Number) (b2() & 15)).intValue())).intValue();
            return this.nib5;
        }
        public void _invalidateNib5() { this.nib5 = null; }
        private Integer outCnt;
        public Integer outCnt() {
            if (this.outCnt != null)
                return this.outCnt;
            this.outCnt = ((Number) (((Number) (b0() >> 4 & 15)).intValue())).intValue();
            return this.outCnt;
        }
        public void _invalidateOutCnt() { this.outCnt = null; }
        private Integer outgoingRefCount;
        public Integer outgoingRefCount() {
            if (this.outgoingRefCount != null)
                return this.outgoingRefCount;
            this.outgoingRefCount = ((Number) (((Number) (b1() >> 4 & 15)).intValue())).intValue();
            return this.outgoingRefCount;
        }
        public void _invalidateOutgoingRefCount() { this.outgoingRefCount = null; }
        private Integer ownedEdges;
        public Integer ownedEdges() {
            if (this.ownedEdges != null)
                return this.ownedEdges;
            this.ownedEdges = ((Number) (((Number) (b0() & 15)).intValue())).intValue();
            return this.ownedEdges;
        }
        public void _invalidateOwnedEdges() { this.ownedEdges = null; }
        private Integer physicalRefCount;
        public Integer physicalRefCount() {
            if (this.physicalRefCount != null)
                return this.physicalRefCount;
            this.physicalRefCount = ((Number) (((Number) (b2() & 15)).intValue())).intValue();
            return this.physicalRefCount;
        }
        public void _invalidatePhysicalRefCount() { this.physicalRefCount = null; }
        private Integer totalEdges;
        public Integer totalEdges() {
            if (this.totalEdges != null)
                return this.totalEdges;
            this.totalEdges = ((Number) (((Number) (b2() >> 4 & 15)).intValue())).intValue();
            return this.totalEdges;
        }
        public void _invalidateTotalEdges() { this.totalEdges = null; }
        private int b0;
        private int b1;
        private int b2;
        private LmoreDataShard _root;
        private LmoreDataShard.NodeRecord _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public int b1() { return b1; }
        public void setB1(int _v) { _dirty = true; b1 = _v; }
        public int b2() { return b2; }
        public void setB2(int _v) { _dirty = true; b2 = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.NodeRecord _parent() { return _parent; }
        public void set_parent(LmoreDataShard.NodeRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class BudgetLevelPair extends KaitaiStruct.ReadWrite {
        public static BudgetLevelPair fromFile(String fileName) throws IOException {
            return new BudgetLevelPair(new ByteBufferKaitaiStream(fileName));
        }
        public BudgetLevelPair() {
            this(null, null, null);
        }

        public BudgetLevelPair(KaitaiStream _io) {
            this(_io, null, null);
        }

        public BudgetLevelPair(KaitaiStream _io, LmoreDataShard.DistanceBudget _parent) {
            this(_io, _parent, null);
        }

        public BudgetLevelPair(KaitaiStream _io, LmoreDataShard.DistanceBudget _parent, LmoreDataShard _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.forwardDelta = new Bigend128U(this._io);
            this.forwardDelta._read();
            this.backwardDelta = new Bigend128U(this._io);
            this.backwardDelta._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.forwardDelta._fetchInstances();
            this.backwardDelta._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.forwardDelta._write_Seq(this._io);
            this.backwardDelta._write_Seq(this._io);
        }

        public void _check() {
            _dirty = false;
        }
        private Bigend128U forwardDelta;
        private Bigend128U backwardDelta;
        private LmoreDataShard _root;
        private LmoreDataShard.DistanceBudget _parent;
        public Bigend128U forwardDelta() { return forwardDelta; }
        public void setForwardDelta(Bigend128U _v) { _dirty = true; forwardDelta = _v; }
        public Bigend128U backwardDelta() { return backwardDelta; }
        public void setBackwardDelta(Bigend128U _v) { _dirty = true; backwardDelta = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.DistanceBudget _parent() { return _parent; }
        public void set_parent(LmoreDataShard.DistanceBudget _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Per-node directional distance budget block parsed by 0x103a9c80.
     * Emitted on base nodes iff idx < cutoff_flag and on all non-base nodes.
     * Contains level-0 forward budget, signed level-0 backward delta, and
     * per-level (forward_delta, backward_delta) pairs up to (global_max_level - 1).
     */
    public static class DistanceBudget extends KaitaiStruct.ReadWrite {
        public static DistanceBudget fromFile(String fileName) throws IOException {
            return new DistanceBudget(new ByteBufferKaitaiStream(fileName));
        }
        public DistanceBudget() {
            this(null, null, null);
        }

        public DistanceBudget(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DistanceBudget(KaitaiStream _io, LmoreDataShard.NodeRecord _parent) {
            this(_io, _parent, null);
        }

        public DistanceBudget(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, LmoreDataShard _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.level0Forward = new Bigend128U(this._io);
            this.level0Forward._read();
            this.level0BackwardDelta = new Bigend128S(this._io);
            this.level0BackwardDelta._read();
            this.levelDeltas = new ArrayList<BudgetLevelPair>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    BudgetLevelPair _t_levelDeltas = new BudgetLevelPair(this._io, this, _root);
                    try {
                        _t_levelDeltas._read();
                    } finally {
                        this.levelDeltas.add(_t_levelDeltas);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.level0Forward._fetchInstances();
            this.level0BackwardDelta._fetchInstances();
            for (int i = 0; i < this.levelDeltas.size(); i++) {
                this.levelDeltas.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.level0Forward._write_Seq(this._io);
            this.level0BackwardDelta._write_Seq(this._io);
            for (int i = 0; i < this.levelDeltas.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("level_deltas", 0, this._io.size() - this._io.pos());
                this.levelDeltas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("level_deltas", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.levelDeltas.size(); i++) {
                if (!Objects.equals(this.levelDeltas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("level_deltas", _root(), this.levelDeltas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.levelDeltas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("level_deltas", this, this.levelDeltas.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private Integer level0Backward;
        public Integer level0Backward() {
            if (this.level0Backward != null)
                return this.level0Backward;
            this.level0Backward = ((Number) (level0Forward().value() + level0BackwardDelta().value())).intValue();
            return this.level0Backward;
        }
        public void _invalidateLevel0Backward() { this.level0Backward = null; }
        private Bigend128U level0Forward;
        private Bigend128S level0BackwardDelta;
        private List<BudgetLevelPair> levelDeltas;
        private LmoreDataShard _root;
        private LmoreDataShard.NodeRecord _parent;
        public Bigend128U level0Forward() { return level0Forward; }
        public void setLevel0Forward(Bigend128U _v) { _dirty = true; level0Forward = _v; }
        public Bigend128S level0BackwardDelta() { return level0BackwardDelta; }
        public void setLevel0BackwardDelta(Bigend128S _v) { _dirty = true; level0BackwardDelta = _v; }
        public List<BudgetLevelPair> levelDeltas() { return levelDeltas; }
        public void setLevelDeltas(List<BudgetLevelPair> _v) { _dirty = true; levelDeltas = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.NodeRecord _parent() { return _parent; }
        public void set_parent(LmoreDataShard.NodeRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class EdgeRef extends KaitaiStruct.ReadWrite {
        public EdgeRef(boolean isNonbase) {
            this(null, null, null, isNonbase);
        }

        public EdgeRef(KaitaiStream _io, boolean isNonbase) {
            this(_io, null, null, isNonbase);
        }

        public EdgeRef(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, boolean isNonbase) {
            this(_io, _parent, null, isNonbase);
        }

        public EdgeRef(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, LmoreDataShard _root, boolean isNonbase) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.isNonbase = isNonbase;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            this.b1 = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            this._io.writeU1(this.b1);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer actualBodyLen;
        public Integer actualBodyLen() {
            if (this.actualBodyLen != null)
                return this.actualBodyLen;
            this.actualBodyLen = ((Number) ((isNonbase() ? b0() : b1()))).intValue();
            return this.actualBodyLen;
        }
        public void _invalidateActualBodyLen() { this.actualBodyLen = null; }
        private Integer flags;
        public Integer flags() {
            if (this.flags != null)
                return this.flags;
            this.flags = ((Number) ((isNonbase() ? b1() : b0()))).intValue();
            return this.flags;
        }
        public void _invalidateFlags() { this.flags = null; }
        private int b0;
        private int b1;
        private boolean isNonbase;
        private LmoreDataShard _root;
        private LmoreDataShard.NodeRecord _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public int b1() { return b1; }
        public void setB1(int _v) { _dirty = true; b1 = _v; }
        public boolean isNonbase() { return isNonbase; }
        public void setIsNonbase(boolean _v) { _dirty = true; isNonbase = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.NodeRecord _parent() { return _parent; }
        public void set_parent(LmoreDataShard.NodeRecord _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Incident-edge reference entry parsed after owned_bodies (0x103aa3a4).
     * Base entries pack ordinal (bits 0..3), special (bit 4), incoming/outgoing
     * boundary (bits 5/6), relative delta flag (bit 7), 1-byte target_selector,
     * and optional signed record_delta.
     * Non-base entries use lead=0xff as a local owned-road alias marker followed
     * by alias_context; otherwise lead is the context byte. Next come
     * ordinal_control (bit 7 = has_record_delta, bits 6..0 = ordinal or 0x7f
     * escape), optional extended_ordinal, target_selector (omitted on aliases),
     * and optional signed record_delta.
     */
    public static class IncidentRef extends KaitaiStruct.ReadWrite {
        public IncidentRef(boolean isNonbase) {
            this(null, null, null, isNonbase);
        }

        public IncidentRef(KaitaiStream _io, boolean isNonbase) {
            this(_io, null, null, isNonbase);
        }

        public IncidentRef(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, boolean isNonbase) {
            this(_io, _parent, null, isNonbase);
        }

        public IncidentRef(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, LmoreDataShard _root, boolean isNonbase) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.isNonbase = isNonbase;
        }
        public void _read() {
            this.lead = this._io.readU1();
            if ( ((isNonbase()) && (lead() == 255)) ) {
                this.aliasContext = this._io.readU1();
            }
            if (isNonbase()) {
                this.ordinalControl = this._io.readU1();
            }
            if ( ((isNonbase()) && ((ordinalControl() & 127) == 127)) ) {
                this.extendedOrdinal = this._io.readU1();
            }
            if (!(isAlias())) {
                this.targetSelector = this._io.readU1();
            }
            if (hasRecordDelta()) {
                this.recordDelta = new Bigend128S(this._io);
                this.recordDelta._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if ( ((isNonbase()) && (lead() == 255)) ) {
            }
            if (isNonbase()) {
            }
            if ( ((isNonbase()) && ((ordinalControl() & 127) == 127)) ) {
            }
            if (!(isAlias())) {
            }
            if (hasRecordDelta()) {
                this.recordDelta._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.lead);
            if ( ((isNonbase()) && (lead() == 255)) ) {
                this._io.writeU1(this.aliasContext);
            }
            if (isNonbase()) {
                this._io.writeU1(this.ordinalControl);
            }
            if ( ((isNonbase()) && ((ordinalControl() & 127) == 127)) ) {
                this._io.writeU1(this.extendedOrdinal);
            }
            if (!(isAlias())) {
                this._io.writeU1(this.targetSelector);
            }
            if (hasRecordDelta()) {
                this.recordDelta._write_Seq(this._io);
            }
        }

        public void _check() {
            if ( ((isNonbase()) && (lead() == 255)) ) {
            }
            if (isNonbase()) {
            }
            if ( ((isNonbase()) && ((ordinalControl() & 127) == 127)) ) {
            }
            if (!(isAlias())) {
            }
            if (hasRecordDelta()) {
            }
            _dirty = false;
        }
        private Integer contextByte;
        public Integer contextByte() {
            if (this.contextByte != null)
                return this.contextByte;
            this.contextByte = ((Number) ((isAlias() ? aliasContext() : lead()))).intValue();
            return this.contextByte;
        }
        public void _invalidateContextByte() { this.contextByte = null; }
        private Boolean hasExtendedOrdinal;
        public Boolean hasExtendedOrdinal() {
            if (this.hasExtendedOrdinal != null)
                return this.hasExtendedOrdinal;
            this.hasExtendedOrdinal =  ((isNonbase()) && ((ordinalControl() & 127) == 127)) ;
            return this.hasExtendedOrdinal;
        }
        public void _invalidateHasExtendedOrdinal() { this.hasExtendedOrdinal = null; }
        private Boolean hasRecordDelta;
        public Boolean hasRecordDelta() {
            if (this.hasRecordDelta != null)
                return this.hasRecordDelta;
            this.hasRecordDelta = (isNonbase() ? (ordinalControl() & 128) != 0 : (lead() & 128) != 0);
            return this.hasRecordDelta;
        }
        public void _invalidateHasRecordDelta() { this.hasRecordDelta = null; }
        private Boolean isAlias;
        public Boolean isAlias() {
            if (this.isAlias != null)
                return this.isAlias;
            this.isAlias =  ((isNonbase()) && (lead() == 255)) ;
            return this.isAlias;
        }
        public void _invalidateIsAlias() { this.isAlias = null; }
        private Boolean isIncomingBoundary;
        public Boolean isIncomingBoundary() {
            if (this.isIncomingBoundary != null)
                return this.isIncomingBoundary;
            this.isIncomingBoundary =  ((!(isNonbase())) && ((lead() & 32) != 0)) ;
            return this.isIncomingBoundary;
        }
        public void _invalidateIsIncomingBoundary() { this.isIncomingBoundary = null; }
        private Boolean isOutgoingBoundary;
        public Boolean isOutgoingBoundary() {
            if (this.isOutgoingBoundary != null)
                return this.isOutgoingBoundary;
            this.isOutgoingBoundary =  ((!(isNonbase())) && ((lead() & 64) != 0)) ;
            return this.isOutgoingBoundary;
        }
        public void _invalidateIsOutgoingBoundary() { this.isOutgoingBoundary = null; }
        private Boolean isSpecial;
        public Boolean isSpecial() {
            if (this.isSpecial != null)
                return this.isSpecial;
            this.isSpecial = (isNonbase() ? contextByte() == 254 : (lead() & 16) != 0);
            return this.isSpecial;
        }
        public void _invalidateIsSpecial() { this.isSpecial = null; }
        private Integer ordinal;
        public Integer ordinal() {
            if (this.ordinal != null)
                return this.ordinal;
            this.ordinal = ((Number) ((isNonbase() ? (hasExtendedOrdinal() ? ((Number) (extendedOrdinal())).intValue() : ((Number) (ordinalControl() & 127)).intValue()) : ((Number) (lead() & 15)).intValue()))).intValue();
            return this.ordinal;
        }
        public void _invalidateOrdinal() { this.ordinal = null; }
        private int lead;
        private Integer aliasContext;
        private Integer ordinalControl;
        private Integer extendedOrdinal;
        private Integer targetSelector;
        private Bigend128S recordDelta;
        private boolean isNonbase;
        private LmoreDataShard _root;
        private LmoreDataShard.NodeRecord _parent;
        public int lead() { return lead; }
        public void setLead(int _v) { _dirty = true; lead = _v; }
        public Integer aliasContext() { return aliasContext; }
        public void setAliasContext(Integer _v) { _dirty = true; aliasContext = _v; }
        public Integer ordinalControl() { return ordinalControl; }
        public void setOrdinalControl(Integer _v) { _dirty = true; ordinalControl = _v; }
        public Integer extendedOrdinal() { return extendedOrdinal; }
        public void setExtendedOrdinal(Integer _v) { _dirty = true; extendedOrdinal = _v; }
        public Integer targetSelector() { return targetSelector; }
        public void setTargetSelector(Integer _v) { _dirty = true; targetSelector = _v; }
        public Bigend128S recordDelta() { return recordDelta; }
        public void setRecordDelta(Bigend128S _v) { _dirty = true; recordDelta = _v; }
        public boolean isNonbase() { return isNonbase; }
        public void setIsNonbase(boolean _v) { _dirty = true; isNonbase = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.NodeRecord _parent() { return _parent; }
        public void set_parent(LmoreDataShard.NodeRecord _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Graph node payload parsed by 0x103a9778 and 0x103a9c80.
     * All 2-byte owned-edge descriptors precede prefix_byte, the 103a9c80 distance
     * budget block, non-base coordinate varints, owned road bodies, and any trailing
     * incident-edge reference tail.
     */
    public static class NodeRecord extends KaitaiStruct.ReadWrite {
        public NodeRecord(boolean isNonbase, boolean hasBaseBudget) {
            this(null, null, null, isNonbase, hasBaseBudget);
        }

        public NodeRecord(KaitaiStream _io, boolean isNonbase, boolean hasBaseBudget) {
            this(_io, null, null, isNonbase, hasBaseBudget);
        }

        public NodeRecord(KaitaiStream _io, LmoreDataShard.SubrecordSlice _parent, boolean isNonbase, boolean hasBaseBudget) {
            this(_io, _parent, null, isNonbase, hasBaseBudget);
        }

        public NodeRecord(KaitaiStream _io, LmoreDataShard.SubrecordSlice _parent, LmoreDataShard _root, boolean isNonbase, boolean hasBaseBudget) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.isNonbase = isNonbase;
            this.hasBaseBudget = hasBaseBudget;
        }
        public void _read() {
            if (!(isNonbase())) {
                this._raw_baseHdr = this._io.readBytes(3);
                KaitaiStream _io__raw_baseHdr = new ByteBufferKaitaiStream(this._raw_baseHdr);
                this.baseHdr = new BaseNodeHdr(_io__raw_baseHdr, this, _root);
                this.baseHdr._read();
            }
            if (isNonbase()) {
                this._raw_nonbaseHdr = this._io.readBytes(4);
                KaitaiStream _io__raw_nonbaseHdr = new ByteBufferKaitaiStream(this._raw_nonbaseHdr);
                this.nonbaseHdr = new NonbaseNodeHdr(_io__raw_nonbaseHdr, this, _root);
                this.nonbaseHdr._read();
            }
            this.edgeRefs = new ArrayList<EdgeRef>();
            for (int i = 0; i < totalEdges(); i++) {
                EdgeRef _t_edgeRefs = new EdgeRef(this._io, this, _root, isNonbase());
                try {
                    _t_edgeRefs._read();
                } finally {
                    this.edgeRefs.add(_t_edgeRefs);
                }
            }
            this.prefixByte = this._io.readU1();
            if (budgetByteLen() > 0) {
                this._raw_budgetBytes = this._io.readBytes(budgetByteLen());
                KaitaiStream _io__raw_budgetBytes = new ByteBufferKaitaiStream(this._raw_budgetBytes);
                this.budgetBytes = new DistanceBudget(_io__raw_budgetBytes, this, _root);
                this.budgetBytes._read();
            }
            if (isNonbase()) {
                this.nonbaseCoordX = new Bigend128U(this._io);
                this.nonbaseCoordX._read();
            }
            if (isNonbase()) {
                this.nonbaseCoordY = new Bigend128U(this._io);
                this.nonbaseCoordY._read();
            }
            this._raw_ownedBodies = new ArrayList<byte[]>();
            this.ownedBodies = new ArrayList<OwnedEdgeBody>();
            for (int i = 0; i < totalEdges(); i++) {
                this._raw_ownedBodies.add(this._io.readBytes(edgeRefs().get(((Number) (i)).intValue()).actualBodyLen()));
                KaitaiStream _io__raw_ownedBodies = new ByteBufferKaitaiStream(this._raw_ownedBodies.get(i));
                OwnedEdgeBody _t_ownedBodies = new OwnedEdgeBody(_io__raw_ownedBodies, this, _root, isNonbase());
                try {
                    _t_ownedBodies._read();
                } finally {
                    this.ownedBodies.add(_t_ownedBodies);
                }
            }
            if (hasFirstGroupSpan()) {
                this.firstGroupSpan = new Bigend128U(this._io);
                this.firstGroupSpan._read();
            }
            this.incidentRefs = new ArrayList<IncidentRef>();
            for (int i = 0; i < incidentRefCount(); i++) {
                IncidentRef _t_incidentRefs = new IncidentRef(this._io, this, _root, isNonbase());
                try {
                    _t_incidentRefs._read();
                } finally {
                    this.incidentRefs.add(_t_incidentRefs);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (!(isNonbase())) {
                this.baseHdr._fetchInstances();
            }
            if (isNonbase()) {
                this.nonbaseHdr._fetchInstances();
            }
            for (int i = 0; i < this.edgeRefs.size(); i++) {
                this.edgeRefs.get(((Number) (i)).intValue())._fetchInstances();
            }
            if (budgetByteLen() > 0) {
                this.budgetBytes._fetchInstances();
            }
            if (isNonbase()) {
                this.nonbaseCoordX._fetchInstances();
            }
            if (isNonbase()) {
                this.nonbaseCoordY._fetchInstances();
            }
            for (int i = 0; i < this.ownedBodies.size(); i++) {
                this.ownedBodies.get(((Number) (i)).intValue())._fetchInstances();
            }
            if (hasFirstGroupSpan()) {
                this.firstGroupSpan._fetchInstances();
            }
            for (int i = 0; i < this.incidentRefs.size(); i++) {
                this.incidentRefs.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (!(isNonbase())) {
                final KaitaiStream _io__raw_baseHdr = new ByteBufferKaitaiStream(3);
                this._io.addChildStream(_io__raw_baseHdr);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (3));
                    final NodeRecord _this = this;
                    _io__raw_baseHdr.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_baseHdr = _io__raw_baseHdr.toByteArray();
                            if (_this._raw_baseHdr.length != 3)
                                throw new ConsistencyError("raw(base_hdr)", 3, _this._raw_baseHdr.length);
                            parent.writeBytes(_this._raw_baseHdr);
                        }
                    });
                }
                this.baseHdr._write_Seq(_io__raw_baseHdr);
            }
            if (isNonbase()) {
                final KaitaiStream _io__raw_nonbaseHdr = new ByteBufferKaitaiStream(4);
                this._io.addChildStream(_io__raw_nonbaseHdr);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (4));
                    final NodeRecord _this = this;
                    _io__raw_nonbaseHdr.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_nonbaseHdr = _io__raw_nonbaseHdr.toByteArray();
                            if (_this._raw_nonbaseHdr.length != 4)
                                throw new ConsistencyError("raw(nonbase_hdr)", 4, _this._raw_nonbaseHdr.length);
                            parent.writeBytes(_this._raw_nonbaseHdr);
                        }
                    });
                }
                this.nonbaseHdr._write_Seq(_io__raw_nonbaseHdr);
            }
            for (int i = 0; i < this.edgeRefs.size(); i++) {
                this.edgeRefs.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            this._io.writeU1(this.prefixByte);
            if (budgetByteLen() > 0) {
                final KaitaiStream _io__raw_budgetBytes = new ByteBufferKaitaiStream(budgetByteLen());
                this._io.addChildStream(_io__raw_budgetBytes);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (budgetByteLen()));
                    final NodeRecord _this = this;
                    _io__raw_budgetBytes.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_budgetBytes = _io__raw_budgetBytes.toByteArray();
                            if (_this._raw_budgetBytes.length != budgetByteLen())
                                throw new ConsistencyError("raw(budget_bytes)", budgetByteLen(), _this._raw_budgetBytes.length);
                            parent.writeBytes(_this._raw_budgetBytes);
                        }
                    });
                }
                this.budgetBytes._write_Seq(_io__raw_budgetBytes);
            }
            if (isNonbase()) {
                this.nonbaseCoordX._write_Seq(this._io);
            }
            if (isNonbase()) {
                this.nonbaseCoordY._write_Seq(this._io);
            }
            this._raw_ownedBodies = new ArrayList<byte[]>();
            for (int i = 0; i < this.ownedBodies.size(); i++) {
                final KaitaiStream _io__raw_ownedBodies = new ByteBufferKaitaiStream(edgeRefs().get(((Number) (i)).intValue()).actualBodyLen());
                this._io.addChildStream(_io__raw_ownedBodies);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (edgeRefs().get(((Number) (i)).intValue()).actualBodyLen()));
                    final NodeRecord _this = this;
                    final int _i = i;
                    _io__raw_ownedBodies.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_ownedBodies.add(_io__raw_ownedBodies.toByteArray());
                            if (_this._raw_ownedBodies.get(((Number) (_i)).intValue()).length != edgeRefs().get(((Number) (_i)).intValue()).actualBodyLen())
                                throw new ConsistencyError("raw(owned_bodies)", edgeRefs().get(((Number) (_i)).intValue()).actualBodyLen(), _this._raw_ownedBodies.get(((Number) (_i)).intValue()).length);
                            parent.writeBytes(_this._raw_ownedBodies.get(((Number) (_i)).intValue()));
                        }
                    });
                }
                this.ownedBodies.get(((Number) (i)).intValue())._write_Seq(_io__raw_ownedBodies);
            }
            if (hasFirstGroupSpan()) {
                this.firstGroupSpan._write_Seq(this._io);
            }
            for (int i = 0; i < this.incidentRefs.size(); i++) {
                this.incidentRefs.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (!(isNonbase())) {
                if (!Objects.equals(this.baseHdr._root(), _root()))
                    throw new ConsistencyError("base_hdr", _root(), this.baseHdr._root());
                if (!Objects.equals(this.baseHdr._parent(), this))
                    throw new ConsistencyError("base_hdr", this, this.baseHdr._parent());
            }
            if (isNonbase()) {
                if (!Objects.equals(this.nonbaseHdr._root(), _root()))
                    throw new ConsistencyError("nonbase_hdr", _root(), this.nonbaseHdr._root());
                if (!Objects.equals(this.nonbaseHdr._parent(), this))
                    throw new ConsistencyError("nonbase_hdr", this, this.nonbaseHdr._parent());
            }
            if (this.edgeRefs.size() != totalEdges())
                throw new ConsistencyError("edge_refs", totalEdges(), this.edgeRefs.size());
            for (int i = 0; i < this.edgeRefs.size(); i++) {
                if (!Objects.equals(this.edgeRefs.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("edge_refs", _root(), this.edgeRefs.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.edgeRefs.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("edge_refs", this, this.edgeRefs.get(((Number) (i)).intValue())._parent());
                if (this.edgeRefs.get(((Number) (i)).intValue()).isNonbase() != isNonbase())
                    throw new ConsistencyError("edge_refs", isNonbase(), this.edgeRefs.get(((Number) (i)).intValue()).isNonbase());
            }
            if (budgetByteLen() > 0) {
                if (!Objects.equals(this.budgetBytes._root(), _root()))
                    throw new ConsistencyError("budget_bytes", _root(), this.budgetBytes._root());
                if (!Objects.equals(this.budgetBytes._parent(), this))
                    throw new ConsistencyError("budget_bytes", this, this.budgetBytes._parent());
            }
            if (isNonbase()) {
            }
            if (isNonbase()) {
            }
            if (this.ownedBodies.size() != totalEdges())
                throw new ConsistencyError("owned_bodies", totalEdges(), this.ownedBodies.size());
            for (int i = 0; i < this.ownedBodies.size(); i++) {
                if (!Objects.equals(this.ownedBodies.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("owned_bodies", _root(), this.ownedBodies.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.ownedBodies.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("owned_bodies", this, this.ownedBodies.get(((Number) (i)).intValue())._parent());
                if (this.ownedBodies.get(((Number) (i)).intValue()).isNonbase() != isNonbase())
                    throw new ConsistencyError("owned_bodies", isNonbase(), this.ownedBodies.get(((Number) (i)).intValue()).isNonbase());
            }
            if (hasFirstGroupSpan()) {
            }
            if (this.incidentRefs.size() != incidentRefCount())
                throw new ConsistencyError("incident_refs", incidentRefCount(), this.incidentRefs.size());
            for (int i = 0; i < this.incidentRefs.size(); i++) {
                if (!Objects.equals(this.incidentRefs.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("incident_refs", _root(), this.incidentRefs.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.incidentRefs.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("incident_refs", this, this.incidentRefs.get(((Number) (i)).intValue())._parent());
                if (this.incidentRefs.get(((Number) (i)).intValue()).isNonbase() != isNonbase())
                    throw new ConsistencyError("incident_refs", isNonbase(), this.incidentRefs.get(((Number) (i)).intValue()).isNonbase());
            }
            _dirty = false;
        }
        private Integer budgetByteLen;
        public Integer budgetByteLen() {
            if (this.budgetByteLen != null)
                return this.budgetByteLen;
            this.budgetByteLen = ((Number) ((isNonbase() ? ((Number) (prefixByte() & 63)).intValue() : ((Number) (prefixByte() & 15)).intValue()))).intValue();
            return this.budgetByteLen;
        }
        public void _invalidateBudgetByteLen() { this.budgetByteLen = null; }
        private Boolean flagBit6;

        /**
         * Node class flag at param_4[6] in 0x103a9778 (read by 0x103a9b90).
         */
        public Boolean flagBit6() {
            if (this.flagBit6 != null)
                return this.flagBit6;
            this.flagBit6 = (isNonbase() ? nonbaseHdr().flagBit6() : (prefixByte() & 128) != 0);
            return this.flagBit6;
        }
        public void _invalidateFlagBit6() { this.flagBit6 = null; }
        private Boolean flagBit7;

        /**
         * Node class flag at param_4[7] in 0x103a9778 (read by 0x103a9c30).
         */
        public Boolean flagBit7() {
            if (this.flagBit7 != null)
                return this.flagBit7;
            this.flagBit7 = (isNonbase() ? nonbaseHdr().flagBit7() : (prefixByte() & 64) != 0);
            return this.flagBit7;
        }
        public void _invalidateFlagBit7() { this.flagBit7 = null; }
        private Boolean hasFirstGroupSpan;
        public Boolean hasFirstGroupSpan() {
            if (this.hasFirstGroupSpan != null)
                return this.hasFirstGroupSpan;
            this.hasFirstGroupSpan = (isNonbase() ?  ((nonbaseHdr().outgoingRefCount() > 0) && (nonbaseHdr().incomingRefCount() > 0))  : false);
            return this.hasFirstGroupSpan;
        }
        public void _invalidateHasFirstGroupSpan() { this.hasFirstGroupSpan = null; }
        private Integer incidentRefCount;
        public Integer incidentRefCount() {
            if (this.incidentRefCount != null)
                return this.incidentRefCount;
            this.incidentRefCount = ((Number) ((isNonbase() ? ((Number) (nonbaseHdr().physicalRefCount())).intValue() : ((Number) (baseHdr().physicalRefCount())).intValue()))).intValue();
            return this.incidentRefCount;
        }
        public void _invalidateIncidentRefCount() { this.incidentRefCount = null; }
        private Integer ownedEdges;
        public Integer ownedEdges() {
            if (this.ownedEdges != null)
                return this.ownedEdges;
            this.ownedEdges = ((Number) ((isNonbase() ? ((Number) (nonbaseHdr().ownedEdges())).intValue() : ((Number) (baseHdr().ownedEdges())).intValue()))).intValue();
            return this.ownedEdges;
        }
        public void _invalidateOwnedEdges() { this.ownedEdges = null; }
        private Boolean prefixFlagA;

        /**
         * Node flag at param_4[9] in 0x103a9778.
         */
        public Boolean prefixFlagA() {
            if (this.prefixFlagA != null)
                return this.prefixFlagA;
            this.prefixFlagA = (isNonbase() ? (prefixByte() & 128) != 0 : (prefixByte() & 32) != 0);
            return this.prefixFlagA;
        }
        public void _invalidatePrefixFlagA() { this.prefixFlagA = null; }
        private Boolean prefixFlagB;

        /**
         * Node flag at param_4[10] in 0x103a9778 (read by 0x103a9be0).
         */
        public Boolean prefixFlagB() {
            if (this.prefixFlagB != null)
                return this.prefixFlagB;
            this.prefixFlagB = (isNonbase() ? (prefixByte() & 64) != 0 : (prefixByte() & 16) != 0);
            return this.prefixFlagB;
        }
        public void _invalidatePrefixFlagB() { this.prefixFlagB = null; }
        private Integer totalEdges;
        public Integer totalEdges() {
            if (this.totalEdges != null)
                return this.totalEdges;
            this.totalEdges = ((Number) ((isNonbase() ? ((Number) (nonbaseHdr().ownedEdges())).intValue() : ((Number) (baseHdr().totalEdges())).intValue()))).intValue();
            return this.totalEdges;
        }
        public void _invalidateTotalEdges() { this.totalEdges = null; }
        private BaseNodeHdr baseHdr;
        private NonbaseNodeHdr nonbaseHdr;
        private List<EdgeRef> edgeRefs;
        private int prefixByte;
        private DistanceBudget budgetBytes;
        private Bigend128U nonbaseCoordX;
        private Bigend128U nonbaseCoordY;
        private List<OwnedEdgeBody> ownedBodies;
        private Bigend128U firstGroupSpan;
        private List<IncidentRef> incidentRefs;
        private boolean isNonbase;
        private boolean hasBaseBudget;
        private LmoreDataShard _root;
        private LmoreDataShard.SubrecordSlice _parent;
        private byte[] _raw_baseHdr;
        private byte[] _raw_nonbaseHdr;
        private byte[] _raw_budgetBytes;
        private List<byte[]> _raw_ownedBodies;
        public BaseNodeHdr baseHdr() { return baseHdr; }
        public void setBaseHdr(BaseNodeHdr _v) { _dirty = true; baseHdr = _v; }
        public NonbaseNodeHdr nonbaseHdr() { return nonbaseHdr; }
        public void setNonbaseHdr(NonbaseNodeHdr _v) { _dirty = true; nonbaseHdr = _v; }
        public List<EdgeRef> edgeRefs() { return edgeRefs; }
        public void setEdgeRefs(List<EdgeRef> _v) { _dirty = true; edgeRefs = _v; }

        /**
         * Base: bits 7/6 = flag_bit6/flag_bit7 (mutually exclusive), bit 5 = prefix_flag_a,
         * bit 4 = prefix_flag_b (0x103a9be0), bits 3..0 = budget_byte_len.
         * Non-base: bit 7 = prefix_flag_a, bit 6 = prefix_flag_b (0x103a9be0),
         * bits 5..0 = budget_byte_len (flag_bit6/flag_bit7 move to nonbase_node_hdr).
         */
        public int prefixByte() { return prefixByte; }
        public void setPrefixByte(int _v) { _dirty = true; prefixByte = _v; }
        public DistanceBudget budgetBytes() { return budgetBytes; }
        public void setBudgetBytes(DistanceBudget _v) { _dirty = true; budgetBytes = _v; }
        public Bigend128U nonbaseCoordX() { return nonbaseCoordX; }
        public void setNonbaseCoordX(Bigend128U _v) { _dirty = true; nonbaseCoordX = _v; }
        public Bigend128U nonbaseCoordY() { return nonbaseCoordY; }
        public void setNonbaseCoordY(Bigend128U _v) { _dirty = true; nonbaseCoordY = _v; }
        public List<OwnedEdgeBody> ownedBodies() { return ownedBodies; }
        public void setOwnedBodies(List<OwnedEdgeBody> _v) { _dirty = true; ownedBodies = _v; }

        /**
         * Byte length of the first (outgoing) non-base incident-reference group when both groups are nonempty.
         */
        public Bigend128U firstGroupSpan() { return firstGroupSpan; }
        public void setFirstGroupSpan(Bigend128U _v) { _dirty = true; firstGroupSpan = _v; }

        /**
         * Incident-edge reference entries after owned edge bodies.
         */
        public List<IncidentRef> incidentRefs() { return incidentRefs; }
        public void setIncidentRefs(List<IncidentRef> _v) { _dirty = true; incidentRefs = _v; }
        public boolean isNonbase() { return isNonbase; }
        public void setIsNonbase(boolean _v) { _dirty = true; isNonbase = _v; }
        public boolean hasBaseBudget() { return hasBaseBudget; }
        public void setHasBaseBudget(boolean _v) { _dirty = true; hasBaseBudget = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.SubrecordSlice _parent() { return _parent; }
        public void set_parent(LmoreDataShard.SubrecordSlice _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_baseHdr() { return _raw_baseHdr; }
        public void set_raw_BaseHdr(byte[] _v) { _dirty = true; _raw_baseHdr = _v; }
        public byte[] _raw_nonbaseHdr() { return _raw_nonbaseHdr; }
        public void set_raw_NonbaseHdr(byte[] _v) { _dirty = true; _raw_nonbaseHdr = _v; }
        public byte[] _raw_budgetBytes() { return _raw_budgetBytes; }
        public void set_raw_BudgetBytes(byte[] _v) { _dirty = true; _raw_budgetBytes = _v; }
        public List<byte[]> _raw_ownedBodies() { return _raw_ownedBodies; }
        public void set_raw_OwnedBodies(List<byte[]> _v) { _dirty = true; _raw_ownedBodies = _v; }
    }

    /**
     * 4-byte non-base node header parsed by 0x103a9778.
     * flag_bit6 (b0 & 0x80 -> param_4[6] / 0x103a9b90) and flag_bit7
     * (b1 & 0x80 -> param_4[7] / 0x103a9c30) are mutually exclusive node class flags.
     */
    public static class NonbaseNodeHdr extends KaitaiStruct.ReadWrite {
        public static NonbaseNodeHdr fromFile(String fileName) throws IOException {
            return new NonbaseNodeHdr(new ByteBufferKaitaiStream(fileName));
        }
        public NonbaseNodeHdr() {
            this(null, null, null);
        }

        public NonbaseNodeHdr(KaitaiStream _io) {
            this(_io, null, null);
        }

        public NonbaseNodeHdr(KaitaiStream _io, LmoreDataShard.NodeRecord _parent) {
            this(_io, _parent, null);
        }

        public NonbaseNodeHdr(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, LmoreDataShard _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            this.b1 = this._io.readU1();
            this.b2 = this._io.readU1();
            this.b3 = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            this._io.writeU1(this.b1);
            this._io.writeU1(this.b2);
            this._io.writeU1(this.b3);
        }

        public void _check() {
            _dirty = false;
        }
        private Boolean flagBit6;
        public Boolean flagBit6() {
            if (this.flagBit6 != null)
                return this.flagBit6;
            this.flagBit6 = (b0() & 128) != 0;
            return this.flagBit6;
        }
        public void _invalidateFlagBit6() { this.flagBit6 = null; }
        private Boolean flagBit7;
        public Boolean flagBit7() {
            if (this.flagBit7 != null)
                return this.flagBit7;
            this.flagBit7 = (b1() & 128) != 0;
            return this.flagBit7;
        }
        public void _invalidateFlagBit7() { this.flagBit7 = null; }
        private Integer group1Edges;
        public Integer group1Edges() {
            if (this.group1Edges != null)
                return this.group1Edges;
            this.group1Edges = ((Number) (((Number) (b0() & 127)).intValue())).intValue();
            return this.group1Edges;
        }
        public void _invalidateGroup1Edges() { this.group1Edges = null; }
        private Integer group2Edges;
        public Integer group2Edges() {
            if (this.group2Edges != null)
                return this.group2Edges;
            this.group2Edges = ((Number) (((Number) (b1() & 127)).intValue())).intValue();
            return this.group2Edges;
        }
        public void _invalidateGroup2Edges() { this.group2Edges = null; }
        private Integer incomingRefCount;
        public Integer incomingRefCount() {
            if (this.incomingRefCount != null)
                return this.incomingRefCount;
            this.incomingRefCount = ((Number) (((Number) ((b1() & 127) - b3())).intValue())).intValue();
            return this.incomingRefCount;
        }
        public void _invalidateIncomingRefCount() { this.incomingRefCount = null; }
        private Integer outgoingRefCount;
        public Integer outgoingRefCount() {
            if (this.outgoingRefCount != null)
                return this.outgoingRefCount;
            this.outgoingRefCount = ((Number) (((Number) ((b0() & 127) - b2())).intValue())).intValue();
            return this.outgoingRefCount;
        }
        public void _invalidateOutgoingRefCount() { this.outgoingRefCount = null; }
        private Integer ownedEdges;

        /**
         * Total owned edge bodies (b2 + b3), verified against A4/A12/F11/K8.
         */
        public Integer ownedEdges() {
            if (this.ownedEdges != null)
                return this.ownedEdges;
            this.ownedEdges = ((Number) (((Number) (b2())).intValue() + ((Number) (b3())).intValue())).intValue();
            return this.ownedEdges;
        }
        public void _invalidateOwnedEdges() { this.ownedEdges = null; }
        private Integer physicalRefCount;
        public Integer physicalRefCount() {
            if (this.physicalRefCount != null)
                return this.physicalRefCount;
            this.physicalRefCount = ((Number) (outgoingRefCount() + incomingRefCount())).intValue();
            return this.physicalRefCount;
        }
        public void _invalidatePhysicalRefCount() { this.physicalRefCount = null; }
        private int b0;
        private int b1;
        private int b2;
        private int b3;
        private LmoreDataShard _root;
        private LmoreDataShard.NodeRecord _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public int b1() { return b1; }
        public void setB1(int _v) { _dirty = true; b1 = _v; }
        public int b2() { return b2; }
        public void setB2(int _v) { _dirty = true; b2 = _v; }
        public int b3() { return b3; }
        public void setB3(int _v) { _dirty = true; b3 = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.NodeRecord _parent() { return _parent; }
        public void set_parent(LmoreDataShard.NodeRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class NonbasePreamble extends KaitaiStruct.ReadWrite {
        public static NonbasePreamble fromFile(String fileName) throws IOException {
            return new NonbasePreamble(new ByteBufferKaitaiStream(fileName));
        }
        public NonbasePreamble() {
            this(null, null, null);
        }

        public NonbasePreamble(KaitaiStream _io) {
            this(_io, null, null);
        }

        public NonbasePreamble(KaitaiStream _io, LmoreDataShard _parent) {
            this(_io, _parent, null);
        }

        public NonbasePreamble(KaitaiStream _io, LmoreDataShard _parent, LmoreDataShard _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.shortcutBaseOffset = this._io.readU4le();
            this.weightStartEntry = new Bigend128U(this._io);
            this.weightStartEntry._read();
            this.weightEntryCount = new Bigend128U(this._io);
            this.weightEntryCount._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.weightStartEntry._fetchInstances();
            this.weightEntryCount._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.shortcutBaseOffset);
            this.weightStartEntry._write_Seq(this._io);
            this.weightEntryCount._write_Seq(this._io);
        }

        public void _check() {
            _dirty = false;
        }
        private long shortcutBaseOffset;
        private Bigend128U weightStartEntry;
        private Bigend128U weightEntryCount;
        private LmoreDataShard _root;
        private LmoreDataShard _parent;
        public long shortcutBaseOffset() { return shortcutBaseOffset; }
        public void setShortcutBaseOffset(long _v) { _dirty = true; shortcutBaseOffset = _v; }
        public Bigend128U weightStartEntry() { return weightStartEntry; }
        public void setWeightStartEntry(Bigend128U _v) { _dirty = true; weightStartEntry = _v; }
        public Bigend128U weightEntryCount() { return weightEntryCount; }
        public void setWeightEntryCount(Bigend128U _v) { _dirty = true; weightEntryCount = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard _parent() { return _parent; }
        public void set_parent(LmoreDataShard _v) { _dirty = true; _parent = _v; }
    }
    public static class OffsetCell extends KaitaiStruct.ReadWrite {
        public OffsetCell(int width) {
            this(null, null, null, width);
        }

        public OffsetCell(KaitaiStream _io, int width) {
            this(_io, null, null, width);
        }

        public OffsetCell(KaitaiStream _io, LmoreDataShard _parent, int width) {
            this(_io, _parent, null, width);
        }

        public OffsetCell(KaitaiStream _io, LmoreDataShard _parent, LmoreDataShard _root, int width) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.width = width;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            if (width() >= 2) {
                this.b1 = this._io.readU1();
            }
            if (width() >= 3) {
                this.b2 = this._io.readU1();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (width() >= 2) {
            }
            if (width() >= 3) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            if (width() >= 2) {
                this._io.writeU1(this.b1);
            }
            if (width() >= 3) {
                this._io.writeU1(this.b2);
            }
        }

        public void _check() {
            if (width() >= 2) {
            }
            if (width() >= 3) {
            }
            _dirty = false;
        }
        private Long b1Term;
        public Long b1Term() {
            if (this.b1Term != null)
                return this.b1Term;
            this.b1Term = ((Number) ((width() >= 2 ? ((Number) (b1())).longValue() : ((long) 0)))).longValue();
            return this.b1Term;
        }
        public void _invalidateB1Term() { this.b1Term = null; }
        private Long b2Term;
        public Long b2Term() {
            if (this.b2Term != null)
                return this.b2Term;
            this.b2Term = ((Number) ((width() >= 3 ? ((Number) (b2())).longValue() : ((long) 0)))).longValue();
            return this.b2Term;
        }
        public void _invalidateB2Term() { this.b2Term = null; }
        private Integer value;
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) ((((Number) (b0())).longValue() + b1Term() * ((long) 256)) + b2Term() * ((long) 65536))).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private int b0;
        private Integer b1;
        private Integer b2;
        private int width;
        private LmoreDataShard _root;
        private LmoreDataShard _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public Integer b1() { return b1; }
        public void setB1(Integer _v) { _dirty = true; b1 = _v; }
        public Integer b2() { return b2; }
        public void setB2(Integer _v) { _dirty = true; b2 = _v; }
        public int width() { return width; }
        public void setWidth(int _v) { _dirty = true; width = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard _parent() { return _parent; }
        public void set_parent(LmoreDataShard _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Owned compressed (bit 7 of prefix0 set) or uncompressed road body prefix.
     * huffman_and_tail_raw holds a canonical Huffman attribute token (tables.binary
     * table 4 when is_compressed, table 3 when uncompressed), cost/length/attribute
     * fields, optional length_ext (bigend128_u when signed(raw_length) > 9999 and
     * either is_compressed or not is_nonbase per 0x103aec04/0x103af4dc), and
     * optional tail/copy commands (0x103af688).
     */
    public static class OwnedEdgeBody extends KaitaiStruct.ReadWrite {
        public OwnedEdgeBody(boolean isNonbase) {
            this(null, null, null, isNonbase);
        }

        public OwnedEdgeBody(KaitaiStream _io, boolean isNonbase) {
            this(_io, null, null, isNonbase);
        }

        public OwnedEdgeBody(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, boolean isNonbase) {
            this(_io, _parent, null, isNonbase);
        }

        public OwnedEdgeBody(KaitaiStream _io, LmoreDataShard.NodeRecord _parent, LmoreDataShard _root, boolean isNonbase) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.isNonbase = isNonbase;
        }
        public void _read() {
            this.prefix0 = this._io.readU1();
            this.prefix1 = this._io.readU1();
            this.prefix2 = this._io.readU1();
            if (hasRecordDelta()) {
                this.recordDelta = new Bigend128S(this._io);
                this.recordDelta._read();
            }
            this.huffmanAndTailRaw = this._io.readBytesFull();
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasRecordDelta()) {
                this.recordDelta._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.prefix0);
            this._io.writeU1(this.prefix1);
            this._io.writeU1(this.prefix2);
            if (hasRecordDelta()) {
                this.recordDelta._write_Seq(this._io);
            }
            this._io.writeBytes(this.huffmanAndTailRaw);
            if (!(this._io.isEof()))
                throw new ConsistencyError("huffman_and_tail_raw", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (hasRecordDelta()) {
            }
            _dirty = false;
        }
        private Boolean hasRecordDelta;
        public Boolean hasRecordDelta() {
            if (this.hasRecordDelta != null)
                return this.hasRecordDelta;
            this.hasRecordDelta = (prefix1() & 128) != 0;
            return this.hasRecordDelta;
        }
        public void _invalidateHasRecordDelta() { this.hasRecordDelta = null; }
        private Boolean isCompressed;
        public Boolean isCompressed() {
            if (this.isCompressed != null)
                return this.isCompressed;
            this.isCompressed = (prefix0() & 128) != 0;
            return this.isCompressed;
        }
        public void _invalidateIsCompressed() { this.isCompressed = null; }
        private Integer oppBearing;
        public Integer oppBearing() {
            if (this.oppBearing != null)
                return this.oppBearing;
            this.oppBearing = ((Number) (prefix1() & 127)).intValue();
            return this.oppBearing;
        }
        public void _invalidateOppBearing() { this.oppBearing = null; }
        private Integer ownerBearing;
        public Integer ownerBearing() {
            if (this.ownerBearing != null)
                return this.ownerBearing;
            this.ownerBearing = ((Number) (prefix0() & 127)).intValue();
            return this.ownerBearing;
        }
        public void _invalidateOwnerBearing() { this.ownerBearing = null; }
        private int prefix0;
        private int prefix1;
        private int prefix2;
        private Bigend128S recordDelta;
        private byte[] huffmanAndTailRaw;
        private boolean isNonbase;
        private LmoreDataShard _root;
        private LmoreDataShard.NodeRecord _parent;
        public int prefix0() { return prefix0; }
        public void setPrefix0(int _v) { _dirty = true; prefix0 = _v; }
        public int prefix1() { return prefix1; }
        public void setPrefix1(int _v) { _dirty = true; prefix1 = _v; }
        public int prefix2() { return prefix2; }
        public void setPrefix2(int _v) { _dirty = true; prefix2 = _v; }
        public Bigend128S recordDelta() { return recordDelta; }
        public void setRecordDelta(Bigend128S _v) { _dirty = true; recordDelta = _v; }
        public byte[] huffmanAndTailRaw() { return huffmanAndTailRaw; }
        public void setHuffmanAndTailRaw(byte[] _v) { _dirty = true; huffmanAndTailRaw = _v; }
        public boolean isNonbase() { return isNonbase; }
        public void setIsNonbase(boolean _v) { _dirty = true; isNonbase = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard.NodeRecord _parent() { return _parent; }
        public void set_parent(LmoreDataShard.NodeRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class SubrecordSlice extends KaitaiStruct.ReadWrite {
        public SubrecordSlice(int idx) {
            this(null, null, null, idx);
        }

        public SubrecordSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public SubrecordSlice(KaitaiStream _io, LmoreDataShard _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public SubrecordSlice(KaitaiStream _io, LmoreDataShard _parent, LmoreDataShard _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            node();
            if (this.node != null) {
                this.node._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteNode = _enabledNode;
        }

        public void _check() {
            if (_enabledNode) {
                if (!Objects.equals(this.node._root(), _root()))
                    throw new ConsistencyError("node", _root(), this.node._root());
                if (!Objects.equals(this.node._parent(), this))
                    throw new ConsistencyError("node", this, this.node._parent());
                if (this.node.isNonbase() != _root().isNonbase())
                    throw new ConsistencyError("node", _root().isNonbase(), this.node.isNonbase());
                if (this.node.hasBaseBudget() != idx() < ((Number) (_root().cutoffFlag())).intValue())
                    throw new ConsistencyError("node", idx() < ((Number) (_root().cutoffFlag())).intValue(), this.node.hasBaseBudget());
            }
            _dirty = false;
        }
        private Integer lenData;
        public Integer lenData() {
            if (this.lenData != null)
                return this.lenData;
            this.lenData = ((Number) ((((Number) (_parent().tableEnd())).longValue() + ((Number) (_parent().offsetCells().get(((Number) (idx())).intValue()).value())).longValue()) - ((Number) (startOff())).longValue())).intValue();
            return this.lenData;
        }
        public void _invalidateLenData() { this.lenData = null; }
        private NodeRecord node;
        private boolean _shouldWriteNode = false;
        private boolean _enabledNode = true;
        public NodeRecord node() {
            if (_shouldWriteNode)
                _writeNode();
            if (this.node != null)
                return this.node;
            if (!_enabledNode)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_node = io.readBytes(lenData());
            KaitaiStream _io__raw_node = new ByteBufferKaitaiStream(this._raw_node);
            this.node = new NodeRecord(_io__raw_node, this, _root, _root().isNonbase(), idx() < ((Number) (_root().cutoffFlag())).intValue());
            this.node._read();
            io.seek(_pos);
            return this.node;
        }
        public void setNode(NodeRecord _v) { _dirty = true; node = _v; }
        public void setNode_Enabled(boolean _v) { _dirty = true; _enabledNode = _v; }

        private void _writeNode() {
            _shouldWriteNode = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_node = new ByteBufferKaitaiStream(lenData());
            io.addChildStream(_io__raw_node);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (lenData()));
                final SubrecordSlice _this = this;
                _io__raw_node.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_node = _io__raw_node.toByteArray();
                        if (_this._raw_node.length != lenData())
                            throw new ConsistencyError("raw(node)", lenData(), _this._raw_node.length);
                        parent.writeBytes(_this._raw_node);
                    }
                });
            }
            this.node._write_Seq(_io__raw_node);
            io.seek(_pos);
        }
        private Integer startOff;
        public Integer startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((Number) (_parent().tableEnd())).longValue() + (idx() == 0 ? ((long) 0) : ((Number) (_parent().offsetCells().get(((Number) (idx() - 1)).intValue()).value())).longValue()))).intValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private LmoreDataShard _root;
        private LmoreDataShard _parent;
        private byte[] _raw_node;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public LmoreDataShard _root() { return _root; }
        public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
        public LmoreDataShard _parent() { return _parent; }
        public void set_parent(LmoreDataShard _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_node() { return _raw_node; }
        public void set_raw_Node(byte[] _v) { _dirty = true; _raw_node = _v; }
    }
    private Integer count;
    public Integer count() {
        if (this.count != null)
            return this.count;
        this.count = ((Number) ((rawCount() == 0 ? ((int) 256) : ((Number) (rawCount())).intValue()))).intValue();
        return this.count;
    }
    public void _invalidateCount() { this.count = null; }
    private Integer countA;
    public Integer countA() {
        if (this.countA != null)
            return this.countA;
        this.countA = ((Number) (((Number) (rawCountA())).intValue())).intValue();
        return this.countA;
    }
    public void _invalidateCountA() { this.countA = null; }
    private Integer countB;
    public Integer countB() {
        if (this.countB != null)
            return this.countB;
        this.countB = ((Number) (( ((((Number) (count())).intValue() == ((int) 256)) && (rawCountA() == 0) && (rawCountB() == 0))  ? ((int) 256) : ((Number) (rawCountB())).intValue()))).intValue();
        return this.countB;
    }
    public void _invalidateCountB() { this.countB = null; }
    private Integer countC;
    public Integer countC() {
        if (this.countC != null)
            return this.countC;
        this.countC = ((Number) ((((Number) (count())).longValue() - ((Number) (countA())).longValue()) - ((Number) (countB())).longValue())).intValue();
        return this.countC;
    }
    public void _invalidateCountC() { this.countC = null; }
    private List<SubrecordSlice> subrecords;
    private boolean _shouldWriteSubrecords = false;
    private boolean _enabledSubrecords = true;
    public List<SubrecordSlice> subrecords() {
        if (_shouldWriteSubrecords)
            _writeSubrecords();
        if (this.subrecords != null)
            return this.subrecords;
        if (!_enabledSubrecords)
            return null;
        this.subrecords = new ArrayList<SubrecordSlice>();
        for (int i = 0; i < count(); i++) {
            SubrecordSlice _t_subrecords = new SubrecordSlice(this._io, this, _root, ((Number) (i)).intValue());
            try {
                _t_subrecords._read();
            } finally {
                this.subrecords.add(_t_subrecords);
            }
        }
        return this.subrecords;
    }
    public void setSubrecords(List<SubrecordSlice> _v) { _dirty = true; subrecords = _v; }
    public void setSubrecords_Enabled(boolean _v) { _dirty = true; _enabledSubrecords = _v; }

    private void _writeSubrecords() {
        _shouldWriteSubrecords = false;
        for (int i = 0; i < this.subrecords.size(); i++) {
            this.subrecords.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }
    private Integer tableEnd;
    public Integer tableEnd() {
        if (this.tableEnd != null)
            return this.tableEnd;
        this.tableEnd = ((Number) (_io().pos())).intValue();
        return this.tableEnd;
    }
    public void _invalidateTableEnd() { this.tableEnd = null; }
    private NonbasePreamble preamble;
    private int rawCount;
    private int rawCountA;
    private int rawCountB;
    private int cutoffFlag;
    private List<OffsetCell> offsetCells;
    private boolean isNonbase;
    private LmoreDataShard _root;
    private KaitaiStruct.ReadWrite _parent;
    public NonbasePreamble preamble() { return preamble; }
    public void setPreamble(NonbasePreamble _v) { _dirty = true; preamble = _v; }
    public int rawCount() { return rawCount; }
    public void setRawCount(int _v) { _dirty = true; rawCount = _v; }
    public int rawCountA() { return rawCountA; }
    public void setRawCountA(int _v) { _dirty = true; rawCountA = _v; }
    public int rawCountB() { return rawCountB; }
    public void setRawCountB(int _v) { _dirty = true; rawCountB = _v; }

    /**
     * Byte-3 routing selector cutoff (selectors < cutoff_flag include level-up budget).
     */
    public int cutoffFlag() { return cutoffFlag; }
    public void setCutoffFlag(int _v) { _dirty = true; cutoffFlag = _v; }
    public List<OffsetCell> offsetCells() { return offsetCells; }
    public void setOffsetCells(List<OffsetCell> _v) { _dirty = true; offsetCells = _v; }

    /**
     * True for data.binary1..12 (family != 0); false for data.binary0 (family == 0).
     */
    public boolean isNonbase() { return isNonbase; }
    public void setIsNonbase(boolean _v) { _dirty = true; isNonbase = _v; }
    public LmoreDataShard _root() { return _root; }
    public void set_root(LmoreDataShard _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
