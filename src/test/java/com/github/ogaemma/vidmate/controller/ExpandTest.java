package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.DirectoryListing;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.service.FileSearchService;
import javafx.scene.Node;
import javafx.scene.control.TableColumn;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Folders that show their contents inside the table. */
class ExpandTest extends AppTest {

    private static final String[] COLLAPSED = {"clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt", "Series"};
    private static final String[] EXPANDED =
            {"clip 1.mkv", "clip 2.mkv", "clip 10.mkv", "clip.txt", "Series", "clip 3.mkv", "Extras"};

    @BeforeEach
    void createNestedFolder() throws IOException {
        create("A/Series/Extras/bonus.mkv");
    }

    @Test
    void arrowShowsAndHidesTheContentsWithoutOpeningOrSelecting() {
        start();
        openDriveA();

        clickArrow("Series");
        waitForFiles(EXPANDED);
        assertEquals("A", text("#folderTitleLabel"));
        assertEquals("5 items", text("#statusLabel"));
        assertTrue(onFx(() -> table().getSelectionModel().isEmpty()));
        assertTrue(indent("clip 3.mkv") > indent("clip 1.mkv"));

        clickArrow("Extras");
        waitUntil("the nested folder is expanded", () -> shownFiles().getLast().equals("bonus.mkv"));
        assertTrue(indent("bonus.mkv") > indent("clip 3.mkv"));

        clickArrow("Series");
        waitForFiles(COLLAPSED);
        clickArrow("Series");
        waitForFiles(EXPANDED);
    }

    @Test
    void doubleClickOnTheArrowDoesNotOpenTheFolder() {
        start();
        openDriveA();

        runOnFx(() -> {
            click(arrow("Series"));
            doubleClick(arrow("Series"));
            click(arrow("Series"), MouseButton.SECONDARY, 1);
        });

        waitForFiles(COLLAPSED);
        assertEquals("A", text("#folderTitleLabel"));
    }

    @Test
    void arrowSpaceOfAFileBelongsToTheRow() {
        start();
        openDriveA();

        runOnFx(() -> doubleClick(arrow("clip 1.mkv")));

        waitUntil("it is opened", () -> opened.equals(List.of("open clip 1.mkv")));
    }

    @Test
    void contentsStayBelowTheirFolderWhenSorting() {
        start();
        openDriveA();
        clickArrow("Series");
        waitForFiles(EXPANDED);
        select("clip 3.mkv");

        runOnFx(() -> table().getColumns().getFirst().setSortType(TableColumn.SortType.DESCENDING));

        waitForFiles("clip.txt", "clip 10.mkv", "clip 2.mkv", "clip 1.mkv", "Series", "clip 3.mkv", "Extras");
        assertEquals("clip 3.mkv", selected());
    }

    @Test
    void filesInsideAnExpandedFolderCanBePreviewedAndOpened() {
        start();
        openDriveA();
        clickArrow("Series");
        waitForFiles(EXPANDED);

        select("clip 3.mkv");
        assertEquals("clip 3.mkv", text("#nameLabel"));
        runOnFx(() -> doubleClick(row("clip 3.mkv")));

        waitUntil("it is opened", () -> opened.equals(List.of("open clip 3.mkv")));
    }

    @Test
    void arrowKeysExpandCollapseAndGoUp() {
        start();
        openDriveA();
        press(KeyCode.RIGHT); // nothing is selected yet
        select("clip 1.mkv");
        press(KeyCode.RIGHT);
        press(KeyCode.LEFT);
        assertEquals(List.of(COLLAPSED), shownFiles());

        select("Series");
        press(KeyCode.RIGHT);
        waitForFiles(EXPANDED);
        press(KeyCode.RIGHT); // already expanded
        press(KeyCode.DOWN);
        select("clip 3.mkv");
        press(KeyCode.LEFT);
        assertEquals("Series", selected());
        assertEquals(List.of(EXPANDED), shownFiles());

        press(KeyCode.LEFT);
        waitForFiles(COLLAPSED);
        assertEquals("Series", selected());
    }

    @Test
    void collapsingSelectsTheFolderWhenSomethingInsideWasSelected() {
        start();
        openDriveA();
        clickArrow("Series");
        waitForFiles(EXPANDED);
        select("clip 3.mkv");

        clickArrow("Series");

        waitForFiles(COLLAPSED);
        assertEquals("Series", selected());
        assertEquals("Series", text("#nameLabel"));
    }

    @Test
    void searchResultsStayWhenAFolderInsideOneIsOpened() {
        start();
        search("series", true, false, false);
        waitForFiles("Series");
        clickArrow("Series");
        waitForFiles("Series", "clip 3.mkv", "Extras");
        assertEquals("1 item", text("#statusLabel"));

        runOnFx(() -> doubleClick(row("Extras")));

        assertEquals(List.of("series", "Extras", "+"), tabNames());
        waitForFiles("bonus.mkv");
    }

    @Test
    void openingSomethingElseForgetsWhatWasExpanded() {
        start();
        openDriveA();
        clickArrow("Series");
        waitForFiles(EXPANDED);

        openVolume("B");
        waitForFiles("clip 4.mkv");
        assertEquals("1 item", text("#statusLabel"));
        openVolume("A");
        waitForFiles(COLLAPSED);
    }

    @Test
    void unreadableFolderStaysCollapsedAndIsReported() throws IOException {
        start();
        openDriveA();
        var series = volumesFolder.resolve("A/Series").toFile();
        assertTrue(series.setReadable(false));
        try {
            clickArrow("Series");
            waitUntil("the problem is shown", () -> text("#searchStatusLabel").startsWith("Can’t read Series."));
            assertEquals("Expand Series", onFx(() -> arrow("Series").getAccessibleText()));
        } finally {
            assertTrue(series.setReadable(true)); // for the clean-up by JUnit
        }
    }

    @Test
    void collapsingOrLeavingStopsAFolderThatIsStillLoading() throws InterruptedException {
        var release = new CountDownLatch(1);
        var finished = new CountDownLatch(2);
        searchService = new FileSearchService() {
            @Override
            public DirectoryListing list(File directory) {
                while (release.getCount() > 0) Thread.onSpinWait(); // ignores being interrupted
                finished.countDown();
                return super.list(directory);
            }
        };
        start();
        openDriveA();

        clickArrow("Series");
        assertEquals("Collapse Series", onFx(() -> arrow("Series").getAccessibleText()));
        clickArrow("Series");
        assertEquals("Expand Series", onFx(() -> arrow("Series").getAccessibleText()));
        clickArrow("Series");
        openVolume("B");
        waitForFiles("clip 4.mkv");
        release.countDown();
        assertTrue(finished.await(10, TimeUnit.SECONDS));

        assertEquals(List.of("clip 4.mkv"), shownFiles());
    }

    private void clickArrow(String folder) {
        runOnFx(() -> click(arrow(folder)));
    }

    private Node arrow(String name) {
        return row(name).lookup(".folder-arrow");
    }

    private double indent(String name) {
        return onFx(() -> {
            var icon = row(name).lookup(".file-icon");
            return icon.localToScene(icon.getBoundsInLocal()).getMinX();
        });
    }

    private String selected() {
        return onFx(() -> {
            FileItem item = table().getSelectionModel().getSelectedItem();
            return item.name();
        });
    }

    private void press(KeyCode key) {
        runOnFx(() -> table().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false)));
    }
}
