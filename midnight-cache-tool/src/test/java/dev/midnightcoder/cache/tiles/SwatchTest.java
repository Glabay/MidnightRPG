package dev.midnightcoder.cache.tiles;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests keeping tiles in the swatch.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("The swatch")
class SwatchTest {
    private final Preferences settings = Preferences.userRoot().node("midnight-cache-tool-test-" + UUID.randomUUID());

    @AfterEach
    void forget() throws BackingStoreException {
        settings.removeNode();
    }

    @Test
    @DisplayName("pinned tiles are kept in order, once each, and outlast the swatch they were pinned in")
    void pinning() {
        var swatch = new Swatch(settings);
        swatch.pin(25);
        swatch.pin(40);
        swatch.pin(25);
        assertEquals(List.of(25, 40), new Swatch(settings).pinned());

        swatch.unpin(25);
        assertEquals(List.of(40), swatch.pinned());
        assertFalse(swatch.contains(25));
    }

    @Test
    @DisplayName("an unreadable setting is an empty swatch")
    void unreadable() {
        settings.put("swatch.tiles", "grass,water");
        assertEquals(List.of(), new Swatch(settings).pinned());
    }
}
