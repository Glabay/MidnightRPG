package dev.midnightcoder.rpg.net;

import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.world.Region;
import dev.midnightcoder.shared.net.ServerPacket;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Puts the server's NPCs in the region the player is in, in place of those the game would spawn itself, and moves
 * them where the server has them, with the health it says they have. Talking, banking and trading still run in the
 * game, against these; fights run on the server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class NpcSync {
    private final BiFunction<NpcSpawnDefinition, Region, NPC> create;
    /** The NPCs shown in {@link #region}, by their number on the server. */
    private final Map<Integer, NPC> shown = new HashMap<>();
    private Region region;
    private ServerPacket.NpcUpdate latest;

    /** @param create makes the game's NPC for a spawn, as the region would for its own */
    public NpcSync(BiFunction<NpcSpawnDefinition, Region, NPC> create) {
        this.create = create;
    }

    public void receive(ServerPacket.NpcUpdate update) {
        latest = update;
    }

    /**
     * Takes the region's NPCs over the first time the player is in it after another, then brings them in line with
     * the server's latest word on that region, if it has any not yet applied.
     */
    public void update(Region current) {
        if (current != region) {
            current.getEntities().clear();
            shown.clear();
            region = current;
        }
        if (latest == null || latest.regionId() != current.getId()) {
            return;
        }
        var present = new HashSet<Integer>();
        for (var state : latest.npcs()) {
            present.add(state.index());
            var npc = shown.get(state.index());
            if (npc == null || npc.getId() != state.npcId()) {
                npc = show(current, state, npc);
            }
            npc.follow(state.tile());
            npc.showHealth(state.health());
        }
        shown.entrySet().removeIf(entry -> !present.contains(entry.getKey()) && current.getEntities().remove(entry.getValue()));
        latest = null;
    }

    /** @return the NPC shown for the server's NPC with that number, if it is in the region the player is in */
    public Optional<NPC> find(int index) {
        return Optional.ofNullable(shown.get(index));
    }

    private NPC show(Region current, ServerPacket.NpcState state, NPC replaced) {
        current.getEntities().remove(replaced);
        var spawn = new NpcSpawnDefinition(state.index());
        spawn.setRegionId(current.getId());
        spawn.setNpcId(state.npcId());
        spawn.setTileX(state.tile().x());
        spawn.setTileY(state.tile().y());
        spawn.setDialogueId(state.dialogue());
        var npc = create.apply(spawn, current);
        npc.runByServer(state.index());
        shown.put(state.index(), npc);
        current.getEntities().add(npc);
        return npc;
    }
}
