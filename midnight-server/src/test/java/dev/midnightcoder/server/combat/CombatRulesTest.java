package dev.midnightcoder.server.combat;

import dev.midnightcoder.cache.model.AmmunitionDefinition;
import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.cache.model.WeaponDefinition;
import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.npc.NpcRules;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.combat.CombatBonuses;
import dev.midnightcoder.shared.combat.CombatFormulas;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeAll;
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
import java.util.OptionalInt;
import java.util.Random;

import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link CombatRules}: attacks in reach and on time, NPCs fighting back and chasing, ammunition and
 * runes, kills, deaths, and what each player is shown.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class CombatRulesTest {
    private static final int GOBLIN = 20;
    private static final int BOW = 50;
    private static final int ARROWS = 51;
    private static final int RUNE = 60;
    private static final int STRIKE = 1;
    private static final TilePoint ALICE = new TilePoint(5, 5);

    private static ServerWorld world;

    private final FakePlayers players = new FakePlayers();
    private final Map<String, List<ServerPacket>> sent = new HashMap<>();
    private WorldRules<String> places;
    private NpcRules<String> npcs;
    private CombatRules<String> combat;

    @BeforeAll
    static void loadWorld(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        world = ServerWorld.load(cache);
    }

    @BeforeEach
    void setUp() {
        places = new WorldRules<>(world);
        players.places = places;
    }

    @Test
    @DisplayName("a player hits the NPC they chose once it is in reach, on their attack timer, and it fights back")
    void meleeAndRetaliation() {
        var goblin = start(new TilePoint(6, 5), 30);
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        tick();
        var maxHit = CombatFormulas.maxHit(CombatFormulas.effectiveLevel(1, 0), 0);
        assertEquals(30 - maxHit, goblin.health());
        assertEquals(CombatFormulas.styleExperience(maxHit, 1), players.experience.get(SkillType.ATTACK));
        assertTrue(goblin.isFighting());
        tick();
        assertEquals(30 - maxHit, goblin.health(), "not again until the timer runs out");
        for (var tick = 0; tick < 3; tick++) {
            tick();
        }
        assertEquals(30 - 2 * maxHit, goblin.health());
        assertTrue(health("alice") < 10, "the goblin hit back");
    }

    @Test
    @DisplayName("a spell is cast from afar, using its runes, and the NPC closes in on the caster")
    void magicAndChase() {
        var goblin = start(new TilePoint(8, 5), 30);
        players.runes = 1;
        combat.autocast("alice", new ClientPacket.Autocast(STRIKE));
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        tick();
        assertEquals(27, goblin.health());
        assertEquals(0, players.runes);
        assertEquals(5 + 3 * 2, players.experience.get(SkillType.MAGIC));
        assertEquals(new TilePoint(7, 5), goblin.tile(), "it steps toward her");
        tick();
        assertEquals(new TilePoint(6, 5), goblin.tile());
        for (var tick = 0; tick < 3; tick++) {
            tick();
        }
        assertEquals(List.of("You do not have enough runes to cast Strike."), players.messages);
    }

    @Test
    @DisplayName("a bow with nothing in the quiver stops the fight")
    void noAmmunition() {
        var goblin = start(new TilePoint(8, 5), 30);
        players.worn.put(EquipmentSlot.WEAPON, BOW);
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        tick();
        assertEquals(30, goblin.health());
        assertEquals(List.of(CombatRules.NO_AMMUNITION), players.messages);

        players.worn.put(EquipmentSlot.QUIVER, ARROWS);
        players.arrows = 1;
        players.messages.clear();
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        for (var tick = 0; tick < 4; tick++) {
            tick();
        }
        assertTrue(goblin.health() < 30, "shot once the timer the refused attack set ran out");
        assertEquals(0, players.arrows);
        assertTrue(sent("alice").contains(new ServerPacket.ProjectileShown(you(), npc(goblin), 3)));
    }

    @Test
    @DisplayName("a killed NPC drops for its killer once its death is over")
    void kills() {
        var goblin = start(new TilePoint(6, 5), 1);
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        tick();
        assertFalse(goblin.isAlive());
        assertTrue(players.killed.isEmpty(), "still dying");
        tick();
        assertEquals(List.of(goblin), players.killed);
    }

    @Test
    @DisplayName("a player the NPC kills is at full health again, told so, and the fight is over")
    void playerDeath() {
        var goblin = start(new TilePoint(6, 5), 30, OptionalInt.of(1));
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        for (var tick = 0; tick < 5 && players.died.isEmpty(); tick++) {
            tick();
        }
        assertEquals(List.of("alice"), players.died);
        assertEquals(10, health("alice"));
        assertFalse(goblin.isFighting());
        assertEquals(0, combat.secondsInCombat("alice"), "dying ends the fight, so the player may log out");
    }

    @Test
    @DisplayName("a player is in combat for 5 seconds, to the tick, after their last hit")
    void combatTimer() {
        var goblin = start(new TilePoint(6, 5), 1);
        assertEquals(0, combat.secondsInCombat("alice"));
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        tick();
        assertFalse(goblin.isAlive());
        assertEquals(5, combat.secondsInCombat("alice"));
        for (var tick = 1; tick < CombatRules.COMBAT_TICKS; tick++) {
            tick();
        }
        assertEquals(1, combat.secondsInCombat("alice"));
        tick();
        assertEquals(0, combat.secondsInCombat("alice"));
        assertEquals(0, combat.secondsInCombat("nobody"));
    }

    @Test
    @DisplayName("hits are shown to everyone in the region, each seeing their own as theirs")
    void shownToRegion() {
        var goblin = start(new TilePoint(6, 5), 30);
        enter("bob", new TilePoint(2, 2), OptionalInt.empty());
        combat.attack("alice", new ClientPacket.Attack(goblin.index()));
        for (var tick = 0; tick < 5; tick++) {
            tick();
        }
        var aliceIndex = places.presence("alice").orElseThrow().index();
        assertTrue(sent("alice").stream().anyMatch(packet -> packet instanceof ServerPacket.HitShown(var target, var _)
            && target.equals(you())), "alice sees the goblin's hit on her as on her");
        assertTrue(sent("bob").stream().anyMatch(packet -> packet instanceof ServerPacket.HitShown(var target, var _)
            && target.equals(new ServerPacket.MobRef(ServerPacket.MobKind.PLAYER, aliceIndex))), "bob sees it on alice");
        assertEquals(1, sent("bob").stream().filter(ServerPacket.HealthUpdate.class::isInstance).count());
    }

    @Test
    @DisplayName("healing raises health up to the Hitpoints level, and no higher")
    void healing() {
        start(new TilePoint(9, 9), 30, OptionalInt.of(4));
        combat.heal("alice", 3);
        tick();
        assertEquals(7, health("alice"));
        combat.heal("alice", 20);
        tick();
        assertEquals(10, health("alice"));
    }

    private ServerNpc start(TilePoint goblinAt, int goblinHealth) {
        return start(goblinAt, goblinHealth, OptionalInt.empty());
    }

    private ServerNpc start(TilePoint goblinAt, int goblinHealth, OptionalInt aliceHealth) {
        var spawn = new NpcSpawnDefinition(7);
        spawn.setRegionId(WEST_REGION);
        spawn.setNpcId(GOBLIN);
        spawn.setTileX(goblinAt.x());
        spawn.setTileY(goblinAt.y());
        var goblin = new NPCDefinition(GOBLIN);
        goblin.setHealth(goblinHealth);
        goblin.setAttack(1);
        goblin.setStrength(1);
        goblin.setDefence(1);
        goblin.setAttackSpeed(4);
        goblin.setDeathDelay(2);
        goblin.setRespawnTicks(10);
        npcs = new NpcRules<>(world, List.of(spawn), List.of(goblin), new Random(1));
        combat = new CombatRules<>(npcs, definitions(), players, new AlwaysMaxHit());
        enter("alice", ALICE, aliceHealth);
        return npcs.in(world.region(WEST_REGION).orElseThrow()).getFirst();
    }

    private void enter(String name, TilePoint tile, OptionalInt health) {
        places.enter(name, name);
        places.place(name, WEST_REGION, tile);
        combat.enter(name, health);
    }

    private void tick() {
        combat.tick();
        npcs.tick(places.occupiedRegions(), combat::gone);
        places.forEachPlaced((key, presence) ->
            combat.sync(key, presence, (to, packet) -> sent.computeIfAbsent(to, _ -> new ArrayList<>()).add(packet)));
    }

    private List<ServerPacket> sent(String name) {
        return sent.getOrDefault(name, List.of());
    }

    private int health(String name) {
        return sent(name).stream().filter(ServerPacket.HealthUpdate.class::isInstance)
            .map(ServerPacket.HealthUpdate.class::cast).toList().getLast().health();
    }

    private static ServerPacket.MobRef you() {
        return new ServerPacket.MobRef(ServerPacket.MobKind.YOU, 0);
    }

    private static ServerPacket.MobRef npc(ServerNpc npc) {
        return new ServerPacket.MobRef(ServerPacket.MobKind.NPC, npc.index());
    }

    private static CombatDefinitions definitions() {
        var bow = new WeaponDefinition(1);
        bow.setItemId(BOW);
        bow.setCombatType("RANGED");
        bow.setAttackRange(7);
        bow.setRequiresAmmo(true);
        var arrows = new AmmunitionDefinition(1);
        arrows.setItemId(ARROWS);
        arrows.setRangedStrength(10);
        arrows.setProjectileTextureId(3);
        var strike = new SpellDefinition(STRIKE);
        strike.setName("Strike");
        strike.setLevelRequired(1);
        strike.setExperience(5);
        strike.setMaxHit(3);
        strike.setAttackRange(8);
        strike.setProjectileTextureId(4);
        strike.setRuneCosts(RUNE + ":1");
        return new CombatDefinitions(new ItemDefinitions(List.of()), List.of(bow), List.of(arrows), List.of(strike));
    }

    /** Every attack lands, for the most it can. */
    private static final class AlwaysMaxHit extends Random {
        @Override
        public double nextDouble() {
            return 0;
        }

        @Override
        public int nextInt(int bound) {
            return bound - 1;
        }
    }

    /** Level 1 in all but Hitpoints, which is 10, with no gear unless a test puts some on. */
    private static final class FakePlayers implements CombatRules.Players<String> {
        private WorldRules<String> places;
        private final Map<SkillType, Integer> experience = new EnumMap<>(SkillType.class);
        private final Map<EquipmentSlot, Integer> worn = new EnumMap<>(EquipmentSlot.class);
        private final List<String> messages = new ArrayList<>();
        private final List<ServerNpc> killed = new ArrayList<>();
        private final List<String> died = new ArrayList<>();
        private int arrows;
        private int runes;

        @Override
        public Optional<Presence> presence(String key) {
            return places.presence(key);
        }

        @Override
        public int level(String key, SkillType skill) {
            return skill == SkillType.HITPOINTS ? 10 : 1;
        }

        @Override
        public void addExperience(String key, SkillType skill, int amount) {
            experience.merge(skill, amount, Integer::sum);
        }

        @Override
        public CombatBonuses bonuses(String key) {
            return CombatBonuses.NONE;
        }

        @Override
        public int worn(String key, EquipmentSlot slot) {
            return worn.getOrDefault(slot, -1);
        }

        @Override
        public boolean useAmmunition(String key) {
            return arrows > 0 && arrows-- > 0;
        }

        @Override
        public boolean useRunes(String key, List<SpellDefinition.RuneCost> costs) {
            var needed = costs.stream().mapToInt(SpellDefinition.RuneCost::amount).sum();
            if (runes < needed) {
                return false;
            }
            runes -= needed;
            return true;
        }

        @Override
        public void message(String key, String text) {
            messages.add(text);
        }

        @Override
        public void killed(String key, ServerNpc npc) {
            killed.add(npc);
        }

        @Override
        public void died(String key) {
            died.add(key);
        }
    }
}
