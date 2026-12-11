package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.content.tutorial.Tutorial;
import dev.midnightcoder.rpg.content.tutorial.TutorialStep;
import dev.midnightcoder.rpg.entity.mob.player.Player;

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

    private final Tutorial tutorial;
    private final Player player;
    private final Font titleFont = new Font("Verdana", Font.BOLD, 12);
    private final Font objectiveFont = new Font("Verdana", Font.BOLD, 12);
    private final Font tipFont = new Font("Verdana", Font.PLAIN, 11);

    public TutorialHUD(Tutorial tutorial, Player player) {
        super(new Vec2i(8, 40), new Vec2i(WIDTH, 60));
        this.tutorial = tutorial;
        this.player = player;
        display();
    }

    @Override
    public void update() {
        if (isVisible() && player.getTutorialProgress().isComplete()) {
            display();
        }
    }

    @Override
    public void render(Renderer renderer) {
        var objective = tutorial.objective(player);
        var g2d = renderer.getGraphics2D();
        if (!isVisible() || objective == null || g2d == null) {
            return;
        }
        var step = player.getTutorialProgress().getStep();
        var heading = "Tutorial %d/%d: %s".formatted(step.number(), TutorialStep.values().length, step.getTitle());
        var textWidth = WIDTH - PADDING * 2;
        var objectiveLines = DialogueInterface.wrap(objective, textWidth, g2d.getFontMetrics(objectiveFont)::stringWidth);
        var tip = tutorial.tip(player);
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
