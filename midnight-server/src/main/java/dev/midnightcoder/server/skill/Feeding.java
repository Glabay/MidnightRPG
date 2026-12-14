package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.server.object.TimedObject;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillChecks;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.Optional;

/**
 * Adding logs to a burning fire, one at a time, until it burns as high as it can or the logs run out.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Feeding<K> extends Activity<K> {
    static final int CYCLE_TICKS = 3;

    private final ServerRegion region;
    private final TilePoint tile;
    private final TimedObject fire;

    Feeding(K key, SkillingContext<K> context, ServerRegion region, TilePoint tile, TimedObject fire) {
        super(key, context);
        this.region = region;
        this.tile = tile;
        this.fire = fire;
    }

    @Override
    protected boolean canStart(Presence presence) {
        if (fire.isFull()) {
            message("The fire is already burning as high as it can.");
            return false;
        }
        if (log().isEmpty()) {
            message("You have no logs you can add to the fire.");
            return false;
        }
        return true;
    }

    @Override
    protected boolean canContinue(Presence presence) {
        return presence.region() == region && SkillingContext.near(presence.tile(), tile) && context.objects()
            .fire(region, tile)
            .filter(burning -> burning == fire)
            .isPresent();
    }

    @Override
    protected boolean performCycle(Presence presence) {
        var log = log();
        if (log.isEmpty()) {
            message("You have no more logs to add.");
            return false;
        }
        if (! fire.addTicks(log.get()
                                .getBurnTicks())) {
            message("The fire is burning as high as it can.");
            return false;
        }
        context.backpack(key)
            .remove(
                log.get()
                    .getItemId(), 1
            );
        context.players()
            .addExperience(
                key, SkillType.FIREMAKING, log.get()
                    .getExperience()
            );
        message("You add the %s to the fire.".formatted(context.itemName(log.get()
                                                                             .getItemId())));
        return true;
    }

    private Optional<FireLogDefinition> log() {
        return SkillChecks.findLog(
            context.definitions()
                .fireLogs(), context.backpack(key), context.level(key, SkillType.FIREMAKING)
        );
    }

    @Override
    protected int cycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    protected int iconItemId() {
        return log().map(FireLogDefinition::getItemId)
            .orElse(ServerPacket.Skilling.NO_ICON);
    }
}
