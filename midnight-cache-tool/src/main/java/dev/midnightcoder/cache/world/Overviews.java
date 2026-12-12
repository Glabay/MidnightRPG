package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.regions.Cell;
import dev.midnightcoder.cache.regions.MapLayer;
import dev.midnightcoder.cache.regions.RegionDraft;
import dev.midnightcoder.cache.tiles.TileImages;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Small pictures of whole regions, one pixel to a tile in the average colour of the tile's picture, for drawing the
 * world when zoomed too far out to see single tiles.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Overviews {
    private static final int OPAQUE = 0xFF000000;

    private final TileImages images;
    private final Map<Integer, TileDefinition> tilesByColour;
    private final Map<Integer, Integer> averages = new HashMap<>();

    Overviews(TileImages images, List<TileDefinition> tiles) {
        this.images = images;
        this.tilesByColour = tiles.stream()
            .collect(Collectors.toMap(TileDefinition::argb, Function.identity(), (first, second) -> second));
    }

    Image of(RegionDraft draft) {
        var picture = new WritableImage(draft.width(), draft.height());
        var writer = picture.getPixelWriter();
        var ground = draft.layer(TileLayer.GROUND);
        var objects = draft.layer(TileLayer.OBJECT);
        for (var y = 0; y < draft.height(); y++) {
            for (var x = 0; x < draft.width(); x++) {
                var cell = new Cell(x, y);
                var object = objects.get(cell);
                writer.setArgb(x, y, colour(object == MapLayer.EMPTY ? ground.get(cell) : object));
            }
        }
        return picture;
    }

    private int colour(int argb) {
        return averages.computeIfAbsent(argb, this::average);
    }

    /** @return the average of the tile's picture where it isn't see-through, or the map colour if it has no picture */
    private int average(int argb) {
        var picture = Optional.ofNullable(tilesByColour.get(argb)).flatMap(images::of);
        if (picture.isEmpty() || picture.get().getPixelReader() == null) {
            return OPAQUE | argb;
        }
        var reader = picture.get().getPixelReader();
        long red = 0, green = 0, blue = 0, weight = 0;
        for (var y = 0; y < (int) picture.get().getHeight(); y++) {
            for (var x = 0; x < (int) picture.get().getWidth(); x++) {
                var pixel = reader.getArgb(x, y);
                var alpha = pixel >>> 24;
                red += ((pixel >> 16) & 0xFF) * alpha;
                green += ((pixel >> 8) & 0xFF) * alpha;
                blue += (pixel & 0xFF) * alpha;
                weight += alpha;
            }
        }
        if (weight == 0) {
            return OPAQUE | argb;
        }
        return OPAQUE | (int) (red / weight) << 16 | (int) (green / weight) << 8 | (int) (blue / weight);
    }
}
