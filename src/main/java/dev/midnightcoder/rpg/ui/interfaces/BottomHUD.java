package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIAction;
import dev.midnightcoder.engine.renderer.ui.components.UIButton;
import dev.midnightcoder.engine.renderer.ui.components.UILabel;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.MidnightRPG;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.ui.chat.ChatIcons;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-03
 */
public class BottomHUD extends UIPanel {
    public enum Tabs {
        EQUIPMENT	(1, 25, () -> MidnightRPG.getInstance().getGameScreen().getEquipmentHUD().display()),
        SKILL		(2, 24, () -> MidnightRPG.getInstance().getGameScreen().getSkillsHUD().display()),
        QUEST		(3, 29, () -> IO.println("Quest Tab pressed.")),
        MUSIC		(4, 30, () -> MidnightRPG.getInstance().getGameScreen().getMusicHUD().display()),
        SETTINGS	(5, 28, () -> MidnightRPG.getInstance().getGameScreen().getSettingsHUD().display()),
        SPELLBOOK	(6, 27, () -> MidnightRPG.getInstance().getGameScreen().getSpellbookHUD().display()),
        COMBAT		(7, 23, () -> MidnightRPG.getInstance().getGameScreen().getCombatHUD().display()),
        INVENTORY	(8, 21, () -> MidnightRPG.getInstance().getGameScreen().getInventoryHUD().display()),
        FRIENDS		(9, ChatIcons.friends(32), () -> MidnightRPG.getInstance().getGameScreen().getFriendsHUD().display());

        private final int slotId;
        private final UIAction action;
        private final BufferedImage icon;

        Tabs(int slotId, int spriteId, UIAction action) {
            this(slotId, getButtonImage(spriteId), action);
        }

        /** A tab whose icon is drawn by the game rather than kept in the cache. */
        Tabs(int slotId, BufferedImage icon, UIAction action) {
            this.slotId = slotId;
            this.action = action;
            this.icon = icon;
        }

        private static BufferedImage getButtonImage(int spriteId) {
            return CacheImages.getInstance().getTexture(spriteId).image();
        }

        public int getSlotId() {
            return slotId;
        }

        public Vec2i getSlot() {
            return new Vec2i(WindowConfig.getWindowWidth() - 32 * slotId, 0);
        }

        public BufferedImage getIcon() {
            return icon;
        }

        public UIAction getAction() {
            return action;
        }
    }

    private static final int CHAT_ICON_SIZE = 26;
    private static final Color UNREAD = new Color(0xE04040);

    private final Player player;
    private final AWTMouseInputHandler mouseInputHandler;
    private final ChatHUD chat;

    /** @param chat the chat box, which the button left of the name opens and closes */
    public BottomHUD(Player player, AWTMouseInputHandler mouseInputHandler, ChatHUD chat) {
        super(new Vec2i(0, WindowConfig.getWindowHeight() - 32),
            new Vec2i(WindowConfig.getWindowWidth(), 32));
        this.player = player;
        this.mouseInputHandler = mouseInputHandler;
        this.chat = chat;

        addBottomPanel();
        display();
    }

    private void addBottomPanel() {
        setColor(0x4f4f4f);

        var nameLabel = new UILabel(new Vec2i(42, 24), player.getProfile().getUsername());
            nameLabel.setTextColor(new Color(0x5f5f5f));
            nameLabel.setFont(new Font("Verdana", Font.PLAIN, 24));
            nameLabel.dropShadow = true;

        addComponent(nameLabel);
        addComponent(new UIButton(mouseInputHandler, new Vec2i(8, 3), ChatIcons.speechBubble(CHAT_ICON_SIZE), chat::display));
        addComponent(getTabButton(Tabs.SKILL, mouseInputHandler));
        addComponent(getTabButton(Tabs.EQUIPMENT, mouseInputHandler));
        addComponent(getTabButton(Tabs.QUEST, mouseInputHandler));
        addComponent(getTabButton(Tabs.MUSIC, mouseInputHandler));
        addComponent(getTabButton(Tabs.SETTINGS, mouseInputHandler));
        addComponent(getTabButton(Tabs.SPELLBOOK, mouseInputHandler));
        addComponent(getTabButton(Tabs.COMBAT, mouseInputHandler));
        addComponent(getTabButton(Tabs.INVENTORY, mouseInputHandler));
        addComponent(getTabButton(Tabs.FRIENDS, mouseInputHandler));
    }

    @Override
    public void render(Renderer renderer) {
        super.render(renderer);
        if (visible && chat.hasUnread()) {
            var g2d = renderer.getGraphics2D();
            g2d.setColor(UNREAD);
            g2d.fillOval(position.getX() + 8 + CHAT_ICON_SIZE - 8, position.getY() + 2, 9, 9);
        }
    }

    private UIButton getTabButton(Tabs tab, AWTMouseInputHandler mouse) {
        return new UIButton(mouse, tab.getSlot(), tab.getIcon(), tab.getAction());
    }
}
