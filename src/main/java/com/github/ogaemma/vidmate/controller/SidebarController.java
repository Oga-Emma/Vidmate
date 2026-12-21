package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileNames;
import com.github.ogaemma.vidmate.model.SearchScope;
import com.github.ogaemma.vidmate.model.Volume;
import com.github.ogaemma.vidmate.service.ThemeService;
import com.github.ogaemma.vidmate.service.VolumeService;
import com.github.ogaemma.vidmate.view.Icons;
import com.github.ogaemma.vidmate.view.VolumeCell;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tooltip;
import org.kordamp.ikonli.feather.Feather;

import java.util.function.Consumer;

/** The left side: internal and external drives, what deep search covers, and the theme switch. */
public class SidebarController {

    @FXML private Button themeButton;
    @FXML private ListView<Volume> internalDriveList;
    @FXML private ListView<Volume> externalDriveList;
    @FXML private Label searchScopeLabel;

    private final VolumeService volumeService;
    private final ThemeService themeService;
    private Consumer<Volume> onOpenVolume = volume -> {
    };

    SidebarController(VolumeService volumeService, ThemeService themeService) {
        this.volumeService = volumeService;
        this.themeService = themeService;
    }

    void setOnOpenVolume(Consumer<Volume> onOpenVolume) {
        this.onOpenVolume = onOpenVolume;
    }

    @FXML
    private void initialize() {
        initThemeButton();
        initDriveLists();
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
    private void handleRefresh() {
        volumeService.refresh();
    }
}
