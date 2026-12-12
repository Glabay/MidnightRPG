package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.ItemAmount;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link ItemSync}: claiming what the game changed, and taking in the server's containers.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class ItemSyncTest {
    private static final int LOGS = 10;
    private static final int COINS = 1;
    private static final int SIZE = 4;

    private final List<ClientPacket> sent = new ArrayList<>();
    private final ItemSync sync = new ItemSync(sent::add);
    private final FakeContainers game = new FakeContainers();

    @Test
    @DisplayName("the server's containers replace the game's, and nothing is claimed for them")
    void takesServerContents() {
        game.set(ContainerKind.BACKPACK, 0, LOGS, 1);
        sync.receive(update(0, ContainerKind.BACKPACK, new SlotContents(2, COINS, 25)));
        sync.update(game);
        assertEquals(new SlotContents(2, COINS, 25), game.slot(ContainerKind.BACKPACK, 2));
        assertTrue(game.slot(ContainerKind.BACKPACK, 0).isEmpty());
        sync.update(game);
        assertTrue(sent.isEmpty());
    }

    @Test
    @DisplayName("nothing is claimed for a container the server hasn't sent yet")
    void waitsForServer() {
        game.set(ContainerKind.BANK, 0, LOGS, 1);
        sync.update(game);
        game.set(ContainerKind.BANK, 0, LOGS, 5);
        sync.update(game);
        assertTrue(sent.isEmpty());
    }

    @Test
    @DisplayName("what the game takes and gives is claimed, by how many of each item changed")
    void claims() {
        sync.receive(update(0, ContainerKind.BACKPACK, new SlotContents(0, COINS, 25), new SlotContents(1, LOGS, 1)));
        sync.update(game);
        game.set(ContainerKind.BACKPACK, 0, COINS, 20);
        game.set(ContainerKind.BACKPACK, 1, LOGS, 1);
        game.set(ContainerKind.BACKPACK, 2, LOGS, 1);
        sync.update(game);
        assertEquals(List.of(new ClientPacket.ItemsChanged(1, ContainerKind.BACKPACK, List.of(new ItemAmount(COINS, 5)),
            List.of(new ItemAmount(LOGS, 1)))), sent);
        sync.update(game);
        assertEquals(1, sent.size(), "each change is claimed once");
    }

    @Test
    @DisplayName("an update sent before the server saw a claim waits, so the claim isn't undone")
    void waitsForClaims() {
        sync.receive(update(0, ContainerKind.BACKPACK, new SlotContents(0, COINS, 25)));
        sync.update(game);
        game.set(ContainerKind.BACKPACK, 0, COINS, 20);
        sync.update(game);
        sync.receive(update(0, ContainerKind.BACKPACK, new SlotContents(0, COINS, 25)));
        sync.update(game);
        assertEquals(new SlotContents(0, COINS, 20), game.slot(ContainerKind.BACKPACK, 0), "still waiting");
        sync.receive(update(1, ContainerKind.BACKPACK, new SlotContents(0, COINS, 20)));
        sync.update(game);
        assertEquals(new SlotContents(0, COINS, 20), game.slot(ContainerKind.BACKPACK, 0));
        assertEquals(1, sent.size());
    }

    @Test
    @DisplayName("a claim the server turned down is undone by its contents, without being claimed again")
    void turnedDown() {
        sync.receive(update(0, ContainerKind.BACKPACK, new SlotContents(0, COINS, 25)));
        sync.update(game);
        game.set(ContainerKind.BACKPACK, 0, COINS, 99);
        sync.update(game);
        sync.receive(update(1, ContainerKind.BACKPACK, new SlotContents(0, COINS, 25)));
        sync.update(game);
        sync.update(game);
        assertEquals(new SlotContents(0, COINS, 25), game.slot(ContainerKind.BACKPACK, 0));
        assertEquals(1, sent.size());
    }

    @Test
    @DisplayName("a change to more items than one claim carries is sent as several")
    void largeClaims() {
        var size = ClientPacket.MAX_CHANGED_ITEMS + 1;
        sync.receive(new ServerPacket.ContainerUpdate(0, ContainerKind.BANK, 0, List.of()));
        sync.update(game);
        IntStream.range(0, size).forEach(slot -> game.set(ContainerKind.BANK, slot, 100 + slot, 1));
        sync.update(game);
        assertEquals(2, sent.size());
        assertEquals(1, ((ClientPacket.ItemsChanged) sent.getLast()).added().size());
    }

    private static ServerPacket.ContainerUpdate update(int ack, ContainerKind kind, SlotContents... slots) {
        return new ServerPacket.ContainerUpdate(ack, kind, SIZE, List.of(slots));
    }

    /** Containers as plain slot lists, growing as slots are set. */
    private static final class FakeContainers implements ItemSync.Containers {
        private final Map<ContainerKind, List<SlotContents>> containers = new EnumMap<>(ContainerKind.class);

        @Override
        public List<SlotContents> contents(ContainerKind kind) {
            return List.copyOf(containers.getOrDefault(kind, List.of()));
        }

        @Override
        public void replace(ContainerKind kind, List<SlotContents> slots) {
            containers.put(kind, new ArrayList<>(slots));
        }

        void set(ContainerKind kind, int slot, int itemId, int amount) {
            var slots = containers.computeIfAbsent(kind, _ -> new ArrayList<>());
            while (slots.size() <= slot) {
                slots.add(SlotContents.empty(slots.size()));
            }
            slots.set(slot, new SlotContents(slot, itemId, amount));
        }

        SlotContents slot(ContainerKind kind, int slot) {
            return containers.get(kind).get(slot);
        }
    }
}
