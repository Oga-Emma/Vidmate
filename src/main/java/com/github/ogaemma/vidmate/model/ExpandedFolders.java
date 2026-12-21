package com.github.ogaemma.vidmate.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which rows of a list show the contents of a folder above them. The list itself stays flat; this knows how its
 * rows belong together. Tells rows apart by identity, as the same file can be listed twice.
 */
public class ExpandedFolders {

    private final Map<FileItem, List<FileItem>> contents = new IdentityHashMap<>();
    private final Map<FileItem, FileItem> parents = new IdentityHashMap<>();

    public boolean contains(FileItem folder) {
        return contents.containsKey(folder);
    }

    public void add(FileItem folder, List<FileItem> children) {
        contents.put(folder, List.copyOf(children));
        for (var child : children) parents.put(child, folder);
    }

    /** Collapses the folder and the ones inside it, and returns all rows that were below it. */
    public List<FileItem> remove(FileItem folder) {
        var removed = new ArrayList<FileItem>();
        for (var child : contents.getOrDefault(folder, List.of())) {
            removed.add(child);
            removed.addAll(remove(child));
            parents.remove(child);
        }
        contents.remove(folder);
        return removed;
    }

    public void clear() {
        contents.clear();
        parents.clear();
    }

    /** The folder whose contents the row is part of, or null for a row that is there by itself. */
    public FileItem parentOf(FileItem item) {
        return parents.get(item);
    }

    /** The row that is there by itself and shows, directly or not, the given one. */
    public FileItem rootOf(FileItem item) {
        var root = item;
        while (parents.containsKey(root)) root = parents.get(root);
        return root;
    }

    /** How many folders the row is inside of. */
    public int depthOf(FileItem item) {
        int depth = 0;
        for (var it = parents.get(item); it != null; it = parents.get(it)) depth++;
        return depth;
    }

    /** How many rows are there only because a folder is expanded. */
    public int nestedCount() {
        return parents.size();
    }

    /** Sorts the rows, keeping the contents of every expanded folder right below it. */
    public void sort(List<FileItem> rows, Comparator<FileItem> order) {
        if (parents.isEmpty()) {
            rows.sort(order);
            return;
        }
        var topLevel = new ArrayList<FileItem>(rows.size());
        for (var row : rows) {
            if (!parents.containsKey(row)) topLevel.add(row);
        }
        var positions = new IdentityHashMap<FileItem, Integer>(rows.size());
        assignPositions(topLevel, order, positions);
        rows.sort(Comparator.comparing(positions::get));
    }

    private void assignPositions(List<FileItem> siblings, Comparator<FileItem> order,
                                 Map<FileItem, Integer> positions) {
        var sorted = new ArrayList<>(siblings);
        sorted.sort(order);
        for (var item : sorted) {
            positions.put(item, positions.size());
            var children = contents.get(item);
            if (children != null) assignPositions(children, order, positions);
        }
    }
}
