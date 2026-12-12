package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Keeps the player's experience as the server has it: the server gives all of it, for fights and skilling alike,
 * and the game shows what it sends.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class SkillSync {

    /** The player's experience as the game holds it. */
    public interface Skills {
        /** Puts the skill at exactly this experience. */
        void setExperience(SkillType skill, int experience);
    }

    private final Map<SkillType, Integer> unapplied = new EnumMap<>(SkillType.class);

    public void receive(ServerPacket.SkillUpdate update) {
        unapplied.put(update.skill(), update.experience());
    }

    /** Puts the experience the server sent since the last update in place of the game's. */
    public void update(Skills skills) {
        unapplied.forEach(skills::setExperience);
        unapplied.clear();
    }
}
