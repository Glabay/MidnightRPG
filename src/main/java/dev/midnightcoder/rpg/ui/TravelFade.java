package dev.midnightcoder.rpg.ui;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.util.GameTick;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;

/**
 * Covers a journey, such as Pokey's boat: the screen fades to black, the player is moved while it is dark, the name
 * of where they are going shows, and the screen fades back in.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class TravelFade {
    static final int FADE_UPDATES = GameTick.UPDATES_PER_SECOND / 2;
    static final int HOLD_UPDATES = GameTick.UPDATES_PER_SECOND;
    private static final Font NAME_FONT = new Font("Verdana", Font.BOLD, 28);

    private String destination;
    private Runnable move;
    /** Updates since the journey began; past the fades and hold, there is none. */
    private int elapsed;

    /**
     * Begins a journey, unless one is under way.
     *
     * @param destination the name shown while the screen is dark
     * @param move        moves the player, once the screen is dark
     */
    public void start(String destination, Runnable move) {
        if (isTravelling()) {
            return;
        }
        this.destination = destination;
        this.move = move;
        this.elapsed = 0;
    }

    public boolean isTravelling() {
        return destination != null;
    }

    public void update() {
        if (!isTravelling()) {
            return;
        }
        elapsed++;
        if (elapsed == FADE_UPDATES) {
            move.run();
            move = null;
        }
        if (elapsed >= 2 * FADE_UPDATES + HOLD_UPDATES) {
            destination = null;
        }
    }

    /** @return how dark the screen is, from 0, clear, to 1, black */
    float darkness() {
        if (!isTravelling()) {
            return 0;
        }
        if (elapsed < FADE_UPDATES) {
            return (float) elapsed / FADE_UPDATES;
        }
        var intoFadeIn = elapsed - FADE_UPDATES - HOLD_UPDATES;
        return intoFadeIn <= 0 ? 1 : 1 - (float) intoFadeIn / FADE_UPDATES;
    }

    public void render(Renderer renderer) {
        var darkness = darkness();
        var graphics = renderer.getGraphics2D();
        if (darkness <= 0 || graphics == null) {
            return;
        }
        var width = WindowConfig.getWindowWidth();
        var height = WindowConfig.getWindowHeight();
        var composite = graphics.getComposite();
        graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, darkness));
        graphics.setColor(Color.BLACK);
        graphics.fillRect(0, 0, width, height);
        if (elapsed >= FADE_UPDATES) {
            graphics.setFont(NAME_FONT);
            graphics.setColor(Color.WHITE);
            var metrics = graphics.getFontMetrics();
            graphics.drawString(destination, (width - metrics.stringWidth(destination)) / 2, height / 2);
        }
        graphics.setComposite(composite);
    }
}
