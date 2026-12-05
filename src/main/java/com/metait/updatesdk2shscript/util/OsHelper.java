package com.metait.updatesdk2shscript.util;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public final class OsHelper {
    private static final String OS = System.getProperty("os.name", "").toLowerCase();

    private OsHelper() {}

    public static boolean isWindows() {
        return OS.contains("win");
    }

    public static boolean isMac() {
        return OS.contains("mac");
    }

    public static boolean isLinux() {
        return OS.contains("linux") || OS.contains("nix") || OS.contains("nux");
    }

    /**
     * Builds the OS default command to open a file in an editor (never executing .bat/.cmd/.sh scripts on Windows).
     */
    public static List<String> buildDefaultExternalEditorCommand(Path target) {
        return buildDefaultExternalEditorCommand(target, isWindows(), isMac());
    }

    public static List<String> buildDefaultExternalEditorCommand(Path target, boolean windows, boolean mac) {
        String absPath = target.toAbsolutePath().toString();
        if (windows) {
            String lower = target.getFileName() != null ? target.getFileName().toString().toLowerCase() : "";
            boolean isScriptOrShortcutText = lower.endsWith(".bat") || lower.endsWith(".cmd")
                    || lower.endsWith(".sh") || lower.endsWith(".bash") || lower.endsWith(".ps1")
                    || lower.endsWith(".jsh") || lower.endsWith(".js")
                    || lower.endsWith(".desktop") || lower.endsWith(".url");
            if (isScriptOrShortcutText) {
                // Use notepad.exe so Windows edits the script instead of executing .bat/.cmd via 'start'
                return List.of("notepad.exe", absPath);
            }
            return List.of("cmd.exe", "/c", "start", "", absPath);
        }
        if (mac) {
            return List.of("open", absPath);
        }
        return List.of("xdg-open", absPath);
    }

    /**
     * Resolves the working directory for a given file or directory path.
     * If the path is a file, returns its parent directory; if it is already a directory, returns it normalized.
     */
    public static Path resolveWorkingDirectory(Path fileOrDir) {
        if (fileOrDir == null) return null;
        Path norm = fileOrDir.toAbsolutePath().normalize();
        if (Files.isDirectory(norm)) {
            return norm;
        }
        Path parent = norm.getParent();
        if (parent != null && Files.isDirectory(parent)) {
            return parent;
        }
        return null;
    }

    /**
     * Opens an OS-specific terminal window in the directory of the given file (or directly in the directory):
     * - Windows: cmd.exe
     * - macOS: Terminal.app
     * - Linux: detected terminal emulator running bash
     */
    public static void openTerminalInDirectory(Path fileOrDir) throws IOException {
        Path dir = resolveWorkingDirectory(fileOrDir);
        if (dir == null || !Files.isDirectory(dir)) {
            throw new IOException("Hakemistoa ei löydy: " + fileOrDir);
        }

        List<String> command = buildOpenTerminalCommand(dir);
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(dir.toFile());
        pb.start();
    }

    /**
     * Builds the OS-specific command to open a terminal in the given directory.
     */
    public static List<String> buildOpenTerminalCommand(Path directory) throws IOException {
        String dirStr = directory.toAbsolutePath().normalize().toString();
        if (isWindows()) {
            return List.of("cmd.exe", "/c", "start", "cmd.exe");
        }
        if (isMac()) {
            return List.of("open", "-a", "Terminal", dirStr);
        }
        return buildLinuxTerminalCommand(dirStr);
    }

    /**
     * Builds a Linux GUI terminal command launching bash in the target directory.
     */
    static List<String> buildLinuxTerminalCommand(String dirStr) throws IOException {
        List<String> candidates = new ArrayList<>();

        String envTerminal = System.getenv("TERMINAL");
        if (envTerminal != null && !envTerminal.trim().isEmpty()) {
            candidates.add(envTerminal.trim());
        }

        String desktop = System.getenv("XDG_CURRENT_DESKTOP");
        if (desktop != null) {
            String lowerDesktop = desktop.toLowerCase();
            if (lowerDesktop.contains("kde")) {
                candidates.add("konsole");
            } else if (lowerDesktop.contains("xfce")) {
                candidates.add("xfce4-terminal");
            } else if (lowerDesktop.contains("mate")) {
                candidates.add("mate-terminal");
            } else if (lowerDesktop.contains("gnome") || lowerDesktop.contains("ubuntu") || lowerDesktop.contains("cinnamon")) {
                candidates.add("gnome-terminal");
            }
        }

        candidates.addAll(List.of(
                "gnome-terminal",
                "konsole",
                "xfce4-terminal",
                "mate-terminal",
                "lxterminal",
                "tilix",
                "terminator",
                "kitty",
                "alacritty",
                "wezterm",
                "x-terminal-emulator",
                "xterm"
        ));

        for (String term : candidates) {
            if (isCommandAvailable(term)) {
                return buildCommandForLinuxTerminal(term, dirStr);
            }
        }

        throw new IOException("Pääte-emulaattoria (esim. gnome-terminal, konsole, xterm) ei löytynyt järjestelmästä.");
    }

    static List<String> buildCommandForLinuxTerminal(String terminal, String dirStr) {
        String baseName = Paths.get(terminal).getFileName().toString().toLowerCase();
        return switch (baseName) {
            case "gnome-terminal" -> List.of(terminal, "--working-directory=" + dirStr, "--", "bash");
            case "konsole" -> List.of(terminal, "--workdir", dirStr, "-e", "bash");
            case "xfce4-terminal", "mate-terminal", "lxterminal", "tilix" ->
                    List.of(terminal, "--working-directory=" + dirStr, "-e", "bash");
            case "terminator" -> List.of(terminal, "--working-directory=" + dirStr, "-x", "bash");
            case "kitty" -> List.of(terminal, "--directory", dirStr, "bash");
            case "alacritty" -> List.of(terminal, "--working-directory", dirStr, "-e", "bash");
            case "wezterm" -> List.of(terminal, "start", "--cwd", dirStr, "--", "bash");
            default -> List.of(terminal, "-e", "bash");
        };
    }

    public static boolean isCommandAvailable(String command) {
        if (command == null || command.trim().isEmpty()) return false;
        Path direct = Paths.get(command);
        if (direct.isAbsolute()) {
            return Files.isRegularFile(direct) && Files.isExecutable(direct);
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null || pathEnv.isEmpty()) return false;
        for (String dir : pathEnv.split(File.pathSeparator)) {
            if (dir.isEmpty()) continue;
            try {
                Path candidate = Paths.get(dir, command);
                if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }
}
