package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.client.ClientContainers;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.rpg.item.ItemOptionHandler;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.ui.container.Slot;
import dev.midnightcoder.rpg.ui.container.SlotBinding;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Shows what the player is wearing and the combat bonuses it gives. The equipment container is the source of truth.
 *
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-06
 */
public class EquipmentHUD extends UIPanel {
    private static final String REMOVE_OPTION = "Remove";
    private static final List<String> SLOT_OPTIONS = List.of(REMOVE_OPTION, "Examine");

    private final Player player;
    private final ClientContainers containers;
    private final List<Slot> equipmentSlots = new ArrayList<>();

    private final Font font16;
    private final Font font24;
    private final Color color;

    private int	x = 0;
    private int	y = 0;

    public EquipmentHUD(Player player, GameScreen gameScreen, AWTMouseInputHandler mouse, ItemOptionHandler optionHandler) {
        super(new Vec2i(320, 130), new Vec2i(350, 360));
        this.player = player;
        this.containers = gameScreen.getContainers();
        background = TextureFactory.createFromImageFile("/ui/equipment_inter.png").image();
        font16 = new Font("Verdana", Font.BOLD, 16);
        font24 = new Font("Verdana", Font.PLAIN, 24);
        color = Color.BLACK;
        setPosition();
        addSlots(gameScreen, mouse, optionHandler);
    }

    private void setPosition() {
        x = WindowConfig.getWindowWidth() / 2 - getSize().getWidth() / 2;
        y = WindowConfig.getWindowHeight() / 2 - getSize().getHeight() / 2;
    }

    private void addSlots(GameScreen gameScreen, AWTMouseInputHandler mouse, ItemOptionHandler optionHandler) {
        var padding = 14;
        var slotSize = 32;
        var spacing = padding + slotSize;
        var slots = EquipmentSlot.values();
        for (int i = 0; i < slots.length; i++) {
            var equipmentSlot = slots[i];
            var col = i % 3;
            var row = i / 3;
            var binding = new SlotBinding(
                () -> containers.getEquipped(equipmentSlot),
                _ -> SLOT_OPTIONS,
                _ -> Optional.of(REMOVE_OPTION),
                option -> optionHandler.handleEquipmentOption(player, equipmentSlot, option)
            );
            var position = new Vec2i(x + 10 + (spacing * col) + padding, y + 32 + (spacing * row) + padding);
            equipmentSlots.add(new Slot(position, slotSize, binding, gameScreen, mouse));
        }
    }

    @Override
    public void update() {
        if (visible) {
            equipmentSlots.forEach(slot -> slot.update(this));
        }
    }

    @Override
    public void render(Renderer renderer) {
        if (!visible) {
            return;
        }
        renderer.renderImage(background, position.getX() + 17, position.getY() + 74);
        equipmentSlots.forEach(slot -> slot.render(renderer));
        renderer.setColor(color);

        renderer.setFont(font24);
        renderer.renderText("Equipment", x + 36, y + 28);
        renderer.renderText("Defence", x + 215, y + 28);
        renderer.renderText("Attack", x + 8, y + 260);

        var bonuses = containers.equipmentBonuses();
        renderer.setFont(font16);
        renderStat(renderer, "Accuracy:", bonuses.accuracy(), x + 8, y + 290, 116);
        renderStat(renderer, "Melee:", bonuses.melee(), x + 8, y + 316, 116);
        renderStat(renderer, "Ranged:", bonuses.ranged(), x + 8, y + 342, 116);
        renderStat(renderer, "Magic:", bonuses.magic(), x + 8, y + 368, 116);

        renderStat(renderer, "Melee:", bonuses.defenceMelee(), x + 185, y + 64, 115);
        renderStat(renderer, "Ranged:", bonuses.defenceRanged(), x + 185, y + 95, 115);
        renderStat(renderer, "Magic:", bonuses.defenceMagic(), x + 185, y + 126, 115);
    }

    private static void renderStat(Renderer renderer, String label, int value, int labelX, int labelY, int valueOffset) {
        renderer.renderText(label, labelX, labelY);
        renderer.renderText("%+d".formatted(value), labelX + valueOffset, labelY);
    }
}
