package com.github.ogaemma.vidmate.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandRunnerTest {

    private static final Duration LONG = Duration.ofSeconds(10);

    @Test
    void givesWhatTheCommandPrinted() {
        assertEquals("hi\n", new String(CommandRunner.run(LONG, "/bin/echo", "hi").orElseThrow()));
    }

    @Test
    void failingAndMissingCommandsGiveNothing() {
        assertTrue(CommandRunner.run(LONG, "/usr/bin/false").isEmpty());
        assertTrue(CommandRunner.run(LONG, "/no/such/tool").isEmpty());
    }

    @Test
    @Timeout(5)
    void hangingCommandIsStopped() {
        assertTrue(CommandRunner.run(Duration.ofMillis(100), "/bin/sleep", "30").isEmpty());
    }

    @Test
    @Timeout(5)
    void commandThatClosesItsOutputButKeepsRunningIsStopped() {
        assertTrue(CommandRunner.run(LONG, "/bin/sh", "-c", "exec >&-; sleep 30").isEmpty());
    }

    @Test
    @Timeout(5)
    void interruptedCommandGivesNothingAndStaysInterrupted() {
        Thread.currentThread().interrupt();

        assertTrue(CommandRunner.run(LONG, "/bin/sleep", "30").isEmpty());
        assertTrue(Thread.interrupted());
    }
}
