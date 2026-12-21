package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileNames;
import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.service.FavouriteSearches;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import org.kordamp.ikonli.feather.Feather;

import java.util.ArrayList;
import java.util.function.Consumer;

/** The star in the search box: saves the current search, and lists the saved ones to repeat or delete. */
public class FavouritesMenu extends MenuButton {

    private static final PseudoClass SAVED = PseudoClass.getPseudoClass("saved");

    private FavouriteSearches favourites;
    private ObservableList<SearchRequest> shown;
    private ObservableValue<SearchRequest> current;
    private Consumer<SearchRequest> onSearch;

    public FavouritesMenu() {
        getStyleClass().add("favourites-button");
        setGraphic(Icons.of(Feather.STAR, 14));
        setTooltip(new Tooltip("Favourite searches"));
        setAccessibleText("Favourite searches");
    }

    /** @param current the search that can be saved; its value is null when there is none */
    public void show(FavouriteSearches favourites, ObservableValue<SearchRequest> current,
                     Consumer<SearchRequest> onSearch) {
        this.favourites = favourites;
        this.current = current;
        this.onSearch = onSearch;
        // A list of its own, so that closing the tab lets go of the shared one.
        shown = favourites.searches().filtered(search -> true);
        shown.addListener((ListChangeListener<SearchRequest>) change -> update());
        current.addListener((obs, old, search) -> update());
        update();
    }

    private void update() {
        pseudoClassStateChanged(SAVED, shown.contains(current.getValue()));

        var items = new ArrayList<MenuItem>();
        items.add(saveItem(current.getValue()));
        items.add(new SeparatorMenuItem());
        for (var search : shown) items.add(favouriteItem(search));
        if (shown.isEmpty()) {
            var hint = new MenuItem("No favourites yet");
            hint.setDisable(true);
            items.add(hint);
        }
        getItems().setAll(items);
    }

    private MenuItem saveItem(SearchRequest search) {
        var item = new MenuItem();
        item.setMnemonicParsing(false); // underscores are common in file names
        if (search == null) {
            item.setText("Type a search to save it here");
        } else if (shown.contains(search)) {
            item.setText("This search is saved");
        } else {
            item.setText("Save “" + shorten(search.query()) + "” as a favourite");
            item.setOnAction(event -> favourites.add(search));
        }
        item.setDisable(item.getOnAction() == null);
        return item;
    }

    private static String shorten(String query) {
        return query.length() <= 30 ? query : query.substring(0, 29).strip() + "…";
    }

    private MenuItem favouriteItem(SearchRequest search) {
        var query = new Label(search.query());
        query.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(query, Priority.ALWAYS);
        var place = new Label(FileNames.describe(search.roots()));
        place.getStyleClass().add("favourite-place");
        place.setMinWidth(50);
        place.setMaxWidth(110);
        place.setAlignment(Pos.CENTER_RIGHT);

        var delete = new Button(null, Icons.of(Feather.TRASH_2, 14));
        delete.getStyleClass().addAll("ghost", "icon-button");
        delete.setTooltip(new Tooltip("Delete this favourite"));
        delete.setAccessibleText("Delete the favourite " + search.query());
        delete.setOnAction(event -> favourites.remove(search));
        // Must not also start the search, and leaves the menu open to delete more.
        delete.addEventHandler(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);

        var row = new HBox(query, place, delete);
        row.getStyleClass().add("favourite-row");
        Tooltip.install(query, new Tooltip("“" + search.query() + "”\n" + search.description()));

        var item = new CustomMenuItem(row);
        item.setOnAction(event -> onSearch.accept(search));
        return item;
    }
}
