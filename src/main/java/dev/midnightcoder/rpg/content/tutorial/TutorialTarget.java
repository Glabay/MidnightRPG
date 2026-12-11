package dev.midnightcoder.rpg.content.tutorial;

import java.util.Set;

/**
 * What the tutorial arrow points at for a step.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface TutorialTarget {
    /** The step can be done anywhere, so there is no arrow. */
    record None() implements TutorialTarget { }

    /** The nearest living NPC with this id. */
    record Npc(int npcId) implements TutorialTarget { }

    /** The nearest object with any of these ids. */
    record Objects(Set<Integer> objectIds) implements TutorialTarget {
        public Objects(Integer... objectIds) {
            this(Set.of(objectIds));
        }
    }

    TutorialTarget NONE = new None();
}
