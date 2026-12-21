package com.github.ogaemma.vidmate.view;

import com.github.ogaemma.vidmate.model.FileItem;

/** What the user can do with a file in the table. */
public interface FileActions {

    void open(FileItem item);

    void openInNewTab(FileItem item);

    void revealInFinder(FileItem item);

    void openEnclosingFolder(FileItem item);
}
