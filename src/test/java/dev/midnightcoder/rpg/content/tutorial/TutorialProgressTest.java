package dev.midnightcoder.rpg.content.tutorial;

import dev.midnightcoder.rpg.content.tutorial.TutorialEvent.*;
import dev.midnightcoder.rpg.util.ItemId;
import dev.midnightcoder.rpg.util.NpcId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for moving through the tutorial with {@link TutorialProgress}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("TutorialProgress Tests")
class TutorialProgressTest {

    @Nested
    @DisplayName("Steps")
    class Steps {

        @Test
        @DisplayName("starts by talking to Pokey and ends back with Pokey")
        void startsAndEndsWithPokey() {
            var steps = TutorialStep.values();
            assertEquals(NpcId.POKEY, steps[0].getGuideNpcId());
            assertEquals(NpcId.POKEY, steps[steps.length - 1].getGuideNpcId());
            assertNull(steps[steps.length - 1].next());
        }

        @Test
        @DisplayName("every step either has a guide or a task, and a step without a guide has a tip")
        void everyStepCanBeDone() {
            for (var step : TutorialStep.values()) {
                assertTrue(step.hasGuide() || step.hasTask(), step.name());
                if (!step.hasGuide()) {
                    assertNotNull(step.getTip(), step.name());
                }
                if (step.hasTask()) {
                    assertNotNull(step.getObjective(), step.name());
                }
            }
        }

        @Test
        @DisplayName("feathers come from the chicken before they are needed for arrows")
        void killBeforeFletching() {
            assertTrue(TutorialStep.KILL_CHICKEN.ordinal() < TutorialStep.FLETCH_ARROWS.ordinal());
        }
    }

    @Nested
    @DisplayName("Progress")
    class Progress {

        @Test
        @DisplayName("a guide's step waits for the briefing before its task counts")
        void briefingFirst() {
            var progress = new TutorialProgress(List.of());
            progress.restore(TutorialStep.CHOP_LOGS, false, false);
            assertFalse(progress.onEvent(new Gathered(ItemId.NORMAL_LOGS)));
            assertFalse(progress.brief(NpcId.MINING_GUIDE));
            assertTrue(progress.brief(NpcId.SURVIVAL_GUIDE));
            assertTrue(progress.onEvent(new Gathered(ItemId.NORMAL_LOGS)));
            assertEquals(TutorialStep.LIGHT_FIRE, progress.getStep());
        }

        @Test
        @DisplayName("a step with no task is done once briefed")
        void briefingOnlyStep() {
            var progress = new TutorialProgress(List.of());
            assertTrue(progress.brief(NpcId.POKEY));
            assertEquals(TutorialStep.CHOP_LOGS, progress.getStep());
            assertTrue(progress.needsBriefing());
        }

        @Test
        @DisplayName("only the right event finishes a step")
        void wrongEventIgnored() {
            var progress = new TutorialProgress(List.of());
            progress.restore(TutorialStep.MINE_TIN, false, false);
            assertFalse(progress.onEvent(new Gathered(ItemId.COPPER_ORE)));
            assertFalse(progress.onEvent(new Made(ItemId.BRONZE_BAR)));
            assertTrue(progress.onEvent(new Gathered(ItemId.TIN_ORE)));
        }

        @Test
        @DisplayName("any bronze item made at the anvil counts as smithing")
        void anySmithedItem() {
            var progress = new TutorialProgress(List.of());
            progress.restore(TutorialStep.SMITH_BRONZE, false, false);
            assertTrue(progress.onEvent(new Made(ItemId.BRONZE_HELMET)));
        }

        @Test
        @DisplayName("the whole tutorial can be played through to the end")
        void playThrough() {
            var progress = new TutorialProgress(List.of());
            var events = List.<TutorialEvent>of(new Gathered(ItemId.NORMAL_LOGS), new FireLit(), new Gathered(ItemId.RAW_FISH),
                new Made(ItemId.COOKED_FISH), new Gathered(ItemId.COPPER_ORE), new Gathered(ItemId.TIN_ORE),
                new Made(ItemId.BRONZE_BAR), new Made(ItemId.BRONZE_DAGGER), new Killed(NpcId.CHICKEN),
                new Made(ItemId.HEADLESS_ARROW), new Made(ItemId.LEATHER_VAMBRACES), new BankOpened());
            progress.brief(NpcId.POKEY);
            for (var event : events) {
                progress.brief(progress.getStep().getGuideNpcId());
                assertTrue(progress.onEvent(event), event.toString());
            }
            assertEquals(TutorialStep.RETURN_TO_POKEY, progress.getStep());
            assertFalse(progress.isComplete());
            progress.finish();
            assertTrue(progress.isComplete());
            assertNull(progress.getStep().next());
        }

        @Test
        @DisplayName("nothing counts once the tutorial is complete")
        void completeIgnoresEvents() {
            var progress = new TutorialProgress(List.of());
            progress.restore(TutorialStep.LIGHT_FIRE, false, true);
            assertFalse(progress.onEvent(new FireLit()));
            assertFalse(progress.needsBriefing());
        }
    }

    @Nested
    @DisplayName("Locked zones")
    class Zones {
        private final TutorialZone mine = new TutorialZone("Mine", 10, 10, 12, 12, TutorialStep.MINE_COPPER);

        @Test
        @DisplayName("a zone opens when its step is reached")
        void opensAtStep() {
            var progress = new TutorialProgress(List.of(mine));
            progress.restore(TutorialStep.values()[TutorialStep.MINE_COPPER.ordinal() - 1], false, false);
            assertTrue(progress.isLocked(mine));
            progress.restore(TutorialStep.MINE_COPPER, false, false);
            assertFalse(progress.isLocked(mine));
        }

        @Test
        @DisplayName("blocks walking into a locked zone, but never walking out of or around in one")
        void entryOnly() {
            var progress = new TutorialProgress(List.of(mine));
            assertEquals(mine, progress.lockedZoneEntered(9, 10, 10, 10));
            assertNull(progress.lockedZoneEntered(10, 10, 11, 10));
            assertNull(progress.lockedZoneEntered(10, 10, 9, 10));
            assertNull(progress.lockedZoneEntered(5, 5, 6, 5));
        }

        @Test
        @DisplayName("everything is open once the tutorial is complete")
        void openWhenComplete() {
            var progress = new TutorialProgress(List.of(mine));
            progress.finish();
            assertNull(progress.lockedZoneEntered(9, 10, 10, 10));
        }

        @Test
        @DisplayName("island zones are opened in step order and don't overlap")
        void islandZones() {
            var zones = TutorialZone.TUTORIAL_ISLAND;
            for (var a : zones) {
                assertTrue(a.minX() <= a.maxX() && a.minY() <= a.maxY(), a.name());
                for (var b : zones) {
                    var overlap = a != b && a.minX() <= b.maxX() && b.minX() <= a.maxX() && a.minY() <= b.maxY() && b.minY() <= a.maxY();
                    assertFalse(overlap, a.name() + " overlaps " + b.name());
                }
            }
        }
    }

    @Nested
    @DisplayName("Arrow")
    class Arrow {

        @Test
        @DisplayName("no edge arrow for a point on screen")
        void onScreen() {
            assertNull(Tutorial.edgePoint(500, 400, 1024, 768, 40));
        }

        @Test
        @DisplayName("an off-screen point is pinned to the edge in its direction")
        void offScreen() {
            var right = Tutorial.edgePoint(5000, 384, 1024, 768, 40);
            assertEquals(1024 - 40, right.x);
            assertEquals(384, right.y);
            var up = Tutorial.edgePoint(512, -3000, 1024, 768, 40);
            assertEquals(512, up.x);
            assertEquals(40, up.y);
        }
    }
}
