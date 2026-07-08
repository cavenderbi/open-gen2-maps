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
 * Optional TMC supplementary text catalog loaded by FUN_10494820 (directory)
 * and FUN_104949bc (lazy language region) in NavMapPluginMyGlobal.dll (not
 * referenced by TMCClient.dll). Present on F11 and K8, absent on A4 and A12.
 */
public class TrafficSupp extends KaitaiStruct.ReadWrite {
    public static TrafficSupp fromFile(String fileName) throws IOException {
        return new TrafficSupp(new ByteBufferKaitaiStream(fileName));
    }
    public TrafficSupp() {
        this(null, null, null);
    }

    public TrafficSupp(KaitaiStream _io) {
        this(_io, null, null);
    }

    public TrafficSupp(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public TrafficSupp(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, TrafficSupp _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.maxCode = this._io.readU4le();
        this.languageCount = this._io.readU4le();
        this.languages = new ArrayList<LanguageEntry>();
        for (int i = 0; i < languageCount(); i++) {
            LanguageEntry _t_languages = new LanguageEntry(this._io, this, _root, ((Number) (i)).intValue());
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
        this._io.writeU4le(this.maxCode);
        this._io.writeU4le(this.languageCount);
        for (int i = 0; i < this.languages.size(); i++) {
            this.languages.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (this.languages.size() != languageCount())
            throw new ConsistencyError("languages", languageCount(), this.languages.size());
        for (int i = 0; i < this.languages.size(); i++) {
            if (!Objects.equals(this.languages.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("languages", _root(), this.languages.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.languages.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("languages", this, this.languages.get(((Number) (i)).intValue())._parent());
            if (this.languages.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                throw new ConsistencyError("languages", ((Number) (i)).intValue(), this.languages.get(((Number) (i)).intValue()).idx());
        }
        _dirty = false;
    }
    public static class LanguageBody extends KaitaiStruct.ReadWrite {
        public LanguageBody(long maxCode, long variantCount) {
            this(null, null, null, maxCode, variantCount);
        }

        public LanguageBody(KaitaiStream _io, long maxCode, long variantCount) {
            this(_io, null, null, maxCode, variantCount);
        }

        public LanguageBody(KaitaiStream _io, TrafficSupp.LanguageEntry _parent, long maxCode, long variantCount) {
            this(_io, _parent, null, maxCode, variantCount);
        }

        public LanguageBody(KaitaiStream _io, TrafficSupp.LanguageEntry _parent, TrafficSupp _root, long maxCode, long variantCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.maxCode = maxCode;
            this.variantCount = variantCount;
        }
        public void _read() {
            this.offsets = new ArrayList<Long>();
            for (int i = 0; i < (maxCode() + 1) * variantCount(); i++) {
                this.offsets.add(this._io.readU4le());
            }
            this.strings = new ArrayList<String>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    this.strings.add(new String(this._io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8));
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.offsets.size(); i++) {
            }
            for (int i = 0; i < this.strings.size(); i++) {
            }
            stringPoolRaw();
            if (this.stringPoolRaw != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteStringPoolRaw = _enabledStringPoolRaw;
            for (int i = 0; i < this.offsets.size(); i++) {
                this._io.writeU4le(this.offsets.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.strings.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("strings", 0, this._io.size() - this._io.pos());
                this._io.writeBytes((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")));
                this._io.writeU1(0);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("strings", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            if (this.offsets.size() != (maxCode() + 1) * variantCount())
                throw new ConsistencyError("offsets", (maxCode() + 1) * variantCount(), this.offsets.size());
            for (int i = 0; i < this.offsets.size(); i++) {
            }
            for (int i = 0; i < this.strings.size(); i++) {
                if (KaitaiStream.byteArrayIndexOf((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("strings", -1, KaitaiStream.byteArrayIndexOf((this.strings.get(((Number) (i)).intValue())).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
            }
            if (_enabledStringPoolRaw) {
            }
            _dirty = false;
        }
        private Integer stringPoolOrigin;
        public Integer stringPoolOrigin() {
            if (this.stringPoolOrigin != null)
                return this.stringPoolOrigin;
            this.stringPoolOrigin = ((Number) (((((Number) (maxCode())).longValue() + ((long) 1)) * ((Number) (variantCount())).longValue()) * ((long) 4))).intValue();
            return this.stringPoolOrigin;
        }
        public void _invalidateStringPoolOrigin() { this.stringPoolOrigin = null; }
        private byte[] stringPoolRaw;
        private boolean _shouldWriteStringPoolRaw = false;
        private boolean _enabledStringPoolRaw = true;

        /**
         * Raw byte view of the UTF-8 string pool.
         */
        public byte[] stringPoolRaw() {
            if (_shouldWriteStringPoolRaw)
                _writeStringPoolRaw();
            if (this.stringPoolRaw != null)
                return this.stringPoolRaw;
            if (!_enabledStringPoolRaw)
                return null;
            KaitaiStream io = _io();
            long _pos = io.pos();
            io.seek(stringPoolOrigin());
            this.stringPoolRaw = io.readBytes(_io().size() - ((Number) (stringPoolOrigin())).longValue());
            io.seek(_pos);
            return this.stringPoolRaw;
        }
        public void setStringPoolRaw(byte[] _v) { _dirty = true; stringPoolRaw = _v; }
        public void setStringPoolRaw_Enabled(boolean _v) { _dirty = true; _enabledStringPoolRaw = _v; }

        private void _writeStringPoolRaw() {
            _shouldWriteStringPoolRaw = false;
            KaitaiStream io = _io();
            long _pos = io.pos();
            io.seek(stringPoolOrigin());
            if (this.stringPoolRaw.length != _io().size() - ((Number) (stringPoolOrigin())).longValue())
                throw new ConsistencyError("string_pool_raw", _io().size() - ((Number) (stringPoolOrigin())).longValue(), this.stringPoolRaw.length);
            io.writeBytes(this.stringPoolRaw);
            io.seek(_pos);
        }
        private List<Long> offsets;
        private List<String> strings;
        private long maxCode;
        private long variantCount;
        private TrafficSupp _root;
        private TrafficSupp.LanguageEntry _parent;

        /**
         * Region-relative byte offsets in code-major order including row 0 (0xffffffff = absent).
         */
        public List<Long> offsets() { return offsets; }
        public void setOffsets(List<Long> _v) { _dirty = true; offsets = _v; }

        /**
         * Concatenated NUL-terminated UTF-8 strings for this language region.
         */
        public List<String> strings() { return strings; }
        public void setStrings(List<String> _v) { _dirty = true; strings = _v; }
        public long maxCode() { return maxCode; }
        public void setMaxCode(long _v) { _dirty = true; maxCode = _v; }
        public long variantCount() { return variantCount; }
        public void setVariantCount(long _v) { _dirty = true; variantCount = _v; }
        public TrafficSupp _root() { return _root; }
        public void set_root(TrafficSupp _v) { _dirty = true; _root = _v; }
        public TrafficSupp.LanguageEntry _parent() { return _parent; }
        public void set_parent(TrafficSupp.LanguageEntry _v) { _dirty = true; _parent = _v; }
    }
    public static class LanguageEntry extends KaitaiStruct.ReadWrite {
        public LanguageEntry(int idx) {
            this(null, null, null, idx);
        }

        public LanguageEntry(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public LanguageEntry(KaitaiStream _io, TrafficSupp _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public LanguageEntry(KaitaiStream _io, TrafficSupp _parent, TrafficSupp _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            this.tag = new String(KaitaiStream.bytesTerminate(this._io.readBytes(4), (byte) 0, false), StandardCharsets.US_ASCII);
            this.options = this._io.readU4le();
            this.bodyOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            body();
            if (this.body != null) {
                this.body._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteBody = _enabledBody;
            this._io.writeBytesLimit((this.tag).getBytes(Charset.forName("ASCII")), 4, (byte) 0, (byte) 0);
            this._io.writeU4le(this.options);
            this._io.writeU4le(this.bodyOffset);
        }

        public void _check() {
            if ((this.tag).getBytes(Charset.forName("ASCII")).length > 4)
                throw new ConsistencyError("tag", 4, (this.tag).getBytes(Charset.forName("ASCII")).length);
            if (KaitaiStream.byteArrayIndexOf((this.tag).getBytes(Charset.forName("ASCII")), ((byte) 0)) != -1)
                throw new ConsistencyError("tag", -1, KaitaiStream.byteArrayIndexOf((this.tag).getBytes(Charset.forName("ASCII")), ((byte) 0)));
            if (_enabledBody) {
                if (!(isTerminator())) {
                    if (!Objects.equals(this.body._root(), _root()))
                        throw new ConsistencyError("body", _root(), this.body._root());
                    if (!Objects.equals(this.body._parent(), this))
                        throw new ConsistencyError("body", this, this.body._parent());
                    if (this.body.maxCode() != _parent().maxCode())
                        throw new ConsistencyError("body", _parent().maxCode(), this.body.maxCode());
                    if (this.body.variantCount() != variantCount())
                        throw new ConsistencyError("body", variantCount(), this.body.variantCount());
                }
            }
            _dirty = false;
        }
        private LanguageBody body;
        private boolean _shouldWriteBody = false;
        private boolean _enabledBody = true;
        public LanguageBody body() {
            if (_shouldWriteBody)
                _writeBody();
            if (this.body != null)
                return this.body;
            if (!_enabledBody)
                return null;
            if (!(isTerminator())) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(bodyOffset());
                this._raw_body = io.readBytes(bodyLen());
                KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
                this.body = new LanguageBody(_io__raw_body, this, _root, _parent().maxCode(), variantCount());
                this.body._read();
                io.seek(_pos);
            }
            return this.body;
        }
        public void setBody(LanguageBody _v) { _dirty = true; body = _v; }
        public void setBody_Enabled(boolean _v) { _dirty = true; _enabledBody = _v; }

        private void _writeBody() {
            _shouldWriteBody = false;
            if (!(isTerminator())) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(bodyOffset());
                final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(bodyLen());
                io.addChildStream(_io__raw_body);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (bodyLen()));
                    final LanguageEntry _this = this;
                    _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_body = _io__raw_body.toByteArray();
                            if (_this._raw_body.length != bodyLen())
                                throw new ConsistencyError("raw(body)", bodyLen(), _this._raw_body.length);
                            parent.writeBytes(_this._raw_body);
                        }
                    });
                }
                this.body._write_Seq(_io__raw_body);
                io.seek(_pos);
            }
        }
        private Long bodyLen;
        public Long bodyLen() {
            if (this.bodyLen != null)
                return this.bodyLen;
            this.bodyLen = ((Number) ((isTerminator() ? ((long) 0) : ((Number) (_parent().languages().get(((Number) (idx() + 1)).intValue()).bodyOffset() - bodyOffset())).longValue()))).longValue();
            return this.bodyLen;
        }
        public void _invalidateBodyLen() { this.bodyLen = null; }
        private Boolean isTerminator;
        public Boolean isTerminator() {
            if (this.isTerminator != null)
                return this.isTerminator;
            this.isTerminator = tag().equals("");
            return this.isTerminator;
        }
        public void _invalidateIsTerminator() { this.isTerminator = null; }
        private Integer upperOptions;
        public Integer upperOptions() {
            if (this.upperOptions != null)
                return this.upperOptions;
            this.upperOptions = ((Number) (options() >> 8 & 16777215)).intValue();
            return this.upperOptions;
        }
        public void _invalidateUpperOptions() { this.upperOptions = null; }
        private Long variantCount;
        public Long variantCount() {
            if (this.variantCount != null)
                return this.variantCount;
            this.variantCount = ((Number) (((Number) (options() & 255)).longValue())).longValue();
            return this.variantCount;
        }
        public void _invalidateVariantCount() { this.variantCount = null; }
        private String tag;
        private long options;
        private long bodyOffset;
        private int idx;
        private TrafficSupp _root;
        private TrafficSupp _parent;
        private byte[] _raw_body;
        public String tag() { return tag; }
        public void setTag(String _v) { _dirty = true; tag = _v; }

        /**
         * Low byte is variant count per code (1 or 2 on K8/F11; read via ldrsb at 0x10494b54); terminator row carries 0x00007f00, unused by reader.
         */
        public long options() { return options; }
        public void setOptions(long _v) { _dirty = true; options = _v; }

        /**
         * Absolute file offset of language body (or file size on delimiter row).
         */
        public long bodyOffset() { return bodyOffset; }
        public void setBodyOffset(long _v) { _dirty = true; bodyOffset = _v; }
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public TrafficSupp _root() { return _root; }
        public void set_root(TrafficSupp _v) { _dirty = true; _root = _v; }
        public TrafficSupp _parent() { return _parent; }
        public void set_parent(TrafficSupp _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    private long maxCode;
    private long languageCount;
    private List<LanguageEntry> languages;
    private TrafficSupp _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Inclusive maximum positive supplementary code (stock 256).
     */
    public long maxCode() { return maxCode; }
    public void setMaxCode(long _v) { _dirty = true; maxCode = _v; }

    /**
     * Number of directory rows including final empty-tag delimiter row.
     */
    public long languageCount() { return languageCount; }
    public void setLanguageCount(long _v) { _dirty = true; languageCount = _v; }
    public List<LanguageEntry> languages() { return languages; }
    public void setLanguages(List<LanguageEntry> _v) { _dirty = true; languages = _v; }
    public TrafficSupp _root() { return _root; }
    public void set_root(TrafficSupp _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
