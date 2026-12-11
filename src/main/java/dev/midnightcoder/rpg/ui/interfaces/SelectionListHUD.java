package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.entity.mob.player.Player;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * A side panel showing a titled list of choices with one highlighted, chosen by clicking a row.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public abstract class SelectionListHUD extends Inventory {
    private static final int ROW_HEIGHT = 30;
    private static final int LIST_TOP = 48;
    private static final Color TITLE_COLOR = new Color(0, 255, 255);
    private static final Color SELECTED_COLOR = new Color(255, 200, 0);

    private final AWTMouseInputHandler mouse;
    private final Font rowFont = new Font("Verdana", Font.PLAIN, 15);
    private final Font footerFont = new Font("Verdana", Font.PLAIN, 12);

    private int pressedRow = -1;

    protected SelectionListHUD(Player player, AWTMouseInputHandler mouse) {
        super(player);
        this.mouse = mouse;
        font = new Font("Verdana", Font.PLAIN, 26);
        background = TextureFactory.createFromImageFile("/ui/inventory.png").image();
    }

    protected abstract String getTitle();

    protected abstract List<String> getEntries();

    /**
     * @return the highlighted row, or -1 for none
     */
    protected abstract int getSelectedIndex();

    protected abstract void onSelect(int index);

    /**
     * Extra information shown under the list, such as what the selection does.
     */
    protected String getFooter() {
        return "";
    }

    @Override
    public void update() {
        if (!visible) {
            return;
        }
        var row = getRowAt(mouse.getX(), mouse.getY());
        if (mouse.getButton() == MouseEvent.BUTTON1) {
            if (pressedRow < 0) {
                pressedRow = row;
            }
            return;
        }
        if (pressedRow >= 0 && pressedRow == row) {
            onSelect(row);
        }
        pressedRow = -1;
    }

    private int getRowAt(int mouseX, int mouseY) {
        if (mouseX < position.getX() || mouseX > position.getX() + size.getWidth()) {
            return -1;
        }
        var offset = mouseY - (position.getY() + LIST_TOP);
        if (offset < 0) {
            return -1;
        }
        var row = offset / ROW_HEIGHT;
        return row < getEntries().size() ? row : -1;
    }

    @Override
    public void render(Renderer renderer) {
        if (!visible) {
            return;
        }
        renderer.renderImage(background, position.getX(), position.getY(), size.getWidth(), size.getHeight());
        renderer.setFont(font);
        renderer.setColor(TITLE_COLOR);
        renderer.renderText(getTitle(), getTextCentered(renderer, getTitle()), position.getY() + 30);
        renderer.drawRectangle(new Vec2i(position.getX() + 6, position.getY() + 34), size.getWidth() - 14, 1, TITLE_COLOR);

        renderer.setFont(rowFont);
        var entries = getEntries();
        for (int i = 0; i < entries.size(); i++) {
            var rowY = position.getY() + LIST_TOP + i * ROW_HEIGHT;
            var selected = i == getSelectedIndex();
            if (selected) {
                renderer.drawRectangle(new Vec2i(position.getX() + 10, rowY + 2), size.getWidth() - 24, ROW_HEIGHT - 4, SELECTED_COLOR);
            }
            renderer.setColor(selected ? SELECTED_COLOR : Color.WHITE);
            renderer.renderText(entries.get(i), position.getX() + 18, rowY + 20);
        }

        renderer.setFont(footerFont);
        renderer.setColor(Color.WHITE);
        renderer.renderText(getFooter(), position.getX() + 12, position.getY() + size.getHeight() - 14);
    }
}
