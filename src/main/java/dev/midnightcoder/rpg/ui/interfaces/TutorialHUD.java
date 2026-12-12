package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.client.ClientEvent;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * The tutorial's objective box in the top-left corner: the current step, what to do and how. Hides itself once
 * the tutorial is complete.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class TutorialHUD extends UIPanel {
    private static final int WIDTH = 300;
    private static final int PADDING = 8;
    private static final int LINE_HEIGHT = 16;
    private static final Color BACKGROUND = new Color(30, 25, 20, 200);
    private static final Color BORDER = new Color(200, 170, 90);
    private static final Color TIP = new Color(210, 210, 210);

    private ClientEvent.TutorialShown shown;
    private final Font titleFont = new Font("Verdana", Font.BOLD, 12);
    private final Font objectiveFont = new Font("Verdana", Font.BOLD, 12);
    private final Font tipFont = new Font("Verdana", Font.PLAIN, 11);

    public TutorialHUD() {
        super(new Vec2i(8, 40), new Vec2i(WIDTH, 60));
    }

    public void show(ClientEvent.TutorialShown shown) {
        this.shown = shown;
        visible = true;
    }

    public void hide() {
        shown = null;
        visible = false;
    }

    @Override
    public void update() {
    }

    @Override
    public void render(Renderer renderer) {
        var g2d = renderer.getGraphics2D();
        if (!isVisible() || shown == null || g2d == null) {
            return;
        }
        var objective = shown.objective();
        var heading = "Tutorial %d/%d: %s".formatted(shown.stepNumber(), shown.stepCount(), shown.title());
        var textWidth = WIDTH - PADDING * 2;
        var objectiveLines = DialogueInterface.wrap(objective, textWidth, g2d.getFontMetrics(objectiveFont)::stringWidth);
        var tip = shown.tip();
        List<String> tipLines = tip == null ? new ArrayList<>() : DialogueInterface.wrap(tip, textWidth, g2d.getFontMetrics(tipFont)::stringWidth);

        var height = PADDING * 2 + LINE_HEIGHT * (1 + objectiveLines.size() + tipLines.size()) + (tipLines.isEmpty() ? 0 : 4);
        size.setY(height);
        g2d.setColor(BACKGROUND);
        g2d.fillRect(position.getX(), position.getY(), WIDTH, height);
        g2d.setColor(BORDER);
        g2d.drawRect(position.getX(), position.getY(), WIDTH, height);

        var x = position.getX() + PADDING;
        var y = position.getY() + PADDING + 12;
        y = renderLines(renderer, List.of(heading), titleFont, BORDER, x, y);
        y = renderLines(renderer, objectiveLines, objectiveFont, Color.WHITE, x, y);
        renderLines(renderer, tipLines, tipFont, TIP, x, y + 4);
    }

    private int renderLines(Renderer renderer, List<String> lines, Font font, Color color, int x, int y) {
        renderer.setFont(font);
        renderer.setColor(color);
        for (var line : lines) {
            renderer.renderText(line, x, y);
            y += LINE_HEIGHT;
        }
        return y;
    }
}
