package dev.midnightcoder.server.session;

import dev.midnightcoder.server.dialogue.DialogueRules;
import dev.midnightcoder.server.item.ItemRules;
import dev.midnightcoder.server.item.PlayerItems;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.server.tutorial.TutorialRules;
import dev.midnightcoder.server.window.WindowRules;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.tutorial.TutorialEvent;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * What the bank and shop windows need of a session's player: where they stand and the items they hold.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record SessionTraders(
    WorldRules<Session> world,
    ItemRules<Session> items,
    TutorialRules<Session> tutorial,
    Supplier<DialogueRules<Session>> dialogues
) implements WindowRules.Players<Session> {

    @Override
    public Optional<Presence> presence(Session key) {
        return world.presence(key);
    }

    @Override
    public Optional<PlayerItems> items(Session key) {
        return items.owned(key)
            .map(ItemRules.Owned::items);
    }

    @Override
    public void bankOpened(Session key) {
        tutorial.onEvent(key, new TutorialEvent.BankOpened());
    }

    @Override
    public void talkTo(Session key, ServerNpc npc) {
        dialogues.get()
            .talkTo(key, npc);
    }
}
