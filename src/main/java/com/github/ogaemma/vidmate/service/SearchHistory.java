package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.SearchRequest;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/** The latest searches, newest first: one list for the whole app, remembered between launches. */
public class SearchHistory {

    private static final int LIMIT = 10;
    private static final String PREFERENCES_NODE = "com/github/ogaemma/vidmate/searches";

    private final SearchStore store;
    private final ObservableList<SearchRequest> searches;

    public SearchHistory() {
        this(Preferences.userRoot().node(PREFERENCES_NODE));
    }

    public SearchHistory(Preferences preferences) {
        this.store = new SearchStore(preferences);
        this.searches = FXCollections.observableArrayList(store.load());
    }

    public ObservableList<SearchRequest> searches() {
        return FXCollections.unmodifiableObservableList(searches);
    }

    /** Puts the search on top; one that was made before moves there instead of being listed twice. */
    public void add(SearchRequest search) {
        var updated = new ArrayList<>(searches);
        updated.remove(search);
        updated.addFirst(search);
        show(updated.subList(0, Math.min(updated.size(), LIMIT)));
    }

    /** Forgets every search, also the saved ones. */
    public void clear() {
        show(List.of());
    }

    private void show(List<SearchRequest> updated) {
        searches.setAll(updated);
        store.save(searches);
    }
}
