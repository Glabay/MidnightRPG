package dev.midnightcoder.rpg.dialogue.action;

import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.Map;
import java.util.Set;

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

    /** What an action is run with: the player talking, and the NPC they are talking to, which may be {@code null}. */
    @FunctionalInterface
    private interface Action {
        void run(GameScreen gameScreen, Player player, NPC npc);
    }

    private static final Map<String, Action> ACTIONS = Map.of(
        OPEN_BANK, (gameScreen, player, npc) -> gameScreen.openBank(player, npc),
        TUTORIAL_BRIEFED, (gameScreen, player, npc) -> gameScreen.getTutorial().onBriefed(player, npc),
        LEAVE_TUTORIAL, (gameScreen, player, _) -> gameScreen.getTutorial().leaveIsland(player),
        OPEN_SHOP, (gameScreen, player, npc) -> {
            if (npc != null) {
                gameScreen.openShop(player, npc);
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
    public static void run(String name, GameScreen gameScreen, Player player, NPC npc) {
        var action = ACTIONS.get(name.strip());
        if (action == null) {
            throw new IllegalArgumentException("Unknown dialogue action: '%s'".formatted(name));
        }
        action.run(gameScreen, player, npc);
    }
}
