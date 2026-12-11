package dev.midnightcoder.rpg.entity.mob.npc.impl;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.util.NpcId;

import java.util.Locale;

/**
 * Stands in the bank. Talk-to greets the player and offers the bank; Bank opens it straight away.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class Banker extends NPC {
    static final String DIALOGUE_ID = "banker_greeting";

    public Banker(int tileX, int tileY, GameMap currentMap, NpcManager npcManager, GameScreen gameScreen) {
        super(NpcId.BANKER, new Vec2i(tileX << 5, tileY << 5), currentMap, npcManager, gameScreen, gameScreen.getGameServices().dropManager());
    }

    @Override
    protected int getInteractionDistance() {
        return 2;
    }

    @Override
    public void handleMenuOption(String option) {
        var gameScreen = getGameScreen();
        var choice = option.toLowerCase(Locale.ROOT);
        if (choice.equals("examine")) {
            gameScreen.getPlayer().getInterfaces().showInfo(getDefinition().getName(), getDefinition().getDescription());
            return;
        }
        if (!entityWithinDist(this, getInteractionDistance(), gameScreen.getPlayer())) {
            gameScreen.getPlayer().getInterfaces().showInfo("Too far away", "You are too far away to interact with this.");
            return;
        }
        switch (choice) {
            case "talk-to" -> gameScreen.getGameServices().dialogueManager().start(gameScreen.getPlayer(), DIALOGUE_ID, this);
            case "bank" -> gameScreen.openBank(this);
            default -> gameScreen.getPlayer().sendMessage("Nothing interesting happens.");
        }
    }
}
