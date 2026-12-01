package org.opensyncmaps.kaitai;

import io.kaitai.struct.ByteBufferKaitaiStream;
import io.kaitai.struct.KaitaiStream;
import io.kaitai.struct.KaitaiStruct;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Java Kaitai Struct classes generated from {@code schemas/*.ksy},
 * verifying round-trip and from-scratch Kaitai serialization on synthetic inputs.
 */
class KaitaiSchemasTest {

    @FunctionalInterface
    interface ReaderFactory<T extends KaitaiStruct.ReadWrite> {
        T create(KaitaiStream io);
    }

    private static <T extends KaitaiStruct.ReadWrite> T parseBytes(byte[] raw, ReaderFactory<T> factory) {
        T obj = factory.create(new ByteBufferKaitaiStream(raw));
        obj._read();
        return obj;
    }

    private static <T extends KaitaiStruct.ReadWrite> byte[] serializeRoundTrip(byte[] raw, ReaderFactory<T> factory) {
        T obj = factory.create(new ByteBufferKaitaiStream(raw));
        obj._read();
        obj._fetchInstances();
        obj._check();
        ByteBufferKaitaiStream out = new ByteBufferKaitaiStream(raw.length);
        obj._write(out);
        return out.toByteArray();
    }

    @Test
    void testVarintsAndRoundTrip() {
        record Vector(byte[] raw, int want) {}
        List<Vector> unsignedVectors = List.of(
                new Vector(new byte[]{(byte) 0x80}, 0),
                new Vector(new byte[]{(byte) 0xff}, 127),
                new Vector(new byte[]{0x01, (byte) 0x80}, 128),
                new Vector(new byte[]{0x00, (byte) 0x80}, 0),
                new Vector(new byte[]{0x01, 0x02, (byte) 0x83}, (1 << 14) | (2 << 7) | 3)
        );
        for (Vector v : unsignedVectors) {
            Bigend128U obj = parseBytes(v.raw(), Bigend128U::new);
            assertEquals(v.want(), obj.value());
            assertArrayEquals(v.raw(), serializeRoundTrip(v.raw(), Bigend128U::new));
        }

        List<Vector> signedVectors = List.of(
                new Vector(new byte[]{(byte) 0x80}, 0),
                new Vector(new byte[]{(byte) 0xbf}, 63),
                new Vector(new byte[]{(byte) 0xc1}, -1),
                new Vector(new byte[]{(byte) 0xff}, -63),
                new Vector(new byte[]{0x01, (byte) 0x80}, 128),
                new Vector(new byte[]{0x41, (byte) 0x80}, -128),
                new Vector(new byte[]{0x40, 0x01, (byte) 0x85}, -(128 + 5))
        );
        for (Vector v : signedVectors) {
            Bigend128S obj = parseBytes(v.raw(), Bigend128S::new);
            assertEquals(v.want(), obj.value());
            assertArrayEquals(v.raw(), serializeRoundTrip(v.raw(), Bigend128S::new));
        }
    }

    @Test
    void testConstructFromScratchSerialization() {
        PinpointBin pb = new PinpointBin();

        PinpointBin.PinpointRecord interior = new PinpointBin.PinpointRecord(null, pb, pb);
        interior.setMinLatE5(3700000);
        interior.setMinLonE5(-12250000);
        interior.setMaxLatE5(3701000);
        interior.setMaxLonE5(-12249000);
        interior.setFlag(1L);
        interior._check();

        PinpointBin.PinpointRecord border = new PinpointBin.PinpointRecord(null, pb, pb);
        border.setMinLatE5(3701000);
        border.setMinLonE5(-12250000);
        border.setMaxLatE5(3702000);
        border.setMaxLonE5(-12249000);
        border.setFlag(0L);
        border._check();

        pb.setRecords(List.of(interior, border));
        pb._check();

        ByteBufferKaitaiStream out = new ByteBufferKaitaiStream(40L);
        pb._write(out);
        byte[] encoded = out.toByteArray();
        assertEquals(40, encoded.length);

        PinpointBin parsed = parseBytes(encoded, PinpointBin::new);
        assertEquals(2, parsed.recordCount());
        assertTrue(parsed.records().get(0).isInterior());
        assertFalse(parsed.records().get(0).isBorder());
        assertTrue(parsed.records().get(1).isBorder());
        assertEquals(-12250000, parsed.records().get(0).minLonE5());
        assertEquals(3702000, parsed.records().get(1).maxLatE5());
    }
}
