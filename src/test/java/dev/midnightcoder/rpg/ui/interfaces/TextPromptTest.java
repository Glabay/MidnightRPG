package dev.midnightcoder.rpg.ui.interfaces;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the prompt that asks for a line of text.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Text prompt")
class TextPromptTest {
    private final FakeKeyboard keyboard = new FakeKeyboard();
    private final TextPrompt prompt = new TextPrompt(keyboard);
    private final List<String> entered = new ArrayList<>();

    @Test
    @DisplayName("typing stops at the limit, and Enter gives the line and closes")
    void enter() {
        prompt.open("Add a friend by name", 5, entered::add);
        type(" Zezima", KeyEvent.VK_BACK_SPACE);
        assertEquals(" Zez", prompt.typed());
        type("", KeyEvent.VK_ENTER);
        assertEquals(List.of("Zez"), entered);
        assertFalse(prompt.isVisible());
    }

    @Test
    @DisplayName("Escape, or Enter on a blank line, closes without giving anything; nothing is typed while closed")
    void cancel() {
        type("hi", KeyEvent.VK_ENTER);
        assertTrue(entered.isEmpty());
        prompt.open("Message Bob", 80, entered::add);
        assertEquals("", prompt.typed());
        type("hey", KeyEvent.VK_ESCAPE);
        assertFalse(prompt.isVisible());
        prompt.open("Message Bob", 80, entered::add);
        type("   ", KeyEvent.VK_ENTER);
        assertTrue(entered.isEmpty());
    }

    private void type(String text, int key) {
        keyboard.press(text, key);
        prompt.update();
        keyboard.clear();
    }
}
