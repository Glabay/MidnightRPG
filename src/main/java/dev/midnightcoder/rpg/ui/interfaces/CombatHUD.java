package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.rpg.client.ClientStats;
import dev.midnightcoder.rpg.entity.combat.CombatStyle;
import dev.midnightcoder.rpg.entity.combat.CombatType;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Lets the player pick the combat style for the weapon they are wielding.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class CombatHUD extends SelectionListHUD {
    private final ClientStats stats;
    private final List<SpellDefinition> spells;
    private final Consumer<CombatStyle> onChoose;

    /**
     * @param onChoose asks the game to switch to the style picked
     */
    public CombatHUD(Player player, AWTMouseInputHandler mouse, ClientStats stats, CacheReader cacheReader,
                     Consumer<CombatStyle> onChoose) {
        super(player, mouse);
        this.stats = stats;
        this.spells = cacheReader.getSpells();
        this.onChoose = onChoose;
    }

    @Override
    protected int getInventoryIndex() {
        return BottomHUD.Tabs.COMBAT.getSlotId();
    }

    @Override
    protected String getTitle() {
        return "Combat";
    }

    private List<CombatStyle> getStyles() {
        var combatType = stats.getCombat().type();
        return combatType == CombatType.MAGIC ? List.of() : CombatStyle.forType(combatType);
    }

    @Override
    protected List<String> getEntries() {
        if (stats.getCombat().type() == CombatType.MAGIC) {
            var spellId = stats.getCombat().autocastSpellId();
            var name = spells.stream().filter(spell -> spell.getId() == spellId).map(SpellDefinition::getName)
                .findFirst().orElse("a spell");
            return List.of("Autocasting " + name);
        }
        return getStyles().stream().map(CombatStyle::getDisplayName).toList();
    }

    @Override
    protected int getSelectedIndex() {
        var style = stats.getCombat().style();
        return style == null ? -1 : getStyles().indexOf(style);
    }

    @Override
    protected void onSelect(int index) {
        var styles = getStyles();
        if (index < styles.size()) {
            onChoose.accept(styles.get(index));
        }
    }

    @Override
    protected String getFooter() {
        var combat = stats.getCombat();
        if (combat.type() == CombatType.MAGIC) {
            return "Trains: Magic";
        }
        if (combat.style() == null) {
            return "";
        }
        return "Trains: " + combat.style().getTrainedSkills().stream()
            .map(SkillType::getDisplayName)
            .collect(Collectors.joining(", "));
    }
}
