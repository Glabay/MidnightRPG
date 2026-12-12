package dev.midnightcoder.rpg.ui.container;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Optional;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-06
 */
public class Slot extends Rectangle {
    /** For slots that never hold an item, such as skill entries. */
    public static final SlotBinding EMPTY_BINDING = new SlotBinding(() -> null, _ -> List.of(), _ -> Optional.empty(), _ -> {});

    private final int size;
    private final GameScreen gameScreen;
    private final AWTMouseInputHandler mouse;
    private final SlotBinding binding;

    private final BufferedImage blankSlot;
    private final Vec2i position;
    private final Font slotFont;

    protected boolean inside = false;
    protected boolean ignorePressed = false;

    public Slot(Vec2i position, int size, SlotBinding binding, GameScreen gameScreen, AWTMouseInputHandler mouse) {
        this.position = position;
        this.size = size;
        this.binding = binding;
        this.gameScreen = gameScreen;
        this.mouse = mouse;
        this.blankSlot = TextureFactory.createFromImageFile("/items/blankInvSlot.png").image();
        this.slotFont = new Font("Arial", Font.BOLD, 11);

        setBounds(position.getX(), position.getY(), 32, 32);
    }

    public void update(UIPanel panel) {
        var leftMouseButtonDown = mouse.getButton() == MouseEvent.BUTTON1;
        var rightMouseButtonDown = mouse.getButton() == MouseEvent.BUTTON3;
        if (!contains(new Point(mouse.getX(), mouse.getY()))) {
            if (inside) {
                panel.setMousePressed(false);
            }
            inside = false;
            return;
        }
        if (!inside)
            ignorePressed = leftMouseButtonDown;
        inside = true;

        var item = getItem();
        if (item == null)
            return;

        if (rightMouseButtonDown && !panel.isMousePressed() && !ignorePressed) {
            openContextMenu(item);
            panel.setMousePressed(false);
        }
        else if (leftMouseButtonDown && !panel.isMousePressed() && !ignorePressed) {
            panel.setMousePressed(true);
        }
        else if (!leftMouseButtonDown && panel.isMousePressed()) {
            binding.defaultOption().apply(item).ifPresent(binding.onOption());
            panel.setMousePressed(false);
        }
    }

    private void openContextMenu(Item item) {
        var contextMenu = gameScreen.getContextMenu()
            .newMenu()
            .setPosition(new Vec2i(mouse.getX(), mouse.getY()))
            .withTitle("Choose")
            .withSelectedEntity(option -> binding.onOption().accept(option))
            .withOptions(binding.options().apply(item).toArray(new String[0]));

        contextMenu.init();

        if (contextMenu.getPosition().getX() + contextMenu.getSize().getWidth() > WindowConfig.getWindowWidth()) {
            contextMenu.setPosition(new Vec2i(WindowConfig.getWindowWidth() - contextMenu.getSize().getWidth(), contextMenu.getPosition().getY()));
            // reload the menu
            contextMenu.init();
        }

        if (!contextMenu.isDisplayed())
            contextMenu.display();
    }

    /**
     * Shortens big stacks so the number fits the slot: 99,999 stays as is, then thousands (K), then millions (M).
     */
    public static String formatQuantity(int quantity) {
        if (quantity < 100_000) {
            return String.valueOf(quantity);
        }
        if (quantity < 10_000_000) {
            return quantity / 1_000 + "K";
        }
        return quantity / 1_000_000 + "M";
    }

    public void render(Renderer renderer) {
        renderer.drawRectangle(position, size, size, Color.WHITE);
        renderer.setFont(slotFont);
        var item = getItem();
        if (item != null) {
            renderer.renderImage(CacheImages.getInstance().itemIcon(item).image(), (int) getX() + 4, (int) getY() + 4);
            if (item.getQuantity() > 1) {
                renderer.renderText(formatQuantity(item.getQuantity()), (int) getX() + 26, (int) getY() + 36);
            }
        }
        else renderer.renderImage(blankSlot, (int) getX(), (int) getY());
    }

    public Item getItem() {
        return binding.item().get();
    }

    public int getSlotSize() {
        return this.size;
    }

    /** @return whether the mouse is over the slot */
    public boolean isHovered() {
        return inside;
    }

    public boolean hasAnItem() {
        return getItem() != null;
    }

    public Vec2i getPos() {
        return position;
    }
}
