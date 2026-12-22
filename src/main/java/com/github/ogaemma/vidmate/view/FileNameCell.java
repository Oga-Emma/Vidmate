package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** Icon and file name, for folders with an arrow that shows their contents below, and with the size (and the location, for deep search hits) underneath the name. */
public class FileNameCell extends TableCell<FileItem, String> {

    private static final int INDENT = 24;

    private final StackPane icon = new StackPane();
    private final Label name = new Label();
    private final Label details = new Label();
    private final StackPane arrow = new StackPane();
    private final VBox text = new VBox(2, name, details);
    private final HBox row = new HBox(arrow, icon, text);

    private final ToIntFunction<FileItem> depth;
    private final Predicate<FileItem> expanded;

    /** @param depth how many expanded folders the item is inside of */
    public FileNameCell(ToIntFunction<FileItem> depth, Predicate<FileItem> expanded, Consumer<FileItem> onToggle) {
        this.depth = depth;
        this.expanded = expanded;
        arrow.getStyleClass().add("folder-arrow");
        arrow.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && isFolder()) onToggle.accept(getTableRow().getItem());
        });
        // The arrow neither selects nor opens the row.
        arrow.addEventHandler(MouseEvent.ANY, event -> {
            if (isFolder()) event.consume();
        });
        icon.getStyleClass().add("file-icon");
        name.getStyleClass().add("file-name");
        details.getStyleClass().add("file-meta");
        row.getStyleClass().add("file-cell");
        text.getStyleClass().add("file-text");
    }

    @Override
    protected void updateItem(String value, boolean empty) {
        super.updateItem(value, empty);
        var item = empty ? null : getTableRow().getItem();
        if (item == null) {
            setGraphic(null);
            return;
        }
        showArrow(item);
        Icons.showIn(icon, item, 16);
        name.setText(item.name());
        details.setText(item.fromSearch()
                ? item.sizeLabel() + " · " + item.file().getParent()
                : item.sizeLabel());
        setGraphic(row);
    }

    private void showArrow(FileItem item) {
        HBox.setMargin(arrow, new Insets(0, 0, 0, depth.applyAsInt(item) * INDENT));
        if (item.directory()) {
            var isExpanded = expanded.test(item);
            arrow.getChildren().setAll(Icons.of(isExpanded ? Feather.CHEVRON_DOWN : Feather.CHEVRON_RIGHT, 14));
            arrow.setAccessibleText((isExpanded ? "Collapse " : "Expand ") + item.name());
        } else {
            arrow.getChildren().clear(); // the empty space keeps the icons in line
            arrow.setAccessibleText(null);
        }
    }

    private boolean isFolder() {
        return !arrow.getChildren().isEmpty();
    }
}
