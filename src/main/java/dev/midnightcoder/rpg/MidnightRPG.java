package dev.midnightcoder.rpg;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.engine.core.Game;
import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.net.ConnectionStatus;
import dev.midnightcoder.rpg.net.ServerConnection;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.rpg.scene.GameStartMode;
import dev.midnightcoder.rpg.scene.SceneManager;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.scene.impl.LoginScreen;
import dev.midnightcoder.rpg.ui.UIManager;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.Optional;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-04-30
 */
public class MidnightRPG implements Game {
    private static MidnightRPG instance;


    private SceneManager sceneManager;
    private KeyboardInputManager input;
    private AWTMouseInputHandler mouse;
    private UIManager uiManager;
    private GameScreen gameScreen;
    private volatile boolean logoutRequested;
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);
    private ServerConnection connection;
    private long connectionStartedNanos;

    protected List<Entity> entities = new ArrayList<>();
    protected List<Player> players = new ArrayList<>();
    protected List<NPC> NPCs = new ArrayList<>();

    private GameServices gameServices;

    @Override
    public void init(KeyboardInputManager input, AWTMouseInputHandler mouse) {
        instance = this;

        sceneManager = new SceneManager();
        uiManager = new UIManager();

        this.input = input;
        this.mouse = mouse;

        connectToServer();
        showLoginScreen();
    }

    private void showLoginScreen() {
        sceneManager.setScene(new LoginScreen(input, () -> connection.status(),
            this::startNewGame,
            this::loadGame,
            this::quitGame
        ));
    }

    @Override
    public void update(double delta) {
        connection.update();
        retryIfOffline();
        sceneManager.update(delta);
        if (logoutRequested) {
            logoutRequested = false;
            gameScreen = null;
            // Unloading the game screen saves the game.
            showLoginScreen();
        }
    }

    /**
     * Saves and returns to the login screen once the current update has finished. Swapping scenes in the middle of
     * an update would clear the UI panels while they are still being updated.
     */
    public void logout() {
        logoutRequested = true;
    }

    /**
     * Starts connecting with the settings in {@code config/client.properties}, or the file named by the
     * {@code midnight.client.config} system property.
     */
    private void connectToServer() {
        var configFile = Path.of(System.getProperty("midnight.client.config", "config/client.properties"));
        var build = Optional.ofNullable(MidnightRPG.class.getPackage().getImplementationVersion()).orElse("dev");
        connection = ServerConnection.open(configFile, new ClientPacket.Handshake(Protocol.VERSION, build));
        connectionStartedNanos = System.nanoTime();
    }

    private void retryIfOffline() {
        if (connection.status() instanceof ConnectionStatus.Offline(var _, var worthRetrying) && worthRetrying
            && System.nanoTime() - connectionStartedNanos > RETRY_DELAY.toNanos()) {
            connection.close();
            connectToServer();
        }
    }

    @Override
    public void render(Renderer renderer) {
        sceneManager.render(renderer);
    }

    /**
     * Runs on the game thread when the loop stops, such as when the window is closed. Unloading the current scene
     * saves a game in progress before the program exits.
     */
    @Override
    public void shutdown() {
        try {
            sceneManager.setScene(null);
            connection.close();
        }
        finally {
            System.exit(0);
        }
    }

    private void startNewGame() {
        gameScreen = createGameScreen(GameStartMode.NEW_GAME);
        sceneManager.setScene(gameScreen);
    }

    private void loadGame() {
        gameScreen = createGameScreen(GameStartMode.LOAD_GAME);
        sceneManager.setScene(gameScreen);
    }

    private GameScreen createGameScreen(GameStartMode mode) {
        gameServices = createGameServices();
        GameScreen screen = new GameScreen(uiManager, input, mouse, mode, gameServices);
        return screen;
    }

    private GameServices createGameServices() {
        CacheReader cacheReader = CacheReader.getInstance();
        GroundItemManager groundItemManager = new GroundItemManager();
        DropManager dropManager = new DropManager(groundItemManager, cacheReader.getNpcDrops());
        ItemManager itemManager = new ItemManager(cacheReader);
        NpcManager npcManager = new NpcManager(cacheReader);
        DialogueManager dialogueManager = new DialogueManager(cacheReader);
        SaveManager saveManager = new SaveManager();
        return new GameServices(
                cacheReader,
                itemManager,
                npcManager,
                dropManager,
                groundItemManager,
                dialogueManager,
                saveManager,
                new ProjectileManager()
        );
    }

    private void quitGame() {
        shutdown();
    }

    public static MidnightRPG getInstance() {
        return instance;
    }

    public GameScreen getGameScreen() {
        return gameScreen;
    }

    public GameServices getGameServices() {
        return gameServices;
    }

    public AWTMouseInputHandler getMouse() {
        return mouse;
    }

    public void addEntity(Entity entity) {
        if (entity instanceof NPC npc)
            NPCs.add(npc);
        else if (entity instanceof Player player)
            players.add(player);

        entities.add(entity);
    }

    public void removeEntity(Entity entity) {
        entities.remove(entity);
        if (entity instanceof NPC npc)
            NPCs.remove(npc);
        else if (entity instanceof Player player)
            players.remove(player);
    }
}
