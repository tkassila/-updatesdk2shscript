package com.metait.updatesdk2shscript.service;

import com.metait.updatesdk2shscript.model.SdkToolVersion;
import com.metait.updatesdk2shscript.util.OsHelper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses 'sdk use' script lines and 'sdk l' output using the regular expressions
 * and filtering rules specified in Agents.md.
 */
public class VersionParserService {

    // Regex to match: sdk use <sdktool> <packet> or @call sdk use <sdktool> <packet>
    // e.g. "sdk use java 21.0.5.fx-librca", "call sdk use maven 3.9.6", "@call sdk use java 21.0.2-tem"
    private static final Pattern SDK_USE_PATTERN = Pattern.compile(
            "^\\s*@?(?:call\\s+)?sdk\\s+use\\s+(?<SDKTOOL>[a-zA-Z0-9_-]+)\\s+(?<SDKTOOLPACKET>(?<MAJORVERSION>\\d+).*?)(\\s*$|\\s+[#&]|\\s+rem\\b)",
            Pattern.CASE_INSENSITIVE | Pattern.MULTILINE
    );

    // Regex for non-java tools table entries (e.g. "> * 3.10.1", "* 3.8.3", "4.0.0-rc-7")
    private static final Pattern NON_JAVA_ENTRY_PATTERN = Pattern.compile(
            "(?<INSTALLOPTIONS>[>+*](?:\\s*[>+*])*)?\\s*\\b(?<VERSION>(?<MAJORVERSION>\\d+)[a-zA-Z0-9_.-]*)"
    );

    // Regex for java:
    // Matches vendor column (optional text before first |), then Use column, then Version, then Identifier
    private static final Pattern JAVA_LIST_PATTERN = Pattern.compile(
            "(?m)^[^|]*\\|\\s*(?<INSTALLOPTIONS>[>+*\\s]*?)\\s*\\|\\s+(?<VERSION>(?<MAJORVERSION>\\d+).*?)\\s+\\|\\s+(?<VERSIONPACKAGE>[^\\s|]+)"
    );

    // Regex for explicit .sdkman paths (e.g. /home/user/.sdkman/..., ~/.sdkman/..., $HOME/.sdkman/..., C:/Users/dev/.sdkman/..., %USERPROFILE%/.sdkman/...)
    private static final Pattern SDKMAN_DOTDIR_PATH_PATTERN = Pattern.compile(
            "((?:[a-zA-Z]:[\\\\/]|~|\\$\\{?[A-Za-z_][A-Za-z0-9_]*\\}?|%[A-Za-z_][A-Za-z0-9_]*%|/)[^\\s\"'`:;|&<>()]*?\\.sdkman[\\\\/][^\\s\"'`:;|&<>()]+)",
            Pattern.CASE_INSENSITIVE
    );

    // Regex for $SDKMAN_DIR/... and $SDKMAN_CANDIDATES_DIR/... paths (Unix & Windows env vars)
    private static final Pattern SDKMAN_VAR_PATH_PATTERN = Pattern.compile(
            "((?:\\$\\{?SDKMAN_(?:CANDIDATES_)?DIR\\}?|%SDKMAN_(?:CANDIDATES_)?DIR%)[\\\\/][^\\s\"'`:;|&<>()]+)",
            Pattern.CASE_INSENSITIVE
    );

    // Extracts <tool> and <versionPackage> from .../candidates/<tool>/<versionPackage>(/...)
    private static final Pattern CANDIDATE_SUBPATH_PATTERN = Pattern.compile(
            "(?:^|[\\\\/])candidates[\\\\/]([a-zA-Z0-9_-]+)[\\\\/]([^\\\\/]+)",
            Pattern.CASE_INSENSITIVE
    );

    public static class SdkmanPathMatch {
        private final String line;
        private final int lineNumber;
        private final String rawPath;
        private final Path resolvedPath;
        private final String sdkTool;
        private final String versionPackage;

        public SdkmanPathMatch(String line, int lineNumber, String rawPath, Path resolvedPath, String sdkTool, String versionPackage) {
            this.line = line;
            this.lineNumber = lineNumber;
            this.rawPath = rawPath;
            this.resolvedPath = resolvedPath;
            this.sdkTool = sdkTool;
            this.versionPackage = versionPackage;
        }

        public String getLine() { return line; }
        public int getLineNumber() { return lineNumber; }
        public String getRawPath() { return rawPath; }
        public Path getResolvedPath() { return resolvedPath; }
        public String getSdkTool() { return sdkTool; }
        public String getVersionPackage() { return versionPackage; }
    }

    public static class SdkUseMatch {
        private final String line;
        private final int lineNumber;
        private final String sdkTool;
        private final String versionPackage;
        private final int majorVersion;
        private final String exactVersion;
        private final String grepOption;

        public SdkUseMatch(String line, int lineNumber, String sdkTool, String versionPackage, int majorVersion, String exactVersion, String grepOption) {
            this.line = line;
            this.lineNumber = lineNumber;
            this.sdkTool = sdkTool;
            this.versionPackage = versionPackage;
            this.majorVersion = majorVersion;
            this.exactVersion = exactVersion;
            this.grepOption = grepOption;
        }

        public String getLine() { return line; }
        public int getLineNumber() { return lineNumber; }
        public String getSdkTool() { return sdkTool; }
        public String getVersionPackage() { return versionPackage; }
        public int getMajorVersion() { return majorVersion; }
        public String getExactVersion() { return exactVersion; }
        public String getGrepOption() { return grepOption; }
    }

    /**
     * Finds 'sdk use' lines in script content that are not commented out.
     */
    public List<SdkUseMatch> findSdkUseLines(String content) {
        if (content == null || content.isEmpty()) return Collections.emptyList();
        List<SdkUseMatch> result = new ArrayList<>();

        String[] lines = content.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String rawLine = lines[i];
            String trimmed = rawLine.trim();

            // Ignore shell or batch comment lines
            String lowerTrimmed = trimmed.toLowerCase();
            if (trimmed.startsWith("#") || lowerTrimmed.startsWith("rem ") || lowerTrimmed.startsWith("@rem ") || trimmed.startsWith("::")) {
                continue;
            }

            Matcher matcher = SDK_USE_PATTERN.matcher(rawLine);
            if (matcher.find()) {
                String tool = matcher.group("SDKTOOL");
                String packet = matcher.group("SDKTOOLPACKET");
                String majorStr = matcher.group("MAJORVERSION");

                int major = 0;
                try {
                    major = Integer.parseInt(majorStr);
                } catch (NumberFormatException ignored) {}

                String exactVersion = extractExactVersion(packet);
                String grepOption = "";
                if (packet != null) {
                    String lower = packet.toLowerCase();
                    if (lower.contains("fx")) {
                        grepOption = "fx";
                    } else if (lower.contains("gra")) {
                        grepOption = "gra";
                    }
                }

                result.add(new SdkUseMatch(rawLine, i + 1, tool, packet, major, exactVersion, grepOption));
            }
        }
        return result;
    }

    /**
     * Extracts semantic numeric version e.g. "21.0.5" from "21.0.5.fx-librca" or "3.9.6".
     */
    public String extractExactVersion(String packet) {
        if (packet == null || packet.isEmpty()) return "";
        Matcher m = Pattern.compile("^(\\d+(\\.\\d+)+)").matcher(packet);
        if (m.find()) {
            return m.group(1);
        }
        Matcher singleDigit = Pattern.compile("^(\\d+)").matcher(packet);
        if (singleDigit.find()) {
            return singleDigit.group(1);
        }
        return packet;
    }

    /**
     * Parses output of 'sdk l <tool>'.
     */
    public List<SdkToolVersion> parseSdkListOutput(String sdkTool, String output, String grepOption) {
        if (output == null || output.isEmpty()) return Collections.emptyList();
        List<SdkToolVersion> list = new ArrayList<>();

        if ("java".equalsIgnoreCase(sdkTool)) {
            Matcher m = JAVA_LIST_PATTERN.matcher(output);
            while (m.find()) {
                String options = m.group("INSTALLOPTIONS");
                String version = m.group("VERSION");
                String majorStr = m.group("MAJORVERSION");
                String versionPkg = m.group("VERSIONPACKAGE");

                if (versionPkg == null || versionPkg.trim().isEmpty() || versionPkg.contains("---")) {
                    continue;
                }
                versionPkg = versionPkg.trim();

                // Apply GREPOPTION filtering
                if (grepOption != null && !grepOption.isEmpty()) {
                    if (!versionPkg.toLowerCase().contains(grepOption.toLowerCase())) {
                        continue;
                    }
                }

                int major = 0;
                try {
                    major = Integer.parseInt(majorStr);
                } catch (NumberFormatException ignored) {}

                boolean installed = options != null && (options.contains("+") || options.contains("*"));
                boolean isDefault = options != null && options.contains(">");

                list.add(new SdkToolVersion(sdkTool, versionPkg, version != null ? version.trim() : versionPkg, major, installed, isDefault));
            }
        } else {
            String[] lines = output.split("\\r?\\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("=") || trimmed.startsWith("-")
                        || trimmed.startsWith("All available") || trimmed.startsWith("Available")
                        || trimmed.contains("install a specific version") || trimmed.contains("+ - local version")
                        || trimmed.contains("* - installed") || trimmed.contains("> - currently in use")) {
                    continue;
                }
                Matcher m = NON_JAVA_ENTRY_PATTERN.matcher(line);
                while (m.find()) {
                    String options = m.group("INSTALLOPTIONS");
                    String version = m.group("VERSION");
                    String majorStr = m.group("MAJORVERSION");

                    if (version == null || version.trim().isEmpty()) {
                        continue;
                    }
                    version = version.trim();

                    // Apply GREPOPTION filtering
                    if (grepOption != null && !grepOption.isEmpty()) {
                        if (!version.toLowerCase().contains(grepOption.toLowerCase())) {
                            continue;
                        }
                    }

                    int major = 0;
                    try {
                        major = Integer.parseInt(majorStr);
                    } catch (NumberFormatException ignored) {}

                    boolean installed = options != null && (options.contains("+") || options.contains("*"));
                    boolean isDefault = options != null && options.contains(">");

                    list.add(new SdkToolVersion(sdkTool, version, version, major, installed, isDefault));
                }
            }
        }

        return list;
    }

    /**
     * Scans script content (ignoring comments) for SDKMAN path references such as:
     * - /home/user/.sdkman/candidates/java/21.0.5-tem
     * - $HOME/.sdkman/candidates/maven/3.9.6/bin
     * - ~/.sdkman/bin/sdkman-init.sh
     * - $SDKMAN_DIR/candidates/java/17.0.10-tem
     * - $SDKMAN_CANDIDATES_DIR/java/21.0.5-tem
     * - C:/Users/dev/.sdkman/candidates/java/21.0.5-tem
     * - %USERPROFILE%/.sdkman/candidates/java/21.0.5-tem
     */
    public List<SdkmanPathMatch> findSdkmanPathReferences(String content, Path sdkmanDir) {
        if (content == null || content.isEmpty()) return Collections.emptyList();
        List<SdkmanPathMatch> result = new ArrayList<>();
        String[] lines = content.split("\\r?\\n");

        for (int i = 0; i < lines.length; i++) {
            String rawLine = lines[i];
            String trimmed = rawLine.trim();
            String lowerTrimmed = trimmed.toLowerCase();

            // Ignore shell or batch comment lines
            if (trimmed.isEmpty() || trimmed.startsWith("#") || lowerTrimmed.startsWith("rem ")
                    || lowerTrimmed.startsWith("@rem ") || trimmed.startsWith("::")) {
                continue;
            }

            // Fast pre-check before regex matching
            if (!lowerTrimmed.contains(".sdkman")
                    && !lowerTrimmed.contains("sdkman_dir")
                    && !lowerTrimmed.contains("sdkman_candidates_dir")) {
                continue;
            }

            Set<String> rawPathsOnLine = new LinkedHashSet<>();
            Matcher dotMatcher = SDKMAN_DOTDIR_PATH_PATTERN.matcher(rawLine);
            while (dotMatcher.find()) {
                rawPathsOnLine.add(dotMatcher.group(1));
            }
            Matcher varMatcher = SDKMAN_VAR_PATH_PATTERN.matcher(rawLine);
            while (varMatcher.find()) {
                rawPathsOnLine.add(varMatcher.group(1));
            }

            for (String rawPath : rawPathsOnLine) {
                Path resolved = resolveSdkmanPathReference(rawPath, sdkmanDir);
                if (resolved == null) {
                    continue; // Skip dynamic variable/glob paths (e.g. $HOME/.sdkman/candidates/java/$VER)
                }

                String tool = "sdkman";
                String versionPkg = rawPath;
                Matcher candMatcher = CANDIDATE_SUBPATH_PATTERN.matcher(rawPath);
                if (candMatcher.find()) {
                    tool = candMatcher.group(1).toLowerCase();
                    versionPkg = candMatcher.group(2);
                } else {
                    // Also handle $SDKMAN_CANDIDATES_DIR/<tool>/<version>
                    Matcher candDirMatcher = Pattern.compile(
                            "^(?:\\$\\{?SDKMAN_CANDIDATES_DIR\\}?|%SDKMAN_CANDIDATES_DIR%)[\\\\/]([a-zA-Z0-9_-]+)[\\\\/]([^\\\\/]+)",
                            Pattern.CASE_INSENSITIVE
                    ).matcher(rawPath);
                    if (candDirMatcher.find()) {
                        tool = candDirMatcher.group(1).toLowerCase();
                        versionPkg = candDirMatcher.group(2);
                    }
                }

                result.add(new SdkmanPathMatch(rawLine, i + 1, rawPath, resolved, tool, versionPkg));
            }
        }
        return result;
    }

    /**
     * Returns only SDKMAN path references found in the script that do NOT exist on disk.
     */
    public List<SdkmanPathMatch> findMissingSdkmanPaths(String content, Path sdkmanDir) {
        List<SdkmanPathMatch> missing = new ArrayList<>();
        for (SdkmanPathMatch match : findSdkmanPathReferences(content, sdkmanDir)) {
            if (!Files.exists(match.getResolvedPath())) {
                missing.add(match);
            }
        }
        return missing;
    }

    private Path resolveSdkmanPathReference(String rawPath, Path sdkmanDir) {
        if (rawPath == null || rawPath.trim().isEmpty()) return null;
        String expanded = rawPath.trim();
        String lower = expanded.toLowerCase();

        String sdkDirStr = sdkmanDir != null
                ? sdkmanDir.toAbsolutePath().normalize().toString()
                : Paths.get(System.getProperty("user.home", ""), ".sdkman").toAbsolutePath().normalize().toString();
        String candidatesDirStr = sdkmanDir != null
                ? sdkmanDir.resolve("candidates").toAbsolutePath().normalize().toString()
                : Paths.get(System.getProperty("user.home", ""), ".sdkman", "candidates").toAbsolutePath().normalize().toString();
        String homeStr = System.getProperty("user.home", "");

        if (lower.startsWith("$sdkman_candidates_dir/") || lower.startsWith("$sdkman_candidates_dir\\")) {
            expanded = candidatesDirStr + expanded.substring("$sdkman_candidates_dir".length());
        } else if (lower.startsWith("${sdkman_candidates_dir}/") || lower.startsWith("${sdkman_candidates_dir}\\")) {
            expanded = candidatesDirStr + expanded.substring("${sdkman_candidates_dir}".length());
        } else if (lower.startsWith("%sdkman_candidates_dir%/") || lower.startsWith("%sdkman_candidates_dir%\\")) {
            expanded = candidatesDirStr + expanded.substring("%sdkman_candidates_dir%".length());
        } else if (lower.startsWith("$sdkman_dir/") || lower.startsWith("$sdkman_dir\\")) {
            expanded = sdkDirStr + expanded.substring("$sdkman_dir".length());
        } else if (lower.startsWith("${sdkman_dir}/") || lower.startsWith("${sdkman_dir}\\")) {
            expanded = sdkDirStr + expanded.substring("${sdkman_dir}".length());
        } else if (lower.startsWith("%sdkman_dir%/") || lower.startsWith("%sdkman_dir%\\")) {
            expanded = sdkDirStr + expanded.substring("%sdkman_dir%".length());
        } else if (lower.startsWith("~/.sdkman/") || lower.startsWith("~/.sdkman\\")) {
            expanded = sdkDirStr + expanded.substring("~/.sdkman".length());
        } else if (lower.startsWith("$home/.sdkman/") || lower.startsWith("$home\\.sdkman\\")) {
            expanded = sdkDirStr + expanded.substring("$home/.sdkman".length());
        } else if (lower.startsWith("${home}/.sdkman/") || lower.startsWith("${home}\\.sdkman\\")) {
            expanded = sdkDirStr + expanded.substring("${home}/.sdkman".length());
        } else if (lower.startsWith("%userprofile%\\.sdkman\\") || lower.startsWith("%userprofile%/.sdkman/")) {
            expanded = sdkDirStr + expanded.substring("%userprofile%\\.sdkman".length());
        } else if (lower.startsWith("%home%\\.sdkman\\") || lower.startsWith("%home%/.sdkman/")) {
            expanded = sdkDirStr + expanded.substring("%home%\\.sdkman".length());
        } else if (!homeStr.isEmpty()) {
            if (expanded.startsWith("~/")) {
                expanded = homeStr + expanded.substring(1);
            } else if (lower.startsWith("$home/")) {
                expanded = homeStr + expanded.substring(5);
            } else if (lower.startsWith("${home}/")) {
                expanded = homeStr + expanded.substring(7);
            } else if (lower.startsWith("%userprofile%\\") || lower.startsWith("%userprofile%/")) {
                expanded = homeStr + expanded.substring("%userprofile%".length());
            } else if (lower.startsWith("%home%\\") || lower.startsWith("%home%/")) {
                expanded = homeStr + expanded.substring("%home%".length());
            }
        }

        // Skip unresolved dynamic variables or wildcards (e.g. $VER, %VER%, *)
        if (expanded.contains("$") || expanded.contains("%") || expanded.contains("*")
                || expanded.contains("?") || expanded.contains("{") || expanded.contains("}")) {
            return null;
        }

        if (!OsHelper.isWindows() && expanded.contains("\\") && !expanded.matches("^[a-zA-Z]:\\\\.*")) {
            expanded = expanded.replace('\\', '/');
        }

        try {
            return Paths.get(expanded).normalize();
        } catch (Exception e) {
            return null;
        }
    }
}
