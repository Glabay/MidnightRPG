package dev.midnightcoder.rpg.scene.impl;

import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.scene.Scene;
import dev.midnightcoder.rpg.net.ConnectionStatus;

import java.awt.Color;
import java.awt.Font;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Shown while the game connects, checks its data with the server and loads it. It draws only text and shapes, so it
 * never reads the cache that may be changing underneath it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class LoadingScreen extends Scene {
    private static final Color TITLE = new Color(60, 90, 230);
    private static final Color BAR_BACK = new Color(50, 50, 60);
    private static final Color BAR_FILL = new Color(120, 200, 120);
    private static final int BAR_WIDTH = 480;
    private static final int BAR_HEIGHT = 18;

    private final Supplier<ConnectionStatus> connection;
    private final BooleanSupplier loadingData;
    private final Font titleFont = new Font("Arial", Font.BOLD, 72);
    private final Font messageFont = new Font("Arial", Font.PLAIN, 22);

    /**
     * @param connection  how the connection stands
     * @param loadingData whether the data is ready and being loaded
     */
    public LoadingScreen(Supplier<ConnectionStatus> connection, BooleanSupplier loadingData) {
        this.connection = connection;
        this.loadingData = loadingData;
    }

    @Override
    public void render(Renderer renderer) {
        super.render(renderer);
        var width = WindowConfig.getWindowWidth();
        var height = WindowConfig.getWindowHeight();
        renderer.setColor(Color.BLACK);
        renderer.getGraphics2D().fillRect(0, 0, width, height);

        renderer.setFont(titleFont);
        renderer.setColor(TITLE);
        centered(renderer, "Midnight-RPG", height / 3);

        var status = connection.get();
        renderer.setFont(messageFont);
        renderer.setColor(status instanceof ConnectionStatus.Rejected ? new Color(240, 110, 100) : Color.LIGHT_GRAY);
        centered(renderer, loadingData.getAsBoolean() ? "Loading the game..." : status.message(), height / 2);
        if (status instanceof ConnectionStatus.UpdatingCache updating && !loadingData.getAsBoolean()) {
            renderBar(renderer, updating.percent(), height / 2 + 30);
        }
    }

    private void renderBar(Renderer renderer, int percent, int top) {
        var graphics = renderer.getGraphics2D();
        var left = (WindowConfig.getWindowWidth() - BAR_WIDTH) / 2;
        graphics.setColor(BAR_BACK);
        graphics.fillRect(left, top, BAR_WIDTH, BAR_HEIGHT);
        graphics.setColor(BAR_FILL);
        graphics.fillRect(left, top, BAR_WIDTH * Math.clamp(percent, 0, 100) / 100, BAR_HEIGHT);
    }

    private static void centered(Renderer renderer, String text, int y) {
        var width = renderer.getGraphics2D().getFontMetrics().stringWidth(text);
        renderer.renderText(text, (WindowConfig.getWindowWidth() - width) / 2, y);
    }
}
