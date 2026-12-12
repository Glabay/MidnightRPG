package dev.midnightcoder.shared.chat;

import java.util.Optional;

/**
 * What a chat message may be: plain text of at most {@link #MAX_CHARS} characters, with nothing that controls how
 * text is shown. The game keeps what is typed within it, and the server refuses anything else.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ChatText {
    public static final int MAX_CHARS = 80;
    /** The most a message can take in UTF-8. */
    public static final int MAX_BYTES = MAX_CHARS * 4;

    private ChatText() {
    }

    /**
     * @return the message without control characters and the spaces around it; empty when nothing is left, or when
     * it is longer than {@link #MAX_CHARS}
     */
    public static Optional<String> clean(String text) {
        var kept = new StringBuilder(text.length());
        text.codePoints().filter(point -> !Character.isISOControl(point) && Character.getType(point) != Character.FORMAT)
            .forEach(kept::appendCodePoint);
        var cleaned = kept.toString().strip();
        if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length()) > MAX_CHARS) {
            return Optional.empty();
        }
        return Optional.of(cleaned);
    }
}
