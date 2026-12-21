package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.DirectoryListing;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.FileNames;
import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.model.SearchScope;
import com.github.ogaemma.vidmate.service.DesktopService;
import com.github.ogaemma.vidmate.service.FavouriteSearches;
import com.github.ogaemma.vidmate.service.FileSearchService;
import com.github.ogaemma.vidmate.service.SearchHistory;
import com.github.ogaemma.vidmate.service.SearchListener;
import com.github.ogaemma.vidmate.service.VolumeService;
import com.github.ogaemma.vidmate.view.BreadcrumbBar;
import com.github.ogaemma.vidmate.view.FavouritesMenu;
import com.github.ogaemma.vidmate.view.FileActions;
import com.github.ogaemma.vidmate.view.FileNameCell;
import com.github.ogaemma.vidmate.view.FileTableRow;
import com.github.ogaemma.vidmate.view.FileTypeCell;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.ObjectBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.Duration;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;

/** The content of one tab: browses folders and shows search results. */
public class ExplorerController implements FileActions {

    // Hits reach the table in small, regular batches. One UI update per hit, or everything in one go,
    // would freeze the window on broad searches.
    private static final Duration BATCH_INTERVAL = Duration.millis(100);
    private static final int BATCH_SIZE = 2_000;

    /** Work that finishes sooner than this shows no progress bar, so that it doesn't flicker. */
    private static final Duration PROGRESS_BAR_DELAY = Duration.millis(250);

    @FXML private SidebarController sidebarController;
    @FXML private DetailsController detailsController;

    @FXML private ProgressBar progressBar;
    @FXML private BreadcrumbBar breadcrumbBar;
    @FXML private Label folderTitleLabel;
    @FXML private Label folderSubtitleLabel;

    @FXML private TextField searchTextField;
    @FXML private FavouritesMenu favouritesMenu;
    @FXML private CheckBox deepSearchCheck;
    @FXML private CheckBox videosOnlyCheck;
    @FXML private CheckBox newTabCheck;
    @FXML private Button searchButton;

    @FXML private TableView<FileItem> tableView;
    @FXML private TableColumn<FileItem, String> nameColumn;
    @FXML private TableColumn<FileItem, String> typeColumn;
    @FXML private TableColumn<FileItem, String> dateColumn;

    @FXML private Label statusLabel;
    @FXML private Label searchStatusLabel;

    private final FileSearchService searchService;
    private final SearchHistory searchHistory;
    private final FavouriteSearches favouriteSearches;
    private final DesktopService desktopService;
    private final Executor executor;
    private TabNavigator tabNavigator;

    private final ObservableList<FileItem> items = FXCollections.observableArrayList();

    /** The folder(s) this tab is showing. */
    private final ObjectProperty<List<File>> currentFolders = new SimpleObjectProperty<>(List.of());

    private final ObjectBinding<SearchScope> searchScope;

    /** The search whose results are on screen, or null while browsing. */
    private final ObjectProperty<SearchRequest> shownSearch = new SimpleObjectProperty<>();

    /** The search or folder listing filling the table; starting another one cancels it. */
    private Task<?> currentTask;

    /** Moves deep search hits into the table, and can outlast the search itself. */
    private Timeline batchTimer;

    private FolderExpander folderExpander;

    private final PauseTransition progressBarDelay = new PauseTransition(PROGRESS_BAR_DELAY);

    ExplorerController(VolumeService volumeService, FileSearchService searchService,
                       SearchHistory searchHistory, FavouriteSearches favouriteSearches,
                       DesktopService desktopService, Executor executor) {
        this.searchService = searchService;
        this.searchHistory = searchHistory;
        this.favouriteSearches = favouriteSearches;
        this.desktopService = desktopService;
        this.executor = executor;
        this.searchScope = Bindings.createObjectBinding(
                () -> new SearchScope(volumeService.searchRoots(), currentFolders.get()),
                volumeService.volumes(), currentFolders);
    }

    void setTabNavigator(TabNavigator tabNavigator) {
        this.tabNavigator = tabNavigator;
    }

    ReadOnlyObjectProperty<SearchRequest> shownSearchProperty() {
        return shownSearch;
    }

    /** Stops background work once this tab is closed. */
    void dispose() {
        cancelCurrentTask();
        folderExpander.clear();
        detailsController.cancelLoading();
    }

    @FXML
    private void initialize() {
        sidebarController.setOnOpenVolume(volume -> openFolders(List.of(volume.getBrowseRoot())));
        sidebarController.setOnSearchAgain(this::searchHereOrInNewTab);
        detailsController.setActions(this);
        breadcrumbBar.setOnNavigate(folder -> openFolders(List.of(folder)));
        progressBarDelay.setOnFinished(event -> progressBar.setVisible(true));
        initTable();
        initSearchControls();
        showFolderHeader();

        statusLabel.textProperty().bind(Bindings.createStringBinding(
                () -> folderExpander.topLevelCount() == 1 ? "1 item" : folderExpander.topLevelCount() + " items",
                items));
    }

    /** Without anything checked or open there is nothing to search. */
    private void initSearchControls() {
        sidebarController.showSearchScope(searchScope);
        var nothingToSearch = Bindings.createBooleanBinding(() -> searchScope.get().isEmpty(), searchScope);
        for (Control control : List.of(searchTextField, deepSearchCheck, videosOnlyCheck, newTabCheck, searchButton)) {
            control.disableProperty().bind(nothingToSearch);
        }
        favouritesMenu.show(favouriteSearches, Bindings.createObjectBinding(this::searchToSave,
                searchTextField.textProperty(), deepSearchCheck.selectedProperty(),
                videosOnlyCheck.selectedProperty(), searchScope, shownSearch), this::searchHereOrInNewTab);
    }

    private void initTable() {
        folderExpander = new FolderExpander(tableView, items, searchService, executor, this::showUnreadable);
        nameColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        typeColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().typeLabel()));
        dateColumn.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().modifiedLabel()));
        nameColumn.setCellFactory(column -> new FileNameCell(
                folderExpander::depthOf, folderExpander::isExpanded, folderExpander::toggle));
        typeColumn.setCellFactory(column -> new FileTypeCell());

        tableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tableView.setRowFactory(table -> new FileTableRow(this));

        // Sorted by name until the user clicks another column. This is not a SortedList because that gets
        // very slow on large lists: it renumbers every row for each item added.
        tableView.setItems(items);
        tableView.setSortPolicy(table -> {
            folderExpander.sort(currentOrder());
            return true;
        });
        tableView.getSortOrder().add(nameColumn);

        tableView.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (selected != null) detailsController.show(selected);
        });
    }

    /**
     * Files before folders, each in the order the column headers ask for, and by name where they leave it open.
     * Compares the files directly: the table's own comparator goes through the columns, which is too slow to
     * repeat for every batch of hits.
     */
    private Comparator<FileItem> currentOrder() {
        var order = tableView.getSortOrder().stream()
                .map(column -> {
                    var ascending = orderOf(column);
                    return column.getSortType() == TableColumn.SortType.DESCENDING ? ascending.reversed() : ascending;
                })
                .reduce(Comparator::thenComparing);
        return FileItem.FILES_FIRST
                .thenComparing(order.map(it -> it.thenComparing(FileItem.BY_NAME)).orElse(FileItem.BY_NAME));
    }

    private Comparator<FileItem> orderOf(TableColumn<FileItem, ?> column) {
        if (column == typeColumn) return Comparator.comparing(FileItem::typeLabel);
        if (column == dateColumn) return Comparator.comparing(FileItem::modified);
        return FileItem.BY_NAME;
    }

    // ---------------------------------------------------------------- browsing

    void openFolders(List<File> folders) {
        currentFolders.set(List.copyOf(folders));
        searchTextField.clear();
        listFolders(folders, "", false);
        showFolderHeader();
    }

    @FXML
    private void handleNavigateUp() {
        if (!currentFolders.get().isEmpty()) openParentOf(currentFolders.get().getFirst());
    }

    private void openParentOf(File file) {
        var parent = file.getParentFile();
        if (parent != null) openFolders(List.of(parent));
    }

    @Override
    public void open(FileItem item) {
        if (!item.directory()) {
            executor.execute(() -> desktopService.open(item.file()));
        } else if (folderExpander.rootOf(item).fromSearch()) {
            openInNewTab(item); // keep the search results at hand
        } else {
            openFolders(List.of(item.file()));
        }
    }

    @Override
    public void openInNewTab(FileItem item) {
        tabNavigator.openInNewTab(item);
    }

    @Override
    public void revealInFinder(FileItem item) {
        executor.execute(() -> desktopService.revealInFinder(item.file()));
    }

    @Override
    public void openEnclosingFolder(FileItem item) {
        openParentOf(item.file());
    }

    // --------------------------------------------------------------- searching

    /** Searches the way the checkboxes next to the search box say. */
    @FXML
    private void handleSearch() {
        if (searchTextField.getText().isBlank()) {
            handleClearSearch();
        } else {
            searchHereOrInNewTab(enteredSearch());
        }
    }

    private SearchRequest enteredSearch() {
        var deep = deepSearchCheck.isSelected();
        return new SearchRequest(
                searchTextField.getText(), searchScope.get().rootsFor(deep), deep, videosOnlyCheck.isSelected());
    }

    /** What saving a favourite would save, or null if there is no search. */
    private SearchRequest searchToSave() {
        if (searchTextField.getText().isBlank()) return null;
        var entered = enteredSearch();
        var shown = shownSearch.get();
        // A repeated search keeps its own places, whatever is checked now.
        if (shown != null && shown.equals(new SearchRequest(
                entered.query(), shown.roots(), entered.deep(), entered.videosOnly()))) return shown;
        return entered.roots().isEmpty() ? null : entered;
    }

    private void searchHereOrInNewTab(SearchRequest request) {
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
        openFolders(currentFolders.get());
    }

    void search(SearchRequest request) {
        searchHistory.add(request);
        searchTextField.setText(request.query());
        deepSearchCheck.setSelected(request.deep());
        videosOnlyCheck.setSelected(request.videosOnly());

        // In a new tab the searched folder counts as open, so that the search can be refined there.
        if (currentFolders.get().isEmpty() && request.roots().size() == 1) {
            currentFolders.set(request.roots());
        }

        if (request.deep()) {
            searchDeep(request);
        } else {
            listFolders(request.roots(), request.query(), request.videosOnly());
        }
        showSearchHeader(request);
    }

    private void searchDeep(SearchRequest request) {
        var pending = new ConcurrentLinkedQueue<FileItem>();
        var task = new Task<Integer>() {
            @Override
            protected Integer call() {
                return searchService.searchDeep(request, new SearchListener() {
                    @Override
                    public void onHit(FileItem item) {
                        pending.add(item);
                    }

                    @Override
                    public void onProgress(double fraction, File folder) {
                        updateProgress(fraction, 1);
                        updateMessage("Searching " + FileNames.of(folder) + "…");
                    }
                }, this::isCancelled);
            }
        };

        start(task, "Searching…");
        searchStatusLabel.textProperty().bind(task.messageProperty());

        batchTimer = new Timeline(new KeyFrame(BATCH_INTERVAL, event -> {
            showNextBatch(pending);
            if (!pending.isEmpty()) return;
            if (task.getState() == Worker.State.SUCCEEDED) finish(completed(task.getValue()));
            if (task.getState() == Worker.State.FAILED) finish("Search stopped: " + task.getException().getMessage());
        }));
        batchTimer.setCycleCount(Animation.INDEFINITE);
        batchTimer.play();
    }

    private static String completed(int unreadableFolders) {
        return switch (unreadableFolders) {
            case 0 -> "Search complete";
            case 1 -> "Search complete, except for 1 folder that couldn’t be read";
            default -> "Search complete, except for " + unreadableFolders + " folders that couldn’t be read";
        };
    }

    private void showNextBatch(Queue<FileItem> pending) {
        var batch = new ArrayList<FileItem>();
        while (batch.size() < BATCH_SIZE && !pending.isEmpty()) batch.add(pending.poll());
        // No scrolling along to the newest results: its cost grows with the size of the list.
        if (batch.isEmpty()) return;
        items.addAll(batch);
        tableView.sort();
    }

    // -------------------------------------------------------- background tasks

    /** Runs in the background, as a sleeping or network drive can take seconds to answer. */
    private void listFolders(List<File> folders, String query, boolean videosOnly) {
        var task = new Task<DirectoryListing>() {
            @Override
            protected DirectoryListing call() {
                return searchService.listMatching(folders, query, videosOnly, this::isCancelled);
            }
        };
        task.setOnSucceeded(event -> {
            var listing = task.getValue();
            items.setAll(listing.items());
            tableView.sort();
            finish(listing.unreadable().isEmpty() ? "" : cannotRead(FileNames.describe(listing.unreadable())));
        });
        task.setOnFailed(event -> finish("Couldn’t open: " + task.getException().getMessage()));

        start(task, "Loading…");
    }

    private void showUnreadable(FileItem folder) {
        // While searching the label is bound to the progress, which matters more.
        if (!searchStatusLabel.textProperty().isBound()) searchStatusLabel.setText(cannotRead(folder.name()));
    }

    private static String cannotRead(String name) {
        return "Can’t read " + name + ". It may be disconnected or need permission.";
    }

    /** Empties the table and starts filling it with the task's results. */
    private void start(Task<?> task, String status) {
        cancelCurrentTask();
        folderExpander.clear();
        items.clear();
        detailsController.clear();

        currentTask = task;
        searchStatusLabel.setText(status);
        progressBar.progressProperty().bind(task.progressProperty());
        progressBarDelay.playFromStart();
        executor.execute(task);
    }

    private void cancelCurrentTask() {
        if (currentTask != null) currentTask.cancel(); // no effect once finished
        finish("");
    }

    private void finish(String status) {
        if (batchTimer != null) batchTimer.stop();
        progressBarDelay.stop();
        progressBar.setVisible(false);
        progressBar.progressProperty().unbind();
        progressBar.setProgress(0); // an invisible indeterminate bar would keep animating
        searchStatusLabel.textProperty().unbind();
        searchStatusLabel.setText(status);
    }

    // ------------------------------------------------------- header

    private void showFolderHeader() {
        shownSearch.set(null);
        if (currentFolders.get().size() == 1) {
            var folder = currentFolders.get().getFirst();
            folderTitleLabel.setText(FileNames.of(folder));
            folderSubtitleLabel.setText(folder.getAbsolutePath());
        } else {
            folderTitleLabel.setText("All volumes");
            folderSubtitleLabel.setText("Click a volume to browse it, or use Deep search on the checked ones.");
        }
        showBreadcrumb(false);
    }

    private void showSearchHeader(SearchRequest request) {
        shownSearch.set(request);
        folderTitleLabel.setText("Results for “" + request.query() + "”");
        folderSubtitleLabel.setText(request.description());
        showBreadcrumb(true);
    }

    private void showBreadcrumb(boolean searching) {
        if (currentFolders.get().size() == 1) {
            breadcrumbBar.showFolder(currentFolders.get().getFirst(), searching);
        } else {
            breadcrumbBar.showText("All volumes");
        }
    }
}
