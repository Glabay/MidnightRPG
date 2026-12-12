package dev.midnightcoder.cache;

import java.util.Set;

/**
 * Which cache tables go to clients. The server alone decides what NPCs drop, where they spawn and what shops stock,
 * so those tables are never sent and are left out of both sides' manifests.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class CacheTables {
    public static final Set<String> SERVER_ONLY = Set.of("npc_drops", "npc_spawns", "shops");

    private CacheTables() {
    }
}
