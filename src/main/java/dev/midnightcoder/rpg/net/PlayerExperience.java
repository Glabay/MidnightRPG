package dev.midnightcoder.rpg.net;

import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.skill.SkillType;

/**
 * The player's skills, as {@link SkillSync} reads and sets them. Experience the server raised is added, so the game
 * still announces any level gained.
 *
 * @param player whose skills these are
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record PlayerExperience(Player player) implements SkillSync.Skills {

    @Override
    public int experience(SkillType skill) {
        return player.getSkillSet().getSkill(skill).getExperienceInt();
    }

    @Override
    public void setExperience(SkillType skill, int experience) {
        var held = player.getSkillSet().getSkill(skill);
        var gained = experience - held.getExperienceInt();
        if (gained > 0) {
            held.addExp(gained);
        } else {
            held.setExperience(experience);
        }
    }
}
