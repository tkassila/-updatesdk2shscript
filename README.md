# UpdateSdk2ShScript

**UpdateSdk2ShScript** is a modern, cross-platform JavaFX desktop application designed for software developers and DevOps engineers to organize, inspect, edit, and keep shell and batch scripts up-to-date with the latest [SDKMAN!](https://sdkman.io) tool versions.

---

## 🌟 Key Capabilities & Features

### 1. Multi-Directory Script Discovery & Recursive Reference Tracking
- **Configurable Root Search Directories**: Add, reorder, modify, or remove multiple root directories from which scripts and shortcuts are discovered.
- **Cross-Platform Script Support**:
  - **Linux / macOS**: Shell scripts (`.sh`, `.bash`), desktop entries (`.desktop`), as well as cross-platform batch scripts (`.bat`, `.cmd`) and shortcut files (`.lnk`, `.url`).
  - **Windows**: Batch scripts (`.bat`, `.cmd`), shell scripts (`.sh`, `.bash`), Windows shortcuts (`.lnk`), and Internet shortcuts (`.url`).
- **Referenced Script Detection**: Automatically analyzes script and shortcut contents for inclusions and calls across both Unix and Windows conventions (e.g., `source ./env.sh`, `. ./common.sh`, `Exec=bash /path/run.sh`, `call build-vars.bat`, `call %~dp0tools\setup.cmd`, `URL=file:///...`). Nested scripts are discovered and visually tagged as `(referenced)` / `(viitattu)` in the script list.
- **Direct `.desktop` & `.url` Editing**: Selecting a `.desktop` or `.url` entry in the list opens and edits the shortcut file itself in the embedded editor rather than jumping to its target script. You can jump straight to the referenced `.sh`/`.bat`/`.cmd` file at any time using `Ctrl+E` or open a terminal in its directory using `Ctrl+T`.
- **Interactive Tooltips & Context Menus**: Hovering over a referenced script displays the path to the parent file. Long-pressing (~500 ms) or right-clicking allows opening the referencing parent file directly in an external editor.

### 2. Tab 1: Embedded Script Editor, Terminal Launcher & Fast Navigation
- **In-App Script Editing**: View and modify `.sh`, `.bash`, `.bat`, `.cmd`, `.desktop`, and `.url` files directly within the application.
- **Built-in OS Terminal Button (`>_ Open Terminal`)**: Placed directly to the left of the Reload button on both Tab 1 and Tab 2. Launches the operating system's native terminal in the active file's directory:
  - **Linux**: Automatically detects the installed terminal emulator (`$TERMINAL`, `gnome-terminal`, `konsole`, `xfce4-terminal`, `mate-terminal`, `lxterminal`, `tilix`, `terminator`, `kitty`, `alacritty`, `wezterm`, `x-terminal-emulator`, `xterm`) and opens `bash`.
  - **Windows**: Opens `cmd.exe` in the target directory.
  - **macOS**: Opens `Terminal.app` in the target directory.
- **Smart Keyboard Shortcuts**:
  - **`Ctrl+S` / `Cmd+S`**: Save modified script to disk.
  - **`Ctrl+E` / `Cmd+E`**: Context-aware external editor launcher. If text is selected or the caret is on a line referencing another script (`.sh`, `.bash`, `.bat`, `.cmd`, `.jsh`, `.js` — including quoted paths with spaces, `$HOME`/`~`, `%~dp0`/`%USERPROFILE%`, `.desktop` `Exec=`/`Path=`, or `.url` `URL=`), that referenced script opens in your external editor; otherwise, the current file is opened.
  - **`Ctrl+T` / `Cmd+T`**: Context-aware terminal launcher. If the caret line (or selection) references another `.sh`, `.bash`, `.bat`, or `.cmd` script with a path, opens the OS terminal directly in **that referenced script's directory**; otherwise, opens the terminal in the current file's directory.
- **Unsaved Changes Protection**: Visual dirty indicator (`● Modified`), prompt on tab switch, and confirmation dialog before closing the application ("Save changes: Yes or No?").

### 3. Tab 2: SdkMan Versions & Script Migration
- **Script Candidate Detection**: Parses scripts for `sdk use <candidate> <version>`, `call sdk use ...`, and `@call sdk use ...` statements (ignoring `#`, `rem`, `@rem`, and `::` comment lines).
- **Genuine Version Comparison**: Connects to the local SDKMAN! candidate database (`~/.sdkman/candidates`) and online candidate catalogs to identify newer versions.
- **Visual Highlight**: Automatically colors the background of the *"Newer Version Available"* table cell green when an update is genuinely newer than the current version, and highlights the *"Script File"* cell (Tab 2) **and** the corresponding script list row (Tab 1) **red** whenever the script's active `sdk use` package is not installed locally **or** the script contains a broken/non-existent SDKMAN path reference (e.g. `$HOME/.sdkman/candidates/...`, `$SDKMAN_DIR/...`, `%USERPROFILE%\.sdkman\...`) until the script is fixed and saved.
- **One-Click Patch & Upgrade**:
  - Update the script line directly in the embedded editor.
  - Install the new SDKMAN! version directly from the UI.
  - Uninstall obsolete SDKMAN! versions after upgrading.

### 4. Tab 3: Installed SDK Tools Updates Checker
- **Complete Local SDK Audit**: Scans all tools currently installed under `~/.sdkman/candidates`.
- **Specialized Java Categorization**: Distinguishes between **Standard Java**, **JavaFX (`fx`)**, and **GraalVM (`gra`)** distributions so developers can update their JavaFX and GraalVM runtimes independently without mixing them with general JDKs.
- **Real-Time Progress & Scroll Preservation**: Real-time bottom status bar progress during tool audits, preserving table scroll positions and selections during asynchronous background updates.

### 5. Tab 4: Flutter JDK (`Flutter jdk`)
- **Dedicated Flutter Root Directory & Subdirectory Scanner**:
  - **`📁 Open Flutter Root Directory`** (top-left button): Choose and persist the dedicated root folder containing your Flutter projects.
  - **`🔍 Scan Subdirectories`** (directly to its right): Recursively scans subdirectories under the chosen Flutter root directory for Flutter projects (`pubspec.yaml` / `.fvmrc` / `.fvm/fvm_config.json`) and runs `fvm flutter config --list` in each discovered project directory to verify whether its `jdk-dir` still exists on disk.
- **Full Project Listing & Red Highlight for Broken JDK Paths**: Lists all scanned Flutter projects showing the project name on the left, the full `jdk-dir` path on the right, and highlights rows whose `jdk-dir` path no longer exists with a **red background** along with two inline action buttons (also automatically re-scanned whenever any SDKMAN package is installed or uninstalled):
  - **`🔧 Fix JDK Path`**: Appears when the configured `jdk-dir` path is missing **or** when a newer or non-`fx` installed SDKMAN Java version of the **same `MAJORVERSION`** is available; applies the replacement via `fvm flutter config --jdk-dir=<full-path>`.
  - **`>_ Open Terminal in Directory`**: Opens the OS terminal (`bash` on Linux, `cmd.exe` on Windows, `Terminal` on macOS) directly in the Flutter project directory.

### 6. Tab 5: Application Settings
- **Custom External Editor Configuration**: Specify your preferred external editor command or binary executable path (e.g., `/usr/bin/gedit`, `code`, `kate`, `notepad++`, or `subl`).
- **OS Default Fallback**: If left empty, the application seamlessly opens files using the operating system default editor (`xdg-open` on Linux, `open` on macOS, and `notepad.exe` on Windows for `.bat`/`.cmd`/`.sh`/`.url` scripts so batch files are safely edited instead of executed).
- **Persistent Preferences**: Settings are automatically stored using `java.util.prefs.Preferences`.

### 7. Tab 6: Built-in User Guide & Documentation
- Full markdown user guide accessible directly inside the application, translated into all supported languages.

### 7. Multi-Language / Internationalization (i18n)
UpdateSdk2ShScript features full native runtime internationalization with support for 6 languages:
- 🇫🇮 **FI** - Suomi (Finnish)
- 🇬🇧 **EN** - English
- 🇸🇪 **SV** - Svenska (Swedish)
- 🇩🇪 **DE** - Deutsch (German)
- 🇫🇷 **FR** - Français (French)
- 🇪🇸 **ES** - Español (Spanish)

Switch languages on the fly using the top-bar ComboBox selector with crisp embedded PNG flag icons (`[Flag] - [Code]`, e.g. `FI`, `EN`, `SV`, `DE`, `FR`, `ES`) or from the Settings tab. All UI labels, table columns, tooltips, dialogs, progress messages, and help documentation update immediately without restarting.

### 8. Safe Background Execution & Exit Protection
- Background operations (directory scanning, SDKMAN! version parsing, candidate installation and uninstallation) run on managed daemon threads.
- If the user attempts to exit while a background service or command is running, the application alerts the user, describes the running task, and asks for confirmation before terminating.

---

## 🛠️ Technology Stack & Architecture

- **Language & Runtime**: Java 21 (LTS)
- **UI Framework**: JavaFX 21 (Controls, FXML)
- **Build System**: Apache Maven with Maven Wrapper (`./mvnw`)
- **Modularity**: Java Platform Module System (`module-info.java`)
- **Theme**: Custom Dark Theme (`dark-theme.css`) with native system scrollbars
- **Parser Engine**: ReDoS-free regular expression engine for high-performance SDKMAN! candidate parsing (< 15 ms execution time)
- **Internationalization**: UTF-8 Resource Bundles (`ResourceBundle`)

---

## 📋 Prerequisites

- **Java Development Kit (JDK) 21** or later (e.g., Eclipse Temurin, BellSoft Liberica with JavaFX, or GraalVM).
- **SDKMAN!** (Optional, but recommended for full version inspection and installation features; install from [sdkman.io](https://sdkman.io)).

---

## 🚀 Building & Running

### Using the Maven Wrapper

1. **Clone the repository**:
   ```bash
   git clone https://github.com/metait/updatesdk2shscript.git
   cd updatesdk2shscript
   ```

2. **Ensure Java 21 is active**:
   ```bash
   export JAVA_HOME=/path/to/jdk-21
   export PATH=$JAVA_HOME/bin:$PATH
   ```

3. **Run unit tests**:
   ```bash
   ./mvnw clean test
   ```

4. **Launch the JavaFX application**:
   ```bash
   ./mvnw javafx:run
   ```

5. **Package into an executable JAR**:
   ```bash
   ./mvnw clean package
   ```

---

## 📂 Project Structure

```
updatesdk2shscript/
├── pom.xml                               # Maven project configuration
├── README.md                             # English project documentation
├── Agents.md                             # Agent development documentation & change log
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   ├── module-info.java          # Java modular definitions & exports
│   │   │   └── com/metait/updatesdk2shscript/
│   │   │       ├── Launcher.java                 # Standard JVM entry point
│   │   │       ├── SdkManUpdateApplication.java  # JavaFX Application class
│   │   │       ├── controller/
│   │   │       │   └── MainController.java       # Main UI controller & lifecycle
│   │   │       ├── model/
│   │   │       │   ├── ScriptItem.java           # Script metadata & references
│   │   │       │   ├── SdkToolVersion.java       # SDK candidate versions & comparator
│   │   │       │   ├── SdkUpdateCandidate.java   # Script update proposals
│   │   │       │   └── InstalledToolUpdateCandidate.java # Local installed tool audit
│   │   │       ├── service/
│   │   │       │   ├── I18n.java                 # Internationalization service (6 languages)
│   │   │       │   ├── ScriptScanService.java    # File scanning & reference extraction
│   │   │       │   ├── SdkmanService.java        # SDKMAN! CLI & candidate integration
│   │   │       │   ├── SettingsService.java      # User preferences & persistence
│   │   │       │   ├── VersionComparator.java    # Semantic version & category comparator
│   │   │       │   └── VersionParserService.java # Fast ReDoS-free SDKMAN parser
│   │   │       └── util/
│   │   │           ├── DialogHelper.java         # Standardized dialogs & confirmation
│   │   │           └── OsHelper.java             # OS detection & command execution
│   │   └── resources/
│   │       └── com/metait/updatesdk2shscript/
│   │           ├── dark-theme.css                # Dark theme stylesheet
│   │           ├── main-view.fxml                # 5-Tab JavaFX UI layout
│   │           ├── flags/                        # Embedded PNG flag icons (fi, en, sv, de, fr, es)
│   │           └── i18n/
│   │               ├── messages.properties       # Default fallback messages
│   │               ├── messages_fi.properties    # Finnish
│   │               ├── messages_en.properties    # English
│   │               ├── messages_sv.properties    # Swedish
│   │               ├── messages_de.properties    # German
│   │               ├── messages_fr.properties    # French
│   │               └── messages_es.properties    # Spanish
│   └── test/
│       └── java/com/metait/updatesdk2shscript/
│           ├── BackgroundTaskTrackingTest.java   # Exit protection tests
│           ├── I18nTest.java                     # Multi-language & flag icon tests
│           ├── OsHelperTest.java                 # Terminal launcher & OS editor tests
│           ├── ScriptScanServiceTest.java        # Script & reference discovery tests
│           ├── SdkmanServiceTest.java            # SDKMAN status & CLI tests
│           ├── SettingsServiceTest.java          # Preference storage tests
│           ├── VersionComparatorTest.java        # Semantic version comparator tests
│           └── VersionParserServiceTest.java     # Regex parsing & ReDoS resilience tests
```

---

## ⌨️ Shortcuts Reference

| Shortcut | Context | Action |
|---|---|---|
| **`Ctrl+S`** / **`Cmd+S`** | Editor tabs | Save modified file to disk |
| **`Ctrl+E`** / **`Cmd+E`** | Editor tabs | Open referenced script (`.sh`, `.bash`, `.bat`, `.cmd`) on caret line (or current file) in external editor |
| **`Ctrl+T`** / **`Cmd+T`** | Editor tabs | Open OS terminal (`bash` on Linux, `cmd.exe` on Windows, `Terminal` on macOS) in the directory of the referenced script on caret line (or current file) |
| **Long Press (~500 ms)** | Script list | Open referencing parent file in external editor |
| **Right-Click Context Menu** | Script list | Open referencing parent file in external editor |
| **Double Click** | Root Directory list | Open root directory management dialog |

---

## 📄 License

This project is licensed under the Apache License 2.0.
