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
 * Flat little-endian unsigned 16-bit integer (u2le) routing-cost weight array
 * stored in Data/shortcut_weight/<profile>{eco,acc}_weight.binary.
 * No header or footer exists; entries run contiguously from byte 0 to EOF
 * (odd entry counts such as A12's 12,024,463 entries are valid).
 * 
 * Addressing:
 * - Non-base graph shards (lmore_data/data.binary1..12) declare a contiguous
 *   block [weight_start_entry, weight_start_entry + weight_entry_count) in their
 *   nonbase_preamble; compressed road headers supply local_index (u2le),
 *   addressing global entry (weight_start_entry + local_index) at byte offset
 *   2 * (weight_start_entry + local_index) (verified via 0x104e2858).
 * 
 * Native consumer signed vs unsigned / high-bit semantics (doc 09, 0x104e33a0,
 * 0x104e3638, 0x104e36cc, 0x104e37c4):
 * - On disk, each word is an unsigned 16-bit scalar (not a 1+15 bitfield).
 * - Warm cache lookup (0x104e33a0) sign-extends the cached 16-bit word as s2le
 *   (-32768..32767). Because 0x104e3638 tests `(int)cached <= 0`, any word
 *   with bit 15 set (raw_word >= 32768, seen 13,659 times in A4 BEV ECO up to
 *   65522) or raw_word == 0 triggers a cold block reload and returns the
 *   unsigned u2le value via `(uint)*(ushort *)`, which 0x104e36cc / 0x104e37c4
 *   then consume as a positive integer (e.g. A4 BEV 64023 -> 7, 65522 -> 8).
 */
public class ShortcutWeight extends KaitaiStruct.ReadWrite {
    public static ShortcutWeight fromFile(String fileName) throws IOException {
        return new ShortcutWeight(new ByteBufferKaitaiStream(fileName));
    }
    public ShortcutWeight() {
        this(null, null, null);
    }

    public ShortcutWeight(KaitaiStream _io) {
        this(_io, null, null);
    }

    public ShortcutWeight(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public ShortcutWeight(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, ShortcutWeight _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.entries = new ArrayList<Integer>();
        {
            int i = 0;
            while (!this._io.isEof()) {
                this.entries.add(this._io.readU2le());
                i++;
            }
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        for (int i = 0; i < this.entries.size(); i++) {
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        for (int i = 0; i < this.entries.size(); i++) {
            if (this._io.isEof())
                throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
            this._io.writeU2le(this.entries.get(((Number) (i)).intValue()));
        }
        if (!(this._io.isEof()))
            throw new ConsistencyError("entries", 0, this._io.size() - this._io.pos());
    }

    public void _check() {
        for (int i = 0; i < this.entries.size(); i++) {
        }
        _dirty = false;
    }

    /**
     * Contiguous shard weight block of `num_entries` weight_entry records,
     * addressed at byte offset `2 * weight_start_entry` via lmore_data_shard
     * nonbase_preamble.
     */
    public static class WeightBlock extends KaitaiStruct.ReadWrite {
        public WeightBlock(long numEntries) {
            this(null, null, null, numEntries);
        }

        public WeightBlock(KaitaiStream _io, long numEntries) {
            this(_io, null, null, numEntries);
        }

        public WeightBlock(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, long numEntries) {
            this(_io, _parent, null, numEntries);
        }

        public WeightBlock(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, ShortcutWeight _root, long numEntries) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
            this.numEntries = numEntries;
        }
        public void _read() {
            this.entries = new ArrayList<WeightEntry>();
            for (int i = 0; i < numEntries(); i++) {
                WeightEntry _t_entries = new WeightEntry(this._io, this, _root);
                try {
                    _t_entries._read();
                } finally {
                    this.entries.add(_t_entries);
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
                this.entries.get(((Number) (i)).intValue())._write_Seq(this._io);
            }
        }

        public void _check() {
            if (this.entries.size() != numEntries())
                throw new ConsistencyError("entries", numEntries(), this.entries.size());
            for (int i = 0; i < this.entries.size(); i++) {
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._root(), _root()))
                    throw new ConsistencyError("entries", _root(), this.entries.get(((Number) (i)).intValue())._root());
                if (!Objects.equals(this.entries.get(((Number) (i)).intValue())._parent(), this))
                    throw new ConsistencyError("entries", this, this.entries.get(((Number) (i)).intValue())._parent());
            }
            _dirty = false;
        }
        private List<WeightEntry> entries;
        private long numEntries;
        private ShortcutWeight _root;
        private KaitaiStruct.ReadWrite _parent;
        public List<WeightEntry> entries() { return entries; }
        public void setEntries(List<WeightEntry> _v) { _dirty = true; entries = _v; }
        public long numEntries() { return numEntries; }
        public void setNumEntries(long _v) { _dirty = true; numEntries = _v; }
        public ShortcutWeight _root() { return _root; }
        public void set_root(ShortcutWeight _v) { _dirty = true; _root = _v; }
        public KaitaiStruct.ReadWrite _parent() { return _parent; }
        public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
    }

    /**
     * Single 2-byte weight entry with native signed/high-bit interpretation
     * from NavMapPluginMyGlobal.dll (0x104e33a0 / 0x104e3638 / 0x104e36cc).
     */
    public static class WeightEntry extends KaitaiStruct.ReadWrite {
        public static WeightEntry fromFile(String fileName) throws IOException {
            return new WeightEntry(new ByteBufferKaitaiStream(fileName));
        }
        public WeightEntry() {
            this(null, null, null);
        }

        public WeightEntry(KaitaiStream _io) {
            this(_io, null, null);
        }

        public WeightEntry(KaitaiStream _io, ShortcutWeight.WeightBlock _parent) {
            this(_io, _parent, null);
        }

        public WeightEntry(KaitaiStream _io, ShortcutWeight.WeightBlock _parent, ShortcutWeight _root) {
            super(_io);
            this._parent = _parent;
            this._root = _root;
        }
        public void _read() {
            this.rawWord = this._io.readU2le();
            _dirty = false;
        }

        public void _fetchInstances() {
        }

        public void _write_Seq() {
            _assertNotDirty();
            this._io.writeU2le(this.rawWord);
        }

        public void _check() {
            _dirty = false;
        }
        private Boolean highBitSet;

        /**
         * Bit 15 (MSB of u2le word). When set (32768..65535, observed 13,659
         * times in A4 beveco_weight.binary), warm-cache s2le sign-extension
         * yields a negative int, forcing 0x104e3638 to reload and return the
         * full unsigned 16-bit value.
         */
        public Boolean highBitSet() {
            if (this.highBitSet != null)
                return this.highBitSet;
            this.highBitSet = (rawWord() & 32768) != 0;
            return this.highBitSet;
        }
        public void _invalidateHighBitSet() { this.highBitSet = null; }
        private Boolean isU16Max;

        /**
         * Maximum 16-bit value 0xffff (unobserved on stock A4/A12/K8 arrays).
         */
        public Boolean isU16Max() {
            if (this.isU16Max != null)
                return this.isU16Max;
            this.isU16Max = rawWord() == 65535;
            return this.isU16Max;
        }
        public void _invalidateIsU16Max() { this.isU16Max = null; }
        private Boolean isZero;

        /**
         * Zero entry (0x104e36cc returns 0x7fffffff if ever returned as 0).
         */
        public Boolean isZero() {
            if (this.isZero != null)
                return this.isZero;
            this.isZero = rawWord() == 0;
            return this.isZero;
        }
        public void _invalidateIsZero() { this.isZero = null; }
        private Integer low15;

        /**
         * Low 15 bits (bits 14..0). Exposed for bit-level inspection only;
         * native consumers do NOT mask off bit 15 during cost calculation.
         */
        public Integer low15() {
            if (this.low15 != null)
                return this.low15;
            this.low15 = ((Number) (rawWord() & 32767)).intValue();
            return this.low15;
        }
        public void _invalidateLow15() { this.low15 = null; }
        private Short signedWord;

        /**
         * Signed 16-bit (s2le) interpretation matching warm-cache read
         * 0x104e33a0 (`(int)*(short *)`).
         */
        public Short signedWord() {
            if (this.signedWord != null)
                return this.signedWord;
            this.signedWord = ((Number) (((Number) ((((Number) (rawWord())).intValue() ^ 32768) - 32768)).shortValue())).shortValue();
            return this.signedWord;
        }
        public void _invalidateSignedWord() { this.signedWord = null; }
        private Boolean triggersCacheReload;

        /**
         * True when 0x104e33a0 returns <= 0 (raw_word == 0 or bit 15 set),
         * causing 0x104e3638 to bypass the warm hit and reload the block.
         */
        public Boolean triggersCacheReload() {
            if (this.triggersCacheReload != null)
                return this.triggersCacheReload;
            this.triggersCacheReload =  ((rawWord() == 0) || (highBitSet())) ;
            return this.triggersCacheReload;
        }
        public void _invalidateTriggersCacheReload() { this.triggersCacheReload = null; }
        private int rawWord;
        private ShortcutWeight _root;
        private ShortcutWeight.WeightBlock _parent;

        /**
         * Little-endian unsigned 16-bit weight word (0..65535).
         */
        public int rawWord() { return rawWord; }
        public void setRawWord(int _v) { _dirty = true; rawWord = _v; }
        public ShortcutWeight _root() { return _root; }
        public void set_root(ShortcutWeight _v) { _dirty = true; _root = _v; }
        public ShortcutWeight.WeightBlock _parent() { return _parent; }
        public void set_parent(ShortcutWeight.WeightBlock _v) { _dirty = true; _parent = _v; }
    }
    private Integer entryCount;
    public Integer entryCount() {
        if (this.entryCount != null)
            return this.entryCount;
        this.entryCount = ((Number) (entries().size())).intValue();
        return this.entryCount;
    }
    public void _invalidateEntryCount() { this.entryCount = null; }
    private List<Integer> entries;
    private ShortcutWeight _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Flat array of little-endian unsigned 16-bit weight entries.
     */
    public List<Integer> entries() { return entries; }
    public void setEntries(List<Integer> _v) { _dirty = true; entries = _v; }
    public ShortcutWeight _root() { return _root; }
    public void set_root(ShortcutWeight _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
