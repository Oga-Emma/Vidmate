package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.DirectoryListing;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.SearchRequest;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Finds files by name. Every method blocks on the disk, so call them off the JavaFX thread.
 * Names match regardless of case, and "my movie" also finds "My.Movie". Dot-files are ignored.
 */
public class FileSearchService {

    /** Everything directly inside the folder. */
    public DirectoryListing list(File directory) {
        return listMatching(List.of(directory), "", false, () -> false);
    }

    /** What is directly inside the folders and matches the query; an empty query matches everything. */
    public DirectoryListing listMatching(List<File> directories, String query, boolean videosOnly,
                                         BooleanSupplier cancelled) {
        var normalizedQuery = normalize(query);
        var items = new ArrayList<FileItem>();
        var unreadable = new ArrayList<File>();

        for (File directory : directories) {
            File[] children = directory.listFiles();
            if (children == null) {
                unreadable.add(directory);
                continue;
            }
            for (File file : children) {
                if (cancelled.getAsBoolean()) return new DirectoryListing(items, unreadable);
                if (isHidden(file) || !matches(file, normalizedQuery)) continue;

                var item = FileItem.of(file, false);
                if (isWanted(item, videosOnly)) items.add(item);
            }
        }
        return new DirectoryListing(items, unreadable);
    }

    /** Walks every subfolder of the request's roots, reporting hits as they are found. */
    public void searchDeep(SearchRequest request, Consumer<FileItem> onHit, BooleanSupplier cancelled) {
        var query = normalize(request.query());
        for (File root : request.roots()) {
            new Walk(query, request.videosOnly(), foldersToSkip(root), onHit, cancelled).visit(root);
        }
    }

    private record Walk(String query, boolean videosOnly, Set<File> skip,
                        Consumer<FileItem> onHit, BooleanSupplier cancelled) {

        void visit(File directory) {
            File[] children = directory.listFiles();
            if (children == null) return; // unreadable or unmounted: carry on with the rest

            for (File file : children) {
                if (cancelled.getAsBoolean()) return;
                if (isHidden(file) || skip.contains(file)) continue;

                if (matches(file, query)) {
                    var item = FileItem.of(file, true);
                    if (isWanted(item, videosOnly)) onHit.accept(item);
                    continue; // a matching folder stands for everything inside it
                }

                // Links are not followed: they can loop or lead to another volume.
                if (file.isDirectory() && !Files.isSymbolicLink(file.toPath())) {
                    visit(file);
                }
            }
        }
    }

    /**
     * The startup disk also exposes every other volume (and itself again) under these folders,
     * so walking them would search unchecked volumes and report files twice.
     */
    private static Set<File> foldersToSkip(File root) {
        try {
            if (root.getCanonicalPath().equals("/")) {
                return Set.of(new File(root, "Volumes"), new File(root, "System/Volumes"));
            }
        } catch (IOException e) {
            // An unresolvable root is unreadable too, so there is nothing to skip.
        }
        return Set.of();
    }

    private static boolean isHidden(File file) {
        return file.getName().startsWith(".");
    }

    private static boolean matches(File file, String normalizedQuery) {
        return normalize(file.getName()).contains(normalizedQuery);
    }

    /** "Videos only" still lists matching folders, as those usually hold the video being looked for. */
    private static boolean isWanted(FileItem item, boolean videosOnly) {
        return !videosOnly || item.isVideo() || item.directory();
    }

    private static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT).replace(" ", ".");
    }
}
