package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.service.ThemeService;
import com.github.ogaemma.vidmate.view.ViewLoader;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** The window: a row of tabs, each with its own explorer, and a "+" tab that adds another one. */
public class MainController implements TabNavigator {

    @FXML private BorderPane rootPane;
    @FXML private TabPane mainTabView;

    private final ControllerFactory controllerFactory;
    private final ThemeService themeService;

    MainController(ControllerFactory controllerFactory, ThemeService themeService) {
        this.controllerFactory = controllerFactory;
        this.themeService = themeService;
    }

    @FXML
    private void initialize() {
        themeService.applyTo(rootPane);

        var addTabButton = new Tab("+");
        addTabButton.setClosable(false);
        addTabButton.getStyleClass().add("add-tab");
        mainTabView.getTabs().add(addTabButton);

        addTab(nextTabName(), false);

        addTabButton.setOnSelectionChanged(event -> {
            if (addTabButton.isSelected()) addTab(nextTabName(), true);
        });
    }

    @Override
    public void openInNewTab(FileItem item) {
        var folder = item.directory() ? item.file() : item.file().getParentFile();
        addTab(item.name(), true).openFolders(List.of(folder));
    }

    @Override
    public void searchInNewTab(SearchRequest request) {
        addTab(nextTabName(), true).search(request);
    }

    private String nextTabName() {
        return "New Tab " + mainTabView.getTabs().size();
    }

    private ExplorerController addTab(String name, boolean closable) {
        var loader = ViewLoader.forView("explorer-view.fxml", controllerFactory);
        var tab = new Tab();
        try {
            tab.setContent(loader.load());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the explorer view", e);
        }

        ExplorerController explorer = loader.getController();
        explorer.setTabNavigator(this);
        // Named after the search while showing its results.
        var query = explorer.shownQueryProperty();
        tab.textProperty().bind(Bindings.when(query.isEmpty())
                .then(name.isBlank() ? nextTabName() : name).otherwise(query));
        tab.setClosable(closable);
        tab.setOnClosed(event -> explorer.dispose());

        mainTabView.getTabs().add(mainTabView.getTabs().size() - 1, tab); // before the "+"
        mainTabView.getSelectionModel().select(tab);
        return explorer;
    }
}
