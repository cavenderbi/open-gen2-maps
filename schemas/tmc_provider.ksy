meta:
  id: tmc_provider
  title: Ford SYNC 2 TMCProvider.bin RSA-1024 Encrypted SQLite Container
  endian: le
doc: |
  Encrypted RDS-TMC provider lookup database stored at
  Data/traffic_data/TMCProvider.bin on EU F11 (19,072 bytes = 149 blocks ->
  17,408-byte SQLite DB) and ANZ K8 (15,744 bytes = 123 blocks -> 14,336-byte
  SQLite DB). Absent on NA cards (A4, A12), nav-probe-run, sync2, and
  card-image-archives.

  Container & RSA-1024 PKCS#1 v1.5 Layer (DecryptFile.dll / TMCClient.dll):
  - Headerless sequence of concatenated 128-byte Microsoft CryptoAPI
    CALG_RSA_KEYX (0x0000a400) RSA-1024 ciphertext blocks in little-endian
    integer byte order.
  - TMCClient.dll PrepareTMCProviderDB (0x42f88628) diffs <SDCardDBPath>/TMCProvider.bin
    against <VolatileDBPath>/TMCProvider.tmp in 8 KB chunks via 0x42f8827c; on
    mismatch or missing output it loads DecryptFile.dll and calls export
    DecryptFile (0x40b61008).
  - DecryptFile imports a 596-byte (0x254) RSA2 PRIVATEKEYBLOB embedded at
    file offset 0x1258 (1024-bit modulus, pubexp=65537), queries KP_BLOCKLEN
    (0x40b61188), and calls CryptDecrypt(..., Final=(rem <= chunk), ..., 117)
    at 0x40b61250 across 128-byte input blocks.
  - Every decrypted 128-byte block (big-endian RSA representative) conforms to
    strict PKCS#1 v1.5 Type 2 padding: 0x00 0x02 || PS (>=8 nonzero bytes) ||
    0x00 || PT (up to 117 plaintext bytes):
      * F11: 148 x 117B + 1 x 92B = 17,408B SQLite (PS lengths 8..33 bytes)
      * K8:  122 x 117B + 1 x 62B = 14,336B SQLite (PS lengths 8..63 bytes)

  Decrypted Inner SQLite 3 Database (both: page_size=1024, encoding=UTF-16le,
  user_version=0):
  - `tmc_keys` (256 rows, row-for-row identical between F11 and K8):
      DDL:
        CREATE TABLE tmc_keys(ServiceKey integer NOT NULL, ENCID integer NOT NULL,
          Rotate integer NOT NULL, Start integer NOT NULL, XOR integer NOT NULL,
          PRIMARY KEY (ServiceKey, ENCID))
      Autoindex: sqlite_autoindex_tmc_keys_1
      Coverage: ServiceKey 0..7 x ENCID 0..31; Rotate 0..15, Start 0..8, XOR 0..254.
  - `tmc_provider`:
      Autoindex: sqlite_autoindex_tmc_provider_1
      F11 (17 pages, schema_version=24, 51 rows across 29 country_id values;
        39 rows have sid IS NULL; real_ltn populated on 3 rows: FRA 29/32->32,
        LUX 2->1):
        CREATE TABLE tmc_provider(country_code integer NOT NULL DEFAULT NULL,
          country_id text NOT NULL, sid integer, ltn integer NOT NULL, name text,
          paid boolean NOT NULL, supported boolean NOT NULL, preferred boolean NOT NULL,
          real_ltn integer, service_key integer, PRIMARY KEY (country_code, sid, ltn))
      K8 (14 pages, schema_version=2, 9 rows: ACT/NSW/VIC/QLD/SA/WA/TAS/NT/NZL,
        all sid=1, name='Intelematics', paid=1, supported=1, preferred=1,
        real_ltn=NULL, service_key=4 for AU states and 7 for NZL):
        CREATE TABLE tmc_provider(country_code integer NOT NULL,
          country_id text NOT NULL, sid integer, ltn integer NOT NULL, name text NOT NULL,
          paid boolean NOT NULL, supported boolean NOT NULL, preferred boolean NOT NULL,
          real_ltn integer DEFAULT null, service_key integer DEFAULT null,
          PRIMARY KEY (country_code, sid, ltn))

  Runtime Queries in TMCClient.dll (via DataManager.dll SQL helpers prepared at
  0x42f8d5a8 from RT_STRING resources during TMCInitDatabase 0x42f8c228):
  - STR_ID 130 (0x82) GetTMCCountryInfo (0x42f86b44, call at 0x42f86bdc):
      SELECT country_code, sid, ltn, preferred FROM tmc_provider WHERE country_id=? AND supported;
  - STR_ID 122 (0x7a) GetTMCProviderServiceKey (0x42f86950, called from 0x42f892f0 @ 0x42f893f4):
      SELECT service_key FROM tmc_provider WHERE country_code=? AND sid=?;
  - STR_ID 160 (0xa0) key lookup in 0x42f892f0 (prepared at 0x42f89448):
      SELECT rotate, start, xor FROM tmc_keys WHERE servicekey=? AND encid=?;
      (Stores Rotate/Start/XOR bytes at ctx+0x688..0x68a with valid flag ctx+0x683=1.)
  - STR_ID 125 (0x7d) GetTMCAlternateLtnForProvider (0x42f86790, called from 0x42f892f0 @ 0x42f895d8):
      SELECT real_ltn FROM tmc_provider WHERE country_code=? AND sid=? AND ltn=?;
seq:
  - id: blocks
    type: rsa1024_block
    repeat: eos
instances:
  block_count:
    value: blocks.size
types:
  rsa1024_block:
    seq:
      - id: ciphertext_le
        size: 128
        doc: |
          Little-endian 1024-bit RSA-PKCS1v1.5 ciphertext block; decrypts to
          PKCS#1 v1.5 Type 2 padded plaintext containing up to 117 bytes of the
          inner SQLite 3 database.
