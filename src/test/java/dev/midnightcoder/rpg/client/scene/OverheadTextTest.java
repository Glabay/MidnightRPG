package dev.midnightcoder.rpg.client.scene;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for what is shown over a player's head when they speak.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Overhead text")
class OverheadTextTest {

    @Test
    @DisplayName("what was said shows for five seconds, and something new replaces it")
    void showsForAWhile() {
        var said = new OverheadText();
        assertEquals(Optional.empty(), said.text());
        said.say("hello");
        for (var update = 1; update < OverheadText.SHOWN_UPDATES; update++) {
            said.update();
        }
        assertEquals(Optional.of("hello"), said.text());
        said.say("bye");
        said.update();
        assertEquals(Optional.of("bye"), said.text());
        for (var update = 0; update < OverheadText.SHOWN_UPDATES; update++) {
            said.update();
        }
        assertEquals(Optional.empty(), said.text());
    }
}
