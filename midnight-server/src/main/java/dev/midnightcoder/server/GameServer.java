package dev.midnightcoder.server;

import dev.midnightcoder.server.account.AccountStore;
import dev.midnightcoder.server.account.Accounts;
import dev.midnightcoder.server.cache.ServerCache;
import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.item.NpcLoot;
import dev.midnightcoder.server.net.ServerChannels;
import dev.midnightcoder.server.session.GameLoop;
import dev.midnightcoder.server.session.SessionRules;
import dev.midnightcoder.server.world.ServerWorld;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.WriteBufferWaterMark;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioServerSocketChannel;

import java.io.IOException;
import java.sql.SQLException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.net.InetSocketAddress;

/**
 * The running server: Netty accepting connections on one thread and reading them on a few more, and the game loop.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class GameServer implements AutoCloseable {
    private static final long SHUTDOWN_QUIET_MILLIS = 100;
    private static final long SHUTDOWN_TIMEOUT_MILLIS = 5000;

    private final EventLoopGroup acceptor;
    private final EventLoopGroup workers;
    private final GameLoop loop;
    private final Accounts accounts;
    private final Channel channel;
    private final AtomicBoolean closed = new AtomicBoolean();

    private GameServer(EventLoopGroup acceptor, EventLoopGroup workers, GameLoop loop, Accounts accounts, Channel channel) {
        this.acceptor = acceptor;
        this.workers = workers;
        this.loop = loop;
        this.accounts = accounts;
        this.channel = channel;
    }

    /**
     * Loads the cache and the world in it, opens the accounts, starts the game loop and listens for clients, returning once the port is
     * bound.
     */
    public static GameServer start(ServerConfig config) throws IOException, SQLException, InterruptedException {
        var cache = ServerCache.load(config.cache());
        var world = ServerWorld.load(config.cache());
        var items = ItemDefinitions.load(config.cache());
        var loot = NpcLoot.load(config.cache());
        var accounts = new Accounts(AccountStore.open(config.accounts().database()), config.accounts().passwordIterations());
        var loop = new GameLoop(new SessionRules(config.timeouts(), cache, accounts, world, items, loot));
        var channels = new ServerChannels(config, loop);
        var acceptor = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        var workers = new MultiThreadIoEventLoopGroup(NioIoHandler.newFactory());
        try {
            var channel = new ServerBootstrap()
                .group(acceptor, workers)
                .channel(NioServerSocketChannel.class)
                .childHandler(channels)
                // Room for a few cache chunks in flight before the game thread holds back the rest.
                .childOption(ChannelOption.WRITE_BUFFER_WATER_MARK, new WriteBufferWaterMark(512 * 1024, 1024 * 1024))
                .bind(config.host(), config.port())
                .sync()
                .channel();
            loop.start();
            return new GameServer(acceptor, workers, loop, accounts, channel);
        } catch (InterruptedException | RuntimeException e) {
            acceptor.shutdownGracefully();
            workers.shutdownGracefully();
            loop.close();
            accounts.close();
            throw e;
        }
    }

    public int port() {
        return ((InetSocketAddress) channel.localAddress()).getPort();
    }

    public int sessionCount() {
        return loop.sessionCount();
    }

    @Override
    public void close() {
        if (closed.getAndSet(true)) {
            return;
        }
        channel.close().syncUninterruptibly();
        workers.shutdownGracefully(SHUTDOWN_QUIET_MILLIS, SHUTDOWN_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS).syncUninterruptibly();
        acceptor.shutdownGracefully(SHUTDOWN_QUIET_MILLIS, SHUTDOWN_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS).syncUninterruptibly();
        loop.close();
        // After the game loop, so the saves it handed over are written before the database closes.
        accounts.close();
    }
}
