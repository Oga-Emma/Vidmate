package com.github.ogaemma.vidmate.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumeTest {

    @TempDir
    File root;

    @Test
    void internalVolumeIsSearchedAndOpenedAtUsers() {
        var users = new File(root, "Users");
        assertTrue(users.mkdir());

        var volume = new Volume(root, false, false);

        assertEquals(users, volume.getSearchRoot());
        assertEquals(users, volume.getBrowseRoot()); // this user's home is not on it
    }

    @Test
    void internalVolumeWithoutUsersIsUsedFromTheTop() {
        var volume = new Volume(root, false, false);

        assertEquals(root, volume.getSearchRoot());
        assertEquals(root, volume.getBrowseRoot());
    }

    @Test
    void externalVolumeIsUsedFromTheTopEvenWithUsers() {
        assertTrue(new File(root, "Users").mkdir());

        var volume = new Volume(root, true, true);

        assertEquals(root, volume.getSearchRoot());
        assertEquals(root, volume.getBrowseRoot());
    }

    @Test
    void startupDiskOpensAtTheHomeFolder() {
        var startupDisk = new Volume(new File("/"), false, false);
        var home = new File(System.getProperty("user.home"));

        assertEquals(home, new File(startupDisk.getSearchRoot(), home.getName()));
        assertEquals(home, startupDisk.getBrowseRoot());
    }

    @Test
    void sameNamedHomeOnAnotherDiskIsNotOpened() {
        var users = new File(root, "Users");
        assertTrue(new File(users, new File(System.getProperty("user.home")).getName()).mkdirs());

        assertEquals(users, new Volume(root, false, false).getBrowseRoot());
    }

    @Test
    void spaceIsTakenOverFromARescan() {
        var empty = new Volume(new File(root, "gone"), true, true);
        assertEquals(0, empty.getTotalSpace());

        var rescanned = new Volume(root, true, true);
        empty.updateSpaceFrom(rescanned);

        assertEquals(rescanned.getTotalSpace(), empty.getTotalSpace());
        assertEquals(rescanned.getFreeSpace(), empty.getFreeSpace());
    }

    @Test
    void searchCanBeTurnedOff() {
        var volume = new Volume(root, true, true);
        assertTrue(volume.isSearchEnabled());

        volume.searchEnabledProperty().set(false);

        assertEquals(false, volume.isSearchEnabled());
        assertEquals(root, volume.getRoot());
        assertEquals(root.getName(), volume.getName());
        assertTrue(volume.isExternal());
    }
}
