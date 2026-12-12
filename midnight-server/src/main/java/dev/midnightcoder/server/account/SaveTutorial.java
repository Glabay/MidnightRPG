package dev.midnightcoder.server.account;

import dev.midnightcoder.server.tutorial.StoredTutorial;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Reads the tutorial progress out of a game's own save, for an account whose progress the server doesn't keep yet:
 * before the server ran the tutorial, only the save had it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class SaveTutorial {
    private static final Logger log = LoggerFactory.getLogger(SaveTutorial.class);

    private SaveTutorial() {
    }

    /** @return the save's tutorial progress; nothing for an empty save, or one without it or that can't be read */
    static Optional<StoredTutorial> read(long accountId, byte[] save) {
        var unpacked = Accounts.inflate(save);
        if (unpacked.isEmpty()) {
            return Optional.empty();
        }
        try {
            var file = Files.createTempFile("midnight-save", ".db");
            try {
                Files.write(file, unpacked.get());
                return query(file.toString());
            } finally {
                Files.deleteIfExists(file);
            }
        } catch (IOException | SQLException | IllegalArgumentException e) {
            log.warn("Couldn't read the tutorial from the save of account {}: {}", accountId, e.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<StoredTutorial> query(String file) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var select = connection.prepareStatement("SELECT step, briefed, complete FROM tutorial WHERE id = 1");
             var row = select.executeQuery()) {
            if (!row.next()) {
                return Optional.empty();
            }
            return Optional.of(new StoredTutorial(TutorialStep.valueOf(row.getString("step")),
                row.getInt("briefed") == 1, row.getInt("complete") == 1));
        }
    }
}
