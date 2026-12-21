package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.SearchRequest;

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

/** Keeps a list of searches in the preferences, under the keys "0", "1" and so on. */
final class SearchStore {

    private static final String SEPARATOR = "&";

    private final Preferences preferences;

    SearchStore(Preferences preferences) {
        this.preferences = preferences;
    }

    List<SearchRequest> load() {
        var searches = new ArrayList<SearchRequest>();
        for (int i = 0; isStored(i); i++) {
            decode(preferences.get(String.valueOf(i), "")).ifPresent(searches::add);
        }
        return searches;
    }

    void save(List<SearchRequest> searches) {
        for (int i = 0; i < searches.size(); i++) {
            var value = encode(searches.get(i));
            // Preferences reject longer values; such a search is only remembered until the app closes.
            preferences.put(String.valueOf(i), value.length() <= Preferences.MAX_VALUE_LENGTH ? value : "");
        }
        for (int i = searches.size(); isStored(i); i++) preferences.remove(String.valueOf(i));
    }

    private boolean isStored(int index) {
        return preferences.get(String.valueOf(index), null) != null;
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
