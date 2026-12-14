package dev.midnightcoder.server.world;

import dev.midnightcoder.shared.world.TilePoint;

/**
 * Where an account's player stood when it was last saved.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record StoredPlace(
    int regionId,
    TilePoint tile
) {}
