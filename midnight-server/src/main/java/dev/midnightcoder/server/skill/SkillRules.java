package dev.midnightcoder.server.skill;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Each logged-in player's skills, from login until they leave, when they are handed back to be kept. Takes the
 * experience the game's own skilling rules claim, if one action could give that much, and tells each player their
 * experience as it changes. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class SkillRules<K> {
    private static final Logger log = LoggerFactory.getLogger(SkillRules.class);

    /** A player's skills and the account they belong to. */
    public record Owned(long accountId, PlayerSkills skills) {
    }

    private final ExperienceLimits limits;
    private final Map<K, Holder> players = new LinkedHashMap<>();

    public SkillRules(ExperienceLimits limits) {
        this.limits = limits;
    }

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

    /** Adds the experience the game claims, if one action could give that much; either way the claim is answered. */
    public void claim(K key, ClientPacket.ExperienceGained claim) {
        var holder = players.get(key);
        if (holder == null) {
            return;
        }
        holder.ack = claim.seq();
        if (limits.allows(claim.skill(), claim.amount())) {
            holder.skills.addExperience(claim.skill(), claim.amount());
        } else {
            log.debug("Turned down {} experience in {} for account {}", claim.amount(), claim.skill(), holder.accountId);
            holder.resend = claim.skill();
        }
    }

    /** Tells each player of every skill whose experience changed, and answers their claims. */
    public void sync(BiConsumer<K, ServerPacket> send) {
        players.forEach((key, holder) -> {
            var answered = false;
            for (var skill : SkillType.values()) {
                var experience = holder.skills.experience(skill);
                if (!Integer.valueOf(experience).equals(holder.sent.put(skill, experience)) || skill == holder.resend) {
                    send.accept(key, new ServerPacket.SkillUpdate(holder.ack, skill, experience));
                    answered = true;
                }
            }
            if (!answered && holder.ack != holder.ackSent) {
                // A claim must be answered even when it changed nothing, so the game stops waiting on it.
                var skill = SkillType.HITPOINTS;
                send.accept(key, new ServerPacket.SkillUpdate(holder.ack, skill, holder.skills.experience(skill)));
            }
            holder.ackSent = holder.ack;
            holder.resend = null;
        });
    }

    /** One player's skills, and what they were last told about them. */
    private static final class Holder {
        private final long accountId;
        private final PlayerSkills skills;
        private final Map<SkillType, Integer> sent = new EnumMap<>(SkillType.class);
        private int ack;
        private int ackSent;
        private SkillType resend;

        private Holder(long accountId, PlayerSkills skills) {
            this.accountId = accountId;
            this.skills = skills;
        }

        private Owned owned() {
            return new Owned(accountId, skills);
        }
    }
}
