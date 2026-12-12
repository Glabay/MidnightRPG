package dev.midnightcoder.rpg.scene.login;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class LoginFormTest {
    private final LoginForm form = new LoginForm();

    @Test
    @DisplayName("typing a name, Enter, a password and Enter logs in")
    void login() {
        form.type("Zezima");
        assertEquals(Optional.empty(), form.enter());
        form.type("hunter22");
        assertEquals("********", form.maskedPassword());
        assertEquals(Optional.of(new LoginForm.Action.Login("Zezima", "hunter22")), form.enter());
    }

    @Test
    @DisplayName("usernames take only letters, numbers, spaces and underscores, up to 12")
    void usernameCharacters() {
        form.type("Zé_zima! 1234567890");
        assertEquals("Z_zima 12345", form.username());
        form.backspace();
        assertEquals("Z_zima 1234", form.username());
    }

    @Test
    @DisplayName("a new account needs the password typed twice the same")
    void register() {
        form.down();
        form.down();
        form.down();
        assertEquals(LoginForm.Row.SWITCH, form.focused());
        form.enter();
        assertEquals(LoginForm.Mode.REGISTER, form.mode());
        form.type("Woox");
        form.enter();
        form.type("password1");
        form.enter();
        form.type("password2");
        assertEquals(Optional.empty(), form.enter());
        assertEquals("The passwords don't match.", form.message());
        assertEquals(LoginForm.Row.CONFIRM, form.focused());
        form.type("password1");
        assertEquals(Optional.of(new LoginForm.Action.Register("Woox", "password1")), form.enter());
    }

    @Test
    @DisplayName("an empty name or password is asked for before anything is sent")
    void empty() {
        form.down();
        assertEquals(Optional.empty(), form.enter());
        assertEquals(LoginForm.Row.USERNAME, form.focused());
        assertFalse(form.message().isEmpty());
    }

    @Test
    @DisplayName("a refusal is shown and the password cleared for another try")
    void refused() {
        form.type("Zezima");
        form.enter();
        form.type("wrong");
        form.enter();
        form.refused("Invalid username or password.");
        assertEquals("Invalid username or password.", form.message());
        assertEquals("", form.maskedPassword());
        assertEquals(LoginForm.Row.PASSWORD, form.focused());
        assertEquals("Zezima", form.username());
    }

    @Test
    @DisplayName("up and down wrap around, Escape leaves registration, and Quit quits")
    void navigation() {
        form.up();
        assertEquals(LoginForm.Row.QUIT, form.focused());
        assertEquals(Optional.of(new LoginForm.Action.Quit()), form.enter());
        form.up();
        form.enter();
        assertEquals(LoginForm.Mode.REGISTER, form.mode());
        form.escape();
        assertEquals(LoginForm.Mode.LOGIN, form.mode());
    }

    @Test
    @DisplayName("an action's description leaves out the password")
    void hidden() {
        assertTrue(new LoginForm.Action.Login("a", "hunter22").toString().contains("a"));
        assertFalse(new LoginForm.Action.Login("a", "hunter22").toString().contains("hunter22"));
        assertFalse(new LoginForm.Action.Register("a", "hunter22").toString().contains("hunter22"));
    }
}
