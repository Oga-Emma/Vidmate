package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.view.FavouritesMenu;
import javafx.css.PseudoClass;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FavouritesTest extends AppTest {

    @Test
    void searchCanBeSavedWithoutRunningIt() {
        start();
        assertEquals("Type a search to save it here", saveItem().getText());
        assertTrue(saveItem().isDisable());
        type("clip 4");
        assertEquals("Save “clip 4” as a favourite", saveItem().getText());
        assertFalse(starIsLit());

        save();

        assertEquals(List.of("clip 4"), favourites());
        assertEquals("This search is saved", saveItem().getText());
        assertTrue(saveItem().isDisable());
        assertTrue(starIsLit());
        assertEquals("All volumes", text("#folderTitleLabel"));
        type("a much longer name than fits in the menu");
        assertEquals("Save “a much longer name than fits…” as a favourite", saveItem().getText());
        assertFalse(starIsLit());
    }

    @Test
    void favouriteRepeatsTheSearchWithItsOwnOptionsAndPlaces() {
        start();
        openDriveA();
        search("clip 1", false, false, false);
        waitForFiles("clip 1.mkv", "clip 10.mkv");
        save();
        openVolume("B");
        waitForFiles("clip 4.mkv");

        runOnFx(() -> favouriteItem("clip 1").fire());

        waitForFiles("clip 1.mkv", "clip 10.mkv");
        assertEquals("Top level of A", text("#folderSubtitleLabel"));
        assertFalse(onFx(() -> this.<CheckBox>find("#deepSearchCheck").isSelected()));
        assertTrue(starIsLit(), "recognized although B is open");
    }

    @Test
    void repeatedSearchIsSavedWithItsOwnPlaces() {
        start();
        search("clip 4", true, true, false);
        waitForFiles("clip 4.mkv");
        check("A", false);

        save();

        assertEquals(2, favouriteSearches.searches().getFirst().roots().size());
    }

    @Test
    void recentSearchesDoNotAffectFavourites() {
        start();
        type("clip 4");
        save();

        runOnFx(() -> {
            for (int i = 0; i < 12; i++) {
                searchHistory.add(new SearchRequest("film " + i, List.of(volumesFolder.toFile()), true, true));
            }
        });
        press("#clearSearchesButton");

        assertEquals(List.of("clip 4"), favourites());
    }

    @Test
    void deletingAFavouriteDoesNotSearch() {
        start();
        type("one");
        save();
        type("two");
        save();

        runOnFx(() -> {
            var delete = (Button) row(favouriteItem("one")).lookup(".button");
            click(delete);
            delete.fire();
        });

        assertEquals(List.of("two"), favourites());
        assertEquals("All volumes", text("#folderTitleLabel"));
        assertEquals(List.of(), searchHistory.searches());
    }

    @Test
    void favouritesAreSharedByAllTabsAndWorkWithNothingChecked() {
        start();
        type("clip 3");
        save();
        check("A", false);
        check("B", false);
        assertEquals("Type a search to save it here", saveItem().getText());
        runOnFx(() -> tabs.getSelectionModel().selectLast());

        runOnFx(() -> favouriteItem("clip 3").fire());

        waitForFiles("clip 3.mkv");
        assertEquals(List.of("New Tab 1", "clip 3", "+"), tabNames());
    }

    private void type(String query) {
        runOnFx(() -> this.<TextField>find("#searchTextField").setText(query));
    }

    private void save() {
        runOnFx(() -> saveItem().fire());
    }

    private MenuItem saveItem() {
        return onFx(() -> menu().getItems().getFirst());
    }

    private boolean starIsLit() {
        return onFx(() -> menu().getPseudoClassStates().contains(PseudoClass.getPseudoClass("saved")));
    }

    private FavouritesMenu menu() {
        return find("#favouritesMenu");
    }

    private List<String> favourites() {
        return onFx(() -> menu().getItems().stream()
                .filter(it -> it.getClass() == CustomMenuItem.class).map(FavouritesTest::query).toList());
    }

    private MenuItem favouriteItem(String query) {
        return menu().getItems().stream()
                .filter(it -> it.getClass() == CustomMenuItem.class && query(it).equals(query))
                .findFirst().orElseThrow(() -> new AssertionError("Not a favourite: " + query));
    }

    private static Parent row(MenuItem item) {
        return (Parent) ((CustomMenuItem) item).getContent();
    }

    private static String query(MenuItem item) {
        return ((Label) row(item).getChildrenUnmodifiable().getFirst()).getText();
    }
}
