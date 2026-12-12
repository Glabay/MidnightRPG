package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link SkillSync}: claiming the experience the game gave, and taking in the server's.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class SkillSyncTest {
    private final List<ClientPacket> sent = new ArrayList<>();
    private final SkillSync sync = new SkillSync(sent::add);
    private final FakeSkills game = new FakeSkills();

    @Test
    @DisplayName("the server's experience replaces the game's, and nothing is claimed for it")
    void takesServerExperience() {
        game.setExperience(SkillType.ATTACK, 40);
        sync.receive(new ServerPacket.SkillUpdate(0, SkillType.ATTACK, 900));
        sync.update(game);
        sync.update(game);
        assertEquals(900, game.experience(SkillType.ATTACK));
        assertTrue(sent.isEmpty());
    }

    @Test
    @DisplayName("nothing is claimed for a skill the server hasn't sent yet")
    void waitsForServer() {
        sync.update(game);
        game.setExperience(SkillType.FISHING, 10);
        sync.update(game);
        assertTrue(sent.isEmpty());
    }

    @Test
    @DisplayName("experience the game gives is claimed once, and an older update waits for the claim")
    void claims() {
        sync.receive(new ServerPacket.SkillUpdate(0, SkillType.WOODCUTTING, 0));
        sync.update(game);
        game.setExperience(SkillType.WOODCUTTING, 25);
        sync.update(game);
        sync.receive(new ServerPacket.SkillUpdate(0, SkillType.WOODCUTTING, 0));
        sync.update(game);
        assertEquals(25, game.experience(SkillType.WOODCUTTING), "the update the server sent before the claim waits");
        assertEquals(List.of(new ClientPacket.ExperienceGained(1, SkillType.WOODCUTTING, 25)), sent);
        sync.receive(new ServerPacket.SkillUpdate(1, SkillType.WOODCUTTING, 25));
        sync.update(game);
        assertEquals(25, game.experience(SkillType.WOODCUTTING));
        assertEquals(1, sent.size());
    }

    @Test
    @DisplayName("a claim the server turned down is undone, without being claimed again")
    void turnedDown() {
        sync.receive(new ServerPacket.SkillUpdate(0, SkillType.WOODCUTTING, 0));
        sync.update(game);
        game.setExperience(SkillType.WOODCUTTING, 5000);
        sync.update(game);
        sync.receive(new ServerPacket.SkillUpdate(1, SkillType.WOODCUTTING, 0));
        sync.update(game);
        sync.update(game);
        assertEquals(0, game.experience(SkillType.WOODCUTTING));
        assertEquals(1, sent.size());
    }

    /** Experience in a plain map. */
    private static final class FakeSkills implements SkillSync.Skills {
        private final Map<SkillType, Integer> experience = new EnumMap<>(SkillType.class);

        @Override
        public int experience(SkillType skill) {
            return experience.getOrDefault(skill, 0);
        }

        @Override
        public void setExperience(SkillType skill, int experience) {
            this.experience.put(skill, experience);
        }
    }
}
