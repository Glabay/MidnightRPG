package dev.midnightcoder.rpg.ui.container;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.awt.event.MouseEvent;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for when a {@link TextButtons} button counts as clicked.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("TextButtons Tests")
class TextButtonsTest {
    private final Component source = new Canvas();
    private AWTMouseInputHandler mouse;
    private TextButtons buttons;
    private int clicks;

    @BeforeEach
    void setUp() {
        mouse = new AWTMouseInputHandler();
        buttons = new TextButtons(mouse);
        clicks = 0;
        buttons.add(new Rectangle(10, 10, 100, 30), "Logout", () -> clicks++);
    }

    private MouseEvent event(int id, int x, int y) {
        return new MouseEvent(source, id, 0, 0, x, y, 1, false, MouseEvent.BUTTON1);
    }

    private void press(int x, int y) {
        mouse.mouseMoved(event(MouseEvent.MOUSE_MOVED, x, y));
        mouse.mousePressed(event(MouseEvent.MOUSE_PRESSED, x, y));
        buttons.update();
    }

    private void release(int x, int y) {
        mouse.mouseMoved(event(MouseEvent.MOUSE_MOVED, x, y));
        mouse.mouseReleased(event(MouseEvent.MOUSE_RELEASED, x, y));
        buttons.update();
    }

    @Test
    @DisplayName("press and release over the button clicks it once")
    void click() {
        press(20, 20);
        buttons.update();
        assertEquals(0, clicks);
        release(20, 20);
        buttons.update();
        assertEquals(1, clicks);
    }

    @Test
    @DisplayName("dragging off the button before releasing cancels the click")
    void dragOff() {
        press(20, 20);
        release(300, 300);
        assertEquals(0, clicks);
    }

    @Test
    @DisplayName("a press that starts elsewhere doesn't click the button it ends on")
    void pressElsewhere() {
        press(300, 300);
        release(20, 20);
        assertEquals(0, clicks);
    }
}
