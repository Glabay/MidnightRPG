package dev.midnightcoder.rpg.ui.chat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The lines the chat box has to show, each in its channel, newest last. Only the newest {@link #KEPT} are kept.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ChatLog {
    static final int KEPT = 100;

    /** What a line is, and the tabs the chat box shows; {@link #ALL} shows every line. */
    public enum Channel {
        ALL("All"), PUBLIC("Public"), PRIVATE("Private"), SYSTEM("System");

        private final String title;

        Channel(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    public record Line(Channel channel, String text) {
    }

    private final Deque<Line> lines = new ArrayDeque<>();

    /** Adds a line to its channel, which is never {@link Channel#ALL}. */
    public void add(Channel channel, String text) {
        if (channel == Channel.ALL) {
            throw new IllegalArgumentException("A line belongs to a channel of its own");
        }
        lines.addLast(new Line(channel, text));
        while (lines.size() > KEPT) {
            lines.removeFirst();
        }
    }

    /** @return the newest lines the tab shows, at most {@code count}, oldest first */
    public List<Line> newest(Channel shown, int count) {
        var found = new ArrayList<Line>();
        var newestFirst = lines.descendingIterator();
        while (newestFirst.hasNext() && found.size() < count) {
            var line = newestFirst.next();
            if (shown == Channel.ALL || line.channel() == shown) {
                found.addFirst(line);
            }
        }
        return found;
    }
}
