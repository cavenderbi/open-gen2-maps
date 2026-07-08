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
 * Inverse index mapping uncompressed roads (indexed by 15-level geographic quadtree
 * section + row ID at road + 0x44) to compressed shortcuts containing them
 * (MyGlobal 0x103b0200 lookup / 0x103b02d0 row decode & inflate; MyEarly
 * 0x103188f0 / 0x103189c0). Each row i owns the contiguous byte slice
 * [prev_end .. row_ends[i].value) in the zlib-inflated payload as little-endian
 * u16 indices into section_body.directed_keys[]. Note: row_ends use LE 24-bit
 * unsigned ints (read bytewise).
 */
public class LmoreShortcutsIndex extends KaitaiStruct.ReadWrite {
    public static LmoreShortcutsIndex fromFile(String fileName) throws IOException {
        return new LmoreShortcutsIndex(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreShortcutsIndex() {
        this(null, null, null);
    }

    public LmoreShortcutsIndex(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreShortcutsIndex(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreShortcutsIndex(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShortcutsIndex _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.sectionCount = this._io.readU4le();
        this.startCodes = new ArrayList<Long>();
        for (int i = 0; i < sectionCount(); i++) {
            this.startCodes.add(this._io.readU4le());
        }
        this.cumulativeEnds = new ArrayList<Long>();
        for (int i = 0; i < sectionCount(); i++) {
            this.cumulativeEnds.add(this._io.readU4le());
        }
        this.sections = new ArrayList<IndexSection>();
        for (int i = 0; i < sectionCount(); i++) {
            IndexSection _t_sections = new IndexSection(this._io, this, _root, ((Number) (i)).intValue());
            try {
                _t_sections._read();
            } finally {
                this.sections.add(_t_sections);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.startCodes.size(); i++) {
        }
        for (int i = 0; i < this.cumulativeEnds.size(); i++) {
        }
        for (int i = 0; i < this.sections.size(); i++) {
            this.sections.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU4le(this.sectionCount);
        for (int i = 0; i < this.startCodes.size(); i++) {
            this._io.writeU4le(this.startCodes.get(((Number) (i)).intValue()));
        }
        for (int i = 0; i < this.cumulativeEnds.size(); i++) {
            this._io.writeU4le(this.cumulativeEnds.get(((Number) (i)).intValue()));
        }
        for (int i = 0; i < this.sections.size(); i++) {
            this.sections.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (this.startCodes.size() != sectionCount())
            throw new ConsistencyError("start_codes", sectionCount(), this.startCodes.size());
        for (int i = 0; i < this.startCodes.size(); i++) {
        }
        if (this.cumulativeEnds.size() != sectionCount())
            throw new ConsistencyError("cumulative_ends", sectionCount(), this.cumulativeEnds.size());
        for (int i = 0; i < this.cumulativeEnds.size(); i++) {
        }
        if (this.sections.size() != sectionCount())
            throw new ConsistencyError("sections", sectionCount(), this.sections.size());
        for (int i = 0; i < this.sections.size(); i++) {
            if (!Objects.equals(this.sections.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("sections", _root(), this.sections.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.sections.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("sections", this, this.sections.get(((Number) (i)).intValue())._parent());
            if (this.sections.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                throw new ConsistencyError("sections", ((Number) (i)).intValue(), this.sections.get(((Number) (i)).intValue()).idx());
        }
        _dirty = false;
    }
    public static class DirectedKey extends KaitaiStruct.ReadWrite {
        public static DirectedKey fromFile(String fileName) throws IOException {
            return new DirectedKey(new ByteBufferKaitaiStream(fileName));
        }
        public DirectedKey() {
            this(null, null, null);
        }

        public DirectedKey(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DirectedKey(KaitaiStream _io, LmoreShortcutsIndex.SectionBody _parent) {
            this(_io, _parent, null);
        }

        public DirectedKey(KaitaiStream _io, LmoreShortcutsIndex.SectionBody _parent, LmoreShortcutsIndex _root) {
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
        private Integer direction;
        public Integer direction() {
            if (this.direction != null)
                return this.direction;
            this.direction = ((Number) (raw() >> 27 & 1)).intValue();
            return this.direction;
        }
        public void _invalidateDirection() { this.direction = null; }
        private Integer family;
        public Integer family() {
            if (this.family != null)
                return this.family;
            this.family = ((Number) (raw() >> 28 & 15)).intValue();
            return this.family;
        }
        public void _invalidateFamily() { this.family = null; }
        private Integer nodeSelector;
        public Integer nodeSelector() {
            if (this.nodeSelector != null)
                return this.nodeSelector;
            this.nodeSelector = ((Number) (raw() >> 8 & 255)).intValue();
            return this.nodeSelector;
        }
        public void _invalidateNodeSelector() { this.nodeSelector = null; }
        private Integer roadOrdinal;
        public Integer roadOrdinal() {
            if (this.roadOrdinal != null)
                return this.roadOrdinal;
            this.roadOrdinal = ((Number) (raw() & 255)).intValue();
            return this.roadOrdinal;
        }
        public void _invalidateRoadOrdinal() { this.roadOrdinal = null; }
        private Integer sectionRecordSlot;
        public Integer sectionRecordSlot() {
            if (this.sectionRecordSlot != null)
                return this.sectionRecordSlot;
            this.sectionRecordSlot = ((Number) (raw() >> 16 & 2047)).intValue();
            return this.sectionRecordSlot;
        }
        public void _invalidateSectionRecordSlot() { this.sectionRecordSlot = null; }
        private long raw;
        private LmoreShortcutsIndex _root;
        private LmoreShortcutsIndex.SectionBody _parent;
        public long raw() { return raw; }
        public void setRaw(long _v) { _dirty = true; raw = _v; }
        public LmoreShortcutsIndex _root() { return _root; }
        public void set_root(LmoreShortcutsIndex _v) { _dirty = true; _root = _v; }
        public LmoreShortcutsIndex.SectionBody _parent() { return _parent; }
        public void set_parent(LmoreShortcutsIndex.SectionBody _v) { _dirty = true; _parent = _v; }
    }
    public static class IndexSection extends KaitaiStruct.ReadWrite {
        public IndexSection(int idx) {
            this(null, null, null, idx);
        }

        public IndexSection(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public IndexSection(KaitaiStream _io, LmoreShortcutsIndex _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public IndexSection(KaitaiStream _io, LmoreShortcutsIndex _parent, LmoreShortcutsIndex _root, int idx) {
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
        private SectionBody body;
        private boolean _shouldWriteBody = false;
        private boolean _enabledBody = true;
        public SectionBody body() {
            if (_shouldWriteBody)
                _writeBody();
            if (this.body != null)
                return this.body;
            if (!_enabledBody)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_body = io.readBytes(sectionLen());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new SectionBody(_io__raw_body, this, _root);
            this.body._read();
            io.seek(_pos);
            return this.body;
        }
        public void setBody(SectionBody _v) { _dirty = true; body = _v; }
        public void setBody_Enabled(boolean _v) { _dirty = true; _enabledBody = _v; }

        private void _writeBody() {
            _shouldWriteBody = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(sectionLen());
            io.addChildStream(_io__raw_body);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (sectionLen()));
                final IndexSection _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != sectionLen())
                            throw new ConsistencyError("raw(body)", sectionLen(), _this._raw_body.length);
                        parent.writeBytes(_this._raw_body);
                    }
                });
            }
            this.body._write_Seq(_io__raw_body);
            io.seek(_pos);
        }
        private Integer sectionLen;
        public Integer sectionLen() {
            if (this.sectionLen != null)
                return this.sectionLen;
            this.sectionLen = ((Number) ((((Number) (_parent().dirEnd())).longValue() + ((Number) (_parent().cumulativeEnds().get(((Number) (idx())).intValue()))).longValue()) - ((Number) (startOff())).longValue())).intValue();
            return this.sectionLen;
        }
        public void _invalidateSectionLen() { this.sectionLen = null; }
        private Integer startOff;
        public Integer startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((Number) (_parent().dirEnd())).longValue() + ((Number) ((idx() == 0 ? ((long) 0) : _parent().cumulativeEnds().get(((Number) (idx() - 1)).intValue())))).longValue())).intValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private LmoreShortcutsIndex _root;
        private LmoreShortcutsIndex _parent;
        private byte[] _raw_body;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public LmoreShortcutsIndex _root() { return _root; }
        public void set_root(LmoreShortcutsIndex _v) { _dirty = true; _root = _v; }
        public LmoreShortcutsIndex _parent() { return _parent; }
        public void set_parent(LmoreShortcutsIndex _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    public static class RowSlice extends KaitaiStruct.ReadWrite {
        public RowSlice(int startOff, int endOff) {
            this(null, null, null, startOff, endOff);
        }

        public RowSlice(KaitaiStream _io, int startOff, int endOff) {
            this(_io, null, null, startOff, endOff);
        }

        public RowSlice(KaitaiStream _io, LmoreShortcutsIndex.RowTable _parent, int startOff, int endOff) {
            this(_io, _parent, null, startOff, endOff);
        }

        public RowSlice(KaitaiStream _io, LmoreShortcutsIndex.RowTable _parent, LmoreShortcutsIndex _root, int startOff, int endOff) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.startOff = startOff;
            this.endOff = endOff;
        }
        public void _read() {
            this.directedKeyIndices = new ArrayList<Integer>();
            for (int i = 0; i < (endOff() - startOff()) / 2; i++) {
                this.directedKeyIndices.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.directedKeyIndices.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.directedKeyIndices.size(); i++) {
                this._io.writeU2le(this.directedKeyIndices.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.directedKeyIndices.size() != (endOff() - startOff()) / 2)
                throw new ConsistencyError("directed_key_indices", (endOff() - startOff()) / 2, this.directedKeyIndices.size());
            for (int i = 0; i < this.directedKeyIndices.size(); i++) {
            }
            _dirty = false;
        }
        private List<Integer> directedKeyIndices;
        private int startOff;
        private int endOff;
        private LmoreShortcutsIndex _root;
        private LmoreShortcutsIndex.RowTable _parent;

        /**
         * Little-endian u16 indices into section_body.directed_keys[].
         */
        public List<Integer> directedKeyIndices() { return directedKeyIndices; }
        public void setDirectedKeyIndices(List<Integer> _v) { _dirty = true; directedKeyIndices = _v; }
        public int startOff() { return startOff; }
        public void setStartOff(int _v) { _dirty = true; startOff = _v; }
        public int endOff() { return endOff; }
        public void setEndOff(int _v) { _dirty = true; endOff = _v; }
        public LmoreShortcutsIndex _root() { return _root; }
        public void set_root(LmoreShortcutsIndex _v) { _dirty = true; _root = _v; }
        public LmoreShortcutsIndex.RowTable _parent() { return _parent; }
        public void set_parent(LmoreShortcutsIndex.RowTable _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Zlib-decompressed row table (MyGlobal 0x103b02d0 / MyEarly 0x103189c0).
     * Inflated byte length equals row_ends.last.value when row_ends is non-empty;
     * row i owns byte slice [(i == 0 ? 0 : row_ends[i - 1].value) .. row_ends[i].value)
     * containing little-endian u16 indices into section_body.directed_keys[].
     */
    public static class RowTable extends KaitaiStruct.ReadWrite {
        public RowTable(List<U3Le> rowEnds) {
            this(null, null, null, rowEnds);
        }

        public RowTable(KaitaiStream _io, List<U3Le> rowEnds) {
            this(_io, null, null, rowEnds);
        }

        public RowTable(KaitaiStream _io, LmoreShortcutsIndex.SectionBody _parent, List<U3Le> rowEnds) {
            this(_io, _parent, null, rowEnds);
        }

        public RowTable(KaitaiStream _io, LmoreShortcutsIndex.SectionBody _parent, LmoreShortcutsIndex _root, List<U3Le> rowEnds) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.rowEnds = rowEnds;
        }
        public void _read() {
            this.rows = new ArrayList<RowSlice>();
            for (int i = 0; i < rowEnds().size(); i++) {
                RowSlice _t_rows = new RowSlice(this._io, this, _root, (i == 0 ? ((int) 0) : ((Number) (rowEnds().get(((Number) (i - 1)).intValue()).value())).intValue()), ((Number) (rowEnds().get(((Number) (i)).intValue()).value())).intValue());
                try {
                    _t_rows._read();
                } finally {
                    this.rows.add(_t_rows);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.rows.size(); i++) {
                this.rows.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.rows.size(); i++) {
                this.rows.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.rows.size() != rowEnds().size())
                throw new ConsistencyError("rows", rowEnds().size(), this.rows.size());
            for (int i = 0; i < this.rows.size(); i++) {
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("rows", _root(), this.rows.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("rows", this, this.rows.get(((Number) (i)).intValue())._parent());
                if (this.rows.get(((Number) (i)).intValue()).startOff() != (i == 0 ? ((int) 0) : ((Number) (rowEnds().get(((Number) (i - 1)).intValue()).value())).intValue()))
                    throw new ConsistencyError("rows", (i == 0 ? ((int) 0) : ((Number) (rowEnds().get(((Number) (i - 1)).intValue()).value())).intValue()), this.rows.get(((Number) (i)).intValue()).startOff());
                if (this.rows.get(((Number) (i)).intValue()).endOff() != ((Number) (rowEnds().get(((Number) (i)).intValue()).value())).intValue())
                    throw new ConsistencyError("rows", ((Number) (rowEnds().get(((Number) (i)).intValue()).value())).intValue(), this.rows.get(((Number) (i)).intValue()).endOff());
            }
            _dirty = false;
        }
        private List<RowSlice> rows;
        private List<U3Le> rowEnds;
        private LmoreShortcutsIndex _root;
        private LmoreShortcutsIndex.SectionBody _parent;
        public List<RowSlice> rows() { return rows; }
        public void setRows(List<RowSlice> _v) { _dirty = true; rows = _v; }
        public List<U3Le> rowEnds() { return rowEnds; }
        public void setRowEnds(List<U3Le> _v) { _dirty = true; rowEnds = _v; }
        public LmoreShortcutsIndex _root() { return _root; }
        public void set_root(LmoreShortcutsIndex _v) { _dirty = true; _root = _v; }
        public LmoreShortcutsIndex.SectionBody _parent() { return _parent; }
        public void set_parent(LmoreShortcutsIndex.SectionBody _v) { _dirty = true; _parent = _v; }
    }
    public static class SectionBody extends KaitaiStruct.ReadWrite {
        public static SectionBody fromFile(String fileName) throws IOException {
            return new SectionBody(new ByteBufferKaitaiStream(fileName));
        }
        public SectionBody() {
            this(null, null, null);
        }

        public SectionBody(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionBody(KaitaiStream _io, LmoreShortcutsIndex.IndexSection _parent) {
            this(_io, _parent, null);
        }

        public SectionBody(KaitaiStream _io, LmoreShortcutsIndex.IndexSection _parent, LmoreShortcutsIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.graphRecordCount = this._io.readU2le();
            this.directedKeyCount = this._io.readU2le();
            this.directedKeys = new ArrayList<DirectedKey>();
            for (int i = 0; i < directedKeyCount(); i++) {
                DirectedKey _t_directedKeys = new DirectedKey(this._io, this, _root);
                try {
                    _t_directedKeys._read();
                } finally {
                    this.directedKeys.add(_t_directedKeys);
                }
            }
            this.graphRecords = new ArrayList<Long>();
            for (int i = 0; i < graphRecordCount(); i++) {
                this.graphRecords.add(this._io.readU4le());
            }
            this.rowCount = new Bigend128U(this._io);
            this.rowCount._read();
            this.rowEnds = new ArrayList<U3Le>();
            for (int i = 0; i < rowCount().value(); i++) {
                U3Le _t_rowEnds = new U3Le(this._io, this, _root);
                try {
                    _t_rowEnds._read();
                } finally {
                    this.rowEnds.add(_t_rowEnds);
                }
            }
            this.zlibRowPayload = this._io.readBytesFull();
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.directedKeys.size(); i++) {
                this.directedKeys.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.graphRecords.size(); i++) {
            }
            this.rowCount._fetchInstances();
            for (int i = 0; i < this.rowEnds.size(); i++) {
                this.rowEnds.get(((Number) (i)).intValue())._fetchInstances();
            }
            rowTableData();
            if (this.rowTableData != null) {
                this.rowTableData._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRowTableData = _enabledRowTableData;
            this._io.writeU2le(this.graphRecordCount);
            this._io.writeU2le(this.directedKeyCount);
            for (int i = 0; i < this.directedKeys.size(); i++) {
                this.directedKeys.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.graphRecords.size(); i++) {
                this._io.writeU4le(this.graphRecords.get(((Number) (i)).intValue()));
            }
            this.rowCount._write_Seq(this._io);
            for (int i = 0; i < this.rowEnds.size(); i++) {
                this.rowEnds.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            this._io.writeBytes(this.zlibRowPayload);
            if (!(this._io.isEof()))
                throw new ConsistencyError("zlib_row_payload", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (this.directedKeys.size() != directedKeyCount())
                throw new ConsistencyError("directed_keys", directedKeyCount(), this.directedKeys.size());
            for (int i = 0; i < this.directedKeys.size(); i++) {
                if (!Objects.equals(this.directedKeys.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("directed_keys", _root(), this.directedKeys.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.directedKeys.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("directed_keys", this, this.directedKeys.get(((Number) (i)).intValue())._parent());
            }
            if (this.graphRecords.size() != graphRecordCount())
                throw new ConsistencyError("graph_records", graphRecordCount(), this.graphRecords.size());
            for (int i = 0; i < this.graphRecords.size(); i++) {
            }
            if (this.rowEnds.size() != rowCount().value())
                throw new ConsistencyError("row_ends", rowCount().value(), this.rowEnds.size());
            for (int i = 0; i < this.rowEnds.size(); i++) {
                if (!Objects.equals(this.rowEnds.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("row_ends", _root(), this.rowEnds.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.rowEnds.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("row_ends", this, this.rowEnds.get(((Number) (i)).intValue())._parent());
            }
            if (_enabledRowTableData) {
                if (!Objects.equals(this.rowTableData._root(), _root()))
                    throw new ConsistencyError("row_table_data", _root(), this.rowTableData._root());
                if (!Objects.equals(this.rowTableData._parent(), this))
                    throw new ConsistencyError("row_table_data", this, this.rowTableData._parent());
                if (!Objects.equals(this.rowTableData.rowEnds(), rowEnds()))
                    throw new ConsistencyError("row_table_data", rowEnds(), this.rowTableData.rowEnds());
            }
            _dirty = false;
        }
        private Integer payloadPos;

        /**
         * Start offset of zlib_row_payload inside this section_body stream.
         */
        public Integer payloadPos() {
            if (this.payloadPos != null)
                return this.payloadPos;
            this.payloadPos = ((Number) (((Number) (_io().size())).longValue() - ((Number) (zlibRowPayload().length)).longValue())).intValue();
            return this.payloadPos;
        }
        public void _invalidatePayloadPos() { this.payloadPos = null; }
        private RowTable rowTableData;
        private boolean _shouldWriteRowTableData = false;
        private boolean _enabledRowTableData = true;

        /**
         * Inflated per-row slices of LE u16 directed_keys[] slot indices (0x103b02d0).
         */
        public RowTable rowTableData() {
            if (_shouldWriteRowTableData)
                _writeRowTableData();
            if (this.rowTableData != null)
                return this.rowTableData;
            if (!_enabledRowTableData)
                return null;
            long _pos = this._io.pos();
            this._io.seek(payloadPos());
            this._raw__raw_rowTableData = this._io.readBytes(zlibRowPayload().length);
            this._raw_rowTableData = KaitaiStream.processZlib(this._raw__raw_rowTableData);
            this.rowTableData_InnerSize = this._raw_rowTableData.length;
            KaitaiStream _io__raw_rowTableData = new ByteBufferKaitaiStream(this._raw_rowTableData);
            this.rowTableData = new RowTable(_io__raw_rowTableData, this, _root, rowEnds());
            this.rowTableData._read();
            this._io.seek(_pos);
            return this.rowTableData;
        }
        public void setRowTableData(RowTable _v) { _dirty = true; rowTableData = _v; }
        public void setRowTableData_Enabled(boolean _v) { _dirty = true; _enabledRowTableData = _v; }

        private void _writeRowTableData() {
            _shouldWriteRowTableData = false;
            long _pos = this._io.pos();
            this._io.seek(payloadPos());
            final KaitaiStream _io__raw_rowTableData = new ByteBufferKaitaiStream(this.rowTableData_InnerSize);
            this._io.addChildStream(_io__raw_rowTableData);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (zlibRowPayload().length));
                final SectionBody _this = this;
                _io__raw_rowTableData.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_rowTableData = _io__raw_rowTableData.toByteArray();
                        _this._raw__raw_rowTableData = KaitaiStream.unprocessZlib(_this._raw_rowTableData);
                        if (_this._raw__raw_rowTableData.length != zlibRowPayload().length)
                            throw new ConsistencyError("raw(row_table_data)", zlibRowPayload().length, _this._raw__raw_rowTableData.length);
                        parent.writeBytes(_this._raw__raw_rowTableData);
                    }
                });
            }
            this.rowTableData._write_Seq(_io__raw_rowTableData);
            this._io.seek(_pos);
        }
        private int graphRecordCount;
        private int directedKeyCount;
        private List<DirectedKey> directedKeys;
        private List<Long> graphRecords;
        private Bigend128U rowCount;
        private List<U3Le> rowEnds;
        private byte[] zlibRowPayload;
        private LmoreShortcutsIndex _root;
        private LmoreShortcutsIndex.IndexSection _parent;
        private byte[] _raw_rowTableData;
        private int rowTableData_InnerSize;
        private byte[] _raw__raw_rowTableData;
        public int graphRecordCount() { return graphRecordCount; }
        public void setGraphRecordCount(int _v) { _dirty = true; graphRecordCount = _v; }
        public int directedKeyCount() { return directedKeyCount; }
        public void setDirectedKeyCount(int _v) { _dirty = true; directedKeyCount = _v; }
        public List<DirectedKey> directedKeys() { return directedKeys; }
        public void setDirectedKeys(List<DirectedKey> _v) { _dirty = true; directedKeys = _v; }
        public List<Long> graphRecords() { return graphRecords; }
        public void setGraphRecords(List<Long> _v) { _dirty = true; graphRecords = _v; }
        public Bigend128U rowCount() { return rowCount; }
        public void setRowCount(Bigend128U _v) { _dirty = true; rowCount = _v; }
        public List<U3Le> rowEnds() { return rowEnds; }
        public void setRowEnds(List<U3Le> _v) { _dirty = true; rowEnds = _v; }

        /**
         * Zlib stream expanding to little-endian u16 directed_keys dictionary indices.
         */
        public byte[] zlibRowPayload() { return zlibRowPayload; }
        public void setZlibRowPayload(byte[] _v) { _dirty = true; zlibRowPayload = _v; }
        public LmoreShortcutsIndex _root() { return _root; }
        public void set_root(LmoreShortcutsIndex _v) { _dirty = true; _root = _v; }
        public LmoreShortcutsIndex.IndexSection _parent() { return _parent; }
        public void set_parent(LmoreShortcutsIndex.IndexSection _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_rowTableData() { return _raw_rowTableData; }
        public void set_raw_RowTableData(byte[] _v) { _dirty = true; _raw_rowTableData = _v; }
        public int rowTableData_InnerSize() { return rowTableData_InnerSize; }
        public void setRowTableData_InnerSize(int _v) { _dirty = true; rowTableData_InnerSize = _v; }
        public byte[] _raw__raw_rowTableData() { return _raw__raw_rowTableData; }
        public void set_raw__raw_RowTableData(byte[] _v) { _dirty = true; _raw__raw_rowTableData = _v; }
    }
    public static class U3Le extends KaitaiStruct.ReadWrite {
        public static U3Le fromFile(String fileName) throws IOException {
            return new U3Le(new ByteBufferKaitaiStream(fileName));
        }
        public U3Le() {
            this(null, null, null);
        }

        public U3Le(KaitaiStream _io) {
            this(_io, null, null);
        }

        public U3Le(KaitaiStream _io, LmoreShortcutsIndex.SectionBody _parent) {
            this(_io, _parent, null);
        }

        public U3Le(KaitaiStream _io, LmoreShortcutsIndex.SectionBody _parent, LmoreShortcutsIndex _root) {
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
        private Integer value;
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) ((((Number) (b0())).longValue() | ((Number) (b1())).longValue() << 8) | ((Number) (b2())).longValue() << 16)).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private int b0;
        private int b1;
        private int b2;
        private LmoreShortcutsIndex _root;
        private LmoreShortcutsIndex.SectionBody _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public int b1() { return b1; }
        public void setB1(int _v) { _dirty = true; b1 = _v; }
        public int b2() { return b2; }
        public void setB2(int _v) { _dirty = true; b2 = _v; }
        public LmoreShortcutsIndex _root() { return _root; }
        public void set_root(LmoreShortcutsIndex _v) { _dirty = true; _root = _v; }
        public LmoreShortcutsIndex.SectionBody _parent() { return _parent; }
        public void set_parent(LmoreShortcutsIndex.SectionBody _v) { _dirty = true; _parent = _v; }
    }
    private Integer dirEnd;
    public Integer dirEnd() {
        if (this.dirEnd != null)
            return this.dirEnd;
        this.dirEnd = ((Number) (4 + sectionCount() * 8)).intValue();
        return this.dirEnd;
    }
    public void _invalidateDirEnd() { this.dirEnd = null; }
    private long sectionCount;
    private List<Long> startCodes;
    private List<Long> cumulativeEnds;
    private List<IndexSection> sections;
    private LmoreShortcutsIndex _root;
    private KaitaiStruct.ReadWrite _parent;
    public long sectionCount() { return sectionCount; }
    public void setSectionCount(long _v) { _dirty = true; sectionCount = _v; }
    public List<Long> startCodes() { return startCodes; }
    public void setStartCodes(List<Long> _v) { _dirty = true; startCodes = _v; }

    /**
     * Byte end of each section measured relative to the end of this outer directory.
     */
    public List<Long> cumulativeEnds() { return cumulativeEnds; }
    public void setCumulativeEnds(List<Long> _v) { _dirty = true; cumulativeEnds = _v; }
    public List<IndexSection> sections() { return sections; }
    public void setSections(List<IndexSection> _v) { _dirty = true; sections = _v; }
    public LmoreShortcutsIndex _root() { return _root; }
    public void set_root(LmoreShortcutsIndex _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
