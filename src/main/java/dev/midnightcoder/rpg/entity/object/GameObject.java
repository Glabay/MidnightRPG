package dev.midnightcoder.rpg.entity.object;

import dev.midnightcoder.cache.model.ObjectDefinition;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.content.skills.firemaking.AddLogsAction;
import dev.midnightcoder.rpg.content.skills.gathering.GatheringAction;
import dev.midnightcoder.rpg.content.skills.production.ProductionMenu;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;

/**
 * A world object whose appearance and interactions come entirely from its cache definitions:
 * the object definition, plus any skill resource or recipes that reference it.
 *
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-20
 */
public class GameObject extends Entity {
    private static final Logger log = LoggerFactory.getLogger(GameObject.class);
    private static final int INTERACTION_DISTANCE = 2;
    private static final String ADD_LOGS_OPTION = "Add-logs";

    private final Vec2i position;
    private final GameMap currentMap;
    private final GameScreen gameScreen;
    private final ObjectDefinition definition;
    private final BufferedImage image;

    public GameObject(int objectId, GameMap currentMap, Vec2i position, GameScreen gameScreen) {
        var cacheReader = gameScreen.getGameServices().cacheReader();
        this.definition = cacheReader.getObjectDefinition(objectId)
            .orElseThrow(() -> new IllegalArgumentException("Object definition not found in cache: " + objectId));
        this.image = CacheImages.getInstance().getTextureImage(definition.getTextureId());
        this.currentMap = currentMap;
        this.position = position;
        this.gameScreen = gameScreen;
        this.width = definition.getSize() * Tile.TILE_SIZE;
        this.height = definition.getSize() * Tile.TILE_SIZE;
        this.worldX = position.getX() * Tile.TILE_SIZE;
        this.worldY = position.getY() * Tile.TILE_SIZE;
    }

    public Vec2i getPosition() {
        return position;
    }

    @Override
    public void render(Renderer renderer) {
        var screenX = (int) (worldX - currentMap.getCamera().getX());
        var screenY = (int) (worldY - currentMap.getCamera().getY());
        renderer.renderImage(image, screenX, screenY, width, height);
    }

    @Override
    public boolean contains(int x, int y) {
        return x >= worldX && x <= worldX + width &&
               y >= worldY && y <= worldY + height;
    }

    @Override
    public void handleMenuOption(String option) {
        if (option.equalsIgnoreCase("examine")) {
            gameScreen.getDialogueInterface()
                .sendInfoInter(definition.getName(), definition.getDescription());
            return;
        }
        var player = gameScreen.getPlayer();
        if (!entityWithinDist(this, INTERACTION_DISTANCE, player)) {
            player.sendMessage("You are too far away to do that.");
            return;
        }
        interact(option);
    }

    private void interact(String option) {
        var cacheReader = gameScreen.getGameServices().cacheReader();
        var player = gameScreen.getPlayer();
        if (option.equalsIgnoreCase(ADD_LOGS_OPTION)) {
            gameScreen.getFireManager().find(this).ifPresentOrElse(
                campfire -> player.startSkilling(new AddLogsAction(player, campfire, gameScreen)),
                () -> player.sendMessage("Nothing interesting happens.")
            );
            return;
        }
        var resource = cacheReader.getSkillResource(definition.getId());
        if (resource.isPresent()) {
            player.startSkilling(new GatheringAction(player, this, resource.get(), gameScreen));
            return;
        }
        var recipes = cacheReader.getSkillRecipesAt(definition.getId());
        if (!recipes.isEmpty()) {
            ProductionMenu.open(player, this, recipes, option, gameScreen);
            return;
        }
        log.debug("No skill data for object {} option '{}'", definition.getId(), option);
        player.sendMessage("Nothing interesting happens.");
    }

    public ObjectDefinition getDefinition() {
        return definition;
    }

    public GameMap getCurrentMap() {
        return currentMap;
    }

    public BufferedImage getImage() {
        return image;
    }

    @Override
    public String toString() {
        return "GameObject{" +
            "position=" + position +
            ", objectId=" + definition.getId() +
            '}';
    }
}
