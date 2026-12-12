package dev.midnightcoder.rpg.world;

/**
 * Something that happened in a region that everyone there may see, such as a hit landing. Single-player draws it
 * for the region the player is in; the server will send it to every player in the region.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface RegionEvent {

    /** A hit landed on the mob; a damage of 0 is a miss or a block. */
    record Hit(EntityRef target, int damage) implements RegionEvent {
    }

    /** An arrow or spell left the source for the target, drawn with the texture. */
    record ProjectileLaunched(EntityRef source, EntityRef target, int textureId) implements RegionEvent {
    }

    /** The mob died or came back, so any hits still showing on it are over. */
    record HitsCleared(EntityRef target) implements RegionEvent {
    }
}
