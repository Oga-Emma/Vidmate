package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.SearchRequest;
import com.github.ogaemma.vidmate.testing.InMemoryPreferences;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FavouriteSearchesTest {

    private final InMemoryPreferences preferences = new InMemoryPreferences();
    private final FavouriteSearches favourites = new FavouriteSearches(preferences);

    @Test
    void anyNumberIsKeptInTheOrderTheyWereAdded() {
        for (int i = 1; i <= 25; i++) favourites.add(search("film " + i));

        assertEquals(25, favourites.searches().size());
        assertEquals("film 1", favourites.searches().getFirst().query());
        assertEquals(favourites.searches(), new FavouriteSearches(preferences).searches());
    }

    @Test
    void sameSearchIsSavedOnce() {
        favourites.add(search("one"));
        favourites.add(search(" one "));

        assertEquals(List.of(search("one")), favourites.searches());
    }

    @Test
    void removedFavouriteIsAlsoForgottenOnDisk() {
        favourites.add(search("one"));
        favourites.add(search("two"));
        favourites.add(search("three"));

        favourites.remove(search("two"));

        assertEquals(List.of(search("one"), search("three")), favourites.searches());
        assertEquals(List.of(search("one"), search("three")), new FavouriteSearches(preferences).searches());
    }

    private static SearchRequest search(String query) {
        return new SearchRequest(query, List.of(new File("/Volumes/Movies")), true, false);
    }
}
