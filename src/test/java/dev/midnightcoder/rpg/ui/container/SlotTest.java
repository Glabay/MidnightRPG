package dev.midnightcoder.rpg.ui.container;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for how a {@link Slot} shortens big stack sizes.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Slot Tests")
class SlotTest {

    @Test
    @DisplayName("shows exact numbers up to 99,999, then thousands, then millions")
    void formatQuantity() {
        assertEquals("99999", Slot.formatQuantity(99_999));
        assertEquals("100K", Slot.formatQuantity(100_000));
        assertEquals("9999K", Slot.formatQuantity(9_999_999));
        assertEquals("10M", Slot.formatQuantity(10_000_000));
        assertEquals("2147M", Slot.formatQuantity(Integer.MAX_VALUE));
    }
}
