package com.github.ogaemma.vidmate.model;

import java.io.File;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;

/**
 * A file or folder as shown in the lists: a snapshot, so displaying it never touches the disk.
 *
 * @param sortKey    orders items by name; see {@link NaturalSortKey}
 * @param fromSearch true for a deep search hit, which can come from anywhere on the searched volumes
 */
public record FileItem(File file, String name, String sortKey, boolean directory, long sizeBytes,
                       LocalDateTime modified, boolean fromSearch) {

    public static final Comparator<FileItem> BY_NAME = Comparator.comparing(FileItem::sortKey);

    /** Keeps folders below the files; combine it with an order within the two groups. */
    public static final Comparator<FileItem> FILES_FIRST = Comparator.comparing(FileItem::directory);

    private static final Set<String> VIDEO_EXTENSIONS = Set.of(
            "mp4", "mkv", "mov", "avi", "wmv", "flv", "webm", "m4v", "mpg", "mpeg", "ts", "3gp", "vob");

    private static final Set<String> IMAGE_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "tif", "tiff", "avif", "svg");

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String[] SIZE_UNITS = {"KB", "MB", "GB", "TB"};

    public FileItem(File file, boolean directory, long sizeBytes, LocalDateTime modified, boolean fromSearch) {
        this(file, file.getName(), NaturalSortKey.of(file.getName()), directory, sizeBytes, modified, fromSearch);
    }

    /** Reads the file's attributes from disk. */
    public static FileItem of(File file, boolean fromSearch) {
        var directory = file.isDirectory();
        var modified = LocalDateTime.ofInstant(Instant.ofEpochMilli(file.lastModified()), ZoneId.systemDefault());
        return new FileItem(file.getAbsoluteFile(), directory, directory ? 0L : file.length(), modified, fromSearch);
    }

    public String path() {
        return file.getPath();
    }

    /** Lower-case extension without the dot, or "" for folders and files without one. */
    public String extension() {
        return directory ? "" : extensionOf(name);
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 && dot < name.length() - 1 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    /** Tells by the name alone, without reading anything from disk. */
    public static boolean isVideo(File file) {
        return VIDEO_EXTENSIONS.contains(extensionOf(file.getName()));
    }

    public boolean isVideo() {
        return VIDEO_EXTENSIONS.contains(extension());
    }

    public boolean isImage() {
        return IMAGE_EXTENSIONS.contains(extension());
    }

    public String typeLabel() {
        if (directory) return "Folder";
        var extension = extension();
        return extension.isEmpty() ? "File" : extension.toUpperCase(Locale.ROOT);
    }

    public String sizeLabel() {
        return directory ? "Folder" : formatBytes(sizeBytes);
    }

    public String modifiedLabel() {
        return modified.format(DATE_FORMAT);
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double value = bytes;
        int unit = -1;
        while (value >= 1024 && unit < SIZE_UNITS.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format(value >= 100 ? "%.0f %s" : "%.1f %s", value, SIZE_UNITS[unit]);
    }
}
