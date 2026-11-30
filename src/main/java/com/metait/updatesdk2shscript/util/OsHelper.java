package com.metait.updatesdk2shscript.util;

public final class OsHelper {
    private static final String OS = System.getProperty("os.name", "").toLowerCase();

    private OsHelper() {}

    public static boolean isWindows() {
        return OS.contains("win");
    }

    public static boolean isMac() {
        return OS.contains("mac");
    }

    public static boolean isLinux() {
        return OS.contains("linux") || OS.contains("nix") || OS.contains("nux");
    }
}
