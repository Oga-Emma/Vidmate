package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.Volume;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.function.Consumer;

/** Search checkbox, volume name, capacity bar and free space. Clicking outside the checkbox opens it. */
public class VolumeCell extends ListCell<Volume> {

    private final CheckBox searchCheck = new CheckBox();
    private final Label name = new Label();
    private final ProgressBar usage = new ProgressBar();
    private final Label capacity = new Label();
    private final HBox row;
    private Volume bound;

    public VolumeCell(Consumer<Volume> onOpen) {
        searchCheck.setTooltip(new Tooltip("Include in deep search"));
        // Toggling the checkbox must not also open the volume.
        searchCheck.addEventHandler(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);

        name.getStyleClass().add("drive-name");
        usage.getStyleClass().add("drive-bar");
        usage.setMaxWidth(Double.MAX_VALUE);
        usage.setMouseTransparent(true); // progress bars swallow clicks, which are meant for the row
        capacity.getStyleClass().add("drive-meta");

        var text = new VBox(4, name, usage, capacity);
        HBox.setHgrow(text, Priority.ALWAYS);
        row = new HBox(searchCheck, Icons.of(Feather.HARD_DRIVE, 18), text);
        row.getStyleClass().add("drive-cell");
        row.setMaxWidth(Double.MAX_VALUE);
        setPrefWidth(0); // let the cell follow the list width instead of its content

        setOnMouseClicked(event -> {
            if (getItem() != null && event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 1) {
                onOpen.accept(getItem());
            }
        });
    }

    @Override
    protected void updateItem(Volume item, boolean empty) {
        super.updateItem(item, empty);
        var volume = empty ? null : item;
        bindCheckBoxTo(volume);
        if (volume == null) {
            setGraphic(null);
            return;
        }

        long total = volume.getTotalSpace();
        long free = volume.getFreeSpace();
        name.setText(volume.getName());
        searchCheck.setAccessibleText("Include " + volume.getName() + " in deep search");
        usage.setProgress(total > 0 ? (double) (total - free) / total : 0);
        capacity.setText(total > 0
                ? FileItem.formatBytes(free) + " free of " + FileItem.formatBytes(total)
                : "Capacity unknown");
        setGraphic(row);
    }

    private void bindCheckBoxTo(Volume volume) {
        if (bound == volume) return;
        if (bound != null) searchCheck.selectedProperty().unbindBidirectional(bound.searchEnabledProperty());
        if (volume != null) searchCheck.selectedProperty().bindBidirectional(volume.searchEnabledProperty());
        bound = volume;
    }
}
