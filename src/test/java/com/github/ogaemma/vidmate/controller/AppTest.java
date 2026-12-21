package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileFacts;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.Volume;
import com.github.ogaemma.vidmate.service.DesktopService;
import com.github.ogaemma.vidmate.service.FavouriteSearches;
import com.github.ogaemma.vidmate.service.FileSearchService;
import com.github.ogaemma.vidmate.service.PreviewService;
import com.github.ogaemma.vidmate.service.SearchHistory;
import com.github.ogaemma.vidmate.service.ThemeService;
import com.github.ogaemma.vidmate.service.VolumeService;
import com.github.ogaemma.vidmate.testing.FxTest;
import com.github.ogaemma.vidmate.testing.InMemoryPreferences;
import com.github.ogaemma.vidmate.view.ViewLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Runs the whole interface on a temporary folder with three drives, without showing a window or opening files:
 * the external drives A (checked) and B (checked), and the internal drive Mac (not checked).
 */
abstract class AppTest extends FxTest {

    /** What a file would have been opened or shown with. */
    final List<String> opened = new CopyOnWriteArrayList<>();
    final ThemeService themeService = new ThemeService(new InMemoryPreferences());
    final SearchHistory searchHistory = new SearchHistory(new InMemoryPreferences());
    final FavouriteSearches favouriteSearches = new FavouriteSearches(new InMemoryPreferences());

    FileSearchService searchService = new FileSearchService();
    PreviewService previewService = new PreviewService() {
        @Override
        public FileFacts readFacts(FileItem item) {
            return FileFacts.UNKNOWN;
        }

        @Override
        public Optional<byte[]> createThumbnail(FileItem item, FileFacts facts) {
            return Optional.empty();
        }
    };

    @TempDir
    Path volumesFolder;

    VolumeService volumeService;
    Parent root;
    TabPane tabs;

    @BeforeEach
    void createDrives() throws IOException {
        create("A/clip 1.mkv", "A/clip 10.mkv", "A/clip 2.mkv", "A/clip.txt", "A/Series/clip 3.mkv", "B/clip 4.mkv",
                "Mac/Users/me/clip 5.mkv");
    }

    @AfterEach
    void closeTabs() {
        if (tabs == null) return;
        runOnFx(() -> tabs.getTabs().stream().map(Tab::getOnClosed).filter(it -> it != null)
                .forEach(it -> it.handle(null)));
    }

    /** Called by the tests, so that they can replace services first. */
    void start() {
        start(3);
    }

    void start(int expectedVolumes) {
        volumeService = new VolumeService(volumesFolder, command -> command.getLast().endsWith("Mac")
                ? Optional.of("<key>Internal</key><true/>") : Optional.of(""));
        var desktopService = new DesktopService() {
            @Override
            public void open(File file) {
                opened.add("open " + file.getName());
            }

            @Override
            public void revealInFinder(File file) {
                opened.add("reveal " + file.getName());
            }
        };
        root = onFx(() -> {
            var factory = new ControllerFactory(
                    volumeService, themeService, searchService, searchHistory, favouriteSearches,
                    previewService, desktopService);
            Parent view = ViewLoader.forView("main-view.fxml", factory).load();
            new Scene(view, 1300, 800);
            layOut(view); // tabs only react to being selected once they have a skin
            return view;
        });
        tabs = onFx(() -> (TabPane) root.lookup("#mainTabView"));
        waitUntil("the drives are listed", () -> volumeService.volumes().size() == expectedVolumes);
    }

    void create(String... paths) throws IOException {
        for (String path : paths) {
            var file = volumesFolder.resolve(path);
            Files.createDirectories(file.getParent());
            Files.createFile(file);
        }
    }

    // ------------------------------------------------- looking at the open tab

    @SuppressWarnings("unchecked")
    <T extends Node> T find(String selector) {
        layOut(root);
        return (T) tabs.getSelectionModel().getSelectedItem().getContent().lookup(selector);
    }

    String text(String selector) {
        return onFx(() -> this.<Label>find(selector).getText()); // also works when already on that thread
    }

    TableView<FileItem> table() {
        return find("#tableView");
    }

    List<String> shownFiles() {
        return onFx(() -> table().getItems().stream().map(FileItem::name).toList());
    }

    List<String> tabNames() {
        return onFx(() -> tabs.getTabs().stream().map(Tab::getText).toList());
    }

    void waitForFiles(String... names) {
        waitUntil("the table shows " + List.of(names), () -> shown(names));
    }

    private boolean shown(String... names) {
        return table().getItems().stream().map(FileItem::name).toList().equals(List.of(names));
    }

    // ------------------------------------------------------------ user actions

    Volume volume(String name) {
        return onFx(() -> volumeService.volumes().stream()
                .filter(it -> it.getName().equals(name)).findFirst().orElseThrow());
    }

    void check(String name, boolean checked) {
        var volume = volume(name);
        runOnFx(() -> volume.searchEnabledProperty().set(checked));
    }

    @SuppressWarnings("unchecked")
    ListCell<Volume> volumeCell(String name) {
        for (var list : List.of("#internalDriveList", "#externalDriveList")) {
            for (var node : this.<ListView<Volume>>find(list).lookupAll(".list-cell")) {
                var cell = (ListCell<Volume>) node;
                if (cell.getItem() != null && cell.getItem().getName().equals(name)) return cell;
            }
        }
        throw new AssertionError("No such volume: " + name);
    }

    void openVolume(String name) {
        runOnFx(() -> click(volumeCell(name)));
    }

    void openDriveA() {
        openVolume("A");
        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt", "Series");
    }

    void search(String query, boolean deep, boolean videosOnly, boolean newTab) {
        runOnFx(() -> {
            this.<CheckBox>find("#deepSearchCheck").setSelected(deep);
            this.<CheckBox>find("#videosOnlyCheck").setSelected(videosOnly);
            this.<CheckBox>find("#newTabCheck").setSelected(newTab);
            this.<TextField>find("#searchTextField").setText(query);
            this.<Button>find("#searchButton").fire();
        });
    }

    void press(String selector) {
        runOnFx(() -> this.<Button>find(selector).fire());
    }

    @SuppressWarnings("unchecked")
    TableRow<FileItem> row(String name) {
        return table().lookupAll(".table-row-cell").stream().map(it -> (TableRow<FileItem>) it)
                .filter(it -> it.getItem() != null && it.getItem().name().equals(name))
                .findFirst().orElseThrow(() -> new AssertionError("No row for " + name));
    }

    void select(String name) {
        runOnFx(() -> {
            var table = table();
            var item = table.getItems().stream().filter(it -> it.name().equals(name)).findFirst().orElseThrow();
            table.getSelectionModel().clearSelection();
            table.getSelectionModel().select(item);
        });
    }

    void chooseFromMenu(String row, String action) {
        runOnFx(() -> row(row).getContextMenu().getItems().stream()
                .filter(it -> it.getText().equals(action)).findFirst().orElseThrow().fire());
    }
}
