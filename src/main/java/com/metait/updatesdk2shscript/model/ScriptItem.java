package com.metait.updatesdk2shscript.model;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Represents a script or shortcut file (.sh, .desktop, .bat, .cmd, etc.)
 * found during scanning.
 */
public class ScriptItem {
    private final Path path;
    private final String parentDirName;
    private final String fileName;
    private final String displayName;
    private final Path resolvedTargetPath; // if e.g. .desktop references a .sh
    private final boolean referenced;
    private final List<Path> referencedFromList = new ArrayList<>();

    public ScriptItem(Path path, Path resolvedTargetPath, boolean referenced, Path referencedFrom) {
        this.path = path.toAbsolutePath().normalize();
        this.resolvedTargetPath = resolvedTargetPath != null ? resolvedTargetPath.toAbsolutePath().normalize() : this.path;
        this.fileName = path.getFileName() != null ? path.getFileName().toString() : "";
        Path parent = path.getParent();
        this.parentDirName = (parent != null && parent.getFileName() != null) ? parent.getFileName().toString() : "";
        this.displayName = parentDirName.isEmpty() ? fileName : parentDirName + "/" + fileName;
        this.referenced = referenced;
        if (referencedFrom != null) {
            this.referencedFromList.add(referencedFrom.toAbsolutePath().normalize());
        }
    }

    public ScriptItem(Path path, Path resolvedTargetPath, boolean referenced) {
        this(path, resolvedTargetPath, referenced, null);
    }

    public ScriptItem(Path path) {
        this(path, path, false, null);
    }

    public void addReferencedFrom(Path refFrom) {
        if (refFrom != null) {
            Path norm = refFrom.toAbsolutePath().normalize();
            if (!referencedFromList.contains(norm)) {
                referencedFromList.add(norm);
            }
        }
    }

    public Path getReferencedFrom() {
        return referencedFromList.isEmpty() ? null : referencedFromList.get(0);
    }

    public List<Path> getReferencedFromList() {
        return Collections.unmodifiableList(referencedFromList);
    }

    public Path getPath() {
        return path;
    }

    public String getParentDirName() {
        return parentDirName;
    }

    public String getFileName() {
        return fileName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Path getResolvedTargetPath() {
        return resolvedTargetPath;
    }

    public boolean isReferenced() {
        return referenced || !referencedFromList.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ScriptItem that = (ScriptItem) o;
        return Objects.equals(path, that.path);
    }

    @Override
    public int hashCode() {
        return Objects.hash(path);
    }

    @Override
    public String toString() {
        return displayName + (referenced ? " (viitattu)" : "");
    }
}
