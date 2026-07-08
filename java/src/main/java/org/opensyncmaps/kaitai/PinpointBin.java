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
 * Flat array of 20-byte bounding-box records used by NavMapPluginMyGlobal.dll
 * ("TN: Pippoint service ini..." at 0x1003e4a8, MyGlobal/config/backend_config/cn/pinpoint.bin).
 * 
 * Verified against NavMapPluginMyGlobal.dll and stock cn/pinpoint.bin (987,220 bytes = 49,361 x 20B):
 * - Loader (0x105658fc -> 0x10566458): reads hardcoded 0xf1054 (987,220) bytes via 0x10566308
 *   into 0x109b6588 and appends 0xc0d1 (49,361) 20-byte records via 0x10566254 into vector 0x10aa75f8.
 * - Point-in-rect predicate (0x10565964): checks `min_lat <= point_lat <= max_lat` and
 *   `min_lon <= point_lon <= max_lon`.
 * - Binary search & linear scan (0x10565b00 -> 0x105659a4..0x10565afc): narrows to <= 10 elements
 *   using a 1,000-unit (0.01 deg) latitude band heuristic, then checks `rect_contains` and reads
 *   `flag` at offset +0x10:
 *     - `flag == 1`: returns 0 (interior 0.01-deg cell inside mainland coverage; 8,989 records)
 *     - `flag == 0`: returns 1 (border / coastal sub-cell; 40,372 records)
 *     - no match:    returns 2 (outside table)
 * - Observed stock bounding extent (1e-5 degrees):
 *     lat [377283, 5356348] (3.77283 N .. 53.56348 N),
 *     lon [7349093, 13509726] (73.49093 E .. 135.09726 E).
 */
public class PinpointBin extends KaitaiStruct.ReadWrite {
    public static PinpointBin fromFile(String fileName) throws IOException {
        return new PinpointBin(new ByteBufferKaitaiStream(fileName));
    }
    public PinpointBin() {
        this(null, null, null);
    }

    public PinpointBin(KaitaiStream _io) {
        this(_io, null, null);
    }

    public PinpointBin(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public PinpointBin(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PinpointBin _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.records = new ArrayList<PinpointRecord>();
        {
            int i = 0;
            while (!this._io.isEof()) {
                PinpointRecord _t_records = new PinpointRecord(this._io, this, _root);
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
    public static class PinpointRecord extends KaitaiStruct.ReadWrite {
        public static PinpointRecord fromFile(String fileName) throws IOException {
            return new PinpointRecord(new ByteBufferKaitaiStream(fileName));
        }
        public PinpointRecord() {
            this(null, null, null);
        }

        public PinpointRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PinpointRecord(KaitaiStream _io, PinpointBin _parent) {
            this(_io, _parent, null);
        }

        public PinpointRecord(KaitaiStream _io, PinpointBin _parent, PinpointBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.minLatE5 = this._io.readS4le();
            this.minLonE5 = this._io.readS4le();
            this.maxLatE5 = this._io.readS4le();
            this.maxLonE5 = this._io.readS4le();
            this.flag = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeS4le(this.minLatE5);
            this._io.writeS4le(this.minLonE5);
            this._io.writeS4le(this.maxLatE5);
            this._io.writeS4le(this.maxLonE5);
            this._io.writeU4le(this.flag);
        }

        public void _check() {
            _dirty = false;
        }
        private Boolean isBorder;

        /**
         * True when flag == 0 (boundary/coastal cell returning status 1).
         */
        public Boolean isBorder() {
            if (this.isBorder != null)
                return this.isBorder;
            this.isBorder = flag() == 0;
            return this.isBorder;
        }
        public void _invalidateIsBorder() { this.isBorder = null; }
        private Boolean isInterior;

        /**
         * True when flag == 1 (interior grid cell returning status 0).
         */
        public Boolean isInterior() {
            if (this.isInterior != null)
                return this.isInterior;
            this.isInterior = flag() == 1;
            return this.isInterior;
        }
        public void _invalidateIsInterior() { this.isInterior = null; }
        private int minLatE5;
        private int minLonE5;
        private int maxLatE5;
        private int maxLonE5;
        private long flag;
        private PinpointBin _root;
        private PinpointBin _parent;

        /**
         * South latitude bound in 1e-5 degrees (0.00001 deg).
         */
        public int minLatE5() { return minLatE5; }
        public void setMinLatE5(int _v) { _dirty = true; minLatE5 = _v; }

        /**
         * West longitude bound in 1e-5 degrees (0.00001 deg).
         */
        public int minLonE5() { return minLonE5; }
        public void setMinLonE5(int _v) { _dirty = true; minLonE5 = _v; }

        /**
         * North latitude bound in 1e-5 degrees (0.00001 deg).
         */
        public int maxLatE5() { return maxLatE5; }
        public void setMaxLatE5(int _v) { _dirty = true; maxLatE5 = _v; }

        /**
         * East longitude bound in 1e-5 degrees (0.00001 deg).
         */
        public int maxLonE5() { return maxLonE5; }
        public void setMaxLonE5(int _v) { _dirty = true; maxLonE5 = _v; }

        /**
         * Cell classification flag read at +0x10 by 0x10565a3c / 0x10565adc / 0x10565d80:
         * 1 = interior 0.01-deg grid cell (service returns 0),
         * 0 = boundary/coastal cell (service returns 1).
         */
        public long flag() { return flag; }
        public void setFlag(long _v) { _dirty = true; flag = _v; }
        public PinpointBin _root() { return _root; }
        public void set_root(PinpointBin _v) { _dirty = true; _root = _v; }
        public PinpointBin _parent() { return _parent; }
        public void set_parent(PinpointBin _v) { _dirty = true; _parent = _v; }
    }
    private Integer recordCount;

    /**
     * Total number of 20-byte records (49,361 in stock cn/pinpoint.bin).
     */
    public Integer recordCount() {
        if (this.recordCount != null)
            return this.recordCount;
        this.recordCount = ((Number) (records().size())).intValue();
        return this.recordCount;
    }
    public void _invalidateRecordCount() { this.recordCount = null; }
    private List<PinpointRecord> records;
    private PinpointBin _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Contiguous 20-byte latitude/longitude bounding-box records from byte 0 to EOF.
     */
    public List<PinpointRecord> records() { return records; }
    public void setRecords(List<PinpointRecord> _v) { _dirty = true; records = _v; }
    public PinpointBin _root() { return _root; }
    public void set_root(PinpointBin _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
