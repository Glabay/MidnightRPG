package dev.midnightcoder.server.skill;

import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.item.PlayerItems;
import dev.midnightcoder.server.object.ObjectRules;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import static dev.midnightcoder.server.TestServers.COOK_FISH_RECIPE;
import static dev.midnightcoder.server.TestServers.FIRE_OBJECT;
import static dev.midnightcoder.server.TestServers.ROCK;
import static dev.midnightcoder.server.TestServers.STUMP_OBJECT;
import static dev.midnightcoder.server.TestServers.TREE;
import static dev.midnightcoder.server.TestServers.TREE_OBJECT;
import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link SkillingRules}: gathering, lighting fires, adding logs and cooking, run on the server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class SkillingRulesTest {
    private static final TilePoint BY_TREE = new TilePoint(TREE.x() + 1, TREE.y());
    private static final TilePoint CAMP = new TilePoint(5, 5);

    private final Dice dice = new Dice();
    private final FakePlayers players = new FakePlayers();
    private ServerRegion west;
    private ObjectRules<String> objects;
    private SkillingRules<String> rules;
    private ItemDefinitions items;

    @BeforeEach
    void setUp(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        var world = ServerWorld.load(cache);
        west = world.region(WEST_REGION).orElseThrow();
        items = ItemDefinitions.load(cache);
        objects = new ObjectRules<>(world);
        players.places = new WorldRules<>(world);
        rules = new SkillingRules<>(SkillingDefinitions.load(cache), items, objects, players, dice);
    }

    @Test
    @DisplayName("chopping gives logs and experience each time it succeeds, until the tree runs out for everyone")
    void gathering() {
        enter("alice", BY_TREE);
        enter("bob", new TilePoint(TREE.x(), TREE.y() + 1));
        rules.objectOption("alice", chop());
        rules.objectOption("bob", chop());
        ticks(3);
        assertEquals(1, players.items.get("alice").backpack().count(ItemId.NORMAL_LOGS));
        assertEquals(25, players.experience("alice", SkillType.WOODCUTTING));
        assertEquals(List.of("You get some item 10."), players.messages.get("alice"));
        assertEquals(List.of(new ServerPacket.SkillDone(ServerPacket.SkillDoneKind.GATHERED, ItemId.NORMAL_LOGS)),
            players.done.get("alice"));
        assertEquals(new ServerPacket.Skilling(ItemId.STONE_HATCHET, Gathering.CYCLE_TICKS, 2), skilling("alice"));

        dice.roll = 0;
        ticks(3);
        assertEquals(Optional.of(STUMP_OBJECT), objects.objectAt(west, TREE));
        ticks(1);
        assertEquals(ServerPacket.Skilling.NONE, skilling("alice"));
        assertEquals(ServerPacket.Skilling.NONE, skilling("bob"), "the tree ran out under them too");
    }

    @Test
    @DisplayName("gathering needs the object to be there, a tool, and the player to stay by it")
    void gatheringRefused() {
        enter("alice", BY_TREE);
        rules.objectOption("alice", new ClientPacket.ObjectOption(TREE, TREE_OBJECT + 1, "Chop"));
        rules.objectOption("alice", new ClientPacket.ObjectOption(ROCK, 1, "Mine"));
        assertEquals(List.of(SkillingRules.NOTHING_HAPPENS), players.messages.get("alice"), "nothing comes of a rock");
        assertEquals(ServerPacket.Skilling.NONE, skilling("alice"));

        players.items.get("alice").backpack().remove(ItemId.STONE_HATCHET, 1);
        rules.objectOption("alice", chop());
        assertEquals("You need a woodcutting tool you have the level to use.", players.messages.get("alice").getLast());

        enter("bob", new TilePoint(8, 2));
        rules.objectOption("bob", chop());
        ticks(1);
        assertEquals(ServerPacket.Skilling.NONE, skilling("bob"), "too far off, and not walking there");
    }

    @Test
    @DisplayName("logs are lit where the player stands, take more logs once burning, and cook fish on the fire")
    void firesAndCooking() {
        enter("alice", CAMP);
        var backpack = players.items.get("alice").backpack();
        backpack.add(item(ItemId.NORMAL_LOGS));
        backpack.add(item(ItemId.NORMAL_LOGS));
        backpack.add(item(ItemId.RAW_FISH));
        rules.light("alice", new ClientPacket.Light(backpack.findSlot(ItemId.NORMAL_LOGS), ItemId.NORMAL_LOGS));
        ticks(Lighting.CYCLE_TICKS);
        assertEquals(Optional.of(FIRE_OBJECT), objects.objectAt(west, CAMP));
        assertEquals(1, backpack.count(ItemId.NORMAL_LOGS));
        assertEquals(40, players.experience("alice", SkillType.FIREMAKING));
        assertEquals(new ServerPacket.SkillDone(ServerPacket.SkillDoneKind.FIRE_LIT, ItemId.NORMAL_LOGS),
            players.done.get("alice").getLast());

        rules.light("alice", new ClientPacket.Light(backpack.findSlot(ItemId.NORMAL_LOGS), ItemId.NORMAL_LOGS));
        assertEquals("You can't light a fire here.", players.messages.get("alice").getLast());
        rules.objectOption("alice", new ClientPacket.ObjectOption(CAMP, FIRE_OBJECT, "Add-logs"));
        ticks(Feeding.CYCLE_TICKS);
        assertEquals(0, backpack.count(ItemId.NORMAL_LOGS));
        assertEquals(80, players.experience("alice", SkillType.FIREMAKING));

        rules.make("alice", new ClientPacket.Make(COOK_FISH_RECIPE, Optional.empty()));
        assertEquals(Feeding.CYCLE_TICKS, skilling("alice").cycleTicks(), "fish is cooked only on a fire");
        rules.make("alice", new ClientPacket.Make(COOK_FISH_RECIPE, Optional.of(CAMP)));
        ticks(Production.CYCLE_TICKS);
        assertEquals(1, backpack.count(ItemId.COOKED_FISH));
        assertEquals(30, players.experience("alice", SkillType.COOKING));
        assertEquals("You cook the item 24.", players.messages.get("alice").getLast());
        ticks(Production.CYCLE_TICKS);
        assertEquals("You have run out of materials.", players.messages.get("alice").getLast());
        assertEquals(ServerPacket.Skilling.NONE, skilling("alice"));
    }

    @Test
    @DisplayName("stopping, as when the player walks off, ends the action and clears what is shown")
    void stopping() {
        enter("alice", BY_TREE);
        rules.objectOption("alice", chop());
        assertTrue(skilling("alice").iconItemId() != ServerPacket.Skilling.NO_ICON);
        rules.stop("alice");
        ticks(3);
        assertEquals(ServerPacket.Skilling.NONE, skilling("alice"));
        assertEquals(0, players.items.get("alice").backpack().count(ItemId.NORMAL_LOGS));
    }

    private static ClientPacket.ObjectOption chop() {
        return new ClientPacket.ObjectOption(TREE, TREE_OBJECT, "Chop");
    }

    private Item item(int itemId) {
        return items.stack(itemId, 1).orElseThrow();
    }

    private void enter(String name, TilePoint tile) {
        players.places.enter(name, name);
        players.places.place(name, new ClientPacket.Place(1, WEST_REGION, tile));
        players.items.put(name, PlayerItems.starter(items));
        players.messages.put(name, new ArrayList<>());
        players.done.put(name, new ArrayList<>());
    }

    private void ticks(int count) {
        for (var tick = 0; tick < count; tick++) {
            rules.tick();
        }
    }

    /** @return what the player is last shown training; a sync is sent only when that or more changed */
    private ServerPacket.Skilling skilling(String name) {
        players.places.sync((key, sync) -> players.lastSkilling.put(key, sync.skilling()));
        return players.lastSkilling.get(name);
    }

    /** Always succeeds, and never runs a resource out unless told to. */
    private static final class Dice extends Random {
        private int roll = 99;

        @Override
        public double nextDouble() {
            return 0.0;
        }

        @Override
        public int nextInt(int bound) {
            return Math.min(roll, bound - 1);
        }
    }

    private static final class FakePlayers implements SkillingRules.Players<String> {
        private WorldRules<String> places;
        private final Map<String, PlayerItems> items = new HashMap<>();
        private final Map<String, Map<SkillType, Integer>> experience = new HashMap<>();
        private final Map<String, List<String>> messages = new HashMap<>();
        private final Map<String, List<ServerPacket.SkillDone>> done = new HashMap<>();
        private final Map<String, ServerPacket.Skilling> lastSkilling = new HashMap<>();

        @Override
        public Optional<Presence> presence(String key) {
            return places.presence(key);
        }

        @Override
        public int level(String key, SkillType skill) {
            return 1;
        }

        @Override
        public void addExperience(String key, SkillType skill, int amount) {
            experience.computeIfAbsent(key, _ -> new EnumMap<>(SkillType.class)).merge(skill, amount, Integer::sum);
        }

        int experience(String key, SkillType skill) {
            return experience.getOrDefault(key, Map.of()).getOrDefault(skill, 0);
        }

        @Override
        public Optional<PlayerItems> items(String key) {
            return Optional.ofNullable(items.get(key));
        }

        @Override
        public void message(String key, String text) {
            messages.get(key).add(text);
        }

        @Override
        public void done(String key, ServerPacket.SkillDone skillDone) {
            done.get(key).add(skillDone);
        }
    }
}
