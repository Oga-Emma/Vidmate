package com.github.ogaemma.vidmate.service;

import com.github.ogaemma.vidmate.model.FileItem;

import java.io.File;

/** Follows a deep search. Called on the thread that runs the search. */
public interface SearchListener {

    void onHit(FileItem item);

    /**
     * Called when a folder is about to be read.
     *
     * @param fraction how far the search is, from 0 to 1. An estimate, as the number of folders isn't known
     *                 up front: each folder's share is split evenly over its subfolders. It never goes back.
     */
    void onProgress(double fraction, File folder);
}
