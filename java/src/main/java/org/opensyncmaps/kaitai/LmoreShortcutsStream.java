// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import java.util.ArrayList;
import io.kaitai.struct.ConsistencyError;
import java.util.List;


/**
 * Single counted path-step stream in shortcuts.binary at absolute byte offset
 * shard.shortcut_base_offset + compressed_road.field_0x78 (loaded by 0x103ae0b4).
 */
public class LmoreShortcutsStream extends KaitaiStruct.ReadWrite {
    public static LmoreShortcutsStream fromFile(String fileName) throws IOException {
        return new LmoreShortcutsStream(new ByteBufferKaitaiStream(fileName));
    }
    public LmoreShortcutsStream() {
        this(null, null, null);
    }

    public LmoreShortcutsStream(KaitaiStream _io) {
        this(_io, null, null);
    }

    public LmoreShortcutsStream(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public LmoreShortcutsStream(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, LmoreShortcutsStream _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.stepCount = new Bigend128U(this._io);
        this.stepCount._read();
        this.steps = new ArrayList<Integer>();
        for (int i = 0; i < stepCount().value(); i++) {
            this.steps.add(this._io.readU1());
        }
        _dirty = false;
    }

    public void _fetchInstances() {
        this.stepCount._fetchInstances();
        for (int i = 0; i < this.steps.size(); i++) {
        }
    }

    public void _write_Seq() {
        _assertNotDirty();
        this.stepCount._write_Seq(this._io);
        for (int i = 0; i < this.steps.size(); i++) {
            this._io.writeU1(this.steps.get(((Number) (i)).intValue()));
        }
    }

    public void _check() {
        if (this.steps.size() != stepCount().value())
            throw new ConsistencyError("steps", stepCount().value(), this.steps.size());
        for (int i = 0; i < this.steps.size(); i++) {
        }
        _dirty = false;
    }
    private Bigend128U stepCount;
    private List<Integer> steps;
    private LmoreShortcutsStream _root;
    private KaitaiStruct.ReadWrite _parent;
    public Bigend128U stepCount() { return stepCount; }
    public void setStepCount(Bigend128U _v) { _dirty = true; stepCount = _v; }
    public List<Integer> steps() { return steps; }
    public void setSteps(List<Integer> _v) { _dirty = true; steps = _v; }
    public LmoreShortcutsStream _root() { return _root; }
    public void set_root(LmoreShortcutsStream _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
