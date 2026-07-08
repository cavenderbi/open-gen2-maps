// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.ArrayList;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;
import java.util.List;


/**
 * Sprite atlas metadata format (`0x000000e7`) used by Ford SYNC 2 (Wolverine)
 * for POI icon sheets (`combined_poi_icons.png` / `combined_poi_icon_*.png`).
 * 
 * Verified against `NavMapPluginMyGlobal.dll` (`0x101813dc` 0xe7 parser,
 * `0x10181dc8` 0xec PNG trailer loader, `0x10182200` resource_plugin loader,
 * `0x10157a7c` IEEE CRC-32), `NavMapPluginMyEarly.dll` (`0x10245210` 0xe7
 * parser, `0x10246120` resource_plugin loader), `A12` & `K8`
 * `Data/Images/combined_poi_icons.png`, `MyGlobal/ogl_map_engine_resources/
 * combined_poi_icon_eu.png`, and all `0xe7` entries inside `MyGlobal` and
 * `MyEarly` `resource_plugin.bin`.
 * 
 * Two packaging variants share the exact same `atlas_metadata` body:
 * 1. Standalone `0xe7` metadata blobs inside `resource_plugin.bin` (magic
 *    `0x000000e7` at offset 0).
 * 2. PNG-wrapped sprite atlases (`\x89PNG\r\n\x1a\n...IEND` + zero-byte
 *    padding + `atlas_metadata` + duplicate 236-byte `0xec` `eof_anchor`
 *    header at `EOF - 0xec`). The native loader reads `total_size` at
 *    `EOF - 8` (`eof_anchor + 0xe4`) and seeks to `EOF - 0xec - total_size`.
 */
public class PoiSpriteAtlas extends KaitaiStruct.ReadWrite {
    public static PoiSpriteAtlas fromFile(String fileName) throws IOException {
        return new PoiSpriteAtlas(new ByteBufferKaitaiStream(fileName));
    }
    public PoiSpriteAtlas() {
        this(null, null, null);
    }

    public PoiSpriteAtlas(KaitaiStream _io) {
        this(_io, null, null);
    }

    public PoiSpriteAtlas(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public PoiSpriteAtlas(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpriteAtlas _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.magicPeek = this._io.readU4le();
        if (isPng()) {
            this.pngMagicRest = this._io.readBytes(4);
            if (!(Arrays.equals(this.pngMagicRest, new byte[] { 13, 10, 26, 10 }))) {
                throw new KaitaiStream.ValidationNotEqualError(new byte[] { 13, 10, 26, 10 }, this.pngMagicRest, this._io, "/seq/1");
            }
        }
        if (isPng()) {
            this.pngChunks = new ArrayList<PngChunk>();
            {
                PngChunk _it;
                int i = 0;
                do {
                    PngChunk _t_pngChunks = new PngChunk(this._io, this, _root);
                    try {
                        _t_pngChunks._read();
                    } finally {
                        _it = _t_pngChunks;
                        this.pngChunks.add(_it);
                    }
                    i++;
                } while (!(_it.chunkType().equals("IEND")));
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        if (isPng()) {
        }
        if (isPng()) {
            for (int i = 0; i < this.pngChunks.size(); i++) {
                this.pngChunks.get(((Number) (i)).intValue())._fetchInstances();
            }
        }
        atlasFromPng();
        if (this.atlasFromPng != null) {
            this.atlasFromPng._fetchInstances();
        }
        atlasRaw();
        if (this.atlasRaw != null) {
            this.atlasRaw._fetchInstances();
        }
        eofAnchor();
        if (this.eofAnchor != null) {
            this.eofAnchor._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteAtlasFromPng = _enabledAtlasFromPng;
        _shouldWriteAtlasRaw = _enabledAtlasRaw;
        _shouldWriteEofAnchor = _enabledEofAnchor;
        this._io.writeU4le(this.magicPeek);
        if (isPng()) {
            this._io.writeBytes(this.pngMagicRest);
        }
        if (isPng()) {
            for (int i = 0; i < this.pngChunks.size(); i++) {
                this.pngChunks.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
    }

    public void _check() {
        if (isPng()) {
            if (this.pngMagicRest.length != 4)
                throw new ConsistencyError("png_magic_rest", 4, this.pngMagicRest.length);
            if (!(Arrays.equals(this.pngMagicRest, new byte[] { 13, 10, 26, 10 }))) {
                throw new KaitaiStream.ValidationNotEqualError(new byte[] { 13, 10, 26, 10 }, this.pngMagicRest, null, "/seq/1");
            }
        }
        if (isPng()) {
            if (this.pngChunks.size() == 0)
                throw new ConsistencyError("png_chunks", 0, this.pngChunks.size());
            for (int i = 0; i < this.pngChunks.size(); i++) {
                if (!Objects.equals(this.pngChunks.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("png_chunks", _root(), this.pngChunks.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.pngChunks.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("png_chunks", this, this.pngChunks.get(((Number) (i)).intValue())._parent());
                {
                    PngChunk _it = this.pngChunks.get(((Number) (i)).intValue());
                    if (_it.chunkType().equals("IEND") != (i == this.pngChunks.size() - 1))
                        throw new ConsistencyError("png_chunks", i == this.pngChunks.size() - 1, _it.chunkType().equals("IEND"));
                }
            }
        }
        if (_enabledAtlasFromPng) {
            if (isPng()) {
                if (!Objects.equals(this.atlasFromPng._root(), _root()))
                    throw new ConsistencyError("atlas_from_png", _root(), this.atlasFromPng._root());
                if (!Objects.equals(this.atlasFromPng._parent(), this))
                    throw new ConsistencyError("atlas_from_png", this, this.atlasFromPng._parent());
            }
        }
        if (_enabledAtlasRaw) {
            if (isRawAtlas()) {
                if (!Objects.equals(this.atlasRaw._root(), _root()))
                    throw new ConsistencyError("atlas_raw", _root(), this.atlasRaw._root());
                if (!Objects.equals(this.atlasRaw._parent(), this))
                    throw new ConsistencyError("atlas_raw", this, this.atlasRaw._parent());
            }
        }
        if (_enabledEofAnchor) {
            if (isPng()) {
                if (!Objects.equals(this.eofAnchor._root(), _root()))
                    throw new ConsistencyError("eof_anchor", _root(), this.eofAnchor._root());
                if (!Objects.equals(this.eofAnchor._parent(), this))
                    throw new ConsistencyError("eof_anchor", this, this.eofAnchor._parent());
            }
        }
        _dirty = false;
    }

    /**
     * 236-byte (`0xec`) `0xe7` sprite-atlas header (`NavMapPluginMyGlobal.dll!0x101813dc`).
     * `crc32` at `+0xd8` is the IEEE CRC-32 (`0x10157a7c`) over the entire
     * `total_size`-byte `atlas_metadata` block with bytes `[0xd8, 0xdc)` zeroed.
     */
    public static class AtlasHeader extends KaitaiStruct.ReadWrite {
        public static AtlasHeader fromFile(String fileName) throws IOException {
            return new AtlasHeader(new ByteBufferKaitaiStream(fileName));
        }
        public AtlasHeader() {
            this(null, null, null);
        }

        public AtlasHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AtlasHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public AtlasHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpriteAtlas _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.magic = this._io.readU4le();
            this.version = this._io.readU4le();
            this.regionId = this._io.readU4le();
            this.reserved = this._io.readU4le();
            this.timestampFiletime = this._io.readU8le();
            this.description = new String(KaitaiStream.bytesTerminate(this._io.readBytes(64), (byte) 0, false), StandardCharsets.US_ASCII);
            this.datasetTag = new String(KaitaiStream.bytesTerminate(this._io.readBytes(64), (byte) 0, false), StandardCharsets.US_ASCII);
            this.author = new String(KaitaiStream.bytesTerminate(this._io.readBytes(64), (byte) 0, false), StandardCharsets.US_ASCII);
            this.crc32 = this._io.readU4le();
            this.atlasWidth = this._io.readU4le();
            this.atlasHeight = this._io.readU4le();
            this.totalSize = this._io.readU4le();
            this.numSections = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.magic);
            this._io.writeU4le(this.version);
            this._io.writeU4le(this.regionId);
            this._io.writeU4le(this.reserved);
            this._io.writeU8le(this.timestampFiletime);
            this._io.writeBytesLimit((this.description).getBytes(Charset.forName("ASCII")), 64, (byte) 0, (byte) 0);
            this._io.writeBytesLimit((this.datasetTag).getBytes(Charset.forName("ASCII")), 64, (byte) 0, (byte) 0);
            this._io.writeBytesLimit((this.author).getBytes(Charset.forName("ASCII")), 64, (byte) 0, (byte) 0);
            this._io.writeU4le(this.crc32);
            this._io.writeU4le(this.atlasWidth);
            this._io.writeU4le(this.atlasHeight);
            this._io.writeU4le(this.totalSize);
            this._io.writeU4le(this.numSections);
        }

        public void _check() {
            if ((this.description).getBytes(Charset.forName("ASCII")).length > 64)
                throw new ConsistencyError("description", 64, (this.description).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.description).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("description", -1, KaitaiStream.byteArrayIndexOf((this.description).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if ((this.datasetTag).getBytes(Charset.forName("ASCII")).length > 64)
                throw new ConsistencyError("dataset_tag", 64, (this.datasetTag).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.datasetTag).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("dataset_tag", -1, KaitaiStream.byteArrayIndexOf((this.datasetTag).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if ((this.author).getBytes(Charset.forName("ASCII")).length > 64)
                throw new ConsistencyError("author", 64, (this.author).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.author).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("author", -1, KaitaiStream.byteArrayIndexOf((this.author).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private long magic;
        private long version;
        private long regionId;
        private long reserved;
        private long timestampFiletime;
        private String description;
        private String datasetTag;
        private String author;
        private long crc32;
        private long atlasWidth;
        private long atlasHeight;
        private long totalSize;
        private long numSections;
        private PoiSpriteAtlas _root;
        private KaitaiStruct.ReadWrite _parent;

        /**
         * Fixed magic `0x000000e7` (231).
         */
        public long magic() { return magic; }
        public void setMagic(long _v) { _dirty = true; magic = _v; }

        /**
         * Format version (must be `1`).
         */
        public long version() { return version; }
        public void setVersion(long _v) { _dirty = true; version = _v; }

        /**
         * Region selector (`0`=NA, `1`=EU, `2`=SA, `3`=GCC, `4`=CN, `7`=ANZ).
         */
        public long regionId() { return regionId; }
        public void setRegionId(long _v) { _dirty = true; regionId = _v; }

        /**
         * Reserved (`0` across all observed stock atlases).
         */
        public long reserved() { return reserved; }
        public void setReserved(long _v) { _dirty = true; reserved = _v; }

        /**
         * Build timestamp as 64-bit Windows FILETIME (100ns ticks since 1601-01-01).
         */
        public long timestampFiletime() { return timestampFiletime; }
        public void setTimestampFiletime(long _v) { _dirty = true; timestampFiletime = _v; }

        /**
         * NUL-padded description or filename (e.g. `'POI icon for Wolverine'`, `'combined_poi_icons.png'`).
         */
        public String description() { return description; }
        public void setDescription(String _v) { _dirty = true; description = _v; }

        /**
         * NUL-padded map/build tag (e.g. `'NT13Q1(20130903)'`, `'16Q1-1.1.3-20160512_data'`).
         */
        public String datasetTag() { return datasetTag; }
        public void setDatasetTag(String _v) { _dirty = true; datasetTag = _v; }

        /**
         * NUL-padded author/builder string (e.g. `'Telenav'`, `'RobertsjChen'`, `'Xfzhang'`, `'shboli'`).
         */
        public String author() { return author; }
        public void setAuthor(String _v) { _dirty = true; author = _v; }

        /**
         * IEEE CRC-32 over `[0, total_size)` with `[0xd8, 0xdc)` zeroed.
         */
        public long crc32() { return crc32; }
        public void setCrc32(long _v) { _dirty = true; crc32 = _v; }

        /**
         * Texture sheet width in pixels (`> 4`, matches PNG IHDR width).
         */
        public long atlasWidth() { return atlasWidth; }
        public void setAtlasWidth(long _v) { _dirty = true; atlasWidth = _v; }

        /**
         * Texture sheet height in pixels (`> 4`, matches PNG IHDR height).
         */
        public long atlasHeight() { return atlasHeight; }
        public void setAtlasHeight(long _v) { _dirty = true; atlasHeight = _v; }

        /**
         * Total byte length of the `atlas_metadata` block (`> 0xec`, capped at `0x96000`).
         */
        public long totalSize() { return totalSize; }
        public void setTotalSize(long _v) { _dirty = true; totalSize = _v; }

        /**
         * Number of 12-byte section descriptors following the header (`1 <= num_sections <= 256`; stock `2`).
         */
        public long numSections() { return numSections; }
        public void setNumSections(long _v) { _dirty = true; numSections = _v; }
        public PoiSpriteAtlas _root() { return _root; }
        public void set_root(PoiSpriteAtlas _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Complete `0xe7` sprite-atlas metadata block (`total_size` bytes).
     */
    public static class AtlasMetadata extends KaitaiStruct.ReadWrite {
        public static AtlasMetadata fromFile(String fileName) throws IOException {
            return new AtlasMetadata(new ByteBufferKaitaiStream(fileName));
        }
        public AtlasMetadata() {
            this(null, null, null);
        }

        public AtlasMetadata(KaitaiStream _io) {
            this(_io, null, null);
        }

        public AtlasMetadata(KaitaiStream _io, PoiSpriteAtlas _parent) {
            this(_io, _parent, null);
        }

        public AtlasMetadata(KaitaiStream _io, PoiSpriteAtlas _parent, PoiSpriteAtlas _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.header = new AtlasHeader(this._io, this, _root);
            this.header._read();
            this.sections = new ArrayList<SectionDescriptor>();
            for (int i = 0; i < header().numSections(); i++) {
                SectionDescriptor _t_sections = new SectionDescriptor(this._io, this, _root);
                try {
                    _t_sections._read();
                } finally {
                    this.sections.add(_t_sections);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.header._fetchInstances();
            for (int i = 0; i < this.sections.size(); i++) {
                this.sections.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this.header._write_Seq(this._io);
            for (int i = 0; i < this.sections.size(); i++) {
                this.sections.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (!Objects.equals(this.header._root(), _root()))
                throw new ConsistencyError("header", _root(), this.header._root());
            if (!Objects.equals(this.header._parent(), this))
                throw new ConsistencyError("header", this, this.header._parent());
            if (this.sections.size() != header().numSections())
                throw new ConsistencyError("sections", header().numSections(), this.sections.size());
            for (int i = 0; i < this.sections.size(); i++) {
                if (!Objects.equals(this.sections.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("sections", _root(), this.sections.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.sections.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("sections", this, this.sections.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private AtlasHeader header;
        private List<SectionDescriptor> sections;
        private PoiSpriteAtlas _root;
        private PoiSpriteAtlas _parent;
        public AtlasHeader header() { return header; }
        public void setHeader(AtlasHeader _v) { _dirty = true; header = _v; }
        public List<SectionDescriptor> sections() { return sections; }
        public void setSections(List<SectionDescriptor> _v) { _dirty = true; sections = _v; }
        public PoiSpriteAtlas _root() { return _root; }
        public void set_root(PoiSpriteAtlas _v) { _dirty = true; _root = _v; }
        public PoiSpriteAtlas _parent() { return _parent; }
        public void set_parent(PoiSpriteAtlas _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Standard big-endian PNG chunk (`[u4be len][4B type][data][u4be crc32]`).
     */
    public static class PngChunk extends KaitaiStruct.ReadWrite {
        public static PngChunk fromFile(String fileName) throws IOException {
            return new PngChunk(new ByteBufferKaitaiStream(fileName));
        }
        public PngChunk() {
            this(null, null, null);
        }

        public PngChunk(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PngChunk(KaitaiStream _io, PoiSpriteAtlas _parent) {
            this(_io, _parent, null);
        }

        public PngChunk(KaitaiStream _io, PoiSpriteAtlas _parent, PoiSpriteAtlas _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.lenData = this._io.readU4be();
            this.chunkType = new String(this._io.readBytes(4), StandardCharsets.US_ASCII);
            this.data = this._io.readBytes(lenData());
            this.crc32 = this._io.readU4be();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4be(this.lenData);
            this._io.writeBytes((this.chunkType).getBytes(Charset.forName("ASCII")));
            this._io.writeBytes(this.data);
            this._io.writeU4be(this.crc32);
        }

        public void _check() {
            if ((this.chunkType).getBytes(Charset.forName("ASCII")).length != 4)
                throw new ConsistencyError("chunk_type", 4, (this.chunkType).getBytes(Charset.forName("ASCII")).length);
            if (this.data.length != lenData())
                throw new ConsistencyError("data", lenData(), this.data.length);
            _dirty = false;
        }
        private long lenData;
        private String chunkType;
        private byte[] data;
        private long crc32;
        private PoiSpriteAtlas _root;
        private PoiSpriteAtlas _parent;
        public long lenData() { return lenData; }
        public void setLenData(long _v) { _dirty = true; lenData = _v; }
        public String chunkType() { return chunkType; }
        public void setChunkType(String _v) { _dirty = true; chunkType = _v; }
        public byte[] data() { return data; }
        public void setData(byte[] _v) { _dirty = true; data = _v; }
        public long crc32() { return crc32; }
        public void setCrc32(long _v) { _dirty = true; crc32 = _v; }
        public PoiSpriteAtlas _root() { return _root; }
        public void set_root(PoiSpriteAtlas _v) { _dirty = true; _root = _v; }
        public PoiSpriteAtlas _parent() { return _parent; }
        public void set_parent(PoiSpriteAtlas _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 12-byte section descriptor (`type` `0` = primary/category icons, `1` = secondary/brand icons).
     */
    public static class SectionDescriptor extends KaitaiStruct.ReadWrite {
        public static SectionDescriptor fromFile(String fileName) throws IOException {
            return new SectionDescriptor(new ByteBufferKaitaiStream(fileName));
        }
        public SectionDescriptor() {
            this(null, null, null);
        }

        public SectionDescriptor(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SectionDescriptor(KaitaiStream _io, PoiSpriteAtlas.AtlasMetadata _parent) {
            this(_io, _parent, null);
        }

        public SectionDescriptor(KaitaiStream _io, PoiSpriteAtlas.AtlasMetadata _parent, PoiSpriteAtlas _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.sectionType = this._io.readU4le();
            this.count = this._io.readU4le();
            this.offset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            records();
            if (this.records != null) {
                this.records._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRecords = _enabledRecords;
            this._io.writeU4le(this.sectionType);
            this._io.writeU4le(this.count);
            this._io.writeU4le(this.offset);
        }

        public void _check() {
            if (_enabledRecords) {
                if (!Objects.equals(this.records._root(), _root()))
                    throw new ConsistencyError("records", _root(), this.records._root());
                if (!Objects.equals(this.records._parent(), this))
                    throw new ConsistencyError("records", this, this.records._parent());
                if (this.records.numItems() != ((Number) (count())).intValue())
                    throw new ConsistencyError("records", ((Number) (count())).intValue(), this.records.numItems());
                if (this.records.atlasHeight() != ((Number) (_parent().header().atlasHeight())).intValue())
                    throw new ConsistencyError("records", ((Number) (_parent().header().atlasHeight())).intValue(), this.records.atlasHeight());
            }
            _dirty = false;
        }
        private SpriteTable records;
        private boolean _shouldWriteRecords = false;
        private boolean _enabledRecords = true;
        public SpriteTable records() {
            if (_shouldWriteRecords)
                _writeRecords();
            if (this.records != null)
                return this.records;
            if (!_enabledRecords)
                return null;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(offset());
            this.records = new SpriteTable(io, this, _root, ((Number) (count())).intValue(), ((Number) (_parent().header().atlasHeight())).intValue());
            this.records._read();
            io.seek(_pos);
            return this.records;
        }
        public void setRecords(SpriteTable _v) { _dirty = true; records = _v; }
        public void setRecords_Enabled(boolean _v) { _dirty = true; _enabledRecords = _v; }

        private void _writeRecords() {
            _shouldWriteRecords = false;
            KaitaiStream io = _parent()._io();
            long _pos = io.pos();
            io.seek(offset());
            this.records._write_Seq(io);
            io.seek(_pos);
        }
        private long sectionType;
        private long count;
        private long offset;
        private PoiSpriteAtlas _root;
        private PoiSpriteAtlas.AtlasMetadata _parent;

        /**
         * Section type (`0` or `1`).
         */
        public long sectionType() { return sectionType; }
        public void setSectionType(long _v) { _dirty = true; sectionType = _v; }

        /**
         * Number of 10-byte `sprite_record` entries in this section.
         */
        public long count() { return count; }
        public void setCount(long _v) { _dirty = true; count = _v; }

        /**
         * Byte offset of the `sprite_record` array from the start of `atlas_metadata`.
         */
        public long offset() { return offset; }
        public void setOffset(long _v) { _dirty = true; offset = _v; }
        public PoiSpriteAtlas _root() { return _root; }
        public void set_root(PoiSpriteAtlas _v) { _dirty = true; _root = _v; }
        public PoiSpriteAtlas.AtlasMetadata _parent() { return _parent; }
        public void set_parent(PoiSpriteAtlas.AtlasMetadata _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 10-byte sprite bounding box inside the atlas (`NavMapPluginMyGlobal.dll!0x101817c0`).
     */
    public static class SpriteRecord extends KaitaiStruct.ReadWrite {
        public SpriteRecord(int atlasHeight) {
            this(null, null, null, atlasHeight);
        }

        public SpriteRecord(KaitaiStream _io, int atlasHeight) {
            this(_io, null, null, atlasHeight);
        }

        public SpriteRecord(KaitaiStream _io, PoiSpriteAtlas.SpriteTable _parent, int atlasHeight) {
            this(_io, _parent, null, atlasHeight);
        }

        public SpriteRecord(KaitaiStream _io, PoiSpriteAtlas.SpriteTable _parent, PoiSpriteAtlas _root, int atlasHeight) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.atlasHeight = atlasHeight;
        }
        public void _read() {
            this.iconId = this._io.readU2le();
            this.x = this._io.readS2le();
            this.y = this._io.readS2le();
            this.width = this._io.readU2le();
            this.height = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.iconId);
            this._io.writeS2le(this.x);
            this._io.writeS2le(this.y);
            this._io.writeU2le(this.width);
            this._io.writeU2le(this.height);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer yGl;

        /**
         * Bottom-left OpenGL Y coordinate computed by the native loader (`atlas_height - height - y`).
         */
        public Integer yGl() {
            if (this.yGl != null)
                return this.yGl;
            this.yGl = ((Number) ((atlasHeight() - ((Number) (height())).intValue()) - ((Number) (y())).intValue())).intValue();
            return this.yGl;
        }
        public void _invalidateYGl() { this.yGl = null; }
        private int iconId;
        private short x;
        private short y;
        private int width;
        private int height;
        private int atlasHeight;
        private PoiSpriteAtlas _root;
        private PoiSpriteAtlas.SpriteTable _parent;
        public int iconId() { return iconId; }
        public void setIconId(int _v) { _dirty = true; iconId = _v; }
        public short x() { return x; }
        public void setX(short _v) { _dirty = true; x = _v; }
        public short y() { return y; }
        public void setY(short _v) { _dirty = true; y = _v; }
        public int width() { return width; }
        public void setWidth(int _v) { _dirty = true; width = _v; }
        public int height() { return height; }
        public void setHeight(int _v) { _dirty = true; height = _v; }
        public int atlasHeight() { return atlasHeight; }
        public void setAtlasHeight(int _v) { _dirty = true; atlasHeight = _v; }
        public PoiSpriteAtlas _root() { return _root; }
        public void set_root(PoiSpriteAtlas _v) { _dirty = true; _root = _v; }
        public PoiSpriteAtlas.SpriteTable _parent() { return _parent; }
        public void set_parent(PoiSpriteAtlas.SpriteTable _v) { _dirty = true; _parent = _v; }
    }
    public static class SpriteTable extends KaitaiStruct.ReadWrite {
        public SpriteTable(int numItems, int atlasHeight) {
            this(null, null, null, numItems, atlasHeight);
        }

        public SpriteTable(KaitaiStream _io, int numItems, int atlasHeight) {
            this(_io, null, null, numItems, atlasHeight);
        }

        public SpriteTable(KaitaiStream _io, PoiSpriteAtlas.SectionDescriptor _parent, int numItems, int atlasHeight) {
            this(_io, _parent, null, numItems, atlasHeight);
        }

        public SpriteTable(KaitaiStream _io, PoiSpriteAtlas.SectionDescriptor _parent, PoiSpriteAtlas _root, int numItems, int atlasHeight) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numItems = numItems;
            this.atlasHeight = atlasHeight;
        }
        public void _read() {
            this.items = new ArrayList<SpriteRecord>();
            for (int i = 0; i < numItems(); i++) {
                SpriteRecord _t_items = new SpriteRecord(this._io, this, _root, atlasHeight());
                try {
                    _t_items._read();
                } finally {
                    this.items.add(_t_items);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.items.size(); i++) {
                this.items.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.items.size(); i++) {
                this.items.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.items.size() != numItems())
                throw new ConsistencyError("items", numItems(), this.items.size());
            for (int i = 0; i < this.items.size(); i++) {
                if (!Objects.equals(this.items.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("items", _root(), this.items.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.items.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("items", this, this.items.get(((Number) (i)).intValue())._parent());
                if (this.items.get(((Number) (i)).intValue()).atlasHeight() != atlasHeight())
                    throw new ConsistencyError("items", atlasHeight(), this.items.get(((Number) (i)).intValue()).atlasHeight());
            }
            _dirty = false;
        }
        private List<SpriteRecord> items;
        private int numItems;
        private int atlasHeight;
        private PoiSpriteAtlas _root;
        private PoiSpriteAtlas.SectionDescriptor _parent;
        public List<SpriteRecord> items() { return items; }
        public void setItems(List<SpriteRecord> _v) { _dirty = true; items = _v; }
        public int numItems() { return numItems; }
        public void setNumItems(int _v) { _dirty = true; numItems = _v; }
        public int atlasHeight() { return atlasHeight; }
        public void setAtlasHeight(int _v) { _dirty = true; atlasHeight = _v; }
        public PoiSpriteAtlas _root() { return _root; }
        public void set_root(PoiSpriteAtlas _v) { _dirty = true; _root = _v; }
        public PoiSpriteAtlas.SectionDescriptor _parent() { return _parent; }
        public void set_parent(PoiSpriteAtlas.SectionDescriptor _v) { _dirty = true; _parent = _v; }
    }
    private AtlasMetadata atlas;

    /**
     * Parsed `0xe7` sprite-atlas metadata block regardless of packaging variant.
     */
    public AtlasMetadata atlas() {
        if (this.atlas != null)
            return this.atlas;
        this.atlas = (isPng() ? atlasFromPng() : atlasRaw());
        return this.atlas;
    }
    public void _invalidateAtlas() { this.atlas = null; }
    private AtlasMetadata atlasFromPng;
    private boolean _shouldWriteAtlasFromPng = false;
    private boolean _enabledAtlasFromPng = true;
    public AtlasMetadata atlasFromPng() {
        if (_shouldWriteAtlasFromPng)
            _writeAtlasFromPng();
        if (this.atlasFromPng != null)
            return this.atlasFromPng;
        if (!_enabledAtlasFromPng)
            return null;
        if (isPng()) {
            long _pos = this._io.pos();
            this._io.seek((_io().size() - 236) - ((Number) (eofAnchor().totalSize())).longValue());
            this._raw_atlasFromPng = this._io.readBytes(eofAnchor().totalSize());
            KaitaiStream _io__raw_atlasFromPng = new ByteBufferKaitaiStream(this._raw_atlasFromPng);
            this.atlasFromPng = new AtlasMetadata(_io__raw_atlasFromPng, this, _root);
            this.atlasFromPng._read();
            this._io.seek(_pos);
        }
        return this.atlasFromPng;
    }
    public void setAtlasFromPng(AtlasMetadata _v) { _dirty = true; atlasFromPng = _v; }
    public void setAtlasFromPng_Enabled(boolean _v) { _dirty = true; _enabledAtlasFromPng = _v; }

    private void _writeAtlasFromPng() {
        _shouldWriteAtlasFromPng = false;
        if (isPng()) {
            long _pos = this._io.pos();
            this._io.seek((_io().size() - 236) - ((Number) (eofAnchor().totalSize())).longValue());
            final KaitaiStream _io__raw_atlasFromPng = new ByteBufferKaitaiStream(eofAnchor().totalSize());
            this._io.addChildStream(_io__raw_atlasFromPng);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (eofAnchor().totalSize()));
                final PoiSpriteAtlas _this = this;
                _io__raw_atlasFromPng.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_atlasFromPng = _io__raw_atlasFromPng.toByteArray();
                        if (_this._raw_atlasFromPng.length != eofAnchor().totalSize())
                            throw new ConsistencyError("raw(atlas_from_png)", eofAnchor().totalSize(), _this._raw_atlasFromPng.length);
                        parent.writeBytes(_this._raw_atlasFromPng);
                    }
                });
            }
            this.atlasFromPng._write_Seq(_io__raw_atlasFromPng);
            this._io.seek(_pos);
        }
    }
    private AtlasMetadata atlasRaw;
    private boolean _shouldWriteAtlasRaw = false;
    private boolean _enabledAtlasRaw = true;
    public AtlasMetadata atlasRaw() {
        if (_shouldWriteAtlasRaw)
            _writeAtlasRaw();
        if (this.atlasRaw != null)
            return this.atlasRaw;
        if (!_enabledAtlasRaw)
            return null;
        if (isRawAtlas()) {
            long _pos = this._io.pos();
            this._io.seek(0);
            this._raw_atlasRaw = this._io.readBytesFull();
            KaitaiStream _io__raw_atlasRaw = new ByteBufferKaitaiStream(this._raw_atlasRaw);
            this.atlasRaw = new AtlasMetadata(_io__raw_atlasRaw, this, _root);
            this.atlasRaw._read();
            this._io.seek(_pos);
        }
        return this.atlasRaw;
    }
    public void setAtlasRaw(AtlasMetadata _v) { _dirty = true; atlasRaw = _v; }
    public void setAtlasRaw_Enabled(boolean _v) { _dirty = true; _enabledAtlasRaw = _v; }

    private void _writeAtlasRaw() {
        _shouldWriteAtlasRaw = false;
        if (isRawAtlas()) {
            long _pos = this._io.pos();
            this._io.seek(0);
            final KaitaiStream _io__raw_atlasRaw = new ByteBufferKaitaiStream(this._io.size() - this._io.pos());
            this._io.addChildStream(_io__raw_atlasRaw);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (this._io.size() - this._io.pos()));
                final PoiSpriteAtlas _this = this;
                _io__raw_atlasRaw.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_atlasRaw = _io__raw_atlasRaw.toByteArray();
                        parent.writeBytes(_this._raw_atlasRaw);
                        if (!(parent.isEof()))
                            throw new ConsistencyError("raw(atlas_raw)", 0, parent.size() - parent.pos());
                    }
                });
            }
            this.atlasRaw._write_Seq(_io__raw_atlasRaw);
            this._io.seek(_pos);
        }
    }
    private AtlasHeader eofAnchor;
    private boolean _shouldWriteEofAnchor = false;
    private boolean _enabledEofAnchor = true;

    /**
     * Duplicate 236-byte (`0xec`) `atlas_header` anchored at `EOF - 0xec`.
     */
    public AtlasHeader eofAnchor() {
        if (_shouldWriteEofAnchor)
            _writeEofAnchor();
        if (this.eofAnchor != null)
            return this.eofAnchor;
        if (!_enabledEofAnchor)
            return null;
        if (isPng()) {
            long _pos = this._io.pos();
            this._io.seek(_io().size() - 236);
            this._raw_eofAnchor = this._io.readBytes(236);
            KaitaiStream _io__raw_eofAnchor = new ByteBufferKaitaiStream(this._raw_eofAnchor);
            this.eofAnchor = new AtlasHeader(_io__raw_eofAnchor, this, _root);
            this.eofAnchor._read();
            this._io.seek(_pos);
        }
        return this.eofAnchor;
    }
    public void setEofAnchor(AtlasHeader _v) { _dirty = true; eofAnchor = _v; }
    public void setEofAnchor_Enabled(boolean _v) { _dirty = true; _enabledEofAnchor = _v; }

    private void _writeEofAnchor() {
        _shouldWriteEofAnchor = false;
        if (isPng()) {
            long _pos = this._io.pos();
            this._io.seek(_io().size() - 236);
            final KaitaiStream _io__raw_eofAnchor = new ByteBufferKaitaiStream(236);
            this._io.addChildStream(_io__raw_eofAnchor);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (236));
                final PoiSpriteAtlas _this = this;
                _io__raw_eofAnchor.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_eofAnchor = _io__raw_eofAnchor.toByteArray();
                        if (_this._raw_eofAnchor.length != 236)
                            throw new ConsistencyError("raw(eof_anchor)", 236, _this._raw_eofAnchor.length);
                        parent.writeBytes(_this._raw_eofAnchor);
                    }
                });
            }
            this.eofAnchor._write_Seq(_io__raw_eofAnchor);
            this._io.seek(_pos);
        }
    }
    private Boolean isPng;
    public Boolean isPng() {
        if (this.isPng != null)
            return this.isPng;
        this.isPng = magicPeek() == 1196314761;
        return this.isPng;
    }
    public void _invalidateIsPng() { this.isPng = null; }
    private Boolean isRawAtlas;
    public Boolean isRawAtlas() {
        if (this.isRawAtlas != null)
            return this.isRawAtlas;
        this.isRawAtlas = magicPeek() == 231;
        return this.isRawAtlas;
    }
    public void _invalidateIsRawAtlas() { this.isRawAtlas = null; }
    private Integer metadataOffset;

    /**
     * Byte offset where the `0xe7` `atlas_metadata` block begins inside a PNG-wrapped atlas.
     */
    public Integer metadataOffset() {
        if (this.metadataOffset != null)
            return this.metadataOffset;
        if (isPng()) {
            this.metadataOffset = ((Number) ((_io().size() - 236) - ((Number) (eofAnchor().totalSize())).longValue())).intValue();
        }
        return this.metadataOffset;
    }
    public void _invalidateMetadataOffset() { this.metadataOffset = null; }
    private long magicPeek;
    private byte[] pngMagicRest;
    private List<PngChunk> pngChunks;
    private PoiSpriteAtlas _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_atlasFromPng;
    private byte[] _raw_atlasRaw;
    private byte[] _raw_eofAnchor;

    /**
     * First 4 bytes (`0x474e5089` for PNG-wrapped atlas, `0x000000e7` for standalone metadata).
     */
    public long magicPeek() { return magicPeek; }
    public void setMagicPeek(long _v) { _dirty = true; magicPeek = _v; }
    public byte[] pngMagicRest() { return pngMagicRest; }
    public void setPngMagicRest(byte[] _v) { _dirty = true; pngMagicRest = _v; }
    public List<PngChunk> pngChunks() { return pngChunks; }
    public void setPngChunks(List<PngChunk> _v) { _dirty = true; pngChunks = _v; }
    public PoiSpriteAtlas _root() { return _root; }
    public void set_root(PoiSpriteAtlas _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_atlasFromPng() { return _raw_atlasFromPng; }
    public void set_raw_AtlasFromPng(byte[] _v) { _dirty = true; _raw_atlasFromPng = _v; }
    public byte[] _raw_atlasRaw() { return _raw_atlasRaw; }
    public void set_raw_AtlasRaw(byte[] _v) { _dirty = true; _raw_atlasRaw = _v; }
    public byte[] _raw_eofAnchor() { return _raw_eofAnchor; }
    public void set_raw_EofAnchor(byte[] _v) { _dirty = true; _raw_eofAnchor = _v; }
}
