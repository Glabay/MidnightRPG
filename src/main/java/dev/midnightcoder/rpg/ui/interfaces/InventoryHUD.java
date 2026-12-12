package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.rpg.content.bank.Banking;
import dev.midnightcoder.rpg.content.shop.ShopTrading;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.rpg.item.ItemOptionHandler;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.ui.container.Slot;
import dev.midnightcoder.rpg.ui.container.SlotBinding;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Shows the player's backpack. The backpack is the source of truth; slots only display and act on it.
 *
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-06
 */
public class InventoryHUD extends Inventory  {
    private static final int ROWS = 5;
    private static final int COLS = 4;

    private final List<Slot> slots = new ArrayList<>();

    public InventoryHUD(Player player, GameScreen gameScreen, AWTMouseInputHandler mouse, ItemOptionHandler optionHandler) {
        super(player);
        font = new Font("Arial", Font.PLAIN, 18);
        background = TextureFactory.createFromImageFile("/ui/inventory.png").image();
        generateSlots(gameScreen, mouse, optionHandler);
    }

    @Override
    protected int getInventoryIndex() {
        return BottomHUD.Tabs.INVENTORY.getSlotId();
    }

    @Override
    public void update() {
        if (visible) {
            slots.forEach(slot -> slot.update(this));
        }
    }

    @Override
    public void render(Renderer renderer) {
        if (visible) {
            renderer.renderImage(background, position.getX(), position.getY(), size.getWidth(), size.getHeight());
            slots.forEach(slot -> slot.render(renderer));
            renderer.setFont(font);
            renderer.setColor(Color.BLACK);
            var string = slots.stream()
                .filter(Slot::isHovered)
                .map(Slot::getItem)
                .filter(Objects::nonNull)
                .findFirst()
                .map(item -> item.getDefinition().getName())
                .orElse("");
            renderer.renderText(string, getTextCentered(renderer, string), position.getY() + size.getHeight() - 20);
        }
    }

    private void generateSlots(GameScreen gameScreen, AWTMouseInputHandler mouse, ItemOptionHandler optionHandler) {
        var padding = 8;
        var slotSize = 40;
        var spacing = slotSize + padding;
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                var index = slots.size();
                var x = position.getX() + padding + (spacing * col) + padding;
                var y = position.getY() + padding + (spacing * row) + padding;
                var binding = new SlotBinding(
                    () -> gameScreen.getContainers().get(ContainerKind.BACKPACK, index),
                    item -> slotOptions(gameScreen, item),
                    item -> defaultOption(gameScreen, item),
                    option -> onOption(gameScreen, optionHandler, index, option)
                );
                slots.add(new Slot(new Vec2i(x, y), slotSize, binding, gameScreen, mouse));
            }
        }
    }

    /**
     * While the bank is open the backpack's options turn into Deposit options.
     */
    private static boolean isBanking(GameScreen gameScreen) {
        return gameScreen.isBankShown();
    }

    /**
     * While a shop is open the backpack's options turn into Sell options.
     */
    private static boolean isTrading(GameScreen gameScreen) {
        return gameScreen.isShopShown();
    }

    private static List<String> slotOptions(GameScreen gameScreen, Item item) {
        if (isBanking(gameScreen)) {
            return Banking.DEPOSIT_OPTIONS;
        }
        return isTrading(gameScreen) ? ShopTrading.SELL_OPTIONS : getBackpackOptions(item);
    }

    private static Optional<String> defaultOption(GameScreen gameScreen, Item item) {
        if (isBanking(gameScreen)) {
            return Optional.of(Banking.DEPOSIT_OPTIONS.getFirst());
        }
        return isTrading(gameScreen) ? Optional.of(ShopTrading.SELL_OPTIONS.getFirst()) : item.getDefaultAction();
    }

    private static void onOption(GameScreen gameScreen, ItemOptionHandler optionHandler, int slot, String option) {
        if (isBanking(gameScreen) && Banking.isTransferOption(option)) {
            gameScreen.getBanking().deposit(gameScreen.getPlayer(), slot, option);
            return;
        }
        if (isTrading(gameScreen) && ShopTrading.isTradeOption(option)) {
            gameScreen.getShopTrading().onBackpackOption(gameScreen.getPlayer(), slot, option);
            return;
        }
        optionHandler.handleBackpackOption(gameScreen.getPlayer(), slot, option);
    }

    private static List<String> getBackpackOptions(Item item) {
        return Arrays.stream(item.getDefinition().getBackpackActions())
            .filter(option -> option != null && !option.isBlank())
            .toList();
    }
}
