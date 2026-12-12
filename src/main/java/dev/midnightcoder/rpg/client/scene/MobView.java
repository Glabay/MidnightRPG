package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.entity.mob.AnimatedSprite;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.entity.mob.TileMotion;
import dev.midnightcoder.shared.world.StepRule;
import dev.midnightcoder.shared.world.TilePoint;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;

/**
 * An NPC or player as the screen draws it. The game sends the tile it stands on; the view slides the sprite there
 * over one game tick, the way the game steps, and faces the way it went.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public abstract sealed class MobView implements SceneView permits NpcView, PlayerView {
    /** The game already checked the step; the view only follows it. */
    private static final StepRule ANYWHERE = (fromX, fromY, toX, toY) -> true;

    private final TileMotion motion;
    private final AnimatedSprite sprite;
    private final Map<Direction, BufferedImage[]> frames;
    private boolean animating;
    private int health;
    private int maxHealth;

    protected MobView(TilePoint tile, Map<Direction, BufferedImage[]> frames, double frameDuration) {
        this.motion = new TileMotion(tile);
        this.frames = frames;
        this.sprite = new AnimatedSprite(frameDuration);
        sprite.setFrames(frames.get(Direction.SOUTH));
    }

    /**
     * Heads for the tile the game says the mob is on now: a step to the next tile slides, anything further jumps
     * straight there, as when it respawns.
     */
    public void moveTo(TilePoint tile) {
        var heading = motion.destination().orElse(motion.tile());
        if (tile.equals(heading)) {
            return;
        }
        if (heading.chebyshevDistance(tile) > 1) {
            motion.teleport(tile);
            return;
        }
        motion.walk(motion.hasRoute() ? List.of(heading, tile) : List.of(tile));
    }

    public void setHealth(int health, int maxHealth) {
        this.health = health;
        this.maxHealth = maxHealth;
    }

    @Override
    public void update(double delta) {
        motion.update(ANYWHERE).ifPresent(facing -> sprite.setFrames(frames.get(facing)));
        if (motion.isMoving()) {
            sprite.update(delta);
        }
        else if (animating) {
            sprite.reset();
        }
        animating = motion.isMoving();
    }

    @Override
    public void render(Renderer renderer, Camera2D camera) {
        var frame = currentFrame();
        if (frame != null) {
            renderer.renderImage(frame, getX() - (int) camera.getX(), getY() - (int) camera.getY());
        }
    }

    protected BufferedImage currentFrame() {
        return sprite.getCurrentFrame();
    }

    @Override
    public boolean contains(int worldX, int worldY) {
        return worldX >= getX() && worldX <= getX() + Tile.TILE_SIZE && worldY >= getY() && worldY <= getY() + Tile.TILE_SIZE;
    }

    /** @return the drawn left edge, in world pixels */
    public int getX() {
        return motion.pixelX();
    }

    /** @return the drawn top edge, in world pixels */
    public int getY() {
        return motion.pixelY();
    }

    /** @return where the top-left corner is on screen */
    public Vec2i screenPosition(Camera2D camera) {
        return new Vec2i(getX() - (int) camera.getX(), getY() - (int) camera.getY());
    }

    /** @return the tile it stands on, or is sliding onto */
    public TilePoint getTile() {
        return motion.tile();
    }

    public int getHealth() {
        return health;
    }

    public int getMaxHealth() {
        return maxHealth;
    }
}
