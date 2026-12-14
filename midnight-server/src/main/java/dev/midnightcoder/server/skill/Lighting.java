package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillChecks;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.Optional;

/**
 * Lighting logs on the tile the player stands on, trying until the fire catches or they move off it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Lighting<K> extends Activity<K> {
    static final int CYCLE_TICKS = 2;

    private final ServerRegion region;
    private final TilePoint tile;
    private final FireLogDefinition log;

    Lighting(K key, SkillingContext<K> context, ServerRegion region, TilePoint tile, FireLogDefinition log) {
        super(key, context);
        this.region = region;
        this.tile = tile;
        this.log = log;
    }

    @Override
    protected boolean canStart(Presence presence) {
        if (context.level(key, SkillType.FIREMAKING) < log.getLevelRequired()) {
            message("You need a Firemaking level of %d to light %s.".formatted(log.getLevelRequired(), context.itemName(log.getItemId())));
            return false;
        }
        if (tool().isEmpty()) {
            message("You need something to light the logs with.");
            return false;
        }
        if (context.objects()
                .objectAt(region, tile)
                .isPresent() || context.objects()
                .fire(region, tile)
                .isPresent()) {
            message("You can't light a fire here.");
            return false;
        }
        message("You attempt to light the logs.");
        return true;
    }

    @Override
    protected boolean canContinue(Presence presence) {
        return presence.region() == region && presence.tile()
            .equals(tile) && context.backpack(key)
                   .contains(log.getItemId(), 1);
    }

    @Override
    protected boolean performCycle(Presence presence) {
        var tool = tool();
        if (tool.isEmpty()) {
            return false;
        }
        var level = context.level(key, SkillType.FIREMAKING);
        if (context.random()
                .nextDouble() >= SkillChecks.successChance(
            level, tool.get()
                .getPower(), log.getLevelRequired()
        )) {
            return true;
        }
        if (! context.objects()
            .light(region, tile, log.getFireObjectId(), log.getBurnTicks())) {
            message("You can't light a fire here.");
            return false;
        }
        context.backpack(key)
            .remove(log.getItemId(), 1);
        context.players()
            .addExperience(key, SkillType.FIREMAKING, log.getExperience());
        message("The fire catches and the logs begin to burn.");
        context.players()
            .done(key, new ServerPacket.SkillDone(ServerPacket.SkillDoneKind.FIRE_LIT, log.getItemId()));
        return false;
    }

    private Optional<SkillToolDefinition> tool() {
        return context.bestTool(key, SkillType.FIREMAKING);
    }

    @Override
    protected int cycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    protected int iconItemId() {
        return tool().map(SkillToolDefinition::getItemId)
            .orElse(log.getItemId());
    }
}
