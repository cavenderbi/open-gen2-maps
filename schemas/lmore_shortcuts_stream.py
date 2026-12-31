# This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild
# type: ignore

import kaitaistruct
from kaitaistruct import KaitaiStruct, KaitaiStream, BytesIO
import bigend128_u


if getattr(kaitaistruct, 'API_VERSION', (0, 9)) < (0, 11):
    raise Exception("Incompatible Kaitai Struct Python API: 0.11 or later is required, but you have %s" % (kaitaistruct.__version__))

class LmoreShortcutsStream(KaitaiStruct):
    """Single counted path-step stream in shortcuts.binary at absolute byte offset
    shard.shortcut_base_offset + compressed_road.field_0x78 (loaded by 0x103ae0b4).
    """
    def __init__(self, _io, _parent=None, _root=None):
        super(LmoreShortcutsStream, self).__init__(_io)
        self._parent = _parent
        self._root = _root or self
        self._read()

    def _read(self):
        self.step_count = bigend128_u.Bigend128U(self._io)
        self.steps = []
        for i in range(self.step_count.value):
            self.steps.append(self._io.read_u1())



    def _fetch_instances(self):
        pass
        self.step_count._fetch_instances()
        for i in range(len(self.steps)):
            pass



