package dev.midnightcoder.rpg.entity.mob.player;

import java.util.Objects;
import java.awt.Rectangle;
import dev.midnightcoder.engine.entity.EngineEntity;
import dev.midnightcoder.engine.entity.mob.Mob;
import dev.midnightcoder.engine.system.Movement;
import dev.midnightcoder.engine.world.TileMap;
import dev.midnightcoder.engine.world.tile.CollisionFlag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.midnightcoder.engine.world.tile.Tile.TILE_SIZE;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-04-30
 */
public class PlayerMovement extends Movement {
    private final Logger logger = LoggerFactory.getLogger(PlayerMovement.class);

    /**
     * Decides whether the player may step from one tile onto another, beyond what the map's collision allows.
     */
    @FunctionalInterface
    public interface EntryCheck {
        boolean blocks(int fromTileX, int fromTileY, int toTileX, int toTileY);
    }

    private EntryCheck entryCheck = (fromTileX, fromTileY, toTileX, toTileY) -> false;
    private int originTileX;
    private int originTileY;

    public PlayerMovement(TileMap tileMap) {
        super(tileMap);
    }

    public void setEntryCheck(EntryCheck entryCheck) {
        this.entryCheck = Objects.requireNonNull(entryCheck);
    }

    @Override
    public void move(Mob entity, int dx, int dy) {
        originTileX = (entity.getX() + entity.getWidth() / 2) / TILE_SIZE;
        originTileY = (entity.getY() + entity.getHeight() / 2) / TILE_SIZE;
        if (dx != 0) {
            entity.setX(entity.getX() + dx);
            resolveX(entity, dx);
        }
        if (dy != 0) {
            entity.setY(entity.getY() + dy);
            resolveY(entity, dy);
        }
    }

    private void resolveX(Mob entity, int dx) {
        int top = entity.getY() / TILE_SIZE;
        int bottom =(entity.getY() + entity.getHeight() - 1) / TILE_SIZE;

        if (dx > 0) {
            var right = (entity.getX() + entity.getWidth() - 1) / TILE_SIZE;
            for (int ty = top; ty <= bottom; ty++) {
                // Look left
                if (isBlocked(entity, right, ty)) {
                    entity.setX(right * TILE_SIZE - entity.getWidth());
                    break;
                }
            }
        }
        else if (dx < 0) {
            var left = entity.getX() / TILE_SIZE;
            for (int ty = top; ty <= bottom; ty++) {
                // Look left
                if (isBlocked(entity, left, ty)) {
                    entity.setX((left + 1) * TILE_SIZE);
                    break;
                }
            }
        }
    }

    private void resolveY(Mob entity, int dy) {
        var left = entity.getX() / TILE_SIZE;
        var right = (entity.getX() + entity.getWidth() -1) / TILE_SIZE;

        var top = entity.getY() / TILE_SIZE;
        var bottom = (entity.getY() + entity.getHeight() -1) / TILE_SIZE;

        for (int tx = left; tx <= right; tx++) {
            // look down
            if (dy > 0 && isBlocked(entity, tx, bottom)) {
                entity.setY(top * TILE_SIZE);
                break;
            }
            // look up
            if (dy < 0 && isBlocked(entity, tx, top)) {
                entity.setY(bottom * TILE_SIZE);
                break;
            }
        }
    }

    protected boolean isBlocked(EngineEntity entity, int tileX, int tileY) {
        var tile = tileMap.getTile(tileX, tileY);
        if (tile == null)
            return true;
        if (entryCheck.blocks(originTileX, originTileY, tileX, tileY))
            return entity.getHitbox().getHitboxRectangle()
                .intersects(new Rectangle(tileX * TILE_SIZE, tileY * TILE_SIZE, TILE_SIZE, TILE_SIZE));
        var hasNoCollision = tile.type().getCollisionFlags() == CollisionFlag.NONE.getMask();
        if (hasNoCollision)
            return false;

        var flag = tile.type().getCollisionFlags();
        var entityHb = entity.getHitbox();
        var rec = tile.getHitbox(tileX, tileY);
        var collided = entityHb.getHitboxRectangle().intersects(rec);

        if ((flag & CollisionFlag.FULL.getMask()) != 0)
            return collided;

        if (flag == CollisionFlag.PROGRAMMATIC.getMask()) {
            // TODO: Smarter Collision detection
            return entityHb.getHitboxRectangle().intersects(rec);
        }
        return false;
    }
}
