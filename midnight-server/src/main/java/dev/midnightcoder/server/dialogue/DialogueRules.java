package dev.midnightcoder.server.dialogue;

import dev.midnightcoder.cache.model.DialogueFrameDefinition;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.npc.NpcId;
import dev.midnightcoder.shared.tutorial.TutorialProgress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.BiConsumer;

/**
 * The conversations players have with NPCs: which one talking to an NPC starts, each line shown in turn, and the
 * actions a conversation ends in, such as opening the bank or leaving the tutorial. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class DialogueRules<K> {
    private static final Logger log = LoggerFactory.getLogger(DialogueRules.class);
    static final String NO_TIME = "They don't have time to chat.";
    static final String FINISHED = "You've finished the tutorial. Good luck out there!";
    static final String POKEY_GREETING = "pokey_greeting";
    static final String BANKER_GREETING = "banker_greeting";
    private static final String PLAYER_NAME = "%PLAYER_NAME%";

    /** What conversations need of a player, and the actions they can end in. */
    public interface Players<K> {
        Optional<Presence> presence(K key);

        Optional<TutorialProgress> tutorial(K key);

        void openBank(K key, ServerNpc banker);

        void openShop(K key, ServerNpc shopkeeper);

        /** The player heard the NPC's tutorial briefing. */
        void briefed(K key, int npcId);

        /** The player chose to sail from the tutorial island to the mainland. */
        void leaveIsland(K key);
    }

    /** A conversation under way: what is said, with whom, and the line the player is on. */
    private record Conversation(
        ServerDialogues.Dialogue dialogue,
        ServerNpc npc,
        DialogueFrameDefinition frame
    ) {}

    private final ServerDialogues dialogues;
    private final Map<Integer, String> npcNames;
    private final Players<K> players;
    private final Map<K, Talker> talkers = new LinkedHashMap<>();

    /** @param npcNames each NPC's name, by NPC id */
    public DialogueRules(ServerDialogues dialogues, Map<Integer, String> npcNames, Players<K> players) {
        this.dialogues = dialogues;
        this.npcNames = Map.copyOf(npcNames);
        this.players = players;
    }

    /** Starts what the NPC has to say: a tutorial briefing when they owe the player one, else their usual. */
    public void talkTo(K key, ServerNpc npc) {
        var progress = players.tutorial(key);
        var briefing = progress.filter(TutorialProgress::needsBriefing)
            .map(TutorialProgress::getStep)
            .filter(step -> step.getGuideNpcId() == npc.npcId());
        if (briefing.isPresent()) {
            start(
                key, briefing.get()
                    .getBriefingDialogueId(), npc
            );
            return;
        }
        switch (npc.npcId()) {
            case NpcId.POKEY -> start(key, POKEY_GREETING, npc);
            case NpcId.BANKER -> start(key, BANKER_GREETING, npc);
            case NpcId.SURVIVAL_GUIDE, NpcId.MINING_GUIDE, NpcId.COMBAT_GUIDE -> remind(key, npc, progress);
            default -> {
                if (npc.dialogue()
                    .isBlank()) {
                    talker(key).outbox.add(new ServerPacket.GameMessage(NO_TIME));
                }
                else {
                    start(
                        key, npc.dialogue()
                            .strip(), npc
                    );
                }
            }
        }
    }

    private void start(K key, String dialogueId, ServerNpc npc) {
        var dialogue = dialogues.get(dialogueId);
        if (dialogue.isEmpty()) {
            log.warn("NPC {} has dialogue '{}', which the cache doesn't have", npc.npcId(), dialogueId);
            talker(key).outbox.add(new ServerPacket.GameMessage(NO_TIME));
            return;
        }
        show(
            key, dialogue.get(), npc, dialogue.get()
                .start()
        );
    }

    /** What a guide says when the tutorial has nothing new for them: the player's current task. */
    private void remind(K key, ServerNpc guide, Optional<TutorialProgress> progress) {
        var text = progress.filter(found -> ! found.isComplete())
            .map(found -> "Your task: " + objective(found))
            .orElse(FINISHED);
        talker(key).outbox.add(new ServerPacket.InfoShown(
            guide.definition()
                .getName(), text
        ));
    }

    private String objective(TutorialProgress progress) {
        var step = progress.getStep();
        if (! progress.needsBriefing()) {
            return step.getObjective();
        }
        var name = npcNames.getOrDefault(step.getGuideNpcId(), "your guide");
        return "Talk to %s.".formatted(step.getGuideNpcId() == NpcId.POKEY
                                           ? name
                                           : "the " + name);
    }

    /** The player clicked to read on; a line that asks them to choose waits for {@link #choose} instead. */
    public void proceed(K key, ClientPacket.DialogueContinue click) {
        var talker = talkers.get(key);
        if (talker == null || talker.conversation == null || click.frame() != talker.shown) {
            return;
        }
        var conversation = talker.conversation;
        switch (ServerDialogues.type(conversation.frame())) {
            case "npc", "player" -> show(
                key, conversation.dialogue(), conversation.npc(), conversation.frame()
                    .getNext()
            );
            case "message", "item" -> talker.end();
            default -> {
            }
        }
    }

    /** The player picked an option; ignored unless the line they are on offers it. */
    public void choose(K key, ClientPacket.DialogueChoose pick) {
        var talker = talkers.get(key);
        if (talker == null || talker.conversation == null || pick.frame() != talker.shown) {
            return;
        }
        var conversation = talker.conversation;
        var choices = conversation.frame()
            .getChoices();
        if (ServerDialogues.type(conversation.frame())
                .equals("choice") && pick.choice() >= 0 && pick.choice() < choices.size()) {
            show(
                key, conversation.dialogue(), conversation.npc(), choices.get(pick.choice())
                    .getNextId()
            );
        }
    }

    /** Shows the frame, or ends the conversation when it has ended or reached an action, which then runs. */
    private void show(K key, ServerDialogues.Dialogue dialogue, ServerNpc npc, String frameId) {
        var talker = talker(key);
        var frame = frameId == null
            ? null
            : dialogue.frames()
                .get(frameId);
        var type = frame == null
            ? "end"
            : ServerDialogues.type(frame);
        switch (type) {
            case "end" -> talker.end();
            case "action" -> {
                talker.end();
                run(key, ServerDialogues.action(frame), npc);
            }
            default -> {
                talker.conversation = new Conversation(dialogue, npc, frame);
                var name = players.presence(key)
                    .map(Presence::username)
                    .orElse("");
                var choices = frame.getChoices()
                    .stream()
                    .map(choice -> named(choice.getText(), name))
                    .toList();
                talker.outbox.add(
                    new ServerPacket.DialogueShown(++ talker.shown, named(frame.getSpeaker(), name), named(frame.getText(), name), choices));
            }
        }
    }

    private void run(K key, String action, ServerNpc npc) {
        switch (action) {
            case ServerDialogues.OPEN_BANK -> players.openBank(key, npc);
            case ServerDialogues.OPEN_SHOP -> players.openShop(key, npc);
            case ServerDialogues.TUTORIAL_BRIEFED -> players.briefed(key, npc.npcId());
            case ServerDialogues.LEAVE_TUTORIAL -> players.leaveIsland(key);
            default -> log.warn("Dialogue action '{}' does nothing", action);
        }
    }

    private static String named(String text, String playerName) {
        return text == null
            ? ""
            : text.replace(PLAYER_NAME, playerName);
    }

    public void leave(K key) {
        talkers.remove(key);
    }

    /** Tells each player the lines they are shown and the conversations that ended. */
    public void sync(BiConsumer<K, ServerPacket> send) {
        talkers.forEach((key, talker) -> {
            talker.outbox.forEach(packet -> send.accept(key, packet));
            talker.outbox.clear();
        });
    }

    private Talker talker(K key) {
        return talkers.computeIfAbsent(key, _ -> new Talker());
    }

    /** One player's conversation, and what they are still to be told. */
    private static final class Talker {
        private Conversation conversation;
        private int shown;
        private final List<ServerPacket> outbox = new ArrayList<>();

        private void end() {
            if (conversation != null) {
                conversation = null;
                outbox.add(new ServerPacket.DialogueClosed());
            }
        }
    }
}
