package dev.midnightcoder.server.session;

import dev.midnightcoder.server.ServerConfig;
import dev.midnightcoder.server.cache.CacheTransfer;
import dev.midnightcoder.server.cache.ServerCache;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Optional;

/**
 * What the server does with each packet in each state, run on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class SessionRules {
    private static final Logger log = LoggerFactory.getLogger(SessionRules.class);
    static final String OUT_OF_DATE = "Your game is out of date. Please download the latest version to play.";
    static final String TOO_NEW = "The server hasn't been updated for your version of the game yet. Please try again later.";
    static final String TOO_SLOW = "The connection took too long to start.";
    static final String UPDATE_FAILED = "Your game's data didn't update correctly. Please try again.";
    /** Caps how much of a cache update one session sends per update, so one download can't hog the game thread. */
    private static final int MAX_CHUNKS_PER_UPDATE = 16;

    private final ServerConfig.Timeouts timeouts;
    private final ServerCache cache;

    public SessionRules(ServerConfig.Timeouts timeouts, ServerCache cache) {
        this.timeouts = timeouts;
        this.cache = cache;
    }

    public void handle(Session session, ClientPacket packet, long nowNanos) {
        switch (packet) {
            case ClientPacket.Heartbeat _ -> { }
            case ClientPacket.Handshake handshake when session.state() == SessionState.HANDSHAKE ->
                handshake(session, handshake, nowNanos);
            case ClientPacket.CacheCheck check when session.state() == SessionState.CACHE_CHECK ->
                checkCache(session, check, nowNanos);
            case ClientPacket.CacheVerified verified
                when session.state() == SessionState.CACHE_UPDATE && session.transfer().isEmpty() ->
                verifyCache(session, verified, nowNanos);
            case ClientPacket.Handshake _, ClientPacket.CacheCheck _, ClientPacket.CacheVerified _ -> refuse(session, packet);
        }
    }

    /** Sends the next chunks of the session's cache update, as many as the connection takes and the cap allows. */
    public void sendChunks(Session session) {
        session.transfer().ifPresent(transfer -> {
            for (var sent = 0; sent < MAX_CHUNKS_PER_UPDATE && transfer.hasNext() && session.isWritable(); sent++) {
                session.send(transfer.next());
            }
            if (!transfer.hasNext()) {
                session.endTransfer();
            }
        });
    }

    /** Closes sessions that have stayed too long in a state with a deadline. */
    public void checkDeadline(Session session, long nowNanos) {
        deadline(session.state()).ifPresent(deadline -> {
            if (session.timeInState(nowNanos).compareTo(deadline) > 0) {
                log.debug("{} ran out of time", session);
                session.disconnect(TOO_SLOW);
            }
        });
    }

    private Optional<Duration> deadline(SessionState state) {
        return switch (state) {
            case HANDSHAKE -> Optional.of(timeouts.handshake());
            case CACHE_CHECK -> Optional.of(timeouts.cacheCheck());
            case CACHE_UPDATE -> Optional.of(timeouts.cacheUpdate());
            // Logging in gets its deadline with accounts.
            case LOGIN, IN_GAME -> Optional.empty();
        };
    }

    private void handshake(Session session, ClientPacket.Handshake handshake, long nowNanos) {
        var version = handshake.protocolVersion();
        if (version != Protocol.VERSION) {
            log.info("Turned away a client on protocol {} (build '{}'); the server is on {}",
                version, handshake.clientBuild(), Protocol.VERSION);
            session.sendAndClose(new ServerPacket.HandshakeRejected(Protocol.VERSION,
                version < Protocol.VERSION ? OUT_OF_DATE : TOO_NEW));
            return;
        }
        session.moveTo(SessionState.CACHE_CHECK, nowNanos);
        session.send(new ServerPacket.HandshakeAccepted());
    }

    private void checkCache(Session session, ClientPacket.CacheCheck check, long nowNanos) {
        var plan = cache.plan(check.tables());
        if (plan.isEmpty()) {
            ready(session, nowNanos);
            return;
        }
        log.debug("{} needs tables {} and drops {}", session, plan.replace(), plan.drop());
        session.moveTo(SessionState.CACHE_UPDATE, nowNanos);
        session.send(new ServerPacket.CacheUpdatePlan(plan.replace(), plan.drop(),
            CacheTransfer.totalBytes(cache, plan.replace())));
        session.startTransfer(new CacheTransfer(cache, plan.replace()));
    }

    private void verifyCache(Session session, ClientPacket.CacheVerified verified, long nowNanos) {
        if (!cache.matches(verified.tables())) {
            log.info("{} still differs after its cache update: {}", session, cache.plan(verified.tables()));
            session.disconnect(UPDATE_FAILED);
            return;
        }
        ready(session, nowNanos);
    }

    private static void ready(Session session, long nowNanos) {
        session.moveTo(SessionState.LOGIN, nowNanos);
        session.send(new ServerPacket.CacheReady());
    }

    private static void refuse(Session session, ClientPacket packet) {
        log.debug("{} sent {} out of turn", session, packet.getClass().getSimpleName());
        session.disconnect("Unexpected " + packet.getClass().getSimpleName() + ".");
    }
}
