package dev.midnightcoder.server.session;

import dev.midnightcoder.server.ServerConfig;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
    static final String HANDSHAKE_TOO_SLOW = "The connection took too long to start.";

    private final ServerConfig config;

    public SessionRules(ServerConfig config) {
        this.config = config;
    }

    public void handle(Session session, ClientPacket packet, long nowNanos) {
        switch (packet) {
            case ClientPacket.Heartbeat _ -> { }
            case ClientPacket.Handshake handshake when session.state() == SessionState.HANDSHAKE ->
                handshake(session, handshake, nowNanos);
            case ClientPacket.Handshake _ -> refuse(session, packet);
        }
    }

    /** Closes sessions that have stayed too long in a state with a deadline. */
    public void checkDeadline(Session session, long nowNanos) {
        if (session.state() == SessionState.HANDSHAKE && session.timeInState(nowNanos).compareTo(config.handshakeTimeout()) > 0) {
            log.debug("{} didn't complete the handshake in time", session);
            session.disconnect(HANDSHAKE_TOO_SLOW);
        }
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

    private static void refuse(Session session, ClientPacket packet) {
        log.debug("{} sent {} out of turn", session, packet.getClass().getSimpleName());
        session.disconnect("Unexpected " + packet.getClass().getSimpleName() + ".");
    }
}
