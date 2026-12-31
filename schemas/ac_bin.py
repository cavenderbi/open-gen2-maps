# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO
import zlib


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class AcBin(KaitaiStruct):
    """Address-coding container and confirmed section/page/city/street/postal/trie
    structures consumed by NavMapPluginMyGlobal.dll and NavMapPluginMyEarly.dll.
    Verified against nav-a4-card, nav-a12-card, nav-f11-card, and nav-k8-card.
    Notes:
    - Header (28 bytes): magic 0xabf7d712, version 2.11, section_count (<=254),
      total_records, flags (bit 4..5 admin_levels, bit 6 word_prefix, bit 7
      filter_extra_records, bit 8 full_32bit_section_offsets; bits 0..3
      [0x0003 on all 4 cards] and bits 9..15 [0] have no reader in
      NavMapPluginMyGlobal.dll).
    - Each section begins with a 12-byte header (packed index+count, payload
      CRC-32, city_id_base), followed by 13 group descriptors (section 0) or
      24 group descriptors (sections >= 1), followed by (page_count + 1)
      8-byte page index entries where the final uncounted entry is the
      terminal pair (section_byte_size, 0). Section table raw_offset bit 31
      is 0 on all sections across all 4 cards.
    - Section 0 groups:
        0: country_table_page — Country records (12B fixed)
        1: state_table_page — State records (24B fixed)
        2: city_slot_page — City slot pages (3B cluster_base + u16 slot offsets +
           13/15B city records + u16 cluster deltas)
        3: cluster_directory_page — Cluster directory pages (3B city_delta_base +
           u16 slot offsets + 8B header + u16 city deltas)
        4: v22_list_page — Nearby city IDs per city (<=10 v22_be IDs/slot)
        5: (Empty on all 4 cards; NavMapPluginMyGlobal.dll FUN_105710cc reads
           flat sorted 4-byte <u16 key_city_id, u16 val_city_id> pairs via
           sec0_group5_pair_page; NavMapPluginMyEarly.dll 0x1009d5bc reads slotted
           1B length-prefixed UTF-8 strings)
        6: global_dictionary_page — Fragment/synonym dictionary (14-bit ranged
           Pascal UTF-8 aliases + 2-bit slot tags)
        7: v22_list_page — Global name lists (v22_be group 8 string IDs)
        8: global_display_string_page — Global display strings (u1 language + UTF-8)
        9/10/11: admin_directory_page — Country/State/City directory rows (8B <iI>
           pointing to group 12)
        12: trie_page — Breadth-first admin/city search trie pages
    - Regional (section >= 1) groups:
        0: regional_street_page — Street records (12B header + u16 slot offsets +
           flags/cluster_delta/v22_be name_list_delta/optional u16 house_list)
        1: regional_highway_index_page — Major roads/highways (flat u4[] Group 11
           name_list_ids)
        2: regional_map_ref_page — Map-reader reference runs (u4 first_word +
           u1 count + u4[] second_words)
        3: regional_intersection_page — Street intersections (v22_be street_delta +
           u3_le point_id)
        4: regional_highway_exit_page — Highway exits indexed by (grp1_idx<<1)|dir
           (20B anchor + delta records; read by NavMapPluginMyEarly.dll, absent
           from NavMapPluginMyGlobal.dll)
        5: regional_name_streets_page — Group 12 name -> street_id list
           (v15_be distinct_city_count + v22_be[] street_id_deltas)
        6: v22_list_page — Name variant lists (v22_be[] Group 12 name_id deltas)
        7: regional_postal_page — Postal/ZIP codes + city ID lists
        8: regional_sub_postal_page — Split sub-postcodes (F11 only: u16 Group 7
           slot + suffix + v22_be[] street_id_deltas)
        9: v22_list_page — City -> postal Group 7 slot IDs (v22_be[])
        10: v22_list_page — Street -> even-tagged postal Group 7 slot IDs (v22_be[])
        11: v22_list_page — Street/highway -> Group 12 name_id lists (v22_be[])
        12: regional_name_page — Regional street names + trailing local token table
        13: (Empty on all 4 cards; NavMapPluginMyGlobal.dll FUN_10571af4 reads
           slotted 14-byte house-point entries via regional_house_point_page
           only when names_per_record == 4; NavMapPluginMyEarly.dll 0x1009e88c
           uses bit-15 range deltas)
        14/15: regional_street_point_page — City/Postal street -> intersection
           point runs (scope_id, high_name_bucket, count, (u3 name_id, u3 point_id)[])
        16: regional_coordinate_page — Intersection coordinates ((s2, s2, u2 count) +
           24-bit 12/12-bit delta coordinates * 2 ticks)
        17: regional_phoneme_page — ASR phoneme strings (ASCII[3] lang + u1 len + bytes;
           read in NavMapPluginMyGlobal.dll 0x10575ebc via 0x1057f37c -> 0x10569f90;
           absent from NavMapPluginMyEarly.dll)
        18/19/20/21: admin_directory_page — City/Postal/Street/Cluster search trie
           directories (8B <iI> pointing to group 23)
        22: paired_directory_page — Paired (city+postal) trie directory (12B <iiI>
           pointing to group 23)
        23: trie_page — Breadth-first regional search trie pages
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(AcBin, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.header = AcBin.FileHeader(self._io, self, self._root)
        self.section_table = []
        for i in range(self.header.section_count):
            self.section_table.append(AcBin.SectionEntry(i, self._io, self, self._root))



    def _fetch_instances(self):
        pass
        self.header._fetch_instances()
        for i in range(len(self.section_table)):
            pass
            self.section_table[i]._fetch_instances()


    class AdminDirectoryPage(KaitaiStruct):
        """Section 0 Group 9/10/11 directory mapping parent admin IDs to Group 12 trie pages."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.AdminDirectoryPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.rows = []
            i = 0
            while not self._io.is_eof():
                self.rows.append(AcBin.AdminDirectoryRow(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.rows)):
                pass
                self.rows[i]._fetch_instances()



    class AdminDirectoryRow(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.AdminDirectoryRow, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.parent_id = self._io.read_s4le()
            self.packed = self._io.read_u4le()


        def _fetch_instances(self):
            pass

        @property
        def kind(self):
            if hasattr(self, '_m_kind'):
                return self._m_kind

            self._m_kind = (self.packed & 127)
            return getattr(self, '_m_kind', None)

        @property
        def language(self):
            if hasattr(self, '_m_language'):
                return self._m_language

            self._m_language = (self.packed >> 7 & 255)
            return getattr(self, '_m_language', None)

        @property
        def relative_page(self):
            if hasattr(self, '_m_relative_page'):
                return self._m_relative_page

            self._m_relative_page = (self.packed >> 15 & 131071)
            return getattr(self, '_m_relative_page', None)


    class CityRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.CityRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.lead = self._io.read_u2le()
            if self.has_optional:
                pass
                self.optional_u16 = self._io.read_u2le()

            self.name_list_id = AcBin.U3Le(self._io, self, self._root)
            self.lat_raw = self._io.read_s4le()
            self.lon_raw = self._io.read_s4le()
            self.cluster_deltas = []
            i = 0
            while not self._io.is_eof():
                self.cluster_deltas.append(self._io.read_u2le())
                i += 1



        def _fetch_instances(self):
            pass
            if self.has_optional:
                pass

            self.name_list_id._fetch_instances()
            for i in range(len(self.cluster_deltas)):
                pass


        @property
        def flag_bit15(self):
            if hasattr(self, '_m_flag_bit15'):
                return self._m_flag_bit15

            self._m_flag_bit15 = (self.lead >> 15 & 1)
            return getattr(self, '_m_flag_bit15', None)

        @property
        def has_optional(self):
            if hasattr(self, '_m_has_optional'):
                return self._m_has_optional

            self._m_has_optional = self.lead & 16384 != 0
            return getattr(self, '_m_has_optional', None)

        @property
        def state_id(self):
            if hasattr(self, '_m_state_id'):
                return self._m_state_id

            self._m_state_id = (self.lead & 16383)
            return getattr(self, '_m_state_id', None)

        @property
        def word0(self):
            """FUN_1056eebc out[0]."""
            if hasattr(self, '_m_word0'):
                return self._m_word0

            self._m_word0 = ((self.lead >> 15 | (self.lead >> 14 & 1) << 1) | (self.lead & 16383) << 2)
            return getattr(self, '_m_word0', None)

        @property
        def word1(self):
            """FUN_1056eebc out[1]."""
            if hasattr(self, '_m_word1'):
                return self._m_word1

            self._m_word1 = (self.optional_u16 if self.has_optional else 4294967295)
            return getattr(self, '_m_word1', None)


    class CitySlotPage(KaitaiStruct):
        """Section 0 Group 2 decompressed page (FUN_1056eebc / FUN_10570dd0).
        Begins with a 3-byte cluster_base, followed by (record_count + 1) u16
        slot offsets relative to offset 3, then 13/15-byte city records with
        trailing u16 cluster deltas.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.CitySlotPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.cluster_base = AcBin.U3Le(self._io, self, self._root)
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            self.cluster_base._fetch_instances()
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.CitySlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class CitySlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.CitySlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = 3 + self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.CityRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = 3 + (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class ClusterDirectoryPage(KaitaiStruct):
        """Section 0 Group 3: 3-byte city_delta_base + u16 slot offsets + cluster records."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.ClusterDirectoryPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.city_delta_base = AcBin.U3Le(self._io, self, self._root)
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            self.city_delta_base._fetch_instances()
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.ClusterSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class ClusterRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.ClusterRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.state_id = self._io.read_u2le()
            self.first_street = AcBin.U3Le(self._io, self, self._root)
            self.last_street = AcBin.U3Le(self._io, self, self._root)
            self.city_deltas = []
            i = 0
            while not self._io.is_eof():
                self.city_deltas.append(self._io.read_u2le())
                i += 1



        def _fetch_instances(self):
            pass
            self.first_street._fetch_instances()
            self.last_street._fetch_instances()
            for i in range(len(self.city_deltas)):
                pass



    class ClusterSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.ClusterSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = 3 + self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.ClusterRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = 3 + (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class CoordinateDelta(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.CoordinateDelta, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.raw = AcBin.U3Le(self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.raw._fetch_instances()

        @property
        def lat_delta(self):
            if hasattr(self, '_m_lat_delta'):
                return self._m_lat_delta

            self._m_lat_delta = (self.raw.value & 4095)
            return getattr(self, '_m_lat_delta', None)

        @property
        def lon_delta(self):
            if hasattr(self, '_m_lon_delta'):
                return self._m_lon_delta

            self._m_lon_delta = (self.raw.value >> 12 & 4095)
            return getattr(self, '_m_lon_delta', None)


    class CoordinateRun(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.CoordinateRun, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.lon_base = self._io.read_s2le()
            self.lat_base = self._io.read_s2le()
            self.point_count = self._io.read_u2le()
            self.points = []
            for i in range(self.point_count):
                self.points.append(AcBin.CoordinateDelta(self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.points)):
                pass
                self.points[i]._fetch_instances()



    class CountryRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.CountryRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.name_list_id = self._io.read_u4le()
            self.first_state = self._io.read_u2le()
            self.last_state = self._io.read_u2le()
            self.iso_code = (self._io.read_bytes(4)).decode(u"ASCII")


        def _fetch_instances(self):
            pass


    class CountryTablePage(KaitaiStruct):
        """Section 0 Group 0 decompressed/raw page (12-byte country records)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.CountryTablePage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.entries = []
            i = 0
            while not self._io.is_eof():
                self.entries.append(AcBin.CountryRecord(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class DictionaryRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.DictionaryRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.aliases = []
            i = 0
            while not self._io.is_eof():
                self.aliases.append(AcBin.PascalUtf8String(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.aliases)):
                pass
                self.aliases[i]._fetch_instances()



    class DictionarySlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.DictionarySlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = (self._parent.remaining_offsets_raw[self.idx] & 16383)
            return getattr(self, '_m_end_off', None)

        @property
        def flags(self):
            if hasattr(self, '_m_flags'):
                return self._m_flags

            self._m_flags = (self.raw_start >> 14 & 3)
            return getattr(self, '_m_flags', None)

        @property
        def raw_start(self):
            if hasattr(self, '_m_raw_start'):
                return self._m_raw_start

            self._m_raw_start = (self._parent.first_offset_raw if self.idx == 0 else self._parent.remaining_offsets_raw[self.idx - 1])
            return getattr(self, '_m_raw_start', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.DictionaryRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self.raw_start & 16383)
            return getattr(self, '_m_start_off', None)


    class DisplayStringSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.DisplayStringSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.GlobalDisplayStringRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class FileHeader(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.FileHeader, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.magic = self._io.read_u4le()
            self.flags = self._io.read_u2le()
            self.names_per_record = self._io.read_u2le()
            self.packed_counts = self._io.read_u4le()
            self.version_major = self._io.read_u2le()
            self.version_minor = self._io.read_u2le()
            self.build_stamp = self._io.read_u4le()
            self.file_size = self._io.read_u4le()
            self.reserved = self._io.read_u4le()


        def _fetch_instances(self):
            pass

        @property
        def admin_levels(self):
            """Administrative levels above street (2=state+city on A4/A12/K8; 1=country on F11)."""
            if hasattr(self, '_m_admin_levels'):
                return self._m_admin_levels

            self._m_admin_levels = (self.flags >> 4 & 3)
            return getattr(self, '_m_admin_levels', None)

        @property
        def filter_extra_records(self):
            """Bit 7: filter out records carrying the optional u16 field."""
            if hasattr(self, '_m_filter_extra_records'):
                return self._m_filter_extra_records

            self._m_filter_extra_records = self.flags & 128 != 0
            return getattr(self, '_m_filter_extra_records', None)

        @property
        def full_32bit_section_offsets(self):
            """Bit 8: if false, mask section offsets with 0x7fffffff."""
            if hasattr(self, '_m_full_32bit_section_offsets'):
                return self._m_full_32bit_section_offsets

            self._m_full_32bit_section_offsets = self.flags & 256 != 0
            return getattr(self, '_m_full_32bit_section_offsets', None)

        @property
        def section_count(self):
            if hasattr(self, '_m_section_count'):
                return self._m_section_count

            self._m_section_count = (self.packed_counts & 255)
            return getattr(self, '_m_section_count', None)

        @property
        def total_records(self):
            if hasattr(self, '_m_total_records'):
                return self._m_total_records

            self._m_total_records = (self.packed_counts >> 8 & 16777215)
            return getattr(self, '_m_total_records', None)

        @property
        def unexplained_low_bits(self):
            if hasattr(self, '_m_unexplained_low_bits'):
                return self._m_unexplained_low_bits

            self._m_unexplained_low_bits = (self.flags & 3)
            return getattr(self, '_m_unexplained_low_bits', None)

        @property
        def word_prefix(self):
            """Bit 6: word-prefix index (must match Services/AC/WordPrefix@num)."""
            if hasattr(self, '_m_word_prefix'):
                return self._m_word_prefix

            self._m_word_prefix = self.flags & 64 != 0
            return getattr(self, '_m_word_prefix', None)


    class GlobalDictionaryPage(KaitaiStruct):
        """Section 0 Group 6: tagged u16 slot offsets (bits 14..15 flags) + length-prefixed UTF-8 alias runs."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.GlobalDictionaryPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_offset_raw = self._io.read_u2le()
            self.remaining_offsets_raw = []
            for i in range(self.record_count):
                self.remaining_offsets_raw.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_offsets_raw)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def first_offset(self):
            if hasattr(self, '_m_first_offset'):
                return self._m_first_offset

            self._m_first_offset = (self.first_offset_raw & 16383)
            return getattr(self, '_m_first_offset', None)

        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.DictionarySlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class GlobalDisplayStringPage(KaitaiStruct):
        """Section 0 Group 8: u16 slot offsets + (u1 language, UTF-8 text)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.GlobalDisplayStringPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.DisplayStringSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class GlobalDisplayStringRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.GlobalDisplayStringRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.language = self._io.read_u1()
            self.text = (self._io.read_bytes_full()).decode(u"UTF-8")


        def _fetch_instances(self):
            pass


    class GroupEntry(KaitaiStruct):
        def __init__(self, group_idx, _io, _parent=None, _root=None):
            super(AcBin.GroupEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.group_idx = group_idx
            self._read()

        def _read(self):
            self.raw = self._io.read_u4le()


        def _fetch_instances(self):
            pass

        @property
        def is_empty(self):
            if hasattr(self, '_m_is_empty'):
                return self._m_is_empty

            self._m_is_empty = self.raw & 4294934528 == 0
            return getattr(self, '_m_is_empty', None)

        @property
        def page_count_raw(self):
            """17-bit page count; wraps mod 131072 when a section exceeds 131071 pages (e.g. F11 sec 39 grp 23)."""
            if hasattr(self, '_m_page_count_raw'):
                return self._m_page_count_raw

            self._m_page_count_raw = (self.raw >> 15 & 131071)
            return getattr(self, '_m_page_count_raw', None)

        @property
        def start_page(self):
            if hasattr(self, '_m_start_page'):
                return self._m_start_page

            self._m_start_page = (self.raw & 32767)
            return getattr(self, '_m_start_page', None)


    class HighwayExitAnchor(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.HighwayExitAnchor, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.city_id = AcBin.U3Le(self._io, self, self._root)
            self.direction = self._io.read_u1()
            self.name_list_id = self._io.read_u4le()
            self.number_list_id = self._io.read_u4le()
            self.lon_raw = self._io.read_s4le()
            self.lat_raw = self._io.read_s4le()


        def _fetch_instances(self):
            pass
            self.city_id._fetch_instances()


    class HighwayExitDelta(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.HighwayExitDelta, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.flags = self._io.read_u1()
            self.city_delta = AcBin.V22Be(self._io, self, self._root)
            self.name_list_delta = AcBin.V22Be(self._io, self, self._root)
            self.number_list_delta = AcBin.V22Be(self._io, self, self._root)
            self.lon_delta = AcBin.V22Be(self._io, self, self._root)
            self.lat_delta = AcBin.V22Be(self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.city_delta._fetch_instances()
            self.name_list_delta._fetch_instances()
            self.number_list_delta._fetch_instances()
            self.lon_delta._fetch_instances()
            self.lat_delta._fetch_instances()

        @property
        def direction(self):
            if hasattr(self, '_m_direction'):
                return self._m_direction

            self._m_direction = (self.flags & 1)
            return getattr(self, '_m_direction', None)

        @property
        def neg_city(self):
            if hasattr(self, '_m_neg_city'):
                return self._m_neg_city

            self._m_neg_city = self.flags & 2 != 0
            return getattr(self, '_m_neg_city', None)

        @property
        def neg_lat(self):
            if hasattr(self, '_m_neg_lat'):
                return self._m_neg_lat

            self._m_neg_lat = self.flags & 32 != 0
            return getattr(self, '_m_neg_lat', None)

        @property
        def neg_lon(self):
            if hasattr(self, '_m_neg_lon'):
                return self._m_neg_lon

            self._m_neg_lon = self.flags & 16 != 0
            return getattr(self, '_m_neg_lon', None)

        @property
        def neg_name_list(self):
            if hasattr(self, '_m_neg_name_list'):
                return self._m_neg_name_list

            self._m_neg_name_list = self.flags & 4 != 0
            return getattr(self, '_m_neg_name_list', None)

        @property
        def neg_number_list(self):
            if hasattr(self, '_m_neg_number_list'):
                return self._m_neg_number_list

            self._m_neg_number_list = self.flags & 8 != 0
            return getattr(self, '_m_neg_number_list', None)


    class HighwayExitSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.HighwayExitSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalHighwayExitRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class HousePointEntry(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.HousePointEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.house_num = self._io.read_u2le()
            self.unused = self._io.read_u4le()
            self.coord_x = self._io.read_s4le()
            self.coord_y = self._io.read_s4le()


        def _fetch_instances(self):
            pass


    class HousePointSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.HousePointSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalHousePointRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class IntersectionLink(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.IntersectionLink, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.street_delta = AcBin.V22Be(self._io, self, self._root)
            self.point_id = AcBin.U3Le(self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.street_delta._fetch_instances()
            self.point_id._fetch_instances()


    class IntersectionSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.IntersectionSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalIntersectionRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class MapRefRun(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.MapRefRun, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_word = self._io.read_u4le()
            self.second_count = self._io.read_u1()
            self.second_words = []
            for i in range(self.second_count):
                self.second_words.append(self._io.read_u4le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.second_words)):
                pass



    class MapRefSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.MapRefSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalMapRefRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class NameStreetsSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.NameStreetsSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalNameStreetsRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class PageEnvelope(KaitaiStruct):
        def __init__(self, is_compressed, _io, _parent=None, _root=None):
            super(AcBin.PageEnvelope, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.is_compressed = is_compressed
            self._read()

        def _read(self):
            if self.is_compressed:
                pass
                self.decompressed_size_u3 = AcBin.U3Le(self._io, self, self._root)

            if self.is_compressed:
                pass
                self._raw_zlib_body = self._io.read_bytes_full()
                self.zlib_body = zlib.decompress(self._raw_zlib_body)

            if (not (self.is_compressed)):
                pass
                self.raw_body = self._io.read_bytes_full()



        def _fetch_instances(self):
            pass
            if self.is_compressed:
                pass
                self.decompressed_size_u3._fetch_instances()

            if self.is_compressed:
                pass

            if (not (self.is_compressed)):
                pass


        @property
        def expected_size(self):
            if hasattr(self, '_m_expected_size'):
                return self._m_expected_size

            self._m_expected_size = (self.decompressed_size_u3.value if self.is_compressed else self._io.size())
            return getattr(self, '_m_expected_size', None)

        @property
        def payload(self):
            if hasattr(self, '_m_payload'):
                return self._m_payload

            self._m_payload = (self.zlib_body if self.is_compressed else self.raw_body)
            return getattr(self, '_m_payload', None)


    class PageIndexEntry(KaitaiStruct):
        def __init__(self, sec_base, page_idx, _io, _parent=None, _root=None):
            super(AcBin.PageIndexEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.sec_base = sec_base
            self.page_idx = page_idx
            self._read()

        def _read(self):
            self.encoded_offset = self._io.read_u4le()
            self.logical_bound = self._io.read_u4le()


        def _fetch_instances(self):
            pass
            _ = self.page
            if hasattr(self, '_m_page'):
                pass
                self._m_page._fetch_instances()


        @property
        def abs_offset(self):
            if hasattr(self, '_m_abs_offset'):
                return self._m_abs_offset

            self._m_abs_offset = self.sec_base + self.rel_offset
            return getattr(self, '_m_abs_offset', None)

        @property
        def is_compressed(self):
            if hasattr(self, '_m_is_compressed'):
                return self._m_is_compressed

            self._m_is_compressed = self.encoded_offset & 2147483648 != 0
            return getattr(self, '_m_is_compressed', None)

        @property
        def next_rel_offset(self):
            if hasattr(self, '_m_next_rel_offset'):
                return self._m_next_rel_offset

            self._m_next_rel_offset = (self._parent.page_index[self.page_idx + 1].rel_offset if self.page_idx + 1 < self._parent.declared_page_count else self._parent.terminal_entry.section_byte_size)
            return getattr(self, '_m_next_rel_offset', None)

        @property
        def page(self):
            if hasattr(self, '_m_page'):
                return self._m_page

            io = self._root._io
            _pos = io.pos()
            io.seek(self.abs_offset)
            self._raw__m_page = io.read_bytes(self.stored_size)
            _io__raw__m_page = KaitaiStream(BytesIO(self._raw__m_page))
            self._m_page = AcBin.PageEnvelope(self.is_compressed, _io__raw__m_page, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_page', None)

        @property
        def rel_offset(self):
            if hasattr(self, '_m_rel_offset'):
                return self._m_rel_offset

            self._m_rel_offset = (self.encoded_offset & 2147483647)
            return getattr(self, '_m_rel_offset', None)

        @property
        def stored_size(self):
            if hasattr(self, '_m_stored_size'):
                return self._m_stored_size

            self._m_stored_size = (self.next_rel_offset - self.rel_offset)
            return getattr(self, '_m_stored_size', None)


    class PairedDirectoryPage(KaitaiStruct):
        """Section >= 1 Group 22 (city+postal paired trie directory); shares packed field layout with Group 18..21 admin_directory_page."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.PairedDirectoryPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.rows = []
            i = 0
            while not self._io.is_eof():
                self.rows.append(AcBin.PairedDirectoryRow(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.rows)):
                pass
                self.rows[i]._fetch_instances()



    class PairedDirectoryRow(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.PairedDirectoryRow, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.scope_a = self._io.read_s4le()
            self.scope_b = self._io.read_s4le()
            self.packed = self._io.read_u4le()


        def _fetch_instances(self):
            pass

        @property
        def kind(self):
            if hasattr(self, '_m_kind'):
                return self._m_kind

            self._m_kind = (self.packed & 127)
            return getattr(self, '_m_kind', None)

        @property
        def language(self):
            if hasattr(self, '_m_language'):
                return self._m_language

            self._m_language = (self.packed >> 7 & 255)
            return getattr(self, '_m_language', None)

        @property
        def relative_page(self):
            if hasattr(self, '_m_relative_page'):
                return self._m_relative_page

            self._m_relative_page = (self.packed >> 15 & 131071)
            return getattr(self, '_m_relative_page', None)


    class PascalUtf8String(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.PascalUtf8String, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.len = self._io.read_u1()
            self.text = (self._io.read_bytes(self.len)).decode(u"UTF-8")


        def _fetch_instances(self):
            pass


    class PhonemeEntry(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.PhonemeEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.language_code = (self._io.read_bytes(3)).decode(u"ASCII")
            self.phoneme_len = self._io.read_u1()
            self.phoneme_bytes = self._io.read_bytes(self.phoneme_len)


        def _fetch_instances(self):
            pass


    class PhonemeSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.PhonemeSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalPhonemeRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class PostalSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.PostalSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalPostalRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class RegionalCoordinatePage(KaitaiStruct):
        """Section >= 1 Group 16: runs of (lon_base, lat_base, point_count) with 24-bit packed 12/12-bit coordinate deltas (* 2 ticks)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalCoordinatePage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.runs = []
            i = 0
            while not self._io.is_eof():
                self.runs.append(AcBin.CoordinateRun(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.runs)):
                pass
                self.runs[i]._fetch_instances()



    class RegionalHighwayExitPage(KaitaiStruct):
        """Section >= 1 Group 4: u16 slot offsets + optional highway exit lists indexed by (group1_idx << 1) | dir."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalHighwayExitPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.HighwayExitSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalHighwayExitRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalHighwayExitRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            if self._io.size() > 0:
                pass
                self.anchor = AcBin.HighwayExitAnchor(self._io, self, self._root)

            if self._io.size() > 0:
                pass
                self.deltas = []
                i = 0
                while not self._io.is_eof():
                    self.deltas.append(AcBin.HighwayExitDelta(self._io, self, self._root))
                    i += 1




        def _fetch_instances(self):
            pass
            if self._io.size() > 0:
                pass
                self.anchor._fetch_instances()

            if self._io.size() > 0:
                pass
                for i in range(len(self.deltas)):
                    pass
                    self.deltas[i]._fetch_instances()




    class RegionalHighwayIndexPage(KaitaiStruct):
        """Section >= 1 Group 1: flat u4 array of regional Group 11 name_list_id values for major roads/highways."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalHighwayIndexPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.name_list_ids = []
            i = 0
            while not self._io.is_eof():
                self.name_list_ids.append(self._io.read_u4le())
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.name_list_ids)):
                pass



    class RegionalHousePointPage(KaitaiStruct):
        """Section >= 1 Group 13 (empty on all 4 golden cards): u16 slot offsets indexed by
        Regional Group 0 house_list_id (when street flags & 0x02 != 0).
        NavMapPluginMyGlobal.dll FUN_10571af4 (called at 0x1057e5a0 only when
        names_per_record == 4) reads 14-byte records (u2 house_num, 4 skipped bytes,
        s4 coord_x, s4 coord_y) and matches exact or closest same-parity house_num.
        NavMapPluginMyEarly.dll 0x1009e88c (also gated on names_per_record == 4) uses
        u2 start_raw (bit 15 enables u1 range_delta), 4 skipped bytes, s4 coord_x, s4 coord_y.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalHousePointPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.HousePointSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalHousePointRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalHousePointRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.entries = []
            i = 0
            while not self._io.is_eof():
                self.entries.append(AcBin.HousePointEntry(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class RegionalIntersectionPage(KaitaiStruct):
        """Section >= 1 Group 3: u16 slot offsets + (v22_be street_delta, u3_le point_id) links."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalIntersectionPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.IntersectionSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalIntersectionRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalIntersectionRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.links = []
            i = 0
            while not self._io.is_eof():
                self.links.append(AcBin.IntersectionLink(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.links)):
                pass
                self.links[i]._fetch_instances()



    class RegionalMapRefPage(KaitaiStruct):
        """Section >= 1 Group 2: u16 slot offsets + map-reader key runs.
        FUN_10570168 + 0x1058ca4c emit (first_word, second_word) pairs unpacked by
        0x1039ff18 into lmore_data keys: rec_idx = first_word >> 8, family =
        first_word & 0xf, selector = second_word & 0x3ff, ordinal = (second_word >> 10) & 0x3ff,
        dir = (second_word >> 20) & 1, cat_idx = (second_word >> 21) & 0x7ff.
        0x10593b00 queries 0x103a53a4 (%LS/%LE/%RS/%RE) and 0x103973ec geometry.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalMapRefPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.MapRefSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalMapRefRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalMapRefRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.runs = []
            i = 0
            while not self._io.is_eof():
                self.runs.append(AcBin.MapRefRun(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.runs)):
                pass
                self.runs[i]._fetch_instances()



    class RegionalNamePage(KaitaiStruct):
        """Section >= 1 Group 12: tagged u16 name offsets (14-bit offset + bit 15 variant_family flag) + trailing token table."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalNamePage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_offset_raw = self._io.read_u2le()
            self.remaining_offsets_raw = []
            for i in range(self.record_count):
                self.remaining_offsets_raw.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_offsets_raw)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()


            _ = self.token_table
            if hasattr(self, '_m_token_table'):
                pass
                self._m_token_table._fetch_instances()


        @property
        def first_offset(self):
            if hasattr(self, '_m_first_offset'):
                return self._m_first_offset

            self._m_first_offset = (self.first_offset_raw & 16383)
            return getattr(self, '_m_first_offset', None)

        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.RegionalNameSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)

        @property
        def token_table(self):
            if hasattr(self, '_m_token_table'):
                return self._m_token_table

            io = self._io
            _pos = io.pos()
            io.seek(self.token_table_offset)
            self._raw__m_token_table = io.read_bytes(self._io.size() - self.token_table_offset)
            _io__raw__m_token_table = KaitaiStream(BytesIO(self._raw__m_token_table))
            self._m_token_table = AcBin.RegionalTokenTable(_io__raw__m_token_table, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_token_table', None)

        @property
        def token_table_offset(self):
            if hasattr(self, '_m_token_table_offset'):
                return self._m_token_table_offset

            self._m_token_table_offset = (self.remaining_offsets_raw[self.record_count - 1] & 16383)
            return getattr(self, '_m_token_table_offset', None)


    class RegionalNameRecord(KaitaiStruct):
        def __init__(self, has_variant_family, _io, _parent=None, _root=None):
            super(AcBin.RegionalNameRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.has_variant_family = has_variant_family
            self._read()

        def _read(self):
            self.language = self._io.read_u1()
            if self.has_variant_family:
                pass
                self.variant_family = AcBin.V22Be(self._io, self, self._root)

            self.token_ids = []
            i = 0
            while not self._io.is_eof():
                self.token_ids.append(AcBin.V15Be(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            if self.has_variant_family:
                pass
                self.variant_family._fetch_instances()

            for i in range(len(self.token_ids)):
                pass
                self.token_ids[i]._fetch_instances()



    class RegionalNameSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.RegionalNameSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = (self._parent.remaining_offsets_raw[self.idx] & 16383)
            return getattr(self, '_m_end_off', None)

        @property
        def has_variant_family(self):
            if hasattr(self, '_m_has_variant_family'):
                return self._m_has_variant_family

            self._m_has_variant_family = self.raw_start & 32768 != 0
            return getattr(self, '_m_has_variant_family', None)

        @property
        def raw_start(self):
            if hasattr(self, '_m_raw_start'):
                return self._m_raw_start

            self._m_raw_start = (self._parent.first_offset_raw if self.idx == 0 else self._parent.remaining_offsets_raw[self.idx - 1])
            return getattr(self, '_m_raw_start', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalNameRecord(self.has_variant_family, _io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self.raw_start & 16383)
            return getattr(self, '_m_start_off', None)


    class RegionalNameStreetsPage(KaitaiStruct):
        """Section >= 1 Group 5: u16 slot offsets + (v15_be distinct_city_count, v22_be[] street_id_deltas)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalNameStreetsPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.NameStreetsSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalNameStreetsRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalNameStreetsRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.distinct_city_count = AcBin.V15Be(self._io, self, self._root)
            self.street_id_deltas = []
            i = 0
            while not self._io.is_eof():
                self.street_id_deltas.append(AcBin.V22Be(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            self.distinct_city_count._fetch_instances()
            for i in range(len(self.street_id_deltas)):
                pass
                self.street_id_deltas[i]._fetch_instances()



    class RegionalPhonemePage(KaitaiStruct):
        """Section >= 1 Group 17: u16 slot offsets + (ASCII[3] language_code, u1 phoneme_len, phoneme_bytes) runs. Read in NavMapPluginMyGlobal.dll 0x10575ebc (called by 0x1057f37c -> 0x10569f90); absent from NavMapPluginMyEarly.dll."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalPhonemePage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.PhonemeSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalPhonemeRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalPhonemeRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.entries = []
            i = 0
            while not self._io.is_eof():
                self.entries.append(AcBin.PhonemeEntry(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class RegionalPostalPage(KaitaiStruct):
        """Section >= 1 Group 7: u16 slot offsets + regional postal codes and city ID lists."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalPostalPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.PostalSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalPostalRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalPostalRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.flags_and_len = self._io.read_u1()
            self.code = (self._io.read_bytes(self.code_len)).decode(u"ASCII")
            self.city_ids = []
            i = 0
            while not self._io.is_eof():
                self.city_ids.append(AcBin.V22Be(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.city_ids)):
                pass
                self.city_ids[i]._fetch_instances()


        @property
        def code_len(self):
            if hasattr(self, '_m_code_len'):
                return self._m_code_len

            self._m_code_len = (self.flags_and_len & 127)
            return getattr(self, '_m_code_len', None)

        @property
        def filtered_city_choice(self):
            if hasattr(self, '_m_filtered_city_choice'):
                return self._m_filtered_city_choice

            self._m_filtered_city_choice = self.flags_and_len & 128 != 0
            return getattr(self, '_m_filtered_city_choice', None)


    class RegionalStreetPage(KaitaiStruct):
        """Section >= 1 Group 0: 12-byte prefix + u16 slot offsets + variable-length street records."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalStreetPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.cluster_base = self._io.read_u4le()
            self.name_list_base = self._io.read_u4le()
            self.reserved_zero = self._io.read_u4le()
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.RegionalStreetSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalStreetPointPage(KaitaiStruct):
        """Section >= 1 Groups 14 (city->street->point) and 15 (postal->street->point): runs of (scope_id, high_name_bucket, entry_count)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalStreetPointPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.runs = []
            i = 0
            while not self._io.is_eof():
                self.runs.append(AcBin.StreetPointRun(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.runs)):
                pass
                self.runs[i]._fetch_instances()



    class RegionalStreetRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalStreetRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.flags = self._io.read_u1()
            if (not (self.has_wide_cluster)):
                pass
                self.cluster_delta_u1 = self._io.read_u1()

            if self.has_wide_cluster:
                pass
                self.cluster_delta_u2 = self._io.read_u2le()

            self.name_list_delta = AcBin.V22Be(self._io, self, self._root)
            if self.has_house_list:
                pass
                self.house_list_id = self._io.read_u2le()



        def _fetch_instances(self):
            pass
            if (not (self.has_wide_cluster)):
                pass

            if self.has_wide_cluster:
                pass

            self.name_list_delta._fetch_instances()
            if self.has_house_list:
                pass


        @property
        def cluster_delta(self):
            if hasattr(self, '_m_cluster_delta'):
                return self._m_cluster_delta

            self._m_cluster_delta = (self.cluster_delta_u2 if self.has_wide_cluster else self.cluster_delta_u1)
            return getattr(self, '_m_cluster_delta', None)

        @property
        def has_house_list(self):
            if hasattr(self, '_m_has_house_list'):
                return self._m_has_house_list

            self._m_has_house_list = self.flags & 2 != 0
            return getattr(self, '_m_has_house_list', None)

        @property
        def has_wide_cluster(self):
            if hasattr(self, '_m_has_wide_cluster'):
                return self._m_has_wide_cluster

            self._m_has_wide_cluster = self.flags & 4 != 0
            return getattr(self, '_m_has_wide_cluster', None)


    class RegionalStreetSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.RegionalStreetSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = 12 + self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalStreetRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = 12 + (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class RegionalSubPostalPage(KaitaiStruct):
        """Section >= 1 Group 8 (F11 split postcodes): u16 slot offsets + Group 7 ref, suffix, and street deltas."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalSubPostalPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.SubPostalSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class RegionalSubPostalRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalSubPostalRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.group7_slot = self._io.read_u2le()
            self.flags_and_len = self._io.read_u1()
            self.suffix = (self._io.read_bytes(self.suffix_len)).decode(u"ASCII")
            self.street_id_deltas = []
            i = 0
            while not self._io.is_eof():
                self.street_id_deltas.append(AcBin.V22Be(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.street_id_deltas)):
                pass
                self.street_id_deltas[i]._fetch_instances()


        @property
        def filtered_city_choice(self):
            if hasattr(self, '_m_filtered_city_choice'):
                return self._m_filtered_city_choice

            self._m_filtered_city_choice = self.flags_and_len & 128 != 0
            return getattr(self, '_m_filtered_city_choice', None)

        @property
        def suffix_len(self):
            if hasattr(self, '_m_suffix_len'):
                return self._m_suffix_len

            self._m_suffix_len = (self.flags_and_len & 127)
            return getattr(self, '_m_suffix_len', None)


    class RegionalTokenRecord(KaitaiStruct):
        def __init__(self, has_dict_id, _io, _parent=None, _root=None):
            super(AcBin.RegionalTokenRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.has_dict_id = has_dict_id
            self._read()

        def _read(self):
            if self.has_dict_id:
                pass
                self.dict_id = AcBin.V15Be(self._io, self, self._root)

            self.text = (self._io.read_bytes_full()).decode(u"UTF-8")


        def _fetch_instances(self):
            pass
            if self.has_dict_id:
                pass
                self.dict_id._fetch_instances()



    class RegionalTokenSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.RegionalTokenSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = (self._parent.remaining_offsets_raw[self.idx] & 32767)
            return getattr(self, '_m_end_off', None)

        @property
        def has_dict_id(self):
            if hasattr(self, '_m_has_dict_id'):
                return self._m_has_dict_id

            self._m_has_dict_id = self.raw_start & 32768 != 0
            return getattr(self, '_m_has_dict_id', None)

        @property
        def raw_start(self):
            if hasattr(self, '_m_raw_start'):
                return self._m_raw_start

            self._m_raw_start = (self._parent.first_offset_raw if self.idx == 0 else self._parent.remaining_offsets_raw[self.idx - 1])
            return getattr(self, '_m_raw_start', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalTokenRecord(self.has_dict_id, _io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self.raw_start & 32767)
            return getattr(self, '_m_start_off', None)


    class RegionalTokenTable(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.RegionalTokenTable, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_offset_raw = self._io.read_u2le()
            self.remaining_offsets_raw = []
            for i in range(self.record_count):
                self.remaining_offsets_raw.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_offsets_raw)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def first_offset(self):
            if hasattr(self, '_m_first_offset'):
                return self._m_first_offset

            self._m_first_offset = (self.first_offset_raw & 32767)
            return getattr(self, '_m_first_offset', None)

        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.RegionalTokenSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class Sec0Group5Pair(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.Sec0Group5Pair, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.key_city_id = self._io.read_u2le()
            self.val_city_id = self._io.read_u2le()


        def _fetch_instances(self):
            pass


    class Sec0Group5PairPage(KaitaiStruct):
        """Section 0 Group 5 (empty on all 4 golden cards).
        NavMapPluginMyGlobal.dll FUN_105710cc (called by 0x10573c30 when city_record
        bit 1 is clear) scans a flat array of 4-byte pairs sorted by key_city_id
        with no u16 slot offset table. NavMapPluginMyEarly.dll 0x1009d5bc instead
        reads a u16-slotted table of 1B length-prefixed strings.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.Sec0Group5PairPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.entries = []
            i = 0
            while not self._io.is_eof():
                self.entries.append(AcBin.Sec0Group5Pair(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class SectionData(KaitaiStruct):
        def __init__(self, sec_idx, sec_base, declared_page_count, declared_byte_size, _io, _parent=None, _root=None):
            super(AcBin.SectionData, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.sec_idx = sec_idx
            self.sec_base = sec_base
            self.declared_page_count = declared_page_count
            self.declared_byte_size = declared_byte_size
            self._read()

        def _read(self):
            self.packed_id_and_count = self._io.read_u4le()
            self.payload_crc32 = self._io.read_u4le()
            self.city_id_base = self._io.read_u4le()
            self.groups = []
            for i in range(self.group_count):
                self.groups.append(AcBin.GroupEntry(i, self._io, self, self._root))

            self.page_index = []
            for i in range(self.declared_page_count):
                self.page_index.append(AcBin.PageIndexEntry(self.sec_base, i, self._io, self, self._root))

            self.terminal_entry = AcBin.TerminalIndexEntry(self._io, self, self._root)


        def _fetch_instances(self):
            pass
            for i in range(len(self.groups)):
                pass
                self.groups[i]._fetch_instances()

            for i in range(len(self.page_index)):
                pass
                self.page_index[i]._fetch_instances()

            self.terminal_entry._fetch_instances()

        @property
        def group_count(self):
            if hasattr(self, '_m_group_count'):
                return self._m_group_count

            self._m_group_count = (13 if self.sec_idx == 0 else 24)
            return getattr(self, '_m_group_count', None)

        @property
        def has_valid_terminal(self):
            if hasattr(self, '_m_has_valid_terminal'):
                return self._m_has_valid_terminal

            self._m_has_valid_terminal =  ((self.terminal_entry.section_byte_size == self.declared_byte_size) and (self.terminal_entry.zero_bound == 0)) 
            return getattr(self, '_m_has_valid_terminal', None)

        @property
        def index_start_rel(self):
            if hasattr(self, '_m_index_start_rel'):
                return self._m_index_start_rel

            self._m_index_start_rel = (12 + self.group_count * 4)
            return getattr(self, '_m_index_start_rel', None)

        @property
        def page_count(self):
            if hasattr(self, '_m_page_count'):
                return self._m_page_count

            self._m_page_count = (self.packed_id_and_count >> 8 & 16777215)
            return getattr(self, '_m_page_count', None)

        @property
        def payload_start_rel(self):
            if hasattr(self, '_m_payload_start_rel'):
                return self._m_payload_start_rel

            self._m_payload_start_rel = ((12 + self.group_count * 4) + (self.declared_page_count + 1) * 8)
            return getattr(self, '_m_payload_start_rel', None)

        @property
        def section_index(self):
            if hasattr(self, '_m_section_index'):
                return self._m_section_index

            self._m_section_index = (self.packed_id_and_count & 255)
            return getattr(self, '_m_section_index', None)


    class SectionEntry(KaitaiStruct):
        def __init__(self, sec_idx, _io, _parent=None, _root=None):
            super(AcBin.SectionEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.sec_idx = sec_idx
            self._read()

        def _read(self):
            self.raw_offset = self._io.read_u4le()
            self.page_count = self._io.read_u4le()


        def _fetch_instances(self):
            pass
            _ = self.body
            if hasattr(self, '_m_body'):
                pass
                self._m_body._fetch_instances()


        @property
        def body(self):
            """Lazy section metadata and page directory; omits size to avoid buffering up to 195 MB."""
            if hasattr(self, '_m_body'):
                return self._m_body

            io = self._root._io
            _pos = io.pos()
            io.seek(self.offset)
            self._m_body = AcBin.SectionData(self.sec_idx, self.offset, self.page_count, self.byte_size, io, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_body', None)

        @property
        def byte_size(self):
            if hasattr(self, '_m_byte_size'):
                return self._m_byte_size

            self._m_byte_size = (self.end_offset - self.offset)
            return getattr(self, '_m_byte_size', None)

        @property
        def end_offset(self):
            if hasattr(self, '_m_end_offset'):
                return self._m_end_offset

            self._m_end_offset = (self._root.section_table[self.sec_idx + 1].offset if self.sec_idx + 1 < self._root.header.section_count else self._root.header.file_size)
            return getattr(self, '_m_end_offset', None)

        @property
        def offset(self):
            if hasattr(self, '_m_offset'):
                return self._m_offset

            self._m_offset = (self.raw_offset if self._root.header.full_32bit_section_offsets else self.raw_offset & 2147483647)
            return getattr(self, '_m_offset', None)

        @property
        def offset_flag_bit31(self):
            if hasattr(self, '_m_offset_flag_bit31'):
                return self._m_offset_flag_bit31

            self._m_offset_flag_bit31 =  (((not (self._root.header.full_32bit_section_offsets))) and (self.raw_offset & 2147483648 != 0)) 
            return getattr(self, '_m_offset_flag_bit31', None)


    class StateRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.StateRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.parent_country = self._io.read_u4le()
            self.name_list_id = self._io.read_u4le()
            self.first_city = self._io.read_u4le()
            self.last_city = self._io.read_u4le()
            self.first_cluster = self._io.read_u4le()
            self.last_cluster = self._io.read_u4le()


        def _fetch_instances(self):
            pass


    class StateTablePage(KaitaiStruct):
        """Section 0 Group 1 decompressed/raw page (24-byte state records)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.StateTablePage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.entries = []
            i = 0
            while not self._io.is_eof():
                self.entries.append(AcBin.StateRecord(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class StreetPointEntry(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.StreetPointEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.name_id = AcBin.U3Le(self._io, self, self._root)
            self.point_id = AcBin.U3Le(self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.name_id._fetch_instances()
            self.point_id._fetch_instances()


    class StreetPointRun(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.StreetPointRun, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.scope_id = self._io.read_u2le()
            self.high_name_bucket = self._io.read_u2le()
            self.entry_count = self._io.read_u2le()
            self.entries = []
            for i in range(self.entry_count):
                self.entries.append(AcBin.StreetPointEntry(self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class SubPostalSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.SubPostalSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.RegionalSubPostalRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)


    class TerminalIndexEntry(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.TerminalIndexEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.section_byte_size = self._io.read_u4le()
            self.zero_bound = self._io.read_u4le()


        def _fetch_instances(self):
            pass


    class TrieNode(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.TrieNode, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.byte0 = self._io.read_u1()
            self.byte1 = self._io.read_u1()
            self.value_b0 = self._io.read_u1()
            if self.value_width >= 2:
                pass
                self.value_b1 = self._io.read_u1()

            if self.value_width >= 3:
                pass
                self.value_b2 = self._io.read_u1()

            if self.value_width >= 4:
                pass
                self.value_b3 = self._io.read_u1()

            if  (((not (self.is_ref))) and (self.payload_len > 0)) :
                pass
                self.literal_text = (self._io.read_bytes(self.payload_len)).decode(u"UTF-8")

            if  ((self.is_ref) and (self.payload_len > 0)) :
                pass
                self.ref_bytes = self._io.read_bytes(self.payload_len)



        def _fetch_instances(self):
            pass
            if self.value_width >= 2:
                pass

            if self.value_width >= 3:
                pass

            if self.value_width >= 4:
                pass

            if  (((not (self.is_ref))) and (self.payload_len > 0)) :
                pass

            if  ((self.is_ref) and (self.payload_len > 0)) :
                pass


        @property
        def b1_term(self):
            if hasattr(self, '_m_b1_term'):
                return self._m_b1_term

            self._m_b1_term = (self.value_b1 if self.value_width >= 2 else 0)
            return getattr(self, '_m_b1_term', None)

        @property
        def b2_term(self):
            if hasattr(self, '_m_b2_term'):
                return self._m_b2_term

            self._m_b2_term = (self.value_b2 if self.value_width >= 3 else 0)
            return getattr(self, '_m_b2_term', None)

        @property
        def b3_term(self):
            if hasattr(self, '_m_b3_term'):
                return self._m_b3_term

            self._m_b3_term = (self.value_b3 if self.value_width >= 4 else 0)
            return getattr(self, '_m_b3_term', None)

        @property
        def is_ref(self):
            if hasattr(self, '_m_is_ref'):
                return self._m_is_ref

            self._m_is_ref = self.byte0 & 32 != 0
            return getattr(self, '_m_is_ref', None)

        @property
        def is_result_leaf(self):
            if hasattr(self, '_m_is_result_leaf'):
                return self._m_is_result_leaf

            self._m_is_result_leaf = self.byte0 & 12 == 4
            return getattr(self, '_m_is_result_leaf', None)

        @property
        def node_size(self):
            if hasattr(self, '_m_node_size'):
                return self._m_node_size

            self._m_node_size = ((2 + self.value_width) + self.payload_len)
            return getattr(self, '_m_node_size', None)

        @property
        def node_type(self):
            """0=inline_branch (value=child_count), 1=leaf, 2=indirect_branch (value=cache_key), 3=leaf_variant."""
            if hasattr(self, '_m_node_type'):
                return self._m_node_type

            self._m_node_type = (self.byte0 & 3)
            return getattr(self, '_m_node_type', None)

        @property
        def payload_len(self):
            if hasattr(self, '_m_payload_len'):
                return self._m_payload_len

            self._m_payload_len = (self.byte1 >> 1 & 127)
            return getattr(self, '_m_payload_len', None)

        @property
        def result_kind(self):
            if hasattr(self, '_m_result_kind'):
                return self._m_result_kind

            self._m_result_kind = (self.byte0 >> 2 & 3)
            return getattr(self, '_m_result_kind', None)

        @property
        def value(self):
            if hasattr(self, '_m_value'):
                return self._m_value

            self._m_value = ((self.value_b0 | self.b1_term << 8) | self.b2_term << 16) | self.b3_term << 24
            return getattr(self, '_m_value', None)

        @property
        def value_width(self):
            if hasattr(self, '_m_value_width'):
                return self._m_value_width

            self._m_value_width = ((self.byte0 >> 6 & 3) + 1)
            return getattr(self, '_m_value_width', None)

        @property
        def word_boundary(self):
            if hasattr(self, '_m_word_boundary'):
                return self._m_word_boundary

            self._m_word_boundary = self.byte1 & 1 != 0
            return getattr(self, '_m_word_boundary', None)


    class TriePage(KaitaiStruct):
        """Breadth-first inline/indirect search trie page (Section 0 Group 12; Regional Group 23)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.TriePage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.nodes = []
            i = 0
            while not self._io.is_eof():
                self.nodes.append(AcBin.TrieNode(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.nodes)):
                pass
                self.nodes[i]._fetch_instances()



    class U3Le(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.U3Le, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.b0 = self._io.read_u1()
            self.b1 = self._io.read_u1()
            self.b2 = self._io.read_u1()


        def _fetch_instances(self):
            pass

        @property
        def value(self):
            if hasattr(self, '_m_value'):
                return self._m_value

            self._m_value = (self.b0 | self.b1 << 8) | self.b2 << 16
            return getattr(self, '_m_value', None)


    class V15Be(KaitaiStruct):
        """1- or 2-byte big-endian unsigned varint (bit 7 = 2-byte continuation)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.V15Be, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.b0 = self._io.read_u1()
            if self.b0 >= 128:
                pass
                self.b1 = self._io.read_u1()



        def _fetch_instances(self):
            pass
            if self.b0 >= 128:
                pass


        @property
        def value(self):
            if hasattr(self, '_m_value'):
                return self._m_value

            self._m_value = (self.b0 if self.b0 < 128 else (self.b0 & 127) << 8 | self.b1)
            return getattr(self, '_m_value', None)


    class V22Be(KaitaiStruct):
        """1-, 2-, or 3-byte big-endian unsigned varint (<128 -> 1B; 128..191 -> 2B; >=192 -> 3B)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.V22Be, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.b0 = self._io.read_u1()
            if self.b0 >= 128:
                pass
                self.b1 = self._io.read_u1()

            if self.b0 >= 192:
                pass
                self.b2 = self._io.read_u1()



        def _fetch_instances(self):
            pass
            if self.b0 >= 128:
                pass

            if self.b0 >= 192:
                pass


        @property
        def b1_term(self):
            if hasattr(self, '_m_b1_term'):
                return self._m_b1_term

            self._m_b1_term = (self.b1 if self.b0 >= 128 else 0)
            return getattr(self, '_m_b1_term', None)

        @property
        def b2_term(self):
            if hasattr(self, '_m_b2_term'):
                return self._m_b2_term

            self._m_b2_term = (self.b2 if self.b0 >= 192 else 0)
            return getattr(self, '_m_b2_term', None)

        @property
        def term1(self):
            if hasattr(self, '_m_term1'):
                return self._m_term1

            self._m_term1 = (self.b0 if self.b0 < 128 else 0)
            return getattr(self, '_m_term1', None)

        @property
        def term2(self):
            if hasattr(self, '_m_term2'):
                return self._m_term2

            self._m_term2 = (((self.b0 & 63) << 8 | self.b1_term) if  ((self.b0 >= 128) and (self.b0 < 192))  else 0)
            return getattr(self, '_m_term2', None)

        @property
        def term3(self):
            if hasattr(self, '_m_term3'):
                return self._m_term3

            self._m_term3 = ((((self.b0 & 63) << 16 | self.b1_term << 8) | self.b2_term) if self.b0 >= 192 else 0)
            return getattr(self, '_m_term3', None)

        @property
        def value(self):
            if hasattr(self, '_m_value'):
                return self._m_value

            self._m_value = ((self.term1 | self.term2) | self.term3)
            return getattr(self, '_m_value', None)


    class V22ListPage(KaitaiStruct):
        """Generic u16 slot-table page whose slots hold repeat-to-eos v22_be lists.
        Used by Section 0 Group 4 (nearby city IDs, <=10 per city),
        Section 0 Group 7 (global display string IDs),
        Regional Group 6 (name_id delta lists within Group 12),
        Regional Group 9 (postal Group 7 slot IDs per city),
        Regional Group 10 (even-tagged postal Group 7 slot IDs per street), and
        Regional Group 11 (Group 12 name_id lists per street/highway).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.V22ListPage, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_slot_offset = self._io.read_u2le()
            self.remaining_slot_offsets = []
            for i in range(self.record_count):
                self.remaining_slot_offsets.append(self._io.read_u2le())



        def _fetch_instances(self):
            pass
            for i in range(len(self.remaining_slot_offsets)):
                pass

            _ = self.slots
            if hasattr(self, '_m_slots'):
                pass
                for i in range(len(self._m_slots)):
                    pass
                    self._m_slots[i]._fetch_instances()



        @property
        def record_count(self):
            if hasattr(self, '_m_record_count'):
                return self._m_record_count

            self._m_record_count = (self.first_slot_offset // 2 - 1)
            return getattr(self, '_m_record_count', None)

        @property
        def slots(self):
            if hasattr(self, '_m_slots'):
                return self._m_slots

            self._m_slots = []
            for i in range(self.record_count):
                self._m_slots.append(AcBin.V22ListSlotSlice(i, self._io, self, self._root))

            return getattr(self, '_m_slots', None)


    class V22ListRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(AcBin.V22ListRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.values = []
            i = 0
            while not self._io.is_eof():
                self.values.append(AcBin.V22Be(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.values)):
                pass
                self.values[i]._fetch_instances()



    class V22ListSlotSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(AcBin.V22ListSlotSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.record
            if hasattr(self, '_m_record'):
                pass
                self._m_record._fetch_instances()


        @property
        def end_off(self):
            if hasattr(self, '_m_end_off'):
                return self._m_end_off

            self._m_end_off = self._parent.remaining_slot_offsets[self.idx]
            return getattr(self, '_m_end_off', None)

        @property
        def record(self):
            if hasattr(self, '_m_record'):
                return self._m_record

            io = self._parent._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_record = io.read_bytes(self.end_off - self.start_off)
            _io__raw__m_record = KaitaiStream(BytesIO(self._raw__m_record))
            self._m_record = AcBin.V22ListRecord(_io__raw__m_record, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_record', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = (self._parent.first_slot_offset if self.idx == 0 else self._parent.remaining_slot_offsets[self.idx - 1])
            return getattr(self, '_m_start_off', None)



