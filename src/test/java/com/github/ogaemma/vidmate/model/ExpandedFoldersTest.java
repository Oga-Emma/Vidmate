package com.github.ogaemma.vidmate.model;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ExpandedFoldersTest {

    private final FileItem show = item("Show", true);
    private final FileItem season = item("Season", true);
    private final FileItem special = item("special", false);
    private final FileItem episode1 = item("1", false);
    private final FileItem episode2 = item("2", false);
    private final FileItem film = item("film", false);
    private final FileItem zoo = item("Zoo", true);
    private final ExpandedFolders expanded = new ExpandedFolders();

    @Test
    void sortingKeepsContentsBelowTheirFolder() {
        expanded.add(show, List.of(season, special));
        expanded.add(season, List.of(episode1, episode2));
        var rows = new ArrayList<>(List.of(episode2, zoo, special, season, film, episode1, show));

        expanded.sort(rows, FileItem.FILES_FIRST.thenComparing(FileItem.BY_NAME));
        assertEquals(List.of(film, show, special, season, episode1, episode2, zoo), rows);

        expanded.sort(rows, FileItem.FILES_FIRST.thenComparing(FileItem.BY_NAME.reversed()));
        assertEquals(List.of(film, zoo, show, special, season, episode2, episode1), rows);
    }

    @Test
    void rowsKnowWhereTheyBelong() {
        expanded.add(show, List.of(season, special));
        expanded.add(season, List.of(episode1));

        assertEquals(2, expanded.depthOf(episode1));
        assertEquals(0, expanded.depthOf(show));
        assertSame(season, expanded.parentOf(episode1));
        assertSame(show, expanded.rootOf(episode1));
        assertSame(film, expanded.rootOf(film));
        assertEquals(3, expanded.nestedCount());
    }

    @Test
    void collapsingAlsoCollapsesTheFoldersInside() {
        expanded.add(show, List.of(season, special));
        expanded.add(season, List.of(episode1, episode2));

        assertEquals(List.of(season, episode1, episode2, special), expanded.remove(show));

        assertFalse(expanded.contains(season));
        assertEquals(0, expanded.nestedCount());
        assertNull(expanded.parentOf(episode1));
        assertEquals(List.of(), expanded.remove(show));
    }

    private static FileItem item(String name, boolean directory) {
        return new FileItem(new File("/" + name), directory, 0, LocalDateTime.MIN, false);
    }
}
