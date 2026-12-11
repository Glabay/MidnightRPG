package dev.midnightcoder.rpg.content.skills.gathering;

import dev.midnightcoder.rpg.content.tutorial.TutorialEvent;
import dev.midnightcoder.cache.model.SkillResourceDefinition;
import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.rpg.content.skills.SkillChecks;
import dev.midnightcoder.rpg.content.skills.SkillingAction;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Gathers from any object that has a skill resource in the cache (rocks, trees, fishing spots).
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class GatheringAction extends SkillingAction {
    static final int CYCLE_TICKS = 3;

    private final GameObject target;
    private final SkillResourceDefinition resource;
    private final SkillType skillType;
    private final List<SkillToolDefinition> tools;

    public GatheringAction(Player player, GameObject target, SkillResourceDefinition resource, GameScreen gameScreen) {
        super(player, gameScreen);
        this.target = target;
        this.resource = resource;
        this.skillType = SkillType.fromCache(resource.getSkill());
        this.tools = gameScreen.getGameServices().cacheReader().getSkillTools(resource.getSkill());
    }

    @Override
    protected boolean canContinue() {
        return isNear(target);
    }

    @Override
    protected boolean canStart() {
        var level = getLevel(skillType);
        if (level < resource.getLevelRequired()) {
            player.sendMessage("You need a %s level of %d to do that.".formatted(skillType.getDisplayName(), resource.getLevelRequired()));
            return false;
        }
        return hasToolAndRoom();
    }

    @Override
    protected boolean performCycle() {
        if (!hasToolAndRoom()) {
            return false;
        }
        var tool = SkillChecks.findBestTool(tools, player.getCarriedItems(), getLevel(skillType)).orElseThrow();
        var chance = SkillChecks.successChance(getLevel(skillType), tool.getPower(), resource.getLevelRequired());
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return true;
        }
        player.addItem(Item.of(resource.getProductItemId()));
        player.getSkillSet().getSkill(skillType).addExp(resource.getExperience());
        player.sendMessage("You get some %s.".formatted(itemName(resource.getProductItemId())));
        reportToTutorial(new TutorialEvent.Gathered(resource.getProductItemId()));

        if (ThreadLocalRandom.current().nextInt(100) < resource.getDepletionChance()) {
            gameScreen.depleteResource(target, resource);
            return false;
        }
        return true;
    }

    private boolean hasToolAndRoom() {
        if (SkillChecks.findBestTool(tools, player.getCarriedItems(), getLevel(skillType)).isEmpty()) {
            player.sendMessage("You need a %s tool you have the level to use.".formatted(skillType.getDisplayName().toLowerCase()));
            return false;
        }
        if (!player.getBackpack().hasRoomFor(Item.of(resource.getProductItemId()))) {
            player.sendMessage("Your backpack is too full to hold any more.");
            return false;
        }
        return true;
    }

    @Override
    protected int getCycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    public int getIconItemId() {
        return SkillChecks.findBestTool(tools, player.getCarriedItems(), getLevel(skillType))
            .map(SkillToolDefinition::getItemId)
            .orElse(-1);
    }
}
