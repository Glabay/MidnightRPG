package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.net.ObjectSync;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that the game shows the objects of the player's region as the server has them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ServerObjectsTest {
    private static final int STUMP = 6;
    private static final int FIRE = 21;

    private ObjectSync sync;
    private Region region;
    private GameObject mapObject;
    private TilePoint free;

    @BeforeEach
    void setUp() {
        AssetManager.getInstance().loadAssets();
        var cache = CacheReader.getInstance();
        var groundItems = new GroundItemManager();
        var dialogues = new DialogueManager(cache);
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, dialogues, new SaveManager(),
            new ProjectileManager());
        var world = new GameWorld(services);
        dialogues.setContext(world);
        var player = world.start(true, "Glabay");
        region = (Region) player.getCurrentMap();
        mapObject = region.getGameObjects().getFirst();
        free = player.getTile();
        sync = new ObjectSync((objectId, in, tile) -> new GameObject(objectId, in, tile, world));
    }

    @Test
    @DisplayName("what the server says ran out is taken away or replaced, and fires put up, until it says otherwise")
    void showsServerObjects() {
        var tile = new TilePoint(mapObject.getPosition().getX(), mapObject.getPosition().getY());
        sync.receive(new ServerPacket.ObjectUpdate(region.getId(), List.of(new ServerPacket.ObjectChange(tile, STUMP),
            new ServerPacket.ObjectChange(free, FIRE))));
        sync.update(region);
        assertFalse(region.getGameObjects().contains(mapObject));
        assertEquals(Optional.of(STUMP), idAt(tile));
        assertEquals(Optional.of(FIRE), idAt(free));
        assertFalse(region.isWalkable(free.x(), free.y()), "the fire blocks its tile");

        sync.update(region);
        assertEquals(1, region.getGameObjects().stream().filter(object -> object.getDefinition().getId() == FIRE).count(),
            "nothing new, nothing shown twice");

        sync.receive(new ServerPacket.ObjectUpdate(region.getId(), List.of(new ServerPacket.ObjectChange(tile,
            ServerPacket.ObjectChange.NONE))));
        sync.update(region);
        assertEquals(Optional.empty(), idAt(tile));
        assertEquals(Optional.empty(), idAt(free), "the fire burnt out");
        assertTrue(region.isWalkable(free.x(), free.y()));

        sync.receive(new ServerPacket.ObjectUpdate(region.getId(), List.of()));
        sync.update(region);
        assertSame(mapObject, region.getGameObjects().stream()
            .filter(object -> object.getPosition().equals(mapObject.getPosition())).findFirst().orElseThrow());
    }

    @Test
    @DisplayName("an update for another region changes nothing here")
    void otherRegion() {
        var before = List.copyOf(region.getGameObjects());
        sync.receive(new ServerPacket.ObjectUpdate(region.getId() + 1, List.of(new ServerPacket.ObjectChange(free, FIRE))));
        sync.update(region);
        assertEquals(before, region.getGameObjects());
    }

    private Optional<Integer> idAt(TilePoint tile) {
        var position = new Vec2i(tile.x(), tile.y());
        return region.getGameObjects().stream().filter(object -> object.getPosition().equals(position))
            .map(object -> object.getDefinition().getId()).findFirst();
    }
}
