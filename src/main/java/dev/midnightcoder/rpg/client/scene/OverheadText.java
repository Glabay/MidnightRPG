package dev.midnightcoder.rpg.client.scene;

import java.util.Optional;

/**
 * What a player said aloud, shown over their head for a few seconds.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class OverheadText {
    /** Five seconds of updates. */
    static final int SHOWN_UPDATES = 300;

    private String text;
    private int updatesLeft;

    /** Shows the text, in place of anything said before. */
    public void say(String text) {
        this.text = text;
        updatesLeft = SHOWN_UPDATES;
    }

    public void update() {
        if (updatesLeft > 0) {
            updatesLeft--;
        }
    }

    /** @return what is shown now, if anything */
    public Optional<String> text() {
        return updatesLeft > 0 ? Optional.of(text) : Optional.empty();
    }
}
