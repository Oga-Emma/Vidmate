package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.SearchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileSearchServiceTest {

    private final FileSearchService service = new FileSearchService();

    @TempDir
    Path root;

    @Test
    void deepSearchFindsMatchesInSubfoldersIgnoringCaseAndDots() throws IOException {
        create("My.Movie.mkv", "a/b/my movie 2.mp4", "a/other.mkv");

        assertEquals(Set.of("My.Movie.mkv", "my movie 2.mp4"), deep("MY movie", false));
    }

    @Test
    void deepSearchListsMatchingFolderWithoutItsContents() throws IOException {
        create("x/Inception/inception.mkv");

        assertEquals(Set.of("Inception"), deep("inception", false));
    }

    @Test
    void videosOnlyLeavesOutOtherMatchingFiles() throws IOException {
        create("x/inception.txt", "x/inception trailer.mp4");

        assertEquals(Set.of("inception trailer.mp4"), deep("inception", true));
    }

    @Test
    void matchingFolderWithFewerThanFiveVideosIsReplacedByThem() throws IOException {
        create("x/Inception/movie.mkv", "x/Inception/cover.jpg", "x/Inception/notes.txt",
                "x/Inception/extras/making of.mp4", "x/Inception/extras/.hidden.mp4", "x/Inception/cd/3.avi",
                "x/Inception/cd/4.avi");

        assertEquals(Set.of("movie.mkv", "making of.mp4", "3.avi", "4.avi"), deep("inception", true));
        assertEquals(Set.of("Inception"), deep("inception", false));
        assertTrue(deepHits("inception", true).stream().allMatch(FileItem::fromSearch));
    }

    @Test
    void matchingFolderWithFiveVideosStaysAFolder() throws IOException {
        create("Show/s1/1.mkv", "Show/s1/2.mkv", "Show/s1/3.mkv", "Show/s2/1.mkv", "Show/special.mkv");

        assertEquals(Set.of("Show"), deep("show", true));
        assertEquals(Set.of("Show"),
                names(service.listMatching(List.of(root.toFile()), "show", true, () -> false).items()));
    }

    @Test
    void matchingFolderWithoutVideosStaysAFolder() throws IOException {
        create("Holiday/photo.jpg");

        assertEquals(Set.of("Holiday"), deep("holiday", true));
    }

    @Test
    void matchingFolderThatCannotBeReadCompletelyStaysAFolder() throws IOException {
        create("Holiday/clip.mkv", "Holiday/locked/clip.mkv");
        var locked = root.resolve("Holiday/locked").toFile();
        assertTrue(locked.setReadable(false));
        try {
            assertEquals(Set.of("Holiday"), deep("holiday", true));
        } finally {
            assertTrue(locked.setReadable(true)); // for the clean-up by JUnit
        }
    }

    @Test
    @Timeout(10)
    void linksAreNotFollowedWhenLookingForVideosInAFolder() throws IOException {
        create("Holiday/clip.mkv", "other/a.mkv");
        Files.createSymbolicLink(root.resolve("Holiday/loop"), root);
        Files.createSymbolicLink(root.resolve("Holiday link"), root.resolve("other"));

        assertEquals(Set.of("clip.mkv", "Holiday link"), deep("holiday", true));
    }

    @Test
    void deepSearchIgnoresHiddenFilesAndFolders() throws IOException {
        create(".clip.mkv", ".hidden/clip.mkv");

        assertEquals(Set.of(), deep("clip", false));
    }

    @Test
    @Timeout(10)
    void deepSearchDoesNotFollowLinks() throws IOException {
        create("a/clip.mkv");
        Files.createSymbolicLink(root.resolve("a/loop"), root);

        assertEquals(List.of("clip.mkv"), deepHits("clip", false).stream().map(FileItem::name).toList());
    }

    @Test
    void deepSearchCarriesOnPastAMissingRoot() throws IOException {
        create("clip.mkv");
        var hits = new ArrayList<FileItem>();
        var roots = List.of(new File(root.toFile(), "gone"), root.toFile());

        int unreadable = service.searchDeep(
                new SearchRequest("clip", roots, true, false), collectInto(hits), () -> false);

        assertEquals(1, unreadable);
        assertEquals(1, hits.size());
        assertTrue(hits.getFirst().fromSearch());
    }

    @Test
    void deepSearchStopsWhenCancelled() throws IOException {
        create("clip1.mkv", "clip2.mkv", "clip3.mkv");
        var hits = new ArrayList<FileItem>();

        service.searchDeep(new SearchRequest("clip", List.of(root.toFile()), true, false),
                collectInto(hits), () -> !hits.isEmpty());

        assertEquals(1, hits.size());
    }

    @Test
    void listMatchingStaysAtTheTopLevel() throws IOException {
        create("movie.mkv", "movie.txt", "Movies/movie.mkv");
        var folders = List.of(root.toFile());

        assertEquals(Set.of("movie.mkv", "movie.txt", "Movies"),
                names(service.listMatching(folders, "movie", false, () -> false).items()));
        assertEquals(List.of("movie.mkv", "movie.mkv"), // the second one is from the folder
                service.listMatching(folders, "movie", true, () -> false).items().stream()
                        .map(FileItem::name).toList());
    }

    @Test
    void listShowsFilesBeforeFolders() throws IOException {
        create("a folder/x.mkv", "z.mkv", "B folder/x.mkv", "c.txt");

        assertEquals(List.of("c.txt", "z.mkv", "a folder", "B folder"),
                service.list(root.toFile()).items().stream().map(FileItem::name).toList());
    }

    @Test
    void listIsSortedByNameIgnoringCase() throws IOException {
        create("b.mkv", "A.mkv", "C.mkv");

        assertEquals(List.of("A.mkv", "b.mkv", "C.mkv"),
                service.list(root.toFile()).items().stream().map(FileItem::name).toList());
    }

    @Test
    void listMatchingReportsUnreadableFolders() {
        var gone = new File(root.toFile(), "gone");

        assertEquals(List.of(gone), service.listMatching(List.of(gone), "", false, () -> false).unreadable());
    }

    @Test
    void progressOnlyMovesForwardAndCoversEveryFolder() throws IOException {
        create("a/1/x.mkv", "a/2/x.mkv", "b/x.mkv", "c/1/2/3/x.mkv");
        var fractions = new ArrayList<Double>();
        var folders = new ArrayList<String>();

        service.searchDeep(new SearchRequest("none", List.of(root.toFile()), true, false), new SearchListener() {
            @Override
            public void onHit(FileItem item) {
            }

            @Override
            public void onProgress(double fraction, File folder) {
                fractions.add(fraction);
                folders.add(folder.getName());
            }
        }, () -> false);

        assertEquals(9, folders.size());
        assertEquals(fractions.stream().sorted().toList(), fractions);
        assertEquals(0, fractions.getFirst());
        assertTrue(fractions.getLast() < 1);
    }

    private static SearchListener collectInto(List<FileItem> hits) {
        return new SearchListener() {
            @Override
            public void onHit(FileItem item) {
                hits.add(item);
            }

            @Override
            public void onProgress(double fraction, File folder) {
            }
        };
    }

    private Set<String> deep(String query, boolean videosOnly) {
        return names(deepHits(query, videosOnly));
    }

    private List<FileItem> deepHits(String query, boolean videosOnly) {
        var hits = new ArrayList<FileItem>();
        service.searchDeep(new SearchRequest(query, List.of(root.toFile()), true, videosOnly), collectInto(hits), () -> false);
        return hits;
    }

    private static Set<String> names(List<FileItem> items) {
        return items.stream().map(FileItem::name).collect(Collectors.toSet());
    }

    private void create(String... paths) throws IOException {
        for (String path : paths) {
            var file = root.resolve(path);
            Files.createDirectories(file.getParent());
            Files.createFile(file);
        }
    }

    @Test
    void searchingTheStartupDiskSkipsTheFoldersThatShowItAgain() {
        // A link to "/" is what macOS puts in /Volumes for the startup disk.
        var visited = new ArrayList<String>();
        var listener = new SearchListener() {
            @Override
            public void onHit(FileItem item) {
            }

            @Override
            public void onProgress(double fraction, File folder) {
                visited.add(folder.getPath());
            }
        };

        // Stops after the first subfolder, as this is the real disk.
        service.searchDeep(new SearchRequest("no such name", List.of(new File("/")), true, false),
                listener, () -> visited.size() > 1);

        assertEquals("/", visited.getFirst());
        assertTrue(visited.stream().noneMatch(path -> path.startsWith("/Volumes")));
    }

    @Test
    void listMatchingStopsWhenCancelled() throws IOException {
        create("a.mkv", "b.mkv");

        assertEquals(List.of(), service.listMatching(List.of(root.toFile()), "", false, () -> true).items());
    }

    @Test
    void listIgnoresHiddenFilesAndOnesThatDoNotMatch() throws IOException {
        create(".hidden", "clip.mkv", "other.mkv");

        assertEquals(Set.of("clip.mkv"),
                names(service.listMatching(List.of(root.toFile()), "clip", false, () -> false).items()));
    }

    @Test
    void videosOnlySkipsOtherMatchingFilesInAFolder() throws IOException {
        create("clip.txt");

        assertEquals(List.of(),
                service.listMatching(List.of(root.toFile()), "clip", true, () -> false).items());
    }

    @Test
    void rootWithAnImpossiblePathIsUnreadable() {
        var impossible = new File("bad\0path");

        assertEquals(1, service.searchDeep(new SearchRequest("x", List.of(impossible), true, false),
                collectInto(new ArrayList<>()), () -> false));
    }
}
