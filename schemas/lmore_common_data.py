# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class LmoreCommonData(KaitaiStruct):
    """Global shared lookup container loaded by NavMapPluginMyGlobal.dll 0x103a0d88
    (0x50-byte header, 10 sections) into singleton 0x10955100 (getter 0x103b4df4,
    generic indexed slice accessor 0x103addc4). Sections 0..7 are offset-indexed;
    sections 8..9 are fixed-stride (2 and 3 bytes/rec).
    Older NavMapPluginMyEarly.dll 0x1030c7a8 loads a 9-section container
    (0x48-byte header) into 0x10677f60 (getter 0x1031d508, accessor 0x1031678c):
    sections 0..6 offset-indexed, section 7 stride-2 (attr_flags, MyGlobal sec 8),
    section 8 stride-3 (endpoint_classes, MyGlobal sec 9), with no road shields.
    Contains 10 sections:
      0: Timezone rules (s2 utc_offset_min, s1 dst_delta_min, optional calendar AST)
      1: Calendar predicate expression trees (0x103b4904 / 0x103ba8f0 / 0x103b0e74)
      2: Directional speed strings (<v>%VD=..., parsed by 0x105b0d1c)
      3: Literal / transliteration language codes (ENG, CHI, PYN, ...)
      4: Vocal / TTS language codes (SPM, ENU, FRC)
      5: Admin-tail slot schemas (19 bytes/rec, slots 0..17 + sec6 flag)
      6: Postal-tail slot triple schemas (6 bytes/rec, slots 18..20)
      7: Road-shield family keys (01CCCSSSSSS, MyGlobal only; absent in MyEarly)
      8: Road attribute flag table (u2 bitfields; MyEarly sec 7)
      9: Compressed shortcut endpoint class table (3 bytes/rec; MyEarly sec 8)
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(LmoreCommonData, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.section_headers = []
        for i in range(10):
            self.section_headers.append(LmoreCommonData.SectionHdr(self._io, self, self._root))

        self._raw_section_0_raw = self._io.read_bytes(self.section_headers[0].len_bytes)
        _io__raw_section_0_raw = KaitaiStream(BytesIO(self._raw_section_0_raw))
        self.section_0_raw = LmoreCommonData.Sec0TimeRules(self.section_headers[0].count, _io__raw_section_0_raw, self, self._root)
        self._raw_section_1_raw = self._io.read_bytes(self.section_headers[1].len_bytes)
        _io__raw_section_1_raw = KaitaiStream(BytesIO(self._raw_section_1_raw))
        self.section_1_raw = LmoreCommonData.Sec1Calendars(self.section_headers[1].count, _io__raw_section_1_raw, self, self._root)
        self._raw_section_2_raw = self._io.read_bytes(self.section_headers[2].len_bytes)
        _io__raw_section_2_raw = KaitaiStream(BytesIO(self._raw_section_2_raw))
        self.section_2_raw = LmoreCommonData.Sec2SpeedTable(self.section_headers[2].count, _io__raw_section_2_raw, self, self._root)
        self._raw_section_3_raw = self._io.read_bytes(self.section_headers[3].len_bytes)
        _io__raw_section_3_raw = KaitaiStream(BytesIO(self._raw_section_3_raw))
        self.section_3_raw = LmoreCommonData.SecLangTable(self.section_headers[3].count, _io__raw_section_3_raw, self, self._root)
        self._raw_section_4_raw = self._io.read_bytes(self.section_headers[4].len_bytes)
        _io__raw_section_4_raw = KaitaiStream(BytesIO(self._raw_section_4_raw))
        self.section_4_raw = LmoreCommonData.SecLangTable(self.section_headers[4].count, _io__raw_section_4_raw, self, self._root)
        self._raw_section_5_raw = self._io.read_bytes(self.section_headers[5].len_bytes)
        _io__raw_section_5_raw = KaitaiStream(BytesIO(self._raw_section_5_raw))
        self.section_5_raw = LmoreCommonData.Sec5AdminSchemas(self.section_headers[5].count, _io__raw_section_5_raw, self, self._root)
        self._raw_section_6_raw = self._io.read_bytes(self.section_headers[6].len_bytes)
        _io__raw_section_6_raw = KaitaiStream(BytesIO(self._raw_section_6_raw))
        self.section_6_raw = LmoreCommonData.Sec6PostalSchemas(self.section_headers[6].count, _io__raw_section_6_raw, self, self._root)
        self._raw_section_7_raw = self._io.read_bytes(self.section_headers[7].len_bytes)
        _io__raw_section_7_raw = KaitaiStream(BytesIO(self._raw_section_7_raw))
        self.section_7_raw = LmoreCommonData.Sec7RoadShields(self.section_headers[7].count, _io__raw_section_7_raw, self, self._root)
        self._raw_section_8_raw = self._io.read_bytes(self.section_headers[8].len_bytes)
        _io__raw_section_8_raw = KaitaiStream(BytesIO(self._raw_section_8_raw))
        self.section_8_raw = LmoreCommonData.Sec8AttrFlags(self.section_headers[8].count, _io__raw_section_8_raw, self, self._root)
        self._raw_section_9_raw = self._io.read_bytes(self.section_headers[9].len_bytes)
        _io__raw_section_9_raw = KaitaiStream(BytesIO(self._raw_section_9_raw))
        self.section_9_raw = LmoreCommonData.Sec9EndpointClasses(self.section_headers[9].count, _io__raw_section_9_raw, self, self._root)


    def _fetch_instances(self):
        pass
        for i in range(len(self.section_headers)):
            pass
            self.section_headers[i]._fetch_instances()

        self.section_0_raw._fetch_instances()
        self.section_1_raw._fetch_instances()
        self.section_2_raw._fetch_instances()
        self.section_3_raw._fetch_instances()
        self.section_4_raw._fetch_instances()
        self.section_5_raw._fetch_instances()
        self.section_6_raw._fetch_instances()
        self.section_7_raw._fetch_instances()
        self.section_8_raw._fetch_instances()
        self.section_9_raw._fetch_instances()

    class AdminSchema(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.AdminSchema, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.slot_counts = []
            for i in range(18):
                self.slot_counts.append(self._io.read_u1())

            self.sec6_flag = self._io.read_s1()


        def _fetch_instances(self):
            pass
            for i in range(len(self.slot_counts)):
                pass



    class AttrFlagEntry(KaitaiStruct):
        """Section 8 road attribute flag table (MyGlobal.dll 0x103c8bcc on
        globalCategoryTable+0x60; MyEarly.dll section 7 at 0x103338ec/0x1033390c on
        globalCategoryTable+0x54).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.AttrFlagEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.raw = self._io.read_u2le()


        def _fetch_instances(self):
            pass

        @property
        def a_road_type(self):
            if hasattr(self, '_m_a_road_type'):
                return self._m_a_road_type

            self._m_a_road_type = self.raw & 15
            return getattr(self, '_m_a_road_type', None)

        @property
        def b_sub_type(self):
            if hasattr(self, '_m_b_sub_type'):
                return self._m_b_sub_type

            self._m_b_sub_type = self.raw >> 4 & 15
            return getattr(self, '_m_b_sub_type', None)

        @property
        def c_field(self):
            if hasattr(self, '_m_c_field'):
                return self._m_c_field

            self._m_c_field = self.raw >> 8 & 7
            return getattr(self, '_m_c_field', None)

        @property
        def d_field(self):
            if hasattr(self, '_m_d_field'):
                return self._m_d_field

            self._m_d_field = self.raw >> 12 & 3
            return getattr(self, '_m_d_field', None)

        @property
        def e_dead(self):
            if hasattr(self, '_m_e_dead'):
                return self._m_e_dead

            self._m_e_dead = self.raw >> 14 & 1
            return getattr(self, '_m_e_dead', None)

        @property
        def has_extended_data(self):
            if hasattr(self, '_m_has_extended_data'):
                return self._m_has_extended_data

            self._m_has_extended_data = self.raw >> 15 & 1
            return getattr(self, '_m_has_extended_data', None)

        @property
        def raw_bit11(self):
            if hasattr(self, '_m_raw_bit11'):
                return self._m_raw_bit11

            self._m_raw_bit11 = self.raw >> 11 & 1
            return getattr(self, '_m_raw_bit11', None)


    class CalendarNode(KaitaiStruct):
        """Calendar predicate AST (point 0x103b4904, window 0x103ba8f0, leaf 0x103b0e74,
        raw read 0x10399a08; field table yMWwdtflhms at 0x1076070c in MyGlobal.dll
        and 0x10567334 in MyEarly.dll):
        bits 15..14: 0=LEAF, 1=OR, 2=AND-NOT, 3=AND (supersedes historical
        0x40/0xc0/0x80/0x30/0x31/0x33 linear item framing, where 0x30/0x31/0x33
        were simply leaf hdr high bytes with start_flags=6 (0x3000) and mid-list
        0x30/0x28/0x40 items were leaves using bits w+t (0x028) or f (0x040),
        while 0x40/0x80/0xc0 were OR/AND-NOT/AND binary node headers).
        Non-leaf encodes 14-bit left-child byte length (bits 13..0).
        Leaf has start_mask (u2be), popcnt(start_mask & 0x7ff) signed bytes
        over field table yMWwdtflhms, dur_mask (u2be), and popcnt(dur_mask & 0x7ff)
        signed bytes (relative unless dur_mask bit 12 / 0x1000 is set).
        Parses 100% of section 0 and section 1 across A4, A12, F11, and K8.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.CalendarNode, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.hdr = self._io.read_u2be()
            if self.op_type == 0:
                pass
                self.start_fields = []
                for i in range(((((((((((self.hdr & 1) + (self.hdr >> 1 & 1)) + (self.hdr >> 2 & 1)) + (self.hdr >> 3 & 1)) + (self.hdr >> 4 & 1)) + (self.hdr >> 5 & 1)) + (self.hdr >> 6 & 1)) + (self.hdr >> 7 & 1)) + (self.hdr >> 8 & 1)) + (self.hdr >> 9 & 1)) + (self.hdr >> 10 & 1)):
                    self.start_fields.append(self._io.read_s1())


            if self.op_type == 0:
                pass
                self.dur_mask = self._io.read_u2be()

            if self.op_type == 0:
                pass
                self.dur_fields = []
                for i in range(((((((((((self.dur_mask & 1) + (self.dur_mask >> 1 & 1)) + (self.dur_mask >> 2 & 1)) + (self.dur_mask >> 3 & 1)) + (self.dur_mask >> 4 & 1)) + (self.dur_mask >> 5 & 1)) + (self.dur_mask >> 6 & 1)) + (self.dur_mask >> 7 & 1)) + (self.dur_mask >> 8 & 1)) + (self.dur_mask >> 9 & 1)) + (self.dur_mask >> 10 & 1)):
                    self.dur_fields.append(self._io.read_s1())


            if self.op_type != 0:
                pass
                self._raw_left = self._io.read_bytes(self.left_len)
                _io__raw_left = KaitaiStream(BytesIO(self._raw_left))
                self.left = LmoreCommonData.CalendarNode(_io__raw_left, self, self._root)

            if self.op_type != 0:
                pass
                self._raw_right = self._io.read_bytes_full()
                _io__raw_right = KaitaiStream(BytesIO(self._raw_right))
                self.right = LmoreCommonData.CalendarNode(_io__raw_right, self, self._root)



        def _fetch_instances(self):
            pass
            if self.op_type == 0:
                pass
                for i in range(len(self.start_fields)):
                    pass


            if self.op_type == 0:
                pass

            if self.op_type == 0:
                pass
                for i in range(len(self.dur_fields)):
                    pass


            if self.op_type != 0:
                pass
                self.left._fetch_instances()

            if self.op_type != 0:
                pass
                self.right._fetch_instances()


        @property
        def dur_field_mask(self):
            """11-bit yMWwdtflhms field mask for second descriptor."""
            if hasattr(self, '_m_dur_field_mask'):
                return self._m_dur_field_mask

            if self.op_type == 0:
                pass
                self._m_dur_field_mask = self.dur_mask & 2047

            return getattr(self, '_m_dur_field_mask', None)

        @property
        def dur_flags(self):
            """Bits 13..11 of second descriptor (0 on stock relative durations)."""
            if hasattr(self, '_m_dur_flags'):
                return self._m_dur_flags

            if self.op_type == 0:
                pass
                self._m_dur_flags = self.dur_mask >> 11 & 7

            return getattr(self, '_m_dur_flags', None)

        @property
        def dur_is_absolute(self):
            """True when bit 12 (0x1000) selects absolute end rather than relative offset."""
            if hasattr(self, '_m_dur_is_absolute'):
                return self._m_dur_is_absolute

            if self.op_type == 0:
                pass
                self._m_dur_is_absolute = self.dur_mask >> 11 & 4 != 0

            return getattr(self, '_m_dur_is_absolute', None)

        @property
        def left_len(self):
            if hasattr(self, '_m_left_len'):
                return self._m_left_len

            self._m_left_len = self.hdr & 16383
            return getattr(self, '_m_left_len', None)

        @property
        def op_type(self):
            """0=LEAF, 1=OR, 2=AND_NOT, 3=AND."""
            if hasattr(self, '_m_op_type'):
                return self._m_op_type

            self._m_op_type = self.hdr >> 14 & 3
            return getattr(self, '_m_op_type', None)

        @property
        def start_field_mask(self):
            """11-bit yMWwdtflhms field mask for start anchor."""
            if hasattr(self, '_m_start_field_mask'):
                return self._m_start_field_mask

            if self.op_type == 0:
                pass
                self._m_start_field_mask = self.hdr & 2047

            return getattr(self, '_m_start_field_mask', None)

        @property
        def start_flags(self):
            """Bits 13..11 of start descriptor (0x3000 -> 6 on stock leaves; ignored by 0x103b4904)."""
            if hasattr(self, '_m_start_flags'):
                return self._m_start_flags

            if self.op_type == 0:
                pass
                self._m_start_flags = self.hdr >> 11 & 7

            return getattr(self, '_m_start_flags', None)


    class EndpointClassEntry(KaitaiStruct):
        """Section 9 compressed shortcut endpoint class entry (3 bytes/rec; MyEarly.dll
        section 8 at 0x103177d4 on globalCategoryTable+0x60):
        MyGlobal.dll 0x103aec04 (called from 0x103af688 at 0x103af840) reads two
        entries via 0x103addc4(globalCategoryTable+0x6c, idx) at 0x103aee3c/0x103aee50
        and packs ((classA << 16) | classB) into roadObject[0x40..0x43], where
        class_word = b0 | ((b1 & 0x7f) << 8). Routing adapter 0x103cfb64 unpacks
        road_type/sub_type/priority/speed_cat from roadObject[0x40..0x43].
        Neither 0x103aec04 nor 0x103cfb64 (nor MyEarly 0x103177d4) reads bidir
        (b1 bit 7) or outer_tail_flag (b2, terminal road outer tail-count flag).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.EndpointClassEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.b0 = self._io.read_u1()
            self.b1 = self._io.read_u1()
            self.outer_tail_flag = self._io.read_u1()


        def _fetch_instances(self):
            pass

        @property
        def bidir(self):
            if hasattr(self, '_m_bidir'):
                return self._m_bidir

            self._m_bidir = self.b1 >> 7 & 1
            return getattr(self, '_m_bidir', None)

        @property
        def class_word(self):
            """15-bit packed cost-class word stored into roadObject+0x40 by 0x103aec04."""
            if hasattr(self, '_m_class_word'):
                return self._m_class_word

            self._m_class_word = self.b0 | (self.b1 & 127) << 8
            return getattr(self, '_m_class_word', None)

        @property
        def priority(self):
            if hasattr(self, '_m_priority'):
                return self._m_priority

            self._m_priority = self.b1 >> 4 & 7
            return getattr(self, '_m_priority', None)

        @property
        def road_type(self):
            if hasattr(self, '_m_road_type'):
                return self._m_road_type

            self._m_road_type = self.b0 & 15
            return getattr(self, '_m_road_type', None)

        @property
        def speed_cat(self):
            if hasattr(self, '_m_speed_cat'):
                return self._m_speed_cat

            self._m_speed_cat = self.b1 & 15
            return getattr(self, '_m_speed_cat', None)

        @property
        def sub_type(self):
            if hasattr(self, '_m_sub_type'):
                return self._m_sub_type

            self._m_sub_type = self.b0 >> 4 & 15
            return getattr(self, '_m_sub_type', None)


    class PostalSchema(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.PostalSchema, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.slot18_count = self._io.read_u2le()
            self.slot19_count = self._io.read_u2le()
            self.slot20_count = self._io.read_u2le()


        def _fetch_instances(self):
            pass


    class RoadShieldEntry(KaitaiStruct):
        """Section 7 road-shield key (12 bytes: 11 ASCII digits + NUL):
        '01' prefix + 3-digit ISO-3166 numeric country code + 6-digit shield family.
        Consumed in NavMapPluginMyGlobal.dll by 0x103c9304 -> 0x103c903c (0x103c917c
        -> 0x103addc4 on globalCategoryTable+0x54). Not present in NavMapPluginMyEarly.dll
        (where +0x54 is section 7 = stride-2 attr_flags, consumed at 0x103338ec/0x1033390c).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.RoadShieldEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            if self._io.size() == 12:
                pass
                self.prefix = (self._io.read_bytes(2)).decode(u"ASCII")

            if self._io.size() == 12:
                pass
                self.country_code = (self._io.read_bytes(3)).decode(u"ASCII")

            if self._io.size() == 12:
                pass
                self.shield_family = (self._io.read_bytes(6)).decode(u"ASCII")

            if self._io.size() == 12:
                pass
                self.nul = self._io.read_u1()

            if  ((self._io.size() != 12) and (self._io.size() > 0)) :
                pass
                self.fallback_text = (self._io.read_bytes_term(0, False, True, False)).decode(u"ASCII")



        def _fetch_instances(self):
            pass
            if self._io.size() == 12:
                pass

            if self._io.size() == 12:
                pass

            if self._io.size() == 12:
                pass

            if self._io.size() == 12:
                pass

            if  ((self._io.size() != 12) and (self._io.size() > 0)) :
                pass

            _ = self.full_key
            if hasattr(self, '_m_full_key'):
                pass


        @property
        def full_key(self):
            if hasattr(self, '_m_full_key'):
                return self._m_full_key

            if self._io.size() > 0:
                pass
                _pos = self._io.pos()
                self._io.seek(0)
                self._m_full_key = (self._io.read_bytes_term(0, False, True, False)).decode(u"ASCII")
                self._io.seek(_pos)

            return getattr(self, '_m_full_key', None)


    class Sec0TimeRules(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec0TimeRules, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.end_offsets = []
            for i in range(self.num_entries):
                self.end_offsets.append(self._io.read_u4le())

            self.records = []
            for i in range(self.num_entries):
                self.records.append(LmoreCommonData.Sec0TimeRules.TimeRuleSlice(i, self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.end_offsets)):
                pass

            for i in range(len(self.records)):
                pass
                self.records[i]._fetch_instances()


        class TimeRuleSlice(KaitaiStruct):
            def __init__(self, idx, _io, _parent=None, _root=None):
                super(LmoreCommonData.Sec0TimeRules.TimeRuleSlice, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.idx = idx
                self._read()

            def _read(self):
                pass


            def _fetch_instances(self):
                pass
                _ = self.rule
                if hasattr(self, '_m_rule'):
                    pass
                    self._m_rule._fetch_instances()


            @property
            def len_data(self):
                if hasattr(self, '_m_len_data'):
                    return self._m_len_data

                self._m_len_data = (self._parent.data_origin + self._parent.end_offsets[self.idx]) - self.start_off
                return getattr(self, '_m_len_data', None)

            @property
            def rule(self):
                if hasattr(self, '_m_rule'):
                    return self._m_rule

                io = self._parent._io
                _pos = io.pos()
                io.seek(self.start_off)
                self._raw__m_rule = io.read_bytes(self.len_data)
                _io__raw__m_rule = KaitaiStream(BytesIO(self._raw__m_rule))
                self._m_rule = LmoreCommonData.TimeRule(_io__raw__m_rule, self, self._root)
                io.seek(_pos)
                return getattr(self, '_m_rule', None)

            @property
            def start_off(self):
                if hasattr(self, '_m_start_off'):
                    return self._m_start_off

                self._m_start_off = self._parent.data_origin + (0 if self.idx == 0 else self._parent.end_offsets[self.idx - 1])
                return getattr(self, '_m_start_off', None)


        @property
        def data_origin(self):
            if hasattr(self, '_m_data_origin'):
                return self._m_data_origin

            self._m_data_origin = self.num_entries * 4
            return getattr(self, '_m_data_origin', None)


    class Sec1Calendars(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec1Calendars, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.end_offsets = []
            for i in range(self.num_entries):
                self.end_offsets.append(self._io.read_u4le())

            self.records = []
            for i in range(self.num_entries):
                self.records.append(LmoreCommonData.Sec1Calendars.CalendarSlice(i, self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.end_offsets)):
                pass

            for i in range(len(self.records)):
                pass
                self.records[i]._fetch_instances()


        class CalendarSlice(KaitaiStruct):
            def __init__(self, idx, _io, _parent=None, _root=None):
                super(LmoreCommonData.Sec1Calendars.CalendarSlice, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.idx = idx
                self._read()

            def _read(self):
                pass


            def _fetch_instances(self):
                pass
                _ = self.tree
                if hasattr(self, '_m_tree'):
                    pass
                    self._m_tree._fetch_instances()


            @property
            def len_data(self):
                if hasattr(self, '_m_len_data'):
                    return self._m_len_data

                self._m_len_data = (self._parent.data_origin + self._parent.end_offsets[self.idx]) - self.start_off
                return getattr(self, '_m_len_data', None)

            @property
            def start_off(self):
                if hasattr(self, '_m_start_off'):
                    return self._m_start_off

                self._m_start_off = self._parent.data_origin + (0 if self.idx == 0 else self._parent.end_offsets[self.idx - 1])
                return getattr(self, '_m_start_off', None)

            @property
            def tree(self):
                if hasattr(self, '_m_tree'):
                    return self._m_tree

                io = self._parent._io
                _pos = io.pos()
                io.seek(self.start_off)
                self._raw__m_tree = io.read_bytes(self.len_data)
                _io__raw__m_tree = KaitaiStream(BytesIO(self._raw__m_tree))
                self._m_tree = LmoreCommonData.CalendarNode(_io__raw__m_tree, self, self._root)
                io.seek(_pos)
                return getattr(self, '_m_tree', None)


        @property
        def data_origin(self):
            if hasattr(self, '_m_data_origin'):
                return self._m_data_origin

            self._m_data_origin = self.num_entries * 4
            return getattr(self, '_m_data_origin', None)


    class Sec2SpeedTable(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec2SpeedTable, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.end_offsets = []
            for i in range(self.num_entries):
                self.end_offsets.append(self._io.read_u4le())

            self.records = []
            for i in range(self.num_entries):
                self.records.append(LmoreCommonData.Sec2SpeedTable.SpeedSlice(i, self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.end_offsets)):
                pass

            for i in range(len(self.records)):
                pass
                self.records[i]._fetch_instances()


        class SpeedSlice(KaitaiStruct):
            def __init__(self, idx, _io, _parent=None, _root=None):
                super(LmoreCommonData.Sec2SpeedTable.SpeedSlice, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.idx = idx
                self._read()

            def _read(self):
                pass


            def _fetch_instances(self):
                pass
                _ = self.entry
                if hasattr(self, '_m_entry'):
                    pass
                    self._m_entry._fetch_instances()


            @property
            def entry(self):
                if hasattr(self, '_m_entry'):
                    return self._m_entry

                io = self._parent._io
                _pos = io.pos()
                io.seek(self.start_off)
                self._raw__m_entry = io.read_bytes(self.len_data)
                _io__raw__m_entry = KaitaiStream(BytesIO(self._raw__m_entry))
                self._m_entry = LmoreCommonData.SpeedEntry(_io__raw__m_entry, self, self._root)
                io.seek(_pos)
                return getattr(self, '_m_entry', None)

            @property
            def len_data(self):
                if hasattr(self, '_m_len_data'):
                    return self._m_len_data

                self._m_len_data = (self._parent.data_origin + self._parent.end_offsets[self.idx]) - self.start_off
                return getattr(self, '_m_len_data', None)

            @property
            def start_off(self):
                if hasattr(self, '_m_start_off'):
                    return self._m_start_off

                self._m_start_off = self._parent.data_origin + (0 if self.idx == 0 else self._parent.end_offsets[self.idx - 1])
                return getattr(self, '_m_start_off', None)


        @property
        def data_origin(self):
            if hasattr(self, '_m_data_origin'):
                return self._m_data_origin

            self._m_data_origin = self.num_entries * 4
            return getattr(self, '_m_data_origin', None)


    class Sec5AdminSchemas(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec5AdminSchemas, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.end_offsets = []
            for i in range(self.num_entries):
                self.end_offsets.append(self._io.read_u4le())

            self.schemas = []
            for i in range(self.num_entries):
                self.schemas.append(LmoreCommonData.AdminSchema(self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.end_offsets)):
                pass

            for i in range(len(self.schemas)):
                pass
                self.schemas[i]._fetch_instances()



    class Sec6PostalSchemas(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec6PostalSchemas, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.end_offsets = []
            for i in range(self.num_entries):
                self.end_offsets.append(self._io.read_u4le())

            self.schemas = []
            for i in range(self.num_entries):
                self.schemas.append(LmoreCommonData.PostalSchema(self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.end_offsets)):
                pass

            for i in range(len(self.schemas)):
                pass
                self.schemas[i]._fetch_instances()



    class Sec7RoadShields(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec7RoadShields, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.end_offsets = []
            for i in range(self.num_entries):
                self.end_offsets.append(self._io.read_u4le())

            self.records = []
            for i in range(self.num_entries):
                self.records.append(LmoreCommonData.Sec7RoadShields.ShieldSlice(i, self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.end_offsets)):
                pass

            for i in range(len(self.records)):
                pass
                self.records[i]._fetch_instances()


        class ShieldSlice(KaitaiStruct):
            def __init__(self, idx, _io, _parent=None, _root=None):
                super(LmoreCommonData.Sec7RoadShields.ShieldSlice, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.idx = idx
                self._read()

            def _read(self):
                pass


            def _fetch_instances(self):
                pass
                _ = self.entry
                if hasattr(self, '_m_entry'):
                    pass
                    self._m_entry._fetch_instances()


            @property
            def entry(self):
                if hasattr(self, '_m_entry'):
                    return self._m_entry

                io = self._parent._io
                _pos = io.pos()
                io.seek(self.start_off)
                self._raw__m_entry = io.read_bytes(self.len_data)
                _io__raw__m_entry = KaitaiStream(BytesIO(self._raw__m_entry))
                self._m_entry = LmoreCommonData.RoadShieldEntry(_io__raw__m_entry, self, self._root)
                io.seek(_pos)
                return getattr(self, '_m_entry', None)

            @property
            def len_data(self):
                if hasattr(self, '_m_len_data'):
                    return self._m_len_data

                self._m_len_data = (self._parent.data_origin + self._parent.end_offsets[self.idx]) - self.start_off
                return getattr(self, '_m_len_data', None)

            @property
            def start_off(self):
                if hasattr(self, '_m_start_off'):
                    return self._m_start_off

                self._m_start_off = self._parent.data_origin + (0 if self.idx == 0 else self._parent.end_offsets[self.idx - 1])
                return getattr(self, '_m_start_off', None)


        @property
        def data_origin(self):
            if hasattr(self, '_m_data_origin'):
                return self._m_data_origin

            self._m_data_origin = self.num_entries * 4
            return getattr(self, '_m_data_origin', None)


    class Sec8AttrFlags(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec8AttrFlags, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.entries = []
            for i in range(self.num_entries):
                self.entries.append(LmoreCommonData.AttrFlagEntry(self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class Sec9EndpointClasses(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.Sec9EndpointClasses, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.entries = []
            for i in range(self.num_entries):
                self.entries.append(LmoreCommonData.EndpointClassEntry(self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.entries)):
                pass
                self.entries[i]._fetch_instances()



    class SecLangTable(KaitaiStruct):
        def __init__(self, num_entries, _io, _parent=None, _root=None):
            super(LmoreCommonData.SecLangTable, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_entries = num_entries
            self._read()

        def _read(self):
            self.end_offsets = []
            for i in range(self.num_entries):
                self.end_offsets.append(self._io.read_u4le())

            self.codes = []
            for i in range(self.num_entries):
                self.codes.append((KaitaiStream.bytes_terminate(self._io.read_bytes(4), 0, False)).decode(u"ASCII"))



        def _fetch_instances(self):
            pass
            for i in range(len(self.end_offsets)):
                pass

            for i in range(len(self.codes)):
                pass



    class SectionHdr(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.SectionHdr, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.count = self._io.read_u4le()
            self.len_bytes = self._io.read_u4le()


        def _fetch_instances(self):
            pass


    class SpeedEntry(KaitaiStruct):
        """Section 2 directional speed string:
        Fetched from globalCategoryTable+0x18 by 0x103cacc8 -> 0x103c8144 -> 0x103addc4
        via field-6 loader 0x103cae44 (and edge lazy loader 0x103c6008).
        Parsed by 0x105b0d1c (splitting on '|' via 0x105b0b3c, reading %VD=<role>
        and optional %VT=<csv> gating on '0'/'11', integers via CoreDLL Ordinal_993):
        NUL-terminated ASCII '<v>%VD=<role>' or '<v1>%VD=2|<v2>%VD=3' (plus single-
        direction '%VD=2' or '%VD=3' on F11; 0 stock %VT= entries across 4 cards).
        Direct consumers: edge lookup 0x104bba78 (call 0x104bbe8c -> +0x0c/+0x0e ->
        0x100d1ff8/0x100d23d0 scale *2.4953 -> +0x5c/+0x5e -> 0x101bdfc0 / 0x101e967c)
        and provider lookup 0x10503538 (call 0x105035f4 -> +0x07 -> 0x100c69a8/0x100c6ac8).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.SpeedEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            if self._io.size() > 0:
                pass
                self._raw_body = self._io.read_bytes(self._io.size() - 1)
                _io__raw_body = KaitaiStream(BytesIO(self._raw_body))
                self.body = LmoreCommonData.SpeedEntry.SpeedBody(_io__raw_body, self, self._root)

            if self._io.size() > 0:
                pass
                self.nul = self._io.read_u1()



        def _fetch_instances(self):
            pass
            if self._io.size() > 0:
                pass
                self.body._fetch_instances()

            if self._io.size() > 0:
                pass

            _ = self.raw_text
            if hasattr(self, '_m_raw_text'):
                pass


        class SpeedBody(KaitaiStruct):
            def __init__(self, _io, _parent=None, _root=None):
                super(LmoreCommonData.SpeedEntry.SpeedBody, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self._read()

            def _read(self):
                self.terms = []
                i = 0
                while not self._io.is_eof():
                    self.terms.append(LmoreCommonData.SpeedEntry.SpeedTerm(self._io, self, self._root))
                    i += 1



            def _fetch_instances(self):
                pass
                for i in range(len(self.terms)):
                    pass
                    self.terms[i]._fetch_instances()



        class SpeedTerm(KaitaiStruct):
            def __init__(self, _io, _parent=None, _root=None):
                super(LmoreCommonData.SpeedEntry.SpeedTerm, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self._read()

            def _read(self):
                self.speed_text = (self._io.read_bytes_term(37, False, True, False)).decode(u"ASCII")
                if (not (self._io.is_eof())):
                    pass
                    self.tag_text = (self._io.read_bytes_term(124, False, True, False)).decode(u"ASCII")



            def _fetch_instances(self):
                pass
                if (not (self._io.is_eof())):
                    pass



        @property
        def raw_text(self):
            if hasattr(self, '_m_raw_text'):
                return self._m_raw_text

            if self._io.size() > 0:
                pass
                _pos = self._io.pos()
                self._io.seek(0)
                self._m_raw_text = (self._io.read_bytes_term(0, False, True, False)).decode(u"ASCII")
                self._io.seek(_pos)

            return getattr(self, '_m_raw_text', None)


    class TimeRule(KaitaiStruct):
        """Section 0 timezone rule (0x10399580 / 0x103b4a74, raw read 0x1039997c,
        point/window wrappers 0x103996d8 / 0x1039ad54):
        s2 standard UTC offset in minutes, s1 daylight adjustment in minutes,
        and an optional calendar_node DST transition predicate starting at byte 3
        when len > 3 (100% AST match across A4, A12, F11, and K8).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreCommonData.TimeRule, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            if self._io.size() >= 3:
                pass
                self.utc_offset_min = self._io.read_s2le()

            if self._io.size() >= 3:
                pass
                self.dst_delta_min = self._io.read_s1()

            if  ((self._io.size() >= 3) and ((not (self._io.is_eof())))) :
                pass
                self._raw_calendar_rule = self._io.read_bytes_full()
                _io__raw_calendar_rule = KaitaiStream(BytesIO(self._raw_calendar_rule))
                self.calendar_rule = LmoreCommonData.CalendarNode(_io__raw_calendar_rule, self, self._root)

            if self._io.size() < 3:
                pass
                self.raw_stub = self._io.read_bytes_full()



        def _fetch_instances(self):
            pass
            if self._io.size() >= 3:
                pass

            if self._io.size() >= 3:
                pass

            if  ((self._io.size() >= 3) and ((not (self._io.is_eof())))) :
                pass
                self.calendar_rule._fetch_instances()

            if self._io.size() < 3:
                pass


        @property
        def has_dst_rule(self):
            if hasattr(self, '_m_has_dst_rule'):
                return self._m_has_dst_rule

            self._m_has_dst_rule = self._io.size() > 3
            return getattr(self, '_m_has_dst_rule', None)



