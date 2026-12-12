package dev.midnightcoder.server.npc;

import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.world.CollisionMap;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for how a server NPC walks.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Server NPC")
class ServerNpcTest {
    /** The tutorial's pasture runs from (73, 28) to (89, 58). */
    private static final TilePoint PASTURE_EDGE = new TilePoint(73, 40);
    private static final TilePoint OUTSIDE_PASTURE = new TilePoint(72, 40);

    @Test
    @DisplayName("on Tutorial Island an NPC stays in the area it lives in, and one living outside stays out")
    void keepsToItsArea() {
        var chicken = npc(RegionId.TUTORIAL_ISLAND, PASTURE_EDGE);
        chicken.walk(List.of(OUTSIDE_PASTURE));
        chicken.step();
        assertEquals(PASTURE_EDGE, chicken.tile());

        var cow = npc(RegionId.TUTORIAL_ISLAND, OUTSIDE_PASTURE);
        cow.walk(List.of(PASTURE_EDGE));
        cow.step();
        assertEquals(OUTSIDE_PASTURE, cow.tile());
    }

    @Test
    @DisplayName("anywhere else the tutorial's areas mean nothing")
    void walksFreelyElsewhere() {
        var chicken = npc(RegionId.HIGHMOOR, PASTURE_EDGE);
        chicken.walk(List.of(OUTSIDE_PASTURE));
        chicken.step();
        assertEquals(OUTSIDE_PASTURE, chicken.tile());
    }

    private static ServerNpc npc(int regionId, TilePoint home) {
        var region = new ServerRegion(regionId, "Test", 0, 0, true, home, new CollisionMap(100, 100));
        var definition = new NPCDefinition(1);
        definition.setHealth(3);
        return new ServerNpc(0, definition, region, home, true, "");
    }
}
