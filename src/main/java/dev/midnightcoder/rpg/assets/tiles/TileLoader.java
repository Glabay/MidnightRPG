package dev.midnightcoder.rpg.assets.tiles;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.engine.renderer.graphics.Texture;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.tile.CollisionFlag;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.engine.world.tile.TileType;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.shared.world.ObjectId;
import dev.midnightcoder.rpg.world.tiles.GameObjectTile;
import dev.midnightcoder.rpg.world.tiles.WorldTile;
import dev.midnightcoder.rpg.world.tiles.impl.*;

import java.awt.image.BufferedImage;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-02
 */
public class TileLoader {

    private static TileLoader instance;

    /** Forgets what was read from the cache, so the next {@link #getInstance()} reads it again. */
    public static void reset() {
        instance = null;
    }

    public static TileLoader getInstance() {
        if (instance == null) {
            instance = new TileLoader();
        }
        return instance;
    }

    private TileType getTileType(String textureName, CollisionFlag collisionFlag) {
        return new WorldTile(textureName, getTileTexture(textureName), collisionFlag);
    }

    private Texture getTileTexture(String textureName) {
        return TextureFactory.createFromImageFile("/world/tiles/" + textureName + ".png");
    }

    private Texture getTextureFromSpriteSheet(BufferedImage spriteSheet, Vec2i spritePosition) {
        return TextureFactory.createTextureFromSpriteSheet(spriteSheet, Tile.TILE_SIZE, spritePosition);
    }


    public void loadTiles() {
        var tileSpriteSheet = CacheReader.getInstance().getCacheManager().getSpriteSheets().getFirst();
        var objectSpriteSheet = CacheReader.getInstance().getCacheManager().getSpriteSheets().get(1);
        var groundTiles = CacheImages.getInstance().getTexture(tileSpriteSheet.getSpriteId()).image();
        var objectSheet = CacheImages.getInstance().getTexture(objectSpriteSheet.getSpriteId()).image();

        var stoneRock = getTextureFromSpriteSheet(objectSheet, new Vec2i(1, 1));
        var ironRock = getTextureFromSpriteSheet(objectSheet, new Vec2i(2, 1));
        var treeStumpRed2 = getTextureFromSpriteSheet(objectSheet, new Vec2i(3, 1));

        var treeStump = getTextureFromSpriteSheet(objectSheet, new Vec2i(1, 0));
        var treeStumpYellow = getTextureFromSpriteSheet(objectSheet, new Vec2i(0, 0));
        var treeStumpOrange = getTextureFromSpriteSheet(objectSheet, new Vec2i(1, 0));
        var treeStumpPink = getTextureFromSpriteSheet(objectSheet, new Vec2i(2, 0));
        var treeStumpRed = getTextureFromSpriteSheet(objectSheet, new Vec2i(3, 0));

        var grassFull = getTextureFromSpriteSheet(groundTiles, new Vec2i(0, 3));

        var waterGrassNorthWest = getTextureFromSpriteSheet(groundTiles, new Vec2i(0, 0));
        var waterGrassNorth = getTextureFromSpriteSheet(groundTiles, new Vec2i(1, 0));
        var waterGrassNorthEast = getTextureFromSpriteSheet(groundTiles, new Vec2i(2, 0));
        var waterGrassSouthWest = getTextureFromSpriteSheet(groundTiles, new Vec2i(0, 2));
        var waterGrassSouthEast = getTextureFromSpriteSheet(groundTiles, new Vec2i(2, 2));

        var waterGrassWest = getTextureFromSpriteSheet(groundTiles, new Vec2i(0, 1));
        var waterFull = getTextureFromSpriteSheet(groundTiles, new Vec2i(1, 1));
        var waterGrassEast = getTextureFromSpriteSheet(groundTiles, new Vec2i(2, 1));
        var waterGrassSouth = getTextureFromSpriteSheet(groundTiles, new Vec2i(1, 2));

        var waterGrassNorthWestCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(2, 4));
        var waterGrassNorthEastCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(1, 4));
        var waterGrassSouthWestCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(1, 3));
        var waterGrassSouthEastCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(2, 3));

        var dirtGrassNorthWest = getTextureFromSpriteSheet(groundTiles, new Vec2i(3, 0));
        var dirtGrassNorth = getTextureFromSpriteSheet(groundTiles, new Vec2i(4, 0));
        var dirtGrassNorthEast = getTextureFromSpriteSheet(groundTiles, new Vec2i(5, 0));

        var dirtGrassNorthWestCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(4, 4));
        var dirtGrassNorthEastCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(3, 4));
        var dirtGrassSouthWestCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(4, 3));
        var dirtGrassSouthEastCorner = getTextureFromSpriteSheet(groundTiles, new Vec2i(3, 3));

        var dirtGrassWest = getTextureFromSpriteSheet(groundTiles, new Vec2i(3, 1));
        var dirtFull = getTextureFromSpriteSheet(groundTiles, new Vec2i(4, 1));
        var dirtGrassEast = getTextureFromSpriteSheet(groundTiles, new Vec2i(5, 1));

        var dirtGrassSouthWest = getTextureFromSpriteSheet(groundTiles, new Vec2i(3, 2));
        var dirtGrassSouth = getTextureFromSpriteSheet(groundTiles, new Vec2i(4, 2));
        var dirtGrassSouthEast = getTextureFromSpriteSheet(groundTiles, new Vec2i(5, 2));

        var woodenWall = getTileTexture("wall_wood");
        var woodenWallCap = getTileTexture("wall_wood_cap");
        var stoneWall = getTileTexture("wall_stone");
        var stoneWallCap = getTileTexture("wall_stone_cap");

        // Load in textures
        var registry = TileColorRegistry.getInstance();
            registry.register(TileColor.GRASS_PLAIN, new GroundTile("ground_grass", grassFull));
            registry.register(TileColor.DIRT_GRASS_SOUTH_WEST, new GroundTile("ground_dirt_grass_sw", dirtGrassSouthWest));
            registry.register(TileColor.DIRT_GRASS_SOUTH_EAST, new GroundTile("ground_dirt_grass_se", dirtGrassSouthEast));
            registry.register(TileColor.DIRT_GRASS_NORTH_EAST, new GroundTile("ground_dirt_grass_ne", dirtGrassNorthEast));
            registry.register(TileColor.DIRT_GRASS_NORTH_WEST, new GroundTile("ground_dirt_grass_nw", dirtGrassNorthWest));
            registry.register(TileColor.DIRT_GRASS_NORTH, new GroundTile("ground_dirt_grass_n", dirtGrassNorth));
            registry.register(TileColor.DIRT_GRASS_EAST, new GroundTile("ground_dirt_grass_e", dirtGrassEast));
            registry.register(TileColor.DIRT_GRASS_WEST, new GroundTile("ground_dirt_grass_w", dirtGrassWest));
            registry.register(TileColor.DIRT_GRASS_SOUTH, new GroundTile("ground_dirt_grass_s", dirtGrassSouth));
            registry.register(TileColor.DIRT_GRASS_NORTH_WEST_CORNER, new GroundTile("ground_dirt_grass_nw_corner", dirtGrassNorthWestCorner));
            registry.register(TileColor.DIRT_GRASS_NORTH_EAST_CORNER, new GroundTile("ground_dirt_grass_ne_corner", dirtGrassNorthEastCorner));
            registry.register(TileColor.DIRT_GRASS_SOUTH_WEST_CORNER, new GroundTile("ground_dirt_grass_sw_corner", dirtGrassSouthWestCorner));
            registry.register(TileColor.DIRT_GRASS_SOUTH_EAST_CORNER, new GroundTile("ground_dirt_grass_se_corner", dirtGrassSouthEastCorner));
            registry.register(TileColor.WATER_GRASS_NORTH, new WaterTile("ground_water_grass_n", waterGrassNorth));
            registry.register(TileColor.WATER_GRASS_WEST, new WaterTile("ground_water_grass_w", waterGrassWest));
            registry.register(TileColor.WATER_GRASS_EAST, new WaterTile("ground_water_grass_e", waterGrassEast));
            registry.register(TileColor.WATER_GRASS_SOUTH, new WaterTile("ground_water_grass_s", waterGrassSouth));
            registry.register(TileColor.WATER_GRASS_NORTH_WEST, new WaterTile("ground_water_grass_nw", waterGrassNorthWest));
            registry.register(TileColor.WATER_GRASS_NORTH_EAST, new WaterTile("ground_water_grass_ne", waterGrassNorthEast));
            registry.register(TileColor.WATER_GRASS_SOUTH_WEST, new WaterTile("ground_water_grass_sw", waterGrassSouthWest));
            registry.register(TileColor.WATER_GRASS_SOUTH_EAST, new WaterTile("ground_water_grass_se", waterGrassSouthEast));
            registry.register(TileColor.DIRT_FULL, new GroundTile("ground_dirt_full", dirtFull));
            registry.register(TileColor.WATER_TILE, new WaterTile("water_full", waterFull));
            registry.register(TileColor.WATER_GRASS_NORTH_WEST_CORNER, new WaterTile("ground_water_grass_nw_corner", waterGrassNorthWestCorner));
            registry.register(TileColor.WATER_GRASS_NORTH_EAST_CORNER, new WaterTile("ground_water_grass_ne_corner", waterGrassNorthEastCorner));
            registry.register(TileColor.WATER_GRASS_SOUTH_WEST_CORNER, new WaterTile("ground_water_grass_sw_corner", waterGrassSouthWestCorner));
            registry.register(TileColor.WATER_GRASS_SOUTH_EAST_CORNER, new WaterTile("ground_water_grass_se_corner", waterGrassSouthEastCorner));

            registry.register(TileColor.STONE_WALL, new WallTile("wall_stone", stoneWall));
            registry.register(TileColor.STONE_WALL_TOP, new WallTile("wall_stone_cap", stoneWallCap));
            registry.register(TileColor.WOOD_WALL, new WallTile("wall_wood", woodenWall));
            registry.register(TileColor.WOOD_WALL_TOP, new WallTile("wall_wood_cap", woodenWallCap));

            registry.register(TileColor.BUSHES, new Bushes("normal_bush", ObjectId.BUSHES));
            registry.register(TileColor.BUSHES_BERRY, new Bushes("berry_bush", ObjectId.BUSHES_BERRY));

            registry.register(TileColor.TREE_STUMP, new TreeStump("normal_stump", ObjectId.NORMAL_TREE_STUMP, treeStump));
            registry.register(TileColor.TREE_STUMP_PINK, new TreeStump("normal_stump_pink", ObjectId.NORMAL_TREE_STUMP_PINK, treeStumpPink));
            registry.register(TileColor.TREE_STUMP_ORANGE, new TreeStump("normal_stump_orange", ObjectId.NORMAL_TREE_STUMP_ORANGE, treeStumpOrange));
            registry.register(TileColor.TREE_STUMP_YELLOW, new TreeStump("normal_stump_yellow", ObjectId.NORMAL_TREE_STUMP_YELLOW, treeStumpYellow));
            registry.register(TileColor.TREE_STUMP_RED, new TreeStump("normal_stump_red", ObjectId.NORMAL_TREE_STUMP_RED, treeStumpRed));
            registry.register(TileColor.TREE_STUMP_RED2, new TreeStump("normal_stump_red2", ObjectId.NORMAL_TREE_STUMP_RED2, treeStumpRed2));

            registry.register(TileColor.STONE_ROCK, new MineableRock("stone_rock", ObjectId.STONE_ROCK, stoneRock));
            registry.register(TileColor.COPPER_ROCK, new MineableRock("copper_rock", ObjectId.COPPER_ROCK, stoneRock));
            registry.register(TileColor.TIN_ROCK, new MineableRock("tin_rock", ObjectId.TIN_ROCK, stoneRock));
            registry.register(TileColor.IRON_ROCK, new MineableRock("iron_rock", ObjectId.IRON_ROCK, ironRock));

            registry.register(TileColor.NORMAL_TREE, new Tree("normal_tree", ObjectId.NORMAL_TREE));
            registry.register(TileColor.OAK_TREE, new Tree("oak_tree", ObjectId.OAK_TREE));
            registry.register(TileColor.MAPLE_TREE, new Tree("maple_tree", ObjectId.MAPLE_TREE));
            registry.register(TileColor.WILLOW_TREE, new Tree("willow_tree", ObjectId.WILLOW_TREE));

            registry.register(TileColor.STONE_PATH, getTileType("ground_stone", CollisionFlag.NONE));
            registry.register(TileColor.WOOD_FLOOR, getTileType("floor_wood", CollisionFlag.NONE));
            registry.register(TileColor.GARDEN_PATCH, getTileType("farm_plot", CollisionFlag.NONE));
    }

    /**
     * Object colours added for the skilling content; textures come from each object's cache definition.
     */
    public void loadSkillingObjectTiles() {
        var registry = TileColorRegistry.getInstance();
        registry.register(TileColor.COAL_ROCK, new MineableRock("coal_rock", ObjectId.COAL_ROCK, null));
        registry.register(TileColor.MITHRIL_ROCK, new MineableRock("mithril_rock", ObjectId.MITHRIL_ROCK, null));
        registry.register(TileColor.FISHING_SPOT, new GameObjectTile("fishing_spot", ObjectId.FISHING_SPOT, null, CollisionFlag.FULL));
        registry.register(TileColor.COOKING_FIRE, new GameObjectTile("cooking_fire", ObjectId.COOKING_FIRE, null, CollisionFlag.FULL));
        registry.register(TileColor.FURNACE, new GameObjectTile("furnace", ObjectId.FURNACE, null, CollisionFlag.FULL));
        registry.register(TileColor.ANVIL, new GameObjectTile("anvil", ObjectId.ANVIL, null, CollisionFlag.FULL));
        registry.register(TileColor.SPINNING_WHEEL, new GameObjectTile("spinning_wheel", ObjectId.SPINNING_WHEEL, null, CollisionFlag.FULL));
    }
}
