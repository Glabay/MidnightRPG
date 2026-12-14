package dev.midnightcoder.server.item;

import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The items lying on the ground in every region. Whoever dropped or won an item sees it alone for a minute, then
 * everyone in the region does, until it disappears a minute later. Used only on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class GroundItems {
    /** A minute of 0.6 second ticks. */
    static final int PRIVATE_TICKS = 100;
    static final int LIFETIME_TICKS = 2 * PRIVATE_TICKS;

    /**
     * A pile of one item on a tile.
     *
     * @param ownerId   the account that dropped or won it
     * @param droppedAt the tick it landed on
     */
    public record Pile(
        int uid,
        int regionId,
        TilePoint tile,
        int itemId,
        int amount,
        long ownerId,
        long droppedAt
    ) {

        boolean visibleTo(long accountId, long now) {
            return ownerId == accountId || now - droppedAt >= PRIVATE_TICKS;
        }

        ServerPacket.GroundStack asStack() {
            return new ServerPacket.GroundStack(uid, itemId, amount, tile);
        }
    }

    private final Map<Integer, Pile> piles = new LinkedHashMap<>();
    private long now;
    private int nextUid = 1;

    public Pile add(int regionId, TilePoint tile, int itemId, int amount, long ownerId) {
        var pile = new Pile(nextUid++, regionId, tile, itemId, amount, ownerId, now);
        piles.put(pile.uid(), pile);
        return pile;
    }

    /** Moves time on a tick, and clears away what has lain long enough. */
    public void tick() {
        now++;
        piles.values()
            .removeIf(pile -> now - pile.droppedAt() >= LIFETIME_TICKS);
    }

    /** @return the pile, if it's in that region and the account can see it */
    public Optional<Pile> visible(int uid, int regionId, long accountId) {
        return Optional.ofNullable(piles.get(uid))
            .filter(pile -> pile.regionId() == regionId && pile.visibleTo(accountId, now));
    }

    /** @return the piles in the region the account can see, oldest first, as many as one update carries */
    public List<Pile> visibleIn(int regionId, long accountId) {
        return piles.values()
            .stream()
            .filter(pile -> pile.regionId() == regionId && pile.visibleTo(accountId, now))
            .limit(ServerPacket.MAX_GROUND_ITEMS)
            .toList();
    }

    public void remove(int uid) {
        piles.remove(uid);
    }
}
