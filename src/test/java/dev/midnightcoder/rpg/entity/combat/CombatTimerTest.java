package dev.midnightcoder.rpg.entity.combat;

import dev.midnightcoder.rpg.util.GameTick;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the {@link CombatTimer} that keeps players from logging out of a fight.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("CombatTimer Tests")
class CombatTimerTest {

    private static void tick(CombatTimer timer, int updates) {
        for (var i = 0; i < updates; i++) {
            timer.tick();
        }
    }

    @Test
    @DisplayName("a player who hasn't fought is out of combat")
    void startsOutOfCombat() {
        var timer = new CombatTimer();
        assertFalse(timer.isInCombat());
        assertEquals(0, timer.secondsRemaining());
    }

    @Test
    @DisplayName("combat lasts five seconds after the last attack or hit")
    void fiveSecondCooldown() {
        var timer = new CombatTimer();
        timer.engage();
        assertEquals(5, timer.secondsRemaining());
        tick(timer, 5 * GameTick.UPDATES_PER_SECOND - 1);
        assertTrue(timer.isInCombat());
        assertEquals(1, timer.secondsRemaining());
        timer.tick();
        assertFalse(timer.isInCombat());
    }

    @Test
    @DisplayName("fighting again restarts the cooldown")
    void engageRestarts() {
        var timer = new CombatTimer();
        timer.engage();
        tick(timer, 4 * GameTick.UPDATES_PER_SECOND);
        timer.engage();
        tick(timer, 4 * GameTick.UPDATES_PER_SECOND);
        assertTrue(timer.isInCombat());
    }

    @Test
    @DisplayName("seconds left round up, so it never says 0 while still in combat")
    void roundsUp() {
        var timer = new CombatTimer();
        timer.engage();
        tick(timer, CombatTimer.COOLDOWN_UPDATES - 10);
        assertTrue(timer.isInCombat());
        assertEquals(1, timer.secondsRemaining());
    }
}
