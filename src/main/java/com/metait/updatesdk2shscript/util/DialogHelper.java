package com.metait.updatesdk2shscript.util;

import com.metait.updatesdk2shscript.service.I18n;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

import java.util.Optional;

public final class DialogHelper {
    private DialogHelper() {}

    public enum SavePromptResult {
        YES,
        NO,
        CANCEL
    }

    public static SavePromptResult showSaveConfirmation(Window owner, String title, String header, String content) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(content);

        ButtonType btnYes = new ButtonType(I18n.getOrDefault("dialog.save_dirty.yes", "Kyllä"), ButtonBar.ButtonData.YES);
        ButtonType btnNo = new ButtonType(I18n.getOrDefault("dialog.save_dirty.no", "Ei"), ButtonBar.ButtonData.NO);
        ButtonType btnCancel = new ButtonType(I18n.getOrDefault("dialog.save_dirty.cancel", "Peruuta"), ButtonBar.ButtonData.CANCEL_CLOSE);

        alert.getButtonTypes().setAll(btnYes, btnNo, btnCancel);

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent()) {
            if (result.get() == btnYes) {
                return SavePromptResult.YES;
            } else if (result.get() == btnNo) {
                return SavePromptResult.NO;
            }
        }
        return SavePromptResult.CANCEL;
    }

    public static void showInfo(Window owner, String title, String header, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.showAndWait();
    }

    public static void showWarning(Window owner, String title, String header, String content) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.showAndWait();
    }

    public static void showError(Window owner, String title, String header, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.showAndWait();
    }

    public static boolean showConfirmation(Window owner, String title, String header, String content) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(content);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }
}
