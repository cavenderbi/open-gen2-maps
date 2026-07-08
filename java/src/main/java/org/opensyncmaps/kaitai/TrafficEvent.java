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
 * Traffic event metadata table and multilingual text catalog loaded by
 * FUN_10494c70 (header) and FUN_104943fc (lazy language region) in
 * NavMapPluginMyGlobal.dll (not referenced by TMCClient.dll).
 * Verified against A4, A12, F11, and K8 donor cards.
 */
public class TrafficEvent extends KaitaiStruct.ReadWrite {
    public static TrafficEvent fromFile(String fileName) throws IOException {
        return new TrafficEvent(new ByteBufferKaitaiStream(fileName));
    }
    public TrafficEvent() {
        this(null, null, null);
    }

    public TrafficEvent(KaitaiStream _io) {
        this(_io, null, null);
    }

    public TrafficEvent(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public TrafficEvent(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, TrafficEvent _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.eventCodeCount = this._io.readU4le();
        this.languageCount = this._io.readU4le();
        this.eventWords = new ArrayList<EventWord>();
        for (int i = 0; i < eventCodeCount(); i++) {
            EventWord _t_eventWords = new EventWord(this._io, this, _root);
            try {
                _t_eventWords._read();
            } finally {
                this.eventWords.add(_t_eventWords);
            }
        }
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
        for (int i = 0; i < this.eventWords.size(); i++) {
            this.eventWords.get(((Number) (i)).intValue())._fetchInstances();
        }
        for (int i = 0; i < this.languages.size(); i++) {
            this.languages.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU4le(this.eventCodeCount);
        this._io.writeU4le(this.languageCount);
        for (int i = 0; i < this.eventWords.size(); i++) {
            this.eventWords.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
        for (int i = 0; i < this.languages.size(); i++) {
            this.languages.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }

    public void _check() {
        if (this.eventWords.size() != eventCodeCount())
            throw new ConsistencyError("event_words", eventCodeCount(), this.eventWords.size());
        for (int i = 0; i < this.eventWords.size(); i++) {
            if (!Objects.equals(this.eventWords.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("event_words", _root(), this.eventWords.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.eventWords.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("event_words", this, this.eventWords.get(((Number) (i)).intValue())._parent());
        }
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
    public static class EventWord extends KaitaiStruct.ReadWrite {
        public static EventWord fromFile(String fileName) throws IOException {
            return new EventWord(new ByteBufferKaitaiStream(fileName));
        }
        public EventWord() {
            this(null, null, null);
        }

        public EventWord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public EventWord(KaitaiStream _io, TrafficEvent _parent) {
            this(_io, _parent, null);
        }

        public EventWord(KaitaiStream _io, TrafficEvent _parent, TrafficEvent _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.raw = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.raw);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer chapter;

        /**
         * Catalog chapter number (0xff marks missing chapter / skipped intake).
         */
        public Integer chapter() {
            if (this.chapter != null)
                return this.chapter;
            this.chapter = ((Number) (raw() >> 8 & 255)).intValue();
            return this.chapter;
        }
        public void _invalidateChapter() { this.chapter = null; }
        private Boolean isUnmapped;
        public Boolean isUnmapped() {
            if (this.isUnmapped != null)
                return this.isUnmapped;
            this.isUnmapped = raw() == 65535;
            return this.isUnmapped;
        }
        public void _invalidateIsUnmapped() { this.isUnmapped = null; }
        private Integer quantifierType;

        /**
         * Quantifier type (0..12, or 0xff for none).
         */
        public Integer quantifierType() {
            if (this.quantifierType != null)
                return this.quantifierType;
            this.quantifierType = ((Number) (raw() & 255)).intValue();
            return this.quantifierType;
        }
        public void _invalidateQuantifierType() { this.quantifierType = null; }
        private int raw;
        private TrafficEvent _root;
        private TrafficEvent _parent;
        public int raw() { return raw; }
        public void setRaw(int _v) { _dirty = true; raw = _v; }
        public TrafficEvent _root() { return _root; }
        public void set_root(TrafficEvent _v) { _dirty = true; _root = _v; }
        public TrafficEvent _parent() { return _parent; }
        public void set_parent(TrafficEvent _v) { _dirty = true; _parent = _v; }
    }
    public static class LanguageBody extends KaitaiStruct.ReadWrite {
        public LanguageBody(long eventCodeCount, long variantCount) {
            this(null, null, null, eventCodeCount, variantCount);
        }

        public LanguageBody(KaitaiStream _io, long eventCodeCount, long variantCount) {
            this(_io, null, null, eventCodeCount, variantCount);
        }

        public LanguageBody(KaitaiStream _io, TrafficEvent.LanguageEntry _parent, long eventCodeCount, long variantCount) {
            this(_io, _parent, null, eventCodeCount, variantCount);
        }

        public LanguageBody(KaitaiStream _io, TrafficEvent.LanguageEntry _parent, TrafficEvent _root, long eventCodeCount, long variantCount) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.eventCodeCount = eventCodeCount;
            this.variantCount = variantCount;
        }
        public void _read() {
            this.offsets = new ArrayList<Long>();
            for (int i = 0; i < eventCodeCount() * variantCount(); i++) {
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
            if (this.offsets.size() != eventCodeCount() * variantCount())
                throw new ConsistencyError("offsets", eventCodeCount() * variantCount(), this.offsets.size());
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
            this.stringPoolOrigin = ((Number) ((((Number) (eventCodeCount())).longValue() * ((Number) (variantCount())).longValue()) * ((long) 4))).intValue();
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
        private long eventCodeCount;
        private long variantCount;
        private TrafficEvent _root;
        private TrafficEvent.LanguageEntry _parent;

        /**
         * Region-relative byte offsets in event-major order (0xffffffff = absent variant).
         */
        public List<Long> offsets() { return offsets; }
        public void setOffsets(List<Long> _v) { _dirty = true; offsets = _v; }

        /**
         * Concatenated NUL-terminated UTF-8 strings (first entry may carry a UTF-8 BOM).
         */
        public List<String> strings() { return strings; }
        public void setStrings(List<String> _v) { _dirty = true; strings = _v; }
        public long eventCodeCount() { return eventCodeCount; }
        public void setEventCodeCount(long _v) { _dirty = true; eventCodeCount = _v; }
        public long variantCount() { return variantCount; }
        public void setVariantCount(long _v) { _dirty = true; variantCount = _v; }
        public TrafficEvent _root() { return _root; }
        public void set_root(TrafficEvent _v) { _dirty = true; _root = _v; }
        public TrafficEvent.LanguageEntry _parent() { return _parent; }
        public void set_parent(TrafficEvent.LanguageEntry _v) { _dirty = true; _parent = _v; }
    }
    public static class LanguageEntry extends KaitaiStruct.ReadWrite {
        public LanguageEntry(int idx) {
            this(null, null, null, idx);
        }

        public LanguageEntry(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public LanguageEntry(KaitaiStream _io, TrafficEvent _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public LanguageEntry(KaitaiStream _io, TrafficEvent _parent, TrafficEvent _root, int idx) {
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
                    if (this.body.eventCodeCount() != _parent().eventCodeCount())
                        throw new ConsistencyError("body", _parent().eventCodeCount(), this.body.eventCodeCount());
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
                this.body = new LanguageBody(_io__raw_body, this, _root, _parent().eventCodeCount(), variantCount());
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
        private TrafficEvent _root;
        private TrafficEvent _parent;
        private byte[] _raw_body;

        /**
         * 3-letter ISO 639-2 tag NUL-padded to 4 bytes, or empty string on terminator.
         */
        public String tag() { return tag; }
        public void setTag(String _v) { _dirty = true; tag = _v; }

        /**
         * Low byte is variant count per event (read via ldrsb in 0x104927fc / 0x10494650); upper bytes (0x7f00 on A12/F11/K8, 0 on A4) are unread by NavMapPluginMyGlobal.dll.
         */
        public long options() { return options; }
        public void setOptions(long _v) { _dirty = true; options = _v; }

        /**
         * Absolute file offset of language body (or file size on terminator).
         */
        public long bodyOffset() { return bodyOffset; }
        public void setBodyOffset(long _v) { _dirty = true; bodyOffset = _v; }
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public TrafficEvent _root() { return _root; }
        public void set_root(TrafficEvent _v) { _dirty = true; _root = _v; }
        public TrafficEvent _parent() { return _parent; }
        public void set_parent(TrafficEvent _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    private long eventCodeCount;
    private long languageCount;
    private List<EventWord> eventWords;
    private List<LanguageEntry> languages;
    private TrafficEvent _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Number of event metadata entries (2048 on all stock cards).
     */
    public long eventCodeCount() { return eventCodeCount; }
    public void setEventCodeCount(long _v) { _dirty = true; eventCodeCount = _v; }

    /**
     * Number of language directory rows including empty-tag terminator.
     */
    public long languageCount() { return languageCount; }
    public void setLanguageCount(long _v) { _dirty = true; languageCount = _v; }
    public List<EventWord> eventWords() { return eventWords; }
    public void setEventWords(List<EventWord> _v) { _dirty = true; eventWords = _v; }
    public List<LanguageEntry> languages() { return languages; }
    public void setLanguages(List<LanguageEntry> _v) { _dirty = true; languages = _v; }
    public TrafficEvent _root() { return _root; }
    public void set_root(TrafficEvent _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
