package dev.midnightcoder.rpg.content.skills.firemaking;

import dev.midnightcoder.shared.skill.SkillChecks;
import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.rpg.content.skills.SkillingAction;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.util.GameTick;

import java.util.List;
import java.util.Optional;

/**
 * Feeds the player's logs into a burning fire one at a time, keeping it alive longer and training Firemaking.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class AddLogsAction extends SkillingAction {
    static final int CYCLE_TICKS = 3;

    private final Campfire campfire;
    private final List<FireLogDefinition> logs;

    public AddLogsAction(Player player, Campfire campfire, GameContext context) {
        super(player, context);
        this.campfire = campfire;
        this.logs = context.getGameServices().cacheReader().getFireLogs();
    }


    @Override
    protected boolean canStart() {
        if (campfire.isFull()) {
            player.sendMessage("The fire is already burning as high as it can.");
            return false;
        }
        if (SkillChecks.findLog(logs, player.getBackpack(), getLevel(SkillType.FIREMAKING)).isEmpty()) {
            player.sendMessage("You have no logs you can add to the fire.");
            return false;
        }
        return true;
    }

    @Override
    protected boolean canContinue() {
        return isNear(campfire.getFire());
    }

    @Override
    protected boolean performCycle() {
        var log = SkillChecks.findLog(logs, player.getBackpack(), getLevel(SkillType.FIREMAKING));
        if (log.isEmpty()) {
            player.sendMessage("You have no more logs to add.");
            return false;
        }
        if (!campfire.addFuel(GameTick.toUpdates(log.get().getBurnTicks()))) {
            player.sendMessage("The fire is burning as high as it can.");
            return false;
        }
        player.getBackpack().remove(log.get().getItemId(), 1);
        player.getSkillSet().getSkill(SkillType.FIREMAKING).addExp(log.get().getExperience());
        player.sendMessage("You add the %s to the fire.".formatted(itemName(log.get().getItemId())));
        return true;
    }

    @Override
    protected int getCycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    public int getIconItemId() {
        return SkillChecks.findLog(logs, player.getBackpack(), getLevel(SkillType.FIREMAKING))
            .map(FireLogDefinition::getItemId)
            .orElse(-1);
    }
}
