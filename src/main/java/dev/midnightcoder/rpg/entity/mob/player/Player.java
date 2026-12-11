package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.rpg.entity.combat.CombatTimer;
import dev.midnightcoder.rpg.content.tutorial.TutorialProgress;
import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.graphics.TextureFactory;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.content.skills.SkillingAction;
import dev.midnightcoder.rpg.content.skills.SkillingIndicator;
import dev.midnightcoder.rpg.dialogue.DialogueSession;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.combat.CombatBonuses;
import dev.midnightcoder.rpg.entity.combat.CombatStats;
import dev.midnightcoder.rpg.entity.combat.PlayerCombat;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.PlayerAvatar;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-01
 */
public class Player extends Mob {
    private static final Logger log = LoggerFactory.getLogger(Player.class);
    private static final int STARTING_HITPOINTS_LEVEL = 10;
    private static final int MAX_MESSAGES = 6;

    private final Deque<String> messages = new ArrayDeque<>();
    private final PlayerAvatar playerAvatar;
    private final PlayerMovement playerMovement;
    private final KeyboardInputManager input;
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

    private Entity selectedEntity;
    private Inventory currentInventoryView;
    private DialogueSession dialogueSession;
    private SkillingAction skillingAction;

    public Player(String username, GameMap currentMap, KeyboardInputManager input, GameServices gameServices) {
        this.input = input;
        this.spawnPosition = new Vec2i(37 << 5, 50 << 5);
        this.gameServices = gameServices;

        playerMovement = new PlayerMovement(currentMap.getTileMap());
        playerAvatar = new PlayerAvatar(spawnPosition, currentMap, this.input, playerMovement);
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
        if (input.isKeyHeld(KeyEvent.VK_SHIFT))
            speed = 4; // running
        else
            speed = 3;

        var dx = (int) (getAvatar().getMoveX() * speed * delta);
        var dy = (int) (getAvatar().getMoveY() * speed * delta);
        if (dx != 0 || dy != 0) {
            // Walking away yourself cancels whatever you were doing.
            stopSkilling();
            getCombat().reset();
        }
        else {
            var step = stepTowardCombatTarget();
            dx = step.getX();
            dy = step.getY();
        }

        var wasMoving = moving;
        moving = lastX != getAvatar().getX() || lastY != getAvatar().getY();

        if (moving)
            getAvatar().animatedSprite.update(delta);
        else if (wasMoving)
            getAvatar().animatedSprite.reset();

        getAvatar().setAvatarTexture(getAvatar().animatedSprite.getCurrentFrame());

        lastX = getAvatar().getX();
        lastY = getAvatar().getY();

        playerMovement.move(getAvatar(), dx, dy);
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
        // set the NPC AnimatedSprites
        var cacheReader = gameServices.cacheReader();
        var cacheMan = cacheReader.getCacheManager();
        var spriteSheets = cacheMan.getSpriteSheets();
        int SPRITESHEET_ID = 5;
        var spriteSheet = spriteSheets.get(SPRITESHEET_ID);
        var cachedSpriteIndex = spriteSheet.getSpriteId();
        var cachedSprite = cacheReader.getTexture(cachedSpriteIndex);

        for (int row = 0; row < spriteSheet.getRows(); row++) {
            var animatedFrames = getAvatarImages(spriteSheet, cachedSprite, row);
            switch (row) {
                case 0 -> getAvatar().setAnimatedFrames(Direction.SOUTH, animatedFrames);
                case 1 -> getAvatar().setAnimatedFrames(Direction.NORTH, animatedFrames);
                case 2 -> getAvatar().setAnimatedFrames(Direction.WEST, animatedFrames);
                default -> getAvatar().setAnimatedFrames(Direction.EAST, animatedFrames);
            }
        }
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
        playerAvatar.setX(savedProfile.positionX());
        playerAvatar.setY(savedProfile.positionY());
        lastX = savedProfile.positionX();
        lastY = savedProfile.positionY();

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

    public void setSelectedEntity(Entity entity) {
        this.selectedEntity = entity;
    }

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

    public Entity getSelectedEntity() {
        return selectedEntity;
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
     * @param entryCheck extra rule for which tiles the player may walk onto, such as the tutorial's locked areas
     */
    public void setEntryCheck(PlayerMovement.EntryCheck entryCheck) {
        playerMovement.setEntryCheck(entryCheck);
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

    public DialogueSession getDialogueSession() {
        return dialogueSession;
    }

    public void setDialogueSession(DialogueSession session) {
        this.dialogueSession = session;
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
        playerAvatar.setX(tile.getX() << 5);
        playerAvatar.setY(tile.getY() << 5);
        lastX = playerAvatar.getX();
        lastY = playerAvatar.getY();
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
            playerAvatar.setX(spawnPosition.getX());
            playerAvatar.setY(spawnPosition.getY());
            lastX = spawnPosition.getX();
            lastY = spawnPosition.getY();
        }
        if (combatStats != null) {
            combatStats.heal(getMaxHealth(), getMaxHealth());
        }
        dying = false;
        deathTicks = 0;
        stopSkilling();
        sendMessage("Oh dear, you are dead!");
        setSelectedEntity(null);
        clearHitsplats();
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
     * A small step toward an out-of-range combat target, or no movement.
     */
    private Vec2i stepTowardCombatTarget() {
        var target = getCombat().getTarget();
        if (target == null || target.isDead() || getCombat().isWithinAttackRange(target)) {
            return new Vec2i(0, 0);
        }
        var diffX = (target.getX() + target.getWidth() / 2) - (getX() + getWidth() / 2);
        var diffY = (target.getY() + target.getHeight() / 2) - (getY() + getHeight() / 2);
        return new Vec2i(
            Integer.signum(diffX) * Math.min(speed, Math.abs(diffX)),
            Integer.signum(diffY) * Math.min(speed, Math.abs(diffY))
        );
    }

    /**
     * Steps one tile west, or east when west is blocked, so the player isn't left standing in a fire they just lit.
     */
    public void stepAside() {
        var startX = playerAvatar.getX();
        playerMovement.move(playerAvatar, -Tile.TILE_SIZE, 0);
        if (playerAvatar.getX() == startX) {
            playerMovement.move(playerAvatar, Tile.TILE_SIZE, 0);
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

    public Vec2i getTilePosition() {
        return new Vec2i((getX() + getWidth() / 2) / Tile.TILE_SIZE, (getY() + getHeight() / 2) / Tile.TILE_SIZE);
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
        messages.addLast(message);
        while (messages.size() > MAX_MESSAGES) {
            messages.removeFirst();
        }
    }

    public List<String> getRecentMessages() {
        return List.copyOf(messages);
    }
}
