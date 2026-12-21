package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;

/** The file type as a small pill. */
public class FileTypeCell extends TableCell<FileItem, String> {

    private final Label pill = new Label();

    public FileTypeCell() {
        pill.getStyleClass().add("type-pill");
    }

    @Override
    protected void updateItem(String value, boolean empty) {
        super.updateItem(value, empty);
        pill.setText(value);
        setGraphic(empty || value == null ? null : pill);
    }
}
