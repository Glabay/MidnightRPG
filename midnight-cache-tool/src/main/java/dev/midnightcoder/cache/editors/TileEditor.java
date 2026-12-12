package dev.midnightcoder.cache.editors;

import dev.midnightcoder.cache.CacheManager;
import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.pickers.TexturePicker;
import dev.midnightcoder.cache.tiles.TileImages;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

import java.util.Arrays;

/**
 * Edits one kind of tile: the colour it is painted with on a region's map, its layer, and what it shows.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public class TileEditor implements Editor {
    private static final int PREVIEW_SIZE = 96;

    private final VBox root = new VBox(10);
    private final TileDefinition tile;
    private final CacheManager cacheManager;
    private final TileImages images;
    private final ImageView preview = new ImageView();
    private final Rectangle colourSample = new Rectangle(24, 24);
    private final VBox groundFields = new VBox(10);
    private final VBox objectFields = new VBox(10);

    public TileEditor(TileDefinition tile, CacheManager cacheManager) {
        this.tile = tile;
        this.cacheManager = cacheManager;
        this.images = new TileImages(cacheManager);
        root.setPadding(new Insets(10));
        preview.setFitWidth(PREVIEW_SIZE);
        preview.setFitHeight(PREVIEW_SIZE);
        preview.setSmooth(false);

        groundFields.getChildren().addAll(
            EditorFields.checkBox("Players can walk on it", tile.isWalkable(), tile::setWalkable),
            textureField());
        objectFields.getChildren().add(EditorFields.reference("Object ID", tile.getObjectId(),
            EditorFields.objectName(cacheManager), id -> {
                tile.setObjectId(id);
                refresh();
            }));

        root.getChildren().addAll(
            new Label("Editing Tile ID: " + tile.getId()),
            new Label("A region's maps are pictures in which each pixel's colour is a tile. Every tile needs its own colour."),
            EditorFields.text("Name", tile.getName(), tile::setName),
            colourField(),
            EditorFields.choice("Layer", Arrays.stream(TileLayer.values()).map(Enum::name).toList(), tile.getLayer().name(),
                value -> {
                    tile.setLayer(TileLayer.valueOf(value));
                    refresh();
                }),
            groundFields,
            objectFields,
            new Label("Preview:"),
            preview);
        refresh();
    }

    private HBox colourField() {
        var field = EditorFields.validatedText("Map colour (#RRGGBB)", tile.getColorHex(), this::isFreeColour, value -> {
            tile.setColorHex(value);
            refresh();
        });
        field.getChildren().add(colourSample);
        return field;
    }

    private boolean isFreeColour(String value) {
        return TileDefinition.argbOf(value)
            .filter(argb -> cacheManager.getTiles().stream().noneMatch(other -> other != tile && other.argb() == argb))
            .isPresent();
    }

    private HBox textureField() {
        var field = EditorFields.reference("Texture ID", tile.getTextureId(), EditorFields.textureName(cacheManager), id -> {
            tile.setTextureId(id);
            refresh();
        });
        var pick = new Button("Pick Texture");
        pick.setOnAction(_ -> {
            var picker = new TexturePicker((Stage) root.getScene().getWindow(), cacheManager, tile.getTextureId());
            picker.showAndWait();
            picker.getResult().ifPresent(id -> ((TextField) field.getChildren().get(1)).setText(String.valueOf(id)));
        });
        field.getChildren().add(pick);
        return field;
    }

    private void refresh() {
        var ground = tile.getLayer() == TileLayer.GROUND;
        groundFields.setVisible(ground);
        groundFields.setManaged(ground);
        objectFields.setVisible(!ground);
        objectFields.setManaged(!ground);
        colourSample.setFill(Color.web(tile.getColorHex()));
        preview.setImage(images.of(tile).orElse(null));
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void save() {
    }
}
