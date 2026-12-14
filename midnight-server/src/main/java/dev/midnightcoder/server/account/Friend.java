package dev.midnightcoder.server.account;

/**
 * An account on another's friends list, as its player spells their name.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record Friend(
    long accountId,
    String username
) {}
