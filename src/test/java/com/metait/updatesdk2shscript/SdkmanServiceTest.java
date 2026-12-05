package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.service.SdkmanService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class SdkmanServiceTest {

    @Test
    public void testIsVersionInstalled(@TempDir Path tempDir) throws IOException {
        Path candidates = tempDir.resolve("candidates");
        Path javaCandidate = candidates.resolve("java");
        Path installedVersion = javaCandidate.resolve("21.0.11.fx-librca");
        Files.createDirectories(installedVersion);

        SdkmanService service = new SdkmanService(tempDir);
        assertTrue(service.isVersionInstalled("java", "21.0.11.fx-librca"));
        assertFalse(service.isVersionInstalled("java", "21.0.2-tem"));
        assertFalse(service.isVersionInstalled("maven", "3.9.6"));
    }

    @Test
    public void testSdkUpdateCandidateTracksMissingActivePackage(@TempDir Path tempDir) throws IOException {
        Path candidates = tempDir.resolve("candidates");
        Files.createDirectories(candidates.resolve("java").resolve("21.0.13.1-fx+5-librca"));

        SdkmanService service = new SdkmanService(tempDir);
        Path script = tempDir.resolve("run.sh");
        Files.writeString(script, "#!/bin/bash\nsdk use java 21.0.5.fx-librca\n");

        com.metait.updatesdk2shscript.model.ScriptItem item = new com.metait.updatesdk2shscript.model.ScriptItem(script);
        com.metait.updatesdk2shscript.model.SdkUpdateCandidate missingCandidate =
                new com.metait.updatesdk2shscript.model.SdkUpdateCandidate(
                        item, script, 2, "sdk use java 21.0.5.fx-librca",
                        "java", "21.0.5.fx-librca", 21, "21.0.5", null, ""
                );
        missingCandidate.setCurrentVersionInstalled(service.isVersionInstalled("java", "21.0.5.fx-librca"));
        assertFalse(missingCandidate.isCurrentVersionInstalled(),
                "Uninstalled active 'sdk use' package must be flagged so script cell turns red");

        // Once script is fixed to an installed version
        missingCandidate.setCurrentVersionInstalled(service.isVersionInstalled("java", "21.0.13.1-fx+5-librca"));
        assertTrue(missingCandidate.isCurrentVersionInstalled(),
                "Installed 'sdk use' package clears the missing-package flag");
    }
}
