// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.ArrayList;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;
import java.util.List;


/**
 * Binary resource archive (`resource_plugin.bin`) used by Ford SYNC 2
 * (Wolverine) `NavMapPluginMyGlobal.dll` and `NavMapPluginMyEarly.dll`.
 * 
 * Verified against `NavMapPluginMyGlobal.dll` (`0x1003d3c0` file open,
 * `0x100ab564` / `0x105a1ff4` / `0x105a4bc8` archive parser, `0x105a7de0`
 * ID lookup, `0x105a4f28` payload unpacker), `NavMapPluginMyEarly.dll`
 * (`0x101787e0` / `0x101c4cc0` / `0x1024e75c` / `0x10246120`), and both
 * stock `MyGlobal/resource_plugin.bin` (`1,452,838` B, 14 outer + 169 nested
 * entries) and `MyEarly/resource_plugin.bin` (`1,692,135` B, 27 entries).
 * 
 * Layout:
 * - 32-byte (`0x20`) header: magic/version `(17, 1, 1)`, `num_groups`,
 *   `groups_offset` (`0x20`), `groups_size` (`num_groups * 8`),
 *   `offsets_offset`, `num_entries`, `data_offset` (`offsets[0]`), and
 *   `logical_total_size` (`data_offset + sum_over_groups(entry_sizes)`).
 * - `num_groups` x 8-byte group descriptors mapping `(res_type, id..id+span)`
 *   either to a contiguous range `[start_idx .. start_idx + span]` or (when
 *   `span == 0`) to a single shared/aliased `entry_idx = start_idx`.
 * - `(num_entries + 1)` x `u4le` offsets spanning `[data_offset .. EOF]`.
 *   Zero-length entries (`offsets[i] == offsets[i+1]`) represent deduplicated
 *   empty slots.
 * - Each non-empty entry begins with `[u2le payload_offset][strz mime_type]`,
 *   4-byte aligned with NUL padding up to `payload_offset`, followed by the
 *   raw payload (PNG image, `0xe7` sprite-atlas metadata, nested
 *   `resource_plugin` sub-package, or `IF\x00\x01` bitmap/icon font).
 */
public class ResourcePlugin extends KaitaiStruct.ReadWrite {
    public static ResourcePlugin fromFile(String fileName) throws IOException {
        return new ResourcePlugin(new ByteBufferKaitaiStream(fileName));
    }
    public ResourcePlugin() {
        this(null, null, null);
    }

    public ResourcePlugin(KaitaiStream _io) {
        this(_io, null, null);
    }

    public ResourcePlugin(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public ResourcePlugin(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, ResourcePlugin _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.header = new PkgHeader(this._io, this, _root);
        this.header._read();
        this.groups = new ArrayList<GroupEntry>();
        for (int i = 0; i < header().numGroups(); i++) {
            GroupEntry _t_groups = new GroupEntry(this._io, this, _root);
            try {
                _t_groups._read();
            } finally {
                this.groups.add(_t_groups);
            }
        }
        this.offsets = new ArrayList<Long>();
        for (int i = 0; i < header().numEntries() + 1; i++) {
            this.offsets.add(this._io.readU4le());
        }
        this._raw_entries = new ArrayList<byte[]>();
        this.entries = new ArrayList<ResourceEntry>();
        for (int i = 0; i < header().numEntries(); i++) {
            this._raw_entries.add(this._io.readBytes(offsets().get(((Number) (i + 1)).intValue()) - offsets().get(((Number) (i)).intValue())));
            KaitaiStream _io__raw_entries = new ByteBufferKaitaiStream(this._raw_entries.get(i));
            ResourceEntry _t_entries = new ResourceEntry(_io__raw_entries, this, _root);
            try {
                _t_entries._read();
            } finally {
                this.entries.add(_t_entries);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        this.header._fetchInstances();
        for (int i = 0; i < this.groups.size(); i++) {
            this.groups.get(((Number) (i)).intValue())._fetchInstances();
        }
        for (int i = 0; i < this.offsets.size(); i++) {
        }
        for (int i = 0; i < this.entries.size(); i++) {
            this.entries.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this.header._write_Seq(this._io);
        for (int i = 0; i < this.groups.size(); i++) {
            this.groups.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
        for (int i = 0; i < this.offsets.size(); i++) {
            this._io.writeU4le(this.offsets.get(((Number) (i)).intValue()));
        }
        this._raw_entries = new ArrayList<byte[]>();
        for (int i = 0; i < this.entries.size(); i++) {
            final KaitaiStream _io__raw_entries = new ByteBufferKaitaiStream(offsets().get(((Number) (i + 1)).intValue()) - offsets().get(((Number) (i)).intValue()));
            this._io.addChildStream(_io__raw_entries);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (offsets().get(((Number) (i + 1)).intValue()) - offsets().get(((Number) (i)).intValue())));
                final ResourcePlugin _this = this;
                final int _i = i;
                _io__raw_entries.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_entries.add(_io__raw_entries.toByteArray());
                        if (_this._raw_entries.get(((Number) (_i)).intValue()).length != offsets().get(((Number) (_i + 1)).intValue()) - offsets().get(((Number) (_i)).intValue()))
                            throw new ConsistencyError("raw(entries)", offsets().get(((Number) (_i + 1)).intValue()) - offsets().get(((Number) (_i)).intValue()), _this._raw_entries.get(((Number) (_i)).intValue()).length);
                        parent.writeBytes(_this._raw_entries.get(((Number) (_i)).intValue()));
                    }
                });
            }
            this.entries.get(((Number) (i)).intValue())._write_Seq(_io__raw_entries);
        }
    }

    public void _check() {
        if (!Objects.equals(this.header._root(), _root()))
            throw new ConsistencyError("header", _root(), this.header._root());
        if (!Objects.equals(this.header._parent(), this))
            throw new ConsistencyError("header", this, this.header._parent());
        if (this.groups.size() != header().numGroups())
            throw new ConsistencyError("groups", header().numGroups(), this.groups.size());
        for (int i = 0; i < this.groups.size(); i++) {
            if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("groups", _root(), this.groups.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("groups", this, this.groups.get(((Number) (i)).intValue())._parent());
        }
        if (this.offsets.size() != header().numEntries() + 1)
            throw new ConsistencyError("offsets", header().numEntries() + 1, this.offsets.size());
        for (int i = 0; i < this.offsets.size(); i++) {
        }
        if (this.entries.size() != header().numEntries())
            throw new ConsistencyError("entries", header().numEntries(), this.entries.size());
        for (int i = 0; i < this.entries.size(); i++) {
            if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
        }
        _dirty = false;
    }

    /**
     * 8-byte resource ID group descriptor (`0x105a4cf4`, `0x105a7de0`).
     * When `span != 0` (or on the final group if `span == num_entries - start_idx - 1`),
     * IDs `[start_id .. start_id + span]` map sequentially to `entries[start_idx .. start_idx + span]`.
     * Otherwise (`span == 0`), `start_id` maps directly to `entries[start_idx]`.
     */
    public static class GroupEntry extends KaitaiStruct.ReadWrite {
        public static GroupEntry fromFile(String fileName) throws IOException {
            return new GroupEntry(new ByteBufferKaitaiStream(fileName));
        }
        public GroupEntry() {
            this(null, null, null);
        }

        public GroupEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public GroupEntry(KaitaiStream _io, ResourcePlugin _parent) {
            this(_io, _parent, null);
        }

        public GroupEntry(KaitaiStream _io, ResourcePlugin _parent, ResourcePlugin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.resType = this._io.readU2le();
            this.startId = this._io.readU2le();
            this.span = this._io.readU2le();
            this.startIdx = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.resType);
            this._io.writeU2le(this.startId);
            this._io.writeU2le(this.span);
            this._io.writeU2le(this.startIdx);
        }

        public void _check() {
            _dirty = false;
        }
        private int resType;
        private int startId;
        private int span;
        private int startIdx;
        private ResourcePlugin _root;
        private ResourcePlugin _parent;

        /**
         * Resource type (`6` across all observed stock packages).
         */
        public int resType() { return resType; }
        public void setResType(int _v) { _dirty = true; resType = _v; }

        /**
         * Starting numeric resource ID (e.g. `0x196f`, `0x198c`, `1000`, `1100`).
         */
        public int startId() { return startId; }
        public void setStartId(int _v) { _dirty = true; startId = _v; }

        /**
         * Number of additional sequential IDs beyond `start_id` (`0` for single-entry or alias mapping).
         */
        public int span() { return span; }
        public void setSpan(int _v) { _dirty = true; span = _v; }

        /**
         * Starting index into `entries[]`.
         */
        public int startIdx() { return startIdx; }
        public void setStartIdx(int _v) { _dirty = true; startIdx = _v; }
        public ResourcePlugin _root() { return _root; }
        public void set_root(ResourcePlugin _v) { _dirty = true; _root = _v; }
        public ResourcePlugin _parent() { return _parent; }
        public void set_parent(ResourcePlugin _v) { _dirty = true; _parent = _v; }
    }
    public static class PkgHeader extends KaitaiStruct.ReadWrite {
        public static PkgHeader fromFile(String fileName) throws IOException {
            return new PkgHeader(new ByteBufferKaitaiStream(fileName));
        }
        public PkgHeader() {
            this(null, null, null);
        }

        public PkgHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PkgHeader(KaitaiStream _io, ResourcePlugin _parent) {
            this(_io, _parent, null);
        }

        public PkgHeader(KaitaiStream _io, ResourcePlugin _parent, ResourcePlugin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.magic = this._io.readU2le();
            this.versionMajor = this._io.readU2le();
            this.versionMinor = this._io.readU2le();
            this.numGroups = this._io.readU2le();
            this.groupsOffset = this._io.readU4le();
            this.groupsSize = this._io.readU4le();
            this.offsetsOffset = this._io.readU4le();
            this.numEntries = this._io.readU4le();
            this.dataOffset = this._io.readU4le();
            this.logicalTotalSize = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.magic);
            this._io.writeU2le(this.versionMajor);
            this._io.writeU2le(this.versionMinor);
            this._io.writeU2le(this.numGroups);
            this._io.writeU4le(this.groupsOffset);
            this._io.writeU4le(this.groupsSize);
            this._io.writeU4le(this.offsetsOffset);
            this._io.writeU4le(this.numEntries);
            this._io.writeU4le(this.dataOffset);
            this._io.writeU4le(this.logicalTotalSize);
        }

        public void _check() {
            _dirty = false;
        }
        private int magic;
        private int versionMajor;
        private int versionMinor;
        private int numGroups;
        private long groupsOffset;
        private long groupsSize;
        private long offsetsOffset;
        private long numEntries;
        private long dataOffset;
        private long logicalTotalSize;
        private ResourcePlugin _root;
        private ResourcePlugin _parent;

        /**
         * Fixed package identifier `17` (`0x0011`; checked by `0x105a7b54`).
         */
        public int magic() { return magic; }
        public void setMagic(int _v) { _dirty = true; magic = _v; }

        /**
         * Format major version (`1`; checked by `0x105a7b54`).
         */
        public int versionMajor() { return versionMajor; }
        public void setVersionMajor(int _v) { _dirty = true; versionMajor = _v; }

        /**
         * Format minor version (`1`; checked by `0x105a7b54`).
         */
        public int versionMinor() { return versionMinor; }
        public void setVersionMinor(int _v) { _dirty = true; versionMinor = _v; }

        /**
         * Number of 8-byte `group_entry` descriptors at `groups_offset`.
         */
        public int numGroups() { return numGroups; }
        public void setNumGroups(int _v) { _dirty = true; numGroups = _v; }

        /**
         * Offset of the group table (`0x20`).
         */
        public long groupsOffset() { return groupsOffset; }
        public void setGroupsOffset(long _v) { _dirty = true; groupsOffset = _v; }

        /**
         * Byte size of the group table (`num_groups * 8`).
         */
        public long groupsSize() { return groupsSize; }
        public void setGroupsSize(long _v) { _dirty = true; groupsSize = _v; }

        /**
         * Offset of the `(num_entries + 1)` entry offset table.
         */
        public long offsetsOffset() { return offsetsOffset; }
        public void setOffsetsOffset(long _v) { _dirty = true; offsetsOffset = _v; }

        /**
         * Number of entry slots in the offset table.
         */
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }

        /**
         * Start offset of entry payload data (`== offsets[0]`).
         */
        public long dataOffset() { return dataOffset; }
        public void setDataOffset(long _v) { _dirty = true; dataOffset = _v; }

        /**
         * Total un-deduplicated archive size (`data_offset + sum_over_groups(entry_sizes)`).
         */
        public long logicalTotalSize() { return logicalTotalSize; }
        public void setLogicalTotalSize(long _v) { _dirty = true; logicalTotalSize = _v; }
        public ResourcePlugin _root() { return _root; }
        public void set_root(ResourcePlugin _v) { _dirty = true; _root = _v; }
        public ResourcePlugin _parent() { return _parent; }
        public void set_parent(ResourcePlugin _v) { _dirty = true; _parent = _v; }
    }
    public static class ResourceEntry extends KaitaiStruct.ReadWrite {
        public static ResourceEntry fromFile(String fileName) throws IOException {
            return new ResourceEntry(new ByteBufferKaitaiStream(fileName));
        }
        public ResourceEntry() {
            this(null, null, null);
        }

        public ResourceEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ResourceEntry(KaitaiStream _io, ResourcePlugin _parent) {
            this(_io, _parent, null);
        }

        public ResourceEntry(KaitaiStream _io, ResourcePlugin _parent, ResourcePlugin _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            if (!(isEmpty())) {
                this.payloadOffset = this._io.readU2le();
            }
            if (!(isEmpty())) {
                this.mimeType = new String(KaitaiStream.bytesTerminate(this._io.readBytes(payloadOffset() - 2), (byte) 0, false), StandardCharsets.US_ASCII);
            }
            if (!(isEmpty())) {
                this.body = this._io.readBytesFull();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (!(isEmpty())) {
            }
            if (!(isEmpty())) {
            }
            if (!(isEmpty())) {
            }
            nestedPkg();
            if (this.nestedPkg != null) {
                this.nestedPkg._fetchInstances();
            }
            peekMagic();
            if (this.peekMagic != null) {
            }
            spriteAtlas();
            if (this.spriteAtlas != null) {
                this.spriteAtlas._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteNestedPkg = _enabledNestedPkg;
            _shouldWritePeekMagic = _enabledPeekMagic;
            _shouldWriteSpriteAtlas = _enabledSpriteAtlas;
            if (!(isEmpty())) {
                this._io.writeU2le(this.payloadOffset);
            }
            if (!(isEmpty())) {
                if ((this.mimeType).getBytes(Charset.forName("ASCII")).length > payloadOffset() - 2)
                    throw new ConsistencyError("mime_type", payloadOffset() - 2, (this.mimeType).getBytes(Charset.forName("ASCII")).length);
                if (KaitaiStream.byteArrayIndexOf((this.mimeType).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("mime_type", -1, KaitaiStream.byteArrayIndexOf((this.mimeType).getBytes(Charset.forName("ASCII")), ((byte) 0)));
                this._io.writeBytesLimit((this.mimeType).getBytes(Charset.forName("ASCII")), payloadOffset() - 2, (byte) 0, (byte) 0);
            }
            if (!(isEmpty())) {
                this._io.writeBytes(this.body);
                if (!(this._io.isEof()))
                    throw new ConsistencyError("body", 0, this._io.size() - this._io.pos());
            }
        }

        public void _check() {
            if (_enabledNestedPkg) {
            }
            if (_enabledPeekMagic) {
            }
            if (_enabledSpriteAtlas) {
            }
            _dirty = false;
        }
        private Boolean hasMagic;
        public Boolean hasMagic() {
            if (this.hasMagic != null)
                return this.hasMagic;
            this.hasMagic =  ((!(isEmpty())) && (_io().size() >= ((Number) (payloadOffset())).longValue() + 4)) ;
            return this.hasMagic;
        }
        public void _invalidateHasMagic() { this.hasMagic = null; }
        private Boolean isEmpty;

        /**
         * True when `offsets[i] == offsets[i+1]` (deduplicated/unused slot).
         */
        public Boolean isEmpty() {
            if (this.isEmpty != null)
                return this.isEmpty;
            this.isEmpty = _io().size() == 0;
            return this.isEmpty;
        }
        public void _invalidateIsEmpty() { this.isEmpty = null; }
        private Boolean isIconFont;
        public Boolean isIconFont() {
            if (this.isIconFont != null)
                return this.isIconFont;
            this.isIconFont =  ((hasMagic()) && (peekMagic() == 16795209)) ;
            return this.isIconFont;
        }
        public void _invalidateIsIconFont() { this.isIconFont = null; }
        private Boolean isNestedPkg;
        public Boolean isNestedPkg() {
            if (this.isNestedPkg != null)
                return this.isNestedPkg;
            this.isNestedPkg =  ((hasMagic()) && (peekMagic() == 65553)) ;
            return this.isNestedPkg;
        }
        public void _invalidateIsNestedPkg() { this.isNestedPkg = null; }
        private Boolean isPng;
        public Boolean isPng() {
            if (this.isPng != null)
                return this.isPng;
            this.isPng =  ((hasMagic()) && (peekMagic() == 1196314761)) ;
            return this.isPng;
        }
        public void _invalidateIsPng() { this.isPng = null; }
        private Boolean isSpriteAtlas;
        public Boolean isSpriteAtlas() {
            if (this.isSpriteAtlas != null)
                return this.isSpriteAtlas;
            this.isSpriteAtlas =  ((hasMagic()) && (peekMagic() == 231)) ;
            return this.isSpriteAtlas;
        }
        public void _invalidateIsSpriteAtlas() { this.isSpriteAtlas = null; }
        private ResourcePlugin nestedPkg;
        private boolean _shouldWriteNestedPkg = false;
        private boolean _enabledNestedPkg = true;
        public ResourcePlugin nestedPkg() {
            if (_shouldWriteNestedPkg)
                _writeNestedPkg();
            if (this.nestedPkg != null)
                return this.nestedPkg;
            if (!_enabledNestedPkg)
                return null;
            if (isNestedPkg()) {
                long _pos = this._io.pos();
                this._io.seek(payloadOffset());
                this._raw_nestedPkg = this._io.readBytesFull();
                KaitaiStream _io__raw_nestedPkg = new ByteBufferKaitaiStream(this._raw_nestedPkg);
                this.nestedPkg = new ResourcePlugin(_io__raw_nestedPkg, this, _root);
                this.nestedPkg._read();
                this._io.seek(_pos);
            }
            return this.nestedPkg;
        }
        public void setNestedPkg(ResourcePlugin _v) { _dirty = true; nestedPkg = _v; }
        public void setNestedPkg_Enabled(boolean _v) { _dirty = true; _enabledNestedPkg = _v; }

        private void _writeNestedPkg() {
            _shouldWriteNestedPkg = false;
            if (isNestedPkg()) {
                long _pos = this._io.pos();
                this._io.seek(payloadOffset());
                if (!Objects.equals(this.nestedPkg._root(), _root()))
                    throw new ConsistencyError("nested_pkg", _root(), this.nestedPkg._root());
                if (!Objects.equals(this.nestedPkg._parent(), this))
                    throw new ConsistencyError("nested_pkg", this, this.nestedPkg._parent());
                final KaitaiStream _io__raw_nestedPkg = new ByteBufferKaitaiStream(this._io.size() - this._io.pos());
                this._io.addChildStream(_io__raw_nestedPkg);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (this._io.size() - this._io.pos()));
                    final ResourceEntry _this = this;
                    _io__raw_nestedPkg.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_nestedPkg = _io__raw_nestedPkg.toByteArray();
                            parent.writeBytes(_this._raw_nestedPkg);
                            if (!(parent.isEof()))
                                throw new ConsistencyError("raw(nested_pkg)", 0, parent.size() - parent.pos());
                        }
                    });
                }
                this.nestedPkg._write_Seq(_io__raw_nestedPkg);
                this._io.seek(_pos);
            }
        }
        private Long peekMagic;
        private boolean _shouldWritePeekMagic = false;
        private boolean _enabledPeekMagic = true;
        public Long peekMagic() {
            if (_shouldWritePeekMagic)
                _writePeekMagic();
            if (this.peekMagic != null)
                return this.peekMagic;
            if (!_enabledPeekMagic)
                return null;
            if (hasMagic()) {
                long _pos = this._io.pos();
                this._io.seek(payloadOffset());
                this.peekMagic = this._io.readU4le();
                this._io.seek(_pos);
            }
            return this.peekMagic;
        }
        public void setPeekMagic(Long _v) { _dirty = true; peekMagic = _v; }
        public void setPeekMagic_Enabled(boolean _v) { _dirty = true; _enabledPeekMagic = _v; }

        private void _writePeekMagic() {
            _shouldWritePeekMagic = false;
            if (hasMagic()) {
                long _pos = this._io.pos();
                this._io.seek(payloadOffset());
                this._io.writeU4le(this.peekMagic);
                this._io.seek(_pos);
            }
        }
        private PoiSpriteAtlas spriteAtlas;
        private boolean _shouldWriteSpriteAtlas = false;
        private boolean _enabledSpriteAtlas = true;
        public PoiSpriteAtlas spriteAtlas() {
            if (_shouldWriteSpriteAtlas)
                _writeSpriteAtlas();
            if (this.spriteAtlas != null)
                return this.spriteAtlas;
            if (!_enabledSpriteAtlas)
                return null;
            if (isSpriteAtlas()) {
                long _pos = this._io.pos();
                this._io.seek(payloadOffset());
                this._raw_spriteAtlas = this._io.readBytesFull();
                KaitaiStream _io__raw_spriteAtlas = new ByteBufferKaitaiStream(this._raw_spriteAtlas);
                this.spriteAtlas = new PoiSpriteAtlas(_io__raw_spriteAtlas);
                this.spriteAtlas._read();
                this._io.seek(_pos);
            }
            return this.spriteAtlas;
        }
        public void setSpriteAtlas(PoiSpriteAtlas _v) { _dirty = true; spriteAtlas = _v; }
        public void setSpriteAtlas_Enabled(boolean _v) { _dirty = true; _enabledSpriteAtlas = _v; }

        private void _writeSpriteAtlas() {
            _shouldWriteSpriteAtlas = false;
            if (isSpriteAtlas()) {
                long _pos = this._io.pos();
                this._io.seek(payloadOffset());
                final KaitaiStream _io__raw_spriteAtlas = new ByteBufferKaitaiStream(this._io.size() - this._io.pos());
                this._io.addChildStream(_io__raw_spriteAtlas);
                {
                    long _pos2 = this._io.pos();
                    this._io.seek(this._io.pos() + (this._io.size() - this._io.pos()));
                    final ResourceEntry _this = this;
                    _io__raw_spriteAtlas.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_spriteAtlas = _io__raw_spriteAtlas.toByteArray();
                            parent.writeBytes(_this._raw_spriteAtlas);
                            if (!(parent.isEof()))
                                throw new ConsistencyError("raw(sprite_atlas)", 0, parent.size() - parent.pos());
                        }
                    });
                }
                this.spriteAtlas._write_Seq(_io__raw_spriteAtlas);
                this._io.seek(_pos);
            }
        }
        private Integer payloadOffset;
        private String mimeType;
        private byte[] body;
        private ResourcePlugin _root;
        private ResourcePlugin _parent;
        private byte[] _raw_nestedPkg;
        private byte[] _raw_spriteAtlas;

        /**
         * Byte offset from start of entry to payload body (4-byte aligned; e.g. `12` or `28`).
         */
        public Integer payloadOffset() { return payloadOffset; }
        public void setPayloadOffset(Integer _v) { _dirty = true; payloadOffset = _v; }

        /**
         * NUL-terminated and NUL-padded MIME type (`"image/png"` or `"application/octet-stream"`).
         */
        public String mimeType() { return mimeType; }
        public void setMimeType(String _v) { _dirty = true; mimeType = _v; }

        /**
         * Raw entry payload bytes.
         */
        public byte[] body() { return body; }
        public void setBody(byte[] _v) { _dirty = true; body = _v; }
        public ResourcePlugin _root() { return _root; }
        public void set_root(ResourcePlugin _v) { _dirty = true; _root = _v; }
        public ResourcePlugin _parent() { return _parent; }
        public void set_parent(ResourcePlugin _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_nestedPkg() { return _raw_nestedPkg; }
        public void set_raw_NestedPkg(byte[] _v) { _dirty = true; _raw_nestedPkg = _v; }
        public byte[] _raw_spriteAtlas() { return _raw_spriteAtlas; }
        public void set_raw_SpriteAtlas(byte[] _v) { _dirty = true; _raw_spriteAtlas = _v; }
    }
    private PkgHeader header;
    private List<GroupEntry> groups;
    private List<Long> offsets;
    private List<ResourceEntry> entries;
    private ResourcePlugin _root;
    private KaitaiStruct.ReadWrite _parent;
    private List<byte[]> _raw_entries;
    public PkgHeader header() { return header; }
    public void setHeader(PkgHeader _v) { _dirty = true; header = _v; }
    public List<GroupEntry> groups() { return groups; }
    public void setGroups(List<GroupEntry> _v) { _dirty = true; groups = _v; }
    public List<Long> offsets() { return offsets; }
    public void setOffsets(List<Long> _v) { _dirty = true; offsets = _v; }
    public List<ResourceEntry> entries() { return entries; }
    public void setEntries(List<ResourceEntry> _v) { _dirty = true; entries = _v; }
    public ResourcePlugin _root() { return _root; }
    public void set_root(ResourcePlugin _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public List<byte[]> _raw_entries() { return _raw_entries; }
    public void set_raw_Entries(List<byte[]> _v) { _dirty = true; _raw_entries = _v; }
}
