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
 * Paged zlib-compressed archive container for POI voice-search speller indexes:
 * - poi_in_state_speller_{nauc,anz}.index
 * - poi_near_by_speller_{nauc,anz}.index
 * - poi_phone_name_speller_nauc.index
 * 
 * Verified against all 8 speller index files across A4, A12, and K8 (401,131 total
 * 8192-byte pages) and NavMapPluginMyGlobal.dll:
 * - FilePackReader open/magic table & directory reader: 0x105ef5c0 (table 0x107c3b10: 0xff46b546/0xfe46b546/0xfd46b546/0xfc46b546), 0x105efb04, 0x105efdbc, 0x105efb58
 * - In-state logical country/language/state directory: 0x104579d0, 0x1046283c
 * - In-state search & branch dispatch: 0x104267a8 -> 0x10456ee0, 0x1041b048 (walker 0x10419d6c, node parser 0x10417a60, sizer 0x10414480)
 * - Phone logical header, search & branch dispatch: 0x1041d06c, 0x10426ce8 -> 0x1041dfc4 (shares 0x10417a60 / 0x1041b048 trie grammar)
 * - Nearby search & branch dispatch: 0x10426148 -> 0x104613d8, 0x1045e284 (walker 0x1045d12c, node parser 0x1045cee4, sizer 0x10459f94, 16B result ctor 0x10452a50)
 * - Shared MSB-first base-128 varint (0x104529fc -> 0x1051bf64) & label symbol reader (0x1045303c)
 * - Trailing 16-byte footer digest: FilePackReader never reads or verifies [EOF - 16, EOF), and the only ARM MD5 caller (0x1053f224 -> 0x1054814c) is for .prg TMDB group files. A4 (2012) populated an inline MD5 of [0, EOF - 16), whereas A12 (2021) and K8 (2022) moved integrity checks to external md5manifest.txt and zero-filled the unused 16-byte slot.
 */
public class PoiSpellerIndex extends KaitaiStruct.ReadWrite {
    public static PoiSpellerIndex fromFile(String fileName) throws IOException {
        return new PoiSpellerIndex(new ByteBufferKaitaiStream(fileName));
    }
    public PoiSpellerIndex() {
        this(null, null, null);
    }

    public PoiSpellerIndex(KaitaiStream _io) {
        this(_io, null, null);
    }

    public PoiSpellerIndex(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public PoiSpellerIndex(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpellerIndex _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.magic = this._io.readBytes(4);
        if (!(Arrays.equals(this.magic, new byte[] { 70, -75, 70, -2 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { 70, -75, 70, -2 }, this.magic, this._io, "/seq/0");
        }
        this.directoryOffset = this._io.readU4le();
        this.streamLength = this._io.readU4le();
        this.pageSize = this._io.readU4le();
        this.pageCount = this._io.readU4le();
        this.rawPageOffsets = new ArrayList<Long>();
        for (int i = 0; i < pageCount() + 1; i++) {
            this.rawPageOffsets.add(this._io.readU4le());
        }
        this.pages = new ArrayList<PageSlice>();
        for (int i = 0; i < pageCount(); i++) {
            PageSlice _t_pages = new PageSlice(this._io, this, _root, ((Number) (i)).intValue());
            try {
                _t_pages._read();
            } finally {
                this.pages.add(_t_pages);
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.rawPageOffsets.size(); i++) {
        }
        for (int i = 0; i < this.pages.size(); i++) {
            this.pages.get(((Number) (i)).intValue())._fetchInstances();
        }
        embeddedDirectory();
        if (this.embeddedDirectory != null) {
            this.embeddedDirectory._fetchInstances();
        }
        footerDigest();
        if (this.footerDigest != null) {
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteEmbeddedDirectory = _enabledEmbeddedDirectory;
        _shouldWriteFooterDigest = _enabledFooterDigest;
        this._io.writeBytes(this.magic);
        this._io.writeU4le(this.directoryOffset);
        this._io.writeU4le(this.streamLength);
        this._io.writeU4le(this.pageSize);
        this._io.writeU4le(this.pageCount);
        for (int i = 0; i < this.rawPageOffsets.size(); i++) {
            this._io.writeU4le(this.rawPageOffsets.get(((Number) (i)).intValue()));
        }
        for (int i = 0; i < this.pages.size(); i++) {
            this.pages.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (this.magic.length != 4)
            throw new ConsistencyError("magic", 4, this.magic.length);
        if (!(Arrays.equals(this.magic, new byte[] { 70, -75, 70, -2 }))) {
            throw new KaitaiStream.ValidationNotEqualError(new byte[] { 70, -75, 70, -2 }, this.magic, null, "/seq/0");
        }
        if (this.rawPageOffsets.size() != pageCount() + 1)
            throw new ConsistencyError("raw_page_offsets", pageCount() + 1, this.rawPageOffsets.size());
        for (int i = 0; i < this.rawPageOffsets.size(); i++) {
        }
        if (this.pages.size() != pageCount())
            throw new ConsistencyError("pages", pageCount(), this.pages.size());
        for (int i = 0; i < this.pages.size(); i++) {
            if (!Objects.equals(this.pages.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("pages", _root(), this.pages.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.pages.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("pages", this, this.pages.get(((Number) (i)).intValue())._parent());
            if (this.pages.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                throw new ConsistencyError("pages", ((Number) (i)).intValue(), this.pages.get(((Number) (i)).intValue()).idx());
        }
        if (_enabledEmbeddedDirectory) {
            if (!Objects.equals(this.embeddedDirectory._root(), _root()))
                throw new ConsistencyError("embedded_directory", _root(), this.embeddedDirectory._root());
            if (!Objects.equals(this.embeddedDirectory._parent(), this))
                throw new ConsistencyError("embedded_directory", this, this.embeddedDirectory._parent());
        }
        if (_enabledFooterDigest) {
            if (this.footerDigest.length != 16)
                throw new ConsistencyError("footer_digest", 16, this.footerDigest.length);
        }
        _dirty = false;
    }
    public static class FileDirectory extends KaitaiStruct.ReadWrite {
        public static FileDirectory fromFile(String fileName) throws IOException {
            return new FileDirectory(new ByteBufferKaitaiStream(fileName));
        }
        public FileDirectory() {
            this(null, null, null);
        }

        public FileDirectory(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FileDirectory(KaitaiStream _io, PoiSpellerIndex _parent) {
            this(_io, _parent, null);
        }

        public FileDirectory(KaitaiStream _io, PoiSpellerIndex _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entryCount = this._io.readU4le();
            this.entries = new ArrayList<FileEntry>();
            for (int i = 0; i < entryCount(); i++) {
                FileEntry _t_entries = new FileEntry(this._io, this, _root);
                try {
                    _t_entries._read();
                } finally {
                    this.entries.add(_t_entries);
                }
            }
            this.filenames = new ArrayList<String>();
            for (int i = 0; i < entryCount(); i++) {
                this.filenames.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.US_ASCII));
            }
            this.footerDigest = this._io.readBytes(16);
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.filenames.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.entryCount);
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.filenames.size(); i++) {
                this._io.writeBytes((this.filenames.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")));
                this._io.writeU1(0);
            }
            this._io.writeBytes(this.footerDigest);
        }

        public void _check() {
            if (this.entries.size() != entryCount())
                throw new ConsistencyError("entries", entryCount(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            if (this.filenames.size() != entryCount())
                throw new ConsistencyError("filenames", entryCount(), this.filenames.size());
            for (int i = 0; i < this.filenames.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.filenames.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("filenames", -1, KaitaiStream.byteArrayIndexOf((this.filenames.get(((Number) (i)).intValue())).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            }
            if (this.footerDigest.length != 16)
                throw new ConsistencyError("footer_digest", 16, this.footerDigest.length);
            _dirty = false;
        }
        private long entryCount;
        private List<FileEntry> entries;
        private List<String> filenames;
        private byte[] footerDigest;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex _parent;

        /**
         * Number of embedded-file entries (1 in all 8 stock files; 0x105ef868 rejects 0 or > 0x100000).
         */
        public long entryCount() { return entryCount; }
        public void setEntryCount(long _v) { _dirty = true; entryCount = _v; }
        public List<FileEntry> entries() { return entries; }
        public void setEntries(List<FileEntry> _v) { _dirty = true; entries = _v; }

        /**
         * Inline NUL-terminated ASCII filenames immediately following entries (at directory_offset + 16 when entry_count == 1).
         */
        public List<String> filenames() { return filenames; }
        public void setFilenames(List<String> _v) { _dirty = true; filenames = _v; }

        /**
         * Raw MD5 of [0, EOF - 16) on A4; 16 zero bytes on A12 and K8 (unread by FilePackReader).
         */
        public byte[] footerDigest() { return footerDigest; }
        public void setFooterDigest(byte[] _v) { _dirty = true; footerDigest = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex _v) { _dirty = true; _parent = _v; }
    }
    public static class FileEntry extends KaitaiStruct.ReadWrite {
        public static FileEntry fromFile(String fileName) throws IOException {
            return new FileEntry(new ByteBufferKaitaiStream(fileName));
        }
        public FileEntry() {
            this(null, null, null);
        }

        public FileEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public FileEntry(KaitaiStream _io, PoiSpellerIndex.FileDirectory _parent) {
            this(_io, _parent, null);
        }

        public FileEntry(KaitaiStream _io, PoiSpellerIndex.FileDirectory _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.streamLength = this._io.readU4le();
            this.streamStart = this._io.readU4le();
            this.nameOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            filename();
            if (this.filename != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteFilename = _enabledFilename;
            this._io.writeU4le(this.streamLength);
            this._io.writeU4le(this.streamStart);
            this._io.writeU4le(this.nameOffset);
        }

        public void _check() {
            if (_enabledFilename) {
                if (KaitaiStream.byteArrayIndexOf((this.filename).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                    throw new ConsistencyError("filename", -1, KaitaiStream.byteArrayIndexOf((this.filename).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            }
            _dirty = false;
        }
        private String filename;
        private boolean _shouldWriteFilename = false;
        private boolean _enabledFilename = true;
        public String filename() {
            if (_shouldWriteFilename)
                _writeFilename();
            if (this.filename != null)
                return this.filename;
            if (!_enabledFilename)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(nameOffset());
            this.filename = new String(io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.US_ASCII);
            io.seek(_pos);
            return this.filename;
        }
        public void setFilename(String _v) { _dirty = true; filename = _v; }
        public void setFilename_Enabled(boolean _v) { _dirty = true; _enabledFilename = _v; }

        private void _writeFilename() {
            _shouldWriteFilename = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(nameOffset());
            io.writeBytes((this.filename).getBytes(Charset.forName("ASCII")));
            io.writeU1(0);
            io.seek(_pos);
        }
        private long streamLength;
        private long streamStart;
        private long nameOffset;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.FileDirectory _parent;
        public long streamLength() { return streamLength; }
        public void setStreamLength(long _v) { _dirty = true; streamLength = _v; }

        /**
         * Logical byte offset of stream start (0 in all observed files).
         */
        public long streamStart() { return streamStart; }
        public void setStreamStart(long _v) { _dirty = true; streamStart = _v; }

        /**
         * Absolute physical offset of the NUL-terminated ASCII filename.
         */
        public long nameOffset() { return nameOffset; }
        public void setNameOffset(long _v) { _dirty = true; nameOffset = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.FileDirectory _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.FileDirectory _v) { _dirty = true; _parent = _v; }
    }
    public static class InstateCategoryEntry extends KaitaiStruct.ReadWrite {
        public static InstateCategoryEntry fromFile(String fileName) throws IOException {
            return new InstateCategoryEntry(new ByteBufferKaitaiStream(fileName));
        }
        public InstateCategoryEntry() {
            this(null, null, null);
        }

        public InstateCategoryEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public InstateCategoryEntry(KaitaiStream _io, PoiSpellerIndex.InstateCategoryTable _parent) {
            this(_io, _parent, null);
        }

        public InstateCategoryEntry(KaitaiStream _io, PoiSpellerIndex.InstateCategoryTable _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rawKey = this._io.readU4le();
            this.postingOffset = this._io.readU4le();
            this.postingLength = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            posting();
            if (this.posting != null) {
                this.posting._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWritePosting = _enabledPosting;
            this._io.writeU4le(this.rawKey);
            this._io.writeU4le(this.postingOffset);
            this._io.writeU4le(this.postingLength);
        }

        public void _check() {
            if (_enabledPosting) {
                if (postingLength() > 0) {
                    if (!Objects.equals(this.posting._root(), _root()))
                        throw new ConsistencyError("posting", _root(), this.posting._root());
                    if (!Objects.equals(this.posting._parent(), this))
                        throw new ConsistencyError("posting", this, this.posting._parent());
                    if (this.posting.isNearby() != false)
                        throw new ConsistencyError("posting", false, this.posting.isNearby());
                }
            }
            _dirty = false;
        }
        private Integer categoryId;
        public Integer categoryId() {
            if (this.categoryId != null)
                return this.categoryId;
            this.categoryId = ((Number) (rawKey() & 65535)).intValue();
            return this.categoryId;
        }
        public void _invalidateCategoryId() { this.categoryId = null; }
        private SpellerTrieBlock posting;
        private boolean _shouldWritePosting = false;
        private boolean _enabledPosting = true;

        /**
         * Resident category speller trie block at [posting_offset, posting_offset + posting_length) in the logical stream.
         */
        public SpellerTrieBlock posting() {
            if (_shouldWritePosting)
                _writePosting();
            if (this.posting != null)
                return this.posting;
            if (!_enabledPosting)
                return null;
            if (postingLength() > 0) {
                KaitaiStream io = _parent()._parent()._parent()._parent()._io();
                long _pos = io.pos();
                io.seek(postingOffset());
                this._raw_posting = io.readBytes(postingLength());
                KaitaiStream _io__raw_posting = new ByteBufferKaitaiStream(this._raw_posting);
                this.posting = new SpellerTrieBlock(_io__raw_posting, this, _root, false);
                this.posting._read();
                io.seek(_pos);
            }
            return this.posting;
        }
        public void setPosting(SpellerTrieBlock _v) { _dirty = true; posting = _v; }
        public void setPosting_Enabled(boolean _v) { _dirty = true; _enabledPosting = _v; }

        private void _writePosting() {
            _shouldWritePosting = false;
            if (postingLength() > 0) {
                KaitaiStream io = _parent()._parent()._parent()._parent()._io();
                long _pos = io.pos();
                io.seek(postingOffset());
                final KaitaiStream _io__raw_posting = new ByteBufferKaitaiStream(postingLength());
                io.addChildStream(_io__raw_posting);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (postingLength()));
                    final InstateCategoryEntry _this = this;
                    _io__raw_posting.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_posting = _io__raw_posting.toByteArray();
                            if (_this._raw_posting.length != postingLength())
                                throw new ConsistencyError("raw(posting)", postingLength(), _this._raw_posting.length);
                            parent.writeBytes(_this._raw_posting);
                        }
                    });
                }
                this.posting._write_Seq(_io__raw_posting);
                io.seek(_pos);
            }
        }
        private Integer upperHalf;
        public Integer upperHalf() {
            if (this.upperHalf != null)
                return this.upperHalf;
            this.upperHalf = ((Number) (rawKey() >> 16 & 65535)).intValue();
            return this.upperHalf;
        }
        public void _invalidateUpperHalf() { this.upperHalf = null; }
        private long rawKey;
        private long postingOffset;
        private long postingLength;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.InstateCategoryTable _parent;
        private byte[] _raw_posting;
        public long rawKey() { return rawKey; }
        public void setRawKey(long _v) { _dirty = true; rawKey = _v; }

        /**
         * Logical byte offset of the category's speller trie/posting block.
         */
        public long postingOffset() { return postingOffset; }
        public void setPostingOffset(long _v) { _dirty = true; postingOffset = _v; }

        /**
         * Logical byte length of the category's speller trie/posting block.
         */
        public long postingLength() { return postingLength; }
        public void setPostingLength(long _v) { _dirty = true; postingLength = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.InstateCategoryTable _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.InstateCategoryTable _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_posting() { return _raw_posting; }
        public void set_raw_Posting(byte[] _v) { _dirty = true; _raw_posting = _v; }
    }
    public static class InstateCategoryTable extends KaitaiStruct.ReadWrite {
        public static InstateCategoryTable fromFile(String fileName) throws IOException {
            return new InstateCategoryTable(new ByteBufferKaitaiStream(fileName));
        }
        public InstateCategoryTable() {
            this(null, null, null);
        }

        public InstateCategoryTable(KaitaiStream _io) {
            this(_io, null, null);
        }

        public InstateCategoryTable(KaitaiStream _io, PoiSpellerIndex.InstateStateRow _parent) {
            this(_io, _parent, null);
        }

        public InstateCategoryTable(KaitaiStream _io, PoiSpellerIndex.InstateStateRow _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.entries = new ArrayList<InstateCategoryEntry>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    InstateCategoryEntry _t_entries = new InstateCategoryEntry(this._io, this, _root);
                    try {
                        _t_entries._read();
                    } finally {
                        this.entries.add(_t_entries);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.entries.size(); i++) {
                this.entries.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.entries.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<InstateCategoryEntry> entries;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.InstateStateRow _parent;
        public List<InstateCategoryEntry> entries() { return entries; }
        public void setEntries(List<InstateCategoryEntry> _v) { _dirty = true; entries = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.InstateStateRow _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.InstateStateRow _v) { _dirty = true; _parent = _v; }
    }
    public static class InstateDirectoryBody extends KaitaiStruct.ReadWrite {
        public static InstateDirectoryBody fromFile(String fileName) throws IOException {
            return new InstateDirectoryBody(new ByteBufferKaitaiStream(fileName));
        }
        public InstateDirectoryBody() {
            this(null, null, null);
        }

        public InstateDirectoryBody(KaitaiStream _io) {
            this(_io, null, null);
        }

        public InstateDirectoryBody(KaitaiStream _io, PoiSpellerIndex.InstateDirectoryHeader _parent) {
            this(_io, _parent, null);
        }

        public InstateDirectoryBody(KaitaiStream _io, PoiSpellerIndex.InstateDirectoryHeader _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.countryCount = this._io.readU4le();
            this.countries = new ArrayList<InstateTagCount>();
            for (int i = 0; i < countryCount(); i++) {
                InstateTagCount _t_countries = new InstateTagCount(this._io, this, _root);
                try {
                    _t_countries._read();
                } finally {
                    this.countries.add(_t_countries);
                }
            }
            this.languagesByCountry = new ArrayList<InstateLanguageGroup>();
            for (int i = 0; i < countryCount(); i++) {
                InstateLanguageGroup _t_languagesByCountry = new InstateLanguageGroup(this._io, this, _root, countries().get(((Number) (i)).intValue()).childCount());
                try {
                    _t_languagesByCountry._read();
                } finally {
                    this.languagesByCountry.add(_t_languagesByCountry);
                }
            }
            this.states = new ArrayList<InstateStateRow>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    InstateStateRow _t_states = new InstateStateRow(this._io, this, _root);
                    try {
                        _t_states._read();
                    } finally {
                        this.states.add(_t_states);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.countries.size(); i++) {
                this.countries.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.languagesByCountry.size(); i++) {
                this.languagesByCountry.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.states.size(); i++) {
                this.states.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.countryCount);
            for (int i = 0; i < this.countries.size(); i++) {
                this.countries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.languagesByCountry.size(); i++) {
                this.languagesByCountry.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.states.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("states", 0, this._io.size() - this._io.pos());
                this.states.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("states", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (this.countries.size() != countryCount())
                throw new ConsistencyError("countries", countryCount(), this.countries.size());
            for (int i = 0; i < this.countries.size(); i++) {
                if (!Objects.equals(this.countries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("countries", _root(), this.countries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.countries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("countries", this, this.countries.get(((Number) (i)).intValue())._parent());
            }
            if (this.languagesByCountry.size() != countryCount())
                throw new ConsistencyError("languages_by_country", countryCount(), this.languagesByCountry.size());
            for (int i = 0; i < this.languagesByCountry.size(); i++) {
                if (!Objects.equals(this.languagesByCountry.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("languages_by_country", _root(), this.languagesByCountry.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.languagesByCountry.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("languages_by_country", this, this.languagesByCountry.get(((Number) (i)).intValue())._parent());
                if (this.languagesByCountry.get(((Number) (i)).intValue()).langCount() != countries().get(((Number) (i)).intValue()).childCount())
                    throw new ConsistencyError("languages_by_country", countries().get(((Number) (i)).intValue()).childCount(), this.languagesByCountry.get(((Number) (i)).intValue()).langCount());
            }
            for (int i = 0; i < this.states.size(); i++) {
                if (!Objects.equals(this.states.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("states", _root(), this.states.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.states.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("states", this, this.states.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private long countryCount;
        private List<InstateTagCount> countries;
        private List<InstateLanguageGroup> languagesByCountry;
        private List<InstateStateRow> states;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.InstateDirectoryHeader _parent;
        public long countryCount() { return countryCount; }
        public void setCountryCount(long _v) { _dirty = true; countryCount = _v; }
        public List<InstateTagCount> countries() { return countries; }
        public void setCountries(List<InstateTagCount> _v) { _dirty = true; countries = _v; }
        public List<InstateLanguageGroup> languagesByCountry() { return languagesByCountry; }
        public void setLanguagesByCountry(List<InstateLanguageGroup> _v) { _dirty = true; languagesByCountry = _v; }

        /**
         * Flat sequence of state rows in (country, language) order filling the remainder of remaining_dir_bytes.
         */
        public List<InstateStateRow> states() { return states; }
        public void setStates(List<InstateStateRow> _v) { _dirty = true; states = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.InstateDirectoryHeader _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.InstateDirectoryHeader _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Logical stream prefix of poi_in_state_speller_*.index (0x104579d0), parsed from
     * the reassembled decompressed stream starting at logical offset 0.
     * Formally structures the entire remaining_dir_bytes block (countries, grouped
     * languages, and state rows) and links each state row to its category table.
     */
    public static class InstateDirectoryHeader extends KaitaiStruct.ReadWrite {
        public static InstateDirectoryHeader fromFile(String fileName) throws IOException {
            return new InstateDirectoryHeader(new ByteBufferKaitaiStream(fileName));
        }
        public InstateDirectoryHeader() {
            this(null, null, null);
        }

        public InstateDirectoryHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public InstateDirectoryHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public InstateDirectoryHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.remainingDirBytes = this._io.readU4le();
            this._raw_body = this._io.readBytes(remainingDirBytes());
            KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
            this.body = new InstateDirectoryBody(_io__raw_body, this, _root);
            this.body._read();
            _dirty = false;
        }

        public void _fetchInstances() {
            this.body._fetchInstances();
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.remainingDirBytes);
            final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(remainingDirBytes());
            this._io.addChildStream(_io__raw_body);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (remainingDirBytes()));
                final InstateDirectoryHeader _this = this;
                _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_body = _io__raw_body.toByteArray();
                        if (_this._raw_body.length != remainingDirBytes())
                            throw new ConsistencyError("raw(body)", remainingDirBytes(), _this._raw_body.length);
                        parent.writeBytes(_this._raw_body);
                    }
                });
            }
            this.body._write_Seq(_io__raw_body);
        }

        public void _check() {
            if (!Objects.equals(this.body._root(), _root()))
                throw new ConsistencyError("body", _root(), this.body._root());
            if (!Objects.equals(this.body._parent(), this))
                throw new ConsistencyError("body", this, this.body._parent());
            _dirty = false;
        }
        private List<InstateTagCount> countries;
        public List<InstateTagCount> countries() {
            if (this.countries != null)
                return this.countries;
            this.countries = body().countries();
            return this.countries;
        }
        public void _invalidateCountries() { this.countries = null; }
        private Long countryCount;
        public Long countryCount() {
            if (this.countryCount != null)
                return this.countryCount;
            this.countryCount = ((Number) (body().countryCount())).longValue();
            return this.countryCount;
        }
        public void _invalidateCountryCount() { this.countryCount = null; }
        private List<InstateLanguageGroup> languagesByCountry;
        public List<InstateLanguageGroup> languagesByCountry() {
            if (this.languagesByCountry != null)
                return this.languagesByCountry;
            this.languagesByCountry = body().languagesByCountry();
            return this.languagesByCountry;
        }
        public void _invalidateLanguagesByCountry() { this.languagesByCountry = null; }
        private List<InstateStateRow> states;
        public List<InstateStateRow> states() {
            if (this.states != null)
                return this.states;
            this.states = body().states();
            return this.states;
        }
        public void _invalidateStates() { this.states = null; }
        private long remainingDirBytes;
        private InstateDirectoryBody body;
        private PoiSpellerIndex _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_body;

        /**
         * Byte size of the country + language + state directory excluding this 4-byte length word (A4 14340, A12 14412, K8 684).
         */
        public long remainingDirBytes() { return remainingDirBytes; }
        public void setRemainingDirBytes(long _v) { _dirty = true; remainingDirBytes = _v; }
        public InstateDirectoryBody body() { return body; }
        public void setBody(InstateDirectoryBody _v) { _dirty = true; body = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    public static class InstateLanguageGroup extends KaitaiStruct.ReadWrite {
        public InstateLanguageGroup(long langCount) {
            this(null, null, null, langCount);
        }

        public InstateLanguageGroup(KaitaiStream _io, long langCount) {
            this(_io, null, null, langCount);
        }

        public InstateLanguageGroup(KaitaiStream _io, PoiSpellerIndex.InstateDirectoryBody _parent, long langCount) {
            this(_io, _parent, null, langCount);
        }

        public InstateLanguageGroup(KaitaiStream _io, PoiSpellerIndex.InstateDirectoryBody _parent, PoiSpellerIndex _root, long langCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.langCount = langCount;
        }
        public void _read() {
            this.languages = new ArrayList<InstateTagCount>();
            for (int i = 0; i < langCount(); i++) {
                InstateTagCount _t_languages = new InstateTagCount(this._io, this, _root);
                try {
                    _t_languages._read();
                } finally {
                    this.languages.add(_t_languages);
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.languages.size(); i++) {
                this.languages.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.languages.size(); i++) {
                this.languages.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.languages.size() != langCount())
                throw new ConsistencyError("languages", langCount(), this.languages.size());
            for (int i = 0; i < this.languages.size(); i++) {
                if (!Objects.equals(this.languages.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("languages", _root(), this.languages.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.languages.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("languages", this, this.languages.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<InstateTagCount> languages;
        private long langCount;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.InstateDirectoryBody _parent;
        public List<InstateTagCount> languages() { return languages; }
        public void setLanguages(List<InstateTagCount> _v) { _dirty = true; languages = _v; }
        public long langCount() { return langCount; }
        public void setLangCount(long _v) { _dirty = true; langCount = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.InstateDirectoryBody _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.InstateDirectoryBody _v) { _dirty = true; _parent = _v; }
    }
    public static class InstateStateRow extends KaitaiStruct.ReadWrite {
        public static InstateStateRow fromFile(String fileName) throws IOException {
            return new InstateStateRow(new ByteBufferKaitaiStream(fileName));
        }
        public InstateStateRow() {
            this(null, null, null);
        }

        public InstateStateRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public InstateStateRow(KaitaiStream _io, PoiSpellerIndex.InstateDirectoryBody _parent) {
            this(_io, _parent, null);
        }

        public InstateStateRow(KaitaiStream _io, PoiSpellerIndex.InstateDirectoryBody _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.stateCode = new String(KaitaiStream.bytesTerminate(this._io.readBytes(64), (byte) 0, false), StandardCharsets.US_ASCII);
            this.tableOffset = this._io.readU4le();
            this.tableLength = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            categories();
            if (this.categories != null) {
                this.categories._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteCategories = _enabledCategories;
            this._io.writeBytesLimit((this.stateCode).getBytes(Charset.forName("ASCII")), 64, (byte) 0, (byte) 0);
            this._io.writeU4le(this.tableOffset);
            this._io.writeU4le(this.tableLength);
        }

        public void _check() {
            if ((this.stateCode).getBytes(Charset.forName("ASCII")).length > 64)
                throw new ConsistencyError("state_code", 64, (this.stateCode).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.stateCode).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("state_code", -1, KaitaiStream.byteArrayIndexOf((this.stateCode).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (_enabledCategories) {
                if (tableLength() > 0) {
                    if (!Objects.equals(this.categories._root(), _root()))
                        throw new ConsistencyError("categories", _root(), this.categories._root());
                    if (!Objects.equals(this.categories._parent(), this))
                        throw new ConsistencyError("categories", this, this.categories._parent());
                }
            }
            _dirty = false;
        }
        private InstateCategoryTable categories;
        private boolean _shouldWriteCategories = false;
        private boolean _enabledCategories = true;
        public InstateCategoryTable categories() {
            if (_shouldWriteCategories)
                _writeCategories();
            if (this.categories != null)
                return this.categories;
            if (!_enabledCategories)
                return null;
            if (tableLength() > 0) {
                KaitaiStream io = _parent()._parent()._io();
                long _pos = io.pos();
                io.seek(tableOffset());
                this._raw_categories = io.readBytes(tableLength());
                KaitaiStream _io__raw_categories = new ByteBufferKaitaiStream(this._raw_categories);
                this.categories = new InstateCategoryTable(_io__raw_categories, this, _root);
                this.categories._read();
                io.seek(_pos);
            }
            return this.categories;
        }
        public void setCategories(InstateCategoryTable _v) { _dirty = true; categories = _v; }
        public void setCategories_Enabled(boolean _v) { _dirty = true; _enabledCategories = _v; }

        private void _writeCategories() {
            _shouldWriteCategories = false;
            if (tableLength() > 0) {
                KaitaiStream io = _parent()._parent()._io();
                long _pos = io.pos();
                io.seek(tableOffset());
                final KaitaiStream _io__raw_categories = new ByteBufferKaitaiStream(tableLength());
                io.addChildStream(_io__raw_categories);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (tableLength()));
                    final InstateStateRow _this = this;
                    _io__raw_categories.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_categories = _io__raw_categories.toByteArray();
                            if (_this._raw_categories.length != tableLength())
                                throw new ConsistencyError("raw(categories)", tableLength(), _this._raw_categories.length);
                            parent.writeBytes(_this._raw_categories);
                        }
                    });
                }
                this.categories._write_Seq(_io__raw_categories);
                io.seek(_pos);
            }
        }
        private String stateCode;
        private long tableOffset;
        private long tableLength;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.InstateDirectoryBody _parent;
        private byte[] _raw_categories;
        public String stateCode() { return stateCode; }
        public void setStateCode(String _v) { _dirty = true; stateCode = _v; }

        /**
         * Logical byte offset of this state's category table.
         */
        public long tableOffset() { return tableOffset; }
        public void setTableOffset(long _v) { _dirty = true; tableOffset = _v; }

        /**
         * Byte length of this state's category table (multiple of 12).
         */
        public long tableLength() { return tableLength; }
        public void setTableLength(long _v) { _dirty = true; tableLength = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.InstateDirectoryBody _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.InstateDirectoryBody _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_categories() { return _raw_categories; }
        public void set_raw_Categories(byte[] _v) { _dirty = true; _raw_categories = _v; }
    }
    public static class InstateTagCount extends KaitaiStruct.ReadWrite {
        public static InstateTagCount fromFile(String fileName) throws IOException {
            return new InstateTagCount(new ByteBufferKaitaiStream(fileName));
        }
        public InstateTagCount() {
            this(null, null, null);
        }

        public InstateTagCount(KaitaiStream _io) {
            this(_io, null, null);
        }

        public InstateTagCount(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public InstateTagCount(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.tag = new String(KaitaiStream.bytesTerminate(this._io.readBytes(4), (byte) 0, false), StandardCharsets.US_ASCII);
            this.childCount = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.tag).getBytes(Charset.forName("ASCII")), 4, (byte) 0, (byte) 0);
            this._io.writeU4le(this.childCount);
        }

        public void _check() {
            if ((this.tag).getBytes(Charset.forName("ASCII")).length > 4)
                throw new ConsistencyError("tag", 4, (this.tag).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.tag).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("tag", -1, KaitaiStream.byteArrayIndexOf((this.tag).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String tag;
        private long childCount;
        private PoiSpellerIndex _root;
        private KaitaiStruct.ReadWrite _parent;
        public String tag() { return tag; }
        public void setTag(String _v) { _dirty = true; tag = _v; }
        public long childCount() { return childCount; }
        public void setChildCount(long _v) { _dirty = true; childCount = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Logical stream prefix of poi_near_by_speller_*.index [0, 64) preceding the first trie root.
     * Spatial root descriptors `(nearby_root_offset, nearby_root_length)` are stored externally in
     * `Data/tmdb/{ENG,FRE,LLT,SPA}/*.tmdb` (`tmdb_container.locale_spatial_record`) and address
     * `speller_trie_block(true)` blocks (starting at byte 64) inside this logical stream.
     */
    public static class NearbyLogicalHeader extends KaitaiStruct.ReadWrite {
        public static NearbyLogicalHeader fromFile(String fileName) throws IOException {
            return new NearbyLogicalHeader(new ByteBufferKaitaiStream(fileName));
        }
        public NearbyLogicalHeader() {
            this(null, null, null);
        }

        public NearbyLogicalHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public NearbyLogicalHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public NearbyLogicalHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.version = new String(KaitaiStream.bytesTerminate(this._io.readBytes(64), (byte) 0, false), StandardCharsets.US_ASCII);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeBytesLimit((this.version).getBytes(Charset.forName("ASCII")), 64, (byte) 0, (byte) 0);
        }

        public void _check() {
            if ((this.version).getBytes(Charset.forName("ASCII")).length > 64)
                throw new ConsistencyError("version", 64, (this.version).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.version).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("version", -1, KaitaiStream.byteArrayIndexOf((this.version).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            _dirty = false;
        }
        private String version;
        private PoiSpellerIndex _root;
        private KaitaiStruct.ReadWrite _parent;

        /**
         * Eleven-digit ASCII release tag NUL-padded to 64 bytes (A4 20120807011, A12 20210311071, K8 20210602001).
         */
        public String version() { return version; }
        public void setVersion(String _v) { _dirty = true; version = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * 16-byte result payload emitted by nearby speller nodes (0x1045cee4, 0x1045be7c,
     * 0x1045bf48, 0x1045bd2c, and constructor 0x10452a50).
     */
    public static class NearbyResultRecord extends KaitaiStruct.ReadWrite {
        public static NearbyResultRecord fromFile(String fileName) throws IOException {
            return new NearbyResultRecord(new ByteBufferKaitaiStream(fileName));
        }
        public NearbyResultRecord() {
            this(null, null, null);
        }

        public NearbyResultRecord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public NearbyResultRecord(KaitaiStream _io, PoiSpellerIndex.SpellerTrieNode _parent) {
            this(_io, _parent, null);
        }

        public NearbyResultRecord(KaitaiStream _io, PoiSpellerIndex.SpellerTrieNode _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.poiKey = this._io.readU4le();
            this.lonMicro = this._io.readS4le();
            this.latMicro = this._io.readS4le();
            this.reservedZero = this._io.readU1();
            this.trailingPadding = this._io.readBytes(3);
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.poiKey);
            this._io.writeS4le(this.lonMicro);
            this._io.writeS4le(this.latMicro);
            this._io.writeU1(this.reservedZero);
            this._io.writeBytes(this.trailingPadding);
        }

        public void _check() {
            if (this.trailingPadding.length != 3)
                throw new ConsistencyError("trailing_padding", 3, this.trailingPadding.length);
            _dirty = false;
        }
        private long poiKey;
        private int lonMicro;
        private int latMicro;
        private int reservedZero;
        private byte[] trailingPadding;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.SpellerTrieNode _parent;

        /**
         * POI master record key in the same-card `poi_data_*.tmdb` `SpatialIndexTwoLevel` namespace.
         */
        public long poiKey() { return poiKey; }
        public void setPoiKey(long _v) { _dirty = true; poiKey = _v; }

        /**
         * Longitude in microdegrees (1e-6 deg).
         */
        public int lonMicro() { return lonMicro; }
        public void setLonMicro(int _v) { _dirty = true; lonMicro = _v; }

        /**
         * Latitude in microdegrees (1e-6 deg).
         */
        public int latMicro() { return latMicro; }
        public void setLatMicro(int _v) { _dirty = true; latMicro = _v; }

        /**
         * Constant 0 in stock archives; explicitly cleared by 0x10452a50 (`strb r2, [r0,
         */
        public int reservedZero() { return reservedZero; }
        public void setReservedZero(int _v) { _dirty = true; reservedZero = _v; }

        /**
         * Three uninitialized/unread padding bytes at offsets 13..15 (untouched by 0x10452a50).
         */
        public byte[] trailingPadding() { return trailingPadding; }
        public void setTrailingPadding(byte[] _v) { _dirty = true; trailingPadding = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.SpellerTrieNode _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.SpellerTrieNode _v) { _dirty = true; _parent = _v; }
    }
    public static class PageSlice extends KaitaiStruct.ReadWrite {
        public PageSlice(int idx) {
            this(null, null, null, idx);
        }

        public PageSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public PageSlice(KaitaiStream _io, PoiSpellerIndex _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public PageSlice(KaitaiStream _io, PoiSpellerIndex _parent, PoiSpellerIndex _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            compressedBytes();
            if (this.compressedBytes != null) {
            }
            decompressedBytes();
            if (this.decompressedBytes != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteCompressedBytes = _enabledCompressedBytes;
            _shouldWriteDecompressedBytes = _enabledDecompressedBytes;
        }

        public void _check() {
            if (_enabledCompressedBytes) {
                if (this.compressedBytes.length != compressedSize())
                    throw new ConsistencyError("compressed_bytes", compressedSize(), this.compressedBytes.length);
            }
            if (_enabledDecompressedBytes) {
            }
            _dirty = false;
        }
        private byte[] compressedBytes;
        private boolean _shouldWriteCompressedBytes = false;
        private boolean _enabledCompressedBytes = true;
        public byte[] compressedBytes() {
            if (_shouldWriteCompressedBytes)
                _writeCompressedBytes();
            if (this.compressedBytes != null)
                return this.compressedBytes;
            if (!_enabledCompressedBytes)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this.compressedBytes = io.readBytes(compressedSize());
            io.seek(_pos);
            return this.compressedBytes;
        }
        public void setCompressedBytes(byte[] _v) { _dirty = true; compressedBytes = _v; }
        public void setCompressedBytes_Enabled(boolean _v) { _dirty = true; _enabledCompressedBytes = _v; }

        private void _writeCompressedBytes() {
            _shouldWriteCompressedBytes = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            io.writeBytes(this.compressedBytes);
            io.seek(_pos);
        }
        private Integer compressedSize;
        public Integer compressedSize() {
            if (this.compressedSize != null)
                return this.compressedSize;
            this.compressedSize = ((Number) (endOff() - startOff())).intValue();
            return this.compressedSize;
        }
        public void _invalidateCompressedSize() { this.compressedSize = null; }
        private byte[] decompressedBytes;
        private boolean _shouldWriteDecompressedBytes = false;
        private boolean _enabledDecompressedBytes = true;
        public byte[] decompressedBytes() {
            if (_shouldWriteDecompressedBytes)
                _writeDecompressedBytes();
            if (this.decompressedBytes != null)
                return this.decompressedBytes;
            if (!_enabledDecompressedBytes)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_decompressedBytes = io.readBytes(compressedSize());
            this.decompressedBytes = KaitaiStream.processZlib(this._raw_decompressedBytes);
            io.seek(_pos);
            return this.decompressedBytes;
        }
        public void setDecompressedBytes(byte[] _v) { _dirty = true; decompressedBytes = _v; }
        public void setDecompressedBytes_Enabled(boolean _v) { _dirty = true; _enabledDecompressedBytes = _v; }

        private void _writeDecompressedBytes() {
            _shouldWriteDecompressedBytes = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(startOff());
            this._raw_decompressedBytes = KaitaiStream.unprocessZlib(this.decompressedBytes);
            if (this._raw_decompressedBytes.length != compressedSize())
                throw new ConsistencyError("decompressed_bytes", compressedSize(), this._raw_decompressedBytes.length);
            io.writeBytes(this._raw_decompressedBytes);
            io.seek(_pos);
        }
        private Integer endOff;
        public Integer endOff() {
            if (this.endOff != null)
                return this.endOff;
            this.endOff = ((Number) (((Number) (_parent().rawPageOffsets().get(((Number) (idx() + 1)).intValue()))).longValue() + _parent().offsetBase())).intValue();
            return this.endOff;
        }
        public void _invalidateEndOff() { this.endOff = null; }
        private Integer startOff;
        public Integer startOff() {
            if (this.startOff != null)
                return this.startOff;
            this.startOff = ((Number) (((Number) (_parent().rawPageOffsets().get(((Number) (idx())).intValue()))).longValue() + _parent().offsetBase())).intValue();
            return this.startOff;
        }
        public void _invalidateStartOff() { this.startOff = null; }
        private int idx;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex _parent;
        private byte[] _raw_decompressedBytes;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_decompressedBytes() { return _raw_decompressedBytes; }
        public void set_raw_DecompressedBytes(byte[] _v) { _dirty = true; _raw_decompressedBytes = _v; }
    }

    /**
     * Logical stream prefix of poi_phone_name_speller_nauc.index [0, 72) read by 0x1041d06c.
     */
    public static class PhoneLogicalHeader extends KaitaiStruct.ReadWrite {
        public static PhoneLogicalHeader fromFile(String fileName) throws IOException {
            return new PhoneLogicalHeader(new ByteBufferKaitaiStream(fileName));
        }
        public PhoneLogicalHeader() {
            this(null, null, null);
        }

        public PhoneLogicalHeader(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PhoneLogicalHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public PhoneLogicalHeader(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.releaseTag = new String(this._io.readBytes(10), StandardCharsets.US_ASCII);
            this.label = new String(KaitaiStream.bytesTerminate(this._io.readBytes(50), (byte) 0, false), StandardCharsets.US_ASCII);
            this.reservedOne = this._io.readU4le();
            this.rootOffset = this._io.readU4le();
            this.rootLength = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            rootTrie();
            if (this.rootTrie != null) {
                this.rootTrie._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteRootTrie = _enabledRootTrie;
            this._io.writeBytes((this.releaseTag).getBytes(Charset.forName("ASCII")));
            this._io.writeBytesLimit((this.label).getBytes(Charset.forName("ASCII")), 50, (byte) 0, (byte) 0);
            this._io.writeU4le(this.reservedOne);
            this._io.writeU4le(this.rootOffset);
            this._io.writeU4le(this.rootLength);
        }

        public void _check() {
            if ((this.releaseTag).getBytes(Charset.forName("ASCII")).length != 10)
                throw new ConsistencyError("release_tag", 10, (this.releaseTag).getBytes(Charset.forName("ASCII")).length);
            if ((this.label).getBytes(Charset.forName("ASCII")).length > 50)
                throw new ConsistencyError("label", 50, (this.label).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.label).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("label", -1, KaitaiStream.byteArrayIndexOf((this.label).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (_enabledRootTrie) {
                if (rootLength() > 0) {
                    if (!Objects.equals(this.rootTrie._root(), _root()))
                        throw new ConsistencyError("root_trie", _root(), this.rootTrie._root());
                    if (!Objects.equals(this.rootTrie._parent(), this))
                        throw new ConsistencyError("root_trie", this, this.rootTrie._parent());
                    if (this.rootTrie.isNearby() != false)
                        throw new ConsistencyError("root_trie", false, this.rootTrie.isNearby());
                }
            }
            _dirty = false;
        }
        private SpellerTrieBlock rootTrie;
        private boolean _shouldWriteRootTrie = false;
        private boolean _enabledRootTrie = true;

        /**
         * Resident root speller trie block at [root_offset, root_offset + root_length) in the logical stream.
         */
        public SpellerTrieBlock rootTrie() {
            if (_shouldWriteRootTrie)
                _writeRootTrie();
            if (this.rootTrie != null)
                return this.rootTrie;
            if (!_enabledRootTrie)
                return null;
            if (rootLength() > 0) {
                KaitaiStream io = _io();
                long _pos = io.pos();
                io.seek(rootOffset());
                this._raw_rootTrie = io.readBytes(rootLength());
                KaitaiStream _io__raw_rootTrie = new ByteBufferKaitaiStream(this._raw_rootTrie);
                this.rootTrie = new SpellerTrieBlock(_io__raw_rootTrie, this, _root, false);
                this.rootTrie._read();
                io.seek(_pos);
            }
            return this.rootTrie;
        }
        public void setRootTrie(SpellerTrieBlock _v) { _dirty = true; rootTrie = _v; }
        public void setRootTrie_Enabled(boolean _v) { _dirty = true; _enabledRootTrie = _v; }

        private void _writeRootTrie() {
            _shouldWriteRootTrie = false;
            if (rootLength() > 0) {
                KaitaiStream io = _io();
                long _pos = io.pos();
                io.seek(rootOffset());
                final KaitaiStream _io__raw_rootTrie = new ByteBufferKaitaiStream(rootLength());
                io.addChildStream(_io__raw_rootTrie);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (rootLength()));
                    final PhoneLogicalHeader _this = this;
                    _io__raw_rootTrie.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_rootTrie = _io__raw_rootTrie.toByteArray();
                            if (_this._raw_rootTrie.length != rootLength())
                                throw new ConsistencyError("raw(root_trie)", rootLength(), _this._raw_rootTrie.length);
                            parent.writeBytes(_this._raw_rootTrie);
                        }
                    });
                }
                this.rootTrie._write_Seq(_io__raw_rootTrie);
                io.seek(_pos);
            }
        }
        private String releaseTag;
        private String label;
        private long reservedOne;
        private long rootOffset;
        private long rootLength;
        private PoiSpellerIndex _root;
        private KaitaiStruct.ReadWrite _parent;
        private byte[] _raw_rootTrie;

        /**
         * Ten-digit ASCII release tag (A4 2012080701, A12 2021031108).
         */
        public String releaseTag() { return releaseTag; }
        public void setReleaseTag(String _v) { _dirty = true; releaseTag = _v; }

        /**
         * ASCII "Phone Number Version" NUL-padded to 50 bytes.
         */
        public String label() { return label; }
        public void setLabel(String _v) { _dirty = true; label = _v; }

        /**
         * Stock value 1 (seeked past by 0x1041d06c).
         */
        public long reservedOne() { return reservedOne; }
        public void setReservedOne(long _v) { _dirty = true; reservedOne = _v; }

        /**
         * Logical byte offset of resident trie root (stock 72).
         */
        public long rootOffset() { return rootOffset; }
        public void setRootOffset(long _v) { _dirty = true; rootOffset = _v; }

        /**
         * Logical byte length of resident trie root (A4 7814, A12 8003).
         */
        public long rootLength() { return rootLength; }
        public void setRootLength(long _v) { _dirty = true; rootLength = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_rootTrie() { return _raw_rootTrie; }
        public void set_raw_RootTrie(byte[] _v) { _dirty = true; _raw_rootTrie = _v; }
    }

    /**
     * Contiguous sequence of `speller_vlq_u4` symbol IDs referencing `poi_*.dict` (0x1045303c).
     */
    public static class SpellerLabel extends KaitaiStruct.ReadWrite {
        public static SpellerLabel fromFile(String fileName) throws IOException {
            return new SpellerLabel(new ByteBufferKaitaiStream(fileName));
        }
        public SpellerLabel() {
            this(null, null, null);
        }

        public SpellerLabel(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpellerLabel(KaitaiStream _io, PoiSpellerIndex.SpellerTrieNode _parent) {
            this(_io, _parent, null);
        }

        public SpellerLabel(KaitaiStream _io, PoiSpellerIndex.SpellerTrieNode _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.symbols = new ArrayList<SpellerVlqU4>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    SpellerVlqU4 _t_symbols = new SpellerVlqU4(this._io, this, _root);
                    try {
                        _t_symbols._read();
                    } finally {
                        this.symbols.add(_t_symbols);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.symbols.size(); i++) {
                this.symbols.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.symbols.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("symbols", 0, this._io.size() - this._io.pos());
                this.symbols.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("symbols", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.symbols.size(); i++) {
                if (!Objects.equals(this.symbols.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("symbols", _root(), this.symbols.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.symbols.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("symbols", this, this.symbols.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<SpellerVlqU4> symbols;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.SpellerTrieNode _parent;
        public List<SpellerVlqU4> symbols() { return symbols; }
        public void setSymbols(List<SpellerVlqU4> _v) { _dirty = true; symbols = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.SpellerTrieNode _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.SpellerTrieNode _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Contiguous trie block (resident root or linked descendant block) in any of the three
     * POI speller archives (`is_nearby == false` for 4-byte `poi_key` results in instate and
     * phone; `is_nearby == true` for 16-byte `nearby_result_record` results in nearby).
     * Linked child blocks reside at `[current_block_end + child_block_rel_offset,
     * current_block_end + child_block_rel_offset + child_block_length)`.
     */
    public static class SpellerTrieBlock extends KaitaiStruct.ReadWrite {
        public SpellerTrieBlock(boolean isNearby) {
            this(null, null, null, isNearby);
        }

        public SpellerTrieBlock(KaitaiStream _io, boolean isNearby) {
            this(_io, null, null, isNearby);
        }

        public SpellerTrieBlock(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, boolean isNearby) {
            this(_io, _parent, null, isNearby);
        }

        public SpellerTrieBlock(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpellerIndex _root, boolean isNearby) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.isNearby = isNearby;
        }
        public void _read() {
            this.nodes = new ArrayList<SpellerTrieNode>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    SpellerTrieNode _t_nodes = new SpellerTrieNode(this._io, this, _root);
                    try {
                        _t_nodes._read();
                    } finally {
                        this.nodes.add(_t_nodes);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.nodes.size(); i++) {
                this.nodes.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.nodes.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("nodes", 0, this._io.size() - this._io.pos());
                this.nodes.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("nodes", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.nodes.size(); i++) {
                if (!Objects.equals(this.nodes.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("nodes", _root(), this.nodes.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.nodes.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("nodes", this, this.nodes.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<SpellerTrieNode> nodes;
        private boolean isNearby;
        private PoiSpellerIndex _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<SpellerTrieNode> nodes() { return nodes; }
        public void setNodes(List<SpellerTrieNode> _v) { _dirty = true; nodes = _v; }
        public boolean isNearby() { return isNearby; }
        public void setIsNearby(boolean _v) { _dirty = true; isNearby = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Single trie node parsed by 0x10417a60 / 0x10414480 (instate, phone) and
     * 0x1045cee4 / 0x10459f94 (nearby), walked by 0x10419d6c / 0x1045d12c.
     */
    public static class SpellerTrieNode extends KaitaiStruct.ReadWrite {
        public static SpellerTrieNode fromFile(String fileName) throws IOException {
            return new SpellerTrieNode(new ByteBufferKaitaiStream(fileName));
        }
        public SpellerTrieNode() {
            this(null, null, null);
        }

        public SpellerTrieNode(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpellerTrieNode(KaitaiStream _io, PoiSpellerIndex.SpellerTrieBlock _parent) {
            this(_io, _parent, null);
        }

        public SpellerTrieNode(KaitaiStream _io, PoiSpellerIndex.SpellerTrieBlock _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.labelLen = this._io.readU1();
            this._raw_label = this._io.readBytes(labelLen());
            KaitaiStream _io__raw_label = new ByteBufferKaitaiStream(this._raw_label);
            this.label = new SpellerLabel(_io__raw_label, this, _root);
            this.label._read();
            this.flags = this._io.readU1();
            if ((flags() & 2) != 0) {
                this.childBlockRelOffset = new SpellerVlqU4(this._io, this, _root);
                this.childBlockRelOffset._read();
            }
            if ((flags() & 2) != 0) {
                this.childBlockLength = new SpellerVlqU4(this._io, this, _root);
                this.childBlockLength._read();
            }
            if ((flags() & 16) != 0) {
                this.primaryCount = new SpellerVlqU4(this._io, this, _root);
                this.primaryCount._read();
            }
            if ( (((flags() & 16) != 0) && (!(_parent().isNearby()))) ) {
                this.primaryKeys = new ArrayList<Long>();
                for (int i = 0; i < primaryCount().value(); i++) {
                    this.primaryKeys.add(this._io.readU4le());
                }
            }
            if ( (((flags() & 16) != 0) && (_parent().isNearby())) ) {
                this.primaryNearby = new ArrayList<NearbyResultRecord>();
                for (int i = 0; i < primaryCount().value(); i++) {
                    NearbyResultRecord _t_primaryNearby = new NearbyResultRecord(this._io, this, _root);
                    try {
                        _t_primaryNearby._read();
                    } finally {
                        this.primaryNearby.add(_t_primaryNearby);
                    }
                }
            }
            if ((flags() & 8) != 0) {
                this.secondaryCount = new SpellerVlqU4(this._io, this, _root);
                this.secondaryCount._read();
            }
            if ( (((flags() & 8) != 0) && (!(_parent().isNearby()))) ) {
                this.secondaryKeys = new ArrayList<Long>();
                for (int i = 0; i < secondaryCount().value(); i++) {
                    this.secondaryKeys.add(this._io.readU4le());
                }
            }
            if ( (((flags() & 8) != 0) && (_parent().isNearby())) ) {
                this.secondaryNearby = new ArrayList<NearbyResultRecord>();
                for (int i = 0; i < secondaryCount().value(); i++) {
                    NearbyResultRecord _t_secondaryNearby = new NearbyResultRecord(this._io, this, _root);
                    try {
                        _t_secondaryNearby._read();
                    } finally {
                        this.secondaryNearby.add(_t_secondaryNearby);
                    }
                }
            }
            if ((flags() & 2) != 0) {
                this.linkedPrimaryTotal = new SpellerVlqU4(this._io, this, _root);
                this.linkedPrimaryTotal._read();
            }
            if ((flags() & 2) != 0) {
                this.linkedSecondaryTotal = new SpellerVlqU4(this._io, this, _root);
                this.linkedSecondaryTotal._read();
            }
            if ((flags() & 2) != 0) {
                this.linkedPostingNodeTotal = new SpellerVlqU4(this._io, this, _root);
                this.linkedPostingNodeTotal._read();
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            this.label._fetchInstances();
            if ((flags() & 2) != 0) {
                this.childBlockRelOffset._fetchInstances();
            }
            if ((flags() & 2) != 0) {
                this.childBlockLength._fetchInstances();
            }
            if ((flags() & 16) != 0) {
                this.primaryCount._fetchInstances();
            }
            if ( (((flags() & 16) != 0) && (!(_parent().isNearby()))) ) {
                for (int i = 0; i < this.primaryKeys.size(); i++) {
                }
            }
            if ( (((flags() & 16) != 0) && (_parent().isNearby())) ) {
                for (int i = 0; i < this.primaryNearby.size(); i++) {
                    this.primaryNearby.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if ((flags() & 8) != 0) {
                this.secondaryCount._fetchInstances();
            }
            if ( (((flags() & 8) != 0) && (!(_parent().isNearby()))) ) {
                for (int i = 0; i < this.secondaryKeys.size(); i++) {
                }
            }
            if ( (((flags() & 8) != 0) && (_parent().isNearby())) ) {
                for (int i = 0; i < this.secondaryNearby.size(); i++) {
                    this.secondaryNearby.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
            if ((flags() & 2) != 0) {
                this.linkedPrimaryTotal._fetchInstances();
            }
            if ((flags() & 2) != 0) {
                this.linkedSecondaryTotal._fetchInstances();
            }
            if ((flags() & 2) != 0) {
                this.linkedPostingNodeTotal._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.labelLen);
            final KaitaiStream _io__raw_label = new ByteBufferKaitaiStream(labelLen());
            this._io.addChildStream(_io__raw_label);
            {
                long _pos2 = this._io.pos();
                this._io.seek(this._io.pos() + (labelLen()));
                final SpellerTrieNode _this = this;
                _io__raw_label.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_label = _io__raw_label.toByteArray();
                        if (_this._raw_label.length != labelLen())
                            throw new ConsistencyError("raw(label)", labelLen(), _this._raw_label.length);
                        parent.writeBytes(_this._raw_label);
                    }
                });
            }
            this.label._write_Seq(_io__raw_label);
            this._io.writeU1(this.flags);
            if ((flags() & 2) != 0) {
                this.childBlockRelOffset._write_Seq(this._io);
            }
            if ((flags() & 2) != 0) {
                this.childBlockLength._write_Seq(this._io);
            }
            if ((flags() & 16) != 0) {
                this.primaryCount._write_Seq(this._io);
            }
            if ( (((flags() & 16) != 0) && (!(_parent().isNearby()))) ) {
                for (int i = 0; i < this.primaryKeys.size(); i++) {
                    this._io.writeU4le(this.primaryKeys.get(((Number) (i)).intValue()));
                }
            }
            if ( (((flags() & 16) != 0) && (_parent().isNearby())) ) {
                for (int i = 0; i < this.primaryNearby.size(); i++) {
                    this.primaryNearby.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if ((flags() & 8) != 0) {
                this.secondaryCount._write_Seq(this._io);
            }
            if ( (((flags() & 8) != 0) && (!(_parent().isNearby()))) ) {
                for (int i = 0; i < this.secondaryKeys.size(); i++) {
                    this._io.writeU4le(this.secondaryKeys.get(((Number) (i)).intValue()));
                }
            }
            if ( (((flags() & 8) != 0) && (_parent().isNearby())) ) {
                for (int i = 0; i < this.secondaryNearby.size(); i++) {
                    this.secondaryNearby.get(((Number) (i)).intValue())._write_Seq(this._io);
                }
            }
            if ((flags() & 2) != 0) {
                this.linkedPrimaryTotal._write_Seq(this._io);
            }
            if ((flags() & 2) != 0) {
                this.linkedSecondaryTotal._write_Seq(this._io);
            }
            if ((flags() & 2) != 0) {
                this.linkedPostingNodeTotal._write_Seq(this._io);
            }
        }

        public void _check() {
            if (!Objects.equals(this.label._root(), _root()))
                throw new ConsistencyError("label", _root(), this.label._root());
            if (!Objects.equals(this.label._parent(), this))
                throw new ConsistencyError("label", this, this.label._parent());
            if ((flags() & 2) != 0) {
                if (!Objects.equals(this.childBlockRelOffset._root(), _root()))
                    throw new ConsistencyError("child_block_rel_offset", _root(), this.childBlockRelOffset._root());
                if (!Objects.equals(this.childBlockRelOffset._parent(), this))
                    throw new ConsistencyError("child_block_rel_offset", this, this.childBlockRelOffset._parent());
            }
            if ((flags() & 2) != 0) {
                if (!Objects.equals(this.childBlockLength._root(), _root()))
                    throw new ConsistencyError("child_block_length", _root(), this.childBlockLength._root());
                if (!Objects.equals(this.childBlockLength._parent(), this))
                    throw new ConsistencyError("child_block_length", this, this.childBlockLength._parent());
            }
            if ((flags() & 16) != 0) {
                if (!Objects.equals(this.primaryCount._root(), _root()))
                    throw new ConsistencyError("primary_count", _root(), this.primaryCount._root());
                if (!Objects.equals(this.primaryCount._parent(), this))
                    throw new ConsistencyError("primary_count", this, this.primaryCount._parent());
            }
            if ( (((flags() & 16) != 0) && (!(_parent().isNearby()))) ) {
                if (this.primaryKeys.size() != primaryCount().value())
                    throw new ConsistencyError("primary_keys", primaryCount().value(), this.primaryKeys.size());
                for (int i = 0; i < this.primaryKeys.size(); i++) {
                }
            }
            if ( (((flags() & 16) != 0) && (_parent().isNearby())) ) {
                if (this.primaryNearby.size() != primaryCount().value())
                    throw new ConsistencyError("primary_nearby", primaryCount().value(), this.primaryNearby.size());
                for (int i = 0; i < this.primaryNearby.size(); i++) {
                    if (!Objects.equals(this.primaryNearby.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("primary_nearby", _root(), this.primaryNearby.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.primaryNearby.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("primary_nearby", this, this.primaryNearby.get(((Number) (i)).intValue())._parent());
                }
            }
            if ((flags() & 8) != 0) {
                if (!Objects.equals(this.secondaryCount._root(), _root()))
                    throw new ConsistencyError("secondary_count", _root(), this.secondaryCount._root());
                if (!Objects.equals(this.secondaryCount._parent(), this))
                    throw new ConsistencyError("secondary_count", this, this.secondaryCount._parent());
            }
            if ( (((flags() & 8) != 0) && (!(_parent().isNearby()))) ) {
                if (this.secondaryKeys.size() != secondaryCount().value())
                    throw new ConsistencyError("secondary_keys", secondaryCount().value(), this.secondaryKeys.size());
                for (int i = 0; i < this.secondaryKeys.size(); i++) {
                }
            }
            if ( (((flags() & 8) != 0) && (_parent().isNearby())) ) {
                if (this.secondaryNearby.size() != secondaryCount().value())
                    throw new ConsistencyError("secondary_nearby", secondaryCount().value(), this.secondaryNearby.size());
                for (int i = 0; i < this.secondaryNearby.size(); i++) {
                    if (!Objects.equals(this.secondaryNearby.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("secondary_nearby", _root(), this.secondaryNearby.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.secondaryNearby.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("secondary_nearby", this, this.secondaryNearby.get(((Number) (i)).intValue())._parent());
                }
            }
            if ((flags() & 2) != 0) {
                if (!Objects.equals(this.linkedPrimaryTotal._root(), _root()))
                    throw new ConsistencyError("linked_primary_total", _root(), this.linkedPrimaryTotal._root());
                if (!Objects.equals(this.linkedPrimaryTotal._parent(), this))
                    throw new ConsistencyError("linked_primary_total", this, this.linkedPrimaryTotal._parent());
            }
            if ((flags() & 2) != 0) {
                if (!Objects.equals(this.linkedSecondaryTotal._root(), _root()))
                    throw new ConsistencyError("linked_secondary_total", _root(), this.linkedSecondaryTotal._root());
                if (!Objects.equals(this.linkedSecondaryTotal._parent(), this))
                    throw new ConsistencyError("linked_secondary_total", this, this.linkedSecondaryTotal._parent());
            }
            if ((flags() & 2) != 0) {
                if (!Objects.equals(this.linkedPostingNodeTotal._root(), _root()))
                    throw new ConsistencyError("linked_posting_node_total", _root(), this.linkedPostingNodeTotal._root());
                if (!Objects.equals(this.linkedPostingNodeTotal._parent(), this))
                    throw new ConsistencyError("linked_posting_node_total", this, this.linkedPostingNodeTotal._parent());
            }
            _dirty = false;
        }
        private Boolean hasLink;
        public Boolean hasLink() {
            if (this.hasLink != null)
                return this.hasLink;
            this.hasLink = (flags() & 2) != 0;
            return this.hasLink;
        }
        public void _invalidateHasLink() { this.hasLink = null; }
        private Boolean hasPrimary;
        public Boolean hasPrimary() {
            if (this.hasPrimary != null)
                return this.hasPrimary;
            this.hasPrimary = (flags() & 16) != 0;
            return this.hasPrimary;
        }
        public void _invalidateHasPrimary() { this.hasPrimary = null; }
        private Boolean hasSecondary;
        public Boolean hasSecondary() {
            if (this.hasSecondary != null)
                return this.hasSecondary;
            this.hasSecondary = (flags() & 8) != 0;
            return this.hasSecondary;
        }
        public void _invalidateHasSecondary() { this.hasSecondary = null; }
        private Boolean isFirstChild;
        public Boolean isFirstChild() {
            if (this.isFirstChild != null)
                return this.isFirstChild;
            this.isFirstChild = (flags() & 64) != 0;
            return this.isFirstChild;
        }
        public void _invalidateIsFirstChild() { this.isFirstChild = null; }
        private Boolean isLastSibling;
        public Boolean isLastSibling() {
            if (this.isLastSibling != null)
                return this.isLastSibling;
            this.isLastSibling = (flags() & 32) != 0;
            return this.isLastSibling;
        }
        public void _invalidateIsLastSibling() { this.isLastSibling = null; }
        private Boolean isLeaf;
        public Boolean isLeaf() {
            if (this.isLeaf != null)
                return this.isLeaf;
            this.isLeaf = (flags() & 128) != 0;
            return this.isLeaf;
        }
        public void _invalidateIsLeaf() { this.isLeaf = null; }
        private Boolean isNullLink;

        /**
         * True for empty `[0, 0]` null-link descriptors observed in nearby archives.
         */
        public Boolean isNullLink() {
            if (this.isNullLink != null)
                return this.isNullLink;
            if (hasLink()) {
                this.isNullLink =  ((childBlockRelOffset().value() == 0) && (childBlockLength().value() == 0)) ;
            }
            return this.isNullLink;
        }
        public void _invalidateIsNullLink() { this.isNullLink = null; }
        private Boolean isRootMarker;
        public Boolean isRootMarker() {
            if (this.isRootMarker != null)
                return this.isRootMarker;
            this.isRootMarker = (flags() & 1) != 0;
            return this.isRootMarker;
        }
        public void _invalidateIsRootMarker() { this.isRootMarker = null; }
        private int labelLen;
        private SpellerLabel label;
        private int flags;
        private SpellerVlqU4 childBlockRelOffset;
        private SpellerVlqU4 childBlockLength;
        private SpellerVlqU4 primaryCount;
        private List<Long> primaryKeys;
        private List<NearbyResultRecord> primaryNearby;
        private SpellerVlqU4 secondaryCount;
        private List<Long> secondaryKeys;
        private List<NearbyResultRecord> secondaryNearby;
        private SpellerVlqU4 linkedPrimaryTotal;
        private SpellerVlqU4 linkedSecondaryTotal;
        private SpellerVlqU4 linkedPostingNodeTotal;
        private PoiSpellerIndex _root;
        private PoiSpellerIndex.SpellerTrieBlock _parent;
        private byte[] _raw_label;

        /**
         * Byte length of the encoded label symbol stream (0 for indexed/resident root nodes).
         */
        public int labelLen() { return labelLen; }
        public void setLabelLen(int _v) { _dirty = true; labelLen = _v; }

        /**
         * Base-128 symbol IDs referencing `poi_*.dict`.
         */
        public SpellerLabel label() { return label; }
        public void setLabel(SpellerLabel _v) { _dirty = true; label = _v; }

        /**
         * Node topology and result-list flags:
         * - 0x01: root marker (set only on root `0x61`; ignored by 0x1045296c..0x104529e4)
         * - 0x02: linked child block extension present (0x104529e4)
         * - 0x08: secondary result list present (0x104529cc)
         * - 0x10: primary result list present (0x104529b4)
         * - 0x20: last sibling in chain (0x1045299c)
         * - 0x40: first child of preceding parent (0x10452984)
         * - 0x80: inline leaf with no inline children (0x1045296c)
         */
        public int flags() { return flags; }
        public void setFlags(int _v) { _dirty = true; flags = _v; }

        /**
         * Byte offset of linked child block relative to the end of the containing block.
         */
        public SpellerVlqU4 childBlockRelOffset() { return childBlockRelOffset; }
        public void setChildBlockRelOffset(SpellerVlqU4 _v) { _dirty = true; childBlockRelOffset = _v; }

        /**
         * Byte length of linked child block (0 in rare nearby null links: 25 A4, 31 A12, 7 K8).
         */
        public SpellerVlqU4 childBlockLength() { return childBlockLength; }
        public void setChildBlockLength(SpellerVlqU4 _v) { _dirty = true; childBlockLength = _v; }
        public SpellerVlqU4 primaryCount() { return primaryCount; }
        public void setPrimaryCount(SpellerVlqU4 _v) { _dirty = true; primaryCount = _v; }

        /**
         * Primary POI master keys (instate / phone).
         */
        public List<Long> primaryKeys() { return primaryKeys; }
        public void setPrimaryKeys(List<Long> _v) { _dirty = true; primaryKeys = _v; }

        /**
         * Primary 16-byte spatially tagged POI results (nearby).
         */
        public List<NearbyResultRecord> primaryNearby() { return primaryNearby; }
        public void setPrimaryNearby(List<NearbyResultRecord> _v) { _dirty = true; primaryNearby = _v; }
        public SpellerVlqU4 secondaryCount() { return secondaryCount; }
        public void setSecondaryCount(SpellerVlqU4 _v) { _dirty = true; secondaryCount = _v; }

        /**
         * Secondary POI master keys (instate; absent in stock phone).
         */
        public List<Long> secondaryKeys() { return secondaryKeys; }
        public void setSecondaryKeys(List<Long> _v) { _dirty = true; secondaryKeys = _v; }

        /**
         * Secondary 16-byte spatially tagged POI results (nearby).
         */
        public List<NearbyResultRecord> secondaryNearby() { return secondaryNearby; }
        public void setSecondaryNearby(List<NearbyResultRecord> _v) { _dirty = true; secondaryNearby = _v; }

        /**
         * Recursive primary result count across this node and its linked subtree.
         */
        public SpellerVlqU4 linkedPrimaryTotal() { return linkedPrimaryTotal; }
        public void setLinkedPrimaryTotal(SpellerVlqU4 _v) { _dirty = true; linkedPrimaryTotal = _v; }

        /**
         * Recursive secondary result count across this node and its linked subtree.
         */
        public SpellerVlqU4 linkedSecondaryTotal() { return linkedSecondaryTotal; }
        public void setLinkedSecondaryTotal(SpellerVlqU4 _v) { _dirty = true; linkedSecondaryTotal = _v; }

        /**
         * Recursive count of posting nodes (nodes with 0x10 or 0x08 set) across this node and its linked subtree.
         */
        public SpellerVlqU4 linkedPostingNodeTotal() { return linkedPostingNodeTotal; }
        public void setLinkedPostingNodeTotal(SpellerVlqU4 _v) { _dirty = true; linkedPostingNodeTotal = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public PoiSpellerIndex.SpellerTrieBlock _parent() { return _parent; }
        public void set_parent(PoiSpellerIndex.SpellerTrieBlock _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_label() { return _raw_label; }
        public void set_raw_Label(byte[] _v) { _dirty = true; _raw_label = _v; }
    }

    /**
     * MSB-first unsigned base-128 varint (0x104529fc -> 0x1051bf64):
     * bit 7 set (0x80) = more bytes follow, bit 7 clear = final byte.
     */
    public static class SpellerVlqU4 extends KaitaiStruct.ReadWrite {
        public static SpellerVlqU4 fromFile(String fileName) throws IOException {
            return new SpellerVlqU4(new ByteBufferKaitaiStream(fileName));
        }
        public SpellerVlqU4() {
            this(null, null, null);
        }

        public SpellerVlqU4(KaitaiStream _io) {
            this(_io, null, null);
        }

        public SpellerVlqU4(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
            this(_io, _parent, null);
        }

        public SpellerVlqU4(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiSpellerIndex _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.groups = new ArrayList<VlqGroup>();
            {
                VlqGroup _it;
                int i = 0;
                do {
                    VlqGroup _t_groups = new VlqGroup(this._io, this, _root);
                    try {
                        _t_groups._read();
                    } finally {
                        _it = _t_groups;
                        this.groups.add(_it);
                    }
                    i++;
                } while (!(!(_it.hasNext())));
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.groups.size(); i++) {
                this.groups.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.groups.size(); i++) {
                this.groups.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.groups.size() == 0)
                throw new ConsistencyError("groups", 0, this.groups.size());
            for (int i = 0; i < this.groups.size(); i++) {
                if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("groups", _root(), this.groups.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.groups.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("groups", this, this.groups.get(((Number) (i)).intValue())._parent());
                {
                    VlqGroup _it = this.groups.get(((Number) (i)).intValue());
                    if (!(_it.hasNext()) != (i == this.groups.size() - 1))
                        throw new ConsistencyError("groups", i == this.groups.size() - 1, !(_it.hasNext()));
                }
            }
            _dirty = false;
        }
        public static class VlqGroup extends KaitaiStruct.ReadWrite {
            public static VlqGroup fromFile(String fileName) throws IOException {
                return new VlqGroup(new ByteBufferKaitaiStream(fileName));
            }
            public VlqGroup() {
                this(null, null, null);
            }

            public VlqGroup(KaitaiStream _io) {
                this(_io, null, null);
            }

            public VlqGroup(KaitaiStream _io, PoiSpellerIndex.SpellerVlqU4 _parent) {
                this(_io, _parent, null);
            }

            public VlqGroup(KaitaiStream _io, PoiSpellerIndex.SpellerVlqU4 _parent, PoiSpellerIndex _root) {
                super(_io);
                this._parent = _parent;
                this._root = _root;
            }
            public void _read() {
                this.raw = this._io.readU1();
                _dirty = false;
            }

            public void _fetchInstances() {
            }

            public void _write_Seq() {
                _assertNotDirty();
                this._io.writeU1(this.raw);
            }

            public void _check() {
                _dirty = false;
            }
            private Boolean hasNext;
            public Boolean hasNext() {
                if (this.hasNext != null)
                    return this.hasNext;
                this.hasNext = (raw() & 128) != 0;
                return this.hasNext;
            }
            public void _invalidateHasNext() { this.hasNext = null; }
            private Integer val;
            public Integer val() {
                if (this.val != null)
                    return this.val;
                this.val = ((Number) (raw() & 127)).intValue();
                return this.val;
            }
            public void _invalidateVal() { this.val = null; }
            private int raw;
            private PoiSpellerIndex _root;
            private PoiSpellerIndex.SpellerVlqU4 _parent;
            public int raw() { return raw; }
            public void setRaw(int _v) { _dirty = true; raw = _v; }
            public PoiSpellerIndex _root() { return _root; }
            public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
            public PoiSpellerIndex.SpellerVlqU4 _parent() { return _parent; }
            public void set_parent(PoiSpellerIndex.SpellerVlqU4 _v) { _dirty = true; _parent = _v; }
        }
        private Integer len;
        public Integer len() {
            if (this.len != null)
                return this.len;
            this.len = ((Number) (groups().size())).intValue();
            return this.len;
        }
        public void _invalidateLen() { this.len = null; }
        private Integer value;

        /**
         * Decoded unsigned 32-bit integer value.
         */
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) ((((groups().get(((Number) (len() - 1)).intValue()).val() + (len() >= 2 ? groups().get(((Number) (len() - 2)).intValue()).val() << 7 : 0)) + (len() >= 3 ? groups().get(((Number) (len() - 3)).intValue()).val() << 14 : 0)) + (len() >= 4 ? groups().get(((Number) (len() - 4)).intValue()).val() << 21 : 0)) + (len() >= 5 ? groups().get(((Number) (len() - 5)).intValue()).val() << 28 : 0))).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private List<VlqGroup> groups;
        private PoiSpellerIndex _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<VlqGroup> groups() { return groups; }
        public void setGroups(List<VlqGroup> _v) { _dirty = true; groups = _v; }
        public PoiSpellerIndex _root() { return _root; }
        public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }
    private FileDirectory embeddedDirectory;
    private boolean _shouldWriteEmbeddedDirectory = false;
    private boolean _enabledEmbeddedDirectory = true;

    /**
     * Trailing 1-entry embedded-file directory at directory_offset.
     */
    public FileDirectory embeddedDirectory() {
        if (_shouldWriteEmbeddedDirectory)
            _writeEmbeddedDirectory();
        if (this.embeddedDirectory != null)
            return this.embeddedDirectory;
        if (!_enabledEmbeddedDirectory)
            return null;
        long _pos = this._io.pos();
        this._io.seek(directoryOffset());
        this.embeddedDirectory = new FileDirectory(this._io, this, _root);
        this.embeddedDirectory._read();
        this._io.seek(_pos);
        return this.embeddedDirectory;
    }
    public void setEmbeddedDirectory(FileDirectory _v) { _dirty = true; embeddedDirectory = _v; }
    public void setEmbeddedDirectory_Enabled(boolean _v) { _dirty = true; _enabledEmbeddedDirectory = _v; }

    private void _writeEmbeddedDirectory() {
        _shouldWriteEmbeddedDirectory = false;
        long _pos = this._io.pos();
        this._io.seek(directoryOffset());
        this.embeddedDirectory._write_Seq(this._io);
        this._io.seek(_pos);
    }
    private byte[] footerDigest;
    private boolean _shouldWriteFooterDigest = false;
    private boolean _enabledFooterDigest = true;

    /**
     * Raw MD5 of [0, EOF - 16) on A4; 16 zero bytes on A12 and K8.
     */
    public byte[] footerDigest() {
        if (_shouldWriteFooterDigest)
            _writeFooterDigest();
        if (this.footerDigest != null)
            return this.footerDigest;
        if (!_enabledFooterDigest)
            return null;
        long _pos = this._io.pos();
        this._io.seek(_io().size() - 16);
        this.footerDigest = this._io.readBytes(16);
        this._io.seek(_pos);
        return this.footerDigest;
    }
    public void setFooterDigest(byte[] _v) { _dirty = true; footerDigest = _v; }
    public void setFooterDigest_Enabled(boolean _v) { _dirty = true; _enabledFooterDigest = _v; }

    private void _writeFooterDigest() {
        _shouldWriteFooterDigest = false;
        long _pos = this._io.pos();
        this._io.seek(_io().size() - 16);
        this._io.writeBytes(this.footerDigest);
        this._io.seek(_pos);
    }
    private Long offsetBase;
    public Long offsetBase() {
        if (this.offsetBase != null)
            return this.offsetBase;
        this.offsetBase = ((Number) (((long) 8))).longValue();
        return this.offsetBase;
    }
    public void _invalidateOffsetBase() { this.offsetBase = null; }
    private byte[] magic;
    private long directoryOffset;
    private long streamLength;
    private long pageSize;
    private long pageCount;
    private List<Long> rawPageOffsets;
    private List<PageSlice> pages;
    private PoiSpellerIndex _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Magic 0xFE46B546 (little-endian).
     */
    public byte[] magic() { return magic; }
    public void setMagic(byte[] _v) { _dirty = true; magic = _v; }

    /**
     * Absolute physical offset of the trailing embedded-file directory (equals raw_page_offsets[page_count] + 8).
     */
    public long directoryOffset() { return directoryOffset; }
    public void setDirectoryOffset(long _v) { _dirty = true; directoryOffset = _v; }

    /**
     * Logical byte length of the decompressed embedded stream (<= page_count * page_size).
     */
    public long streamLength() { return streamLength; }
    public void setStreamLength(long _v) { _dirty = true; streamLength = _v; }

    /**
     * Fixed decompressed size of each page (8192 in all observed files).
     */
    public long pageSize() { return pageSize; }
    public void setPageSize(long _v) { _dirty = true; pageSize = _v; }

    /**
     * Number of independently zlib-compressed pages.
     */
    public long pageCount() { return pageCount; }
    public void setPageCount(long _v) { _dirty = true; pageCount = _v; }

    /**
     * Cumulative page offsets relative to byte 8 (absolute offset = raw + 8).
     */
    public List<Long> rawPageOffsets() { return rawPageOffsets; }
    public void setRawPageOffsets(List<Long> _v) { _dirty = true; rawPageOffsets = _v; }

    /**
     * Lazy per-page accessors (call compressed_bytes or decompressed_bytes).
     */
    public List<PageSlice> pages() { return pages; }
    public void setPages(List<PageSlice> _v) { _dirty = true; pages = _v; }
    public PoiSpellerIndex _root() { return _root; }
    public void set_root(PoiSpellerIndex _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
