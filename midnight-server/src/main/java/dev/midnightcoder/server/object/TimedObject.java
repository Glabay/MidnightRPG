package dev.midnightcoder.server.object;

/**
 * An object standing in place of a tile's usual one for a while: a rock or tree that ran out, or a fire, which can
 * be fed more time up to a cap.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class TimedObject {
    private final int objectId;
    private final int maxTicks;
    private int remainingTicks;

    /**
     * @param objectId what stands there, or {@code ServerPacket.ObjectChange.NONE} for nothing
     * @param maxTicks the most time it can hold at once
     */
    TimedObject(int objectId, int ticks, int maxTicks) {
        this.objectId = objectId;
        this.maxTicks = maxTicks;
        this.remainingTicks = Math.min(ticks, maxTicks);
    }

    public int objectId() {
        return objectId;
    }

    /** @return whether it can't hold any more time */
    public boolean isFull() {
        return remainingTicks >= maxTicks;
    }

    /**
     * Adds time, without going over the cap.
     *
     * @return whether there was room for more
     */
    public boolean addTicks(int ticks) {
        if (isFull()) {
            return false;
        }
        remainingTicks = Math.min(maxTicks, remainingTicks + ticks);
        return true;
    }

    /** @return whether its time ran out */
    boolean tick() {
        return -- remainingTicks <= 0;
    }
}
