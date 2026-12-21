package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileFacts;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.service.PreviewService;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The preview panel. */
class DetailsTest extends AppTest {

    private static final byte[] PICTURE = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

    private final List<String> loaded = new CopyOnWriteArrayList<>();

    @Test
    void startsWithoutASelection() {
        start();

        assertEquals("No selection", text("#nameLabel"));
        assertFalse(onFx(() -> find("#playButton").isVisible()));
        assertFalse(onFx(() -> find("#actionsBar").isVisible()));
    }

    @Test
    void videoShowsItsFactsAPictureAndAPlayButton() {
        var time = LocalDateTime.of(2026, 1, 2, 3, 4);
        preview(new FileFacts(Optional.of(time), Optional.of(time),
                Optional.of(new FileFacts.Dimensions(1920, 1080)), Optional.of(Duration.ofSeconds(65))), PICTURE);
        start();
        openDriveA();

        select("clip 1.mkv");

        waitUntil("the picture is shown", () -> image() != null);
        assertEquals("clip 1.mkv", text("#nameLabel"));
        assertEquals("MKV video", text("#typeLabel"));
        assertEquals("0 B", text("#sizeLabel"));
        assertTrue(facts().containsAll(List.of("Created", "2 Jan 2026, 03:04", "Last opened", "Duration", "1:05",
                "Dimensions", "1920×1080", "Location")), facts().toString());

        press("#playButton");
        waitUntil("it is played", () -> opened.equals(List.of("open clip 1.mkv")));
    }

    @Test
    void otherFilesShowAnIconInsteadOfAPlayButton() throws Exception {
        create("A/poster.png");
        preview(FileFacts.UNKNOWN, "not a picture".getBytes());
        start();
        openVolume("A");
        waitUntil("the files are listed", () -> table().getItems().size() == 6);

        select("clip.txt");
        assertEquals("TXT file", text("#typeLabel"));
        assertFalse(onFx(() -> find("#playButton").isVisible()));
        waitUntil("it is loaded", () -> loaded.contains("clip.txt"));
        assertNull(onFx(this::image));
        assertTrue(facts().contains("–"), "unknown creation date");

        select("poster.png");
        assertEquals("PNG image", text("#typeLabel"));
        assertTrue(onFx(() -> find("#playButton").isVisible()));
    }

    @Test
    void folderListsItsContentsWhichCanBeOpened() {
        start();
        openDriveA();

        select("Series");

        waitUntil("the contents are listed", () -> !contents().getItems().isEmpty());
        assertEquals("Folder", text("#typeLabel"));
        assertEquals("", text("#sizeLabel"));
        runOnFx(() -> {
            doubleClick(contents()); // nothing is selected in it
            contents().getSelectionModel().select(0);
            click(contents(), MouseButton.PRIMARY, 1);
        });
        assertEquals(List.of(), opened);
        runOnFx(() -> {
            layOut(root);
            var cell = (ListCell<?>) contents().lookup(".list-cell");
            assertEquals("clip 3.mkv", cell.getText());
            doubleClick(contents());
        });
        waitUntil("it is opened", () -> opened.equals(List.of("open clip 3.mkv")));
    }

    @Test
    void actionsAtTheBottomActOnTheSelection() {
        start();
        openDriveA();
        select("clip 2.mkv");

        var buttons = onFx(() -> List.copyOf(find("#actionsBar").lookupAll(".button")));
        runOnFx(() -> buttons.forEach(it -> ((Button) it).fire()));

        waitUntil("both are done", () -> opened.size() == 2);
        assertTrue(opened.containsAll(List.of("open clip 2.mkv", "reveal clip 2.mkv")));
        assertEquals(List.of("New Tab 1", "clip 2.mkv", "+"), tabNames());
    }

    @Test
    void movingOnQuicklyLoadsOnlyTheLastFile() {
        preview(FileFacts.UNKNOWN, PICTURE);
        start();
        openDriveA();

        runOnFx(() -> {
            select("clip 1.mkv");
            select("clip 2.mkv");
            select("clip 10.mkv");
        });

        waitUntil("the picture is shown", () -> image() != null);
        assertEquals(List.of("clip 10.mkv"), loaded);
    }

    @Test
    void resultsForAFileLeftBehindAreDropped() {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var finished = new CountDownLatch(1);
        previewService = new PreviewService() {
            @Override
            public FileFacts readFacts(FileItem item) {
                return FileFacts.UNKNOWN;
            }

            @Override
            public Optional<byte[]> createThumbnail(FileItem item, FileFacts facts) {
                started.countDown();
                while (release.getCount() > 0) Thread.onSpinWait(); // ignores being interrupted
                finished.countDown();
                return Optional.of(PICTURE);
            }
        };
        start();
        openDriveA();
        select("clip 1.mkv");
        assertTrue(await(started));

        openVolume("B");
        waitForFiles("clip 4.mkv");
        release.countDown();
        assertTrue(await(finished));

        assertEquals("No selection", text("#nameLabel"));
        assertNull(onFx(this::image));
    }

    private void preview(FileFacts facts, byte[] thumbnail) {
        previewService = new PreviewService() {
            @Override
            public FileFacts readFacts(FileItem item) {
                return facts;
            }

            @Override
            public Optional<byte[]> createThumbnail(FileItem item, FileFacts facts) {
                loaded.add(item.name());
                return Optional.of(thumbnail);
            }
        };
    }

    private Image image() {
        return this.<ImageView>find("#previewImage").getImage();
    }

    private ListView<FileItem> contents() {
        return find("#contentListView");
    }

    private List<String> facts() {
        return onFx(() -> find("#factsBox").lookupAll(".label").stream().map(it -> ((Label) it).getText()).toList());
    }

    private static boolean await(CountDownLatch latch) {
        try {
            return latch.await(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }
}
