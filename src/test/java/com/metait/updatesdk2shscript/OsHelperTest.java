package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.util.OsHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OsHelperTest {

    @Test
    void testResolveWorkingDirectoryFromFileAndDir(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("sample.sh");
        Files.writeString(file, "#!/bin/bash\necho hi\n");

        assertEquals(tempDir.toAbsolutePath().normalize(), OsHelper.resolveWorkingDirectory(file));
        assertEquals(tempDir.toAbsolutePath().normalize(), OsHelper.resolveWorkingDirectory(tempDir));
        assertNull(OsHelper.resolveWorkingDirectory(null));
    }

    @Test
    void testBuildOpenTerminalCommand(@TempDir Path tempDir) throws IOException {
        List<String> cmd = OsHelper.buildOpenTerminalCommand(tempDir);
        assertNotNull(cmd);
        assertFalse(cmd.isEmpty());

        if (OsHelper.isWindows()) {
            assertEquals("cmd.exe", cmd.get(0));
            assertTrue(cmd.contains("cmd.exe"));
        } else if (OsHelper.isMac()) {
            assertEquals("open", cmd.get(0));
            assertTrue(cmd.contains("Terminal"));
            assertTrue(cmd.contains(tempDir.toAbsolutePath().normalize().toString()));
        } else {
            assertTrue(cmd.contains("bash"), "Linux terminal command should launch bash: " + cmd);
        }
    }

    @Test
    void testDefaultExternalEditorDoesNotExecuteBatOrCmdOnWindows(@TempDir Path tempDir) throws IOException {
        Path batFile = tempDir.resolve("run.bat");
        Path cmdFile = tempDir.resolve("build.cmd");
        Path shFile = tempDir.resolve("start.sh");
        Files.writeString(batFile, "@echo off\n");
        Files.writeString(cmdFile, "@echo off\n");
        Files.writeString(shFile, "#!/bin/bash\n");

        // On current OS, verify default command is non-empty and references the target path
        List<String> batCmd = OsHelper.buildDefaultExternalEditorCommand(batFile);
        assertFalse(batCmd.isEmpty());
        assertTrue(batCmd.contains(batFile.toAbsolutePath().toString()));
        // Explicitly verify Windows behavior regardless of host OS
        List<String> winBatCmd = OsHelper.buildDefaultExternalEditorCommand(batFile, true, false);
        assertEquals("notepad.exe", winBatCmd.get(0), "Windows default editor must use notepad.exe for .bat so it does not execute it");
        assertEquals("notepad.exe", OsHelper.buildDefaultExternalEditorCommand(cmdFile, true, false).get(0));
        assertEquals("notepad.exe", OsHelper.buildDefaultExternalEditorCommand(shFile, true, false).get(0));

        // Verify Linux & macOS default commands
        assertEquals("xdg-open", OsHelper.buildDefaultExternalEditorCommand(shFile, false, false).get(0));
        assertEquals("open", OsHelper.buildDefaultExternalEditorCommand(shFile, false, true).get(0));
    }
}
