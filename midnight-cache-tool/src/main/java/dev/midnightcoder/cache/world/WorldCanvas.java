package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.regions.Cell;
import dev.midnightcoder.cache.regions.Viewport;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The world map: drag to move around, use the wheel to zoom, click a region to paint it, or a free cell beside the
 * others to make a region there.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class WorldCanvas extends Pane {
    private static final double ZOOM_STEP = 1.15;
    /** How far the pointer may move with a button down and still count as a click. */
    private static final double CLICK_SLACK = 4;

    private final Canvas canvas = new Canvas();
    private final WorldRenderer renderer;
    private final Viewport view = new Viewport(1.0 / 128, 2);

    private WorldState world;
    private Cell hoverSlot;
    private boolean showEdges = true;
    private boolean fitted;
    private double pressX;
    private double pressY;
    private double lastX;
    private double lastY;
    private boolean moved;

    private Consumer<RegionDefinition> onOpen = _ -> {
    };
    private Consumer<Cell> onCreate = _ -> {
    };
    private BiConsumer<Cell, Cell> onHover = (_, _) -> {
    };

    WorldCanvas(WorldRenderer renderer, WorldState world) {
        this.renderer = renderer;
        this.world = world;
        getChildren().add(canvas);
        setMinSize(0, 0);
        canvas.setOnMousePressed(this::pressed);
        canvas.setOnMouseDragged(this::dragged);
        canvas.setOnMouseReleased(this::released);
        canvas.setOnMouseMoved(event -> hovered(event.getX(), event.getY()));
        canvas.setOnMouseExited(_ -> {
            hoverSlot = null;
            redraw();
        });
        canvas.setOnScroll(this::scrolled);
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        if (!fitted && getWidth() > 0 && getHeight() > 0) {
            fitted = true;
            fit();
        }
        redraw();
    }

    void setWorld(WorldState world) {
        this.world = world;
        redraw();
    }

    void fit() {
        var layout = world.layout();
        view.fit(layout.columns() * WorldRenderer.SLOT_WIDTH, layout.rows() * WorldRenderer.SLOT_HEIGHT, getWidth(), getHeight());
        redraw();
    }

    void setShowEdges(boolean showEdges) {
        this.showEdges = showEdges;
        redraw();
    }

    void setOnOpen(Consumer<RegionDefinition> onOpen) {
        this.onOpen = onOpen;
    }

    void setOnCreate(Consumer<Cell> onCreate) {
        this.onCreate = onCreate;
    }

    /** Told the slot and the world tile under the pointer, or nulls when it leaves. */
    void setOnHover(BiConsumer<Cell, Cell> onHover) {
        this.onHover = onHover;
    }

    double zoom() {
        return view.zoom();
    }

    void redraw() {
        var frame = new WorldRenderer.Frame(world, view, hoverSlot, showEdges, canvas.getWidth(), canvas.getHeight());
        renderer.draw(canvas.getGraphicsContext2D(), frame);
    }

    private void pressed(MouseEvent event) {
        pressX = lastX = event.getX();
        pressY = lastY = event.getY();
        moved = false;
    }

    private void dragged(MouseEvent event) {
        moved |= Math.hypot(event.getX() - pressX, event.getY() - pressY) > CLICK_SLACK;
        view.panBy(event.getX() - lastX, event.getY() - lastY);
        lastX = event.getX();
        lastY = event.getY();
        hovered(event.getX(), event.getY());
    }

    private void released(MouseEvent event) {
        if (moved || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        var slot = slotAt(event.getX(), event.getY());
        var region = world.layout().at(slot);
        if (region.isPresent()) {
            onOpen.accept(region.get().region());
        }
        else {
            world.layout().gridCell(slot).ifPresent(onCreate);
        }
    }

    private void scrolled(ScrollEvent event) {
        if (event.getDeltaY() != 0) {
            view.zoomAt(event.getX(), event.getY(), event.getDeltaY() > 0 ? ZOOM_STEP : 1 / ZOOM_STEP);
            hovered(event.getX(), event.getY());
        }
    }

    private void hovered(double x, double y) {
        hoverSlot = slotAt(x, y);
        onHover.accept(hoverSlot, view.cellAt(x, y));
        redraw();
    }

    private Cell slotAt(double x, double y) {
        var tile = view.cellAt(x, y);
        return new Cell(Math.floorDiv(tile.x(), WorldRenderer.SLOT_WIDTH), Math.floorDiv(tile.y(), WorldRenderer.SLOT_HEIGHT));
    }
}
