package dev.midnightcoder.rpg.entity.mob;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.combat.Combat;
import dev.midnightcoder.rpg.entity.combat.CombatBonuses;
import dev.midnightcoder.rpg.entity.combat.CombatStats;
import dev.midnightcoder.rpg.entity.combat.HealthBar;
import dev.midnightcoder.rpg.entity.combat.Hitsplat;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.Region;
import dev.midnightcoder.shared.world.PathFinder;
import dev.midnightcoder.shared.world.StepRule;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-01
 */
public abstract class Mob extends Entity {
    private static final int HEALTH_BAR_UPDATES = GameTick.toUpdates(10);

    /** Allows no step at all, for a mob that isn't in a region. */
    private static final StepRule NOWHERE = (fromX, fromY, toX, toY) -> false;

    protected TileMotion motion;
    protected CombatStats combatStats;
    protected Combat combat;
    protected Mob lastAttacker;
    protected int deathDelay = 4;
    protected int deathTicks = 0;
    protected boolean dying = false;
    protected final List<Hitsplat> hitsplats = new CopyOnWriteArrayList<>();
    /** Updates left to show the health bar; every hit, even a miss, shows it again. */
    private int healthBarUpdates;

    @Override
    public void update(double delta) {
        super.update(delta);
        if (combat != null)
            combat.tick();
        updateHitsplats(delta);
    }

    @Override
    public void render(Renderer renderer) {
        super.render(renderer);
        renderHealthBar(renderer);
        renderHitsplats(renderer);
    }

    private void renderHealthBar(Renderer renderer) {
        var screen = getScreenPosition();
        if (healthBarUpdates <= 0 || screen == null || renderer.getGraphics2D() == null) {
            return;
        }
        var width = getWidth() > 0 ? getWidth() : 32;
        HealthBar.render(renderer.getGraphics2D(), screen.getX() + width / 2, screen.getY() - 2, getCurrentHealth(), getMaxHealth());
    }

    protected int getMaxHealth() {
        return getSkillLevel(SkillType.HITPOINTS);
    }

    /**
     * @return where the mob's top-left corner is drawn on screen, or {@code null} when it isn't on a map with a camera
     */
    protected Vec2i getScreenPosition() {
        var map = getCurrentMap();
        if (map == null || map.getCamera() == null) {
            return null;
        }
        return new Vec2i((int) (getX() - map.getCamera().getX()), (int) (getY() - map.getCamera().getY()));
    }

    public void applyHit(int damage) {
        if (combatStats != null)
            combatStats.damage(damage);
        addHitsplat(new Hitsplat(damage));
        healthBarUpdates = HEALTH_BAR_UPDATES;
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

    public void addHitsplat(Hitsplat hitsplat) {
        if (hitsplat != null)
            hitsplats.add(hitsplat);
    }

    public void clearHitsplats() {
        hitsplats.clear();
    }

    public void updateHitsplats(double delta) {
        for (Hitsplat hitsplat : hitsplats) {
            hitsplat.update(delta);
        }
        hitsplats.removeIf(Hitsplat::isExpired);
        if (healthBarUpdates > 0) {
            healthBarUpdates--;
        }
    }

    public GameMap getCurrentMap() {
        return null;
    }

    public void renderHitsplats(Renderer renderer) {
        if (hitsplats.isEmpty() || renderer == null) {
            return;
        }
        var screen = getScreenPosition();
        if (screen == null || renderer.getGraphics2D() == null) {
            return;
        }
        int screenX = screen.getX();
        int screenY = screen.getY();
        int entityWidth = getWidth() > 0 ? getWidth() : 32;
        int entityHeight = getHeight() > 0 ? getHeight() : 32;

        int centerX = screenX + (entityWidth / 2);
        int centerY = screenY + (entityHeight / 2);

        int count = hitsplats.size();
        for (int i = 0; i < count; i++) {
            Hitsplat hitsplat = hitsplats.get(i);
            if (hitsplat == null || hitsplat.isExpired()) {
                continue;
            }
            int offsetX = 0;
            int offsetY = 0;
            if (count > 1) {
                offsetX = (i - (count - 1) / 2) * 14;
                offsetY = (i % 2 == 0 ? -2 : 2);
            }
            hitsplat.render(renderer, centerX + offsetX, centerY + offsetY);
        }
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
