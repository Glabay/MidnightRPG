package dev.midnightcoder.rpg.entity.combat;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * The small red and green bar drawn over a mob's head while it is fighting.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class HealthBar {
    static final int WIDTH = 30;
    static final int HEIGHT = 5;
    private static final Color MISSING = new Color(200, 30, 30);
    private static final Color REMAINING = new Color(40, 210, 60);
    private static final Color BORDER = new Color(0, 0, 0, 170);

    private HealthBar() {
    }

    /**
     * @return how much of the bar is green, from 0 to 1; an unknown maximum shows as empty
     */
    static double fraction(int current, int max) {
        if (max <= 0) {
            return 0;
        }
        return Math.clamp(current / (double) max, 0.0, 1.0);
    }

    /**
     * @param centerX screen x the bar is centred on
     * @param bottomY screen y of the bar's bottom edge
     */
    public static void render(Graphics2D g2d, int centerX, int bottomY, int current, int max) {
        var x = centerX - WIDTH / 2;
        var y = bottomY - HEIGHT;
        var green = (int) Math.round(WIDTH * fraction(current, max));
        var oldColor = g2d.getColor();
        g2d.setColor(MISSING);
        g2d.fillRect(x, y, WIDTH, HEIGHT);
        g2d.setColor(REMAINING);
        g2d.fillRect(x, y, green, HEIGHT);
        g2d.setColor(BORDER);
        g2d.drawRect(x - 1, y - 1, WIDTH + 1, HEIGHT + 1);
        g2d.setColor(oldColor);
    }
}
