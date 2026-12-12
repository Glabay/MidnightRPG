package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.rpg.ui.chat.ChatLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the chat box: typing only while it is open, sending, its tabs and the unread marker.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("ChatHUD")
class ChatHUDTest {
    private final FakeKeyboard keyboard = new FakeKeyboard();
    private final AWTMouseInputHandler mouse = new AWTMouseInputHandler();
    private final List<String> said = new ArrayList<>();
    private boolean amountPromptOpen;
    private ChatHUD chat;

    @BeforeEach
    void setUp() {
        chat = new ChatHUD(keyboard, mouse, "Zezima", () -> amountPromptOpen, said::add);
    }

    @Test
    @DisplayName("while open, what is typed fills the line and Enter sends it")
    void typeAndSend() {
        type("hello", KeyEvent.VK_ENTER);
        assertEquals(List.of("hello"), said);
        assertEquals("", chat.typed());
        type("oops", KeyEvent.VK_ESCAPE);
        assertEquals("", chat.typed());
        assertEquals(List.of("hello"), said);
    }

    @Test
    @DisplayName("nothing is typed into a closed box, or while the amount prompt has the keyboard")
    void typingOnlyWhenOpen() {
        amountPromptOpen = true;
        type("12", KeyEvent.VK_ENTER);
        amountPromptOpen = false;
        chat.display();
        type("hi", KeyEvent.VK_ENTER);
        assertEquals("", chat.typed());
        assertTrue(said.isEmpty());
    }

    @Test
    @DisplayName("lines that come while closed mark the box unread until it is opened")
    void unread() {
        chat.addMessage("You get some logs.");
        assertFalse(chat.hasUnread(), "the box is open");
        chat.display();
        chat.addPublic("Bob", "hi");
        assertTrue(chat.hasUnread());
        chat.display();
        assertFalse(chat.hasUnread());
    }

    @Test
    @DisplayName("clicking a tab shows only its channel")
    void tabs() {
        chat.addMessage("You get some logs.");
        chat.addPublic("Bob", "hi");
        assertEquals(2, chat.shownLines().size());
        // The Public tab is the second, 74 pixels along.
        click(chat.position.getX() + 4 + 74 + 10, chat.position.getY() + 10);
        assertEquals(ChatLog.Channel.PUBLIC, chat.shownChannel());
        assertEquals(List.of(new ChatLog.Line(ChatLog.Channel.PUBLIC, "Bob: hi")), chat.shownLines());
    }

    @Test
    @DisplayName("private messages both ways go in the Private tab, named by who they're from or to")
    void privateMessages() {
        chat.addPrivateFrom("Bob", "hey");
        chat.addPrivateTo("Bob", "hey back");
        chat.addMessage("You get some logs.");
        click(chat.position.getX() + 4 + 2 * 74 + 10, chat.position.getY() + 10);
        assertEquals(List.of(new ChatLog.Line(ChatLog.Channel.PRIVATE, "From Bob: hey"),
            new ChatLog.Line(ChatLog.Channel.PRIVATE, "To Bob: hey back")), chat.shownLines());
    }

    private void type(String text, int key) {
        keyboard.typed = text;
        keyboard.pressed.add(key);
        chat.update();
        keyboard.typed = "";
        keyboard.pressed.clear();
    }

    private void click(int x, int y) {
        var source = new Canvas();
        mouse.mouseMoved(new MouseEvent(source, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
        // A button ignores a press already held as the pointer comes over it.
        chat.update();
        mouse.mousePressed(new MouseEvent(source, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
        chat.update();
        mouse.mouseReleased(new MouseEvent(source, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
        chat.update();
    }

    /** A keyboard that reports one update's typing and presses. */
    private static final class FakeKeyboard implements KeyboardInputManager {
        String typed = "";
        final Set<Integer> pressed = new HashSet<>();

        @Override
        public boolean isKeyPressed(int keyCode) {
            return pressed.contains(keyCode);
        }

        @Override
        public boolean isKeyReleased(int keyCode) {
            return false;
        }

        @Override
        public boolean isKeyHeld(int keyCode) {
            return pressed.contains(keyCode);
        }

        @Override
        public boolean noKeysHeld() {
            return pressed.isEmpty();
        }

        @Override
        public String typedText() {
            return typed;
        }

        @Override
        public void update() {
        }
    }
}
