package dev.midnightcoder.rpg.dialogue.action;

import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * The game actions a dialogue's action frames may name. Add an entry here to let dialogues in the cache trigger it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class DialogueActions {
    public static final String OPEN_BANK = "open_bank";
    public static final String TUTORIAL_BRIEFED = "tutorial_briefed";
    public static final String LEAVE_TUTORIAL = "leave_tutorial";
    public static final String OPEN_SHOP = "open_shop";

    /** Each action gets the game screen and the NPC being talked to, which may be {@code null}. */
    private static final Map<String, BiConsumer<GameScreen, NPC>> ACTIONS = Map.of(
        OPEN_BANK, GameScreen::openBank,
        TUTORIAL_BRIEFED, (gameScreen, npc) -> gameScreen.getTutorial().onBriefed(npc),
        LEAVE_TUTORIAL, (gameScreen, npc) -> gameScreen.getTutorial().leaveIsland(),
        OPEN_SHOP, (gameScreen, npc) -> {
            if (npc != null) {
                gameScreen.openShop(npc);
            }
        }
    );

    private DialogueActions() {
    }

    public static Set<String> names() {
        return ACTIONS.keySet();
    }

    public static boolean exists(String name) {
        return name != null && ACTIONS.containsKey(name.strip());
    }

    /**
     * @throws IllegalArgumentException for a name no action has; dialogues are checked for this when they load
     */
    public static void run(String name, GameScreen gameScreen, NPC npc) {
        var action = ACTIONS.get(name.strip());
        if (action == null) {
            throw new IllegalArgumentException("Unknown dialogue action: '%s'".formatted(name));
        }
        action.accept(gameScreen, npc);
    }
}
