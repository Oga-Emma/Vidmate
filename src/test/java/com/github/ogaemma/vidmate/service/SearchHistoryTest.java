package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.testing.InMemoryPreferences;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SearchHistoryTest {

    private final InMemoryPreferences preferences = new InMemoryPreferences();
    private final SearchHistory history = new SearchHistory(preferences);

    @Test
    void keepsTheTenNewestSearches() {
        for (int i = 1; i <= 12; i++) history.add(search("film " + i));

        assertEquals(10, history.searches().size());
        assertEquals("film 12", history.searches().getFirst().query());
        assertEquals("film 3", history.searches().getLast().query());
    }

    @Test
    void repeatedSearchMovesToTheTop() {
        history.add(search("one"));
        history.add(search("two"));
        history.add(search(" one "));

        assertEquals(List.of(search("one"), search("two")), history.searches());
    }

    @Test
    void sameWordsWithOtherOptionsAreAnotherSearch() {
        history.add(search("one"));
        history.add(new SearchRequest("one", search("one").roots(), false, true));

        assertEquals(2, history.searches().size());
    }

    @Test
    void searchesAreRememberedWithTheirOptions() {
        var odd = new SearchRequest("a&b=c %41 +\nčaj 🎬",
                List.of(new File("/Volumes/My & Films"), new File("/Volumes/100%")), false, true);
        history.add(search("plain"));
        history.add(odd);

        assertEquals(List.of(odd, search("plain")), new SearchHistory(preferences).searches());
    }

    @Test
    void overlongSearchIsOnlyKeptUntilTheAppCloses() {
        history.add(search("short"));
        history.add(search("x".repeat(9_000)));

        assertEquals(2, history.searches().size());
        assertEquals(List.of(search("short")), new SearchHistory(preferences).searches());
    }

    @Test
    void clearedSearchesAreAlsoForgottenOnDisk() {
        history.add(search("one"));

        history.clear();

        assertEquals(List.of(), history.searches());
        assertEquals(List.of(), new SearchHistory(preferences).searches());
    }

    @Test
    void damagedSettingsAreSkipped() {
        preferences.put("0", "true&true&%zz&%2F");
        preferences.put("1", "nonsense");

        assertEquals(List.of(), new SearchHistory(preferences).searches());
    }

    private static SearchRequest search(String query) {
        return new SearchRequest(query, List.of(new File("/Volumes/Movies")), true, false);
    }
}
