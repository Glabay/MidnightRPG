package dev.midnightcoder.rpg.entity.combat.projectile;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.entity.mob.Mob;

import java.awt.image.BufferedImage;

/**
 * An arrow or spell in flight. It homes in on its target and applies its hit on arrival,
 * so damage lands when the projectile visibly reaches the target rather than when it was fired.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Projectile {
    private static final double SPEED = 6.0;

    private final BufferedImage image;
    private final Mob target;
    private final GameMap map;
    private final Runnable onImpact;

    private double x;
    private double y;
    private boolean finished;

    public Projectile(BufferedImage image, Mob source, Mob target, GameMap map, Runnable onImpact) {
        this.image = image;
        this.target = target;
        this.map = map;
        this.onImpact = onImpact;
        this.x = source.getX() + source.getWidth() / 2.0;
        this.y = source.getY() + source.getHeight() / 2.0;
    }

    public void update() {
        if (finished) {
            return;
        }
        if (target.isDead()) {
            finished = true;
            return;
        }
        var dx = target.getX() + target.getWidth() / 2.0 - x;
        var dy = target.getY() + target.getHeight() / 2.0 - y;
        var distance = Math.hypot(dx, dy);
        if (distance <= SPEED) {
            finished = true;
            onImpact.run();
            return;
        }
        x += dx / distance * SPEED;
        y += dy / distance * SPEED;
    }

    public void render(Renderer renderer) {
        if (finished || map.getCamera() == null) {
            return;
        }
        var screenX = (int) (x - map.getCamera().getX()) - image.getWidth() / 2;
        var screenY = (int) (y - map.getCamera().getY()) - image.getHeight() / 2;
        renderer.renderImage(image, screenX, screenY);
    }

    public boolean isFinished() {
        return finished;
    }
}
