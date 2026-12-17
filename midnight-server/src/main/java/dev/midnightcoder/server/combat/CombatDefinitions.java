package dev.midnightcoder.server.combat;

import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.cache.model.AmmunitionDefinition;
import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.cache.model.WeaponDefinition;
import dev.midnightcoder.server.item.ItemDefinitions;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The cache's weapons, ammunition and spells, as fights on the server read them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class CombatDefinitions {
    private final ItemDefinitions items;
    private final Map<Integer, WeaponDefinition> weapons;
    private final Map<Integer, AmmunitionDefinition> ammunition;
    private final Map<Integer, SpellDefinition> spells;

    public CombatDefinitions(
        ItemDefinitions items, List<WeaponDefinition> weapons, List<AmmunitionDefinition> ammunition,
        List<SpellDefinition> spells
    ) {
        this.items = items;
        this.weapons = weapons.stream()
            .collect(Collectors.toUnmodifiableMap(WeaponDefinition::getItemId, Function.identity(), (first, _) -> first));
        this.ammunition = ammunition.stream()
            .collect(Collectors.toUnmodifiableMap(AmmunitionDefinition::getItemId, Function.identity(), (first, _) -> first));
        this.spells = spells.stream()
            .collect(Collectors.toUnmodifiableMap(SpellDefinition::getId, Function.identity()));
    }

    public static CombatDefinitions load(Path cacheFile, ItemDefinitions items) throws IOException, SQLException {
        var cache = DatabaseManager.readOnly(cacheFile);
        return new CombatDefinitions(items, cache.loadWeapons(), cache.loadAmmunition(), cache.loadSpells());
    }

    /** @return how many ticks the item takes between attacks, if it says */
    public Optional<Integer> attackSpeed(int itemId) {
        return items.definition(itemId)
            .map(ItemDefinition::getAtkSpeed)
            .filter(ticks -> ticks > 0);
    }

    public Optional<WeaponDefinition> weapon(int itemId) {
        return Optional.ofNullable(weapons.get(itemId));
    }

    public Optional<AmmunitionDefinition> ammunition(int itemId) {
        return Optional.ofNullable(ammunition.get(itemId));
    }

    public Optional<SpellDefinition> spell(int spellId) {
        return Optional.ofNullable(spells.get(spellId));
    }
}
