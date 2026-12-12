package dev.midnightcoder.server.npc;

import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * One NPC as the server runs it: where it stands, where it is walking, and how much health it has.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ServerNpc {
    private final int index;
    private final int npcId;
    private final ServerRegion region;
    private final TilePoint home;
    private final boolean wanders;
    private final String dialogue;
    private final int maxHealth;
    private final Deque<TilePoint> route = new ArrayDeque<>();
    private TilePoint tile;
    private int health;

    /**
     * @param wanders  whether it walks about near home when left alone
     * @param dialogue the conversation talking to it starts, empty for its usual one
     */
    public ServerNpc(int index, int npcId, ServerRegion region, TilePoint home, boolean wanders, String dialogue,
                     int maxHealth) {
        this.index = index;
        this.npcId = npcId;
        this.region = region;
        this.home = home;
        this.wanders = wanders;
        this.dialogue = dialogue == null ? "" : dialogue;
        this.maxHealth = maxHealth;
        this.tile = home;
        this.health = maxHealth;
    }

    public int index() {
        return index;
    }

    public int npcId() {
        return npcId;
    }

    public ServerRegion region() {
        return region;
    }

    public TilePoint home() {
        return home;
    }

    public TilePoint tile() {
        return tile;
    }

    public boolean wanders() {
        return wanders;
    }

    public boolean isWalking() {
        return !route.isEmpty();
    }

    public void walk(List<TilePoint> steps) {
        route.clear();
        route.addAll(steps);
    }

    /** Takes the next step of its route, if the way is open; a blocked step ends the walk. */
    public void step() {
        var next = route.poll();
        if (next == null) {
            return;
        }
        if (region.collision().canStep(tile.x(), tile.y(), next.x(), next.y())) {
            tile = next;
        } else {
            route.clear();
        }
    }

    public ServerPacket.NpcState state() {
        return new ServerPacket.NpcState(index, npcId, tile, health, maxHealth, dialogue);
    }
}
