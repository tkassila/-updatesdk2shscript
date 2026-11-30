package com.metait.updatesdk2shscript.service;

import com.metait.updatesdk2shscript.util.OsHelper;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Service to interact with the local SDKMAN! installation.
 */
public class SdkmanService {

    public enum SdkmanStatus {
        OK,
        SDKMAN_NOT_INSTALLED,
        NO_TOOLS_INSTALLED
    }

    private final Path sdkmanDir;
    private final Path candidatesDir;
    private final Map<String, String> listOutputCache = new ConcurrentHashMap<>();

    public SdkmanService() {
        String userHome = System.getProperty("user.home");
        this.sdkmanDir = Paths.get(userHome, ".sdkman");
        this.candidatesDir = sdkmanDir.resolve("candidates");
    }

    public SdkmanService(Path sdkmanDir) {
        this.sdkmanDir = sdkmanDir;
        this.candidatesDir = sdkmanDir.resolve("candidates");
    }

    public Path getSdkmanDir() {
        return sdkmanDir;
    }

    public Path getCandidatesDir() {
        return candidatesDir;
    }

    /**
     * Checks if SDKMAN and candidate tools are present.
     */
    public SdkmanStatus checkStatus() {
        if (!Files.isDirectory(sdkmanDir)) {
            return SdkmanStatus.SDKMAN_NOT_INSTALLED;
        }
        if (!Files.isDirectory(candidatesDir)) {
            return SdkmanStatus.NO_TOOLS_INSTALLED;
        }
        List<String> tools = getInstalledTools();
        if (tools.isEmpty()) {
            return SdkmanStatus.NO_TOOLS_INSTALLED;
        }
        return SdkmanStatus.OK;
    }

    /**
     * Scans subdirectories in ~/.sdkman/candidates.
     * Each directory name corresponds to an installed SDK tool (e.g. java, maven, gradle).
     */
    public List<String> getInstalledTools() {
        if (!Files.isDirectory(candidatesDir)) {
            return Collections.emptyList();
        }
        try (Stream<Path> stream = Files.list(candidatesDir)) {
            return stream.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> !name.startsWith("."))
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }

    /**
     * Lists all locally installed version packages for a specific tool.
     */
    public List<String> getInstalledVersions(String tool) {
        if (tool == null || tool.trim().isEmpty()) return Collections.emptyList();
        Path toolDir = candidatesDir.resolve(tool.trim().toLowerCase());
        if (!Files.isDirectory(toolDir)) return Collections.emptyList();

        try (Stream<Path> stream = Files.list(toolDir)) {
            return stream.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> !name.startsWith(".") && !"current".equalsIgnoreCase(name))
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }

    /**
     * Checks if a specific candidate tool version is currently installed on disk.
     */
    public boolean isVersionInstalled(String tool, String versionPackage) {
        if (tool == null || versionPackage == null || tool.trim().isEmpty() || versionPackage.trim().isEmpty()) {
            return false;
        }
        Path candidateVersionPath = candidatesDir.resolve(tool.trim().toLowerCase()).resolve(versionPackage.trim());
        return Files.isDirectory(candidateVersionPath);
    }

    /**
     * Clears cached 'sdk list' results.
     */
    public void clearCache() {
        listOutputCache.clear();
    }

    /**
     * Runs 'sdk list <tool>' or retrieves cached result.
     */
    public String getSdkListOutput(String sdkTool) throws IOException, InterruptedException {
        if (sdkTool == null || sdkTool.trim().isEmpty()) {
            return "";
        }
        String toolKey = sdkTool.trim().toLowerCase();
        if (listOutputCache.containsKey(toolKey)) {
            return listOutputCache.get(toolKey);
        }

        String output = runSdkCommand("list", toolKey);
        listOutputCache.put(toolKey, output);
        return output;
    }

    /**
     * Runs an sdk command such as 'list java', 'install java 21.0.5-tem', 'uninstall java 21.0.2-tem'.
     */
    public String runSdkCommand(String... args) throws IOException, InterruptedException {
        List<String> commandList = new ArrayList<>();
        String joinedSdkArgs = String.join(" ", args);

        if (OsHelper.isWindows()) {
            commandList.add("cmd.exe");
            commandList.add("/c");
            commandList.add("sdk " + joinedSdkArgs);
        } else {
            commandList.add("bash");
            commandList.add("-c");
            // Sdkman functions need sdkman-init.sh sourced and non-interactive auto answer enabled
            String initScript = sdkmanDir.resolve("bin").resolve("sdkman-init.sh").toString();
            String fullCmd = "export sdkman_auto_answer=true && source \"" + initScript + "\" && sdk " + joinedSdkArgs;
            commandList.add(fullCmd);
        }

        ProcessBuilder pb = new ProcessBuilder(commandList);
        pb.redirectErrorStream(true);
        // Ensure standard environment variables
        Map<String, String> env = pb.environment();
        env.put("SDKMAN_DIR", sdkmanDir.toString());
        env.put("sdkman_auto_answer", "true");

        Process process = pb.start();
        // Close stdin so child process does not block waiting for input
        try {
            process.getOutputStream().close();
        } catch (IOException ignored) {}

        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
        }
        int exitCode = process.waitFor();
        return sb.toString();
    }
}
