package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.service.FileSearchService;
import com.github.ogaemma.vidmate.view.FolderContentCell;
import com.github.ogaemma.vidmate.view.Icons;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.StackPane;

import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** The right side: facts about the selected file, or what is inside the selected folder. */
public class DetailsController {

    @FXML private StackPane detailsIcon;
    @FXML private Label detailsNameLabel;
    @FXML private Label detailsMetaLabel;
    @FXML private ListView<FileItem> contentListView;

    private final FileSearchService searchService;
    private final Executor executor;
    private Consumer<FileItem> onOpen = item -> {
    };

    /** The folder whose contents are wanted; reading it can finish after the user has moved on. */
    private FileItem currentFolder;

    DetailsController(FileSearchService searchService, Executor executor) {
        this.searchService = searchService;
        this.executor = executor;
    }

    void setOnOpen(Consumer<FileItem> onOpen) {
        this.onOpen = onOpen;
    }

    @FXML
    private void initialize() {
        contentListView.setCellFactory(list -> new FolderContentCell());
        contentListView.setOnMouseClicked(event -> {
            var selected = contentListView.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 2 && selected != null) onOpen.accept(selected);
        });
    }

    void show(FileItem item) {
        Icons.showIn(detailsIcon, item);
        detailsNameLabel.setText(item.name());
        var facts = item.directory()
                ? "Folder · " + item.modifiedLabel()
                : item.typeLabel() + " · " + item.sizeLabel() + " · " + item.modifiedLabel();
        detailsMetaLabel.setText(facts + "\n" + item.path());

        clearContents();
        if (item.directory()) {
            loadContents(item);
        } else {
            contentListView.getItems().setAll(item);
        }
    }

    void clearContents() {
        currentFolder = null;
        contentListView.getItems().clear();
    }

    private void loadContents(FileItem folder) {
        currentFolder = folder;
        executor.execute(() -> {
            var contents = searchService.list(folder.file()).items();
            Platform.runLater(() -> {
                if (currentFolder == folder) contentListView.getItems().setAll(contents);
            });
        });
    }
}
