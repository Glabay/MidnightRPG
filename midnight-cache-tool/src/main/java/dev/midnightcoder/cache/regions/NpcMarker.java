package dev.midnightcoder.cache.regions;

/**
 * Where an NPC spawns in the region being painted, and who.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record NpcMarker(Cell cell, String name) {
}
