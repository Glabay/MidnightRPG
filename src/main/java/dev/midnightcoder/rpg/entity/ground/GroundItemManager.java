package dev.midnightcoder.rpg.entity.ground;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.net.ServerPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-16
 */
public class GroundItemManager {
    private static final Logger log = LoggerFactory.getLogger(GroundItemManager.class);

    private final List<GroundItem> groundItems;
    /** Items left lying in regions the player isn't in; they wait there until the player comes back. */
    private final Map<Integer, List<GroundItem>> elsewhere = new HashMap<>();
    private int regionId = -1;
    private int serverRegionId = -1;

    public GroundItemManager() {
        groundItems = new ArrayList<>();
    }

    public void update(double delta) {
        groundItems.forEach(item -> item.update(delta));

        removeExpiredGroundItems();
    }

    private void removeExpiredGroundItems() {
        var totalRemoved = 0;
        var iterator = groundItems.iterator();

        while (iterator.hasNext()) {
            var groundItem = iterator.next();

            if (groundItem.isExpired()) {
                iterator.remove();
                totalRemoved++;
            }
        }

        if (totalRemoved > 0)
            log.info("Removed {} expired ground items", totalRemoved);
    }

    /**
     * Puts away the items in the region being left and brings out those of the region being entered.
     */
    public void switchRegion(int newRegionId) {
        if (newRegionId == regionId) {
            return;
        }
        if (!groundItems.isEmpty()) {
            elsewhere.put(regionId, new ArrayList<>(groundItems));
        }
        groundItems.clear();
        groundItems.addAll(elsewhere.getOrDefault(newRegionId, List.of()));
        elsewhere.remove(newRegionId);
        regionId = newRegionId;
    }

    /**
     * Shows the ground items the server says the player can now see, and takes away those they can't. The server
     * starts each region afresh, so the items of any other region are forgotten.
     */
    public void show(ServerPacket.GroundItemUpdate update) {
        if (update.regionId() != serverRegionId) {
            groundItems.clear();
            elsewhere.clear();
            serverRegionId = update.regionId();
        }
        var items = update.regionId() == regionId ? groundItems
            : elsewhere.computeIfAbsent(update.regionId(), _ -> new ArrayList<>());
        var hidden = Set.copyOf(update.hidden());
        items.removeIf(item -> hidden.contains(item.getUid()));
        for (var stack : update.shown()) {
            items.add(new GroundItem(Item.of(stack.itemId(), stack.amount()), stack.uid())
                .at(new Vec2i(stack.tile().x(), stack.tile().y())));
        }
    }

    public void render(Renderer renderer) {
        groundItems.forEach(item -> item.render(renderer));
    }

    public void addGroundItem(GroundItem item) {
        groundItems.add(item);
    }

    public void removeGroundItem(GroundItem item) {
        groundItems.remove(item);
    }

    public List<GroundItem> getGroundItems() {
        return groundItems;
    }

}
