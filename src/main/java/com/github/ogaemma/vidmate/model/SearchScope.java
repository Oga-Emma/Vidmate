package com.github.ogaemma.vidmate.model;

import java.io.File;
import java.util.List;

/**
 * What there is to search. Deep search prefers the checked volumes and a normal search the open folder,
 * but each falls back on the other, so searching works as soon as anything is checked or open.
 *
 * @param checked the volumes checked for deep search
 * @param open    the folder(s) being viewed
 */
public record SearchScope(List<File> checked, List<File> open) {

    public List<File> rootsFor(boolean deep) {
        var preferred = deep ? checked : open;
        var fallback = deep ? open : checked;
        return preferred.isEmpty() ? fallback : preferred;
    }

    public boolean isEmpty() {
        return checked.isEmpty() && open.isEmpty();
    }
}
