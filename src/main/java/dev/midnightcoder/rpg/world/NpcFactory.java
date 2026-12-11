package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.behaviors.WanderBehavior;
import dev.midnightcoder.rpg.entity.mob.npc.impl.Banker;
import dev.midnightcoder.rpg.entity.mob.npc.impl.Pokey;
import dev.midnightcoder.rpg.entity.mob.npc.impl.TownNpc;
import dev.midnightcoder.rpg.entity.mob.npc.impl.TutorialGuide;
import dev.midnightcoder.rpg.entity.mob.npc.monster.Monster;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.util.NpcId;

/**
 * Creates the NPC for a spawn. NPCs with their own behaviour have a class; anyone with a combat level is a
 * monster; everyone else is a townsperson who can talk or trade.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class NpcFactory {
    private final GameScreen gameScreen;
    private final GameServices gameServices;

    public NpcFactory(GameScreen gameScreen, GameServices gameServices) {
        this.gameScreen = gameScreen;
        this.gameServices = gameServices;
    }

    public NPC create(NpcSpawnDefinition spawn, Region region) {
        var npcManager = gameServices.npcManager();
        var x = spawn.getTileX();
        var y = spawn.getTileY();
        NPC npc = switch (spawn.getNpcId()) {
            case NpcId.POKEY -> new Pokey(x, y, region, npcManager, gameScreen);
            case NpcId.BANKER -> new Banker(x, y, region, npcManager, gameScreen);
            case NpcId.SURVIVAL_GUIDE, NpcId.MINING_GUIDE, NpcId.COMBAT_GUIDE ->
                new TutorialGuide(spawn.getNpcId(), x, y, region, npcManager, gameScreen);
            default -> createGeneric(spawn, region);
        };
        // Wandering knows nothing about fights, so it would drag a monster away from its target. Pokey wanders already.
        if (spawn.isWander() && !(npc instanceof Monster) && spawn.getNpcId() != NpcId.POKEY) {
            npc.addBehavior(new WanderBehavior(npc));
        }
        return npc;
    }

    private NPC createGeneric(NpcSpawnDefinition spawn, Region region) {
        var definition = gameServices.cacheReader().getNPCDefinition(spawn.getNpcId())
            .orElseThrow(() -> new IllegalStateException("NPC spawn %d names NPC %d, which isn't in the cache"
                .formatted(spawn.getId(), spawn.getNpcId())));
        var position = new Vec2i(spawn.getTileX() << 5, spawn.getTileY() << 5);
        if (definition.getCombatLevel() > 0) {
            return new Monster(spawn.getNpcId(), position, region, gameServices.npcManager(), gameScreen, gameServices.dropManager());
        }
        return new TownNpc(spawn.getNpcId(), position, region, gameServices.npcManager(), gameScreen, spawn.getDialogueId());
    }
}
