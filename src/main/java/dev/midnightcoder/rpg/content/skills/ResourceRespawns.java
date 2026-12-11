package dev.midnightcoder.rpg.content.skills;

import dev.midnightcoder.cache.model.SkillResourceDefinition;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.Region;

import java.util.ArrayList;
import java.util.List;

/**
 * Gathered-out resources, such as felled trees and mined rocks, waiting to grow back. Each is swapped back into
 * the region it came from, whichever region the player is in.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ResourceRespawns {
    private final GameContext context;
    private final List<DepletedResource> depleted = new ArrayList<>();

    public ResourceRespawns(GameContext context) {
        this.context = context;
    }

    /**
     * Swaps a gathered-out resource for its depleted form (or removes it) until its respawn time passes.
     */
    public void deplete(GameObject resource, SkillResourceDefinition definition) {
        var region = regionOf(resource);
        region.removeObject(resource);
        GameObject replacement = null;
        if (definition.getDepletedObjectId() >= 0) {
            replacement = new GameObject(definition.getDepletedObjectId(), region, resource.getPosition(), context);
            region.addObject(replacement);
        }
        depleted.add(new DepletedResource(resource, replacement, GameTick.toUpdates(definition.getRespawnTicks())));
    }

    public void update() {
        var ready = depleted.stream().filter(DepletedResource::tick).toList();
        ready.forEach(this::restore);
        depleted.removeAll(ready);
    }

    /** Grows every resource back straight away, as when the player leaves the region. */
    public void restoreAll() {
        depleted.forEach(this::restore);
        depleted.clear();
    }

    public int size() {
        return depleted.size();
    }

    private void restore(DepletedResource resource) {
        var region = regionOf(resource.getOriginal());
        if (resource.getReplacement() != null) {
            region.removeObject(resource.getReplacement());
        }
        region.addObject(resource.getOriginal());
    }

    private static Region regionOf(GameObject object) {
        if (object.getCurrentMap() instanceof Region region) {
            return region;
        }
        throw new IllegalStateException("Object %d is not in a region".formatted(object.getDefinition().getId()));
    }
}
