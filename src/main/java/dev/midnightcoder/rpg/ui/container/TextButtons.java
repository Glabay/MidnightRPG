package dev.midnightcoder.rpg.ui.container;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * A panel's set of labelled buttons. A button runs its action when the left mouse button is pressed and
 * released over it, so a press that started somewhere else doesn't click it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class TextButtons {
    private static final Color FILL = new Color(80, 66, 48);
    private static final Color BORDER = new Color(200, 170, 90);
    private static final Font FONT = new Font("Verdana", Font.PLAIN, 12);

    private record Button(Rectangle bounds, String label, Runnable action) { }

    private final AWTMouseInputHandler mouse;
    private final List<Button> buttons = new ArrayList<>();
    private Button pressed;

    public TextButtons(AWTMouseInputHandler mouse) {
        this.mouse = mouse;
    }

    public void add(Rectangle bounds, String label, Runnable action) {
        buttons.add(new Button(bounds, label, action));
    }

    public void update() {
        var hovered = buttons.stream().filter(button -> button.bounds().contains(mouse.getX(), mouse.getY())).findFirst().orElse(null);
        if (mouse.getButton() == MouseEvent.BUTTON1) {
            if (pressed == null) {
                pressed = hovered;
            }
            return;
        }
        var released = pressed;
        pressed = null;
        if (released != null && released == hovered) {
            released.action().run();
        }
    }

    public void render(Renderer renderer) {
        var g2d = renderer.getGraphics2D();
        if (g2d == null) {
            return;
        }
        renderer.setFont(FONT);
        var metrics = g2d.getFontMetrics(FONT);
        for (var button : buttons) {
            var bounds = button.bounds();
            g2d.setColor(FILL);
            g2d.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            g2d.setColor(BORDER);
            g2d.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
            renderer.setColor(Color.WHITE);
            var textX = bounds.x + (bounds.width - metrics.stringWidth(button.label())) / 2;
            var textY = bounds.y + (bounds.height + metrics.getAscent() - metrics.getDescent()) / 2;
            renderer.renderText(button.label(), textX, textY);
        }
    }
}
