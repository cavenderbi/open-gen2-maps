package org.opensyncmaps.compiler;

import io.kaitai.struct.ByteBufferKaitaiStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.ac.AcBinBuilder;
import org.opensyncmaps.compiler.ac.AcVarints;
import org.opensyncmaps.compiler.card.CardCompilerPipeline;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.card.SyncCardPackager;
import org.opensyncmaps.compiler.io.FileChannelKaitaiStream;
import org.opensyncmaps.compiler.osm.InMemoryNodeStore;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.osm.RocksDbNodeStore;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.opensyncmaps.kaitai.AcBin;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AcScaleAndJurisdictionTest {

    @TempDir
    Path tempDir;

    @Test
    void testStreamingBuildToFileMatchesInMemoryAndParsesWithKaitai() throws Exception {
        AcBinBuilder.CountrySpec usa = new AcBinBuilder.CountrySpec("USA", "United States", List.of(
                new AcBinBuilder.StateSpec("NC", List.of(
                        new AcBinBuilder.CitySpec("Cary", 3579154, -7878112, 0, List.of(
                                new AcBinBuilder.StreetSpec("Maynard Road", List.of(), List.of("27513"),
                                        List.of(AcBinBuilder.MapRefKey.of(10, 0, 0, 0, true, 0))),
                                new AcBinBuilder.StreetSpec("Kildaire Farm Road", List.of(), List.of("27511"),
                                        List.of(AcBinBuilder.MapRefKey.of(11, 0, 0, 0, true, 0)))
                        ), List.of("27511", "27513")),
                        new AcBinBuilder.CitySpec("Raleigh", 3577959, -7863818, 1, List.of(
                                new AcBinBuilder.StreetSpec("Hillsborough Street", List.of(), List.of("27605"), List.of())
                        ), List.of("27605"))
                )),
                new AcBinBuilder.StateSpec("VA", List.of(
                        new AcBinBuilder.CitySpec("Richmond", 3754072, -7743605, 0, List.of(
                                new AcBinBuilder.StreetSpec("Monument Avenue", List.of(), List.of("23220"), List.of())
                        ), List.of("23220"))
                ))
        ));

        List<AcBinBuilder.IntersectionPoint> ncPts = List.of(
                new AcBinBuilder.IntersectionPoint(3579154, -7878112, List.of(0, 1))
        );
        AcBinBuilder.BuildConfig cfg = AcBinBuilder.BuildConfig.defaults(1700000000L);

        byte[] expectedBytes = AcBinBuilder.build(List.of(usa), List.of(ncPts, List.of()), cfg);
        Path outFile = tempDir.resolve("ac/ac.bin");
        long writtenLen = AcBinBuilder.buildToFile(outFile, List.of(usa), List.of(ncPts, List.of()), cfg);

        assertEquals(expectedBytes.length, writtenLen);
        assertArrayEquals(expectedBytes, Files.readAllBytes(outFile));

        try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(outFile)) {
            AcBin ac = new AcBin(stream);
            ac._read();
            assertEquals(Integer.toUnsignedLong(AcBinBuilder.MAGIC), ac.header().magic());
            assertEquals(AcBinBuilder.FLAGS_DEFAULT, ac.header().flags());
            assertFalse(ac.header().full32bitSectionOffsets());
            assertEquals(3, ac.header().sectionCount());
            for (int s = 0; s < ac.sectionTable().size(); s++) {
                AcBin.SectionEntry se = ac.sectionTable().get(s);
                AcBin.SectionData sd = se.body();
                assertTrue(sd.hasValidTerminal());
                int secOffset = se.offset().intValue();
                int payloadStart = sd.payloadStartRel().intValue();
                int byteSize = se.byteSize().intValue();
                assertEquals(
                        AcVarints.crc32(expectedBytes, secOffset + payloadStart, byteSize - payloadStart),
                        sd.payloadCrc32());
            }
        }
    }

    @Test
    void testLargeOffsetFlagAndUnsigned32BitSectionOffsetsAbove2GiB() throws Exception {
        assertEquals(AcBinBuilder.FLAGS_DEFAULT, AcBinBuilder.headerFlagsForFileSize((1L << 31) - 1));
        assertEquals(AcBinBuilder.FLAGS_LARGE_OFFSET, AcBinBuilder.headerFlagsForFileSize(1L << 31));
        assertEquals(AcBinBuilder.FLAGS_LARGE_OFFSET, AcBinBuilder.headerFlagsForFileSize(3_500_000_000L));

        // Verify Kaitai FileChannelKaitaiStream decodes FLAGS_LARGE_OFFSET (0x0163) with section offset > 2 GiB
        Path sparseAc = tempDir.resolve("large_offset_ac.bin");
        byte[] dummySec0 = new byte[12 + 13 * 4 + 8]; // empty valid sec0: 12B hdr + 13 groups + 1 terminal
        long sec1Offset = 0x8000_1000L; // > 2 GiB (bit 31 set)
        byte[] dummySec1 = new byte[12 + 24 * 4 + 8]; // empty valid sec1: 12B hdr + 24 groups + 1 terminal
        long totalSize = sec1Offset + dummySec1.length;

        ByteBuffer s0Hdr = ByteBuffer.wrap(dummySec0).order(ByteOrder.LITTLE_ENDIAN);
        s0Hdr.putInt(0); // secIdx=0, pages=0
        s0Hdr.putInt(0); // crc32 of empty payload
        s0Hdr.putInt(0xffff_ffff);
        s0Hdr.position(12 + 13 * 4);
        s0Hdr.putInt(dummySec0.length);
        s0Hdr.putInt(0);

        ByteBuffer s1Hdr = ByteBuffer.wrap(dummySec1).order(ByteOrder.LITTLE_ENDIAN);
        s1Hdr.putInt(1); // secIdx=1, pages=0
        s1Hdr.putInt(0);
        s1Hdr.putInt(0);
        s1Hdr.position(12 + 24 * 4);
        s1Hdr.putInt(dummySec1.length);
        s1Hdr.putInt(0);

        try (FileChannel ch = FileChannel.open(sparseAc,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer hdr = ByteBuffer.allocate(28 + 16).order(ByteOrder.LITTLE_ENDIAN);
            hdr.putInt(AcBinBuilder.MAGIC);
            hdr.putShort((short) AcBinBuilder.FLAGS_LARGE_OFFSET);
            hdr.putShort((short) AcBinBuilder.NAMES_PER_RECORD);
            hdr.putInt(2); // totalPages=0, sectionCount=2
            hdr.putShort((short) AcBinBuilder.VERSION_MAJOR);
            hdr.putShort((short) AcBinBuilder.VERSION_MINOR);
            hdr.putInt(1700000000);
            hdr.putInt((int) totalSize);
            hdr.putInt(0);
            hdr.putInt(44); // sec0 offset
            hdr.putInt(0);
            hdr.putInt((int) sec1Offset); // bit 31 set
            hdr.putInt(0);
            hdr.flip();
            while (hdr.hasRemaining()) ch.write(hdr);
            ch.write(ByteBuffer.wrap(dummySec0));
            ch.position(sec1Offset);
            ch.write(ByteBuffer.wrap(dummySec1));
        }

        try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(sparseAc)) {
            AcBin ac = new AcBin(stream);
            ac._read();
            assertEquals(AcBinBuilder.FLAGS_LARGE_OFFSET, ac.header().flags());
            assertTrue(ac.header().full32bitSectionOffsets());
            assertEquals(totalSize, ac.header().fileSize());
            assertEquals(sec1Offset, ac.sectionTable().get(1).offset());
            assertFalse(ac.sectionTable().get(1).offsetFlagBit31());
            assertEquals(dummySec1.length, ac.sectionTable().get(1).byteSize());
            assertTrue(ac.sectionTable().get(1).body().hasValidTerminal());
        }
    }

    @Test
    void testSection0Group4NearbyCitiesByCentroidProximity() throws Exception {
        // 13 cities sorted alphabetically: City00..City12; City00..City10 around NC, City11 in CA, City12 in AU
        List<AcBinBuilder.CitySpec> cities = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            cities.add(new AcBinBuilder.CitySpec(
                    String.format("City%02d", i),
                    3575000 + i * 1000,
                    -7870000 - i * 1000,
                    i,
                    List.of(),
                    List.of()
            ));
        }
        cities.add(new AcBinBuilder.CitySpec("City11_LA", 3405223, -11824368, 11, List.of(), List.of()));
        cities.add(new AcBinBuilder.CitySpec("City12_SYD", -3386882, 15120929, 12, List.of(), List.of()));

        AcBinBuilder.CountrySpec world = new AcBinBuilder.CountrySpec("USA", "World", List.of(
                new AcBinBuilder.StateSpec("Region", cities)
        ));

        byte[] acBytes = AcBinBuilder.build(List.of(world), AcBinBuilder.BuildConfig.defaults(1700000000L));
        AcBin ac = new AcBin(new ByteBufferKaitaiStream(acBytes));
        ac._read();

        AcBin.SectionData sec0 = ac.sectionTable().get(0).body();
        AcBin.GroupEntry g4 = sec0.groups().get(4);
        assertTrue(g4.pageCountRaw() >= 1);

        int g4Start = g4.startPage().intValue();
        AcBin.V22ListPage g4Page = new AcBin.V22ListPage(
                new ByteBufferKaitaiStream(sec0.pageIndex().get(g4Start).page().payload()));
        g4Page._read();
        assertEquals(13, g4Page.recordCount());

        for (int cid = 0; cid < 13; cid++) {
            List<AcBin.V22Be> vals = g4Page.slots().get(cid).record().values();
            assertEquals(10, vals.size(), "Each city should have up to 10 nearby city IDs");
            Set<Integer> seen = new HashSet<>();
            for (AcBin.V22Be v : vals) {
                int nid = v.value().intValue();
                assertNotEquals(cid, nid, "City must not list itself as nearby");
                assertTrue(nid >= 0 && nid < 13);
                assertTrue(seen.add(nid), "Nearby city IDs must be unique");
            }
        }

        // City00 (index 0) must have City01 (index 1) first and exclude distant City11_LA (11) & City12_SYD (12)
        List<Integer> c0Nearby = g4Page.slots().get(0).record().values().stream()
                .map(v -> v.value().intValue()).toList();
        assertEquals(1, c0Nearby.get(0));
        assertFalse(c0Nearby.contains(11));
        assertFalse(c0Nearby.contains(12));
    }

    @Test
    void testMultiLanguageSupportAcrossCountriesAndStates() throws Exception {
        int langEnu = 16;
        int langDeu = 20;
        int langFra = 14;

        AcBinBuilder.CountrySpec deu = new AcBinBuilder.CountrySpec("DEU", "Deutschland", List.of(
                new AcBinBuilder.StateSpec("Bayern", List.of(
                        new AcBinBuilder.CitySpec("München", 4813512, 1158198, 0, List.of(
                                new AcBinBuilder.StreetSpec("Maximilianstrasse", List.of(), List.of("80539"), List.of())
                        ), List.of("80539"))
                )) // inherits langDeu = 20 from country
        ), langDeu);

        AcBinBuilder.CountrySpec che = new AcBinBuilder.CountrySpec("CHE", "Schweiz", List.of(
                new AcBinBuilder.StateSpec("Genève", List.of(
                        new AcBinBuilder.CitySpec("Genève", 4620439, 614316, 0, List.of(
                                new AcBinBuilder.StreetSpec("Rue du Rhône", List.of(), List.of("1204"), List.of())
                        ), List.of("1204"))
                ), langFra)
        ), langDeu);

        AcBinBuilder.CountrySpec usa = new AcBinBuilder.CountrySpec("USA", "United States", List.of(
                new AcBinBuilder.StateSpec("NC", List.of(
                        new AcBinBuilder.CitySpec("Cary", 3579154, -7878112, 0, List.of(
                                new AcBinBuilder.StreetSpec("Main Street", List.of(), List.of("27513"), List.of())
                        ), List.of("27513"))
                ))
        ), langEnu);

        byte[] bytes = AcBinBuilder.build(List.of(deu, che, usa), AcBinBuilder.BuildConfig.defaults(1700000000L));
        AcBin ac = new AcBin(new ByteBufferKaitaiStream(bytes));
        ac._read();

        AcBin.SectionData sec0 = ac.sectionTable().get(0).body();
        // Verify Section 0 Group 8 display string languages
        int g8Start = sec0.groups().get(8).startPage().intValue();
        AcBin.GlobalDisplayStringPage g8Page = new AcBin.GlobalDisplayStringPage(
                new ByteBufferKaitaiStream(sec0.pageIndex().get(g8Start).page().payload()));
        g8Page._read();
        Set<Integer> g8Langs = g8Page.slots().stream()
                .filter(s -> s.endOff() > s.startOff())
                .map(s -> s.record().language())
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(g8Langs.contains(langDeu));
        assertTrue(g8Langs.contains(langFra));
        assertTrue(g8Langs.contains(langEnu));

        // Verify Section 0 Group 11 state city-trie languages
        int g11Start = sec0.groups().get(11).startPage().intValue();
        AcBin.AdminDirectoryPage g11Page = new AcBin.AdminDirectoryPage(
                new ByteBufferKaitaiStream(sec0.pageIndex().get(g11Start).page().payload()));
        g11Page._read();
        assertEquals(langDeu, g11Page.rows().get(0).language().intValue());
        assertEquals(langFra, g11Page.rows().get(1).language().intValue());
        assertEquals(langEnu, g11Page.rows().get(2).language().intValue());
        assertEquals(0, g11Page.rows().get(3).language().intValue()); // global -1 mixed-language wildcard

        // Verify Regional Section 2 (Genève) Group 12 name record language == langFra (14)
        AcBin.SectionData geneveSec = ac.sectionTable().get(2).body();
        int g12Start = geneveSec.groups().get(12).startPage().intValue();
        AcBin.RegionalNamePage g12Page = new AcBin.RegionalNamePage(
                new ByteBufferKaitaiStream(geneveSec.pageIndex().get(g12Start).page().payload()));
        g12Page._read();
        assertEquals(langFra, g12Page.slots().get(1).record().language());
    }

    @Test
    void testSuperSectionAutoCoarseningAbove254States() throws Exception {
        // 1) Single country with 265 states + intersections on small states
        List<AcBinBuilder.StateSpec> manyStates = new ArrayList<>();
        List<List<AcBinBuilder.IntersectionPoint>> manyPts = new ArrayList<>();
        for (int i = 0; i < 265; i++) {
            List<AcBinBuilder.StreetSpec> sts = new ArrayList<>();
            sts.add(new AcBinBuilder.StreetSpec("First Street " + i, List.of(), List.of(), List.of()));
            sts.add(new AcBinBuilder.StreetSpec("Second Street " + i, List.of(), List.of(), List.of()));
            // Make states 0..9 larger so they remain unmerged while tiny states fold
            if (i < 10) {
                for (int extra = 0; extra < 15; extra++) {
                    sts.add(new AcBinBuilder.StreetSpec("Major Ave " + i + "_" + extra, List.of(), List.of(), List.of()));
                }
            }
            manyStates.add(new AcBinBuilder.StateSpec("State_" + i, List.of(
                    new AcBinBuilder.CitySpec("City_" + i, 3500000 + i * 100, -7800000 - i * 100, 0, sts, List.of())
            )));
            manyPts.add(List.of(new AcBinBuilder.IntersectionPoint(3500000 + i * 100, -7800000 - i * 100, List.of(0, 1))));
        }

        AcBinBuilder.CountrySpec bigCountry = new AcBinBuilder.CountrySpec("USA", "United States", manyStates);
        AcBinBuilder.CoarsenedDataset coarsened = AcBinBuilder.packWithSectionCap(
                List.of(bigCountry), manyPts, AcBinBuilder.MAX_SECTIONS);
        int foldedStates = coarsened.countries().stream().mapToInt(c -> c.states().size()).sum();
        assertTrue(foldedStates <= AcBinBuilder.MAX_REGIONAL_SECTIONS);
        int foldedCities = coarsened.countries().stream()
                .flatMap(c -> c.states().stream())
                .mapToInt(s -> s.cities().size())
                .sum();
        assertEquals(265, foldedCities, "Coarsening must retain all cities without dropping data");

        Path outFile = tempDir.resolve("coarsened_ac.bin");
        AcBinBuilder.buildToFile(outFile, List.of(bigCountry), manyPts, AcBinBuilder.BuildConfig.defaults(1700000000L));
        try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(outFile)) {
            AcBin ac = new AcBin(stream);
            ac._read();
            assertTrue(ac.header().sectionCount() < 255);
            assertEquals(foldedStates + 1L, ac.header().sectionCount());
            assertTrue(ac.sectionTable().get(0).body().hasValidTerminal());
        }

        // 2) 265 separate 1-state countries -> cross-country super-section folding
        List<AcBinBuilder.CountrySpec> manyCountries = new ArrayList<>();
        for (int i = 0; i < 265; i++) {
            manyCountries.add(new AcBinBuilder.CountrySpec(
                    String.format("C%02d", i % 100),
                    "Country_" + i,
                    List.of(new AcBinBuilder.StateSpec("Prov_" + i, List.of(
                            new AcBinBuilder.CitySpec("Capital_" + i, 100000 + i * 100, 200000 + i * 100, 0, List.of(), List.of())
                    )))
            ));
        }
        byte[] globalBytes = AcBinBuilder.build(manyCountries, AcBinBuilder.BuildConfig.defaults(1700000000L));
        AcBin globalAc = new AcBin(new ByteBufferKaitaiStream(globalBytes));
        globalAc._read();
        assertTrue(globalAc.header().sectionCount() < 255);
    }

    @Test
    void testRegionalRoutingSemanticsAndDefaultSpeeds() {
        // Strict policy remains strict
        assertThrows(IllegalArgumentException.class, () -> RoutingSemantics.planDirection(
                Map.of("highway", "motorway"), RoutingSemantics.Policy.strict()));
        assertThrows(IllegalArgumentException.class, () -> RoutingSemantics.planDirection(
                Map.of("highway", "primary", "junction", "roundabout"), RoutingSemantics.Policy.strict()));

        // NAUC policy: motorway & roundabout oneway, trunk two-way unless tagged
        RoutingSemantics.Policy na = RoutingSemantics.Policy.forRegion(RegionProfile.NAUC);
        assertEquals(new RoutingSemantics.DirectionPlan(true, false, false),
                RoutingSemantics.planDirection(Map.of("highway", "motorway"), na));
        assertEquals(new RoutingSemantics.DirectionPlan(true, false, false),
                RoutingSemantics.planDirection(Map.of("highway", "secondary", "junction", "roundabout"), na));
        assertEquals(new RoutingSemantics.DirectionPlan(true, true, false),
                RoutingSemantics.planDirection(Map.of("highway", "trunk"), na));

        // EU / ANZ policy: motorway, trunk_link, and roundabout rules
        RoutingSemantics.Policy eu = RoutingSemantics.Policy.forRegion(RegionProfile.EU);
        RoutingSemantics.Policy anz = RoutingSemantics.Policy.forRegion(RegionProfile.ANZ);
        assertEquals(new RoutingSemantics.DirectionPlan(true, false, false),
                RoutingSemantics.planDirection(Map.of("highway", "trunk_link"), eu));
        assertEquals(new RoutingSemantics.DirectionPlan(true, false, false),
                RoutingSemantics.planDirection(Map.of("highway", "trunk_link"), anz));
        assertEquals(new RoutingSemantics.DirectionPlan(true, false, false),
                RoutingSemantics.planDirection(Map.of("highway", "trunk", "motorroad", "yes", "dual_carriageway", "yes"), eu));

        // Metric default speeds for EU / ANZ vs NAUC
        assertEquals(50, RoutingSemantics.defaultSpeedKph("residential", RegionProfile.EU));
        assertEquals(80, RoutingSemantics.defaultSpeedKph("secondary", RegionProfile.EU));
        assertEquals(100, RoutingSemantics.defaultSpeedKph("primary", RegionProfile.EU));
        assertEquals(120, RoutingSemantics.defaultSpeedKph("trunk", RegionProfile.EU));
        assertEquals(130, RoutingSemantics.defaultSpeedKph("motorway", RegionProfile.EU));

        assertEquals(50, RoutingSemantics.defaultSpeedKph("residential", RegionProfile.ANZ));
        assertEquals(80, RoutingSemantics.defaultSpeedKph("primary", RegionProfile.ANZ));
        assertEquals(100, RoutingSemantics.defaultSpeedKph("trunk", RegionProfile.ANZ));
        assertEquals(110, RoutingSemantics.defaultSpeedKph("motorway", RegionProfile.ANZ));

        assertEquals(40, RoutingSemantics.defaultSpeedKph("residential", RegionProfile.NAUC));
        assertEquals(15, RoutingSemantics.defaultSpeedKph("service", RegionProfile.NAUC));
        assertEquals(15, RoutingSemantics.defaultSpeedKph("service", RegionProfile.EU));
        assertEquals(15, RoutingSemantics.defaultSpeedKph("service", RegionProfile.ANZ));
        assertEquals(105, RoutingSemantics.defaultSpeedKph("motorway", RegionProfile.NAUC));

        // Regional speed category classification
        RoutingSemantics.RoadAttributes euPrimary = RoutingSemantics.classifyRoad(
                Map.of("highway", "primary"), RegionProfile.EU);
        assertEquals(3, euPrimary.speedCategory()); // 100 km/h -> cat 3
        RoutingSemantics.RoadAttributes naPrimary = RoutingSemantics.classifyRoad(
                Map.of("highway", "primary"), RegionProfile.NAUC);
        assertEquals(4, naPrimary.speedCategory());
    }

    @Test
    void testStreamingMd5Manifest() throws Exception {
        Path lmoreDir = tempDir.resolve("lmore_data");
        Files.createDirectories(lmoreDir.resolve("sub"));

        byte[] emptyBytes = new byte[0];
        // Larger than 8 KiB streaming buffer and unaligned to 8 KiB
        byte[] largeBytes = new byte[262_161];
        for (int i = 0; i < largeBytes.length; i++) {
            largeBytes[i] = (byte) ((i * 31 + 7) & 0xff);
        }

        Files.write(lmoreDir.resolve("adas.binary"), emptyBytes);
        Files.write(lmoreDir.resolve("data.binary0"), largeBytes);
        Files.writeString(lmoreDir.resolve("sub/info.txt"), "open-gen2-maps");

        SyncCardPackager.writeMd5Manifest(lmoreDir);

        String expectedLargeMd5 = HexFormat.of().formatHex(
                MessageDigest.getInstance("MD5").digest(largeBytes));
        assertEquals(expectedLargeMd5, SyncCardPackager.md5HexStream(lmoreDir.resolve("data.binary0")));

        List<String> lines = Files.readAllLines(lmoreDir.resolve("md5manifest.txt"));
        assertTrue(lines.contains("d41d8cd98f00b204e9800998ecf8427e  ./adas.binary"));
        assertTrue(lines.contains("d41d8cd98f00b204e9800998ecf8427e  ./md5manifest.txt"));
        assertTrue(lines.contains(expectedLargeMd5 + "  ./data.binary0"));
    }

    @Test
    void testAddressPointCityPolygonAndBuildingWayResolution() throws Exception {
        // Admin level 8 city polygon "Cary" covering lat [35.78, 35.80], lon [-78.80, -78.76]
        // Road "North Academy Street" inside Cary (without addr:city tag)
        // 1) Node address 101 North Academy Street WITHOUT addr:city
        // 2) Building way 316 North Academy Street WITHOUT addr:city
        // 3) Multipolygon building relation 500 North Academy Street WITHOUT addr:city
        String osmXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <osm version="0.6" generator="test">
                  <node id="1" lat="35.7800" lon="-78.8000"/>
                  <node id="2" lat="35.7800" lon="-78.7600"/>
                  <node id="3" lat="35.8000" lon="-78.7600"/>
                  <node id="4" lat="35.8000" lon="-78.8000"/>
                  <way id="10">
                    <nd ref="1"/><nd ref="2"/><nd ref="3"/><nd ref="4"/><nd ref="1"/>
                  </way>
                  <relation id="100">
                    <member type="way" ref="10" role="outer"/>
                    <tag k="type" v="boundary"/>
                    <tag k="boundary" v="administrative"/>
                    <tag k="admin_level" v="8"/>
                    <tag k="name" v="Cary"/>
                  </relation>

                  <node id="20" lat="35.7900" lon="-78.7800"/>
                  <node id="21" lat="35.7920" lon="-78.7800"/>
                  <way id="200">
                    <nd ref="20"/><nd ref="21"/>
                    <tag k="highway" v="residential"/>
                    <tag k="name" v="North Academy Street"/>
                  </way>

                  <node id="30" lat="35.7905" lon="-78.7805">
                    <tag k="addr:housenumber" v="101"/>
                    <tag k="addr:street" v="North Academy Street"/>
                  </node>

                  <node id="40" lat="35.7910" lon="-78.7810"/>
                  <node id="41" lat="35.7910" lon="-78.7808"/>
                  <node id="42" lat="35.7912" lon="-78.7808"/>
                  <node id="43" lat="35.7912" lon="-78.7810"/>
                  <way id="300">
                    <nd ref="40"/><nd ref="41"/><nd ref="42"/><nd ref="43"/><nd ref="40"/>
                    <tag k="building" v="yes"/>
                    <tag k="name" v="Town Hall"/>
                    <tag k="addr:housenumber" v="316"/>
                    <tag k="addr:street" v="North Academy Street"/>
                  </way>

                  <node id="50" lat="35.7915" lon="-78.7815"/>
                  <node id="51" lat="35.7915" lon="-78.7813"/>
                  <node id="52" lat="35.7917" lon="-78.7813"/>
                  <node id="53" lat="35.7917" lon="-78.7815"/>
                  <way id="400">
                    <nd ref="50"/><nd ref="51"/><nd ref="52"/><nd ref="53"/><nd ref="50"/>
                  </way>
                  <relation id="500">
                    <member type="way" ref="400" role="outer"/>
                    <tag k="type" v="multipolygon"/>
                    <tag k="building" v="yes"/>
                    <tag k="addr:housenumber" v="500"/>
                    <tag k="addr:street" v="North Academy Street"/>
                  </relation>
                </osm>
                """;
        Path osmFile = tempDir.resolve("cary_addr.osm");
        Files.writeString(osmFile, osmXml);

        OsmInputReader reader = new OsmInputReader();
        OsmInputReader.Options memOpts = new OsmInputReader.Options();
        OsmInputReader.OsmDataset memDs;
        try (InMemoryNodeStore memStore = new InMemoryNodeStore()) {
            memDs = reader.read(osmFile, memStore, memOpts);
        }
        assertEquals(3, memDs.addressPoints.size());
        for (OsmInputReader.OsmAddressPoint ap : memDs.addressPoints) {
            assertEquals("Cary", ap.city(), "Expected admin_level=8 city Cary for " + ap);
            assertEquals("North Academy Street", ap.street());
        }
        assertEquals(Set.of(101, 316, 500),
                Set.of(memDs.addressPoints.get(0).houseNumber(),
                        memDs.addressPoints.get(1).houseNumber(),
                        memDs.addressPoints.get(2).houseNumber()));

        OsmInputReader.Options spillOpts = new OsmInputReader.Options();
        spillOpts.spillToDisk = true;
        spillOpts.spillDir = tempDir.resolve("osm-spill");
        try (RocksDbNodeStore rocksStore = RocksDbNodeStore.openTemp("rocks-addr-");
             OsmInputReader.OsmDataset spillDs = reader.read(osmFile, rocksStore, spillOpts)) {
            assertEquals(memDs.addressPoints, spillDs.addressPoints);
        }

        // Verify both in-memory and streaming CardCompilerPipeline attach all 3 house points to Cary's street
        // even when defaultCity is something else ("FallbackTown").
        for (boolean streaming : new boolean[]{false, true}) {
            Path cardOut = tempDir.resolve(streaming ? "card_stream" : "card_mem");
            CardCompilerPipeline.CompileConfig cfg = new CardCompilerPipeline.CompileConfig();
            cfg.osmInput = osmFile;
            cfg.outputCardRoot = cardOut;
            cfg.defaultCountry = "USA";
            cfg.defaultState = "NC";
            cfg.defaultCity = "FallbackTown";
            cfg.streaming = streaming;
            cfg.useRocksDb = streaming;

            CardCompilerPipeline.CompileSummary summary = CardCompilerPipeline.compile(cfg);
            assertEquals(1, summary.acStreets(), "streaming=" + streaming);
            assertEquals(3, summary.housePoints(), "streaming=" + streaming);

            Path acBinPath = cardOut.resolve("Data/ac/ac.bin");
            assertTrue(Files.exists(acBinPath));
            try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(acBinPath)) {
                AcBin ac = new AcBin(stream);
                ac._read();
                assertEquals(Integer.toUnsignedLong(AcBinBuilder.MAGIC), ac.header().magic());
                for (AcBin.SectionEntry se : ac.sectionTable()) {
                    assertTrue(se.body().hasValidTerminal());
                }
            }
        }
    }

    @Test
    void testAddressPointPostcodePropagationAndCountryCaseNormalization() throws Exception {
        // Highway has no addr:postcode / addr:country (inherits USA / NC / Cary).
        // Address points use ISO-2 addr:country="US", lowercase addr:city="cary", and addr:postcode="27513" / "27519; 27511".
        String osmXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <osm version="0.6" generator="test">
                  <node id="20" lat="35.7900" lon="-78.7800"/>
                  <node id="21" lat="35.7920" lon="-78.7800"/>
                  <way id="200">
                    <nd ref="20"/><nd ref="21"/>
                    <tag k="highway" v="residential"/>
                    <tag k="name" v="Kildaire Farm Road"/>
                    <tag k="addr:city" v="Cary"/>
                  </way>

                  <node id="30" lat="35.7905" lon="-78.7805">
                    <tag k="addr:housenumber" v="120"/>
                    <tag k="addr:street" v="Kildaire Farm Road"/>
                    <tag k="addr:city" v="cary"/>
                    <tag k="addr:state" v="nc"/>
                    <tag k="addr:country" v="US"/>
                    <tag k="addr:postcode" v="27513"/>
                  </node>
                  <node id="31" lat="35.7910" lon="-78.7805">
                    <tag k="addr:housenumber" v="122"/>
                    <tag k="addr:street" v="Kildaire Farm Road"/>
                    <tag k="addr:city" v="Cary"/>
                    <tag k="addr:country" v="US"/>
                    <tag k="postal_code" v="27519; 27511"/>
                  </node>
                </osm>
                """;
        Path osmFile = tempDir.resolve("cary_postcode.osm");
        Files.writeString(osmFile, osmXml);

        for (boolean streaming : new boolean[]{false, true}) {
            Path cardOut = tempDir.resolve(streaming ? "card_zip_stream" : "card_zip_mem");
            CardCompilerPipeline.CompileConfig cfg = new CardCompilerPipeline.CompileConfig();
            cfg.osmInput = osmFile;
            cfg.outputCardRoot = cardOut;
            cfg.defaultCountry = "USA";
            cfg.defaultState = "NC";
            cfg.defaultCity = "Cary";
            cfg.streaming = streaming;
            cfg.useRocksDb = streaming;

            CardCompilerPipeline.CompileSummary summary = CardCompilerPipeline.compile(cfg);
            assertEquals(1, summary.acStreets(), "streaming=" + streaming);
            assertEquals(2, summary.housePoints(), "streaming=" + streaming);

            Path acBinPath = cardOut.resolve("Data/ac/ac.bin");
            try (FileChannelKaitaiStream stream = FileChannelKaitaiStream.openReadOnly(acBinPath)) {
                AcBin ac = new AcBin(stream);
                ac._read();
                assertEquals(4, ac.header().namesPerRecord(), "Expected Group 13 house-point mode, streaming=" + streaming);
                AcBin.SectionData regional = ac.sectionTable().get(1).body();
                int g7Start = regional.groups().get(7).startPage().intValue();
                AcBin.PageEnvelope p7Env = regional.pageIndex().get(g7Start).page();
                AcBin.RegionalPostalPage p7 = new AcBin.RegionalPostalPage(
                        new io.kaitai.struct.ByteBufferKaitaiStream(p7Env.payload()));
                p7._read();
                assertEquals(3, p7.recordCount(),
                        "Expected 3 postal codes (27511, 27513, 27519) propagated from address points, streaming=" + streaming);
                int g18Start = regional.groups().get(18).startPage().intValue();
                AcBin.AdminDirectoryPage g18Page = new AcBin.AdminDirectoryPage(
                        new io.kaitai.struct.ByteBufferKaitaiStream(regional.pageIndex().get(g18Start).page().payload()));
                g18Page._read();
                assertEquals(1, g18Page.rows().size());
                assertEquals(4, g18Page.rows().get(0).kind());
                assertEquals(0, g18Page.rows().get(0).language(),
                        "Postal trie directory row must use language=0 (language-neutral)");
                int g13Start = regional.groups().get(13).startPage().intValue();
                AcBin.RegionalHousePointPage g13Page = new AcBin.RegionalHousePointPage(
                        new io.kaitai.struct.ByteBufferKaitaiStream(regional.pageIndex().get(g13Start).page().payload()));
                g13Page._read();
                assertEquals(2, g13Page.slots().get(0).record().entries().size(),
                        "Expected 2 house points in Group 13, streaming=" + streaming);
                assertEquals(120, g13Page.slots().get(0).record().entries().get(0).houseNum());
                assertEquals(122, g13Page.slots().get(0).record().entries().get(1).houseNum());
            }
        }
    }
}
