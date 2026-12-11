package dev.midnightcoder.rpg.content.skills;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * A speech-bubble style icon over the player's head while they are skilling, showing the tool or product,
 * with a bar that fills up once per attempt.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class SkillingIndicator {
    private static final int SIZE = 28;
    private static final int ICON_SIZE = 22;
    private static final int GAP = 10;
    private static final int BOB_HEIGHT = 2;
    private static final Color BUBBLE = new Color(255, 255, 255, 215);
    private static final Color OUTLINE = new Color(40, 40, 40, 220);
    private static final Color PROGRESS = new Color(255, 200, 0);

    private SkillingIndicator() {
    }

    /**
     * Rises and falls once per attempt, so the bubble visibly "works" in time with the action.
     */
    static int bobOffset(double progress) {
        return (int) Math.round(-Math.sin(progress * Math.PI) * BOB_HEIGHT);
    }

    /**
     * @param icon     what to show in the bubble, or {@code null} for an empty bubble
     * @param progress how far through the current attempt, from 0 to 1
     */
    public static void render(Graphics2D g2d, int centerX, int headY, BufferedImage icon, double progress) {
        var x = centerX - SIZE / 2;
        var y = headY - GAP - SIZE + bobOffset(progress);
        var oldColor = g2d.getColor();
        var oldAntialias = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        try {
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setColor(BUBBLE);
            g2d.fillRoundRect(x, y, SIZE, SIZE, 10, 10);
            g2d.fillPolygon(new int[]{centerX - 4, centerX + 4, centerX}, new int[]{y + SIZE, y + SIZE, y + SIZE + 5}, 3);
            g2d.setColor(OUTLINE);
            g2d.drawRoundRect(x, y, SIZE, SIZE, 10, 10);
            if (icon != null) {
                var inset = (SIZE - ICON_SIZE) / 2;
                g2d.drawImage(icon, x + inset, y + inset, ICON_SIZE, ICON_SIZE, null);
            }
            g2d.setColor(PROGRESS);
            g2d.fillRect(x + 3, y + SIZE - 4, (int) Math.round((SIZE - 6) * Math.clamp(progress, 0.0, 1.0)), 2);
        }
        finally {
            g2d.setColor(oldColor);
            if (oldAntialias != null) {
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAntialias);
            }
        }
    }
}
