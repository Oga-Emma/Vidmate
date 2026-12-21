package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileNames;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.feather.Feather;

import java.io.File;
import java.util.ArrayList;
import java.util.function.Consumer;

/** The clickable path from the file system root down to the open folder. */
public class BreadcrumbBar extends HBox {

    private Consumer<File> onNavigate = folder -> {
    };

    public BreadcrumbBar() {
        getStyleClass().add("breadcrumb");
    }

    public void setOnNavigate(Consumer<File> onNavigate) {
        this.onNavigate = onNavigate;
    }

    /** For when no single folder is open. */
    public void showText(String text) {
        getChildren().setAll(currentCrumb(text));
    }

    /** @param searching true while showing search results, which makes the folder itself a link back to it */
    public void showFolder(File folder, boolean searching) {
        var chain = new ArrayList<File>();
        for (var file = folder; file != null; file = file.getParentFile()) chain.addFirst(file);

        getChildren().clear();
        for (File file : chain) {
            if (!getChildren().isEmpty()) {
                getChildren().add(Icons.of(Feather.CHEVRON_RIGHT, 12, "crumb-sep"));
            }
            var isCurrent = file.equals(folder) && !searching;
            getChildren().add(isCurrent ? currentCrumb(FileNames.of(file)) : linkCrumb(file));
        }
    }

    private static Label currentCrumb(String text) {
        var crumb = new Label(text);
        crumb.getStyleClass().addAll("crumb", "crumb-current");
        return crumb;
    }

    private Label linkCrumb(File folder) {
        var crumb = new Label(FileNames.of(folder));
        crumb.getStyleClass().add("crumb");
        crumb.setOnMouseClicked(event -> onNavigate.accept(folder));
        return crumb;
    }
}
