package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.FileFacts;
import com.github.ogaemma.vidmate.model.FileFacts.Dimensions;
import com.github.ogaemma.vidmate.model.FileItem;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Finds out what the preview shows. Every method blocks, so call them off the JavaFX thread.
 * Videos are read with ffmpeg when it is installed, as macOS itself can't handle formats such as MKV and AVI.
 */
public class PreviewService {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    // Quick Look hangs on files it doesn't know, and is quick about the ones it does.
    private static final Duration QUICK_LOOK_TIMEOUT = Duration.ofSeconds(4);
    private static final int THUMBNAIL_WIDTH = 640;

    // An app started from Finder doesn't get the shell's PATH.
    private static final List<String> TOOL_FOLDERS = List.of("/opt/homebrew/bin", "/usr/local/bin", "/opt/local/bin");

    private static final DateTimeFormatter SPOTLIGHT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z");

    private final Tools tools;

    /** Where the command line tools are; ffmpeg and ffprobe don't come with macOS. */
    record Tools(String mdls, String stat, String quickLook, Optional<String> ffmpeg, Optional<String> ffprobe) {
    }

    public PreviewService() {
        this(new Tools("/usr/bin/mdls", "/usr/bin/stat", "/usr/bin/qlmanage",
                findTool(TOOL_FOLDERS, "ffmpeg"), findTool(TOOL_FOLDERS, "ffprobe")));
    }

    PreviewService(Tools tools) {
        this.tools = tools;
    }

    public FileFacts readFacts(FileItem item) {
        var spotlight = item.directory() ? Map.<String, String>of() : parseProperties(run(tools.mdls(),
                "-name", "kMDItemLastUsedDate", "-name", "kMDItemPixelWidth",
                "-name", "kMDItemPixelHeight", "-name", "kMDItemDurationSeconds", item.path()));
        var probed = item.isVideo() && !isOnlyInCloud(item.file()) ? probe(item.file()) : Map.<String, String>of();

        return new FileFacts(
                readCreationTime(item.file()),
                Optional.ofNullable(spotlight.get("kMDItemLastUsedDate")).flatMap(PreviewService::parseDate),
                parseDimensions(probed.get("width"), probed.get("height"))
                        .or(() -> parseDimensions(
                                spotlight.get("kMDItemPixelWidth"), spotlight.get("kMDItemPixelHeight"))),
                parseDuration(probed.get("duration"))
                        .or(() -> parseDuration(spotlight.get("kMDItemDurationSeconds"))));
    }

    /** An encoded picture of the file's content, if one can be made. */
    public Optional<byte[]> createThumbnail(FileItem item, FileFacts facts) {
        // Reading a file that is only in the cloud would download it.
        if (item.directory() || isOnlyInCloud(item.file())) return Optional.empty();

        var frame = item.isVideo() ? grabFrame(item.file(), facts) : Optional.<byte[]>empty();
        return frame.or(() -> Thread.currentThread().isInterrupted()
                ? Optional.empty() : quickLook(item.file()));
    }

    /** A frame from some way in, as videos tend to start with black or a logo. */
    private Optional<byte[]> grabFrame(File video, FileFacts facts) {
        if (tools.ffmpeg().isEmpty()) return Optional.empty();

        long seconds = facts.duration().map(Duration::toSeconds).orElse(0L) / 10;
        return CommandRunner.run(TIMEOUT, tools.ffmpeg().get(), "-v", "error", "-nostdin", "-ss", String.valueOf(seconds),
                        "-i", video.getPath(), "-frames:v", "1", "-vf", "scale=" + THUMBNAIL_WIDTH + ":-2",
                        "-f", "image2pipe", "-c:v", "png", "-")
                .filter(image -> image.length > 0);
    }

    private Optional<byte[]> quickLook(File file) {
        Path folder = null;
        try {
            folder = Files.createTempDirectory("vidmate-preview");
            CommandRunner.run(QUICK_LOOK_TIMEOUT, tools.quickLook(), "-t", "-s", String.valueOf(THUMBNAIL_WIDTH),
                    "-o", folder.toString(), file.getPath());
            var image = folder.resolve(file.getName() + ".png");
            return Files.exists(image) ? Optional.of(Files.readAllBytes(image)) : Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        } finally {
            if (folder != null) deleteFolder(folder);
        }
    }

    private static void deleteFolder(Path folder) {
        try (var files = Files.newDirectoryStream(folder)) {
            for (Path file : files) Files.delete(file);
            Files.delete(folder);
        } catch (IOException e) {
            // It is in the temporary folder, which macOS cleans up.
        }
    }

    private Map<String, String> probe(File video) {
        return tools.ffprobe().map(ffprobe -> parseProperties(run(ffprobe, "-v", "error", "-select_streams", "v:0",
                        "-show_entries", "stream=width,height:format=duration",
                        "-of", "default=noprint_wrappers=1", video.getPath())))
                .orElse(Map.of());
    }

    private boolean isOnlyInCloud(File file) {
        return run(tools.stat(), "-f", "%Sf", file.getPath()).contains("dataless");
    }

    private static Optional<LocalDateTime> readCreationTime(File file) {
        try {
            var created = Files.readAttributes(file.toPath(), BasicFileAttributes.class).creationTime();
            return Optional.of(LocalDateTime.ofInstant(created.toInstant(), ZoneId.systemDefault()));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private static String run(String... command) {
        return CommandRunner.run(TIMEOUT, command).map(it -> new String(it, StandardCharsets.UTF_8)).orElse("");
    }

    /** Reads lines like "name = value" and "name=value". */
    static Map<String, String> parseProperties(String output) {
        var properties = new HashMap<String, String>();
        output.lines().forEach(line -> {
            int separator = line.indexOf('=');
            if (separator > 0) {
                properties.putIfAbsent(line.substring(0, separator).strip(), line.substring(separator + 1).strip());
            }
        });
        return properties;
    }

    static Optional<LocalDateTime> parseDate(String text) {
        try {
            return Optional.of(OffsetDateTime.parse(text, SPOTLIGHT_DATE)
                    .atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());
        } catch (DateTimeParseException e) {
            return Optional.empty(); // "(null)": never opened, or on a volume Spotlight doesn't index
        }
    }

    static Optional<Dimensions> parseDimensions(String width, String height) {
        try {
            if (width == null || height == null) return Optional.empty();
            return Optional.of(new Dimensions(Integer.parseInt(width), Integer.parseInt(height)));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    static Optional<Duration> parseDuration(String seconds) {
        try {
            return seconds == null ? Optional.empty()
                    : Optional.of(Duration.ofMillis(Math.round(Double.parseDouble(seconds) * 1000)));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    static Optional<String> findTool(List<String> folders, String name) {
        return folders.stream().map(folder -> folder + "/" + name)
                .filter(path -> Files.isExecutable(Path.of(path))).findFirst();
    }
}
