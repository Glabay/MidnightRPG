package dev.midnightcoder.rpg.entity.mob.npc.monster;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.CombatStats;
import dev.midnightcoder.rpg.entity.combat.NpcCombat;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.npc.behaviors.CombatBehavior;
import dev.midnightcoder.rpg.entity.skill.SkillSet;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-06-24
 */
public class Monster extends NPC {
    protected final SkillSet skillSet;

    protected Mob target;

    public Monster(int id, Vec2i position, GameMap currentMap, NpcManager npcManager, GameScreen gameScreen, DropManager dropManager) {
        super(id, position, currentMap, npcManager, gameScreen, dropManager);
        this.skillSet = new SkillSet(this);
        var def = getDefinition();
        if (def != null) {
            if (def.getHealth() > 0) {
                setLevel(SkillType.HITPOINTS, def.getHealth());
            }
            if (def.getAttack() > 0) {
                setLevel(SkillType.ATTACK, def.getAttack());
            }
            if (def.getStrength() > 0) {
                setLevel(SkillType.STRENGTH, def.getStrength());
            }
            if (def.getDefence() > 0) {
                setLevel(SkillType.DEFENCE, def.getDefence());
            }
            if (def.getRanged() > 0) {
                setLevel(SkillType.RANGED, def.getRanged());
            }
            if (def.getMagic() > 0) {
                setLevel(SkillType.MAGIC, def.getMagic());
            }
            this.combat = new NpcCombat(this);
        } else {
            this.combatStats = new CombatStats(skillSet.getSkill(SkillType.HITPOINTS).getLevel());
            this.combat = new NpcCombat(this);
        }
        addBehavior(new CombatBehavior(this));
    }

    @Override
    protected int getInteractionDistance() {
        return 2;
    }

    @Override
    public int getWalkRadius() {
        return 4;
    }

    public Mob getTarget() {
        return target;
    }

    public void setTarget(Mob target) {
        this.target = target;
        if (combat != null && combat.getTarget() != target) {
            combat.setTarget(target);
        }
    }

    public SkillSet getSkillSet() {
        return skillSet;
    }

    @Override
    public int getSkillLevel(SkillType skillType) {
        return skillSet.getSkill(skillType).getLevel();
    }

    @Override
    protected int getMaxHealth() {
        // The skill set does not exist yet while the NPC constructor builds the initial health pool.
        return skillSet == null ? super.getMaxHealth() : skillSet.getSkill(SkillType.HITPOINTS).getLevel();
    }

    @Override
    protected void respawn() {
        super.respawn();
        target = null;
    }

    public void setLevel(SkillType skill, int level) {
        skillSet.getSkill(skill).setLevel(level);
        if (skill == SkillType.HITPOINTS) {
            this.combatStats = new CombatStats(level);
        }
    }
}
