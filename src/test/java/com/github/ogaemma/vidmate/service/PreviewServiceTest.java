package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.FileFacts;
import com.github.ogaemma.vidmate.model.FileFacts.Dimensions;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewServiceTest {

    @Test
    void readsPropertiesOfBothTools() {
        var properties = PreviewService.parseProperties("""
                kMDItemPixelWidth   = 1920
                width=1280
                duration=12.500000
                """);

        assertEquals("1920", properties.get("kMDItemPixelWidth"));
        assertEquals("1280", properties.get("width"));
        assertEquals(Optional.of(Duration.ofMillis(12_500)), PreviewService.parseDuration(properties.get("duration")));
    }

    @Test
    void unknownValuesAreEmpty() {
        assertTrue(PreviewService.parseDate("(null)").isEmpty());
        assertTrue(PreviewService.parseDuration("N/A").isEmpty());
        assertTrue(PreviewService.parseDuration(null).isEmpty());
        assertTrue(PreviewService.parseDimensions("(null)", "(null)").isEmpty());
        assertEquals(Optional.of(new Dimensions(640, 480)), PreviewService.parseDimensions("640", "480"));
    }

    @Test
    void datesAreParsed() {
        assertTrue(PreviewService.parseDate("2026-12-21 18:52:45 +0000").isPresent());
    }

    @Test
    void durationsShowHoursOnlyWhenNeeded() {
        assertEquals("0:12", FileFacts.formatDuration(Duration.ofSeconds(12)));
        assertEquals("4:05", FileFacts.formatDuration(Duration.ofSeconds(245)));
        assertEquals("1:32:07", FileFacts.formatDuration(Duration.ofSeconds(5527)));
    }

    @Test
    void commandsThatFailOrHangGiveNothing() {
        assertEquals("hi\n", new String(CommandRunner.run(Duration.ofSeconds(5), "/bin/echo", "hi").orElseThrow()));
        assertTrue(CommandRunner.run(Duration.ofSeconds(5), "/usr/bin/false").isEmpty());
        assertTrue(CommandRunner.run(Duration.ofSeconds(5), "/no/such/tool").isEmpty());
        assertTrue(CommandRunner.run(Duration.ofMillis(100), "/bin/sleep", "30").isEmpty());
    }
}
