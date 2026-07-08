// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.ArrayList;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;
import java.util.List;


/**
 * Master POI database (`PF` feature kind) in Ford SYNC 2 (Wolverine):
 * - North America (`poi_data_nauc.tmdb`, A4 & A12): 14 attribute descriptors, 94 / 131 bitmap rows.
 * - Europe (`poi_data_eu.tmdb`, F11): 12 attribute descriptors, 44 bitmap rows.
 * - Australia / New Zealand (`poi_data_anz.tmdb`, K8): 11 attribute descriptors, 40 bitmap rows.
 * 
 * Clarifies earlier terminology: `docs/wolverine/tmdb.md` referred to a "21-section table",
 * which `docs/10-tmdb-format.md` corrected — `feature_vector_header` actually stores two
 * parallel tables of equal length (`attribute_count` = 14 on A4/A12, 12 on F11, 11 on K8):
 * - 44-byte `section_descriptor` entries (C++ attribute class name, packed version, p1, p2)
 * - 32-byte `name_table` entries (short attribute alias names such as `ShapePoint`, `NewName`, ...)
 * 
 * Envelope & `FixedFields`/`FixedConstants` analysis from `NavMapPluginMyGlobal.dll`
 * (`0x1052b470`, `0x1052b21c`, `0x1052ae74`, `0x10611214`):
 * - `[0, 4)`: `magic` = `0xFE "DMT"`.
 * - `[4, 16)` (`FixedFields[0..2]`): `[0x01000000, 0x01000000, 0]`. The first two words match the
 *   packed `0x01000000` version format returned by `0x10611214`; `0x1052b470` reads bytes `[0, 28)`
 *   into `DATABASE+0x14..0x30` (`mov r2, #0x1c` at `0x1052b4e0`), and across all 7 callers of
 *   `0x105155a0` (`0x103ead40`, `0x1041fbf4`, `0x1045b40c`, `0x1046799c`, `0x104ecee4`, `0x104ed118`,
 *   `0x1050a7c0`) plus `0x103ead14` (caller of `0x105155a8`), `[4, 20)` is never read on any traced
 *   `PF`/`PI`/`SC` database load path.
 * - `[16, 20)` (`FixedConstants[0]`): `28` (`0x1c`), equal to the initial 28-byte header read size.
 * - `[20, 24)` (`FixedConstants[1]`): `feature_table_offset` (stock `30`), read by `0x1052b21c`.
 * - `[24, 28)` (`SizeOrCount`): `footer_offset` (`EOF - 16`), read by `0x1052ae74`.
 * - `[28, 32)` (`TrailingField`): `[28, 30)` is `reserved_zero` (`u2(0)`, skipped by physical reads),
 *   and `[30, 32)` is `outer_feature_table.entry_count` (`u2(1)`).
 * 
 * Verified across 100% of all cells and records in A4 (`4,556,713` records / `36,769` cells),
 * A12 (`6,542,764` records / `54,751` cells), and K8 (`738,322` records / `6,049` cells),
 * and against `NavMapPluginMyGlobal.dll` (`0x1040faf0`, `0x104200a8`, `0x10429310`, `0x1042b194`,
 * `0x1042cf1c`, `0x1042ee00`, `0x10434280`, `0x1044f6a8`, `0x10526f7c`, `0x10539b54`,
 * `0x10540c78`, `0x10541db4`, `0x105fb494`, `0x10603958`, `0x10603a28`, `0x10603f78`,
 * `0x10610398`, `0x10612780`, `0x10613e10`, `0x106140d4`, `0x1061f130`, `0x1061fc00`,
 * `0x10620b64`, `0x106271b0`, `0x10627270`, `0x10627750`, `0x106279dc`, `0x10627c58`,
 * `0x10628a6c`, `0x1063b994`, `0x10662178..0x10662754`).
 * 
 * Whole-system WinCE / TravelLink / CERF cross-check (`NavPlugin.dll`, `SiriusDsr.dll`,
 * `DataManager.dll`, `MovieListings.dll`, `EVChargeStation.dll`, `FuelPrices.dll`, `LandWx.dll`,
 * `Desktop.exe`, `NavMapPluginMyEarly.dll`, `POIDetails*.swf`, and `sync2/flash.bin`):
 * - `NavMapPluginMyEarly.dll` (`0x100edf3c`, `0x100f9ecc`, `0x1013a850`, `0x1013768c`): shares the
 *   identical `DynamicDataStd` (flags `0x80..0x02`, bit 0 unread), `WideCityDataStd`, and
 *   `DataVendorStd` (bits `0..9`: `TELEATLAS..WBC`) schemas and `[4, 20)` header behavior, but uses
 *   8-byte (`count << 3`) `inverted_index` / spatial entries (vs 12-byte `* 0xc` in `MyGlobal`),
 *   bit-packed `EntryRoadNameStd` (`0x101249a4`, vs NUL-terminated C-strings at `0x1061f130` in
 *   `MyGlobal`), a `'2011-06-30'` SQLite cutoff, and lacks `FilePackReader` `.index` speller packs
 *   and EV `charge_station`.
 * - Host SQLite fusion & UI/consumer verification (static + live CERF `NavMapPluginMyGlobal.dll`):
 *   - SiriusXM TravelLink plugins maintain `/UserData/BaseLib.db` (15 tables), `p_MovieListings.db`
 *     (`movie_theater`, 7,529 rows), `p_EVChargeStation.db` (`charge_station`, 7,077 rows),
 *     `p_FuelPrices.db` (`fuel_station`, 127,661 rows recovered in `sync2/flash.bin`), and `p_LandWx.db`
 *     (`wx_area WHERE is_ski_area = 1`). `NavPlugin.dll` bridges Flash AS2 (`POIDetails*.swf` via
 *     `Plugins.NavPlugin` / `Desktop.exe` `0x00054330`/`0x00054b10`) using `EVM.dll` `0xd1xx` messages.
 *   - Exhaustive `.text` scan of `DynamicData` (`0x10613e10`, vtable `0x107ce89c`) shows getters
 *     `+0x34..+0x4c` (`CE`/`CI`/`CD`/`CF`/`CG`/`CH`/`CC`) are called ONLY by `0x10429310`
 *     (`DynPackAllGetters` -> `0x90`-byte struct) and `0x10613cc4` (copy). Its two callers are:
 *     (1) `0x10432328` -> `0x1014c1d0` -> `0x1014b710`, which reads only status (`1/2/3/4/5` -> UI
 *     flags `2/4/8/1/0x10`) and `obj+0xc` (ID for status `1`/`2`), leaving `CE`/`CI`/`CD`/`CF`/
 *     `CG`/`CH`/`CC` with no downstream Flash/SQLite/IPC reader in `NavMapPluginMyGlobal.dll`;
 *     (2) `0x1044c2e0` -> RB-tree `0x1044add8`, consumed by `0x1044c6b8` (`charge_station`:
 *     `obj+0xa` `region_id`, `obj+0xc` `station_id`), `0x1044d04c` (`fuel_station`: `obj+0xa`,
 *     `obj+0xc`), and `0x1044d9d8` (`movie_theater`: `obj+0x8` `state_id`, `obj+0xc` `theater_id`)
 *     — observed live in CERF (`0x444C3E10`, `0x442FD04C`, `0x442FC6B8`). Ski SQLite (`0x10018e74`
 *     -> `0x10018aa8` -> `0x1001acc0`/`0x1001ae7c`) queries `wx_area WHERE is_ski_area = 1`
 *     independently of `DynamicData`. (`0x10624a50` `"Dynamic Index Information"` is unrelated.)
 *   - `WideCityData` (`0x10627c58`) verified live in CERF on `"The Umstead Hotel and Spa"`:
 *     `0x10146924` -> `0x1042eccc` -> `0x1042ee00` -> `0x1042d094` -> `0x10627c58` -> `0x1042b194`
 *     seeking/reading `external.txt` (`34776` len `16` `"Utmost in Luxury"`, `33977` len `799`) and
 *     rendering `cityseekr` badge, rating stars, tagline, and check-in/out times (`0x10146d1c`
 *     `PremPOIDetDescInfo` has single BL caller `0x1007d434`).
 *   - Speller dispatch `0x10426f68` (called from `0x1040dd30` <- `0x1014e0a0`) selects `0`=nearby
 *     (`0x10426148`), `1`=instate (`0x104267a8` -> `0x1041b048`, verified live on NC state-level
 *     search reading `poi_in_state_speller_nauc.index`), `2`=phone (`0x10426ce8` -> `0x1041dfc4`,
 *     `NavHandler::GetPOIsByPhone`). `Adas_load` (`0x103c0418` -> `0x103c0214`) exits on 4-byte
 *     `0`-count stubs (`NA`/`K8`) and reads `record_count` + `record_count*4` offsets on F11 (`422,180`
 *     records live in CERF). `DSLoader.dll` gates `TMCClient.dll`/`DecryptFile.dll`/`TMCProvider.bin`
 *     on `NAV.Region` (`"EU"`/`"ANZ"` vs `"NA"` -> `SiriusDsr.dll`).
 */
public class PoiMasterRecord extends KaitaiStruct.ReadWrite {
    public static PoiMasterRecord fromFile(String fileName) throws IOException {
        return new PoiMasterRecord(new ByteBufferKaitaiStream(fileName));
    }
    public PoiMasterRecord() {
        this(null, null, null);
    }

    public PoiMasterRecord(KaitaiStream _io) {
        this(_io, null, null);
    }

    public PoiMasterRecord(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public PoiMasterRecord(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiMasterRecord _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.magic = this._io.readBytes(4);
        if (!(Arrays.equals(this.magic, new byte[] { -2, 68, 77, 84 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { -2, 68, 77, 84 }, this.magic, this._io, "/seq/0");
        }
        this.headerVersionWords = new ArrayList<Long>();
        for (int i = 0; i < 2; i++) {
            this.headerVersionWords.add(this._io.readU4le());
        }
        this.headerReservedWord = this._io.readU4le();
        this.headerPrefixBytes = this._io.readU4le();
        this.featureTableOffset = this._io.readU4le();
        this.footerOffset = this._io.readU4le();
        this.reservedZero = this._io.readU2le();
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.headerVersionWords.size(); i++) {
        }
        featureTable();
        if (this.featureTable != null) {
            this.featureTable._fetchInstances();
        }
        footerMd5();
        if (this.footerMd5 != null) {
        }
        primarySection();
        if (this.primarySection != null) {
            this.primarySection._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteFeatureTable = _enabledFeatureTable;
        _shouldWriteFooterMd5 = _enabledFooterMd5;
        _shouldWritePrimarySection = _enabledPrimarySection;
        this._io.writeBytes(this.magic);
        for (int i = 0; i < this.headerVersionWords.size(); i++) {
            this._io.writeU4le(this.headerVersionWords.get(((Number) (i)).intValue()));
        }
        this._io.writeU4le(this.headerReservedWord);
        this._io.writeU4le(this.headerPrefixBytes);
        this._io.writeU4le(this.featureTableOffset);
        this._io.writeU4le(this.footerOffset);
        this._io.writeU2le(this.reservedZero);
    }

    public void _check() {
        if (this.magic.length != 4)
            throw new ConsistencyError("magic", 4, this.magic.length);
        if (!(Arrays.equals(this.magic, new byte[] { -2, 68, 77, 84 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { -2, 68, 77, 84 }, this.magic, null, "/seq/0");
        }
        if (this.headerVersionWords.size() != 2)
            throw new ConsistencyError("header_version_words", 2, this.headerVersionWords.size());
        for (int i = 0; i < this.headerVersionWords.size(); i++) {
        }
        if (_enabledFeatureTable) {
            if (!Objects.equals(this.featureTable._root(), _root()))
                throw new ConsistencyError("feature_table", _root(), this.featureTable._root());
            if (!Objects.equals(this.featureTable._parent(), this))
                throw new ConsistencyError("feature_table", this, this.featureTable._parent());
        }
        if (_enabledFooterMd5) {
            if (this.footerMd5.length != 16)
                throw new ConsistencyError("footer_md5", 16, this.footerMd5.length);
        }
        if (_enabledPrimarySection) {
        }
        _dirty = false;
    }
    public static class AdminPair extends KaitaiStruct.ReadWrite {
        public static AdminPair fromFile(String fileName) throws IOException {
            return new AdminPair(new ByteBufferKaitaiStream(fileName));
        }
        public AdminPair() {
            this(null, null, null);
        }

        public AdminPair(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AdminPair(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public AdminPair(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.language = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            this.value = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes((this.language).getBytes(Charset.forName("UTF-8")));
            this._io.writeU1(0);
            this._io.writeBytes((this.value).getBytes(Charset.forName("UTF-8")));
            this._io.writeU1(0);
        }

        public void _check() {
            if (KaitaiStream.byteArrayIndexOf((this.language).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                throw new ConsistencyError("language", -1, KaitaiStream.byteArrayIndexOf((this.language).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            if (KaitaiStream.byteArrayIndexOf((this.value).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                throw new ConsistencyError("value", -1, KaitaiStream.byteArrayIndexOf((this.value).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            _dirty = false;
        }
        private String language;
        private String value;
        private PoiMasterRecord _root;
        private KaitaiStruct.ReadWrite _parent;
        public String language() { return language; }
        public void setLanguage(String _v) { _dirty = true; language = _v; }
        public String value() { return value; }
        public void setValue(String _v) { _dirty = true; value = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Airport Abbr (`0x01000000`, `AirportCodeV1Impl`): byte-aligned NUL-terminated IATA/FAA airport code.
     */
    public static class AirportAbbr extends KaitaiStruct.ReadWrite {
        public static AirportAbbr fromFile(String fileName) throws IOException {
            return new AirportAbbr(new ByteBufferKaitaiStream(fileName));
        }
        public AirportAbbr() {
            this(null, null, null);
        }

        public AirportAbbr(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AirportAbbr(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent) {
            this(_io, _parent, null);
        }

        public AirportAbbr(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.code = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.US_ASCII);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes((this.code).getBytes(Charset.forName("ASCII")));
            this._io.writeU1(0);
        }

        public void _check() {
            if (KaitaiStream.byteArrayIndexOf((this.code).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("code", -1, KaitaiStream.byteArrayIndexOf((this.code).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String code;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PoiRecordFrame _parent;
        public String code() { return code; }
        public void setCode(String _v) { _dirty = true; code = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PoiRecordFrame _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PoiRecordFrame _v) { _dirty = true; _parent = _v; }
    }
    public static class AttributeBitmapBook extends KaitaiStruct.ReadWrite {
        public static AttributeBitmapBook fromFile(String fileName) throws IOException {
            return new AttributeBitmapBook(new ByteBufferKaitaiStream(fileName));
        }
        public AttributeBitmapBook() {
            this(null, null, null);
        }

        public AttributeBitmapBook(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AttributeBitmapBook(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public AttributeBitmapBook(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rowCount = this._io.readU4le();
            this.rowWidthBytes = this._io.readU1();
            this.rows = new ArrayList<byte[]>();
            for (int i = 0; i < rowCount(); i++) {
                this.rows.add(this._io.readBytes(rowWidthBytes()));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.rows.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.rowCount);
            this._io.writeU1(this.rowWidthBytes);
            for (int i = 0; i < this.rows.size(); i++) {
                this._io.writeBytes(this.rows.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.rows.size() != rowCount())
                throw new ConsistencyError("rows", rowCount(), this.rows.size());
            for (int i = 0; i < this.rows.size(); i++) {
                if (this.rows.get(((Number) (i)).intValue()).length != rowWidthBytes())
                    throw new ConsistencyError("rows", rowWidthBytes(), this.rows.get(((Number) (i)).intValue()).length);
            }
            _dirty = false;
        }
        private Byte selectorByteWidth;
        public Byte selectorByteWidth() {
            if (this.selectorByteWidth != null)
                return this.selectorByteWidth;
            this.selectorByteWidth = ((Number) ((rowCount() <= 255 ? 1 : (rowCount() <= 65535 ? 2 : 4)))).byteValue();
            return this.selectorByteWidth;
        }
        public void _invalidateSelectorByteWidth() { this.selectorByteWidth = null; }
        private long rowCount;
        private int rowWidthBytes;
        private List<byte[]> rows;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        public long rowCount() { return rowCount; }
        public void setRowCount(long _v) { _dirty = true; rowCount = _v; }

        /**
         * Packed bytes per bitmap row; equals ceil(attribute_count / 8) (2 on A4/A12/K8).
         */
        public int rowWidthBytes() { return rowWidthBytes; }
        public void setRowWidthBytes(int _v) { _dirty = true; rowWidthBytes = _v; }
        public List<byte[]> rows() { return rows; }
        public void setRows(List<byte[]> _v) { _dirty = true; rows = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
    }
    public static class BatchRef extends KaitaiStruct.ReadWrite {
        public static BatchRef fromFile(String fileName) throws IOException {
            return new BatchRef(new ByteBufferKaitaiStream(fileName));
        }
        public BatchRef() {
            this(null, null, null);
        }

        public BatchRef(KaitaiStream _io) {
            this(_io, null, null);
        }

        public BatchRef(KaitaiStream _io, PoiMasterRecord.SpatialDirectory _parent) {
            this(_io, _parent, null);
        }

        public BatchRef(KaitaiStream _io, PoiMasterRecord.SpatialDirectory _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.minSpatialKey = this._io.readU4le();
            this.maxSpatialKey = this._io.readU4le();
            this.batchOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            batch();
            if (this.batch != null) {
                this.batch._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteBatch = _enabledBatch;
            this._io.writeU4le(this.minSpatialKey);
            this._io.writeU4le(this.maxSpatialKey);
            this._io.writeU4le(this.batchOffset);
        }

        public void _check() {
            if (_enabledBatch) {
                if (!Objects.equals(this.batch._root(), _root()))
                    throw new ConsistencyError("batch", _root(), this.batch._root());
                if (!Objects.equals(this.batch._parent(), this))
                    throw new ConsistencyError("batch", this, this.batch._parent());
            }
            _dirty = false;
        }
        private CompressedBatch batch;
        private boolean _shouldWriteBatch = false;
        private boolean _enabledBatch = true;
        public CompressedBatch batch() {
            if (_shouldWriteBatch)
                _writeBatch();
            if (this.batch != null)
                return this.batch;
            if (!_enabledBatch)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(batchOffset());
            this.batch = new CompressedBatch(io, this, _root);
            this.batch._read();
            io.seek(_pos);
            return this.batch;
        }
        public void setBatch(CompressedBatch _v) { _dirty = true; batch = _v; }
        public void setBatch_Enabled(boolean _v) { _dirty = true; _enabledBatch = _v; }

        private void _writeBatch() {
            _shouldWriteBatch = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(batchOffset());
            this.batch._write_Seq(io);
            io.seek(_pos);
        }
        private long minSpatialKey;
        private long maxSpatialKey;
        private long batchOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord.SpatialDirectory _parent;
        public long minSpatialKey() { return minSpatialKey; }
        public void setMinSpatialKey(long _v) { _dirty = true; minSpatialKey = _v; }
        public long maxSpatialKey() { return maxSpatialKey; }
        public void setMaxSpatialKey(long _v) { _dirty = true; maxSpatialKey = _v; }
        public long batchOffset() { return batchOffset; }
        public void setBatchOffset(long _v) { _dirty = true; batchOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.SpatialDirectory _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.SpatialDirectory _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Brand Icon (`0x01000000`, `0x1061b8b4`): byte-aligned icon count and u4 IDs.
     */
    public static class BrandIcon extends KaitaiStruct.ReadWrite {
        public static BrandIcon fromFile(String fileName) throws IOException {
            return new BrandIcon(new ByteBufferKaitaiStream(fileName));
        }
        public BrandIcon() {
            this(null, null, null);
        }

        public BrandIcon(KaitaiStream _io) {
            this(_io, null, null);
        }

        public BrandIcon(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent) {
            this(_io, _parent, null);
        }

        public BrandIcon(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = this._io.readU1();
            this.iconIds = new ArrayList<Long>();
            for (int i = 0; i < count(); i++) {
                this.iconIds.add(this._io.readU4le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.iconIds.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.count);
            for (int i = 0; i < this.iconIds.size(); i++) {
                this._io.writeU4le(this.iconIds.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.iconIds.size() != count())
                throw new ConsistencyError("icon_ids", count(), this.iconIds.size());
            for (int i = 0; i < this.iconIds.size(); i++) {
            }
            _dirty = false;
        }
        private int count;
        private List<Long> iconIds;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PoiRecordFrame _parent;
        public int count() { return count; }
        public void setCount(int _v) { _dirty = true; count = _v; }
        public List<Long> iconIds() { return iconIds; }
        public void setIconIds(List<Long> _v) { _dirty = true; iconIds = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PoiRecordFrame _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PoiRecordFrame _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Category Comp dictionary (`0x1063558c`): u2 byte length + 8-byte-symbol prefix_book (`u4 base`, `u1 residual_width`, `3x u1 zero`).
     */
    public static class CategoryDictionary extends KaitaiStruct.ReadWrite {
        public static CategoryDictionary fromFile(String fileName) throws IOException {
            return new CategoryDictionary(new ByteBufferKaitaiStream(fileName));
        }
        public CategoryDictionary() {
            this(null, null, null);
        }

        public CategoryDictionary(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CategoryDictionary(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public CategoryDictionary(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.bookBytes = this._io.readU2le();
            this._raw_book = this._io.readBytes(bookBytes());
            KaitaiStream _io__raw_book = new ByteBufferKaitaiStream(this._raw_book);
            this.book = new PrefixBook(_io__raw_book, this, _root, 8);
            this.book._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.book._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.bookBytes);
            final KaitaiStream _io__raw_book = new ByteBufferKaitaiStream(bookBytes());
            this._io.addChildStream(_io__raw_book);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookBytes()));
                final CategoryDictionary _this = this;
                _io__raw_book.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_book = _io__raw_book.toByteArray();
                        if (_this._raw_book.length != bookBytes())
                            throw new ConsistencyError("raw(book)", bookBytes(), _this._raw_book.length);
                        parent.writeBytes(_this._raw_book);
                    }
                });
            }
            this.book._write_Seq(_io__raw_book);
        }

        public void _check() {
            if (!Objects.equals(this.book._root(), _root()))
                throw new ConsistencyError("book", _root(), this.book._root());
            if (!Objects.equals(this.book._parent(), this))
                throw new ConsistencyError("book", this, this.book._parent());
            if (this.book.symbolWidth() != 8)
                throw new ConsistencyError("book", 8, this.book.symbolWidth());
            _dirty = false;
        }
        private int bookBytes;
        private PrefixBook book;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        private byte[] _raw_book;
        public int bookBytes() { return bookBytes; }
        public void setBookBytes(int _v) { _dirty = true; bookBytes = _v; }
        public PrefixBook book() { return book; }
        public void setBook(PrefixBook _v) { _dirty = true; book = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_book() { return _raw_book; }
        public void set_raw_Book(byte[] _v) { _dirty = true; _raw_book = _v; }
    }
    public static class CompressedBatch extends KaitaiStruct.ReadWrite {
        public static CompressedBatch fromFile(String fileName) throws IOException {
            return new CompressedBatch(new ByteBufferKaitaiStream(fileName));
        }
        public CompressedBatch() {
            this(null, null, null);
        }

        public CompressedBatch(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CompressedBatch(KaitaiStream _io, PoiMasterRecord.BatchRef _parent) {
            this(_io, _parent, null);
        }

        public CompressedBatch(KaitaiStream _io, PoiMasterRecord.BatchRef _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstResultKey = this._io.readU4le();
            this.lastResultKey = this._io.readU4le();
            this.bias = this._io.readS4le();
            this.shapeWord = this._io.readU4le();
            this.packedResiduals = this._io.readBytes((((Number) (interiorCount())).longValue() * ((Number) (residualWidth())).longValue() + ((long) 7)) / ((long) 8));
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.firstResultKey);
            this._io.writeU4le(this.lastResultKey);
            this._io.writeS4le(this.bias);
            this._io.writeU4le(this.shapeWord);
            this._io.writeBytes(this.packedResiduals);
        }

        public void _check() {
            if (this.packedResiduals.length != (((Number) (interiorCount())).longValue() * ((Number) (residualWidth())).longValue() + ((long) 7)) / ((long) 8))
                throw new ConsistencyError("packed_residuals", (((Number) (interiorCount())).longValue() * ((Number) (residualWidth())).longValue() + ((long) 7)) / ((long) 8), this.packedResiduals.length);
            _dirty = false;
        }
        private Integer interiorCount;
        public Integer interiorCount() {
            if (this.interiorCount != null)
                return this.interiorCount;
            this.interiorCount = ((Number) ((resultCount() > 2 ? resultCount() - 2 : 0))).intValue();
            return this.interiorCount;
        }
        public void _invalidateInteriorCount() { this.interiorCount = null; }
        private Integer residualWidth;
        public Integer residualWidth() {
            if (this.residualWidth != null)
                return this.residualWidth;
            this.residualWidth = ((Number) (shapeWord() & 255)).intValue();
            return this.residualWidth;
        }
        public void _invalidateResidualWidth() { this.residualWidth = null; }
        private Integer resultCount;
        public Integer resultCount() {
            if (this.resultCount != null)
                return this.resultCount;
            this.resultCount = ((Number) (shapeWord() >> 8 & 16777215)).intValue();
            return this.resultCount;
        }
        public void _invalidateResultCount() { this.resultCount = null; }
        private long firstResultKey;
        private long lastResultKey;
        private int bias;
        private long shapeWord;
        private byte[] packedResiduals;
        private PoiMasterRecord _root;
        private PoiMasterRecord.BatchRef _parent;
        public long firstResultKey() { return firstResultKey; }
        public void setFirstResultKey(long _v) { _dirty = true; firstResultKey = _v; }
        public long lastResultKey() { return lastResultKey; }
        public void setLastResultKey(long _v) { _dirty = true; lastResultKey = _v; }
        public int bias() { return bias; }
        public void setBias(int _v) { _dirty = true; bias = _v; }
        public long shapeWord() { return shapeWord; }
        public void setShapeWord(long _v) { _dirty = true; shapeWord = _v; }

        /**
         * MSB-first `residual_width`-bit residuals for interior slots `i = 1..result_count-2`:
         * `result[i] = first_result_key + floor((last_result_key - first_result_key) / (result_count - 1)) * i - bias - residual[i - 1]`.
         */
        public byte[] packedResiduals() { return packedResiduals; }
        public void setPackedResiduals(byte[] _v) { _dirty = true; packedResiduals = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.BatchRef _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.BatchRef _v) { _dirty = true; _parent = _v; }
    }

    /**
     * DataVendor (`0x01000000`, `0x105fb494`, NAUC only): byte-aligned u2 vendor bitmask.
     */
    public static class DataVendor extends KaitaiStruct.ReadWrite {
        public static DataVendor fromFile(String fileName) throws IOException {
            return new DataVendor(new ByteBufferKaitaiStream(fileName));
        }
        public DataVendor() {
            this(null, null, null);
        }

        public DataVendor(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DataVendor(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent) {
            this(_io, _parent, null);
        }

        public DataVendor(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.mask = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.mask);
        }

        public void _check() {
            _dirty = false;
        }
        private Boolean e85;
        public Boolean e85() {
            if (this.e85 != null)
                return this.e85;
            this.e85 = (mask() & 64) != 0;
            return this.e85;
        }
        public void _invalidateE85() { this.e85 = null; }
        private Boolean elec;
        public Boolean elec() {
            if (this.elec != null)
                return this.elec;
            this.elec = (mask() & 128) != 0;
            return this.elec;
        }
        public void _invalidateElec() { this.elec = null; }
        private Boolean jiwire;
        public Boolean jiwire() {
            if (this.jiwire != null)
                return this.jiwire;
            this.jiwire = (mask() & 32) != 0;
            return this.jiwire;
        }
        public void _invalidateJiwire() { this.jiwire = null; }
        private Boolean michelin;
        public Boolean michelin() {
            if (this.michelin != null)
                return this.michelin;
            this.michelin = (mask() & 256) != 0;
            return this.michelin;
        }
        public void _invalidateMichelin() { this.michelin = null; }
        private Boolean navteq;
        public Boolean navteq() {
            if (this.navteq != null)
                return this.navteq;
            this.navteq = (mask() & 2) != 0;
            return this.navteq;
        }
        public void _invalidateNavteq() { this.navteq = null; }
        private Boolean sirius;
        public Boolean sirius() {
            if (this.sirius != null)
                return this.sirius;
            this.sirius = (mask() & 4) != 0;
            return this.sirius;
        }
        public void _invalidateSirius() { this.sirius = null; }
        private Boolean teleatlas;
        public Boolean teleatlas() {
            if (this.teleatlas != null)
                return this.teleatlas;
            this.teleatlas = (mask() & 1) != 0;
            return this.teleatlas;
        }
        public void _invalidateTeleatlas() { this.teleatlas = null; }
        private Boolean tennis;
        public Boolean tennis() {
            if (this.tennis != null)
                return this.tennis;
            this.tennis = (mask() & 16) != 0;
            return this.tennis;
        }
        public void _invalidateTennis() { this.tennis = null; }
        private Boolean wbc;
        public Boolean wbc() {
            if (this.wbc != null)
                return this.wbc;
            this.wbc = (mask() & 512) != 0;
            return this.wbc;
        }
        public void _invalidateWbc() { this.wbc = null; }
        private Boolean wcities;
        public Boolean wcities() {
            if (this.wcities != null)
                return this.wcities;
            this.wcities = (mask() & 8) != 0;
            return this.wcities;
        }
        public void _invalidateWcities() { this.wcities = null; }
        private int mask;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PoiRecordFrame _parent;
        public int mask() { return mask; }
        public void setMask(int _v) { _dirty = true; mask = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PoiRecordFrame _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PoiRecordFrame _v) { _dirty = true; _parent = _v; }
    }
    public static class DescriptorTable extends KaitaiStruct.ReadWrite {
        public DescriptorTable(int derivedCount) {
            this(null, null, null, derivedCount);
        }

        public DescriptorTable(KaitaiStream _io, int derivedCount) {
            this(_io, null, null, derivedCount);
        }

        public DescriptorTable(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, int derivedCount) {
            this(_io, _parent, null, derivedCount);
        }

        public DescriptorTable(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root, int derivedCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.derivedCount = derivedCount;
        }
        public void _read() {
            this.prefixCount = this._io.readU1();
            this.entries = new ArrayList<SectionDescriptor>();
            for (int i = 0; i < derivedCount(); i++) {
                SectionDescriptor _t_entries = new SectionDescriptor(this._io, this, _root);
                try {
                    _t_entries._read();
                } finally {
                    this.entries.add(_t_entries);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.prefixCount);
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.entries.size() != derivedCount())
                throw new ConsistencyError("entries", derivedCount(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int prefixCount;
        private List<SectionDescriptor> entries;
        private int derivedCount;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        public int prefixCount() { return prefixCount; }
        public void setPrefixCount(int _v) { _dirty = true; prefixCount = _v; }
        public List<SectionDescriptor> entries() { return entries; }
        public void setEntries(List<SectionDescriptor> _v) { _dirty = true; entries = _v; }
        public int derivedCount() { return derivedCount; }
        public void setDerivedCount(int _v) { _dirty = true; derivedCount = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
    }

    /**
     * DynamicData (`0x01000000`, `0x10613e10`, NAUC only; `161,575` records on A4,
     * `184,269` on A12): byte-aligned u2 byte length + u1 presence mask + fields.
     * 100% scan observed masks: `0xc0` (1,347 A4 / 14,566 A12), `0xc8` (152,780 A4 /
     * 160,738 A12), `0xd5` (100 A4 / 100 A12), `0xd7` (23 A4 / 23 A12), `0xe0`
     * (7,325 A4 / 8,842 A12).
     */
    public static class DynamicData extends KaitaiStruct.ReadWrite {
        public static DynamicData fromFile(String fileName) throws IOException {
            return new DynamicData(new ByteBufferKaitaiStream(fileName));
        }
        public DynamicData() {
            this(null, null, null);
        }

        public DynamicData(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DynamicData(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public DynamicData(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.byteLength = this._io.readU2le();
            this._raw_body = this._io.readBytes(byteLength());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new DynamicDataBody(_io__raw_body, this, _root);
            this.body._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.body._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.byteLength);
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(byteLength());
            this._io.addChildStream(_io__raw_body);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (byteLength()));
                final DynamicData _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != byteLength())
                            throw new ConsistencyError("raw(body)", byteLength(), _this._raw_body.length);
                        parent.writeBytes(_this._raw_body);
                    }
                });
            }
            this.body._write_Seq(_io__raw_body);
        }

        public void _check() {
            if (!Objects.equals(this.body._root(), _root()))
                throw new ConsistencyError("body", _root(), this.body._root());
            if (!Objects.equals(this.body._parent(), this))
                throw new ConsistencyError("body", this, this.body._parent());
            _dirty = false;
        }
        private int byteLength;
        private DynamicDataBody body;
        private PoiMasterRecord _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_body;
        public int byteLength() { return byteLength; }
        public void setByteLength(int _v) { _dirty = true; byteLength = _v; }
        public DynamicDataBody body() { return body; }
        public void setBody(DynamicDataBody _v) { _dirty = true; body = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }

    /**
     * Verified against binary reader `0x10613e10`, XML parser `0x106140d4`, vtable
     * `0x107ce89c` (`0x10613730`..`0x10613924`), pack helper `0x10429310` (callers `0x10432328` ->
     * UI `0x1014b710`, and `0x1044c2e0` -> RB-tree `0x1044add8`), SQLite queries (`0x1077b5b8`
     * `movie_theater`, `0x1077b308` `fuel_station`, `0x1077b038` `charge_station`), and attribute
     * descriptor table `0x10662178..0x10662354`. Exhaustive getter scan confirms `0x10429310` and
     * `0x10613cc4` are the sole callers of getters `+0x34..+0x4c` (`CE`/`CI`/`CD`/`CF`/`CG`/`CH`/
     * `CC`), and downstream `0x1014b710` / `0x1044c6b8` / `0x1044d04c` / `0x1044d9d8` read only
     * status, `obj+0x8` (`movie_theater`), `obj+0xa` (`fuel_station`/`charge_station`), and `obj+0xc`
     * (all three) — `CE`/`CI`/`CD`/`CF`/`CG`/`CH`/`CC` have no downstream Flash/SQLite/IPC reader in
     * `NavMapPluginMyGlobal.dll`. Verified live in CERF (`DynamicData_read` `0x444C3E10`, `fuel_station`
     * `0x442FD04C`, `charge_station` `0x442FC6B8`).
     * `0x10613e10` reads bits `7..1` (`161,575` records on A4, `184,271` on A12, `0` on K8); bit 0
     * (`0x01`) consumes 0 payload bytes and appears exclusively on all `123` Ski resort records
     * (`100` `0xd5` + `23` `0xd7` on both A4 & A12). Token 1 (`CB`, `0x104200a8..0x10420148`) packs
     * `([31:30] kind | [29:16] hi14 region/state | [15:0] lo16 id)` (`1`=fuel -> `fuel_station`,
     * `2`=movie -> `movie_theater`, `3`=charge -> `charge_station`) dispatched by `0x1044f6a8` with
     * OTA `datetime(received) >= datetime('2012-04-20')` (`'2011-06-30'` in `MyEarly`).
     */
    public static class DynamicDataBody extends KaitaiStruct.ReadWrite {
        public static DynamicDataBody fromFile(String fileName) throws IOException {
            return new DynamicDataBody(new ByteBufferKaitaiStream(fileName));
        }
        public DynamicDataBody() {
            this(null, null, null);
        }

        public DynamicDataBody(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DynamicDataBody(KaitaiStream _io, PoiMasterRecord.DynamicData _parent) {
            this(_io, _parent, null);
        }

        public DynamicDataBody(KaitaiStream _io, PoiMasterRecord.DynamicData _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.presenceMask = this._io.readU1();
            if ((presenceMask() & 128) != 0) {
                this.bit7Word = this._io.readU4le();
            }
            if ((presenceMask() & 128) != 0) {
                this.bit7U16A = this._io.readU2le();
            }
            if ((presenceMask() & 128) != 0) {
                this.bit7U16B = this._io.readU2le();
            }
            if ((presenceMask() & 64) != 0) {
                this.bit6Word = this._io.readU4le();
            }
            if ((presenceMask() & 32) != 0) {
                this.bit5Word = this._io.readU4le();
            }
            if ((presenceMask() & 16) != 0) {
                this.bit4StrA = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            if ((presenceMask() & 8) != 0) {
                this.bit3Str = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            if ((presenceMask() & 4) != 0) {
                this.bit2Str = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            if ((presenceMask() & 2) != 0) {
                this.bit1Str = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            if ((presenceMask() & 16) != 0) {
                this.bit4StrB = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if ((presenceMask() & 128) != 0) {
            }
            if ((presenceMask() & 128) != 0) {
            }
            if ((presenceMask() & 128) != 0) {
            }
            if ((presenceMask() & 64) != 0) {
            }
            if ((presenceMask() & 32) != 0) {
            }
            if ((presenceMask() & 16) != 0) {
            }
            if ((presenceMask() & 8) != 0) {
            }
            if ((presenceMask() & 4) != 0) {
            }
            if ((presenceMask() & 2) != 0) {
            }
            if ((presenceMask() & 16) != 0) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.presenceMask);
            if ((presenceMask() & 128) != 0) {
                this._io.writeU4le(this.bit7Word);
            }
            if ((presenceMask() & 128) != 0) {
                this._io.writeU2le(this.bit7U16A);
            }
            if ((presenceMask() & 128) != 0) {
                this._io.writeU2le(this.bit7U16B);
            }
            if ((presenceMask() & 64) != 0) {
                this._io.writeU4le(this.bit6Word);
            }
            if ((presenceMask() & 32) != 0) {
                this._io.writeU4le(this.bit5Word);
            }
            if ((presenceMask() & 16) != 0) {
                this._io.writeBytes((this.bit4StrA).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if ((presenceMask() & 8) != 0) {
                this._io.writeBytes((this.bit3Str).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if ((presenceMask() & 4) != 0) {
                this._io.writeBytes((this.bit2Str).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if ((presenceMask() & 2) != 0) {
                this._io.writeBytes((this.bit1Str).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if ((presenceMask() & 16) != 0) {
                this._io.writeBytes((this.bit4StrB).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
        }

        public void _check() {
            if ((presenceMask() & 128) != 0) {
            }
            if ((presenceMask() & 128) != 0) {
            }
            if ((presenceMask() & 128) != 0) {
            }
            if ((presenceMask() & 64) != 0) {
            }
            if ((presenceMask() & 32) != 0) {
            }
            if ((presenceMask() & 16) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit4StrA).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit4_str_a", -1, KaitaiStream.byteArrayIndexOf((this.bit4StrA).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if ((presenceMask() & 8) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit3Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit3_str", -1, KaitaiStream.byteArrayIndexOf((this.bit3Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if ((presenceMask() & 4) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit2Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit2_str", -1, KaitaiStream.byteArrayIndexOf((this.bit2Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if ((presenceMask() & 2) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit1Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit1_str", -1, KaitaiStream.byteArrayIndexOf((this.bit1Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if ((presenceMask() & 16) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit4StrB).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit4_str_b", -1, KaitaiStream.byteArrayIndexOf((this.bit4StrB).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        private Boolean hasBit0Flag;

        /**
         * Bit 0 (`0x01`) is unread by `0x10613e10` (`0` inline bytes), yet flags `p_LandWx.db!wx_area.is_ski_area = 1` on all `123` Ski resort (`cat=140`) records (`100` `0xd5` + `23` `0xd7`) and `0` non-Ski records on both A4 & A12 (`SkiPOISearchResultParser` `0x107f1934` has no static xrefs; runtime ski queries `wx_area WHERE is_ski_area = 1` directly via SQL at `0x10677e90`/`0x10678010`).
         */
        public Boolean hasBit0Flag() {
            if (this.hasBit0Flag != null)
                return this.hasBit0Flag;
            this.hasBit0Flag = (presenceMask() & 1) != 0;
            return this.hasBit0Flag;
        }
        public void _invalidateHasBit0Flag() { this.hasBit0Flag = null; }
        private int presenceMask;
        private Long bit7Word;
        private Integer bit7U16A;
        private Integer bit7U16B;
        private Long bit6Word;
        private Long bit5Word;
        private String bit4StrA;
        private String bit3Str;
        private String bit2Str;
        private String bit1Str;
        private String bit4StrB;
        private PoiMasterRecord _root;
        private PoiMasterRecord.DynamicData _parent;
        public int presenceMask() { return presenceMask; }
        public void setPresenceMask(int _v) { _dirty = true; presenceMask = _v; }

        /**
         * XML tag `CB` subfield 1 -> obj+0xc; SQLite station/theater primary key (`0xffffffff` on `0xd5`/`0xd7` ski).
         */
        public Long bit7Word() { return bit7Word; }
        public void setBit7Word(Long _v) { _dirty = true; bit7Word = _v; }

        /**
         * XML tag `CB` subfield 2 -> obj+0x8; 1-based alphabetical US state ID on `0xe0` movies & `0xd5`/`0xd7` ski (`2`=AK, `5`=CA, `29`=NH, `47`=WA), `0xffff` on fuel/EV (`0xc0`/`0xc8`).
         */
        public Integer bit7U16A() { return bit7U16A; }
        public void setBit7U16A(Integer _v) { _dirty = true; bit7U16A = _v; }

        /**
         * XML tag `CB` subfield 3 -> obj+0xa; feed/region ID on fuel/EV (`0xc0`/`0xc8`), `p_LandWx.db!wx_area.area_id` (`123/123` match on `(state_id, area_id)`) on ski (`0xd5`/`0xd7`), `0xffff` on movies (`0xe0`).
         */
        public Integer bit7U16B() { return bit7U16B; }
        public void setBit7U16B(Integer _v) { _dirty = true; bit7U16B = _v; }

        /**
         * XML tag `CI` (`DynamicIndex` at `0x1066231c`) -> obj+0x2c; compile-time SiriusXM SQLite row `version` snapshot (`122/123` exact `wx_area.version`, `22/25` `movie_theater.version`, `12/23` `fuel_station.version`; packed into `+0x28` by `0x10429310`, no runtime SQLite consumer).
         */
        public Long bit6Word() { return bit6Word; }
        public void setBit6Word(Long _v) { _dirty = true; bit6Word = _v; }

        /**
         * XML tag `CC` (`Active` at `0x10662178`) -> obj+0xa0 (`0`/`1` flag in `0xe0` movie theater records: `{1: 6248, 0: 1077}` on A4, `{1: 5885, 0: 2957}` on A12).
         */
        public Long bit5Word() { return bit5Word; }
        public void setBit5Word(Long _v) { _dirty = true; bit5Word = _v; }

        /**
         * XML tag `CF` (`Distance` at `0x1066222c`) -> obj+0x4c (converted to float64 via `0x10038304` in `0x106138b0`; miles from ski resort to nearest `bit4_str_b` ICAO weather station in `0xd5`/`0xd7`).
         */
        public String bit4StrA() { return bit4StrA; }
        public void setBit4StrA(String _v) { _dirty = true; bit4StrA = _v; }

        /**
         * XML tag `CE` (`Brand` at `0x106621f0`) -> obj+0x10 (fuel brand or EV charging network name in `0xc8`, e.g. `SHELL`, `ChargePoint Network`, `Tesla Destination`).
         */
        public String bit3Str() { return bit3Str; }
        public void setBit3Str(String _v) { _dirty = true; bit3Str = _v; }

        /**
         * XML tag `CD` (`Bits` at `0x106621b4`) -> obj+0x30 (12-bit ASCII binary string `f"{bit7_u16_a:06b}{bit7_u16_b:06b}"` in `0xd5`/`0xd7` ski records).
         */
        public String bit2Str() { return bit2Str; }
        public void setBit2Str(String _v) { _dirty = true; bit2Str = _v; }

        /**
         * XML tag `CG` (`Fcast` at `0x10662268`) -> obj+0x68 (forecast display city/location string in `0xd7` ski records, e.g. `Crescent Lake, OR`).
         */
        public String bit1Str() { return bit1Str; }
        public void setBit1Str(String _v) { _dirty = true; bit1Str = _v; }

        /**
         * XML tag `CH` (`Icao` at `0x106622a4`) -> obj+0x84 (read after bits 3..1; nearest METAR/ICAO weather station code in `0xd5`/`0xd7`, e.g. `KRDM`, `KTRK`).
         */
        public String bit4StrB() { return bit4StrB; }
        public void setBit4StrB(String _v) { _dirty = true; bit4StrB = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.DynamicData _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.DynamicData _v) { _dirty = true; _parent = _v; }
    }

    /**
     * EU Multi Language Admin Area (`0x01000000`, `0x10612780`): byte-aligned country + 3 language/name lists.
     */
    public static class EuAdminArea extends KaitaiStruct.ReadWrite {
        public static EuAdminArea fromFile(String fileName) throws IOException {
            return new EuAdminArea(new ByteBufferKaitaiStream(fileName));
        }
        public EuAdminArea() {
            this(null, null, null);
        }

        public EuAdminArea(KaitaiStream _io) {
            this(_io, null, null);
        }

        public EuAdminArea(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent) {
            this(_io, _parent, null);
        }

        public EuAdminArea(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.countLevel0 = this._io.readU1();
            this.countLevel1 = this._io.readU1();
            this.countLevel2 = this._io.readU1();
            this.country = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            this.level0 = new ArrayList<AdminPair>();
            for (int i = 0; i < countLevel0(); i++) {
                AdminPair _t_level0 = new AdminPair(this._io, this, _root);
                try {
                    _t_level0._read();
                } finally {
                    this.level0.add(_t_level0);
                }
            }
            this.level1 = new ArrayList<AdminPair>();
            for (int i = 0; i < countLevel1(); i++) {
                AdminPair _t_level1 = new AdminPair(this._io, this, _root);
                try {
                    _t_level1._read();
                } finally {
                    this.level1.add(_t_level1);
                }
            }
            this.level2 = new ArrayList<AdminPair>();
            for (int i = 0; i < countLevel2(); i++) {
                AdminPair _t_level2 = new AdminPair(this._io, this, _root);
                try {
                    _t_level2._read();
                } finally {
                    this.level2.add(_t_level2);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.level0.size(); i++) {
                this.level0.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.level1.size(); i++) {
                this.level1.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.level2.size(); i++) {
                this.level2.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.countLevel0);
            this._io.writeU1(this.countLevel1);
            this._io.writeU1(this.countLevel2);
            this._io.writeBytes((this.country).getBytes(Charset.forName("UTF-8")));
            this._io.writeU1(0);
            for (int i = 0; i < this.level0.size(); i++) {
                this.level0.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.level1.size(); i++) {
                this.level1.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.level2.size(); i++) {
                this.level2.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (KaitaiStream.byteArrayIndexOf((this.country).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                throw new ConsistencyError("country", -1, KaitaiStream.byteArrayIndexOf((this.country).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            if (this.level0.size() != countLevel0())
                throw new ConsistencyError("level0", countLevel0(), this.level0.size());
            for (int i = 0; i < this.level0.size(); i++) {
                if (!Objects.equals(this.level0.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("level0", _root(), this.level0.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.level0.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("level0", this, this.level0.get(((Number) (i)).intValue())._parent());
            }
            if (this.level1.size() != countLevel1())
                throw new ConsistencyError("level1", countLevel1(), this.level1.size());
            for (int i = 0; i < this.level1.size(); i++) {
                if (!Objects.equals(this.level1.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("level1", _root(), this.level1.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.level1.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("level1", this, this.level1.get(((Number) (i)).intValue())._parent());
            }
            if (this.level2.size() != countLevel2())
                throw new ConsistencyError("level2", countLevel2(), this.level2.size());
            for (int i = 0; i < this.level2.size(); i++) {
                if (!Objects.equals(this.level2.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("level2", _root(), this.level2.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.level2.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("level2", this, this.level2.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int countLevel0;
        private int countLevel1;
        private int countLevel2;
        private String country;
        private List<AdminPair> level0;
        private List<AdminPair> level1;
        private List<AdminPair> level2;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PoiRecordFrame _parent;
        public int countLevel0() { return countLevel0; }
        public void setCountLevel0(int _v) { _dirty = true; countLevel0 = _v; }
        public int countLevel1() { return countLevel1; }
        public void setCountLevel1(int _v) { _dirty = true; countLevel1 = _v; }
        public int countLevel2() { return countLevel2; }
        public void setCountLevel2(int _v) { _dirty = true; countLevel2 = _v; }
        public String country() { return country; }
        public void setCountry(String _v) { _dirty = true; country = _v; }
        public List<AdminPair> level0() { return level0; }
        public void setLevel0(List<AdminPair> _v) { _dirty = true; level0 = _v; }
        public List<AdminPair> level1() { return level1; }
        public void setLevel1(List<AdminPair> _v) { _dirty = true; level1 = _v; }
        public List<AdminPair> level2() { return level2; }
        public void setLevel2(List<AdminPair> _v) { _dirty = true; level2 = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PoiRecordFrame _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PoiRecordFrame _v) { _dirty = true; _parent = _v; }
    }
    public static class FeatureVectorHeader extends KaitaiStruct.ReadWrite {
        public static FeatureVectorHeader fromFile(String fileName) throws IOException {
            return new FeatureVectorHeader(new ByteBufferKaitaiStream(fileName));
        }
        public FeatureVectorHeader() {
            this(null, null, null);
        }

        public FeatureVectorHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FeatureVectorHeader(KaitaiStream _io, PoiMasterRecord.PfSectionRoot _parent) {
            this(_io, _parent, null);
        }

        public FeatureVectorHeader(KaitaiStream _io, PoiMasterRecord.PfSectionRoot _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.attributeCount = this._io.readU1();
            this.bitmapBookOffset = this._io.readU4le();
            this.descriptorsPrefixOffset = this._io.readU4le();
            this.namesPrefixOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            actualAddressDict();
            if (this.actualAddressDict != null) {
                this.actualAddressDict._fetchInstances();
            }
            bitmapBook();
            if (this.bitmapBook != null) {
                this.bitmapBook._fetchInstances();
            }
            categoryCompDict();
            if (this.categoryCompDict != null) {
                this.categoryCompDict._fetchInstances();
            }
            categoryCompIndex();
            if (this.categoryCompIndex != null) {
                this.categoryCompIndex._fetchInstances();
            }
            descriptors();
            if (this.descriptors != null) {
                this.descriptors._fetchInstances();
            }
            entryRoadDict();
            if (this.entryRoadDict != null) {
                this.entryRoadDict._fetchInstances();
            }
            instateCatDict();
            if (this.instateCatDict != null) {
                this.instateCatDict._fetchInstances();
            }
            instateCatIndex();
            if (this.instateCatIndex != null) {
                this.instateCatIndex._fetchInstances();
            }
            multiNewNameDict();
            if (this.multiNewNameDict != null) {
                this.multiNewNameDict._fetchInstances();
            }
            names();
            if (this.names != null) {
                this.names._fetchInstances();
            }
            wideCityDict();
            if (this.wideCityDict != null) {
                this.wideCityDict._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteActualAddressDict = _enabledActualAddressDict;
            _shouldWriteBitmapBook = _enabledBitmapBook;
            _shouldWriteCategoryCompDict = _enabledCategoryCompDict;
            _shouldWriteCategoryCompIndex = _enabledCategoryCompIndex;
            _shouldWriteDescriptors = _enabledDescriptors;
            _shouldWriteEntryRoadDict = _enabledEntryRoadDict;
            _shouldWriteInstateCatDict = _enabledInstateCatDict;
            _shouldWriteInstateCatIndex = _enabledInstateCatIndex;
            _shouldWriteMultiNewNameDict = _enabledMultiNewNameDict;
            _shouldWriteNames = _enabledNames;
            _shouldWriteWideCityDict = _enabledWideCityDict;
            this._io.writeU1(this.attributeCount);
            this._io.writeU4le(this.bitmapBookOffset);
            this._io.writeU4le(this.descriptorsPrefixOffset);
            this._io.writeU4le(this.namesPrefixOffset);
        }

        public void _check() {
            if (_enabledActualAddressDict) {
            }
            if (_enabledBitmapBook) {
                if (!Objects.equals(this.bitmapBook._root(), _root()))
                    throw new ConsistencyError("bitmap_book", _root(), this.bitmapBook._root());
                if (!Objects.equals(this.bitmapBook._parent(), this))
                    throw new ConsistencyError("bitmap_book", this, this.bitmapBook._parent());
            }
            if (_enabledCategoryCompDict) {
            }
            if (_enabledCategoryCompIndex) {
            }
            if (_enabledDescriptors) {
                if (!Objects.equals(this.descriptors._root(), _root()))
                    throw new ConsistencyError("descriptors", _root(), this.descriptors._root());
                if (!Objects.equals(this.descriptors._parent(), this))
                    throw new ConsistencyError("descriptors", this, this.descriptors._parent());
                if (this.descriptors.derivedCount() != descriptorCountComputed())
                    throw new ConsistencyError("descriptors", descriptorCountComputed(), this.descriptors.derivedCount());
            }
            if (_enabledEntryRoadDict) {
            }
            if (_enabledInstateCatDict) {
            }
            if (_enabledInstateCatIndex) {
            }
            if (_enabledMultiNewNameDict) {
            }
            if (_enabledNames) {
                if (!Objects.equals(this.names._root(), _root()))
                    throw new ConsistencyError("names", _root(), this.names._root());
                if (!Objects.equals(this.names._parent(), this))
                    throw new ConsistencyError("names", this, this.names._parent());
                if (this.names.entryCount() != ((Number) (attributeCount())).intValue())
                    throw new ConsistencyError("names", ((Number) (attributeCount())).intValue(), this.names.entryCount());
            }
            if (_enabledWideCityDict) {
            }
            _dirty = false;
        }
        private Integer actualAddressDescIndex;
        public Integer actualAddressDescIndex() {
            if (this.actualAddressDescIndex != null)
                return this.actualAddressDescIndex;
            this.actualAddressDescIndex = ((Number) ((isNauc() ? ((int) 9) : ((int) 8)))).intValue();
            return this.actualAddressDescIndex;
        }
        public void _invalidateActualAddressDescIndex() { this.actualAddressDescIndex = null; }
        private PhraseDictionary5 actualAddressDict;
        private boolean _shouldWriteActualAddressDict = false;
        private boolean _enabledActualAddressDict = true;

        /**
         * Descriptor 9 (NAUC) / 8 (ANZ) ("Actual Address" v0x03010000) 5-book dictionary.
         */
        public PhraseDictionary5 actualAddressDict() {
            if (_shouldWriteActualAddressDict)
                _writeActualAddressDict();
            if (this.actualAddressDict != null)
                return this.actualAddressDict;
            if (!_enabledActualAddressDict)
                return null;
            if ( ((descriptorCountComputed() > actualAddressDescIndex()) && (descriptors().entries().get(((Number) (actualAddressDescIndex())).intValue()).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (actualAddressDescIndex())).intValue()).primaryOffset());
                this.actualAddressDict = new PhraseDictionary5(io, this, _root);
                this.actualAddressDict._read();
                io.seek(_pos);
            }
            return this.actualAddressDict;
        }
        public void setActualAddressDict(PhraseDictionary5 _v) { _dirty = true; actualAddressDict = _v; }
        public void setActualAddressDict_Enabled(boolean _v) { _dirty = true; _enabledActualAddressDict = _v; }

        private void _writeActualAddressDict() {
            _shouldWriteActualAddressDict = false;
            if ( ((descriptorCountComputed() > actualAddressDescIndex()) && (descriptors().entries().get(((Number) (actualAddressDescIndex())).intValue()).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (actualAddressDescIndex())).intValue()).primaryOffset());
                if (!Objects.equals(this.actualAddressDict._root(), _root()))
                    throw new ConsistencyError("actual_address_dict", _root(), this.actualAddressDict._root());
                if (!Objects.equals(this.actualAddressDict._parent(), this))
                    throw new ConsistencyError("actual_address_dict", this, this.actualAddressDict._parent());
                this.actualAddressDict._write_Seq(io);
                io.seek(_pos);
            }
        }
        private AttributeBitmapBook bitmapBook;
        private boolean _shouldWriteBitmapBook = false;
        private boolean _enabledBitmapBook = true;
        public AttributeBitmapBook bitmapBook() {
            if (_shouldWriteBitmapBook)
                _writeBitmapBook();
            if (this.bitmapBook != null)
                return this.bitmapBook;
            if (!_enabledBitmapBook)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(bitmapBookOffset());
            this.bitmapBook = new AttributeBitmapBook(io, this, _root);
            this.bitmapBook._read();
            io.seek(_pos);
            return this.bitmapBook;
        }
        public void setBitmapBook(AttributeBitmapBook _v) { _dirty = true; bitmapBook = _v; }
        public void setBitmapBook_Enabled(boolean _v) { _dirty = true; _enabledBitmapBook = _v; }

        private void _writeBitmapBook() {
            _shouldWriteBitmapBook = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(bitmapBookOffset());
            this.bitmapBook._write_Seq(io);
            io.seek(_pos);
        }
        private CategoryDictionary categoryCompDict;
        private boolean _shouldWriteCategoryCompDict = false;
        private boolean _enabledCategoryCompDict = true;

        /**
         * Descriptor 7 ("Category Comp" v0x01000000) prefix book dictionary.
         */
        public CategoryDictionary categoryCompDict() {
            if (_shouldWriteCategoryCompDict)
                _writeCategoryCompDict();
            if (this.categoryCompDict != null)
                return this.categoryCompDict;
            if (!_enabledCategoryCompDict)
                return null;
            if ( ((descriptorCountComputed() > 7) && (descriptors().entries().get(((int) 7)).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 7)).primaryOffset());
                this.categoryCompDict = new CategoryDictionary(io, this, _root);
                this.categoryCompDict._read();
                io.seek(_pos);
            }
            return this.categoryCompDict;
        }
        public void setCategoryCompDict(CategoryDictionary _v) { _dirty = true; categoryCompDict = _v; }
        public void setCategoryCompDict_Enabled(boolean _v) { _dirty = true; _enabledCategoryCompDict = _v; }

        private void _writeCategoryCompDict() {
            _shouldWriteCategoryCompDict = false;
            if ( ((descriptorCountComputed() > 7) && (descriptors().entries().get(((int) 7)).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 7)).primaryOffset());
                if (!Objects.equals(this.categoryCompDict._root(), _root()))
                    throw new ConsistencyError("category_comp_dict", _root(), this.categoryCompDict._root());
                if (!Objects.equals(this.categoryCompDict._parent(), this))
                    throw new ConsistencyError("category_comp_dict", this, this.categoryCompDict._parent());
                this.categoryCompDict._write_Seq(io);
                io.seek(_pos);
            }
        }
        private InvertedIndex categoryCompIndex;
        private boolean _shouldWriteCategoryCompIndex = false;
        private boolean _enabledCategoryCompIndex = true;

        /**
         * Descriptor 7 ("Category Comp") global category-to-POI inverted index.
         */
        public InvertedIndex categoryCompIndex() {
            if (_shouldWriteCategoryCompIndex)
                _writeCategoryCompIndex();
            if (this.categoryCompIndex != null)
                return this.categoryCompIndex;
            if (!_enabledCategoryCompIndex)
                return null;
            if ( ((descriptorCountComputed() > 7) && (descriptors().entries().get(((int) 7)).secondaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 7)).secondaryOffset());
                this.categoryCompIndex = new InvertedIndex(io, this, _root);
                this.categoryCompIndex._read();
                io.seek(_pos);
            }
            return this.categoryCompIndex;
        }
        public void setCategoryCompIndex(InvertedIndex _v) { _dirty = true; categoryCompIndex = _v; }
        public void setCategoryCompIndex_Enabled(boolean _v) { _dirty = true; _enabledCategoryCompIndex = _v; }

        private void _writeCategoryCompIndex() {
            _shouldWriteCategoryCompIndex = false;
            if ( ((descriptorCountComputed() > 7) && (descriptors().entries().get(((int) 7)).secondaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 7)).secondaryOffset());
                if (!Objects.equals(this.categoryCompIndex._root(), _root()))
                    throw new ConsistencyError("category_comp_index", _root(), this.categoryCompIndex._root());
                if (!Objects.equals(this.categoryCompIndex._parent(), this))
                    throw new ConsistencyError("category_comp_index", this, this.categoryCompIndex._parent());
                this.categoryCompIndex._write_Seq(io);
                io.seek(_pos);
            }
        }
        private Integer descriptorCountComputed;
        public Integer descriptorCountComputed() {
            if (this.descriptorCountComputed != null)
                return this.descriptorCountComputed;
            this.descriptorCountComputed = ((Number) (((Number) (((((Number) (namesPrefixOffset())).longValue() - ((Number) (descriptorsPrefixOffset())).longValue()) - 1) / 44)).intValue())).intValue();
            return this.descriptorCountComputed;
        }
        public void _invalidateDescriptorCountComputed() { this.descriptorCountComputed = null; }
        private DescriptorTable descriptors;
        private boolean _shouldWriteDescriptors = false;
        private boolean _enabledDescriptors = true;
        public DescriptorTable descriptors() {
            if (_shouldWriteDescriptors)
                _writeDescriptors();
            if (this.descriptors != null)
                return this.descriptors;
            if (!_enabledDescriptors)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(descriptorsPrefixOffset());
            this.descriptors = new DescriptorTable(io, this, _root, descriptorCountComputed());
            this.descriptors._read();
            io.seek(_pos);
            return this.descriptors;
        }
        public void setDescriptors(DescriptorTable _v) { _dirty = true; descriptors = _v; }
        public void setDescriptors_Enabled(boolean _v) { _dirty = true; _enabledDescriptors = _v; }

        private void _writeDescriptors() {
            _shouldWriteDescriptors = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(descriptorsPrefixOffset());
            this.descriptors._write_Seq(io);
            io.seek(_pos);
        }
        private Integer entryRoadDescIndex;
        public Integer entryRoadDescIndex() {
            if (this.entryRoadDescIndex != null)
                return this.entryRoadDescIndex;
            this.entryRoadDescIndex = ((Number) ((isNauc() ? ((int) 10) : ((int) 9)))).intValue();
            return this.entryRoadDescIndex;
        }
        public void _invalidateEntryRoadDescIndex() { this.entryRoadDescIndex = null; }
        private PhraseDictionary5 entryRoadDict;
        private boolean _shouldWriteEntryRoadDict = false;
        private boolean _enabledEntryRoadDict = true;

        /**
         * Descriptor 10 (NAUC) / 9 (ANZ) ("Entry Road Name" v0x03010000) 5-book dictionary.
         */
        public PhraseDictionary5 entryRoadDict() {
            if (_shouldWriteEntryRoadDict)
                _writeEntryRoadDict();
            if (this.entryRoadDict != null)
                return this.entryRoadDict;
            if (!_enabledEntryRoadDict)
                return null;
            if ( ((descriptorCountComputed() > entryRoadDescIndex()) && (descriptors().entries().get(((Number) (entryRoadDescIndex())).intValue()).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (entryRoadDescIndex())).intValue()).primaryOffset());
                this.entryRoadDict = new PhraseDictionary5(io, this, _root);
                this.entryRoadDict._read();
                io.seek(_pos);
            }
            return this.entryRoadDict;
        }
        public void setEntryRoadDict(PhraseDictionary5 _v) { _dirty = true; entryRoadDict = _v; }
        public void setEntryRoadDict_Enabled(boolean _v) { _dirty = true; _enabledEntryRoadDict = _v; }

        private void _writeEntryRoadDict() {
            _shouldWriteEntryRoadDict = false;
            if ( ((descriptorCountComputed() > entryRoadDescIndex()) && (descriptors().entries().get(((Number) (entryRoadDescIndex())).intValue()).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (entryRoadDescIndex())).intValue()).primaryOffset());
                if (!Objects.equals(this.entryRoadDict._root(), _root()))
                    throw new ConsistencyError("entry_road_dict", _root(), this.entryRoadDict._root());
                if (!Objects.equals(this.entryRoadDict._parent(), this))
                    throw new ConsistencyError("entry_road_dict", this, this.entryRoadDict._parent());
                this.entryRoadDict._write_Seq(io);
                io.seek(_pos);
            }
        }
        private Integer instateCatDescIndex;
        public Integer instateCatDescIndex() {
            if (this.instateCatDescIndex != null)
                return this.instateCatDescIndex;
            this.instateCatDescIndex = ((Number) ((isNauc() ? ((int) 13) : (isEu() ? ((int) 11) : ((int) 10))))).intValue();
            return this.instateCatDescIndex;
        }
        public void _invalidateInstateCatDescIndex() { this.instateCatDescIndex = null; }
        private ScopeDictionary instateCatDict;
        private boolean _shouldWriteInstateCatDict = false;
        private boolean _enabledInstateCatDict = true;

        /**
         * Descriptor 13 (NAUC) / 11 (EU) / 10 (ANZ) ("Instate Cat" v0x01000000/v0x01010000) COUNTRY:STATE scope dictionary (0x10600058).
         */
        public ScopeDictionary instateCatDict() {
            if (_shouldWriteInstateCatDict)
                _writeInstateCatDict();
            if (this.instateCatDict != null)
                return this.instateCatDict;
            if (!_enabledInstateCatDict)
                return null;
            if ( ((descriptorCountComputed() > instateCatDescIndex()) && (descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).primaryOffset());
                this.instateCatDict = new ScopeDictionary(io, this, _root);
                this.instateCatDict._read();
                io.seek(_pos);
            }
            return this.instateCatDict;
        }
        public void setInstateCatDict(ScopeDictionary _v) { _dirty = true; instateCatDict = _v; }
        public void setInstateCatDict_Enabled(boolean _v) { _dirty = true; _enabledInstateCatDict = _v; }

        private void _writeInstateCatDict() {
            _shouldWriteInstateCatDict = false;
            if ( ((descriptorCountComputed() > instateCatDescIndex()) && (descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).primaryOffset());
                if (!Objects.equals(this.instateCatDict._root(), _root()))
                    throw new ConsistencyError("instate_cat_dict", _root(), this.instateCatDict._root());
                if (!Objects.equals(this.instateCatDict._parent(), this))
                    throw new ConsistencyError("instate_cat_dict", this, this.instateCatDict._parent());
                this.instateCatDict._write_Seq(io);
                io.seek(_pos);
            }
        }
        private InvertedIndex instateCatIndex;
        private boolean _shouldWriteInstateCatIndex = false;
        private boolean _enabledInstateCatIndex = true;

        /**
         * Descriptor 13 (NAUC) / 11 (EU) / 10 (ANZ) ("Instate Cat") scoped category-to-POI inverted index.
         */
        public InvertedIndex instateCatIndex() {
            if (_shouldWriteInstateCatIndex)
                _writeInstateCatIndex();
            if (this.instateCatIndex != null)
                return this.instateCatIndex;
            if (!_enabledInstateCatIndex)
                return null;
            if ( ((descriptorCountComputed() > instateCatDescIndex()) && (descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).secondaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).secondaryOffset());
                this.instateCatIndex = new InvertedIndex(io, this, _root);
                this.instateCatIndex._read();
                io.seek(_pos);
            }
            return this.instateCatIndex;
        }
        public void setInstateCatIndex(InvertedIndex _v) { _dirty = true; instateCatIndex = _v; }
        public void setInstateCatIndex_Enabled(boolean _v) { _dirty = true; _enabledInstateCatIndex = _v; }

        private void _writeInstateCatIndex() {
            _shouldWriteInstateCatIndex = false;
            if ( ((descriptorCountComputed() > instateCatDescIndex()) && (descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).secondaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((Number) (instateCatDescIndex())).intValue()).secondaryOffset());
                if (!Objects.equals(this.instateCatIndex._root(), _root()))
                    throw new ConsistencyError("instate_cat_index", _root(), this.instateCatIndex._root());
                if (!Objects.equals(this.instateCatIndex._parent(), this))
                    throw new ConsistencyError("instate_cat_index", this, this.instateCatIndex._parent());
                this.instateCatIndex._write_Seq(io);
                io.seek(_pos);
            }
        }
        private Boolean isEu;
        public Boolean isEu() {
            if (this.isEu != null)
                return this.isEu;
            this.isEu = attributeCount() == 12;
            return this.isEu;
        }
        public void _invalidateIsEu() { this.isEu = null; }
        private Boolean isNauc;
        public Boolean isNauc() {
            if (this.isNauc != null)
                return this.isNauc;
            this.isNauc = attributeCount() == 14;
            return this.isNauc;
        }
        public void _invalidateIsNauc() { this.isNauc = null; }
        private PhraseDictionary4 multiNewNameDict;
        private boolean _shouldWriteMultiNewNameDict = false;
        private boolean _enabledMultiNewNameDict = true;

        /**
         * Descriptor 1 ("Multi New Name" v0x02010000) 4-book phrase dictionary.
         */
        public PhraseDictionary4 multiNewNameDict() {
            if (_shouldWriteMultiNewNameDict)
                _writeMultiNewNameDict();
            if (this.multiNewNameDict != null)
                return this.multiNewNameDict;
            if (!_enabledMultiNewNameDict)
                return null;
            if ( ((descriptorCountComputed() > 1) && (descriptors().entries().get(((int) 1)).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 1)).primaryOffset());
                this.multiNewNameDict = new PhraseDictionary4(io, this, _root);
                this.multiNewNameDict._read();
                io.seek(_pos);
            }
            return this.multiNewNameDict;
        }
        public void setMultiNewNameDict(PhraseDictionary4 _v) { _dirty = true; multiNewNameDict = _v; }
        public void setMultiNewNameDict_Enabled(boolean _v) { _dirty = true; _enabledMultiNewNameDict = _v; }

        private void _writeMultiNewNameDict() {
            _shouldWriteMultiNewNameDict = false;
            if ( ((descriptorCountComputed() > 1) && (descriptors().entries().get(((int) 1)).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 1)).primaryOffset());
                if (!Objects.equals(this.multiNewNameDict._root(), _root()))
                    throw new ConsistencyError("multi_new_name_dict", _root(), this.multiNewNameDict._root());
                if (!Objects.equals(this.multiNewNameDict._parent(), this))
                    throw new ConsistencyError("multi_new_name_dict", this, this.multiNewNameDict._parent());
                this.multiNewNameDict._write_Seq(io);
                io.seek(_pos);
            }
        }
        private NameTable names;
        private boolean _shouldWriteNames = false;
        private boolean _enabledNames = true;
        public NameTable names() {
            if (_shouldWriteNames)
                _writeNames();
            if (this.names != null)
                return this.names;
            if (!_enabledNames)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(namesPrefixOffset());
            this.names = new NameTable(io, this, _root, ((Number) (attributeCount())).intValue());
            this.names._read();
            io.seek(_pos);
            return this.names;
        }
        public void setNames(NameTable _v) { _dirty = true; names = _v; }
        public void setNames_Enabled(boolean _v) { _dirty = true; _enabledNames = _v; }

        private void _writeNames() {
            _shouldWriteNames = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(namesPrefixOffset());
            this.names._write_Seq(io);
            io.seek(_pos);
        }
        private WideCityDictionary wideCityDict;
        private boolean _shouldWriteWideCityDict = false;
        private boolean _enabledWideCityDict = true;

        /**
         * Descriptor 12 (NAUC only, "Wide City Data" v0x01000000) payment/currency string lists (0x10627270).
         */
        public WideCityDictionary wideCityDict() {
            if (_shouldWriteWideCityDict)
                _writeWideCityDict();
            if (this.wideCityDict != null)
                return this.wideCityDict;
            if (!_enabledWideCityDict)
                return null;
            if ( ((isNauc()) && (descriptorCountComputed() > 12) && (descriptors().entries().get(((int) 12)).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 12)).primaryOffset());
                this.wideCityDict = new WideCityDictionary(io, this, _root);
                this.wideCityDict._read();
                io.seek(_pos);
            }
            return this.wideCityDict;
        }
        public void setWideCityDict(WideCityDictionary _v) { _dirty = true; wideCityDict = _v; }
        public void setWideCityDict_Enabled(boolean _v) { _dirty = true; _enabledWideCityDict = _v; }

        private void _writeWideCityDict() {
            _shouldWriteWideCityDict = false;
            if ( ((isNauc()) && (descriptorCountComputed() > 12) && (descriptors().entries().get(((int) 12)).primaryOffset() != 0)) ) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(descriptors().entries().get(((int) 12)).primaryOffset());
                if (!Objects.equals(this.wideCityDict._root(), _root()))
                    throw new ConsistencyError("wide_city_dict", _root(), this.wideCityDict._root());
                if (!Objects.equals(this.wideCityDict._parent(), this))
                    throw new ConsistencyError("wide_city_dict", this, this.wideCityDict._parent());
                this.wideCityDict._write_Seq(io);
                io.seek(_pos);
            }
        }
        private int attributeCount;
        private long bitmapBookOffset;
        private long descriptorsPrefixOffset;
        private long namesPrefixOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PfSectionRoot _parent;

        /**
         * 14 on A4/A12 (NAUC); 12 on F11 (EU); 11 on K8 (ANZ).
         */
        public int attributeCount() { return attributeCount; }
        public void setAttributeCount(int _v) { _dirty = true; attributeCount = _v; }

        /**
         * Stock 89.
         */
        public long bitmapBookOffset() { return bitmapBookOffset; }
        public void setBitmapBookOffset(long _v) { _dirty = true; bitmapBookOffset = _v; }

        /**
         * Offset of 1-byte descriptor count prefix; 44-byte entries start at +1.
         */
        public long descriptorsPrefixOffset() { return descriptorsPrefixOffset; }
        public void setDescriptorsPrefixOffset(long _v) { _dirty = true; descriptorsPrefixOffset = _v; }

        /**
         * Offset of 1-byte name count prefix; 32-byte entries start at +1.
         */
        public long namesPrefixOffset() { return namesPrefixOffset; }
        public void setNamesPrefixOffset(long _v) { _dirty = true; namesPrefixOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PfSectionRoot _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PfSectionRoot _v) { _dirty = true; _parent = _v; }
    }
    public static class IndexDirRef extends KaitaiStruct.ReadWrite {
        public static IndexDirRef fromFile(String fileName) throws IOException {
            return new IndexDirRef(new ByteBufferKaitaiStream(fileName));
        }
        public IndexDirRef() {
            this(null, null, null);
        }

        public IndexDirRef(KaitaiStream _io) {
            this(_io, null, null);
        }

        public IndexDirRef(KaitaiStream _io, PoiMasterRecord.IndexPage _parent) {
            this(_io, _parent, null);
        }

        public IndexDirRef(KaitaiStream _io, PoiMasterRecord.IndexPage _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.categoryKey = this._io.readU4le();
            this.dirOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            spatialDir();
            if (this.spatialDir != null) {
                this.spatialDir._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSpatialDir = _enabledSpatialDir;
            this._io.writeU4le(this.categoryKey);
            this._io.writeU4le(this.dirOffset);
        }

        public void _check() {
            if (_enabledSpatialDir) {
                if (!Objects.equals(this.spatialDir._root(), _root()))
                    throw new ConsistencyError("spatial_dir", _root(), this.spatialDir._root());
                if (!Objects.equals(this.spatialDir._parent(), this))
                    throw new ConsistencyError("spatial_dir", this, this.spatialDir._parent());
            }
            _dirty = false;
        }
        private SpatialDirectory spatialDir;
        private boolean _shouldWriteSpatialDir = false;
        private boolean _enabledSpatialDir = true;
        public SpatialDirectory spatialDir() {
            if (_shouldWriteSpatialDir)
                _writeSpatialDir();
            if (this.spatialDir != null)
                return this.spatialDir;
            if (!_enabledSpatialDir)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(dirOffset());
            this.spatialDir = new SpatialDirectory(io, this, _root);
            this.spatialDir._read();
            io.seek(_pos);
            return this.spatialDir;
        }
        public void setSpatialDir(SpatialDirectory _v) { _dirty = true; spatialDir = _v; }
        public void setSpatialDir_Enabled(boolean _v) { _dirty = true; _enabledSpatialDir = _v; }

        private void _writeSpatialDir() {
            _shouldWriteSpatialDir = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(dirOffset());
            this.spatialDir._write_Seq(io);
            io.seek(_pos);
        }
        private long categoryKey;
        private long dirOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord.IndexPage _parent;
        public long categoryKey() { return categoryKey; }
        public void setCategoryKey(long _v) { _dirty = true; categoryKey = _v; }
        public long dirOffset() { return dirOffset; }
        public void setDirOffset(long _v) { _dirty = true; dirOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.IndexPage _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.IndexPage _v) { _dirty = true; _parent = _v; }
    }
    public static class IndexPage extends KaitaiStruct.ReadWrite {
        public static IndexPage fromFile(String fileName) throws IOException {
            return new IndexPage(new ByteBufferKaitaiStream(fileName));
        }
        public IndexPage() {
            this(null, null, null);
        }

        public IndexPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public IndexPage(KaitaiStream _io, PoiMasterRecord.IndexPageRef _parent) {
            this(_io, _parent, null);
        }

        public IndexPage(KaitaiStream _io, PoiMasterRecord.IndexPageRef _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.dirCount = this._io.readU4le();
            this.dirs = new ArrayList<IndexDirRef>();
            for (int i = 0; i < dirCount(); i++) {
                IndexDirRef _t_dirs = new IndexDirRef(this._io, this, _root);
                try {
                    _t_dirs._read();
                } finally {
                    this.dirs.add(_t_dirs);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.dirs.size(); i++) {
                this.dirs.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.dirCount);
            for (int i = 0; i < this.dirs.size(); i++) {
                this.dirs.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.dirs.size() != dirCount())
                throw new ConsistencyError("dirs", dirCount(), this.dirs.size());
            for (int i = 0; i < this.dirs.size(); i++) {
                if (!Objects.equals(this.dirs.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("dirs", _root(), this.dirs.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.dirs.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("dirs", this, this.dirs.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private long dirCount;
        private List<IndexDirRef> dirs;
        private PoiMasterRecord _root;
        private PoiMasterRecord.IndexPageRef _parent;
        public long dirCount() { return dirCount; }
        public void setDirCount(long _v) { _dirty = true; dirCount = _v; }
        public List<IndexDirRef> dirs() { return dirs; }
        public void setDirs(List<IndexDirRef> _v) { _dirty = true; dirs = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.IndexPageRef _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.IndexPageRef _v) { _dirty = true; _parent = _v; }
    }
    public static class IndexPageRef extends KaitaiStruct.ReadWrite {
        public static IndexPageRef fromFile(String fileName) throws IOException {
            return new IndexPageRef(new ByteBufferKaitaiStream(fileName));
        }
        public IndexPageRef() {
            this(null, null, null);
        }

        public IndexPageRef(KaitaiStream _io) {
            this(_io, null, null);
        }

        public IndexPageRef(KaitaiStream _io, PoiMasterRecord.InvertedIndex _parent) {
            this(_io, _parent, null);
        }

        public IndexPageRef(KaitaiStream _io, PoiMasterRecord.InvertedIndex _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstKey = this._io.readU4le();
            this.lastKey = this._io.readU4le();
            this.pageOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            page();
            if (this.page != null) {
                this.page._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWritePage = _enabledPage;
            this._io.writeU4le(this.firstKey);
            this._io.writeU4le(this.lastKey);
            this._io.writeU4le(this.pageOffset);
        }

        public void _check() {
            if (_enabledPage) {
                if (!Objects.equals(this.page._root(), _root()))
                    throw new ConsistencyError("page", _root(), this.page._root());
                if (!Objects.equals(this.page._parent(), this))
                    throw new ConsistencyError("page", this, this.page._parent());
            }
            _dirty = false;
        }
        private IndexPage page;
        private boolean _shouldWritePage = false;
        private boolean _enabledPage = true;
        public IndexPage page() {
            if (_shouldWritePage)
                _writePage();
            if (this.page != null)
                return this.page;
            if (!_enabledPage)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pageOffset());
            this.page = new IndexPage(io, this, _root);
            this.page._read();
            io.seek(_pos);
            return this.page;
        }
        public void setPage(IndexPage _v) { _dirty = true; page = _v; }
        public void setPage_Enabled(boolean _v) { _dirty = true; _enabledPage = _v; }

        private void _writePage() {
            _shouldWritePage = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pageOffset());
            this.page._write_Seq(io);
            io.seek(_pos);
        }
        private long firstKey;
        private long lastKey;
        private long pageOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord.InvertedIndex _parent;
        public long firstKey() { return firstKey; }
        public void setFirstKey(long _v) { _dirty = true; firstKey = _v; }
        public long lastKey() { return lastKey; }
        public void setLastKey(long _v) { _dirty = true; lastKey = _v; }
        public long pageOffset() { return pageOffset; }
        public void setPageOffset(long _v) { _dirty = true; pageOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.InvertedIndex _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.InvertedIndex _v) { _dirty = true; _parent = _v; }
    }

    /**
     * External inverted index layout shared by Category Comp (`p2`) and Instate Cat (`p2`).
     * `Category Comp` uses numeric category keys directly; `Instate Cat` uses
     * `((stored_scope_index + 1) << 16) | category_id`.
     */
    public static class InvertedIndex extends KaitaiStruct.ReadWrite {
        public static InvertedIndex fromFile(String fileName) throws IOException {
            return new InvertedIndex(new ByteBufferKaitaiStream(fileName));
        }
        public InvertedIndex() {
            this(null, null, null);
        }

        public InvertedIndex(KaitaiStream _io) {
            this(_io, null, null);
        }

        public InvertedIndex(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public InvertedIndex(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.pageCount = this._io.readU4le();
            this.maxSpatialDirBytes = this._io.readU4le();
            this.maxBatchBytes = this._io.readU4le();
            this.pages = new ArrayList<IndexPageRef>();
            for (int i = 0; i < pageCount(); i++) {
                IndexPageRef _t_pages = new IndexPageRef(this._io, this, _root);
                try {
                    _t_pages._read();
                } finally {
                    this.pages.add(_t_pages);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.pages.size(); i++) {
                this.pages.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.pageCount);
            this._io.writeU4le(this.maxSpatialDirBytes);
            this._io.writeU4le(this.maxBatchBytes);
            for (int i = 0; i < this.pages.size(); i++) {
                this.pages.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.pages.size() != pageCount())
                throw new ConsistencyError("pages", pageCount(), this.pages.size());
            for (int i = 0; i < this.pages.size(); i++) {
                if (!Objects.equals(this.pages.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("pages", _root(), this.pages.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.pages.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("pages", this, this.pages.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private long pageCount;
        private long maxSpatialDirBytes;
        private long maxBatchBytes;
        private List<IndexPageRef> pages;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        public long pageCount() { return pageCount; }
        public void setPageCount(long _v) { _dirty = true; pageCount = _v; }
        public long maxSpatialDirBytes() { return maxSpatialDirBytes; }
        public void setMaxSpatialDirBytes(long _v) { _dirty = true; maxSpatialDirBytes = _v; }

        /**
         * Maximum compressed_batch byte length (`4095` across all 6 inverted indices on
         * A4, A12, and K8; equals the exact empirical maximum batch size `4095`). Read
         * into `[this+0x10]` in `0x10540c78` (`0x10540d0c..0x10540d20`), unread on traced
         * search/batch paths (`0x1054cb10`, `0x10526bc4`, `0x10526da8`).
         */
        public long maxBatchBytes() { return maxBatchBytes; }
        public void setMaxBatchBytes(long _v) { _dirty = true; maxBatchBytes = _v; }
        public List<IndexPageRef> pages() { return pages; }
        public void setPages(List<IndexPageRef> _v) { _dirty = true; pages = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
    }
    public static class NameTable extends KaitaiStruct.ReadWrite {
        public NameTable(int entryCount) {
            this(null, null, null, entryCount);
        }

        public NameTable(KaitaiStream _io, int entryCount) {
            this(_io, null, null, entryCount);
        }

        public NameTable(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, int entryCount) {
            this(_io, _parent, null, entryCount);
        }

        public NameTable(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root, int entryCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.entryCount = entryCount;
        }
        public void _read() {
            this.prefixCount = this._io.readU1();
            this.entries = new ArrayList<String>();
            for (int i = 0; i < entryCount(); i++) {
                this.entries.add(new String(KaitaiStream.bytesTerminate(this._io.readBytes(32), (byte) 0, false), StandardCharsets.US_ASCII));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.entries.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.prefixCount);
            for (int i = 0; i < this.entries.size(); i++) {
                this._io.writeBytesLimit((this.entries.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), 32, (byte) 0, (byte) 0);
            }
        }

        public void _check() {
            if (this.entries.size() != entryCount())
                throw new ConsistencyError("entries", entryCount(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if ((this.entries.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length > 32)
                    throw new ConsistencyError("entries", 32, (this.entries.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length);
                if (KaitaiStream.byteArrayIndexOf((this.entries.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("entries", -1, KaitaiStream.byteArrayIndexOf((this.entries.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            }
            _dirty = false;
        }
        private int prefixCount;
        private List<String> entries;
        private int entryCount;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        public int prefixCount() { return prefixCount; }
        public void setPrefixCount(int _v) { _dirty = true; prefixCount = _v; }
        public List<String> entries() { return entries; }
        public void setEntries(List<String> _v) { _dirty = true; entries = _v; }
        public int entryCount() { return entryCount; }
        public void setEntryCount(int _v) { _dirty = true; entryCount = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
    }
    public static class OuterFeatureEntry extends KaitaiStruct.ReadWrite {
        public static OuterFeatureEntry fromFile(String fileName) throws IOException {
            return new OuterFeatureEntry(new ByteBufferKaitaiStream(fileName));
        }
        public OuterFeatureEntry() {
            this(null, null, null);
        }

        public OuterFeatureEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public OuterFeatureEntry(KaitaiStream _io, PoiMasterRecord.OuterFeatureTable _parent) {
            this(_io, _parent, null);
        }

        public OuterFeatureEntry(KaitaiStream _io, PoiMasterRecord.OuterFeatureTable _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.name = new String(KaitaiStream.bytesTerminate(this._io.readBytes(16), (byte) 0, false), StandardCharsets.US_ASCII);
            this.sectionOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.name).getBytes(Charset.forName("ASCII")), 16, (byte) 0, (byte) 0);
            this._io.writeU4le(this.sectionOffset);
        }

        public void _check() {
            if ((this.name).getBytes(Charset.forName("ASCII")).length > 16)
                throw new ConsistencyError("name", 16, (this.name).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("name", -1, KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String name;
        private long sectionOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord.OuterFeatureTable _parent;

        /**
         * Stock "PF" for POI master databases.
         */
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }

        /**
         * Absolute offset of pf_section_root (stock 52).
         */
        public long sectionOffset() { return sectionOffset; }
        public void setSectionOffset(long _v) { _dirty = true; sectionOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.OuterFeatureTable _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.OuterFeatureTable _v) { _dirty = true; _parent = _v; }
    }
    public static class OuterFeatureTable extends KaitaiStruct.ReadWrite {
        public static OuterFeatureTable fromFile(String fileName) throws IOException {
            return new OuterFeatureTable(new ByteBufferKaitaiStream(fileName));
        }
        public OuterFeatureTable() {
            this(null, null, null);
        }

        public OuterFeatureTable(KaitaiStream _io) {
            this(_io, null, null);
        }

        public OuterFeatureTable(KaitaiStream _io, PoiMasterRecord _parent) {
            this(_io, _parent, null);
        }

        public OuterFeatureTable(KaitaiStream _io, PoiMasterRecord _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entryCount = this._io.readU2le();
            this.entries = new ArrayList<OuterFeatureEntry>();
            for (int i = 0; i < entryCount(); i++) {
                OuterFeatureEntry _t_entries = new OuterFeatureEntry(this._io, this, _root);
                try {
                    _t_entries._read();
                } finally {
                    this.entries.add(_t_entries);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.entryCount);
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.entries.size() != entryCount())
                throw new ConsistencyError("entries", entryCount(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int entryCount;
        private List<OuterFeatureEntry> entries;
        private PoiMasterRecord _root;
        private PoiMasterRecord _parent;
        public int entryCount() { return entryCount; }
        public void setEntryCount(int _v) { _dirty = true; entryCount = _v; }
        public List<OuterFeatureEntry> entries() { return entries; }
        public void setEntries(List<OuterFeatureEntry> _v) { _dirty = true; entries = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord _parent() { return _parent; }
        public void set_parent(PoiMasterRecord _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Parent ID (`0x02000000`, `ParentIdV2Impl` `0x105fa204`): byte-aligned u4 parent POI ID.
     */
    public static class ParentIdV2 extends KaitaiStruct.ReadWrite {
        public static ParentIdV2 fromFile(String fileName) throws IOException {
            return new ParentIdV2(new ByteBufferKaitaiStream(fileName));
        }
        public ParentIdV2() {
            this(null, null, null);
        }

        public ParentIdV2(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ParentIdV2(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent) {
            this(_io, _parent, null);
        }

        public ParentIdV2(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.value = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.value);
        }

        public void _check() {
            _dirty = false;
        }
        private long value;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PoiRecordFrame _parent;
        public long value() { return value; }
        public void setValue(long _v) { _dirty = true; value = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PoiRecordFrame _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PoiRecordFrame _v) { _dirty = true; _parent = _v; }
    }
    public static class PfSectionRoot extends KaitaiStruct.ReadWrite {
        public static PfSectionRoot fromFile(String fileName) throws IOException {
            return new PfSectionRoot(new ByteBufferKaitaiStream(fileName));
        }
        public PfSectionRoot() {
            this(null, null, null);
        }

        public PfSectionRoot(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PfSectionRoot(KaitaiStream _io, PoiMasterRecord _parent) {
            this(_io, _parent, null);
        }

        public PfSectionRoot(KaitaiStream _io, PoiMasterRecord _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.minLonMicro = this._io.readS4le();
            this.minLatMicro = this._io.readS4le();
            this.maxLonMicro = this._io.readS4le();
            this.maxLatMicro = this._io.readS4le();
            this.featureVectorsOffset = this._io.readU4le();
            this.trailingIndexOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            featureVectors();
            if (this.featureVectors != null) {
                this.featureVectors._fetchInstances();
            }
            trailingIndex();
            if (this.trailingIndex != null) {
                this.trailingIndex._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteFeatureVectors = _enabledFeatureVectors;
            _shouldWriteTrailingIndex = _enabledTrailingIndex;
            this._io.writeS4le(this.minLonMicro);
            this._io.writeS4le(this.minLatMicro);
            this._io.writeS4le(this.maxLonMicro);
            this._io.writeS4le(this.maxLatMicro);
            this._io.writeU4le(this.featureVectorsOffset);
            this._io.writeU4le(this.trailingIndexOffset);
        }

        public void _check() {
            if (_enabledFeatureVectors) {
                if (!Objects.equals(this.featureVectors._root(), _root()))
                    throw new ConsistencyError("feature_vectors", _root(), this.featureVectors._root());
                if (!Objects.equals(this.featureVectors._parent(), this))
                    throw new ConsistencyError("feature_vectors", this, this.featureVectors._parent());
            }
            if (_enabledTrailingIndex) {
                if (!Objects.equals(this.trailingIndex._root(), _root()))
                    throw new ConsistencyError("trailing_index", _root(), this.trailingIndex._root());
                if (!Objects.equals(this.trailingIndex._parent(), this))
                    throw new ConsistencyError("trailing_index", this, this.trailingIndex._parent());
                if (this.trailingIndex.baseOff() != trailingIndexOffset())
                    throw new ConsistencyError("trailing_index", trailingIndexOffset(), this.trailingIndex.baseOff());
            }
            _dirty = false;
        }
        private FeatureVectorHeader featureVectors;
        private boolean _shouldWriteFeatureVectors = false;
        private boolean _enabledFeatureVectors = true;
        public FeatureVectorHeader featureVectors() {
            if (_shouldWriteFeatureVectors)
                _writeFeatureVectors();
            if (this.featureVectors != null)
                return this.featureVectors;
            if (!_enabledFeatureVectors)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(featureVectorsOffset());
            this.featureVectors = new FeatureVectorHeader(io, this, _root);
            this.featureVectors._read();
            io.seek(_pos);
            return this.featureVectors;
        }
        public void setFeatureVectors(FeatureVectorHeader _v) { _dirty = true; featureVectors = _v; }
        public void setFeatureVectors_Enabled(boolean _v) { _dirty = true; _enabledFeatureVectors = _v; }

        private void _writeFeatureVectors() {
            _shouldWriteFeatureVectors = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(featureVectorsOffset());
            this.featureVectors._write_Seq(io);
            io.seek(_pos);
        }
        private SpatialIndexTwoLevel trailingIndex;
        private boolean _shouldWriteTrailingIndex = false;
        private boolean _enabledTrailingIndex = true;
        public SpatialIndexTwoLevel trailingIndex() {
            if (_shouldWriteTrailingIndex)
                _writeTrailingIndex();
            if (this.trailingIndex != null)
                return this.trailingIndex;
            if (!_enabledTrailingIndex)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(trailingIndexOffset());
            this.trailingIndex = new SpatialIndexTwoLevel(io, this, _root, trailingIndexOffset());
            this.trailingIndex._read();
            io.seek(_pos);
            return this.trailingIndex;
        }
        public void setTrailingIndex(SpatialIndexTwoLevel _v) { _dirty = true; trailingIndex = _v; }
        public void setTrailingIndex_Enabled(boolean _v) { _dirty = true; _enabledTrailingIndex = _v; }

        private void _writeTrailingIndex() {
            _shouldWriteTrailingIndex = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(trailingIndexOffset());
            this.trailingIndex._write_Seq(io);
            io.seek(_pos);
        }
        private int minLonMicro;
        private int minLatMicro;
        private int maxLonMicro;
        private int maxLatMicro;
        private long featureVectorsOffset;
        private long trailingIndexOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord _parent;
        public int minLonMicro() { return minLonMicro; }
        public void setMinLonMicro(int _v) { _dirty = true; minLonMicro = _v; }
        public int minLatMicro() { return minLatMicro; }
        public void setMinLatMicro(int _v) { _dirty = true; minLatMicro = _v; }
        public int maxLonMicro() { return maxLonMicro; }
        public void setMaxLonMicro(int _v) { _dirty = true; maxLonMicro = _v; }
        public int maxLatMicro() { return maxLatMicro; }
        public void setMaxLatMicro(int _v) { _dirty = true; maxLatMicro = _v; }

        /**
         * Absolute offset of feature_vector_header (stock 76).
         */
        public long featureVectorsOffset() { return featureVectorsOffset; }
        public void setFeatureVectorsOffset(long _v) { _dirty = true; featureVectorsOffset = _v; }

        /**
         * Absolute offset of trailing SpatialIndexTwoLevel (exclusive end of POI record bulk stream).
         */
        public long trailingIndexOffset() { return trailingIndexOffset; }
        public void setTrailingIndexOffset(long _v) { _dirty = true; trailingIndexOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord _parent() { return _parent; }
        public void set_parent(PoiMasterRecord _v) { _dirty = true; _parent = _v; }
    }

    /**
     * MutilPhoneNumber (`0x01000000`, `0x106131ec`): byte-aligned count, descriptors, and payloads.
     */
    public static class PhoneNumberList extends KaitaiStruct.ReadWrite {
        public static PhoneNumberList fromFile(String fileName) throws IOException {
            return new PhoneNumberList(new ByteBufferKaitaiStream(fileName));
        }
        public PhoneNumberList() {
            this(null, null, null);
        }

        public PhoneNumberList(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PhoneNumberList(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent) {
            this(_io, _parent, null);
        }

        public PhoneNumberList(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = this._io.readU1();
            this.descriptors = new ArrayList<Integer>();
            for (int i = 0; i < count(); i++) {
                this.descriptors.add(this._io.readU1());
            }
            this.entries = new ArrayList<PhonePayload>();
            for (int i = 0; i < count(); i++) {
                PhonePayload _t_entries = new PhonePayload(this._io, this, _root, descriptors().get(((Number) (i)).intValue()));
                try {
                    _t_entries._read();
                } finally {
                    this.entries.add(_t_entries);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.descriptors.size(); i++) {
            }
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.count);
            for (int i = 0; i < this.descriptors.size(); i++) {
                this._io.writeU1(this.descriptors.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.descriptors.size() != count())
                throw new ConsistencyError("descriptors", count(), this.descriptors.size());
            for (int i = 0; i < this.descriptors.size(); i++) {
            }
            if (this.entries.size() != count())
                throw new ConsistencyError("entries", count(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
                if (this.entries.get(((Number) (i)).intValue()).desc() != descriptors().get(((Number) (i)).intValue()))
                    throw new ConsistencyError("entries", descriptors().get(((Number) (i)).intValue()), this.entries.get(((Number) (i)).intValue()).desc());
            }
            _dirty = false;
        }
        private int count;
        private List<Integer> descriptors;
        private List<PhonePayload> entries;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PoiRecordFrame _parent;
        public int count() { return count; }
        public void setCount(int _v) { _dirty = true; count = _v; }

        /**
         * Bit 7 selects packed-decimal nibbles (high nibble first, `0xf` stop); low 7 bits give byte length.
         */
        public List<Integer> descriptors() { return descriptors; }
        public void setDescriptors(List<Integer> _v) { _dirty = true; descriptors = _v; }
        public List<PhonePayload> entries() { return entries; }
        public void setEntries(List<PhonePayload> _v) { _dirty = true; entries = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PoiRecordFrame _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PoiRecordFrame _v) { _dirty = true; _parent = _v; }
    }
    public static class PhonePayload extends KaitaiStruct.ReadWrite {
        public PhonePayload(int desc) {
            this(null, null, null, desc);
        }

        public PhonePayload(KaitaiStream _io, int desc) {
            this(_io, null, null, desc);
        }

        public PhonePayload(KaitaiStream _io, PoiMasterRecord.PhoneNumberList _parent, int desc) {
            this(_io, _parent, null, desc);
        }

        public PhonePayload(KaitaiStream _io, PoiMasterRecord.PhoneNumberList _parent, PoiMasterRecord _root, int desc) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.desc = desc;
        }
        public void _read() {
            this.raw = this._io.readBytes(byteLen());
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes(this.raw);
        }

        public void _check() {
            if (this.raw.length != byteLen())
                throw new ConsistencyError("raw", byteLen(), this.raw.length);
            _dirty = false;
        }
        private Integer byteLen;
        public Integer byteLen() {
            if (this.byteLen != null)
                return this.byteLen;
            this.byteLen = ((Number) (desc() & 127)).intValue();
            return this.byteLen;
        }
        public void _invalidateByteLen() { this.byteLen = null; }
        private Boolean isPackedBcd;
        public Boolean isPackedBcd() {
            if (this.isPackedBcd != null)
                return this.isPackedBcd;
            this.isPackedBcd = (desc() & 128) != 0;
            return this.isPackedBcd;
        }
        public void _invalidateIsPackedBcd() { this.isPackedBcd = null; }
        private byte[] raw;
        private int desc;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PhoneNumberList _parent;
        public byte[] raw() { return raw; }
        public void setRaw(byte[] _v) { _dirty = true; raw = _v; }
        public int desc() { return desc; }
        public void setDesc(int _v) { _dirty = true; desc = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PhoneNumberList _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PhoneNumberList _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Multi New Name dictionary (`0x1060c710`): 4 prefix books + UTF-8 phrase pool.
     */
    public static class PhraseDictionary4 extends KaitaiStruct.ReadWrite {
        public static PhraseDictionary4 fromFile(String fileName) throws IOException {
            return new PhraseDictionary4(new ByteBufferKaitaiStream(fileName));
        }
        public PhraseDictionary4() {
            this(null, null, null);
        }

        public PhraseDictionary4(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PhraseDictionary4(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public PhraseDictionary4(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.phraseCount = this._io.readU2le();
            this.bookSizes = new ArrayList<Long>();
            for (int i = 0; i < 4; i++) {
                this.bookSizes.add(this._io.readU4le());
            }
            this.payloadBytes = this._io.readU4le();
            this.phraseOffsets = new ArrayList<Long>();
            for (int i = 0; i < phraseCount(); i++) {
                this.phraseOffsets.add(this._io.readU4le());
            }
            this._raw_countsBook = this._io.readBytes(bookSizes().get(((int) 0)));
            KaitaiStream _io__raw_countsBook = new ByteBufferKaitaiStream(this._raw_countsBook);
            this.countsBook = new PrefixBook(_io__raw_countsBook, this, _root, 1);
            this.countsBook._read();
            this._raw_literalBook = this._io.readBytes(bookSizes().get(((int) 1)));
            KaitaiStream _io__raw_literalBook = new ByteBufferKaitaiStream(this._raw_literalBook);
            this.literalBook = new PrefixBook(_io__raw_literalBook, this, _root, 1);
            this.literalBook._read();
            this._raw_languageBook = this._io.readBytes(bookSizes().get(((int) 2)));
            KaitaiStream _io__raw_languageBook = new ByteBufferKaitaiStream(this._raw_languageBook);
            this.languageBook = new PrefixBook(_io__raw_languageBook, this, _root, 4);
            this.languageBook._read();
            this._raw_phraseIdBook = this._io.readBytes(bookSizes().get(((int) 3)));
            KaitaiStream _io__raw_phraseIdBook = new ByteBufferKaitaiStream(this._raw_phraseIdBook);
            this.phraseIdBook = new PrefixBook(_io__raw_phraseIdBook, this, _root, 2);
            this.phraseIdBook._read();
            this._raw_phrasePool = this._io.readBytes(payloadBytes() - (((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))));
            KaitaiStream _io__raw_phrasePool = new ByteBufferKaitaiStream(this._raw_phrasePool);
            this.phrasePool = new StringPool(_io__raw_phrasePool, this, _root, phraseCount());
            this.phrasePool._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.bookSizes.size(); i++) {
            }
            for (int i = 0; i < this.phraseOffsets.size(); i++) {
            }
            this.countsBook._fetchInstances();
            this.literalBook._fetchInstances();
            this.languageBook._fetchInstances();
            this.phraseIdBook._fetchInstances();
            this.phrasePool._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.phraseCount);
            for (int i = 0; i < this.bookSizes.size(); i++) {
                this._io.writeU4le(this.bookSizes.get(((Number) (i)).intValue()));
            }
            this._io.writeU4le(this.payloadBytes);
            for (int i = 0; i < this.phraseOffsets.size(); i++) {
                this._io.writeU4le(this.phraseOffsets.get(((Number) (i)).intValue()));
            }
            final KaitaiStream _io__raw_countsBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 0)));
            this._io.addChildStream(_io__raw_countsBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 0))));
                final PhraseDictionary4 _this = this;
                _io__raw_countsBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_countsBook = _io__raw_countsBook.toByteArray();
                        if (_this._raw_countsBook.length != bookSizes().get(((int) 0)))
                            throw new ConsistencyError("raw(counts_book)", bookSizes().get(((int) 0)), _this._raw_countsBook.length);
                        parent.writeBytes(_this._raw_countsBook);
                    }
                });
            }
            this.countsBook._write_Seq(_io__raw_countsBook);
            final KaitaiStream _io__raw_literalBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 1)));
            this._io.addChildStream(_io__raw_literalBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 1))));
                final PhraseDictionary4 _this = this;
                _io__raw_literalBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_literalBook = _io__raw_literalBook.toByteArray();
                        if (_this._raw_literalBook.length != bookSizes().get(((int) 1)))
                            throw new ConsistencyError("raw(literal_book)", bookSizes().get(((int) 1)), _this._raw_literalBook.length);
                        parent.writeBytes(_this._raw_literalBook);
                    }
                });
            }
            this.literalBook._write_Seq(_io__raw_literalBook);
            final KaitaiStream _io__raw_languageBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 2)));
            this._io.addChildStream(_io__raw_languageBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 2))));
                final PhraseDictionary4 _this = this;
                _io__raw_languageBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_languageBook = _io__raw_languageBook.toByteArray();
                        if (_this._raw_languageBook.length != bookSizes().get(((int) 2)))
                            throw new ConsistencyError("raw(language_book)", bookSizes().get(((int) 2)), _this._raw_languageBook.length);
                        parent.writeBytes(_this._raw_languageBook);
                    }
                });
            }
            this.languageBook._write_Seq(_io__raw_languageBook);
            final KaitaiStream _io__raw_phraseIdBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 3)));
            this._io.addChildStream(_io__raw_phraseIdBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 3))));
                final PhraseDictionary4 _this = this;
                _io__raw_phraseIdBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_phraseIdBook = _io__raw_phraseIdBook.toByteArray();
                        if (_this._raw_phraseIdBook.length != bookSizes().get(((int) 3)))
                            throw new ConsistencyError("raw(phrase_id_book)", bookSizes().get(((int) 3)), _this._raw_phraseIdBook.length);
                        parent.writeBytes(_this._raw_phraseIdBook);
                    }
                });
            }
            this.phraseIdBook._write_Seq(_io__raw_phraseIdBook);
            final KaitaiStream _io__raw_phrasePool = new ByteBufferKaitaiStream(payloadBytes() - (((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))));
            this._io.addChildStream(_io__raw_phrasePool);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (payloadBytes() - (((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3)))));
                final PhraseDictionary4 _this = this;
                _io__raw_phrasePool.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_phrasePool = _io__raw_phrasePool.toByteArray();
                        if (_this._raw_phrasePool.length != payloadBytes() - (((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))))
                            throw new ConsistencyError("raw(phrase_pool)", payloadBytes() - (((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))), _this._raw_phrasePool.length);
                        parent.writeBytes(_this._raw_phrasePool);
                    }
                });
            }
            this.phrasePool._write_Seq(_io__raw_phrasePool);
        }

        public void _check() {
            if (this.bookSizes.size() != 4)
                throw new ConsistencyError("book_sizes", 4, this.bookSizes.size());
            for (int i = 0; i < this.bookSizes.size(); i++) {
            }
            if (this.phraseOffsets.size() != phraseCount())
                throw new ConsistencyError("phrase_offsets", phraseCount(), this.phraseOffsets.size());
            for (int i = 0; i < this.phraseOffsets.size(); i++) {
            }
            if (!Objects.equals(this.countsBook._root(), _root()))
                throw new ConsistencyError("counts_book", _root(), this.countsBook._root());
            if (!Objects.equals(this.countsBook._parent(), this))
                throw new ConsistencyError("counts_book", this, this.countsBook._parent());
            if (this.countsBook.symbolWidth() != 1)
                throw new ConsistencyError("counts_book", 1, this.countsBook.symbolWidth());
            if (!Objects.equals(this.literalBook._root(), _root()))
                throw new ConsistencyError("literal_book", _root(), this.literalBook._root());
            if (!Objects.equals(this.literalBook._parent(), this))
                throw new ConsistencyError("literal_book", this, this.literalBook._parent());
            if (this.literalBook.symbolWidth() != 1)
                throw new ConsistencyError("literal_book", 1, this.literalBook.symbolWidth());
            if (!Objects.equals(this.languageBook._root(), _root()))
                throw new ConsistencyError("language_book", _root(), this.languageBook._root());
            if (!Objects.equals(this.languageBook._parent(), this))
                throw new ConsistencyError("language_book", this, this.languageBook._parent());
            if (this.languageBook.symbolWidth() != 4)
                throw new ConsistencyError("language_book", 4, this.languageBook.symbolWidth());
            if (!Objects.equals(this.phraseIdBook._root(), _root()))
                throw new ConsistencyError("phrase_id_book", _root(), this.phraseIdBook._root());
            if (!Objects.equals(this.phraseIdBook._parent(), this))
                throw new ConsistencyError("phrase_id_book", this, this.phraseIdBook._parent());
            if (this.phraseIdBook.symbolWidth() != 2)
                throw new ConsistencyError("phrase_id_book", 2, this.phraseIdBook.symbolWidth());
            if (!Objects.equals(this.phrasePool._root(), _root()))
                throw new ConsistencyError("phrase_pool", _root(), this.phrasePool._root());
            if (!Objects.equals(this.phrasePool._parent(), this))
                throw new ConsistencyError("phrase_pool", this, this.phrasePool._parent());
            if (this.phrasePool.count() != phraseCount())
                throw new ConsistencyError("phrase_pool", phraseCount(), this.phrasePool.count());
            _dirty = false;
        }
        private int phraseCount;
        private List<Long> bookSizes;
        private long payloadBytes;
        private List<Long> phraseOffsets;
        private PrefixBook countsBook;
        private PrefixBook literalBook;
        private PrefixBook languageBook;
        private PrefixBook phraseIdBook;
        private StringPool phrasePool;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        private byte[] _raw_countsBook;
        private byte[] _raw_literalBook;
        private byte[] _raw_languageBook;
        private byte[] _raw_phraseIdBook;
        private byte[] _raw_phrasePool;
        public int phraseCount() { return phraseCount; }
        public void setPhraseCount(int _v) { _dirty = true; phraseCount = _v; }

        /**
         * Byte lengths of counts/tags (1B), literal_bytes (1B), languages (4B), phrase_ids (2B).
         */
        public List<Long> bookSizes() { return bookSizes; }
        public void setBookSizes(List<Long> _v) { _dirty = true; bookSizes = _v; }
        public long payloadBytes() { return payloadBytes; }
        public void setPayloadBytes(long _v) { _dirty = true; payloadBytes = _v; }
        public List<Long> phraseOffsets() { return phraseOffsets; }
        public void setPhraseOffsets(List<Long> _v) { _dirty = true; phraseOffsets = _v; }
        public PrefixBook countsBook() { return countsBook; }
        public void setCountsBook(PrefixBook _v) { _dirty = true; countsBook = _v; }
        public PrefixBook literalBook() { return literalBook; }
        public void setLiteralBook(PrefixBook _v) { _dirty = true; literalBook = _v; }
        public PrefixBook languageBook() { return languageBook; }
        public void setLanguageBook(PrefixBook _v) { _dirty = true; languageBook = _v; }
        public PrefixBook phraseIdBook() { return phraseIdBook; }
        public void setPhraseIdBook(PrefixBook _v) { _dirty = true; phraseIdBook = _v; }
        public StringPool phrasePool() { return phrasePool; }
        public void setPhrasePool(StringPool _v) { _dirty = true; phrasePool = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_countsBook() { return _raw_countsBook; }
        public void set_raw_CountsBook(byte[] _v) { _dirty = true; _raw_countsBook = _v; }
        public byte[] _raw_literalBook() { return _raw_literalBook; }
        public void set_raw_LiteralBook(byte[] _v) { _dirty = true; _raw_literalBook = _v; }
        public byte[] _raw_languageBook() { return _raw_languageBook; }
        public void set_raw_LanguageBook(byte[] _v) { _dirty = true; _raw_languageBook = _v; }
        public byte[] _raw_phraseIdBook() { return _raw_phraseIdBook; }
        public void set_raw_PhraseIdBook(byte[] _v) { _dirty = true; _raw_phraseIdBook = _v; }
        public byte[] _raw_phrasePool() { return _raw_phrasePool; }
        public void set_raw_PhrasePool(byte[] _v) { _dirty = true; _raw_phrasePool = _v; }
    }

    /**
     * Actual Address / Entry Road Name dictionary (`0x10620440`): 5 prefix books + phrase & reference pools.
     */
    public static class PhraseDictionary5 extends KaitaiStruct.ReadWrite {
        public static PhraseDictionary5 fromFile(String fileName) throws IOException {
            return new PhraseDictionary5(new ByteBufferKaitaiStream(fileName));
        }
        public PhraseDictionary5() {
            this(null, null, null);
        }

        public PhraseDictionary5(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PhraseDictionary5(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public PhraseDictionary5(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.phraseCount = this._io.readU2le();
            this.referenceCount = this._io.readU2le();
            this.bookSizes = new ArrayList<Long>();
            for (int i = 0; i < 5; i++) {
                this.bookSizes.add(this._io.readU4le());
            }
            this.phrasePoolBytes = this._io.readU4le();
            this.payloadBytes = this._io.readU4le();
            this.phraseOffsets = new ArrayList<Long>();
            for (int i = 0; i < phraseCount(); i++) {
                this.phraseOffsets.add(this._io.readU4le());
            }
            this.referenceOffsets = new ArrayList<Long>();
            for (int i = 0; i < referenceCount(); i++) {
                this.referenceOffsets.add(this._io.readU4le());
            }
            this._raw_countsBook = this._io.readBytes(bookSizes().get(((int) 0)));
            KaitaiStream _io__raw_countsBook = new ByteBufferKaitaiStream(this._raw_countsBook);
            this.countsBook = new PrefixBook(_io__raw_countsBook, this, _root, 1);
            this.countsBook._read();
            this._raw_literalBook = this._io.readBytes(bookSizes().get(((int) 1)));
            KaitaiStream _io__raw_literalBook = new ByteBufferKaitaiStream(this._raw_literalBook);
            this.literalBook = new PrefixBook(_io__raw_literalBook, this, _root, 1);
            this.literalBook._read();
            this._raw_languageBook = this._io.readBytes(bookSizes().get(((int) 2)));
            KaitaiStream _io__raw_languageBook = new ByteBufferKaitaiStream(this._raw_languageBook);
            this.languageBook = new PrefixBook(_io__raw_languageBook, this, _root, 4);
            this.languageBook._read();
            this._raw_phraseIdBook = this._io.readBytes(bookSizes().get(((int) 3)));
            KaitaiStream _io__raw_phraseIdBook = new ByteBufferKaitaiStream(this._raw_phraseIdBook);
            this.phraseIdBook = new PrefixBook(_io__raw_phraseIdBook, this, _root, 2);
            this.phraseIdBook._read();
            this._raw_referenceIdBook = this._io.readBytes(bookSizes().get(((int) 4)));
            KaitaiStream _io__raw_referenceIdBook = new ByteBufferKaitaiStream(this._raw_referenceIdBook);
            this.referenceIdBook = new PrefixBook(_io__raw_referenceIdBook, this, _root, 2);
            this.referenceIdBook._read();
            this._raw_phrasePool = this._io.readBytes(phrasePoolBytes());
            KaitaiStream _io__raw_phrasePool = new ByteBufferKaitaiStream(this._raw_phrasePool);
            this.phrasePool = new StringPool(_io__raw_phrasePool, this, _root, phraseCount());
            this.phrasePool._read();
            this._raw_referencePool = this._io.readBytes(payloadBytes() - (((((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))) + bookSizes().get(((int) 4))) + phrasePoolBytes()));
            KaitaiStream _io__raw_referencePool = new ByteBufferKaitaiStream(this._raw_referencePool);
            this.referencePool = new StringPool(_io__raw_referencePool, this, _root, referenceCount());
            this.referencePool._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.bookSizes.size(); i++) {
            }
            for (int i = 0; i < this.phraseOffsets.size(); i++) {
            }
            for (int i = 0; i < this.referenceOffsets.size(); i++) {
            }
            this.countsBook._fetchInstances();
            this.literalBook._fetchInstances();
            this.languageBook._fetchInstances();
            this.phraseIdBook._fetchInstances();
            this.referenceIdBook._fetchInstances();
            this.phrasePool._fetchInstances();
            this.referencePool._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.phraseCount);
            this._io.writeU2le(this.referenceCount);
            for (int i = 0; i < this.bookSizes.size(); i++) {
                this._io.writeU4le(this.bookSizes.get(((Number) (i)).intValue()));
            }
            this._io.writeU4le(this.phrasePoolBytes);
            this._io.writeU4le(this.payloadBytes);
            for (int i = 0; i < this.phraseOffsets.size(); i++) {
                this._io.writeU4le(this.phraseOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.referenceOffsets.size(); i++) {
                this._io.writeU4le(this.referenceOffsets.get(((Number) (i)).intValue()));
            }
            final KaitaiStream _io__raw_countsBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 0)));
            this._io.addChildStream(_io__raw_countsBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 0))));
                final PhraseDictionary5 _this = this;
                _io__raw_countsBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_countsBook = _io__raw_countsBook.toByteArray();
                        if (_this._raw_countsBook.length != bookSizes().get(((int) 0)))
                            throw new ConsistencyError("raw(counts_book)", bookSizes().get(((int) 0)), _this._raw_countsBook.length);
                        parent.writeBytes(_this._raw_countsBook);
                    }
                });
            }
            this.countsBook._write_Seq(_io__raw_countsBook);
            final KaitaiStream _io__raw_literalBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 1)));
            this._io.addChildStream(_io__raw_literalBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 1))));
                final PhraseDictionary5 _this = this;
                _io__raw_literalBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_literalBook = _io__raw_literalBook.toByteArray();
                        if (_this._raw_literalBook.length != bookSizes().get(((int) 1)))
                            throw new ConsistencyError("raw(literal_book)", bookSizes().get(((int) 1)), _this._raw_literalBook.length);
                        parent.writeBytes(_this._raw_literalBook);
                    }
                });
            }
            this.literalBook._write_Seq(_io__raw_literalBook);
            final KaitaiStream _io__raw_languageBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 2)));
            this._io.addChildStream(_io__raw_languageBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 2))));
                final PhraseDictionary5 _this = this;
                _io__raw_languageBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_languageBook = _io__raw_languageBook.toByteArray();
                        if (_this._raw_languageBook.length != bookSizes().get(((int) 2)))
                            throw new ConsistencyError("raw(language_book)", bookSizes().get(((int) 2)), _this._raw_languageBook.length);
                        parent.writeBytes(_this._raw_languageBook);
                    }
                });
            }
            this.languageBook._write_Seq(_io__raw_languageBook);
            final KaitaiStream _io__raw_phraseIdBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 3)));
            this._io.addChildStream(_io__raw_phraseIdBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 3))));
                final PhraseDictionary5 _this = this;
                _io__raw_phraseIdBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_phraseIdBook = _io__raw_phraseIdBook.toByteArray();
                        if (_this._raw_phraseIdBook.length != bookSizes().get(((int) 3)))
                            throw new ConsistencyError("raw(phrase_id_book)", bookSizes().get(((int) 3)), _this._raw_phraseIdBook.length);
                        parent.writeBytes(_this._raw_phraseIdBook);
                    }
                });
            }
            this.phraseIdBook._write_Seq(_io__raw_phraseIdBook);
            final KaitaiStream _io__raw_referenceIdBook = new ByteBufferKaitaiStream(bookSizes().get(((int) 4)));
            this._io.addChildStream(_io__raw_referenceIdBook);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (bookSizes().get(((int) 4))));
                final PhraseDictionary5 _this = this;
                _io__raw_referenceIdBook.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_referenceIdBook = _io__raw_referenceIdBook.toByteArray();
                        if (_this._raw_referenceIdBook.length != bookSizes().get(((int) 4)))
                            throw new ConsistencyError("raw(reference_id_book)", bookSizes().get(((int) 4)), _this._raw_referenceIdBook.length);
                        parent.writeBytes(_this._raw_referenceIdBook);
                    }
                });
            }
            this.referenceIdBook._write_Seq(_io__raw_referenceIdBook);
            final KaitaiStream _io__raw_phrasePool = new ByteBufferKaitaiStream(phrasePoolBytes());
            this._io.addChildStream(_io__raw_phrasePool);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (phrasePoolBytes()));
                final PhraseDictionary5 _this = this;
                _io__raw_phrasePool.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_phrasePool = _io__raw_phrasePool.toByteArray();
                        if (_this._raw_phrasePool.length != phrasePoolBytes())
                            throw new ConsistencyError("raw(phrase_pool)", phrasePoolBytes(), _this._raw_phrasePool.length);
                        parent.writeBytes(_this._raw_phrasePool);
                    }
                });
            }
            this.phrasePool._write_Seq(_io__raw_phrasePool);
            final KaitaiStream _io__raw_referencePool = new ByteBufferKaitaiStream(payloadBytes() - (((((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))) + bookSizes().get(((int) 4))) + phrasePoolBytes()));
            this._io.addChildStream(_io__raw_referencePool);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (payloadBytes() - (((((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))) + bookSizes().get(((int) 4))) + phrasePoolBytes())));
                final PhraseDictionary5 _this = this;
                _io__raw_referencePool.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_referencePool = _io__raw_referencePool.toByteArray();
                        if (_this._raw_referencePool.length != payloadBytes() - (((((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))) + bookSizes().get(((int) 4))) + phrasePoolBytes()))
                            throw new ConsistencyError("raw(reference_pool)", payloadBytes() - (((((bookSizes().get(((int) 0)) + bookSizes().get(((int) 1))) + bookSizes().get(((int) 2))) + bookSizes().get(((int) 3))) + bookSizes().get(((int) 4))) + phrasePoolBytes()), _this._raw_referencePool.length);
                        parent.writeBytes(_this._raw_referencePool);
                    }
                });
            }
            this.referencePool._write_Seq(_io__raw_referencePool);
        }

        public void _check() {
            if (this.bookSizes.size() != 5)
                throw new ConsistencyError("book_sizes", 5, this.bookSizes.size());
            for (int i = 0; i < this.bookSizes.size(); i++) {
            }
            if (this.phraseOffsets.size() != phraseCount())
                throw new ConsistencyError("phrase_offsets", phraseCount(), this.phraseOffsets.size());
            for (int i = 0; i < this.phraseOffsets.size(); i++) {
            }
            if (this.referenceOffsets.size() != referenceCount())
                throw new ConsistencyError("reference_offsets", referenceCount(), this.referenceOffsets.size());
            for (int i = 0; i < this.referenceOffsets.size(); i++) {
            }
            if (!Objects.equals(this.countsBook._root(), _root()))
                throw new ConsistencyError("counts_book", _root(), this.countsBook._root());
            if (!Objects.equals(this.countsBook._parent(), this))
                throw new ConsistencyError("counts_book", this, this.countsBook._parent());
            if (this.countsBook.symbolWidth() != 1)
                throw new ConsistencyError("counts_book", 1, this.countsBook.symbolWidth());
            if (!Objects.equals(this.literalBook._root(), _root()))
                throw new ConsistencyError("literal_book", _root(), this.literalBook._root());
            if (!Objects.equals(this.literalBook._parent(), this))
                throw new ConsistencyError("literal_book", this, this.literalBook._parent());
            if (this.literalBook.symbolWidth() != 1)
                throw new ConsistencyError("literal_book", 1, this.literalBook.symbolWidth());
            if (!Objects.equals(this.languageBook._root(), _root()))
                throw new ConsistencyError("language_book", _root(), this.languageBook._root());
            if (!Objects.equals(this.languageBook._parent(), this))
                throw new ConsistencyError("language_book", this, this.languageBook._parent());
            if (this.languageBook.symbolWidth() != 4)
                throw new ConsistencyError("language_book", 4, this.languageBook.symbolWidth());
            if (!Objects.equals(this.phraseIdBook._root(), _root()))
                throw new ConsistencyError("phrase_id_book", _root(), this.phraseIdBook._root());
            if (!Objects.equals(this.phraseIdBook._parent(), this))
                throw new ConsistencyError("phrase_id_book", this, this.phraseIdBook._parent());
            if (this.phraseIdBook.symbolWidth() != 2)
                throw new ConsistencyError("phrase_id_book", 2, this.phraseIdBook.symbolWidth());
            if (!Objects.equals(this.referenceIdBook._root(), _root()))
                throw new ConsistencyError("reference_id_book", _root(), this.referenceIdBook._root());
            if (!Objects.equals(this.referenceIdBook._parent(), this))
                throw new ConsistencyError("reference_id_book", this, this.referenceIdBook._parent());
            if (this.referenceIdBook.symbolWidth() != 2)
                throw new ConsistencyError("reference_id_book", 2, this.referenceIdBook.symbolWidth());
            if (!Objects.equals(this.phrasePool._root(), _root()))
                throw new ConsistencyError("phrase_pool", _root(), this.phrasePool._root());
            if (!Objects.equals(this.phrasePool._parent(), this))
                throw new ConsistencyError("phrase_pool", this, this.phrasePool._parent());
            if (this.phrasePool.count() != phraseCount())
                throw new ConsistencyError("phrase_pool", phraseCount(), this.phrasePool.count());
            if (!Objects.equals(this.referencePool._root(), _root()))
                throw new ConsistencyError("reference_pool", _root(), this.referencePool._root());
            if (!Objects.equals(this.referencePool._parent(), this))
                throw new ConsistencyError("reference_pool", this, this.referencePool._parent());
            if (this.referencePool.count() != referenceCount())
                throw new ConsistencyError("reference_pool", referenceCount(), this.referencePool.count());
            _dirty = false;
        }
        private int phraseCount;
        private int referenceCount;
        private List<Long> bookSizes;
        private long phrasePoolBytes;
        private long payloadBytes;
        private List<Long> phraseOffsets;
        private List<Long> referenceOffsets;
        private PrefixBook countsBook;
        private PrefixBook literalBook;
        private PrefixBook languageBook;
        private PrefixBook phraseIdBook;
        private PrefixBook referenceIdBook;
        private StringPool phrasePool;
        private StringPool referencePool;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        private byte[] _raw_countsBook;
        private byte[] _raw_literalBook;
        private byte[] _raw_languageBook;
        private byte[] _raw_phraseIdBook;
        private byte[] _raw_referenceIdBook;
        private byte[] _raw_phrasePool;
        private byte[] _raw_referencePool;
        public int phraseCount() { return phraseCount; }
        public void setPhraseCount(int _v) { _dirty = true; phraseCount = _v; }
        public int referenceCount() { return referenceCount; }
        public void setReferenceCount(int _v) { _dirty = true; referenceCount = _v; }

        /**
         * Byte lengths of counts (1B), literal_bytes (1B), languages (4B), phrase_ids (2B), reference_ids (2B).
         */
        public List<Long> bookSizes() { return bookSizes; }
        public void setBookSizes(List<Long> _v) { _dirty = true; bookSizes = _v; }
        public long phrasePoolBytes() { return phrasePoolBytes; }
        public void setPhrasePoolBytes(long _v) { _dirty = true; phrasePoolBytes = _v; }
        public long payloadBytes() { return payloadBytes; }
        public void setPayloadBytes(long _v) { _dirty = true; payloadBytes = _v; }
        public List<Long> phraseOffsets() { return phraseOffsets; }
        public void setPhraseOffsets(List<Long> _v) { _dirty = true; phraseOffsets = _v; }
        public List<Long> referenceOffsets() { return referenceOffsets; }
        public void setReferenceOffsets(List<Long> _v) { _dirty = true; referenceOffsets = _v; }
        public PrefixBook countsBook() { return countsBook; }
        public void setCountsBook(PrefixBook _v) { _dirty = true; countsBook = _v; }
        public PrefixBook literalBook() { return literalBook; }
        public void setLiteralBook(PrefixBook _v) { _dirty = true; literalBook = _v; }
        public PrefixBook languageBook() { return languageBook; }
        public void setLanguageBook(PrefixBook _v) { _dirty = true; languageBook = _v; }
        public PrefixBook phraseIdBook() { return phraseIdBook; }
        public void setPhraseIdBook(PrefixBook _v) { _dirty = true; phraseIdBook = _v; }
        public PrefixBook referenceIdBook() { return referenceIdBook; }
        public void setReferenceIdBook(PrefixBook _v) { _dirty = true; referenceIdBook = _v; }
        public StringPool phrasePool() { return phrasePool; }
        public void setPhrasePool(StringPool _v) { _dirty = true; phrasePool = _v; }
        public StringPool referencePool() { return referencePool; }
        public void setReferencePool(StringPool _v) { _dirty = true; referencePool = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_countsBook() { return _raw_countsBook; }
        public void set_raw_CountsBook(byte[] _v) { _dirty = true; _raw_countsBook = _v; }
        public byte[] _raw_literalBook() { return _raw_literalBook; }
        public void set_raw_LiteralBook(byte[] _v) { _dirty = true; _raw_literalBook = _v; }
        public byte[] _raw_languageBook() { return _raw_languageBook; }
        public void set_raw_LanguageBook(byte[] _v) { _dirty = true; _raw_languageBook = _v; }
        public byte[] _raw_phraseIdBook() { return _raw_phraseIdBook; }
        public void set_raw_PhraseIdBook(byte[] _v) { _dirty = true; _raw_phraseIdBook = _v; }
        public byte[] _raw_referenceIdBook() { return _raw_referenceIdBook; }
        public void set_raw_ReferenceIdBook(byte[] _v) { _dirty = true; _raw_referenceIdBook = _v; }
        public byte[] _raw_phrasePool() { return _raw_phrasePool; }
        public void set_raw_PhrasePool(byte[] _v) { _dirty = true; _raw_phrasePool = _v; }
        public byte[] _raw_referencePool() { return _raw_referencePool; }
        public void set_raw_ReferencePool(byte[] _v) { _dirty = true; _raw_referencePool = _v; }
    }

    /**
     * Framing envelope for one physical master POI record `[record_offset[i], record_offset[i+1])`.
     * Attributes appear in ascending descriptor bit order:
     * - NAUC (14 bits): 0=Point, 1=Multi New Name, 2=EU Multi Language Admin Area,
     *   3=Airport Abbr, 4=Brand Icon, 5=DataVendor, 6=MutilPhoneNumber, 7=Category Comp,
     *   8=Parent ID, 9=Actual Address, 10=Entry Road Name, 11=DynamicData,
     *   12=Wide City Data, 13=Instate Cat (0 inline bytes).
     * - EU (12 bits): 0=Point, 1=Multi New Name, 2=EU Multi Language Admin Area,
     *   3=Airport Abbr, 4=Brand Icon, 5=MutilPhoneNumber, 6=Parent ID, 7=Category Comp,
     *   8=Actual Address, 9=Entry Road Name, 10=Michelin Data (0/44 bitmap rows on F11),
     *   11=Instate Cat (0 inline bytes).
     * - ANZ (11 bits): 0=Point, 1=Multi New Name, 2=EU Multi Language Admin Area,
     *   3=Airport Abbr, 4=Brand Icon, 5=MutilPhoneNumber, 6=Parent ID, 7=Category Comp,
     *   8=Actual Address, 9=Entry Road Name, 10=Instate Cat (0 inline bytes).
     * 
     * When `Multi New Name` (bit 1) is absent (`(bitmap_mask & 2) == 0`), all leading
     * byte-aligned attributes up to `Category Comp` are directly parsed in `seq`. When bit 1
     * is present, `Multi New Name` is an LSB-first prefix-coded bit-stream using runtime
     * codebooks from `multi_new_name_dict`, so `tail_raw` preserves the remaining record body.
     * Individual attributes can also be parsed standalone via `point_v2`, `eu_admin_area`,
     * `airport_abbr`, `brand_icon`, `data_vendor`, `phone_number_list`, `parent_id_v2`,
     * `dynamic_data`, and `wide_city_data`.
     */
    public static class PoiRecordFrame extends KaitaiStruct.ReadWrite {
        public PoiRecordFrame(int bitmapMask, boolean isNauc) {
            this(null, null, null, bitmapMask, isNauc);
        }

        public PoiRecordFrame(KaitaiStream _io, int bitmapMask, boolean isNauc) {
            this(_io, null, null, bitmapMask, isNauc);
        }

        public PoiRecordFrame(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int bitmapMask, boolean isNauc) {
            this(_io, _parent, null, bitmapMask, isNauc);
        }

        public PoiRecordFrame(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiMasterRecord _root, int bitmapMask, boolean isNauc) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.bitmapMask = bitmapMask;
            this.isNauc = isNauc;
        }
        public void _read() {
            this.selector = this._io.readU1();
            if ((bitmapMask() & 1) != 0) {
                this.point = new PointV2(this._io, this, _root);
                this.point._read();
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 4) != 0)) ) {
                this.adminArea = new EuAdminArea(this._io, this, _root);
                this.adminArea._read();
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 8) != 0)) ) {
                this.airportAbbr = new AirportAbbr(this._io, this, _root);
                this.airportAbbr._read();
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 16) != 0)) ) {
                this.brandIcon = new BrandIcon(this._io, this, _root);
                this.brandIcon._read();
            }
            if ( ((isNauc()) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 32) != 0)) ) {
                this.dataVendor = new DataVendor(this._io, this, _root);
                this.dataVendor._read();
            }
            if ( (((bitmapMask() & 2) == 0) && ( (( ((isNauc()) && ((bitmapMask() & 64) != 0)) ) || ( ((!(isNauc())) && ((bitmapMask() & 32) != 0)) )) )) ) {
                this.phoneNumbers = new PhoneNumberList(this._io, this, _root);
                this.phoneNumbers._read();
            }
            if ( ((!(isNauc())) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 64) != 0)) ) {
                this.parentIdAnz = new ParentIdV2(this._io, this, _root);
                this.parentIdAnz._read();
            }
            this.tailRaw = this._io.readBytesFull();
            _dirty = false;
        }

        public void _fetchInstances() {
            if ((bitmapMask() & 1) != 0) {
                this.point._fetchInstances();
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 4) != 0)) ) {
                this.adminArea._fetchInstances();
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 8) != 0)) ) {
                this.airportAbbr._fetchInstances();
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 16) != 0)) ) {
                this.brandIcon._fetchInstances();
            }
            if ( ((isNauc()) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 32) != 0)) ) {
                this.dataVendor._fetchInstances();
            }
            if ( (((bitmapMask() & 2) == 0) && ( (( ((isNauc()) && ((bitmapMask() & 64) != 0)) ) || ( ((!(isNauc())) && ((bitmapMask() & 32) != 0)) )) )) ) {
                this.phoneNumbers._fetchInstances();
            }
            if ( ((!(isNauc())) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 64) != 0)) ) {
                this.parentIdAnz._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.selector);
            if ((bitmapMask() & 1) != 0) {
                this.point._write_Seq(this._io);
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 4) != 0)) ) {
                this.adminArea._write_Seq(this._io);
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 8) != 0)) ) {
                this.airportAbbr._write_Seq(this._io);
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 16) != 0)) ) {
                this.brandIcon._write_Seq(this._io);
            }
            if ( ((isNauc()) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 32) != 0)) ) {
                this.dataVendor._write_Seq(this._io);
            }
            if ( (((bitmapMask() & 2) == 0) && ( (( ((isNauc()) && ((bitmapMask() & 64) != 0)) ) || ( ((!(isNauc())) && ((bitmapMask() & 32) != 0)) )) )) ) {
                this.phoneNumbers._write_Seq(this._io);
            }
            if ( ((!(isNauc())) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 64) != 0)) ) {
                this.parentIdAnz._write_Seq(this._io);
            }
            this._io.writeBytes(this.tailRaw);
            if (!(this._io.isEof()))
                throw new ConsistencyError("tail_raw", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if ((bitmapMask() & 1) != 0) {
                if (!Objects.equals(this.point._root(), _root()))
                    throw new ConsistencyError("point", _root(), this.point._root());
                if (!Objects.equals(this.point._parent(), this))
                    throw new ConsistencyError("point", this, this.point._parent());
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 4) != 0)) ) {
                if (!Objects.equals(this.adminArea._root(), _root()))
                    throw new ConsistencyError("admin_area", _root(), this.adminArea._root());
                if (!Objects.equals(this.adminArea._parent(), this))
                    throw new ConsistencyError("admin_area", this, this.adminArea._parent());
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 8) != 0)) ) {
                if (!Objects.equals(this.airportAbbr._root(), _root()))
                    throw new ConsistencyError("airport_abbr", _root(), this.airportAbbr._root());
                if (!Objects.equals(this.airportAbbr._parent(), this))
                    throw new ConsistencyError("airport_abbr", this, this.airportAbbr._parent());
            }
            if ( (((bitmapMask() & 2) == 0) && ((bitmapMask() & 16) != 0)) ) {
                if (!Objects.equals(this.brandIcon._root(), _root()))
                    throw new ConsistencyError("brand_icon", _root(), this.brandIcon._root());
                if (!Objects.equals(this.brandIcon._parent(), this))
                    throw new ConsistencyError("brand_icon", this, this.brandIcon._parent());
            }
            if ( ((isNauc()) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 32) != 0)) ) {
                if (!Objects.equals(this.dataVendor._root(), _root()))
                    throw new ConsistencyError("data_vendor", _root(), this.dataVendor._root());
                if (!Objects.equals(this.dataVendor._parent(), this))
                    throw new ConsistencyError("data_vendor", this, this.dataVendor._parent());
            }
            if ( (((bitmapMask() & 2) == 0) && ( (( ((isNauc()) && ((bitmapMask() & 64) != 0)) ) || ( ((!(isNauc())) && ((bitmapMask() & 32) != 0)) )) )) ) {
                if (!Objects.equals(this.phoneNumbers._root(), _root()))
                    throw new ConsistencyError("phone_numbers", _root(), this.phoneNumbers._root());
                if (!Objects.equals(this.phoneNumbers._parent(), this))
                    throw new ConsistencyError("phone_numbers", this, this.phoneNumbers._parent());
            }
            if ( ((!(isNauc())) && ((bitmapMask() & 2) == 0) && ((bitmapMask() & 64) != 0)) ) {
                if (!Objects.equals(this.parentIdAnz._root(), _root()))
                    throw new ConsistencyError("parent_id_anz", _root(), this.parentIdAnz._root());
                if (!Objects.equals(this.parentIdAnz._parent(), this))
                    throw new ConsistencyError("parent_id_anz", this, this.parentIdAnz._parent());
            }
            _dirty = false;
        }
        private int selector;
        private PointV2 point;
        private EuAdminArea adminArea;
        private AirportAbbr airportAbbr;
        private BrandIcon brandIcon;
        private DataVendor dataVendor;
        private PhoneNumberList phoneNumbers;
        private ParentIdV2 parentIdAnz;
        private byte[] tailRaw;
        private int bitmapMask;
        private boolean isNauc;
        private PoiMasterRecord _root;
        private KaitaiStruct.ReadWrite _parent;

        /**
         * Zero-based ordinal selecting a row in `attribute_bitmap_book`.
         */
        public int selector() { return selector; }
        public void setSelector(int _v) { _dirty = true; selector = _v; }
        public PointV2 point() { return point; }
        public void setPoint(PointV2 _v) { _dirty = true; point = _v; }
        public EuAdminArea adminArea() { return adminArea; }
        public void setAdminArea(EuAdminArea _v) { _dirty = true; adminArea = _v; }
        public AirportAbbr airportAbbr() { return airportAbbr; }
        public void setAirportAbbr(AirportAbbr _v) { _dirty = true; airportAbbr = _v; }
        public BrandIcon brandIcon() { return brandIcon; }
        public void setBrandIcon(BrandIcon _v) { _dirty = true; brandIcon = _v; }
        public DataVendor dataVendor() { return dataVendor; }
        public void setDataVendor(DataVendor _v) { _dirty = true; dataVendor = _v; }
        public PhoneNumberList phoneNumbers() { return phoneNumbers; }
        public void setPhoneNumbers(PhoneNumberList _v) { _dirty = true; phoneNumbers = _v; }
        public ParentIdV2 parentIdAnz() { return parentIdAnz; }
        public void setParentIdAnz(ParentIdV2 _v) { _dirty = true; parentIdAnz = _v; }

        /**
         * Remaining record bytes:
         * - If `(bitmap_mask & 2) != 0`: `Multi New Name` bit-stream followed by byte-aligned
         *   attributes (`EU Multi Language Admin Area`..`MutilPhoneNumber`), bit-stream `Category Comp`
         *   (starting byte-aligned `(bp+7)>>3` with a `u1` category count followed by `n` bit-packed
         *   categories, then preceded by byte-aligned `Parent ID` on ANZ or followed by byte-aligned
         *   `Parent ID` on NAUC; when `Parent ID` is absent, `Actual Address`/`Entry Road Name`
         *   continue at the unaligned `Category Comp` end bit), bit-stream `Actual Address` and
         *   `Entry Road Name`, zero padding to byte boundary, and optional byte-aligned
         *   `DynamicData` and `Wide City Data`.
         * - 100% scan verified across all cells/records: A4 (`4,556,713` records, 0 without
         *   `Multi New Name`, 0 omitted-alt, 0 nonzero pad bits), K8 (`738,322` records,
         *   0 without `Multi New Name`, 0 omitted-alt, 0 nonzero pad bits), and A12 (`6,542,764`
         *   records: `3` without `Multi New Name` on bitmap rows `107`/`130`, `0` nonzero pad bits).
         * - Note on `Entry Road Name`: on A12, `775,662` records end their final primary+reference
         *   tuple on an exact byte boundary (`bp_pre_alt % 8 == 0`); `775,346` include the trailing
         *   `alt_presence = 0` symbol (`0b0` + 7 zero pad bits, serialized as a trailing `0x00` byte),
         *   whereas `316` A12 records omit that trailing `0x00` byte (`203` at EOF, `112` before
         *   `Wide City Data`, `1` before `DynamicData`). Native `0x10620b64` (`0x1061fc00`)
         *   unconditionally calls `0x106043f0` for `alt_presence`, which reads past the boundary
         *   on those `316` compiler-omitted records. Across all `316` cases: `c012 == (1, 0, 0)`,
         *   `has_ref == false`, `Parent ID` is absent, and `314/316` cluster in a single regional
         *   slice (`WI: 290`, `MI: 22`, `IL: 2`, plus `PR: 2`) across `149` cells that also contain
         *   normal included-aligned records (even on identical ERN strings such as `Leon Rd` or
         *   `Main St`), indicating a regional compiler trailing-zero-byte omission quirk rather than
         *   a syntactic bit-stream rule. `Actual Address` (`49,516` A4 / `384,994` A12 / `8,561` K8)
         *   and `Multi New Name` have `0` omitted-alt cases across all three cards.
         */
        public byte[] tailRaw() { return tailRaw; }
        public void setTailRaw(byte[] _v) { _dirty = true; tailRaw = _v; }
        public int bitmapMask() { return bitmapMask; }
        public void setBitmapMask(int _v) { _dirty = true; bitmapMask = _v; }
        public boolean isNauc() { return isNauc; }
        public void setIsNauc(boolean _v) { _dirty = true; isNauc = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Point (`0x03000000`, PointV2Impl `0x10610398`): two 2-microdegree displacements relative to spatial cell SW corner.
     */
    public static class PointV2 extends KaitaiStruct.ReadWrite {
        public static PointV2 fromFile(String fileName) throws IOException {
            return new PointV2(new ByteBufferKaitaiStream(fileName));
        }
        public PointV2() {
            this(null, null, null);
        }

        public PointV2(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PointV2(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent) {
            this(_io, _parent, null);
        }

        public PointV2(KaitaiStream _io, PoiMasterRecord.PoiRecordFrame _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.lonDelta = new VlqZigzagS4(this._io, this, _root);
            this.lonDelta._read();
            this.latDelta = new VlqZigzagS4(this._io, this, _root);
            this.latDelta._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.lonDelta._fetchInstances();
            this.latDelta._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.lonDelta._write_Seq(this._io);
            this.latDelta._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.lonDelta._root(), _root()))
                throw new ConsistencyError("lon_delta", _root(), this.lonDelta._root());
            if (!Objects.equals(this.lonDelta._parent(), this))
                throw new ConsistencyError("lon_delta", this, this.lonDelta._parent());
            if (!Objects.equals(this.latDelta._root(), _root()))
                throw new ConsistencyError("lat_delta", _root(), this.latDelta._root());
            if (!Objects.equals(this.latDelta._parent(), this))
                throw new ConsistencyError("lat_delta", this, this.latDelta._parent());
            _dirty = false;
        }
        private VlqZigzagS4 lonDelta;
        private VlqZigzagS4 latDelta;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PoiRecordFrame _parent;
        public VlqZigzagS4 lonDelta() { return lonDelta; }
        public void setLonDelta(VlqZigzagS4 _v) { _dirty = true; lonDelta = _v; }
        public VlqZigzagS4 latDelta() { return latDelta; }
        public void setLatDelta(VlqZigzagS4 _v) { _dirty = true; latDelta = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PoiRecordFrame _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PoiRecordFrame _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Canonical prefix codebook used by Multi New Name, Category Comp, Actual Address,
     * and Entry Road Name (45 books across A4/A12/K8: 15 each).
     * In `0x10603f78` / `0x10603c10` / `0x10603dc4` / `0x10604130`: when
     * `symbol_pointer_count < 3` (1 active symbol, e.g. K8 `Actual Address` and
     * `Entry Road Name` language books), the decoder consumes 0 bitstream bits and
     * returns symbol 0.
     */
    public static class PrefixBook extends KaitaiStruct.ReadWrite {
        public PrefixBook(int symbolWidth) {
            this(null, null, null, symbolWidth);
        }

        public PrefixBook(KaitaiStream _io, int symbolWidth) {
            this(_io, null, null, symbolWidth);
        }

        public PrefixBook(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int symbolWidth) {
            this(_io, _parent, null, symbolWidth);
        }

        public PrefixBook(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiMasterRecord _root, int symbolWidth) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.symbolWidth = symbolWidth;
        }
        public void _read() {
            this.totalBytes = this._io.readU4le();
            this.reservedZero4 = this._io.readU4le();
            this.groupCount = this._io.readU4le();
            this.groupTableOffset = this._io.readU4le();
            this.symbolPointerCount = this._io.readU4le();
            this.symbolPointerOffset = this._io.readU4le();
            this.symbolDataOffset = this._io.readU4le();
            this.missSentinel = this._io.readU4le();
            this.groups = new ArrayList<PrefixCodeGroup>();
            for (int i = 0; i < groupCount(); i++) {
                PrefixCodeGroup _t_groups = new PrefixCodeGroup(this._io, this, _root);
                try {
                    _t_groups._read();
                } finally {
                    this.groups.add(_t_groups);
                }
            }
            this.symbolPointers = new ArrayList<Long>();
            for (int i = 0; i < symbolPointerCount(); i++) {
                this.symbolPointers.add(this._io.readU4le());
            }
            this.symbols = new ArrayList<byte[]>();
            for (int i = 0; i < symbolPointerCount() - 1; i++) {
                this.symbols.add(this._io.readBytes(symbolWidth()));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.groups.size(); i++) {
                this.groups.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.symbolPointers.size(); i++) {
            }
            for (int i = 0; i < this.symbols.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.totalBytes);
            this._io.writeU4le(this.reservedZero4);
            this._io.writeU4le(this.groupCount);
            this._io.writeU4le(this.groupTableOffset);
            this._io.writeU4le(this.symbolPointerCount);
            this._io.writeU4le(this.symbolPointerOffset);
            this._io.writeU4le(this.symbolDataOffset);
            this._io.writeU4le(this.missSentinel);
            for (int i = 0; i < this.groups.size(); i++) {
                this.groups.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.symbolPointers.size(); i++) {
                this._io.writeU4le(this.symbolPointers.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.symbols.size(); i++) {
                this._io.writeBytes(this.symbols.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.groups.size() != groupCount())
                throw new ConsistencyError("groups", groupCount(), this.groups.size());
            for (int i = 0; i < this.groups.size(); i++) {
                if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("groups", _root(), this.groups.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("groups", this, this.groups.get(((Number) (i)).intValue())._parent());
            }
            if (this.symbolPointers.size() != symbolPointerCount())
                throw new ConsistencyError("symbol_pointers", symbolPointerCount(), this.symbolPointers.size());
            for (int i = 0; i < this.symbolPointers.size(); i++) {
            }
            if (this.symbols.size() != symbolPointerCount() - 1)
                throw new ConsistencyError("symbols", symbolPointerCount() - 1, this.symbols.size());
            for (int i = 0; i < this.symbols.size(); i++) {
                if (this.symbols.get(((Number) (i)).intValue()).length != symbolWidth())
                    throw new ConsistencyError("symbols", symbolWidth(), this.symbols.get(((Number) (i)).intValue()).length);
            }
            _dirty = false;
        }
        private long totalBytes;
        private long reservedZero4;
        private long groupCount;
        private long groupTableOffset;
        private long symbolPointerCount;
        private long symbolPointerOffset;
        private long symbolDataOffset;
        private long missSentinel;
        private List<PrefixCodeGroup> groups;
        private List<Long> symbolPointers;
        private List<byte[]> symbols;
        private int symbolWidth;
        private PoiMasterRecord _root;
        private KaitaiStruct.ReadWrite _parent;
        public long totalBytes() { return totalBytes; }
        public void setTotalBytes(long _v) { _dirty = true; totalBytes = _v; }

        /**
         * Unread by `0x10603958`/`0x10603a28`/`0x1063b994`; 0 in all 45 stock books.
         */
        public long reservedZero4() { return reservedZero4; }
        public void setReservedZero4(long _v) { _dirty = true; reservedZero4 = _v; }
        public long groupCount() { return groupCount; }
        public void setGroupCount(long _v) { _dirty = true; groupCount = _v; }

        /**
         * Relative offset of group table (32 in all 45 stock books).
         */
        public long groupTableOffset() { return groupTableOffset; }
        public void setGroupTableOffset(long _v) { _dirty = true; groupTableOffset = _v; }

        /**
         * Active symbol count + 1 (includes terminal end pointer equal to total_bytes).
         */
        public long symbolPointerCount() { return symbolPointerCount; }
        public void setSymbolPointerCount(long _v) { _dirty = true; symbolPointerCount = _v; }
        public long symbolPointerOffset() { return symbolPointerOffset; }
        public void setSymbolPointerOffset(long _v) { _dirty = true; symbolPointerOffset = _v; }
        public long symbolDataOffset() { return symbolDataOffset; }
        public void setSymbolDataOffset(long _v) { _dirty = true; symbolDataOffset = _v; }

        /**
         * Compared with computed symbol-pointer table offset (`cmp lr, r1` at `0x10603a78`
         * and `0x1063ba6c`); returns miss (`0`) on match. Always 0 in all 45 stock books
         * (where pointer offsets are >= 32 + 12*group_count).
         */
        public long missSentinel() { return missSentinel; }
        public void setMissSentinel(long _v) { _dirty = true; missSentinel = _v; }
        public List<PrefixCodeGroup> groups() { return groups; }
        public void setGroups(List<PrefixCodeGroup> _v) { _dirty = true; groups = _v; }
        public List<Long> symbolPointers() { return symbolPointers; }
        public void setSymbolPointers(List<Long> _v) { _dirty = true; symbolPointers = _v; }
        public List<byte[]> symbols() { return symbols; }
        public void setSymbols(List<byte[]> _v) { _dirty = true; symbols = _v; }
        public int symbolWidth() { return symbolWidth; }
        public void setSymbolWidth(int _v) { _dirty = true; symbolWidth = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class PrefixCodeGroup extends KaitaiStruct.ReadWrite {
        public static PrefixCodeGroup fromFile(String fileName) throws IOException {
            return new PrefixCodeGroup(new ByteBufferKaitaiStream(fileName));
        }
        public PrefixCodeGroup() {
            this(null, null, null);
        }

        public PrefixCodeGroup(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PrefixCodeGroup(KaitaiStream _io, PoiMasterRecord.PrefixBook _parent) {
            this(_io, _parent, null);
        }

        public PrefixCodeGroup(KaitaiStream _io, PoiMasterRecord.PrefixBook _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstCodeLeftAligned = this._io.readU4le();
            this.firstPointerOffset = this._io.readU4le();
            this.bitWidth = this._io.readU1();
            this.countMod256 = this._io.readU1();
            this.reservedZero = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.firstCodeLeftAligned);
            this._io.writeU4le(this.firstPointerOffset);
            this._io.writeU1(this.bitWidth);
            this._io.writeU1(this.countMod256);
            this._io.writeU2le(this.reservedZero);
        }

        public void _check() {
            _dirty = false;
        }
        private long firstCodeLeftAligned;
        private long firstPointerOffset;
        private int bitWidth;
        private int countMod256;
        private int reservedZero;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PrefixBook _parent;

        /**
         * First code in group shifted left by (32 - bit_width).
         */
        public long firstCodeLeftAligned() { return firstCodeLeftAligned; }
        public void setFirstCodeLeftAligned(long _v) { _dirty = true; firstCodeLeftAligned = _v; }

        /**
         * Book-relative offset into symbol_pointers.
         */
        public long firstPointerOffset() { return firstPointerOffset; }
        public void setFirstPointerOffset(long _v) { _dirty = true; firstPointerOffset = _v; }
        public int bitWidth() { return bitWidth; }
        public void setBitWidth(int _v) { _dirty = true; bitWidth = _v; }

        /**
         * Active symbol count in this group modulo 256 (unread by `0x1063b994`; actual count comes from pointer span).
         */
        public int countMod256() { return countMod256; }
        public void setCountMod256(int _v) { _dirty = true; countMod256 = _v; }

        /**
         * Unread by `0x1063b994`/`0x10603a28`; 0 in all groups across all 45 stock books.
         */
        public int reservedZero() { return reservedZero; }
        public void setReservedZero(int _v) { _dirty = true; reservedZero = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PrefixBook _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PrefixBook _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Instate Cat scope dictionary (`0x10600058`): COUNTRY:STATE names mapped to scope indices.
     */
    public static class ScopeDictionary extends KaitaiStruct.ReadWrite {
        public static ScopeDictionary fromFile(String fileName) throws IOException {
            return new ScopeDictionary(new ByteBufferKaitaiStream(fileName));
        }
        public ScopeDictionary() {
            this(null, null, null);
        }

        public ScopeDictionary(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ScopeDictionary(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public ScopeDictionary(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rowCount = this._io.readU2le();
            this.tableBytes = this._io.readU4le();
            this.textBytes = this._io.readU4le();
            this.rows = new ArrayList<ScopeRow>();
            for (int i = 0; i < rowCount(); i++) {
                ScopeRow _t_rows = new ScopeRow(this._io, this, _root);
                try {
                    _t_rows._read();
                } finally {
                    this.rows.add(_t_rows);
                }
            }
            this._raw_textPool = this._io.readBytes(textBytes());
            KaitaiStream _io__raw_textPool = new ByteBufferKaitaiStream(this._raw_textPool);
            this.textPool = new ScopeTextPool(_io__raw_textPool, this, _root, rows());
            this.textPool._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.rows.size(); i++) {
                this.rows.get(((Number) (i)).intValue())._fetchInstances();
            }
            this.textPool._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.rowCount);
            this._io.writeU4le(this.tableBytes);
            this._io.writeU4le(this.textBytes);
            for (int i = 0; i < this.rows.size(); i++) {
                this.rows.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            final KaitaiStream _io__raw_textPool = new ByteBufferKaitaiStream(textBytes());
            this._io.addChildStream(_io__raw_textPool);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (textBytes()));
                final ScopeDictionary _this = this;
                _io__raw_textPool.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_textPool = _io__raw_textPool.toByteArray();
                        if (_this._raw_textPool.length != textBytes())
                            throw new ConsistencyError("raw(text_pool)", textBytes(), _this._raw_textPool.length);
                        parent.writeBytes(_this._raw_textPool);
                    }
                });
            }
            this.textPool._write_Seq(_io__raw_textPool);
        }

        public void _check() {
            if (this.rows.size() != rowCount())
                throw new ConsistencyError("rows", rowCount(), this.rows.size());
            for (int i = 0; i < this.rows.size(); i++) {
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("rows", _root(), this.rows.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("rows", this, this.rows.get(((Number) (i)).intValue())._parent());
            }
            if (!Objects.equals(this.textPool._root(), _root()))
                throw new ConsistencyError("text_pool", _root(), this.textPool._root());
            if (!Objects.equals(this.textPool._parent(), this))
                throw new ConsistencyError("text_pool", this, this.textPool._parent());
            if (!Objects.equals(this.textPool.rows(), rows()))
                throw new ConsistencyError("text_pool", rows(), this.textPool.rows());
            _dirty = false;
        }
        private int rowCount;
        private long tableBytes;
        private long textBytes;
        private List<ScopeRow> rows;
        private ScopeTextPool textPool;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        private byte[] _raw_textPool;
        public int rowCount() { return rowCount; }
        public void setRowCount(int _v) { _dirty = true; rowCount = _v; }
        public long tableBytes() { return tableBytes; }
        public void setTableBytes(long _v) { _dirty = true; tableBytes = _v; }
        public long textBytes() { return textBytes; }
        public void setTextBytes(long _v) { _dirty = true; textBytes = _v; }
        public List<ScopeRow> rows() { return rows; }
        public void setRows(List<ScopeRow> _v) { _dirty = true; rows = _v; }
        public ScopeTextPool textPool() { return textPool; }
        public void setTextPool(ScopeTextPool _v) { _dirty = true; textPool = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_textPool() { return _raw_textPool; }
        public void set_raw_TextPool(byte[] _v) { _dirty = true; _raw_textPool = _v; }
    }
    public static class ScopeRow extends KaitaiStruct.ReadWrite {
        public static ScopeRow fromFile(String fileName) throws IOException {
            return new ScopeRow(new ByteBufferKaitaiStream(fileName));
        }
        public ScopeRow() {
            this(null, null, null);
        }

        public ScopeRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ScopeRow(KaitaiStream _io, PoiMasterRecord.ScopeDictionary _parent) {
            this(_io, _parent, null);
        }

        public ScopeRow(KaitaiStream _io, PoiMasterRecord.ScopeDictionary _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nameLen = this._io.readU1();
            this.scopeId = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.nameLen);
            this._io.writeU2le(this.scopeId);
        }

        public void _check() {
            _dirty = false;
        }
        private int nameLen;
        private int scopeId;
        private PoiMasterRecord _root;
        private PoiMasterRecord.ScopeDictionary _parent;
        public int nameLen() { return nameLen; }
        public void setNameLen(int _v) { _dirty = true; nameLen = _v; }
        public int scopeId() { return scopeId; }
        public void setScopeId(int _v) { _dirty = true; scopeId = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.ScopeDictionary _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.ScopeDictionary _v) { _dirty = true; _parent = _v; }
    }
    public static class ScopeTextPool extends KaitaiStruct.ReadWrite {
        public ScopeTextPool(List<ScopeRow> rows) {
            this(null, null, null, rows);
        }

        public ScopeTextPool(KaitaiStream _io, List<ScopeRow> rows) {
            this(_io, null, null, rows);
        }

        public ScopeTextPool(KaitaiStream _io, PoiMasterRecord.ScopeDictionary _parent, List<ScopeRow> rows) {
            this(_io, _parent, null, rows);
        }

        public ScopeTextPool(KaitaiStream _io, PoiMasterRecord.ScopeDictionary _parent, PoiMasterRecord _root, List<ScopeRow> rows) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.rows = rows;
        }
        public void _read() {
            this.names = new ArrayList<String>();
            for (int i = 0; i < rows().size(); i++) {
                this.names.add(new String(this._io.readBytes(rows().get(((Number) (i)).intValue()).nameLen()), StandardCharsets.US_ASCII));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.names.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.names.size(); i++) {
                this._io.writeBytes((this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")));
            }
        }

        public void _check() {
            if (this.names.size() != rows().size())
                throw new ConsistencyError("names", rows().size(), this.names.size());
            for (int i = 0; i < this.names.size(); i++) {
                if ((this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length != rows().get(((Number) (i)).intValue()).nameLen())
                    throw new ConsistencyError("names", rows().get(((Number) (i)).intValue()).nameLen(), (this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length);
            }
            _dirty = false;
        }
        private List<String> names;
        private List<ScopeRow> rows;
        private PoiMasterRecord _root;
        private PoiMasterRecord.ScopeDictionary _parent;
        public List<String> names() { return names; }
        public void setNames(List<String> _v) { _dirty = true; names = _v; }
        public List<ScopeRow> rows() { return rows; }
        public void setRows(List<ScopeRow> _v) { _dirty = true; rows = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.ScopeDictionary _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.ScopeDictionary _v) { _dirty = true; _parent = _v; }
    }
    public static class SectionDescriptor extends KaitaiStruct.ReadWrite {
        public static SectionDescriptor fromFile(String fileName) throws IOException {
            return new SectionDescriptor(new ByteBufferKaitaiStream(fileName));
        }
        public SectionDescriptor() {
            this(null, null, null);
        }

        public SectionDescriptor(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionDescriptor(KaitaiStream _io, PoiMasterRecord.DescriptorTable _parent) {
            this(_io, _parent, null);
        }

        public SectionDescriptor(KaitaiStream _io, PoiMasterRecord.DescriptorTable _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.name = new String(KaitaiStream.bytesTerminate(this._io.readBytes(32), (byte) 0, false), StandardCharsets.US_ASCII);
            this.version = this._io.readU4le();
            this.primaryOffset = this._io.readU4le();
            this.secondaryOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.name).getBytes(Charset.forName("ASCII")), 32, (byte) 0, (byte) 0);
            this._io.writeU4le(this.version);
            this._io.writeU4le(this.primaryOffset);
            this._io.writeU4le(this.secondaryOffset);
        }

        public void _check() {
            if ((this.name).getBytes(Charset.forName("ASCII")).length > 32)
                throw new ConsistencyError("name", 32, (this.name).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("name", -1, KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String name;
        private long version;
        private long primaryOffset;
        private long secondaryOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord.DescriptorTable _parent;
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }
        public long version() { return version; }
        public void setVersion(long _v) { _dirty = true; version = _v; }
        public long primaryOffset() { return primaryOffset; }
        public void setPrimaryOffset(long _v) { _dirty = true; primaryOffset = _v; }
        public long secondaryOffset() { return secondaryOffset; }
        public void setSecondaryOffset(long _v) { _dirty = true; secondaryOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.DescriptorTable _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.DescriptorTable _v) { _dirty = true; _parent = _v; }
    }
    public static class SpatialCell extends KaitaiStruct.ReadWrite {
        public static SpatialCell fromFile(String fileName) throws IOException {
            return new SpatialCell(new ByteBufferKaitaiStream(fileName));
        }
        public SpatialCell() {
            this(null, null, null);
        }

        public SpatialCell(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpatialCell(KaitaiStream _io, PoiMasterRecord.SpatialDirectoryRow _parent) {
            this(_io, _parent, null);
        }

        public SpatialCell(KaitaiStream _io, PoiMasterRecord.SpatialDirectoryRow _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstKey = this._io.readU4le();
            this.bodyStart = this._io.readU4le();
            this.nextKey = this._io.readU4le();
            this.bodyEnd = this._io.readU4le();
            this.recordCount = this._io.readU4le();
            this.keyResidualWidth = this._io.readU4le();
            this.offsetResidualWidth = this._io.readU4le();
            this.keyBias = this._io.readS4le();
            this.offsetBias = this._io.readS4le();
            this.packedResiduals = this._io.readBytes((((Number) (recordCount())).longValue() * (((Number) (keyResidualWidth())).longValue() + ((Number) (offsetResidualWidth())).longValue()) + ((long) 7)) / ((long) 8));
            _dirty = false;
        }

        public void _fetchInstances() {
            bodyBytes();
            if (this.bodyBytes != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteBodyBytes = _enabledBodyBytes;
            this._io.writeU4le(this.firstKey);
            this._io.writeU4le(this.bodyStart);
            this._io.writeU4le(this.nextKey);
            this._io.writeU4le(this.bodyEnd);
            this._io.writeU4le(this.recordCount);
            this._io.writeU4le(this.keyResidualWidth);
            this._io.writeU4le(this.offsetResidualWidth);
            this._io.writeS4le(this.keyBias);
            this._io.writeS4le(this.offsetBias);
            this._io.writeBytes(this.packedResiduals);
        }

        public void _check() {
            if (this.packedResiduals.length != (((Number) (recordCount())).longValue() * (((Number) (keyResidualWidth())).longValue() + ((Number) (offsetResidualWidth())).longValue()) + ((long) 7)) / ((long) 8))
                throw new ConsistencyError("packed_residuals", (((Number) (recordCount())).longValue() * (((Number) (keyResidualWidth())).longValue() + ((Number) (offsetResidualWidth())).longValue()) + ((long) 7)) / ((long) 8), this.packedResiduals.length);
            if (_enabledBodyBytes) {
                if (this.bodyBytes.length != bodyEnd() - bodyStart())
                    throw new ConsistencyError("body_bytes", bodyEnd() - bodyStart(), this.bodyBytes.length);
            }
            _dirty = false;
        }
        private byte[] bodyBytes;
        private boolean _shouldWriteBodyBytes = false;
        private boolean _enabledBodyBytes = true;

        /**
         * Concatenated master POI records belonging to this spatial cell.
         */
        public byte[] bodyBytes() {
            if (_shouldWriteBodyBytes)
                _writeBodyBytes();
            if (this.bodyBytes != null)
                return this.bodyBytes;
            if (!_enabledBodyBytes)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(bodyStart());
            this.bodyBytes = io.readBytes(bodyEnd() - bodyStart());
            io.seek(_pos);
            return this.bodyBytes;
        }
        public void setBodyBytes(byte[] _v) { _dirty = true; bodyBytes = _v; }
        public void setBodyBytes_Enabled(boolean _v) { _dirty = true; _enabledBodyBytes = _v; }

        private void _writeBodyBytes() {
            _shouldWriteBodyBytes = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(bodyStart());
            io.writeBytes(this.bodyBytes);
            io.seek(_pos);
        }
        private long firstKey;
        private long bodyStart;
        private long nextKey;
        private long bodyEnd;
        private long recordCount;
        private long keyResidualWidth;
        private long offsetResidualWidth;
        private int keyBias;
        private int offsetBias;
        private byte[] packedResiduals;
        private PoiMasterRecord _root;
        private PoiMasterRecord.SpatialDirectoryRow _parent;
        public long firstKey() { return firstKey; }
        public void setFirstKey(long _v) { _dirty = true; firstKey = _v; }
        public long bodyStart() { return bodyStart; }
        public void setBodyStart(long _v) { _dirty = true; bodyStart = _v; }
        public long nextKey() { return nextKey; }
        public void setNextKey(long _v) { _dirty = true; nextKey = _v; }
        public long bodyEnd() { return bodyEnd; }
        public void setBodyEnd(long _v) { _dirty = true; bodyEnd = _v; }
        public long recordCount() { return recordCount; }
        public void setRecordCount(long _v) { _dirty = true; recordCount = _v; }
        public long keyResidualWidth() { return keyResidualWidth; }
        public void setKeyResidualWidth(long _v) { _dirty = true; keyResidualWidth = _v; }
        public long offsetResidualWidth() { return offsetResidualWidth; }
        public void setOffsetResidualWidth(long _v) { _dirty = true; offsetResidualWidth = _v; }
        public int keyBias() { return keyBias; }
        public void setKeyBias(int _v) { _dirty = true; keyBias = _v; }
        public int offsetBias() { return offsetBias; }
        public void setOffsetBias(int _v) { _dirty = true; offsetBias = _v; }

        /**
         * MSB-first bit-packed (key_residual, offset_residual) pairs for `i = 0..record_count-1`:
         * `record_offset[i] = body_start + floor((body_end - body_start) / record_count) * i - offset_bias - offset_residual[i]`.
         */
        public byte[] packedResiduals() { return packedResiduals; }
        public void setPackedResiduals(byte[] _v) { _dirty = true; packedResiduals = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.SpatialDirectoryRow _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.SpatialDirectoryRow _v) { _dirty = true; _parent = _v; }
    }
    public static class SpatialDirectory extends KaitaiStruct.ReadWrite {
        public static SpatialDirectory fromFile(String fileName) throws IOException {
            return new SpatialDirectory(new ByteBufferKaitaiStream(fileName));
        }
        public SpatialDirectory() {
            this(null, null, null);
        }

        public SpatialDirectory(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpatialDirectory(KaitaiStream _io, PoiMasterRecord.IndexDirRef _parent) {
            this(_io, _parent, null);
        }

        public SpatialDirectory(KaitaiStream _io, PoiMasterRecord.IndexDirRef _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.batchCount = this._io.readU4le();
            this.batches = new ArrayList<BatchRef>();
            for (int i = 0; i < batchCount(); i++) {
                BatchRef _t_batches = new BatchRef(this._io, this, _root);
                try {
                    _t_batches._read();
                } finally {
                    this.batches.add(_t_batches);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.batches.size(); i++) {
                this.batches.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.batchCount);
            for (int i = 0; i < this.batches.size(); i++) {
                this.batches.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.batches.size() != batchCount())
                throw new ConsistencyError("batches", batchCount(), this.batches.size());
            for (int i = 0; i < this.batches.size(); i++) {
                if (!Objects.equals(this.batches.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("batches", _root(), this.batches.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.batches.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("batches", this, this.batches.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private long batchCount;
        private List<BatchRef> batches;
        private PoiMasterRecord _root;
        private PoiMasterRecord.IndexDirRef _parent;
        public long batchCount() { return batchCount; }
        public void setBatchCount(long _v) { _dirty = true; batchCount = _v; }
        public List<BatchRef> batches() { return batches; }
        public void setBatches(List<BatchRef> _v) { _dirty = true; batches = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.IndexDirRef _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.IndexDirRef _v) { _dirty = true; _parent = _v; }
    }
    public static class SpatialDirectoryRow extends KaitaiStruct.ReadWrite {
        public static SpatialDirectoryRow fromFile(String fileName) throws IOException {
            return new SpatialDirectoryRow(new ByteBufferKaitaiStream(fileName));
        }
        public SpatialDirectoryRow() {
            this(null, null, null);
        }

        public SpatialDirectoryRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpatialDirectoryRow(KaitaiStream _io, PoiMasterRecord.SpatialIndexTwoLevel _parent) {
            this(_io, _parent, null);
        }

        public SpatialDirectoryRow(KaitaiStream _io, PoiMasterRecord.SpatialIndexTwoLevel _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.cellKey = this._io.readU4le();
            this.cellOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            cell();
            if (this.cell != null) {
                this.cell._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteCell = _enabledCell;
            this._io.writeU4le(this.cellKey);
            this._io.writeU4le(this.cellOffset);
        }

        public void _check() {
            if (_enabledCell) {
                if (!Objects.equals(this.cell._root(), _root()))
                    throw new ConsistencyError("cell", _root(), this.cell._root());
                if (!Objects.equals(this.cell._parent(), this))
                    throw new ConsistencyError("cell", this, this.cell._parent());
            }
            _dirty = false;
        }
        private SpatialCell cell;
        private boolean _shouldWriteCell = false;
        private boolean _enabledCell = true;
        public SpatialCell cell() {
            if (_shouldWriteCell)
                _writeCell();
            if (this.cell != null)
                return this.cell;
            if (!_enabledCell)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(cellOffset());
            this.cell = new SpatialCell(io, this, _root);
            this.cell._read();
            io.seek(_pos);
            return this.cell;
        }
        public void setCell(SpatialCell _v) { _dirty = true; cell = _v; }
        public void setCell_Enabled(boolean _v) { _dirty = true; _enabledCell = _v; }

        private void _writeCell() {
            _shouldWriteCell = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(cellOffset());
            this.cell._write_Seq(io);
            io.seek(_pos);
        }
        private long cellKey;
        private long cellOffset;
        private PoiMasterRecord _root;
        private PoiMasterRecord.SpatialIndexTwoLevel _parent;
        public long cellKey() { return cellKey; }
        public void setCellKey(long _v) { _dirty = true; cellKey = _v; }
        public long cellOffset() { return cellOffset; }
        public void setCellOffset(long _v) { _dirty = true; cellOffset = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.SpatialIndexTwoLevel _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.SpatialIndexTwoLevel _v) { _dirty = true; _parent = _v; }
    }
    public static class SpatialIndexTwoLevel extends KaitaiStruct.ReadWrite {
        public SpatialIndexTwoLevel(long baseOff) {
            this(null, null, null, baseOff);
        }

        public SpatialIndexTwoLevel(KaitaiStream _io, long baseOff) {
            this(_io, null, null, baseOff);
        }

        public SpatialIndexTwoLevel(KaitaiStream _io, PoiMasterRecord.PfSectionRoot _parent, long baseOff) {
            this(_io, _parent, null, baseOff);
        }

        public SpatialIndexTwoLevel(KaitaiStream _io, PoiMasterRecord.PfSectionRoot _parent, PoiMasterRecord _root, long baseOff) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.baseOff = baseOff;
        }
        public void _read() {
            this.variant = this._io.readU1();
            this.gridSouthMicro = this._io.readS4le();
            this.gridWestMicro = this._io.readS4le();
            this.gridNorthMicro = this._io.readS4le();
            this.gridEastMicro = this._io.readS4le();
            this.firstOption = this._io.readU4le();
            this.depth = this._io.readU4le();
            this.thirdOption = this._io.readU4le();
            this.directoryHeaderOffset = this._io.readU4le();
            this.upperKeyWidth = this._io.readU1();
            this.bufferSize = this._io.readU4le();
            this.terminalSlotKey = this._io.readU4le();
            this.rowCount = this._io.readU4le();
            this.directoryOffset = this._io.readU4le();
            this.directoryRows = new ArrayList<SpatialDirectoryRow>();
            for (int i = 0; i < rowCount(); i++) {
                SpatialDirectoryRow _t_directoryRows = new SpatialDirectoryRow(this._io, this, _root);
                try {
                    _t_directoryRows._read();
                } finally {
                    this.directoryRows.add(_t_directoryRows);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.directoryRows.size(); i++) {
                this.directoryRows.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.variant);
            this._io.writeS4le(this.gridSouthMicro);
            this._io.writeS4le(this.gridWestMicro);
            this._io.writeS4le(this.gridNorthMicro);
            this._io.writeS4le(this.gridEastMicro);
            this._io.writeU4le(this.firstOption);
            this._io.writeU4le(this.depth);
            this._io.writeU4le(this.thirdOption);
            this._io.writeU4le(this.directoryHeaderOffset);
            this._io.writeU1(this.upperKeyWidth);
            this._io.writeU4le(this.bufferSize);
            this._io.writeU4le(this.terminalSlotKey);
            this._io.writeU4le(this.rowCount);
            this._io.writeU4le(this.directoryOffset);
            for (int i = 0; i < this.directoryRows.size(); i++) {
                this.directoryRows.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.directoryRows.size() != rowCount())
                throw new ConsistencyError("directory_rows", rowCount(), this.directoryRows.size());
            for (int i = 0; i < this.directoryRows.size(); i++) {
                if (!Objects.equals(this.directoryRows.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("directory_rows", _root(), this.directoryRows.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.directoryRows.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("directory_rows", this, this.directoryRows.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int variant;
        private int gridSouthMicro;
        private int gridWestMicro;
        private int gridNorthMicro;
        private int gridEastMicro;
        private long firstOption;
        private long depth;
        private long thirdOption;
        private long directoryHeaderOffset;
        private int upperKeyWidth;
        private long bufferSize;
        private long terminalSlotKey;
        private long rowCount;
        private long directoryOffset;
        private List<SpatialDirectoryRow> directoryRows;
        private long baseOff;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PfSectionRoot _parent;
        public int variant() { return variant; }
        public void setVariant(int _v) { _dirty = true; variant = _v; }
        public int gridSouthMicro() { return gridSouthMicro; }
        public void setGridSouthMicro(int _v) { _dirty = true; gridSouthMicro = _v; }
        public int gridWestMicro() { return gridWestMicro; }
        public void setGridWestMicro(int _v) { _dirty = true; gridWestMicro = _v; }
        public int gridNorthMicro() { return gridNorthMicro; }
        public void setGridNorthMicro(int _v) { _dirty = true; gridNorthMicro = _v; }
        public int gridEastMicro() { return gridEastMicro; }
        public void setGridEastMicro(int _v) { _dirty = true; gridEastMicro = _v; }
        public long firstOption() { return firstOption; }
        public void setFirstOption(long _v) { _dirty = true; firstOption = _v; }
        public long depth() { return depth; }
        public void setDepth(long _v) { _dirty = true; depth = _v; }
        public long thirdOption() { return thirdOption; }
        public void setThirdOption(long _v) { _dirty = true; thirdOption = _v; }
        public long directoryHeaderOffset() { return directoryHeaderOffset; }
        public void setDirectoryHeaderOffset(long _v) { _dirty = true; directoryHeaderOffset = _v; }
        public int upperKeyWidth() { return upperKeyWidth; }
        public void setUpperKeyWidth(int _v) { _dirty = true; upperKeyWidth = _v; }
        public long bufferSize() { return bufferSize; }
        public void setBufferSize(long _v) { _dirty = true; bufferSize = _v; }
        public long terminalSlotKey() { return terminalSlotKey; }
        public void setTerminalSlotKey(long _v) { _dirty = true; terminalSlotKey = _v; }
        public long rowCount() { return rowCount; }
        public void setRowCount(long _v) { _dirty = true; rowCount = _v; }
        public long directoryOffset() { return directoryOffset; }
        public void setDirectoryOffset(long _v) { _dirty = true; directoryOffset = _v; }
        public List<SpatialDirectoryRow> directoryRows() { return directoryRows; }
        public void setDirectoryRows(List<SpatialDirectoryRow> _v) { _dirty = true; directoryRows = _v; }
        public long baseOff() { return baseOff; }
        public void setBaseOff(long _v) { _dirty = true; baseOff = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PfSectionRoot _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PfSectionRoot _v) { _dirty = true; _parent = _v; }
    }
    public static class StringPool extends KaitaiStruct.ReadWrite {
        public StringPool(int count) {
            this(null, null, null, count);
        }

        public StringPool(KaitaiStream _io, int count) {
            this(_io, null, null, count);
        }

        public StringPool(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int count) {
            this(_io, _parent, null, count);
        }

        public StringPool(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiMasterRecord _root, int count) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.count = count;
        }
        public void _read() {
            this.strings = new ArrayList<String>();
            for (int i = 0; i < count(); i++) {
                this.strings.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.strings.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.strings.size(); i++) {
                this._io.writeBytes((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
        }

        public void _check() {
            if (this.strings.size() != count())
                throw new ConsistencyError("strings", count(), this.strings.size());
            for (int i = 0; i < this.strings.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("strings", -1, KaitaiStream.byteArrayIndexOf((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        private List<String> strings;
        private int count;
        private PoiMasterRecord _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<String> strings() { return strings; }
        public void setStrings(List<String> _v) { _dirty = true; strings = _v; }
        public int count() { return count; }
        public void setCount(int _v) { _dirty = true; count = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * MSB-first base-128 unsigned varint (bit 7 set = continuation, bit 7 clear = final byte;
     * opposite of `bigend128_u`), ZigZag-decoded to signed displacement in 2-microdegree units.
     */
    public static class VlqZigzagS4 extends KaitaiStruct.ReadWrite {
        public static VlqZigzagS4 fromFile(String fileName) throws IOException {
            return new VlqZigzagS4(new ByteBufferKaitaiStream(fileName));
        }
        public VlqZigzagS4() {
            this(null, null, null);
        }

        public VlqZigzagS4(KaitaiStream _io) {
            this(_io, null, null);
        }

        public VlqZigzagS4(KaitaiStream _io, PoiMasterRecord.PointV2 _parent) {
            this(_io, _parent, null);
        }

        public VlqZigzagS4(KaitaiStream _io, PoiMasterRecord.PointV2 _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.groups = new ArrayList<VlqGroup>();
            {
                VlqGroup _it;
                int i = 0;
                do {
                    VlqGroup _t_groups = new VlqGroup(this._io, this, _root);
                    try {
                        _t_groups._read();
                    } finally {
                        _it = _t_groups;
                        this.groups.add(_it);
                    }
                    i++;
                } while (!(!(_it.hasNext())));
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
                    VlqGroup _it = this.groups.get(((Number) (i)).intValue());
                    if (!(_it.hasNext()) != (i == this.groups.size() - 1))
                        throw new ConsistencyError("groups", i == this.groups.size() - 1, !(_it.hasNext()));
                }
            }
            _dirty = false;
        }
        public static class VlqGroup extends KaitaiStruct.ReadWrite {
            public static VlqGroup fromFile(String fileName) throws IOException {
                return new VlqGroup(new ByteBufferKaitaiStream(fileName));
            }
            public VlqGroup() {
                this(null, null, null);
            }

            public VlqGroup(KaitaiStream _io) {
                this(_io, null, null);
            }

            public VlqGroup(KaitaiStream _io, PoiMasterRecord.VlqZigzagS4 _parent) {
                this(_io, _parent, null);
            }

            public VlqGroup(KaitaiStream _io, PoiMasterRecord.VlqZigzagS4 _parent, PoiMasterRecord _root) {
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
            private Boolean hasNext;
            public Boolean hasNext() {
                if (this.hasNext != null)
                    return this.hasNext;
                this.hasNext = (raw() & 128) != 0;
                return this.hasNext;
            }
            public void _invalidateHasNext() { this.hasNext = null; }
            private Integer val;
            public Integer val() {
                if (this.val != null)
                    return this.val;
                this.val = ((Number) (raw() & 127)).intValue();
                return this.val;
            }
            public void _invalidateVal() { this.val = null; }
            private int raw;
            private PoiMasterRecord _root;
            private PoiMasterRecord.VlqZigzagS4 _parent;
            public int raw() { return raw; }
            public void setRaw(int _v) { _dirty = true; raw = _v; }
            public PoiMasterRecord _root() { return _root; }
            public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
            public PoiMasterRecord.VlqZigzagS4 _parent() { return _parent; }
            public void set_parent(PoiMasterRecord.VlqZigzagS4 _v) { _dirty = true; _parent = _v; }
        }
        private Integer len;
        public Integer len() {
            if (this.len != null)
                return this.len;
            this.len = ((Number) (groups().size())).intValue();
            return this.len;
        }
        public void _invalidateLen() { this.len = null; }
        private Integer unsignedValue;
        public Integer unsignedValue() {
            if (this.unsignedValue != null)
                return this.unsignedValue;
            this.unsignedValue = ((Number) ((((groups().get(((Number) (len() - 1)).intValue()).val() + (len() >= 2 ? groups().get(((Number) (len() - 2)).intValue()).val() << 7 : 0)) + (len() >= 3 ? groups().get(((Number) (len() - 3)).intValue()).val() << 14 : 0)) + (len() >= 4 ? groups().get(((Number) (len() - 4)).intValue()).val() << 21 : 0)) + (len() >= 5 ? groups().get(((Number) (len() - 5)).intValue()).val() << 28 : 0))).intValue();
            return this.unsignedValue;
        }
        public void _invalidateUnsignedValue() { this.unsignedValue = null; }
        private Integer value;
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) (((Number) (unsignedValue() >> 1 ^ -(unsignedValue() & 1))).intValue())).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private List<VlqGroup> groups;
        private PoiMasterRecord _root;
        private PoiMasterRecord.PointV2 _parent;
        public List<VlqGroup> groups() { return groups; }
        public void setGroups(List<VlqGroup> _v) { _dirty = true; groups = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.PointV2 _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.PointV2 _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Wide City Data (`0x01000000`, `0x10627c58`, NAUC only; `129,961` records on A4,
     * `2,613,198` on A12): byte-aligned u2 length (incl. mask) + u2 presence mask + descending fields.
     * All 16 mask bits (`0xffff`) are exercised on both A4 and A12.
     */
    public static class WideCityData extends KaitaiStruct.ReadWrite {
        public static WideCityData fromFile(String fileName) throws IOException {
            return new WideCityData(new ByteBufferKaitaiStream(fileName));
        }
        public WideCityData() {
            this(null, null, null);
        }

        public WideCityData(KaitaiStream _io) {
            this(_io, null, null);
        }

        public WideCityData(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public WideCityData(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.byteLength = this._io.readU2le();
            this._raw_body = this._io.readBytes(byteLength());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new WideCityDataBody(_io__raw_body, this, _root);
            this.body._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.body._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.byteLength);
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(byteLength());
            this._io.addChildStream(_io__raw_body);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (byteLength()));
                final WideCityData _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != byteLength())
                            throw new ConsistencyError("raw(body)", byteLength(), _this._raw_body.length);
                        parent.writeBytes(_this._raw_body);
                    }
                });
            }
            this.body._write_Seq(_io__raw_body);
        }

        public void _check() {
            if (!Objects.equals(this.body._root(), _root()))
                throw new ConsistencyError("body", _root(), this.body._root());
            if (!Objects.equals(this.body._parent(), this))
                throw new ConsistencyError("body", this, this.body._parent());
            _dirty = false;
        }
        private int byteLength;
        private WideCityDataBody body;
        private PoiMasterRecord _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_body;
        public int byteLength() { return byteLength; }
        public void setByteLength(int _v) { _dirty = true; byteLength = _v; }
        public WideCityDataBody body() { return body; }
        public void setBody(WideCityDataBody _v) { _dirty = true; body = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }

    /**
     * Verified against binary reader `0x10627c58`, XML parser `0x10628a6c` (`CJ`..`UR`),
     * search-result unpacker `0x1042ee00` (`0x1042d094` -> `0x1042cf1c`), `external.txt` comma
     * reader `0x1042b194`, attribute descriptor table `0x10662358..0x10662714`, and live CERF
     * execution (`PremPOIDescInfo_send` `0x43FF6924` -> `0x442DECCC` -> `0x442DEE00` -> `0x442DD094`
     * -> `0x444D7C58` -> `0x442DB194`, reading `external.txt` at `34776` len `16` and `33977` len `799`
     * for `"The Umstead Hotel and Spa"`). `PremPOIDetDescInfo_send` (`0x10146d1c`) has BL caller
     * `0x1007d434`. `wide_city_dictionary` (`0x10627270`) binds to bit 11 (`payment_methods` via
     * `0x10627750`, `11` entries on A4 vs `12` on A12) and bit 10 (`currency_codes` via `0x106279dc`,
     * `['CAD', 'USD']`). `Desktop.exe` marshals `CheckinTime`/`CheckoutTime` (`0x00054330`
     * `Plugins.Nav.PremPOIDescInfo`) and `CategoryContent`/`CurrencyCode` (`0x00054b10`
     * `Plugins.Nav.PremPOIDetDescInfo`) to Flash AS2 `POIDetails.swf`/`POIDetailsPremium.swf`
     * (`m_categoryContent` bits `1/2/4/8`, `VMDescript` icons).
     */
    public static class WideCityDataBody extends KaitaiStruct.ReadWrite {
        public static WideCityDataBody fromFile(String fileName) throws IOException {
            return new WideCityDataBody(new ByteBufferKaitaiStream(fileName));
        }
        public WideCityDataBody() {
            this(null, null, null);
        }

        public WideCityDataBody(KaitaiStream _io) {
            this(_io, null, null);
        }

        public WideCityDataBody(KaitaiStream _io, PoiMasterRecord.WideCityData _parent) {
            this(_io, _parent, null);
        }

        public WideCityDataBody(KaitaiStream _io, PoiMasterRecord.WideCityData _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.presenceMask = this._io.readU2le();
            if ((presenceMask() & 32768) != 0) {
                this.bit15U32 = this._io.readU4le();
            }
            if ((presenceMask() & 16384) != 0) {
                this.bit14U16 = this._io.readU2le();
            }
            if ((presenceMask() & 8192) != 0) {
                this.bit13U16 = this._io.readU2le();
            }
            if ((presenceMask() & 4096) != 0) {
                this.bit12U16 = this._io.readU2le();
            }
            if ((presenceMask() & 2048) != 0) {
                this.bit11U16 = this._io.readU2le();
            }
            if ((presenceMask() & 1024) != 0) {
                this.bit10U32 = this._io.readU4le();
            }
            if ((presenceMask() & 512) != 0) {
                this.bit9U8 = this._io.readU1();
            }
            if ((presenceMask() & 256) != 0) {
                this.bit8Str = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            if ((presenceMask() & 128) != 0) {
                this.bit7Str = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            if ((presenceMask() & 64) != 0) {
                this.bit6Pairs = new WideCityPairList(this._io, this, _root);
                this.bit6Pairs._read();
            }
            if ((presenceMask() & 32) != 0) {
                this.bit5Str = new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
            }
            if ((presenceMask() & 16) != 0) {
                this.bit4U16 = this._io.readU2le();
            }
            if ((presenceMask() & 8) != 0) {
                this.bit3Pairs = new WideCityPairList(this._io, this, _root);
                this.bit3Pairs._read();
            }
            if ((presenceMask() & 4) != 0) {
                this.bit2Pairs = new WideCityPairList(this._io, this, _root);
                this.bit2Pairs._read();
            }
            if ((presenceMask() & 2) != 0) {
                this.bit1U8 = this._io.readU1();
            }
            if ((presenceMask() & 1) != 0) {
                this.bit0Urls = new WideCityStrList(this._io, this, _root);
                this.bit0Urls._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if ((presenceMask() & 32768) != 0) {
            }
            if ((presenceMask() & 16384) != 0) {
            }
            if ((presenceMask() & 8192) != 0) {
            }
            if ((presenceMask() & 4096) != 0) {
            }
            if ((presenceMask() & 2048) != 0) {
            }
            if ((presenceMask() & 1024) != 0) {
            }
            if ((presenceMask() & 512) != 0) {
            }
            if ((presenceMask() & 256) != 0) {
            }
            if ((presenceMask() & 128) != 0) {
            }
            if ((presenceMask() & 64) != 0) {
                this.bit6Pairs._fetchInstances();
            }
            if ((presenceMask() & 32) != 0) {
            }
            if ((presenceMask() & 16) != 0) {
            }
            if ((presenceMask() & 8) != 0) {
                this.bit3Pairs._fetchInstances();
            }
            if ((presenceMask() & 4) != 0) {
                this.bit2Pairs._fetchInstances();
            }
            if ((presenceMask() & 2) != 0) {
            }
            if ((presenceMask() & 1) != 0) {
                this.bit0Urls._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.presenceMask);
            if ((presenceMask() & 32768) != 0) {
                this._io.writeU4le(this.bit15U32);
            }
            if ((presenceMask() & 16384) != 0) {
                this._io.writeU2le(this.bit14U16);
            }
            if ((presenceMask() & 8192) != 0) {
                this._io.writeU2le(this.bit13U16);
            }
            if ((presenceMask() & 4096) != 0) {
                this._io.writeU2le(this.bit12U16);
            }
            if ((presenceMask() & 2048) != 0) {
                this._io.writeU2le(this.bit11U16);
            }
            if ((presenceMask() & 1024) != 0) {
                this._io.writeU4le(this.bit10U32);
            }
            if ((presenceMask() & 512) != 0) {
                this._io.writeU1(this.bit9U8);
            }
            if ((presenceMask() & 256) != 0) {
                this._io.writeBytes((this.bit8Str).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if ((presenceMask() & 128) != 0) {
                this._io.writeBytes((this.bit7Str).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if ((presenceMask() & 64) != 0) {
                this.bit6Pairs._write_Seq(this._io);
            }
            if ((presenceMask() & 32) != 0) {
                this._io.writeBytes((this.bit5Str).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if ((presenceMask() & 16) != 0) {
                this._io.writeU2le(this.bit4U16);
            }
            if ((presenceMask() & 8) != 0) {
                this.bit3Pairs._write_Seq(this._io);
            }
            if ((presenceMask() & 4) != 0) {
                this.bit2Pairs._write_Seq(this._io);
            }
            if ((presenceMask() & 2) != 0) {
                this._io.writeU1(this.bit1U8);
            }
            if ((presenceMask() & 1) != 0) {
                this.bit0Urls._write_Seq(this._io);
            }
        }

        public void _check() {
            if ((presenceMask() & 32768) != 0) {
            }
            if ((presenceMask() & 16384) != 0) {
            }
            if ((presenceMask() & 8192) != 0) {
            }
            if ((presenceMask() & 4096) != 0) {
            }
            if ((presenceMask() & 2048) != 0) {
            }
            if ((presenceMask() & 1024) != 0) {
            }
            if ((presenceMask() & 512) != 0) {
            }
            if ((presenceMask() & 256) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit8Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit8_str", -1, KaitaiStream.byteArrayIndexOf((this.bit8Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if ((presenceMask() & 128) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit7Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit7_str", -1, KaitaiStream.byteArrayIndexOf((this.bit7Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if ((presenceMask() & 64) != 0) {
                if (!Objects.equals(this.bit6Pairs._root(), _root()))
                    throw new ConsistencyError("bit6_pairs", _root(), this.bit6Pairs._root());
                if (!Objects.equals(this.bit6Pairs._parent(), this))
                    throw new ConsistencyError("bit6_pairs", this, this.bit6Pairs._parent());
            }
            if ((presenceMask() & 32) != 0) {
                if (KaitaiStream.byteArrayIndexOf((this.bit5Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("bit5_str", -1, KaitaiStream.byteArrayIndexOf((this.bit5Str).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if ((presenceMask() & 16) != 0) {
            }
            if ((presenceMask() & 8) != 0) {
                if (!Objects.equals(this.bit3Pairs._root(), _root()))
                    throw new ConsistencyError("bit3_pairs", _root(), this.bit3Pairs._root());
                if (!Objects.equals(this.bit3Pairs._parent(), this))
                    throw new ConsistencyError("bit3_pairs", this, this.bit3Pairs._parent());
            }
            if ((presenceMask() & 4) != 0) {
                if (!Objects.equals(this.bit2Pairs._root(), _root()))
                    throw new ConsistencyError("bit2_pairs", _root(), this.bit2Pairs._root());
                if (!Objects.equals(this.bit2Pairs._parent(), this))
                    throw new ConsistencyError("bit2_pairs", this, this.bit2Pairs._parent());
            }
            if ((presenceMask() & 2) != 0) {
            }
            if ((presenceMask() & 1) != 0) {
                if (!Objects.equals(this.bit0Urls._root(), _root()))
                    throw new ConsistencyError("bit0_urls", _root(), this.bit0Urls._root());
                if (!Objects.equals(this.bit0Urls._parent(), this))
                    throw new ConsistencyError("bit0_urls", this, this.bit0Urls._parent());
            }
            _dirty = false;
        }
        private int presenceMask;
        private Long bit15U32;
        private Integer bit14U16;
        private Integer bit13U16;
        private Integer bit12U16;
        private Integer bit11U16;
        private Long bit10U32;
        private Integer bit9U8;
        private String bit8Str;
        private String bit7Str;
        private WideCityPairList bit6Pairs;
        private String bit5Str;
        private Integer bit4U16;
        private WideCityPairList bit3Pairs;
        private WideCityPairList bit2Pairs;
        private Integer bit1U8;
        private WideCityStrList bit0Urls;
        private PoiMasterRecord _root;
        private PoiMasterRecord.WideCityData _parent;
        public int presenceMask() { return presenceMask; }
        public void setPresenceMask(int _v) { _dirty = true; presenceMask = _v; }

        /**
         * XML tag `CJ` (`AverageCost` at `0x10662394`) -> obj+0x8; typical meal price on dining POIs (`18,657` A4 / `34,889` A12).
         */
        public Long bit15U32() { return bit15U32; }
        public void setBit15U32(Long _v) { _dirty = true; bit15U32 = _v; }

        /**
         * XML tag `CK` (`CategoryContent` at `0x106623d0`); formatted as decimal string (`%d`) into obj+0xc (not dictionary-bound; strictly `{2, 4, 7, 12}` on Accommodations POIs across A4/A12).
         */
        public Integer bit14U16() { return bit14U16; }
        public void setBit14U16(Integer _v) { _dirty = true; bit14U16 = _v; }

        /**
         * XML tag `CL` (`CheckinTime` at `0x1066240c`); 24-hour HHMM time (`<= 2400` / `0x960` across 100% of A4/A12) formatted by `0x106271b0` as `HH:MM` into obj+0x28.
         */
        public Integer bit13U16() { return bit13U16; }
        public void setBit13U16(Integer _v) { _dirty = true; bit13U16 = _v; }

        /**
         * XML tag `CM` (`CheckoutTime` at `0x10662448`); 24-hour HHMM time (`<= 2400` / `0x960` across 100% of A4/A12) formatted by `0x106271b0` as `HH:MM` into obj+0x44.
         */
        public Integer bit12U16() { return bit12U16; }
        public void setBit12U16(Integer _v) { _dirty = true; bit12U16 = _v; }

        /**
         * XML tag `BG` (`CreditCardCode` at `0x10662484`); 16-bit payment method bitmask joined from `wide_city_dict.payment_methods` by `0x10627750` into obj+0x60.
         */
        public Integer bit11U16() { return bit11U16; }
        public void setBit11U16(Integer _v) { _dirty = true; bit11U16 = _v; }

        /**
         * XML tag `CO` (`CurrencyCode` at `0x106624c0`); 32-bit currency code bitmask joined from `wide_city_dict.currency_codes` by `0x106279dc` into obj+0x7c (`0x2`=USD, `0x4`=CAD).
         */
        public Long bit10U32() { return bit10U32; }
        public void setBit10U32(Long _v) { _dirty = true; bit10U32 = _v; }

        /**
         * XML tag `CP` (`DisabledAccess` at `0x106624fc`); formatted as decimal string (`%d`) into obj+0x98 (strictly `1` when present across A4 & A12).
         */
        public Integer bit9U8() { return bit9U8; }
        public void setBit9U8(Integer _v) { _dirty = true; bit9U8 = _v; }

        /**
         * XML tag `CQ` (`HotelService` at `0x10662538`); direct UTF-8 string into obj+0xb4 (not dictionary-bound; `0x1042f098` splits on `\\` and calls `atoi` on each amenity code token, e.g. `\\5 \\6 \\3 \\10`).
         */
        public String bit8Str() { return bit8Str; }
        public void setBit8Str(String _v) { _dirty = true; bit8Str = _v; }

        /**
         * XML tag `CR` (`ImageFile` at `0x10662574`) -> obj+0xd0 (image filename).
         */
        public String bit7Str() { return bit7Str; }
        public void setBit7Str(String _v) { _dirty = true; bit7Str = _v; }

        /**
         * XML tag `CT` (`Neighborhood` at `0x106625ec`) -> obj+0xec (language/district string pairs).
         */
        public WideCityPairList bit6Pairs() { return bit6Pairs; }
        public void setBit6Pairs(WideCityPairList _v) { _dirty = true; bit6Pairs = _v; }

        /**
         * XML tag `AI` (`OpenPeriod` at `0x10662628`) -> obj+0xfc (hours text).
         */
        public String bit5Str() { return bit5Str; }
        public void setBit5Str(String _v) { _dirty = true; bit5Str = _v; }

        /**
         * XML tag `CU` (`Rating` at `0x10662664`); formatted as decimal string (`%d`) into obj+0x118 (rating `1..5` on A4, `0..5` on A12).
         */
        public Integer bit4U16() { return bit4U16; }
        public void setBit4U16(Integer _v) { _dirty = true; bit4U16 = _v; }

        /**
         * XML tag `CV` (`ShortDesc` at `0x106626a0`) -> obj+0x134 (`(lang, "offset,length")` comma-separated slice into `external.txt` read by `0x1042b194`; short tagline).
         */
        public WideCityPairList bit3Pairs() { return bit3Pairs; }
        public void setBit3Pairs(WideCityPairList _v) { _dirty = true; bit3Pairs = _v; }

        /**
         * XML tag `CS` (`LongDesc` at `0x106625b0`) -> obj+0x170 (`(lang, "offset,length")` comma-separated slice into `external.txt` read by `0x1042b194`; full editorial description).
         */
        public WideCityPairList bit2Pairs() { return bit2Pairs; }
        public void setBit2Pairs(WideCityPairList _v) { _dirty = true; bit2Pairs = _v; }

        /**
         * XML tag `CW` (`TakeawayAvailable` at `0x106626dc`); formatted as decimal string (`%d`) into obj+0x144 (strictly `1` when present across dining POIs on A4 & A12).
         */
        public Integer bit1U8() { return bit1U8; }
        public void setBit1U8(Integer _v) { _dirty = true; bit1U8 = _v; }

        /**
         * XML tag `UR` (`URL` at `0x10662358`) -> obj+0x160 (URL strings, joined for UI output at `0x1042f390`).
         */
        public WideCityStrList bit0Urls() { return bit0Urls; }
        public void setBit0Urls(WideCityStrList _v) { _dirty = true; bit0Urls = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.WideCityData _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.WideCityData _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Wide City Data dictionary (`0x10627270`): payment methods list + currency codes list (NAUC only).
     */
    public static class WideCityDictionary extends KaitaiStruct.ReadWrite {
        public static WideCityDictionary fromFile(String fileName) throws IOException {
            return new WideCityDictionary(new ByteBufferKaitaiStream(fileName));
        }
        public WideCityDictionary() {
            this(null, null, null);
        }

        public WideCityDictionary(KaitaiStream _io) {
            this(_io, null, null);
        }

        public WideCityDictionary(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public WideCityDictionary(KaitaiStream _io, PoiMasterRecord.FeatureVectorHeader _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.paymentCount = this._io.readU1();
            this.paymentMethods = new ArrayList<String>();
            for (int i = 0; i < paymentCount(); i++) {
                this.paymentMethods.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
            }
            this.currencyCount = this._io.readU1();
            this.currencyCodes = new ArrayList<String>();
            for (int i = 0; i < currencyCount(); i++) {
                this.currencyCodes.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.paymentMethods.size(); i++) {
            }
            for (int i = 0; i < this.currencyCodes.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.paymentCount);
            for (int i = 0; i < this.paymentMethods.size(); i++) {
                this._io.writeBytes((this.paymentMethods.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            this._io.writeU1(this.currencyCount);
            for (int i = 0; i < this.currencyCodes.size(); i++) {
                this._io.writeBytes((this.currencyCodes.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
        }

        public void _check() {
            if (this.paymentMethods.size() != paymentCount())
                throw new ConsistencyError("payment_methods", paymentCount(), this.paymentMethods.size());
            for (int i = 0; i < this.paymentMethods.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.paymentMethods.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("payment_methods", -1, KaitaiStream.byteArrayIndexOf((this.paymentMethods.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if (this.currencyCodes.size() != currencyCount())
                throw new ConsistencyError("currency_codes", currencyCount(), this.currencyCodes.size());
            for (int i = 0; i < this.currencyCodes.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.currencyCodes.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("currency_codes", -1, KaitaiStream.byteArrayIndexOf((this.currencyCodes.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        private int paymentCount;
        private List<String> paymentMethods;
        private int currencyCount;
        private List<String> currencyCodes;
        private PoiMasterRecord _root;
        private PoiMasterRecord.FeatureVectorHeader _parent;
        public int paymentCount() { return paymentCount; }
        public void setPaymentCount(int _v) { _dirty = true; paymentCount = _v; }
        public List<String> paymentMethods() { return paymentMethods; }
        public void setPaymentMethods(List<String> _v) { _dirty = true; paymentMethods = _v; }
        public int currencyCount() { return currencyCount; }
        public void setCurrencyCount(int _v) { _dirty = true; currencyCount = _v; }
        public List<String> currencyCodes() { return currencyCodes; }
        public void setCurrencyCodes(List<String> _v) { _dirty = true; currencyCodes = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
    }
    public static class WideCityPairList extends KaitaiStruct.ReadWrite {
        public static WideCityPairList fromFile(String fileName) throws IOException {
            return new WideCityPairList(new ByteBufferKaitaiStream(fileName));
        }
        public WideCityPairList() {
            this(null, null, null);
        }

        public WideCityPairList(KaitaiStream _io) {
            this(_io, null, null);
        }

        public WideCityPairList(KaitaiStream _io, PoiMasterRecord.WideCityDataBody _parent) {
            this(_io, _parent, null);
        }

        public WideCityPairList(KaitaiStream _io, PoiMasterRecord.WideCityDataBody _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = this._io.readU1();
            this.pairs = new ArrayList<AdminPair>();
            for (int i = 0; i < count(); i++) {
                AdminPair _t_pairs = new AdminPair(this._io, this, _root);
                try {
                    _t_pairs._read();
                } finally {
                    this.pairs.add(_t_pairs);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.pairs.size(); i++) {
                this.pairs.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.count);
            for (int i = 0; i < this.pairs.size(); i++) {
                this.pairs.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.pairs.size() != count())
                throw new ConsistencyError("pairs", count(), this.pairs.size());
            for (int i = 0; i < this.pairs.size(); i++) {
                if (!Objects.equals(this.pairs.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("pairs", _root(), this.pairs.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.pairs.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("pairs", this, this.pairs.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int count;
        private List<AdminPair> pairs;
        private PoiMasterRecord _root;
        private PoiMasterRecord.WideCityDataBody _parent;
        public int count() { return count; }
        public void setCount(int _v) { _dirty = true; count = _v; }
        public List<AdminPair> pairs() { return pairs; }
        public void setPairs(List<AdminPair> _v) { _dirty = true; pairs = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.WideCityDataBody _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.WideCityDataBody _v) { _dirty = true; _parent = _v; }
    }
    public static class WideCityStrList extends KaitaiStruct.ReadWrite {
        public static WideCityStrList fromFile(String fileName) throws IOException {
            return new WideCityStrList(new ByteBufferKaitaiStream(fileName));
        }
        public WideCityStrList() {
            this(null, null, null);
        }

        public WideCityStrList(KaitaiStream _io) {
            this(_io, null, null);
        }

        public WideCityStrList(KaitaiStream _io, PoiMasterRecord.WideCityDataBody _parent) {
            this(_io, _parent, null);
        }

        public WideCityStrList(KaitaiStream _io, PoiMasterRecord.WideCityDataBody _parent, PoiMasterRecord _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = this._io.readU1();
            this.values = new ArrayList<String>();
            for (int i = 0; i < count(); i++) {
                this.values.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.values.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.count);
            for (int i = 0; i < this.values.size(); i++) {
                this._io.writeBytes((this.values.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
        }

        public void _check() {
            if (this.values.size() != count())
                throw new ConsistencyError("values", count(), this.values.size());
            for (int i = 0; i < this.values.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.values.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("values", -1, KaitaiStream.byteArrayIndexOf((this.values.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            _dirty = false;
        }
        private int count;
        private List<String> values;
        private PoiMasterRecord _root;
        private PoiMasterRecord.WideCityDataBody _parent;
        public int count() { return count; }
        public void setCount(int _v) { _dirty = true; count = _v; }
        public List<String> values() { return values; }
        public void setValues(List<String> _v) { _dirty = true; values = _v; }
        public PoiMasterRecord _root() { return _root; }
        public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
        public PoiMasterRecord.WideCityDataBody _parent() { return _parent; }
        public void set_parent(PoiMasterRecord.WideCityDataBody _v) { _dirty = true; _parent = _v; }
    }
    private OuterFeatureTable featureTable;
    private boolean _shouldWriteFeatureTable = false;
    private boolean _enabledFeatureTable = true;
    public OuterFeatureTable featureTable() {
        if (_shouldWriteFeatureTable)
            _writeFeatureTable();
        if (this.featureTable != null)
            return this.featureTable;
        if (!_enabledFeatureTable)
            return null;
        long _pos = this._io.pos();
        this._io.seek(featureTableOffset());
        this.featureTable = new OuterFeatureTable(this._io, this, _root);
        this.featureTable._read();
        this._io.seek(_pos);
        return this.featureTable;
    }
    public void setFeatureTable(OuterFeatureTable _v) { _dirty = true; featureTable = _v; }
    public void setFeatureTable_Enabled(boolean _v) { _dirty = true; _enabledFeatureTable = _v; }

    private void _writeFeatureTable() {
        _shouldWriteFeatureTable = false;
        long _pos = this._io.pos();
        this._io.seek(featureTableOffset());
        this.featureTable._write_Seq(this._io);
        this._io.seek(_pos);
    }
    private byte[] footerMd5;
    private boolean _shouldWriteFooterMd5 = false;
    private boolean _enabledFooterMd5 = true;

    /**
     * Raw MD5 digest over [0, footer_offset).
     */
    public byte[] footerMd5() {
        if (_shouldWriteFooterMd5)
            _writeFooterMd5();
        if (this.footerMd5 != null)
            return this.footerMd5;
        if (!_enabledFooterMd5)
            return null;
        long _pos = this._io.pos();
        this._io.seek(footerOffset());
        this.footerMd5 = this._io.readBytes(16);
        this._io.seek(_pos);
        return this.footerMd5;
    }
    public void setFooterMd5(byte[] _v) { _dirty = true; footerMd5 = _v; }
    public void setFooterMd5_Enabled(boolean _v) { _dirty = true; _enabledFooterMd5 = _v; }

    private void _writeFooterMd5() {
        _shouldWriteFooterMd5 = false;
        long _pos = this._io.pos();
        this._io.seek(footerOffset());
        this._io.writeBytes(this.footerMd5);
        this._io.seek(_pos);
    }
    private PfSectionRoot primarySection;
    private boolean _shouldWritePrimarySection = false;
    private boolean _enabledPrimarySection = true;
    public PfSectionRoot primarySection() {
        if (_shouldWritePrimarySection)
            _writePrimarySection();
        if (this.primarySection != null)
            return this.primarySection;
        if (!_enabledPrimarySection)
            return null;
        if (featureTable().entryCount() > 0) {
            long _pos = this._io.pos();
            this._io.seek(featureTable().entries().get(((int) 0)).sectionOffset());
            this.primarySection = new PfSectionRoot(this._io, this, _root);
            this.primarySection._read();
            this._io.seek(_pos);
        }
        return this.primarySection;
    }
    public void setPrimarySection(PfSectionRoot _v) { _dirty = true; primarySection = _v; }
    public void setPrimarySection_Enabled(boolean _v) { _dirty = true; _enabledPrimarySection = _v; }

    private void _writePrimarySection() {
        _shouldWritePrimarySection = false;
        if (featureTable().entryCount() > 0) {
            long _pos = this._io.pos();
            this._io.seek(featureTable().entries().get(((int) 0)).sectionOffset());
            if (!Objects.equals(this.primarySection._root(), _root()))
                throw new ConsistencyError("primary_section", _root(), this.primarySection._root());
            if (!Objects.equals(this.primarySection._parent(), this))
                throw new ConsistencyError("primary_section", this, this.primarySection._parent());
            this.primarySection._write_Seq(this._io);
            this._io.seek(_pos);
        }
    }
    private byte[] magic;
    private List<Long> headerVersionWords;
    private long headerReservedWord;
    private long headerPrefixBytes;
    private long featureTableOffset;
    private long footerOffset;
    private int reservedZero;
    private PoiMasterRecord _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Signature 0xFE followed by ASCII "DMT".
     */
    public byte[] magic() { return magic; }
    public void setMagic(byte[] _v) { _dirty = true; magic = _v; }

    /**
     * FixedFields[0..1]; stock [0x01000000, 0x01000000], unread on traced load paths.
     */
    public List<Long> headerVersionWords() { return headerVersionWords; }
    public void setHeaderVersionWords(List<Long> _v) { _dirty = true; headerVersionWords = _v; }

    /**
     * FixedFields[2]; stock 0, unread on traced load paths.
     */
    public long headerReservedWord() { return headerReservedWord; }
    public void setHeaderReservedWord(long _v) { _dirty = true; headerReservedWord = _v; }

    /**
     * FixedConstants[0]; stock 28 (0x1c), equals initial header read length in 0x1052b470.
     */
    public long headerPrefixBytes() { return headerPrefixBytes; }
    public void setHeaderPrefixBytes(long _v) { _dirty = true; headerPrefixBytes = _v; }

    /**
     * FixedConstants[1]; absolute offset of outer_feature_table (stock 30).
     */
    public long featureTableOffset() { return featureTableOffset; }
    public void setFeatureTableOffset(long _v) { _dirty = true; featureTableOffset = _v; }

    /**
     * SizeOrCount; absolute offset of 16-byte raw MD5 footer over [0, footer_offset).
     */
    public long footerOffset() { return footerOffset; }
    public void setFooterOffset(long _v) { _dirty = true; footerOffset = _v; }

    /**
     * High half of legacy TrailingField; stock 0 across all observed files.
     */
    public int reservedZero() { return reservedZero; }
    public void setReservedZero(int _v) { _dirty = true; reservedZero = _v; }
    public PoiMasterRecord _root() { return _root; }
    public void set_root(PoiMasterRecord _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
