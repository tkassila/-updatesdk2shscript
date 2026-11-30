package com.metait.updatesdk2shscript.service;

import com.metait.updatesdk2shscript.model.SdkToolVersion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses 'sdk use' script lines and 'sdk l' output using the regular expressions
 * and filtering rules specified in Agents.md.
 */
public class VersionParserService {

    // Regex to match: sdk use <sdktool> <packet> or call sdk use <sdktool> <packet>
    // e.g. "sdk use java 21.0.5.fx-librca", "call sdk use maven 3.9.6", etc.
    private static final Pattern SDK_USE_PATTERN = Pattern.compile(
            "^\\s*(?:call\\s+)?sdk\\s+use\\s+(?<SDKTOOL>[a-zA-Z0-9_-]+)\\s+(?<SDKTOOLPACKET>(?<MAJORVERSION>\\d+).*?)(\\s*$|\\s+[#&]|\\s+rem\\b)",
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
            if (trimmed.startsWith("#") || trimmed.toLowerCase().startsWith("rem ") || trimmed.toLowerCase().startsWith("::")) {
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
}
