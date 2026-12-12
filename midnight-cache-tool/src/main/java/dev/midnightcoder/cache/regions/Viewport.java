package dev.midnightcoder.cache.regions;

/**
 * Where the region canvas looks: how large a tile is drawn, and where the map's top-left corner sits on screen.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class Viewport {
    /** A tile's size in pixels at 100%. */
    public static final int TILE_PIXELS = 32;
    static final double MIN_ZOOM = 0.125;
    static final double MAX_ZOOM = 4;

    /** The tiles a screen shows, both corners included, kept on the map. */
    public record Visible(int fromX, int fromY, int toX, int toY) {
    }

    private final double minZoom;
    private final double maxZoom;
    private double zoom = 1;
    private double offsetX;
    private double offsetY;

    /** A viewport for one region. */
    public Viewport() {
        this(MIN_ZOOM, MAX_ZOOM);
    }

    /** A viewport zooming between these limits, such as further out for the whole world. */
    public Viewport(double minZoom, double maxZoom) {
        this.minZoom = minZoom;
        this.maxZoom = maxZoom;
    }

    public double zoom() {
        return zoom;
    }

    /** @return a tile's size on screen */
    public double tileSize() {
        return TILE_PIXELS * zoom;
    }

    public double screenX(int tileX) {
        return offsetX + tileX * tileSize();
    }

    public double screenY(int tileY) {
        return offsetY + tileY * tileSize();
    }

    /** @return the tile under a point on screen, which may be off the map */
    public Cell cellAt(double screenX, double screenY) {
        return new Cell((int) Math.floor((screenX - offsetX) / tileSize()), (int) Math.floor((screenY - offsetY) / tileSize()));
    }

    public void panBy(double dx, double dy) {
        offsetX += dx;
        offsetY += dy;
    }

    /** Zooms by the factor, within limits, keeping what is under the point where it is. */
    public void zoomAt(double screenX, double screenY, double factor) {
        var next = Math.clamp(zoom * factor, minZoom, maxZoom);
        var worldX = (screenX - offsetX) / zoom;
        var worldY = (screenY - offsetY) / zoom;
        zoom = next;
        offsetX = screenX - worldX * zoom;
        offsetY = screenY - worldY * zoom;
    }

    /** Zooms and centres so the whole map fits on screen. */
    public void fit(int mapWidth, int mapHeight, double screenWidth, double screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }
        var wanted = Math.min(screenWidth / (mapWidth * TILE_PIXELS), screenHeight / (mapHeight * TILE_PIXELS));
        zoom = Math.clamp(wanted, minZoom, maxZoom);
        offsetX = (screenWidth - mapWidth * tileSize()) / 2;
        offsetY = (screenHeight - mapHeight * tileSize()) / 2;
    }

    /** @return the tiles of a map this size that a screen this size shows */
    public Visible visible(int mapWidth, int mapHeight, double screenWidth, double screenHeight) {
        var topLeft = cellAt(0, 0);
        var bottomRight = cellAt(screenWidth, screenHeight);
        return new Visible(Math.max(0, topLeft.x()), Math.max(0, topLeft.y()),
            Math.min(mapWidth - 1, bottomRight.x()), Math.min(mapHeight - 1, bottomRight.y()));
    }
}
