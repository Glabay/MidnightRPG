package dev.midnightcoder.server.item;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Whose items are whose: each logged-in player's containers, from login until they leave, when they are handed
 * back to be kept. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ItemRules<K> {

    /** A player's items and the account they belong to. */
    public record Owned(long accountId, PlayerItems items) {
    }

    private final ItemDefinitions definitions;
    private final Map<K, Owned> players = new HashMap<>();

    public ItemRules(ItemDefinitions definitions) {
        this.definitions = definitions;
    }

    /** Gives a player who just logged in their stored items, or the starter pack for a new character. */
    public PlayerItems enter(K key, long accountId, boolean newAccount, List<StoredItem> stored) {
        var items = newAccount ? PlayerItems.starter(definitions) : PlayerItems.restore(definitions, stored);
        players.put(key, new Owned(accountId, items));
        return items;
    }

    public Optional<Owned> owned(K key) {
        return Optional.ofNullable(players.get(key));
    }

    /** @return the items of a player who is leaving, to be kept */
    public Optional<Owned> leave(K key) {
        return Optional.ofNullable(players.remove(key));
    }
}
