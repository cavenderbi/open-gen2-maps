// This is a generated file! Please edit source .ksy file and use kaitai-struct-compiler to rebuild

package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import io.kaitai.struct.KaitaiStream;
import java.io.IOException;
import io.kaitai.struct.ConsistencyError;


/**
 * 256-byte raw RSA-2048/PKCS1v1.5 ciphertext block required in card root for
 * head-unit acceptance (docs/wolverine/SdCard.key.md, docs/06-sdcard-key-test.md).
 * Encrypts the plain decimal ASCII string of the SD card CID register's 32-bit
 * PSN field (bytes 9..12 of CID) under the embedded 2048-bit modulus (e = 0x10001).
 */
public class SdcardKey extends KaitaiStruct.ReadWrite {
    public static SdcardKey fromFile(String fileName) throws IOException {
        return new SdcardKey(new ByteBufferKaitaiStream(fileName));
    }
    public SdcardKey() {
        this(null, null, null);
    }

    public SdcardKey(KaitaiStream _io) {
        this(_io, null, null);
    }

    public SdcardKey(KaitaiStream _io, KaitaiStruct.ReadWrite _parent) {
        this(_io, _parent, null);
    }

    public SdcardKey(KaitaiStream _io, KaitaiStruct.ReadWrite _parent, SdcardKey _root) {
        super(_io);
        this._parent = _parent;
        this._root = _root == null ? this : _root;
    }
    public void _read() {
        this.rsa2048Ciphertext = this._io.readBytes(256);
        _dirty = false;
    }

    public void _fetchInstances() {
    }

    public void _write_Seq() {
        _assertNotDirty();
        this._io.writeBytes(this.rsa2048Ciphertext);
    }

    public void _check() {
        if (this.rsa2048Ciphertext.length != 256)
            throw new ConsistencyError("rsa2048_ciphertext", 256, this.rsa2048Ciphertext.length);
        _dirty = false;
    }
    private byte[] rsa2048Ciphertext;
    private SdcardKey _root;
    private KaitaiStruct.ReadWrite _parent;

    /**
     * Big-endian 2048-bit RSA-PKCS1v1.5 ciphertext (no DER/header wrapper).
     */
    public byte[] rsa2048Ciphertext() { return rsa2048Ciphertext; }
    public void setRsa2048Ciphertext(byte[] _v) { _dirty = true; rsa2048Ciphertext = _v; }
    public SdcardKey _root() { return _root; }
    public void set_root(SdcardKey _v) { _dirty = true; _root = _v; }
    public KaitaiStruct.ReadWrite _parent() { return _parent; }
    public void set_parent(KaitaiStruct.ReadWrite _v) { _dirty = true; _parent = _v; }
}
