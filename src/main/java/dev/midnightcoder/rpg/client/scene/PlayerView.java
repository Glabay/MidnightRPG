package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.content.skills.SkillingIndicator;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.shared.world.TilePoint;

import java.awt.image.BufferedImage;
import java.util.List;

/**
 * A player as the screen draws them, with the icon and progress bar of the skill they are training over their head.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class PlayerView extends MobView {
    private static final int SPRITE_SHEET = 5;
    private static final double FRAME_DURATION = 5.0;
    private static final BufferedImage STANDING =
        TextureFactory.createFromImageFile("/texture/entity/player/wizard/wizard.png").image();

    private final int index;
    private final String username;
    private BufferedImage skillIcon;
    private int cycleUpdates;
    private int cyclesStarted;
    private int updatesIntoCycle;

    public PlayerView(int index, String username, TilePoint tile) {
        super(tile, CacheImages.getInstance().walkingFrames(SPRITE_SHEET), FRAME_DURATION);
        this.index = index;
        this.username = username;
    }

    /** Shows what the player is training, restarting the progress bar when a new attempt began. */
    public void showSkilling(ClientEvent.PlayerShown shown) {
        var icon = shown.skillIconItemId() == ClientEvent.PlayerShown.NO_ICON ? null : Item.of(shown.skillIconItemId()).getIcon();
        skillIcon = icon == null ? null : icon.image();
        if (shown.cyclesStarted() != cyclesStarted || shown.cycleUpdates() != cycleUpdates) {
            updatesIntoCycle = 0;
        }
        cycleUpdates = shown.cycleUpdates();
        cyclesStarted = shown.cyclesStarted();
    }

    @Override
    public void update(double delta) {
        super.update(delta);
        if (cycleUpdates > 0 && updatesIntoCycle < cycleUpdates) {
            updatesIntoCycle++;
        }
    }

    @Override
    public void render(Renderer renderer, Camera2D camera) {
        super.render(renderer, camera);
        if (cycleUpdates > 0 && renderer.getGraphics2D() != null) {
            var screen = screenPosition(camera);
            SkillingIndicator.render(renderer.getGraphics2D(), screen.getX() + 16, screen.getY(), skillIcon,
                updatesIntoCycle / (double) cycleUpdates);
        }
    }

    @Override
    protected BufferedImage currentFrame() {
        var frame = super.currentFrame();
        return frame != null ? frame : STANDING;
    }

    @Override
    public EntityRef ref() {
        return new EntityRef.PlayerRef(index);
    }

    @Override
    public String name() {
        return username;
    }

    @Override
    public List<String> options() {
        return List.of();
    }
}
