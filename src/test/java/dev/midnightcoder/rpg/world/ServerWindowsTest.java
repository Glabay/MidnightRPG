package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.content.bank.Banking;
import dev.midnightcoder.rpg.content.shop.ShopTrading;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.npc.impl.Banker;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.net.ConnectionWindows;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that the game asks the server to open the bank and shops and to move their items, and shows what it sends.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ServerWindowsTest {
    private static final int BANKER_INDEX = 7;

    private final List<ClientPacket> requests = new ArrayList<>();
    private GameWorld world;
    private Player player;
    private Banker banker;

    @BeforeEach
    void setUp() {
        AssetManager.getInstance().loadAssets();
        var cache = CacheReader.getInstance();
        var groundItems = new GroundItemManager();
        var dialogues = new DialogueManager(cache);
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, dialogues, new SaveManager(),
            new ProjectileManager());
        world = new GameWorld(services);
        dialogues.setContext(world);
        player = world.start(true, "Glabay");
        player.setServerWindows(new ConnectionWindows(requests::add));
        banker = new Banker(player.getTile().x(), player.getTile().y(), player.getCurrentMap(), services.npcManager(), world);
        banker.runByServer(BANKER_INDEX);
    }

    @Test
    @DisplayName("the bank opens when the server says so, and its deposits are asked of the server")
    void bank() {
        world.openBank(player, banker);
        assertEquals(List.of(new ClientPacket.NpcOption(BANKER_INDEX, "Bank")), requests);
        assertFalse(player.getInterfaces().isBankOpen(), "the game waits for the server to open it");

        world.showBank(player, banker);
        var slot = player.getBackpack().findSlot(ItemId.COINS);
        var coins = player.getBackpack().count(ItemId.COINS);
        new Banking().deposit(player, slot, "Deposit-5");
        new Banking().depositBackpack(player);

        assertEquals(List.of(new ClientPacket.NpcOption(BANKER_INDEX, "Bank"),
            new ClientPacket.BankTransfer(ClientPacket.BankMove.DEPOSIT, slot, ItemId.COINS, 5),
            new ClientPacket.DepositBackpack()), requests);
        assertEquals(coins, player.getBackpack().count(ItemId.COINS), "the server moves the coins");
    }

    @Test
    @DisplayName("a shop shows the stock the server sends, and buying from it is asked of the server")
    void shop() {
        world.showShop(player, "Log Shop", false, banker);
        var shop = player.getInterfaces().getOpenShop().orElseThrow();
        shop.replaceStock(List.of(new ServerPacket.StockLine(ItemId.NORMAL_LOGS, 3, 5)));
        assertEquals(3, shop.getStock().getFirst().getAmount());
        assertTrue(shop.buys(shop.getStock().getFirst().getDefinition()), "it buys back what it usually stocks");

        new ShopTrading().onStockOption(player, 0, "Buy-1");
        assertEquals(List.of(new ClientPacket.ShopTrade(ClientPacket.ShopMove.BUY, 0, ItemId.NORMAL_LOGS, 1)), requests);
        assertEquals(3, shop.getStock().getFirst().getAmount(), "the server sells the logs");
        assertEquals(0, player.getBackpack().count(ItemId.NORMAL_LOGS));
    }
}
