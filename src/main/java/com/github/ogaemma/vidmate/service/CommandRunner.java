package com.github.ogaemma.vidmate.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Runs command line tools that may be missing, fail or never finish. */
final class CommandRunner {

    private CommandRunner() {
    }

    /** What the command printed, or empty if it failed, took too long or the calling thread was interrupted. */
    static Optional<byte[]> run(Duration timeout, String... command) {
        Process process = null;
        try {
            process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            process.getOutputStream().close();
            var output = readInBackground(process);
            // The output ends when the process does, and has to be read for the process to get there.
            var bytes = output.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            return process.waitFor(1, TimeUnit.SECONDS) && process.exitValue() == 0
                    ? Optional.of(bytes) : Optional.empty();
        } catch (IOException | ExecutionException | TimeoutException e) {
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } finally {
            if (process != null) process.destroyForcibly();
        }
    }

    private static CompletableFuture<byte[]> readInBackground(Process process) {
        var output = new CompletableFuture<byte[]>();
        Thread.ofVirtual().start(() -> {
            try (var stream = process.getInputStream(); var bytes = new ByteArrayOutputStream()) {
                stream.transferTo(bytes);
                output.complete(bytes.toByteArray());
            } catch (IOException e) {
                output.completeExceptionally(e);
            }
        });
        return output;
    }
}
