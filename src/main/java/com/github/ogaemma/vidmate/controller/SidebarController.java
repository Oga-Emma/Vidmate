package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileNames;
import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.model.SearchScope;
import com.github.ogaemma.vidmate.model.Volume;
import com.github.ogaemma.vidmate.service.SearchHistory;
import com.github.ogaemma.vidmate.service.ThemeService;
import com.github.ogaemma.vidmate.service.VolumeService;
import com.github.ogaemma.vidmate.view.Icons;
import com.github.ogaemma.vidmate.view.RecentSearchCell;
import com.github.ogaemma.vidmate.view.VolumeCell;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import org.kordamp.ikonli.feather.Feather;

import java.util.function.Consumer;

/** The left side: internal and external drives, recent searches, what deep search covers, and the theme switch. */
public class SidebarController {

    @FXML private Button themeButton;
    @FXML private ListView<Volume> internalDriveList;
    @FXML private ListView<Volume> externalDriveList;
    @FXML private Button clearSearchesButton;
    @FXML private ListView<SearchRequest> recentSearchList;
    @FXML private Label searchScopeLabel;

    private final VolumeService volumeService;
    private final ThemeService themeService;
    private final SearchHistory searchHistory;
    private Consumer<Volume> onOpenVolume = volume -> {
    };
    private Consumer<SearchRequest> onSearchAgain = search -> {
    };

    SidebarController(VolumeService volumeService, ThemeService themeService, SearchHistory searchHistory) {
        this.volumeService = volumeService;
        this.themeService = themeService;
        this.searchHistory = searchHistory;
    }

    void setOnOpenVolume(Consumer<Volume> onOpenVolume) {
        this.onOpenVolume = onOpenVolume;
    }

    void setOnSearchAgain(Consumer<SearchRequest> onSearchAgain) {
        this.onSearchAgain = onSearchAgain;
    }

    @FXML
    private void initialize() {
        initThemeButton();
        initDriveLists();
        initRecentSearches();
    }

    /** Keeps the line at the bottom saying what deep search would cover. */
    void showSearchScope(ObservableValue<SearchScope> scope) {
        searchScopeLabel.textProperty().bind(Bindings.createStringBinding(() -> scope.getValue().isEmpty()
                ? "Check or open a volume to search."
                : "Deep search covers " + FileNames.describe(scope.getValue().rootsFor(true)) + ".", scope));
    }

    /** Shows the theme a click switches to: a sun while dark, a moon while light. */
    private void initThemeButton() {
        var light = themeService.lightProperty();
        var icon = Icons.of(Feather.SUN, 16);
        icon.iconCodeProperty().bind(Bindings.createObjectBinding(
                () -> light.get() ? Feather.MOON : Feather.SUN, light));

        var label = Bindings.when(light).then("Switch to dark mode").otherwise("Switch to light mode");
        var tooltip = new Tooltip();
        tooltip.textProperty().bind(label);

        themeButton.setGraphic(icon);
        themeButton.setTooltip(tooltip);
        themeButton.accessibleTextProperty().bind(label);
    }

    private void initDriveLists() {
        var volumes = volumeService.volumes();
        internalDriveList.setItems(volumes.filtered(volume -> !volume.isExternal()));
        externalDriveList.setItems(volumes.filtered(Volume::isExternal));
        internalDriveList.setCellFactory(list -> new VolumeCell(volume -> open(volume, externalDriveList)));
        externalDriveList.setCellFactory(list -> new VolumeCell(volume -> open(volume, internalDriveList)));

        // The internal list is exactly as tall as its rows; the external one takes the rest.
        internalDriveList.prefHeightProperty().bind(
                Bindings.max(1, Bindings.size(internalDriveList.getItems()))
                        .multiply(internalDriveList.fixedCellSizeProperty()));
    }

    private void initRecentSearches() {
        // A list of its own, so that closing the tab lets go of the shared one.
        recentSearchList.setItems(searchHistory.searches().filtered(search -> true));
        recentSearchList.setCellFactory(list -> new RecentSearchCell(search -> onSearchAgain.accept(search)));

        clearSearchesButton.visibleProperty().bind(Bindings.isNotEmpty(recentSearchList.getItems()));

        // As tall as its rows, and never taller; it scrolls when the window is too small for that.
        recentSearchList.setMaxHeight(Region.USE_PREF_SIZE);
        recentSearchList.prefHeightProperty().bind(
                Bindings.max(1, Bindings.size(recentSearchList.getItems()))
                        .multiply(recentSearchList.fixedCellSizeProperty()));
    }

    /** The two lists act as one, so only the opened volume stays selected. */
    private void open(Volume volume, ListView<Volume> otherList) {
        otherList.getSelectionModel().clearSelection();
        onOpenVolume.accept(volume);
    }

    @FXML
    private void handleToggleTheme() {
        themeService.toggle();
    }

    @FXML
    private void handleClearSearches() {
        searchHistory.clear();
    }

    @FXML
    private void handleRefresh() {
        volumeService.refresh();
    }
}
