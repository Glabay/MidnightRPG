package dev.midnightcoder.rpg.entity.mob;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.combat.Combat;
import dev.midnightcoder.rpg.entity.combat.CombatBonuses;
import dev.midnightcoder.rpg.entity.combat.CombatStats;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.rpg.world.Region;
import dev.midnightcoder.rpg.world.RegionEvent;
import dev.midnightcoder.shared.world.PathFinder;
import dev.midnightcoder.shared.world.StepRule;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;

import java.util.List;


/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-01
 */
public abstract class Mob extends Entity {
    /** Allows no step at all, for a mob that isn't in a region. */
    private static final StepRule NOWHERE = (fromX, fromY, toX, toY) -> false;

    protected TileMotion motion;
    protected CombatStats combatStats;
    protected Combat combat;
    protected Mob lastAttacker;
    protected int deathDelay = 4;
    protected int deathTicks = 0;
    protected boolean dying = false;

    @Override
    public void update(double delta) {
        super.update(delta);
        if (combat != null)
            combat.tick();
    }

    public int getMaxHealth() {
        return getSkillLevel(SkillType.HITPOINTS);
    }

    public void applyHit(int damage) {
        if (combatStats != null)
            combatStats.damage(damage);
        announce(new RegionEvent.Hit(ref(), damage));
        if (isDead() && !dying)
            onDeath();
    }

    public void applyHit(int damage, Mob attacker) {
        if (attacker != null)
            this.lastAttacker = attacker;
        applyHit(damage);
    }

    public void onDeath() {
        dying = true;
        deathTicks = deathDelay;
        if (combat != null)
            combat.reset();
    }

    /** Ends any hits still showing on the mob, as when it dies or comes back. */
    public void clearHits() {
        announce(new RegionEvent.HitsCleared(ref()));
    }

    /** Tells everyone who can see the mob's region about something that happened to it. */
    public void announce(RegionEvent event) {
        if (getCurrentMap() instanceof Region region) {
            region.announce(event);
        }
    }

    /** @return how messages to players' screens name this mob */
    public abstract EntityRef ref();

    public GameMap getCurrentMap() {
        return null;
    }

    /** @return the left edge, in world pixels, part-way between tiles while stepping */
    @Override
    public int getX() {
        return motion.pixelX();
    }

    /** @return the top edge, in world pixels, part-way between tiles while stepping */
    @Override
    public int getY() {
        return motion.pixelY();
    }

    @Override
    public int getWidth() {
        return Tile.TILE_SIZE;
    }

    @Override
    public int getHeight() {
        return Tile.TILE_SIZE;
    }

    public Vec2i getPosition() {
        return new Vec2i(getX(), getY());
    }

    /** @return the tile the mob stands on, or is stepping onto */
    public TilePoint getTile() {
        return motion.tile();
    }

    public Vec2i getTilePosition() {
        return new Vec2i(getTile().x(), getTile().y());
    }

    /** @return the tiles left to walk after {@link #getTile()} */
    public List<TilePoint> getRoute() {
        return motion.route();
    }

    /** @return true while the mob is between tiles or has more of a route to walk */
    public boolean isWalking() {
        return motion.isMoving() || motion.hasRoute();
    }

    /**
     * Sets off on the shortest route to the goal, or toward it as far as the way allows. The route replaces any
     * walk under way.
     */
    public void walkTo(WalkGoal goal) {
        if (getCurrentMap() instanceof Region region) {
            motion.walk(PathFinder.find(stepRule(), region.getMapWidth(), region.getMapHeight(), getTile(), goal));
        }
    }

    /** Stops walking after the step under way. */
    public void stopWalking() {
        motion.stop();
    }

    /**
     * @return where this mob may step: the region's open ground by default
     */
    protected StepRule stepRule() {
        return getCurrentMap() instanceof Region region ? region.getCollisionMap() : NOWHERE;
    }

    public CombatStats getCombatStats() {
        return combatStats;
    }

    public Combat getCombat() {
        return combat;
    }

    public void setCombat(Combat combat) {
        this.combat = combat;
    }

    public boolean isDead() {
        return combatStats != null && combatStats.isDead();
    }

    public int getCurrentHealth() {
        return combatStats != null ? combatStats.getCurrentHealth() : 0;
    }

    public int getSkillLevel(SkillType skillType) {
        return 1;
    }

    public CombatBonuses getCombatBonuses() {
        return CombatBonuses.NONE;
    }

    public int getDefenceStyleBoost() {
        return combat != null ? combat.getDefenceStyleBoost() : 0;
    }
}
