package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.PacketCodecs;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.SslHandshakeCompletionEvent;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.handler.timeout.IdleStateHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.cert.CertPathValidatorException;
import java.security.cert.CertificateException;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import java.io.IOException;
import java.net.ConnectException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

/**
 * The game's connection to the server, over TLS. Netty's thread only queues what happens; {@link #update()} applies
 * it on the game's own thread, so nothing in the game is touched from anywhere else.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ServerConnection implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(ServerConnection.class);
    private static final Duration IDLE_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration HEARTBEAT_INTERVAL = Duration.ofSeconds(10);
    private static final int CONNECT_TIMEOUT_MILLIS = 5000;

    /** What Netty's thread saw, waiting for the game thread. */
    private sealed interface Event {
        record Received(ServerPacket packet) implements Event {
        }

        record Failed(String message) implements Event {
        }

        record Closed() implements Event {
        }
    }

    private final Queue<Event> events;
    private final EventLoopGroup group;
    private final Channel channel;
    private ConnectionStatus status;

    private ServerConnection(Queue<Event> events, EventLoopGroup group, Channel channel, ConnectionStatus status) {
        this.events = events;
        this.group = group;
        this.channel = channel;
        this.status = status;
    }

    /** A connection that never started, for the reason given. */
    private static ServerConnection offline(String message) {
        return new ServerConnection(new ConcurrentLinkedQueue<>(), null, null, new ConnectionStatus.Offline(message, false));
    }

    /** Reads the settings in the file and starts connecting; the answer comes through {@link #update()}. */
    public static ServerConnection open(Path configFile, ClientPacket.Handshake hello) {
        try {
            return open(ClientConfig.load(configFile), hello);
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Can't read the server settings in {}", configFile, e);
            return offline("Can't read the server settings.");
        }
    }

    public static ServerConnection open(ClientConfig config, ClientPacket.Handshake hello) {
        SslContext tls;
        try {
            tls = SslContextBuilder.forClient()
                .trustManager(config.trustedCertificate().toFile())
                .protocols("TLSv1.3")
                .endpointIdentificationAlgorithm("HTTPS")
                .build();
        } catch (SSLException | IllegalArgumentException e) {
            log.warn("Can't load the server's certificate from {}", config.trustedCertificate(), e);
            return offline("Can't load the server's certificate.");
        }
        var group = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        var events = new ConcurrentLinkedQueue<Event>();
        var future = new Bootstrap()
            .group(group)
            .channel(NioSocketChannel.class)
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MILLIS)
            .handler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel channel) {
                    var pipeline = channel.pipeline();
                    pipeline.addLast("tls", tls.newHandler(channel.alloc(), config.host(), config.port()));
                    pipeline.addLast("idle", new IdleStateHandler(
                        IDLE_TIMEOUT.toMillis(), HEARTBEAT_INTERVAL.toMillis(), 0, TimeUnit.MILLISECONDS));
                    PacketCodecs.install(pipeline, ServerPacket.REGISTRY, ClientPacket.REGISTRY, ClientPacket.class);
                    pipeline.addLast("connection", new Handler(events, hello));
                }
            })
            .connect(config.host(), config.port());
        future.addListener((ChannelFuture connect) -> {
            if (!connect.isSuccess()) {
                events.add(new Event.Failed(describe(connect.cause())));
            }
        });
        return new ServerConnection(events, group, future.channel(), new ConnectionStatus.Connecting());
    }

    /** Applies everything that has happened since the last update. Call it on the game thread. */
    public void update() {
        for (Event event; (event = events.poll()) != null; ) {
            status = next(status, event);
        }
    }

    public ConnectionStatus status() {
        return status;
    }

    private static ConnectionStatus next(ConnectionStatus current, Event event) {
        var ended = current instanceof ConnectionStatus.Rejected || current instanceof ConnectionStatus.Offline;
        return switch (event) {
            case Event.Received(ServerPacket.HandshakeAccepted _) -> new ConnectionStatus.Connected();
            case Event.Received(ServerPacket.HandshakeRejected rejected) -> new ConnectionStatus.Rejected(rejected.reason());
            case Event.Received(ServerPacket.Disconnect disconnect) ->
                ended ? current : new ConnectionStatus.Offline(disconnect.reason(), true);
            case Event.Received(ServerPacket.Heartbeat _) -> current;
            case Event.Received(ServerPacket.CacheUpdatePlan _), Event.Received(ServerPacket.CacheChunk _),
                 Event.Received(ServerPacket.CacheReady _) -> current;
            case Event.Failed(var message) -> ended ? current : new ConnectionStatus.Offline(message, true);
            case Event.Closed _ -> ended ? current : new ConnectionStatus.Offline("The server closed the connection.", true);
        };
    }

    private static String describe(Throwable cause) {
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

    @Override
    public void close() {
        if (channel != null) {
            channel.close();
        }
        if (group != null) {
            group.shutdownGracefully(0, 1, TimeUnit.SECONDS);
        }
    }

    private static final class Handler extends SimpleChannelInboundHandler<ServerPacket> {
        private final Queue<Event> events;
        private final ClientPacket.Handshake hello;

        private Handler(Queue<Event> events, ClientPacket.Handshake hello) {
            this.events = events;
            this.hello = hello;
        }

        @Override
        protected void channelRead0(ChannelHandlerContext context, ServerPacket packet) {
            events.add(new Event.Received(packet));
        }

        @Override
        public void userEventTriggered(ChannelHandlerContext context, Object event) throws Exception {
            switch (event) {
                case SslHandshakeCompletionEvent done when done.isSuccess() -> context.writeAndFlush(hello);
                case IdleStateEvent idle when idle.state() == IdleState.READER_IDLE -> {
                    events.add(new Event.Failed("The server stopped answering."));
                    context.close();
                }
                case IdleStateEvent idle when idle.state() == IdleState.WRITER_IDLE ->
                    context.writeAndFlush(new ClientPacket.Heartbeat());
                default -> super.userEventTriggered(context, event);
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext context) throws Exception {
            events.add(new Event.Closed());
            super.channelInactive(context);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
            log.info("The connection to the server failed: {}", cause.toString());
            events.add(new Event.Failed(describe(cause)));
            context.close();
        }
    }
}
