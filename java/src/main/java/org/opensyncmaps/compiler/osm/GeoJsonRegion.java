package org.opensyncmaps.compiler.osm;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;

/**
 * Lightweight WGS84 GeoJSON Polygon / MultiPolygon loader converting coordinates into {@code 1e-5}
 * degree integer space {@code (x=latE5, y=lonE5)} used across minimap clipping.
 */
public final class GeoJsonRegion {
    private static final PrecisionModel PRECISION = new PrecisionModel(1.0);
    public static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(PRECISION);
    private static final Pattern NUMBER_PAIR_ARRAY = Pattern.compile("\\[\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)\\s*(?:,\\s*-?\\d+(?:\\.\\d+)?\\s*)?]");

    private GeoJsonRegion() {}

    /**
     * Loads a GeoJSON file containing Polygon or MultiPolygon coordinates into a prepared JTS
     * geometry in {@code (latE5, lonE5)} integer coordinates.
     */
    public static PreparedGeometry loadPreparedE5(Path geojsonPath) throws IOException {
        Geometry g = loadE5(geojsonPath);
        return PreparedGeometryFactory.prepare(g);
    }

    public static Geometry loadE5(Path geojsonPath) throws IOException {
        String text = Files.readString(geojsonPath, StandardCharsets.UTF_8);
        return parseGeometryE5(text);
    }

    public static PreparedGeometry fromBoundingBoxE5(int southE5, int westE5, int northE5, int eastE5) {
        Envelope env = new Envelope(southE5, northE5, westE5, eastE5);
        return PreparedGeometryFactory.prepare(GEOMETRY_FACTORY.toGeometry(env));
    }

    /**
     * Parses Polygon / MultiPolygon / Feature / FeatureCollection JSON into {@code (latE5, lonE5)} JTS geometry.
     */
    public static Geometry parseGeometryE5(String json) {
        int coordKey = json.indexOf("\"coordinates\"");
        if (coordKey < 0) {
            throw new IllegalArgumentException("GeoJSON missing \"coordinates\"");
        }
        int colon = json.indexOf(':', coordKey);
        int start = skipWhitespace(json, colon + 1);
        int end = findMatchingBracket(json, start);
        String body = json.substring(start, end + 1);

        boolean isMulti = json.contains("\"MultiPolygon\"");
        List<Polygon> polygons = new ArrayList<>();
        if (isMulti) {
            for (String polySlice : splitTopArrays(body)) {
                polygons.add(buildPolygon(polySlice));
            }
        } else {
            polygons.add(buildPolygon(body));
        }
        Geometry geom = polygons.size() == 1
                ? polygons.get(0)
                : GEOMETRY_FACTORY.createMultiPolygon(polygons.toArray(Polygon[]::new));
        return geom.isValid() ? geom : geom.buffer(0);
    }

    private static Polygon buildPolygon(String ringsArrayJson) {
        List<String> ringSlices = splitTopArrays(ringsArrayJson);
        if (ringSlices.isEmpty()) {
            throw new IllegalArgumentException("Empty polygon coordinates");
        }
        LinearRing shell = parseRing(ringSlices.get(0));
        LinearRing[] holes = new LinearRing[ringSlices.size() - 1];
        for (int i = 1; i < ringSlices.size(); i++) {
            holes[i - 1] = parseRing(ringSlices.get(i));
        }
        return GEOMETRY_FACTORY.createPolygon(shell, holes);
    }

    private static LinearRing parseRing(String ringJson) {
        Matcher m = NUMBER_PAIR_ARRAY.matcher(ringJson);
        List<Coordinate> coords = new ArrayList<>();
        while (m.find()) {
            double lon = Double.parseDouble(m.group(1));
            double lat = Double.parseDouble(m.group(2));
            coords.add(new Coordinate(Math.round(lat * 100_000.0), Math.round(lon * 100_000.0)));
        }
        if (coords.size() < 4) {
            throw new IllegalArgumentException("Ring has fewer than 4 points");
        }
        if (!coords.get(0).equals2D(coords.get(coords.size() - 1))) {
            coords.add(coords.get(0).copy());
        }
        return GEOMETRY_FACTORY.createLinearRing(coords.toArray(Coordinate[]::new));
    }

    private static List<String> splitTopArrays(String arrayJson) {
        List<String> items = new ArrayList<>();
        int depth = 0;
        int itemStart = -1;
        for (int i = 0; i < arrayJson.length(); i++) {
            char c = arrayJson.charAt(i);
            if (c == '[') {
                depth++;
                if (depth == 2) {
                    itemStart = i;
                }
            } else if (c == ']') {
                if (depth == 2 && itemStart >= 0) {
                    items.add(arrayJson.substring(itemStart, i + 1));
                    itemStart = -1;
                }
                depth--;
            }
        }
        return items;
    }

    private static int skipWhitespace(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int findMatchingBracket(String s, int openIdx) {
        int depth = 0;
        for (int i = openIdx; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '[') {
                depth++;
            } else if (c == ']') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        throw new IllegalArgumentException("Unclosed JSON coordinate array");
    }
}
