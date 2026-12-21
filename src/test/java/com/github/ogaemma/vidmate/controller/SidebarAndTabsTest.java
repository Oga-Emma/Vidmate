package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.Volume;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.input.MouseButton;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SidebarAndTabsTest extends AppTest {

    @Test
    void drivesAreSplitAndOnlyExternalOnesChecked() {
        start();

        assertEquals(List.of("Mac"), names("#internalDriveList"));
        assertEquals(List.of("A", "B"), names("#externalDriveList"));
        assertEquals("Deep search covers 2 volumes.", text("#searchScopeLabel"));
    }

    @Test
    void checkboxChangesTheScopeWithoutOpeningTheVolume() {
        start();

        runOnFx(() -> {
            var checkBox = (CheckBox) volumeCell("B").lookup(".check-box");
            checkBox.fire();
            click(checkBox);
        });

        assertFalse(volume("B").isSearchEnabled());
        assertEquals("Deep search covers A.", text("#searchScopeLabel"));
        assertEquals("All volumes", text("#folderTitleLabel"));
    }

    @Test
    void internalDriveOpensAtUsersAndOnlyOneDriveStaysSelected() {
        start();
        runOnFx(() -> this.<ListView<Volume>>find("#externalDriveList").getSelectionModel().select(0));

        openVolume("Mac");

        waitForFiles("me");
        assertEquals("Users", text("#folderTitleLabel"));
        assertTrue(onFx(() -> this.<ListView<Volume>>find("#externalDriveList").getSelectionModel().isEmpty()));

        openVolume("A");
        assertEquals("A", text("#folderTitleLabel"));
    }

    @Test
    void everyPartOfARowOpensTheVolume() {
        start();
        var parts = onFx(() -> volumeCell("A").lookupAll("*").stream()
                .filter(it -> !it.isMouseTransparent() && it.lookup(".check-box") == null && !ignoresClicks(it))
                .toList());
        assertTrue(parts.size() > 3);

        for (var part : parts) {
            openVolume("B");
            assertEquals("B", text("#folderTitleLabel"));
            runOnFx(() -> click(part));
            assertEquals("A", text("#folderTitleLabel"), "clicked " + part);
        }
    }

    private static boolean ignoresClicks(Node node) {
        for (var it = node; it != null; it = it.getParent()) {
            if (it instanceof CheckBox || it instanceof ProgressBar bar && bar.isMouseTransparent()) return true;
        }
        return false;
    }

    @Test
    void onlyASinglePrimaryClickOpensAVolume() {
        start();

        runOnFx(() -> {
            click(volumeCell("A"), MouseButton.SECONDARY, 1);
            click(volumeCell("A"), MouseButton.PRIMARY, 2);
            this.<ListView<Volume>>find("#externalDriveList").lookupAll(".list-cell").stream()
                    .filter(it -> ((ListCell<?>) it).isEmpty()).forEach(it -> click(it));
        });

        assertEquals("All volumes", text("#folderTitleLabel"));
    }

    @Test
    void refreshButtonFindsNewDrives() throws IOException {
        start();
        create("C/x.mkv");

        press(".section-header .button");

        waitUntil("it is listed", () -> names("#externalDriveList").equals(List.of("A", "B", "C")));
    }

    @Test
    void themeButtonSwitchesEveryTab() {
        start();
        assertFalse(isLight());
        assertEquals("Switch to light mode", onFx(() -> this.<Button>find("#themeButton").getTooltip().getText()));

        press("#themeButton");

        assertTrue(isLight());
        assertEquals("Switch to dark mode", onFx(() -> this.<Button>find("#themeButton").getAccessibleText()));
    }

    @Test
    void plusAddsAClosableTab() {
        start();

        runOnFx(() -> tabs.getSelectionModel().selectLast());

        assertEquals(List.of("New Tab 1", "New Tab 2", "+"), tabNames());
        assertEquals(1, onFx(() -> tabs.getSelectionModel().getSelectedIndex()));
        assertFalse(onFx(() -> tabs.getTabs().get(0).isClosable()));
        assertTrue(onFx(() -> tabs.getTabs().get(1).isClosable()));
    }

    @Test
    void tabForAFileWithABlankNameGetsAStandardName() throws IOException {
        create("B/ ");
        start();
        openVolume("B");
        waitUntil("the files are listed", () -> table().getItems().size() == 2);

        chooseFromMenu(" ", "Show in new tab");

        assertEquals(List.of("New Tab 1", "New Tab 2", "+"), tabNames());
    }

    @Test
    void factoryCreatesTheControllersOfTheRealApp() {
        assertInstanceOf(MainController.class, onFx(() -> new ControllerFactory().call(MainController.class)));
    }

    @Test
    void factoryRejectsUnknownControllers() {
        start();
        var factory = onFx(() -> new ControllerFactory(volumeService, themeService, searchService, searchHistory,
                favouriteSearches, previewService, null));

        assertThrows(IllegalArgumentException.class, () -> factory.call(String.class));
    }

    private boolean isLight() {
        return onFx(() -> root.getPseudoClassStates().contains(PseudoClass.getPseudoClass("light")));
    }

    private List<String> names(String list) {
        return onFx(() -> this.<ListView<Volume>>find(list).getItems().stream().map(Volume::getName).toList());
    }
}
