package dev.midnightcoder.server.skill;

import dev.midnightcoder.shared.skill.SkillType;

/**
 * One skill of an account, as the accounts database keeps it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record StoredSkill(
    SkillType skill,
    int experience
) {}
