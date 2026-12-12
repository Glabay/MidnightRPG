package dev.midnightcoder.cache.model;

import java.io.Serializable;
import java.util.HexFormat;
import java.util.Optional;

/**
 * One kind of tile a region's maps are painted with. Each pixel of a map is a tile, told apart by its colour.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public class TileDefinition implements Serializable {
    private static final int OPAQUE = 0xFF000000;

    private final int id;

    private String name = "New tile";
    /** The colour the tile is painted with on its map, as #RRGGBB. Every tile has its own. */
    private String colorHex = "#000000";
    private TileLayer layer = TileLayer.GROUND;
    /** Whether players can walk on a ground tile. An object's tile is blocked by the object itself. */
    private boolean walkable = true;
    /** The picture of a ground tile. */
    private int textureId = -1;
    /** The object an object tile places. */
    private int objectId = -1;

    public TileDefinition(int id) {
        this.id = id;
    }

    /** @return the opaque ARGB colour for #RRGGBB, or nothing when it isn't one */
    public static Optional<Integer> argbOf(String colorHex) {
        var hex = colorHex == null ? "" : colorHex.strip();
        if (!hex.matches("#[0-9a-fA-F]{6}")) {
            return Optional.empty();
        }
        return Optional.of(OPAQUE | HexFormat.fromHexDigits(hex.substring(1)));
    }

    /** @return the colour as #RRGGBB, ignoring its alpha */
    public static String hexOf(int argb) {
        return "#" + HexFormat.of().withUpperCase().toHexDigits(argb).substring(2);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getColorHex() {
        return colorHex;
    }

    /** Keeps the colour only when it is #RRGGBB, stored in upper case. */
    public void setColorHex(String colorHex) {
        argbOf(colorHex).ifPresent(argb -> this.colorHex = hexOf(argb));
    }

    /** @return the colour as the opaque ARGB a map's pixel holds */
    public int argb() {
        return argbOf(colorHex).orElseThrow();
    }

    public TileLayer getLayer() {
        return layer;
    }

    public void setLayer(TileLayer layer) {
        this.layer = layer;
    }

    public boolean isWalkable() {
        return walkable;
    }

    public void setWalkable(boolean walkable) {
        this.walkable = walkable;
    }

    public int getTextureId() {
        return textureId;
    }

    public void setTextureId(int textureId) {
        this.textureId = textureId;
    }

    public int getObjectId() {
        return objectId;
    }

    public void setObjectId(int objectId) {
        this.objectId = objectId;
    }
}
