package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.CacheManager;
import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.regions.Cell;
import dev.midnightcoder.cache.regions.NewRegionDialog;
import dev.midnightcoder.cache.regions.RegionDraft;
import dev.midnightcoder.cache.regions.RegionWindow;
import dev.midnightcoder.cache.tiles.TileImages;
import dev.midnightcoder.cache.tool.EditorSettings;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A window showing the whole world, every region in its place, to look around in and open regions from.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class WorldMapWindow extends Stage {
    private static final Logger log = LoggerFactory.getLogger(WorldMapWindow.class);

    private final CacheManager cache;
    private final Runnable onRegionsChanged;
    private final WorldCanvas canvas;
    private final Label status = new Label();
    private final Label edges = new Label();
    private WorldState world;

    /**
     * @param onRegionsChanged told when a region is made from the map, so other views can show it
     */
    public WorldMapWindow(Window owner, CacheManager cache, Runnable onRegionsChanged) {
        this.cache = cache;
        this.onRegionsChanged = onRegionsChanged;
        initOwner(owner);
        setTitle("World map");
        var images = new TileImages(cache);
        world = read(images);
        canvas = new WorldCanvas(new WorldRenderer(images, cache.getTiles()), world);
        canvas.setOnOpen(this::open);
        canvas.setOnCreate(this::create);
        canvas.setOnHover(this::showStatus);
        status.setPadding(new Insets(4, 8, 4, 8));
        showStatus(null, null);

        var root = new BorderPane(canvas);
        root.setTop(toolbar());
        root.setBottom(status);
        var scene = new Scene(root, 1280, 860);
        EditorSettings.applyTheme(scene);
        setScene(scene);
        showEdgeCount();
    }

    private ToolBar toolbar() {
        var fit = new Button("Fit");
        fit.setTooltip(new Tooltip("Shows the whole world"));
        fit.setOnAction(_ -> canvas.fit());
        var refresh = new Button("Refresh");
        refresh.setTooltip(new Tooltip("Reads the regions from the cache again"));
        refresh.setOnAction(_ -> refresh());
        var showEdges = new CheckBox("Edge problems");
        showEdges.setSelected(true);
        showEdges.setTooltip(new Tooltip("Marks in red where a tile on one side of two regions' shared edge can be walked on"
            + " and the tile across from it can't. Players crossing there are moved to the nearest open tile."));
        showEdges.selectedProperty().addListener((_, _, on) -> canvas.setShowEdges(on));
        return new ToolBar(fit, refresh, new Separator(), showEdges, edges);
    }

    /** Reads every region's maps, and what is drawn from them, from the cache. */
    private WorldState read(TileImages images) {
        var drafts = new HashMap<Integer, RegionDraft>();
        var overviews = new HashMap<Integer, Image>();
        var pictures = new Overviews(images, cache.getTiles());
        for (var region : cache.getRegions()) {
            try {
                var draft = RegionDraft.load(region, cache.getMaps());
                drafts.put(region.getId(), draft);
                overviews.put(region.getId(), pictures.of(draft));
            }
            catch (IOException | IllegalArgumentException e) {
                log.warn("The world map can't show region {}: {}", region.getId(), e.getMessage());
            }
        }
        var walkable = cache.getTiles().stream()
            .filter(tile -> tile.getLayer() == TileLayer.GROUND && tile.isWalkable())
            .map(TileDefinition::argb)
            .collect(Collectors.toSet());
        var mismatches = EdgeCheck.check(cache.getRegions(), drafts, walkable);
        return new WorldState(new WorldLayout(cache.getRegions()), drafts, overviews, mismatches);
    }

    private void refresh() {
        world = read(new TileImages(cache));
        canvas.setWorld(world);
        showEdgeCount();
    }

    private void showEdgeCount() {
        var tiles = world.mismatches().stream().mapToInt(mismatch -> mismatch.along().size()).sum();
        edges.setText(tiles == 0 ? "Every shared edge lines up." : "%d tiles along %d edges don't line up."
            .formatted(tiles, world.mismatches().size()));
        edges.setTooltip(new Tooltip(world.mismatches().stream()
            .map(m -> "%s, %s edge: %d tiles".formatted(m.region().getName(), m.side().name().toLowerCase(), m.along().size()))
            .collect(Collectors.joining("\n"))));
    }

    private void open(RegionDefinition region) {
        RegionWindow.open(this, region, cache, this::refresh);
    }

    private void create(Cell grid) {
        NewRegionDialog.ask(this, cache, Optional.of(grid)).ifPresent(region -> {
            onRegionsChanged.run();
            refresh();
            open(region);
        });
    }

    private void showStatus(Cell slot, Cell tile) {
        var zoom = "Zoom %.1f%%".formatted(canvas.zoom() * 100);
        var help = "Drag to move, wheel to zoom, click a region to paint it";
        status.setText(slot == null ? zoom + "    " + help : describe(slot, tile) + "    " + zoom + "    " + help);
    }

    private String describe(Cell slot, Cell tile) {
        return world.layout().at(slot)
            .map(placement -> "%s, tile %d, %d".formatted(placement.region().getName(),
                tile.x() - slot.x() * WorldRenderer.SLOT_WIDTH, tile.y() - slot.y() * WorldRenderer.SLOT_HEIGHT))
            .or(() -> world.layout().gridCell(slot).map(grid -> "Free cell %d, %d".formatted(grid.x(), grid.y())))
            .orElse("");
    }
}
