package dev.midnightcoder.server.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Keeps a player whose connection dropped in the world for a while, so they can come back to the character where it
 * stands, and until any fight they were in is over, so leaving can't be used to escape one. Used only on the game
 * thread.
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
    private final LongSupplier clock;
    private final Map<K, Long> stayUntil = new LinkedHashMap<>();

    /**
     * @param secondsInCombat how long until the player is out of combat; 0 once they are
     * @param leave           takes the player out of the world for good
     * @param clock           the time now, in nanoseconds
     */
    Lingering(ToIntFunction<K> secondsInCombat, Consumer<K> leave, LongSupplier clock) {
        this.secondsInCombat = secondsInCombat;
        this.leave = leave;
        this.clock = clock;
    }

    /**
     * The player's connection has gone. They leave now if there's no grace and no fight, or else once both are over.
     *
     * @param grace how long they may come back to the character in
     */
    void gone(K key, Duration grace) {
        var inCombat = secondsInCombat.applyAsInt(key) > 0;
        if (grace.isZero() && ! inCombat) {
            leave.accept(key);
            return;
        }
        log.info("{} dropped out{}, and stays in the world for now", key, inCombat
            ? " during a fight"
            : ""
        );
        stayUntil.put(key, clock.getAsLong() + grace.toNanos());
    }

    /** @return whether the player's character is waiting in the world for them */
    boolean has(K key) {
        return stayUntil.containsKey(key);
    }

    /** @return a waiting player who matches */
    Optional<K> find(Predicate<K> wanted) {
        return stayUntil.keySet()
            .stream()
            .filter(wanted)
            .findFirst();
    }

    /** Takes the waiting player out of the world now, as they come back to it. */
    void leaveNow(K key) {
        if (stayUntil.remove(key) != null) {
            leave.accept(key);
        }
    }

    /** Lets each player whose grace and fight are now both over leave. Called once a tick. */
    void release() {
        var now = clock.getAsLong();
        stayUntil.entrySet()
            .removeIf(entry -> {
                if (now - entry.getValue() < 0 || secondsInCombat.applyAsInt(entry.getKey()) > 0) {
                    return false;
                }
                leave.accept(entry.getKey());
                return true;
            });
    }

    /** Lets every player still lingering leave at once, as the server shuts down. */
    void releaseAll() {
        stayUntil.keySet()
            .forEach(leave);
        stayUntil.clear();
    }
}
