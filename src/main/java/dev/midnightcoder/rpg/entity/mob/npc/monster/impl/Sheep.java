package dev.midnightcoder.rpg.entity.mob.npc.monster.impl;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.npc.monster.Monster;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.util.NpcId;

/**
 * Drops wool, spun into cloth for robes.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class Sheep extends Monster {

    public Sheep(int tileX, int tileY, GameMap currentMap, NpcManager npcManager, GameScreen gameScreen, DropManager dropManager) {
        super(NpcId.SHEEP, new Vec2i(tileX << 5, tileY << 5), currentMap, npcManager, gameScreen, dropManager);
    }
}
