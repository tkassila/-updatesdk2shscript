package com.metait.updatesdk2shscript.model;

import com.metait.updatesdk2shscript.service.VersionComparator;
import java.nio.file.Path;

/**
 * Represents a script line candidate that uses an older SDKMAN version and could be updated.
 */
public class SdkUpdateCandidate {
    private final ScriptItem scriptItem;
    private final Path targetFile;
    private final int lineNumber;
    private final String originalLine;
    private final String sdkTool;
    private final String currentVersionPackage;
    private final int majorVersion;
    private final String exactVersion;
    private final SdkToolVersion newerVersion;
    private final String proposedLine;
    private boolean newerVersionInstalled;
    private boolean currentVersionInstalled = true;
    private String missingSdkmanPath;

    public SdkUpdateCandidate(ScriptItem scriptItem,
                              Path targetFile,
                              int lineNumber,
                              String originalLine,
                              String sdkTool,
                              String currentVersionPackage,
                              int majorVersion,
                              String exactVersion,
                              SdkToolVersion newerVersion,
                              String proposedLine) {
        this.scriptItem = scriptItem;
        this.targetFile = targetFile;
        this.lineNumber = lineNumber;
        this.originalLine = originalLine;
        this.sdkTool = sdkTool;
        this.currentVersionPackage = currentVersionPackage;
        this.majorVersion = majorVersion;
        this.exactVersion = exactVersion;
        this.newerVersion = newerVersion;
        this.proposedLine = proposedLine;
        this.newerVersionInstalled = newerVersion != null && newerVersion.isInstalled();
    }

    public ScriptItem getScriptItem() {
        return scriptItem;
    }

    public Path getTargetFile() {
        return targetFile;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getOriginalLine() {
        return originalLine;
    }

    public String getSdkTool() {
        return sdkTool;
    }

    public String getCurrentVersionPackage() {
        return currentVersionPackage;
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

    public String getProposedLine() {
        return proposedLine;
    }

    public boolean isNewerVersionInstalled() {
        return newerVersionInstalled;
    }

    public void setNewerVersionInstalled(boolean newerVersionInstalled) {
        this.newerVersionInstalled = newerVersionInstalled;
    }

    public boolean isCurrentVersionInstalled() {
        return currentVersionInstalled;
    }

    public void setCurrentVersionInstalled(boolean currentVersionInstalled) {
        this.currentVersionInstalled = currentVersionInstalled;
    }

    public String getMissingSdkmanPath() {
        return missingSdkmanPath;
    }

    public void setMissingSdkmanPath(String missingSdkmanPath) {
        this.missingSdkmanPath = missingSdkmanPath;
    }

    public boolean hasMissingSdkmanPath() {
        return missingSdkmanPath != null && !missingSdkmanPath.isEmpty();
    }

    /**
     * Returns true if this script entry has an execution error: either the active 'sdk use' package
     * is not installed locally OR the script contains a broken/non-existent SDKMAN path reference.
     */
    public boolean hasScriptError() {
        return !currentVersionInstalled || hasMissingSdkmanPath();
    }

    /**
     * Checks if the proposed version is genuinely newer than the current version in the script.
     */
    public boolean isReallyNewer() {
        if (newerVersion == null || currentVersionPackage == null || currentVersionPackage.trim().isEmpty()) {
            return false;
        }
        if (currentVersionPackage.equalsIgnoreCase(newerVersion.getVersionPackage())) {
            return false;
        }
        String currentExact = VersionComparator.extractExactVersion(currentVersionPackage);
        String newerExact = VersionComparator.extractExactVersion(newerVersion.getExactVersion());
        return SdkToolVersion.compareVersionStrings(newerExact, currentExact) > 0;
    }

    public String getFileDisplayName() {
        if (scriptItem != null && targetFile != null) {
            Path itemTarget = scriptItem.getResolvedTargetPath();
            if (itemTarget != null && !itemTarget.toAbsolutePath().normalize().equals(targetFile.toAbsolutePath().normalize())) {
                return scriptItem.getDisplayName() + " ➔ " + targetFile.getFileName().toString();
            }
            return scriptItem.getDisplayName();
        }
        return targetFile != null ? targetFile.getFileName().toString() : "";
    }

    @Override
    public String toString() {
        String newPkg = newerVersion != null ? newerVersion.getVersionPackage() : "?";
        return String.format("%s: %s %s -> %s%s",
                getFileDisplayName(),
                sdkTool,
                currentVersionPackage,
                newPkg,
                isNewerVersionInstalled() ? " (asennettu)" : " (ei asennettu)");
    }
}
