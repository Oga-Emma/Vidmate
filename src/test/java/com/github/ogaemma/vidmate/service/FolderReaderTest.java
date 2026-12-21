package com.github.ogaemma.vidmate.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FolderReaderTest {

    @TempDir
    File folder;

    @Test
    void listsAFolder() {
        var child = new File(folder, "child");
        assertTrue(child.mkdir());

        try (var reader = new FolderReader()) {
            assertArrayEquals(new File[]{child}, reader.list(folder));
            assertNull(reader.list(new File(folder, "gone")));
        }
    }

    @Test
    @Timeout(5)
    void givesUpOnAReadThatNeverReturnsAndKeepsWorking() {
        var never = new CountDownLatch(1);
        try (var reader = new FolderReader(Duration.ofMillis(50))) {
            assertNull(reader.callWithTimeout(() -> {
                while (true) { // like a blocked disk read, this ignores interrupts
                    try {
                        never.await();
                    } catch (InterruptedException e) {
                        // keep blocking
                    }
                }
            }));
            assertEquals(0, reader.list(folder).length);
        }
    }

    @Test
    void failedReadGivesNothing() {
        try (var reader = new FolderReader()) {
            assertNull(reader.callWithTimeout(() -> {
                throw new IllegalStateException();
            }));
        }
    }

    @Test
    void interruptedReadGivesNothingAndStaysInterrupted() {
        try (var reader = new FolderReader()) {
            Thread.currentThread().interrupt();

            assertNull(reader.list(folder));
            assertTrue(Thread.interrupted());
        }
    }
}
