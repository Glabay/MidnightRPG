package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.net.ConnectionFights;
import dev.midnightcoder.rpg.net.NpcSync;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.shared.npc.NpcId;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that the game shows the server's NPCs in place of its own, made as it makes them and moved where the
 * server has them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ServerNpcsTest {
    private final List<ClientPacket> requests = new ArrayList<>();
    private NpcSync sync;
    private Player player;
    private Region region;
    private TilePoint start;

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
        player = world.start(true, "Glabay");
        player.setServerFights(new ConnectionFights(requests::add));
        region = (Region) player.getCurrentMap();
        start = player.getTile();
        sync = new NpcSync(new NpcFactory(world, services)::create);
    }

    @Test
    @DisplayName("the region's own NPCs give way to the server's, made as the game makes them")
    void replacesOwnNpcs() {
        sync.receive(update(new ServerPacket.NpcState(40, NpcId.BANKER, start, 10, 10, "")));
        sync.update(region);
        assertEquals(1, region.getEntities().size());
        var banker = region.getEntities().getFirst();
        assertEquals(NpcId.BANKER, banker.getId());
        assertEquals(start, banker.getTile());
    }

    @Test
    @DisplayName("an NPC steps to where the server has it when that is next to it, and is put there when farther")
    void follows() {
        sync.receive(update(new ServerPacket.NpcState(40, NpcId.BANKER, start, 10, 10, "")));
        sync.update(region);
        var banker = region.getEntities().getFirst();
        var next = start.step(1, 0);
        sync.receive(update(new ServerPacket.NpcState(40, NpcId.BANKER, next, 10, 10, "")));
        sync.update(region);
        assertSame(banker, region.getEntities().getFirst(), "the same NPC moves");
        assertEquals(List.of(next), banker.getRoute());

        var far = start.step(5, 0);
        banker.follow(far);
        assertEquals(far, banker.getTile());
    }

    @Test
    @DisplayName("an NPC the server runs doesn't walk off on its own")
    void staysWithServer() {
        sync.receive(update(new ServerPacket.NpcState(40, NpcId.POKEY, start, 10, 10, "")));
        sync.update(region);
        var pokey = region.getEntities().getFirst();
        pokey.walkTo(WalkGoal.tile(start.step(2, 0)));
        assertTrue(pokey.getRoute().isEmpty());
    }

    @Test
    @DisplayName("an NPC the server no longer has goes, and an update for another region waits")
    void removesAndWaits() {
        sync.receive(update(new ServerPacket.NpcState(40, NpcId.BANKER, start, 10, 10, ""),
            new ServerPacket.NpcState(41, NpcId.POKEY, start, 10, 10, "")));
        sync.update(region);
        sync.receive(update(new ServerPacket.NpcState(41, NpcId.POKEY, start, 10, 10, "")));
        sync.update(region);
        assertEquals(List.of(NpcId.POKEY), region.getEntities().stream().map(NPC::getId).toList());

        sync.receive(new ServerPacket.NpcUpdate(region.getId() + 1, List.of()));
        sync.update(region);
        assertFalse(region.getEntities().isEmpty(), "another region's NPCs aren't this one's");
    }

    @Test
    @DisplayName("attacking an NPC the server runs asks the server, which lands the hits, not the game")
    void attacksThroughServer() {
        sync.receive(update(new ServerPacket.NpcState(40, NpcId.CHICKEN, start.step(1, 0), 3, 3, "")));
        sync.update(region);
        var chicken = region.getEntities().getFirst();
        player.attack(chicken);
        for (var update = 0; update < 300; update++) {
            player.update(1);
            chicken.update(1);
        }
        assertEquals(List.of(new ClientPacket.Attack(40)), requests);
        assertEquals(3, chicken.getCurrentHealth(), "no hit of the game's own");
        assertEquals(player.getMaxHealth(), player.getCurrentHealth(), "nor did it hit back");

        sync.receive(update(new ServerPacket.NpcState(40, NpcId.CHICKEN, start.step(1, 0), 0, 3, "")));
        sync.update(region);
        chicken.update(1);
        assertTrue(chicken.isDead());
        assertFalse(chicken.isDespawned(), "the server says when it is gone");
    }

    private ServerPacket.NpcUpdate update(ServerPacket.NpcState... npcs) {
        return new ServerPacket.NpcUpdate(region.getId(), List.of(npcs));
    }
}
