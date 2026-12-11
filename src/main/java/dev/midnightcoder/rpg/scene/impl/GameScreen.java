package dev.midnightcoder.rpg.scene.impl;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.content.shop.ShopManager;
import dev.midnightcoder.rpg.content.shop.ShopTrading;
import dev.midnightcoder.rpg.entity.combat.CombatTimer;
import dev.midnightcoder.rpg.MidnightRPG;
import dev.midnightcoder.rpg.content.tutorial.TutorialEvent;
import dev.midnightcoder.rpg.content.tutorial.Tutorial;
import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.scene.Scene;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.cache.model.SkillResourceDefinition;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.audio.MusicTrack;
import dev.midnightcoder.rpg.content.bank.Banking;
import dev.midnightcoder.rpg.content.skills.DepletedResource;
import dev.midnightcoder.rpg.content.skills.firemaking.FireManager;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.monster.Monster;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.item.ItemOptionHandler;
import dev.midnightcoder.rpg.save.SavedProfile;
import dev.midnightcoder.rpg.scene.GameStartMode;
import dev.midnightcoder.rpg.ui.TutorialOverlay;
import dev.midnightcoder.rpg.ui.UIManager;
import dev.midnightcoder.rpg.ui.interfaces.*;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.util.ItemId;
import dev.midnightcoder.rpg.util.MenuActionable;
import dev.midnightcoder.rpg.util.RegionId;
import dev.midnightcoder.rpg.world.Region;
import dev.midnightcoder.rpg.world.World;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;

import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightEngine
 * @social Discord: Glabay
 * @since 2026-04-30
 */
public class GameScreen extends Scene {
    private final GameStartMode startMode;
    private final KeyboardInputManager input;
    private final AWTMouseInputHandler mouse;
    private final UIManager uiManager;
    private final MusicTrack music;
    private final GameServices gameServices;
    private final List<DepletedResource> depletedResources = new ArrayList<>();
    private final FireManager fireManager = new FireManager(this);
    private final GroundItemManager groundItemManager;

    private World world;
    private GameMap currentMap;
    private Player player;
    private World.Destination pendingRegionChange;
    private boolean saveAfterTravel;
    private ShopManager shopManager;

    // UI Related Objects
    private TopHUD topHUD;
    private BottomHUD bottomHUD;
    private InventoryHUD inventoryHUD;
    private SkillsHUD skillsHUD;
    private ContextMenu contextMenu;
    private AudioHUD audioHUD;
    private EquipmentHUD equipmentHUD;
    private CombatHUD combatHUD;
    private SpellbookHUD spellbookHUD;
    private MakeMenuHUD makeMenuHUD;
    private ChatHUD chatHUD;
    private DialogueInterface dialogueInterface;
    private BankHUD bankHUD;
    private Tutorial tutorial;
    private TutorialOverlay tutorialOverlay;
    private SettingsHUD settingsHUD;
    private TutorialHUD tutorialHUD;
    private AmountPrompt amountPrompt;
    private Banking banking;
    private ShopHUD shopHUD;
    private ShopTrading shopTrading;

    private boolean mousePressed;

    public GameScreen(UIManager uiManager, KeyboardInputManager input, AWTMouseInputHandler mouse, GameStartMode startMode, GameServices gameServices) {
        this.uiManager = uiManager;
        this.input = input;
        this.mouse = mouse;
        this.startMode = startMode;
        this.music = new MusicTrack();
        this.gameServices = gameServices;
        this.groundItemManager = gameServices.groundItemManager();
    }

    @Override
    public void onLoad() {
        gameServices.saveManager().init();
        initializeAudioSystem();

        var isNewGame = startMode == GameStartMode.NEW_GAME;
        world = new World(this, gameServices);
        shopManager = new ShopManager(gameServices.cacheReader().getShops(), this::itemDefinition);
        // First, we need to create or load the player
        if (isNewGame) startNewGame();
        else loadExistingGame();
        groundItemManager.switchRegion(currentRegionId());
        tutorial = new Tutorial(gameServices.cacheReader(), gameServices.dialogueManager(),
            sailor -> travelTo(RegionId.HIGHMOOR, true));
        tutorialOverlay = new TutorialOverlay(this);
        player.setExtraStepRule((fromX, fromY, toX, toY) -> tutorial.allowsStep(player, fromX, fromY, toX, toY));
        player.setRespawnHandler(this::respawnPlayer);

        // next we load the Heads-up Displays
        loadHeadsUpDisplays();
        player.getInterfaces().setClient(this::show);

        // finally, one more check if this is a new game for a starter pack
        if (isNewGame) {
            giveStarterPack();
        }
        tutorial.announceStep(player);
    }

    private void giveStarterPack() {
        player.addItem(Item.of(ItemId.COINS, 25));
        player.addItem(Item.of(ItemId.HEALTH_POTION));
        player.addItem(Item.of(ItemId.STONE_HATCHET));
        player.addItem(Item.of(ItemId.STONE_PICKAXE));
        player.addItem(Item.of(ItemId.BRONZE_SWORD));
        player.addItem(Item.of(ItemId.WOODEN_STAFF));
        player.addItem(Item.of(ItemId.FISHING_ROD));
        player.addItem(Item.of(ItemId.TINDERBOX));
        player.addItem(Item.of(ItemId.HAMMER));
        player.addItem(Item.of(ItemId.KNIFE));
        player.addItem(Item.of(ItemId.NEEDLE));
        player.addItem(Item.of(ItemId.SHORTBOW));
        player.addItem(Item.of(ItemId.BRONZE_ARROW, 50));
        player.addItem(Item.of(ItemId.AIR_RUNE, 100));
        player.addItem(Item.of(ItemId.WATER_RUNE, 50));
        player.addItem(Item.of(ItemId.EARTH_RUNE, 50));
        player.addItem(Item.of(ItemId.FIRE_RUNE, 50));
    }

    private ItemDefinition itemDefinition(int itemId) {
        return gameServices.cacheReader().getItemDefinition(itemId)
            .orElseThrow(() -> new IllegalStateException("Item %d isn't in the cache".formatted(itemId)));
    }

    @Override
    public void update(double delta) {
        updateDepletedResources();
        fireManager.update();

        // Object map
        if (!currentMap.getGameObjects().isEmpty())
            currentMap.getGameObjects().stream()
                .map(GameObject.class::cast)
                .forEach(obj -> obj.update(delta));


        // Entities - Player
        player.update(delta);

        // Entities - NPCs
        if (!currentMap.getEntities().isEmpty())
            currentMap.getEntities().stream()
                .map(NPC.class::cast)
                .forEach(entity -> entity.update(delta));

        // Projectiles
        gameServices.projectileManager().update();

        // Ground items
        groundItemManager.update(delta);

        tutorial.update();
        shopManager.update();

        // UI
        uiManager.update();

        handleEntityClicks();

        checkRegionCrossing();
        applyPendingRegionChange();
    }

    /**
     * Crosses into the next region once the player stops on the map's edge, so a route that only runs along the
     * edge doesn't carry them over by accident.
     */
    private void checkRegionCrossing() {
        if (!(currentMap instanceof Region region) || pendingRegionChange != null || player.isWalking()) {
            return;
        }
        var tile = player.getTile();
        world.crossingFrom(region, tile.x(), tile.y()).ifPresent(destination -> pendingRegionChange = destination);
    }

    /**
     * Moves the player to another region at the end of this update. Changing regions part-way through an update
     * would swap the map out from under whatever was still being updated.
     */
    public void travelTo(World.Destination destination) {
        pendingRegionChange = destination;
    }

    /** Sends the player to the arrival point of a region, as by boat. */
    public void travelTo(int regionId) {
        travelTo(regionId, false);
    }

    /**
     * @param save whether to save the game once the player has arrived
     */
    public void travelTo(int regionId, boolean save) {
        travelTo(world.arrivalPoint(regionId));
        saveAfterTravel = save;
    }

    private void applyPendingRegionChange() {
        if (pendingRegionChange == null) {
            return;
        }
        var destination = pendingRegionChange;
        pendingRegionChange = null;
        var region = world.region(destination.regionId());
        if (region != currentMap) {
            leaveRegion();
            currentMap = region;
            groundItemManager.switchRegion(region.getId());
            player.sendMessage("You enter %s.".formatted(region.getDefinition().getName()));
        }
        player.moveTo(region, region.nearestWalkable(destination.tile()));
        if (saveAfterTravel) {
            saveAfterTravel = false;
            gameServices.saveManager().saveGame(player);
        }
    }

    /**
     * Ends everything tied to the region being left: fights, skilling, open screens, fires and gathered-out
     * resources, which grow back straight away.
     */
    private void leaveRegion() {
        player.stopSkilling();
        player.getCombat().reset();
        player.setSelectedEntity(null);
        player.getInterfaces().closeAll();
        for (var npc : currentMap.getEntities()) {
            if (npc instanceof Monster monster) {
                monster.setTarget(null);
            }
            if (npc instanceof NPC character && character.getCombat() != null) {
                character.getCombat().reset();
            }
        }
        for (var resource : List.copyOf(depletedResources)) {
            removeObject(resource.getReplacement());
            spawnObject(resource.getOriginal());
        }
        depletedResources.clear();
        fireManager.clear();
        gameServices.projectileManager().clear();
    }

    /** Players who have left the tutorial respawn in the main city; others back on the island. */
    private void respawnPlayer() {
        var home = player.getTutorialProgress().isComplete() ? RegionId.HIGHMOOR : RegionId.TUTORIAL_ISLAND;
        travelTo(home, true);
    }

    private int currentRegionId() {
        return currentMap instanceof Region region ? region.getId() : RegionId.TUTORIAL_ISLAND;
    }

    private void updateDepletedResources() {
        var respawned = depletedResources.stream()
            .filter(DepletedResource::tick)
            .toList();
        for (var resource : respawned) {
            removeObject(resource.getReplacement());
            spawnObject(resource.getOriginal());
            depletedResources.remove(resource);
        }
    }

    /**
     * Swaps a gathered-out resource for its depleted form (or removes it) until its respawn time passes.
     */
    public void depleteResource(GameObject resource, SkillResourceDefinition definition) {
        removeObject(resource);
        GameObject replacement = null;
        if (definition.getDepletedObjectId() >= 0) {
            replacement = new GameObject(definition.getDepletedObjectId(), currentMap, resource.getPosition(), this);
            spawnObject(replacement);
        }
        depletedResources.add(new DepletedResource(resource, replacement, GameTick.toUpdates(definition.getRespawnTicks())));
    }

    public void spawnObject(GameObject object) {
        currentRegion().addObject(object);
    }

    /**
     * @param object the object to take out of the world; {@code null} is ignored
     */
    public void removeObject(GameObject object) {
        currentRegion().removeObject(object);
    }

    public boolean isObjectAt(Vec2i tile) {
        return currentRegion().getGameObjects().stream().anyMatch(object -> object.getPosition().equals(tile));
    }

    private Region currentRegion() {
        return (Region) currentMap;
    }

    private void handleEntityClicks() {
        var mouseB = mouse.getButton();
        if (mouseB == MouseEvent.NOBUTTON) {
            mousePressed = false;
            return;
        }

        if (mousePressed) return; // Wait for release

        // Check if clicking on UI
        for (UIPanel panel : uiManager.getPanels()) {
            if (panel.isVisible()) {
                int mx = mouse.getX();
                int my = mouse.getY();
                int px = panel.position.getX();
                int py = panel.position.getY();
                int pw = panel.getSize().getX();
                int ph = panel.getSize().getY();
                if (mx >= px && mx <= px + pw && my >= py && my <= py + ph) {
                    return; // Clicking on UI, don't check entities
                }
            }
        }

        // Convert mouse screen coordinates to world coordinates
        int worldX = (int) (mouse.getX() + currentMap.getCamera().getX());
        int worldY = (int) (mouse.getY() + currentMap.getCamera().getY());

        // Check NPCs
        for (var e : currentMap.getEntities()) {
            NPC npc = (NPC) e;
            if (!npc.isDespawned() && !npc.isDead() && npc.contains(worldX, worldY)) {
                onEntityClicked(npc, mouseB);
                mousePressed = true;
                return;
            }
        }

        // Check Ground Items
        for (var item : groundItemManager.getGroundItems()) {
            if (item.contains(worldX, worldY)) {
                onEntityClicked(item, mouseB);
                mousePressed = true;
                return;
            }
        }

        // Check GameObjects
        for (var obj : currentMap.getGameObjects()) {
            GameObject gameObject = (GameObject) obj;
            if (gameObject.contains(worldX, worldY)) {
                onEntityClicked(gameObject, mouseB);
                mousePressed = true;
                return;
            }
        }

        // Check Player
        if (player.contains(worldX, worldY)) {
            onEntityClicked(player, mouseB);
            mousePressed = true;
            return;
        }

        if (mouseB == MouseEvent.BUTTON1) {
            walkToClickedTile(worldX, worldY);
            mousePressed = true;
        }
    }

    private void walkToClickedTile(int worldX, int worldY) {
        var tile = new TilePoint(worldX / Tile.TILE_SIZE, worldY / Tile.TILE_SIZE);
        if (!currentRegion().getCollisionMap().inBounds(tile.x(), tile.y())) {
            return;
        }
        var from = player.getTile();
        tutorial.blocksEntry(player, from.x(), from.y(), tile.x(), tile.y());
        player.walkHere(tile);
    }

    /**
     * Options that do something to a thing in the world walk the player over to it first. Examining works from
     * anywhere, and attacking closes the distance as the fight needs: right up for melee, only into range for
     * bows and spells.
     */
    private MenuActionable walkingFirst(Entity entity, MenuActionable action) {
        var goal = walkGoal(entity);
        if (goal == null) {
            return action;
        }
        return option -> {
            if (option.equalsIgnoreCase("examine") || option.equalsIgnoreCase("attack")) {
                action.handleMenuOption(option);
                return;
            }
            player.interact(goal, () -> action.handleMenuOption(option));
        };
    }

    /**
     * @return where to stand to use the entity, or {@code null} when using it needs no walking
     */
    private Supplier<WalkGoal> walkGoal(Entity entity) {
        return switch (entity) {
            case NPC npc -> () -> WalkGoal.beside(npc.getTile(), 1);
            case GameObject object -> () -> WalkGoal.beside(
                new TilePoint(object.getPosition().getX(), object.getPosition().getY()), object.getDefinition().getSize());
            case GroundItem item -> () -> WalkGoal.tile(
                new TilePoint(item.getTilePosition().getX(), item.getTilePosition().getY()));
            default -> null;
        };
    }

    private void onEntityClicked(Entity entity, int button) {
        if (button == MouseEvent.BUTTON3) { // Right click
            var menuOpts = new ArrayList<String>();
            if (entity instanceof NPC npc) {
                menuOpts.addAll(Arrays.stream(npc.getDefinition().getActions()).toList());
            }
            else if (entity instanceof GroundItem groundItem) {
                menuOpts.addAll(Arrays.stream(groundItem.getItem().getDefinition().getGroundActions()).toList());
            }
            else if (entity instanceof GameObject gameObject) {
                menuOpts.addAll(Arrays.stream(gameObject.getDefinition().getActions()).toList());
            }
            else if (entity instanceof Player player) {
                // TODO: interactions like Trade, Attack, etc.
            }

            menuOpts.removeIf(s -> s == null || s.isBlank());

            MenuActionable action = walkingFirst(entity, entity instanceof GroundItem groundItem
                ? option -> groundItem.handleMenuOption(option, this)
                : entity);
            contextMenu.setPosition(new Vec2i(mouse.getX(), mouse.getY()))
                .newMenu()
                .forEntity(entity)
                .withSelectedEntity(action)
                .withOptions(menuOpts.toArray(new String[0]))
                .init();
            contextMenu.display();
        }
        else if (button == MouseEvent.BUTTON1) {
            player.setSelectedEntity(entity);
            if (entity instanceof GroundItem groundItem) {
                MenuActionable pickUp = walkingFirst(groundItem, option -> groundItem.handleMenuOption(option, this));
                groundItem.getDefaultOption().ifPresent(pickUp::handleMenuOption);
            }
        }
    }

    @Override
    public void render(Renderer renderer) {
        // Landscape map
        if (Objects.nonNull(currentMap))
            currentMap.renderTileMap(renderer);

        // Object map
        if (!currentMap.getGameObjects().isEmpty()) {
            currentMap.getGameObjects()
                .stream().map(GameObject.class::cast)
                .forEach(obj -> obj.render(renderer));
        }

        // Ground items
        groundItemManager.render(renderer);

        // Entities - Player
        if (Objects.nonNull(player))
            player.render(renderer);

        // Entities - NetworkPlayer

        // Entities - NPCs
        if (!currentMap.getEntities().isEmpty())
            currentMap.getEntities()
                .stream().map(NPC.class::cast)
                .filter(npc -> !npc.isDespawned())
                .forEach(entity -> entity.render(renderer));

        // Projectiles
        gameServices.projectileManager().render(renderer);

        // Tutorial arrow and locked areas
        tutorialOverlay.render(renderer);

        // Particles

        // Heads-up display
        uiManager.render(renderer);
    }

    @Override
    public void onUnload() {
        IO.println("Unloading game screen...");

        if (player != null) {
            gameServices.saveManager().saveGame(player);
        }

        music.stop();
        music.release();

        uiManager.clearPanels();

        if (player != null) {
            player.stopSkilling();

            player.getInterfaces().closeAll();

            if (player.getCombat() != null)
                player.getCombat().reset();
            player.clearHitsplats();
            player.setSelectedEntity(null);
        }

        depletedResources.clear();
        fireManager.clear();
        gameServices.projectileManager().clear();

        groundItemManager.getGroundItems().clear();

        player = null;
        currentMap = null;

        topHUD = null;
        bottomHUD = null;
        inventoryHUD = null;
        skillsHUD = null;
        contextMenu = null;
        audioHUD = null;
        equipmentHUD = null;
        combatHUD = null;
        spellbookHUD = null;
        chatHUD = null;
        dialogueInterface = null;
        bankHUD = null;
        shopHUD = null;
        shopTrading = null;
        shopManager = null;
        world = null;
        pendingRegionChange = null;
        tutorial = null;
        tutorialOverlay = null;
        settingsHUD = null;
        tutorialHUD = null;
        amountPrompt = null;
        banking = null;
    }

    private void initializeAudioSystem() {
        music.loadAudioFiles();
        music.setTrack("magnus-opus");
        music.play();
        music.loop();
    }

    public void setMusicTrack(String trackName) {
        music.stop();
        music.setTrack(trackName);
        music.play();
        music.loop();
    }

    public String getMusicVolume() {
        var vol = music.getVolume();
        return "%d%%".formatted((int) (vol * 100));
    }

    private void loadHeadsUpDisplays() {
        // - TopBar  | Health: [===99/99===]          | CENTER HUD |              |
        topHUD = new TopHUD(player);
        tutorialHUD = new TutorialHUD(tutorial, player);

        // - Anything central | Equipment, bank/storage, settings
        var itemOptionHandler = new ItemOptionHandler(this);
        contextMenu = new ContextMenu(player);
        equipmentHUD = new EquipmentHUD(player, this, mouse, itemOptionHandler);
        var dialogues = gameServices.dialogueManager();
        dialogueInterface = new DialogueInterface(() -> dialogues.advance(player), index -> dialogues.choose(player, index));
        banking = new Banking();
        bankHUD = new BankHUD(player, this, mouse, banking);
        shopTrading = new ShopTrading();
        shopHUD = new ShopHUD(player, this, mouse, shopTrading);
        amountPrompt = new AmountPrompt(input,
            amount -> player.getInterfaces().submitAmount(amount), () -> player.getInterfaces().cancelAmount());
        chatHUD = new ChatHUD(player);

        // - User Interactions | Inventory, combat, spellbook, settings, music, quest skill, equipment
        // - BottomBar | Chat/Dialogue window             | [I][C][S][S][M][Q][S][E]] |
        bottomHUD = new BottomHUD(player, mouse);
        inventoryHUD = new InventoryHUD(player, this, mouse, itemOptionHandler);
        skillsHUD = new SkillsHUD(player);
        combatHUD = new CombatHUD(player, mouse);
        spellbookHUD = new SpellbookHUD(player, mouse, gameServices.cacheReader());
        makeMenuHUD = new MakeMenuHUD(player, mouse, this, gameServices.cacheReader(),
            index -> player.getInterfaces().chooseMake(index));
        audioHUD = new AudioHUD(player);
        settingsHUD = new SettingsHUD(player, mouse, this::saveGame, this::logout);

        addHeadsUpDisplay();
    }

    private void addHeadsUpDisplay() {
        uiManager.addPanel(topHUD);
        uiManager.addPanel(tutorialHUD);
        uiManager.addPanel(bottomHUD);
        uiManager.addPanel(inventoryHUD);
        uiManager.addPanel(skillsHUD);
        // The bank sits under the context menu so its right-click options draw on top of it.
        uiManager.addPanel(bankHUD);
        uiManager.addPanel(shopHUD);
        uiManager.addPanel(amountPrompt);
        uiManager.addPanel(contextMenu);
        uiManager.addPanel(audioHUD);
        uiManager.addPanel(settingsHUD);
        uiManager.addPanel(equipmentHUD);
        uiManager.addPanel(combatHUD);
        uiManager.addPanel(spellbookHUD);
        uiManager.addPanel(makeMenuHUD);
        uiManager.addPanel(chatHUD);
        uiManager.addPanel(dialogueInterface);
    }

    private void startNewGame() {
        // Generate the World
        var island = world.region(RegionId.TUTORIAL_ISLAND);
        currentMap = island;
        player = new Player("Glabay", currentMap, gameServices);
        var arrival = world.arrivalPoint(RegionId.TUTORIAL_ISLAND).tile();
        player.moveTo(island, island.nearestWalkable(arrival));
    }

    private void loadExistingGame() {
        IO.println("Loading existing game");

        if (!gameServices.saveManager().hasSave()) {
            IO.println("No save found, starting new game");
            startNewGame();
            return;
        }

        SavedProfile savedProfile = gameServices.saveManager().loadPlayer();
        if (savedProfile == null) {
            IO.println("Failed to load save, starting new game");
            startNewGame();
            return;
        }

        // Generate the World
        currentMap = world.region(gameServices.saveManager().loadRegionId());
        player = new Player(savedProfile.username(), currentMap, gameServices);

        // Restore all saved state
        player.loadPlayerSettings(savedProfile);
        // An object may stand where the player was saved, such as a fire they lit.
        var region = currentRegion();
        player.moveTo(region, region.nearestWalkable(player.getTilePosition()));
        gameServices.saveManager().loadBank(player.getBank());
        gameServices.saveManager().loadTutorial(player.getTutorialProgress());
    }

    public InventoryHUD getInventoryHUD() {
        return inventoryHUD;
    }

    public SkillsHUD getSkillsHUD() {
        return skillsHUD;
    }

    public FireManager getFireManager() {
        return fireManager;
    }

    public CombatHUD getCombatHUD() {
        return combatHUD;
    }

    public SpellbookHUD getSpellbookHUD() {
        return spellbookHUD;
    }

    public EquipmentHUD getEquipmentHUD() {
        return equipmentHUD;
    }

    /**
     * Opens the bank beside the backpack.
     *
     * @param banker who opened it; the bank closes when the player walks away from them. May be {@code null}.
     */
    public void openBank(NPC banker) {
        player.stopSkilling();
        player.getInterfaces().openBank(banker);
        tutorial.onEvent(player, new TutorialEvent.BankOpened());
    }

    public void saveGame() {
        gameServices.saveManager().saveGame(player);
        player.sendMessage("Your game has been saved.");
    }

    /**
     * Logs out to the login screen, unless the player has been in combat in the last few seconds.
     */
    public void logout() {
        var combatTimer = player.getCombatTimer();
        if (combatTimer.isInCombat()) {
            player.sendMessage("You can't log out until %d seconds after combat. (%ds left)"
                .formatted(CombatTimer.COOLDOWN_SECONDS, combatTimer.secondsRemaining()));
            return;
        }
        MidnightRPG.getInstance().logout();
    }

    public SettingsHUD getSettingsHUD() {
        return settingsHUD;
    }

    /**
     * Opens the shop the NPC runs, beside the backpack.
     */
    public void openShop(NPC shopkeeper) {
        var shop = shopManager.forNpc(shopkeeper.getId());
        if (shop.isEmpty()) {
            player.sendMessage("They have nothing to trade.");
            return;
        }
        player.stopSkilling();
        player.getInterfaces().openShop(shop.get(), shopkeeper);
    }

    /**
     * Shows on screen what the rules told the player; on a server these events would arrive as packets.
     */
    private void show(ClientEvent event) {
        switch (event) {
            case ClientEvent.InfoShown info -> dialogueInterface.showInfo(info);
            case ClientEvent.DialogueShown frame -> dialogueInterface.show(frame);
            case ClientEvent.DialogueClosed _ -> dialogueInterface.hide();
            case ClientEvent.BankOpened _ -> {
                closeWindows();
                bankHUD.open();
                showBackpack();
            }
            case ClientEvent.ShopOpened(var shop) -> {
                closeWindows();
                shopHUD.open(shop);
                showBackpack();
            }
            case ClientEvent.WindowClosed _ -> closeWindows();
            case ClientEvent.AmountRequested _ -> amountPrompt.open();
            case ClientEvent.MakeMenuShown(var verb, var recipes) -> makeMenuHUD.open(verb, recipes);
        }
    }

    private void closeWindows() {
        bankHUD.close();
        shopHUD.close();
        amountPrompt.close();
    }

    private void showBackpack() {
        if (!inventoryHUD.isVisible()) {
            inventoryHUD.display();
        }
    }

    public ShopTrading getShopTrading() {
        return shopTrading;
    }

    public Tutorial getTutorial() {
        return tutorial;
    }

    public Banking getBanking() {
        return banking;
    }

    public ContextMenu getContextMenu() {
        return contextMenu;
    }

    public BottomHUD getBottomHUD() {
        return bottomHUD;
    }

    public TopHUD getTopHUD() {
        return topHUD;
    }

    public AudioHUD getMusicHUD() {
        return audioHUD;
    }

    public void toggleMusicMute() {
        music.mute();
    }

    public void adjustVolume(float v) {
        music.adjustVolume(v);
        if (player != null)
            player.getProfile().setMasterVolume(v);
    }

    public Player getPlayer() {
        return player;
    }

    public GameMap getCurrentMap() {
        return currentMap;
    }

    public GameServices getGameServices() {
        return gameServices;
    }
}
