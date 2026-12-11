package dev.midnightcoder.rpg.ui;

import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.world.RegionEvent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests how long the marks a hit leaves stay over a mob.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("MobOverlays")
class MobOverlaysTest {
    private final MobOverlays overlays = new MobOverlays();

    private static Mob mob() {
        return new Mob() {
            @Override
            public void update(double delta) {
            }
        };
    }

    @Test
    @DisplayName("a hit shows a hitsplat and the health bar, even when it missed")
    void hitShowsMarks() {
        var mob = mob();
        overlays.onEvent(new RegionEvent.Hit(mob, 0));
        assertEquals(1, overlays.hitsplatCount(mob));
        assertTrue(overlays.isHealthBarShown(mob));
    }

    @Test
    @DisplayName("the health bar outlasts the hitsplat, then both are gone")
    void marksFade() {
        var mob = mob();
        overlays.onEvent(new RegionEvent.Hit(mob, 3));
        for (var i = 0; i < MobOverlays.HEALTH_BAR_UPDATES - 1; i++) {
            overlays.update(1);
        }
        assertEquals(0, overlays.hitsplatCount(mob), "the hitsplat faded first");
        assertTrue(overlays.isHealthBarShown(mob));
        overlays.update(1);
        assertFalse(overlays.isHealthBarShown(mob));
    }

    @Test
    @DisplayName("clearing a mob's hits removes only that mob's marks")
    void clearsOneMob() {
        var hit = mob();
        var other = mob();
        overlays.onEvent(new RegionEvent.Hit(hit, 2));
        overlays.onEvent(new RegionEvent.Hit(other, 2));
        overlays.onEvent(new RegionEvent.HitsCleared(hit));
        assertEquals(0, overlays.hitsplatCount(hit));
        assertEquals(1, overlays.hitsplatCount(other));
    }
}
