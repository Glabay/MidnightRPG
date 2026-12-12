package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.rpg.client.ClientContainers;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.rpg.ui.container.TextButtons;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.content.bank.Banking;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.inventory.container.Bank;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.ui.container.Slot;
import dev.midnightcoder.rpg.ui.container.SlotBinding;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The bank screen: the player's banked items a page at a time, with page and Deposit backpack buttons.
 * The rules close it when the player walks away from the banker.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class BankHUD extends UIPanel {
    static final int COLUMNS = 8;
    static final int ROWS = 6;
    static final int PAGE_SIZE = COLUMNS * ROWS;
    private static final int SLOT_PITCH = 44;
    private static final int GRID_LEFT = 14;
    private static final int GRID_TOP = 44;
    private static final Color BACKGROUND = new Color(45, 38, 30, 240);
    private static final Color BORDER = new Color(200, 170, 90);

    private final Player player;
    private final ClientContainers containers;
    private final AWTMouseInputHandler mouse;
    private final List<Slot> slots = new ArrayList<>();
    private final TextButtons buttons;
    private final Font titleFont = new Font("Verdana", Font.BOLD, 16);
    private final Font buttonFont = new Font("Verdana", Font.PLAIN, 12);

    private int page;

    public BankHUD(Player player, GameScreen gameScreen, AWTMouseInputHandler mouse, Banking banking) {
        super(new Vec2i(212, 110), new Vec2i(GRID_LEFT * 2 + COLUMNS * SLOT_PITCH - 4, 384));
        this.player = player;
        this.containers = gameScreen.getContainers();
        this.mouse = mouse;
        createSlots(gameScreen, banking);
        this.buttons = new TextButtons(mouse);
        createButtons(banking);
    }

    static int pageCount(int stacks) {
        return Math.max(1, (Math.max(stacks, 1) + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private void createSlots(GameScreen gameScreen, Banking banking) {
        for (var index = 0; index < PAGE_SIZE; index++) {
            var cell = index;
            var x = position.getX() + GRID_LEFT + (cell % COLUMNS) * SLOT_PITCH;
            var y = position.getY() + GRID_TOP + (cell / COLUMNS) * SLOT_PITCH;
            var binding = new SlotBinding(
                () -> containers.get(ContainerKind.BANK, page * PAGE_SIZE + cell),
                _ -> Banking.WITHDRAW_OPTIONS,
                _ -> Optional.of(Banking.WITHDRAW_OPTIONS.getFirst()),
                option -> banking.withdraw(player, page * PAGE_SIZE + cell, option)
            );
            slots.add(new Slot(new Vec2i(x, y), 40, binding, gameScreen, mouse));
        }
    }

    private void createButtons(Banking banking) {
        var left = position.getX() + GRID_LEFT;
        var right = position.getX() + size.getWidth() - GRID_LEFT;
        var footer = position.getY() + GRID_TOP + ROWS * SLOT_PITCH + 6;
        buttons.add(new Rectangle(left, footer, 70, 24), "< Prev", () -> turnPage(-1));
        buttons.add(new Rectangle(right - 70, footer, 70, 24), "Next >", () -> turnPage(1));
        buttons.add(new Rectangle(left, footer + 32, right - left, 24), "Deposit backpack", () -> banking.depositBackpack(player));
        buttons.add(new Rectangle(right - 22, position.getY() + 8, 22, 22), "X", () -> player.getInterfaces().closeWindow());
    }

    public void open() {
        page = 0;
        visible = true;
    }

    public void close() {
        visible = false;
    }

    private void turnPage(int step) {
        var pages = pageCount(containers.size(ContainerKind.BANK));
        page = Math.floorMod(page + step, pages);
    }

    @Override
    public void update() {
        if (!isVisible()) {
            return;
        }
        page = Math.min(page, pageCount(containers.size(ContainerKind.BANK)) - 1);
        slots.forEach(slot -> slot.update(this));
        buttons.update();
    }

    @Override
    public void render(Renderer renderer) {
        if (!isVisible()) {
            return;
        }
        var g2d = renderer.getGraphics2D();
        g2d.setColor(BACKGROUND);
        g2d.fillRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());
        g2d.setColor(BORDER);
        g2d.drawRect(position.getX(), position.getY(), size.getWidth(), size.getHeight());

        renderer.setFont(titleFont);
        renderer.setColor(BORDER);
        renderer.renderText("Bank", position.getX() + GRID_LEFT, position.getY() + 28);
        var used = "%d / %d".formatted(containers.size(ContainerKind.BANK), Bank.CAPACITY);
        renderer.renderText(used, getTextCentered(renderer, used), position.getY() + 28);

        slots.forEach(slot -> slot.render(renderer));
        buttons.render(renderer);

        renderer.setFont(buttonFont);
        renderer.setColor(Color.WHITE);
        var pageText = "Page %d of %d".formatted(page + 1, pageCount(containers.size(ContainerKind.BANK)));
        renderer.renderText(pageText, getTextCentered(renderer, pageText), position.getY() + GRID_TOP + ROWS * SLOT_PITCH + 23);
    }
}
