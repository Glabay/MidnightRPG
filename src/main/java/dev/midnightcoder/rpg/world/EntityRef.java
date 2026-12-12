package dev.midnightcoder.rpg.world;

/**
 * Names something in the world in a message between the game and a player's screen, where the game's own objects
 * can't be passed: NPCs and players by their index, ground items by their id, objects by the tile they stand on.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface EntityRef {

    record NpcRef(int index) implements EntityRef {
    }

    record PlayerRef(int index) implements EntityRef {
    }

    /** Another player, by their number on the server. */
    record OtherPlayerRef(int index) implements EntityRef {
    }

    record ObjectRef(int x, int y) implements EntityRef {
    }

    record GroundItemRef(int uid) implements EntityRef {
    }
}
