package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;
import javafx.beans.binding.Bindings;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableRow;

import java.util.function.Consumer;

/** A row that opens its file on double click and offers the other actions in a context menu. */
public class FileTableRow extends TableRow<FileItem> {

    public FileTableRow(FileActions actions) {
        setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && !isEmpty()) {
                actions.open(getItem());
            }
        });

        var menu = new ContextMenu(
                menuItem("Launch", actions::open),
                menuItem("Show in new tab", actions::openInNewTab),
                menuItem("Show in finder", actions::revealInFinder),
                menuItem("Open enclosing folder", actions::openEnclosingFolder));
        contextMenuProperty().bind(Bindings.when(emptyProperty()).then((ContextMenu) null).otherwise(menu));
    }

    private MenuItem menuItem(String text, Consumer<FileItem> action) {
        var menuItem = new MenuItem(text);
        menuItem.setOnAction(event -> {
            if (getItem() != null) action.accept(getItem());
        });
        return menuItem;
    }
}
