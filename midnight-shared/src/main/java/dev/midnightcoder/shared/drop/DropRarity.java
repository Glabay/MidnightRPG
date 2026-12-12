package dev.midnightcoder.shared.drop;

import java.util.Arrays;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-09-06
 */
public enum DropRarity {
    ALWAYS(0),
    COMMON(128),
    UNCOMMON(32),
    RARE(8),
    ULTRA(1);

    private final int defaultWeight;

    DropRarity(int defaultWeight) {
        this.defaultWeight = defaultWeight;
    }

    public int getDefaultWeight() {
        return defaultWeight;
    }

    /**
     * Resolves a rarity stored in the cache. Unlike {@link #fromString(String)}, an unknown name is an error
     * rather than a silent Common, so a typo in the cache can't quietly change drop rates.
     *
     * @throws IllegalStateException if the name is not a rarity
     */
    public static DropRarity fromCache(String name) {
        try {
            return valueOf(name.strip().toUpperCase());
        }
        catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("Cache refers to unknown drop rarity: '%s'".formatted(name), e);
        }
    }

    public static DropRarity fromString(String name) {
        if (name == null) return COMMON;
        var clean = name.trim().toUpperCase()
            .replace(" ", "_")
            .replace("-", "_");
        if (clean.equals("ULTRA_RARE") ||
            clean.equals("ULTRARARE")
        ) return ULTRA;

        return Arrays.stream(values())
            .filter(rarity -> rarity.name().equals(clean))
            .findFirst()
            .orElse(COMMON);
    }
}
