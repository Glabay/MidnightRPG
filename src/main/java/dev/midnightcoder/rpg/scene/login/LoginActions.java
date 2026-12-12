package dev.midnightcoder.rpg.scene.login;

/**
 * What the login screen asks the game to do.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public interface LoginActions {

    void login(String username, String password);

    void register(String username, String password);

    void quit();
}
