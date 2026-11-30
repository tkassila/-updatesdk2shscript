package com.metait.updatesdk2shscript.controller;

import com.metait.updatesdk2shscript.model.InstalledToolUpdateCandidate;
import com.metait.updatesdk2shscript.model.ScriptItem;
import com.metait.updatesdk2shscript.model.SdkToolVersion;
import com.metait.updatesdk2shscript.model.SdkUpdateCandidate;
import com.metait.updatesdk2shscript.service.I18n;
import com.metait.updatesdk2shscript.service.ScriptScanService;
import com.metait.updatesdk2shscript.service.SdkmanService;
import com.metait.updatesdk2shscript.service.SettingsService;
import com.metait.updatesdk2shscript.service.VersionComparator;
import com.metait.updatesdk2shscript.service.VersionParserService;
import com.metait.updatesdk2shscript.util.DialogHelper;
import com.metait.updatesdk2shscript.util.OsHelper;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.concurrent.WorkerStateEvent;
import javafx.fxml.FXML;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class MainController {

    // Services
    private final SettingsService settingsService = new SettingsService();
    private final ScriptScanService scriptScanService = new ScriptScanService();
    private final SdkmanService sdkmanService = new SdkmanService();
    private final VersionParserService versionParserService = new VersionParserService();
    private final VersionComparator versionComparator = new VersionComparator();

    // Data lists
    private final ObservableList<ScriptItem> masterScriptList = FXCollections.observableArrayList();
    private final FilteredList<ScriptItem> filteredScriptList = new FilteredList<>(masterScriptList, p -> true);
    private final ObservableList<SdkUpdateCandidate> updateCandidatesList = FXCollections.observableArrayList();

    // Track dirty state
    private ScriptItem editCurrentItem;
    private String editOriginalContent = "";
    private SdkUpdateCandidate sdkCurrentCandidate;
    private String sdkOriginalContent = "";

    // FXML Elements: Language selection
    @FXML private ComboBox<I18n.LanguageItem> languageComboBox;
    @FXML private ComboBox<I18n.LanguageItem> settingsLanguageComboBox;
    private boolean switchingLanguage = false;

    // FXML Elements: Top bar (Root Search Directories)
    private final ObservableList<String> rootDirectoriesList = FXCollections.observableArrayList();
    @FXML private Label rootDirsTitleLabel;
    @FXML private ListView<String> rootDirectoriesListView;
    @FXML private Label rootDirsCountLabel;
    @FXML private Button manageDirsButton;
    @FXML private Button scanButton;
    @FXML private ProgressBar progressBar;
    @FXML private ProgressBar bottomProgressBar;
    @FXML private Label globalStatusLabel;

    // FXML Elements: TabPane & Tabs
    @FXML private TabPane mainTabPane;
    @FXML private Tab tabEdit;
    @FXML private Tab tabSdk;
    @FXML private Tab tabInstalled;
    @FXML private Tab tabSettings;
    @FXML private Tab tabHelp;

    // FXML Elements: Tab 1 ("Editoi")
    @FXML private Label editFoundLabel;
    @FXML private Label editScriptCountLabel;
    @FXML private TextField editSearchField;
    @FXML private ListView<ScriptItem> editScriptListView;
    @FXML private Label editScriptPathLabel;
    @FXML private Label editCurrentFileLabel;
    @FXML private Label editDirtyBadge;
    @FXML private TextArea editContentTextArea;
    @FXML private Button editSaveButton;
    @FXML private Button editReloadButton;
    @FXML private Button editOpenExternalButton;
    @FXML private Label editStatusLabel;

    // FXML Elements: Tab 2 ("SdkMan versiot ja käynnistys")
    @FXML private HBox sdkBannerBox;
    @FXML private Label sdkBannerLabel;
    @FXML private Button sdkCheckUpdatesButton;
    @FXML private Label sdkCandidatesTitleLabel;
    @FXML private Label sdkCandidateCountLabel;
    @FXML private TableView<SdkUpdateCandidate> sdkCandidatesTable;
    @FXML private TableColumn<SdkUpdateCandidate, String> colScriptFile;
    @FXML private TableColumn<SdkUpdateCandidate, String> colTool;
    @FXML private TableColumn<SdkUpdateCandidate, String> colCurrentVersion;
    @FXML private TableColumn<SdkUpdateCandidate, String> colNewerVersion;
    @FXML private TableColumn<SdkUpdateCandidate, String> colInstallStatus;

    @FXML private HBox sdkProposalBox;
    @FXML private Label sdkProposalTitleLabel;
    @FXML private Label sdkProposalDiffLabel;
    @FXML private Button sdkApplyProposalButton;
    @FXML private Button sdkInstallNewVersionButton;
    @FXML private Button sdkUninstallOldVersionButton;
    @FXML private Label sdkCurrentFileLabel;
    @FXML private Label sdkDirtyBadge;
    @FXML private TextArea sdkScriptContentTextArea;
    @FXML private Button sdkSaveButton;
    @FXML private Button sdkReloadButton;
    @FXML private Label sdkStatusLabel;

    // FXML Elements: Tab 3 ("Asennettujen päivityksiä saatavissa")
    private final ObservableList<InstalledToolUpdateCandidate> masterInstalledList = FXCollections.observableArrayList();
    private final FilteredList<InstalledToolUpdateCandidate> filteredInstalledList = new FilteredList<>(masterInstalledList, p -> true);
    private InstalledToolUpdateCandidate selectedInstalledCandidate;

    @FXML private Label installedHeaderLabel;
    @FXML private TextField installedSearchField;
    @FXML private Button checkInstalledUpdatesButton;
    @FXML private Label installedCountLabel;
    @FXML private TableView<InstalledToolUpdateCandidate> installedUpdatesTable;
    @FXML private TableColumn<InstalledToolUpdateCandidate, String> colInstTool;
    @FXML private TableColumn<InstalledToolUpdateCandidate, String> colInstCategory;
    @FXML private TableColumn<InstalledToolUpdateCandidate, String> colInstMajor;
    @FXML private TableColumn<InstalledToolUpdateCandidate, String> colInstInstalledVersion;
    @FXML private TableColumn<InstalledToolUpdateCandidate, String> colInstNewerVersion;
    @FXML private TableColumn<InstalledToolUpdateCandidate, String> colInstStatus;
    @FXML private HBox installedDetailBox;
    @FXML private Label installedDetailTitleLabel;
    @FXML private Label installedDetailInfoLabel;
    @FXML private Button installedInstallNewButton;
    @FXML private Button installedUninstallOldButton;

    // FXML Elements: Tab 4 ("Asetukset")
    @FXML private Label settingsTitleLabel;
    @FXML private Label settingsLangTitleLabel;
    @FXML private Label settingsLangDescLabel;
    @FXML private Label settingsEditorTitleLabel;
    @FXML private Label settingsEditorDescLabel;
    @FXML private TextField settingsExternalEditorField;
    @FXML private Button settingsBrowseEditorButton;
    @FXML private Label settingsEditorTipLabel;
    @FXML private Label settingsEditorShortcutLabel;
    @FXML private Label settingsRootDirsTitleLabel;
    @FXML private Label settingsRootDirsDescLabel;
    @FXML private Button settingsManageDirsButton;
    @FXML private Label settingsRootDirsCountLabel;
    @FXML private Button settingsSaveButton;
    @FXML private Label settingsStatusLabel;

    // FXML Elements: Tab 5 ("Ohje")
    @FXML private Label helpTitleLabel;
    @FXML private TextArea helpTextArea;

    @FXML
    public void initialize() {
        if (manageDirsButton != null) {
            manageDirsButton.setDisable(false);
        }
        if (bottomProgressBar != null && progressBar != null) {
            bottomProgressBar.visibleProperty().bind(progressBar.visibleProperty());
            bottomProgressBar.progressProperty().bind(progressBar.progressProperty());
        }

        initLanguage();
        initRootDirectories();
        initTab1Edit();
        initTab2Sdk();
        initTab3Installed();
        initTab4Settings();
        initTab5Help();
        checkSdkmanInstallationStatus();

        // Setup Ctrl+E shortcut for both script text areas
        setupCtrlEHandler(editContentTextArea, () -> editCurrentItem != null ? editCurrentItem.getResolvedTargetPath() : null);
        setupCtrlEHandler(sdkScriptContentTextArea, () -> sdkCurrentCandidate != null ? sdkCurrentCandidate.getTargetFile() : null);

        if (mainTabPane != null) {
            mainTabPane.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
                if (newIdx != null && newIdx.intValue() == 2 && masterInstalledList.isEmpty()) {
                    performCheckInstalledToolsUpdates(false);
                }
            });
        }
    }

    private void initLanguage() {
        String savedLang = settingsService.getLanguage();
        I18n.LanguageItem currentItem = I18n.getLanguageItem(savedLang);
        I18n.setLanguage(currentItem.code());

        List<I18n.LanguageItem> languages = I18n.SUPPORTED_LANGUAGES;

        if (languageComboBox != null) {
            setupLanguageComboBox(languageComboBox, false);
            languageComboBox.setItems(FXCollections.observableArrayList(languages));
            languageComboBox.setValue(currentItem);
            languageComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal != null && !newVal.equals(oldVal)) {
                    changeLanguage(newVal);
                }
            });
        }

        if (settingsLanguageComboBox != null) {
            setupLanguageComboBox(settingsLanguageComboBox, true);
            settingsLanguageComboBox.setItems(FXCollections.observableArrayList(languages));
            settingsLanguageComboBox.setValue(currentItem);
            settingsLanguageComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal != null && !newVal.equals(oldVal)) {
                    changeLanguage(newVal);
                }
            });
        }

        I18n.addListener(this::applyLanguage);
        applyLanguage();
    }

    private void setupLanguageComboBox(ComboBox<I18n.LanguageItem> comboBox, boolean showFullNameInList) {
        if (comboBox == null) return;

        // Custom cell factory for dropdown popup items
        comboBox.setCellFactory(lv -> new ListCell<>() {
            private final ImageView imageView = new ImageView();
            {
                imageView.setFitWidth(20);
                imageView.setFitHeight(14);
                imageView.setPreserveRatio(true);
                imageView.setSmooth(true);
            }

            @Override
            protected void updateItem(I18n.LanguageItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Image flagImg = item.getFlagImage();
                    if (flagImg != null) {
                        imageView.setImage(flagImg);
                        setGraphic(imageView);
                        setText(" - " + item.code().toUpperCase() + " (" + item.name() + ")");
                    } else {
                        setGraphic(null);
                        setText(item.toString());
                    }
                }
            }
        });

        // Custom button cell for selected item display on closed ComboBox
        comboBox.setButtonCell(new ListCell<>() {
            private final ImageView imageView = new ImageView();
            {
                imageView.setFitWidth(20);
                imageView.setFitHeight(14);
                imageView.setPreserveRatio(true);
                imageView.setSmooth(true);
            }

            @Override
            protected void updateItem(I18n.LanguageItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Image flagImg = item.getFlagImage();
                    if (flagImg != null) {
                        imageView.setImage(flagImg);
                        setGraphic(imageView);
                        setText(" - " + item.code().toUpperCase());
                    } else {
                        setGraphic(null);
                        setText(item.toString());
                    }
                }
            }
        });
    }

    private void changeLanguage(I18n.LanguageItem item) {
        if (item == null || switchingLanguage) return;
        switchingLanguage = true;
        try {
            if (languageComboBox != null && languageComboBox.getValue() != item) {
                languageComboBox.setValue(item);
            }
            if (settingsLanguageComboBox != null && settingsLanguageComboBox.getValue() != item) {
                settingsLanguageComboBox.setValue(item);
            }
            settingsService.saveLanguage(item.code());
            I18n.setLanguage(item.code());
        } finally {
            switchingLanguage = false;
        }
    }

    public void applyLanguage() {
        Window win = getWindow();
        if (win instanceof Stage stage) {
            stage.setTitle(I18n.get("app.title"));
        }

        // Top bar
        if (rootDirsTitleLabel != null) rootDirsTitleLabel.setText(I18n.get("root.header"));
        updateRootDirsCount();
        if (manageDirsButton != null) manageDirsButton.setText(I18n.get("root.btn.manage"));
        if (scanButton != null) scanButton.setText(I18n.get("root.btn.scan"));

        // Tabs
        if (tabEdit != null) tabEdit.setText(I18n.get("tab.edit"));
        if (tabSdk != null) tabSdk.setText(I18n.get("tab.sdk"));
        if (tabInstalled != null) tabInstalled.setText(I18n.get("tab.installed"));
        if (tabSettings != null) tabSettings.setText(I18n.get("tab.settings"));
        if (tabHelp != null) tabHelp.setText(I18n.get("tab.help"));

        // Tab 1
        if (editFoundLabel != null) editFoundLabel.setText(I18n.get("tab1.path"));
        if (editSearchField != null) editSearchField.setPromptText(I18n.get("tab1.search.prompt"));
        if (editReloadButton != null) editReloadButton.setText(I18n.get("tab1.btn.reload"));
        if (editOpenExternalButton != null) editOpenExternalButton.setText(I18n.get("tab1.btn.external"));
        if (editSaveButton != null) editSaveButton.setText(I18n.get("tab1.btn.save"));
        if (editDirtyBadge != null) editDirtyBadge.setText("● " + I18n.get("tab1.dirty"));
        if (editContentTextArea != null) editContentTextArea.setPromptText(I18n.get("tab1.search.prompt"));
        if (editScriptListView != null) editScriptListView.refresh();

        // Tab 2
        if (sdkCheckUpdatesButton != null) sdkCheckUpdatesButton.setText(I18n.get("tab2.btn.check"));
        if (sdkCandidatesTitleLabel != null) sdkCandidatesTitleLabel.setText(I18n.get("tab2.col.file") + ":");
        if (colScriptFile != null) colScriptFile.setText(I18n.get("tab2.col.file"));
        if (colTool != null) colTool.setText(I18n.get("tab2.col.tool"));
        if (colCurrentVersion != null) colCurrentVersion.setText(I18n.get("tab2.col.current"));
        if (colNewerVersion != null) colNewerVersion.setText(I18n.get("tab2.col.newer"));
        if (colInstallStatus != null) colInstallStatus.setText(I18n.get("tab2.col.status"));
        if (sdkProposalTitleLabel != null) sdkProposalTitleLabel.setText(I18n.get("tab2.proposal.title"));
        if (sdkApplyProposalButton != null) sdkApplyProposalButton.setText(I18n.get("tab2.btn.apply"));
        if (sdkInstallNewVersionButton != null) sdkInstallNewVersionButton.setText(I18n.get("tab2.btn.install"));
        if (sdkUninstallOldVersionButton != null) sdkUninstallOldVersionButton.setText(I18n.get("tab2.btn.uninstall"));
        if (sdkReloadButton != null) sdkReloadButton.setText(I18n.get("tab1.btn.reload"));
        if (sdkSaveButton != null) sdkSaveButton.setText(I18n.get("tab1.btn.save"));
        if (sdkCandidatesTable != null) sdkCandidatesTable.refresh();
        if (sdkCandidateCountLabel != null) sdkCandidateCountLabel.setText(I18n.get("tab2.count", updateCandidatesList.size()));
        checkSdkmanInstallationStatus();

        // Tab 3
        if (installedHeaderLabel != null) installedHeaderLabel.setText(I18n.get("tab3.col.tool") + ":");
        if (installedSearchField != null) installedSearchField.setPromptText(I18n.get("tab3.search.prompt"));
        if (checkInstalledUpdatesButton != null) checkInstalledUpdatesButton.setText(I18n.get("tab3.btn.check"));
        if (colInstTool != null) colInstTool.setText(I18n.get("tab3.col.tool"));
        if (colInstCategory != null) colInstCategory.setText(I18n.get("tab3.col.category"));
        if (colInstMajor != null) colInstMajor.setText(I18n.get("tab3.col.major"));
        if (colInstInstalledVersion != null) colInstInstalledVersion.setText(I18n.get("tab3.col.installed"));
        if (colInstNewerVersion != null) colInstNewerVersion.setText(I18n.get("tab3.col.newer"));
        if (colInstStatus != null) colInstStatus.setText(I18n.get("tab3.col.status"));
        if (installedUpdatesTable != null) installedUpdatesTable.refresh();
        updateInstalledCount();
        if (selectedInstalledCandidate != null) {
            updateInstalledDetailBox(selectedInstalledCandidate);
        }

        // Tab 4
        if (settingsTitleLabel != null) settingsTitleLabel.setText(I18n.get("tab4.title"));
        if (settingsLangTitleLabel != null) settingsLangTitleLabel.setText(I18n.get("tab4.lang.title"));
        if (settingsLangDescLabel != null) settingsLangDescLabel.setText(I18n.get("tab4.lang.desc"));
        if (settingsEditorTitleLabel != null) settingsEditorTitleLabel.setText(I18n.get("tab4.editor.title"));
        if (settingsEditorDescLabel != null) settingsEditorDescLabel.setText(I18n.get("tab4.editor.desc"));
        if (settingsExternalEditorField != null) settingsExternalEditorField.setPromptText(I18n.get("tab4.editor.prompt"));
        if (settingsBrowseEditorButton != null) settingsBrowseEditorButton.setText(I18n.get("tab4.btn.browse"));
        if (settingsEditorTipLabel != null) settingsEditorTipLabel.setText(I18n.get("tab4.editor.tip"));
        if (settingsEditorShortcutLabel != null) settingsEditorShortcutLabel.setText(I18n.get("tab4.editor.shortcut_tip"));
        if (settingsRootDirsTitleLabel != null) settingsRootDirsTitleLabel.setText(I18n.get("tab4.root.title"));
        if (settingsRootDirsDescLabel != null) settingsRootDirsDescLabel.setText(I18n.get("tab4.root.desc"));
        if (settingsManageDirsButton != null) settingsManageDirsButton.setText(I18n.get("root.btn.manage"));
        if (settingsSaveButton != null) settingsSaveButton.setText(I18n.get("tab4.btn.save"));

        // Tab 5
        if (helpTitleLabel != null) helpTitleLabel.setText(I18n.get("tab5.title"));
        if (helpTextArea != null) helpTextArea.setText(I18n.get("tab5.help_content"));
    }

    private void initTab5Help() {
        if (helpTextArea != null) {
            helpTextArea.setText(I18n.get("tab5.help_content"));
        }
    }

    private void initRootDirectories() {
        List<String> saved = settingsService.getRootDirectories();
        rootDirectoriesList.setAll(saved);
        rootDirectoriesListView.setItems(rootDirectoriesList);
        updateRootDirsCount();

        // Double click on a directory opens the management dialog
        rootDirectoriesListView.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                handleManageDirectories();
            }
        });

        // Scan automatically if saved root directories exist
        if (!rootDirectoriesList.isEmpty()) {
            Platform.runLater(this::handleScanAllDirectories);
        }
    }

    private void updateRootDirsCount() {
        int count = rootDirectoriesList.size();
        String text = count == 1
                ? I18n.get("root.count.single")
                : I18n.get("root.count", count);
        if (rootDirsCountLabel != null) {
            rootDirsCountLabel.setText(text);
        }
        if (settingsRootDirsCountLabel != null) {
            settingsRootDirsCountLabel.setText(text);
        }
    }

    private void initTab1Edit() {
        editScriptListView.setItems(filteredScriptList);
        editScriptListView.setCellFactory(lv -> new ListCell<>() {
            private final PauseTransition longPressTimer = new PauseTransition(Duration.millis(500));
            private double pressX;
            private double pressY;
            private boolean longPressTriggered = false;

            {
                longPressTimer.setOnFinished(e -> {
                    ScriptItem current = getItem();
                    if (current != null && current.isReferenced() && current.getReferencedFrom() != null) {
                        longPressTriggered = true;
                        Path refFile = current.getReferencedFrom();
                        openInExternalEditor(refFile);
                    }
                });

                setOnMousePressed(event -> {
                    longPressTriggered = false;
                    if (event.isPrimaryButtonDown() && !isEmpty() && getItem() != null && getItem().isReferenced() && getItem().getReferencedFrom() != null) {
                        pressX = event.getScreenX();
                        pressY = event.getScreenY();
                        longPressTimer.playFromStart();
                    }
                });

                setOnMouseReleased(event -> {
                    longPressTimer.stop();
                    if (longPressTriggered) {
                        event.consume();
                    }
                });

                setOnMouseDragged(event -> {
                    if (Math.hypot(event.getScreenX() - pressX, event.getScreenY() - pressY) > 8) {
                        longPressTimer.stop();
                    }
                });
            }

            @Override
            protected void updateItem(ScriptItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    setTooltip(null);
                    setContextMenu(null);
                } else {
                    setText(item.getDisplayName() + (item.isReferenced() ? " " + I18n.get("tab1.referenced.tag") : ""));
                    if (item.isReferenced()) {
                        List<Path> refFromList = item.getReferencedFromList();
                        String tooltipText;
                        if (!refFromList.isEmpty()) {
                            if (refFromList.size() == 1) {
                                tooltipText = I18n.get("tab1.tooltip.single", refFromList.get(0).toAbsolutePath());
                            } else {
                                StringBuilder sb = new StringBuilder();
                                for (Path p : refFromList) {
                                    sb.append("• ").append(p.toAbsolutePath()).append("\n");
                                }
                                tooltipText = I18n.get("tab1.tooltip.multi", sb.toString().trim());
                            }
                        } else {
                            tooltipText = I18n.get("tab1.tooltip.single", "-");
                        }
                        Tooltip tip = new Tooltip(tooltipText);
                        tip.setShowDelay(Duration.millis(150));
                        setTooltip(tip);

                        if (item.getReferencedFrom() != null) {
                            ContextMenu contextMenu = new ContextMenu();
                            MenuItem openRefMenuItem = new MenuItem(I18n.get("tab1.context.open_ref", item.getReferencedFrom().getFileName()));
                            openRefMenuItem.setOnAction(ev -> openInExternalEditor(item.getReferencedFrom()));
                            contextMenu.getItems().add(openRefMenuItem);
                            setContextMenu(contextMenu);
                        } else {
                            setContextMenu(null);
                        }
                    } else {
                        setTooltip(null);
                        setContextMenu(null);
                    }
                }
            }
        });

        editSearchField.textProperty().addListener((obs, oldVal, newVal) -> {
            filteredScriptList.setPredicate(item -> {
                if (newVal == null || newVal.trim().isEmpty()) return true;
                String lower = newVal.trim().toLowerCase();
                return item.getDisplayName().toLowerCase().contains(lower) ||
                        item.getPath().toString().toLowerCase().contains(lower);
            });
            editScriptCountLabel.setText(filteredScriptList.size() + " kpl");
        });

        editScriptListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                loadEditFile(newVal);
            }
        });

        editContentTextArea.textProperty().addListener((obs, oldVal, newVal) -> {
            boolean modified = editCurrentItem != null && !newVal.equals(editOriginalContent);
            editDirtyBadge.setVisible(modified);
            editSaveButton.setDisable(!modified);
        });
    }

    private void initTab2Sdk() {
        colScriptFile.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFileDisplayName()));
        colTool.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getSdkTool()));
        colCurrentVersion.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCurrentVersionPackage()));
        colNewerVersion.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getNewerVersion() != null ? data.getValue().getNewerVersion().getVersionPackage() : "-"
        ));

        // Highlight "Uusin saatavilla oleva versio" cell background when genuinely newer than current version
        colNewerVersion.setCellFactory(col -> new TableCell<>() {
            {
                tableRowProperty().addListener((obs, oldRow, newRow) -> {
                    if (newRow != null) {
                        newRow.itemProperty().addListener((o, oldItem, newItem) -> updateHighlight());
                    }
                });
            }

            private void updateHighlight() {
                if (isEmpty() || getItem() == null || "-".equals(getItem())) {
                    getStyleClass().remove("newer-version-cell");
                    return;
                }
                SdkUpdateCandidate candidate = getTableRow() != null ? getTableRow().getItem() : null;
                if (candidate != null && candidate.isReallyNewer()) {
                    if (!getStyleClass().contains("newer-version-cell")) {
                        getStyleClass().add("newer-version-cell");
                    }
                } else {
                    getStyleClass().remove("newer-version-cell");
                }
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item);
                }
                updateHighlight();
            }
        });

        colInstallStatus.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().isNewerVersionInstalled() ? I18n.get("tab2.status.installed") : I18n.get("tab2.status.not_installed")
        ));

        sdkCandidatesTable.setItems(updateCandidatesList);
        sdkCandidatesTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                loadSdkCandidate(newVal);
            }
        });

        sdkScriptContentTextArea.textProperty().addListener((obs, oldVal, newVal) -> {
            boolean modified = sdkCurrentCandidate != null && !newVal.equals(sdkOriginalContent);
            sdkDirtyBadge.setVisible(modified);
            sdkSaveButton.setDisable(!modified);
            updateSdkActionButtonsState();
        });
    }

    private void checkSdkmanInstallationStatus() {
        SdkmanService.SdkmanStatus status = sdkmanService.checkStatus();
        switch (status) {
            case SDKMAN_NOT_INSTALLED:
                sdkBannerBox.getStyleClass().setAll("warning-banner");
                sdkBannerLabel.setText("⚠️ " + I18n.get("tab2.banner.missing"));
                sdkCheckUpdatesButton.setDisable(true);
                break;
            case NO_TOOLS_INSTALLED:
                sdkBannerBox.getStyleClass().setAll("warning-banner");
                sdkBannerLabel.setText("⚠️ " + I18n.get("tab2.banner.no_tools"));
                sdkCheckUpdatesButton.setDisable(true);
                break;
            case OK:
                sdkBannerBox.getStyleClass().setAll("info-banner");
                List<String> tools = sdkmanService.getInstalledTools();
                sdkBannerLabel.setText("✓ SDKMAN: " + String.join(", ", tools));
                sdkCheckUpdatesButton.setDisable(false);
                break;
        }
    }

    // --- Top Bar Actions (Root Search Directories) ---

    @FXML
    private void handleManageDirectories() {
        Dialog<List<String>> dialog = new Dialog<>();
        dialog.setTitle(I18n.get("dialog.manage_dirs.title"));
        dialog.initOwner(getWindow());

        // Apply dark theme
        if (getClass().getResource("/com/metait/updatesdk2shscript/dark-theme.css") != null) {
            dialog.getDialogPane().getStylesheets().add(
                    getClass().getResource("/com/metait/updatesdk2shscript/dark-theme.css").toExternalForm()
            );
        }

        dialog.setHeaderText(I18n.get("dialog.manage_dirs.header") + "\n" + I18n.get("dialog.manage_dirs.desc"));

        ObservableList<String> tempDirsList = FXCollections.observableArrayList(rootDirectoriesList);
        ListView<String> dialogListView = new ListView<>(tempDirsList);
        dialogListView.setPrefHeight(230);
        dialogListView.setPrefWidth(550);

        Button btnAdd = new Button(I18n.get("dialog.manage_dirs.btn_add"));
        btnAdd.getStyleClass().add("button-primary");

        Button btnChange = new Button(I18n.get("dialog.manage_dirs.btn_change"));
        btnChange.setDisable(true);

        Button btnRemove = new Button(I18n.get("dialog.manage_dirs.btn_remove"));
        btnRemove.getStyleClass().add("button-warning");
        btnRemove.setDisable(true);

        Button btnMoveUp = new Button(I18n.get("dialog.manage_dirs.btn_up"));
        btnMoveUp.setDisable(true);

        Button btnMoveDown = new Button(I18n.get("dialog.manage_dirs.btn_down"));
        btnMoveDown.setDisable(true);

        // Update button states on selection
        dialogListView.getSelectionModel().selectedIndexProperty().addListener((obs, oldIdx, newIdx) -> {
            int idx = newIdx != null ? newIdx.intValue() : -1;
            boolean hasSelection = idx >= 0;
            btnChange.setDisable(!hasSelection);
            btnRemove.setDisable(!hasSelection);
            btnMoveUp.setDisable(!hasSelection || idx == 0);
            btnMoveDown.setDisable(!hasSelection || idx == tempDirsList.size() - 1);
        });

        // Add action
        btnAdd.setOnAction(e -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Valitse lisättävä päähakemisto");
            String lastSelected = dialogListView.getSelectionModel().getSelectedItem();
            if (lastSelected != null && Files.isDirectory(Paths.get(lastSelected))) {
                chooser.setInitialDirectory(new File(lastSelected));
            } else if (!tempDirsList.isEmpty() && Files.isDirectory(Paths.get(tempDirsList.get(tempDirsList.size() - 1)))) {
                chooser.setInitialDirectory(new File(tempDirsList.get(tempDirsList.size() - 1)));
            } else {
                chooser.setInitialDirectory(new File(System.getProperty("user.home")));
            }

            File dir = chooser.showDialog(dialog.getDialogPane().getScene().getWindow());
            if (dir != null) {
                String pathStr = dir.getAbsolutePath();
                if (!tempDirsList.contains(pathStr)) {
                    tempDirsList.add(pathStr);
                    dialogListView.getSelectionModel().select(pathStr);
                }
            }
        });

        // Change action
        Runnable changeAction = () -> {
            int selectedIdx = dialogListView.getSelectionModel().getSelectedIndex();
            if (selectedIdx < 0) return;
            String currentPath = tempDirsList.get(selectedIdx);

            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Vaihda valittu päähakemisto");
            if (Files.isDirectory(Paths.get(currentPath))) {
                chooser.setInitialDirectory(new File(currentPath));
            } else {
                chooser.setInitialDirectory(new File(System.getProperty("user.home")));
            }

            File dir = chooser.showDialog(dialog.getDialogPane().getScene().getWindow());
            if (dir != null) {
                String newPathStr = dir.getAbsolutePath();
                tempDirsList.set(selectedIdx, newPathStr);
                dialogListView.getSelectionModel().select(selectedIdx);
            }
        };
        btnChange.setOnAction(e -> changeAction.run());

        // Double click in dialog list triggers change
        dialogListView.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                changeAction.run();
            }
        });

        // Remove action
        btnRemove.setOnAction(e -> {
            int selectedIdx = dialogListView.getSelectionModel().getSelectedIndex();
            if (selectedIdx >= 0) {
                tempDirsList.remove(selectedIdx);
            }
        });

        // Move up action
        btnMoveUp.setOnAction(e -> {
            int idx = dialogListView.getSelectionModel().getSelectedIndex();
            if (idx > 0) {
                String item = tempDirsList.remove(idx);
                tempDirsList.add(idx - 1, item);
                dialogListView.getSelectionModel().select(idx - 1);
            }
        });

        // Move down action
        btnMoveDown.setOnAction(e -> {
            int idx = dialogListView.getSelectionModel().getSelectedIndex();
            if (idx >= 0 && idx < tempDirsList.size() - 1) {
                String item = tempDirsList.remove(idx);
                tempDirsList.add(idx + 1, item);
                dialogListView.getSelectionModel().select(idx + 1);
            }
        });

        VBox buttonBox = new VBox(8.0, btnAdd, btnChange, btnRemove, new Separator(), btnMoveUp, btnMoveDown);
        buttonBox.setAlignment(javafx.geometry.Pos.TOP_LEFT);

        HBox contentBox = new HBox(12.0, dialogListView, buttonBox);
        HBox.setHgrow(dialogListView, Priority.ALWAYS);
        dialog.getDialogPane().setContent(contentBox);

        ButtonType btnSaveType = new ButtonType(I18n.get("dialog.manage_dirs.btn_save_scan"), ButtonBar.ButtonData.OK_DONE);
        ButtonType btnCancelType = new ButtonType(I18n.get("dialog.manage_dirs.btn_cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(btnSaveType, btnCancelType);

        Button okBtn = (Button) dialog.getDialogPane().lookupButton(btnSaveType);
        if (okBtn != null) {
            okBtn.getStyleClass().add("button-success");
        }

        dialog.setResultConverter(btnType -> {
            if (btnType == btnSaveType) {
                return new ArrayList<>(tempDirsList);
            }
            return null;
        });

        Optional<List<String>> result = dialog.showAndWait();
        if (result.isPresent()) {
            List<String> newDirs = result.get();
            rootDirectoriesList.setAll(newDirs);
            settingsService.saveRootDirectories(newDirs);
            updateRootDirsCount();

            if (rootDirectoriesList.isEmpty()) {
                masterScriptList.clear();
                updateCandidatesList.clear();
                editScriptCountLabel.setText("0 kpl");
                globalStatusLabel.setText("Kaikki päähakuhakemistot poistettu.");
            } else {
                handleScanAllDirectories();
            }
        }
    }

    @FXML
    private void handleScanAllDirectories() {
        List<Path> paths = rootDirectoriesList.stream()
                .map(Paths::get)
                .filter(Files::isDirectory)
                .collect(Collectors.toList());

        if (paths.isEmpty()) {
            DialogHelper.showWarning(getWindow(), "Ei hakemistoja",
                    "Haettavien päähakemistojen lista on tyhjä",
                    "Käytä 'Selaa ja lisää hakemisto...' -painiketta lisätäksesi vähintään yhden päähakemiston.");
            return;
        }

        setBusy(true, "Skannataan " + paths.size() + " päähakemistoa ja niiden alihakemistoja...");

        Task<List<ScriptItem>> scanTask = new Task<>() {
            @Override
            protected List<ScriptItem> call() throws Exception {
                return scriptScanService.scanDirectories(paths);
            }
        };

        scanTask.setOnSucceeded(e -> {
            List<ScriptItem> items = scanTask.getValue();
            masterScriptList.setAll(items);
            editScriptCountLabel.setText(items.size() + " kpl");
            setBusy(false, "Skannaus valmis. Löytyi " + items.size() + " skriptiä/pikakuvaketta " + paths.size() + " päähakemistosta.");

            // Also check SDK updates automatically if SDKMAN is available
            if (sdkmanService.checkStatus() == SdkmanService.SdkmanStatus.OK) {
                handleCheckSdkUpdates();
            }
        });

        scanTask.setOnFailed(e -> {
            setBusy(false, "Skannaus epäonnistui: " + scanTask.getException().getMessage());
            DialogHelper.showError(getWindow(), "Skannausvirhe", "Tiedostojen haku epäonnistui", scanTask.getException().getMessage());
        });

        startBackgroundTask(scanTask, "Päähakemistojen ja skriptien skannaus");
    }

    // --- Tab 1: Edit Actions ---

    private void loadEditFile(ScriptItem item) {
        Path target = item.getResolvedTargetPath();
        if (target == null || !Files.isRegularFile(target)) {
            target = item.getPath();
        }

        editCurrentItem = item;
        editScriptPathLabel.setText("Tiedostopolku: " + target);
        editCurrentFileLabel.setText("Editori: " + item.getDisplayName());

        try {
            String content = Files.readString(target, StandardCharsets.UTF_8);
            editContentTextArea.setText(content);
            editOriginalContent = editContentTextArea.getText();
            editDirtyBadge.setVisible(false);
            editSaveButton.setDisable(true);
            editStatusLabel.setText("Ladattu onnistuneesti (" + Files.size(target) + " tavua)");
        } catch (IOException ex) {
            editContentTextArea.setText("");
            editStatusLabel.setText("Virhe luettaessa tiedostoa: " + ex.getMessage());
            DialogHelper.showError(getWindow(), "Lukuongelma", "Tiedostoa ei voitu lukea", ex.getMessage());
        }
    }

    @FXML
    private void handleEditSave() {
        if (editCurrentItem == null) return;
        Path target = editCurrentItem.getResolvedTargetPath();
        String newText = editContentTextArea.getText();

        try {
            Files.writeString(target, newText, StandardCharsets.UTF_8);
            editOriginalContent = newText;
            editDirtyBadge.setVisible(false);
            editSaveButton.setDisable(true);
            editStatusLabel.setText("✓ Tallennettu: " + target.getFileName());
        } catch (IOException ex) {
            DialogHelper.showError(getWindow(), "Tallennusvirhe", "Tiedoston tallennus epäonnistui", ex.getMessage());
        }
    }

    @FXML
    private void handleEditReload() {
        if (editCurrentItem != null) {
            loadEditFile(editCurrentItem);
        }
    }

    @FXML
    private void handleEditOpenExternal() {
        if (editCurrentItem == null) return;
        Path target = editCurrentItem.getResolvedTargetPath();
        openInExternalEditor(target);
    }

    // --- Tab 2: SdkMan Actions ---

    @FXML
    private void handleCheckSdkUpdates() {
        if (masterScriptList.isEmpty()) {
            DialogHelper.showWarning(getWindow(), "Ei tiedostoja", "Skriptilista on tyhjä",
                    "Lisää ja skannaa ensin päähakemistoja 'Selaa ja lisää hakemisto...' -painikkeella.");
            return;
        }

        setBusy(true, "Tarkistetaan skripteistä 'sdk use' lausekkeita ja vertaillaan versioita...");
        updateCandidatesList.clear();
        sdkProposalBox.setVisible(false);

        Task<List<SdkUpdateCandidate>> checkTask = new Task<>() {
            @Override
            protected List<SdkUpdateCandidate> call() throws Exception {
                List<SdkUpdateCandidate> candidates = new ArrayList<>();
                List<String> installedTools = sdkmanService.getInstalledTools();
                int totalScripts = masterScriptList.size();

                for (int i = 0; i < totalScripts; i++) {
                    ScriptItem item = masterScriptList.get(i);
                    final int scriptIdx = i + 1;
                    Platform.runLater(() -> {
                        progressBar.setProgress((double) (scriptIdx - 1) / totalScripts);
                        globalStatusLabel.setText("Tarkistetaan skriptiä [" + scriptIdx + "/" + totalScripts + "]: " + item.getDisplayName() + "...");
                    });

                    Path targetFile = item.getResolvedTargetPath();
                    if (!Files.isRegularFile(targetFile)) continue;

                    String content = Files.readString(targetFile, StandardCharsets.UTF_8);
                    List<VersionParserService.SdkUseMatch> matches = versionParserService.findSdkUseLines(content);
                    Path actualTargetFile = targetFile;

                    // Jos skriptissä itsessään ei ole 'sdk use' lauseketta, etsi tiedoston
                    // sisällöstä toista saman OS:n skriptitiedostoa, josta lauseke löytyy ilman kommenttimerkkiä
                    if (matches.isEmpty()) {
                        Set<Path> visited = new HashSet<>();
                        visited.add(targetFile.toAbsolutePath().normalize());

                        List<Path> refScripts = scriptScanService.findSameOsReferencedScripts(targetFile);
                        for (Path refPath : refScripts) {
                            Path normRef = refPath.toAbsolutePath().normalize();
                            if (!visited.add(normRef)) continue;
                            if (!Files.isRegularFile(refPath)) continue;

                            String refContent = Files.readString(refPath, StandardCharsets.UTF_8);
                            List<VersionParserService.SdkUseMatch> refMatches = versionParserService.findSdkUseLines(refContent);
                            if (!refMatches.isEmpty()) {
                                matches = refMatches;
                                actualTargetFile = refPath;
                                break;
                            }

                            // Etsitään tarvittaessa toisen tason ketjutetut viittaukset
                            List<Path> subRefs = scriptScanService.findSameOsReferencedScripts(refPath);
                            for (Path subPath : subRefs) {
                                Path normSub = subPath.toAbsolutePath().normalize();
                                if (!visited.add(normSub)) continue;
                                if (!Files.isRegularFile(subPath)) continue;

                                String subContent = Files.readString(subPath, StandardCharsets.UTF_8);
                                List<VersionParserService.SdkUseMatch> subMatches = versionParserService.findSdkUseLines(subContent);
                                if (!subMatches.isEmpty()) {
                                    matches = subMatches;
                                    actualTargetFile = subPath;
                                    break;
                                }
                            }
                            if (!matches.isEmpty()) break;
                        }
                    }

                    for (VersionParserService.SdkUseMatch match : matches) {
                        String tool = match.getSdkTool().toLowerCase();
                        // Check if candidate tool is present in candidates
                        if (!installedTools.contains(tool)) {
                            continue;
                        }

                        Platform.runLater(() -> {
                            globalStatusLabel.setText("Tarkistetaan työkalua: " + tool + " (" + match.getVersionPackage() + ") skriptissä " + item.getDisplayName() + "...");
                        });

                        // Fetch 'sdk list <tool>'
                        String listOutput = sdkmanService.getSdkListOutput(tool);
                        List<SdkToolVersion> available = versionParserService.parseSdkListOutput(tool, listOutput, match.getGrepOption());

                        // Compare to find newer version
                        Optional<SdkToolVersion> newerOpt = versionComparator.findNewerVersion(
                                match.getVersionPackage(),
                                match.getMajorVersion(),
                                match.getExactVersion(),
                                available
                        );

                        if (newerOpt.isPresent()) {
                            SdkToolVersion newer = newerOpt.get();
                            String proposedLine = "sdk use " + tool + " " + newer.getVersionPackage();

                            boolean installed = newer.isInstalled() || sdkmanService.isVersionInstalled(tool, newer.getVersionPackage());
                            SdkUpdateCandidate candidate = new SdkUpdateCandidate(
                                    item,
                                    actualTargetFile,
                                    match.getLineNumber(),
                                    match.getLine(),
                                    tool,
                                    match.getVersionPackage(),
                                    match.getMajorVersion(),
                                    match.getExactVersion(),
                                    newer,
                                    proposedLine
                            );
                            candidate.setNewerVersionInstalled(installed);
                            candidates.add(candidate);
                        }
                    }
                }
                return candidates;
            }
        };

        checkTask.setOnSucceeded(e -> {
            TableScrollState scrollState = captureTableScrollState();
            List<SdkUpdateCandidate> candidates = checkTask.getValue();
            updateCandidatesList.setAll(candidates);
            sdkCandidateCountLabel.setText(candidates.size() + " päivitystä saatavilla");
            setBusy(false, "✓ SDKMAN-tarkistus valmis: " + candidates.size() + " päivitysehdotusta skripteihin (" + masterScriptList.size() + " skriptiä tarkistettu).");
            restoreTableScrollState(scrollState);
        });

        checkTask.setOnFailed(e -> {
            setBusy(false, "Päivitystarkistus epäonnistui: " + checkTask.getException().getMessage());
            DialogHelper.showError(getWindow(), "Virhe", "SDKMAN-tarkistus epäonnistui", checkTask.getException().getMessage());
        });

        startBackgroundTask(checkTask, "Skriptien SDKMAN-versiopäivitysten tarkistus");
    }

    private void loadSdkCandidate(SdkUpdateCandidate candidate) {
        this.sdkCurrentCandidate = candidate;
        Path target = candidate.getTargetFile();
        sdkCurrentFileLabel.setText("Skriptin sisältö: " + candidate.getFileDisplayName() + " (rivi " + candidate.getLineNumber() + ")");

        try {
            String content = Files.readString(target, StandardCharsets.UTF_8);
            sdkScriptContentTextArea.setText(content);
            sdkOriginalContent = sdkScriptContentTextArea.getText();
            sdkDirtyBadge.setVisible(false);
            sdkSaveButton.setDisable(true);

            // Configure Proposal Box
            sdkProposalBox.setVisible(true);
            sdkProposalTitleLabel.setText("Päivitysehdotus työkalulle '" + candidate.getSdkTool() + "':");
            sdkProposalDiffLabel.setText(String.format("Alkuperäinen: %s%nEhdotus:      %s",
                    candidate.getOriginalLine().trim(),
                    candidate.getProposedLine().trim()));

            TableScrollState scrollState = captureTableScrollState();
            boolean installed = candidate.isNewerVersionInstalled() ||
                    sdkmanService.isVersionInstalled(candidate.getSdkTool(), candidate.getNewerVersion().getVersionPackage());
            candidate.setNewerVersionInstalled(installed);
            sdkCandidatesTable.refresh();
            restoreTableScrollState(scrollState);

            updateSdkActionButtonsState();

            sdkStatusLabel.setText(installed ? "✓ Uusi versio on jo asennettuna paikallisesti." : "Huom: Uutta versiota ei ole vielä asennettu sdkman:lla.");
        } catch (IOException ex) {
            sdkScriptContentTextArea.setText("");
            DialogHelper.showError(getWindow(), "Virhe", "Tiedostoa ei voitu avata", ex.getMessage());
        }
    }

    private boolean isVersionActiveInScript(String content, String tool, String versionPackage) {
        if (content == null || tool == null || versionPackage == null || tool.trim().isEmpty() || versionPackage.trim().isEmpty()) {
            return false;
        }
        String[] lines = content.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("#") || trimmed.toLowerCase().startsWith("rem ") || trimmed.toLowerCase().startsWith("::")) {
                continue; // Ohitetaan kommenttirivit
            }
            Pattern p = Pattern.compile("^\\s*sdk\\s+use\\s+" + Pattern.quote(tool) + "\\s+" + Pattern.quote(versionPackage) + "(\\s|$|#)", Pattern.CASE_INSENSITIVE);
            if (p.matcher(line).find()) {
                return true;
            }
        }
        return false;
    }

    private void updateSdkActionButtonsState() {
        if (sdkCurrentCandidate == null) {
            sdkInstallNewVersionButton.setVisible(false);
            sdkInstallNewVersionButton.setDisable(true);
            sdkUninstallOldVersionButton.setVisible(false);
            sdkUninstallOldVersionButton.setDisable(true);
            return;
        }

        String tool = sdkCurrentCandidate.getSdkTool();
        String oldPkg = sdkCurrentCandidate.getCurrentVersionPackage();
        String newPkg = sdkCurrentCandidate.getNewerVersion() != null
                ? sdkCurrentCandidate.getNewerVersion().getVersionPackage()
                : "";

        boolean newerInstalled = !newPkg.isEmpty() && (sdkCurrentCandidate.isNewerVersionInstalled() || sdkmanService.isVersionInstalled(tool, newPkg));
        boolean oldInstalled = sdkmanService.isVersionInstalled(tool, oldPkg);
        boolean newerAvailableOrInstalled = sdkCurrentCandidate.getNewerVersion() != null;

        String currentEditorContent = sdkScriptContentTextArea.getText();
        boolean oldVersionActiveInScript = isVersionActiveInScript(currentEditorContent, tool, oldPkg);

        // "Asenna uusi versio..." painonappi
        sdkInstallNewVersionButton.setVisible(!newerInstalled);
        sdkInstallNewVersionButton.setDisable(newerInstalled);

        // "Poista vanha versio..." painonappi:
        // aktiivisena vain jos skriptitiedostossa vanha versio aktiivisena ja uudempi sdkman työkaluversio saatavissa tai juuri asennettuna.
        boolean uninstallActive = oldVersionActiveInScript && oldInstalled && newerAvailableOrInstalled;

        sdkUninstallOldVersionButton.setVisible(oldInstalled);
        sdkUninstallOldVersionButton.setDisable(!uninstallActive);
    }

    @FXML
    private void handleApplySdkProposal() {
        if (sdkCurrentCandidate == null) return;
        String currentContent = sdkScriptContentTextArea.getText();
        String tool = sdkCurrentCandidate.getSdkTool();
        String currentPkg = sdkCurrentCandidate.getCurrentVersionPackage();
        String newPkg = sdkCurrentCandidate.getNewerVersion() != null
                ? sdkCurrentCandidate.getNewerVersion().getVersionPackage()
                : "";

        if (newPkg.isEmpty()) return;

        // First attempt: match by 'sdk use <tool> <currentPkg>' with flexible whitespace
        Pattern p = Pattern.compile("(?m)^(\\s*sdk\\s+use\\s+" + Pattern.quote(tool) + "\\s+)" + Pattern.quote(currentPkg));
        Matcher m = p.matcher(currentContent);

        String updated;
        if (m.find()) {
            updated = m.replaceFirst("$1" + Matcher.quoteReplacement(newPkg));
        } else {
            // Fallback: check exact original line
            String originalLine = sdkCurrentCandidate.getOriginalLine().trim();
            String proposedLine = sdkCurrentCandidate.getProposedLine().trim();
            if (currentContent.contains(originalLine)) {
                updated = currentContent.replaceFirst(Pattern.quote(originalLine), Matcher.quoteReplacement(proposedLine));
            } else {
                DialogHelper.showWarning(getWindow(), "Riviä ei löytynyt",
                        "Alkuperäistä riviä ei löydy tekstistä",
                        "Rivi on mahdollisesti jo muuttunut tai poistettu tekstistä.");
                return;
            }
        }

        sdkScriptContentTextArea.setText(updated);
        sdkSaveButton.setDisable(false);
        sdkDirtyBadge.setVisible(true);
        updateSdkActionButtonsState();
        sdkStatusLabel.setText("✓ Rivi päivitetty editoriin. Muista tallentaa tiedosto 'Tallenna muutokset tiedostoon' -painikkeella.");

        // Virkistetään taulukko säilyttäen edellinen pystysuuntainen vierityskohta
        TableScrollState scrollState = captureTableScrollState();
        sdkCandidatesTable.refresh();
        restoreTableScrollState(scrollState);
    }

    @FXML
    private void handleSdkSave() {
        if (sdkCurrentCandidate == null) return;
        Path target = sdkCurrentCandidate.getTargetFile();
        String newText = sdkScriptContentTextArea.getText();

        try {
            Files.writeString(target, newText, StandardCharsets.UTF_8);
            sdkOriginalContent = newText;
            sdkDirtyBadge.setVisible(false);
            sdkSaveButton.setDisable(true);
            sdkStatusLabel.setText("✓ Tallennettu: " + target.getFileName());
            // Päivitä kandidaattilista tiedoston tallennuksen jälkeen
            handleCheckSdkUpdates();
        } catch (IOException ex) {
            DialogHelper.showError(getWindow(), "Tallennusvirhe", "Tiedoston tallennus epäonnistui", ex.getMessage());
        }
    }

    @FXML
    private void handleSdkReload() {
        if (sdkCurrentCandidate != null) {
            loadSdkCandidate(sdkCurrentCandidate);
        }
    }

    @FXML
    private void handleSdkInstallNew() {
        if (sdkCurrentCandidate == null || sdkCurrentCandidate.getNewerVersion() == null) return;
        String tool = sdkCurrentCandidate.getSdkTool();
        String versionPkg = sdkCurrentCandidate.getNewerVersion().getVersionPackage();
        String oldVersionPkg = sdkCurrentCandidate.getCurrentVersionPackage();

        boolean confirm = DialogHelper.showConfirmation(getWindow(), "Asenna uusi versio",
                "Asennetaanko versio " + versionPkg + "?",
                "Suoritetaan taustalla: sdk install " + tool + " " + versionPkg);
        if (!confirm) return;

        setBusy(true, "Asennetaan " + tool + " " + versionPkg + "...");
        Task<String> installTask = new Task<>() {
            @Override
            protected String call() throws Exception {
                return sdkmanService.runSdkCommand("install", tool, versionPkg);
            }
        };

        installTask.setOnSucceeded(e -> {
            sdkmanService.clearCache();
            boolean isInstalled = sdkmanService.isVersionInstalled(tool, versionPkg);

            TableScrollState scrollState = captureTableScrollState();
            sdkCurrentCandidate.setNewerVersionInstalled(isInstalled);
            sdkCandidatesTable.refresh();
            restoreTableScrollState(scrollState);
            loadSdkCandidate(sdkCurrentCandidate);

            setBusy(false, isInstalled
                    ? "✓ Asennus valmis! Versio " + versionPkg + " on asennettu."
                    : "Asennus päättyi.");

            DialogHelper.showInfo(getWindow(), "Asennus valmis",
                    "Uusi versio asennettu onnistuneesti",
                    "Työkalu: " + tool + "\nAsennettu uusi versio: " + versionPkg);

            // Kysy vanhan version poistosta: "Poistanko vanhan työkalun se ja se vanhan version se ja se? Kyllä vai ei!"
            askToUninstallOldVersion(tool, oldVersionPkg);
        });

        installTask.setOnFailed(e -> {
            setBusy(false, "Asennus epäonnistui: " + installTask.getException().getMessage());
            DialogHelper.showError(getWindow(), "Virhe", "Asennus epäonnistui", installTask.getException().getMessage());
        });

        startBackgroundTask(installTask, "SDKMAN-työkalun asennus: " + tool + " " + versionPkg);
    }

    private void askToUninstallOldVersion(String tool, String oldVersionPkg) {
        if (oldVersionPkg == null || oldVersionPkg.trim().isEmpty()) {
            handleCheckSdkUpdates();
            return;
        }

        boolean confirmUninstall = DialogHelper.showConfirmation(getWindow(),
                "Poistetaanko vanha versio?",
                "Poistanko vanhan työkalun " + tool + " vanhan version " + oldVersionPkg + "?",
                "Kyllä (OK) = Poista vanha versio " + oldVersionPkg + "\nEi (Peruuta) = Säilytä vanha versio");

        if (confirmUninstall) {
            setBusy(true, "Poistetaan vanha versio " + tool + " " + oldVersionPkg + "...");
            Task<String> uninstallTask = new Task<>() {
                @Override
                protected String call() throws Exception {
                    return sdkmanService.runSdkCommand("uninstall", tool, oldVersionPkg);
                }
            };

            uninstallTask.setOnSucceeded(ev -> {
                sdkmanService.clearCache();
                setBusy(false, "✓ Vanha versio " + oldVersionPkg + " poistettu onnistuneesti.");
                DialogHelper.showInfo(getWindow(), "Poisto valmis",
                        "Vanha versio poistettu",
                        "Työkalun " + tool + " vanha versio " + oldVersionPkg + " on poistettu.");
                handleCheckSdkUpdates();
            });

            uninstallTask.setOnFailed(ev -> {
                setBusy(false, "Vanhan version poisto epäonnistui.");
                DialogHelper.showError(getWindow(), "Virhe", "Vanhan version poisto epäonnistui", uninstallTask.getException().getMessage());
                handleCheckSdkUpdates();
            });

            startBackgroundTask(uninstallTask, "SDKMAN-työkalun poisto: " + tool + " " + oldVersionPkg);
        } else {
            handleCheckSdkUpdates();
        }
    }

    @FXML
    private void handleSdkUninstallOld() {
        if (sdkCurrentCandidate == null) return;
        String tool = sdkCurrentCandidate.getSdkTool();
        String oldPkg = sdkCurrentCandidate.getCurrentVersionPackage();

        boolean confirm = DialogHelper.showConfirmation(getWindow(), "Poista vanha versio",
                "Haluatko poistaa vanhemman version " + oldPkg + "?",
                "Suoritetaan taustalla: sdk uninstall " + tool + " " + oldPkg);
        if (!confirm) return;

        setBusy(true, "Poistetaan vanha versio " + tool + " " + oldPkg + "...");
        Task<String> uninstallTask = new Task<>() {
            @Override
            protected String call() throws Exception {
                return sdkmanService.runSdkCommand("uninstall", tool, oldPkg);
            }
        };

        uninstallTask.setOnSucceeded(e -> {
            setBusy(false, "Vanha versio poistettu!");
            sdkmanService.clearCache();
            DialogHelper.showInfo(getWindow(), "Poisto valmis", "Vanha versio poistettu onnistuneesti", uninstallTask.getValue());
            handleCheckSdkUpdates();
        });

        uninstallTask.setOnFailed(e -> {
            setBusy(false, "Poisto epäonnistui.");
            DialogHelper.showError(getWindow(), "Virhe", "Poisto epäonnistui", uninstallTask.getException().getMessage());
        });

        startBackgroundTask(uninstallTask, "SDKMAN-työkalun poisto: " + tool + " " + oldPkg);
    }

    // --- Helper UI Methods ---

    private void setBusy(boolean busy, String message) {
        Platform.runLater(() -> {
            progressBar.setVisible(busy);
            scanButton.setDisable(busy);
            // manageDirsButton is kept enabled so user can always edit directory list
            if (manageDirsButton != null) {
                manageDirsButton.setDisable(false);
            }
            sdkCheckUpdatesButton.setDisable(busy);
            if (checkInstalledUpdatesButton != null) {
                checkInstalledUpdatesButton.setDisable(busy);
            }
            globalStatusLabel.setText(message);
        });
    }

    private Window getWindow() {
        if (manageDirsButton != null && manageDirsButton.getScene() != null) {
            return manageDirsButton.getScene().getWindow();
        }
        if (scanButton != null && scanButton.getScene() != null) {
            return scanButton.getScene().getWindow();
        }
        return null;
    }

    // Active background task registry
    private final Map<Task<?>, String> activeBackgroundTasks = new ConcurrentHashMap<>();

    public synchronized void startBackgroundTask(Task<?> task, String description) {
        if (task == null) return;
        activeBackgroundTasks.put(task, description != null ? description : "Taustatehtävä");

        task.runningProperty().addListener((obs, wasRunning, isRunning) -> {
            if (!isRunning) {
                activeBackgroundTasks.remove(task);
            }
        });

        task.addEventHandler(WorkerStateEvent.WORKER_STATE_SUCCEEDED, e -> activeBackgroundTasks.remove(task));
        task.addEventHandler(WorkerStateEvent.WORKER_STATE_FAILED, e -> activeBackgroundTasks.remove(task));
        task.addEventHandler(WorkerStateEvent.WORKER_STATE_CANCELLED, e -> activeBackgroundTasks.remove(task));

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    public boolean hasActiveBackgroundTasks() {
        return !activeBackgroundTasks.isEmpty();
    }

    public String getActiveBackgroundTasksDescription() {
        StringBuilder sb = new StringBuilder();
        for (String desc : activeBackgroundTasks.values()) {
            sb.append("• ").append(desc);
            String status = globalStatusLabel != null ? globalStatusLabel.getText() : null;
            if (status != null && !status.trim().isEmpty() && !status.equalsIgnoreCase("Valmis")) {
                sb.append("\n  (Nykyinen tilatieto: ").append(status.trim()).append(")");
            }
            sb.append("\n");
        }
        return sb.toString().trim();
    }

    /**
     * Checks if there are active background tasks or unsaved changes before exiting.
     * If a background task is running, warns the user and asks if they want to exit anyway.
     * Returns true if application can safely close, or false if the user cancels.
     */
    public boolean confirmExit() {
        // 1. Check running background tasks
        if (hasActiveBackgroundTasks()) {
            String activeTasksDesc = getActiveBackgroundTasksDescription();
            boolean exitAnyway = DialogHelper.showConfirmation(
                    getWindow(),
                    I18n.get("dialog.bg_running.title"),
                    I18n.get("dialog.bg_running.header"),
                    I18n.get("dialog.bg_running.content", activeTasksDesc)
            );
            if (!exitAnyway) {
                return false; // User cancelled exit
            }

            // Cancel any remaining tasks
            for (Task<?> t : activeBackgroundTasks.keySet()) {
                try {
                    t.cancel(true);
                } catch (Exception ignored) {}
            }
        }

        // 2. Check unsaved changes
        return confirmCloseIfDirty();
    }

    public boolean isEditDirty() {
        return editCurrentItem != null && !editContentTextArea.getText().equals(editOriginalContent);
    }

    public boolean isSdkDirty() {
        return sdkCurrentCandidate != null && !sdkScriptContentTextArea.getText().equals(sdkOriginalContent);
    }

    /**
     * Checks if there are unsaved changes before exiting and asks:
     * "Talletetaanko: kyllä vai ei"
     * Returns true if application can safely close, or false to cancel closing.
     */
    public boolean confirmCloseIfDirty() {
        boolean editDirty = isEditDirty();
        boolean sdkDirty = isSdkDirty();

        if (!editDirty && !sdkDirty) {
            return true;
        }

        StringBuilder sb = new StringBuilder();
        if (editDirty && editCurrentItem != null) {
            sb.append("• ").append(editCurrentItem.getDisplayName()).append(" (Editoi-välilehti)\n");
        }
        if (sdkDirty && sdkCurrentCandidate != null) {
            sb.append("• ").append(sdkCurrentCandidate.getFileDisplayName()).append(" (SdkMan-välilehti)\n");
        }

        DialogHelper.SavePromptResult result = DialogHelper.showSaveConfirmation(
                getWindow(),
                I18n.get("dialog.save_dirty.title"),
                I18n.get("dialog.save_dirty.header", sb.toString()),
                I18n.get("dialog.save_dirty.question")
        );

        if (result == DialogHelper.SavePromptResult.YES) {
            if (editDirty) {
                handleEditSave();
            }
            if (sdkDirty) {
                handleSdkSave();
            }
            return true;
        } else if (result == DialogHelper.SavePromptResult.NO) {
            return true; // Exit without saving
        } else {
            return false; // Cancel, keep window open
        }
    }

    // --- Table Scroll Preservation ---

    private static class TableScrollState {
        final double scrollValue;
        final int selectedIndex;
        final SdkUpdateCandidate selectedItem;

        TableScrollState(double scrollValue, int selectedIndex, SdkUpdateCandidate selectedItem) {
            this.scrollValue = scrollValue;
            this.selectedIndex = selectedIndex;
            this.selectedItem = selectedItem;
        }
    }

    private TableScrollState captureTableScrollState() {
        ScrollBar vBar = getVerticalScrollBar(sdkCandidatesTable);
        double scrollVal = vBar != null ? vBar.getValue() : -1.0;
        int idx = sdkCandidatesTable.getSelectionModel().getSelectedIndex();
        SdkUpdateCandidate item = sdkCandidatesTable.getSelectionModel().getSelectedItem();
        return new TableScrollState(scrollVal, idx, item);
    }

    private void restoreTableScrollState(TableScrollState state) {
        if (state == null) return;
        Platform.runLater(() -> {
            int targetIdx = -1;
            if (state.selectedItem != null) {
                for (int i = 0; i < updateCandidatesList.size(); i++) {
                    SdkUpdateCandidate c = updateCandidatesList.get(i);
                    if (c.getTargetFile().equals(state.selectedItem.getTargetFile()) &&
                            c.getLineNumber() == state.selectedItem.getLineNumber() &&
                            c.getSdkTool().equalsIgnoreCase(state.selectedItem.getSdkTool())) {
                        targetIdx = i;
                        break;
                    }
                }
            }
            if (targetIdx < 0 && state.selectedIndex >= 0 && state.selectedIndex < updateCandidatesList.size()) {
                targetIdx = state.selectedIndex;
            }

            if (targetIdx >= 0) {
                sdkCandidatesTable.getSelectionModel().select(targetIdx);
                sdkCandidatesTable.scrollTo(targetIdx);
            }

            // Restore exact vertical scrollbar position
            Platform.runLater(() -> {
                ScrollBar vBar = getVerticalScrollBar(sdkCandidatesTable);
                if (vBar != null && state.scrollValue >= 0) {
                    vBar.setValue(state.scrollValue);
                }
            });
        });
    }

    private ScrollBar getVerticalScrollBar(TableView<?> tableView) {
        if (tableView == null) return null;
        Set<Node> nodes = tableView.lookupAll(".scroll-bar");
        for (Node node : nodes) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL) {
                return bar;
            }
        }
        return null;
    }

    // ==========================================
    // --- TAB 3: Asennettujen päivitykset ---
    // ==========================================

    private void initTab3Installed() {
        installedUpdatesTable.setItems(filteredInstalledList);

        colInstTool.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getSdkTool()));
        colInstCategory.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCategory()));
        colInstMajor.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getMajorVersion() > 0 ? String.valueOf(data.getValue().getMajorVersion()) : "-"));
        colInstInstalledVersion.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getInstalledVersion()));
        colInstNewerVersion.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getNewerVersionPackage()));
        colInstStatus.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().isNewerAlreadyInstalled() ? "Asennettu" : "Saatavissa"));

        colInstStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if ("Asennettu".equals(item)) {
                        setStyle("-fx-text-fill: #4ade80; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #38bdf8; -fx-font-weight: bold;");
                    }
                }
            }
        });

        installedSearchField.textProperty().addListener((obs, oldVal, newVal) -> {
            String filter = newVal == null ? "" : newVal.trim().toLowerCase();
            filteredInstalledList.setPredicate(item -> {
                if (filter.isEmpty()) return true;
                return item.getSdkTool().toLowerCase().contains(filter) ||
                        item.getCategory().toLowerCase().contains(filter) ||
                        item.getInstalledVersion().toLowerCase().contains(filter) ||
                        item.getNewerVersionPackage().toLowerCase().contains(filter) ||
                        String.valueOf(item.getMajorVersion()).contains(filter);
            });
            updateInstalledCount();
        });

        installedUpdatesTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            selectedInstalledCandidate = newVal;
            updateInstalledDetailBox(newVal);
        });

        updateInstalledCount();
    }

    private void updateInstalledCount() {
        int count = filteredInstalledList.size();
        installedCountLabel.setText(count + (count == 1 ? " kpl päivitys saatavilla" : " kpl päivityksiä saatavilla"));
    }

    private void updateInstalledDetailBox(InstalledToolUpdateCandidate candidate) {
        if (candidate == null) {
            installedDetailBox.setVisible(false);
            installedInstallNewButton.setDisable(true);
            installedUninstallOldButton.setDisable(true);
            return;
        }

        installedDetailBox.setVisible(true);
        installedDetailTitleLabel.setText(String.format("Työkalu: %s (%s) - Pääversio %s",
                candidate.getSdkTool(),
                candidate.getCategory(),
                candidate.getMajorVersion() > 0 ? candidate.getMajorVersion() : "-"));

        String statusText = candidate.isNewerAlreadyInstalled() ? "jo asennettu järjestelmään" : "ei vielä asennettu";
        installedDetailInfoLabel.setText(String.format("Asennettu: %s  ➔  Uusin saatavilla: %s (%s)",
                candidate.getInstalledVersion(),
                candidate.getNewerVersionPackage(),
                statusText));

        installedInstallNewButton.setDisable(candidate.isNewerAlreadyInstalled());
        installedInstallNewButton.setText(candidate.isNewerAlreadyInstalled()
                ? "Uusi versio jo asennettu"
                : "Asenna " + candidate.getNewerVersionPackage() + "...");

        installedUninstallOldButton.setDisable(false);
        installedUninstallOldButton.setText("Poista vanha (" + candidate.getInstalledVersion() + ")...");
    }

    @FXML
    private void handleCheckInstalledToolsUpdates() {
        performCheckInstalledToolsUpdates(true);
    }

    private void performCheckInstalledToolsUpdates(boolean showSummaryDialog) {
        if (sdkmanService.checkStatus() != SdkmanService.SdkmanStatus.OK) {
            DialogHelper.showWarning(getWindow(), "SDKMAN puuttuu", "SDKMAN ei ole käytettävissä",
                    "SDKMAN-työkalua tai sen asennushakemistoa ei löytynyt hakemistosta " + sdkmanService.getSdkmanDir());
            return;
        }

        InstalledTableScrollState scrollState = captureInstalledTableScrollState();
        setBusy(true, "Tarkistetaan asennettujen SDKMAN-työkalujen päivityksiä...");

        Task<List<InstalledToolUpdateCandidate>> task = new Task<>() {
            @Override
            protected List<InstalledToolUpdateCandidate> call() throws Exception {
                List<InstalledToolUpdateCandidate> allCandidates = new ArrayList<>();
                List<String> installedTools = sdkmanService.getInstalledTools();
                int totalTools = installedTools.size();

                for (int i = 0; i < totalTools; i++) {
                    String tool = installedTools.get(i);
                    int currentNumber = i + 1;
                    List<String> installedVersions = sdkmanService.getInstalledVersions(tool);
                    if (installedVersions.isEmpty()) continue;

                    final String preMsg = "Tarkistetaan SDKMAN-työkalua [" + currentNumber + "/" + totalTools + "]: " + tool + "...";
                    Platform.runLater(() -> {
                        progressBar.setProgress((double) (currentNumber - 1) / totalTools);
                        globalStatusLabel.setText(preMsg);
                    });

                    String listOutput = sdkmanService.getSdkListOutput(tool);
                    List<SdkToolVersion> availableVersions = versionParserService.parseSdkListOutput(tool, listOutput, "");

                    List<InstalledToolUpdateCandidate> updates = versionComparator.findInstalledUpdates(
                            tool, installedVersions, availableVersions
                    );
                    allCandidates.addAll(updates);

                    String newestInstalledInfo = formatNewestInstalled(tool, installedVersions);
                    String newestAvailableInfo = formatNewestAvailable(tool, availableVersions);
                    boolean hasUpdates = !updates.isEmpty();

                    final String toolStatusDesc;
                    if (hasUpdates) {
                        toolStatusDesc = "Tarkistettu [" + currentNumber + "/" + totalTools + "]: " + tool +
                                " (asennettu: " + newestInstalledInfo + ", saatavilla: " + newestAvailableInfo +
                                ") -> Uudempi versio saatavilla! (" + updates.size() + " kpl)";
                    } else {
                        toolStatusDesc = "Tarkistettu [" + currentNumber + "/" + totalTools + "]: " + tool +
                                " (asennettu: " + newestInstalledInfo + ", saatavilla: " + newestAvailableInfo +
                                ") -> Uusin versio käytössä.";
                    }

                    Platform.runLater(() -> {
                        progressBar.setProgress((double) currentNumber / totalTools);
                        globalStatusLabel.setText(toolStatusDesc);
                    });
                }

                // Sort by tool, category, majorVersion descending, installedVersion
                allCandidates.sort((a, b) -> {
                    int c = a.getSdkTool().compareToIgnoreCase(b.getSdkTool());
                    if (c != 0) return c;
                    c = a.getCategory().compareToIgnoreCase(b.getCategory());
                    if (c != 0) return c;
                    c = Integer.compare(b.getMajorVersion(), a.getMajorVersion());
                    if (c != 0) return c;
                    return a.getInstalledVersion().compareToIgnoreCase(b.getInstalledVersion());
                });

                return allCandidates;
            }
        };

        task.setOnSucceeded(e -> {
            masterInstalledList.setAll(task.getValue());
            updateInstalledCount();
            int candidateCount = masterInstalledList.size();
            setBusy(false, "✓ Asennettujen työkalujen tarkistus valmis: " + candidateCount + " päivitystä saatavilla.");
            restoreInstalledTableScrollState(scrollState);

            if (showSummaryDialog) {
                StringBuilder dialogMsg = new StringBuilder();
                List<String> installedTools = sdkmanService.getInstalledTools();
                dialogMsg.append("Tarkistettiin ").append(installedTools.size()).append(" työkalua.\n");
                if (candidateCount > 0) {
                    dialogMsg.append("Saatavilla yhteensä ").append(candidateCount).append(" päivitystä:\n\n");
                } else {
                    dialogMsg.append("Kaikki asennetut työkalut ovat ajan tasalla:\n\n");
                }

                Map<String, List<InstalledToolUpdateCandidate>> byTool = masterInstalledList.stream()
                        .collect(Collectors.groupingBy(InstalledToolUpdateCandidate::getSdkTool));

                for (String t : installedTools) {
                    List<String> inst = sdkmanService.getInstalledVersions(t);
                    if (inst.isEmpty()) continue;
                    String instLatest = formatNewestInstalled(t, inst);
                    List<InstalledToolUpdateCandidate> toolUpdates = byTool.get(t);
                    if (toolUpdates != null && !toolUpdates.isEmpty()) {
                        dialogMsg.append("• ").append(t).append(": asennettu uusin ").append(instLatest)
                                .append(" -> saatavilla päivityksiä (").append(toolUpdates.size()).append(" kpl):\n");
                        for (InstalledToolUpdateCandidate u : toolUpdates) {
                            dialogMsg.append("    - [").append(u.getCategory()).append("] ").append(u.getInstalledVersion())
                                    .append(" -> ").append(u.getNewerVersionPackage()).append("\n");
                        }
                    } else {
                        dialogMsg.append("• ").append(t).append(": asennettu uusin ").append(instLatest)
                                .append(" -> Uusin versio käytössä.\n");
                    }
                }

                DialogHelper.showInfo(getWindow(),
                        I18n.get("dialog.installed_summary.title"),
                        I18n.get("dialog.installed_summary.header", candidateCount),
                        dialogMsg.toString().trim());
            }
        });

        task.setOnFailed(e -> {
            setBusy(false, "Päivitysten tarkistus epäonnistui: " + task.getException().getMessage());
            DialogHelper.showError(getWindow(), "Virhe", "Tarkistus epäonnistui", task.getException().getMessage());
        });

        startBackgroundTask(task, "Asennettujen SDKMAN-työkalujen päivitysten tarkistus");
    }

    private String formatNewestInstalled(String tool, List<String> installedVersions) {
        if (installedVersions == null || installedVersions.isEmpty()) return "-";
        if ("java".equalsIgnoreCase(tool)) {
            String fxLatest = installedVersions.stream().filter(p -> p.toLowerCase().contains("fx"))
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a), VersionComparator.extractExactVersion(b)))
                    .orElse(null);
            String graalLatest = installedVersions.stream().filter(p -> { String l = p.toLowerCase(); return l.contains("graal") || l.contains("gra") || l.contains("grl"); })
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a), VersionComparator.extractExactVersion(b)))
                    .orElse(null);
            String stdLatest = installedVersions.stream().filter(p -> "Standard".equalsIgnoreCase(VersionComparator.detectJavaCategory(p)))
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a), VersionComparator.extractExactVersion(b)))
                    .orElse(null);

            List<String> parts = new ArrayList<>();
            if (stdLatest != null) parts.add("Standard " + stdLatest);
            if (fxLatest != null) parts.add("JavaFX " + fxLatest);
            if (graalLatest != null) parts.add("GraalVM " + graalLatest);
            return parts.isEmpty() ? installedVersions.get(0) : String.join(", ", parts);
        } else {
            return installedVersions.stream()
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a), VersionComparator.extractExactVersion(b)))
                    .orElse(installedVersions.get(0));
        }
    }

    private String formatNewestAvailable(String tool, List<SdkToolVersion> availableVersions) {
        if (availableVersions == null || availableVersions.isEmpty()) return "-";
        if ("java".equalsIgnoreCase(tool)) {
            String fxLatest = availableVersions.stream().filter(v -> "JavaFX".equalsIgnoreCase(VersionComparator.detectJavaCategory(v.getVersionPackage())))
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a.getVersionPackage()), VersionComparator.extractExactVersion(b.getVersionPackage())))
                    .map(SdkToolVersion::getVersionPackage).orElse(null);
            String graalLatest = availableVersions.stream().filter(v -> "GraalVM".equalsIgnoreCase(VersionComparator.detectJavaCategory(v.getVersionPackage())))
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a.getVersionPackage()), VersionComparator.extractExactVersion(b.getVersionPackage())))
                    .map(SdkToolVersion::getVersionPackage).orElse(null);
            String stdLatest = availableVersions.stream().filter(v -> "Standard".equalsIgnoreCase(VersionComparator.detectJavaCategory(v.getVersionPackage())))
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a.getVersionPackage()), VersionComparator.extractExactVersion(b.getVersionPackage())))
                    .map(SdkToolVersion::getVersionPackage).orElse(null);

            List<String> parts = new ArrayList<>();
            if (stdLatest != null) parts.add("Standard " + stdLatest);
            if (fxLatest != null) parts.add("JavaFX " + fxLatest);
            if (graalLatest != null) parts.add("GraalVM " + graalLatest);
            return parts.isEmpty() ? availableVersions.get(0).getVersionPackage() : String.join(", ", parts);
        } else {
            return availableVersions.stream()
                    .max((a, b) -> SdkToolVersion.compareVersionStrings(VersionComparator.extractExactVersion(a.getVersionPackage()), VersionComparator.extractExactVersion(b.getVersionPackage())))
                    .map(SdkToolVersion::getVersionPackage)
                    .orElse("-");
        }
    }

    @FXML
    private void handleInstallFromInstalledTab() {
        if (selectedInstalledCandidate == null) return;
        String tool = selectedInstalledCandidate.getSdkTool();
        String newPkg = selectedInstalledCandidate.getNewerVersionPackage();
        String oldPkg = selectedInstalledCandidate.getInstalledVersion();

        if (selectedInstalledCandidate.isNewerAlreadyInstalled()) {
            DialogHelper.showInfo(getWindow(), "Jo asennettu", "Versio on jo asennettu",
                    "Versio " + newPkg + " on jo asennettu järjestelmään.");
            return;
        }

        setBusy(true, "Asennetaan uutta versiota " + tool + " " + newPkg + "...");

        Task<String> installTask = new Task<>() {
            @Override
            protected String call() throws Exception {
                return sdkmanService.runSdkCommand("install", tool, newPkg);
            }
        };

        installTask.setOnSucceeded(e -> {
            sdkmanService.clearCache();
            setBusy(false, "✓ Asennus suoritettu: " + tool + " " + newPkg);
            DialogHelper.showInfo(getWindow(), "Asennus valmis", "Uusi versio asennettu",
                    "Uusi versio " + tool + " " + newPkg + " asennettiin onnistuneesti!");

            askToUninstallOldVersionFromInstalledTab(tool, oldPkg);
        });

        installTask.setOnFailed(e -> {
            setBusy(false, "Asennus epäonnistui: " + installTask.getException().getMessage());
            DialogHelper.showError(getWindow(), "Virhe", "Asennus epäonnistui", installTask.getException().getMessage());
        });

        startBackgroundTask(installTask, "SDKMAN-työkalun asennus (Asennetut-välilehti): " + tool + " " + newPkg);
    }

    private void askToUninstallOldVersionFromInstalledTab(String tool, String oldPkg) {
        if (oldPkg == null || oldPkg.trim().isEmpty()) {
            handleCheckInstalledToolsUpdates();
            handleCheckSdkUpdates();
            return;
        }

        boolean confirmUninstall = DialogHelper.showConfirmation(getWindow(),
                "Poistetaanko vanha versio?",
                "Poistanko vanhan työkalun " + tool + " vanhan version " + oldPkg + "?",
                "Kyllä (OK) = Poista vanha versio " + oldPkg + "\nEi (Peruuta) = Säilytä vanha versio");

        if (confirmUninstall) {
            setBusy(true, "Poistetaan vanha versio " + tool + " " + oldPkg + "...");
            Task<String> uninstallTask = new Task<>() {
                @Override
                protected String call() throws Exception {
                    return sdkmanService.runSdkCommand("uninstall", tool, oldPkg);
                }
            };

            uninstallTask.setOnSucceeded(ev -> {
                sdkmanService.clearCache();
                setBusy(false, "✓ Vanha versio " + oldPkg + " poistettu onnistuneesti.");
                DialogHelper.showInfo(getWindow(), "Poisto valmis",
                        "Vanha versio poistettu",
                        "Työkalun " + tool + " vanha versio " + oldPkg + " on poistettu.");
                handleCheckInstalledToolsUpdates();
                handleCheckSdkUpdates();
            });

            uninstallTask.setOnFailed(ev -> {
                setBusy(false, "Vanhan version poisto epäonnistui.");
                DialogHelper.showError(getWindow(), "Virhe", "Vanhan version poisto epäonnistui", uninstallTask.getException().getMessage());
                handleCheckInstalledToolsUpdates();
                handleCheckSdkUpdates();
            });

            startBackgroundTask(uninstallTask, "SDKMAN-työkalun poisto (Asennetut-välilehti): " + tool + " " + oldPkg);
        } else {
            handleCheckInstalledToolsUpdates();
            handleCheckSdkUpdates();
        }
    }

    @FXML
    private void handleUninstallFromInstalledTab() {
        if (selectedInstalledCandidate == null) return;
        String tool = selectedInstalledCandidate.getSdkTool();
        String oldPkg = selectedInstalledCandidate.getInstalledVersion();

        boolean confirm = DialogHelper.showConfirmation(getWindow(), "Poista vanha versio",
                "Haluatko poistaa vanhemman version " + oldPkg + "?",
                "Suoritetaan taustalla: sdk uninstall " + tool + " " + oldPkg);
        if (!confirm) return;

        setBusy(true, "Poistetaan versio " + tool + " " + oldPkg + "...");
        Task<String> uninstallTask = new Task<>() {
            @Override
            protected String call() throws Exception {
                return sdkmanService.runSdkCommand("uninstall", tool, oldPkg);
            }
        };

        uninstallTask.setOnSucceeded(e -> {
            sdkmanService.clearCache();
            setBusy(false, "Versio poistettu!");
            DialogHelper.showInfo(getWindow(), "Poisto valmis", "Versio poistettu onnistuneesti", uninstallTask.getValue());
            handleCheckInstalledToolsUpdates();
            handleCheckSdkUpdates();
        });

        uninstallTask.setOnFailed(e -> {
            setBusy(false, "Poisto epäonnistui.");
            DialogHelper.showError(getWindow(), "Virhe", "Poisto epäonnistui", uninstallTask.getException().getMessage());
        });

        startBackgroundTask(uninstallTask, "SDKMAN-työkalun poisto (Asennetut-välilehti): " + tool + " " + oldPkg);
    }

    // --- Tab 3 Scroll Preservation ---

    private static class InstalledTableScrollState {
        final double scrollValue;
        final int selectedIndex;
        final InstalledToolUpdateCandidate selectedItem;

        InstalledTableScrollState(double scrollValue, int selectedIndex, InstalledToolUpdateCandidate selectedItem) {
            this.scrollValue = scrollValue;
            this.selectedIndex = selectedIndex;
            this.selectedItem = selectedItem;
        }
    }

    private InstalledTableScrollState captureInstalledTableScrollState() {
        ScrollBar vBar = getVerticalScrollBar(installedUpdatesTable);
        double scrollVal = vBar != null ? vBar.getValue() : -1.0;
        int idx = installedUpdatesTable.getSelectionModel().getSelectedIndex();
        InstalledToolUpdateCandidate item = installedUpdatesTable.getSelectionModel().getSelectedItem();
        return new InstalledTableScrollState(scrollVal, idx, item);
    }

    private void restoreInstalledTableScrollState(InstalledTableScrollState state) {
        if (state == null) return;
        Platform.runLater(() -> {
            int targetIdx = -1;
            if (state.selectedItem != null) {
                for (int i = 0; i < masterInstalledList.size(); i++) {
                    InstalledToolUpdateCandidate c = masterInstalledList.get(i);
                    if (c.getSdkTool().equalsIgnoreCase(state.selectedItem.getSdkTool()) &&
                            c.getInstalledVersion().equalsIgnoreCase(state.selectedItem.getInstalledVersion())) {
                        targetIdx = i;
                        break;
                    }
                }
            }
            if (targetIdx < 0 && state.selectedIndex >= 0 && state.selectedIndex < masterInstalledList.size()) {
                targetIdx = state.selectedIndex;
            }

            if (targetIdx >= 0) {
                installedUpdatesTable.getSelectionModel().select(targetIdx);
                installedUpdatesTable.scrollTo(targetIdx);
            }

            Platform.runLater(() -> {
                ScrollBar vBar = getVerticalScrollBar(installedUpdatesTable);
                if (vBar != null && state.scrollValue >= 0) {
                    vBar.setValue(state.scrollValue);
                }
            });
        });
    }

    // ==========================================
    // --- TAB 4: Asetukset & Ulkoinen editori ---
    // ==========================================

    private void initTab4Settings() {
        if (settingsExternalEditorField != null) {
            settingsExternalEditorField.setText(settingsService.getExternalEditor());
        }
        updateRootDirsCount();
    }

    @FXML
    private void handleSettingsBrowseEditor() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Valitse ulkoinen editori");
        String current = settingsExternalEditorField != null ? settingsExternalEditorField.getText() : "";
        if (current != null && !current.trim().isEmpty() && Files.isRegularFile(Paths.get(current.trim()))) {
            chooser.setInitialDirectory(new File(current.trim()).getParentFile());
        } else if (Files.isDirectory(Paths.get("/usr/bin"))) {
            chooser.setInitialDirectory(new File("/usr/bin"));
        } else {
            chooser.setInitialDirectory(new File(System.getProperty("user.home")));
        }

        File file = chooser.showOpenDialog(getWindow());
        if (file != null) {
            settingsExternalEditorField.setText(file.getAbsolutePath());
        }
    }

    @FXML
    private void handleSettingsSave() {
        String editorPath = settingsExternalEditorField != null ? settingsExternalEditorField.getText() : "";
        settingsService.saveExternalEditor(editorPath);
        if (settingsLanguageComboBox != null && settingsLanguageComboBox.getValue() != null) {
            settingsService.saveLanguage(settingsLanguageComboBox.getValue().code());
        }
        if (settingsStatusLabel != null) {
            settingsStatusLabel.setText(I18n.get("tab4.saved"));
        }
        DialogHelper.showInfo(getWindow(), I18n.get("tab4.title"), I18n.get("tab4.saved"),
                editorPath.isEmpty()
                        ? I18n.get("tab4.editor.tip")
                        : I18n.get("tab4.editor.title") + ": " + editorPath);
    }

    /**
     * Opens the given target file in the configured external editor, or falls back to system default.
     */
    public void openInExternalEditor(Path target) {
        if (target == null || !Files.isRegularFile(target)) {
            DialogHelper.showError(getWindow(), "Virhe", "Tiedostoa ei löydy",
                    "Avattavaa tiedostoa ei ole olemassa:\n" + target);
            return;
        }

        String customEditor = settingsService.getExternalEditor();
        try {
            if (customEditor != null && !customEditor.trim().isEmpty()) {
                List<String> command = new ArrayList<>(Arrays.asList(customEditor.trim().split("\\s+")));
                command.add(target.toAbsolutePath().toString());
                new ProcessBuilder(command).start();
                globalStatusLabel.setText("✓ Avattu editorissa (" + customEditor + "): " + target.getFileName());
            } else {
                if (OsHelper.isWindows()) {
                    new ProcessBuilder("cmd.exe", "/c", "start", "", target.toAbsolutePath().toString()).start();
                } else if (OsHelper.isMac()) {
                    new ProcessBuilder("open", target.toAbsolutePath().toString()).start();
                } else {
                    new ProcessBuilder("xdg-open", target.toAbsolutePath().toString()).start();
                }
                globalStatusLabel.setText("✓ Avattu järjestelmän oletuseditorissa: " + target.getFileName());
            }
        } catch (IOException ex) {
            DialogHelper.showError(getWindow(), "Avaus epäonnistui",
                    "Ulkoisen editorin käynnistys epäonnistui: " + (customEditor == null || customEditor.isEmpty() ? "järjestelmän oletus" : customEditor),
                    ex.getMessage());
        }
    }

    /**
     * Attaches Ctrl+E / Cmd+E shortcut listener to a script TextArea.
     * When pressed, detects if the current caret line references another script and opens it;
     * otherwise opens the current file.
     */
    private void setupCtrlEHandler(TextArea textArea, java.util.function.Supplier<Path> currentFileSupplier) {
        if (textArea == null) return;
        textArea.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if ((event.isControlDown() || event.isMetaDown()) && event.getCode() == KeyCode.E) {
                event.consume();
                Path currentFile = currentFileSupplier.get();
                if (currentFile == null) return;

                int caret = textArea.getCaretPosition();
                String text = textArea.getText();
                if (text == null || text.isEmpty()) {
                    openInExternalEditor(currentFile);
                    return;
                }

                int lineStart = text.lastIndexOf('\n', Math.max(0, caret - 1));
                lineStart = lineStart == -1 ? 0 : lineStart + 1;
                int lineEnd = text.indexOf('\n', caret);
                lineEnd = lineEnd == -1 ? text.length() : lineEnd;

                String currentLine = text.substring(lineStart, lineEnd);
                List<Path> refFiles = scriptScanService.findReferencedScriptsInLine(currentFile, currentLine);

                if (!refFiles.isEmpty()) {
                    Path refTarget = refFiles.get(0);
                    globalStatusLabel.setText("Avataan riviltä viitattu skripti: " + refTarget.getFileName());
                    openInExternalEditor(refTarget);
                } else {
                    // No referenced script on this specific line -> open current file
                    openInExternalEditor(currentFile);
                }
            }
        });
    }
}
