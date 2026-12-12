package dev.midnightcoder.server.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the timer that saves every player.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Save timer")
class SaveTimerTest {

    @Test
    @DisplayName("it is time to save once every period, starting a full period after the server starts")
    void everyPeriod() {
        var timer = new SaveTimer(3);
        var due = new ArrayList<Integer>();
        for (var tick = 1; tick <= 9; tick++) {
            if (timer.tick()) {
                due.add(tick);
            }
        }
        assertEquals(List.of(3, 6, 9), due);
    }

    @Test
    @DisplayName("the server saves every minute")
    void aMinute() {
        assertEquals(60_000, SaveTimer.SAVE_TICKS * 600);
    }
}
