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
 * Geometry extent stored in lmore_data/shapes_points.binary and addressed by
 * (shapes_offset, shapes_length) in second_index.binary.
 * An extent begins with a reference-point pool (ShapePoint_DecodeReferencePointPool,
 * 0x103c2be8; MyEarly 0x10336b00) followed immediately by edge geometry chunks
 * (sub_103c2dfc + ShapePoint_DecodeChunkPoints 0x103c242c; MyEarly 0x10336f20 +
 * 0x10336340). Because bit-3 chunk bodies take a 1-byte pool_index only when the
 * resolved chunk key has nonzero tag nibble in second_index.binary, individual
 * chunks are modeled via the parameterized chunk(tag_nonzero) subtype.
 * Note: MyEarly (0x10336340 / 0x10336790) has a historical quirk storing bit 7
 * at chunk+0x50 and reading trailing_index only when (bit7 != 0 and bit3 == 0);
 * all 4 golden cards (A4, A12, F11, K8) follow MyGlobal (bit3 == 0 always reads
 * trailing_index).
 */
public class LmoreShapesPoints extends KaitaiStruct.ReadWrite {
    public static LmoreShapesPoints fromFile(String fileName) throws IOException {
        return new LmoreShapesPoints(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreShapesPoints() {
        this(null, null, null);
    }

    public LmoreShapesPoints(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreShapesPoints(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreShapesPoints(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesPoints _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.pool = new RefPointPool(this._io, this, _root);
        this.pool._read();
        this.chunksRaw = this._io.readBytesFull();
        _dirty = false;
    }

    public void _fetchInstances() {
        this.pool._fetchInstances();
    }

    public void _write_Seq() {
        _assertNotDirty();
        this.pool._write_Seq(this._io);
        this._io.writeBytes(this.chunksRaw);
        if (!(this._io.isEof()))
            throw new ConsistencyError("chunks_raw", 0, this._io.size() - this._io.pos());
    }

    public void _check() {
        if (!Objects.equals(this.pool._root(), _root()))
            throw new ConsistencyError("pool", _root(), this.pool._root());
        if (!Objects.equals(this.pool._parent(), this))
            throw new ConsistencyError("pool", this, this.pool._parent());
        _dirty = false;
    }
    public static class Chunk extends KaitaiStruct.ReadWrite {
        public Chunk(boolean tagNonzero) {
            this(null, null, null, tagNonzero);
        }

        public Chunk(KaitaiStream _io, boolean tagNonzero) {
            this(_io, null, null, tagNonzero);
        }

        public Chunk(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, boolean tagNonzero) {
            this(_io, _parent, null, tagNonzero);
        }

        public Chunk(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesPoints _root, boolean tagNonzero) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.tagNonzero = tagNonzero;
        }
        public void _read() {
            this.header = new ChunkHeader(this._io, this, _root);
            this.header._read();
            this.body = new ChunkBody(this._io, this, _root, header().typeByte(), tagNonzero());
            this.body._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.header._fetchInstances();
            this.body._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.header._write_Seq(this._io);
            this.body._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.header._root(), _root()))
                throw new ConsistencyError("header", _root(), this.header._root());
            if (!Objects.equals(this.header._parent(), this))
                throw new ConsistencyError("header", this, this.header._parent());
            if (!Objects.equals(this.body._root(), _root()))
                throw new ConsistencyError("body", _root(), this.body._root());
            if (!Objects.equals(this.body._parent(), this))
                throw new ConsistencyError("body", this, this.body._parent());
            if (this.body.typeByte() != header().typeByte())
                throw new ConsistencyError("body", header().typeByte(), this.body.typeByte());
            if (this.body.tagNonzero() != tagNonzero())
                throw new ConsistencyError("body", tagNonzero(), this.body.tagNonzero());
            _dirty = false;
        }
        private ChunkHeader header;
        private ChunkBody body;
        private boolean tagNonzero;
        private LmoreShapesPoints _root;
        private KaitaiStruct.ReadWrite _parent;
        public ChunkHeader header() { return header; }
        public void setHeader(ChunkHeader _v) { _dirty = true; header = _v; }
        public ChunkBody body() { return body; }
        public void setBody(ChunkBody _v) { _dirty = true; body = _v; }

        /**
         * True when the resolved key's second_index record has tag_nibble != 0.
         */
        public boolean tagNonzero() { return tagNonzero; }
        public void setTagNonzero(boolean _v) { _dirty = true; tagNonzero = _v; }
        public LmoreShapesPoints _root() { return _root; }
        public void set_root(LmoreShapesPoints _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Per-chunk body decoded by ShapePoint_DecodeChunkPoints (MyGlobal 0x103c242c).
     * All 8 bits of type_byte are resolved:
     *   - bits 0..1 (low2): terminal point mode. 0 = inline key_delta + key
     *     (raw_points_s32 - 1 delta_points); 1/2/3 = pool-terminated endpoint
     *     (raw_points_s32 - 2 delta_points + 1-byte continuation selecting
     *     2->vec1[idx], 1->vec2[idx], 3->vec2[idx+256]).
     *   - bit 2 (has_point_count): 1 = read bigend128_u point_count so
     *     raw_points_s32 = int32(point_count) + 2 (signed 32-bit wrap clamps
     *     delta_pair_count to 0); 0 = implicit raw_points_s32 = 2.
     *   - bit 3 (is_pool_first_pt): 0 = read leading_delta, corner_index, and
     *     trailing_index; 1 = omit them and start from pool (vec1[header.extra]
     *     when not tag_nonzero, or vec2[pool_index + (pool_index_extend ? 256 : 0)]
     *     when tag_nonzero).
     *   - bits 4..5 (corner_selector): 2-bit selector passed to 0x103bc5e0 when
     *     bit 3 == 0 to resolve the extent corner anchor.
     *   - bit 6 (pool_index_extend): adds +256 to body pool_index on vec2 when
     *     is_pool_first_pt and tag_nonzero.
     *   - bit 7 (is_shared_multi_road): stored at [chunk,#0x51] (0x103c2448) and
     *     dispatched by 0x103ad9e0: 0 = single-road chunk (0x103ad42c), 1 = shared
     *     multi-road boundary split via 0x103c1fc4 + 0x103ad5b4 using trailing_index.
     */
    public static class ChunkBody extends KaitaiStruct.ReadWrite {
        public ChunkBody(int typeByte, boolean tagNonzero) {
            this(null, null, null, typeByte, tagNonzero);
        }

        public ChunkBody(KaitaiStream _io, int typeByte, boolean tagNonzero) {
            this(_io, null, null, typeByte, tagNonzero);
        }

        public ChunkBody(KaitaiStream _io, LmoreShapesPoints.Chunk _parent, int typeByte, boolean tagNonzero) {
            this(_io, _parent, null, typeByte, tagNonzero);
        }

        public ChunkBody(KaitaiStream _io, LmoreShapesPoints.Chunk _parent, LmoreShapesPoints _root, int typeByte, boolean tagNonzero) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.typeByte = typeByte;
            this.tagNonzero = tagNonzero;
        }
        public void _read() {
            if (!(isPoolFirstPt())) {
                this.leadingDelta = new Bigend128S(this._io);
                this.leadingDelta._read();
            }
            if (low2() == 0) {
                this.keyDelta = new Bigend128S(this._io);
                this.keyDelta._read();
            }
            if (low2() == 0) {
                this.key = new Bigend128U(this._io);
                this.key._read();
            }
            if (!(isPoolFirstPt())) {
                this.cornerIndex = new Bigend128U(this._io);
                this.cornerIndex._read();
            }
            if ( ((isPoolFirstPt()) && (tagNonzero())) ) {
                this.poolIndex = this._io.readU1();
            }
            if (hasPointCount()) {
                this.pointCount = new Bigend128U(this._io);
                this.pointCount._read();
            }
            this.points = new ArrayList<DeltaPoint>();
            for (int i = 0; i < deltaPairCount(); i++) {
                DeltaPoint _t_points = new DeltaPoint(this._io, this, _root);
                try {
                    _t_points._read();
                } finally {
                    this.points.add(_t_points);
                }
            }
            if (low2() != 0) {
                this.continuation = this._io.readU1();
            }
            if (!(isPoolFirstPt())) {
                this.trailingIndex = new Bigend128U(this._io);
                this.trailingIndex._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (!(isPoolFirstPt())) {
                this.leadingDelta._fetchInstances();
            }
            if (low2() == 0) {
                this.keyDelta._fetchInstances();
            }
            if (low2() == 0) {
                this.key._fetchInstances();
            }
            if (!(isPoolFirstPt())) {
                this.cornerIndex._fetchInstances();
            }
            if ( ((isPoolFirstPt()) && (tagNonzero())) ) {
            }
            if (hasPointCount()) {
                this.pointCount._fetchInstances();
            }
            for (int i = 0; i < this.points.size(); i++) {
                this.points.get(((Number) (i)).intValue())._fetchInstances();
            }
            if (low2() != 0) {
            }
            if (!(isPoolFirstPt())) {
                this.trailingIndex._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (!(isPoolFirstPt())) {
                this.leadingDelta._write_Seq(this._io);
            }
            if (low2() == 0) {
                this.keyDelta._write_Seq(this._io);
            }
            if (low2() == 0) {
                this.key._write_Seq(this._io);
            }
            if (!(isPoolFirstPt())) {
                this.cornerIndex._write_Seq(this._io);
            }
            if ( ((isPoolFirstPt()) && (tagNonzero())) ) {
                this._io.writeU1(this.poolIndex);
            }
            if (hasPointCount()) {
                this.pointCount._write_Seq(this._io);
            }
            for (int i = 0; i < this.points.size(); i++) {
                this.points.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (low2() != 0) {
                this._io.writeU1(this.continuation);
            }
            if (!(isPoolFirstPt())) {
                this.trailingIndex._write_Seq(this._io);
            }
        }

        public void _check() {
            if (!(isPoolFirstPt())) {
            }
            if (low2() == 0) {
            }
            if (low2() == 0) {
            }
            if (!(isPoolFirstPt())) {
            }
            if ( ((isPoolFirstPt()) && (tagNonzero())) ) {
            }
            if (hasPointCount()) {
            }
            if (this.points.size() != deltaPairCount())
                throw new ConsistencyError("points", deltaPairCount(), this.points.size());
            for (int i = 0; i < this.points.size(); i++) {
                if (!Objects.equals(this.points.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("points", _root(), this.points.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.points.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("points", this, this.points.get(((Number) (i)).intValue())._parent());
            }
            if (low2() != 0) {
            }
            if (!(isPoolFirstPt())) {
            }
            _dirty = false;
        }
        private Integer cornerSelector;
        public Integer cornerSelector() {
            if (this.cornerSelector != null)
                return this.cornerSelector;
            this.cornerSelector = ((Number) (typeByte() >> 4 & 3)).intValue();
            return this.cornerSelector;
        }
        public void _invalidateCornerSelector() { this.cornerSelector = null; }
        private Integer deltaPairCount;
        public Integer deltaPairCount() {
            if (this.deltaPairCount != null)
                return this.deltaPairCount;
            this.deltaPairCount = ((Number) ((effectivePoints() - ((int) 1) > ((int) 0) ? ((Number) (effectivePoints() - ((int) 1))).intValue() : ((int) 0)))).intValue();
            return this.deltaPairCount;
        }
        public void _invalidateDeltaPairCount() { this.deltaPairCount = null; }
        private Integer effectivePoints;
        public Integer effectivePoints() {
            if (this.effectivePoints != null)
                return this.effectivePoints;
            this.effectivePoints = ((Number) ((low2() != 0 ? ((Number) (rawPointsS32() - ((int) 1))).intValue() : rawPointsS32()))).intValue();
            return this.effectivePoints;
        }
        public void _invalidateEffectivePoints() { this.effectivePoints = null; }
        private Boolean hasPointCount;
        public Boolean hasPointCount() {
            if (this.hasPointCount != null)
                return this.hasPointCount;
            this.hasPointCount = (typeByte() & 4) != 0;
            return this.hasPointCount;
        }
        public void _invalidateHasPointCount() { this.hasPointCount = null; }
        private Boolean isPoolFirstPt;
        public Boolean isPoolFirstPt() {
            if (this.isPoolFirstPt != null)
                return this.isPoolFirstPt;
            this.isPoolFirstPt = (typeByte() & 8) != 0;
            return this.isPoolFirstPt;
        }
        public void _invalidateIsPoolFirstPt() { this.isPoolFirstPt = null; }
        private Boolean isSharedMultiRoad;

        /**
         * Shared multi-road segment boundary flag at [chunk,#0x51] (0x103c2448 -> 0x103ad9e0).
         */
        public Boolean isSharedMultiRoad() {
            if (this.isSharedMultiRoad != null)
                return this.isSharedMultiRoad;
            this.isSharedMultiRoad = (typeByte() & 128) != 0;
            return this.isSharedMultiRoad;
        }
        public void _invalidateIsSharedMultiRoad() { this.isSharedMultiRoad = null; }
        private Integer low2;
        public Integer low2() {
            if (this.low2 != null)
                return this.low2;
            this.low2 = ((Number) (typeByte() & 3)).intValue();
            return this.low2;
        }
        public void _invalidateLow2() { this.low2 = null; }
        private Boolean poolIndexExtend;
        public Boolean poolIndexExtend() {
            if (this.poolIndexExtend != null)
                return this.poolIndexExtend;
            this.poolIndexExtend = (typeByte() & 64) != 0;
            return this.poolIndexExtend;
        }
        public void _invalidatePoolIndexExtend() { this.poolIndexExtend = null; }
        private Integer rawPointsS32;
        public Integer rawPointsS32() {
            if (this.rawPointsS32 != null)
                return this.rawPointsS32;
            this.rawPointsS32 = ((Number) ((hasPointCount() ? ((pointCount().value() >> 31 & 1) != 0 ? ((Number) ((((pointCount().value() & 2147483647) - 1073741824) - 1073741824) + 2)).intValue() : ((Number) ((pointCount().value() & 2147483647) + 2)).intValue()) : ((int) 2)))).intValue();
            return this.rawPointsS32;
        }
        public void _invalidateRawPointsS32() { this.rawPointsS32 = null; }
        private Bigend128S leadingDelta;
        private Bigend128S keyDelta;
        private Bigend128U key;
        private Bigend128U cornerIndex;
        private Integer poolIndex;
        private Bigend128U pointCount;
        private List<DeltaPoint> points;
        private Integer continuation;
        private Bigend128U trailingIndex;
        private int typeByte;
        private boolean tagNonzero;
        private LmoreShapesPoints _root;
        private LmoreShapesPoints.Chunk _parent;
        public Bigend128S leadingDelta() { return leadingDelta; }
        public void setLeadingDelta(Bigend128S _v) { _dirty = true; leadingDelta = _v; }
        public Bigend128S keyDelta() { return keyDelta; }
        public void setKeyDelta(Bigend128S _v) { _dirty = true; keyDelta = _v; }
        public Bigend128U key() { return key; }
        public void setKey(Bigend128U _v) { _dirty = true; key = _v; }
        public Bigend128U cornerIndex() { return cornerIndex; }
        public void setCornerIndex(Bigend128U _v) { _dirty = true; cornerIndex = _v; }
        public Integer poolIndex() { return poolIndex; }
        public void setPoolIndex(Integer _v) { _dirty = true; poolIndex = _v; }
        public Bigend128U pointCount() { return pointCount; }
        public void setPointCount(Bigend128U _v) { _dirty = true; pointCount = _v; }
        public List<DeltaPoint> points() { return points; }
        public void setPoints(List<DeltaPoint> _v) { _dirty = true; points = _v; }
        public Integer continuation() { return continuation; }
        public void setContinuation(Integer _v) { _dirty = true; continuation = _v; }
        public Bigend128U trailingIndex() { return trailingIndex; }
        public void setTrailingIndex(Bigend128U _v) { _dirty = true; trailingIndex = _v; }
        public int typeByte() { return typeByte; }
        public void setTypeByte(int _v) { _dirty = true; typeByte = _v; }
        public boolean tagNonzero() { return tagNonzero; }
        public void setTagNonzero(boolean _v) { _dirty = true; tagNonzero = _v; }
        public LmoreShapesPoints _root() { return _root; }
        public void set_root(LmoreShapesPoints _v) { _dirty = true; _root = _v; }
        public LmoreShapesPoints.Chunk _parent() { return _parent; }
        public void set_parent(LmoreShapesPoints.Chunk _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Per-chunk framing consumed by sub_103c2dfc (MyEarly 0x10336f20) before
     * ShapePoint_DecodeChunkPoints:
     *   - type_byte: passed as signed byte into chunk_body flags (bits 0..7)
     *   - value_and_delta_flag: bit 7 selects optional delta; bits 6..0 encode
     *     road_ordinal (0x7f escape reads 1-byte signed escaped_value) to group
     *     chunks belonging to the same road in the record
     *   - extra: stored at [sp,#0x4e]; supplies vec1[extra] index when
     *     chunk_body.is_pool_first_pt (bit 3) is set and tag_nonzero is false
     */
    public static class ChunkHeader extends KaitaiStruct.ReadWrite {
        public static ChunkHeader fromFile(String fileName) throws IOException {
            return new ChunkHeader(new ByteBufferKaitaiStream(fileName));
        }
        public ChunkHeader() {
            this(null, null, null);
        }

        public ChunkHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ChunkHeader(KaitaiStream _io, LmoreShapesPoints.Chunk _parent) {
            this(_io, _parent, null);
        }

        public ChunkHeader(KaitaiStream _io, LmoreShapesPoints.Chunk _parent, LmoreShapesPoints _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.typeByte = this._io.readU1();
            this.valueAndDeltaFlag = this._io.readU1();
            if ((valueAndDeltaFlag() & 127) == 127) {
                this.escapedValue = this._io.readU1();
            }
            this.extra = this._io.readU1();
            this.key = new Bigend128U(this._io);
            this.key._read();
            if (hasDelta()) {
                this.delta = new Bigend128S(this._io);
                this.delta._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if ((valueAndDeltaFlag() & 127) == 127) {
            }
            this.key._fetchInstances();
            if (hasDelta()) {
                this.delta._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.typeByte);
            this._io.writeU1(this.valueAndDeltaFlag);
            if ((valueAndDeltaFlag() & 127) == 127) {
                this._io.writeU1(this.escapedValue);
            }
            this._io.writeU1(this.extra);
            this.key._write_Seq(this._io);
            if (hasDelta()) {
                this.delta._write_Seq(this._io);
            }
        }

        public void _check() {
            if ((valueAndDeltaFlag() & 127) == 127) {
            }
            if (hasDelta()) {
            }
            _dirty = false;
        }
        private Boolean hasDelta;
        public Boolean hasDelta() {
            if (this.hasDelta != null)
                return this.hasDelta;
            this.hasDelta = (valueAndDeltaFlag() & 128) != 0;
            return this.hasDelta;
        }
        public void _invalidateHasDelta() { this.hasDelta = null; }
        private Boolean isEscaped;
        public Boolean isEscaped() {
            if (this.isEscaped != null)
                return this.isEscaped;
            this.isEscaped = (valueAndDeltaFlag() & 127) == 127;
            return this.isEscaped;
        }
        public void _invalidateIsEscaped() { this.isEscaped = null; }
        private Integer value;
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) ((isEscaped() ? escapedValue() : valueAndDeltaFlag() & 127))).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private int typeByte;
        private int valueAndDeltaFlag;
        private Integer escapedValue;
        private int extra;
        private Bigend128U key;
        private Bigend128S delta;
        private LmoreShapesPoints _root;
        private LmoreShapesPoints.Chunk _parent;
        public int typeByte() { return typeByte; }
        public void setTypeByte(int _v) { _dirty = true; typeByte = _v; }
        public int valueAndDeltaFlag() { return valueAndDeltaFlag; }
        public void setValueAndDeltaFlag(int _v) { _dirty = true; valueAndDeltaFlag = _v; }
        public Integer escapedValue() { return escapedValue; }
        public void setEscapedValue(Integer _v) { _dirty = true; escapedValue = _v; }
        public int extra() { return extra; }
        public void setExtra(int _v) { _dirty = true; extra = _v; }
        public Bigend128U key() { return key; }
        public void setKey(Bigend128U _v) { _dirty = true; key = _v; }
        public Bigend128S delta() { return delta; }
        public void setDelta(Bigend128S _v) { _dirty = true; delta = _v; }
        public LmoreShapesPoints _root() { return _root; }
        public void set_root(LmoreShapesPoints _v) { _dirty = true; _root = _v; }
        public LmoreShapesPoints.Chunk _parent() { return _parent; }
        public void set_parent(LmoreShapesPoints.Chunk _v) { _dirty = true; _parent = _v; }
    }
    public static class DeltaPoint extends KaitaiStruct.ReadWrite {
        public static DeltaPoint fromFile(String fileName) throws IOException {
            return new DeltaPoint(new ByteBufferKaitaiStream(fileName));
        }
        public DeltaPoint() {
            this(null, null, null);
        }

        public DeltaPoint(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DeltaPoint(KaitaiStream _io, LmoreShapesPoints.ChunkBody _parent) {
            this(_io, _parent, null);
        }

        public DeltaPoint(KaitaiStream _io, LmoreShapesPoints.ChunkBody _parent, LmoreShapesPoints _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.dx = new Bigend128S(this._io);
            this.dx._read();
            this.dy = new Bigend128S(this._io);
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
        private Bigend128S dx;
        private Bigend128S dy;
        private LmoreShapesPoints _root;
        private LmoreShapesPoints.ChunkBody _parent;
        public Bigend128S dx() { return dx; }
        public void setDx(Bigend128S _v) { _dirty = true; dx = _v; }
        public Bigend128S dy() { return dy; }
        public void setDy(Bigend128S _v) { _dirty = true; dy = _v; }
        public LmoreShapesPoints _root() { return _root; }
        public void set_root(LmoreShapesPoints _v) { _dirty = true; _root = _v; }
        public LmoreShapesPoints.ChunkBody _parent() { return _parent; }
        public void set_parent(LmoreShapesPoints.ChunkBody _v) { _dirty = true; _parent = _v; }
    }
    public static class PoolPoint extends KaitaiStruct.ReadWrite {
        public static PoolPoint fromFile(String fileName) throws IOException {
            return new PoolPoint(new ByteBufferKaitaiStream(fileName));
        }
        public PoolPoint() {
            this(null, null, null);
        }

        public PoolPoint(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PoolPoint(KaitaiStream _io, LmoreShapesPoints.RefPointPool _parent) {
            this(_io, _parent, null);
        }

        public PoolPoint(KaitaiStream _io, LmoreShapesPoints.RefPointPool _parent, LmoreShapesPoints _root) {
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
        private LmoreShapesPoints _root;
        private LmoreShapesPoints.RefPointPool _parent;
        public Bigend128U dx() { return dx; }
        public void setDx(Bigend128U _v) { _dirty = true; dx = _v; }
        public Bigend128U dy() { return dy; }
        public void setDy(Bigend128U _v) { _dirty = true; dy = _v; }
        public LmoreShapesPoints _root() { return _root; }
        public void set_root(LmoreShapesPoints _v) { _dirty = true; _root = _v; }
        public LmoreShapesPoints.RefPointPool _parent() { return _parent; }
        public void set_parent(LmoreShapesPoints.RefPointPool _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Per-extent reference-point pool parsed by 0x103c2be8.
     */
    public static class RefPointPool extends KaitaiStruct.ReadWrite {
        public static RefPointPool fromFile(String fileName) throws IOException {
            return new RefPointPool(new ByteBufferKaitaiStream(fileName));
        }
        public RefPointPool() {
            this(null, null, null);
        }

        public RefPointPool(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RefPointPool(KaitaiStream _io, LmoreShapesPoints _parent) {
            this(_io, _parent, null);
        }

        public RefPointPool(KaitaiStream _io, LmoreShapesPoints _parent, LmoreShapesPoints _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rawCount = new Bigend128U(this._io);
            this.rawCount._read();
            if (pointCount() < 1) {
                this.emptyTail = new Bigend128U(this._io);
                this.emptyTail._read();
            }
            if (pointCount() >= 1) {
                this.flagByte = this._io.readU1();
            }
            if (pointCount() >= 1) {
                this.discardedVarint = new Bigend128U(this._io);
                this.discardedVarint._read();
            }
            if (pointCount() >= 1) {
                this.vec1 = new ArrayList<PoolPoint>();
                for (int i = 0; i < vec1Count(); i++) {
                    PoolPoint _t_vec1 = new PoolPoint(this._io, this, _root);
                    try {
                        _t_vec1._read();
                    } finally {
                        this.vec1.add(_t_vec1);
                    }
                }
            }
            if ( ((pointCount() >= 1) && (vec2Count() > 0)) ) {
                this.vec2 = new ArrayList<PoolPoint>();
                for (int i = 0; i < vec2Count(); i++) {
                    PoolPoint _t_vec2 = new PoolPoint(this._io, this, _root);
                    try {
                        _t_vec2._read();
                    } finally {
                        this.vec2.add(_t_vec2);
                    }
                }
            }
            if (pointCount() >= 1) {
                this.prefixChunkCount = new Bigend128U(this._io);
                this.prefixChunkCount._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.rawCount._fetchInstances();
            if (pointCount() < 1) {
                this.emptyTail._fetchInstances();
            }
            if (pointCount() >= 1) {
            }
            if (pointCount() >= 1) {
                this.discardedVarint._fetchInstances();
            }
            if (pointCount() >= 1) {
                for (int i = 0; i < this.vec1.size(); i++) {
                    this.vec1.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if ( ((pointCount() >= 1) && (vec2Count() > 0)) ) {
                for (int i = 0; i < this.vec2.size(); i++) {
                    this.vec2.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (pointCount() >= 1) {
                this.prefixChunkCount._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.rawCount._write_Seq(this._io);
            if (pointCount() < 1) {
                this.emptyTail._write_Seq(this._io);
            }
            if (pointCount() >= 1) {
                this._io.writeU1(this.flagByte);
            }
            if (pointCount() >= 1) {
                this.discardedVarint._write_Seq(this._io);
            }
            if (pointCount() >= 1) {
                for (int i = 0; i < this.vec1.size(); i++) {
                    this.vec1.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if ( ((pointCount() >= 1) && (vec2Count() > 0)) ) {
                for (int i = 0; i < this.vec2.size(); i++) {
                    this.vec2.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if (pointCount() >= 1) {
                this.prefixChunkCount._write_Seq(this._io);
            }
        }

        public void _check() {
            if (pointCount() < 1) {
            }
            if (pointCount() >= 1) {
            }
            if (pointCount() >= 1) {
            }
            if (pointCount() >= 1) {
                if (this.vec1.size() != vec1Count())
                    throw new ConsistencyError("vec1", vec1Count(), this.vec1.size());
                for (int i = 0; i < this.vec1.size(); i++) {
                    if (!Objects.equals(this.vec1.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("vec1", _root(), this.vec1.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.vec1.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("vec1", this, this.vec1.get(((Number) (i)).intValue())._parent());
                }
            }
            if ( ((pointCount() >= 1) && (vec2Count() > 0)) ) {
                if (this.vec2.size() != vec2Count())
                    throw new ConsistencyError("vec2", vec2Count(), this.vec2.size());
                for (int i = 0; i < this.vec2.size(); i++) {
                    if (!Objects.equals(this.vec2.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("vec2", _root(), this.vec2.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.vec2.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("vec2", this, this.vec2.get(((Number) (i)).intValue())._parent());
                }
            }
            if (pointCount() >= 1) {
            }
            _dirty = false;
        }
        private Integer pointCount;

        /**
         * Signed 32-bit pool count controlling branch selection.
         */
        public Integer pointCount() {
            if (this.pointCount != null)
                return this.pointCount;
            this.pointCount = ((Number) (((rawCount().value() >> 31 & 1) != 0 ? ((Number) (((rawCount().value() & 2147483647) - 1073741824) - 1073741824)).intValue() : ((Number) (rawCount().value() & 2147483647)).intValue()))).intValue();
            return this.pointCount;
        }
        public void _invalidatePointCount() { this.pointCount = null; }
        private Integer vec1Count;
        public Integer vec1Count() {
            if (this.vec1Count != null)
                return this.vec1Count;
            this.vec1Count = ((Number) (( ((pointCount() >= ((int) 256)) && (flagByte() == 0))  ? ((int) 256) : ((Number) (flagByte())).intValue()))).intValue();
            return this.vec1Count;
        }
        public void _invalidateVec1Count() { this.vec1Count = null; }
        private Integer vec2Count;
        public Integer vec2Count() {
            if (this.vec2Count != null)
                return this.vec2Count;
            this.vec2Count = ((Number) ((pointCount() > vec1Count() ? ((Number) (pointCount() - vec1Count())).intValue() : ((int) 0)))).intValue();
            return this.vec2Count;
        }
        public void _invalidateVec2Count() { this.vec2Count = null; }
        private Bigend128U rawCount;
        private Bigend128U emptyTail;
        private Integer flagByte;
        private Bigend128U discardedVarint;
        private List<PoolPoint> vec1;
        private List<PoolPoint> vec2;
        private Bigend128U prefixChunkCount;
        private LmoreShapesPoints _root;
        private LmoreShapesPoints _parent;
        public Bigend128U rawCount() { return rawCount; }
        public void setRawCount(Bigend128U _v) { _dirty = true; rawCount = _v; }
        public Bigend128U emptyTail() { return emptyTail; }
        public void setEmptyTail(Bigend128U _v) { _dirty = true; emptyTail = _v; }
        public Integer flagByte() { return flagByte; }
        public void setFlagByte(Integer _v) { _dirty = true; flagByte = _v; }
        public Bigend128U discardedVarint() { return discardedVarint; }
        public void setDiscardedVarint(Bigend128U _v) { _dirty = true; discardedVarint = _v; }
        public List<PoolPoint> vec1() { return vec1; }
        public void setVec1(List<PoolPoint> _v) { _dirty = true; vec1 = _v; }
        public List<PoolPoint> vec2() { return vec2; }
        public void setVec2(List<PoolPoint> _v) { _dirty = true; vec2 = _v; }
        public Bigend128U prefixChunkCount() { return prefixChunkCount; }
        public void setPrefixChunkCount(Bigend128U _v) { _dirty = true; prefixChunkCount = _v; }
        public LmoreShapesPoints _root() { return _root; }
        public void set_root(LmoreShapesPoints _v) { _dirty = true; _root = _v; }
        public LmoreShapesPoints _parent() { return _parent; }
        public void set_parent(LmoreShapesPoints _v) { _dirty = true; _parent = _v; }
    }
    private RefPointPool pool;
    private byte[] chunksRaw;
    private LmoreShapesPoints _root;
    private KaitaiStruct.ReadWrite _parent;
    public RefPointPool pool() { return pool; }
    public void setPool(RefPointPool _v) { _dirty = true; pool = _v; }

    /**
     * Remaining bytes containing concatenated edge geometry chunks.
     */
    public byte[] chunksRaw() { return chunksRaw; }
    public void setChunksRaw(byte[] _v) { _dirty = true; chunksRaw = _v; }
    public LmoreShapesPoints _root() { return _root; }
    public void set_root(LmoreShapesPoints _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
