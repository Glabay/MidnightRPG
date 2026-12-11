package dev.midnightcoder.rpg.entity.mob;

import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.entity.mob.AnimatedSprite;
import dev.midnightcoder.engine.entity.mob.Avatar;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-04-30
 */
public class PlayerAvatar extends Avatar {
    private final Map<Direction, BufferedImage[]> animatedFrames = new EnumMap<>(Direction.class);

    public AnimatedSprite animatedSprite = new AnimatedSprite(5.0);

    public PlayerAvatar(Vec2i position, GameMap currentMap) {
        super(position, 32, 32, currentMap);

        texture = TextureFactory.createSolidColor(width, height, Color.RED);
    }

    /** Turns to face a way, showing the walking frames for it. */
    public void face(Direction facing) {
        direction = facing;
        animatedSprite.setFrames(animatedFrames.get(facing));
    }

    public GameMap getCurrentMap() {
        return currentMap;
    }

    /**
     * Update movement and camera follow
     * <p>
     * Can be ignored if implementing custom movement logic
     * @param delta - time delta
     */
    @Override
    public void update(double delta) {
        super.update(delta);
    }

    public BufferedImage[] getAnimatedFrames(Direction direction) {
        return animatedFrames.get(direction);
    }

    public void setAnimatedFrames(Direction direction, BufferedImage[] frames) {
        animatedFrames.put(direction, frames);
    }

}
