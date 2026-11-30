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
}
