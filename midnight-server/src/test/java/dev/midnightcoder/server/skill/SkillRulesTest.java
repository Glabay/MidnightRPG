package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.cache.model.SkillResourceDefinition;
import dev.midnightcoder.shared.net.ClientPacket;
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
    private final SkillRules<String> rules = new SkillRules<>(new ExperienceLimits(List.of(resource()), List.of(),
        List.of(fireLog())));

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
    @DisplayName("a claim one action could give is added, and answered with only the skill that changed")
    void claims() {
        rules.enter("alice", 1, true, List.of());
        sync();
        sent.clear();
        rules.claim("alice", new ClientPacket.ExperienceGained(1, SkillType.WOODCUTTING, 25));
        sync();
        assertEquals(List.of(new ServerPacket.SkillUpdate(1, SkillType.WOODCUTTING, 25)), sent);
    }

    @Test
    @DisplayName("a claim of more than one action gives, or in a skill the game doesn't train, is answered unchanged")
    void badClaims() {
        rules.enter("alice", 1, true, List.of());
        sync();
        sent.clear();
        rules.claim("alice", new ClientPacket.ExperienceGained(1, SkillType.WOODCUTTING, 26));
        rules.claim("alice", new ClientPacket.ExperienceGained(2, SkillType.FISHING, 10));
        rules.claim("alice", new ClientPacket.ExperienceGained(3, SkillType.FIREMAKING, -40));
        sync();
        assertEquals(List.of(new ServerPacket.SkillUpdate(3, SkillType.FIREMAKING, 0)), sent,
            "the last claim is answered with the skill it named, as it is");
        var skills = rules.owned("alice").orElseThrow().skills();
        assertEquals(0, skills.experience(SkillType.WOODCUTTING));
        assertEquals(0, skills.experience(SkillType.FISHING));
    }

    private void sync() {
        rules.sync((_, packet) -> sent.add((ServerPacket.SkillUpdate) packet));
    }

    private static SkillResourceDefinition resource() {
        var resource = new SkillResourceDefinition(1);
        resource.setSkill("WOODCUTTING");
        resource.setExperience(25);
        return resource;
    }

    private static FireLogDefinition fireLog() {
        var log = new FireLogDefinition(1);
        log.setExperience(40);
        return log;
    }
}
