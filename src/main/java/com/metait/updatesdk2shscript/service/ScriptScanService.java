package com.metait.updatesdk2shscript.service;

import com.metait.updatesdk2shscript.model.ScriptItem;
import com.metait.updatesdk2shscript.util.OsHelper;

import java.io.BufferedReader;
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
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scans directories recursively for scripts and shortcuts (.desktop, .sh, .bat, .cmd),
 * resolving referenced scripts from content.
 */
public class ScriptScanService {

    // Regex to detect paths or file names ending with .sh, .bat, .cmd, .jsh, .js in file contents
    private static final Pattern SCRIPT_REF_PATTERN = Pattern.compile(
            "([a-zA-Z0-9_./\\\\~-]+\\.(sh|bat|cmd|jsh|js))",
            Pattern.CASE_INSENSITIVE
    );

    // Regex for .desktop Exec line: Exec=...
    private static final Pattern EXEC_LINE_PATTERN = Pattern.compile(
            "^Exec\\s*=\\s*(.+)$",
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
            return name.endsWith(".bat") || name.endsWith(".cmd") || name.endsWith(".sh")
                    || name.endsWith(".lnk") || name.endsWith(".url");
        } else {
            return name.endsWith(".sh") || name.endsWith(".bash") || name.endsWith(".desktop")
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

            Pattern p = Pattern.compile("([a-zA-Z]:\\\\[^\\x00-\\x1f\"<>|?*]+?\\.(?:bat|cmd|sh|jsh|js)|/[^\\x00-\\x1f\"<>|?*]+?\\.(?:bat|cmd|sh|jsh|js)|(?:\\.{1,2}[\\\\/])?[a-zA-Z0-9_ -]+(?:[\\\\/][a-zA-Z0-9_ -]+)*\\.(?:bat|cmd|sh|jsh|js))", Pattern.CASE_INSENSITIVE);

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
     * If file is a .desktop file, reads Exec= line and resolves script path.
     */
    public Path resolveDesktopTarget(Path file) {
        if (!file.getFileName().toString().toLowerCase().endsWith(".desktop")) {
            return file;
        }

        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                Matcher m = EXEC_LINE_PATTERN.matcher(line.trim());
                if (m.find()) {
                    String execCmd = m.group(1).trim();
                    // Exec can be e.g.: /home/user/app.sh %U or bash -c /home/user/app.sh or "path/app.sh"
                    Matcher scriptMatcher = SCRIPT_REF_PATTERN.matcher(execCmd);
                    if (scriptMatcher.find()) {
                        String matchedPath = scriptMatcher.group(1).replace("\"", "");
                        Path resolved = resolvePath(file.getParent(), matchedPath);
                        if (resolved != null && Files.isRegularFile(resolved)) {
                            return resolved;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return file;
    }

    /**
     * Inspects content of a script or text file to find referenced .sh, .bat, .cmd, .jsh, .js files.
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

        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith("#") || trimmed.toLowerCase().startsWith("rem ") || trimmed.toLowerCase().startsWith("::")) {
                    continue; // Ignore comment lines
                }
                Matcher m = SCRIPT_REF_PATTERN.matcher(line);
                while (m.find()) {
                    String refStr = m.group(1).replace("\"", "").replace("'", "");
                    Path resolved = resolvePath(file.getParent(), refStr);
                    if (resolved != null && Files.isRegularFile(resolved) && !resolved.equals(file.toAbsolutePath().normalize())) {
                        found.add(resolved);
                    }
                }
            }
        } catch (Exception ignored) {}
        return found;
    }

    /**
     * Finds referenced scripts in a single line of text and resolves them relative to the current file.
     */
    public List<Path> findReferencedScriptsInLine(Path currentFile, String line) {
        if (line == null || line.trim().isEmpty()) return Collections.emptyList();
        List<Path> found = new ArrayList<>();
        Matcher m = SCRIPT_REF_PATTERN.matcher(line);
        Path parent = currentFile != null ? currentFile.getParent() : null;
        while (m.find()) {
            String refStr = m.group(1).replace("\"", "").replace("'", "");
            Path resolved = resolvePath(parent, refStr);
            if (resolved != null && Files.isRegularFile(resolved)) {
                found.add(resolved);
            }
        }
        return found;
    }

    public boolean isSameOsScript(Path path) {
        if (path == null || path.getFileName() == null) return false;
        String name = path.getFileName().toString().toLowerCase();
        if (OsHelper.isWindows()) {
            return name.endsWith(".bat") || name.endsWith(".cmd") || name.endsWith(".sh");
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

    private Path resolvePath(Path parentDir, String rawPath) {
        if (rawPath == null || rawPath.trim().isEmpty()) return null;
        try {
            if (rawPath.startsWith("~")) {
                String home = System.getProperty("user.home");
                rawPath = home + rawPath.substring(1);
            }
            Path p = Paths.get(rawPath);
            if (p.isAbsolute()) {
                return p.normalize();
            }
            if (parentDir != null) {
                return parentDir.resolve(p).normalize();
            }
            return p.toAbsolutePath().normalize();
        } catch (Exception e) {
            return null;
        }
    }
}
