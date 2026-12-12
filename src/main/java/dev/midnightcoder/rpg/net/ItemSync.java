package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.ItemAmount;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Keeps the player's containers as the server has them, while the game's own rules still change them: whatever
 * the game takes or gives is sent as a claim, and the server's contents replace the game's once the server has
 * dealt with every claim sent, so a claim on its way is never undone or counted twice.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ItemSync {
    private static final List<ContainerKind> OWNED = List.of(ContainerKind.BACKPACK, ContainerKind.EQUIPMENT,
        ContainerKind.BANK);

    /** The player's containers as the game holds them. */
    public interface Containers {
        List<SlotContents> contents(ContainerKind kind);

        /** Puts exactly these slots in the container, in place of what it held. */
        void replace(ContainerKind kind, List<SlotContents> slots);
    }

    private final Consumer<ClientPacket> send;
    private final Map<ContainerKind, List<SlotContents>> server = new EnumMap<>(ContainerKind.class);
    /** How many of each item the server will have once it has dealt with every claim sent. */
    private final Map<ContainerKind, Map<Integer, Integer>> expected = new EnumMap<>(ContainerKind.class);
    private final Set<ContainerKind> unapplied = EnumSet.noneOf(ContainerKind.class);
    private int seq;
    private int ack;

    /** @param send sends a claim to the server */
    public ItemSync(Consumer<ClientPacket> send) {
        this.send = send;
    }

    /** Takes in what the server says a container holds now. */
    public void receive(ServerPacket.ContainerUpdate update) {
        var kind = update.container();
        var slots = new ArrayList<SlotContents>(update.size());
        var before = server.getOrDefault(kind, List.of());
        for (var slot = 0; slot < update.size(); slot++) {
            slots.add(slot < before.size() ? before.get(slot) : SlotContents.empty(slot));
        }
        update.slots().stream().filter(slot -> slot.slot() < update.size()).forEach(slot -> slots.set(slot.slot(), slot));
        server.put(kind, List.copyOf(slots));
        unapplied.add(kind);
        ack = update.ack();
    }

    /**
     * Claims what the game changed since the last update, then, if the server has caught up with every claim, puts
     * its contents in place of the game's. A container the server hasn't sent yet is left to the game.
     */
    public void update(Containers containers) {
        for (var kind : OWNED) {
            var before = expected.get(kind);
            if (before != null) {
                var now = counts(containers.contents(kind));
                if (!now.equals(before)) {
                    claim(kind, before, now);
                    expected.put(kind, now);
                }
            }
        }
        if (ack != seq) {
            return;
        }
        for (var kind : unapplied) {
            var slots = server.get(kind);
            containers.replace(kind, slots);
            expected.put(kind, counts(slots));
        }
        unapplied.clear();
    }

    private void claim(ContainerKind kind, Map<Integer, Integer> before, Map<Integer, Integer> now) {
        var removed = new ArrayList<ItemAmount>();
        var added = new ArrayList<ItemAmount>();
        var itemIds = new TreeSet<>(before.keySet());
        itemIds.addAll(now.keySet());
        for (var itemId : itemIds) {
            var change = (long) now.getOrDefault(itemId, 0) - before.getOrDefault(itemId, 0);
            if (change < 0) {
                removed.add(new ItemAmount(itemId, (int) -change));
            } else if (change > 0) {
                added.add(new ItemAmount(itemId, (int) change));
            }
        }
        // A packet's worth at a time; one action never changes anywhere near this many different items.
        var max = ClientPacket.MAX_CHANGED_ITEMS;
        for (var from = 0; from < removed.size() || from < added.size(); from += max) {
            send.accept(new ClientPacket.ItemsChanged(++seq, kind, part(removed, from, max), part(added, from, max)));
        }
    }

    private static List<ItemAmount> part(List<ItemAmount> amounts, int from, int max) {
        return from >= amounts.size() ? List.of() : amounts.subList(from, Math.min(amounts.size(), from + max));
    }

    private static Map<Integer, Integer> counts(List<SlotContents> slots) {
        var counts = new HashMap<Integer, Integer>();
        slots.stream().filter(slot -> !slot.isEmpty())
            .forEach(slot -> counts.merge(slot.itemId(), slot.amount(), (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b)));
        return counts;
    }
}
