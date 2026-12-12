package dev.midnightcoder.server.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The one thread that runs the game, 60 updates a second. Each update it reads every session's queued packets and
 * acts on them, so game state is only ever touched here.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class GameLoop implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(GameLoop.class);
    public static final int UPDATES_PER_SECOND = 60;

    private final SessionRules rules;
    private final Set<Session> sessions = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService thread =
        Executors.newSingleThreadScheduledExecutor(task -> Thread.ofPlatform().name("game").unstarted(task));

    public GameLoop(SessionRules rules) {
        this.rules = rules;
    }

    public void start() {
        thread.scheduleAtFixedRate(this::update, 0, TimeUnit.SECONDS.toMicros(1) / UPDATES_PER_SECOND, TimeUnit.MICROSECONDS);
    }

    /** Called on a Netty thread when a connection opens. */
    public void add(Session session) {
        sessions.add(session);
    }

    public int sessionCount() {
        return sessions.size();
    }

    private void update() {
        // An exception escaping here would cancel every later update and stop the game.
        try {
            var now = System.nanoTime();
            sessions.removeIf(Session::isClosed);
            for (var session : sessions) {
                for (var packet = session.nextPacket(); packet != null && !session.isClosing(); packet = session.nextPacket()) {
                    rules.handle(session, packet, now);
                }
                if (!session.isClosing()) {
                    rules.sendChunks(session);
                    rules.checkDeadline(session, now);
                }
            }
        } catch (RuntimeException e) {
            log.error("A game update failed", e);
        }
    }

    @Override
    public void close() {
        thread.shutdownNow();
    }
}
