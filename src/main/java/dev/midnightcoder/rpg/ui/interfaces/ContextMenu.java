package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.ui.container.ContextOption;
import dev.midnightcoder.rpg.util.MenuActionable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-14
 */
public class ContextMenu extends UIPanel {
    private static final Logger logger = LoggerFactory.getLogger(ContextMenu.class);
    private final List<ContextOption> menuOptions = new ArrayList<>();

    private final Font menuFont;

    private Player player;
    private String[] menuOpts;
    private String title;
    private MenuActionable selectedEntity;
    private Color titleColor = Color.WHITE;

    private int width = 75;
    private int height;

    public ContextMenu(Player player) {
        super(new Vec2i(0, 0), new Vec2i(118, 32));
        this.player = player;
        background = TextureFactory.createFromImageFile("/ui/blank_interface.png").image();
        menuFont = new Font("Verdana", Font.ITALIC, 17);
    }

    public ContextMenu newMenu() {
        this.titleColor = Color.WHITE;
        this.selectedEntity = null;
        this.title = null;
        this.menuOpts = null;
        return this;
    }

    /** Titles the menu with what was clicked, in the colour for its kind. */
    public ContextMenu forTarget(String name, Color color) {
        this.title = name;
        this.titleColor = color;
        return this;
    }

    public ContextMenu withSelectedEntity(MenuActionable entity) {
        this.selectedEntity = entity;
        return this;
    }

    public ContextMenu withOptions(String[] menuOpts) {
        this.menuOpts = menuOpts;
        return this;
    }

    public ContextMenu withTitle(String title) {
        this.title = title;
        return this;
    }

    public ContextMenu setPosition(Vec2i position) {
        this.position = position;
        return this;
    }

    public void init() {
        width = fittingWidth();
        height = Math.max(80, menuOpts.length * 32);

        if (!menuOptions.isEmpty()) menuOptions.clear();

        for (int i = 0; i < menuOpts.length; i++) {
            if (menuOpts[i] != null) {
                if (menuOpts[i].isEmpty() || menuOpts[i].isBlank())
                    continue;

                menuOptions.add(new ContextOption(selectedEntity, i, width, new Vec2i(position.getX(), position.getY() + 50 + (26 * (i - 1))), menuOpts[i]));
            }
        }
    }

    /** @return wide enough for the title and every option as they are drawn, and never narrower than 75 */
    private int fittingWidth() {
        var graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            var widest = graphics.getFontMetrics(menuFont).stringWidth(title != null ? title : "Choose") + 16;
            var options = graphics.getFontMetrics(ContextOption.OPTION_FONT);
            for (var option : menuOpts) {
                if (option != null && !option.isBlank()) {
                    widest = Math.max(widest, options.stringWidth(option) + 12);
                }
            }
            return Math.max(widest, 75);
        } finally {
            graphics.dispose();
        }
    }

    public void update() {
        if (visible) {
            for (var opts : menuOptions)
                opts.update(this);
        }
    }

    public void render(Renderer renderer) {
        if (visible) {
            int x = position.getX();
            int y = position.getY();

            int padding = 26;

            // Draw the background
            renderer.getGraphics2D().drawImage(background, x, y, width, height, null);
            // Draw the title
            renderer.getGraphics2D().setColor(titleColor);
            renderer.getGraphics2D().setFont(menuFont);
            renderer.getGraphics2D().drawString(title != null ? title : "Choose", x + 8, y + 20); // title
            renderer.getGraphics2D().drawLine(x + 1, y + padding, x + width - 3, y + padding);

            for (var opts : menuOptions)
                opts.render(renderer);
        }
    }

    public boolean isDisplayed() {
        return visible;
    }

    public Vec2i getPosition() {
        return position;
    }
}
