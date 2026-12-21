package com.github.ogaemma.vidmate.model;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FileNamesTest {

    @Test
    void rootIsNamedByItsPath() {
        assertEquals("/", FileNames.of(new File("/")));
        assertEquals("Movies", FileNames.of(new File("/Volumes/Movies")));
    }

    @Test
    void foldersAreDescribedByNameOrNumber() {
        var movies = new File("/Volumes/Movies");

        assertEquals("nothing", FileNames.describe(List.of()));
        assertEquals("Movies", FileNames.describe(List.of(movies)));
        assertEquals("2 volumes", FileNames.describe(List.of(movies, new File("/Volumes/Series"))));
    }
}
