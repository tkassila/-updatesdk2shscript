module com.metait.updatesdk2shscript {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.metait.updatesdk2shscript to javafx.fxml;
    exports com.metait.updatesdk2shscript;
}