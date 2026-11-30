package com.metait.updatesdk2shscript.service;

import javafx.scene.image.Image;

import java.io.InputStream;
import java.text.MessageFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Internationalization service supporting 6 languages:
 * Finnish (fi), Swedish (sv), German (de), English (en), French (fr), Spanish (es).
 */
public class I18n {

    public record LanguageItem(String code, String flag, String name) {
        @Override
        public String toString() {
            return flag + " - " + code.toUpperCase();
        }

        public String getFullDisplay() {
            return flag + " - " + code.toUpperCase() + " (" + name + ")";
        }

        public Image getFlagImage() {
            return I18n.getFlagImage(code);
        }
    }

    public static final List<LanguageItem> SUPPORTED_LANGUAGES = List.of(
            new LanguageItem("fi", "🇫🇮", "Suomi"),
            new LanguageItem("en", "🇬🇧", "English"),
            new LanguageItem("sv", "🇸🇪", "Svenska"),
            new LanguageItem("de", "🇩🇪", "Deutsch"),
            new LanguageItem("fr", "🇫🇷", "Français"),
            new LanguageItem("es", "🇪🇸", "Español")
    );

    private static final Map<String, Image> FLAG_IMAGE_CACHE = new ConcurrentHashMap<>();

    public static Image getFlagImage(String langCode) {
        if (langCode == null) return null;
        String code = langCode.trim().toLowerCase();
        return FLAG_IMAGE_CACHE.computeIfAbsent(code, c -> {
            try {
                InputStream stream = I18n.class.getResourceAsStream("/com/metait/updatesdk2shscript/flags/" + c + ".png");
                if (stream != null) {
                    try (stream) {
                        return new Image(stream);
                    }
                }
            } catch (Exception ignored) {}
            return null;
        });
    }

    private static Locale currentLocale = Locale.of("fi");
    private static ResourceBundle bundle;
    private static final List<Runnable> listeners = new ArrayList<>();

    static {
        loadBundle(currentLocale);
    }

    public static synchronized void setLocale(Locale locale) {
        if (locale == null) return;
        currentLocale = locale;
        loadBundle(locale);
        for (Runnable l : new ArrayList<>(listeners)) {
            try {
                l.run();
            } catch (Exception ignored) {}
        }
    }

    public static synchronized void setLanguage(String langCode) {
        if (langCode == null || langCode.trim().isEmpty()) {
            setLocale(Locale.of("fi"));
            return;
        }
        setLocale(Locale.of(langCode.trim().toLowerCase()));
    }

    public static Locale getLocale() {
        return currentLocale;
    }

    public static String getLanguage() {
        return currentLocale.getLanguage();
    }

    public static LanguageItem getLanguageItem(String langCode) {
        if (langCode == null) return SUPPORTED_LANGUAGES.get(0);
        return SUPPORTED_LANGUAGES.stream()
                .filter(item -> item.code().equalsIgnoreCase(langCode.trim()))
                .findFirst()
                .orElse(SUPPORTED_LANGUAGES.get(0));
    }

    public static synchronized void addListener(Runnable listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public static synchronized void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    private static void loadBundle(Locale locale) {
        try {
            bundle = ResourceBundle.getBundle("com.metait.updatesdk2shscript.i18n.messages", locale);
        } catch (Exception e) {
            try {
                bundle = ResourceBundle.getBundle("com.metait.updatesdk2shscript.i18n.messages", Locale.ROOT);
            } catch (Exception ex) {
                bundle = null;
            }
        }
    }

    public static boolean has(String key) {
        if (bundle == null || key == null) return false;
        try {
            return bundle.containsKey(key);
        } catch (Exception e) {
            return false;
        }
    }

    public static String getOrDefault(String key, String def, Object... args) {
        if (bundle == null || !bundle.containsKey(key)) {
            if (args != null && args.length > 0) {
                return MessageFormat.format(def, args);
            }
            return def;
        }
        return get(key, args);
    }

    public static String get(String key, Object... args) {
        if (bundle == null) return key;
        try {
            String val = bundle.getString(key);
            if (args != null && args.length > 0) {
                return MessageFormat.format(val, args);
            }
            return val;
        } catch (MissingResourceException e) {
            return "!" + key + "!";
        }
    }
}
