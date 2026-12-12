package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.CacheManager;
import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.tool.EditorSettings;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Asks for a new region's name and place on the world grid, then makes it: grass, the usual size, with no objects.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class NewRegionDialog {
    private static final Logger log = LoggerFactory.getLogger(NewRegionDialog.class);
    private static final int GRID_LIMIT = 99;

    private NewRegionDialog() {
    }

    /**
     * @param at the grid cell to offer, or nothing to suggest a free one
     * @return the region made, or nothing when the dialog was cancelled
     */
    public static Optional<RegionDefinition> ask(Window owner, CacheManager cache, Optional<Cell> at) {
        var regions = cache.getRegions();
        var start = at.orElseGet(() -> RegionPlanner.suggest(regions));
        var name = new TextField();
        name.setPromptText("Region name");
        var gridX = new Spinner<Integer>(-GRID_LIMIT, GRID_LIMIT, start.x());
        var gridY = new Spinner<Integer>(-GRID_LIMIT, GRID_LIMIT, start.y());
        gridX.setEditable(true);
        gridY.setEditable(true);
        var note = new Label();

        var dialog = new Dialog<ButtonType>();
        dialog.initOwner(owner);
        dialog.setTitle("New region");
        dialog.setHeaderText("A new region is %d x %d tiles of grass with no objects.".formatted(RegionPlanner.WIDTH,
            RegionPlanner.HEIGHT));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(form(name, gridX, gridY, note));
        EditorSettings.applyTheme(dialog.getDialogPane().getScene());
        var ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        Runnable check = () -> {
            var cell = new Cell(gridX.getValue(), gridY.getValue());
            note.setText(describe(regions, cell));
            ok.setDisable(name.getText().isBlank() || RegionPlanner.at(regions, cell).isPresent());
        };
        name.textProperty().addListener((_, _, _) -> check.run());
        gridX.valueProperty().addListener((_, _, _) -> check.run());
        gridY.valueProperty().addListener((_, _, _) -> check.run());
        check.run();

        if (dialog.showAndWait().filter(ButtonType.OK::equals).isEmpty()) {
            return Optional.empty();
        }
        return create(owner, cache, name.getText(), new Cell(gridX.getValue(), gridY.getValue()));
    }

    private static GridPane form(TextField name, Spinner<Integer> gridX, Spinner<Integer> gridY, Label note) {
        var form = new GridPane(10, 8);
        form.setPadding(new Insets(10));
        form.addRow(0, new Label("Name:"), name);
        form.addRow(1, new Label("Grid X (east):"), gridX);
        form.addRow(2, new Label("Grid Y (south):"), gridY);
        form.add(note, 0, 3, 2, 1);
        return form;
    }

    private static String describe(List<RegionDefinition> regions, Cell cell) {
        var taken = RegionPlanner.at(regions, cell);
        if (taken.isPresent()) {
            return taken.get().getName() + " is already there.";
        }
        var neighbours = new ArrayList<String>();
        RegionPlanner.at(regions, new Cell(cell.x(), cell.y() - 1)).ifPresent(r -> neighbours.add(r.getName() + " to the north"));
        RegionPlanner.at(regions, new Cell(cell.x() + 1, cell.y())).ifPresent(r -> neighbours.add(r.getName() + " to the east"));
        RegionPlanner.at(regions, new Cell(cell.x(), cell.y() + 1)).ifPresent(r -> neighbours.add(r.getName() + " to the south"));
        RegionPlanner.at(regions, new Cell(cell.x() - 1, cell.y())).ifPresent(r -> neighbours.add(r.getName() + " to the west"));
        return neighbours.isEmpty() ? "Free, with no neighbours." : "Free. It will join " + String.join(", ", neighbours) + ".";
    }

    private static Optional<RegionDefinition> create(Window owner, CacheManager cache, String name, Cell cell) {
        try {
            var region = RegionPlanner.create(cache.getRegions(), cache.getMaps(), name, cell);
            log.info("Made region {} ({}) at {}, {}", region.getId(), region.getName(), cell.x(), cell.y());
            return Optional.of(region);
        }
        catch (IOException | IllegalArgumentException e) {
            var alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
            alert.initOwner(owner);
            alert.setHeaderText("Can't make the region");
            alert.showAndWait();
            return Optional.empty();
        }
    }
}
