package com.metait.updatesdk2shscript.service;

import com.metait.updatesdk2shscript.model.InstalledToolUpdateCandidate;
import com.metait.updatesdk2shscript.model.SdkToolVersion;

import java.util.*;

/**
 * Compares SDK versions to find whether an update with the same major version
 * is available.
 */
public class VersionComparator {

    /**
     * Finds the newest available version for the same major version that is newer
     * than the currently configured version.
     */
    public Optional<SdkToolVersion> findNewerVersion(String currentVersionPackage,
                                                      int majorVersion,
                                                      String currentExactVersion,
                                                      List<SdkToolVersion> availableVersions) {
        if (availableVersions == null || availableVersions.isEmpty()) {
            return Optional.empty();
        }

        // Detect suffix / vendor in current package (e.g. "-amzn", "-tem", ".fx-librca")
        String vendorSuffix = extractVendorSuffix(currentVersionPackage);

        return availableVersions.stream()
                .filter(v -> v.getMajorVersion() == majorVersion)
                // If current version has a specific vendor suffix, prefer/match the same vendor
                .filter(v -> {
                    if (vendorSuffix.isEmpty()) return true;
                    return v.getVersionPackage().toLowerCase().endsWith(vendorSuffix.toLowerCase());
                })
                // Must be newer than current exact version
                .filter(v -> SdkToolVersion.compareVersionStrings(v.getExactVersion(), currentExactVersion) > 0)
                .max(Comparator.comparing(SdkToolVersion::getExactVersion, SdkToolVersion::compareVersionStrings));
    }

    public static String detectJavaCategory(String pkg) {
        if (pkg == null) return "Standard";
        String lower = pkg.toLowerCase();
        if (lower.contains("fx")) {
            return "JavaFX";
        } else if (lower.contains("graal") || lower.contains("gra") || lower.contains("grl")) {
            return "GraalVM";
        } else {
            return "Standard";
        }
    }

    /**
     * Finds newer version for an installed package, ensuring JavaFX (fx),
     * GraalVM (gra) and Standard Java are evaluated separately.
     */
    public Optional<SdkToolVersion> findNewerVersionForInstalled(String tool,
                                                                 String installedPkg,
                                                                 List<SdkToolVersion> availableVersions) {
        if (installedPkg == null || availableVersions == null || availableVersions.isEmpty()) {
            return Optional.empty();
        }

        int majorVersion = extractMajorVersion(installedPkg);
        String exactVersion = extractExactVersion(installedPkg);

        if ("java".equalsIgnoreCase(tool)) {
            String category = detectJavaCategory(installedPkg);
            String vendorSuffix = extractVendorSuffix(installedPkg);

            return availableVersions.stream()
                    .filter(v -> !v.getVersionPackage().equalsIgnoreCase(installedPkg))
                    .filter(v -> v.getMajorVersion() == majorVersion)
                    .filter(v -> category.equalsIgnoreCase(detectJavaCategory(v.getVersionPackage())))
                    .filter(v -> {
                        if (vendorSuffix.isEmpty()) return true;
                        return v.getVersionPackage().toLowerCase().endsWith(vendorSuffix.toLowerCase());
                    })
                    .filter(v -> {
                        String vExact = extractExactVersion(v.getExactVersion());
                        return SdkToolVersion.compareVersionStrings(vExact, exactVersion) > 0;
                    })
                    .max((v1, v2) -> SdkToolVersion.compareVersionStrings(
                            extractExactVersion(v1.getExactVersion()),
                            extractExactVersion(v2.getExactVersion())
                    ));
        } else {
            return availableVersions.stream()
                    .filter(v -> !v.getVersionPackage().equalsIgnoreCase(installedPkg))
                    .filter(v -> majorVersion <= 0 || v.getMajorVersion() == majorVersion)
                    .filter(v -> {
                        String vExact = extractExactVersion(v.getExactVersion());
                        return SdkToolVersion.compareVersionStrings(vExact, exactVersion) > 0;
                    })
                    .max((v1, v2) -> SdkToolVersion.compareVersionStrings(
                            extractExactVersion(v1.getExactVersion()),
                            extractExactVersion(v2.getExactVersion())
                    ));
        }
    }

    public static int extractMajorVersion(String pkg) {
        if (pkg == null) return 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d+)").matcher(pkg);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    public static String extractExactVersion(String pkg) {
        if (pkg == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d+(\\.\\d+)+)").matcher(pkg);
        if (m.find()) {
            return m.group(1);
        }
        return pkg;
    }

    public record InstalledGroupKey(String tool, String category, String vendorSuffix, int majorVersion) {}

    /**
     * Finds updates for installed tools, ensuring that ONLY the newest installed version
     * within each tool / category / major version is compared to available versions.
     * Evaluates JavaFX (fx), GraalVM (gra), and Standard Java separately.
     */
    public List<InstalledToolUpdateCandidate> findInstalledUpdates(String tool,
                                                                   List<String> installedVersions,
                                                                   List<SdkToolVersion> availableVersions) {
        if (tool == null || installedVersions == null || installedVersions.isEmpty() ||
                availableVersions == null || availableVersions.isEmpty()) {
            return Collections.emptyList();
        }

        // Group installed versions by (category, vendorSuffix, majorVersion)
        Map<InstalledGroupKey, List<String>> groups = new LinkedHashMap<>();
        for (String instPkg : installedVersions) {
            String category;
            String vendorSuffix;
            if ("java".equalsIgnoreCase(tool)) {
                category = detectJavaCategory(instPkg);
                vendorSuffix = extractVendorSuffix(instPkg);
            } else {
                category = "Työkalu";
                vendorSuffix = "";
            }
            int major = extractMajorVersion(instPkg);
            InstalledGroupKey key = new InstalledGroupKey(tool.toLowerCase(), category, vendorSuffix.toLowerCase(), major);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(instPkg);
        }

        List<InstalledToolUpdateCandidate> candidates = new ArrayList<>();

        for (Map.Entry<InstalledGroupKey, List<String>> entry : groups.entrySet()) {
            InstalledGroupKey key = entry.getKey();
            List<String> pkgs = entry.getValue();

            // Find the newest installed version in this group
            String newestInstalled = pkgs.stream()
                    .max((p1, p2) -> SdkToolVersion.compareVersionStrings(
                            extractExactVersion(p1),
                            extractExactVersion(p2)
                    ))
                    .orElse(pkgs.get(0));

            // Find if there is an available version newer than newestInstalled
            Optional<SdkToolVersion> newerOpt = findNewerVersionForInstalled(tool, newestInstalled, availableVersions);
            if (newerOpt.isPresent()) {
                SdkToolVersion newer = newerOpt.get();

                String catDisplay;
                if ("java".equalsIgnoreCase(tool)) {
                    if ("JavaFX".equalsIgnoreCase(key.category())) {
                        catDisplay = "JavaFX (fx)";
                    } else if ("GraalVM".equalsIgnoreCase(key.category())) {
                        catDisplay = "GraalVM (gra)";
                    } else {
                        catDisplay = "Java Standard";
                    }
                } else {
                    catDisplay = "Työkalu";
                }

                int major = extractMajorVersion(newestInstalled);
                String exact = extractExactVersion(newestInstalled);

                candidates.add(new InstalledToolUpdateCandidate(
                        tool,
                        catDisplay,
                        newestInstalled,
                        major,
                        exact,
                        newer,
                        false
                ));
            }
        }

        return candidates;
    }

    private String extractVendorSuffix(String pkg) {
        if (pkg == null) return "";
        int dashIdx = pkg.lastIndexOf('-');
        if (dashIdx >= 0 && dashIdx < pkg.length() - 1) {
            return pkg.substring(dashIdx); // e.g. "-tem", "-amzn", "-graalce"
        }
        return "";
    }
}
