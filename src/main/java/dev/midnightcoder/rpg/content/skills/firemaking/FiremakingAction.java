package dev.midnightcoder.rpg.content.skills.firemaking;

import dev.midnightcoder.rpg.content.tutorial.TutorialEvent;
import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.content.skills.SkillChecks;
import dev.midnightcoder.rpg.content.skills.SkillingAction;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.world.Region;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Tries to light a log where the player stands. Each attempt can fail, so lighting takes longer for logs near
 * the player's level and becomes almost instant as their Firemaking level outgrows the log.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class FiremakingAction extends SkillingAction {
    static final int CYCLE_TICKS = 2;

    private final FireLogDefinition log;
    private final List<SkillToolDefinition> tools;
    private final Vec2i tile;

    public FiremakingAction(Player player, FireLogDefinition log, GameContext context) {
        super(player, context);
        this.log = log;
        this.tools = context.getGameServices().cacheReader().getSkillTools(SkillType.FIREMAKING.name());
        this.tile = player.getTilePosition();
    }

    @Override
    protected boolean canStart() {
        var level = getLevel(SkillType.FIREMAKING);
        if (level < log.getLevelRequired()) {
            player.sendMessage("You need a Firemaking level of %d to light %s.".formatted(log.getLevelRequired(), itemName(log.getItemId())));
            return false;
        }
        if (findTool().isEmpty()) {
            player.sendMessage("You need something to light the logs with.");
            return false;
        }
        if (!(player.getCurrentMap() instanceof Region region) || region.isObjectAt(tile)) {
            player.sendMessage("You can't light a fire here.");
            return false;
        }
        player.sendMessage("You attempt to light the logs.");
        return true;
    }

    /**
     * Lighting stops if the player moves off the spot or no longer has the log.
     */
    @Override
    protected boolean canContinue() {
        return tile.equals(player.getTilePosition()) && player.getBackpack().contains(log.getItemId(), 1);
    }

    @Override
    protected boolean performCycle() {
        var tool = findTool();
        if (tool.isEmpty()) {
            return false;
        }
        var chance = SkillChecks.successChance(getLevel(SkillType.FIREMAKING), tool.get().getPower(), log.getLevelRequired());
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return true;
        }
        player.getBackpack().remove(log.getItemId(), 1);
        context.getFireManager().light((Region) player.getCurrentMap(), tile, log);
        player.getSkillSet().getSkill(SkillType.FIREMAKING).addExp(log.getExperience());
        player.sendMessage("The fire catches and the logs begin to burn.");
        reportToTutorial(new TutorialEvent.FireLit());
        player.stepAside();
        return false;
    }

    private Optional<SkillToolDefinition> findTool() {
        return SkillChecks.findBestTool(tools, player.getCarriedItems(), getLevel(SkillType.FIREMAKING));
    }

    @Override
    protected int getCycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    public int getIconItemId() {
        return findTool().map(SkillToolDefinition::getItemId).orElse(log.getItemId());
    }
}
