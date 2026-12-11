package dev.midnightcoder.rpg.content.tutorial;

/**
 * Something the player did that may complete a tutorial step.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface TutorialEvent {
    /** An item gathered from a tree, rock or fishing spot. */
    record Gathered(int itemId) implements TutorialEvent { }

    /** An item successfully made by cooking, smelting, smithing, fletching or crafting. */
    record Made(int itemId) implements TutorialEvent { }

    record FireLit() implements TutorialEvent { }

    record Killed(int npcId) implements TutorialEvent { }

    record BankOpened() implements TutorialEvent { }
}
