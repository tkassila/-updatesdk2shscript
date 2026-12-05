package com.metait.updatesdk2shscript.service;

import com.metait.updatesdk2shscript.model.ScriptItem;
import com.metait.updatesdk2shscript.util.OsHelper;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scans directories recursively for scripts and shortcuts (.desktop, .sh, .bat, .cmd),
 * resolving referenced scripts from content.
 */
public class ScriptScanService {

    // Regex to detect paths or file names ending with .sh, .bash, .bat, .cmd, .jsh, .js in file contents
    // Supports Unix ($HOME/, ~/) and Windows (%~dp0, %USERPROFILE%\, C:\) path forms
    private static final Pattern SCRIPT_REF_PATTERN = Pattern.compile(
            "((?:\\$\\{?[A-Za-z_][A-Za-z0-9_]*\\}?[/\\\\]|%~dp0[/\\\\]?|%[A-Za-z_][A-Za-z0-9_]*%[/\\\\])?(?:[a-zA-Z0-9_./~+@:-]|\\\\[^\\r\\n\\t\"'])+\\.(?:sh|bash|bat|cmd|jsh|js))",
            Pattern.CASE_INSENSITIVE
    );

    // Regex to detect quoted script paths (which may include spaces), e.g. "/home/user/my app/run.sh"
    private static final Pattern QUOTED_SCRIPT_REF_PATTERN = Pattern.compile(
            "[\"']([^\"'\\r\\n]+?\\.(?:sh|bash|bat|cmd|jsh|js))[\"']",
            Pattern.CASE_INSENSITIVE
    );

    // Regex for .desktop Exec line: Exec=...
    private static final Pattern EXEC_LINE_PATTERN = Pattern.compile(
            "^Exec\\s*=\\s*(.+)$",
            Pattern.CASE_INSENSITIVE
    );

    // Regex for .desktop Path line: Path=...
    private static final Pattern PATH_LINE_PATTERN = Pattern.compile(
            "^Path\\s*=\\s*(.+)$",
            Pattern.CASE_INSENSITIVE
    );

    /**
     * Scans multiple root directories and their subdirectories, combining results without duplicates.
     */
    public List<ScriptItem> scanDirectories(List<Path> rootDirs) {
        if (rootDirs == null || rootDirs.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Path, ScriptItem> combinedMap = new LinkedHashMap<>();
        for (Path rootDir : rootDirs) {
            try {
                for (ScriptItem item : scanDirectory(rootDir)) {
                    Path key = item.getPath();
                    ScriptItem existing = combinedMap.get(key);
                    if (existing == null) {
                        combinedMap.put(key, item);
                    } else {
                        for (Path ref : item.getReferencedFromList()) {
                            existing.addReferencedFrom(ref);
                        }
                    }
                }
            } catch (IOException ignored) {}
        }
        List<ScriptItem> sorted = new ArrayList<>(combinedMap.values());
        sorted.sort(Comparator.comparing(ScriptItem::getDisplayName, String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    public List<ScriptItem> scanDirectory(Path rootDir) throws IOException {
        if (rootDir == null || !Files.isDirectory(rootDir)) {
            return Collections.emptyList();
        }

        Map<Path, ScriptItem> itemMap = new LinkedHashMap<>();
        Set<Path> visitedFiles = new LinkedHashSet<>();

        Files.walkFileTree(rootDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                String name = dir.getFileName() != null ? dir.getFileName().toString() : "";
                if (name.startsWith(".") && !name.equals(".")) {
                    return FileVisitResult.SKIP_SUBTREE; // Skip hidden dirs like .git, .mvn
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (isTargetScriptFile(file)) {
                    visitedFiles.add(file.toAbsolutePath().normalize());
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                return FileVisitResult.CONTINUE;
            }
        });

        // 1. Add primary files found directly in directories
        for (Path file : visitedFiles) {
            Path targetScript = resolveShortcutTarget(file);
            ScriptItem primaryItem = new ScriptItem(file, targetScript, false);
            itemMap.put(file.toAbsolutePath().normalize(), primaryItem);
        }

        // 2. Discover and track referenced scripts
        for (Path file : visitedFiles) {
            Path targetScript = resolveShortcutTarget(file);

            if (targetScript != null && !targetScript.equals(file) && Files.isRegularFile(targetScript)) {
                Path normTarget = targetScript.toAbsolutePath().normalize();
                ScriptItem targetItem = itemMap.get(normTarget);
                if (targetItem == null) {
                    targetItem = new ScriptItem(targetScript, targetScript, true, file);
                    itemMap.put(normTarget, targetItem);
                } else {
                    targetItem.addReferencedFrom(file);
                }

                List<Path> targetReferenced = findReferencedScripts(targetScript);
                for (Path refPath : targetReferenced) {
                    if (Files.isRegularFile(refPath)) {
                        Path normRef = refPath.toAbsolutePath().normalize();
                        ScriptItem refItem = itemMap.get(normRef);
                        if (refItem == null) {
                            refItem = new ScriptItem(refPath, refPath, true, targetScript);
                            itemMap.put(normRef, refItem);
                        } else {
                            refItem.addReferencedFrom(targetScript);
                        }
                    }
                }
            }

            List<Path> referenced = findReferencedScripts(file);
            for (Path refPath : referenced) {
                if (Files.isRegularFile(refPath)) {
                    Path normRef = refPath.toAbsolutePath().normalize();
                    ScriptItem refItem = itemMap.get(normRef);
                    if (refItem == null) {
                        refItem = new ScriptItem(refPath, refPath, true, file);
                        itemMap.put(normRef, refItem);
                    } else {
                        refItem.addReferencedFrom(file);
                    }
                }
            }
        }

        List<ScriptItem> sorted = new ArrayList<>(itemMap.values());
        sorted.sort(Comparator.comparing(ScriptItem::getDisplayName, String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    public boolean isTargetScriptFile(Path path) {
        if (path == null || path.getFileName() == null) return false;
        String name = path.getFileName().toString().toLowerCase();
        if (OsHelper.isWindows()) {
            return name.endsWith(".bat") || name.endsWith(".cmd") || name.endsWith(".sh") || name.endsWith(".bash")
                    || name.endsWith(".lnk") || name.endsWith(".url");
        } else {
            return name.endsWith(".sh") || name.endsWith(".bash") || name.endsWith(".desktop")
                    || name.endsWith(".bat") || name.endsWith(".cmd")
                    || name.endsWith(".lnk") || name.endsWith(".url");
        }
    }

    /**
     * Resolves shortcut files (.desktop, .url, .lnk) to their target script path.
     */
    public Path resolveShortcutTarget(Path file) {
        if (file == null || file.getFileName() == null) return file;
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".desktop")) {
            return resolveDesktopTarget(file);
        } else if (name.endsWith(".url")) {
            return resolveUrlTarget(file);
        } else if (name.endsWith(".lnk")) {
            return resolveLnkTarget(file);
        }
        return file;
    }

    /**
     * Parses Windows Internet Shortcut (.url) files to find target script path.
     */
    public Path resolveUrlTarget(Path file) {
        if (file == null || !file.getFileName().toString().toLowerCase().endsWith(".url")) {
            return file;
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.toLowerCase().startsWith("url=")) {
                    String urlVal = trimmed.substring(4).trim();
                    if (urlVal.toLowerCase().startsWith("file:///")) {
                        urlVal = urlVal.substring(8);
                    } else if (urlVal.toLowerCase().startsWith("file://localhost/")) {
                        urlVal = urlVal.substring(17);
                    } else if (urlVal.toLowerCase().startsWith("file://")) {
                        urlVal = urlVal.substring(7);
                    }
                    try {
                        urlVal = java.net.URLDecoder.decode(urlVal, StandardCharsets.UTF_8);
                    } catch (Exception ignored) {}
                    if (urlVal.matches("^/[a-zA-Z]:.*")) {
                        urlVal = urlVal.substring(1);
                    }
                    Path resolved = resolvePath(file.getParent(), urlVal);
                    if (resolved != null && Files.isRegularFile(resolved)) {
                        return resolved;
                    }
                }
            }
        } catch (Exception ignored) {}
        return file;
    }

    /**
     * Parses Windows Shell Link (.lnk) files to extract target script path.
     */
    public Path resolveLnkTarget(Path file) {
        if (file == null || !file.getFileName().toString().toLowerCase().endsWith(".lnk")) {
            return file;
        }
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > 2 * 1024 * 1024) {
                return file;
            }
            byte[] bytes = Files.readAllBytes(file);

            Pattern p = Pattern.compile("([a-zA-Z]:\\\\[^\\x00-\\x1f\"<>|?*]+?\\.(?:bat|cmd|sh|bash|jsh|js)|/[^\\x00-\\x1f\"<>|?*]+?\\.(?:bat|cmd|sh|bash|jsh|js)|(?:\\.{1,2}[\\\\/])?[a-zA-Z0-9_ -]+(?:[\\\\/][a-zA-Z0-9_ -]+)*\\.(?:bat|cmd|sh|bash|jsh|js))", Pattern.CASE_INSENSITIVE);

            // 1. Try ISO-8859-1 (raw ascii)
            String ascii = new String(bytes, StandardCharsets.ISO_8859_1);
            Matcher m = p.matcher(ascii);
            while (m.find()) {
                Path resolved = resolvePath(file.getParent(), m.group(1));
                if (resolved != null && Files.isRegularFile(resolved)) {
                    return resolved;
                }
            }

            // 2. Try UTF-16LE
            String utf16 = new String(bytes, StandardCharsets.UTF_16LE);
            m = p.matcher(utf16);
            while (m.find()) {
                Path resolved = resolvePath(file.getParent(), m.group(1));
                if (resolved != null && Files.isRegularFile(resolved)) {
                    return resolved;
                }
            }

            // 3. Fallback on Windows: PowerShell WScript.Shell
            if (OsHelper.isWindows()) {
                try {
                    ProcessBuilder pb = new ProcessBuilder(
                            "powershell", "-NoProfile", "-Command",
                            "$sh = New-Object -ComObject WScript.Shell; $sc = $sh.CreateShortcut('" + file.toAbsolutePath().toString().replace("'", "''") + "'); Write-Output $sc.TargetPath"
                    );
                    pb.redirectErrorStream(true);
                    Process process = pb.start();
                    try (BufferedReader reader = new BufferedReader(new java.io.InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                        String line = reader.readLine();
                        if (line != null && !line.trim().isEmpty()) {
                            Path resolved = Paths.get(line.trim());
                            if (Files.isRegularFile(resolved)) {
                                return resolved.normalize();
                            }
                        }
                    }
                    process.waitFor();
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        return file;
    }

    /**
     * If file is a .desktop file, reads Exec= (and optional Path=) lines and resolves script path.
     */
    public Path resolveDesktopTarget(Path file) {
        if (file == null || file.getFileName() == null
                || !file.getFileName().toString().toLowerCase().endsWith(".desktop")) {
            return file;
        }

        try {
            String fullContent = Files.readString(file, StandardCharsets.UTF_8);
            Path workingDir = extractDesktopWorkingDir(file.getParent(), fullContent);
            for (String rawLine : fullContent.split("\\R")) {
                Matcher m = EXEC_LINE_PATTERN.matcher(rawLine.trim());
                if (m.find()) {
                    List<Path> refs = findReferencedScriptsInLine(file, workingDir, rawLine);
                    if (!refs.isEmpty()) {
                        return refs.get(0);
                    }
                }
            }
        } catch (Exception ignored) {}
        return file;
    }

    /**
     * Extracts Path=... working directory from .desktop file content, if present.
     */
    private Path extractDesktopWorkingDir(Path parentDir, String fullContent) {
        if (fullContent == null || fullContent.isEmpty()) return null;
        for (String line : fullContent.split("\\R")) {
            Matcher m = PATH_LINE_PATTERN.matcher(line.trim());
            if (m.find()) {
                String pathVal = stripSurroundingQuotes(m.group(1).trim());
                Path resolved = resolveExistingOrNormalizedPath(parentDir, null, pathVal, false);
                if (resolved != null && Files.isDirectory(resolved)) {
                    return resolved;
                }
            }
        }
        return null;
    }

    /**
     * Inspects content of a script or text file to find referenced .sh, .bash, .bat, .cmd, .jsh, .js files.
     */
    public List<Path> findReferencedScripts(Path file) {
        List<Path> found = new ArrayList<>();
        // Avoid reading huge binary files
        try {
            if (Files.size(file) > 1024 * 1024) { // > 1MB skip
                return found;
            }
        } catch (Exception e) {
            return found;
        }

        Path normFile = file.toAbsolutePath().normalize();
        try {
            String fullContent = Files.readString(file, StandardCharsets.UTF_8);
            Path workingDir = (file.getFileName() != null && file.getFileName().toString().toLowerCase().endsWith(".desktop"))
                    ? extractDesktopWorkingDir(file.getParent(), fullContent)
                    : null;
            for (String line : fullContent.split("\\R")) {
                String trimmed = line.trim();
                String lowerTrimmed = trimmed.toLowerCase();
                if (trimmed.startsWith("#") || lowerTrimmed.startsWith("rem ") || lowerTrimmed.startsWith("@rem ") || trimmed.startsWith("::")) {
                    continue; // Ignore shell or batch comment lines
                }
                for (Path resolved : findReferencedScriptsInLine(file, workingDir, line)) {
                    if (!resolved.equals(normFile) && !found.contains(resolved)) {
                        found.add(resolved);
                    }
                }
            }
        } catch (Exception ignored) {}
        return found;
    }

    private record ScriptRefMatch(int start, int end, Path path) {}

    /**
     * Finds referenced scripts in a single line of text and resolves them relative to the current file.
     */
    public List<Path> findReferencedScriptsInLine(Path currentFile, String line) {
        return findReferencedScriptsInLine(currentFile, (String) null, line);
    }

    /**
     * Finds referenced scripts in a single line of text, also considering .desktop Path= working directory
     * from fullFileContent if applicable.
     */
    public List<Path> findReferencedScriptsInLine(Path currentFile, String fullFileContent, String line) {
        Path parent = currentFile != null ? currentFile.getParent() : null;
        Path workingDir = (currentFile != null && currentFile.getFileName() != null
                && currentFile.getFileName().toString().toLowerCase().endsWith(".desktop"))
                ? extractDesktopWorkingDir(parent, fullFileContent)
                : null;
        return findReferencedScriptsInLine(currentFile, workingDir, line);
    }

    private List<Path> findReferencedScriptsInLine(Path currentFile, Path workingDir, String line) {
        List<ScriptRefMatch> matches = findScriptRefMatchesInLine(currentFile, workingDir, line);
        List<Path> found = new ArrayList<>();
        for (ScriptRefMatch match : matches) {
            if (!found.contains(match.path())) {
                found.add(match.path());
            }
        }
        return found;
    }

    /**
     * Finds the referenced script in the given line at (or closest to) the caret offset.
     */
    public Optional<Path> findReferencedScriptAtPosition(Path currentFile, String fullFileContent, String line, int caretInLine) {
        if (line == null || line.trim().isEmpty()) return Optional.empty();
        Path parent = currentFile != null ? currentFile.getParent() : null;
        Path workingDir = (currentFile != null && currentFile.getFileName() != null
                && currentFile.getFileName().toString().toLowerCase().endsWith(".desktop"))
                ? extractDesktopWorkingDir(parent, fullFileContent)
                : null;

        List<ScriptRefMatch> matches = findScriptRefMatchesInLine(currentFile, workingDir, line);
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        if (matches.size() == 1) {
            return Optional.of(matches.get(0).path());
        }

        // Prefer a match directly under the caret
        for (ScriptRefMatch match : matches) {
            if (caretInLine >= match.start() && caretInLine <= match.end()) {
                return Optional.of(match.path());
            }
        }

        // Otherwise pick the match nearest to the caret
        ScriptRefMatch best = matches.get(0);
        int bestDist = distanceToRange(caretInLine, best.start(), best.end());
        for (int i = 1; i < matches.size(); i++) {
            ScriptRefMatch candidate = matches.get(i);
            int dist = distanceToRange(caretInLine, candidate.start(), candidate.end());
            if (dist < bestDist) {
                best = candidate;
                bestDist = dist;
            }
        }
        return Optional.of(best.path());
    }

    private int distanceToRange(int pos, int start, int end) {
        if (pos < start) return start - pos;
        if (pos > end) return pos - end;
        return 0;
    }

    private List<ScriptRefMatch> findScriptRefMatchesInLine(Path currentFile, Path workingDir, String line) {
        if (line == null || line.trim().isEmpty()) return Collections.emptyList();
        List<ScriptRefMatch> found = new ArrayList<>();
        Path parent = currentFile != null ? currentFile.getParent() : null;

        // 1. Check quoted script paths first (supports paths containing spaces, e.g. "/home/user/my app/run.sh")
        Matcher quotedMatcher = QUOTED_SCRIPT_REF_PATTERN.matcher(line);
        while (quotedMatcher.find()) {
            String refStr = quotedMatcher.group(1).trim();
            Path resolved = resolveExistingOrNormalizedPath(parent, workingDir, refStr, true);
            if (resolved != null && Files.isRegularFile(resolved)) {
                found.add(new ScriptRefMatch(quotedMatcher.start(1), quotedMatcher.end(1), resolved));
            }
        }

        // 2. Check standard unquoted script paths (also handles Exec=/path/to/run.sh, $HOME/run.sh, my\ dir/run.sh)
        Matcher m = SCRIPT_REF_PATTERN.matcher(line);
        while (m.find()) {
            int start = m.start(1);
            int end = m.end(1);
            boolean alreadyCovered = found.stream().anyMatch(ex -> start >= ex.start() && end <= ex.end());
            if (alreadyCovered) continue;

            String refStr = stripSurroundingQuotes(m.group(1));
            Path resolved = resolveExistingOrNormalizedPath(parent, workingDir, refStr, true);
            if (resolved != null && Files.isRegularFile(resolved)) {
                found.add(new ScriptRefMatch(start, end, resolved));
            }
        }

        // 3. Fallback for unquoted paths with spaces on .desktop Exec= lines or .url URL= lines
        if (found.isEmpty()) {
            String trimmedLine = line.trim();
            if (trimmedLine.toLowerCase().startsWith("url=")) {
                String urlVal = trimmedLine.substring(4).trim();
                if (urlVal.toLowerCase().startsWith("file:///")) {
                    urlVal = urlVal.substring(8);
                } else if (urlVal.toLowerCase().startsWith("file://localhost/")) {
                    urlVal = urlVal.substring(17);
                } else if (urlVal.toLowerCase().startsWith("file://")) {
                    urlVal = urlVal.substring(7);
                }
                try {
                    urlVal = java.net.URLDecoder.decode(urlVal, StandardCharsets.UTF_8);
                } catch (Exception ignored) {}
                if (urlVal.matches("^/[a-zA-Z]:.*")) {
                    urlVal = urlVal.substring(1);
                }
                Path resolved = resolveExistingOrNormalizedPath(parent, workingDir, urlVal, true);
                if (resolved != null && Files.isRegularFile(resolved)) {
                    found.add(new ScriptRefMatch(0, line.length(), resolved));
                }
            } else {
                Matcher execMatcher = EXEC_LINE_PATTERN.matcher(trimmedLine);
                if (execMatcher.find()) {
                    String execCmd = execMatcher.group(1).trim();
                    // Try direct trimmed value or after stripping shell launcher prefixes
                    String[] candidates = new String[] {
                            execCmd,
                            execCmd.replaceFirst("^(?:/usr)?(?:/bin/)?(?:env\\s+)?(?:ba)?sh(?:\\s+-[a-zA-Z]+)*\\s+", "")
                    };
                    for (String cand : candidates) {
                        String cleaned = stripSurroundingQuotes(cand.trim());
                        // Strip desktop field codes like %u %U %f %F at the end
                        cleaned = cleaned.replaceFirst("\\s+%[a-zA-Z].*$", "").trim();
                        if (cleaned.toLowerCase().matches(".*\\.(sh|bash|bat|cmd|jsh|js)$")) {
                            Path resolved = resolveExistingOrNormalizedPath(parent, workingDir, cleaned, true);
                            if (resolved != null && Files.isRegularFile(resolved)) {
                                int idx = line.indexOf(cleaned);
                                int s = idx >= 0 ? idx : 0;
                                int e = idx >= 0 ? idx + cleaned.length() : line.length();
                                found.add(new ScriptRefMatch(s, e, resolved));
                                break;
                            }
                        }
                    }
                }
            }
        }

        return found;
    }

    public boolean isSameOsScript(Path path) {
        if (path == null || path.getFileName() == null) return false;
        String name = path.getFileName().toString().toLowerCase();
        if (OsHelper.isWindows()) {
            return name.endsWith(".bat") || name.endsWith(".cmd") || name.endsWith(".sh") || name.endsWith(".bash");
        } else {
            return name.endsWith(".sh") || name.endsWith(".bash");
        }
    }

    /**
     * Returns referenced scripts for the current OS that are not commented out.
     */
    public List<Path> findSameOsReferencedScripts(Path file) {
        return findReferencedScripts(file).stream()
                .filter(this::isSameOsScript)
                .collect(java.util.stream.Collectors.toList());
    }

    private String stripSurroundingQuotes(String value) {
        if (value == null) return "";
        String s = value.trim();
        if ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'"))) {
            if (s.length() >= 2) {
                return s.substring(1, s.length() - 1);
            }
        }
        return s.replace("\"", "").replace("'", "");
    }

    private Path resolvePath(Path parentDir, String rawPath) {
        return resolveExistingOrNormalizedPath(parentDir, null, rawPath, false);
    }

    private Path resolveExistingOrNormalizedPath(Path parentDir, Path workingDir, String rawPath, boolean requireRegularFile) {
        if (rawPath == null || rawPath.trim().isEmpty()) return null;
        String expanded = expandPathPrefix(parentDir, rawPath.trim());
        List<String> variants = new ArrayList<>();
        variants.add(expanded);
        if (!OsHelper.isWindows()) {
            if (expanded.contains("\\ ")) {
                variants.add(expanded.replace("\\ ", " "));
            }
            if (expanded.contains("\\") && !expanded.matches("^[a-zA-Z]:\\\\.*")) {
                variants.add(expanded.replace('\\', '/'));
            }
        }

        Path fallback = null;
        for (String variant : variants) {
            try {
                Path p = Paths.get(variant);
                if (p.isAbsolute()) {
                    Path norm = p.normalize();
                    if (!requireRegularFile || Files.isRegularFile(norm)) {
                        return norm;
                    }
                    if (fallback == null) fallback = norm;
                } else {
                    if (parentDir != null) {
                        Path resolved = parentDir.resolve(p).normalize();
                        if (Files.isRegularFile(resolved) || (!requireRegularFile && Files.exists(resolved))) {
                            return resolved;
                        }
                        if (fallback == null) fallback = resolved;
                    }
                    if (workingDir != null) {
                        Path resolved = workingDir.resolve(p).normalize();
                        if (Files.isRegularFile(resolved) || (!requireRegularFile && Files.exists(resolved))) {
                            return resolved;
                        }
                        if (fallback == null) fallback = resolved;
                    }
                    Path abs = p.toAbsolutePath().normalize();
                    if (Files.isRegularFile(abs) || (!requireRegularFile && Files.exists(abs))) {
                        return abs;
                    }
                    if (fallback == null) fallback = abs;
                }
            } catch (Exception ignored) {}
        }
        return requireRegularFile ? null : fallback;
    }

    private String expandPathPrefix(Path parentDir, String rawPath) {
        if (rawPath == null) return "";
        String lower = rawPath.toLowerCase();

        // Windows batch script-directory macro %~dp0
        if (lower.startsWith("%~dp0")) {
            String rest = rawPath.substring(5);
            while (rest.startsWith("\\") || rest.startsWith("/")) {
                rest = rest.substring(1);
            }
            if (parentDir != null) {
                return parentDir.toAbsolutePath().normalize().toString() + File.separator + rest;
            }
            return rest;
        }

        String home = System.getProperty("user.home");
        if (home != null) {
            if (rawPath.startsWith("~/") || rawPath.equals("~")) {
                return home + rawPath.substring(1);
            }
            if (rawPath.startsWith("$HOME/") || rawPath.equals("$HOME")) {
                return home + rawPath.substring(5);
            }
            if (rawPath.startsWith("${HOME}/") || rawPath.equals("${HOME}")) {
                return home + rawPath.substring(7);
            }
            if (lower.startsWith("%userprofile%\\") || lower.startsWith("%userprofile%/") || lower.equals("%userprofile%")) {
                return home + rawPath.substring("%userprofile%".length());
            }
            if (lower.startsWith("%home%\\") || lower.startsWith("%home%/") || lower.equals("%home%")) {
                return home + rawPath.substring("%home%".length());
            }
        }

        // Generic Windows %ENVVAR%\... expansion
        Matcher envMatcher = Pattern.compile("^%([A-Za-z_][A-Za-z0-9_]*)%(.*)$").matcher(rawPath);
        if (envMatcher.matches()) {
            String envVal = System.getenv(envMatcher.group(1));
            if (envVal != null && !envVal.isEmpty()) {
                return envVal + envMatcher.group(2);
            }
        }

        return rawPath;
    }
}
