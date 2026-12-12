package dev.midnightcoder.shared.inventory;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.combat.CombatType;
import dev.midnightcoder.shared.inventory.container.Equipment;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link Equipment} swapping, ammunition and combat bonuses.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Equipment Tests")
class EquipmentTest {
    private Equipment equipment;

    private static ItemDefinition wearable(int id, EquipmentSlot slot) {
        var definition = new ItemDefinition(id);
        definition.setEquippable(true);
        definition.setEquipSlot(slot.ordinal());
        return definition;
    }

    private static Item arrows(int quantity) {
        var definition = wearable(29, EquipmentSlot.QUIVER);
        definition.setStackable(true);
        return new Item(definition, quantity);
    }

    @BeforeEach
    void setUp() {
        equipment = new Equipment();
    }

    @Test
    @DisplayName("equipping returns the item it replaces")
    void equipSwaps() {
        var sword = new Item(wearable(3, EquipmentSlot.WEAPON), 1);
        var bow = new Item(wearable(28, EquipmentSlot.WEAPON), 1);
        assertTrue(equipment.equip(sword).isEmpty());
        assertSame(sword, equipment.equip(bow).orElseThrow());
        assertSame(bow, equipment.getEquippedItem(EquipmentSlot.WEAPON));
    }

    @Test
    @DisplayName("more of the same ammunition tops up the quiver")
    void ammunitionStacks() {
        equipment.equip(arrows(10));
        assertTrue(equipment.equip(arrows(5)).isEmpty());
        assertEquals(15, equipment.getEquippedItem(EquipmentSlot.QUIVER).getQuantity());
    }

    @Test
    @DisplayName("refuses items that cannot be worn")
    void rejectsUnequippable() {
        assertThrows(IllegalArgumentException.class, () -> equipment.equip(new Item(new ItemDefinition(10), 1)));
    }

    @Test
    @DisplayName("firing the last arrow empties the quiver")
    void consumeEmptiesSlot() {
        equipment.equip(arrows(2));
        assertTrue(equipment.consume(EquipmentSlot.QUIVER, 1));
        assertTrue(equipment.consume(EquipmentSlot.QUIVER, 1));
        assertNull(equipment.getEquippedItem(EquipmentSlot.QUIVER));
        assertFalse(equipment.consume(EquipmentSlot.QUIVER, 1));
    }

    @Test
    @DisplayName("bonuses add up across worn items")
    void bonusesSum() {
        var sword = wearable(3, EquipmentSlot.WEAPON);
        sword.setOffAccuracy(4);
        sword.setOffMelee(5);
        var helmet = wearable(40, EquipmentSlot.HEAD);
        helmet.setOffAccuracy(1);
        helmet.setDefMelee(3);
        equipment.equip(new Item(sword, 1));
        equipment.equip(new Item(helmet, 1));

        var bonuses = equipment.getBonuses();
        assertEquals(5 + 5, bonuses.attackBonus(CombatType.MELEE));
        assertEquals(5, bonuses.attackBonus(CombatType.RANGED));
        assertEquals(3, bonuses.defenceBonus(CombatType.MELEE));
    }
}
