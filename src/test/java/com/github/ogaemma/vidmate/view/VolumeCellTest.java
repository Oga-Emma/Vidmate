package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.Volume;
import com.github.ogaemma.vidmate.testing.FxTest;
import javafx.scene.Parent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumeCellTest extends FxTest {

    @TempDir
    File root;

    @Test
    void reusedCellNoLongerChangesThePreviousVolume() {
        var first = new Volume(root, true, true);
        var second = new Volume(root, true, false);

        runOnFx(() -> {
            var cell = new VolumeCell(volume -> { });
            cell.updateItem(first, false);
            var checkBox = (CheckBox) ((Parent) cell.getGraphic()).getChildrenUnmodifiable().getFirst();
            assertTrue(checkBox.isSelected());

            cell.updateItem(second, false);
            assertFalse(checkBox.isSelected());
            checkBox.setSelected(true);
            assertTrue(second.isSearchEnabled());
            checkBox.setSelected(false);
            assertTrue(first.isSearchEnabled());

            cell.updateItem(null, true);
            assertNull(cell.getGraphic());
            checkBox.setSelected(true);
            assertFalse(second.isSearchEnabled());
        });
    }

    @Test
    void volumeThatDoesNotTellItsSizeHasNoCapacity() {
        runOnFx(() -> {
            var cell = new VolumeCell(volume -> { });
            cell.updateItem(new Volume(new File(root, "gone"), true, true), false);

            assertEquals("Capacity unknown", ((Label) cell.getGraphic().lookup(".drive-meta")).getText());
        });
    }
}
