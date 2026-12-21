package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.SearchRequest;

import java.io.File;

/** Lets the content of a tab open other tabs. */
interface TabNavigator {

    /** Opens the folder, or the folder a file is in. */
    void openInNewTab(File file);

    void searchInNewTab(SearchRequest request);
}
