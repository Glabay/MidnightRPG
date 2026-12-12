package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.shared.net.ServerPacket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Canvas;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the friends tab: its order, what a click on a row does, and scrolling.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Friends HUD")
class FriendsHUDTest {
    private final AWTMouseInputHandler mouse = new AWTMouseInputHandler();
    private final List<String> asked = new ArrayList<>();
    private FriendsHUD friends;

    @BeforeEach
    void setUp() {
        friends = new FriendsHUD(null, mouse, new FriendsHUD.Actions() {
            @Override
            public void message(String friend) {
                asked.add("message " + friend);
            }

            @Override
            public void add() {
                asked.add("add");
            }

            @Override
            public void remove(String friend) {
                asked.add("remove " + friend);
            }
        });
        friends.display();
        friends.show(List.of(new ServerPacket.FriendStatus("zed", false), new ServerPacket.FriendStatus("Bob", true)));
    }

    @Test
    @DisplayName("clicking a name asks to message them, and its cross asks to remove them")
    void rows() {
        assertEquals(List.of("Bob", "zed"), friends.shownFriends().stream().map(ServerPacket.FriendStatus::username).toList());
        click(rowX() + 30, rowY(0));
        // The cross sits in the last 16 pixels of the 182-pixel-wide list.
        click(rowX() + 172, rowY(1));
        assertEquals(List.of("message Bob", "remove zed"), asked);
    }

    @Test
    @DisplayName("the mouse wheel over the list scrolls it")
    void wheel() {
        friends.show(IntStream.range(0, 30).mapToObj(i -> new ServerPacket.FriendStatus("Friend %02d".formatted(i), false)).toList());
        mouse.mouseMoved(new MouseEvent(new Canvas(), MouseEvent.MOUSE_MOVED, 0, 0, rowX() + 30, rowY(2), 0, false));
        mouse.mouseWheelMoved(new java.awt.event.MouseWheelEvent(new Canvas(), MouseEvent.MOUSE_WHEEL, 0, 0,
            rowX() + 30, rowY(2), 0, false, java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 3));
        friends.update();
        assertEquals("Friend 03", friends.shownFriends().getFirst().username());
    }

    private int rowX() {
        return friends.position.getX() + 12;
    }

    private int rowY(int row) {
        return friends.position.getY() + 40 + row * 20 + 10;
    }

    private void click(int x, int y) {
        var source = new Canvas();
        mouse.mouseMoved(new MouseEvent(source, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
        mouse.mousePressed(new MouseEvent(source, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
        friends.update();
        mouse.mouseReleased(new MouseEvent(source, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
        friends.update();
    }
}
