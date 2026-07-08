package org.opensyncmaps.compiler.ac;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Section 0 Group 6 fragment/alias dictionary (`tag 0 = compass`, `1 = numeral`, `2 = designator`)
 * and name tokenizer producing literal + Group-6-reference segments for tries and regional group 12.
 */
public final class GlobalDictionaryBuilder {
    public static final int TAG_COMPASS = 0;
    public static final int TAG_NUMERAL = 1;
    public static final int TAG_DESIGNATOR = 2;

    public record Entry(int id, int tag, String primary, String alias) {}
    public record Token(boolean isRef, int group6Id, String text) {
        public static Token literal(String text) {
            return new Token(false, -1, text);
        }
        public static Token ref(int id, String canonical) {
            return new Token(true, id, canonical);
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, Entry> wordLookup = new LinkedHashMap<>();

    public GlobalDictionaryBuilder() {}

    public static GlobalDictionaryBuilder createDefaultEnglishNa() {
        GlobalDictionaryBuilder d = new GlobalDictionaryBuilder();
        // Tag 0: compass
        d.add(TAG_COMPASS, "NORTH", "N");
        d.add(TAG_COMPASS, "SOUTH", "S");
        d.add(TAG_COMPASS, "EAST", "E");
        d.add(TAG_COMPASS, "WEST", "W");
        d.add(TAG_COMPASS, "NORTHEAST", "NE");
        d.add(TAG_COMPASS, "NORTHWEST", "NW");
        d.add(TAG_COMPASS, "SOUTHEAST", "SE");
        d.add(TAG_COMPASS, "SOUTHWEST", "SW");
        // Tag 1: common numerals
        d.add(TAG_NUMERAL, "FIRST", "1ST");
        d.add(TAG_NUMERAL, "SECOND", "2ND");
        d.add(TAG_NUMERAL, "THIRD", "3RD");
        d.add(TAG_NUMERAL, "FOURTH", "4TH");
        d.add(TAG_NUMERAL, "FIFTH", "5TH");
        // Tag 2: US street designators
        d.add(TAG_DESIGNATOR, "ROAD", "RD");
        d.add(TAG_DESIGNATOR, "STREET", "ST");
        d.add(TAG_DESIGNATOR, "AVENUE", "AVE");
        d.add(TAG_DESIGNATOR, "BOULEVARD", "BLVD");
        d.add(TAG_DESIGNATOR, "DRIVE", "DR");
        d.add(TAG_DESIGNATOR, "LANE", "LN");
        d.add(TAG_DESIGNATOR, "COURT", "CT");
        d.add(TAG_DESIGNATOR, "CIRCLE", "CIR");
        d.add(TAG_DESIGNATOR, "PARKWAY", "PKWY");
        d.add(TAG_DESIGNATOR, "HIGHWAY", "HWY");
        d.add(TAG_DESIGNATOR, "PLACE", "PL");
        d.add(TAG_DESIGNATOR, "TERRACE", "TER");
        d.add(TAG_DESIGNATOR, "TRAIL", "TRL");
        d.add(TAG_DESIGNATOR, "WAY", "WAY");
        return d;
    }

    /** Returns a region-tuned Group 6 alias dictionary for NA, EU, or ANZ builds. */
    public static GlobalDictionaryBuilder createDefaultForRegion(String region) {
        GlobalDictionaryBuilder d = createDefaultEnglishNa();
        if (region == null) return d;
        String r = region.trim().toUpperCase(Locale.ROOT);
        if ("EU".equals(r)) {
            d.add(TAG_DESIGNATOR, "CLOSE", "CL");
            d.add(TAG_DESIGNATOR, "CRESCENT", "CRES");
            d.add(TAG_DESIGNATOR, "GARDENS", "GDNS");
            d.add(TAG_DESIGNATOR, "GROVE", "GRV");
            d.add(TAG_DESIGNATOR, "MEWS", "MEWS");
            d.add(TAG_DESIGNATOR, "SQUARE", "SQ");
            d.add(TAG_DESIGNATOR, "STRASSE", "STR");
            d.add(TAG_DESIGNATOR, "RUE", "RUE");
            d.add(TAG_DESIGNATOR, "VIA", "VIA");
            d.add(TAG_DESIGNATOR, "CALLE", "C");
        } else if ("ANZ".equals(r) || "AU".equals(r) || "NZ".equals(r)) {
            d.add(TAG_DESIGNATOR, "PARADE", "PDE");
            d.add(TAG_DESIGNATOR, "ESPLANADE", "ESP");
            d.add(TAG_DESIGNATOR, "CIRCUIT", "CCT");
            d.add(TAG_DESIGNATOR, "CLOSE", "CL");
            d.add(TAG_DESIGNATOR, "CRESCENT", "CRES");
        }
        return d;
    }

    public int add(int tag, String primary, String alias) {
        if (tag < 0 || tag > 3) {
            throw new IllegalArgumentException("Group 6 tag must fit in 2 bits: " + tag);
        }
        int id = entries.size();
        String pUp = primary.toUpperCase(Locale.ROOT);
        String aUp = alias.toUpperCase(Locale.ROOT);
        Entry e = new Entry(id, tag, pUp, aUp);
        entries.add(e);
        wordLookup.putIfAbsent(pUp, e);
        wordLookup.putIfAbsent(aUp, e);
        return id;
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    /** Tokenizes a street/place name on whitespace boundaries into literal runs and Group-6 dictionary IDs. */
    public List<Token> tokenize(String rawName) {
        String upper = rawName.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (upper.isEmpty()) {
            return List.of();
        }
        String[] words = upper.split(" ");
        List<Token> rawTokens = new ArrayList<>();
        StringBuilder pendingLiteral = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            Entry match = wordLookup.get(w);
            if (match != null) {
                if (pendingLiteral.length() > 0) {
                    if (i > 0) {
                        pendingLiteral.append(' ');
                    }
                    rawTokens.add(Token.literal(pendingLiteral.toString()));
                    pendingLiteral.setLength(0);
                } else if (i > 0) {
                    rawTokens.add(Token.literal(" "));
                }
                rawTokens.add(Token.ref(match.id(), w));
            } else {
                if (pendingLiteral.length() > 0) {
                    pendingLiteral.append(' ');
                } else if (i > 0) {
                    pendingLiteral.append(' ');
                }
                pendingLiteral.append(w);
            }
        }
        if (pendingLiteral.length() > 0) {
            rawTokens.add(Token.literal(pendingLiteral.toString()));
        }
        return rawTokens;
    }

    /** Builds Section 0 Group 6 pages (`global_dictionary_page`), staying within 14-bit offsets. */
    public List<byte[]> buildGroup6Pages() {
        if (entries.isEmpty()) {
            return List.of();
        }
        List<byte[]> pages = new ArrayList<>();
        List<byte[]> batchRecs = new ArrayList<>();
        List<Integer> batchTags = new ArrayList<>();
        int curPayloadBytes = 0;

        for (Entry e : entries) {
            ByteArrayOutputStream rec = new ByteArrayOutputStream();
            writePascal(rec, e.primary());
            writePascal(rec, e.alias());
            byte[] recBytes = rec.toByteArray();

            int projectedSize = 2 * (batchRecs.size() + 2) + curPayloadBytes + recBytes.length;
            if (!batchRecs.isEmpty() && projectedSize > 0x3fff) {
                pages.add(AcVarints.buildTaggedSlotPage(new byte[0], batchRecs, toTagArray(batchTags)));
                batchRecs.clear();
                batchTags.clear();
                curPayloadBytes = 0;
            }
            batchRecs.add(recBytes);
            batchTags.add(e.tag() << 14);
            curPayloadBytes += recBytes.length;
        }
        if (!batchRecs.isEmpty()) {
            pages.add(AcVarints.buildTaggedSlotPage(new byte[0], batchRecs, toTagArray(batchTags)));
        }
        return pages;
    }

    private static void writePascal(ByteArrayOutputStream out, String s) {
        byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
        if (utf8.length > 255) {
            throw new IllegalArgumentException("Alias string > 255 bytes: " + s);
        }
        out.write(utf8.length);
        out.writeBytes(utf8);
    }

    private static int[] toTagArray(List<Integer> tags) {
        int[] arr = new int[tags.size()];
        for (int i = 0; i < tags.size(); i++) {
            arr[i] = tags.get(i);
        }
        return arr;
    }
}
