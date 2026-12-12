package dev.midnightcoder.rpg.content.skills;

import dev.midnightcoder.shared.world.TilePoint;

import java.util.Optional;

/**
 * Where the player's skilling goes once the server runs it: the game asks, and the server checks, runs the attempts
 * and changes the items, skills and objects.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public interface ServerSkilling {

    /** Gathers at, or adds logs to, the object with its top-left on the tile. */
    void objectOption(TilePoint tile, int objectId, String option);

    /** Lights the logs in the backpack slot where the player stands. */
    void light(int slot, int itemId);

    /** @param station the top-left tile of the object the recipe is made at, or nothing for one made anywhere */
    void make(int recipeId, Optional<TilePoint> station);
}
