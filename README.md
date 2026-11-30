# UpdateSdk2ShScript

**UpdateSdk2ShScript** is a modern, cross-platform JavaFX desktop application designed for software developers and DevOps engineers to organize, inspect, edit, and keep shell and batch scripts up-to-date with the latest [SDKMAN!](https://sdkman.io) tool versions.

---

## 🌟 Key Capabilities & Features

### 1. Multi-Directory Script Discovery & Recursive Reference Tracking
- **Configurable Root Search Directories**: Add, reorder, modify, or remove multiple root directories from which scripts and shortcuts are discovered.
- **Cross-Platform Script Support**:
  - **Linux / macOS**: Shell scripts (`.sh`, `.bash`) and desktop entries (`.desktop`).
  - **Windows**: Batch scripts (`.bat`, `.cmd`), shell scripts (`.sh`), Windows shortcuts (`.lnk`), and Internet shortcuts (`.url`).
- **Referenced Script Detection**: Automatically analyzes script contents for inclusions and calls (e.g., `source ./env.sh`, `. ./common.sh`, `call build-vars.bat`, `sh run.sh`). Nested scripts are discovered and visually tagged as `(referenced)` / `(viitattu)` in the script list.
- **Interactive Tooltips & Context Menus**: Hovering over a referenced script displays the path to the parent file. Long-pressing (~500 ms) or right-clicking allows opening the referencing parent file directly in an external editor.

### 2. Tab 1: Embedded Script Editor & Fast Navigation
- **In-App Syntax & Script Editing**: View and modify script contents directly within the application.
- **Smart Keyboard Shortcuts**:
  - **`Ctrl+S` / `Cmd+S`**: Save modified script to disk.
  - **`Ctrl+E` / `Cmd+E`**: Context-aware external editor launcher. If the text caret is on a line that references another script or file, that referenced file is immediately opened in your external editor; otherwise, the current file is opened.
- **Unsaved Changes Protection**: Visual dirty indicator (`● Modified`), prompt on tab switch, and confirmation dialog before closing the application ("Save changes: Yes or No?").

### 3. Tab 2: SdkMan Versions & Script Migration
- **Script Candidate Detection**: Parses scripts for `sdk use <candidate> <version>` statements (e.g. `sdk use java 21.0.2-tem`, `sdk use maven 3.9.6`).
- **Genuine Version Comparison**: Connects to the local SDKMAN! candidate database (`~/.sdkman/candidates`) and online candidate catalogs to identify newer versions.
- **Visual Highlight**: Automatically colors the background of the *"Newer Version Available"* table cell when an update is genuinely newer than the current version.
- **One-Click Patch & Upgrade**:
  - Update the script line directly in the embedded editor.
  - Install the new SDKMAN! version directly from the UI.
  - Uninstall obsolete SDKMAN! versions after upgrading.

### 4. Tab 3: Installed SDK Tools Updates Checker
- **Complete Local SDK Audit**: Scans all tools currently installed under `~/.sdkman/candidates`.
- **Specialized Java Categorization**: Distinguishes between **Standard Java**, **JavaFX (`fx`)**, and **GraalVM (`gra`)** distributions so developers can update their JavaFX and GraalVM runtimes independently without mixing them with general JDKs.
- **Real-Time Progress & Scroll Preservation**: Real-time bottom status bar progress during tool audits, preserving table scroll positions and selections during asynchronous background updates.

### 5. Tab 4: Application Settings
- **Custom External Editor Configuration**: Specify your preferred external editor command or binary executable path (e.g., `/usr/bin/gedit`, `code`, `kate`, `notepad++`, or `subl`).
- **OS Default Fallback**: If left empty, the application seamlessly delegates file opening to the operating system default handler (`xdg-open` on Linux, `open` on macOS, `start` on Windows).
- **Persistent Preferences**: Settings are automatically stored using `java.util.prefs.Preferences`.

### 6. Tab 5: Built-in User Guide & Documentation
- Full markdown user guide accessible directly inside the application, translated into all supported languages.

### 7. Multi-Language / Internationalization (i18n)
UpdateSdk2ShScript features full native runtime internationalization with support for 6 languages:
- 🇫🇮 **FI** - Suomi (Finnish)
- 🇬🇧 **EN** - English
- 🇸🇪 **SV** - Svenska (Swedish)
- 🇩🇪 **DE** - Deutsch (German)
- 🇫🇷 **FR** - Français (French)
- 🇪🇸 **ES** - Español (Spanish)

Switch languages on the fly using the top-bar ComboBox selector formatted as `[Flag] - [Code]` (e.g. `🇫🇮 - FI`) or from the Settings tab. All UI labels, table columns, tooltips, dialogs, progress messages, and help documentation update immediately without restarting.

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
│           ├── I18nTest.java                     # Multi-language & bundle tests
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
| **`Ctrl+E`** / **`Cmd+E`** | Editor tabs | Open referenced script on caret line (or current file) in external editor |
| **Long Press (~500 ms)** | Script list | Open referencing parent file in external editor |
| **Right-Click Context Menu** | Script list | Open referencing parent file in external editor |
| **Double Click** | Root Directory list | Open root directory management dialog |

---

## 📄 License

This project is licensed under the Apache License 2.0.
