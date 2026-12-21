package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;
import javafx.scene.layout.StackPane;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

/** Builds the icons used across the views. */
public final class Icons {

    private Icons() {
    }

    public static FontIcon of(Feather glyph, int size, String... styleClasses) {
        var icon = new FontIcon(glyph);
        icon.setIconSize(size);
        icon.getStyleClass().addAll(styleClasses);
        return icon;
    }

    public static FontIcon of(FileItem item, int size) {
        return of(item.directory() ? Feather.FOLDER : item.isVideo() ? Feather.FILM : Feather.FILE, size);
    }

    /** Makes a box show the given item, tinted by its kind. */
    public static void showIn(StackPane box, FileItem item, int size) {
        box.getStyleClass().removeAll("folder", "video");
        if (item.directory()) {
            box.getStyleClass().add("folder");
        } else if (item.isVideo()) {
            box.getStyleClass().add("video");
        }
        box.getChildren().setAll(of(item, size));
    }

    public static void showNoSelectionIn(StackPane box) {
        box.getStyleClass().removeAll("folder", "video");
        box.getChildren().setAll(of(Feather.IMAGE, 56));
    }
}
