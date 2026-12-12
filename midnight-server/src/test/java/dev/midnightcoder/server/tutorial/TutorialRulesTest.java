package dev.midnightcoder.server.tutorial;

import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.npc.NpcId;
import dev.midnightcoder.shared.tutorial.TutorialEvent;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the server's tutorial: moving it on, keeping it, telling the game, and its locked areas.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Tutorial rules")
class TutorialRulesTest {
    private static final long ACCOUNT = 7;
    /** Just outside the mine, and just inside it. */
    private static final TilePoint BY_MINE = new TilePoint(11, 25);
    private static final TilePoint IN_MINE = new TilePoint(12, 25);

    private final List<StoredTutorial> kept = new ArrayList<>();
    private final List<ServerPacket> sent = new ArrayList<>();
    private final TutorialRules<String> rules = new TutorialRules<>((account, tutorial) -> {
        assertEquals(ACCOUNT, account);
        kept.add(tutorial);
    });

    @Test
    @DisplayName("a briefing and then the task move a new player on, each kept and sent as it happens")
    void movesOn() {
        rules.enter("alice", ACCOUNT, Optional.empty());
        sync();
        assertEquals(List.of(new ServerPacket.TutorialUpdate(TutorialStep.MEET_POKEY, false, false)), sent);

        rules.onEvent("alice", new TutorialEvent.Gathered(ItemId.NORMAL_LOGS));
        assertFalse(rules.brief("alice", NpcId.SURVIVAL_GUIDE), "only Pokey briefs the first step");
        assertTrue(rules.brief("alice", NpcId.POKEY));
        assertTrue(rules.brief("alice", NpcId.SURVIVAL_GUIDE));
        rules.onEvent("alice", new TutorialEvent.Gathered(ItemId.NORMAL_LOGS));

        assertEquals(List.of(new StoredTutorial(TutorialStep.CHOP_LOGS, false, false),
            new StoredTutorial(TutorialStep.CHOP_LOGS, true, false),
            new StoredTutorial(TutorialStep.LIGHT_FIRE, false, false)), kept);
        sync();
        assertEquals(List.of(new ServerPacket.TutorialUpdate(TutorialStep.LIGHT_FIRE, false, false)), sent);
        sync();
        assertEquals(List.of(), sent, "nothing is sent while nothing changes");
    }

    @Test
    @DisplayName("the island's areas stay shut until the tutorial reaches them, and anywhere else is open")
    void lockedAreas() {
        rules.enter("alice", ACCOUNT, Optional.of(new StoredTutorial(TutorialStep.SMITH_BRONZE, false, false)));
        assertTrue(rules.allowsStep("alice", RegionId.TUTORIAL_ISLAND, BY_MINE, IN_MINE));

        rules.enter("bob", ACCOUNT, Optional.empty());
        assertFalse(rules.allowsStep("bob", RegionId.TUTORIAL_ISLAND, BY_MINE, IN_MINE));
        assertTrue(rules.allowsStep("bob", RegionId.TUTORIAL_ISLAND, IN_MINE, BY_MINE), "nobody is shut in");
        assertTrue(rules.allowsStep("bob", RegionId.HIGHMOOR, BY_MINE, IN_MINE));

        rules.finish("bob");
        assertTrue(rules.allowsStep("bob", RegionId.TUTORIAL_ISLAND, BY_MINE, IN_MINE));
        assertEquals(List.of(new StoredTutorial(TutorialStep.MEET_POKEY, false, true)), kept);
    }

    @Test
    @DisplayName("a player's home is the island until they finish the tutorial, then Highmoor")
    void home() {
        rules.enter("alice", ACCOUNT, Optional.of(new StoredTutorial(TutorialStep.SMITH_BRONZE, false, false)));
        assertEquals(RegionId.TUTORIAL_ISLAND, rules.home("alice"));
        rules.finish("alice");
        assertEquals(RegionId.HIGHMOOR, rules.home("alice"));
    }

    private void sync() {
        sent.clear();
        rules.sync((_, packet) -> sent.add(packet));
    }
}
