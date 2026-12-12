package dev.midnightcoder.server.skill;

import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Each logged-in player's skills, from login until they leave, when they are handed back to be kept. Fights and
 * skilling on the server add the experience; each player is told theirs as it changes. Used only on the game
 * thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class SkillRules<K> {
    /** A player's skills and the account they belong to. */
    public record Owned(long accountId, PlayerSkills skills) {
    }

    private final Map<K, Holder> players = new LinkedHashMap<>();

    /** Gives a player who just logged in their stored skills, or a new character's. */
    public PlayerSkills enter(K key, long accountId, boolean newAccount, List<StoredSkill> stored) {
        var skills = newAccount ? PlayerSkills.starter() : PlayerSkills.restore(stored);
        players.put(key, new Holder(accountId, skills));
        return skills;
    }

    public Optional<Owned> owned(K key) {
        return Optional.ofNullable(players.get(key)).map(Holder::owned);
    }

    /** @return the skills of a player who is leaving, to be kept */
    public Optional<Owned> leave(K key) {
        return Optional.ofNullable(players.remove(key)).map(Holder::owned);
    }

    /** Tells each player of every skill whose experience changed since they were last told. */
    public void sync(BiConsumer<K, ServerPacket> send) {
        players.forEach((key, holder) -> {
            for (var skill : SkillType.values()) {
                var experience = holder.skills.experience(skill);
                if (!Integer.valueOf(experience).equals(holder.sent.put(skill, experience))) {
                    send.accept(key, new ServerPacket.SkillUpdate(skill, experience));
                }
            }
        });
    }

    /** One player's skills, and what they were last told about them. */
    private static final class Holder {
        private final long accountId;
        private final PlayerSkills skills;
        private final Map<SkillType, Integer> sent = new EnumMap<>(SkillType.class);

        private Holder(long accountId, PlayerSkills skills) {
            this.accountId = accountId;
            this.skills = skills;
        }

        private Owned owned() {
            return new Owned(accountId, skills);
        }
    }
}
