package dev.midnightcoder.server.npc;

import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.tutorial.TutorialZone;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * One NPC as the server runs it: where it stands, where it is walking, its health, and whether it is dying or gone
 * until it respawns.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ServerNpc {
    private final int index;
    private final NPCDefinition definition;
    private final ServerRegion region;
    private final TilePoint home;
    private final boolean wanders;
    private final String dialogue;
    private final Deque<TilePoint> route = new ArrayDeque<>();
    private TilePoint tile;
    private int health;
    private boolean fighting;
    /** Ticks until a dying NPC is gone, or a gone one is back; 0 while it is alive. */
    private int countdown;
    private boolean gone;

    /**
     * @param wanders  whether it walks about near home when left alone
     * @param dialogue the conversation talking to it starts, empty for its usual one
     */
    public ServerNpc(int index, NPCDefinition definition, ServerRegion region, TilePoint home, boolean wanders, String dialogue) {
        this.index = index;
        this.definition = definition;
        this.region = region;
        this.home = home;
        this.wanders = wanders;
        this.dialogue = dialogue == null
            ? ""
            : dialogue;
        this.tile = home;
        this.health = definition.getHealth();
    }

    public int index() {
        return index;
    }

    public int npcId() {
        return definition.getId();
    }

    public NPCDefinition definition() {
        return definition;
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

    /** @return the conversation its spawn gives it, empty for none */
    public String dialogue() {
        return dialogue;
    }

    public boolean isWalking() {
        return ! route.isEmpty();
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
        if (region.collision()
                .canStep(tile.x(), tile.y(), next.x(), next.y()) && staysInArea(next)) {
            tile = next;
        }
        else {
            route.clear();
        }
    }

    /**
     * On Tutorial Island, an NPC keeps to the area it lives in, such as the pasture's chickens, and one living outside
     * every area stays out of them, so none is met before the tutorial opens its area.
     */
    private boolean staysInArea(TilePoint next) {
        return region.id() != RegionId.TUTORIAL_ISLAND || areaAt(home).equals(areaAt(next));
    }

    private static Optional<TutorialZone> areaAt(TilePoint tile) {
        return TutorialZone.TUTORIAL_ISLAND.stream()
            .filter(zone -> zone.contains(tile.x(), tile.y()))
            .findFirst();
    }

    public int health() {
        return health;
    }

    public int maxHealth() {
        return definition.getHealth();
    }

    /** @return whether it can fight or be fought: neither dying nor gone */
    public boolean isAlive() {
        return health > 0 && ! gone;
    }

    /** @return whether it is shown at all; a dying NPC still is, until it is gone */
    public boolean isShown() {
        return ! gone;
    }

    /** Takes the damage, starting its death once its health runs out. */
    public void hit(int damage) {
        if (! isAlive()) {
            return;
        }
        health = Math.max(0, health - damage);
        if (health == 0) {
            route.clear();
            fighting = false;
            countdown = Math.max(1, definition.getDeathDelay());
        }
    }

    /**
     * Counts a dying NPC down to gone, and a gone one back to life at home, at full health, if it has a respawn
     * time.
     *
     * @return true on the tick it goes, so its drop can be rolled
     */
    public boolean tickDeath() {
        if (countdown == 0 || -- countdown > 0) {
            return false;
        }
        if (gone) {
            gone = false;
            health = maxHealth();
            tile = home;
            return false;
        }
        gone = true;
        // An NPC with no respawn time stays gone, as in the game.
        countdown = Math.max(0, definition.getRespawnTicks());
        return true;
    }

    public boolean isFighting() {
        return fighting;
    }

    public void setFighting(boolean fighting) {
        this.fighting = fighting && isAlive();
    }

    public ServerPacket.NpcState state() {
        return new ServerPacket.NpcState(index, npcId(), tile, health, maxHealth(), dialogue);
    }
}
