package dev.midnightcoder.server.skill;

import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.Skill;
import dev.midnightcoder.shared.skill.SkillType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link SkillRules}: the experience the server takes, and what it tells the player.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class SkillRulesTest {
    private final List<ServerPacket.SkillUpdate> sent = new ArrayList<>();
    private final SkillRules<String> rules = new SkillRules<>();

    @Test
    @DisplayName("a new character starts at level 1, but 10 in Hitpoints, and is told every skill once")
    void starter() {
        var skills = rules.enter("alice", 1, true, List.of());
        assertEquals(1, skills.level(SkillType.WOODCUTTING));
        assertEquals(Skill.STARTING_HITPOINTS_LEVEL, skills.level(SkillType.HITPOINTS));
        sync();
        assertEquals(SkillType.values().length, sent.size());
        sent.clear();
        sync();
        assertTrue(sent.isEmpty());
    }

    @Test
    @DisplayName("stored experience comes back, and is stored the same again")
    void restore() {
        var skills = rules.enter("alice", 1, false, List.of(new StoredSkill(SkillType.ATTACK, 900)));
        assertEquals(900, skills.experience(SkillType.ATTACK));
        assertTrue(skills.stored().contains(new StoredSkill(SkillType.ATTACK, 900)));
    }

    @Test
    @DisplayName("experience the server adds is sent, and only for the skill that changed")
    void changes() {
        var skills = rules.enter("alice", 1, true, List.of());
        sync();
        sent.clear();
        skills.addExperience(SkillType.WOODCUTTING, 25);
        sync();
        sync();
        assertEquals(List.of(new ServerPacket.SkillUpdate(SkillType.WOODCUTTING, 25)), sent);
    }

    private void sync() {
        rules.sync((_, packet) -> sent.add((ServerPacket.SkillUpdate) packet));
    }
}
