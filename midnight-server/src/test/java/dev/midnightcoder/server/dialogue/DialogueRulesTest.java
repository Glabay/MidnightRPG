package dev.midnightcoder.server.dialogue;

import dev.midnightcoder.cache.model.DialogueDefinition;
import dev.midnightcoder.cache.model.DialogueFrameDefinition;
import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.npc.NpcId;
import dev.midnightcoder.shared.tutorial.TutorialProgress;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for the server's conversations: which one an NPC starts, moving through it, and the actions it ends in.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Dialogue rules")
class DialogueRulesTest {
    private static final int TOWNSFOLK = 17;

    private final FakePlayers players = new FakePlayers();
    private final DialogueRules<String> rules = new DialogueRules<>(new ServerDialogues(List.of(
        dialogue("pokey_greeting", npc("start", "Hello, %PLAYER_NAME%!", null)),
        dialogue("tutorial_survival", npc("start", "Chop a tree.", "done"), action("done", ServerDialogues.TUTORIAL_BRIEFED)),
        dialogue("banker_greeting", npc("start", "Good day.", "ask"),
            choice("ask", "What would you like?", "Bank", "bank", "Nothing", "bye"),
            action("bank", ServerDialogues.OPEN_BANK), npc("bye", "Farewell.", null)))),
        Map.of(NpcId.POKEY, "Pokey", NpcId.SURVIVAL_GUIDE, "Survival Guide", NpcId.MINING_GUIDE, "Mining Guide"), players);
    private final List<ServerPacket> sent = new ArrayList<>();

    @Test
    @DisplayName("lines show in turn with the player's name, and a click on an old line does nothing")
    void readsOn() {
        players.progress.finish();
        rules.talkTo("alice", serverNpc(NpcId.BANKER, ""));
        rules.proceed("alice", new ClientPacket.DialogueContinue(1));
        rules.proceed("alice", new ClientPacket.DialogueContinue(1));
        rules.choose("alice", new ClientPacket.DialogueChoose(2, 1));
        rules.proceed("alice", new ClientPacket.DialogueContinue(3));
        assertEquals(List.of(new ServerPacket.DialogueShown(1, "Banker", "Good day.", List.of()),
            new ServerPacket.DialogueShown(2, "Banker", "What would you like?", List.of("Bank", "Nothing")),
            new ServerPacket.DialogueShown(3, "Banker", "Farewell.", List.of()),
            new ServerPacket.DialogueClosed()), sync());

        rules.talkTo("alice", serverNpc(NpcId.POKEY, ""));
        assertEquals(List.of(new ServerPacket.DialogueShown(4, "Banker", "Hello, alice!", List.of())), sync());
    }

    @Test
    @DisplayName("a conversation's action runs as it ends, such as opening the bank")
    void action() {
        var banker = serverNpc(NpcId.BANKER, "");
        rules.talkTo("alice", banker);
        rules.proceed("alice", new ClientPacket.DialogueContinue(1));
        rules.choose("alice", new ClientPacket.DialogueChoose(2, 0));
        assertEquals(List.of(banker), players.banksOpened);
        assertEquals(new ServerPacket.DialogueClosed(), sync().getLast());
    }

    @Test
    @DisplayName("a guide briefs a player who needs it, and otherwise reminds them of their task")
    void guide() {
        var guide = serverNpc(NpcId.SURVIVAL_GUIDE, "");
        players.progress.restore(TutorialStep.CHOP_LOGS, false, false);
        rules.talkTo("alice", guide);
        rules.proceed("alice", new ClientPacket.DialogueContinue(1));
        assertEquals(List.of(NpcId.SURVIVAL_GUIDE), players.briefed);
        sync();

        players.progress.restore(TutorialStep.MINE_COPPER, false, false);
        rules.talkTo("alice", guide);
        assertEquals(List.of(new ServerPacket.InfoShown("Banker", "Your task: Talk to the Mining Guide.")), sync());
        players.progress.finish();
        rules.talkTo("alice", guide);
        assertEquals(List.of(new ServerPacket.InfoShown("Banker", DialogueRules.FINISHED)), sync());
    }

    @Test
    @DisplayName("townsfolk without a conversation say they're busy")
    void busy() {
        rules.talkTo("alice", serverNpc(TOWNSFOLK, ""));
        assertEquals(List.of(new ServerPacket.GameMessage(DialogueRules.NO_TIME)), sync());
    }

    @Test
    @DisplayName("a conversation naming an action no one knows is refused when the server starts")
    void unknownAction() {
        var broken = List.of(dialogue("broken", action("start", "fly_away")));
        assertThrows(IllegalStateException.class, () -> new ServerDialogues(broken));
    }

    private List<ServerPacket> sync() {
        sent.clear();
        rules.sync((_, packet) -> sent.add(packet));
        return List.copyOf(sent);
    }

    private static ServerNpc serverNpc(int npcId, String dialogue) {
        var definition = new NPCDefinition(npcId);
        definition.setName("Banker");
        definition.setHealth(10);
        return new ServerNpc(1, definition, null, new TilePoint(0, 0), false, dialogue);
    }

    private static DialogueDefinition dialogue(String id, DialogueFrameDefinition... frames) {
        var dialogue = new DialogueDefinition(0);
        dialogue.setDialogueId(id);
        dialogue.setStartFrameId("start");
        dialogue.setFrames(List.of(frames));
        return dialogue;
    }

    private static DialogueFrameDefinition npc(String id, String text, String next) {
        var frame = frame(id, "npc", text);
        frame.setNext(next);
        return frame;
    }

    private static DialogueFrameDefinition action(String id, String action) {
        return frame(id, "action", action);
    }

    private static DialogueFrameDefinition choice(String id, String text, String first, String firstNext,
                                                  String second, String secondNext) {
        var frame = frame(id, "choice", text);
        frame.setChoices(List.of(option(first, firstNext), option(second, secondNext)));
        return frame;
    }

    private static DialogueFrameDefinition.DialogueChoiceDefinition option(String text, String next) {
        var option = new DialogueFrameDefinition.DialogueChoiceDefinition();
        option.setText(text);
        option.setNextId(next);
        return option;
    }

    private static DialogueFrameDefinition frame(String id, String type, String text) {
        var frame = new DialogueFrameDefinition();
        frame.setId(id);
        frame.setType(type);
        frame.setSpeaker("Banker");
        frame.setText(text);
        return frame;
    }

    private static final class FakePlayers implements DialogueRules.Players<String> {
        private final WorldRules<String> places = new WorldRules<>(new ServerWorld(List.of()));
        private final TutorialProgress progress = new TutorialProgress();
        private final List<ServerNpc> banksOpened = new ArrayList<>();
        private final List<Integer> briefed = new ArrayList<>();

        @Override
        public Optional<Presence> presence(String key) {
            return places.presence(key).or(() -> Optional.of(places.enter(key, key)));
        }

        @Override
        public Optional<TutorialProgress> tutorial(String key) {
            return Optional.of(progress);
        }

        @Override
        public void openBank(String key, ServerNpc banker) {
            banksOpened.add(banker);
        }

        @Override
        public void openShop(String key, ServerNpc shopkeeper) {
        }

        @Override
        public void briefed(String key, int npcId) {
            briefed.add(npcId);
        }

        @Override
        public void leaveIsland(String key) {
        }
    }
}
