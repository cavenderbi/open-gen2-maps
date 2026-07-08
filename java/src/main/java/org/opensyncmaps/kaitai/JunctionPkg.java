// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.Objects;
import io.kaitai.struct.ConsistencyError;
import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Container format for Data/junction/ imagery packages verified against
 * NavMapPluginMyGlobal.dll, NavMapPluginMyEarly.dll, and all four golden cards
 * (7 stock packages across A4, A12, F11, K8; 134,485 records total):
 *   - PK v2 (80-byte EJV records): junction_image.pkg (A4: 44,894, A12: 49,854, K8: 4,903).
 *     Header validator 0x10195134, loader 0x101979dc, lookup 0x10195968, compositor 0x10195268.
 *   - PK v2 (208-byte SAR records): sar_image.pkg (A4: 14,983, A12: 15,587, K8: 1,587).
 *     Header validator 0x10195134, loader 0x10197fd8, compositor 0x101964a8 / 0x10195ba0.
 *   - GK v1 (16-byte GJV records): JunctionImage.pkg (F11: 2,677).
 *     Loader 0x10192ac8, lookup 0x10192374, key builder 0x10192788.
 * 
 * Consumer behavior across DLL versions:
 *   - NavMapPluginMyGlobal.dll dispatches by maneuver packet type (0x1013cd5c):
 *     type 4 opens junction/junction_image.pkg + junction/sar_image.pkg (0x101986b0, PK v2);
 *     type 2 opens junction//junctionimage.pkg (0x101930c0, GK v1);
 *     types 5/6/7 open legacy "PARK" v0x10/0x11 containers (0x10190ee8 -> 0x10190398).
 *   - NavMapPluginMyEarly.dll (0x1027c7e0 -> 0x1027be60 / 0x1027c2e0) opens
 *     Junction//JunctionImage.pkg and Junction//SAR_Image.pkg via 0x1027a108, requiring
 *     PK version==1 only and 32-byte directory records indexed by integer ID (%d).
 * 
 * Route filename matching (MyGlobal!0x105059a8 -> 0x101975f8 -> 0x1019553c):
 *   Road attribute B/C/E records supply %MN (descriptor 34=EJV scene, 25=SAR) and %EA
 *   arrow target. Formatter 0x1019553c strips the extension at '.', uppercases ASCII, and
 *   joins scene + '_' + target into 64-byte buffers for CRC32 binary search (0x101957e0).
 * 
 * PNG color/alpha/IHDR constraints (decoded via 0x1019584c / 0x10192374 -> 0x102a11cc):
 *   All 134,485 stock PNGs are noninterlaced 8-bit images: 400x480 for EJV/GJV and 400x666
 *   for SAR. A4 (EJV/SAR) and F11 (GJV) use 8-bit RGBA (color_type=6); A12 and K8 (EJV/SAR)
 *   use 8-bit Indexed (color_type=3, PLTE + optional tRNS). Native decoder outputs bottom-up
 *   32-bit RGBA in all cases.
 * 
 * All three variants share the 188-byte header and IEEE CRC32 directory checksum
 * (0x10157a7c). Live header bytes [4, 172) are never read by the native loaders.
 * Payload PNGs begin on 4-byte aligned offsets with 0-3 zero pad bytes between
 * consecutive images (and 0-3 trailing zero bytes on F11).
 */
public class JunctionPkg extends KaitaiStruct.ReadWrite {
    public static JunctionPkg fromFile(String fileName) throws IOException {
        return new JunctionPkg(new ByteBufferKaitaiStream(fileName));
    }
    public JunctionPkg() {
        this(null, null, null);
    }

    public JunctionPkg(KaitaiStream _io) {
        this(_io, null, null);
    }

    public JunctionPkg(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public JunctionPkg(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, JunctionPkg _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.header = new PkgHeader(this._io, this, _root);
        this.header._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        this.header._fetchInstances();
        directory();
        if (this.directory != null) {
            this.directory._fetchInstances();
        }
        directoryRaw();
        if (this.directoryRaw != null) {
        }
        peekFirstKind();
        if (this.peekFirstKind != null) {
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteDirectory = _enabledDirectory;
        _shouldWriteDirectoryRaw = _enabledDirectoryRaw;
        _shouldWritePeekFirstKind = _enabledPeekFirstKind;
        this.header._write_Seq(this._io);
    }

    public void _check() {
        if (!Objects.equals(this.header._root(), _root()))
            throw new ConsistencyError("header", _root(), this.header._root());
        if (!Objects.equals(this.header._parent(), this))
            throw new ConsistencyError("header", this, this.header._parent());
        if (_enabledDirectory) {
            if (!Objects.equals(this.directory._root(), _root()))
                throw new ConsistencyError("directory", _root(), this.directory._root());
            if (!Objects.equals(this.directory._parent(), this))
                throw new ConsistencyError("directory", this, this.directory._parent());
        }
        if (_enabledDirectoryRaw) {
            if (this.directoryRaw.length != header().directorySize())
                throw new ConsistencyError("directory_raw", header().directorySize(), this.directoryRaw.length);
        }
        if (_enabledPeekFirstKind) {
        }
        _dirty = false;
    }
    public static class DirectoryTable extends KaitaiStruct.ReadWrite {
        public static DirectoryTable fromFile(String fileName) throws IOException {
            return new DirectoryTable(new ByteBufferKaitaiStream(fileName));
        }
        public DirectoryTable() {
            this(null, null, null);
        }

        public DirectoryTable(KaitaiStream _io) {
            this(_io, null, null);
        }

        public DirectoryTable(KaitaiStream _io, JunctionPkg _parent) {
            this(_io, _parent, null);
        }

        public DirectoryTable(KaitaiStream _io, JunctionPkg _parent, JunctionPkg _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            if (_root().isEjv()) {
                this.ejvRecords = new ArrayList<EjvRecord>();
                {
                    int i = 0;
                    while (!this._io.isEof()) {
                        EjvRecord _t_ejvRecords = new EjvRecord(this._io, this, _root);
                        try {
                            _t_ejvRecords._read();
                        } finally {
                            this.ejvRecords.add(_t_ejvRecords);
                        }
                        i++;
                    }
                }
            }
            if (_root().isSar()) {
                this.sarRecords = new ArrayList<SarRecord>();
                {
                    int i = 0;
                    while (!this._io.isEof()) {
                        SarRecord _t_sarRecords = new SarRecord(this._io, this, _root);
                        try {
                            _t_sarRecords._read();
                        } finally {
                            this.sarRecords.add(_t_sarRecords);
                        }
                        i++;
                    }
                }
            }
            if (_root().isGk()) {
                this.gjvRecords = new ArrayList<GjvRecord>();
                {
                    int i = 0;
                    while (!this._io.isEof()) {
                        GjvRecord _t_gjvRecords = new GjvRecord(this._io, this, _root);
                        try {
                            _t_gjvRecords._read();
                        } finally {
                            this.gjvRecords.add(_t_gjvRecords);
                        }
                        i++;
                    }
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            if (_root().isEjv()) {
                for (int i = 0; i < this.ejvRecords.size(); i++) {
                    this.ejvRecords.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (_root().isSar()) {
                for (int i = 0; i < this.sarRecords.size(); i++) {
                    this.sarRecords.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if (_root().isGk()) {
                for (int i = 0; i < this.gjvRecords.size(); i++) {
                    this.gjvRecords.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            if (_root().isEjv()) {
                for (int i = 0; i < this.ejvRecords.size(); i++) {
                    if (this._io.isEof())
                        throw new ConsistencyError("ejv_records", 0, this._io.size() - this._io.pos());
                    this.ejvRecords.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
                if (!(this._io.isEof()))
                    throw new ConsistencyError("ejv_records", 0, this._io.size() - this._io.pos());
            }
            if (_root().isSar()) {
                for (int i = 0; i < this.sarRecords.size(); i++) {
                    if (this._io.isEof())
                        throw new ConsistencyError("sar_records", 0, this._io.size() - this._io.pos());
                    this.sarRecords.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
                if (!(this._io.isEof()))
                    throw new ConsistencyError("sar_records", 0, this._io.size() - this._io.pos());
            }
            if (_root().isGk()) {
                for (int i = 0; i < this.gjvRecords.size(); i++) {
                    if (this._io.isEof())
                        throw new ConsistencyError("gjv_records", 0, this._io.size() - this._io.pos());
                    this.gjvRecords.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
                if (!(this._io.isEof()))
                    throw new ConsistencyError("gjv_records", 0, this._io.size() - this._io.pos());
            }
        }

        public void _check() {
            if (_root().isEjv()) {
                for (int i = 0; i < this.ejvRecords.size(); i++) {
                    if (!Objects.equals(this.ejvRecords.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("ejv_records", _root(), this.ejvRecords.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.ejvRecords.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("ejv_records", this, this.ejvRecords.get(((Number) (i)).intValue())._parent());
                }
            }
            if (_root().isSar()) {
                for (int i = 0; i < this.sarRecords.size(); i++) {
                    if (!Objects.equals(this.sarRecords.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("sar_records", _root(), this.sarRecords.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.sarRecords.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("sar_records", this, this.sarRecords.get(((Number) (i)).intValue())._parent());
                }
            }
            if (_root().isGk()) {
                for (int i = 0; i < this.gjvRecords.size(); i++) {
                    if (!Objects.equals(this.gjvRecords.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("gjv_records", _root(), this.gjvRecords.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.gjvRecords.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("gjv_records", this, this.gjvRecords.get(((Number) (i)).intValue())._parent());
                }
            }
            _dirty = false;
        }
        private List<EjvRecord> ejvRecords;
        private List<SarRecord> sarRecords;
        private List<GjvRecord> gjvRecords;
        private JunctionPkg _root;
        private JunctionPkg _parent;
        public List<EjvRecord> ejvRecords() { return ejvRecords; }
        public void setEjvRecords(List<EjvRecord> _v) { _dirty = true; ejvRecords = _v; }
        public List<SarRecord> sarRecords() { return sarRecords; }
        public void setSarRecords(List<SarRecord> _v) { _dirty = true; sarRecords = _v; }
        public List<GjvRecord> gjvRecords() { return gjvRecords; }
        public void setGjvRecords(List<GjvRecord> _v) { _dirty = true; gjvRecords = _v; }
        public JunctionPkg _root() { return _root; }
        public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
        public JunctionPkg _parent() { return _parent; }
        public void set_parent(JunctionPkg _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 80-byte Enhanced Junction View directory entry (junction_image.pkg).
     * Records are sorted by IEEE CRC32 of ASCII name within each (kind, flags) group
     * for binary search by 0x101957e0.
     */
    public static class EjvRecord extends KaitaiStruct.ReadWrite {
        public static EjvRecord fromFile(String fileName) throws IOException {
            return new EjvRecord(new ByteBufferKaitaiStream(fileName));
        }
        public EjvRecord() {
            this(null, null, null);
        }

        public EjvRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public EjvRecord(KaitaiStream _io, JunctionPkg.DirectoryTable _parent) {
            this(_io, _parent, null);
        }

        public EjvRecord(KaitaiStream _io, JunctionPkg.DirectoryTable _parent, JunctionPkg _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.kind = this._io.readU2le();
            this.flags = this._io.readU2le();
            this.pngCrc32 = this._io.readU4le();
            this.lenPngBytes = this._io.readU4le();
            this.pngOffset = this._io.readU4le();
            this.name = new String(KaitaiStream.bytesTerminate(this._io.readBytes(64), (byte) 0, false), StandardCharsets.US_ASCII);
            _dirty = false;
        }

        public void _fetchInstances() {
            pngBytes();
            if (this.pngBytes != null) {
            }
            pngIhdr();
            if (this.pngIhdr != null) {
                this.pngIhdr._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWritePngBytes = _enabledPngBytes;
            _shouldWritePngIhdr = _enabledPngIhdr;
            this._io.writeU2le(this.kind);
            this._io.writeU2le(this.flags);
            this._io.writeU4le(this.pngCrc32);
            this._io.writeU4le(this.lenPngBytes);
            this._io.writeU4le(this.pngOffset);
            this._io.writeBytesLimit((this.name).getBytes(Charset.forName("ASCII")), 64, (byte) 0, (byte) 0);
        }

        public void _check() {
            if ((this.name).getBytes(Charset.forName("ASCII")).length > 64)
                throw new ConsistencyError("name", 64, (this.name).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("name", -1, KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (_enabledPngBytes) {
                if (this.pngBytes.length != lenPngBytes())
                    throw new ConsistencyError("png_bytes", lenPngBytes(), this.pngBytes.length);
            }
            if (_enabledPngIhdr) {
                if (!Objects.equals(this.pngIhdr._root(), _root()))
                    throw new ConsistencyError("png_ihdr", _root(), this.pngIhdr._root());
                if (!Objects.equals(this.pngIhdr._parent(), this))
                    throw new ConsistencyError("png_ihdr", this, this.pngIhdr._parent());
            }
            _dirty = false;
        }
        private Boolean isNight;
        public Boolean isNight() {
            if (this.isNight != null)
                return this.isNight;
            this.isNight = (flags() & 1) != 0;
            return this.isNight;
        }
        public void _invalidateIsNight() { this.isNight = null; }
        private Boolean isPreferredOverlay;
        public Boolean isPreferredOverlay() {
            if (this.isPreferredOverlay != null)
                return this.isPreferredOverlay;
            this.isPreferredOverlay = (flags() & 2) != 0;
            return this.isPreferredOverlay;
        }
        public void _invalidateIsPreferredOverlay() { this.isPreferredOverlay = null; }
        private byte[] pngBytes;
        private boolean _shouldWritePngBytes = false;
        private boolean _enabledPngBytes = true;
        public byte[] pngBytes() {
            if (_shouldWritePngBytes)
                _writePngBytes();
            if (this.pngBytes != null)
                return this.pngBytes;
            if (!_enabledPngBytes)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            this.pngBytes = io.readBytes(lenPngBytes());
            io.seek(_pos);
            return this.pngBytes;
        }
        public void setPngBytes(byte[] _v) { _dirty = true; pngBytes = _v; }
        public void setPngBytes_Enabled(boolean _v) { _dirty = true; _enabledPngBytes = _v; }

        private void _writePngBytes() {
            _shouldWritePngBytes = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            io.writeBytes(this.pngBytes);
            io.seek(_pos);
        }
        private PngPreamble pngIhdr;
        private boolean _shouldWritePngIhdr = false;
        private boolean _enabledPngIhdr = true;
        public PngPreamble pngIhdr() {
            if (_shouldWritePngIhdr)
                _writePngIhdr();
            if (this.pngIhdr != null)
                return this.pngIhdr;
            if (!_enabledPngIhdr)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            this._raw_pngIhdr = io.readBytes(33);
            KaitaiStream _io__raw_pngIhdr = new ByteBufferKaitaiStream(this._raw_pngIhdr);
            this.pngIhdr = new PngPreamble(_io__raw_pngIhdr, this, _root);
            this.pngIhdr._read();
            io.seek(_pos);
            return this.pngIhdr;
        }
        public void setPngIhdr(PngPreamble _v) { _dirty = true; pngIhdr = _v; }
        public void setPngIhdr_Enabled(boolean _v) { _dirty = true; _enabledPngIhdr = _v; }

        private void _writePngIhdr() {
            _shouldWritePngIhdr = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            final KaitaiStream _io__raw_pngIhdr = new ByteBufferKaitaiStream(33);
            io.addChildStream(_io__raw_pngIhdr);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (33));
                final EjvRecord _this = this;
                _io__raw_pngIhdr.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_pngIhdr = _io__raw_pngIhdr.toByteArray();
                        if (_this._raw_pngIhdr.length != 33)
                            throw new ConsistencyError("raw(png_ihdr)", 33, _this._raw_pngIhdr.length);
                        parent.writeBytes(_this._raw_pngIhdr);
                    }
                });
            }
            this.pngIhdr._write_Seq(_io__raw_pngIhdr);
            io.seek(_pos);
        }
        private int kind;
        private int flags;
        private long pngCrc32;
        private long lenPngBytes;
        private long pngOffset;
        private String name;
        private JunctionPkg _root;
        private JunctionPkg.DirectoryTable _parent;
        private byte[] _raw_pngIhdr;

        /**
         * Layer kind: 5=cached sky, 6=junction scene/base, 7=route-arrow overlay (composited y>=180).
         */
        public int kind() { return kind; }
        public void setKind(int _v) { _dirty = true; kind = _v; }

        /**
         * Variant flags: bit 0 selects night mode for kinds 5/6; bit 1 selects preferred group for kind 7.
         */
        public int flags() { return flags; }
        public void setFlags(int _v) { _dirty = true; flags = _v; }

        /**
         * IEEE CRC32 of the complete referenced PNG payload.
         */
        public long pngCrc32() { return pngCrc32; }
        public void setPngCrc32(long _v) { _dirty = true; pngCrc32 = _v; }

        /**
         * Byte length of the referenced PNG payload (>16 required by native loader).
         */
        public long lenPngBytes() { return lenPngBytes; }
        public void setLenPngBytes(long _v) { _dirty = true; lenPngBytes = _v; }

        /**
         * Absolute file offset of the referenced PNG payload.
         */
        public long pngOffset() { return pngOffset; }
        public void setPngOffset(long _v) { _dirty = true; pngOffset = _v; }

        /**
         * NUL-padded asset name (63 usable bytes; 0x101979dc forces byte 79 to NUL).
         */
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }
        public JunctionPkg _root() { return _root; }
        public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
        public JunctionPkg.DirectoryTable _parent() { return _parent; }
        public void set_parent(JunctionPkg.DirectoryTable _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_pngIhdr() { return _raw_pngIhdr; }
        public void set_raw_PngIhdr(byte[] _v) { _dirty = true; _raw_pngIhdr = _v; }
    }

    /**
     * 16-byte F11 Generic Junction View directory entry (GK v1 JunctionImage.pkg).
     * Loader 0x10192ac8 groups records into 5 contiguous bands by (key & 0xf):
     * {1,2,3}, 4, 5, 6, 7. Lookup 0x10192374 linear-scans the band with kind-specific masks.
     */
    public static class GjvRecord extends KaitaiStruct.ReadWrite {
        public static GjvRecord fromFile(String fileName) throws IOException {
            return new GjvRecord(new ByteBufferKaitaiStream(fileName));
        }
        public GjvRecord() {
            this(null, null, null);
        }

        public GjvRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public GjvRecord(KaitaiStream _io, JunctionPkg.DirectoryTable _parent) {
            this(_io, _parent, null);
        }

        public GjvRecord(KaitaiStream _io, JunctionPkg.DirectoryTable _parent, JunctionPkg _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.key = this._io.readU4le();
            this.unknown4 = this._io.readU4le();
            this.lenPngBytes = this._io.readU4le();
            this.pngOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            pngBytes();
            if (this.pngBytes != null) {
            }
            pngIhdr();
            if (this.pngIhdr != null) {
                this.pngIhdr._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWritePngBytes = _enabledPngBytes;
            _shouldWritePngIhdr = _enabledPngIhdr;
            this._io.writeU4le(this.key);
            this._io.writeU4le(this.unknown4);
            this._io.writeU4le(this.lenPngBytes);
            this._io.writeU4le(this.pngOffset);
        }

        public void _check() {
            if (_enabledPngBytes) {
                if (this.pngBytes.length != lenPngBytes())
                    throw new ConsistencyError("png_bytes", lenPngBytes(), this.pngBytes.length);
            }
            if (_enabledPngIhdr) {
                if (!Objects.equals(this.pngIhdr._root(), _root()))
                    throw new ConsistencyError("png_ihdr", _root(), this.pngIhdr._root());
                if (!Objects.equals(this.pngIhdr._parent(), this))
                    throw new ConsistencyError("png_ihdr", this, this.pngIhdr._parent());
            }
            _dirty = false;
        }
        private Integer direction;
        public Integer direction() {
            if (this.direction != null)
                return this.direction;
            this.direction = ((Number) (key() >> 28 & 3)).intValue();
            return this.direction;
        }
        public void _invalidateDirection() { this.direction = null; }
        private Integer extFirstCountMod8;
        public Integer extFirstCountMod8() {
            if (this.extFirstCountMod8 != null)
                return this.extFirstCountMod8;
            this.extFirstCountMod8 = ((Number) (key() >> 22 & 7)).intValue();
            return this.extFirstCountMod8;
        }
        public void _invalidateExtFirstCountMod8() { this.extFirstCountMod8 = null; }
        private Integer extKind;
        public Integer extKind() {
            if (this.extKind != null)
                return this.extKind;
            this.extKind = ((Number) (key() >> 20 & 3)).intValue();
            return this.extKind;
        }
        public void _invalidateExtKind() { this.extKind = null; }
        private Integer extSecondCountMod8;
        public Integer extSecondCountMod8() {
            if (this.extSecondCountMod8 != null)
                return this.extSecondCountMod8;
            this.extSecondCountMod8 = ((Number) (key() >> 25 & 7)).intValue();
            return this.extSecondCountMod8;
        }
        public void _invalidateExtSecondCountMod8() { this.extSecondCountMod8 = null; }
        private Integer firstCountMod8;
        public Integer firstCountMod8() {
            if (this.firstCountMod8 != null)
                return this.firstCountMod8;
            this.firstCountMod8 = ((Number) (key() >> 12 & 7)).intValue();
            return this.firstCountMod8;
        }
        public void _invalidateFirstCountMod8() { this.firstCountMod8 = null; }
        private Integer firstKind;
        public Integer firstKind() {
            if (this.firstKind != null)
                return this.firstKind;
            this.firstKind = ((Number) (key() >> 10 & 3)).intValue();
            return this.firstKind;
        }
        public void _invalidateFirstKind() { this.firstKind = null; }
        private Boolean flagBit6;
        public Boolean flagBit6() {
            if (this.flagBit6 != null)
                return this.flagBit6;
            this.flagBit6 = (key() >> 6 & 1) != 0;
            return this.flagBit6;
        }
        public void _invalidateFlagBit6() { this.flagBit6 = null; }
        private Boolean isExtended;
        public Boolean isExtended() {
            if (this.isExtended != null)
                return this.isExtended;
            this.isExtended = (key() >> 9 & 1) != 0;
            return this.isExtended;
        }
        public void _invalidateIsExtended() { this.isExtended = null; }
        private Boolean isNight;
        public Boolean isNight() {
            if (this.isNight != null)
                return this.isNight;
            this.isNight = (key() >> 4 & 1) != 0;
            return this.isNight;
        }
        public void _invalidateIsNight() { this.isNight = null; }
        private Integer kind;
        public Integer kind() {
            if (this.kind != null)
                return this.kind;
            this.kind = ((Number) (key() & 15)).intValue();
            return this.kind;
        }
        public void _invalidateKind() { this.kind = null; }
        private byte[] pngBytes;
        private boolean _shouldWritePngBytes = false;
        private boolean _enabledPngBytes = true;
        public byte[] pngBytes() {
            if (_shouldWritePngBytes)
                _writePngBytes();
            if (this.pngBytes != null)
                return this.pngBytes;
            if (!_enabledPngBytes)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            this.pngBytes = io.readBytes(lenPngBytes());
            io.seek(_pos);
            return this.pngBytes;
        }
        public void setPngBytes(byte[] _v) { _dirty = true; pngBytes = _v; }
        public void setPngBytes_Enabled(boolean _v) { _dirty = true; _enabledPngBytes = _v; }

        private void _writePngBytes() {
            _shouldWritePngBytes = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            io.writeBytes(this.pngBytes);
            io.seek(_pos);
        }
        private PngPreamble pngIhdr;
        private boolean _shouldWritePngIhdr = false;
        private boolean _enabledPngIhdr = true;
        public PngPreamble pngIhdr() {
            if (_shouldWritePngIhdr)
                _writePngIhdr();
            if (this.pngIhdr != null)
                return this.pngIhdr;
            if (!_enabledPngIhdr)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            this._raw_pngIhdr = io.readBytes(33);
            KaitaiStream _io__raw_pngIhdr = new ByteBufferKaitaiStream(this._raw_pngIhdr);
            this.pngIhdr = new PngPreamble(_io__raw_pngIhdr, this, _root);
            this.pngIhdr._read();
            io.seek(_pos);
            return this.pngIhdr;
        }
        public void setPngIhdr(PngPreamble _v) { _dirty = true; pngIhdr = _v; }
        public void setPngIhdr_Enabled(boolean _v) { _dirty = true; _enabledPngIhdr = _v; }

        private void _writePngIhdr() {
            _shouldWritePngIhdr = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            final KaitaiStream _io__raw_pngIhdr = new ByteBufferKaitaiStream(33);
            io.addChildStream(_io__raw_pngIhdr);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (33));
                final GjvRecord _this = this;
                _io__raw_pngIhdr.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_pngIhdr = _io__raw_pngIhdr.toByteArray();
                        if (_this._raw_pngIhdr.length != 33)
                            throw new ConsistencyError("raw(png_ihdr)", 33, _this._raw_pngIhdr.length);
                        parent.writeBytes(_this._raw_pngIhdr);
                    }
                });
            }
            this.pngIhdr._write_Seq(_io__raw_pngIhdr);
            io.seek(_pos);
        }
        private Integer secondCountMod8;
        public Integer secondCountMod8() {
            if (this.secondCountMod8 != null)
                return this.secondCountMod8;
            this.secondCountMod8 = ((Number) (key() >> 15 & 7)).intValue();
            return this.secondCountMod8;
        }
        public void _invalidateSecondCountMod8() { this.secondCountMod8 = null; }
        private Integer splitDir;
        public Integer splitDir() {
            if (this.splitDir != null)
                return this.splitDir;
            this.splitDir = ((Number) (key() >> 18 & 3)).intValue();
            return this.splitDir;
        }
        public void _invalidateSplitDir() { this.splitDir = null; }
        private long key;
        private long unknown4;
        private long lenPngBytes;
        private long pngOffset;
        private JunctionPkg _root;
        private JunctionPkg.DirectoryTable _parent;
        private byte[] _raw_pngIhdr;

        /**
         * Packed numeric descriptor key (see bitfield instances).
         */
        public long key() { return key; }
        public void setKey(long _v) { _dirty = true; key = _v; }

        /**
         * Always 0 across all 2,677 stock F11 records; copied into memory by 0x10192ac8 but never read by loader or 0x10192374 lookup.
         */
        public long unknown4() { return unknown4; }
        public void setUnknown4(long _v) { _dirty = true; unknown4 = _v; }
        public long lenPngBytes() { return lenPngBytes; }
        public void setLenPngBytes(long _v) { _dirty = true; lenPngBytes = _v; }
        public long pngOffset() { return pngOffset; }
        public void setPngOffset(long _v) { _dirty = true; pngOffset = _v; }
        public JunctionPkg _root() { return _root; }
        public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
        public JunctionPkg.DirectoryTable _parent() { return _parent; }
        public void set_parent(JunctionPkg.DirectoryTable _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_pngIhdr() { return _raw_pngIhdr; }
        public void set_raw_PngIhdr(byte[] _v) { _dirty = true; _raw_pngIhdr = _v; }
    }

    /**
     * Shared 188-byte package header. Note that [4, 36), [36, 100), and [100, 164)
     * align on 32/64/64-byte fixed text buffers; [32, 36), [68, 100), and [160, 164)
     * are verified all-zero across all 7 golden packages (A4, A12, F11, K8).
     * Live bytes [4, 172) are never read by MyGlobal (0x10195134/0x101979dc/0x10197fd8/0x10192ac8)
     * or MyEarly (0x1027a108/0x1027be60/0x1027c2e0).
     */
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

        public PkgHeader(KaitaiStream _io, JunctionPkg _parent) {
            this(_io, _parent, null);
        }

        public PkgHeader(KaitaiStream _io, JunctionPkg _parent, JunctionPkg _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.magic = new String(this._io.readBytes(2), StandardCharsets.US_ASCII);
            this.version = this._io.readU2le();
            this.creator = new String(KaitaiStream.bytesTerminate(this._io.readBytes(28), (byte) 0, false), StandardCharsets.US_ASCII);
            this.unknown32 = this._io.readBytes(4);
            this.dataset = new String(KaitaiStream.bytesTerminate(this._io.readBytes(32), (byte) 0, false), StandardCharsets.US_ASCII);
            this.unknown68 = this._io.readBytes(32);
            this.description = new String(KaitaiStream.bytesTerminate(this._io.readBytes(60), (byte) 0, false), StandardCharsets.US_ASCII);
            this.unknown160 = this._io.readU4le();
            this.timestampRaw = this._io.readU8le();
            this.fileSize = this._io.readU4le();
            this.directoryOffset = this._io.readU4le();
            this.directorySize = this._io.readU4le();
            this.directoryCrc32 = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes((this.magic).getBytes(Charset.forName("ASCII")));
            this._io.writeU2le(this.version);
            this._io.writeBytesLimit((this.creator).getBytes(Charset.forName("ASCII")), 28, (byte) 0, (byte) 0);
            this._io.writeBytes(this.unknown32);
            this._io.writeBytesLimit((this.dataset).getBytes(Charset.forName("ASCII")), 32, (byte) 0, (byte) 0);
            this._io.writeBytes(this.unknown68);
            this._io.writeBytesLimit((this.description).getBytes(Charset.forName("ASCII")), 60, (byte) 0, (byte) 0);
            this._io.writeU4le(this.unknown160);
            this._io.writeU8le(this.timestampRaw);
            this._io.writeU4le(this.fileSize);
            this._io.writeU4le(this.directoryOffset);
            this._io.writeU4le(this.directorySize);
            this._io.writeU4le(this.directoryCrc32);
        }

        public void _check() {
            if ((this.magic).getBytes(Charset.forName("ASCII")).length != 2)
                throw new ConsistencyError("magic", 2, (this.magic).getBytes(Charset.forName("ASCII")).length);
            if ((this.creator).getBytes(Charset.forName("ASCII")).length > 28)
                throw new ConsistencyError("creator", 28, (this.creator).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.creator).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("creator", -1, KaitaiStream.byteArrayIndexOf((this.creator).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (this.unknown32.length != 4)
                throw new ConsistencyError("unknown_32", 4, this.unknown32.length);
            if ((this.dataset).getBytes(Charset.forName("ASCII")).length > 32)
                throw new ConsistencyError("dataset", 32, (this.dataset).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.dataset).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("dataset", -1, KaitaiStream.byteArrayIndexOf((this.dataset).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (this.unknown68.length != 32)
                throw new ConsistencyError("unknown_68", 32, this.unknown68.length);
            if ((this.description).getBytes(Charset.forName("ASCII")).length > 60)
                throw new ConsistencyError("description", 60, (this.description).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.description).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("description", -1, KaitaiStream.byteArrayIndexOf((this.description).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String magic;
        private int version;
        private String creator;
        private byte[] unknown32;
        private String dataset;
        private byte[] unknown68;
        private String description;
        private long unknown160;
        private long timestampRaw;
        private long fileSize;
        private long directoryOffset;
        private long directorySize;
        private long directoryCrc32;
        private JunctionPkg _root;
        private JunctionPkg _parent;

        /**
         * "PK" (EJV / SAR) or "GK" (F11 Generic Junction View).
         */
        public String magic() { return magic; }
        public void setMagic(String _v) { _dirty = true; magic = _v; }

        /**
         * MyGlobal PK validator (0x10195134) accepts 1..2 (stock A4/A12/K8 use 2); MyGlobal GK loader (0x10192ac8) and MyEarly PK loader (0x1027a108) require 1.
         */
        public int version() { return version; }
        public void setVersion(int _v) { _dirty = true; version = _v; }

        /**
         * Creator string at [4, 32): A4 EJV 'robertsjChen(@Telenav)', A4 SAR 'robertsjChen', F11 'RobertsjChen', A12/K8 EJV 'shboli', A12/K8 SAR ''.
         */
        public String creator() { return creator; }
        public void setCreator(String _v) { _dirty = true; creator = _v; }

        /**
         * Zero bytes at [32, 36) across all 7 stock packages (tail of 32-byte creator buffer).
         */
        public byte[] unknown32() { return unknown32; }
        public void setUnknown32(byte[] _v) { _dirty = true; unknown32 = _v; }

        /**
         * Dataset/release string at [36, 68): A4 EJV 'Navtaq-NA(NT-201212Q1)', A4 SAR 'Navteq 2012Q1 SAR NA', A12 'NA_HERE_20Q4', F11 'EU Data NT2011Q3', K8 'ANZ_HERE_21Q2'.
         */
        public String dataset() { return dataset; }
        public void setDataset(String _v) { _dirty = true; dataset = _v; }

        /**
         * Zero bytes at [68, 100) across all 7 stock packages (tail of 64-byte dataset buffer).
         */
        public byte[] unknown68() { return unknown68; }
        public void setUnknown68(byte[] _v) { _dirty = true; unknown68 = _v; }

        /**
         * Description string at [100, 160): e.g. 'EJV pattern for NA(NT-201212Q1)', 'SAR data for NA(ver: NT2012Q1)', 'EJV Image Data(...)', 'SAR Junction Image Data(...)', 'Generic Junction Image Data(NT2011Q3)'.
         */
        public String description() { return description; }
        public void setDescription(String _v) { _dirty = true; description = _v; }

        /**
         * Zero u32 at [160, 164) across all 7 stock packages (tail of 64-byte description buffer).
         */
        public long unknown160() { return unknown160; }
        public void setUnknown160(long _v) { _dirty = true; unknown160 = _v; }

        /**
         * Build clock at [164, 172): Windows FILETIME (100ns ticks since 1601) on A4 and F11; Unix microseconds on A12 and K8.
         */
        public long timestampRaw() { return timestampRaw; }
        public void setTimestampRaw(long _v) { _dirty = true; timestampRaw = _v; }

        /**
         * Total package byte length (checked against actual file length).
         */
        public long fileSize() { return fileSize; }
        public void setFileSize(long _v) { _dirty = true; fileSize = _v; }

        /**
         * Absolute byte offset of directory (188 on all 7 stock packages).
         */
        public long directoryOffset() { return directoryOffset; }
        public void setDirectoryOffset(long _v) { _dirty = true; directoryOffset = _v; }

        /**
         * Total directory byte length (multiple of 80, 208, or 16; validator rounds down if non-multiple).
         */
        public long directorySize() { return directorySize; }
        public void setDirectorySize(long _v) { _dirty = true; directorySize = _v; }

        /**
         * IEEE CRC32 (0x10157a7c) of [directory_offset, directory_offset + directory_size).
         */
        public long directoryCrc32() { return directoryCrc32; }
        public void setDirectoryCrc32(long _v) { _dirty = true; directoryCrc32 = _v; }
        public JunctionPkg _root() { return _root; }
        public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
        public JunctionPkg _parent() { return _parent; }
        public void set_parent(JunctionPkg _v) { _dirty = true; _parent = _v; }
    }

    /**
     * First 33 bytes of an embedded PNG (8B signature + 25B IHDR chunk).
     */
    public static class PngPreamble extends KaitaiStruct.ReadWrite {
        public static PngPreamble fromFile(String fileName) throws IOException {
            return new PngPreamble(new ByteBufferKaitaiStream(fileName));
        }
        public PngPreamble() {
            this(null, null, null);
        }

        public PngPreamble(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PngPreamble(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public PngPreamble(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, JunctionPkg _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.signature = this._io.readBytes(8);
            this.ihdrLength = this._io.readU4be();
            this.ihdrTag = new String(this._io.readBytes(4), StandardCharsets.US_ASCII);
            this.width = this._io.readU4be();
            this.height = this._io.readU4be();
            this.bitDepth = this._io.readU1();
            this.colorType = this._io.readU1();
            this.compressionMethod = this._io.readU1();
            this.filterMethod = this._io.readU1();
            this.interlaceMethod = this._io.readU1();
            this.ihdrCrc32 = this._io.readU4be();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytes(this.signature);
            this._io.writeU4be(this.ihdrLength);
            this._io.writeBytes((this.ihdrTag).getBytes(Charset.forName("ASCII")));
            this._io.writeU4be(this.width);
            this._io.writeU4be(this.height);
            this._io.writeU1(this.bitDepth);
            this._io.writeU1(this.colorType);
            this._io.writeU1(this.compressionMethod);
            this._io.writeU1(this.filterMethod);
            this._io.writeU1(this.interlaceMethod);
            this._io.writeU4be(this.ihdrCrc32);
        }

        public void _check() {
            if (this.signature.length != 8)
                throw new ConsistencyError("signature", 8, this.signature.length);
            if ((this.ihdrTag).getBytes(Charset.forName("ASCII")).length != 4)
                throw new ConsistencyError("ihdr_tag", 4, (this.ihdrTag).getBytes(Charset.forName("ASCII")).length);
            _dirty = false;
        }
        private byte[] signature;
        private long ihdrLength;
        private String ihdrTag;
        private long width;
        private long height;
        private int bitDepth;
        private int colorType;
        private int compressionMethod;
        private int filterMethod;
        private int interlaceMethod;
        private long ihdrCrc32;
        private JunctionPkg _root;
        private KaitaiStruct.ReadWrite _parent;
        public byte[] signature() { return signature; }
        public void setSignature(byte[] _v) { _dirty = true; signature = _v; }
        public long ihdrLength() { return ihdrLength; }
        public void setIhdrLength(long _v) { _dirty = true; ihdrLength = _v; }
        public String ihdrTag() { return ihdrTag; }
        public void setIhdrTag(String _v) { _dirty = true; ihdrTag = _v; }
        public long width() { return width; }
        public void setWidth(long _v) { _dirty = true; width = _v; }
        public long height() { return height; }
        public void setHeight(long _v) { _dirty = true; height = _v; }
        public int bitDepth() { return bitDepth; }
        public void setBitDepth(int _v) { _dirty = true; bitDepth = _v; }
        public int colorType() { return colorType; }
        public void setColorType(int _v) { _dirty = true; colorType = _v; }
        public int compressionMethod() { return compressionMethod; }
        public void setCompressionMethod(int _v) { _dirty = true; compressionMethod = _v; }
        public int filterMethod() { return filterMethod; }
        public void setFilterMethod(int _v) { _dirty = true; filterMethod = _v; }
        public int interlaceMethod() { return interlaceMethod; }
        public void setInterlaceMethod(int _v) { _dirty = true; interlaceMethod = _v; }
        public long ihdrCrc32() { return ihdrCrc32; }
        public void setIhdrCrc32(long _v) { _dirty = true; ihdrCrc32 = _v; }
        public JunctionPkg _root() { return _root; }
        public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 208-byte Signpost/SAR directory entry (sar_image.pkg, PK v2).
     * Sorted by IEEE CRC32 of ASCII name for binary search. Differs from EJV
     * (80B: kind 5/6/7, u2 flags, 64B name, no slots) by enforcing kind==8,
     * u2 slot_count (1..6), 48B name, and six 24B lane slots. MyEarly SAR_Image.pkg
     * instead uses 32-byte PK v1 entries (kind 8 / kind 10).
     */
    public static class SarRecord extends KaitaiStruct.ReadWrite {
        public static SarRecord fromFile(String fileName) throws IOException {
            return new SarRecord(new ByteBufferKaitaiStream(fileName));
        }
        public SarRecord() {
            this(null, null, null);
        }

        public SarRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SarRecord(KaitaiStream _io, JunctionPkg.DirectoryTable _parent) {
            this(_io, _parent, null);
        }

        public SarRecord(KaitaiStream _io, JunctionPkg.DirectoryTable _parent, JunctionPkg _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.kind = this._io.readU2le();
            this.slotCount = this._io.readU2le();
            this.pngCrc32 = this._io.readU4le();
            this.lenPngBytes = this._io.readU4le();
            this.pngOffset = this._io.readU4le();
            this.name = new String(KaitaiStream.bytesTerminate(this._io.readBytes(48), (byte) 0, false), StandardCharsets.US_ASCII);
            this.slots = new ArrayList<SarSlot>();
            for (int i = 0; i < 6; i++) {
                SarSlot _t_slots = new SarSlot(this._io, this, _root);
                try {
                    _t_slots._read();
                } finally {
                    this.slots.add(_t_slots);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._fetchInstances();
            }
            pngBytes();
            if (this.pngBytes != null) {
            }
            pngIhdr();
            if (this.pngIhdr != null) {
                this.pngIhdr._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWritePngBytes = _enabledPngBytes;
            _shouldWritePngIhdr = _enabledPngIhdr;
            this._io.writeU2le(this.kind);
            this._io.writeU2le(this.slotCount);
            this._io.writeU4le(this.pngCrc32);
            this._io.writeU4le(this.lenPngBytes);
            this._io.writeU4le(this.pngOffset);
            this._io.writeBytesLimit((this.name).getBytes(Charset.forName("ASCII")), 48, (byte) 0, (byte) 0);
            for (int i = 0; i < this.slots.size(); i++) {
                this.slots.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if ((this.name).getBytes(Charset.forName("ASCII")).length > 48)
                throw new ConsistencyError("name", 48, (this.name).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("name", -1, KaitaiStream.byteArrayIndexOf((this.name).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (this.slots.size() != 6)
                throw new ConsistencyError("slots", 6, this.slots.size());
            for (int i = 0; i < this.slots.size(); i++) {
                if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("slots", _root(), this.slots.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.slots.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("slots", this, this.slots.get(((Number) (i)).intValue())._parent());
            }
            if (_enabledPngBytes) {
                if (this.pngBytes.length != lenPngBytes())
                    throw new ConsistencyError("png_bytes", lenPngBytes(), this.pngBytes.length);
            }
            if (_enabledPngIhdr) {
                if (!Objects.equals(this.pngIhdr._root(), _root()))
                    throw new ConsistencyError("png_ihdr", _root(), this.pngIhdr._root());
                if (!Objects.equals(this.pngIhdr._parent(), this))
                    throw new ConsistencyError("png_ihdr", this, this.pngIhdr._parent());
            }
            _dirty = false;
        }
        private byte[] pngBytes;
        private boolean _shouldWritePngBytes = false;
        private boolean _enabledPngBytes = true;
        public byte[] pngBytes() {
            if (_shouldWritePngBytes)
                _writePngBytes();
            if (this.pngBytes != null)
                return this.pngBytes;
            if (!_enabledPngBytes)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            this.pngBytes = io.readBytes(lenPngBytes());
            io.seek(_pos);
            return this.pngBytes;
        }
        public void setPngBytes(byte[] _v) { _dirty = true; pngBytes = _v; }
        public void setPngBytes_Enabled(boolean _v) { _dirty = true; _enabledPngBytes = _v; }

        private void _writePngBytes() {
            _shouldWritePngBytes = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            io.writeBytes(this.pngBytes);
            io.seek(_pos);
        }
        private PngPreamble pngIhdr;
        private boolean _shouldWritePngIhdr = false;
        private boolean _enabledPngIhdr = true;
        public PngPreamble pngIhdr() {
            if (_shouldWritePngIhdr)
                _writePngIhdr();
            if (this.pngIhdr != null)
                return this.pngIhdr;
            if (!_enabledPngIhdr)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            this._raw_pngIhdr = io.readBytes(33);
            KaitaiStream _io__raw_pngIhdr = new ByteBufferKaitaiStream(this._raw_pngIhdr);
            this.pngIhdr = new PngPreamble(_io__raw_pngIhdr, this, _root);
            this.pngIhdr._read();
            io.seek(_pos);
            return this.pngIhdr;
        }
        public void setPngIhdr(PngPreamble _v) { _dirty = true; pngIhdr = _v; }
        public void setPngIhdr_Enabled(boolean _v) { _dirty = true; _enabledPngIhdr = _v; }

        private void _writePngIhdr() {
            _shouldWritePngIhdr = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(pngOffset());
            final KaitaiStream _io__raw_pngIhdr = new ByteBufferKaitaiStream(33);
            io.addChildStream(_io__raw_pngIhdr);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (33));
                final SarRecord _this = this;
                _io__raw_pngIhdr.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_pngIhdr = _io__raw_pngIhdr.toByteArray();
                        if (_this._raw_pngIhdr.length != 33)
                            throw new ConsistencyError("raw(png_ihdr)", 33, _this._raw_pngIhdr.length);
                        parent.writeBytes(_this._raw_pngIhdr);
                    }
                });
            }
            this.pngIhdr._write_Seq(_io__raw_pngIhdr);
            io.seek(_pos);
        }
        private int kind;
        private int slotCount;
        private long pngCrc32;
        private long lenPngBytes;
        private long pngOffset;
        private String name;
        private List<SarSlot> slots;
        private JunctionPkg _root;
        private JunctionPkg.DirectoryTable _parent;
        private byte[] _raw_pngIhdr;

        /**
         * Record kind: always 8 in stock packages (0x10197fd8 rejects other values).
         */
        public int kind() { return kind; }
        public void setKind(int _v) { _dirty = true; kind = _v; }

        /**
         * Number of populated lane slots (1..6 in stock; 0x101964a8 clamps >6 to 6).
         */
        public int slotCount() { return slotCount; }
        public void setSlotCount(int _v) { _dirty = true; slotCount = _v; }

        /**
         * IEEE CRC32 of the complete referenced PNG payload.
         */
        public long pngCrc32() { return pngCrc32; }
        public void setPngCrc32(long _v) { _dirty = true; pngCrc32 = _v; }

        /**
         * Byte length of the referenced PNG payload (>16 required by native loader).
         */
        public long lenPngBytes() { return lenPngBytes; }
        public void setLenPngBytes(long _v) { _dirty = true; lenPngBytes = _v; }

        /**
         * Absolute file offset of the referenced PNG payload.
         */
        public long pngOffset() { return pngOffset; }
        public void setPngOffset(long _v) { _dirty = true; pngOffset = _v; }

        /**
         * NUL-padded SAR asset name (47 usable bytes; 0x10197fd8 forces byte 63 to NUL).
         */
        public String name() { return name; }
        public void setName(String _v) { _dirty = true; name = _v; }

        /**
         * Six fixed 24-byte lane slots; slots [slot_count..5] are zero-filled in stock.
         */
        public List<SarSlot> slots() { return slots; }
        public void setSlots(List<SarSlot> _v) { _dirty = true; slots = _v; }
        public JunctionPkg _root() { return _root; }
        public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
        public JunctionPkg.DirectoryTable _parent() { return _parent; }
        public void set_parent(JunctionPkg.DirectoryTable _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_pngIhdr() { return _raw_pngIhdr; }
        public void set_raw_PngIhdr(byte[] _v) { _dirty = true; _raw_pngIhdr = _v; }
    }

    /**
     * 24-byte SAR lane highlight slot. Native compositor (0x101964a8 / 0x10195ba0)
     * inspects only label[0] and (in mode 2 when label[0]=='L') label[2]:
     *   - mode 0 (Left): active iff label[0] == 'L'
     *   - mode 2 (Right): active iff label[0] == 'R' or (label[0] == 'L' and label[2] == 'R')
     *   - mode 1 (Straight/All): all slots active
     * Box coordinates are inclusive pixel bounds [x1..x2] x [y1..y2] (width=x2-x1+1, height=y2-y1+1).
     */
    public static class SarSlot extends KaitaiStruct.ReadWrite {
        public static SarSlot fromFile(String fileName) throws IOException {
            return new SarSlot(new ByteBufferKaitaiStream(fileName));
        }
        public SarSlot() {
            this(null, null, null);
        }

        public SarSlot(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SarSlot(KaitaiStream _io, JunctionPkg.SarRecord _parent) {
            this(_io, _parent, null);
        }

        public SarSlot(KaitaiStream _io, JunctionPkg.SarRecord _parent, JunctionPkg _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.label = new String(KaitaiStream.bytesTerminate(this._io.readBytes(16), (byte) 0, false), StandardCharsets.US_ASCII);
            this.x1 = this._io.readU2le();
            this.y1 = this._io.readU2le();
            this.x2 = this._io.readU2le();
            this.y2 = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.label).getBytes(Charset.forName("ASCII")), 16, (byte) 0, (byte) 0);
            this._io.writeU2le(this.x1);
            this._io.writeU2le(this.y1);
            this._io.writeU2le(this.x2);
            this._io.writeU2le(this.y2);
        }

        public void _check() {
            if ((this.label).getBytes(Charset.forName("ASCII")).length > 16)
                throw new ConsistencyError("label", 16, (this.label).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.label).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("label", -1, KaitaiStream.byteArrayIndexOf((this.label).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String label;
        private int x1;
        private int y1;
        private int x2;
        private int y2;
        private JunctionPkg _root;
        private JunctionPkg.SarRecord _parent;
        public String label() { return label; }
        public void setLabel(String _v) { _dirty = true; label = _v; }
        public int x1() { return x1; }
        public void setX1(int _v) { _dirty = true; x1 = _v; }
        public int y1() { return y1; }
        public void setY1(int _v) { _dirty = true; y1 = _v; }
        public int x2() { return x2; }
        public void setX2(int _v) { _dirty = true; x2 = _v; }
        public int y2() { return y2; }
        public void setY2(int _v) { _dirty = true; y2 = _v; }
        public JunctionPkg _root() { return _root; }
        public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
        public JunctionPkg.SarRecord _parent() { return _parent; }
        public void set_parent(JunctionPkg.SarRecord _v) { _dirty = true; _parent = _v; }
    }
    private DirectoryTable directory;
    private boolean _shouldWriteDirectory = false;
    private boolean _enabledDirectory = true;
    public DirectoryTable directory() {
        if (_shouldWriteDirectory)
            _writeDirectory();
        if (this.directory != null)
            return this.directory;
        if (!_enabledDirectory)
            return null;
        long _pos = this._io.pos();
        this._io.seek(header().directoryOffset());
        this._raw_directory = this._io.readBytes(header().directorySize());
        KaitaiStream _io__raw_directory = new ByteBufferKaitaiStream(this._raw_directory);
        this.directory = new DirectoryTable(_io__raw_directory, this, _root);
        this.directory._read();
        this._io.seek(_pos);
        return this.directory;
    }
    public void setDirectory(DirectoryTable _v) { _dirty = true; directory = _v; }
    public void setDirectory_Enabled(boolean _v) { _dirty = true; _enabledDirectory = _v; }

    private void _writeDirectory() {
        _shouldWriteDirectory = false;
        long _pos = this._io.pos();
        this._io.seek(header().directoryOffset());
        final KaitaiStream _io__raw_directory = new ByteBufferKaitaiStream(header().directorySize());
        this._io.addChildStream(_io__raw_directory);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + (header().directorySize()));
            final JunctionPkg _this = this;
            _io__raw_directory.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_directory = _io__raw_directory.toByteArray();
                    if (_this._raw_directory.length != header().directorySize())
                        throw new ConsistencyError("raw(directory)", header().directorySize(), _this._raw_directory.length);
                    parent.writeBytes(_this._raw_directory);
                }
            });
        }
        this.directory._write_Seq(_io__raw_directory);
        this._io.seek(_pos);
    }
    private byte[] directoryRaw;
    private boolean _shouldWriteDirectoryRaw = false;
    private boolean _enabledDirectoryRaw = true;

    /**
     * Raw directory byte span covered by header.directory_crc32 (IEEE CRC32).
     */
    public byte[] directoryRaw() {
        if (_shouldWriteDirectoryRaw)
            _writeDirectoryRaw();
        if (this.directoryRaw != null)
            return this.directoryRaw;
        if (!_enabledDirectoryRaw)
            return null;
        long _pos = this._io.pos();
        this._io.seek(header().directoryOffset());
        this.directoryRaw = this._io.readBytes(header().directorySize());
        this._io.seek(_pos);
        return this.directoryRaw;
    }
    public void setDirectoryRaw(byte[] _v) { _dirty = true; directoryRaw = _v; }
    public void setDirectoryRaw_Enabled(boolean _v) { _dirty = true; _enabledDirectoryRaw = _v; }

    private void _writeDirectoryRaw() {
        _shouldWriteDirectoryRaw = false;
        long _pos = this._io.pos();
        this._io.seek(header().directoryOffset());
        this._io.writeBytes(this.directoryRaw);
        this._io.seek(_pos);
    }
    private Boolean isEjv;
    public Boolean isEjv() {
        if (this.isEjv != null)
            return this.isEjv;
        this.isEjv =  ((isPk()) && (peekFirstKind() != 8)) ;
        return this.isEjv;
    }
    public void _invalidateIsEjv() { this.isEjv = null; }
    private Boolean isGk;
    public Boolean isGk() {
        if (this.isGk != null)
            return this.isGk;
        this.isGk = header().magic().equals("GK");
        return this.isGk;
    }
    public void _invalidateIsGk() { this.isGk = null; }
    private Boolean isPk;
    public Boolean isPk() {
        if (this.isPk != null)
            return this.isPk;
        this.isPk = header().magic().equals("PK");
        return this.isPk;
    }
    public void _invalidateIsPk() { this.isPk = null; }
    private Boolean isSar;
    public Boolean isSar() {
        if (this.isSar != null)
            return this.isSar;
        this.isSar =  ((isPk()) && (peekFirstKind() == 8)) ;
        return this.isSar;
    }
    public void _invalidateIsSar() { this.isSar = null; }
    private Integer peekFirstKind;
    private boolean _shouldWritePeekFirstKind = false;
    private boolean _enabledPeekFirstKind = true;

    /**
     * First u2 of directory record 0: 8 identifies PK SAR (208B); 5/6/7 identifies PK EJV (80B).
     */
    public Integer peekFirstKind() {
        if (_shouldWritePeekFirstKind)
            _writePeekFirstKind();
        if (this.peekFirstKind != null)
            return this.peekFirstKind;
        if (!_enabledPeekFirstKind)
            return null;
        long _pos = this._io.pos();
        this._io.seek(header().directoryOffset());
        this.peekFirstKind = this._io.readU2le();
        this._io.seek(_pos);
        return this.peekFirstKind;
    }
    public void setPeekFirstKind(int _v) { _dirty = true; peekFirstKind = _v; }
    public void setPeekFirstKind_Enabled(boolean _v) { _dirty = true; _enabledPeekFirstKind = _v; }

    private void _writePeekFirstKind() {
        _shouldWritePeekFirstKind = false;
        long _pos = this._io.pos();
        this._io.seek(header().directoryOffset());
        this._io.writeU2le(this.peekFirstKind);
        this._io.seek(_pos);
    }
    private PkgHeader header;
    private JunctionPkg _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_directory;
    public PkgHeader header() { return header; }
    public void setHeader(PkgHeader _v) { _dirty = true; header = _v; }
    public JunctionPkg _root() { return _root; }
    public void set_root(JunctionPkg _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_directory() { return _raw_directory; }
    public void set_raw_Directory(byte[] _v) { _dirty = true; _raw_directory = _v; }
}
