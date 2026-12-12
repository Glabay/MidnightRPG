package dev.midnightcoder.rpg.entity.mob.npc.impl;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.GameContext;

import java.util.Locale;

/**
 * A Tutorial Island instructor. Talking to one starts their lesson when the tutorial reaches it, and otherwise
 * reminds the player of their current task.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class TutorialGuide extends NPC {

    public TutorialGuide(int npcId, int tileX, int tileY, GameMap currentMap, NpcManager npcManager, GameContext context) {
        super(npcId, new Vec2i(tileX << 5, tileY << 5), currentMap, npcManager, context, context.getGameServices().dropManager());
    }

    @Override
    protected int getInteractionDistance() {
        return 2;
    }

    @Override
    public void handleMenuOption(Player player, String option) {
        var context = getContext();
        switch (option.toLowerCase(Locale.ROOT)) {
            case "talk-to" -> {
                if (!entityWithinDist(this, getInteractionDistance(), player)) {
                    player.getInterfaces().showInfo("Too far away", "You are too far away to interact with this.");
                    return;
                }
                if (context.talkThroughServer(player, this)) {
                    return;
                }
                if (!context.getTutorial().talkTo(player, this)) {
                    context.getTutorial().remind(player, this);
                }
            }
            case "examine" -> player.getInterfaces().showInfo(getDefinition().getName(), getDefinition().getDescription());
            default -> player.sendMessage("Nothing interesting happens.");
        }
    }
}
