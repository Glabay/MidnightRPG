package dev.midnightcoder.cache.regions;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * What was painted on a region, newest first, so it can be undone and redone.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class EditHistory {
    static final int LIMIT = 200;

    private final Deque<Stroke> done = new ArrayDeque<>();
    private final Deque<Stroke> undone = new ArrayDeque<>();

    /** Keeps a stroke that changed something; anything undone can no longer be redone. */
    public void record(Stroke stroke) {
        if (stroke.isEmpty()) {
            return;
        }
        done.push(stroke);
        if (done.size() > LIMIT) {
            done.removeLast();
        }
        undone.clear();
    }

    /** @return whether there was a stroke to undo */
    public boolean undo() {
        var stroke = done.poll();
        if (stroke == null) {
            return false;
        }
        stroke.undo();
        undone.push(stroke);
        return true;
    }

    /** @return whether there was a stroke to redo */
    public boolean redo() {
        var stroke = undone.poll();
        if (stroke == null) {
            return false;
        }
        stroke.redo();
        done.push(stroke);
        return true;
    }
}
