package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.SearchRequest;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.MouseButton;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecentSearchesTest extends AppTest {

    @Test
    void clickRepeatsASearchWithItsOwnOptionsAndPlaces() {
        start();
        openDriveA();
        search("clip 1", false, false, false);
        waitForFiles("clip 1.mkv", "clip 10.mkv");
        openVolume("B");
        search("clip 4", true, true, false);
        waitForFiles("clip 4.mkv");
        assertEquals(List.of("clip 4", "clip 1"), recentSearches());

        clickRecent("clip 1");

        waitForFiles("clip 1.mkv", "clip 10.mkv");
        assertEquals("Top level of A", text("#folderSubtitleLabel"));
        assertFalse(onFx(() -> this.<CheckBox>find("#deepSearchCheck").isSelected()));
        assertFalse(onFx(() -> this.<CheckBox>find("#videosOnlyCheck").isSelected()));
        assertEquals(List.of("clip 1", "clip 4"), recentSearches());
        assertEquals(List.of("clip 1", "+"), tabNames());
    }

    @Test
    void repeatedSearchOpensInANewTabWhenThatIsChecked() {
        start();
        search("clip 4", true, true, false);
        waitForFiles("clip 4.mkv");
        press(".search-box .button");
        runOnFx(() -> this.<CheckBox>find("#newTabCheck").setSelected(true));

        clickRecent("clip 4");

        assertEquals(List.of("New Tab 1", "clip 4", "+"), tabNames());
        waitForFiles("clip 4.mkv");
        assertEquals(List.of("clip 4"), recentSearches()); // the new tab shares the list
    }

    @Test
    void searchWorksAgainWithNothingChecked() {
        start();
        search("clip", true, true, false);
        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 3.mkv", "clip 4.mkv", "clip 10.mkv");
        press(".search-box .button");
        waitForFiles();
        check("A", false);
        check("B", false);

        clickRecent("clip");

        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 3.mkv", "clip 4.mkv", "clip 10.mkv");
    }

    @Test
    void fullListFitsInASmallWindow() {
        for (int i = 0; i < 10; i++) {
            searchHistory.add(new SearchRequest("film " + i, List.of(volumesFolder.toFile()), true, true));
        }
        start();

        for (int height : List.of(900, 600)) {
            runOnFx(() -> {
                root.resize(1300, height);
                var hint = find("#searchScopeLabel");
                assertTrue(hint.localToScene(hint.getBoundsInLocal()).getMaxY() <= height, "height " + height);
            });
        }
    }

    @Test
    void clearButtonEmptiesTheListButKeepsTheResults() {
        start();
        assertFalse(onFx(() -> find("#clearSearchesButton").isVisible()));
        search("clip 4", true, true, false);
        waitForFiles("clip 4.mkv");
        assertTrue(onFx(() -> find("#clearSearchesButton").isVisible()));

        press("#clearSearchesButton");

        assertEquals(List.of(), recentSearches());
        assertFalse(onFx(() -> find("#clearSearchesButton").isVisible()));
        assertEquals(List.of("clip 4.mkv"), shownFiles());
    }

    @Test
    void otherClicksDoNotSearch() {
        start();
        assertTrue(onFx(() -> recentList().getPlaceholder().isVisible()));
        search("clip 4", true, true, false);
        waitForFiles("clip 4.mkv");
        press(".search-box .button");
        waitForFiles();

        runOnFx(() -> {
            click(recentCell("clip 4"), MouseButton.SECONDARY, 1);
            doubleClick(recentCell("clip 4"));
        });

        assertEquals("All volumes", text("#folderTitleLabel"));
    }

    private void clickRecent(String query) {
        runOnFx(() -> click(recentCell(query)));
    }

    private ListView<SearchRequest> recentList() {
        return find("#recentSearchList");
    }

    private List<String> recentSearches() {
        return onFx(() -> recentList().getItems().stream().map(SearchRequest::query).toList());
    }

    private Node recentCell(String query) {
        return recentList().lookupAll(".list-cell").stream()
                .filter(it -> ((ListCell<?>) it).getItem() instanceof SearchRequest search
                        && search.query().equals(query))
                .findFirst().orElseThrow(() -> new AssertionError("Not listed: " + query));
    }
}
