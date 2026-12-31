# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO
import bigend128_s
import bigend128_u


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class LmoreShapesPoints(KaitaiStruct):
    """Geometry extent stored in lmore_data/shapes_points.binary and addressed by
    (shapes_offset, shapes_length) in second_index.binary.
    An extent begins with a reference-point pool (ShapePoint_DecodeReferencePointPool,
    0x103c2be8; MyEarly 0x10336b00) followed immediately by edge geometry chunks
    (sub_103c2dfc + ShapePoint_DecodeChunkPoints 0x103c242c; MyEarly 0x10336f20 +
    0x10336340). Because bit-3 chunk bodies take a 1-byte pool_index only when the
    resolved chunk key has nonzero tag nibble in second_index.binary, individual
    chunks are modeled via the parameterized chunk(tag_nonzero) subtype.
    Note: MyEarly (0x10336340 / 0x10336790) has a historical quirk storing bit 7
    at chunk+0x50 and reading trailing_index only when (bit7 != 0 and bit3 == 0);
    all 4 golden cards (A4, A12, F11, K8) follow MyGlobal (bit3 == 0 always reads
    trailing_index).
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(LmoreShapesPoints, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.pool = LmoreShapesPoints.RefPointPool(self._io, self, self._root)
        self.chunks_raw = self._io.read_bytes_full()


    def _fetch_instances(self):
        pass
        self.pool._fetch_instances()

    class Chunk(KaitaiStruct):
        def __init__(self, tag_nonzero, _io, _parent=None, _root=None):
            super(LmoreShapesPoints.Chunk, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.tag_nonzero = tag_nonzero
            self._read()

        def _read(self):
            self.header = LmoreShapesPoints.ChunkHeader(self._io, self, self._root)
            self.body = LmoreShapesPoints.ChunkBody(self.header.type_byte, self.tag_nonzero, self._io, self, self._root)


        def _fetch_instances(self):
            pass
            self.header._fetch_instances()
            self.body._fetch_instances()


    class ChunkBody(KaitaiStruct):
        """Per-chunk body decoded by ShapePoint_DecodeChunkPoints (MyGlobal 0x103c242c).
        All 8 bits of type_byte are resolved:
          - bits 0..1 (low2): terminal point mode. 0 = inline key_delta + key
            (raw_points_s32 - 1 delta_points); 1/2/3 = pool-terminated endpoint
            (raw_points_s32 - 2 delta_points + 1-byte continuation selecting
            2->vec1[idx], 1->vec2[idx], 3->vec2[idx+256]).
          - bit 2 (has_point_count): 1 = read bigend128_u point_count so
            raw_points_s32 = int32(point_count) + 2 (signed 32-bit wrap clamps
            delta_pair_count to 0); 0 = implicit raw_points_s32 = 2.
          - bit 3 (is_pool_first_pt): 0 = read leading_delta, corner_index, and
            trailing_index; 1 = omit them and start from pool (vec1[header.extra]
            when not tag_nonzero, or vec2[pool_index + (pool_index_extend ? 256 : 0)]
            when tag_nonzero).
          - bits 4..5 (corner_selector): 2-bit selector passed to 0x103bc5e0 when
            bit 3 == 0 to resolve the extent corner anchor.
          - bit 6 (pool_index_extend): adds +256 to body pool_index on vec2 when
            is_pool_first_pt and tag_nonzero.
          - bit 7 (is_shared_multi_road): stored at [chunk,#0x51] (0x103c2448) and
            dispatched by 0x103ad9e0: 0 = single-road chunk (0x103ad42c), 1 = shared
            multi-road boundary split via 0x103c1fc4 + 0x103ad5b4 using trailing_index.
        """
        def __init__(self, type_byte, tag_nonzero, _io, _parent=None, _root=None):
            super(LmoreShapesPoints.ChunkBody, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.type_byte = type_byte
            self.tag_nonzero = tag_nonzero
            self._read()

        def _read(self):
            if (not (self.is_pool_first_pt)):
                pass
                self.leading_delta = bigend128_s.Bigend128S(self._io)

            if self.low2 == 0:
                pass
                self.key_delta = bigend128_s.Bigend128S(self._io)

            if self.low2 == 0:
                pass
                self.key = bigend128_u.Bigend128U(self._io)

            if (not (self.is_pool_first_pt)):
                pass
                self.corner_index = bigend128_u.Bigend128U(self._io)

            if  ((self.is_pool_first_pt) and (self.tag_nonzero)) :
                pass
                self.pool_index = self._io.read_u1()

            if self.has_point_count:
                pass
                self.point_count = bigend128_u.Bigend128U(self._io)

            self.points = []
            for i in range(self.delta_pair_count):
                self.points.append(LmoreShapesPoints.DeltaPoint(self._io, self, self._root))

            if self.low2 != 0:
                pass
                self.continuation = self._io.read_u1()

            if (not (self.is_pool_first_pt)):
                pass
                self.trailing_index = bigend128_u.Bigend128U(self._io)



        def _fetch_instances(self):
            pass
            if (not (self.is_pool_first_pt)):
                pass
                self.leading_delta._fetch_instances()

            if self.low2 == 0:
                pass
                self.key_delta._fetch_instances()

            if self.low2 == 0:
                pass
                self.key._fetch_instances()

            if (not (self.is_pool_first_pt)):
                pass
                self.corner_index._fetch_instances()

            if  ((self.is_pool_first_pt) and (self.tag_nonzero)) :
                pass

            if self.has_point_count:
                pass
                self.point_count._fetch_instances()

            for i in range(len(self.points)):
                pass
                self.points[i]._fetch_instances()

            if self.low2 != 0:
                pass

            if (not (self.is_pool_first_pt)):
                pass
                self.trailing_index._fetch_instances()


        @property
        def corner_selector(self):
            if hasattr(self, '_m_corner_selector'):
                return self._m_corner_selector

            self._m_corner_selector = self.type_byte >> 4 & 3
            return getattr(self, '_m_corner_selector', None)

        @property
        def delta_pair_count(self):
            if hasattr(self, '_m_delta_pair_count'):
                return self._m_delta_pair_count

            self._m_delta_pair_count = ((self.effective_points - 1) if self.effective_points - 1 > 0 else 0)
            return getattr(self, '_m_delta_pair_count', None)

        @property
        def effective_points(self):
            if hasattr(self, '_m_effective_points'):
                return self._m_effective_points

            self._m_effective_points = ((self.raw_points_s32 - 1) if self.low2 != 0 else self.raw_points_s32)
            return getattr(self, '_m_effective_points', None)

        @property
        def has_point_count(self):
            if hasattr(self, '_m_has_point_count'):
                return self._m_has_point_count

            self._m_has_point_count = self.type_byte & 4 != 0
            return getattr(self, '_m_has_point_count', None)

        @property
        def is_pool_first_pt(self):
            if hasattr(self, '_m_is_pool_first_pt'):
                return self._m_is_pool_first_pt

            self._m_is_pool_first_pt = self.type_byte & 8 != 0
            return getattr(self, '_m_is_pool_first_pt', None)

        @property
        def is_shared_multi_road(self):
            """Shared multi-road segment boundary flag at [chunk,#0x51] (0x103c2448 -> 0x103ad9e0)."""
            if hasattr(self, '_m_is_shared_multi_road'):
                return self._m_is_shared_multi_road

            self._m_is_shared_multi_road = self.type_byte & 128 != 0
            return getattr(self, '_m_is_shared_multi_road', None)

        @property
        def low2(self):
            if hasattr(self, '_m_low2'):
                return self._m_low2

            self._m_low2 = self.type_byte & 3
            return getattr(self, '_m_low2', None)

        @property
        def pool_index_extend(self):
            if hasattr(self, '_m_pool_index_extend'):
                return self._m_pool_index_extend

            self._m_pool_index_extend = self.type_byte & 64 != 0
            return getattr(self, '_m_pool_index_extend', None)

        @property
        def raw_points_s32(self):
            if hasattr(self, '_m_raw_points_s32'):
                return self._m_raw_points_s32

            self._m_raw_points_s32 = ((((((self.point_count.value & 2147483647) - 1073741824) - 1073741824) + 2) if self.point_count.value >> 31 & 1 != 0 else ((self.point_count.value & 2147483647) + 2)) if self.has_point_count else 2)
            return getattr(self, '_m_raw_points_s32', None)


    class ChunkHeader(KaitaiStruct):
        """Per-chunk framing consumed by sub_103c2dfc (MyEarly 0x10336f20) before
        ShapePoint_DecodeChunkPoints:
          - type_byte: passed as signed byte into chunk_body flags (bits 0..7)
          - value_and_delta_flag: bit 7 selects optional delta; bits 6..0 encode
            road_ordinal (0x7f escape reads 1-byte signed escaped_value) to group
            chunks belonging to the same road in the record
          - extra: stored at [sp,#0x4e]; supplies vec1[extra] index when
            chunk_body.is_pool_first_pt (bit 3) is set and tag_nonzero is false
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesPoints.ChunkHeader, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.type_byte = self._io.read_u1()
            self.value_and_delta_flag = self._io.read_u1()
            if self.value_and_delta_flag & 127 == 127:
                pass
                self.escaped_value = self._io.read_u1()

            self.extra = self._io.read_u1()
            self.key = bigend128_u.Bigend128U(self._io)
            if self.has_delta:
                pass
                self.delta = bigend128_s.Bigend128S(self._io)



        def _fetch_instances(self):
            pass
            if self.value_and_delta_flag & 127 == 127:
                pass

            self.key._fetch_instances()
            if self.has_delta:
                pass
                self.delta._fetch_instances()


        @property
        def has_delta(self):
            if hasattr(self, '_m_has_delta'):
                return self._m_has_delta

            self._m_has_delta = self.value_and_delta_flag & 128 != 0
            return getattr(self, '_m_has_delta', None)

        @property
        def is_escaped(self):
            if hasattr(self, '_m_is_escaped'):
                return self._m_is_escaped

            self._m_is_escaped = self.value_and_delta_flag & 127 == 127
            return getattr(self, '_m_is_escaped', None)

        @property
        def value(self):
            if hasattr(self, '_m_value'):
                return self._m_value

            self._m_value = (self.escaped_value if self.is_escaped else self.value_and_delta_flag & 127)
            return getattr(self, '_m_value', None)


    class DeltaPoint(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesPoints.DeltaPoint, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.dx = bigend128_s.Bigend128S(self._io)
            self.dy = bigend128_s.Bigend128S(self._io)


        def _fetch_instances(self):
            pass
            self.dx._fetch_instances()
            self.dy._fetch_instances()


    class PoolPoint(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesPoints.PoolPoint, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.dx = bigend128_u.Bigend128U(self._io)
            self.dy = bigend128_u.Bigend128U(self._io)


        def _fetch_instances(self):
            pass
            self.dx._fetch_instances()
            self.dy._fetch_instances()


    class RefPointPool(KaitaiStruct):
        """Per-extent reference-point pool parsed by 0x103c2be8."""
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreShapesPoints.RefPointPool, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.raw_count = bigend128_u.Bigend128U(self._io)
            if self.point_count < 1:
                pass
                self.empty_tail = bigend128_u.Bigend128U(self._io)

            if self.point_count >= 1:
                pass
                self.flag_byte = self._io.read_u1()

            if self.point_count >= 1:
                pass
                self.discarded_varint = bigend128_u.Bigend128U(self._io)

            if self.point_count >= 1:
                pass
                self.vec1 = []
                for i in range(self.vec1_count):
                    self.vec1.append(LmoreShapesPoints.PoolPoint(self._io, self, self._root))


            if  ((self.point_count >= 1) and (self.vec2_count > 0)) :
                pass
                self.vec2 = []
                for i in range(self.vec2_count):
                    self.vec2.append(LmoreShapesPoints.PoolPoint(self._io, self, self._root))


            if self.point_count >= 1:
                pass
                self.prefix_chunk_count = bigend128_u.Bigend128U(self._io)



        def _fetch_instances(self):
            pass
            self.raw_count._fetch_instances()
            if self.point_count < 1:
                pass
                self.empty_tail._fetch_instances()

            if self.point_count >= 1:
                pass

            if self.point_count >= 1:
                pass
                self.discarded_varint._fetch_instances()

            if self.point_count >= 1:
                pass
                for i in range(len(self.vec1)):
                    pass
                    self.vec1[i]._fetch_instances()


            if  ((self.point_count >= 1) and (self.vec2_count > 0)) :
                pass
                for i in range(len(self.vec2)):
                    pass
                    self.vec2[i]._fetch_instances()


            if self.point_count >= 1:
                pass
                self.prefix_chunk_count._fetch_instances()


        @property
        def point_count(self):
            """Signed 32-bit pool count controlling branch selection."""
            if hasattr(self, '_m_point_count'):
                return self._m_point_count

            self._m_point_count = ((((self.raw_count.value & 2147483647) - 1073741824) - 1073741824) if self.raw_count.value >> 31 & 1 != 0 else (self.raw_count.value & 2147483647))
            return getattr(self, '_m_point_count', None)

        @property
        def vec1_count(self):
            if hasattr(self, '_m_vec1_count'):
                return self._m_vec1_count

            self._m_vec1_count = (256 if  ((self.point_count >= 256) and (self.flag_byte == 0))  else self.flag_byte)
            return getattr(self, '_m_vec1_count', None)

        @property
        def vec2_count(self):
            if hasattr(self, '_m_vec2_count'):
                return self._m_vec2_count

            self._m_vec2_count = ((self.point_count - self.vec1_count) if self.point_count > self.vec1_count else 0)
            return getattr(self, '_m_vec2_count', None)



