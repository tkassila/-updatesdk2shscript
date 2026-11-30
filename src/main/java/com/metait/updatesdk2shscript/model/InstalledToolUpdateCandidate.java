package com.metait.updatesdk2shscript.model;

import java.util.Objects;

/**
 * Represents an installed SDKMAN tool version that has a newer version available.
 */
public class InstalledToolUpdateCandidate {
    private final String sdkTool;
    private final String category; // e.g. "JavaFX (fx)", "GraalVM (gra)", "Java Standard", "Yleinen"
    private final String installedVersion;
    private final int majorVersion;
    private final String exactVersion;
    private final SdkToolVersion newerVersion;
    private boolean newerAlreadyInstalled;

    public InstalledToolUpdateCandidate(String sdkTool,
                                        String category,
                                        String installedVersion,
                                        int majorVersion,
                                        String exactVersion,
                                        SdkToolVersion newerVersion,
                                        boolean newerAlreadyInstalled) {
        this.sdkTool = sdkTool;
        this.category = category;
        this.installedVersion = installedVersion;
        this.majorVersion = majorVersion;
        this.exactVersion = exactVersion;
        this.newerVersion = newerVersion;
        this.newerAlreadyInstalled = newerAlreadyInstalled;
    }

    public String getSdkTool() {
        return sdkTool;
    }

    public String getCategory() {
        return category;
    }

    public String getInstalledVersion() {
        return installedVersion;
    }

    public int getMajorVersion() {
        return majorVersion;
    }

    public String getExactVersion() {
        return exactVersion;
    }

    public SdkToolVersion getNewerVersion() {
        return newerVersion;
    }

    public String getNewerVersionPackage() {
        return newerVersion != null ? newerVersion.getVersionPackage() : "-";
    }

    public boolean isNewerAlreadyInstalled() {
        return newerAlreadyInstalled;
    }

    public void setNewerAlreadyInstalled(boolean newerAlreadyInstalled) {
        this.newerAlreadyInstalled = newerAlreadyInstalled;
    }

    public String getToolDisplay() {
        if ("java".equalsIgnoreCase(sdkTool)) {
            return "java [" + category + "]";
        }
        return sdkTool;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        InstalledToolUpdateCandidate that = (InstalledToolUpdateCandidate) o;
        return majorVersion == that.majorVersion &&
                Objects.equals(sdkTool, that.sdkTool) &&
                Objects.equals(installedVersion, that.installedVersion);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sdkTool, installedVersion, majorVersion);
    }

    @Override
    public String toString() {
        return String.format("%s (%s): %s -> %s", getToolDisplay(), majorVersion, installedVersion, getNewerVersionPackage());
    }
}
