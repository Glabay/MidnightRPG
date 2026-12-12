package dev.midnightcoder.rpg.ui.container;

import dev.midnightcoder.shared.item.Item;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Connects a UI slot to the container slot it shows, so the slot always renders the model's current item
 * and sends the chosen option back to the model.
 *
 * @param item          reads the item currently in the slot, or {@code null}
 * @param options       the right-click options for an item
 * @param defaultOption the left-click option for an item, if it has one
 * @param onOption      carries out an option on this slot
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record SlotBinding(
    Supplier<Item> item,
    Function<Item, List<String>> options,
    Function<Item, Optional<String>> defaultOption,
    Consumer<String> onOption
) {
}
