package dev.midnightcoder.server.item;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.NpcDropDefinition;
import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.ItemAmount;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Random;
import java.util.stream.IntStream;

import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link ItemRules}: what the server lets a player do with their items, and what it tells them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ItemRulesTest {
    private static final int LOGS = 10;
    private static final int SWORD = 15;
    private static final int AXE = 16;
    private static final int ARROWS = 17;
    private static final int QUEST_ITEM = 18;
    private static final int FISH = 19;
    private static final int POTION = 20;
    private static final int COW = 1;
    private static final TilePoint START = new TilePoint(5, 5);
    private static final int BACKPACK_SLOTS = new Backpack().getCapacity();
    private static ServerWorld world;

    private final ItemDefinitions definitions = new ItemDefinitions(List.of(item(LOGS, false),
        equippable(SWORD, EquipmentSlot.WEAPON, false), equippable(AXE, EquipmentSlot.WEAPON, false),
        equippable(ARROWS, EquipmentSlot.QUIVER, true), item(ItemId.COINS, true), undroppable(),
        food(FISH, "Cooked fish", "Eat", 3), food(POTION, "Small health potion", "Drink", 4)));
    private final Map<String, List<ServerPacket>> sent = new HashMap<>();
    private WorldRules<String> places;
    private ItemRules<String> rules;

    @BeforeAll
    static void loadWorld(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        world = ServerWorld.load(cache);
    }

    @BeforeEach
    void setUp() {
        places = new WorldRules<>(world);
        var loot = new NpcLoot(List.of(drop(COW, ItemId.COINS, 3)));
        rules = new ItemRules<>(definitions, loot, new Random(7));
    }

    @Test
    @DisplayName("a player is sent every slot of their containers, then only the slots that change")
    void containers() {
        enter("alice", 1, stored(ContainerKind.BACKPACK, 0, LOGS, 1));
        tick();
        var backpack = container("alice", ContainerKind.BACKPACK);
        assertEquals(new SlotContents(0, LOGS, 1), backpack.slots().getFirst());
        assertEquals(backpack.size(), backpack.slots().size());
        sent.clear();
        rules.drop("alice", presence("alice"), new ClientPacket.DropItem(0, LOGS));
        tick();
        assertEquals(List.of(SlotContents.empty(0)), container("alice", ContainerKind.BACKPACK).slots());
        assertEquals(1, packets("alice", ServerPacket.ContainerUpdate.class).size(), "the other containers didn't change");
    }

    @Test
    @DisplayName("a dropped item lies where the server has the player, seen by them alone for a minute, then by all")
    void dropVisibility() {
        enter("alice", 1, stored(ContainerKind.BACKPACK, 0, LOGS, 1));
        enter("bob", 2, List.of());
        tick();
        rules.drop("alice", presence("alice"), new ClientPacket.DropItem(0, LOGS));
        tick();
        assertEquals(List.of(LOGS), shownItems("alice"));
        assertEquals(List.of(), shownItems("bob"));
        ticks(GroundItems.PRIVATE_TICKS);
        assertEquals(List.of(LOGS), shownItems("bob"));
        assertEquals(START, ground("bob").shown().getFirst().tile());
        ticks(GroundItems.LIFETIME_TICKS - GroundItems.PRIVATE_TICKS);
        assertFalse(ground("alice").hidden().isEmpty(), "it disappears for everyone");
        assertFalse(ground("bob").hidden().isEmpty());
    }

    @Test
    @DisplayName("a drop the backpack doesn't match, or of an item that can't be dropped, changes nothing")
    void badDrops() {
        enter("alice", 1, List.of(new StoredItem(ContainerKind.BACKPACK, 0, LOGS, 1),
            new StoredItem(ContainerKind.BACKPACK, 1, QUEST_ITEM, 1)));
        tick();
        sent.clear();
        rules.drop("alice", presence("alice"), new ClientPacket.DropItem(0, SWORD));
        rules.drop("alice", presence("alice"), new ClientPacket.DropItem(40, LOGS));
        rules.drop("alice", presence("alice"), new ClientPacket.DropItem(1, QUEST_ITEM));
        tick();
        assertEquals(2, held("alice").backpack().getItems().length - held("alice").backpack().getFreeSlots());
        assertEquals(List.of(), shownItems("alice"));
        assertEquals(new SlotContents(0, LOGS, 1), container("alice", ContainerKind.BACKPACK).slots().getFirst(),
            "the whole backpack is sent again to put the game right");
    }

    @Test
    @DisplayName("a pick-up waits for the player to stop walking, then needs them within reach")
    void pickUpReach() {
        enter("alice", 1, stored(ContainerKind.BACKPACK, 0, LOGS, 1));
        tick();
        rules.drop("alice", presence("alice"), new ClientPacket.DropItem(0, LOGS));
        tick();
        var uid = ground("alice").shown().getFirst().uid();
        places.walk("alice", new ClientPacket.WalkRoute(2, START, List.of(new TilePoint(6, 5), new TilePoint(7, 5),
            new TilePoint(8, 5))));
        rules.take("alice", new ClientPacket.TakeGroundItem(uid));
        tick();
        assertEquals(0, held("alice").backpack().count(LOGS), "still walking");
        ticks(2);
        assertTrue(messages("alice").contains(ItemRules.TOO_FAR));
        places.walk("alice", new ClientPacket.WalkRoute(3, new TilePoint(8, 5), List.of(new TilePoint(7, 5))));
        rules.take("alice", new ClientPacket.TakeGroundItem(uid));
        ticks(2);
        assertEquals(1, held("alice").backpack().count(LOGS));
        assertEquals(List.of(uid), ground("alice").hidden());
    }

    @Test
    @DisplayName("a pick-up needs room in the backpack, and an item the player can see")
    void pickUpRoom() {
        enter("alice", 1, stored(ContainerKind.BACKPACK, 0, LOGS, 1));
        enter("bob", 2, IntStream.range(0, BACKPACK_SLOTS).mapToObj(slot -> new StoredItem(ContainerKind.BACKPACK, slot, LOGS, 1))
            .toList());
        tick();
        rules.drop("alice", presence("alice"), new ClientPacket.DropItem(0, LOGS));
        tick();
        var uid = ground("alice").shown().getFirst().uid();
        rules.take("bob", new ClientPacket.TakeGroundItem(uid));
        tick();
        assertTrue(messages("bob").isEmpty(), "bob can't see it yet, so nothing happens");
        ticks(GroundItems.PRIVATE_TICKS);
        rules.take("bob", new ClientPacket.TakeGroundItem(uid));
        tick();
        assertTrue(messages("bob").contains(ItemRules.NO_ROOM_TO_TAKE));
    }

    @Test
    @DisplayName("equipping swaps the worn item back into the backpack; unequipping needs room")
    void equipping() {
        enter("alice", 1, List.of(new StoredItem(ContainerKind.BACKPACK, 0, SWORD, 1),
            new StoredItem(ContainerKind.BACKPACK, 1, AXE, 1), new StoredItem(ContainerKind.BACKPACK, 2, LOGS, 1)));
        rules.equip("alice", new ClientPacket.Equip(0, SWORD), _ -> 1);
        rules.equip("alice", new ClientPacket.Equip(1, AXE), _ -> 1);
        rules.equip("alice", new ClientPacket.Equip(2, LOGS), _ -> 1);
        tick();
        assertEquals(AXE, held("alice").equipment().getEquippedItem(EquipmentSlot.WEAPON).getId());
        assertEquals(SWORD, held("alice").backpack().getItemFromSlot(0).getId());
        assertTrue(messages("alice").contains(ItemRules.CANT_EQUIP));
        IntStream.range(3, BACKPACK_SLOTS).forEach(slot -> held("alice").backpack().setSlot(slot, definitions.stack(LOGS, 1).orElseThrow()));
        held("alice").backpack().setSlot(1, definitions.stack(LOGS, 1).orElseThrow());
        rules.unequip("alice", new ClientPacket.Unequip(EquipmentSlot.WEAPON));
        tick();
        assertTrue(messages("alice").contains(ItemRules.NO_ROOM_TO_REMOVE));
        held("alice").backpack().removeFromSlot(1);
        rules.unequip("alice", new ClientPacket.Unequip(EquipmentSlot.WEAPON));
        assertNull(held("alice").equipment().getEquippedItem(EquipmentSlot.WEAPON));
        assertEquals(AXE, held("alice").backpack().getItemFromSlot(1).getId());
    }

    @Test
    @DisplayName("food is eaten and potions drunk one at a time, healing by their amount; other items do nothing")
    void consume() {
        enter("alice", 1, List.of(new StoredItem(ContainerKind.BACKPACK, 0, FISH, 1),
            new StoredItem(ContainerKind.BACKPACK, 1, POTION, 1), new StoredItem(ContainerKind.BACKPACK, 2, LOGS, 1)));
        assertEquals(OptionalInt.of(3), rules.consume("alice", new ClientPacket.Consume(0, FISH)));
        assertEquals(OptionalInt.of(4), rules.consume("alice", new ClientPacket.Consume(1, POTION)));
        assertTrue(rules.consume("alice", new ClientPacket.Consume(2, LOGS)).isEmpty());
        assertTrue(rules.consume("alice", new ClientPacket.Consume(0, FISH)).isEmpty(), "the fish is gone");
        tick();
        assertEquals(List.of("You eat the cooked fish.", "You drink the small health potion.", ItemRules.NOTHING_HAPPENS),
            messages("alice"));
        assertEquals(0, held("alice").backpack().count(FISH));
    }

    @Test
    @DisplayName("an item is worn only by a player with the level it needs")
    void wearRequirements() {
        enter("alice", 1, stored(ContainerKind.BACKPACK, 0, SWORD, 1));
        definitions.definition(SWORD).orElseThrow().setRequiredSkill("ATTACK");
        definitions.definition(SWORD).orElseThrow().setRequiredLevel(10);
        rules.equip("alice", new ClientPacket.Equip(0, SWORD), _ -> 9);
        tick();
        assertTrue(messages("alice").stream().anyMatch(text -> text.contains("level of 10")), "told what is missing");
        assertNull(held("alice").equipment().getEquippedItem(EquipmentSlot.WEAPON));
        rules.equip("alice", new ClientPacket.Equip(0, SWORD), _ -> 10);
        assertEquals(SWORD, held("alice").equipment().getEquippedItem(EquipmentSlot.WEAPON).getId());
    }

    @Test
    @DisplayName("a claim is applied when what it takes is there and what it gives fits")
    void claims() {
        enter("alice", 1, List.of(new StoredItem(ContainerKind.BACKPACK, 0, ItemId.COINS, 10),
            new StoredItem(ContainerKind.EQUIPMENT, EquipmentSlot.QUIVER.ordinal(), ARROWS, 50)));
        rules.claim("alice", new ClientPacket.ItemsChanged(1, ContainerKind.BACKPACK,
            List.of(new ItemAmount(ItemId.COINS, 4)), List.of(new ItemAmount(LOGS, 2))));
        rules.claim("alice", new ClientPacket.ItemsChanged(2, ContainerKind.EQUIPMENT,
            List.of(new ItemAmount(ARROWS, 1)), List.of()));
        assertEquals(6, held("alice").backpack().count(ItemId.COINS));
        assertEquals(2, held("alice").backpack().count(LOGS));
        assertEquals(49, held("alice").equipment().getEquippedItem(EquipmentSlot.QUIVER).getQuantity());
    }

    @Test
    @DisplayName("every claim is answered with its number, even one that changed nothing or was turned down")
    void claimsAnswered() {
        enter("alice", 1, stored(ContainerKind.BACKPACK, 0, ItemId.COINS, 10));
        tick();
        rules.claim("alice", new ClientPacket.ItemsChanged(7, ContainerKind.BACKPACK, List.of(), List.of()));
        tick();
        assertEquals(7, packets("alice", ServerPacket.ContainerUpdate.class).getLast().ack());
        rules.claim("alice", new ClientPacket.ItemsChanged(8, ContainerKind.BANK,
            List.of(new ItemAmount(LOGS, 1)), List.of()));
        tick();
        var answer = packets("alice", ServerPacket.ContainerUpdate.class).getLast();
        assertEquals(8, answer.ack());
        assertEquals(ContainerKind.BANK, answer.container(), "a turned-down claim's container is sent again");
        sent.clear();
        tick();
        assertTrue(packets("alice", ServerPacket.ContainerUpdate.class).isEmpty(), "nothing new to answer");
    }

    @Test
    @DisplayName("a claim that takes what isn't there, or gives what doesn't fit, changes nothing")
    void badClaims() {
        enter("alice", 1, stored(ContainerKind.BACKPACK, 0, ItemId.COINS, 10));
        rules.claim("alice", new ClientPacket.ItemsChanged(3, ContainerKind.BACKPACK,
            List.of(new ItemAmount(ItemId.COINS, 4)), List.of(new ItemAmount(LOGS, BACKPACK_SLOTS))));
        rules.claim("alice", new ClientPacket.ItemsChanged(4, ContainerKind.BACKPACK,
            List.of(new ItemAmount(ItemId.COINS, 11)), List.of()));
        rules.claim("alice", new ClientPacket.ItemsChanged(5, ContainerKind.BACKPACK,
            List.of(), List.of(new ItemAmount(ItemId.COINS, -5))));
        rules.claim("alice", new ClientPacket.ItemsChanged(6, ContainerKind.BACKPACK,
            List.of(), List.of(new ItemAmount(999, 1))));
        assertEquals(10, held("alice").backpack().count(ItemId.COINS));
        assertEquals(0, held("alice").backpack().count(LOGS));
    }

    @Test
    @DisplayName("a kill drops what the server rolls, where the NPC fell, for the killer first")
    void kills() {
        enter("alice", 1, List.of());
        enter("bob", 2, List.of());
        tick();
        rules.loot("alice", presence("alice").region(), COW, new TilePoint(6, 5));
        tick();
        var shown = ground("alice").shown();
        assertEquals(List.of(new ServerPacket.GroundStack(shown.getFirst().uid(), ItemId.COINS, 3, new TilePoint(6, 5))),
            shown);
        assertEquals(List.of(), shownItems("bob"));
    }

    private void enter(String name, long accountId, List<StoredItem> stored) {
        rules.enter(name, accountId, false, stored);
        places.enter(name, name);
        places.place(name, new ClientPacket.Place(1, WEST_REGION, START));
    }

    private void tick() {
        places.tick();
        rules.tick(places::presence);
        rules.sync(places::presence, (name, packet) -> sent.computeIfAbsent(name, _ -> new ArrayList<>()).add(packet));
    }

    private void ticks(int count) {
        for (var i = 0; i < count; i++) {
            tick();
        }
    }

    private Presence presence(String name) {
        return places.presence(name).orElseThrow();
    }

    private PlayerItems held(String name) {
        return rules.owned(name).orElseThrow().items();
    }

    private <P extends ServerPacket> List<P> packets(String name, Class<P> type) {
        return sent.getOrDefault(name, List.of()).stream().filter(type::isInstance).map(type::cast).toList();
    }

    private ServerPacket.ContainerUpdate container(String name, ContainerKind kind) {
        return packets(name, ServerPacket.ContainerUpdate.class).stream().filter(update -> update.container() == kind)
            .toList().getLast();
    }

    private ServerPacket.GroundItemUpdate ground(String name) {
        return packets(name, ServerPacket.GroundItemUpdate.class).getLast();
    }

    /** @return the items of every ground item the player was shown, in the order they were shown */
    private List<Integer> shownItems(String name) {
        return packets(name, ServerPacket.GroundItemUpdate.class).stream()
            .flatMap(update -> update.shown().stream()).map(ServerPacket.GroundStack::itemId).toList();
    }

    private List<String> messages(String name) {
        return packets(name, ServerPacket.GameMessage.class).stream().map(ServerPacket.GameMessage::text).toList();
    }

    private static List<StoredItem> stored(ContainerKind kind, int slot, int itemId, int amount) {
        return List.of(new StoredItem(kind, slot, itemId, amount));
    }

    private static ItemDefinition item(int id, boolean stackable) {
        var definition = new ItemDefinition(id);
        definition.setStackable(stackable);
        return definition;
    }

    private static ItemDefinition equippable(int id, EquipmentSlot slot, boolean stackable) {
        var definition = item(id, stackable);
        definition.setEquippable(true);
        definition.setEquipSlot(slot.ordinal());
        return definition;
    }

    private static ItemDefinition food(int id, String name, String action, int healing) {
        var definition = item(id, false);
        definition.setName(name);
        definition.getBackpackActions()[0] = action;
        definition.setHealAmount(healing);
        return definition;
    }

    private static ItemDefinition undroppable() {
        var definition = item(QUEST_ITEM, false);
        definition.getBackpackActions()[3] = "Destroy";
        return definition;
    }

    private static NpcDropDefinition drop(int npcId, int itemId, int amount) {
        var drop = new NpcDropDefinition(npcId);
        drop.setNpcId(npcId);
        drop.setItemId(itemId);
        drop.setRarity("ALWAYS");
        drop.setMinAmount(amount);
        drop.setMaxAmount(amount);
        return drop;
    }
}
