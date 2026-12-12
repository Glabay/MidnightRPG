package dev.midnightcoder.rpg.ui;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.client.scene.MobView;
import dev.midnightcoder.rpg.entity.combat.HealthBar;
import dev.midnightcoder.rpg.entity.combat.Hitsplat;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.rpg.world.RegionEvent;

import java.util.ArrayList;
import java.util.HashMap;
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

    private final Map<EntityRef, Shown> shown = new HashMap<>();

    public void onEvent(RegionEvent event) {
        switch (event) {
            case RegionEvent.Hit(var target, var damage) -> {
                var marks = shown.computeIfAbsent(target, _ -> new Shown());
                marks.hitsplats.add(new Hitsplat(damage));
                marks.healthBarUpdates = HEALTH_BAR_UPDATES;
            }
            case RegionEvent.HitsCleared(var target) -> shown.remove(target);
            case RegionEvent.ProjectileLaunched _ -> { }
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
     * @return whether the health bar of the mob is showing
     */
    public boolean isHealthBarShown(EntityRef ref) {
        var marks = shown.get(ref);
        return marks != null && marks.healthBarUpdates > 0;
    }

    /**
     * @return how many hitsplats are showing over the mob
     */
    public int hitsplatCount(EntityRef ref) {
        var marks = shown.get(ref);
        return marks == null ? 0 : marks.hitsplats.size();
    }

    /** Draws the mob's marks over it; call after drawing the mob. */
    public void render(Renderer renderer, MobView mob, Camera2D camera) {
        var marks = shown.get(mob.ref());
        if (marks == null || renderer.getGraphics2D() == null) {
            return;
        }
        var screen = mob.screenPosition(camera);
        var width = Tile.TILE_SIZE;
        var height = Tile.TILE_SIZE;
        if (marks.healthBarUpdates > 0) {
            HealthBar.render(renderer.getGraphics2D(), screen.getX() + width / 2, screen.getY() - 2,
                mob.getHealth(), mob.getMaxHealth());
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
