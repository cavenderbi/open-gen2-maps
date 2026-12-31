# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO
import bigend128_s
import bigend128_u


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class LmoreShapesAttribute(KaitaiStruct):
    """Decompressed shapes_attribute.binary record body parsed by
    ShapesAttribute_ParseTailRecord (0x103c1438).
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(LmoreShapesAttribute, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.time_rule_index = self._io.read_u1()
        self.default_name_val = self._io.read_u1()
        self.default_phoneme_val = self._io.read_u1()
        self.declared_segment_section_len = bigend128_u.Bigend128U(self._io)
        if self.declared_segment_section_len.value != 0:
            pass
            self.segment_section = LmoreShapesAttribute.SegSection(self._io, self, self._root)

        self.admin_leading_value = bigend128_u.Bigend128U(self._io)
        if self.admin_leading_value.value != 0:
            pass
            self.admin_block = LmoreShapesAttribute.AdminSection(self._io, self, self._root)

        if self.admin_leading_value.value == 0:
            pass
            self.trailing_records = []
            i = 0
            while not self._io.is_eof():
                self.trailing_records.append(LmoreShapesAttribute.TrailingPayloadFrame(self._io, self, self._root))
                i += 1


        if self.admin_leading_value.value != 0:
            pass
            self.tail_entry_count = bigend128_u.Bigend128U(self._io)

        if self.admin_leading_value.value != 0:
            pass
            self.tail_and_trailing_raw = self._io.read_bytes_full()



    def _fetch_instances(self):
        pass
        self.declared_segment_section_len._fetch_instances()
        if self.declared_segment_section_len.value != 0:
            pass
            self.segment_section._fetch_instances()

        self.admin_leading_value._fetch_instances()
        if self.admin_leading_value.value != 0:
            pass
            self.admin_block._fetch_instances()

        if self.admin_leading_value.value == 0:
            pass
            for i in range(len(self.trailing_records)):
                pass
                self.trailing_records[i]._fetch_instances()


        if self.admin_leading_value.value != 0:
            pass
            self.tail_entry_count._fetch_instances()

        if self.admin_leading_value.value != 0:
            pass


    class AdminSection(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.AdminSection, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.country_list = LmoreShapesAttribute.SimpleStrList(self._io, self, self._root)
            self.admin_tag_list = LmoreShapesAttribute.TagStrList(self._io, self, self._root)
            self.zip_list = LmoreShapesAttribute.SimpleStrList(self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.country_list._fetch_instances()
            self.admin_tag_list._fetch_instances()
            self.zip_list._fetch_instances()


    class AuxMovementByte(KaitaiStruct):
        """Auxiliary movement vector entry inside f11_bit9_extension (flag bit 1, ext+0x14).
        Forwarded via Query_AuxVec (0x103acf3c) -> RF_SetAuxVec (0x1048273c) ->
        RF_GetAuxVec (0x1048293c), read solely at 0x100d2ba8 pushing raw bytes into
        [360B_ADAS_struct + 0xd8] (0x101bffc0 inside 0x100d1ff8 / 0x101e34cc).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.AuxMovementByte, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.raw = self._io.read_u1()


        def _fetch_instances(self):
            pass

        @property
        def is_arrival(self):
            if hasattr(self, '_m_is_arrival'):
                return self._m_is_arrival

            self._m_is_arrival = self.raw & 64 != 0
            return getattr(self, '_m_is_arrival', None)

        @property
        def movement_code(self):
            if hasattr(self, '_m_movement_code'):
                return self._m_movement_code

            self._m_movement_code = self.raw >> 4 & 3
            return getattr(self, '_m_movement_code', None)

        @property
        def movement_slot(self):
            if hasattr(self, '_m_movement_slot'):
                return self._m_movement_slot

            self._m_movement_slot = self.raw & 1
            return getattr(self, '_m_movement_slot', None)

        @property
        def owner_to_peer(self):
            if hasattr(self, '_m_owner_to_peer'):
                return self._m_owner_to_peer

            self._m_owner_to_peer = self.raw & 128 != 0
            return getattr(self, '_m_owner_to_peer', None)

        @property
        def reserved_bits(self):
            """Always 0 across all 98,208 F11 aux bytes; no MyGlobal consumer masks 0x0e after 0x100d2ba8 push into ADAS +0xd8."""
            if hasattr(self, '_m_reserved_bits'):
                return self._m_reserved_bits

            self._m_reserved_bits = self.raw >> 1 & 7
            return getattr(self, '_m_reserved_bits', None)


    class Bit10Body(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit10Body, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.items = []
            i = 0
            while not self._io.is_eof():
                self.items.append(LmoreShapesAttribute.TrailingStringItem(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            for i in range(len(self.items)):
                pass
                self.items[i]._fetch_instances()



    class Bit5BTail(KaitaiStruct):
        """Category 'B' bit-run tail inside bit 5 (0x103cbe10)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit5BTail, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.head = LmoreShapesAttribute.Bit5TailGroup(0, 0, self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.head._fetch_instances()


    class Bit5Element(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit5Element, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.tag = self._io.read_u1()
            self.value = bigend128_u.Bigend128U(self._io)
            if self.category == 66:
                pass
                self.tail = LmoreShapesAttribute.Bit5BTail(self._io, self, self._root)



        def _fetch_instances(self):
            pass
            self.value._fetch_instances()
            if self.category == 66:
                pass
                self.tail._fetch_instances()


        @property
        def category(self):
            if hasattr(self, '_m_category'):
                return self._m_category

            self._m_category = self.tag & 127
            return getattr(self, '_m_category', None)

        @property
        def is_last(self):
            if hasattr(self, '_m_is_last'):
                return self._m_is_last

            self._m_is_last = self.tag & 128 != 0
            return getattr(self, '_m_is_last', None)


    class Bit5TailGroup(KaitaiStruct):
        def __init__(self, prev_codes, prev_low_codes, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit5TailGroup, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.prev_codes = prev_codes
            self.prev_low_codes = prev_low_codes
            self._read()

        def _read(self):
            self.run_raw = self._io.read_bits_int_be(2)
            self.c0 = self._io.read_bits_int_be(2)
            if self.run_raw >= 1:
                pass
                self.c1 = self._io.read_bits_int_be(2)

            if self.run_raw >= 2:
                pass
                self.c2 = self._io.read_bits_int_be(2)

            if  ((self.run_raw < 3) and (self.total_low_codes_here > 0)) :
                pass
                self.extra_vals = []
                for i in range(self.total_low_codes_here):
                    self.extra_vals.append(self._io.read_bits_int_be(2))


            if self.run_raw < 3:
                pass
                self.align_before_values = self._io.read_bytes(0)

            if self.run_raw < 3:
                pass
                self.values = []
                for i in range(self.total_codes_here):
                    self.values.append(bigend128_u.Bigend128U(self._io))


            if self.run_raw == 3:
                pass
                self.next = LmoreShapesAttribute.Bit5TailGroup(self.total_codes_here, self.total_low_codes_here, self._io, self, self._root)



        def _fetch_instances(self):
            pass
            if self.run_raw >= 1:
                pass

            if self.run_raw >= 2:
                pass

            if  ((self.run_raw < 3) and (self.total_low_codes_here > 0)) :
                pass
                for i in range(len(self.extra_vals)):
                    pass


            if self.run_raw < 3:
                pass

            if self.run_raw < 3:
                pass
                for i in range(len(self.values)):
                    pass
                    self.values[i]._fetch_instances()


            if self.run_raw == 3:
                pass
                self.next._fetch_instances()


        @property
        def entries_here(self):
            if hasattr(self, '_m_entries_here'):
                return self._m_entries_here

            self._m_entries_here = (3 if self.run_raw == 3 else (self.run_raw + 1))
            return getattr(self, '_m_entries_here', None)

        @property
        def low_here(self):
            if hasattr(self, '_m_low_here'):
                return self._m_low_here

            self._m_low_here = (((1 if self.c0 <= 1 else 0) + (1 if  ((self.run_raw >= 1) and (self.c1 <= 1))  else 0)) + (1 if  ((self.run_raw >= 2) and (self.c2 <= 1))  else 0))
            return getattr(self, '_m_low_here', None)

        @property
        def total_codes_here(self):
            if hasattr(self, '_m_total_codes_here'):
                return self._m_total_codes_here

            self._m_total_codes_here = (self.prev_codes + self.entries_here)
            return getattr(self, '_m_total_codes_here', None)

        @property
        def total_low_codes_here(self):
            if hasattr(self, '_m_total_low_codes_here'):
                return self._m_total_low_codes_here

            self._m_total_low_codes_here = (self.prev_low_codes + self.low_here)
            return getattr(self, '_m_total_low_codes_here', None)


    class Bit6Body(KaitaiStruct):
        """Subfields of category_bit6 (0x103cae44).
        - section2_index: common_data sec 2 directional speed strings (<v>%VD=...).
          Consumed by RF_GetSpeed (0x10482684) -> 0x100d23dc..0x100d248c and by
          0x100c6b04..0x100c6c8c (using default speed table 0x107f79b8[0..15] =
          [131,115,95,90,80,70,60,55,50,45,40,35,30,20,8,5] km/h); both scale via
          floor(speed * 2.4953 + 0.5) (equatorial microdeg/s).
        - flag_bit5 (cat+0x15a): RF_GetBit6Bit5 (0x102f4398) gates 12 feature/render paths
          (0x103629b4..0x1036b458), skipping them when nonzero.
        - low_two_bits (cat+0x144): RF_GetBit6Low2 (0x1048279c) -> [248B_obj+0x60] (0x100d23c8)
          and output at 0x10053a2c.
        """
        def __init__(self, flags_byte, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit6Body, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.flags_byte = flags_byte
            self._read()

        def _read(self):
            if self.has_section2_ref:
                pass
                self.section2_index = bigend128_u.Bigend128U(self._io)

            if self.raw_cond_count == 7:
                pass
                self.ext_cond_count = self._io.read_u1()

            if self.cond_count > 0:
                pass
                self.cond_headers = []
                for i in range(self.cond_count):
                    self.cond_headers.append(LmoreShapesAttribute.Bit6CondHeader(self._io, self, self._root))


            if self.cond_count > 0:
                pass
                self.align_after_cond_headers = self._io.read_bytes(0)

            if self.cond_count > 0:
                pass
                self.cond_coords = []
                for i in range(self.cond_count):
                    self.cond_coords.append(LmoreShapesAttribute.Bit6CondCoords(self._io, self, self._root))


            if self.has_string_items:
                pass
                self.items = []
                i = 0
                while not self._io.is_eof():
                    self.items.append(LmoreShapesAttribute.TrailingStringItem(self._io, self, self._root))
                    i += 1




        def _fetch_instances(self):
            pass
            if self.has_section2_ref:
                pass
                self.section2_index._fetch_instances()

            if self.raw_cond_count == 7:
                pass

            if self.cond_count > 0:
                pass
                for i in range(len(self.cond_headers)):
                    pass
                    self.cond_headers[i]._fetch_instances()


            if self.cond_count > 0:
                pass

            if self.cond_count > 0:
                pass
                for i in range(len(self.cond_coords)):
                    pass
                    self.cond_coords[i]._fetch_instances()


            if self.has_string_items:
                pass
                for i in range(len(self.items)):
                    pass
                    self.items[i]._fetch_instances()



        @property
        def cond_count(self):
            if hasattr(self, '_m_cond_count'):
                return self._m_cond_count

            self._m_cond_count = (self.ext_cond_count if self.raw_cond_count == 7 else self.raw_cond_count)
            return getattr(self, '_m_cond_count', None)

        @property
        def flag_bit5(self):
            if hasattr(self, '_m_flag_bit5'):
                return self._m_flag_bit5

            self._m_flag_bit5 = self.flags_byte & 32 != 0
            return getattr(self, '_m_flag_bit5', None)

        @property
        def has_section2_ref(self):
            if hasattr(self, '_m_has_section2_ref'):
                return self._m_has_section2_ref

            self._m_has_section2_ref = self.flags_byte & 128 != 0
            return getattr(self, '_m_has_section2_ref', None)

        @property
        def has_string_items(self):
            if hasattr(self, '_m_has_string_items'):
                return self._m_has_string_items

            self._m_has_string_items = self.flags_byte & 64 != 0
            return getattr(self, '_m_has_string_items', None)

        @property
        def low_two_bits(self):
            if hasattr(self, '_m_low_two_bits'):
                return self._m_low_two_bits

            self._m_low_two_bits = self.flags_byte & 3
            return getattr(self, '_m_low_two_bits', None)

        @property
        def raw_cond_count(self):
            if hasattr(self, '_m_raw_cond_count'):
                return self._m_raw_cond_count

            self._m_raw_cond_count = self.flags_byte >> 2 & 7
            return getattr(self, '_m_raw_cond_count', None)


    class Bit6CondCoords(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit6CondCoords, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.val0 = bigend128_s.Bigend128S(self._io)
            self.val1 = bigend128_s.Bigend128S(self._io)


        def _fetch_instances(self):
            pass
            self.val0._fetch_instances()
            self.val1._fetch_instances()


    class Bit6CondHeader(KaitaiStruct):
        """Packed MSB-first condition header (6 bits per condition, byte-aligned after loop).
        Cat_FilterBit6Conds (0x103a5830, cap 32, returning -15 above) filters 16-byte
        entries solely by selector (excluding 1 when query bit 15 == 0, else 2) into
        Wrap_Bit6Conds (0x103989b0) -> 0x10503b7c (0x1009c2a4 vector / 0x104ee9b0 getter);
        0x100c6ffc reads selector and signed coords, leaving the 4-bit code unused.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit6CondHeader, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.selector = self._io.read_bits_int_be(2)
            self.code = self._io.read_bits_int_be(4)


        def _fetch_instances(self):
            pass


    class Bit7Block(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit7Block, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.count_minus_1 = self._io.read_bits_int_be(3)
            self.has_sequence = self._io.read_bits_int_be(1) != 0
            self.has_trailer = self._io.read_bits_int_be(1) != 0
            self.rec_count_raw = self._io.read_bits_int_be(3)
            if self.rec_count_raw == 7:
                pass
                self.rec_count_ext = self._io.read_bits_int_be(8)

            if  ((self.has_sequence) and (self.count_minus_1 > 0)) :
                pass
                self.sequence = []
                for i in range(self.count_minus_1):
                    self.sequence.append(self._io.read_bits_int_be(1) != 0)


            self.align_after_header = self._io.read_bytes(0)
            if self.rec_count > 0:
                pass
                self.records = []
                for i in range(self.rec_count):
                    self.records.append(LmoreShapesAttribute.Bit7Record(self._io, self, self._root))


            if self.has_trailer:
                pass
                self.trailer = []
                for i in range(self.count):
                    self.trailer.append(self._io.read_u2le())




        def _fetch_instances(self):
            pass
            if self.rec_count_raw == 7:
                pass

            if  ((self.has_sequence) and (self.count_minus_1 > 0)) :
                pass
                for i in range(len(self.sequence)):
                    pass


            if self.rec_count > 0:
                pass
                for i in range(len(self.records)):
                    pass
                    self.records[i]._fetch_instances()


            if self.has_trailer:
                pass
                for i in range(len(self.trailer)):
                    pass



        @property
        def count(self):
            if hasattr(self, '_m_count'):
                return self._m_count

            self._m_count = self.count_minus_1 + 1
            return getattr(self, '_m_count', None)

        @property
        def rec_count(self):
            if hasattr(self, '_m_rec_count'):
                return self._m_rec_count

            self._m_rec_count = (self.rec_count_ext if self.rec_count_raw == 7 else self.rec_count_raw)
            return getattr(self, '_m_rec_count', None)


    class Bit7Record(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Bit7Record, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.category = self._io.read_u1()
            self.value = bigend128_u.Bigend128U(self._io)
            if self.category == 66:
                pass
                self.mask = self._io.read_u1()



        def _fetch_instances(self):
            pass
            self.value._fetch_instances()
            if self.category == 66:
                pass



    class BitBranchExtraU16(KaitaiStruct):
        """Extra u2 shield key slot gated on code==2 in 0x103c9304 -> 0x103c903c.
        When != 0xffff (-1), 0x103c917c calls 0x103addc4 on common_data section 7
        (road_shield_entry '01CCCSSSSSS') and emits a type-6 attribute entry
        (flags=[0x1082aeb4]); code==4 entries emit section 3/4 language strings.
        """
        def __init__(self, is_set, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.BitBranchExtraU16, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.is_set = is_set
            self._read()

        def _read(self):
            if self.is_set:
                pass
                self.value = self._io.read_u2le()



        def _fetch_instances(self):
            pass
            if self.is_set:
                pass



    class BitBranchGroup(KaitaiStruct):
        def __init__(self, prev_codes, prev_n2, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.BitBranchGroup, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.prev_codes = prev_codes
            self.prev_n2 = prev_n2
            self._read()

        def _read(self):
            self.run_raw = self._io.read_bits_int_be(2)
            self.c0 = self._io.read_bits_int_be(2)
            if self.run_raw >= 1:
                pass
                self.c1 = self._io.read_bits_int_be(2)

            if self.run_raw >= 2:
                pass
                self.c2 = self._io.read_bits_int_be(2)

            if  ((self.run_raw < 3) and (self.total_n2_here > 0)) :
                pass
                self.extra_enabled = self._io.read_bits_int_be(1) != 0

            if  ((self.run_raw < 3) and (self.total_n2_here > 0) and (self.extra_enabled)) :
                pass
                self.extra_flags = []
                for i in range(self.total_n2_here):
                    self.extra_flags.append(self._io.read_bits_int_be(1) != 0)


            if self.run_raw < 3:
                pass
                self.align_before_values = self._io.read_bytes(0)

            if self.run_raw < 3:
                pass
                self.values = []
                for i in range(self.total_codes_here):
                    self.values.append(bigend128_u.Bigend128U(self._io))


            if  ((self.run_raw < 3) and (self.total_n2_here > 0) and (self.extra_enabled)) :
                pass
                self.extra_u16_slots = []
                for i in range(self.total_n2_here):
                    self.extra_u16_slots.append(LmoreShapesAttribute.BitBranchExtraU16(self.extra_flags[i], self._io, self, self._root))


            if self.run_raw == 3:
                pass
                self.next = LmoreShapesAttribute.BitBranchGroup(self.total_codes_here, self.total_n2_here, self._io, self, self._root)



        def _fetch_instances(self):
            pass
            if self.run_raw >= 1:
                pass

            if self.run_raw >= 2:
                pass

            if  ((self.run_raw < 3) and (self.total_n2_here > 0)) :
                pass

            if  ((self.run_raw < 3) and (self.total_n2_here > 0) and (self.extra_enabled)) :
                pass
                for i in range(len(self.extra_flags)):
                    pass


            if self.run_raw < 3:
                pass

            if self.run_raw < 3:
                pass
                for i in range(len(self.values)):
                    pass
                    self.values[i]._fetch_instances()


            if  ((self.run_raw < 3) and (self.total_n2_here > 0) and (self.extra_enabled)) :
                pass
                for i in range(len(self.extra_u16_slots)):
                    pass
                    self.extra_u16_slots[i]._fetch_instances()


            if self.run_raw == 3:
                pass
                self.next._fetch_instances()


        @property
        def entries_here(self):
            if hasattr(self, '_m_entries_here'):
                return self._m_entries_here

            self._m_entries_here = (3 if self.run_raw == 3 else (self.run_raw + 1))
            return getattr(self, '_m_entries_here', None)

        @property
        def n2_here(self):
            if hasattr(self, '_m_n2_here'):
                return self._m_n2_here

            self._m_n2_here = (((1 if self.c0 == 2 else 0) + (1 if  ((self.run_raw >= 1) and (self.c1 == 2))  else 0)) + (1 if  ((self.run_raw >= 2) and (self.c2 == 2))  else 0))
            return getattr(self, '_m_n2_here', None)

        @property
        def total_codes_here(self):
            if hasattr(self, '_m_total_codes_here'):
                return self._m_total_codes_here

            self._m_total_codes_here = (self.prev_codes + self.entries_here)
            return getattr(self, '_m_total_codes_here', None)

        @property
        def total_n2_here(self):
            if hasattr(self, '_m_total_n2_here'):
                return self._m_total_n2_here

            self._m_total_n2_here = (self.prev_n2 + self.n2_here)
            return getattr(self, '_m_total_n2_here', None)


    class CategoryBit1(KaitaiStruct):
        """Presence-mask bits 0/1 field (MyGlobal 0x103c9304 -> 0x103c6a68).
        Populates cat+0x58 / cat+0x5c (0x504-stride shield/language slots + type-6
        bit_branch_extra_u16), copied to edge+0x1c / edge+0x20 (0x103c6110) and read
        via 0x103c654c (wrapper 0x103ac768). MyEarly (0x10333dec -> 0x10331d4c) passes
        category word bit 9 into this decoder, whereas MyGlobal passes 0 (0x103cc6b4).
        """
        def __init__(self, has_bit0, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CategoryBit1, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.has_bit0 = has_bit0
            self._read()

        def _read(self):
            if self.has_bit0:
                pass
                self.varint_val = bigend128_u.Bigend128U(self._io)

            if (not (self.has_bit0)):
                pass
                self.bit_branch = LmoreShapesAttribute.TrailingBitBranch(self._io, self, self._root)



        def _fetch_instances(self):
            pass
            if self.has_bit0:
                pass
                self.varint_val._fetch_instances()

            if (not (self.has_bit0)):
                pass
                self.bit_branch._fetch_instances()



    class CategoryBit10(KaitaiStruct):
        """Presence-mask bit 10 counted string items (0x103c8e98 -> 0x103c7c34).
        Parsed by Wrap_Bit10Strings (0x103986fc) -> 0x10505be0 -> Bit10_MediaParse
        (0x104fc7bc / 0x104fbde8 / 0x104fb67c) and length-prefixed extractor 0x104f40fc.
        Prefixes: 'B' (type 1, always paired 1:1 with 'E' across A4/A12/K8), 'C' (type 4),
        'E' (type 2). Absent on F11 (0 items). Validated across 100% of A4 (43,011 items),
        A12 (47,606 items), and K8 (4,931 items): every 'B' item follows
        `B<decimal_id>;<part_1>|<part_2>|...|<part_k>;`, where each `|`-part concatenates
        `<tag><decimal_len>,<N bytes>` tokens `%MN=`, `%ML=`, `%MD=`, `%MT=`, plus `%EA=`
        at the end of the final part.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CategoryBit10, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.byte_len = bigend128_u.Bigend128U(self._io)
            self._raw_body = self._io.read_bytes(self.byte_len.value)
            _io__raw_body = KaitaiStream(BytesIO(self._raw_body))
            self.body = LmoreShapesAttribute.Bit10Body(_io__raw_body, self, self._root)


        def _fetch_instances(self):
            pass
            self.byte_len._fetch_instances()
            self.body._fetch_instances()


    class CategoryBit12(KaitaiStruct):
        """Presence-mask bit 12 field (MyGlobal 0x103c8d28 -> cat+0x14, copied by
        0x103c6108 to edge+0x24; getters 0x103c6584 [callers 0x103acba4, 0x103dec38]
        and 0x103c64a4 [callers 0x103ac578, 0x103dec54]); F11 uses it as an ADAS
        ordinal indexing adas.binary. (Sibling category_bit15 bit15_byte at cat+0x10,
        0x103c8d80 -> edge+0x70, is consumed by 0x103a5920 at 0x10398a38.)
        MyEarly difference (0x103355d0..0x103357b4): MyEarly omits bit 12 here and
        instead reads a 1-byte signed s1 for bit 12 at the very end after bit 5.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CategoryBit12, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.adas_ordinal = bigend128_u.Bigend128U(self._io)


        def _fetch_instances(self):
            pass
            self.adas_ordinal._fetch_instances()


    class CategoryBit2(KaitaiStruct):
        """Presence-mask bit 2 high-bit-terminated byte list (MyGlobal 0x103c8db8 ->
        0x103c6988). Each 7-bit payload byte b undergoes bit permutation
        ((b & 7) << 4) | ((b & 0x18) >> 1) | ((b & 0x40) >> 5) | ((b & 0x20) >> 5)
        and appends into a string at cat+0x18 (copied to edge+0x3c; reverse traversal
        toggles bit 0 ^= 1 in 0x103a5ae4). Exposed by 0x103c63f4 -> wrapper
        0x103ac92c (zero direct BL callers in NavMapPluginMyGlobal.dll).
        MyEarly difference (0x103356a8 -> 0x103356c4): decodes bit 6 (0x103349b0)
        before bit 2 (0x1033399c), allocates 642-byte bit 10 slots vs MyGlobal's
        1284-byte slots, and has no f11_bit9_extension or ADAS consumer.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CategoryBit2, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.items = []
            i = 0
            while True:
                _ = self._io.read_u1()
                self.items.append(_)
                if _ & 128 != 0:
                    break
                i += 1


        def _fetch_instances(self):
            pass
            for i in range(len(self.items)):
                pass



    class CategoryBit5(KaitaiStruct):
        """Presence-mask bit 5 B/C/E category chain (0x103cc4bc -> 0x103cbd10 -> 0x103cbe10).
        Populates 0x504-stride name/phoneme string slots via 0x103e0370 (%ON=, %PN=, %&R=,
        %@X=, %@T=1,B|T|% and phoneme type-4); consumed by Wrap_Bit5Strings (0x103986b0)
        at 0x104b7e60..0x104b8250 (0x104b3f48 checking types 1/2/4) and 0x10505b20.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CategoryBit5, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.elements = []
            i = 0
            while True:
                _ = LmoreShapesAttribute.Bit5Element(self._io, self, self._root)
                self.elements.append(_)
                if _.is_last:
                    break
                i += 1


        def _fetch_instances(self):
            pass
            for i in range(len(self.elements)):
                pass
                self.elements[i]._fetch_instances()



    class CategoryBit6(KaitaiStruct):
        """Presence-mask bit 6 section-2 reference, packed conditions, and optional string items (0x103cae44)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CategoryBit6, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.byte_len = bigend128_u.Bigend128U(self._io)
            self.flags_byte = self._io.read_u1()
            self._raw_body = self._io.read_bytes(self.byte_len.value)
            _io__raw_body = KaitaiStream(BytesIO(self._raw_body))
            self.body = LmoreShapesAttribute.Bit6Body(self.flags_byte, _io__raw_body, self, self._root)


        def _fetch_instances(self):
            pass
            self.byte_len._fetch_instances()
            self.body._fetch_instances()


    class CategoryBit7(KaitaiStruct):
        """Presence-mask bit 7 'B'/'C'/'E' category record field (0x103c9408 -> 0x103c790c);
        two 180-byte native blocks when header chain is non-empty (Cat_GetBit7 0x103a5bd8
        copies block0 at cat+0x60 and [cat+0x114] when chained, reversing on clear dir bit).
        Consumed by Wrap_Bit7 (0x103988d0) at 0x10501b88 (road class {2,3,13,15}),
        0x10501ddc (motorway/highway types 9/1/2), and 0x105037f0 (route/lane builder 0x104f5750).
        """
        def __init__(self, has_chain, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CategoryBit7, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.has_chain = has_chain
            self._read()

        def _read(self):
            self.block0 = LmoreShapesAttribute.Bit7Block(self._io, self, self._root)
            if self.has_chain:
                pass
                self.block1 = LmoreShapesAttribute.Bit7Block(self._io, self, self._root)



        def _fetch_instances(self):
            pass
            self.block0._fetch_instances()
            if self.has_chain:
                pass
                self.block1._fetch_instances()



    class CurvatureRanksBlock(KaitaiStruct):
        """Packed MSB-first 10-bit curvature ranks (sentinel 1023; midpoint 511), byte-padded."""
        def __init__(self, entry_count, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.CurvatureRanksBlock, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.entry_count = entry_count
            self._read()

        def _read(self):
            self.ranks = []
            for i in range(self.entry_count):
                self.ranks.append(self._io.read_bits_int_be(10))



        def _fetch_instances(self):
            pass
            for i in range(len(self.ranks)):
                pass



    class F11Bit9Extension(KaitaiStruct):
        """F11 primary-mask bit-9 trailing geometry-profile / auxiliary vector extension
        (0x103cc224 -> 0x103cb868, docs/f11-attribute-extension.md).
        Verified across all 11,279,052 F11 extensions spanning all 15 flag bytes (0x02,
        0xc0, 0xc4, 0xcc, 0xce, 0xd0, 0xd4, 0xdc, 0xde, 0xf0, 0xf2, 0xf4, 0xf6, 0xfc,
        0xfe; 0 on A4/A12/K8). Profile builders F11Ext_BuildEdge1 (0x103c53a4 at 0x103c6304,
        forward) & F11Ext_BuildEdge0 (0x103c47dc at 0x103c63dc via 0x103c6354, opposite):
        term_u16_a ([ext+0x42]) & high_items ([ext+0x24]) attach at category index 0,
        while term_u16_b ([ext+0x44]) & low_items ([ext+0x34]) attach at cat_end - 1;
        reverse-edge builder fills missing endpoints with sentinel 91000, negates grade_words,
        reverses curvature_col as 1022 - rank (preserving 1023), and shifts heading_col by +/-127.
        ADASIS v2 ProfileShort (<PS>, 0x100d2ca0 -> 0x101d1200 -> 0x101d0104) physical units:
          - curvature_col: ADASIS v2 10-bit non-linear Curvature code passed unmodified
            to ProfileType=1 (0x101d0284; midpoint 511, unknown 1023).
          - grade_words (s2): slope angle in 0.001 degrees (millidegrees; missing
            sentinel 91000 mapped to 1023 at 0x101caf68). ProfileType=4 (0x101d037c)
            computes round(tan(angle * pi/180000) * 1000.0 + 511.5) -> ADASIS v2
            Linear Slope in 0.1% grade units centered at 511 (0..1022 = -51.1%..+51.1%).
          - heading_col (u1): quantized angle in 1.417 deg units (0..254, sentinel 255).
            0x101cb5d4 / 0x101cbadc reverses via (b <= 127 ? b + 127 : b - 127) and
            scales by * 1.417 -> integer degrees (unknown 1023); ProfileType=8
            (0x101d02a4) converts back via * 0.7057163020465772 (1/1.417) + 0.5.
        """
        def __init__(self, run_sum, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.F11Bit9Extension, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.run_sum = run_sum
            self._read()

        def _read(self):
            self.flag_byte = self._io.read_u1()
            if self.has_aux_vec:
                pass
                self.aux_len = self._io.read_u1()

            if self.has_aux_vec:
                pass
                self.aux_vals = []
                for i in range(self.aux_len):
                    self.aux_vals.append(LmoreShapesAttribute.AuxMovementByte(self._io, self, self._root))


            if self.has_base_len:
                pass
                self.base_len = bigend128_u.Bigend128U(self._io)

            if self.has_nib_counts:
                pass
                self.nib_counts = self._io.read_u1()

            if  ((self.has_pairs_cols) and (self.column_entry_count > 0)) :
                pass
                self.heading_col = []
                for i in range(self.column_entry_count):
                    self.heading_col.append(self._io.read_u1())


            if  ((self.has_pairs_cols) and (self.column_entry_count > 0)) :
                pass
                self._raw_curvature_col = self._io.read_bytes((self.column_entry_count * 10 + 7) // 8)
                _io__raw_curvature_col = KaitaiStream(BytesIO(self._raw_curvature_col))
                self.curvature_col = LmoreShapesAttribute.CurvatureRanksBlock(self.column_entry_count, _io__raw_curvature_col, self, self._root)

            if  ((self.has_grade_words) and (self.column_entry_count > 0)) :
                pass
                self.grade_words = []
                for i in range(self.column_entry_count):
                    self.grade_words.append(self._io.read_s2le())


            if  ((self.has_high_items) and (self.packed32_hi_count > 0)) :
                pass
                self._raw_high_items = []
                self.high_items = []
                for i in range(self.packed32_hi_count):
                    self._raw_high_items.append(self._io.read_bytes(4))
                    _io__raw_high_items = KaitaiStream(BytesIO(self._raw_high_items[i]))
                    self.high_items.append(LmoreShapesAttribute.Packed32Item(_io__raw_high_items, self, self._root))


            if  ((self.has_low_items) and (self.packed32_lo_count > 0)) :
                pass
                self._raw_low_items = []
                self.low_items = []
                for i in range(self.packed32_lo_count):
                    self._raw_low_items.append(self._io.read_bytes(4))
                    _io__raw_low_items = KaitaiStream(BytesIO(self._raw_low_items[i]))
                    self.low_items.append(LmoreShapesAttribute.Packed32Item(_io__raw_low_items, self, self._root))


            if self.has_term_u16_a:
                pass
                self.term_u16_a = self._io.read_s2le()

            if self.has_term_u16_b:
                pass
                self.term_u16_b = self._io.read_s2le()



        def _fetch_instances(self):
            pass
            if self.has_aux_vec:
                pass

            if self.has_aux_vec:
                pass
                for i in range(len(self.aux_vals)):
                    pass
                    self.aux_vals[i]._fetch_instances()


            if self.has_base_len:
                pass
                self.base_len._fetch_instances()

            if self.has_nib_counts:
                pass

            if  ((self.has_pairs_cols) and (self.column_entry_count > 0)) :
                pass
                for i in range(len(self.heading_col)):
                    pass


            if  ((self.has_pairs_cols) and (self.column_entry_count > 0)) :
                pass
                self.curvature_col._fetch_instances()

            if  ((self.has_grade_words) and (self.column_entry_count > 0)) :
                pass
                for i in range(len(self.grade_words)):
                    pass


            if  ((self.has_high_items) and (self.packed32_hi_count > 0)) :
                pass
                for i in range(len(self.high_items)):
                    pass
                    self.high_items[i]._fetch_instances()


            if  ((self.has_low_items) and (self.packed32_lo_count > 0)) :
                pass
                for i in range(len(self.low_items)):
                    pass
                    self.low_items[i]._fetch_instances()


            if self.has_term_u16_a:
                pass

            if self.has_term_u16_b:
                pass


        @property
        def base_len_val(self):
            if hasattr(self, '_m_base_len_val'):
                return self._m_base_len_val

            self._m_base_len_val = (self.base_len.value if self.has_base_len else 0)
            return getattr(self, '_m_base_len_val', None)

        @property
        def column_entry_count(self):
            if hasattr(self, '_m_column_entry_count'):
                return self._m_column_entry_count

            self._m_column_entry_count = (((self.base_len_val + self.run_sum) - 1) if  ((self.has_base_len) and ((self.base_len_val + self.run_sum) - 1 > 0))  else 0)
            return getattr(self, '_m_column_entry_count', None)

        @property
        def has_aux_vec(self):
            if hasattr(self, '_m_has_aux_vec'):
                return self._m_has_aux_vec

            self._m_has_aux_vec = self.flag_byte & 2 != 0
            return getattr(self, '_m_has_aux_vec', None)

        @property
        def has_base_len(self):
            if hasattr(self, '_m_has_base_len'):
                return self._m_has_base_len

            self._m_has_base_len = self.flag_byte & 192 != 0
            return getattr(self, '_m_has_base_len', None)

        @property
        def has_grade_words(self):
            if hasattr(self, '_m_has_grade_words'):
                return self._m_has_grade_words

            self._m_has_grade_words = self.flag_byte & 64 != 0
            return getattr(self, '_m_has_grade_words', None)

        @property
        def has_high_items(self):
            if hasattr(self, '_m_has_high_items'):
                return self._m_has_high_items

            self._m_has_high_items = self.flag_byte & 32 != 0
            return getattr(self, '_m_has_high_items', None)

        @property
        def has_low_items(self):
            if hasattr(self, '_m_has_low_items'):
                return self._m_has_low_items

            self._m_has_low_items = self.flag_byte & 8 != 0
            return getattr(self, '_m_has_low_items', None)

        @property
        def has_nib_counts(self):
            if hasattr(self, '_m_has_nib_counts'):
                return self._m_has_nib_counts

            self._m_has_nib_counts = self.flag_byte & 40 != 0
            return getattr(self, '_m_has_nib_counts', None)

        @property
        def has_pairs_cols(self):
            if hasattr(self, '_m_has_pairs_cols'):
                return self._m_has_pairs_cols

            self._m_has_pairs_cols = self.flag_byte & 128 != 0
            return getattr(self, '_m_has_pairs_cols', None)

        @property
        def has_term_u16_a(self):
            if hasattr(self, '_m_has_term_u16_a'):
                return self._m_has_term_u16_a

            self._m_has_term_u16_a = self.flag_byte & 16 != 0
            return getattr(self, '_m_has_term_u16_a', None)

        @property
        def has_term_u16_b(self):
            if hasattr(self, '_m_has_term_u16_b'):
                return self._m_has_term_u16_b

            self._m_has_term_u16_b = self.flag_byte & 4 != 0
            return getattr(self, '_m_has_term_u16_b', None)

        @property
        def packed32_hi_count(self):
            if hasattr(self, '_m_packed32_hi_count'):
                return self._m_packed32_hi_count

            self._m_packed32_hi_count = ((self.nib_counts >> 4 & 15) if  ((self.has_nib_counts) and (self.has_high_items))  else 0)
            return getattr(self, '_m_packed32_hi_count', None)

        @property
        def packed32_lo_count(self):
            if hasattr(self, '_m_packed32_lo_count'):
                return self._m_packed32_lo_count

            self._m_packed32_lo_count = ((self.nib_counts & 15) if  ((self.has_nib_counts) and (self.has_low_items))  else 0)
            return getattr(self, '_m_packed32_lo_count', None)


    class Packed32Item(KaitaiStruct):
        """Packed 32-bit MSB-first endpoint item (8+1+5+10+8 bits)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.Packed32Item, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.slot_selector = self._io.read_bits_int_be(8)
            self.is_owned_or_alias = self._io.read_bits_int_be(1) != 0
            self.skipped_bits = self._io.read_bits_int_be(5)
            self.curvature_rank = self._io.read_bits_int_be(10)
            self.heading_code = self._io.read_bits_int_be(8)


        def _fetch_instances(self):
            pass


    class SegSection(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.SegSection, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.count = bigend128_u.Bigend128U(self._io)
            if self.count.value > 0:
                pass
                self.phoneme_mask_bytes = self._io.read_bytes((self.count.value + 7) // 8)

            if self.count.value > 0:
                pass
                self.entries = []
                for i in range(self.count.value):
                    self.entries.append(LmoreShapesAttribute.SegSection.SegEntry(i, self._io, self, self._root))


            self.strings = LmoreShapesAttribute.SegSection.SegStrings(self.entries, self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.count._fetch_instances()
            if self.count.value > 0:
                pass

            if self.count.value > 0:
                pass
                for i in range(len(self.entries)):
                    pass
                    self.entries[i]._fetch_instances()


            self.strings._fetch_instances()

        class PhonemeDecl(KaitaiStruct):
            def __init__(self, pidx, _io, _parent=None, _root=None):
                super(LmoreShapesAttribute.SegSection.PhonemeDecl, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.pidx = pidx
                self._read()

            def _read(self):
                self.phoneme_len = self._io.read_u1()
                if self.has_explicit_val:
                    pass
                    self.explicit_val = self._io.read_u1()



            def _fetch_instances(self):
                pass
                if self.has_explicit_val:
                    pass


            @property
            def has_explicit_val(self):
                if hasattr(self, '_m_has_explicit_val'):
                    return self._m_has_explicit_val

                self._m_has_explicit_val = KaitaiStream.byte_array_index(self._parent.phoneme_mask_bytes, self.pidx // 8) >> 7 - self.pidx % 8 & 1 != 0
                return getattr(self, '_m_has_explicit_val', None)


        class SegEntry(KaitaiStruct):
            def __init__(self, idx, _io, _parent=None, _root=None):
                super(LmoreShapesAttribute.SegSection.SegEntry, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.idx = idx
                self._read()

            def _read(self):
                self.raw_len = self._io.read_u1()
                if self.raw_len & 127 == 127:
                    pass
                    self.ext_len = self._io.read_u1()

                if self.raw_len & 128 != 0:
                    pass
                    self.explicit_val = self._io.read_u1()

                if self.has_phoneme_list:
                    pass
                    self.phoneme_count = self._io.read_u1()

                if  ((self.has_phoneme_list) and (self.phoneme_count > 0)) :
                    pass
                    self.phoneme_mask_bytes = self._io.read_bytes((self.phoneme_count + 7) // 8)

                if  ((self.has_phoneme_list) and (self.phoneme_count > 0)) :
                    pass
                    self.phonemes = []
                    for i in range(self.phoneme_count):
                        self.phonemes.append(LmoreShapesAttribute.SegSection.PhonemeDecl(i, self._io, self, self._root))




            def _fetch_instances(self):
                pass
                if self.raw_len & 127 == 127:
                    pass

                if self.raw_len & 128 != 0:
                    pass

                if self.has_phoneme_list:
                    pass

                if  ((self.has_phoneme_list) and (self.phoneme_count > 0)) :
                    pass

                if  ((self.has_phoneme_list) and (self.phoneme_count > 0)) :
                    pass
                    for i in range(len(self.phonemes)):
                        pass
                        self.phonemes[i]._fetch_instances()



            @property
            def has_phoneme_list(self):
                if hasattr(self, '_m_has_phoneme_list'):
                    return self._m_has_phoneme_list

                self._m_has_phoneme_list = KaitaiStream.byte_array_index(self._parent.phoneme_mask_bytes, self.idx // 8) >> 7 - self.idx % 8 & 1 != 0
                return getattr(self, '_m_has_phoneme_list', None)

            @property
            def name_len(self):
                if hasattr(self, '_m_name_len'):
                    return self._m_name_len

                self._m_name_len = (self.ext_len if self.raw_len & 127 == 127 else self.raw_len & 127)
                return getattr(self, '_m_name_len', None)


        class SegStrings(KaitaiStruct):
            def __init__(self, entries, _io, _parent=None, _root=None):
                super(LmoreShapesAttribute.SegSection.SegStrings, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.entries = entries
                self._read()

            def _read(self):
                self.seg_blocks = []
                for i in range(len(self.entries)):
                    self.seg_blocks.append(LmoreShapesAttribute.SegSection.SegTextBlock(self.entries[i], self._io, self, self._root))



            def _fetch_instances(self):
                pass
                for i in range(len(self.seg_blocks)):
                    pass
                    self.seg_blocks[i]._fetch_instances()



        class SegTextBlock(KaitaiStruct):
            def __init__(self, desc, _io, _parent=None, _root=None):
                super(LmoreShapesAttribute.SegSection.SegTextBlock, self).__init__(_io)
                self._parent = _parent
                self._root = _root
                self.desc = desc
                self._read()

            def _read(self):
                self.name = (self._io.read_bytes(self.desc.name_len)).decode(u"UTF-8")
                self.name_trailer = self._io.read_u1()
                self.phonemes = []
                for i in range((self.desc.phoneme_count if self.desc.has_phoneme_list else 0)):
                    self.phonemes.append(LmoreShapesAttribute.StrPlusTrailer(self.desc.phonemes[i].phoneme_len, self._io, self, self._root))



            def _fetch_instances(self):
                pass
                for i in range(len(self.phonemes)):
                    pass
                    self.phonemes[i]._fetch_instances()




    class SimpleStrList(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.SimpleStrList, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.count = bigend128_u.Bigend128U(self._io)
            self.lengths = []
            for i in range(self.count.value):
                self.lengths.append(self._io.read_u1())

            self.items = []
            for i in range(self.count.value):
                self.items.append(LmoreShapesAttribute.StrPlusTrailer(self.lengths[i], self._io, self, self._root))



        def _fetch_instances(self):
            pass
            self.count._fetch_instances()
            for i in range(len(self.lengths)):
                pass

            for i in range(len(self.items)):
                pass
                self.items[i]._fetch_instances()



    class StrPlusTrailer(KaitaiStruct):
        def __init__(self, len_str, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.StrPlusTrailer, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.len_str = len_str
            self._read()

        def _read(self):
            self.text = (self._io.read_bytes(self.len_str)).decode(u"UTF-8")
            self.trailer = self._io.read_u1()


        def _fetch_instances(self):
            pass


    class TagDeclNode(KaitaiStruct):
        def __init__(self, remaining_vals, blob_offset_before, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TagDeclNode, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.remaining_vals = remaining_vals
            self.blob_offset_before = blob_offset_before
            self._read()

        def _read(self):
            self.len_and_flag = self._io.read_u1()
            if self.is_explicit:
                pass
                self.explicit_val_count = self._io.read_u1()

            if self.is_explicit:
                pass
                self.explicit_vals = []
                for i in range(self.explicit_val_count):
                    self.explicit_vals.append(self._io.read_u1())


            if self.has_next:
                pass
                self.next = LmoreShapesAttribute.TagDeclNode(self.remaining_vals - self.emitted_here, ((self.blob_offset_before + self.str_len) + 1), self._io, self, self._root)

            if (not (self.has_next)):
                pass
                self.strings_blob = self._io.read_bytes((self.blob_offset_before + self.str_len) + 1)



        def _fetch_instances(self):
            pass
            if self.is_explicit:
                pass

            if self.is_explicit:
                pass
                for i in range(len(self.explicit_vals)):
                    pass


            if self.has_next:
                pass
                self.next._fetch_instances()

            if (not (self.has_next)):
                pass


        @property
        def emitted_here(self):
            if hasattr(self, '_m_emitted_here'):
                return self._m_emitted_here

            self._m_emitted_here = (self.explicit_val_count if self.is_explicit else 1)
            return getattr(self, '_m_emitted_here', None)

        @property
        def has_next(self):
            if hasattr(self, '_m_has_next'):
                return self._m_has_next

            self._m_has_next = self.remaining_vals > self.emitted_here
            return getattr(self, '_m_has_next', None)

        @property
        def is_explicit(self):
            if hasattr(self, '_m_is_explicit'):
                return self._m_is_explicit

            self._m_is_explicit = self.len_and_flag & 128 != 0
            return getattr(self, '_m_is_explicit', None)

        @property
        def str_len(self):
            if hasattr(self, '_m_str_len'):
                return self._m_str_len

            self._m_str_len = self.len_and_flag & 127
            return getattr(self, '_m_str_len', None)


    class TagStrList(KaitaiStruct):
        """0x103e0098 string list where value_count bounds total emitted VALUE slots
        rather than distinct string items, followed by concatenated len+1 UTF-8+trailer items.
        Geographic side tags (%L2+=, %L2-=, %L2=..%L7+= in .data 0x1082a2e0..0x1082a31c)
        are consumed solely by Admin_SerializeText (0x103a54fc at 0x103a57a0) via
        Wrap_AdminText (0x10398bd0), gated once at 0x104ae96c ([r9+0x28]).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TagStrList, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.value_count = bigend128_u.Bigend128U(self._io)
            if self.value_count.value > 0:
                pass
                self.decls_head = LmoreShapesAttribute.TagDeclNode(self.value_count.value, 0, self._io, self, self._root)



        def _fetch_instances(self):
            pass
            self.value_count._fetch_instances()
            if self.value_count.value > 0:
                pass
                self.decls_head._fetch_instances()



    class TailEntryPrefix(KaitaiStruct):
        """Leading fields of one schema-driven attribute tail entry inside tail_and_trailing_raw
        (0x103dfab8). Look up schema_index.value in common_data section 5 to obtain
        sec6_flag and slot counts 0..17.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TailEntryPrefix, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.country_id = bigend128_u.Bigend128U(self._io)
            self.schema_index = bigend128_u.Bigend128U(self._io)


        def _fetch_instances(self):
            pass
            self.country_id._fetch_instances()
            self.schema_index._fetch_instances()


    class TailEntrySecondary(KaitaiStruct):
        """Optional secondary index (common_data section 6) when sec5[schema_index].sec6_flag != 0."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TailEntrySecondary, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.secondary_index = bigend128_u.Bigend128U(self._io)


        def _fetch_instances(self):
            pass
            self.secondary_index._fetch_instances()


    class TailEntryValues(KaitaiStruct):
        def __init__(self, value_count, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TailEntryValues, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.value_count = value_count
            self._read()

        def _read(self):
            if self.value_count > 0:
                pass
                self.values = []
                for i in range(self.value_count):
                    self.values.append(bigend128_u.Bigend128U(self._io))




        def _fetch_instances(self):
            pass
            if self.value_count > 0:
                pass
                for i in range(len(self.values)):
                    pass
                    self.values[i]._fetch_instances()




    class TrailingBitBranch(KaitaiStruct):
        """Bit-reader branch of bits 0/1 when bit 1 is set and bit 0 is clear (0x103c6a68)."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TrailingBitBranch, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.head = LmoreShapesAttribute.BitBranchGroup(0, 0, self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.head._fetch_instances()


    class TrailingCategoryPostHuffman(KaitaiStruct):
        """Category optional fields following bits 4/14 in dispatch order (0x103cc630):
        bit 7 (category record blocks) -> bit 10 (counted string items) -> bit 6
        (section-2 ref, packed conditions, string items) -> bit 5 (B/C/E chain).
        Bit 11 consumes no stream bytes.
        """
        def __init__(self, word, is_later, has_chain, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TrailingCategoryPostHuffman, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.word = word
            self.is_later = is_later
            self.has_chain = has_chain
            self._read()

        def _read(self):
            if self.has_bit7:
                pass
                self.bit7_field = LmoreShapesAttribute.CategoryBit7(self.has_chain, self._io, self, self._root)

            if self.has_bit10:
                pass
                self.bit10_field = LmoreShapesAttribute.CategoryBit10(self._io, self, self._root)

            if self.has_bit6:
                pass
                self.bit6_field = LmoreShapesAttribute.CategoryBit6(self._io, self, self._root)

            if self.has_bit5:
                pass
                self.bit5_field = LmoreShapesAttribute.CategoryBit5(self._io, self, self._root)



        def _fetch_instances(self):
            pass
            if self.has_bit7:
                pass
                self.bit7_field._fetch_instances()

            if self.has_bit10:
                pass
                self.bit10_field._fetch_instances()

            if self.has_bit6:
                pass
                self.bit6_field._fetch_instances()

            if self.has_bit5:
                pass
                self.bit5_field._fetch_instances()


        @property
        def has_bit10(self):
            if hasattr(self, '_m_has_bit10'):
                return self._m_has_bit10

            self._m_has_bit10 = self.word & 1024 != 0
            return getattr(self, '_m_has_bit10', None)

        @property
        def has_bit11(self):
            if hasattr(self, '_m_has_bit11'):
                return self._m_has_bit11

            self._m_has_bit11 = self.word & 2048 != 0
            return getattr(self, '_m_has_bit11', None)

        @property
        def has_bit5(self):
            if hasattr(self, '_m_has_bit5'):
                return self._m_has_bit5

            self._m_has_bit5 = self.word & 32 != 0
            return getattr(self, '_m_has_bit5', None)

        @property
        def has_bit6(self):
            if hasattr(self, '_m_has_bit6'):
                return self._m_has_bit6

            self._m_has_bit6 = self.word & 64 != 0
            return getattr(self, '_m_has_bit6', None)

        @property
        def has_bit7(self):
            if hasattr(self, '_m_has_bit7'):
                return self._m_has_bit7

            self._m_has_bit7 =  (((not (self.is_later))) and (self.word & 128 != 0)) 
            return getattr(self, '_m_has_bit7', None)


    class TrailingCategoryPreHuffman(KaitaiStruct):
        """Category optional fields preceding bits 4/14 in dispatch order (0x103cc630):
        bit 12 (ADAS ordinal) -> bits 0/1 (varint or bit-branch) -> bit 15 (inverted s1)
        -> bit 2 (high-bit-terminated byte list) -> bits 3/13 (unsigned varint).
        """
        def __init__(self, word, is_later, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TrailingCategoryPreHuffman, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.word = word
            self.is_later = is_later
            self._read()

        def _read(self):
            if self.has_bit12:
                pass
                self.bit12_adas = LmoreShapesAttribute.CategoryBit12(self._io, self, self._root)

            if self.has_bit1:
                pass
                self.bit1_field = LmoreShapesAttribute.CategoryBit1(self.has_bit0, self._io, self, self._root)

            if (not (self.has_bit15)):
                pass
                self.bit15_byte = self._io.read_s1()

            if self.has_bit2:
                pass
                self.bit2_list = LmoreShapesAttribute.CategoryBit2(self._io, self, self._root)

            if  ((self.has_bit3) and ((not (self.has_bit13)))) :
                pass
                self.bit3_varint = bigend128_u.Bigend128U(self._io)



        def _fetch_instances(self):
            pass
            if self.has_bit12:
                pass
                self.bit12_adas._fetch_instances()

            if self.has_bit1:
                pass
                self.bit1_field._fetch_instances()

            if (not (self.has_bit15)):
                pass

            if self.has_bit2:
                pass
                self.bit2_list._fetch_instances()

            if  ((self.has_bit3) and ((not (self.has_bit13)))) :
                pass
                self.bit3_varint._fetch_instances()


        @property
        def bits414_inherited_names(self):
            if hasattr(self, '_m_bits414_inherited_names'):
                return self._m_bits414_inherited_names

            self._m_bits414_inherited_names = self.word & 16384 != 0
            return getattr(self, '_m_bits414_inherited_names', None)

        @property
        def has_bit0(self):
            if hasattr(self, '_m_has_bit0'):
                return self._m_has_bit0

            self._m_has_bit0 =  ((self.word & 1 != 0) and ( (((not (self.is_later))) or (self.word & 32768 == 0)) )) 
            return getattr(self, '_m_has_bit0', None)

        @property
        def has_bit1(self):
            if hasattr(self, '_m_has_bit1'):
                return self._m_has_bit1

            self._m_has_bit1 =  ((self.word & 2 != 0) and ( (((not (self.is_later))) or (self.word & 32768 == 0)) )) 
            return getattr(self, '_m_has_bit1', None)

        @property
        def has_bit12(self):
            if hasattr(self, '_m_has_bit12'):
                return self._m_has_bit12

            self._m_has_bit12 =  ((self.word & 4096 != 0) and ( (((not (self.is_later))) or (self.word & 128 == 0)) )) 
            return getattr(self, '_m_has_bit12', None)

        @property
        def has_bit13(self):
            if hasattr(self, '_m_has_bit13'):
                return self._m_has_bit13

            self._m_has_bit13 = self.word & 8192 != 0
            return getattr(self, '_m_has_bit13', None)

        @property
        def has_bit15(self):
            if hasattr(self, '_m_has_bit15'):
                return self._m_has_bit15

            self._m_has_bit15 =  ((self.is_later) or (self.word & 32768 != 0)) 
            return getattr(self, '_m_has_bit15', None)

        @property
        def has_bit2(self):
            if hasattr(self, '_m_has_bit2'):
                return self._m_has_bit2

            self._m_has_bit2 =  (((not (self.is_later))) and (self.word & 4 != 0)) 
            return getattr(self, '_m_has_bit2', None)

        @property
        def has_bit3(self):
            if hasattr(self, '_m_has_bit3'):
                return self._m_has_bit3

            self._m_has_bit3 =  ((self.word & 8 != 0) and ( (((not (self.is_later))) or (self.word & 4 == 0)) )) 
            return getattr(self, '_m_has_bit3', None)

        @property
        def has_bits414(self):
            if hasattr(self, '_m_has_bits414'):
                return self._m_has_bits414

            self._m_has_bits414 = self.word & 16 != 0
            return getattr(self, '_m_has_bits414', None)


    class TrailingPayloadFrame(KaitaiStruct):
        """One trailing per-road attribute payload frame addressed by uncompressed road
        reference (recIdx, bytePos) after the admin tail.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TrailingPayloadFrame, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.len_body = bigend128_u.Bigend128U(self._io)
            self._raw_body = self._io.read_bytes(self.len_body.value)
            _io__raw_body = KaitaiStream(BytesIO(self._raw_body))
            self.body = LmoreShapesAttribute.TrailingPayloadPrefix(_io__raw_body, self, self._root)


        def _fetch_instances(self):
            pass
            self.len_body._fetch_instances()
            self.body._fetch_instances()


    class TrailingPayloadHeader(KaitaiStruct):
        """Detailed category-mask & continuation header parsed after resolving section-8 flag bit 15."""
        def __init__(self, has_ext_count, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TrailingPayloadHeader, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.has_ext_count = has_ext_count
            self._read()

        def _read(self):
            self.raw_flag_index = self._io.read_u1()
            if self.raw_flag_index == 255:
                pass
                self.ext_flag_index = self._io.read_u2le()

            if self.has_ext_count:
                pass
                self.ext_count_raw = self._io.read_u1()

            if  ((self.has_ext_count) and (self.ext_count > 0)) :
                pass
                self.ext_words = []
                for i in range(self.ext_count):
                    self.ext_words.append(self._io.read_u4le())


            self.initial_mask = self._io.read_u2le()
            if self.initial_mask & 256 != 0:
                pass
                self.continuation_masks = []
                i = 0
                while True:
                    _ = self._io.read_u2le()
                    self.continuation_masks.append(_)
                    if _ & 256 == 0:
                        break
                    i += 1

            self.run_lengths = []
            for i in range(self.num_runs):
                self.run_lengths.append(bigend128_u.Bigend128U(self._io))

            self.fields_and_ext_raw = self._io.read_bytes_full()


        def _fetch_instances(self):
            pass
            if self.raw_flag_index == 255:
                pass

            if self.has_ext_count:
                pass

            if  ((self.has_ext_count) and (self.ext_count > 0)) :
                pass
                for i in range(len(self.ext_words)):
                    pass


            if self.initial_mask & 256 != 0:
                pass
                for i in range(len(self.continuation_masks)):
                    pass


            for i in range(len(self.run_lengths)):
                pass
                self.run_lengths[i]._fetch_instances()


        @property
        def category_count(self):
            if hasattr(self, '_m_category_count'):
                return self._m_category_count

            self._m_category_count = 1 + self.num_runs
            return getattr(self, '_m_category_count', None)

        @property
        def ext_count(self):
            if hasattr(self, '_m_ext_count'):
                return self._m_ext_count

            self._m_ext_count = (self.ext_count_raw if  ((self.has_ext_count) and (self.ext_count_raw < 128))  else 0)
            return getattr(self, '_m_ext_count', None)

        @property
        def flag_index(self):
            if hasattr(self, '_m_flag_index'):
                return self._m_flag_index

            self._m_flag_index = (self.ext_flag_index if self.raw_flag_index == 255 else self.raw_flag_index)
            return getattr(self, '_m_flag_index', None)

        @property
        def has_bit12_adas(self):
            if hasattr(self, '_m_has_bit12_adas'):
                return self._m_has_bit12_adas

            self._m_has_bit12_adas = self.initial_mask & 4096 != 0
            return getattr(self, '_m_has_bit12_adas', None)

        @property
        def has_bit9_extension(self):
            if hasattr(self, '_m_has_bit9_extension'):
                return self._m_has_bit9_extension

            self._m_has_bit9_extension = self.initial_mask & 512 != 0
            return getattr(self, '_m_has_bit9_extension', None)

        @property
        def has_chain(self):
            if hasattr(self, '_m_has_chain'):
                return self._m_has_chain

            self._m_has_chain = self.initial_mask & 256 != 0
            return getattr(self, '_m_has_chain', None)

        @property
        def num_runs(self):
            if hasattr(self, '_m_num_runs'):
                return self._m_num_runs

            self._m_num_runs = (len(self.continuation_masks) if self.has_chain else 0)
            return getattr(self, '_m_num_runs', None)


    class TrailingPayloadPrefix(KaitaiStruct):
        """Common section-8 flag index header prefix for a trailing payload."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TrailingPayloadPrefix, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.raw_flag_index = self._io.read_u1()
            if self.raw_flag_index == 255:
                pass
                self.ext_flag_index = self._io.read_u2le()

            self.rest_raw = self._io.read_bytes_full()


        def _fetch_instances(self):
            pass
            if self.raw_flag_index == 255:
                pass


        @property
        def flag_index(self):
            """Indexes common_data.binary section 8 (attr_flag_entry; bit 15 gates extended u32 header entries)."""
            if hasattr(self, '_m_flag_index'):
                return self._m_flag_index

            self._m_flag_index = (self.ext_flag_index if self.raw_flag_index == 255 else self.raw_flag_index)
            return getattr(self, '_m_flag_index', None)


    class TrailingStringItem(KaitaiStruct):
        """Length-prefixed byte string (may contain embedded NULs); native slot stride is 0x504."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesAttribute.TrailingStringItem, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.byte_len = bigend128_u.Bigend128U(self._io)
            self.raw_bytes = self._io.read_bytes(self.byte_len.value)


        def _fetch_instances(self):
            pass
            self.byte_len._fetch_instances()



