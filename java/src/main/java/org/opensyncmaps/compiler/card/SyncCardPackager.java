package org.opensyncmaps.compiler.card;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import javax.crypto.Cipher;

import org.opensyncmaps.compiler.traffic.TrafficDataBuilder;

/**
 * Packaging writer emitting Ford SYNC 2 SD card metadata, checksums, stubs, and {@code SdCard.key}.
 */
public final class SyncCardPackager {
    public static final String DEFAULT_MAP_DATE = "20120813";
    private static final String EMPTY_MD5 = "d41d8cd98f00b204e9800998ecf8427e";
    private static final String SD_CARD_KEY_MODULUS_HEX =
            "00FB451D3F45D82B92FC6F243D50441DD75F2DB995842A3D389FC4536A27F42242C9C8DCB4DA0E2573E5CA2E5D0A2AD7"
            + "E790D8A79CAC2DE68BEAF99D21E229A9CF04ABD09D61C8C66C4FE3B32456496305792FF9D2D2198B87BFAB2637518C"
            + "1D3F44D27B93EF2C0ED3379993D04944EB356D4BDE343017CFB13405B403A3D81D2C7B099AE5651CF14DD3CBE21C435"
            + "076F244D9DA8F54DA19BA6301AF1F7DA699E2EBFD9C0BB2778D812E8D9BE66089B2783B9E60FA28FA83CD3B356669BC"
            + "15BC84058FEEE493CCFBE2E13E0B53B01886D47EB75BFC75758A5CFA5A1836E697FD51846578B4BDEDE3A6BD1FE4D49"
            + "ABAC072AED433AC5A19BF94C9F6C7F4D95740EF";
    private static final BigInteger SD_CARD_KEY_EXPONENT = BigInteger.valueOf(0x10001L);

    private static final String[] VEHICLE_GROUPS = {
            "c346n", "p473", "cd4", "wolverine4", "wolverine5", "wolverine6", "bev", "p375",
            "wolverine", "cmax", "c520"
    };

    private static final String[] MANIFEST_FEATURES = {
            "LaneDirection", "ShapePointsSimplification", "EdgeCombination", "TimeZone",
            "StreetName", "Admin", "SpeedLimit", "Bifurcation", "HouseNumber", "JunctionView",
            "SignPost", "Gradient", "Phoneme", "ShieldIcon", "HistoricalSpeed",
            "ADAS", "GJV", "SpeedCamera"
    };

    private SyncCardPackager() {}

    /**
     * Generates a 256-byte RSA-2048/PKCS1v1.5 {@code SdCard.key} encrypting decimal CID PSN text.
     */
    public static byte[] generateSdCardKey(long psnUint32) {
        try {
            BigInteger n = new BigInteger(SD_CARD_KEY_MODULUS_HEX, 16);
            PublicKey pub = KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(n, SD_CARD_KEY_EXPONENT));
            Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            cipher.init(Cipher.ENCRYPT_MODE, pub);
            return cipher.doFinal(Long.toUnsignedString(psnUint32 & 0xffffffffL).getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encrypt SdCard.key", e);
        }
    }

    /**
     * Writes {@code Version.txt} using literal CRLF separators and no trailing newline.
     */
    public static void writeVersionTxt(
            Path cardRoot, String region, String subRegion, String version, String mapDate) throws IOException {
        String text = "Region=" + region + "\r\nSubRegion=" + subRegion
                + "\r\nVersion=" + version + "\r\nMap=" + mapDate;
        Files.writeString(cardRoot.resolve("Version.txt"), text, StandardCharsets.US_ASCII);
    }

    public static void writePartNoAndOptOut(Path cardRoot, String partNumber, String regionLabel) throws IOException {
        Files.writeString(cardRoot.resolve("part_no.txt"), partNumber + " " + regionLabel, StandardCharsets.US_ASCII);
        Files.write(cardRoot.resolve("DONTINDX.MSA"), new byte[0]);
    }

    /** Writes 11 zero bytes for {@code lmore_data/adas.binary}. */
    public static void writeAdasAbsent(Path lmoreDir) throws IOException {
        Files.write(lmoreDir.resolve("adas.binary"), new byte[11]);
    }

    /**
     * Writes {@code lmore_data/layer_info.txt} where LOD counts sum to {@code totalSecondIndexRecords}.
     */
    public static void writeLayerInfoTxt(
            Path lmoreDir,
            String mapDate,
            int totalSecondIndexRecords,
            int minLatE5,
            int maxLatE5,
            int minLonE5,
            int maxLonE5,
            String region) throws IOException {
        writeLayerInfoTxt(lmoreDir, mapDate, new int[]{totalSecondIndexRecords}, minLatE5, maxLatE5, minLonE5, maxLonE5, region);
    }

    /**
     * Writes {@code lmore_data/layer_info.txt} with one LOD tier per {@code data.binaryN} shard file.
     */
    public static void writeLayerInfoTxt(
            Path lmoreDir,
            String mapDate,
            int[] perTierCounts,
            int minLatE5,
            int maxLatE5,
            int minLonE5,
            int maxLonE5,
            String region) throws IOException {
        int year = Integer.parseInt(mapDate.substring(0, 4));
        int month = Integer.parseInt(mapDate.substring(4, 6));
        String quarter = mapDate.substring(2, 4) + "Q" + ((month - 1) / 3 + 1);
        StringBuilder sb = new StringBuilder();
        sb.append(year).append('\n')
                .append(quarter).append('\n')
                .append(0).append('\n') // VersionSuffix -> e.g. "12Q3.0" (<20 chars)
                .append(perTierCounts.length - 1).append('\n');
        for (int t = 0; t < perTierCounts.length; t++) {
            sb.append(t == 0 ? 17 : 14).append('\n')
                    .append(perTierCounts[t]).append('\n');
        }
        sb.append(maxLatE5).append('\n')
                .append(minLatE5).append('\n')
                .append(maxLonE5).append('\n')
                .append(minLonE5).append('\n')
                .append(2).append('\n')
                .append("fastest\n")
                .append("shortest\n")
                .append("OpenStreetMap\n")
                .append(region).append('\n')
                .append("open-sync-maps\n")
                .append("0\n0\n0\n0\n");
        Files.writeString(lmoreDir.resolve("layer_info.txt"), sb.toString(), StandardCharsets.US_ASCII);
    }

    public static void writeManifestTxt(
            Path lmoreDir, String mapDate, String region, boolean hasTimeZone, boolean hasAdmin, boolean hasSpeedLimit, boolean hasHouseNumbers)
            throws IOException {
        writeManifestTxt(lmoreDir, mapDate, RegionProfile.fromRegionStrings(region, ""),
                hasTimeZone, hasAdmin, hasSpeedLimit, hasHouseNumbers);
    }

    public static void writeManifestTxt(
            Path lmoreDir,
            String mapDate,
            RegionProfile regionProfile,
            boolean hasTimeZone,
            boolean hasAdmin,
            boolean hasSpeedLimit,
            boolean hasHouseNumbers) throws IOException {
        int year = Integer.parseInt(mapDate.substring(0, 4));
        StringBuilder sb = new StringBuilder();
        sb.append("Source TXD:\nYear=").append(year)
                .append("\nVendor=OpenStreetMap\nRegion=").append(regionProfile.regionCode)
                .append("\nProject=open-sync-maps\n\n")
                .append("Feature Name\tIs Configured\tHas Data\n");
        for (String f : MANIFEST_FEATURES) {
            boolean enabled = switch (f) {
                case "StreetName" -> true;
                case "TimeZone" -> hasTimeZone;
                case "Admin" -> hasAdmin;
                case "SpeedLimit" -> hasSpeedLimit;
                case "HouseNumber" -> hasHouseNumbers;
                default -> false;
            };
            sb.append(f).append(":\t").append(enabled).append('\t').append(enabled).append('\n');
        }
        sb.append("\nLanguages:\nLiteral(with transliteration) Languages List=[")
                .append(regionProfile.literalLang).append("]\n")
                .append("Vocal Languages List=[").append(regionProfile.vocalLang).append("]\n")
                .append("Country Codes List=[").append(regionProfile.defaultCountryIso).append("]\n");
        Files.writeString(lmoreDir.resolve("manifest.txt"), sb.toString(), StandardCharsets.US_ASCII);
    }

    /** Writes well-formed {@code Data/shortcut_weight/rcm_eco.xml} and empty weight stubs. */
    public static void writeShortcutWeightStubs(Path dataDir) throws IOException {
        writeShortcutWeights(dataDir, "NA", new byte[0], new byte[0]);
    }

    /** Writes {@code Data/shortcut_weight/rcm_eco.xml} and populated/empty {@code *_weight.binary} files. */
    public static void writeShortcutWeights(
            Path dataDir, String xmlCountry, byte[] ecoWeightsBinary, byte[] accWeightsBinary) throws IOException {
        Path dir = dataDir.resolve("shortcut_weight");
        Files.createDirectories(dir);
        byte[] eco = ecoWeightsBinary != null ? ecoWeightsBinary : new byte[0];
        byte[] acc = (accWeightsBinary != null && accWeightsBinary.length > 0) ? accWeightsBinary : eco;
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" ?>\n<RCMS version=\"1.0\">\n");
        for (int i = 0; i < VEHICLE_GROUPS.length; i++) {
            String group = VEHICLE_GROUPS[i];
            int gasCurveModule = (i < 8) ? (i + 1) : 5;
            xml.append("    <RouteStyle Dataset=\"OpenStreetMap\" Country=\"").append(xmlCountry)
                    .append("\" StyleName=\"ECO\" Version=\"0001\" StyleValue=\"2\" Descript=\"")
                    .append(group).append("\" GasCurveMoudle=\"").append(gasCurveModule).append("\">\n")
                    .append("        <CurveWeight Value=\"4436\" />\n")
                    .append("        <Promote>\n")
                    .append("            <Level0 MinValue=\"20\" MaxValue=\"70\" />\n")
                    .append("            <Level1 MinValue=\"30\" MaxValue=\"70\" />\n")
                    .append("            <Level2 MinValue=\"30\" MaxValue=\"70\" />\n")
                    .append("            <Level3 MinValue=\"30\" MaxValue=\"70\" />\n")
                    .append("            <Level4 MinValue=\"30\" MaxValue=\"70\" />\n")
                    .append("            <MaxDistLevel0 Value=\"5000\" />\n")
                    .append("            <MaxDistLevel1 Value=\"50000\" />\n")
                    .append("            <MaxDistLevel2 Value=\"300000\" />\n")
                    .append("            <MaxDistLevel3 Value=\"2000000\" />\n")
                    .append("        </Promote>\n")
                    .append("        <Heuristic>\n")
                    .append("            <FactorPercent Value=\"105\" />\n")
                    .append("            <PriorityDelta Value=\"0\" />\n")
                    .append("            <HeuristicSpeed Value=\"1.0\" />\n")
                    .append("            <PriorityFactor0 Value=\"0\" />\n")
                    .append("            <PriorityFactor1 Value=\"0\" />\n")
                    .append("            <PriorityFactor2 Value=\"0\" />\n")
                    .append("            <PriorityFactor3 Value=\"0\" />\n")
                    .append("            <PriorityFactor4 Value=\"0\" />\n")
                    .append("            <SpeedFactor0 Value=\"0\" />\n")
                    .append("            <SpeedFactor1 Value=\"0\" />\n")
                    .append("            <SpeedFactor2 Value=\"0\" />\n")
                    .append("            <SpeedFactor3 Value=\"0\" />\n")
                    .append("            <SpeedFactor4 Value=\"0\" />\n")
                    .append("        </Heuristic>\n")
                    .append("        <TurnCost>\n")
                    .append("            <TurnCost0 Value=\"2\" /><TurnCost1 Value=\"4\" /><TurnCost2 Value=\"5\" /><TurnCost3 Value=\"8\" />\n")
                    .append("            <TurnCost4 Value=\"9\" /><TurnCost5 Value=\"10\" /><TurnCost6 Value=\"15\" /><TurnCost7 Value=\"25\" />\n")
                    .append("            <TurnCost8 Value=\"35\" /><TurnCost9 Value=\"34\" /><TurnCost10 Value=\"25\" /><TurnCost11 Value=\"23\" />\n")
                    .append("            <TurnCost12 Value=\"22\" /><TurnCost13 Value=\"20\" /><TurnCost14 Value=\"15\" /><TurnCost15 Value=\"5\" />\n")
                    .append("        </TurnCost>\n")
                    .append("        <RouteMethod Value=\"1024\" />\n")
                    .append("        <RoadUsage>\n")
                    .append("            <RoadUsage0 RoadType=\"*\" SubType=\"*\" Navigable=\"true\" />\n")
                    .append("            <RoadUsage1 RoadType=\"8\" SubType=\"*\" Navigable=\"false\" />\n")
                    .append("            <RoadUsage2 RoadType=\"9\" SubType=\"*\" Navigable=\"false\" />\n")
                    .append("            <RoadUsage3 RoadType=\"D\" SubType=\"*\" Navigable=\"false\" />\n")
                    .append("        </RoadUsage>\n")
                    .append("        <IdleCost Value=\"14.72105\" />\n")
                    .append("        <AcceleratingCost />\n")
                    .append("    </RouteStyle>\n");
            Files.write(dir.resolve(group + "eco_weight.binary"), eco);
            Files.write(dir.resolve(group + "acc_weight.binary"), acc);
        }
        xml.append("</RCMS>\n");
        Files.writeString(dir.resolve("rcm_eco.xml"), xml.toString(), StandardCharsets.US_ASCII);
    }

    /**
     * Writes valid empty {@code Data/traffic_data/} files defaulting to {@link RegionProfile#NAUC}
     * (preserving {@code tmcid_location_info.binary} and {@code event_info.binary} plus DynamicSpeed files).
     */
    public static void writeEmptyTrafficData(Path dataDir) throws IOException {
        writeDynamicSpeedTrafficData(dataDir, RegionProfile.NAUC);
    }

    /**
     * Writes self-hosted {@code Data/traffic_data/} files for {@code profile}:
     * {@code tmcid_location_info.binary}, {@code event_info.binary},
     * {@code global_edge_pattern.binary}, and regional {@code compiler-*.tmdb} pairs.
     */
    public static void writeDynamicSpeedTrafficData(Path dataDir, RegionProfile profile) throws IOException {
        RegionProfile effective = profile != null ? profile : RegionProfile.NAUC;
        Path dir = dataDir.resolve("traffic_data");
        Files.createDirectories(dir);
        // tmcid_location_info.binary: [blobLen=24][tableCount=1][0xffffffff, 0][locCount=1][0xffffffff, bodySize=0]
        ByteBuffer tmc = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN);
        tmc.putInt(24);
        tmc.putInt(1);
        tmc.putInt(0xffffffff);
        tmc.putInt(0);
        tmc.putInt(1);
        tmc.putInt(0xffffffff);
        tmc.putInt(0);
        Files.write(dir.resolve("tmcid_location_info.binary"), tmc.array());

        // event_info.binary: 2048 unmapped 0xFFFF codes + 1 terminator dir entry pointing to EOF
        int headerLen = 8 + 2 * 2048 + 12;
        ByteBuffer ev = ByteBuffer.allocate(headerLen).order(ByteOrder.LITTLE_ENDIAN);
        ev.putInt(2048);
        ev.putInt(1);
        for (int i = 0; i < 2048; i++) {
            ev.putShort((short) 0xffff);
        }
        ev.putInt(0);
        ev.putInt(0);
        ev.putInt(headerLen);
        Files.write(dir.resolve("event_info.binary"), ev.array());

        Files.write(dir.resolve("global_edge_pattern.binary"), TrafficDataBuilder.buildEmptyGlobalEdgePattern());
        byte[] emptySc = TrafficDataBuilder.buildEmptyScTmdb(effective);
        for (String scFileName : TrafficDataBuilder.scDatabaseFileNames(effective)) {
            Files.write(dir.resolve(scFileName), emptySc);
        }
    }

    /** Writes {@code lmore_data/md5manifest.txt} hashing all files in {@code lmoreDir} last. */
    public static void writeMd5Manifest(Path lmoreDir) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(EMPTY_MD5 + "  ./md5manifest.txt");
        try (Stream<Path> walk = Files.walk(lmoreDir)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                String rel = lmoreDir.relativize(p).toString().replace('\\', '/');
                if ("md5manifest.txt".equals(rel)) {
                    continue;
                }
                lines.add(md5HexStream(p) + "  ./" + rel);
            }
        }
        Collections.sort(lines);
        Files.writeString(lmoreDir.resolve("md5manifest.txt"),
                String.join("\n", lines) + "\n", StandardCharsets.US_ASCII);
    }

    /** Streams {@code file} through an 8 KiB buffer to compute lowercase hex MD5 without loading it into heap. */
    public static String md5HexStream(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) >= 0) {
                if (n > 0) {
                    md.update(buf, 0, n);
                }
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute MD5 for " + file, e);
        }
    }
}
