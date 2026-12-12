package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.item.ItemOptionHandler;
import dev.midnightcoder.rpg.net.ConnectionSkilling;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests that the game asks the server to run its skilling, and shows what the server says the player trains.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ServerSkillingTest {
    private final List<ClientPacket> requests = new ArrayList<>();
    private GameWorld world;
    private CacheReader cache;
    private Player player;

    @BeforeEach
    void setUp() {
        AssetManager.getInstance().loadAssets();
        cache = CacheReader.getInstance();
        var groundItems = new GroundItemManager();
        var dialogues = new DialogueManager(cache);
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, dialogues, new SaveManager(),
            new ProjectileManager());
        world = new GameWorld(services);
        dialogues.setContext(world);
        player = world.start(true, "Glabay");
        player.setServerSkilling(new ConnectionSkilling(requests::add));
    }

    @Test
    @DisplayName("gathering and lighting ask the server, and the game runs nothing of its own")
    void asksServer() {
        var region = (Region) player.getCurrentMap();
        var resource = region.getGameObjects().stream()
            .filter(object -> cache.getSkillResource(object.getDefinition().getId()).isPresent())
            .findFirst().orElseThrow();
        var at = resource.getPosition();
        player.moveTo(region, new Vec2i(at.getX() + 1, at.getY()));
        var option = resource.getDefinition().getActions()[0];
        resource.handleMenuOption(player, option);

        player.getBackpack().add(Item.of(ItemId.NORMAL_LOGS));
        var slot = player.getBackpack().findSlot(ItemId.NORMAL_LOGS);
        new ItemOptionHandler(world).handleBackpackOption(player, slot, "Light");

        assertEquals(List.of(new ClientPacket.ObjectOption(new TilePoint(at.getX(), at.getY()),
            resource.getDefinition().getId(), option), new ClientPacket.Light(slot, ItemId.NORMAL_LOGS)), requests);
        assertNull(player.getSkillingAction());
        assertEquals(ItemId.NORMAL_LOGS, player.getBackpack().getItemFromSlot(slot).getId(), "the server takes the logs");
    }

    @Test
    @DisplayName("what the server says the player trains is shown over their head, its bar in the game's updates")
    void showsServerSkilling() {
        var events = new ArrayList<ClientEvent>();
        player.getInterfaces().setClient(events::add);
        player.showServerSkilling(new ServerPacket.Skilling(ItemId.STONE_HATCHET, 3, 2));
        world.update(1);
        var shown = events.stream().filter(ClientEvent.PlayerShown.class::isInstance).map(ClientEvent.PlayerShown.class::cast)
            .reduce((first, last) -> last).orElseThrow();
        assertEquals(ItemId.STONE_HATCHET, shown.skillIconItemId());
        assertEquals(GameTick.toUpdates(3), shown.cycleUpdates());
        assertEquals(2, shown.cyclesStarted());
    }
}
