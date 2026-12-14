package dev.midnightcoder.server.skill;

import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.shared.net.ServerPacket;

/**
 * One skilling action a player keeps at, attempt after attempt, each taking a few ticks; the server's side of the
 * game's skilling actions, run by the same rules.
 *
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
abstract class Activity<K> {
    protected final K key;
    protected final SkillingContext<K> context;
    private int delay;
    private int cyclesStarted;

    protected Activity(K key, SkillingContext<K> context) {
        this.key = key;
        this.context = context;
    }

    /** @return whether the action could begin; when it can't, the player has been told why */
    final boolean begin(Presence presence) {
        if (! canStart(presence)) {
            return false;
        }
        restartCycle();
        return true;
    }

    /**
     * Moves the action on a tick. While the player is still walking up to it, it waits.
     *
     * @return whether it goes on
     */
    final boolean tick(Presence presence) {
        if (presence.isWalking()) {
            return true;
        }
        if (! canContinue(presence)) {
            return false;
        }
        if (-- delay > 0) {
            return true;
        }
        restartCycle();
        return performCycle(presence);
    }

    final ServerPacket.Skilling shown() {
        return new ServerPacket.Skilling(iconItemId(), cycleTicks(), cyclesStarted);
    }

    private void restartCycle() {
        delay = cycleTicks();
        cyclesStarted++;
    }

    protected void message(String text) {
        context.players()
            .message(key, text);
    }

    protected abstract boolean canStart(Presence presence);

    /** Checked every tick once the player stands still; returning false ends the action without a word. */
    protected abstract boolean canContinue(Presence presence);

    /** @return whether the action should keep going */
    protected abstract boolean performCycle(Presence presence);

    protected abstract int cycleTicks();

    /** @return the item shown over the player's head, or {@link ServerPacket.Skilling#NO_ICON} */
    protected abstract int iconItemId();
}
