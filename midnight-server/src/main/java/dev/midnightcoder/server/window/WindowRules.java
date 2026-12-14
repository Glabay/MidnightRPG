package dev.midnightcoder.server.window;

import dev.midnightcoder.server.item.PlayerItems;
import dev.midnightcoder.server.npc.NpcRules;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.shop.Shop;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.*;
import java.util.function.BiConsumer;

/**
 * The bank and shop windows: opens one when a player chooses Bank or Trade on an NPC near them, closes it when they
 * walk away, and carries out each transfer while it is open. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class WindowRules<K> {
    static final String NOTHING_HAPPENS = "Nothing interesting happens.";
    static final String TOO_FAR = "You can't reach them from there.";
    static final String NOTHING_TO_TRADE = "They have nothing to trade.";
    static final String NO_ROOM = "You don't have enough inventory space.";
    static final String BANK_FULL = "Your bank is full.";
    /** As near as the game lets the player choose an NPC's option from. */
    private static final int REACH_SQUARED = 2 * 2;
    /** How far, in tiles each way, the player can stray from the NPC before the window closes. */
    private static final int STAY_DISTANCE = 3;

    /** What the windows need of a player. */
    public interface Players<K> {
        Optional<Presence> presence(K key);

        Optional<PlayerItems> items(K key);

        /** The player's bank just opened. */
        void bankOpened(K key);

        /** The player, near enough, chose to talk to the NPC. */
        void talkTo(K key, ServerNpc npc);
    }

    /** An open window: the bank when {@code shop} is empty. */
    private record Open(
        ServerNpc npc,
        Optional<Shop> shop
    ) {}

    private final NpcRules<K> npcs;
    private final ServerShops shops;
    private final Players<K> players;
    private final Map<K, Viewer> viewers = new LinkedHashMap<>();

    public WindowRules(NpcRules<K> npcs, ServerShops shops, Players<K> players) {
        this.npcs = npcs;
        this.shops = shops;
        this.players = players;
    }

    /** Opens the bank or shop, or starts a conversation, once the player has stopped walking, if the NPC is then near enough. */
    public void npcOption(K key, ClientPacket.NpcOption option) {
        viewer(key).pending = option;
    }

    /** Forgets an option still waiting for the player to stop, as when they walk somewhere else. */
    public void stop(K key) {
        var viewer = viewers.get(key);
        if (viewer != null) {
            viewer.pending = null;
        }
    }

    /** The player closed their window themselves. */
    public void close(K key) {
        var viewer = viewers.get(key);
        if (viewer != null) {
            viewer.shut();
        }
    }

    public void leave(K key) {
        viewers.remove(key);
    }

    public void bankTransfer(K key, ClientPacket.BankTransfer transfer) {
        var viewer = viewers.get(key);
        if (viewer == null || ! viewer.isBankOpen() || transfer.amount() <= 0) {
            return;
        }
        players.items(key)
            .ifPresent(items -> {
                switch (transfer.move()) {
                    case WITHDRAW -> withdraw(viewer, items, transfer);
                    case DEPOSIT -> deposit(viewer, items, backpackItem(items, transfer.slot(), transfer.itemId()), transfer.amount());
                }
            });
    }

    private static void withdraw(Viewer viewer, PlayerItems items, ClientPacket.BankTransfer transfer) {
        var bank = items.bank();
        var stack = bank.getItem(transfer.slot());
        if (stack == null || stack.getId() != transfer.itemId()) {
            return;
        }
        var wanted = Math.min(transfer.amount(), stack.getQuantity());
        if (bank.withdrawTo(items.backpack(), transfer.slot(), wanted) < wanted) {
            viewer.say(NO_ROOM);
        }
    }

    private static void deposit(Viewer viewer, PlayerItems items, Optional<Item> item, int amount) {
        item.ifPresent(found -> {
            var moved = items.bank()
                .depositFrom(items.backpack(), found.getDefinition(), amount);
            if (moved == 0) {
                viewer.say(BANK_FULL);
            }
        });
    }

    /** Puts every backpack stack in the bank, as far as it has room. */
    public void depositBackpack(K key) {
        var viewer = viewers.get(key);
        if (viewer == null || ! viewer.isBankOpen()) {
            return;
        }
        players.items(key)
            .ifPresent(items -> {
                var full = false;
                for (var item : items.backpack()
                    .getItems()) {
                    if (item != null && items.bank()
                                            .depositFrom(items.backpack(), item.getDefinition(), Integer.MAX_VALUE) == 0) {
                        full = true;
                    }
                }
                if (full) {
                    viewer.say(BANK_FULL);
                }
            });
    }

    public void shopTrade(K key, ClientPacket.ShopTrade trade) {
        var viewer = viewers.get(key);
        var shop = viewer == null
            ? Optional.<Shop>empty()
            : viewer.shop();
        if (shop.isEmpty() || trade.amount() <= 0) {
            return;
        }
        players.items(key)
            .ifPresent(items -> {
                var backpack = items.backpack();
                var done = switch (trade.move()) {
                    case BUY -> stockLine(shop.get(), trade.slot(), trade.itemId()).map(slot -> shop.get()
                        .sellToPlayer(slot, trade.amount(), backpack));
                    case SELL -> backpackItem(items, trade.slot(), trade.itemId()).map(item -> shop.get()
                        .buyFromPlayer(item.getDefinition(), trade.amount(), backpack));
                };
                done.flatMap(Shop.Trade::problem)
                    .ifPresent(viewer::say);
            });
    }

    private static Optional<Integer> stockLine(Shop shop, int slot, int itemId) {
        var stock = shop.getStock();
        var matches = slot >= 0 && slot < stock.size() && stock.get(slot)
                                                              .getDefinition()
                                                              .getId() == itemId;
        return matches
            ? Optional.of(slot)
            : Optional.empty();
    }

    private static Optional<Item> backpackItem(PlayerItems items, int slot, int itemId) {
        var slots = items.backpack()
            .getItems();
        if (slot < 0 || slot >= slots.length || slots[slot] == null || slots[slot].getId() != itemId) {
            return Optional.empty();
        }
        return Optional.of(slots[slot]);
    }

    /** Restocks the shops, opens windows for players who have stopped by their NPC, and closes those left behind. */
    public void tick() {
        shops.tick();
        viewers.forEach((key, viewer) -> {
            var presence = players.presence(key)
                .filter(Presence::isPlaced);
            if (viewer.pending != null && presence.isPresent() && ! presence.get()
                .isWalking()) {
                var option = viewer.pending;
                viewer.pending = null;
                open(key, viewer, presence.get(), option);
            }
            if (viewer.open != null && ! nearby(viewer.open.npc(), presence)) {
                viewer.shut();
                viewer.outbox.add(new ServerPacket.WindowClosed());
            }
        });
    }

    private void open(K key, Viewer viewer, Presence presence, ClientPacket.NpcOption option) {
        var npc = npcs.alive(presence.region(), option.npcIndex())
            .filter(found -> hasAction(found, option.option()));
        if (npc.isEmpty()) {
            viewer.say(NOTHING_HAPPENS);
            return;
        }
        if (squaredDistance(
            npc.get()
                .tile(), presence.tile()
        ) > REACH_SQUARED) {
            viewer.say(TOO_FAR);
            return;
        }
        switch (option.option()
            .strip()
            .toLowerCase(Locale.ROOT)) {
            case "bank" -> openBank(key, npc.get());
            case "trade" -> openShop(key, npc.get());
            case "talk-to" -> players.talkTo(key, npc.get());
            default -> viewer.say(NOTHING_HAPPENS);
        }
    }

    /** Shows the player their bank, kept by the banker; as a conversation with them ends. */
    public void openBank(K key, ServerNpc banker) {
        viewer(key).show(new Open(banker, Optional.empty()), new ServerPacket.WindowOpened(ServerPacket.WindowKind.BANK, banker.index(), "", false));
        players.bankOpened(key);
    }

    /** Shows the player the shopkeeper's shop, if they keep one; as a conversation with them ends. */
    public void openShop(K key, ServerNpc shopkeeper) {
        var viewer = viewer(key);
        shops.forNpc(shopkeeper.npcId())
            .ifPresentOrElse(
                shop -> viewer.show(
                    new Open(shopkeeper, Optional.of(shop)), new ServerPacket.WindowOpened(
                        ServerPacket.WindowKind.SHOP, shopkeeper.index(), shop.getDefinition()
                        .getName(), shop.getDefinition()
                            .isGeneralStore()
                    )
                ), () -> viewer.say(NOTHING_TO_TRADE)
            );
    }

    private static boolean nearby(ServerNpc npc, Optional<Presence> presence) {
        return npc.isAlive() && presence.filter(found -> found.region() == npc.region())
            .map(found -> Math.max(
                Math.abs(found.tile()
                             .x() - npc.tile()
                             .x()), Math.abs(found.tile()
                                                 .y() - npc.tile()
                                                 .y())
            ) <= STAY_DISTANCE)
            .orElse(false);
    }

    private static boolean hasAction(ServerNpc npc, String option) {
        return Arrays.stream(npc.definition()
                                 .getActions())
            .anyMatch(action -> action != null && ! action.isBlank() && action.strip()
                .equalsIgnoreCase(option.strip()));
    }

    private static int squaredDistance(TilePoint a, TilePoint b) {
        var dx = a.x() - b.x();
        var dy = a.y() - b.y();
        return dx * dx + dy * dy;
    }

    /** Tells each player their window opened or closed, the stock of an open shop when it changed, and messages. */
    public void sync(BiConsumer<K, ServerPacket> send) {
        viewers.forEach((key, viewer) -> {
            viewer.outbox.forEach(packet -> send.accept(key, packet));
            viewer.outbox.clear();
            viewer.shop()
                .ifPresent(shop -> {
                    var stock = shop.getStock()
                        .stream()
                        .map(line -> new ServerPacket.StockLine(
                            line.getDefinition()
                                .getId(), line.getAmount(), line.getBaseAmount()
                        ))
                        .toList();
                    if (! stock.equals(viewer.stockSent)) {
                        viewer.stockSent = stock;
                        send.accept(key, new ServerPacket.ShopStock(stock));
                    }
                });
        });
    }

    private Viewer viewer(K key) {
        return viewers.computeIfAbsent(key, _ -> new Viewer());
    }

    /** One player's window, and what they are still to be told. */
    private static final class Viewer {
        private Open open;
        private ClientPacket.NpcOption pending;
        private List<ServerPacket.StockLine> stockSent;
        private final List<ServerPacket> outbox = new ArrayList<>();

        private boolean isBankOpen() {
            return open != null && open.shop()
                .isEmpty();
        }

        private Optional<Shop> shop() {
            return open == null
                ? Optional.empty()
                : open.shop();
        }

        private void show(Open window, ServerPacket.WindowOpened opened) {
            open = window;
            stockSent = null;
            outbox.add(opened);
        }

        private void shut() {
            open = null;
            stockSent = null;
        }

        private void say(String text) {
            outbox.add(new ServerPacket.GameMessage(text));
        }
    }
}
