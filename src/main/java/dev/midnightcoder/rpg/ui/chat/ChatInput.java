package dev.midnightcoder.rpg.ui.chat;

import dev.midnightcoder.shared.chat.ChatText;

import java.util.Optional;

/**
 * The line the player is typing into the chat box, kept within {@link ChatText#MAX_CHARS} characters.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ChatInput {
    private final StringBuilder text = new StringBuilder();

    public String text() {
        return text.toString();
    }

    /** Adds what was typed, as far as the line has room. */
    public void type(String typed) {
        typed.codePoints().forEach(point -> {
            if (text.codePointCount(0, text.length()) < ChatText.MAX_CHARS) {
                text.appendCodePoint(point);
            }
        });
    }

    public void backspace() {
        if (!text.isEmpty()) {
            text.setLength(text.offsetByCodePoints(text.length(), -1));
        }
    }

    public void clear() {
        text.setLength(0);
    }

    /** @return the line to send, cleaned, emptying it; empty when there's nothing worth sending */
    public Optional<String> submit() {
        var line = ChatText.clean(text.toString());
        clear();
        return line;
    }
}
