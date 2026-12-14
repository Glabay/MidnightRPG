package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.model.SkillResourceDefinition;
import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillChecks;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.Optional;

/**
 * Chopping, mining or fishing at an object until the backpack is full or the object runs out, which then runs out
 * for everyone.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Gathering<K> extends Activity<K> {
    static final int CYCLE_TICKS = 3;

    private final ServerRegion region;
    private final TilePoint tile;
    private final int objectId;
    private final SkillResourceDefinition resource;
    private final SkillType skill;

    Gathering(K key, SkillingContext<K> context, ServerRegion region, TilePoint tile, SkillResourceDefinition resource) {
        super(key, context);
        this.region = region;
        this.tile = tile;
        this.objectId = resource.getObjectId();
        this.resource = resource;
        this.skill = SkillType.fromCache(resource.getSkill());
    }

    @Override
    protected boolean canStart(Presence presence) {
        if (context.level(key, skill) < resource.getLevelRequired()) {
            message("You need a %s level of %d to do that.".formatted(skill.getDisplayName(), resource.getLevelRequired()));
            return false;
        }
        return hasToolAndRoom();
    }

    @Override
    protected boolean canContinue(Presence presence) {
        return presence.region() == region && SkillingContext.near(presence.tile(), tile) && context.objects()
            .objectAt(region, tile)
            .equals(Optional.of(objectId));
    }

    @Override
    protected boolean performCycle(Presence presence) {
        if (! hasToolAndRoom()) {
            return false;
        }
        var tool = tool().orElseThrow();
        var chance = SkillChecks.successChance(context.level(key, skill), tool.getPower(), resource.getLevelRequired());
        if (context.random()
                .nextDouble() >= chance) {
            return true;
        }
        var product = context.item(resource.getProductItemId(), 1);
        if (product.isEmpty()) {
            return false;
        }
        context.backpack(key)
            .add(product.get());
        context.players()
            .addExperience(key, skill, resource.getExperience());
        message("You get some %s.".formatted(context.itemName(resource.getProductItemId())));
        context.players()
            .done(key, new ServerPacket.SkillDone(ServerPacket.SkillDoneKind.GATHERED, resource.getProductItemId()));
        if (context.random()
                .nextInt(100) < resource.getDepletionChance()) {
            context.objects()
                .deplete(region, tile, resource.getDepletedObjectId(), resource.getRespawnTicks());
            return false;
        }
        return true;
    }

    private boolean hasToolAndRoom() {
        if (tool().isEmpty()) {
            message("You need a %s tool you have the level to use.".formatted(skill.getDisplayName()
                                                                                  .toLowerCase()));
            return false;
        }
        var product = context.item(resource.getProductItemId(), 1);
        if (product.isEmpty() || ! context.backpack(key)
            .hasRoomFor(product.get())) {
            message("Your backpack is too full to hold any more.");
            return false;
        }
        return true;
    }

    private Optional<SkillToolDefinition> tool() {
        return context.bestTool(key, skill);
    }

    @Override
    protected int cycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    protected int iconItemId() {
        return tool().map(SkillToolDefinition::getItemId)
            .orElse(ServerPacket.Skilling.NO_ICON);
    }
}
