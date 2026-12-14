package dev.midnightcoder.server.net;

import dev.midnightcoder.server.session.GameLoop;
import dev.midnightcoder.server.session.Session;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hands a connection's packets to its session, keeps it alive with heartbeats, and closes it when the client goes
 * quiet or sends something broken.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
final class SessionHandler extends SimpleChannelInboundHandler<ClientPacket> {
    private static final Logger log = LoggerFactory.getLogger(SessionHandler.class);

    private final GameLoop loop;
    private Session session;

    SessionHandler(GameLoop loop) {
        this.loop = loop;
    }

    @Override
    public void channelActive(ChannelHandlerContext context) throws Exception {
        session = new Session(context.channel(), System.nanoTime(), loop.stats());
        loop.add(session);
        super.channelActive(context);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, ClientPacket packet) {
        session.receive(packet, System.nanoTime());
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext context, Object event) throws Exception {
        if (event instanceof IdleStateEvent idle) {
            if (idle.state() == IdleState.READER_IDLE) {
                log.debug("{} went quiet; closing it", session);
                context.close();
            }
            else if (idle.state() == IdleState.WRITER_IDLE) {
                loop.stats()
                    .packetOut();
                context.writeAndFlush(new ServerPacket.Heartbeat());
            }
            return;
        }
        super.userEventTriggered(context, event);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
        // Broken frames and failed TLS handshakes are the client's doing, and common; anything else is ours.
        if (cause instanceof DecoderException) {
            log.debug("Closing {}: {}", session, cause.toString());
        }
        else {
            log.warn("Closing {} after an error", session, cause);
        }
        context.close();
    }
}
