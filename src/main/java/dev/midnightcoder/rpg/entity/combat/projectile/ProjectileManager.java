package dev.midnightcoder.rpg.entity.combat.projectile;

import dev.midnightcoder.engine.renderer.Renderer;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class ProjectileManager {
    private final List<Projectile> projectiles = new ArrayList<>();

    public void launch(Projectile projectile) {
        projectiles.add(projectile);
    }

    public void update() {
        // Impacts can kill a target and trigger new launches, so iterate over a snapshot.
        List.copyOf(projectiles).forEach(Projectile::update);
        projectiles.removeIf(Projectile::isFinished);
    }

    public void render(Renderer renderer) {
        projectiles.forEach(projectile -> projectile.render(renderer));
    }

    public void clear() {
        projectiles.clear();
    }
}
