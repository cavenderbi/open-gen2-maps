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
 * ADAS ("Electronic Horizon" / ADASIS v2) road attribute database stored in
 * lmore_data/adas.binary and streamed out at runtime over VNISending.dll
 * Electronic_Horizon_Send (0x10038730 / thunk 0x10038908 in NavMapPluginMyGlobal.dll).
 * 
 * Card & Engine Variant Coverage:
 * - A4, A12 (NA): absent (`NavMapPluginMyEarly.dll` neither opens adas.binary
 *   nor imports VNISending.dll / Electronic_Horizon_Send).
 * - K8 (ANZ): 11-byte all-zero stub (`record_count == 0` followed by 7 zero
 *   header bytes).
 * - F11 (EU): 422,180 records (9,101,125 bytes), header `calendar_base=6640`,
 *   `map_provider=1`, `map_year_offset=21` (2021), `map_quarter_offset=0` (Q1).
 * 
 * Data Split with shapes_attribute.binary:
 * - `lmore_data/adas.binary` provides road attributes (`MD`, `SG`, `ST`, and
 *   Profile Short types 2, 5, 6, 16, 17, 18, 19, 20).
 * - Geometric profiles -- Slope (Profile type 8: `10-bit`, `0x3ff`=unknown,
 *   `0x3fe - raw` on reverse, scaled `floor(raw / 1.417 + 0.5)`), Curvature
 *   (Profile type 4: `10-bit`, `0x3ff`=unknown, `(int)(tan(adj * 1.7453292222222224e-05)
 *   * 1000.0 + 511.5)`), and Heading Change (Profile type 1) -- come from
 *   `shapes_attribute.binary` (`0x103c53a4` -> `0x101d1f10` / `0x101d55d4` /
 *   `0x101d30cc`), NOT from `adas.binary`.
 * 
 * Verified against NavMapPluginMyGlobal.dll: 0x103c0214 (loader), 0x103c0370
 * (extent reader), 0x103a2f10 (bitfield body parser), 0x103ad090 (direction swap),
 * 0x104bba78 / 0x104827a4..0x104829d4 (getters), 0x100d1ff8 (edge packer), and
 * ADASIS v2 emitters 0x101d080c (MD), 0x101d6a60 (SG), 0x101cfc60 (ST),
 * 0x101cd6e0 (Profile 2/5/6/22), 0x101d7760 (Profile 16/17), 0x101cd824 (Profile 18/19/20).
 */
public class LmoreAdas extends KaitaiStruct.ReadWrite {
    public static LmoreAdas fromFile(String fileName) throws IOException {
        return new LmoreAdas(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreAdas() {
        this(null, null, null);
    }

    public LmoreAdas(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreAdas(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreAdas(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreAdas _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.recordCount = this._io.readU4le();
        this.recordOffsets = new ArrayList<Long>();
        for (int i = 0; i < recordCount(); i++) {
            this.recordOffsets.add(this._io.readU4le());
        }
        this.header = new AdasHeader(this._io, this, _root);
        this.header._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.recordOffsets.size(); i++) {
        }
        this.header._fetchInstances();
        records();
        if (this.records != null) {
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._fetchInstances();
            }
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteRecords = _enabledRecords;
        this._io.writeU4le(this.recordCount);
        for (int i = 0; i < this.recordOffsets.size(); i++) {
            this._io.writeU4le(this.recordOffsets.get(((Number) (i)).intValue()));
        }
        this.header._write_Seq(this._io);
    }

    public void _check() {
        if (this.recordOffsets.size() != recordCount())
            throw new ConsistencyError("record_offsets", recordCount(), this.recordOffsets.size());
        for (int i = 0; i < this.recordOffsets.size(); i++) {
        }
        if (!Objects.equals(this.header._root(), _root()))
            throw new ConsistencyError("header", _root(), this.header._root());
        if (!Objects.equals(this.header._parent(), this))
            throw new ConsistencyError("header", this, this.header._parent());
        if (_enabledRecords) {
            if (this.records.size() != recordCount())
                throw new ConsistencyError("records", recordCount(), this.records.size());
            for (int i = 0; i < this.records.size(); i++) {
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
                if (this.records.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("records", ((Number) (i)).intValue(), this.records.get(((Number) (i)).intValue()).idx());
            }
        }
        _dirty = false;
    }

    /**
     * Seven-byte configuration header immediately following record_offsets.
     * All zero bytes on ADAS-absent stubs (A4, A12, K8).
     */
    public static class AdasHeader extends KaitaiStruct.ReadWrite {
        public static AdasHeader fromFile(String fileName) throws IOException {
            return new AdasHeader(new ByteBufferKaitaiStream(fileName));
        }
        public AdasHeader() {
            this(null, null, null);
        }

        public AdasHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AdasHeader(KaitaiStream _io, LmoreAdas _parent) {
            this(_io, _parent, null);
        }

        public AdasHeader(KaitaiStream _io, LmoreAdas _parent, LmoreAdas _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.calendarBase = this._io.readU4le();
            this.mapProvider = this._io.readU1();
            this.mapYearOffset = this._io.readU1();
            this.mapQuarterOffset = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.calendarBase);
            this._io.writeU1(this.mapProvider);
            this._io.writeU1(this.mapYearOffset);
            this._io.writeU1(this.mapQuarterOffset);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer mapQuarter;
        public Integer mapQuarter() {
            if (this.mapQuarter != null)
                return this.mapQuarter;
            this.mapQuarter = ((Number) (((int) 1) + ((Number) (mapQuarterOffset())).intValue())).intValue();
            return this.mapQuarter;
        }
        public void _invalidateMapQuarter() { this.mapQuarter = null; }
        private Integer mapYear;
        public Integer mapYear() {
            if (this.mapYear != null)
                return this.mapYear;
            this.mapYear = ((Number) (((int) 2000) + ((Number) (mapYearOffset())).intValue())).intValue();
            return this.mapYear;
        }
        public void _invalidateMapYear() { this.mapYear = null; }
        private long calendarBase;
        private int mapProvider;
        private int mapYearOffset;
        private int mapQuarterOffset;
        private LmoreAdas _root;
        private LmoreAdas _parent;

        /**
         * Base index added to decoded common_data.binary section-1 calendar varints.
         */
        public long calendarBase() { return calendarBase; }
        public void setCalendarBase(long _v) { _dirty = true; calendarBase = _v; }

        /**
         * ADASIS v2 Table 23 map provider code (1 = Navteq in F11).
         */
        public int mapProvider() { return mapProvider; }
        public void setMapProvider(int _v) { _dirty = true; mapProvider = _v; }

        /**
         * Map compilation year minus 2000 (21 = 2021 in F11).
         */
        public int mapYearOffset() { return mapYearOffset; }
        public void setMapYearOffset(int _v) { _dirty = true; mapYearOffset = _v; }

        /**
         * Map compilation quarter minus 1 (0 = Q1 in F11).
         */
        public int mapQuarterOffset() { return mapQuarterOffset; }
        public void setMapQuarterOffset(int _v) { _dirty = true; mapQuarterOffset = _v; }
        public LmoreAdas _root() { return _root; }
        public void set_root(LmoreAdas _v) { _dirty = true; _root = _v; }
        public LmoreAdas _parent() { return _parent; }
        public void set_parent(LmoreAdas _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Packed MSB-first bitfield body decoded by 0x103a2f10 and verified across all
     * 422,180 stock F11 records (100% end with 0 remaining bits and 0 alignment
     * pad bits; record sizes 15..54 bytes).
     * All 72 fixed prefix bits come first, followed by 1 or 2 directional 15-bit
     * region codes, a 3-bit category/prefix field, and three column-oriented
     * groups (access masks, base speed limits, conditional speed limits) with
     * byte-aligned bigend128_u calendar reference streams after groups 1 and 3.
     */
    public static class AdasRecord extends KaitaiStruct.ReadWrite {
        public static AdasRecord fromFile(String fileName) throws IOException {
            return new AdasRecord(new ByteBufferKaitaiStream(fileName));
        }
        public AdasRecord() {
            this(null, null, null);
        }

        public AdasRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AdasRecord(KaitaiStream _io, LmoreAdas.RecordSlice _parent) {
            this(_io, _parent, null);
        }

        public AdasRecord(KaitaiStream _io, LmoreAdas.RecordSlice _parent, LmoreAdas _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.totalLanes = this._io.readBitsIntBe(8);
            this.forwardLanes = this._io.readBitsIntBe(8);
            this.reverseLanes = this._io.readBitsIntBe(8);
            this.functionalRoadClass = this._io.readBitsIntBe(3);
            this.formOfWay = this._io.readBitsIntBe(4);
            this.speedUnits = this._io.readBitsIntBe(1) != 0;
            this.tunnel = this._io.readBitsIntBe(2);
            this.bridge = this._io.readBitsIntBe(2);
            this.dividedRoad = this._io.readBitsIntBe(2);
            this.attachmentFlag38 = this._io.readBitsIntBe(2);
            this.routeNumberTypes = this._io.readBitsIntBe(7);
            this.drivingSide = this._io.readBitsIntBe(1) != 0;
            this.complexIntersection = this._io.readBitsIntBe(2);
            this.countryCode = this._io.readBitsIntBe(10);
            this.roadCondition = this._io.readBitsIntBe(10);
            this.builtUpArea = this._io.readBitsIntBe(2);
            this.hasSecondRegion = this._io.readBitsIntBe(1) != 0;
            this.primaryRegion = this._io.readBitsIntBe(15);
            if (hasSecondRegion()) {
                this.secondRegionMarker = this._io.readBitsIntBe(1) != 0;
            }
            if (hasSecondRegion()) {
                this.secondRegion = this._io.readBitsIntBe(15);
            }
            this.prefixCategory = this._io.readBitsIntBe(3);
            this.firstCount = this._io.readBitsIntBe(5);
            this.firstAccessMasks = new ArrayList<Long>();
            for (int i = 0; i < firstCount(); i++) {
                this.firstAccessMasks.add(this._io.readBitsIntBe(8));
            }
            this.firstDirections = new ArrayList<Long>();
            for (int i = 0; i < firstCount(); i++) {
                this.firstDirections.add(this._io.readBitsIntBe(2));
            }
            this.firstHasCalendar = new ArrayList<Boolean>();
            for (int i = 0; i < firstCount(); i++) {
                this.firstHasCalendar.add(this._io.readBitsIntBe(1) != 0);
            }
            this.alignAfterFirst = this._io.readBytes(0);
            this.firstCalendarOffsets = new ArrayList<OptionalVarint>();
            for (int i = 0; i < firstCount(); i++) {
                OptionalVarint _t_firstCalendarOffsets = new OptionalVarint(this._io, this, _root, firstHasCalendar().get(((Number) (i)).intValue()));
                try {
                    _t_firstCalendarOffsets._read();
                } finally {
                    this.firstCalendarOffsets.add(_t_firstCalendarOffsets);
                }
            }
            this.secondCount = this._io.readBitsIntBe(4);
            this.thirdCount = this._io.readBitsIntBe(4);
            this.secondSpeedCodes = new ArrayList<Long>();
            for (int i = 0; i < secondCount(); i++) {
                this.secondSpeedCodes.add(this._io.readBitsIntBe(5));
            }
            this.secondDirections = new ArrayList<Long>();
            for (int i = 0; i < secondCount(); i++) {
                this.secondDirections.add(this._io.readBitsIntBe(2));
            }
            this.secondKinds = new ArrayList<Long>();
            for (int i = 0; i < secondCount(); i++) {
                this.secondKinds.add(this._io.readBitsIntBe(2));
            }
            this.thirdSpeedCodes = new ArrayList<Long>();
            for (int i = 0; i < thirdCount(); i++) {
                this.thirdSpeedCodes.add(this._io.readBitsIntBe(5));
            }
            this.thirdDirections = new ArrayList<Long>();
            for (int i = 0; i < thirdCount(); i++) {
                this.thirdDirections.add(this._io.readBitsIntBe(2));
            }
            this.thirdTypes = new ArrayList<Long>();
            for (int i = 0; i < thirdCount(); i++) {
                this.thirdTypes.add(this._io.readBitsIntBe(3));
            }
            this.thirdHasCalendar = new ArrayList<Boolean>();
            for (int i = 0; i < thirdCount(); i++) {
                this.thirdHasCalendar.add(this._io.readBitsIntBe(1) != 0);
            }
            this.alignAfterThird = this._io.readBytes(0);
            this.thirdCalendarOffsets = new ArrayList<OptionalVarint>();
            for (int i = 0; i < thirdCount(); i++) {
                OptionalVarint _t_thirdCalendarOffsets = new OptionalVarint(this._io, this, _root, thirdHasCalendar().get(((Number) (i)).intValue()));
                try {
                    _t_thirdCalendarOffsets._read();
                } finally {
                    this.thirdCalendarOffsets.add(_t_thirdCalendarOffsets);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasSecondRegion()) {
            }
            if (hasSecondRegion()) {
            }
            for (int i = 0; i < this.firstAccessMasks.size(); i++) {
            }
            for (int i = 0; i < this.firstDirections.size(); i++) {
            }
            for (int i = 0; i < this.firstHasCalendar.size(); i++) {
            }
            for (int i = 0; i < this.firstCalendarOffsets.size(); i++) {
                this.firstCalendarOffsets.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.secondSpeedCodes.size(); i++) {
            }
            for (int i = 0; i < this.secondDirections.size(); i++) {
            }
            for (int i = 0; i < this.secondKinds.size(); i++) {
            }
            for (int i = 0; i < this.thirdSpeedCodes.size(); i++) {
            }
            for (int i = 0; i < this.thirdDirections.size(); i++) {
            }
            for (int i = 0; i < this.thirdTypes.size(); i++) {
            }
            for (int i = 0; i < this.thirdHasCalendar.size(); i++) {
            }
            for (int i = 0; i < this.thirdCalendarOffsets.size(); i++) {
                this.thirdCalendarOffsets.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBitsIntBe(8, this.totalLanes);
            this._io.writeBitsIntBe(8, this.forwardLanes);
            this._io.writeBitsIntBe(8, this.reverseLanes);
            this._io.writeBitsIntBe(3, this.functionalRoadClass);
            this._io.writeBitsIntBe(4, this.formOfWay);
            this._io.writeBitsIntBe(1, (this.speedUnits ? 1 : 0));
            this._io.writeBitsIntBe(2, this.tunnel);
            this._io.writeBitsIntBe(2, this.bridge);
            this._io.writeBitsIntBe(2, this.dividedRoad);
            this._io.writeBitsIntBe(2, this.attachmentFlag38);
            this._io.writeBitsIntBe(7, this.routeNumberTypes);
            this._io.writeBitsIntBe(1, (this.drivingSide ? 1 : 0));
            this._io.writeBitsIntBe(2, this.complexIntersection);
            this._io.writeBitsIntBe(10, this.countryCode);
            this._io.writeBitsIntBe(10, this.roadCondition);
            this._io.writeBitsIntBe(2, this.builtUpArea);
            this._io.writeBitsIntBe(1, (this.hasSecondRegion ? 1 : 0));
            this._io.writeBitsIntBe(15, this.primaryRegion);
            if (hasSecondRegion()) {
                this._io.writeBitsIntBe(1, (this.secondRegionMarker ? 1 : 0));
            }
            if (hasSecondRegion()) {
                this._io.writeBitsIntBe(15, this.secondRegion);
            }
            this._io.writeBitsIntBe(3, this.prefixCategory);
            this._io.writeBitsIntBe(5, this.firstCount);
            for (int i = 0; i < this.firstAccessMasks.size(); i++) {
                this._io.writeBitsIntBe(8, this.firstAccessMasks.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.firstDirections.size(); i++) {
                this._io.writeBitsIntBe(2, this.firstDirections.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.firstHasCalendar.size(); i++) {
                this._io.writeBitsIntBe(1, (this.firstHasCalendar.get(((Number) (i)).intValue()) ? 1 : 0));
            }
            this._io.writeBytes(this.alignAfterFirst);
            for (int i = 0; i < this.firstCalendarOffsets.size(); i++) {
                this.firstCalendarOffsets.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            this._io.writeBitsIntBe(4, this.secondCount);
            this._io.writeBitsIntBe(4, this.thirdCount);
            for (int i = 0; i < this.secondSpeedCodes.size(); i++) {
                this._io.writeBitsIntBe(5, this.secondSpeedCodes.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.secondDirections.size(); i++) {
                this._io.writeBitsIntBe(2, this.secondDirections.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.secondKinds.size(); i++) {
                this._io.writeBitsIntBe(2, this.secondKinds.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.thirdSpeedCodes.size(); i++) {
                this._io.writeBitsIntBe(5, this.thirdSpeedCodes.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.thirdDirections.size(); i++) {
                this._io.writeBitsIntBe(2, this.thirdDirections.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.thirdTypes.size(); i++) {
                this._io.writeBitsIntBe(3, this.thirdTypes.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.thirdHasCalendar.size(); i++) {
                this._io.writeBitsIntBe(1, (this.thirdHasCalendar.get(((Number) (i)).intValue()) ? 1 : 0));
            }
            this._io.writeBytes(this.alignAfterThird);
            for (int i = 0; i < this.thirdCalendarOffsets.size(); i++) {
                this.thirdCalendarOffsets.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (hasSecondRegion()) {
            }
            if (hasSecondRegion()) {
            }
            if (this.firstAccessMasks.size() != firstCount())
                throw new ConsistencyError("first_access_masks", firstCount(), this.firstAccessMasks.size());
            for (int i = 0; i < this.firstAccessMasks.size(); i++) {
            }
            if (this.firstDirections.size() != firstCount())
                throw new ConsistencyError("first_directions", firstCount(), this.firstDirections.size());
            for (int i = 0; i < this.firstDirections.size(); i++) {
            }
            if (this.firstHasCalendar.size() != firstCount())
                throw new ConsistencyError("first_has_calendar", firstCount(), this.firstHasCalendar.size());
            for (int i = 0; i < this.firstHasCalendar.size(); i++) {
            }
            if (this.alignAfterFirst.length != 0)
                throw new ConsistencyError("align_after_first", 0, this.alignAfterFirst.length);
            if (this.firstCalendarOffsets.size() != firstCount())
                throw new ConsistencyError("first_calendar_offsets", firstCount(), this.firstCalendarOffsets.size());
            for (int i = 0; i < this.firstCalendarOffsets.size(); i++) {
                if (!Objects.equals(this.firstCalendarOffsets.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("first_calendar_offsets", _root(), this.firstCalendarOffsets.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.firstCalendarOffsets.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("first_calendar_offsets", this, this.firstCalendarOffsets.get(((Number) (i)).intValue())._parent());
                if (this.firstCalendarOffsets.get(((Number) (i)).intValue()).hasValue() != firstHasCalendar().get(((Number) (i)).intValue()))
                    throw new ConsistencyError("first_calendar_offsets", firstHasCalendar().get(((Number) (i)).intValue()), this.firstCalendarOffsets.get(((Number) (i)).intValue()).hasValue());
            }
            if (this.secondSpeedCodes.size() != secondCount())
                throw new ConsistencyError("second_speed_codes", secondCount(), this.secondSpeedCodes.size());
            for (int i = 0; i < this.secondSpeedCodes.size(); i++) {
            }
            if (this.secondDirections.size() != secondCount())
                throw new ConsistencyError("second_directions", secondCount(), this.secondDirections.size());
            for (int i = 0; i < this.secondDirections.size(); i++) {
            }
            if (this.secondKinds.size() != secondCount())
                throw new ConsistencyError("second_kinds", secondCount(), this.secondKinds.size());
            for (int i = 0; i < this.secondKinds.size(); i++) {
            }
            if (this.thirdSpeedCodes.size() != thirdCount())
                throw new ConsistencyError("third_speed_codes", thirdCount(), this.thirdSpeedCodes.size());
            for (int i = 0; i < this.thirdSpeedCodes.size(); i++) {
            }
            if (this.thirdDirections.size() != thirdCount())
                throw new ConsistencyError("third_directions", thirdCount(), this.thirdDirections.size());
            for (int i = 0; i < this.thirdDirections.size(); i++) {
            }
            if (this.thirdTypes.size() != thirdCount())
                throw new ConsistencyError("third_types", thirdCount(), this.thirdTypes.size());
            for (int i = 0; i < this.thirdTypes.size(); i++) {
            }
            if (this.thirdHasCalendar.size() != thirdCount())
                throw new ConsistencyError("third_has_calendar", thirdCount(), this.thirdHasCalendar.size());
            for (int i = 0; i < this.thirdHasCalendar.size(); i++) {
            }
            if (this.alignAfterThird.length != 0)
                throw new ConsistencyError("align_after_third", 0, this.alignAfterThird.length);
            if (this.thirdCalendarOffsets.size() != thirdCount())
                throw new ConsistencyError("third_calendar_offsets", thirdCount(), this.thirdCalendarOffsets.size());
            for (int i = 0; i < this.thirdCalendarOffsets.size(); i++) {
                if (!Objects.equals(this.thirdCalendarOffsets.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("third_calendar_offsets", _root(), this.thirdCalendarOffsets.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.thirdCalendarOffsets.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("third_calendar_offsets", this, this.thirdCalendarOffsets.get(((Number) (i)).intValue())._parent());
                if (this.thirdCalendarOffsets.get(((Number) (i)).intValue()).hasValue() != thirdHasCalendar().get(((Number) (i)).intValue()))
                    throw new ConsistencyError("third_calendar_offsets", thirdHasCalendar().get(((Number) (i)).intValue()), this.thirdCalendarOffsets.get(((Number) (i)).intValue()).hasValue());
            }
            _dirty = false;
        }
        private long totalLanes;
        private long forwardLanes;
        private long reverseLanes;
        private long functionalRoadClass;
        private long formOfWay;
        private boolean speedUnits;
        private long tunnel;
        private long bridge;
        private long dividedRoad;
        private long attachmentFlag38;
        private long routeNumberTypes;
        private boolean drivingSide;
        private long complexIntersection;
        private long countryCode;
        private long roadCondition;
        private long builtUpArea;
        private boolean hasSecondRegion;
        private long primaryRegion;
        private Boolean secondRegionMarker;
        private Long secondRegion;
        private long prefixCategory;
        private long firstCount;
        private List<Long> firstAccessMasks;
        private List<Long> firstDirections;
        private List<Boolean> firstHasCalendar;
        private byte[] alignAfterFirst;
        private List<OptionalVarint> firstCalendarOffsets;
        private long secondCount;
        private long thirdCount;
        private List<Long> secondSpeedCodes;
        private List<Long> secondDirections;
        private List<Long> secondKinds;
        private List<Long> thirdSpeedCodes;
        private List<Long> thirdDirections;
        private List<Long> thirdTypes;
        private List<Boolean> thirdHasCalendar;
        private byte[] alignAfterThird;
        private List<OptionalVarint> thirdCalendarOffsets;
        private LmoreAdas _root;
        private LmoreAdas.RecordSlice _parent;

        /**
         * Total unsigned lane count (0..27 in F11; equals forward_lanes +
         * reverse_lanes on 100% of records). Consumed via 0x104827e0 into
         * edge +0x00[31:24].
         */
        public long totalLanes() { return totalLanes; }
        public void setTotalLanes(long _v) { _dirty = true; totalLanes = _v; }

        /**
         * Directional lane count in owner-to-peer orientation (0..27 in F11;
         * swapped with reverse_lanes on reverse edge by 0x103ad090). Clamped
         * in ADASIS SG (0x101d6a60) / ST (0x101cfc60): NumOfLansInDir <= 6.
         */
        public long forwardLanes() { return forwardLanes; }
        public void setForwardLanes(long _v) { _dirty = true; forwardLanes = _v; }

        /**
         * Directional lane count in peer-to-owner orientation (0..24 in F11).
         * Clamped in ADASIS SG / ST: NumOfLansInOpp <= 2.
         */
        public long reverseLanes() { return reverseLanes; }
        public void setReverseLanes(long _v) { _dirty = true; reverseLanes = _v; }

        /**
         * ADASIS v2 Table 9 Functional Road Class (1..5 in F11; 6 - routing_priority; 0x10482804 -> SG/ST).
         */
        public long functionalRoadClass() { return functionalRoadClass; }
        public void setFunctionalRoadClass(long _v) { _dirty = true; functionalRoadClass = _v; }

        /**
         * ADASIS v2 Table 11 Form of Way ({1..5, 9..14} in F11; 0x10482818 -> SG/ST).
         */
        public long formOfWay() { return formOfWay; }
        public void setFormOfWay(long _v) { _dirty = true; formOfWay = _v; }

        /**
         * ADASIS v2 Table 23 speed units (0 = km/h [408,005], 1 = mph [14,175]; 0x1048282c -> MD 0x101d080c).
         */
        public boolean speedUnits() { return speedUnits; }
        public void setSpeedUnits(boolean _v) { _dirty = true; speedUnits = _v; }

        /**
         * Tunnel flag (0 [414,713] or 1 [7,467] in F11; 0x10482840 -> SG).
         */
        public long tunnel() { return tunnel; }
        public void setTunnel(long _v) { _dirty = true; tunnel = _v; }

        /**
         * Bridge flag (0 [394,002] or 1 [28,178] in F11; 0x10482854 -> SG).
         */
        public long bridge() { return bridge; }
        public void setBridge(long _v) { _dirty = true; bridge = _v; }

        /**
         * Divided road indicator (0 [320,077] or 1 [102,103] in F11; 0x10482868 -> SG).
         */
        public long dividedRoad() { return dividedRoad; }
        public void setDividedRoad(long _v) { _dirty = true; dividedRoad = _v; }

        /**
         * Two-bit field at bits 38..39 (0 [157,949] or 1 [264,231] in F11) copied
         * to parsed struct +0x30 by 0x103a2f10; unread by any getter 0x104827a4..0x10482a28
         * or 0x100d1ff8. Distinct from built_up_area (36,169 F11 mismatches).
         */
        public long attachmentFlag38() { return attachmentFlag38; }
        public void setAttachmentFlag38(long _v) { _dirty = true; attachmentFlag38 = _v; }

        /**
         * ADASIS v2 Table 32 route-number class bitmask (32 distinct even values
         * 0..96 in F11; 0x10482890 -> edge +0x0c[19:10] -> 0x101c4214 [0 -> -1] ->
         * Profile Short type 2 via 0x101cd6e0).
         */
        public long routeNumberTypes() { return routeNumberTypes; }
        public void setRouteNumberTypes(long _v) { _dirty = true; routeNumberTypes = _v; }

        /**
         * ADASIS v2 Table 23 driving side (0 = left [18,744], 1 = right [403,436]; 0x104828a4 -> MD 0x101d080c).
         */
        public boolean drivingSide() { return drivingSide; }
        public void setDrivingSide(boolean _v) { _dirty = true; drivingSide = _v; }

        /**
         * Complex intersection indicator (0 [357,940] or 1 [64,240]; 0x104828b8 -> SG/ST).
         */
        public long complexIntersection() { return complexIntersection; }
        public void setComplexIntersection(long _v) { _dirty = true; complexIntersection = _v; }

        /**
         * ISO 3166-1 / UN M49 numeric country code (47 values 8..833 in F11; 0x104828e0 -> MD 0x101d080c).
         */
        public long countryCode() { return countryCode; }
        public void setCountryCode(long _v) { _dirty = true; countryCode = _v; }

        /**
         * Road surface/condition code (1008/0x3f0 [14,839] or 1023/0x3ff [407,341] in F11;
         * 0x104828f4 -> edge +0x0c[9:0] -> 0x101c4214 [0x3ff -> -1] -> Profile Short type 6 via 0x101cd6e0).
         */
        public long roadCondition() { return roadCondition; }
        public void setRoadCondition(long _v) { _dirty = true; roadCondition = _v; }

        /**
         * Built-up area indicator (0 [194,006] or 1 [228,174] in F11; 0x1048287c -> +0x54 -> SG).
         */
        public long builtUpArea() { return builtUpArea; }
        public void setBuiltUpArea(long _v) { _dirty = true; builtUpArea = _v; }

        /**
         * When set, a 1-bit marker and second 15-bit directional region follow primary_region (0 on all F11).
         */
        public boolean hasSecondRegion() { return hasSecondRegion; }
        public void setHasSecondRegion(boolean _v) { _dirty = true; hasSecondRegion = _v; }

        /**
         * ADASIS v2 Table 23 region code (0 = unknown on all F11; 0x10482908 -> MD 0x101d080c).
         */
        public long primaryRegion() { return primaryRegion; }
        public void setPrimaryRegion(long _v) { _dirty = true; primaryRegion = _v; }

        /**
         * Consumed by 0x103a2f10 when has_second_region is set; ignored by metadata formatter.
         */
        public Boolean secondRegionMarker() { return secondRegionMarker; }
        public void setSecondRegionMarker(Boolean _v) { _dirty = true; secondRegionMarker = _v; }

        /**
         * Reverse-orientation ADASIS region code.
         */
        public Long secondRegion() { return secondRegion; }
        public void setSecondRegion(Long _v) { _dirty = true; secondRegion = _v; }

        /**
         * Three-bit value (7 on all F11) copied via 0x104828cc to edge word +0x08[2:0].
         */
        public long prefixCategory() { return prefixCategory; }
        public void setPrefixCategory(long _v) { _dirty = true; prefixCategory = _v; }

        /**
         * Number of rows in group 1 (1..11 in F11; 471,066 total rows across 422,180 records).
         */
        public long firstCount() { return firstCount; }
        public void setFirstCount(long _v) { _dirty = true; firstCount = _v; }

        /**
         * ADASIS v2 Table 17 Road Accessibility bitmask per row (192 distinct values
         * 0..255 in F11). Emitted by 0x101c4818 -> 0x101ccc94 -> 0x101d7760 as
         * Profile Short type 16 (bitmask shifted `<< 3 | 0x4` when no calendar,
         * else `4`) and type 17 (`first_has_calendar` / mask indicator).
         */
        public List<Long> firstAccessMasks() { return firstAccessMasks; }
        public void setFirstAccessMasks(List<Long> _v) { _dirty = true; firstAccessMasks = _v; }

        /**
         * Direction applicability per row (0 = none, 1 = forward, 2 = reverse, 3 = both).
         */
        public List<Long> firstDirections() { return firstDirections; }
        public void setFirstDirections(List<Long> _v) { _dirty = true; firstDirections = _v; }

        /**
         * Presence flag for a section-1 calendar offset (1 on 43,402 / 471,066 F11 rows).
         */
        public List<Boolean> firstHasCalendar() { return firstHasCalendar; }
        public void setFirstHasCalendar(List<Boolean> _v) { _dirty = true; firstHasCalendar = _v; }
        public byte[] alignAfterFirst() { return alignAfterFirst; }
        public void setAlignAfterFirst(byte[] _v) { _dirty = true; alignAfterFirst = _v; }
        public List<OptionalVarint> firstCalendarOffsets() { return firstCalendarOffsets; }
        public void setFirstCalendarOffsets(List<OptionalVarint> _v) { _dirty = true; firstCalendarOffsets = _v; }

        /**
         * Number of rows in group 2 (0..2 in F11; 481,478 total rows across 422,180 records).
         */
        public long secondCount() { return secondCount; }
        public void setSecondCount(long _v) { _dirty = true; secondCount = _v; }

        /**
         * Number of rows in group 3 (0..4 in F11; 35,635 total rows across 33,556 non-empty records).
         */
        public long thirdCount() { return thirdCount; }
        public void setThirdCount(long _v) { _dirty = true; thirdCount = _v; }

        /**
         * Raw 5-bit ADASIS v2 Table 12 EffSpeedLimit code ({1..21, 23, 25..30} in F11;
         * 31 = unknown; 30 = unlimited). Passed raw without unit conversion via
         * 0x104829d4 to SG (0x101d6a60, EffSpeedLimitType 1=base / 7=unset) and
         * Profile Short type 5 (0x101c4214 -> 0x101cd6e0).
         */
        public List<Long> secondSpeedCodes() { return secondSpeedCodes; }
        public void setSecondSpeedCodes(List<Long> _v) { _dirty = true; secondSpeedCodes = _v; }

        /**
         * Direction applicability per base speed row (1 = forward, 2 = reverse, 3 = both).
         */
        public List<Long> secondDirections() { return secondDirections; }
        public void setSecondDirections(List<Long> _v) { _dirty = true; secondDirections = _v; }

        /**
         * Base speed kind (1 [328,292] or 2 [153,186] in F11).
         */
        public List<Long> secondKinds() { return secondKinds; }
        public void setSecondKinds(List<Long> _v) { _dirty = true; secondKinds = _v; }

        /**
         * Raw 5-bit ADASIS v2 Table 12 conditional EffSpeedLimit code
         * ({1, 3..15, 17, 19, 21, 23, 25, 26} in F11). Emitted by 0x101cc158 ->
         * 0x101c2688 -> 0x101cc5a4 -> 0x101cd824 as Profile Short types 18, 19, 20.
         */
        public List<Long> thirdSpeedCodes() { return thirdSpeedCodes; }
        public void setThirdSpeedCodes(List<Long> _v) { _dirty = true; thirdSpeedCodes = _v; }

        /**
         * Direction applicability per conditional speed row (1..3 in F11).
         */
        public List<Long> thirdDirections() { return thirdDirections; }
        public void setThirdDirections(List<Long> _v) { _dirty = true; thirdDirections = _v; }

        /**
         * Conditional speed type ({0..5, 7} in F11), remapped via 0x101c279c
         * (0->7, 1->1, 2->5, 3->6, 4->0, 5->3, 6->4, 7->2) to ADASIS
         * EffSpeedLimitType. Type 4 evaluates third_calendar_offsets against
         * current time via 0x101ffdf8 / 0x101ffc88.
         */
        public List<Long> thirdTypes() { return thirdTypes; }
        public void setThirdTypes(List<Long> _v) { _dirty = true; thirdTypes = _v; }

        /**
         * Presence flag for a section-1 calendar offset (1 on 11,182 / 35,635 F11 rows).
         */
        public List<Boolean> thirdHasCalendar() { return thirdHasCalendar; }
        public void setThirdHasCalendar(List<Boolean> _v) { _dirty = true; thirdHasCalendar = _v; }
        public byte[] alignAfterThird() { return alignAfterThird; }
        public void setAlignAfterThird(byte[] _v) { _dirty = true; alignAfterThird = _v; }
        public List<OptionalVarint> thirdCalendarOffsets() { return thirdCalendarOffsets; }
        public void setThirdCalendarOffsets(List<OptionalVarint> _v) { _dirty = true; thirdCalendarOffsets = _v; }
        public LmoreAdas _root() { return _root; }
        public void set_root(LmoreAdas _v) { _dirty = true; _root = _v; }
        public LmoreAdas.RecordSlice _parent() { return _parent; }
        public void set_parent(LmoreAdas.RecordSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class OptionalVarint extends KaitaiStruct.ReadWrite {
        public OptionalVarint(boolean hasValue) {
            this(null, null, null, hasValue);
        }

        public OptionalVarint(KaitaiStream _io, boolean hasValue) {
            this(_io, null, null, hasValue);
        }

        public OptionalVarint(KaitaiStream _io, LmoreAdas.AdasRecord _parent, boolean hasValue) {
            this(_io, _parent, null, hasValue);
        }

        public OptionalVarint(KaitaiStream _io, LmoreAdas.AdasRecord _parent, LmoreAdas _root, boolean hasValue) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.hasValue = hasValue;
        }
        public void _read() {
            if (hasValue()) {
                this.raw = new Bigend128U(this._io);
                this.raw._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasValue()) {
                this.raw._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (hasValue()) {
                this.raw._write_Seq(this._io);
            }
        }

        public void _check() {
            if (hasValue()) {
            }
            _dirty = false;
        }
        private Long calendarIndex;

        /**
         * Resolved common_data.binary section-1 calendar index (-1 when absent; 0xffffffff in native).
         */
        public Long calendarIndex() {
            if (this.calendarIndex != null)
                return this.calendarIndex;
            this.calendarIndex = ((Number) ((hasValue() ? ((Number) (((Number) (_root().header().calendarBase())).longValue() + ((Number) (raw().value())).longValue())).longValue() : ((Number) (-1)).longValue()))).longValue();
            return this.calendarIndex;
        }
        public void _invalidateCalendarIndex() { this.calendarIndex = null; }
        private Bigend128U raw;
        private boolean hasValue;
        private LmoreAdas _root;
        private LmoreAdas.AdasRecord _parent;
        public Bigend128U raw() { return raw; }
        public void setRaw(Bigend128U _v) { _dirty = true; raw = _v; }
        public boolean hasValue() { return hasValue; }
        public void setHasValue(boolean _v) { _dirty = true; hasValue = _v; }
        public LmoreAdas _root() { return _root; }
        public void set_root(LmoreAdas _v) { _dirty = true; _root = _v; }
        public LmoreAdas.AdasRecord _parent() { return _parent; }
        public void set_parent(LmoreAdas.AdasRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class RecordSlice extends KaitaiStruct.ReadWrite {
        public RecordSlice(int idx) {
            this(null, null, null, idx);
        }

        public RecordSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public RecordSlice(KaitaiStream _io, LmoreAdas _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public RecordSlice(KaitaiStream _io, LmoreAdas _parent, LmoreAdas _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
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
        private AdasRecord body;
        private boolean _shouldWriteBody = false;
        private boolean _enabledBody = true;
        public AdasRecord body() {
            if (_shouldWriteBody)
                _writeBody();
            if (this.body != null)
                return this.body;
            if (!_enabledBody)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOffset());
            this._raw_body = io.readBytes(lenBody());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new AdasRecord(_io__raw_body, this, _root);
            this.body._read();
            io.seek(_pos);
            return this.body;
        }
        public void setBody(AdasRecord _v) { _dirty = true; body = _v; }
        public void setBody_Enabled(boolean _v) { _dirty = true; _enabledBody = _v; }

        private void _writeBody() {
            _shouldWriteBody = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOffset());
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(lenBody());
            io.addChildStream(_io__raw_body);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (lenBody()));
                final RecordSlice _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != lenBody())
                            throw new ConsistencyError("raw(body)", lenBody(), _this._raw_body.length);
                        parent.writeBytes(_this._raw_body);
                    }
                });
            }
            this.body._write_Seq(_io__raw_body);
            io.seek(_pos);
        }
        private Long endOffset;
        public Long endOffset() {
            if (this.endOffset != null)
                return this.endOffset;
            this.endOffset = ((Number) ((idx() + 1 < ((Number) (_parent().recordCount())).intValue() ? ((Number) (_parent().recordOffsets().get(((Number) (idx() + 1)).intValue()))).longValue() : ((Number) (_io().size())).longValue()))).longValue();
            return this.endOffset;
        }
        public void _invalidateEndOffset() { this.endOffset = null; }
        private Integer lenBody;
        public Integer lenBody() {
            if (this.lenBody != null)
                return this.lenBody;
            this.lenBody = ((Number) (((Number) (endOffset())).longValue() - ((Number) (startOffset())).longValue())).intValue();
            return this.lenBody;
        }
        public void _invalidateLenBody() { this.lenBody = null; }
        private Long startOffset;
        public Long startOffset() {
            if (this.startOffset != null)
                return this.startOffset;
            this.startOffset = ((Number) (((Number) (_parent().recordOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.startOffset;
        }
        public void _invalidateStartOffset() { this.startOffset = null; }
        private int idx;
        private LmoreAdas _root;
        private LmoreAdas _parent;
        private byte[] _raw_body;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public LmoreAdas _root() { return _root; }
        public void set_root(LmoreAdas _v) { _dirty = true; _root = _v; }
        public LmoreAdas _parent() { return _parent; }
        public void set_parent(LmoreAdas _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    private List<RecordSlice> records;
    private boolean _shouldWriteRecords = false;
    private boolean _enabledRecords = true;
    public List<RecordSlice> records() {
        if (_shouldWriteRecords)
            _writeRecords();
        if (this.records != null)
            return this.records;
        if (!_enabledRecords)
            return null;
        this.records = new ArrayList<RecordSlice>();
        for (int i = 0; i < recordCount(); i++) {
            RecordSlice _t_records = new RecordSlice(this._io, this, _root, ((Number) (i)).intValue());
            try {
                _t_records._read();
            } finally {
                this.records.add(_t_records);
            }
        }
        return this.records;
    }
    public void setRecords(List<RecordSlice> _v) { _dirty = true; records = _v; }
    public void setRecords_Enabled(boolean _v) { _dirty = true; _enabledRecords = _v; }

    private void _writeRecords() {
        _shouldWriteRecords = false;
        for (int i = 0; i < this.records.size(); i++) {
            this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }
    private long recordCount;
    private List<Long> recordOffsets;
    private AdasHeader header;
    private LmoreAdas _root;
    private KaitaiStruct.ReadWrite _parent;
    public long recordCount() { return recordCount; }
    public void setRecordCount(long _v) { _dirty = true; recordCount = _v; }
    public List<Long> recordOffsets() { return recordOffsets; }
    public void setRecordOffsets(List<Long> _v) { _dirty = true; recordOffsets = _v; }
    public AdasHeader header() { return header; }
    public void setHeader(AdasHeader _v) { _dirty = true; header = _v; }
    public LmoreAdas _root() { return _root; }
    public void set_root(LmoreAdas _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
