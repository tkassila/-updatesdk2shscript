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

    @Test
    public void testFindMissingSdkmanPathsInScripts(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tempDir) throws java.io.IOException {
        java.nio.file.Path sdkmanDir = tempDir.resolve(".sdkman");
        java.nio.file.Path existingJava = sdkmanDir.resolve("candidates/java/21.0.13-tem");
        java.nio.file.Files.createDirectories(existingJava);
        java.nio.file.Path initScript = sdkmanDir.resolve("bin/sdkman-init.sh");
        java.nio.file.Files.createDirectories(initScript.getParent());
        java.nio.file.Files.writeString(initScript, "#!/bin/bash\n");

        String scriptContent = """
                #!/bin/bash
                # Commented broken path should be ignored:
                # export JAVA_HOME=$HOME/.sdkman/candidates/java/8.0.0-commented
                rem set JAVA_HOME=%USERPROFILE%\\.sdkman\\candidates\\java\\8.0.0-rem
                source "$HOME/.sdkman/bin/sdkman-init.sh"
                export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13-tem"
                export DYNAMIC_HOME="$HOME/.sdkman/candidates/java/$MY_JAVA_VER"
                export OLD_JAVA="$HOME/.sdkman/candidates/java/17.0.5-tem"
                export PATH="$SDKMAN_DIR/candidates/maven/3.8.1/bin:$PATH"
                export GRADLE_HOME="${SDKMAN_CANDIDATES_DIR}/gradle/7.6"
                set WIN_JAVA=%USERPROFILE%\\.sdkman\\candidates\\java\\11.0.1-tem
                """;

        List<VersionParserService.SdkmanPathMatch> missing = parser.findMissingSdkmanPaths(scriptContent, sdkmanDir);
        assertEquals(4, missing.size(), "Expected 4 missing SDKMAN path references, found: " + missing.size());

        assertEquals("java", missing.get(0).getSdkTool());
        assertEquals("17.0.5-tem", missing.get(0).getVersionPackage());
        assertEquals(8, missing.get(0).getLineNumber());

        assertEquals("maven", missing.get(1).getSdkTool());
        assertEquals("3.8.1", missing.get(1).getVersionPackage());

        assertEquals("gradle", missing.get(2).getSdkTool());
        assertEquals("7.6", missing.get(2).getVersionPackage());

        assertEquals("java", missing.get(3).getSdkTool());
        assertEquals("11.0.1-tem", missing.get(3).getVersionPackage());

        // Verify SdkUpdateCandidate.hasScriptError() reflects missing SDKMAN path until cleared
        com.metait.updatesdk2shscript.model.SdkUpdateCandidate c =
                new com.metait.updatesdk2shscript.model.SdkUpdateCandidate(
                        null, tempDir.resolve("test.sh"), 8, missing.get(0).getLine(),
                        "java", "17.0.5-tem", 0, "", null, "");
        assertFalse(c.hasScriptError());
        c.setMissingSdkmanPath(missing.get(0).getRawPath());
        assertTrue(c.hasMissingSdkmanPath());
        assertTrue(c.hasScriptError());
        c.setMissingSdkmanPath(null);
        assertFalse(c.hasScriptError());
    }
}
