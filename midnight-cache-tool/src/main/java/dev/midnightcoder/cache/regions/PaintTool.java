package dev.midnightcoder.cache.regions;

import javafx.scene.input.KeyCode;

/**
 * What a left click on the region canvas does.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public enum PaintTool {
    PENCIL("Pencil", KeyCode.B, "Paints the tiles you drag over"),
    FILL("Fill", KeyCode.G, "Paints the tile and every tile like it joined to it"),
    RECTANGLE("Rectangle", KeyCode.R, "Drag from one corner to the other to paint a filled rectangle"),
    LINE("Line", KeyCode.L, "Drag from one end to the other to paint a straight line"),
    PICK("Pick tile", KeyCode.I, "Takes the tile you click as the one to paint with (a right click does this with any tool)"),
    ARRIVAL("Arrival tile", KeyCode.A, "Sets where players arrive when brought here other than by walking");

    private final String label;
    private final KeyCode key;
    private final String help;

    PaintTool(String label, KeyCode key, String help) {
        this.label = label;
        this.key = key;
        this.help = help;
    }

    public String label() {
        return label;
    }

    public KeyCode key() {
        return key;
    }

    public String help() {
        return help + " (" + key.getName() + ")";
    }
}
