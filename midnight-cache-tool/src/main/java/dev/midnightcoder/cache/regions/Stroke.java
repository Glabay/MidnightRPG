package dev.midnightcoder.cache.regions;

import java.util.ArrayList;
import java.util.List;

/**
 * The tiles one use of a tool changed on one map, so it can be taken back and done again.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class Stroke {
    private record Change(Cell cell, int before, int after) {
    }

    private final MapLayer layer;
    private final List<Change> changes = new ArrayList<>();

    public Stroke(MapLayer layer) {
        this.layer = layer;
    }

    /** Paints the tile, if it is on the map and isn't that colour already. */
    public void paint(Cell cell, int argb) {
        if (!layer.contains(cell) || layer.get(cell) == argb) {
            return;
        }
        changes.add(new Change(cell, layer.get(cell), argb));
        layer.set(cell, argb);
    }

    public boolean isEmpty() {
        return changes.isEmpty();
    }

    void undo() {
        for (var i = changes.size() - 1; i >= 0; i--) {
            layer.set(changes.get(i).cell(), changes.get(i).before());
        }
    }

    void redo() {
        changes.forEach(change -> layer.set(change.cell(), change.after()));
    }
}
