meta:
  id: sdcard_key
  title: Ford SYNC 2 SdCard.key RSA-2048 License Block
  endian: le
doc: |
  256-byte raw RSA-2048/PKCS1v1.5 ciphertext block required in card root for
  head-unit acceptance (docs/wolverine/SdCard.key.md, docs/06-sdcard-key-test.md).
  Encrypts the plain decimal ASCII string of the SD card CID register's 32-bit
  PSN field (bytes 9..12 of CID) under the embedded 2048-bit modulus (e = 0x10001).
seq:
  - id: rsa2048_ciphertext
    size: 256
    doc: Big-endian 2048-bit RSA-PKCS1v1.5 ciphertext (no DER/header wrapper).
