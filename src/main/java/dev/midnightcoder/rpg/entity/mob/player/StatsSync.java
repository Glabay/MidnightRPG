package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Keeps a player's screen up to date with their skills, health and combat settings, sending each only when it
 * differs from what the screen was last told. The first sync sends everything.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class StatsSync {
    private final Map<SkillType, Integer> sentExperience = new EnumMap<>(SkillType.class);
    private ClientEvent.HealthChanged sentHealth;
    private ClientEvent.CombatSettingsChanged sentCombat;

    public void sync(Player player) {
        for (var skill : player.getSkillSet().getSkills()) {
            var experience = skill.getExperienceInt();
            var before = sentExperience.put(skill.getSkillType(), experience);
            if (before == null || before != experience) {
                player.getInterfaces().send(new ClientEvent.SkillChanged(skill.getSkillType(), experience));
            }
        }
        var health = new ClientEvent.HealthChanged(player.getCurrentHealth(), player.getMaxHealth());
        if (!health.equals(sentHealth)) {
            sentHealth = health;
            player.getInterfaces().send(health);
        }
        var combat = player.getCombat();
        var spell = combat.getAutocastSpell();
        var settings = new ClientEvent.CombatSettingsChanged(combat.getCombatType(), combat.getStyle(),
            spell == null ? ClientEvent.CombatSettingsChanged.NO_SPELL : spell.getId());
        if (!settings.equals(sentCombat)) {
            sentCombat = settings;
            player.getInterfaces().send(settings);
        }
    }
}
