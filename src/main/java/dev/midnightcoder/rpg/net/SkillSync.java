package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Keeps the player's experience as the server has it, while the game's own skilling still gives experience: what
 * the game gives is sent as a claim, and the server's experience replaces the game's once the server has dealt with
 * every claim sent.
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
        int experience(SkillType skill);

        /** Puts the skill at exactly this experience. */
        void setExperience(SkillType skill, int experience);
    }

    private final Consumer<ClientPacket> send;
    private final Map<SkillType, Integer> server = new EnumMap<>(SkillType.class);
    /** The experience the server will have once it has dealt with every claim sent. */
    private final Map<SkillType, Integer> expected = new EnumMap<>(SkillType.class);
    private final Set<SkillType> unapplied = EnumSet.noneOf(SkillType.class);
    private int seq;
    private int ack;

    /** @param send sends a claim to the server */
    public SkillSync(Consumer<ClientPacket> send) {
        this.send = send;
    }

    public void receive(ServerPacket.SkillUpdate update) {
        server.put(update.skill(), update.experience());
        unapplied.add(update.skill());
        ack = update.ack();
    }

    /**
     * Claims the experience the game gave since the last update, then, if the server has caught up with every
     * claim, puts its experience in place of the game's. A skill the server hasn't sent yet is left to the game.
     */
    public void update(Skills skills) {
        for (var entry : expected.entrySet()) {
            var skill = entry.getKey();
            var now = skills.experience(skill);
            if (now > entry.getValue()) {
                send.accept(new ClientPacket.ExperienceGained(++seq, skill, now - entry.getValue()));
            }
            entry.setValue(now);
        }
        if (ack != seq) {
            return;
        }
        for (var skill : unapplied) {
            var experience = server.get(skill);
            skills.setExperience(skill, experience);
            expected.put(skill, experience);
        }
        unapplied.clear();
    }
}
