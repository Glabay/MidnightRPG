package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;

/**
 * Asks the player to type a line, such as a friend's name or a message for them. Enter gives the line, Escape
 * cancels.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public class TextPrompt extends UIPanel {
    private static final Color BACKGROUND = new Color(30, 25, 20, 235);
    private static final Color BORDER = new Color(200, 170, 90);

    private final KeyboardInputManager keyboard;
    private final Font titleFont = new Font("Verdana", Font.BOLD, 14);
    private final Font textFont = new Font("Verdana", Font.PLAIN, 13);
    private final Font hintFont = new Font("Verdana", Font.PLAIN, 11);
    private final StringBuilder text = new StringBuilder();
    private String title = "";
    private int maxChars;
    private Consumer<String> onEnter = _ -> { };

    public TextPrompt(KeyboardInputManager keyboard) {
        super(new Vec2i((WindowConfig.getWindowWidth() - 420) / 2, 280), new Vec2i(420, 100));
        this.keyboard = keyboard;
    }

    /**
     * Opens the prompt, empty.
     *
     * @param maxChars the most characters the line may have
     * @param onEnter  gets the line typed when the player presses Enter, if it isn't blank
     */
    public void open(String title, int maxChars, Consumer<String> onEnter) {
        this.title = title;
        this.maxChars = maxChars;
        this.onEnter = onEnter;
        text.setLength(0);
        visible = true;
    }

    public void close() {
        visible = false;
    }

    String typed() {
        return text.toString();
    }

    @Override
    public void update() {
        if (!visible) {
            return;
        }
        // What was typed came before any key pressed in the same update, such as a quick Enter.
        keyboard.typedText().codePoints().forEach(point -> {
            if (text.codePointCount(0, text.length()) < maxChars) {
                text.appendCodePoint(point);
            }
        });
        if (keyboard.isKeyPressed(KeyEvent.VK_BACK_SPACE) && !text.isEmpty()) {
            text.setLength(text.offsetByCodePoints(text.length(), -1));
        }
        if (keyboard.isKeyPressed(KeyEvent.VK_ESCAPE)) {
            close();
        }
        else if (keyboard.isKeyPressed(KeyEvent.VK_ENTER)) {
            close();
            var line = text.toString().strip();
            if (!line.isEmpty()) {
                onEnter.accept(line);
            }
        }
    }

    @Override
    public void render(Renderer renderer) {
        if (!visible) {
            return;
        }
        var g2d = renderer.getGraphics2D();
        g2d.setColor(BACKGROUND);
        g2d.fillRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());
        g2d.setColor(BORDER);
        g2d.drawRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());
        renderer.setFont(titleFont);
        renderer.setColor(BORDER);
        renderer.renderText(title, getTextCentered(renderer, title), position.getY() + 26);
        renderer.setFont(textFont);
        renderer.setColor(Color.WHITE);
        var line = text + "*";
        renderer.renderText(line, getTextCentered(renderer, line), position.getY() + 56);
        renderer.setFont(hintFont);
        renderer.setColor(BORDER);
        var hint = "Enter to confirm, Esc to cancel";
        renderer.renderText(hint, getTextCentered(renderer, hint), position.getY() + 86);
    }
}
