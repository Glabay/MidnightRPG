package dev.midnightcoder.server.item;

import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.WearRequirement;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Whose items are whose: each logged-in player's containers, from login until they leave, when they are handed
 * back to be kept, and the items on the ground. Checks every drop, pick-up, equip and unequip the game asks for,
 * and tells each player what their containers hold and what ground items they can see. Used only on the game
 * thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ItemRules<K> {
    private static final Logger log = LoggerFactory.getLogger(ItemRules.class);
    static final String CANT_EQUIP = "You can't equip that.";
    static final String NO_ROOM_TO_REMOVE = "You don't have enough backpack space to remove that.";
    static final String NO_ROOM_TO_TAKE = "You don't have enough backpack space to pick that up.";
    static final String TOO_FAR = "You are too far away to pick that up.";
    /** The game picks up from a tile or two away, as far as it lets the player click from. */
    static final String NOTHING_HAPPENS = "Nothing interesting happens.";
    private static final int REACH_SQUARED = 2 * 2;
    private static final List<ContainerKind> CONTAINERS = List.of(ContainerKind.BACKPACK, ContainerKind.EQUIPMENT, ContainerKind.BANK);

    /** A player's items and the account they belong to. */
    public record Owned(
        long accountId,
        PlayerItems items
    ) {}

    private final ItemDefinitions definitions;
    private final NpcLoot loot;
    private final Random random;
    private final GroundItems ground = new GroundItems();
    private final Map<K, Holder> players = new LinkedHashMap<>();
    private long now;

    public ItemRules(ItemDefinitions definitions, NpcLoot loot, Random random) {
        this.definitions = definitions;
        this.loot = loot;
        this.random = random;
    }

    /** Gives a player who just logged in their stored items, or the starter pack for a new character. */
    public PlayerItems enter(K key, long accountId, boolean newAccount, List<StoredItem> stored) {
        var items = newAccount
            ? PlayerItems.starter(definitions)
            : PlayerItems.restore(definitions, stored);
        players.put(key, new Holder(accountId, items));
        return items;
    }

    public Optional<Owned> owned(K key) {
        return Optional.ofNullable(players.get(key))
            .map(Holder::owned);
    }

    /** @return the items of a player who is leaving, to be kept */
    public Optional<Owned> leave(K key) {
        return Optional.ofNullable(players.remove(key))
            .map(Holder::owned);
    }

    /** Drops a whole backpack stack where the server has the player, for them alone to see at first. */
    public void drop(K key, Presence presence, ClientPacket.DropItem drop) {
        var holder = players.get(key);
        if (holder == null || ! presence.isPlaced()) {
            return;
        }
        var backpack = holder.items.backpack();
        var item = holding(backpack.getItems(), drop.slot(), drop.itemId());
        if (item == null || ! hasAction(item, "drop")) {
            holder.resync(ContainerKind.BACKPACK);
            return;
        }
        backpack.removeFromSlot(drop.slot());
        ground.add(
            presence.region()
                .id(), presence.tile(), item.getId(), item.getQuantity(), holder.accountId
        );
    }

    /** Picks the ground item up once the player has stopped walking, if it is then within reach. */
    public void take(K key, ClientPacket.TakeGroundItem take) {
        var holder = players.get(key);
        if (holder != null) {
            holder.pendingTake = take.uid();
        }
    }

    /** Wears the backpack item, if the player has the levels for it, putting what it replaces back in the backpack. */
    public void equip(K key, ClientPacket.Equip equip, ToIntFunction<SkillType> levels) {
        var holder = players.get(key);
        if (holder == null) {
            return;
        }
        var backpack = holder.items.backpack();
        var item = holding(backpack.getItems(), equip.slot(), equip.itemId());
        if (item == null) {
            holder.resync(ContainerKind.BACKPACK);
            return;
        }
        if (item.getEquipmentSlot()
            .isEmpty()) {
            holder.messages.add(CANT_EQUIP);
            return;
        }
        var missing = WearRequirement.missing(item.getDefinition(), levels);
        if (missing.isPresent()) {
            holder.messages.add(missing.get());
            return;
        }
        backpack.removeFromSlot(equip.slot());
        // The slot just freed always has room for whatever was swapped out.
        holder.items.equipment()
            .equip(item)
            .ifPresent(backpack::add);
    }

    /**
     * Eats or drinks one of the backpack item, if it heals.
     *
     * @return how much it heals by; nothing if it was not there or doesn't heal
     */
    public OptionalInt consume(K key, ClientPacket.Consume consume) {
        var holder = players.get(key);
        if (holder == null) {
            return OptionalInt.empty();
        }
        var backpack = holder.items.backpack();
        var item = holding(backpack.getItems(), consume.slot(), consume.itemId());
        if (item == null) {
            holder.resync(ContainerKind.BACKPACK);
            return OptionalInt.empty();
        }
        var definition = item.getDefinition();
        if (definition.getHealAmount() <= 0) {
            holder.messages.add(NOTHING_HAPPENS);
            return OptionalInt.empty();
        }
        if (item.decrease(1) <= 0) {
            backpack.removeFromSlot(consume.slot());
        }
        var verb = Arrays.stream(definition.getBackpackActions())
            .anyMatch("Drink"::equalsIgnoreCase)
            ? "drink"
            : "eat";
        holder.messages.add("You %s the %s.".formatted(
            verb, definition.getName()
                .toLowerCase(Locale.ROOT)
        ));
        return OptionalInt.of(definition.getHealAmount());
    }

    public void unequip(K key, ClientPacket.Unequip unequip) {
        var holder = players.get(key);
        if (holder == null) {
            return;
        }
        var equipment = holder.items.equipment();
        var item = equipment.getEquippedItem(unequip.slot());
        if (item == null) {
            holder.resync(ContainerKind.EQUIPMENT);
            return;
        }
        if (! holder.items.backpack()
            .hasRoomFor(item)) {
            holder.messages.add(NO_ROOM_TO_REMOVE);
            return;
        }
        equipment.unequip(unequip.slot())
            .ifPresent(holder.items.backpack()::add);
    }

    /** Applies what the game's own rules took and gave, if it holds up; otherwise nothing changes. */
    public void claim(K key, ClientPacket.ItemsChanged claim) {
        var holder = players.get(key);
        if (holder == null) {
            return;
        }
        holder.ack = claim.seq();
        var before = holder.items.stored();
        if (! ItemClaims.apply(holder.items, definitions, claim)) {
            log.debug("Turned down a claim for account {}: {}", holder.accountId, claim);
            holder.items = PlayerItems.restore(definitions, before);
            holder.resync(claim.container());
        }
    }

    /** Rolls the drop of an NPC the player killed, where it fell, for them alone to see at first. */
    public void loot(K key, ServerRegion region, int npcId, TilePoint tile) {
        var holder = players.get(key);
        if (holder == null) {
            return;
        }
        var landing = region.nearestWalkable(tile);
        for (var drop : loot.roll(npcId, random)) {
            if (definitions.definition(drop.itemId())
                .isPresent()) {
                ground.add(region.id(), landing, drop.itemId(), drop.amount(), holder.accountId);
            }
            else {
                log.warn("NPC {} dropped item {}, which isn't in the cache", npcId, drop.itemId());
            }
        }
    }

    /** Moves the ground items on a tick, and picks up for players who have reached what they asked for. */
    public void tick(Function<K, Optional<Presence>> presences) {
        now++;
        ground.tick();
        players.forEach((key, holder) -> {
            if (holder.pendingTake != null) {
                presences.apply(key)
                    .filter(presence -> presence.isPlaced() && ! presence.isWalking())
                    .ifPresent(presence -> pickUp(holder, presence));
            }
        });
    }

    private void pickUp(Holder holder, Presence presence) {
        var uid = holder.pendingTake;
        holder.pendingTake = null;
        var found = ground.visible(
            uid, presence.region()
                .id(), holder.accountId
        );
        if (found.isEmpty()) {
            return;
        }
        var pile = found.get();
        if (squaredDistance(pile.tile(), presence.tile()) > REACH_SQUARED) {
            holder.messages.add(TOO_FAR);
            return;
        }
        var stack = definitions.stack(pile.itemId(), pile.amount());
        var backpack = holder.items.backpack();
        if (stack.isEmpty() || backpack.roomFor(stack.get()
                                                    .getDefinition()) < pile.amount()) {
            holder.messages.add(NO_ROOM_TO_TAKE);
            return;
        }
        backpack.add(stack.get());
        ground.remove(uid);
    }

    /** Tells each player what changed in their containers, the ground items around them and anything to read. */
    public void sync(Function<K, Optional<Presence>> presences, BiConsumer<K, ServerPacket> send) {
        players.forEach((key, holder) -> {
            var updates = CONTAINERS.stream()
                .flatMap(kind -> holder.changes(kind)
                    .stream())
                .toList();
            updates.forEach(update -> send.accept(key, update));
            if (updates.isEmpty() && holder.ack != holder.ackSent) {
                // A claim that changed nothing still has to be answered, so the game stops waiting on it.
                send.accept(
                    key,
                    new ServerPacket.ContainerUpdate(
                        holder.ack, ContainerKind.BACKPACK, holder.items.backpack()
                        .getCapacity(), List.of()
                    )
                );
            }
            holder.ackSent = holder.ack;
            presences.apply(key)
                .filter(Presence::isPlaced)
                .flatMap(presence -> holder.groundChanges(
                    ground.visibleIn(
                        presence.region()
                            .id(), holder.accountId
                    ), presence.region()
                        .id()
                ))
                .ifPresent(update -> send.accept(key, update));
            holder.messages.forEach(text -> send.accept(key, new ServerPacket.GameMessage(text)));
            holder.messages.clear();
        });
    }

    private static Item holding(Item[] slots, int slot, int itemId) {
        if (slot < 0 || slot >= slots.length || slots[slot] == null || slots[slot].getId() != itemId) {
            return null;
        }
        return slots[slot];
    }

    private static boolean hasAction(Item item, String action) {
        return Arrays.stream(item.getDefinition()
                                 .getBackpackActions())
            .anyMatch(option -> option != null && option.strip()
                .toLowerCase(Locale.ROOT)
                .equals(action));
    }

    private static int squaredDistance(TilePoint a, TilePoint b) {
        var dx = a.x() - b.x();
        var dy = a.y() - b.y();
        return dx * dx + dy * dy;
    }

    /** One player's items, and what they were last told about them. */
    private static final class Holder {
        private final long accountId;
        private PlayerItems items;
        private final Map<ContainerKind, List<SlotContents>> sent = new EnumMap<>(ContainerKind.class);
        private final List<String> messages = new ArrayList<>();
        private Set<Integer> shown = Set.of();
        private int shownRegion = - 1;
        private Integer pendingTake;
        private int ack;
        private int ackSent;

        private Holder(long accountId, PlayerItems items) {
            this.accountId = accountId;
            this.items = items;
        }

        private Owned owned() {
            return new Owned(accountId, items);
        }

        /** Sends the whole container next time, after the game showed something other than what is there. */
        private void resync(ContainerKind kind) {
            sent.remove(kind);
        }

        private Optional<ServerPacket.ContainerUpdate> changes(ContainerKind kind) {
            var current = items.contents(kind);
            var before = sent.put(kind, current);
            if (before == null) {
                return Optional.of(new ServerPacket.ContainerUpdate(ack, kind, current.size(), current));
            }
            var changed = current.stream()
                .filter(slot -> slot.slot() >= before.size() || ! slot.equals(before.get(slot.slot())))
                .toList();
            if (changed.isEmpty() && current.size() == before.size()) {
                return Optional.empty();
            }
            return Optional.of(new ServerPacket.ContainerUpdate(ack, kind, current.size(), changed));
        }

        private Optional<ServerPacket.GroundItemUpdate> groundChanges(List<GroundItems.Pile> visible, int regionId) {
            var moved = regionId != shownRegion;
            var before = moved
                ? Set.<Integer>of()
                : shown;
            var uids = new HashSet<Integer>();
            var added = new ArrayList<ServerPacket.GroundStack>();
            for (var pile : visible) {
                uids.add(pile.uid());
                if (! before.contains(pile.uid())) {
                    added.add(pile.asStack());
                }
            }
            var hidden = before.stream()
                .filter(uid -> ! uids.contains(uid))
                .sorted()
                .toList();
            shown = uids;
            shownRegion = regionId;
            if (! moved && added.isEmpty() && hidden.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new ServerPacket.GroundItemUpdate(regionId, added, hidden));
        }
    }
}
