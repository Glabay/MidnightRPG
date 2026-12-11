package dev.midnightcoder.rpg.ui.interfaces;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the bank screen's paging, the amount prompt and dialogue line wrapping.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Bank screen and prompt Tests")
class BankScreenTest {

    @Test
    @DisplayName("the bank always has a page and 500 stacks need eleven")
    void pageCount() {
        assertEquals(1, BankHUD.pageCount(0));
        assertEquals(1, BankHUD.pageCount(BankHUD.PAGE_SIZE));
        assertEquals(2, BankHUD.pageCount(BankHUD.PAGE_SIZE + 1));
        assertEquals(11, BankHUD.pageCount(500));
    }

    @Test
    @DisplayName("the amount prompt ignores leading zeros and stops at nine digits")
    void amountDigits() {
        assertEquals("", AmountPrompt.append("", 0));
        assertEquals("10", AmountPrompt.append("1", 0));
        assertEquals("999999999", AmountPrompt.append("999999999", 5));
    }

    @Test
    @DisplayName("dialogue lines break between words to fit the box")
    void wrap() {
        var lines = DialogueInterface.wrap("Here are my services. What would you like to do?", 21, String::length);
        assertEquals(List.of("Here are my services.", "What would you like", "to do?"), lines);
        lines.forEach(line -> assertTrue(line.length() <= 21));
    }

    @Test
    @DisplayName("a word longer than the line gets a line of its own")
    void longWord() {
        assertEquals(List.of("a", "supercalifragilistic", "b"), DialogueInterface.wrap("a supercalifragilistic b", 5, String::length));
    }
}
