package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.renderer.ui.components.UILabel;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.renderer.ui.components.UIProgressBar;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;

import dev.midnightcoder.rpg.client.ClientStats;
import dev.midnightcoder.rpg.client.scene.GroundItemView;
import dev.midnightcoder.rpg.client.scene.NpcView;
import dev.midnightcoder.rpg.client.scene.PlayerView;
import dev.midnightcoder.rpg.client.scene.SceneView;
import dev.midnightcoder.rpg.client.scene.Selection;

import java.awt.*;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-02
 */
public class TopHUD extends UIPanel {
    private final ClientStats stats;
    private final Selection selection;

    private UIProgressBar uiHealthBar;
    private UILabel uiHealthBarLabel;
    private UILabel mobInfo;
    private UILabel mobInfo2;


    public TopHUD(ClientStats stats, Selection selection) {
        super(new Vec2i(), new Vec2i(WindowConfig.getWindowWidth(), 32));
        this.stats = stats;
        this.selection = selection;
        addTopPanel();
        display();
    }

    private void addTopPanel() {
        setColor(0x4f4f4f);

        uiHealthBar = new UIProgressBar(new Vec2i(5, 8), new Vec2i(200, 16));
        uiHealthBar.setColor(0x5a5a5a);
        uiHealthBar.setForgroundColor(new Color(0xff5a5a));

        addComponent(uiHealthBar);

        uiHealthBarLabel = (UILabel) new UILabel(new Vec2i(uiHealthBar.position).addX(2).addY(14), "Health:").setColor(0xFFFFFF);
        uiHealthBarLabel.setFont(new Font("Verdana", Font.PLAIN, 18));
        uiHealthBarLabel.dropShadow = false;

        addComponent(uiHealthBarLabel);

        mobInfo = (UILabel) new UILabel(new Vec2i((int) WindowConfig.getWindowWidth() / 2, 0).addY(14), "").setColor(0xFFFFFF);
        mobInfo.setFont(new Font("Verdana", Font.BOLD, 16));
        mobInfo.dropShadow = false;

        mobInfo2 = (UILabel) new UILabel(new Vec2i((int) WindowConfig.getWindowWidth() / 2, 0).addY(30), "").setColor(0xFFFFFF);
        mobInfo2.setFont(new Font("Verdana", Font.PLAIN, 12));
        mobInfo2.dropShadow = false;

        addComponent(mobInfo);
        addComponent(mobInfo2);
    }

    public void update() {
        if (!visible) {
            return;
        }
        uiHealthBar.setProgress(stats.getMaxHealth() > 0 ? stats.getHealth() / (double) stats.getMaxHealth() : 0);
        uiHealthBarLabel.updateText("Health: " + stats.getHealth() + "/" + stats.getMaxHealth());
        selection.get().ifPresentOrElse(this::describe, this::clearMobInfo);
    }

    private void describe(SceneView view) {
        switch (view) {
            case NpcView npc -> {
                mobInfo.setColor(0xFF13FF);
                mobInfo.updateText(npc.name());
                mobInfo2.updateText("Level %d - Health %d/%d".formatted(
                    npc.getDefinition().getCombatLevel(), npc.getHealth(), npc.getMaxHealth()));
            }
            case GroundItemView item -> {
                mobInfo.setColor(0xFF13FF);
                mobInfo.updateText(item.name());
                mobInfo2.updateText(item.getItem().getDefinition().getDescription());
            }
            case PlayerView other -> {
                mobInfo.setColor(0xFF13FF);
                mobInfo.updateText(other.name());
                mobInfo2.updateText("Health: " + other.getHealth());
            }
            default -> clearMobInfo();
        }
    }

    private void clearMobInfo() {
        mobInfo.updateText("");
        mobInfo2.updateText("");
    }
}
