package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIButton;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.ui.chat.ChatInput;
import dev.midnightcoder.rpg.ui.chat.ChatLog;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The chat box: tabs for each channel, the newest lines of the one picked, and a line to type into. It opens and
 * closes from the chat button, and takes typing only while it is open. Lines that come while it is closed are kept,
 * and the button shows there are some to read.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public class ChatHUD extends UIPanel {
    private static final int WIDTH = 420;
    private static final int TAB_HEIGHT = 20;
    private static final int TAB_WIDTH = 70;
    private static final int LINE_HEIGHT = 18;
    private static final int LINES = 6;
    private static final int INPUT_HEIGHT = 24;
    private static final int HEIGHT = TAB_HEIGHT + LINES * LINE_HEIGHT + 8 + INPUT_HEIGHT;
    private static final Color BACKGROUND = new Color(0, 0, 0, 140);
    private static final Color TAB = new Color(0x3A3A3A);
    private static final Color TAB_PICKED = new Color(0x6A5A2A);
    private static final Color DIVIDER = new Color(255, 255, 255, 60);
    private static final Color HINT = new Color(0x9A9A9A);
    private static final Map<ChatLog.Channel, Color> LINE_COLORS = Map.of(
        ChatLog.Channel.PUBLIC, new Color(0x9FD3FF),
        ChatLog.Channel.PRIVATE, new Color(0xFF9FEF),
        ChatLog.Channel.SYSTEM, Color.WHITE);

    private final KeyboardInputManager keyboard;
    private final BooleanSupplier typingElsewhere;
    private final Consumer<String> onSay;
    private final String username;
    private final ChatLog log = new ChatLog();
    private final ChatInput input = new ChatInput();
    private final Map<ChatLog.Channel, UIButton> tabs = new EnumMap<>(ChatLog.Channel.class);
    private final Font font = new Font("Verdana", Font.PLAIN, 13);
    /** The tabs' own font: the buttons draw with whatever font is set, which another panel may have left large. */
    private final Font tabFont = new Font("Verdana", Font.PLAIN, 12);
    private ChatLog.Channel shown = ChatLog.Channel.ALL;
    private boolean unread;

    /**
     * @param typingElsewhere whether another window, such as the amount prompt, takes the keyboard just now
     * @param onSay           gets each line the player sends aloud
     */
    public ChatHUD(KeyboardInputManager keyboard, AWTMouseInputHandler mouse, String username,
                   BooleanSupplier typingElsewhere, Consumer<String> onSay) {
        super(new Vec2i(4, WindowConfig.getWindowHeight() - 36 - HEIGHT), new Vec2i(WIDTH, HEIGHT));
        this.keyboard = keyboard;
        this.typingElsewhere = typingElsewhere;
        this.onSay = onSay;
        this.username = username;
        setColor(new Color(0, 0, 0, 0));
        var x = 4;
        for (var channel : ChatLog.Channel.values()) {
            var tab = new UIButton(mouse, new Vec2i(x, 2), new Vec2i(TAB_WIDTH, TAB_HEIGHT - 4), channel.title(),
                () -> shown = channel);
            tab.setTextColor(0xFFFFFF);
            tabs.put(channel, tab);
            addComponent(tab);
            x += TAB_WIDTH + 4;
        }
        display();
    }

    /** A line from the game itself, such as "You get some logs." */
    public void addMessage(String message) {
        add(ChatLog.Channel.SYSTEM, message);
    }

    /** Something a player in the region said aloud. */
    public void addPublic(String speaker, String text) {
        add(ChatLog.Channel.PUBLIC, speaker + ": " + text);
    }

    /** A private message another player sent. */
    public void addPrivateFrom(String from, String text) {
        add(ChatLog.Channel.PRIVATE, "From " + from + ": " + text);
    }

    /** A private message the player sent, once it reached the other player. */
    public void addPrivateTo(String to, String text) {
        add(ChatLog.Channel.PRIVATE, "To " + to + ": " + text);
    }

    private void add(ChatLog.Channel channel, String text) {
        log.add(channel, text);
        if (!visible) {
            unread = true;
        }
    }

    /** @return whether lines came while the box was closed, still to be read */
    public boolean hasUnread() {
        return unread;
    }

    @Override
    public UIPanel display() {
        super.display();
        if (visible) {
            unread = false;
        }
        return this;
    }

    List<ChatLog.Line> shownLines() {
        return log.newest(shown, LINES);
    }

    String typed() {
        return input.text();
    }

    ChatLog.Channel shownChannel() {
        return shown;
    }

    @Override
    public void update() {
        super.update();
        tabs.forEach((channel, tab) -> tab.setColor(channel == shown ? TAB_PICKED : TAB));
        if (!visible || typingElsewhere.getAsBoolean()) {
            return;
        }
        // What was typed came before any key pressed in the same update, such as a quick Enter.
        input.type(keyboard.typedText());
        if (keyboard.isKeyPressed(KeyEvent.VK_BACK_SPACE)) {
            input.backspace();
        }
        if (keyboard.isKeyPressed(KeyEvent.VK_ESCAPE)) {
            input.clear();
        }
        else if (keyboard.isKeyPressed(KeyEvent.VK_ENTER)) {
            input.submit().ifPresent(onSay);
        }
    }

    @Override
    public void render(Renderer renderer) {
        if (!visible) {
            return;
        }
        var g2d = renderer.getGraphics2D();
        g2d.setColor(BACKGROUND);
        g2d.fillRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());
        renderer.setFont(tabFont);
        super.render(renderer);
        renderer.setFont(font);
        var lines = shownLines();
        var lineY = position.getY() + TAB_HEIGHT + LINES * LINE_HEIGHT + 2 - (lines.size() - 1) * LINE_HEIGHT;
        for (var line : lines) {
            renderer.setColor(LINE_COLORS.get(line.channel()));
            renderer.renderText(line.text(), position.getX() + 6, lineY);
            lineY += LINE_HEIGHT;
        }
        var inputTop = position.getY() + size.getHeight() - INPUT_HEIGHT;
        g2d.setColor(DIVIDER);
        g2d.drawLine(position.getX() + 4, inputTop, position.getX() + size.getWidth() - 4, inputTop);
        var baseline = inputTop + INPUT_HEIGHT - 7;
        if (input.text().isEmpty()) {
            renderer.setColor(HINT);
            renderer.renderText(username + ": type here and press Enter", position.getX() + 6, baseline);
        }
        else {
            renderer.setColor(Color.WHITE);
            renderer.renderText(username + ": " + input.text() + "*", position.getX() + 6, baseline);
        }
    }
}
