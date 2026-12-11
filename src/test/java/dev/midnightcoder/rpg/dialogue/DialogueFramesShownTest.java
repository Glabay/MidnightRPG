package dev.midnightcoder.rpg.dialogue;

import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.dialogue.choice.DialogueChoice;
import dev.midnightcoder.rpg.dialogue.frame.impl.ChoiceFrame;
import dev.midnightcoder.rpg.dialogue.frame.impl.NpcFrame;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests what the screen is sent for each dialogue frame.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Dialogue frames shown")
class DialogueFramesShownTest {

    @Test
    @DisplayName("the player's name is filled in before the frame is sent")
    void fillsInPlayerName() {
        var frame = new NpcFrame("a", "Pokey", "Welcome, %PLAYER_NAME%!", "b");
        assertEquals(new ClientEvent.DialogueShown("Pokey", "Welcome, Glabay!", List.of()),
            DialogueManager.shown(frame, "Glabay"));
    }

    @Test
    @DisplayName("a choice is sent with its options")
    void choiceOptions() {
        var frame = new ChoiceFrame("c", "%PLAYER_NAME%", "Leave?",
            List.of(new DialogueChoice("Yes", "y"), new DialogueChoice("No, %PLAYER_NAME% stays", "n")));
        assertEquals(new ClientEvent.DialogueShown("Ana", "Leave?", List.of("Yes", "No, Ana stays")),
            DialogueManager.shown(frame, "Ana"));
    }
}
