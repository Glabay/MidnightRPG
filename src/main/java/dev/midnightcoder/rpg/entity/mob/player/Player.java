package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.entity.combat.CombatTimer;
import dev.midnightcoder.rpg.content.tutorial.TutorialProgress;
import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.content.skills.SkillingAction;
import dev.midnightcoder.rpg.content.skills.SkillingIndicator;
import dev.midnightcoder.rpg.entity.combat.CombatBonuses;
import dev.midnightcoder.rpg.entity.combat.CombatStats;
import dev.midnightcoder.rpg.entity.combat.PlayerCombat;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.PlayerAvatar;
import dev.midnightcoder.rpg.entity.mob.TileMotion;
import dev.midnightcoder.rpg.entity.skill.SkillSet;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.inventory.container.Backpack;
import dev.midnightcoder.rpg.inventory.container.Bank;
import dev.midnightcoder.rpg.inventory.container.Equipment;
import dev.midnightcoder.rpg.item.EquipmentSlot;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.item.WearRequirement;
import dev.midnightcoder.rpg.save.SavedProfile;
import dev.midnightcoder.rpg.ui.interfaces.Inventory;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.shared.world.StepRule;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-01
 */
public class Player extends Mob {
    private static final Logger log = LoggerFactory.getLogger(Player.class);
    private static final int STARTING_HITPOINTS_LEVEL = 10;

    private final PlayerAvatar playerAvatar;
    private final PlayerProfile profile;
    private final SkillSet skillSet;
    private final Backpack backpack;
    private final Bank bank = new Bank();
    private final CombatTimer combatTimer = new CombatTimer();
    private Runnable respawnHandler;
    private static final int PLAYER_SPRITE_SHEET = 5;
    private final TutorialProgress tutorialProgress = new TutorialProgress();
    private final Equipment equipment;
    private final Vec2i spawnPosition;
    private final GameServices gameServices;

    private Inventory currentInventoryView;
    /** How far, in tiles, the player can stray from a banker or shopkeeper before their window closes. */
    private static final int WINDOW_STAY_DISTANCE = 3;
    private static final AtomicInteger NEXT_INDEX = new AtomicInteger(1);

    /** Tells this player apart from every other in the world. */
    private final int index = NEXT_INDEX.getAndIncrement();

    private final PlayerInterfaces interfaces = new PlayerInterfaces();
    private final ContainerSync containerSync = new ContainerSync();
    private final StatsSync statsSync = new StatsSync();
    private SkillingAction skillingAction;
    private StepRule extraStepRule = (fromX, fromY, toX, toY) -> true;
    private Interaction interaction;
    private boolean animating;

    /**
     * Something the player walks over to do, such as talking to an NPC or cutting a tree.
     *
     * @param goal where to stand, asked again every step since the target may move
     * @param action what to do on arriving, or once the player can get no closer
     */
    private record Interaction(Supplier<WalkGoal> goal, Runnable action) {
    }

    public Player(String username, GameMap currentMap, GameServices gameServices) {
        this.spawnPosition = new Vec2i(37 << 5, 50 << 5);
        this.gameServices = gameServices;

        motion = new TileMotion(TileMotion.fromPixels(spawnPosition.getX(), spawnPosition.getY()));
        playerAvatar = new PlayerAvatar(spawnPosition, currentMap);
        profile = new PlayerProfile(username);
        skillSet = new SkillSet(this);
        backpack = new Backpack();
        equipment = new Equipment();

        // load up default details
        loadDefaults();
        combatStats = new CombatStats(getMaxHealth());
        combat = new PlayerCombat(this, gameServices.cacheReader(), gameServices.projectileManager());

        // load Saved details
        loadPlayerSettings();

        loadAnimatedFrames();
        var frames = getAvatar().getAnimatedFrames(Direction.SOUTH);
        if (frames != null && frames.length > 0) {
            getAvatar().animatedSprite.setFrames(frames);
            getAvatar().setAvatarTexture(getAvatar().animatedSprite.getCurrentFrame());
        }
    }

    @Override
    public void update(double delta) {
        if (isDead()) {
            onDeath();
            return;
        }
        super.update(delta);
        playerAvatar.updateHitbox();
        updateMovement(delta);
        closeWindowIfLeft();

        // Camera follow
        var targetX = getX() + (getAvatar().getWidth() / 2f);
        var targetY = getY() + (getAvatar().getHeight() / 2f);

        getAvatar().getCurrentMap()
            .getCamera()
            .follow(targetX, targetY);

        // Skilling
        if (skillingAction != null) {
            skillingAction.process();
        }
        updateCombatTimer();
    }

    private void updateCombatTimer() {
        if (combat != null && combat.getTarget() != null) {
            combatTimer.engage();
        }
        combatTimer.tick();
    }

    /**
     * Every hit taken, including misses, keeps the player in combat.
     */
    @Override
    public void applyHit(int damage) {
        combatTimer.engage();
        super.applyHit(damage);
    }

    public CombatTimer getCombatTimer() {
        return combatTimer;
    }

    private void updateMovement(double delta) {
        if (motion.isReadyToStep()) {
            planNextStep();
        }
        motion.update(stepRule()).ifPresent(playerAvatar::face);
        playerAvatar.setPosition(motion.pixelX(), motion.pixelY());
        animateWalking(delta);
    }

    private void animateWalking(double delta) {
        var sprite = getAvatar().animatedSprite;
        if (motion.isMoving()) {
            sprite.update(delta);
        }
        else if (animating) {
            sprite.reset();
        }
        animating = motion.isMoving();
        getAvatar().setAvatarTexture(sprite.getCurrentFrame());
    }

    /**
     * Between steps, heads for whatever the player is doing: an interaction they clicked, or their combat target.
     */
    private void planNextStep() {
        if (interaction != null) {
            followInteraction();
        }
        else {
            chaseCombatTarget();
        }
    }

    private void followInteraction() {
        var goal = interaction.goal().get();
        if (!goal.isReachedAt(getTile().x(), getTile().y())) {
            walkTo(goal);
            if (motion.hasRoute()) {
                return;
            }
        }
        // Arrived, or can get no closer: the action itself says when the player is too far away.
        var action = interaction.action();
        interaction = null;
        action.run();
    }

    private void chaseCombatTarget() {
        var target = getCombat().getTarget();
        if (target == null || target.isDead()) {
            return;
        }
        if (getCombat().isWithinAttackRange(target)) {
            motion.stop();
            return;
        }
        walkTo(WalkGoal.withinRange(target.getTile(), 1, getCombat().getAttackRange()));
    }

    /**
     * Walks to a tile the player clicked, or as near as the way allows. Walking off yourself cancels whatever you
     * were doing.
     */
    public void walkHere(TilePoint tile) {
        cancelActions();
        walkTo(WalkGoal.tile(tile));
    }

    /**
     * Walks to where the goal says to stand, then runs the action, replacing whatever the player was doing.
     */
    public void interact(Supplier<WalkGoal> goal, Runnable action) {
        cancelActions();
        interaction = new Interaction(goal, action);
    }

    private void cancelActions() {
        interaction = null;
        stopSkilling();
        getCombat().reset();
    }

    @Override
    protected StepRule stepRule() {
        return super.stepRule().and(extraStepRule);
    }

    @Override
    public GameMap getCurrentMap() {
        return playerAvatar != null ? playerAvatar.getCurrentMap() : null;
    }

    @Override
    public void render(Renderer renderer) {
        playerAvatar.render(renderer);
        super.render(renderer);
        renderSkillingIndicator(renderer);
    }

    private void renderSkillingIndicator(Renderer renderer) {
        var screen = getScreenPosition();
        if (skillingAction == null || screen == null || renderer.getGraphics2D() == null) {
            return;
        }
        var itemId = skillingAction.getIconItemId();
        var icon = itemId < 0 ? null : Item.of(itemId).getIcon();
        SkillingIndicator.render(renderer.getGraphics2D(), screen.getX() + getWidth() / 2, screen.getY(),
            icon == null ? null : icon.image(), skillingAction.getCycleProgress());
    }

    private void loadDefaults() {
        playerAvatar.setTexture(TextureFactory.createFromImageFile("/texture/entity/player/wizard/wizard.png"));
        playerAvatar.getHitbox().setOffset(3, 5);
        playerAvatar.setHitboxDimension(26, 27);
        skillSet.getSkill(SkillType.HITPOINTS).setLevel(STARTING_HITPOINTS_LEVEL);
    }

    private void loadAnimatedFrames() {
        CacheImages.getInstance().walkingFrames(PLAYER_SPRITE_SHEET).forEach(getAvatar()::setAnimatedFrames);
    }

    private void loadPlayerSettings() {
        // Volume will be adjusted by GameScreen after HUDs are loaded
    }

    /**
     * Restores all player state from a saved profile loaded from the database.
     * Called after the Player constructor when loading an existing game.
     *
     * @param savedProfile the saved data to restore
     */
    public void loadPlayerSettings(SavedProfile savedProfile) {
        // Restore volume
        profile.setMasterVolume(savedProfile.masterVolume());
        // Volume will be adjusted by GameScreen after HUDs are loaded

        // Saved experience replaces the defaults; adding it would count the starting Hitpoints twice.
        for (var entry : savedProfile.skillXp().entrySet()) {
            if (entry.getValue() > 0) {
                skillSet.getSkill(entry.getKey()).setExperience(entry.getValue());
            }
        }

        // Restore backpack items
        for (var entry : savedProfile.backpackItems().entrySet()) {
            int slotIndex = entry.getKey();
            SavedProfile.SavedItem savedItem = entry.getValue();
            backpack.setSlot(slotIndex, Item.of(savedItem.itemId(), savedItem.quantity()));
        }

        // Restore equipment items
        for (var entry : savedProfile.equipmentItems().entrySet()) {
            var slot = entry.getKey();
            SavedProfile.SavedItem savedItem = entry.getValue();
            Item item = Item.of(savedItem.itemId(), savedItem.quantity());
            equipment.equipItem(slot, item);
        }

        // Restore position
        motion.teleport(TileMotion.fromPixels(savedProfile.positionX(), savedProfile.positionY()));
        playerAvatar.setPosition(motion.pixelX(), motion.pixelY());

        // Restore current health
        combatStats.setCurrentHealth(savedProfile.currentHealth());
    }

    public int getMaxHealth() {
        return skillSet.getSkill(SkillType.HITPOINTS).getLevel();
    }

    public int getCurrentHealth() {
        return combatStats.getCurrentHealth();
    }

    public boolean isDead() {
        return combatStats.isDead();
    }

    /**
     * @return whether the whole item fit in the backpack; nothing is added when it does not
     */
    public boolean addItem(Item item) {
        return backpack.add(item);
    }

    /// Setters here

    public void setCurrentInventoryView(Inventory inventory) {
        this.currentInventoryView = inventory;
    }

    /// Getters Below here

    public Inventory getCurrentInventoryView() {
        return currentInventoryView;
    }

    public PlayerAvatar getAvatar() {
        return playerAvatar;
    }

    @Override
    public PlayerCombat getCombat() {
        return (PlayerCombat) combat;
    }

    public PlayerProfile getProfile() {
        return profile;
    }

    public SkillSet getSkillSet() {
        return skillSet;
    }

    public TutorialProgress getTutorialProgress() {
        return tutorialProgress;
    }

    /**
     * @param rule extra rule for which tiles the player may walk onto, such as the tutorial's locked areas
     */
    public void setExtraStepRule(StepRule rule) {
        this.extraStepRule = Objects.requireNonNull(rule);
    }

    public Bank getBank() {
        return bank;
    }

    public Backpack getBackpack() {
        return backpack;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public int getX() {
        return playerAvatar.getX();
    }

    public int getY() {
        return playerAvatar.getY();
    }

    public Vec2i getPosition() {
        return new Vec2i(playerAvatar.getX(), playerAvatar.getY());
    }

    /** Tells the player's screen what changed in their backpack, equipment, bank, skills and health. */
    public void syncClient() {
        containerSync.sync(this);
        statsSync.sync(this);
    }

    public int getIndex() {
        return index;
    }

    @Override
    public EntityRef ref() {
        return new EntityRef.PlayerRef(index);
    }

    public PlayerInterfaces getInterfaces() {
        return interfaces;
    }

    private void closeWindowIfLeft() {
        var owner = interfaces.getWindow().flatMap(PlayerInterfaces.Window::owner);
        if (owner.isPresent() && owner.get().getTile().chebyshevDistance(getTile()) > WINDOW_STAY_DISTANCE) {
            interfaces.closeWindow();
        }
    }

    @Override
    public void onDeath() {
        super.onDeath();
        respawn();
    }

    /**
     * Puts the player on another map, at a tile, with the camera on them.
     */
    public void moveTo(GameMap map, Vec2i tile) {
        playerAvatar.moveToMap(map);
        interaction = null;
        motion.teleport(new TilePoint(tile.getX(), tile.getY()));
        playerAvatar.setPosition(motion.pixelX(), motion.pixelY());
        playerAvatar.updateHitbox();
        map.getCamera().follow(getX() + playerAvatar.getWidth() / 2f, getY() + playerAvatar.getHeight() / 2f);
    }

    /**
     * @param respawnHandler moves the player to where they respawn and saves the game once they are there; without
     * one they respawn where the game began
     */
    public void setRespawnHandler(Runnable respawnHandler) {
        this.respawnHandler = respawnHandler;
    }

    public void respawn() {
        if (respawnHandler != null) {
            respawnHandler.run();
        }
        else if (playerAvatar != null && spawnPosition != null) {
            motion.teleport(TileMotion.fromPixels(spawnPosition.getX(), spawnPosition.getY()));
            playerAvatar.setPosition(motion.pixelX(), motion.pixelY());
        }
        if (combatStats != null) {
            combatStats.heal(getMaxHealth(), getMaxHealth());
        }
        dying = false;
        deathTicks = 0;
        stopSkilling();
        sendMessage("Oh dear, you are dead!");
        clearHits();
        if (combat != null) {
            combat.reset();
        }
        if (respawnHandler == null) {
            gameServices.saveManager().saveGame(this);
        }
    }

    @Override
    public int getWidth() {
        return playerAvatar.getWidth();
    }

    @Override
    public int getHeight() {
        return playerAvatar.getHeight();
    }


    /**
     * Replaces whatever the player was doing with a new skill action, if the action can start.
     */
    public void startSkilling(SkillingAction action) {
        stopSkilling();
        getCombat().reset();
        if (action.begin()) {
            skillingAction = action;
        }
    }

    public void stopSkilling() {
        skillingAction = null;
    }

    /**
     * Targets a mob; the player walks into range and attacks on their own attack timer.
     */
    public void attack(Mob target) {
        stopSkilling();
        getCombat().setTarget(target);
    }

    /**
     * Steps one tile west, or east when west is blocked, so the player isn't left standing in a fire they just lit.
     */
    public void stepAside() {
        var rule = stepRule();
        for (var dx : new int[] {-1, 1}) {
            var next = getTile().step(dx, 0);
            if (rule.canStep(getTile().x(), getTile().y(), next.x(), next.y())) {
                motion.walk(List.of(next));
                return;
            }
        }
    }

    public void equipFromBackpack(int slot) {
        var item = backpack.getItemFromSlot(slot);
        if (item == null) {
            return;
        }
        if (item.getEquipmentSlot().isEmpty()) {
            sendMessage("You can't equip that.");
            return;
        }
        var missing = WearRequirement.missing(item.getDefinition(), this::getSkillLevel);
        if (missing.isPresent()) {
            sendMessage(missing.get());
            return;
        }
        backpack.removeFromSlot(slot);
        // The slot just freed always has room for whatever was swapped out.
        equipment.equip(item).ifPresent(previous -> {
            if (!backpack.add(previous)) {
                throw new IllegalStateException("No backpack room for swapped-out " + previous.getDefinition().getName());
            }
        });
    }

    public void unequip(EquipmentSlot slot) {
        var item = equipment.getEquippedItem(slot);
        if (item == null) {
            return;
        }
        if (!backpack.hasRoomFor(item)) {
            sendMessage("You don't have enough backpack space to remove that.");
            return;
        }
        equipment.unequip(slot).ifPresent(backpack::add);
    }

    /**
     * Eats or drinks one of the item in a backpack slot, healing by its cached heal amount.
     */
    public void consume(int slot, String verb) {
        var item = backpack.getItemFromSlot(slot);
        if (item == null) {
            return;
        }
        var healAmount = item.getDefinition().getHealAmount();
        if (healAmount <= 0) {
            sendMessage("Nothing interesting happens.");
            return;
        }
        if (item.decrease(1) <= 0) {
            backpack.removeFromSlot(slot);
        }
        combatStats.heal(healAmount, getMaxHealth());
        sendMessage("You %s the %s.".formatted(verb.toLowerCase(), item.getDefinition().getName().toLowerCase()));
    }

    /**
     * Everything the player has on them, for checks such as "has a pickaxe" that accept either worn or carried tools.
     */
    public List<Item> getCarriedItems() {
        var carried = new ArrayList<Item>();
        for (var item : backpack.getItems()) {
            if (item != null) {
                carried.add(item);
            }
        }
        carried.addAll(equipment.getEquippedItems().values());
        return carried;
    }

    @Override
    public int getSkillLevel(SkillType skillType) {
        return skillSet.getSkill(skillType).getLevel();
    }

    @Override
    public CombatBonuses getCombatBonuses() {
        return equipment.getBonuses();
    }

    public SkillingAction getSkillingAction() {
        return skillingAction;
    }

    public GameServices getGameServices() {
        return gameServices;
    }

    public void sendMessage(String message) {
        interfaces.send(new ClientEvent.MessageShown(message));
    }
}
