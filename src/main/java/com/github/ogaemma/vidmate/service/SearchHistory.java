package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.SearchRequest;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.File;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.nio.charset.StandardCharsets.UTF_8;

/** The latest searches, newest first: one list for the whole app, remembered between launches. */
public class SearchHistory {

    static final int LIMIT = 10;

    private static final String PREFERENCES_NODE = "com/github/ogaemma/vidmate/searches";
    private static final String SEPARATOR = "&";

    private final Preferences preferences;
    private final ObservableList<SearchRequest> searches = FXCollections.observableArrayList();
    private final ObservableList<SearchRequest> readOnlySearches =
            FXCollections.unmodifiableObservableList(searches);

    public SearchHistory() {
        this(Preferences.userRoot().node(PREFERENCES_NODE));
    }

    public SearchHistory(Preferences preferences) {
        this.preferences = preferences;
        for (int i = 0; i < LIMIT; i++) {
            decode(preferences.get(String.valueOf(i), "")).ifPresent(searches::add);
        }
    }

    public ObservableList<SearchRequest> searches() {
        return readOnlySearches;
    }

    /** Puts the search on top; one that was made before moves there instead of being listed twice. */
    public void add(SearchRequest request) {
        var search = new SearchRequest(
                request.query().strip(), List.copyOf(request.roots()), request.deep(), request.videosOnly());
        var updated = new ArrayList<>(searches);
        updated.remove(search);
        updated.addFirst(search);
        searches.setAll(updated.subList(0, Math.min(updated.size(), LIMIT)));
        save();
    }

    /** Forgets every search, also the saved ones. */
    public void clear() {
        searches.clear();
        save();
    }

    private void save() {
        for (int i = 0; i < LIMIT; i++) {
            var value = i < searches.size() ? encode(searches.get(i)) : "";
            // Preferences reject longer values; such a search is only remembered until the app closes.
            preferences.put(String.valueOf(i), value.length() <= Preferences.MAX_VALUE_LENGTH ? value : "");
        }
    }

    /** Escapes every part, as queries and paths can contain any character. */
    private static String encode(SearchRequest search) {
        return Stream.concat(
                        Stream.of(String.valueOf(search.deep()), String.valueOf(search.videosOnly()), search.query()),
                        search.roots().stream().map(File::getPath))
                .map(part -> URLEncoder.encode(part, UTF_8))
                .collect(Collectors.joining(SEPARATOR));
    }

    private static Optional<SearchRequest> decode(String text) {
        try {
            var parts = Stream.of(text.split(SEPARATOR)).map(part -> URLDecoder.decode(part, UTF_8)).toList();
            if (parts.size() < 4) return Optional.empty();
            return Optional.of(new SearchRequest(parts.get(2),
                    parts.stream().skip(3).map(File::new).toList(),
                    Boolean.parseBoolean(parts.get(0)), Boolean.parseBoolean(parts.get(1))));
        } catch (IllegalArgumentException e) {
            return Optional.empty(); // not written by this class
        }
    }
}
