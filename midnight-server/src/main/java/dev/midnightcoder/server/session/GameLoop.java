package dev.midnightcoder.server.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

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
    /** A tick of 0.6 seconds, the pace the game moves players at. */
    public static final int UPDATES_PER_TICK = 36;
    static final String SHUTTING_DOWN = "The server is shutting down. Your progress has been saved.";

    private final SessionRules rules;
    private final ServerStats stats = new ServerStats();
    private long updates;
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

    /** @return what the connections count their packets on */
    public ServerStats stats() {
        return stats;
    }

    /** Runs an update and times it, warning of a slow one and reporting how the server copes once a minute. */
    private void update() {
        var start = System.nanoTime();
        var tick = (updates + 1) % UPDATES_PER_TICK == 0;
        runUpdate();
        var end = System.nanoTime();
        if (ServerStats.slow(start, end)) {
            log.warn("A game update{} took {} ms", tick ? " with a tick" : "", (end - start) / 1_000_000);
        }
        stats.updated(start, end).ifPresent(this::report);
    }

    private void report(ServerStats.Report report) {
        var inGame = sessions.stream().filter(session -> session.state() == SessionState.IN_GAME).count();
        log.info("{} in the game, {} connected; updates took {} ms on average and {} ms at most; {} packets in and {} out a second",
            inGame, sessions.size(), "%.2f".formatted(report.averageMillis()), "%.1f".formatted(report.slowestMillis()),
            "%.1f".formatted(report.packetsInPerSecond()), "%.1f".formatted(report.packetsOutPerSecond()));
    }

    private void runUpdate() {
        // An exception escaping here would cancel every later update and stop the game.
        try {
            var now = System.nanoTime();
            for (var session : sessions) {
                // A connection that has gone may still have packets waiting, such as the save sent before it closed.
                for (var packet = session.nextPacket(); packet != null && !session.closeRequested(); packet = session.nextPacket()) {
                    rules.handle(session, packet, now);
                }
                if (!session.isClosing()) {
                    rules.collectLogin(session, now);
                    rules.sendChunks(session);
                    rules.checkDeadline(session, now);
                    rules.checkBudget(session);
                }
                if (session.isClosed()) {
                    sessions.remove(session);
                    rules.forget(session);
                }
            }
            if (++updates % UPDATES_PER_TICK == 0) {
                rules.tick();
            }
            rules.syncWorld();
        } catch (RuntimeException e) {
            log.error("A game update failed", e);
        }
    }

    /**
     * Tells every connection the server is shutting down and closes it once that has gone. Done on the game thread,
     * which owns the sessions; waits up to a second for it.
     */
    public void disconnectAll() {
        try {
            thread.submit(() -> sessions.stream().filter(session -> !session.isClosing())
                .forEach(session -> session.shutDown(SHUTTING_DOWN))).get(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException | RejectedExecutionException e) {
            log.warn("Couldn't tell every player the server is shutting down", e);
        }
    }

    /**
     * Stops the updates, then runs one last update here to act on what the closed connections sent, such as their
     * last saves, and lets every player leave, even one still in a fight. Waiting for the game thread to end first
     * means nothing else touches the sessions meanwhile.
     */
    @Override
    public void close() {
        thread.shutdown();
        try {
            if (!thread.awaitTermination(5, TimeUnit.SECONDS)) {
                log.warn("The game thread didn't stop; skipping the last update");
                thread.shutdownNow();
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            thread.shutdownNow();
            return;
        }
        runUpdate();
        rules.close();
    }
}
