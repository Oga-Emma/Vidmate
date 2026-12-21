package com.github.ogaemma.vidmate.model;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/** A mounted volume, and whether deep search should include it. */
public class Volume {
    private final File root;
    private final boolean external;
    private final File searchRoot;
    private final File browseRoot;
    private final BooleanProperty searchEnabled;
    private long totalSpace;
    private long freeSpace;

    /**
     * Reads from the disk, so create it off the JavaFX thread.
     *
     * @param searchByDefault whether deep search includes it until the user says otherwise
     */
    public Volume(File root, boolean external, boolean searchByDefault) {
        this.root = root;
        this.external = external;
        this.searchEnabled = new SimpleBooleanProperty(searchByDefault);
        this.searchRoot = findSearchRoot();
        this.browseRoot = findBrowseRoot();
        this.totalSpace = root.getTotalSpace();
        this.freeSpace = root.getUsableSpace();
    }

    /** Takes over the capacity figures of a newer scan of the same volume. */
    public void updateSpaceFrom(Volume rescanned) {
        totalSpace = rescanned.totalSpace;
        freeSpace = rescanned.freeSpace;
    }

    public File getRoot() {
        return root;
    }

    public String getName() {
        return FileNames.of(root);
    }

    public boolean isExternal() {
        return external;
    }

    /** What deep search walks: only Users on an internal disk that has it, as the rest is system files. */
    public File getSearchRoot() {
        return searchRoot;
    }

    /** Where clicking the volume leads: the user's home folder if it is on this disk, else the search root. */
    public File getBrowseRoot() {
        return browseRoot;
    }

    public long getTotalSpace() {
        return totalSpace;
    }

    public long getFreeSpace() {
        return freeSpace;
    }

    public boolean isSearchEnabled() {
        return searchEnabled.get();
    }

    public BooleanProperty searchEnabledProperty() {
        return searchEnabled;
    }

    private File findSearchRoot() {
        var users = new File(root, "Users");
        return !external && users.isDirectory() ? users : root;
    }

    private File findBrowseRoot() {
        if (searchRoot.equals(root)) return root;

        var home = new File(System.getProperty("user.home"));
        var homeHere = new File(searchRoot, home.getName());
        try {
            // Another internal disk may hold a same-named folder that is not this user's home.
            return Files.isSameFile(homeHere.toPath(), home.toPath()) ? homeHere : searchRoot;
        } catch (IOException e) {
            return searchRoot; // home is not on this disk
        }
    }
}
