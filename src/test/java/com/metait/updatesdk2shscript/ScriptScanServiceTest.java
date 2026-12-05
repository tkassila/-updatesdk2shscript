package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.model.ScriptItem;
import com.metait.updatesdk2shscript.service.ScriptScanService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ScriptScanServiceTest {

    @Test
    public void testScanAndResolveDesktopTarget(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        // Create a target script
        Path scriptPath = tempDir.resolve("run_app.sh");
        Files.writeString(scriptPath, """
                #!/bin/bash
                echo "Running"
                sdk use java 21.0.2-tem
                """);

        // Create a desktop shortcut referencing the script
        Path desktopPath = tempDir.resolve("MyApp.desktop");
        Files.writeString(desktopPath, """
                [Desktop Entry]
                Type=Application
                Name=MyApp
                Exec="run_app.sh"
                """);

        List<ScriptItem> items = scanService.scanDirectory(tempDir);
        assertFalse(items.isEmpty());

        boolean foundScript = items.stream().anyMatch(i -> i.getFileName().equals("run_app.sh"));
        assertTrue(foundScript, "Should find run_app.sh");

        Path resolved = scanService.resolveDesktopTarget(desktopPath);
        assertEquals(scriptPath.toAbsolutePath().normalize(), resolved.toAbsolutePath().normalize());
    }

    @Test
    public void testScanMultipleDirectories(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        Path dir1 = tempDir.resolve("dir1");
        Path dir2 = tempDir.resolve("dir2");
        Files.createDirectories(dir1);
        Files.createDirectories(dir2);

        Files.writeString(dir1.resolve("script1.sh"), "echo 1");
        Files.writeString(dir2.resolve("script2.sh"), "echo 2");

        List<ScriptItem> items = scanService.scanDirectories(List.of(dir1, dir2));
        assertEquals(2, items.size());
        assertTrue(items.stream().anyMatch(i -> i.getFileName().equals("script1.sh")));
        assertTrue(items.stream().anyMatch(i -> i.getFileName().equals("script2.sh")));
    }

    @Test
    public void testFindReferencedScriptWithSdkUse(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();
        com.metait.updatesdk2shscript.service.VersionParserService parser = new com.metait.updatesdk2shscript.service.VersionParserService();

        Path envScript = tempDir.resolve("setenv.sh");
        Files.writeString(envScript, """
                #!/bin/bash
                sdk use java 21.0.2-tem
                """);

        Path mainScript = tempDir.resolve("start.sh");
        Files.writeString(mainScript, """
                #!/bin/bash
                # Comment line should be ignored:
                # source ./ignored.sh
                source ./setenv.sh
                echo "App started"
                """);

        List<Path> refScripts = scanService.findSameOsReferencedScripts(mainScript);
        assertEquals(1, refScripts.size());
        assertEquals("setenv.sh", refScripts.get(0).getFileName().toString());

        String envContent = Files.readString(refScripts.get(0));
        var matches = parser.findSdkUseLines(envContent);
        assertEquals(1, matches.size());
        assertEquals("java", matches.get(0).getSdkTool());
        assertEquals("21.0.2-tem", matches.get(0).getVersionPackage());
    }

    @Test
    public void testFindReferencedScriptsInLine(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        Path helperScript = tempDir.resolve("helper.sh");
        Files.writeString(helperScript, "echo helper");

        Path mainScript = tempDir.resolve("main.sh");
        Files.writeString(mainScript, "echo main");

        // Line with referenced script
        List<Path> found = scanService.findReferencedScriptsInLine(mainScript, "source ./helper.sh");
        assertEquals(1, found.size());
        assertEquals(helperScript.toAbsolutePath().normalize(), found.get(0).toAbsolutePath().normalize());

        // Line without referenced script
        List<Path> none = scanService.findReferencedScriptsInLine(mainScript, "echo 'just some command'");
        assertTrue(none.isEmpty());
    }

    @Test
    public void testScanDirectoryCapturesReferencedFrom(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        Path helperScript = tempDir.resolve("helper.sh");
        Files.writeString(helperScript, "echo helper");

        Path mainScript = tempDir.resolve("main.sh");
        Files.writeString(mainScript, "source ./helper.sh");

        List<ScriptItem> items = scanService.scanDirectory(tempDir);
        ScriptItem helperItem = items.stream()
                .filter(i -> i.getFileName().equals("helper.sh"))
                .findFirst()
                .orElse(null);

        assertNotNull(helperItem);
        assertTrue(helperItem.isReferenced());
        assertFalse(helperItem.getReferencedFromList().isEmpty());
        assertEquals(mainScript.toAbsolutePath().normalize(), helperItem.getReferencedFrom());
    }

    @Test
    public void testResolveUrlTarget(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        Path batScript = tempDir.resolve("start_app.bat");
        Files.writeString(batScript, "@echo off\ncall sdk use java 21.0.2-tem\n");

        Path urlFile = tempDir.resolve("AppShortcut.url");
        Files.writeString(urlFile, "[InternetShortcut]\nURL=file:///" + batScript.toAbsolutePath().toString().replace('\\', '/') + "\n");

        Path resolved = scanService.resolveShortcutTarget(urlFile);
        assertEquals(batScript.toAbsolutePath().normalize(), resolved.toAbsolutePath().normalize());
    }

    @Test
    public void testResolveLnkTarget(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        Path batScript = tempDir.resolve("runner.bat");
        Files.writeString(batScript, "@echo off\ncall sdk use java 17.0.10-tem\n");

        // Create a simulated .lnk binary file containing the path string
        Path lnkFile = tempDir.resolve("Runner.lnk");
        byte[] header = new byte[]{0x4C, 0x00, 0x02, 0x00}; // standard .lnk header
        byte[] pathBytes = batScript.toAbsolutePath().toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        byte[] lnkBytes = new byte[header.length + pathBytes.length + 10];
        System.arraycopy(header, 0, lnkBytes, 0, header.length);
        System.arraycopy(pathBytes, 0, lnkBytes, header.length, pathBytes.length);
        Files.write(lnkFile, lnkBytes);

        Path resolved = scanService.resolveShortcutTarget(lnkFile);
        assertEquals(batScript.toAbsolutePath().normalize(), resolved.toAbsolutePath().normalize());
    }

    @Test
    public void testWindowsBatchFileSdkUseParsing(@TempDir Path tempDir) throws IOException {
        com.metait.updatesdk2shscript.service.VersionParserService parser = new com.metait.updatesdk2shscript.service.VersionParserService();

        String batchContent = """
                @echo off
                rem Initialize environment
                call sdk use java 21.0.2-tem rem using temurin
                call other_tool.cmd
                """;

        var matches = parser.findSdkUseLines(batchContent);
        assertEquals(1, matches.size());
        assertEquals("java", matches.get(0).getSdkTool());
        assertEquals("21.0.2-tem", matches.get(0).getVersionPackage());
    }

    @Test
    public void testDesktopItemEditableFileIsDesktopItselfNotReferencedScript(@TempDir Path tempDir) throws IOException {
        Path scriptPath = tempDir.resolve("launch.sh");
        Files.writeString(scriptPath, "#!/bin/bash\necho hello\n");

        Path desktopPath = tempDir.resolve("LaunchApp.desktop");
        Files.writeString(desktopPath, """
                [Desktop Entry]
                Type=Application
                Name=LaunchApp
                Exec=bash %s
                """.formatted(scriptPath.toAbsolutePath()));

        ScriptItem desktopItem = new ScriptItem(desktopPath, scriptPath, false);
        com.metait.updatesdk2shscript.controller.MainController controller =
                new com.metait.updatesdk2shscript.controller.MainController();

        Path editable = controller.getEditableFilePath(desktopItem);
        assertEquals(desktopPath.toAbsolutePath().normalize(), editable,
                ".desktop item must edit the .desktop file itself, not the referenced .sh script");
        assertEquals(scriptPath.toAbsolutePath().normalize(), desktopItem.getResolvedTargetPath(),
                "Resolved target path should still point to the referenced .sh script for SDK scanning");
    }

    @Test
    public void testFindReferencedScriptsInDesktopExecLines(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        Path spacedDir = tempDir.resolve("my scripts");
        Files.createDirectories(spacedDir);
        Path spacedScript = spacedDir.resolve("start app.sh");
        Files.writeString(spacedScript, "#!/bin/bash\necho spaced\n");

        Path bashScript = tempDir.resolve("runner.bash");
        Files.writeString(bashScript, "#!/bin/bash\necho bash\n");

        Path workDir = tempDir.resolve("workdir");
        Files.createDirectories(workDir);
        Path relativeScript = workDir.resolve("rel_start.sh");
        Files.writeString(relativeScript, "#!/bin/bash\necho rel\n");

        Path desktopFile = tempDir.resolve("App.desktop");
        String desktopContent = """
                [Desktop Entry]
                Type=Application
                Name=MyApp
                Path=%s
                Exec=bash %s
                """.formatted(workDir.toAbsolutePath(), bashScript.toAbsolutePath());
        Files.writeString(desktopFile, desktopContent);

        // 1. Exec with bash and .bash file
        String execBashLine = "Exec=bash " + bashScript.toAbsolutePath();
        var foundBash = scanService.findReferencedScriptAtPosition(desktopFile, desktopContent, execBashLine, execBashLine.length() - 2);
        assertTrue(foundBash.isPresent());
        assertEquals(bashScript.toAbsolutePath().normalize(), foundBash.get());

        // 2. Quoted path containing spaces
        String execQuotedLine = "Exec=\"" + spacedScript.toAbsolutePath() + "\"";
        var foundQuoted = scanService.findReferencedScriptAtPosition(desktopFile, desktopContent, execQuotedLine, 10);
        assertTrue(foundQuoted.isPresent());
        assertEquals(spacedScript.toAbsolutePath().normalize(), foundQuoted.get());

        // 3. Relative script resolved via .desktop Path= entry
        String execRelLine = "Exec=bash rel_start.sh";
        var foundRel = scanService.findReferencedScriptAtPosition(desktopFile, desktopContent, execRelLine, 12);
        assertTrue(foundRel.isPresent());
        assertEquals(relativeScript.toAbsolutePath().normalize(), foundRel.get());

        // 4. Non-script line in .desktop returns empty
        var foundName = scanService.findReferencedScriptAtPosition(desktopFile, desktopContent, "Name=MyApp", 5);
        assertTrue(foundName.isEmpty());

        // 5. Multiple scripts on one line -> picks the one under the caret
        String multiLine = "Exec=bash -c \"" + bashScript.toAbsolutePath() + " && " + relativeScript.toAbsolutePath() + "\"";
        int idxSecond = multiLine.indexOf(relativeScript.getFileName().toString());
        var foundSecond = scanService.findReferencedScriptAtPosition(desktopFile, desktopContent, multiLine, idxSecond);
        assertTrue(foundSecond.isPresent());
        assertEquals(relativeScript.toAbsolutePath().normalize(), foundSecond.get());
    }

    @Test
    public void testBatAndCmdReferencedScriptsAndTargetDirectoryForCtrlT(@TempDir Path tempDir) throws IOException {
        ScriptScanService scanService = new ScriptScanService();

        Path subDir = tempDir.resolve("tools");
        Files.createDirectories(subDir);
        Path helperBat = subDir.resolve("setup_env.bat");
        Files.writeString(helperBat, "@echo off\n@call sdk use java 21.0.2-tem\n");

        Path helperCmd = subDir.resolve("deploy.cmd");
        Files.writeString(helperCmd, "@echo off\necho deploy\n");

        Path mainBat = tempDir.resolve("main.bat");
        String batContent = """
                @echo off
                @rem call ignored.bat
                call %~dp0tools\\setup_env.bat
                call "%~dp0\\tools\\deploy.cmd"
                """;
        Files.writeString(mainBat, batContent);

        // Scan finds both .bat and .cmd references and ignores @rem
        List<Path> refs = scanService.findReferencedScripts(mainBat);
        assertTrue(refs.contains(helperBat.toAbsolutePath().normalize()), "Should resolve %~dp0 .bat reference");
        assertTrue(refs.contains(helperCmd.toAbsolutePath().normalize()), "Should resolve quoted %~dp0 .cmd reference");

        // Ctrl+T on the .bat call line resolves working directory to subDir ('tools'), not tempDir
        String callBatLine = "call %~dp0tools\\setup_env.bat";
        var targetBat = scanService.findReferencedScriptAtPosition(mainBat, batContent, callBatLine, 15);
        assertTrue(targetBat.isPresent());
        assertEquals(helperBat.toAbsolutePath().normalize(), targetBat.get());
        assertEquals(subDir.toAbsolutePath().normalize(),
                com.metait.updatesdk2shscript.util.OsHelper.resolveWorkingDirectory(targetBat.get()));

        // Ctrl+T on the .cmd call line resolves working directory to subDir ('tools')
        String callCmdLine = "call \"%~dp0\\tools\\deploy.cmd\"";
        var targetCmd = scanService.findReferencedScriptAtPosition(mainBat, batContent, callCmdLine, 15);
        assertTrue(targetCmd.isPresent());
        assertEquals(helperCmd.toAbsolutePath().normalize(), targetCmd.get());
        assertEquals(subDir.toAbsolutePath().normalize(),
                com.metait.updatesdk2shscript.util.OsHelper.resolveWorkingDirectory(targetCmd.get()));

        // @call sdk use and @rem parsing in .bat files
        com.metait.updatesdk2shscript.service.VersionParserService parser = new com.metait.updatesdk2shscript.service.VersionParserService();
        var matches = parser.findSdkUseLines("@rem sdk use java 17.0.0-tem\n@call sdk use java 21.0.2-tem\n");
        assertEquals(1, matches.size());
        assertEquals("java", matches.get(0).getSdkTool());
        assertEquals("21.0.2-tem", matches.get(0).getVersionPackage());
    }
}
