package org.opensyncmaps.compiler.osm;

import crosby.binary.osmosis.OsmosisReader;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.Cleaner;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.locationtech.jts.algorithm.locate.IndexedPointInAreaLocator;
import org.locationtech.jts.algorithm.locate.PointOnGeometryLocator;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Location;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.geom.util.GeometryFixer;
import org.locationtech.jts.index.strtree.STRtree;
import org.locationtech.jts.operation.linemerge.LineMerger;
import org.locationtech.jts.operation.overlayng.OverlayNG;
import org.locationtech.jts.precision.GeometryPrecisionReducer;
import org.opensyncmaps.compiler.routing.RoutingSemantics;
import org.openstreetmap.osmosis.core.container.v0_6.EntityContainer;
import org.openstreetmap.osmosis.core.domain.v0_6.Entity;
import org.openstreetmap.osmosis.core.domain.v0_6.EntityType;
import org.openstreetmap.osmosis.core.domain.v0_6.Node;
import org.openstreetmap.osmosis.core.domain.v0_6.Relation;
import org.openstreetmap.osmosis.core.domain.v0_6.RelationMember;
import org.openstreetmap.osmosis.core.domain.v0_6.Tag;
import org.openstreetmap.osmosis.core.domain.v0_6.Way;
import org.openstreetmap.osmosis.core.domain.v0_6.WayNode;
import org.openstreetmap.osmosis.core.task.v0_6.Sink;

/**
 * Streaming OSM PBF / XML reader producing minimap cartography features, topological routing
 * segments, turn restrictions, and tagged POIs/places backed by a {@link NodeCoordStore}.
 */
public final class OsmInputReader {
    public static final Map<String, Integer> MINIMAP_ROAD_STYLES = Map.ofEntries(
            Map.entry("motorway", 0),
            Map.entry("trunk", 1),
            Map.entry("primary", 3),
            Map.entry("secondary", 4),
            Map.entry("tertiary", 6),
            Map.entry("unclassified", 6),
            Map.entry("residential", 6),
            Map.entry("living_street", 6),
            Map.entry("service", 8),
            Map.entry("motorway_link", 2),
            Map.entry("trunk_link", 2),
            Map.entry("primary_link", 5),
            Map.entry("secondary_link", 5),
            Map.entry("tertiary_link", 5));

    public static final Map<String, Integer> PLACE_STYLES = Map.of(
            "city", 68,
            "town", 69,
            "suburb", 71,
            "village", 73);

    private static final Map<String, Integer> PLACE_FALLBACK_RANKS = Map.of(
            "city", 0,
            "town", 1,
            "village", 2,
            "suburb", 3,
            "hamlet", 4);

    private static final int PLACE_FALLBACK_MAX_DIST_E5 = 15_000;

    private record PlaceNode(int latE5, int lonE5, String name, int rank) {}

    private static final PrecisionModel E5_PM = new PrecisionModel(1.0);
    private static final GeometryPrecisionReducer E5_REDUCER = new GeometryPrecisionReducer(E5_PM);

    public record FixedPoint(int latE5, int lonE5) {}

    public record MinimapFeature(
            String source,
            char kind,
            int style,
            Geometry geometry,
            String name,
            String highway,
            String nameSource,
            String service) {}

    public record OsmPoiNode(
            long osmId,
            int latE5,
            int lonE5,
            String name,
            Map<String, String> tags) {}

    public record OsmAddressPoint(
            long osmId,
            int latE5,
            int lonE5,
            int houseNumber,
            String street,
            String city,
            String state,
            String postcode,
            String country) {}

    public record OsmRoadSegment(
            long osmWayId,
            int segmentIndex,
            long startNodeId,
            long endNodeId,
            List<FixedPoint> points,
            int lengthMetres,
            String highway,
            String name,
            String ref,
            boolean oneWayForward,
            boolean oneWayBackward,
            boolean roundabout,
            int maxSpeedKph,
            RoutingSemantics.RoadAttributes routingAttributes,
            String city,
            String state,
            String county,
            String country,
            String postcode,
            List<String> houseNumbers) {}

    public record RawTurnRestriction(
            long relationId,
            String restrictionTag,
            long fromWayId,
            long viaNodeId,
            long viaWayId,
            long toWayId) {}

    public static final class OsmDataset implements AutoCloseable {
        private static final Cleaner SPILL_CLEANER = Cleaner.create();

        public final List<MinimapFeature> minimapFeatures;
        public final List<OsmRoadSegment> roadSegments;
        public final List<RawTurnRestriction> turnRestrictions;
        public final List<OsmPoiNode> pois;
        public final List<OsmAddressPoint> addressPoints;
        public final List<RoutingSemantics.SemanticDiagnostic> semanticDiagnostics = new ArrayList<>();
        public int minLatE5 = Integer.MAX_VALUE;
        public int maxLatE5 = Integer.MIN_VALUE;
        public int minLonE5 = Integer.MAX_VALUE;
        public int maxLonE5 = Integer.MIN_VALUE;
        public long nodesScanned;
        public long waysScanned;
        private STRtree cityBoundaryIndex;
        private STRtree placeIndex;

        private final RocksDbOsmSpillStore spillStore;
        private final Cleaner.Cleanable cleanable;

        public OsmDataset() {
            this.minimapFeatures = new ArrayList<>();
            this.roadSegments = new ArrayList<>();
            this.turnRestrictions = new ArrayList<>();
            this.pois = new ArrayList<>();
            this.addressPoints = new ArrayList<>();
            this.spillStore = null;
            this.cleanable = null;
        }

        OsmDataset(RocksDbOsmSpillStore spillStore) {
            this.spillStore = spillStore;
            this.minimapFeatures = spillStore.asMinimapFeatureList();
            this.roadSegments = spillStore.asRoadSegmentList();
            this.turnRestrictions = spillStore.asTurnRestrictionList();
            this.pois = spillStore.asPoiList();
            List<OsmAddressPoint> rawAddr = spillStore.asAddressPointList();
            this.addressPoints = new AbstractList<>() {
                @Override
                public OsmAddressPoint get(int index) {
                    OsmAddressPoint ap = rawAddr.get(index);
                    if (ap.city().isEmpty()) {
                        String resolved = lookupCity(ap.latE5(), ap.lonE5());
                        if (!resolved.isEmpty()) {
                            return new OsmAddressPoint(
                                    ap.osmId(), ap.latE5(), ap.lonE5(), ap.houseNumber(),
                                    ap.street(), resolved, ap.state(), ap.postcode(), ap.country());
                        }
                    }
                    return ap;
                }

                @Override
                public boolean add(OsmAddressPoint ap) {
                    return rawAddr.add(ap);
                }

                @Override
                public int size() {
                    return rawAddr.size();
                }
            };
            this.cleanable = SPILL_CLEANER.register(this, spillStore::close);
        }

        void expandBounds(int latE5, int lonE5) {
            if (latE5 < minLatE5) minLatE5 = latE5;
            if (latE5 > maxLatE5) maxLatE5 = latE5;
            if (lonE5 < minLonE5) minLonE5 = lonE5;
            if (lonE5 > maxLonE5) maxLonE5 = lonE5;
        }

        /** Resolves the municipal/CDP or nearest place city name containing {@code (latE5, lonE5)}, or {@code ""}. */
        public String lookupCity(int latE5, int lonE5) {
            return lookupCityName(cityBoundaryIndex, placeIndex, latE5, lonE5);
        }

        /** Releases in-heap minimap feature caches once minimap compilation completes. */
        public void releaseMinimapFeatures() {
            if (spillStore != null) {
                spillStore.clearMinimapCache();
            } else {
                minimapFeatures.clear();
            }
        }

        /** Releases in-heap road segment caches once Lmore compilation completes. */
        public void releaseRoadSegments() {
            if (spillStore != null) {
                spillStore.clearRoadSegmentsCache();
            } else {
                roadSegments.clear();
            }
        }

        /** Releases in-heap POI caches once POI synthesis completes. */
        public void releasePois() {
            if (spillStore != null) {
                spillStore.clearPoisCache();
            } else {
                pois.clear();
            }
        }

        @Override
        public void close() {
            cityBoundaryIndex = null;
            placeIndex = null;
            if (cleanable != null) {
                cleanable.clean();
            }
        }
    }

    public static final class Options {
        public PreparedGeometry clipRegion;
        public String nameTag = "name";
        public String defaultCountry = "USA";
        public String defaultState = "NC";
        public String defaultCounty = "Wake";
        public boolean collectMinimapFeatures = true;
        public boolean collectPois = true;
        public boolean collectAddressPoints = true;
        public RoutingSemantics.Policy routingPolicy = RoutingSemantics.Policy.ncPassengerCarDefault();
        public boolean spillToDisk = false;
        public Path spillDir = null;
    }

    private record RelRecord(long id, Map<String, String> tags, List<RelMember> members) {}
    record RelMember(char type, long ref, String role) {}

    private record RawRoutableWay(
            long id,
            long[] nodeIds,
            Map<String, String> tags) {}

    private interface EntityConsumer {
        void onNode(long id, double lat, double lon, Map<String, String> tags);
        void onWay(long id, long[] nodeIds, Map<String, String> tags);
        void onRelation(long id, List<RelMember> members, Map<String, String> tags);
    }

    public static Integer areaStyle(Map<String, String> tags) {
        String natural = tags.get("natural");
        String waterway = tags.get("waterway");
        String landuse = tags.get("landuse");
        String leisure = tags.get("leisure");
        if ("water".equals(natural) || "riverbank".equals(waterway)
                || "water".equals(waterway) || "reservoir".equals(landuse)) {
            return 93;
        }
        if ("forest".equals(landuse) || "wood".equals(natural) || "grass".equals(landuse)
                || "meadow".equals(landuse) || "park".equals(leisure)
                || "garden".equals(leisure) || "golf_course".equals(leisure)) {
            return 103;
        }
        if (tags.containsKey("building") && !"no".equals(tags.get("building"))) {
            return 177;
        }
        return null;
    }

    /**
     * Reads a {@code .osm.pbf} or {@code .osm} XML file using the supplied {@link NodeCoordStore}.
     */
    public OsmDataset read(Path inputPath, NodeCoordStore nodeStore, Options opts) throws IOException {
        if (opts == null) {
            opts = new Options();
        }
        boolean useSpill = opts.spillToDisk || opts.spillDir != null || (nodeStore instanceof RocksDbNodeStore);
        RocksDbOsmSpillStore spillStore = null;
        OsmDataset dataset;
        if (useSpill) {
            spillStore = opts.spillDir != null
                    ? RocksDbOsmSpillStore.openAt(opts.spillDir, false)
                    : RocksDbOsmSpillStore.openTemp("osm-spill-");
            dataset = new OsmDataset(spillStore);
        } else {
            dataset = new OsmDataset();
        }

        try {
            List<RelRecord> relations = new ArrayList<>();
            List<RelRecord> addressRelations = new ArrayList<>();
            List<RelRecord> poiRelations = new ArrayList<>();
            List<RelRecord> adminBoundaryRelations = new ArrayList<>();
            List<PlaceNode> placeNodes = new ArrayList<>();
            LongHashSet relationWayIds = new LongHashSet();
            LongHashSet restrictionViaNodes = new LongHashSet();
            LongDegreeTracker routableNodeDegree = new LongDegreeTracker();
            List<RawRoutableWay> routableWays = useSpill ? null : new ArrayList<>();
            Map<Long, List<FixedPoint>> relationWayPolylines = useSpill ? null : new HashMap<>();
            Set<Long> usedMinimapAreaWays = new HashSet<>();
            LongRouteRefMap wayRouteRefs = new LongRouteRefMap();

            PreparedGeometry preparedClip = opts.clipRegion;

            // Pass 1: store all node coords, collect POIs/places/addresses, relations and routable way degrees.
            final Options finalOpts = opts;
            FastPbfReader.Pass1Sink pass1Sink = new FastPbfReader.Pass1Sink() {
                @Override
                public void onNode(long id, int latE5, int lonE5, Map<String, String> tags) {
                    dataset.nodesScanned++;
                    nodeStore.put(id, latE5, lonE5);
                    if (tags.isEmpty()) {
                        return;
                    }
                    String place = tags.get("place");
                    if (place != null) {
                        String placeLabel = selectName(tags, finalOpts.nameTag);
                        if (!placeLabel.isEmpty()) {
                            Integer placeRank = PLACE_FALLBACK_RANKS.get(place);
                            if (placeRank != null) {
                                placeNodes.add(new PlaceNode(latE5, lonE5, placeLabel.trim(), placeRank));
                            }
                            if (finalOpts.collectMinimapFeatures) {
                                Integer style = PLACE_STYLES.get(place);
                                if (style != null) {
                                    Point pt = GeoJsonRegion.GEOMETRY_FACTORY.createPoint(new Coordinate(latE5, lonE5));
                                    if (preparedClip == null || preparedClip.intersects(pt)) {
                                        dataset.minimapFeatures.add(new MinimapFeature(
                                                "node/" + id, 'P', style, pt, placeLabel, "",
                                                selectedNameKey(tags, finalOpts.nameTag), ""));
                                    }
                                }
                            }
                        }
                    }
                    if (finalOpts.collectPois && isOsmPoi(tags)) {
                        Point pt = GeoJsonRegion.GEOMETRY_FACTORY.createPoint(new Coordinate(latE5, lonE5));
                        if (preparedClip == null || preparedClip.intersects(pt)) {
                            String poiName = tags.getOrDefault("name", "");
                            if (!poiName.isEmpty()) {
                                dataset.pois.add(new OsmPoiNode(id, latE5, lonE5, poiName, tags));
                            }
                        }
                    }
                    if (finalOpts.collectAddressPoints) {
                        maybeAddAddressPoint(dataset, preparedClip, id, latE5, lonE5, tags, finalOpts);
                    }
                }

                @Override
                public void onRelation(long id, List<RelMember> members, Map<String, String> tags) {
                    String type = tags.get("type");
                    if ("route".equals(type) && "road".equals(tags.get("route"))) {
                        String relRef = normalizeRouteRelationRef(tags.get("network"), tags.get("ref"));
                        if (!relRef.isEmpty()) {
                            for (RelMember m : members) {
                                if (m.type() == 'w') {
                                    wayRouteRefs.addRef(m.ref(), relRef);
                                }
                            }
                        }
                    } else if (("multipolygon".equals(type) && areaStyle(tags) != null)
                            || ("waterway".equals(type) && "river".equals(tags.get("waterway")))
                            || (finalOpts.collectAddressPoints
                                && "multipolygon".equals(type)
                                && tags.containsKey("addr:housenumber")
                                && tags.containsKey("addr:street"))
                            || (finalOpts.collectPois
                                && "multipolygon".equals(type)
                                && isOsmPoi(tags)
                                && tags.get("name") != null
                                && !tags.get("name").isBlank())) {
                        boolean isMinimapRel = ("multipolygon".equals(type) && areaStyle(tags) != null)
                                || ("waterway".equals(type) && "river".equals(tags.get("waterway")));
                        if (isMinimapRel) {
                            relations.add(new RelRecord(id, tags, members));
                        }
                        if (finalOpts.collectAddressPoints
                                && "multipolygon".equals(type)
                                && tags.containsKey("addr:housenumber")
                                && tags.containsKey("addr:street")) {
                            addressRelations.add(new RelRecord(id, tags, members));
                        }
                        if (finalOpts.collectPois
                                && "multipolygon".equals(type)
                                && isOsmPoi(tags)
                                && tags.get("name") != null
                                && !tags.get("name").isBlank()) {
                            poiRelations.add(new RelRecord(id, tags, members));
                        }
                        for (RelMember m : members) {
                            if (m.type() == 'w') {
                                relationWayIds.add(m.ref());
                            }
                        }
                    } else if (("boundary".equals(type) || "multipolygon".equals(type))
                            && (("administrative".equals(tags.get("boundary")) && "8".equals(tags.get("admin_level")))
                                || "census".equals(tags.get("boundary")))
                            && tags.get("name") != null
                            && !tags.get("name").isBlank()) {
                        adminBoundaryRelations.add(new RelRecord(id, tags, members));
                        for (RelMember m : members) {
                            if (m.type() == 'w') {
                                relationWayIds.add(m.ref());
                            }
                        }
                    } else if (type != null && (type.equals("restriction") || type.startsWith("restriction:"))) {
                        String rTag = extractRestrictionTag(tags);
                        if (rTag == null || rTag.isEmpty()) {
                            return;
                        }
                        long fromWay = -1, toWay = -1, viaNode = -1, viaWay = -1;
                        for (RelMember m : members) {
                            if ("from".equals(m.role()) && m.type() == 'w' && fromWay < 0) fromWay = m.ref();
                            else if ("to".equals(m.role()) && m.type() == 'w' && toWay < 0) toWay = m.ref();
                            else if ("via".equals(m.role()) && m.type() == 'n' && viaNode < 0) viaNode = m.ref();
                            else if ("via".equals(m.role()) && m.type() == 'w' && viaWay < 0) viaWay = m.ref();
                        }
                        if (fromWay >= 0 && toWay >= 0 && (viaNode >= 0 || viaWay >= 0)) {
                            dataset.turnRestrictions.add(
                                    new RawTurnRestriction(id, rTag, fromWay, viaNode, viaWay, toWay));
                            if (viaNode >= 0) {
                                restrictionViaNodes.add(viaNode);
                            }
                        }
                    }
                }
            };

            long tPass1 = System.nanoTime();
            boolean isPbf = inputPath.getFileName().toString().toLowerCase().endsWith(".pbf");
            List<FastPbfReader.WayBlockRef> pbfWayBlocks = null;
            if (isPbf) {
                pbfWayBlocks = FastPbfReader.readNodesAndRelations(inputPath, pass1Sink);
            } else {
                streamFile(inputPath, new EntityConsumer() {
                    @Override
                    public void onNode(long id, double lat, double lon, Map<String, String> tags) {
                        int latE5 = (int) Math.round(lat * 100_000.0);
                        int lonE5 = (int) Math.round(lon * 100_000.0);
                        pass1Sink.onNode(id, latE5, lonE5, tags);
                    }

                    @Override
                    public void onWay(long id, long[] nodeIds, Map<String, String> tags) {
                        // Handled in Pass 2 after node coords + relations are complete.
                    }

                    @Override
                    public void onRelation(long id, List<RelMember> members, Map<String, String> tags) {
                        pass1Sink.onRelation(id, members, tags);
                    }
                });
            }
            nodeStore.flush();
            System.out.printf("  [osm-read] pass1=%.2fs%n", (System.nanoTime() - tPass1) / 1e9);

            final RocksDbOsmSpillStore finalSpill = spillStore;
            // Pass 2: resolve ways against NodeCoordStore (batched 512 kept ways at a time).
            long tPass2 = System.nanoTime();
            record KeptWay(
                    long id,
                    long[] nodeIds,
                    Map<String, String> tags,
                    String hw,
                    Integer aStyle,
                    boolean inRel,
                    boolean minimapRoad,
                    boolean routingRoad,
                    boolean minimapRail,
                    boolean wayAddr,
                    boolean wayPoi) {}
            List<KeptWay> keptBatch = new ArrayList<>(512);
            Runnable flushPass2Batch = () -> {
                if (keptBatch.isEmpty()) {
                    return;
                }
                int totalNodes = 0;
                for (KeptWay kw : keptBatch) {
                    totalNodes += kw.nodeIds().length;
                }
                if (totalNodes > 0) {
                    long[] allIds = new long[totalNodes];
                    int p = 0;
                    for (KeptWay kw : keptBatch) {
                        long[] nids = kw.nodeIds();
                        System.arraycopy(nids, 0, allIds, p, nids.length);
                        p += nids.length;
                    }
                    nodeStore.getPackedBatch(allIds);
                }
                for (KeptWay kw : keptBatch) {
                    long id = kw.id();
                    long[] nodeIds = kw.nodeIds();
                    Map<String, String> tags = kw.tags();
                    String hw = kw.hw();
                    Integer aStyle = kw.aStyle();
                    boolean inRel = kw.inRel();
                    boolean minimapRoad = kw.minimapRoad();
                    boolean routingRoad = kw.routingRoad();
                    boolean minimapRail = kw.minimapRail();
                    boolean wayAddr = kw.wayAddr();
                    boolean wayPoi = kw.wayPoi();

                    List<FixedPoint> pts = new ArrayList<>(nodeIds.length);
                    List<Long> keptIds = new ArrayList<>(nodeIds.length);
                    long[] packedCoords = nodeStore.getPackedBatch(nodeIds);
                    boolean missingNode = false;
                    for (int i = 0; i < nodeIds.length; i++) {
                        long nid = nodeIds[i];
                        long packed = packedCoords[i];
                        if (packed == NodeCoordStore.MISSING) {
                            missingNode = true;
                            break;
                        }
                        FixedPoint fp = new FixedPoint(
                                NodeCoordStore.unpackLatE5(packed),
                                NodeCoordStore.unpackLonE5(packed));
                        if (pts.isEmpty() || !pts.get(pts.size() - 1).equals(fp)) {
                            pts.add(fp);
                            keptIds.add(nid);
                        }
                    }
                    if (missingNode || pts.size() < 2) {
                        continue;
                    }
                    if (wayAddr || wayPoi) {
                        FixedPoint centroid = polygonOrLineCentroid(pts);
                        if (wayAddr) {
                            maybeAddAddressPoint(dataset, preparedClip, id, centroid.latE5(), centroid.lonE5(), tags, finalOpts);
                        }
                        if (wayPoi) {
                            Point pt = GeoJsonRegion.GEOMETRY_FACTORY.createPoint(
                                    new Coordinate(centroid.latE5(), centroid.lonE5()));
                            if (preparedClip == null || preparedClip.intersects(pt)) {
                                String poiName = collapseSpaces(tags.getOrDefault("name", ""));
                                if (!poiName.isEmpty()) {
                                    dataset.pois.add(new OsmPoiNode(
                                            id, centroid.latE5(), centroid.lonE5(), poiName, tags));
                                }
                            }
                        }
                    }
                    if (inRel) {
                        if (finalSpill != null) {
                            finalSpill.putRelationWayPolyline(id, pts);
                        } else {
                            relationWayPolylines.put(id, pts);
                        }
                    }
                    if (minimapRoad || minimapRail || aStyle != null) {
                        String source = "way/" + id;
                        if (minimapRoad) {
                            LineString line = toLineString(pts);
                            addMinimapGeometry(dataset, preparedClip, source, 'R',
                                    MINIMAP_ROAD_STYLES.get(hw), line, tags, hw, finalOpts.nameTag);
                        } else if (minimapRail) {
                            addMinimapGeometry(dataset, preparedClip, source, 'L', 40,
                                    toLineString(pts), tags, "", finalOpts.nameTag);
                        }
                        if (aStyle != null && pts.size() >= 4 && pts.get(0).equals(pts.get(pts.size() - 1))) {
                            Polygon poly = toPolygon(pts);
                            addMinimapGeometry(dataset, preparedClip, source, 'A', aStyle,
                                    poly, tags, "", finalOpts.nameTag);
                        }
                    }
                    if (routingRoad) {
                        if (preparedClip != null && !preparedClip.intersects(toLineString(pts))) {
                            continue;
                        }
                        if (!RoutingSemantics.auditWaySemantics(id, tags, finalOpts.routingPolicy, dataset.semanticDiagnostics)) {
                            continue;
                        }
                        long[] filteredIds = new long[keptIds.size()];
                        for (int i = 0; i < keptIds.size(); i++) {
                            long nid = keptIds.get(i);
                            filteredIds[i] = nid;
                            routableNodeDegree.increment(nid);
                        }
                        if (finalSpill != null) {
                            finalSpill.putRoutableWay(id, filteredIds, pts, tags);
                        } else {
                            routableWays.add(new RawRoutableWay(id, filteredIds, tags));
                        }
                    }
                }
                keptBatch.clear();
            };

            FastPbfReader.WaySink pass2WaySink = (id, nodeIds, tags) -> {
                dataset.waysScanned++;
                if (nodeIds.length < 2) {
                    return;
                }
                String hw = tags.getOrDefault("highway", "");
                String rail = tags.get("railway");
                Integer aStyle = finalOpts.collectMinimapFeatures ? areaStyle(tags) : null;
                boolean inRel = relationWayIds.contains(id);
                boolean minimapRoad = finalOpts.collectMinimapFeatures
                        && MINIMAP_ROAD_STYLES.containsKey(hw)
                        && !"yes".equals(tags.get("area"));
                boolean routingRoad = isRoutableHighway(hw, tags, finalOpts.routingPolicy);
                boolean minimapRail = finalOpts.collectMinimapFeatures
                        && ("rail".equals(rail) || "light_rail".equals(rail));
                boolean wayAddr = finalOpts.collectAddressPoints
                        && tags.containsKey("addr:housenumber") && tags.containsKey("addr:street");
                boolean wayPoi = finalOpts.collectPois
                        && isOsmPoi(tags) && tags.get("name") != null && !tags.get("name").isBlank();
                if (!inRel && !minimapRoad && !routingRoad && !minimapRail && aStyle == null && !wayAddr && !wayPoi) {
                    return;
                }
                keptBatch.add(new KeptWay(id, nodeIds, tags, hw, aStyle, inRel,
                        minimapRoad, routingRoad, minimapRail, wayAddr, wayPoi));
                if (keptBatch.size() >= 512) {
                    flushPass2Batch.run();
                }
            };
            if (isPbf) {
                FastPbfReader.readWayBlocks(inputPath, pbfWayBlocks, pass2WaySink);
            } else {
                streamWaysOnly(inputPath, pass2WaySink::onWay);
            }
            flushPass2Batch.run();
            System.out.printf("  [osm-read] pass2=%.2fs%n", (System.nanoTime() - tPass2) / 1e9);
            long tRels = System.nanoTime();

            LongFunction<List<FixedPoint>> polylineLookup =
                    spillStore != null ? spillStore::getRelationWayPolyline : relationWayPolylines::get;
            if (finalOpts.collectMinimapFeatures) {
                finishMinimapRelations(dataset, preparedClip, relations, polylineLookup,
                        usedMinimapAreaWays, finalOpts.nameTag);
                if (!usedMinimapAreaWays.isEmpty()) {
                    if (spillStore != null) {
                        spillStore.removeMinimapAreaWays(usedMinimapAreaWays);
                    } else {
                        dataset.minimapFeatures.removeIf(
                                f -> f.kind() == 'A' && f.source().startsWith("way/")
                                        && usedMinimapAreaWays.contains(Long.parseLong(f.source().substring(4))));
                    }
                }
            }
            STRtree cityBoundaryIndex = buildAdminCityIndex(adminBoundaryRelations, polylineLookup);
            STRtree placeIndex = buildPlaceIndex(placeNodes);
            dataset.cityBoundaryIndex = cityBoundaryIndex;
            dataset.placeIndex = placeIndex;
            placeNodes.clear();
            if (!poiRelations.isEmpty()) {
                for (RelRecord rel : poiRelations) {
                    Geometry geom = assembleMultipolygon(rel, polylineLookup);
                    if (geom == null || geom.isEmpty()) continue;
                    Point centroid = geom.getCentroid();
                    if (centroid == null || centroid.isEmpty()) continue;
                    if (preparedClip != null && !preparedClip.intersects(centroid)) continue;
                    String poiName = collapseSpaces(rel.tags().getOrDefault("name", ""));
                    if (!poiName.isEmpty()) {
                        int cLat = (int) Math.round(centroid.getX());
                        int cLon = (int) Math.round(centroid.getY());
                        dataset.pois.add(new OsmPoiNode(rel.id(), cLat, cLon, poiName, rel.tags()));
                    }
                }
                poiRelations.clear();
            }
            if (!addressRelations.isEmpty()) {
                for (RelRecord rel : addressRelations) {
                    Geometry geom = assembleMultipolygon(rel, polylineLookup);
                    if (geom == null || geom.isEmpty()) continue;
                    Point centroid = geom.getCentroid();
                    if (centroid == null || centroid.isEmpty()) continue;
                    int cLat = (int) Math.round(centroid.getX());
                    int cLon = (int) Math.round(centroid.getY());
                    maybeAddAddressPoint(dataset, preparedClip, rel.id(), cLat, cLon, rel.tags(), finalOpts);
                }
                addressRelations.clear();
            }
            if (spillStore == null && (cityBoundaryIndex != null || placeIndex != null)) {
                for (int i = 0; i < dataset.addressPoints.size(); i++) {
                    OsmAddressPoint ap = dataset.addressPoints.get(i);
                    if (ap.city().isEmpty()) {
                        String resolved = lookupCityName(cityBoundaryIndex, placeIndex, ap.latE5(), ap.lonE5());
                        if (!resolved.isEmpty()) {
                            dataset.addressPoints.set(i, new OsmAddressPoint(
                                    ap.osmId(), ap.latE5(), ap.lonE5(), ap.houseNumber(),
                                    ap.street(), resolved, ap.state(), ap.postcode(), ap.country()));
                        }
                    }
                }
            }
            adminBoundaryRelations.clear();
            relations.clear();
            relationWayIds.clear();
            usedMinimapAreaWays.clear();
            if (relationWayPolylines != null) {
                relationWayPolylines.clear();
            }
            System.out.printf("  [osm-read] rels=%.2fs%n", (System.nanoTime() - tRels) / 1e9);
            long tWays = System.nanoTime();

            if (spillStore != null) {
                try (var cursor = spillStore.iterateRoutableWays()) {
                    while (cursor.hasNext()) {
                        RocksDbOsmSpillStore.RoutableWayRecord w = cursor.next();
                        appendRoadSegmentsForWay(
                                dataset, nodeStore, w.id(), w.nodeIds(), w.points(), w.tags(),
                                routableNodeDegree, restrictionViaNodes, wayRouteRefs,
                                cityBoundaryIndex, placeIndex, finalOpts);
                    }
                }
                routableNodeDegree.clear();
                restrictionViaNodes.clear();
                wayRouteRefs.clear();
                spillStore.clearIntermediateCollections();
                spillStore.flush();
            } else {
                buildRoadSegments(dataset, nodeStore, routableWays, routableNodeDegree,
                        restrictionViaNodes, wayRouteRefs, cityBoundaryIndex, placeIndex, finalOpts);
                routableWays.clear();
                routableNodeDegree.clear();
                restrictionViaNodes.clear();
                wayRouteRefs.clear();
            }
            System.out.printf("  [osm-read] routable-ways=%.2fs%n", (System.nanoTime() - tWays) / 1e9);
            return dataset;
        } catch (Throwable t) {
            dataset.close();
            throw t;
        }
    }

    private static void buildRoadSegments(
            OsmDataset dataset,
            NodeCoordStore nodeStore,
            List<RawRoutableWay> routableWays,
            LongDegreeTracker nodeDegree,
            LongHashSet restrictionViaNodes,
            LongRouteRefMap wayRouteRefs,
            STRtree cityBoundaryIndex,
            STRtree placeIndex,
            Options opts) {
        for (RawRoutableWay w : routableWays) {
            appendRoadSegmentsForWay(
                    dataset, nodeStore, w.id(), w.nodeIds(), null, w.tags(),
                    nodeDegree, restrictionViaNodes, wayRouteRefs, cityBoundaryIndex, placeIndex, opts);
        }
    }

    private static void appendRoadSegmentsForWay(
            OsmDataset dataset,
            NodeCoordStore nodeStore,
            long wayId,
            long[] nids,
            List<FixedPoint> preResolvedPts,
            Map<String, String> tags,
            LongDegreeTracker nodeDegree,
            LongHashSet restrictionViaNodes,
            LongRouteRefMap wayRouteRefs,
            STRtree cityBoundaryIndex,
            STRtree placeIndex,
            Options opts) {
        // Mark topological split indices: endpoints, degree >= 2 internal nodes,
        // turn-restriction via nodes, and midpoint splits for any closed loop / P-loop.
        List<Integer> splitIdx = new ArrayList<>();
        splitIdx.add(0);
        for (int i = 1; i < nids.length - 1; i++) {
            long nid = nids[i];
            if (nodeDegree.isJunction(nid) || restrictionViaNodes.contains(nid)) {
                splitIdx.add(i);
            }
        }
        splitIdx.add(nids.length - 1);
        for (int k = 0; k + 1 < splitIdx.size(); k++) {
            int s = splitIdx.get(k);
            int e = splitIdx.get(k + 1);
            if (nids[s] == nids[e] && e - s >= 2) {
                splitIdx.add(k + 1, (s + e) / 2);
                k++;
            }
        }

        String hw = tags.getOrDefault("highway", "");
        RoutingSemantics.DirectionPlan dirPlan =
                RoutingSemantics.planDirection(tags, opts.routingPolicy);
        RoutingSemantics.RoadAttributes ra = RoutingSemantics.classifyRoad(tags);
        boolean roundabout = ra.roundabout();
        boolean oneWayFwd = dirPlan.forward();
        boolean oneWayBwd = dirPlan.reverse();
        Integer parsedSpeed = RoutingSemantics.parseMaxSpeedKmh(tags.get("maxspeed"));
        int maxSpeed = parsedSpeed != null ? parsedSpeed : defaultSpeedKph(hw);
        String name = collapseSpaces(selectName(tags, opts.nameTag));
        String ref = tags.getOrDefault("ref", "");
        if (ref.isEmpty()) {
            String relRefs = wayRouteRefs.getJoined(wayId);
            if (relRefs != null && !relRefs.isEmpty()) {
                ref = relRefs;
            }
        }
        if (ref.isEmpty() && hw.endsWith("_link")) {
            ref = resolveLinkRef(tags);
        }
        String city = firstNonEmpty(tags, "addr:city", "is_in:city");
        String state = firstNonEmpty(tags, "addr:state", "is_in:state");
        if (state.isEmpty()) state = opts.defaultState;
        String county = firstNonEmpty(tags, "addr:county", "is_in:county");
        if (county.isEmpty()) county = opts.defaultCounty;
        String country = normalizeCountryCode(firstNonEmpty(tags, "addr:country", "is_in:country_code"));
        if (country.isEmpty()) country = normalizeCountryCode(opts.defaultCountry);
        String postcode = normalizePostcodeList(firstNonEmpty(tags, "addr:postcode", "postal_code"), country);
        String houseNum = tags.getOrDefault("addr:housenumber", "");
        List<String> houseNums = houseNum.isEmpty() ? List.of() : List.of(houseNum);

        long[] nidsPacked = preResolvedPts == null ? nodeStore.getPackedBatch(nids) : null;
        int segOrdinal = 0;
        for (int k = 0; k + 1 < splitIdx.size(); k++) {
            int s = splitIdx.get(k);
            int e = splitIdx.get(k + 1);
            if (e <= s || (e - s == 1 && nids[s] == nids[e])) continue;
            List<FixedPoint> pts = new ArrayList<>(e - s + 1);
            for (int j = s; j <= e; j++) {
                FixedPoint fp;
                if (preResolvedPts != null) {
                    fp = preResolvedPts.get(j);
                } else {
                    long packed = nidsPacked[j];
                    fp = new FixedPoint(
                            NodeCoordStore.unpackLatE5(packed),
                            NodeCoordStore.unpackLonE5(packed));
                }
                dataset.expandBounds(fp.latE5(), fp.lonE5());
                pts.add(fp);
            }
            pts = pruneCollinearRoadPoints(pts, 0.5);
            int lenM = Math.max(1, polylineLengthMetres(pts));
            String segCity = city;
            if (segCity.isEmpty()) {
                FixedPoint mid = pts.get(pts.size() / 2);
                segCity = lookupCityName(cityBoundaryIndex, placeIndex, mid.latE5(), mid.lonE5());
            }
            dataset.roadSegments.add(new OsmRoadSegment(
                    wayId, segOrdinal++, nids[s], nids[e], pts, lenM, hw, name, ref,
                    oneWayFwd, oneWayBwd, roundabout, maxSpeed, ra,
                    segCity, state, county, country, postcode, houseNums));
        }
    }

    private static List<FixedPoint> pruneCollinearRoadPoints(List<FixedPoint> pts, double maxPerpE5) {
        int n = pts.size();
        if (n <= 2) {
            return pts;
        }
        List<FixedPoint> out = new ArrayList<>(n);
        out.add(pts.get(0));
        double maxSq = maxPerpE5 * maxPerpE5;
        for (int i = 1; i < n - 1; i++) {
            FixedPoint a = out.get(out.size() - 1);
            FixedPoint b = pts.get(i);
            FixedPoint c = pts.get(i + 1);
            double dx = c.lonE5() - a.lonE5();
            double dy = c.latE5() - a.latE5();
            double lenSq = dx * dx + dy * dy;
            if (lenSq == 0.0) {
                continue;
            }
            double cross = (b.lonE5() - a.lonE5()) * dy - (b.latE5() - a.latE5()) * dx;
            if ((cross * cross) / lenSq > maxSq) {
                out.add(b);
            }
        }
        out.add(pts.get(n - 1));
        return out;
    }

    private static void maybeAddAddressPoint(
            OsmDataset dataset,
            PreparedGeometry preparedClip,
            long osmId,
            int latE5,
            int lonE5,
            Map<String, String> tags,
            Options opts) {
        String rawNum = tags.get("addr:housenumber");
        String street = tags.get("addr:street");
        if (rawNum == null || street == null || street.isBlank()) {
            return;
        }
        int num = parseHouseNumber(rawNum);
        if (num <= 0) {
            return;
        }
        if (preparedClip != null) {
            Point pt = GeoJsonRegion.GEOMETRY_FACTORY.createPoint(new Coordinate(latE5, lonE5));
            if (!preparedClip.intersects(pt)) {
                return;
            }
        }
        String city = firstNonEmpty(tags, "addr:city", "is_in:city");
        String state = firstNonEmpty(tags, "addr:state", "is_in:state");
        if (state.isEmpty()) state = opts.defaultState;
        String country = normalizeCountryCode(firstNonEmpty(tags, "addr:country", "is_in:country_code"));
        if (country.isEmpty()) country = normalizeCountryCode(opts.defaultCountry);
        String postcode = normalizePostcodeList(firstNonEmpty(tags, "addr:postcode", "postal_code"), country);
        dataset.addressPoints.add(new OsmAddressPoint(
                osmId, latE5, lonE5, num, collapseSpaces(street), collapseSpaces(city), state.trim(), postcode.trim(), country.trim()));
    }

    /** Normalizes a semicolon-delimited postcode tag for the target country (e.g. 5-digit US ZIPs). */
    public static String normalizePostcodeList(String raw, String normalizedCountry) {
        if (raw == null || raw.isBlank()) return "";
        StringBuilder sb = new StringBuilder();
        for (String tok : raw.split(";")) {
            String norm = normalizePostcode(tok, normalizedCountry);
            if (!norm.isEmpty()) {
                if (sb.length() > 0) sb.append(';');
                sb.append(norm);
            }
        }
        return sb.toString();
    }

    /** Normalizes a single postcode token; for USA, extracts valid 5-digit ZIPs (including ZIP+4). */
    public static String normalizePostcode(String raw, String normalizedCountry) {
        if (raw == null) return "";
        String s = raw.trim().toUpperCase(Locale.ROOT);
        if (s.isEmpty()) return "";
        if ("USA".equals(normalizedCountry)) {
            if (s.length() >= 5 && isFiveDigits(s)) {
                if (s.length() == 5) return s;
                if (s.charAt(5) == '-' && s.length() == 10 && isFourDigits(s, 6)) {
                    return s.substring(0, 5);
                }
            }
            return "";
        }
        if (s.length() < 2 || s.length() > 16) return "";
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || c == ' ' || c == '-')) {
                return "";
            }
        }
        return s;
    }

    private static boolean isFiveDigits(String s) {
        for (int i = 0; i < 5; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static boolean isFourDigits(String s, int offset) {
        for (int i = 0; i < 4; i++) {
            char c = s.charAt(offset + i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /** Normalizes common ISO 3166-1 alpha-2 country codes to alpha-3 (matching SYNC 2 defaults). */
    public static String normalizeCountryCode(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "US" -> "USA";
            case "CA" -> "CAN";
            case "MX" -> "MEX";
            case "GB", "UK" -> "GBR";
            case "DE" -> "DEU";
            case "FR" -> "FRA";
            case "AU" -> "AUS";
            case "NZ" -> "NZL";
            default -> upper;
        };
    }

    /** Parses a numeric house number prefix fitting in {@code uint16} (1..65535), or -1 if invalid. */
    public static int parseHouseNumber(String raw) {
        if (raw == null || raw.isBlank()) return -1;
        String s = raw.trim();
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i))) {
            i++;
        }
        if (i == 0) return -1;
        try {
            int val = Integer.parseInt(s.substring(0, i));
            return (val >= 1 && val <= 65535) ? val : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static final Pattern ROUTE_REF_DASH_PATTERN =
            Pattern.compile("^(I|US|[A-Z]{2})\\s+(\\d+.*)$", Pattern.CASE_INSENSITIVE);

    private static String resolveLinkRef(Map<String, String> tags) {
        String dest = firstSemicolonToken(tags.get("destination"));
        String destRef = formatRouteToken(firstSemicolonToken(tags.get("destination:ref")));
        if (!dest.isEmpty() && !destRef.isEmpty()) {
            return dest + " (" + destRef + ")";
        }
        if (!destRef.isEmpty()) {
            return destRef;
        }
        if (!dest.isEmpty()) {
            return dest;
        }
        String jRef = tags.get("junction:ref");
        return (jRef != null && !jRef.isBlank()) ? ("Exit " + jRef.trim()) : "";
    }

    private static String firstSemicolonToken(String raw) {
        if (raw == null || raw.isBlank()) return "";
        for (String part : raw.split(";")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) return trimmed;
        }
        return "";
    }

    private static String formatRouteToken(String tok) {
        if (tok == null || tok.isBlank()) return "";
        String t = tok.trim();
        Matcher m = ROUTE_REF_DASH_PATTERN.matcher(t);
        if (m.matches()) {
            return m.group(1).toUpperCase(Locale.ROOT) + "-" + m.group(2);
        }
        return t;
    }

    private static String normalizeRouteRelationRef(String network, String ref) {
        if (ref == null || ref.isBlank()) return "";
        String r = ref.trim();
        if (network != null) {
            if ("US:I".equalsIgnoreCase(network) && !r.toUpperCase().startsWith("I ")) {
                return "I " + r;
            }
            if ("US:US".equalsIgnoreCase(network) && !r.toUpperCase().startsWith("US ")) {
                return "US " + r;
            }
            if (network.toUpperCase().startsWith("US:") && network.length() == 5) {
                String st = network.substring(3).toUpperCase();
                if (!r.toUpperCase().startsWith(st + " ")) {
                    return st + " " + r;
                }
            }
        }
        return r;
    }

    private static int defaultSpeedKph(String hw) {
        return switch (hw) {
            case "motorway" -> 105;
            case "trunk", "primary" -> 80;
            case "secondary" -> 65;
            case "tertiary" -> 55;
            case "residential", "living_street" -> 40;
            case "service" -> 15;
            default -> 45;
        };
    }

    private static final Set<String> NON_ROUTABLE_SERVICE_VALUES = Set.of(
            "parking_aisle", "driveway", "drive-through", "emergency_access");

    private static boolean isRoutableHighway(String hw, Map<String, String> tags, RoutingSemantics.Policy policy) {
        if ("service".equals(hw) && NON_ROUTABLE_SERVICE_VALUES.contains(tags.getOrDefault("service", ""))) {
            return false;
        }
        return RoutingSemantics.isDefaultMotorcarDrivableHighway(hw)
                && !"yes".equals(tags.get("area"))
                && RoutingSemantics.resolveAccess(tags, policy).decision() != RoutingSemantics.Decision.DENY;
    }

    private static final Set<String> NON_NAVIGABLE_POI_VALUES = Set.of(
            "bench", "waste_basket", "recycling", "vending_machine", "post_box",
            "bicycle_parking", "drinking_water", "picnic_table", "bbq", "clock",
            "dog_bin", "hunting_stand");

    private static boolean isOsmPoi(Map<String, String> tags) {
        String amenity = tags.get("amenity");
        if (amenity != null && NON_NAVIGABLE_POI_VALUES.contains(amenity)) {
            return false;
        }
        String leisure = tags.get("leisure");
        if (leisure != null && NON_NAVIGABLE_POI_VALUES.contains(leisure)) {
            return false;
        }
        return amenity != null || tags.containsKey("shop")
                || tags.containsKey("tourism") || leisure != null
                || tags.containsKey("historic") || tags.containsKey("healthcare")
                || tags.containsKey("office") || tags.containsKey("craft");
    }

    private static String extractRestrictionTag(Map<String, String> tags) {
        String r = tags.get("restriction");
        if (r != null && !r.isEmpty()) return r;
        for (Map.Entry<String, String> e : tags.entrySet()) {
            if (e.getKey().startsWith("restriction:") && !e.getValue().isEmpty()) {
                return e.getValue();
            }
        }
        return null;
    }

    private static void addMinimapGeometry(
            OsmDataset dataset,
            PreparedGeometry preparedClip,
            String source,
            char kind,
            int style,
            Geometry geom,
            Map<String, String> tags,
            String highway,
            String preferredNameTag) {
        if (geom == null || geom.isEmpty()) return;
        if (!geom.isValid()) {
            geom = GeometryFixer.fix(geom);
        }
        String targetType = kind == 'A' ? "Polygon" : "LineString";
        geom = filterGeometryDimension(geom, targetType);
        if (geom == null || geom.isEmpty()) return;
        if (preparedClip != null) {
            if (!preparedClip.intersects(geom)) {
                return;
            }
            if (!preparedClip.covers(geom)) {
                try {
                    geom = OverlayNG.overlay(geom, preparedClip.getGeometry(), OverlayNG.INTERSECTION, E5_PM);
                } catch (RuntimeException ex) {
                    return;
                }
            }
        }
        String label = selectName(tags, preferredNameTag);
        String labelSrc = selectedNameKey(tags, preferredNameTag);
        String service = tags.getOrDefault("service", "");
        List<Geometry> parts = new ArrayList<>();
        flattenParts(geom, targetType, parts);
        for (Geometry part : parts) {
            if (!part.isEmpty()) {
                dataset.minimapFeatures.add(new MinimapFeature(
                        source, kind, style, part, label, highway, labelSrc, service));
            }
        }
    }

    private record AdminCityEntry(String name, PointOnGeometryLocator locator, double area, int priority) {}

    private static STRtree buildAdminCityIndex(
            List<RelRecord> adminRelations,
            LongFunction<List<FixedPoint>> wayPolylineLookup) {
        if (adminRelations.isEmpty()) {
            return null;
        }
        STRtree tree = new STRtree();
        int count = 0;
        for (RelRecord rel : adminRelations) {
            String name = rel.tags().get("name");
            if (name == null || name.isBlank()) {
                continue;
            }
            Geometry geom = assembleMultipolygon(rel, wayPolylineLookup);
            if (geom == null || geom.isEmpty()) {
                continue;
            }
            int priority = "census".equals(rel.tags().get("boundary")) ? 1 : 0;
            tree.insert(geom.getEnvelopeInternal(),
                    new AdminCityEntry(collapseSpaces(name), new IndexedPointInAreaLocator(geom), geom.getArea(), priority));
            count++;
        }
        if (count == 0) {
            return null;
        }
        tree.build();
        return tree;
    }

    private static STRtree buildPlaceIndex(List<PlaceNode> placeNodes) {
        if (placeNodes.isEmpty()) {
            return null;
        }
        STRtree tree = new STRtree();
        for (PlaceNode pn : placeNodes) {
            tree.insert(new Envelope(pn.latE5(), pn.latE5(), pn.lonE5(), pn.lonE5()), pn);
        }
        tree.build();
        return tree;
    }

    @SuppressWarnings("unchecked")
    private static String lookupCityName(STRtree cityTree, STRtree placeTree, int latE5, int lonE5) {
        if (cityTree != null) {
            Coordinate coord = new Coordinate(latE5, lonE5);
            List<AdminCityEntry> candidates = cityTree.query(new Envelope(latE5, latE5, lonE5, lonE5));
            AdminCityEntry best = null;
            for (AdminCityEntry entry : candidates) {
                if (entry.locator().locate(coord) != Location.EXTERIOR) {
                    if (best == null
                            || entry.priority() < best.priority()
                            || (entry.priority() == best.priority() && entry.area() < best.area())) {
                        best = entry;
                    }
                }
            }
            if (best != null) {
                return best.name();
            }
        }
        if (placeTree != null) {
            double cosLat = Math.cos(Math.toRadians(latE5 / 1e5));
            int dLonWindow = (int) Math.ceil(PLACE_FALLBACK_MAX_DIST_E5 / Math.max(0.2, cosLat));
            Envelope env = new Envelope(
                    latE5 - PLACE_FALLBACK_MAX_DIST_E5, latE5 + PLACE_FALLBACK_MAX_DIST_E5,
                    lonE5 - dLonWindow, lonE5 + dLonWindow);
            List<PlaceNode> nearby = placeTree.query(env);
            double bestDistSq = (double) PLACE_FALLBACK_MAX_DIST_E5 * PLACE_FALLBACK_MAX_DIST_E5;
            PlaceNode bestPlace = null;
            for (PlaceNode pn : nearby) {
                double dLat = pn.latE5() - latE5;
                double dLon = (pn.lonE5() - lonE5) * cosLat;
                double distSq = dLat * dLat + dLon * dLon;
                if (distSq < bestDistSq
                        || (distSq == bestDistSq && bestPlace != null && pn.rank() < bestPlace.rank())) {
                    bestDistSq = distSq;
                    bestPlace = pn;
                }
            }
            if (bestPlace != null) {
                return bestPlace.name();
            }
        }
        return "";
    }

    private static FixedPoint polygonOrLineCentroid(List<FixedPoint> pts) {
        int vertexCount = (pts.size() > 2 && pts.get(0).equals(pts.get(pts.size() - 1)))
                ? pts.size() - 1
                : pts.size();
        long sumLat = 0;
        long sumLon = 0;
        for (int i = 0; i < vertexCount; i++) {
            FixedPoint fp = pts.get(i);
            sumLat += fp.latE5();
            sumLon += fp.lonE5();
        }
        return new FixedPoint(
                (int) Math.round(sumLat / (double) vertexCount),
                (int) Math.round(sumLon / (double) vertexCount));
    }

    public static String collapseSpaces(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(t.length());
        boolean prevSpace = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isWhitespace(c)) {
                if (!prevSpace) {
                    sb.append(' ');
                    prevSpace = true;
                }
            } else {
                sb.append(c);
                prevSpace = false;
            }
        }
        return sb.toString();
    }

    private static Geometry assembleMultipolygon(
            RelRecord rel,
            LongFunction<List<FixedPoint>> wayPolylineLookup) {
        LineMerger outerMerger = new LineMerger();
        LineMerger innerMerger = new LineMerger();
        for (RelMember m : rel.members()) {
            if (m.type() != 'w') continue;
            List<FixedPoint> pts = wayPolylineLookup.apply(m.ref());
            if (pts == null) {
                return null;
            }
            if ("inner".equals(m.role())) innerMerger.add(toLineString(pts));
            else outerMerger.add(toLineString(pts));
        }
        List<Polygon> outerPolys = ringsFromLines(outerMerger.getMergedLineStrings());
        if (outerPolys.isEmpty()) return null;
        List<Polygon> innerPolys = ringsFromLines(innerMerger.getMergedLineStrings());
        Geometry outerGeom = outerPolys.size() == 1 ? outerPolys.get(0)
                : GeoJsonRegion.GEOMETRY_FACTORY.createMultiPolygon(outerPolys.toArray(Polygon[]::new));
        if (!outerGeom.isValid()) {
            outerGeom = GeometryFixer.fix(outerGeom);
        }
        outerGeom = filterGeometryDimension(outerGeom, "Polygon");
        if (outerGeom == null || outerGeom.isEmpty()) return null;
        if (!innerPolys.isEmpty()) {
            Geometry innerGeom = innerPolys.size() == 1 ? innerPolys.get(0)
                    : GeoJsonRegion.GEOMETRY_FACTORY.createMultiPolygon(innerPolys.toArray(Polygon[]::new));
            if (!innerGeom.isValid()) {
                innerGeom = GeometryFixer.fix(innerGeom);
            }
            innerGeom = filterGeometryDimension(innerGeom, "Polygon");
            if (innerGeom != null && !innerGeom.isEmpty()) {
                try {
                    outerGeom = OverlayNG.overlay(outerGeom, innerGeom, OverlayNG.DIFFERENCE, E5_PM);
                } catch (RuntimeException ex) {
                    return null;
                }
            }
        }
        return outerGeom;
    }

    private static void finishMinimapRelations(
            OsmDataset dataset,
            PreparedGeometry preparedClip,
            List<RelRecord> relations,
            LongFunction<List<FixedPoint>> wayPolylineLookup,
            Set<Long> usedAreaWays,
            String preferredNameTag) {
        for (RelRecord rel : relations) {
            String source = "relation/" + rel.id();
            String type = rel.tags().get("type");
            if ("multipolygon".equals(type)) {
                Geometry outerGeom = assembleMultipolygon(rel, wayPolylineLookup);
                if (outerGeom == null) continue;
                Integer style = areaStyle(rel.tags());
                if (style != null) {
                    addMinimapGeometry(dataset, preparedClip, source, 'A', style,
                            outerGeom, rel.tags(), "", preferredNameTag);
                    for (RelMember m : rel.members()) {
                        if (m.type() == 'w') usedAreaWays.add(m.ref());
                    }
                }
            } else if ("waterway".equals(type)) {
                String label = selectName(rel.tags(), preferredNameTag);
                if (label.isEmpty()) continue;
                LineString best = null;
                for (RelMember m : rel.members()) {
                    if (m.type() != 'w') continue;
                    if (!"main_stream".equals(m.role()) && !"outer".equals(m.role())) continue;
                    List<FixedPoint> pts = wayPolylineLookup.apply(m.ref());
                    if (pts == null) continue;
                    Geometry g = toLineString(pts);
                    if (preparedClip != null && !preparedClip.covers(g)) {
                        try {
                            g = OverlayNG.overlay(g, preparedClip.getGeometry(), OverlayNG.INTERSECTION, E5_PM);
                        } catch (RuntimeException ex) {
                            continue;
                        }
                    }
                    List<Geometry> parts = new ArrayList<>();
                    flattenParts(g, "LineString", parts);
                    for (Geometry p : parts) {
                        LineString ls = (LineString) p;
                        if (best == null || ls.getLength() > best.getLength()) best = ls;
                    }
                }
                if (best != null && !best.isEmpty()) {
                    Coordinate[] cs = best.getCoordinates();
                    Coordinate mid = cs[cs.length / 2];
                    Point pt = GeoJsonRegion.GEOMETRY_FACTORY.createPoint(
                            new Coordinate(Math.round(mid.x), Math.round(mid.y)));
                    dataset.minimapFeatures.add(new MinimapFeature(
                            source, 'P', 70, pt, label, "", selectedNameKey(rel.tags(), preferredNameTag), ""));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Polygon> ringsFromLines(Collection<?> lines) {
        List<Polygon> polys = new ArrayList<>();
        for (Object obj : lines) {
            LineString ls = (LineString) obj;
            if (ls.isClosed() && ls.getNumPoints() >= 4) {
                LinearRing ring = GeoJsonRegion.GEOMETRY_FACTORY.createLinearRing(ls.getCoordinates());
                polys.add(GeoJsonRegion.GEOMETRY_FACTORY.createPolygon(ring));
            }
        }
        return polys;
    }

    private static Geometry filterGeometryDimension(Geometry geom, String wantType) {
        List<Geometry> parts = new ArrayList<>();
        flattenParts(geom, wantType, parts);
        if (parts.isEmpty()) return null;
        if (parts.size() == 1) return parts.get(0);
        return GeoJsonRegion.GEOMETRY_FACTORY.buildGeometry(parts);
    }

    private static void flattenParts(Geometry geom, String wantType, List<Geometry> out) {
        if (geom == null || geom.isEmpty()) return;
        if (geom.getGeometryType().equals(wantType)) {
            out.add(geom);
            return;
        }
        int n = geom.getNumGeometries();
        if (n > 1 || geom.getGeometryType().startsWith("Multi") || geom.getGeometryType().equals("GeometryCollection")) {
            for (int i = 0; i < n; i++) {
                flattenParts(geom.getGeometryN(i), wantType, out);
            }
        }
    }

    private static LineString toLineString(List<FixedPoint> pts) {
        Coordinate[] coords = new Coordinate[pts.size()];
        for (int i = 0; i < pts.size(); i++) {
            coords[i] = new Coordinate(pts.get(i).latE5(), pts.get(i).lonE5());
        }
        return GeoJsonRegion.GEOMETRY_FACTORY.createLineString(coords);
    }

    private static Polygon toPolygon(List<FixedPoint> pts) {
        Coordinate[] coords = new Coordinate[pts.size()];
        for (int i = 0; i < pts.size(); i++) {
            coords[i] = new Coordinate(pts.get(i).latE5(), pts.get(i).lonE5());
        }
        return GeoJsonRegion.GEOMETRY_FACTORY.createPolygon(coords);
    }

    private static int polylineLengthMetres(List<FixedPoint> pts) {
        double total = 0.0;
        for (int i = 1; i < pts.size(); i++) {
            total += haversineMetres(pts.get(i - 1), pts.get(i));
        }
        return (int) Math.round(total);
    }

    private static double haversineMetres(FixedPoint a, FixedPoint b) {
        double lat1 = Math.toRadians(a.latE5() / 100_000.0);
        double lat2 = Math.toRadians(b.latE5() / 100_000.0);
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians((b.lonE5() - a.lonE5()) / 100_000.0);
        double sinLat = Math.sin(dLat / 2.0);
        double sinLon = Math.sin(dLon / 2.0);
        double h = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
        return 2.0 * 6_371_000.0 * Math.asin(Math.min(1.0, Math.sqrt(h)));
    }

    private static String selectName(Map<String, String> tags, String preferred) {
        String p = tags.get(preferred);
        return (p != null && !p.isEmpty()) ? p : tags.getOrDefault("name", "");
    }

    private static String selectedNameKey(Map<String, String> tags, String preferred) {
        String p = tags.get(preferred);
        return (p != null && !p.isEmpty()) ? preferred : "name";
    }

    private static String firstNonEmpty(Map<String, String> tags, String k1, String k2) {
        String v = tags.get(k1);
        if (v != null && !v.isEmpty()) return v;
        return tags.getOrDefault(k2, "");
    }

    private interface WayConsumer {
        void onWay(long id, long[] nodeIds, Map<String, String> tags);
    }

    private static void streamWaysOnly(Path path, WayConsumer consumer) throws IOException {
        streamFile(path, new EntityConsumer() {
            @Override
            public void onNode(long id, double lat, double lon, Map<String, String> tags) {}
            @Override
            public void onWay(long id, long[] nodeIds, Map<String, String> tags) {
                consumer.onWay(id, nodeIds, tags);
            }
            @Override
            public void onRelation(long id, List<RelMember> members, Map<String, String> tags) {}
        });
    }

    private static void streamFile(Path path, EntityConsumer consumer) throws IOException {
        String lower = path.getFileName().toString().toLowerCase();
        if (lower.endsWith(".pbf")) {
            streamPbf(path, consumer);
        } else {
            streamXml(path, lower.endsWith(".gz"), consumer);
        }
    }

    private static void streamPbf(Path path, EntityConsumer consumer) {
        OsmosisReader reader = new OsmosisReader(path.toFile());
        reader.setSink(new Sink() {
            @Override
            public void initialize(Map<String, Object> metaData) {}

            @Override
            public void process(EntityContainer ec) {
                Entity entity = ec.getEntity();
                EntityType type = entity.getType();
                if (type == EntityType.Node) {
                    Node n = (Node) entity;
                    consumer.onNode(n.getId(), n.getLatitude(), n.getLongitude(), toTagMap(n.getTags()));
                } else if (type == EntityType.Way) {
                    Way w = (Way) entity;
                    List<WayNode> wns = w.getWayNodes();
                    long[] ids = new long[wns.size()];
                    for (int i = 0; i < wns.size(); i++) {
                        ids[i] = wns.get(i).getNodeId();
                    }
                    consumer.onWay(w.getId(), ids, toTagMap(w.getTags()));
                } else if (type == EntityType.Relation) {
                    Relation r = (Relation) entity;
                    List<RelationMember> rms = r.getMembers();
                    List<RelMember> members = new ArrayList<>(rms.size());
                    for (RelationMember rm : rms) {
                        char t = switch (rm.getMemberType()) {
                            case Node -> 'n';
                            case Way -> 'w';
                            case Relation -> 'r';
                            default -> '?';
                        };
                        if (t != '?') {
                            members.add(new RelMember(t, rm.getMemberId(),
                                    rm.getMemberRole() != null ? rm.getMemberRole() : ""));
                        }
                    }
                    consumer.onRelation(r.getId(), members, toTagMap(r.getTags()));
                }
            }

            @Override
            public void complete() {}

            @Override
            public void close() {}
        });
        reader.run();
    }

    private static Map<String, String> toTagMap(Collection<Tag> tags) {
        if (tags == null || tags.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> map = new HashMap<>(tags.size() * 2);
        for (Tag t : tags) {
            map.put(t.getKey(), t.getValue());
        }
        return map;
    }

    private static void streamXml(Path path, boolean gzipped, EntityConsumer consumer) throws IOException {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        try (InputStream raw = new BufferedInputStream(new FileInputStream(path.toFile()));
             InputStream in = gzipped ? new GZIPInputStream(raw) : raw) {
            XMLStreamReader xr = factory.createXMLStreamReader(in);
            char activeType = 0;
            long activeId = 0;
            double activeLat = 0, activeLon = 0;
            Map<String, String> tags = null;
            List<Long> wayRefs = new ArrayList<>();
            List<RelMember> relMembers = new ArrayList<>();

            while (xr.hasNext()) {
                int ev = xr.next();
                if (ev == XMLStreamConstants.START_ELEMENT) {
                    String name = xr.getLocalName();
                    switch (name) {
                        case "node" -> {
                            activeType = 'n';
                            activeId = Long.parseLong(xr.getAttributeValue(null, "id"));
                            String latStr = xr.getAttributeValue(null, "lat");
                            String lonStr = xr.getAttributeValue(null, "lon");
                            activeLat = latStr != null ? Double.parseDouble(latStr) : 0.0;
                            activeLon = lonStr != null ? Double.parseDouble(lonStr) : 0.0;
                            tags = null;
                        }
                        case "way" -> {
                            activeType = 'w';
                            activeId = Long.parseLong(xr.getAttributeValue(null, "id"));
                            wayRefs.clear();
                            tags = null;
                        }
                        case "relation" -> {
                            activeType = 'r';
                            activeId = Long.parseLong(xr.getAttributeValue(null, "id"));
                            relMembers.clear();
                            tags = null;
                        }
                        case "tag" -> {
                            if (activeType != 0) {
                                if (tags == null) tags = new HashMap<>();
                                tags.put(xr.getAttributeValue(null, "k"), xr.getAttributeValue(null, "v"));
                            }
                        }
                        case "nd" -> {
                            if (activeType == 'w') {
                                wayRefs.add(Long.parseLong(xr.getAttributeValue(null, "ref")));
                            }
                        }
                        case "member" -> {
                            if (activeType == 'r') {
                                String t = xr.getAttributeValue(null, "type");
                                char c = "node".equals(t) ? 'n' : ("way".equals(t) ? 'w' : 'r');
                                long ref = Long.parseLong(xr.getAttributeValue(null, "ref"));
                                String role = xr.getAttributeValue(null, "role");
                                relMembers.add(new RelMember(c, ref, role != null ? role : ""));
                            }
                        }
                    }
                } else if (ev == XMLStreamConstants.END_ELEMENT && activeType != 0) {
                    String name = xr.getLocalName();
                    Map<String, String> t = tags != null ? tags : Collections.emptyMap();
                    if (activeType == 'n' && "node".equals(name)) {
                        consumer.onNode(activeId, activeLat, activeLon, t);
                        activeType = 0;
                    } else if (activeType == 'w' && "way".equals(name)) {
                        long[] arr = new long[wayRefs.size()];
                        for (int i = 0; i < wayRefs.size(); i++) arr[i] = wayRefs.get(i);
                        consumer.onWay(activeId, arr, t);
                        activeType = 0;
                    } else if (activeType == 'r' && "relation".equals(name)) {
                        consumer.onRelation(activeId, new ArrayList<>(relMembers), t);
                        activeType = 0;
                    }
                }
            }
            xr.close();
        } catch (XMLStreamException e) {
            throw new IOException("Failed streaming OSM XML: " + path, e);
        }
    }

    private static int mix64(long z) {
        z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
        z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return (int) (z ^ (z >>> 33));
    }

    /** Compact open-addressing primitive {@code long} set avoiding boxed {@code Long} entries. */
    private static final class LongHashSet {
        private long[] keys;
        private int mask;
        private int size;
        private int resizeThreshold;
        private boolean hasZero;

        LongHashSet() {
            init(1024);
        }

        private void init(int cap) {
            this.keys = new long[cap];
            this.mask = cap - 1;
            this.resizeThreshold = (cap * 7) / 10;
        }

        void add(long key) {
            if (key == 0L) {
                hasZero = true;
                return;
            }
            int slot = mix64(key) & mask;
            while (true) {
                long k = keys[slot];
                if (k == 0L) {
                    keys[slot] = key;
                    if (++size >= resizeThreshold) {
                        rehash();
                    }
                    return;
                }
                if (k == key) {
                    return;
                }
                slot = (slot + 1) & mask;
            }
        }

        boolean contains(long key) {
            if (key == 0L) {
                return hasZero;
            }
            int slot = mix64(key) & mask;
            while (true) {
                long k = keys[slot];
                if (k == 0L) {
                    return false;
                }
                if (k == key) {
                    return true;
                }
                slot = (slot + 1) & mask;
            }
        }

        void clear() {
            init(16);
            size = 0;
            hasZero = false;
        }

        private void rehash() {
            long[] oldKeys = keys;
            int newCap = oldKeys.length << 1;
            init(newCap);
            for (long k : oldKeys) {
                if (k != 0L) {
                    int slot = mix64(k) & mask;
                    while (keys[slot] != 0L) {
                        slot = (slot + 1) & mask;
                    }
                    keys[slot] = k;
                }
            }
        }
    }

    /** Compact open-addressing primitive tracker recording whether a node has degree {@code >= 2}. */
    private static final class LongDegreeTracker {
        private long[] keys;
        private byte[] states;
        private int mask;
        private int size;
        private int resizeThreshold;
        private byte zeroState;

        LongDegreeTracker() {
            init(1024);
        }

        private void init(int cap) {
            this.keys = new long[cap];
            this.states = new byte[cap];
            this.mask = cap - 1;
            this.resizeThreshold = (cap * 7) / 10;
        }

        void increment(long key) {
            if (key == 0L) {
                if (zeroState < 2) {
                    zeroState++;
                }
                return;
            }
            int slot = mix64(key) & mask;
            while (true) {
                long k = keys[slot];
                if (k == 0L) {
                    keys[slot] = key;
                    states[slot] = 1;
                    if (++size >= resizeThreshold) {
                        rehash();
                    }
                    return;
                }
                if (k == key) {
                    if (states[slot] < 2) {
                        states[slot]++;
                    }
                    return;
                }
                slot = (slot + 1) & mask;
            }
        }

        boolean isJunction(long key) {
            if (key == 0L) {
                return zeroState >= 2;
            }
            int slot = mix64(key) & mask;
            while (true) {
                long k = keys[slot];
                if (k == 0L) {
                    return false;
                }
                if (k == key) {
                    return states[slot] >= 2;
                }
                slot = (slot + 1) & mask;
            }
        }

        void clear() {
            init(16);
            size = 0;
            zeroState = 0;
        }

        private void rehash() {
            long[] oldKeys = keys;
            byte[] oldStates = states;
            int newCap = oldKeys.length << 1;
            init(newCap);
            for (int i = 0; i < oldKeys.length; i++) {
                long k = oldKeys[i];
                if (k != 0L) {
                    int slot = mix64(k) & mask;
                    while (keys[slot] != 0L) {
                        slot = (slot + 1) & mask;
                    }
                    keys[slot] = k;
                    states[slot] = oldStates[i];
                }
            }
        }
    }

    /** Compact open-addressing map from OSM way ID to semicolon-joined route relation refs. */
    private static final class LongRouteRefMap {
        private long[] keys;
        private String[] vals;
        private int mask;
        private int size;
        private int resizeThreshold;
        private String zeroVal;

        LongRouteRefMap() {
            init(256);
        }

        private void init(int cap) {
            this.keys = new long[cap];
            this.vals = new String[cap];
            this.mask = cap - 1;
            this.resizeThreshold = (cap * 7) / 10;
        }

        void addRef(long wayId, String relRef) {
            if (wayId == 0L) {
                zeroVal = (zeroVal == null) ? relRef : (zeroVal + ";" + relRef);
                return;
            }
            int slot = mix64(wayId) & mask;
            while (true) {
                long k = keys[slot];
                if (k == 0L) {
                    keys[slot] = wayId;
                    vals[slot] = relRef;
                    if (++size >= resizeThreshold) {
                        rehash();
                    }
                    return;
                }
                if (k == wayId) {
                    vals[slot] = vals[slot] + ";" + relRef;
                    return;
                }
                slot = (slot + 1) & mask;
            }
        }

        String getJoined(long wayId) {
            if (wayId == 0L) {
                return zeroVal;
            }
            int slot = mix64(wayId) & mask;
            while (true) {
                long k = keys[slot];
                if (k == 0L) {
                    return null;
                }
                if (k == wayId) {
                    return vals[slot];
                }
                slot = (slot + 1) & mask;
            }
        }

        void clear() {
            init(16);
            size = 0;
            zeroVal = null;
        }

        private void rehash() {
            long[] oldKeys = keys;
            String[] oldVals = vals;
            int newCap = oldKeys.length << 1;
            init(newCap);
            for (int i = 0; i < oldKeys.length; i++) {
                long k = oldKeys[i];
                if (k != 0L) {
                    int slot = mix64(k) & mask;
                    while (keys[slot] != 0L) {
                        slot = (slot + 1) & mask;
                    }
                    keys[slot] = k;
                    vals[slot] = oldVals[i];
                }
            }
        }
    }
}
