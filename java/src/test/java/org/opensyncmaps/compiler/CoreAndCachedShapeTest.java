package org.opensyncmaps.compiler;

import io.kaitai.struct.ByteBufferKaitaiStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.io.Bigend128;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.io.MsbBitWriter;
import org.opensyncmaps.compiler.io.QuadtreeCode;
import org.opensyncmaps.compiler.lmore.CachedShapePointCodec;
import org.opensyncmaps.compiler.lmore.CanonicalHuffmanTable;
import org.opensyncmaps.compiler.lmore.LmoreTablesBuilder;
import org.opensyncmaps.compiler.lmore.TableSymbol;
import org.opensyncmaps.kaitai.Bigend128S;
import org.opensyncmaps.kaitai.Bigend128U;
import org.opensyncmaps.kaitai.LmoreCachedShapePoint;
import org.opensyncmaps.kaitai.LmoreTables;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoreAndCachedShapeTest {
    private static final Path A4_LMORE = Path.of("/home/cavenderbi/cerf/build/research/nav-a4-card/NO NAME/Data/lmore_data");

    @Test
    void testBigend128MatchesKaitai() {
        long[] unsignedVals = {0, 1, 127, 128, 63038, (1L << 28) - 1, 0x00ff_ffff_ffffL};
        for (long v : unsignedVals) {
            byte[] enc = Bigend128.encodeUnsigned(v);
            assertEquals(v, Bigend128.decodeUnsigned(enc, 0).value());
            if (v <= Integer.MAX_VALUE) {
                Bigend128U ku = new Bigend128U(new ByteBufferKaitaiStream(enc));
                ku._read();
                assertEquals((int) v, ku.value());
            }
        }

        long[] signedVals = {0, 1, 63, 64, 128, -1, -63, -64, -128, -133, 1234567, -1234567};
        for (long v : signedVals) {
            byte[] enc = Bigend128.encodeSigned(v);
            assertEquals(v, Bigend128.decodeSigned(enc, 0).value());
            Bigend128S ks = new Bigend128S(new ByteBufferKaitaiStream(enc));
            ks._read();
            assertEquals((int) v, ks.value());
        }
    }

    @Test
    void testQuadtreePrecisionRoundTrip() {
        double lat = 35.78943;
        double lon = -78.78110;
        QuadtreeCode code = QuadtreeCode.encode(lat, lon, 18);
        assertEquals(18, code.depth());
        QuadtreeCode.DecodedCell cell = code.decode();
        assertTrue(cell.minLatE5() <= 3578943 && 3578943 <= cell.maxLatE5());
        assertTrue(cell.minLonE5() <= -7878110 && -7878110 <= cell.maxLonE5());
    }

    @Test
    void testHuffmanTableAndSymbolBuilderAgainstDonor() throws Exception {
        LmoreTables defaultTables = LmoreTablesBuilder.buildDefaultTables();
        defaultTables._check();
        ByteBufferKaitaiStream out = new ByteBufferKaitaiStream(4096);
        defaultTables._write(out);
        LmoreTables reparsed = new LmoreTables(new ByteBufferKaitaiStream(Arrays.copyOf(out.toByteArray(), out.pos())));
        reparsed._read();
        assertEquals(5, reparsed.tables().size());

        // Round-trip every symbol from donor A4 Tables 0..4 and rebuild canonical Table 0
        LmoreTables donor = new LmoreTables(new ByteBufferKaitaiStream(A4_LMORE.resolve("tables.binary").toString()));
        donor._read();
        for (int ti = 0; ti < 5; ti++) {
            CanonicalHuffmanTable tbl = CanonicalHuffmanTable.fromKaitai(donor.tables().get(ti));
            for (int si = 0; si < tbl.symbolCount(); si++) {
                if (si == tbl.sentinelIndex()) {
                    CanonicalHuffmanTable.EncodedCode c = tbl.encodeSentinel();
                    assertTrue(c.bitLength() > 0);
                } else {
                    CanonicalHuffmanTable.EncodedCode c = tbl.encode(si);
                    CanonicalHuffmanTable.DecodedSymbol dec = tbl.decode(c.leftAlignedCode());
                    assertEquals(c.bitLength(), dec.bitLength());
                    assertArrayEquals(tbl.symbol(si), dec.payload());
                }
            }
        }

        // Verify TableSymbol decode/encode on every A4 Table 0 entry
        CanonicalHuffmanTable t0 = CanonicalHuffmanTable.fromKaitai(donor.tables().get(0));
        List<CanonicalHuffmanTable.SymbolFreq> rebuiltEntries = new ArrayList<>();
        for (int i = 0; i < t0.symbolCount(); i++) {
            byte[] raw = t0.symbol(i);
            TableSymbol sym = TableSymbol.decode(raw);
            assertArrayEquals(sym.encode(t0.symbolStride()), raw);
            rebuiltEntries.add(new CanonicalHuffmanTable.SymbolFreq(raw, t0.symbolCount() - i));
        }
        CanonicalHuffmanTable builtT0 = CanonicalHuffmanTable.build(rebuiltEntries, 0xffff_ffffL);
        for (int i = 0; i < builtT0.symbolCount(); i++) {
            var code = builtT0.encode(i);
            assertArrayEquals(builtT0.symbol(i), builtT0.decode(code.leftAlignedCode()).payload());
        }
    }

    @Test
    void testMsbBitWriter() {
        MsbBitWriter w = new MsbBitWriter();
        w.writeBits(0b101, 3);
        w.writeLeftAlignedCode32(0b11001 << 27, 5);
        assertArrayEquals(new byte[]{(byte) 0b101_11001}, w.toByteArray());
    }

    @Test
    void testFileChannelKaitaiStreamWriteAndRead(@TempDir Path tmp) throws Exception {
        Path p = tmp.resolve("tables.bin");
        LmoreTables tbl = LmoreTablesBuilder.buildDefaultTables();
        try (FileChannelKaitaiStream ch = FileChannelKaitaiStream.openReadWrite(p, true)) {
            tbl._write(ch);
        }
        try (FileChannelKaitaiStream ch = FileChannelKaitaiStream.openReadOnly(p)) {
            LmoreTables readBack = new LmoreTables(ch);
            readBack._read();
            assertEquals(5, readBack.tables().size());
        }
    }

    @Test
    void testCachedShapePointDonorAndSampler() throws Exception {
        byte[] all = Files.readAllBytes(A4_LMORE.resolve("cached_shape_point.binary"));
        int pos = 0;
        int checked = 0;
        while (checked < 50 && pos + 4 <= all.length) {
            int streamLen = ByteBuffer.wrap(all, pos, 2).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xffff;
            if (pos + 4 + streamLen > all.length) {
                break;
            }
            byte[] slice = Arrays.copyOfRange(all, pos, pos + 4 + streamLen);
            LmoreCachedShapePoint orig = new LmoreCachedShapePoint(new ByteBufferKaitaiStream(slice));
            orig._read();
            List<CachedShapePointCodec.PointE5> pts = CachedShapePointCodec.decode(orig, false);
            LmoreCachedShapePoint rebuilt = CachedShapePointCodec.buildRecord(
                    pts, (int) orig.stream().baseLat(), (int) orig.stream().baseLon(), false);
            assertArrayEquals(slice, CachedShapePointCodec.serializeRecord(rebuilt));
            pos += 4 + streamLen;
            checked++;
        }
        assertTrue(checked > 0);

        // Synthetic 15 km polyline (> 9,999 m threshold)
        List<CachedShapePointCodec.PointE5> poly = new ArrayList<>();
        for (int i = 0; i <= 30; i++) {
            poly.add(new CachedShapePointCodec.PointE5(3570000 + i * 500, -7880000 + i * 200));
        }
        byte[] encoded = CachedShapePointCodec.encodeSampledLongRoad(poly, 15_000, true);
        LmoreCachedShapePoint parsed = new LmoreCachedShapePoint(new ByteBufferKaitaiStream(encoded));
        parsed._read();
        List<CachedShapePointCodec.PointE5> decoded = CachedShapePointCodec.decode(parsed, true);
        assertTrue(decoded.size() <= 11);
        assertEquals(poly.get(0), decoded.get(0));
        assertEquals(poly.get(poly.size() - 1), decoded.get(decoded.size() - 1));
    }
}
