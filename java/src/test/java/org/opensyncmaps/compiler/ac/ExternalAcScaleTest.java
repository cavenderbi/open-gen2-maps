package org.opensyncmaps.compiler.ac;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.kaitai.struct.ByteBufferKaitaiStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.poi.OsmPoiSynthesizer;
import org.opensyncmaps.kaitai.AcBin;
import org.opensyncmaps.kaitai.PoiCategoryTree;
import org.opensyncmaps.kaitai.PoiDict;
import org.opensyncmaps.kaitai.PoiMasterRecord;
import org.opensyncmaps.kaitai.PoiSpellerIndex;
import org.opensyncmaps.kaitai.TmdbContainer;

class ExternalAcScaleTest {

    @TempDir
    Path tempDir;

    @Test
    void externalAcAccumulatorMatchesInMemoryCompilationAndKaitai() throws Exception {
        AcBinBuilder.CountrySpec can = new AcBinBuilder.CountrySpec("CAN", "Canada", List.of(
                new AcBinBuilder.StateSpec("ON", List.of(
                        new AcBinBuilder.CitySpec("Toronto", 4365323, -7938318, 0, List.of(
                                new AcBinBuilder.StreetSpec(
                                        "Queen Street West",
                                        List.of(),
                                        List.of("M5V2B7"),
                                        List.of(AcBinBuilder.MapRefKey.of(30, 0, 0, 0, true, 0)),
                                        List.of(new AcBinBuilder.HousePointSpec(250, -7938300, 4365300))),
                                new AcBinBuilder.StreetSpec(
                                        "Yonge Street",
                                        List.of(),
                                        List.of("M5B2H1"),
                                        List.of(AcBinBuilder.MapRefKey.of(31, 0, 0, 1, true, 0)),
                                        List.of())
                        ), List.of("M5B2H1", "M5V2B7"))
                ))
        ));

        AcBinBuilder.CountrySpec usa = new AcBinBuilder.CountrySpec("USA", "United States", List.of(
                new AcBinBuilder.StateSpec("NC", List.of(
                        new AcBinBuilder.CitySpec("Cary", 3579154, -7878112, 0, List.of(
                                new AcBinBuilder.StreetSpec(
                                        "Kildaire Farm Road",
                                        List.of(),
                                        List.of("27511"),
                                        List.of(AcBinBuilder.MapRefKey.of(11, 0, 0, 0, true, 0)),
                                        List.of()),
                                new AcBinBuilder.StreetSpec(
                                        "Maynard Road",
                                        List.of(),
                                        List.of("27513"),
                                        List.of(AcBinBuilder.MapRefKey.of(10, 0, 0, 0, true, 0)),
                                        List.of(
                                                new AcBinBuilder.HousePointSpec(101, -7878112, 3579154),
                                                new AcBinBuilder.HousePointSpec(205, -7878100, 3579200)))
                        ), List.of("27511", "27513")),
                        new AcBinBuilder.CitySpec("Raleigh", 3577959, -7863818, 1, List.of(
                                new AcBinBuilder.StreetSpec(
                                        "Hillsborough Street",
                                        List.of(),
                                        List.of("27605"),
                                        List.of(AcBinBuilder.MapRefKey.of(12, 0, 1, 0, true, 0)),
                                        List.of(new AcBinBuilder.HousePointSpec(400, -7863818, 3577959)))
                        ), List.of("27605"))
                )),
                new AcBinBuilder.StateSpec("VA", List.of(
                        new AcBinBuilder.CitySpec("Richmond", 3754072, -7743605, 0, List.of(
                                new AcBinBuilder.StreetSpec(
                                        "Monument Avenue",
                                        List.of(),
                                        List.of("23220"),
                                        List.of(AcBinBuilder.MapRefKey.of(20, 0, 0, 0, true, 0)),
                                        List.of())
                        ), List.of("23220"))
                ))
        ));

        List<List<AcBinBuilder.IntersectionPoint>> inMemIntersections = List.of(
                List.of(new AcBinBuilder.IntersectionPoint(4365323, -7938318, List.of(0, 1))),
                List.of(new AcBinBuilder.IntersectionPoint(3579154, -7878112, List.of(0, 1))),
                List.of());

        AcBinBuilder.BuildConfig cfg = AcBinBuilder.BuildConfig.defaults(1700000000L);
        Path inMemAc = tempDir.resolve("inmem_ac.bin");
        long inMemBytes = AcBinBuilder.buildToFile(inMemAc, List.of(can, usa), inMemIntersections, cfg);

        Path extAc = tempDir.resolve("ext_ac.bin");
        ExternalAcAccumulator.AcResult extRes;
        try (ExternalAcAccumulator acc = ExternalAcAccumulator.openTemp("ext-ac-test-")) {
            // Address points recorded BEFORE segments, using mixed case and default fallback
            acc.recordAddressPoint("USA", "NC", "Cary",
                    new OsmInputReader.OsmAddressPoint(1L, 3579154, -7878112, 101, "maynard road", "", "", "27513", ""));
            acc.recordAddressPoint("USA", "NC", "Cary",
                    new OsmInputReader.OsmAddressPoint(2L, 3579200, -7878100, 205, "MAYNARD ROAD", "Cary", "NC", "27513", "USA"));
            acc.recordAddressPoint("USA", "NC", "Cary",
                    new OsmInputReader.OsmAddressPoint(3L, 3577959, -7863818, 400, "hillsborough street", "Raleigh", "NC", "27605", "USA"));
            // Unmatched street should be ignored cleanly
            acc.recordAddressPoint("USA", "NC", "Cary",
                    new OsmInputReader.OsmAddressPoint(4L, 3577959, -7863818, 999, "Nonexistent Lane", "Raleigh", "NC", "27605", "USA"));

            // Streets (note shared node 1001 in Cary and 2001 in Toronto)
            acc.recordStreetSegment("USA", "NC", "Cary", "Maynard Road", 3579154, -7878112,
                    1001L, 1002L, 3579154, -7878112, 3579200, -7878100, "27513",
                    AcBinBuilder.MapRefKey.of(10, 0, 0, 0, true, 0));
            acc.recordStreetSegment("USA", "NC", "Cary", "Kildaire Farm Road", 3579154, -7878112,
                    1001L, 1003L, 3579154, -7878112, 3578900, -7878200, "27511",
                    AcBinBuilder.MapRefKey.of(11, 0, 0, 0, true, 0));
            acc.recordStreetSegment("USA", "NC", "Raleigh", "Hillsborough Street", 3577959, -7863818,
                    1004L, 1005L, 3577959, -7863818, 3578000, -7864000, "27605",
                    AcBinBuilder.MapRefKey.of(12, 0, 1, 0, true, 0));
            acc.recordStreetSegment("USA", "VA", "Richmond", "Monument Avenue", 3754072, -7743605,
                    1006L, 1007L, 3754072, -7743605, 3754100, -7743700, "23220",
                    AcBinBuilder.MapRefKey.of(20, 0, 0, 0, true, 0));

            acc.recordStreetSegment("CAN", "ON", "Toronto", "Queen Street West", 4365323, -7938318,
                    2001L, 2002L, 4365323, -7938318, 4365300, -7938400, "M5V2B7",
                    AcBinBuilder.MapRefKey.of(30, 0, 0, 0, true, 0));
            acc.recordStreetSegment("CAN", "ON", "Toronto", "Yonge Street", 4365323, -7938318,
                    2001L, 2003L, 4365323, -7938318, 4365400, -7938300, "M5B2H1",
                    AcBinBuilder.MapRefKey.of(31, 0, 0, 1, true, 0));

            // Address point recorded AFTER street segments
            acc.recordAddressPoint("CAN", "ON", "Toronto",
                    new OsmInputReader.OsmAddressPoint(5L, 4365300, -7938300, 250, "QUEEN STREET WEST", "Toronto", "ON", "M5V2B7", "CAN"));

            extRes = acc.toAcBin(extAc, RegionProfile.NAUC, "USA", "NC", "Cary", 3579154, -7878112, cfg);
        }

        assertEquals(6, extRes.streetCount());
        assertEquals(4, extRes.housePoints());
        assertEquals(2, extRes.intersections());
        assertEquals(inMemBytes, extRes.bytesWritten());

        byte[] expected = Files.readAllBytes(inMemAc);
        byte[] actual = Files.readAllBytes(extAc);
        assertArrayEquals(expected, actual);

        try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(extAc)) {
            AcBin ac = new AcBin(stream);
            ac._read();
            assertEquals(4, ac.header().namesPerRecord());
            assertEquals(4, ac.header().sectionCount()); // Sec 0 + CAN/ON + USA/NC + USA/VA
            for (int s = 0; s < ac.sectionTable().size(); s++) {
                AcBin.SectionEntry se = ac.sectionTable().get(s);
                AcBin.SectionData sd = se.body();
                assertTrue(sd.hasValidTerminal());
                int secOffset = se.offset().intValue();
                int payloadStart = sd.payloadStartRel().intValue();
                int byteSize = se.byteSize().intValue();
                assertEquals(
                        AcVarints.crc32(actual, secOffset + payloadStart, byteSize - payloadStart),
                        sd.payloadCrc32());
            }

            // NC is Section 2 (Sec0, CAN/ON=1, USA/NC=2, USA/VA=3)
            AcBin.SectionData ncSec = ac.sectionTable().get(2).body();
            int g13Start = ncSec.groups().get(13).startPage().intValue();
            AcBin.RegionalHousePointPage g13Page = new AcBin.RegionalHousePointPage(
                    new ByteBufferKaitaiStream(ncSec.pageIndex().get(g13Start).page().payload()));
            g13Page._read();
            assertEquals(2, g13Page.recordCount()); // Maynard Road + Hillsborough Street

            int g16Start = ncSec.groups().get(16).startPage().intValue();
            AcBin.RegionalCoordinatePage g16Page = new AcBin.RegionalCoordinatePage(
                    new ByteBufferKaitaiStream(ncSec.pageIndex().get(g16Start).page().payload()));
            g16Page._read();
            assertEquals(1, g16Page.runs().get(0).pointCount());
        }
    }

    @Test
    void externalAcAccumulatorEmptyFallbackProducesUnnamedRd() throws Exception {
        Path extAc = tempDir.resolve("empty_fallback_ac.bin");
        AcBinBuilder.BuildConfig cfg = AcBinBuilder.BuildConfig.defaults(1700000000L);
        ExternalAcAccumulator.AcResult res;
        try (ExternalAcAccumulator acc = ExternalAcAccumulator.openTemp("ext-ac-empty-")) {
            // Blank and oversized (>120) street names must be ignored so fallback triggers
            acc.recordStreetSegment("USA", "NC", "Raleigh", "   ", 3577959, -7863818,
                    1L, 2L, 3577959, -7863818, 3577960, -7863819, "27601",
                    AcBinBuilder.MapRefKey.of(0, 0, 0, 0, true, 0));
            acc.recordStreetSegment("USA", "NC", "Raleigh", "X".repeat(121), 3577959, -7863818,
                    2L, 3L, 3577960, -7863819, 3577961, -7863820, "27601",
                    AcBinBuilder.MapRefKey.of(1, 0, 0, 0, true, 0));
            res = acc.toAcBin(extAc, RegionProfile.NAUC, "USA", "NC", "Raleigh", 3577959, -7863818, cfg);
        }

        assertEquals(1, res.streetCount());
        assertEquals(0, res.housePoints());
        assertEquals(0, res.intersections());

        try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(extAc)) {
            AcBin ac = new AcBin(stream);
            ac._read();
            assertEquals(2, ac.header().sectionCount());
            assertEquals(1, ac.header().namesPerRecord());
            AcBin.SectionData ncSec = ac.sectionTable().get(1).body();
            assertTrue(ncSec.hasValidTerminal());
            int g12Start = ncSec.groups().get(12).startPage().intValue();
            AcBin.RegionalNamePage g12Page = new AcBin.RegionalNamePage(
                    new ByteBufferKaitaiStream(ncSec.pageIndex().get(g12Start).page().payload()));
            g12Page._read();
            assertEquals(2, g12Page.recordCount()); // empty slot 0 + Unnamed Rd
        }
    }

    @Test
    void externalAcAccumulatorSuperSectionFoldingAbove253StatesMatchesInMemory() throws Exception {
        int stateCount = 265;
        List<AcBinBuilder.StateSpec> inMemStates = new ArrayList<>(stateCount);
        List<List<AcBinBuilder.IntersectionPoint>> inMemPts = new ArrayList<>(stateCount);

        Path extAc = tempDir.resolve("folded_ext_ac.bin");
        AcBinBuilder.BuildConfig cfg = AcBinBuilder.BuildConfig.defaults(1700000000L);
        ExternalAcAccumulator.AcResult extRes;
        try (ExternalAcAccumulator acc = ExternalAcAccumulator.openTemp("ext-ac-fold-")) {
            for (int i = 0; i < stateCount; i++) {
                String stateCode = String.format("S%03d", i);
                String cityName = String.format("City_%03d", i);
                int lat = 3500000 + i * 100;
                int lon = -7800000 - i * 100;

                List<AcBinBuilder.StreetSpec> sts = new ArrayList<>();
                // TreeMap order for streets in city: First, (optional Major), Second
                AcBinBuilder.StreetSpec sFirst = new AcBinBuilder.StreetSpec(
                        "First Street " + i, List.of(), List.of(),
                        List.of(AcBinBuilder.MapRefKey.of(i * 20, 0, 0, 0, true, 0)),
                        List.of(new AcBinBuilder.HousePointSpec(10 + i, lon, lat)));
                sts.add(sFirst);
                acc.recordStreetSegment("USA", stateCode, cityName, "First Street " + i,
                        lat, lon, i * 1000L + 1, i * 1000L + 2, lat, lon, lat + 10, lon + 10, "",
                        AcBinBuilder.MapRefKey.of(i * 20, 0, 0, 0, true, 0));
                acc.recordAddressPoint("USA", stateCode, cityName,
                        new OsmInputReader.OsmAddressPoint(i + 1L, lat, lon, 10 + i, "first street " + i, cityName, stateCode, "", "USA"));

                if (i < 10) {
                    for (int extra = 0; extra < 15; extra++) {
                        String mName = String.format("Major Ave %d_%02d", i, extra);
                        AcBinBuilder.MapRefKey mr = AcBinBuilder.MapRefKey.of(i * 20 + 2 + extra, 0, 0, 0, true, 0);
                        sts.add(new AcBinBuilder.StreetSpec(mName, List.of(), List.of(), List.of(mr), List.of()));
                        acc.recordStreetSegment("USA", stateCode, cityName, mName,
                                lat, lon, i * 1000L + 100 + extra, i * 1000L + 200 + extra, lat, lon, lat + 5, lon + 5, "", mr);
                    }
                }

                AcBinBuilder.StreetSpec sSecond = new AcBinBuilder.StreetSpec(
                        "Second Street " + i, List.of(), List.of(),
                        List.of(AcBinBuilder.MapRefKey.of(i * 20 + 1, 0, 0, 0, true, 0)), List.of());
                sts.add(sSecond);
                acc.recordStreetSegment("USA", stateCode, cityName, "Second Street " + i,
                        lat, lon, i * 1000L + 1, i * 1000L + 3, lat, lon, lat + 20, lon + 20, "",
                        AcBinBuilder.MapRefKey.of(i * 20 + 1, 0, 0, 0, true, 0));

                int secondOrdinal = (i < 10) ? 16 : 1;
                inMemStates.add(new AcBinBuilder.StateSpec(stateCode, List.of(
                        new AcBinBuilder.CitySpec(cityName, lat, lon, 0, sts, List.of()))));
                inMemPts.add(List.of(new AcBinBuilder.IntersectionPoint(lat, lon, List.of(0, secondOrdinal))));
            }
            extRes = acc.toAcBin(extAc, RegionProfile.NAUC, "USA", "S000", "City_000", 3500000, -7800000, cfg);
        }

        Path inMemAc = tempDir.resolve("folded_inmem_ac.bin");
        AcBinBuilder.CountrySpec bigCountry = new AcBinBuilder.CountrySpec("USA", "United States", inMemStates);
        long inMemBytes = AcBinBuilder.buildToFile(inMemAc, List.of(bigCountry), inMemPts, cfg);

        assertEquals(inMemBytes, extRes.bytesWritten());
        assertEquals(265 * 2 + 10 * 15, extRes.streetCount());
        assertEquals(265, extRes.housePoints());
        assertEquals(265, extRes.intersections());

        byte[] expected = Files.readAllBytes(inMemAc);
        byte[] actual = Files.readAllBytes(extAc);
        assertArrayEquals(expected, actual);

        try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(extAc)) {
            AcBin ac = new AcBin(stream);
            ac._read();
            assertEquals(254, ac.header().sectionCount());
            assertEquals(4, ac.header().namesPerRecord());
            for (int s = 0; s < ac.sectionTable().size(); s++) {
                AcBin.SectionEntry se = ac.sectionTable().get(s);
                assertTrue(se.body().hasValidTerminal());
            }
        }
    }

    @Test
    void externalAcAccumulatorMediumScaleStreamingBuildsValidKaitaiAcBin() throws Exception {
        Path extAc = tempDir.resolve("scale_ac.bin");
        AcBinBuilder.BuildConfig cfg = AcBinBuilder.BuildConfig.defaults(1700000000L);
        int states = 20;
        int citiesPerState = 10;
        int streetsPerCity = 50;

        ExternalAcAccumulator.AcResult res;
        try (ExternalAcAccumulator acc = ExternalAcAccumulator.openTemp("ext-ac-scale-")) {
            long nodeSeq = 1L;
            for (int st = 0; st < states; st++) {
                String stateName = String.format("ST%02d", st);
                for (int ct = 0; ct < citiesPerState; ct++) {
                    String cityName = String.format("City_%02d_%02d", st, ct);
                    int baseLat = 3500000 + st * 10000 + ct * 500;
                    int baseLon = -8000000 + st * 10000 + ct * 500;
                    long hubNode = nodeSeq++;
                    for (int sr = 0; sr < streetsPerCity; sr++) {
                        String stName = String.format("Oak Street %03d", sr);
                        long endNode = nodeSeq++;
                        int lat = baseLat + sr * 5;
                        int lon = baseLon + sr * 5;
                        long startNode = (sr % 5 == 0) ? hubNode : nodeSeq++;
                        acc.recordStreetSegment("USA", stateName, cityName, stName,
                                lat, lon, startNode, endNode, baseLat, baseLon, lat, lon,
                                String.format("%05d", 27000 + st * 10 + ct),
                                AcBinBuilder.MapRefKey.of(st * 1000 + ct * 100 + sr, 0, 0, 0, true, 0));
                        if (sr % 2 == 0) {
                            acc.recordAddressPoint("USA", stateName, cityName,
                                    new OsmInputReader.OsmAddressPoint(
                                            nodeSeq++, lat, lon, 100 + sr, stName.toLowerCase(), cityName, stateName, "", "USA"));
                        }
                    }
                }
            }
            res = acc.toAcBin(extAc, RegionProfile.NAUC, "USA", "ST00", "City_00_00", 3550000, -7950000, cfg);
        }

        assertEquals(states * citiesPerState * streetsPerCity, res.streetCount());
        assertEquals(states * citiesPerState * (streetsPerCity / 2), res.housePoints());
        assertEquals(states * citiesPerState, res.intersections());

        byte[] bytes = Files.readAllBytes(extAc);
        try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(extAc)) {
            AcBin ac = new AcBin(stream);
            ac._read();
            assertEquals(1 + states, ac.header().sectionCount());
            assertEquals(4, ac.header().namesPerRecord());
            for (int s = 0; s < ac.sectionTable().size(); s++) {
                AcBin.SectionEntry se = ac.sectionTable().get(s);
                AcBin.SectionData sd = se.body();
                assertTrue(sd.hasValidTerminal());
                assertEquals(
                        AcVarints.crc32(bytes, se.offset().intValue() + sd.payloadStartRel().intValue(),
                                se.byteSize().intValue() - sd.payloadStartRel().intValue()),
                        sd.payloadCrc32());
            }
        }
    }

    @Test
    void poiSynthesizerStreamingProducesValidKaitaiTmdbAndSpellers() throws Exception {
        int totalPois = 1500;
        String[] scopes = {"NC", "SC", "CAN:ON"};
        List<OsmInputReader.OsmPoiNode> osmPois = new ArrayList<>(totalPois);
        for (int i = 0; i < totalPois; i++) {
            String sc = scopes[i % scopes.length];
            String name = (i % 25 == 0) ? ("Café Lumière " + i) : ("Roastery Spot " + (i % 60) + " #" + i);
            Map<String, String> tags = new LinkedHashMap<>();
            tags.put("amenity", (i % 3 == 0) ? "cafe" : (i % 3 == 1 ? "fuel" : "hospital"));
            tags.put("addr:state", sc);
            tags.put("addr:housenumber", String.valueOf(10 + i));
            tags.put("addr:street", "Main Street " + (i % 20));
            if (i % 4 == 0) {
                tags.put("phone", "919-555-" + String.format("%04d", i % 10000));
            }
            osmPois.add(new OsmInputReader.OsmPoiNode(
                    5000L + i,
                    35_700_000 + (i % 300) * 150,
                    -78_800_000 + (i / 300) * 300,
                    name,
                    tags));
        }

        Path streamDir = tempDir.resolve("tmdb_streaming");
        Path defaultDir = tempDir.resolve("tmdb_default");

        OsmPoiSynthesizer.SynthesisSummary streamSum = OsmPoiSynthesizer.synthesize(
                streamDir, RegionProfile.NAUC, osmPois, "USA", "NC",
                35_600_000, -78_900_000, 35_900_000, -78_500_000,
                OsmPoiSynthesizer.SynthesisOptions.STREAMING);

        OsmPoiSynthesizer.SynthesisSummary defaultSum = OsmPoiSynthesizer.synthesize(
                defaultDir, RegionProfile.NAUC, osmPois, "USA", "NC",
                35_600_000, -78_900_000, 35_900_000, -78_500_000,
                OsmPoiSynthesizer.SynthesisOptions.DEFAULT);

        assertEquals(totalPois, streamSum.poiCount());
        assertEquals(defaultSum, streamSum);

        // Verify byte-for-byte parity between STREAMING and DEFAULT outputs
        for (String rel : List.of(
                RegionProfile.NAUC.poiDictFileName(),
                RegionProfile.NAUC.categoryTreeFileName(),
                RegionProfile.NAUC.masterTmdbFileName(),
                RegionProfile.NAUC.instateSpellerFileName(),
                RegionProfile.NAUC.nearbySpellerFileName(),
                RegionProfile.NAUC.phoneSpellerFileName(),
                "ENG/0.tmdb", "FRE/0.tmdb", "LLT/0.tmdb", "SPA/0.tmdb")) {
            assertArrayEquals(
                    Files.readAllBytes(defaultDir.resolve(rel)),
                    Files.readAllBytes(streamDir.resolve(rel)),
                    "Mismatch in " + rel);
        }

        // Validate streamed outputs through Kaitai schemas
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                streamDir.resolve(RegionProfile.NAUC.poiDictFileName()))) {
            PoiDict dict = new PoiDict(ks);
            dict._read();
            assertTrue(dict.body().entries().size() >= 64);
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                streamDir.resolve(RegionProfile.NAUC.categoryTreeFileName()))) {
            PoiCategoryTree tree = new PoiCategoryTree(ks);
            tree._read();
            tree._fetchInstances();
            assertEquals(3, tree.numLanguages());
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                streamDir.resolve(RegionProfile.NAUC.masterTmdbFileName()))) {
            PoiMasterRecord pf = new PoiMasterRecord(ks);
            pf._read();
            pf._fetchInstances();
            assertEquals(3, pf.primarySection().featureVectors().instateCatDict().rowCount());
            assertEquals((totalPois + 255) / 256, pf.primarySection().trailingIndex().rowCount());
        }
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(
                streamDir.resolve("ENG/0.tmdb"))) {
            TmdbContainer pi = new TmdbContainer(ks);
            pi._read();
            pi._fetchInstances();
            assertEquals("PI", pi.featureKind());
        }

        byte[] instateLogical = readPagedLogicalStream(streamDir.resolve(RegionProfile.NAUC.instateSpellerFileName()));
        PoiSpellerIndex.InstateDirectoryHeader inHdr =
                new PoiSpellerIndex.InstateDirectoryHeader(new ByteBufferKaitaiStream(instateLogical));
        inHdr._read();
        inHdr._fetchInstances();
        assertEquals(2, inHdr.countryCount());
        assertEquals(3, inHdr.states().size());

        byte[] nearbyLogical = readPagedLogicalStream(streamDir.resolve(RegionProfile.NAUC.nearbySpellerFileName()));
        byte[] nbTrieBytes = slice(nearbyLogical, 64, nearbyLogical.length - 64);
        PoiSpellerIndex.SpellerTrieBlock nbTrie =
                new PoiSpellerIndex.SpellerTrieBlock(new ByteBufferKaitaiStream(nbTrieBytes), true);
        nbTrie._read();
        nbTrie._fetchInstances();
        assertTrue(nbTrie.nodes().size() > 2);

        byte[] phoneLogical = readPagedLogicalStream(streamDir.resolve(RegionProfile.NAUC.phoneSpellerFileName()));
        PoiSpellerIndex.PhoneLogicalHeader phHdr =
                new PoiSpellerIndex.PhoneLogicalHeader(new ByteBufferKaitaiStream(phoneLogical));
        phHdr._read();
        phHdr._fetchInstances();
        assertEquals("Phone Number Version", phHdr.label());
        assertTrue(phHdr.rootTrie().nodes().size() > 2);

        // Also verify no-phone fallback in STREAMING mode
        Path noPhoneDir = tempDir.resolve("tmdb_nophone");
        List<OsmInputReader.OsmPoiNode> noPhonePois = List.of(
                new OsmInputReader.OsmPoiNode(1L, 35_750_000, -78_650_000, "Quiet Park", Map.of("leisure", "park")));
        OsmPoiSynthesizer.SynthesisSummary noPhoneSum = OsmPoiSynthesizer.synthesize(
                noPhoneDir, RegionProfile.NAUC, noPhonePois, "USA", "NC",
                35_700_000, -78_800_000, 35_900_000, -78_500_000,
                OsmPoiSynthesizer.SynthesisOptions.STREAMING);
        assertEquals(1, noPhoneSum.poiCount());
        byte[] noPhoneStream = readPagedLogicalStream(noPhoneDir.resolve(RegionProfile.NAUC.phoneSpellerFileName()));
        PoiSpellerIndex.PhoneLogicalHeader noPhHdr =
                new PoiSpellerIndex.PhoneLogicalHeader(new ByteBufferKaitaiStream(noPhoneStream));
        noPhHdr._read();
        noPhHdr._fetchInstances();
        assertTrue(noPhHdr.rootTrie().nodes().size() >= 2);
    }

    @Test
    void canonicalStreetKeyMatchesAbbreviatedAndSpacedHouses(@TempDir Path tempDir) throws Exception {
        Path extAc = tempDir.resolve("canon_ac.bin");
        ExternalAcAccumulator.AcResult res;
        try (ExternalAcAccumulator acc = ExternalAcAccumulator.openTemp("canon-ac-test-")) {
            acc.recordStreetSegment(
                    "USA", "NC", "Gastonia", "East  Franklin Boulevard",
                    3525995, -8111050, 1L, 2L, 3525995, -8111050, 3526050, -8110950,
                    "28054", AcBinBuilder.MapRefKey.of(0, 0, 0, 0, true, 0));
            acc.recordAddressPoint("USA", "NC", "Gastonia",
                    new OsmInputReader.OsmAddressPoint(10L, 3526000, -8111040, 3778, "E. Franklin Blvd", "Gastonia", "NC", "28054", "USA"));
            acc.recordAddressPoint("USA", "NC", "Gastonia",
                    new OsmInputReader.OsmAddressPoint(11L, 3526020, -8111000, 3800, "EAST FRANKLIN BOULEVARD", "Gastonia", "NC", "28054", "USA"));
            res = acc.toAcBin(extAc, RegionProfile.NAUC, "USA", "NC", "Gastonia", 3526000, -8111000, null);
        }
        assertEquals(1, res.streetCount());
        assertEquals(2, res.housePoints());
    }

    private static byte[] readPagedLogicalStream(Path indexPath) throws Exception {
        byte[] fileBytes = Files.readAllBytes(indexPath);
        try (FileChannelKaitaiStream ks = FileChannelKaitaiStream.openReadOnly(indexPath)) {
            PoiSpellerIndex sp = new PoiSpellerIndex(ks);
            sp._read();
            sp._fetchInstances();
            assertEquals(8192L, sp.pageSize());
            assertNotNull(sp.footerDigest());
            assertEquals(16, sp.footerDigest().length);

            ByteArrayOutputStream assembled = new ByteArrayOutputStream((int) sp.streamLength());
            for (int i = 0; i < sp.pages().size(); i++) {
                byte[] page = sp.pages().get(i).decompressedBytes();
                int remaining = (int) sp.streamLength() - assembled.size();
                assembled.write(page, 0, Math.min(page.length, remaining));
            }
            return assembled.toByteArray();
        }
    }

    private static byte[] slice(byte[] src, int off, int len) {
        byte[] out = new byte[len];
        System.arraycopy(src, off, out, 0, len);
        return out;
    }
}
