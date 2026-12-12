package dev.midnightcoder.cache.regions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests zooming and panning the region canvas.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("The canvas viewport")
class ViewportTest {
    @Test
    @DisplayName("zooming keeps the tile under the pointer under it")
    void zoomAtPointer() {
        var view = new Viewport();
        view.panBy(10, 20);
        var before = view.cellAt(300, 200);
        view.zoomAt(300, 200, 2);
        assertEquals(2, view.zoom());
        assertEquals(before, view.cellAt(300, 200));
    }

    @Test
    @DisplayName("zoom stays within its limits")
    void zoomLimits() {
        var view = new Viewport();
        view.zoomAt(0, 0, 1000);
        assertEquals(Viewport.MAX_ZOOM, view.zoom());
        view.zoomAt(0, 0, 0.00001);
        assertEquals(Viewport.MIN_ZOOM, view.zoom());
    }

    @Test
    @DisplayName("a viewport can be given its own zoom limits")
    void ownLimits() {
        var view = new Viewport(0.01, 2);
        view.zoomAt(0, 0, 0.00001);
        assertEquals(0.01, view.zoom());
        view.zoomAt(0, 0, 1000);
        assertEquals(2, view.zoom());
    }

    @Test
    @DisplayName("fitting shows the whole map, centred")
    void fit() {
        var view = new Viewport();
        view.fit(96, 114, 1000, 800);
        assertEquals(new Cell(0, 0), view.cellAt(view.screenX(0) + 0.5, view.screenY(0) + 0.5));
        assertTrue(view.screenY(114) <= 800.0001);
        assertEquals(1000 - view.screenX(96), view.screenX(0), 0.0001);
    }

    @Test
    @DisplayName("only tiles on the map and on screen are visible")
    void visible() {
        var view = new Viewport();
        view.panBy(-64, 0);
        assertEquals(new Viewport.Visible(2, 0, 5, 3), view.visible(6, 4, 1000, 1000));
    }
}
