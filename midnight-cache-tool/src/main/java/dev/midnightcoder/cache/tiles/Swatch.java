package dev.midnightcoder.cache.tiles;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

/**
 * The tiles you keep at hand for painting regions, kept in your own settings on this computer, not in the cache.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class Swatch {
    private static final String KEY = "swatch.tiles";

    private final Preferences settings;

    public Swatch(Preferences settings) {
        this.settings = settings;
    }

    /** @return the swatch kept for the person using this computer */
    public static Swatch forUser() {
        return new Swatch(Preferences.userNodeForPackage(Swatch.class));
    }

    /** @return the pinned tiles' ids, in the order they were pinned */
    public List<Integer> pinned() {
        var saved = settings.get(KEY, "");
        if (saved.isBlank()) {
            return List.of();
        }
        try {
            return Arrays.stream(saved.split(",")).map(String::strip).map(Integer::valueOf).toList();
        }
        catch (NumberFormatException e) {
            return List.of();
        }
    }

    public boolean contains(int tileId) {
        return pinned().contains(tileId);
    }

    public void pin(int tileId) {
        if (!contains(tileId)) {
            var tiles = new ArrayList<>(pinned());
            tiles.add(tileId);
            keep(tiles);
        }
    }

    public void unpin(int tileId) {
        var tiles = new ArrayList<>(pinned());
        tiles.remove(Integer.valueOf(tileId));
        keep(tiles);
    }

    private void keep(List<Integer> tiles) {
        settings.put(KEY, tiles.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }
}
