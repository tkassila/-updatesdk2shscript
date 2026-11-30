package com.metait.updatesdk2shscript.model;

import java.util.Objects;

/**
 * Represents a specific SDK tool version parsed from 'sdk l <tool>'.
 */
public class SdkToolVersion implements Comparable<SdkToolVersion> {
    private final String sdkTool;
    private final String versionPackage;
    private final String exactVersion;
    private final int majorVersion;
    private final boolean installed;
    private final boolean isDefault;

    public SdkToolVersion(String sdkTool, String versionPackage, String exactVersion, int majorVersion, boolean installed, boolean isDefault) {
        this.sdkTool = sdkTool;
        this.versionPackage = versionPackage != null ? versionPackage.trim() : "";
        this.exactVersion = exactVersion != null ? exactVersion.trim() : "";
        this.majorVersion = majorVersion;
        this.installed = installed;
        this.isDefault = isDefault;
    }

    public String getSdkTool() {
        return sdkTool;
    }

    public String getVersionPackage() {
        return versionPackage;
    }

    public String getExactVersion() {
        return exactVersion;
    }

    public int getMajorVersion() {
        return majorVersion;
    }

    public boolean isInstalled() {
        return installed;
    }

    public boolean isDefault() {
        return isDefault;
    }

    @Override
    public int compareTo(SdkToolVersion o) {
        if (o == null) return 1;
        // Compare major version first
        if (this.majorVersion != o.majorVersion) {
            return Integer.compare(this.majorVersion, o.majorVersion);
        }
        // Compare version strings semantically
        return compareVersionStrings(this.exactVersion, o.exactVersion);
    }

    public static int compareVersionStrings(String v1, String v2) {
        if (v1 == null) v1 = "";
        if (v2 == null) v2 = "";
        String[] parts1 = v1.split("[.\\-]");
        String[] parts2 = v2.split("[.\\-]");
        int len = Math.max(parts1.length, parts2.length);
        for (int i = 0; i < len; i++) {
            String p1 = i < parts1.length ? parts1[i] : "0";
            String p2 = i < parts2.length ? parts2[i] : "0";
            try {
                int n1 = Integer.parseInt(p1);
                int n2 = Integer.parseInt(p2);
                if (n1 != n2) {
                    return Integer.compare(n1, n2);
                }
            } catch (NumberFormatException e) {
                int cmp = p1.compareToIgnoreCase(p2);
                if (cmp != 0) return cmp;
            }
        }
        return 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SdkToolVersion that = (SdkToolVersion) o;
        return majorVersion == that.majorVersion &&
                Objects.equals(sdkTool, that.sdkTool) &&
                Objects.equals(versionPackage, that.versionPackage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sdkTool, versionPackage, majorVersion);
    }

    @Override
    public String toString() {
        return versionPackage + (installed ? " [asennettu]" : "") + (isDefault ? " [oletus]" : "");
    }
}
