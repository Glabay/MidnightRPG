package dev.midnightcoder.rpg.net;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.PacketCodecs;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.net.TableChecksum;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.channel.ChannelInitializer;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.timeout.IdleStateHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

/**
 * The game's connection to the server, over TLS: the handshake, then the cache check and any update. Netty's
 * thread only queues what happens, and the cache does its file work on its own thread; {@link #update()} brings both
 * together on the game's thread, so nothing in the game is touched from anywhere else.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ServerConnection implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(ServerConnection.class);
    static final Duration IDLE_TIMEOUT = Duration.ofSeconds(30);
    static final Duration HEARTBEAT_INTERVAL = Duration.ofSeconds(10);
    private static final int CONNECT_TIMEOUT_MILLIS = 5000;
    private static final Duration CLOSE_WAIT = Duration.ofSeconds(2);
    private static final String UPDATE_FAILED = "Couldn't update the game's data.";

    private final Queue<ConnectionEvent> events;
    private final EventLoopGroup group;
    private final Channel channel;
    private final ClientCache cache;
    private ConnectionStatus status;
    private CompletableFuture<List<TableChecksum>> checking;
    private CacheDownload download;
    /** The secret the server gave with the last login, to take the character back if this connection drops. */
    private byte[] resumeToken;
    /** Whether the connection was lost in play, rather than ended by the server with a reason. */
    private boolean dropped;
    /** The server's answer to the last login, until the game takes it. */
    private ServerPacket loginResult;
    /** Where the server last said the player and those around them stand, until the game takes it. */
    private ServerPacket.PlayerSync playerSync;
    /**
     * What the server said of the player's items, skills and health, and of the NPCs and fights around them, since
     * the game last looked, in the order it said it.
     */
    private final List<ServerPacket> itemUpdates = new ArrayList<>();

    private ServerConnection(Queue<ConnectionEvent> events, EventLoopGroup group, Channel channel, ClientCache cache,
                             ConnectionStatus status) {
        this.events = events;
        this.group = group;
        this.channel = channel;
        this.cache = cache;
        this.status = status;
    }

    /** A connection that never started, for the reason given. */
    private static ServerConnection offline(ClientCache cache, String message) {
        return new ServerConnection(new ConcurrentLinkedQueue<>(), null, null, cache, new ConnectionStatus.Offline(message, false));
    }

    /** Reads the settings in the file and starts connecting; the answer comes through {@link #update()}. */
    public static ServerConnection open(Path configFile, ClientPacket.Handshake hello, ClientCache cache) {
        try {
            return open(ClientConfig.load(configFile), hello, cache);
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Can't read the server settings in {}", configFile, e);
            return offline(cache, "Can't read the server settings.");
        }
    }

    public static ServerConnection open(ClientConfig config, ClientPacket.Handshake hello, ClientCache cache) {
        SslContext tls;
        // Read as a stream, so a certificate built into the game's jar works as well as one on disk.
        try (var certificate = Files.newInputStream(config.trustedCertificate())) {
            tls = SslContextBuilder.forClient()
                .trustManager(certificate)
                .protocols("TLSv1.3")
                .endpointIdentificationAlgorithm("HTTPS")
                .build();
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Can't load the server's certificate from {}", config.trustedCertificate(), e);
            return offline(cache, "Can't load the server's certificate.");
        }
        var group = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        var events = new ConcurrentLinkedQueue<ConnectionEvent>();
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
                    pipeline.addLast("connection", new ConnectionHandler(events, hello));
                }
            })
            .connect(config.host(), config.port());
        future.addListener((ChannelFuture connect) -> {
            if (!connect.isSuccess()) {
                events.add(new ConnectionEvent.Failed(ConnectionHandler.describe(connect.cause())));
            }
        });
        return new ServerConnection(events, group, future.channel(), cache, new ConnectionStatus.Connecting());
    }

    /** Applies everything that has happened since the last update. Call it on the game thread. */
    public void update() {
        for (ConnectionEvent event; (event = events.poll()) != null; ) {
            handle(event);
        }
        if (checking != null && checking.isDone()) {
            var done = checking;
            checking = null;
            result(done).ifPresent(tables -> send(new ClientPacket.CacheCheck(tables)));
        }
        if (download != null) {
            download.collect();
        }
    }

    public ConnectionStatus status() {
        return status;
    }

    /** Logs in to an account; the answer comes from {@link #takeLoginResult()}. Only once connected. */
    public void login(String username, String password) {
        startLogin(new ClientPacket.Login(username, password));
    }

    /** Creates an account and logs in to it; the answer comes from {@link #takeLoginResult()}. Only once connected. */
    public void register(String username, String password) {
        startLogin(new ClientPacket.Register(username, password));
    }

    /**
     * Takes back the character a dropped connection left in the world, with the token it was given; the answer comes
     * from {@link #takeLoginResult()}. Only once connected.
     */
    public void resume(byte[] token) {
        startLogin(new ClientPacket.Resume(token));
    }

    /** @return whether the connection was lost while logged in, rather than ended by the server with a reason */
    public boolean dropped() {
        return dropped;
    }

    /** @return the secret that takes this connection's character back if it drops, once logged in */
    public Optional<byte[]> resumeToken() {
        return Optional.ofNullable(resumeToken);
    }

    private void startLogin(ClientPacket attempt) {
        if (!(status instanceof ConnectionStatus.Connected)) {
            throw new IllegalStateException("Can't log in while " + status);
        }
        status = new ConnectionStatus.LoggingIn();
        send(attempt);
    }

    /** @return the server's answer to the last login, either LoginAccepted or LoginRefused, once */
    public Optional<ServerPacket> takeLoginResult() {
        var result = Optional.ofNullable(loginResult);
        loginResult = null;
        return result;
    }

    /** Sends the player's compressed save to keep with their account, if they're logged in. */
    public void save(byte[] save) {
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(new ClientPacket.SaveGame(save));
        }
    }

    /** Leaves the game for the login screen at once; the connection stays open for the next login. */
    public void logout() {
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(new ClientPacket.Logout());
            backToLogin();
        }
    }

    /**
     * Asks the server to let the player log out. Once it agrees the connection is back at the login screen; if they
     * fought too lately, its refusal comes with the game's updates.
     */
    public void askToLogout() {
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(new ClientPacket.Logout());
        }
    }

    private void backToLogin() {
        status = new ConnectionStatus.Connected(false);
        playerSync = null;
        itemUpdates.clear();
    }

    /** Sends where the player walks, if they're logged in. */
    public void move(ClientPacket movement) {
        if (!(movement instanceof ClientPacket.WalkRoute)) {
            throw new IllegalArgumentException("Not a movement: " + movement);
        }
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(movement);
        }
    }

    /** Sends the text to the player of that username, if this one is logged in. */
    public void whisper(String to, String text) {
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(new ClientPacket.PrivateMessage(to, text));
        }
    }

    /** Asks for the player of that username to go on the friends list, if this one is logged in. */
    public void addFriend(String username) {
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(new ClientPacket.AddFriend(username));
        }
    }

    /** Asks for the player of that username to come off the friends list, if this one is logged in. */
    public void removeFriend(String username) {
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(new ClientPacket.RemoveFriend(username));
        }
    }

    /** Says the text aloud for the player's region, if they're logged in. */
    public void say(String text) {
        if (status instanceof ConnectionStatus.LoggedIn) {
            send(new ClientPacket.PublicChat(text));
        }
    }

    /** Sends what the player asks of their items, or what the game's own rules did to them, if they're logged in. */
    public void requestItems(ClientPacket request) {
        switch (request) {
            case ClientPacket.DropItem _, ClientPacket.TakeGroundItem _, ClientPacket.Equip _, ClientPacket.Unequip _,
                 ClientPacket.ItemsChanged _, ClientPacket.Attack _,
                 ClientPacket.ChooseCombatStyle _, ClientPacket.Autocast _, ClientPacket.Consume _,
                 ClientPacket.ObjectOption _, ClientPacket.Light _, ClientPacket.Make _, ClientPacket.NpcOption _,
                 ClientPacket.BankTransfer _, ClientPacket.DepositBackpack _, ClientPacket.ShopTrade _,
                 ClientPacket.CloseWindow _, ClientPacket.DialogueContinue _, ClientPacket.DialogueChoose _ -> {
                if (status instanceof ConnectionStatus.LoggedIn) {
                    send(request);
                }
            }
            default -> throw new IllegalArgumentException("Not an item request: " + request);
        }
    }

    /** @return what the server said of the player's containers, skills, ground items, NPCs and messages since the last call */
    public List<ServerPacket> takeItemUpdates() {
        var updates = List.copyOf(itemUpdates);
        itemUpdates.clear();
        return updates;
    }

    /** @return the latest word from the server on where the player and those around them stand, once */
    public Optional<ServerPacket.PlayerSync> takePlayerSync() {
        var sync = Optional.ofNullable(playerSync);
        playerSync = null;
        return sync;
    }

    private void keepItemUpdate(ServerPacket update) {
        if (status instanceof ConnectionStatus.LoggedIn) {
            itemUpdates.add(update);
        }
    }

    private void handle(ConnectionEvent event) {
        switch (event) {
            case ConnectionEvent.Received(ServerPacket.HandshakeAccepted _) -> {
                status = new ConnectionStatus.CheckingCache();
                checking = cache.checksums();
            }
            case ConnectionEvent.Received(ServerPacket.HandshakeRejected rejected) ->
                end(new ConnectionStatus.Rejected(rejected.reason()));
            case ConnectionEvent.Received(ServerPacket.CacheUpdatePlan plan) -> {
                download = new CacheDownload(plan);
                status = download.progress();
            }
            case ConnectionEvent.Received(ServerPacket.CacheChunk chunk) -> {
                if (download == null) {
                    fail("The server sent the game's data out of turn.");
                } else {
                    download.receive(chunk);
                }
            }
            case ConnectionEvent.Received(ServerPacket.CacheReady _) -> {
                if (download == null) {
                    status = new ConnectionStatus.Connected(false);
                } else {
                    download.install();
                }
            }
            case ConnectionEvent.Received(ServerPacket.LoginAccepted accepted) -> {
                status = new ConnectionStatus.LoggedIn(accepted.username());
                loginResult = accepted;
            }
            case ConnectionEvent.Received(ServerPacket.ResumeToken token) -> resumeToken = token.token();
            case ConnectionEvent.Received(ServerPacket.LoginRefused refused) -> {
                status = new ConnectionStatus.Connected(false);
                loginResult = refused;
            }
            case ConnectionEvent.Received(ServerPacket.PlayerSync sync) -> {
                if (status instanceof ConnectionStatus.LoggedIn) {
                    playerSync = sync;
                }
            }
            case ConnectionEvent.Received(ServerPacket.ContainerUpdate update) -> keepItemUpdate(update);
            case ConnectionEvent.Received(ServerPacket.GroundItemUpdate update) -> keepItemUpdate(update);
            case ConnectionEvent.Received(ServerPacket.GameMessage message) -> keepItemUpdate(message);
            case ConnectionEvent.Received(ServerPacket.SkillUpdate update) -> keepItemUpdate(update);
            case ConnectionEvent.Received(ServerPacket.NpcUpdate update) -> keepItemUpdate(update);
            case ConnectionEvent.Received(ServerPacket.ObjectUpdate update) -> keepItemUpdate(update);
            case ConnectionEvent.Received(ServerPacket.SkillDone done) -> keepItemUpdate(done);
            case ConnectionEvent.Received(ServerPacket.HitShown hit) -> keepItemUpdate(hit);
            case ConnectionEvent.Received(ServerPacket.ProjectileShown projectile) -> keepItemUpdate(projectile);
            case ConnectionEvent.Received(ServerPacket.HealthUpdate health) -> keepItemUpdate(health);
            case ConnectionEvent.Received(ServerPacket.Killed killed) -> keepItemUpdate(killed);
            case ConnectionEvent.Received(ServerPacket.Died died) -> keepItemUpdate(died);
            case ConnectionEvent.Received(ServerPacket.WindowOpened opened) -> keepItemUpdate(opened);
            case ConnectionEvent.Received(ServerPacket.WindowClosed closed) -> keepItemUpdate(closed);
            case ConnectionEvent.Received(ServerPacket.ShopStock stock) -> keepItemUpdate(stock);
            case ConnectionEvent.Received(ServerPacket.TutorialUpdate update) -> keepItemUpdate(update);
            case ConnectionEvent.Received(ServerPacket.DialogueShown shown) -> keepItemUpdate(shown);
            case ConnectionEvent.Received(ServerPacket.DialogueClosed closed) -> keepItemUpdate(closed);
            case ConnectionEvent.Received(ServerPacket.InfoShown info) -> keepItemUpdate(info);
            case ConnectionEvent.Received(ServerPacket.LogoutRefused refused) -> keepItemUpdate(refused);
            case ConnectionEvent.Received(ServerPacket.PublicChatMessage said) -> keepItemUpdate(said);
            case ConnectionEvent.Received(ServerPacket.PrivateMessageReceived received) -> keepItemUpdate(received);
            case ConnectionEvent.Received(ServerPacket.PrivateMessageSent sent) -> keepItemUpdate(sent);
            case ConnectionEvent.Received(ServerPacket.FriendList list) -> keepItemUpdate(list);
            case ConnectionEvent.Received(ServerPacket.LoggedOut _) -> {
                if (status instanceof ConnectionStatus.LoggedIn) {
                    backToLogin();
                }
            }
            case ConnectionEvent.Received(ServerPacket.Heartbeat _) -> { }
            case ConnectionEvent.Received(ServerPacket.Disconnect disconnect) ->
                end(new ConnectionStatus.Offline(disconnect.reason(), true));
            case ConnectionEvent.Failed(var message) -> {
                dropped = status instanceof ConnectionStatus.LoggedIn;
                end(new ConnectionStatus.Offline(message, true));
            }
            case ConnectionEvent.Closed _ -> {
                dropped = status instanceof ConnectionStatus.LoggedIn;
                end(new ConnectionStatus.Offline("The server closed the connection.", true));
            }
        }
    }

    /** Settles the connection's outcome once; whatever follows, such as the socket closing, doesn't change it. */
    private void end(ConnectionStatus outcome) {
        if (status instanceof ConnectionStatus.Rejected || status instanceof ConnectionStatus.Offline) {
            return;
        }
        status = outcome;
        checking = null;
        if (download != null) {
            download = null;
            cache.abandon();
        }
    }

    private void fail(String message) {
        end(new ConnectionStatus.Offline(message, true));
        if (channel != null) {
            channel.close();
        }
    }

    private void send(ClientPacket packet) {
        if (channel != null && channel.isActive()) {
            channel.writeAndFlush(packet);
        }
    }

    /** @return the finished work's result, or nothing after failing the connection because the work failed */
    private <T> Optional<T> result(CompletableFuture<T> future) {
        return succeeded(future) ? Optional.of(future.join()) : Optional.empty();
    }

    private boolean succeeded(CompletableFuture<?> future) {
        try {
            future.join();
            return true;
        } catch (CompletionException e) {
            log.warn("The game's data couldn't be checked or updated", e.getCause());
            fail(UPDATE_FAILED);
            return false;
        }
    }

    @Override
    public void close() {
        if (download != null) {
            download = null;
            cache.abandon();
        }
        if (channel != null) {
            // Waits so a last save already sent still goes out before the game exits.
            channel.close().awaitUninterruptibly(CLOSE_WAIT.toMillis());
        }
        if (group != null) {
            group.shutdownGracefully(0, 1, TimeUnit.SECONDS);
        }
    }

    /** One cache update: the server's plan, the table being received, and the cache's work on the copy. */
    private final class CacheDownload {
        private final ServerPacket.CacheUpdatePlan plan;
        private final ByteArrayOutputStream table = new ByteArrayOutputStream();
        private CompletableFuture<Void> writing;
        private CompletableFuture<List<TableChecksum>> verifying;
        private boolean confirmed;
        private CompletableFuture<Void> installing;
        private int tablesReceived;
        private long bytesReceived;

        private CacheDownload(ServerPacket.CacheUpdatePlan plan) {
            this.plan = plan;
            this.writing = cache.startUpdate();
            if (plan.replace().isEmpty()) {
                verifying = writing.thenCompose(_ -> cache.finishUpdate(plan.drop()));
            }
        }

        ConnectionStatus.UpdatingCache progress() {
            return new ConnectionStatus.UpdatingCache(tablesReceived, plan.replace().size(), bytesReceived, plan.totalBytes());
        }

        void receive(ServerPacket.CacheChunk chunk) {
            if (tablesReceived >= plan.replace().size() || !chunk.table().equals(plan.replace().get(tablesReceived))) {
                fail("The server sent the game's data out of order.");
                return;
            }
            table.writeBytes(chunk.data());
            bytesReceived += chunk.data().length;
            if (chunk.last()) {
                var name = chunk.table();
                var bytes = table.toByteArray();
                table.reset();
                writing = writing.thenCompose(_ -> cache.write(name, bytes));
                tablesReceived++;
                if (tablesReceived == plan.replace().size()) {
                    verifying = writing.thenCompose(_ -> cache.finishUpdate(plan.drop()));
                }
            }
            status = progress();
        }

        void install() {
            if (!confirmed) {
                fail("The server confirmed the game's data before it was sent.");
                return;
            }
            installing = cache.install();
        }

        /** Acts on whatever the cache's thread has finished since the last update. */
        void collect() {
            if (writing.isCompletedExceptionally()) {
                succeeded(writing);
            } else if (!confirmed && verifying != null && verifying.isDone()) {
                confirmed = true;
                result(verifying).ifPresent(tables -> send(new ClientPacket.CacheVerified(tables)));
            } else if (installing != null && installing.isDone()) {
                download = null;
                if (succeeded(installing)) {
                    status = new ConnectionStatus.Connected(true);
                }
            }
        }
    }
}
