# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class MinimapMmd(KaitaiStruct):
    """Version 0.91 (30-byte nodes, u32 offsets: A4, A12, K8) and version 0.92
    (34-byte nodes, u64 offsets: F11) minimap quadtree tile database.
    Verified against NavMapPluginMyGlobal.dll:
    - Header & root node loader: 0x1021588c
    - Directory block reader: 0x102149cc
    - Tree traversal & lazy block loader: 0x10214d18
    - Payload coalescing & read: 0x102153e4
    - Leaf envelope & section factory: 0x102163c0
    - Nibble delta coordinate stream: 0x10216924
    - Shared R/L/T metadata reader: 0x1021cc60
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(MinimapMmd, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.magic_prefix = self._io.read_bytes(23)
        if not self.magic_prefix == b"\x4D\x69\x6E\x69\x20\x4D\x61\x70\x20\x44\x61\x74\x61\x20\x45\x6E\x67\x69\x6E\x65\x30\x2E\x39":
            raise kaitaistruct.ValidationNotEqualError(b"\x4D\x69\x6E\x69\x20\x4D\x61\x70\x20\x44\x61\x74\x61\x20\x45\x6E\x67\x69\x6E\x65\x30\x2E\x39", self.magic_prefix, self._io, u"/seq/0")
        self.version_char = self._io.read_u1()
        self.reserved = self._io.read_bytes(76)
        self.build_timestamp = (KaitaiStream.bytes_terminate(self._io.read_bytes(24), 0, False)).decode(u"ASCII")
        self.unknown_u0 = self._io.read_u2le()
        self.declared_level = self._io.read_u2le()
        self.total_nodes = self._io.read_u4le()
        self.resident_nodes = self._io.read_u4le()
        self.resident_directory = []
        for i in range(self.resident_nodes):
            self.resident_directory.append(MinimapMmd.NodeEntry(self._io, self, self._root))



    def _fetch_instances(self):
        pass
        for i in range(len(self.resident_directory)):
            pass
            self.resident_directory[i]._fetch_instances()

        _ = self.all_nodes
        if hasattr(self, '_m_all_nodes'):
            pass
            for i in range(len(self._m_all_nodes)):
                pass
                self._m_all_nodes[i]._fetch_instances()



    class AttrDecl(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(MinimapMmd.AttrDecl, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.attr_type = self._io.read_u1()
            self.attr_len = self._io.read_u1()


        def _fetch_instances(self):
            pass


    class CoordDelta(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(MinimapMmd.CoordDelta, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.descriptor = self._io.read_bits_int_be(4)
            self.mag_nibbles = []
            for i in range(self.mag_width):
                self.mag_nibbles.append(self._io.read_bits_int_be(4))



        def _fetch_instances(self):
            pass
            for i in range(len(self.mag_nibbles)):
                pass


        @property
        def is_negative(self):
            if hasattr(self, '_m_is_negative'):
                return self._m_is_negative

            self._m_is_negative = self.descriptor & 8 != 0
            return getattr(self, '_m_is_negative', None)

        @property
        def m0(self):
            if hasattr(self, '_m_m0'):
                return self._m_m0

            self._m_m0 = (self.mag_nibbles[0] if self.mag_width >= 1 else 0)
            return getattr(self, '_m_m0', None)

        @property
        def m1(self):
            if hasattr(self, '_m_m1'):
                return self._m_m1

            self._m_m1 = (self.mag_nibbles[1] if self.mag_width >= 2 else 0)
            return getattr(self, '_m_m1', None)

        @property
        def m2(self):
            if hasattr(self, '_m_m2'):
                return self._m_m2

            self._m_m2 = (self.mag_nibbles[2] if self.mag_width >= 3 else 0)
            return getattr(self, '_m_m2', None)

        @property
        def m3(self):
            if hasattr(self, '_m_m3'):
                return self._m_m3

            self._m_m3 = (self.mag_nibbles[3] if self.mag_width >= 4 else 0)
            return getattr(self, '_m_m3', None)

        @property
        def m4(self):
            if hasattr(self, '_m_m4'):
                return self._m_m4

            self._m_m4 = (self.mag_nibbles[4] if self.mag_width >= 5 else 0)
            return getattr(self, '_m_m4', None)

        @property
        def m5(self):
            if hasattr(self, '_m_m5'):
                return self._m_m5

            self._m_m5 = (self.mag_nibbles[5] if self.mag_width >= 6 else 0)
            return getattr(self, '_m_m5', None)

        @property
        def m6(self):
            if hasattr(self, '_m_m6'):
                return self._m_m6

            self._m_m6 = (self.mag_nibbles[6] if self.mag_width >= 7 else 0)
            return getattr(self, '_m_m6', None)

        @property
        def mag_width(self):
            if hasattr(self, '_m_mag_width'):
                return self._m_mag_width

            self._m_mag_width = self.descriptor & 7
            return getattr(self, '_m_mag_width', None)

        @property
        def magnitude(self):
            if hasattr(self, '_m_magnitude'):
                return self._m_magnitude

            self._m_magnitude = (((((self.m0 + (self.m1 << 4)) + (self.m2 << 8)) + (self.m3 << 12)) + (self.m4 << 16)) + (self.m5 << 20)) + (self.m6 << 24)
            return getattr(self, '_m_magnitude', None)

        @property
        def nibble_count(self):
            if hasattr(self, '_m_nibble_count'):
                return self._m_nibble_count

            self._m_nibble_count = 1 + self.mag_width
            return getattr(self, '_m_nibble_count', None)

        @property
        def signed_delta(self):
            if hasattr(self, '_m_signed_delta'):
                return self._m_signed_delta

            self._m_signed_delta = (-(self.magnitude) if self.is_negative else self.magnitude)
            return getattr(self, '_m_signed_delta', None)


    class CoordStream(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(MinimapMmd.CoordStream, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.coord_count = self._io.read_u2le()
            self.deltas_block = MinimapMmd.NibbleDeltaList(self.coord_count, self._io, self, self._root)
            if self._io.pos() < self._io.size():
                pass
                self._raw_next_ring = self._io.read_bytes_full()
                _io__raw_next_ring = KaitaiStream(BytesIO(self._raw_next_ring))
                self.next_ring = MinimapMmd.CoordStream(_io__raw_next_ring, self, self._root)



        def _fetch_instances(self):
            pass
            self.deltas_block._fetch_instances()
            if self._io.pos() < self._io.size():
                pass
                self.next_ring._fetch_instances()


        @property
        def point_count(self):
            if hasattr(self, '_m_point_count'):
                return self._m_point_count

            self._m_point_count = self.coord_count // 2
            return getattr(self, '_m_point_count', None)


    class LeafEnvelope(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(MinimapMmd.LeafEnvelope, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.section_count = self._io.read_u2le()
            self.descriptors = []
            for i in range(self.section_count):
                self.descriptors.append(MinimapMmd.SectionDescriptor(i, self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.descriptors)):
                pass
                self.descriptors[i]._fetch_instances()



    class NibbleDeltaList(KaitaiStruct):
        def __init__(self, num_deltas, _io, _parent=None, _root=None):
            super(MinimapMmd.NibbleDeltaList, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.num_deltas = num_deltas
            self._read()

        def _read(self):
            self.deltas = []
            for i in range(self.num_deltas):
                self.deltas.append(MinimapMmd.CoordDelta(self._io, self, self._root))



        def _fetch_instances(self):
            pass
            for i in range(len(self.deltas)):
                pass
                self.deltas[i]._fetch_instances()



    class NodeEntry(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(MinimapMmd.NodeEntry, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.first_child = self._io.read_u4le()
            self.child_count = self._io.read_s2le()
            if (not (self._root.is_v2)):
                pass
                self.content_offset_u32 = self._io.read_u4le()

            if self._root.is_v2:
                pass
                self.content_offset_u64 = self._io.read_u8le()

            self.south = self._io.read_s4le()
            self.west = self._io.read_s4le()
            self.north = self._io.read_s4le()
            self.east = self._io.read_s4le()
            self.span = self._io.read_u4le()


        def _fetch_instances(self):
            pass
            if (not (self._root.is_v2)):
                pass

            if self._root.is_v2:
                pass

            _ = self.leaf
            if hasattr(self, '_m_leaf'):
                pass
                self._m_leaf._fetch_instances()


        @property
        def content_offset(self):
            if hasattr(self, '_m_content_offset'):
                return self._m_content_offset

            self._m_content_offset = (self.content_offset_u64 if self._root.is_v2 else self.content_offset_u32)
            return getattr(self, '_m_content_offset', None)

        @property
        def is_branch(self):
            if hasattr(self, '_m_is_branch'):
                return self._m_is_branch

            self._m_is_branch = (self.content_offset_u64 == 18446744073709551615 if self._root.is_v2 else self.content_offset_u32 == 4294967295)
            return getattr(self, '_m_is_branch', None)

        @property
        def leaf(self):
            if hasattr(self, '_m_leaf'):
                return self._m_leaf

            if (not (self.is_branch)):
                pass
                _pos = self._io.pos()
                self._io.seek(self._root.payload_origin + self.content_offset)
                self._raw__m_leaf = self._io.read_bytes(self.span)
                _io__raw__m_leaf = KaitaiStream(BytesIO(self._raw__m_leaf))
                self._m_leaf = MinimapMmd.LeafEnvelope(_io__raw__m_leaf, self, self._root)
                self._io.seek(_pos)

            return getattr(self, '_m_leaf', None)


    class SectionDescriptor(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(MinimapMmd.SectionDescriptor, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            self.rel_offset = self._io.read_u4le()
            self.min_lat = self._io.read_s4le()
            self.min_lon = self._io.read_s4le()
            self.max_lat = self._io.read_s4le()
            self.max_lon = self._io.read_s4le()


        def _fetch_instances(self):
            pass
            _ = self.body
            if hasattr(self, '_m_body'):
                pass
                self._m_body._fetch_instances()


        @property
        def body(self):
            if hasattr(self, '_m_body'):
                return self._m_body

            _pos = self._io.pos()
            self._io.seek(self.rel_offset)
            self._raw__m_body = self._io.read_bytes(self.section_size)
            _io__raw__m_body = KaitaiStream(BytesIO(self._raw__m_body))
            self._m_body = MinimapMmd.SectionRecord(_io__raw__m_body, self, self._root)
            self._io.seek(_pos)
            return getattr(self, '_m_body', None)

        @property
        def section_size(self):
            if hasattr(self, '_m_section_size'):
                return self._m_section_size

            self._m_section_size = (self._parent.descriptors[self.idx + 1].rel_offset if self.idx + 1 < self._parent.section_count else self._parent._io.size()) - self.rel_offset
            return getattr(self, '_m_section_size', None)


    class SectionMetadata(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(MinimapMmd.SectionMetadata, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.section_type = (self._io.read_bytes(1)).decode(u"ASCII")
            self.style_byte = self._io.read_u1()
            self.attr_count = self._io.read_u1()
            self.attr_decls = []
            for i in range(self.attr_count):
                self.attr_decls.append(MinimapMmd.AttrDecl(self._io, self, self._root))

            self.payload_bytes = self._io.read_bytes_full()


        def _fetch_instances(self):
            pass
            for i in range(len(self.attr_decls)):
                pass
                self.attr_decls[i]._fetch_instances()



    class SectionRecord(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(MinimapMmd.SectionRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.meta_len = self._io.read_u2le()
            self._raw_metadata = self._io.read_bytes(self.meta_len)
            _io__raw_metadata = KaitaiStream(BytesIO(self._raw_metadata))
            self.metadata = MinimapMmd.SectionMetadata(_io__raw_metadata, self, self._root)
            if self.metadata.section_type != u"P":
                pass
                self.geometry_bytes = self._io.read_bytes_full()



        def _fetch_instances(self):
            pass
            self.metadata._fetch_instances()
            if self.metadata.section_type != u"P":
                pass

            _ = self.geometry
            if hasattr(self, '_m_geometry'):
                pass
                self._m_geometry._fetch_instances()


        @property
        def geometry(self):
            """Structured nibble-delta coordinate ring stream(s) decoded from geometry_bytes (chaining next_ring for polygon holes)."""
            if hasattr(self, '_m_geometry'):
                return self._m_geometry

            if  ((self.metadata.section_type != u"P") and (self._io.size() > 2 + self.meta_len)) :
                pass
                _pos = self._io.pos()
                self._io.seek(2 + self.meta_len)
                self._raw__m_geometry = self._io.read_bytes(self._io.size() - (2 + self.meta_len))
                _io__raw__m_geometry = KaitaiStream(BytesIO(self._raw__m_geometry))
                self._m_geometry = MinimapMmd.CoordStream(_io__raw__m_geometry, self, self._root)
                self._io.seek(_pos)

            return getattr(self, '_m_geometry', None)


    @property
    def all_nodes(self):
        """Lazy view over the full global quadtree node directory (total_nodes entries)."""
        if hasattr(self, '_m_all_nodes'):
            return self._m_all_nodes

        _pos = self._io.pos()
        self._io.seek(136)
        self._m_all_nodes = []
        for i in range(self.total_nodes):
            self._m_all_nodes.append(MinimapMmd.NodeEntry(self._io, self, self._root))

        self._io.seek(_pos)
        return getattr(self, '_m_all_nodes', None)

    @property
    def is_v2(self):
        if hasattr(self, '_m_is_v2'):
            return self._m_is_v2

        self._m_is_v2 = self.version_char - 48 == 2
        return getattr(self, '_m_is_v2', None)

    @property
    def node_stride(self):
        if hasattr(self, '_m_node_stride'):
            return self._m_node_stride

        self._m_node_stride = (34 if self.is_v2 else 30)
        return getattr(self, '_m_node_stride', None)

    @property
    def payload_origin(self):
        """File offset of leaf payload byte 0 (verified exact on all 12 A12 & F11 files)."""
        if hasattr(self, '_m_payload_origin'):
            return self._m_payload_origin

        self._m_payload_origin = 136 + self.total_nodes * self.node_stride
        return getattr(self, '_m_payload_origin', None)


