package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Keeps the server told how the player moves, while the game still walks them itself: a jump to another tile or
 * region is sent as a place, and any route the game didn't get to by stepping along the last one is sent as a walk.
 * Once the server has acted on everything sent and both have stopped, the server's tile is the one that counts.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class MovementSync {
    private static final int NO_REGION = -1;

    /** Where the server has the player, when the game has them somewhere else. */
    public record Correction(int regionId, TilePoint tile) {
    }

    private final Consumer<ClientPacket> send;
    private int seq;
    private int regionId = NO_REGION;
    private TilePoint tile;
    private List<TilePoint> route = List.of();
    private ServerPacket.PlayerSync latest;

    /** @param send sends a place or a walk to the server */
    public MovementSync(Consumer<ClientPacket> send) {
        this.send = send;
    }

    /** Tells the server whatever about the player's movement has changed since the last update. */
    public void update(int regionId, TilePoint tile, List<TilePoint> route) {
        if (regionId != this.regionId || this.tile == null || this.tile.chebyshevDistance(tile) > 1) {
            send.accept(new ClientPacket.Place(++seq, regionId, tile));
            if (!route.isEmpty()) {
                sendRoute(tile, route);
            }
        } else if (!followsRoute(tile, route)) {
            sendRoute(tile, route);
        }
        this.regionId = regionId;
        this.tile = tile;
        this.route = route;
    }

    /** @return whether the player stayed put on the same route, or took its next step and kept to the rest */
    private boolean followsRoute(TilePoint tile, List<TilePoint> route) {
        if (tile.equals(this.tile)) {
            return route.equals(this.route);
        }
        return !this.route.isEmpty() && tile.equals(this.route.getFirst())
            && route.equals(this.route.subList(1, this.route.size()));
    }

    private void sendRoute(TilePoint start, List<TilePoint> steps) {
        // A route longer than a packet holds is walked as far as it goes; the correction catches the rest up.
        var sent = steps.size() > ClientPacket.MAX_ROUTE_STEPS ? steps.subList(0, ClientPacket.MAX_ROUTE_STEPS) : steps;
        send.accept(new ClientPacket.WalkRoute(++seq, start, sent));
    }

    /** Keeps the server's latest word on where the player stands. */
    public void receive(ServerPacket.PlayerSync sync) {
        latest = sync;
    }

    /**
     * @return where to put the player, when the server has acted on everything sent, neither side is walking, and
     * they disagree on where the player stands
     */
    public Optional<Correction> correction(int regionId, TilePoint tile, boolean walking) {
        if (latest == null || latest.ack() != seq || latest.walking() || walking) {
            return Optional.empty();
        }
        if (latest.regionId() == regionId && latest.tile().equals(tile)) {
            return Optional.empty();
        }
        return Optional.of(new Correction(latest.regionId(), latest.tile()));
    }
}
