# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class LmoreTables(KaitaiStruct):
    """Canonical Huffman codebook file read by 0x103a14d8 (hard-coded 5 tables) ->
    0x103a130c, cached at 0x10955188 via 0x103b5330. Decoded via 0x103ade18:
    Table 3 serves uncompressed road headers; Table 4 serves compressed road headers.
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(LmoreTables, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.tables = []
        for i in range(5):
            self.tables.append(LmoreTables.HuffmanTable(self._io, self, self._root))



    def _fetch_instances(self):
        pass
        for i in range(len(self.tables)):
            pass
            self.tables[i]._fetch_instances()


    class HuffmanBucket(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreTables.HuffmanBucket, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_code = self._io.read_u4le()
            self.bit_len_and_base = self._io.read_u4le()


        def _fetch_instances(self):
            pass

        @property
        def bit_length(self):
            if hasattr(self, '_m_bit_length'):
                return self._m_bit_length

            self._m_bit_length = self.bit_len_and_base & 255
            return getattr(self, '_m_bit_length', None)

        @property
        def symbol_base(self):
            if hasattr(self, '_m_symbol_base'):
                return self._m_symbol_base

            self._m_symbol_base = self.bit_len_and_base >> 8
            return getattr(self, '_m_symbol_base', None)


    class HuffmanTable(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreTables.HuffmanTable, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.n_buckets = self._io.read_u4le()
            self.n_symbols = self._io.read_u4le()
            self.symbol_stride = self._io.read_u4le()
            self.sentinel_index = self._io.read_u4le()
            self.buckets = []
            for i in range(self.n_buckets):
                self.buckets.append(LmoreTables.HuffmanBucket(self._io, self, self._root))

            self.symbols = []
            for i in range(self.n_symbols):
                self.symbols.append(self._io.read_bytes(self.symbol_stride))



        def _fetch_instances(self):
            pass
            for i in range(len(self.buckets)):
                pass
                self.buckets[i]._fetch_instances()

            for i in range(len(self.symbols)):
                pass




