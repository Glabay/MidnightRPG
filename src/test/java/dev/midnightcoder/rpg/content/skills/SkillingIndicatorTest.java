package dev.midnightcoder.rpg.content.skills;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the bob of the {@link SkillingIndicator} bubble.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("SkillingIndicator Tests")
class SkillingIndicatorTest {

    @Test
    @DisplayName("rests at the start and end of an attempt and is highest halfway")
    void bobsOncePerAttempt() {
        assertEquals(0, SkillingIndicator.bobOffset(0.0));
        assertEquals(0, SkillingIndicator.bobOffset(1.0));
        assertEquals(-2, SkillingIndicator.bobOffset(0.5));
    }
}
