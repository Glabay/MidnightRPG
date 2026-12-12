package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.List;

/**
 * An NPC as the screen draws it, with the sprite sheet and options its definition gives.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class NpcView extends MobView {
    private static final double FRAME_DURATION = 0.15;

    private final int index;
    private final NPCDefinition definition;

    public NpcView(int index, NPCDefinition definition, TilePoint tile) {
        super(tile, CacheImages.getInstance().walkingFrames(definition.getSpriteSheetId()), FRAME_DURATION);
        this.index = index;
        this.definition = definition;
    }

    @Override
    public EntityRef ref() {
        return new EntityRef.NpcRef(index);
    }

    @Override
    public String name() {
        return definition.getName();
    }

    @Override
    public List<String> options() {
        return SceneView.optionsOf(definition.getActions());
    }

    public NPCDefinition getDefinition() {
        return definition;
    }

    /** @return how alive it is: a dying NPC stays drawn until it is gone but can't be clicked */
    @Override
    public boolean contains(int worldX, int worldY) {
        return getHealth() > 0 && super.contains(worldX, worldY);
    }
}
