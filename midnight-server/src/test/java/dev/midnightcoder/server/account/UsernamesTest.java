package dev.midnightcoder.server.account;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class UsernamesTest {

    @ParameterizedTest
    @ValueSource(strings = {"Zezima", "a", "Iron Man", "iron_man_99", "ABCDEFGHIJKL"})
    @DisplayName("names of letters, numbers, spaces and underscores are allowed")
    void allowed(String name) {
        assertNull(Usernames.problemWith(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ABCDEFGHIJKLM", "Zez!ma", "Zézima", " Zezima", "Zezima ", "Iron  Man", "Admin", "A_d m_in", "MOD"})
    @DisplayName("empty, long, odd, badly spaced and reserved names are refused")
    void refused(String name) {
        assertNotNull(Usernames.problemWith(name));
    }

    @Test
    @DisplayName("names compare without case, and with spaces and underscores the same")
    void keys() {
        assertEquals(Usernames.key("Iron Man"), Usernames.key("IRON_man"));
        assertEquals(Usernames.key("Zezima"), Usernames.key("zezima"));
    }
}
