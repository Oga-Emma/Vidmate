package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.DirectoryListing;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.service.FileSearchService;
import com.github.ogaemma.vidmate.service.SearchListener;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.geometry.Orientation;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Browsing and searching in a tab. */
class ExplorerTest extends AppTest {

    // ---------------------------------------------------------------- browsing

    @Test
    void openingAVolumeListsFilesBeforeFoldersInNaturalOrder() {
        start();

        openDriveA();

        assertEquals("A", text("#folderTitleLabel"));
        assertEquals("5 items", text("#statusLabel"));
    }

    @Test
    void doubleClickOpensAFolderInPlaceAndAFileInItsApp() {
        start();
        openDriveA();

        runOnFx(() -> doubleClick(row("clip 1.mkv")));
        waitUntil("the file is opened", () -> opened.equals(List.of("open clip 1.mkv")));

        runOnFx(() -> click(row("Series"))); // a single click only selects
        runOnFx(() -> doubleClick(row("Series")));
        waitForFiles("clip 3.mkv");
        assertEquals("1 item", text("#statusLabel"));
    }

    @Test
    void doubleClickBelowTheLastRowDoesNothing() {
        start();
        openVolume("B");
        waitForFiles("clip 4.mkv");

        runOnFx(() -> table().lookupAll(".table-row-cell").stream()
                .filter(it -> ((TableRow<?>) it).isEmpty()).findFirst().ifPresent(it -> doubleClick(it)));

        assertEquals("B", text("#folderTitleLabel"));
        assertEquals(List.of(), opened);
    }

    @Test
    void upButtonAndBreadcrumbLeadToFoldersAbove() {
        start();
        press(".topbar .button"); // nothing is open yet
        assertEquals("All volumes", text("#folderTitleLabel"));

        openDriveA();
        runOnFx(() -> doubleClick(row("Series")));
        waitForFiles("clip 3.mkv");
        press(".topbar .button");
        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt", "Series");

        runOnFx(() -> {
            Node bar = find("#breadcrumbBar");
            var crumbs = List.copyOf(bar.lookupAll(".crumb"));
            click(crumbs.get(crumbs.size() - 2));
        });
        waitForFiles("A", "B", "Mac");
        runOnFx(() -> click(this.<Node>find("#breadcrumbBar").lookup(".crumb")));
        waitUntil("the root is shown", () -> text("#folderTitleLabel").equals("/"));
        press(".topbar .button"); // nothing above it
        assertEquals("/", text("#folderTitleLabel"));
    }

    @Test
    void unreadableFolderIsReported() throws IOException {
        create("C/x");
        start(4);
        assertTrue(volumesFolder.resolve("C/x").toFile().delete());
        assertTrue(volumesFolder.resolve("C").toFile().delete());

        openVolume("C");

        waitUntil("the problem is shown", () -> text("#searchStatusLabel").startsWith("Can’t read C."));
    }

    @Test
    void nameIsCentredNextToTheIcon() {
        start();
        openDriveA();

        for (var name : List.of("clip 1.mkv", "Series")) {
            double offCentre = onFx(() -> {
                var row = row(name);
                var icon = row.lookup(".file-icon");
                var first = row.lookup(".file-name");
                var last = row.lookup(".file-meta");
                double textCentre = (first.localToScene(first.getBoundsInLocal()).getMinY()
                        + last.localToScene(last.getBoundsInLocal()).getMaxY()) / 2;
                return textCentre - icon.localToScene(icon.getBoundsInLocal()).getCenterY();
            });
            assertTrue(Math.abs(offCentre) < 1.5, name + " is off centre by " + offCentre);
        }
    }

    @Test
    void columnHeadersSortWithinFilesAndFolders() {
        assertTrue(volumesFolder.resolve("A/clip 2.mkv").toFile().setLastModified(1_000_000));
        start();
        openDriveA();

        sortBy(1, TableColumn.SortType.DESCENDING);
        assertEquals(List.of("clip.txt", "clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "Series"), shownFiles());

        sortBy(0, TableColumn.SortType.DESCENDING);
        assertEquals(List.of("clip.txt", "clip 10.mkv", "clip 2.mkv", "clip 1.mkv", "Series"), shownFiles());

        sortBy(2, TableColumn.SortType.ASCENDING);
        assertEquals("clip 2.mkv", shownFiles().getFirst());

        runOnFx(() -> {
            table().getSortOrder().clear();
            table().sort();
        });
        assertEquals("clip 1.mkv", shownFiles().getFirst());
    }

    private void sortBy(int column, TableColumn.SortType type) {
        runOnFx(() -> {
            var tableColumn = table().getColumns().get(column);
            tableColumn.setSortType(type);
            table().getSortOrder().setAll(List.of(tableColumn));
            table().sort();
        });
    }

    @Test
    void menuOffersTheFileActions() {
        start();
        openDriveA();

        chooseFromMenu("clip 1.mkv", "Launch");
        waitUntil("it is opened", () -> opened.contains("open clip 1.mkv"));
        chooseFromMenu("clip 1.mkv", "Show in finder");
        waitUntil("it is shown", () -> opened.contains("reveal clip 1.mkv"));
        chooseFromMenu("clip 1.mkv", "Show in new tab");
        assertEquals(List.of("New Tab 1", "clip 1.mkv", "+"), tabNames());
        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt", "Series");
        chooseFromMenu("Series", "Show in new tab");
        waitForFiles("clip 3.mkv");
    }

    @Test
    void menuOfARowThatBecameEmptyDoesNothing() {
        start();
        openDriveA();

        runOnFx(() -> {
            var row = row("clip 1.mkv");
            var launch = row.getContextMenu().getItems().getFirst();
            table().getItems().clear();
            layOut(root);
            launch.fire();
        });

        assertEquals(List.of(), opened);
    }

    // --------------------------------------------------------------- searching

    @Test
    void deepSearchAndVideosOnlyAreOnByDefault() {
        start();

        assertTrue(onFx(() -> this.<CheckBox>find("#deepSearchCheck").isSelected()));
        assertTrue(onFx(() -> this.<CheckBox>find("#videosOnlyCheck").isSelected()));
        assertFalse(onFx(() -> this.<CheckBox>find("#newTabCheck").isSelected()));
    }

    @Test
    void deepSearchCoversTheCheckedVolumesAndNamesTheTab() {
        start();

        search(" clip ", true, true, false);

        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 3.mkv", "clip 4.mkv", "clip 10.mkv");
        waitUntil("it is complete", () -> text("#searchStatusLabel").equals("Search complete"));
        assertEquals("Deep search in 2 volumes, videos only", text("#folderSubtitleLabel"));
        assertEquals(List.of("clip", "+"), tabNames());
        assertFalse(onFx(() -> find("#progressBar").isVisible()));
    }

    @Test
    void normalSearchStaysInTheOpenFolder() {
        start();
        openDriveA();

        search("clip", false, false, false);

        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt");
        assertEquals("Top level of A", text("#folderSubtitleLabel"));
    }

    @Test
    void normalSearchWithNothingOpenCoversTheCheckedVolumes() {
        start();

        search("clip", false, true, false);

        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 4.mkv", "clip 10.mkv");
    }

    @Test
    void clearingASearchGoesBackToTheFolder() {
        start();
        openDriveA();
        search("clip 1", false, true, false);
        waitForFiles("clip 1.mkv", "clip 10.mkv");

        press(".search-box .button");
        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt", "Series");
        assertEquals(List.of("New Tab 1", "+"), tabNames());

        search("clip 1", false, true, false);
        waitForFiles("clip 1.mkv", "clip 10.mkv");
        search("  ", false, true, false);
        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt", "Series");
    }

    @Test
    void clearingASearchWithNoFolderOpenGoesBackToTheStart() {
        start();
        search("clip", true, true, false);
        waitForFiles("clip 1.mkv", "clip 2.mkv", "clip 3.mkv", "clip 4.mkv", "clip 10.mkv");

        press(".search-box .button");

        waitForFiles();
        assertEquals("All volumes", text("#folderTitleLabel"));
        assertEquals(List.of("New Tab 1", "+"), tabNames());
    }

    @Test
    void searchInANewTabCanBeRefinedThere() {
        start();
        check("A", false);
        check("B", false);
        openDriveA();

        search("clip 3", true, true, true);

        waitForFiles("clip 3.mkv");
        assertEquals(List.of("New Tab 1", "clip 3", "+"), tabNames());
        assertFalse(onFx(() -> find("#searchButton").isDisabled()));
    }

    @Test
    void searchHitsOpenInANewTabToKeepTheResults() {
        start();
        search("series", true, true, false);
        waitForFiles("Series");

        runOnFx(() -> doubleClick(row("Series")));

        assertEquals(List.of("series", "Series", "+"), tabNames());
        waitForFiles("clip 3.mkv");
    }

    @Test
    void enclosingFolderOfAHitCanBeOpened() {
        start();
        search("clip 3", true, true, false);
        waitForFiles("clip 3.mkv");

        chooseFromMenu("clip 3.mkv", "Open enclosing folder");

        waitUntil("the folder is open", () -> text("#folderTitleLabel").equals("Series"));
    }

    @Test
    void controlsAreDisabledWithoutAnythingToSearch() {
        start();
        check("A", false);
        check("B", false);

        assertTrue(onFx(() -> List.of("#searchTextField", "#deepSearchCheck", "#videosOnlyCheck", "#newTabCheck",
                "#searchButton").stream().allMatch(it -> find(it).isDisabled())));
        assertEquals("Check or open a volume to search.", text("#searchScopeLabel"));

        openDriveA();
        assertFalse(onFx(() -> find("#searchButton").isDisabled()));
        assertEquals("Deep search covers A.", text("#searchScopeLabel"));
    }

    @Test
    void enterSearches() {
        start();
        runOnFx(() -> {
            TextField field = find("#searchTextField");
            field.setText("clip 4");
            field.fireEvent(new ActionEvent());
        });
        waitForFiles("clip 4.mkv");
    }

    // ----------------------------------------------- slow and failing searches

    @Test
    void progressIsShownDuringALongSearchAndANewOneReplacesIt() {
        var release = new CountDownLatch(1);
        searchService = new FileSearchService() {
            @Override
            public int searchDeep(SearchRequest request, SearchListener listener, BooleanSupplier cancelled) {
                if (!request.query().equals("slow")) return super.searchDeep(request, listener, cancelled);
                listener.onProgress(0.5, new File("/Volumes/A/Series"));
                await(release);
                return 0;
            }
        };
        start();

        search("slow", true, true, false);

        waitUntil("the bar appears", () -> find("#progressBar").isVisible());
        waitUntil("it is halfway", () -> this.<ProgressBar>find("#progressBar").getProgress() == 0.5);
        waitUntil("the folder is named", () -> text("#searchStatusLabel").equals("Searching Series…"));

        search("clip 4", true, true, false);
        waitForFiles("clip 4.mkv");
        waitUntil("the bar is gone", () -> !find("#progressBar").isVisible());
        release.countDown();
    }

    @Test
    void unreadableFoldersAreCounted() {
        searchService = new FileSearchService() {
            @Override
            public int searchDeep(SearchRequest request, SearchListener listener, BooleanSupplier cancelled) {
                return Integer.parseInt(request.query());
            }
        };
        start();

        search("1", true, true, false);
        waitUntil("one is reported", () -> text("#searchStatusLabel")
                .equals("Search complete, except for 1 folder that couldn’t be read"));
        search("7", true, true, false);
        waitUntil("more are reported", () -> text("#searchStatusLabel")
                .equals("Search complete, except for 7 folders that couldn’t be read"));
    }

    @Test
    void failuresAreShown() {
        searchService = new FileSearchService() {
            @Override
            public int searchDeep(SearchRequest request, SearchListener listener, BooleanSupplier cancelled) {
                throw new IllegalStateException("broken disk");
            }

            @Override
            public DirectoryListing listMatching(List<File> directories, String query, boolean videosOnly,
                                                 BooleanSupplier cancelled) {
                throw new IllegalStateException("broken folder");
            }
        };
        start();

        search("clip", true, true, false);
        waitUntil("the search failure is shown",
                () -> text("#searchStatusLabel").equals("Search stopped: broken disk"));
        openVolume("A");
        waitUntil("the folder failure is shown",
                () -> text("#searchStatusLabel").equals("Couldn’t open: broken folder"));
    }

    @Test
    void longListHasAScrollbarThatIsEasyToGrab() throws IOException {
        for (int i = 0; i < 3_000; i++) create("B/many/film " + i + ".mkv");
        start();
        openVolume("B");
        waitUntil("the files are listed", () -> table().getItems().size() == 2);
        runOnFx(() -> doubleClick(row("many")));
        waitUntil("the folder is open", () -> table().getItems().size() == 3_000);

        var scrollBar = onFx(() -> {
            layOut(root);
            return table().lookupAll(".scroll-bar").stream().map(it -> (ScrollBar) it)
                    .filter(it -> it.getOrientation() == Orientation.VERTICAL).findFirst().orElseThrow();
        });

        assertTrue(onFx(scrollBar::isVisible));
        assertTrue(onFx(scrollBar::getWidth) >= 14);
        assertTrue(onFx(() -> scrollBar.lookup(".thumb").getLayoutBounds().getHeight()) >= 40, "handle too short");
        runOnFx(() -> scrollBar.setValue(scrollBar.getMax()));
        waitUntil("the end of the list is shown", () -> {
            layOut(root);
            return table().lookupAll(".table-row-cell").stream().anyMatch(it -> it.isVisible()
                    && ((TableRow<?>) it).getItem() instanceof FileItem item && item.name().equals("film 2999.mkv"));
        });
    }

    @Test
    void manyHitsArriveInBatches() throws IOException {
        for (int i = 0; i < 4_500; i++) create("B/many/film " + i + ".mkv");
        start();

        search("film", true, true, false);

        waitUntil("all are listed", () -> table().getItems().size() == 4_500);
        assertEquals("film 0.mkv", shownFiles().getFirst());
        assertEquals("film 4499.mkv", shownFiles().getLast());
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(20, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // the search was cancelled
        }
    }
}
