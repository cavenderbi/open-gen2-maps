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
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Container format for Ford SYNC 2 (Wolverine) TMDB databases:
 * - Per-language POI spatial indexes (`PI`): Data/tmdb/{ENG,FRE,LLT,SPA}/*.tmdb
 * - Master POI database (`PF`): Data/tmdb/poi_data_nauc.tmdb, poi_data_anz.tmdb
 * - Traffic shortcut databases (`SC`): Data/traffic_data/compiler-*.tmdb
 * 
 * Verified across all 724 .tmdb files (A4: 258, A12: 310, F11: 2, K8: 154) and NavMapPluginMyGlobal.dll:
 * - Envelope & MD5 footer: 0x1052b470, 0x1052b21c, 0x1052ae74, 0x1052a8ac, 0x10611214
 * - Feature vectors & prefixes: 0x10539b54, 0x10541db4
 * - SpatialIndexTwoLevel: 0x1055025c, 0x105501a0, 0x10550070, 0x1053a4c8, 0x10551270
 * - GridIndexEx primary header & records: 0x10626504, 0x10625dc4, 0x10625e08, 0x1045c04c
 * - GridIndexEx sidecar & auxiliary lookup: 0x10540c78, 0x10541454
 * - NavMapPluginMyEarly.dll (`0x100edf3c`, `0x100f9ecc`, `0x1010525c`): identical header handling (`[4, 20)` and `[28, 30)` unread), but uses 8-byte (`count << 3`) spatial/`inverted_index` entries instead of `MyGlobal`'s 12-byte (`* 0xc`) stride; CERF traces confirm `/ENG/*.tmdb` is opened on demand during City/State lookups while `/LLT/0.tmdb` opens at boot.
 */
public class TmdbContainer extends KaitaiStruct.ReadWrite {
    public static TmdbContainer fromFile(String fileName) throws IOException {
        return new TmdbContainer(new ByteBufferKaitaiStream(fileName));
    }
    public TmdbContainer() {
        this(null, null, null);
    }

    public TmdbContainer(KaitaiStream _io) {
        this(_io, null, null);
    }

    public TmdbContainer(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public TmdbContainer(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, TmdbContainer _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.magic = this._io.readBytes(4);
        if (!(Arrays.equals(this.magic, new byte[] { -2, 68, 77, 84 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { -2, 68, 77, 84 }, this.magic, this._io, "/seq/0");
        }
        this.headerUnknownWords = new ArrayList<Long>();
        for (int i = 0; i < 3; i++) {
            this.headerUnknownWords.add(this._io.readU4le());
        }
        this.headerSizeMinus4 = this._io.readU4le();
        this.featureTableOffset = this._io.readU4le();
        this.footerOffset = this._io.readU4le();
        this.reservedZero = this._io.readU2le();
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.headerUnknownWords.size(); i++) {
        }
        featureTable();
        if (this.featureTable != null) {
            this.featureTable._fetchInstances();
        }
        footerMd5();
        if (this.footerMd5 != null) {
        }
        gridIndexExSidecar();
        if (this.gridIndexExSidecar != null) {
            this.gridIndexExSidecar._fetchInstances();
        }
        localeSpatial();
        if (this.localeSpatial != null) {
            this.localeSpatial._fetchInstances();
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
        _shouldWriteGridIndexExSidecar = _enabledGridIndexExSidecar;
        _shouldWriteLocaleSpatial = _enabledLocaleSpatial;
        _shouldWritePrimarySection = _enabledPrimarySection;
        this._io.writeBytes(this.magic);
        for (int i = 0; i < this.headerUnknownWords.size(); i++) {
            this._io.writeU4le(this.headerUnknownWords.get(((Number) (i)).intValue()));
        }
        this._io.writeU4le(this.headerSizeMinus4);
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
        if (this.headerUnknownWords.size() != 3)
            throw new ConsistencyError("header_unknown_words", 3, this.headerUnknownWords.size());
        for (int i = 0; i < this.headerUnknownWords.size(); i++) {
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
        if (_enabledGridIndexExSidecar) {
        }
        if (_enabledLocaleSpatial) {
        }
        if (_enabledPrimarySection) {
        }
        _dirty = false;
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

        public AttributeBitmapBook(KaitaiStream _io, TmdbContainer.FeatureVectorHeader _parent) {
            this(_io, _parent, null);
        }

        public AttributeBitmapBook(KaitaiStream _io, TmdbContainer.FeatureVectorHeader _parent, TmdbContainer _root) {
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
        private long rowCount;
        private int rowWidthBytes;
        private List<byte[]> rows;
        private TmdbContainer _root;
        private TmdbContainer.FeatureVectorHeader _parent;
        public long rowCount() { return rowCount; }
        public void setRowCount(long _v) { _dirty = true; rowCount = _v; }

        /**
         * Packed bytes per bitmap row; equals ceil(attribute_count / 8).
         */
        public int rowWidthBytes() { return rowWidthBytes; }
        public void setRowWidthBytes(int _v) { _dirty = true; rowWidthBytes = _v; }
        public List<byte[]> rows() { return rows; }
        public void setRows(List<byte[]> _v) { _dirty = true; rows = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(TmdbContainer.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
    }
    public static class DescriptorTable extends KaitaiStruct.ReadWrite {
        public DescriptorTable(int derivedCount) {
            this(null, null, null, derivedCount);
        }

        public DescriptorTable(KaitaiStream _io, int derivedCount) {
            this(_io, null, null, derivedCount);
        }

        public DescriptorTable(KaitaiStream _io, TmdbContainer.FeatureVectorHeader _parent, int derivedCount) {
            this(_io, _parent, null, derivedCount);
        }

        public DescriptorTable(KaitaiStream _io, TmdbContainer.FeatureVectorHeader _parent, TmdbContainer _root, int derivedCount) {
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
        private TmdbContainer _root;
        private TmdbContainer.FeatureVectorHeader _parent;

        /**
         * Producer prefix byte matching attribute_count (ignored by 0x10539b54).
         */
        public int prefixCount() { return prefixCount; }
        public void setPrefixCount(int _v) { _dirty = true; prefixCount = _v; }
        public List<SectionDescriptor> entries() { return entries; }
        public void setEntries(List<SectionDescriptor> _v) { _dirty = true; entries = _v; }
        public int derivedCount() { return derivedCount; }
        public void setDerivedCount(int _v) { _dirty = true; derivedCount = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(TmdbContainer.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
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

        public FeatureVectorHeader(KaitaiStream _io, TmdbContainer.SectionRoot _parent) {
            this(_io, _parent, null);
        }

        public FeatureVectorHeader(KaitaiStream _io, TmdbContainer.SectionRoot _parent, TmdbContainer _root) {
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
            bitmapBook();
            if (this.bitmapBook != null) {
                this.bitmapBook._fetchInstances();
            }
            descriptors();
            if (this.descriptors != null) {
                this.descriptors._fetchInstances();
            }
            names();
            if (this.names != null) {
                this.names._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteBitmapBook = _enabledBitmapBook;
            _shouldWriteDescriptors = _enabledDescriptors;
            _shouldWriteNames = _enabledNames;
            this._io.writeU1(this.attributeCount);
            this._io.writeU4le(this.bitmapBookOffset);
            this._io.writeU4le(this.descriptorsPrefixOffset);
            this._io.writeU4le(this.namesPrefixOffset);
        }

        public void _check() {
            if (_enabledBitmapBook) {
                if (!Objects.equals(this.bitmapBook._root(), _root()))
                    throw new ConsistencyError("bitmap_book", _root(), this.bitmapBook._root());
                if (!Objects.equals(this.bitmapBook._parent(), this))
                    throw new ConsistencyError("bitmap_book", this, this.bitmapBook._parent());
            }
            if (_enabledDescriptors) {
                if (!Objects.equals(this.descriptors._root(), _root()))
                    throw new ConsistencyError("descriptors", _root(), this.descriptors._root());
                if (!Objects.equals(this.descriptors._parent(), this))
                    throw new ConsistencyError("descriptors", this, this.descriptors._parent());
                if (this.descriptors.derivedCount() != descriptorCountComputed())
                    throw new ConsistencyError("descriptors", descriptorCountComputed(), this.descriptors.derivedCount());
            }
            if (_enabledNames) {
                if (!Objects.equals(this.names._root(), _root()))
                    throw new ConsistencyError("names", _root(), this.names._root());
                if (!Objects.equals(this.names._parent(), this))
                    throw new ConsistencyError("names", this, this.names._parent());
                if (this.names.entryCount() != ((Number) (attributeCount())).intValue())
                    throw new ConsistencyError("names", ((Number) (attributeCount())).intValue(), this.names.entryCount());
            }
            _dirty = false;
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
        private int attributeCount;
        private long bitmapBookOffset;
        private long descriptorsPrefixOffset;
        private long namesPrefixOffset;
        private TmdbContainer _root;
        private TmdbContainer.SectionRoot _parent;

        /**
         * Declared attribute count (2 for PI/SC; 14 for A4/A12 PF; 11 for K8 PF).
         */
        public int attributeCount() { return attributeCount; }
        public void setAttributeCount(int _v) { _dirty = true; attributeCount = _v; }

        /**
         * Absolute offset of the presence-bitmap book (stock 89).
         */
        public long bitmapBookOffset() { return bitmapBookOffset; }
        public void setBitmapBookOffset(long _v) { _dirty = true; bitmapBookOffset = _v; }

        /**
         * Offset of 1-byte descriptor count prefix; 44-byte descriptors start at +1.
         */
        public long descriptorsPrefixOffset() { return descriptorsPrefixOffset; }
        public void setDescriptorsPrefixOffset(long _v) { _dirty = true; descriptorsPrefixOffset = _v; }

        /**
         * Offset of 1-byte name count prefix; 32-byte names start at +1.
         */
        public long namesPrefixOffset() { return namesPrefixOffset; }
        public void setNamesPrefixOffset(long _v) { _dirty = true; namesPrefixOffset = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.SectionRoot _parent() { return _parent; }
        public void set_parent(TmdbContainer.SectionRoot _v) { _dirty = true; _parent = _v; }
    }
    public static class LocaleLanguageEntry extends KaitaiStruct.ReadWrite {
        public static LocaleLanguageEntry fromFile(String fileName) throws IOException {
            return new LocaleLanguageEntry(new ByteBufferKaitaiStream(fileName));
        }
        public LocaleLanguageEntry() {
            this(null, null, null);
        }

        public LocaleLanguageEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LocaleLanguageEntry(KaitaiStream _io, TmdbContainer.LocaleSpatialPayload _parent) {
            this(_io, _parent, null);
        }

        public LocaleLanguageEntry(KaitaiStream _io, TmdbContainer.LocaleSpatialPayload _parent, TmdbContainer _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.languageTag = new String(KaitaiStream.bytesTerminate(this._io.readBytes(4), (byte) 0, false), StandardCharsets.US_ASCII);
            this.languageSlotId = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.languageTag).getBytes(Charset.forName("ASCII")), 4, (byte) 0, (byte) 0);
            this._io.writeU2le(this.languageSlotId);
        }

        public void _check() {
            if ((this.languageTag).getBytes(Charset.forName("ASCII")).length > 4)
                throw new ConsistencyError("language_tag", 4, (this.languageTag).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.languageTag).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("language_tag", -1, KaitaiStream.byteArrayIndexOf((this.languageTag).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String languageTag;
        private int languageSlotId;
        private TmdbContainer _root;
        private TmdbContainer.LocaleSpatialPayload _parent;

        /**
         * Three-letter locale folder tag (e.g. "ENG", "FRE", "LLT", "SPA").
         */
        public String languageTag() { return languageTag; }
        public void setLanguageTag(String _v) { _dirty = true; languageTag = _v; }

        /**
         * Language slot/index paired with language_tag in 0x10626504 (always 1 in stock PI files).
         */
        public int languageSlotId() { return languageSlotId; }
        public void setLanguageSlotId(int _v) { _dirty = true; languageSlotId = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.LocaleSpatialPayload _parent() { return _parent; }
        public void set_parent(TmdbContainer.LocaleSpatialPayload _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Confirmed PI GridIndexEx primary payload starting at primary_offset (249).
     * Header parsed by GridIndexEx v0x02000000 header reader (0x10626504 at vtable
     * 0x107c5c50+0x24): u2 language_count followed by language_count x 6-byte
     * (4B language_tag, u2 language_slot_id) entries inserted into the GridIndexEx
     * language map via 0x1045c04c (packed as (slot_id << 16) | (part & 0xff) at
     * 0x10626354). Each following 33-byte record comprises 1B bitmap_row_selector,
     * 8B Point v0x01000000, and 24B (0xc0 bits) GridIndexEx v0x02000000
     * (0x10625dc4 / 0x10625e08).
     * Note on earlier ShapePoint byte-270 observation: byte 257 (249 + 8) is the
     * actual start of record 0; byte 270 lands 13 bytes inside record 0 on its
     * GridIndexEx.language_tag field (after 1B selector + 8B Point + 4B category_id).
     * All 724 .tmdb files on A4/A12/F11/K8 have feature_kind "PI", "PF", or "SC"
     * (no "RouteGuide" or other TMDB feature kinds exist on stock cards).
     */
    public static class LocaleSpatialPayload extends KaitaiStruct.ReadWrite {
        public static LocaleSpatialPayload fromFile(String fileName) throws IOException {
            return new LocaleSpatialPayload(new ByteBufferKaitaiStream(fileName));
        }
        public LocaleSpatialPayload() {
            this(null, null, null);
        }

        public LocaleSpatialPayload(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LocaleSpatialPayload(KaitaiStream _io, TmdbContainer _parent) {
            this(_io, _parent, null);
        }

        public LocaleSpatialPayload(KaitaiStream _io, TmdbContainer _parent, TmdbContainer _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.unknownU16A = this._io.readU2le();
            this.languageEntries = new ArrayList<LocaleLanguageEntry>();
            for (int i = 0; i < unknownU16A(); i++) {
                LocaleLanguageEntry _t_languageEntries = new LocaleLanguageEntry(this._io, this, _root);
                try {
                    _t_languageEntries._read();
                } finally {
                    this.languageEntries.add(_t_languageEntries);
                }
            }
            this.records = new ArrayList<LocaleSpatialRecord>();
            for (int i = 0; i < ((((Number) (_root().primarySection().trailingIndexOffset())).longValue() - ((Number) (_root().primarySection().featureVectors().descriptors().entries().get(((int) 1)).primaryOffset())).longValue()) - (((long) 2) + ((Number) (unknownU16A())).longValue() * ((long) 6))) / 33; i++) {
                LocaleSpatialRecord _t_records = new LocaleSpatialRecord(this._io, this, _root);
                try {
                    _t_records._read();
                } finally {
                    this.records.add(_t_records);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.languageEntries.size(); i++) {
                this.languageEntries.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.unknownU16A);
            for (int i = 0; i < this.languageEntries.size(); i++) {
                this.languageEntries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.languageEntries.size() != unknownU16A())
                throw new ConsistencyError("language_entries", unknownU16A(), this.languageEntries.size());
            for (int i = 0; i < this.languageEntries.size(); i++) {
                if (!Objects.equals(this.languageEntries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("language_entries", _root(), this.languageEntries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.languageEntries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("language_entries", this, this.languageEntries.get(((Number) (i)).intValue())._parent());
            }
            if (this.records.size() != ((((Number) (_root().primarySection().trailingIndexOffset())).longValue() - ((Number) (_root().primarySection().featureVectors().descriptors().entries().get(((int) 1)).primaryOffset())).longValue()) - (((long) 2) + ((Number) (unknownU16A())).longValue() * ((long) 6))) / 33)
                throw new ConsistencyError("records", ((((Number) (_root().primarySection().trailingIndexOffset())).longValue() - ((Number) (_root().primarySection().featureVectors().descriptors().entries().get(((int) 1)).primaryOffset())).longValue()) - (((long) 2) + ((Number) (unknownU16A())).longValue() * ((long) 6))) / 33, this.records.size());
            for (int i = 0; i < this.records.size(); i++) {
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private String languageTag;

        /**
         * Backwards-compatible alias for language_entries[0].language_tag.
         */
        public String languageTag() {
            if (this.languageTag != null)
                return this.languageTag;
            this.languageTag = (unknownU16A() > 0 ? languageEntries().get(((int) 0)).languageTag() : "");
            return this.languageTag;
        }
        public void _invalidateLanguageTag() { this.languageTag = null; }
        private Integer unknownU16B;

        /**
         * Backwards-compatible alias for language_entries[0].language_slot_id (always 1 in stock PI files).
         */
        public Integer unknownU16B() {
            if (this.unknownU16B != null)
                return this.unknownU16B;
            this.unknownU16B = ((Number) ((unknownU16A() > 0 ? languageEntries().get(((int) 0)).languageSlotId() : ((int) 0)))).intValue();
            return this.unknownU16B;
        }
        public void _invalidateUnknownU16B() { this.unknownU16B = null; }
        private int unknownU16A;
        private List<LocaleLanguageEntry> languageEntries;
        private List<LocaleSpatialRecord> records;
        private TmdbContainer _root;
        private TmdbContainer _parent;

        /**
         * Language entry count (0x10626528; always 1 across all 716 stock PI files).
         */
        public int unknownU16A() { return unknownU16A; }
        public void setUnknownU16A(int _v) { _dirty = true; unknownU16A = _v; }
        public List<LocaleLanguageEntry> languageEntries() { return languageEntries; }
        public void setLanguageEntries(List<LocaleLanguageEntry> _v) { _dirty = true; languageEntries = _v; }
        public List<LocaleSpatialRecord> records() { return records; }
        public void setRecords(List<LocaleSpatialRecord> _v) { _dirty = true; records = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer _parent() { return _parent; }
        public void set_parent(TmdbContainer _v) { _dirty = true; _parent = _v; }
    }
    public static class LocaleSpatialRecord extends KaitaiStruct.ReadWrite {
        public static LocaleSpatialRecord fromFile(String fileName) throws IOException {
            return new LocaleSpatialRecord(new ByteBufferKaitaiStream(fileName));
        }
        public LocaleSpatialRecord() {
            this(null, null, null);
        }

        public LocaleSpatialRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LocaleSpatialRecord(KaitaiStream _io, TmdbContainer.LocaleSpatialPayload _parent) {
            this(_io, _parent, null);
        }

        public LocaleSpatialRecord(KaitaiStream _io, TmdbContainer.LocaleSpatialPayload _parent, TmdbContainer _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.bitmapRowSelector = this._io.readU1();
            this.pointLonMicro = this._io.readS4le();
            this.pointLatMicro = this._io.readS4le();
            this.categoryId = this._io.readU4le();
            this.languageTag = new String(KaitaiStream.bytesTerminate(this._io.readBytes(4), (byte) 0, false), StandardCharsets.US_ASCII);
            this.gridLatMicro = this._io.readS4le();
            this.gridLonMicro = this._io.readS4le();
            this.nearbyRootOffset = this._io.readU4le();
            this.nearbyRootLength = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.bitmapRowSelector);
            this._io.writeS4le(this.pointLonMicro);
            this._io.writeS4le(this.pointLatMicro);
            this._io.writeU4le(this.categoryId);
            this._io.writeBytesLimit((this.languageTag).getBytes(Charset.forName("ASCII")), 4, (byte) 0, (byte) 0);
            this._io.writeS4le(this.gridLatMicro);
            this._io.writeS4le(this.gridLonMicro);
            this._io.writeU4le(this.nearbyRootOffset);
            this._io.writeU4le(this.nearbyRootLength);
        }

        public void _check() {
            if ((this.languageTag).getBytes(Charset.forName("ASCII")).length > 4)
                throw new ConsistencyError("language_tag", 4, (this.languageTag).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.languageTag).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("language_tag", -1, KaitaiStream.byteArrayIndexOf((this.languageTag).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private int bitmapRowSelector;
        private int pointLonMicro;
        private int pointLatMicro;
        private long categoryId;
        private String languageTag;
        private int gridLatMicro;
        private int gridLonMicro;
        private long nearbyRootOffset;
        private long nearbyRootLength;
        private TmdbContainer _root;
        private TmdbContainer.LocaleSpatialPayload _parent;

        /**
         * Indexes attribute_bitmap_book.rows; always 0 in stock PI files.
         */
        public int bitmapRowSelector() { return bitmapRowSelector; }
        public void setBitmapRowSelector(int _v) { _dirty = true; bitmapRowSelector = _v; }

        /**
         * PointStd longitude in microdegrees (1e-6 deg).
         */
        public int pointLonMicro() { return pointLonMicro; }
        public void setPointLonMicro(int _v) { _dirty = true; pointLonMicro = _v; }

        /**
         * PointStd latitude in microdegrees (1e-6 deg).
         */
        public int pointLatMicro() { return pointLatMicro; }
        public void setPointLatMicro(int _v) { _dirty = true; pointLatMicro = _v; }

        /**
         * GridIndexEx category ID (matches numeric filename stem).
         */
        public long categoryId() { return categoryId; }
        public void setCategoryId(long _v) { _dirty = true; categoryId = _v; }

        /**
         * GridIndexEx language tag (matches containing directory).
         */
        public String languageTag() { return languageTag; }
        public void setLanguageTag(String _v) { _dirty = true; languageTag = _v; }

        /**
         * GridIndexEx latitude in microdegrees (note lat precedes lon here).
         */
        public int gridLatMicro() { return gridLatMicro; }
        public void setGridLatMicro(int _v) { _dirty = true; gridLatMicro = _v; }

        /**
         * GridIndexEx longitude in microdegrees.
         */
        public int gridLonMicro() { return gridLonMicro; }
        public void setGridLonMicro(int _v) { _dirty = true; gridLonMicro = _v; }

        /**
         * Logical byte offset of the trie root in poi_near_by_speller_*.index.
         */
        public long nearbyRootOffset() { return nearbyRootOffset; }
        public void setNearbyRootOffset(long _v) { _dirty = true; nearbyRootOffset = _v; }

        /**
         * Resident byte length of the nearby speller trie root.
         */
        public long nearbyRootLength() { return nearbyRootLength; }
        public void setNearbyRootLength(long _v) { _dirty = true; nearbyRootLength = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.LocaleSpatialPayload _parent() { return _parent; }
        public void set_parent(TmdbContainer.LocaleSpatialPayload _v) { _dirty = true; _parent = _v; }
    }
    public static class NameTable extends KaitaiStruct.ReadWrite {
        public NameTable(int entryCount) {
            this(null, null, null, entryCount);
        }

        public NameTable(KaitaiStream _io, int entryCount) {
            this(_io, null, null, entryCount);
        }

        public NameTable(KaitaiStream _io, TmdbContainer.FeatureVectorHeader _parent, int entryCount) {
            this(_io, _parent, null, entryCount);
        }

        public NameTable(KaitaiStream _io, TmdbContainer.FeatureVectorHeader _parent, TmdbContainer _root, int entryCount) {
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
        private TmdbContainer _root;
        private TmdbContainer.FeatureVectorHeader _parent;

        /**
         * Producer prefix byte matching attribute_count.
         */
        public int prefixCount() { return prefixCount; }
        public void setPrefixCount(int _v) { _dirty = true; prefixCount = _v; }
        public List<String> entries() { return entries; }
        public void setEntries(List<String> _v) { _dirty = true; entries = _v; }
        public int entryCount() { return entryCount; }
        public void setEntryCount(int _v) { _dirty = true; entryCount = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.FeatureVectorHeader _parent() { return _parent; }
        public void set_parent(TmdbContainer.FeatureVectorHeader _v) { _dirty = true; _parent = _v; }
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

        public OuterFeatureEntry(KaitaiStream _io, TmdbContainer.OuterFeatureTable _parent) {
            this(_io, _parent, null);
        }

        public OuterFeatureEntry(KaitaiStream _io, TmdbContainer.OuterFeatureTable _parent, TmdbContainer _root) {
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
        private TmdbContainer _root;
        private TmdbContainer.OuterFeatureTable _parent;

        /**
         * Stock names are "PI" (locale POI index), "PF" (POI master), or "SC" (traffic shortcuts).
         */
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }

        /**
         * Absolute offset of the section root (stock 52).
         */
        public long sectionOffset() { return sectionOffset; }
        public void setSectionOffset(long _v) { _dirty = true; sectionOffset = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.OuterFeatureTable _parent() { return _parent; }
        public void set_parent(TmdbContainer.OuterFeatureTable _v) { _dirty = true; _parent = _v; }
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

        public OuterFeatureTable(KaitaiStream _io, TmdbContainer _parent) {
            this(_io, _parent, null);
        }

        public OuterFeatureTable(KaitaiStream _io, TmdbContainer _parent, TmdbContainer _root) {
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
        private TmdbContainer _root;
        private TmdbContainer _parent;
        public int entryCount() { return entryCount; }
        public void setEntryCount(int _v) { _dirty = true; entryCount = _v; }
        public List<OuterFeatureEntry> entries() { return entries; }
        public void setEntries(List<OuterFeatureEntry> _v) { _dirty = true; entries = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer _parent() { return _parent; }
        public void set_parent(TmdbContainer _v) { _dirty = true; _parent = _v; }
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

        public SectionDescriptor(KaitaiStream _io, TmdbContainer.DescriptorTable _parent) {
            this(_io, _parent, null);
        }

        public SectionDescriptor(KaitaiStream _io, TmdbContainer.DescriptorTable _parent, TmdbContainer _root) {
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
        private TmdbContainer _root;
        private TmdbContainer.DescriptorTable _parent;

        /**
         * C++ attribute/section class name (e.g. "Point", "GridIndexEx", "Multi New Name").
         */
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }

        /**
         * Packed little-endian version enforced by 0x10541db4 (e.g. 0x01000000, 0x02000000, 0x03000000).
         */
        public long version() { return version; }
        public void setVersion(long _v) { _dirty = true; version = _v; }

        /**
         * Primary data offset (0 if unused; 249 for GridIndexEx in PI).
         */
        public long primaryOffset() { return primaryOffset; }
        public void setPrimaryOffset(long _v) { _dirty = true; primaryOffset = _v; }

        /**
         * Secondary data offset (0 if unused; sidecar pointer for GridIndexEx in PI; secondary attribute data in PF).
         */
        public long secondaryOffset() { return secondaryOffset; }
        public void setSecondaryOffset(long _v) { _dirty = true; secondaryOffset = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.DescriptorTable _parent() { return _parent; }
        public void set_parent(TmdbContainer.DescriptorTable _v) { _dirty = true; _parent = _v; }
    }
    public static class SectionRoot extends KaitaiStruct.ReadWrite {
        public static SectionRoot fromFile(String fileName) throws IOException {
            return new SectionRoot(new ByteBufferKaitaiStream(fileName));
        }
        public SectionRoot() {
            this(null, null, null);
        }

        public SectionRoot(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionRoot(KaitaiStream _io, TmdbContainer _parent) {
            this(_io, _parent, null);
        }

        public SectionRoot(KaitaiStream _io, TmdbContainer _parent, TmdbContainer _root) {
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
        private TmdbContainer _root;
        private TmdbContainer _parent;

        /**
         * Bounding box west longitude in microdegrees (1e-6 deg).
         */
        public int minLonMicro() { return minLonMicro; }
        public void setMinLonMicro(int _v) { _dirty = true; minLonMicro = _v; }

        /**
         * Bounding box south latitude in microdegrees (1e-6 deg).
         */
        public int minLatMicro() { return minLatMicro; }
        public void setMinLatMicro(int _v) { _dirty = true; minLatMicro = _v; }

        /**
         * Bounding box east longitude in microdegrees (1e-6 deg).
         */
        public int maxLonMicro() { return maxLonMicro; }
        public void setMaxLonMicro(int _v) { _dirty = true; maxLonMicro = _v; }

        /**
         * Bounding box north latitude in microdegrees (1e-6 deg).
         */
        public int maxLatMicro() { return maxLatMicro; }
        public void setMaxLatMicro(int _v) { _dirty = true; maxLatMicro = _v; }

        /**
         * Absolute offset of the feature vectors header (stock 76).
         */
        public long featureVectorsOffset() { return featureVectorsOffset; }
        public void setFeatureVectorsOffset(long _v) { _dirty = true; featureVectorsOffset = _v; }

        /**
         * Absolute offset of the SpatialIndexTwoLevel trailing directory header.
         */
        public long trailingIndexOffset() { return trailingIndexOffset; }
        public void setTrailingIndexOffset(long _v) { _dirty = true; trailingIndexOffset = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer _parent() { return _parent; }
        public void set_parent(TmdbContainer _v) { _dirty = true; _parent = _v; }
    }
    public static class SidecarBandEntry extends KaitaiStruct.ReadWrite {
        public static SidecarBandEntry fromFile(String fileName) throws IOException {
            return new SidecarBandEntry(new ByteBufferKaitaiStream(fileName));
        }
        public SidecarBandEntry() {
            this(null, null, null);
        }

        public SidecarBandEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SidecarBandEntry(KaitaiStream _io, TmdbContainer.SidecarPayload _parent) {
            this(_io, _parent, null);
        }

        public SidecarBandEntry(KaitaiStream _io, TmdbContainer.SidecarPayload _parent, TmdbContainer _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.minKey = this._io.readU4le();
            this.maxKey = this._io.readU4le();
            this.rowPtr = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.minKey);
            this._io.writeU4le(this.maxKey);
            this._io.writeU4le(this.rowPtr);
        }

        public void _check() {
            _dirty = false;
        }
        private long minKey;
        private long maxKey;
        private long rowPtr;
        private TmdbContainer _root;
        private TmdbContainer.SidecarPayload _parent;
        public long minKey() { return minKey; }
        public void setMinKey(long _v) { _dirty = true; minKey = _v; }
        public long maxKey() { return maxKey; }
        public void setMaxKey(long _v) { _dirty = true; maxKey = _v; }
        public long rowPtr() { return rowPtr; }
        public void setRowPtr(long _v) { _dirty = true; rowPtr = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.SidecarPayload _parent() { return _parent; }
        public void set_parent(TmdbContainer.SidecarPayload _v) { _dirty = true; _parent = _v; }
    }
    public static class SidecarBandRow extends KaitaiStruct.ReadWrite {
        public static SidecarBandRow fromFile(String fileName) throws IOException {
            return new SidecarBandRow(new ByteBufferKaitaiStream(fileName));
        }
        public SidecarBandRow() {
            this(null, null, null);
        }

        public SidecarBandRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SidecarBandRow(KaitaiStream _io, TmdbContainer.SidecarPayload _parent) {
            this(_io, _parent, null);
        }

        public SidecarBandRow(KaitaiStream _io, TmdbContainer.SidecarPayload _parent, TmdbContainer _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstPackedSlot = this._io.readU4le();
            this.lastPackedSlot = this._io.readU4le();
            this.reservedZero = this._io.readU4le();
            this.slotCountShifted = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.firstPackedSlot);
            this._io.writeU4le(this.lastPackedSlot);
            this._io.writeU4le(this.reservedZero);
            this._io.writeU4le(this.slotCountShifted);
        }

        public void _check() {
            _dirty = false;
        }
        private long firstPackedSlot;
        private long lastPackedSlot;
        private long reservedZero;
        private long slotCountShifted;
        private TmdbContainer _root;
        private TmdbContainer.SidecarPayload _parent;
        public long firstPackedSlot() { return firstPackedSlot; }
        public void setFirstPackedSlot(long _v) { _dirty = true; firstPackedSlot = _v; }
        public long lastPackedSlot() { return lastPackedSlot; }
        public void setLastPackedSlot(long _v) { _dirty = true; lastPackedSlot = _v; }
        public long reservedZero() { return reservedZero; }
        public void setReservedZero(long _v) { _dirty = true; reservedZero = _v; }

        /**
         * Equals slot_count << 8.
         */
        public long slotCountShifted() { return slotCountShifted; }
        public void setSlotCountShifted(long _v) { _dirty = true; slotCountShifted = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.SidecarPayload _parent() { return _parent; }
        public void set_parent(TmdbContainer.SidecarPayload _v) { _dirty = true; _parent = _v; }
    }

    /**
     * GridIndexEx secondary sidecar payload for PI files (0x10540c78, 0x10541454).
     * Span is [secondary_offset, footer_offset).
     */
    public static class SidecarPayload extends KaitaiStruct.ReadWrite {
        public SidecarPayload(long baseOff) {
            this(null, null, null, baseOff);
        }

        public SidecarPayload(KaitaiStream _io, long baseOff) {
            this(_io, null, null, baseOff);
        }

        public SidecarPayload(KaitaiStream _io, TmdbContainer _parent, long baseOff) {
            this(_io, _parent, null, baseOff);
        }

        public SidecarPayload(KaitaiStream _io, TmdbContainer _parent, TmdbContainer _root, long baseOff) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.baseOff = baseOff;
        }
        public void _read() {
            this.outerCount = this._io.readU4le();
            this.primarySize = this._io.readU4le();
            this.rowWidth = this._io.readU4le();
            this.categoryByteA = this._io.readU2le();
            this.const1a = this._io.readU2le();
            this.categoryByteB = this._io.readU2le();
            this.const1b = this._io.readU2le();
            this.subHeaderPtr = this._io.readU4le();
            this.const1c = this._io.readU4le();
            this.categoryByteC = this._io.readU2le();
            this.const1d = this._io.readU2le();
            this.bandTablePtr = this._io.readU4le();
            this.bandCount = this._io.readU4le();
            this.bandEntries = new ArrayList<SidecarBandEntry>();
            for (int i = 0; i < bandCount(); i++) {
                SidecarBandEntry _t_bandEntries = new SidecarBandEntry(this._io, this, _root);
                try {
                    _t_bandEntries._read();
                } finally {
                    this.bandEntries.add(_t_bandEntries);
                }
            }
            this.bandRows = new ArrayList<SidecarBandRow>();
            for (int i = 0; i < bandCount(); i++) {
                SidecarBandRow _t_bandRows = new SidecarBandRow(this._io, this, _root);
                try {
                    _t_bandRows._read();
                } finally {
                    this.bandRows.add(_t_bandRows);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.bandEntries.size(); i++) {
                this.bandEntries.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.bandRows.size(); i++) {
                this.bandRows.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.outerCount);
            this._io.writeU4le(this.primarySize);
            this._io.writeU4le(this.rowWidth);
            this._io.writeU2le(this.categoryByteA);
            this._io.writeU2le(this.const1a);
            this._io.writeU2le(this.categoryByteB);
            this._io.writeU2le(this.const1b);
            this._io.writeU4le(this.subHeaderPtr);
            this._io.writeU4le(this.const1c);
            this._io.writeU2le(this.categoryByteC);
            this._io.writeU2le(this.const1d);
            this._io.writeU4le(this.bandTablePtr);
            this._io.writeU4le(this.bandCount);
            for (int i = 0; i < this.bandEntries.size(); i++) {
                this.bandEntries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.bandRows.size(); i++) {
                this.bandRows.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.bandEntries.size() != bandCount())
                throw new ConsistencyError("band_entries", bandCount(), this.bandEntries.size());
            for (int i = 0; i < this.bandEntries.size(); i++) {
                if (!Objects.equals(this.bandEntries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("band_entries", _root(), this.bandEntries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.bandEntries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("band_entries", this, this.bandEntries.get(((Number) (i)).intValue())._parent());
            }
            if (this.bandRows.size() != bandCount())
                throw new ConsistencyError("band_rows", bandCount(), this.bandRows.size());
            for (int i = 0; i < this.bandRows.size(); i++) {
                if (!Objects.equals(this.bandRows.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("band_rows", _root(), this.bandRows.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.bandRows.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("band_rows", this, this.bandRows.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private long outerCount;
        private long primarySize;
        private long rowWidth;
        private int categoryByteA;
        private int const1a;
        private int categoryByteB;
        private int const1b;
        private long subHeaderPtr;
        private long const1c;
        private int categoryByteC;
        private int const1d;
        private long bandTablePtr;
        private long bandCount;
        private List<SidecarBandEntry> bandEntries;
        private List<SidecarBandRow> bandRows;
        private long baseOff;
        private TmdbContainer _root;
        private TmdbContainer _parent;

        /**
         * Stock value 1.
         */
        public long outerCount() { return outerCount; }
        public void setOuterCount(long _v) { _dirty = true; outerCount = _v; }

        /**
         * Equals 4 + 12 * band_count.
         */
        public long primarySize() { return primarySize; }
        public void setPrimarySize(long _v) { _dirty = true; primarySize = _v; }

        /**
         * Stock value 16.
         */
        public long rowWidth() { return rowWidth; }
        public void setRowWidth(long _v) { _dirty = true; rowWidth = _v; }

        /**
         * Low byte of decimal category ID (category & 0xff).
         */
        public int categoryByteA() { return categoryByteA; }
        public void setCategoryByteA(int _v) { _dirty = true; categoryByteA = _v; }
        public int const1a() { return const1a; }
        public void setConst1a(int _v) { _dirty = true; const1a = _v; }
        public int categoryByteB() { return categoryByteB; }
        public void setCategoryByteB(int _v) { _dirty = true; categoryByteB = _v; }
        public int const1b() { return const1b; }
        public void setConst1b(int _v) { _dirty = true; const1b = _v; }

        /**
         * Equals base_off + 24.
         */
        public long subHeaderPtr() { return subHeaderPtr; }
        public void setSubHeaderPtr(long _v) { _dirty = true; subHeaderPtr = _v; }
        public long const1c() { return const1c; }
        public void setConst1c(long _v) { _dirty = true; const1c = _v; }
        public int categoryByteC() { return categoryByteC; }
        public void setCategoryByteC(int _v) { _dirty = true; categoryByteC = _v; }
        public int const1d() { return const1d; }
        public void setConst1d(int _v) { _dirty = true; const1d = _v; }

        /**
         * Equals base_off + 36.
         */
        public long bandTablePtr() { return bandTablePtr; }
        public void setBandTablePtr(long _v) { _dirty = true; bandTablePtr = _v; }
        public long bandCount() { return bandCount; }
        public void setBandCount(long _v) { _dirty = true; bandCount = _v; }
        public List<SidecarBandEntry> bandEntries() { return bandEntries; }
        public void setBandEntries(List<SidecarBandEntry> _v) { _dirty = true; bandEntries = _v; }
        public List<SidecarBandRow> bandRows() { return bandRows; }
        public void setBandRows(List<SidecarBandRow> _v) { _dirty = true; bandRows = _v; }
        public long baseOff() { return baseOff; }
        public void setBaseOff(long _v) { _dirty = true; baseOff = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer _parent() { return _parent; }
        public void set_parent(TmdbContainer _v) { _dirty = true; _parent = _v; }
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

        public SpatialCell(KaitaiStream _io, TmdbContainer.SpatialDirectoryRow _parent) {
            this(_io, _parent, null);
        }

        public SpatialCell(KaitaiStream _io, TmdbContainer.SpatialDirectoryRow _parent, TmdbContainer _root) {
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
        }

        public void _write_Seq() {
            _assertNotDirty();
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
            _dirty = false;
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
        private TmdbContainer _root;
        private TmdbContainer.SpatialDirectoryRow _parent;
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
         * MSB-first bit-packed (key_residual, offset_residual) pairs, zero-padded to byte boundary.
         */
        public byte[] packedResiduals() { return packedResiduals; }
        public void setPackedResiduals(byte[] _v) { _dirty = true; packedResiduals = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.SpatialDirectoryRow _parent() { return _parent; }
        public void set_parent(TmdbContainer.SpatialDirectoryRow _v) { _dirty = true; _parent = _v; }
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

        public SpatialDirectoryRow(KaitaiStream _io, TmdbContainer.SpatialIndexTwoLevel _parent) {
            this(_io, _parent, null);
        }

        public SpatialDirectoryRow(KaitaiStream _io, TmdbContainer.SpatialIndexTwoLevel _parent, TmdbContainer _root) {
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
        private TmdbContainer _root;
        private TmdbContainer.SpatialIndexTwoLevel _parent;
        public long cellKey() { return cellKey; }
        public void setCellKey(long _v) { _dirty = true; cellKey = _v; }
        public long cellOffset() { return cellOffset; }
        public void setCellOffset(long _v) { _dirty = true; cellOffset = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.SpatialIndexTwoLevel _parent() { return _parent; }
        public void set_parent(TmdbContainer.SpatialIndexTwoLevel _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Two-level Hilbert spatial index at trailing_index_offset (0x1055025c).
     * Present in PI, PF, and SC files.
     */
    public static class SpatialIndexTwoLevel extends KaitaiStruct.ReadWrite {
        public SpatialIndexTwoLevel(long baseOff) {
            this(null, null, null, baseOff);
        }

        public SpatialIndexTwoLevel(KaitaiStream _io, long baseOff) {
            this(_io, null, null, baseOff);
        }

        public SpatialIndexTwoLevel(KaitaiStream _io, TmdbContainer.SectionRoot _parent, long baseOff) {
            this(_io, _parent, null, baseOff);
        }

        public SpatialIndexTwoLevel(KaitaiStream _io, TmdbContainer.SectionRoot _parent, TmdbContainer _root, long baseOff) {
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
        private TmdbContainer _root;
        private TmdbContainer.SectionRoot _parent;

        /**
         * Stock value 2.
         */
        public int variant() { return variant; }
        public void setVariant(int _v) { _dirty = true; variant = _v; }

        /**
         * Hilbert projection grid south latitude in microdegrees.
         */
        public int gridSouthMicro() { return gridSouthMicro; }
        public void setGridSouthMicro(int _v) { _dirty = true; gridSouthMicro = _v; }

        /**
         * Hilbert projection grid west longitude in microdegrees.
         */
        public int gridWestMicro() { return gridWestMicro; }
        public void setGridWestMicro(int _v) { _dirty = true; gridWestMicro = _v; }

        /**
         * Hilbert projection grid north latitude in microdegrees.
         */
        public int gridNorthMicro() { return gridNorthMicro; }
        public void setGridNorthMicro(int _v) { _dirty = true; gridNorthMicro = _v; }

        /**
         * Hilbert projection grid east longitude in microdegrees.
         */
        public int gridEastMicro() { return gridEastMicro; }
        public void setGridEastMicro(int _v) { _dirty = true; gridEastMicro = _v; }

        /**
         * Minimum query weight depth (0x105503b8 -> 0x1053aad0); 15 on PI/PF (all cards) and F11/K8 SC, 0 on A4/A12 SC.
         */
        public long firstOption() { return firstOption; }
        public void setFirstOption(long _v) { _dirty = true; firstOption = _v; }

        /**
         * Hilbert final subdivision depth (stock 15 across all 724 .tmdb files).
         */
        public long depth() { return depth; }
        public void setDepth(long _v) { _dirty = true; depth = _v; }

        /**
         * IEEE binary32 cell_margin_fraction bits (0x1053a4c8 -> 0x10551270); stock 0 (0.0f) across all 724 files.
         */
        public long thirdOption() { return thirdOption; }
        public void setThirdOption(long _v) { _dirty = true; thirdOption = _v; }

        /**
         * Absolute offset of the 17-byte directory header (equals base_off + 33).
         */
        public long directoryHeaderOffset() { return directoryHeaderOffset; }
        public void setDirectoryHeaderOffset(long _v) { _dirty = true; directoryHeaderOffset = _v; }

        /**
         * Upper bit-width selecting directory row (stock 20; low 12 bits select slot).
         */
        public int upperKeyWidth() { return upperKeyWidth; }
        public void setUpperKeyWidth(int _v) { _dirty = true; upperKeyWidth = _v; }

        /**
         * Stock value 8192.
         */
        public long bufferSize() { return bufferSize; }
        public void setBufferSize(long _v) { _dirty = true; bufferSize = _v; }

        /**
         * Exclusive terminal slot key ((row_count - 1) << (32 - upper_key_width)) | last_cell_slots.
         */
        public long terminalSlotKey() { return terminalSlotKey; }
        public void setTerminalSlotKey(long _v) { _dirty = true; terminalSlotKey = _v; }

        /**
         * Number of directory rows.
         */
        public long rowCount() { return rowCount; }
        public void setRowCount(long _v) { _dirty = true; rowCount = _v; }

        /**
         * Absolute offset of directory_rows (equals base_off + 50).
         */
        public long directoryOffset() { return directoryOffset; }
        public void setDirectoryOffset(long _v) { _dirty = true; directoryOffset = _v; }
        public List<SpatialDirectoryRow> directoryRows() { return directoryRows; }
        public void setDirectoryRows(List<SpatialDirectoryRow> _v) { _dirty = true; directoryRows = _v; }
        public long baseOff() { return baseOff; }
        public void setBaseOff(long _v) { _dirty = true; baseOff = _v; }
        public TmdbContainer _root() { return _root; }
        public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
        public TmdbContainer.SectionRoot _parent() { return _parent; }
        public void set_parent(TmdbContainer.SectionRoot _v) { _dirty = true; _parent = _v; }
    }
    private String featureKind;
    public String featureKind() {
        if (this.featureKind != null)
            return this.featureKind;
        this.featureKind = (featureTable().entryCount() > 0 ? featureTable().entries().get(((int) 0)).name() : "");
        return this.featureKind;
    }
    public void _invalidateFeatureKind() { this.featureKind = null; }
    private OuterFeatureTable featureTable;
    private boolean _shouldWriteFeatureTable = false;
    private boolean _enabledFeatureTable = true;

    /**
     * Outer feature-entry table at feature_table_offset (stock 30).
     */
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
    private SidecarPayload gridIndexExSidecar;
    private boolean _shouldWriteGridIndexExSidecar = false;
    private boolean _enabledGridIndexExSidecar = true;

    /**
     * GridIndexEx secondary sidecar for PI files (band directory + packed-slot bounds).
     */
    public SidecarPayload gridIndexExSidecar() {
        if (_shouldWriteGridIndexExSidecar)
            _writeGridIndexExSidecar();
        if (this.gridIndexExSidecar != null)
            return this.gridIndexExSidecar;
        if (!_enabledGridIndexExSidecar)
            return null;
        if ( ((featureKind().equals("PI")) && (primarySection().featureVectors().attributeCount() >= 2) && (primarySection().featureVectors().descriptors().entries().get(((int) 1)).secondaryOffset() != 0)) ) {
            long _pos = this._io.pos();
            this._io.seek(primarySection().featureVectors().descriptors().entries().get(((int) 1)).secondaryOffset());
            this.gridIndexExSidecar = new SidecarPayload(this._io, this, _root, primarySection().featureVectors().descriptors().entries().get(((int) 1)).secondaryOffset());
            this.gridIndexExSidecar._read();
            this._io.seek(_pos);
        }
        return this.gridIndexExSidecar;
    }
    public void setGridIndexExSidecar(SidecarPayload _v) { _dirty = true; gridIndexExSidecar = _v; }
    public void setGridIndexExSidecar_Enabled(boolean _v) { _dirty = true; _enabledGridIndexExSidecar = _v; }

    private void _writeGridIndexExSidecar() {
        _shouldWriteGridIndexExSidecar = false;
        if ( ((featureKind().equals("PI")) && (primarySection().featureVectors().attributeCount() >= 2) && (primarySection().featureVectors().descriptors().entries().get(((int) 1)).secondaryOffset() != 0)) ) {
            long _pos = this._io.pos();
            this._io.seek(primarySection().featureVectors().descriptors().entries().get(((int) 1)).secondaryOffset());
            if (!Objects.equals(this.gridIndexExSidecar._root(), _root()))
                throw new ConsistencyError("grid_index_ex_sidecar", _root(), this.gridIndexExSidecar._root());
            if (!Objects.equals(this.gridIndexExSidecar._parent(), this))
                throw new ConsistencyError("grid_index_ex_sidecar", this, this.gridIndexExSidecar._parent());
            if (this.gridIndexExSidecar.baseOff() != primarySection().featureVectors().descriptors().entries().get(((int) 1)).secondaryOffset())
                throw new ConsistencyError("grid_index_ex_sidecar", primarySection().featureVectors().descriptors().entries().get(((int) 1)).secondaryOffset(), this.gridIndexExSidecar.baseOff());
            this.gridIndexExSidecar._write_Seq(this._io);
            this._io.seek(_pos);
        }
    }
    private LocaleSpatialPayload localeSpatial;
    private boolean _shouldWriteLocaleSpatial = false;
    private boolean _enabledLocaleSpatial = true;

    /**
     * GridIndexEx primary payload for PI files (8-byte header + 33-byte spatial records).
     */
    public LocaleSpatialPayload localeSpatial() {
        if (_shouldWriteLocaleSpatial)
            _writeLocaleSpatial();
        if (this.localeSpatial != null)
            return this.localeSpatial;
        if (!_enabledLocaleSpatial)
            return null;
        if ( ((featureKind().equals("PI")) && (primarySection().featureVectors().attributeCount() >= 2)) ) {
            long _pos = this._io.pos();
            this._io.seek(primarySection().featureVectors().descriptors().entries().get(((int) 1)).primaryOffset());
            this.localeSpatial = new LocaleSpatialPayload(this._io, this, _root);
            this.localeSpatial._read();
            this._io.seek(_pos);
        }
        return this.localeSpatial;
    }
    public void setLocaleSpatial(LocaleSpatialPayload _v) { _dirty = true; localeSpatial = _v; }
    public void setLocaleSpatial_Enabled(boolean _v) { _dirty = true; _enabledLocaleSpatial = _v; }

    private void _writeLocaleSpatial() {
        _shouldWriteLocaleSpatial = false;
        if ( ((featureKind().equals("PI")) && (primarySection().featureVectors().attributeCount() >= 2)) ) {
            long _pos = this._io.pos();
            this._io.seek(primarySection().featureVectors().descriptors().entries().get(((int) 1)).primaryOffset());
            if (!Objects.equals(this.localeSpatial._root(), _root()))
                throw new ConsistencyError("locale_spatial", _root(), this.localeSpatial._root());
            if (!Objects.equals(this.localeSpatial._parent(), this))
                throw new ConsistencyError("locale_spatial", this, this.localeSpatial._parent());
            this.localeSpatial._write_Seq(this._io);
            this._io.seek(_pos);
        }
    }
    private SectionRoot primarySection;
    private boolean _shouldWritePrimarySection = false;
    private boolean _enabledPrimarySection = true;
    public SectionRoot primarySection() {
        if (_shouldWritePrimarySection)
            _writePrimarySection();
        if (this.primarySection != null)
            return this.primarySection;
        if (!_enabledPrimarySection)
            return null;
        if (featureTable().entryCount() > 0) {
            long _pos = this._io.pos();
            this._io.seek(featureTable().entries().get(((int) 0)).sectionOffset());
            this.primarySection = new SectionRoot(this._io, this, _root);
            this.primarySection._read();
            this._io.seek(_pos);
        }
        return this.primarySection;
    }
    public void setPrimarySection(SectionRoot _v) { _dirty = true; primarySection = _v; }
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
    private List<Long> headerUnknownWords;
    private long headerSizeMinus4;
    private long featureTableOffset;
    private long footerOffset;
    private int reservedZero;
    private TmdbContainer _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Signature 0xFE followed by ASCII "DMT".
     */
    public byte[] magic() { return magic; }
    public void setMagic(byte[] _v) { _dirty = true; magic = _v; }

    /**
     * FixedFields[0..2]; read into DATABASE+0x18..0x24 by 0x1052b470 (0x1052b4e0) and unread on all traced paths. Stock [0x01000000, 0x01000000, 0] across all 724 files on A4/A12/F11/K8 (first two words match packed 0x01000000 version from 0x10611214).
     */
    public List<Long> headerUnknownWords() { return headerUnknownWords; }
    public void setHeaderUnknownWords(List<Long> _v) { _dirty = true; headerUnknownWords = _v; }

    /**
     * FixedConstants[0] (DATABASE+0x24); stock 28 (0x1c) across all 724 files, matching the 28-byte initial header read length (mov r2,
     */
    public long headerSizeMinus4() { return headerSizeMinus4; }
    public void setHeaderSizeMinus4(long _v) { _dirty = true; headerSizeMinus4 = _v; }

    /**
     * Absolute offset of the outer feature table (stock 30).
     */
    public long featureTableOffset() { return featureTableOffset; }
    public void setFeatureTableOffset(long _v) { _dirty = true; featureTableOffset = _v; }

    /**
     * Absolute offset of the 16-byte raw MD5 footer over [0, footer_offset); equals EOF - 16.
     */
    public long footerOffset() { return footerOffset; }
    public void setFooterOffset(long _v) { _dirty = true; footerOffset = _v; }

    /**
     * Stock value 0 across all 724 files on A4/A12/F11/K8; skipped between [0, 28) header read and feature_table_offset (30) read at 0x1052b268.
     */
    public int reservedZero() { return reservedZero; }
    public void setReservedZero(int _v) { _dirty = true; reservedZero = _v; }
    public TmdbContainer _root() { return _root; }
    public void set_root(TmdbContainer _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
