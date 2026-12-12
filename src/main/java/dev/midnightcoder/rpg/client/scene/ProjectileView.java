package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.world.tile.Tile;

import java.awt.image.BufferedImage;

/**
 * An arrow or spell the screen flies from one view to another, at the speed the game flies it, so it arrives as the
 * game's hit lands. It ends there, or when its target is no longer shown.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ProjectileView {
    private static final double SPEED = 6.0;
    private static final int HALF_TILE = Tile.TILE_SIZE / 2;

    private final BufferedImage image;
    private final MobView target;
    private double x;
    private double y;
    private boolean finished;

    public ProjectileView(BufferedImage image, MobView source, MobView target) {
        this.image = image;
        this.target = target;
        this.x = source.getX() + HALF_TILE;
        this.y = source.getY() + HALF_TILE;
    }

    public void update() {
        if (finished) {
            return;
        }
        var dx = target.getX() + HALF_TILE - x;
        var dy = target.getY() + HALF_TILE - y;
        var distance = Math.hypot(dx, dy);
        if (distance <= SPEED) {
            finished = true;
            return;
        }
        x += dx / distance * SPEED;
        y += dy / distance * SPEED;
    }

    public void render(Renderer renderer, Camera2D camera) {
        if (!finished && image != null) {
            renderer.renderImage(image, (int) (x - camera.getX()) - image.getWidth() / 2, (int) (y - camera.getY()) - image.getHeight() / 2);
        }
    }

    public boolean isFinished() {
        return finished;
    }

    public MobView getTarget() {
        return target;
    }
}
