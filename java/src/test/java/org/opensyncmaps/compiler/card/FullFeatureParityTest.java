package org.opensyncmaps.compiler.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.kaitai.struct.ByteBufferKaitaiStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.cli.OpenSyncMapsCli;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.opensyncmaps.kaitai.AcBin;
import org.opensyncmaps.kaitai.LmoreCachedShapePoint;
import org.opensyncmaps.kaitai.LmoreShortcutsIndex;
import org.opensyncmaps.kaitai.PoiCategoryTree;
import org.opensyncmaps.kaitai.PoiMasterRecord;
import org.opensyncmaps.kaitai.ShortcutWeight;

class FullFeatureParityTest {
    private static final String SYNTHETIC_OSM = """
            <?xml version='1.0' encoding='UTF-8'?>
            <osm version='0.6'>
              <node id='1' lat='35.78000' lon='-78.78000'/>
              <node id='2' lat='35.78000' lon='-78.65000'/>
              <node id='3' lat='35.79000' lon='-78.65000'/>
              <node id='4' lat='35.78500' lon='-78.78000'>
                <tag k='addr:housenumber' v='101'/>
                <tag k='addr:street' v='High House Road'/>
                <tag k='addr:city' v='Cary'/>
              </node>
              <node id='5' lat='35.78600' lon='-78.77900'>
                <tag k='name' v='Cary Coffee'/>
                <tag k='amenity' v='cafe'/>
              </node>
              <way id='10'>
                <nd ref='1'/><nd ref='2'/>
                <tag k='highway' v='primary'/>
                <tag k='name' v='High House Road'/>
                <tag k='addr:city' v='Cary'/>
                <tag k='addr:postcode' v='27513'/>
                <tag k='oneway' v='no'/>
              </way>
              <way id='11'>
                <nd ref='2'/><nd ref='3'/>
                <tag k='highway' v='motorway'/>
                <tag k='name' v='Beltline'/>
                <tag k='addr:city' v='Raleigh'/>
                <tag k='addr:postcode' v='27601'/>
              </way>
              <relation id='20'>
                <member type='way' ref='11' role=''/>
                <tag k='type' v='route'/>
                <tag k='route' v='road'/>
                <tag k='network' v='US:I'/>
                <tag k='ref' v='40'/>
              </relation>
            </osm>
            """;

    @Test
    void testCliCompileMergeInspectSemanticsAndRegions(@TempDir Path tmp) throws Exception {
        Path osmPath = tmp.resolve("sample.osm");
        Files.writeString(osmPath, SYNTHETIC_OSM);

        // 1. Strict semantics check rejects motorway lacking explicit oneway and writes reports
        Path repDir = tmp.resolve("sem_rep");
        int semCode = OpenSyncMapsCli.run(new String[]{
                "semantics-check", "--osm", osmPath.toString(), "--region", "NA", "--report-dir", repDir.toString()
        });
        assertEquals(1, semCode);
        assertTrue(Files.exists(repDir.resolve("report.json")));
        assertTrue(Files.exists(repDir.resolve("summary.txt")));

        // 2. Route shield classification & EU/ANZ POI dialects
        var shields = RoutingSemantics.classifyRouteRef("I 40;US 64;NC 54");
        assertEquals(3, shields.shields().size());
        assertEquals(11364, shields.shields().get(0).shieldId());
        assertEquals(11464, shields.shields().get(1).shieldId());
        assertEquals(11596, shields.shields().get(2).shieldId());

        // 3. Full NA compile via CLI (with cached_shape_point > 9999m road, family-1 shortcuts, AC house points & intersections)
        Path naCard = tmp.resolve("na_card");
        assertEquals(0, OpenSyncMapsCli.run(new String[]{
                "compile", "--osm", osmPath.toString(), "--out", naCard.toString(),
                "--region", "NA", "--subregion", "NA_UC", "--psn", "12345678"
        }));

        byte[] csp = Files.readAllBytes(naCard.resolve("Data/lmore_data/cached_shape_point.binary"));
        assertTrue(csp.length > 0, "Expected >11km way 10 to produce cached_shape_point.binary");
        LmoreCachedShapePoint parsedCsp = new LmoreCachedShapePoint(new ByteBufferKaitaiStream(csp));
        parsedCsp._read();
        assertTrue(parsedCsp.pointCount() >= 2);

        assertTrue(Files.exists(naCard.resolve("Data/lmore_data/data.binary1")));
        assertTrue(Files.size(naCard.resolve("Data/lmore_data/shortcuts.binary")) > 0);
        LmoreShortcutsIndex sIdx = new LmoreShortcutsIndex(new ByteBufferKaitaiStream(
                Files.readAllBytes(naCard.resolve("Data/lmore_data/shortcuts_index.binary"))));
        sIdx._read();
        assertTrue(sIdx.sectionCount() > 0);

        byte[] wBytes = Files.readAllBytes(naCard.resolve("Data/shortcut_weight/wolverineeco_weight.binary"));
        assertTrue(wBytes.length > 0);
        ShortcutWeight sw = new ShortcutWeight(new ByteBufferKaitaiStream(wBytes));
        sw._read();
        assertFalse(sw.entries().isEmpty());

        AcBin ac = new AcBin(new ByteBufferKaitaiStream(Files.readAllBytes(naCard.resolve("Data/ac/ac.bin"))));
        ac._read();
        assertEquals(4, ac.header().namesPerRecord());
        AcBin.SectionData s1 = ac.sectionTable().get(1).body();
        assertFalse(s1.groups().get(13).isEmpty());
        assertFalse(s1.groups().get(16).isEmpty());

        // 4. Inspect POI category via PoiInspector CLI (amenity=cafe maps to category 15 Cafes)
        assertEquals(0, OpenSyncMapsCli.run(new String[]{
                "inspect-poi", "--tmdb", naCard.resolve("Data/tmdb").toString(), "--state", "NC", "--category", "15"
        }));

        // 5. Donor merge + gen-key CLI
        Path donorRoot = tmp.resolve("donor");
        for (String rel : DonorCardMerger.REQUIRED_DONOR_PATHS) {
            Files.createDirectories(donorRoot.resolve(rel));
            Files.writeString(donorRoot.resolve(rel).resolve("donor.txt"), rel);
        }
        Files.createDirectories(donorRoot.resolve("Data/Images"));
        Path mergedCard = tmp.resolve("merged_card");
        assertEquals(0, OpenSyncMapsCli.run(new String[]{
                "merge", "--donor", donorRoot.toString(), "--compiled", naCard.toString(),
                "--target", mergedCard.toString(), "--psn", "CAFEBABE", "--keep-compiled-ac", "--keep-compiled-poi"
        }));
        assertTrue(Files.exists(mergedCard.resolve("Nuance/donor.txt")));
        assertTrue(Files.exists(mergedCard.resolve("Data/lmore_data/data.binary1")));
        assertTrue(Files.exists(mergedCard.resolve("Data/Images/POI_Category")));
        assertTrue(Files.exists(mergedCard.resolve("Data/junction/junction_image.pkg")));
        assertFalse(Files.exists(mergedCard.resolve("Data/junction/donor.txt")));
        assertEquals(256, Files.size(mergedCard.resolve("SdCard.key")));

        Path mergedKeepDonorAssets = tmp.resolve("merged_keep_donor_assets");
        assertEquals(0, OpenSyncMapsCli.run(new String[]{
                "merge", "--donor", donorRoot.toString(), "--compiled", naCard.toString(),
                "--target", mergedKeepDonorAssets.toString(), "--psn", "CAFEBABE",
                "--keep-compiled-ac", "--keep-compiled-poi", "--keep-donor-assets"
        }));
        assertTrue(Files.exists(mergedKeepDonorAssets.resolve("Data/junction/donor.txt")));
        assertFalse(Files.exists(mergedKeepDonorAssets.resolve("Data/junction/junction_image.pkg")));

        Path genKeyPath = tmp.resolve("standalone.key");
        assertEquals(0, OpenSyncMapsCli.run(new String[]{
                "gen-key", "--psn", "DEADBEEF", "--out", genKeyPath.toString()
        }));
        assertEquals(256, Files.size(genKeyPath));

        // 6. EU & ANZ regional dialect compilations parse via Kaitai with correct attributes
        Path euCard = tmp.resolve("eu_card");
        assertEquals(0, OpenSyncMapsCli.run(new String[]{
                "compile", "--osm", osmPath.toString(), "--out", euCard.toString(),
                "--region", "EU", "--subregion", "EU", "--country", "DEU", "--state", "BY", "--city", "Munich"
        }));
        PoiMasterRecord euPf = new PoiMasterRecord(new ByteBufferKaitaiStream(
                Files.readAllBytes(euCard.resolve("Data/tmdb/poi_data_eu.tmdb"))));
        euPf._read();
        euPf._fetchInstances();
        assertTrue(euPf.primarySection().featureVectors().isEu());
        assertNotEquals(13, euPf.primarySection().featureVectors().instateCatDescIndex());

        Path anzCard = tmp.resolve("anz_card");
        assertEquals(0, OpenSyncMapsCli.run(new String[]{
                "compile", "--osm", osmPath.toString(), "--out", anzCard.toString(),
                "--region", "ANZ", "--subregion", "ANZ", "--country", "AUS", "--state", "NSW", "--city", "Sydney"
        }));
        PoiCategoryTree anzTree = new PoiCategoryTree(new ByteBufferKaitaiStream(
                Files.readAllBytes(anzCard.resolve("Data/tmdb/category_tree_wolverine_anz.map"))));
        anzTree._read();
        assertEquals("ANZ-", anzTree.languages().get(0).tagRaw());
    }
}
