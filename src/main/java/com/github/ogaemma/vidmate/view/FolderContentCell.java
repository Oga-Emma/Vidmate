package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;
import javafx.scene.control.ListCell;

/** One line in the details panel's list of what is inside a folder. */
public class FolderContentCell extends ListCell<FileItem> {

    @Override
    protected void updateItem(FileItem item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
            setText(null);
            setGraphic(null);
            return;
        }
        setText(item.name());
        setGraphic(Icons.of(item, 14));
    }
}
