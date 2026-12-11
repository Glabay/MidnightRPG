package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.ui.container.TextButtons;

import java.awt.*;

/**
 * The Settings tab: save the game, or log out to the login screen.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class SettingsHUD extends Inventory {
    private static final int BUTTON_HEIGHT = 32;
    private static final int MARGIN = 16;

    private final TextButtons buttons;
    private final Font titleFont = new Font("Arial", Font.BOLD, 20);

    /**
     * @param onSave saves the game
     * @param onLogout saves the game and returns to the login screen
     */
    public SettingsHUD(Player player, AWTMouseInputHandler mouse, Runnable onSave, Runnable onLogout) {
        super(player);
        background = TextureFactory.createFromImageFile("/ui/inventory.png").image();
        buttons = new TextButtons(mouse);
        var x = position.getX() + MARGIN;
        var width = size.getWidth() - MARGIN * 2;
        buttons.add(new Rectangle(x, position.getY() + 60, width, BUTTON_HEIGHT), "Save game", onSave);
        buttons.add(new Rectangle(x, position.getY() + 60 + BUTTON_HEIGHT + 12, width, BUTTON_HEIGHT), "Logout", onLogout);
    }

    @Override
    protected int getInventoryIndex() {
        return BottomHUD.Tabs.SETTINGS.getSlotId();
    }

    @Override
    public void update() {
        if (visible) {
            buttons.update();
        }
    }

    @Override
    public void render(Renderer renderer) {
        if (!visible) {
            return;
        }
        renderer.renderImage(background, position.getX(), position.getY(), size.getWidth(), size.getHeight());
        renderer.setFont(titleFont);
        renderer.setColor(Color.BLACK);
        var title = "Settings";
        renderer.renderText(title, getTextCentered(renderer, title), position.getY() + size.getHeight() - 20);
        buttons.render(renderer);
    }
}
