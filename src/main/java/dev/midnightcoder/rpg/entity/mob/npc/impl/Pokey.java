package dev.midnightcoder.rpg.entity.mob.npc.impl;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.npc.behaviors.WanderBehavior;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.shared.npc.NpcId;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-19
 */
public class Pokey extends NPC {

    public Pokey(int tileX, int tileY, GameMap currentMap, NpcManager npcManager, GameContext context) {
        super(NpcId.POKEY, new Vec2i(tileX << 5, tileY << 5), currentMap, npcManager, context, context.getGameServices().dropManager());
        addBehavior(new WanderBehavior(this));
    }

    @Override
    protected int getInteractionDistance() {
        return 2;
    }

    @Override
    public void handleMenuOption(Player player, String option) {
        var gs = getContext();
        switch (option.toLowerCase()) {
            case "talk-to" -> {
                if (!entityWithinDist(this, getInteractionDistance(), player)) {
                    player.getInterfaces().showInfo("Too far away", "You are too far away to interact with this.");
                    return;
                }
                if (!gs.talkThroughServer(player, this) && !gs.getTutorial().talkTo(player, this)) {
                    gs.getGameServices().dialogueManager().start(player, "pokey_greeting", this);
                }
            }
            case "examine" ->
                player.getInterfaces().showInfo(getDefinition().getName(), getDefinition().getDescription());
        }
    }
}
