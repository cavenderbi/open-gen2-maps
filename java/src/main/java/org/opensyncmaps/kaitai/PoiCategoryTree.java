// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.ArrayList;
import io.kaitai.struct.ConsistencyError;
import java.util.Objects;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.nio.charset.Charset;


/**
 * Confirmed binary category tree format for Data/tmdb/category_tree_wolverine_nauc.map (A12)
 * and Data/tmdb/category_tree_wolverine_anz.map (K8), read by NavMapPluginMyGlobal.dll:
 * - Loader: 0x1041f03c (reads 16B header, then [16, first_language_offset), then rolling language blocks)
 * - Radius accessor: 0x1041f488 (returns search_radius_miles; 0 for root category_id 65535)
 * - Label lookup: 0x1041f660 (UTF-8 label by category_id + 4-byte language tag)
 * - Children vector lookup: 0x1041f71c (u2 zero-based category row indices)
 * 
 * Layout:
 * - 16-byte header: [category_count, language_count, first_language_offset, max_language_len]
 * - language_count x 12-byte language descriptors: [4B ASCII tag, byte_length, file_offset]
 * - category_count x 12-byte category rows: [category_id, search_radius_miles, child_count, child_offset_rel16]
 * - u2 child row-index table + 8-byte alignment zero-padding up to first_language_offset
 * - language_count UTF-8 string blocks (category_count u2 relative offsets + NUL-terminated UTF-8 strings)
 */
public class PoiCategoryTree extends KaitaiStruct.ReadWrite {
    public static PoiCategoryTree fromFile(String fileName) throws IOException {
        return new PoiCategoryTree(new ByteBufferKaitaiStream(fileName));
    }
    public PoiCategoryTree() {
        this(null, null, null);
    }

    public PoiCategoryTree(KaitaiStream _io) {
        this(_io, null, null);
    }

    public PoiCategoryTree(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public PoiCategoryTree(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, PoiCategoryTree _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.numCategories = this._io.readU4le();
        this.numLanguages = this._io.readU4le();
        this.firstLanguageOffset = this._io.readU4le();
        this.maxLanguageLen = this._io.readU4le();
        this.languages = new ArrayList<LanguageDescriptor>();
        for (int i = 0; i < numLanguages(); i++) {
            LanguageDescriptor _t_languages = new LanguageDescriptor(this._io, this, _root);
            try {
                _t_languages._read();
            } finally {
                this.languages.add(_t_languages);
            }
        }
        this.categories = new ArrayList<CategoryRow>();
        for (int i = 0; i < numCategories(); i++) {
            CategoryRow _t_categories = new CategoryRow(this._io, this, _root);
            try {
                _t_categories._read();
            } finally {
                this.categories.add(_t_categories);
            }
        }
        this.childPoolRaw = this._io.readBytes(((Number) (firstLanguageOffset())).longValue() - ((16 + ((Number) (numLanguages())).longValue() * 12) + ((Number) (numCategories())).longValue() * 12));
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.languages.size(); i++) {
            this.languages.get(((Number) (i)).intValue())._fetchInstances();
        }
        for (int i = 0; i < this.categories.size(); i++) {
            this.categories.get(((Number) (i)).intValue())._fetchInstances();
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeU4le(this.numCategories);
        this._io.writeU4le(this.numLanguages);
        this._io.writeU4le(this.firstLanguageOffset);
        this._io.writeU4le(this.maxLanguageLen);
        for (int i = 0; i < this.languages.size(); i++) {
            this.languages.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
        for (int i = 0; i < this.categories.size(); i++) {
            this.categories.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
        this._io.writeBytes(this.childPoolRaw);
    }

    public void _check() {
        if (this.languages.size() != numLanguages())
            throw new ConsistencyError("languages", numLanguages(), this.languages.size());
        for (int i = 0; i < this.languages.size(); i++) {
            if (!Objects.equals(this.languages.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("languages", _root(), this.languages.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.languages.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("languages", this, this.languages.get(((Number) (i)).intValue())._parent());
        }
        if (this.categories.size() != numCategories())
            throw new ConsistencyError("categories", numCategories(), this.categories.size());
        for (int i = 0; i < this.categories.size(); i++) {
            if (!Objects.equals(this.categories.get(((Number) (i)).intValue())._root(), _root()))
                throw new ConsistencyError("categories", _root(), this.categories.get(((Number) (i)).intValue())._root());
            if (!Objects.equals(this.categories.get(((Number) (i)).intValue())._parent(), this))
                throw new ConsistencyError("categories", this, this.categories.get(((Number) (i)).intValue())._parent());
        }
        if (this.childPoolRaw.length != ((Number) (firstLanguageOffset())).longValue() - ((16 + ((Number) (numLanguages())).longValue() * 12) + ((Number) (numCategories())).longValue() * 12))
            throw new ConsistencyError("child_pool_raw", ((Number) (firstLanguageOffset())).longValue() - ((16 + ((Number) (numLanguages())).longValue() * 12) + ((Number) (numCategories())).longValue() * 12), this.childPoolRaw.length);
        _dirty = false;
    }
    public static class CategoryRow extends KaitaiStruct.ReadWrite {
        public static CategoryRow fromFile(String fileName) throws IOException {
            return new CategoryRow(new ByteBufferKaitaiStream(fileName));
        }
        public CategoryRow() {
            this(null, null, null);
        }

        public CategoryRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public CategoryRow(KaitaiStream _io, PoiCategoryTree _parent) {
            this(_io, _parent, null);
        }

        public CategoryRow(KaitaiStream _io, PoiCategoryTree _parent, PoiCategoryTree _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.categoryId = this._io.readU4le();
            this.searchRadiusMiles = this._io.readU4le();
            this.numChildren = this._io.readU2le();
            this.childOffsetRel16 = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
            children();
            if (this.children != null) {
                for (int i = 0; i < this.children.size(); i++) {
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteChildren = _enabledChildren;
            this._io.writeU4le(this.categoryId);
            this._io.writeU4le(this.searchRadiusMiles);
            this._io.writeU2le(this.numChildren);
            this._io.writeU2le(this.childOffsetRel16);
        }

        public void _check() {
            if (_enabledChildren) {
                if (numChildren() > 0) {
                    if (this.children.size() != numChildren())
                        throw new ConsistencyError("children", numChildren(), this.children.size());
                    for (int i = 0; i < this.children.size(); i++) {
                    }
                }
            }
            _dirty = false;
        }
        private List<Integer> children;
        private boolean _shouldWriteChildren = false;
        private boolean _enabledChildren = true;

        /**
         * Zero-based indices into root.categories.
         */
        public List<Integer> children() {
            if (_shouldWriteChildren)
                _writeChildren();
            if (this.children != null)
                return this.children;
            if (!_enabledChildren)
                return null;
            if (numChildren() > 0) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(16 + childOffsetRel16());
                this.children = new ArrayList<Integer>();
                for (int i = 0; i < numChildren(); i++) {
                    this.children.add(io.readU2le());
                }
                io.seek(_pos);
            }
            return this.children;
        }
        public void setChildren(List<Integer> _v) { _dirty = true; children = _v; }
        public void setChildren_Enabled(boolean _v) { _dirty = true; _enabledChildren = _v; }

        private void _writeChildren() {
            _shouldWriteChildren = false;
            if (numChildren() > 0) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(16 + childOffsetRel16());
                for (int i = 0; i < this.children.size(); i++) {
                    io.writeU2le(this.children.get(((Number) (i)).intValue()));
                }
                io.seek(_pos);
            }
        }
        private long categoryId;
        private long searchRadiusMiles;
        private int numChildren;
        private int childOffsetRel16;
        private PoiCategoryTree _root;
        private PoiCategoryTree _parent;

        /**
         * Numeric POI category ID (65535 denotes the root node).
         */
        public long categoryId() { return categoryId; }
        public void setCategoryId(long _v) { _dirty = true; categoryId = _v; }

        /**
         * Nearby search radius in miles (0 for root 65535).
         */
        public long searchRadiusMiles() { return searchRadiusMiles; }
        public void setSearchRadiusMiles(long _v) { _dirty = true; searchRadiusMiles = _v; }

        /**
         * Number of direct child row references.
         */
        public int numChildren() { return numChildren; }
        public void setNumChildren(int _v) { _dirty = true; numChildren = _v; }

        /**
         * Byte offset of child list relative to file offset 16.
         */
        public int childOffsetRel16() { return childOffsetRel16; }
        public void setChildOffsetRel16(int _v) { _dirty = true; childOffsetRel16 = _v; }
        public PoiCategoryTree _root() { return _root; }
        public void set_root(PoiCategoryTree _v) { _dirty = true; _root = _v; }
        public PoiCategoryTree _parent() { return _parent; }
        public void set_parent(PoiCategoryTree _v) { _dirty = true; _parent = _v; }
    }
    public static class LabelEntry extends KaitaiStruct.ReadWrite {
        public LabelEntry(int idx) {
            this(null, null, null, idx);
        }

        public LabelEntry(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public LabelEntry(KaitaiStream _io, PoiCategoryTree.LanguageBlock _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public LabelEntry(KaitaiStream _io, PoiCategoryTree.LanguageBlock _parent, PoiCategoryTree _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
            _dirty = false;
        }

        public void _fetchInstances() {
            text();
            if (this.text != null) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteText = _enabledText;
        }

        public void _check() {
            if (_enabledText) {
            }
            _dirty = false;
        }
        private Boolean hasLabel;
        public Boolean hasLabel() {
            if (this.hasLabel != null)
                return this.hasLabel;
            this.hasLabel = ((Number) (offset())).longValue() < _parent()._io().size();
            return this.hasLabel;
        }
        public void _invalidateHasLabel() { this.hasLabel = null; }
        private Integer offset;
        public Integer offset() {
            if (this.offset != null)
                return this.offset;
            this.offset = ((Number) (_parent().labelOffsets().get(((Number) (idx())).intValue()))).intValue();
            return this.offset;
        }
        public void _invalidateOffset() { this.offset = null; }
        private String text;
        private boolean _shouldWriteText = false;
        private boolean _enabledText = true;
        public String text() {
            if (_shouldWriteText)
                _writeText();
            if (this.text != null)
                return this.text;
            if (!_enabledText)
                return null;
            if (hasLabel()) {
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(offset());
                this.text = new String(io.readBytesTerm((byte) 0, false, true, true), StandardCharsets.UTF_8);
                io.seek(_pos);
            }
            return this.text;
        }
        public void setText(String _v) { _dirty = true; text = _v; }
        public void setText_Enabled(boolean _v) { _dirty = true; _enabledText = _v; }

        private void _writeText() {
            _shouldWriteText = false;
            if (hasLabel()) {
                KaitaiStream io = _parent()._io();
                long _pos = io.pos();
                io.seek(offset());
                if (KaitaiStream.byteArrayIndexOf((this.text).getBytes(Charset.forName("UTF-8")), ((byte) 0)) != -1)
                    throw new ConsistencyError("text", -1, KaitaiStream.byteArrayIndexOf((this.text).getBytes(Charset.forName("UTF-8")), ((byte) 0)));
                io.writeBytes((this.text).getBytes(Charset.forName("UTF-8")));
                io.writeU1(0);
                io.seek(_pos);
            }
        }
        private int idx;
        private PoiCategoryTree _root;
        private PoiCategoryTree.LanguageBlock _parent;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public PoiCategoryTree _root() { return _root; }
        public void set_root(PoiCategoryTree _v) { _dirty = true; _root = _v; }
        public PoiCategoryTree.LanguageBlock _parent() { return _parent; }
        public void set_parent(PoiCategoryTree.LanguageBlock _v) { _dirty = true; _parent = _v; }
    }
    public static class LanguageBlock extends KaitaiStruct.ReadWrite {
        public static LanguageBlock fromFile(String fileName) throws IOException {
            return new LanguageBlock(new ByteBufferKaitaiStream(fileName));
        }
        public LanguageBlock() {
            this(null, null, null);
        }

        public LanguageBlock(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LanguageBlock(KaitaiStream _io, PoiCategoryTree.LanguageDescriptor _parent) {
            this(_io, _parent, null);
        }

        public LanguageBlock(KaitaiStream _io, PoiCategoryTree.LanguageDescriptor _parent, PoiCategoryTree _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.labelOffsets = new ArrayList<Integer>();
            for (int i = 0; i < _root().numCategories(); i++) {
                this.labelOffsets.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.labelOffsets.size(); i++) {
            }
            labels();
            if (this.labels != null) {
                for (int i = 0; i < this.labels.size(); i++) {
                    this.labels.get(((Number) (i)).intValue())._fetchInstances();
                }
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteLabels = _enabledLabels;
            for (int i = 0; i < this.labelOffsets.size(); i++) {
                this._io.writeU2le(this.labelOffsets.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.labelOffsets.size() != _root().numCategories())
                throw new ConsistencyError("label_offsets", _root().numCategories(), this.labelOffsets.size());
            for (int i = 0; i < this.labelOffsets.size(); i++) {
            }
            if (_enabledLabels) {
                if (this.labels.size() != _root().numCategories())
                    throw new ConsistencyError("labels", _root().numCategories(), this.labels.size());
                for (int i = 0; i < this.labels.size(); i++) {
                    if (!Objects.equals(this.labels.get(((Number) (i)).intValue())._root(), _root()))
                        throw new ConsistencyError("labels", _root(), this.labels.get(((Number) (i)).intValue())._root());
                    if (!Objects.equals(this.labels.get(((Number) (i)).intValue())._parent(), this))
                        throw new ConsistencyError("labels", this, this.labels.get(((Number) (i)).intValue())._parent());
                    if (this.labels.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                        throw new ConsistencyError("labels", ((Number) (i)).intValue(), this.labels.get(((Number) (i)).intValue()).idx());
                }
            }
            _dirty = false;
        }
        private List<LabelEntry> labels;
        private boolean _shouldWriteLabels = false;
        private boolean _enabledLabels = true;
        public List<LabelEntry> labels() {
            if (_shouldWriteLabels)
                _writeLabels();
            if (this.labels != null)
                return this.labels;
            if (!_enabledLabels)
                return null;
            this.labels = new ArrayList<LabelEntry>();
            for (int i = 0; i < _root().numCategories(); i++) {
                LabelEntry _t_labels = new LabelEntry(this._io, this, _root, ((Number) (i)).intValue());
                try {
                    _t_labels._read();
                } finally {
                    this.labels.add(_t_labels);
                }
            }
            return this.labels;
        }
        public void setLabels(List<LabelEntry> _v) { _dirty = true; labels = _v; }
        public void setLabels_Enabled(boolean _v) { _dirty = true; _enabledLabels = _v; }

        private void _writeLabels() {
            _shouldWriteLabels = false;
            for (int i = 0; i < this.labels.size(); i++) {
                this.labels.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }
        private List<Integer> labelOffsets;
        private PoiCategoryTree _root;
        private PoiCategoryTree.LanguageDescriptor _parent;

        /**
         * Byte offsets within this language block (final entry equals block len_block when unlabelled).
         */
        public List<Integer> labelOffsets() { return labelOffsets; }
        public void setLabelOffsets(List<Integer> _v) { _dirty = true; labelOffsets = _v; }
        public PoiCategoryTree _root() { return _root; }
        public void set_root(PoiCategoryTree _v) { _dirty = true; _root = _v; }
        public PoiCategoryTree.LanguageDescriptor _parent() { return _parent; }
        public void set_parent(PoiCategoryTree.LanguageDescriptor _v) { _dirty = true; _parent = _v; }
    }
    public static class LanguageDescriptor extends KaitaiStruct.ReadWrite {
        public static LanguageDescriptor fromFile(String fileName) throws IOException {
            return new LanguageDescriptor(new ByteBufferKaitaiStream(fileName));
        }
        public LanguageDescriptor() {
            this(null, null, null);
        }

        public LanguageDescriptor(KaitaiStream _io) {
            this(_io, null, null);
        }

        public LanguageDescriptor(KaitaiStream _io, PoiCategoryTree _parent) {
            this(_io, _parent, null);
        }

        public LanguageDescriptor(KaitaiStream _io, PoiCategoryTree _parent, PoiCategoryTree _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.tagRaw = new String(this._io.readBytes(4), StandardCharsets.US_ASCII);
            this.lenBlock = this._io.readU4le();
            this.fileOffset = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
            block();
            if (this.block != null) {
                this.block._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            _shouldWriteBlock = _enabledBlock;
            this._io.writeBytes((this.tagRaw).getBytes(Charset.forName("ASCII")));
            this._io.writeU4le(this.lenBlock);
            this._io.writeU4le(this.fileOffset);
        }

        public void _check() {
            if ((this.tagRaw).getBytes(Charset.forName("ASCII")).length != 4)
                throw new ConsistencyError("tag_raw", 4, (this.tagRaw).getBytes(Charset.forName("ASCII")).length);
            if (_enabledBlock) {
                if (!Objects.equals(this.block._root(), _root()))
                    throw new ConsistencyError("block", _root(), this.block._root());
                if (!Objects.equals(this.block._parent(), this))
                    throw new ConsistencyError("block", this, this.block._parent());
            }
            _dirty = false;
        }
        private LanguageBlock block;
        private boolean _shouldWriteBlock = false;
        private boolean _enabledBlock = true;
        public LanguageBlock block() {
            if (_shouldWriteBlock)
                _writeBlock();
            if (this.block != null)
                return this.block;
            if (!_enabledBlock)
                return null;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(fileOffset());
            this._raw_block = io.readBytes(lenBlock());
            KaitaiStream _io__raw_block = new ByteBufferKaitaiStream(this._raw_block);
            this.block = new LanguageBlock(_io__raw_block, this, _root);
            this.block._read();
            io.seek(_pos);
            return this.block;
        }
        public void setBlock(LanguageBlock _v) { _dirty = true; block = _v; }
        public void setBlock_Enabled(boolean _v) { _dirty = true; _enabledBlock = _v; }

        private void _writeBlock() {
            _shouldWriteBlock = false;
            KaitaiStream io = _root()._io();
            long _pos = io.pos();
            io.seek(fileOffset());
            final KaitaiStream _io__raw_block = new ByteBufferKaitaiStream(lenBlock());
            io.addChildStream(_io__raw_block);
            {
                long _pos2 = io.pos();
                io.seek(io.pos() + (lenBlock()));
                final LanguageDescriptor _this = this;
                _io__raw_block.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                    @Override
                    protected void write(KaitaiStream parent) {
                        _this._raw_block = _io__raw_block.toByteArray();
                        if (_this._raw_block.length != lenBlock())
                            throw new ConsistencyError("raw(block)", lenBlock(), _this._raw_block.length);
                        parent.writeBytes(_this._raw_block);
                    }
                });
            }
            this.block._write_Seq(_io__raw_block);
            io.seek(_pos);
        }
        private String tagRaw;
        private long lenBlock;
        private long fileOffset;
        private PoiCategoryTree _root;
        private PoiCategoryTree _parent;
        private byte[] _raw_block;

        /**
         * 4-byte ASCII language tag (NUL-padded on A12 e.g. "ENG\0", 4-char truncated on K8 e.g. "ANZ-", "UK-E").
         */
        public String tagRaw() { return tagRaw; }
        public void setTagRaw(String _v) { _dirty = true; tagRaw = _v; }

        /**
         * Byte length of the language string block.
         */
        public long lenBlock() { return lenBlock; }
        public void setLenBlock(long _v) { _dirty = true; lenBlock = _v; }

        /**
         * Absolute file offset of the language string block.
         */
        public long fileOffset() { return fileOffset; }
        public void setFileOffset(long _v) { _dirty = true; fileOffset = _v; }
        public PoiCategoryTree _root() { return _root; }
        public void set_root(PoiCategoryTree _v) { _dirty = true; _root = _v; }
        public PoiCategoryTree _parent() { return _parent; }
        public void set_parent(PoiCategoryTree _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_block() { return _raw_block; }
        public void set_raw_Block(byte[] _v) { _dirty = true; _raw_block = _v; }
    }
    private long numCategories;
    private long numLanguages;
    private long firstLanguageOffset;
    private long maxLanguageLen;
    private List<LanguageDescriptor> languages;
    private List<CategoryRow> categories;
    private byte[] childPoolRaw;
    private PoiCategoryTree _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Number of category rows (176 on A12, 171 on K8; final row is root ID 65535).
     */
    public long numCategories() { return numCategories; }
    public void setNumCategories(long _v) { _dirty = true; numCategories = _v; }

    /**
     * Number of language blocks (3 on A12, 2 on K8).
     */
    public long numLanguages() { return numLanguages; }
    public void setNumLanguages(long _v) { _dirty = true; numLanguages = _v; }

    /**
     * Absolute file offset of the first language block (8-byte aligned).
     */
    public long firstLanguageOffset() { return firstLanguageOffset; }
    public void setFirstLanguageOffset(long _v) { _dirty = true; firstLanguageOffset = _v; }

    /**
     * Maximum len_block across all language descriptors.
     */
    public long maxLanguageLen() { return maxLanguageLen; }
    public void setMaxLanguageLen(long _v) { _dirty = true; maxLanguageLen = _v; }
    public List<LanguageDescriptor> languages() { return languages; }
    public void setLanguages(List<LanguageDescriptor> _v) { _dirty = true; languages = _v; }
    public List<CategoryRow> categories() { return categories; }
    public void setCategories(List<CategoryRow> _v) { _dirty = true; categories = _v; }

    /**
     * Contiguous u2 child row indices referenced by category_row.children plus zero-padding to first_language_offset.
     */
    public byte[] childPoolRaw() { return childPoolRaw; }
    public void setChildPoolRaw(byte[] _v) { _dirty = true; childPoolRaw = _v; }
    public PoiCategoryTree _root() { return _root; }
    public void set_root(PoiCategoryTree _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
