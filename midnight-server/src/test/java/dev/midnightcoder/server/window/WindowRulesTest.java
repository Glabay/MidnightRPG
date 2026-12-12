package dev.midnightcoder.server.window;

import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.item.PlayerItems;
import dev.midnightcoder.server.npc.NpcRules;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

import static dev.midnightcoder.server.TestServers.BANKER;
import static dev.midnightcoder.server.TestServers.SHOPKEEPER;
import static dev.midnightcoder.server.TestServers.SHOP_LOGS;
import static dev.midnightcoder.server.TestServers.SPAWN;
import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for opening, using and closing the bank and shops on the server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Window rules")
class WindowRulesTest {
    private static final TilePoint AWAY = new TilePoint(10, 6);

    private final FakePlayers players = new FakePlayers();
    private final Map<String, List<ServerPacket>> sent = new HashMap<>();
    /** The stock each player was last sent, however many ticks ago. */
    private final Map<String, List<ServerPacket.StockLine>> lastStock = new HashMap<>();
    private NpcRules<String> npcs;
    private WindowRules<String> rules;
    private ItemDefinitions items;

    @BeforeEach
    void setUp(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        var world = ServerWorld.load(cache);
        var database = DatabaseManager.readOnly(cache);
        items = ItemDefinitions.load(cache);
        npcs = new NpcRules<>(world, database.loadNpcSpawns(), database.loadNpcs(), new Random(1));
        players.places = new WorldRules<>(world);
        rules = new WindowRules<>(npcs, new ServerShops(database.loadShops(), items), players);
    }

    @Test
    @DisplayName("the bank opens beside the banker, and moves items both ways while it is open")
    void banking() {
        enter("alice", SPAWN);
        rules.npcOption("alice", new ClientPacket.NpcOption(index(BANKER), "Bank"));
        tick();
        assertEquals(ServerPacket.WindowKind.BANK, opened("alice").kind());
        assertEquals(List.of("alice"), players.banksOpened);

        var backpack = players.items.get("alice").backpack();
        var coins = backpack.count(ItemId.COINS);
        var slot = slotOf(backpack.getItems(), ItemId.COINS);
        rules.bankTransfer("alice", new ClientPacket.BankTransfer(ClientPacket.BankMove.DEPOSIT, slot, ItemId.COINS, 10));
        var bank = players.items.get("alice").bank();
        assertEquals(10, bank.count(ItemId.COINS));
        assertEquals(coins - 10, backpack.count(ItemId.COINS));

        rules.bankTransfer("alice", new ClientPacket.BankTransfer(ClientPacket.BankMove.WITHDRAW, bank.findSlot(ItemId.COINS),
            ItemId.COINS, Integer.MAX_VALUE));
        assertEquals(0, bank.count(ItemId.COINS));
        assertEquals(coins, backpack.count(ItemId.COINS));

        rules.depositBackpack("alice");
        assertTrue(Arrays.stream(backpack.getItems()).allMatch(Objects::isNull));
    }

    @Test
    @DisplayName("nothing opens for an option the NPC hasn't got or from too far away, and nothing moves while shut")
    void refused() {
        enter("alice", SPAWN);
        rules.npcOption("alice", new ClientPacket.NpcOption(index(BANKER), "Trade"));
        tick();
        assertEquals(List.of(new ServerPacket.GameMessage(WindowRules.NOTHING_HAPPENS)), sent.get("alice"));

        place("alice", AWAY);
        rules.npcOption("alice", new ClientPacket.NpcOption(index(BANKER), "Bank"));
        tick();
        assertEquals(List.of(new ServerPacket.GameMessage(WindowRules.TOO_FAR)), sent.get("alice"));

        var backpack = players.items.get("alice").backpack();
        var coins = backpack.count(ItemId.COINS);
        rules.bankTransfer("alice", new ClientPacket.BankTransfer(ClientPacket.BankMove.DEPOSIT,
            slotOf(backpack.getItems(), ItemId.COINS), ItemId.COINS, 1));
        assertEquals(coins, backpack.count(ItemId.COINS));
    }

    @Test
    @DisplayName("talking to an NPC waits until the player is near them, as the bank and shops do")
    void talkTo() {
        enter("alice", SPAWN);
        place("alice", AWAY);
        rules.npcOption("alice", new ClientPacket.NpcOption(index(SHOPKEEPER), "Talk-to"));
        tick();
        assertEquals(List.of(), players.talkedTo);

        place("alice", SPAWN);
        rules.npcOption("alice", new ClientPacket.NpcOption(index(SHOPKEEPER), "Talk-to"));
        tick();
        assertEquals(List.of(SHOPKEEPER), players.talkedTo);
    }

    @Test
    @DisplayName("one player's purchase empties the shelf for everyone, until the shop restocks")
    void sharedStock() {
        enter("alice", SPAWN);
        enter("bob", SPAWN);
        for (var name : List.of("alice", "bob")) {
            rules.npcOption(name, new ClientPacket.NpcOption(index(SHOPKEEPER), "Trade"));
        }
        tick();
        assertEquals(ServerPacket.WindowKind.SHOP, opened("bob").kind());
        assertEquals(List.of(new ServerPacket.StockLine(ItemId.NORMAL_LOGS, SHOP_LOGS, SHOP_LOGS)), stock("bob"));

        rules.shopTrade("alice", new ClientPacket.ShopTrade(ClientPacket.ShopMove.BUY, 0, ItemId.NORMAL_LOGS, 2));
        tick();
        assertEquals(2, players.items.get("alice").backpack().count(ItemId.NORMAL_LOGS));
        assertEquals(List.of(new ServerPacket.StockLine(ItemId.NORMAL_LOGS, SHOP_LOGS - 2, SHOP_LOGS)), stock("bob"));

        for (var tick = 0; tick < ServerShops.RESTOCK_TICKS; tick++) {
            tick();
        }
        assertEquals(List.of(new ServerPacket.StockLine(ItemId.NORMAL_LOGS, SHOP_LOGS - 1, SHOP_LOGS)), lastStock.get("bob"));
    }

    @Test
    @DisplayName("walking away from the NPC closes the window, after which nothing more is traded")
    void walkingAway() {
        enter("alice", SPAWN);
        rules.npcOption("alice", new ClientPacket.NpcOption(index(SHOPKEEPER), "Trade"));
        tick();
        place("alice", AWAY);
        tick();
        assertEquals(List.of(new ServerPacket.WindowClosed()), sent.get("alice"));

        rules.shopTrade("alice", new ClientPacket.ShopTrade(ClientPacket.ShopMove.BUY, 0, ItemId.NORMAL_LOGS, 1));
        assertEquals(0, players.items.get("alice").backpack().count(ItemId.NORMAL_LOGS));
    }

    private void enter(String name, TilePoint tile) {
        players.places.enter(name, name);
        place(name, tile);
        players.items.put(name, PlayerItems.starter(items));
    }

    private void place(String name, TilePoint tile) {
        players.places.place(name, new ClientPacket.Place(1, WEST_REGION, tile));
    }

    /** Runs a tick and keeps only what it sent. */
    private void tick() {
        sent.clear();
        rules.tick();
        rules.sync((key, packet) -> {
            sent.computeIfAbsent(key, _ -> new ArrayList<>()).add(packet);
            if (packet instanceof ServerPacket.ShopStock(var stock)) {
                lastStock.put(key, stock);
            }
        });
    }

    private ServerPacket.WindowOpened opened(String name) {
        return sent.get(name).stream().filter(ServerPacket.WindowOpened.class::isInstance)
            .map(ServerPacket.WindowOpened.class::cast).findFirst().orElseThrow();
    }

    private List<ServerPacket.StockLine> stock(String name) {
        return sent.get(name).stream().filter(ServerPacket.ShopStock.class::isInstance)
            .map(packet -> ((ServerPacket.ShopStock) packet).stock()).findFirst().orElseThrow();
    }

    private int index(int npcId) {
        var region = players.places.presence("alice").orElseThrow().region();
        return npcs.in(region).stream().filter(npc -> npc.npcId() == npcId).findFirst().orElseThrow().index();
    }

    private static int slotOf(Item[] slots, int itemId) {
        for (var slot = 0; slot < slots.length; slot++) {
            if (slots[slot] != null && slots[slot].getId() == itemId) {
                return slot;
            }
        }
        throw new AssertionError("no item " + itemId);
    }

    private static final class FakePlayers implements WindowRules.Players<String> {
        private WorldRules<String> places;
        private final Map<String, PlayerItems> items = new HashMap<>();
        private final List<String> banksOpened = new ArrayList<>();
        private final List<Integer> talkedTo = new ArrayList<>();

        @Override
        public Optional<Presence> presence(String key) {
            return places.presence(key);
        }

        @Override
        public Optional<PlayerItems> items(String key) {
            return Optional.ofNullable(items.get(key));
        }

        @Override
        public void bankOpened(String key) {
            banksOpened.add(key);
        }

        @Override
        public void talkTo(String key, ServerNpc npc) {
            talkedTo.add(npc.npcId());
        }
    }
}
