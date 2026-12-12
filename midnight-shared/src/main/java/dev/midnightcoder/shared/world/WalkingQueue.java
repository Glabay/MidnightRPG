package dev.midnightcoder.shared.world;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * The tiles a mob still has to walk, one taken each step.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class WalkingQueue {
    private final Deque<TilePoint> steps = new ArrayDeque<>();

    /** Replaces whatever was queued with a new route. */
    public void set(Collection<TilePoint> route) {
        steps.clear();
        steps.addAll(route);
    }

    public void clear() {
        steps.clear();
    }

    public boolean isEmpty() {
        return steps.isEmpty();
    }

    public Optional<TilePoint> next() {
        return Optional.ofNullable(steps.poll());
    }

    public Optional<TilePoint> destination() {
        return Optional.ofNullable(steps.peekLast());
    }

    /** @return the tiles still to walk, in order */
    public List<TilePoint> remaining() {
        return List.copyOf(steps);
    }
}
