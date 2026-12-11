package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import java.util.List;

/**
 * Lists the spells in the cache; clicking one sets it to autocast, clicking it again goes back to the weapon.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class SpellbookHUD extends SelectionListHUD {
    private final List<SpellDefinition> spells;

    public SpellbookHUD(Player player, AWTMouseInputHandler mouse, CacheReader cacheReader) {
        super(player, mouse);
        this.spells = cacheReader.getSpells();
    }

    @Override
    protected int getInventoryIndex() {
        return BottomHUD.Tabs.SPELLBOOK.getSlotId();
    }

    @Override
    protected String getTitle() {
        return "Spellbook";
    }

    @Override
    protected List<String> getEntries() {
        return spells.stream()
            .map(spell -> "%s (Lvl %d)".formatted(spell.getName(), spell.getLevelRequired()))
            .toList();
    }

    @Override
    protected int getSelectedIndex() {
        var autocast = player.getCombat().getAutocastSpell();
        // The cached spell list is immutable, and immutable lists reject indexOf(null).
        return autocast == null ? -1 : spells.indexOf(autocast);
    }

    @Override
    protected void onSelect(int index) {
        var spell = spells.get(index);
        if (spell == player.getCombat().getAutocastSpell()) {
            player.getCombat().setAutocastSpell(null);
            player.sendMessage("You stop autocasting.");
            return;
        }
        if (player.getSkillLevel(SkillType.MAGIC) < spell.getLevelRequired()) {
            player.sendMessage("You need a Magic level of %d to cast %s.".formatted(spell.getLevelRequired(), spell.getName()));
            return;
        }
        player.getCombat().setAutocastSpell(spell);
        player.sendMessage("You will now autocast %s.".formatted(spell.getName()));
    }

    @Override
    protected String getFooter() {
        var spell = player.getCombat().getAutocastSpell();
        return spell == null ? "Click a spell to autocast it" : "Click again to stop";
    }
}
