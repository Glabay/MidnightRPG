package dev.midnightcoder.server.item;

import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Every item in the server's cache, read once at start-up and never changed.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ItemDefinitions {
    private static final Logger log = LoggerFactory.getLogger(ItemDefinitions.class);

    private final Map<Integer, ItemDefinition> items;

    public ItemDefinitions(List<ItemDefinition> items) {
        this.items = items.stream()
            .collect(Collectors.toUnmodifiableMap(ItemDefinition::getId, Function.identity()));
    }

    public static ItemDefinitions load(Path cacheFile) throws IOException, SQLException {
        var items = DatabaseManager.readOnly(cacheFile)
            .loadItems();
        log.info("Loaded {} items", items.size());
        return new ItemDefinitions(items);
    }

    public Optional<ItemDefinition> definition(int itemId) {
        return Optional.ofNullable(items.get(itemId));
    }

    /** @return a stack of the item, or nothing when there's no such item or the amount isn't positive */
    public Optional<Item> stack(int itemId, int amount) {
        return amount > 0
            ? definition(itemId).map(definition -> new Item(definition, amount))
            : Optional.empty();
    }
}
