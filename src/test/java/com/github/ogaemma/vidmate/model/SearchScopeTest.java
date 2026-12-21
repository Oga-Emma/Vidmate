package com.github.ogaemma.vidmate.model;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchScopeTest {

    private static final List<File> CHECKED = List.of(new File("/Volumes/A"), new File("/Volumes/B"));
    private static final List<File> OPEN = List.of(new File("/Volumes/C/Films"));

    @Test
    void deepSearchCoversOnlyTheCheckedVolumesAndNormalSearchTheOpenFolder() {
        var scope = new SearchScope(CHECKED, OPEN);

        assertEquals(CHECKED, scope.rootsFor(true));
        assertEquals(OPEN, scope.rootsFor(false));
    }

    @Test
    void openFolderCountsAsCheckedWhenNothingElseIs() {
        var scope = new SearchScope(List.of(), OPEN);

        assertEquals(OPEN, scope.rootsFor(true));
        assertFalse(scope.isEmpty());
    }

    @Test
    void normalSearchUsesTheCheckedVolumesWhenNothingIsOpen() {
        assertEquals(CHECKED, new SearchScope(CHECKED, List.of()).rootsFor(false));
    }

    @Test
    void nothingToSearchWithoutCheckedVolumesOrOpenFolder() {
        assertTrue(new SearchScope(List.of(), List.of()).isEmpty());
    }
}
