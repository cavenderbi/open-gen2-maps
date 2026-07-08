package org.opensyncmaps.compiler;

import io.kaitai.struct.ByteBufferKaitaiStream;
import org.junit.jupiter.api.Test;
import org.opensyncmaps.compiler.ac.AcBinBuilder;
import org.opensyncmaps.compiler.ac.AcTrieBuilder;
import org.opensyncmaps.compiler.ac.AcVarints;
import org.opensyncmaps.compiler.ac.GlobalDictionaryBuilder;
import org.opensyncmaps.kaitai.AcBin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AcBinBuilderTest {

    @Test
    void testMultiPageTrieWithGroup6AndType2IndirectSplit() {
        GlobalDictionaryBuilder dict = GlobalDictionaryBuilder.createDefaultEnglishNa();
        Map<String, Integer> streetNames = new LinkedHashMap<>();
        // Force multi-page indirect splitting via tight maxPageBytes
        for (int i = 0; i < 120; i++) {
            String suffix = (i % 3 == 0) ? "ROAD" : (i % 3 == 1) ? "STREET" : "AVENUE";
            streetNames.put(String.format("ALPHA %03d HIGHLAND %s", i, suffix), i + 1);
            streetNames.put(String.format("BETA %03d OAKWOOD %s", i, suffix), 1000 + i);
        }
        List<byte[]> pages = AcTrieBuilder.compilePages(AcTrieBuilder.fromPlainNames(streetNames, dict), 1, 768);
        assertTrue(pages.size() > 1, "Expected Type-2 indirect split into multiple trie pages");

        // Every generated page must parse under Kaitai AcBin.TriePage
        boolean sawIndirect = false;
        boolean sawGroup6Ref = false;
        for (byte[] page : pages) {
            AcBin.TriePage kt = new AcBin.TriePage(new ByteBufferKaitaiStream(page));
            kt._read();
            assertFalse(kt.nodes().isEmpty());
            for (AcBin.TrieNode node : kt.nodes()) {
                if (node.nodeType() == 2) {
                    sawIndirect = true;
                    assertTrue(node.value() > 0 && node.value() < pages.size());
                }
                if (node.isRef()) {
                    sawGroup6Ref = true;
                }
            }
        }
        assertTrue(sawIndirect);
        assertTrue(sawGroup6Ref);
    }

    @Test
    void testMultiStateMultiCityAcBinWithPostalAndGroup6() throws Exception {
        List<AcBinBuilder.StreetSpec> caryStreets = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            caryStreets.add(new AcBinBuilder.StreetSpec(
                    "High House Road " + i,
                    i == 1 ? List.of("Bond Park Drive") : List.of(),
                    List.of("27513", "27519"),
                    List.of(AcBinBuilder.MapRefKey.of(100 + i, 0, 1, i - 1, true, 0))
            ));
        }

        List<AcBinBuilder.StreetSpec> durhamStreets = List.of(
                new AcBinBuilder.StreetSpec("West Chapel Hill Street", List.of(), List.of("27701"),
                        List.of(AcBinBuilder.MapRefKey.of(200, 0, 0, 0, true, 0))),
                new AcBinBuilder.StreetSpec("North Roxboro Street", List.of(), List.of("27701"),
                        List.of(AcBinBuilder.MapRefKey.of(201, 0, 0, 1, false, 0)))
        );

        AcBinBuilder.CountrySpec usa = new AcBinBuilder.CountrySpec("USA", "USA", List.of(
                new AcBinBuilder.StateSpec("NC", List.of(
                        new AcBinBuilder.CitySpec("Cary", 3579154, -7878112, 0, caryStreets, List.of("27513", "27519")),
                        new AcBinBuilder.CitySpec("Durham", 3599403, -7889862, 1, durhamStreets, List.of("27701")),
                        new AcBinBuilder.CitySpec("Raleigh", 3577959, -7863818, 2, List.of(), List.of("27601"))
                )),
                new AcBinBuilder.StateSpec("VA", List.of(
                        new AcBinBuilder.CitySpec("Richmond", 3754072, -7743605, 0,
                                List.of(new AcBinBuilder.StreetSpec("East Broad Street", List.of(), List.of("23219"), List.of())),
                                List.of("23219"))
                ))
        ));

        List<AcBinBuilder.IntersectionPoint> ncIntersections = List.of(
                new AcBinBuilder.IntersectionPoint(3579154, -7878112, List.of(0, 1))
        );

        byte[] acBytes = AcBinBuilder.build(
                List.of(usa),
                List.of(ncIntersections, List.of()),
                AcBinBuilder.BuildConfig.defaults(1700000000L)
        );

        AcBin ac = new AcBin(new ByteBufferKaitaiStream(acBytes));
        ac._read();
        assertEquals(Integer.toUnsignedLong(AcBinBuilder.MAGIC), ac.header().magic());
        assertEquals(3, ac.header().sectionCount()); // Sec 0 + NC + VA

        // Verify valid terminal entries and IEEE CRC-32 on every section
        for (int s = 0; s < ac.sectionTable().size(); s++) {
            AcBin.SectionEntry se = ac.sectionTable().get(s);
            AcBin.SectionData sd = se.body();
            assertTrue(sd.hasValidTerminal());
            int secOffset = se.offset().intValue();
            int payloadStart = sd.payloadStartRel().intValue();
            int byteSize = se.byteSize().intValue();
            assertEquals(AcVarints.crc32(acBytes, secOffset + payloadStart, byteSize - payloadStart), sd.payloadCrc32());
        }

        // Verify NC Section 1 groups via Kaitai instances
        AcBin.SectionData ncSec = ac.sectionTable().get(1).body();
        assertEquals(0, ncSec.cityIdBase()); // Cary=0, Durham=1, Raleigh=2
        int g7Start = ncSec.groups().get(7).startPage().intValue();
        AcBin.PageEnvelope p7Env = ncSec.pageIndex().get(g7Start).page();
        AcBin.RegionalPostalPage p7 = new AcBin.RegionalPostalPage(new ByteBufferKaitaiStream(p7Env.payload()));
        p7._read();
        assertEquals(4, p7.recordCount()); // 27513, 27519, 27601, 27701
        for (AcBin.PostalSlotSlice sl : p7.slots()) {
            assertTrue(sl.record().filteredCityChoice(), "Filter bit 7 must be set");
        }

        // Verify Group 12 tokenized street names + token table
        int g12Start = ncSec.groups().get(12).startPage().intValue();
        AcBin.RegionalNamePage p12 = new AcBin.RegionalNamePage(
                new ByteBufferKaitaiStream(ncSec.pageIndex().get(g12Start).page().payload()));
        p12._read();
        assertEquals(34, p12.recordCount()); // empty slot 0 + 30 Cary + 1 alias + 2 Durham
        assertTrue(p12.tokenTable().recordCount() > 0);

        // Verify Groups 14/15/16 street points & coordinates parse cleanly
        int g14Start = ncSec.groups().get(14).startPage().intValue();
        AcBin.RegionalStreetPointPage p14 = new AcBin.RegionalStreetPointPage(
                new ByteBufferKaitaiStream(ncSec.pageIndex().get(g14Start).page().payload()));
        p14._read();
        assertFalse(p14.runs().isEmpty());

        int g16Start = ncSec.groups().get(16).startPage().intValue();
        AcBin.RegionalCoordinatePage p16 = new AcBin.RegionalCoordinatePage(
                new ByteBufferKaitaiStream(ncSec.pageIndex().get(g16Start).page().payload()));
        p16._read();
        assertEquals(1, p16.runs().size());
        assertEquals(1, p16.runs().get(0).pointCount());
        // Test Group 13 house points (names_per_record == 4, street flags & 0x02)
        AcBinBuilder.CountrySpec houseCountry = new AcBinBuilder.CountrySpec("USA", "United States", List.of(
                new AcBinBuilder.StateSpec("NC", List.of(
                        new AcBinBuilder.CitySpec("Cary", 3579154, -7878112, 0, List.of(
                                new AcBinBuilder.StreetSpec(
                                        "Academy Street",
                                        List.of(),
                                        List.of("27513"),
                                        List.of(AcBinBuilder.MapRefKey.of(0, 0, 0, 0, true, 0)),
                                        List.of(
                                                new AcBinBuilder.HousePointSpec(101, -7878112, 3579154),
                                                new AcBinBuilder.HousePointSpec(105, -7878100, 3579200)
                                        )
                                )
                        ), List.of("27513"))
                ))
        ));
        byte[] houseAcBytes = AcBinBuilder.build(
                List.of(houseCountry), List.of(List.of()), AcBinBuilder.BuildConfig.defaults(1700000000L));
        AcBin houseAc = new AcBin(new ByteBufferKaitaiStream(houseAcBytes));
        houseAc._read();
        assertEquals(4, houseAc.header().namesPerRecord());
        AcBin.SectionData hSec = houseAc.sectionTable().get(1).body();
        int g0Start = hSec.groups().get(0).startPage().intValue();
        AcBin.RegionalStreetPage g0Page = new AcBin.RegionalStreetPage(
                new ByteBufferKaitaiStream(hSec.pageIndex().get(g0Start).page().payload()));
        g0Page._read();
        assertTrue(g0Page.slots().get(0).record().hasHouseList());
        int g13Start = hSec.groups().get(13).startPage().intValue();
        AcBin.RegionalHousePointPage g13Page = new AcBin.RegionalHousePointPage(
                new ByteBufferKaitaiStream(hSec.pageIndex().get(g13Start).page().payload()));
        g13Page._read();
        assertEquals(2, g13Page.slots().get(0).record().entries().size());
        assertEquals(101, g13Page.slots().get(0).record().entries().get(0).houseNum());
    }

    @Test
    void testOriginalPlaceholderForEnd() {
        assertEquals(11596, org.opensyncmaps.compiler.routing.RoutingSemantics.US_STATE_ROUTE_SHIELD_IDS.get("NC"));
    }
}
