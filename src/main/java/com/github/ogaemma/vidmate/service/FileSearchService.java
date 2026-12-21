package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.DirectoryListing;
import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.SearchRequest;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Finds files by name. Every method blocks on the disk, so call them off the JavaFX thread.
 * Names match regardless of case, and "my movie" also finds "My.Movie". Dot-files are ignored.
 */
public class FileSearchService {

    /** A matching folder with fewer videos than this is replaced by those videos when searching for videos. */
    private static final int VIDEOS_WORTH_A_FOLDER = 5;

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

        try (var reader = new FolderReader()) {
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
                    if (videosOnly) {
                        items.addAll(videoHits(item, reader, foldersToSkip(directory), cancelled));
                    } else {
                        items.add(item);
                    }
                }
            }
        }
        items.sort(FileItem.FILES_FIRST.thenComparing(FileItem.BY_NAME));
        return new DirectoryListing(items, unreadable);
    }

    /**
     * Walks every subfolder of the request's roots, reporting hits as they are found.
     *
     * @return how many folders were left out because they could not be read
     */
    public int searchDeep(SearchRequest request, SearchListener listener, BooleanSupplier cancelled) {
        try (var reader = new FolderReader()) {
            var walk = new Walk(reader, normalize(request.query()), request.videosOnly(), listener, cancelled);
            for (File root : request.roots()) {
                walk.visit(root, foldersToSkip(root), 1.0 / request.roots().size());
            }
            return walk.unreadable;
        }
    }

    private static final class Walk {
        private final FolderReader reader;
        private final String query;
        private final boolean videosOnly;
        private final SearchListener listener;
        private final BooleanSupplier cancelled;
        private double done;
        private int unreadable;

        Walk(FolderReader reader, String query, boolean videosOnly,
             SearchListener listener, BooleanSupplier cancelled) {
            this.reader = reader;
            this.query = query;
            this.videosOnly = videosOnly;
            this.listener = listener;
            this.cancelled = cancelled;
        }

        /** @param share the part of the whole search that this folder stands for */
        void visit(File directory, Set<File> skip, double share) {
            listener.onProgress(Math.min(done, 1), directory);

            var subfolders = searchDirectlyIn(directory, skip);
            if (subfolders.isEmpty()) done += share;
            for (File subfolder : subfolders) {
                if (cancelled.getAsBoolean()) return;
                visit(subfolder, skip, share / subfolders.size());
            }
        }

        /** Reports the hits directly inside the folder and returns the subfolders left to search. */
        private List<File> searchDirectlyIn(File directory, Set<File> skip) {
            var subfolders = new ArrayList<File>();
            File[] children = reader.list(directory);
            if (children == null) { // no permission, unmounted or only in the cloud: carry on with the rest
                unreadable++;
                return subfolders;
            }

            for (File file : children) {
                if (cancelled.getAsBoolean()) break;
                if (isHidden(file) || skip.contains(file)) continue;

                if (matches(file, query)) {
                    var item = FileItem.of(file, true);
                    var hits = videosOnly ? videoHits(item, reader, skip, cancelled) : List.of(item);
                    hits.forEach(listener::onHit);
                    // A matching folder stands for everything inside it, so it isn't searched.
                } else if (file.isDirectory() && !Files.isSymbolicLink(file.toPath())) {
                    // Links are not followed: they can loop or lead to another volume.
                    subfolders.add(file);
                }
            }
            return subfolders;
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

    /**
     * What "Videos only" lists for something with a matching name: a video itself, and for a folder the videos
     * in it if there are only a few. Other folders are listed as they are, also those without any video.
     */
    private static List<FileItem> videoHits(FileItem item, FolderReader reader, Set<File> skip,
                                            BooleanSupplier cancelled) {
        if (!item.directory()) return item.isVideo() ? List.of(item) : List.of();

        var videos = fewVideosIn(item.file(), reader, skip, cancelled);
        return videos.isEmpty() ? List.of(item) : videos;
    }

    /** The videos in the folder and its subfolders, or none if there are many or not everything can be read. */
    private static List<FileItem> fewVideosIn(File folder, FolderReader reader, Set<File> skip,
                                              BooleanSupplier cancelled) {
        var videos = new ArrayList<FileItem>();
        var folders = new ArrayDeque<File>();
        folders.add(folder);
        while (!folders.isEmpty()) {
            var current = folders.remove();
            if (cancelled.getAsBoolean() || Files.isSymbolicLink(current.toPath())) return List.of();
            File[] children = reader.list(current);
            if (children == null) return List.of();

            for (File file : children) {
                if (isHidden(file) || skip.contains(file)) continue;
                if (file.isDirectory()) {
                    if (!Files.isSymbolicLink(file.toPath())) folders.add(file);
                } else if (FileItem.isVideo(file)) {
                    videos.add(FileItem.of(file, true));
                    if (videos.size() == VIDEOS_WORTH_A_FOLDER) return List.of();
                }
            }
        }
        return videos;
    }

    private static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT).replace(" ", ".");
    }
}
