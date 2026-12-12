package dev.midnightcoder.rpg;

import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.rpg.content.skills.ResourceRespawns;
import dev.midnightcoder.rpg.content.skills.firemaking.FireManager;
import dev.midnightcoder.rpg.content.tutorial.Tutorial;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.world.Region;
import dev.midnightcoder.rpg.world.RegionEvent;

import java.util.List;

/**
 * What the game rules can reach beyond the player in front of them: the shared services and the world's running
 * state. The single-player game screen provides it today; the game server will provide its own, with no window.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public interface GameContext {

    GameServices getGameServices();

    Tutorial getTutorial();

    FireManager getFireManager();

    ResourceRespawns getResourceRespawns();

    /** @return the players standing on the map, for NPCs that look for someone to attack */
    List<Player> getPlayersOn(GameMap map);

    /** Something happened in a region; it goes to everyone who can see that region. */
    void announce(Region region, RegionEvent event);

    void openBank(Player player, NPC banker);

    void openShop(Player player, NPC shopkeeper);

    /** @return true when the server runs the NPC, and has been asked to start what they have to say */
    boolean talkThroughServer(Player player, NPC npc);
}
