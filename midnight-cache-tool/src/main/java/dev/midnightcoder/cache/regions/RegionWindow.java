package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.CacheManager;
import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.tiles.Swatch;
import dev.midnightcoder.cache.tiles.TileImages;
import dev.midnightcoder.cache.tool.EditorSettings;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A window for painting one region's maps, with the tile palette on the left and the tools above.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class RegionWindow extends Stage {
    private static final Logger log = LoggerFactory.getLogger(RegionWindow.class);

    private final CacheManager cache;
    private final RegionDraft draft;
    private final RegionCanvas canvas;
    private final TilePalette palette;
    private final Label status = new Label();
    private final Runnable onSaved;
    private final Map<KeyCode, ToggleButton> toolKeys = new EnumMap<>(KeyCode.class);
    private boolean unsaved;

    private RegionWindow(Window owner, CacheManager cache, RegionDraft draft, Runnable onSaved) {
        this.cache = cache;
        this.draft = draft;
        this.onSaved = onSaved;
        initOwner(owner);
        var images = new TileImages(cache);
        var tiles = cache.getTiles();
        canvas = new RegionCanvas(draft, images, tiles, npcMarkers());
        palette = new TilePalette(tiles, images, Swatch.forUser());
        palette.setOnChoose(canvas::setBrush);
        palette.setOnLayer(canvas::setLayer);
        canvas.setOnPick(palette::choose);
        canvas.setOnHover(this::showStatus);
        canvas.setOnEdit(this::markUnsaved);
        status.setPadding(new Insets(4, 8, 4, 8));

        var root = new BorderPane(canvas);
        root.setTop(toolbar());
        root.setLeft(palette);
        root.setBottom(status);
        var scene = new Scene(root, 1280, 840);
        EditorSettings.applyTheme(scene);
        scene.addEventHandler(KeyEvent.KEY_PRESSED, this::keyPressed);
        scene.addEventHandler(KeyEvent.KEY_RELEASED, event -> {
            if (event.getCode() == KeyCode.SPACE) {
                canvas.setPanKeyDown(false);
            }
        });
        setScene(scene);
        setOnCloseRequest(this::closing);
        updateTitle();
        showStatus(null);
        tiles.stream().filter(tile -> tile.argb() == RegionPlanner.GRASS).findFirst().map(Brush::of).ifPresent(palette::choose);
    }

    /** Opens the region for painting, or says why it can't be. */
    public static void open(Window owner, RegionDefinition region, CacheManager cache) {
        open(owner, region, cache, () -> {
        });
    }

    /**
     * Opens the region for painting, or says why it can't be.
     *
     * @param onSaved told each time the region is saved
     */
    public static void open(Window owner, RegionDefinition region, CacheManager cache, Runnable onSaved) {
        try {
            new RegionWindow(owner, cache, RegionDraft.load(region, cache.getMaps()), onSaved).show();
        }
        catch (IOException | IllegalArgumentException e) {
            log.warn("Can't open region {} for painting: {}", region.getId(), e.getMessage());
            var alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
            alert.initOwner(owner);
            alert.setHeaderText("Can't open " + region.getName());
            alert.showAndWait();
        }
    }

    private List<NpcMarker> npcMarkers() {
        var markers = new ArrayList<NpcMarker>();
        for (var spawn : cache.getNpcSpawns()) {
            if (spawn.getRegionId() == draft.region().getId()) {
                var name = cache.getNpcs().stream().filter(npc -> npc.getId() == spawn.getNpcId()).findFirst()
                    .map(npc -> npc.getName()).orElse("NPC " + spawn.getNpcId());
                markers.add(new NpcMarker(new Cell(spawn.getTileX(), spawn.getTileY()), name));
            }
        }
        return markers;
    }

    private ToolBar toolbar() {
        var bar = new ToolBar();
        var tools = new ToggleGroup();
        for (var tool : PaintTool.values()) {
            var button = new ToggleButton(tool.label());
            button.setToggleGroup(tools);
            button.setTooltip(new Tooltip(tool.help()));
            button.setOnAction(_ -> {
                button.setSelected(true);
                canvas.setTool(tool);
            });
            button.setSelected(tool == PaintTool.PENCIL);
            toolKeys.put(tool.key(), button);
            bar.getItems().add(button);
        }
        bar.getItems().addAll(new Separator(),
            button("Undo", "Takes back the last change (Ctrl+Z)", canvas::undo),
            button("Redo", "Does the last undone change again (Ctrl+Y)", canvas::redo),
            new Separator(),
            overlay("Grid", canvas.overlays().grid(), on -> canvas.setOverlays(canvas.overlays().withGrid(on))),
            overlay("Blocked tiles", canvas.overlays().blocked(), on -> canvas.setOverlays(canvas.overlays().withBlocked(on))),
            overlay("NPCs", canvas.overlays().npcs(), on -> canvas.setOverlays(canvas.overlays().withNpcs(on))),
            new Separator(),
            button("Fit", "Shows the whole region", canvas::fit),
            button("Save", "Writes the region's maps and arrival tile into the cache and saves it (Ctrl+S)", this::save));
        return bar;
    }

    private static Button button(String text, String help, Runnable action) {
        var button = new Button(text);
        button.setTooltip(new Tooltip(help));
        button.setOnAction(_ -> action.run());
        return button;
    }

    private static Node overlay(String text, boolean initial, Consumer<Boolean> change) {
        var box = new CheckBox(text);
        box.setSelected(initial);
        box.selectedProperty().addListener((_, _, on) -> change.accept(on));
        return box;
    }

    private void keyPressed(KeyEvent event) {
        if (event.isShortcutDown()) {
            switch (event.getCode()) {
                case Z -> {
                    if (event.isShiftDown()) {
                        canvas.redo();
                    }
                    else {
                        canvas.undo();
                    }
                }
                case Y -> canvas.redo();
                case S -> save();
                default -> {
                    return;
                }
            }
            event.consume();
            return;
        }
        if (event.getTarget() instanceof TextInputControl) {
            return;
        }
        if (event.getCode() == KeyCode.SPACE) {
            canvas.setPanKeyDown(true);
            event.consume();
        }
        else if (toolKeys.containsKey(event.getCode())) {
            toolKeys.get(event.getCode()).fire();
            event.consume();
        }
    }

    private void showStatus(Cell cell) {
        var zoom = "Zoom %d%%".formatted(Math.round(canvas.zoom() * 100));
        var size = "%d x %d tiles".formatted(draft.width(), draft.height());
        if (cell == null || !draft.layer(TileLayer.GROUND).contains(cell)) {
            status.setText("%s    %s    Middle-drag or Space-drag to move, wheel to zoom, right-click to pick a tile"
                .formatted(size, zoom));
            return;
        }
        var ground = canvas.tileAt(TileLayer.GROUND, cell).map(TileDefinition::getName).orElse("unknown ground");
        var object = canvas.tileAt(TileLayer.OBJECT, cell).map(TileDefinition::getName).orElse("no object");
        status.setText("Tile %d, %d    %s, %s    %s    %s".formatted(cell.x(), cell.y(), ground, object, size, zoom));
    }

    private void markUnsaved() {
        if (!unsaved) {
            unsaved = true;
            updateTitle();
        }
    }

    private void updateTitle() {
        var region = draft.region();
        setTitle("%sRegion %d: %s (%d, %d)".formatted(unsaved ? "* " : "", region.getId(), region.getName(),
            region.getGridX(), region.getGridY()));
    }

    /** @return whether the region was saved */
    private boolean save() {
        try {
            draft.writeTo(cache.getMaps());
            cache.save();
            unsaved = false;
            updateTitle();
            log.info("Saved region {}'s maps", draft.region().getId());
            onSaved.run();
            return true;
        }
        catch (IOException e) {
            log.warn("Can't save region {}: {}", draft.region().getId(), e.getMessage());
            var alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
            alert.initOwner(this);
            alert.setHeaderText("Can't save the region");
            alert.showAndWait();
            return false;
        }
    }

    private void closing(WindowEvent event) {
        if (!unsaved) {
            return;
        }
        var saveButton = new ButtonType("Save", ButtonBar.ButtonData.YES);
        var discard = new ButtonType("Don't save", ButtonBar.ButtonData.NO);
        var alert = new Alert(Alert.AlertType.CONFIRMATION, "Save the changes to " + draft.region().getName() + "?",
            saveButton, discard, ButtonType.CANCEL);
        alert.initOwner(this);
        alert.setHeaderText("This region has changes that aren't saved");
        var answer = alert.showAndWait().orElse(ButtonType.CANCEL);
        if (answer == ButtonType.CANCEL || (answer == saveButton && !save())) {
            event.consume();
        }
    }
}
