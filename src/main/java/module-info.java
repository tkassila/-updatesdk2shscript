module com.metait.updatesdk2shscript {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.prefs;

    opens com.metait.updatesdk2shscript to javafx.fxml;
    opens com.metait.updatesdk2shscript.controller to javafx.fxml;
    opens com.metait.updatesdk2shscript.model to javafx.base;

    exports com.metait.updatesdk2shscript;
    exports com.metait.updatesdk2shscript.model;
    exports com.metait.updatesdk2shscript.controller;
    exports com.metait.updatesdk2shscript.service;
    exports com.metait.updatesdk2shscript.util;
}
