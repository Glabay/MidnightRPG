package dev.midnightcoder.server.combat;

import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.server.npc.NpcRules;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.combat.CombatBonuses;
import dev.midnightcoder.shared.combat.CombatFormulas;
import dev.midnightcoder.shared.combat.CombatStyle;
import dev.midnightcoder.shared.combat.CombatType;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.*;
import java.util.function.BiConsumer;

/**
 * Every fight in the world: players attacking the NPC they chose once it is in reach, NPCs fighting back and
 * chasing whoever hit them, health, deaths and the experience fights give. Each player is told of the hits and
 * projectiles in their region, and of their own health. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class CombatRules<K> {
    private static final int TICK_MILLIS = 600;
    /** A player may log out once 5 seconds, to the nearest tick, have passed since they last hit or were hit. */
    static final int COMBAT_TICKS = 8;

    static final String NO_AMMUNITION = "You have no ammunition left in your quiver.";
    private static final int DEFAULT_ATTACK_TICKS = 4;
    private static final int DEFAULT_REACH = 1;

    /** What fights need of each player, which the other rules keep. */
    public interface Players<K> {
        Optional<Presence> presence(K key);

        int level(K key, SkillType skill);

        void addExperience(K key, SkillType skill, int amount);

        CombatBonuses bonuses(K key);

        /** @return the id of the item worn in the slot, or -1 */
        int worn(K key, EquipmentSlot slot);

        /** @return whether one of the quivered ammunition was there to use up */
        boolean useAmmunition(K key);

        /** Takes the runes from the backpack if all of them are there; otherwise takes none. */
        boolean useRunes(K key, List<SpellDefinition.RuneCost> runes);

        void message(K key, String text);

        /** The NPC the player killed is gone: drop its loot. */
        void killed(K key, ServerNpc npc);

        /** The player died and is at full health again. */
        void died(K key);
    }

    /** A hit or projectile to show those in the region, with players named by their number on the server. */
    private record Shown(
        ServerRegion region,
        ServerPacket packet
    ) {}

    /** An NPC's side of a fight: whom it fights and when it may next attack. */
    private static final class NpcFight<K> {
        private final K target;
        private int delay;

        private NpcFight(K target, int delay) {
            this.target = target;
            this.delay = delay;
        }
    }

    private final NpcRules<K> npcs;
    private final CombatDefinitions definitions;
    private final Players<K> players;
    private final Random random;
    private final Map<K, Fighter> fighters = new LinkedHashMap<>();
    private final Map<ServerNpc, NpcFight<K>> fights = new LinkedHashMap<>();
    private final Map<ServerNpc, K> killers = new HashMap<>();
    private final List<Shown> shown = new ArrayList<>();

    public CombatRules(NpcRules<K> npcs, CombatDefinitions definitions, Players<K> players, Random random) {
        this.npcs = npcs;
        this.definitions = definitions;
        this.players = players;
        this.random = random;
    }

    /** Brings a player who just logged in into fights, with the health they left with, or full health. */
    public void enter(K key, OptionalInt health) {
        var max = maxHealth(key);
        var fighter = new Fighter(Math.clamp(health.orElse(max), 1, max));
        fighters.put(key, fighter);
        players.presence(key)
            .ifPresent(presence -> presence.showHealth(fighter.health, max));
    }

    /**
     * @return whole seconds, rounded up, until the player is out of combat and may log out; 0 for a player out of
     * it, or not in the game
     */
    public int secondsInCombat(K key) {
        var fighter = fighters.get(key);
        return fighter == null
            ? 0
            : (fighter.combatTicks * TICK_MILLIS + 999) / 1000;
    }

    /** @return the player's health now, if they are in the game */
    public OptionalInt health(K key) {
        var fighter = fighters.get(key);
        return fighter == null
            ? OptionalInt.empty()
            : OptionalInt.of(fighter.health);
    }

    /** @return the health of a player who is leaving, to be kept */
    public OptionalInt leave(K key) {
        fights.values()
            .removeIf(fight -> fight.target.equals(key));
        var fighter = fighters.remove(key);
        return fighter == null
            ? OptionalInt.empty()
            : OptionalInt.of(fighter.health);
    }

    /** Sets the player on the NPC, if it is there to be fought in their region. */
    public void attack(K key, ClientPacket.Attack attack) {
        var fighter = fighters.get(key);
        players.presence(key)
            .filter(Presence::isPlaced)
            .flatMap(presence -> npcs.alive(presence.region(), attack.npcIndex()))
            .ifPresent(npc -> {
                if (fighter != null) {
                    fighter.target = npc;
                }
            });
    }

    public void chooseStyle(K key, ClientPacket.ChooseCombatStyle choice) {
        var fighter = fighters.get(key);
        if (fighter != null) {
            fighter.choose(choice.style());
        }
    }

    /** Casts the spell on every attack from now on, if it is one; no spell goes back to the weapon. */
    public void autocast(K key, ClientPacket.Autocast autocast) {
        var fighter = fighters.get(key);
        if (fighter == null) {
            return;
        }
        if (autocast.spellId() == ClientPacket.Autocast.NO_SPELL) {
            fighter.spell = null;
        }
        else {
            definitions.spell(autocast.spellId())
                .ifPresent(spell -> fighter.spell = spell);
        }
    }

    /** Lets every player and NPC in a fight attack, if it is in reach and its time, and NPCs close in. */
    public void tick() {
        shown.clear();
        fighters.forEach(this::tickPlayer);
        var dead = new HashSet<K>();
        fights.entrySet()
            .removeIf(entry -> {
                var going = tickNpc(entry.getKey(), entry.getValue(), dead);
                if (! going) {
                    entry.getKey()
                        .setFighting(false);
                }
                return ! going;
            });
        fights.entrySet()
            .removeIf(entry -> dead.contains(entry.getValue().target) && endFight(entry.getKey()));
    }

    private static boolean endFight(ServerNpc npc) {
        npc.setFighting(false);
        return true;
    }

    private void tickPlayer(K key, Fighter fighter) {
        if (fighter.delay > 0) {
            fighter.delay--;
        }
        if (fighter.combatTicks > 0) {
            fighter.combatTicks--;
        }
        var target = fighter.target;
        var presence = players.presence(key)
            .filter(Presence::isPlaced)
            .orElse(null);
        if (target == null || presence == null) {
            return;
        }
        if (! target.isAlive() || target.region() != presence.region()) {
            fighter.target = null;
            return;
        }
        if (fighter.delay > 0 || presence.tile()
                                     .chebyshevDistance(target.tile()) > reach(key, fighter)) {
            return;
        }
        switch (type(key, fighter)) {
            case MELEE -> melee(key, presence, fighter, target);
            case RANGED -> ranged(key, presence, fighter, target);
            case MAGIC -> cast(key, presence, fighter, target);
        }
        fighter.delay = attackTicks(key, fighter);
    }

    private void melee(K key, Presence presence, Fighter fighter, ServerNpc target) {
        var style = fighter.melee;
        var maxHit = maxHit(
            players.level(key, SkillType.STRENGTH), style.getStrengthBoost(), players.bonuses(key)
                .melee()
        );
        var damage = roll(key, target, CombatType.MELEE, SkillType.ATTACK, style.getAttackBoost(), maxHit);
        styleExperience(key, style, damage);
        hitNpc(key, presence, target, damage);
    }

    private void ranged(K key, Presence presence, Fighter fighter, ServerNpc target) {
        var weapon = definitions.weapon(players.worn(key, EquipmentSlot.WEAPON))
            .orElseThrow();
        var ammo = definitions.ammunition(players.worn(key, EquipmentSlot.QUIVER));
        if (weapon.isRequiresAmmo() && (ammo.isEmpty() || ! players.useAmmunition(key))) {
            players.message(key, NO_AMMUNITION);
            fighter.target = null;
            return;
        }
        var style = fighter.ranged;
        var maxHit = maxHit(
            players.level(key, SkillType.RANGED), style.getStrengthBoost(), ammo.map(definition -> definition.getRangedStrength())
                .orElse(0)
        );
        var damage = roll(key, target, CombatType.RANGED, SkillType.RANGED, style.getAttackBoost(), maxHit);
        styleExperience(key, style, damage);
        launch(
            presence, target, ammo.map(definition -> definition.getProjectileTextureId())
                .orElse(- 1)
        );
        hitNpc(key, presence, target, damage);
    }

    private void cast(K key, Presence presence, Fighter fighter, ServerNpc target) {
        var spell = fighter.spell;
        if (players.level(key, SkillType.MAGIC) < spell.getLevelRequired()) {
            players.message(key, "You need a Magic level of %d to cast %s.".formatted(spell.getLevelRequired(), spell.getName()));
            fighter.target = null;
            return;
        }
        if (! players.useRunes(key, spell.parseRuneCosts())) {
            players.message(key, "You do not have enough runes to cast %s.".formatted(spell.getName()));
            fighter.target = null;
            return;
        }
        var damage = roll(key, target, CombatType.MAGIC, SkillType.MAGIC, 0, spell.getMaxHit());
        players.addExperience(key, SkillType.MAGIC, CombatFormulas.magicExperience(spell.getExperience(), damage));
        players.addExperience(key, SkillType.HITPOINTS, CombatFormulas.hitpointsExperience(damage));
        launch(presence, target, spell.getProjectileTextureId());
        hitNpc(key, presence, target, damage);
    }

    private int roll(K key, ServerNpc target, CombatType type, SkillType skill, int boost, int maxHit) {
        var attack = CombatFormulas.roll(
            CombatFormulas.effectiveLevel(players.level(key, skill), boost), players.bonuses(key)
                .attackBonus(type)
        );
        var defence = CombatFormulas.roll(
            CombatFormulas.effectiveLevel(
                Math.max(
                    1, target.definition()
                        .getDefence()
                ), 0
            ), 0
        );
        return CombatFormulas.rollDamage(random, CombatFormulas.hitChance(attack, defence), maxHit);
    }

    private static int maxHit(int level, int boost, int strengthBonus) {
        return CombatFormulas.maxHit(CombatFormulas.effectiveLevel(level, boost), strengthBonus);
    }

    private void styleExperience(K key, CombatStyle style, int damage) {
        var skills = style.getTrainedSkills();
        var experience = CombatFormulas.styleExperience(damage, skills.size());
        skills.forEach(skill -> players.addExperience(key, skill, experience));
        players.addExperience(key, SkillType.HITPOINTS, CombatFormulas.hitpointsExperience(damage));
    }

    private void launch(Presence presence, ServerNpc target, int textureId) {
        if (textureId >= 0) {
            shown.add(new Shown(presence.region(), new ServerPacket.ProjectileShown(player(presence), npc(target), textureId)));
        }
    }

    /** Lands the hit; the NPC fights back if it isn't fighting already, or remembers who killed it. */
    private void hitNpc(K key, Presence presence, ServerNpc target, int damage) {
        target.hit(damage);
        fighters.get(key).combatTicks = COMBAT_TICKS;
        shown.add(new Shown(target.region(), new ServerPacket.HitShown(npc(target), damage)));
        if (! target.isAlive()) {
            killers.put(target, key);
            fights.remove(target);
            fighters.get(key).target = null;
            return;
        }
        var fight = fights.get(target);
        if (fight == null || ! fighters.containsKey(fight.target)) {
            fights.put(target, new NpcFight<>(key, npcAttackTicks(target)));
            target.setFighting(true);
        }
    }

    /** @return whether the fight goes on; a player who died there is added to the dead */
    private boolean tickNpc(ServerNpc npc, NpcFight<K> fight, HashSet<K> dead) {
        var fighter = fighters.get(fight.target);
        var presence = players.presence(fight.target)
            .filter(Presence::isPlaced)
            .orElse(null);
        if (! npc.isAlive() || fighter == null || presence == null || presence.region() != npc.region() || dead.contains(fight.target)) {
            return false;
        }
        if (fight.delay > 0) {
            fight.delay--;
        }
        if (npc.tile()
                .chebyshevDistance(presence.tile()) > DEFAULT_REACH) {
            if (! npc.isWalking()) {
                stepToward(npc, presence.tile());
            }
            return true;
        }
        npc.walk(List.of());
        if (fight.delay <= 0) {
            fight.delay = npcAttackTicks(npc);
            if (hitPlayer(npc, fight.target, presence, fighter)) {
                dead.add(fight.target);
                return false;
            }
        }
        return true;
    }

    /** @return whether the hit killed the player */
    private boolean hitPlayer(ServerNpc npc, K key, Presence presence, Fighter fighter) {
        var definition = npc.definition();
        var attack = CombatFormulas.roll(CombatFormulas.effectiveLevel(Math.max(1, definition.getAttack()), 0), 0);
        var defenceBoost = type(key, fighter) == CombatType.MAGIC
            ? 0
            : fighter.style(type(key, fighter))
                .getDefenceBoost();
        var defence = CombatFormulas.roll(
            CombatFormulas.effectiveLevel(players.level(key, SkillType.DEFENCE), defenceBoost), players.bonuses(key)
                .defenceBonus(CombatType.MELEE)
        );
        var maxHit = maxHit(Math.max(1, definition.getStrength()), 0, 0);
        var damage = CombatFormulas.rollDamage(random, CombatFormulas.hitChance(attack, defence), maxHit);
        fighter.health = Math.max(0, fighter.health - damage);
        fighter.combatTicks = COMBAT_TICKS;
        shown.add(new Shown(presence.region(), new ServerPacket.HitShown(player(presence), damage)));
        if (fighter.health == 0) {
            fighter.health = maxHealth(key);
            fighter.target = null;
            fighter.delay = 0;
            fighter.combatTicks = 0;
            players.died(key);
            return true;
        }
        if (fighter.target == null || ! fighter.target.isAlive()) {
            fighter.target = npc;
            fighter.delay = Math.max(fighter.delay, attackTicks(key, fighter));
        }
        return false;
    }

    /** Takes one step straight at the tile, as the game's NPCs did: diagonally if it can, else along an open axis. */
    private static void stepToward(ServerNpc npc, TilePoint target) {
        var from = npc.tile();
        var dx = Integer.signum(target.x() - from.x());
        var dy = Integer.signum(target.y() - from.y());
        var collision = npc.region()
            .collision();
        for (var step : new int[][] {
            {
                dx,
                dy
            },
            {
                dx,
                0
            },
            {
                0,
                dy
            }
        }) {
            var next = from.step(step[0], step[1]);
            if ((step[0] != 0 || step[1] != 0) && collision.canStep(from.x(), from.y(), next.x(), next.y())) {
                npc.walk(List.of(next));
                return;
            }
        }
    }

    /** An NPC's death is over and it is gone: its killer gets the drop, if they are still here. */
    public void gone(ServerNpc npc) {
        var killer = killers.remove(npc);
        if (killer != null && fighters.containsKey(killer)) {
            players.killed(killer, npc);
        }
    }

    /** Tells the player of their health, if it changed, and of the hits and projectiles in their region. */
    public void sync(K key, Presence presence, BiConsumer<K, ServerPacket> send) {
        var fighter = fighters.get(key);
        if (fighter == null) {
            return;
        }
        var max = maxHealth(key);
        presence.showHealth(fighter.health, max);
        if (fighter.health != fighter.sentHealth || max != fighter.sentMaxHealth) {
            fighter.sentHealth = fighter.health;
            fighter.sentMaxHealth = max;
            send.accept(key, new ServerPacket.HealthUpdate(fighter.health, max));
        }
        shown.stream()
            .filter(event -> event.region() == presence.region())
            .forEach(event -> send.accept(key, asSeenBy(event.packet(), presence.index())));
    }

    private static ServerPacket asSeenBy(ServerPacket packet, int viewer) {
        return switch (packet) {
            case ServerPacket.HitShown(
                var target,
                var damage
            ) -> new ServerPacket.HitShown(asSeenBy(target, viewer), damage);
            case ServerPacket.ProjectileShown(
                var source,
                var target,
                var texture
            ) -> new ServerPacket.ProjectileShown(asSeenBy(source, viewer), asSeenBy(target, viewer), texture);
            default -> packet;
        };
    }

    private static ServerPacket.MobRef asSeenBy(ServerPacket.MobRef mob, int viewer) {
        return mob.kind() == ServerPacket.MobKind.PLAYER && mob.index() == viewer
            ? new ServerPacket.MobRef(ServerPacket.MobKind.YOU, 0)
            : mob;
    }

    private static ServerPacket.MobRef player(Presence presence) {
        return new ServerPacket.MobRef(ServerPacket.MobKind.PLAYER, presence.index());
    }

    private static ServerPacket.MobRef npc(ServerNpc npc) {
        return new ServerPacket.MobRef(ServerPacket.MobKind.NPC, npc.index());
    }

    /** @return the kind of attack the player makes: their spell, else their weapon's, a magic weapon being swung */
    private CombatType type(K key, Fighter fighter) {
        if (fighter.spell != null) {
            return CombatType.MAGIC;
        }
        var type = definitions.weapon(players.worn(key, EquipmentSlot.WEAPON))
            .map(weapon -> CombatType.fromCache(weapon.getCombatType()))
            .orElse(CombatType.MELEE);
        return type == CombatType.MAGIC
            ? CombatType.MELEE
            : type;
    }

    private int reach(K key, Fighter fighter) {
        var weapon = definitions.weapon(players.worn(key, EquipmentSlot.WEAPON));
        return switch (type(key, fighter)) {
            case MAGIC -> fighter.spell.getAttackRange();
            case RANGED -> weapon.orElseThrow()
                               .getAttackRange() + fighter.ranged.getRangeModifier();
            case MELEE -> weapon.map(definition -> definition.getAttackRange())
                .orElse(DEFAULT_REACH);
        };
    }

    private int attackTicks(K key, Fighter fighter) {
        var ticks = definitions.attackSpeed(players.worn(key, EquipmentSlot.WEAPON))
            .orElse(DEFAULT_ATTACK_TICKS);
        if (type(key, fighter) == CombatType.RANGED) {
            ticks += fighter.ranged.getSpeedModifierTicks();
        }
        return Math.max(1, ticks);
    }

    private static int npcAttackTicks(ServerNpc npc) {
        return Math.max(
            1, npc.definition()
                .getAttackSpeed()
        );
    }

    private int maxHealth(K key) {
        return Math.max(1, players.level(key, SkillType.HITPOINTS));
    }

    /** Heals the player by up to the amount, never past their Hitpoints level. */
    public void heal(K key, int amount) {
        var fighter = fighters.get(key);
        if (fighter != null) {
            fighter.health = Math.min(maxHealth(key), fighter.health + Math.max(0, amount));
        }
    }
}
