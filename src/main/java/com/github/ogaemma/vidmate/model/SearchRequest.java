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

    public SearchRequest {
        query = query.strip();
        roots = List.copyOf(roots);
    }

    /** Where and how it searches, such as "Deep search in Movies, videos only". */
    public String description() {
        return (deep ? "Deep search in " : "Top level of ") + FileNames.describe(roots)
                + (videosOnly ? ", videos only" : "");
    }
}
