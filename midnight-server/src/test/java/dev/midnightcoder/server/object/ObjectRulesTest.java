package dev.midnightcoder.server.object;

import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static dev.midnightcoder.server.TestServers.ROCK;
import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link ObjectRules}: rocks and trees that run out and grow back, fires, and telling players.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ObjectRulesTest {
    private static final int COPPER_ROCK = 1;
    private static final int STUMP = 6;
    private static final int FIRE = 21;
    private static final TilePoint GRASS = new TilePoint(4, 6);

    private final List<ServerPacket.ObjectUpdate> sent = new ArrayList<>();
    private ServerRegion west;
    private ObjectRules<String> rules;

    /** A fresh world each time, as the rules change its collision maps. */
    @BeforeEach
    void setUp(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        var world = ServerWorld.load(cache);
        west = world.region(WEST_REGION).orElseThrow();
        rules = new ObjectRules<>(world);
    }

    @Test
    @DisplayName("a rock that ran out is gone, or replaced, and walkable while gone, until it grows back")
    void depletion() {
        assertEquals(Optional.of(COPPER_ROCK), rules.objectAt(west, ROCK));
        rules.deplete(west, ROCK, ServerPacket.ObjectChange.NONE, 2);
        assertEquals(Optional.empty(), rules.objectAt(west, ROCK));
        assertTrue(west.collision().isWalkable(ROCK.x(), ROCK.y()));
        rules.tick();
        assertEquals(Optional.empty(), rules.objectAt(west, ROCK), "one tick to go");
        rules.tick();
        assertEquals(Optional.of(COPPER_ROCK), rules.objectAt(west, ROCK));
        assertFalse(west.collision().isWalkable(ROCK.x(), ROCK.y()));

        rules.deplete(west, ROCK, STUMP, 1);
        assertEquals(Optional.of(STUMP), rules.objectAt(west, ROCK));
        assertFalse(west.collision().isWalkable(ROCK.x(), ROCK.y()), "the stump stands there");
        rules.deplete(west, GRASS, STUMP, 1);
        assertEquals(Optional.empty(), rules.objectAt(west, GRASS), "nothing there to run out");
    }

    @Test
    @DisplayName("a fire is lit only on an empty tile, blocks it, takes logs up to its cap, and burns out")
    void fires() {
        assertFalse(rules.light(west, ROCK, FIRE, 5), "a rock is there");
        rules.deplete(west, ROCK, ServerPacket.ObjectChange.NONE, 10);
        assertFalse(rules.light(west, ROCK, FIRE, 5), "the rock grows back there");
        assertTrue(rules.light(west, GRASS, FIRE, 2));
        assertFalse(rules.light(west, GRASS, FIRE, 2), "already burning");
        assertFalse(west.collision().isWalkable(GRASS.x(), GRASS.y()));
        var fire = rules.fire(west, GRASS).orElseThrow();
        assertTrue(rules.fire(west, ROCK).isEmpty());

        assertTrue(fire.addTicks(1));
        rules.tick();
        rules.tick();
        assertEquals(Optional.of(FIRE), rules.objectAt(west, GRASS), "the log added kept it going");
        rules.tick();
        assertEquals(Optional.empty(), rules.objectAt(west, GRASS));
        assertTrue(west.collision().isWalkable(GRASS.x(), GRASS.y()));

        rules.light(west, GRASS, FIRE, 1);
        var full = rules.fire(west, GRASS).orElseThrow();
        assertTrue(full.addTicks(ObjectRules.MAX_BURN_TICKS * 2));
        assertTrue(full.isFull());
        assertFalse(full.addTicks(1));
    }

    @Test
    @DisplayName("a player is told how their region differs from its map whenever that changes")
    void sync() {
        var players = new WorldRules<String>(rulesWorld());
        players.enter("alice", "alice");
        players.place("alice", new ClientPacket.Place(1, WEST_REGION, new TilePoint(6, 6)));
        var alice = players.presence("alice").orElseThrow();
        rules.sync("alice", alice, (_, packet) -> sent.add((ServerPacket.ObjectUpdate) packet));
        rules.deplete(west, ROCK, STUMP, 1);
        rules.sync("alice", alice, (_, packet) -> sent.add((ServerPacket.ObjectUpdate) packet));
        rules.sync("alice", alice, (_, packet) -> sent.add((ServerPacket.ObjectUpdate) packet));
        rules.tick();
        rules.sync("alice", alice, (_, packet) -> sent.add((ServerPacket.ObjectUpdate) packet));

        assertEquals(List.of(new ServerPacket.ObjectUpdate(WEST_REGION, List.of()),
            new ServerPacket.ObjectUpdate(WEST_REGION, List.of(new ServerPacket.ObjectChange(ROCK, STUMP))),
            new ServerPacket.ObjectUpdate(WEST_REGION, List.of())), sent);
    }

    private ServerWorld rulesWorld() {
        return new ServerWorld(List.of(west));
    }
}
