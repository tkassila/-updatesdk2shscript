package com.metait.updatesdk2shscript.service;

import com.metait.updatesdk2shscript.model.FlutterJdkEntry;
import com.metait.updatesdk2shscript.model.SdkToolVersion;
import com.metait.updatesdk2shscript.util.OsHelper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Discovers Flutter projects, inspects 'fvm flutter config --list' jdk-dir settings,
 * selects the best installed replacement JDK from SDKMAN (same major version, preferably newer
 * and without 'fx'), and applies 'fvm flutter config --jdk-dir=<full-path>'.
 */
public class FlutterJdkService {

    private static final Pattern JDK_DIR_LINE_PATTERN = Pattern.compile(
            "^\\s*jdk-dir\\s*:\\s*(.+)$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LEADING_MAJOR_PATTERN = Pattern.compile("^(\\d+)");

    private static final Set<String> SKIP_DIRS = Set.of(
            ".git", ".dart_tool", ".gradle", ".idea", ".symlinks", ".pub-cache",
            "build", "node_modules", "target", "pods", ".fvm", "ephemeral"
    );

    /**
     * Resolves the fvm executable path if installed on this machine.
     */
    public Optional<String> resolveFvmCommand() {
        if (OsHelper.isWindows()) {
            if (OsHelper.isCommandAvailable("fvm.bat")) return Optional.of("fvm.bat");
            if (OsHelper.isCommandAvailable("fvm.exe")) return Optional.of("fvm.exe");
            if (OsHelper.isCommandAvailable("fvm")) return Optional.of("fvm");
            String home = System.getProperty("user.home", "");
            String localAppData = System.getenv("LOCALAPPDATA");
            List<Path> winCandidates = new ArrayList<>();
            winCandidates.add(Paths.get(home, "fvm", "bin", "fvm.bat"));
            winCandidates.add(Paths.get(home, "fvm", "bin", "fvm.exe"));
            if (localAppData != null && !localAppData.isEmpty()) {
                winCandidates.add(Paths.get(localAppData, "Pub", "Cache", "bin", "fvm.bat"));
            }
            for (Path p : winCandidates) {
                if (Files.isRegularFile(p)) return Optional.of(p.toAbsolutePath().toString());
            }
            return Optional.empty();
        } else {
            if (OsHelper.isCommandAvailable("fvm")) return Optional.of("fvm");
            String home = System.getProperty("user.home", "");
            List<Path> unixCandidates = List.of(
                    Paths.get(home, "fvm", "bin", "fvm"),
                    Paths.get(home, ".pub-cache", "bin", "fvm"),
                    Paths.get("/usr/local/bin/fvm")
            );
            for (Path p : unixCandidates) {
                if (Files.isRegularFile(p) && Files.isExecutable(p)) {
                    return Optional.of(p.toAbsolutePath().toString());
                }
            }
            return Optional.empty();
        }
    }

    public boolean isFvmAvailable() {
        return resolveFvmCommand().isPresent();
    }

    /**
     * Scans root directories recursively for Flutter projects (directories with pubspec.yaml referencing flutter
     * or .fvmrc / .fvm/fvm_config.json).
     */
    public List<Path> findFlutterProjects(List<Path> rootDirs) {
        if (rootDirs == null || rootDirs.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Path, Path> found = new LinkedHashMap<>();
        for (Path root : rootDirs) {
            if (root == null || !Files.isDirectory(root)) continue;
            try {
                Files.walkFileTree(root, new SimpleFileVisitor<>() {
                    @Override
                    public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                        String name = dir.getFileName() != null ? dir.getFileName().toString().toLowerCase() : "";
                        if (!dir.equals(root) && (SKIP_DIRS.contains(name) || (name.startsWith(".") && !name.equals(".")))) {
                            return FileVisitResult.SKIP_SUBTREE;
                        }
                        if (isFlutterProjectDir(dir)) {
                            Path norm = dir.toAbsolutePath().normalize();
                            found.put(norm, norm);
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException exc) {
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException ignored) {}
        }

        List<Path> result = new ArrayList<>(found.values());
        result.sort(Comparator.comparing(
                p -> p.getFileName() != null ? p.getFileName().toString() : p.toString(),
                String.CASE_INSENSITIVE_ORDER
        ));
        return result;
    }

    public boolean isFlutterProjectDir(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) return false;
        if (Files.isRegularFile(dir.resolve(".fvmrc"))
                || Files.isRegularFile(dir.resolve(".fvm").resolve("fvm_config.json"))) {
            return true;
        }
        Path pubspec = dir.resolve("pubspec.yaml");
        if (Files.isRegularFile(pubspec)) {
            try {
                if (Files.size(pubspec) <= 512 * 1024) {
                    String content = Files.readString(pubspec, StandardCharsets.UTF_8);
                    if (content.contains("sdk: flutter") || content.matches("(?s).*\\bflutter\\s*:.*")) {
                        return true;
                    }
                }
            } catch (IOException ignored) {}
        }
        return false;
    }

    /**
     * Parses the 'jdk-dir: <path>' line from 'fvm flutter config --list' output.
     */
    public Optional<String> parseJdkDirFromConfigOutput(String output) {
        if (output == null || output.isEmpty()) return Optional.empty();
        for (String line : output.split("\\r?\\n")) {
            Matcher m = JDK_DIR_LINE_PATTERN.matcher(line);
            if (m.find()) {
                String value = m.group(1).trim();
                if (value.isEmpty()
                        || value.equalsIgnoreCase("(Not set)")
                        || value.toLowerCase().startsWith("(not set)")
                        || value.toLowerCase().startsWith("(unavailable)")) {
                    return Optional.empty();
                }
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    /**
     * Runs 'fvm flutter config --list' inside the given working directory.
     */
    public String runFvmFlutterConfigList(Path workingDir) throws IOException, InterruptedException {
        return runFvmFlutterCommand(workingDir, "config", "--list");
    }

    /**
     * Sets the new JDK directory via 'fvm flutter config --jdk-dir=<full-path>' in the given working directory.
     */
    public String setFlutterJdkDir(Path workingDir, Path newJdkDir) throws IOException, InterruptedException {
        if (newJdkDir == null) {
            throw new IllegalArgumentException("Uusi JDK-polku ei voi olla tyhjä.");
        }
        String fullPath = newJdkDir.toAbsolutePath().normalize().toString();
        return runFvmFlutterCommand(workingDir, "config", "--jdk-dir=" + fullPath);
    }

    private String runFvmFlutterCommand(Path workingDir, String... flutterArgs) throws IOException, InterruptedException {
        String fvmCmd = resolveFvmCommand().orElse("fvm");
        List<String> command = new ArrayList<>();
        if (OsHelper.isWindows()) {
            command.add("cmd.exe");
            command.add("/c");
            command.add(fvmCmd);
        } else {
            command.add(fvmCmd);
        }
        command.add("flutter");
        Collections.addAll(command, flutterArgs);

        ProcessBuilder pb = new ProcessBuilder(command);
        if (workingDir != null && Files.isDirectory(workingDir)) {
            pb.directory(workingDir.toFile());
        }
        pb.redirectErrorStream(true);

        Process process = pb.start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }

        boolean finished = process.waitFor(45, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            throw new IOException("Komento aikakatkaistiin: " + String.join(" ", command));
        }

        int exitCode = process.exitValue();
        if (exitCode != 0 && output.isEmpty()) {
            throw new IOException("Komento epäonnistui (exit code " + exitCode + "): " + String.join(" ", command));
        }
        return output.toString();
    }

    /**
     * Extracts the last path component (version folder name) from a jdk-dir path,
     * supporting both Unix '/' and Windows '\' separators.
     */
    public String extractVersionPackageFromJdkDir(String jdkDirPath) {
        if (jdkDirPath == null || jdkDirPath.trim().isEmpty()) return "";
        String cleaned = jdkDirPath.trim();
        while (cleaned.endsWith("/") || cleaned.endsWith("\\")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        int lastSlash = Math.max(cleaned.lastIndexOf('/'), cleaned.lastIndexOf('\\'));
        return lastSlash >= 0 ? cleaned.substring(lastSlash + 1) : cleaned;
    }

    /**
     * Extracts the leading Java major version integer (e.g. 21 from "21.0.5.fx-librca", 17 from "17.0.12-tem", 8 from "8.0.514").
     */
    public int extractMajorVersion(String versionPackage) {
        if (versionPackage == null || versionPackage.trim().isEmpty()) return 0;
        Matcher m = LEADING_MAJOR_PATTERN.matcher(versionPackage.trim());
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    /**
     * Selects the best locally installed replacement JDK in SDKMAN for a broken jdk-dir path:
     * 1. Must share the same MAJORVERSION as the old broken JDK path.
     * 2. Strongly prefers newer (or equal) version without 'fx' in the package name.
     * 3. Falls back to newer version with 'fx', then highest non-'fx' of same major, then any same major.
     */
    public Optional<Path> findBestReplacementJdk(String brokenJdkDirPath, SdkmanService sdkmanService) {
        if (brokenJdkDirPath == null || brokenJdkDirPath.trim().isEmpty() || sdkmanService == null) {
            return Optional.empty();
        }
        String oldPkg = extractVersionPackageFromJdkDir(brokenJdkDirPath);
        int targetMajor = extractMajorVersion(oldPkg);
        if (targetMajor <= 0) {
            return Optional.empty();
        }
        String oldExact = VersionComparator.extractExactVersion(oldPkg);

        List<String> installedJava = sdkmanService.getInstalledVersions("java");
        List<String> sameMajor = new ArrayList<>();
        for (String pkg : installedJava) {
            if (extractMajorVersion(pkg) == targetMajor && sdkmanService.isVersionInstalled("java", pkg)) {
                sameMajor.add(pkg);
            }
        }
        if (sameMajor.isEmpty()) {
            return Optional.empty();
        }

        sameMajor.sort((a, b) -> {
            int tierA = replacementTier(a, oldExact);
            int tierB = replacementTier(b, oldExact);
            if (tierA != tierB) {
                return Integer.compare(tierA, tierB);
            }
            // Within same tier, prefer higher semantic version
            int cmpVer = SdkToolVersion.compareVersionStrings(
                    VersionComparator.extractExactVersion(b),
                    VersionComparator.extractExactVersion(a)
            );
            if (cmpVer != 0) {
                return cmpVer;
            }
            // Tie-breaker: prefer standard JDK over GraalVM
            boolean graalA = a.toLowerCase().contains("gra");
            boolean graalB = b.toLowerCase().contains("gra");
            if (graalA != graalB) {
                return graalA ? 1 : -1;
            }
            return b.compareToIgnoreCase(a);
        });

        String bestPkg = sameMajor.get(0);
        Path bestPath = sdkmanService.getCandidatesDir().resolve("java").resolve(bestPkg).toAbsolutePath().normalize();
        return Files.isDirectory(bestPath) ? Optional.of(bestPath) : Optional.empty();
    }

    /**
     * Finds a better locally installed SDKMAN JDK replacement for an existing jdk-dir path:
     * returns a replacement if there is a same-major installed JDK that is either:
     * - a newer semantic version (preferring non-'fx'), OR
     * - a non-'fx' version when the current jdk-dir uses an 'fx' package.
     */
    public Optional<Path> findBetterReplacementForExistingJdk(String currentJdkDirPath, SdkmanService sdkmanService) {
        Optional<Path> bestOpt = findBestReplacementJdk(currentJdkDirPath, sdkmanService);
        if (bestOpt.isEmpty()) {
            return Optional.empty();
        }
        String oldPkg = extractVersionPackageFromJdkDir(currentJdkDirPath);
        Path bestPath = bestOpt.get();
        String bestPkg = bestPath.getFileName() != null ? bestPath.getFileName().toString() : "";
        if (bestPkg.isEmpty() || bestPkg.equalsIgnoreCase(oldPkg)) {
            return Optional.empty();
        }

        boolean oldHasFx = oldPkg.toLowerCase().contains("fx");
        boolean bestHasFx = bestPkg.toLowerCase().contains("fx");
        int verCmp = SdkToolVersion.compareVersionStrings(
                VersionComparator.extractExactVersion(bestPkg),
                VersionComparator.extractExactVersion(oldPkg)
        );

        boolean isNewer = verCmp > 0;
        boolean switchesOffFx = oldHasFx && !bestHasFx;
        return (isNewer || switchesOffFx) ? Optional.of(bestPath) : Optional.empty();
    }

    private int replacementTier(String candidatePkg, String oldExact) {
        boolean hasFx = candidatePkg.toLowerCase().contains("fx");
        String candExact = VersionComparator.extractExactVersion(candidatePkg);
        int cmp = (oldExact == null || oldExact.isEmpty())
                ? 1
                : SdkToolVersion.compareVersionStrings(candExact, oldExact);

        if (!hasFx && cmp >= 0) return 1; // Best: same major, newer (or equal), NO 'fx'
        if (hasFx && cmp > 0) return 2;   // Newer, with 'fx'
        if (!hasFx) return 3;             // Older, NO 'fx'
        return 4;                         // Older/equal, with 'fx'
    }

    /**
     * Inspects a single Flutter project directory using 'fvm flutter config --list'
     * and returns a FlutterJdkEntry for every inspected project (even if jdk-dir is not set).
     */
    public Optional<FlutterJdkEntry> inspectProject(String projectName, Path projectDir, SdkmanService sdkmanService)
            throws IOException, InterruptedException {
        String output = runFvmFlutterConfigList(projectDir);
        Optional<String> jdkDirOpt = parseJdkDirFromConfigOutput(output);
        if (jdkDirOpt.isEmpty()) {
            return Optional.of(new FlutterJdkEntry(
                    projectName,
                    projectDir,
                    "(Not set)",
                    true,
                    0,
                    null,
                    null
            ));
        }
        String jdkDirStr = jdkDirOpt.get();
        boolean exists = false;
        try {
            exists = Files.isDirectory(Paths.get(jdkDirStr));
        } catch (Exception ignored) {}

        String oldPkg = extractVersionPackageFromJdkDir(jdkDirStr);
        int major = extractMajorVersion(oldPkg);

        Path replacementPath = null;
        String replacementPkg = null;
        if (sdkmanService != null) {
            Optional<Path> repl = exists
                    ? findBetterReplacementForExistingJdk(jdkDirStr, sdkmanService)
                    : findBestReplacementJdk(jdkDirStr, sdkmanService);
            if (repl.isPresent()) {
                replacementPath = repl.get();
                replacementPkg = replacementPath.getFileName() != null
                        ? replacementPath.getFileName().toString()
                        : replacementPath.toString();
            }
        }

        return Optional.of(new FlutterJdkEntry(
                projectName,
                projectDir,
                jdkDirStr,
                exists,
                major,
                replacementPath,
                replacementPkg
        ));
    }
}
