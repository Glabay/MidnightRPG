package dev.midnightcoder.rpg.content.tutorial;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.util.NpcId;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

import dev.midnightcoder.rpg.util.RegionId;
import dev.midnightcoder.rpg.world.Region;
import static dev.midnightcoder.engine.world.tile.Tile.TILE_SIZE;

/**
 * Runs the guided tutorial for the player: moves it on as they do each task, points the way with an arrow,
 * and marks the areas they can't enter yet.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class Tutorial {
    private static final int LOCKED_MESSAGE_UPDATES = GameTick.toUpdates(5);
    private static final int EDGE_MARGIN = 40;
    private static final Color ARROW = new Color(255, 215, 0);
    private static final Color ZONE_FILL = new Color(200, 40, 40, 45);
    private static final Color ZONE_EDGE = new Color(200, 40, 40, 170);
    private static final Font ZONE_FONT = new Font("Verdana", Font.BOLD, 12);

    private final GameScreen gameScreen;
    private int lockedMessageCooldown;

    public Tutorial(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
    }

    public TutorialProgress getProgress() {
        return gameScreen.getPlayer().getTutorialProgress();
    }

    public void onEvent(TutorialEvent event) {
        if (getProgress().onEvent(event)) {
            announceStep();
        }
    }

    /**
     * Starts the guide's briefing when the current step is waiting on them.
     *
     * @return false when the tutorial has nothing for this NPC to say
     */
    public boolean talkTo(NPC npc) {
        var progress = getProgress();
        if (!progress.needsBriefing() || npc.getId() != progress.getStep().getGuideNpcId()) {
            return false;
        }
        gameScreen.getGameServices().dialogueManager().start(gameScreen.getPlayer(), progress.getStep().getBriefingDialogueId(), npc);
        return true;
    }

    /**
     * What a guide says when the tutorial has nothing new for them: the player's current task.
     */
    public void remind(NPC guide) {
        var progress = getProgress();
        var text = progress.isComplete() ? "You've finished the tutorial. Good luck out there!" : "Your task: " + objective();
        gameScreen.getPlayer().getInterfaces().showInfo(guide.getDefinition().getName(), text);
    }

    /** Run by the action at the end of a guide's briefing dialogue. */
    public void onBriefed(NPC guide) {
        if (guide != null && getProgress().brief(guide.getId())) {
            announceStep();
        }
    }

    /** Run by Pokey's farewell dialogue when the player chooses to leave. */
    public void leaveIsland() {
        getProgress().finish();
        var player = gameScreen.getPlayer();
        player.sendMessage("You have completed the tutorial!");
        player.sendMessage("Pokey's boat carries you across to the mainland.");
        gameScreen.travelTo(RegionId.HIGHMOOR, true);
    }

    /** The tutorial's zones and arrow only mean anything on the island. */
    private boolean onIsland() {
        return gameScreen.getCurrentMap() instanceof Region region && region.getId() == RegionId.TUTORIAL_ISLAND;
    }

    /**
     * Tells the player, in the chat, what to do next.
     */
    public void announceStep() {
        var progress = getProgress();
        if (progress.isComplete()) {
            return;
        }
        gameScreen.getPlayer().sendMessage((progress.needsBriefing() ? "Tutorial: " : "New task: ") + objective());
    }

    /**
     * @return the current instruction, or {@code null} once the tutorial is complete
     */
    public String objective() {
        var progress = getProgress();
        if (progress.isComplete()) {
            return null;
        }
        var step = progress.getStep();
        return progress.needsBriefing() ? "Talk to %s.".formatted(guideName(step.getGuideNpcId())) : step.getObjective();
    }

    /**
     * @return extra help for the current task, or {@code null} when there is none
     */
    public String tip() {
        var progress = getProgress();
        return progress.isComplete() || progress.needsBriefing() ? null : progress.getStep().getTip();
    }

    private String guideName(int npcId) {
        var name = gameScreen.getGameServices().cacheReader().getNPCDefinition(npcId)
            .orElseThrow(() -> new IllegalStateException("Tutorial guide NPC %d is missing from the cache".formatted(npcId)))
            .getName();
        return npcId == NpcId.POKEY ? name : "the " + name;
    }

    /**
     * Step rule for the player's walking: never into an area the tutorial hasn't opened yet. Pathfinding asks this
     * for many tiles, so unlike {@link #blocksEntry} it says nothing to the player.
     */
    public boolean allowsStep(int fromTileX, int fromTileY, int toTileX, int toTileY) {
        return !onIsland() || getProgress().lockedZoneEntered(fromTileX, fromTileY, toTileX, toTileY) == null;
    }

    /**
     * Checks a place the player asked to go, telling them when it is in an area the tutorial hasn't opened yet.
     */
    public boolean blocksEntry(int fromTileX, int fromTileY, int toTileX, int toTileY) {
        if (!onIsland()) {
            return false;
        }
        var zone = getProgress().lockedZoneEntered(fromTileX, fromTileY, toTileX, toTileY);
        if (zone != null && lockedMessageCooldown <= 0) {
            gameScreen.getPlayer().sendMessage("The %s opens up once you reach the %s lesson."
                .formatted(zone.name().toLowerCase(), zone.openedBy().getTitle().toLowerCase()));
            lockedMessageCooldown = LOCKED_MESSAGE_UPDATES;
        }
        return zone != null;
    }

    public void update() {
        if (lockedMessageCooldown > 0) {
            lockedMessageCooldown--;
        }
    }

    /**
     * Draws the locked areas and the arrow over the world, under the HUD.
     */
    public void render(Renderer renderer) {
        var g2d = renderer.getGraphics2D();
        var progress = getProgress();
        if (g2d == null || progress.isComplete() || !onIsland()) {
            return;
        }
        var camera = gameScreen.getCurrentMap().getCamera();
        var cameraX = (int) camera.getX();
        var cameraY = (int) camera.getY();
        renderZones(g2d, progress, cameraX, cameraY);
        findTarget(progress).ifPresent(point -> renderArrow(g2d, point.x - cameraX, point.y - cameraY));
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
    private Optional<Point> findTarget(TutorialProgress progress) {
        var step = progress.getStep();
        var target = progress.needsBriefing() ? new TutorialTarget.Npc(step.getGuideNpcId()) : step.getTarget();
        var player = gameScreen.getPlayer();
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
