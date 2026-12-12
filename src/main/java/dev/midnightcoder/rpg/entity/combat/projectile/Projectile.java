package dev.midnightcoder.rpg.entity.combat.projectile;

import dev.midnightcoder.rpg.entity.mob.Mob;


/**
 * An arrow or spell in flight. It homes in on its target and applies its hit on arrival, so damage lands when the
 * projectile reaches the target rather than when it was fired. Screens draw their own projectile from the launch.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Projectile {
    private static final double SPEED = 6.0;

    private final Mob target;
    private final Runnable onImpact;

    private double x;
    private double y;
    private boolean finished;

    public Projectile(Mob source, Mob target, Runnable onImpact) {
        this.target = target;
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

    public boolean isFinished() {
        return finished;
    }
}
