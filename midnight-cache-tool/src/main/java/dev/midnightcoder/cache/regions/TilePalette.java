package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.tiles.Swatch;
import dev.midnightcoder.cache.tiles.TileImages;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The tiles to paint with: your swatch of pinned tiles, and every tile of the layer being painted, which can be
 * searched by name. Right-click a tile to pin it to the swatch or take it off.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class TilePalette extends VBox {
    private static final int SWATCH_SIZE = 32;
    private static final int LIST_SIZE = 24;
    private static final String CHOSEN_STYLE = "-fx-border-color: #f0c040; -fx-border-width: 2;";
    private static final String UNCHOSEN_STYLE = "-fx-border-color: transparent; -fx-border-width: 2;";

    private final List<TileDefinition> tiles;
    private final TileImages images;
    private final Swatch swatch;
    private final FlowPane pinned = new FlowPane(4, 4);
    private final ListView<Brush> list = new ListView<>();
    private final TextField search = new TextField();
    private final ToggleButton groundButton = new ToggleButton("Ground");
    private final ToggleButton objectButton = new ToggleButton("Objects");

    private TileLayer layer = TileLayer.GROUND;
    private Brush chosen;
    private Consumer<Brush> onChoose = _ -> {
    };
    private Consumer<TileLayer> onLayer = _ -> {
    };

    public TilePalette(List<TileDefinition> tiles, TileImages images, Swatch swatch) {
        super(8);
        this.tiles = List.copyOf(tiles);
        this.images = images;
        this.swatch = swatch;
        setPadding(new Insets(8));
        setPrefWidth(270);
        setMinWidth(220);
        var layers = new ToggleGroup();
        groundButton.setToggleGroup(layers);
        objectButton.setToggleGroup(layers);
        groundButton.setSelected(true);
        groundButton.setOnAction(_ -> switchLayer(TileLayer.GROUND));
        objectButton.setOnAction(_ -> switchLayer(TileLayer.OBJECT));
        search.setPromptText("Search tiles");
        search.textProperty().addListener((_, _, _) -> refreshList());
        list.setCellFactory(_ -> new BrushCell());
        list.getSelectionModel().selectedItemProperty().addListener((_, _, brush) -> {
            if (brush != null && !brush.equals(chosen)) {
                choose(brush);
            }
        });
        VBox.setVgrow(list, Priority.ALWAYS);
        getChildren().addAll(new Label("Swatch"), pinned, new Label("Painting on"), new HBox(4, groundButton, objectButton),
            search, list);
        refreshPinned();
        refreshList();
    }

    public void setOnChoose(Consumer<Brush> onChoose) {
        this.onChoose = onChoose;
    }

    public void setOnLayer(Consumer<TileLayer> onLayer) {
        this.onLayer = onLayer;
    }

    /** Takes the brush as the one to paint with, showing its layer. */
    public void choose(Brush brush) {
        chosen = brush;
        if (brush.layer() != layer) {
            layer = brush.layer();
            (layer == TileLayer.GROUND ? groundButton : objectButton).setSelected(true);
            refreshList();
        }
        list.getSelectionModel().select(brush);
        list.scrollTo(brush);
        refreshPinned();
        onChoose.accept(brush);
    }

    private void switchLayer(TileLayer next) {
        (next == TileLayer.GROUND ? groundButton : objectButton).setSelected(true);
        if (next == layer) {
            return;
        }
        layer = next;
        if (chosen != null && chosen.layer() != next) {
            chosen = null;
        }
        refreshList();
        refreshPinned();
        onLayer.accept(next);
    }

    private void refreshList() {
        var words = search.getText().strip().toLowerCase(Locale.ROOT);
        var brushes = new ArrayList<Brush>();
        if (layer == TileLayer.OBJECT) {
            brushes.add(Brush.ERASER);
        }
        tiles.stream().filter(tile -> tile.getLayer() == layer).map(Brush::of).forEach(brushes::add);
        brushes.removeIf(brush -> !brush.name().toLowerCase(Locale.ROOT).contains(words));
        list.getItems().setAll(brushes);
        if (chosen != null) {
            list.getSelectionModel().select(chosen);
        }
    }

    private void refreshPinned() {
        pinned.getChildren().clear();
        for (var id : swatch.pinned()) {
            tile(id).ifPresent(tile -> pinned.getChildren().add(swatchButton(Brush.of(tile))));
        }
        if (pinned.getChildren().isEmpty()) {
            pinned.getChildren().add(new Label("Right-click a tile below to pin it here."));
        }
    }

    private Node swatchButton(Brush brush) {
        var button = new StackPane(picture(brush, SWATCH_SIZE));
        button.setStyle(brush.equals(chosen) ? CHOSEN_STYLE : UNCHOSEN_STYLE);
        button.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                choose(brush);
            }
        });
        Tooltip.install(button, new Tooltip(brush.name()));
        var remove = new MenuItem("Take off the swatch");
        remove.setOnAction(_ -> {
            swatch.unpin(brush.tileId());
            refreshPinned();
        });
        var menu = new ContextMenu(remove);
        button.setOnContextMenuRequested(event -> menu.show(button, event.getScreenX(), event.getScreenY()));
        return button;
    }

    private Node picture(Brush brush, int size) {
        var view = new ImageView();
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setSmooth(false);
        tile(brush.tileId()).flatMap(images::of).ifPresent(view::setImage);
        var holder = new StackPane(view);
        holder.setMinSize(size, size);
        holder.setMaxSize(size, size);
        return holder;
    }

    private Optional<TileDefinition> tile(int id) {
        return tiles.stream().filter(tile -> tile.getId() == id).findFirst();
    }

    /** A tile in the list: its picture, name and colour, with a menu to pin it. */
    private final class BrushCell extends ListCell<Brush> {
        @Override
        protected void updateItem(Brush brush, boolean empty) {
            super.updateItem(brush, empty);
            if (empty || brush == null) {
                setText(null);
                setGraphic(null);
                setContextMenu(null);
                return;
            }
            setText(brush.tileId() < 0 ? brush.name() : brush.name() + "  " + TileDefinition.hexOf(brush.argb()));
            setGraphic(picture(brush, LIST_SIZE));
            setContextMenu(brush.tileId() < 0 ? null : pinMenu(brush));
        }

        private ContextMenu pinMenu(Brush brush) {
            var pinnedNow = swatch.contains(brush.tileId());
            var item = new MenuItem(pinnedNow ? "Take off the swatch" : "Pin to the swatch");
            item.setOnAction(_ -> {
                if (pinnedNow) {
                    swatch.unpin(brush.tileId());
                }
                else {
                    swatch.pin(brush.tileId());
                }
                refreshPinned();
                updateItem(brush, false);
            });
            return new ContextMenu(item);
        }
    }
}
