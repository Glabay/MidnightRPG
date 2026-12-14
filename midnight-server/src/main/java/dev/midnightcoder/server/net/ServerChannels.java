package dev.midnightcoder.server.net;

import dev.midnightcoder.server.ServerConfig;
import dev.midnightcoder.server.session.GameLoop;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.PacketCodecs;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.timeout.IdleStateHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLException;
import java.util.concurrent.TimeUnit;

/**
 * Sets up each new connection: TLS first, then idle checks, packet framing and the session.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ServerChannels extends ChannelInitializer<SocketChannel> {
    private static final Logger log = LoggerFactory.getLogger(ServerChannels.class);

    private final ServerConfig config;
    private final SslContext tls;
    private final GameLoop loop;
    private final ConnectionLimit limit;

    public ServerChannels(ServerConfig config, GameLoop loop) throws SSLException {
        this.config = config;
        this.loop = loop;
        this.limit = new ConnectionLimit(config.limits()
                                             .connectionsPerAddress());
        this.tls = SslContextBuilder.forServer(
                config.certificate()
                    .toFile(), config.privateKey()
                    .toFile()
            )
            .protocols("TLSv1.3")
            .build();
    }

    @Override
    protected void initChannel(SocketChannel channel) {
        var address = channel.remoteAddress()
            .getAddress();
        if (! limit.take(address)) {
            log.debug("Turned away a connection from {}: it already has {} open", address, limit.openFrom(address));
            channel.close();
            return;
        }
        channel.closeFuture()
            .addListener(_ -> limit.release(address));
        var pipeline = channel.pipeline();
        pipeline.addLast("tls", tls.newHandler(channel.alloc()));
        var timeouts = config.timeouts();
        pipeline.addLast(
            "idle", new IdleStateHandler(
                timeouts.idle()
                    .toMillis(), timeouts.heartbeatInterval()
                    .toMillis(), 0, TimeUnit.MILLISECONDS
            )
        );
        PacketCodecs.install(pipeline, ClientPacket.REGISTRY, ServerPacket.REGISTRY, ServerPacket.class);
        pipeline.addLast("session", new SessionHandler(loop));
    }
}
