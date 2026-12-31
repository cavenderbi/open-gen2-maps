# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO
import bigend128_s
import bigend128_u


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class LmoreDataShard(KaitaiStruct):
    """Single graph-shard record addressed by second_index.binary (data_offset, data_length).
    Pass is_nonbase = (family != 0): non-base shards (data.binary1..12) prepend
    ShortcutBaseOffset + two WeightBlock varints before the 4-byte shard header.
    Verified against NavMapPluginMyGlobal.dll 0x103bff24, 0x103a9778, 0x103a9c80,
    0x103aec04, 0x103af688.
    Note on owned_edge_body length_ext: 0x103aec04 gates the cached_shape_point
    extension offset (length_ext) on signed(raw_length) > 9999 (unconditionally for
    compressed bodies, and only when not is_nonbase for uncompressed bodies at
    0x103af4dc). Because raw_length follows the variable-width canonical Huffman
    token from tables.binary (table 3 or 4), length_ext cannot be decoded inside
    this standalone schema without breaking external callers that pass only
    is_nonbase; host code pairs owned_edge_body(is_nonbase).huffman_and_tail_raw
    with lmore_tables.
    """
    def __init__(self, is_nonbase, _io, _parent=None, _root=None):
        super(LmoreDataShard, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self.is_nonbase = is_nonbase
        self._read()

    def _read(self):
        if self.is_nonbase:
            pass
            self.preamble = LmoreDataShard.NonbasePreamble(self._io, self, self._root)

        self.raw_count = self._io.read_u1()
        self.raw_count_a = self._io.read_u1()
        self.raw_count_b = self._io.read_u1()
        self.cutoff_flag = self._io.read_u1()
        self.offset_cells = []
        for i in range(self.count):
            self.offset_cells.append(LmoreDataShard.OffsetCell((1 if i < self.count_a else (2 if i < self.count_a + self.count_b else 3)), self._io, self, self._root))



    def _fetch_instances(self):
        pass
        if self.is_nonbase:
            pass
            self.preamble._fetch_instances()

        for i in range(len(self.offset_cells)):
            pass
            self.offset_cells[i]._fetch_instances()

        _ = self.subrecords
        if hasattr(self, '_m_subrecords'):
            pass
            for i in range(len(self._m_subrecords)):
                pass
                self._m_subrecords[i]._fetch_instances()



    class BaseNodeHdr(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreDataShard.BaseNodeHdr, self).__init__(_io)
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
        def incoming_ref_count(self):
            if hasattr(self, '_m_incoming_ref_count'):
                return self._m_incoming_ref_count

            self._m_incoming_ref_count = (self.b1 & 15)
            return getattr(self, '_m_incoming_ref_count', None)

        @property
        def nib2(self):
            if hasattr(self, '_m_nib2'):
                return self._m_nib2

            self._m_nib2 = (self.b1 >> 4 & 15)
            return getattr(self, '_m_nib2', None)

        @property
        def nib3(self):
            if hasattr(self, '_m_nib3'):
                return self._m_nib3

            self._m_nib3 = (self.b1 & 15)
            return getattr(self, '_m_nib3', None)

        @property
        def nib5(self):
            if hasattr(self, '_m_nib5'):
                return self._m_nib5

            self._m_nib5 = (self.b2 & 15)
            return getattr(self, '_m_nib5', None)

        @property
        def out_cnt(self):
            if hasattr(self, '_m_out_cnt'):
                return self._m_out_cnt

            self._m_out_cnt = (self.b0 >> 4 & 15)
            return getattr(self, '_m_out_cnt', None)

        @property
        def outgoing_ref_count(self):
            if hasattr(self, '_m_outgoing_ref_count'):
                return self._m_outgoing_ref_count

            self._m_outgoing_ref_count = (self.b1 >> 4 & 15)
            return getattr(self, '_m_outgoing_ref_count', None)

        @property
        def owned_edges(self):
            if hasattr(self, '_m_owned_edges'):
                return self._m_owned_edges

            self._m_owned_edges = (self.b0 & 15)
            return getattr(self, '_m_owned_edges', None)

        @property
        def physical_ref_count(self):
            if hasattr(self, '_m_physical_ref_count'):
                return self._m_physical_ref_count

            self._m_physical_ref_count = (self.b2 & 15)
            return getattr(self, '_m_physical_ref_count', None)

        @property
        def total_edges(self):
            if hasattr(self, '_m_total_edges'):
                return self._m_total_edges

            self._m_total_edges = (self.b2 >> 4 & 15)
            return getattr(self, '_m_total_edges', None)


    class BudgetLevelPair(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreDataShard.BudgetLevelPair, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.forward_delta = bigend128_u.Bigend128U(self._io)
            self.backward_delta = bigend128_u.Bigend128U(self._io)


        def _fetch_instances(self):
            pass
            self.forward_delta._fetch_instances()
            self.backward_delta._fetch_instances()


    class DistanceBudget(KaitaiStruct):
        """Per-node directional distance budget block parsed by 0x103a9c80.
        Emitted on base nodes iff idx < cutoff_flag and on all non-base nodes.
        Contains level-0 forward budget, signed level-0 backward delta, and
        per-level (forward_delta, backward_delta) pairs up to (global_max_level - 1).
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreDataShard.DistanceBudget, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.level0_forward = bigend128_u.Bigend128U(self._io)
            self.level0_backward_delta = bigend128_s.Bigend128S(self._io)
            self.level_deltas = []
            i = 0
            while not self._io.is_eof():
                self.level_deltas.append(LmoreDataShard.BudgetLevelPair(self._io, self, self._root))
                i += 1



        def _fetch_instances(self):
            pass
            self.level0_forward._fetch_instances()
            self.level0_backward_delta._fetch_instances()
            for i in range(len(self.level_deltas)):
                pass
                self.level_deltas[i]._fetch_instances()


        @property
        def level0_backward(self):
            if hasattr(self, '_m_level0_backward'):
                return self._m_level0_backward

            self._m_level0_backward = self.level0_forward.value + self.level0_backward_delta.value
            return getattr(self, '_m_level0_backward', None)


    class EdgeRef(KaitaiStruct):
        def __init__(self, is_nonbase, _io, _parent=None, _root=None):
            super(LmoreDataShard.EdgeRef, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.is_nonbase = is_nonbase
            self._read()

        def _read(self):
            self.b0 = self._io.read_u1()
            self.b1 = self._io.read_u1()


        def _fetch_instances(self):
            pass

        @property
        def actual_body_len(self):
            if hasattr(self, '_m_actual_body_len'):
                return self._m_actual_body_len

            self._m_actual_body_len = (self.b0 if self.is_nonbase else self.b1)
            return getattr(self, '_m_actual_body_len', None)

        @property
        def flags(self):
            if hasattr(self, '_m_flags'):
                return self._m_flags

            self._m_flags = (self.b1 if self.is_nonbase else self.b0)
            return getattr(self, '_m_flags', None)


    class IncidentRef(KaitaiStruct):
        """Incident-edge reference entry parsed after owned_bodies (0x103aa3a4).
        Base entries pack ordinal (bits 0..3), special (bit 4), incoming/outgoing
        boundary (bits 5/6), relative delta flag (bit 7), 1-byte target_selector,
        and optional signed record_delta.
        Non-base entries use lead=0xff as a local owned-road alias marker followed
        by alias_context; otherwise lead is the context byte. Next come
        ordinal_control (bit 7 = has_record_delta, bits 6..0 = ordinal or 0x7f
        escape), optional extended_ordinal, target_selector (omitted on aliases),
        and optional signed record_delta.
        """
        def __init__(self, is_nonbase, _io, _parent=None, _root=None):
            super(LmoreDataShard.IncidentRef, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.is_nonbase = is_nonbase
            self._read()

        def _read(self):
            self.lead = self._io.read_u1()
            if  ((self.is_nonbase) and (self.lead == 255)) :
                pass
                self.alias_context = self._io.read_u1()

            if self.is_nonbase:
                pass
                self.ordinal_control = self._io.read_u1()

            if  ((self.is_nonbase) and (self.ordinal_control & 127 == 127)) :
                pass
                self.extended_ordinal = self._io.read_u1()

            if (not (self.is_alias)):
                pass
                self.target_selector = self._io.read_u1()

            if self.has_record_delta:
                pass
                self.record_delta = bigend128_s.Bigend128S(self._io)



        def _fetch_instances(self):
            pass
            if  ((self.is_nonbase) and (self.lead == 255)) :
                pass

            if self.is_nonbase:
                pass

            if  ((self.is_nonbase) and (self.ordinal_control & 127 == 127)) :
                pass

            if (not (self.is_alias)):
                pass

            if self.has_record_delta:
                pass
                self.record_delta._fetch_instances()


        @property
        def context_byte(self):
            if hasattr(self, '_m_context_byte'):
                return self._m_context_byte

            self._m_context_byte = (self.alias_context if self.is_alias else self.lead)
            return getattr(self, '_m_context_byte', None)

        @property
        def has_extended_ordinal(self):
            if hasattr(self, '_m_has_extended_ordinal'):
                return self._m_has_extended_ordinal

            self._m_has_extended_ordinal =  ((self.is_nonbase) and (self.ordinal_control & 127 == 127)) 
            return getattr(self, '_m_has_extended_ordinal', None)

        @property
        def has_record_delta(self):
            if hasattr(self, '_m_has_record_delta'):
                return self._m_has_record_delta

            self._m_has_record_delta = (self.ordinal_control & 128 != 0 if self.is_nonbase else self.lead & 128 != 0)
            return getattr(self, '_m_has_record_delta', None)

        @property
        def is_alias(self):
            if hasattr(self, '_m_is_alias'):
                return self._m_is_alias

            self._m_is_alias =  ((self.is_nonbase) and (self.lead == 255)) 
            return getattr(self, '_m_is_alias', None)

        @property
        def is_incoming_boundary(self):
            if hasattr(self, '_m_is_incoming_boundary'):
                return self._m_is_incoming_boundary

            self._m_is_incoming_boundary =  (((not (self.is_nonbase))) and (self.lead & 32 != 0)) 
            return getattr(self, '_m_is_incoming_boundary', None)

        @property
        def is_outgoing_boundary(self):
            if hasattr(self, '_m_is_outgoing_boundary'):
                return self._m_is_outgoing_boundary

            self._m_is_outgoing_boundary =  (((not (self.is_nonbase))) and (self.lead & 64 != 0)) 
            return getattr(self, '_m_is_outgoing_boundary', None)

        @property
        def is_special(self):
            if hasattr(self, '_m_is_special'):
                return self._m_is_special

            self._m_is_special = (self.context_byte == 254 if self.is_nonbase else self.lead & 16 != 0)
            return getattr(self, '_m_is_special', None)

        @property
        def ordinal(self):
            if hasattr(self, '_m_ordinal'):
                return self._m_ordinal

            self._m_ordinal = ((self.extended_ordinal if self.has_extended_ordinal else (self.ordinal_control & 127)) if self.is_nonbase else (self.lead & 15))
            return getattr(self, '_m_ordinal', None)


    class NodeRecord(KaitaiStruct):
        """Graph node payload parsed by 0x103a9778 and 0x103a9c80.
        All 2-byte owned-edge descriptors precede prefix_byte, the 103a9c80 distance
        budget block, non-base coordinate varints, owned road bodies, and any trailing
        incident-edge reference tail.
        """
        def __init__(self, is_nonbase, has_base_budget, _io, _parent=None, _root=None):
            super(LmoreDataShard.NodeRecord, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.is_nonbase = is_nonbase
            self.has_base_budget = has_base_budget
            self._read()

        def _read(self):
            if (not (self.is_nonbase)):
                pass
                self._raw_base_hdr = self._io.read_bytes(3)
                _io__raw_base_hdr = KaitaiStream(BytesIO(self._raw_base_hdr))
                self.base_hdr = LmoreDataShard.BaseNodeHdr(_io__raw_base_hdr, self, self._root)

            if self.is_nonbase:
                pass
                self._raw_nonbase_hdr = self._io.read_bytes(4)
                _io__raw_nonbase_hdr = KaitaiStream(BytesIO(self._raw_nonbase_hdr))
                self.nonbase_hdr = LmoreDataShard.NonbaseNodeHdr(_io__raw_nonbase_hdr, self, self._root)

            self.edge_refs = []
            for i in range(self.total_edges):
                self.edge_refs.append(LmoreDataShard.EdgeRef(self.is_nonbase, self._io, self, self._root))

            self.prefix_byte = self._io.read_u1()
            if self.budget_byte_len > 0:
                pass
                self._raw_budget_bytes = self._io.read_bytes(self.budget_byte_len)
                _io__raw_budget_bytes = KaitaiStream(BytesIO(self._raw_budget_bytes))
                self.budget_bytes = LmoreDataShard.DistanceBudget(_io__raw_budget_bytes, self, self._root)

            if self.is_nonbase:
                pass
                self.nonbase_coord_x = bigend128_u.Bigend128U(self._io)

            if self.is_nonbase:
                pass
                self.nonbase_coord_y = bigend128_u.Bigend128U(self._io)

            self._raw_owned_bodies = []
            self.owned_bodies = []
            for i in range(self.total_edges):
                self._raw_owned_bodies.append(self._io.read_bytes(self.edge_refs[i].actual_body_len))
                _io__raw_owned_bodies = KaitaiStream(BytesIO(self._raw_owned_bodies[i]))
                self.owned_bodies.append(LmoreDataShard.OwnedEdgeBody(self.is_nonbase, _io__raw_owned_bodies, self, self._root))

            if self.has_first_group_span:
                pass
                self.first_group_span = bigend128_u.Bigend128U(self._io)

            self.incident_refs = []
            for i in range(self.incident_ref_count):
                self.incident_refs.append(LmoreDataShard.IncidentRef(self.is_nonbase, self._io, self, self._root))



        def _fetch_instances(self):
            pass
            if (not (self.is_nonbase)):
                pass
                self.base_hdr._fetch_instances()

            if self.is_nonbase:
                pass
                self.nonbase_hdr._fetch_instances()

            for i in range(len(self.edge_refs)):
                pass
                self.edge_refs[i]._fetch_instances()

            if self.budget_byte_len > 0:
                pass
                self.budget_bytes._fetch_instances()

            if self.is_nonbase:
                pass
                self.nonbase_coord_x._fetch_instances()

            if self.is_nonbase:
                pass
                self.nonbase_coord_y._fetch_instances()

            for i in range(len(self.owned_bodies)):
                pass
                self.owned_bodies[i]._fetch_instances()

            if self.has_first_group_span:
                pass
                self.first_group_span._fetch_instances()

            for i in range(len(self.incident_refs)):
                pass
                self.incident_refs[i]._fetch_instances()


        @property
        def budget_byte_len(self):
            if hasattr(self, '_m_budget_byte_len'):
                return self._m_budget_byte_len

            self._m_budget_byte_len = ((self.prefix_byte & 63) if self.is_nonbase else (self.prefix_byte & 15))
            return getattr(self, '_m_budget_byte_len', None)

        @property
        def flag_bit6(self):
            """Node class flag at param_4[6] in 0x103a9778 (read by 0x103a9b90)."""
            if hasattr(self, '_m_flag_bit6'):
                return self._m_flag_bit6

            self._m_flag_bit6 = (self.nonbase_hdr.flag_bit6 if self.is_nonbase else self.prefix_byte & 128 != 0)
            return getattr(self, '_m_flag_bit6', None)

        @property
        def flag_bit7(self):
            """Node class flag at param_4[7] in 0x103a9778 (read by 0x103a9c30)."""
            if hasattr(self, '_m_flag_bit7'):
                return self._m_flag_bit7

            self._m_flag_bit7 = (self.nonbase_hdr.flag_bit7 if self.is_nonbase else self.prefix_byte & 64 != 0)
            return getattr(self, '_m_flag_bit7', None)

        @property
        def has_first_group_span(self):
            if hasattr(self, '_m_has_first_group_span'):
                return self._m_has_first_group_span

            self._m_has_first_group_span = ( ((self.nonbase_hdr.outgoing_ref_count > 0) and (self.nonbase_hdr.incoming_ref_count > 0))  if self.is_nonbase else False)
            return getattr(self, '_m_has_first_group_span', None)

        @property
        def incident_ref_count(self):
            if hasattr(self, '_m_incident_ref_count'):
                return self._m_incident_ref_count

            self._m_incident_ref_count = (self.nonbase_hdr.physical_ref_count if self.is_nonbase else self.base_hdr.physical_ref_count)
            return getattr(self, '_m_incident_ref_count', None)

        @property
        def owned_edges(self):
            if hasattr(self, '_m_owned_edges'):
                return self._m_owned_edges

            self._m_owned_edges = (self.nonbase_hdr.owned_edges if self.is_nonbase else self.base_hdr.owned_edges)
            return getattr(self, '_m_owned_edges', None)

        @property
        def prefix_flag_a(self):
            """Node flag at param_4[9] in 0x103a9778."""
            if hasattr(self, '_m_prefix_flag_a'):
                return self._m_prefix_flag_a

            self._m_prefix_flag_a = (self.prefix_byte & 128 != 0 if self.is_nonbase else self.prefix_byte & 32 != 0)
            return getattr(self, '_m_prefix_flag_a', None)

        @property
        def prefix_flag_b(self):
            """Node flag at param_4[10] in 0x103a9778 (read by 0x103a9be0)."""
            if hasattr(self, '_m_prefix_flag_b'):
                return self._m_prefix_flag_b

            self._m_prefix_flag_b = (self.prefix_byte & 64 != 0 if self.is_nonbase else self.prefix_byte & 16 != 0)
            return getattr(self, '_m_prefix_flag_b', None)

        @property
        def total_edges(self):
            if hasattr(self, '_m_total_edges'):
                return self._m_total_edges

            self._m_total_edges = (self.nonbase_hdr.owned_edges if self.is_nonbase else self.base_hdr.total_edges)
            return getattr(self, '_m_total_edges', None)


    class NonbaseNodeHdr(KaitaiStruct):
        """4-byte non-base node header parsed by 0x103a9778.
        flag_bit6 (b0 & 0x80 -> param_4[6] / 0x103a9b90) and flag_bit7
        (b1 & 0x80 -> param_4[7] / 0x103a9c30) are mutually exclusive node class flags.
        """
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreDataShard.NonbaseNodeHdr, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.b0 = self._io.read_u1()
            self.b1 = self._io.read_u1()
            self.b2 = self._io.read_u1()
            self.b3 = self._io.read_u1()


        def _fetch_instances(self):
            pass

        @property
        def flag_bit6(self):
            if hasattr(self, '_m_flag_bit6'):
                return self._m_flag_bit6

            self._m_flag_bit6 = self.b0 & 128 != 0
            return getattr(self, '_m_flag_bit6', None)

        @property
        def flag_bit7(self):
            if hasattr(self, '_m_flag_bit7'):
                return self._m_flag_bit7

            self._m_flag_bit7 = self.b1 & 128 != 0
            return getattr(self, '_m_flag_bit7', None)

        @property
        def group1_edges(self):
            if hasattr(self, '_m_group1_edges'):
                return self._m_group1_edges

            self._m_group1_edges = (self.b0 & 127)
            return getattr(self, '_m_group1_edges', None)

        @property
        def group2_edges(self):
            if hasattr(self, '_m_group2_edges'):
                return self._m_group2_edges

            self._m_group2_edges = (self.b1 & 127)
            return getattr(self, '_m_group2_edges', None)

        @property
        def incoming_ref_count(self):
            if hasattr(self, '_m_incoming_ref_count'):
                return self._m_incoming_ref_count

            self._m_incoming_ref_count = ((self.b1 & 127) - self.b3)
            return getattr(self, '_m_incoming_ref_count', None)

        @property
        def outgoing_ref_count(self):
            if hasattr(self, '_m_outgoing_ref_count'):
                return self._m_outgoing_ref_count

            self._m_outgoing_ref_count = ((self.b0 & 127) - self.b2)
            return getattr(self, '_m_outgoing_ref_count', None)

        @property
        def owned_edges(self):
            """Total owned edge bodies (b2 + b3), verified against A4/A12/F11/K8."""
            if hasattr(self, '_m_owned_edges'):
                return self._m_owned_edges

            self._m_owned_edges = self.b2 + self.b3
            return getattr(self, '_m_owned_edges', None)

        @property
        def physical_ref_count(self):
            if hasattr(self, '_m_physical_ref_count'):
                return self._m_physical_ref_count

            self._m_physical_ref_count = self.outgoing_ref_count + self.incoming_ref_count
            return getattr(self, '_m_physical_ref_count', None)


    class NonbasePreamble(KaitaiStruct):
        def __init__(self, _io, _parent=None, _root=None):
            super(LmoreDataShard.NonbasePreamble, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self._read()

        def _read(self):
            self.shortcut_base_offset = self._io.read_u4le()
            self.weight_start_entry = bigend128_u.Bigend128U(self._io)
            self.weight_entry_count = bigend128_u.Bigend128U(self._io)


        def _fetch_instances(self):
            pass
            self.weight_start_entry._fetch_instances()
            self.weight_entry_count._fetch_instances()


    class OffsetCell(KaitaiStruct):
        def __init__(self, width, _io, _parent=None, _root=None):
            super(LmoreDataShard.OffsetCell, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.width = width
            self._read()

        def _read(self):
            self.b0 = self._io.read_u1()
            if self.width >= 2:
                pass
                self.b1 = self._io.read_u1()

            if self.width >= 3:
                pass
                self.b2 = self._io.read_u1()



        def _fetch_instances(self):
            pass
            if self.width >= 2:
                pass

            if self.width >= 3:
                pass


        @property
        def b1_term(self):
            if hasattr(self, '_m_b1_term'):
                return self._m_b1_term

            self._m_b1_term = (self.b1 if self.width >= 2 else 0)
            return getattr(self, '_m_b1_term', None)

        @property
        def b2_term(self):
            if hasattr(self, '_m_b2_term'):
                return self._m_b2_term

            self._m_b2_term = (self.b2 if self.width >= 3 else 0)
            return getattr(self, '_m_b2_term', None)

        @property
        def value(self):
            if hasattr(self, '_m_value'):
                return self._m_value

            self._m_value = (self.b0 + self.b1_term * 256) + self.b2_term * 65536
            return getattr(self, '_m_value', None)


    class OwnedEdgeBody(KaitaiStruct):
        """Owned compressed (bit 7 of prefix0 set) or uncompressed road body prefix.
        huffman_and_tail_raw holds a canonical Huffman attribute token (tables.binary
        table 4 when is_compressed, table 3 when uncompressed), cost/length/attribute
        fields, optional length_ext (bigend128_u when signed(raw_length) > 9999 and
        either is_compressed or not is_nonbase per 0x103aec04/0x103af4dc), and
        optional tail/copy commands (0x103af688).
        """
        def __init__(self, is_nonbase, _io, _parent=None, _root=None):
            super(LmoreDataShard.OwnedEdgeBody, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.is_nonbase = is_nonbase
            self._read()

        def _read(self):
            self.prefix0 = self._io.read_u1()
            self.prefix1 = self._io.read_u1()
            self.prefix2 = self._io.read_u1()
            if self.has_record_delta:
                pass
                self.record_delta = bigend128_s.Bigend128S(self._io)

            self.huffman_and_tail_raw = self._io.read_bytes_full()


        def _fetch_instances(self):
            pass
            if self.has_record_delta:
                pass
                self.record_delta._fetch_instances()


        @property
        def has_record_delta(self):
            if hasattr(self, '_m_has_record_delta'):
                return self._m_has_record_delta

            self._m_has_record_delta = self.prefix1 & 128 != 0
            return getattr(self, '_m_has_record_delta', None)

        @property
        def is_compressed(self):
            if hasattr(self, '_m_is_compressed'):
                return self._m_is_compressed

            self._m_is_compressed = self.prefix0 & 128 != 0
            return getattr(self, '_m_is_compressed', None)

        @property
        def opp_bearing(self):
            if hasattr(self, '_m_opp_bearing'):
                return self._m_opp_bearing

            self._m_opp_bearing = self.prefix1 & 127
            return getattr(self, '_m_opp_bearing', None)

        @property
        def owner_bearing(self):
            if hasattr(self, '_m_owner_bearing'):
                return self._m_owner_bearing

            self._m_owner_bearing = self.prefix0 & 127
            return getattr(self, '_m_owner_bearing', None)


    class SubrecordSlice(KaitaiStruct):
        def __init__(self, idx, _io, _parent=None, _root=None):
            super(LmoreDataShard.SubrecordSlice, self).__init__(_io)
            self._parent = _parent
            self._root = _root
            self.idx = idx
            self._read()

        def _read(self):
            pass


        def _fetch_instances(self):
            pass
            _ = self.node
            if hasattr(self, '_m_node'):
                pass
                self._m_node._fetch_instances()


        @property
        def len_data(self):
            if hasattr(self, '_m_len_data'):
                return self._m_len_data

            self._m_len_data = (self._parent.table_end + self._parent.offset_cells[self.idx].value) - self.start_off
            return getattr(self, '_m_len_data', None)

        @property
        def node(self):
            if hasattr(self, '_m_node'):
                return self._m_node

            io = self._root._io
            _pos = io.pos()
            io.seek(self.start_off)
            self._raw__m_node = io.read_bytes(self.len_data)
            _io__raw__m_node = KaitaiStream(BytesIO(self._raw__m_node))
            self._m_node = LmoreDataShard.NodeRecord(self._root.is_nonbase, self.idx < self._root.cutoff_flag, _io__raw__m_node, self, self._root)
            io.seek(_pos)
            return getattr(self, '_m_node', None)

        @property
        def start_off(self):
            if hasattr(self, '_m_start_off'):
                return self._m_start_off

            self._m_start_off = self._parent.table_end + (0 if self.idx == 0 else self._parent.offset_cells[self.idx - 1].value)
            return getattr(self, '_m_start_off', None)


    @property
    def count(self):
        if hasattr(self, '_m_count'):
            return self._m_count

        self._m_count = (256 if self.raw_count == 0 else self.raw_count)
        return getattr(self, '_m_count', None)

    @property
    def count_a(self):
        if hasattr(self, '_m_count_a'):
            return self._m_count_a

        self._m_count_a = self.raw_count_a
        return getattr(self, '_m_count_a', None)

    @property
    def count_b(self):
        if hasattr(self, '_m_count_b'):
            return self._m_count_b

        self._m_count_b = (256 if  ((self.count == 256) and (self.raw_count_a == 0) and (self.raw_count_b == 0))  else self.raw_count_b)
        return getattr(self, '_m_count_b', None)

    @property
    def count_c(self):
        if hasattr(self, '_m_count_c'):
            return self._m_count_c

        self._m_count_c = (self.count - self.count_a) - self.count_b
        return getattr(self, '_m_count_c', None)

    @property
    def subrecords(self):
        if hasattr(self, '_m_subrecords'):
            return self._m_subrecords

        self._m_subrecords = []
        for i in range(self.count):
            self._m_subrecords.append(LmoreDataShard.SubrecordSlice(i, self._io, self, self._root))

        return getattr(self, '_m_subrecords', None)

    @property
    def table_end(self):
        if hasattr(self, '_m_table_end'):
            return self._m_table_end

        self._m_table_end = self._io.pos()
        return getattr(self, '_m_table_end', None)


