package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.AssetManager;
import dev.midnightcoder.rpg.client.ClientContainers;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.client.ClientStats;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.rpg.client.scene.ClientScene;
import dev.midnightcoder.rpg.client.scene.NpcView;
import dev.midnightcoder.rpg.content.bank.Banking;
import dev.midnightcoder.rpg.content.combat.CombatOptions;
import dev.midnightcoder.rpg.content.shop.Shop;
import dev.midnightcoder.rpg.content.shop.ShopTrading;
import dev.midnightcoder.rpg.content.skills.gathering.GatheringAction;
import dev.midnightcoder.rpg.content.tutorial.TutorialStep;
import dev.midnightcoder.rpg.content.tutorial.TutorialTarget;
import dev.midnightcoder.rpg.dialogue.DialogueManager;
import dev.midnightcoder.rpg.drop.DropManager;
import dev.midnightcoder.rpg.entity.combat.CombatStyle;
import dev.midnightcoder.shared.combat.CombatType;
import dev.midnightcoder.rpg.entity.combat.projectile.ProjectileManager;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.NpcManager;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.rpg.item.ItemManager;
import dev.midnightcoder.rpg.save.SaveManager;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.rpg.util.NpcId;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the real game world from the cache with no window, as the server will: no game screen, HUDs or mouse, only
 * rules and the events they send.
 *
 * <p>The save manager is never initialised, so nothing here can touch the saves folder.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("GameWorld without a window")
class GameWorldTest {
    private static final double DELTA = 1.0 / 60;

    private final List<ClientEvent> events = new ArrayList<>();
    private final List<RegionEvent> regionEvents = new ArrayList<>();
    private CacheReader cache;
    private DialogueManager dialogues;
    private GameWorld world;
    private Player player;
    private Region region;

    @BeforeEach
    void setUp() {
        AssetManager.getInstance().loadAssets();
        cache = CacheReader.getInstance();
        var groundItems = new GroundItemManager();
        dialogues = new DialogueManager(cache);
        var services = new GameServices(cache, new ItemManager(cache), new NpcManager(cache),
            new DropManager(groundItems, cache.getNpcDrops()), groundItems, dialogues, new SaveManager(),
            new ProjectileManager());
        world = new GameWorld(services);
        dialogues.setContext(world);
        world.setRegionWatcher(regionEvents::add);
        player = world.start(true, "Glabay");
        player.getInterfaces().setClient(events::add);
        region = (Region) world.getCurrentMap();
    }

    private void runTicks(int ticks) {
        for (var i = 0; i < GameTick.toUpdates(ticks); i++) {
            world.update(DELTA);
        }
    }

    @Test
    @DisplayName("walks one tile per game tick to where the player clicked")
    void walks() {
        var start = player.getTile();
        var target = new TilePoint(start.x() + 5, start.y());
        player.walkHere(target);
        runTicks(4);
        assertTrue(player.isWalking(), "five tiles take five ticks");
        runTicks(2);
        assertEquals(target, player.getTile());
    }

    @Test
    @DisplayName("talking to Pokey runs his briefing and moves the tutorial on")
    void talksToPokey() {
        var pokey = region.getEntities().stream().map(NPC.class::cast)
            .filter(npc -> npc.getId() == NpcId.POKEY).findFirst().orElseThrow();
        player.interact(() -> WalkGoal.beside(pokey.getTile(), 1), () -> pokey.handleMenuOption(player, "Talk-to"));
        runTicks(30);
        assertTrue(player.getInterfaces().getDialogue().isPresent(), "the player reached Pokey and the talk began");
        assertTrue(events.stream().anyMatch(event -> event instanceof ClientEvent.DialogueShown shown
            && shown.text().contains(player.getProfile().getUsername())), "frames are sent with the name filled in");

        for (var frames = 0; frames < 20 && player.getInterfaces().getDialogue().isPresent(); frames++) {
            dialogues.advance(player);
        }
        assertTrue(player.getInterfaces().getDialogue().isEmpty());
        assertTrue(events.contains(new ClientEvent.DialogueClosed()));
        assertTrue(events.stream().anyMatch(event -> event instanceof ClientEvent.MessageShown(var text)
            && text.startsWith("Tutorial:")), "the next task is announced in the chat");
        assertNotEquals(TutorialStep.MEET_POKEY, player.getTutorialProgress().getStep());
    }

    @Test
    @DisplayName("a chopped tree becomes a stump in the region and waits to grow back")
    void chopsTree() {
        var tree = nearestTree();
        var resource = cache.getSkillResource(tree.getDefinition().getId()).orElseThrow();
        var treeTile = new TilePoint(tree.getPosition().getX(), tree.getPosition().getY());
        player.interact(() -> WalkGoal.beside(treeTile, tree.getDefinition().getSize()),
            () -> player.startSkilling(new GatheringAction(player, tree, resource, world)));

        for (var ticks = 0; ticks < 200 && region.getGameObjects().contains(tree); ticks++) {
            runTicks(1);
        }
        assertFalse(region.getGameObjects().contains(tree), "the tree was felled");
        assertEquals(1, world.getResourceRespawns().size());
        if (resource.getDepletedObjectId() >= 0) {
            assertTrue(region.isObjectAt(tree.getPosition()), "a stump stands in its place");
        }
        world.getResourceRespawns().restoreAll();
        assertTrue(region.getGameObjects().contains(tree), "the tree grows back");
        assertFalse(region.getCollisionMap().isWalkable(treeTile.x(), treeTile.y()), "and blocks its tile again");
    }

    private GameObject nearestTree() {
        return region.getGameObjects().stream()
            .filter(object -> cache.getSkillResource(object.getDefinition().getId())
                .map(resource -> resource.getSkill().equalsIgnoreCase("WOODCUTTING")).orElse(false))
            .min(Comparator.comparingInt(object -> new TilePoint(object.getPosition().getX(), object.getPosition().getY())
                .chebyshevDistance(player.getTile())))
            .orElseThrow();
    }

    @Test
    @DisplayName("a hit in the player's region is announced to the screen")
    void hitsAreAnnounced() {
        var npc = (NPC) region.getEntities().getFirst();
        npc.applyHit(0, player);
        assertEquals(List.of(new RegionEvent.Hit(npc.ref(), 0)), regionEvents);
    }

    @Test
    @DisplayName("the screen's copy of the backpack is built from the changes sent, and only changed slots are sent")
    void backpackReachesTheScreen() {
        var containers = new ClientContainers();
        world.update(DELTA);
        changes(ContainerKind.BACKPACK).forEach(containers::apply);
        assertBackpackMatches(containers);

        events.clear();
        var slot = player.getBackpack().findSlot(player.getBackpack().getItems()[0].getId());
        player.getBackpack().removeFromSlot(slot);
        world.update(DELTA);
        var sent = changes(ContainerKind.BACKPACK);
        assertEquals(1, sent.size());
        assertEquals(List.of(SlotContents.empty(slot)), sent.getFirst().slots());
        sent.forEach(containers::apply);
        assertBackpackMatches(containers);

        events.clear();
        world.update(DELTA);
        assertTrue(changes(ContainerKind.BACKPACK).isEmpty(), "nothing is sent when nothing changed");
    }

    @Test
    @DisplayName("banking and selling are refused unless the bank or a shop is open")
    void tradesNeedAnOpenWindow() {
        var backpack = player.getBackpack();
        var slot = backpack.findSlot(backpack.getItems()[0].getId());
        var before = backpack.getItemFromSlot(slot).getQuantity();
        new Banking().deposit(player, slot, "Deposit-1");
        new ShopTrading().onBackpackOption(player, slot, "Sell-1");
        assertEquals(before, backpack.getItemFromSlot(slot).getQuantity(), "nothing moved with no window open");
        assertEquals(0, player.getBank().size());

        player.getInterfaces().openBank(null);
        new Banking().deposit(player, slot, "Deposit-1");
        assertEquals(1, player.getBank().size(), "with the bank open the deposit went through");
    }

    @Test
    @DisplayName("the open shop's stock reaches the screen, and goes when the shop closes")
    void shopStockReachesTheScreen() {
        var definition = cache.getShops().getFirst();
        var shop = new Shop(definition, id -> cache.getItemDefinition(id).orElseThrow());
        var containers = new ClientContainers();
        player.getInterfaces().openShop(shop, null);
        world.update(DELTA);
        changes(ContainerKind.SHOP).forEach(containers::apply);
        assertTrue(events.contains(new ClientEvent.ShopOpened(definition.getName())));
        assertEquals(shop.getStock().size(), containers.size(ContainerKind.SHOP));
        for (var slot = 0; slot < shop.getStock().size(); slot++) {
            var line = shop.getStock().get(slot);
            assertEquals(line.getDefinition().getId(), containers.get(ContainerKind.SHOP, slot).getId());
            assertEquals(line.getAmount(), containers.get(ContainerKind.SHOP, slot).getQuantity());
        }

        events.clear();
        player.getInterfaces().closeWindow();
        world.update(DELTA);
        changes(ContainerKind.SHOP).forEach(containers::apply);
        assertEquals(0, containers.size(ContainerKind.SHOP));
    }

    @Test
    @DisplayName("experience gained and damage taken reach the screen's copy of the player's stats")
    void statsReachTheScreen() {
        var stats = new ClientStats();
        world.update(DELTA);
        player.getSkillSet().getSkill(SkillType.WOODCUTTING).addExp(500);
        player.applyHit(3);
        events.clear();
        world.update(DELTA);
        events.forEach(event -> {
            switch (event) {
                case ClientEvent.SkillChanged change -> stats.apply(change);
                case ClientEvent.HealthChanged change -> stats.apply(change);
                default -> { }
            }
        });
        assertEquals(1, events.stream().filter(ClientEvent.SkillChanged.class::isInstance).count(),
            "only the skill that changed is sent");
        var woodcutting = player.getSkillSet().getSkill(SkillType.WOODCUTTING);
        assertEquals(woodcutting.getLevel(), stats.getSkill(SkillType.WOODCUTTING).getLevel());
        assertEquals(woodcutting.getExperienceInt(), stats.getSkill(SkillType.WOODCUTTING).getExperienceInt());
        assertEquals(player.getCurrentHealth(), stats.getHealth());
        assertEquals(player.getMaxHealth() - 3, stats.getHealth());
    }

    @Test
    @DisplayName("a style only switches when it fits the weapon, and the screen is told")
    void choosesStyle() {
        assertEquals(CombatType.MELEE, player.getCombat().getCombatType());
        var before = player.getCombat().getStyle();
        CombatOptions.chooseStyle(player, CombatStyle.RAPID);
        assertEquals(before, player.getCombat().getStyle(), "a ranged style is refused while fighting in melee");

        world.update(DELTA);
        events.clear();
        CombatOptions.chooseStyle(player, CombatStyle.DEFENSIVE);
        world.update(DELTA);
        assertEquals(CombatStyle.DEFENSIVE, player.getCombat().getStyle());
        assertTrue(events.contains(new ClientEvent.CombatSettingsChanged(CombatType.MELEE, CombatStyle.DEFENSIVE,
            ClientEvent.CombatSettingsChanged.NO_SPELL)));
    }

    @Test
    @DisplayName("autocasting needs a known spell and the Magic level for it, and a second click stops it")
    void togglesAutocast() {
        var spell = cache.getSpells().stream().max(Comparator.comparingInt(SpellDefinition::getLevelRequired)).orElseThrow();
        CombatOptions.toggleAutocast(player, -12345);
        assertNull(player.getCombat().getAutocastSpell(), "an unknown spell is refused");
        if (spell.getLevelRequired() > 1) {
            CombatOptions.toggleAutocast(player, spell.getId());
            assertNull(player.getCombat().getAutocastSpell(), "a spell above the player's Magic level is refused");
        }
        player.getSkillSet().getSkill(SkillType.MAGIC).setLevel(spell.getLevelRequired());
        CombatOptions.toggleAutocast(player, spell.getId());
        assertEquals(spell.getId(), player.getCombat().getAutocastSpell().getId());
        assertEquals(CombatType.MAGIC, player.getCombat().getCombatType());
        CombatOptions.toggleAutocast(player, spell.getId());
        assertNull(player.getCombat().getAutocastSpell());
    }

    @Test
    @DisplayName("the tutorial panel is told each new step, and is hidden once the tutorial is finished")
    void tutorialReachesTheScreen() {
        world.update(DELTA);
        var first = lastTutorialShown();
        assertEquals(TutorialStep.MEET_POKEY.number(), first.stepNumber());
        assertTrue(first.objective().startsWith("Talk to"), first.objective());
        assertFalse(first.lockedZones().isEmpty(), "areas for later lessons start locked");
        assertEquals(new TutorialTarget.Npc(NpcId.POKEY), first.target());

        events.clear();
        world.update(DELTA);
        assertTrue(events.stream().noneMatch(ClientEvent.TutorialShown.class::isInstance), "nothing is sent when nothing changed");

        player.getTutorialProgress().finish();
        world.update(DELTA);
        assertTrue(events.contains(new ClientEvent.TutorialHidden()));
    }

    private ClientEvent.TutorialShown lastTutorialShown() {
        return events.stream().filter(ClientEvent.TutorialShown.class::isInstance).map(ClientEvent.TutorialShown.class::cast)
            .reduce((_, later) -> later).orElseThrow();
    }

    @Test
    @DisplayName("the screen's scene, built only from what was sent, has every NPC and object of the region where it is")
    void sceneReachesTheScreen() {
        var scene = new ClientScene(cache);
        world.update(DELTA);
        events.forEach(scene::apply);
        assertTrue(scene.you().isPresent(), "the player is shown to themselves");
        assertEquals(player.getTile(), scene.you().get().getTile());
        for (var npc : region.getEntities()) {
            var view = (NpcView) scene.find(npc.ref()).orElseThrow();
            assertEquals(npc.getTile(), view.getTile());
            assertEquals(npc.getId(), view.getDefinition().getId());
        }
        assertEquals(region.getGameObjects().size(), scene.objects().size());

        for (var i = 0; i < GameTick.toUpdates(10); i++) {
            events.clear();
            world.update(DELTA);
            events.forEach(scene::apply);
            scene.update(DELTA);
        }
        for (var npc : region.getEntities()) {
            assertEquals(npc.getTile(), ((NpcView) scene.find(npc.ref()).orElseThrow()).getTile(), "views follow the NPCs");
        }
    }

    @Test
    @DisplayName("a request for an option the thing doesn't have, or for something not there, is refused")
    void refusesBadRequests() {
        var requests = new PlayerRequests(world);
        var pokey = region.getEntities().stream().filter(npc -> npc.getId() == NpcId.POKEY).findFirst().orElseThrow();
        requests.chooseOption(player, pokey.ref(), "Attack");
        assertNull(player.getCombat().getTarget(), "Pokey can't be attacked");
        requests.chooseOption(player, new EntityRef.NpcRef(-1), "Talk-to");
        requests.chooseOption(player, new EntityRef.ObjectRef(-5, -5), "Chop down");
        assertTrue(events.stream().noneMatch(ClientEvent.DialogueShown.class::isInstance));

        requests.chooseOption(player, pokey.ref(), "Talk-to");
        runTicks(30);
        assertTrue(player.getInterfaces().getDialogue().isPresent(), "a request for an option Pokey has goes through");
    }

    @Test
    @DisplayName("a spell flies as an announced projectile, and its hit lands when it arrives")
    void spellsAreAnnounced() {
        var spell = cache.getSpells().stream().filter(candidate -> candidate.getProjectileTextureId() >= 0)
            .min(Comparator.comparingInt(SpellDefinition::getLevelRequired)).orElseThrow();
        player.getSkillSet().getSkill(SkillType.MAGIC).setLevel(Math.max(1, spell.getLevelRequired()));
        player.getTutorialProgress().finish();
        CombatOptions.toggleAutocast(player, spell.getId());
        var target = region.getEntities().stream().filter(npc -> Arrays.asList(npc.getDefinition().getActions()).contains("Attack"))
            .min(Comparator.comparingInt(npc -> npc.getTile().chebyshevDistance(player.getTile()))).orElseThrow();
        var scene = new ClientScene(cache);
        var flown = 0;
        player.attack(target);
        for (var updates = 0; updates < GameTick.toUpdates(80)
            && regionEvents.stream().noneMatch(event -> event instanceof RegionEvent.Hit(var hit, var _) && hit.equals(target.ref())); updates++) {
            events.clear();
            var launchesBefore = regionEvents.size();
            world.update(DELTA);
            events.forEach(scene::apply);
            regionEvents.subList(launchesBefore, regionEvents.size()).stream()
                .filter(RegionEvent.ProjectileLaunched.class::isInstance)
                .forEach(event -> scene.launch((RegionEvent.ProjectileLaunched) event));
            scene.update(DELTA);
            flown = Math.max(flown, scene.projectileCount());
        }
        assertEquals(1, flown, "the screen flew the spell between its views");
        var launch = regionEvents.indexOf(new RegionEvent.ProjectileLaunched(player.ref(), target.ref(), spell.getProjectileTextureId()));
        assertTrue(launch >= 0, "the launch was announced: " + regionEvents);
        var hit = regionEvents.stream().filter(event -> event instanceof RegionEvent.Hit(var at, var _) && at.equals(target.ref())).findFirst();
        assertTrue(hit.isPresent(), "the spell's hit landed");
        assertTrue(regionEvents.indexOf(hit.get()) > launch, "the hit lands after the launch");
    }

    private List<ClientEvent.ContainerChanged> changes(ContainerKind kind) {
        return events.stream()
            .filter(event -> event instanceof ClientEvent.ContainerChanged changed && changed.container() == kind)
            .map(ClientEvent.ContainerChanged.class::cast)
            .toList();
    }

    private void assertBackpackMatches(ClientContainers containers) {
        var items = player.getBackpack().getItems();
        assertEquals(items.length, containers.size(ContainerKind.BACKPACK));
        for (var slot = 0; slot < items.length; slot++) {
            var shown = containers.get(ContainerKind.BACKPACK, slot);
            if (items[slot] == null) {
                assertNull(shown, "slot " + slot);
            } else {
                assertEquals(items[slot].getId(), shown.getId(), "slot " + slot);
                assertEquals(items[slot].getQuantity(), shown.getQuantity(), "slot " + slot);
            }
        }
    }

    @Test
    @DisplayName("NPCs wander on their own")
    void npcsWander() {
        var before = region.getEntities().stream().map(entity -> ((NPC) entity).getTile()).toList();
        runTicks(50);
        var after = region.getEntities().stream().map(entity -> ((NPC) entity).getTile()).toList();
        assertNotEquals(before, after);
    }
}
