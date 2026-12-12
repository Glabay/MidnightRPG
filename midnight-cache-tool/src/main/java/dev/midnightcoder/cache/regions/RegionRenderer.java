package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.tiles.TileImages;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Draws a region's maps with their tiles' pictures, the overlays, and what a tool is about to paint.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class RegionRenderer {
    /** Everything one drawing of the canvas needs. */
    record Frame(RegionDraft draft, Viewport view, TileLayer active, Overlays overlays, List<NpcMarker> npcs,
                 List<Cell> preview, Brush brush, Cell hover) {
    }

    private static final Color BACKGROUND = Color.web("#1b1b1f");
    private static final Color BLOCKED = Color.rgb(220, 40, 40, 0.35);
    private static final Color GRID = Color.rgb(0, 0, 0, 0.3);
    private static final double FADED = 0.45;

    private final TileImages images;
    private final Map<Integer, TileDefinition> tilesByColour;

    RegionRenderer(TileImages images, List<TileDefinition> tiles) {
        this.images = images;
        this.tilesByColour = tiles.stream()
            .collect(Collectors.toMap(TileDefinition::argb, Function.identity(), (first, second) -> second));
    }

    /** @return the tile painted on the map there, if it is a known one */
    Optional<TileDefinition> tileAt(MapLayer layer, Cell cell) {
        return layer.contains(cell) ? Optional.ofNullable(tilesByColour.get(layer.get(cell))) : Optional.empty();
    }

    void draw(GraphicsContext g, Frame frame, double width, double height) {
        g.setImageSmoothing(false);
        g.setGlobalAlpha(1);
        g.setFill(BACKGROUND);
        g.fillRect(0, 0, width, height);
        var draft = frame.draft();
        var visible = frame.view().visible(draft.width(), draft.height(), width, height);
        drawLayer(g, frame, visible, TileLayer.GROUND);
        drawLayer(g, frame, visible, TileLayer.OBJECT);
        g.setGlobalAlpha(1);
        if (frame.overlays().blocked()) {
            drawBlocked(g, frame, visible);
        }
        if (frame.overlays().grid()) {
            drawGrid(g, frame.view(), visible);
        }
        drawBorder(g, frame);
        if (frame.overlays().npcs()) {
            frame.npcs().forEach(npc -> drawNpc(g, frame.view(), npc));
        }
        drawArrival(g, frame.view(), draft.arrival());
        drawPreview(g, frame);
        drawHover(g, frame);
    }

    private void drawLayer(GraphicsContext g, Frame frame, Viewport.Visible visible, TileLayer layer) {
        var map = frame.draft().layer(layer);
        var view = frame.view();
        var size = view.tileSize();
        g.setGlobalAlpha(frame.active() == layer ? 1 : FADED);
        for (var y = visible.fromY(); y <= visible.toY(); y++) {
            for (var x = visible.fromX(); x <= visible.toX(); x++) {
                var argb = map.get(new Cell(x, y));
                if (argb == MapLayer.EMPTY) {
                    continue;
                }
                var picture = Optional.ofNullable(tilesByColour.get(argb)).flatMap(images::of);
                if (picture.isPresent()) {
                    g.drawImage(picture.get(), view.screenX(x), view.screenY(y), size, size);
                }
                else {
                    g.setFill(Color.rgb((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF));
                    g.fillRect(view.screenX(x), view.screenY(y), size, size);
                }
            }
        }
    }

    private void drawBlocked(GraphicsContext g, Frame frame, Viewport.Visible visible) {
        var view = frame.view();
        g.setFill(BLOCKED);
        for (var y = visible.fromY(); y <= visible.toY(); y++) {
            for (var x = visible.fromX(); x <= visible.toX(); x++) {
                if (isBlocked(frame.draft(), new Cell(x, y))) {
                    g.fillRect(view.screenX(x), view.screenY(y), view.tileSize(), view.tileSize());
                }
            }
        }
    }

    /** As the server sees it: ground that isn't walkable, or any object on the tile. */
    boolean isBlocked(RegionDraft draft, Cell cell) {
        var walkable = tileAt(draft.layer(TileLayer.GROUND), cell).map(TileDefinition::isWalkable).orElse(false);
        return !walkable || draft.layer(TileLayer.OBJECT).get(cell) != MapLayer.EMPTY;
    }

    private void drawGrid(GraphicsContext g, Viewport view, Viewport.Visible visible) {
        if (view.tileSize() < 8) {
            return;
        }
        g.setStroke(GRID);
        g.setLineWidth(1);
        for (var x = visible.fromX(); x <= visible.toX() + 1; x++) {
            g.strokeLine(view.screenX(x), view.screenY(visible.fromY()), view.screenX(x), view.screenY(visible.toY() + 1));
        }
        for (var y = visible.fromY(); y <= visible.toY() + 1; y++) {
            g.strokeLine(view.screenX(visible.fromX()), view.screenY(y), view.screenX(visible.toX() + 1), view.screenY(y));
        }
    }

    private void drawBorder(GraphicsContext g, Frame frame) {
        var view = frame.view();
        g.setStroke(Color.web("#e0e0e0"));
        g.setLineWidth(2);
        g.strokeRect(view.screenX(0), view.screenY(0), frame.draft().width() * view.tileSize(),
            frame.draft().height() * view.tileSize());
    }

    private void drawNpc(GraphicsContext g, Viewport view, NpcMarker npc) {
        var size = view.tileSize();
        var radius = Math.max(3, size * 0.3);
        var centreX = view.screenX(npc.cell().x()) + size / 2;
        var centreY = view.screenY(npc.cell().y()) + size / 2;
        g.setFill(Color.GOLD);
        g.fillOval(centreX - radius, centreY - radius, radius * 2, radius * 2);
        g.setStroke(Color.BLACK);
        g.setLineWidth(1);
        g.strokeOval(centreX - radius, centreY - radius, radius * 2, radius * 2);
        if (size >= 24) {
            g.setFont(Font.font(11));
            g.setFill(Color.BLACK);
            g.fillText(npc.name(), centreX + radius + 3, centreY + 5);
            g.setFill(Color.WHITE);
            g.fillText(npc.name(), centreX + radius + 2, centreY + 4);
        }
    }

    private void drawArrival(GraphicsContext g, Viewport view, Cell arrival) {
        var size = view.tileSize();
        g.setStroke(Color.LIME);
        g.setLineWidth(Math.max(2, size / 10));
        g.strokeRect(view.screenX(arrival.x()) + 1, view.screenY(arrival.y()) + 1, size - 2, size - 2);
        g.strokeLine(view.screenX(arrival.x()) + size / 2, view.screenY(arrival.y()) + size * 0.2,
            view.screenX(arrival.x()) + size / 2, view.screenY(arrival.y()) + size * 0.8);
    }

    private void drawPreview(GraphicsContext g, Frame frame) {
        if (frame.brush() == null || frame.preview().isEmpty()) {
            return;
        }
        var view = frame.view();
        var size = view.tileSize();
        var picture = brushPicture(frame.brush());
        g.setGlobalAlpha(0.7);
        for (var cell : frame.preview()) {
            if (picture.isPresent()) {
                g.drawImage(picture.get(), view.screenX(cell.x()), view.screenY(cell.y()), size, size);
            }
            else {
                g.setFill(Color.rgb(255, 255, 255, 0.5));
                g.fillRect(view.screenX(cell.x()), view.screenY(cell.y()), size, size);
            }
        }
        g.setGlobalAlpha(1);
    }

    private Optional<Image> brushPicture(Brush brush) {
        return Optional.ofNullable(tilesByColour.get(brush.argb()))
            .filter(tile -> tile.getLayer() == brush.layer())
            .flatMap(images::of);
    }

    private void drawHover(GraphicsContext g, Frame frame) {
        var hover = frame.hover();
        if (hover == null || !frame.draft().layer(TileLayer.GROUND).contains(hover)) {
            return;
        }
        var view = frame.view();
        g.setStroke(Color.WHITE);
        g.setLineWidth(1.5);
        g.strokeRect(view.screenX(hover.x()), view.screenY(hover.y()), view.tileSize(), view.tileSize());
    }
}
