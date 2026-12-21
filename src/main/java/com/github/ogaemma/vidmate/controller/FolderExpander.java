package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.DirectoryListing;
import com.github.ogaemma.vidmate.model.ExpandedFolders;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.service.FileSearchService;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** Shows the contents of folders inside the file table, below the folder's own row. */
class FolderExpander {

    private final TableView<FileItem> table;
    private final ObservableList<FileItem> rows;
    private final FileSearchService searchService;
    private final Executor executor;
    private final Consumer<FileItem> onUnreadable;

    private final ExpandedFolders expanded = new ExpandedFolders();
    private final Map<FileItem, Task<?>> loading = new IdentityHashMap<>();

    /** @param onUnreadable told about folders that stay collapsed because they can't be read */
    FolderExpander(TableView<FileItem> table, ObservableList<FileItem> rows, FileSearchService searchService,
                   Executor executor, Consumer<FileItem> onUnreadable) {
        this.table = table;
        this.rows = rows;
        this.searchService = searchService;
        this.executor = executor;
        this.onUnreadable = onUnreadable;
        table.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKey);
    }

    /** True as soon as the user expands the folder, also while its contents are still being read. */
    boolean isExpanded(FileItem folder) {
        return expanded.contains(folder) || loading.containsKey(folder);
    }

    int depthOf(FileItem item) {
        return expanded.depthOf(item);
    }

    FileItem rootOf(FileItem item) {
        return expanded.rootOf(item);
    }

    /** The number of rows without the contents of expanded folders. */
    int topLevelCount() {
        return rows.size() - expanded.nestedCount();
    }

    void sort(Comparator<FileItem> order) {
        expanded.sort(rows, order);
    }

    void toggle(FileItem folder) {
        if (isExpanded(folder)) {
            collapse(folder);
        } else {
            expand(folder);
        }
    }

    /** Forgets everything, for when the table is about to show something else. */
    void clear() {
        loading.values().forEach(Task::cancel);
        loading.clear();
        expanded.clear();
    }

    private void expand(FileItem folder) {
        var task = new Task<DirectoryListing>() {
            @Override
            protected DirectoryListing call() {
                return searchService.list(folder.file());
            }
        };
        task.setOnSucceeded(event -> {
            // Cancelling comes too late for a folder that has just been read.
            if (!loading.remove(folder, task)) return;
            var listing = task.getValue();
            if (listing.unreadable().isEmpty()) {
                expanded.add(folder, listing.items());
                rows.addAll(indexOf(folder) + 1, listing.items());
                table.sort();
            } else {
                onUnreadable.accept(folder);
            }
            table.refresh();
        });
        loading.put(folder, task);
        table.refresh();
        executor.execute(task);
    }

    private void collapse(FileItem folder) {
        var task = loading.remove(folder);
        if (task != null) task.cancel();

        var selected = table.getSelectionModel().getSelectedItem();
        int start = indexOf(folder) + 1;
        var hidden = expanded.remove(folder);
        rows.remove(start, start + hidden.size());
        if (hidden.stream().anyMatch(it -> it == selected)) select(folder);
        table.refresh();
    }

    /** Like in Finder: right expands, left collapses or goes up to the folder the row is in. */
    private void handleKey(KeyEvent event) {
        var item = table.getSelectionModel().getSelectedItem();
        if (item == null || event.isShiftDown() || event.isShortcutDown() || event.isAltDown()) return;

        if (event.getCode() == KeyCode.RIGHT) {
            if (item.directory() && !isExpanded(item)) expand(item);
            event.consume();
        } else if (event.getCode() == KeyCode.LEFT) {
            if (isExpanded(item)) {
                collapse(item);
            } else if (expanded.parentOf(item) != null) {
                select(expanded.parentOf(item));
            }
            event.consume();
        }
    }

    private void select(FileItem item) {
        int index = indexOf(item);
        table.getSelectionModel().clearAndSelect(index);
        table.getFocusModel().focus(index);
    }

    private int indexOf(FileItem item) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i) == item) return i;
        }
        throw new IllegalStateException("Not in the table: " + item.path());
    }
}
