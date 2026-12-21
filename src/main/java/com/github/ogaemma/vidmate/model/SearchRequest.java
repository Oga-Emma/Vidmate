package com.github.ogaemma.vidmate.model;

import java.io.File;
import java.util.List;

/**
 * One search, as set up with the options next to the search box.
 *
 * @param roots where to look
 * @param deep  true to walk every subfolder of the roots, false for only what is directly inside them
 */
public record SearchRequest(String query, List<File> roots, boolean deep, boolean videosOnly) {
}
