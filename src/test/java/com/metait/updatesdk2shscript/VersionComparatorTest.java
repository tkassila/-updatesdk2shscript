package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.model.SdkToolVersion;
import com.metait.updatesdk2shscript.service.VersionComparator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class VersionComparatorTest {

    @Test
    public void testFindNewerVersionSameMajorAndVendor() {
        VersionComparator comparator = new VersionComparator();

        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("java", "21.0.1-tem", "21.0.1", 21, false, false),
                new SdkToolVersion("java", "21.0.2-tem", "21.0.2", 21, true, false),
                new SdkToolVersion("java", "21.0.5-tem", "21.0.5", 21, false, false),
                new SdkToolVersion("java", "22.0.1-tem", "22.0.1", 22, false, false),
                new SdkToolVersion("java", "21.0.5.fx-librca", "21.0.5", 21, false, false)
        );

        Optional<SdkToolVersion> newer = comparator.findNewerVersion("21.0.2-tem", 21, "21.0.2", available);
        assertTrue(newer.isPresent());
        assertEquals("21.0.5-tem", newer.get().getVersionPackage());
        assertEquals("21.0.5", newer.get().getExactVersion());
    }

    @Test
    public void testNoNewerVersionWhenAlreadyAtHighest() {
        VersionComparator comparator = new VersionComparator();

        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("java", "21.0.1-tem", "21.0.1", 21, false, false),
                new SdkToolVersion("java", "21.0.5-tem", "21.0.5", 21, true, false)
        );

        Optional<SdkToolVersion> newer = comparator.findNewerVersion("21.0.5-tem", 21, "21.0.5", available);
        assertFalse(newer.isPresent(), "Should not report an update when already on the latest 21 version");
    }

    @Test
    public void testCompareVersionStrings() {
        assertTrue(SdkToolVersion.compareVersionStrings("21.0.5", "21.0.2") > 0);
        assertTrue(SdkToolVersion.compareVersionStrings("21.0.2", "21.0.5") < 0);
        assertEquals(0, SdkToolVersion.compareVersionStrings("21.0.5", "21.0.5"));
        assertTrue(SdkToolVersion.compareVersionStrings("3.10.1", "3.9.6") > 0);
    }

    @Test
    public void testFindNewerVersionForInstalledJavaFxSeparated() {
        VersionComparator comparator = new VersionComparator();

        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("java", "21.0.13.1+5-librca", "21.0.13.1", 21, false, false),
                new SdkToolVersion("java", "21.0.13.1-fx+5-librca", "21.0.13.1-fx+5", 21, false, false),
                new SdkToolVersion("java", "21.0.11.fx-librca", "21.0.11.fx", 21, true, false),
                new SdkToolVersion("java", "21.0.0.0-graal", "21.0.0.0", 21, false, false),
                new SdkToolVersion("java", "21.0.6-tem", "21.0.6", 21, false, false)
        );

        // When checking installed JavaFX 21.0.11.fx-librca, it should ONLY match JavaFX Liberica
        Optional<SdkToolVersion> newer = comparator.findNewerVersionForInstalled("java", "21.0.11.fx-librca", available);
        assertTrue(newer.isPresent());
        assertEquals("21.0.13.1-fx+5-librca", newer.get().getVersionPackage());
    }

    @Test
    public void testFindNewerVersionForInstalledGraalVMSeparated() {
        VersionComparator comparator = new VersionComparator();

        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("java", "25.0.5.1+5-librca", "25.0.5.1", 25, false, false),
                new SdkToolVersion("java", "25.6.5.1-graal", "25.6.5.1", 25, false, false),
                new SdkToolVersion("java", "25.6.5.1-graalce", "25.6.5.1", 25, false, false),
                new SdkToolVersion("java", "25.5.5.0+3-graalce", "25.5.5.0", 25, true, false)
        );

        // When checking installed GraalVM CE 25.5.5.0+3-graalce, it should ONLY match GraalVM CE
        Optional<SdkToolVersion> newer = comparator.findNewerVersionForInstalled("java", "25.5.5.0+3-graalce", available);
        assertTrue(newer.isPresent());
        assertEquals("25.6.5.1-graalce", newer.get().getVersionPackage());
    }

    @Test
    public void testFindNewerVersionForInstalledStandardJavaSeparated() {
        VersionComparator comparator = new VersionComparator();

        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("java", "21.0.13.1-fx+5-librca", "21.0.13.1-fx+5", 21, false, false),
                new SdkToolVersion("java", "21.0.5-tem", "21.0.5", 21, true, false),
                new SdkToolVersion("java", "21.0.6-tem", "21.0.6", 21, false, false)
        );

        // When checking installed Standard Java 21.0.5-tem, it should find 21.0.6-tem and NOT JavaFX
        Optional<SdkToolVersion> newer = comparator.findNewerVersionForInstalled("java", "21.0.5-tem", available);
        assertTrue(newer.isPresent());
        assertEquals("21.0.6-tem", newer.get().getVersionPackage());
    }

    @Test
    public void testFindNewerVersionForNonJavaTool() {
        VersionComparator comparator = new VersionComparator();

        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("maven", "3.9.5", "3.9.5", 3, false, false),
                new SdkToolVersion("maven", "3.9.6", "3.9.6", 3, true, false),
                new SdkToolVersion("maven", "3.9.9", "3.9.9", 3, false, false),
                new SdkToolVersion("maven", "4.0.0-alpha-13", "4.0.0", 4, false, false)
        );

        // When checking maven 3.9.6, it should find 3.9.9 (same major version 3)
        Optional<SdkToolVersion> newer = comparator.findNewerVersionForInstalled("maven", "3.9.6", available);
        assertTrue(newer.isPresent());
        assertEquals("3.9.9", newer.get().getVersionPackage());
    }

    @Test
    public void testFindInstalledUpdatesOnlyComparesNewestInstalledJavaFx() {
        VersionComparator comparator = new VersionComparator();

        List<String> installed = List.of(
                "11.0.33.0-fx+11-librca",
                "11.0.33.1-fx+5-librca",
                "17.0.19.fx-librca",
                "21.0.11.fx-librca",
                "21.0.13.1-fx+5-librca"
        );

        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("java", "11.0.33.0-fx+11-librca", "11.0.33.0", 11, true, false),
                new SdkToolVersion("java", "11.0.33.1-fx+5-librca", "11.0.33.1", 11, true, false),
                new SdkToolVersion("java", "17.0.19.fx-librca", "17.0.19", 17, true, false),
                new SdkToolVersion("java", "17.0.21.1-fx+5-librca", "17.0.21.1", 17, false, false),
                new SdkToolVersion("java", "21.0.11.fx-librca", "21.0.11", 21, true, false),
                new SdkToolVersion("java", "21.0.13.1-fx+5-librca", "21.0.13.1", 21, true, false)
        );

        var updates = comparator.findInstalledUpdates("java", installed, available);
        // Only 17 should have an update, because 11 and 21 are already at the latest available version
        assertEquals(1, updates.size());
        assertEquals("17.0.19.fx-librca", updates.get(0).getInstalledVersion());
        assertEquals("17.0.21.1-fx+5-librca", updates.get(0).getNewerVersionPackage());
    }

    @Test
    public void testFindInstalledUpdatesGradleOnlyNewestPerMajor() {
        VersionComparator comparator = new VersionComparator();

        List<String> installed = List.of("8.3", "8.5", "8.14.3", "9.7.1");
        List<SdkToolVersion> available = List.of(
                new SdkToolVersion("gradle", "8.14.3", "8.14.3", 8, true, false),
                new SdkToolVersion("gradle", "8.14.8", "8.14.8", 8, false, false),
                new SdkToolVersion("gradle", "9.7.1", "9.7.1", 9, true, false),
                new SdkToolVersion("gradle", "9.9.3", "9.9.3", 9, false, false)
        );

        var updates = comparator.findInstalledUpdates("gradle", installed, available);
        // Should only return 2 updates: 8.14.3 -> 8.14.8 and 9.7.1 -> 9.9.3
        assertEquals(2, updates.size());
        assertEquals("8.14.3", updates.get(0).getInstalledVersion());
        assertEquals("8.14.8", updates.get(0).getNewerVersionPackage());
        assertEquals("9.7.1", updates.get(1).getInstalledVersion());
        assertEquals("9.9.3", updates.get(1).getNewerVersionPackage());
    }

    @Test
    public void testSdkUpdateCandidateIsReallyNewer() {
        SdkToolVersion newer = new SdkToolVersion("java", "21.0.13.1-fx+5-librca", "21.0.13.1-fx+5", 21, false, false);
        com.metait.updatesdk2shscript.model.SdkUpdateCandidate candidate1 =
                new com.metait.updatesdk2shscript.model.SdkUpdateCandidate(
                        null, null, 1, "sdk use java 21.0.5.fx-librca",
                        "java", "21.0.5.fx-librca", 21, "21.0.5", newer, "sdk use java 21.0.13.1-fx+5-librca"
                );
        assertTrue(candidate1.isReallyNewer());

        com.metait.updatesdk2shscript.model.SdkUpdateCandidate candidateSame =
                new com.metait.updatesdk2shscript.model.SdkUpdateCandidate(
                        null, null, 1, "sdk use java 21.0.13.1-fx+5-librca",
                        "java", "21.0.13.1-fx+5-librca", 21, "21.0.13.1", newer, "sdk use java 21.0.13.1-fx+5-librca"
                );
        assertFalse(candidateSame.isReallyNewer());
    }
}
