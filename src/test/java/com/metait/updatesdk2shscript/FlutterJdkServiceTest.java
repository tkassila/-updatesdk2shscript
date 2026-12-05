package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.service.FlutterJdkService;
import com.metait.updatesdk2shscript.service.SdkmanService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class FlutterJdkServiceTest {

    private final FlutterJdkService service = new FlutterJdkService();

    @Test
    void testParseJdkDirFromConfigOutput() {
        String output = """
                All Settings:
                  enable-web: true
                  enable-linux-desktop: true
                  enable-macos-desktop: (Not set)
                  jdk-dir: /home/tk/.sdkman/candidates/java/21.0.5.fx-librca
                """;
        Optional<String> parsed = service.parseJdkDirFromConfigOutput(output);
        assertTrue(parsed.isPresent());
        assertEquals("/home/tk/.sdkman/candidates/java/21.0.5.fx-librca", parsed.get());

        String notSetOutput = """
                All Settings:
                  jdk-dir: (Not set)
                """;
        assertTrue(service.parseJdkDirFromConfigOutput(notSetOutput).isEmpty());
    }

    @Test
    void testFindBestReplacementJdkPrefersNewerSameMajorWithoutFx(@TempDir Path tempDir) throws IOException {
        Path javaDir = tempDir.resolve("candidates").resolve("java");
        Files.createDirectories(javaDir.resolve("17.0.21.1-fx+5-librca"));
        Files.createDirectories(javaDir.resolve("21.0.11.fx-librca"));
        Files.createDirectories(javaDir.resolve("21.0.13.1-fx+5-librca"));
        Files.createDirectories(javaDir.resolve("21.0.13.1+2-tem"));
        Files.createDirectories(javaDir.resolve("25.0.5.0+8-tem"));

        SdkmanService sdkman = new SdkmanService(tempDir);

        // Broken 21.0.5.fx-librca -> should pick 21.0.13.1+2-tem (same major 21, newer, NO 'fx')
        Optional<Path> best = service.findBestReplacementJdk(
                "/home/tk/.sdkman/candidates/java/21.0.5.fx-librca", sdkman);
        assertTrue(best.isPresent());
        assertEquals("21.0.13.1+2-tem", best.get().getFileName().toString());
    }

    @Test
    void testFindBestReplacementJdkFallsBackToFxWhenOnlyFxNewerExists(@TempDir Path tempDir) throws IOException {
        Path javaDir = tempDir.resolve("candidates").resolve("java");
        Files.createDirectories(javaDir.resolve("17.0.21.1-fx+5-librca"));
        Files.createDirectories(javaDir.resolve("21.0.13.1+2-tem"));

        SdkmanService sdkman = new SdkmanService(tempDir);

        // Broken 17.0.10-tem -> only major 17 installed is 17.0.21.1-fx+5-librca
        Optional<Path> best = service.findBestReplacementJdk(
                "/home/tk/.sdkman/candidates/java/17.0.10-tem", sdkman);
        assertTrue(best.isPresent());
        assertEquals("17.0.21.1-fx+5-librca", best.get().getFileName().toString());

        // Broken 11.0.20-tem -> no major 11 installed
        Optional<Path> none = service.findBestReplacementJdk(
                "/home/tk/.sdkman/candidates/java/11.0.20-tem", sdkman);
        assertTrue(none.isEmpty());
    }

    @Test
    void testFindFlutterProjects(@TempDir Path tempDir) throws IOException {
        Path flutterApp = tempDir.resolve("my_flutter_app");
        Files.createDirectories(flutterApp);
        Files.writeString(flutterApp.resolve("pubspec.yaml"), """
                name: my_flutter_app
                dependencies:
                  flutter:
                    sdk: flutter
                """);

        Path fvmOnlyApp = tempDir.resolve("fvm_app");
        Files.createDirectories(fvmOnlyApp);
        Files.writeString(fvmOnlyApp.resolve(".fvmrc"), "{\"flutter\":\"3.24.0\"}");

        Path nonFlutterDir = tempDir.resolve("plain_java_app");
        Files.createDirectories(nonFlutterDir);
        Files.writeString(nonFlutterDir.resolve("pom.xml"), "<project/>");

        List<Path> found = service.findFlutterProjects(List.of(tempDir));
        assertEquals(2, found.size());
        assertTrue(found.contains(flutterApp.toAbsolutePath().normalize()));
        assertTrue(found.contains(fvmOnlyApp.toAbsolutePath().normalize()));
    }

    @Test
    void testFindBetterReplacementForExistingJdk(@TempDir Path tempDir) throws IOException {
        Path javaDir = tempDir.resolve("candidates").resolve("java");
        Path fxOlder = Files.createDirectories(javaDir.resolve("21.0.11.fx-librca"));
        Path fxSame = Files.createDirectories(javaDir.resolve("21.0.13.1-fx+5-librca"));
        Path nonFxLatest = Files.createDirectories(javaDir.resolve("21.0.13.1+2-tem"));
        Path nonFxOlder = Files.createDirectories(javaDir.resolve("21.0.5-tem"));

        SdkmanService sdkman = new SdkmanService(tempDir);

        // 1. Existing older fx JDK -> suggests newer non-fx JDK
        Optional<Path> upgradeFromOlderFx = service.findBetterReplacementForExistingJdk(fxOlder.toString(), sdkman);
        assertTrue(upgradeFromOlderFx.isPresent());
        assertEquals("21.0.13.1+2-tem", upgradeFromOlderFx.get().getFileName().toString());

        // 2. Existing same-version fx JDK -> suggests non-fx JDK of same version
        Optional<Path> switchOffFx = service.findBetterReplacementForExistingJdk(fxSame.toString(), sdkman);
        assertTrue(switchOffFx.isPresent());
        assertEquals("21.0.13.1+2-tem", switchOffFx.get().getFileName().toString());

        // 3. Existing older non-fx JDK -> suggests newer non-fx JDK
        Optional<Path> upgradeFromOlderNonFx = service.findBetterReplacementForExistingJdk(nonFxOlder.toString(), sdkman);
        assertTrue(upgradeFromOlderNonFx.isPresent());
        assertEquals("21.0.13.1+2-tem", upgradeFromOlderNonFx.get().getFileName().toString());

        // 4. Existing latest non-fx JDK -> already optimal, returns empty
        Optional<Path> alreadyOptimal = service.findBetterReplacementForExistingJdk(nonFxLatest.toString(), sdkman);
        assertTrue(alreadyOptimal.isEmpty());
    }
}
