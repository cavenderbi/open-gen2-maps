# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class Bigend128S(KaitaiStruct):
    """Signed sign-magnitude big-endian base-128 integer from NavMapPluginMyGlobal.dll 0x103ab3cc.
    Byte 0:
    - Bit 7 (0x80): 1 = final byte, 0 = continuation bytes follow
    - Bit 6 (0x40): 1 = negative magnitude
    - Bits 5..0 (0x3f): top 6 bits of magnitude
    Subsequent bytes (while prev bit 7 == 0):
    - Bit 7 (0x80): 1 = final byte
    - Bits 6..0 (0x7f): next 7 bits of magnitude
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(Bigend128S, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.first = self._io.read_u1()
        if self.first & 128 == 0:
            pass
            self.tail = []
            i = 0
            while True:
                _ = Bigend128S.TailGroup(self._io, self, self._root)
                self.tail.append(_)
                if _.is_last:
                    break
                i += 1



    def _fetch_instances(self):
        pass
        if self.first & 128 == 0:
            pass
            for i in range(len(self.tail)):
                pass
                self.tail[i]._fetch_instances()



    class TailGroup(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(Bigend128S.TailGroup, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.raw = self._io.read_u1()


        def _fetch_instances(self):
            pass

        @property
        def is_last(self):
            if hasattr(self, '_m_is_last'):
                return self._m_is_last

            self._m_is_last = self.raw & 128 != 0
            return getattr(self, '_m_is_last', None)

        @property
        def val(self):
            if hasattr(self, '_m_val'):
                return self._m_val

            self._m_val = self.raw & 127
            return getattr(self, '_m_val', None)


    @property
    def first_val(self):
        if hasattr(self, '_m_first_val'):
            return self._m_first_val

        self._m_first_val = self.first & 63
        return getattr(self, '_m_first_val', None)

    @property
    def is_negative(self):
        if hasattr(self, '_m_is_negative'):
            return self._m_is_negative

        self._m_is_negative = self.first & 64 != 0
        return getattr(self, '_m_is_negative', None)

    @property
    def magnitude(self):
        if hasattr(self, '_m_magnitude'):
            return self._m_magnitude

        self._m_magnitude = (self.first_val if self.tail_len == 0 else (((((((self.first_val << 7 * self.tail_len) + self.tail[self.tail_len - 1].val) + (self.tail[self.tail_len - 2].val << 7 if self.tail_len >= 2 else 0)) + (self.tail[self.tail_len - 3].val << 14 if self.tail_len >= 3 else 0)) + (self.tail[self.tail_len - 4].val << 21 if self.tail_len >= 4 else 0)) + (self.tail[self.tail_len - 5].val << 28 if self.tail_len >= 5 else 0)) + (self.tail[self.tail_len - 6].val << 35 if self.tail_len >= 6 else 0)) + (self.tail[self.tail_len - 7].val << 42 if self.tail_len >= 7 else 0))
        return getattr(self, '_m_magnitude', None)

    @property
    def tail_len(self):
        if hasattr(self, '_m_tail_len'):
            return self._m_tail_len

        self._m_tail_len = (0 if self.first & 128 != 0 else len(self.tail))
        return getattr(self, '_m_tail_len', None)

    @property
    def value(self):
        if hasattr(self, '_m_value'):
            return self._m_value

        self._m_value = (-(self.magnitude) if self.is_negative else self.magnitude)
        return getattr(self, '_m_value', None)


