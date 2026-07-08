// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.Arrays;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Dynamic-speed SC spatial database in Data/traffic_data/ (compiler-na.tmdb,
 * compiler-na1.tmdb, compiler-eu.tmdb, compiler-eu1.tmdb, compiler-anz.tmdb,
 * compiler-anz1.tmdb).
 * Covers the 52-byte TMDB envelope, feature prologue (Record A, Record B,
 * attribute bitmap, 44-byte section table, 32-byte name table), lazy bulk SC
 * records (points, mappings, leading & compact edge references), two-level
 * trailing spatial directory, bit-packed secondary index rows, and 16-byte
 * MD5 footer.
 * Verified against NavMapPluginMyGlobal.dll (0x1052b470, 0x10539b54,
 * 0x1055025c, 0x105fef20) and A4, A12, F11, K8 donor cards.
 */
public class TrafficSc extends KaitaiStruct.ReadWrite {
    public static TrafficSc fromFile(String fileName) throws IOException {
        return new TrafficSc(new ByteBufferKaitaiStream(fileName));
    }
    public TrafficSc() {
        this(null, null, null);
    }

    public TrafficSc(KaitaiStream _io) {
        this(_io, null, null);
    }

    public TrafficSc(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public TrafficSc(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, TrafficSc _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.magic = this._io.readBytes(4);
        if (!(Arrays.equals(this.magic, new byte[] { -2, 68, 77, 84 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { -2, 68, 77, 84 }, this.magic, this._io, "/seq/0");
        }
        this.formatVersion = this._io.readU4le();
        this.secondaryVersion = this._io.readU4le();
        this.reserved12 = this._io.readU4le();
        this.fixedConst1c = this._io.readU4le();
        this.featureTableOffset = this._io.readU4le();
        this.footerOffset = this._io.readU4le();
        this.reserved28 = this._io.readU2le();
        _dirty = false;
    }

    public void _fetchInstances() {
        featureTable();
        if (this.featureTable != null) {
            this.featureTable._fetchInstances();
        }
        footer();
        if (this.footer != null) {
            this.footer._fetchInstances();
        }
        sectionA();
        if (this.sectionA != null) {
            this.sectionA._fetchInstances();
        }
        trailing();
        if (this.trailing != null) {
            this.trailing._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteFeatureTable = _enabledFeatureTable;
        _shouldWriteFooter = _enabledFooter;
        _shouldWriteSectionA = _enabledSectionA;
        _shouldWriteTrailing = _enabledTrailing;
        this._io.writeBytes(this.magic);
        this._io.writeU4le(this.formatVersion);
        this._io.writeU4le(this.secondaryVersion);
        this._io.writeU4le(this.reserved12);
        this._io.writeU4le(this.fixedConst1c);
        this._io.writeU4le(this.featureTableOffset);
        this._io.writeU4le(this.footerOffset);
        this._io.writeU2le(this.reserved28);
    }

    public void _check() {
        if (this.magic.length != 4)
            throw new ConsistencyError("magic", 4, this.magic.length);
        if (!(Arrays.equals(this.magic, new byte[] { -2, 68, 77, 84 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { -2, 68, 77, 84 }, this.magic, null, "/seq/0");
        }
        if (_enabledFeatureTable) {
            if (!Objects.equals(this.featureTable._root(), _root()))
                throw new ConsistencyError("feature_table", _root(), this.featureTable._root());
            if (!Objects.equals(this.featureTable._parent(), this))
                throw new ConsistencyError("feature_table", this, this.featureTable._parent());
        }
        if (_enabledFooter) {
            if (!Objects.equals(this.footer._root(), _root()))
                throw new ConsistencyError("footer", _root(), this.footer._root());
            if (!Objects.equals(this.footer._parent(), this))
                throw new ConsistencyError("footer", this, this.footer._parent());
        }
        if (_enabledSectionA) {
            if (!Objects.equals(this.sectionA._root(), _root()))
                throw new ConsistencyError("section_a", _root(), this.sectionA._root());
            if (!Objects.equals(this.sectionA._parent(), this))
                throw new ConsistencyError("section_a", this, this.sectionA._parent());
        }
        if (_enabledTrailing) {
            if (!Objects.equals(this.trailing._root(), _root()))
                throw new ConsistencyError("trailing", _root(), this.trailing._root());
            if (!Objects.equals(this.trailing._parent(), this))
                throw new ConsistencyError("trailing", this, this.trailing._parent());
        }
        _dirty = false;
    }
    public static class BitmapDictionary extends KaitaiStruct.ReadWrite {
        public BitmapDictionary(int attrCount) {
            this(null, null, null, attrCount);
        }

        public BitmapDictionary(KaitaiStream _io, int attrCount) {
            this(_io, null, null, attrCount);
        }

        public BitmapDictionary(KaitaiStream _io, TrafficSc.FeaturePrologue _parent, int attrCount) {
            this(_io, _parent, null, attrCount);
        }

        public BitmapDictionary(KaitaiStream _io, TrafficSc.FeaturePrologue _parent, TrafficSc _root, int attrCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.attrCount = attrCount;
        }
        public void _read() {
            this.rowCount = this._io.readU4le();
            this.rowWidthByte = this._io.readU1();
            this.rows = new ArrayList<byte[]>();
            for (int i = 0; i < rowCount(); i++) {
                this.rows.add(this._io.readBytes(rowByteWidth()));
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
            this._io.writeU1(this.rowWidthByte);
            for (int i = 0; i < this.rows.size(); i++) {
                this._io.writeBytes(this.rows.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.rows.size() != rowCount())
                throw new ConsistencyError("rows", rowCount(), this.rows.size());
            for (int i = 0; i < this.rows.size(); i++) {
                if (this.rows.get(((Number) (i)).intValue()).length != rowByteWidth())
                    throw new ConsistencyError("rows", rowByteWidth(), this.rows.get(((Number) (i)).intValue()).length);
            }
            _dirty = false;
        }
        private Integer rowByteWidth;
        public Integer rowByteWidth() {
            if (this.rowByteWidth != null)
                return this.rowByteWidth;
            this.rowByteWidth = ((Number) ((((Number) (attrCount())).intValue() + 7) / 8)).intValue();
            return this.rowByteWidth;
        }
        public void _invalidateRowByteWidth() { this.rowByteWidth = null; }
        private Byte selectorByteWidth;
        public Byte selectorByteWidth() {
            if (this.selectorByteWidth != null)
                return this.selectorByteWidth;
            this.selectorByteWidth = ((Number) ((rowCount() <= 255 ? 1 : (rowCount() <= 65535 ? 2 : 4)))).byteValue();
            return this.selectorByteWidth;
        }
        public void _invalidateSelectorByteWidth() { this.selectorByteWidth = null; }
        private long rowCount;
        private int rowWidthByte;
        private List<byte[]> rows;
        private int attrCount;
        private TrafficSc _root;
        private TrafficSc.FeaturePrologue _parent;

        /**
         * Number of presence bitmap rows (stock 1).
         */
        public long rowCount() { return rowCount; }
        public void setRowCount(long _v) { _dirty = true; rowCount = _v; }

        /**
         * Stored row width byte (stock 1; engine computes ceil(attr_count / 8)).
         */
        public int rowWidthByte() { return rowWidthByte; }
        public void setRowWidthByte(int _v) { _dirty = true; rowWidthByte = _v; }
        public List<byte[]> rows() { return rows; }
        public void setRows(List<byte[]> _v) { _dirty = true; rows = _v; }
        public int attrCount() { return attrCount; }
        public void setAttrCount(int _v) { _dirty = true; attrCount = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.FeaturePrologue _parent() { return _parent; }
        public void set_parent(TrafficSc.FeaturePrologue _v) { _dirty = true; _parent = _v; }
    }
    public static class FeatureDirectory extends KaitaiStruct.ReadWrite {
        public static FeatureDirectory fromFile(String fileName) throws IOException {
            return new FeatureDirectory(new ByteBufferKaitaiStream(fileName));
        }
        public FeatureDirectory() {
            this(null, null, null);
        }

        public FeatureDirectory(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FeatureDirectory(KaitaiStream _io, TrafficSc _parent) {
            this(_io, _parent, null);
        }

        public FeatureDirectory(KaitaiStream _io, TrafficSc _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = this._io.readU2le();
            this.entries = new ArrayList<FeatureEntry>();
            for (int i = 0; i < count(); i++) {
                FeatureEntry _t_entries = new FeatureEntry(this._io, this, _root);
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
            this._io.writeU2le(this.count);
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.entries.size() != count())
                throw new ConsistencyError("entries", count(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int count;
        private List<FeatureEntry> entries;
        private TrafficSc _root;
        private TrafficSc _parent;
        public int count() { return count; }
        public void setCount(int _v) { _dirty = true; count = _v; }
        public List<FeatureEntry> entries() { return entries; }
        public void setEntries(List<FeatureEntry> _v) { _dirty = true; entries = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc _parent() { return _parent; }
        public void set_parent(TrafficSc _v) { _dirty = true; _parent = _v; }
    }
    public static class FeatureEntry extends KaitaiStruct.ReadWrite {
        public static FeatureEntry fromFile(String fileName) throws IOException {
            return new FeatureEntry(new ByteBufferKaitaiStream(fileName));
        }
        public FeatureEntry() {
            this(null, null, null);
        }

        public FeatureEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FeatureEntry(KaitaiStream _io, TrafficSc.FeatureDirectory _parent) {
            this(_io, _parent, null);
        }

        public FeatureEntry(KaitaiStream _io, TrafficSc.FeatureDirectory _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.name = new String(KaitaiStream.bytesTerminate(this._io.readBytes(16), (byte) 0, false), StandardCharsets.US_ASCII);
            this.sectionPtr = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.name).getBytes(Charset.forName("ASCII")), 16, (byte) 0, (byte) 0);
            this._io.writeU4le(this.sectionPtr);
        }

        public void _check() {
            if ((this.name).getBytes(Charset.forName("ASCII")).length > 16)
                throw new ConsistencyError("name", 16, (this.name).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("name", -1, KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String name;
        private long sectionPtr;
        private TrafficSc _root;
        private TrafficSc.FeatureDirectory _parent;

        /**
         * Feature name (stock 'SC').
         */
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }

        /**
         * Absolute offset to section record A (stock 52).
         */
        public long sectionPtr() { return sectionPtr; }
        public void setSectionPtr(long _v) { _dirty = true; sectionPtr = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.FeatureDirectory _parent() { return _parent; }
        public void set_parent(TrafficSc.FeatureDirectory _v) { _dirty = true; _parent = _v; }
    }
    public static class FeaturePrologue extends KaitaiStruct.ReadWrite {
        public static FeaturePrologue fromFile(String fileName) throws IOException {
            return new FeaturePrologue(new ByteBufferKaitaiStream(fileName));
        }
        public FeaturePrologue() {
            this(null, null, null);
        }

        public FeaturePrologue(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FeaturePrologue(KaitaiStream _io, TrafficSc.RecordA _parent) {
            this(_io, _parent, null);
        }

        public FeaturePrologue(KaitaiStream _io, TrafficSc.RecordA _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.attrCount = this._io.readU1();
            this.bitmapDictOffset = this._io.readU4le();
            this.sectionTableOffsetM1 = this._io.readU4le();
            this.nameTableOffsetM1 = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            bitmapDict();
            if (this.bitmapDict != null) {
                this.bitmapDict._fetchInstances();
            }
            nameCountPrefix();
            if (this.nameCountPrefix != null) {
            }
            names();
            if (this.names != null) {
                for (int i = 0; i < this.names.size(); i++) {
                }
            }
            sectionCountPrefix();
            if (this.sectionCountPrefix != null) {
            }
            sections();
            if (this.sections != null) {
                for (int i = 0; i < this.sections.size(); i++) {
                    this.sections.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteBitmapDict = _enabledBitmapDict;
            _shouldWriteNameCountPrefix = _enabledNameCountPrefix;
            _shouldWriteNames = _enabledNames;
            _shouldWriteSectionCountPrefix = _enabledSectionCountPrefix;
            _shouldWriteSections = _enabledSections;
            this._io.writeU1(this.attrCount);
            this._io.writeU4le(this.bitmapDictOffset);
            this._io.writeU4le(this.sectionTableOffsetM1);
            this._io.writeU4le(this.nameTableOffsetM1);
        }

        public void _check() {
            if (_enabledBitmapDict) {
                if (!Objects.equals(this.bitmapDict._root(), _root()))
                    throw new ConsistencyError("bitmap_dict", _root(), this.bitmapDict._root());
                if (!Objects.equals(this.bitmapDict._parent(), this))
                    throw new ConsistencyError("bitmap_dict", this, this.bitmapDict._parent());
                if (this.bitmapDict.attrCount() != attrCount())
                    throw new ConsistencyError("bitmap_dict", attrCount(), this.bitmapDict.attrCount());
            }
            if (_enabledNameCountPrefix) {
            }
            if (_enabledNames) {
                if (this.names.size() != attrCount())
                    throw new ConsistencyError("names", attrCount(), this.names.size());
                for (int i = 0; i < this.names.size(); i++) {
                    if ((this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length > 32)
                        throw new ConsistencyError("names", 32, (this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length);
                    if (KaitaiStream.byteArrayIndexOf((this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                        throw new ConsistencyError("names", -1, KaitaiStream.byteArrayIndexOf((this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)));
                }
            }
            if (_enabledSectionCountPrefix) {
            }
            if (_enabledSections) {
                if (this.sections.size() != attrCount())
                    throw new ConsistencyError("sections", attrCount(), this.sections.size());
                for (int i = 0; i < this.sections.size(); i++) {
                    if (!Objects.equals(this.sections.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("sections", _root(), this.sections.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.sections.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("sections", this, this.sections.get(((Number) (i)).intValue())._parent());
                }
            }
            _dirty = false;
        }
        private BitmapDictionary bitmapDict;
        private boolean _shouldWriteBitmapDict = false;
        private boolean _enabledBitmapDict = true;
        public BitmapDictionary bitmapDict() {
            if (_shouldWriteBitmapDict)
                _writeBitmapDict();
            if (this.bitmapDict != null)
                return this.bitmapDict;
            if (!_enabledBitmapDict)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(bitmapDictOffset());
            this.bitmapDict = new BitmapDictionary(io, this, _root, attrCount());
            this.bitmapDict._read();
            io.seek(_pos);
            return this.bitmapDict;
        }
        public void setBitmapDict(BitmapDictionary _v) { _dirty = true; bitmapDict = _v; }
        public void setBitmapDict_Enabled(boolean _v) { _dirty = true; _enabledBitmapDict = _v; }

        private void _writeBitmapDict() {
            _shouldWriteBitmapDict = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(bitmapDictOffset());
            this.bitmapDict._write_Seq(io);
            io.seek(_pos);
        }
        private Integer bulkStart;

        /**
         * File offset where bulk SC records begin (stock 249).
         */
        public Integer bulkStart() {
            if (this.bulkStart != null)
                return this.bulkStart;
            this.bulkStart = ((Number) ((((Number) (nameTableOffsetM1())).longValue() + ((long) 1)) + ((Number) (attrCount())).longValue() * ((long) 32))).intValue();
            return this.bulkStart;
        }
        public void _invalidateBulkStart() { this.bulkStart = null; }
        private Integer nameCountPrefix;
        private boolean _shouldWriteNameCountPrefix = false;
        private boolean _enabledNameCountPrefix = true;
        public Integer nameCountPrefix() {
            if (_shouldWriteNameCountPrefix)
                _writeNameCountPrefix();
            if (this.nameCountPrefix != null)
                return this.nameCountPrefix;
            if (!_enabledNameCountPrefix)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(nameTableOffsetM1());
            this.nameCountPrefix = io.readU1();
            io.seek(_pos);
            return this.nameCountPrefix;
        }
        public void setNameCountPrefix(int _v) { _dirty = true; nameCountPrefix = _v; }
        public void setNameCountPrefix_Enabled(boolean _v) { _dirty = true; _enabledNameCountPrefix = _v; }

        private void _writeNameCountPrefix() {
            _shouldWriteNameCountPrefix = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(nameTableOffsetM1());
            io.writeU1(this.nameCountPrefix);
            io.seek(_pos);
        }
        private List<String> names;
        private boolean _shouldWriteNames = false;
        private boolean _enabledNames = true;
        public List<String> names() {
            if (_shouldWriteNames)
                _writeNames();
            if (this.names != null)
                return this.names;
            if (!_enabledNames)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(nameTableOffsetM1() + 1);
            this.names = new ArrayList<String>();
            for (int i = 0; i < attrCount(); i++) {
                this.names.add(new String(KaitaiStream.bytesTerminate(io.readBytes(32), (byte) 0, false), StandardCharsets.US_ASCII));
            }
            io.seek(_pos);
            return this.names;
        }
        public void setNames(List<String> _v) { _dirty = true; names = _v; }
        public void setNames_Enabled(boolean _v) { _dirty = true; _enabledNames = _v; }

        private void _writeNames() {
            _shouldWriteNames = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(nameTableOffsetM1() + 1);
            for (int i = 0; i < this.names.size(); i++) {
                io.writeBytesLimit((this.names.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), 32, (byte) 0, (byte) 0);
            }
            io.seek(_pos);
        }
        private Integer sectionCountPrefix;
        private boolean _shouldWriteSectionCountPrefix = false;
        private boolean _enabledSectionCountPrefix = true;
        public Integer sectionCountPrefix() {
            if (_shouldWriteSectionCountPrefix)
                _writeSectionCountPrefix();
            if (this.sectionCountPrefix != null)
                return this.sectionCountPrefix;
            if (!_enabledSectionCountPrefix)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(sectionTableOffsetM1());
            this.sectionCountPrefix = io.readU1();
            io.seek(_pos);
            return this.sectionCountPrefix;
        }
        public void setSectionCountPrefix(int _v) { _dirty = true; sectionCountPrefix = _v; }
        public void setSectionCountPrefix_Enabled(boolean _v) { _dirty = true; _enabledSectionCountPrefix = _v; }

        private void _writeSectionCountPrefix() {
            _shouldWriteSectionCountPrefix = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(sectionTableOffsetM1());
            io.writeU1(this.sectionCountPrefix);
            io.seek(_pos);
        }
        private List<SectionEntry> sections;
        private boolean _shouldWriteSections = false;
        private boolean _enabledSections = true;
        public List<SectionEntry> sections() {
            if (_shouldWriteSections)
                _writeSections();
            if (this.sections != null)
                return this.sections;
            if (!_enabledSections)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(sectionTableOffsetM1() + 1);
            this.sections = new ArrayList<SectionEntry>();
            for (int i = 0; i < attrCount(); i++) {
                SectionEntry _t_sections = new SectionEntry(io, this, _root);
                try {
                    _t_sections._read();
                } finally {
                    this.sections.add(_t_sections);
                }
            }
            io.seek(_pos);
            return this.sections;
        }
        public void setSections(List<SectionEntry> _v) { _dirty = true; sections = _v; }
        public void setSections_Enabled(boolean _v) { _dirty = true; _enabledSections = _v; }

        private void _writeSections() {
            _shouldWriteSections = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(sectionTableOffsetM1() + 1);
            for (int i = 0; i < this.sections.size(); i++) {
                this.sections.get(((Number) (i)).intValue())._write_Seq(io);
            }
            io.seek(_pos);
        }
        private int attrCount;
        private long bitmapDictOffset;
        private long sectionTableOffsetM1;
        private long nameTableOffsetM1;
        private TrafficSc _root;
        private TrafficSc.RecordA _parent;

        /**
         * Attribute descriptor count (stock 2).
         */
        public int attrCount() { return attrCount; }
        public void setAttrCount(int _v) { _dirty = true; attrCount = _v; }

        /**
         * Absolute offset of attribute presence bitmap dictionary (stock 89).
         */
        public long bitmapDictOffset() { return bitmapDictOffset; }
        public void setBitmapDictOffset(long _v) { _dirty = true; bitmapDictOffset = _v; }

        /**
         * Offset one byte before the 44-byte section table (stock 95).
         */
        public long sectionTableOffsetM1() { return sectionTableOffsetM1; }
        public void setSectionTableOffsetM1(long _v) { _dirty = true; sectionTableOffsetM1 = _v; }

        /**
         * Offset one byte before the 32-byte name table (stock 184).
         */
        public long nameTableOffsetM1() { return nameTableOffsetM1; }
        public void setNameTableOffsetM1(long _v) { _dirty = true; nameTableOffsetM1 = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.RecordA _parent() { return _parent; }
        public void set_parent(TrafficSc.RecordA _v) { _dirty = true; _parent = _v; }
    }
    public static class Md5Footer extends KaitaiStruct.ReadWrite {
        public static Md5Footer fromFile(String fileName) throws IOException {
            return new Md5Footer(new ByteBufferKaitaiStream(fileName));
        }
        public Md5Footer() {
            this(null, null, null);
        }

        public Md5Footer(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Md5Footer(KaitaiStream _io, TrafficSc _parent) {
            this(_io, _parent, null);
        }

        public Md5Footer(KaitaiStream _io, TrafficSc _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.digest = this._io.readBytes(16);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes(this.digest);
        }

        public void _check() {
            if (this.digest.length != 16)
                throw new ConsistencyError("digest", 16, this.digest.length);
            _dirty = false;
        }
        private byte[] digest;
        private TrafficSc _root;
        private TrafficSc _parent;

        /**
         * Raw MD5 digest over file bytes [0, footer_offset).
         */
        public byte[] digest() { return digest; }
        public void setDigest(byte[] _v) { _dirty = true; digest = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc _parent() { return _parent; }
        public void set_parent(TrafficSc _v) { _dirty = true; _parent = _v; }
    }
    public static class PrimaryDirEntry extends KaitaiStruct.ReadWrite {
        public PrimaryDirEntry(int idx) {
            this(null, null, null, idx);
        }

        public PrimaryDirEntry(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public PrimaryDirEntry(KaitaiStream _io, TrafficSc.TrailingRegion _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public PrimaryDirEntry(KaitaiStream _io, TrafficSc.TrailingRegion _parent, TrafficSc _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            this.spatialKey = this._io.readU4le();
            this.secondaryRowOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            secondaryRow();
            if (this.secondaryRow != null) {
                this.secondaryRow._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSecondaryRow = _enabledSecondaryRow;
            this._io.writeU4le(this.spatialKey);
            this._io.writeU4le(this.secondaryRowOffset);
        }

        public void _check() {
            if (_enabledSecondaryRow) {
                if (!Objects.equals(this.secondaryRow._root(), _root()))
                    throw new ConsistencyError("secondary_row", _root(), this.secondaryRow._root());
                if (!Objects.equals(this.secondaryRow._parent(), this))
                    throw new ConsistencyError("secondary_row", this, this.secondaryRow._parent());
            }
            _dirty = false;
        }
        private Long nextRowOffset;
        public Long nextRowOffset() {
            if (this.nextRowOffset != null)
                return this.nextRowOffset;
            this.nextRowOffset = ((Number) ((idx() + 1 < ((Number) (_parent().header2().primaryDirCount())).intValue() ? _parent().primaryDir().get(((Number) (idx() + 1)).intValue()).secondaryRowOffset() : _root().footerOffset()))).longValue();
            return this.nextRowOffset;
        }
        public void _invalidateNextRowOffset() { this.nextRowOffset = null; }
        private SecondaryIndexRow secondaryRow;
        private boolean _shouldWriteSecondaryRow = false;
        private boolean _enabledSecondaryRow = true;
        public SecondaryIndexRow secondaryRow() {
            if (_shouldWriteSecondaryRow)
                _writeSecondaryRow();
            if (this.secondaryRow != null)
                return this.secondaryRow;
            if (!_enabledSecondaryRow)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(secondaryRowOffset());
            this._raw_secondaryRow = io.readBytes(nextRowOffset() - secondaryRowOffset());
            KaitaiStream _io__raw_secondaryRow = new ByteBufferKaitaiStream(this._raw_secondaryRow);
            this.secondaryRow = new SecondaryIndexRow(_io__raw_secondaryRow, this, _root);
            this.secondaryRow._read();
            io.seek(_pos);
            return this.secondaryRow;
        }
        public void setSecondaryRow(SecondaryIndexRow _v) { _dirty = true; secondaryRow = _v; }
        public void setSecondaryRow_Enabled(boolean _v) { _dirty = true; _enabledSecondaryRow = _v; }

        private void _writeSecondaryRow() {
            _shouldWriteSecondaryRow = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(secondaryRowOffset());
            final KaitaiStream _io__raw_secondaryRow = new ByteBufferKaitaiStream(nextRowOffset() - secondaryRowOffset());
            io.addChildStream(_io__raw_secondaryRow);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (nextRowOffset() - secondaryRowOffset()));
                final PrimaryDirEntry _this = this;
                _io__raw_secondaryRow.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_secondaryRow = _io__raw_secondaryRow.toByteArray();
                        if (_this._raw_secondaryRow.length != nextRowOffset() - secondaryRowOffset())
                            throw new ConsistencyError("raw(secondary_row)", nextRowOffset() - secondaryRowOffset(), _this._raw_secondaryRow.length);
                        parent.writeBytes(_this._raw_secondaryRow);
                    }
                });
            }
            this.secondaryRow._write_Seq(_io__raw_secondaryRow);
            io.seek(_pos);
        }
        private long spatialKey;
        private long secondaryRowOffset;
        private int idx;
        private TrafficSc _root;
        private TrafficSc.TrailingRegion _parent;
        private byte[] _raw_secondaryRow;

        /**
         * First Hilbert spatial key in this band.
         */
        public long spatialKey() { return spatialKey; }
        public void setSpatialKey(long _v) { _dirty = true; spatialKey = _v; }

        /**
         * Absolute offset of this band's secondary index row.
         */
        public long secondaryRowOffset() { return secondaryRowOffset; }
        public void setSecondaryRowOffset(long _v) { _dirty = true; secondaryRowOffset = _v; }
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.TrailingRegion _parent() { return _parent; }
        public void set_parent(TrafficSc.TrailingRegion _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_secondaryRow() { return _raw_secondaryRow; }
        public void set_raw_SecondaryRow(byte[] _v) { _dirty = true; _raw_secondaryRow = _v; }
    }
    public static class RecordA extends KaitaiStruct.ReadWrite {
        public static RecordA fromFile(String fileName) throws IOException {
            return new RecordA(new ByteBufferKaitaiStream(fileName));
        }
        public RecordA() {
            this(null, null, null);
        }

        public RecordA(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RecordA(KaitaiStream _io, TrafficSc _parent) {
            this(_io, _parent, null);
        }

        public RecordA(KaitaiStream _io, TrafficSc _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.boundsWest = this._io.readS4le();
            this.boundsSouth = this._io.readS4le();
            this.boundsEast = this._io.readS4le();
            this.boundsNorth = this._io.readS4le();
            this.recordBOffset = this._io.readU4le();
            this.trailingOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            prologue();
            if (this.prologue != null) {
                this.prologue._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWritePrologue = _enabledPrologue;
            this._io.writeS4le(this.boundsWest);
            this._io.writeS4le(this.boundsSouth);
            this._io.writeS4le(this.boundsEast);
            this._io.writeS4le(this.boundsNorth);
            this._io.writeU4le(this.recordBOffset);
            this._io.writeU4le(this.trailingOffset);
        }

        public void _check() {
            if (_enabledPrologue) {
                if (!Objects.equals(this.prologue._root(), _root()))
                    throw new ConsistencyError("prologue", _root(), this.prologue._root());
                if (!Objects.equals(this.prologue._parent(), this))
                    throw new ConsistencyError("prologue", this, this.prologue._parent());
            }
            _dirty = false;
        }
        private FeaturePrologue prologue;
        private boolean _shouldWritePrologue = false;
        private boolean _enabledPrologue = true;
        public FeaturePrologue prologue() {
            if (_shouldWritePrologue)
                _writePrologue();
            if (this.prologue != null)
                return this.prologue;
            if (!_enabledPrologue)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(recordBOffset());
            this.prologue = new FeaturePrologue(io, this, _root);
            this.prologue._read();
            io.seek(_pos);
            return this.prologue;
        }
        public void setPrologue(FeaturePrologue _v) { _dirty = true; prologue = _v; }
        public void setPrologue_Enabled(boolean _v) { _dirty = true; _enabledPrologue = _v; }

        private void _writePrologue() {
            _shouldWritePrologue = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(recordBOffset());
            this.prologue._write_Seq(io);
            io.seek(_pos);
        }
        private int boundsWest;
        private int boundsSouth;
        private int boundsEast;
        private int boundsNorth;
        private long recordBOffset;
        private long trailingOffset;
        private TrafficSc _root;
        private TrafficSc _parent;

        /**
         * Minimum longitude of all bulk SC points in microdegrees.
         */
        public int boundsWest() { return boundsWest; }
        public void setBoundsWest(int _v) { _dirty = true; boundsWest = _v; }

        /**
         * Minimum latitude of all bulk SC points in microdegrees.
         */
        public int boundsSouth() { return boundsSouth; }
        public void setBoundsSouth(int _v) { _dirty = true; boundsSouth = _v; }

        /**
         * Maximum longitude of all bulk SC points in microdegrees.
         */
        public int boundsEast() { return boundsEast; }
        public void setBoundsEast(int _v) { _dirty = true; boundsEast = _v; }

        /**
         * Maximum latitude of all bulk SC points in microdegrees.
         */
        public int boundsNorth() { return boundsNorth; }
        public void setBoundsNorth(int _v) { _dirty = true; boundsNorth = _v; }

        /**
         * Absolute offset to feature prologue record B (stock 76).
         */
        public long recordBOffset() { return recordBOffset; }
        public void setRecordBOffset(long _v) { _dirty = true; recordBOffset = _v; }

        /**
         * Absolute offset T of trailing spatial index and exclusive end of bulk SC stream.
         */
        public long trailingOffset() { return trailingOffset; }
        public void setTrailingOffset(long _v) { _dirty = true; trailingOffset = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc _parent() { return _parent; }
        public void set_parent(TrafficSc _v) { _dirty = true; _parent = _v; }
    }
    public static class ScCompactEdge extends KaitaiStruct.ReadWrite {
        public static ScCompactEdge fromFile(String fileName) throws IOException {
            return new ScCompactEdge(new ByteBufferKaitaiStream(fileName));
        }
        public ScCompactEdge() {
            this(null, null, null);
        }

        public ScCompactEdge(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ScCompactEdge(KaitaiStream _io, TrafficSc.ScGroup _parent) {
            this(_io, _parent, null);
        }

        public ScCompactEdge(KaitaiStream _io, TrafficSc.ScGroup _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.raw = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.raw);
        }

        public void _check() {
            _dirty = false;
        }
        private Boolean direction;
        public Boolean direction() {
            if (this.direction != null)
                return this.direction;
            this.direction = (raw() & 16384) != 0;
            return this.direction;
        }
        public void _invalidateDirection() { this.direction = null; }
        private Integer duration;
        public Integer duration() {
            if (this.duration != null)
                return this.duration;
            this.duration = ((Number) (raw() >> 17 & 32767)).intValue();
            return this.duration;
        }
        public void _invalidateDuration() { this.duration = null; }
        private Integer edgeSlot;
        public Integer edgeSlot() {
            if (this.edgeSlot != null)
                return this.edgeSlot;
            this.edgeSlot = ((Number) (raw() & 2047)).intValue();
            return this.edgeSlot;
        }
        public void _invalidateEdgeSlot() { this.edgeSlot = null; }
        private Integer extraBits;

        /**
         * Ignored by native compact-edge expander 0x105fbac0 inside 0x105fef20; always 0 across sampled stock corpora on A4/A12/F11/K8.
         */
        public Integer extraBits() {
            if (this.extraBits != null)
                return this.extraBits;
            this.extraBits = ((Number) (raw() >> 11 & 7)).intValue();
            return this.extraBits;
        }
        public void _invalidateExtraBits() { this.extraBits = null; }
        private Boolean includeBuckets;
        public Boolean includeBuckets() {
            if (this.includeBuckets != null)
                return this.includeBuckets;
            this.includeBuckets = (raw() & 65536) != 0;
            return this.includeBuckets;
        }
        public void _invalidateIncludeBuckets() { this.includeBuckets = null; }
        private Boolean includeScalar;
        public Boolean includeScalar() {
            if (this.includeScalar != null)
                return this.includeScalar;
            this.includeScalar = (raw() & 32768) != 0;
            return this.includeScalar;
        }
        public void _invalidateIncludeScalar() { this.includeScalar = null; }
        private long raw;
        private TrafficSc _root;
        private TrafficSc.ScGroup _parent;
        public long raw() { return raw; }
        public void setRaw(long _v) { _dirty = true; raw = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.ScGroup _parent() { return _parent; }
        public void set_parent(TrafficSc.ScGroup _v) { _dirty = true; _parent = _v; }
    }
    public static class ScGroup extends KaitaiStruct.ReadWrite {
        public static ScGroup fromFile(String fileName) throws IOException {
            return new ScGroup(new ByteBufferKaitaiStream(fileName));
        }
        public ScGroup() {
            this(null, null, null);
        }

        public ScGroup(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ScGroup(KaitaiStream _io, TrafficSc.ScMapping _parent) {
            this(_io, _parent, null);
        }

        public ScGroup(KaitaiStream _io, TrafficSc.ScMapping _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.keyWord = this._io.readU4le();
            this.flagsWord = this._io.readU4le();
            this.compactEdges = new ArrayList<ScCompactEdge>();
            for (int i = 0; i < compactCount(); i++) {
                ScCompactEdge _t_compactEdges = new ScCompactEdge(this._io, this, _root);
                try {
                    _t_compactEdges._read();
                } finally {
                    this.compactEdges.add(_t_compactEdges);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.compactEdges.size(); i++) {
                this.compactEdges.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.keyWord);
            this._io.writeU4le(this.flagsWord);
            for (int i = 0; i < this.compactEdges.size(); i++) {
                this.compactEdges.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.compactEdges.size() != compactCount())
                throw new ConsistencyError("compact_edges", compactCount(), this.compactEdges.size());
            for (int i = 0; i < this.compactEdges.size(); i++) {
                if (!Objects.equals(this.compactEdges.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("compact_edges", _root(), this.compactEdges.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.compactEdges.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("compact_edges", this, this.compactEdges.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private Integer compactCount;
        public Integer compactCount() {
            if (this.compactCount != null)
                return this.compactCount;
            this.compactCount = ((Number) (flagsWord() >> 17 & 32767)).intValue();
            return this.compactCount;
        }
        public void _invalidateCompactCount() { this.compactCount = null; }
        private Boolean direction;
        public Boolean direction() {
            if (this.direction != null)
                return this.direction;
            this.direction = keyWord() >> 31 != 0;
            return this.direction;
        }
        public void _invalidateDirection() { this.direction = null; }
        private Integer duration;
        public Integer duration() {
            if (this.duration != null)
                return this.duration;
            this.duration = ((Number) (flagsWord() & 32767)).intValue();
            return this.duration;
        }
        public void _invalidateDuration() { this.duration = null; }
        private Integer edgeSlot;
        public Integer edgeSlot() {
            if (this.edgeSlot != null)
                return this.edgeSlot;
            this.edgeSlot = ((Number) (keyWord() >> 20 & 2047)).intValue();
            return this.edgeSlot;
        }
        public void _invalidateEdgeSlot() { this.edgeSlot = null; }
        private Boolean includeBuckets;
        public Boolean includeBuckets() {
            if (this.includeBuckets != null)
                return this.includeBuckets;
            this.includeBuckets = (flagsWord() & 65536) != 0;
            return this.includeBuckets;
        }
        public void _invalidateIncludeBuckets() { this.includeBuckets = null; }
        private Boolean includeScalar;
        public Boolean includeScalar() {
            if (this.includeScalar != null)
                return this.includeScalar;
            this.includeScalar = (flagsWord() & 32768) != 0;
            return this.includeScalar;
        }
        public void _invalidateIncludeScalar() { this.includeScalar = null; }
        private Integer tileId;
        public Integer tileId() {
            if (this.tileId != null)
                return this.tileId;
            this.tileId = ((Number) (keyWord() & 1048575)).intValue();
            return this.tileId;
        }
        public void _invalidateTileId() { this.tileId = null; }
        private long keyWord;
        private long flagsWord;
        private List<ScCompactEdge> compactEdges;
        private TrafficSc _root;
        private TrafficSc.ScMapping _parent;
        public long keyWord() { return keyWord; }
        public void setKeyWord(long _v) { _dirty = true; keyWord = _v; }
        public long flagsWord() { return flagsWord; }
        public void setFlagsWord(long _v) { _dirty = true; flagsWord = _v; }
        public List<ScCompactEdge> compactEdges() { return compactEdges; }
        public void setCompactEdges(List<ScCompactEdge> _v) { _dirty = true; compactEdges = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.ScMapping _parent() { return _parent; }
        public void set_parent(TrafficSc.ScMapping _v) { _dirty = true; _parent = _v; }
    }
    public static class ScMapping extends KaitaiStruct.ReadWrite {
        public static ScMapping fromFile(String fileName) throws IOException {
            return new ScMapping(new ByteBufferKaitaiStream(fileName));
        }
        public ScMapping() {
            this(null, null, null);
        }

        public ScMapping(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ScMapping(KaitaiStream _io, TrafficSc.ScRecord _parent) {
            this(_io, _parent, null);
        }

        public ScMapping(KaitaiStream _io, TrafficSc.ScRecord _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.word0 = this._io.readU4le();
            this.word1 = this._io.readU4le();
            this.groups = new ArrayList<ScGroup>();
            for (int i = 0; i < groupCount(); i++) {
                ScGroup _t_groups = new ScGroup(this._io, this, _root);
                try {
                    _t_groups._read();
                } finally {
                    this.groups.add(_t_groups);
                }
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
            this._io.writeU4le(this.word0);
            this._io.writeU4le(this.word1);
            for (int i = 0; i < this.groups.size(); i++) {
                this.groups.get(((Number) (i)).intValue())._write_Seq(this._io);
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
            _dirty = false;
        }
        private Integer baseId;
        public Integer baseId() {
            if (this.baseId != null)
                return this.baseId;
            this.baseId = ((Number) (word0() & 1048575)).intValue();
            return this.baseId;
        }
        public void _invalidateBaseId() { this.baseId = null; }
        private Integer code;
        public Integer code() {
            if (this.code != null)
                return this.code;
            this.code = ((Number) (word1() & 65535)).intValue();
            return this.code;
        }
        public void _invalidateCode() { this.code = null; }
        private Integer groupCount;
        public Integer groupCount() {
            if (this.groupCount != null)
                return this.groupCount;
            this.groupCount = ((Number) (word0() >> 20 & 4095)).intValue();
            return this.groupCount;
        }
        public void _invalidateGroupCount() { this.groupCount = null; }
        private Integer totalCompactCount;
        public Integer totalCompactCount() {
            if (this.totalCompactCount != null)
                return this.totalCompactCount;
            this.totalCompactCount = ((Number) (word1() >> 16 & 65535)).intValue();
            return this.totalCompactCount;
        }
        public void _invalidateTotalCompactCount() { this.totalCompactCount = null; }
        private long word0;
        private long word1;
        private List<ScGroup> groups;
        private TrafficSc _root;
        private TrafficSc.ScRecord _parent;
        public long word0() { return word0; }
        public void setWord0(long _v) { _dirty = true; word0 = _v; }
        public long word1() { return word1; }
        public void setWord1(long _v) { _dirty = true; word1 = _v; }
        public List<ScGroup> groups() { return groups; }
        public void setGroups(List<ScGroup> _v) { _dirty = true; groups = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.ScRecord _parent() { return _parent; }
        public void set_parent(TrafficSc.ScRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class ScRecord extends KaitaiStruct.ReadWrite {
        public static ScRecord fromFile(String fileName) throws IOException {
            return new ScRecord(new ByteBufferKaitaiStream(fileName));
        }
        public ScRecord() {
            this(null, null, null);
        }

        public ScRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ScRecord(KaitaiStream _io, TrafficSc.ScRecordSpan _parent) {
            this(_io, _parent, null);
        }

        public ScRecord(KaitaiStream _io, TrafficSc.ScRecordSpan _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.marker = this._io.readU1();
            this.longitude = this._io.readS4le();
            this.latitude = this._io.readS4le();
            this.mappingCount = this._io.readU4le();
            this.mappings = new ArrayList<ScMapping>();
            for (int i = 0; i < mappingCount(); i++) {
                ScMapping _t_mappings = new ScMapping(this._io, this, _root);
                try {
                    _t_mappings._read();
                } finally {
                    this.mappings.add(_t_mappings);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.mappings.size(); i++) {
                this.mappings.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.marker);
            this._io.writeS4le(this.longitude);
            this._io.writeS4le(this.latitude);
            this._io.writeU4le(this.mappingCount);
            for (int i = 0; i < this.mappings.size(); i++) {
                this.mappings.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.mappings.size() != mappingCount())
                throw new ConsistencyError("mappings", mappingCount(), this.mappings.size());
            for (int i = 0; i < this.mappings.size(); i++) {
                if (!Objects.equals(this.mappings.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("mappings", _root(), this.mappings.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.mappings.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("mappings", this, this.mappings.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int marker;
        private int longitude;
        private int latitude;
        private long mappingCount;
        private List<ScMapping> mappings;
        private TrafficSc _root;
        private TrafficSc.ScRecordSpan _parent;

        /**
         * Attribute dictionary selector ordinal (stock 0 = Point + HsScAttrValue2).
         */
        public int marker() { return marker; }
        public void setMarker(int _v) { _dirty = true; marker = _v; }

        /**
         * Signed longitude in microdegrees.
         */
        public int longitude() { return longitude; }
        public void setLongitude(int _v) { _dirty = true; longitude = _v; }

        /**
         * Signed latitude in microdegrees.
         */
        public int latitude() { return latitude; }
        public void setLatitude(int _v) { _dirty = true; latitude = _v; }
        public long mappingCount() { return mappingCount; }
        public void setMappingCount(long _v) { _dirty = true; mappingCount = _v; }
        public List<ScMapping> mappings() { return mappings; }
        public void setMappings(List<ScMapping> _v) { _dirty = true; mappings = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.ScRecordSpan _parent() { return _parent; }
        public void set_parent(TrafficSc.ScRecordSpan _v) { _dirty = true; _parent = _v; }
    }
    public static class ScRecordSpan extends KaitaiStruct.ReadWrite {
        public static ScRecordSpan fromFile(String fileName) throws IOException {
            return new ScRecordSpan(new ByteBufferKaitaiStream(fileName));
        }
        public ScRecordSpan() {
            this(null, null, null);
        }

        public ScRecordSpan(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ScRecordSpan(KaitaiStream _io, TrafficSc.SecondaryIndexRow _parent) {
            this(_io, _parent, null);
        }

        public ScRecordSpan(KaitaiStream _io, TrafficSc.SecondaryIndexRow _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.records = new ArrayList<ScRecord>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    ScRecord _t_records = new ScRecord(this._io, this, _root);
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
        private List<ScRecord> records;
        private TrafficSc _root;
        private TrafficSc.SecondaryIndexRow _parent;
        public List<ScRecord> records() { return records; }
        public void setRecords(List<ScRecord> _v) { _dirty = true; records = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.SecondaryIndexRow _parent() { return _parent; }
        public void set_parent(TrafficSc.SecondaryIndexRow _v) { _dirty = true; _parent = _v; }
    }
    public static class SecondaryIndexRow extends KaitaiStruct.ReadWrite {
        public static SecondaryIndexRow fromFile(String fileName) throws IOException {
            return new SecondaryIndexRow(new ByteBufferKaitaiStream(fileName));
        }
        public SecondaryIndexRow() {
            this(null, null, null);
        }

        public SecondaryIndexRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SecondaryIndexRow(KaitaiStream _io, TrafficSc.PrimaryDirEntry _parent) {
            this(_io, _parent, null);
        }

        public SecondaryIndexRow(KaitaiStream _io, TrafficSc.PrimaryDirEntry _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSpatialKey = this._io.readU4le();
            this.firstRecordOffset = this._io.readU4le();
            this.nextSpatialKey = this._io.readU4le();
            this.endRecordOffset = this._io.readU4le();
            this.recordCount = this._io.readU4le();
            this.keyResidualBits = this._io.readU4le();
            this.offsetResidualBits = this._io.readU4le();
            this.keyResidualBias = this._io.readS4le();
            this.offsetResidualBias = this._io.readS4le();
            this.residualsRaw = this._io.readBytes((((Number) (recordCount())).longValue() * (((Number) (keyResidualBits())).longValue() + ((Number) (offsetResidualBits())).longValue()) + ((long) 7)) / ((long) 8));
            _dirty = false;
        }

        public void _fetchInstances() {
            scSpan();
            if (this.scSpan != null) {
                this.scSpan._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteScSpan = _enabledScSpan;
            this._io.writeU4le(this.firstSpatialKey);
            this._io.writeU4le(this.firstRecordOffset);
            this._io.writeU4le(this.nextSpatialKey);
            this._io.writeU4le(this.endRecordOffset);
            this._io.writeU4le(this.recordCount);
            this._io.writeU4le(this.keyResidualBits);
            this._io.writeU4le(this.offsetResidualBits);
            this._io.writeS4le(this.keyResidualBias);
            this._io.writeS4le(this.offsetResidualBias);
            this._io.writeBytes(this.residualsRaw);
        }

        public void _check() {
            if (this.residualsRaw.length != (((Number) (recordCount())).longValue() * (((Number) (keyResidualBits())).longValue() + ((Number) (offsetResidualBits())).longValue()) + ((long) 7)) / ((long) 8))
                throw new ConsistencyError("residuals_raw", (((Number) (recordCount())).longValue() * (((Number) (keyResidualBits())).longValue() + ((Number) (offsetResidualBits())).longValue()) + ((long) 7)) / ((long) 8), this.residualsRaw.length);
            if (_enabledScSpan) {
                if (!Objects.equals(this.scSpan._root(), _root()))
                    throw new ConsistencyError("sc_span", _root(), this.scSpan._root());
                if (!Objects.equals(this.scSpan._parent(), this))
                    throw new ConsistencyError("sc_span", this, this.scSpan._parent());
            }
            _dirty = false;
        }
        private ScRecordSpan scSpan;
        private boolean _shouldWriteScSpan = false;
        private boolean _enabledScSpan = true;
        public ScRecordSpan scSpan() {
            if (_shouldWriteScSpan)
                _writeScSpan();
            if (this.scSpan != null)
                return this.scSpan;
            if (!_enabledScSpan)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(firstRecordOffset());
            this._raw_scSpan = io.readBytes(endRecordOffset() - firstRecordOffset());
            KaitaiStream _io__raw_scSpan = new ByteBufferKaitaiStream(this._raw_scSpan);
            this.scSpan = new ScRecordSpan(_io__raw_scSpan, this, _root);
            this.scSpan._read();
            io.seek(_pos);
            return this.scSpan;
        }
        public void setScSpan(ScRecordSpan _v) { _dirty = true; scSpan = _v; }
        public void setScSpan_Enabled(boolean _v) { _dirty = true; _enabledScSpan = _v; }

        private void _writeScSpan() {
            _shouldWriteScSpan = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(firstRecordOffset());
            final KaitaiStream _io__raw_scSpan = new ByteBufferKaitaiStream(endRecordOffset() - firstRecordOffset());
            io.addChildStream(_io__raw_scSpan);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endRecordOffset() - firstRecordOffset()));
                final SecondaryIndexRow _this = this;
                _io__raw_scSpan.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_scSpan = _io__raw_scSpan.toByteArray();
                        if (_this._raw_scSpan.length != endRecordOffset() - firstRecordOffset())
                            throw new ConsistencyError("raw(sc_span)", endRecordOffset() - firstRecordOffset(), _this._raw_scSpan.length);
                        parent.writeBytes(_this._raw_scSpan);
                    }
                });
            }
            this.scSpan._write_Seq(_io__raw_scSpan);
            io.seek(_pos);
        }
        private long firstSpatialKey;
        private long firstRecordOffset;
        private long nextSpatialKey;
        private long endRecordOffset;
        private long recordCount;
        private long keyResidualBits;
        private long offsetResidualBits;
        private int keyResidualBias;
        private int offsetResidualBias;
        private byte[] residualsRaw;
        private TrafficSc _root;
        private TrafficSc.PrimaryDirEntry _parent;
        private byte[] _raw_scSpan;
        public long firstSpatialKey() { return firstSpatialKey; }
        public void setFirstSpatialKey(long _v) { _dirty = true; firstSpatialKey = _v; }

        /**
         * Absolute file offset of the first SC record in this band.
         */
        public long firstRecordOffset() { return firstRecordOffset; }
        public void setFirstRecordOffset(long _v) { _dirty = true; firstRecordOffset = _v; }

        /**
         * Successor band's first spatial key (0xfffffffe on final band).
         */
        public long nextSpatialKey() { return nextSpatialKey; }
        public void setNextSpatialKey(long _v) { _dirty = true; nextSpatialKey = _v; }

        /**
         * Exclusive absolute file offset ending this band's SC records.
         */
        public long endRecordOffset() { return endRecordOffset; }
        public void setEndRecordOffset(long _v) { _dirty = true; endRecordOffset = _v; }
        public long recordCount() { return recordCount; }
        public void setRecordCount(long _v) { _dirty = true; recordCount = _v; }
        public long keyResidualBits() { return keyResidualBits; }
        public void setKeyResidualBits(long _v) { _dirty = true; keyResidualBits = _v; }
        public long offsetResidualBits() { return offsetResidualBits; }
        public void setOffsetResidualBits(long _v) { _dirty = true; offsetResidualBits = _v; }
        public int keyResidualBias() { return keyResidualBias; }
        public void setKeyResidualBias(int _v) { _dirty = true; keyResidualBias = _v; }
        public int offsetResidualBias() { return offsetResidualBias; }
        public void setOffsetResidualBias(int _v) { _dirty = true; offsetResidualBias = _v; }

        /**
         * MSB-first bit-packed (key_residual_bits, offset_residual_bits) pairs, zero-padded to byte boundary (verified exact across all 91,113 rows on A4/A12/F11/K8).
         */
        public byte[] residualsRaw() { return residualsRaw; }
        public void setResidualsRaw(byte[] _v) { _dirty = true; residualsRaw = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.PrimaryDirEntry _parent() { return _parent; }
        public void set_parent(TrafficSc.PrimaryDirEntry _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_scSpan() { return _raw_scSpan; }
        public void set_raw_ScSpan(byte[] _v) { _dirty = true; _raw_scSpan = _v; }
    }
    public static class SectionEntry extends KaitaiStruct.ReadWrite {
        public static SectionEntry fromFile(String fileName) throws IOException {
            return new SectionEntry(new ByteBufferKaitaiStream(fileName));
        }
        public SectionEntry() {
            this(null, null, null);
        }

        public SectionEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionEntry(KaitaiStream _io, TrafficSc.FeaturePrologue _parent) {
            this(_io, _parent, null);
        }

        public SectionEntry(KaitaiStream _io, TrafficSc.FeaturePrologue _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.name = new String(KaitaiStream.bytesTerminate(this._io.readBytes(32), (byte) 0, false), StandardCharsets.US_ASCII);
            this.version = this._io.readU4le();
            this.dataOffset = this._io.readU4le();
            this.secondaryOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.name).getBytes(Charset.forName("ASCII")), 32, (byte) 0, (byte) 0);
            this._io.writeU4le(this.version);
            this._io.writeU4le(this.dataOffset);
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
        private long dataOffset;
        private long secondaryOffset;
        private TrafficSc _root;
        private TrafficSc.FeaturePrologue _parent;

        /**
         * C++ RTTI section class name ('Point', 'HsScAttrValue2').
         */
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }

        /**
         * Per-section version (stock 0x01000000).
         */
        public long version() { return version; }
        public void setVersion(long _v) { _dirty = true; version = _v; }

        /**
         * Section data offset (0 in traffic SC TMDBs).
         */
        public long dataOffset() { return dataOffset; }
        public void setDataOffset(long _v) { _dirty = true; dataOffset = _v; }

        /**
         * Optional secondary offset (0 in traffic SC TMDBs).
         */
        public long secondaryOffset() { return secondaryOffset; }
        public void setSecondaryOffset(long _v) { _dirty = true; secondaryOffset = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.FeaturePrologue _parent() { return _parent; }
        public void set_parent(TrafficSc.FeaturePrologue _v) { _dirty = true; _parent = _v; }
    }
    public static class TrailingHeader1 extends KaitaiStruct.ReadWrite {
        public static TrailingHeader1 fromFile(String fileName) throws IOException {
            return new TrailingHeader1(new ByteBufferKaitaiStream(fileName));
        }
        public TrailingHeader1() {
            this(null, null, null);
        }

        public TrailingHeader1(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrailingHeader1(KaitaiStream _io, TrafficSc.TrailingRegion _parent) {
            this(_io, _parent, null);
        }

        public TrailingHeader1(KaitaiStream _io, TrafficSc.TrailingRegion _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.indexType = this._io.readU1();
            this.corner1Lat = this._io.readS4le();
            this.corner1Lon = this._io.readS4le();
            this.corner2Lat = this._io.readS4le();
            this.corner2Lon = this._io.readS4le();
            this.minQueryDepth = this._io.readU4le();
            this.finalDepth = this._io.readU4le();
            this.cellMarginFraction = this._io.readF4le();
            this.header2Offset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.indexType);
            this._io.writeS4le(this.corner1Lat);
            this._io.writeS4le(this.corner1Lon);
            this._io.writeS4le(this.corner2Lat);
            this._io.writeS4le(this.corner2Lon);
            this._io.writeU4le(this.minQueryDepth);
            this._io.writeU4le(this.finalDepth);
            this._io.writeF4le(this.cellMarginFraction);
            this._io.writeU4le(this.header2Offset);
        }

        public void _check() {
            _dirty = false;
        }
        private int indexType;
        private int corner1Lat;
        private int corner1Lon;
        private int corner2Lat;
        private int corner2Lon;
        private long minQueryDepth;
        private long finalDepth;
        private float cellMarginFraction;
        private long header2Offset;
        private TrafficSc _root;
        private TrafficSc.TrailingRegion _parent;

        /**
         * Dispatcher tag (2 selects two-level spatial index).
         */
        public int indexType() { return indexType; }
        public void setIndexType(int _v) { _dirty = true; indexType = _v; }

        /**
         * First projection corner latitude in microdegrees.
         */
        public int corner1Lat() { return corner1Lat; }
        public void setCorner1Lat(int _v) { _dirty = true; corner1Lat = _v; }

        /**
         * First projection corner longitude in microdegrees.
         */
        public int corner1Lon() { return corner1Lon; }
        public void setCorner1Lon(int _v) { _dirty = true; corner1Lon = _v; }

        /**
         * Second projection corner latitude in microdegrees.
         */
        public int corner2Lat() { return corner2Lat; }
        public void setCorner2Lat(int _v) { _dirty = true; corner2Lat = _v; }

        /**
         * Second projection corner longitude in microdegrees.
         */
        public int corner2Lon() { return corner2Lon; }
        public void setCorner2Lon(int _v) { _dirty = true; corner2Lon = _v; }

        /**
         * Minimum query weight depth (0 on A4/A12, 15 on F11/K8).
         */
        public long minQueryDepth() { return minQueryDepth; }
        public void setMinQueryDepth(long _v) { _dirty = true; minQueryDepth = _v; }

        /**
         * Subdivision depth (stock 15).
         */
        public long finalDepth() { return finalDepth; }
        public void setFinalDepth(long _v) { _dirty = true; finalDepth = _v; }

        /**
         * Projected cell margin fraction (stock 0.0).
         */
        public float cellMarginFraction() { return cellMarginFraction; }
        public void setCellMarginFraction(float _v) { _dirty = true; cellMarginFraction = _v; }

        /**
         * Absolute offset of second trailing header (T + 33).
         */
        public long header2Offset() { return header2Offset; }
        public void setHeader2Offset(long _v) { _dirty = true; header2Offset = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.TrailingRegion _parent() { return _parent; }
        public void set_parent(TrafficSc.TrailingRegion _v) { _dirty = true; _parent = _v; }
    }
    public static class TrailingHeader2 extends KaitaiStruct.ReadWrite {
        public static TrailingHeader2 fromFile(String fileName) throws IOException {
            return new TrailingHeader2(new ByteBufferKaitaiStream(fileName));
        }
        public TrailingHeader2() {
            this(null, null, null);
        }

        public TrailingHeader2(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrailingHeader2(KaitaiStream _io, TrafficSc.TrailingRegion _parent) {
            this(_io, _parent, null);
        }

        public TrailingHeader2(KaitaiStream _io, TrafficSc.TrailingRegion _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.bandBits = this._io.readU1();
            this.secondaryAllocSize = this._io.readU4le();
            this.terminalSlot = this._io.readU4le();
            this.primaryDirCount = this._io.readU4le();
            this.primaryDirOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.bandBits);
            this._io.writeU4le(this.secondaryAllocSize);
            this._io.writeU4le(this.terminalSlot);
            this._io.writeU4le(this.primaryDirCount);
            this._io.writeU4le(this.primaryDirOffset);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer slotBits;
        public Integer slotBits() {
            if (this.slotBits != null)
                return this.slotBits;
            this.slotBits = ((Number) (32 - ((Number) (bandBits())).intValue())).intValue();
            return this.slotBits;
        }
        public void _invalidateSlotBits() { this.slotBits = null; }
        private Integer terminalBandOrdinal;
        public Integer terminalBandOrdinal() {
            if (this.terminalBandOrdinal != null)
                return this.terminalBandOrdinal;
            this.terminalBandOrdinal = ((Number) (terminalSlot() >> slotBits())).intValue();
            return this.terminalBandOrdinal;
        }
        public void _invalidateTerminalBandOrdinal() { this.terminalBandOrdinal = null; }
        private Integer terminalBandSlotCount;
        public Integer terminalBandSlotCount() {
            if (this.terminalBandSlotCount != null)
                return this.terminalBandSlotCount;
            this.terminalBandSlotCount = ((Number) (terminalSlot() & (((long) 1) << slotBits()) - ((long) 1))).intValue();
            return this.terminalBandSlotCount;
        }
        public void _invalidateTerminalBandSlotCount() { this.terminalBandSlotCount = null; }
        private int bandBits;
        private long secondaryAllocSize;
        private long terminalSlot;
        private long primaryDirCount;
        private long primaryDirOffset;
        private TrafficSc _root;
        private TrafficSc.TrailingRegion _parent;

        /**
         * High-bit width of band ordinal in slot lookup key (stock 20).
         */
        public int bandBits() { return bandBits; }
        public void setBandBits(int _v) { _dirty = true; bandBits = _v; }

        /**
         * Secondary row read buffer size (stock 8192).
         */
        public long secondaryAllocSize() { return secondaryAllocSize; }
        public void setSecondaryAllocSize(long _v) { _dirty = true; secondaryAllocSize = _v; }

        /**
         * Packed ((band_count - 1) << (32 - band_bits)) | last_band_slot_count.
         */
        public long terminalSlot() { return terminalSlot; }
        public void setTerminalSlot(long _v) { _dirty = true; terminalSlot = _v; }

        /**
         * Number of primary directory entries / secondary bands.
         */
        public long primaryDirCount() { return primaryDirCount; }
        public void setPrimaryDirCount(long _v) { _dirty = true; primaryDirCount = _v; }

        /**
         * Absolute offset of primary directory (T + 50).
         */
        public long primaryDirOffset() { return primaryDirOffset; }
        public void setPrimaryDirOffset(long _v) { _dirty = true; primaryDirOffset = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc.TrailingRegion _parent() { return _parent; }
        public void set_parent(TrafficSc.TrailingRegion _v) { _dirty = true; _parent = _v; }
    }
    public static class TrailingRegion extends KaitaiStruct.ReadWrite {
        public static TrailingRegion fromFile(String fileName) throws IOException {
            return new TrailingRegion(new ByteBufferKaitaiStream(fileName));
        }
        public TrailingRegion() {
            this(null, null, null);
        }

        public TrailingRegion(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrailingRegion(KaitaiStream _io, TrafficSc _parent) {
            this(_io, _parent, null);
        }

        public TrailingRegion(KaitaiStream _io, TrafficSc _parent, TrafficSc _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.header1 = new TrailingHeader1(this._io, this, _root);
            this.header1._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.header1._fetchInstances();
            header2();
            if (this.header2 != null) {
                this.header2._fetchInstances();
            }
            primaryDir();
            if (this.primaryDir != null) {
                for (int i = 0; i < this.primaryDir.size(); i++) {
                    this.primaryDir.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteHeader2 = _enabledHeader2;
            _shouldWritePrimaryDir = _enabledPrimaryDir;
            this.header1._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.header1._root(), _root()))
                throw new ConsistencyError("header1", _root(), this.header1._root());
            if (!Objects.equals(this.header1._parent(), this))
                throw new ConsistencyError("header1", this, this.header1._parent());
            if (_enabledHeader2) {
                if (!Objects.equals(this.header2._root(), _root()))
                    throw new ConsistencyError("header2", _root(), this.header2._root());
                if (!Objects.equals(this.header2._parent(), this))
                    throw new ConsistencyError("header2", this, this.header2._parent());
            }
            if (_enabledPrimaryDir) {
                for (int i = 0; i < this.primaryDir.size(); i++) {
                    if (!Objects.equals(this.primaryDir.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("primary_dir", _root(), this.primaryDir.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.primaryDir.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("primary_dir", this, this.primaryDir.get(((Number) (i)).intValue())._parent());
                    if (this.primaryDir.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("primary_dir", ((Number) (i)).intValue(), this.primaryDir.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private TrailingHeader2 header2;
        private boolean _shouldWriteHeader2 = false;
        private boolean _enabledHeader2 = true;
        public TrailingHeader2 header2() {
            if (_shouldWriteHeader2)
                _writeHeader2();
            if (this.header2 != null)
                return this.header2;
            if (!_enabledHeader2)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(header1().header2Offset());
            this.header2 = new TrailingHeader2(io, this, _root);
            this.header2._read();
            io.seek(_pos);
            return this.header2;
        }
        public void setHeader2(TrailingHeader2 _v) { _dirty = true; header2 = _v; }
        public void setHeader2_Enabled(boolean _v) { _dirty = true; _enabledHeader2 = _v; }

        private void _writeHeader2() {
            _shouldWriteHeader2 = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(header1().header2Offset());
            this.header2._write_Seq(io);
            io.seek(_pos);
        }
        private List<PrimaryDirEntry> primaryDir;
        private boolean _shouldWritePrimaryDir = false;
        private boolean _enabledPrimaryDir = true;
        public List<PrimaryDirEntry> primaryDir() {
            if (_shouldWritePrimaryDir)
                _writePrimaryDir();
            if (this.primaryDir != null)
                return this.primaryDir;
            if (!_enabledPrimaryDir)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(header2().primaryDirOffset());
            this.primaryDir = new ArrayList<PrimaryDirEntry>();
            for (int i = 0; i < header2().primaryDirCount(); i++) {
                PrimaryDirEntry _t_primaryDir = new PrimaryDirEntry(io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_primaryDir._read();
                } finally {
                    this.primaryDir.add(_t_primaryDir);
                }
            }
            io.seek(_pos);
            return this.primaryDir;
        }
        public void setPrimaryDir(List<PrimaryDirEntry> _v) { _dirty = true; primaryDir = _v; }
        public void setPrimaryDir_Enabled(boolean _v) { _dirty = true; _enabledPrimaryDir = _v; }

        private void _writePrimaryDir() {
            _shouldWritePrimaryDir = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(header2().primaryDirOffset());
            if (this.primaryDir.size() != header2().primaryDirCount())
                throw new ConsistencyError("primary_dir", header2().primaryDirCount(), this.primaryDir.size());
            for (int i = 0; i < this.primaryDir.size(); i++) {
                this.primaryDir.get(((Number) (i)).intValue())._write_Seq(io);
            }
            io.seek(_pos);
        }
        private TrailingHeader1 header1;
        private TrafficSc _root;
        private TrafficSc _parent;
        public TrailingHeader1 header1() { return header1; }
        public void setHeader1(TrailingHeader1 _v) { _dirty = true; header1 = _v; }
        public TrafficSc _root() { return _root; }
        public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
        public TrafficSc _parent() { return _parent; }
        public void set_parent(TrafficSc _v) { _dirty = true; _parent = _v; }
    }
    private FeatureDirectory featureTable;
    private boolean _shouldWriteFeatureTable = false;
    private boolean _enabledFeatureTable = true;
    public FeatureDirectory featureTable() {
        if (_shouldWriteFeatureTable)
            _writeFeatureTable();
        if (this.featureTable != null)
            return this.featureTable;
        if (!_enabledFeatureTable)
            return null;
        long _pos = this._io.pos();
        this._io.seek(featureTableOffset());
        this.featureTable = new FeatureDirectory(this._io, this, _root);
        this.featureTable._read();
        this._io.seek(_pos);
        return this.featureTable;
    }
    public void setFeatureTable(FeatureDirectory _v) { _dirty = true; featureTable = _v; }
    public void setFeatureTable_Enabled(boolean _v) { _dirty = true; _enabledFeatureTable = _v; }

    private void _writeFeatureTable() {
        _shouldWriteFeatureTable = false;
        long _pos = this._io.pos();
        this._io.seek(featureTableOffset());
        this.featureTable._write_Seq(this._io);
        this._io.seek(_pos);
    }
    private Md5Footer footer;
    private boolean _shouldWriteFooter = false;
    private boolean _enabledFooter = true;
    public Md5Footer footer() {
        if (_shouldWriteFooter)
            _writeFooter();
        if (this.footer != null)
            return this.footer;
        if (!_enabledFooter)
            return null;
        long _pos = this._io.pos();
        this._io.seek(footerOffset());
        this._raw_footer = this._io.readBytes(16);
        KaitaiStream _io__raw_footer = new ByteBufferKaitaiStream(this._raw_footer);
        this.footer = new Md5Footer(_io__raw_footer, this, _root);
        this.footer._read();
        this._io.seek(_pos);
        return this.footer;
    }
    public void setFooter(Md5Footer _v) { _dirty = true; footer = _v; }
    public void setFooter_Enabled(boolean _v) { _dirty = true; _enabledFooter = _v; }

    private void _writeFooter() {
        _shouldWriteFooter = false;
        long _pos = this._io.pos();
        this._io.seek(footerOffset());
        final KaitaiStream _io__raw_footer = new ByteBufferKaitaiStream(16);
        this._io.addChildStream(_io__raw_footer);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (16));
            final TrafficSc _this = this;
            _io__raw_footer.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_footer = _io__raw_footer.toByteArray();
                    if (_this._raw_footer.length != 16)
                        throw new ConsistencyError("raw(footer)", 16, _this._raw_footer.length);
                    parent.writeBytes(_this._raw_footer);
                }
            });
        }
        this.footer._write_Seq(_io__raw_footer);
        this._io.seek(_pos);
    }
    private RecordA sectionA;
    private boolean _shouldWriteSectionA = false;
    private boolean _enabledSectionA = true;

    /**
     * Section A header for the primary feature (stock offset 52).
     */
    public RecordA sectionA() {
        if (_shouldWriteSectionA)
            _writeSectionA();
        if (this.sectionA != null)
            return this.sectionA;
        if (!_enabledSectionA)
            return null;
        long _pos = this._io.pos();
        this._io.seek(featureTable().entries().get(((int) 0)).sectionPtr());
        this.sectionA = new RecordA(this._io, this, _root);
        this.sectionA._read();
        this._io.seek(_pos);
        return this.sectionA;
    }
    public void setSectionA(RecordA _v) { _dirty = true; sectionA = _v; }
    public void setSectionA_Enabled(boolean _v) { _dirty = true; _enabledSectionA = _v; }

    private void _writeSectionA() {
        _shouldWriteSectionA = false;
        long _pos = this._io.pos();
        this._io.seek(featureTable().entries().get(((int) 0)).sectionPtr());
        this.sectionA._write_Seq(this._io);
        this._io.seek(_pos);
    }
    private TrailingRegion trailing;
    private boolean _shouldWriteTrailing = false;
    private boolean _enabledTrailing = true;
    public TrailingRegion trailing() {
        if (_shouldWriteTrailing)
            _writeTrailing();
        if (this.trailing != null)
            return this.trailing;
        if (!_enabledTrailing)
            return null;
        long _pos = this._io.pos();
        this._io.seek(sectionA().trailingOffset());
        this.trailing = new TrailingRegion(this._io, this, _root);
        this.trailing._read();
        this._io.seek(_pos);
        return this.trailing;
    }
    public void setTrailing(TrailingRegion _v) { _dirty = true; trailing = _v; }
    public void setTrailing_Enabled(boolean _v) { _dirty = true; _enabledTrailing = _v; }

    private void _writeTrailing() {
        _shouldWriteTrailing = false;
        long _pos = this._io.pos();
        this._io.seek(sectionA().trailingOffset());
        this.trailing._write_Seq(this._io);
        this._io.seek(_pos);
    }
    private byte[] magic;
    private long formatVersion;
    private long secondaryVersion;
    private long reserved12;
    private long fixedConst1c;
    private long featureTableOffset;
    private long footerOffset;
    private int reserved28;
    private TrafficSc _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_footer;

    /**
     * 0xFE + ASCII 'DMT'.
     */
    public byte[] magic() { return magic; }
    public void setMagic(byte[] _v) { _dirty = true; magic = _v; }

    /**
     * Packed version (stock 0x01000000).
     */
    public long formatVersion() { return formatVersion; }
    public void setFormatVersion(long _v) { _dirty = true; formatVersion = _v; }

    /**
     * Packed secondary version (stock 0x01000000).
     */
    public long secondaryVersion() { return secondaryVersion; }
    public void setSecondaryVersion(long _v) { _dirty = true; secondaryVersion = _v; }

    /**
     * FixedFields[2] copied into DATABASE+0x20 by 0x1052b470; always 0 across all 8 stock compiler-*.tmdb files (A4/A12/F11/K8) and unread on all traced paths.
     */
    public long reserved12() { return reserved12; }
    public void setReserved12(long _v) { _dirty = true; reserved12 = _v; }

    /**
     * FixedConstants[0]; stock value 28 (0x1c), matching the 28-byte initial header read at 0x1052b4e0.
     */
    public long fixedConst1c() { return fixedConst1c; }
    public void setFixedConst1c(long _v) { _dirty = true; fixedConst1c = _v; }

    /**
     * Absolute offset of feature table (stock 30).
     */
    public long featureTableOffset() { return featureTableOffset; }
    public void setFeatureTableOffset(long _v) { _dirty = true; featureTableOffset = _v; }

    /**
     * Absolute offset of 16-byte MD5 footer (file_size - 16).
     */
    public long footerOffset() { return footerOffset; }
    public void setFooterOffset(long _v) { _dirty = true; footerOffset = _v; }

    /**
     * Always 0 across all 8 stock compiler-*.tmdb files; skipped between [0, 28) header read and feature_table.count at offset 30 (0x1052b268).
     */
    public int reserved28() { return reserved28; }
    public void setReserved28(int _v) { _dirty = true; reserved28 = _v; }
    public TrafficSc _root() { return _root; }
    public void set_root(TrafficSc _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_footer() { return _raw_footer; }
    public void set_raw_Footer(byte[] _v) { _dirty = true; _raw_footer = _v; }
}
