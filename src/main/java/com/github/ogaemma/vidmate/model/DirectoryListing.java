package com.github.ogaemma.vidmate.model;

import java.io.File;
import java.util.List;

/** What was found directly inside some folders, and which of those folders could not be read. */
public record DirectoryListing(List<FileItem> items, List<File> unreadable) {
}
