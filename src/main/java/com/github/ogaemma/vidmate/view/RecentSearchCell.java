package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileNames;
import com.github.ogaemma.vidmate.model.SearchRequest;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import org.kordamp.ikonli.feather.Feather;

import java.util.function.Consumer;

/** A search made before: what for and where. Clicking it searches again. */
public class RecentSearchCell extends ListCell<SearchRequest> {

    private final Label query = new Label();
    private final Label place = new Label();
    private final Tooltip details = new Tooltip();
    private final HBox row;

    public RecentSearchCell(Consumer<SearchRequest> onSearch) {
        place.getStyleClass().add("drive-meta");
        place.setAlignment(Pos.CENTER_RIGHT);
        place.setMinWidth(50);
        place.setMaxWidth(90);
        query.setMinWidth(0);
        query.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(query, Priority.ALWAYS);
        row = new HBox(Icons.of(Feather.CLOCK, 14), query, place);
        row.getStyleClass().add("drive-cell");
        setPrefWidth(0); // let the cell follow the list width instead of its content

        setOnMouseClicked(event -> {
            if (getItem() != null && event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 1) {
                onSearch.accept(getItem());
            }
        });
    }

    @Override
    protected void updateItem(SearchRequest item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
            setGraphic(null);
            setTooltip(null);
            return;
        }
        query.setText(item.query());
        place.setText(FileNames.describe(item.roots()));
        details.setText("“" + item.query() + "”\n" + item.description());
        setTooltip(details);
        setGraphic(row);
    }
}
