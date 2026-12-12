package dev.midnightcoder.rpg.ui.social;

/**
 * Which rows of a list show when only some fit, and where the scroll bar's thumb sits on its track.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ScrollWindow {
    /** Where the thumb is drawn, in pixels from the top of the track. */
    public record Thumb(int top, int height) {
    }

    private final int visibleRows;
    private int rows;
    private int first;

    public ScrollWindow(int visibleRows) {
        this.visibleRows = visibleRows;
    }

    /** The list now has this many rows; the window stays where it was as far as it can. */
    public void setRows(int rows) {
        this.rows = rows;
        first = clamp(first);
    }

    /** @return the index of the first row showing */
    public int first() {
        return first;
    }

    public int visibleRows() {
        return visibleRows;
    }

    /** Moves the window down by that many rows, or up for fewer than none. */
    public void scrollBy(int rows) {
        first = clamp(first + rows);
    }

    /** @return the thumb on a track of that height; it fills the track when every row shows */
    public Thumb thumb(int trackHeight) {
        if (rows <= visibleRows) {
            return new Thumb(0, trackHeight);
        }
        var height = Math.max(12, trackHeight * visibleRows / rows);
        var top = (trackHeight - height) * first / (rows - visibleRows);
        return new Thumb(top, height);
    }

    /** Moves the window so the thumb's top is as near that point on the track as it can be. */
    public void dragThumbTo(int top, int trackHeight) {
        var thumb = thumb(trackHeight);
        var room = trackHeight - thumb.height();
        if (room <= 0) {
            return;
        }
        first = clamp(Math.round((float) Math.clamp(top, 0, room) * (rows - visibleRows) / room));
    }

    private int clamp(int first) {
        return Math.clamp(first, 0, Math.max(0, rows - visibleRows));
    }
}
