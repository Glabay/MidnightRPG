package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.entity.combat.CombatTimer;
import dev.midnightcoder.rpg.content.tutorial.TutorialProgress;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.content.skills.SkillingAction;
import dev.midnightcoder.shared.combat.CombatBonuses;
import dev.midnightcoder.shared.combat.CombatStats;
import dev.midnightcoder.rpg.entity.combat.PlayerCombat;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.TileMotion;
import dev.midnightcoder.rpg.entity.skill.SkillSet;
import dev.midnightcoder.rpg.content.skills.ServerSkilling;
import dev.midnightcoder.rpg.entity.combat.ServerFights;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.item.ServerItems;
import dev.midnightcoder.shared.skill.Skill;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.inventory.container.Bank;
import dev.midnightcoder.shared.inventory.container.Equipment;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.WearRequirement;
import dev.midnightcoder.rpg.save.SavedProfile;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.shared.world.StepRule;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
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

    private GameMap currentMap;
    private final PlayerProfile profile;
    private final SkillSet skillSet;
    private final Backpack backpack;
    private final Bank bank = new Bank();
    private final CombatTimer combatTimer = new CombatTimer();
    private Runnable respawnHandler;
    private final TutorialProgress tutorialProgress = new TutorialProgress();
    private final Equipment equipment;
    private final Vec2i spawnPosition;
    private final GameServices gameServices;

    /** How far, in tiles, the player can stray from a banker or shopkeeper before their window closes. */
    private static final int WINDOW_STAY_DISTANCE = 3;
    private static final AtomicInteger NEXT_INDEX = new AtomicInteger(1);

    /** Tells this player apart from every other in the world. */
    private final int index = NEXT_INDEX.getAndIncrement();

    private final PlayerInterfaces interfaces = new PlayerInterfaces();
    private final ContainerSync containerSync = new ContainerSync();
    private final StatsSync statsSync = new StatsSync();
    /** Where item requests go once the server owns the player's items; until then the game acts on them itself. */
    private ServerItems serverItems;
    private ServerFights serverFights;
    private ServerSkilling serverSkilling;
    private ServerWindows serverWindows;
    private ServerPacket.Skilling serverSkillingShown = ServerPacket.Skilling.NONE;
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
        this.currentMap = currentMap;
        profile = new PlayerProfile(username);
        skillSet = new SkillSet(this);
        backpack = new Backpack();
        equipment = new Equipment();

        // load up default details
        loadDefaults();
        combatStats = new CombatStats(getMaxHealth());
        combat = new PlayerCombat(this, gameServices.cacheReader(), gameServices.projectileManager());

    }

    @Override
    public void update(double delta) {
        if (isDead()) {
            onDeath();
            return;
        }
        super.update(delta);
        updateMovement();
        closeWindowIfLeft();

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

    private void updateMovement() {
        if (motion.isReadyToStep()) {
            planNextStep();
        }
        motion.update(stepRule());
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
        return currentMap;
    }

    private void loadDefaults() {
        skillSet.getSkill(SkillType.HITPOINTS).setLevel(Skill.STARTING_HITPOINTS_LEVEL);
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

    /// Getters Below here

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

    /** @return where item requests go, when the server owns the player's items */
    public Optional<ServerItems> serverItems() {
        return Optional.ofNullable(serverItems);
    }

    public void setServerItems(ServerItems serverItems) {
        this.serverItems = serverItems;
    }

    /** @return where the player's fighting goes, once the server runs fights */
    public Optional<ServerFights> serverFights() {
        return Optional.ofNullable(serverFights);
    }

    public void setServerFights(ServerFights serverFights) {
        this.serverFights = serverFights;
    }

    /** @return where the player's skilling goes, once the server runs skilling */
    public Optional<ServerSkilling> serverSkilling() {
        return Optional.ofNullable(serverSkilling);
    }

    public void setServerSkilling(ServerSkilling serverSkilling) {
        this.serverSkilling = serverSkilling;
    }

    /** @return where the player's bank and shop requests go, once the server runs them */
    public Optional<ServerWindows> serverWindows() {
        return Optional.ofNullable(serverWindows);
    }

    public void setServerWindows(ServerWindows serverWindows) {
        this.serverWindows = serverWindows;
    }

    /** @return what the server says the player is training, shown when the game runs no skilling of its own */
    public ServerPacket.Skilling getServerSkillingShown() {
        return serverSkillingShown;
    }

    public void showServerSkilling(ServerPacket.Skilling shown) {
        this.serverSkillingShown = shown;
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
     * Puts the player on another map, at a tile.
     */
    public void moveTo(GameMap map, Vec2i tile) {
        currentMap = map;
        interaction = null;
        motion.teleport(new TilePoint(tile.getX(), tile.getY()));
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
        else if (spawnPosition != null) {
            motion.teleport(TileMotion.fromPixels(spawnPosition.getX(), spawnPosition.getY()));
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
        if (serverFights != null && target instanceof NPC npc && npc.isRunByServer()) {
            serverFights.attack(npc.getServerIndex());
        }
    }

    /** Shows the health the server says the player has. */
    public void showHealth(int health) {
        combatStats.setCurrentHealth(health);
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
        if (serverItems != null) {
            serverItems.equip(slot, item.getId());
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
        if (serverItems != null) {
            serverItems.unequip(slot);
            return;
        }
        equipment.unequip(slot).ifPresent(backpack::add);
    }

    /**
     * Eats or drinks one of the item in a backpack slot, healing by its cached heal amount; when the server owns
     * the player's items, it does this itself.
     */
    public void consume(int slot, String verb) {
        var item = backpack.getItemFromSlot(slot);
        if (item == null) {
            return;
        }
        if (serverItems != null) {
            serverItems.consume(slot, item.getId());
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
