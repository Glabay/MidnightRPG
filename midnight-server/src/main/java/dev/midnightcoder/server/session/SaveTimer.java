package dev.midnightcoder.server.session;

/**
 * Says when it is time to save every player again, so a crash loses little of what they did.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class SaveTimer {
    /** A minute, in ticks of 0.6 seconds. */
    static final int SAVE_TICKS = 100;

    private final int period;
    private int ticks;

    SaveTimer(int period) {
        this.period = period;
    }

    /** @return true on every {@code period}th tick */
    boolean tick() {
        if (++ ticks < period) {
            return false;
        }
        ticks = 0;
        return true;
    }
}
