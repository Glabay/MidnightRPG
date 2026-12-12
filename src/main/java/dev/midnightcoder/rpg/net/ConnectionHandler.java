package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.ssl.SslHandshakeCompletionEvent;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLHandshakeException;
import java.net.ConnectException;
import java.security.cert.CertPathValidatorException;
import java.security.cert.CertificateException;
import java.util.Queue;

/**
 * Runs on Netty's thread: says hello once TLS is up, keeps the connection alive, and queues everything else for the
 * game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
final class ConnectionHandler extends SimpleChannelInboundHandler<ServerPacket> {
    private static final Logger log = LoggerFactory.getLogger(ConnectionHandler.class);

    private final Queue<ConnectionEvent> events;
    private final ClientPacket.Handshake hello;

    ConnectionHandler(Queue<ConnectionEvent> events, ClientPacket.Handshake hello) {
        this.events = events;
        this.hello = hello;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, ServerPacket packet) {
        events.add(new ConnectionEvent.Received(packet));
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext context, Object event) throws Exception {
        switch (event) {
            case SslHandshakeCompletionEvent done when done.isSuccess() -> context.writeAndFlush(hello);
            case IdleStateEvent idle when idle.state() == IdleState.READER_IDLE -> {
                events.add(new ConnectionEvent.Failed("The server stopped answering."));
                context.close();
            }
            case IdleStateEvent idle when idle.state() == IdleState.WRITER_IDLE ->
                context.writeAndFlush(new ClientPacket.Heartbeat());
            default -> super.userEventTriggered(context, event);
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext context) throws Exception {
        events.add(new ConnectionEvent.Closed());
        super.channelInactive(context);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
        log.info("The connection to the server failed: {}", cause.toString());
        events.add(new ConnectionEvent.Failed(describe(cause)));
        context.close();
    }

    /** @return what to tell the player about why the connection failed */
    static String describe(Throwable cause) {
        for (var link = cause; link != null; link = link.getCause()) {
            switch (link) {
                case ConnectException _ -> {
                    return "Can't reach the server.";
                }
                case SSLHandshakeException _, CertificateException _, CertPathValidatorException _ -> {
                    return "The server isn't the one this game trusts.";
                }
                default -> { }
            }
        }
        return "Lost the connection to the server.";
    }
}
