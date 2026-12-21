package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.DirectoryListing;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.FileNames;
import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.service.DesktopService;
import com.github.ogaemma.vidmate.service.FileSearchService;
import com.github.ogaemma.vidmate.service.VolumeService;
import com.github.ogaemma.vidmate.view.BreadcrumbBar;
import com.github.ogaemma.vidmate.view.FileActions;
import com.github.ogaemma.vidmate.view.FileNameCell;
import com.github.ogaemma.vidmate.view.FileTableRow;
import com.github.ogaemma.vidmate.view.FileTypeCell;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.Duration;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;

/** The content of one tab: browses folders and shows search results. */
public class ExplorerController implements FileActions {

    private static final Duration RESULT_BATCH_INTERVAL = Duration.millis(150);

    @FXML private SidebarController sidebarController;
    @FXML private DetailsController detailsController;

    @FXML private BreadcrumbBar breadcrumbBar;
    @FXML private Label folderTitleLabel;
    @FXML private Label folderSubtitleLabel;

    @FXML private TextField searchTextField;
    @FXML private CheckBox deepSearchCheck;
    @FXML private CheckBox videosOnlyCheck;
    @FXML private CheckBox newTabCheck;

    @FXML private TableView<FileItem> tableView;
    @FXML private TableColumn<FileItem, String> nameColumn;
    @FXML private TableColumn<FileItem, String> typeColumn;
    @FXML private TableColumn<FileItem, String> dateColumn;

    @FXML private Label statusLabel;
    @FXML private ProgressIndicator searchProgress;
    @FXML private Label searchStatusLabel;

    private final VolumeService volumeService;
    private final FileSearchService searchService;
    private final DesktopService desktopService;
    private final Executor executor;
    private TabNavigator tabNavigator;

    private final ObservableList<FileItem> items = FXCollections.observableArrayList();

    /** The folder(s) this tab is showing; what gets deep searched is set by the volume checkboxes. */
    private List<File> currentFolders = List.of();

    /** The search or folder listing filling the table; starting another one cancels it. */
    private Task<?> currentTask;

    ExplorerController(VolumeService volumeService, FileSearchService searchService,
                       DesktopService desktopService, Executor executor) {
        this.volumeService = volumeService;
        this.searchService = searchService;
        this.desktopService = desktopService;
        this.executor = executor;
    }

    void setTabNavigator(TabNavigator tabNavigator) {
        this.tabNavigator = tabNavigator;
    }

    /** Stops background work once this tab is closed. */
    void dispose() {
        cancelCurrentTask();
    }

    @FXML
    private void initialize() {
        sidebarController.setOnOpenVolume(volume -> openFolders(List.of(volume.getBrowseRoot())));
        detailsController.setOnOpen(this::open);
        breadcrumbBar.setOnNavigate(folder -> openFolders(List.of(folder)));
        initTable();
        showFolderHeader();

        statusLabel.textProperty().bind(Bindings.createStringBinding(
                () -> items.size() == 1 ? "1 item" : items.size() + " items", items));
    }

    private void initTable() {
        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        typeColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().typeLabel()));
        dateColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().modifiedLabel()));
        nameColumn.setCellFactory(column -> new FileNameCell());
        typeColumn.setCellFactory(column -> new FileTypeCell());

        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tableView.setRowFactory(table -> new FileTableRow(this));
        tableView.setItems(items);
        tableView.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (selected != null) detailsController.show(selected);
        });
    }

    // ---------------------------------------------------------------- browsing

    void openFolders(List<File> folders) {
        if (folders.isEmpty()) return;

        currentFolders = List.copyOf(folders);
        searchTextField.clear();
        listCurrentFolders("", false);
        showFolderHeader();
    }

    @FXML
    private void handleNavigateUp() {
        if (!currentFolders.isEmpty()) openParentOf(currentFolders.getFirst());
    }

    private void openParentOf(File file) {
        var parent = file.getParentFile();
        if (parent != null) openFolders(List.of(parent));
    }

    @Override
    public void open(FileItem item) {
        if (!item.directory()) {
            executor.execute(() -> desktopService.open(item.file()));
        } else if (item.fromSearch()) {
            openInNewTab(item); // keep the search results at hand
        } else {
            openFolders(List.of(item.file()));
        }
    }

    @Override
    public void openInNewTab(FileItem item) {
        tabNavigator.openInNewTab(item.file());
    }

    @Override
    public void revealInFinder(FileItem item) {
        desktopService.revealInFinder(item.file());
    }

    @Override
    public void openEnclosingFolder(FileItem item) {
        openParentOf(item.file());
    }

    // --------------------------------------------------------------- searching

    /** Searches the way the checkboxes next to the search box say. */
    @FXML
    private void handleSearch() {
        var query = searchTextField.getText();
        if (query.isBlank()) {
            handleClearSearch();
            return;
        }

        var deep = deepSearchCheck.isSelected();
        var roots = deep ? volumeService.searchRoots() : currentFolders;
        if (roots.isEmpty()) {
            cancelCurrentTask();
            searchStatusLabel.setText(deep
                    ? "Check at least one volume to search."
                    : "Open a volume first, or turn on Deep search.");
            return;
        }

        var request = new SearchRequest(query, roots, deep, videosOnlyCheck.isSelected());
        if (newTabCheck.isSelected()) {
            tabNavigator.searchInNewTab(request);
        } else {
            search(request);
        }
    }

    /** Leaves the search, back to the open folder if there is one. */
    @FXML
    private void handleClearSearch() {
        cancelCurrentTask();
        searchTextField.clear();
        openFolders(currentFolders);
    }

    void search(SearchRequest request) {
        searchTextField.setText(request.query());
        deepSearchCheck.setSelected(request.deep());
        videosOnlyCheck.setSelected(request.videosOnly());

        if (request.deep()) {
            searchDeep(request);
        } else {
            currentFolders = request.roots();
            listCurrentFolders(request.query(), request.videosOnly());
        }
        showSearchHeader(request);
    }

    private void searchDeep(SearchRequest request) {
        // Hits are handed to the table in batches: one UI update per hit freezes the app on broad searches.
        var pending = new ConcurrentLinkedQueue<FileItem>();
        var batchTimer = new Timeline(new KeyFrame(RESULT_BATCH_INTERVAL, event -> showPending(pending)));
        batchTimer.setCycleCount(Animation.INDEFINITE);

        var task = new Task<Void>() {
            @Override
            protected Void call() {
                searchService.searchDeep(request, pending::add, this::isCancelled);
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            batchTimer.stop();
            showPending(pending);
            showStatus(false, "Search complete");
        });
        task.setOnCancelled(event -> {
            batchTimer.stop();
            showStatus(false, "");
        });
        task.setOnFailed(event -> {
            batchTimer.stop();
            showPending(pending);
            showStatus(false, "Search stopped: " + task.getException().getMessage());
        });

        start(task, "Searching…");
        batchTimer.play();
    }

    private void showPending(Queue<FileItem> pending) {
        var batch = new ArrayList<FileItem>();
        for (var hit = pending.poll(); hit != null; hit = pending.poll()) batch.add(hit);
        if (batch.isEmpty()) return;

        items.addAll(batch);
        // Follow the newest results, unless the user is already busy with one of them.
        if (tableView.getSelectionModel().isEmpty()) {
            tableView.scrollTo(items.size() - 1);
        }
    }

    // -------------------------------------------------------- background tasks

    /** Runs in the background, as a sleeping or network drive can take seconds to answer. */
    private void listCurrentFolders(String query, boolean videosOnly) {
        var folders = currentFolders;
        var task = new Task<DirectoryListing>() {
            @Override
            protected DirectoryListing call() {
                return searchService.listMatching(folders, query, videosOnly, this::isCancelled);
            }
        };
        task.setOnSucceeded(event -> {
            var listing = task.getValue();
            items.setAll(listing.items());
            showStatus(false, listing.unreadable().isEmpty() ? ""
                    : "Can’t read " + FileNames.describe(listing.unreadable())
                    + ". It may be disconnected or need permission.");
        });
        task.setOnCancelled(event -> showStatus(false, ""));
        task.setOnFailed(event -> showStatus(false, "Couldn’t open: " + task.getException().getMessage()));

        start(task, "Loading…");
    }

    /** Empties the table and starts filling it with the task's results. */
    private void start(Task<?> task, String status) {
        cancelCurrentTask();
        items.clear();
        detailsController.clearContents();

        currentTask = task;
        showStatus(true, status);
        executor.execute(task);
    }

    private void cancelCurrentTask() {
        if (currentTask != null) currentTask.cancel(); // no effect once finished
    }

    // ------------------------------------------------------- header and status

    private void showFolderHeader() {
        if (currentFolders.size() == 1) {
            var folder = currentFolders.getFirst();
            folderTitleLabel.setText(FileNames.of(folder));
            folderSubtitleLabel.setText(folder.getAbsolutePath());
        } else {
            folderTitleLabel.setText("All volumes");
            folderSubtitleLabel.setText("Click a volume to browse it, or use Deep search on the checked ones.");
        }
        showBreadcrumb(false);
    }

    private void showSearchHeader(SearchRequest request) {
        folderTitleLabel.setText("Results for “" + request.query() + "”");
        folderSubtitleLabel.setText((request.deep() ? "Deep search in " : "Top level of ")
                + FileNames.describe(request.roots()) + (request.videosOnly() ? ", videos only" : ""));
        showBreadcrumb(true);
    }

    private void showBreadcrumb(boolean searching) {
        if (currentFolders.size() == 1) {
            breadcrumbBar.showFolder(currentFolders.getFirst(), searching);
        } else {
            breadcrumbBar.showText("All volumes");
        }
    }

    private void showStatus(boolean busy, String message) {
        searchProgress.setVisible(busy);
        searchProgress.setManaged(busy);
        searchStatusLabel.setText(message);
    }
}
