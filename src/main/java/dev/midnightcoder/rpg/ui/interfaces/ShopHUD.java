package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.content.shop.Shop;
import dev.midnightcoder.rpg.content.shop.ShopTrading;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.ui.container.Slot;
import dev.midnightcoder.rpg.ui.container.SlotBinding;
import dev.midnightcoder.rpg.ui.container.TextButtons;
import dev.midnightcoder.rpg.util.ItemId;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The shop screen: what the shop has for sale. Closes when the player walks away from the shopkeeper.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class ShopHUD extends UIPanel {
    private static final int COLUMNS = 8;
    private static final int ROWS = 5;
    private static final int SLOT_PITCH = 44;
    private static final int GRID_LEFT = 14;
    private static final int GRID_TOP = 44;
    private static final int STAY_DISTANCE = 3;
    private static final Color BACKGROUND = new Color(45, 38, 30, 240);
    private static final Color BORDER = new Color(200, 170, 90);

    private final Player player;
    private final List<Slot> slots = new ArrayList<>();
    private final TextButtons buttons;
    private final Font titleFont = new Font("Verdana", Font.BOLD, 16);
    private final Font hintFont = new Font("Verdana", Font.PLAIN, 12);

    private Shop shop;
    private NPC shopkeeper;

    public ShopHUD(Player player, GameScreen gameScreen, AWTMouseInputHandler mouse, ShopTrading trading) {
        super(new Vec2i(212, 120), new Vec2i(GRID_LEFT * 2 + COLUMNS * SLOT_PITCH - 4, GRID_TOP + ROWS * SLOT_PITCH + 34));
        this.player = player;
        for (var index = 0; index < COLUMNS * ROWS; index++) {
            var cell = index;
            var x = position.getX() + GRID_LEFT + (cell % COLUMNS) * SLOT_PITCH;
            var y = position.getY() + GRID_TOP + (cell / COLUMNS) * SLOT_PITCH;
            var binding = new SlotBinding(
                () -> stockItem(cell),
                _ -> ShopTrading.BUY_OPTIONS,
                _ -> Optional.of(ShopTrading.BUY_OPTIONS.getFirst()),
                option -> trading.onStockOption(shop, cell, option)
            );
            slots.add(new Slot(new Vec2i(x, y), 40, binding, gameScreen, mouse));
        }
        buttons = new TextButtons(mouse);
        var right = position.getX() + size.getWidth() - GRID_LEFT;
        buttons.add(new Rectangle(right - 22, position.getY() + 8, 22, 22), "X", this::close);
    }

    private Item stockItem(int cell) {
        if (shop == null || cell >= shop.getStock().size()) {
            return null;
        }
        var line = shop.getStock().get(cell);
        return new Item(line.getDefinition(), line.getAmount());
    }

    public void open(Shop shop, NPC shopkeeper) {
        this.shop = shop;
        this.shopkeeper = shopkeeper;
        if (!isVisible()) {
            display();
        }
    }

    public void close() {
        shop = null;
        shopkeeper = null;
        if (isVisible()) {
            display();
        }
    }

    /**
     * @return the open shop, or {@code null} while the shop screen is closed
     */
    public Shop getShop() {
        return isVisible() ? shop : null;
    }

    @Override
    public void update() {
        if (!isVisible()) {
            return;
        }
        if (shop == null || (shopkeeper != null && !shopkeeper.entityWithinDist(shopkeeper, STAY_DISTANCE, player))) {
            close();
            return;
        }
        slots.forEach(slot -> slot.update(this));
        buttons.update();
    }

    @Override
    public void render(Renderer renderer) {
        if (!isVisible() || shop == null) {
            return;
        }
        var g2d = renderer.getGraphics2D();
        g2d.setColor(BACKGROUND);
        g2d.fillRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());
        g2d.setColor(BORDER);
        g2d.drawRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());

        renderer.setFont(titleFont);
        renderer.setColor(BORDER);
        renderer.renderText(shop.getDefinition().getName(), position.getX() + GRID_LEFT, position.getY() + 28);
        slots.forEach(slot -> slot.render(renderer));
        buttons.render(renderer);

        renderer.setFont(hintFont);
        renderer.setColor(Color.WHITE);
        var coins = "Your coins: %,d".formatted(player.getBackpack().count(ItemId.COINS));
        renderer.renderText(coins, position.getX() + GRID_LEFT, position.getY() + size.getHeight() - 10);
        var hint = "Right-click to buy or sell";
        var hintWidth = g2d.getFontMetrics(hintFont).stringWidth(hint);
        renderer.renderText(hint, position.getX() + size.getWidth() - GRID_LEFT - hintWidth, position.getY() + size.getHeight() - 10);
    }
}
