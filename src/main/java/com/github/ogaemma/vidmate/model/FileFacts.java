package com.github.ogaemma.vidmate.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/** What the preview shows about a file beyond its {@link FileItem}; empty where it isn't known. */
public record FileFacts(Optional<LocalDateTime> created, Optional<LocalDateTime> lastOpened,
                        Optional<Dimensions> dimensions, Optional<Duration> duration) {

    public static final FileFacts UNKNOWN =
            new FileFacts(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

    public record Dimensions(int width, int height) {
    }

    /** Such as "4:05" or "1:32:07". */
    public static String formatDuration(Duration duration) {
        return duration.toHours() > 0
                ? "%d:%02d:%02d".formatted(duration.toHours(), duration.toMinutesPart(), duration.toSecondsPart())
                : "%d:%02d".formatted(duration.toMinutes(), duration.toSecondsPart());
    }
}
