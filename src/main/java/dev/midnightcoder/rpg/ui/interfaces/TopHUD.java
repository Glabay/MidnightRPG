package dev.midnightcoder.rpg.ui.interfaces;

import dev.midnightcoder.engine.renderer.ui.components.UILabel;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.renderer.ui.components.UIProgressBar;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;

import dev.midnightcoder.rpg.client.ClientStats;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import java.awt.*;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-02
 */
public class TopHUD extends UIPanel {
    private final Player player;
    private final ClientStats stats;

    private UIProgressBar uiHealthBar;
    private UILabel uiHealthBarLabel;
    private UILabel mobInfo;
    private UILabel mobInfo2;


    public TopHUD(Player player, ClientStats stats) {
        super(new Vec2i(), new Vec2i(WindowConfig.getWindowWidth(), 32));
        this.player = player;
        this.stats = stats;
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
        if (visible) {
            if (player != null) {
                uiHealthBar.setProgress(stats.getMaxHealth() > 0 ? stats.getHealth() / (double) stats.getMaxHealth() : 0);
                uiHealthBarLabel.updateText("Health: " + stats.getHealth() + "/" + stats.getMaxHealth());

                if (player.getSelectedEntity() != null) {
                    if (entityWithinDist(player.getSelectedEntity())) {
                        if (player.getSelectedEntity() instanceof NPC target) {
                            mobInfo.setColor(0xFF13FF);
                            mobInfo.updateText(((NPC) player.getSelectedEntity()).getDefinition().getName());
                            mobInfo2.updateText("Level %d - Health %d/%d".formatted(
                                target.getDefinition().getCombatLevel(), target.getCurrentHealth(), target.getSkillLevel(SkillType.HITPOINTS)));
                        }
                        if (player.getSelectedEntity() instanceof GroundItem target) {
                            mobInfo.setColor(0xFF13FF);
                            mobInfo.updateText(target.getItem().getDefinition().getName());
                            mobInfo2.updateText(target.getItem().getDefinition().getDescription());
                        }
                        if (player.getSelectedEntity() instanceof Player target) {
                            mobInfo.setColor(0xFF13FF);
                            mobInfo.updateText(target.getProfile().getUsername());
                            mobInfo2.updateText("Health: " + target.getCombatStats().getCurrentHealth());
                        }
                    } else player.setSelectedEntity(null);
                } else clearMobInfo();
            }
        }
    }

    private void clearMobInfo() {
        mobInfo.updateText("");
        mobInfo2.updateText("");
    }

    private boolean entityWithinDist(Entity entity) {
        double dist = Vec2i.getDistance(
            new Vec2i(player.getAvatar().getX(), player.getAvatar().getY()),
            new Vec2i(entity.getX(), entity.getY())
        );
        // return true if we're within 11 tiles
        return dist <= (11 << 5);
    }
}
