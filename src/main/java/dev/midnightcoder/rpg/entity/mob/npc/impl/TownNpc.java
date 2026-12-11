package dev.midnightcoder.rpg.entity.mob.npc.impl;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.Locale;

/**
 * A townsperson with no special behaviour: Talk-to starts the dialogue their spawn names, and Trade opens
 * the shop they run.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class TownNpc extends NPC {
    private final String dialogueId;

    public TownNpc(int npcId, Vec2i position, GameMap currentMap, NpcManager npcManager, GameScreen gameScreen, String dialogueId) {
        super(npcId, position, currentMap, npcManager, gameScreen, gameScreen.getGameServices().dropManager());
        this.dialogueId = dialogueId == null ? "" : dialogueId.strip();
    }

    @Override
    protected int getInteractionDistance() {
        return 2;
    }

    @Override
    public void handleMenuOption(Player player, String option) {
        var gameScreen = getGameScreen();
        var choice = option.toLowerCase(Locale.ROOT);
        if (choice.equals("examine")) {
            player.getInterfaces().showInfo(getDefinition().getName(), getDefinition().getDescription());
            return;
        }
        if (!entityWithinDist(this, getInteractionDistance(), player)) {
            player.getInterfaces().showInfo("Too far away", "You are too far away to interact with this.");
            return;
        }
        switch (choice) {
            case "talk-to" -> talk(gameScreen, player);
            case "trade" -> gameScreen.openShop(player, this);
            default -> player.sendMessage("Nothing interesting happens.");
        }
    }

    private void talk(GameScreen gameScreen, Player player) {
        if (dialogueId.isEmpty()) {
            player.sendMessage("They don't have time to chat.");
            return;
        }
        gameScreen.getGameServices().dialogueManager().start(player, dialogueId, this);
    }
}
