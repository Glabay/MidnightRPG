package dev.midnightcoder.server.world;

import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * A logged-in player in the world: where they stand, what's left of their route, and what they were last told.
 * Used only on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class Presence {
    private final int index;
    private final String username;
    private ServerRegion region;
    private TilePoint tile;
    private final Deque<TilePoint> route = new ArrayDeque<>();
    private int ack;
    private ServerPacket.PlayerSync lastSync;
    private int health;
    private int maxHealth;
    private ServerPacket.Skilling skilling = ServerPacket.Skilling.NONE;

    Presence(int index, String username) {
        this.index = index;
        this.username = username;
    }

    public int index() {
        return index;
    }

    public String username() {
        return username;
    }

    /** @return whether the game has said where the player is yet; until then nobody sees them */
    public boolean isPlaced() {
        return region != null;
    }

    public ServerRegion region() {
        return region;
    }

    public TilePoint tile() {
        return tile;
    }

    public boolean isWalking() {
        return ! route.isEmpty();
    }

    void placeAt(ServerRegion region, TilePoint tile) {
        this.region = region;
        this.tile = tile;
        route.clear();
    }

    void stepTo(TilePoint next) {
        tile = next;
    }

    void walk(List<TilePoint> steps) {
        route.clear();
        route.addAll(steps);
    }

    TilePoint nextStep() {
        return route.poll();
    }

    void stop() {
        route.clear();
    }

    int ack() {
        return ack;
    }

    void acknowledge(int seq) {
        ack = seq;
    }

    ServerPacket.PlayerSync lastSync() {
        return lastSync;
    }

    void synced(ServerPacket.PlayerSync sync) {
        lastSync = sync;
    }

    /** Sets the health others see over the player's head. */
    public void showHealth(int health, int maxHealth) {
        this.health = health;
        this.maxHealth = maxHealth;
    }

    /** Sets what the player is shown training, or {@link ServerPacket.Skilling#NONE}. */
    public void showSkilling(ServerPacket.Skilling skilling) {
        this.skilling = skilling;
    }

    ServerPacket.Skilling skilling() {
        return skilling;
    }

    ServerPacket.OtherPlayer asOther() {
        return new ServerPacket.OtherPlayer(index, username, tile, health, maxHealth, skilling);
    }
}
