package com.github.ogaemma.vidmate.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Lists folders without ever getting stuck on one. Reading a folder can block forever, for instance when its
 * contents are only in iCloud or its network drive is gone, and a blocked read can't be interrupted. So reading
 * happens on a thread of its own, which is left behind when it takes too long. For use by one thread at a time.
 */
class FolderReader implements AutoCloseable {

    /** Long enough for a sleeping hard disk to spin up. */
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static final ThreadFactory THREADS = Thread.ofPlatform().daemon().name("folder-reader").factory();

    private final Duration timeout;
    private ExecutorService thread;

    FolderReader() {
        this(TIMEOUT);
    }

    FolderReader(Duration timeout) {
        this.timeout = timeout;
        this.thread = startThread();
    }

    /** What is in the folder, or null if it can't be read or doesn't answer in time. */
    File[] list(File folder) {
        return callWithTimeout(() -> readAll(folder));
    }

    /** Unlike File.listFiles, this fails when reading breaks off, instead of passing off the folder as empty. */
    private static File[] readAll(File folder) throws IOException {
        var children = new ArrayList<File>();
        try (var stream = Files.newDirectoryStream(folder.toPath())) {
            for (Path child : stream) children.add(child.toFile());
        } catch (DirectoryIteratorException e) {
            throw e.getCause();
        }
        return children.toArray(File[]::new);
    }

    /** The outcome, or null if it fails, takes too long or the calling thread is interrupted. */
    <T> T callWithTimeout(Callable<T> read) {
        var result = thread.submit(read);
        try {
            return result.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            thread.shutdownNow();
            thread = startThread();
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (ExecutionException e) {
            return null;
        }
    }

    private static ExecutorService startThread() {
        var thread = Executors.newSingleThreadExecutor(THREADS);
        thread.execute(CloudFiles::skipOnThisThread);
        return thread;
    }

    @Override
    public void close() {
        thread.shutdownNow();
    }
}
