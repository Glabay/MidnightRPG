package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.item.ItemOptionHandler;
import dev.midnightcoder.rpg.net.ConnectionItems;
import dev.midnightcoder.rpg.net.ItemSync;
import dev.midnightcoder.rpg.net.PlayerContainers;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.ItemAmount;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The game with the server owning the player's items: what it asks the server, and how it takes in the answers.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("GameWorld with the server owning items")
class ServerItemsTest {
    private final List<ClientPacket> requests = new ArrayList<>();
    private CacheReader cache;
    private GameWorld world;
    private GroundItemManager groundItems;
    private Player player;

    @BeforeEach
    void setUp() {
        AssetManager.getInstance().loadAssets();
        cache = CacheReader.getInstance();
        groundItems = new GroundItemManager();
        var dialogues = new DialogueManager(cache);
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, dialogues, new SaveManager(),
            new ProjectileManager());
        world = new GameWorld(services);
        dialogues.setContext(world);
        player = world.start(true, "Glabay");
        player.setServerItems(new ConnectionItems(requests::add));
    }

    @Test
    @DisplayName("equipping, unequipping and dropping ask the server, leaving the containers for it to change")
    void asksServer() {
        var backpack = player.getBackpack();
        var swordSlot = backpack.findSlot(ItemId.BRONZE_SWORD);
        player.equipFromBackpack(swordSlot);
        new ItemOptionHandler(world).handleBackpackOption(player, 0, "Drop");
        player.getEquipment().equipItem(EquipmentSlot.SHIELD, Item.of(ItemId.STONE_HATCHET));
        player.unequip(EquipmentSlot.SHIELD);

        assertEquals(List.of(new ClientPacket.Equip(swordSlot, ItemId.BRONZE_SWORD), new ClientPacket.DropItem(0, ItemId.COINS),
            new ClientPacket.Unequip(EquipmentSlot.SHIELD)), requests);
        assertEquals(ItemId.BRONZE_SWORD, backpack.getItemFromSlot(swordSlot).getId());
        assertEquals(ItemId.COINS, backpack.getItemFromSlot(0).getId());
        assertNotNull(player.getEquipment().getEquippedItem(EquipmentSlot.SHIELD));
        assertTrue(groundItems.getGroundItems().isEmpty());
    }

    @Test
    @DisplayName("eating asks the server, which heals the player and takes the food")
    void eatingAsksServer() {
        var backpack = player.getBackpack();
        backpack.add(Item.of(ItemId.COOKED_FISH));
        var slot = backpack.findSlot(ItemId.COOKED_FISH);
        player.showHealth(4);
        new ItemOptionHandler(world).handleBackpackOption(player, slot, "Eat");
        assertEquals(List.of(new ClientPacket.Consume(slot, ItemId.COOKED_FISH)), requests);
        assertEquals(4, player.getCurrentHealth());
        assertEquals(ItemId.COOKED_FISH, backpack.getItemFromSlot(slot).getId());
    }

    @Test
    @DisplayName("the server's backpack replaces the game's, and what the game's rules then take is claimed")
    void containers() {
        var sync = new ItemSync(requests::add);
        var containers = new PlayerContainers(player, cache);
        sync.receive(new ServerPacket.ContainerUpdate(0, ContainerKind.BACKPACK, player.getBackpack().getCapacity(),
            List.of(new SlotContents(3, ItemId.COINS, 100))));
        sync.update(containers);
        assertEquals(100, player.getBackpack().count(ItemId.COINS));
        assertEquals(player.getBackpack().getCapacity() - 1, player.getBackpack().getFreeSlots());

        player.getBackpack().remove(ItemId.COINS, 30);
        sync.update(containers);
        assertEquals(List.of(new ClientPacket.ItemsChanged(1, ContainerKind.BACKPACK,
            List.of(new ItemAmount(ItemId.COINS, 30)), List.of())), requests);
    }

    @Test
    @DisplayName("ground items come and go as the server says, and another region starts afresh")
    void groundItems() {
        var regionId = ((Region) player.getCurrentMap()).getId();
        var tile = new TilePoint(40, 41);
        groundItems.show(new ServerPacket.GroundItemUpdate(regionId,
            List.of(new ServerPacket.GroundStack(77, ItemId.COINS, 5, tile)), List.of()));
        var shown = groundItems.getGroundItems().getFirst();
        assertEquals(77, shown.getUid());
        assertEquals(5, shown.getItem().getQuantity());
        assertEquals(tile.x(), shown.getTilePosition().getX());

        groundItems.show(new ServerPacket.GroundItemUpdate(regionId, List.of(), List.of(77)));
        assertTrue(groundItems.getGroundItems().isEmpty());

        groundItems.show(new ServerPacket.GroundItemUpdate(regionId,
            List.of(new ServerPacket.GroundStack(78, ItemId.COINS, 1, tile)), List.of()));
        groundItems.show(new ServerPacket.GroundItemUpdate(regionId + 1, List.of(), List.of()));
        assertEquals(List.of(), groundItems.getGroundItems().stream().map(GroundItem::getUid).toList());
    }
}
