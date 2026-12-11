package dev.midnightcoder.rpg.dialogue;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.dialogue.action.DialogueActions;
import dev.midnightcoder.rpg.dialogue.choice.DialogueChoice;
import dev.midnightcoder.rpg.dialogue.frame.DialogueFrame;
import dev.midnightcoder.rpg.dialogue.frame.impl.*;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.HashMap;
import java.util.List;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-17
 */
public class DialogueManager {
    private final DialogueRepository repository;
    private GameScreen gameScreen;

    public DialogueManager(CacheReader cacheReader) {
        this.repository = new DialogueRepository();
        loadDialogues(cacheReader);
    }

    /**
     * Set the GameScreen reference after construction to break the circular dependency; dialogue actions still
     * need it. Called by MidnightRPG after GameScreen is created.
     */
    public void setGameScreen(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
    }

    private void loadDialogues(CacheReader cacheReader) {

        for (var def : cacheReader.getCacheManager().getDialogues()) {
            var frames = new HashMap<String, DialogueFrame>();
            for (var frameDef : def.getFrames()) {
                DialogueFrame frame = switch (frameDef.getType().toLowerCase()) {
                    case "npc" -> new NpcFrame(frameDef.getId(), frameDef.getSpeaker(), frameDef.getText(), frameDef.getNext());
                    case "player" -> new PlayerFrame(frameDef.getId(), frameDef.getSpeaker(), frameDef.getText(), frameDef.getNext());
                    case "end" -> new EndFrame(frameDef.getId(), frameDef.getSpeaker());
                    case "choice" -> {
                        var choices = frameDef.getChoices().stream()
                                .map(c -> new DialogueChoice(c.getText(), c.getNextId()))
                                .toList();
                        yield new ChoiceFrame(frameDef.getId(), frameDef.getSpeaker(), frameDef.getText(), choices);
                    }
                    case "action" -> actionFrame(def.getDialogueId(), frameDef.getId(), frameDef.getSpeaker(), frameDef.getText());
                    case "message" -> new MessageFrame(frameDef.getId(), frameDef.getSpeaker(), frameDef.getText());
                    case "item" -> new ItemFrame(frameDef.getId(), frameDef.getSpeaker(), Item.of(frameDef.getItemId()), frameDef.getText());
                    default -> throw new IllegalStateException("Unexpected dialogue frame type: " + frameDef.getType());
                };
                frames.put(frameDef.getId(), frame);
            }
            var dialogue = new Dialogue(def.getStartFrameId(), frames);
            repository.register(def.getDialogueId(), dialogue);
        }
    }

    /**
     * A typo in an action name would otherwise only surface when a player picks that option.
     */
    private static ActionFrame actionFrame(String dialogueId, String frameId, String speaker, String action) {
        if (!DialogueActions.exists(action)) {
            throw new IllegalStateException("Dialogue '%s' frame '%s' names unknown action '%s'; known actions: %s"
                .formatted(dialogueId, frameId, action, DialogueActions.names()));
        }
        return new ActionFrame(frameId, speaker, action.strip());
    }

    /**
     * @param npc who the player is talking to, passed to any action the dialogue runs; may be {@code null}
     */
    public void start(Player player, String dialogueId, NPC npc) {
        if (!repository.contains(dialogueId)) {
            throw new IllegalArgumentException("Dialogue with ID '" + dialogueId + "' does not exist");
        }
        player.getInterfaces().startDialogue(new DialogueSession(repository.get(dialogueId), npc));
        showCurrentFrame(player);
    }

    /**
     * The player clicked to continue. A message or item frame has nothing after it, so it ends the dialogue; a
     * choice waits for {@link #choose}.
     */
    public void advance(Player player) {
        var session = player.getInterfaces().getDialogue();
        if (session.isEmpty()) {
            return;
        }
        switch (session.get().getCurrentFrame()) {
            case NpcFrame _, PlayerFrame _ -> {
                session.get().advance();
                showCurrentFrame(player);
            }
            case MessageFrame _, ItemFrame _ -> player.getInterfaces().endDialogue();
            case null, default -> {
            }
        }
    }

    /** The player picked an option; ignored unless they are on a choice that has it. */
    public void choose(Player player, int choiceIndex) {
        player.getInterfaces().getDialogue()
            .filter(session -> session.getCurrentFrame() instanceof ChoiceFrame choice
                && choiceIndex >= 0 && choiceIndex < choice.getChoices().size())
            .ifPresent(session -> {
                session.choose(choiceIndex);
                showCurrentFrame(player);
            });
    }

    /**
     * Shows the frame the player's session is on, or ends the dialogue when it has ended or reached an action.
     */
    private void showCurrentFrame(Player player) {
        var interfaces = player.getInterfaces();
        var session = interfaces.getDialogue().orElseThrow();
        var frame = session.getCurrentFrame();
        if (frame instanceof ActionFrame action) {
            interfaces.endDialogue();
            DialogueActions.run(action.getAction(), gameScreen, player, session.getPartner());
            return;
        }
        if (frame == null || frame instanceof EndFrame) {
            interfaces.endDialogue();
            return;
        }
        interfaces.send(shown(frame, player.getProfile().getUsername()));
    }

    static ClientEvent.DialogueShown shown(DialogueFrame frame, String playerName) {
        var choices = frame instanceof ChoiceFrame choice
            ? choice.getChoices().stream().map(option -> named(option.text(), playerName)).toList()
            : List.<String>of();
        return new ClientEvent.DialogueShown(named(frame.getSpeaker(), playerName), named(frame.getText(), playerName), choices);
    }

    private static String named(String text, String playerName) {
        return text == null ? "" : text.replace("%PLAYER_NAME%", playerName);
    }
}
