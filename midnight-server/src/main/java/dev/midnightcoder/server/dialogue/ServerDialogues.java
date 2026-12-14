package dev.midnightcoder.server.dialogue;

import dev.midnightcoder.cache.model.DialogueDefinition;
import dev.midnightcoder.cache.model.DialogueFrameDefinition;
import dev.midnightcoder.shared.net.ServerPacket;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Every conversation in the cache, checked when the server starts so that a mistake in one shows then rather than
 * when a player reaches it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ServerDialogues {
    public static final String OPEN_BANK = "open_bank";
    public static final String TUTORIAL_BRIEFED = "tutorial_briefed";
    public static final String LEAVE_TUTORIAL = "leave_tutorial";
    public static final String OPEN_SHOP = "open_shop";
    static final Set<String> ACTIONS = Set.of(OPEN_BANK, TUTORIAL_BRIEFED, LEAVE_TUTORIAL, OPEN_SHOP);
    private static final Set<String> FRAME_TYPES = Set.of("npc", "player", "end", "choice", "action", "message", "item");

    /** A conversation: the frame it starts on, and each of its frames by id. */
    public record Dialogue(
        String id,
        String start,
        Map<String, DialogueFrameDefinition> frames
    ) {}

    private final Map<String, Dialogue> dialogues = new HashMap<>();

    /** @throws IllegalStateException for a frame the game couldn't show or run */
    public ServerDialogues(List<DialogueDefinition> definitions) {
        for (var definition : definitions) {
            var frames = new HashMap<String, DialogueFrameDefinition>();
            for (var frame : definition.getFrames()) {
                check(definition.getDialogueId(), frame);
                frames.put(frame.getId(), frame);
            }
            dialogues.put(definition.getDialogueId(), new Dialogue(definition.getDialogueId(), definition.getStartFrameId(), Map.copyOf(frames)));
        }
    }

    public Optional<Dialogue> get(String dialogueId) {
        return Optional.ofNullable(dialogues.get(dialogueId));
    }

    public boolean contains(String dialogueId) {
        return dialogues.containsKey(dialogueId);
    }

    private static void check(String dialogueId, DialogueFrameDefinition frame) {
        var type = type(frame);
        if (! FRAME_TYPES.contains(type)) {
            throw problem(dialogueId, frame, "has unknown type '%s'".formatted(frame.getType()));
        }
        if (type.equals("action") && ! ACTIONS.contains(action(frame))) {
            throw problem(dialogueId, frame, "names unknown action '%s'; known actions: %s".formatted(frame.getText(), ACTIONS));
        }
        if (! fits(frame.getSpeaker(), ServerPacket.DialogueShown.MAX_SPEAKER_BYTES) ||
            ! fits(frame.getText(), ServerPacket.DialogueShown.MAX_TEXT_BYTES)) {
            throw problem(dialogueId, frame, "has a speaker or text too long to send");
        }
        if (frame.getChoices()
                .size() > ServerPacket.DialogueShown.MAX_CHOICES || frame.getChoices()
                .stream()
                .anyMatch(choice -> ! fits(choice.getText(), ServerPacket.DialogueShown.MAX_CHOICE_BYTES))) {
            throw problem(dialogueId, frame, "has too many choices, or one too long to send");
        }
    }

    /** Leaves room for a player's name to stand in for {@code %PLAYER_NAME%}. */
    private static boolean fits(String text, int maxBytes) {
        return text == null || text.getBytes(StandardCharsets.UTF_8).length + 32 <= maxBytes;
    }

    private static IllegalStateException problem(String dialogueId, DialogueFrameDefinition frame, String what) {
        return new IllegalStateException("Dialogue '%s' frame '%s' %s".formatted(dialogueId, frame.getId(), what));
    }

    static String type(DialogueFrameDefinition frame) {
        return frame.getType() == null
            ? ""
            : frame.getType()
                .strip()
                .toLowerCase(Locale.ROOT);
    }

    static String action(DialogueFrameDefinition frame) {
        return frame.getText() == null
            ? ""
            : frame.getText()
                .strip();
    }
}
