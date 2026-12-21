package com.github.ogaemma.vidmate.service;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;

/** Hands files over to the operating system. */
public class DesktopService {

    private static final Logger LOG = System.getLogger(DesktopService.class.getName());

    /** Opens the file in its default application. Can block, so call it off the JavaFX thread. */
    public void open(File file) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file);
            }
        } catch (IOException | IllegalArgumentException e) { // the latter when the file is gone
            LOG.log(Level.ERROR, "Could not open " + file, e);
        }
    }

    /** Shows the file selected in Finder. */
    public void revealInFinder(File file) {
        try {
            new ProcessBuilder("open", "-R", file.getAbsolutePath()).start();
        } catch (IOException e) {
            LOG.log(Level.ERROR, "Could not show in Finder: " + file, e);
        }
    }
}
