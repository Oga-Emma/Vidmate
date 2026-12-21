package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Icon and file name, with the size (and the location, for deep search hits) underneath. */
public class FileNameCell extends TableCell<FileItem, String> {

    private final StackPane icon = new StackPane();
    private final Label name = new Label();
    private final Label details = new Label();
    private final HBox row = new HBox(icon, new VBox(2, name, details));

    public FileNameCell() {
        icon.getStyleClass().add("file-icon");
        name.getStyleClass().add("file-name");
        details.getStyleClass().add("file-meta");
        row.getStyleClass().add("file-cell");
    }

    @Override
    protected void updateItem(String value, boolean empty) {
        super.updateItem(value, empty);
        var item = empty ? null : getTableRow().getItem();
        if (item == null) {
            setGraphic(null);
            return;
        }
        Icons.showIn(icon, item, 16);
        name.setText(item.name());
        details.setText(item.fromSearch()
                ? item.sizeLabel() + " · " + item.file().getParent()
                : item.sizeLabel());
        setGraphic(row);
    }
}
