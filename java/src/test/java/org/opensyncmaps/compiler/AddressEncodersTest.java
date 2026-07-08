package org.opensyncmaps.compiler;

import org.junit.jupiter.api.Test;
import org.opensyncmaps.compiler.lmore.Bits414Codec;
import org.opensyncmaps.compiler.lmore.CanonicalHuffmanTable;
import org.opensyncmaps.compiler.lmore.LmoreTablesBuilder;
import org.opensyncmaps.compiler.lmore.TableSymbol;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AddressEncodersTest {

    private static List<CanonicalHuffmanTable> buildAddressTables() {
        List<CanonicalHuffmanTable.SymbolFreq> t0Entries = List.of(
                new CanonicalHuffmanTable.SymbolFreq(Bits414Codec.numericSymbol(true, TableSymbol.PARITY_ODD, false, 0).encode(5), 50),
                new CanonicalHuffmanTable.SymbolFreq(Bits414Codec.numericSymbol(false, 0, true, TableSymbol.PARITY_EVEN).encode(5), 40),
                new CanonicalHuffmanTable.SymbolFreq(Bits414Codec.numericSymbol(true, TableSymbol.PARITY_ODD, true, TableSymbol.PARITY_EVEN).encode(5), 30),
                new CanonicalHuffmanTable.SymbolFreq(new TableSymbol(new boolean[12], 0, 0, 0, 0, 0, 0, 0).encode(5), 25),
                new CanonicalHuffmanTable.SymbolFreq(Bits414Codec.textSymbol(true, false).encode(5), 15),
                new CanonicalHuffmanTable.SymbolFreq(Bits414Codec.textSymbol(true, true).encode(5), 10)
        );
        CanonicalHuffmanTable t0 = CanonicalHuffmanTable.build(t0Entries, 0xffff_ffffL);

        // Delta tables 1 and 2 with common small deltas + last entry as sentinel
        CanonicalHuffmanTable t1 = buildDeltaTable(new short[]{1, 2, 10, 98, 0});
        CanonicalHuffmanTable t2 = buildDeltaTable(new short[]{0, 2, 4, 18, 98, 0});
        List<CanonicalHuffmanTable> def = new ArrayList<>();
        var dummy = CanonicalHuffmanTable.build(
                List.of(new CanonicalHuffmanTable.SymbolFreq(new byte[]{0, 0, 0, 0}, 1)), 1);
        var dummy2 = CanonicalHuffmanTable.build(
                List.of(new CanonicalHuffmanTable.SymbolFreq(new byte[]{0, 0}, 1)), 1);
        def.add(t0);
        def.add(t1);
        def.add(t2);
        def.add(dummy);
        def.add(dummy2);
        LmoreTablesBuilder.assemble(def); // validates 5 non-empty tables
        return def;
    }

    private static CanonicalHuffmanTable buildDeltaTable(short[] deltasWithSentinelLast) {
        List<CanonicalHuffmanTable.SymbolFreq> entries = new ArrayList<>();
        for (int i = 0; i < deltasWithSentinelLast.length; i++) {
            byte[] p = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(deltasWithSentinelLast[i]).array();
            entries.add(new CanonicalHuffmanTable.SymbolFreq(p, 100L - i * 10L));
        }
        return CanonicalHuffmanTable.build(entries, deltasWithSentinelLast.length - 1);
    }

    @Test
    void testNumericSentinelExplicitAndInheritedRoundTrip() {
        List<CanonicalHuffmanTable> tables = buildAddressTables();

        // 1. Inherited-name numeric ranges (left-only, right-only, both + sentinel escape delta > 32767)
        TableSymbol symL = Bits414Codec.numericSymbol(true, TableSymbol.PARITY_ODD, false, 0);
        TableSymbol symR = Bits414Codec.numericSymbol(false, 0, true, TableSymbol.PARITY_EVEN);
        TableSymbol symB = Bits414Codec.numericSymbol(true, TableSymbol.PARITY_ODD, true, TableSymbol.PARITY_EVEN);

        List<Bits414Codec.ElementSpec> elements = List.of(
                Bits414Codec.ElementSpec.numeric(symL, Bits414Codec.HouseRange.leftOnly(801, 801)),
                Bits414Codec.ElementSpec.numeric(symR, Bits414Codec.HouseRange.rightOnly(100, 198)),
                Bits414Codec.ElementSpec.numeric(symB, Bits414Codec.HouseRange.both(101, 50000, 102, 50098))
        );
        byte[] encoded = Bits414Codec.encode(elements, tables, true);
        Bits414Codec.DecodeResult dec = Bits414Codec.decode(encoded, 0, tables, true);
        assertEquals(encoded.length, dec.bytesConsumed());
        assertEquals(3, dec.elements().size());
        assertEquals(801L, dec.elements().get(0).numericRange().leftStart());
        assertEquals(198L, dec.elements().get(1).numericRange().rightEnd());
        assertEquals(50000L, dec.elements().get(2).numericRange().leftEnd());
        assertEquals(50098L, dec.elements().get(2).numericRange().rightEnd());

        // 2. Explicit-name mode (e.g. Bond Park Drive physical road + 801 High House Road alias)
        List<Bits414Codec.ElementSpec> explicit = List.of(
                new Bits414Codec.ElementSpec(new TableSymbol(new boolean[12], 0, 0, 0, 0, 0, 0, 0), null, null, 0L, null),
                Bits414Codec.ElementSpec.explicitNumeric(symL, Bits414Codec.HouseRange.leftOnly(801, 801), 1L)
        );
        byte[] encExp = Bits414Codec.encode(explicit, tables, false);
        Bits414Codec.DecodeResult decExp = Bits414Codec.decode(encExp, 0, tables, false);
        assertEquals(encExp.length, decExp.bytesConsumed());
        assertEquals(0L, decExp.elements().get(0).explicitNameIndex());
        assertNull(decExp.elements().get(0).numericRange());
        assertEquals(1L, decExp.elements().get(1).explicitNameIndex());
        assertEquals(801L, decExp.elements().get(1).numericRange().leftStart());
    }

    @Test
    void testTextEndpointRoundTrip() {
        List<CanonicalHuffmanTable> tables = buildAddressTables();
        TableSymbol textLeft = Bits414Codec.textSymbol(true, false);
        TableSymbol textBoth = Bits414Codec.textSymbol(true, true);

        List<Bits414Codec.ElementSpec> elements = List.of(
                Bits414Codec.ElementSpec.text(textLeft, new Bits414Codec.TextEndpoints("101A", null, "101Z", null), 2L),
                Bits414Codec.ElementSpec.text(textBoth, new Bits414Codec.TextEndpoints("89-435", "89-436", "89-499", "89-500"), 3L)
        );
        byte[] enc = Bits414Codec.encode(elements, tables, false);
        Bits414Codec.DecodeResult dec = Bits414Codec.decode(enc, 0, tables, false);
        assertEquals(enc.length, dec.bytesConsumed());
        assertEquals(2, dec.elements().size());
        assertEquals("101A", dec.elements().get(0).textEndpoints()[0]);
        assertEquals("101Z", dec.elements().get(0).textEndpoints()[2]);
        assertEquals(2L, dec.elements().get(0).explicitNameIndex());
        assertEquals("89-435", dec.elements().get(1).textEndpoints()[0]);
        assertEquals("89-436", dec.elements().get(1).textEndpoints()[1]);
        assertEquals("89-499", dec.elements().get(1).textEndpoints()[2]);
        assertEquals("89-500", dec.elements().get(1).textEndpoints()[3]);
        assertEquals(3L, dec.elements().get(1).explicitNameIndex());
    }
}
