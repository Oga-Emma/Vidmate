package com.github.ogaemma.vidmate.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** Only uses missing files, as opening real ones would start other apps. */
class DesktopServiceTest {

    private final DesktopService service = new DesktopService();

    @TempDir
    File folder;

    @Test
    void openingAMissingFileIsHarmless() {
        assertDoesNotThrow(() -> service.open(new File(folder, "gone.mkv")));
    }

    @Test
    void revealingAMissingFileIsHarmless() {
        assertDoesNotThrow(() -> service.revealInFinder(new File(folder, "gone.mkv")));
    }

    @Test
    void revealingAnImpossiblePathIsHarmless() {
        assertDoesNotThrow(() -> service.revealInFinder(new File("bad\0path")));
    }
}
