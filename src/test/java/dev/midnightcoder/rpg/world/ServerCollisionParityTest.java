package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.shared.world.CollisionMap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The server reads the map colours with its own table, so it can build collision without the game's tiles; this
 * checks that every region of the real cache comes out the same both ways.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ServerCollisionParityTest {

    @Test
    @DisplayName("the server and the game agree on where every region can be walked")
    void sameCollision() throws Exception {
        var serverWorld = ServerWorld.load(DatabaseManager.CACHE_FILE);
        var gameWorld = gameWorld();
        var regions = CacheReader.getInstance().getRegions();
        assertFalse(regions.isEmpty());

        var differences = new ArrayList<String>();
        for (var definition : regions) {
            var game = gameWorld.region(definition.getId()).getCollisionMap();
            var server = serverWorld.region(definition.getId()).orElseThrow().collision();
            differences.addAll(differences(definition.getName(), game, server));
        }
        assertEquals(List.of(), differences);
    }

    private static World gameWorld() {
        AssetManager.getInstance().loadAssets();
        var cache = CacheReader.getInstance();
        var groundItems = new GroundItemManager();
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, new DialogueManager(cache), new SaveManager(),
            new ProjectileManager());
        return new World(new GameWorld(services), services);
    }

    private static List<String> differences(String region, CollisionMap game, CollisionMap server) {
        if (game.width() != server.width() || game.height() != server.height()) {
            return List.of("%s is %dx%d in the game but %dx%d on the server"
                .formatted(region, game.width(), game.height(), server.width(), server.height()));
        }
        var differences = new ArrayList<String>();
        for (var x = 0; x < game.width(); x++) {
            for (var y = 0; y < game.height(); y++) {
                if (game.isWalkable(x, y) != server.isWalkable(x, y)) {
                    differences.add("%s (%d, %d): the game says %s".formatted(region, x, y,
                        game.isWalkable(x, y) ? "walkable" : "blocked"));
                }
            }
        }
        return differences;
    }
}
