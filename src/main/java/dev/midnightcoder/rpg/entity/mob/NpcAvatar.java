package dev.midnightcoder.rpg.entity.mob;

import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.entity.mob.AnimatedSprite;
import dev.midnightcoder.engine.entity.mob.Avatar;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;

import java.awt.*;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-07
 */
public class NpcAvatar extends Avatar {

    public AnimatedSprite animatedSprite = new AnimatedSprite(0.15);

    public NpcAvatar(Vec2i position, GameMap currentMap) {
        super(position, 32, 32, currentMap);

        texture = TextureFactory.createSolidColor(width, height, Color.BLUE);
    }

    public void setDirection(Direction direction) {
        this.direction = direction;
    }

    public Direction getDirection() {
        return direction;
    }
}
