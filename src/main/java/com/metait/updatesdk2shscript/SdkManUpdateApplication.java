package com.metait.updatesdk2shscript;

import com.metait.updatesdk2shscript.controller.MainController;
import com.metait.updatesdk2shscript.service.I18n;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class SdkManUpdateApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(SdkManUpdateApplication.class.getResource("main-view.fxml"));
        Scene scene = new Scene(fxmlLoader.load(), 1100, 780);

        String css = SdkManUpdateApplication.class.getResource("dark-theme.css") != null
                ? SdkManUpdateApplication.class.getResource("dark-theme.css").toExternalForm()
                : null;
        if (css != null) {
            scene.getStylesheets().add(css);
        }

        stage.setTitle(I18n.get("app.title"));
        stage.setScene(scene);

        MainController controller = fxmlLoader.getController();
        stage.setOnCloseRequest(event -> {
            if (!controller.confirmExit()) {
                event.consume();
            }
        });

        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
