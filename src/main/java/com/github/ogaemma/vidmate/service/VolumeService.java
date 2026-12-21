package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.Volume;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.File;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The mounted volumes, shared by every tab so that checking or unchecking one applies everywhere.
 * The list is only touched on the JavaFX thread.
 */
public class VolumeService {

    private static final Logger LOG = System.getLogger(VolumeService.class.getName());
    private static final Path VOLUMES_FOLDER = Path.of("/Volumes");

    private static final Pattern INTERNAL = Pattern.compile("<key>Internal</key>\\s*<true\\s*/>");

    // e.g. "/dev/disk3s3 on /Volumes/Recovery (apfs, local, journaled, nobrowse)"
    private static final Pattern MOUNT_LINE = Pattern.compile(".*? on (/.*) \\(([^()]*)\\)");

    // The extractor makes the list fire when a volume is checked or unchecked.
    private final ObservableList<Volume> volumes =
            FXCollections.observableArrayList(v -> new Observable[]{v.searchEnabledProperty()});

    public ObservableList<Volume> volumes() {
        return volumes;
    }

    /** Where deep search looks: the checked volumes. */
    public List<File> searchRoots() {
        return volumes.stream().filter(Volume::isSearchEnabled).map(Volume::getSearchRoot).toList();
    }

    /** Rescans in the background; volumes that are still mounted keep their checked state. */
    public void refresh() {
        Thread.ofPlatform().daemon().name("volume-scan").start(() -> {
            var found = scan();
            if (found == null) return;
            Platform.runLater(() -> volumes.setAll(found.stream().map(this::keepKnown).toList()));
        });
    }

    private Volume keepKnown(Volume scanned) {
        for (var known : volumes) {
            if (known.getRoot().equals(scanned.getRoot())) {
                known.updateSpaceFrom(scanned);
                return known;
            }
        }
        return scanned;
    }

    /** Null when /Volumes itself can't be read. */
    private static List<Volume> scan() {
        var hidden = hiddenMountPoints();
        try (Stream<Path> paths = Files.list(VOLUMES_FOLDER)) {
            return paths
                    .filter(Files::isDirectory)
                    .filter(path -> !path.getFileName().toString().startsWith("."))
                    .filter(path -> !hidden.contains(path.toString()))
                    .map(VolumeService::describe)
                    .sorted(Comparator.comparing(Volume::getName, String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (IOException e) {
            LOG.log(Level.ERROR, "Could not list " + VOLUMES_FOLDER, e);
            return null;
        }
    }

    /** Mount points macOS flags "nobrowse", i.e. system volumes such as Recovery that Finder hides too. */
    private static Set<String> hiddenMountPoints() {
        try {
            return parseHiddenMountPoints(run("/sbin/mount").output());
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not find out which volumes are hidden", e);
            return Set.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Set.of();
        }
    }

    static Set<String> parseHiddenMountPoints(String mountOutput) {
        return mountOutput.lines()
                .map(MOUNT_LINE::matcher)
                .filter(Matcher::matches)
                .filter(line -> List.of(line.group(2).split(", ")).contains("nobrowse"))
                .map(line -> line.group(1))
                .collect(Collectors.toSet());
    }

    /** Internal disks are slow to walk, so only external ones start out included in deep search. */
    private static Volume describe(Path path) {
        try {
            var info = run("diskutil", "info", "-plist", path.toString());
            if (info.exitCode() == 0) {
                var external = !INTERNAL.matcher(info.output()).find();
                return new Volume(path.toFile(), external, external);
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not inspect " + path, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        // diskutil doesn't know network shares: not internal, but too slow to search unasked.
        return new Volume(path.toFile(), true, false);
    }

    private record Result(int exitCode, String output) {
    }

    private static Result run(String... command) throws IOException, InterruptedException {
        var process = new ProcessBuilder(command).redirectErrorStream(true).start();
        var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(process.waitFor(), output);
    }
}
