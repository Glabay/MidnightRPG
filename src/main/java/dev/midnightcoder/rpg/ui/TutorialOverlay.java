package dev.midnightcoder.rpg.ui;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.content.tutorial.Tutorial;
import dev.midnightcoder.rpg.content.tutorial.TutorialProgress;
import dev.midnightcoder.rpg.content.tutorial.TutorialTarget;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

import static dev.midnightcoder.engine.world.tile.Tile.TILE_SIZE;

/**
 * Draws the tutorial over the world for the local player: the areas still locked, and an arrow to what they
 * should head for next.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class TutorialOverlay {
    private static final int EDGE_MARGIN = 40;
    private static final Color ARROW = new Color(255, 215, 0);
    private static final Color ZONE_FILL = new Color(200, 40, 40, 45);
    private static final Color ZONE_EDGE = new Color(200, 40, 40, 170);
    private static final Font ZONE_FONT = new Font("Verdana", Font.BOLD, 12);

    private final GameScreen gameScreen;

    public TutorialOverlay(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
    }

    /**
     * Draws the locked areas and the arrow over the world, under the HUD.
     */
    public void render(Renderer renderer) {
        var g2d = renderer.getGraphics2D();
        var player = gameScreen.getPlayer();
        var progress = player.getTutorialProgress();
        if (g2d == null || progress.isComplete() || !Tutorial.isOnIsland(player)) {
            return;
        }
        var camera = gameScreen.getCurrentMap().getCamera();
        var cameraX = (int) camera.getX();
        var cameraY = (int) camera.getY();
        renderZones(g2d, progress, cameraX, cameraY);
        findTarget(player, progress).ifPresent(point -> renderArrow(g2d, point.x - cameraX, point.y - cameraY));
    }

    private void renderZones(Graphics2D g2d, TutorialProgress progress, int cameraX, int cameraY) {
        g2d.setFont(ZONE_FONT);
        for (var zone : progress.getZones()) {
            if (!progress.isLocked(zone)) {
                continue;
            }
            var x = zone.minX() * TILE_SIZE - cameraX;
            var y = zone.minY() * TILE_SIZE - cameraY;
            var width = (zone.maxX() - zone.minX() + 1) * TILE_SIZE;
            var height = (zone.maxY() - zone.minY() + 1) * TILE_SIZE;
            g2d.setColor(ZONE_FILL);
            g2d.fillRect(x, y, width, height);
            g2d.setColor(ZONE_EDGE);
            g2d.setStroke(new BasicStroke(2));
            g2d.drawRect(x, y, width, height);
            g2d.drawString(zone.name() + " (locked)", x + 6, y + 16);
        }
    }

    /**
     * @return the world position, in pixels, of the top middle of what the player should head for
     */
    private Optional<Point> findTarget(Player player, TutorialProgress progress) {
        var step = progress.getStep();
        var target = progress.needsBriefing() ? new TutorialTarget.Npc(step.getGuideNpcId()) : step.getTarget();
        var nearest = Comparator.<Point>comparingDouble(point -> point.distanceSq(player.getX(), player.getY()));
        return switch (target) {
            case TutorialTarget.None _ -> Optional.empty();
            case TutorialTarget.Npc(var npcId) -> npcs()
                .filter(npc -> npc.getId() == npcId && !npc.isDespawned())
                .map(npc -> new Point(npc.getX() + Math.max(npc.getWidth(), TILE_SIZE) / 2, npc.getY()))
                .min(nearest);
            case TutorialTarget.Objects(var objectIds) -> objects()
                .filter(object -> objectIds.contains(object.getDefinition().getId()))
                .map(object -> new Point(object.getPosition().getX() * TILE_SIZE + TILE_SIZE / 2, object.getPosition().getY() * TILE_SIZE))
                .min(nearest);
        };
    }

    private Stream<NPC> npcs() {
        return gameScreen.getCurrentMap().getEntities().stream().filter(NPC.class::isInstance).map(NPC.class::cast);
    }

    private Stream<GameObject> objects() {
        return gameScreen.getCurrentMap().getGameObjects().stream().filter(GameObject.class::isInstance).map(GameObject.class::cast);
    }

    private void renderArrow(Graphics2D g2d, int screenX, int screenY) {
        var width = WindowConfig.getWindowWidth();
        var height = WindowConfig.getWindowHeight();
        var edge = edgePoint(screenX, screenY, width, height, EDGE_MARGIN);
        double angle;
        if (edge == null) {
            var bob = (int) Math.round(Math.sin(System.nanoTime() / 150_000_000.0) * 4);
            screenY -= 6 + bob;
            angle = Math.PI / 2;
        }
        else {
            angle = Math.atan2(screenY - height / 2.0, screenX - width / 2.0);
            screenX = edge.x;
            screenY = edge.y;
        }
        var saved = g2d.getTransform();
        var transform = new AffineTransform(saved);
        transform.translate(screenX, screenY);
        transform.rotate(angle);
        g2d.setTransform(transform);
        var head = new Polygon(new int[]{0, -16, -16}, new int[]{0, -10, 10}, 3);
        g2d.setColor(ARROW);
        g2d.fillPolygon(head);
        g2d.fillRect(-30, -4, 14, 8);
        g2d.setColor(Color.BLACK);
        g2d.setStroke(new BasicStroke(1));
        g2d.drawPolygon(head);
        g2d.drawRect(-30, -4, 14, 8);
        g2d.setTransform(saved);
    }

    /**
     * Where to draw an arrow for a point that is off screen: on the line from the screen's centre towards it,
     * kept {@code margin} pixels inside the edge.
     *
     * @return {@code null} when the point is already on screen within the margin
     */
    static Point edgePoint(int x, int y, int width, int height, int margin) {
        var centreX = width / 2.0;
        var centreY = height / 2.0;
        var dx = x - centreX;
        var dy = y - centreY;
        var scaleX = dx == 0 ? Double.MAX_VALUE : (centreX - margin) / Math.abs(dx);
        var scaleY = dy == 0 ? Double.MAX_VALUE : (centreY - margin) / Math.abs(dy);
        var scale = Math.min(scaleX, scaleY);
        if (scale >= 1) {
            return null;
        }
        return new Point((int) Math.round(centreX + dx * scale), (int) Math.round(centreY + dy * scale));
    }
}
