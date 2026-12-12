package dev.midnightcoder.bots;

import dev.midnightcoder.cache.CacheManifest;
import dev.midnightcoder.cache.CacheTables;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.PacketCodecs;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.net.TableChecksum;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.SslHandler;
import io.netty.handler.timeout.IdleStateHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLException;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Starts the bots one after another, sharing a few Netty threads, and stops them all at the end.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class BotSwarm implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(BotSwarm.class);
    private static final long IDLE_SECONDS = 30;
    private static final long HEARTBEAT_SECONDS = 10;

    private final BotSettings settings;
    private final BotStats stats = new BotStats();
    private final EventLoopGroup group = new MultiThreadIoEventLoopGroup(NioIoHandler.newFactory());
    private final SslContext tls;
    private final List<TableChecksum> tables;

    public BotSwarm(BotSettings settings) throws SSLException, SQLException {
        this.settings = settings;
        this.tls = SslContextBuilder.forClient()
            .trustManager(settings.trustedCertificate().toFile())
            .protocols("TLSv1.3")
            .endpointIdentificationAlgorithm("HTTPS")
            .build();
        this.tables = CacheManifest.compute(settings.cache()).without(CacheTables.SERVER_ONLY).tables().entrySet()
            .stream()
            .map(entry -> new TableChecksum(entry.getKey(), entry.getValue().crc(), entry.getValue().rows()))
            .toList();
    }

    public BotStats stats() {
        return stats;
    }

    /** Starts every bot, one each {@link BotSettings#startEvery()}, and returns at once. */
    public void start() {
        var every = settings.startEvery().toMillis();
        for (var number = 1; number <= settings.count(); number++) {
            var name = settings.name(number);
            group.schedule(() -> connect(name), every * (number - 1), TimeUnit.MILLISECONDS);
        }
        log.info("Starting {}", settings);
    }

    private void connect(String name) {
        var bot = new Bot(name, settings, tables, stats);
        new Bootstrap()
            .group(group)
            .channel(NioSocketChannel.class)
            .handler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel channel) {
                    var pipeline = channel.pipeline();
                    var ssl = tls.newHandler(channel.alloc(), settings.host(), settings.port());
                    pipeline.addLast("tls", ssl);
                    pipeline.addLast("idle", new IdleStateHandler(IDLE_SECONDS, HEARTBEAT_SECONDS, 0, TimeUnit.SECONDS));
                    PacketCodecs.install(pipeline, ServerPacket.REGISTRY, ClientPacket.REGISTRY, ClientPacket.class);
                    pipeline.addLast("bot", bot);
                    ssl.handshakeFuture().addListener(handshake -> {
                        if (handshake.isSuccess()) {
                            bot.start(pipeline.context(bot));
                        }
                    });
                }
            })
            .connect(settings.host(), settings.port())
            .addListener(connect -> {
                if (!connect.isSuccess()) {
                    log.warn("{} couldn't connect: {}", name, connect.cause().toString());
                    stats.failed();
                }
            });
    }

    /** Closes every bot's connection; the server sees them drop. */
    @Override
    public void close() {
        group.shutdownGracefully(0, 2, TimeUnit.SECONDS).syncUninterruptibly();
    }
}
