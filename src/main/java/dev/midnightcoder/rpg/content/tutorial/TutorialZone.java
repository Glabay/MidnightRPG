package dev.midnightcoder.rpg.content.tutorial;

import java.util.List;

/**
 * An area of Tutorial Island the player can't walk into until they reach the step that needs it.
 * Coordinates are tiles, both corners included.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record TutorialZone(String name, int minX, int minY, int maxX, int maxY, TutorialStep openedBy) {

    public static final List<TutorialZone> TUTORIAL_ISLAND = List.of(
        new TutorialZone("Mine", 12, 23, 23, 32, TutorialStep.MINE_COPPER),
        new TutorialZone("Dock", 61, 94, 69, 102, TutorialStep.CATCH_FISH),
        new TutorialZone("Forge", 54, 90, 59, 94, TutorialStep.SMELT_BRONZE),
        new TutorialZone("Pasture", 73, 28, 89, 58, TutorialStep.KILL_CHICKEN),
        new TutorialZone("Bank", 60, 11, 72, 19, TutorialStep.OPEN_BANK)
    );

    public boolean contains(int tileX, int tileY) {
        return tileX >= minX && tileX <= maxX && tileY >= minY && tileY <= maxY;
    }
}
