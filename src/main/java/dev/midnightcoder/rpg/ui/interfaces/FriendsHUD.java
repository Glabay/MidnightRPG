package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.rpg.ui.container.TextButtons;
import dev.midnightcoder.rpg.ui.social.FriendsList;
import dev.midnightcoder.rpg.ui.social.ScrollWindow;
import dev.midnightcoder.shared.net.ServerPacket;

import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * The friends tab: every friend with a dot for whether they're online, online first and then A to Z, with a scroll bar
 * once there are more than fit. Clicking a name asks for a message to send them; the cross beside it takes them off
 * the list. "Add friend" asks for a name.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public class FriendsHUD extends Inventory {
    private static final int MARGIN = 12;
    private static final int LIST_TOP = 40;
    private static final int ROW_HEIGHT = 20;
    private static final int ROWS = 11;
    private static final int BAR_WIDTH = 8;
    private static final int REMOVE_WIDTH = 16;
    private static final Color ONLINE = new Color(0x2FA84F);
    private static final Color OFFLINE = new Color(0xB03A3A);
    private static final Color TRACK = new Color(0, 0, 0, 60);
    private static final Color THUMB = new Color(0x5A4A2A);
    private static final Color REMOVE = new Color(0x7A2A2A);

    /** What the friends tab asks of the game. */
    public interface Actions {
        void message(String friend);

        void add();

        void remove(String friend);
    }

    private final AWTMouseInputHandler mouse;
    private final Actions actions;
    private final FriendsList friends = new FriendsList();
    private final ScrollWindow scroll = new ScrollWindow(ROWS);
    private final TextButtons buttons;
    private final Font titleFont = new Font("Arial", Font.BOLD, 16);
    private final Font nameFont = new Font("Verdana", Font.PLAIN, 12);
    private boolean wasDown;
    private boolean dragging;
    private int dragOffset;

    public FriendsHUD(Player player, AWTMouseInputHandler mouse, Actions actions) {
        super(player);
        this.mouse = mouse;
        this.actions = actions;
        background = TextureFactory.createFromImageFile("/ui/inventory.png").image();
        buttons = new TextButtons(mouse);
        buttons.add(new Rectangle(position.getX() + MARGIN, position.getY() + LIST_TOP + ROWS * ROW_HEIGHT + 10,
            size.getWidth() - MARGIN * 2, 26), "Add friend", actions::add);
    }

    /** Shows the list the server sent. */
    public void show(List<ServerPacket.FriendStatus> sent) {
        friends.set(sent);
        scroll.setRows(friends.size());
    }

    @Override
    protected int getInventoryIndex() {
        return BottomHUD.Tabs.FRIENDS.getSlotId();
    }

    List<ServerPacket.FriendStatus> shownFriends() {
        var all = friends.friends();
        return all.subList(scroll.first(), Math.min(all.size(), scroll.first() + ROWS));
    }

    @Override
    public void update() {
        if (!visible) {
            wasDown = false;
            return;
        }
        buttons.update();
        if (list().contains(mouse.getX(), mouse.getY()) || track().contains(mouse.getX(), mouse.getY())) {
            scroll.scrollBy(mouse.consumeWheelRotation());
        }
        var down = mouse.getButton() == MouseEvent.BUTTON1;
        if (down && !wasDown) {
            press(mouse.getX(), mouse.getY());
        }
        if (!down) {
            dragging = false;
        }
        if (dragging) {
            scroll.dragThumbTo(mouse.getY() - track().y - dragOffset, track().height);
        }
        wasDown = down;
    }

    private void press(int x, int y) {
        var track = track();
        if (track.contains(x, y)) {
            var thumb = scroll.thumb(track.height);
            var onThumb = y - track.y;
            if (onThumb >= thumb.top() && onThumb < thumb.top() + thumb.height()) {
                dragging = true;
                dragOffset = onThumb - thumb.top();
            } else {
                scroll.scrollBy(onThumb < thumb.top() ? -ROWS : ROWS);
            }
            return;
        }
        var list = list();
        if (!list.contains(x, y)) {
            return;
        }
        var row = (y - list.y) / ROW_HEIGHT;
        var shown = shownFriends();
        if (row >= shown.size()) {
            return;
        }
        var name = shown.get(row).username();
        if (x >= list.x + list.width - REMOVE_WIDTH) {
            actions.remove(name);
        } else {
            actions.message(name);
        }
    }

    private Rectangle list() {
        return new Rectangle(position.getX() + MARGIN, position.getY() + LIST_TOP,
            size.getWidth() - MARGIN * 2 - BAR_WIDTH - 4, ROWS * ROW_HEIGHT);
    }

    private Rectangle track() {
        return new Rectangle(position.getX() + size.getWidth() - MARGIN - BAR_WIDTH, position.getY() + LIST_TOP,
            BAR_WIDTH, ROWS * ROW_HEIGHT);
    }

    @Override
    public void render(Renderer renderer) {
        if (!visible) {
            return;
        }
        renderer.renderImage(background, position.getX(), position.getY(), size.getWidth(), size.getHeight());
        renderer.setFont(titleFont);
        renderer.setColor(Color.BLACK);
        var title = "Friends %d/%d".formatted(friends.size(), ServerPacket.FriendList.MAX_FRIENDS);
        renderer.renderText(title, getTextCentered(renderer, title), position.getY() + 28);
        renderRows(renderer);
        renderScrollBar(renderer);
        buttons.render(renderer);
    }

    private void renderRows(Renderer renderer) {
        var g2d = renderer.getGraphics2D();
        var list = list();
        renderer.setFont(nameFont);
        var y = list.y;
        for (var friend : shownFriends()) {
            g2d.setColor(friend.online() ? ONLINE : OFFLINE);
            g2d.fillOval(list.x + 2, y + 6, 8, 8);
            renderer.setColor(Color.BLACK);
            renderer.renderText(friend.username(), list.x + 16, y + 15);
            g2d.setColor(REMOVE);
            var crossX = list.x + list.width - REMOVE_WIDTH + 4;
            g2d.drawLine(crossX, y + 6, crossX + 7, y + 13);
            g2d.drawLine(crossX, y + 13, crossX + 7, y + 6);
            y += ROW_HEIGHT;
        }
    }

    private void renderScrollBar(Renderer renderer) {
        var g2d = renderer.getGraphics2D();
        var track = track();
        g2d.setColor(TRACK);
        g2d.fillRect(track.x, track.y, track.width, track.height);
        var thumb = scroll.thumb(track.height);
        g2d.setColor(THUMB);
        g2d.fillRect(track.x, track.y + thumb.top(), track.width, thumb.height());
    }
}
