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
    void videosOnlyKeepsVideosAndMatchingFolders() throws IOException {
        create("x/Inception/movie.mkv", "x/inception.txt", "x/inception trailer.mp4");

        assertEquals(Set.of("Inception", "inception trailer.mp4"), deep("inception", true));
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

        service.searchDeep(new SearchRequest("clip", roots, true, false), hits::add, () -> false);

        assertEquals(1, hits.size());
        assertTrue(hits.getFirst().fromSearch());
    }

    @Test
    void deepSearchStopsWhenCancelled() throws IOException {
        create("clip1.mkv", "clip2.mkv", "clip3.mkv");
        var hits = new ArrayList<FileItem>();

        service.searchDeep(new SearchRequest("clip", List.of(root.toFile()), true, false),
                hits::add, () -> !hits.isEmpty());

        assertEquals(1, hits.size());
    }

    @Test
    void listMatchingStaysAtTheTopLevel() throws IOException {
        create("movie.mkv", "movie.txt", "Movies/movie.mkv");
        var folders = List.of(root.toFile());

        assertEquals(Set.of("movie.mkv", "movie.txt", "Movies"),
                names(service.listMatching(folders, "movie", false, () -> false).items()));
        assertEquals(Set.of("movie.mkv", "Movies"),
                names(service.listMatching(folders, "movie", true, () -> false).items()));
    }

    @Test
    void listMatchingReportsUnreadableFolders() {
        var gone = new File(root.toFile(), "gone");

        assertEquals(List.of(gone), service.listMatching(List.of(gone), "", false, () -> false).unreadable());
    }

    private Set<String> deep(String query, boolean videosOnly) {
        return names(deepHits(query, videosOnly));
    }

    private List<FileItem> deepHits(String query, boolean videosOnly) {
        var hits = new ArrayList<FileItem>();
        service.searchDeep(new SearchRequest(query, List.of(root.toFile()), true, videosOnly), hits::add, () -> false);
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
}
