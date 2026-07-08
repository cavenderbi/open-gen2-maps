package org.opensyncmaps.compiler.card;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/**
 * Classifies and merges donor SD card proprietary directories ({@code Nuance}, {@code Gracenote},
 * {@code Data/junction}, {@code Data/Landmark}, etc.) with compiled map outputs and generates a
 * fresh target-specific {@code SdCard.key}.
 */
public final class DonorCardMerger {
    public static final List<String> REQUIRED_DONOR_PATHS = List.of(
            "Gracenote",
            "Nuance",
            "Data/ac",
            "Data/tmdb",
            "Data/traffic_data",
            "Data/junction",
            "Data/Landmark",
            "Data/WCities_Images");

    public static final List<String> OPTIONAL_DONOR_PATHS = List.of("Data/Images");

    public static final List<String> COMPILED_PATHS = List.of(
            "Data/lmore_data",
            "Data/minimap",
            "Data/shortcut_weight",
            "Version.txt",
            "part_no.txt");

    public static final class MergeOptions {
        public Path donorRoot;
        public Path compiledRoot;
        public Path targetRoot;
        public long targetCidSerial;
        public boolean keepCompiledAc = false;
        public boolean keepCompiledPoi = false;
    }

    public record MergeResult(
            List<String> copiedFromDonor,
            List<String> copiedFromCompiled,
            List<String> missingRequired,
            List<String> missingOptional,
            long generatedSdCardKeyForCidSerial) {}

    private DonorCardMerger() {}

    public static MergeResult merge(MergeOptions opts) throws IOException {
        if (opts.targetRoot == null) {
            throw new IllegalArgumentException("targetRoot must not be null");
        }
        if (opts.donorRoot == null || !Files.isDirectory(opts.donorRoot)) {
            throw new IllegalArgumentException("donorRoot directory does not exist: " + opts.donorRoot);
        }
        if (opts.compiledRoot == null || !Files.isDirectory(opts.compiledRoot)) {
            throw new IllegalArgumentException("compiledRoot directory does not exist: " + opts.compiledRoot);
        }
        if (opts.targetCidSerial == 0L) {
            throw new IllegalArgumentException(
                    "targetCidSerial must not be zero; SdCard.key must be generated for target card PSN");
        }

        Files.createDirectories(opts.targetRoot);
        List<String> copiedDonor = new ArrayList<>();
        List<String> copiedCompiled = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        List<String> missingOptional = new ArrayList<>();

        for (String rel : REQUIRED_DONOR_PATHS) {
            if (opts.keepCompiledAc && "Data/ac".equals(rel)
                    && Files.exists(opts.compiledRoot.resolve("Data/ac/ac.bin"))) {
                copyRecursively(opts.compiledRoot.resolve(rel), opts.targetRoot.resolve(rel));
                copiedCompiled.add(rel);
                continue;
            }
            if (opts.keepCompiledPoi && "Data/tmdb".equals(rel)
                    && Files.isDirectory(opts.compiledRoot.resolve("Data/tmdb"))) {
                copyRecursively(opts.compiledRoot.resolve(rel), opts.targetRoot.resolve(rel));
                copiedCompiled.add(rel);
                continue;
            }
            Path src = resolveDonorPathCaseAware(opts.donorRoot, rel);
            if (src == null) {
                missingRequired.add(rel);
                continue;
            }
            copyRecursively(src, opts.targetRoot.resolve(rel));
            copiedDonor.add(rel);
        }

        for (String rel : OPTIONAL_DONOR_PATHS) {
            Path src = resolveDonorPathCaseAware(opts.donorRoot, rel);
            if (src == null) {
                missingOptional.add(rel);
                continue;
            }
            copyRecursively(src, opts.targetRoot.resolve(rel));
            copiedDonor.add(rel);
        }

        for (String rel : COMPILED_PATHS) {
            Path src = opts.compiledRoot.resolve(rel);
            if (!Files.exists(src)) {
                throw new IOException("Compiled package is missing required path: " + rel);
            }
            copyRecursively(src, opts.targetRoot.resolve(rel));
            copiedCompiled.add(rel);
        }
        Path dontIndex = opts.compiledRoot.resolve("DONTINDX.MSA");
        if (Files.exists(dontIndex)) {
            copyRecursively(dontIndex, opts.targetRoot.resolve("DONTINDX.MSA"));
            copiedCompiled.add("DONTINDX.MSA");
        }

        byte[] key = SyncCardPackager.generateSdCardKey(opts.targetCidSerial);
        Files.write(opts.targetRoot.resolve("SdCard.key"), key);

        if (!missingRequired.isEmpty()) {
            throw new IOException("Donor card is missing required paths: " + missingRequired);
        }
        return new MergeResult(
                copiedDonor, copiedCompiled, missingRequired, missingOptional, opts.targetCidSerial);
    }

    private static Path resolveDonorPathCaseAware(Path donorRoot, String rel) {
        Path exact = donorRoot.resolve(rel);
        if (Files.exists(exact)) {
            return exact;
        }
        Path cur = donorRoot;
        for (String segment : rel.split("/")) {
            Path direct = cur.resolve(segment);
            if (Files.exists(direct)) {
                cur = direct;
                continue;
            }
            Path matched = null;
            if (Files.isDirectory(cur)) {
                try (var stream = Files.list(cur)) {
                    for (Path child : stream.toList()) {
                        if (child.getFileName().toString().equalsIgnoreCase(segment)) {
                            matched = child;
                            break;
                        }
                    }
                } catch (IOException ignored) {
                    return null;
                }
            }
            if (matched == null) {
                return null;
            }
            cur = matched;
        }
        return Files.exists(cur) ? cur : null;
    }

    private static void copyRecursively(Path src, Path dst) throws IOException {
        if (!Files.isDirectory(src)) {
            Files.createDirectories(dst.getParent());
            copyFile(src, dst);
            return;
        }
        Files.walkFileTree(src, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(dst.resolve(src.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Path targetFile = dst.resolve(src.relativize(file).toString());
                copyFile(file, targetFile);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void copyFile(Path src, Path dst) throws IOException {
        try {
            Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        } catch (UnsupportedOperationException | IOException ex) {
            // Filesystems such as exFAT may reject certain POSIX/attribute copy flags; fall back cleanly.
            Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
