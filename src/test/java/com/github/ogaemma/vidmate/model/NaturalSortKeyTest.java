package com.github.ogaemma.vidmate.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NaturalSortKeyTest {

    @Test
    void sortsNumbersByValueAndIgnoresCase() {
        var expected = List.of("2 Fast.mkv", "10 Things.mkv", "alien.mkv", "Episode 1.mkv", "episode 2.mkv",
                "Episode 10.mkv", "Show S1E2.mkv", "Show S1E10.mkv", "Show S2E1.mkv", "Show S10E1.mkv");
        var names = new ArrayList<>(expected);
        Collections.shuffle(names, new Random(1));

        names.sort(Comparator.comparing(NaturalSortKey::of));

        assertEquals(expected, names);
    }

    @ParameterizedTest
    @CsvSource({
            "Episode, Episode 1",
            "e09, e10",
            "e002, e10",
            "99999999999999999998, 99999999999999999999",
            "v1.2, v1.10",
            "a1b, a1c",
    })
    void firstComesBeforeSecond(String first, String second) {
        assertTrue(compare(first, second) < 0);
        assertTrue(compare(second, first) > 0);
    }

    @Test
    void leadingZerosDoNotCountWhenTheRestDiffers() {
        assertTrue(compare("e02 a", "e2 b") < 0);
        assertTrue(compare("e2 a", "e02 b") < 0);
    }

    private static int compare(String first, String second) {
        return NaturalSortKey.of(first).compareTo(NaturalSortKey.of(second));
    }

    @Test
    void punctuationSortsAroundNumbersAsUsual() {
        assertTrue(compare("a-1", "a1") < 0);
        assertTrue(compare("a1", "a_1") < 0);
        assertTrue(compare("0", "1") < 0);
    }
}
