package dev.midnightcoder.rpg.entity.combat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link CombatFormulas}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("CombatFormulas Tests")
class CombatFormulasTest {

    @Test
    @DisplayName("evenly matched fighters hit half the time")
    void evenMatchIsCoinFlip() {
        var roll = CombatFormulas.roll(CombatFormulas.effectiveLevel(10, 0), 0);
        assertEquals(0.5, CombatFormulas.hitChance(roll, roll), 1e-9);
    }

    @Test
    @DisplayName("style boosts and gear raise the attack roll")
    void boostsRaiseRoll() {
        var base = CombatFormulas.roll(CombatFormulas.effectiveLevel(10, 0), 0);
        assertTrue(CombatFormulas.roll(CombatFormulas.effectiveLevel(10, 3), 0) > base);
        assertTrue(CombatFormulas.roll(CombatFormulas.effectiveLevel(10, 0), 10) > base);
    }

    @Test
    @DisplayName("a fresh character can still hit for one")
    void lowLevelMaxHitIsOne() {
        assertEquals(1, CombatFormulas.maxHit(CombatFormulas.effectiveLevel(1, 0), 0));
    }

    @Test
    @DisplayName("max hit grows with strength and strength bonus")
    void maxHitGrows() {
        var weak = CombatFormulas.maxHit(CombatFormulas.effectiveLevel(10, 0), 0);
        assertTrue(CombatFormulas.maxHit(CombatFormulas.effectiveLevel(40, 0), 0) > weak);
        assertTrue(CombatFormulas.maxHit(CombatFormulas.effectiveLevel(10, 0), 60) > weak);
    }

    @Test
    @DisplayName("damage stays between zero and the max hit, and misses deal nothing")
    void damageWithinBounds() {
        var random = new Random(42);
        for (var i = 0; i < 1_000; i++) {
            var damage = CombatFormulas.rollDamage(random, 0.7, 5);
            assertTrue(damage >= 0 && damage <= 5);
        }
        assertEquals(0, CombatFormulas.rollDamage(random, 0.0, 5));
    }

    @Test
    @DisplayName("experience is split between the skills a style trains")
    void experienceSplit() {
        assertEquals(20, CombatFormulas.styleExperience(5, 1));
        assertEquals(10, CombatFormulas.styleExperience(5, 2));
        assertEquals(6, CombatFormulas.hitpointsExperience(5));
    }

    @Test
    @DisplayName("spells give their base experience even on a miss")
    void magicExperienceOnMiss() {
        assertEquals(5, CombatFormulas.magicExperience(5, 0));
        assertEquals(11, CombatFormulas.magicExperience(5, 3));
    }
}
