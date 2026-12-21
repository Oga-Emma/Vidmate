module com.github.ogaemma.vidmate {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.feather;
    requires java.desktop;
    requires java.prefs;

    opens com.github.ogaemma.vidmate.controller to javafx.fxml;

    exports com.github.ogaemma.vidmate;
    exports com.github.ogaemma.vidmate.view to javafx.fxml;
}
