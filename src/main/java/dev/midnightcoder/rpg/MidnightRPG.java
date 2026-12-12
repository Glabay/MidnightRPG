package dev.midnightcoder.rpg;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.engine.core.Game;
import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.rpg.assets.GameData;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.Entity;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.net.ClientCache;
import dev.midnightcoder.rpg.net.ConnectionStatus;
import dev.midnightcoder.rpg.net.Reconnect;
import dev.midnightcoder.rpg.net.ServerConnection;
import dev.midnightcoder.rpg.save.SaveFiles;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.rpg.scene.GameStartMode;
import dev.midnightcoder.rpg.scene.SceneManager;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.scene.impl.LoadingScreen;
import dev.midnightcoder.rpg.scene.impl.LoginScreen;
import dev.midnightcoder.rpg.scene.login.LoginActions;
import dev.midnightcoder.rpg.ui.UIManager;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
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
    private static final Logger log = LoggerFactory.getLogger(MidnightRPG.class);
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
    private ClientCache clientCache;
    private LoginScreen loginScreen;
    /** Why the player is being sent back to the login screen, when it wasn't their choice. */
    private String sentBackBecause;
    private final Reconnect reconnect = new Reconnect();
    private static final String RECONNECTING = "Connection lost. Reconnecting...";
    private static final String COULDNT_RECONNECT = "Couldn't reconnect in time. Please log in again.";

    /** Where the game is on its way to the login screen. */
    private enum Stage {
        /** Connecting, and checking or updating the data, on the loading screen. */
        CONNECTING,
        /** The data is ready; the loading screen says so for one frame before the game loads it. */
        LOADING_DATA,
        /** On the login screen, or playing. */
        MENU
    }

    private Stage stage;
    private boolean dataLoaded;
    private boolean reloadData;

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

        clientCache = new ClientCache(DatabaseManager.CACHE_FILE);
        connectToServer();
        showLoadingScreen();
    }

    private void showLoadingScreen() {
        stage = Stage.CONNECTING;
        sceneManager.setScene(new LoadingScreen(() -> connection.status(), () -> stage == Stage.LOADING_DATA));
    }

    private void showLoginScreen() {
        loginScreen = new LoginScreen(input, () -> connection.status(), new LoginActions() {
            @Override
            public void login(String username, String password) {
                connection.login(username, password);
            }

            @Override
            public void register(String username, String password) {
                connection.register(username, password);
            }

            @Override
            public void quit() {
                quitGame();
            }
        });
        sceneManager.setScene(loginScreen);
    }

    @Override
    public void update(double delta) {
        connection.update();
        switch (stage) {
            case CONNECTING -> awaitData();
            case LOADING_DATA -> loadData();
            case MENU -> {
                watchForUpdates();
                resumeIfDue();
                collectLogin();
            }
        }
        if (gameScreen == null && stage != Stage.LOADING_DATA) {
            retryIfOffline();
        }
        if (gameScreen != null && !(connection.status() instanceof ConnectionStatus.LoggedIn)) {
            // The game is played online: without the server there's no one to keep the player's progress. A logout
            // the server agreed to leaves the connection open, and needs no explaining.
            if (!(connection.status() instanceof ConnectionStatus.Connected)) {
                sentBackBecause = connection.status().message();
            }
            if (connection.dropped()) {
                connection.resumeToken().ifPresent(token -> {
                    reconnect.dropped(token, System.nanoTime());
                    sentBackBecause = RECONNECTING;
                });
            }
            logoutRequested = true;
        }
        sceneManager.update(delta);
        if (logoutRequested) {
            logoutRequested = false;
            gameScreen = null;
            // Unloading the game screen saves the game here; the server has had its save already, or has gone.
            showLoginScreen();
            if (sentBackBecause != null) {
                loginScreen.tell(sentBackBecause);
                sentBackBecause = null;
            }
        }
    }

    /**
     * After the connection dropped in play, takes the character back as soon as a new connection is ready, or gives
     * up once the server would have let it go.
     */
    private void resumeIfDue() {
        var now = System.nanoTime();
        if (reconnect.expired(now)) {
            loginScreen.tell(COULDNT_RECONNECT);
            return;
        }
        reconnect.due(connection.status() instanceof ConnectionStatus.Connected, now).ifPresent(connection::resume);
    }

    /** Enters the game once the server accepts the login, or tells the player why it didn't. */
    private void collectLogin() {
        connection.takeLoginResult().ifPresent(result -> {
            var resumed = reconnect.sent();
            reconnect.finish();
            if (result instanceof ServerPacket.LoginRefused(var reason)) {
                loginScreen.refused(reason);
            } else if (result instanceof ServerPacket.LoginAccepted accepted) {
                enterGame(accepted, resumed);
            }
        });
    }

    /**
     * Puts the account's save where the game reads it, or clears it for a new character, and starts playing. Taking a
     * character back after a drop keeps the save the game just wrote, which is newer than the server's, and sends it.
     */
    private void enterGame(ServerPacket.LoginAccepted accepted, boolean resumed) {
        if (resumed && Files.exists(SaveManager.SAVE_FILE)) {
            gameScreen = createGameScreen(GameStartMode.LOAD_GAME, accepted.username());
            sceneManager.setScene(gameScreen);
            uploadSave();
            return;
        }
        var mode = accepted.save().length == 0 ? GameStartMode.NEW_GAME : GameStartMode.LOAD_GAME;
        try {
            if (mode == GameStartMode.NEW_GAME) {
                Files.deleteIfExists(SaveManager.SAVE_FILE);
            } else {
                SaveFiles.unpack(accepted.save(), SaveManager.SAVE_FILE);
            }
        } catch (IOException e) {
            log.error("Couldn't write the save the server sent", e);
            connection.logout();
            loginScreen.tell("Your saved game couldn't be loaded. Please try again.");
            return;
        }
        gameScreen = createGameScreen(mode, accepted.username());
        sceneManager.setScene(gameScreen);
    }

    /** Sends the save just written to the server, which keeps it with the account. */
    private void uploadSave() {
        try {
            var save = SaveFiles.pack(SaveManager.SAVE_FILE);
            if (save.length > ClientPacket.MAX_SAVE_BYTES) {
                log.error("The save is too large to send ({} bytes packed)", save.length);
                return;
            }
            connection.save(save);
        } catch (IOException e) {
            log.error("Couldn't read the save to send it", e);
        }
    }

    /**
     * Waits on the loading screen until the server has confirmed the data. Without a server the data already here
     * will do; with no data at all there's nothing to play, so the game keeps waiting and trying again.
     */
    private void awaitData() {
        switch (connection.status()) {
            case ConnectionStatus.Connected(var updated) -> dataReady(updated);
            case ConnectionStatus.Offline _, ConnectionStatus.Rejected _ when clientCache.exists() -> dataReady(false);
            default -> { }
        }
    }

    private void dataReady(boolean updated) {
        if (dataLoaded && !updated) {
            stage = Stage.MENU;
            showLoginScreen();
            return;
        }
        reloadData = updated && dataLoaded;
        stage = Stage.LOADING_DATA;
    }

    private void loadData() {
        if (reloadData) {
            GameData.reload();
        } else {
            GameData.load();
        }
        dataLoaded = true;
        stage = Stage.MENU;
        showLoginScreen();
    }

    /** A connection made again from the login screen may find newer data: the menu waits while it downloads. */
    private void watchForUpdates() {
        if (gameScreen == null && connection.status() instanceof ConnectionStatus.UpdatingCache) {
            showLoadingScreen();
        }
    }

    /**
     * Starts connecting with the settings in {@code config/client.properties}, or the file named by the
     * {@code midnight.client.config} system property.
     */
    private void connectToServer() {
        var configFile = Path.of(System.getProperty("midnight.client.config", "config/client.properties"));
        var build = Optional.ofNullable(MidnightRPG.class.getPackage().getImplementationVersion()).orElse("dev");
        connection = ServerConnection.open(configFile, new ClientPacket.Handshake(Protocol.VERSION, build), clientCache);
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
            clientCache.close();
        }
        finally {
            System.exit(0);
        }
    }

    private GameScreen createGameScreen(GameStartMode mode, String username) {
        gameServices = createGameServices();
        return new GameScreen(uiManager, input, mouse, mode, username, gameServices, connection);
    }

    private GameServices createGameServices() {
        CacheReader cacheReader = CacheReader.getInstance();
        GroundItemManager groundItemManager = new GroundItemManager();
        DropManager dropManager = new DropManager(groundItemManager, cacheReader.getNpcDrops());
        ItemManager itemManager = new ItemManager(cacheReader);
        NpcManager npcManager = new NpcManager(cacheReader);
        DialogueManager dialogueManager = new DialogueManager(cacheReader);
        SaveManager saveManager = new SaveManager(this::uploadSave);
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
