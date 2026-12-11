package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.function.IntConsumer;

/**
 * Asks the player to type a number, for options such as Withdraw-X. Enter confirms and Escape cancels.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class AmountPrompt extends UIPanel {
    static final int MAX_DIGITS = 9;
    private static final Color BACKGROUND = new Color(30, 25, 20, 235);
    private static final Color BORDER = new Color(200, 170, 90);

    private final KeyboardInputManager keyboard;
    private final Font titleFont = new Font("Verdana", Font.BOLD, 16);
    private final Font hintFont = new Font("Verdana", Font.PLAIN, 11);

    private String digits = "";
    private IntConsumer onConfirm = _ -> { };

    public AmountPrompt(KeyboardInputManager keyboard) {
        super(new Vec2i((WindowConfig.getWindowWidth() - 260) / 2, 300), new Vec2i(260, 90));
        this.keyboard = keyboard;
    }

    public void open(IntConsumer onConfirm) {
        this.onConfirm = onConfirm;
        this.digits = "";
        if (!isVisible()) {
            display();
        }
    }

    /**
     * Adds a typed digit, ignoring leading zeros and anything past {@link #MAX_DIGITS} so the amount fits an int.
     */
    static String append(String digits, int digit) {
        if (digits.length() >= MAX_DIGITS || (digits.isEmpty() && digit == 0)) {
            return digits;
        }
        return digits + digit;
    }

    @Override
    public void update() {
        if (!isVisible()) {
            return;
        }
        for (var digit = 0; digit <= 9; digit++) {
            if (keyboard.isKeyPressed(KeyEvent.VK_0 + digit) || keyboard.isKeyPressed(KeyEvent.VK_NUMPAD0 + digit)) {
                digits = append(digits, digit);
            }
        }
        if (keyboard.isKeyPressed(KeyEvent.VK_BACK_SPACE) && !digits.isEmpty()) {
            digits = digits.substring(0, digits.length() - 1);
        }
        if (keyboard.isKeyPressed(KeyEvent.VK_ESCAPE)) {
            display();
        }
        else if (keyboard.isKeyPressed(KeyEvent.VK_ENTER)) {
            display();
            if (!digits.isEmpty()) {
                onConfirm.accept(Integer.parseInt(digits));
            }
        }
    }

    @Override
    public void render(Renderer renderer) {
        if (!isVisible()) {
            return;
        }
        var g2d = renderer.getGraphics2D();
        g2d.setColor(BACKGROUND);
        g2d.fillRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());
        g2d.setColor(BORDER);
        g2d.drawRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());
        renderer.setFont(titleFont);
        renderer.setColor(Color.WHITE);
        var line = "Enter amount: " + digits + "*";
        renderer.renderText(line, getTextCentered(renderer, line), position.getY() + 38);
        renderer.setFont(hintFont);
        renderer.setColor(BORDER);
        var hint = "Enter to confirm, Esc to cancel";
        renderer.renderText(hint, getTextCentered(renderer, hint), position.getY() + 70);
    }
}
