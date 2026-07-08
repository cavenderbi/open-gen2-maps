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
 * Decompressed shapes_attribute.binary record body parsed by
 * ShapesAttribute_ParseTailRecord (0x103c1438).
 */
public class LmoreShapesAttribute extends KaitaiStruct.ReadWrite {
    public static LmoreShapesAttribute fromFile(String fileName) throws IOException {
        return new LmoreShapesAttribute(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreShapesAttribute() {
        this(null, null, null);
    }

    public LmoreShapesAttribute(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreShapesAttribute(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreShapesAttribute(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.timeRuleIndex = this._io.readU1();
        this.defaultNameVal = this._io.readU1();
        this.defaultPhonemeVal = this._io.readU1();
        this.declaredSegmentSectionLen = new Bigend128U(this._io);
        this.declaredSegmentSectionLen._read();
        if (declaredSegmentSectionLen().value() != 0) {
            this.segmentSection = new SegSection(this._io, this, _root);
            this.segmentSection._read();
        }
        this.adminLeadingValue = new Bigend128U(this._io);
        this.adminLeadingValue._read();
        if (adminLeadingValue().value() != 0) {
            this.adminBlock = new AdminSection(this._io, this, _root);
            this.adminBlock._read();
        }
        if (adminLeadingValue().value() == 0) {
            this.trailingRecords = new ArrayList<TrailingPayloadFrame>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    TrailingPayloadFrame _t_trailingRecords = new TrailingPayloadFrame(this._io, this, _root);
                    try {
                        _t_trailingRecords._read();
                    } finally {
                        this.trailingRecords.add(_t_trailingRecords);
                    }
                    i++;
                }
            }
        }
        if (adminLeadingValue().value() != 0) {
            this.tailEntryCount = new Bigend128U(this._io);
            this.tailEntryCount._read();
        }
        if (adminLeadingValue().value() != 0) {
            this.tailAndTrailingRaw = this._io.readBytesFull();
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        this.declaredSegmentSectionLen._fetchInstances();
        if (declaredSegmentSectionLen().value() != 0) {
            this.segmentSection._fetchInstances();
        }
        this.adminLeadingValue._fetchInstances();
        if (adminLeadingValue().value() != 0) {
            this.adminBlock._fetchInstances();
        }
        if (adminLeadingValue().value() == 0) {
            for (int i = 0; i < this.trailingRecords.size(); i++) {
                this.trailingRecords.get(((Number) (i)).intValue())._fetchInstances();
            }
        }
        if (adminLeadingValue().value() != 0) {
            this.tailEntryCount._fetchInstances();
        }
        if (adminLeadingValue().value() != 0) {
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU1(this.timeRuleIndex);
        this._io.writeU1(this.defaultNameVal);
        this._io.writeU1(this.defaultPhonemeVal);
        this.declaredSegmentSectionLen._write_Seq(this._io);
        if (declaredSegmentSectionLen().value() != 0) {
            this.segmentSection._write_Seq(this._io);
        }
        this.adminLeadingValue._write_Seq(this._io);
        if (adminLeadingValue().value() != 0) {
            this.adminBlock._write_Seq(this._io);
        }
        if (adminLeadingValue().value() == 0) {
            for (int i = 0; i < this.trailingRecords.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("trailing_records", 0, this._io.size() - this._io.pos());
                this.trailingRecords.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("trailing_records", 0, this._io.size() - this._io.pos());
        }
        if (adminLeadingValue().value() != 0) {
            this.tailEntryCount._write_Seq(this._io);
        }
        if (adminLeadingValue().value() != 0) {
            this._io.writeBytes(this.tailAndTrailingRaw);
            if (!(this._io.isEof()))
                throw new ConsistencyError("tail_and_trailing_raw", 0, this._io.size() - this._io.pos());
        }
    }

    public void _check() {
        if (declaredSegmentSectionLen().value() != 0) {
            if (!Objects.equals(this.segmentSection._root(), _root()))
                throw new ConsistencyError("segment_section", _root(), this.segmentSection._root());
            if (!Objects.equals(this.segmentSection._parent(), this))
                throw new ConsistencyError("segment_section", this, this.segmentSection._parent());
        }
        if (adminLeadingValue().value() != 0) {
            if (!Objects.equals(this.adminBlock._root(), _root()))
                throw new ConsistencyError("admin_block", _root(), this.adminBlock._root());
            if (!Objects.equals(this.adminBlock._parent(), this))
                throw new ConsistencyError("admin_block", this, this.adminBlock._parent());
        }
        if (adminLeadingValue().value() == 0) {
            for (int i = 0; i < this.trailingRecords.size(); i++) {
                if (!Objects.equals(this.trailingRecords.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("trailing_records", _root(), this.trailingRecords.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.trailingRecords.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("trailing_records", this, this.trailingRecords.get(((Number) (i)).intValue())._parent());
            }
        }
        if (adminLeadingValue().value() != 0) {
        }
        if (adminLeadingValue().value() != 0) {
        }
        _dirty = false;
    }
    public static class AdminSection extends KaitaiStruct.ReadWrite {
        public static AdminSection fromFile(String fileName) throws IOException {
            return new AdminSection(new ByteBufferKaitaiStream(fileName));
        }
        public AdminSection() {
            this(null, null, null);
        }

        public AdminSection(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AdminSection(KaitaiStream _io, LmoreShapesAttribute _parent) {
            this(_io, _parent, null);
        }

        public AdminSection(KaitaiStream _io, LmoreShapesAttribute _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.countryList = new SimpleStrList(this._io, this, _root);
            this.countryList._read();
            this.adminTagList = new TagStrList(this._io, this, _root);
            this.adminTagList._read();
            this.zipList = new SimpleStrList(this._io, this, _root);
            this.zipList._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.countryList._fetchInstances();
            this.adminTagList._fetchInstances();
            this.zipList._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.countryList._write_Seq(this._io);
            this.adminTagList._write_Seq(this._io);
            this.zipList._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.countryList._root(), _root()))
                throw new ConsistencyError("country_list", _root(), this.countryList._root());
            if (!Objects.equals(this.countryList._parent(), this))
                throw new ConsistencyError("country_list", this, this.countryList._parent());
            if (!Objects.equals(this.adminTagList._root(), _root()))
                throw new ConsistencyError("admin_tag_list", _root(), this.adminTagList._root());
            if (!Objects.equals(this.adminTagList._parent(), this))
                throw new ConsistencyError("admin_tag_list", this, this.adminTagList._parent());
            if (!Objects.equals(this.zipList._root(), _root()))
                throw new ConsistencyError("zip_list", _root(), this.zipList._root());
            if (!Objects.equals(this.zipList._parent(), this))
                throw new ConsistencyError("zip_list", this, this.zipList._parent());
            _dirty = false;
        }
        private SimpleStrList countryList;
        private TagStrList adminTagList;
        private SimpleStrList zipList;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute _parent;
        public SimpleStrList countryList() { return countryList; }
        public void setCountryList(SimpleStrList _v) { _dirty = true; countryList = _v; }
        public TagStrList adminTagList() { return adminTagList; }
        public void setAdminTagList(TagStrList _v) { _dirty = true; adminTagList = _v; }
        public SimpleStrList zipList() { return zipList; }
        public void setZipList(SimpleStrList _v) { _dirty = true; zipList = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Auxiliary movement vector entry inside f11_bit9_extension (flag bit 1, ext+0x14).
     * Forwarded via Query_AuxVec (0x103acf3c) -> RF_SetAuxVec (0x1048273c) ->
     * RF_GetAuxVec (0x1048293c), read solely at 0x100d2ba8 pushing raw bytes into
     * [360B_ADAS_struct + 0xd8] (0x101bffc0 inside 0x100d1ff8 / 0x101e34cc).
     */
    public static class AuxMovementByte extends KaitaiStruct.ReadWrite {
        public static AuxMovementByte fromFile(String fileName) throws IOException {
            return new AuxMovementByte(new ByteBufferKaitaiStream(fileName));
        }
        public AuxMovementByte() {
            this(null, null, null);
        }

        public AuxMovementByte(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AuxMovementByte(KaitaiStream _io, LmoreShapesAttribute.F11Bit9Extension _parent) {
            this(_io, _parent, null);
        }

        public AuxMovementByte(KaitaiStream _io, LmoreShapesAttribute.F11Bit9Extension _parent, LmoreShapesAttribute _root) {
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
        private Boolean isArrival;
        public Boolean isArrival() {
            if (this.isArrival != null)
                return this.isArrival;
            this.isArrival = (raw() & 64) != 0;
            return this.isArrival;
        }
        public void _invalidateIsArrival() { this.isArrival = null; }
        private Integer movementCode;
        public Integer movementCode() {
            if (this.movementCode != null)
                return this.movementCode;
            this.movementCode = ((Number) (raw() >> 4 & 3)).intValue();
            return this.movementCode;
        }
        public void _invalidateMovementCode() { this.movementCode = null; }
        private Integer movementSlot;
        public Integer movementSlot() {
            if (this.movementSlot != null)
                return this.movementSlot;
            this.movementSlot = ((Number) (raw() & 1)).intValue();
            return this.movementSlot;
        }
        public void _invalidateMovementSlot() { this.movementSlot = null; }
        private Boolean ownerToPeer;
        public Boolean ownerToPeer() {
            if (this.ownerToPeer != null)
                return this.ownerToPeer;
            this.ownerToPeer = (raw() & 128) != 0;
            return this.ownerToPeer;
        }
        public void _invalidateOwnerToPeer() { this.ownerToPeer = null; }
        private Integer reservedBits;

        /**
         * Always 0 across all 98,208 F11 aux bytes; no MyGlobal consumer masks 0x0e after 0x100d2ba8 push into ADAS +0xd8.
         */
        public Integer reservedBits() {
            if (this.reservedBits != null)
                return this.reservedBits;
            this.reservedBits = ((Number) (raw() >> 1 & 7)).intValue();
            return this.reservedBits;
        }
        public void _invalidateReservedBits() { this.reservedBits = null; }
        private int raw;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.F11Bit9Extension _parent;
        public int raw() { return raw; }
        public void setRaw(int _v) { _dirty = true; raw = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.F11Bit9Extension _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.F11Bit9Extension _v) { _dirty = true; _parent = _v; }
    }
    public static class Bit10Body extends KaitaiStruct.ReadWrite {
        public static Bit10Body fromFile(String fileName) throws IOException {
            return new Bit10Body(new ByteBufferKaitaiStream(fileName));
        }
        public Bit10Body() {
            this(null, null, null);
        }

        public Bit10Body(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Bit10Body(KaitaiStream _io, LmoreShapesAttribute.CategoryBit10 _parent) {
            this(_io, _parent, null);
        }

        public Bit10Body(KaitaiStream _io, LmoreShapesAttribute.CategoryBit10 _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.items = new ArrayList<TrailingStringItem>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    TrailingStringItem _t_items = new TrailingStringItem(this._io, this, _root);
                    try {
                        _t_items._read();
                    } finally {
                        this.items.add(_t_items);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.items.size(); i++) {
                this.items.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.items.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("items", 0, this._io.size() - this._io.pos());
                this.items.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("items", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.items.size(); i++) {
                if (!Objects.equals(this.items.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("items", _root(), this.items.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.items.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("items", this, this.items.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<TrailingStringItem> items;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.CategoryBit10 _parent;
        public List<TrailingStringItem> items() { return items; }
        public void setItems(List<TrailingStringItem> _v) { _dirty = true; items = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.CategoryBit10 _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.CategoryBit10 _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Category 'B' bit-run tail inside bit 5 (0x103cbe10).
     */
    public static class Bit5BTail extends KaitaiStruct.ReadWrite {
        public static Bit5BTail fromFile(String fileName) throws IOException {
            return new Bit5BTail(new ByteBufferKaitaiStream(fileName));
        }
        public Bit5BTail() {
            this(null, null, null);
        }

        public Bit5BTail(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Bit5BTail(KaitaiStream _io, LmoreShapesAttribute.Bit5Element _parent) {
            this(_io, _parent, null);
        }

        public Bit5BTail(KaitaiStream _io, LmoreShapesAttribute.Bit5Element _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.head = new Bit5TailGroup(this._io, this, _root, ((int) 0), ((int) 0));
            this.head._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.head._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.head._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.head._root(), _root()))
                throw new ConsistencyError("head", _root(), this.head._root());
            if (!Objects.equals(this.head._parent(), this))
                throw new ConsistencyError("head", this, this.head._parent());
            if (this.head.prevCodes() != ((int) 0))
                throw new ConsistencyError("head", ((int) 0), this.head.prevCodes());
            if (this.head.prevLowCodes() != ((int) 0))
                throw new ConsistencyError("head", ((int) 0), this.head.prevLowCodes());
            _dirty = false;
        }
        private Bit5TailGroup head;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.Bit5Element _parent;
        public Bit5TailGroup head() { return head; }
        public void setHead(Bit5TailGroup _v) { _dirty = true; head = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.Bit5Element _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.Bit5Element _v) { _dirty = true; _parent = _v; }
    }
    public static class Bit5Element extends KaitaiStruct.ReadWrite {
        public static Bit5Element fromFile(String fileName) throws IOException {
            return new Bit5Element(new ByteBufferKaitaiStream(fileName));
        }
        public Bit5Element() {
            this(null, null, null);
        }

        public Bit5Element(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Bit5Element(KaitaiStream _io, LmoreShapesAttribute.CategoryBit5 _parent) {
            this(_io, _parent, null);
        }

        public Bit5Element(KaitaiStream _io, LmoreShapesAttribute.CategoryBit5 _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.tag = this._io.readU1();
            this.value = new Bigend128U(this._io);
            this.value._read();
            if (category() == 66) {
                this.tail = new Bit5BTail(this._io, this, _root);
                this.tail._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.value._fetchInstances();
            if (category() == 66) {
                this.tail._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.tag);
            this.value._write_Seq(this._io);
            if (category() == 66) {
                this.tail._write_Seq(this._io);
            }
        }

        public void _check() {
            if (category() == 66) {
                if (!Objects.equals(this.tail._root(), _root()))
                    throw new ConsistencyError("tail", _root(), this.tail._root());
                if (!Objects.equals(this.tail._parent(), this))
                    throw new ConsistencyError("tail", this, this.tail._parent());
            }
            _dirty = false;
        }
        private Integer category;
        public Integer category() {
            if (this.category != null)
                return this.category;
            this.category = ((Number) (tag() & 127)).intValue();
            return this.category;
        }
        public void _invalidateCategory() { this.category = null; }
        private Boolean isLast;
        public Boolean isLast() {
            if (this.isLast != null)
                return this.isLast;
            this.isLast = (tag() & 128) != 0;
            return this.isLast;
        }
        public void _invalidateIsLast() { this.isLast = null; }
        private int tag;
        private Bigend128U value;
        private Bit5BTail tail;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.CategoryBit5 _parent;
        public int tag() { return tag; }
        public void setTag(int _v) { _dirty = true; tag = _v; }
        public Bigend128U value() { return value; }
        public void setValue(Bigend128U _v) { _dirty = true; value = _v; }
        public Bit5BTail tail() { return tail; }
        public void setTail(Bit5BTail _v) { _dirty = true; tail = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.CategoryBit5 _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.CategoryBit5 _v) { _dirty = true; _parent = _v; }
    }
    public static class Bit5TailGroup extends KaitaiStruct.ReadWrite {
        public Bit5TailGroup(int prevCodes, int prevLowCodes) {
            this(null, null, null, prevCodes, prevLowCodes);
        }

        public Bit5TailGroup(KaitaiStream _io, int prevCodes, int prevLowCodes) {
            this(_io, null, null, prevCodes, prevLowCodes);
        }

        public Bit5TailGroup(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int prevCodes, int prevLowCodes) {
            this(_io, _parent, null, prevCodes, prevLowCodes);
        }

        public Bit5TailGroup(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, int prevCodes, int prevLowCodes) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.prevCodes = prevCodes;
            this.prevLowCodes = prevLowCodes;
        }
        public void _read() {
            this.runRaw = this._io.readBitsIntBe(2);
            this.c0 = this._io.readBitsIntBe(2);
            if (runRaw() >= 1) {
                this.c1 = this._io.readBitsIntBe(2);
            }
            if (runRaw() >= 2) {
                this.c2 = this._io.readBitsIntBe(2);
            }
            if ( ((runRaw() < 3) && (totalLowCodesHere() > 0)) ) {
                this.extraVals = new ArrayList<Long>();
                for (int i = 0; i < totalLowCodesHere(); i++) {
                    this.extraVals.add(this._io.readBitsIntBe(2));
                }
            }
            if (runRaw() < 3) {
                this.alignBeforeValues = this._io.readBytes(0);
            }
            if (runRaw() < 3) {
                this.values = new ArrayList<Bigend128U>();
                for (int i = 0; i < totalCodesHere(); i++) {
                    Bigend128U _t_values = new Bigend128U(this._io);
                    try {
                        _t_values._read();
                    } finally {
                        this.values.add(_t_values);
                    }
                }
            }
            if (runRaw() == 3) {
                this.next = new Bit5TailGroup(this._io, this, _root, totalCodesHere(), totalLowCodesHere());
                this.next._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (runRaw() >= 1) {
            }
            if (runRaw() >= 2) {
            }
            if ( ((runRaw() < 3) && (totalLowCodesHere() > 0)) ) {
                for (int i = 0; i < this.extraVals.size(); i++) {
                }
            }
            if (runRaw() < 3) {
            }
            if (runRaw() < 3) {
                for (int i = 0; i < this.values.size(); i++) {
                    this.values.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (runRaw() == 3) {
                this.next._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBitsIntBe(2, this.runRaw);
            this._io.writeBitsIntBe(2, this.c0);
            if (runRaw() >= 1) {
                this._io.writeBitsIntBe(2, this.c1);
            }
            if (runRaw() >= 2) {
                this._io.writeBitsIntBe(2, this.c2);
            }
            if ( ((runRaw() < 3) && (totalLowCodesHere() > 0)) ) {
                for (int i = 0; i < this.extraVals.size(); i++) {
                    this._io.writeBitsIntBe(2, this.extraVals.get(((Number) (i)).intValue()));
                }
            }
            if (runRaw() < 3) {
                this._io.writeBytes(this.alignBeforeValues);
            }
            if (runRaw() < 3) {
                for (int i = 0; i < this.values.size(); i++) {
                    this.values.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if (runRaw() == 3) {
                this.next._write_Seq(this._io);
            }
        }

        public void _check() {
            if (runRaw() >= 1) {
            }
            if (runRaw() >= 2) {
            }
            if ( ((runRaw() < 3) && (totalLowCodesHere() > 0)) ) {
                if (this.extraVals.size() != totalLowCodesHere())
                    throw new ConsistencyError("extra_vals", totalLowCodesHere(), this.extraVals.size());
                for (int i = 0; i < this.extraVals.size(); i++) {
                }
            }
            if (runRaw() < 3) {
                if (this.alignBeforeValues.length != 0)
                    throw new ConsistencyError("align_before_values", 0, this.alignBeforeValues.length);
            }
            if (runRaw() < 3) {
                if (this.values.size() != totalCodesHere())
                    throw new ConsistencyError("values", totalCodesHere(), this.values.size());
                for (int i = 0; i < this.values.size(); i++) {
                }
            }
            if (runRaw() == 3) {
                if (!Objects.equals(this.next._root(), _root()))
                    throw new ConsistencyError("next", _root(), this.next._root());
                if (!Objects.equals(this.next._parent(), this))
                    throw new ConsistencyError("next", this, this.next._parent());
                if (this.next.prevCodes() != totalCodesHere())
                    throw new ConsistencyError("next", totalCodesHere(), this.next.prevCodes());
                if (this.next.prevLowCodes() != totalLowCodesHere())
                    throw new ConsistencyError("next", totalLowCodesHere(), this.next.prevLowCodes());
            }
            _dirty = false;
        }
        private Integer entriesHere;
        public Integer entriesHere() {
            if (this.entriesHere != null)
                return this.entriesHere;
            this.entriesHere = ((Number) ((runRaw() == 3 ? ((int) 3) : ((Number) (runRaw() + 1)).intValue()))).intValue();
            return this.entriesHere;
        }
        public void _invalidateEntriesHere() { this.entriesHere = null; }
        private Integer lowHere;
        public Integer lowHere() {
            if (this.lowHere != null)
                return this.lowHere;
            this.lowHere = ((Number) (((Number) (((c0() <= 1 ? ((int) 1) : ((int) 0)) + ( ((runRaw() >= 1) && (c1() <= 1))  ? ((int) 1) : ((int) 0))) + ( ((runRaw() >= 2) && (c2() <= 1))  ? ((int) 1) : ((int) 0)))).intValue())).intValue();
            return this.lowHere;
        }
        public void _invalidateLowHere() { this.lowHere = null; }
        private Integer totalCodesHere;
        public Integer totalCodesHere() {
            if (this.totalCodesHere != null)
                return this.totalCodesHere;
            this.totalCodesHere = ((Number) (((Number) (prevCodes() + entriesHere())).intValue())).intValue();
            return this.totalCodesHere;
        }
        public void _invalidateTotalCodesHere() { this.totalCodesHere = null; }
        private Integer totalLowCodesHere;
        public Integer totalLowCodesHere() {
            if (this.totalLowCodesHere != null)
                return this.totalLowCodesHere;
            this.totalLowCodesHere = ((Number) (((Number) (prevLowCodes() + lowHere())).intValue())).intValue();
            return this.totalLowCodesHere;
        }
        public void _invalidateTotalLowCodesHere() { this.totalLowCodesHere = null; }
        private long runRaw;
        private long c0;
        private Long c1;
        private Long c2;
        private List<Long> extraVals;
        private byte[] alignBeforeValues;
        private List<Bigend128U> values;
        private Bit5TailGroup next;
        private int prevCodes;
        private int prevLowCodes;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public long runRaw() { return runRaw; }
        public void setRunRaw(long _v) { _dirty = true; runRaw = _v; }
        public long c0() { return c0; }
        public void setC0(long _v) { _dirty = true; c0 = _v; }
        public Long c1() { return c1; }
        public void setC1(Long _v) { _dirty = true; c1 = _v; }
        public Long c2() { return c2; }
        public void setC2(Long _v) { _dirty = true; c2 = _v; }
        public List<Long> extraVals() { return extraVals; }
        public void setExtraVals(List<Long> _v) { _dirty = true; extraVals = _v; }
        public byte[] alignBeforeValues() { return alignBeforeValues; }
        public void setAlignBeforeValues(byte[] _v) { _dirty = true; alignBeforeValues = _v; }
        public List<Bigend128U> values() { return values; }
        public void setValues(List<Bigend128U> _v) { _dirty = true; values = _v; }
        public Bit5TailGroup next() { return next; }
        public void setNext(Bit5TailGroup _v) { _dirty = true; next = _v; }
        public int prevCodes() { return prevCodes; }
        public void setPrevCodes(int _v) { _dirty = true; prevCodes = _v; }
        public int prevLowCodes() { return prevLowCodes; }
        public void setPrevLowCodes(int _v) { _dirty = true; prevLowCodes = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Subfields of category_bit6 (0x103cae44).
     * - section2_index: common_data sec 2 directional speed strings (<v>%VD=...).
     *   Consumed by RF_GetSpeed (0x10482684) -> 0x100d23dc..0x100d248c and by
     *   0x100c6b04..0x100c6c8c (using default speed table 0x107f79b8[0..15] =
     *   [131,115,95,90,80,70,60,55,50,45,40,35,30,20,8,5] km/h); both scale via
     *   floor(speed * 2.4953 + 0.5) (equatorial microdeg/s).
     * - flag_bit5 (cat+0x15a): RF_GetBit6Bit5 (0x102f4398) gates 12 feature/render paths
     *   (0x103629b4..0x1036b458), skipping them when nonzero.
     * - low_two_bits (cat+0x144): RF_GetBit6Low2 (0x1048279c) -> [248B_obj+0x60] (0x100d23c8)
     *   and output at 0x10053a2c.
     */
    public static class Bit6Body extends KaitaiStruct.ReadWrite {
        public Bit6Body(int flagsByte) {
            this(null, null, null, flagsByte);
        }

        public Bit6Body(KaitaiStream _io, int flagsByte) {
            this(_io, null, null, flagsByte);
        }

        public Bit6Body(KaitaiStream _io, LmoreShapesAttribute.CategoryBit6 _parent, int flagsByte) {
            this(_io, _parent, null, flagsByte);
        }

        public Bit6Body(KaitaiStream _io, LmoreShapesAttribute.CategoryBit6 _parent, LmoreShapesAttribute _root, int flagsByte) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.flagsByte = flagsByte;
        }
        public void _read() {
            if (hasSection2Ref()) {
                this.section2Index = new Bigend128U(this._io);
                this.section2Index._read();
            }
            if (rawCondCount() == 7) {
                this.extCondCount = this._io.readU1();
            }
            if (condCount() > 0) {
                this.condHeaders = new ArrayList<Bit6CondHeader>();
                for (int i = 0; i < condCount(); i++) {
                    Bit6CondHeader _t_condHeaders = new Bit6CondHeader(this._io, this, _root);
                    try {
                        _t_condHeaders._read();
                    } finally {
                        this.condHeaders.add(_t_condHeaders);
                    }
                }
            }
            if (condCount() > 0) {
                this.alignAfterCondHeaders = this._io.readBytes(0);
            }
            if (condCount() > 0) {
                this.condCoords = new ArrayList<Bit6CondCoords>();
                for (int i = 0; i < condCount(); i++) {
                    Bit6CondCoords _t_condCoords = new Bit6CondCoords(this._io, this, _root);
                    try {
                        _t_condCoords._read();
                    } finally {
                        this.condCoords.add(_t_condCoords);
                    }
                }
            }
            if (hasStringItems()) {
                this.items = new ArrayList<TrailingStringItem>();
                {
                    int i = 0;
                    while (!this._io.isEof()) {
                        TrailingStringItem _t_items = new TrailingStringItem(this._io, this, _root);
                        try {
                            _t_items._read();
                        } finally {
                            this.items.add(_t_items);
                        }
                        i++;
                    }
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasSection2Ref()) {
                this.section2Index._fetchInstances();
            }
            if (rawCondCount() == 7) {
            }
            if (condCount() > 0) {
                for (int i = 0; i < this.condHeaders.size(); i++) {
                    this.condHeaders.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (condCount() > 0) {
            }
            if (condCount() > 0) {
                for (int i = 0; i < this.condCoords.size(); i++) {
                    this.condCoords.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (hasStringItems()) {
                for (int i = 0; i < this.items.size(); i++) {
                    this.items.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (hasSection2Ref()) {
                this.section2Index._write_Seq(this._io);
            }
            if (rawCondCount() == 7) {
                this._io.writeU1(this.extCondCount);
            }
            if (condCount() > 0) {
                for (int i = 0; i < this.condHeaders.size(); i++) {
                    this.condHeaders.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if (condCount() > 0) {
                this._io.writeBytes(this.alignAfterCondHeaders);
            }
            if (condCount() > 0) {
                for (int i = 0; i < this.condCoords.size(); i++) {
                    this.condCoords.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if (hasStringItems()) {
                for (int i = 0; i < this.items.size(); i++) {
                    if (this._io.isEof())
                        throw new ConsistencyError("items", 0, this._io.size() - this._io.pos());
                    this.items.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
                if (!(this._io.isEof()))
                    throw new ConsistencyError("items", 0, this._io.size() - this._io.pos());
            }
        }

        public void _check() {
            if (hasSection2Ref()) {
            }
            if (rawCondCount() == 7) {
            }
            if (condCount() > 0) {
                if (this.condHeaders.size() != condCount())
                    throw new ConsistencyError("cond_headers", condCount(), this.condHeaders.size());
                for (int i = 0; i < this.condHeaders.size(); i++) {
                    if (!Objects.equals(this.condHeaders.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("cond_headers", _root(), this.condHeaders.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.condHeaders.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("cond_headers", this, this.condHeaders.get(((Number) (i)).intValue())._parent());
                }
            }
            if (condCount() > 0) {
                if (this.alignAfterCondHeaders.length != 0)
                    throw new ConsistencyError("align_after_cond_headers", 0, this.alignAfterCondHeaders.length);
            }
            if (condCount() > 0) {
                if (this.condCoords.size() != condCount())
                    throw new ConsistencyError("cond_coords", condCount(), this.condCoords.size());
                for (int i = 0; i < this.condCoords.size(); i++) {
                    if (!Objects.equals(this.condCoords.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("cond_coords", _root(), this.condCoords.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.condCoords.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("cond_coords", this, this.condCoords.get(((Number) (i)).intValue())._parent());
                }
            }
            if (hasStringItems()) {
                for (int i = 0; i < this.items.size(); i++) {
                    if (!Objects.equals(this.items.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("items", _root(), this.items.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.items.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("items", this, this.items.get(((Number) (i)).intValue())._parent());
                }
            }
            _dirty = false;
        }
        private Integer condCount;
        public Integer condCount() {
            if (this.condCount != null)
                return this.condCount;
            this.condCount = ((Number) ((rawCondCount() == 7 ? ((Number) (extCondCount())).intValue() : ((Number) (rawCondCount())).intValue()))).intValue();
            return this.condCount;
        }
        public void _invalidateCondCount() { this.condCount = null; }
        private Boolean flagBit5;
        public Boolean flagBit5() {
            if (this.flagBit5 != null)
                return this.flagBit5;
            this.flagBit5 = (flagsByte() & 32) != 0;
            return this.flagBit5;
        }
        public void _invalidateFlagBit5() { this.flagBit5 = null; }
        private Boolean hasSection2Ref;
        public Boolean hasSection2Ref() {
            if (this.hasSection2Ref != null)
                return this.hasSection2Ref;
            this.hasSection2Ref = (flagsByte() & 128) != 0;
            return this.hasSection2Ref;
        }
        public void _invalidateHasSection2Ref() { this.hasSection2Ref = null; }
        private Boolean hasStringItems;
        public Boolean hasStringItems() {
            if (this.hasStringItems != null)
                return this.hasStringItems;
            this.hasStringItems = (flagsByte() & 64) != 0;
            return this.hasStringItems;
        }
        public void _invalidateHasStringItems() { this.hasStringItems = null; }
        private Integer lowTwoBits;
        public Integer lowTwoBits() {
            if (this.lowTwoBits != null)
                return this.lowTwoBits;
            this.lowTwoBits = ((Number) (flagsByte() & 3)).intValue();
            return this.lowTwoBits;
        }
        public void _invalidateLowTwoBits() { this.lowTwoBits = null; }
        private Integer rawCondCount;
        public Integer rawCondCount() {
            if (this.rawCondCount != null)
                return this.rawCondCount;
            this.rawCondCount = ((Number) (flagsByte() >> 2 & 7)).intValue();
            return this.rawCondCount;
        }
        public void _invalidateRawCondCount() { this.rawCondCount = null; }
        private Bigend128U section2Index;
        private Integer extCondCount;
        private List<Bit6CondHeader> condHeaders;
        private byte[] alignAfterCondHeaders;
        private List<Bit6CondCoords> condCoords;
        private List<TrailingStringItem> items;
        private int flagsByte;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.CategoryBit6 _parent;
        public Bigend128U section2Index() { return section2Index; }
        public void setSection2Index(Bigend128U _v) { _dirty = true; section2Index = _v; }
        public Integer extCondCount() { return extCondCount; }
        public void setExtCondCount(Integer _v) { _dirty = true; extCondCount = _v; }
        public List<Bit6CondHeader> condHeaders() { return condHeaders; }
        public void setCondHeaders(List<Bit6CondHeader> _v) { _dirty = true; condHeaders = _v; }
        public byte[] alignAfterCondHeaders() { return alignAfterCondHeaders; }
        public void setAlignAfterCondHeaders(byte[] _v) { _dirty = true; alignAfterCondHeaders = _v; }
        public List<Bit6CondCoords> condCoords() { return condCoords; }
        public void setCondCoords(List<Bit6CondCoords> _v) { _dirty = true; condCoords = _v; }
        public List<TrailingStringItem> items() { return items; }
        public void setItems(List<TrailingStringItem> _v) { _dirty = true; items = _v; }
        public int flagsByte() { return flagsByte; }
        public void setFlagsByte(int _v) { _dirty = true; flagsByte = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.CategoryBit6 _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.CategoryBit6 _v) { _dirty = true; _parent = _v; }
    }
    public static class Bit6CondCoords extends KaitaiStruct.ReadWrite {
        public static Bit6CondCoords fromFile(String fileName) throws IOException {
            return new Bit6CondCoords(new ByteBufferKaitaiStream(fileName));
        }
        public Bit6CondCoords() {
            this(null, null, null);
        }

        public Bit6CondCoords(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Bit6CondCoords(KaitaiStream _io, LmoreShapesAttribute.Bit6Body _parent) {
            this(_io, _parent, null);
        }

        public Bit6CondCoords(KaitaiStream _io, LmoreShapesAttribute.Bit6Body _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.val0 = new Bigend128S(this._io);
            this.val0._read();
            this.val1 = new Bigend128S(this._io);
            this.val1._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.val0._fetchInstances();
            this.val1._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.val0._write_Seq(this._io);
            this.val1._write_Seq(this._io);
        }

        public void _check() {
            _dirty = false;
        }
        private Bigend128S val0;
        private Bigend128S val1;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.Bit6Body _parent;
        public Bigend128S val0() { return val0; }
        public void setVal0(Bigend128S _v) { _dirty = true; val0 = _v; }
        public Bigend128S val1() { return val1; }
        public void setVal1(Bigend128S _v) { _dirty = true; val1 = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.Bit6Body _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.Bit6Body _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Packed MSB-first condition header (6 bits per condition, byte-aligned after loop).
     * Cat_FilterBit6Conds (0x103a5830, cap 32, returning -15 above) filters 16-byte
     * entries solely by selector (excluding 1 when query bit 15 == 0, else 2) into
     * Wrap_Bit6Conds (0x103989b0) -> 0x10503b7c (0x1009c2a4 vector / 0x104ee9b0 getter);
     * 0x100c6ffc reads selector and signed coords, leaving the 4-bit code unused.
     */
    public static class Bit6CondHeader extends KaitaiStruct.ReadWrite {
        public static Bit6CondHeader fromFile(String fileName) throws IOException {
            return new Bit6CondHeader(new ByteBufferKaitaiStream(fileName));
        }
        public Bit6CondHeader() {
            this(null, null, null);
        }

        public Bit6CondHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Bit6CondHeader(KaitaiStream _io, LmoreShapesAttribute.Bit6Body _parent) {
            this(_io, _parent, null);
        }

        public Bit6CondHeader(KaitaiStream _io, LmoreShapesAttribute.Bit6Body _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.selector = this._io.readBitsIntBe(2);
            this.code = this._io.readBitsIntBe(4);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBitsIntBe(2, this.selector);
            this._io.writeBitsIntBe(4, this.code);
        }

        public void _check() {
            _dirty = false;
        }
        private long selector;
        private long code;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.Bit6Body _parent;
        public long selector() { return selector; }
        public void setSelector(long _v) { _dirty = true; selector = _v; }
        public long code() { return code; }
        public void setCode(long _v) { _dirty = true; code = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.Bit6Body _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.Bit6Body _v) { _dirty = true; _parent = _v; }
    }
    public static class Bit7Block extends KaitaiStruct.ReadWrite {
        public static Bit7Block fromFile(String fileName) throws IOException {
            return new Bit7Block(new ByteBufferKaitaiStream(fileName));
        }
        public Bit7Block() {
            this(null, null, null);
        }

        public Bit7Block(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Bit7Block(KaitaiStream _io, LmoreShapesAttribute.CategoryBit7 _parent) {
            this(_io, _parent, null);
        }

        public Bit7Block(KaitaiStream _io, LmoreShapesAttribute.CategoryBit7 _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.countMinus1 = this._io.readBitsIntBe(3);
            this.hasSequence = this._io.readBitsIntBe(1) != 0;
            this.hasTrailer = this._io.readBitsIntBe(1) != 0;
            this.recCountRaw = this._io.readBitsIntBe(3);
            if (recCountRaw() == 7) {
                this.recCountExt = this._io.readBitsIntBe(8);
            }
            if ( ((hasSequence()) && (countMinus1() > 0)) ) {
                this.sequence = new ArrayList<Boolean>();
                for (int i = 0; i < countMinus1(); i++) {
                    this.sequence.add(this._io.readBitsIntBe(1) != 0);
                }
            }
            this.alignAfterHeader = this._io.readBytes(0);
            if (recCount() > 0) {
                this.records = new ArrayList<Bit7Record>();
                for (int i = 0; i < recCount(); i++) {
                    Bit7Record _t_records = new Bit7Record(this._io, this, _root);
                    try {
                        _t_records._read();
                    } finally {
                        this.records.add(_t_records);
                    }
                }
            }
            if (hasTrailer()) {
                this.trailer = new ArrayList<Integer>();
                for (int i = 0; i < count(); i++) {
                    this.trailer.add(this._io.readU2le());
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (recCountRaw() == 7) {
            }
            if ( ((hasSequence()) && (countMinus1() > 0)) ) {
                for (int i = 0; i < this.sequence.size(); i++) {
                }
            }
            if (recCount() > 0) {
                for (int i = 0; i < this.records.size(); i++) {
                    this.records.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (hasTrailer()) {
                for (int i = 0; i < this.trailer.size(); i++) {
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBitsIntBe(3, this.countMinus1);
            this._io.writeBitsIntBe(1, (this.hasSequence ? 1 : 0));
            this._io.writeBitsIntBe(1, (this.hasTrailer ? 1 : 0));
            this._io.writeBitsIntBe(3, this.recCountRaw);
            if (recCountRaw() == 7) {
                this._io.writeBitsIntBe(8, this.recCountExt);
            }
            if ( ((hasSequence()) && (countMinus1() > 0)) ) {
                for (int i = 0; i < this.sequence.size(); i++) {
                    this._io.writeBitsIntBe(1, (this.sequence.get(((Number) (i)).intValue()) ? 1 : 0));
                }
            }
            this._io.writeBytes(this.alignAfterHeader);
            if (recCount() > 0) {
                for (int i = 0; i < this.records.size(); i++) {
                    this.records.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if (hasTrailer()) {
                for (int i = 0; i < this.trailer.size(); i++) {
                    this._io.writeU2le(this.trailer.get(((Number) (i)).intValue()));
                }
            }
        }

        public void _check() {
            if (recCountRaw() == 7) {
            }
            if ( ((hasSequence()) && (countMinus1() > 0)) ) {
                if (this.sequence.size() != countMinus1())
                    throw new ConsistencyError("sequence", countMinus1(), this.sequence.size());
                for (int i = 0; i < this.sequence.size(); i++) {
                }
            }
            if (this.alignAfterHeader.length != 0)
                throw new ConsistencyError("align_after_header", 0, this.alignAfterHeader.length);
            if (recCount() > 0) {
                if (this.records.size() != recCount())
                    throw new ConsistencyError("records", recCount(), this.records.size());
                for (int i = 0; i < this.records.size(); i++) {
                    if (!Objects.equals(this.records.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("records", _root(), this.records.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.records.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("records", this, this.records.get(((Number) (i)).intValue())._parent());
                }
            }
            if (hasTrailer()) {
                if (this.trailer.size() != count())
                    throw new ConsistencyError("trailer", count(), this.trailer.size());
                for (int i = 0; i < this.trailer.size(); i++) {
                }
            }
            _dirty = false;
        }
        private Integer count;
        public Integer count() {
            if (this.count != null)
                return this.count;
            this.count = ((Number) (((Number) (countMinus1())).intValue() + ((int) 1))).intValue();
            return this.count;
        }
        public void _invalidateCount() { this.count = null; }
        private Integer recCount;
        public Integer recCount() {
            if (this.recCount != null)
                return this.recCount;
            this.recCount = ((Number) ((recCountRaw() == 7 ? ((Number) (recCountExt())).intValue() : ((Number) (recCountRaw())).intValue()))).intValue();
            return this.recCount;
        }
        public void _invalidateRecCount() { this.recCount = null; }
        private long countMinus1;
        private boolean hasSequence;
        private boolean hasTrailer;
        private long recCountRaw;
        private Long recCountExt;
        private List<Boolean> sequence;
        private byte[] alignAfterHeader;
        private List<Bit7Record> records;
        private List<Integer> trailer;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.CategoryBit7 _parent;
        public long countMinus1() { return countMinus1; }
        public void setCountMinus1(long _v) { _dirty = true; countMinus1 = _v; }
        public boolean hasSequence() { return hasSequence; }
        public void setHasSequence(boolean _v) { _dirty = true; hasSequence = _v; }
        public boolean hasTrailer() { return hasTrailer; }
        public void setHasTrailer(boolean _v) { _dirty = true; hasTrailer = _v; }
        public long recCountRaw() { return recCountRaw; }
        public void setRecCountRaw(long _v) { _dirty = true; recCountRaw = _v; }
        public Long recCountExt() { return recCountExt; }
        public void setRecCountExt(Long _v) { _dirty = true; recCountExt = _v; }
        public List<Boolean> sequence() { return sequence; }
        public void setSequence(List<Boolean> _v) { _dirty = true; sequence = _v; }
        public byte[] alignAfterHeader() { return alignAfterHeader; }
        public void setAlignAfterHeader(byte[] _v) { _dirty = true; alignAfterHeader = _v; }
        public List<Bit7Record> records() { return records; }
        public void setRecords(List<Bit7Record> _v) { _dirty = true; records = _v; }
        public List<Integer> trailer() { return trailer; }
        public void setTrailer(List<Integer> _v) { _dirty = true; trailer = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.CategoryBit7 _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.CategoryBit7 _v) { _dirty = true; _parent = _v; }
    }
    public static class Bit7Record extends KaitaiStruct.ReadWrite {
        public static Bit7Record fromFile(String fileName) throws IOException {
            return new Bit7Record(new ByteBufferKaitaiStream(fileName));
        }
        public Bit7Record() {
            this(null, null, null);
        }

        public Bit7Record(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Bit7Record(KaitaiStream _io, LmoreShapesAttribute.Bit7Block _parent) {
            this(_io, _parent, null);
        }

        public Bit7Record(KaitaiStream _io, LmoreShapesAttribute.Bit7Block _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.category = this._io.readU1();
            this.value = new Bigend128U(this._io);
            this.value._read();
            if (category() == 66) {
                this.mask = this._io.readU1();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.value._fetchInstances();
            if (category() == 66) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.category);
            this.value._write_Seq(this._io);
            if (category() == 66) {
                this._io.writeU1(this.mask);
            }
        }

        public void _check() {
            if (category() == 66) {
            }
            _dirty = false;
        }
        private int category;
        private Bigend128U value;
        private Integer mask;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.Bit7Block _parent;
        public int category() { return category; }
        public void setCategory(int _v) { _dirty = true; category = _v; }
        public Bigend128U value() { return value; }
        public void setValue(Bigend128U _v) { _dirty = true; value = _v; }
        public Integer mask() { return mask; }
        public void setMask(Integer _v) { _dirty = true; mask = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.Bit7Block _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.Bit7Block _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Extra u2 shield key slot gated on code==2 in 0x103c9304 -> 0x103c903c.
     * When != 0xffff (-1), 0x103c917c calls 0x103addc4 on common_data section 7
     * (road_shield_entry '01CCCSSSSSS') and emits a type-6 attribute entry
     * (flags=[0x1082aeb4]); code==4 entries emit section 3/4 language strings.
     */
    public static class BitBranchExtraU16 extends KaitaiStruct.ReadWrite {
        public BitBranchExtraU16(boolean isSet) {
            this(null, null, null, isSet);
        }

        public BitBranchExtraU16(KaitaiStream _io, boolean isSet) {
            this(_io, null, null, isSet);
        }

        public BitBranchExtraU16(KaitaiStream _io, LmoreShapesAttribute.BitBranchGroup _parent, boolean isSet) {
            this(_io, _parent, null, isSet);
        }

        public BitBranchExtraU16(KaitaiStream _io, LmoreShapesAttribute.BitBranchGroup _parent, LmoreShapesAttribute _root, boolean isSet) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.isSet = isSet;
        }
        public void _read() {
            if (isSet()) {
                this.value = this._io.readU2le();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (isSet()) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (isSet()) {
                this._io.writeU2le(this.value);
            }
        }

        public void _check() {
            if (isSet()) {
            }
            _dirty = false;
        }
        private Integer value;
        private boolean isSet;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.BitBranchGroup _parent;
        public Integer value() { return value; }
        public void setValue(Integer _v) { _dirty = true; value = _v; }
        public boolean isSet() { return isSet; }
        public void setIsSet(boolean _v) { _dirty = true; isSet = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.BitBranchGroup _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.BitBranchGroup _v) { _dirty = true; _parent = _v; }
    }
    public static class BitBranchGroup extends KaitaiStruct.ReadWrite {
        public BitBranchGroup(int prevCodes, int prevN2) {
            this(null, null, null, prevCodes, prevN2);
        }

        public BitBranchGroup(KaitaiStream _io, int prevCodes, int prevN2) {
            this(_io, null, null, prevCodes, prevN2);
        }

        public BitBranchGroup(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int prevCodes, int prevN2) {
            this(_io, _parent, null, prevCodes, prevN2);
        }

        public BitBranchGroup(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, int prevCodes, int prevN2) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.prevCodes = prevCodes;
            this.prevN2 = prevN2;
        }
        public void _read() {
            this.runRaw = this._io.readBitsIntBe(2);
            this.c0 = this._io.readBitsIntBe(2);
            if (runRaw() >= 1) {
                this.c1 = this._io.readBitsIntBe(2);
            }
            if (runRaw() >= 2) {
                this.c2 = this._io.readBitsIntBe(2);
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0)) ) {
                this.extraEnabled = this._io.readBitsIntBe(1) != 0;
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                this.extraFlags = new ArrayList<Boolean>();
                for (int i = 0; i < totalN2Here(); i++) {
                    this.extraFlags.add(this._io.readBitsIntBe(1) != 0);
                }
            }
            if (runRaw() < 3) {
                this.alignBeforeValues = this._io.readBytes(0);
            }
            if (runRaw() < 3) {
                this.values = new ArrayList<Bigend128U>();
                for (int i = 0; i < totalCodesHere(); i++) {
                    Bigend128U _t_values = new Bigend128U(this._io);
                    try {
                        _t_values._read();
                    } finally {
                        this.values.add(_t_values);
                    }
                }
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                this.extraU16Slots = new ArrayList<BitBranchExtraU16>();
                for (int i = 0; i < totalN2Here(); i++) {
                    BitBranchExtraU16 _t_extraU16Slots = new BitBranchExtraU16(this._io, this, _root, extraFlags().get(((Number) (i)).intValue()));
                    try {
                        _t_extraU16Slots._read();
                    } finally {
                        this.extraU16Slots.add(_t_extraU16Slots);
                    }
                }
            }
            if (runRaw() == 3) {
                this.next = new BitBranchGroup(this._io, this, _root, totalCodesHere(), totalN2Here());
                this.next._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (runRaw() >= 1) {
            }
            if (runRaw() >= 2) {
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0)) ) {
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                for (int i = 0; i < this.extraFlags.size(); i++) {
                }
            }
            if (runRaw() < 3) {
            }
            if (runRaw() < 3) {
                for (int i = 0; i < this.values.size(); i++) {
                    this.values.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                for (int i = 0; i < this.extraU16Slots.size(); i++) {
                    this.extraU16Slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (runRaw() == 3) {
                this.next._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBitsIntBe(2, this.runRaw);
            this._io.writeBitsIntBe(2, this.c0);
            if (runRaw() >= 1) {
                this._io.writeBitsIntBe(2, this.c1);
            }
            if (runRaw() >= 2) {
                this._io.writeBitsIntBe(2, this.c2);
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0)) ) {
                this._io.writeBitsIntBe(1, (this.extraEnabled ? 1 : 0));
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                for (int i = 0; i < this.extraFlags.size(); i++) {
                    this._io.writeBitsIntBe(1, (this.extraFlags.get(((Number) (i)).intValue()) ? 1 : 0));
                }
            }
            if (runRaw() < 3) {
                this._io.writeBytes(this.alignBeforeValues);
            }
            if (runRaw() < 3) {
                for (int i = 0; i < this.values.size(); i++) {
                    this.values.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                for (int i = 0; i < this.extraU16Slots.size(); i++) {
                    this.extraU16Slots.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if (runRaw() == 3) {
                this.next._write_Seq(this._io);
            }
        }

        public void _check() {
            if (runRaw() >= 1) {
            }
            if (runRaw() >= 2) {
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0)) ) {
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                if (this.extraFlags.size() != totalN2Here())
                    throw new ConsistencyError("extra_flags", totalN2Here(), this.extraFlags.size());
                for (int i = 0; i < this.extraFlags.size(); i++) {
                }
            }
            if (runRaw() < 3) {
                if (this.alignBeforeValues.length != 0)
                    throw new ConsistencyError("align_before_values", 0, this.alignBeforeValues.length);
            }
            if (runRaw() < 3) {
                if (this.values.size() != totalCodesHere())
                    throw new ConsistencyError("values", totalCodesHere(), this.values.size());
                for (int i = 0; i < this.values.size(); i++) {
                }
            }
            if ( ((runRaw() < 3) && (totalN2Here() > 0) && (extraEnabled())) ) {
                if (this.extraU16Slots.size() != totalN2Here())
                    throw new ConsistencyError("extra_u16_slots", totalN2Here(), this.extraU16Slots.size());
                for (int i = 0; i < this.extraU16Slots.size(); i++) {
                    if (!Objects.equals(this.extraU16Slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("extra_u16_slots", _root(), this.extraU16Slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.extraU16Slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("extra_u16_slots", this, this.extraU16Slots.get(((Number) (i)).intValue())._parent());
                    if (this.extraU16Slots.get(((Number) (i)).intValue()).isSet() != extraFlags().get(((Number) (i)).intValue()))
                        throw new ConsistencyError("extra_u16_slots", extraFlags().get(((Number) (i)).intValue()), this.extraU16Slots.get(((Number) (i)).intValue()).isSet());
                }
            }
            if (runRaw() == 3) {
                if (!Objects.equals(this.next._root(), _root()))
                    throw new ConsistencyError("next", _root(), this.next._root());
                if (!Objects.equals(this.next._parent(), this))
                    throw new ConsistencyError("next", this, this.next._parent());
                if (this.next.prevCodes() != totalCodesHere())
                    throw new ConsistencyError("next", totalCodesHere(), this.next.prevCodes());
                if (this.next.prevN2() != totalN2Here())
                    throw new ConsistencyError("next", totalN2Here(), this.next.prevN2());
            }
            _dirty = false;
        }
        private Integer entriesHere;
        public Integer entriesHere() {
            if (this.entriesHere != null)
                return this.entriesHere;
            this.entriesHere = ((Number) ((runRaw() == 3 ? ((int) 3) : ((Number) (runRaw() + 1)).intValue()))).intValue();
            return this.entriesHere;
        }
        public void _invalidateEntriesHere() { this.entriesHere = null; }
        private Integer n2Here;
        public Integer n2Here() {
            if (this.n2Here != null)
                return this.n2Here;
            this.n2Here = ((Number) (((Number) (((c0() == 2 ? ((int) 1) : ((int) 0)) + ( ((runRaw() >= 1) && (c1() == 2))  ? ((int) 1) : ((int) 0))) + ( ((runRaw() >= 2) && (c2() == 2))  ? ((int) 1) : ((int) 0)))).intValue())).intValue();
            return this.n2Here;
        }
        public void _invalidateN2Here() { this.n2Here = null; }
        private Integer totalCodesHere;
        public Integer totalCodesHere() {
            if (this.totalCodesHere != null)
                return this.totalCodesHere;
            this.totalCodesHere = ((Number) (((Number) (prevCodes() + entriesHere())).intValue())).intValue();
            return this.totalCodesHere;
        }
        public void _invalidateTotalCodesHere() { this.totalCodesHere = null; }
        private Integer totalN2Here;
        public Integer totalN2Here() {
            if (this.totalN2Here != null)
                return this.totalN2Here;
            this.totalN2Here = ((Number) (((Number) (prevN2() + n2Here())).intValue())).intValue();
            return this.totalN2Here;
        }
        public void _invalidateTotalN2Here() { this.totalN2Here = null; }
        private long runRaw;
        private long c0;
        private Long c1;
        private Long c2;
        private Boolean extraEnabled;
        private List<Boolean> extraFlags;
        private byte[] alignBeforeValues;
        private List<Bigend128U> values;
        private List<BitBranchExtraU16> extraU16Slots;
        private BitBranchGroup next;
        private int prevCodes;
        private int prevN2;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public long runRaw() { return runRaw; }
        public void setRunRaw(long _v) { _dirty = true; runRaw = _v; }
        public long c0() { return c0; }
        public void setC0(long _v) { _dirty = true; c0 = _v; }
        public Long c1() { return c1; }
        public void setC1(Long _v) { _dirty = true; c1 = _v; }
        public Long c2() { return c2; }
        public void setC2(Long _v) { _dirty = true; c2 = _v; }
        public Boolean extraEnabled() { return extraEnabled; }
        public void setExtraEnabled(Boolean _v) { _dirty = true; extraEnabled = _v; }
        public List<Boolean> extraFlags() { return extraFlags; }
        public void setExtraFlags(List<Boolean> _v) { _dirty = true; extraFlags = _v; }
        public byte[] alignBeforeValues() { return alignBeforeValues; }
        public void setAlignBeforeValues(byte[] _v) { _dirty = true; alignBeforeValues = _v; }
        public List<Bigend128U> values() { return values; }
        public void setValues(List<Bigend128U> _v) { _dirty = true; values = _v; }
        public List<BitBranchExtraU16> extraU16Slots() { return extraU16Slots; }
        public void setExtraU16Slots(List<BitBranchExtraU16> _v) { _dirty = true; extraU16Slots = _v; }
        public BitBranchGroup next() { return next; }
        public void setNext(BitBranchGroup _v) { _dirty = true; next = _v; }
        public int prevCodes() { return prevCodes; }
        public void setPrevCodes(int _v) { _dirty = true; prevCodes = _v; }
        public int prevN2() { return prevN2; }
        public void setPrevN2(int _v) { _dirty = true; prevN2 = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Presence-mask bits 0/1 field (MyGlobal 0x103c9304 -> 0x103c6a68).
     * Populates cat+0x58 / cat+0x5c (0x504-stride shield/language slots + type-6
     * bit_branch_extra_u16), copied to edge+0x1c / edge+0x20 (0x103c6110) and read
     * via 0x103c654c (wrapper 0x103ac768). MyEarly (0x10333dec -> 0x10331d4c) passes
     * category word bit 9 into this decoder, whereas MyGlobal passes 0 (0x103cc6b4).
     */
    public static class CategoryBit1 extends KaitaiStruct.ReadWrite {
        public CategoryBit1(boolean hasBit0) {
            this(null, null, null, hasBit0);
        }

        public CategoryBit1(KaitaiStream _io, boolean hasBit0) {
            this(_io, null, null, hasBit0);
        }

        public CategoryBit1(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPreHuffman _parent, boolean hasBit0) {
            this(_io, _parent, null, hasBit0);
        }

        public CategoryBit1(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPreHuffman _parent, LmoreShapesAttribute _root, boolean hasBit0) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.hasBit0 = hasBit0;
        }
        public void _read() {
            if (hasBit0()) {
                this.varintVal = new Bigend128U(this._io);
                this.varintVal._read();
            }
            if (!(hasBit0())) {
                this.bitBranch = new TrailingBitBranch(this._io, this, _root);
                this.bitBranch._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasBit0()) {
                this.varintVal._fetchInstances();
            }
            if (!(hasBit0())) {
                this.bitBranch._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (hasBit0()) {
                this.varintVal._write_Seq(this._io);
            }
            if (!(hasBit0())) {
                this.bitBranch._write_Seq(this._io);
            }
        }

        public void _check() {
            if (hasBit0()) {
            }
            if (!(hasBit0())) {
                if (!Objects.equals(this.bitBranch._root(), _root()))
                    throw new ConsistencyError("bit_branch", _root(), this.bitBranch._root());
                if (!Objects.equals(this.bitBranch._parent(), this))
                    throw new ConsistencyError("bit_branch", this, this.bitBranch._parent());
            }
            _dirty = false;
        }
        private Bigend128U varintVal;
        private TrailingBitBranch bitBranch;
        private boolean hasBit0;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingCategoryPreHuffman _parent;
        public Bigend128U varintVal() { return varintVal; }
        public void setVarintVal(Bigend128U _v) { _dirty = true; varintVal = _v; }
        public TrailingBitBranch bitBranch() { return bitBranch; }
        public void setBitBranch(TrailingBitBranch _v) { _dirty = true; bitBranch = _v; }
        public boolean hasBit0() { return hasBit0; }
        public void setHasBit0(boolean _v) { _dirty = true; hasBit0 = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingCategoryPreHuffman _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingCategoryPreHuffman _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Presence-mask bit 10 counted string items (0x103c8e98 -> 0x103c7c34).
     * Parsed by Wrap_Bit10Strings (0x103986fc) -> 0x10505be0 -> Bit10_MediaParse
     * (0x104fc7bc / 0x104fbde8 / 0x104fb67c) and length-prefixed extractor 0x104f40fc.
     * Prefixes: 'B' (type 1, always paired 1:1 with 'E' across A4/A12/K8), 'C' (type 4),
     * 'E' (type 2). Absent on F11 (0 items). Validated across 100% of A4 (43,011 items),
     * A12 (47,606 items), and K8 (4,931 items): every 'B' item follows
     * `B<decimal_id>;<part_1>|<part_2>|...|<part_k>;`, where each `|`-part concatenates
     * `<tag><decimal_len>,<N bytes>` tokens `%MN=`, `%ML=`, `%MD=`, `%MT=`, plus `%EA=`
     * at the end of the final part.
     */
    public static class CategoryBit10 extends KaitaiStruct.ReadWrite {
        public static CategoryBit10 fromFile(String fileName) throws IOException {
            return new CategoryBit10(new ByteBufferKaitaiStream(fileName));
        }
        public CategoryBit10() {
            this(null, null, null);
        }

        public CategoryBit10(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CategoryBit10(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent) {
            this(_io, _parent, null);
        }

        public CategoryBit10(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.byteLen = new Bigend128U(this._io);
            this.byteLen._read();
            this._raw_body = this._io.readBytes(byteLen().value());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new Bit10Body(_io__raw_body, this, _root);
            this.body._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.byteLen._fetchInstances();
            this.body._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.byteLen._write_Seq(this._io);
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(byteLen().value());
            this._io.addChildStream(_io__raw_body);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (byteLen().value()));
                final CategoryBit10 _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != byteLen().value())
                            throw new ConsistencyError("raw(body)", byteLen().value(), _this._raw_body.length);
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
        private Bigend128U byteLen;
        private Bit10Body body;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingCategoryPostHuffman _parent;
        private byte[] _raw_body;
        public Bigend128U byteLen() { return byteLen; }
        public void setByteLen(Bigend128U _v) { _dirty = true; byteLen = _v; }
        public Bit10Body body() { return body; }
        public void setBody(Bit10Body _v) { _dirty = true; body = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingCategoryPostHuffman _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingCategoryPostHuffman _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }

    /**
     * Presence-mask bit 12 field (MyGlobal 0x103c8d28 -> cat+0x14, copied by
     * 0x103c6108 to edge+0x24; getters 0x103c6584 [callers 0x103acba4, 0x103dec38]
     * and 0x103c64a4 [callers 0x103ac578, 0x103dec54]); F11 uses it as an ADAS
     * ordinal indexing adas.binary. (Sibling category_bit15 bit15_byte at cat+0x10,
     * 0x103c8d80 -> edge+0x70, is consumed by 0x103a5920 at 0x10398a38.)
     * MyEarly difference (0x103355d0..0x103357b4): MyEarly omits bit 12 here and
     * instead reads a 1-byte signed s1 for bit 12 at the very end after bit 5.
     */
    public static class CategoryBit12 extends KaitaiStruct.ReadWrite {
        public static CategoryBit12 fromFile(String fileName) throws IOException {
            return new CategoryBit12(new ByteBufferKaitaiStream(fileName));
        }
        public CategoryBit12() {
            this(null, null, null);
        }

        public CategoryBit12(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CategoryBit12(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPreHuffman _parent) {
            this(_io, _parent, null);
        }

        public CategoryBit12(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPreHuffman _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.adasOrdinal = new Bigend128U(this._io);
            this.adasOrdinal._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.adasOrdinal._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.adasOrdinal._write_Seq(this._io);
        }

        public void _check() {
            _dirty = false;
        }
        private Bigend128U adasOrdinal;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingCategoryPreHuffman _parent;
        public Bigend128U adasOrdinal() { return adasOrdinal; }
        public void setAdasOrdinal(Bigend128U _v) { _dirty = true; adasOrdinal = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingCategoryPreHuffman _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingCategoryPreHuffman _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Presence-mask bit 2 high-bit-terminated byte list (MyGlobal 0x103c8db8 ->
     * 0x103c6988). Each 7-bit payload byte b undergoes bit permutation
     * ((b & 7) << 4) | ((b & 0x18) >> 1) | ((b & 0x40) >> 5) | ((b & 0x20) >> 5)
     * and appends into a string at cat+0x18 (copied to edge+0x3c; reverse traversal
     * toggles bit 0 ^= 1 in 0x103a5ae4). Exposed by 0x103c63f4 -> wrapper
     * 0x103ac92c (zero direct BL callers in NavMapPluginMyGlobal.dll).
     * MyEarly difference (0x103356a8 -> 0x103356c4): decodes bit 6 (0x103349b0)
     * before bit 2 (0x1033399c), allocates 642-byte bit 10 slots vs MyGlobal's
     * 1284-byte slots, and has no f11_bit9_extension or ADAS consumer.
     */
    public static class CategoryBit2 extends KaitaiStruct.ReadWrite {
        public static CategoryBit2 fromFile(String fileName) throws IOException {
            return new CategoryBit2(new ByteBufferKaitaiStream(fileName));
        }
        public CategoryBit2() {
            this(null, null, null);
        }

        public CategoryBit2(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CategoryBit2(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPreHuffman _parent) {
            this(_io, _parent, null);
        }

        public CategoryBit2(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPreHuffman _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.items = new ArrayList<Integer>();
            {
                int _it;
                int i = 0;
                do {
                    _it = this._io.readU1();
                    this.items.add(_it);
                    i++;
                } while (!((_it & 128) != 0));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.items.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.items.size(); i++) {
                this._io.writeU1(this.items.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.items.size() == 0)
                throw new ConsistencyError("items", 0, this.items.size());
            for (int i = 0; i < this.items.size(); i++) {
                {
                    int _it = this.items.get(((Number) (i)).intValue());
                    if (((_it & 128) != 0) != (i == this.items.size() - 1))
                        throw new ConsistencyError("items", i == this.items.size() - 1, (_it & 128) != 0);
                }
            }
            _dirty = false;
        }
        private List<Integer> items;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingCategoryPreHuffman _parent;
        public List<Integer> items() { return items; }
        public void setItems(List<Integer> _v) { _dirty = true; items = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingCategoryPreHuffman _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingCategoryPreHuffman _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Presence-mask bit 5 B/C/E category chain (0x103cc4bc -> 0x103cbd10 -> 0x103cbe10).
     * Populates 0x504-stride name/phoneme string slots via 0x103e0370 (%ON=, %PN=, %&R=,
     * %@X=, %@T=1,B|T|% and phoneme type-4); consumed by Wrap_Bit5Strings (0x103986b0)
     * at 0x104b7e60..0x104b8250 (0x104b3f48 checking types 1/2/4) and 0x10505b20.
     */
    public static class CategoryBit5 extends KaitaiStruct.ReadWrite {
        public static CategoryBit5 fromFile(String fileName) throws IOException {
            return new CategoryBit5(new ByteBufferKaitaiStream(fileName));
        }
        public CategoryBit5() {
            this(null, null, null);
        }

        public CategoryBit5(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CategoryBit5(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent) {
            this(_io, _parent, null);
        }

        public CategoryBit5(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.elements = new ArrayList<Bit5Element>();
            {
                Bit5Element _it;
                int i = 0;
                do {
                    Bit5Element _t_elements = new Bit5Element(this._io, this, _root);
                    try {
                        _t_elements._read();
                    } finally {
                        _it = _t_elements;
                        this.elements.add(_it);
                    }
                    i++;
                } while (!(_it.isLast()));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.elements.size(); i++) {
                this.elements.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.elements.size(); i++) {
                this.elements.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.elements.size() == 0)
                throw new ConsistencyError("elements", 0, this.elements.size());
            for (int i = 0; i < this.elements.size(); i++) {
                if (!Objects.equals(this.elements.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("elements", _root(), this.elements.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.elements.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("elements", this, this.elements.get(((Number) (i)).intValue())._parent());
                {
                    Bit5Element _it = this.elements.get(((Number) (i)).intValue());
                    if (_it.isLast() != (i == this.elements.size() - 1))
                        throw new ConsistencyError("elements", i == this.elements.size() - 1, _it.isLast());
                }
            }
            _dirty = false;
        }
        private List<Bit5Element> elements;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingCategoryPostHuffman _parent;
        public List<Bit5Element> elements() { return elements; }
        public void setElements(List<Bit5Element> _v) { _dirty = true; elements = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingCategoryPostHuffman _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingCategoryPostHuffman _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Presence-mask bit 6 section-2 reference, packed conditions, and optional string items (0x103cae44).
     */
    public static class CategoryBit6 extends KaitaiStruct.ReadWrite {
        public static CategoryBit6 fromFile(String fileName) throws IOException {
            return new CategoryBit6(new ByteBufferKaitaiStream(fileName));
        }
        public CategoryBit6() {
            this(null, null, null);
        }

        public CategoryBit6(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CategoryBit6(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent) {
            this(_io, _parent, null);
        }

        public CategoryBit6(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.byteLen = new Bigend128U(this._io);
            this.byteLen._read();
            this.flagsByte = this._io.readU1();
            this._raw_body = this._io.readBytes(byteLen().value());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new Bit6Body(_io__raw_body, this, _root, flagsByte());
            this.body._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.byteLen._fetchInstances();
            this.body._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.byteLen._write_Seq(this._io);
            this._io.writeU1(this.flagsByte);
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(byteLen().value());
            this._io.addChildStream(_io__raw_body);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (byteLen().value()));
                final CategoryBit6 _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != byteLen().value())
                            throw new ConsistencyError("raw(body)", byteLen().value(), _this._raw_body.length);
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
            if (this.body.flagsByte() != flagsByte())
                throw new ConsistencyError("body", flagsByte(), this.body.flagsByte());
            _dirty = false;
        }
        private Bigend128U byteLen;
        private int flagsByte;
        private Bit6Body body;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingCategoryPostHuffman _parent;
        private byte[] _raw_body;
        public Bigend128U byteLen() { return byteLen; }
        public void setByteLen(Bigend128U _v) { _dirty = true; byteLen = _v; }
        public int flagsByte() { return flagsByte; }
        public void setFlagsByte(int _v) { _dirty = true; flagsByte = _v; }
        public Bit6Body body() { return body; }
        public void setBody(Bit6Body _v) { _dirty = true; body = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingCategoryPostHuffman _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingCategoryPostHuffman _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }

    /**
     * Presence-mask bit 7 'B'/'C'/'E' category record field (0x103c9408 -> 0x103c790c);
     * two 180-byte native blocks when header chain is non-empty (Cat_GetBit7 0x103a5bd8
     * copies block0 at cat+0x60 and [cat+0x114] when chained, reversing on clear dir bit).
     * Consumed by Wrap_Bit7 (0x103988d0) at 0x10501b88 (road class {2,3,13,15}),
     * 0x10501ddc (motorway/highway types 9/1/2), and 0x105037f0 (route/lane builder 0x104f5750).
     */
    public static class CategoryBit7 extends KaitaiStruct.ReadWrite {
        public CategoryBit7(boolean hasChain) {
            this(null, null, null, hasChain);
        }

        public CategoryBit7(KaitaiStream _io, boolean hasChain) {
            this(_io, null, null, hasChain);
        }

        public CategoryBit7(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent, boolean hasChain) {
            this(_io, _parent, null, hasChain);
        }

        public CategoryBit7(KaitaiStream _io, LmoreShapesAttribute.TrailingCategoryPostHuffman _parent, LmoreShapesAttribute _root, boolean hasChain) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.hasChain = hasChain;
        }
        public void _read() {
            this.block0 = new Bit7Block(this._io, this, _root);
            this.block0._read();
            if (hasChain()) {
                this.block1 = new Bit7Block(this._io, this, _root);
                this.block1._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.block0._fetchInstances();
            if (hasChain()) {
                this.block1._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.block0._write_Seq(this._io);
            if (hasChain()) {
                this.block1._write_Seq(this._io);
            }
        }

        public void _check() {
            if (!Objects.equals(this.block0._root(), _root()))
                throw new ConsistencyError("block0", _root(), this.block0._root());
            if (!Objects.equals(this.block0._parent(), this))
                throw new ConsistencyError("block0", this, this.block0._parent());
            if (hasChain()) {
                if (!Objects.equals(this.block1._root(), _root()))
                    throw new ConsistencyError("block1", _root(), this.block1._root());
                if (!Objects.equals(this.block1._parent(), this))
                    throw new ConsistencyError("block1", this, this.block1._parent());
            }
            _dirty = false;
        }
        private Bit7Block block0;
        private Bit7Block block1;
        private boolean hasChain;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingCategoryPostHuffman _parent;
        public Bit7Block block0() { return block0; }
        public void setBlock0(Bit7Block _v) { _dirty = true; block0 = _v; }
        public Bit7Block block1() { return block1; }
        public void setBlock1(Bit7Block _v) { _dirty = true; block1 = _v; }
        public boolean hasChain() { return hasChain; }
        public void setHasChain(boolean _v) { _dirty = true; hasChain = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingCategoryPostHuffman _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingCategoryPostHuffman _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Packed MSB-first 10-bit curvature ranks (sentinel 1023; midpoint 511), byte-padded.
     */
    public static class CurvatureRanksBlock extends KaitaiStruct.ReadWrite {
        public CurvatureRanksBlock(long entryCount) {
            this(null, null, null, entryCount);
        }

        public CurvatureRanksBlock(KaitaiStream _io, long entryCount) {
            this(_io, null, null, entryCount);
        }

        public CurvatureRanksBlock(KaitaiStream _io, LmoreShapesAttribute.F11Bit9Extension _parent, long entryCount) {
            this(_io, _parent, null, entryCount);
        }

        public CurvatureRanksBlock(KaitaiStream _io, LmoreShapesAttribute.F11Bit9Extension _parent, LmoreShapesAttribute _root, long entryCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.entryCount = entryCount;
        }
        public void _read() {
            this.ranks = new ArrayList<Long>();
            for (int i = 0; i < entryCount(); i++) {
                this.ranks.add(this._io.readBitsIntBe(10));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.ranks.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.ranks.size(); i++) {
                this._io.writeBitsIntBe(10, this.ranks.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.ranks.size() != entryCount())
                throw new ConsistencyError("ranks", entryCount(), this.ranks.size());
            for (int i = 0; i < this.ranks.size(); i++) {
            }
            _dirty = false;
        }
        private List<Long> ranks;
        private long entryCount;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.F11Bit9Extension _parent;
        public List<Long> ranks() { return ranks; }
        public void setRanks(List<Long> _v) { _dirty = true; ranks = _v; }
        public long entryCount() { return entryCount; }
        public void setEntryCount(long _v) { _dirty = true; entryCount = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.F11Bit9Extension _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.F11Bit9Extension _v) { _dirty = true; _parent = _v; }
    }

    /**
     * F11 primary-mask bit-9 trailing geometry-profile / auxiliary vector extension
     * (0x103cc224 -> 0x103cb868, docs/f11-attribute-extension.md).
     * Verified across all 11,279,052 F11 extensions spanning all 15 flag bytes (0x02,
     * 0xc0, 0xc4, 0xcc, 0xce, 0xd0, 0xd4, 0xdc, 0xde, 0xf0, 0xf2, 0xf4, 0xf6, 0xfc,
     * 0xfe; 0 on A4/A12/K8). Profile builders F11Ext_BuildEdge1 (0x103c53a4 at 0x103c6304,
     * forward) & F11Ext_BuildEdge0 (0x103c47dc at 0x103c63dc via 0x103c6354, opposite):
     * term_u16_a ([ext+0x42]) & high_items ([ext+0x24]) attach at category index 0,
     * while term_u16_b ([ext+0x44]) & low_items ([ext+0x34]) attach at cat_end - 1;
     * reverse-edge builder fills missing endpoints with sentinel 91000, negates grade_words,
     * reverses curvature_col as 1022 - rank (preserving 1023), and shifts heading_col by +/-127.
     * ADASIS v2 ProfileShort (<PS>, 0x100d2ca0 -> 0x101d1200 -> 0x101d0104) physical units:
     *   - curvature_col: ADASIS v2 10-bit non-linear Curvature code passed unmodified
     *     to ProfileType=1 (0x101d0284; midpoint 511, unknown 1023).
     *   - grade_words (s2): slope angle in 0.001 degrees (millidegrees; missing
     *     sentinel 91000 mapped to 1023 at 0x101caf68). ProfileType=4 (0x101d037c)
     *     computes round(tan(angle * pi/180000) * 1000.0 + 511.5) -> ADASIS v2
     *     Linear Slope in 0.1% grade units centered at 511 (0..1022 = -51.1%..+51.1%).
     *   - heading_col (u1): quantized angle in 1.417 deg units (0..254, sentinel 255).
     *     0x101cb5d4 / 0x101cbadc reverses via (b <= 127 ? b + 127 : b - 127) and
     *     scales by * 1.417 -> integer degrees (unknown 1023); ProfileType=8
     *     (0x101d02a4) converts back via * 0.7057163020465772 (1/1.417) + 0.5.
     */
    public static class F11Bit9Extension extends KaitaiStruct.ReadWrite {
        public F11Bit9Extension(long runSum) {
            this(null, null, null, runSum);
        }

        public F11Bit9Extension(KaitaiStream _io, long runSum) {
            this(_io, null, null, runSum);
        }

        public F11Bit9Extension(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, long runSum) {
            this(_io, _parent, null, runSum);
        }

        public F11Bit9Extension(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, long runSum) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.runSum = runSum;
        }
        public void _read() {
            this.flagByte = this._io.readU1();
            if (hasAuxVec()) {
                this.auxLen = this._io.readU1();
            }
            if (hasAuxVec()) {
                this.auxVals = new ArrayList<AuxMovementByte>();
                for (int i = 0; i < auxLen(); i++) {
                    AuxMovementByte _t_auxVals = new AuxMovementByte(this._io, this, _root);
                    try {
                        _t_auxVals._read();
                    } finally {
                        this.auxVals.add(_t_auxVals);
                    }
                }
            }
            if (hasBaseLen()) {
                this.baseLen = new Bigend128U(this._io);
                this.baseLen._read();
            }
            if (hasNibCounts()) {
                this.nibCounts = this._io.readU1();
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                this.headingCol = new ArrayList<Integer>();
                for (int i = 0; i < columnEntryCount(); i++) {
                    this.headingCol.add(this._io.readU1());
                }
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                this._raw_curvatureCol = this._io.readBytes((columnEntryCount() * 10 + 7) / 8);
                KaitaiStream _io__raw_curvatureCol = new ByteBufferKaitaiStream(this._raw_curvatureCol);
                this.curvatureCol = new CurvatureRanksBlock(_io__raw_curvatureCol, this, _root, columnEntryCount());
                this.curvatureCol._read();
            }
            if ( ((hasGradeWords()) && (columnEntryCount() > 0)) ) {
                this.gradeWords = new ArrayList<Short>();
                for (int i = 0; i < columnEntryCount(); i++) {
                    this.gradeWords.add(this._io.readS2le());
                }
            }
            if ( ((hasHighItems()) && (packed32HiCount() > 0)) ) {
                this._raw_highItems = new ArrayList<byte[]>();
                this.highItems = new ArrayList<Packed32Item>();
                for (int i = 0; i < packed32HiCount(); i++) {
                    this._raw_highItems.add(this._io.readBytes(4));
                    KaitaiStream _io__raw_highItems = new ByteBufferKaitaiStream(this._raw_highItems.get(i));
                    Packed32Item _t_highItems = new Packed32Item(_io__raw_highItems, this, _root);
                    try {
                        _t_highItems._read();
                    } finally {
                        this.highItems.add(_t_highItems);
                    }
                }
            }
            if ( ((hasLowItems()) && (packed32LoCount() > 0)) ) {
                this._raw_lowItems = new ArrayList<byte[]>();
                this.lowItems = new ArrayList<Packed32Item>();
                for (int i = 0; i < packed32LoCount(); i++) {
                    this._raw_lowItems.add(this._io.readBytes(4));
                    KaitaiStream _io__raw_lowItems = new ByteBufferKaitaiStream(this._raw_lowItems.get(i));
                    Packed32Item _t_lowItems = new Packed32Item(_io__raw_lowItems, this, _root);
                    try {
                        _t_lowItems._read();
                    } finally {
                        this.lowItems.add(_t_lowItems);
                    }
                }
            }
            if (hasTermU16A()) {
                this.termU16A = this._io.readS2le();
            }
            if (hasTermU16B()) {
                this.termU16B = this._io.readS2le();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasAuxVec()) {
            }
            if (hasAuxVec()) {
                for (int i = 0; i < this.auxVals.size(); i++) {
                    this.auxVals.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (hasBaseLen()) {
                this.baseLen._fetchInstances();
            }
            if (hasNibCounts()) {
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                for (int i = 0; i < this.headingCol.size(); i++) {
                }
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                this.curvatureCol._fetchInstances();
            }
            if ( ((hasGradeWords()) && (columnEntryCount() > 0)) ) {
                for (int i = 0; i < this.gradeWords.size(); i++) {
                }
            }
            if ( ((hasHighItems()) && (packed32HiCount() > 0)) ) {
                for (int i = 0; i < this.highItems.size(); i++) {
                    this.highItems.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if ( ((hasLowItems()) && (packed32LoCount() > 0)) ) {
                for (int i = 0; i < this.lowItems.size(); i++) {
                    this.lowItems.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (hasTermU16A()) {
            }
            if (hasTermU16B()) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.flagByte);
            if (hasAuxVec()) {
                this._io.writeU1(this.auxLen);
            }
            if (hasAuxVec()) {
                for (int i = 0; i < this.auxVals.size(); i++) {
                    this.auxVals.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if (hasBaseLen()) {
                this.baseLen._write_Seq(this._io);
            }
            if (hasNibCounts()) {
                this._io.writeU1(this.nibCounts);
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                for (int i = 0; i < this.headingCol.size(); i++) {
                    this._io.writeU1(this.headingCol.get(((Number) (i)).intValue()));
                }
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                final KaitaiStream _io__raw_curvatureCol = new ByteBufferKaitaiStream((columnEntryCount() * 10 + 7) / 8);
                this._io.addChildStream(_io__raw_curvatureCol);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + ((columnEntryCount() * 10 + 7) / 8));
                    final F11Bit9Extension _this = this;
                    _io__raw_curvatureCol.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_curvatureCol = _io__raw_curvatureCol.toByteArray();
                            if (_this._raw_curvatureCol.length != (columnEntryCount() * 10 + 7) / 8)
                                throw new ConsistencyError("raw(curvature_col)", (columnEntryCount() * 10 + 7) / 8, _this._raw_curvatureCol.length);
                            parent.writeBytes(_this._raw_curvatureCol);
                        }
                    });
                }
                this.curvatureCol._write_Seq(_io__raw_curvatureCol);
            }
            if ( ((hasGradeWords()) && (columnEntryCount() > 0)) ) {
                for (int i = 0; i < this.gradeWords.size(); i++) {
                    this._io.writeS2le(this.gradeWords.get(((Number) (i)).intValue()));
                }
            }
            if ( ((hasHighItems()) && (packed32HiCount() > 0)) ) {
                this._raw_highItems = new ArrayList<byte[]>();
                for (int i = 0; i < this.highItems.size(); i++) {
                    final KaitaiStream _io__raw_highItems = new ByteBufferKaitaiStream(4);
                    this._io.addChildStream(_io__raw_highItems);
                    {
                        long _pos2 = this._io.pos();
                        this._io.seek(this._io.pos() + (4));
                        final F11Bit9Extension _this = this;
                        final int _i = i;
                        _io__raw_highItems.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                            @Override
                            protected void write(KaitaiStream parent) {
                                _this._raw_highItems.add(_io__raw_highItems.toByteArray());
                                if (_this._raw_highItems.get(((Number) (_i)).intValue()).length != 4)
                                    throw new ConsistencyError("raw(high_items)", 4, _this._raw_highItems.get(((Number) (_i)).intValue()).length);
                                parent.writeBytes(_this._raw_highItems.get(((Number) (_i)).intValue()));
                            }
                        });
                    }
                    this.highItems.get(((Number) (i)).intValue())._write_Seq(_io__raw_highItems);
                }
            }
            if ( ((hasLowItems()) && (packed32LoCount() > 0)) ) {
                this._raw_lowItems = new ArrayList<byte[]>();
                for (int i = 0; i < this.lowItems.size(); i++) {
                    final KaitaiStream _io__raw_lowItems = new ByteBufferKaitaiStream(4);
                    this._io.addChildStream(_io__raw_lowItems);
                    {
                        long _pos2 = this._io.pos();
                        this._io.seek(this._io.pos() + (4));
                        final F11Bit9Extension _this = this;
                        final int _i = i;
                        _io__raw_lowItems.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                            @Override
                            protected void write(KaitaiStream parent) {
                                _this._raw_lowItems.add(_io__raw_lowItems.toByteArray());
                                if (_this._raw_lowItems.get(((Number) (_i)).intValue()).length != 4)
                                    throw new ConsistencyError("raw(low_items)", 4, _this._raw_lowItems.get(((Number) (_i)).intValue()).length);
                                parent.writeBytes(_this._raw_lowItems.get(((Number) (_i)).intValue()));
                            }
                        });
                    }
                    this.lowItems.get(((Number) (i)).intValue())._write_Seq(_io__raw_lowItems);
                }
            }
            if (hasTermU16A()) {
                this._io.writeS2le(this.termU16A);
            }
            if (hasTermU16B()) {
                this._io.writeS2le(this.termU16B);
            }
        }

        public void _check() {
            if (hasAuxVec()) {
            }
            if (hasAuxVec()) {
                if (this.auxVals.size() != auxLen())
                    throw new ConsistencyError("aux_vals", auxLen(), this.auxVals.size());
                for (int i = 0; i < this.auxVals.size(); i++) {
                    if (!Objects.equals(this.auxVals.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("aux_vals", _root(), this.auxVals.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.auxVals.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("aux_vals", this, this.auxVals.get(((Number) (i)).intValue())._parent());
                }
            }
            if (hasBaseLen()) {
            }
            if (hasNibCounts()) {
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                if (this.headingCol.size() != columnEntryCount())
                    throw new ConsistencyError("heading_col", columnEntryCount(), this.headingCol.size());
                for (int i = 0; i < this.headingCol.size(); i++) {
                }
            }
            if ( ((hasPairsCols()) && (columnEntryCount() > 0)) ) {
                if (!Objects.equals(this.curvatureCol._root(), _root()))
                    throw new ConsistencyError("curvature_col", _root(), this.curvatureCol._root());
                if (!Objects.equals(this.curvatureCol._parent(), this))
                    throw new ConsistencyError("curvature_col", this, this.curvatureCol._parent());
                if (this.curvatureCol.entryCount() != columnEntryCount())
                    throw new ConsistencyError("curvature_col", columnEntryCount(), this.curvatureCol.entryCount());
            }
            if ( ((hasGradeWords()) && (columnEntryCount() > 0)) ) {
                if (this.gradeWords.size() != columnEntryCount())
                    throw new ConsistencyError("grade_words", columnEntryCount(), this.gradeWords.size());
                for (int i = 0; i < this.gradeWords.size(); i++) {
                }
            }
            if ( ((hasHighItems()) && (packed32HiCount() > 0)) ) {
                if (this.highItems.size() != packed32HiCount())
                    throw new ConsistencyError("high_items", packed32HiCount(), this.highItems.size());
                for (int i = 0; i < this.highItems.size(); i++) {
                    if (!Objects.equals(this.highItems.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("high_items", _root(), this.highItems.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.highItems.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("high_items", this, this.highItems.get(((Number) (i)).intValue())._parent());
                }
            }
            if ( ((hasLowItems()) && (packed32LoCount() > 0)) ) {
                if (this.lowItems.size() != packed32LoCount())
                    throw new ConsistencyError("low_items", packed32LoCount(), this.lowItems.size());
                for (int i = 0; i < this.lowItems.size(); i++) {
                    if (!Objects.equals(this.lowItems.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("low_items", _root(), this.lowItems.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.lowItems.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("low_items", this, this.lowItems.get(((Number) (i)).intValue())._parent());
                }
            }
            if (hasTermU16A()) {
            }
            if (hasTermU16B()) {
            }
            _dirty = false;
        }
        private Long baseLenVal;
        public Long baseLenVal() {
            if (this.baseLenVal != null)
                return this.baseLenVal;
            this.baseLenVal = ((Number) ((hasBaseLen() ? ((Number) (baseLen().value())).longValue() : ((long) 0)))).longValue();
            return this.baseLenVal;
        }
        public void _invalidateBaseLenVal() { this.baseLenVal = null; }
        private Long columnEntryCount;
        public Long columnEntryCount() {
            if (this.columnEntryCount != null)
                return this.columnEntryCount;
            this.columnEntryCount = ((Number) (( ((hasBaseLen()) && ((baseLenVal() + runSum()) - 1 > 0))  ? ((Number) ((baseLenVal() + runSum()) - 1)).longValue() : ((long) 0)))).longValue();
            return this.columnEntryCount;
        }
        public void _invalidateColumnEntryCount() { this.columnEntryCount = null; }
        private Boolean hasAuxVec;
        public Boolean hasAuxVec() {
            if (this.hasAuxVec != null)
                return this.hasAuxVec;
            this.hasAuxVec = (flagByte() & 2) != 0;
            return this.hasAuxVec;
        }
        public void _invalidateHasAuxVec() { this.hasAuxVec = null; }
        private Boolean hasBaseLen;
        public Boolean hasBaseLen() {
            if (this.hasBaseLen != null)
                return this.hasBaseLen;
            this.hasBaseLen = (flagByte() & 192) != 0;
            return this.hasBaseLen;
        }
        public void _invalidateHasBaseLen() { this.hasBaseLen = null; }
        private Boolean hasGradeWords;
        public Boolean hasGradeWords() {
            if (this.hasGradeWords != null)
                return this.hasGradeWords;
            this.hasGradeWords = (flagByte() & 64) != 0;
            return this.hasGradeWords;
        }
        public void _invalidateHasGradeWords() { this.hasGradeWords = null; }
        private Boolean hasHighItems;
        public Boolean hasHighItems() {
            if (this.hasHighItems != null)
                return this.hasHighItems;
            this.hasHighItems = (flagByte() & 32) != 0;
            return this.hasHighItems;
        }
        public void _invalidateHasHighItems() { this.hasHighItems = null; }
        private Boolean hasLowItems;
        public Boolean hasLowItems() {
            if (this.hasLowItems != null)
                return this.hasLowItems;
            this.hasLowItems = (flagByte() & 8) != 0;
            return this.hasLowItems;
        }
        public void _invalidateHasLowItems() { this.hasLowItems = null; }
        private Boolean hasNibCounts;
        public Boolean hasNibCounts() {
            if (this.hasNibCounts != null)
                return this.hasNibCounts;
            this.hasNibCounts = (flagByte() & 40) != 0;
            return this.hasNibCounts;
        }
        public void _invalidateHasNibCounts() { this.hasNibCounts = null; }
        private Boolean hasPairsCols;
        public Boolean hasPairsCols() {
            if (this.hasPairsCols != null)
                return this.hasPairsCols;
            this.hasPairsCols = (flagByte() & 128) != 0;
            return this.hasPairsCols;
        }
        public void _invalidateHasPairsCols() { this.hasPairsCols = null; }
        private Boolean hasTermU16A;
        public Boolean hasTermU16A() {
            if (this.hasTermU16A != null)
                return this.hasTermU16A;
            this.hasTermU16A = (flagByte() & 16) != 0;
            return this.hasTermU16A;
        }
        public void _invalidateHasTermU16A() { this.hasTermU16A = null; }
        private Boolean hasTermU16B;
        public Boolean hasTermU16B() {
            if (this.hasTermU16B != null)
                return this.hasTermU16B;
            this.hasTermU16B = (flagByte() & 4) != 0;
            return this.hasTermU16B;
        }
        public void _invalidateHasTermU16B() { this.hasTermU16B = null; }
        private Integer packed32HiCount;
        public Integer packed32HiCount() {
            if (this.packed32HiCount != null)
                return this.packed32HiCount;
            this.packed32HiCount = ((Number) (( ((hasNibCounts()) && (hasHighItems()))  ? ((Number) (nibCounts() >> 4 & 15)).intValue() : ((int) 0)))).intValue();
            return this.packed32HiCount;
        }
        public void _invalidatePacked32HiCount() { this.packed32HiCount = null; }
        private Integer packed32LoCount;
        public Integer packed32LoCount() {
            if (this.packed32LoCount != null)
                return this.packed32LoCount;
            this.packed32LoCount = ((Number) (( ((hasNibCounts()) && (hasLowItems()))  ? ((Number) (nibCounts() & 15)).intValue() : ((int) 0)))).intValue();
            return this.packed32LoCount;
        }
        public void _invalidatePacked32LoCount() { this.packed32LoCount = null; }
        private int flagByte;
        private Integer auxLen;
        private List<AuxMovementByte> auxVals;
        private Bigend128U baseLen;
        private Integer nibCounts;
        private List<Integer> headingCol;
        private CurvatureRanksBlock curvatureCol;
        private List<Short> gradeWords;
        private List<Packed32Item> highItems;
        private List<Packed32Item> lowItems;
        private Short termU16A;
        private Short termU16B;
        private long runSum;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_curvatureCol;
        private List<byte[]> _raw_highItems;
        private List<byte[]> _raw_lowItems;
        public int flagByte() { return flagByte; }
        public void setFlagByte(int _v) { _dirty = true; flagByte = _v; }
        public Integer auxLen() { return auxLen; }
        public void setAuxLen(Integer _v) { _dirty = true; auxLen = _v; }
        public List<AuxMovementByte> auxVals() { return auxVals; }
        public void setAuxVals(List<AuxMovementByte> _v) { _dirty = true; auxVals = _v; }
        public Bigend128U baseLen() { return baseLen; }
        public void setBaseLen(Bigend128U _v) { _dirty = true; baseLen = _v; }
        public Integer nibCounts() { return nibCounts; }
        public void setNibCounts(Integer _v) { _dirty = true; nibCounts = _v; }
        public List<Integer> headingCol() { return headingCol; }
        public void setHeadingCol(List<Integer> _v) { _dirty = true; headingCol = _v; }
        public CurvatureRanksBlock curvatureCol() { return curvatureCol; }
        public void setCurvatureCol(CurvatureRanksBlock _v) { _dirty = true; curvatureCol = _v; }
        public List<Short> gradeWords() { return gradeWords; }
        public void setGradeWords(List<Short> _v) { _dirty = true; gradeWords = _v; }
        public List<Packed32Item> highItems() { return highItems; }
        public void setHighItems(List<Packed32Item> _v) { _dirty = true; highItems = _v; }
        public List<Packed32Item> lowItems() { return lowItems; }
        public void setLowItems(List<Packed32Item> _v) { _dirty = true; lowItems = _v; }
        public Short termU16A() { return termU16A; }
        public void setTermU16A(Short _v) { _dirty = true; termU16A = _v; }
        public Short termU16B() { return termU16B; }
        public void setTermU16B(Short _v) { _dirty = true; termU16B = _v; }

        /**
         * Sum of explicit run_lengths from trailing_payload_header.
         */
        public long runSum() { return runSum; }
        public void setRunSum(long _v) { _dirty = true; runSum = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_curvatureCol() { return _raw_curvatureCol; }
        public void set_raw_CurvatureCol(byte[] _v) { _dirty = true; _raw_curvatureCol = _v; }
        public List<byte[]> _raw_highItems() { return _raw_highItems; }
        public void set_raw_HighItems(List<byte[]> _v) { _dirty = true; _raw_highItems = _v; }
        public List<byte[]> _raw_lowItems() { return _raw_lowItems; }
        public void set_raw_LowItems(List<byte[]> _v) { _dirty = true; _raw_lowItems = _v; }
    }

    /**
     * Packed 32-bit MSB-first endpoint item (8+1+5+10+8 bits).
     */
    public static class Packed32Item extends KaitaiStruct.ReadWrite {
        public static Packed32Item fromFile(String fileName) throws IOException {
            return new Packed32Item(new ByteBufferKaitaiStream(fileName));
        }
        public Packed32Item() {
            this(null, null, null);
        }

        public Packed32Item(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Packed32Item(KaitaiStream _io, LmoreShapesAttribute.F11Bit9Extension _parent) {
            this(_io, _parent, null);
        }

        public Packed32Item(KaitaiStream _io, LmoreShapesAttribute.F11Bit9Extension _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.slotSelector = this._io.readBitsIntBe(8);
            this.isOwnedOrAlias = this._io.readBitsIntBe(1) != 0;
            this.skippedBits = this._io.readBitsIntBe(5);
            this.curvatureRank = this._io.readBitsIntBe(10);
            this.headingCode = this._io.readBitsIntBe(8);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBitsIntBe(8, this.slotSelector);
            this._io.writeBitsIntBe(1, (this.isOwnedOrAlias ? 1 : 0));
            this._io.writeBitsIntBe(5, this.skippedBits);
            this._io.writeBitsIntBe(10, this.curvatureRank);
            this._io.writeBitsIntBe(8, this.headingCode);
        }

        public void _check() {
            _dirty = false;
        }
        private long slotSelector;
        private boolean isOwnedOrAlias;
        private long skippedBits;
        private long curvatureRank;
        private long headingCode;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.F11Bit9Extension _parent;
        public long slotSelector() { return slotSelector; }
        public void setSlotSelector(long _v) { _dirty = true; slotSelector = _v; }
        public boolean isOwnedOrAlias() { return isOwnedOrAlias; }
        public void setIsOwnedOrAlias(boolean _v) { _dirty = true; isOwnedOrAlias = _v; }
        public long skippedBits() { return skippedBits; }
        public void setSkippedBits(long _v) { _dirty = true; skippedBits = _v; }
        public long curvatureRank() { return curvatureRank; }
        public void setCurvatureRank(long _v) { _dirty = true; curvatureRank = _v; }
        public long headingCode() { return headingCode; }
        public void setHeadingCode(long _v) { _dirty = true; headingCode = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.F11Bit9Extension _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.F11Bit9Extension _v) { _dirty = true; _parent = _v; }
    }
    public static class SegSection extends KaitaiStruct.ReadWrite {
        public static SegSection fromFile(String fileName) throws IOException {
            return new SegSection(new ByteBufferKaitaiStream(fileName));
        }
        public SegSection() {
            this(null, null, null);
        }

        public SegSection(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SegSection(KaitaiStream _io, LmoreShapesAttribute _parent) {
            this(_io, _parent, null);
        }

        public SegSection(KaitaiStream _io, LmoreShapesAttribute _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = new Bigend128U(this._io);
            this.count._read();
            if (count().value() > 0) {
                this.phonemeMaskBytes = this._io.readBytes((count().value() + 7) / 8);
            }
            if (count().value() > 0) {
                this.entries = new ArrayList<SegEntry>();
                for (int i = 0; i < count().value(); i++) {
                    SegEntry _t_entries = new SegEntry(this._io, this, _root, ((Number) (i)).intValue());
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                }
            }
            this.strings = new SegStrings(this._io, this, _root, entries());
            this.strings._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.count._fetchInstances();
            if (count().value() > 0) {
            }
            if (count().value() > 0) {
                for (int i = 0; i < this.entries.size(); i++) {
                    this.entries.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            this.strings._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.count._write_Seq(this._io);
            if (count().value() > 0) {
                this._io.writeBytes(this.phonemeMaskBytes);
            }
            if (count().value() > 0) {
                for (int i = 0; i < this.entries.size(); i++) {
                    this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            this.strings._write_Seq(this._io);
        }

        public void _check() {
            if (count().value() > 0) {
                if (this.phonemeMaskBytes.length != (count().value() + 7) / 8)
                    throw new ConsistencyError("phoneme_mask_bytes", (count().value() + 7) / 8, this.phonemeMaskBytes.length);
            }
            if (count().value() > 0) {
                if (this.entries.size() != count().value())
                    throw new ConsistencyError("entries", count().value(), this.entries.size());
                for (int i = 0; i < this.entries.size(); i++) {
                    if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
                    if (this.entries.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("entries", ((Number) (i)).intValue(), this.entries.get(((Number) (i)).intValue()).idx());
                }
            }
            if (!Objects.equals(this.strings._root(), _root()))
                throw new ConsistencyError("strings", _root(), this.strings._root());
            if (!Objects.equals(this.strings._parent(), this))
                throw new ConsistencyError("strings", this, this.strings._parent());
            if (!Objects.equals(this.strings.entries(), entries()))
                throw new ConsistencyError("strings", entries(), this.strings.entries());
            _dirty = false;
        }
        public static class PhonemeDecl extends KaitaiStruct.ReadWrite {
            public PhonemeDecl(int pidx) {
                this(null, null, null, pidx);
            }

            public PhonemeDecl(KaitaiStream _io, int pidx) {
                this(_io, null, null, pidx);
            }

            public PhonemeDecl(KaitaiStream _io, LmoreShapesAttribute.SegSection.SegEntry _parent, int pidx) {
                this(_io, _parent, null, pidx);
            }

            public PhonemeDecl(KaitaiStream _io, LmoreShapesAttribute.SegSection.SegEntry _parent, LmoreShapesAttribute _root, int pidx) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.pidx = pidx;
            }
            public void _read() {
                this.phonemeLen = this._io.readU1();
                if (hasExplicitVal()) {
                    this.explicitVal = this._io.readU1();
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                if (hasExplicitVal()) {
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                this._io.writeU1(this.phonemeLen);
                if (hasExplicitVal()) {
                    this._io.writeU1(this.explicitVal);
                }
            }

            public void _check() {
                if (hasExplicitVal()) {
                }
                _dirty = false;
            }
            private Boolean hasExplicitVal;
            public Boolean hasExplicitVal() {
                if (this.hasExplicitVal != null)
                    return this.hasExplicitVal;
                this.hasExplicitVal = ((_parent().phonemeMaskBytes()[((Number) (pidx() / 8)).intValue()] & 0xff) >> 7 - KaitaiStream.mod(pidx(), 8) & 1) != 0;
                return this.hasExplicitVal;
            }
            public void _invalidateHasExplicitVal() { this.hasExplicitVal = null; }
            private int phonemeLen;
            private Integer explicitVal;
            private int pidx;
            private LmoreShapesAttribute _root;
            private LmoreShapesAttribute.SegSection.SegEntry _parent;
            public int phonemeLen() { return phonemeLen; }
            public void setPhonemeLen(int _v) { _dirty = true; phonemeLen = _v; }
            public Integer explicitVal() { return explicitVal; }
            public void setExplicitVal(Integer _v) { _dirty = true; explicitVal = _v; }
            public int pidx() { return pidx; }
            public void setPidx(int _v) { _dirty = true; pidx = _v; }
            public LmoreShapesAttribute _root() { return _root; }
            public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
            public LmoreShapesAttribute.SegSection.SegEntry _parent() { return _parent; }
            public void set_parent(LmoreShapesAttribute.SegSection.SegEntry _v) { _dirty = true; _parent = _v; }
        }
        public static class SegEntry extends KaitaiStruct.ReadWrite {
            public SegEntry(int idx) {
                this(null, null, null, idx);
            }

            public SegEntry(KaitaiStream _io, int idx) {
                this(_io, null, null, idx);
            }

            public SegEntry(KaitaiStream _io, LmoreShapesAttribute.SegSection _parent, int idx) {
                this(_io, _parent, null, idx);
            }

            public SegEntry(KaitaiStream _io, LmoreShapesAttribute.SegSection _parent, LmoreShapesAttribute _root, int idx) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.idx = idx;
            }
            public void _read() {
                this.rawLen = this._io.readU1();
                if ((rawLen() & 127) == 127) {
                    this.extLen = this._io.readU1();
                }
                if ((rawLen() & 128) != 0) {
                    this.explicitVal = this._io.readU1();
                }
                if (hasPhonemeList()) {
                    this.phonemeCount = this._io.readU1();
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                    this.phonemeMaskBytes = this._io.readBytes((phonemeCount() + 7) / 8);
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                    this.phonemes = new ArrayList<PhonemeDecl>();
                    for (int i = 0; i < phonemeCount(); i++) {
                        PhonemeDecl _t_phonemes = new PhonemeDecl(this._io, this, _root, ((Number) (i)).intValue());
                        try {
                            _t_phonemes._read();
                        } finally {
                            this.phonemes.add(_t_phonemes);
                        }
                    }
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                if ((rawLen() & 127) == 127) {
                }
                if ((rawLen() & 128) != 0) {
                }
                if (hasPhonemeList()) {
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                    for (int i = 0; i < this.phonemes.size(); i++) {
                        this.phonemes.get(((Number) (i)).intValue())._fetchInstances();
                    }
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                this._io.writeU1(this.rawLen);
                if ((rawLen() & 127) == 127) {
                    this._io.writeU1(this.extLen);
                }
                if ((rawLen() & 128) != 0) {
                    this._io.writeU1(this.explicitVal);
                }
                if (hasPhonemeList()) {
                    this._io.writeU1(this.phonemeCount);
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                    this._io.writeBytes(this.phonemeMaskBytes);
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                    for (int i = 0; i < this.phonemes.size(); i++) {
                        this.phonemes.get(((Number) (i)).intValue())._write_Seq(this._io);
                    }
                }
            }

            public void _check() {
                if ((rawLen() & 127) == 127) {
                }
                if ((rawLen() & 128) != 0) {
                }
                if (hasPhonemeList()) {
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                    if (this.phonemeMaskBytes.length != (phonemeCount() + 7) / 8)
                        throw new ConsistencyError("phoneme_mask_bytes", (phonemeCount() + 7) / 8, this.phonemeMaskBytes.length);
                }
                if ( ((hasPhonemeList()) && (phonemeCount() > 0)) ) {
                    if (this.phonemes.size() != phonemeCount())
                        throw new ConsistencyError("phonemes", phonemeCount(), this.phonemes.size());
                    for (int i = 0; i < this.phonemes.size(); i++) {
                        if (!Objects.equals(this.phonemes.get(((Number) (i)).intValue())._root(), _root()))
                            throw new ConsistencyError("phonemes", _root(), this.phonemes.get(((Number) (i)).intValue())._root());
                        if (!Objects.equals(this.phonemes.get(((Number) (i)).intValue())._parent(), this))
                            throw new ConsistencyError("phonemes", this, this.phonemes.get(((Number) (i)).intValue())._parent());
                        if (this.phonemes.get(((Number) (i)).intValue()).pidx() != ((Number) (i)).intValue())
                            throw new ConsistencyError("phonemes", ((Number) (i)).intValue(), this.phonemes.get(((Number) (i)).intValue()).pidx());
                    }
                }
                _dirty = false;
            }
            private Boolean hasPhonemeList;
            public Boolean hasPhonemeList() {
                if (this.hasPhonemeList != null)
                    return this.hasPhonemeList;
                this.hasPhonemeList = ((_parent().phonemeMaskBytes()[((Number) (idx() / 8)).intValue()] & 0xff) >> 7 - KaitaiStream.mod(idx(), 8) & 1) != 0;
                return this.hasPhonemeList;
            }
            public void _invalidateHasPhonemeList() { this.hasPhonemeList = null; }
            private Integer nameLen;
            public Integer nameLen() {
                if (this.nameLen != null)
                    return this.nameLen;
                this.nameLen = ((Number) (((rawLen() & 127) == 127 ? extLen() : rawLen() & 127))).intValue();
                return this.nameLen;
            }
            public void _invalidateNameLen() { this.nameLen = null; }
            private int rawLen;
            private Integer extLen;
            private Integer explicitVal;
            private Integer phonemeCount;
            private byte[] phonemeMaskBytes;
            private List<PhonemeDecl> phonemes;
            private int idx;
            private LmoreShapesAttribute _root;
            private LmoreShapesAttribute.SegSection _parent;
            public int rawLen() { return rawLen; }
            public void setRawLen(int _v) { _dirty = true; rawLen = _v; }
            public Integer extLen() { return extLen; }
            public void setExtLen(Integer _v) { _dirty = true; extLen = _v; }
            public Integer explicitVal() { return explicitVal; }
            public void setExplicitVal(Integer _v) { _dirty = true; explicitVal = _v; }
            public Integer phonemeCount() { return phonemeCount; }
            public void setPhonemeCount(Integer _v) { _dirty = true; phonemeCount = _v; }
            public byte[] phonemeMaskBytes() { return phonemeMaskBytes; }
            public void setPhonemeMaskBytes(byte[] _v) { _dirty = true; phonemeMaskBytes = _v; }
            public List<PhonemeDecl> phonemes() { return phonemes; }
            public void setPhonemes(List<PhonemeDecl> _v) { _dirty = true; phonemes = _v; }
            public int idx() { return idx; }
            public void setIdx(int _v) { _dirty = true; idx = _v; }
            public LmoreShapesAttribute _root() { return _root; }
            public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
            public LmoreShapesAttribute.SegSection _parent() { return _parent; }
            public void set_parent(LmoreShapesAttribute.SegSection _v) { _dirty = true; _parent = _v; }
        }
        public static class SegStrings extends KaitaiStruct.ReadWrite {
            public SegStrings(List<SegEntry> entries) {
                this(null, null, null, entries);
            }

            public SegStrings(KaitaiStream _io, List<SegEntry> entries) {
                this(_io, null, null, entries);
            }

            public SegStrings(KaitaiStream _io, LmoreShapesAttribute.SegSection _parent, List<SegEntry> entries) {
                this(_io, _parent, null, entries);
            }

            public SegStrings(KaitaiStream _io, LmoreShapesAttribute.SegSection _parent, LmoreShapesAttribute _root, List<SegEntry> entries) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.entries = entries;
            }
            public void _read() {
                this.segBlocks = new ArrayList<SegTextBlock>();
                for (int i = 0; i < entries().size(); i++) {
                    SegTextBlock _t_segBlocks = new SegTextBlock(this._io, this, _root, entries().get(((Number) (i)).intValue()));
                    try {
                        _t_segBlocks._read();
                    } finally {
                        this.segBlocks.add(_t_segBlocks);
                    }
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                for (int i = 0; i < this.segBlocks.size(); i++) {
                    this.segBlocks.get(((Number) (i)).intValue())._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                for (int i = 0; i < this.segBlocks.size(); i++) {
                    this.segBlocks.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }

            public void _check() {
                if (this.segBlocks.size() != entries().size())
                    throw new ConsistencyError("seg_blocks", entries().size(), this.segBlocks.size());
                for (int i = 0; i < this.segBlocks.size(); i++) {
                    if (!Objects.equals(this.segBlocks.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("seg_blocks", _root(), this.segBlocks.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.segBlocks.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("seg_blocks", this, this.segBlocks.get(((Number) (i)).intValue())._parent());
                    if (!Objects.equals(this.segBlocks.get(((Number) (i)).intValue()).desc(), entries().get(((Number) (i)).intValue())))
                        throw new ConsistencyError("seg_blocks", entries().get(((Number) (i)).intValue()), this.segBlocks.get(((Number) (i)).intValue()).desc());
                }
                _dirty = false;
            }
            private List<SegTextBlock> segBlocks;
            private List<SegEntry> entries;
            private LmoreShapesAttribute _root;
            private LmoreShapesAttribute.SegSection _parent;
            public List<SegTextBlock> segBlocks() { return segBlocks; }
            public void setSegBlocks(List<SegTextBlock> _v) { _dirty = true; segBlocks = _v; }
            public List<SegEntry> entries() { return entries; }
            public void setEntries(List<SegEntry> _v) { _dirty = true; entries = _v; }
            public LmoreShapesAttribute _root() { return _root; }
            public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
            public LmoreShapesAttribute.SegSection _parent() { return _parent; }
            public void set_parent(LmoreShapesAttribute.SegSection _v) { _dirty = true; _parent = _v; }
        }
        public static class SegTextBlock extends KaitaiStruct.ReadWrite {
            public SegTextBlock(SegEntry desc) {
                this(null, null, null, desc);
            }

            public SegTextBlock(KaitaiStream _io, SegEntry desc) {
                this(_io, null, null, desc);
            }

            public SegTextBlock(KaitaiStream _io, LmoreShapesAttribute.SegSection.SegStrings _parent, SegEntry desc) {
                this(_io, _parent, null, desc);
            }

            public SegTextBlock(KaitaiStream _io, LmoreShapesAttribute.SegSection.SegStrings _parent, LmoreShapesAttribute _root, SegEntry desc) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
                this.desc = desc;
            }
            public void _read() {
                this.name = new String(this._io.readBytes(desc().nameLen()), StandardCharsets.UTF_8);
                this.nameTrailer = this._io.readU1();
                this.phonemes = new ArrayList<StrPlusTrailer>();
                for (int i = 0; i < (desc().hasPhonemeList() ? desc().phonemeCount() : 0); i++) {
                    StrPlusTrailer _t_phonemes = new StrPlusTrailer(this._io, this, _root, desc().phonemes().get(((Number) (i)).intValue()).phonemeLen());
                    try {
                        _t_phonemes._read();
                    } finally {
                        this.phonemes.add(_t_phonemes);
                    }
                }
                _dirty = false;
            }

            public void _fetchInstances() {
                for (int i = 0; i < this.phonemes.size(); i++) {
                    this.phonemes.get(((Number) (i)).intValue())._fetchInstances();
                }
            }

            public void _write_Seq() {
                _assertNotDirty();
                this._io.writeBytes((this.name).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(this.nameTrailer);
                for (int i = 0; i < this.phonemes.size(); i++) {
                    this.phonemes.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }

            public void _check() {
                if ((this.name).getBytes(Charset.forName("UTF-8")).length != desc().nameLen())
                    throw new ConsistencyError("name", desc().nameLen(), (this.name).getBytes(Charset.forName("UTF-8")).length);
                if (this.phonemes.size() != (desc().hasPhonemeList() ? desc().phonemeCount() : 0))
                    throw new ConsistencyError("phonemes", (desc().hasPhonemeList() ? desc().phonemeCount() : 0), this.phonemes.size());
                for (int i = 0; i < this.phonemes.size(); i++) {
                    if (!Objects.equals(this.phonemes.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("phonemes", _root(), this.phonemes.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.phonemes.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("phonemes", this, this.phonemes.get(((Number) (i)).intValue())._parent());
                    if (this.phonemes.get(((Number) (i)).intValue()).lenStr() != desc().phonemes().get(((Number) (i)).intValue()).phonemeLen())
                        throw new ConsistencyError("phonemes", desc().phonemes().get(((Number) (i)).intValue()).phonemeLen(), this.phonemes.get(((Number) (i)).intValue()).lenStr());
                }
                _dirty = false;
            }
            private String name;
            private int nameTrailer;
            private List<StrPlusTrailer> phonemes;
            private SegEntry desc;
            private LmoreShapesAttribute _root;
            private LmoreShapesAttribute.SegSection.SegStrings _parent;
            public String name() { return name; }
            public void setName(String _v) { _dirty = true; name = _v; }
            public int nameTrailer() { return nameTrailer; }
            public void setNameTrailer(int _v) { _dirty = true; nameTrailer = _v; }
            public List<StrPlusTrailer> phonemes() { return phonemes; }
            public void setPhonemes(List<StrPlusTrailer> _v) { _dirty = true; phonemes = _v; }
            public SegEntry desc() { return desc; }
            public void setDesc(SegEntry _v) { _dirty = true; desc = _v; }
            public LmoreShapesAttribute _root() { return _root; }
            public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
            public LmoreShapesAttribute.SegSection.SegStrings _parent() { return _parent; }
            public void set_parent(LmoreShapesAttribute.SegSection.SegStrings _v) { _dirty = true; _parent = _v; }
        }
        private Bigend128U count;
        private byte[] phonemeMaskBytes;
        private List<SegEntry> entries;
        private SegStrings strings;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute _parent;
        public Bigend128U count() { return count; }
        public void setCount(Bigend128U _v) { _dirty = true; count = _v; }

        /**
         * MSB-first bitmap flagging which segments carry a nested phoneme sub-list.
         */
        public byte[] phonemeMaskBytes() { return phonemeMaskBytes; }
        public void setPhonemeMaskBytes(byte[] _v) { _dirty = true; phonemeMaskBytes = _v; }
        public List<SegEntry> entries() { return entries; }
        public void setEntries(List<SegEntry> _v) { _dirty = true; entries = _v; }
        public SegStrings strings() { return strings; }
        public void setStrings(SegStrings _v) { _dirty = true; strings = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute _v) { _dirty = true; _parent = _v; }
    }
    public static class SimpleStrList extends KaitaiStruct.ReadWrite {
        public static SimpleStrList fromFile(String fileName) throws IOException {
            return new SimpleStrList(new ByteBufferKaitaiStream(fileName));
        }
        public SimpleStrList() {
            this(null, null, null);
        }

        public SimpleStrList(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SimpleStrList(KaitaiStream _io, LmoreShapesAttribute.AdminSection _parent) {
            this(_io, _parent, null);
        }

        public SimpleStrList(KaitaiStream _io, LmoreShapesAttribute.AdminSection _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.count = new Bigend128U(this._io);
            this.count._read();
            this.lengths = new ArrayList<Integer>();
            for (int i = 0; i < count().value(); i++) {
                this.lengths.add(this._io.readU1());
            }
            this.items = new ArrayList<StrPlusTrailer>();
            for (int i = 0; i < count().value(); i++) {
                StrPlusTrailer _t_items = new StrPlusTrailer(this._io, this, _root, lengths().get(((Number) (i)).intValue()));
                try {
                    _t_items._read();
                } finally {
                    this.items.add(_t_items);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.count._fetchInstances();
            for (int i = 0; i < this.lengths.size(); i++) {
            }
            for (int i = 0; i < this.items.size(); i++) {
                this.items.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.count._write_Seq(this._io);
            for (int i = 0; i < this.lengths.size(); i++) {
                this._io.writeU1(this.lengths.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.items.size(); i++) {
                this.items.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.lengths.size() != count().value())
                throw new ConsistencyError("lengths", count().value(), this.lengths.size());
            for (int i = 0; i < this.lengths.size(); i++) {
            }
            if (this.items.size() != count().value())
                throw new ConsistencyError("items", count().value(), this.items.size());
            for (int i = 0; i < this.items.size(); i++) {
                if (!Objects.equals(this.items.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("items", _root(), this.items.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.items.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("items", this, this.items.get(((Number) (i)).intValue())._parent());
                if (this.items.get(((Number) (i)).intValue()).lenStr() != lengths().get(((Number) (i)).intValue()))
                    throw new ConsistencyError("items", lengths().get(((Number) (i)).intValue()), this.items.get(((Number) (i)).intValue()).lenStr());
            }
            _dirty = false;
        }
        private Bigend128U count;
        private List<Integer> lengths;
        private List<StrPlusTrailer> items;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.AdminSection _parent;
        public Bigend128U count() { return count; }
        public void setCount(Bigend128U _v) { _dirty = true; count = _v; }
        public List<Integer> lengths() { return lengths; }
        public void setLengths(List<Integer> _v) { _dirty = true; lengths = _v; }
        public List<StrPlusTrailer> items() { return items; }
        public void setItems(List<StrPlusTrailer> _v) { _dirty = true; items = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.AdminSection _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.AdminSection _v) { _dirty = true; _parent = _v; }
    }
    public static class StrPlusTrailer extends KaitaiStruct.ReadWrite {
        public StrPlusTrailer(int lenStr) {
            this(null, null, null, lenStr);
        }

        public StrPlusTrailer(KaitaiStream _io, int lenStr) {
            this(_io, null, null, lenStr);
        }

        public StrPlusTrailer(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int lenStr) {
            this(_io, _parent, null, lenStr);
        }

        public StrPlusTrailer(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, int lenStr) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.lenStr = lenStr;
        }
        public void _read() {
            this.text = new String(this._io.readBytes(lenStr()), StandardCharsets.UTF_8);
            this.trailer = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes((this.text).getBytes(Charset.forName("UTF-8")));
            this._io.writeU1(this.trailer);
        }

        public void _check() {
            if ((this.text).getBytes(Charset.forName("UTF-8")).length != lenStr())
                throw new ConsistencyError("text", lenStr(), (this.text).getBytes(Charset.forName("UTF-8")).length);
            _dirty = false;
        }
        private String text;
        private int trailer;
        private int lenStr;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public String text() { return text; }
        public void setText(String _v) { _dirty = true; text = _v; }
        public int trailer() { return trailer; }
        public void setTrailer(int _v) { _dirty = true; trailer = _v; }
        public int lenStr() { return lenStr; }
        public void setLenStr(int _v) { _dirty = true; lenStr = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class TagDeclNode extends KaitaiStruct.ReadWrite {
        public TagDeclNode(long remainingVals, long blobOffsetBefore) {
            this(null, null, null, remainingVals, blobOffsetBefore);
        }

        public TagDeclNode(KaitaiStream _io, long remainingVals, long blobOffsetBefore) {
            this(_io, null, null, remainingVals, blobOffsetBefore);
        }

        public TagDeclNode(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, long remainingVals, long blobOffsetBefore) {
            this(_io, _parent, null, remainingVals, blobOffsetBefore);
        }

        public TagDeclNode(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, long remainingVals, long blobOffsetBefore) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.remainingVals = remainingVals;
            this.blobOffsetBefore = blobOffsetBefore;
        }
        public void _read() {
            this.lenAndFlag = this._io.readU1();
            if (isExplicit()) {
                this.explicitValCount = this._io.readU1();
            }
            if (isExplicit()) {
                this.explicitVals = new ArrayList<Integer>();
                for (int i = 0; i < explicitValCount(); i++) {
                    this.explicitVals.add(this._io.readU1());
                }
            }
            if (hasNext()) {
                this.next = new TagDeclNode(this._io, this, _root, remainingVals() - emittedHere(), ((Number) ((blobOffsetBefore() + ((Number) (strLen())).longValue()) + ((long) 1))).longValue());
                this.next._read();
            }
            if (!(hasNext())) {
                this.stringsBlob = this._io.readBytes((blobOffsetBefore() + ((Number) (strLen())).longValue()) + ((long) 1));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (isExplicit()) {
            }
            if (isExplicit()) {
                for (int i = 0; i < this.explicitVals.size(); i++) {
                }
            }
            if (hasNext()) {
                this.next._fetchInstances();
            }
            if (!(hasNext())) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.lenAndFlag);
            if (isExplicit()) {
                this._io.writeU1(this.explicitValCount);
            }
            if (isExplicit()) {
                for (int i = 0; i < this.explicitVals.size(); i++) {
                    this._io.writeU1(this.explicitVals.get(((Number) (i)).intValue()));
                }
            }
            if (hasNext()) {
                this.next._write_Seq(this._io);
            }
            if (!(hasNext())) {
                this._io.writeBytes(this.stringsBlob);
            }
        }

        public void _check() {
            if (isExplicit()) {
            }
            if (isExplicit()) {
                if (this.explicitVals.size() != explicitValCount())
                    throw new ConsistencyError("explicit_vals", explicitValCount(), this.explicitVals.size());
                for (int i = 0; i < this.explicitVals.size(); i++) {
                }
            }
            if (hasNext()) {
                if (!Objects.equals(this.next._root(), _root()))
                    throw new ConsistencyError("next", _root(), this.next._root());
                if (!Objects.equals(this.next._parent(), this))
                    throw new ConsistencyError("next", this, this.next._parent());
                if (this.next.remainingVals() != remainingVals() - emittedHere())
                    throw new ConsistencyError("next", remainingVals() - emittedHere(), this.next.remainingVals());
                if (this.next.blobOffsetBefore() != ((Number) ((blobOffsetBefore() + ((Number) (strLen())).longValue()) + ((long) 1))).longValue())
                    throw new ConsistencyError("next", ((Number) ((blobOffsetBefore() + ((Number) (strLen())).longValue()) + ((long) 1))).longValue(), this.next.blobOffsetBefore());
            }
            if (!(hasNext())) {
                if (this.stringsBlob.length != (blobOffsetBefore() + ((Number) (strLen())).longValue()) + ((long) 1))
                    throw new ConsistencyError("strings_blob", (blobOffsetBefore() + ((Number) (strLen())).longValue()) + ((long) 1), this.stringsBlob.length);
            }
            _dirty = false;
        }
        private Long emittedHere;
        public Long emittedHere() {
            if (this.emittedHere != null)
                return this.emittedHere;
            this.emittedHere = ((Number) (((Number) ((isExplicit() ? explicitValCount() : ((int) 1)))).longValue())).longValue();
            return this.emittedHere;
        }
        public void _invalidateEmittedHere() { this.emittedHere = null; }
        private Boolean hasNext;
        public Boolean hasNext() {
            if (this.hasNext != null)
                return this.hasNext;
            this.hasNext = remainingVals() > emittedHere();
            return this.hasNext;
        }
        public void _invalidateHasNext() { this.hasNext = null; }
        private Boolean isExplicit;
        public Boolean isExplicit() {
            if (this.isExplicit != null)
                return this.isExplicit;
            this.isExplicit = (lenAndFlag() & 128) != 0;
            return this.isExplicit;
        }
        public void _invalidateIsExplicit() { this.isExplicit = null; }
        private Integer strLen;
        public Integer strLen() {
            if (this.strLen != null)
                return this.strLen;
            this.strLen = ((Number) (lenAndFlag() & 127)).intValue();
            return this.strLen;
        }
        public void _invalidateStrLen() { this.strLen = null; }
        private int lenAndFlag;
        private Integer explicitValCount;
        private List<Integer> explicitVals;
        private TagDeclNode next;
        private byte[] stringsBlob;
        private long remainingVals;
        private long blobOffsetBefore;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public int lenAndFlag() { return lenAndFlag; }
        public void setLenAndFlag(int _v) { _dirty = true; lenAndFlag = _v; }
        public Integer explicitValCount() { return explicitValCount; }
        public void setExplicitValCount(Integer _v) { _dirty = true; explicitValCount = _v; }
        public List<Integer> explicitVals() { return explicitVals; }
        public void setExplicitVals(List<Integer> _v) { _dirty = true; explicitVals = _v; }
        public TagDeclNode next() { return next; }
        public void setNext(TagDeclNode _v) { _dirty = true; next = _v; }

        /**
         * Concatenated UTF-8 + trailer bytes for all preceding tag declarations, captured at leaf.
         */
        public byte[] stringsBlob() { return stringsBlob; }
        public void setStringsBlob(byte[] _v) { _dirty = true; stringsBlob = _v; }
        public long remainingVals() { return remainingVals; }
        public void setRemainingVals(long _v) { _dirty = true; remainingVals = _v; }
        public long blobOffsetBefore() { return blobOffsetBefore; }
        public void setBlobOffsetBefore(long _v) { _dirty = true; blobOffsetBefore = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 0x103e0098 string list where value_count bounds total emitted VALUE slots
     * rather than distinct string items, followed by concatenated len+1 UTF-8+trailer items.
     * Geographic side tags (%L2+=, %L2-=, %L2=..%L7+= in .data 0x1082a2e0..0x1082a31c)
     * are consumed solely by Admin_SerializeText (0x103a54fc at 0x103a57a0) via
     * Wrap_AdminText (0x10398bd0), gated once at 0x104ae96c ([r9+0x28]).
     */
    public static class TagStrList extends KaitaiStruct.ReadWrite {
        public static TagStrList fromFile(String fileName) throws IOException {
            return new TagStrList(new ByteBufferKaitaiStream(fileName));
        }
        public TagStrList() {
            this(null, null, null);
        }

        public TagStrList(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TagStrList(KaitaiStream _io, LmoreShapesAttribute.AdminSection _parent) {
            this(_io, _parent, null);
        }

        public TagStrList(KaitaiStream _io, LmoreShapesAttribute.AdminSection _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.valueCount = new Bigend128U(this._io);
            this.valueCount._read();
            if (valueCount().value() > 0) {
                this.declsHead = new TagDeclNode(this._io, this, _root, ((Number) (valueCount().value())).longValue(), ((long) 0));
                this.declsHead._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.valueCount._fetchInstances();
            if (valueCount().value() > 0) {
                this.declsHead._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.valueCount._write_Seq(this._io);
            if (valueCount().value() > 0) {
                this.declsHead._write_Seq(this._io);
            }
        }

        public void _check() {
            if (valueCount().value() > 0) {
                if (!Objects.equals(this.declsHead._root(), _root()))
                    throw new ConsistencyError("decls_head", _root(), this.declsHead._root());
                if (!Objects.equals(this.declsHead._parent(), this))
                    throw new ConsistencyError("decls_head", this, this.declsHead._parent());
                if (this.declsHead.remainingVals() != ((Number) (valueCount().value())).longValue())
                    throw new ConsistencyError("decls_head", ((Number) (valueCount().value())).longValue(), this.declsHead.remainingVals());
                if (this.declsHead.blobOffsetBefore() != ((long) 0))
                    throw new ConsistencyError("decls_head", ((long) 0), this.declsHead.blobOffsetBefore());
            }
            _dirty = false;
        }
        private Bigend128U valueCount;
        private TagDeclNode declsHead;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.AdminSection _parent;
        public Bigend128U valueCount() { return valueCount; }
        public void setValueCount(Bigend128U _v) { _dirty = true; valueCount = _v; }
        public TagDeclNode declsHead() { return declsHead; }
        public void setDeclsHead(TagDeclNode _v) { _dirty = true; declsHead = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.AdminSection _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.AdminSection _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Leading fields of one schema-driven attribute tail entry inside tail_and_trailing_raw
     * (0x103dfab8). Look up schema_index.value in common_data section 5 to obtain
     * sec6_flag and slot counts 0..17.
     */
    public static class TailEntryPrefix extends KaitaiStruct.ReadWrite {
        public static TailEntryPrefix fromFile(String fileName) throws IOException {
            return new TailEntryPrefix(new ByteBufferKaitaiStream(fileName));
        }
        public TailEntryPrefix() {
            this(null, null, null);
        }

        public TailEntryPrefix(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TailEntryPrefix(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public TailEntryPrefix(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.countryId = new Bigend128U(this._io);
            this.countryId._read();
            this.schemaIndex = new Bigend128U(this._io);
            this.schemaIndex._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.countryId._fetchInstances();
            this.schemaIndex._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.countryId._write_Seq(this._io);
            this.schemaIndex._write_Seq(this._io);
        }

        public void _check() {
            _dirty = false;
        }
        private Bigend128U countryId;
        private Bigend128U schemaIndex;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public Bigend128U countryId() { return countryId; }
        public void setCountryId(Bigend128U _v) { _dirty = true; countryId = _v; }
        public Bigend128U schemaIndex() { return schemaIndex; }
        public void setSchemaIndex(Bigend128U _v) { _dirty = true; schemaIndex = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Optional secondary index (common_data section 6) when sec5[schema_index].sec6_flag != 0.
     */
    public static class TailEntrySecondary extends KaitaiStruct.ReadWrite {
        public static TailEntrySecondary fromFile(String fileName) throws IOException {
            return new TailEntrySecondary(new ByteBufferKaitaiStream(fileName));
        }
        public TailEntrySecondary() {
            this(null, null, null);
        }

        public TailEntrySecondary(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TailEntrySecondary(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public TailEntrySecondary(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.secondaryIndex = new Bigend128U(this._io);
            this.secondaryIndex._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.secondaryIndex._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.secondaryIndex._write_Seq(this._io);
        }

        public void _check() {
            _dirty = false;
        }
        private Bigend128U secondaryIndex;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public Bigend128U secondaryIndex() { return secondaryIndex; }
        public void setSecondaryIndex(Bigend128U _v) { _dirty = true; secondaryIndex = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class TailEntryValues extends KaitaiStruct.ReadWrite {
        public TailEntryValues(int valueCount) {
            this(null, null, null, valueCount);
        }

        public TailEntryValues(KaitaiStream _io, int valueCount) {
            this(_io, null, null, valueCount);
        }

        public TailEntryValues(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int valueCount) {
            this(_io, _parent, null, valueCount);
        }

        public TailEntryValues(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, int valueCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.valueCount = valueCount;
        }
        public void _read() {
            if (valueCount() > 0) {
                this.values = new ArrayList<Bigend128U>();
                for (int i = 0; i < valueCount(); i++) {
                    Bigend128U _t_values = new Bigend128U(this._io);
                    try {
                        _t_values._read();
                    } finally {
                        this.values.add(_t_values);
                    }
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (valueCount() > 0) {
                for (int i = 0; i < this.values.size(); i++) {
                    this.values.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (valueCount() > 0) {
                for (int i = 0; i < this.values.size(); i++) {
                    this.values.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
        }

        public void _check() {
            if (valueCount() > 0) {
                if (this.values.size() != valueCount())
                    throw new ConsistencyError("values", valueCount(), this.values.size());
                for (int i = 0; i < this.values.size(); i++) {
                }
            }
            _dirty = false;
        }
        private List<Bigend128U> values;
        private int valueCount;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<Bigend128U> values() { return values; }
        public void setValues(List<Bigend128U> _v) { _dirty = true; values = _v; }

        /**
         * Total varint count across slots 0..17 (sec5) and optional slots 18..20 (sec6).
         */
        public int valueCount() { return valueCount; }
        public void setValueCount(int _v) { _dirty = true; valueCount = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Bit-reader branch of bits 0/1 when bit 1 is set and bit 0 is clear (0x103c6a68).
     */
    public static class TrailingBitBranch extends KaitaiStruct.ReadWrite {
        public static TrailingBitBranch fromFile(String fileName) throws IOException {
            return new TrailingBitBranch(new ByteBufferKaitaiStream(fileName));
        }
        public TrailingBitBranch() {
            this(null, null, null);
        }

        public TrailingBitBranch(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrailingBitBranch(KaitaiStream _io, LmoreShapesAttribute.CategoryBit1 _parent) {
            this(_io, _parent, null);
        }

        public TrailingBitBranch(KaitaiStream _io, LmoreShapesAttribute.CategoryBit1 _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.head = new BitBranchGroup(this._io, this, _root, ((int) 0), ((int) 0));
            this.head._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.head._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.head._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.head._root(), _root()))
                throw new ConsistencyError("head", _root(), this.head._root());
            if (!Objects.equals(this.head._parent(), this))
                throw new ConsistencyError("head", this, this.head._parent());
            if (this.head.prevCodes() != ((int) 0))
                throw new ConsistencyError("head", ((int) 0), this.head.prevCodes());
            if (this.head.prevN2() != ((int) 0))
                throw new ConsistencyError("head", ((int) 0), this.head.prevN2());
            _dirty = false;
        }
        private BitBranchGroup head;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.CategoryBit1 _parent;
        public BitBranchGroup head() { return head; }
        public void setHead(BitBranchGroup _v) { _dirty = true; head = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.CategoryBit1 _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.CategoryBit1 _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Category optional fields following bits 4/14 in dispatch order (0x103cc630):
     * bit 7 (category record blocks) -> bit 10 (counted string items) -> bit 6
     * (section-2 ref, packed conditions, string items) -> bit 5 (B/C/E chain).
     * Bit 11 consumes no stream bytes.
     */
    public static class TrailingCategoryPostHuffman extends KaitaiStruct.ReadWrite {
        public TrailingCategoryPostHuffman(int word, boolean isLater, boolean hasChain) {
            this(null, null, null, word, isLater, hasChain);
        }

        public TrailingCategoryPostHuffman(KaitaiStream _io, int word, boolean isLater, boolean hasChain) {
            this(_io, null, null, word, isLater, hasChain);
        }

        public TrailingCategoryPostHuffman(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int word, boolean isLater, boolean hasChain) {
            this(_io, _parent, null, word, isLater, hasChain);
        }

        public TrailingCategoryPostHuffman(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, int word, boolean isLater, boolean hasChain) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.word = word;
            this.isLater = isLater;
            this.hasChain = hasChain;
        }
        public void _read() {
            if (hasBit7()) {
                this.bit7Field = new CategoryBit7(this._io, this, _root, hasChain());
                this.bit7Field._read();
            }
            if (hasBit10()) {
                this.bit10Field = new CategoryBit10(this._io, this, _root);
                this.bit10Field._read();
            }
            if (hasBit6()) {
                this.bit6Field = new CategoryBit6(this._io, this, _root);
                this.bit6Field._read();
            }
            if (hasBit5()) {
                this.bit5Field = new CategoryBit5(this._io, this, _root);
                this.bit5Field._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasBit7()) {
                this.bit7Field._fetchInstances();
            }
            if (hasBit10()) {
                this.bit10Field._fetchInstances();
            }
            if (hasBit6()) {
                this.bit6Field._fetchInstances();
            }
            if (hasBit5()) {
                this.bit5Field._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (hasBit7()) {
                this.bit7Field._write_Seq(this._io);
            }
            if (hasBit10()) {
                this.bit10Field._write_Seq(this._io);
            }
            if (hasBit6()) {
                this.bit6Field._write_Seq(this._io);
            }
            if (hasBit5()) {
                this.bit5Field._write_Seq(this._io);
            }
        }

        public void _check() {
            if (hasBit7()) {
                if (!Objects.equals(this.bit7Field._root(), _root()))
                    throw new ConsistencyError("bit7_field", _root(), this.bit7Field._root());
                if (!Objects.equals(this.bit7Field._parent(), this))
                    throw new ConsistencyError("bit7_field", this, this.bit7Field._parent());
                if (this.bit7Field.hasChain() != hasChain())
                    throw new ConsistencyError("bit7_field", hasChain(), this.bit7Field.hasChain());
            }
            if (hasBit10()) {
                if (!Objects.equals(this.bit10Field._root(), _root()))
                    throw new ConsistencyError("bit10_field", _root(), this.bit10Field._root());
                if (!Objects.equals(this.bit10Field._parent(), this))
                    throw new ConsistencyError("bit10_field", this, this.bit10Field._parent());
            }
            if (hasBit6()) {
                if (!Objects.equals(this.bit6Field._root(), _root()))
                    throw new ConsistencyError("bit6_field", _root(), this.bit6Field._root());
                if (!Objects.equals(this.bit6Field._parent(), this))
                    throw new ConsistencyError("bit6_field", this, this.bit6Field._parent());
            }
            if (hasBit5()) {
                if (!Objects.equals(this.bit5Field._root(), _root()))
                    throw new ConsistencyError("bit5_field", _root(), this.bit5Field._root());
                if (!Objects.equals(this.bit5Field._parent(), this))
                    throw new ConsistencyError("bit5_field", this, this.bit5Field._parent());
            }
            _dirty = false;
        }
        private Boolean hasBit10;
        public Boolean hasBit10() {
            if (this.hasBit10 != null)
                return this.hasBit10;
            this.hasBit10 = (word() & 1024) != 0;
            return this.hasBit10;
        }
        public void _invalidateHasBit10() { this.hasBit10 = null; }
        private Boolean hasBit11;
        public Boolean hasBit11() {
            if (this.hasBit11 != null)
                return this.hasBit11;
            this.hasBit11 = (word() & 2048) != 0;
            return this.hasBit11;
        }
        public void _invalidateHasBit11() { this.hasBit11 = null; }
        private Boolean hasBit5;
        public Boolean hasBit5() {
            if (this.hasBit5 != null)
                return this.hasBit5;
            this.hasBit5 = (word() & 32) != 0;
            return this.hasBit5;
        }
        public void _invalidateHasBit5() { this.hasBit5 = null; }
        private Boolean hasBit6;
        public Boolean hasBit6() {
            if (this.hasBit6 != null)
                return this.hasBit6;
            this.hasBit6 = (word() & 64) != 0;
            return this.hasBit6;
        }
        public void _invalidateHasBit6() { this.hasBit6 = null; }
        private Boolean hasBit7;
        public Boolean hasBit7() {
            if (this.hasBit7 != null)
                return this.hasBit7;
            this.hasBit7 =  ((!(isLater())) && ((word() & 128) != 0)) ;
            return this.hasBit7;
        }
        public void _invalidateHasBit7() { this.hasBit7 = null; }
        private CategoryBit7 bit7Field;
        private CategoryBit10 bit10Field;
        private CategoryBit6 bit6Field;
        private CategoryBit5 bit5Field;
        private int word;
        private boolean isLater;
        private boolean hasChain;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public CategoryBit7 bit7Field() { return bit7Field; }
        public void setBit7Field(CategoryBit7 _v) { _dirty = true; bit7Field = _v; }
        public CategoryBit10 bit10Field() { return bit10Field; }
        public void setBit10Field(CategoryBit10 _v) { _dirty = true; bit10Field = _v; }
        public CategoryBit6 bit6Field() { return bit6Field; }
        public void setBit6Field(CategoryBit6 _v) { _dirty = true; bit6Field = _v; }
        public CategoryBit5 bit5Field() { return bit5Field; }
        public void setBit5Field(CategoryBit5 _v) { _dirty = true; bit5Field = _v; }

        /**
         * Initial presence mask (category 0) or continuation mask word (later categories).
         */
        public int word() { return word; }
        public void setWord(int _v) { _dirty = true; word = _v; }

        /**
         * True for continuation categories (index >= 1) to apply inheritance rules.
         */
        public boolean isLater() { return isLater; }
        public void setIsLater(boolean _v) { _dirty = true; isLater = _v; }

        /**
         * True when header continuation_masks is non-empty (bit 7 wrapper reads two blocks).
         */
        public boolean hasChain() { return hasChain; }
        public void setHasChain(boolean _v) { _dirty = true; hasChain = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Category optional fields preceding bits 4/14 in dispatch order (0x103cc630):
     * bit 12 (ADAS ordinal) -> bits 0/1 (varint or bit-branch) -> bit 15 (inverted s1)
     * -> bit 2 (high-bit-terminated byte list) -> bits 3/13 (unsigned varint).
     */
    public static class TrailingCategoryPreHuffman extends KaitaiStruct.ReadWrite {
        public TrailingCategoryPreHuffman(int word, boolean isLater) {
            this(null, null, null, word, isLater);
        }

        public TrailingCategoryPreHuffman(KaitaiStream _io, int word, boolean isLater) {
            this(_io, null, null, word, isLater);
        }

        public TrailingCategoryPreHuffman(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, int word, boolean isLater) {
            this(_io, _parent, null, word, isLater);
        }

        public TrailingCategoryPreHuffman(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, int word, boolean isLater) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.word = word;
            this.isLater = isLater;
        }
        public void _read() {
            if (hasBit12()) {
                this.bit12Adas = new CategoryBit12(this._io, this, _root);
                this.bit12Adas._read();
            }
            if (hasBit1()) {
                this.bit1Field = new CategoryBit1(this._io, this, _root, hasBit0());
                this.bit1Field._read();
            }
            if (!(hasBit15())) {
                this.bit15Byte = this._io.readS1();
            }
            if (hasBit2()) {
                this.bit2List = new CategoryBit2(this._io, this, _root);
                this.bit2List._read();
            }
            if ( ((hasBit3()) && (!(hasBit13()))) ) {
                this.bit3Varint = new Bigend128U(this._io);
                this.bit3Varint._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasBit12()) {
                this.bit12Adas._fetchInstances();
            }
            if (hasBit1()) {
                this.bit1Field._fetchInstances();
            }
            if (!(hasBit15())) {
            }
            if (hasBit2()) {
                this.bit2List._fetchInstances();
            }
            if ( ((hasBit3()) && (!(hasBit13()))) ) {
                this.bit3Varint._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (hasBit12()) {
                this.bit12Adas._write_Seq(this._io);
            }
            if (hasBit1()) {
                this.bit1Field._write_Seq(this._io);
            }
            if (!(hasBit15())) {
                this._io.writeS1(this.bit15Byte);
            }
            if (hasBit2()) {
                this.bit2List._write_Seq(this._io);
            }
            if ( ((hasBit3()) && (!(hasBit13()))) ) {
                this.bit3Varint._write_Seq(this._io);
            }
        }

        public void _check() {
            if (hasBit12()) {
                if (!Objects.equals(this.bit12Adas._root(), _root()))
                    throw new ConsistencyError("bit12_adas", _root(), this.bit12Adas._root());
                if (!Objects.equals(this.bit12Adas._parent(), this))
                    throw new ConsistencyError("bit12_adas", this, this.bit12Adas._parent());
            }
            if (hasBit1()) {
                if (!Objects.equals(this.bit1Field._root(), _root()))
                    throw new ConsistencyError("bit1_field", _root(), this.bit1Field._root());
                if (!Objects.equals(this.bit1Field._parent(), this))
                    throw new ConsistencyError("bit1_field", this, this.bit1Field._parent());
                if (this.bit1Field.hasBit0() != hasBit0())
                    throw new ConsistencyError("bit1_field", hasBit0(), this.bit1Field.hasBit0());
            }
            if (!(hasBit15())) {
            }
            if (hasBit2()) {
                if (!Objects.equals(this.bit2List._root(), _root()))
                    throw new ConsistencyError("bit2_list", _root(), this.bit2List._root());
                if (!Objects.equals(this.bit2List._parent(), this))
                    throw new ConsistencyError("bit2_list", this, this.bit2List._parent());
            }
            if ( ((hasBit3()) && (!(hasBit13()))) ) {
            }
            _dirty = false;
        }
        private Boolean bits414InheritedNames;
        public Boolean bits414InheritedNames() {
            if (this.bits414InheritedNames != null)
                return this.bits414InheritedNames;
            this.bits414InheritedNames = (word() & 16384) != 0;
            return this.bits414InheritedNames;
        }
        public void _invalidateBits414InheritedNames() { this.bits414InheritedNames = null; }
        private Boolean hasBit0;
        public Boolean hasBit0() {
            if (this.hasBit0 != null)
                return this.hasBit0;
            this.hasBit0 =  (((word() & 1) != 0) && ( ((!(isLater())) || ((word() & 32768) == 0)) )) ;
            return this.hasBit0;
        }
        public void _invalidateHasBit0() { this.hasBit0 = null; }
        private Boolean hasBit1;
        public Boolean hasBit1() {
            if (this.hasBit1 != null)
                return this.hasBit1;
            this.hasBit1 =  (((word() & 2) != 0) && ( ((!(isLater())) || ((word() & 32768) == 0)) )) ;
            return this.hasBit1;
        }
        public void _invalidateHasBit1() { this.hasBit1 = null; }
        private Boolean hasBit12;
        public Boolean hasBit12() {
            if (this.hasBit12 != null)
                return this.hasBit12;
            this.hasBit12 =  (((word() & 4096) != 0) && ( ((!(isLater())) || ((word() & 128) == 0)) )) ;
            return this.hasBit12;
        }
        public void _invalidateHasBit12() { this.hasBit12 = null; }
        private Boolean hasBit13;
        public Boolean hasBit13() {
            if (this.hasBit13 != null)
                return this.hasBit13;
            this.hasBit13 = (word() & 8192) != 0;
            return this.hasBit13;
        }
        public void _invalidateHasBit13() { this.hasBit13 = null; }
        private Boolean hasBit15;
        public Boolean hasBit15() {
            if (this.hasBit15 != null)
                return this.hasBit15;
            this.hasBit15 =  ((isLater()) || ((word() & 32768) != 0)) ;
            return this.hasBit15;
        }
        public void _invalidateHasBit15() { this.hasBit15 = null; }
        private Boolean hasBit2;
        public Boolean hasBit2() {
            if (this.hasBit2 != null)
                return this.hasBit2;
            this.hasBit2 =  ((!(isLater())) && ((word() & 4) != 0)) ;
            return this.hasBit2;
        }
        public void _invalidateHasBit2() { this.hasBit2 = null; }
        private Boolean hasBit3;
        public Boolean hasBit3() {
            if (this.hasBit3 != null)
                return this.hasBit3;
            this.hasBit3 =  (((word() & 8) != 0) && ( ((!(isLater())) || ((word() & 4) == 0)) )) ;
            return this.hasBit3;
        }
        public void _invalidateHasBit3() { this.hasBit3 = null; }
        private Boolean hasBits414;
        public Boolean hasBits414() {
            if (this.hasBits414 != null)
                return this.hasBits414;
            this.hasBits414 = (word() & 16) != 0;
            return this.hasBits414;
        }
        public void _invalidateHasBits414() { this.hasBits414 = null; }
        private CategoryBit12 bit12Adas;
        private CategoryBit1 bit1Field;
        private Byte bit15Byte;
        private CategoryBit2 bit2List;
        private Bigend128U bit3Varint;
        private int word;
        private boolean isLater;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public CategoryBit12 bit12Adas() { return bit12Adas; }
        public void setBit12Adas(CategoryBit12 _v) { _dirty = true; bit12Adas = _v; }
        public CategoryBit1 bit1Field() { return bit1Field; }
        public void setBit1Field(CategoryBit1 _v) { _dirty = true; bit1Field = _v; }
        public Byte bit15Byte() { return bit15Byte; }
        public void setBit15Byte(Byte _v) { _dirty = true; bit15Byte = _v; }
        public CategoryBit2 bit2List() { return bit2List; }
        public void setBit2List(CategoryBit2 _v) { _dirty = true; bit2List = _v; }
        public Bigend128U bit3Varint() { return bit3Varint; }
        public void setBit3Varint(Bigend128U _v) { _dirty = true; bit3Varint = _v; }

        /**
         * Initial presence mask (category 0) or continuation mask word (later categories).
         */
        public int word() { return word; }
        public void setWord(int _v) { _dirty = true; word = _v; }

        /**
         * True for continuation categories (index >= 1) to apply inheritance rules.
         */
        public boolean isLater() { return isLater; }
        public void setIsLater(boolean _v) { _dirty = true; isLater = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * One trailing per-road attribute payload frame addressed by uncompressed road
     * reference (recIdx, bytePos) after the admin tail.
     */
    public static class TrailingPayloadFrame extends KaitaiStruct.ReadWrite {
        public static TrailingPayloadFrame fromFile(String fileName) throws IOException {
            return new TrailingPayloadFrame(new ByteBufferKaitaiStream(fileName));
        }
        public TrailingPayloadFrame() {
            this(null, null, null);
        }

        public TrailingPayloadFrame(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrailingPayloadFrame(KaitaiStream _io, LmoreShapesAttribute _parent) {
            this(_io, _parent, null);
        }

        public TrailingPayloadFrame(KaitaiStream _io, LmoreShapesAttribute _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.lenBody = new Bigend128U(this._io);
            this.lenBody._read();
            this._raw_body = this._io.readBytes(lenBody().value());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new TrailingPayloadPrefix(_io__raw_body, this, _root);
            this.body._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.lenBody._fetchInstances();
            this.body._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.lenBody._write_Seq(this._io);
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(lenBody().value());
            this._io.addChildStream(_io__raw_body);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (lenBody().value()));
                final TrailingPayloadFrame _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != lenBody().value())
                            throw new ConsistencyError("raw(body)", lenBody().value(), _this._raw_body.length);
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
        private Bigend128U lenBody;
        private TrailingPayloadPrefix body;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute _parent;
        private byte[] _raw_body;
        public Bigend128U lenBody() { return lenBody; }
        public void setLenBody(Bigend128U _v) { _dirty = true; lenBody = _v; }
        public TrailingPayloadPrefix body() { return body; }
        public void setBody(TrailingPayloadPrefix _v) { _dirty = true; body = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }

    /**
     * Detailed category-mask & continuation header parsed after resolving section-8 flag bit 15.
     */
    public static class TrailingPayloadHeader extends KaitaiStruct.ReadWrite {
        public TrailingPayloadHeader(boolean hasExtCount) {
            this(null, null, null, hasExtCount);
        }

        public TrailingPayloadHeader(KaitaiStream _io, boolean hasExtCount) {
            this(_io, null, null, hasExtCount);
        }

        public TrailingPayloadHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, boolean hasExtCount) {
            this(_io, _parent, null, hasExtCount);
        }

        public TrailingPayloadHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root, boolean hasExtCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.hasExtCount = hasExtCount;
        }
        public void _read() {
            this.rawFlagIndex = this._io.readU1();
            if (rawFlagIndex() == 255) {
                this.extFlagIndex = this._io.readU2le();
            }
            if (hasExtCount()) {
                this.extCountRaw = this._io.readU1();
            }
            if ( ((hasExtCount()) && (extCount() > 0)) ) {
                this.extWords = new ArrayList<Long>();
                for (int i = 0; i < extCount(); i++) {
                    this.extWords.add(this._io.readU4le());
                }
            }
            this.initialMask = this._io.readU2le();
            if ((initialMask() & 256) != 0) {
                this.continuationMasks = new ArrayList<Integer>();
                {
                    int _it;
                    int i = 0;
                    do {
                        _it = this._io.readU2le();
                        this.continuationMasks.add(_it);
                        i++;
                    } while (!((_it & 256) == 0));
                }
            }
            this.runLengths = new ArrayList<Bigend128U>();
            for (int i = 0; i < numRuns(); i++) {
                Bigend128U _t_runLengths = new Bigend128U(this._io);
                try {
                    _t_runLengths._read();
                } finally {
                    this.runLengths.add(_t_runLengths);
                }
            }
            this.fieldsAndExtRaw = this._io.readBytesFull();
            _dirty = false;
        }

        public void _fetchInstances() {
            if (rawFlagIndex() == 255) {
            }
            if (hasExtCount()) {
            }
            if ( ((hasExtCount()) && (extCount() > 0)) ) {
                for (int i = 0; i < this.extWords.size(); i++) {
                }
            }
            if ((initialMask() & 256) != 0) {
                for (int i = 0; i < this.continuationMasks.size(); i++) {
                }
            }
            for (int i = 0; i < this.runLengths.size(); i++) {
                this.runLengths.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.rawFlagIndex);
            if (rawFlagIndex() == 255) {
                this._io.writeU2le(this.extFlagIndex);
            }
            if (hasExtCount()) {
                this._io.writeU1(this.extCountRaw);
            }
            if ( ((hasExtCount()) && (extCount() > 0)) ) {
                for (int i = 0; i < this.extWords.size(); i++) {
                    this._io.writeU4le(this.extWords.get(((Number) (i)).intValue()));
                }
            }
            this._io.writeU2le(this.initialMask);
            if ((initialMask() & 256) != 0) {
                for (int i = 0; i < this.continuationMasks.size(); i++) {
                    this._io.writeU2le(this.continuationMasks.get(((Number) (i)).intValue()));
                }
            }
            for (int i = 0; i < this.runLengths.size(); i++) {
                this.runLengths.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            this._io.writeBytes(this.fieldsAndExtRaw);
            if (!(this._io.isEof()))
                throw new ConsistencyError("fields_and_ext_raw", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (rawFlagIndex() == 255) {
            }
            if (hasExtCount()) {
            }
            if ( ((hasExtCount()) && (extCount() > 0)) ) {
                if (this.extWords.size() != extCount())
                    throw new ConsistencyError("ext_words", extCount(), this.extWords.size());
                for (int i = 0; i < this.extWords.size(); i++) {
                }
            }
            if ((initialMask() & 256) != 0) {
                if (this.continuationMasks.size() == 0)
                    throw new ConsistencyError("continuation_masks", 0, this.continuationMasks.size());
                for (int i = 0; i < this.continuationMasks.size(); i++) {
                    {
                        int _it = this.continuationMasks.get(((Number) (i)).intValue());
                        if (((_it & 256) == 0) != (i == this.continuationMasks.size() - 1))
                            throw new ConsistencyError("continuation_masks", i == this.continuationMasks.size() - 1, (_it & 256) == 0);
                    }
                }
            }
            if (this.runLengths.size() != numRuns())
                throw new ConsistencyError("run_lengths", numRuns(), this.runLengths.size());
            for (int i = 0; i < this.runLengths.size(); i++) {
            }
            _dirty = false;
        }
        private Integer categoryCount;
        public Integer categoryCount() {
            if (this.categoryCount != null)
                return this.categoryCount;
            this.categoryCount = ((Number) (((int) 1) + numRuns())).intValue();
            return this.categoryCount;
        }
        public void _invalidateCategoryCount() { this.categoryCount = null; }
        private Integer extCount;
        public Integer extCount() {
            if (this.extCount != null)
                return this.extCount;
            this.extCount = ((Number) (( ((hasExtCount()) && (extCountRaw() < 128))  ? ((Number) (extCountRaw())).intValue() : ((int) 0)))).intValue();
            return this.extCount;
        }
        public void _invalidateExtCount() { this.extCount = null; }
        private Integer flagIndex;
        public Integer flagIndex() {
            if (this.flagIndex != null)
                return this.flagIndex;
            this.flagIndex = ((Number) ((rawFlagIndex() == 255 ? ((Number) (extFlagIndex())).intValue() : ((Number) (rawFlagIndex())).intValue()))).intValue();
            return this.flagIndex;
        }
        public void _invalidateFlagIndex() { this.flagIndex = null; }
        private Boolean hasBit12Adas;
        public Boolean hasBit12Adas() {
            if (this.hasBit12Adas != null)
                return this.hasBit12Adas;
            this.hasBit12Adas = (initialMask() & 4096) != 0;
            return this.hasBit12Adas;
        }
        public void _invalidateHasBit12Adas() { this.hasBit12Adas = null; }
        private Boolean hasBit9Extension;
        public Boolean hasBit9Extension() {
            if (this.hasBit9Extension != null)
                return this.hasBit9Extension;
            this.hasBit9Extension = (initialMask() & 512) != 0;
            return this.hasBit9Extension;
        }
        public void _invalidateHasBit9Extension() { this.hasBit9Extension = null; }
        private Boolean hasChain;
        public Boolean hasChain() {
            if (this.hasChain != null)
                return this.hasChain;
            this.hasChain = (initialMask() & 256) != 0;
            return this.hasChain;
        }
        public void _invalidateHasChain() { this.hasChain = null; }
        private Integer numRuns;
        public Integer numRuns() {
            if (this.numRuns != null)
                return this.numRuns;
            this.numRuns = ((Number) ((hasChain() ? ((Number) (continuationMasks().size())).intValue() : ((int) 0)))).intValue();
            return this.numRuns;
        }
        public void _invalidateNumRuns() { this.numRuns = null; }
        private int rawFlagIndex;
        private Integer extFlagIndex;
        private Integer extCountRaw;
        private List<Long> extWords;
        private int initialMask;
        private List<Integer> continuationMasks;
        private List<Bigend128U> runLengths;
        private byte[] fieldsAndExtRaw;
        private boolean hasExtCount;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public int rawFlagIndex() { return rawFlagIndex; }
        public void setRawFlagIndex(int _v) { _dirty = true; rawFlagIndex = _v; }
        public Integer extFlagIndex() { return extFlagIndex; }
        public void setExtFlagIndex(Integer _v) { _dirty = true; extFlagIndex = _v; }
        public Integer extCountRaw() { return extCountRaw; }
        public void setExtCountRaw(Integer _v) { _dirty = true; extCountRaw = _v; }
        public List<Long> extWords() { return extWords; }
        public void setExtWords(List<Long> _v) { _dirty = true; extWords = _v; }
        public int initialMask() { return initialMask; }
        public void setInitialMask(int _v) { _dirty = true; initialMask = _v; }
        public List<Integer> continuationMasks() { return continuationMasks; }
        public void setContinuationMasks(List<Integer> _v) { _dirty = true; continuationMasks = _v; }
        public List<Bigend128U> runLengths() { return runLengths; }
        public void setRunLengths(List<Bigend128U> _v) { _dirty = true; runLengths = _v; }
        public byte[] fieldsAndExtRaw() { return fieldsAndExtRaw; }
        public void setFieldsAndExtRaw(byte[] _v) { _dirty = true; fieldsAndExtRaw = _v; }

        /**
         * Value of (common_data.sec8[flag_index] & 0x8000) != 0.
         */
        public boolean hasExtCount() { return hasExtCount; }
        public void setHasExtCount(boolean _v) { _dirty = true; hasExtCount = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Common section-8 flag index header prefix for a trailing payload.
     */
    public static class TrailingPayloadPrefix extends KaitaiStruct.ReadWrite {
        public static TrailingPayloadPrefix fromFile(String fileName) throws IOException {
            return new TrailingPayloadPrefix(new ByteBufferKaitaiStream(fileName));
        }
        public TrailingPayloadPrefix() {
            this(null, null, null);
        }

        public TrailingPayloadPrefix(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrailingPayloadPrefix(KaitaiStream _io, LmoreShapesAttribute.TrailingPayloadFrame _parent) {
            this(_io, _parent, null);
        }

        public TrailingPayloadPrefix(KaitaiStream _io, LmoreShapesAttribute.TrailingPayloadFrame _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rawFlagIndex = this._io.readU1();
            if (rawFlagIndex() == 255) {
                this.extFlagIndex = this._io.readU2le();
            }
            this.restRaw = this._io.readBytesFull();
            _dirty = false;
        }

        public void _fetchInstances() {
            if (rawFlagIndex() == 255) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.rawFlagIndex);
            if (rawFlagIndex() == 255) {
                this._io.writeU2le(this.extFlagIndex);
            }
            this._io.writeBytes(this.restRaw);
            if (!(this._io.isEof()))
                throw new ConsistencyError("rest_raw", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (rawFlagIndex() == 255) {
            }
            _dirty = false;
        }
        private Integer flagIndex;

        /**
         * Indexes common_data.binary section 8 (attr_flag_entry; bit 15 gates extended u32 header entries).
         */
        public Integer flagIndex() {
            if (this.flagIndex != null)
                return this.flagIndex;
            this.flagIndex = ((Number) ((rawFlagIndex() == 255 ? ((Number) (extFlagIndex())).intValue() : ((Number) (rawFlagIndex())).intValue()))).intValue();
            return this.flagIndex;
        }
        public void _invalidateFlagIndex() { this.flagIndex = null; }
        private int rawFlagIndex;
        private Integer extFlagIndex;
        private byte[] restRaw;
        private LmoreShapesAttribute _root;
        private LmoreShapesAttribute.TrailingPayloadFrame _parent;
        public int rawFlagIndex() { return rawFlagIndex; }
        public void setRawFlagIndex(int _v) { _dirty = true; rawFlagIndex = _v; }
        public Integer extFlagIndex() { return extFlagIndex; }
        public void setExtFlagIndex(Integer _v) { _dirty = true; extFlagIndex = _v; }
        public byte[] restRaw() { return restRaw; }
        public void setRestRaw(byte[] _v) { _dirty = true; restRaw = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public LmoreShapesAttribute.TrailingPayloadFrame _parent() { return _parent; }
        public void set_parent(LmoreShapesAttribute.TrailingPayloadFrame _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Length-prefixed byte string (may contain embedded NULs); native slot stride is 0x504.
     */
    public static class TrailingStringItem extends KaitaiStruct.ReadWrite {
        public static TrailingStringItem fromFile(String fileName) throws IOException {
            return new TrailingStringItem(new ByteBufferKaitaiStream(fileName));
        }
        public TrailingStringItem() {
            this(null, null, null);
        }

        public TrailingStringItem(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrailingStringItem(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public TrailingStringItem(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShapesAttribute _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.byteLen = new Bigend128U(this._io);
            this.byteLen._read();
            this.rawBytes = this._io.readBytes(byteLen().value());
            _dirty = false;
        }

        public void _fetchInstances() {
            this.byteLen._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.byteLen._write_Seq(this._io);
            this._io.writeBytes(this.rawBytes);
        }

        public void _check() {
            if (this.rawBytes.length != byteLen().value())
                throw new ConsistencyError("raw_bytes", byteLen().value(), this.rawBytes.length);
            _dirty = false;
        }
        private Bigend128U byteLen;
        private byte[] rawBytes;
        private LmoreShapesAttribute _root;
        private KaitaiStruct.ReadWrite _parent;
        public Bigend128U byteLen() { return byteLen; }
        public void setByteLen(Bigend128U _v) { _dirty = true; byteLen = _v; }
        public byte[] rawBytes() { return rawBytes; }
        public void setRawBytes(byte[] _v) { _dirty = true; rawBytes = _v; }
        public LmoreShapesAttribute _root() { return _root; }
        public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    private int timeRuleIndex;
    private int defaultNameVal;
    private int defaultPhonemeVal;
    private Bigend128U declaredSegmentSectionLen;
    private SegSection segmentSection;
    private Bigend128U adminLeadingValue;
    private AdminSection adminBlock;
    private List<TrailingPayloadFrame> trailingRecords;
    private Bigend128U tailEntryCount;
    private byte[] tailAndTrailingRaw;
    private LmoreShapesAttribute _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Byte 0: selects time-conversion rule in common_data section 0.
     */
    public int timeRuleIndex() { return timeRuleIndex; }
    public void setTimeRuleIndex(int _v) { _dirty = true; timeRuleIndex = _v; }

    /**
     * Byte 1: default language value code for segments & admin tags.
     */
    public int defaultNameVal() { return defaultNameVal; }
    public void setDefaultNameVal(int _v) { _dirty = true; defaultNameVal = _v; }

    /**
     * Byte 2: default phoneme language value code.
     */
    public int defaultPhonemeVal() { return defaultPhonemeVal; }
    public void setDefaultPhonemeVal(int _v) { _dirty = true; defaultPhonemeVal = _v; }
    public Bigend128U declaredSegmentSectionLen() { return declaredSegmentSectionLen; }
    public void setDeclaredSegmentSectionLen(Bigend128U _v) { _dirty = true; declaredSegmentSectionLen = _v; }
    public SegSection segmentSection() { return segmentSection; }
    public void setSegmentSection(SegSection _v) { _dirty = true; segmentSection = _v; }

    /**
     * Nonzero activates country, admin-tag, ZIP lists, and attribute tail entries.
     */
    public Bigend128U adminLeadingValue() { return adminLeadingValue; }
    public void setAdminLeadingValue(Bigend128U _v) { _dirty = true; adminLeadingValue = _v; }
    public AdminSection adminBlock() { return adminBlock; }
    public void setAdminBlock(AdminSection _v) { _dirty = true; adminBlock = _v; }

    /**
     * When admin_leading_value == 0, trailing payloads begin immediately without an admin tail.
     */
    public List<TrailingPayloadFrame> trailingRecords() { return trailingRecords; }
    public void setTrailingRecords(List<TrailingPayloadFrame> _v) { _dirty = true; trailingRecords = _v; }

    /**
     * Number of 21-slot schema-driven attribute tail entries (counts defined in common_data sections 5 & 6).
     */
    public Bigend128U tailEntryCount() { return tailEntryCount; }
    public void setTailEntryCount(Bigend128U _v) { _dirty = true; tailEntryCount = _v; }

    /**
     * Schema-driven attribute tail entries followed by concatenated
     * [bigend128_u len][body] trailing attribute records referenced at (recIdx, pos).
     * Decode individual trailing records via trailing_payload_frame and f11_bit9_extension.
     */
    public byte[] tailAndTrailingRaw() { return tailAndTrailingRaw; }
    public void setTailAndTrailingRaw(byte[] _v) { _dirty = true; tailAndTrailingRaw = _v; }
    public LmoreShapesAttribute _root() { return _root; }
    public void set_root(LmoreShapesAttribute _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
