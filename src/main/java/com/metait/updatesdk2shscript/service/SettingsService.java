package com.metait.updatesdk2shscript.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

/**
 * Service to manage persisted root script directories and preferences.
 */
public class SettingsService {
    private static final String PREF_ROOT_DIRECTORIES = "root_script_directories";
    private static final String PREF_EXTERNAL_EDITOR = "external_editor_path";
    private static final String PREF_LANGUAGE = "ui_language_code";
    private static final String PREF_FLUTTER_ROOT_DIR = "flutter_root_directory";
    private static final String DELIMITER = ";;;";
    private final Preferences prefs = Preferences.userNodeForPackage(SettingsService.class);

    /**
     * Gets the persisted Flutter projects root directory (empty string if not configured or missing).
     */
    public String getFlutterRootDirectory() {
        String raw = prefs.get(PREF_FLUTTER_ROOT_DIR, "").trim();
        if (raw.isEmpty()) return "";
        return Files.isDirectory(Paths.get(raw)) ? raw : "";
    }

    /**
     * Saves the Flutter projects root directory and flushes immediately to backing store.
     */
    public void saveFlutterRootDirectory(String dirPath) {
        if (dirPath == null || dirPath.trim().isEmpty()) {
            prefs.put(PREF_FLUTTER_ROOT_DIR, "");
        } else {
            String normalized = Paths.get(dirPath.trim()).toAbsolutePath().normalize().toString();
            prefs.put(PREF_FLUTTER_ROOT_DIR, normalized);
        }
        flushQuietly();
    }

    private void flushQuietly() {
        try {
            prefs.flush();
        } catch (Exception ignored) {}
    }

    /**
     * Gets the persisted UI language code (defaults to 'fi').
     */
    public String getLanguage() {
        return prefs.get(PREF_LANGUAGE, "fi");
    }

    /**
     * Saves the chosen UI language code.
     */
    public void saveLanguage(String langCode) {
        if (langCode == null || langCode.trim().isEmpty()) {
            langCode = "fi";
        }
        prefs.put(PREF_LANGUAGE, langCode.trim().toLowerCase());
    }

    /**
     * Gets the configured external editor executable or command.
     */
    public String getExternalEditor() {
        return prefs.get(PREF_EXTERNAL_EDITOR, "");
    }

    /**
     * Saves the external editor executable or command.
     */
    public void saveExternalEditor(String editorPath) {
        if (editorPath == null) editorPath = "";
        prefs.put(PREF_EXTERNAL_EDITOR, editorPath.trim());
    }

    /**
     * Gets all persisted root directories to search for scripts.
     */
    public List<String> getRootDirectories() {
        String raw = prefs.get(PREF_ROOT_DIRECTORIES, "");
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.stream(raw.split(DELIMITER))
                .map(String::trim)
                .filter(p -> !p.isEmpty())
                .filter(p -> Files.isDirectory(Paths.get(p)))
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Saves the list of root search directories.
     */
    public void saveRootDirectories(List<String> dirs) {
        if (dirs == null) {
            prefs.put(PREF_ROOT_DIRECTORIES, "");
            return;
        }
        List<String> normalized = dirs.stream()
                .filter(p -> p != null && !p.trim().isEmpty())
                .map(p -> Paths.get(p.trim()).toAbsolutePath().normalize().toString())
                .distinct()
                .collect(Collectors.toList());
        prefs.put(PREF_ROOT_DIRECTORIES, String.join(DELIMITER, normalized));
    }

    /**
     * Adds a directory to the persistent list if not already present.
     */
    public void addRootDirectory(String dir) {
        if (dir == null || dir.trim().isEmpty()) return;
        String normalized = Paths.get(dir.trim()).toAbsolutePath().normalize().toString();
        List<String> current = getRootDirectories();
        if (!current.contains(normalized)) {
            current.add(normalized);
            saveRootDirectories(current);
        }
    }

    /**
     * Removes a directory from the persistent list.
     */
    public void removeRootDirectory(String dir) {
        if (dir == null || dir.trim().isEmpty()) return;
        String normalized = Paths.get(dir.trim()).toAbsolutePath().normalize().toString();
        List<String> current = getRootDirectories();
        if (current.remove(normalized)) {
            saveRootDirectories(current);
        }
    }
}
