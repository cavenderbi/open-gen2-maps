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


/**
 * Global edge pattern and profile table loaded by FUN_1050bb64 (initial block),
 * FUN_1050bac4 (profile row maxima), and FUN_10509310 / FUN_10509370 /
 * FUN_1050a198 / FUN_1050c930 (trailing per-tile pattern records) in
 * NavMapPluginMyGlobal.dll.
 * Verified against A4, A12, F11, and K8 donor cards with all 32-bit header,
 * edge_entry, profile_tuple (7 x u2 via 0x100d6684), and reference_word
 * bitfields fully accounted for (zero undocumented subfields).
 */
public class TrafficPattern extends KaitaiStruct.ReadWrite {
    public static TrafficPattern fromFile(String fileName) throws IOException {
        return new TrafficPattern(new ByteBufferKaitaiStream(fileName));
    }
    public TrafficPattern() {
        this(null, null, null);
    }

    public TrafficPattern(KaitaiStream _io) {
        this(_io, null, null);
    }

    public TrafficPattern(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public TrafficPattern(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, TrafficPattern _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.initialPayloadSize = this._io.readU4le();
        this.indexCount = this._io.readU4le();
        this.recordOffsets = new ArrayList<Long>();
        for (int i = 0; i < indexCount(); i++) {
            this.recordOffsets.add(this._io.readU4le());
        }
        this._raw_profileBlock = this._io.readBytes((4 + ((Number) (initialPayloadSize())).longValue()) - (((long) 8) + ((Number) (indexCount())).longValue() * ((long) 4)));
        KaitaiStream _io__raw_profileBlock = new ByteBufferKaitaiStream(this._raw_profileBlock);
        this.profileBlock = new ProfileTableBlock(_io__raw_profileBlock, this, _root);
        this.profileBlock._read();
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.recordOffsets.size(); i++) {
        }
        this.profileBlock._fetchInstances();
        tiles();
        if (this.tiles != null) {
            for (int i = 0; i < this.tiles.size(); i++) {
                this.tiles.get(((Number) (i)).intValue())._fetchInstances();
            }
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        _shouldWriteTiles = _enabledTiles;
        this._io.writeU4le(this.initialPayloadSize);
        this._io.writeU4le(this.indexCount);
        for (int i = 0; i < this.recordOffsets.size(); i++) {
            this._io.writeU4le(this.recordOffsets.get(((Number) (i)).intValue()));
        }
        final KaitaiStream _io__raw_profileBlock = new ByteBufferKaitaiStream((4 + ((Number) (initialPayloadSize())).longValue()) - (((long) 8) + ((Number) (indexCount())).longValue() * ((long) 4)));
        this._io.addChildStream(_io__raw_profileBlock);
        {
            long _pos2 = this._io.pos();
            this._io.seek(this._io.pos() + ((4 + ((Number) (initialPayloadSize())).longValue()) - (((long) 8) + ((Number) (indexCount())).longValue() * ((long) 4))));
            final TrafficPattern _this = this;
            _io__raw_profileBlock.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                @Override
                protected void write(KaitaiStream parent) {
                    _this._raw_profileBlock = _io__raw_profileBlock.toByteArray();
                    if (_this._raw_profileBlock.length != (4 + ((Number) (initialPayloadSize())).longValue()) - (((long) 8) + ((Number) (indexCount())).longValue() * ((long) 4)))
                        throw new ConsistencyError("raw(profile_block)", (4 + ((Number) (initialPayloadSize())).longValue()) - (((long) 8) + ((Number) (indexCount())).longValue() * ((long) 4)), _this._raw_profileBlock.length);
                    parent.writeBytes(_this._raw_profileBlock);
                }
            });
        }
        this.profileBlock._write_Seq(_io__raw_profileBlock);
    }

    public void _check() {
        if (this.recordOffsets.size() != indexCount())
            throw new ConsistencyError("record_offsets", indexCount(), this.recordOffsets.size());
        for (int i = 0; i < this.recordOffsets.size(); i++) {
        }
        if (!Objects.equals(this.profileBlock._root(), _root()))
            throw new ConsistencyError("profile_block", _root(), this.profileBlock._root());
        if (!Objects.equals(this.profileBlock._parent(), this))
            throw new ConsistencyError("profile_block", this, this.profileBlock._parent());
        if (_enabledTiles) {
            if (this.tiles.size() != tileCount())
                throw new ConsistencyError("tiles", tileCount(), this.tiles.size());
            for (int i = 0; i < this.tiles.size(); i++) {
                if (!Objects.equals(this.tiles.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("tiles", _root(), this.tiles.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.tiles.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("tiles", this, this.tiles.get(((Number) (i)).intValue())._parent());
                if (this.tiles.get(((Number) (i)).intValue()).idx() != ((Number) (i)).intValue())
                    throw new ConsistencyError("tiles", ((Number) (i)).intValue(), this.tiles.get(((Number) (i)).intValue()).idx());
            }
        }
        _dirty = false;
    }
    public static class EdgeEntry extends KaitaiStruct.ReadWrite {
        public static EdgeEntry fromFile(String fileName) throws IOException {
            return new EdgeEntry(new ByteBufferKaitaiStream(fileName));
        }
        public EdgeEntry() {
            this(null, null, null);
        }

        public EdgeEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public EdgeEntry(KaitaiStream _io, TrafficPattern.PatternTile _parent) {
            this(_io, _parent, null);
        }

        public EdgeEntry(KaitaiStream _io, TrafficPattern.PatternTile _parent, TrafficPattern _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.word0 = this._io.readU4le();
            this.word1 = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.word0);
            this._io.writeU4le(this.word1);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer defaultSpeedDir0;
        public Integer defaultSpeedDir0() {
            if (this.defaultSpeedDir0 != null)
                return this.defaultSpeedDir0;
            this.defaultSpeedDir0 = ((Number) (word1() & 255)).intValue();
            return this.defaultSpeedDir0;
        }
        public void _invalidateDefaultSpeedDir0() { this.defaultSpeedDir0 = null; }
        private Integer defaultSpeedDir1;
        public Integer defaultSpeedDir1() {
            if (this.defaultSpeedDir1 != null)
                return this.defaultSpeedDir1;
            this.defaultSpeedDir1 = ((Number) (word0() >> 24 & 255)).intValue();
            return this.defaultSpeedDir1;
        }
        public void _invalidateDefaultSpeedDir1() { this.defaultSpeedDir1 = null; }
        private Integer lengthM;
        public Integer lengthM() {
            if (this.lengthM != null)
                return this.lengthM;
            this.lengthM = ((Number) (word0() & 4194303)).intValue();
            return this.lengthM;
        }
        public void _invalidateLengthM() { this.lengthM = null; }
        private Boolean profileEnabledDir0;
        public Boolean profileEnabledDir0() {
            if (this.profileEnabledDir0 != null)
                return this.profileEnabledDir0;
            this.profileEnabledDir0 = (word0() & 8388608) != 0;
            return this.profileEnabledDir0;
        }
        public void _invalidateProfileEnabledDir0() { this.profileEnabledDir0 = null; }
        private Boolean profileEnabledDir1;
        public Boolean profileEnabledDir1() {
            if (this.profileEnabledDir1 != null)
                return this.profileEnabledDir1;
            this.profileEnabledDir1 = (word0() & 4194304) != 0;
            return this.profileEnabledDir1;
        }
        public void _invalidateProfileEnabledDir1() { this.profileEnabledDir1 = null; }
        private Integer refListIdxDir0;

        /**
         * 12-bit index into reference_words for direction 0 (0xfff = none).
         */
        public Integer refListIdxDir0() {
            if (this.refListIdxDir0 != null)
                return this.refListIdxDir0;
            this.refListIdxDir0 = ((Number) (word1() >> 20 & 4095)).intValue();
            return this.refListIdxDir0;
        }
        public void _invalidateRefListIdxDir0() { this.refListIdxDir0 = null; }
        private Integer refListIdxDir1;

        /**
         * 12-bit index into reference_words for direction 1 (0xfff = none).
         */
        public Integer refListIdxDir1() {
            if (this.refListIdxDir1 != null)
                return this.refListIdxDir1;
            this.refListIdxDir1 = ((Number) (word1() >> 8 & 4095)).intValue();
            return this.refListIdxDir1;
        }
        public void _invalidateRefListIdxDir1() { this.refListIdxDir1 = null; }
        private long word0;
        private long word1;
        private TrafficPattern _root;
        private TrafficPattern.PatternTile _parent;
        public long word0() { return word0; }
        public void setWord0(long _v) { _dirty = true; word0 = _v; }
        public long word1() { return word1; }
        public void setWord1(long _v) { _dirty = true; word1 = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern.PatternTile _parent() { return _parent; }
        public void set_parent(TrafficPattern.PatternTile _v) { _dirty = true; _parent = _v; }
    }
    public static class PatternTile extends KaitaiStruct.ReadWrite {
        public static PatternTile fromFile(String fileName) throws IOException {
            return new PatternTile(new ByteBufferKaitaiStream(fileName));
        }
        public PatternTile() {
            this(null, null, null);
        }

        public PatternTile(KaitaiStream _io) {
            this(_io, null, null);
        }

        public PatternTile(KaitaiStream _io, TrafficPattern.TileSlice _parent) {
            this(_io, _parent, null);
        }

        public PatternTile(KaitaiStream _io, TrafficPattern.TileSlice _parent, TrafficPattern _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.header = this._io.readU4le();
            this.edgeEntries = new ArrayList<EdgeEntry>();
            for (int i = 0; i < edgeCount(); i++) {
                EdgeEntry _t_edgeEntries = new EdgeEntry(this._io, this, _root);
                try {
                    _t_edgeEntries._read();
                } finally {
                    this.edgeEntries.add(_t_edgeEntries);
                }
            }
            this.baselineSpeeds = new ArrayList<U3Le>();
            for (int i = 0; i < edgeCount(); i++) {
                U3Le _t_baselineSpeeds = new U3Le(this._io, this, _root);
                try {
                    _t_baselineSpeeds._read();
                } finally {
                    this.baselineSpeeds.add(_t_baselineSpeeds);
                }
            }
            this.attributes = new ArrayList<Integer>();
            for (int i = 0; i < edgeCount(); i++) {
                this.attributes.add(this._io.readU1());
            }
            this.profileTuples = new ArrayList<ProfileTuple>();
            for (int i = 0; i < profileTupleCount(); i++) {
                ProfileTuple _t_profileTuples = new ProfileTuple(this._io, this, _root);
                try {
                    _t_profileTuples._read();
                } finally {
                    this.profileTuples.add(_t_profileTuples);
                }
            }
            this.referenceWords = new ArrayList<ReferenceWord>();
            for (int i = 0; i < refWordCount(); i++) {
                ReferenceWord _t_referenceWords = new ReferenceWord(this._io, this, _root);
                try {
                    _t_referenceWords._read();
                } finally {
                    this.referenceWords.add(_t_referenceWords);
                }
            }
            this.padding = this._io.readBytes(paddingLen());
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.edgeEntries.size(); i++) {
                this.edgeEntries.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.baselineSpeeds.size(); i++) {
                this.baselineSpeeds.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.attributes.size(); i++) {
            }
            for (int i = 0; i < this.profileTuples.size(); i++) {
                this.profileTuples.get(((Number) (i)).intValue())._fetchInstances();
            }
            for (int i = 0; i < this.referenceWords.size(); i++) {
                this.referenceWords.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.header);
            for (int i = 0; i < this.edgeEntries.size(); i++) {
                this.edgeEntries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.baselineSpeeds.size(); i++) {
                this.baselineSpeeds.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            for (int i = 0; i < this.attributes.size(); i++) {
                this._io.writeU1(this.attributes.get(((Number) (i)).intValue()));
            }
            for (int i = 0; i < this.profileTuples.size(); i++) {
                this.profileTuples.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (this.referenceWords.size() != refWordCount())
                throw new ConsistencyError("reference_words", refWordCount(), this.referenceWords.size());
            for (int i = 0; i < this.referenceWords.size(); i++) {
                this.referenceWords.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (this.padding.length != paddingLen())
                throw new ConsistencyError("padding", paddingLen(), this.padding.length);
            this._io.writeBytes(this.padding);
        }

        public void _check() {
            if (this.edgeEntries.size() != edgeCount())
                throw new ConsistencyError("edge_entries", edgeCount(), this.edgeEntries.size());
            for (int i = 0; i < this.edgeEntries.size(); i++) {
                if (!Objects.equals(this.edgeEntries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("edge_entries", _root(), this.edgeEntries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.edgeEntries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("edge_entries", this, this.edgeEntries.get(((Number) (i)).intValue())._parent());
            }
            if (this.baselineSpeeds.size() != edgeCount())
                throw new ConsistencyError("baseline_speeds", edgeCount(), this.baselineSpeeds.size());
            for (int i = 0; i < this.baselineSpeeds.size(); i++) {
                if (!Objects.equals(this.baselineSpeeds.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("baseline_speeds", _root(), this.baselineSpeeds.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.baselineSpeeds.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("baseline_speeds", this, this.baselineSpeeds.get(((Number) (i)).intValue())._parent());
            }
            if (this.attributes.size() != edgeCount())
                throw new ConsistencyError("attributes", edgeCount(), this.attributes.size());
            for (int i = 0; i < this.attributes.size(); i++) {
            }
            if (this.profileTuples.size() != profileTupleCount())
                throw new ConsistencyError("profile_tuples", profileTupleCount(), this.profileTuples.size());
            for (int i = 0; i < this.profileTuples.size(); i++) {
                if (!Objects.equals(this.profileTuples.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("profile_tuples", _root(), this.profileTuples.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.profileTuples.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("profile_tuples", this, this.profileTuples.get(((Number) (i)).intValue())._parent());
            }
            for (int i = 0; i < this.referenceWords.size(); i++) {
                if (!Objects.equals(this.referenceWords.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("reference_words", _root(), this.referenceWords.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.referenceWords.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("reference_words", this, this.referenceWords.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private Integer edgeCount;
        public Integer edgeCount() {
            if (this.edgeCount != null)
                return this.edgeCount;
            this.edgeCount = ((Number) (header() & 2047)).intValue();
            return this.edgeCount;
        }
        public void _invalidateEdgeCount() { this.edgeCount = null; }
        private Integer paddingLen;
        public Integer paddingLen() {
            if (this.paddingLen != null)
                return this.paddingLen;
            this.paddingLen = ((Number) (KaitaiStream.mod(remainingBytes(), 4))).intValue();
            return this.paddingLen;
        }
        public void _invalidatePaddingLen() { this.paddingLen = null; }
        private Integer profileTupleCount;
        public Integer profileTupleCount() {
            if (this.profileTupleCount != null)
                return this.profileTupleCount;
            this.profileTupleCount = ((Number) (header() >> 21 & 2047)).intValue();
            return this.profileTupleCount;
        }
        public void _invalidateProfileTupleCount() { this.profileTupleCount = null; }
        private Integer refWordCount;
        public Integer refWordCount() {
            if (this.refWordCount != null)
                return this.refWordCount;
            this.refWordCount = ((Number) ((remainingBytes() - paddingLen()) / 4)).intValue();
            return this.refWordCount;
        }
        public void _invalidateRefWordCount() { this.refWordCount = null; }
        private Integer remainingBytes;
        public Integer remainingBytes() {
            if (this.remainingBytes != null)
                return this.remainingBytes;
            this.remainingBytes = ((Number) (((Number) (_io().size())).longValue() - ((Number) (wordsStart())).longValue())).intValue();
            return this.remainingBytes;
        }
        public void _invalidateRemainingBytes() { this.remainingBytes = null; }
        private Integer splitCount;
        public Integer splitCount() {
            if (this.splitCount != null)
                return this.splitCount;
            this.splitCount = ((Number) (header() >> 11 & 1023)).intValue();
            return this.splitCount;
        }
        public void _invalidateSplitCount() { this.splitCount = null; }
        private Integer wordsStart;
        public Integer wordsStart() {
            if (this.wordsStart != null)
                return this.wordsStart;
            this.wordsStart = ((Number) ((((long) 4) + ((Number) (edgeCount())).longValue() * ((long) 12)) + ((Number) (profileTupleCount())).longValue() * ((long) 14))).intValue();
            return this.wordsStart;
        }
        public void _invalidateWordsStart() { this.wordsStart = null; }
        private long header;
        private List<EdgeEntry> edgeEntries;
        private List<U3Le> baselineSpeeds;
        private List<Integer> attributes;
        private List<ProfileTuple> profileTuples;
        private List<ReferenceWord> referenceWords;
        private byte[] padding;
        private TrafficPattern _root;
        private TrafficPattern.TileSlice _parent;
        public long header() { return header; }
        public void setHeader(long _v) { _dirty = true; header = _v; }
        public List<EdgeEntry> edgeEntries() { return edgeEntries; }
        public void setEdgeEntries(List<EdgeEntry> _v) { _dirty = true; edgeEntries = _v; }

        /**
         * Unsigned 24-bit speed operand (scaled by 1e-5 for m/s).
         */
        public List<U3Le> baselineSpeeds() { return baselineSpeeds; }
        public void setBaselineSpeeds(List<U3Le> _v) { _dirty = true; baselineSpeeds = _v; }

        /**
         * Unsigned auxiliary speed operand in km/h.
         */
        public List<Integer> attributes() { return attributes; }
        public void setAttributes(List<Integer> _v) { _dirty = true; attributes = _v; }
        public List<ProfileTuple> profileTuples() { return profileTuples; }
        public void setProfileTuples(List<ProfileTuple> _v) { _dirty = true; profileTuples = _v; }
        public List<ReferenceWord> referenceWords() { return referenceWords; }
        public void setReferenceWords(List<ReferenceWord> _v) { _dirty = true; referenceWords = _v; }

        /**
         * 0 or 2 zero alignment bytes completing the 4-byte-aligned interval.
         */
        public byte[] padding() { return padding; }
        public void setPadding(byte[] _v) { _dirty = true; padding = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern.TileSlice _parent() { return _parent; }
        public void set_parent(TrafficPattern.TileSlice _v) { _dirty = true; _parent = _v; }
    }
    public static class ProfileRow extends KaitaiStruct.ReadWrite {
        public static ProfileRow fromFile(String fileName) throws IOException {
            return new ProfileRow(new ByteBufferKaitaiStream(fileName));
        }
        public ProfileRow() {
            this(null, null, null);
        }

        public ProfileRow(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ProfileRow(KaitaiStream _io, TrafficPattern.ProfileTableBlock _parent) {
            this(_io, _parent, null);
        }

        public ProfileRow(KaitaiStream _io, TrafficPattern.ProfileTableBlock _parent, TrafficPattern _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.quarterHours = new ArrayList<Integer>();
            for (int i = 0; i < 96; i++) {
                this.quarterHours.add(this._io.readU1());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.quarterHours.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.quarterHours.size(); i++) {
                this._io.writeU1(this.quarterHours.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.quarterHours.size() != 96)
                throw new ConsistencyError("quarter_hours", 96, this.quarterHours.size());
            for (int i = 0; i < this.quarterHours.size(); i++) {
            }
            _dirty = false;
        }
        private List<Integer> quarterHours;
        private TrafficPattern _root;
        private TrafficPattern.ProfileTableBlock _parent;

        /**
         * 96 quarter-hour byte values (00:00..23:45).
         */
        public List<Integer> quarterHours() { return quarterHours; }
        public void setQuarterHours(List<Integer> _v) { _dirty = true; quarterHours = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern.ProfileTableBlock _parent() { return _parent; }
        public void set_parent(TrafficPattern.ProfileTableBlock _v) { _dirty = true; _parent = _v; }
    }
    public static class ProfileTableBlock extends KaitaiStruct.ReadWrite {
        public static ProfileTableBlock fromFile(String fileName) throws IOException {
            return new ProfileTableBlock(new ByteBufferKaitaiStream(fileName));
        }
        public ProfileTableBlock() {
            this(null, null, null);
        }

        public ProfileTableBlock(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ProfileTableBlock(KaitaiStream _io, TrafficPattern _parent) {
            this(_io, _parent, null);
        }

        public ProfileTableBlock(KaitaiStream _io, TrafficPattern _parent, TrafficPattern _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.headerRowBound = this._io.readU4le();
            this.rows = new ArrayList<ProfileRow>();
            {
                int i = 0;
                while (!this._io.isEof()) {
                    ProfileRow _t_rows = new ProfileRow(this._io, this, _root);
                    try {
                        _t_rows._read();
                    } finally {
                        this.rows.add(_t_rows);
                    }
                    i++;
                }
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.rows.size(); i++) {
                this.rows.get(((Number) (i)).intValue())._fetchInstances();
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.headerRowBound);
            for (int i = 0; i < this.rows.size(); i++) {
                if (this._io.isEof())
                    throw new ConsistencyError("rows", 0, this._io.size() - this._io.pos());
                this.rows.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
            if (!(this._io.isEof()))
                throw new ConsistencyError("rows", 0, this._io.size() - this._io.pos());
        }

        public void _check() {
            for (int i = 0; i < this.rows.size(); i++) {
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("rows", _root(), this.rows.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.rows.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("rows", this, this.rows.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private long headerRowBound;
        private List<ProfileRow> rows;
        private TrafficPattern _root;
        private TrafficPattern _parent;

        /**
         * Distinct row count / inclusive native maximum-builder bound (note A12 carries an extra duplicate physical row).
         */
        public long headerRowBound() { return headerRowBound; }
        public void setHeaderRowBound(long _v) { _dirty = true; headerRowBound = _v; }
        public List<ProfileRow> rows() { return rows; }
        public void setRows(List<ProfileRow> _v) { _dirty = true; rows = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern _parent() { return _parent; }
        public void set_parent(TrafficPattern _v) { _dirty = true; _parent = _v; }
    }
    public static class ProfileTuple extends KaitaiStruct.ReadWrite {
        public static ProfileTuple fromFile(String fileName) throws IOException {
            return new ProfileTuple(new ByteBufferKaitaiStream(fileName));
        }
        public ProfileTuple() {
            this(null, null, null);
        }

        public ProfileTuple(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ProfileTuple(KaitaiStream _io, TrafficPattern.PatternTile _parent) {
            this(_io, _parent, null);
        }

        public ProfileTuple(KaitaiStream _io, TrafficPattern.PatternTile _parent, TrafficPattern _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.daySelectors = new ArrayList<Integer>();
            for (int i = 0; i < 7; i++) {
                this.daySelectors.add(this._io.readU2le());
            }
            _dirty = false;
        }

        public void _fetchInstances() {
            for (int i = 0; i < this.daySelectors.size(); i++) {
            }
        }

        public void _write_Seq() {
            _assertNotDirty();
            for (int i = 0; i < this.daySelectors.size(); i++) {
                this._io.writeU2le(this.daySelectors.get(((Number) (i)).intValue()));
            }
        }

        public void _check() {
            if (this.daySelectors.size() != 7)
                throw new ConsistencyError("day_selectors", 7, this.daySelectors.size());
            for (int i = 0; i < this.daySelectors.size(); i++) {
            }
            _dirty = false;
        }
        private List<Integer> daySelectors;
        private TrafficPattern _root;
        private TrafficPattern.PatternTile _parent;

        /**
         * Seven profile row selectors in Sunday-through-Saturday order.
         */
        public List<Integer> daySelectors() { return daySelectors; }
        public void setDaySelectors(List<Integer> _v) { _dirty = true; daySelectors = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern.PatternTile _parent() { return _parent; }
        public void set_parent(TrafficPattern.PatternTile _v) { _dirty = true; _parent = _v; }
    }
    public static class ReferenceWord extends KaitaiStruct.ReadWrite {
        public static ReferenceWord fromFile(String fileName) throws IOException {
            return new ReferenceWord(new ByteBufferKaitaiStream(fileName));
        }
        public ReferenceWord() {
            this(null, null, null);
        }

        public ReferenceWord(KaitaiStream _io) {
            this(_io, null, null);
        }

        public ReferenceWord(KaitaiStream _io, TrafficPattern.PatternTile _parent) {
            this(_io, _parent, null);
        }

        public ReferenceWord(KaitaiStream _io, TrafficPattern.PatternTile _parent, TrafficPattern _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.raw = this._io.readU4le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU4le(this.raw);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer bit16;
        public Integer bit16() {
            if (this.bit16 != null)
                return this.bit16;
            this.bit16 = ((Number) (raw() >> 16 & 1)).intValue();
            return this.bit16;
        }
        public void _invalidateBit16() { this.bit16 = null; }
        private Integer bit17;
        public Integer bit17() {
            if (this.bit17 != null)
                return this.bit17;
            this.bit17 = ((Number) (raw() >> 17 & 1)).intValue();
            return this.bit17;
        }
        public void _invalidateBit17() { this.bit17 = null; }
        private Integer country;
        public Integer country() {
            if (this.country != null)
                return this.country;
            this.country = ((Number) (raw() >> 24 & 127)).intValue();
            return this.country;
        }
        public void _invalidateCountry() { this.country = null; }
        private Boolean hasContinuation;
        public Boolean hasContinuation() {
            if (this.hasContinuation != null)
                return this.hasContinuation;
            this.hasContinuation = raw() >> 31 != 0;
            return this.hasContinuation;
        }
        public void _invalidateHasContinuation() { this.hasContinuation = null; }
        private Integer pointId;
        public Integer pointId() {
            if (this.pointId != null)
                return this.pointId;
            this.pointId = ((Number) (raw() & 65535)).intValue();
            return this.pointId;
        }
        public void _invalidatePointId() { this.pointId = null; }
        private Integer region;
        public Integer region() {
            if (this.region != null)
                return this.region;
            this.region = ((Number) (raw() >> 18 & 63)).intValue();
            return this.region;
        }
        public void _invalidateRegion() { this.region = null; }
        private Integer tmcKey;
        public Integer tmcKey() {
            if (this.tmcKey != null)
                return this.tmcKey;
            this.tmcKey = ((Number) (raw() & 2147483647)).intValue();
            return this.tmcKey;
        }
        public void _invalidateTmcKey() { this.tmcKey = null; }
        private long raw;
        private TrafficPattern _root;
        private TrafficPattern.PatternTile _parent;
        public long raw() { return raw; }
        public void setRaw(long _v) { _dirty = true; raw = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern.PatternTile _parent() { return _parent; }
        public void set_parent(TrafficPattern.PatternTile _v) { _dirty = true; _parent = _v; }
    }
    public static class TileSlice extends KaitaiStruct.ReadWrite {
        public TileSlice(int idx) {
            this(null, null, null, idx);
        }

        public TileSlice(KaitaiStream _io, int idx) {
            this(_io, null, null, idx);
        }

        public TileSlice(KaitaiStream _io, TrafficPattern _parent, int idx) {
            this(_io, _parent, null, idx);
        }

        public TileSlice(KaitaiStream _io, TrafficPattern _parent, TrafficPattern _root, int idx) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.idx = idx;
        }
        public void _read() {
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
        }

        public void _check() {
            if (_enabledBody) {
                if (!(isEmpty())) {
                    if (!Objects.equals(this.body._root(), _root()))
                        throw new ConsistencyError("body", _root(), this.body._root());
                    if (!Objects.equals(this.body._parent(), this))
                        throw new ConsistencyError("body", this, this.body._parent());
                }
            }
            _dirty = false;
        }
        private PatternTile body;
        private boolean _shouldWriteBody = false;
        private boolean _enabledBody = true;
        public PatternTile body() {
            if (_shouldWriteBody)
                _writeBody();
            if (this.body != null)
                return this.body;
            if (!_enabledBody)
                return null;
            if (!(isEmpty())) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(startOffset());
                this._raw_body = io.readBytes(endOffset() - startOffset());
                KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(this._raw_body);
                this.body = new PatternTile(_io__raw_body, this, _root);
                this.body._read();
                io.seek(_pos);
            }
            return this.body;
        }
        public void setBody(PatternTile _v) { _dirty = true; body = _v; }
        public void setBody_Enabled(boolean _v) { _dirty = true; _enabledBody = _v; }

        private void _writeBody() {
            _shouldWriteBody = false;
            if (!(isEmpty())) {
                KaitaiStream io = _root()._io();
                long _pos = io.pos();
                io.seek(startOffset());
                final KaitaiStream _io__raw_body = new ByteBufferKaitaiStream(endOffset() - startOffset());
                io.addChildStream(_io__raw_body);
                {
                    long _pos2 = io.pos();
                    io.seek(io.pos() + (endOffset() - startOffset()));
                    final TileSlice _this = this;
                    _io__raw_body.setWriteBackHandler(new KaitaiStream.WriteBackHandler(_pos2) {
                        @Override
                        protected void write(KaitaiStream parent) {
                            _this._raw_body = _io__raw_body.toByteArray();
                            if (_this._raw_body.length != endOffset() - startOffset())
                                throw new ConsistencyError("raw(body)", endOffset() - startOffset(), _this._raw_body.length);
                            parent.writeBytes(_this._raw_body);
                        }
                    });
                }
                this.body._write_Seq(_io__raw_body);
                io.seek(_pos);
            }
        }
        private Long endOffset;
        public Long endOffset() {
            if (this.endOffset != null)
                return this.endOffset;
            this.endOffset = ((Number) (_parent().recordOffsets().get(((Number) (idx() + 1)).intValue()))).longValue();
            return this.endOffset;
        }
        public void _invalidateEndOffset() { this.endOffset = null; }
        private Boolean isEmpty;
        public Boolean isEmpty() {
            if (this.isEmpty != null)
                return this.isEmpty;
            this.isEmpty = startOffset() == endOffset();
            return this.isEmpty;
        }
        public void _invalidateIsEmpty() { this.isEmpty = null; }
        private Long startOffset;
        public Long startOffset() {
            if (this.startOffset != null)
                return this.startOffset;
            this.startOffset = ((Number) (_parent().recordOffsets().get(((Number) (idx())).intValue()))).longValue();
            return this.startOffset;
        }
        public void _invalidateStartOffset() { this.startOffset = null; }
        private int idx;
        private TrafficPattern _root;
        private TrafficPattern _parent;
        private byte[] _raw_body;
        public int idx() { return idx; }
        public void setIdx(int _v) { _dirty = true; idx = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern _parent() { return _parent; }
        public void set_parent(TrafficPattern _v) { _dirty = true; _parent = _v; }
        public byte[] _raw_body() { return _raw_body; }
        public void set_raw_Body(byte[] _v) { _dirty = true; _raw_body = _v; }
    }
    public static class U3Le extends KaitaiStruct.ReadWrite {
        public static U3Le fromFile(String fileName) throws IOException {
            return new U3Le(new ByteBufferKaitaiStream(fileName));
        }
        public U3Le() {
            this(null, null, null);
        }

        public U3Le(KaitaiStream _io) {
            this(_io, null, null);
        }

        public U3Le(KaitaiStream _io, TrafficPattern.PatternTile _parent) {
            this(_io, _parent, null);
        }

        public U3Le(KaitaiStream _io, TrafficPattern.PatternTile _parent, TrafficPattern _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.b0 = this._io.readU1();
            this.b1 = this._io.readU1();
            this.b2 = this._io.readU1();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU1(this.b0);
            this._io.writeU1(this.b1);
            this._io.writeU1(this.b2);
        }

        public void _check() {
            _dirty = false;
        }
        private Integer value;
        public Integer value() {
            if (this.value != null)
                return this.value;
            this.value = ((Number) ((((Number) (b0())).longValue() | ((Number) (b1())).longValue() << 8) | ((Number) (b2())).longValue() << 16)).intValue();
            return this.value;
        }
        public void _invalidateValue() { this.value = null; }
        private int b0;
        private int b1;
        private int b2;
        private TrafficPattern _root;
        private TrafficPattern.PatternTile _parent;
        public int b0() { return b0; }
        public void setB0(int _v) { _dirty = true; b0 = _v; }
        public int b1() { return b1; }
        public void setB1(int _v) { _dirty = true; b1 = _v; }
        public int b2() { return b2; }
        public void setB2(int _v) { _dirty = true; b2 = _v; }
        public TrafficPattern _root() { return _root; }
        public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
        public TrafficPattern.PatternTile _parent() { return _parent; }
        public void set_parent(TrafficPattern.PatternTile _v) { _dirty = true; _parent = _v; }
    }
    private Integer tileCount;
    public Integer tileCount() {
        if (this.tileCount != null)
            return this.tileCount;
        this.tileCount = ((Number) (((Number) (indexCount())).intValue() - 1)).intValue();
        return this.tileCount;
    }
    public void _invalidateTileCount() { this.tileCount = null; }
    private List<TileSlice> tiles;
    private boolean _shouldWriteTiles = false;
    private boolean _enabledTiles = true;
    public List<TileSlice> tiles() {
        if (_shouldWriteTiles)
            _writeTiles();
        if (this.tiles != null)
            return this.tiles;
        if (!_enabledTiles)
            return null;
        this.tiles = new ArrayList<TileSlice>();
        for (int i = 0; i < tileCount(); i++) {
            TileSlice _t_tiles = new TileSlice(this._io, this, _root, ((Number) (i)).intValue());
            try {
                _t_tiles._read();
            } finally {
                this.tiles.add(_t_tiles);
            }
        }
        return this.tiles;
    }
    public void setTiles(List<TileSlice> _v) { _dirty = true; tiles = _v; }
    public void setTiles_Enabled(boolean _v) { _dirty = true; _enabledTiles = _v; }

    private void _writeTiles() {
        _shouldWriteTiles = false;
        for (int i = 0; i < this.tiles.size(); i++) {
            this.tiles.get(((Number) (i)).intValue())._write_Seq(this._io);
        }
    }
    private long initialPayloadSize;
    private long indexCount;
    private List<Long> recordOffsets;
    private ProfileTableBlock profileBlock;
    private TrafficPattern _root;
    private KaitaiStruct.ReadWrite _parent;
    private byte[] _raw_profileBlock;

    /**
     * Byte length of initial index + profile payload following this word.
     */
    public long initialPayloadSize() { return initialPayloadSize; }
    public void setInitialPayloadSize(long _v) { _dirty = true; initialPayloadSize = _v; }

    /**
     * Number of u32 offsets (tile_count + 1, including file-end sentinel).
     */
    public long indexCount() { return indexCount; }
    public void setIndexCount(long _v) { _dirty = true; indexCount = _v; }

    /**
     * Absolute file offsets partitioning the trailing pattern records.
     */
    public List<Long> recordOffsets() { return recordOffsets; }
    public void setRecordOffsets(List<Long> _v) { _dirty = true; recordOffsets = _v; }
    public ProfileTableBlock profileBlock() { return profileBlock; }
    public void setProfileBlock(ProfileTableBlock _v) { _dirty = true; profileBlock = _v; }
    public TrafficPattern _root() { return _root; }
    public void set_root(TrafficPattern _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    public byte[] _raw_profileBlock() { return _raw_profileBlock; }
    public void set_raw_ProfileBlock(byte[] _v) { _dirty = true; _raw_profileBlock = _v; }
}
