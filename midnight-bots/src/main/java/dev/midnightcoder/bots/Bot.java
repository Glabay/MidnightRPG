package dev.midnightcoder.bots;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.net.TableChecksum;
import dev.midnightcoder.shared.world.TilePoint;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import io.netty.util.concurrent.ScheduledFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * One bot: a connection that says hello, proves it has the server's data, registers or logs in, and then walks to
 * somewhere nearby every so often, as a player might. Runs on its connection's Netty thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Bot extends SimpleChannelInboundHandler<ServerPacket> {
    private static final Logger log = LoggerFactory.getLogger(Bot.class);
    /** The furthest a bot walks in one go, in tiles each way. */
    private static final int WANDER = 5;

    private final String name;
    private final BotSettings settings;
    private final List<TableChecksum> tables;
    private final BotStats stats;
    private boolean triedLogin;
    private boolean loggedIn;
    private int regionId;
    private TilePoint tile;
    private int seq;
    private ScheduledFuture<?> walking;

    Bot(String name, BotSettings settings, List<TableChecksum> tables, BotStats stats) {
        this.name = name;
        this.settings = settings;
        this.tables = tables;
        this.stats = stats;
    }

    /** Says hello once the encrypted connection is up. */
    void start(ChannelHandlerContext context) {
        stats.connected();
        context.writeAndFlush(new ClientPacket.Handshake(Protocol.VERSION, "bot"));
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, ServerPacket packet) {
        switch (packet) {
            case ServerPacket.HandshakeAccepted _ -> context.writeAndFlush(new ClientPacket.CacheCheck(tables));
            case ServerPacket.CacheUpdatePlan _ -> fail(context, "its data differs from the server's cache");
            case ServerPacket.CacheReady _ -> context.writeAndFlush(new ClientPacket.Register(name, settings.password()));
            case ServerPacket.LoginRefused(var reason) when !triedLogin -> {
                // Most often the name is taken by this bot from an earlier run.
                triedLogin = true;
                context.writeAndFlush(new ClientPacket.Login(name, settings.password()));
                log.debug("{} couldn't register ({}); logging in", name, reason);
            }
            case ServerPacket.LoginRefused(var reason) -> fail(context, "the server refused it: " + reason);
            case ServerPacket.LoginAccepted _ -> enter(context);
            case ServerPacket.PlayerSync sync -> {
                regionId = sync.regionId();
                tile = sync.tile();
            }
            case ServerPacket.HandshakeRejected rejected -> fail(context, rejected.reason());
            case ServerPacket.Disconnect(var reason) -> log.info("{} was disconnected: {}", name, reason);
            default -> { }
        }
    }

    private void enter(ChannelHandlerContext context) {
        loggedIn = true;
        stats.loggedIn();
        var every = settings.walkEvery().toMillis();
        var first = ThreadLocalRandom.current().nextLong(every);
        walking = context.executor().scheduleAtFixedRate(() -> walk(context), first, every, TimeUnit.MILLISECONDS);
    }

    /** Walks in a straight line to a tile nearby; the server stops the bot where the way is blocked. */
    private void walk(ChannelHandlerContext context) {
        if (tile == null) {
            return;
        }
        var random = ThreadLocalRandom.current();
        var target = tile.step(random.nextInt(-WANDER, WANDER + 1), random.nextInt(-WANDER, WANDER + 1));
        context.writeAndFlush(new ClientPacket.WalkRoute(++seq, regionId, tile, straightLine(tile, target)));
        stats.walked();
    }

    static List<TilePoint> straightLine(TilePoint from, TilePoint to) {
        var steps = new ArrayList<TilePoint>();
        var at = from;
        while (!at.equals(to)) {
            at = at.step(Integer.signum(to.x() - at.x()), Integer.signum(to.y() - at.y()));
            steps.add(at);
        }
        return steps;
    }

    private void fail(ChannelHandlerContext context, String why) {
        log.warn("{} gave up: {}", name, why);
        stats.failed();
        context.close();
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext context, Object event) throws Exception {
        if (event instanceof IdleStateEvent idle) {
            if (idle.state() == IdleState.WRITER_IDLE) {
                context.writeAndFlush(new ClientPacket.Heartbeat());
            } else if (idle.state() == IdleState.READER_IDLE) {
                context.close();
            }
            return;
        }
        super.userEventTriggered(context, event);
    }

    @Override
    public void channelInactive(ChannelHandlerContext context) throws Exception {
        if (walking != null) {
            walking.cancel(false);
        }
        stats.disconnected(loggedIn);
        loggedIn = false;
        super.channelInactive(context);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
        log.debug("{}'s connection failed: {}", name, cause.toString());
        context.close();
    }
}
