package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.Volume;
import com.github.ogaemma.vidmate.testing.FxTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumeServiceTest extends FxTest {

    @TempDir
    Path volumesFolder;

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

    @Test
    void refreshListsVisibleVolumesByNameAndTellsThemApart() throws IOException {
        for (var name : List.of("Usb", "internal", "Share", "Recovery", ".hidden")) {
            Files.createDirectory(volumesFolder.resolve(name));
        }
        Files.createFile(volumesFolder.resolve("a file"));
        var service = new VolumeService(volumesFolder, this::fakeMac);

        refresh(service, 3);

        assertEquals(List.of("internal", "Share", "Usb"), onFx(() -> names(service)));
        var volumes = onFx(() -> List.copyOf(service.volumes()));
        assertFalse(volumes.get(0).isExternal());
        assertFalse(volumes.get(0).isSearchEnabled());
        assertTrue(volumes.get(1).isExternal(), "network share");
        assertFalse(volumes.get(1).isSearchEnabled(), "network share");
        assertTrue(volumes.get(2).isExternal());
        assertEquals(List.of(volumesFolder.resolve("Usb").toFile()), onFx(service::searchRoots));
    }

    @Test
    void refreshKeepsWhatWasChecked() throws IOException {
        Files.createDirectory(volumesFolder.resolve("Usb"));
        var service = new VolumeService(volumesFolder, this::fakeMac);
        refresh(service, 1);
        var usb = onFx(() -> service.volumes().getFirst());
        runOnFx(() -> usb.searchEnabledProperty().set(false));

        Files.createDirectory(volumesFolder.resolve("Another"));
        refresh(service, 2);

        assertSame(usb, onFx(() -> service.volumes().getLast()));
        assertFalse(usb.isSearchEnabled());
    }

    @Test
    void unreadableVolumesFolderLeavesTheListAlone() throws Exception {
        Files.createDirectory(volumesFolder.resolve("Usb"));
        var service = new VolumeService(volumesFolder, this::fakeMac);
        refresh(service, 1);

        Files.delete(volumesFolder.resolve("Usb"));
        Files.delete(volumesFolder);
        service.refresh();
        Thread.sleep(300);

        assertEquals(List.of("Usb"), onFx(() -> names(service)));
        Files.createDirectory(volumesFolder); // for the clean-up by JUnit
    }

    @Test
    void findsTheVolumesOfThisMac() {
        var service = new VolumeService();

        service.refresh();

        waitUntil("the startup disk is listed", () -> service.volumes().stream().anyMatch(it -> !it.isExternal()));
    }

    private static void refresh(VolumeService service, int expectedVolumes) {
        service.refresh();
        waitUntil("volumes are listed", () -> service.volumes().size() == expectedVolumes);
    }

    private static List<String> names(VolumeService service) {
        return service.volumes().stream().map(Volume::getName).toList();
    }

    private Optional<String> fakeMac(List<String> command) {
        if (command.getFirst().endsWith("mount")) {
            return Optional.of("/dev/disk1 on " + volumesFolder.resolve("Recovery") + " (apfs, local, nobrowse)");
        }
        var volume = command.getLast();
        if (volume.endsWith("Share")) return Optional.empty();
        return Optional.of("<key>Internal</key>\n\t<" + volume.endsWith("internal") + "/>");
    }
}
