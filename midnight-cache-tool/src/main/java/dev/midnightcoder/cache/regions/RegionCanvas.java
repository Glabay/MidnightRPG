package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.tiles.TileImages;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Shows a region's maps and paints them. A left click uses the chosen tool, a right click picks the tile under the
 * pointer, the wheel zooms, and dragging with the middle button, or with Space held, moves around.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class RegionCanvas extends Pane {
    private static final double ZOOM_STEP = 1.15;

    private final Canvas canvas = new Canvas();
    private final RegionDraft draft;
    private final RegionRenderer renderer;
    private final List<NpcMarker> npcs;
    private final EditHistory history = new EditHistory();
    private final Viewport view = new Viewport();

    private PaintTool tool = PaintTool.PENCIL;
    private TileLayer layer = TileLayer.GROUND;
    private Brush brush;
    private Overlays overlays = Overlays.DEFAULT;
    private Cell hover;
    private Cell anchor;
    private Cell last;
    private Stroke stroke;
    private List<Cell> preview = List.of();
    private boolean panKeyDown;
    private boolean panning;
    private double panFromX;
    private double panFromY;
    private boolean fitted;

    private Consumer<Brush> onPick = _ -> {
    };
    private Consumer<Cell> onHover = _ -> {
    };
    private Runnable onEdit = () -> {
    };

    public RegionCanvas(RegionDraft draft, TileImages images, List<TileDefinition> tiles, List<NpcMarker> npcs) {
        this.draft = draft;
        this.renderer = new RegionRenderer(images, tiles);
        this.npcs = List.copyOf(npcs);
        getChildren().add(canvas);
        setFocusTraversable(true);
        setMinSize(0, 0);
        canvas.setOnMousePressed(this::pressed);
        canvas.setOnMouseDragged(this::dragged);
        canvas.setOnMouseReleased(this::released);
        canvas.setOnMouseMoved(event -> hovered(view.cellAt(event.getX(), event.getY())));
        canvas.setOnMouseExited(_ -> hovered(null));
        canvas.setOnScroll(this::scrolled);
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        if (!fitted && getWidth() > 0 && getHeight() > 0) {
            fitted = true;
            view.fit(draft.width(), draft.height(), getWidth(), getHeight());
        }
        redraw();
    }

    public void redraw() {
        var frame = new RegionRenderer.Frame(draft, view, layer, overlays, npcs, preview, brush, hover);
        renderer.draw(canvas.getGraphicsContext2D(), frame, canvas.getWidth(), canvas.getHeight());
    }

    /** Zooms and centres so the whole region shows. */
    public void fit() {
        view.fit(draft.width(), draft.height(), getWidth(), getHeight());
        redraw();
    }

    public void setTool(PaintTool tool) {
        this.tool = tool;
        preview = List.of();
        redraw();
    }

    /** Paints with the brush from now on, on its layer. */
    public void setBrush(Brush brush) {
        this.brush = brush;
        this.layer = brush.layer();
        redraw();
    }

    /** Paints on the layer, dropping the brush if it belongs to the other one. */
    public void setLayer(TileLayer layer) {
        this.layer = layer;
        if (brush != null && brush.layer() != layer) {
            brush = null;
        }
        redraw();
    }

    public void setOverlays(Overlays overlays) {
        this.overlays = overlays;
        redraw();
    }

    public Overlays overlays() {
        return overlays;
    }

    /** Space held makes a left drag move around instead of painting. */
    public void setPanKeyDown(boolean down) {
        panKeyDown = down;
    }

    public void undo() {
        if (history.undo()) {
            edited();
        }
    }

    public void redo() {
        if (history.redo()) {
            edited();
        }
    }

    public void setOnPick(Consumer<Brush> onPick) {
        this.onPick = onPick;
    }

    public void setOnHover(Consumer<Cell> onHover) {
        this.onHover = onHover;
    }

    public void setOnEdit(Runnable onEdit) {
        this.onEdit = onEdit;
    }

    /** @return the tile painted on the layer there, if any */
    public Optional<TileDefinition> tileAt(TileLayer layer, Cell cell) {
        return renderer.tileAt(draft.layer(layer), cell);
    }

    public double zoom() {
        return view.zoom();
    }

    private void pressed(MouseEvent event) {
        requestFocus();
        var cell = view.cellAt(event.getX(), event.getY());
        if (event.getButton() == MouseButton.MIDDLE || (event.getButton() == MouseButton.PRIMARY && panKeyDown)) {
            panning = true;
            panFromX = event.getX();
            panFromY = event.getY();
            return;
        }
        if (event.getButton() == MouseButton.SECONDARY) {
            pick(cell);
            return;
        }
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        last = cell;
        switch (tool) {
            case PENCIL -> {
                stroke = canPaint() ? new Stroke(draft.layer(layer)) : null;
                paintTo(cell);
            }
            case FILL -> commit(Shapes.fill(draft.layer(layer), cell));
            case RECTANGLE, LINE -> {
                anchor = cell;
                preview = shape(cell);
                redraw();
            }
            case PICK -> pick(cell);
            case ARRIVAL -> moveArrival(cell);
        }
    }

    private void dragged(MouseEvent event) {
        var cell = view.cellAt(event.getX(), event.getY());
        if (panning) {
            view.panBy(event.getX() - panFromX, event.getY() - panFromY);
            panFromX = event.getX();
            panFromY = event.getY();
            redraw();
            return;
        }
        if (!event.isPrimaryButtonDown()) {
            return;
        }
        switch (tool) {
            case PENCIL -> paintTo(cell);
            case RECTANGLE, LINE -> {
                preview = anchor == null ? List.of() : shape(cell);
                redraw();
            }
            case PICK -> pick(cell);
            case ARRIVAL -> moveArrival(cell);
            case FILL -> {
            }
        }
        hovered(cell);
    }

    private void released(MouseEvent event) {
        if (panning) {
            panning = false;
            return;
        }
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (stroke != null) {
            history.record(stroke);
            stroke = null;
        }
        if (anchor != null) {
            var cells = preview;
            anchor = null;
            preview = List.of();
            commit(cells);
        }
    }

    private void scrolled(ScrollEvent event) {
        if (event.getDeltaY() == 0) {
            return;
        }
        view.zoomAt(event.getX(), event.getY(), event.getDeltaY() > 0 ? ZOOM_STEP : 1 / ZOOM_STEP);
        hovered(view.cellAt(event.getX(), event.getY()));
    }

    private void hovered(Cell cell) {
        hover = cell;
        onHover.accept(cell);
        redraw();
    }

    private boolean canPaint() {
        return brush != null && brush.layer() == layer;
    }

    /** Paints along the drag from the last tile, so a quick drag leaves no gaps. */
    private void paintTo(Cell cell) {
        if (stroke == null) {
            return;
        }
        Shapes.line(last, cell).forEach(each -> stroke.paint(each, brush.argb()));
        last = cell;
        edited();
    }

    private List<Cell> shape(Cell cell) {
        return tool == PaintTool.LINE ? Shapes.line(anchor, cell) : Shapes.rectangle(anchor, cell);
    }

    private void commit(List<Cell> cells) {
        if (!canPaint() || cells.isEmpty()) {
            redraw();
            return;
        }
        var shapeStroke = new Stroke(draft.layer(layer));
        cells.forEach(cell -> shapeStroke.paint(cell, brush.argb()));
        history.record(shapeStroke);
        edited();
    }

    private void pick(Cell cell) {
        var objects = draft.layer(TileLayer.OBJECT);
        if (layer == TileLayer.OBJECT && objects.contains(cell) && objects.get(cell) == MapLayer.EMPTY) {
            onPick.accept(Brush.ERASER);
            return;
        }
        tileAt(layer, cell).map(Brush::of).ifPresent(onPick);
    }

    private void moveArrival(Cell cell) {
        var before = draft.arrival();
        draft.moveArrival(cell);
        if (!before.equals(draft.arrival())) {
            edited();
        }
    }

    private void edited() {
        onEdit.run();
        redraw();
    }
}
