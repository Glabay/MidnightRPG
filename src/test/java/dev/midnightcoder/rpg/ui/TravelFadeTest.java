package dev.midnightcoder.rpg.ui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the fade that covers a journey.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Travel fade")
class TravelFadeTest {

    @Test
    @DisplayName("the screen darkens, the player moves once it is black, and it clears again after the name has shown")
    void journey() {
        var fade = new TravelFade();
        var moves = new AtomicInteger();
        fade.start("Highmoor", moves::incrementAndGet);
        fade.start("Elsewhere", moves::incrementAndGet);

        updates(fade, TravelFade.FADE_UPDATES / 2);
        assertEquals(0.5f, fade.darkness(), 0.01f);
        assertEquals(0, moves.get(), "nobody moves while the screen can still be seen");

        updates(fade, TravelFade.FADE_UPDATES / 2 + TravelFade.HOLD_UPDATES);
        assertEquals(1, moves.get(), "a second journey asked for on the way is ignored");
        assertEquals(1f, fade.darkness());

        updates(fade, TravelFade.FADE_UPDATES / 2);
        assertEquals(0.5f, fade.darkness(), 0.01f);
        assertTrue(fade.isTravelling());
        updates(fade, TravelFade.FADE_UPDATES / 2);
        assertFalse(fade.isTravelling());
        assertEquals(0f, fade.darkness());
    }

    private static void updates(TravelFade fade, int count) {
        for (var i = 0; i < count; i++) {
            fade.update();
        }
    }
}
