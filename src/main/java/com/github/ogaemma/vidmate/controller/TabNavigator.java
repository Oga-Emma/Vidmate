package com.github.ogaemma.vidmate.controller;

import com.github.ogaemma.vidmate.model.FileItem;
import com.github.ogaemma.vidmate.model.SearchRequest;

/** Lets the content of a tab open other tabs. */
interface TabNavigator {

    /** Opens the folder, or the folder a file is in. */
    void openInNewTab(FileItem item);

    void searchInNewTab(SearchRequest request);
}
