package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.SearchRequest;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.prefs.Preferences;

/**
 * Searches the user chose to keep, in the order they were added. Unlike the {@link SearchHistory} they only
 * change when the user adds or removes one.
 */
public class FavouriteSearches {

    private static final String PREFERENCES_NODE = "com/github/ogaemma/vidmate/favourites";

    private final SearchStore store;
    private final ObservableList<SearchRequest> searches;

    public FavouriteSearches() {
        this(Preferences.userRoot().node(PREFERENCES_NODE));
    }

    public FavouriteSearches(Preferences preferences) {
        this.store = new SearchStore(preferences);
        this.searches = FXCollections.observableArrayList(store.load());
    }

    public ObservableList<SearchRequest> searches() {
        return FXCollections.unmodifiableObservableList(searches);
    }

    public void add(SearchRequest search) {
        if (searches.contains(search)) return;
        searches.add(search);
        store.save(searches);
    }

    public void remove(SearchRequest search) {
        searches.remove(search);
        store.save(searches);
    }
}
