package dev.midnightcoder.rpg.entity.mob.npc;

import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.content.tutorial.TutorialEvent;
import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.drop.NPCDropTable;
import dev.midnightcoder.rpg.entity.combat.CombatStats;
import dev.midnightcoder.rpg.entity.combat.NpcCombat;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.NpcAvatar;
import dev.midnightcoder.rpg.entity.mob.TileMotion;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.shared.world.TilePoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
    private final NpcAvatar avatar;
    private final GameMap currentMap;
    private final Vec2i spawnPosition;
    private final NPCDefinition definition;
    private final List<Behavior> behaviors = new ArrayList<>();
    private final Map<Direction, BufferedImage[]> animatedFrames;
    private static final AtomicInteger NEXT_INDEX = new AtomicInteger(1);

    private final int id;
    /** Tells this NPC apart from every other in the world, including others of the same kind. */
    private final int index = NEXT_INDEX.getAndIncrement();
    private final GameContext context;
    private final DropManager dropManager;
    private boolean despawned = false;
    private int respawnTimer;
    private NPCDropTable dropTable;
    private boolean animating;

    public NPC(int id, Vec2i position, GameMap currentMap, NpcManager npcManager, GameContext context, DropManager dropManager) {
        this.id = id;
        this.spawnPosition = position;
        this.motion = new TileMotion(TileMotion.fromPixels(position.getX(), position.getY()));
        this.avatar = new NpcAvatar(spawnPosition, currentMap);
        this.currentMap = currentMap;
        this.definition = npcManager.getDefinition(id);
        this.context = context;
        this.dropManager = dropManager;
        this.animatedFrames = CacheImages.getInstance().walkingFrames(definition.getSpriteSheetId());
        if (animatedFrames.isEmpty()) {
            log.error("Invalid sprite sheet ID: {} for NPC {}", definition.getSpriteSheetId(), id);
        }
        var frames = getAnimatedFrames(Direction.SOUTH);
        if (frames != null && frames.length > 0) {
            getAvatar().animatedSprite.setFrames(frames);
            getAvatar().setAvatarTexture(getAvatar().animatedSprite.getCurrentFrame());
        }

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

    /**
     * @return this NPC's walking frames when facing that way, or {@code null} if its sprite sheet has none
     */
    public BufferedImage[] getAnimatedFrames(Direction direction) {
        return animatedFrames.get(direction);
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

        if (dying || isDead()) {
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
        getAvatar().updateHitbox();

        behaviors.forEach(behavior ->
            behavior.update(this, delta));
        updateMotion(delta);
    }

    private void updateMotion(double delta) {
        motion.update(stepRule()).ifPresent(this::face);
        avatar.setPosition(motion.pixelX(), motion.pixelY());
        var sprite = avatar.animatedSprite;
        if (motion.isMoving()) {
            sprite.update(delta);
        }
        else if (animating) {
            sprite.reset();
        }
        animating = motion.isMoving();
        avatar.setAvatarTexture(sprite.getCurrentFrame());
    }

    private void face(Direction direction) {
        avatar.setDirection(direction);
        avatar.animatedSprite.setFrames(getAnimatedFrames(direction));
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
     * Takes one step straight at a tile: diagonally if it can, otherwise along whichever axis is open. NPCs don't
     * plan a way around things in their path, so one can be kept at bay behind a rock.
     */
    public void stepToward(TilePoint target) {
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
    public void render(Renderer renderer) {
        if (despawned) return;

        avatar.render(renderer);
        super.render(renderer);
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

    public List<GroundItem> dropItems() {
        Player killer = (lastAttacker instanceof Player p) ? p : null;
        return dropManager.dropItems(this, killer);
    }

    public void despawn() {
        this.despawned = true;
        this.respawnTimer = GameTick.toUpdates(definition.getRespawnTicks());
    }

    /**
     * Brings the NPC back at full health where it first spawned. NPCs with no respawn time stay despawned.
     */
    protected void respawn() {
        motion.teleport(TileMotion.fromPixels(spawnPosition.getX(), spawnPosition.getY()));
        avatar.setPosition(motion.pixelX(), motion.pixelY());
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

    public NpcAvatar getAvatar() {
        return avatar;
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
    public int getX() {
        return avatar.getX();
    }

    @Override
    public int getY() {
        return avatar.getY();
    }

    @Override
    public int getWidth() {
        return avatar.getWidth();
    }

    @Override
    public int getHeight() {
        return avatar.getHeight();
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
