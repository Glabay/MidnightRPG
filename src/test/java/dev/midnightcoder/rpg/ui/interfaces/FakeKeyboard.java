package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;

import java.util.HashSet;
import java.util.Set;

/**
 * A keyboard for tests that reports one update's typing and key presses.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class FakeKeyboard implements KeyboardInputManager {
    private String typed = "";
    private final Set<Integer> pressed = new HashSet<>();

    /** Types the text and presses the keys, all in the next update. */
    void press(String text, int... keys) {
        typed = text;
        for (var key : keys) {
            pressed.add(key);
        }
    }

    void clear() {
        typed = "";
        pressed.clear();
    }

    @Override
    public boolean isKeyPressed(int keyCode) {
        return pressed.contains(keyCode);
    }

    @Override
    public boolean isKeyReleased(int keyCode) {
        return false;
    }

    @Override
    public boolean isKeyHeld(int keyCode) {
        return pressed.contains(keyCode);
    }

    @Override
    public boolean noKeysHeld() {
        return pressed.isEmpty();
    }

    @Override
    public String typedText() {
        return typed;
    }

    @Override
    public void update() {
    }
}
