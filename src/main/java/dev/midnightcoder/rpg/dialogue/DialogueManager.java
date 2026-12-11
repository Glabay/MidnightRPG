package dev.midnightcoder.rpg.dialogue;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.dialogue.action.DialogueActions;
import dev.midnightcoder.rpg.dialogue.choice.DialogueChoice;
import dev.midnightcoder.rpg.dialogue.frame.DialogueFrame;
import dev.midnightcoder.rpg.dialogue.frame.impl.*;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.HashMap;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-17
 */
public class DialogueManager {
    private static DialogueManager instance;

    private final DialogueRepository repository;
    private GameScreen gameScreen;

    private DialogueSession session;
    private NPC partner;

    public DialogueManager(CacheReader cacheReader) {
        this.repository = new DialogueRepository();
        loadDialogues(cacheReader);
        instance = this;
    }

    public static DialogueManager getInstance() {
        return instance;
    }

    /**
     * Set the GameScreen reference after construction to break the circular dependency.
     * Called by MidnightRPG after GameScreen is created.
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

    public void start(String dialogueId) {
        start(dialogueId, null);
    }

    /**
     * @param npc who the player is talking to, passed to any action the dialogue runs; may be {@code null}
     */
    public void start(String dialogueId, NPC npc) {
        if (!repository.contains(dialogueId)) {
            throw new IllegalArgumentException("Dialogue with ID '" + dialogueId + "' does not exist");
        }
        session = new DialogueSession(repository.get(dialogueId));
        partner = npc;
        gameScreen.getPlayer().setDialogueSession(session);
        showCurrentFrame();
    }

    public void advance() {
        if (!isActive())
            return;
        session.advance();
        showCurrentFrame();
    }

    public void choose(int choiceIndex) {
        if (!isActive())
            return;
        session.choose(choiceIndex);
        showCurrentFrame();
    }

    /**
     * Shows the frame the session is on, or closes the dialogue when it has ended or reached an action.
     */
    private void showCurrentFrame() {
        var frame = session.getCurrentFrame();
        if (frame instanceof ActionFrame action) {
            var npc = partner;
            close();
            DialogueActions.run(action.getAction(), gameScreen, npc);
            return;
        }
        if (frame == null || frame instanceof EndFrame) {
            close();
            return;
        }
        var dialogueInter = gameScreen.getDialogueInterface();
        dialogueInter.sendDialogue(session, frame.getText());
        if (!dialogueInter.isVisible())
            dialogueInter.display();
    }

    private void close() {
        var dialogueInter = gameScreen.getDialogueInterface();
        if (dialogueInter.isVisible())
            dialogueInter.display();
        gameScreen.getPlayer().setDialogueSession(null);
        end();
    }

    public void end() {
        session = null;
        partner = null;
    }

    public boolean isActive() {
        return session != null && session.isActive();
    }

    public DialogueSession getSession() {
        return session;
    }

    public DialogueFrame getCurrentFrame() {
        if (!isActive())
            return null;
        return session.getCurrentFrame();
    }
}
