package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.rpg.world.EntityRef;
import dev.midnightcoder.rpg.world.RegionEvent;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What the screen shows of the player's region, kept from what the game sends: the landscape, and a view of each
 * NPC, player, object and ground item in it. The screen draws and clicks only these, never the game's own objects.
 * <p>
 * Other players come from the server, which numbers players its own way, so they are kept apart from the game's
 * views and can't be clicked yet.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ClientScene {
    private final CacheReader cache;
    private final Map<Integer, ClientMap> maps = new HashMap<>();
    private final Map<Integer, NpcView> npcs = new LinkedHashMap<>();
    private final Map<Integer, PlayerView> players = new LinkedHashMap<>();
    private final Map<EntityRef.ObjectRef, ObjectView> objects = new LinkedHashMap<>();
    private final Map<Integer, GroundItemView> groundItems = new LinkedHashMap<>();
    private final List<ProjectileView> projectiles = new ArrayList<>();
    private final Map<Integer, PlayerView> others = new LinkedHashMap<>();
    private int othersRegionId = -1;
    private ClientMap map;
    private int you = -1;

    public ClientScene(CacheReader cache) {
        this.cache = cache;
    }

    /** Applies one of the scene's events; any other event is left alone. */
    public void apply(ClientEvent event) {
        switch (event) {
            case ClientEvent.RegionEntered(var regionId, var self) -> enter(regionId, self);
            case ClientEvent.NpcShown shown -> showNpc(shown);
            case ClientEvent.NpcHidden(var index) -> npcs.remove(index);
            case ClientEvent.PlayerShown shown -> showPlayer(shown);
            case ClientEvent.PlayerHidden(var index) -> players.remove(index);
            case ClientEvent.ObjectShown(var x, var y, var objectId) -> showObject(x, y, objectId);
            case ClientEvent.ObjectHidden(var x, var y) -> objects.remove(new EntityRef.ObjectRef(x, y));
            case ClientEvent.GroundItemShown(var uid, var itemId, var amount, var x, var y) ->
                groundItems.put(uid, new GroundItemView(uid, Item.of(itemId, amount), x, y));
            case ClientEvent.GroundItemHidden(var uid) -> groundItems.remove(uid);
            default -> { }
        }
    }

    private void enter(int regionId, int self) {
        npcs.clear();
        players.clear();
        objects.clear();
        groundItems.clear();
        projectiles.clear();
        you = self;
        map = maps.computeIfAbsent(regionId, id -> new ClientMap(cache.getRegion(id)
            .orElseThrow(() -> new IllegalStateException("Region %d isn't in the cache".formatted(id)))));
    }

    private void showNpc(ClientEvent.NpcShown shown) {
        var tile = new TilePoint(shown.x(), shown.y());
        var view = npcs.get(shown.index());
        if (view == null || view.getDefinition().getId() != shown.npcId()) {
            var definition = cache.getNPCDefinition(shown.npcId())
                .orElseThrow(() -> new IllegalStateException("NPC %d isn't in the cache".formatted(shown.npcId())));
            view = new NpcView(shown.index(), definition, tile);
            npcs.put(shown.index(), view);
        }
        view.moveTo(tile);
        view.setHealth(shown.health(), shown.maxHealth());
    }

    private void showPlayer(ClientEvent.PlayerShown shown) {
        var tile = new TilePoint(shown.x(), shown.y());
        var view = players.computeIfAbsent(shown.index(), index -> new PlayerView(index, shown.username(), tile));
        view.moveTo(tile);
        view.setHealth(shown.health(), shown.maxHealth());
        view.showSkilling(shown);
    }

    private void showObject(int x, int y, int objectId) {
        var ref = new EntityRef.ObjectRef(x, y);
        var view = objects.get(ref);
        if (view == null || view.getDefinition().getId() != objectId) {
            var definition = cache.getObjectDefinition(objectId)
                .orElseThrow(() -> new IllegalStateException("Object %d isn't in the cache".formatted(objectId)));
            objects.put(ref, new ObjectView(x, y, definition));
        }
    }

    /**
     * Shows the other players the server says are in a region, sliding those who moved a tile and dropping those
     * who left. They are drawn only while the screen shows that region.
     */
    public void showOthers(int regionId, List<ServerPacket.OtherPlayer> shown) {
        if (regionId != othersRegionId) {
            others.clear();
            othersRegionId = regionId;
        }
        var present = new HashMap<Integer, ServerPacket.OtherPlayer>();
        shown.forEach(other -> present.put(other.index(), other));
        others.keySet().retainAll(present.keySet());
        for (var other : shown) {
            var view = others.computeIfAbsent(other.index(), index -> new PlayerView(index, other.username(), other.tile(), true));
            view.moveTo(other.tile());
            view.setHealth(other.health(), other.maxHealth());
            var skilling = other.skilling();
            view.showSkilling(skilling.iconItemId(), GameTick.toUpdates(skilling.cycleTicks()), skilling.cyclesStarted());
        }
    }

    /** @return the other players drawn now: those in the region on screen */
    public Collection<PlayerView> others() {
        return map != null && map.getRegionId() == othersRegionId ? others.values() : List.of();
    }

    /** Flies an arrow or spell between two of the views, if both are shown. */
    public void launch(RegionEvent.ProjectileLaunched launched) {
        if (find(launched.source()).orElse(null) instanceof MobView source
            && find(launched.target()).orElse(null) instanceof MobView target) {
            projectiles.add(new ProjectileView(CacheImages.getInstance().getTextureImage(launched.textureId()), source, target));
        }
    }

    /** Shows what a player said over their head, whether it's you or another player in view. */
    public void showChat(String username, String text) {
        Stream.concat(players.values().stream(), others.values().stream())
            .filter(view -> view.name().equals(username))
            .forEach(view -> view.say(text));
    }

    /** Moves every view on by one update and keeps the camera on the player. */
    public void update(double delta) {
        views().forEach(view -> view.update(delta));
        others.values().forEach(view -> view.update(delta));
        projectiles.forEach(ProjectileView::update);
        projectiles.removeIf(projectile -> projectile.isFinished() || find(projectile.getTarget().ref()).isEmpty());
        you().ifPresent(self -> map.getCamera().follow(self.getX() + 16f, self.getY() + 16f));
    }

    /** Draws the landscape, then objects, ground items, players and NPCs over it. */
    public void render(Renderer renderer) {
        if (map == null) {
            return;
        }
        var camera = map.getCamera();
        map.renderTileMap(renderer);
        objects.values().forEach(view -> view.render(renderer, camera));
        groundItems.values().forEach(view -> view.render(renderer, camera));
        players.values().forEach(view -> view.render(renderer, camera));
        others().forEach(view -> view.render(renderer, camera));
        npcs.values().forEach(view -> view.render(renderer, camera));
        projectiles.forEach(projectile -> projectile.render(renderer, camera));
    }

    /**
     * @return what is under a world pixel, NPCs before items before objects before players
     */
    public Optional<SceneView> viewAt(int worldX, int worldY) {
        return Stream.<Collection<? extends SceneView>>of(npcs.values(), groundItems.values(), objects.values(), players.values())
            .<SceneView>flatMap(Collection::stream)
            .filter(view -> view.contains(worldX, worldY))
            .findFirst();
    }

    public Optional<SceneView> find(EntityRef ref) {
        return Optional.ofNullable(switch (ref) {
            case EntityRef.NpcRef(var index) -> npcs.get(index);
            case EntityRef.PlayerRef(var index) -> players.get(index);
            case EntityRef.OtherPlayerRef(var index) -> others().stream().filter(view -> view.ref().equals(ref))
                .findFirst().orElse(null);
            case EntityRef.ObjectRef object -> objects.get(object);
            case EntityRef.GroundItemRef(var uid) -> groundItems.get(uid);
        });
    }

    /** @return the view of the player this screen belongs to, once the game has shown them */
    public Optional<PlayerView> you() {
        return Optional.ofNullable(players.get(you));
    }

    public Stream<SceneView> views() {
        return Stream.<Collection<? extends SceneView>>of(npcs.values(), players.values(), objects.values(), groundItems.values())
            .<SceneView>flatMap(Collection::stream);
    }

    /** @return how many arrows and spells are in flight */
    public int projectileCount() {
        return projectiles.size();
    }

    public Collection<NpcView> npcs() {
        return npcs.values();
    }

    public Collection<ObjectView> objects() {
        return objects.values();
    }

    /** @return the landscape being shown, or {@code null} before the game said which region the player is in */
    public ClientMap getMap() {
        return map;
    }
}
