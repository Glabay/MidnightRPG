package dev.midnightcoder.rpg.net;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.world.Region;
import dev.midnightcoder.shared.net.ServerPacket;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows the objects in the player's region as the server has them: takes away rocks and trees that ran out, puts
 * up what stands in their place, and fires. Each update replaces the last, so whatever the server no longer
 * mentions is back as the region's map has it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ObjectSync {

    /** Makes the game's object for an id, standing with its top-left on a tile of the region. */
    @FunctionalInterface
    public interface ObjectMaker {
        GameObject make(int objectId, Region region, Vec2i tile);
    }

    /** A change shown: the map's object taken away, if one was there, and what stands in its place, if anything. */
    private record Shown(GameObject original, GameObject replacement) {
    }

    private final ObjectMaker make;
    private final List<Shown> shown = new ArrayList<>();
    private Region region;
    private ServerPacket.ObjectUpdate latest;

    public ObjectSync(ObjectMaker make) {
        this.make = make;
    }

    public void receive(ServerPacket.ObjectUpdate update) {
        latest = update;
    }

    /**
     * Puts the last region back as its map has it when the player is in another, then shows the server's latest
     * word on the region they are in, if it has any not yet shown.
     */
    public void update(Region current) {
        if (current != region) {
            undo();
            region = current;
        }
        if (latest == null || latest.regionId() != current.getId()) {
            return;
        }
        undo();
        for (var change : latest.changes()) {
            var tile = new Vec2i(change.tile().x(), change.tile().y());
            var original = current.getGameObjects().stream()
                .filter(object -> object.getPosition().equals(tile))
                .findFirst().orElse(null);
            if (original != null) {
                current.removeObject(original);
            }
            GameObject replacement = null;
            if (change.objectId() != ServerPacket.ObjectChange.NONE) {
                replacement = make.make(change.objectId(), current, tile);
                current.addObject(replacement);
            }
            shown.add(new Shown(original, replacement));
        }
        latest = null;
    }

    private void undo() {
        for (var change : shown.reversed()) {
            if (change.replacement() != null) {
                region.removeObject(change.replacement());
            }
            if (change.original() != null) {
                region.addObject(change.original());
            }
        }
        shown.clear();
    }
}
