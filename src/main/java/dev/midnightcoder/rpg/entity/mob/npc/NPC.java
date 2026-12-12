package dev.midnightcoder.rpg.entity.mob.npc;

import dev.midnightcoder.rpg.content.tutorial.TutorialEvent;
import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.shared.drop.NPCDropTable;
import dev.midnightcoder.shared.combat.CombatStats;
import dev.midnightcoder.rpg.entity.combat.NpcCombat;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.TileMotion;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.midnightcoder.rpg.entity.combat.Combat.DEFAULT_DEATH_DELAY;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-07
 */
public class NPC extends Mob {
    private static final Logger log = LoggerFactory.getLogger(NPC.class);
    private final GameMap currentMap;
    private final Vec2i spawnPosition;
    private final NPCDefinition definition;
    private final List<Behavior> behaviors = new ArrayList<>();
    private static final AtomicInteger NEXT_INDEX = new AtomicInteger(1);

    private final int id;
    /** Tells this NPC apart from every other in the world, including others of the same kind. */
    private final int index = NEXT_INDEX.getAndIncrement();
    private final GameContext context;
    private final DropManager dropManager;
    private boolean despawned = false;
    private int respawnTimer;
    private NPCDropTable dropTable;
    /** The NPC's number on the server, once the server runs it; -1 while the game runs it itself. */
    private int serverIndex = -1;
    /** Where the server last had this NPC, once the server runs it; it then walks only where the server says. */
    private TilePoint serverTile;

    public NPC(int id, Vec2i position, GameMap currentMap, NpcManager npcManager, GameContext context, DropManager dropManager) {
        this.id = id;
        this.spawnPosition = position;
        this.motion = new TileMotion(TileMotion.fromPixels(position.getX(), position.getY()));
        this.currentMap = currentMap;
        this.definition = npcManager.getDefinition(id);
        this.context = context;
        this.dropManager = dropManager;

        this.deathDelay = GameTick.toUpdates(definition.getDeathDelay() > 0 ? definition.getDeathDelay() : DEFAULT_DEATH_DELAY);
        this.combat = new NpcCombat(this);
        this.combatStats = new CombatStats(getMaxHealth());
    }

    public int getMaxHealth() {
        if (definition.getHealth() > 0) {
            return definition.getHealth();
        }
        return definition.getCombatLevel() > 0 ? definition.getCombatLevel() * 2 : 10;
    }

    public int getWalkRadius() {
        return 0;
    }

    @Override
    public void update(double delta) {
        if (despawned) {
            if (respawnTimer > 0 && --respawnTimer == 0) {
                respawn();
            }
            return;
        }

        if (!isRunByServer() && (dying || isDead())) {
            if (!dying) onDeath();

            int ticks = Math.max(1, (int) Math.round(delta));
            deathTicks -= ticks;
            if (deathTicks <= 0) {
                despawn();
                dropItems();
                reportKill();
            }
            return;
        }

        super.update(delta);
        behaviors.forEach(behavior ->
            behavior.update(this, delta));
        motion.update(stepRule());
    }

    /** @return true when the last step has finished and nothing else is queued, so a behaviour may plan a walk */
    public boolean isIdle() {
        return motion.isReadyToStep() && !motion.hasRoute();
    }

    /** @return true when the last step has finished, so the NPC may take another */
    public boolean isReadyToStep() {
        return motion.isReadyToStep();
    }

    /**
     * Hands the NPC to the server, which from then on moves it, fights with it, and says how much health it has and
     * when it dies.
     *
     * @param index the NPC's number on the server
     */
    public void runByServer(int index) {
        serverIndex = index;
    }

    public boolean isRunByServer() {
        return serverIndex >= 0;
    }

    /** @return the NPC's number on the server, or -1 while the game runs it itself */
    public int getServerIndex() {
        return serverIndex;
    }

    /** Shows the health the server says the NPC has. */
    public void showHealth(int health) {
        combatStats.setCurrentHealth(health);
    }

    /**
     * Moves the NPC to where the server has it: a step when that is next to it, otherwise straight there. From then
     * on it walks only where the server says, not where its own behaviours would take it.
     */
    public void follow(TilePoint tile) {
        serverTile = tile;
        if (tile.equals(getTile())) {
            return;
        }
        if (getTile().chebyshevDistance(tile) == 1) {
            motion.walk(List.of(tile));
        } else {
            motion.teleport(tile);
        }
    }

    @Override
    public void walkTo(WalkGoal goal) {
        if (!isRunByServer()) {
            super.walkTo(goal);
        }
    }

    /**
     * Takes one step straight at a tile: diagonally if it can, otherwise along whichever axis is open. NPCs don't
     * plan a way around things in their path, so one can be kept at bay behind a rock. An NPC the server runs
     * doesn't.
     */
    public void stepToward(TilePoint target) {
        if (isRunByServer()) {
            return;
        }
        var dx = Integer.signum(target.x() - getTile().x());
        var dy = Integer.signum(target.y() - getTile().y());
        var rule = stepRule();
        for (var step : new int[][] {{dx, dy}, {dx, 0}, {0, dy}}) {
            var next = getTile().step(step[0], step[1]);
            var moves = step[0] != 0 || step[1] != 0;
            if (moves && rule.canStep(getTile().x(), getTile().y(), next.x(), next.y())) {
                motion.walk(List.of(next));
                return;
            }
        }
    }

    @Override
    public void onDeath() {
        super.onDeath();
        motion.stop();
        if (combat != null) {
            combat.reset();
        }
    }

    private void reportKill() {
        if (lastAttacker instanceof Player killer && context != null && context.getTutorial() != null) {
            context.getTutorial().onEvent(killer, new TutorialEvent.Killed(id));
        }
    }

    /** Drops the NPC's loot for its killer; the server drops it itself for an NPC it runs. */
    public List<GroundItem> dropItems() {
        if (isRunByServer()) {
            return List.of();
        }
        Player killer = (lastAttacker instanceof Player p) ? p : null;
        return dropManager.dropItems(this, killer);
    }

    public void despawn() {
        this.despawned = true;
        this.respawnTimer = GameTick.toUpdates(definition.getRespawnTicks());
    }

    /**
     * Brings the NPC back at full health where it first spawned, or where the server has it. NPCs with no respawn
     * time stay despawned.
     */
    protected void respawn() {
        motion.teleport(serverTile != null ? serverTile : TileMotion.fromPixels(spawnPosition.getX(), spawnPosition.getY()));
        combatStats.setCurrentHealth(getMaxHealth());
        lastAttacker = null;
        dying = false;
        despawned = false;
        clearHits();
        if (combat != null) {
            combat.reset();
        }
    }

    @Override
    public int getSkillLevel(SkillType skillType) {
        var level = switch (skillType) {
            case ATTACK -> definition.getAttack();
            case STRENGTH -> definition.getStrength();
            case DEFENCE -> definition.getDefence();
            case RANGED -> definition.getRanged();
            case MAGIC -> definition.getMagic();
            case HITPOINTS -> getMaxHealth();
            default -> 1;
        };
        return Math.max(1, level);
    }

    public boolean isDespawned() {
        return despawned;
    }

    public void setDespawned(boolean despawned) {
        this.despawned = despawned;
    }

    public NPCDropTable getDropTable() {
        return dropTable;
    }

    public void setDropTable(NPCDropTable dropTable) {
        this.dropTable = dropTable;
    }

    @Override
    public void applyHit(int damage) {
        super.applyHit(damage);
        behaviors.forEach(behavior -> behavior.onDamage(this, damage));
    }

    public void addBehavior(Behavior behavior) {
        behaviors.add(behavior);
    }

    /// Getters + Setters below

    public GameMap getCurrentMap() {
        return currentMap;
    }

    public NPCDefinition getDefinition() {
        return definition;
    }

    public Vec2i getSpawnPosition() {
        return spawnPosition;
    }

    public int getId() {
        return id;
    }

    public int getIndex() {
        return index;
    }

    @Override
    public EntityRef ref() {
        return new EntityRef.NpcRef(index);
    }

    protected int getInteractionDistance() {
        return 1;
    }

    @Override
    public NpcCombat getCombat() {
        return (NpcCombat) combat;
    }

    public GameContext getContext() {
        return context;
    }

    @Override
    public void handleMenuOption(Player player, String option) {
        if (despawned || isDead()) {
            return;
        }
        if (option.equalsIgnoreCase("attack")) {
            // The player closes the distance and swings on their own attack timer.
            player.attack(this);
        }
        else if (option.equalsIgnoreCase("examine")) {
            player.getInterfaces().showInfo(getDefinition().getName(), getDefinition().getDescription());
        }
    }
}
