package dev.midnightcoder.server.session;

import dev.midnightcoder.server.dialogue.DialogueRules;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.tutorial.TutorialRules;
import dev.midnightcoder.server.window.WindowRules;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.tutorial.TutorialProgress;
import dev.midnightcoder.shared.world.RegionId;

import java.util.Optional;

/**
 * The players of the server's sessions, as conversations see them, and what the actions conversations end in do.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record SessionTalkers(
    WorldRules<Session> world,
    TutorialRules<Session> tutorial,
    WindowRules<Session> windows
) implements DialogueRules.Players<Session> {
    static final String COMPLETED = "You have completed the tutorial!";
    static final String SAILED = "Pokey's boat carries you across to the mainland.";

    @Override
    public Optional<Presence> presence(Session key) {
        return world.presence(key);
    }

    @Override
    public Optional<TutorialProgress> tutorial(Session key) {
        return tutorial.progress(key);
    }

    @Override
    public void openBank(Session key, ServerNpc banker) {
        windows.openBank(key, banker);
    }

    @Override
    public void openShop(Session key, ServerNpc shopkeeper) {
        windows.openShop(key, shopkeeper);
    }

    @Override
    public void briefed(Session key, int npcId) {
        tutorial.brief(key, npcId);
    }

    @Override
    public void leaveIsland(Session key) {
        tutorial.finish(key);
        key.send(new ServerPacket.GameMessage(COMPLETED));
        key.send(new ServerPacket.GameMessage(SAILED));
        world.sendTo(key, RegionId.HIGHMOOR);
    }
}
