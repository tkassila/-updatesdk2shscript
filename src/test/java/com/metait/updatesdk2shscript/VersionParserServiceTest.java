package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.model.SdkToolVersion;
import com.metait.updatesdk2shscript.service.VersionParserService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class VersionParserServiceTest {

    private final VersionParserService parser = new VersionParserService();

    @Test
    public void testFindSdkUseLines() {
        String script = """
                #!/bin/bash
                # This is a comment
                # sdk use java 17.0.1-tem
                rem sdk use java 11.0.2-tem
                echo "Starting application"
                sdk use java 21.0.2.fx-librca
                sdk use maven 3.8.6
                """;

        List<VersionParserService.SdkUseMatch> matches = parser.findSdkUseLines(script);
        assertEquals(2, matches.size());

        VersionParserService.SdkUseMatch javaMatch = matches.get(0);
        assertEquals("java", javaMatch.getSdkTool());
        assertEquals("21.0.2.fx-librca", javaMatch.getVersionPackage());
        assertEquals(21, javaMatch.getMajorVersion());
        assertEquals("21.0.2", javaMatch.getExactVersion());
        assertEquals("fx", javaMatch.getGrepOption());

        VersionParserService.SdkUseMatch mavenMatch = matches.get(1);
        assertEquals("maven", mavenMatch.getSdkTool());
        assertEquals("3.8.6", mavenMatch.getVersionPackage());
        assertEquals(3, mavenMatch.getMajorVersion());
        assertEquals("3.8.6", mavenMatch.getExactVersion());
        assertEquals("", mavenMatch.getGrepOption());
    }

    @Test
    public void testParseJavaListOutput() {
        String listOutput = """
                ================================================================================
                Available Java Versions for Linux 64bit
                ================================================================================
                 Vendor        | Use | Version            | Identifier
                --------------------------------------------------------------------------------
                 Liberica      |   + | 21.0.5.fx-librca   | 21.0.5.fx-librca
                               |     | 21.0.2.fx-librca   | 21.0.2.fx-librca
                               | >   | 21.0.1             | 21.0.1-tem
                               |     | 17.0.9             | 17.0.9-tem
                """;

        List<SdkToolVersion> all = parser.parseSdkListOutput("java", listOutput, "");
        assertEquals(4, all.size());

        // Test with GREPOPTION = "fx"
        List<SdkToolVersion> fxOnly = parser.parseSdkListOutput("java", listOutput, "fx");
        assertEquals(2, fxOnly.size());
        assertEquals("21.0.5.fx-librca", fxOnly.get(0).getVersionPackage());
        assertTrue(fxOnly.get(0).isInstalled());
        assertFalse(fxOnly.get(0).isDefault());

        assertEquals("21.0.2.fx-librca", fxOnly.get(1).getVersionPackage());
        assertFalse(fxOnly.get(1).isInstalled());
    }

    @Test
    public void testParseNonJavaListOutput() {
        String listOutput = """
                ================================================================================
                Available Maven Versions
                ================================================================================
                     4.0.0-rc-7          3.9.9               3.8.4               3.2.5
                 > * 3.10.1              3.9.4               3.6.2               3.1.0
                ================================================================================
                """;

        List<SdkToolVersion> versions = parser.parseSdkListOutput("maven", listOutput, "");
        assertFalse(versions.isEmpty());

        boolean found3101 = versions.stream().anyMatch(v -> v.getVersionPackage().equals("3.10.1") && v.isInstalled() && v.isDefault());
        assertTrue(found3101, "Should find 3.10.1 as installed and default");
    }

    @Test
    public void testParseNonJavaListMajorVersion() {
        String listOutput = """
                ================================================================================
                Available Ant Versions
                ================================================================================
                     1.10.18             1.10.3
                 > * 1.10.17             1.10.2
                """;

        List<SdkToolVersion> versions = parser.parseSdkListOutput("ant", listOutput, "");
        assertEquals(4, versions.size());

        SdkToolVersion v11018 = versions.stream().filter(v -> v.getVersionPackage().equals("1.10.18")).findFirst().orElse(null);
        assertNotNull(v11018);
        assertEquals(1, v11018.getMajorVersion(), "Major version of 1.10.18 must be 1, not 18");
    }

    @Test
    public void testParseNonJavaListWithTrailingEmptyWhitespaceLines() {
        // Simulates jarviz output with multiple 80-space blank lines
        StringBuilder sb = new StringBuilder();
        sb.append("================================================================================\n");
        sb.append("Available Jarviz Versions\n");
        sb.append("================================================================================\n");
        sb.append(" > * 0.3.0                                                                      \n");
        sb.append("     0.2.0                                                                      \n");
        for (int i = 0; i < 30; i++) {
            sb.append("                                                                                \n");
        }
        sb.append("================================================================================\n");

        long start = System.currentTimeMillis();
        List<SdkToolVersion> versions = parser.parseSdkListOutput("jarviz", sb.toString(), "");
        long duration = System.currentTimeMillis() - start;

        assertEquals(2, versions.size());
        assertTrue(duration < 200, "Parsing must complete quickly without backtracking hang, took: " + duration + " ms");
        assertEquals("0.3.0", versions.get(0).getVersionPackage());
        assertTrue(versions.get(0).isInstalled());
        assertTrue(versions.get(0).isDefault());
    }
}
