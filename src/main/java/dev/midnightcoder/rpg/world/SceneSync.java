package dev.midnightcoder.rpg.world;

import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.util.GameTick;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Keeps a player's screen up to date with what is in their region: NPCs, players, objects and ground items. Each
 * update it compares the region with what the screen was last told and sends what appeared or changed, and what
 * went. Entering a region starts the screen over with everything in it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class SceneSync {
    private int regionId = -1;
    private final Map<Integer, ClientEvent.NpcShown> npcs = new HashMap<>();
    private final Map<Integer, ClientEvent.PlayerShown> players = new HashMap<>();
    private final Map<EntityRef.ObjectRef, ClientEvent.ObjectShown> objects = new HashMap<>();
    private final Map<Integer, ClientEvent.GroundItemShown> groundItems = new HashMap<>();

    /**
     * @param others      everyone in the player's region, the player included
     * @param groundItems the items lying in the player's region
     */
    public void sync(Player player, List<Player> others, List<GroundItem> groundItems) {
        if (!(player.getCurrentMap() instanceof Region region)) {
            return;
        }
        if (region.getId() != regionId) {
            regionId = region.getId();
            npcs.clear();
            players.clear();
            objects.clear();
            this.groundItems.clear();
            player.getInterfaces().send(new ClientEvent.RegionEntered(regionId, player.getIndex()));
        }
        send(player, npcs, shown(region.getEntities().stream().filter(npc -> !npc.isDespawned()).toList(),
            NPC::getIndex, SceneSync::shown), ClientEvent.NpcHidden::new);
        send(player, players, shown(others, Player::getIndex, SceneSync::shown), ClientEvent.PlayerHidden::new);
        send(player, objects, shown(region.getGameObjects(), SceneSync::ref, SceneSync::shown),
            ref -> new ClientEvent.ObjectHidden(ref.x(), ref.y()));
        send(player, this.groundItems, shown(groundItems.stream().filter(item -> !item.isExpired()).toList(),
            GroundItem::getUid, SceneSync::shown), ClientEvent.GroundItemHidden::new);
    }

    private static <T, K, E> Map<K, E> shown(List<T> things, Function<T, K> key, Function<T, E> shown) {
        var now = new LinkedHashMap<K, E>();
        things.forEach(thing -> now.put(key.apply(thing), shown.apply(thing)));
        return now;
    }

    private static <K, E extends ClientEvent> void send(Player player, Map<K, E> sent, Map<K, E> now,
                                                       Function<K, ClientEvent> hidden) {
        for (var key : List.copyOf(sent.keySet())) {
            if (!now.containsKey(key)) {
                sent.remove(key);
                player.getInterfaces().send(hidden.apply(key));
            }
        }
        now.forEach((key, shown) -> {
            if (!shown.equals(sent.put(key, shown))) {
                player.getInterfaces().send(shown);
            }
        });
    }

    private static ClientEvent.NpcShown shown(NPC npc) {
        return new ClientEvent.NpcShown(npc.getIndex(), npc.getId(), npc.getTile().x(), npc.getTile().y(),
            npc.getCurrentHealth(), npc.getMaxHealth());
    }

    private static ClientEvent.PlayerShown shown(Player player) {
        var action = player.getSkillingAction();
        var server = player.getServerSkillingShown();
        return new ClientEvent.PlayerShown(player.getIndex(), player.getProfile().getUsername(),
            player.getTile().x(), player.getTile().y(), player.getCurrentHealth(), player.getMaxHealth(),
            action == null ? server.iconItemId() : action.getIconItemId(),
            action == null ? GameTick.toUpdates(server.cycleTicks()) : action.getCycleUpdates(),
            action == null ? server.cyclesStarted() : action.getCyclesStarted());
    }

    private static EntityRef.ObjectRef ref(GameObject object) {
        return new EntityRef.ObjectRef(object.getPosition().getX(), object.getPosition().getY());
    }

    private static ClientEvent.ObjectShown shown(GameObject object) {
        return new ClientEvent.ObjectShown(object.getPosition().getX(), object.getPosition().getY(),
            object.getDefinition().getId());
    }

    private static ClientEvent.GroundItemShown shown(GroundItem item) {
        return new ClientEvent.GroundItemShown(item.getUid(), item.getItem().getId(), item.getItem().getQuantity(),
            item.getTilePosition().getX(), item.getTilePosition().getY());
    }
}
