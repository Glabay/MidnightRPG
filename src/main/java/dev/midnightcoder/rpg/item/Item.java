package dev.midnightcoder.rpg.item;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.engine.entity.item.GameItem;
import dev.midnightcoder.engine.renderer.graphics.Texture;
import dev.midnightcoder.rpg.assets.CacheImages;

import java.util.Optional;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-03
 */
public class Item extends GameItem {
    private final ItemDefinition definition;
    private int quantity;

    public Item(int itemId, int quantity) {
        this(CacheReader.getInstance().getItemDefinition(itemId)
            .orElseThrow(() -> new IllegalArgumentException("Invalid item ID: " + itemId)), quantity);
    }

    public Item(ItemDefinition definition, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Item quantity must be positive: " + quantity);
        }
        this.definition = definition;
        this.quantity = quantity;
    }

    public static Item of(int itemId) {
        return of(itemId, 1);
    }

    public static Item of(int itemId, int quantity) {
        return new Item(itemId, quantity);
    }

    /**
     *
     * @param amount - Amount to add to the item stack
     * @return The amount that was left after adding to the item stack
     */
    public int add(int amount) {
        if ((long) quantity + amount > Integer.MAX_VALUE) {
            var overflow = (long) quantity + amount - Integer.MAX_VALUE;
            quantity = Integer.MAX_VALUE;
            return Math.toIntExact(overflow);
        }
        quantity += amount;
        return 0;
    }

    public int getQuantity() {
        return quantity;
    }

    public int decrease(int amount) {
        if (amount >= quantity) {
            amount = quantity;
        }
        return quantity -= amount;
    }

    public int getId() {
        return definition.getId();
    }

    public ItemDefinition getDefinition() {
        return definition;
    }

    public boolean isStackable() {
        return definition.isStackable();
    }

    public Optional<EquipmentSlot> getEquipmentSlot() {
        var slots = EquipmentSlot.values();
        var index = definition.getEquipSlot();
        if (!definition.isEquippable() || index < 0 || index >= slots.length) {
            return Optional.empty();
        }
        return Optional.of(slots[index]);
    }

    public Texture getIcon() {
        return CacheImages.getInstance().getTexture(definition.getSpriteId());
    }

    public String getItemDescription() {
        return getDefinition().getDescription();
    }

    /**
     * The first non-blank backpack action, used for a plain left click.
     */
    public Optional<String> getDefaultAction() {
        for (var action : definition.getBackpackActions()) {
            if (action != null && !action.isBlank()) {
                return Optional.of(action);
            }
        }
        return Optional.empty();
    }

    @Override
    public void update(double delta) {
    }
}
