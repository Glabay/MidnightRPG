package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.tutorial.TutorialEvent;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that a game connected to the server shows the server's tutorial progress and doesn't move it on itself.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class TutorialFollowTest {

    @Test
    @DisplayName("following the server, the tutorial takes the server's step and ignores what the game saw")
    void followsTheServer() {
        AssetManager.getInstance().loadAssets();
        var cache = CacheReader.getInstance();
        var groundItems = new GroundItemManager();
        var dialogues = new DialogueManager(cache);
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, dialogues, new SaveManager(() -> { }),
            new ProjectileManager());
        var world = new GameWorld(services);
        dialogues.setContext(world);
        var player = world.start(true, "Glabay");
        var tutorial = world.getTutorial();

        tutorial.followServer();
        tutorial.follow(player, TutorialStep.CHOP_LOGS, true, false);
        tutorial.onEvent(player, new TutorialEvent.Gathered(ItemId.NORMAL_LOGS));
        var progress = player.getTutorialProgress();
        assertEquals(TutorialStep.CHOP_LOGS, progress.getStep(), "only the server moves the tutorial on");
        assertTrue(progress.isBriefed());

        tutorial.follow(player, TutorialStep.OPEN_BANK, false, true);
        assertTrue(progress.isComplete());
    }
}
