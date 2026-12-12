package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link SkillSync}: taking in the server's experience.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class SkillSyncTest {
    private final SkillSync sync = new SkillSync();
    private final FakeSkills game = new FakeSkills();

    @Test
    @DisplayName("the server's experience replaces the game's, the latest for each skill, once")
    void takesServerExperience() {
        game.experience.put(SkillType.ATTACK, 40);
        sync.receive(new ServerPacket.SkillUpdate(SkillType.ATTACK, 900));
        sync.receive(new ServerPacket.SkillUpdate(SkillType.WOODCUTTING, 25));
        sync.receive(new ServerPacket.SkillUpdate(SkillType.WOODCUTTING, 50));
        sync.update(game);
        sync.update(game);
        assertEquals(900, game.experience.get(SkillType.ATTACK));
        assertEquals(50, game.experience.get(SkillType.WOODCUTTING));
        assertEquals(List.of(SkillType.ATTACK, SkillType.WOODCUTTING), game.set, "nothing set again without an update");
    }

    /** Experience in a plain map, noting each skill set. */
    private static final class FakeSkills implements SkillSync.Skills {
        private final Map<SkillType, Integer> experience = new EnumMap<>(SkillType.class);
        private final List<SkillType> set = new ArrayList<>();

        @Override
        public void setExperience(SkillType skill, int experience) {
            this.experience.put(skill, experience);
            set.add(skill);
        }
    }
}
