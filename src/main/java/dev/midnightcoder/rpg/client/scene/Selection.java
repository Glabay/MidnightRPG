package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.world.EntityRef;

import java.util.Optional;

/**
 * What the player last left-clicked in the world, which the top bar describes. It is the screen's own business, so
 * the game never hears of it. It lets go once the thing is gone or the player has walked off from it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Selection {
    private static final int MAX_TILES_AWAY = 11;

    private final ClientScene scene;
    private EntityRef selected;

    public Selection(ClientScene scene) {
        this.scene = scene;
    }

    public void select(EntityRef ref) {
        selected = ref;
    }

    public void clear() {
        selected = null;
    }

    /**
     * @return the selected thing while it is still shown and within reach of the player's eye
     */
    public Optional<SceneView> get() {
        if (selected == null) {
            return Optional.empty();
        }
        var view = scene.find(selected).filter(this::nearby);
        if (view.isEmpty()) {
            selected = null;
        }
        return view;
    }

    private boolean nearby(SceneView view) {
        var self = scene.you().orElse(null);
        if (self == null) {
            return false;
        }
        return switch (view) {
            case MobView mob -> within(mob.getX(), mob.getY(), self);
            case GroundItemView item -> within(item.getWorldX(), item.getWorldY(), self);
            default -> true;
        };
    }

    private static boolean within(int worldX, int worldY, PlayerView self) {
        return Math.hypot(worldX - self.getX(), worldY - self.getY()) <= MAX_TILES_AWAY * Tile.TILE_SIZE;
    }
}
