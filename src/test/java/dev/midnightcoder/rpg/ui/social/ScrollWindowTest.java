package dev.midnightcoder.rpg.ui.social;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for scrolling a list and its scroll bar.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Scroll window")
class ScrollWindowTest {

    @Test
    @DisplayName("scrolling stays within the list, and a shorter list pulls the window back")
    void staysInside() {
        var scroll = new ScrollWindow(10);
        scroll.setRows(25);
        scroll.scrollBy(-3);
        assertEquals(0, scroll.first());
        scroll.scrollBy(100);
        assertEquals(15, scroll.first());
        scroll.setRows(12);
        assertEquals(2, scroll.first());
        scroll.setRows(4);
        assertEquals(0, scroll.first());
    }

    @Test
    @DisplayName("the thumb fills the track when all rows show, and moves with the window")
    void thumb() {
        var scroll = new ScrollWindow(10);
        scroll.setRows(5);
        assertEquals(new ScrollWindow.Thumb(0, 200), scroll.thumb(200));
        scroll.setRows(40);
        assertEquals(new ScrollWindow.Thumb(0, 50), scroll.thumb(200));
        scroll.scrollBy(30);
        assertEquals(new ScrollWindow.Thumb(150, 50), scroll.thumb(200));
    }

    @Test
    @DisplayName("dragging the thumb moves the window to match, as far as the track goes")
    void drag() {
        var scroll = new ScrollWindow(10);
        scroll.setRows(40);
        scroll.dragThumbTo(75, 200);
        assertEquals(15, scroll.first());
        scroll.dragThumbTo(999, 200);
        assertEquals(30, scroll.first());
        scroll.dragThumbTo(-5, 200);
        assertEquals(0, scroll.first());
    }
}
