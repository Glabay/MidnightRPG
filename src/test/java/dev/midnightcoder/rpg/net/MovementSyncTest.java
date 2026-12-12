package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class MovementSyncTest {
    private static final int REGION = 7;

    private final List<ClientPacket> sent = new ArrayList<>();
    private final MovementSync movement = new MovementSync(sent::add);

    @Test
    @DisplayName("the first update sends nothing, since the server places the player itself")
    void placesNothing() {
        movement.update(REGION, tile(5, 5), List.of());
        assertTrue(sent.isEmpty());
    }

    @Test
    @DisplayName("a new route is sent once, and stepping along it sends nothing more")
    void sendsRouteOnce() {
        standing(5, 5);
        movement.update(REGION, tile(5, 5), List.of(tile(6, 5), tile(7, 5)));
        movement.update(REGION, tile(6, 5), List.of(tile(7, 5)));
        movement.update(REGION, tile(6, 5), List.of(tile(7, 5)));
        movement.update(REGION, tile(7, 5), List.of());
        assertEquals(List.of(new ClientPacket.WalkRoute(1, REGION, tile(5, 5), List.of(tile(6, 5), tile(7, 5)))), sent);
    }

    @Test
    @DisplayName("a route set and stepped on in the same update is sent from the tile stepped onto")
    void routeStartedAtOnce() {
        standing(5, 5);
        movement.update(REGION, tile(6, 5), List.of());
        assertEquals(List.of(new ClientPacket.WalkRoute(1, REGION, tile(6, 5), List.of())), sent);
    }

    @Test
    @DisplayName("stopping part-way is sent as a route with no steps")
    void stop() {
        standing(5, 5);
        movement.update(REGION, tile(5, 5), List.of(tile(6, 5), tile(7, 5)));
        movement.update(REGION, tile(6, 5), List.of());
        assertEquals(new ClientPacket.WalkRoute(2, REGION, tile(6, 5), List.of()), sent.getLast());
    }

    @Test
    @DisplayName("a jump or a new region sends nothing, but a route set off on from there is sent in that region")
    void jumps() {
        standing(5, 5);
        movement.update(REGION, tile(9, 9), List.of());
        movement.update(REGION + 1, tile(9, 9), List.of());
        assertTrue(sent.isEmpty());
        movement.update(REGION + 2, tile(1, 1), List.of(tile(2, 1)));
        assertEquals(List.of(new ClientPacket.WalkRoute(1, REGION + 2, tile(1, 1), List.of(tile(2, 1)))), sent);
    }

    @Test
    @DisplayName("a route longer than a packet holds is cut short")
    void longRoute() {
        standing(0, 0);
        var route = IntStream.rangeClosed(1, ClientPacket.MAX_ROUTE_STEPS + 10).mapToObj(x -> tile(x, 0)).toList();
        movement.update(REGION, tile(0, 0), route);
        var walk = (ClientPacket.WalkRoute) sent.getLast();
        assertEquals(ClientPacket.MAX_ROUTE_STEPS, walk.steps().size());
    }

    @Test
    @DisplayName("the server's tile wins once it has acted on everything and both have stopped")
    void correction() {
        standing(5, 5);
        movement.update(REGION, tile(5, 5), List.of(tile(6, 5)));
        movement.receive(new ServerPacket.PlayerSync(0, REGION, tile(5, 5), false, ServerPacket.Skilling.NONE, List.of()));
        assertTrue(movement.correction(REGION, tile(6, 5), false).isEmpty(), "the server hasn't had the route yet");

        movement.receive(new ServerPacket.PlayerSync(1, REGION, tile(5, 5), true, ServerPacket.Skilling.NONE, List.of()));
        assertTrue(movement.correction(REGION, tile(6, 5), false).isEmpty(), "the server is still walking");

        movement.receive(new ServerPacket.PlayerSync(1, REGION, tile(5, 5), false, ServerPacket.Skilling.NONE, List.of()));
        assertTrue(movement.correction(REGION, tile(6, 5), true).isEmpty(), "the game is still walking");
        assertEquals(Optional.of(new MovementSync.Correction(REGION, tile(5, 5))), movement.correction(REGION, tile(6, 5), false));
        assertTrue(movement.correction(REGION, tile(5, 5), false).isEmpty(), "they agree");
    }

    private void standing(int x, int y) {
        movement.update(REGION, tile(x, y), List.of());
        sent.clear();
    }

    private static TilePoint tile(int x, int y) {
        return new TilePoint(x, y);
    }
}
