package dev.midnightcoder.rpg.ui.chat;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * Icons for the chat and social buttons, drawn here until the cache has sprites for them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ChatIcons {
    private static final Color FILL = new Color(0xE8E8E8);
    private static final Color OUTLINE = new Color(0x2A2A2A);

    private ChatIcons() {
    }

    /** @return a speech bubble filling a square of the size */
    public static BufferedImage speechBubble(int size) {
        var image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            var bubbleHeight = size * 2 / 3;
            var tail = new Polygon(new int[]{size / 4, size / 2, size / 5}, new int[]{bubbleHeight - 2, bubbleHeight - 2, size - 2}, 3);
            g.setColor(FILL);
            g.fillRoundRect(1, 1, size - 3, bubbleHeight, size / 2, size / 2);
            g.fillPolygon(tail);
            g.setColor(OUTLINE);
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(1, 1, size - 3, bubbleHeight, size / 2, size / 2);
            g.drawLine(size / 4, bubbleHeight + 1, size / 5, size - 2);
            g.drawLine(size / 5, size - 2, size / 2, bubbleHeight + 1);
            g.setColor(FILL);
            g.drawLine(size / 4 + 1, bubbleHeight + 1, size / 2 - 1, bubbleHeight + 1);
        } finally {
            g.dispose();
        }
        return image;
    }
}
