package com.github.ogaemma.vidmate.service;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VolumeServiceTest {

    @Test
    void onlyNobrowseMountPointsAreHidden() {
        var mountOutput = """
                /dev/disk3s1s1 on / (apfs, sealed, local, read-only, journaled)
                /dev/disk3s3 on /Volumes/Recovery (apfs, local, journaled, nobrowse)
                /dev/disk4s1 on /Volumes/My Films (2024) (exfat, local, nodev)
                //user@nas/media on /Volumes/media (smbfs, nodev, nosuid)
                map auto_home on /System/Volumes/Data/home (autofs, automounted, nobrowse)
                """;

        assertEquals(Set.of("/Volumes/Recovery", "/System/Volumes/Data/home"),
                VolumeService.parseHiddenMountPoints(mountOutput));
    }
}
