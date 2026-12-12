package dev.midnightcoder.rpg.scene.login;

import java.util.List;
import java.util.Optional;

/**
 * What the login screen holds and how it answers the keyboard: the fields, which row is chosen, and what the player
 * asked for. Checks only what the server can't help with, such as passwords that don't match; the server checks
 * the rest.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class LoginForm {
    public static final int MAX_USERNAME_LENGTH = 12;
    public static final int MAX_PASSWORD_LENGTH = 64;

    public enum Mode { LOGIN, REGISTER }

    public enum Row { USERNAME, PASSWORD, CONFIRM, SUBMIT, SWITCH, QUIT }

    public sealed interface Action {
        record Login(String username, String password) implements Action {
            @Override
            public String toString() {
                return "Login[username=%s]".formatted(username);
            }
        }

        record Register(String username, String password) implements Action {
            @Override
            public String toString() {
                return "Register[username=%s]".formatted(username);
            }
        }

        record Quit() implements Action {
        }
    }

    private Mode mode = Mode.LOGIN;
    private int focus;
    private final StringBuilder username = new StringBuilder();
    private final StringBuilder password = new StringBuilder();
    private final StringBuilder confirm = new StringBuilder();
    private String message = "";

    public Mode mode() {
        return mode;
    }

    public List<Row> rows() {
        return mode == Mode.LOGIN
            ? List.of(Row.USERNAME, Row.PASSWORD, Row.SUBMIT, Row.SWITCH, Row.QUIT)
            : List.of(Row.USERNAME, Row.PASSWORD, Row.CONFIRM, Row.SUBMIT, Row.SWITCH, Row.QUIT);
    }

    public Row focused() {
        return rows().get(focus);
    }

    public String username() {
        return username.toString();
    }

    /** @return the password as the screen shows it */
    public String maskedPassword() {
        return "*".repeat(password.length());
    }

    public String maskedConfirm() {
        return "*".repeat(confirm.length());
    }

    /** @return what to tell the player, such as why the server refused them; empty for nothing */
    public String message() {
        return message;
    }

    public void up() {
        focus = (focus + rows().size() - 1) % rows().size();
    }

    public void down() {
        focus = (focus + 1) % rows().size();
    }

    /** Adds typed text to the chosen field; usernames take only the characters the server allows. */
    public void type(String text) {
        switch (focused()) {
            case USERNAME -> text.chars()
                .filter(c -> Character.isLetterOrDigit(c) && c < 128 || c == ' ' || c == '_')
                .forEach(c -> append(username, (char) c, MAX_USERNAME_LENGTH));
            case PASSWORD -> text.chars().forEach(c -> append(password, (char) c, MAX_PASSWORD_LENGTH));
            case CONFIRM -> text.chars().forEach(c -> append(confirm, (char) c, MAX_PASSWORD_LENGTH));
            case SUBMIT, SWITCH, QUIT -> { }
        }
    }

    private static void append(StringBuilder field, char c, int max) {
        if (field.length() < max) {
            field.append(c);
        }
    }

    public void backspace() {
        var field = switch (focused()) {
            case USERNAME -> username;
            case PASSWORD -> password;
            case CONFIRM -> confirm;
            case SUBMIT, SWITCH, QUIT -> null;
        };
        if (field != null && !field.isEmpty()) {
            field.setLength(field.length() - 1);
        }
    }

    /** Enter moves on from a field, and the last field submits, as the button does. */
    public Optional<Action> enter() {
        return switch (focused()) {
            case USERNAME -> next();
            case PASSWORD -> mode == Mode.LOGIN ? submit() : next();
            case CONFIRM, SUBMIT -> submit();
            case SWITCH -> {
                switchMode(mode == Mode.LOGIN ? Mode.REGISTER : Mode.LOGIN);
                yield Optional.empty();
            }
            case QUIT -> Optional.of(new Action.Quit());
        };
    }

    /** Escape leaves the registration form. */
    public void escape() {
        if (mode == Mode.REGISTER) {
            switchMode(Mode.LOGIN);
        }
    }

    /** Shows why the server refused the login, and clears the passwords for another try. */
    public void refused(String reason) {
        message = reason;
        password.setLength(0);
        confirm.setLength(0);
        focus = rows().indexOf(username.isEmpty() ? Row.USERNAME : Row.PASSWORD);
    }

    public void tell(String message) {
        this.message = message;
    }

    private Optional<Action> next() {
        down();
        return Optional.empty();
    }

    private Optional<Action> submit() {
        if (username.toString().isBlank()) {
            return problem("Please enter your username.", Row.USERNAME);
        }
        if (password.isEmpty()) {
            return problem("Please enter your password.", Row.PASSWORD);
        }
        if (mode == Mode.LOGIN) {
            message = "";
            return Optional.of(new Action.Login(username.toString(), password.toString()));
        }
        if (!password.toString().contentEquals(confirm)) {
            confirm.setLength(0);
            return problem("The passwords don't match.", Row.CONFIRM);
        }
        message = "";
        return Optional.of(new Action.Register(username.toString(), password.toString()));
    }

    private Optional<Action> problem(String text, Row row) {
        message = text;
        focus = rows().indexOf(row);
        return Optional.empty();
    }

    private void switchMode(Mode next) {
        mode = next;
        password.setLength(0);
        confirm.setLength(0);
        message = "";
        focus = 0;
    }
}
