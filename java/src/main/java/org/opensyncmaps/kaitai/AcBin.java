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
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Address-coding container and confirmed section/page/city/street/postal/trie
 * structures consumed by NavMapPluginMyGlobal.dll and NavMapPluginMyEarly.dll.
 * Verified against nav-a4-card, nav-a12-card, nav-f11-card, and nav-k8-card.
 * Notes:
 * - Header (28 bytes): magic 0xabf7d712, version 2.11, section_count (<=254),
 *   total_records, flags (bit 4..5 admin_levels, bit 6 word_prefix, bit 7
 *   filter_extra_records, bit 8 full_32bit_section_offsets; bits 0..3
 *   [0x0003 on all 4 cards] and bits 9..15 [0] have no reader in
 *   NavMapPluginMyGlobal.dll).
 * - Each section begins with a 12-byte header (packed index+count, payload
 *   CRC-32, city_id_base), followed by 13 group descriptors (section 0) or
 *   24 group descriptors (sections >= 1), followed by (page_count + 1)
 *   8-byte page index entries where the final uncounted entry is the
 *   terminal pair (section_byte_size, 0). Section table raw_offset bit 31
 *   is 0 on all sections across all 4 cards.
 * - Section 0 groups:
 *     0: country_table_page — Country records (12B fixed)
 *     1: state_table_page — State records (24B fixed)
 *     2: city_slot_page — City slot pages (3B cluster_base + u16 slot offsets +
 *        13/15B city records + u16 cluster deltas)
 *     3: cluster_directory_page — Cluster directory pages (3B city_delta_base +
 *        u16 slot offsets + 8B header + u16 city deltas)
 *     4: v22_list_page — Nearby city IDs per city (<=10 v22_be IDs/slot)
 *     5: (Empty on all 4 cards; NavMapPluginMyGlobal.dll FUN_105710cc reads
 *        flat sorted 4-byte <u16 key_city_id, u16 val_city_id> pairs via
 *        sec0_group5_pair_page; NavMapPluginMyEarly.dll 0x1009d5bc reads slotted
 *        1B length-prefixed UTF-8 strings)
 *     6: global_dictionary_page — Fragment/synonym dictionary (14-bit ranged
 *        Pascal UTF-8 aliases + 2-bit slot tags)
 *     7: v22_list_page — Global name lists (v22_be group 8 string IDs)
 *     8: global_display_string_page — Global display strings (u1 language + UTF-8)
 *     9/10/11: admin_directory_page — Country/State/City directory rows (8B <iI>
 *        pointing to group 12)
 *     12: trie_page — Breadth-first admin/city search trie pages
 * - Regional (section >= 1) groups:
 *     0: regional_street_page — Street records (12B header + u16 slot offsets +
 *        flags/cluster_delta/v22_be name_list_delta/optional u16 house_list)
 *     1: regional_highway_index_page — Major roads/highways (flat u4[] Group 11
 *        name_list_ids)
 *     2: regional_map_ref_page — Map-reader reference runs (u4 first_word +
 *        u1 count + u4[] second_words)
 *     3: regional_intersection_page — Street intersections (v22_be street_delta +
 *        u3_le point_id)
 *     4: regional_highway_exit_page — Highway exits indexed by (grp1_idx<<1)|dir
 *        (20B anchor + delta records; read by NavMapPluginMyEarly.dll, absent
 *        from NavMapPluginMyGlobal.dll)
 *     5: regional_name_streets_page — Group 12 name -> street_id list
 *        (v15_be distinct_city_count + v22_be[] street_id_deltas)
 *     6: v22_list_page — Name variant lists (v22_be[] Group 12 name_id deltas)
 *     7: regional_postal_page — Postal/ZIP codes + city ID lists
 *     8: regional_sub_postal_page — Split sub-postcodes (F11 only: u16 Group 7
 *        slot + suffix + v22_be[] street_id_deltas)
 *     9: v22_list_page — City -> postal Group 7 slot IDs (v22_be[])
 *     10: v22_list_page — Street -> even-tagged postal Group 7 slot IDs (v22_be[])
 *     11: v22_list_page — Street/highway -> Group 12 name_id lists (v22_be[])
 *     12: regional_name_page — Regional street names + trailing local token table
 *     13: (Empty on all 4 cards; NavMapPluginMyGlobal.dll FUN_10571af4 reads
 *        slotted 14-byte house-point entries via regional_house_point_page
 *        only when names_per_record == 4; NavMapPluginMyEarly.dll 0x1009e88c
 *        uses bit-15 range deltas)
 *     14/15: regional_street_point_page — City/Postal street -> intersection
 *        point runs (scope_id, high_name_bucket, count, (u3 name_id, u3 point_id)[])
 *     16: regional_coordinate_page — Intersection coordinates ((s2, s2, u2 count) +
 *        24-bit 12/12-bit delta coordinates * 2 ticks)
 *     17: regional_phoneme_page — ASR phoneme strings (ASCII[3] lang + u1 len + bytes;
 *        read in NavMapPluginMyGlobal.dll 0x10575ebc via 0x1057f37c -> 0x10569f90;
 *        absent from NavMapPluginMyEarly.dll)
 *     18/19/20/21: admin_directory_page — City/Postal/Street/Cluster search trie
 *        directories (8B <iI> pointing to group 23)
 *     22: paired_directory_page — Paired (city+postal) trie directory (12B <iiI>
 *        pointing to group 23)
 *     23: trie_page — Breadth-first regional search trie pages
 */
public class AcBin extends KaitaiStruct.ReadWrite {
    public static AcBin fromFile(String fileName) throws IOException {
        return new AcBin(new ByteBufferKaitaiStream(fileName));
    }
    public AcBin() {
        this(null, null, null);
    }

    public AcBin(KaitaiStream _io) {
        this(_io, null, null);
    }

    public AcBin(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public AcBin(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.header = new FileHeader(this._io, this, _root);
        this.header._read();
        this.sectionTable = new ArrayList<SectionEntry>();
        for (int i = 0; i < header().sectionCount(); i++) {
            SectionEntry _t_sectionTable = new SectionEntry(this._io, this, _root, ((Number) (i)).intValue());
            try {
                _t_sectionTable._read();
            } finally {
                this.sectionTable.add(_t_sectionTable);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        this.header._fetchInstances();
        for (int i = 0; i < this.sectionTable.size(); i++) {
            this.sectionTable.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this.header._write_Seq(this._io);
        for (int i = 0; i < this.sectionTable.size(); i++) {
            this.sectionTable.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (!Objects.equals(this.header._root(), _root()))
            throw new ConsistencyError("header", _root(), this.header._root());
        if (!Objects.equals(this.header._parent(), this))
            throw new ConsistencyError("header", this, this.header._parent());
        if (this.sectionTable.size() != header().sectionCount())
            throw new ConsistencyError("section_table", header().sectionCount(), this.sectionTable.size());
        for (int i = 0; i < this.sectionTable.size(); i++) {
            if (!Objects.equals(this.sectionTable.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("section_table", _root(), this.sectionTable.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.sectionTable.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("section_table", this, this.sectionTable.get(((Number) (i)).intValue())._parent());
            if (this.sectionTable.get(((Number) (i)).intValue()).secIdx() != ((Number) (i)).intValue())
                throw new ConsistencyError("section_table", ((Number) (i)).intValue(), this.sectionTable.get(((Number) (i)).intValue()).secIdx());
        }
        _dirty = false;
    }

    /**
     * Section 0 Group 9/10/11 directory mapping parent admin IDs to Group 12 trie pages.
     */
    public static class AdminDirectoryPage extends KaitaiStruct.ReadWrite {
        public static AdminDirectoryPage fromFile(String fileName) throws IOException {
            return new AdminDirectoryPage(new ByteBufferKaitaiStream(fileName));
        }
        public AdminDirectoryPage() {
            this(null, null, null);
        }

        public AdminDirectoryPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AdminDirectoryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public AdminDirectoryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rows = new ArrayList<AdminDirectoryRow>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    AdminDirectoryRow _t_rows = new AdminDirectoryRow(this._io, this, _root);
                    try {
                        _t_rows._read();
                    } finally {
                        this.rows.add(_t_rows);
                    }
                    i++;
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
                if (this._io.isEof())
                    throw new ConsistencyError("rows", 0, this._io.size() - this._io.pos());
                this.rows.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("rows", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.rows.size(); i++) {
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("rows", _root(), this.rows.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("rows", this, this.rows.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<AdminDirectoryRow> rows;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<AdminDirectoryRow> rows() { return rows; }
        public void setRows(List<AdminDirectoryRow> _v) { _dirty = true; rows = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class AdminDirectoryRow extends KaitaiStruct.ReadWrite {
        public static AdminDirectoryRow fromFile(String fileName) throws IOException {
            return new AdminDirectoryRow(new ByteBufferKaitaiStream(fileName));
        }
        public AdminDirectoryRow() {
            this(null, null, null);
        }

        public AdminDirectoryRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AdminDirectoryRow(KaitaiStream _io, AcBin.AdminDirectoryPage _parent) {
            this(_io, _parent, null);
        }

        public AdminDirectoryRow(KaitaiStream _io, AcBin.AdminDirectoryPage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.parentId = this._io.readS4le();
            this.packed = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeS4le(this.parentId);
            this._io.writeU4le(this.packed);
        }

        public void _check() {
            _dirty = false;
        }
        private Long kind;
        public Long kind() {
            if (this.kind != null)
                return this.kind;
            this.kind = ((Number) (((Number) (packed() & 127)).longValue())).longValue();
            return this.kind;
        }
        public void _invalidateKind() { this.kind = null; }
        private Long language;
        public Long language() {
            if (this.language != null)
                return this.language;
            this.language = ((Number) (((Number) (packed() >> 7 & 255)).longValue())).longValue();
            return this.language;
        }
        public void _invalidateLanguage() { this.language = null; }
        private Long relativePage;
        public Long relativePage() {
            if (this.relativePage != null)
                return this.relativePage;
            this.relativePage = ((Number) (((Number) (packed() >> 15 & 131071)).longValue())).longValue();
            return this.relativePage;
        }
        public void _invalidateRelativePage() { this.relativePage = null; }
        private int parentId;
        private long packed;
        private AcBin _root;
        private AcBin.AdminDirectoryPage _parent;
        public int parentId() { return parentId; }
        public void setParentId(int _v) { _dirty = true; parentId = _v; }
        public long packed() { return packed; }
        public void setPacked(long _v) { _dirty = true; packed = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.AdminDirectoryPage _parent() { return _parent; }
        public void set_parent(AcBin.AdminDirectoryPage _v) { _dirty = true; _parent = _v; }
    }
    public static class CityRecord extends KaitaiStruct.ReadWrite {
        public static CityRecord fromFile(String fileName) throws IOException {
            return new CityRecord(new ByteBufferKaitaiStream(fileName));
        }
        public CityRecord() {
            this(null, null, null);
        }

        public CityRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CityRecord(KaitaiStream _io, AcBin.CitySlotSlice _parent) {
            this(_io, _parent, null);
        }

        public CityRecord(KaitaiStream _io, AcBin.CitySlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.lead = this._io.readU2le();
            if (hasOptional()) {
                this.optionalU16 = this._io.readU2le();
            }
            this.nameListId = new U3Le(this._io, this, _root);
            this.nameListId._read();
            this.latRaw = this._io.readS4le();
            this.lonRaw = this._io.readS4le();
            this.clusterDeltas = new ArrayList<Integer>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    this.clusterDeltas.add(this._io.readU2le());
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasOptional()) {
            }
            this.nameListId._fetchInstances();
            for (int i = 0; i < this.clusterDeltas.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.lead);
            if (hasOptional()) {
                this._io.writeU2le(this.optionalU16);
            }
            this.nameListId._write_Seq(this._io);
            this._io.writeS4le(this.latRaw);
            this._io.writeS4le(this.lonRaw);
            for (int i = 0; i < this.clusterDeltas.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("cluster_deltas", 0, this._io.size() - this._io.pos());
                this._io.writeU2le(this.clusterDeltas.get(((Number) (i)).intValue()));
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("cluster_deltas", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (hasOptional()) {
            }
            if (!Objects.equals(this.nameListId._root(), _root()))
                throw new ConsistencyError("name_list_id", _root(), this.nameListId._root());
            if (!Objects.equals(this.nameListId._parent(), this))
                throw new ConsistencyError("name_list_id", this, this.nameListId._parent());
            for (int i = 0; i < this.clusterDeltas.size(); i++) {
            }
            _dirty = false;
        }
        private Long flagBit15;
        public Long flagBit15() {
            if (this.flagBit15 != null)
                return this.flagBit15;
            this.flagBit15 = ((Number) (((Number) (lead() >> 15 & 1)).longValue())).longValue();
            return this.flagBit15;
        }
        public void _invalidateFlagBit15() { this.flagBit15 = null; }
        private Boolean hasOptional;
        public Boolean hasOptional() {
            if (this.hasOptional != null)
                return this.hasOptional;
            this.hasOptional = (lead() & 16384) != 0;
            return this.hasOptional;
        }
        public void _invalidateHasOptional() { this.hasOptional = null; }
        private Long stateId;
        public Long stateId() {
            if (this.stateId != null)
                return this.stateId;
            this.stateId = ((Number) (((Number) (lead() & 16383)).longValue())).longValue();
            return this.stateId;
        }
        public void _invalidateStateId() { this.stateId = null; }
        private Long word0;

        /**
         * FUN_1056eebc out[0].
         */
        public Long word0() {
            if (this.word0 != null)
                return this.word0;
            this.word0 = ((Number) (((Number) ((lead() >> 15 | (lead() >> 14 & 1) << 1) | (lead() & 16383) << 2)).longValue())).longValue();
            return this.word0;
        }
        public void _invalidateWord0() { this.word0 = null; }
        private Long word1;

        /**
         * FUN_1056eebc out[1].
         */
        public Long word1() {
            if (this.word1 != null)
                return this.word1;
            this.word1 = ((Number) ((hasOptional() ? ((Number) (optionalU16())).longValue() : ((long) 4294967295L)))).longValue();
            return this.word1;
        }
        public void _invalidateWord1() { this.word1 = null; }
        private int lead;
        private Integer optionalU16;
        private U3Le nameListId;
        private int latRaw;
        private int lonRaw;
        private List<Integer> clusterDeltas;
        private AcBin _root;
        private AcBin.CitySlotSlice _parent;
        public int lead() { return lead; }
        public void setLead(int _v) { _dirty = true; lead = _v; }
        public Integer optionalU16() { return optionalU16; }
        public void setOptionalU16(Integer _v) { _dirty = true; optionalU16 = _v; }
        public U3Le nameListId() { return nameListId; }
        public void setNameListId(U3Le _v) { _dirty = true; nameListId = _v; }

        /**
         * Latitude in 1e-5 degrees.
         */
        public int latRaw() { return latRaw; }
        public void setLatRaw(int _v) { _dirty = true; latRaw = _v; }

        /**
         * Longitude in 1e-5 degrees.
         */
        public int lonRaw() { return lonRaw; }
        public void setLonRaw(int _v) { _dirty = true; lonRaw = _v; }

        /**
         * Trailing u16 deltas added to page cluster_base (FUN_10570dd0).
         */
        public List<Integer> clusterDeltas() { return clusterDeltas; }
        public void setClusterDeltas(List<Integer> _v) { _dirty = true; clusterDeltas = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.CitySlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.CitySlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 0 Group 2 decompressed page (FUN_1056eebc / FUN_10570dd0).
     * Begins with a 3-byte cluster_base, followed by (record_count + 1) u16
     * slot offsets relative to offset 3, then 13/15-byte city records with
     * trailing u16 cluster deltas.
     */
    public static class CitySlotPage extends KaitaiStruct.ReadWrite {
        public static CitySlotPage fromFile(String fileName) throws IOException {
            return new CitySlotPage(new ByteBufferKaitaiStream(fileName));
        }
        public CitySlotPage() {
            this(null, null, null);
        }

        public CitySlotPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CitySlotPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public CitySlotPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.clusterBase = new U3Le(this._io, this, _root);
            this.clusterBase._read();
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.clusterBase._fetchInstances();
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this.clusterBase._write_Seq(this._io);
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (!Objects.equals(this.clusterBase._root(), _root()))
                throw new ConsistencyError("cluster_base", _root(), this.clusterBase._root());
            if (!Objects.equals(this.clusterBase._parent(), this))
                throw new ConsistencyError("cluster_base", this, this.clusterBase._parent());
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<CitySlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<CitySlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<CitySlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                CitySlotSlice _t_slots = new CitySlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<CitySlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private U3Le clusterBase;
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public U3Le clusterBase() { return clusterBase; }
        public void setClusterBase(U3Le _v) { _dirty = true; clusterBase = _v; }
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class CitySlotSlice extends KaitaiStruct.ReadWrite {
        public CitySlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public CitySlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public CitySlotSlice(KaitaiStream _io, AcBin.CitySlotPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public CitySlotSlice(KaitaiStream _io, AcBin.CitySlotPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Integer endOff;
        public Integer endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((long) 3) + ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).intValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private CityRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public CityRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new CityRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(CityRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final CitySlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Integer startOff;
        public Integer startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((long) 3) + (idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).intValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.CitySlotPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.CitySlotPage _parent() { return _parent; }
        public void set_parent(AcBin.CitySlotPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }

    /**
     * Section 0 Group 3: 3-byte city_delta_base + u16 slot offsets + cluster records.
     */
    public static class ClusterDirectoryPage extends KaitaiStruct.ReadWrite {
        public static ClusterDirectoryPage fromFile(String fileName) throws IOException {
            return new ClusterDirectoryPage(new ByteBufferKaitaiStream(fileName));
        }
        public ClusterDirectoryPage() {
            this(null, null, null);
        }

        public ClusterDirectoryPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ClusterDirectoryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public ClusterDirectoryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.cityDeltaBase = new U3Le(this._io, this, _root);
            this.cityDeltaBase._read();
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.cityDeltaBase._fetchInstances();
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this.cityDeltaBase._write_Seq(this._io);
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (!Objects.equals(this.cityDeltaBase._root(), _root()))
                throw new ConsistencyError("city_delta_base", _root(), this.cityDeltaBase._root());
            if (!Objects.equals(this.cityDeltaBase._parent(), this))
                throw new ConsistencyError("city_delta_base", this, this.cityDeltaBase._parent());
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<ClusterSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<ClusterSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<ClusterSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                ClusterSlotSlice _t_slots = new ClusterSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<ClusterSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private U3Le cityDeltaBase;
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public U3Le cityDeltaBase() { return cityDeltaBase; }
        public void setCityDeltaBase(U3Le _v) { _dirty = true; cityDeltaBase = _v; }
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class ClusterRecord extends KaitaiStruct.ReadWrite {
        public static ClusterRecord fromFile(String fileName) throws IOException {
            return new ClusterRecord(new ByteBufferKaitaiStream(fileName));
        }
        public ClusterRecord() {
            this(null, null, null);
        }

        public ClusterRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ClusterRecord(KaitaiStream _io, AcBin.ClusterSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public ClusterRecord(KaitaiStream _io, AcBin.ClusterSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.stateId = this._io.readU2le();
            this.firstStreet = new U3Le(this._io, this, _root);
            this.firstStreet._read();
            this.lastStreet = new U3Le(this._io, this, _root);
            this.lastStreet._read();
            this.cityDeltas = new ArrayList<Integer>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    this.cityDeltas.add(this._io.readU2le());
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.firstStreet._fetchInstances();
            this.lastStreet._fetchInstances();
            for (int i = 0; i < this.cityDeltas.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.stateId);
            this.firstStreet._write_Seq(this._io);
            this.lastStreet._write_Seq(this._io);
            for (int i = 0; i < this.cityDeltas.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("city_deltas", 0, this._io.size() - this._io.pos());
                this._io.writeU2le(this.cityDeltas.get(((Number) (i)).intValue()));
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("city_deltas", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (!Objects.equals(this.firstStreet._root(), _root()))
                throw new ConsistencyError("first_street", _root(), this.firstStreet._root());
            if (!Objects.equals(this.firstStreet._parent(), this))
                throw new ConsistencyError("first_street", this, this.firstStreet._parent());
            if (!Objects.equals(this.lastStreet._root(), _root()))
                throw new ConsistencyError("last_street", _root(), this.lastStreet._root());
            if (!Objects.equals(this.lastStreet._parent(), this))
                throw new ConsistencyError("last_street", this, this.lastStreet._parent());
            for (int i = 0; i < this.cityDeltas.size(); i++) {
            }
            _dirty = false;
        }
        private int stateId;
        private U3Le firstStreet;
        private U3Le lastStreet;
        private List<Integer> cityDeltas;
        private AcBin _root;
        private AcBin.ClusterSlotSlice _parent;
        public int stateId() { return stateId; }
        public void setStateId(int _v) { _dirty = true; stateId = _v; }
        public U3Le firstStreet() { return firstStreet; }
        public void setFirstStreet(U3Le _v) { _dirty = true; firstStreet = _v; }
        public U3Le lastStreet() { return lastStreet; }
        public void setLastStreet(U3Le _v) { _dirty = true; lastStreet = _v; }
        public List<Integer> cityDeltas() { return cityDeltas; }
        public void setCityDeltas(List<Integer> _v) { _dirty = true; cityDeltas = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.ClusterSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.ClusterSlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class ClusterSlotSlice extends KaitaiStruct.ReadWrite {
        public ClusterSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public ClusterSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public ClusterSlotSlice(KaitaiStream _io, AcBin.ClusterDirectoryPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public ClusterSlotSlice(KaitaiStream _io, AcBin.ClusterDirectoryPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Integer endOff;
        public Integer endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((long) 3) + ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).intValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private ClusterRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public ClusterRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new ClusterRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(ClusterRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final ClusterSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Integer startOff;
        public Integer startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((long) 3) + (idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).intValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.ClusterDirectoryPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.ClusterDirectoryPage _parent() { return _parent; }
        public void set_parent(AcBin.ClusterDirectoryPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class CoordinateDelta extends KaitaiStruct.ReadWrite {
        public static CoordinateDelta fromFile(String fileName) throws IOException {
            return new CoordinateDelta(new ByteBufferKaitaiStream(fileName));
        }
        public CoordinateDelta() {
            this(null, null, null);
        }

        public CoordinateDelta(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CoordinateDelta(KaitaiStream _io, AcBin.CoordinateRun _parent) {
            this(_io, _parent, null);
        }

        public CoordinateDelta(KaitaiStream _io, AcBin.CoordinateRun _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.raw = new U3Le(this._io, this, _root);
            this.raw._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.raw._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.raw._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.raw._root(), _root()))
                throw new ConsistencyError("raw", _root(), this.raw._root());
            if (!Objects.equals(this.raw._parent(), this))
                throw new ConsistencyError("raw", this, this.raw._parent());
            _dirty = false;
        }
        private Long latDelta;
        public Long latDelta() {
            if (this.latDelta != null)
                return this.latDelta;
            this.latDelta = ((Number) (((Number) (raw().value() & 4095)).longValue())).longValue();
            return this.latDelta;
        }
        public void _invalidateLatDelta() { this.latDelta = null; }
        private Long lonDelta;
        public Long lonDelta() {
            if (this.lonDelta != null)
                return this.lonDelta;
            this.lonDelta = ((Number) (((Number) (raw().value() >> 12 & 4095)).longValue())).longValue();
            return this.lonDelta;
        }
        public void _invalidateLonDelta() { this.lonDelta = null; }
        private U3Le raw;
        private AcBin _root;
        private AcBin.CoordinateRun _parent;
        public U3Le raw() { return raw; }
        public void setRaw(U3Le _v) { _dirty = true; raw = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.CoordinateRun _parent() { return _parent; }
        public void set_parent(AcBin.CoordinateRun _v) { _dirty = true; _parent = _v; }
    }
    public static class CoordinateRun extends KaitaiStruct.ReadWrite {
        public static CoordinateRun fromFile(String fileName) throws IOException {
            return new CoordinateRun(new ByteBufferKaitaiStream(fileName));
        }
        public CoordinateRun() {
            this(null, null, null);
        }

        public CoordinateRun(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CoordinateRun(KaitaiStream _io, AcBin.RegionalCoordinatePage _parent) {
            this(_io, _parent, null);
        }

        public CoordinateRun(KaitaiStream _io, AcBin.RegionalCoordinatePage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.lonBase = this._io.readS2le();
            this.latBase = this._io.readS2le();
            this.pointCount = this._io.readU2le();
            this.points = new ArrayList<CoordinateDelta>();
            for (int i = 0; i < pointCount(); i++) {
                CoordinateDelta _t_points = new CoordinateDelta(this._io, this, _root);
                try {
                    _t_points._read();
                } finally {
                    this.points.add(_t_points);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.points.size(); i++) {
                this.points.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeS2le(this.lonBase);
            this._io.writeS2le(this.latBase);
            this._io.writeU2le(this.pointCount);
            for (int i = 0; i < this.points.size(); i++) {
                this.points.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.points.size() != pointCount())
                throw new ConsistencyError("points", pointCount(), this.points.size());
            for (int i = 0; i < this.points.size(); i++) {
                if (!Objects.equals(this.points.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("points", _root(), this.points.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.points.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("points", this, this.points.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private short lonBase;
        private short latBase;
        private int pointCount;
        private List<CoordinateDelta> points;
        private AcBin _root;
        private AcBin.RegionalCoordinatePage _parent;
        public short lonBase() { return lonBase; }
        public void setLonBase(short _v) { _dirty = true; lonBase = _v; }
        public short latBase() { return latBase; }
        public void setLatBase(short _v) { _dirty = true; latBase = _v; }
        public int pointCount() { return pointCount; }
        public void setPointCount(int _v) { _dirty = true; pointCount = _v; }
        public List<CoordinateDelta> points() { return points; }
        public void setPoints(List<CoordinateDelta> _v) { _dirty = true; points = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalCoordinatePage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalCoordinatePage _v) { _dirty = true; _parent = _v; }
    }
    public static class CountryRecord extends KaitaiStruct.ReadWrite {
        public static CountryRecord fromFile(String fileName) throws IOException {
            return new CountryRecord(new ByteBufferKaitaiStream(fileName));
        }
        public CountryRecord() {
            this(null, null, null);
        }

        public CountryRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CountryRecord(KaitaiStream _io, AcBin.CountryTablePage _parent) {
            this(_io, _parent, null);
        }

        public CountryRecord(KaitaiStream _io, AcBin.CountryTablePage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nameListId = this._io.readU4le();
            this.firstState = this._io.readU2le();
            this.lastState = this._io.readU2le();
            this.isoCode = new String(this._io.readBytes(4), StandardCharsets.US_ASCII);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.nameListId);
            this._io.writeU2le(this.firstState);
            this._io.writeU2le(this.lastState);
            this._io.writeBytes((this.isoCode).getBytes(Charset.forName("ASCII")));
        }

        public void _check() {
            if ((this.isoCode).getBytes(Charset.forName("ASCII")).length != 4)
                throw new ConsistencyError("iso_code", 4, (this.isoCode).getBytes(Charset.forName("ASCII")).length);
            _dirty = false;
        }
        private long nameListId;
        private int firstState;
        private int lastState;
        private String isoCode;
        private AcBin _root;
        private AcBin.CountryTablePage _parent;
        public long nameListId() { return nameListId; }
        public void setNameListId(long _v) { _dirty = true; nameListId = _v; }
        public int firstState() { return firstState; }
        public void setFirstState(int _v) { _dirty = true; firstState = _v; }
        public int lastState() { return lastState; }
        public void setLastState(int _v) { _dirty = true; lastState = _v; }
        public String isoCode() { return isoCode; }
        public void setIsoCode(String _v) { _dirty = true; isoCode = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.CountryTablePage _parent() { return _parent; }
        public void set_parent(AcBin.CountryTablePage _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 0 Group 0 decompressed/raw page (12-byte country records).
     */
    public static class CountryTablePage extends KaitaiStruct.ReadWrite {
        public static CountryTablePage fromFile(String fileName) throws IOException {
            return new CountryTablePage(new ByteBufferKaitaiStream(fileName));
        }
        public CountryTablePage() {
            this(null, null, null);
        }

        public CountryTablePage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CountryTablePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public CountryTablePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entries = new ArrayList<CountryRecord>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    CountryRecord _t_entries = new CountryRecord(this._io, this, _root);
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                    i++;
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
                if (this._io.isEof())
                    throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<CountryRecord> entries;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<CountryRecord> entries() { return entries; }
        public void setEntries(List<CountryRecord> _v) { _dirty = true; entries = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class DictionaryRecord extends KaitaiStruct.ReadWrite {
        public static DictionaryRecord fromFile(String fileName) throws IOException {
            return new DictionaryRecord(new ByteBufferKaitaiStream(fileName));
        }
        public DictionaryRecord() {
            this(null, null, null);
        }

        public DictionaryRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DictionaryRecord(KaitaiStream _io, AcBin.DictionarySlotSlice _parent) {
            this(_io, _parent, null);
        }

        public DictionaryRecord(KaitaiStream _io, AcBin.DictionarySlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.aliases = new ArrayList<PascalUtf8String>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    PascalUtf8String _t_aliases = new PascalUtf8String(this._io, this, _root);
                    try {
                        _t_aliases._read();
                    } finally {
                        this.aliases.add(_t_aliases);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.aliases.size(); i++) {
                this.aliases.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.aliases.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("aliases", 0, this._io.size() - this._io.pos());
                this.aliases.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("aliases", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.aliases.size(); i++) {
                if (!Objects.equals(this.aliases.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("aliases", _root(), this.aliases.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.aliases.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("aliases", this, this.aliases.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<PascalUtf8String> aliases;
        private AcBin _root;
        private AcBin.DictionarySlotSlice _parent;
        public List<PascalUtf8String> aliases() { return aliases; }
        public void setAliases(List<PascalUtf8String> _v) { _dirty = true; aliases = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.DictionarySlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.DictionarySlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class DictionarySlotSlice extends KaitaiStruct.ReadWrite {
        public DictionarySlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public DictionarySlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public DictionarySlotSlice(KaitaiStream _io, AcBin.GlobalDictionaryPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public DictionarySlotSlice(KaitaiStream _io, AcBin.GlobalDictionaryPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingOffsetsRaw().get(((Number) (idx())).intValue()) & 16383)).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private Long flags;
        public Long flags() {
            if (this.flags != null)
                return this.flags;
            this.flags = ((Number) (((Number) (rawStart() >> 14 & 3)).longValue())).longValue();
            return this.flags;
        }
        public void _invalidateFlags() { this.flags = null; }
        private Long rawStart;
        public Long rawStart() {
            if (this.rawStart != null)
                return this.rawStart;
            this.rawStart = ((Number) ((idx() == 0 ? ((Number) (_parent().firstOffsetRaw())).longValue() : ((Number) (_parent().remainingOffsetsRaw().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.rawStart;
        }
        public void _invalidateRawStart() { this.rawStart = null; }
        private DictionaryRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public DictionaryRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new DictionaryRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(DictionaryRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final DictionarySlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((Number) (rawStart() & 16383)).longValue())).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.GlobalDictionaryPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.GlobalDictionaryPage _parent() { return _parent; }
        public void set_parent(AcBin.GlobalDictionaryPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class DisplayStringSlotSlice extends KaitaiStruct.ReadWrite {
        public DisplayStringSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public DisplayStringSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public DisplayStringSlotSlice(KaitaiStream _io, AcBin.GlobalDisplayStringPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public DisplayStringSlotSlice(KaitaiStream _io, AcBin.GlobalDisplayStringPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private GlobalDisplayStringRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public GlobalDisplayStringRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new GlobalDisplayStringRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(GlobalDisplayStringRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final DisplayStringSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.GlobalDisplayStringPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.GlobalDisplayStringPage _parent() { return _parent; }
        public void set_parent(AcBin.GlobalDisplayStringPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class FileHeader extends KaitaiStruct.ReadWrite {
        public static FileHeader fromFile(String fileName) throws IOException {
            return new FileHeader(new ByteBufferKaitaiStream(fileName));
        }
        public FileHeader() {
            this(null, null, null);
        }

        public FileHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FileHeader(KaitaiStream _io, AcBin _parent) {
            this(_io, _parent, null);
        }

        public FileHeader(KaitaiStream _io, AcBin _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.magic = this._io.readU4le();
            this.flags = this._io.readU2le();
            this.namesPerRecord = this._io.readU2le();
            this.packedCounts = this._io.readU4le();
            this.versionMajor = this._io.readU2le();
            this.versionMinor = this._io.readU2le();
            this.buildStamp = this._io.readU4le();
            this.fileSize = this._io.readU4le();
            this.reserved = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.magic);
            this._io.writeU2le(this.flags);
            this._io.writeU2le(this.namesPerRecord);
            this._io.writeU4le(this.packedCounts);
            this._io.writeU2le(this.versionMajor);
            this._io.writeU2le(this.versionMinor);
            this._io.writeU4le(this.buildStamp);
            this._io.writeU4le(this.fileSize);
            this._io.writeU4le(this.reserved);
        }

        public void _check() {
            _dirty = false;
        }
        private Long adminLevels;

        /**
         * Administrative levels above street (2=state+city on A4/A12/K8; 1=country on F11).
         */
        public Long adminLevels() {
            if (this.adminLevels != null)
                return this.adminLevels;
            this.adminLevels = ((Number) (((Number) (flags() >> 4 & 3)).longValue())).longValue();
            return this.adminLevels;
        }
        public void _invalidateAdminLevels() { this.adminLevels = null; }
        private Boolean filterExtraRecords;

        /**
         * Bit 7: filter out records carrying the optional u16 field.
         */
        public Boolean filterExtraRecords() {
            if (this.filterExtraRecords != null)
                return this.filterExtraRecords;
            this.filterExtraRecords = (flags() & 128) != 0;
            return this.filterExtraRecords;
        }
        public void _invalidateFilterExtraRecords() { this.filterExtraRecords = null; }
        private Boolean full32bitSectionOffsets;

        /**
         * Bit 8: if false, mask section offsets with 0x7fffffff.
         */
        public Boolean full32bitSectionOffsets() {
            if (this.full32bitSectionOffsets != null)
                return this.full32bitSectionOffsets;
            this.full32bitSectionOffsets = (flags() & 256) != 0;
            return this.full32bitSectionOffsets;
        }
        public void _invalidateFull32bitSectionOffsets() { this.full32bitSectionOffsets = null; }
        private Long sectionCount;
        public Long sectionCount() {
            if (this.sectionCount != null)
                return this.sectionCount;
            this.sectionCount = ((Number) (((Number) (packedCounts() & 255)).longValue())).longValue();
            return this.sectionCount;
        }
        public void _invalidateSectionCount() { this.sectionCount = null; }
        private Long totalRecords;
        public Long totalRecords() {
            if (this.totalRecords != null)
                return this.totalRecords;
            this.totalRecords = ((Number) (((Number) (packedCounts() >> 8 & 16777215)).longValue())).longValue();
            return this.totalRecords;
        }
        public void _invalidateTotalRecords() { this.totalRecords = null; }
        private Long unexplainedLowBits;
        public Long unexplainedLowBits() {
            if (this.unexplainedLowBits != null)
                return this.unexplainedLowBits;
            this.unexplainedLowBits = ((Number) (((Number) (flags() & 3)).longValue())).longValue();
            return this.unexplainedLowBits;
        }
        public void _invalidateUnexplainedLowBits() { this.unexplainedLowBits = null; }
        private Boolean wordPrefix;

        /**
         * Bit 6: word-prefix index (must match Services/AC/WordPrefix@num).
         */
        public Boolean wordPrefix() {
            if (this.wordPrefix != null)
                return this.wordPrefix;
            this.wordPrefix = (flags() & 64) != 0;
            return this.wordPrefix;
        }
        public void _invalidateWordPrefix() { this.wordPrefix = null; }
        private long magic;
        private int flags;
        private int namesPerRecord;
        private long packedCounts;
        private int versionMajor;
        private int versionMinor;
        private long buildStamp;
        private long fileSize;
        private long reserved;
        private AcBin _root;
        private AcBin _parent;

        /**
         * 0xabf7d712 (rejected by FUN_10570004 otherwise).
         */
        public long magic() { return magic; }
        public void setMagic(long _v) { _dirty = true; magic = _v; }

        /**
         * Bits 4..8 are read in NavMapPluginMyGlobal.dll (Early v1.26 reads only bits 4..5); bits 0..3 (0x3 on all 4 cards) and 9..15 (0) have no reader in either DLL.
         */
        public int flags() { return flags; }
        public void setFlags(int _v) { _dirty = true; flags = _v; }

        /**
         * Dataset profile/region selector (1=A4/A12, 3=F11, 8=K8; compared against 3/4/5 in NavMapPluginMyGlobal.dll).
         */
        public int namesPerRecord() { return namesPerRecord; }
        public void setNamesPerRecord(int _v) { _dirty = true; namesPerRecord = _v; }

        /**
         * Low byte = section_count (<255); upper 24 bits = total_records.
         */
        public long packedCounts() { return packedCounts; }
        public void setPackedCounts(long _v) { _dirty = true; packedCounts = _v; }

        /**
         * Must be 2.
         */
        public int versionMajor() { return versionMajor; }
        public void setVersionMajor(int _v) { _dirty = true; versionMajor = _v; }

        /**
         * Must be 11.
         */
        public int versionMinor() { return versionMinor; }
        public void setVersionMinor(int _v) { _dirty = true; versionMinor = _v; }

        /**
         * Build timestamp in Unix seconds.
         */
        public long buildStamp() { return buildStamp; }
        public void setBuildStamp(long _v) { _dirty = true; buildStamp = _v; }

        /**
         * Declared total file size in bytes.
         */
        public long fileSize() { return fileSize; }
        public void setFileSize(long _v) { _dirty = true; fileSize = _v; }
        public long reserved() { return reserved; }
        public void setReserved(long _v) { _dirty = true; reserved = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin _parent() { return _parent; }
        public void set_parent(AcBin _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 0 Group 6: tagged u16 slot offsets (bits 14..15 flags) + length-prefixed UTF-8 alias runs.
     */
    public static class GlobalDictionaryPage extends KaitaiStruct.ReadWrite {
        public static GlobalDictionaryPage fromFile(String fileName) throws IOException {
            return new GlobalDictionaryPage(new ByteBufferKaitaiStream(fileName));
        }
        public GlobalDictionaryPage() {
            this(null, null, null);
        }

        public GlobalDictionaryPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public GlobalDictionaryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public GlobalDictionaryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstOffsetRaw = this._io.readU2le();
            this.remainingOffsetsRaw = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingOffsetsRaw.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstOffsetRaw);
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
                this._io.writeU2le(this.remainingOffsetsRaw.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingOffsetsRaw.size() != recordCount())
                throw new ConsistencyError("remaining_offsets_raw", recordCount(), this.remainingOffsetsRaw.size());
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer firstOffset;
        public Integer firstOffset() {
            if (this.firstOffset != null)
                return this.firstOffset;
            this.firstOffset = ((Number) (((Number) (firstOffsetRaw() & 16383)).intValue())).intValue();
            return this.firstOffset;
        }
        public void _invalidateFirstOffset() { this.firstOffset = null; }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<DictionarySlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<DictionarySlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<DictionarySlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                DictionarySlotSlice _t_slots = new DictionarySlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<DictionarySlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstOffsetRaw;
        private List<Integer> remainingOffsetsRaw;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstOffsetRaw() { return firstOffsetRaw; }
        public void setFirstOffsetRaw(int _v) { _dirty = true; firstOffsetRaw = _v; }
        public List<Integer> remainingOffsetsRaw() { return remainingOffsetsRaw; }
        public void setRemainingOffsetsRaw(List<Integer> _v) { _dirty = true; remainingOffsetsRaw = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 0 Group 8: u16 slot offsets + (u1 language, UTF-8 text).
     */
    public static class GlobalDisplayStringPage extends KaitaiStruct.ReadWrite {
        public static GlobalDisplayStringPage fromFile(String fileName) throws IOException {
            return new GlobalDisplayStringPage(new ByteBufferKaitaiStream(fileName));
        }
        public GlobalDisplayStringPage() {
            this(null, null, null);
        }

        public GlobalDisplayStringPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public GlobalDisplayStringPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public GlobalDisplayStringPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<DisplayStringSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<DisplayStringSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<DisplayStringSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                DisplayStringSlotSlice _t_slots = new DisplayStringSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<DisplayStringSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class GlobalDisplayStringRecord extends KaitaiStruct.ReadWrite {
        public static GlobalDisplayStringRecord fromFile(String fileName) throws IOException {
            return new GlobalDisplayStringRecord(new ByteBufferKaitaiStream(fileName));
        }
        public GlobalDisplayStringRecord() {
            this(null, null, null);
        }

        public GlobalDisplayStringRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public GlobalDisplayStringRecord(KaitaiStream _io, AcBin.DisplayStringSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public GlobalDisplayStringRecord(KaitaiStream _io, AcBin.DisplayStringSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.language = this._io.readU1();
            this.text = new String(this._io.readBytesFull(), StandardCharsets.UTF_8);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.language);
            this._io.writeBytes((this.text).getBytes(Charset.forName("UTF-8")));
            if (!(this._io.isEof()))
                throw new ConsistencyError("text", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            _dirty = false;
        }
        private int language;
        private String text;
        private AcBin _root;
        private AcBin.DisplayStringSlotSlice _parent;
        public int language() { return language; }
        public void setLanguage(int _v) { _dirty = true; language = _v; }
        public String text() { return text; }
        public void setText(String _v) { _dirty = true; text = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.DisplayStringSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.DisplayStringSlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class GroupEntry extends KaitaiStruct.ReadWrite {
        public GroupEntry(int groupIdx) {
            this(null, null, null, groupIdx);
        }

        public GroupEntry(KaitaiStream _io, int groupIdx) {
            this(_io, null, null, groupIdx);
        }

        public GroupEntry(KaitaiStream _io, AcBin.SectionData _parent, int groupIdx) {
            this(_io, _parent, null, groupIdx);
        }

        public GroupEntry(KaitaiStream _io, AcBin.SectionData _parent, AcBin _root, int groupIdx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.groupIdx = groupIdx;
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
        private Boolean isEmpty;
        public Boolean isEmpty() {
            if (this.isEmpty != null)
                return this.isEmpty;
            this.isEmpty = (raw() & 4294934528L) == 0;
            return this.isEmpty;
        }
        public void _invalidateIsEmpty() { this.isEmpty = null; }
        private Long pageCountRaw;

        /**
         * 17-bit page count; wraps mod 131072 when a section exceeds 131071 pages (e.g. F11 sec 39 grp 23).
         */
        public Long pageCountRaw() {
            if (this.pageCountRaw != null)
                return this.pageCountRaw;
            this.pageCountRaw = ((Number) (((Number) (raw() >> 15 & 131071)).longValue())).longValue();
            return this.pageCountRaw;
        }
        public void _invalidatePageCountRaw() { this.pageCountRaw = null; }
        private Long startPage;
        public Long startPage() {
            if (this.startPage != null)
                return this.startPage;
            this.startPage = ((Number) (((Number) (raw() & 32767)).longValue())).longValue();
            return this.startPage;
        }
        public void _invalidateStartPage() { this.startPage = null; }
        private long raw;
        private int groupIdx;
        private AcBin _root;
        private AcBin.SectionData _parent;
        public long raw() { return raw; }
        public void setRaw(long _v) { _dirty = true; raw = _v; }
        public int groupIdx() { return groupIdx; }
        public void setGroupIdx(int _v) { _dirty = true; groupIdx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.SectionData _parent() { return _parent; }
        public void set_parent(AcBin.SectionData _v) { _dirty = true; _parent = _v; }
    }
    public static class HighwayExitAnchor extends KaitaiStruct.ReadWrite {
        public static HighwayExitAnchor fromFile(String fileName) throws IOException {
            return new HighwayExitAnchor(new ByteBufferKaitaiStream(fileName));
        }
        public HighwayExitAnchor() {
            this(null, null, null);
        }

        public HighwayExitAnchor(KaitaiStream _io) {
            this(_io, null, null);
        }

        public HighwayExitAnchor(KaitaiStream _io, AcBin.RegionalHighwayExitRecord _parent) {
            this(_io, _parent, null);
        }

        public HighwayExitAnchor(KaitaiStream _io, AcBin.RegionalHighwayExitRecord _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.cityId = new U3Le(this._io, this, _root);
            this.cityId._read();
            this.direction = this._io.readU1();
            this.nameListId = this._io.readU4le();
            this.numberListId = this._io.readU4le();
            this.lonRaw = this._io.readS4le();
            this.latRaw = this._io.readS4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.cityId._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.cityId._write_Seq(this._io);
            this._io.writeU1(this.direction);
            this._io.writeU4le(this.nameListId);
            this._io.writeU4le(this.numberListId);
            this._io.writeS4le(this.lonRaw);
            this._io.writeS4le(this.latRaw);
        }

        public void _check() {
            if (!Objects.equals(this.cityId._root(), _root()))
                throw new ConsistencyError("city_id", _root(), this.cityId._root());
            if (!Objects.equals(this.cityId._parent(), this))
                throw new ConsistencyError("city_id", this, this.cityId._parent());
            _dirty = false;
        }
        private U3Le cityId;
        private int direction;
        private long nameListId;
        private long numberListId;
        private int lonRaw;
        private int latRaw;
        private AcBin _root;
        private AcBin.RegionalHighwayExitRecord _parent;
        public U3Le cityId() { return cityId; }
        public void setCityId(U3Le _v) { _dirty = true; cityId = _v; }
        public int direction() { return direction; }
        public void setDirection(int _v) { _dirty = true; direction = _v; }
        public long nameListId() { return nameListId; }
        public void setNameListId(long _v) { _dirty = true; nameListId = _v; }
        public long numberListId() { return numberListId; }
        public void setNumberListId(long _v) { _dirty = true; numberListId = _v; }
        public int lonRaw() { return lonRaw; }
        public void setLonRaw(int _v) { _dirty = true; lonRaw = _v; }
        public int latRaw() { return latRaw; }
        public void setLatRaw(int _v) { _dirty = true; latRaw = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalHighwayExitRecord _parent() { return _parent; }
        public void set_parent(AcBin.RegionalHighwayExitRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class HighwayExitDelta extends KaitaiStruct.ReadWrite {
        public static HighwayExitDelta fromFile(String fileName) throws IOException {
            return new HighwayExitDelta(new ByteBufferKaitaiStream(fileName));
        }
        public HighwayExitDelta() {
            this(null, null, null);
        }

        public HighwayExitDelta(KaitaiStream _io) {
            this(_io, null, null);
        }

        public HighwayExitDelta(KaitaiStream _io, AcBin.RegionalHighwayExitRecord _parent) {
            this(_io, _parent, null);
        }

        public HighwayExitDelta(KaitaiStream _io, AcBin.RegionalHighwayExitRecord _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.flags = this._io.readU1();
            this.cityDelta = new V22Be(this._io, this, _root);
            this.cityDelta._read();
            this.nameListDelta = new V22Be(this._io, this, _root);
            this.nameListDelta._read();
            this.numberListDelta = new V22Be(this._io, this, _root);
            this.numberListDelta._read();
            this.lonDelta = new V22Be(this._io, this, _root);
            this.lonDelta._read();
            this.latDelta = new V22Be(this._io, this, _root);
            this.latDelta._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.cityDelta._fetchInstances();
            this.nameListDelta._fetchInstances();
            this.numberListDelta._fetchInstances();
            this.lonDelta._fetchInstances();
            this.latDelta._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.flags);
            this.cityDelta._write_Seq(this._io);
            this.nameListDelta._write_Seq(this._io);
            this.numberListDelta._write_Seq(this._io);
            this.lonDelta._write_Seq(this._io);
            this.latDelta._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.cityDelta._root(), _root()))
                throw new ConsistencyError("city_delta", _root(), this.cityDelta._root());
            if (!Objects.equals(this.cityDelta._parent(), this))
                throw new ConsistencyError("city_delta", this, this.cityDelta._parent());
            if (!Objects.equals(this.nameListDelta._root(), _root()))
                throw new ConsistencyError("name_list_delta", _root(), this.nameListDelta._root());
            if (!Objects.equals(this.nameListDelta._parent(), this))
                throw new ConsistencyError("name_list_delta", this, this.nameListDelta._parent());
            if (!Objects.equals(this.numberListDelta._root(), _root()))
                throw new ConsistencyError("number_list_delta", _root(), this.numberListDelta._root());
            if (!Objects.equals(this.numberListDelta._parent(), this))
                throw new ConsistencyError("number_list_delta", this, this.numberListDelta._parent());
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
        private Long direction;
        public Long direction() {
            if (this.direction != null)
                return this.direction;
            this.direction = ((Number) (((Number) (flags() & 1)).longValue())).longValue();
            return this.direction;
        }
        public void _invalidateDirection() { this.direction = null; }
        private Boolean negCity;
        public Boolean negCity() {
            if (this.negCity != null)
                return this.negCity;
            this.negCity = (flags() & 2) != 0;
            return this.negCity;
        }
        public void _invalidateNegCity() { this.negCity = null; }
        private Boolean negLat;
        public Boolean negLat() {
            if (this.negLat != null)
                return this.negLat;
            this.negLat = (flags() & 32) != 0;
            return this.negLat;
        }
        public void _invalidateNegLat() { this.negLat = null; }
        private Boolean negLon;
        public Boolean negLon() {
            if (this.negLon != null)
                return this.negLon;
            this.negLon = (flags() & 16) != 0;
            return this.negLon;
        }
        public void _invalidateNegLon() { this.negLon = null; }
        private Boolean negNameList;
        public Boolean negNameList() {
            if (this.negNameList != null)
                return this.negNameList;
            this.negNameList = (flags() & 4) != 0;
            return this.negNameList;
        }
        public void _invalidateNegNameList() { this.negNameList = null; }
        private Boolean negNumberList;
        public Boolean negNumberList() {
            if (this.negNumberList != null)
                return this.negNumberList;
            this.negNumberList = (flags() & 8) != 0;
            return this.negNumberList;
        }
        public void _invalidateNegNumberList() { this.negNumberList = null; }
        private int flags;
        private V22Be cityDelta;
        private V22Be nameListDelta;
        private V22Be numberListDelta;
        private V22Be lonDelta;
        private V22Be latDelta;
        private AcBin _root;
        private AcBin.RegionalHighwayExitRecord _parent;
        public int flags() { return flags; }
        public void setFlags(int _v) { _dirty = true; flags = _v; }
        public V22Be cityDelta() { return cityDelta; }
        public void setCityDelta(V22Be _v) { _dirty = true; cityDelta = _v; }
        public V22Be nameListDelta() { return nameListDelta; }
        public void setNameListDelta(V22Be _v) { _dirty = true; nameListDelta = _v; }
        public V22Be numberListDelta() { return numberListDelta; }
        public void setNumberListDelta(V22Be _v) { _dirty = true; numberListDelta = _v; }
        public V22Be lonDelta() { return lonDelta; }
        public void setLonDelta(V22Be _v) { _dirty = true; lonDelta = _v; }
        public V22Be latDelta() { return latDelta; }
        public void setLatDelta(V22Be _v) { _dirty = true; latDelta = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalHighwayExitRecord _parent() { return _parent; }
        public void set_parent(AcBin.RegionalHighwayExitRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class HighwayExitSlotSlice extends KaitaiStruct.ReadWrite {
        public HighwayExitSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public HighwayExitSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public HighwayExitSlotSlice(KaitaiStream _io, AcBin.RegionalHighwayExitPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public HighwayExitSlotSlice(KaitaiStream _io, AcBin.RegionalHighwayExitPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalHighwayExitRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalHighwayExitRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalHighwayExitRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalHighwayExitRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final HighwayExitSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalHighwayExitPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalHighwayExitPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalHighwayExitPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class HousePointEntry extends KaitaiStruct.ReadWrite {
        public static HousePointEntry fromFile(String fileName) throws IOException {
            return new HousePointEntry(new ByteBufferKaitaiStream(fileName));
        }
        public HousePointEntry() {
            this(null, null, null);
        }

        public HousePointEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public HousePointEntry(KaitaiStream _io, AcBin.RegionalHousePointRecord _parent) {
            this(_io, _parent, null);
        }

        public HousePointEntry(KaitaiStream _io, AcBin.RegionalHousePointRecord _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.houseNum = this._io.readU2le();
            this.unused = this._io.readU4le();
            this.coordX = this._io.readS4le();
            this.coordY = this._io.readS4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.houseNum);
            this._io.writeU4le(this.unused);
            this._io.writeS4le(this.coordX);
            this._io.writeS4le(this.coordY);
        }

        public void _check() {
            _dirty = false;
        }
        private int houseNum;
        private long unused;
        private int coordX;
        private int coordY;
        private AcBin _root;
        private AcBin.RegionalHousePointRecord _parent;
        public int houseNum() { return houseNum; }
        public void setHouseNum(int _v) { _dirty = true; houseNum = _v; }
        public long unused() { return unused; }
        public void setUnused(long _v) { _dirty = true; unused = _v; }
        public int coordX() { return coordX; }
        public void setCoordX(int _v) { _dirty = true; coordX = _v; }
        public int coordY() { return coordY; }
        public void setCoordY(int _v) { _dirty = true; coordY = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalHousePointRecord _parent() { return _parent; }
        public void set_parent(AcBin.RegionalHousePointRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class HousePointSlotSlice extends KaitaiStruct.ReadWrite {
        public HousePointSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public HousePointSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public HousePointSlotSlice(KaitaiStream _io, AcBin.RegionalHousePointPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public HousePointSlotSlice(KaitaiStream _io, AcBin.RegionalHousePointPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalHousePointRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalHousePointRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalHousePointRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalHousePointRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final HousePointSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalHousePointPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalHousePointPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalHousePointPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class IntersectionLink extends KaitaiStruct.ReadWrite {
        public static IntersectionLink fromFile(String fileName) throws IOException {
            return new IntersectionLink(new ByteBufferKaitaiStream(fileName));
        }
        public IntersectionLink() {
            this(null, null, null);
        }

        public IntersectionLink(KaitaiStream _io) {
            this(_io, null, null);
        }

        public IntersectionLink(KaitaiStream _io, AcBin.RegionalIntersectionRecord _parent) {
            this(_io, _parent, null);
        }

        public IntersectionLink(KaitaiStream _io, AcBin.RegionalIntersectionRecord _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.streetDelta = new V22Be(this._io, this, _root);
            this.streetDelta._read();
            this.pointId = new U3Le(this._io, this, _root);
            this.pointId._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.streetDelta._fetchInstances();
            this.pointId._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.streetDelta._write_Seq(this._io);
            this.pointId._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.streetDelta._root(), _root()))
                throw new ConsistencyError("street_delta", _root(), this.streetDelta._root());
            if (!Objects.equals(this.streetDelta._parent(), this))
                throw new ConsistencyError("street_delta", this, this.streetDelta._parent());
            if (!Objects.equals(this.pointId._root(), _root()))
                throw new ConsistencyError("point_id", _root(), this.pointId._root());
            if (!Objects.equals(this.pointId._parent(), this))
                throw new ConsistencyError("point_id", this, this.pointId._parent());
            _dirty = false;
        }
        private V22Be streetDelta;
        private U3Le pointId;
        private AcBin _root;
        private AcBin.RegionalIntersectionRecord _parent;
        public V22Be streetDelta() { return streetDelta; }
        public void setStreetDelta(V22Be _v) { _dirty = true; streetDelta = _v; }
        public U3Le pointId() { return pointId; }
        public void setPointId(U3Le _v) { _dirty = true; pointId = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalIntersectionRecord _parent() { return _parent; }
        public void set_parent(AcBin.RegionalIntersectionRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class IntersectionSlotSlice extends KaitaiStruct.ReadWrite {
        public IntersectionSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public IntersectionSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public IntersectionSlotSlice(KaitaiStream _io, AcBin.RegionalIntersectionPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public IntersectionSlotSlice(KaitaiStream _io, AcBin.RegionalIntersectionPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalIntersectionRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalIntersectionRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalIntersectionRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalIntersectionRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final IntersectionSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalIntersectionPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalIntersectionPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalIntersectionPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class MapRefRun extends KaitaiStruct.ReadWrite {
        public static MapRefRun fromFile(String fileName) throws IOException {
            return new MapRefRun(new ByteBufferKaitaiStream(fileName));
        }
        public MapRefRun() {
            this(null, null, null);
        }

        public MapRefRun(KaitaiStream _io) {
            this(_io, null, null);
        }

        public MapRefRun(KaitaiStream _io, AcBin.RegionalMapRefRecord _parent) {
            this(_io, _parent, null);
        }

        public MapRefRun(KaitaiStream _io, AcBin.RegionalMapRefRecord _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstWord = this._io.readU4le();
            this.secondCount = this._io.readU1();
            this.secondWords = new ArrayList<Long>();
            for (int i = 0; i < secondCount(); i++) {
                this.secondWords.add(this._io.readU4le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.secondWords.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.firstWord);
            this._io.writeU1(this.secondCount);
            for (int i = 0; i < this.secondWords.size(); i++) {
                this._io.writeU4le(this.secondWords.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.secondWords.size() != secondCount())
                throw new ConsistencyError("second_words", secondCount(), this.secondWords.size());
            for (int i = 0; i < this.secondWords.size(); i++) {
            }
            _dirty = false;
        }
        private long firstWord;
        private int secondCount;
        private List<Long> secondWords;
        private AcBin _root;
        private AcBin.RegionalMapRefRecord _parent;
        public long firstWord() { return firstWord; }
        public void setFirstWord(long _v) { _dirty = true; firstWord = _v; }
        public int secondCount() { return secondCount; }
        public void setSecondCount(int _v) { _dirty = true; secondCount = _v; }
        public List<Long> secondWords() { return secondWords; }
        public void setSecondWords(List<Long> _v) { _dirty = true; secondWords = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalMapRefRecord _parent() { return _parent; }
        public void set_parent(AcBin.RegionalMapRefRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class MapRefSlotSlice extends KaitaiStruct.ReadWrite {
        public MapRefSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public MapRefSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public MapRefSlotSlice(KaitaiStream _io, AcBin.RegionalMapRefPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public MapRefSlotSlice(KaitaiStream _io, AcBin.RegionalMapRefPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalMapRefRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalMapRefRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalMapRefRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalMapRefRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final MapRefSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalMapRefPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalMapRefPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalMapRefPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class NameStreetsSlotSlice extends KaitaiStruct.ReadWrite {
        public NameStreetsSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public NameStreetsSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public NameStreetsSlotSlice(KaitaiStream _io, AcBin.RegionalNameStreetsPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public NameStreetsSlotSlice(KaitaiStream _io, AcBin.RegionalNameStreetsPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalNameStreetsRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalNameStreetsRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalNameStreetsRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalNameStreetsRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final NameStreetsSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalNameStreetsPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalNameStreetsPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalNameStreetsPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class PageEnvelope extends KaitaiStruct.ReadWrite {
        public PageEnvelope(boolean isCompressed) {
            this(null, null, null, isCompressed);
        }

        public PageEnvelope(KaitaiStream _io, boolean isCompressed) {
            this(_io, null, null, isCompressed);
        }

        public PageEnvelope(KaitaiStream _io, AcBin.PageIndexEntry _parent, boolean isCompressed) {
            this(_io, _parent, null, isCompressed);
        }

        public PageEnvelope(KaitaiStream _io, AcBin.PageIndexEntry _parent, AcBin _root, boolean isCompressed) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.isCompressed = isCompressed;
        }
        public void _read() {
            if (isCompressed()) {
                this.decompressedSizeU3 = new U3Le(this._io, this, _root);
                this.decompressedSizeU3._read();
            }
            if (isCompressed()) {
                this._raw_zlibBody = this._io.readBytesFull();
                this.zlibBody = KaitaiStream.processZlib(this._raw_zlibBody);
            }
            if (!(isCompressed())) {
                this.rawBody = this._io.readBytesFull();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (isCompressed()) {
                this.decompressedSizeU3._fetchInstances();
            }
            if (isCompressed()) {
            }
            if (!(isCompressed())) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (isCompressed()) {
                this.decompressedSizeU3._write_Seq(this._io);
            }
            if (isCompressed()) {
                this._raw_zlibBody = KaitaiStream.unprocessZlib(this.zlibBody);
                this._io.writeBytes(this._raw_zlibBody);
                if (!(this._io.isEof()))
                    throw new ConsistencyError("zlib_body", 0, this._io.size() - this._io.pos());
            }
            if (!(isCompressed())) {
                this._io.writeBytes(this.rawBody);
                if (!(this._io.isEof()))
                    throw new ConsistencyError("raw_body", 0, this._io.size() - this._io.pos());
            }
        }

        public void _check() {
            if (isCompressed()) {
                if (!Objects.equals(this.decompressedSizeU3._root(), _root()))
                    throw new ConsistencyError("decompressed_size_u3", _root(), this.decompressedSizeU3._root());
                if (!Objects.equals(this.decompressedSizeU3._parent(), this))
                    throw new ConsistencyError("decompressed_size_u3", this, this.decompressedSizeU3._parent());
            }
            if (isCompressed()) {
            }
            if (!(isCompressed())) {
            }
            _dirty = false;
        }
        private Long expectedSize;
        public Long expectedSize() {
            if (this.expectedSize != null)
                return this.expectedSize;
            this.expectedSize = ((Number) (((Number) ((isCompressed() ? ((Number) (decompressedSizeU3().value())).longValue() : ((Number) (_io().size())).longValue()))).longValue())).longValue();
            return this.expectedSize;
        }
        public void _invalidateExpectedSize() { this.expectedSize = null; }
        private byte[] payload;
        public byte[] payload() {
            if (this.payload != null)
                return this.payload;
            this.payload = (isCompressed() ? zlibBody() : rawBody());
            return this.payload;
        }
        public void _invalidatePayload() { this.payload = null; }
        private U3Le decompressedSizeU3;
        private byte[] zlibBody;
        private byte[] rawBody;
        private boolean isCompressed;
        private AcBin _root;
        private AcBin.PageIndexEntry _parent;
        private byte[] _raw_zlibBody;
        public U3Le decompressedSizeU3() { return decompressedSizeU3; }
        public void setDecompressedSizeU3(U3Le _v) { _dirty = true; decompressedSizeU3 = _v; }
        public byte[] zlibBody() { return zlibBody; }
        public void setZlibBody(byte[] _v) { _dirty = true; zlibBody = _v; }
        public byte[] rawBody() { return rawBody; }
        public void setRawBody(byte[] _v) { _dirty = true; rawBody = _v; }
        public boolean isCompressed() { return isCompressed; }
        public void setIsCompressed(boolean _v) { _dirty = true; isCompressed = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.PageIndexEntry _parent() { return _parent; }
        public void set_parent(AcBin.PageIndexEntry _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_zlibBody() { return _raw_zlibBody; }
        public void set_raw_ZlibBody(byte[] _v) { _dirty = true; _raw_zlibBody = _v; }
    }
    public static class PageIndexEntry extends KaitaiStruct.ReadWrite {
        public PageIndexEntry(long secBase, int pageIdx) {
            this(null, null, null, secBase, pageIdx);
        }

        public PageIndexEntry(KaitaiStream _io, long secBase, int pageIdx) {
            this(_io, null, null, secBase, pageIdx);
        }

        public PageIndexEntry(KaitaiStream _io, AcBin.SectionData _parent, long secBase, int pageIdx) {
            this(_io, _parent, null, secBase, pageIdx);
        }

        public PageIndexEntry(KaitaiStream _io, AcBin.SectionData _parent, AcBin _root, long secBase, int pageIdx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.secBase = secBase;
            this.pageIdx = pageIdx;
        }
        public void _read() {
            this.encodedOffset = this._io.readU4le();
            this.logicalBound = this._io.readU4le();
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
            this._io.writeU4le(this.encodedOffset);
            this._io.writeU4le(this.logicalBound);
        }

        public void _check() {
            if (_enabledPage) {
                if (!Objects.equals(this.page._root(), _root()))
                    throw new ConsistencyError("page", _root(), this.page._root());
                if (!Objects.equals(this.page._parent(), this))
                    throw new ConsistencyError("page", this, this.page._parent());
                if (this.page.isCompressed() != isCompressed())
                    throw new ConsistencyError("page", isCompressed(), this.page.isCompressed());
            }
            _dirty = false;
        }
        private Integer absOffset;
        public Integer absOffset() {
            if (this.absOffset != null)
                return this.absOffset;
            this.absOffset = ((Number) (secBase() + ((Number) (relOffset())).longValue())).intValue();
            return this.absOffset;
        }
        public void _invalidateAbsOffset() { this.absOffset = null; }
        private Boolean isCompressed;
        public Boolean isCompressed() {
            if (this.isCompressed != null)
                return this.isCompressed;
            this.isCompressed = (encodedOffset() & 2147483648L) != 0;
            return this.isCompressed;
        }
        public void _invalidateIsCompressed() { this.isCompressed = null; }
        private Long nextRelOffset;
        public Long nextRelOffset() {
            if (this.nextRelOffset != null)
                return this.nextRelOffset;
            this.nextRelOffset = ((Number) (((Number) ((((Number) (pageIdx())).longValue() + 1 < _parent().declaredPageCount() ? ((Number) (_parent().pageIndex().get(((Number) (pageIdx() + 1)).intValue()).relOffset())).longValue() : ((Number) (_parent().terminalEntry().sectionByteSize())).longValue()))).longValue())).longValue();
            return this.nextRelOffset;
        }
        public void _invalidateNextRelOffset() { this.nextRelOffset = null; }
        private PageEnvelope page;
        private boolean _shouldWritePage = false;
        private boolean _enabledPage = true;
        public PageEnvelope page() {
            if (_shouldWritePage)
                _writePage();
            if (this.page != null)
                return this.page;
            if (!_enabledPage)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(absOffset());
            this._raw_page = io.readBytes(storedSize());
            KaitaiStream _io__raw_page = new ByteBufferKaitaiStream(this._raw_page);
            this.page = new PageEnvelope(_io__raw_page, this, _root, isCompressed());
            this.page._read();
            io.seek(_pos);
            return this.page;
        }
        public void setPage(PageEnvelope _v) { _dirty = true; page = _v; }
        public void setPage_Enabled(boolean _v) { _dirty = true; _enabledPage = _v; }

        private void _writePage() {
            _shouldWritePage = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(absOffset());
            final KaitaiStream _io__raw_page = new ByteBufferKaitaiStream(storedSize());
            io.addChildStream(_io__raw_page);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (storedSize()));
                final PageIndexEntry _this = this;
                _io__raw_page.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_page = _io__raw_page.toByteArray();
                        if (_this._raw_page.length != storedSize())
                            throw new ConsistencyError("raw(page)", storedSize(), _this._raw_page.length);
                        parent.writeBytes(_this._raw_page);
                    }
                });
            }
            this.page._write_Seq(_io__raw_page);
            io.seek(_pos);
        }
        private Long relOffset;
        public Long relOffset() {
            if (this.relOffset != null)
                return this.relOffset;
            this.relOffset = ((Number) (((Number) (encodedOffset() & 2147483647)).longValue())).longValue();
            return this.relOffset;
        }
        public void _invalidateRelOffset() { this.relOffset = null; }
        private Long storedSize;
        public Long storedSize() {
            if (this.storedSize != null)
                return this.storedSize;
            this.storedSize = ((Number) (((Number) (((Number) (nextRelOffset())).longValue() - ((Number) (relOffset())).longValue())).longValue())).longValue();
            return this.storedSize;
        }
        public void _invalidateStoredSize() { this.storedSize = null; }
        private long encodedOffset;
        private long logicalBound;
        private long secBase;
        private int pageIdx;
        private AcBin _root;
        private AcBin.SectionData _parent;
        private byte[] _raw_page;
        public long encodedOffset() { return encodedOffset; }
        public void setEncodedOffset(long _v) { _dirty = true; encodedOffset = _v; }

        /**
         * Cumulative logical ID bound (FUN_1056eb98) or 0 in direct trie groups.
         */
        public long logicalBound() { return logicalBound; }
        public void setLogicalBound(long _v) { _dirty = true; logicalBound = _v; }
        public long secBase() { return secBase; }
        public void setSecBase(long _v) { _dirty = true; secBase = _v; }
        public int pageIdx() { return pageIdx; }
        public void setPageIdx(int _v) { _dirty = true; pageIdx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.SectionData _parent() { return _parent; }
        public void set_parent(AcBin.SectionData _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_page() { return _raw_page; }
        public void set_raw_Page(byte[] _v) { _dirty = true; _raw_page = _v; }
    }

    /**
     * Section >= 1 Group 22 (city+postal paired trie directory); shares packed field layout with Group 18..21 admin_directory_page.
     */
    public static class PairedDirectoryPage extends KaitaiStruct.ReadWrite {
        public static PairedDirectoryPage fromFile(String fileName) throws IOException {
            return new PairedDirectoryPage(new ByteBufferKaitaiStream(fileName));
        }
        public PairedDirectoryPage() {
            this(null, null, null);
        }

        public PairedDirectoryPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PairedDirectoryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public PairedDirectoryPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rows = new ArrayList<PairedDirectoryRow>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    PairedDirectoryRow _t_rows = new PairedDirectoryRow(this._io, this, _root);
                    try {
                        _t_rows._read();
                    } finally {
                        this.rows.add(_t_rows);
                    }
                    i++;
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
                if (this._io.isEof())
                    throw new ConsistencyError("rows", 0, this._io.size() - this._io.pos());
                this.rows.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("rows", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.rows.size(); i++) {
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("rows", _root(), this.rows.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("rows", this, this.rows.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<PairedDirectoryRow> rows;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<PairedDirectoryRow> rows() { return rows; }
        public void setRows(List<PairedDirectoryRow> _v) { _dirty = true; rows = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class PairedDirectoryRow extends KaitaiStruct.ReadWrite {
        public static PairedDirectoryRow fromFile(String fileName) throws IOException {
            return new PairedDirectoryRow(new ByteBufferKaitaiStream(fileName));
        }
        public PairedDirectoryRow() {
            this(null, null, null);
        }

        public PairedDirectoryRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PairedDirectoryRow(KaitaiStream _io, AcBin.PairedDirectoryPage _parent) {
            this(_io, _parent, null);
        }

        public PairedDirectoryRow(KaitaiStream _io, AcBin.PairedDirectoryPage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.scopeA = this._io.readS4le();
            this.scopeB = this._io.readS4le();
            this.packed = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeS4le(this.scopeA);
            this._io.writeS4le(this.scopeB);
            this._io.writeU4le(this.packed);
        }

        public void _check() {
            _dirty = false;
        }
        private Long kind;
        public Long kind() {
            if (this.kind != null)
                return this.kind;
            this.kind = ((Number) (((Number) (packed() & 127)).longValue())).longValue();
            return this.kind;
        }
        public void _invalidateKind() { this.kind = null; }
        private Long language;
        public Long language() {
            if (this.language != null)
                return this.language;
            this.language = ((Number) (((Number) (packed() >> 7 & 255)).longValue())).longValue();
            return this.language;
        }
        public void _invalidateLanguage() { this.language = null; }
        private Long relativePage;
        public Long relativePage() {
            if (this.relativePage != null)
                return this.relativePage;
            this.relativePage = ((Number) (((Number) (packed() >> 15 & 131071)).longValue())).longValue();
            return this.relativePage;
        }
        public void _invalidateRelativePage() { this.relativePage = null; }
        private int scopeA;
        private int scopeB;
        private long packed;
        private AcBin _root;
        private AcBin.PairedDirectoryPage _parent;
        public int scopeA() { return scopeA; }
        public void setScopeA(int _v) { _dirty = true; scopeA = _v; }
        public int scopeB() { return scopeB; }
        public void setScopeB(int _v) { _dirty = true; scopeB = _v; }
        public long packed() { return packed; }
        public void setPacked(long _v) { _dirty = true; packed = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.PairedDirectoryPage _parent() { return _parent; }
        public void set_parent(AcBin.PairedDirectoryPage _v) { _dirty = true; _parent = _v; }
    }
    public static class PascalUtf8String extends KaitaiStruct.ReadWrite {
        public static PascalUtf8String fromFile(String fileName) throws IOException {
            return new PascalUtf8String(new ByteBufferKaitaiStream(fileName));
        }
        public PascalUtf8String() {
            this(null, null, null);
        }

        public PascalUtf8String(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PascalUtf8String(KaitaiStream _io, AcBin.DictionaryRecord _parent) {
            this(_io, _parent, null);
        }

        public PascalUtf8String(KaitaiStream _io, AcBin.DictionaryRecord _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.len = this._io.readU1();
            this.text = new String(this._io.readBytes(len()), StandardCharsets.UTF_8);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.len);
            this._io.writeBytes((this.text).getBytes(Charset.forName("UTF-8")));
        }

        public void _check() {
            if ((this.text).getBytes(Charset.forName("UTF-8")).length != len())
                throw new ConsistencyError("text", len(), (this.text).getBytes(Charset.forName("UTF-8")).length);
            _dirty = false;
        }
        private int len;
        private String text;
        private AcBin _root;
        private AcBin.DictionaryRecord _parent;
        public int len() { return len; }
        public void setLen(int _v) { _dirty = true; len = _v; }
        public String text() { return text; }
        public void setText(String _v) { _dirty = true; text = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.DictionaryRecord _parent() { return _parent; }
        public void set_parent(AcBin.DictionaryRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class PhonemeEntry extends KaitaiStruct.ReadWrite {
        public static PhonemeEntry fromFile(String fileName) throws IOException {
            return new PhonemeEntry(new ByteBufferKaitaiStream(fileName));
        }
        public PhonemeEntry() {
            this(null, null, null);
        }

        public PhonemeEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PhonemeEntry(KaitaiStream _io, AcBin.RegionalPhonemeRecord _parent) {
            this(_io, _parent, null);
        }

        public PhonemeEntry(KaitaiStream _io, AcBin.RegionalPhonemeRecord _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.languageCode = new String(this._io.readBytes(3), StandardCharsets.US_ASCII);
            this.phonemeLen = this._io.readU1();
            this.phonemeBytes = this._io.readBytes(phonemeLen());
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes((this.languageCode).getBytes(Charset.forName("ASCII")));
            this._io.writeU1(this.phonemeLen);
            this._io.writeBytes(this.phonemeBytes);
        }

        public void _check() {
            if ((this.languageCode).getBytes(Charset.forName("ASCII")).length != 3)
                throw new ConsistencyError("language_code", 3, (this.languageCode).getBytes(Charset.forName("ASCII")).length);
            if (this.phonemeBytes.length != phonemeLen())
                throw new ConsistencyError("phoneme_bytes", phonemeLen(), this.phonemeBytes.length);
            _dirty = false;
        }
        private String languageCode;
        private int phonemeLen;
        private byte[] phonemeBytes;
        private AcBin _root;
        private AcBin.RegionalPhonemeRecord _parent;
        public String languageCode() { return languageCode; }
        public void setLanguageCode(String _v) { _dirty = true; languageCode = _v; }
        public int phonemeLen() { return phonemeLen; }
        public void setPhonemeLen(int _v) { _dirty = true; phonemeLen = _v; }
        public byte[] phonemeBytes() { return phonemeBytes; }
        public void setPhonemeBytes(byte[] _v) { _dirty = true; phonemeBytes = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalPhonemeRecord _parent() { return _parent; }
        public void set_parent(AcBin.RegionalPhonemeRecord _v) { _dirty = true; _parent = _v; }
    }
    public static class PhonemeSlotSlice extends KaitaiStruct.ReadWrite {
        public PhonemeSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public PhonemeSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public PhonemeSlotSlice(KaitaiStream _io, AcBin.RegionalPhonemePage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public PhonemeSlotSlice(KaitaiStream _io, AcBin.RegionalPhonemePage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalPhonemeRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalPhonemeRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalPhonemeRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalPhonemeRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final PhonemeSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalPhonemePage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalPhonemePage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalPhonemePage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class PostalSlotSlice extends KaitaiStruct.ReadWrite {
        public PostalSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public PostalSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public PostalSlotSlice(KaitaiStream _io, AcBin.RegionalPostalPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public PostalSlotSlice(KaitaiStream _io, AcBin.RegionalPostalPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalPostalRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalPostalRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalPostalRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalPostalRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final PostalSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalPostalPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalPostalPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalPostalPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }

    /**
     * Section >= 1 Group 16: runs of (lon_base, lat_base, point_count) with 24-bit packed 12/12-bit coordinate deltas (* 2 ticks).
     */
    public static class RegionalCoordinatePage extends KaitaiStruct.ReadWrite {
        public static RegionalCoordinatePage fromFile(String fileName) throws IOException {
            return new RegionalCoordinatePage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalCoordinatePage() {
            this(null, null, null);
        }

        public RegionalCoordinatePage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalCoordinatePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalCoordinatePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.runs = new ArrayList<CoordinateRun>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    CoordinateRun _t_runs = new CoordinateRun(this._io, this, _root);
                    try {
                        _t_runs._read();
                    } finally {
                        this.runs.add(_t_runs);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.runs.size(); i++) {
                this.runs.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.runs.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("runs", 0, this._io.size() - this._io.pos());
                this.runs.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("runs", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.runs.size(); i++) {
                if (!Objects.equals(this.runs.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("runs", _root(), this.runs.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.runs.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("runs", this, this.runs.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<CoordinateRun> runs;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<CoordinateRun> runs() { return runs; }
        public void setRuns(List<CoordinateRun> _v) { _dirty = true; runs = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 4: u16 slot offsets + optional highway exit lists indexed by (group1_idx << 1) | dir.
     */
    public static class RegionalHighwayExitPage extends KaitaiStruct.ReadWrite {
        public static RegionalHighwayExitPage fromFile(String fileName) throws IOException {
            return new RegionalHighwayExitPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalHighwayExitPage() {
            this(null, null, null);
        }

        public RegionalHighwayExitPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalHighwayExitPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalHighwayExitPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<HighwayExitSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<HighwayExitSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<HighwayExitSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                HighwayExitSlotSlice _t_slots = new HighwayExitSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<HighwayExitSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalHighwayExitRecord extends KaitaiStruct.ReadWrite {
        public static RegionalHighwayExitRecord fromFile(String fileName) throws IOException {
            return new RegionalHighwayExitRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalHighwayExitRecord() {
            this(null, null, null);
        }

        public RegionalHighwayExitRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalHighwayExitRecord(KaitaiStream _io, AcBin.HighwayExitSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalHighwayExitRecord(KaitaiStream _io, AcBin.HighwayExitSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            if (_io().size() > 0) {
                this.anchor = new HighwayExitAnchor(this._io, this, _root);
                this.anchor._read();
            }
            if (_io().size() > 0) {
                this.deltas = new ArrayList<HighwayExitDelta>();
                {
                    int i = 0;
                    while (!this._io.isEof()) {
                        HighwayExitDelta _t_deltas = new HighwayExitDelta(this._io, this, _root);
                        try {
                            _t_deltas._read();
                        } finally {
                            this.deltas.add(_t_deltas);
                        }
                        i++;
                    }
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (_io().size() > 0) {
                this.anchor._fetchInstances();
            }
            if (_io().size() > 0) {
                for (int i = 0; i < this.deltas.size(); i++) {
                    this.deltas.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (_io().size() > 0) {
                if (!Objects.equals(this.anchor._root(), _root()))
                    throw new ConsistencyError("anchor", _root(), this.anchor._root());
                if (!Objects.equals(this.anchor._parent(), this))
                    throw new ConsistencyError("anchor", this, this.anchor._parent());
                this.anchor._write_Seq(this._io);
            }
            if (_io().size() > 0) {
                for (int i = 0; i < this.deltas.size(); i++) {
                    if (this._io.isEof())
                        throw new ConsistencyError("deltas", 0, this._io.size() - this._io.pos());
                    if (!Objects.equals(this.deltas.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("deltas", _root(), this.deltas.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.deltas.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("deltas", this, this.deltas.get(((Number) (i)).intValue())._parent());
                    this.deltas.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
                if (!(this._io.isEof()))
                    throw new ConsistencyError("deltas", 0, this._io.size() - this._io.pos());
            }
        }

        public void _check() {
            _dirty = false;
        }
        private HighwayExitAnchor anchor;
        private List<HighwayExitDelta> deltas;
        private AcBin _root;
        private AcBin.HighwayExitSlotSlice _parent;
        public HighwayExitAnchor anchor() { return anchor; }
        public void setAnchor(HighwayExitAnchor _v) { _dirty = true; anchor = _v; }
        public List<HighwayExitDelta> deltas() { return deltas; }
        public void setDeltas(List<HighwayExitDelta> _v) { _dirty = true; deltas = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.HighwayExitSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.HighwayExitSlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 1: flat u4 array of regional Group 11 name_list_id values for major roads/highways.
     */
    public static class RegionalHighwayIndexPage extends KaitaiStruct.ReadWrite {
        public static RegionalHighwayIndexPage fromFile(String fileName) throws IOException {
            return new RegionalHighwayIndexPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalHighwayIndexPage() {
            this(null, null, null);
        }

        public RegionalHighwayIndexPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalHighwayIndexPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalHighwayIndexPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nameListIds = new ArrayList<Long>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    this.nameListIds.add(this._io.readU4le());
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.nameListIds.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.nameListIds.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("name_list_ids", 0, this._io.size() - this._io.pos());
                this._io.writeU4le(this.nameListIds.get(((Number) (i)).intValue()));
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("name_list_ids", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.nameListIds.size(); i++) {
            }
            _dirty = false;
        }
        private List<Long> nameListIds;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<Long> nameListIds() { return nameListIds; }
        public void setNameListIds(List<Long> _v) { _dirty = true; nameListIds = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 13 (empty on all 4 golden cards): u16 slot offsets indexed by
     * Regional Group 0 house_list_id (when street flags & 0x02 != 0).
     * NavMapPluginMyGlobal.dll FUN_10571af4 (called at 0x1057e5a0 only when
     * names_per_record == 4) reads 14-byte records (u2 house_num, 4 skipped bytes,
     * s4 coord_x, s4 coord_y) and matches exact or closest same-parity house_num.
     * NavMapPluginMyEarly.dll 0x1009e88c (also gated on names_per_record == 4) uses
     * u2 start_raw (bit 15 enables u1 range_delta), 4 skipped bytes, s4 coord_x, s4 coord_y.
     */
    public static class RegionalHousePointPage extends KaitaiStruct.ReadWrite {
        public static RegionalHousePointPage fromFile(String fileName) throws IOException {
            return new RegionalHousePointPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalHousePointPage() {
            this(null, null, null);
        }

        public RegionalHousePointPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalHousePointPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalHousePointPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<HousePointSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<HousePointSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<HousePointSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                HousePointSlotSlice _t_slots = new HousePointSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<HousePointSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalHousePointRecord extends KaitaiStruct.ReadWrite {
        public static RegionalHousePointRecord fromFile(String fileName) throws IOException {
            return new RegionalHousePointRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalHousePointRecord() {
            this(null, null, null);
        }

        public RegionalHousePointRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalHousePointRecord(KaitaiStream _io, AcBin.HousePointSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalHousePointRecord(KaitaiStream _io, AcBin.HousePointSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entries = new ArrayList<HousePointEntry>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    HousePointEntry _t_entries = new HousePointEntry(this._io, this, _root);
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                    i++;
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
                if (this._io.isEof())
                    throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<HousePointEntry> entries;
        private AcBin _root;
        private AcBin.HousePointSlotSlice _parent;
        public List<HousePointEntry> entries() { return entries; }
        public void setEntries(List<HousePointEntry> _v) { _dirty = true; entries = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.HousePointSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.HousePointSlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 3: u16 slot offsets + (v22_be street_delta, u3_le point_id) links.
     */
    public static class RegionalIntersectionPage extends KaitaiStruct.ReadWrite {
        public static RegionalIntersectionPage fromFile(String fileName) throws IOException {
            return new RegionalIntersectionPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalIntersectionPage() {
            this(null, null, null);
        }

        public RegionalIntersectionPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalIntersectionPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalIntersectionPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<IntersectionSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<IntersectionSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<IntersectionSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                IntersectionSlotSlice _t_slots = new IntersectionSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<IntersectionSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalIntersectionRecord extends KaitaiStruct.ReadWrite {
        public static RegionalIntersectionRecord fromFile(String fileName) throws IOException {
            return new RegionalIntersectionRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalIntersectionRecord() {
            this(null, null, null);
        }

        public RegionalIntersectionRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalIntersectionRecord(KaitaiStream _io, AcBin.IntersectionSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalIntersectionRecord(KaitaiStream _io, AcBin.IntersectionSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.links = new ArrayList<IntersectionLink>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    IntersectionLink _t_links = new IntersectionLink(this._io, this, _root);
                    try {
                        _t_links._read();
                    } finally {
                        this.links.add(_t_links);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.links.size(); i++) {
                this.links.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.links.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("links", 0, this._io.size() - this._io.pos());
                this.links.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("links", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.links.size(); i++) {
                if (!Objects.equals(this.links.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("links", _root(), this.links.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.links.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("links", this, this.links.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<IntersectionLink> links;
        private AcBin _root;
        private AcBin.IntersectionSlotSlice _parent;
        public List<IntersectionLink> links() { return links; }
        public void setLinks(List<IntersectionLink> _v) { _dirty = true; links = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.IntersectionSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.IntersectionSlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 2: u16 slot offsets + map-reader key runs.
     * FUN_10570168 + 0x1058ca4c emit (first_word, second_word) pairs unpacked by
     * 0x1039ff18 into lmore_data keys: rec_idx = first_word >> 8, family =
     * first_word & 0xf, selector = second_word & 0x3ff, ordinal = (second_word >> 10) & 0x3ff,
     * dir = (second_word >> 20) & 1, cat_idx = (second_word >> 21) & 0x7ff.
     * 0x10593b00 queries 0x103a53a4 (%LS/%LE/%RS/%RE) and 0x103973ec geometry.
     */
    public static class RegionalMapRefPage extends KaitaiStruct.ReadWrite {
        public static RegionalMapRefPage fromFile(String fileName) throws IOException {
            return new RegionalMapRefPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalMapRefPage() {
            this(null, null, null);
        }

        public RegionalMapRefPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalMapRefPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalMapRefPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<MapRefSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<MapRefSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<MapRefSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                MapRefSlotSlice _t_slots = new MapRefSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<MapRefSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalMapRefRecord extends KaitaiStruct.ReadWrite {
        public static RegionalMapRefRecord fromFile(String fileName) throws IOException {
            return new RegionalMapRefRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalMapRefRecord() {
            this(null, null, null);
        }

        public RegionalMapRefRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalMapRefRecord(KaitaiStream _io, AcBin.MapRefSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalMapRefRecord(KaitaiStream _io, AcBin.MapRefSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.runs = new ArrayList<MapRefRun>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    MapRefRun _t_runs = new MapRefRun(this._io, this, _root);
                    try {
                        _t_runs._read();
                    } finally {
                        this.runs.add(_t_runs);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.runs.size(); i++) {
                this.runs.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.runs.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("runs", 0, this._io.size() - this._io.pos());
                this.runs.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("runs", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.runs.size(); i++) {
                if (!Objects.equals(this.runs.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("runs", _root(), this.runs.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.runs.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("runs", this, this.runs.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<MapRefRun> runs;
        private AcBin _root;
        private AcBin.MapRefSlotSlice _parent;
        public List<MapRefRun> runs() { return runs; }
        public void setRuns(List<MapRefRun> _v) { _dirty = true; runs = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.MapRefSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.MapRefSlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 12: tagged u16 name offsets (14-bit offset + bit 15 variant_family flag) + trailing token table.
     */
    public static class RegionalNamePage extends KaitaiStruct.ReadWrite {
        public static RegionalNamePage fromFile(String fileName) throws IOException {
            return new RegionalNamePage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalNamePage() {
            this(null, null, null);
        }

        public RegionalNamePage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalNamePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalNamePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstOffsetRaw = this._io.readU2le();
            this.remainingOffsetsRaw = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingOffsetsRaw.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            tokenTable();
            if (this.tokenTable != null) {
                this.tokenTable._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            _shouldWriteTokenTable = _enabledTokenTable;
            this._io.writeU2le(this.firstOffsetRaw);
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
                this._io.writeU2le(this.remainingOffsetsRaw.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingOffsetsRaw.size() != recordCount())
                throw new ConsistencyError("remaining_offsets_raw", recordCount(), this.remainingOffsetsRaw.size());
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            if (_enabledTokenTable) {
                if (!Objects.equals(this.tokenTable._root(), _root()))
                    throw new ConsistencyError("token_table", _root(), this.tokenTable._root());
                if (!Objects.equals(this.tokenTable._parent(), this))
                    throw new ConsistencyError("token_table", this, this.tokenTable._parent());
            }
            _dirty = false;
        }
        private Integer firstOffset;
        public Integer firstOffset() {
            if (this.firstOffset != null)
                return this.firstOffset;
            this.firstOffset = ((Number) (((Number) (firstOffsetRaw() & 16383)).intValue())).intValue();
            return this.firstOffset;
        }
        public void _invalidateFirstOffset() { this.firstOffset = null; }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<RegionalNameSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<RegionalNameSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<RegionalNameSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                RegionalNameSlotSlice _t_slots = new RegionalNameSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<RegionalNameSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private RegionalTokenTable tokenTable;
        private boolean _shouldWriteTokenTable = false;
        private boolean _enabledTokenTable = true;
        public RegionalTokenTable tokenTable() {
            if (_shouldWriteTokenTable)
                _writeTokenTable();
            if (this.tokenTable != null)
                return this.tokenTable;
            if (!_enabledTokenTable)
                return null;
            KaitaiStream io = _io();
            long _pos = io.pos();
            io.seek(tokenTableOffset());
            this._raw_tokenTable = io.readBytes(_io().size() - tokenTableOffset());
            KaitaiStream _io__raw_tokenTable = new ByteBufferKaitaiStream(this._raw_tokenTable);
            this.tokenTable = new RegionalTokenTable(_io__raw_tokenTable, this, _root);
            this.tokenTable._read();
            io.seek(_pos);
            return this.tokenTable;
        }
        public void setTokenTable(RegionalTokenTable _v) { _dirty = true; tokenTable = _v; }
        public void setTokenTable_Enabled(boolean _v) { _dirty = true; _enabledTokenTable = _v; }

        private void _writeTokenTable() {
            _shouldWriteTokenTable = false;
            KaitaiStream io = _io();
            long _pos = io.pos();
            io.seek(tokenTableOffset());
            final KaitaiStream _io__raw_tokenTable = new ByteBufferKaitaiStream(_io().size() - tokenTableOffset());
            io.addChildStream(_io__raw_tokenTable);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (_io().size() - tokenTableOffset()));
                final RegionalNamePage _this = this;
                _io__raw_tokenTable.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_tokenTable = _io__raw_tokenTable.toByteArray();
                        if (_this._raw_tokenTable.length != _io().size() - tokenTableOffset())
                            throw new ConsistencyError("raw(token_table)", _io().size() - tokenTableOffset(), _this._raw_tokenTable.length);
                        parent.writeBytes(_this._raw_tokenTable);
                    }
                });
            }
            this.tokenTable._write_Seq(_io__raw_tokenTable);
            io.seek(_pos);
        }
        private Long tokenTableOffset;
        public Long tokenTableOffset() {
            if (this.tokenTableOffset != null)
                return this.tokenTableOffset;
            this.tokenTableOffset = ((Number) (((Number) (remainingOffsetsRaw().get(((Number) (recordCount() - 1)).intValue()) & 16383)).longValue())).longValue();
            return this.tokenTableOffset;
        }
        public void _invalidateTokenTableOffset() { this.tokenTableOffset = null; }
        private int firstOffsetRaw;
        private List<Integer> remainingOffsetsRaw;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_tokenTable;
        public int firstOffsetRaw() { return firstOffsetRaw; }
        public void setFirstOffsetRaw(int _v) { _dirty = true; firstOffsetRaw = _v; }
        public List<Integer> remainingOffsetsRaw() { return remainingOffsetsRaw; }
        public void setRemainingOffsetsRaw(List<Integer> _v) { _dirty = true; remainingOffsetsRaw = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_tokenTable() { return _raw_tokenTable; }
        public void set_raw_TokenTable(byte[] _v) { _dirty = true; _raw_tokenTable = _v; }
    }
    public static class RegionalNameRecord extends KaitaiStruct.ReadWrite {
        public RegionalNameRecord(boolean hasVariantFamily) {
            this(null, null, null, hasVariantFamily);
        }

        public RegionalNameRecord(KaitaiStream _io, boolean hasVariantFamily) {
            this(_io, null, null, hasVariantFamily);
        }

        public RegionalNameRecord(KaitaiStream _io, AcBin.RegionalNameSlotSlice _parent, boolean hasVariantFamily) {
            this(_io, _parent, null, hasVariantFamily);
        }

        public RegionalNameRecord(KaitaiStream _io, AcBin.RegionalNameSlotSlice _parent, AcBin _root, boolean hasVariantFamily) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.hasVariantFamily = hasVariantFamily;
        }
        public void _read() {
            this.language = this._io.readU1();
            if (hasVariantFamily()) {
                this.variantFamily = new V22Be(this._io, this, _root);
                this.variantFamily._read();
            }
            this.tokenIds = new ArrayList<V15Be>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    V15Be _t_tokenIds = new V15Be(this._io, this, _root);
                    try {
                        _t_tokenIds._read();
                    } finally {
                        this.tokenIds.add(_t_tokenIds);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasVariantFamily()) {
                this.variantFamily._fetchInstances();
            }
            for (int i = 0; i < this.tokenIds.size(); i++) {
                this.tokenIds.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.language);
            if (hasVariantFamily()) {
                this.variantFamily._write_Seq(this._io);
            }
            for (int i = 0; i < this.tokenIds.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("token_ids", 0, this._io.size() - this._io.pos());
                this.tokenIds.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("token_ids", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (hasVariantFamily()) {
                if (!Objects.equals(this.variantFamily._root(), _root()))
                    throw new ConsistencyError("variant_family", _root(), this.variantFamily._root());
                if (!Objects.equals(this.variantFamily._parent(), this))
                    throw new ConsistencyError("variant_family", this, this.variantFamily._parent());
            }
            for (int i = 0; i < this.tokenIds.size(); i++) {
                if (!Objects.equals(this.tokenIds.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("token_ids", _root(), this.tokenIds.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.tokenIds.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("token_ids", this, this.tokenIds.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private int language;
        private V22Be variantFamily;
        private List<V15Be> tokenIds;
        private boolean hasVariantFamily;
        private AcBin _root;
        private AcBin.RegionalNameSlotSlice _parent;
        public int language() { return language; }
        public void setLanguage(int _v) { _dirty = true; language = _v; }
        public V22Be variantFamily() { return variantFamily; }
        public void setVariantFamily(V22Be _v) { _dirty = true; variantFamily = _v; }
        public List<V15Be> tokenIds() { return tokenIds; }
        public void setTokenIds(List<V15Be> _v) { _dirty = true; tokenIds = _v; }
        public boolean hasVariantFamily() { return hasVariantFamily; }
        public void setHasVariantFamily(boolean _v) { _dirty = true; hasVariantFamily = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalNameSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.RegionalNameSlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalNameSlotSlice extends KaitaiStruct.ReadWrite {
        public RegionalNameSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public RegionalNameSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public RegionalNameSlotSlice(KaitaiStream _io, AcBin.RegionalNamePage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public RegionalNameSlotSlice(KaitaiStream _io, AcBin.RegionalNamePage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
                if (this.record.hasVariantFamily() != hasVariantFamily())
                    throw new ConsistencyError("record", hasVariantFamily(), this.record.hasVariantFamily());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingOffsetsRaw().get(((Number) (idx())).intValue()) & 16383)).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private Boolean hasVariantFamily;
        public Boolean hasVariantFamily() {
            if (this.hasVariantFamily != null)
                return this.hasVariantFamily;
            this.hasVariantFamily = (rawStart() & 32768) != 0;
            return this.hasVariantFamily;
        }
        public void _invalidateHasVariantFamily() { this.hasVariantFamily = null; }
        private Long rawStart;
        public Long rawStart() {
            if (this.rawStart != null)
                return this.rawStart;
            this.rawStart = ((Number) ((idx() == 0 ? ((Number) (_parent().firstOffsetRaw())).longValue() : ((Number) (_parent().remainingOffsetsRaw().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.rawStart;
        }
        public void _invalidateRawStart() { this.rawStart = null; }
        private RegionalNameRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalNameRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalNameRecord(_io__raw_record, this, _root, hasVariantFamily());
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalNameRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final RegionalNameSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((Number) (rawStart() & 16383)).longValue())).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalNamePage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalNamePage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalNamePage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }

    /**
     * Section >= 1 Group 5: u16 slot offsets + (v15_be distinct_city_count, v22_be[] street_id_deltas).
     */
    public static class RegionalNameStreetsPage extends KaitaiStruct.ReadWrite {
        public static RegionalNameStreetsPage fromFile(String fileName) throws IOException {
            return new RegionalNameStreetsPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalNameStreetsPage() {
            this(null, null, null);
        }

        public RegionalNameStreetsPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalNameStreetsPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalNameStreetsPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<NameStreetsSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<NameStreetsSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<NameStreetsSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                NameStreetsSlotSlice _t_slots = new NameStreetsSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<NameStreetsSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalNameStreetsRecord extends KaitaiStruct.ReadWrite {
        public static RegionalNameStreetsRecord fromFile(String fileName) throws IOException {
            return new RegionalNameStreetsRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalNameStreetsRecord() {
            this(null, null, null);
        }

        public RegionalNameStreetsRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalNameStreetsRecord(KaitaiStream _io, AcBin.NameStreetsSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalNameStreetsRecord(KaitaiStream _io, AcBin.NameStreetsSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.distinctCityCount = new V15Be(this._io, this, _root);
            this.distinctCityCount._read();
            this.streetIdDeltas = new ArrayList<V22Be>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    V22Be _t_streetIdDeltas = new V22Be(this._io, this, _root);
                    try {
                        _t_streetIdDeltas._read();
                    } finally {
                        this.streetIdDeltas.add(_t_streetIdDeltas);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.distinctCityCount._fetchInstances();
            for (int i = 0; i < this.streetIdDeltas.size(); i++) {
                this.streetIdDeltas.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.distinctCityCount._write_Seq(this._io);
            for (int i = 0; i < this.streetIdDeltas.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("street_id_deltas", 0, this._io.size() - this._io.pos());
                this.streetIdDeltas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("street_id_deltas", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (!Objects.equals(this.distinctCityCount._root(), _root()))
                throw new ConsistencyError("distinct_city_count", _root(), this.distinctCityCount._root());
            if (!Objects.equals(this.distinctCityCount._parent(), this))
                throw new ConsistencyError("distinct_city_count", this, this.distinctCityCount._parent());
            for (int i = 0; i < this.streetIdDeltas.size(); i++) {
                if (!Objects.equals(this.streetIdDeltas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("street_id_deltas", _root(), this.streetIdDeltas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.streetIdDeltas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("street_id_deltas", this, this.streetIdDeltas.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private V15Be distinctCityCount;
        private List<V22Be> streetIdDeltas;
        private AcBin _root;
        private AcBin.NameStreetsSlotSlice _parent;
        public V15Be distinctCityCount() { return distinctCityCount; }
        public void setDistinctCityCount(V15Be _v) { _dirty = true; distinctCityCount = _v; }
        public List<V22Be> streetIdDeltas() { return streetIdDeltas; }
        public void setStreetIdDeltas(List<V22Be> _v) { _dirty = true; streetIdDeltas = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.NameStreetsSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.NameStreetsSlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 17: u16 slot offsets + (ASCII[3] language_code, u1 phoneme_len, phoneme_bytes) runs. Read in NavMapPluginMyGlobal.dll 0x10575ebc (called by 0x1057f37c -> 0x10569f90); absent from NavMapPluginMyEarly.dll.
     */
    public static class RegionalPhonemePage extends KaitaiStruct.ReadWrite {
        public static RegionalPhonemePage fromFile(String fileName) throws IOException {
            return new RegionalPhonemePage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalPhonemePage() {
            this(null, null, null);
        }

        public RegionalPhonemePage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalPhonemePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalPhonemePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<PhonemeSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<PhonemeSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<PhonemeSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                PhonemeSlotSlice _t_slots = new PhonemeSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<PhonemeSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalPhonemeRecord extends KaitaiStruct.ReadWrite {
        public static RegionalPhonemeRecord fromFile(String fileName) throws IOException {
            return new RegionalPhonemeRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalPhonemeRecord() {
            this(null, null, null);
        }

        public RegionalPhonemeRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalPhonemeRecord(KaitaiStream _io, AcBin.PhonemeSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalPhonemeRecord(KaitaiStream _io, AcBin.PhonemeSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entries = new ArrayList<PhonemeEntry>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    PhonemeEntry _t_entries = new PhonemeEntry(this._io, this, _root);
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                    i++;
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
                if (this._io.isEof())
                    throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<PhonemeEntry> entries;
        private AcBin _root;
        private AcBin.PhonemeSlotSlice _parent;
        public List<PhonemeEntry> entries() { return entries; }
        public void setEntries(List<PhonemeEntry> _v) { _dirty = true; entries = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.PhonemeSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.PhonemeSlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 7: u16 slot offsets + regional postal codes and city ID lists.
     */
    public static class RegionalPostalPage extends KaitaiStruct.ReadWrite {
        public static RegionalPostalPage fromFile(String fileName) throws IOException {
            return new RegionalPostalPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalPostalPage() {
            this(null, null, null);
        }

        public RegionalPostalPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalPostalPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalPostalPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<PostalSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<PostalSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<PostalSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                PostalSlotSlice _t_slots = new PostalSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<PostalSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalPostalRecord extends KaitaiStruct.ReadWrite {
        public static RegionalPostalRecord fromFile(String fileName) throws IOException {
            return new RegionalPostalRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalPostalRecord() {
            this(null, null, null);
        }

        public RegionalPostalRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalPostalRecord(KaitaiStream _io, AcBin.PostalSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalPostalRecord(KaitaiStream _io, AcBin.PostalSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.flagsAndLen = this._io.readU1();
            this.code = new String(this._io.readBytes(codeLen()), StandardCharsets.US_ASCII);
            this.cityIds = new ArrayList<V22Be>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    V22Be _t_cityIds = new V22Be(this._io, this, _root);
                    try {
                        _t_cityIds._read();
                    } finally {
                        this.cityIds.add(_t_cityIds);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.cityIds.size(); i++) {
                this.cityIds.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.flagsAndLen);
            this._io.writeBytes((this.code).getBytes(Charset.forName("ASCII")));
            for (int i = 0; i < this.cityIds.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("city_ids", 0, this._io.size() - this._io.pos());
                this.cityIds.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("city_ids", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if ((this.code).getBytes(Charset.forName("ASCII")).length != codeLen())
                throw new ConsistencyError("code", codeLen(), (this.code).getBytes(Charset.forName("ASCII")).length);
            for (int i = 0; i < this.cityIds.size(); i++) {
                if (!Objects.equals(this.cityIds.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("city_ids", _root(), this.cityIds.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.cityIds.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("city_ids", this, this.cityIds.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private Integer codeLen;
        public Integer codeLen() {
            if (this.codeLen != null)
                return this.codeLen;
            this.codeLen = ((Number) (((Number) (flagsAndLen() & 127)).intValue())).intValue();
            return this.codeLen;
        }
        public void _invalidateCodeLen() { this.codeLen = null; }
        private Boolean filteredCityChoice;
        public Boolean filteredCityChoice() {
            if (this.filteredCityChoice != null)
                return this.filteredCityChoice;
            this.filteredCityChoice = (flagsAndLen() & 128) != 0;
            return this.filteredCityChoice;
        }
        public void _invalidateFilteredCityChoice() { this.filteredCityChoice = null; }
        private int flagsAndLen;
        private String code;
        private List<V22Be> cityIds;
        private AcBin _root;
        private AcBin.PostalSlotSlice _parent;
        public int flagsAndLen() { return flagsAndLen; }
        public void setFlagsAndLen(int _v) { _dirty = true; flagsAndLen = _v; }
        public String code() { return code; }
        public void setCode(String _v) { _dirty = true; code = _v; }
        public List<V22Be> cityIds() { return cityIds; }
        public void setCityIds(List<V22Be> _v) { _dirty = true; cityIds = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.PostalSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.PostalSlotSlice _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Group 0: 12-byte prefix + u16 slot offsets + variable-length street records.
     */
    public static class RegionalStreetPage extends KaitaiStruct.ReadWrite {
        public static RegionalStreetPage fromFile(String fileName) throws IOException {
            return new RegionalStreetPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalStreetPage() {
            this(null, null, null);
        }

        public RegionalStreetPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalStreetPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalStreetPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.clusterBase = this._io.readU4le();
            this.nameListBase = this._io.readU4le();
            this.reservedZero = this._io.readU4le();
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU4le(this.clusterBase);
            this._io.writeU4le(this.nameListBase);
            this._io.writeU4le(this.reservedZero);
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<RegionalStreetSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<RegionalStreetSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<RegionalStreetSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                RegionalStreetSlotSlice _t_slots = new RegionalStreetSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<RegionalStreetSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private long clusterBase;
        private long nameListBase;
        private long reservedZero;
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public long clusterBase() { return clusterBase; }
        public void setClusterBase(long _v) { _dirty = true; clusterBase = _v; }
        public long nameListBase() { return nameListBase; }
        public void setNameListBase(long _v) { _dirty = true; nameListBase = _v; }
        public long reservedZero() { return reservedZero; }
        public void setReservedZero(long _v) { _dirty = true; reservedZero = _v; }
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section >= 1 Groups 14 (city->street->point) and 15 (postal->street->point): runs of (scope_id, high_name_bucket, entry_count).
     */
    public static class RegionalStreetPointPage extends KaitaiStruct.ReadWrite {
        public static RegionalStreetPointPage fromFile(String fileName) throws IOException {
            return new RegionalStreetPointPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalStreetPointPage() {
            this(null, null, null);
        }

        public RegionalStreetPointPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalStreetPointPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalStreetPointPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.runs = new ArrayList<StreetPointRun>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    StreetPointRun _t_runs = new StreetPointRun(this._io, this, _root);
                    try {
                        _t_runs._read();
                    } finally {
                        this.runs.add(_t_runs);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.runs.size(); i++) {
                this.runs.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.runs.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("runs", 0, this._io.size() - this._io.pos());
                this.runs.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("runs", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.runs.size(); i++) {
                if (!Objects.equals(this.runs.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("runs", _root(), this.runs.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.runs.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("runs", this, this.runs.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<StreetPointRun> runs;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<StreetPointRun> runs() { return runs; }
        public void setRuns(List<StreetPointRun> _v) { _dirty = true; runs = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalStreetRecord extends KaitaiStruct.ReadWrite {
        public static RegionalStreetRecord fromFile(String fileName) throws IOException {
            return new RegionalStreetRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalStreetRecord() {
            this(null, null, null);
        }

        public RegionalStreetRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalStreetRecord(KaitaiStream _io, AcBin.RegionalStreetSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalStreetRecord(KaitaiStream _io, AcBin.RegionalStreetSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.flags = this._io.readU1();
            if (!(hasWideCluster())) {
                this.clusterDeltaU1 = this._io.readU1();
            }
            if (hasWideCluster()) {
                this.clusterDeltaU2 = this._io.readU2le();
            }
            this.nameListDelta = new V22Be(this._io, this, _root);
            this.nameListDelta._read();
            if (hasHouseList()) {
                this.houseListId = this._io.readU2le();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (!(hasWideCluster())) {
            }
            if (hasWideCluster()) {
            }
            this.nameListDelta._fetchInstances();
            if (hasHouseList()) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.flags);
            if (!(hasWideCluster())) {
                this._io.writeU1(this.clusterDeltaU1);
            }
            if (hasWideCluster()) {
                this._io.writeU2le(this.clusterDeltaU2);
            }
            this.nameListDelta._write_Seq(this._io);
            if (hasHouseList()) {
                this._io.writeU2le(this.houseListId);
            }
        }

        public void _check() {
            if (!(hasWideCluster())) {
            }
            if (hasWideCluster()) {
            }
            if (!Objects.equals(this.nameListDelta._root(), _root()))
                throw new ConsistencyError("name_list_delta", _root(), this.nameListDelta._root());
            if (!Objects.equals(this.nameListDelta._parent(), this))
                throw new ConsistencyError("name_list_delta", this, this.nameListDelta._parent());
            if (hasHouseList()) {
            }
            _dirty = false;
        }
        private Long clusterDelta;
        public Long clusterDelta() {
            if (this.clusterDelta != null)
                return this.clusterDelta;
            this.clusterDelta = ((Number) ((hasWideCluster() ? ((Number) (clusterDeltaU2())).longValue() : ((Number) (clusterDeltaU1())).longValue()))).longValue();
            return this.clusterDelta;
        }
        public void _invalidateClusterDelta() { this.clusterDelta = null; }
        private Boolean hasHouseList;
        public Boolean hasHouseList() {
            if (this.hasHouseList != null)
                return this.hasHouseList;
            this.hasHouseList = (flags() & 2) != 0;
            return this.hasHouseList;
        }
        public void _invalidateHasHouseList() { this.hasHouseList = null; }
        private Boolean hasWideCluster;
        public Boolean hasWideCluster() {
            if (this.hasWideCluster != null)
                return this.hasWideCluster;
            this.hasWideCluster = (flags() & 4) != 0;
            return this.hasWideCluster;
        }
        public void _invalidateHasWideCluster() { this.hasWideCluster = null; }
        private int flags;
        private Integer clusterDeltaU1;
        private Integer clusterDeltaU2;
        private V22Be nameListDelta;
        private Integer houseListId;
        private AcBin _root;
        private AcBin.RegionalStreetSlotSlice _parent;
        public int flags() { return flags; }
        public void setFlags(int _v) { _dirty = true; flags = _v; }
        public Integer clusterDeltaU1() { return clusterDeltaU1; }
        public void setClusterDeltaU1(Integer _v) { _dirty = true; clusterDeltaU1 = _v; }
        public Integer clusterDeltaU2() { return clusterDeltaU2; }
        public void setClusterDeltaU2(Integer _v) { _dirty = true; clusterDeltaU2 = _v; }
        public V22Be nameListDelta() { return nameListDelta; }
        public void setNameListDelta(V22Be _v) { _dirty = true; nameListDelta = _v; }
        public Integer houseListId() { return houseListId; }
        public void setHouseListId(Integer _v) { _dirty = true; houseListId = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalStreetSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.RegionalStreetSlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalStreetSlotSlice extends KaitaiStruct.ReadWrite {
        public RegionalStreetSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public RegionalStreetSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public RegionalStreetSlotSlice(KaitaiStream _io, AcBin.RegionalStreetPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public RegionalStreetSlotSlice(KaitaiStream _io, AcBin.RegionalStreetPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Integer endOff;
        public Integer endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((long) 12) + ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).intValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalStreetRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalStreetRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalStreetRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalStreetRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final RegionalStreetSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Integer startOff;
        public Integer startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((long) 12) + (idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).intValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalStreetPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalStreetPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalStreetPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }

    /**
     * Section >= 1 Group 8 (F11 split postcodes): u16 slot offsets + Group 7 ref, suffix, and street deltas.
     */
    public static class RegionalSubPostalPage extends KaitaiStruct.ReadWrite {
        public static RegionalSubPostalPage fromFile(String fileName) throws IOException {
            return new RegionalSubPostalPage(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalSubPostalPage() {
            this(null, null, null);
        }

        public RegionalSubPostalPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalSubPostalPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public RegionalSubPostalPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<SubPostalSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<SubPostalSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<SubPostalSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                SubPostalSlotSlice _t_slots = new SubPostalSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<SubPostalSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalSubPostalRecord extends KaitaiStruct.ReadWrite {
        public static RegionalSubPostalRecord fromFile(String fileName) throws IOException {
            return new RegionalSubPostalRecord(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalSubPostalRecord() {
            this(null, null, null);
        }

        public RegionalSubPostalRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalSubPostalRecord(KaitaiStream _io, AcBin.SubPostalSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public RegionalSubPostalRecord(KaitaiStream _io, AcBin.SubPostalSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.group7Slot = this._io.readU2le();
            this.flagsAndLen = this._io.readU1();
            this.suffix = new String(this._io.readBytes(suffixLen()), StandardCharsets.US_ASCII);
            this.streetIdDeltas = new ArrayList<V22Be>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    V22Be _t_streetIdDeltas = new V22Be(this._io, this, _root);
                    try {
                        _t_streetIdDeltas._read();
                    } finally {
                        this.streetIdDeltas.add(_t_streetIdDeltas);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.streetIdDeltas.size(); i++) {
                this.streetIdDeltas.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.group7Slot);
            this._io.writeU1(this.flagsAndLen);
            this._io.writeBytes((this.suffix).getBytes(Charset.forName("ASCII")));
            for (int i = 0; i < this.streetIdDeltas.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("street_id_deltas", 0, this._io.size() - this._io.pos());
                this.streetIdDeltas.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("street_id_deltas", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if ((this.suffix).getBytes(Charset.forName("ASCII")).length != suffixLen())
                throw new ConsistencyError("suffix", suffixLen(), (this.suffix).getBytes(Charset.forName("ASCII")).length);
            for (int i = 0; i < this.streetIdDeltas.size(); i++) {
                if (!Objects.equals(this.streetIdDeltas.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("street_id_deltas", _root(), this.streetIdDeltas.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.streetIdDeltas.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("street_id_deltas", this, this.streetIdDeltas.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private Boolean filteredCityChoice;
        public Boolean filteredCityChoice() {
            if (this.filteredCityChoice != null)
                return this.filteredCityChoice;
            this.filteredCityChoice = (flagsAndLen() & 128) != 0;
            return this.filteredCityChoice;
        }
        public void _invalidateFilteredCityChoice() { this.filteredCityChoice = null; }
        private Integer suffixLen;
        public Integer suffixLen() {
            if (this.suffixLen != null)
                return this.suffixLen;
            this.suffixLen = ((Number) (((Number) (flagsAndLen() & 127)).intValue())).intValue();
            return this.suffixLen;
        }
        public void _invalidateSuffixLen() { this.suffixLen = null; }
        private int group7Slot;
        private int flagsAndLen;
        private String suffix;
        private List<V22Be> streetIdDeltas;
        private AcBin _root;
        private AcBin.SubPostalSlotSlice _parent;
        public int group7Slot() { return group7Slot; }
        public void setGroup7Slot(int _v) { _dirty = true; group7Slot = _v; }
        public int flagsAndLen() { return flagsAndLen; }
        public void setFlagsAndLen(int _v) { _dirty = true; flagsAndLen = _v; }
        public String suffix() { return suffix; }
        public void setSuffix(String _v) { _dirty = true; suffix = _v; }
        public List<V22Be> streetIdDeltas() { return streetIdDeltas; }
        public void setStreetIdDeltas(List<V22Be> _v) { _dirty = true; streetIdDeltas = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.SubPostalSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.SubPostalSlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalTokenRecord extends KaitaiStruct.ReadWrite {
        public RegionalTokenRecord(boolean hasDictId) {
            this(null, null, null, hasDictId);
        }

        public RegionalTokenRecord(KaitaiStream _io, boolean hasDictId) {
            this(_io, null, null, hasDictId);
        }

        public RegionalTokenRecord(KaitaiStream _io, AcBin.RegionalTokenSlotSlice _parent, boolean hasDictId) {
            this(_io, _parent, null, hasDictId);
        }

        public RegionalTokenRecord(KaitaiStream _io, AcBin.RegionalTokenSlotSlice _parent, AcBin _root, boolean hasDictId) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.hasDictId = hasDictId;
        }
        public void _read() {
            if (hasDictId()) {
                this.dictId = new V15Be(this._io, this, _root);
                this.dictId._read();
            }
            this.text = new String(this._io.readBytesFull(), StandardCharsets.UTF_8);
            _dirty = false;
        }

        public void _fetchInstances() {
            if (hasDictId()) {
                this.dictId._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (hasDictId()) {
                this.dictId._write_Seq(this._io);
            }
            this._io.writeBytes((this.text).getBytes(Charset.forName("UTF-8")));
            if (!(this._io.isEof()))
                throw new ConsistencyError("text", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (hasDictId()) {
                if (!Objects.equals(this.dictId._root(), _root()))
                    throw new ConsistencyError("dict_id", _root(), this.dictId._root());
                if (!Objects.equals(this.dictId._parent(), this))
                    throw new ConsistencyError("dict_id", this, this.dictId._parent());
            }
            _dirty = false;
        }
        private V15Be dictId;
        private String text;
        private boolean hasDictId;
        private AcBin _root;
        private AcBin.RegionalTokenSlotSlice _parent;
        public V15Be dictId() { return dictId; }
        public void setDictId(V15Be _v) { _dirty = true; dictId = _v; }
        public String text() { return text; }
        public void setText(String _v) { _dirty = true; text = _v; }
        public boolean hasDictId() { return hasDictId; }
        public void setHasDictId(boolean _v) { _dirty = true; hasDictId = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalTokenSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.RegionalTokenSlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class RegionalTokenSlotSlice extends KaitaiStruct.ReadWrite {
        public RegionalTokenSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public RegionalTokenSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public RegionalTokenSlotSlice(KaitaiStream _io, AcBin.RegionalTokenTable _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public RegionalTokenSlotSlice(KaitaiStream _io, AcBin.RegionalTokenTable _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
                if (this.record.hasDictId() != hasDictId())
                    throw new ConsistencyError("record", hasDictId(), this.record.hasDictId());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingOffsetsRaw().get(((Number) (idx())).intValue()) & 32767)).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private Boolean hasDictId;
        public Boolean hasDictId() {
            if (this.hasDictId != null)
                return this.hasDictId;
            this.hasDictId = (rawStart() & 32768) != 0;
            return this.hasDictId;
        }
        public void _invalidateHasDictId() { this.hasDictId = null; }
        private Long rawStart;
        public Long rawStart() {
            if (this.rawStart != null)
                return this.rawStart;
            this.rawStart = ((Number) ((idx() == 0 ? ((Number) (_parent().firstOffsetRaw())).longValue() : ((Number) (_parent().remainingOffsetsRaw().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.rawStart;
        }
        public void _invalidateRawStart() { this.rawStart = null; }
        private RegionalTokenRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalTokenRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalTokenRecord(_io__raw_record, this, _root, hasDictId());
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalTokenRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final RegionalTokenSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((Number) (rawStart() & 32767)).longValue())).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalTokenTable _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalTokenTable _parent() { return _parent; }
        public void set_parent(AcBin.RegionalTokenTable _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class RegionalTokenTable extends KaitaiStruct.ReadWrite {
        public static RegionalTokenTable fromFile(String fileName) throws IOException {
            return new RegionalTokenTable(new ByteBufferKaitaiStream(fileName));
        }
        public RegionalTokenTable() {
            this(null, null, null);
        }

        public RegionalTokenTable(KaitaiStream _io) {
            this(_io, null, null);
        }

        public RegionalTokenTable(KaitaiStream _io, AcBin.RegionalNamePage _parent) {
            this(_io, _parent, null);
        }

        public RegionalTokenTable(KaitaiStream _io, AcBin.RegionalNamePage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstOffsetRaw = this._io.readU2le();
            this.remainingOffsetsRaw = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingOffsetsRaw.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstOffsetRaw);
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
                this._io.writeU2le(this.remainingOffsetsRaw.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingOffsetsRaw.size() != recordCount())
                throw new ConsistencyError("remaining_offsets_raw", recordCount(), this.remainingOffsetsRaw.size());
            for (int i = 0; i < this.remainingOffsetsRaw.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer firstOffset;
        public Integer firstOffset() {
            if (this.firstOffset != null)
                return this.firstOffset;
            this.firstOffset = ((Number) (((Number) (firstOffsetRaw() & 32767)).intValue())).intValue();
            return this.firstOffset;
        }
        public void _invalidateFirstOffset() { this.firstOffset = null; }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<RegionalTokenSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<RegionalTokenSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<RegionalTokenSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                RegionalTokenSlotSlice _t_slots = new RegionalTokenSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<RegionalTokenSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstOffsetRaw;
        private List<Integer> remainingOffsetsRaw;
        private AcBin _root;
        private AcBin.RegionalNamePage _parent;
        public int firstOffsetRaw() { return firstOffsetRaw; }
        public void setFirstOffsetRaw(int _v) { _dirty = true; firstOffsetRaw = _v; }
        public List<Integer> remainingOffsetsRaw() { return remainingOffsetsRaw; }
        public void setRemainingOffsetsRaw(List<Integer> _v) { _dirty = true; remainingOffsetsRaw = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalNamePage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalNamePage _v) { _dirty = true; _parent = _v; }
    }
    public static class Sec0Group5Pair extends KaitaiStruct.ReadWrite {
        public static Sec0Group5Pair fromFile(String fileName) throws IOException {
            return new Sec0Group5Pair(new ByteBufferKaitaiStream(fileName));
        }
        public Sec0Group5Pair() {
            this(null, null, null);
        }

        public Sec0Group5Pair(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Sec0Group5Pair(KaitaiStream _io, AcBin.Sec0Group5PairPage _parent) {
            this(_io, _parent, null);
        }

        public Sec0Group5Pair(KaitaiStream _io, AcBin.Sec0Group5PairPage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.keyCityId = this._io.readU2le();
            this.valCityId = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.keyCityId);
            this._io.writeU2le(this.valCityId);
        }

        public void _check() {
            _dirty = false;
        }
        private int keyCityId;
        private int valCityId;
        private AcBin _root;
        private AcBin.Sec0Group5PairPage _parent;
        public int keyCityId() { return keyCityId; }
        public void setKeyCityId(int _v) { _dirty = true; keyCityId = _v; }
        public int valCityId() { return valCityId; }
        public void setValCityId(int _v) { _dirty = true; valCityId = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.Sec0Group5PairPage _parent() { return _parent; }
        public void set_parent(AcBin.Sec0Group5PairPage _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 0 Group 5 (empty on all 4 golden cards).
     * NavMapPluginMyGlobal.dll FUN_105710cc (called by 0x10573c30 when city_record
     * bit 1 is clear) scans a flat array of 4-byte pairs sorted by key_city_id
     * with no u16 slot offset table. NavMapPluginMyEarly.dll 0x1009d5bc instead
     * reads a u16-slotted table of 1B length-prefixed strings.
     */
    public static class Sec0Group5PairPage extends KaitaiStruct.ReadWrite {
        public static Sec0Group5PairPage fromFile(String fileName) throws IOException {
            return new Sec0Group5PairPage(new ByteBufferKaitaiStream(fileName));
        }
        public Sec0Group5PairPage() {
            this(null, null, null);
        }

        public Sec0Group5PairPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public Sec0Group5PairPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public Sec0Group5PairPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entries = new ArrayList<Sec0Group5Pair>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    Sec0Group5Pair _t_entries = new Sec0Group5Pair(this._io, this, _root);
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                    i++;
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
                if (this._io.isEof())
                    throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<Sec0Group5Pair> entries;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<Sec0Group5Pair> entries() { return entries; }
        public void setEntries(List<Sec0Group5Pair> _v) { _dirty = true; entries = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class SectionData extends KaitaiStruct.ReadWrite {
        public SectionData(int secIdx, long secBase, long declaredPageCount, long declaredByteSize) {
            this(null, null, null, secIdx, secBase, declaredPageCount, declaredByteSize);
        }

        public SectionData(KaitaiStream _io, int secIdx, long secBase, long declaredPageCount, long declaredByteSize) {
            this(_io, null, null, secIdx, secBase, declaredPageCount, declaredByteSize);
        }

        public SectionData(KaitaiStream _io, AcBin.SectionEntry _parent, int secIdx, long secBase, long declaredPageCount, long declaredByteSize) {
            this(_io, _parent, null, secIdx, secBase, declaredPageCount, declaredByteSize);
        }

        public SectionData(KaitaiStream _io, AcBin.SectionEntry _parent, AcBin _root, int secIdx, long secBase, long declaredPageCount, long declaredByteSize) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.secIdx = secIdx;
            this.secBase = secBase;
            this.declaredPageCount = declaredPageCount;
            this.declaredByteSize = declaredByteSize;
        }
        public void _read() {
            this.packedIdAndCount = this._io.readU4le();
            this.payloadCrc32 = this._io.readU4le();
            this.cityIdBase = this._io.readU4le();
            this.groups = new ArrayList<GroupEntry>();
            for (int i = 0; i < groupCount(); i++) {
                GroupEntry _t_groups = new GroupEntry(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_groups._read();
                } finally {
                    this.groups.add(_t_groups);
                }
            }
            this.pageIndex = new ArrayList<PageIndexEntry>();
            for (int i = 0; i < declaredPageCount(); i++) {
                PageIndexEntry _t_pageIndex = new PageIndexEntry(this._io, this, _root, secBase(), ((Number) (i)).intValue());
                try {
                    _t_pageIndex._read();
                } finally {
                    this.pageIndex.add(_t_pageIndex);
                }
            }
            this.terminalEntry = new TerminalIndexEntry(this._io, this, _root);
            this.terminalEntry._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.groups.size(); i++) {
                this.groups.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.pageIndex.size(); i++) {
                this.pageIndex.get(((Number) (i)).intValue())._fetchInstances();
            }
            this.terminalEntry._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.packedIdAndCount);
            this._io.writeU4le(this.payloadCrc32);
            this._io.writeU4le(this.cityIdBase);
            for (int i = 0; i < this.groups.size(); i++) {
                this.groups.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.pageIndex.size(); i++) {
                this.pageIndex.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            this.terminalEntry._write_Seq(this._io);
        }

        public void _check() {
            if (this.groups.size() != groupCount())
                throw new ConsistencyError("groups", groupCount(), this.groups.size());
            for (int i = 0; i < this.groups.size(); i++) {
                if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("groups", _root(), this.groups.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("groups", this, this.groups.get(((Number) (i)).intValue())._parent());
                if (this.groups.get(((Number) (i)).intValue()).groupIdx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("groups", ((Number) (i)).intValue(), this.groups.get(((Number) (i)).intValue()).groupIdx());
            }
            if (this.pageIndex.size() != declaredPageCount())
                throw new ConsistencyError("page_index", declaredPageCount(), this.pageIndex.size());
            for (int i = 0; i < this.pageIndex.size(); i++) {
                if (!Objects.equals(this.pageIndex.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("page_index", _root(), this.pageIndex.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.pageIndex.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("page_index", this, this.pageIndex.get(((Number) (i)).intValue())._parent());
                if (this.pageIndex.get(((Number) (i)).intValue()).secBase() != secBase())
                    throw new ConsistencyError("page_index", secBase(), this.pageIndex.get(((Number) (i)).intValue()).secBase());
                if (this.pageIndex.get(((Number) (i)).intValue()).pageIdx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("page_index", ((Number) (i)).intValue(), this.pageIndex.get(((Number) (i)).intValue()).pageIdx());
            }
            if (!Objects.equals(this.terminalEntry._root(), _root()))
                throw new ConsistencyError("terminal_entry", _root(), this.terminalEntry._root());
            if (!Objects.equals(this.terminalEntry._parent(), this))
                throw new ConsistencyError("terminal_entry", this, this.terminalEntry._parent());
            _dirty = false;
        }
        private Integer groupCount;
        public Integer groupCount() {
            if (this.groupCount != null)
                return this.groupCount;
            this.groupCount = ((Number) (((Number) ((secIdx() == 0 ? 13 : 24))).intValue())).intValue();
            return this.groupCount;
        }
        public void _invalidateGroupCount() { this.groupCount = null; }
        private Boolean hasValidTerminal;
        public Boolean hasValidTerminal() {
            if (this.hasValidTerminal != null)
                return this.hasValidTerminal;
            this.hasValidTerminal =  ((((Number) (terminalEntry().sectionByteSize())).longValue() == declaredByteSize()) && (terminalEntry().zeroBound() == 0)) ;
            return this.hasValidTerminal;
        }
        public void _invalidateHasValidTerminal() { this.hasValidTerminal = null; }
        private Long indexStartRel;
        public Long indexStartRel() {
            if (this.indexStartRel != null)
                return this.indexStartRel;
            this.indexStartRel = ((Number) (((Number) (12 + groupCount() * 4)).longValue())).longValue();
            return this.indexStartRel;
        }
        public void _invalidateIndexStartRel() { this.indexStartRel = null; }
        private Long pageCount;
        public Long pageCount() {
            if (this.pageCount != null)
                return this.pageCount;
            this.pageCount = ((Number) (((Number) (packedIdAndCount() >> 8 & 16777215)).longValue())).longValue();
            return this.pageCount;
        }
        public void _invalidatePageCount() { this.pageCount = null; }
        private Long payloadStartRel;
        public Long payloadStartRel() {
            if (this.payloadStartRel != null)
                return this.payloadStartRel;
            this.payloadStartRel = ((Number) (((Number) ((12 + ((Number) (groupCount())).longValue() * 4) + (((Number) (declaredPageCount())).longValue() + 1) * 8)).longValue())).longValue();
            return this.payloadStartRel;
        }
        public void _invalidatePayloadStartRel() { this.payloadStartRel = null; }
        private Long sectionIndex;
        public Long sectionIndex() {
            if (this.sectionIndex != null)
                return this.sectionIndex;
            this.sectionIndex = ((Number) (((Number) (packedIdAndCount() & 255)).longValue())).longValue();
            return this.sectionIndex;
        }
        public void _invalidateSectionIndex() { this.sectionIndex = null; }
        private long packedIdAndCount;
        private long payloadCrc32;
        private long cityIdBase;
        private List<GroupEntry> groups;
        private List<PageIndexEntry> pageIndex;
        private TerminalIndexEntry terminalEntry;
        private int secIdx;
        private long secBase;
        private long declaredPageCount;
        private long declaredByteSize;
        private AcBin _root;
        private AcBin.SectionEntry _parent;
        public long packedIdAndCount() { return packedIdAndCount; }
        public void setPackedIdAndCount(long _v) { _dirty = true; packedIdAndCount = _v; }

        /**
         * IEEE CRC-32 of section payload bytes from payload_start_rel to section end.
         */
        public long payloadCrc32() { return payloadCrc32; }
        public void setPayloadCrc32(long _v) { _dirty = true; payloadCrc32 = _v; }

        /**
         * 0xffffffff in section 0; first city_id in per-state sections (FUN_1056f0fc).
         */
        public long cityIdBase() { return cityIdBase; }
        public void setCityIdBase(long _v) { _dirty = true; cityIdBase = _v; }
        public List<GroupEntry> groups() { return groups; }
        public void setGroups(List<GroupEntry> _v) { _dirty = true; groups = _v; }
        public List<PageIndexEntry> pageIndex() { return pageIndex; }
        public void setPageIndex(List<PageIndexEntry> _v) { _dirty = true; pageIndex = _v; }

        /**
         * Uncounted (page_count + 1) terminal entry: (section_byte_size, 0).
         */
        public TerminalIndexEntry terminalEntry() { return terminalEntry; }
        public void setTerminalEntry(TerminalIndexEntry _v) { _dirty = true; terminalEntry = _v; }
        public int secIdx() { return secIdx; }
        public void setSecIdx(int _v) { _dirty = true; secIdx = _v; }
        public long secBase() { return secBase; }
        public void setSecBase(long _v) { _dirty = true; secBase = _v; }
        public long declaredPageCount() { return declaredPageCount; }
        public void setDeclaredPageCount(long _v) { _dirty = true; declaredPageCount = _v; }
        public long declaredByteSize() { return declaredByteSize; }
        public void setDeclaredByteSize(long _v) { _dirty = true; declaredByteSize = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.SectionEntry _parent() { return _parent; }
        public void set_parent(AcBin.SectionEntry _v) { _dirty = true; _parent = _v; }
    }
    public static class SectionEntry extends KaitaiStruct.ReadWrite {
        public SectionEntry(int secIdx) {
            this(null, null, null, secIdx);
        }

        public SectionEntry(KaitaiStream _io, int secIdx) {
            this(_io, null, null, secIdx);
        }

        public SectionEntry(KaitaiStream _io, AcBin _parent, int secIdx) {
            this(_io, _parent, null, secIdx);
        }

        public SectionEntry(KaitaiStream _io, AcBin _parent, AcBin _root, int secIdx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.secIdx = secIdx;
        }
        public void _read() {
            this.rawOffset = this._io.readU4le();
            this.pageCount = this._io.readU4le();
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
            this._io.writeU4le(this.rawOffset);
            this._io.writeU4le(this.pageCount);
        }

        public void _check() {
            if (_enabledBody) {
                if (!Objects.equals(this.body._root(), _root()))
                    throw new ConsistencyError("body", _root(), this.body._root());
                if (!Objects.equals(this.body._parent(), this))
                    throw new ConsistencyError("body", this, this.body._parent());
                if (this.body.secIdx() != secIdx())
                    throw new ConsistencyError("body", secIdx(), this.body.secIdx());
                if (this.body.secBase() != offset())
                    throw new ConsistencyError("body", offset(), this.body.secBase());
                if (this.body.declaredPageCount() != pageCount())
                    throw new ConsistencyError("body", pageCount(), this.body.declaredPageCount());
                if (this.body.declaredByteSize() != byteSize())
                    throw new ConsistencyError("body", byteSize(), this.body.declaredByteSize());
            }
            _dirty = false;
        }
        private SectionData body;
        private boolean _shouldWriteBody = false;
        private boolean _enabledBody = true;

        /**
         * Lazy section metadata and page directory; omits size to avoid buffering up to 195 MB.
         */
        public SectionData body() {
            if (_shouldWriteBody)
                _writeBody();
            if (this.body != null)
                return this.body;
            if (!_enabledBody)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(offset());
            this.body = new SectionData(io, this, _root, secIdx(), offset(), pageCount(), byteSize());
            this.body._read();
            io.seek(_pos);
            return this.body;
        }
        public void setBody(SectionData _v) { _dirty = true; body = _v; }
        public void setBody_Enabled(boolean _v) { _dirty = true; _enabledBody = _v; }

        private void _writeBody() {
            _shouldWriteBody = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(offset());
            this.body._write_Seq(io);
            io.seek(_pos);
        }
        private Long byteSize;
        public Long byteSize() {
            if (this.byteSize != null)
                return this.byteSize;
            this.byteSize = ((Number) (((Number) (endOffset() - offset())).longValue())).longValue();
            return this.byteSize;
        }
        public void _invalidateByteSize() { this.byteSize = null; }
        private Long endOffset;
        public Long endOffset() {
            if (this.endOffset != null)
                return this.endOffset;
            this.endOffset = ((Number) ((secIdx() + 1 < ((Number) (_root().header().sectionCount())).intValue() ? _root().sectionTable().get(((Number) (secIdx() + 1)).intValue()).offset() : ((Number) (_root().header().fileSize())).longValue()))).longValue();
            return this.endOffset;
        }
        public void _invalidateEndOffset() { this.endOffset = null; }
        private Long offset;
        public Long offset() {
            if (this.offset != null)
                return this.offset;
            this.offset = ((Number) (((Number) ((_root().header().full32bitSectionOffsets() ? rawOffset() : rawOffset() & 2147483647))).longValue())).longValue();
            return this.offset;
        }
        public void _invalidateOffset() { this.offset = null; }
        private Boolean offsetFlagBit31;
        public Boolean offsetFlagBit31() {
            if (this.offsetFlagBit31 != null)
                return this.offsetFlagBit31;
            this.offsetFlagBit31 =  ((!(_root().header().full32bitSectionOffsets())) && ((rawOffset() & 2147483648L) != 0)) ;
            return this.offsetFlagBit31;
        }
        public void _invalidateOffsetFlagBit31() { this.offsetFlagBit31 = null; }
        private long rawOffset;
        private long pageCount;
        private int secIdx;
        private AcBin _root;
        private AcBin _parent;
        public long rawOffset() { return rawOffset; }
        public void setRawOffset(long _v) { _dirty = true; rawOffset = _v; }
        public long pageCount() { return pageCount; }
        public void setPageCount(long _v) { _dirty = true; pageCount = _v; }
        public int secIdx() { return secIdx; }
        public void setSecIdx(int _v) { _dirty = true; secIdx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin _parent() { return _parent; }
        public void set_parent(AcBin _v) { _dirty = true; _parent = _v; }
    }
    public static class StateRecord extends KaitaiStruct.ReadWrite {
        public static StateRecord fromFile(String fileName) throws IOException {
            return new StateRecord(new ByteBufferKaitaiStream(fileName));
        }
        public StateRecord() {
            this(null, null, null);
        }

        public StateRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public StateRecord(KaitaiStream _io, AcBin.StateTablePage _parent) {
            this(_io, _parent, null);
        }

        public StateRecord(KaitaiStream _io, AcBin.StateTablePage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.parentCountry = this._io.readU4le();
            this.nameListId = this._io.readU4le();
            this.firstCity = this._io.readU4le();
            this.lastCity = this._io.readU4le();
            this.firstCluster = this._io.readU4le();
            this.lastCluster = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.parentCountry);
            this._io.writeU4le(this.nameListId);
            this._io.writeU4le(this.firstCity);
            this._io.writeU4le(this.lastCity);
            this._io.writeU4le(this.firstCluster);
            this._io.writeU4le(this.lastCluster);
        }

        public void _check() {
            _dirty = false;
        }
        private long parentCountry;
        private long nameListId;
        private long firstCity;
        private long lastCity;
        private long firstCluster;
        private long lastCluster;
        private AcBin _root;
        private AcBin.StateTablePage _parent;
        public long parentCountry() { return parentCountry; }
        public void setParentCountry(long _v) { _dirty = true; parentCountry = _v; }
        public long nameListId() { return nameListId; }
        public void setNameListId(long _v) { _dirty = true; nameListId = _v; }
        public long firstCity() { return firstCity; }
        public void setFirstCity(long _v) { _dirty = true; firstCity = _v; }
        public long lastCity() { return lastCity; }
        public void setLastCity(long _v) { _dirty = true; lastCity = _v; }
        public long firstCluster() { return firstCluster; }
        public void setFirstCluster(long _v) { _dirty = true; firstCluster = _v; }
        public long lastCluster() { return lastCluster; }
        public void setLastCluster(long _v) { _dirty = true; lastCluster = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.StateTablePage _parent() { return _parent; }
        public void set_parent(AcBin.StateTablePage _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Section 0 Group 1 decompressed/raw page (24-byte state records).
     */
    public static class StateTablePage extends KaitaiStruct.ReadWrite {
        public static StateTablePage fromFile(String fileName) throws IOException {
            return new StateTablePage(new ByteBufferKaitaiStream(fileName));
        }
        public StateTablePage() {
            this(null, null, null);
        }

        public StateTablePage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public StateTablePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public StateTablePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entries = new ArrayList<StateRecord>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    StateRecord _t_entries = new StateRecord(this._io, this, _root);
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                    i++;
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
                if (this._io.isEof())
                    throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<StateRecord> entries;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<StateRecord> entries() { return entries; }
        public void setEntries(List<StateRecord> _v) { _dirty = true; entries = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class StreetPointEntry extends KaitaiStruct.ReadWrite {
        public static StreetPointEntry fromFile(String fileName) throws IOException {
            return new StreetPointEntry(new ByteBufferKaitaiStream(fileName));
        }
        public StreetPointEntry() {
            this(null, null, null);
        }

        public StreetPointEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public StreetPointEntry(KaitaiStream _io, AcBin.StreetPointRun _parent) {
            this(_io, _parent, null);
        }

        public StreetPointEntry(KaitaiStream _io, AcBin.StreetPointRun _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nameId = new U3Le(this._io, this, _root);
            this.nameId._read();
            this.pointId = new U3Le(this._io, this, _root);
            this.pointId._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.nameId._fetchInstances();
            this.pointId._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.nameId._write_Seq(this._io);
            this.pointId._write_Seq(this._io);
        }

        public void _check() {
            if (!Objects.equals(this.nameId._root(), _root()))
                throw new ConsistencyError("name_id", _root(), this.nameId._root());
            if (!Objects.equals(this.nameId._parent(), this))
                throw new ConsistencyError("name_id", this, this.nameId._parent());
            if (!Objects.equals(this.pointId._root(), _root()))
                throw new ConsistencyError("point_id", _root(), this.pointId._root());
            if (!Objects.equals(this.pointId._parent(), this))
                throw new ConsistencyError("point_id", this, this.pointId._parent());
            _dirty = false;
        }
        private U3Le nameId;
        private U3Le pointId;
        private AcBin _root;
        private AcBin.StreetPointRun _parent;
        public U3Le nameId() { return nameId; }
        public void setNameId(U3Le _v) { _dirty = true; nameId = _v; }
        public U3Le pointId() { return pointId; }
        public void setPointId(U3Le _v) { _dirty = true; pointId = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.StreetPointRun _parent() { return _parent; }
        public void set_parent(AcBin.StreetPointRun _v) { _dirty = true; _parent = _v; }
    }
    public static class StreetPointRun extends KaitaiStruct.ReadWrite {
        public static StreetPointRun fromFile(String fileName) throws IOException {
            return new StreetPointRun(new ByteBufferKaitaiStream(fileName));
        }
        public StreetPointRun() {
            this(null, null, null);
        }

        public StreetPointRun(KaitaiStream _io) {
            this(_io, null, null);
        }

        public StreetPointRun(KaitaiStream _io, AcBin.RegionalStreetPointPage _parent) {
            this(_io, _parent, null);
        }

        public StreetPointRun(KaitaiStream _io, AcBin.RegionalStreetPointPage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.scopeId = this._io.readU2le();
            this.highNameBucket = this._io.readU2le();
            this.entryCount = this._io.readU2le();
            this.entries = new ArrayList<StreetPointEntry>();
            for (int i = 0; i < entryCount(); i++) {
                StreetPointEntry _t_entries = new StreetPointEntry(this._io, this, _root);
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
            this._io.writeU2le(this.scopeId);
            this._io.writeU2le(this.highNameBucket);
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
        private int scopeId;
        private int highNameBucket;
        private int entryCount;
        private List<StreetPointEntry> entries;
        private AcBin _root;
        private AcBin.RegionalStreetPointPage _parent;
        public int scopeId() { return scopeId; }
        public void setScopeId(int _v) { _dirty = true; scopeId = _v; }
        public int highNameBucket() { return highNameBucket; }
        public void setHighNameBucket(int _v) { _dirty = true; highNameBucket = _v; }
        public int entryCount() { return entryCount; }
        public void setEntryCount(int _v) { _dirty = true; entryCount = _v; }
        public List<StreetPointEntry> entries() { return entries; }
        public void setEntries(List<StreetPointEntry> _v) { _dirty = true; entries = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalStreetPointPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalStreetPointPage _v) { _dirty = true; _parent = _v; }
    }
    public static class SubPostalSlotSlice extends KaitaiStruct.ReadWrite {
        public SubPostalSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public SubPostalSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public SubPostalSlotSlice(KaitaiStream _io, AcBin.RegionalSubPostalPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public SubPostalSlotSlice(KaitaiStream _io, AcBin.RegionalSubPostalPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private RegionalSubPostalRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public RegionalSubPostalRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new RegionalSubPostalRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(RegionalSubPostalRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final SubPostalSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.RegionalSubPostalPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.RegionalSubPostalPage _parent() { return _parent; }
        public void set_parent(AcBin.RegionalSubPostalPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    public static class TerminalIndexEntry extends KaitaiStruct.ReadWrite {
        public static TerminalIndexEntry fromFile(String fileName) throws IOException {
            return new TerminalIndexEntry(new ByteBufferKaitaiStream(fileName));
        }
        public TerminalIndexEntry() {
            this(null, null, null);
        }

        public TerminalIndexEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TerminalIndexEntry(KaitaiStream _io, AcBin.SectionData _parent) {
            this(_io, _parent, null);
        }

        public TerminalIndexEntry(KaitaiStream _io, AcBin.SectionData _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.sectionByteSize = this._io.readU4le();
            this.zeroBound = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.sectionByteSize);
            this._io.writeU4le(this.zeroBound);
        }

        public void _check() {
            _dirty = false;
        }
        private long sectionByteSize;
        private long zeroBound;
        private AcBin _root;
        private AcBin.SectionData _parent;
        public long sectionByteSize() { return sectionByteSize; }
        public void setSectionByteSize(long _v) { _dirty = true; sectionByteSize = _v; }
        public long zeroBound() { return zeroBound; }
        public void setZeroBound(long _v) { _dirty = true; zeroBound = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.SectionData _parent() { return _parent; }
        public void set_parent(AcBin.SectionData _v) { _dirty = true; _parent = _v; }
    }
    public static class TrieNode extends KaitaiStruct.ReadWrite {
        public static TrieNode fromFile(String fileName) throws IOException {
            return new TrieNode(new ByteBufferKaitaiStream(fileName));
        }
        public TrieNode() {
            this(null, null, null);
        }

        public TrieNode(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TrieNode(KaitaiStream _io, AcBin.TriePage _parent) {
            this(_io, _parent, null);
        }

        public TrieNode(KaitaiStream _io, AcBin.TriePage _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.byte0 = this._io.readU1();
            this.byte1 = this._io.readU1();
            this.valueB0 = this._io.readU1();
            if (valueWidth() >= 2) {
                this.valueB1 = this._io.readU1();
            }
            if (valueWidth() >= 3) {
                this.valueB2 = this._io.readU1();
            }
            if (valueWidth() >= 4) {
                this.valueB3 = this._io.readU1();
            }
            if ( ((!(isRef())) && (payloadLen() > 0)) ) {
                this.literalText = new String(this._io.readBytes(payloadLen()), StandardCharsets.UTF_8);
            }
            if ( ((isRef()) && (payloadLen() > 0)) ) {
                this.refBytes = this._io.readBytes(payloadLen());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (valueWidth() >= 2) {
            }
            if (valueWidth() >= 3) {
            }
            if (valueWidth() >= 4) {
            }
            if ( ((!(isRef())) && (payloadLen() > 0)) ) {
            }
            if ( ((isRef()) && (payloadLen() > 0)) ) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.byte0);
            this._io.writeU1(this.byte1);
            this._io.writeU1(this.valueB0);
            if (valueWidth() >= 2) {
                this._io.writeU1(this.valueB1);
            }
            if (valueWidth() >= 3) {
                this._io.writeU1(this.valueB2);
            }
            if (valueWidth() >= 4) {
                this._io.writeU1(this.valueB3);
            }
            if ( ((!(isRef())) && (payloadLen() > 0)) ) {
                this._io.writeBytes((this.literalText).getBytes(Charset.forName("UTF-8")));
            }
            if ( ((isRef()) && (payloadLen() > 0)) ) {
                this._io.writeBytes(this.refBytes);
            }
        }

        public void _check() {
            if (valueWidth() >= 2) {
            }
            if (valueWidth() >= 3) {
            }
            if (valueWidth() >= 4) {
            }
            if ( ((!(isRef())) && (payloadLen() > 0)) ) {
                if ((this.literalText).getBytes(Charset.forName("UTF-8")).length != payloadLen())
                    throw new ConsistencyError("literal_text", payloadLen(), (this.literalText).getBytes(Charset.forName("UTF-8")).length);
            }
            if ( ((isRef()) && (payloadLen() > 0)) ) {
                if (this.refBytes.length != payloadLen())
                    throw new ConsistencyError("ref_bytes", payloadLen(), this.refBytes.length);
            }
            _dirty = false;
        }
        private Long b1Term;
        public Long b1Term() {
            if (this.b1Term != null)
                return this.b1Term;
            this.b1Term = ((Number) ((valueWidth() >= 2 ? ((Number) (valueB1())).longValue() : ((long) 0)))).longValue();
            return this.b1Term;
        }
        public void _invalidateB1Term() { this.b1Term = null; }
        private Long b2Term;
        public Long b2Term() {
            if (this.b2Term != null)
                return this.b2Term;
            this.b2Term = ((Number) ((valueWidth() >= 3 ? ((Number) (valueB2())).longValue() : ((long) 0)))).longValue();
            return this.b2Term;
        }
        public void _invalidateB2Term() { this.b2Term = null; }
        private Long b3Term;
        public Long b3Term() {
            if (this.b3Term != null)
                return this.b3Term;
            this.b3Term = ((Number) ((valueWidth() >= 4 ? ((Number) (valueB3())).longValue() : ((long) 0)))).longValue();
            return this.b3Term;
        }
        public void _invalidateB3Term() { this.b3Term = null; }
        private Boolean isRef;
        public Boolean isRef() {
            if (this.isRef != null)
                return this.isRef;
            this.isRef = (byte0() & 32) != 0;
            return this.isRef;
        }
        public void _invalidateIsRef() { this.isRef = null; }
        private Boolean isResultLeaf;
        public Boolean isResultLeaf() {
            if (this.isResultLeaf != null)
                return this.isResultLeaf;
            this.isResultLeaf = (byte0() & 12) == 4;
            return this.isResultLeaf;
        }
        public void _invalidateIsResultLeaf() { this.isResultLeaf = null; }
        private Integer nodeSize;
        public Integer nodeSize() {
            if (this.nodeSize != null)
                return this.nodeSize;
            this.nodeSize = ((Number) (((Number) ((2 + valueWidth()) + payloadLen())).intValue())).intValue();
            return this.nodeSize;
        }
        public void _invalidateNodeSize() { this.nodeSize = null; }
        private Long nodeType;

        /**
         * 0=inline_branch (value=child_count), 1=leaf, 2=indirect_branch (value=cache_key), 3=leaf_variant.
         */
        public Long nodeType() {
            if (this.nodeType != null)
                return this.nodeType;
            this.nodeType = ((Number) (((Number) (byte0() & 3)).longValue())).longValue();
            return this.nodeType;
        }
        public void _invalidateNodeType() { this.nodeType = null; }
        private Integer payloadLen;
        public Integer payloadLen() {
            if (this.payloadLen != null)
                return this.payloadLen;
            this.payloadLen = ((Number) (((Number) (byte1() >> 1 & 127)).intValue())).intValue();
            return this.payloadLen;
        }
        public void _invalidatePayloadLen() { this.payloadLen = null; }
        private Long resultKind;
        public Long resultKind() {
            if (this.resultKind != null)
                return this.resultKind;
            this.resultKind = ((Number) (((Number) (byte0() >> 2 & 3)).longValue())).longValue();
            return this.resultKind;
        }
        public void _invalidateResultKind() { this.resultKind = null; }
        private Integer value;
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) (((((Number) (valueB0())).longValue() | b1Term() << 8) | b2Term() << 16) | b3Term() << 24)).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private Integer valueWidth;
        public Integer valueWidth() {
            if (this.valueWidth != null)
                return this.valueWidth;
            this.valueWidth = ((Number) (((Number) ((byte0() >> 6 & 3) + 1)).intValue())).intValue();
            return this.valueWidth;
        }
        public void _invalidateValueWidth() { this.valueWidth = null; }
        private Boolean wordBoundary;
        public Boolean wordBoundary() {
            if (this.wordBoundary != null)
                return this.wordBoundary;
            this.wordBoundary = (byte1() & 1) != 0;
            return this.wordBoundary;
        }
        public void _invalidateWordBoundary() { this.wordBoundary = null; }
        private int byte0;
        private int byte1;
        private int valueB0;
        private Integer valueB1;
        private Integer valueB2;
        private Integer valueB3;
        private String literalText;
        private byte[] refBytes;
        private AcBin _root;
        private AcBin.TriePage _parent;
        public int byte0() { return byte0; }
        public void setByte0(int _v) { _dirty = true; byte0 = _v; }
        public int byte1() { return byte1; }
        public void setByte1(int _v) { _dirty = true; byte1 = _v; }
        public int valueB0() { return valueB0; }
        public void setValueB0(int _v) { _dirty = true; valueB0 = _v; }
        public Integer valueB1() { return valueB1; }
        public void setValueB1(Integer _v) { _dirty = true; valueB1 = _v; }
        public Integer valueB2() { return valueB2; }
        public void setValueB2(Integer _v) { _dirty = true; valueB2 = _v; }
        public Integer valueB3() { return valueB3; }
        public void setValueB3(Integer _v) { _dirty = true; valueB3 = _v; }
        public String literalText() { return literalText; }
        public void setLiteralText(String _v) { _dirty = true; literalText = _v; }
        public byte[] refBytes() { return refBytes; }
        public void setRefBytes(byte[] _v) { _dirty = true; refBytes = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.TriePage _parent() { return _parent; }
        public void set_parent(AcBin.TriePage _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Breadth-first inline/indirect search trie page (Section 0 Group 12; Regional Group 23).
     */
    public static class TriePage extends KaitaiStruct.ReadWrite {
        public static TriePage fromFile(String fileName) throws IOException {
            return new TriePage(new ByteBufferKaitaiStream(fileName));
        }
        public TriePage() {
            this(null, null, null);
        }

        public TriePage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public TriePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public TriePage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.nodes = new ArrayList<TrieNode>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    TrieNode _t_nodes = new TrieNode(this._io, this, _root);
                    try {
                        _t_nodes._read();
                    } finally {
                        this.nodes.add(_t_nodes);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.nodes.size(); i++) {
                this.nodes.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.nodes.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("nodes", 0, this._io.size() - this._io.pos());
                this.nodes.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("nodes", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.nodes.size(); i++) {
                if (!Objects.equals(this.nodes.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("nodes", _root(), this.nodes.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.nodes.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("nodes", this, this.nodes.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<TrieNode> nodes;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<TrieNode> nodes() { return nodes; }
        public void setNodes(List<TrieNode> _v) { _dirty = true; nodes = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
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

        public U3Le(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public U3Le(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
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
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public int b1() { return b1; }
        public void setB1(int _v) { _dirty = true; b1 = _v; }
        public int b2() { return b2; }
        public void setB2(int _v) { _dirty = true; b2 = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 1- or 2-byte big-endian unsigned varint (bit 7 = 2-byte continuation).
     */
    public static class V15Be extends KaitaiStruct.ReadWrite {
        public static V15Be fromFile(String fileName) throws IOException {
            return new V15Be(new ByteBufferKaitaiStream(fileName));
        }
        public V15Be() {
            this(null, null, null);
        }

        public V15Be(KaitaiStream _io) {
            this(_io, null, null);
        }

        public V15Be(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public V15Be(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            if (b0() >= 128) {
                this.b1 = this._io.readU1();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (b0() >= 128) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            if (b0() >= 128) {
                this._io.writeU1(this.b1);
            }
        }

        public void _check() {
            if (b0() >= 128) {
            }
            _dirty = false;
        }
        private Integer value;
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) ((b0() < 128 ? ((Number) (b0())).longValue() : ((Number) (b0() & 127)).longValue() << 8 | ((Number) (b1())).longValue()))).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private int b0;
        private Integer b1;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public Integer b1() { return b1; }
        public void setB1(Integer _v) { _dirty = true; b1 = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 1-, 2-, or 3-byte big-endian unsigned varint (<128 -> 1B; 128..191 -> 2B; >=192 -> 3B).
     */
    public static class V22Be extends KaitaiStruct.ReadWrite {
        public static V22Be fromFile(String fileName) throws IOException {
            return new V22Be(new ByteBufferKaitaiStream(fileName));
        }
        public V22Be() {
            this(null, null, null);
        }

        public V22Be(KaitaiStream _io) {
            this(_io, null, null);
        }

        public V22Be(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public V22Be(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            if (b0() >= 128) {
                this.b1 = this._io.readU1();
            }
            if (b0() >= 192) {
                this.b2 = this._io.readU1();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (b0() >= 128) {
            }
            if (b0() >= 192) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            if (b0() >= 128) {
                this._io.writeU1(this.b1);
            }
            if (b0() >= 192) {
                this._io.writeU1(this.b2);
            }
        }

        public void _check() {
            if (b0() >= 128) {
            }
            if (b0() >= 192) {
            }
            _dirty = false;
        }
        private Long b1Term;
        public Long b1Term() {
            if (this.b1Term != null)
                return this.b1Term;
            this.b1Term = ((Number) ((b0() >= 128 ? ((Number) (b1())).longValue() : ((long) 0)))).longValue();
            return this.b1Term;
        }
        public void _invalidateB1Term() { this.b1Term = null; }
        private Long b2Term;
        public Long b2Term() {
            if (this.b2Term != null)
                return this.b2Term;
            this.b2Term = ((Number) ((b0() >= 192 ? ((Number) (b2())).longValue() : ((long) 0)))).longValue();
            return this.b2Term;
        }
        public void _invalidateB2Term() { this.b2Term = null; }
        private Long term1;
        public Long term1() {
            if (this.term1 != null)
                return this.term1;
            this.term1 = ((Number) ((b0() < 128 ? ((Number) (b0())).longValue() : ((long) 0)))).longValue();
            return this.term1;
        }
        public void _invalidateTerm1() { this.term1 = null; }
        private Long term2;
        public Long term2() {
            if (this.term2 != null)
                return this.term2;
            this.term2 = ((Number) (( ((b0() >= 128) && (b0() < 192))  ? ((Number) (((Number) (b0() & 63)).longValue() << 8 | b1Term())).longValue() : ((long) 0)))).longValue();
            return this.term2;
        }
        public void _invalidateTerm2() { this.term2 = null; }
        private Long term3;
        public Long term3() {
            if (this.term3 != null)
                return this.term3;
            this.term3 = ((Number) ((b0() >= 192 ? ((Number) ((((Number) (b0() & 63)).longValue() << 16 | b1Term() << 8) | b2Term())).longValue() : ((long) 0)))).longValue();
            return this.term3;
        }
        public void _invalidateTerm3() { this.term3 = null; }
        private Long value;
        public Long value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) (((Number) ((term1() | term2()) | term3())).longValue())).longValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private int b0;
        private Integer b1;
        private Integer b2;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public Integer b1() { return b1; }
        public void setB1(Integer _v) { _dirty = true; b1 = _v; }
        public Integer b2() { return b2; }
        public void setB2(Integer _v) { _dirty = true; b2 = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Generic u16 slot-table page whose slots hold repeat-to-eos v22_be lists.
     * Used by Section 0 Group 4 (nearby city IDs, <=10 per city),
     * Section 0 Group 7 (global display string IDs),
     * Regional Group 6 (name_id delta lists within Group 12),
     * Regional Group 9 (postal Group 7 slot IDs per city),
     * Regional Group 10 (even-tagged postal Group 7 slot IDs per street), and
     * Regional Group 11 (Group 12 name_id lists per street/highway).
     */
    public static class V22ListPage extends KaitaiStruct.ReadWrite {
        public static V22ListPage fromFile(String fileName) throws IOException {
            return new V22ListPage(new ByteBufferKaitaiStream(fileName));
        }
        public V22ListPage() {
            this(null, null, null);
        }

        public V22ListPage(KaitaiStream _io) {
            this(_io, null, null);
        }

        public V22ListPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public V22ListPage(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.firstSlotOffset = this._io.readU2le();
            this.remainingSlotOffsets = new ArrayList<Integer>();
            for (int i = 0; i < recordCount(); i++) {
                this.remainingSlotOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            slots();
            if (this.slots != null) {
                for (int i = 0; i < this.slots.size(); i++) {
                    this.slots.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteSlots = _enabledSlots;
            this._io.writeU2le(this.firstSlotOffset);
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
                this._io.writeU2le(this.remainingSlotOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.remainingSlotOffsets.size() != recordCount())
                throw new ConsistencyError("remaining_slot_offsets", recordCount(), this.remainingSlotOffsets.size());
            for (int i = 0; i < this.remainingSlotOffsets.size(); i++) {
            }
            if (_enabledSlots) {
                if (this.slots.size() != recordCount())
                    throw new ConsistencyError("slots", recordCount(), this.slots.size());
                for (int i = 0; i < this.slots.size(); i++) {
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
                    if (this.slots.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("slots", ((Number) (i)).intValue(), this.slots.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private Integer recordCount;
        public Integer recordCount() {
            if (this.recordCount != null)
                return this.recordCount;
            this.recordCount = ((Number) (((Number) (firstSlotOffset() / 2 - 1)).intValue())).intValue();
            return this.recordCount;
        }
        public void _invalidateRecordCount() { this.recordCount = null; }
        private List<V22ListSlotSlice> slots;
        private boolean _shouldWriteSlots = false;
        private boolean _enabledSlots = true;
        public List<V22ListSlotSlice> slots() {
            if (_shouldWriteSlots)
                _writeSlots();
            if (this.slots != null)
                return this.slots;
            if (!_enabledSlots)
                return null;
            this.slots = new ArrayList<V22ListSlotSlice>();
            for (int i = 0; i < recordCount(); i++) {
                V22ListSlotSlice _t_slots = new V22ListSlotSlice(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            return this.slots;
        }
        public void setSlots(List<V22ListSlotSlice> _v) { _dirty = true; slots = _v; }
        public void setSlots_Enabled(boolean _v) { _dirty = true; _enabledSlots = _v; }

        private void _writeSlots() {
            _shouldWriteSlots = false;
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private int firstSlotOffset;
        private List<Integer> remainingSlotOffsets;
        private AcBin _root;
        private KaitaiStruct.ReadWrite _parent;
        public int firstSlotOffset() { return firstSlotOffset; }
        public void setFirstSlotOffset(int _v) { _dirty = true; firstSlotOffset = _v; }
        public List<Integer> remainingSlotOffsets() { return remainingSlotOffsets; }
        public void setRemainingSlotOffsets(List<Integer> _v) { _dirty = true; remainingSlotOffsets = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    public static class V22ListRecord extends KaitaiStruct.ReadWrite {
        public static V22ListRecord fromFile(String fileName) throws IOException {
            return new V22ListRecord(new ByteBufferKaitaiStream(fileName));
        }
        public V22ListRecord() {
            this(null, null, null);
        }

        public V22ListRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public V22ListRecord(KaitaiStream _io, AcBin.V22ListSlotSlice _parent) {
            this(_io, _parent, null);
        }

        public V22ListRecord(KaitaiStream _io, AcBin.V22ListSlotSlice _parent, AcBin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.values = new ArrayList<V22Be>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    V22Be _t_values = new V22Be(this._io, this, _root);
                    try {
                        _t_values._read();
                    } finally {
                        this.values.add(_t_values);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.values.size(); i++) {
                this.values.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.values.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("values", 0, this._io.size() - this._io.pos());
                this.values.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("values", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.values.size(); i++) {
                if (!Objects.equals(this.values.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("values", _root(), this.values.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.values.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("values", this, this.values.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<V22Be> values;
        private AcBin _root;
        private AcBin.V22ListSlotSlice _parent;
        public List<V22Be> values() { return values; }
        public void setValues(List<V22Be> _v) { _dirty = true; values = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.V22ListSlotSlice _parent() { return _parent; }
        public void set_parent(AcBin.V22ListSlotSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class V22ListSlotSlice extends KaitaiStruct.ReadWrite {
        public V22ListSlotSlice(int idx) {
            this(null, null, null, idx);
        }

        public V22ListSlotSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public V22ListSlotSlice(KaitaiStream _io, AcBin.V22ListPage _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public V22ListSlotSlice(KaitaiStream _io, AcBin.V22ListPage _parent, AcBin _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            record();
            if (this.record != null) {
                this.record._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecord = _enabledRecord;
        }

        public void _check() {
            if (_enabledRecord) {
                if (!Objects.equals(this.record._root(), _root()))
                    throw new ConsistencyError("record", _root(), this.record._root());
                if (!Objects.equals(this.record._parent(), this))
                    throw new ConsistencyError("record", this, this.record._parent());
            }
            _dirty = false;
        }
        private Long endOff;
        public Long endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().remainingSlotOffsets().get(((Number) (idx())).intValue()))).longValue())).longValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private V22ListRecord record;
        private boolean _shouldWriteRecord = false;
        private boolean _enabledRecord = true;
        public V22ListRecord record() {
            if (_shouldWriteRecord)
                _writeRecord();
            if (this.record != null)
                return this.record;
            if (!_enabledRecord)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_record = io.readBytes(endOff() - startOff());
            KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(this._raw_record);
            this.record = new V22ListRecord(_io__raw_record, this, _root);
            this.record._read();
            io.seek(_pos);
            return this.record;
        }
        public void setRecord(V22ListRecord _v) { _dirty = true; record = _v; }
        public void setRecord_Enabled(boolean _v) { _dirty = true; _enabledRecord = _v; }

        private void _writeRecord() {
            _shouldWriteRecord = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(startOff());
            final KaitaiStream _io__raw_record = new ByteBufferKaitaiStream(endOff() - startOff());
            io.addChildStream(_io__raw_record);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (endOff() - startOff()));
                final V22ListSlotSlice _this = this;
                _io__raw_record.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_record = _io__raw_record.toByteArray();
                        if (_this._raw_record.length != endOff() - startOff())
                            throw new ConsistencyError("raw(record)", endOff() - startOff(), _this._raw_record.length);
                        parent.writeBytes(_this._raw_record);
                    }
                });
            }
            this.record._write_Seq(_io__raw_record);
            io.seek(_pos);
        }
        private Long startOff;
        public Long startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) ((idx() == 0 ? ((Number) (_parent().firstSlotOffset())).longValue() : ((Number) (_parent().remainingSlotOffsets().get(((Number) (idx() - 1)).intValue()))).longValue()))).longValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private AcBin _root;
        private AcBin.V22ListPage _parent;
        private byte[] _raw_record;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public AcBin _root() { return _root; }
        public void set_root(AcBin _v) { _dirty = true; _root = _v; }
        public AcBin.V22ListPage _parent() { return _parent; }
        public void set_parent(AcBin.V22ListPage _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_record() { return _raw_record; }
        public void set_raw_Record(byte[] _v) { _dirty = true; _raw_record = _v; }
    }
    private FileHeader header;
    private List<SectionEntry> sectionTable;
    private AcBin _root;
    private KaitaiStruct.ReadWrite _parent;
    public FileHeader header() { return header; }
    public void setHeader(FileHeader _v) { _dirty = true; header = _v; }
    public List<SectionEntry> sectionTable() { return sectionTable; }
    public void setSectionTable(List<SectionEntry> _v) { _dirty = true; sectionTable = _v; }
    public AcBin _root() { return _root; }
    public void set_root(AcBin _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
