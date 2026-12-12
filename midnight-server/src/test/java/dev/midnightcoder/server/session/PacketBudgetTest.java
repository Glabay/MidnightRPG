package dev.midnightcoder.server.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for how many packets a connection may send in a tick.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Packet budget")
class PacketBudgetTest {

    @Test
    @DisplayName("a tick's packets are taken up to the budget, and the next is refused")
    void limit() {
        var budget = new PacketBudget();
        for (var i = 0; i < PacketBudget.MAX_PACKETS; i++) {
            assertTrue(budget.take(1_000 + i), "packet " + i);
        }
        assertFalse(budget.take(2_000));
    }

    @Test
    @DisplayName("the count starts again once a tick has passed")
    void nextWindow() {
        var budget = new PacketBudget();
        for (var i = 0; i < PacketBudget.MAX_PACKETS; i++) {
            budget.take(0);
        }
        assertFalse(budget.take(PacketBudget.WINDOW_NANOS - 1));
        assertTrue(budget.take(PacketBudget.WINDOW_NANOS));
    }
}
