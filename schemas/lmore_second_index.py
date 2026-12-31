# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class LmoreSecondIndex(KaitaiStruct):
    """Flat array of 32-byte records indexing spatial quadtree cells into
    data.binary<family>, shapes_points.binary, and shapes_attribute.binary.
    Level/family 0 pages 400-row blocks (0x103bb534); non-base families >= 1
    compact into memory in 0x103bae0c. Verified against 100% of A12 (330,134),
    A4 (211,799), and F11 (713,513) records.
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(LmoreSecondIndex, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.records = []
        i = 0
        while not self._io.is_eof():
            self.records.append(LmoreSecondIndex.IndexRecord(self._io, self, self._root))
            i += 1



    def _fetch_instances(self):
        pass
        for i in range(len(self.records)):
            pass
            self.records[i]._fetch_instances()


    class IndexRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreSecondIndex.IndexRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.key_lo = self._io.read_u4le()
            self.key_hi = self._io.read_u4le()
            self.data_offset = self._io.read_u4le()
            self.data_length = self._io.read_u4le()
            self.shapes_offset = self._io.read_u4le()
            self.shapes_length = self._io.read_u4le()
            self.attr_offset = self._io.read_u4le()
            self.attr_length = self._io.read_u4le()


        def _fetch_instances(self):
            pass

        @property
        def depth(self):
            """Quadtree bisection depth (bits 5..0; 1..17 on A4/A12, 1..18 on F11)."""
            if hasattr(self, '_m_depth'):
                return self._m_depth

            self._m_depth = self.key_lo & 63
            return getattr(self, '_m_depth', None)

        @property
        def family(self):
            """4-bit hierarchy family / data.binary<N> file selector (bits 61..58; masked out by 0x10944110)."""
            if hasattr(self, '_m_family'):
                return self._m_family

            self._m_family = self.key_hi >> 26 & 15
            return getattr(self, '_m_family', None)

        @property
        def is_empty(self):
            if hasattr(self, '_m_is_empty'):
                return self._m_is_empty

            self._m_is_empty =  ((self.data_length == 0) and (self.shapes_length == 0) and (self.attr_length == 0)) 
            return getattr(self, '_m_is_empty', None)

        @property
        def key_hi_masked(self):
            """Quadtree path levels 1..13 (2 bits per level MSB-first down from bit 25)."""
            if hasattr(self, '_m_key_hi_masked'):
                return self._m_key_hi_masked

            self._m_key_hi_masked = self.key_hi & 67108863
            return getattr(self, '_m_key_hi_masked', None)

        @property
        def reserved_top2(self):
            """Top bits 63..62 (masked out by 0x10944110; always 0 on A4/A12/F11)."""
            if hasattr(self, '_m_reserved_top2'):
                return self._m_reserved_top2

            self._m_reserved_top2 = self.key_hi >> 30 & 3
            return getattr(self, '_m_reserved_top2', None)



