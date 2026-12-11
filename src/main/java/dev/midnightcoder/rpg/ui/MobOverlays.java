package dev.midnightcoder.rpg.ui;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.rpg.entity.combat.HealthBar;
import dev.midnightcoder.rpg.entity.combat.Hitsplat;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.RegionEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws what hits leave over mobs: a hitsplat for each hit, and the mob's health bar for a while after any hit,
 * even a miss. The game rules only announce the hits; how long they show is up to the screen.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class MobOverlays {
    static final int HEALTH_BAR_UPDATES = GameTick.toUpdates(10);
    private static final int HITSPLAT_SPACING = 14;

    private static final class Shown {
        private final List<Hitsplat> hitsplats = new ArrayList<>();
        private int healthBarUpdates;
    }

    private final Map<Mob, Shown> shown = new IdentityHashMap<>();

    public void onEvent(RegionEvent event) {
        switch (event) {
            case RegionEvent.Hit(var target, var damage) -> {
                var marks = shown.computeIfAbsent(target, _ -> new Shown());
                marks.hitsplats.add(new Hitsplat(damage));
                marks.healthBarUpdates = HEALTH_BAR_UPDATES;
            }
            case RegionEvent.HitsCleared(var target) -> shown.remove(target);
        }
    }

    public void update(double delta) {
        for (var marks : shown.values()) {
            marks.hitsplats.forEach(hitsplat -> hitsplat.update(delta));
            marks.hitsplats.removeIf(Hitsplat::isExpired);
            if (marks.healthBarUpdates > 0) {
                marks.healthBarUpdates--;
            }
        }
        shown.values().removeIf(marks -> marks.hitsplats.isEmpty() && marks.healthBarUpdates <= 0);
    }

    /** Forgets every mark, as when the player changes region. */
    public void clear() {
        shown.clear();
    }

    /**
     * @return whether the mob's health bar is showing
     */
    public boolean isHealthBarShown(Mob mob) {
        var marks = shown.get(mob);
        return marks != null && marks.healthBarUpdates > 0;
    }

    /**
     * @return how many hitsplats are showing over the mob
     */
    public int hitsplatCount(Mob mob) {
        var marks = shown.get(mob);
        return marks == null ? 0 : marks.hitsplats.size();
    }

    /** Draws the mob's marks over it; call after drawing the mob. */
    public void render(Renderer renderer, Mob mob) {
        var marks = shown.get(mob);
        var screen = mob.getScreenPosition();
        if (marks == null || screen == null || renderer.getGraphics2D() == null) {
            return;
        }
        var width = mob.getWidth() > 0 ? mob.getWidth() : 32;
        var height = mob.getHeight() > 0 ? mob.getHeight() : 32;
        if (marks.healthBarUpdates > 0) {
            HealthBar.render(renderer.getGraphics2D(), screen.getX() + width / 2, screen.getY() - 2,
                mob.getCurrentHealth(), mob.getMaxHealth());
        }
        var centerX = screen.getX() + width / 2;
        var centerY = screen.getY() + height / 2;
        var count = marks.hitsplats.size();
        for (var i = 0; i < count; i++) {
            var offsetX = count > 1 ? (i - (count - 1) / 2) * HITSPLAT_SPACING : 0;
            var offsetY = count > 1 ? (i % 2 == 0 ? -2 : 2) : 0;
            marks.hitsplats.get(i).render(renderer, centerX + offsetX, centerY + offsetY);
        }
    }
}
