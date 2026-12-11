package dev.midnightcoder.rpg.util;

import java.util.Locale;
import java.util.OptionalInt;

/**
 * Reads the amount out of options such as Withdraw-5, Deposit-All or Buy-X.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class AmountOption {
    public static final int ALL = Integer.MAX_VALUE;

    private AmountOption() {
    }

    /**
     * @return a number, {@link #ALL}, or empty for "X", where the player is asked
     */
    public static OptionalInt parse(String option) {
        var suffix = option.substring(option.indexOf('-') + 1).strip().toUpperCase(Locale.ROOT);
        return switch (suffix) {
            case "X" -> OptionalInt.empty();
            case "ALL" -> OptionalInt.of(ALL);
            default -> OptionalInt.of(Integer.parseInt(suffix));
        };
    }
}
