package dev.midnightcoder.rpg.ui.interfaces;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for how {@link MakeMenuHUD} splits long recipe lists into pages.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("MakeMenuHUD Tests")
class MakeMenuHUDTest {
    private final List<Integer> nine = IntStream.range(0, 9).boxed().toList();

    @Test
    @DisplayName("counts pages, with at least one for an empty list")
    void pageCount() {
        assertEquals(1, MakeMenuHUD.pageCount(0));
        assertEquals(1, MakeMenuHUD.pageCount(MakeMenuHUD.PAGE_SIZE));
        assertEquals(2, MakeMenuHUD.pageCount(MakeMenuHUD.PAGE_SIZE + 1));
    }

    @Test
    @DisplayName("each page holds the next run of recipes and the last page the remainder")
    void pages() {
        assertEquals(List.of(0, 1, 2, 3, 4, 5), MakeMenuHUD.pageOf(nine, 0));
        assertEquals(List.of(6, 7, 8), MakeMenuHUD.pageOf(nine, 1));
    }

    @Test
    @DisplayName("a page past the end is empty rather than failing")
    void pastTheEnd() {
        assertTrue(MakeMenuHUD.pageOf(nine, 5).isEmpty());
    }
}
