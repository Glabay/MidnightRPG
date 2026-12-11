package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.rpg.entity.combat.CombatStyle;
import dev.midnightcoder.rpg.entity.combat.CombatType;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import java.util.List;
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

    public CombatHUD(Player player, AWTMouseInputHandler mouse) {
        super(player, mouse);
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
        var combatType = player.getCombat().getCombatType();
        return combatType == CombatType.MAGIC ? List.of() : CombatStyle.forType(combatType);
    }

    @Override
    protected List<String> getEntries() {
        if (player.getCombat().getCombatType() == CombatType.MAGIC) {
            return List.of("Autocasting " + player.getCombat().getAutocastSpell().getName());
        }
        return getStyles().stream().map(CombatStyle::getDisplayName).toList();
    }

    @Override
    protected int getSelectedIndex() {
        return getStyles().indexOf(player.getCombat().getStyle());
    }

    @Override
    protected void onSelect(int index) {
        var styles = getStyles();
        if (index < styles.size()) {
            player.getCombat().setStyle(styles.get(index));
        }
    }

    @Override
    protected String getFooter() {
        if (player.getCombat().getCombatType() == CombatType.MAGIC) {
            return "Trains: Magic";
        }
        return "Trains: " + player.getCombat().getStyle().getTrainedSkills().stream()
            .map(SkillType::getDisplayName)
            .collect(Collectors.joining(", "));
    }
}
