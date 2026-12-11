package dev.midnightcoder.rpg.content.skills.firemaking;

import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.Region;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Keeps track of the fires players have lit, and puts them out when their logs burn away.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class FireManager {
    /** Five minutes: however many logs are added, a fire never holds more burn time than this. */
    static final int MAX_BURN_TICKS = 500;

    private final GameContext context;
    private final List<Campfire> campfires = new ArrayList<>();

    public FireManager(GameContext context) {
        this.context = context;
    }

    public Campfire light(Region region, Vec2i tile, FireLogDefinition log) {
        var fire = new GameObject(log.getFireObjectId(), region, tile, context);
        region.addObject(fire);
        var campfire = new Campfire(fire, GameTick.toUpdates(log.getBurnTicks()), GameTick.toUpdates(MAX_BURN_TICKS));
        campfires.add(campfire);
        return campfire;
    }

    public void update() {
        var burntOut = campfires.stream()
            .filter(Campfire::tick)
            .toList();
        for (var campfire : burntOut) {
            putOut(campfire);
            campfires.remove(campfire);
        }
    }

    public Optional<Campfire> find(GameObject object) {
        return campfires.stream()
            .filter(campfire -> campfire.getFire() == object)
            .findFirst();
    }

    /**
     * Puts out every fire, as when the player leaves the region they were lit in.
     */
    public void clear() {
        campfires.forEach(FireManager::putOut);
        campfires.clear();
    }

    private static void putOut(Campfire campfire) {
        if (campfire.getFire().getCurrentMap() instanceof Region region) {
            region.removeObject(campfire.getFire());
        }
    }
}
