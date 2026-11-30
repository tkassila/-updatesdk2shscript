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
}
