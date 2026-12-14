package dev.midnightcoder.server.chat;

import dev.midnightcoder.server.account.Usernames;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.chat.ChatText;
import dev.midnightcoder.shared.net.ServerPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.BiConsumer;

/**
 * Public chat, and private messages. What a player says aloud reaches everyone in their region, themselves included;
 * a private message reaches one player anywhere, by name. Players still on the tutorial can neither send nor receive
 * either, a muted player can't send, and nobody may send faster than {@link ChatLimit} allows. A message to a player
 * who can't have it is answered as if they were offline, so nobody learns who is on the tutorial. What is said is
 * never logged. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ChatRules<K> {
    private static final Logger log = LoggerFactory.getLogger(ChatRules.class);
    static final String ON_ISLAND = "You can't chat until you've finished the tutorial.";
    static final String MUTED = "You are muted, so you can't chat.";
    static final String TOO_FAST = "You're sending messages too quickly. Slow down a little.";
    static final String OFFLINE = "That player is offline.";

    /** What chat needs to know of a player. */
    public interface Players<K> {
        /** @return whether the player has finished the tutorial, and so may chat */
        boolean finishedTutorial(K key);

        boolean muted(K key);
    }

    private final WorldRules<K> world;
    private final Players<K> players;
    private final Map<K, Chatter> chatters = new LinkedHashMap<>();

    public ChatRules(WorldRules<K> world, Players<K> players) {
        this.world = world;
        this.players = players;
    }

    public void leave(K key) {
        chatters.remove(key);
    }

    /** The player says the text aloud, if they may. */
    public void say(K key, String text, long nowNanos) {
        var speaker = world.presence(key)
            .filter(Presence::isPlaced)
            .orElse(null);
        if (speaker == null) {
            return;
        }
        var cleaned = allowed(key, speaker, text, nowNanos);
        if (cleaned.isEmpty()) {
            return;
        }
        var message = new ServerPacket.PublicChatMessage(speaker.username(), cleaned.get());
        world.forEachPlaced((listener, presence) -> {
            if (presence.region()
                    .equals(speaker.region()) && players.finishedTutorial(listener)) {
                chatter(listener).outbox.add(message);
            }
        });
    }

    /** The player sends the text to the player of that username, matched as names are, ignoring case and _. */
    public void whisper(K key, String to, String text, long nowNanos) {
        var sender = world.presence(key)
            .orElse(null);
        if (sender == null) {
            return;
        }
        var cleaned = allowed(key, sender, text, nowNanos);
        if (cleaned.isEmpty()) {
            return;
        }
        var wanted = Usernames.key(to);
        var recipient = world.players()
            .stream()
            .filter(other -> players.finishedTutorial(other))
            .flatMap(other -> world.presence(other)
                .filter(found -> Usernames.key(found.username())
                    .equals(wanted))
                .map(found -> Map.entry(other, found.username()))
                .stream())
            .findFirst();
        if (recipient.isEmpty()) {
            chatter(key).tell(OFFLINE);
            return;
        }
        chatter(recipient.get()
                    .getKey()).outbox.add(new ServerPacket.PrivateMessageReceived(sender.username(), cleaned.get()));
        chatter(key).outbox.add(new ServerPacket.PrivateMessageSent(
            recipient.get()
                .getValue(), cleaned.get()
        ));
    }

    /** @return the text to pass on, cleaned; empty, with the sender told why where they should be, if it may not */
    private Optional<String> allowed(K key, Presence sender, String text, long nowNanos) {
        var chatter = chatter(key);
        if (! players.finishedTutorial(key)) {
            chatter.tell(ON_ISLAND);
            return Optional.empty();
        }
        if (players.muted(key)) {
            chatter.tell(MUTED);
            return Optional.empty();
        }
        var cleaned = ChatText.clean(text);
        if (cleaned.isEmpty()) {
            log.debug("{} sent a chat message that isn't allowed", sender.username());
            return Optional.empty();
        }
        if (! chatter.limit.allow(nowNanos)) {
            log.debug("{} is chatting too fast", sender.username());
            chatter.tell(TOO_FAST);
            return Optional.empty();
        }
        return cleaned;
    }

    /** Sends each player what was said to them, and any refusal, since the last sync. */
    public void sync(BiConsumer<K, ServerPacket> send) {
        chatters.forEach((key, chatter) -> {
            chatter.outbox.forEach(packet -> send.accept(key, packet));
            chatter.outbox.clear();
        });
    }

    private Chatter chatter(K key) {
        return chatters.computeIfAbsent(key, _ -> new Chatter());
    }

    /** One player's chat limit, and what they are still to be sent. */
    private static final class Chatter {
        final ChatLimit limit = new ChatLimit();
        final List<ServerPacket> outbox = new ArrayList<>();

        void tell(String text) {
            outbox.add(new ServerPacket.GameMessage(text));
        }
    }
}
