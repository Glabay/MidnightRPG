package dev.midnightcoder.server;

import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.item.StarterPack;
import dev.midnightcoder.shared.world.TilePoint;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Makes what a test server needs in a folder: a certificate, a small cache with one table larger than a chunk and
 * one table only the server keeps, and room for an accounts database.
 * <p>
 * The cache's world is two 12 by 12 regions side by side, {@link #WEST_REGION} and {@link #EAST_REGION}, joined at
 * their edges, and an island, {@link #ISLAND_REGION}, joined to nothing. Every region is grass with a pond at
 * {@link #POND} and a rock at {@link #ROCK}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class TestServers {
    public static final String CACHE_FILE = "cache.db";
    public static final String ACCOUNTS_FILE = "accounts.db";
    /** Far fewer rounds than a real server uses, so tests don't wait on hashing. */
    public static final int PASSWORD_ITERATIONS = 1000;
    /** Tests open and close connections quickly from one address, so they get more room than a real server. */
    public static final int CONNECTIONS_PER_ADDRESS = 16;
    public static final int LOGIN_ATTEMPTS_PER_MINUTE = 10;
    /** Region 0, as Tutorial Island is in the real world, so new players start here, on {@link #SPAWN}. */
    public static final int WEST_REGION = 0;
    public static final int EAST_REGION = 2;
    public static final int ISLAND_REGION = 3;
    public static final int MAP_SIZE = 12;
    public static final TilePoint SPAWN = new TilePoint(6, 6);
    public static final TilePoint POND = new TilePoint(3, 3);
    public static final TilePoint ROCK = new TilePoint(8, 8);
    public static final TilePoint TREE = new TilePoint(2, 9);
    public static final int TREE_OBJECT = 14;
    public static final int STUMP_OBJECT = 6;
    public static final int FIRE_OBJECT = 21;
    /** Cooking raw fish on a fire, which never burns it at level 20 and above. */
    public static final int COOK_FISH_RECIPE = 1;
    /** Lives in the west region, at (5, 5), and always drops three coins. */
    public static final int COW = 1;
    public static final int BANKER = 6;
    public static final int SHOPKEEPER = 10;
    /** Where the banker and the shopkeeper stand, two tiles north and south of the spawn. */
    public static final TilePoint BANKER_TILE = new TilePoint(6, 4);
    public static final TilePoint SHOPKEEPER_TILE = new TilePoint(6, 8);
    /** The shopkeeper's shop, which sells logs. */
    public static final int SHOP = 0;
    public static final int SHOP_LOGS = 5;
    private static final int GRASS = 0xFF00FF00;
    private static final int WATER = 0xFF0000FF;
    private static final int COPPER_ROCK = 0xFFA2A2A2;
    private static final int TREE_COLOUR = 0xFF4A883A;

    private TestServers() {
    }

    public static ServerConfig config(Path folder, Duration handshakeTimeout) throws Exception {
        // A server restarted on the same folder keeps its certificate, cache and accounts.
        if (!Files.exists(folder.resolve(CACHE_FILE))) {
            DevCertificate.write(folder);
            writeCache(folder.resolve(CACHE_FILE));
        }
        return new ServerConfig("127.0.0.1", 0, folder.resolve(DevCertificate.CERTIFICATE_FILE),
            folder.resolve(DevCertificate.KEY_FILE), folder.resolve(CACHE_FILE),
            new ServerConfig.Accounts(folder.resolve(ACCOUNTS_FILE), PASSWORD_ITERATIONS),
            new ServerConfig.Timeouts(handshakeTimeout, Duration.ofSeconds(10), Duration.ofSeconds(30),
                Duration.ofSeconds(60), Duration.ofSeconds(30), Duration.ofSeconds(10)),
            new ServerConfig.Limits(CONNECTIONS_PER_ADDRESS, LOGIN_ATTEMPTS_PER_MINUTE));
    }

    public static void writeCache(Path file) throws Exception {
        var blob = new byte[200_000];
        new Random(7).nextBytes(blob);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            writeItems(connection);
            statement.execute("""
                CREATE TABLE npcs (id INTEGER PRIMARY KEY, name TEXT, description TEXT, sprite_sheet_id INTEGER,
                size INTEGER, combat_level INTEGER, actions TEXT, atk_speed INTEGER, health INTEGER, attack INTEGER,
                strength INTEGER, defence INTEGER, ranged INTEGER, magic INTEGER, death_delay INTEGER,
                respawn_ticks INTEGER)""");
            statement.execute("INSERT INTO npcs VALUES (%d, 'Cow', 'Moo.', 1, 1, 2, 'Attack||||Examine', 4, 8, 1, 1, 1, 1, 1, 4, 30)"
                .formatted(COW));
            statement.execute("INSERT INTO npcs VALUES (%d, 'Banker', '', 1, 1, 0, 'Talk-to|Bank|||Examine', 4, 8, 1, 1, 1, 1, 1, 4, 30)"
                .formatted(BANKER));
            statement.execute("INSERT INTO npcs VALUES (%d, 'Shopkeeper', '', 1, 1, 0, 'Talk-to|Trade|||Examine', 4, 8, 1, 1, 1, 1, 1, 4, 30)"
                .formatted(SHOPKEEPER));
            statement.execute("""
                CREATE TABLE npc_drops (id INTEGER PRIMARY KEY, npc_id INTEGER, item_id INTEGER, rarity TEXT,
                min_amount INTEGER, max_amount INTEGER, weight INTEGER)""");
            statement.execute("INSERT INTO npc_drops VALUES (1, %d, %d, 'ALWAYS', 3, 3, 1)".formatted(COW, ItemId.COINS));
            statement.execute("""
                CREATE TABLE npc_spawns (id INTEGER PRIMARY KEY, region_id INTEGER, npc_id INTEGER, tile_x INTEGER,
                tile_y INTEGER, wander INTEGER, dialogue_id TEXT)""");
            statement.execute("INSERT INTO npc_spawns VALUES (1, %d, %d, 5, 5, 0, '')".formatted(WEST_REGION, COW));
            statement.execute("INSERT INTO npc_spawns VALUES (2, %d, %d, %d, %d, 0, '')"
                .formatted(WEST_REGION, BANKER, BANKER_TILE.x(), BANKER_TILE.y()));
            statement.execute("INSERT INTO npc_spawns VALUES (3, %d, %d, %d, %d, 0, '')"
                .formatted(WEST_REGION, SHOPKEEPER, SHOPKEEPER_TILE.x(), SHOPKEEPER_TILE.y()));
            statement.execute("""
                CREATE TABLE shops (id INTEGER PRIMARY KEY, name TEXT, npc_id INTEGER, general_store INTEGER,
                stock TEXT)""");
            statement.execute("INSERT INTO shops VALUES (%d, 'Log Shop', %d, 0, '%d:%d')"
                .formatted(SHOP, SHOPKEEPER, ItemId.NORMAL_LOGS, SHOP_LOGS));
            statement.execute("CREATE TABLE dialogues (id INTEGER PRIMARY KEY, dialogue_id TEXT, start_frame_id TEXT, frames BLOB)");
            writeSkilling(statement);
            writeCombat(statement);
            statement.execute("CREATE TABLE maps (id TEXT PRIMARY KEY, png_data BLOB)");
            try (var insert = connection.prepareStatement("INSERT INTO maps VALUES ('island', ?)")) {
                insert.setBytes(1, blob);
                insert.executeUpdate();
            }
            writeWorld(connection);
        }
    }

    /**
     * Cutting the tree, with the stone hatchet, gives logs and 25 Woodcutting experience, and runs it out to a stump
     * one time in ten; burning the logs, with the tinderbox, gives 40 Firemaking; cooking fish on a fire gives 30
     * Cooking.
     */
    private static void writeSkilling(java.sql.Statement statement) throws Exception {
        statement.execute("""
            CREATE TABLE skill_resources (id INTEGER PRIMARY KEY, object_id INTEGER, skill TEXT, level_required INTEGER,
            experience INTEGER, product_item_id INTEGER, depletion_chance INTEGER, respawn_ticks INTEGER,
            depleted_object_id INTEGER)""");
        statement.execute("INSERT INTO skill_resources VALUES (1, %d, 'WOODCUTTING', 1, 25, %d, 10, 10, %d)"
            .formatted(TREE_OBJECT, ItemId.NORMAL_LOGS, STUMP_OBJECT));
        statement.execute("""
            CREATE TABLE skill_tools (id INTEGER PRIMARY KEY, item_id INTEGER, skill TEXT, power INTEGER,
            level_required INTEGER)""");
        statement.execute("INSERT INTO skill_tools VALUES (1, %d, 'WOODCUTTING', 1, 1), (2, %d, 'FIREMAKING', 1, 1)"
            .formatted(ItemId.STONE_HATCHET, ItemId.TINDERBOX));
        statement.execute("""
            CREATE TABLE skill_recipes (id INTEGER PRIMARY KEY, skill TEXT, station_object_id INTEGER,
            input_item_id INTEGER, secondary_item_id INTEGER, output_item_id INTEGER, fail_item_id INTEGER,
            level_required INTEGER, experience INTEGER, no_fail_level INTEGER, input_amount INTEGER,
            secondary_amount INTEGER, output_amount INTEGER, tool_item_id INTEGER)""");
        statement.execute("INSERT INTO skill_recipes VALUES (%d, 'COOKING', %d, %d, -1, %d, %d, 1, 30, 20, 1, 0, 1, -1)"
            .formatted(COOK_FISH_RECIPE, FIRE_OBJECT, ItemId.RAW_FISH, ItemId.COOKED_FISH, ItemId.BURNT_FISH));
        statement.execute("""
            CREATE TABLE fire_logs (id INTEGER PRIMARY KEY, item_id INTEGER, level_required INTEGER, experience INTEGER,
            burn_ticks INTEGER, fire_object_id INTEGER)""");
        statement.execute("INSERT INTO fire_logs VALUES (1, %d, 1, 40, 50, %d)".formatted(ItemId.NORMAL_LOGS, FIRE_OBJECT));
    }

    /** No weapon, ammunition or spell yet: players fight with their fists. */
    private static void writeCombat(java.sql.Statement statement) throws Exception {
        statement.execute("""
            CREATE TABLE weapons (id INTEGER PRIMARY KEY, item_id INTEGER, combat_type TEXT, attack_range INTEGER,
            requires_ammo INTEGER)""");
        statement.execute("""
            CREATE TABLE ammunition (id INTEGER PRIMARY KEY, item_id INTEGER, ranged_strength INTEGER,
            projectile_texture_id INTEGER)""");
        statement.execute("""
            CREATE TABLE spells (id INTEGER PRIMARY KEY, name TEXT, level_required INTEGER, experience INTEGER,
            max_hit INTEGER, attack_range INTEGER, projectile_texture_id INTEGER, rune_costs TEXT)""");
    }

    /** Every item in the starter pack, those given more than one of stacking, as the real ones do. */
    private static void writeItems(Connection connection) throws Exception {
        try (var statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE items (id INTEGER PRIMARY KEY, name TEXT, description TEXT, sprite_id INTEGER,
                off_accuracy INTEGER, off_melee INTEGER, off_ranged INTEGER, off_magic INTEGER, def_melee INTEGER,
                def_ranged INTEGER, def_magic INTEGER, atk_speed INTEGER, value INTEGER, tradeable INTEGER,
                equippable INTEGER, equip_slot INTEGER, backpack_actions TEXT, ground_actions TEXT, stackable INTEGER,
                heal_amount INTEGER, req_skill TEXT, req_level INTEGER)""");
        }
        try (var insert = connection.prepareStatement("""
            INSERT INTO items (id, name, description, sprite_id, off_accuracy, off_melee, off_ranged, off_magic,
            def_melee, def_ranged, def_magic, atk_speed, value, tradeable, equippable, equip_slot, backpack_actions,
            ground_actions, stackable, heal_amount, req_skill, req_level)
            VALUES (?, ?, '', 0, 0, 0, 0, 0, 0, 0, 0, 4, 1, 1, 0, -1, 'Drop', 'Take', ?, 0, '', 0)""")) {
            for (var entry : StarterPack.ITEMS) {
                insert.setInt(1, entry.itemId());
                insert.setString(2, "Item " + entry.itemId());
                insert.setInt(3, entry.amount() > 1 ? 1 : 0);
                insert.executeUpdate();
            }
            for (var itemId : List.of(ItemId.NORMAL_LOGS, ItemId.RAW_FISH, ItemId.COOKED_FISH, ItemId.BURNT_FISH)) {
                insert.setInt(1, itemId);
                insert.setString(2, "Item " + itemId);
                insert.setInt(3, 0);
                insert.executeUpdate();
            }
        }
    }

    private static void writeWorld(Connection connection) throws Exception {
        try (var statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE objects (id INTEGER PRIMARY KEY, name TEXT, description TEXT, texture_id INTEGER,
                actions TEXT, size INTEGER)""");
            statement.execute("""
                INSERT INTO objects VALUES (1, 'Copper rock', '', 0, 'Mine||||Examine', 1),
                (%d, 'Tree stump', '', 0, '||||Examine', 1), (%d, 'Tree', '', 0, 'Chop||||Examine', 1),
                (%d, 'Fire', '', 0, 'Cook|Add-logs|||Examine', 1)""".formatted(STUMP_OBJECT, TREE_OBJECT, FIRE_OBJECT));
            statement.execute("""
                CREATE TABLE regions (id INTEGER PRIMARY KEY, name TEXT, landscape_map_id TEXT, object_map_id TEXT,
                grid_x INTEGER, grid_y INTEGER, connected INTEGER, spawn_x INTEGER, spawn_y INTEGER)""");
            statement.execute("""
                INSERT INTO regions VALUES
                (%d, 'West', 'land', 'things', 0, 0, 1, 6, 6),
                (%d, 'East', 'land', 'things', 1, 0, 1, 6, 6),
                (%d, 'Island', 'land', 'things', 5, 5, 0, 6, 6)""".formatted(WEST_REGION, EAST_REGION, ISLAND_REGION));
            statement.execute("""
                CREATE TABLE tiles (id INTEGER PRIMARY KEY, name TEXT, color_hex TEXT, layer TEXT, walkable INTEGER,
                texture_id INTEGER, object_id INTEGER)""");
            statement.execute("""
                INSERT INTO tiles VALUES (0, 'Grass', '#00FF00', 'GROUND', 1, 0, -1),
                (1, 'Water', '#0000FF', 'GROUND', 0, 0, -1), (2, 'Copper rock', '#A2A2A2', 'OBJECT', 0, -1, 1),
                (3, 'Tree', '#4A883A', 'OBJECT', 0, -1, %d)""".formatted(TREE_OBJECT));
        }
        var land = new BufferedImage(MAP_SIZE, MAP_SIZE, BufferedImage.TYPE_INT_ARGB);
        var things = new BufferedImage(MAP_SIZE, MAP_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (var x = 0; x < MAP_SIZE; x++) {
            for (var y = 0; y < MAP_SIZE; y++) {
                land.setRGB(x, y, GRASS);
            }
        }
        land.setRGB(POND.x(), POND.y(), WATER);
        things.setRGB(ROCK.x(), ROCK.y(), COPPER_ROCK);
        things.setRGB(TREE.x(), TREE.y(), TREE_COLOUR);
        try (var insert = connection.prepareStatement("INSERT INTO maps VALUES (?, ?)")) {
            for (var map : List.of(Map.entry("land", land), Map.entry("things", things))) {
                var png = new ByteArrayOutputStream();
                ImageIO.write(map.getValue(), "png", png);
                insert.setString(1, map.getKey());
                insert.setBytes(2, png.toByteArray());
                insert.executeUpdate();
            }
        }
    }
}
