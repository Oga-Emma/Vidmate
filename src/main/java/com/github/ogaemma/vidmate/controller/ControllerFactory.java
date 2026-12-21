package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.service.DesktopService;
import com.github.ogaemma.vidmate.service.FavouriteSearches;
import com.github.ogaemma.vidmate.service.FileSearchService;
import com.github.ogaemma.vidmate.service.PreviewService;
import com.github.ogaemma.vidmate.service.SearchHistory;
import com.github.ogaemma.vidmate.service.ThemeService;
import com.github.ogaemma.vidmate.service.VolumeService;
import javafx.util.Callback;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Creates the controllers the FXML files ask for and hands them the services, which all tabs share. */
public class ControllerFactory implements Callback<Class<?>, Object> {

    private final VolumeService volumeService;
    private final ThemeService themeService;
    private final FileSearchService searchService;
    private final SearchHistory searchHistory;
    private final FavouriteSearches favouriteSearches;
    private final PreviewService previewService;
    private final DesktopService desktopService;

    // Daemon threads: a running search must not keep the app alive.
    private final ExecutorService executor =
            Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory());

    public ControllerFactory() {
        this(new VolumeService(), new ThemeService(), new FileSearchService(), new SearchHistory(),
                new FavouriteSearches(), new PreviewService(), new DesktopService());
    }

    public ControllerFactory(VolumeService volumeService, ThemeService themeService, FileSearchService searchService,
                             SearchHistory searchHistory, FavouriteSearches favouriteSearches,
                             PreviewService previewService, DesktopService desktopService) {
        this.volumeService = volumeService;
        this.themeService = themeService;
        this.searchService = searchService;
        this.searchHistory = searchHistory;
        this.favouriteSearches = favouriteSearches;
        this.previewService = previewService;
        this.desktopService = desktopService;
        volumeService.refresh();
    }

    @Override
    public Object call(Class<?> type) {
        if (type == MainController.class) return new MainController(this, themeService);
        if (type == SidebarController.class) return new SidebarController(volumeService, themeService, searchHistory);
        if (type == ExplorerController.class) {
            return new ExplorerController(
                    volumeService, searchService, searchHistory, favouriteSearches, desktopService, executor);
        }
        if (type == DetailsController.class) {
            return new DetailsController(searchService, previewService, executor);
        }
        throw new IllegalArgumentException("No such controller: " + type);
    }
}
