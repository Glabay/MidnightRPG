package dev.midnightcoder.rpg.entity;

import dev.midnightcoder.engine.entity.EngineEntity;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.entity.mob.player.Player;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-01
 */
public abstract class Entity extends EngineEntity {
    protected int worldX;
    protected int worldY;
    protected int width;
    protected int height;

    public void update(double delta) {}

    public int getX() {
        return worldX;
    }

    public int getY() {
        return worldY;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean contains(int x, int y) {
        return x >= getX() && x <= getX() + getWidth() &&
               y >= getY() && y <= getY() + getHeight();
    }

    /**
     * The player chose one of this entity's menu options; by default nothing happens.
     */
    public void handleMenuOption(Player player, String option) {
    }

    public boolean entityWithinDist(Entity entity, int distance, Player player) {
        var dist = Vec2i.getDistance(
            new Vec2i(player.getAvatar().getX(), player.getAvatar().getY()),
            new Vec2i(entity.getX(), entity.getY())
        );
        return dist <= (distance << 5);
    }
}
