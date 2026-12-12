package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.regions.Cell;
import dev.midnightcoder.cache.regions.MapLayer;
import dev.midnightcoder.cache.regions.RegionDraft;
import dev.midnightcoder.cache.regions.RegionPlanner;
import dev.midnightcoder.cache.regions.Viewport;
import dev.midnightcoder.cache.tiles.TileImages;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Draws the world: each region in its slot, as its small picture when zoomed out and tile by tile when close, with
 * names and the edges that don't line up.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class WorldRenderer {
    /** What one drawing needs besides the world itself. */
    record Frame(WorldState world, Viewport view, Cell hoverSlot, boolean showEdges, double width, double height) {
    }

    static final int SLOT_WIDTH = RegionPlanner.WIDTH;
    static final int SLOT_HEIGHT = RegionPlanner.HEIGHT;
    /** From this many pixels a tile, tiles are drawn with their pictures. */
    private static final double DETAIL_FROM = 12;
    private static final Color BACKGROUND = Color.web("#14161c");
    private static final Color MISMATCH = Color.web("#ff3b3b");

    private final TileImages images;
    private final Map<Integer, TileDefinition> tilesByColour;

    WorldRenderer(TileImages images, List<TileDefinition> tiles) {
        this.images = images;
        this.tilesByColour = tiles.stream()
            .collect(Collectors.toMap(TileDefinition::argb, Function.identity(), (first, second) -> second));
    }

    void draw(GraphicsContext g, Frame frame) {
        g.setImageSmoothing(false);
        g.setGlobalAlpha(1);
        g.setFill(BACKGROUND);
        g.fillRect(0, 0, frame.width(), frame.height());
        drawFreeSlot(g, frame);
        for (var placement : frame.world().layout().placements()) {
            drawRegion(g, frame, placement);
        }
        if (frame.showEdges()) {
            frame.world().mismatches().forEach(mismatch -> drawMismatch(g, frame, mismatch));
        }
        for (var placement : frame.world().layout().placements()) {
            drawName(g, frame, placement);
        }
    }

    private void drawRegion(GraphicsContext g, Frame frame, WorldLayout.Placement placement) {
        var view = frame.view();
        var x = view.screenX(placement.slot().x() * SLOT_WIDTH);
        var y = view.screenY(placement.slot().y() * SLOT_HEIGHT);
        var width = SLOT_WIDTH * view.tileSize();
        var height = SLOT_HEIGHT * view.tileSize();
        if (x > frame.width() || y > frame.height() || x + width < 0 || y + height < 0) {
            return;
        }
        var draft = frame.world().drafts().get(placement.region().getId());
        if (draft == null) {
            g.setFill(Color.web("#4a1d1d"));
            g.fillRect(x, y, width, height);
        }
        else if (view.tileSize() >= DETAIL_FROM) {
            drawTiles(g, frame, placement.slot(), draft);
        }
        else {
            var overview = frame.world().overviews().get(placement.region().getId());
            g.drawImage(overview, x, y, draft.width() * view.tileSize(), draft.height() * view.tileSize());
        }
        var hovered = placement.slot().equals(frame.hoverSlot());
        g.setStroke(hovered ? Color.GOLD : Color.web("#d0d0d0", 0.8));
        g.setLineWidth(hovered ? 3 : 1.5);
        g.strokeRect(x, y, width, height);
    }

    private void drawTiles(GraphicsContext g, Frame frame, Cell slot, RegionDraft draft) {
        var view = frame.view();
        var originX = slot.x() * SLOT_WIDTH;
        var originY = slot.y() * SLOT_HEIGHT;
        var visible = view.visible(Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2, frame.width(), frame.height());
        var fromX = Math.max(0, visible.fromX() - originX);
        var fromY = Math.max(0, visible.fromY() - originY);
        var toX = Math.min(draft.width() - 1, visible.toX() - originX);
        var toY = Math.min(draft.height() - 1, visible.toY() - originY);
        var size = view.tileSize();
        for (var y = fromY; y <= toY; y++) {
            for (var x = fromX; x <= toX; x++) {
                var cell = new Cell(x, y);
                var screenX = view.screenX(originX + x);
                var screenY = view.screenY(originY + y);
                drawTile(g, draft.layer(TileLayer.GROUND).get(cell), screenX, screenY, size);
                var object = draft.layer(TileLayer.OBJECT).get(cell);
                if (object != MapLayer.EMPTY) {
                    drawTile(g, object, screenX, screenY, size);
                }
            }
        }
    }

    private void drawTile(GraphicsContext g, int argb, double x, double y, double size) {
        var picture = Optional.ofNullable(tilesByColour.get(argb)).flatMap(images::of);
        if (picture.isPresent()) {
            g.drawImage(picture.get(), x, y, size, size);
            return;
        }
        g.setFill(Color.rgb((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF));
        g.fillRect(x, y, size, size);
    }

    private void drawFreeSlot(GraphicsContext g, Frame frame) {
        var slot = frame.hoverSlot();
        var layout = frame.world().layout();
        if (slot == null || layout.at(slot).isPresent()) {
            return;
        }
        layout.gridCell(slot).ifPresent(grid -> {
            var view = frame.view();
            var x = view.screenX(slot.x() * SLOT_WIDTH);
            var y = view.screenY(slot.y() * SLOT_HEIGHT);
            g.setFill(Color.web("#ffffff", 0.06));
            g.fillRect(x, y, SLOT_WIDTH * view.tileSize(), SLOT_HEIGHT * view.tileSize());
            g.setStroke(Color.web("#ffffff", 0.5));
            g.setLineWidth(1.5);
            g.setLineDashes(8, 6);
            g.strokeRect(x, y, SLOT_WIDTH * view.tileSize(), SLOT_HEIGHT * view.tileSize());
            g.setLineDashes();
            label(g, "Click to make a region at %d, %d".formatted(grid.x(), grid.y()), null,
                x + SLOT_WIDTH * view.tileSize() / 2, y + SLOT_HEIGHT * view.tileSize() / 2, view);
        });
    }

    private void drawMismatch(GraphicsContext g, Frame frame, EdgeCheck.Mismatch mismatch) {
        var view = frame.view();
        var slot = frame.world().layout().placements().stream()
            .filter(placement -> placement.region() == mismatch.region()).findFirst().orElseThrow().slot();
        var size = view.tileSize();
        g.setStroke(MISMATCH);
        g.setLineWidth(Math.max(3, size / 3));
        for (var along : mismatch.along()) {
            if (mismatch.side() == EdgeCheck.Side.EAST) {
                var edgeX = view.screenX((slot.x() + 1) * SLOT_WIDTH);
                var top = view.screenY(slot.y() * SLOT_HEIGHT + along);
                g.strokeLine(edgeX, top, edgeX, top + size);
            }
            else {
                var edgeY = view.screenY((slot.y() + 1) * SLOT_HEIGHT);
                var left = view.screenX(slot.x() * SLOT_WIDTH + along);
                g.strokeLine(left, edgeY, left + size, edgeY);
            }
        }
    }

    private void drawName(GraphicsContext g, Frame frame, WorldLayout.Placement placement) {
        var view = frame.view();
        var region = placement.region();
        var where = region.isConnected() ? "%d, %d".formatted(region.getGridX(), region.getGridY()) : "not connected";
        label(g, region.getName(), "Region %d  ·  %s".formatted(region.getId(), where),
            view.screenX(placement.slot().x() * SLOT_WIDTH) + SLOT_WIDTH * view.tileSize() / 2,
            view.screenY(placement.slot().y() * SLOT_HEIGHT) + SLOT_HEIGHT * view.tileSize() / 2, view);
    }

    private void label(GraphicsContext g, String title, String detail, double centreX, double centreY, Viewport view) {
        var size = Math.clamp(SLOT_WIDTH * view.tileSize() / 12, 11, 36);
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFont(Font.font("System", FontWeight.BOLD, size));
        outlined(g, title, centreX, centreY);
        if (detail != null) {
            g.setFont(Font.font("System", size * 0.55));
            outlined(g, detail, centreX, centreY + size);
        }
    }

    private static void outlined(GraphicsContext g, String text, double x, double y) {
        g.setFill(Color.BLACK);
        g.fillText(text, x + 1.5, y + 1.5);
        g.setFill(Color.WHITE);
        g.fillText(text, x, y);
    }
}
