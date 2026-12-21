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
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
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
    private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(10);

    private static final Pattern INTERNAL = Pattern.compile("<key>Internal</key>\\s*<true\\s*/>");

    // e.g. "/dev/disk3s3 on /Volumes/Recovery (apfs, local, journaled, nobrowse)"
    private static final Pattern MOUNT_LINE = Pattern.compile(".*? on (/.*) \\(([^()]*)\\)");

    // The extractor makes the list fire when a volume is checked or unchecked.
    private final ObservableList<Volume> volumes =
            FXCollections.observableArrayList(v -> new Observable[]{v.searchEnabledProperty()});

    private final Path volumesFolder;
    private final Function<List<String>, Optional<String>> commandRunner;

    public VolumeService() {
        this(Path.of("/Volumes"), command -> CommandRunner
                .run(COMMAND_TIMEOUT, command.toArray(String[]::new))
                .map(output -> new String(output, StandardCharsets.UTF_8)));
    }

    /** @param commandRunner gives what a command printed, or empty if it failed */
    public VolumeService(Path volumesFolder, Function<List<String>, Optional<String>> commandRunner) {
        this.volumesFolder = volumesFolder;
        this.commandRunner = commandRunner;
    }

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

    /** Null when the volumes folder itself can't be read. */
    private List<Volume> scan() {
        var hidden = hiddenMountPoints();
        try (Stream<Path> paths = Files.list(volumesFolder)) {
            return paths
                    .filter(Files::isDirectory)
                    .filter(path -> !path.getFileName().toString().startsWith("."))
                    .filter(path -> !hidden.contains(path.toString()))
                    .map(this::describe)
                    .sorted(Comparator.comparing(Volume::getName, String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (IOException e) {
            LOG.log(Level.ERROR, "Could not list " + volumesFolder, e);
            return null;
        }
    }

    /** Mount points macOS flags "nobrowse", i.e. system volumes such as Recovery that Finder hides too. */
    private Set<String> hiddenMountPoints() {
        return parseHiddenMountPoints(commandRunner.apply(List.of("/sbin/mount")).orElse(""));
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
    private Volume describe(Path path) {
        return commandRunner.apply(List.of("/usr/sbin/diskutil", "info", "-plist", path.toString()))
                .map(info -> !INTERNAL.matcher(info).find())
                .map(external -> new Volume(path.toFile(), external, external))
                // diskutil doesn't know network shares: not internal, but too slow to search unasked.
                .orElseGet(() -> new Volume(path.toFile(), true, false));
    }
}
