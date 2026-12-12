package dev.midnightcoder.server.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * Keeps a player whose connection went in the middle of a fight in the world until the fight is over, so leaving
 * can't be used to escape one. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Lingering<K> {
    private static final Logger log = LoggerFactory.getLogger(Lingering.class);

    private final ToIntFunction<K> secondsInCombat;
    private final Consumer<K> leave;
    private final Set<K> lingering = new LinkedHashSet<>();

    /**
     * @param secondsInCombat how long until the player is out of combat; 0 once they are
     * @param leave           takes the player out of the world for good
     */
    Lingering(ToIntFunction<K> secondsInCombat, Consumer<K> leave) {
        this.secondsInCombat = secondsInCombat;
        this.leave = leave;
    }

    /** The player's connection has gone: they leave now, or once their fight is over. */
    void gone(K key) {
        if (secondsInCombat.applyAsInt(key) > 0) {
            log.info("{} left during a fight, and stays in the world until it is over", key);
            lingering.add(key);
            return;
        }
        leave.accept(key);
    }

    /** Lets each player whose fight is now over leave. Called once a tick. */
    void release() {
        lingering.removeIf(key -> {
            if (secondsInCombat.applyAsInt(key) > 0) {
                return false;
            }
            leave.accept(key);
            return true;
        });
    }

    /** Lets every player still lingering leave at once, as the server shuts down. */
    void releaseAll() {
        lingering.forEach(leave);
        lingering.clear();
    }
}
