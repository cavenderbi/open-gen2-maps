package org.opensyncmaps.compiler;

import io.kaitai.struct.ByteBufferKaitaiStream;
import org.junit.jupiter.api.Test;
import org.opensyncmaps.compiler.io.QuadtreeCode;
import org.opensyncmaps.compiler.lmore.CanonicalHuffmanTable;
import org.opensyncmaps.compiler.lmore.LmoreTablesBuilder;
import org.opensyncmaps.compiler.lmore.RoadBodyCodec;
import org.opensyncmaps.compiler.lmore.ShortcutsAndShardBuilder;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.opensyncmaps.compiler.routing.TurnRestrictionCompiler;
import org.opensyncmaps.kaitai.LmoreDataShard;
import org.opensyncmaps.kaitai.LmoreShortcutsIndex;
import org.opensyncmaps.kaitai.LmoreShortcutsStream;
import org.opensyncmaps.kaitai.LmoreTables;
import org.opensyncmaps.kaitai.ShortcutWeight;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RoutingAndShortcutsTest {

    @Test
    void testAccessDirectionRoundaboutAndSpeedClassification() {
        // 1. Strict policy rejects implied roundabout/motorway oneway
        assertThrows(IllegalArgumentException.class, () -> RoutingSemantics.planDirection(
                Map.of("highway", "primary", "junction", "roundabout"), RoutingSemantics.Policy.strict()));
        assertThrows(IllegalArgumentException.class, () -> RoutingSemantics.planDirection(
                Map.of("highway", "motorway"), RoutingSemantics.Policy.strict()));

        // 2. Closed roundabout splitting produces non-loop ring segments with SubType == 0
        List<Long> ring = List.of(100L, 101L, 102L, 103L, 104L, 100L);
        List<List<Long>> segs = RoutingSemantics.splitClosedRoundaboutWay(ring, Set.of(100L, 103L));
        assertEquals(2, segs.size());
        assertEquals(List.of(100L, 101L, 102L, 103L), segs.get(0));
        assertEquals(List.of(103L, 104L, 100L), segs.get(1));

        RoutingSemantics.RoadAttributes rAttr = RoutingSemantics.classifyRoad(
                Map.of("highway", "secondary", "junction", "roundabout", "maxspeed", "35 mph"));
        assertTrue(rAttr.roundabout());
        assertEquals(0, rAttr.subType(), "SubType must be 0 to trigger TemplateRoundAbout::match (0x105d9148)");
        assertNotEquals(8, rAttr.roadType());
        assertEquals(0x03, rAttr.classByte());
        assertEquals(56, RoutingSemantics.parseMaxSpeedKmh("35 mph"));
        assertEquals("56%VD=1", RoutingSemantics.formatCommonDataSpeedString(56, 56));
        assertEquals("80%VD=2|56%VD=3", RoutingSemantics.formatCommonDataSpeedString(80, 56));
    }

    @Test
    void testTurnRestrictionsAndRoadTailCompilation() {
        List<TurnRestrictionCompiler.OsmRestriction> restrictions = List.of(
                // only_straight_on at node with edges 2 (straight) and 3 (right) plus U-turn on 1 -> prohibits 3 & same-road U-turn
                new TurnRestrictionCompiler.OsmRestriction(
                        "only_straight_on",
                        new TurnRestrictionCompiler.EdgeLeg(1, true),
                        List.of(),
                        List.of(
                                new TurnRestrictionCompiler.EdgeLeg(2, true),
                                new TurnRestrictionCompiler.EdgeLeg(3, true),
                                new TurnRestrictionCompiler.EdgeLeg(1, false)
                        ),
                        new TurnRestrictionCompiler.EdgeLeg(2, true),
                        null, null, false
                ),
                // Multi-via timed restriction (kind 1 -> kind 2 -> kind 3, class 2, calendar 42, tz 1)
                new TurnRestrictionCompiler.OsmRestriction(
                        "no_left_turn",
                        new TurnRestrictionCompiler.EdgeLeg(4, false),
                        List.of(new TurnRestrictionCompiler.EdgeLeg(5, true)),
                        List.of(new TurnRestrictionCompiler.EdgeLeg(6, true)),
                        null,
                        42, 1, false
                ),
                // Inverted conditional gate (class 14: allowed only when calendar 7 active)
                new TurnRestrictionCompiler.OsmRestriction(
                        "no_entry",
                        new TurnRestrictionCompiler.EdgeLeg(7, true),
                        List.of(),
                        List.of(new TurnRestrictionCompiler.EdgeLeg(8, true)),
                        null,
                        7, 0, true
                )
        );

        Map<Integer, List<TurnRestrictionCompiler.TailEntry>> compiled = TurnRestrictionCompiler.compile(restrictions);
        List<TurnRestrictionCompiler.TailEntry> e1 = compiled.get(1);
        assertEquals(3, e1.size());
        // Edge 1: First=true KIND_FROM entries sort BEFORE First=false KIND_TO entry
        assertTrue(e1.get(0).firstOwnerToTarget());
        assertEquals(TurnRestrictionCompiler.KIND_FROM, e1.get(0).kind());
        assertTrue(e1.get(1).firstOwnerToTarget());
        assertEquals(TurnRestrictionCompiler.KIND_FROM, e1.get(1).kind());
        assertFalse(e1.get(2).firstOwnerToTarget());
        assertEquals(TurnRestrictionCompiler.KIND_TO, e1.get(2).kind());
        assertEquals(TurnRestrictionCompiler.CLASS_NO_U_TURN, e1.get(2).turnClass());

        assertEquals(TurnRestrictionCompiler.KIND_VIA, compiled.get(5).get(0).kind());
        assertEquals(TurnRestrictionCompiler.CLASS_TIMED_FORBID, compiled.get(4).get(0).turnClass());
        assertEquals(TurnRestrictionCompiler.CLASS_TIMED_ALLOW, compiled.get(7).get(0).turnClass());
    }

    @Test
    void testBaseAndNonbaseShardsShortcutsAndWeightsParseWithKaitai() {
        LmoreTables tables = LmoreTablesBuilder.buildDefaultTables();
        CanonicalHuffmanTable t3 = CanonicalHuffmanTable.fromKaitai(tables.tables().get(3));
        CanonicalHuffmanTable t4 = CanonicalHuffmanTable.fromKaitai(tables.tables().get(4));

        // 1. Base family-0 shard with long road (> 9,999 m) + turn restriction tail
        RoutingSemantics.RoadAttributes highway = RoutingSemantics.classifyRoad(Map.of("highway", "primary", "maxspeed", "55 mph"));
        List<TurnRestrictionCompiler.TailEntry> tailEntries = List.of(
                new TurnRestrictionCompiler.TailEntry(0, TurnRestrictionCompiler.KIND_FROM,
                        TurnRestrictionCompiler.CLASS_NO_U_TURN, true, 1, null, null)
        );
        byte[] body0 = RoadBodyCodec.encodeUncompressedBody(
                10, 42, 1, null,
                highway.toTuple4Bytes(true, 0),
                0, t3, 12_500, 0, 0, 128L, tailEntries);

        ShortcutsAndShardBuilder.ShardNodeSpec baseNode0 = new ShortcutsAndShardBuilder.ShardNodeSpec(
                false, false, false, true, false,
                1, 1, 0, 0, 0, 0, 0, 0,
                50L, 0L, null,
                List.of(body0), List.of(0x40),
                List.of()
        );
        ShortcutsAndShardBuilder.ShardNodeSpec baseNode1 = new ShortcutsAndShardBuilder.ShardNodeSpec(
                false, false, false, false, false,
                0, 1, 0, 0, 0, 0, 0, 0,
                0L, 0L, null,
                List.of(), List.of(),
                List.of(new ShortcutsAndShardBuilder.IncidentRefSpec(false, false, 0, 0, 0, null, false))
        );

        byte[] baseShardBytes = ShortcutsAndShardBuilder.encodeShard(false, 0L, 0L, 0L, 1, List.of(baseNode0, baseNode1));
        LmoreDataShard parsedBase = new LmoreDataShard(new ByteBufferKaitaiStream(baseShardBytes), false);
        parsedBase._read();
        assertEquals(2, parsedBase.count());
        assertEquals(1, parsedBase.cutoffFlag());
        assertEquals(1, parsedBase.subrecords().get(0).node().ownedBodies().size());
        assertEquals(50, parsedBase.subrecords().get(0).node().budgetBytes().level0Forward().value());

        // 2. Non-base family-1 shard + shortcuts.binary + shortcuts_index.binary + weights
        long[][] budgetPairs = {new long[]{80L, 85L}};
        byte[] shortcutStreamBytes = ShortcutsAndShardBuilder.encodeShortcutsStreamFile(
                List.of(new long[]{1L, 2L}), null);
        LmoreShortcutsStream parsedStream = new LmoreShortcutsStream(new ByteBufferKaitaiStream(shortcutStreamBytes));
        parsedStream._read();
        assertEquals(2, parsedStream.stepCount().value());
        assertEquals(List.of(1, 2), parsedStream.steps());

        byte[] scBody = RoadBodyCodec.encodeCompressedShortcutBody(
                12, 44, 1, null, new byte[]{0x04, 0x01}, 0, t4,
                0L, 15_000, 540, new byte[]{0x10, 0x20}, 0, 64L, List.of());
        ShortcutsAndShardBuilder.ShardNodeSpec nbNode0 = new ShortcutsAndShardBuilder.ShardNodeSpec(
                true, true, false, false, false,
                0, 0, 1, 0, 1, 0, 123456L, 654321L,
                50L, -5L, budgetPairs,
                List.of(scBody), List.of(0x80), List.of());
        byte[] nbShardBytes = ShortcutsAndShardBuilder.encodeShard(true, 1024L, 0L, 1L, 1, List.of(nbNode0));
        LmoreDataShard parsedNb = new LmoreDataShard(new ByteBufferKaitaiStream(nbShardBytes), true);
        parsedNb._read();
        assertEquals(1024L, parsedNb.preamble().shortcutBaseOffset());
        assertEquals(45, parsedNb.subrecords().get(0).node().budgetBytes().level0Backward());

        // ShortcutsIndex with depth-15 quadtree section & compressed row table
        long q15 = QuadtreeCode.encode(35.78943, -78.78110, 15).lowUnsigned();
        byte[] idxBytes = ShortcutsAndShardBuilder.encodeShortcutsIndex(List.of(
                new ShortcutsAndShardBuilder.IndexSectionInput(
                        q15,
                        List.of((1 << 28) | (1 << 27) | (1 << 16)),
                        List.of(100L),
                        List.<int[]>of(new int[]{0})
                )
        ));
        LmoreShortcutsIndex parsedIdx = new LmoreShortcutsIndex(new ByteBufferKaitaiStream(idxBytes));
        parsedIdx._read();
        assertEquals(1, parsedIdx.sectionCount());
        assertEquals(1, parsedIdx.sections().get(0).body().rowTableData().rows().size());
        assertEquals(0, parsedIdx.sections().get(0).body().rowTableData().rows().get(0).directedKeyIndices().get(0));

        // Weights clamped into safe in-cache unsigned [1..32767]
        byte[] ecoWeights = ShortcutsAndShardBuilder.encodeWeightFile(
                List.of(new ShortcutsAndShardBuilder.WeightInputs(15_000, 1200.0, 0.5)), false);
        byte[] accWeights = ShortcutsAndShardBuilder.encodeWeightFile(
                List.of(new ShortcutsAndShardBuilder.WeightInputs(15_000, 1200.0, 0.5)), true);
        ShortcutWeight parsedEco = new ShortcutWeight(new ByteBufferKaitaiStream(ecoWeights));
        parsedEco._read();
        assertEquals(8850, parsedEco.entries().get(0));
        assertEquals(32768, ByteBuffer.wrap(accWeights).order(ByteOrder.LITTLE_ENDIAN).getShort() & 0xffff);
    }
}
