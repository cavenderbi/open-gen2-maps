# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class Bigend128U(KaitaiStruct):
    """Unsigned big-endian base-128 integer used across Ford SYNC 2 (Wolverine) lmore_data files.
    Continuation bit convention is inverted relative to standard LEB128/VLQ:
    - Bit 7 clear (0x00..0x7f): more bytes follow
    - Bit 7 set   (0x80..0xff): final byte (low 7 bits are LSB)
    Verified against NavMapPluginMyGlobal.dll 0x103ab394.
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(Bigend128U, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.groups = []
        i = 0
        while True:
            _ = Bigend128U.Group(self._io, self, self._root)
            self.groups.append(_)
            if _.is_last:
                break
            i += 1


    def _fetch_instances(self):
        pass
        for i in range(len(self.groups)):
            pass
            self.groups[i]._fetch_instances()


    class Group(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(Bigend128U.Group, self).__init__(_io)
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
    def len(self):
        if hasattr(self, '_m_len'):
            return self._m_len

        self._m_len = len(self.groups)
        return getattr(self, '_m_len', None)

    @property
    def value(self):
        """Decoded unsigned integer value (supports up to 56-bit / 8-byte encodings)."""
        if hasattr(self, '_m_value'):
            return self._m_value

        self._m_value = ((((((self.groups[self.len - 1].val + (self.groups[self.len - 2].val << 7 if self.len >= 2 else 0)) + (self.groups[self.len - 3].val << 14 if self.len >= 3 else 0)) + (self.groups[self.len - 4].val << 21 if self.len >= 4 else 0)) + (self.groups[self.len - 5].val << 28 if self.len >= 5 else 0)) + (self.groups[self.len - 6].val << 35 if self.len >= 6 else 0)) + (self.groups[self.len - 7].val << 42 if self.len >= 7 else 0)) + (self.groups[self.len - 8].val << 49 if self.len >= 8 else 0)
        return getattr(self, '_m_value', None)


