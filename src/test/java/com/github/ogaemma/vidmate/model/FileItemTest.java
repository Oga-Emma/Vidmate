package com.github.ogaemma.vidmate.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileItemTest {

    @ParameterizedTest
    @CsvSource({
            "film.MKV, MKV, true",
            "film.part1.mp4, MP4, true",
            "notes.txt, TXT, false",
            "README, File, false",
            "trailing., File, false",
    })
    void typeComesFromTheExtension(String name, String typeLabel, boolean video) {
        var item = item(name, false);

        assertEquals(typeLabel, item.typeLabel());
        assertEquals(video, item.isVideo());
    }

    @Test
    void imagesAreRecognized() {
        assertTrue(item("poster.JPG", false).isImage());
        assertFalse(item("film.mkv", false).isImage());
        assertFalse(item("poster.jpg", true).isImage());
    }

    @Test
    void folderIsNeverAVideo() {
        var folder = item("extras.mp4", true);

        assertFalse(folder.isVideo());
        assertEquals("Folder", folder.typeLabel());
        assertEquals("Folder", folder.sizeLabel());
    }

    @ParameterizedTest
    @CsvSource({"0, B", "1023, B", "1024, KB", "1048576, MB", "1073741824, GB", "1099511627776, TB"})
    void bytesUseTheLargestFittingUnit(long bytes, String unit) {
        assertEquals(unit, FileItem.formatBytes(bytes).split(" ")[1]);
    }

    private static FileItem item(String name, boolean directory) {
        return new FileItem(new File("/films", name), directory, 0, LocalDateTime.of(2026, 1, 1, 0, 0), false);
    }
}
