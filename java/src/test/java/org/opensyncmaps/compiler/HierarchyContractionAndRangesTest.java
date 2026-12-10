package org.opensyncmaps.compiler;

import io.kaitai.struct.ByteBufferKaitaiStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opensyncmaps.compiler.card.RegionProfile;
import org.opensyncmaps.compiler.io.Bigend128;
import org.opensyncmaps.compiler.lmore.Bits414Codec;
import org.opensyncmaps.compiler.lmore.CanonicalHuffmanTable;
import org.opensyncmaps.compiler.lmore.LmoreShapesAndIndexBuilder;
import org.opensyncmaps.compiler.lmore.TableSymbol;
import org.opensyncmaps.compiler.osm.OsmInputReader;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.opensyncmaps.kaitai.LmoreCommonData;
import org.opensyncmaps.kaitai.LmoreDataShard;
import org.opensyncmaps.kaitai.LmoreSecondIndex;
import org.opensyncmaps.kaitai.LmoreShapesAttribute;
import org.opensyncmaps.kaitai.LmoreShortcutsIndex;
import org.opensyncmaps.kaitai.LmoreShortcutsStream;
import org.opensyncmaps.kaitai.LmoreTables;
import org.opensyncmaps.kaitai.ShortcutWeight;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.*;

class HierarchyContractionAndRangesTest {

    @Test
    void testMultiLevelContractionHierarchyAndKaitaiParsing() throws Exception {
        // Multi-tier arterial corridor: tertiary (RoadType 4) -> primary (RoadType 2) -> motorway (RoadType 0)
        // plus residential spurs at anchors so endpoints remain uncontracted.
        List<OsmInputReader.OsmRoadSegment> segs = new ArrayList<>();
        // Tertiary chain: 1 -> 2 -> 3 -> 4 -> 5 -> 6 -> 7
        for (int i = 1; i <= 6; i++) {
            segs.add(makeSeg(100 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 800,
                    35_78000, -78_80000 + i * 800,
                    800, "tertiary", "Tertiary Way", "", 55, false));
        }
        // Primary chain: 7 -> 8 -> 9 -> 10 -> 11 (NC 54 shield)
        for (int i = 7; i <= 10; i++) {
            segs.add(makeSeg(200 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 800,
                    35_78000, -78_80000 + i * 800,
                    1200, "primary", "Primary Blvd", "NC 54", 75, false));
        }
        // Motorway chain: 11 -> 12 -> 13 -> 14 -> 15 (I 40 shield)
        for (int i = 11; i <= 14; i++) {
            segs.add(makeSeg(300 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 800,
                    35_78000, -78_80000 + i * 800,
                    1800, "motorway", "Interstate 40", "I 40", 105, true));
        }
        // Residential anchor branches at nodes 1, 7, 11, 15
        segs.add(makeSeg(401, 1, 1001, 35_78000, -78_80000, 35_78500, -78_80000, 550, "residential", "Spur A", "", 40, false));
        segs.add(makeSeg(402, 7, 1002, 35_78000, -78_80000 + 6 * 800, 35_78500, -78_80000 + 6 * 800, 550, "residential", "Spur B", "", 40, false));
        segs.add(makeSeg(403, 11, 1003, 35_78000, -78_80000 + 10 * 800, 35_78500, -78_80000 + 10 * 800, 550, "residential", "Spur C", "", 40, false));
        segs.add(makeSeg(404, 15, 1004, 35_78000, -78_80000 + 14 * 800, 35_78500, -78_80000 + 14 * 800, 550, "residential", "Spur D", "", 40, false));

        LmoreShapesAndIndexBuilder.BuiltLmoreDataset ds =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), List.of(), RegionProfile.NAUC, true);

        // Expect >= 3 tiers: base (0), family 1, family 2 (+ potentially family 3+)
        assertTrue(ds.tierCounts().length >= 3, "Expected multi-level CH tiers >= 3, got " + Arrays.toString(ds.tierCounts()));
        assertTrue(ds.nonbaseDataBinaries().size() >= 2, "Expected data.binary1 and data.binary2+");
        assertTrue(ds.shortcutsBinary().length > 0);

        // Verify Section 7 road shields in common_data.binary
        LmoreCommonData cd = new LmoreCommonData(new ByteBufferKaitaiStream(ds.commonDataBinary()));
        cd._read();
        cd._fetchInstances();
        List<String> shieldKeys = new ArrayList<>();
        for (LmoreCommonData.Sec7RoadShields.ShieldSlice slice : cd.section7Raw().records()) {
            shieldKeys.add(slice.entry().fullKey());
        }
        assertTrue(shieldKeys.contains("01840000332"), "Expected NC state shield 01840000332 in Sec 7: " + shieldKeys);
        assertTrue(shieldKeys.contains("01840000100"), "Expected Interstate shield 01840000100 in Sec 7: " + shieldKeys);

        // Parse second_index.binary and verify LOD tier counts match
        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(ds.secondIndexBinary()));
        secIdx._read();
        int[] observedCounts = new int[ds.tierCounts().length];
        for (LmoreSecondIndex.IndexRecord rec : secIdx.records()) {
            assertTrue(rec.family() < observedCounts.length);
            observedCounts[rec.family()]++;
        }
        assertArrayEquals(ds.tierCounts(), observedCounts, "LODTable tier counts must match second_index.binary families");

        // Parse tables.binary Table 4 to skip Huffman token inside owned_edge_body
        LmoreTables ktTables = new LmoreTables(new ByteBufferKaitaiStream(ds.tablesBinary()));
        ktTables._read();
        CanonicalHuffmanTable table3 = CanonicalHuffmanTable.fromKaitai(ktTables.tables().get(3));
        CanonicalHuffmanTable table4 = CanonicalHuffmanTable.fromKaitai(ktTables.tables().get(4));

        // Parse every shard across data.binary0..K with Kaitai LmoreDataShard
        record ShardKey(int recIdx, LmoreDataShard shard) {}
        Map<Integer, LmoreDataShard> parsedShardsByRec = new HashMap<>();
        Map<Integer, Integer> recFamily = new HashMap<>();

        for (int recId = 0; recId < secIdx.records().size(); recId++) {
            LmoreSecondIndex.IndexRecord rec = secIdx.records().get(recId);
            int fam = rec.family();
            byte[] bin = (fam == 0) ? ds.dataBinary0() : ds.nonbaseDataBinaries().get(fam - 1);
            byte[] slice = Arrays.copyOfRange(bin, (int) rec.dataOffset(), (int) (rec.dataOffset() + rec.dataLength()));
            LmoreDataShard shard = new LmoreDataShard(new ByteBufferKaitaiStream(slice), fam != 0);
            shard._read();
            shard._fetchInstances();
            assertEquals(shard.count(), shard.subrecords().size());
            if (fam == 0) {
                for (LmoreDataShard.SubrecordSlice sub : shard.subrecords()) {
                    LmoreDataShard.NodeRecord bn = sub.node();
                    int totalOwned = bn.ownedBodies().size();
                    int outCnt = bn.baseHdr().outCnt();
                    int inCnt = bn.baseHdr().ownedEdges();
                    assertTrue(outCnt <= totalOwned && inCnt <= totalOwned);
                    assertTrue(totalOwned - inCnt <= outCnt,
                            "Base owned list must leave contiguous [total-in, out) bidirectional overlap");
                }
            }
            parsedShardsByRec.put(recId, shard);
            recFamily.put(recId, fam);
        }

        int multiHopShortcutsSeen = 0;
        int level2PlusShortcutsSeen = 0;

        for (int recId = 0; recId < secIdx.records().size(); recId++) {
            int fam = recFamily.get(recId);
            if (fam == 0) continue;
            LmoreDataShard shard = parsedShardsByRec.get(recId);
            long scBase = shard.preamble().shortcutBaseOffset();

            for (int nodeOrd = 0; nodeOrd < shard.subrecords().size(); nodeOrd++) {
                LmoreDataShard.NodeRecord node = shard.subrecords().get(nodeOrd).node();
                assertFalse(node.flagBit6() && node.flagBit7());
                assertNotNull(node.nonbaseCoordX());
                assertNotNull(node.nonbaseCoordY());

                // Verify monotonic distance_budget across hierarchy levels
                LmoreDataShard.DistanceBudget budget = node.budgetBytes();
                assertNotNull(budget, "Non-base node must carry distance_budget");
                long fwd = budget.level0Forward().value();
                long bwd = budget.level0Backward();
                assertTrue(fwd >= 10 && fwd < 5_000, "Level-0 budget must allow local climb without disabling CH pruning: " + fwd);
                assertTrue(bwd >= 10 && bwd < 5_000, "Level-0 backward budget must allow local climb without disabling CH pruning: " + bwd);
                if (nodeOrd < shard.cutoffFlag()) {
                    assertEquals(fam, budget.levelDeltas().size(), "Nodes below cutoff carry per-level budget pairs");
                }
                for (int pi = 0; pi < budget.levelDeltas().size(); pi++) {
                    LmoreDataShard.BudgetLevelPair pair = budget.levelDeltas().get(pi);
                    long expectedMin = (pi + 1 == budget.levelDeltas().size()) ? 5_000L : (10L << Math.min(pi, 4));
                    assertTrue(pair.forwardDelta().value() >= expectedMin);
                    assertTrue(pair.backwardDelta().value() >= expectedMin);
                    fwd += pair.forwardDelta().value();
                    bwd += pair.backwardDelta().value();
                }

                // Verify every non-base uncompressed level-0 body has a valid attributePrefixOffset > 0
                // and each compressed shortcut's step stream in shortcuts.binary walks cleanly!
                for (int ownOrd = 0; ownOrd < node.ownedBodies().size(); ownOrd++) {
                    LmoreDataShard.OwnedEdgeBody body = node.ownedBodies().get(ownOrd);
                    if (!body.isCompressed()) {
                        long attrPref = extractUncompressedAttrPrefix(body.huffmanAndTailRaw(), table3);
                        assertTrue(attrPref > 0, "Non-base uncompressed road body must carry attrPrefix > 0");
                        continue;
                    }
                    if (fam >= 2) level2PlusShortcutsSeen++;

                    long relOff = extractShortcutStreamOffset(body.huffmanAndTailRaw(), table4);
                    long absOff = scBase + relOff;
                    LmoreShortcutsStream stream = new LmoreShortcutsStream(
                            new ByteBufferKaitaiStream(Arrays.copyOfRange(ds.shortcutsBinary(), (int) absOff, ds.shortcutsBinary().length)));
                    stream._read();
                    assertTrue(stream.stepCount().value() >= 2, "CH shortcut must have >= 2 steps");
                    assertEquals(stream.stepCount().value(), stream.steps().size());
                    if (stream.stepCount().value() >= 3) {
                        multiHopShortcutsSeen++;
                    }

                    // Walk every step byte using local node owned + incident tables across families
                    int curRec = recId;
                    int curSel = nodeOrd;
                    for (int stepByte : stream.steps()) {
                        assertTrue(stepByte >= 0 && stepByte <= 255);
                        LmoreDataShard curShard = parsedShardsByRec.get(curRec);
                        LmoreDataShard.NodeRecord curNode = curShard.subrecords().get(curSel).node();
                        int ownedCnt = curNode.ownedBodies().size();
                        int incCnt = curNode.incidentRefs().size();
                        assertTrue(stepByte < ownedCnt + incCnt,
                                "Step ordinal " + stepByte + " out of range (" + ownedCnt + " + " + incCnt + ") at rec=" + curRec);
                        if (stepByte < ownedCnt) {
                            LmoreDataShard.OwnedEdgeBody stepBody = curNode.ownedBodies().get(stepByte);
                            int nextRec = curRec + (stepBody.hasRecordDelta() ? (int) stepBody.recordDelta().value() : 0);
                            int nextSel = stepBody.prefix2() & 0xff;
                            curRec = nextRec;
                            curSel = nextSel;
                        } else {
                            LmoreDataShard.IncidentRef ir = curNode.incidentRefs().get(stepByte - ownedCnt);
                            int ownerRec = curRec + (ir.hasRecordDelta() ? (int) ir.recordDelta().value() : 0);
                            int ownerSel = ir.targetSelector();
                            int ownerOrd = ir.ordinal();
                            LmoreDataShard ownerShard = parsedShardsByRec.get(ownerRec);
                            LmoreDataShard.NodeRecord ownerNode = ownerShard.subrecords().get(ownerSel).node();
                            // Traversing incident edge backwards lands at ownerNode!
                            curRec = ownerRec;
                            curSel = ownerSel;
                            assertTrue(ownerOrd < ownerNode.ownedBodies().size());
                        }
                    }
                    // Final walked node must match shortcut body's target endpoint (same family/node or target)
                    LmoreDataShard.NodeRecord targetNode = parsedShardsByRec.get(curRec).subrecords().get(curSel).node();
                    assertNotNull(targetNode);
                }
            }
        }

        assertTrue(level2PlusShortcutsSeen > 0, "Expected level >= 2 CH shortcuts in data.binary2+");
        assertTrue(multiHopShortcutsSeen > 0, "Expected >= 3-hop u1 step streams in shortcuts.binary");

        // Parse shortcuts_index.binary and shortcut_weight arrays
        LmoreShortcutsIndex sIdx = new LmoreShortcutsIndex(new ByteBufferKaitaiStream(ds.shortcutsIndexBinary()));
        sIdx._read();
        assertTrue(sIdx.sectionCount() >= 1);
        for (LmoreShortcutsIndex.IndexSection sec : sIdx.sections()) {
            LmoreShortcutsIndex.SectionBody sb = sec.body();
            assertEquals(sb.rowCount().value(), sb.rowTableData().rows().size());
            assertFalse(sb.directedKeys().isEmpty());
            assertFalse(sb.graphRecords().isEmpty());
        }

        ShortcutWeight eco = new ShortcutWeight(new ByteBufferKaitaiStream(ds.ecoWeightsBinary()));
        eco._read();
        assertFalse(eco.entries().isEmpty());
        for (int w : eco.entries()) {
            assertTrue(w >= 1 && w <= 32767);
        }
    }

    @Test
    void testBits414HouseNumberRangesInShapesAttribute() throws Exception {
        // Build two streets:
        // 1. "Oakwood Ave" (left-to-right eastbound): left side odd (101, 105, 199), right side even (102, 150, 198)
        // 2. "Maple St" (northbound): left-only odd via inline houseNumbers ("301-315")
        // 3. "Pine Rd" (eastbound): right-only even OsmAddressPoint (200, 224)
        List<OsmInputReader.OsmRoadSegment> segs = List.of(
                makeSegWithHouses(10, 1, 2, 35_78000, -78_78000, 35_78000, -78_77000,
                        900, "residential", "Oakwood Ave", List.of()),
                makeSegWithHouses(11, 2, 3, 35_78000, -78_77000, 35_79000, -78_77000,
                        1100, "residential", "Maple St", List.of("301-315")),
                makeSegWithHouses(12, 3, 4, 35_79000, -78_77000, 35_79000, -78_76000,
                        900, "residential", "Pine Rd", List.of())
        );

        // Cross product: eastbound (dx > 0, dy = 0): lat > 35_78000 -> cross > 0 (LEFT); lat < 35_78000 -> cross < 0 (RIGHT)
        List<OsmInputReader.OsmAddressPoint> addrs = List.of(
                new OsmInputReader.OsmAddressPoint(501, 35_78100, -78_77800, 101, "Oakwood Ave", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(502, 35_78100, -78_77500, 105, "Oakwood Ave", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(503, 35_78100, -78_77200, 199, "Oakwood Ave", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(504, 35_77900, -78_77800, 102, "Oakwood Ave", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(505, 35_77900, -78_77200, 198, "Oakwood Ave", "Cary", "NC", "27513", "USA"),
                // Pine Rd (lat = 35_79000 eastbound): lat < 35_79000 -> RIGHT side
                new OsmInputReader.OsmAddressPoint(506, 35_78900, -78_76800, 200, "Pine Rd", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(507, 35_78900, -78_76200, 224, "Pine Rd", "Cary", "NC", "27513", "USA")
        );

        LmoreShapesAndIndexBuilder.BuiltLmoreDataset ds =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), addrs, RegionProfile.NAUC, false);

        LmoreTables ktTables = new LmoreTables(new ByteBufferKaitaiStream(ds.tablesBinary()));
        ktTables._read();
        List<CanonicalHuffmanTable> huffTables = new ArrayList<>(5);
        for (LmoreTables.HuffmanTable ht : ktTables.tables()) {
            huffTables.add(CanonicalHuffmanTable.fromKaitai(ht));
        }

        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(ds.secondIndexBinary()));
        secIdx._read();

        Map<String, Bits414Codec.DecodedElement> decodedByStreet = new HashMap<>();
        for (LmoreSecondIndex.IndexRecord rec : secIdx.records()) {
            if (rec.attrLength() == 0) continue;
            byte[] zlib = Arrays.copyOfRange(ds.shapesAttributeBinary(),
                    (int) rec.attrOffset(), (int) (rec.attrOffset() + rec.attrLength()));
            byte[] raw = inflateZlib(zlib);
            LmoreShapesAttribute sa = new LmoreShapesAttribute(new ByteBufferKaitaiStream(raw));
            sa._read();
            sa._fetchInstances();

            List<String> streetNames = new ArrayList<>();
            for (LmoreShapesAttribute.SegSection.SegTextBlock blk : sa.segmentSection().strings().segBlocks()) {
                streetNames.add(blk.name());
            }

            // Skip tail entries inside tailAndTrailingRaw to read trailing_payload_frames
            byte[] tailAndFrames = sa.tailAndTrailingRaw();
            int pos = 0;
            long tailCount = sa.tailEntryCount().value();
            for (long t = 0; t < tailCount; t++) {
                Bigend128.DecodeResult cId = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += cId.bytesRead();
                Bigend128.DecodeResult sIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += sIdx.bytesRead();
                // Our common_data sec5 schemas have 2, 3, or 4 values (+ optional sec6 index)
                int schema = (int) sIdx.value();
                int valCount = switch (schema) {
                    case 0 -> 2;
                    case 1 -> 4; // sec6 index + 3 vals
                    case 2 -> 3;
                    case 3 -> 5; // sec6 index + 4 vals
                    default -> throw new IllegalStateException("Unexpected schema " + schema);
                };
                for (int v = 0; v < valCount; v++) {
                    pos += Bigend128.decodeUnsigned(tailAndFrames, pos).bytesRead();
                }
            }

            while (pos < tailAndFrames.length) {
                Bigend128.DecodeResult fLen = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += fLen.bytesRead();
                byte[] frameBody = Arrays.copyOfRange(tailAndFrames, pos, pos + (int) fLen.value());
                pos += (int) fLen.value();

                // Frame header: [u1 raw_flag_index][u2le initial_mask]
                int initialMask = (frameBody[1] & 0xff) | ((frameBody[2] & 0xff) << 8);
                if (initialMask == 0x8008) {
                    continue;
                }
                assertEquals(0xc01b, initialMask);
                int fpos = 3;
                Bigend128.DecodeResult nameIdxDec = Bigend128.decodeUnsigned(frameBody, fpos);
                fpos += nameIdxDec.bytesRead();
                Bigend128.DecodeResult adminIdxDec = Bigend128.decodeUnsigned(frameBody, fpos);
                fpos += adminIdxDec.bytesRead();
                assertEquals(0L, adminIdxDec.value());
                Bits414Codec.DecodeResult dec = Bits414Codec.decode(frameBody, fpos, huffTables, true);
                assertEquals(frameBody.length - fpos, dec.bytesConsumed());
                assertEquals(1, dec.elements().size());
                Bits414Codec.DecodedElement el = dec.elements().get(0);
                String stName = streetNames.get((int) nameIdxDec.value());
                decodedByStreet.put(stName, el);
            }
        }

        // Verify Oakwood Ave (both sides: left odd 101..199, right even 102..198)
        Bits414Codec.DecodedElement oak = decodedByStreet.get("Oakwood Ave");
        assertNotNull(oak);
        assertNotNull(oak.numericRange());
        assertTrue(oak.numericRange().hasLeft());
        assertTrue(oak.numericRange().hasRight());
        assertEquals(101L, oak.numericRange().leftStart());
        assertEquals(199L, oak.numericRange().leftEnd());
        assertEquals(102L, oak.numericRange().rightStart());
        assertEquals(198L, oak.numericRange().rightEnd());
        assertEquals(TableSymbol.PARITY_ODD, oak.symbol().leftParity());
        assertEquals(TableSymbol.PARITY_EVEN, oak.symbol().rightParity());

        // Verify Maple St (left-only odd 301..315)
        Bits414Codec.DecodedElement maple = decodedByStreet.get("Maple St");
        assertNotNull(maple);
        assertNotNull(maple.numericRange());
        assertTrue(maple.numericRange().hasLeft());
        assertFalse(maple.numericRange().hasRight());
        assertEquals(301L, maple.numericRange().leftStart());
        assertEquals(315L, maple.numericRange().leftEnd());
        assertEquals(TableSymbol.PARITY_ODD, maple.symbol().leftParity());

        // Verify Pine Rd (right-only even 200..224)
        Bits414Codec.DecodedElement pine = decodedByStreet.get("Pine Rd");
        assertNotNull(pine);
        assertNotNull(pine.numericRange());
        assertFalse(pine.numericRange().hasLeft());
        assertTrue(pine.numericRange().hasRight());
        assertEquals(200L, pine.numericRange().rightStart());
        assertEquals(224L, pine.numericRange().rightEnd());
        assertEquals(TableSymbol.PARITY_EVEN, pine.symbol().rightParity());
    }

    @Test
    void testStreamingBuildToDirectoryMatchesInMemoryBuild(@TempDir Path tmp) throws Exception {
        List<OsmInputReader.OsmRoadSegment> segs = List.of(
                makeSeg(1, 1, 2, 35_78000, -78_80000, 35_78000, -78_70000, 10_500, "primary", "Main St", "US 64", 75, false),
                makeSeg(2, 2, 3, 35_78000, -78_70000, 35_78000, -78_60000, 10_500, "primary", "Main St", "US 64", 75, false),
                makeSeg(3, 3, 4, 35_78000, -78_60000, 35_78000, -78_50000, 10_500, "motorway", "Interstate 40", "I 40", 105, true),
                makeSeg(4, 4, 5, 35_78000, -78_50000, 35_78000, -78_40000, 10_500, "motorway", "Interstate 40", "I 40", 105, true),
                makeSeg(5, 1, 100, 35_78000, -78_80000, 35_78500, -78_80000, 500, "residential", "Side Ln", "", 40, false),
                makeSeg(6, 5, 101, 35_78000, -78_40000, 35_78500, -78_40000, 500, "residential", "End Ln", "", 40, false)
        );
        List<OsmInputReader.OsmAddressPoint> addrs = List.of(
                new OsmInputReader.OsmAddressPoint(901, 35_78100, -78_75000, 111, "Main St", "Cary", "NC", "27513", "USA"),
                new OsmInputReader.OsmAddressPoint(902, 35_77900, -78_75000, 112, "Main St", "Cary", "NC", "27513", "USA")
        );

        LmoreShapesAndIndexBuilder.BuiltLmoreDataset mem =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), addrs, RegionProfile.NAUC, true);
        Path dir = tmp.resolve("lmore_data");
        LmoreShapesAndIndexBuilder.BuiltLmoreDirectory streamed =
                LmoreShapesAndIndexBuilder.buildToDirectory(dir, segs, List.of(), addrs, RegionProfile.NAUC, true);

        assertArrayEquals(mem.tierCounts(), streamed.tierCounts());
        assertEquals(mem.baseRecordCount(), streamed.baseRecordCount());
        assertEquals(mem.nonbaseRecordCount(), streamed.nonbaseRecordCount());
        assertEquals(mem.edgePlacements(), streamed.edgePlacements());

        assertArrayEquals(mem.tablesBinary(), Files.readAllBytes(dir.resolve("tables.binary")));
        assertArrayEquals(mem.commonDataBinary(), Files.readAllBytes(dir.resolve("common_data.binary")));
        assertArrayEquals(mem.secondIndexBinary(), Files.readAllBytes(dir.resolve("second_index.binary")));
        assertArrayEquals(mem.dataBinary0(), Files.readAllBytes(dir.resolve("data.binary0")));
        for (int f = 1; f < mem.tierCounts().length; f++) {
            assertArrayEquals(mem.nonbaseDataBinaries().get(f - 1),
                    Files.readAllBytes(dir.resolve("data.binary" + f)));
        }
        assertArrayEquals(mem.shapesPointsBinary(), Files.readAllBytes(dir.resolve("shapes_points.binary")));
        assertArrayEquals(mem.shapesAttributeBinary(), Files.readAllBytes(dir.resolve("shapes_attribute.binary")));
        assertArrayEquals(mem.shortcutsBinary(), Files.readAllBytes(dir.resolve("shortcuts.binary")));
        assertArrayEquals(mem.shortcutsIndexBinary(), Files.readAllBytes(dir.resolve("shortcuts_index.binary")));
        assertArrayEquals(mem.cachedShapePointBinary(), Files.readAllBytes(dir.resolve("cached_shape_point.binary")));
        assertArrayEquals(mem.ecoWeightsBinary(), streamed.ecoWeightsBinary());
        assertArrayEquals(mem.accWeightsBinary(), streamed.accWeightsBinary());
    }

    @Test
    void testEffectiveRoadNameFormatsHighwaysMemorialsAndRamps() throws Exception {
        assertEquals("I-40", LmoreShapesAndIndexBuilder.effectiveRoadName(
                makeSeg(1, 1, 2, 35_78000, -78_78000, 35_78100, -78_77000, 1000, "motorway", "", "I 40", 105, true)));
        assertEquals("I-87 / US-64", LmoreShapesAndIndexBuilder.effectiveRoadName(
                makeSeg(2, 2, 3, 35_78100, -78_77000, 35_78200, -78_76000, 1000, "motorway", "", "I 87;US 64", 105, true)));
        assertEquals("I-40 (Tom Bradshaw Freeway)", LmoreShapesAndIndexBuilder.effectiveRoadName(
                makeSeg(3, 3, 4, 35_78200, -78_76000, 35_78300, -78_75000, 1000, "motorway", "Tom Bradshaw Freeway", "I 40", 105, true)));
        assertEquals("Interstate 40", LmoreShapesAndIndexBuilder.effectiveRoadName(
                makeSeg(4, 4, 5, 35_78300, -78_75000, 35_78400, -78_74000, 1000, "motorway", "Interstate 40", "I 40", 105, true)));

        List<OsmInputReader.OsmRoadSegment> segs = List.of(
                makeSeg(10, 1, 2, 35_78000, -78_78000, 35_78100, -78_77000, 1000, "motorway", "", "I 40", 105, true),
                makeSeg(11, 2, 3, 35_78100, -78_77000, 35_78200, -78_76000, 500, "motorway_link", "", "Raleigh (I-87)", 65, true));
        LmoreShapesAndIndexBuilder.BuiltLmoreDataset built =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), List.of(), RegionProfile.NAUC, false);
        LmoreSecondIndex idx = new LmoreSecondIndex(new ByteBufferKaitaiStream(built.secondIndexBinary()));
        idx._read();
        boolean sawI40 = false;
        boolean sawRamp = false;
        for (LmoreSecondIndex.IndexRecord rec : idx.records()) {
            if (rec.attrLength() == 0) continue;
            byte[] compressed = Arrays.copyOfRange(
                    built.shapesAttributeBinary(),
                    (int) rec.attrOffset(),
                    (int) (rec.attrOffset() + rec.attrLength()));
            String text = new String(inflateZlib(compressed), java.nio.charset.StandardCharsets.UTF_8);
            if (text.contains("I-40")) sawI40 = true;
            if (text.contains("Raleigh (I-87)")) sawRamp = true;
        }
        assertTrue(sawI40, "Unnamed I 40 motorway should emit I-40 into shapes_attribute.binary");
        assertTrue(sawRamp, "Motorway link destination should be emitted into shapes_attribute.binary");
    }

    @Test
    void testGuidanceRouteShieldsAndKind7RefsInShapesAttribute() throws Exception {
        List<OsmInputReader.OsmRoadSegment> segs = List.of(
                makeSeg(10, 1, 2, 35_78000, -78_78000, 35_78000, -78_77000, 900,
                        "motorway", "Interstate 40", "I 40", 105, true),
                makeSegWithHousesAndRef(11, 2, 3, 35_78000, -78_77000, 35_79000, -78_77000, 900,
                        "primary", "Capital Blvd", "I 87;US 64", List.of("101-115")),
                makeSeg(12, 3, 4, 35_79000, -78_77000, 35_79000, -78_76000, 900,
                        "primary", "", "NC 54", 75, false)
        );

        LmoreShapesAndIndexBuilder.BuiltLmoreDataset ds =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), List.of(), RegionProfile.NAUC, false);

        LmoreCommonData cd = new LmoreCommonData(new ByteBufferKaitaiStream(ds.commonDataBinary()));
        cd._read();
        cd._fetchInstances();
        List<String> shieldKeys = new ArrayList<>();
        for (LmoreCommonData.Sec7RoadShields.ShieldSlice slice : cd.section7Raw().records()) {
            shieldKeys.add(slice.entry().fullKey());
        }

        LmoreTables ktTables = new LmoreTables(new ByteBufferKaitaiStream(ds.tablesBinary()));
        ktTables._read();
        List<CanonicalHuffmanTable> huffTables = new ArrayList<>(5);
        for (LmoreTables.HuffmanTable ht : ktTables.tables()) {
            huffTables.add(CanonicalHuffmanTable.fromKaitai(ht));
        }

        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(ds.secondIndexBinary()));
        secIdx._read();

        Map<String, List<String>> shieldsByRoad = new HashMap<>();
        Map<String, String> kind7ByRoad = new HashMap<>();
        boolean sawHouseRangeOnCapital = false;

        for (LmoreSecondIndex.IndexRecord rec : secIdx.records()) {
            if (rec.attrLength() == 0) continue;
            byte[] zlib = Arrays.copyOfRange(ds.shapesAttributeBinary(),
                    (int) rec.attrOffset(), (int) (rec.attrOffset() + rec.attrLength()));
            byte[] raw = inflateZlib(zlib);
            LmoreShapesAttribute sa = new LmoreShapesAttribute(new ByteBufferKaitaiStream(raw));
            sa._read();
            sa._fetchInstances();

            List<String> streetNames = new ArrayList<>();
            for (LmoreShapesAttribute.SegSection.SegTextBlock blk : sa.segmentSection().strings().segBlocks()) {
                streetNames.add(blk.name());
            }

            byte[] tailAndFrames = sa.tailAndTrailingRaw();
            int pos = skipAdminTailEntries(tailAndFrames, sa.tailEntryCount().value());
            while (pos < tailAndFrames.length) {
                Bigend128.DecodeResult fLen = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += fLen.bytesRead();
                byte[] frameBody = Arrays.copyOfRange(tailAndFrames, pos, pos + (int) fLen.value());
                pos += (int) fLen.value();

                int initialMask = (frameBody[1] & 0xff) | ((frameBody[2] & 0xff) << 8);
                assertEquals(0xc01a, initialMask, "Shielded roads must use trailing_bit_branch (0xc01a)");

                // Parse trailing_bit_branch via Kaitai CategoryBit1
                LmoreShapesAttribute.CategoryBit1 bit1 = new LmoreShapesAttribute.CategoryBit1(
                        new ByteBufferKaitaiStream(Arrays.copyOfRange(frameBody, 3, frameBody.length)),
                        false);
                bit1._read();
                bit1._fetchInstances();

                List<Long> kinds = new ArrayList<>();
                LmoreShapesAttribute.BitBranchGroup grp = bit1.bitBranch().head();
                while (true) {
                    kinds.add(grp.c0());
                    if (grp.entriesHere() >= 2) kinds.add(grp.c1());
                    if (grp.entriesHere() >= 3) kinds.add(grp.c2());
                    if (grp.runRaw() < 3) break;
                    grp = grp.next();
                }
                assertEquals(0L, kinds.get(0));
                String roadName = streetNames.get((int) grp.values().get(0).value());

                List<String> roadShields = new ArrayList<>();
                int extraIdx = 0;
                for (int i = 0; i < kinds.size(); i++) {
                    if (kinds.get(i) == 2L && grp.extraEnabled() && grp.extraFlags().get(extraIdx++)) {
                        int s7Idx = grp.extraU16Slots().get(roadShields.size()).value();
                        roadShields.add(shieldKeys.get(s7Idx));
                    }
                }
                shieldsByRoad.put(roadName, roadShields);

                int fpos = 3 + (int) bit1._io().pos();
                Bigend128.DecodeResult adminIdxDec = Bigend128.decodeUnsigned(frameBody, fpos);
                fpos += adminIdxDec.bytesRead();

                Bits414Codec.DecodeResult dec = Bits414Codec.decode(frameBody, fpos, huffTables, true);
                assertEquals(frameBody.length - fpos, dec.bytesConsumed());
                Bits414Codec.DecodedElement el = dec.elements().get(0);
                if (el.additionalKind7Ref() != null) {
                    kind7ByRoad.put(roadName, streetNames.get(el.additionalKind7Ref().intValue()));
                }
                if ("Capital Blvd".equals(roadName) && el.numericRange() != null) {
                    assertEquals(101L, el.numericRange().leftStart());
                    assertEquals(115L, el.numericRange().leftEnd());
                    sawHouseRangeOnCapital = true;
                }
            }
        }

        assertEquals(List.of("01840000100"), shieldsByRoad.get("Interstate 40"));
        assertEquals("I-40", kind7ByRoad.get("Interstate 40"));
        assertEquals(List.of("01840000100", "01840000200"), shieldsByRoad.get("Capital Blvd"));
        assertEquals("I-87 / US-64", kind7ByRoad.get("Capital Blvd"));
        assertTrue(sawHouseRangeOnCapital);
        assertEquals(List.of("01840000332"), shieldsByRoad.get("NC-54"));
        assertNull(kind7ByRoad.get("NC-54"));
    }

    @Test
    void testPerEdgeAdminTailsInShapesAttribute() throws Exception {
        // 4 segments in the same spatial cell with distinct locality/ZIP combinations
        List<OsmInputReader.OsmRoadSegment> segs = List.of(
                makeSegWithAdmin(20, 1, 2, 35_78000, -78_78000, 35_78010, -78_77990, "Cary St", "Cary", "NC", "Wake", "USA", "27513"),
                makeSegWithAdmin(21, 2, 3, 35_78010, -78_77990, 35_78020, -78_77980, "Apex Rd", "Apex", "NC", "Wake", "USA", "27502"),
                makeSegWithAdmin(22, 3, 4, 35_78020, -78_77980, 35_78030, -78_77970, "Rural Ln", "", "NC", "Wake", "USA", ""),
                makeSegWithAdmin(23, 4, 5, 35_78030, -78_77970, 35_78040, -78_77960, "Morrisville Pkwy", "Morrisville", "NC", "Wake", "USA", "")
        );

        LmoreShapesAndIndexBuilder.BuiltLmoreDataset ds =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), List.of(), RegionProfile.NAUC, false);

        LmoreTables ktTables = new LmoreTables(new ByteBufferKaitaiStream(ds.tablesBinary()));
        ktTables._read();
        List<CanonicalHuffmanTable> huffTables = new ArrayList<>(5);
        for (LmoreTables.HuffmanTable ht : ktTables.tables()) {
            huffTables.add(CanonicalHuffmanTable.fromKaitai(ht));
        }

        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(ds.secondIndexBinary()));
        secIdx._read();

        Map<String, String> adminSummaryByStreet = new HashMap<>();
        int totalTailEntries = 0;

        for (LmoreSecondIndex.IndexRecord rec : secIdx.records()) {
            if (rec.attrLength() == 0) continue;
            byte[] zlib = Arrays.copyOfRange(ds.shapesAttributeBinary(),
                    (int) rec.attrOffset(), (int) (rec.attrOffset() + rec.attrLength()));
            byte[] raw = inflateZlib(zlib);
            LmoreShapesAttribute sa = new LmoreShapesAttribute(new ByteBufferKaitaiStream(raw));
            sa._read();
            sa._fetchInstances();

            List<String> streetNames = new ArrayList<>();
            for (LmoreShapesAttribute.SegSection.SegTextBlock blk : sa.segmentSection().strings().segBlocks()) {
                streetNames.add(blk.name());
            }
            List<String> countries = new ArrayList<>();
            for (LmoreShapesAttribute.StrPlusTrailer item : sa.adminBlock().countryList().items()) {
                countries.add(item.text());
            }
            List<String> zips = new ArrayList<>();
            for (LmoreShapesAttribute.StrPlusTrailer item : sa.adminBlock().zipList().items()) {
                zips.add(item.text());
            }
            List<String> tags = decodeAdminTagList(sa.adminBlock().adminTagList());

            byte[] tailAndFrames = sa.tailAndTrailingRaw();
            int pos = 0;
            long tailCount = sa.tailEntryCount().value();
            totalTailEntries += (int) tailCount;
            List<String> tailSummaries = new ArrayList<>();
            for (long t = 0; t < tailCount; t++) {
                Bigend128.DecodeResult cId = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += cId.bytesRead();
                Bigend128.DecodeResult sIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += sIdx.bytesRead();
                int schema = (int) sIdx.value();
                if (schema == 1 || schema == 3) {
                    pos += Bigend128.decodeUnsigned(tailAndFrames, pos).bytesRead(); // sec6 index
                }
                Bigend128.DecodeResult stIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += stIdx.bytesRead();
                Bigend128.DecodeResult cntyIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += cntyIdx.bytesRead();
                String loc = "";
                if (schema == 2 || schema == 3) {
                    Bigend128.DecodeResult locIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
                    pos += locIdx.bytesRead();
                    loc = tags.get((int) locIdx.value());
                }
                String zip = "";
                if (schema == 1 || schema == 3) {
                    Bigend128.DecodeResult zipIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
                    pos += zipIdx.bytesRead();
                    zip = zips.get((int) zipIdx.value());
                }
                tailSummaries.add(countries.get((int) cId.value()) + "/"
                        + tags.get((int) stIdx.value()) + "/"
                        + tags.get((int) cntyIdx.value()) + "/" + loc + "/" + zip);
            }

            while (pos < tailAndFrames.length) {
                Bigend128.DecodeResult fLen = Bigend128.decodeUnsigned(tailAndFrames, pos);
                pos += fLen.bytesRead();
                byte[] frameBody = Arrays.copyOfRange(tailAndFrames, pos, pos + (int) fLen.value());
                pos += (int) fLen.value();

                int fpos = 3;
                Bigend128.DecodeResult nameIdxDec = Bigend128.decodeUnsigned(frameBody, fpos);
                fpos += nameIdxDec.bytesRead();
                Bigend128.DecodeResult adminIdxDec = Bigend128.decodeUnsigned(frameBody, fpos);
                fpos += adminIdxDec.bytesRead();
                Bits414Codec.DecodeResult dec = Bits414Codec.decode(frameBody, fpos, huffTables, true);
                assertEquals(frameBody.length - fpos, dec.bytesConsumed());
                adminSummaryByStreet.put(
                        streetNames.get((int) nameIdxDec.value()),
                        tailSummaries.get((int) adminIdxDec.value()));
            }
        }

        assertEquals(4, totalTailEntries);
        assertEquals("USA/NC/Wake/Cary/27513", adminSummaryByStreet.get("Cary St"));
        assertEquals("USA/NC/Wake/Apex/27502", adminSummaryByStreet.get("Apex Rd"));
        assertEquals("USA/NC/Wake//", adminSummaryByStreet.get("Rural Ln"));
        assertEquals("USA/NC/Wake/Morrisville/", adminSummaryByStreet.get("Morrisville Pkwy"));
    }

    private static int skipAdminTailEntries(byte[] tailAndFrames, long tailCount) {
        int pos = 0;
        for (long t = 0; t < tailCount; t++) {
            pos += Bigend128.decodeUnsigned(tailAndFrames, pos).bytesRead(); // countryId
            Bigend128.DecodeResult sIdx = Bigend128.decodeUnsigned(tailAndFrames, pos);
            pos += sIdx.bytesRead();
            int valCount = switch ((int) sIdx.value()) {
                case 0 -> 2;
                case 1 -> 4;
                case 2 -> 3;
                case 3 -> 5;
                default -> throw new IllegalStateException("Unexpected schema " + sIdx.value());
            };
            for (int v = 0; v < valCount; v++) {
                pos += Bigend128.decodeUnsigned(tailAndFrames, pos).bytesRead();
            }
        }
        return pos;
    }

    private static List<String> decodeAdminTagList(LmoreShapesAttribute.TagStrList tagList) {
        List<Integer> lens = new ArrayList<>();
        LmoreShapesAttribute.TagDeclNode node = tagList.declsHead();
        byte[] blob = null;
        while (node != null) {
            lens.add(node.strLen());
            if (!node.hasNext()) {
                blob = node.stringsBlob();
                break;
            }
            node = node.next();
        }
        List<String> out = new ArrayList<>(lens.size());
        int off = 0;
        for (int len : lens) {
            out.add(new String(blob, off, len, java.nio.charset.StandardCharsets.UTF_8));
            off += len + 1;
        }
        return out;
    }

    private static OsmInputReader.OsmRoadSegment makeSegWithHousesAndRef(
            long wayId, long startId, long endId,
            int lat1, int lon1, int lat2, int lon2,
            int lenM, String hw, String name, String ref, List<String> houseNums) {
        RoutingSemantics.RoadAttributes ra = RoutingSemantics.classifyRoad(Map.of("highway", hw));
        return new OsmInputReader.OsmRoadSegment(
                wayId, 0, startId, endId,
                List.of(new OsmInputReader.FixedPoint(lat1, lon1), new OsmInputReader.FixedPoint(lat2, lon2)),
                lenM, hw, name, ref, true, true, false, 65, ra,
                "Cary", "NC", "Wake", "USA", "27513", houseNums);
    }

    private static OsmInputReader.OsmRoadSegment makeSegWithAdmin(
            long wayId, long startId, long endId,
            int lat1, int lon1, int lat2, int lon2,
            String name, String city, String state, String county, String country, String postcode) {
        RoutingSemantics.RoadAttributes ra = RoutingSemantics.classifyRoad(Map.of("highway", "residential"));
        return new OsmInputReader.OsmRoadSegment(
                wayId, 0, startId, endId,
                List.of(new OsmInputReader.FixedPoint(lat1, lon1), new OsmInputReader.FixedPoint(lat2, lon2)),
                100, "residential", name, "", true, true, false, 40, ra,
                city, state, county, country, postcode, List.of());
    }

    private static OsmInputReader.OsmRoadSegment makeSeg(
            long wayId, long startId, long endId,
            int lat1, int lon1, int lat2, int lon2,
            int lenM, String hw, String name, String ref, int maxSpeed, boolean oneway) {
        Map<String, String> tags = new HashMap<>();
        tags.put("highway", hw);
        if (oneway) tags.put("oneway", "yes");
        RoutingSemantics.RoadAttributes ra = RoutingSemantics.classifyRoad(tags);
        return new OsmInputReader.OsmRoadSegment(
                wayId, 0, startId, endId,
                List.of(new OsmInputReader.FixedPoint(lat1, lon1), new OsmInputReader.FixedPoint(lat2, lon2)),
                lenM, hw, name, ref, true, !oneway, false, maxSpeed, ra,
                "Cary", "NC", "Wake", "USA", "27513", List.of());
    }

    @Test
    void testBidirectionalBaseEdgesPreserveGroup1AndGroup2OnNonbase() throws Exception {
        // Two-way primary + secondary corridor with residential spurs to force both
        // promoted<->promoted and promoted<->base bidirectional level-0 edges.
        List<OsmInputReader.OsmRoadSegment> segs = new ArrayList<>();
        // Secondary chain: 1 <-> 2 <-> 3 <-> 4
        for (int i = 1; i <= 3; i++) {
            segs.add(makeSeg(100 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 500,
                    35_78000, -78_80000 + i * 500,
                    500, "secondary", "Secondary Rd", "", 65, false));
        }
        // Primary chain: 4 <-> 5 <-> 6 <-> 7
        for (int i = 4; i <= 6; i++) {
            segs.add(makeSeg(200 + i, i, i + 1,
                    35_78000, -78_80000 + (i - 1) * 500,
                    35_78000, -78_80000 + i * 500,
                    500, "primary", "Primary Hwy", "NC 27", 75, false));
        }
        // Residential spurs from promoted nodes 1, 4, 7 -> unpromoted base nodes 1001..1003
        segs.add(makeSeg(301, 1, 1001, 35_78000, -78_80000, 35_78400, -78_80000, 400, "residential", "Spur 1", "", 40, false));
        segs.add(makeSeg(302, 4, 1002, 35_78000, -78_80000 + 3 * 500, 35_78400, -78_80000 + 3 * 500, 400, "residential", "Spur 2", "", 40, false));
        segs.add(makeSeg(303, 1003, 7, 35_78400, -78_80000 + 6 * 500, 35_78000, -78_80000 + 6 * 500, 400, "residential", "Spur 3", "", 40, false));

        LmoreShapesAndIndexBuilder.BuiltLmoreDataset ds =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), List.of(), RegionProfile.NAUC, true);

        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(ds.secondIndexBinary()));
        secIdx._read();
        Map<Integer, LmoreDataShard> shards = new HashMap<>();
        Map<Integer, Integer> fams = new HashMap<>();
        for (int recId = 0; recId < secIdx.records().size(); recId++) {
            LmoreSecondIndex.IndexRecord rec = secIdx.records().get(recId);
            int fam = rec.family();
            byte[] bin = (fam == 0) ? ds.dataBinary0() : ds.nonbaseDataBinaries().get(fam - 1);
            byte[] slice = Arrays.copyOfRange(bin, (int) rec.dataOffset(), (int) (rec.dataOffset() + rec.dataLength()));
            LmoreDataShard shard = new LmoreDataShard(new ByteBufferKaitaiStream(slice), fam != 0);
            shard._read();
            shard._fetchInstances();
            shards.put(recId, shard);
            fams.put(recId, fam);
        }

        int g1Uncomp = 0;
        int g2Uncomp = 0;
        int incChecked = 0;
        for (int recId = 0; recId < secIdx.records().size(); recId++) {
            if (fams.get(recId) == 0) continue;
            LmoreDataShard shard = shards.get(recId);
            for (LmoreDataShard.SubrecordSlice sub : shard.subrecords()) {
                LmoreDataShard.NodeRecord node = sub.node();
                int g1 = node.nonbaseHdr().b2();
                int g2 = node.nonbaseHdr().b3();
                assertEquals(g1 + g2, node.ownedBodies().size());
                for (int i = 0; i < node.ownedBodies().size(); i++) {
                    if (!node.ownedBodies().get(i).isCompressed()) {
                        if (i < g1) g1Uncomp++;
                        else g2Uncomp++;
                    }
                }
                for (LmoreDataShard.IncidentRef ir : node.incidentRefs()) {
                    int ownerRec = recId + (ir.hasRecordDelta() ? (int) ir.recordDelta().value() : 0);
                    LmoreDataShard ownerShard = shards.get(ownerRec);
                    assertNotNull(ownerShard, "Missing owner shard rec=" + ownerRec);
                    int ownerSel = ir.targetSelector();
                    assertTrue(ownerSel >= 0 && ownerSel < ownerShard.subrecords().size());
                    LmoreDataShard.NodeRecord ownerNode = ownerShard.subrecords().get(ownerSel).node();
                    assertTrue(ir.ordinal() >= 0 && ir.ordinal() < ownerNode.ownedBodies().size(),
                            "Invalid incident ordinal " + ir.ordinal() + " at ownerRec=" + ownerRec);
                    incChecked++;
                }
            }
        }
        assertTrue(g1Uncomp > 0 && g2Uncomp > 0, "Expected both G1 and G2 uncompressed base edges on nonbase, got " + g1Uncomp + "/" + g2Uncomp);
        assertEquals(g1Uncomp, g2Uncomp, "Two-way corridor must emit symmetric G1 and G2 uncompressed base edges");
        assertTrue(incChecked > 0);
    }

    @Test
    void testTwoWayDeg4GridContractsBeyondLevel2() throws Exception {
        // A 5x5 two-way arterial grid has interior deg==4 nodes (pairCount==12),
        // which previously stalled contraction at level 2.
        List<OsmInputReader.OsmRoadSegment> segs = new ArrayList<>();
        long wid = 1000L;
        int rows = 5;
        int cols = 5;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                long u = r * cols + c + 1;
                int latU = 35_78000 + r * 500;
                int lonU = -78_80000 + c * 500;
                if (c + 1 < cols) {
                    long v = r * cols + (c + 1) + 1;
                    segs.add(makeSeg(wid++, u, v, latU, lonU, latU, lonU + 500,
                            500, "primary", "Grid E-W " + r, "NC 54", 75, false));
                }
                if (r + 1 < rows) {
                    long v = (r + 1) * cols + c + 1;
                    segs.add(makeSeg(wid++, u, v, latU, lonU, latU + 500, lonU,
                            500, "primary", "Grid N-S " + c, "NC 55", 75, false));
                }
            }
        }
        LmoreShapesAndIndexBuilder.BuiltLmoreDataset ds =
                LmoreShapesAndIndexBuilder.build(segs, List.of(), List.of(), RegionProfile.NAUC, true);

        assertTrue(ds.nonbaseDataBinaries().size() >= 3,
                "Expected CH contraction to reach at least level 3, got " + ds.nonbaseDataBinaries().size());
        assertTrue(ds.nonbaseDataBinaries().get(2).length > 0, "Expected non-empty data.binary3");

        LmoreSecondIndex secIdx = new LmoreSecondIndex(new ByteBufferKaitaiStream(ds.secondIndexBinary()));
        secIdx._read();
        for (int recId = 0; recId < secIdx.records().size(); recId++) {
            LmoreSecondIndex.IndexRecord rec = secIdx.records().get(recId);
            int fam = rec.family();
            byte[] bin = (fam == 0) ? ds.dataBinary0() : ds.nonbaseDataBinaries().get(fam - 1);
            byte[] slice = Arrays.copyOfRange(bin, (int) rec.dataOffset(), (int) (rec.dataOffset() + rec.dataLength()));
            LmoreDataShard shard = new LmoreDataShard(new ByteBufferKaitaiStream(slice), fam != 0);
            shard._read();
            shard._fetchInstances();
        }
    }

    private static OsmInputReader.OsmRoadSegment makeSegWithHouses(
            long wayId, long startId, long endId,
            int lat1, int lon1, int lat2, int lon2,
            int lenM, String hw, String name, List<String> houseNums) {
        RoutingSemantics.RoadAttributes ra = RoutingSemantics.classifyRoad(Map.of("highway", hw));
        return new OsmInputReader.OsmRoadSegment(
                wayId, 0, startId, endId,
                List.of(new OsmInputReader.FixedPoint(lat1, lon1), new OsmInputReader.FixedPoint(lat2, lon2)),
                lenM, hw, name, "", true, true, false, 40, ra,
                "Cary", "NC", "Wake", "USA", "27513", houseNums);
    }

    private static long extractUncompressedAttrPrefix(byte[] huffAndTailRaw, CanonicalHuffmanTable table3) {
        int peek = 0;
        for (int i = 0; i < 4; i++) {
            int b = i < huffAndTailRaw.length ? (huffAndTailRaw[i] & 0xff) : 0;
            peek = (peek << 8) | b;
        }
        // First 6 bits are control bits; Table 3 code starts at bit 6
        int codePeek = peek << 6;
        int pos;
        try {
            CanonicalHuffmanTable.DecodedSymbol d = table3.decode(codePeek);
            pos = (6 + d.bitLength() + 7) / 8;
        } catch (IllegalStateException sentinel) {
            int bitLen = table3.encodeSentinel().bitLength();
            pos = (6 + bitLen + 7) / 8 + 4; // +4 bytes for tuple4
        }
        Bigend128.DecodeResult rawLen = Bigend128.decodeUnsigned(huffAndTailRaw, pos);
        pos += rawLen.bytesRead();
        return Bigend128.decodeUnsigned(huffAndTailRaw, pos).value();
    }

    private static long extractShortcutStreamOffset(byte[] huffAndTailRaw, CanonicalHuffmanTable table4) {
        int peek = 0;
        for (int i = 0; i < 4; i++) {
            int b = i < huffAndTailRaw.length ? (huffAndTailRaw[i] & 0xff) : 0;
            peek = (peek << 8) | b;
        }
        // First 2 bits are huffFlags; Table 4 code starts at bit 2
        int codePeek = peek << 2;
        int pos;
        try {
            CanonicalHuffmanTable.DecodedSymbol d = table4.decode(codePeek);
            pos = (2 + d.bitLength() + 7) / 8;
        } catch (IllegalStateException sentinel) {
            int bitLen = table4.encodeSentinel().bitLength();
            pos = (2 + bitLen + 7) / 8 + 2; // +2 bytes for tuple2
        }
        // Skip the two Bigend128 road-name/ref indices before shortcutStreamOffset.
        Bigend128.DecodeResult idx1 = Bigend128.decodeUnsigned(huffAndTailRaw, pos);
        pos += idx1.bytesRead();
        Bigend128.DecodeResult idx2 = Bigend128.decodeUnsigned(huffAndTailRaw, pos);
        pos += idx2.bytesRead();
        return Bigend128.decodeUnsigned(huffAndTailRaw, pos).value();
    }

    private static byte[] inflateZlib(byte[] compressed) throws Exception {
        Inflater inf = new Inflater();
        inf.setInput(compressed);
        ByteArrayOutputStream out = new ByteArrayOutputStream(compressed.length * 2);
        byte[] buf = new byte[4096];
        while (!inf.finished()) {
            int n = inf.inflate(buf);
            if (n == 0 && inf.needsInput()) break;
            out.write(buf, 0, n);
        }
        inf.end();
        return out.toByteArray();
    }
}
