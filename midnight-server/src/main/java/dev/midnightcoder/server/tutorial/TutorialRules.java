package dev.midnightcoder.server.tutorial;

import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.tutorial.TutorialEvent;
import dev.midnightcoder.shared.tutorial.TutorialProgress;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Each logged-in player's place in the tutorial: moved on by what the server sees them do, kept with their account
 * as soon as it moves, and sent to the game. Keeps players out of the island's areas they haven't reached yet. Used
 * only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class TutorialRules<K> {

    /** Where the accounts' progress is kept. */
    @FunctionalInterface
    public interface Keeper {
        void keep(long accountId, StoredTutorial tutorial);
    }

    private final Keeper keeper;
    private final Map<K, Holder> players = new LinkedHashMap<>();

    public TutorialRules(Keeper keeper) {
        this.keeper = keeper;
    }

    /** Takes up a player who just logged in where they left off, or at the start. */
    public void enter(K key, long accountId, Optional<StoredTutorial> stored) {
        players.put(key, new Holder(
                        accountId, stored.map(StoredTutorial::restore)
                        .orElseGet(TutorialProgress::new)
                    )
        );
    }

    public void leave(K key) {
        players.remove(key);
    }

    /** @return the player's progress, to read; it changes only through these rules */
    public Optional<TutorialProgress> progress(K key) {
        return Optional.ofNullable(players.get(key))
            .map(holder -> holder.progress);
    }

    /** Moves the player's tutorial on, if the event finishes their step. */
    public void onEvent(K key, TutorialEvent event) {
        var holder = players.get(key);
        if (holder != null && holder.progress.onEvent(event)) {
            holder.keep();
        }
    }

    /**
     * Records that the player heard the NPC's briefing.
     *
     * @return true when this moved the tutorial on
     */
    public boolean brief(K key, int npcId) {
        var holder = players.get(key);
        if (holder == null || ! holder.progress.brief(npcId)) {
            return false;
        }
        holder.keep();
        return true;
    }

    /** Ends the player's tutorial, whatever step it was on. */
    public void finish(K key) {
        var holder = players.get(key);
        if (holder != null && ! holder.progress.isComplete()) {
            holder.progress.finish();
            holder.keep();
        }
    }

    /** @return where the player goes back to when they die: Highmoor once their tutorial is done, else the island */
    public int home(K key) {
        return progress(key).filter(TutorialProgress::isComplete)
            .isPresent()
            ? RegionId.HIGHMOOR
            : RegionId.TUTORIAL_ISLAND;
    }

    /** @return false for a step on the island into an area the player's tutorial hasn't opened yet */
    public boolean allowsStep(K key, int regionId, TilePoint from, TilePoint to) {
        var holder = players.get(key);
        return holder == null || regionId != RegionId.TUTORIAL_ISLAND ||
               holder.progress.lockedZoneEntered(from.x(), from.y(), to.x(), to.y()) == null;
    }

    /** Tells each player where they are in the tutorial, when that changed since they were last told. */
    public void sync(BiConsumer<K, ServerPacket> send) {
        players.forEach((key, holder) -> {
            var now = StoredTutorial.of(holder.progress);
            if (! now.equals(holder.sent)) {
                holder.sent = now;
                send.accept(key, new ServerPacket.TutorialUpdate(now.step(), now.briefed(), now.complete()));
            }
        });
    }

    /** One player's progress, and what they were last told of it. */
    private final class Holder {
        private final long accountId;
        private final TutorialProgress progress;
        private StoredTutorial sent;

        private Holder(long accountId, TutorialProgress progress) {
            this.accountId = accountId;
            this.progress = progress;
        }

        private void keep() {
            keeper.keep(accountId, StoredTutorial.of(progress));
        }
    }
}
