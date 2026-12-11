package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Side panel listing what the player can make at a station or from an item, a page at a time.
 * Picking an entry hands the recipe back to whoever opened the menu and returns to the backpack.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class MakeMenuHUD extends SelectionListHUD {
    /** Rows of recipes per page; the row under them is the page switch. */
    static final int PAGE_SIZE = 6;
    static final String NEXT_PAGE = "Next page...";

    private final GameScreen gameScreen;
    private final CacheReader cacheReader;

    private String verb = "";
    private List<SkillRecipeDefinition> recipes = List.of();
    private final IntConsumer onChoose;
    private int page;

    /**
     * @param onChoose gets the place, in the list offered, of what the player picks
     */
    public MakeMenuHUD(Player player, AWTMouseInputHandler mouse, GameScreen gameScreen, CacheReader cacheReader,
                       IntConsumer onChoose) {
        super(player, mouse);
        this.gameScreen = gameScreen;
        this.cacheReader = cacheReader;
        this.onChoose = onChoose;
    }

    public void open(String verb, List<SkillRecipeDefinition> recipes) {
        this.verb = verb;
        this.recipes = List.copyOf(recipes);
        this.page = 0;
        if (!isVisible()) {
            display();
        }
    }

    static int pageCount(int entries) {
        return Math.max(1, (entries + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    static <T> List<T> pageOf(List<T> entries, int page) {
        var from = Math.min(page * PAGE_SIZE, entries.size());
        return entries.subList(from, Math.min(from + PAGE_SIZE, entries.size()));
    }

    @Override
    protected int getInventoryIndex() {
        return BottomHUD.Tabs.INVENTORY.getSlotId();
    }

    @Override
    protected String getTitle() {
        return verb.isEmpty() ? "Make" : verb.substring(0, 1).toUpperCase() + verb.substring(1).toLowerCase() + " what?";
    }

    @Override
    protected List<String> getEntries() {
        var entries = new ArrayList<String>();
        pageOf(recipes, page).forEach(recipe -> entries.add(describe(recipe)));
        if (pageCount(recipes.size()) > 1) {
            entries.add(NEXT_PAGE);
        }
        return entries;
    }

    private String describe(SkillRecipeDefinition recipe) {
        var name = cacheReader.getItemDefinition(recipe.getOutputItemId()).map(ItemDefinition::getName).orElse("Unknown");
        var amount = recipe.getOutputAmount() > 1 ? recipe.getOutputAmount() + " x " : "";
        return "Lv %d  %s%s".formatted(recipe.getLevelRequired(), amount, name);
    }

    @Override
    protected int getSelectedIndex() {
        return -1;
    }

    @Override
    protected void onSelect(int index) {
        var shown = pageOf(recipes, page);
        if (index >= shown.size()) {
            page = (page + 1) % pageCount(recipes.size());
            return;
        }
        gameScreen.getInventoryHUD().display();
        onChoose.accept(page * PAGE_SIZE + index);
    }

    @Override
    protected String getFooter() {
        var pages = pageCount(recipes.size());
        return pages > 1 ? "Page %d of %d".formatted(page + 1, pages) : "Click something to make it";
    }
}
