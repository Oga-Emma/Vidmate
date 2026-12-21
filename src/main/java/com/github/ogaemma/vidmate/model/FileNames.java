package com.github.ogaemma.vidmate.model;

import java.io.File;
import java.util.List;

/** How folders are named in the interface. */
public final class FileNames {

    private FileNames() {
    }

    /** The folder's name, or its path for the file system root, which has no name. */
    public static String of(File file) {
        return file.getName().isEmpty() ? file.getPath() : file.getName();
    }

    /** A short description of a set of folders to search, such as "Movies" or "3 volumes". */
    public static String describe(List<File> directories) {
        return switch (directories.size()) {
            case 0 -> "nothing";
            case 1 -> of(directories.getFirst());
            default -> directories.size() + " volumes";
        };
    }
}
