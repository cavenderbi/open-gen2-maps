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
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Global shared lookup container loaded by NavMapPluginMyGlobal.dll 0x103a0d88
 * (0x50-byte header, 10 sections) into singleton 0x10955100 (getter 0x103b4df4,
 * generic indexed slice accessor 0x103addc4). Sections 0..7 are offset-indexed;
 * sections 8..9 are fixed-stride (2 and 3 bytes/rec).
 * Older NavMapPluginMyEarly.dll 0x1030c7a8 loads a 9-section container
 * (0x48-byte header) into 0x10677f60 (getter 0x1031d508, accessor 0x1031678c):
 * sections 0..6 offset-indexed, section 7 stride-2 (attr_flags, MyGlobal sec 8),
 * section 8 stride-3 (endpoint_classes, MyGlobal sec 9), with no road shields.
 * Contains 10 sections:
 *   0: Timezone rules (s2 utc_offset_min, s1 dst_delta_min, optional calendar AST)
 *   1: Calendar predicate expression trees (0x103b4904 / 0x103ba8f0 / 0x103b0e74)
 *   2: Directional speed strings (<v>%VD=..., parsed by 0x105b0d1c)
 *   3: Literal / transliteration language codes (ENG, CHI, PYN, ...)
 *   4: Vocal / TTS language codes (SPM, ENU, FRC)
 *   5: Admin-tail slot schemas (19 bytes/rec, slots 0..17 + sec6 flag)
 *   6: Postal-tail slot triple schemas (6 bytes/rec, slots 18..20)
 *   7: Road-shield family keys (01CCCSSSSSS, MyGlobal only; absent in MyEarly)
 *   8: Road attribute flag table (u2 bitfields; MyEarly sec 7)
 *   9: Compressed shortcut endpoint class table (3 bytes/rec; MyEarly sec 8)
 */
public class LmoreCommonData extends KaitaiStruct.ReadWrite {
    public static LmoreCommonData fromFile(String fileName) throws IOException {
        return new LmoreCommonData(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreCommonData() {
        this(null, null, null);
    }

    public LmoreCommonData(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreCommonData(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreCommonData(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreCommonData _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.sectionHeaders = new ArrayList<SectionHdr>();
        for (int i = 0; i < 10; i++) {
            SectionHdr _t_sectionHeaders = new SectionHdr(this._io, this, _root);
            try {
                _t_sectionHeaders._read();
            } finally {
                this.sectionHeaders.add(_t_sectionHeaders);
            }
        }
        this._raw_section0Raw = this._io.readBytes(sectionHeaders().get(((int) 0)).lenBytes());
        KaitaiStream _io__raw_section0Raw = new ByteBufferKaitaiStream(this._raw_section0Raw);
        this.section0Raw = new Sec0TimeRules(_io__raw_section0Raw, this, _root, sectionHeaders().get(((int) 0)).count());
        this.section0Raw._read();
        this._raw_section1Raw = this._io.readBytes(sectionHeaders().get(((int) 1)).lenBytes());
        KaitaiStream _io__raw_section1Raw = new ByteBufferKaitaiStream(this._raw_section1Raw);
        this.section1Raw = new Sec1Calendars(_io__raw_section1Raw, this, _root, sectionHeaders().get(((int) 1)).count());
        this.section1Raw._read();
        this._raw_section2Raw = this._io.readBytes(sectionHeaders().get(((int) 2)).lenBytes());
        KaitaiStream _io__raw_section2Raw = new ByteBufferKaitaiStream(this._raw_section2Raw);
        this.section2Raw = new Sec2SpeedTable(_io__raw_section2Raw, this, _root, sectionHeaders().get(((int) 2)).count());
        this.section2Raw._read();
        this._raw_section3Raw = this._io.readBytes(sectionHeaders().get(((int) 3)).lenBytes());
        KaitaiStream _io__raw_section3Raw = new ByteBufferKaitaiStream(this._raw_section3Raw);
        this.section3Raw = new SecLangTable(_io__raw_section3Raw, this, _root, sectionHeaders().get(((int) 3)).count());
        this.section3Raw._read();
        this._raw_section4Raw = this._io.readBytes(sectionHeaders().get(((int) 4)).lenBytes());
        KaitaiStream _io__raw_section4Raw = new ByteBufferKaitaiStream(this._raw_section4Raw);
        this.section4Raw = new SecLangTable(_io__raw_section4Raw, this, _root, sectionHeaders().get(((int) 4)).count());
        this.section4Raw._read();
        this._raw_section5Raw = this._io.readBytes(sectionHeaders().get(((int) 5)).lenBytes());
        KaitaiStream _io__raw_section5Raw = new ByteBufferKaitaiStream(this._raw_section5Raw);
        this.section5Raw = new Sec5AdminSchemas(_io__raw_section5Raw, this, _root, sectionHeaders().get(((int) 5)).count());
        this.section5Raw._read();
        this._raw_section6Raw = this._io.readBytes(sectionHeaders().get(((int) 6)).lenBytes());
        KaitaiStream _io__raw_section6Raw = new ByteBufferKaitaiStream(this._raw_section6Raw);
        this.section6Raw = new Sec6PostalSchemas(_io__raw_section6Raw, this, _root, sectionHeaders().get(((int) 6)).count());
        this.section6Raw._read();
        this._raw_section7Raw = this._io.readBytes(sectionHeaders().get(((int) 7)).lenBytes());
        KaitaiStream _io__raw_section7Raw = new ByteBufferKaitaiStream(this._raw_section7Raw);
        this.section7Raw = new Sec7RoadShields(_io__raw_section7Raw, this, _root, sectionHeaders().get(((int) 7)).count());
        this.section7Raw._read();
        this._raw_section8Raw = this._io.readBytes(sectionHeaders().get(((int) 8)).lenBytes());
        KaitaiStream _io__raw_section8Raw = new ByteBufferKaitaiStream(this._raw_section8Raw);
        this.section8Raw = new Sec8AttrFlags(_io__raw_section8Raw, this, _root, sectionHeaders().get(((int) 8)).count());
        this.section8Raw._read();
        this._raw_section9Raw = this._io.readBytes(sectionHeaders().get(((int) 9)).lenBytes());
        KaitaiStream _io__raw_section9Raw = new ByteBufferKaitaiStream(this._raw_section9Raw);
        this.section9Raw = new Sec9EndpointClasses(_io__raw_section9Raw, this, _root, sectionHeaders().get(((int) 9)).count());
        this.section9Raw._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.sectionHeaders.size(); i++) {
            this.sectionHeaders.get(((Number) (i)).intValue())._fetchInstances();
        }
        this.section0Raw._fetchInstances();
        this.section1Raw._fetchInstances();
        this.section2Raw._fetchInstances();
        this.section3Raw._fetchInstances();
        this.section4Raw._fetchInstances();
        this.section5Raw._fetchInstances();
        this.section6Raw._fetchInstances();
        this.section7Raw._fetchInstances();
        this.section8Raw._fetchInstances();
        this.section9Raw._fetchInstances();
    }

    public void _write_Seq() {
        _assertNotDirty();
        for (int i = 0; i < this.sectionHeaders.size(); i++) {
            this.sectionHeaders.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
        final KaitaiStream _io__raw_section0Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 0)).lenBytes());
        this._io.addChildStream(_io__raw_section0Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 0)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section0Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section0Raw = _io__raw_section0Raw.toByteArray();
                    if (_this._raw_section0Raw.length != sectionHeaders().get(((int) 0)).lenBytes())
                        throw new ConsistencyError("raw(section_0_raw)", sectionHeaders().get(((int) 0)).lenBytes(), _this._raw_section0Raw.length);
                    parent.writeBytes(_this._raw_section0Raw);
                }
            });
        }
        this.section0Raw._write_Seq(_io__raw_section0Raw);
        final KaitaiStream _io__raw_section1Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 1)).lenBytes());
        this._io.addChildStream(_io__raw_section1Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 1)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section1Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section1Raw = _io__raw_section1Raw.toByteArray();
                    if (_this._raw_section1Raw.length != sectionHeaders().get(((int) 1)).lenBytes())
                        throw new ConsistencyError("raw(section_1_raw)", sectionHeaders().get(((int) 1)).lenBytes(), _this._raw_section1Raw.length);
                    parent.writeBytes(_this._raw_section1Raw);
                }
            });
        }
        this.section1Raw._write_Seq(_io__raw_section1Raw);
        final KaitaiStream _io__raw_section2Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 2)).lenBytes());
        this._io.addChildStream(_io__raw_section2Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 2)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section2Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section2Raw = _io__raw_section2Raw.toByteArray();
                    if (_this._raw_section2Raw.length != sectionHeaders().get(((int) 2)).lenBytes())
                        throw new ConsistencyError("raw(section_2_raw)", sectionHeaders().get(((int) 2)).lenBytes(), _this._raw_section2Raw.length);
                    parent.writeBytes(_this._raw_section2Raw);
                }
            });
        }
        this.section2Raw._write_Seq(_io__raw_section2Raw);
        final KaitaiStream _io__raw_section3Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 3)).lenBytes());
        this._io.addChildStream(_io__raw_section3Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 3)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section3Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section3Raw = _io__raw_section3Raw.toByteArray();
                    if (_this._raw_section3Raw.length != sectionHeaders().get(((int) 3)).lenBytes())
                        throw new ConsistencyError("raw(section_3_raw)", sectionHeaders().get(((int) 3)).lenBytes(), _this._raw_section3Raw.length);
                    parent.writeBytes(_this._raw_section3Raw);
                }
            });
        }
        this.section3Raw._write_Seq(_io__raw_section3Raw);
        final KaitaiStream _io__raw_section4Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 4)).lenBytes());
        this._io.addChildStream(_io__raw_section4Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 4)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section4Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section4Raw = _io__raw_section4Raw.toByteArray();
                    if (_this._raw_section4Raw.length != sectionHeaders().get(((int) 4)).lenBytes())
                        throw new ConsistencyError("raw(section_4_raw)", sectionHeaders().get(((int) 4)).lenBytes(), _this._raw_section4Raw.length);
                    parent.writeBytes(_this._raw_section4Raw);
                }
            });
        }
        this.section4Raw._write_Seq(_io__raw_section4Raw);
        final KaitaiStream _io__raw_section5Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 5)).lenBytes());
        this._io.addChildStream(_io__raw_section5Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 5)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section5Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section5Raw = _io__raw_section5Raw.toByteArray();
                    if (_this._raw_section5Raw.length != sectionHeaders().get(((int) 5)).lenBytes())
                        throw new ConsistencyError("raw(section_5_raw)", sectionHeaders().get(((int) 5)).lenBytes(), _this._raw_section5Raw.length);
                    parent.writeBytes(_this._raw_section5Raw);
                }
            });
        }
        this.section5Raw._write_Seq(_io__raw_section5Raw);
        final KaitaiStream _io__raw_section6Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 6)).lenBytes());
        this._io.addChildStream(_io__raw_section6Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 6)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section6Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section6Raw = _io__raw_section6Raw.toByteArray();
                    if (_this._raw_section6Raw.length != sectionHeaders().get(((int) 6)).lenBytes())
                        throw new ConsistencyError("raw(section_6_raw)", sectionHeaders().get(((int) 6)).lenBytes(), _this._raw_section6Raw.length);
                    parent.writeBytes(_this._raw_section6Raw);
                }
            });
        }
        this.section6Raw._write_Seq(_io__raw_section6Raw);
        final KaitaiStream _io__raw_section7Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 7)).lenBytes());
        this._io.addChildStream(_io__raw_section7Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 7)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section7Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section7Raw = _io__raw_section7Raw.toByteArray();
                    if (_this._raw_section7Raw.length != sectionHeaders().get(((int) 7)).lenBytes())
                        throw new ConsistencyError("raw(section_7_raw)", sectionHeaders().get(((int) 7)).lenBytes(), _this._raw_section7Raw.length);
                    parent.writeBytes(_this._raw_section7Raw);
                }
            });
        }
        this.section7Raw._write_Seq(_io__raw_section7Raw);
        final KaitaiStream _io__raw_section8Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 8)).lenBytes());
        this._io.addChildStream(_io__raw_section8Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 8)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section8Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section8Raw = _io__raw_section8Raw.toByteArray();
                    if (_this._raw_section8Raw.length != sectionHeaders().get(((int) 8)).lenBytes())
                        throw new ConsistencyError("raw(section_8_raw)", sectionHeaders().get(((int) 8)).lenBytes(), _this._raw_section8Raw.length);
                    parent.writeBytes(_this._raw_section8Raw);
                }
            });
        }
        this.section8Raw._write_Seq(_io__raw_section8Raw);
        final KaitaiStream _io__raw_section9Raw = new ByteBufferKaitaiStream(sectionHeaders().get(((int) 9)).lenBytes());
        this._io.addChildStream(_io__raw_section9Raw);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (sectionHeaders().get(((int) 9)).lenBytes()));
            final LmoreCommonData _this = this;
            _io__raw_section9Raw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_section9Raw = _io__raw_section9Raw.toByteArray();
                    if (_this._raw_section9Raw.length != sectionHeaders().get(((int) 9)).lenBytes())
                        throw new ConsistencyError("raw(section_9_raw)", sectionHeaders().get(((int) 9)).lenBytes(), _this._raw_section9Raw.length);
                    parent.writeBytes(_this._raw_section9Raw);
                }
            });
        }
        this.section9Raw._write_Seq(_io__raw_section9Raw);
    }

    public void _check() {
        if (this.sectionHeaders.size() != 10)
            throw new ConsistencyError("section_headers", 10, this.sectionHeaders.size());
        for (int i = 0; i < this.sectionHeaders.size(); i++) {
            if (!Objects.equals(this.sectionHeaders.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("section_headers", _root(), this.sectionHeaders.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.sectionHeaders.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("section_headers", this, this.sectionHeaders.get(((Number) (i)).intValue())._parent());
        }
        if (!Objects.equals(this.section0Raw._root(), _root()))
            throw new ConsistencyError("section_0_raw", _root(), this.section0Raw._root());
        if (!Objects.equals(this.section0Raw._parent(), this))
            throw new ConsistencyError("section_0_raw", this, this.section0Raw._parent());
        if (this.section0Raw.numEntries() != sectionHeaders().get(((int) 0)).count())
            throw new ConsistencyError("section_0_raw", sectionHeaders().get(((int) 0)).count(), this.section0Raw.numEntries());
        if (!Objects.equals(this.section1Raw._root(), _root()))
            throw new ConsistencyError("section_1_raw", _root(), this.section1Raw._root());
        if (!Objects.equals(this.section1Raw._parent(), this))
            throw new ConsistencyError("section_1_raw", this, this.section1Raw._parent());
        if (this.section1Raw.numEntries() != sectionHeaders().get(((int) 1)).count())
            throw new ConsistencyError("section_1_raw", sectionHeaders().get(((int) 1)).count(), this.section1Raw.numEntries());
        if (!Objects.equals(this.section2Raw._root(), _root()))
            throw new ConsistencyError("section_2_raw", _root(), this.section2Raw._root());
        if (!Objects.equals(this.section2Raw._parent(), this))
            throw new ConsistencyError("section_2_raw", this, this.section2Raw._parent());
        if (this.section2Raw.numEntries() != sectionHeaders().get(((int) 2)).count())
            throw new ConsistencyError("section_2_raw", sectionHeaders().get(((int) 2)).count(), this.section2Raw.numEntries());
        if (!Objects.equals(this.section3Raw._root(), _root()))
            throw new ConsistencyError("section_3_raw", _root(), this.section3Raw._root());
        if (!Objects.equals(this.section3Raw._parent(), this))
            throw new ConsistencyError("section_3_raw", this, this.section3Raw._parent());
        if (this.section3Raw.numEntries() != sectionHeaders().get(((int) 3)).count())
            throw new ConsistencyError("section_3_raw", sectionHeaders().get(((int) 3)).count(), this.section3Raw.numEntries());
        if (!Objects.equals(this.section4Raw._root(), _root()))
            throw new ConsistencyError("section_4_raw", _root(), this.section4Raw._root());
        if (!Objects.equals(this.section4Raw._parent(), this))
            throw new ConsistencyError("section_4_raw", this, this.section4Raw._parent());
        if (this.section4Raw.numEntries() != sectionHeaders().get(((int) 4)).count())
            throw new ConsistencyError("section_4_raw", sectionHeaders().get(((int) 4)).count(), this.section4Raw.numEntries());
        if (!Objects.equals(this.section5Raw._root(), _root()))
            throw new ConsistencyError("section_5_raw", _root(), this.section5Raw._root());
        if (!Objects.equals(this.section5Raw._parent(), this))
            throw new ConsistencyError("section_5_raw", this, this.section5Raw._parent());
        if (this.section5Raw.numEntries() != sectionHeaders().get(((int) 5)).count())
            throw new ConsistencyError("section_5_raw", sectionHeaders().get(((int) 5)).count(), this.section5Raw.numEntries());
        if (!Objects.equals(this.section6Raw._root(), _root()))
            throw new ConsistencyError("section_6_raw", _root(), this.section6Raw._root());
        if (!Objects.equals(this.section6Raw._parent(), this))
            throw new ConsistencyError("section_6_raw", this, this.section6Raw._parent());
        if (this.section6Raw.numEntries() != sectionHeaders().get(((int) 6)).count())
            throw new ConsistencyError("section_6_raw", sectionHeaders().get(((int) 6)).count(), this.section6Raw.numEntries());
        if (!Objects.equals(this.section7Raw._root(), _root()))
            throw new ConsistencyError("section_7_raw", _root(), this.section7Raw._root());
        if (!Objects.equals(this.section7Raw._parent(), this))
            throw new ConsistencyError("section_7_raw", this, this.section7Raw._parent());
        if (this.section7Raw.numEntries() != sectionHeaders().get(((int) 7)).count())
            throw new ConsistencyError("section_7_raw", sectionHeaders().get(((int) 7)).count(), this.section7Raw.numEntries());
        if (!Objects.equals(this.section8Raw._root(), _root()))
            throw new ConsistencyError("section_8_raw", _root(), this.section8Raw._root());
        if (!Objects.equals(this.section8Raw._parent(), this))
            throw new ConsistencyError("section_8_raw", this, this.section8Raw._parent());
        if (this.section8Raw.numEntries() != sectionHeaders().get(((int) 8)).count())
            throw new ConsistencyError("section_8_raw", sectionHeaders().get(((int) 8)).count(), this.section8Raw.numEntries());
        if (!Objects.equals(this.section9Raw._root(), _root()))
            throw new ConsistencyError("section_9_raw", _root(), this.section9Raw._root());
        if (!Objects.equals(this.section9Raw._parent(), this))
            throw new ConsistencyError("section_9_raw", this, this.section9Raw._parent());
        if (this.section9Raw.numEntries() != sectionHeaders().get(((int) 9)).count())
            throw new ConsistencyError("section_9_raw", sectionHeaders().get(((int) 9)).count(), this.section9Raw.numEntries());
        _dirty = false;
    }
    public static class AdminSchema extends KaitaiStruct.ReadWrite {
        public static AdminSchema fromFile(String fileName) throws IOException {
            return new AdminSchema(new ByteBufferKaitaiStream(fileName));
        }
        public AdminSchema() {
            this(null, null, null);
        }

        public AdminSchema(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AdminSchema(KaitaiStream _io, LmoreCommonData.Sec5AdminSchemas _parent) {
            this(_io, _parent, null);
        }

        public AdminSchema(KaitaiStream _io, LmoreCommonData.Sec5AdminSchemas _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.slotCounts = new ArrayList<Integer>();
            for (int i = 0; i < 18; i++) {
                this.slotCounts.add(this._io.readU1());
            }
            this.sec6Flag = this._io.readS1();
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.slotCounts.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.slotCounts.size(); i++) {
                this._io.writeU1(this.slotCounts.get(((Number) (i)).intValue()));
            }
            this._io.writeS1(this.sec6Flag);
        }

        public void _check() {
            if (this.slotCounts.size() != 18)
                throw new ConsistencyError("slot_counts", 18, this.slotCounts.size());
            for (int i = 0; i < this.slotCounts.size(); i++) {
            }
            _dirty = false;
        }
        private List<Integer> slotCounts;
        private byte sec6Flag;
        private LmoreCommonData _root;
        private LmoreCommonData.Sec5AdminSchemas _parent;
        public List<Integer> slotCounts() { return slotCounts; }
        public void setSlotCounts(List<Integer> _v) { _dirty = true; slotCounts = _v; }
        public byte sec6Flag() { return sec6Flag; }
        public void setSec6Flag(byte _v) { _dirty = true; sec6Flag = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData.Sec5AdminSchemas _parent() { return _parent; }
        public void set_parent(LmoreCommonData.Sec5AdminSchemas _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 8 road attribute flag table (MyGlobal.dll 0x103c8bcc on
     * globalCategoryTable+0x60; MyEarly.dll section 7 at 0x103338ec/0x1033390c on
     * globalCategoryTable+0x54).
     */
    public static class AttrFlagEntry extends KaitaiStruct.ReadWrite {
        public static AttrFlagEntry fromFile(String fileName) throws IOException {
            return new AttrFlagEntry(new ByteBufferKaitaiStream(fileName));
        }
        public AttrFlagEntry() {
            this(null, null, null);
        }

        public AttrFlagEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AttrFlagEntry(KaitaiStream _io, LmoreCommonData.Sec8AttrFlags _parent) {
            this(_io, _parent, null);
        }

        public AttrFlagEntry(KaitaiStream _io, LmoreCommonData.Sec8AttrFlags _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.raw = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.raw);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer aRoadType;
        public Integer aRoadType() {
            if (this.aRoadType != null)
                return this.aRoadType;
            this.aRoadType = ((Number) (raw() & 15)).intValue();
            return this.aRoadType;
        }
        public void _invalidateARoadType() { this.aRoadType = null; }
        private Integer bSubType;
        public Integer bSubType() {
            if (this.bSubType != null)
                return this.bSubType;
            this.bSubType = ((Number) (raw() >> 4 & 15)).intValue();
            return this.bSubType;
        }
        public void _invalidateBSubType() { this.bSubType = null; }
        private Integer cField;
        public Integer cField() {
            if (this.cField != null)
                return this.cField;
            this.cField = ((Number) (raw() >> 8 & 7)).intValue();
            return this.cField;
        }
        public void _invalidateCField() { this.cField = null; }
        private Integer dField;
        public Integer dField() {
            if (this.dField != null)
                return this.dField;
            this.dField = ((Number) (raw() >> 12 & 3)).intValue();
            return this.dField;
        }
        public void _invalidateDField() { this.dField = null; }
        private Integer eDead;
        public Integer eDead() {
            if (this.eDead != null)
                return this.eDead;
            this.eDead = ((Number) (raw() >> 14 & 1)).intValue();
            return this.eDead;
        }
        public void _invalidateEDead() { this.eDead = null; }
        private Integer hasExtendedData;
        public Integer hasExtendedData() {
            if (this.hasExtendedData != null)
                return this.hasExtendedData;
            this.hasExtendedData = ((Number) (raw() >> 15 & 1)).intValue();
            return this.hasExtendedData;
        }
        public void _invalidateHasExtendedData() { this.hasExtendedData = null; }
        private Integer rawBit11;
        public Integer rawBit11() {
            if (this.rawBit11 != null)
                return this.rawBit11;
            this.rawBit11 = ((Number) (raw() >> 11 & 1)).intValue();
            return this.rawBit11;
        }
        public void _invalidateRawBit11() { this.rawBit11 = null; }
        private int raw;
        private LmoreCommonData _root;
        private LmoreCommonData.Sec8AttrFlags _parent;
        public int raw() { return raw; }
        public void setRaw(int _v) { _dirty = true; raw = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData.Sec8AttrFlags _parent() { return _parent; }
        public void set_parent(LmoreCommonData.Sec8AttrFlags _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Calendar predicate AST (point 0x103b4904, window 0x103ba8f0, leaf 0x103b0e74,
     * raw read 0x10399a08; field table yMWwdtflhms at 0x1076070c in MyGlobal.dll
     * and 0x10567334 in MyEarly.dll):
     * bits 15..14: 0=LEAF, 1=OR, 2=AND-NOT, 3=AND (supersedes historical
     * 0x40/0xc0/0x80/0x30/0x31/0x33 linear item framing, where 0x30/0x31/0x33
     * were simply leaf hdr high bytes with start_flags=6 (0x3000) and mid-list
     * 0x30/0x28/0x40 items were leaves using bits w+t (0x028) or f (0x040),
     * while 0x40/0x80/0xc0 were OR/AND-NOT/AND binary node headers).
     * Non-leaf encodes 14-bit left-child byte length (bits 13..0).
     * Leaf has start_mask (u2be), popcnt(start_mask & 0x7ff) signed bytes
     * over field table yMWwdtflhms, dur_mask (u2be), and popcnt(dur_mask & 0x7ff)
     * signed bytes (relative unless dur_mask bit 12 / 0x1000 is set).
     * Parses 100% of section 0 and section 1 across A4, A12, F11, and K8.
     */
    public static class CalendarNode extends KaitaiStruct.ReadWrite {
        public static CalendarNode fromFile(String fileName) throws IOException {
            return new CalendarNode(new ByteBufferKaitaiStream(fileName));
        }
        public CalendarNode() {
            this(null, null, null);
        }

        public CalendarNode(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CalendarNode(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public CalendarNode(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.hdr = this._io.readU2be();
            if (opType() == 0) {
                this.startFields = new ArrayList<Byte>();
                for (int i = 0; i < ((((((((((hdr() & 1) + (hdr() >> 1 & 1)) + (hdr() >> 2 & 1)) + (hdr() >> 3 & 1)) + (hdr() >> 4 & 1)) + (hdr() >> 5 & 1)) + (hdr() >> 6 & 1)) + (hdr() >> 7 & 1)) + (hdr() >> 8 & 1)) + (hdr() >> 9 & 1)) + (hdr() >> 10 & 1); i++) {
                    this.startFields.add(this._io.readS1());
                }
            }
            if (opType() == 0) {
                this.durMask = this._io.readU2be();
            }
            if (opType() == 0) {
                this.durFields = new ArrayList<Byte>();
                for (int i = 0; i < ((((((((((durMask() & 1) + (durMask() >> 1 & 1)) + (durMask() >> 2 & 1)) + (durMask() >> 3 & 1)) + (durMask() >> 4 & 1)) + (durMask() >> 5 & 1)) + (durMask() >> 6 & 1)) + (durMask() >> 7 & 1)) + (durMask() >> 8 & 1)) + (durMask() >> 9 & 1)) + (durMask() >> 10 & 1); i++) {
                    this.durFields.add(this._io.readS1());
                }
            }
            if (opType() != 0) {
                this._raw_left = this._io.readBytes(leftLen());
                KaitaiStream _io__raw_left = new ByteBufferKaitaiStream(this._raw_left);
                this.left = new CalendarNode(_io__raw_left, this, _root);
                this.left._read();
            }
            if (opType() != 0) {
                this._raw_right = this._io.readBytesFull();
                KaitaiStream _io__raw_right = new ByteBufferKaitaiStream(this._raw_right);
                this.right = new CalendarNode(_io__raw_right, this, _root);
                this.right._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (opType() == 0) {
                for (int i = 0; i < this.startFields.size(); i++) {
                }
            }
            if (opType() == 0) {
            }
            if (opType() == 0) {
                for (int i = 0; i < this.durFields.size(); i++) {
                }
            }
            if (opType() != 0) {
                this.left._fetchInstances();
            }
            if (opType() != 0) {
                this.right._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2be(this.hdr);
            if (opType() == 0) {
                for (int i = 0; i < this.startFields.size(); i++) {
                    this._io.writeS1(this.startFields.get(((Number) (i)).intValue()));
                }
            }
            if (opType() == 0) {
                this._io.writeU2be(this.durMask);
            }
            if (opType() == 0) {
                for (int i = 0; i < this.durFields.size(); i++) {
                    this._io.writeS1(this.durFields.get(((Number) (i)).intValue()));
                }
            }
            if (opType() != 0) {
                final KaitaiStream _io__raw_left = new ByteBufferKaitaiStream(leftLen());
                this._io.addChildStream(_io__raw_left);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (leftLen()));
                    final CalendarNode _this = this;
                    _io__raw_left.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_left = _io__raw_left.toByteArray();
                            if (_this._raw_left.length != leftLen())
                                throw new ConsistencyError("raw(left)", leftLen(), _this._raw_left.length);
                            parent.writeBytes(_this._raw_left);
                        }
                    });
                }
                this.left._write_Seq(_io__raw_left);
            }
            if (opType() != 0) {
                final KaitaiStream _io__raw_right = new ByteBufferKaitaiStream(this._io.size() - this._io.pos());
                this._io.addChildStream(_io__raw_right);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (this._io.size() - this._io.pos()));
                    final CalendarNode _this = this;
                    _io__raw_right.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_right = _io__raw_right.toByteArray();
                            parent.writeBytes(_this._raw_right);
                            if (!(parent.isEof()))
                                throw new ConsistencyError("raw(right)", 0, parent.size() - parent.pos());
                        }
                    });
                }
                this.right._write_Seq(_io__raw_right);
            }
        }

        public void _check() {
            if (opType() == 0) {
                if (this.startFields.size() != ((((((((((hdr() & 1) + (hdr() >> 1 & 1)) + (hdr() >> 2 & 1)) + (hdr() >> 3 & 1)) + (hdr() >> 4 & 1)) + (hdr() >> 5 & 1)) + (hdr() >> 6 & 1)) + (hdr() >> 7 & 1)) + (hdr() >> 8 & 1)) + (hdr() >> 9 & 1)) + (hdr() >> 10 & 1))
                    throw new ConsistencyError("start_fields", ((((((((((hdr() & 1) + (hdr() >> 1 & 1)) + (hdr() >> 2 & 1)) + (hdr() >> 3 & 1)) + (hdr() >> 4 & 1)) + (hdr() >> 5 & 1)) + (hdr() >> 6 & 1)) + (hdr() >> 7 & 1)) + (hdr() >> 8 & 1)) + (hdr() >> 9 & 1)) + (hdr() >> 10 & 1), this.startFields.size());
                for (int i = 0; i < this.startFields.size(); i++) {
                }
            }
            if (opType() == 0) {
            }
            if (opType() == 0) {
                if (this.durFields.size() != ((((((((((durMask() & 1) + (durMask() >> 1 & 1)) + (durMask() >> 2 & 1)) + (durMask() >> 3 & 1)) + (durMask() >> 4 & 1)) + (durMask() >> 5 & 1)) + (durMask() >> 6 & 1)) + (durMask() >> 7 & 1)) + (durMask() >> 8 & 1)) + (durMask() >> 9 & 1)) + (durMask() >> 10 & 1))
                    throw new ConsistencyError("dur_fields", ((((((((((durMask() & 1) + (durMask() >> 1 & 1)) + (durMask() >> 2 & 1)) + (durMask() >> 3 & 1)) + (durMask() >> 4 & 1)) + (durMask() >> 5 & 1)) + (durMask() >> 6 & 1)) + (durMask() >> 7 & 1)) + (durMask() >> 8 & 1)) + (durMask() >> 9 & 1)) + (durMask() >> 10 & 1), this.durFields.size());
                for (int i = 0; i < this.durFields.size(); i++) {
                }
            }
            if (opType() != 0) {
                if (!Objects.equals(this.left._root(), _root()))
                    throw new ConsistencyError("left", _root(), this.left._root());
                if (!Objects.equals(this.left._parent(), this))
                    throw new ConsistencyError("left", this, this.left._parent());
            }
            if (opType() != 0) {
                if (!Objects.equals(this.right._root(), _root()))
                    throw new ConsistencyError("right", _root(), this.right._root());
                if (!Objects.equals(this.right._parent(), this))
                    throw new ConsistencyError("right", this, this.right._parent());
            }
            _dirty = false;
        }
        private Integer durFieldMask;

        /**
         * 11-bit yMWwdtflhms field mask for second descriptor.
         */
        public Integer durFieldMask() {
            if (this.durFieldMask != null)
                return this.durFieldMask;
            if (opType() == 0) {
                this.durFieldMask = ((Number) (durMask() & 2047)).intValue();
            }
            return this.durFieldMask;
        }
        public void _invalidateDurFieldMask() { this.durFieldMask = null; }
        private Integer durFlags;

        /**
         * Bits 13..11 of second descriptor (0 on stock relative durations).
         */
        public Integer durFlags() {
            if (this.durFlags != null)
                return this.durFlags;
            if (opType() == 0) {
                this.durFlags = ((Number) (durMask() >> 11 & 7)).intValue();
            }
            return this.durFlags;
        }
        public void _invalidateDurFlags() { this.durFlags = null; }
        private Boolean durIsAbsolute;

        /**
         * True when bit 12 (0x1000) selects absolute end rather than relative offset.
         */
        public Boolean durIsAbsolute() {
            if (this.durIsAbsolute != null)
                return this.durIsAbsolute;
            if (opType() == 0) {
                this.durIsAbsolute = (durMask() >> 11 & 4) != 0;
            }
            return this.durIsAbsolute;
        }
        public void _invalidateDurIsAbsolute() { this.durIsAbsolute = null; }
        private Integer leftLen;
        public Integer leftLen() {
            if (this.leftLen != null)
                return this.leftLen;
            this.leftLen = ((Number) (hdr() & 16383)).intValue();
            return this.leftLen;
        }
        public void _invalidateLeftLen() { this.leftLen = null; }
        private Integer opType;

        /**
         * 0=LEAF, 1=OR, 2=AND_NOT, 3=AND
         */
        public Integer opType() {
            if (this.opType != null)
                return this.opType;
            this.opType = ((Number) (hdr() >> 14 & 3)).intValue();
            return this.opType;
        }
        public void _invalidateOpType() { this.opType = null; }
        private Integer startFieldMask;

        /**
         * 11-bit yMWwdtflhms field mask for start anchor.
         */
        public Integer startFieldMask() {
            if (this.startFieldMask != null)
                return this.startFieldMask;
            if (opType() == 0) {
                this.startFieldMask = ((Number) (hdr() & 2047)).intValue();
            }
            return this.startFieldMask;
        }
        public void _invalidateStartFieldMask() { this.startFieldMask = null; }
        private Integer startFlags;

        /**
         * Bits 13..11 of start descriptor (0x3000 -> 6 on stock leaves; ignored by 0x103b4904).
         */
        public Integer startFlags() {
            if (this.startFlags != null)
                return this.startFlags;
            if (opType() == 0) {
                this.startFlags = ((Number) (hdr() >> 11 & 7)).intValue();
            }
            return this.startFlags;
        }
        public void _invalidateStartFlags() { this.startFlags = null; }
        private int hdr;
        private List<Byte> startFields;
        private Integer durMask;
        private List<Byte> durFields;
        private CalendarNode left;
        private CalendarNode right;
        private LmoreCommonData _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_left;
        private byte[] _raw_right;
        public int hdr() { return hdr; }
        public void setHdr(int _v) { _dirty = true; hdr = _v; }
        public List<Byte> startFields() { return startFields; }
        public void setStartFields(List<Byte> _v) { _dirty = true; startFields = _v; }
        public Integer durMask() { return durMask; }
        public void setDurMask(Integer _v) { _dirty = true; durMask = _v; }
        public List<Byte> durFields() { return durFields; }
        public void setDurFields(List<Byte> _v) { _dirty = true; durFields = _v; }
        public CalendarNode left() { return left; }
        public void setLeft(CalendarNode _v) { _dirty = true; left = _v; }
        public CalendarNode right() { return right; }
        public void setRight(CalendarNode _v) { _dirty = true; right = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_left() { return _raw_left; }
        public void set_raw_Left(byte[] _v) { _dirty = true; _raw_left = _v; }
        public byte[] _raw_right() { return _raw_right; }
        public void set_raw_Right(byte[] _v) { _dirty = true; _raw_right = _v; }
    }

    /**
     * Section 9 compressed shortcut endpoint class entry (3 bytes/rec; MyEarly.dll
     * section 8 at 0x103177d4 on globalCategoryTable+0x60):
     * MyGlobal.dll 0x103aec04 (called from 0x103af688 at 0x103af840) reads two
     * entries via 0x103addc4(globalCategoryTable+0x6c, idx) at 0x103aee3c/0x103aee50
     * and packs ((classA << 16) | classB) into roadObject[0x40..0x43], where
     * class_word = b0 | ((b1 & 0x7f) << 8). Routing adapter 0x103cfb64 unpacks
     * road_type/sub_type/priority/speed_cat from roadObject[0x40..0x43].
     * Neither 0x103aec04 nor 0x103cfb64 (nor MyEarly 0x103177d4) reads bidir
     * (b1 bit 7) or outer_tail_flag (b2, terminal road outer tail-count flag).
     */
    public static class EndpointClassEntry extends KaitaiStruct.ReadWrite {
        public static EndpointClassEntry fromFile(String fileName) throws IOException {
            return new EndpointClassEntry(new ByteBufferKaitaiStream(fileName));
        }
        public EndpointClassEntry() {
            this(null, null, null);
        }

        public EndpointClassEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public EndpointClassEntry(KaitaiStream _io, LmoreCommonData.Sec9EndpointClasses _parent) {
            this(_io, _parent, null);
        }

        public EndpointClassEntry(KaitaiStream _io, LmoreCommonData.Sec9EndpointClasses _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            this.b1 = this._io.readU1();
            this.outerTailFlag = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            this._io.writeU1(this.b1);
            this._io.writeU1(this.outerTailFlag);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer bidir;
        public Integer bidir() {
            if (this.bidir != null)
                return this.bidir;
            this.bidir = ((Number) (b1() >> 7 & 1)).intValue();
            return this.bidir;
        }
        public void _invalidateBidir() { this.bidir = null; }
        private Integer classWord;

        /**
         * 15-bit packed cost-class word stored into roadObject+0x40 by 0x103aec04.
         */
        public Integer classWord() {
            if (this.classWord != null)
                return this.classWord;
            this.classWord = ((Number) (((Number) (b0())).intValue() | ((Number) (b1() & 127)).intValue() << 8)).intValue();
            return this.classWord;
        }
        public void _invalidateClassWord() { this.classWord = null; }
        private Integer priority;
        public Integer priority() {
            if (this.priority != null)
                return this.priority;
            this.priority = ((Number) (b1() >> 4 & 7)).intValue();
            return this.priority;
        }
        public void _invalidatePriority() { this.priority = null; }
        private Integer roadType;
        public Integer roadType() {
            if (this.roadType != null)
                return this.roadType;
            this.roadType = ((Number) (b0() & 15)).intValue();
            return this.roadType;
        }
        public void _invalidateRoadType() { this.roadType = null; }
        private Integer speedCat;
        public Integer speedCat() {
            if (this.speedCat != null)
                return this.speedCat;
            this.speedCat = ((Number) (b1() & 15)).intValue();
            return this.speedCat;
        }
        public void _invalidateSpeedCat() { this.speedCat = null; }
        private Integer subType;
        public Integer subType() {
            if (this.subType != null)
                return this.subType;
            this.subType = ((Number) (b0() >> 4 & 15)).intValue();
            return this.subType;
        }
        public void _invalidateSubType() { this.subType = null; }
        private int b0;
        private int b1;
        private int outerTailFlag;
        private LmoreCommonData _root;
        private LmoreCommonData.Sec9EndpointClasses _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public int b1() { return b1; }
        public void setB1(int _v) { _dirty = true; b1 = _v; }
        public int outerTailFlag() { return outerTailFlag; }
        public void setOuterTailFlag(int _v) { _dirty = true; outerTailFlag = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData.Sec9EndpointClasses _parent() { return _parent; }
        public void set_parent(LmoreCommonData.Sec9EndpointClasses _v) { _dirty = true; _parent = _v; }
    }
    public static class PostalSchema extends KaitaiStruct.ReadWrite {
        public static PostalSchema fromFile(String fileName) throws IOException {
            return new PostalSchema(new ByteBufferKaitaiStream(fileName));
        }
        public PostalSchema() {
            this(null, null, null);
        }

        public PostalSchema(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PostalSchema(KaitaiStream _io, LmoreCommonData.Sec6PostalSchemas _parent) {
            this(_io, _parent, null);
        }

        public PostalSchema(KaitaiStream _io, LmoreCommonData.Sec6PostalSchemas _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.slot18Count = this._io.readU2le();
            this.slot19Count = this._io.readU2le();
            this.slot20Count = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.slot18Count);
            this._io.writeU2le(this.slot19Count);
            this._io.writeU2le(this.slot20Count);
        }

        public void _check() {
            _dirty = false;
        }
        private int slot18Count;
        private int slot19Count;
        private int slot20Count;
        private LmoreCommonData _root;
        private LmoreCommonData.Sec6PostalSchemas _parent;
        public int slot18Count() { return slot18Count; }
        public void setSlot18Count(int _v) { _dirty = true; slot18Count = _v; }
        public int slot19Count() { return slot19Count; }
        public void setSlot19Count(int _v) { _dirty = true; slot19Count = _v; }
        public int slot20Count() { return slot20Count; }
        public void setSlot20Count(int _v) { _dirty = true; slot20Count = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData.Sec6PostalSchemas _parent() { return _parent; }
        public void set_parent(LmoreCommonData.Sec6PostalSchemas _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 7 road-shield key (12 bytes: 11 ASCII digits + NUL):
     * '01' prefix + 3-digit ISO-3166 numeric country code + 6-digit shield family.
     * Consumed in NavMapPluginMyGlobal.dll by 0x103c9304 -> 0x103c903c (0x103c917c
     * -> 0x103addc4 on globalCategoryTable+0x54). Not present in NavMapPluginMyEarly.dll
     * (where +0x54 is section 7 = stride-2 attr_flags, consumed at 0x103338ec/0x1033390c).
     */
    public static class RoadShieldEntry extends KaitaiStruct.ReadWrite {
        public static RoadShieldEntry fromFile(String fileName) throws IOException {
            return new RoadShieldEntry(new ByteBufferKaitaiStream(fileName));
        }
        public RoadShieldEntry() {
            this(null, null, null);
        }

        public RoadShieldEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RoadShieldEntry(KaitaiStream _io, LmoreCommonData.Sec7RoadShields.ShieldSlice _parent) {
            this(_io, _parent, null);
        }

        public RoadShieldEntry(KaitaiStream _io, LmoreCommonData.Sec7RoadShields.ShieldSlice _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            if (_io().size() == 12) {
                this.prefix = new String(this._io.readBytes(2), StandardCharsets.US_ASCII);
            }
            if (_io().size() == 12) {
                this.countryCode = new String(this._io.readBytes(3), StandardCharsets.US_ASCII);
            }
            if (_io().size() == 12) {
                this.shieldFamily = new String(this._io.readBytes(6), StandardCharsets.US_ASCII);
            }
            if (_io().size() == 12) {
                this.nul = this._io.readU1();
            }
            if ( ((_io().size() != 12) && (_io().size() > 0)) ) {
                this.fallbackText = new String(this._io.readBytesTerm((byte) 0, false, true, false), StandardCharsets.US_ASCII);
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (_io().size() == 12) {
            }
            if (_io().size() == 12) {
            }
            if (_io().size() == 12) {
            }
            if (_io().size() == 12) {
            }
            if ( ((_io().size() != 12) && (_io().size() > 0)) ) {
            }
            fullKey();
            if (this.fullKey != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteFullKey = _enabledFullKey;
            if (_io().size() == 12) {
                if ((this.prefix).getBytes(Charset.forName("ASCII")).length != 2)
                    throw new ConsistencyError("prefix", 2, (this.prefix).getBytes(Charset.forName("ASCII")).length);
                this._io.writeBytes((this.prefix).getBytes(Charset.forName("ASCII")));
            }
            if (_io().size() == 12) {
                if ((this.countryCode).getBytes(Charset.forName("ASCII")).length != 3)
                    throw new ConsistencyError("country_code", 3, (this.countryCode).getBytes(Charset.forName("ASCII")).length);
                this._io.writeBytes((this.countryCode).getBytes(Charset.forName("ASCII")));
            }
            if (_io().size() == 12) {
                if ((this.shieldFamily).getBytes(Charset.forName("ASCII")).length != 6)
                    throw new ConsistencyError("shield_family", 6, (this.shieldFamily).getBytes(Charset.forName("ASCII")).length);
                this._io.writeBytes((this.shieldFamily).getBytes(Charset.forName("ASCII")));
            }
            if (_io().size() == 12) {
                this._io.writeU1(this.nul);
            }
            if ( ((_io().size() != 12) && (_io().size() > 0)) ) {
                if (KaitaiStream.byteArrayIndexOf((this.fallbackText).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("fallback_text", -1, KaitaiStream.byteArrayIndexOf((this.fallbackText).getBytes(Charset.forName("ASCII")), ((byte) 0)));
                this._io.writeBytes((this.fallbackText).getBytes(Charset.forName("ASCII")));
                if (!(this._io.isEof())) {
                    this._io.writeU1(0);
                }
            }
        }

        public void _check() {
            if (_enabledFullKey) {
            }
            _dirty = false;
        }
        private String fullKey;
        private boolean _shouldWriteFullKey = false;
        private boolean _enabledFullKey = true;
        public String fullKey() {
            if (_shouldWriteFullKey)
                _writeFullKey();
            if (this.fullKey != null)
                return this.fullKey;
            if (!_enabledFullKey)
                return null;
            if (_io().size() > 0) {
                long _pos = this._io.pos();
                this._io.seek(0);
                this.fullKey = new String(this._io.readBytesTerm((byte) 0, false, true, false), StandardCharsets.US_ASCII);
                this._io.seek(_pos);
            }
            return this.fullKey;
        }
        public void setFullKey(String _v) { _dirty = true; fullKey = _v; }
        public void setFullKey_Enabled(boolean _v) { _dirty = true; _enabledFullKey = _v; }

        private void _writeFullKey() {
            _shouldWriteFullKey = false;
            if (_io().size() > 0) {
                long _pos = this._io.pos();
                this._io.seek(0);
                if (KaitaiStream.byteArrayIndexOf((this.fullKey).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("full_key", -1, KaitaiStream.byteArrayIndexOf((this.fullKey).getBytes(Charset.forName("ASCII")), ((byte) 0)));
                this._io.writeBytes((this.fullKey).getBytes(Charset.forName("ASCII")));
                if (!(this._io.isEof())) {
                    this._io.writeU1(0);
                }
                this._io.seek(_pos);
            }
        }
        private String prefix;
        private String countryCode;
        private String shieldFamily;
        private Integer nul;
        private String fallbackText;
        private LmoreCommonData _root;
        private LmoreCommonData.Sec7RoadShields.ShieldSlice _parent;
        public String prefix() { return prefix; }
        public void setPrefix(String _v) { _dirty = true; prefix = _v; }
        public String countryCode() { return countryCode; }
        public void setCountryCode(String _v) { _dirty = true; countryCode = _v; }
        public String shieldFamily() { return shieldFamily; }
        public void setShieldFamily(String _v) { _dirty = true; shieldFamily = _v; }
        public Integer nul() { return nul; }
        public void setNul(Integer _v) { _dirty = true; nul = _v; }
        public String fallbackText() { return fallbackText; }
        public void setFallbackText(String _v) { _dirty = true; fallbackText = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData.Sec7RoadShields.ShieldSlice _parent() { return _parent; }
        public void set_parent(LmoreCommonData.Sec7RoadShields.ShieldSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec0TimeRules extends KaitaiStruct.ReadWrite {
        public Sec0TimeRules(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec0TimeRules(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec0TimeRules(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec0TimeRules(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.endOffsets = new ArrayList<Long>();
            for (int i = 0; i < numEntries(); i++) {
                this.endOffsets.add(this._io.readU4le());
            }
            this.records = new ArrayList<TimeRuleSlice>();
            for (int i = 0; i < numEntries(); i++) {
                TimeRuleSlice _t_records = new TimeRuleSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_records._read();
                } finally {
                    this.records.add(_t_records);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.endOffsets.size(); i++) {
                this._io.writeU4le(this.endOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.endOffsets.size() != numEntries())
                throw new ConsistencyError("end_offsets", numEntries(), this.endOffsets.size());
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            if (this.records.size() != numEntries())
                throw new ConsistencyError("records", numEntries(), this.records.size());
            for (int i = 0; i < this.records.size(); i++) {
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
                if (this.records.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("records", ((Number) (i)).intValue(), this.records.get(((Number) (i)).intValue()).idx());
            }
            _dirty = false;
        }
        public static class TimeRuleSlice extends KaitaiStruct.ReadWrite {
            public TimeRuleSlice(int idx) {
                this(null, null, null, idx);
            }

            public TimeRuleSlice(KaitaiStream _io, int idx) {
                this(_io, null, null, idx);
            }

            public TimeRuleSlice(KaitaiStream _io, LmoreCommonData.Sec0TimeRules _parent, int idx) {
                this(_io, _parent, null, idx);
            }

            public TimeRuleSlice(KaitaiStream _io, LmoreCommonData.Sec0TimeRules _parent, LmoreCommonData _root, int idx) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.idx = idx;
            }
            public void _read() {
                _dirty = false;
            }

            public void _fetchInstances() {
                rule();
                if (this.rule != null) {
                    this.rule._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                _shouldWriteRule = _enabledRule;
            }

            public void _check() {
                if (_enabledRule) {
                    if (!Objects.equals(this.rule._root(), _root()))
                        throw new ConsistencyError("rule", _root(), this.rule._root());
                    if (!Objects.equals(this.rule._parent(), this))
                        throw new ConsistencyError("rule", this, this.rule._parent());
                }
                _dirty = false;
            }
            private Integer lenData;
            public Integer lenData() {
                if (this.lenData != null)
                    return this.lenData;
                this.lenData = ((Number) ((((Number) (_parent().dataOrigin())).longValue() + ((Number) (_parent().endOffsets().get(((Number) (idx())).intValue()))).longValue()) - ((Number) (startOff())).longValue())).intValue();
                return this.lenData;
            }
            public void _invalidateLenData() { this.lenData = null; }
            private TimeRule rule;
            private boolean _shouldWriteRule = false;
            private boolean _enabledRule = true;
            public TimeRule rule() {
                if (_shouldWriteRule)
                    _writeRule();
                if (this.rule != null)
                    return this.rule;
                if (!_enabledRule)
                    return null;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                this._raw_rule = io.readBytes(lenData());
                KaitaiStream _io__raw_rule = new ByteBufferKaitaiStream(this._raw_rule);
                this.rule = new TimeRule(_io__raw_rule, this, _root);
                this.rule._read();
                io.seek(_pos);
                return this.rule;
            }
            public void setRule(TimeRule _v) { _dirty = true; rule = _v; }
            public void setRule_Enabled(boolean _v) { _dirty = true; _enabledRule = _v; }

            private void _writeRule() {
                _shouldWriteRule = false;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                final KaitaiStream _io__raw_rule = new ByteBufferKaitaiStream(lenData());
                io.addChildStream(_io__raw_rule);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (lenData()));
                    final TimeRuleSlice _this = this;
                    _io__raw_rule.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_rule = _io__raw_rule.toByteArray();
                            if (_this._raw_rule.length != lenData())
                                throw new ConsistencyError("raw(rule)", lenData(), _this._raw_rule.length);
                            parent.writeBytes(_this._raw_rule);
                        }
                    });
                }
                this.rule._write_Seq(_io__raw_rule);
                io.seek(_pos);
            }
            private Integer startOff;
            public Integer startOff() {
                if (this.startOff != null)
                    return this.startOff;
                this.startOff = ((Number) (((Number) (_parent().dataOrigin())).longValue() + ((Number) ((idx() == 0 ? ((long) 0) : _parent().endOffsets().get(((Number) (idx() - 1)).intValue())))).longValue())).intValue();
                return this.startOff;
            }
            public void _invalidateStartOff() { this.startOff = null; }
            private int idx;
            private LmoreCommonData _root;
            private LmoreCommonData.Sec0TimeRules _parent;
            private byte[] _raw_rule;
            public int idx() { return idx; }
            public void setIdx(int _v) { _dirty = true; idx = _v; }
            public LmoreCommonData _root() { return _root; }
            public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
            public LmoreCommonData.Sec0TimeRules _parent() { return _parent; }
            public void set_parent(LmoreCommonData.Sec0TimeRules _v) { _dirty = true; _parent = _v; }
            public byte[] _raw_rule() { return _raw_rule; }
            public void set_raw_Rule(byte[] _v) { _dirty = true; _raw_rule = _v; }
        }
        private Integer dataOrigin;
        public Integer dataOrigin() {
            if (this.dataOrigin != null)
                return this.dataOrigin;
            this.dataOrigin = ((Number) (numEntries() * 4)).intValue();
            return this.dataOrigin;
        }
        public void _invalidateDataOrigin() { this.dataOrigin = null; }
        private List<Long> endOffsets;
        private List<TimeRuleSlice> records;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<Long> endOffsets() { return endOffsets; }
        public void setEndOffsets(List<Long> _v) { _dirty = true; endOffsets = _v; }
        public List<TimeRuleSlice> records() { return records; }
        public void setRecords(List<TimeRuleSlice> _v) { _dirty = true; records = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec1Calendars extends KaitaiStruct.ReadWrite {
        public Sec1Calendars(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec1Calendars(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec1Calendars(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec1Calendars(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.endOffsets = new ArrayList<Long>();
            for (int i = 0; i < numEntries(); i++) {
                this.endOffsets.add(this._io.readU4le());
            }
            this.records = new ArrayList<CalendarSlice>();
            for (int i = 0; i < numEntries(); i++) {
                CalendarSlice _t_records = new CalendarSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_records._read();
                } finally {
                    this.records.add(_t_records);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.endOffsets.size(); i++) {
                this._io.writeU4le(this.endOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.endOffsets.size() != numEntries())
                throw new ConsistencyError("end_offsets", numEntries(), this.endOffsets.size());
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            if (this.records.size() != numEntries())
                throw new ConsistencyError("records", numEntries(), this.records.size());
            for (int i = 0; i < this.records.size(); i++) {
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
                if (this.records.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("records", ((Number) (i)).intValue(), this.records.get(((Number) (i)).intValue()).idx());
            }
            _dirty = false;
        }
        public static class CalendarSlice extends KaitaiStruct.ReadWrite {
            public CalendarSlice(int idx) {
                this(null, null, null, idx);
            }

            public CalendarSlice(KaitaiStream _io, int idx) {
                this(_io, null, null, idx);
            }

            public CalendarSlice(KaitaiStream _io, LmoreCommonData.Sec1Calendars _parent, int idx) {
                this(_io, _parent, null, idx);
            }

            public CalendarSlice(KaitaiStream _io, LmoreCommonData.Sec1Calendars _parent, LmoreCommonData _root, int idx) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.idx = idx;
            }
            public void _read() {
                _dirty = false;
            }

            public void _fetchInstances() {
                tree();
                if (this.tree != null) {
                    this.tree._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                _shouldWriteTree = _enabledTree;
            }

            public void _check() {
                if (_enabledTree) {
                    if (!Objects.equals(this.tree._root(), _root()))
                        throw new ConsistencyError("tree", _root(), this.tree._root());
                    if (!Objects.equals(this.tree._parent(), this))
                        throw new ConsistencyError("tree", this, this.tree._parent());
                }
                _dirty = false;
            }
            private Integer lenData;
            public Integer lenData() {
                if (this.lenData != null)
                    return this.lenData;
                this.lenData = ((Number) ((((Number) (_parent().dataOrigin())).longValue() + ((Number) (_parent().endOffsets().get(((Number) (idx())).intValue()))).longValue()) - ((Number) (startOff())).longValue())).intValue();
                return this.lenData;
            }
            public void _invalidateLenData() { this.lenData = null; }
            private Integer startOff;
            public Integer startOff() {
                if (this.startOff != null)
                    return this.startOff;
                this.startOff = ((Number) (((Number) (_parent().dataOrigin())).longValue() + ((Number) ((idx() == 0 ? ((long) 0) : _parent().endOffsets().get(((Number) (idx() - 1)).intValue())))).longValue())).intValue();
                return this.startOff;
            }
            public void _invalidateStartOff() { this.startOff = null; }
            private CalendarNode tree;
            private boolean _shouldWriteTree = false;
            private boolean _enabledTree = true;
            public CalendarNode tree() {
                if (_shouldWriteTree)
                    _writeTree();
                if (this.tree != null)
                    return this.tree;
                if (!_enabledTree)
                    return null;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                this._raw_tree = io.readBytes(lenData());
                KaitaiStream _io__raw_tree = new ByteBufferKaitaiStream(this._raw_tree);
                this.tree = new CalendarNode(_io__raw_tree, this, _root);
                this.tree._read();
                io.seek(_pos);
                return this.tree;
            }
            public void setTree(CalendarNode _v) { _dirty = true; tree = _v; }
            public void setTree_Enabled(boolean _v) { _dirty = true; _enabledTree = _v; }

            private void _writeTree() {
                _shouldWriteTree = false;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                final KaitaiStream _io__raw_tree = new ByteBufferKaitaiStream(lenData());
                io.addChildStream(_io__raw_tree);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (lenData()));
                    final CalendarSlice _this = this;
                    _io__raw_tree.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_tree = _io__raw_tree.toByteArray();
                            if (_this._raw_tree.length != lenData())
                                throw new ConsistencyError("raw(tree)", lenData(), _this._raw_tree.length);
                            parent.writeBytes(_this._raw_tree);
                        }
                    });
                }
                this.tree._write_Seq(_io__raw_tree);
                io.seek(_pos);
            }
            private int idx;
            private LmoreCommonData _root;
            private LmoreCommonData.Sec1Calendars _parent;
            private byte[] _raw_tree;
            public int idx() { return idx; }
            public void setIdx(int _v) { _dirty = true; idx = _v; }
            public LmoreCommonData _root() { return _root; }
            public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
            public LmoreCommonData.Sec1Calendars _parent() { return _parent; }
            public void set_parent(LmoreCommonData.Sec1Calendars _v) { _dirty = true; _parent = _v; }
            public byte[] _raw_tree() { return _raw_tree; }
            public void set_raw_Tree(byte[] _v) { _dirty = true; _raw_tree = _v; }
        }
        private Integer dataOrigin;
        public Integer dataOrigin() {
            if (this.dataOrigin != null)
                return this.dataOrigin;
            this.dataOrigin = ((Number) (numEntries() * 4)).intValue();
            return this.dataOrigin;
        }
        public void _invalidateDataOrigin() { this.dataOrigin = null; }
        private List<Long> endOffsets;
        private List<CalendarSlice> records;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<Long> endOffsets() { return endOffsets; }
        public void setEndOffsets(List<Long> _v) { _dirty = true; endOffsets = _v; }
        public List<CalendarSlice> records() { return records; }
        public void setRecords(List<CalendarSlice> _v) { _dirty = true; records = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec2SpeedTable extends KaitaiStruct.ReadWrite {
        public Sec2SpeedTable(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec2SpeedTable(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec2SpeedTable(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec2SpeedTable(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.endOffsets = new ArrayList<Long>();
            for (int i = 0; i < numEntries(); i++) {
                this.endOffsets.add(this._io.readU4le());
            }
            this.records = new ArrayList<SpeedSlice>();
            for (int i = 0; i < numEntries(); i++) {
                SpeedSlice _t_records = new SpeedSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_records._read();
                } finally {
                    this.records.add(_t_records);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.endOffsets.size(); i++) {
                this._io.writeU4le(this.endOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.endOffsets.size() != numEntries())
                throw new ConsistencyError("end_offsets", numEntries(), this.endOffsets.size());
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            if (this.records.size() != numEntries())
                throw new ConsistencyError("records", numEntries(), this.records.size());
            for (int i = 0; i < this.records.size(); i++) {
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
                if (this.records.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("records", ((Number) (i)).intValue(), this.records.get(((Number) (i)).intValue()).idx());
            }
            _dirty = false;
        }
        public static class SpeedSlice extends KaitaiStruct.ReadWrite {
            public SpeedSlice(int idx) {
                this(null, null, null, idx);
            }

            public SpeedSlice(KaitaiStream _io, int idx) {
                this(_io, null, null, idx);
            }

            public SpeedSlice(KaitaiStream _io, LmoreCommonData.Sec2SpeedTable _parent, int idx) {
                this(_io, _parent, null, idx);
            }

            public SpeedSlice(KaitaiStream _io, LmoreCommonData.Sec2SpeedTable _parent, LmoreCommonData _root, int idx) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.idx = idx;
            }
            public void _read() {
                _dirty = false;
            }

            public void _fetchInstances() {
                entry();
                if (this.entry != null) {
                    this.entry._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                _shouldWriteEntry = _enabledEntry;
            }

            public void _check() {
                if (_enabledEntry) {
                    if (!Objects.equals(this.entry._root(), _root()))
                        throw new ConsistencyError("entry", _root(), this.entry._root());
                    if (!Objects.equals(this.entry._parent(), this))
                        throw new ConsistencyError("entry", this, this.entry._parent());
                }
                _dirty = false;
            }
            private SpeedEntry entry;
            private boolean _shouldWriteEntry = false;
            private boolean _enabledEntry = true;
            public SpeedEntry entry() {
                if (_shouldWriteEntry)
                    _writeEntry();
                if (this.entry != null)
                    return this.entry;
                if (!_enabledEntry)
                    return null;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                this._raw_entry = io.readBytes(lenData());
                KaitaiStream _io__raw_entry = new ByteBufferKaitaiStream(this._raw_entry);
                this.entry = new SpeedEntry(_io__raw_entry, this, _root);
                this.entry._read();
                io.seek(_pos);
                return this.entry;
            }
            public void setEntry(SpeedEntry _v) { _dirty = true; entry = _v; }
            public void setEntry_Enabled(boolean _v) { _dirty = true; _enabledEntry = _v; }

            private void _writeEntry() {
                _shouldWriteEntry = false;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                final KaitaiStream _io__raw_entry = new ByteBufferKaitaiStream(lenData());
                io.addChildStream(_io__raw_entry);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (lenData()));
                    final SpeedSlice _this = this;
                    _io__raw_entry.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_entry = _io__raw_entry.toByteArray();
                            if (_this._raw_entry.length != lenData())
                                throw new ConsistencyError("raw(entry)", lenData(), _this._raw_entry.length);
                            parent.writeBytes(_this._raw_entry);
                        }
                    });
                }
                this.entry._write_Seq(_io__raw_entry);
                io.seek(_pos);
            }
            private Integer lenData;
            public Integer lenData() {
                if (this.lenData != null)
                    return this.lenData;
                this.lenData = ((Number) ((((Number) (_parent().dataOrigin())).longValue() + ((Number) (_parent().endOffsets().get(((Number) (idx())).intValue()))).longValue()) - ((Number) (startOff())).longValue())).intValue();
                return this.lenData;
            }
            public void _invalidateLenData() { this.lenData = null; }
            private Integer startOff;
            public Integer startOff() {
                if (this.startOff != null)
                    return this.startOff;
                this.startOff = ((Number) (((Number) (_parent().dataOrigin())).longValue() + ((Number) ((idx() == 0 ? ((long) 0) : _parent().endOffsets().get(((Number) (idx() - 1)).intValue())))).longValue())).intValue();
                return this.startOff;
            }
            public void _invalidateStartOff() { this.startOff = null; }
            private int idx;
            private LmoreCommonData _root;
            private LmoreCommonData.Sec2SpeedTable _parent;
            private byte[] _raw_entry;
            public int idx() { return idx; }
            public void setIdx(int _v) { _dirty = true; idx = _v; }
            public LmoreCommonData _root() { return _root; }
            public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
            public LmoreCommonData.Sec2SpeedTable _parent() { return _parent; }
            public void set_parent(LmoreCommonData.Sec2SpeedTable _v) { _dirty = true; _parent = _v; }
            public byte[] _raw_entry() { return _raw_entry; }
            public void set_raw_Entry(byte[] _v) { _dirty = true; _raw_entry = _v; }
        }
        private Integer dataOrigin;
        public Integer dataOrigin() {
            if (this.dataOrigin != null)
                return this.dataOrigin;
            this.dataOrigin = ((Number) (numEntries() * 4)).intValue();
            return this.dataOrigin;
        }
        public void _invalidateDataOrigin() { this.dataOrigin = null; }
        private List<Long> endOffsets;
        private List<SpeedSlice> records;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<Long> endOffsets() { return endOffsets; }
        public void setEndOffsets(List<Long> _v) { _dirty = true; endOffsets = _v; }
        public List<SpeedSlice> records() { return records; }
        public void setRecords(List<SpeedSlice> _v) { _dirty = true; records = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec5AdminSchemas extends KaitaiStruct.ReadWrite {
        public Sec5AdminSchemas(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec5AdminSchemas(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec5AdminSchemas(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec5AdminSchemas(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.endOffsets = new ArrayList<Long>();
            for (int i = 0; i < numEntries(); i++) {
                this.endOffsets.add(this._io.readU4le());
            }
            this.schemas = new ArrayList<AdminSchema>();
            for (int i = 0; i < numEntries(); i++) {
                AdminSchema _t_schemas = new AdminSchema(this._io, this, _root);
                try {
                    _t_schemas._read();
                } finally {
                    this.schemas.add(_t_schemas);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            for (int i = 0; i < this.schemas.size(); i++) {
                this.schemas.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.endOffsets.size(); i++) {
                this._io.writeU4le(this.endOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.schemas.size(); i++) {
                this.schemas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.endOffsets.size() != numEntries())
                throw new ConsistencyError("end_offsets", numEntries(), this.endOffsets.size());
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            if (this.schemas.size() != numEntries())
                throw new ConsistencyError("schemas", numEntries(), this.schemas.size());
            for (int i = 0; i < this.schemas.size(); i++) {
                if (!Objects.equals(this.schemas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("schemas", _root(), this.schemas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.schemas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("schemas", this, this.schemas.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<Long> endOffsets;
        private List<AdminSchema> schemas;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<Long> endOffsets() { return endOffsets; }
        public void setEndOffsets(List<Long> _v) { _dirty = true; endOffsets = _v; }
        public List<AdminSchema> schemas() { return schemas; }
        public void setSchemas(List<AdminSchema> _v) { _dirty = true; schemas = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec6PostalSchemas extends KaitaiStruct.ReadWrite {
        public Sec6PostalSchemas(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec6PostalSchemas(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec6PostalSchemas(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec6PostalSchemas(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.endOffsets = new ArrayList<Long>();
            for (int i = 0; i < numEntries(); i++) {
                this.endOffsets.add(this._io.readU4le());
            }
            this.schemas = new ArrayList<PostalSchema>();
            for (int i = 0; i < numEntries(); i++) {
                PostalSchema _t_schemas = new PostalSchema(this._io, this, _root);
                try {
                    _t_schemas._read();
                } finally {
                    this.schemas.add(_t_schemas);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            for (int i = 0; i < this.schemas.size(); i++) {
                this.schemas.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.endOffsets.size(); i++) {
                this._io.writeU4le(this.endOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.schemas.size(); i++) {
                this.schemas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.endOffsets.size() != numEntries())
                throw new ConsistencyError("end_offsets", numEntries(), this.endOffsets.size());
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            if (this.schemas.size() != numEntries())
                throw new ConsistencyError("schemas", numEntries(), this.schemas.size());
            for (int i = 0; i < this.schemas.size(); i++) {
                if (!Objects.equals(this.schemas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("schemas", _root(), this.schemas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.schemas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("schemas", this, this.schemas.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<Long> endOffsets;
        private List<PostalSchema> schemas;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<Long> endOffsets() { return endOffsets; }
        public void setEndOffsets(List<Long> _v) { _dirty = true; endOffsets = _v; }
        public List<PostalSchema> schemas() { return schemas; }
        public void setSchemas(List<PostalSchema> _v) { _dirty = true; schemas = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec7RoadShields extends KaitaiStruct.ReadWrite {
        public Sec7RoadShields(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec7RoadShields(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec7RoadShields(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec7RoadShields(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.endOffsets = new ArrayList<Long>();
            for (int i = 0; i < numEntries(); i++) {
                this.endOffsets.add(this._io.readU4le());
            }
            this.records = new ArrayList<ShieldSlice>();
            for (int i = 0; i < numEntries(); i++) {
                ShieldSlice _t_records = new ShieldSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_records._read();
                } finally {
                    this.records.add(_t_records);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.endOffsets.size(); i++) {
                this._io.writeU4le(this.endOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.records.size(); i++) {
                this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.endOffsets.size() != numEntries())
                throw new ConsistencyError("end_offsets", numEntries(), this.endOffsets.size());
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            if (this.records.size() != numEntries())
                throw new ConsistencyError("records", numEntries(), this.records.size());
            for (int i = 0; i < this.records.size(); i++) {
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
                if (this.records.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("records", ((Number) (i)).intValue(), this.records.get(((Number) (i)).intValue()).idx());
            }
            _dirty = false;
        }
        public static class ShieldSlice extends KaitaiStruct.ReadWrite {
            public ShieldSlice(int idx) {
                this(null, null, null, idx);
            }

            public ShieldSlice(KaitaiStream _io, int idx) {
                this(_io, null, null, idx);
            }

            public ShieldSlice(KaitaiStream _io, LmoreCommonData.Sec7RoadShields _parent, int idx) {
                this(_io, _parent, null, idx);
            }

            public ShieldSlice(KaitaiStream _io, LmoreCommonData.Sec7RoadShields _parent, LmoreCommonData _root, int idx) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.idx = idx;
            }
            public void _read() {
                _dirty = false;
            }

            public void _fetchInstances() {
                entry();
                if (this.entry != null) {
                    this.entry._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                _shouldWriteEntry = _enabledEntry;
            }

            public void _check() {
                if (_enabledEntry) {
                    if (!Objects.equals(this.entry._root(), _root()))
                        throw new ConsistencyError("entry", _root(), this.entry._root());
                    if (!Objects.equals(this.entry._parent(), this))
                        throw new ConsistencyError("entry", this, this.entry._parent());
                }
                _dirty = false;
            }
            private RoadShieldEntry entry;
            private boolean _shouldWriteEntry = false;
            private boolean _enabledEntry = true;
            public RoadShieldEntry entry() {
                if (_shouldWriteEntry)
                    _writeEntry();
                if (this.entry != null)
                    return this.entry;
                if (!_enabledEntry)
                    return null;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                this._raw_entry = io.readBytes(lenData());
                KaitaiStream _io__raw_entry = new ByteBufferKaitaiStream(this._raw_entry);
                this.entry = new RoadShieldEntry(_io__raw_entry, this, _root);
                this.entry._read();
                io.seek(_pos);
                return this.entry;
            }
            public void setEntry(RoadShieldEntry _v) { _dirty = true; entry = _v; }
            public void setEntry_Enabled(boolean _v) { _dirty = true; _enabledEntry = _v; }

            private void _writeEntry() {
                _shouldWriteEntry = false;
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(startOff());
                final KaitaiStream _io__raw_entry = new ByteBufferKaitaiStream(lenData());
                io.addChildStream(_io__raw_entry);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (lenData()));
                    final ShieldSlice _this = this;
                    _io__raw_entry.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_entry = _io__raw_entry.toByteArray();
                            if (_this._raw_entry.length != lenData())
                                throw new ConsistencyError("raw(entry)", lenData(), _this._raw_entry.length);
                            parent.writeBytes(_this._raw_entry);
                        }
                    });
                }
                this.entry._write_Seq(_io__raw_entry);
                io.seek(_pos);
            }
            private Integer lenData;
            public Integer lenData() {
                if (this.lenData != null)
                    return this.lenData;
                this.lenData = ((Number) ((((Number) (_parent().dataOrigin())).longValue() + ((Number) (_parent().endOffsets().get(((Number) (idx())).intValue()))).longValue()) - ((Number) (startOff())).longValue())).intValue();
                return this.lenData;
            }
            public void _invalidateLenData() { this.lenData = null; }
            private Integer startOff;
            public Integer startOff() {
                if (this.startOff != null)
                    return this.startOff;
                this.startOff = ((Number) (((Number) (_parent().dataOrigin())).longValue() + ((Number) ((idx() == 0 ? ((long) 0) : _parent().endOffsets().get(((Number) (idx() - 1)).intValue())))).longValue())).intValue();
                return this.startOff;
            }
            public void _invalidateStartOff() { this.startOff = null; }
            private int idx;
            private LmoreCommonData _root;
            private LmoreCommonData.Sec7RoadShields _parent;
            private byte[] _raw_entry;
            public int idx() { return idx; }
            public void setIdx(int _v) { _dirty = true; idx = _v; }
            public LmoreCommonData _root() { return _root; }
            public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
            public LmoreCommonData.Sec7RoadShields _parent() { return _parent; }
            public void set_parent(LmoreCommonData.Sec7RoadShields _v) { _dirty = true; _parent = _v; }
            public byte[] _raw_entry() { return _raw_entry; }
            public void set_raw_Entry(byte[] _v) { _dirty = true; _raw_entry = _v; }
        }
        private Integer dataOrigin;
        public Integer dataOrigin() {
            if (this.dataOrigin != null)
                return this.dataOrigin;
            this.dataOrigin = ((Number) (numEntries() * 4)).intValue();
            return this.dataOrigin;
        }
        public void _invalidateDataOrigin() { this.dataOrigin = null; }
        private List<Long> endOffsets;
        private List<ShieldSlice> records;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<Long> endOffsets() { return endOffsets; }
        public void setEndOffsets(List<Long> _v) { _dirty = true; endOffsets = _v; }
        public List<ShieldSlice> records() { return records; }
        public void setRecords(List<ShieldSlice> _v) { _dirty = true; records = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec8AttrFlags extends KaitaiStruct.ReadWrite {
        public Sec8AttrFlags(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec8AttrFlags(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec8AttrFlags(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec8AttrFlags(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.entries = new ArrayList<AttrFlagEntry>();
            for (int i = 0; i < numEntries(); i++) {
                AttrFlagEntry _t_entries = new AttrFlagEntry(this._io, this, _root);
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
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.entries.size() != numEntries())
                throw new ConsistencyError("entries", numEntries(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<AttrFlagEntry> entries;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<AttrFlagEntry> entries() { return entries; }
        public void setEntries(List<AttrFlagEntry> _v) { _dirty = true; entries = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec9EndpointClasses extends KaitaiStruct.ReadWrite {
        public Sec9EndpointClasses(long numEntries) {
            this(null, null, null, numEntries);
        }

        public Sec9EndpointClasses(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public Sec9EndpointClasses(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public Sec9EndpointClasses(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.entries = new ArrayList<EndpointClassEntry>();
            for (int i = 0; i < numEntries(); i++) {
                EndpointClassEntry _t_entries = new EndpointClassEntry(this._io, this, _root);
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
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.entries.size() != numEntries())
                throw new ConsistencyError("entries", numEntries(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<EndpointClassEntry> entries;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<EndpointClassEntry> entries() { return entries; }
        public void setEntries(List<EndpointClassEntry> _v) { _dirty = true; entries = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class SecLangTable extends KaitaiStruct.ReadWrite {
        public SecLangTable(long numEntries) {
            this(null, null, null, numEntries);
        }

        public SecLangTable(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public SecLangTable(KaitaiStream _io, LmoreCommonData _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public SecLangTable(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.endOffsets = new ArrayList<Long>();
            for (int i = 0; i < numEntries(); i++) {
                this.endOffsets.add(this._io.readU4le());
            }
            this.codes = new ArrayList<String>();
            for (int i = 0; i < numEntries(); i++) {
                this.codes.add(new String(KaitaiStream.bytesTerminate(this._io.readBytes(4), (byte) 0, false), StandardCharsets.US_ASCII));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            for (int i = 0; i < this.codes.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.endOffsets.size(); i++) {
                this._io.writeU4le(this.endOffsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.codes.size(); i++) {
                this._io.writeBytesLimit((this.codes.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), 4, (byte) 0, (byte) 0);
            }
        }

        public void _check() {
            if (this.endOffsets.size() != numEntries())
                throw new ConsistencyError("end_offsets", numEntries(), this.endOffsets.size());
            for (int i = 0; i < this.endOffsets.size(); i++) {
            }
            if (this.codes.size() != numEntries())
                throw new ConsistencyError("codes", numEntries(), this.codes.size());
            for (int i = 0; i < this.codes.size(); i++) {
                if ((this.codes.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length > 4)
                    throw new ConsistencyError("codes", 4, (this.codes.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")).length);
                if (KaitaiStream.byteArrayIndexOf((this.codes.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("codes", -1, KaitaiStream.byteArrayIndexOf((this.codes.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            }
            _dirty = false;
        }
        private List<Long> endOffsets;
        private List<String> codes;
        private long numEntries;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public List<Long> endOffsets() { return endOffsets; }
        public void setEndOffsets(List<Long> _v) { _dirty = true; endOffsets = _v; }
        public List<String> codes() { return codes; }
        public void setCodes(List<String> _v) { _dirty = true; codes = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }
    public static class SectionHdr extends KaitaiStruct.ReadWrite {
        public static SectionHdr fromFile(String fileName) throws IOException {
            return new SectionHdr(new ByteBufferKaitaiStream(fileName));
        }
        public SectionHdr() {
            this(null, null, null);
        }

        public SectionHdr(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionHdr(KaitaiStream _io, LmoreCommonData _parent) {
            this(_io, _parent, null);
        }

        public SectionHdr(KaitaiStream _io, LmoreCommonData _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = this._io.readU4le();
            this.lenBytes = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.count);
            this._io.writeU4le(this.lenBytes);
        }

        public void _check() {
            _dirty = false;
        }
        private long count;
        private long lenBytes;
        private LmoreCommonData _root;
        private LmoreCommonData _parent;
        public long count() { return count; }
        public void setCount(long _v) { _dirty = true; count = _v; }
        public long lenBytes() { return lenBytes; }
        public void setLenBytes(long _v) { _dirty = true; lenBytes = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData _parent() { return _parent; }
        public void set_parent(LmoreCommonData _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 2 directional speed string:
     * Fetched from globalCategoryTable+0x18 by 0x103cacc8 -> 0x103c8144 -> 0x103addc4
     * via field-6 loader 0x103cae44 (and edge lazy loader 0x103c6008).
     * Parsed by 0x105b0d1c (splitting on '|' via 0x105b0b3c, reading %VD=<role>
     * and optional %VT=<csv> gating on '0'/'11', integers via CoreDLL Ordinal_993):
     * NUL-terminated ASCII '<v>%VD=<role>' or '<v1>%VD=2|<v2>%VD=3' (plus single-
     * direction '%VD=2' or '%VD=3' on F11; 0 stock %VT= entries across 4 cards).
     * Direct consumers: edge lookup 0x104bba78 (call 0x104bbe8c -> +0x0c/+0x0e ->
     * 0x100d1ff8/0x100d23d0 scale *2.4953 -> +0x5c/+0x5e -> 0x101bdfc0 / 0x101e967c)
     * and provider lookup 0x10503538 (call 0x105035f4 -> +0x07 -> 0x100c69a8/0x100c6ac8).
     */
    public static class SpeedEntry extends KaitaiStruct.ReadWrite {
        public static SpeedEntry fromFile(String fileName) throws IOException {
            return new SpeedEntry(new ByteBufferKaitaiStream(fileName));
        }
        public SpeedEntry() {
            this(null, null, null);
        }

        public SpeedEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpeedEntry(KaitaiStream _io, LmoreCommonData.Sec2SpeedTable.SpeedSlice _parent) {
            this(_io, _parent, null);
        }

        public SpeedEntry(KaitaiStream _io, LmoreCommonData.Sec2SpeedTable.SpeedSlice _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            if (_io().size() > 0) {
                this._raw_body = this._io.readBytes(_io().size() - 1);
                KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
                this.body = new SpeedBody(_io__raw_body, this, _root);
                this.body._read();
            }
            if (_io().size() > 0) {
                this.nul = this._io.readU1();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (_io().size() > 0) {
                this.body._fetchInstances();
            }
            if (_io().size() > 0) {
            }
            rawText();
            if (this.rawText != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRawText = _enabledRawText;
            if (_io().size() > 0) {
                if (!Objects.equals(this.body._root(), _root()))
                    throw new ConsistencyError("body", _root(), this.body._root());
                if (!Objects.equals(this.body._parent(), this))
                    throw new ConsistencyError("body", this, this.body._parent());
                final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(_io().size() - 1);
                this._io.addChildStream(_io__raw_body);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (_io().size() - 1));
                    final SpeedEntry _this = this;
                    _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_body = _io__raw_body.toByteArray();
                            if (_this._raw_body.length != _io().size() - 1)
                                throw new ConsistencyError("raw(body)", _io().size() - 1, _this._raw_body.length);
                            parent.writeBytes(_this._raw_body);
                        }
                    });
                }
                this.body._write_Seq(_io__raw_body);
            }
            if (_io().size() > 0) {
                this._io.writeU1(this.nul);
            }
        }

        public void _check() {
            if (_enabledRawText) {
            }
            _dirty = false;
        }
        public static class SpeedBody extends KaitaiStruct.ReadWrite {
            public static SpeedBody fromFile(String fileName) throws IOException {
                return new SpeedBody(new ByteBufferKaitaiStream(fileName));
            }
            public SpeedBody() {
                this(null, null, null);
            }

            public SpeedBody(KaitaiStream _io) {
                this(_io, null, null);
            }

            public SpeedBody(KaitaiStream _io, LmoreCommonData.SpeedEntry _parent) {
                this(_io, _parent, null);
            }

            public SpeedBody(KaitaiStream _io, LmoreCommonData.SpeedEntry _parent, LmoreCommonData _root) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
            }
            public void _read() {
                this.terms = new ArrayList<SpeedTerm>();
                {
                    int i = 0;
                    while (!this._io.isEof()) {
                        SpeedTerm _t_terms = new SpeedTerm(this._io, this, _root);
                        try {
                            _t_terms._read();
                        } finally {
                            this.terms.add(_t_terms);
                        }
                        i++;
                    }
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                for (int i = 0; i < this.terms.size(); i++) {
                    this.terms.get(((Number) (i)).intValue())._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                for (int i = 0; i < this.terms.size(); i++) {
                    if (this._io.isEof())
                        throw new ConsistencyError("terms", 0, this._io.size() - this._io.pos());
                    this.terms.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
                if (!(this._io.isEof()))
                    throw new ConsistencyError("terms", 0, this._io.size() - this._io.pos());
            }

            public void _check() {
                for (int i = 0; i < this.terms.size(); i++) {
                    if (!Objects.equals(this.terms.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("terms", _root(), this.terms.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.terms.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("terms", this, this.terms.get(((Number) (i)).intValue())._parent());
                }
                _dirty = false;
            }
            private List<SpeedTerm> terms;
            private LmoreCommonData _root;
            private LmoreCommonData.SpeedEntry _parent;
            public List<SpeedTerm> terms() { return terms; }
            public void setTerms(List<SpeedTerm> _v) { _dirty = true; terms = _v; }
            public LmoreCommonData _root() { return _root; }
            public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
            public LmoreCommonData.SpeedEntry _parent() { return _parent; }
            public void set_parent(LmoreCommonData.SpeedEntry _v) { _dirty = true; _parent = _v; }
        }
        public static class SpeedTerm extends KaitaiStruct.ReadWrite {
            public static SpeedTerm fromFile(String fileName) throws IOException {
                return new SpeedTerm(new ByteBufferKaitaiStream(fileName));
            }
            public SpeedTerm() {
                this(null, null, null);
            }

            public SpeedTerm(KaitaiStream _io) {
                this(_io, null, null);
            }

            public SpeedTerm(KaitaiStream _io, LmoreCommonData.SpeedEntry.SpeedBody _parent) {
                this(_io, _parent, null);
            }

            public SpeedTerm(KaitaiStream _io, LmoreCommonData.SpeedEntry.SpeedBody _parent, LmoreCommonData _root) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
            }
            public void _read() {
                this.speedText = new String(this._io.readBytesTerm((byte) 37, false, true, false), StandardCharsets.US_ASCII);
                if (!(_io().isEof())) {
                    this.tagText = new String(this._io.readBytesTerm((byte) 124, false, true, false), StandardCharsets.US_ASCII);
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                if (!(_io().isEof())) {
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                this._io.writeBytes((this.speedText).getBytes(Charset.forName("ASCII")));
                if (!(this._io.isEof())) {
                    this._io.writeU1(37);
                }
                if (!(_io().isEof())) {
                    if (KaitaiStream.byteArrayIndexOf((this.tagText).getBytes(Charset.forName("ASCII")), ((byte) 124)) != -1)
                        throw new ConsistencyError("tag_text", -1, KaitaiStream.byteArrayIndexOf((this.tagText).getBytes(Charset.forName("ASCII")), ((byte) 124)));
                    this._io.writeBytes((this.tagText).getBytes(Charset.forName("ASCII")));
                    if (!(this._io.isEof())) {
                        this._io.writeU1(124);
                    }
                }
            }

            public void _check() {
                if (KaitaiStream.byteArrayIndexOf((this.speedText).getBytes(Charset.forName("ASCII")), ((byte) 37)) != -1)
                    throw new ConsistencyError("speed_text", -1, KaitaiStream.byteArrayIndexOf((this.speedText).getBytes(Charset.forName("ASCII")), ((byte) 37)));
                _dirty = false;
            }
            private String speedText;
            private String tagText;
            private LmoreCommonData _root;
            private LmoreCommonData.SpeedEntry.SpeedBody _parent;
            public String speedText() { return speedText; }
            public void setSpeedText(String _v) { _dirty = true; speedText = _v; }
            public String tagText() { return tagText; }
            public void setTagText(String _v) { _dirty = true; tagText = _v; }
            public LmoreCommonData _root() { return _root; }
            public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
            public LmoreCommonData.SpeedEntry.SpeedBody _parent() { return _parent; }
            public void set_parent(LmoreCommonData.SpeedEntry.SpeedBody _v) { _dirty = true; _parent = _v; }
        }
        private String rawText;
        private boolean _shouldWriteRawText = false;
        private boolean _enabledRawText = true;
        public String rawText() {
            if (_shouldWriteRawText)
                _writeRawText();
            if (this.rawText != null)
                return this.rawText;
            if (!_enabledRawText)
                return null;
            if (_io().size() > 0) {
                long _pos = this._io.pos();
                this._io.seek(0);
                this.rawText = new String(this._io.readBytesTerm((byte) 0, false, true, false), StandardCharsets.US_ASCII);
                this._io.seek(_pos);
            }
            return this.rawText;
        }
        public void setRawText(String _v) { _dirty = true; rawText = _v; }
        public void setRawText_Enabled(boolean _v) { _dirty = true; _enabledRawText = _v; }

        private void _writeRawText() {
            _shouldWriteRawText = false;
            if (_io().size() > 0) {
                long _pos = this._io.pos();
                this._io.seek(0);
                if (KaitaiStream.byteArrayIndexOf((this.rawText).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("raw_text", -1, KaitaiStream.byteArrayIndexOf((this.rawText).getBytes(Charset.forName("ASCII")), ((byte) 0)));
                this._io.writeBytes((this.rawText).getBytes(Charset.forName("ASCII")));
                if (!(this._io.isEof())) {
                    this._io.writeU1(0);
                }
                this._io.seek(_pos);
            }
        }
        private SpeedBody body;
        private Integer nul;
        private LmoreCommonData _root;
        private LmoreCommonData.Sec2SpeedTable.SpeedSlice _parent;
        private byte[] _raw_body;
        public SpeedBody body() { return body; }
        public void setBody(SpeedBody _v) { _dirty = true; body = _v; }
        public Integer nul() { return nul; }
        public void setNul(Integer _v) { _dirty = true; nul = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData.Sec2SpeedTable.SpeedSlice _parent() { return _parent; }
        public void set_parent(LmoreCommonData.Sec2SpeedTable.SpeedSlice _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }

    /**
     * Section 0 timezone rule (0x10399580 / 0x103b4a74, raw read 0x1039997c,
     * point/window wrappers 0x103996d8 / 0x1039ad54):
     * s2 standard UTC offset in minutes, s1 daylight adjustment in minutes,
     * and an optional calendar_node DST transition predicate starting at byte 3
     * when len > 3 (100% AST match across A4, A12, F11, and K8).
     */
    public static class TimeRule extends KaitaiStruct.ReadWrite {
        public static TimeRule fromFile(String fileName) throws IOException {
            return new TimeRule(new ByteBufferKaitaiStream(fileName));
        }
        public TimeRule() {
            this(null, null, null);
        }

        public TimeRule(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TimeRule(KaitaiStream _io, LmoreCommonData.Sec0TimeRules.TimeRuleSlice _parent) {
            this(_io, _parent, null);
        }

        public TimeRule(KaitaiStream _io, LmoreCommonData.Sec0TimeRules.TimeRuleSlice _parent, LmoreCommonData _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            if (_io().size() >= 3) {
                this.utcOffsetMin = this._io.readS2le();
            }
            if (_io().size() >= 3) {
                this.dstDeltaMin = this._io.readS1();
            }
            if ( ((_io().size() >= 3) && (!(_io().isEof()))) ) {
                this._raw_calendarRule = this._io.readBytesFull();
                KaitaiStream _io__raw_calendarRule = new ByteBufferKaitaiStream(this._raw_calendarRule);
                this.calendarRule = new CalendarNode(_io__raw_calendarRule, this, _root);
                this.calendarRule._read();
            }
            if (_io().size() < 3) {
                this.rawStub = this._io.readBytesFull();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (_io().size() >= 3) {
            }
            if (_io().size() >= 3) {
            }
            if ( ((_io().size() >= 3) && (!(_io().isEof()))) ) {
                this.calendarRule._fetchInstances();
            }
            if (_io().size() < 3) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (_io().size() >= 3) {
                this._io.writeS2le(this.utcOffsetMin);
            }
            if (_io().size() >= 3) {
                this._io.writeS1(this.dstDeltaMin);
            }
            if ( ((_io().size() >= 3) && (!(_io().isEof()))) ) {
                if (!Objects.equals(this.calendarRule._root(), _root()))
                    throw new ConsistencyError("calendar_rule", _root(), this.calendarRule._root());
                if (!Objects.equals(this.calendarRule._parent(), this))
                    throw new ConsistencyError("calendar_rule", this, this.calendarRule._parent());
                final KaitaiStream _io__raw_calendarRule = new ByteBufferKaitaiStream(this._io.size() - this._io.pos());
                this._io.addChildStream(_io__raw_calendarRule);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (this._io.size() - this._io.pos()));
                    final TimeRule _this = this;
                    _io__raw_calendarRule.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_calendarRule = _io__raw_calendarRule.toByteArray();
                            parent.writeBytes(_this._raw_calendarRule);
                            if (!(parent.isEof()))
                                throw new ConsistencyError("raw(calendar_rule)", 0, parent.size() - parent.pos());
                        }
                    });
                }
                this.calendarRule._write_Seq(_io__raw_calendarRule);
            }
            if (_io().size() < 3) {
                this._io.writeBytes(this.rawStub);
                if (!(this._io.isEof()))
                    throw new ConsistencyError("raw_stub", 0, this._io.size() - this._io.pos());
            }
        }

        public void _check() {
            _dirty = false;
        }
        private Boolean hasDstRule;
        public Boolean hasDstRule() {
            if (this.hasDstRule != null)
                return this.hasDstRule;
            this.hasDstRule = _io().size() > 3;
            return this.hasDstRule;
        }
        public void _invalidateHasDstRule() { this.hasDstRule = null; }
        private Short utcOffsetMin;
        private Byte dstDeltaMin;
        private CalendarNode calendarRule;
        private byte[] rawStub;
        private LmoreCommonData _root;
        private LmoreCommonData.Sec0TimeRules.TimeRuleSlice _parent;
        private byte[] _raw_calendarRule;
        public Short utcOffsetMin() { return utcOffsetMin; }
        public void setUtcOffsetMin(Short _v) { _dirty = true; utcOffsetMin = _v; }
        public Byte dstDeltaMin() { return dstDeltaMin; }
        public void setDstDeltaMin(Byte _v) { _dirty = true; dstDeltaMin = _v; }
        public CalendarNode calendarRule() { return calendarRule; }
        public void setCalendarRule(CalendarNode _v) { _dirty = true; calendarRule = _v; }
        public byte[] rawStub() { return rawStub; }
        public void setRawStub(byte[] _v) { _dirty = true; rawStub = _v; }
        public LmoreCommonData _root() { return _root; }
        public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
        public LmoreCommonData.Sec0TimeRules.TimeRuleSlice _parent() { return _parent; }
        public void set_parent(LmoreCommonData.Sec0TimeRules.TimeRuleSlice _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_calendarRule() { return _raw_calendarRule; }
        public void set_raw_CalendarRule(byte[] _v) { _dirty = true; _raw_calendarRule = _v; }
    }
    private List<SectionHdr> sectionHeaders;
    private Sec0TimeRules section0Raw;
    private Sec1Calendars section1Raw;
    private Sec2SpeedTable section2Raw;
    private SecLangTable section3Raw;
    private SecLangTable section4Raw;
    private Sec5AdminSchemas section5Raw;
    private Sec6PostalSchemas section6Raw;
    private Sec7RoadShields section7Raw;
    private Sec8AttrFlags section8Raw;
    private Sec9EndpointClasses section9Raw;
    private LmoreCommonData _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_section0Raw;
    private byte[] _raw_section1Raw;
    private byte[] _raw_section2Raw;
    private byte[] _raw_section3Raw;
    private byte[] _raw_section4Raw;
    private byte[] _raw_section5Raw;
    private byte[] _raw_section6Raw;
    private byte[] _raw_section7Raw;
    private byte[] _raw_section8Raw;
    private byte[] _raw_section9Raw;
    public List<SectionHdr> sectionHeaders() { return sectionHeaders; }
    public void setSectionHeaders(List<SectionHdr> _v) { _dirty = true; sectionHeaders = _v; }
    public Sec0TimeRules section0Raw() { return section0Raw; }
    public void setSection0Raw(Sec0TimeRules _v) { _dirty = true; section0Raw = _v; }
    public Sec1Calendars section1Raw() { return section1Raw; }
    public void setSection1Raw(Sec1Calendars _v) { _dirty = true; section1Raw = _v; }
    public Sec2SpeedTable section2Raw() { return section2Raw; }
    public void setSection2Raw(Sec2SpeedTable _v) { _dirty = true; section2Raw = _v; }
    public SecLangTable section3Raw() { return section3Raw; }
    public void setSection3Raw(SecLangTable _v) { _dirty = true; section3Raw = _v; }
    public SecLangTable section4Raw() { return section4Raw; }
    public void setSection4Raw(SecLangTable _v) { _dirty = true; section4Raw = _v; }
    public Sec5AdminSchemas section5Raw() { return section5Raw; }
    public void setSection5Raw(Sec5AdminSchemas _v) { _dirty = true; section5Raw = _v; }
    public Sec6PostalSchemas section6Raw() { return section6Raw; }
    public void setSection6Raw(Sec6PostalSchemas _v) { _dirty = true; section6Raw = _v; }
    public Sec7RoadShields section7Raw() { return section7Raw; }
    public void setSection7Raw(Sec7RoadShields _v) { _dirty = true; section7Raw = _v; }
    public Sec8AttrFlags section8Raw() { return section8Raw; }
    public void setSection8Raw(Sec8AttrFlags _v) { _dirty = true; section8Raw = _v; }
    public Sec9EndpointClasses section9Raw() { return section9Raw; }
    public void setSection9Raw(Sec9EndpointClasses _v) { _dirty = true; section9Raw = _v; }
    public LmoreCommonData _root() { return _root; }
    public void set_root(LmoreCommonData _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_section0Raw() { return _raw_section0Raw; }
    public void set_raw_Section0Raw(byte[] _v) { _dirty = true; _raw_section0Raw = _v; }
    public byte[] _raw_section1Raw() { return _raw_section1Raw; }
    public void set_raw_Section1Raw(byte[] _v) { _dirty = true; _raw_section1Raw = _v; }
    public byte[] _raw_section2Raw() { return _raw_section2Raw; }
    public void set_raw_Section2Raw(byte[] _v) { _dirty = true; _raw_section2Raw = _v; }
    public byte[] _raw_section3Raw() { return _raw_section3Raw; }
    public void set_raw_Section3Raw(byte[] _v) { _dirty = true; _raw_section3Raw = _v; }
    public byte[] _raw_section4Raw() { return _raw_section4Raw; }
    public void set_raw_Section4Raw(byte[] _v) { _dirty = true; _raw_section4Raw = _v; }
    public byte[] _raw_section5Raw() { return _raw_section5Raw; }
    public void set_raw_Section5Raw(byte[] _v) { _dirty = true; _raw_section5Raw = _v; }
    public byte[] _raw_section6Raw() { return _raw_section6Raw; }
    public void set_raw_Section6Raw(byte[] _v) { _dirty = true; _raw_section6Raw = _v; }
    public byte[] _raw_section7Raw() { return _raw_section7Raw; }
    public void set_raw_Section7Raw(byte[] _v) { _dirty = true; _raw_section7Raw = _v; }
    public byte[] _raw_section8Raw() { return _raw_section8Raw; }
    public void set_raw_Section8Raw(byte[] _v) { _dirty = true; _raw_section8Raw = _v; }
    public byte[] _raw_section9Raw() { return _raw_section9Raw; }
    public void set_raw_Section9Raw(byte[] _v) { _dirty = true; _raw_section9Raw = _v; }
}
