package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileFacts;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.service.FileSearchService;
import com.github.ogaemma.vidmate.service.PreviewService;
import com.github.ogaemma.vidmate.view.FactRow;
import com.github.ogaemma.vidmate.view.FileActions;
import com.github.ogaemma.vidmate.view.FolderContentCell;
import com.github.ogaemma.vidmate.view.Icons;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** The right side: a preview of the selected file with its facts, and what is inside a selected folder. */
public class DetailsController {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    /** So that moving through the list with the arrow keys doesn't start loading every file on the way. */
    private static final Duration LOAD_DELAY = Duration.millis(150);

    @FXML private StackPane previewIcon;
    @FXML private ImageView previewImage;
    @FXML private Button playButton;
    @FXML private Label nameLabel;
    @FXML private Label typeLabel;
    @FXML private Label sizeLabel;
    @FXML private VBox factsBox;
    @FXML private VBox contentsBox;
    @FXML private ListView<FileItem> contentListView;
    @FXML private Node actionsBar;

    private final FileSearchService searchService;
    private final PreviewService previewService;
    private final Executor executor;
    private final PauseTransition loadDelay = new PauseTransition(LOAD_DELAY);
    private FileActions actions;

    private FileItem current;
    private Task<?> currentTask;

    DetailsController(FileSearchService searchService, PreviewService previewService, Executor executor) {
        this.searchService = searchService;
        this.previewService = previewService;
        this.executor = executor;
    }

    void setActions(FileActions actions) {
        this.actions = actions;
    }

    @FXML
    private void initialize() {
        contentListView.setCellFactory(list -> new FolderContentCell());
        contentListView.setOnMouseClicked(event -> {
            var selected = contentListView.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 2 && selected != null) actions.open(selected);
        });
        clear();
    }

    /** Back to the state without a selected file. */
    void clear() {
        cancelLoading();
        current = null;
        previewImage.setImage(null);
        Icons.showNoSelectionIn(previewIcon);
        nameLabel.setText("No selection");
        typeLabel.setText("Select a file or folder to preview it.");
        sizeLabel.setText("");
        factsBox.getChildren().clear();
        contentListView.getItems().clear();
        setShown(playButton, false);
        setShown(contentsBox, false);
        setShown(actionsBar, false);
    }

    void show(FileItem item) {
        clear();
        current = item;
        if (item.isVideo() || item.isImage()) {
            previewIcon.getChildren().clear(); // the play button takes its place
            setShown(playButton, true);
        } else {
            Icons.showIn(previewIcon, item, 56);
        }
        nameLabel.setText(item.name());
        typeLabel.setText(item.directory() ? "Folder" : item.typeLabel() + (item.isVideo() ? " video" : item.isImage() ? " image" : " file"));
        sizeLabel.setText(item.directory() ? "" : item.sizeLabel());
        showFacts(item, FileFacts.UNKNOWN);
        setShown(contentsBox, item.directory());
        setShown(actionsBar, true);

        loadDelay.setOnFinished(event -> load(item));
        loadDelay.playFromStart();
    }

    private void load(FileItem item) {
        var task = new Task<Void>() {
            @Override
            protected Void call() {
                if (item.directory()) {
                    var contents = searchService.list(item.file()).items();
                    publish(this, () -> contentListView.getItems().setAll(contents));
                }
                var facts = previewService.readFacts(item);
                publish(this, () -> showFacts(item, facts));
                previewService.createThumbnail(item, facts)
                        .map(bytes -> new Image(new ByteArrayInputStream(bytes)))
                        .filter(image -> !image.isError())
                        .ifPresent(image -> publish(this, () -> showImage(image)));
                return null;
            }
        };
        currentTask = task;
        executor.execute(task);
    }

    /** Updates the view, unless the user has moved on to another file by then. */
    private static void publish(Task<?> task, Runnable update) {
        Platform.runLater(() -> {
            if (!task.isCancelled()) update.run();
        });
    }

    void cancelLoading() {
        loadDelay.stop();
        if (currentTask != null) currentTask.cancel();
    }

    private void showImage(Image image) {
        previewIcon.getChildren().clear();
        previewImage.setImage(image);
    }

    private void showFacts(FileItem item, FileFacts facts) {
        var rows = new ArrayList<Node>(List.of(
                new FactRow("Created", facts.created().map(DetailsController::format).orElse("–")),
                new FactRow("Modified", format(item.modified()))));
        facts.lastOpened().ifPresent(it -> rows.add(new FactRow("Last opened", format(it))));
        facts.duration().ifPresent(it -> rows.add(new FactRow("Duration", FileFacts.formatDuration(it))));
        facts.dimensions().ifPresent(it -> rows.add(new FactRow("Dimensions", it.width() + "×" + it.height())));
        rows.add(new FactRow("Location", String.valueOf(item.file().getParent())));
        factsBox.getChildren().setAll(rows);
    }

    private static String format(LocalDateTime time) {
        return time.format(DATE_FORMAT);
    }

    private static void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    @FXML
    private void handleOpen() {
        actions.open(current);
    }

    @FXML
    private void handleReveal() {
        actions.revealInFinder(current);
    }

    @FXML
    private void handleOpenInNewTab() {
        actions.openInNewTab(current);
    }
}
