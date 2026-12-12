package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.content.tutorial.TutorialStep;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.npc.impl.Pokey;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.save.SaveManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests that the game saves as soon as the tutorial moves on, so a crash doesn't lose the step.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class TutorialSaveTest {

    @Test
    @DisplayName("hearing a guide out saves the game, and a briefing that moves nothing on doesn't")
    void savesWhenTheTutorialMovesOn() {
        AssetManager.getInstance().loadAssets();
        var cache = CacheReader.getInstance();
        var saves = new AtomicInteger();
        var groundItems = new GroundItemManager();
        var dialogues = new DialogueManager(cache);
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, dialogues, new SaveManager(saves::incrementAndGet),
            new ProjectileManager());
        var world = new GameWorld(services);
        dialogues.setContext(world);
        var player = world.start(true, "Glabay");
        var pokey = new Pokey(player.getTile().x(), player.getTile().y(), player.getCurrentMap(), services.npcManager(), world);
        var before = saves.get();

        world.getTutorial().onBriefed(player, pokey);
        assertEquals(TutorialStep.CHOP_LOGS, player.getTutorialProgress().getStep());
        assertEquals(before + 1, saves.get());

        world.getTutorial().onBriefed(player, pokey);
        assertEquals(before + 1, saves.get(), "Pokey has nothing more to brief");
    }
}
