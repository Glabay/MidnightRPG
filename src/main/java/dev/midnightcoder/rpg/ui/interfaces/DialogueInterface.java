package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.DelayedTask;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.MidnightRPG;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.dialogue.DialogueSession;
import dev.midnightcoder.rpg.dialogue.frame.impl.ChoiceFrame;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-17
 */
public class DialogueInterface extends UIPanel {
    private static final int TEXT_MARGIN = 30;
    private final Font font18;
    private final Font font14B;
    private final Font font12B;

    private Rectangle c2c; // Click to continue box

    private String dialogueTitle;
    private String[] dialogueLines;

    private boolean inside = false;
    private boolean pressed = false;
    private boolean winOpen = false;
    private boolean ignorePressed = false;

    /** Click areas of the options while a choice frame is shown; empty otherwise. */
    private final List<Rectangle> choiceBounds = new ArrayList<>();
    private int pressedChoice = -1;

    public DialogueInterface() {
        super(new Vec2i((WindowConfig.getWindowWidth() - 400) / 2, WindowConfig.getWindowHeight() - 175), new Vec2i(400, 145));
        background = TextureFactory.createFromImageFile("/ui/dialogue_background.png").image();
        this.font18 = new Font("Verdana", Font.PLAIN, 18);
        this.font14B = new Font("Verdana", Font.BOLD, 14);
        this.font12B = new Font("Verdana", Font.BOLD, 10);
    }

    public DialogueInterface sendDialogue(String title, String... lines) {
        var player = MidnightRPG.getInstance().getGameScreen().getPlayer();
        var name = player.getProfile().getUsername();
        this.dialogueTitle = title.replace("%PLAYER_NAME%", name);
        this.dialogueLines = Arrays.stream(lines).map(line -> line.replace("%PLAYER_NAME%", name)).toArray(String[]::new);
        return this;
    }

    public DialogueInterface sendDialogue(DialogueSession session, String... lines) {
        return sendDialogue(session.getCurrentFrame().getSpeaker(), lines);
    }

    /**
     * Splits text into lines no wider than {@code maxWidth}, breaking between words; a single word wider than the
     * line keeps a line to itself.
     */
    static List<String> wrap(String text, int maxWidth, ToIntFunction<String> width) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (var word : text.strip().split("\\s+")) {
            var candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && width.applyAsInt(candidate) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            }
            else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    private ChoiceFrame currentChoice() {
        var player = MidnightRPG.getInstance().getGameScreen().getPlayer();
        if (player == null || player.getDialogueSession() == null) {
            return null;
        }
        return DialogueManager.getInstance().getCurrentFrame() instanceof ChoiceFrame choice ? choice : null;
    }

    private void updateChoiceClicks(Point mousePoint, int button) {
        var hovered = -1;
        for (var i = 0; i < choiceBounds.size(); i++) {
            if (choiceBounds.get(i).contains(mousePoint)) {
                hovered = i;
            }
        }
        if (button == MouseEvent.BUTTON1) {
            if (pressedChoice < 0) {
                pressedChoice = hovered;
            }
            return;
        }
        var chosen = pressedChoice;
        pressedChoice = -1;
        if (chosen >= 0 && chosen == hovered) {
            choiceBounds.clear();
            DialogueManager.getInstance().choose(chosen);
        }
    }

    public void update() {
        if (visible && !choiceBounds.isEmpty()) {
            var mouse = MidnightRPG.getInstance().getMouse();
            updateChoiceClicks(new Point(mouse.getX(), mouse.getY()), mouse.getButton());
            return;
        }
        if(visible) {
            var mouse = MidnightRPG.getInstance().getMouse();
            var leftMouseButtonDown = mouse.getButton() == MouseEvent.BUTTON1;
            if (c2c != null && c2c.contains(new Point(mouse.getX(), mouse.getY()))) {
                if (!inside)
                    ignorePressed = leftMouseButtonDown;
                inside = true;
                if (!pressed && !ignorePressed && leftMouseButtonDown)
                    pressed = true;
                else if (mouse.getButton() == MouseEvent.NOBUTTON) {
                    if (pressed) {
                        pressed = false;
                        var activeSession = MidnightRPG.getInstance().getGameScreen()
                            .getPlayer()
                            .getDialogueSession();

                        if (activeSession != null)
                            DialogueManager.getInstance().advance();
                    }
                    ignorePressed = false;
                }
            }
            else {
                if (inside)
                    pressed = false;
                inside = false;
            }
        }
    }

    @Override
    public void render(Renderer renderer) {
        if (visible) {
            int x = position.getX();
            int y = position.getY();
            int width = size.getWidth();
            int height = size.getHeight();

            renderer.renderImage(background, x, y, width, height);
            renderer.setColor(Color.BLACK);

            // Title - Rendered above the box as in original intention but centered
            renderer.setFont(font12B);
            int titleX = getTextCentered(renderer, dialogueTitle);
            renderer.renderText(dialogueTitle, titleX, y + 14);

            var choice = currentChoice();
            if (choice != null) {
                renderChoices(renderer, choice);
                return;
            }
            choiceBounds.clear();
            renderLines(renderer, y + 48);

            // Click to close - Centered at the bottom of the box
            String ctc = "Click to continue";
            int ctcX = getTextCentered(renderer, ctc);
            int ctcY = y + height - 15;
            renderer.setColor(Color.BLUE);
            renderer.setFont(font18);
            renderer.renderText(ctc, ctcX, ctcY);

            // Update click-to-continue rectangle for interaction
            c2c = new Rectangle(ctcX - 4, ctcY - 16, getTextWidth(renderer, ctc), 16);
//            renderer.drawRectangle(new Vec2i((int) c2c.getX(), (int) c2c.getY()), c2c.width, c2c.height, Color.BLUE);
        }
    }

    private void renderLines(Renderer renderer, int startY) {
        if (dialogueLines == null) {
            return;
        }
        renderer.setFont(font14B);
        var metrics = renderer.getGraphics2D().getFontMetrics(font14B);
        var lineY = startY;
        for (var text : dialogueLines) {
            for (var line : wrap(text, size.getWidth() - TEXT_MARGIN, metrics::stringWidth)) {
                renderer.renderText(line, getTextCentered(renderer, line), lineY);
                lineY += 22;
            }
        }
    }

    private void renderChoices(Renderer renderer, ChoiceFrame choice) {
        c2c = null;
        renderer.setFont(font12B);
        renderer.setColor(Color.BLACK);
        renderer.renderText(choice.getText(), getTextCentered(renderer, choice.getText()), position.getY() + 34);
        renderer.setFont(font14B);
        var metrics = renderer.getGraphics2D().getFontMetrics(font14B);
        var mouse = MidnightRPG.getInstance().getMouse();
        choiceBounds.clear();
        var options = choice.getChoices();
        for (var i = 0; i < options.size(); i++) {
            var text = options.get(i).text();
            var x = getTextCentered(renderer, text);
            var y = position.getY() + 60 + i * 24;
            var bounds = new Rectangle(x - 4, y - 16, metrics.stringWidth(text) + 8, 22);
            choiceBounds.add(bounds);
            renderer.setColor(bounds.contains(mouse.getX(), mouse.getY()) ? Color.RED : Color.BLUE);
            renderer.renderText(text, x, y);
        }
    }

    public void sendInfoInter(String title, String... info) {
        if (winOpen) return;
        winOpen = true;
        sendDialogue(title, info).display();
        // after 2 seconds, close the window
        DelayedTask.schedule(() -> {
            display();
            winOpen = false;
        }, 2000);
    }
}
