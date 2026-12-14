package dev.midnightcoder.server.account;

import dev.midnightcoder.server.tutorial.StoredTutorial;
import dev.midnightcoder.server.world.StoredPlace;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.shared.world.TilePoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Reads what the server keeps itself out of a game's own save, for an account whose save was made before the server
 * kept it: the tutorial progress and where the player stood.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class OldSave {
    private static final Logger log = LoggerFactory.getLogger(OldSave.class);
    /** The game saves its player's place in pixels, 32 to a tile. */
    private static final int PIXELS_PER_TILE = 32;

    /** What a save had; each part empty when the save hasn't it or can't be read. */
    record Contents(
        Optional<StoredTutorial> tutorial,
        Optional<StoredPlace> place
    ) {
        static final Contents NONE = new Contents(Optional.empty(), Optional.empty());
    }

    private OldSave() {
    }

    static Contents read(long accountId, byte[] save) {
        var unpacked = Accounts.inflate(save);
        if (unpacked.isEmpty()) {
            return Contents.NONE;
        }
        try {
            var file = Files.createTempFile("midnight-save", ".db");
            try {
                Files.write(file, unpacked.get());
                try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file)) {
                    return new Contents(tutorial(connection), place(connection));
                }
            }
            finally {
                Files.deleteIfExists(file);
            }
        }
        catch (IOException | SQLException | IllegalArgumentException e) {
            log.warn("Couldn't read the save of account {}: {}", accountId, e.getMessage());
            return Contents.NONE;
        }
    }

    private static Optional<StoredTutorial> tutorial(Connection connection) throws SQLException {
        if (! hasTable(connection, "tutorial")) {
            return Optional.empty();
        }
        try (
            var select = connection.prepareStatement("SELECT step, briefed, complete FROM tutorial WHERE id = 1"); var row = select.executeQuery()
        ) {
            if (! row.next()) {
                return Optional.empty();
            }
            return Optional.of(
                new StoredTutorial(TutorialStep.valueOf(row.getString("step")), row.getInt("briefed") == 1, row.getInt("complete") == 1));
        }
    }

    /** A save with a position but no region was made when the island was the only region. */
    private static Optional<StoredPlace> place(Connection connection) throws SQLException {
        if (! hasTable(connection, "position")) {
            return Optional.empty();
        }
        var regionId = RegionId.TUTORIAL_ISLAND;
        if (hasTable(connection, "location")) {
            try (
                var select = connection.prepareStatement("SELECT region_id FROM location WHERE id = 1"); var row = select.executeQuery()
            ) {
                if (row.next()) {
                    regionId = row.getInt("region_id");
                }
            }
        }
        try (
            var select = connection.prepareStatement("SELECT x, y FROM position LIMIT 1"); var row = select.executeQuery()
        ) {
            if (! row.next()) {
                return Optional.empty();
            }
            return Optional.of(new StoredPlace(regionId, new TilePoint(row.getInt("x") / PIXELS_PER_TILE, row.getInt("y") / PIXELS_PER_TILE)));
        }
    }

    private static boolean hasTable(Connection connection, String table) throws SQLException {
        try (var select = connection.prepareStatement("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            select.setString(1, table);
            try (var row = select.executeQuery()) {
                return row.next();
            }
        }
    }
}
