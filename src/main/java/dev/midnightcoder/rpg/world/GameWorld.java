package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.ShopDefinition;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.content.shop.ShopManager;
import dev.midnightcoder.shared.shop.Shop;
import dev.midnightcoder.rpg.content.skills.ResourceRespawns;
import dev.midnightcoder.rpg.content.skills.firemaking.FireManager;
import dev.midnightcoder.rpg.content.tutorial.Tutorial;
import dev.midnightcoder.shared.tutorial.TutorialEvent;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.monster.Monster;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.StarterPack;
import dev.midnightcoder.shared.world.RegionId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.Consumer;

/**
 * The running game without a window: the regions and everything in them, the player, and the rules' shared state
 * such as shops, fires and resources growing back. The game screen draws it and forwards the player's input; the
 * server will run the same world for everyone connected.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class GameWorld implements GameContext {
    private static final Logger log = LoggerFactory.getLogger(GameWorld.class);

    private final GameServices gameServices;
    private final ResourceRespawns resourceRespawns = new ResourceRespawns(this);
    private final FireManager fireManager = new FireManager(this);
    private final World world;
    private final ShopManager shopManager;
    private final Tutorial tutorial;

    /** The region the player is in; only it is updated. */
    private GameMap currentMap;
    private Player player;
    private World.Destination pendingRegionChange;
    private boolean saveAfterTravel;
    private final SceneSync sceneSync = new SceneSync();
    private Consumer<RegionEvent> regionWatcher = _ -> { };

    public GameWorld(GameServices gameServices) {
        this.gameServices = gameServices;
        this.world = new World(this, gameServices);
        this.shopManager = new ShopManager(gameServices.cacheReader().getShops(), this::itemDefinition);
        this.tutorial = new Tutorial(gameServices.cacheReader(), gameServices.dialogueManager(),
            sailor -> travelTo(RegionId.HIGHMOOR, true));
    }

    /**
     * Creates the player, from their save or as a new character with a starter pack.
     *
     * @param newGame  whether to start fresh even when a save exists
     * @param username the account's name, which the player goes by
     */
    public Player start(boolean newGame, String username) {
        if (newGame || !loadExistingGame(username)) {
            startNewGame(username);
        }
        gameServices.groundItemManager().switchRegion(currentRegionId());
        player.setExtraStepRule((fromX, fromY, toX, toY) -> tutorial.allowsStep(player, fromX, fromY, toX, toY));
        player.setRespawnHandler(this::respawnPlayer);
        if (newGame) {
            giveStarterPack();
        }
        return player;
    }

    private void startNewGame(String username) {
        var island = world.region(RegionId.TUTORIAL_ISLAND);
        currentMap = island;
        player = new Player(username, currentMap, gameServices);
        var arrival = world.arrivalPoint(RegionId.TUTORIAL_ISLAND).tile();
        player.moveTo(island, island.nearestWalkable(arrival));
    }

    /**
     * @return false when there is no save to load, or it could not be read
     */
    private boolean loadExistingGame(String username) {
        var saves = gameServices.saveManager();
        if (!saves.hasSave()) {
            log.info("No save found, starting a new game");
            return false;
        }
        var savedProfile = saves.loadPlayer();
        if (savedProfile == null) {
            log.warn("The save could not be loaded, starting a new game");
            return false;
        }
        var region = world.region(saves.loadRegionId());
        currentMap = region;
        player = new Player(username, currentMap, gameServices);
        player.loadPlayerSettings(savedProfile);
        // An object may stand where the player was saved, such as a fire they lit.
        player.moveTo(region, region.nearestWalkable(player.getTilePosition()));
        saves.loadBank(player.getBank());
        saves.loadTutorial(player.getTutorialProgress());
        return true;
    }

    private void giveStarterPack() {
        StarterPack.ITEMS.forEach(entry -> player.addItem(Item.of(entry.itemId(), entry.amount())));
    }

    private ItemDefinition itemDefinition(int itemId) {
        return gameServices.cacheReader().getItemDefinition(itemId)
            .orElseThrow(() -> new IllegalStateException("Item %d isn't in the cache".formatted(itemId)));
    }

    /**
     * Moves the game on by one update: objects, the player, NPCs, projectiles and ground items, then any change of
     * region.
     */
    public void update(double delta) {
        resourceRespawns.update();
        fireManager.update();
        currentMap.getGameObjects().stream()
            .map(GameObject.class::cast)
            .forEach(object -> object.update(delta));
        player.update(delta);
        currentMap.getEntities().stream()
            .map(NPC.class::cast)
            .forEach(npc -> npc.update(delta));
        gameServices.projectileManager().update();
        gameServices.groundItemManager().update(delta);
        tutorial.update();
        shopManager.update();
        checkRegionCrossing();
        applyPendingRegionChange();
        player.syncClient();
        tutorial.syncClient(player);
        sceneSync.sync(player, getPlayersOn(player.getCurrentMap()), gameServices.groundItemManager().getGroundItems());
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
            gameServices.groundItemManager().switchRegion(region.getId());
            player.sendMessage("You enter %s.".formatted(region.getDefinition().getName()));
        }
        player.moveTo(region, region.nearestWalkable(destination.tile()));
        if (saveAfterTravel) {
            saveAfterTravel = false;
            save();
        }
    }

    /**
     * Ends everything tied to the region being left: fights, skilling, open screens, fires and gathered-out
     * resources, which grow back straight away.
     */
    private void leaveRegion() {
        player.stopSkilling();
        player.getCombat().reset();
        player.getInterfaces().closeAll();
        for (var npc : currentMap.getEntities()) {
            if (npc instanceof Monster monster) {
                monster.setTarget(null);
            }
            if (npc instanceof NPC character && character.getCombat() != null) {
                character.getCombat().reset();
            }
        }
        clearRegionState();
    }

    private void clearRegionState() {
        resourceRespawns.restoreAll();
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

    public void save() {
        gameServices.saveManager().saveGame(player);
    }

    /** Saves the player and stops everything that was going on, as when they log out. */
    public void shutdown() {
        save();
        player.stopSkilling();
        player.getInterfaces().closeAll();
        if (player.getCombat() != null) {
            player.getCombat().reset();
        }
        player.clearHits();
        clearRegionState();
        gameServices.groundItemManager().getGroundItems().clear();
    }

    /** @param regionWatcher gets what happens in the player's region: the screen, which draws it */
    public void setRegionWatcher(Consumer<RegionEvent> regionWatcher) {
        this.regionWatcher = regionWatcher;
    }

    @Override
    public void announce(Region region, RegionEvent event) {
        if (region == currentMap) {
            regionWatcher.accept(event);
        }
    }

    /** Opens the bank, or asks the server to when it runs the NPC. */
    @Override
    public void openBank(Player player, NPC banker) {
        if (askServer(player, banker, "Bank")) {
            return;
        }
        showBank(player, banker);
    }

    /** Shows the bank beside the backpack. */
    public void showBank(Player player, NPC banker) {
        player.stopSkilling();
        player.getInterfaces().openBank(banker);
        tutorial.onEvent(player, new TutorialEvent.BankOpened());
    }

    /**
     * Shows a shop the server opened, beside the backpack, empty until the server sends its stock.
     *
     * @param shopkeeper who runs it, if the game shows them
     */
    public void showShop(Player player, String name, boolean generalStore, NPC shopkeeper) {
        var definition = new ShopDefinition(-1);
        definition.setName(name);
        definition.setGeneralStore(generalStore);
        var shop = new Shop(definition, itemId -> gameServices.cacheReader().getItemDefinition(itemId).orElse(null));
        player.stopSkilling();
        player.getInterfaces().openShop(shop, shopkeeper);
    }

    @Override
    public boolean talkThroughServer(Player player, NPC npc) {
        return askServer(player, npc, "Talk-to");
    }

    /** @return true when the server runs the NPC and the player's windows, and has been asked to open one */
    private static boolean askServer(Player player, NPC npc, String option) {
        var server = player.serverWindows();
        if (server.isEmpty() || !npc.isRunByServer()) {
            return false;
        }
        server.get().npcOption(npc.getServerIndex(), option);
        return true;
    }

    /**
     * Opens the shop the NPC runs, beside the backpack, or asks the server to when it runs the NPC.
     */
    @Override
    public void openShop(Player player, NPC shopkeeper) {
        if (askServer(player, shopkeeper, "Trade")) {
            return;
        }
        var shop = shopManager.forNpc(shopkeeper.getId());
        if (shop.isEmpty()) {
            player.sendMessage("They have nothing to trade.");
            return;
        }
        player.stopSkilling();
        player.getInterfaces().openShop(shop.get(), shopkeeper);
    }

    public Player getPlayer() {
        return player;
    }

    public GameMap getCurrentMap() {
        return currentMap;
    }

    @Override
    public List<Player> getPlayersOn(GameMap map) {
        return player != null && player.getCurrentMap() == map ? List.of(player) : List.of();
    }

    @Override
    public GameServices getGameServices() {
        return gameServices;
    }

    @Override
    public Tutorial getTutorial() {
        return tutorial;
    }

    @Override
    public FireManager getFireManager() {
        return fireManager;
    }

    @Override
    public ResourceRespawns getResourceRespawns() {
        return resourceRespawns;
    }
}
