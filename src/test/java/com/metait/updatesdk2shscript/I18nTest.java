package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.service.I18n;
import com.metait.updatesdk2shscript.service.SettingsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class I18nTest {

    private String originalLang;

    @BeforeEach
    void setUp() {
        originalLang = I18n.getLanguage();
    }

    @AfterEach
    void tearDown() {
        I18n.setLanguage(originalLang);
    }

    @Test
    void testSupportedLanguagesCountAndCodes() {
        List<I18n.LanguageItem> languages = I18n.SUPPORTED_LANGUAGES;
        assertEquals(6, languages.size());

        List<String> codes = languages.stream().map(I18n.LanguageItem::code).toList();
        assertTrue(codes.contains("fi"));
        assertTrue(codes.contains("en"));
        assertTrue(codes.contains("sv"));
        assertTrue(codes.contains("de"));
        assertTrue(codes.contains("fr"));
        assertTrue(codes.contains("es"));
    }

    @Test
    void testLanguageItemFormatFlagAndCode() {
        I18n.LanguageItem fi = I18n.getLanguageItem("fi");
        assertEquals("🇫🇮 - FI", fi.toString());

        I18n.LanguageItem en = I18n.getLanguageItem("en");
        assertEquals("🇬🇧 - EN", en.toString());

        I18n.LanguageItem sv = I18n.getLanguageItem("sv");
        assertEquals("🇸🇪 - SV", sv.toString());

        I18n.LanguageItem de = I18n.getLanguageItem("de");
        assertEquals("🇩🇪 - DE", de.toString());

        I18n.LanguageItem fr = I18n.getLanguageItem("fr");
        assertEquals("🇫🇷 - FR", fr.toString());

        I18n.LanguageItem es = I18n.getLanguageItem("es");
        assertEquals("🇪🇸 - ES", es.toString());
    }

    @Test
    void testFinnishTranslations() {
        I18n.setLanguage("fi");
        assertEquals("Editoi", I18n.get("tab.edit"));
        assertEquals("Asetukset", I18n.get("tab.settings"));
        assertEquals("Ohje", I18n.get("tab.help"));
        assertTrue(I18n.get("tab5.help_content").contains("UpdateSdk2ShScript"));
    }

    @Test
    void testEnglishTranslations() {
        I18n.setLanguage("en");
        assertEquals("Edit", I18n.get("tab.edit"));
        assertEquals("Settings", I18n.get("tab.settings"));
        assertEquals("Help", I18n.get("tab.help"));
        assertTrue(I18n.get("tab5.help_content").contains("User Guide"));
    }

    @Test
    void testSwedishTranslations() {
        I18n.setLanguage("sv");
        assertEquals("Redigera", I18n.get("tab.edit"));
        assertEquals("Inställningar", I18n.get("tab.settings"));
        assertEquals("Hjälp", I18n.get("tab.help"));
        assertTrue(I18n.get("tab5.help_content").contains("Användarhandbok"));
    }

    @Test
    void testGermanTranslations() {
        I18n.setLanguage("de");
        assertEquals("Bearbeiten", I18n.get("tab.edit"));
        assertEquals("Einstellungen", I18n.get("tab.settings"));
        assertEquals("Hilfe", I18n.get("tab.help"));
        assertTrue(I18n.get("tab5.help_content").contains("Benutzerhandbuch"));
    }

    @Test
    void testFrenchTranslations() {
        I18n.setLanguage("fr");
        assertEquals("Éditer", I18n.get("tab.edit"));
        assertEquals("Paramètres", I18n.get("tab.settings"));
        assertEquals("Aide", I18n.get("tab.help"));
        assertTrue(I18n.get("tab5.help_content").contains("Guide de l'utilisateur"));
    }

    @Test
    void testSpanishTranslations() {
        I18n.setLanguage("es");
        assertEquals("Editar", I18n.get("tab.edit"));
        assertEquals("Configuración", I18n.get("tab.settings"));
        assertEquals("Ayuda", I18n.get("tab.help"));
        assertTrue(I18n.get("tab5.help_content").contains("Guía del usuario"));
    }

    @Test
    void testMessageFormattingWithArgs() {
        I18n.setLanguage("fi");
        String formatted = I18n.get("root.count", 5);
        assertEquals("(5 hakemistoa tallennettu)", formatted);

        I18n.setLanguage("en");
        formatted = I18n.get("root.count", 5);
        assertEquals("(5 directories saved)", formatted);
    }

    @Test
    void testSettingsServiceLanguagePersistence() {
        SettingsService service = new SettingsService();
        String current = service.getLanguage();
        assertNotNull(current);

        service.saveLanguage("de");
        assertEquals("de", service.getLanguage());

        // Restore
        service.saveLanguage(current);
    }

    @Test
    void testFlagImagesAvailableForAllLanguages() {
        for (I18n.LanguageItem item : I18n.SUPPORTED_LANGUAGES) {
            javafx.scene.image.Image img = I18n.getFlagImage(item.code());
            assertNotNull(img, "Flag image should exist for language: " + item.code());
            assertTrue(img.getWidth() > 0, "Flag image width should be > 0 for " + item.code());
            assertTrue(img.getHeight() > 0, "Flag image height should be > 0 for " + item.code());
            assertNotNull(item.getFlagImage(), "item.getFlagImage() should return image for " + item.code());

            I18n.setLanguage(item.code());
            assertFalse(I18n.get("tab1.btn.terminal").startsWith("!"),
                    "tab1.btn.terminal translation must exist for " + item.code());
            assertFalse(I18n.get("status.opened_terminal", "/tmp").startsWith("!"),
                    "status.opened_terminal translation must exist for " + item.code());
            assertFalse(I18n.get("tab2.status.current_missing").startsWith("!"),
                    "tab2.status.current_missing translation must exist for " + item.code());
            assertTrue(I18n.get("tab2.tooltip.missing_installed", "java", "21.0.5-tem").contains("21.0.5-tem"),
                    "tab2.tooltip.missing_installed should format tool & version for " + item.code());
            assertFalse(I18n.get("tab2.status.path_missing").startsWith("!"),
                    "tab2.status.path_missing translation must exist for " + item.code());
            assertTrue(I18n.get("tab2.tooltip.missing_path", "~/.sdkman/candidates/java/17.0.5-tem").contains("17.0.5-tem"),
                    "tab2.tooltip.missing_path should format path for " + item.code());
            assertFalse(I18n.get("tab.flutter_jdk").startsWith("!"),
                    "tab.flutter_jdk translation must exist for " + item.code());
            assertFalse(I18n.get("flutter.btn.fix").startsWith("!"),
                    "flutter.btn.fix translation must exist for " + item.code());
            assertFalse(I18n.get("flutter.btn.terminal").startsWith("!"),
                    "flutter.btn.terminal translation must exist for " + item.code());
            assertFalse(I18n.get("flutter.btn.open_root").startsWith("!"),
                    "flutter.btn.open_root translation must exist for " + item.code());
            assertFalse(I18n.get("flutter.btn.scan_subdirs").startsWith("!"),
                    "flutter.btn.scan_subdirs translation must exist for " + item.code());
        }
    }
}
