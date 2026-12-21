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
}
