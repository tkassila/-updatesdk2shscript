package com.metait.updatesdk2shscript.model;

import java.nio.file.Path;

/**
 * Represents a Flutter project's 'fvm flutter config --list' jdk-dir status.
 */
public class FlutterJdkEntry {
    private final String projectName;
    private final Path projectDir;
    private final String jdkDirPath;
    private final boolean jdkPathExists;
    private final int oldMajorVersion;
    private final Path suggestedReplacementPath;
    private final String suggestedReplacementPackage;

    public FlutterJdkEntry(String projectName,
                           Path projectDir,
                           String jdkDirPath,
                           boolean jdkPathExists,
                           int oldMajorVersion,
                           Path suggestedReplacementPath,
                           String suggestedReplacementPackage) {
        this.projectName = projectName;
        this.projectDir = projectDir;
        this.jdkDirPath = jdkDirPath;
        this.jdkPathExists = jdkPathExists;
        this.oldMajorVersion = oldMajorVersion;
        this.suggestedReplacementPath = suggestedReplacementPath;
        this.suggestedReplacementPackage = suggestedReplacementPackage;
    }

    public String getProjectName() {
        return projectName;
    }

    public Path getProjectDir() {
        return projectDir;
    }

    public String getJdkDirPath() {
        return jdkDirPath;
    }

    public boolean isJdkPathExists() {
        return jdkPathExists;
    }

    public int getOldMajorVersion() {
        return oldMajorVersion;
    }

    public Path getSuggestedReplacementPath() {
        return suggestedReplacementPath;
    }

    public String getSuggestedReplacementPackage() {
        return suggestedReplacementPackage;
    }

    /**
     * Returns true if the "Fix JDK Path" action should be available:
     * either the configured jdk-dir path no longer exists, OR a newer / non-fx
     * installed JDK of the same major version is available.
     */
    public boolean canFixJdk() {
        return !jdkPathExists || suggestedReplacementPath != null;
    }

    @Override
    public String toString() {
        return projectName + " — " + jdkDirPath;
    }
}
