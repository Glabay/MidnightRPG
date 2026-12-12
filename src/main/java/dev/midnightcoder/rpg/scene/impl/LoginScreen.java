package dev.midnightcoder.rpg.scene.impl;

import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.scene.Scene;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.assets.audio.MusicTrack;
import dev.midnightcoder.rpg.net.ConnectionStatus;
import dev.midnightcoder.rpg.scene.login.LoginActions;
import dev.midnightcoder.rpg.scene.login.LoginForm;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightEngine
 * @social Discord: Glabay
 * @since 2026-04-30
 */
public class LoginScreen extends Scene {
    private static final Color TEXT = Color.BLUE;
    private static final Color CHOSEN = new Color(140, 20, 20);
    private static final Color CONNECTED = new Color(120, 220, 120);
    private static final Color PROBLEM = new Color(240, 110, 100);
    private static final int FIRST_ROW_Y = 400;
    private static final int ROW_HEIGHT = 46;
    private static final long CURSOR_BLINK_NANOS = 500_000_000L;

    private final KeyboardInputManager input;
    private final Supplier<ConnectionStatus> connection;
    private final LoginActions actions;
    private final LoginForm form = new LoginForm();
    private final Font statusFont = new Font("Arial", Font.PLAIN, 18);
    private final Font rowFont = new Font("Arial", Font.PLAIN, 30);
    private final Font messageFont = new Font("Arial", Font.BOLD, 20);

    private Font fontBold;

    private final MusicTrack music;
    private final BufferedImage background;
    private final BufferedImage wizard;
    private final BufferedImage loginBox;

    public LoginScreen(KeyboardInputManager input, Supplier<ConnectionStatus> connection, LoginActions actions) {
        this.input = input;
        this.connection = connection;
        this.actions = actions;
        this.music = new MusicTrack();
        this.background = TextureFactory.createFromImageFile("/ui/title-banner.png").image();
        this.wizard = TextureFactory.createFromImageFile("/texture/entity/player/wizard/wizard.png").image();
        this.loginBox = TextureFactory.createFromImageFile("/ui/center-login.png").image();
    }

    /** Shows why the server refused the player, such as a wrong password or a taken name. */
    public void refused(String reason) {
        form.refused(reason);
    }

    /** Shows a message under the form, such as why the player was sent back here. */
    public void tell(String message) {
        form.tell(message);
    }

    @Override
    public void onLoad() {
        IO.println("Loading login screen...");
        fontBold = new Font("Arial", Font.BOLD, 80);

        music.loadAudioFiles();
        music.setTrack(0);
        music.play();
        music.loop();
    }

    @Override
    public void onUnload() {
        IO.println("Unloading login screen...");
        music.stop();
        music.release();
    }

    @Override
    public void update(double deltaTime) {
        super.update(deltaTime);
        // The form waits while the server checks what was sent.
        if (connection.get() instanceof ConnectionStatus.LoggingIn) {
            return;
        }
        // What was typed came before any key pressed in the same update, such as a quick Enter.
        form.type(input.typedText());
        if (input.isKeyPressed(KeyEvent.VK_UP)) {
            form.up();
        }
        else if (input.isKeyPressed(KeyEvent.VK_DOWN) || input.isKeyPressed(KeyEvent.VK_TAB)) {
            form.down();
        }
        else if (input.isKeyPressed(KeyEvent.VK_BACK_SPACE)) {
            form.backspace();
        }
        else if (input.isKeyPressed(KeyEvent.VK_ESCAPE)) {
            form.escape();
        }
        else if (input.isKeyPressed(KeyEvent.VK_ENTER)) {
            form.enter().ifPresent(this::act);
        }
    }

    private void act(LoginForm.Action action) {
        switch (action) {
            case LoginForm.Action.Quit _ -> actions.quit();
            case LoginForm.Action.Login _, LoginForm.Action.Register _
                when !(connection.get() instanceof ConnectionStatus.Connected) ->
                form.tell("You can't log in until the game is connected to the server.");
            case LoginForm.Action.Login(var username, var password) -> actions.login(username, password);
            case LoginForm.Action.Register(var username, var password) -> actions.register(username, password);
        }
    }

    @Override
    public void render(Renderer renderer) {
        super.render(renderer);
        renderer.setColor(TEXT);
        renderer.renderImage(background, Tile.TILE_SIZE * 5, 42, (int) (background.getWidth() * 1.7D), background.getHeight() + 32);
        renderer.setFont(fontBold);
        var title = "Midnight-RPG";
        renderer.renderText(title, getTextCentered(renderer, title), Tile.TILE_SIZE * 4);

        renderer.renderImage(wizard, Tile.TILE_SIZE * 14, 196, 128, 128);
        renderer.renderImage(loginBox, (WindowConfig.getWindowWidth() - loginBox.getWidth()) / 2, 300);

        renderer.setFont(rowFont);
        var rows = form.rows();
        for (var i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            var text = rowText(row);
            renderer.setColor(row == form.focused() ? CHOSEN : TEXT);
            renderer.renderText(text, getTextCentered(renderer, text), FIRST_ROW_Y + i * ROW_HEIGHT);
        }
        renderMessage(renderer);
        renderConnection(renderer);
    }

    private String rowText(LoginForm.Row row) {
        var chosen = row == form.focused();
        var cursor = chosen && System.nanoTime() / CURSOR_BLINK_NANOS % 2 == 0 ? "|" : " ";
        return switch (row) {
            case USERNAME -> "Username: " + form.username() + (chosen ? cursor : " ");
            case PASSWORD -> "Password: " + form.maskedPassword() + (chosen ? cursor : " ");
            case CONFIRM -> "Confirm: " + form.maskedConfirm() + (chosen ? cursor : " ");
            case SUBMIT -> button(chosen, form.mode() == LoginForm.Mode.LOGIN ? "LOG IN" : "CREATE ACCOUNT");
            case SWITCH -> button(chosen, form.mode() == LoginForm.Mode.LOGIN ? "NEW ACCOUNT" : "BACK");
            case QUIT -> button(chosen, "QUIT");
        };
    }

    private static String button(boolean chosen, String label) {
        return chosen ? "> " + label + " <" : label;
    }

    private void renderMessage(Renderer renderer) {
        var message = connection.get() instanceof ConnectionStatus.LoggingIn ? "Logging in..." : form.message();
        if (message.isEmpty()) {
            return;
        }
        renderer.setFont(messageFont);
        renderer.setColor(connection.get() instanceof ConnectionStatus.LoggingIn ? CONNECTED : PROBLEM);
        renderer.renderText(message, getTextCentered(renderer, message), WindowConfig.getWindowHeight() - 56);
    }

    private void renderConnection(Renderer renderer) {
        var status = connection.get();
        renderer.setFont(statusFont);
        renderer.setColor(switch (status) {
            case ConnectionStatus.Connected _, ConnectionStatus.LoggingIn _, ConnectionStatus.LoggedIn _ -> CONNECTED;
            case ConnectionStatus.Rejected _ -> PROBLEM;
            case ConnectionStatus.Connecting _, ConnectionStatus.CheckingCache _, ConnectionStatus.UpdatingCache _,
                 ConnectionStatus.Offline _ -> Color.LIGHT_GRAY;
        });
        var message = status.message();
        renderer.renderText(message, getTextCentered(renderer, message), WindowConfig.getWindowHeight() - 24);
    }

    private int getTextCentered(Renderer renderer, String text) {
        var graphics = renderer.getGraphics2D();
        var fontMetrics = graphics.getFontMetrics();
        var textWidth = fontMetrics.stringWidth(text);
        var screenWidth = WindowConfig.getWindowWidth();

        return (screenWidth - textWidth) / 2;
    }
}
