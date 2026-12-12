package dev.midnightcoder.rpg.scene.impl;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.rpg.entity.combat.CombatTimer;
import dev.midnightcoder.rpg.ui.TravelFade;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.client.ClientContainers;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.client.ClientStats;
import dev.midnightcoder.rpg.client.scene.ClientScene;
import dev.midnightcoder.rpg.client.scene.GroundItemView;
import dev.midnightcoder.rpg.client.scene.MobView;
import dev.midnightcoder.rpg.client.scene.NpcView;
import dev.midnightcoder.rpg.client.scene.ObjectView;
import dev.midnightcoder.rpg.client.scene.PlayerView;
import dev.midnightcoder.rpg.client.scene.SceneView;
import dev.midnightcoder.rpg.client.scene.Selection;
import dev.midnightcoder.rpg.content.combat.CombatOptions;
import dev.midnightcoder.rpg.content.shop.ShopTrading;
import dev.midnightcoder.rpg.MidnightRPG;
import dev.midnightcoder.rpg.content.tutorial.Tutorial;
import dev.midnightcoder.rpg.entity.combat.PlayerCombat;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.engine.input.keyboard.KeyboardInputManager;
import dev.midnightcoder.engine.input.mouse.AWTMouseInputHandler;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.ui.components.UIPanel;
import dev.midnightcoder.engine.scene.Scene;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.audio.MusicTrack;
import dev.midnightcoder.rpg.content.bank.Banking;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.mob.player.ServerWindows;
import dev.midnightcoder.rpg.item.ItemOptionHandler;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.net.ConnectionFights;
import dev.midnightcoder.rpg.net.ConnectionItems;
import dev.midnightcoder.rpg.net.ConnectionSkilling;
import dev.midnightcoder.rpg.net.ConnectionWindows;
import dev.midnightcoder.rpg.net.ItemSync;
import dev.midnightcoder.rpg.net.MovementSync;
import dev.midnightcoder.rpg.net.NpcSync;
import dev.midnightcoder.rpg.net.ObjectSync;
import dev.midnightcoder.rpg.net.PlayerContainers;
import dev.midnightcoder.rpg.net.PlayerExperience;
import dev.midnightcoder.rpg.net.ServerConnection;
import dev.midnightcoder.rpg.net.SkillSync;
import dev.midnightcoder.shared.chat.ChatText;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.rpg.scene.GameStartMode;
import dev.midnightcoder.rpg.ui.MobOverlays;
import dev.midnightcoder.rpg.ui.TutorialOverlay;
import dev.midnightcoder.rpg.ui.UIManager;
import dev.midnightcoder.rpg.ui.interfaces.*;
import dev.midnightcoder.rpg.world.GameWorld;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.rpg.world.NpcFactory;
import dev.midnightcoder.rpg.world.PlayerRequests;
import dev.midnightcoder.rpg.world.Region;
import dev.midnightcoder.rpg.world.RegionEvent;
import dev.midnightcoder.rpg.world.World;
import dev.midnightcoder.shared.world.TilePoint;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightEngine
 * @social Discord: Glabay
 * @since 2026-04-30
 */
public class GameScreen extends Scene {
    /** The longest a username can be, so the friend prompt stops there. */
    private static final int FRIEND_NAME_CHARS = 12;

    private final GameStartMode startMode;
    /** The account's name, which the player goes by. */
    private final String username;
    private final KeyboardInputManager input;
    private final AWTMouseInputHandler mouse;
    private final UIManager uiManager;
    private final MusicTrack music;
    private final GameServices gameServices;
    private final ServerConnection connection;
    private final MovementSync movement;
    private final ItemSync items;
    private final SkillSync skills;
    private NpcSync npcs;
    private ObjectSync objects;
    private PlayerContainers playerContainers;

    private GameWorld gameWorld;
    private Player player;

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
    private FriendsHUD friendsHUD;
    private TextPrompt textPrompt;
    private final ClientContainers containers = new ClientContainers();
    private final ClientStats stats = new ClientStats();
    private final TravelFade travelFade = new TravelFade();
    /** Server lines of conversation are numbered from 1. */
    private static final int NO_DIALOGUE = 0;

    private DialogueInterface dialogueInterface;
    /** The number of the server's line of conversation on show, or {@link #NO_DIALOGUE}. */
    private int dialogueFrame = NO_DIALOGUE;
    private BankHUD bankHUD;
    private TutorialOverlay tutorialOverlay;
    private final MobOverlays mobOverlays = new MobOverlays();
    private ClientScene scene;
    private Selection selection;
    private PlayerRequests requests;
    private SettingsHUD settingsHUD;
    private TutorialHUD tutorialHUD;
    private AmountPrompt amountPrompt;
    private Banking banking;
    private ShopHUD shopHUD;
    private ShopTrading shopTrading;

    private boolean mousePressed;

    public GameScreen(UIManager uiManager, KeyboardInputManager input, AWTMouseInputHandler mouse, GameStartMode startMode,
                      String username, GameServices gameServices, ServerConnection connection) {
        this.username = username;
        this.uiManager = uiManager;
        this.input = input;
        this.mouse = mouse;
        this.startMode = startMode;
        this.music = new MusicTrack();
        this.gameServices = gameServices;
        this.connection = connection;
        this.movement = new MovementSync(connection::move);
        this.items = new ItemSync(connection::requestItems);
        this.skills = new SkillSync();
    }

    @Override
    public void onLoad() {
        gameServices.saveManager().init();
        initializeAudioSystem();

        gameWorld = new GameWorld(gameServices);
        gameServices.dialogueManager().setContext(gameWorld);
        requests = new PlayerRequests(gameWorld);
        scene = new ClientScene(gameServices.cacheReader());
        selection = new Selection(scene);
        gameWorld.setRegionWatcher(this::show);
        player = gameWorld.start(startMode == GameStartMode.NEW_GAME, username);
        player.setServerItems(new ConnectionItems(connection::requestItems));
        npcs = new NpcSync(new NpcFactory(gameWorld, gameServices)::create);
        objects = new ObjectSync((objectId, region, tile) -> new GameObject(objectId, region, tile, gameWorld));
        var fights = new ConnectionFights(connection::requestItems);
        player.setServerFights(fights);
        player.setServerSkilling(new ConnectionSkilling(connection::requestItems));
        player.setServerWindows(new ConnectionWindows(connection::requestItems));
        gameWorld.getTutorial().followServer();
        // The server sends a player who dies home, and the correction carries the game there after them.
        player.setRespawnHandler(() -> { });
        ((PlayerCombat) player.getCombat()).sendSettings(fights);
        playerContainers = new PlayerContainers(player, gameServices.cacheReader());
        tutorialOverlay = new TutorialOverlay(scene);

        loadHeadsUpDisplays();
        player.getInterfaces().setClient(this::show);
        gameWorld.getTutorial().announceStep(player);
    }

    @Override
    public void update(double delta) {
        gameWorld.update(delta);
        syncWithServer();
        travelFade.update();
        scene.update(delta);
        mobOverlays.update(delta);

        // UI
        uiManager.update();

        handleEntityClicks();
    }

    /**
     * Tells the server how the player moved, shows the other players and the NPCs it says are around, and puts the
     * player where the server has them when the two disagree.
     */
    private void syncWithServer() {
        syncItems();
        connection.takePlayerSync().ifPresent(sync -> {
            movement.receive(sync);
            player.showServerSkilling(sync.skilling());
            scene.showOthers(sync.regionId(), sync.others());
        });
        if (!(player.getCurrentMap() instanceof Region region)) {
            return;
        }
        npcs.update(region);
        objects.update(region);
        movement.update(region.getId(), player.getTile(), player.getRoute());
        movement.correction(region.getId(), player.getTile(), player.isWalking()).ifPresent(correction -> {
            var destination = new World.Destination(correction.regionId(),
                new Vec2i(correction.tile().x(), correction.tile().y()));
            if (correction.regionId() == region.getId()) {
                gameWorld.travelTo(destination);
            } else {
                travel(destination);
            }
        });
    }

    /** Fades out, moves the player to the region the server put them in, names it, and fades back in. */
    private void travel(World.Destination destination) {
        var name = gameServices.cacheReader().getRegion(destination.regionId())
            .map(RegionDefinition::getName).orElse("");
        travelFade.start(name, () -> gameWorld.travelTo(destination));
    }

    /** Takes in what the server said of the player's items and skills, and claims the items the game's own rules changed. */
    private void syncItems() {
        for (var update : connection.takeItemUpdates()) {
            switch (update) {
                case ServerPacket.ContainerUpdate container -> items.receive(container);
                case ServerPacket.SkillUpdate skill -> skills.receive(skill);
                case ServerPacket.NpcUpdate around -> npcs.receive(around);
                case ServerPacket.ObjectUpdate changes -> objects.receive(changes);
                case ServerPacket.HitShown hit -> ref(hit.target())
                    .ifPresent(target -> mobOverlays.onEvent(new RegionEvent.Hit(target, hit.damage())));
                case ServerPacket.ProjectileShown shot -> ref(shot.source()).ifPresent(source -> ref(shot.target())
                    .ifPresent(target -> scene.launch(new RegionEvent.ProjectileLaunched(source, target, shot.textureId()))));
                case ServerPacket.HealthUpdate health -> player.showHealth(health.health());
                case ServerPacket.Died _ -> player.respawn();
                case ServerPacket.LogoutRefused(var seconds) -> player.sendMessage(
                    "You can't log out until %d seconds after combat. (%ds left)".formatted(CombatTimer.COOLDOWN_SECONDS, seconds));
                case ServerPacket.SkillDone done -> skillDone(done);
                case ServerPacket.GroundItemUpdate ground -> gameServices.groundItemManager().show(ground);
                case ServerPacket.GameMessage message -> player.sendMessage(message.text());
                case ServerPacket.WindowOpened opened -> windowOpened(opened);
                case ServerPacket.WindowClosed _ -> player.getInterfaces().closeWindow();
                case ServerPacket.ShopStock stock -> player.getInterfaces().getOpenShop()
                    .ifPresent(shop -> shop.replaceStock(stock.stock()));
                case ServerPacket.TutorialUpdate tutorial ->
                    gameWorld.getTutorial().follow(player, tutorial.step(), tutorial.briefed(), tutorial.complete());
                case ServerPacket.DialogueShown shown -> {
                    dialogueFrame = shown.frame();
                    dialogueInterface.show(new ClientEvent.DialogueShown(shown.speaker(), shown.text(), shown.choices()));
                }
                case ServerPacket.DialogueClosed _ -> {
                    dialogueFrame = NO_DIALOGUE;
                    dialogueInterface.hide();
                }
                case ServerPacket.InfoShown info -> player.getInterfaces().showInfo(info.title(), info.text());
                case ServerPacket.PublicChatMessage said -> {
                    chatHUD.addPublic(said.speaker(), said.text());
                    scene.showChat(said.speaker(), said.text());
                }
                case ServerPacket.PrivateMessageReceived received -> chatHUD.addPrivateFrom(received.from(), received.text());
                case ServerPacket.PrivateMessageSent sent -> chatHUD.addPrivateTo(sent.to(), sent.text());
                case ServerPacket.FriendList list -> friendsHUD.show(list.friends());
                default -> { }
            }
        }
        items.update(playerContainers);
        skills.update(new PlayerExperience(player));
    }

    /** Shows the bank or shop the server opened, beside the NPC it names if that is shown. */
    private void windowOpened(ServerPacket.WindowOpened opened) {
        var npc = npcs.find(opened.npcIndex()).orElse(null);
        switch (opened.kind()) {
            case BANK -> gameWorld.showBank(player, npc);
            case SHOP -> gameWorld.showShop(player, opened.shopName(), opened.generalStore(), npc);
        }
    }

    /** Steps the player off a fire the server's skilling lit. */
    private void skillDone(ServerPacket.SkillDone done) {
        if (done.kind() == ServerPacket.SkillDoneKind.FIRE_LIT) {
            player.stepAside();
        }
    }

    /** @return how the screen names a mob the server named, if it is shown */
    private Optional<EntityRef> ref(ServerPacket.MobRef mob) {
        return switch (mob.kind()) {
            case YOU -> Optional.of(player.ref());
            case PLAYER -> Optional.of(new EntityRef.OtherPlayerRef(mob.index()));
            case NPC -> npcs.find(mob.index()).map(NPC::ref);
        };
    }

    private void handleEntityClicks() {
        var mouseB = mouse.getButton();
        if (mouseB == MouseEvent.NOBUTTON) {
            mousePressed = false;
            return;
        }
        if (mousePressed || scene.getMap() == null || isOverPanel(mouse.getX(), mouse.getY())) {
            return;
        }
        var camera = scene.getMap().getCamera();
        var worldX = (int) (mouse.getX() + camera.getX());
        var worldY = (int) (mouse.getY() + camera.getY());
        var clicked = scene.viewAt(worldX, worldY);
        if (clicked.isPresent()) {
            onViewClicked(clicked.get(), mouseB);
            mousePressed = true;
        }
        else if (mouseB == MouseEvent.BUTTON1) {
            requests.walkTo(player, new TilePoint(worldX / Tile.TILE_SIZE, worldY / Tile.TILE_SIZE));
            mousePressed = true;
        }
    }

    private boolean isOverPanel(int mouseX, int mouseY) {
        for (UIPanel panel : uiManager.getPanels()) {
            if (panel.isVisible()) {
                var px = panel.position.getX();
                var py = panel.position.getY();
                if (mouseX >= px && mouseX <= px + panel.getSize().getX() && mouseY >= py && mouseY <= py + panel.getSize().getY()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * A right click lists what can be done to the thing; a left click selects it for the top bar and does its
     * default, such as picking an item up. Either way the game is only asked, and checks the request itself.
     */
    private void onViewClicked(SceneView view, int button) {
        var ref = view.ref();
        if (button == MouseEvent.BUTTON3) {
            contextMenu.setPosition(new Vec2i(mouse.getX(), mouse.getY()))
                .newMenu()
                .forTarget(view.name(), titleColor(view))
                .withSelectedEntity(option -> requests.chooseOption(player, ref, option))
                .withOptions(view.options().toArray(new String[0]))
                .init();
            contextMenu.display();
        }
        else if (button == MouseEvent.BUTTON1) {
            selection.select(ref);
            view.defaultOption().ifPresent(option -> requests.chooseOption(player, ref, option));
        }
    }

    private static Color titleColor(SceneView view) {
        return switch (view) {
            case PlayerView _ -> Color.CYAN;
            case NpcView _ -> Color.YELLOW;
            case GroundItemView _ -> Color.GREEN;
            case ObjectView _ -> Color.WHITE;
        };
    }

    @Override
    public void render(Renderer renderer) {
        scene.render(renderer);
        var map = scene.getMap();
        if (map != null) {
            Stream.concat(scene.views(), scene.others().stream())
                .filter(MobView.class::isInstance)
                .map(MobView.class::cast)
                .forEach(mob -> mobOverlays.render(renderer, mob, map.getCamera()));
        }

        // Tutorial arrow and locked areas
        tutorialOverlay.render(renderer);

        // Particles

        // Heads-up display
        uiManager.render(renderer);

        travelFade.render(renderer);
    }

    @Override
    public void onUnload() {
        IO.println("Unloading game screen...");

        music.stop();
        music.release();

        uiManager.clearPanels();

        if (gameWorld != null && player != null) {
            gameWorld.shutdown();
        }
        // Lets go of the save file, which the next login replaces with the server's copy.
        gameServices.saveManager().close();
        player = null;
        gameWorld = null;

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
        friendsHUD = null;
        textPrompt = null;
        dialogueInterface = null;
        bankHUD = null;
        shopHUD = null;
        shopTrading = null;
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

    /** Reads on in the server's conversation when it is showing one, else in the game's own. */
    private void continueDialogue(DialogueManager dialogues) {
        if (dialogueFrame == NO_DIALOGUE) {
            dialogues.advance(player);
        } else {
            player.serverWindows().ifPresent(server -> server.dialogueContinue(dialogueFrame));
        }
    }

    private void chooseInDialogue(DialogueManager dialogues, int index) {
        if (dialogueFrame == NO_DIALOGUE) {
            dialogues.choose(player, index);
        } else {
            player.serverWindows().ifPresent(server -> server.dialogueChoose(dialogueFrame, index));
        }
    }

    private void loadHeadsUpDisplays() {
        // - TopBar  | Health: [===99/99===]          | CENTER HUD |              |
        topHUD = new TopHUD(stats, selection);
        tutorialHUD = new TutorialHUD();

        // - Anything central | Equipment, bank/storage, settings
        var itemOptionHandler = new ItemOptionHandler(gameWorld);
        contextMenu = new ContextMenu(player);
        equipmentHUD = new EquipmentHUD(player, this, mouse, itemOptionHandler);
        var dialogues = gameServices.dialogueManager();
        dialogueInterface = new DialogueInterface(() -> continueDialogue(dialogues),
            index -> chooseInDialogue(dialogues, index));
        banking = new Banking();
        bankHUD = new BankHUD(player, this, mouse, banking);
        shopTrading = new ShopTrading();
        shopHUD = new ShopHUD(player, this, mouse, shopTrading);
        amountPrompt = new AmountPrompt(input,
            amount -> player.getInterfaces().submitAmount(amount), () -> player.getInterfaces().cancelAmount());
        textPrompt = new TextPrompt(input);
        chatHUD = new ChatHUD(input, mouse, player.getProfile().getUsername(),
            () -> amountPrompt.isVisible() || textPrompt.isVisible(), connection::say);
        friendsHUD = new FriendsHUD(player, mouse, new FriendsHUD.Actions() {
            @Override
            public void message(String friend) {
                textPrompt.open("Message " + friend, ChatText.MAX_CHARS, text -> connection.whisper(friend, text));
            }

            @Override
            public void add() {
                textPrompt.open("Add a friend by name", FRIEND_NAME_CHARS, connection::addFriend);
            }

            @Override
            public void remove(String friend) {
                connection.removeFriend(friend);
            }
        });

        // - User Interactions | Inventory, combat, spellbook, settings, music, quest skill, equipment
        // - BottomBar | Chat/Dialogue window             | [I][C][S][S][M][Q][S][E]] |
        bottomHUD = new BottomHUD(player, mouse, chatHUD);
        inventoryHUD = new InventoryHUD(player, this, mouse, itemOptionHandler);
        skillsHUD = new SkillsHUD(player, stats);
        combatHUD = new CombatHUD(player, mouse, stats, gameServices.cacheReader(), style -> CombatOptions.chooseStyle(player, style));
        spellbookHUD = new SpellbookHUD(player, mouse, gameServices.cacheReader(), stats,
            spellId -> CombatOptions.toggleAutocast(player, spellId));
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
        uiManager.addPanel(textPrompt);
        uiManager.addPanel(contextMenu);
        uiManager.addPanel(audioHUD);
        uiManager.addPanel(settingsHUD);
        uiManager.addPanel(friendsHUD);
        uiManager.addPanel(equipmentHUD);
        uiManager.addPanel(combatHUD);
        uiManager.addPanel(spellbookHUD);
        uiManager.addPanel(makeMenuHUD);
        uiManager.addPanel(chatHUD);
        uiManager.addPanel(dialogueInterface);
    }

    public InventoryHUD getInventoryHUD() {
        return inventoryHUD;
    }

    public SkillsHUD getSkillsHUD() {
        return skillsHUD;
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

    public void saveGame() {
        requests.save(player);
    }

    /**
     * Saves, while the server still takes the save, and asks it to let the player log out. Once it agrees, the game
     * goes back to the login screen; a refusal is shown as it comes.
     */
    public void logout() {
        gameWorld.save();
        connection.askToLogout();
    }

    public FriendsHUD getFriendsHUD() {
        return friendsHUD;
    }

    public SettingsHUD getSettingsHUD() {
        return settingsHUD;
    }

    /**
     * Shows on screen what the rules told the player; on a server these events would arrive as packets.
     */
    private void show(RegionEvent event) {
        switch (event) {
            case RegionEvent.ProjectileLaunched launched -> scene.launch(launched);
            case RegionEvent.Hit _, RegionEvent.HitsCleared _ -> mobOverlays.onEvent(event);
        }
    }

    private void show(ClientEvent event) {
        switch (event) {
            case ClientEvent.ContainerChanged change -> containers.apply(change);
            case ClientEvent.SkillChanged change -> stats.apply(change);
            case ClientEvent.HealthChanged change -> stats.apply(change);
            case ClientEvent.CombatSettingsChanged change -> stats.apply(change);
            case ClientEvent.MessageShown(var text) -> chatHUD.addMessage(text);
            case ClientEvent.RegionEntered _ -> {
                scene.apply(event);
                mobOverlays.clear();
                selection.clear();
            }
            case ClientEvent.NpcShown _, ClientEvent.NpcHidden _, ClientEvent.PlayerShown _, ClientEvent.PlayerHidden _,
                 ClientEvent.ObjectShown _, ClientEvent.ObjectHidden _, ClientEvent.GroundItemShown _,
                 ClientEvent.GroundItemHidden _ -> scene.apply(event);
            case ClientEvent.TutorialShown shown -> {
                tutorialHUD.show(shown);
                tutorialOverlay.show(shown);
            }
            case ClientEvent.TutorialHidden _ -> {
                tutorialHUD.hide();
                tutorialOverlay.show(null);
            }
            case ClientEvent.InfoShown info -> dialogueInterface.showInfo(info);
            case ClientEvent.DialogueShown frame -> dialogueInterface.show(frame);
            case ClientEvent.DialogueClosed _ -> dialogueInterface.hide();
            case ClientEvent.BankOpened _ -> {
                closeWindows();
                bankHUD.open();
                showBackpack();
            }
            case ClientEvent.ShopOpened(var name) -> {
                closeWindows();
                shopHUD.open(name);
                showBackpack();
            }
            case ClientEvent.WindowClosed _ -> {
                closeWindows();
                player.serverWindows().ifPresent(ServerWindows::closeWindow);
            }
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

    /** @return whether the bank window is showing, as the game last said */
    public boolean isBankShown() {
        return bankHUD != null && bankHUD.isVisible();
    }

    /** @return whether a shop window is showing, as the game last said */
    public boolean isShopShown() {
        return shopHUD != null && shopHUD.isVisible();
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

    /** @return the screen's copy of the player's items, which the item screens draw */
    public ClientContainers getContainers() {
        return containers;
    }

    public GameWorld getWorld() {
        return gameWorld;
    }

    /** @return the landscape the screen is showing, with its camera */
    public GameMap getCurrentMap() {
        return scene.getMap();
    }

    public ClientScene getScene() {
        return scene;
    }

    public GameServices getGameServices() {
        return gameServices;
    }
}
