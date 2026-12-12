package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;

import java.awt.*;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Shows the player's most recent game messages above the bottom bar.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class ChatHUD extends UIPanel {
    private static final int WIDTH = 420;
    private static final int LINE_HEIGHT = 18;
    private static final int LINES = 6;
    private static final Color BACKGROUND = new Color(0, 0, 0, 120);

    private final Deque<String> messages = new ArrayDeque<>();
    private final Font font = new Font("Verdana", Font.PLAIN, 13);

    public ChatHUD() {
        super(
            new Vec2i(4, WindowConfig.getWindowHeight() - 36 - LINES * LINE_HEIGHT - 8),
            new Vec2i(WIDTH, LINES * LINE_HEIGHT + 8)
        );
        display();
    }

    /** Adds a line at the bottom, dropping the oldest once the box is full. */
    public void addMessage(String message) {
        messages.addLast(message);
        while (messages.size() > LINES) {
            messages.removeFirst();
        }
    }

    List<String> getMessages() {
        return List.copyOf(messages);
    }

    @Override
    public void update() {}

    @Override
    public void render(Renderer renderer) {
        if (!visible || messages.isEmpty()) {
            return;
        }
        var g2d = renderer.getGraphics2D();
        g2d.setColor(BACKGROUND);
        g2d.fillRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());

        renderer.setFont(font);
        renderer.setColor(Color.WHITE);
        var firstLineY = position.getY() + size.getHeight() - 6 - (messages.size() - 1) * LINE_HEIGHT;
        var lineY = firstLineY;
        for (var message : messages) {
            renderer.renderText(message, position.getX() + 6, lineY);
            lineY += LINE_HEIGHT;
        }
    }
}
