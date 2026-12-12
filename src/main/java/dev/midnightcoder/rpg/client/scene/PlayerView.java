package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.rpg.ui.SkillingIndicator;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.shared.world.TilePoint;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * A player as the screen draws them, with the icon and progress bar of the skill they are training over their head,
 * or, for another player, their name.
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
    private static final Font NAME_FONT = new Font("Arial", Font.BOLD, 11);
    private static final Color NAME_COLOR = new Color(255, 255, 0);
    private static final Color NAME_SHADOW = Color.BLACK;
    private static final Font SAID_FONT = new Font("Arial", Font.BOLD, 12);
    private static final Color SAID_COLOR = new Color(0x7FFFFF);

    private final int index;
    private final String username;
    private final boolean nameShown;
    private final OverheadText said = new OverheadText();
    private BufferedImage skillIcon;
    private int cycleUpdates;
    private int cyclesStarted;
    private int updatesIntoCycle;

    public PlayerView(int index, String username, TilePoint tile) {
        this(index, username, tile, false);
    }

    /**
     * @param nameShown whether to draw the name over their head, as for players other than you, who are named by
     *                  their number on the server
     */
    public PlayerView(int index, String username, TilePoint tile, boolean nameShown) {
        super(tile, CacheImages.getInstance().walkingFrames(SPRITE_SHEET), FRAME_DURATION);
        this.index = index;
        this.username = username;
        this.nameShown = nameShown;
    }

    /** Shows what the player is training, restarting the progress bar when a new attempt began. */
    public void showSkilling(ClientEvent.PlayerShown shown) {
        showSkilling(shown.skillIconItemId(), shown.cycleUpdates(), shown.cyclesStarted());
    }

    /** @param iconItemId the item shown over their head, or {@link ClientEvent.PlayerShown#NO_ICON} for none */
    public void showSkilling(int iconItemId, int cycleUpdates, int cyclesStarted) {
        var icon = iconItemId == ClientEvent.PlayerShown.NO_ICON ? null : CacheImages.getInstance().itemIcon(Item.of(iconItemId));
        skillIcon = icon == null ? null : icon.image();
        if (cyclesStarted != this.cyclesStarted || cycleUpdates != this.cycleUpdates) {
            updatesIntoCycle = 0;
        }
        this.cycleUpdates = cycleUpdates;
        this.cyclesStarted = cyclesStarted;
    }

    @Override
    public void update(double delta) {
        super.update(delta);
        if (cycleUpdates > 0 && updatesIntoCycle < cycleUpdates) {
            updatesIntoCycle++;
        }
        said.update();
    }

    @Override
    public void render(Renderer renderer, Camera2D camera) {
        super.render(renderer, camera);
        var graphics = renderer.getGraphics2D();
        if (graphics == null) {
            return;
        }
        var screen = screenPosition(camera);
        if (cycleUpdates > 0) {
            SkillingIndicator.render(graphics, screen.getX() + 16, screen.getY(), skillIcon,
                updatesIntoCycle / (double) cycleUpdates);
        }
        var y = screen.getY() - 4;
        if (nameShown) {
            graphics.setFont(NAME_FONT);
            drawCentred(graphics, username, screen.getX() + 16, y, NAME_COLOR);
            y -= 14;
        }
        var text = said.text();
        if (text.isPresent()) {
            graphics.setFont(SAID_FONT);
            drawCentred(graphics, text.get(), screen.getX() + 16, y, SAID_COLOR);
        }
    }

    /** Shows what the player said over their head for a few seconds. */
    public void say(String text) {
        said.say(text);
    }

    private static void drawCentred(Graphics2D graphics, String text, int centreX, int y, Color color) {
        var x = centreX - graphics.getFontMetrics().stringWidth(text) / 2;
        graphics.setColor(NAME_SHADOW);
        graphics.drawString(text, x + 1, y + 1);
        graphics.setColor(color);
        graphics.drawString(text, x, y);
    }

    @Override
    protected BufferedImage currentFrame() {
        var frame = super.currentFrame();
        return frame != null ? frame : STANDING;
    }

    @Override
    public EntityRef ref() {
        return nameShown ? new EntityRef.OtherPlayerRef(index) : new EntityRef.PlayerRef(index);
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
