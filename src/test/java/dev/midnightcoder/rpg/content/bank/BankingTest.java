package dev.midnightcoder.rpg.content.bank;

import dev.midnightcoder.rpg.util.AmountOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for reading the amount out of a bank option.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Banking Tests")
class BankingTest {

    @Test
    @DisplayName("fixed amounts")
    void fixedAmounts() {
        assertEquals(1, AmountOption.parse("Withdraw-1").getAsInt());
        assertEquals(5, AmountOption.parse("Deposit-5").getAsInt());
        assertEquals(10, AmountOption.parse("Withdraw-10").getAsInt());
    }

    @Test
    @DisplayName("All moves everything and X asks the player")
    void allAndX() {
        assertEquals(AmountOption.ALL, AmountOption.parse("Deposit-All").getAsInt());
        assertTrue(AmountOption.parse("Withdraw-X").isEmpty());
    }

    @Test
    @DisplayName("recognises transfer options but not others")
    void transferOptions() {
        assertTrue(Banking.isTransferOption("Deposit-All"));
        assertTrue(Banking.isTransferOption("withdraw-x"));
        assertFalse(Banking.isTransferOption("Examine"));
        assertFalse(Banking.isTransferOption("Drop"));
    }

    @Test
    @DisplayName("every listed option other than Examine has an amount or asks for one")
    void listedOptionsParse() {
        for (var option : Banking.WITHDRAW_OPTIONS.subList(0, 5)) {
            assertDoesNotThrow(() -> AmountOption.parse(option));
        }
        for (var option : Banking.DEPOSIT_OPTIONS.subList(0, 5)) {
            assertDoesNotThrow(() -> AmountOption.parse(option));
        }
    }
}
