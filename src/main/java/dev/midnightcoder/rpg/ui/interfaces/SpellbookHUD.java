package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.rpg.client.ClientStats;
import dev.midnightcoder.rpg.entity.mob.player.Player;

import java.util.List;
import java.util.function.IntConsumer;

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
    private final ClientStats stats;
    private final IntConsumer onChoose;

    /**
     * @param onChoose asks the game to start or stop autocasting the spell with this id
     */
    public SpellbookHUD(Player player, AWTMouseInputHandler mouse, CacheReader cacheReader, ClientStats stats,
                        IntConsumer onChoose) {
        super(player, mouse);
        this.spells = cacheReader.getSpells();
        this.stats = stats;
        this.onChoose = onChoose;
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
        var autocast = stats.getCombat().autocastSpellId();
        for (var index = 0; index < spells.size(); index++) {
            if (spells.get(index).getId() == autocast) {
                return index;
            }
        }
        return -1;
    }

    @Override
    protected void onSelect(int index) {
        onChoose.accept(spells.get(index).getId());
    }

    @Override
    protected String getFooter() {
        return getSelectedIndex() < 0 ? "Click a spell to autocast it" : "Click again to stop";
    }
}
