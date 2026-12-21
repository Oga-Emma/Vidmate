package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.FileFacts;
import com.github.ogaemma.vidmate.model.FileFacts.Dimensions;
import com.github.ogaemma.vidmate.model.FileItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewServiceTest {

    /** A tool that succeeds without printing anything. */
    private static final String NOTHING = "/usr/bin/true";

    @TempDir
    Path folder;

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
    void factsOfAVideoComeFromFfprobe() throws IOException {
        var facts = service(
                tool("mdls", "echo 'kMDItemLastUsedDate = 2026-12-21 18:52:45 +0000'; echo 'kMDItemPixelWidth = 1'"),
                Optional.empty(), Optional.of(tool("ffprobe", "echo width=1280; echo height=720; echo duration=12.0")))
                .readFacts(item("film.mkv"));

        assertTrue(facts.created().isPresent());
        assertTrue(facts.lastOpened().isPresent());
        assertEquals(Optional.of(new Dimensions(1280, 720)), facts.dimensions());
        assertEquals(Optional.of(Duration.ofSeconds(12)), facts.duration());
    }

    @Test
    void withoutFfprobeFactsComeFromSpotlight() throws IOException {
        var mdls = tool("mdls", "echo 'kMDItemPixelWidth = 640'; echo 'kMDItemPixelHeight = 480';"
                + "echo 'kMDItemDurationSeconds = 60.5'");

        var facts = service(mdls, Optional.empty(), Optional.empty()).readFacts(item("film.mp4"));

        assertEquals(Optional.of(new Dimensions(640, 480)), facts.dimensions());
        assertEquals(Optional.of(Duration.ofMillis(60_500)), facts.duration());
        assertTrue(facts.lastOpened().isEmpty());
    }

    @Test
    void missingFileHasNoFacts() throws IOException {
        var gone = FileItem.of(folder.resolve("gone.txt").toFile(), false);

        assertEquals(FileFacts.UNKNOWN, service(tool("mdls", "exit 1"), Optional.empty(), Optional.empty())
                .readFacts(gone));
    }

    @Test
    void folderOnlyHasACreationDateAndNoThumbnail() throws IOException {
        var service = service(tool("mdls", "echo 'kMDItemPixelWidth = 1'; echo 'kMDItemPixelHeight = 1'"),
                Optional.empty(), Optional.empty());
        var item = FileItem.of(folder.toFile(), false);

        var facts = service.readFacts(item);

        assertTrue(facts.created().isPresent());
        assertTrue(facts.dimensions().isEmpty());
        assertTrue(service.createThumbnail(item, facts).isEmpty());
    }

    @Test
    void thumbnailOfAVideoIsAFrameATenthOfTheWayIn() throws IOException {
        var ffmpeg = tool("ffmpeg", "echo \"$@\"");
        var facts = new FileFacts(Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(Duration.ofSeconds(600)));

        var arguments = new String(service(NOTHING, Optional.of(ffmpeg), Optional.empty())
                .createThumbnail(item("film.mkv"), facts).orElseThrow());

        assertTrue(arguments.contains("-ss 60 "), arguments);
    }

    @Test
    void quickLookStepsInWhenFfmpegGivesNoFrameOrIsMissing() throws IOException {
        var service = service(NOTHING, Optional.of(tool("ffmpeg", "exit 0")), Optional.empty());
        var withoutFfmpeg = service(NOTHING, Optional.empty(), Optional.empty());

        assertEquals("picture\n", new String(
                service.createThumbnail(item("film.mkv"), FileFacts.UNKNOWN).orElseThrow()));
        assertEquals("picture\n", new String(
                withoutFfmpeg.createThumbnail(item("film.mp4"), FileFacts.UNKNOWN).orElseThrow()));
    }

    @Test
    void unknownFileHasNoThumbnail() throws IOException {
        var tools = new PreviewService.Tools(NOTHING, NOTHING, tool("quicklook", "exit 0"),
                Optional.empty(), Optional.empty());

        assertTrue(new PreviewService(tools).createThumbnail(item("blob.xyz"), FileFacts.UNKNOWN).isEmpty());
    }

    @Test
    void filesOnlyInTheCloudAreNotRead() throws IOException {
        var touched = folder.resolve("touched");
        var touch = tool("touch", "touch '" + touched + "'");
        var tools = new PreviewService.Tools(NOTHING, tool("stat", "echo compressed,dataless"), touch,
                Optional.of(touch), Optional.of(touch));
        var service = new PreviewService(tools);
        var item = item("film.mkv");

        assertTrue(service.readFacts(item).duration().isEmpty());
        assertTrue(service.createThumbnail(item, FileFacts.UNKNOWN).isEmpty());
        assertFalse(Files.exists(touched));
    }

    @Test
    void interruptedThumbnailDoesNotGoOnToQuickLook() throws IOException {
        var service = service(NOTHING, Optional.of(tool("ffmpeg", "sleep 30")), Optional.empty());
        var item = item("film.mkv");

        Thread.currentThread().interrupt();

        assertTrue(service.createThumbnail(item, FileFacts.UNKNOWN).isEmpty());
        assertTrue(Thread.interrupted());
    }

    @Test
    void thumbnailOfAFileWithAnUnusableNameIsEmpty() throws IOException {
        var quickLook = tool("quicklook", "mkdir -p \"$5/sub/dir\"; mkdir \"$5/film.txt.png\"");
        var tools = new PreviewService.Tools(NOTHING, NOTHING, quickLook, Optional.empty(), Optional.empty());

        assertTrue(new PreviewService(tools).createThumbnail(item("film.txt"), FileFacts.UNKNOWN).isEmpty());
    }

    @Test
    void toolsAreLookedUpInOrder() throws IOException {
        var ffmpeg = tool("ffmpeg", "exit 0");
        var folders = List.of(folder.resolve("nowhere").toString(), folder.toString());

        assertEquals(Optional.of(ffmpeg), PreviewService.findTool(folders, "ffmpeg"));
        assertEquals(Optional.empty(), PreviewService.findTool(folders, "ffprobe"));
    }

    @Test
    void realToolsReadATextFile() throws IOException {
        assertTrue(new PreviewService().readFacts(item("notes.txt")).created().isPresent());
    }

    @Test
    void incompleteToolOutputIsIgnored() {
        assertEquals(Map.of("width", "1"), PreviewService.parseProperties("no separator\n= no name\nwidth=1"));
        assertEquals(Optional.empty(), PreviewService.parseDimensions("1", null));
    }

    private PreviewService service(String mdls, Optional<String> ffmpeg, Optional<String> ffprobe) throws IOException {
        // Called as: -t -s <size> -o <folder> <file>
        var quickLook = tool("quicklook", "echo picture > \"$5/$(basename \"$6\").png\"");
        return new PreviewService(new PreviewService.Tools(mdls, NOTHING, quickLook, ffmpeg, ffprobe));
    }

    private FileItem item(String name) throws IOException {
        var file = folder.resolve(name);
        Files.writeString(file, "content");
        return FileItem.of(file.toFile(), false);
    }

    /** A stand-in for a command line tool. */
    private String tool(String name, String script) throws IOException {
        var file = folder.resolve(name);
        Files.writeString(file, "#!/bin/sh\n" + script + "\n");
        assertTrue(file.toFile().setExecutable(true));
        return file.toString();
    }
}
