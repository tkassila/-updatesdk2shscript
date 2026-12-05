package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.service.SettingsService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class SettingsServiceTest {

    @Test
    public void testExternalEditorSetting() {
        SettingsService service = new SettingsService();
        String original = service.getExternalEditor();

        try {
            service.saveExternalEditor("/usr/bin/gedit");
            assertEquals("/usr/bin/gedit", service.getExternalEditor());

            service.saveExternalEditor("code");
            assertEquals("code", service.getExternalEditor());

            service.saveExternalEditor("");
            assertEquals("", service.getExternalEditor());
        } finally {
            // Restore original
            service.saveExternalEditor(original);
        }
    }

    @Test
    public void testFlutterRootDirectorySetting(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tempDir) {
        SettingsService service = new SettingsService();
        String original = service.getFlutterRootDirectory();
        try {
            service.saveFlutterRootDirectory(tempDir.toAbsolutePath().toString());
            assertEquals(tempDir.toAbsolutePath().normalize().toString(), service.getFlutterRootDirectory());

            // Verify a fresh SettingsService instance (simulating next app launch) reads the saved directory
            SettingsService freshService = new SettingsService();
            assertEquals(tempDir.toAbsolutePath().normalize().toString(), freshService.getFlutterRootDirectory());

            service.saveFlutterRootDirectory("");
            assertEquals("", service.getFlutterRootDirectory());
        } finally {
            service.saveFlutterRootDirectory(original);
        }
    }
}
